package com.example.android_esp32nodemcu_mpu_dht.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import com.example.android_esp32nodemcu_mpu_dht.data.BleDiscoveredDevice
import com.example.android_esp32nodemcu_mpu_dht.data.displayName
import com.example.android_esp32nodemcu_mpu_dht.data.parseBleFrame
import java.util.UUID

@SuppressLint("MissingPermission")
class BleManager(context: Context) {

    interface Listener {
        fun onBluetoothAvailabilityChanged(isSupported: Boolean, isEnabled: Boolean)
        fun onScanStateChanged(isScanning: Boolean)
        fun onDevicesUpdated(devices: List<BleDiscoveredDevice>)
        fun onConnectionStateChanged(state: BleConnectionState, device: BleDiscoveredDevice?)
        fun onFrameReceived(device: BleDiscoveredDevice?, rawPayload: String, frame: com.example.android_esp32nodemcu_mpu_dht.data.SensorFrame)
        fun onError(message: String)
    }

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val discoveredDevices = linkedMapOf<String, BleDiscoveredDevice>()
    private val knownBluetoothDevices = mutableMapOf<String, BluetoothDevice>()

    private var listener: Listener? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var connectedDevice: BleDiscoveredDevice? = null
    private var txReadCharacteristic: BluetoothGattCharacteristic? = null
    private var isWaitingForServices = false
    private var isScanning = false

    private val stopScanRunnable = Runnable { stopScanInternal(notifyIdle = true) }
    private val connectTimeoutRunnable = Runnable {
        if (bluetoothGatt != null && isWaitingForServices) {
            listener?.onError("Timeout de connexion BLE (services non découverts).")
            closeGatt(notify = true)
        }
    }
    private val serviceRetryRunnable = Runnable {
        val gatt = bluetoothGatt ?: return@Runnable
        if (!isWaitingForServices) return@Runnable
        val started = runCatching { gatt.discoverServices() }.getOrDefault(false)
        if (!started) {
            listener?.onError("Relance découverte services BLE impossible.")
            closeGatt(notify = true)
        }
    }
    private val readFallbackRunnable = object : Runnable {
        override fun run() {
            val gatt = bluetoothGatt
            val characteristic = txReadCharacteristic
            if (gatt == null || characteristic == null) return

            val started = runCatching { gatt.readCharacteristic(characteristic) }.getOrDefault(false)
            if (!started) {
                listener?.onError("Lecture BLE TX impossible (fallback).")
            }
            mainHandler.postDelayed(this, READ_FALLBACK_INTERVAL_MS)
        }
    }

    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val scanner
        get() = adapter?.bluetoothLeScanner

    fun setListener(listener: Listener?) {
        this.listener = listener
        listener?.onBluetoothAvailabilityChanged(
            isSupported = hasBleSupport(),
            isEnabled = isBluetoothEnabled(),
        )
        listener?.onDevicesUpdated(sortedDevices())
    }

    fun hasBleSupport(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun startScan() {
        if (!hasBleSupport()) {
            listener?.onConnectionStateChanged(BleConnectionState.Unsupported, null)
            listener?.onError("Cet appareil Android ne supporte pas le BLE.")
            return
        }
        if (!isBluetoothEnabled()) {
            listener?.onBluetoothAvailabilityChanged(true, false)
            listener?.onError("Activez le Bluetooth pour détecter les systèmes.")
            return
        }

        val bleScanner = scanner
        if (bleScanner == null) {
            listener?.onError("Scanner BLE indisponible sur cet appareil.")
            return
        }

        discoveredDevices.clear()
        knownBluetoothDevices.clear()
        listener?.onDevicesUpdated(emptyList())

        stopScanInternal(notifyIdle = false)

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(SERVICE_UUID))
                .build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        bleScanner.startScan(filters, settings, scanCallback)
        isScanning = true
        listener?.onScanStateChanged(true)
        listener?.onConnectionStateChanged(BleConnectionState.Scanning, connectedDevice)
        mainHandler.postDelayed(stopScanRunnable, SCAN_DURATION_MS)
    }

    fun stopScan() {
        stopScanInternal(notifyIdle = true)
    }

    fun connect(device: BleDiscoveredDevice) {
        if (!isBluetoothEnabled()) {
            listener?.onError("Bluetooth désactivé.")
            return
        }

        stopScanInternal(notifyIdle = false)
        closeGatt()

        val bluetoothDevice = knownBluetoothDevices[device.address]
            ?: runCatching { adapter?.getRemoteDevice(device.address) }.getOrNull()

        if (bluetoothDevice == null) {
            listener?.onError("Impossible de retrouver le système ${device.displayName}.")
            return
        }

        connectedDevice = device
        isWaitingForServices = true
        listener?.onConnectionStateChanged(BleConnectionState.Connecting, device)
        bluetoothGatt = bluetoothDevice.connectGatt(
            appContext,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE,
        )
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        mainHandler.postDelayed(connectTimeoutRunnable, CONNECT_TIMEOUT_MS)
    }

    fun disconnect() {
        val gatt = bluetoothGatt
        if (gatt == null) {
            closeGatt(notify = true)
            return
        }
        gatt.disconnect()
    }

    fun release() {
        stopScanInternal(notifyIdle = false)
        closeGatt(notify = false)
        listener = null
    }

    private fun stopScanInternal(notifyIdle: Boolean) {
        mainHandler.removeCallbacks(stopScanRunnable)
        if (isScanning) {
            runCatching { scanner?.stopScan(scanCallback) }
            isScanning = false
            listener?.onScanStateChanged(false)
        }
        if (notifyIdle && connectedDevice == null) {
            listener?.onConnectionStateChanged(BleConnectionState.Idle, null)
        }
    }

    private fun closeGatt(notify: Boolean = false) {
        mainHandler.removeCallbacks(connectTimeoutRunnable)
        mainHandler.removeCallbacks(serviceRetryRunnable)
        isWaitingForServices = false
        stopTxReadFallback()
        bluetoothGatt?.close()
        bluetoothGatt = null
        val previousDevice = connectedDevice
        connectedDevice = null
        if (notify) {
            listener?.onConnectionStateChanged(BleConnectionState.Disconnected, previousDevice)
        }
    }

    private fun sortedDevices(): List<BleDiscoveredDevice> =
        discoveredDevices.values.sortedWith(
            compareBy<BleDiscoveredDevice> { it.advertisedId ?: Int.MAX_VALUE }
                .thenByDescending { it.rssi }
                .thenBy { it.displayName },
        )

    private fun updateDiscoveredDevice(result: ScanResult) {
        val scanName = result.scanRecord?.deviceName.orEmpty()
        val safeDeviceName = if (scanName.startsWith(DEVICE_NAME_PREFIX)) {
            scanName
        } else {
            runCatching { result.device.name }.getOrNull().orEmpty()
        }
        val name = safeDeviceName.ifBlank { "ESP32 ${result.device.address}" }

        val device = BleDiscoveredDevice(
            name = name,
            address = result.device.address,
            rssi = result.rssi,
        )
        discoveredDevices[result.device.address] = device
        knownBluetoothDevices[result.device.address] = result.device
        listener?.onDevicesUpdated(sortedDevices())
    }

    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        txReadCharacteristic = characteristic
        if (!gatt.setCharacteristicNotification(characteristic, true)) {
            listener?.onError("Impossible d'activer les notifications BLE.")
            startTxReadFallback()
            return
        }

        val descriptor = characteristic.getDescriptor(CCCD_UUID)
        if (descriptor == null) {
            listener?.onConnectionStateChanged(BleConnectionState.Connected, connectedDevice)
            startTxReadFallback()
            return
        }

        val success = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatus.SUCCESS
        } else {
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            gatt.writeDescriptor(descriptor)
        }

        if (!success) {
            listener?.onError("Échec d'abonnement aux notifications du capteur.")
            startTxReadFallback()
            return
        }

        // Some Android stacks delay or skip descriptor callbacks; mark as connected once
        // notification setup is successfully started to avoid UI stuck on Connecting.
        listener?.onConnectionStateChanged(BleConnectionState.Connected, connectedDevice)
        startTxReadFallback()
    }

    private fun startTxReadFallback() {
        mainHandler.removeCallbacks(readFallbackRunnable)
        mainHandler.postDelayed(readFallbackRunnable, READ_FALLBACK_INITIAL_DELAY_MS)
    }

    private fun stopTxReadFallback() {
        mainHandler.removeCallbacks(readFallbackRunnable)
        txReadCharacteristic = null
    }

    private fun currentDeviceFor(address: String?): BleDiscoveredDevice? {
        if (address == null) return connectedDevice
        return discoveredDevices[address]
            ?: connectedDevice?.takeIf { it.address == address }
    }

    private fun handleIncomingValue(gatt: BluetoothGatt, value: ByteArray) {
        val payload = value
            .toString(Charsets.UTF_8)
            .replace("\u0000", "")
            .trim()
        if (payload.isBlank()) return

        val frame = parseBleFrame(payload) ?: run {
            listener?.onError("Trame BLE ignorée : $payload")
            return
        }

        listener?.onFrameReceived(
            device = currentDeviceFor(gatt.device.address),
            rawPayload = payload,
            frame = frame,
        )
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            updateDiscoveredDevice(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach(::updateDiscoveredDevice)
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            listener?.onScanStateChanged(false)
            listener?.onError("Le scan BLE a échoué (code $errorCode).")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val device = currentDeviceFor(gatt.device.address)
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener?.onError("Connexion BLE interrompue (code $status).")
                gatt.close()
                bluetoothGatt = null
                connectedDevice = null
                listener?.onConnectionStateChanged(BleConnectionState.Disconnected, device)
                return
            }

            when (newState) {
                BluetoothGatt.STATE_CONNECTED -> {
                    connectedDevice = device
                    listener?.onConnectionStateChanged(BleConnectionState.Connecting, device)
                    runCatching { gatt.requestMtu(DESIRED_MTU) }
                    val started = runCatching { gatt.discoverServices() }.getOrDefault(false)
                    if (!started) {
                        mainHandler.postDelayed(serviceRetryRunnable, SERVICE_RETRY_DELAY_MS)
                    }
                }

                BluetoothGatt.STATE_DISCONNECTED -> {
                    mainHandler.removeCallbacks(connectTimeoutRunnable)
                    mainHandler.removeCallbacks(serviceRetryRunnable)
                    isWaitingForServices = false
                    stopTxReadFallback()
                    gatt.close()
                    bluetoothGatt = null
                    connectedDevice = null
                    listener?.onConnectionStateChanged(BleConnectionState.Disconnected, device)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            mainHandler.removeCallbacks(connectTimeoutRunnable)
            mainHandler.removeCallbacks(serviceRetryRunnable)
            isWaitingForServices = false

            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener?.onError("Découverte des services BLE impossible (code $status).")
                closeGatt(notify = true)
                return
            }

            val service = gatt.getService(SERVICE_UUID)
            if (service == null) {
                listener?.onError("Service BLE du capteur introuvable.")
                closeGatt(notify = true)
                return
            }

            val txCharacteristic = service.getCharacteristic(CHAR_TX_UUID)
            if (txCharacteristic == null) {
                listener?.onError("Caractéristique TX du capteur introuvable.")
                closeGatt(notify = true)
                return
            }

            enableNotifications(gatt, txCharacteristic)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (descriptor.uuid != CCCD_UUID) return

            if (status == BluetoothGatt.GATT_SUCCESS) {
                listener?.onConnectionStateChanged(BleConnectionState.Connected, currentDeviceFor(gatt.device.address))
            } else {
                listener?.onError("CCCD non confirmé (code $status).")
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            if (characteristic.uuid != CHAR_TX_UUID) return
            handleIncomingValue(gatt, characteristic.value ?: return)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            if (characteristic.uuid != CHAR_TX_UUID) return
            handleIncomingValue(gatt, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            handleIncomingValue(gatt, characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleIncomingValue(gatt, value)
        }
    }

    private object BluetoothStatus {
        const val SUCCESS = 0
    }

    companion object {
        private const val DEVICE_NAME_PREFIX = "ESP32-BLE-MPU-SUM"
        private const val SCAN_DURATION_MS = 10_000L
        private const val CONNECT_TIMEOUT_MS = 9_000L
        private const val SERVICE_RETRY_DELAY_MS = 450L
        private const val DESIRED_MTU = 247
        private const val READ_FALLBACK_INITIAL_DELAY_MS = 600L
        private const val READ_FALLBACK_INTERVAL_MS = 900L

        private val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
        private val CHAR_TX_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}


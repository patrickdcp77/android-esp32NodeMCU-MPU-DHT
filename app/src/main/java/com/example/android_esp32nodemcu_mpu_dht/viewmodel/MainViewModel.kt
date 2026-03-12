package com.example.android_esp32nodemcu_mpu_dht.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_esp32nodemcu_mpu_dht.ble.BleConnectionState
import com.example.android_esp32nodemcu_mpu_dht.ble.BleManager
import com.example.android_esp32nodemcu_mpu_dht.data.BleDiscoveredDevice
import com.example.android_esp32nodemcu_mpu_dht.data.SensorFrame
import com.example.android_esp32nodemcu_mpu_dht.permissions.BlePermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val bleSupported: Boolean = true,
    val permissionsGranted: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val discoveredDevices: List<BleDiscoveredDevice> = emptyList(),
    val selectedDevice: BleDiscoveredDevice? = null,
    val connectionState: BleConnectionState = BleConnectionState.Idle,
    val latestFrame: SensorFrame? = null,
    val latestFramesById: Map<Int, SensorFrame> = emptyMap(),
    val rawPayload: String = "",
    val infoMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application), BleManager.Listener {

    private val bleManager = BleManager(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        bleManager.setListener(this)
        refreshEnvironmentState()
        refreshPermissions()
    }

    fun refreshEnvironmentState() {
        _uiState.update {
            it.copy(
                bleSupported = bleManager.hasBleSupport(),
                bluetoothEnabled = bleManager.isBluetoothEnabled(),
            )
        }
    }

    fun refreshPermissions() {
        _uiState.update {
            it.copy(
                permissionsGranted = BlePermissions.hasRequiredPermissions(getApplication()),
            )
        }
    }

    fun startScan() {
        val state = _uiState.value
        if (!state.permissionsGranted) {
            setInfoMessage("Autorisez l'accès BLE pour détecter les systèmes.")
            return
        }
        if (!state.bluetoothEnabled) {
            setInfoMessage("Activez le Bluetooth avant le scan.")
            return
        }
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connectTo(device: BleDiscoveredDevice) {
        _uiState.update {
            it.copy(
                selectedDevice = device,
                latestFrame = null,
                rawPayload = "",
                infoMessage = null,
            )
        }
        bleManager.connect(device)
    }

    fun disconnect() {
        bleManager.disconnect()
    }

    fun clearInfoMessage() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    private fun setInfoMessage(message: String) {
        _uiState.update { it.copy(infoMessage = message) }
    }

    override fun onBluetoothAvailabilityChanged(isSupported: Boolean, isEnabled: Boolean) {
        _uiState.update {
            it.copy(
                bleSupported = isSupported,
                bluetoothEnabled = isEnabled,
                connectionState = if (!isSupported) BleConnectionState.Unsupported else it.connectionState,
            )
        }
    }

    override fun onScanStateChanged(isScanning: Boolean) {
        _uiState.update { current ->
            current.copy(
                isScanning = isScanning,
                connectionState = when {
                    !current.bleSupported -> BleConnectionState.Unsupported
                    isScanning -> BleConnectionState.Scanning
                    current.connectionState == BleConnectionState.Scanning -> BleConnectionState.Idle
                    else -> current.connectionState
                },
            )
        }
    }

    override fun onDevicesUpdated(devices: List<BleDiscoveredDevice>) {
        _uiState.update { current ->
            val refreshedSelection = current.selectedDevice?.let { selected ->
                devices.firstOrNull { it.address == selected.address } ?: selected
            }
            current.copy(
                discoveredDevices = devices,
                selectedDevice = refreshedSelection,
            )
        }
    }

    override fun onConnectionStateChanged(state: BleConnectionState, device: BleDiscoveredDevice?) {
        _uiState.update { current ->
            current.copy(
                connectionState = state,
                selectedDevice = device ?: current.selectedDevice,
                latestFrame = if (state == BleConnectionState.Disconnected) null else current.latestFrame,
            )
        }
    }

    override fun onFrameReceived(
        device: BleDiscoveredDevice?,
        rawPayload: String,
        frame: SensorFrame,
    ) {
        viewModelScope.launch {
            _uiState.update { current ->
                val frames = current.latestFramesById.toMutableMap().apply {
                    this[frame.sensorId] = frame
                }
                val selectedMatches = current.selectedDevice?.let { selected ->
                    selected.advertisedId == null ||
                        selected.advertisedId == frame.sensorId ||
                        selected.address == device?.address
                } ?: true

                current.copy(
                    selectedDevice = device ?: current.selectedDevice,
                    latestFramesById = frames,
                    latestFrame = if (selectedMatches) frame else current.latestFrame,
                    rawPayload = rawPayload,
                    connectionState = BleConnectionState.Connected,
                    infoMessage = null,
                )
            }
        }
    }

    override fun onError(message: String) {
        setInfoMessage(message)
    }

    override fun onCleared() {
        bleManager.release()
        super.onCleared()
    }
}


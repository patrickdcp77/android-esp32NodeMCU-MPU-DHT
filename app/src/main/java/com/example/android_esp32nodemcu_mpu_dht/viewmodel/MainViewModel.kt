package com.example.android_esp32nodemcu_mpu_dht.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_esp32nodemcu_mpu_dht.ble.BleConnectionState
import com.example.android_esp32nodemcu_mpu_dht.ble.BleManager
import com.example.android_esp32nodemcu_mpu_dht.data.BleDiscoveredDevice
import com.example.android_esp32nodemcu_mpu_dht.data.SensorFrame
import com.example.android_esp32nodemcu_mpu_dht.data.displayName
import com.example.android_esp32nodemcu_mpu_dht.permissions.BlePermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DebugEvent(
    val timeLabel: String,
    val message: String,
)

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
    val framesReceivedCount: Int = 0,
    val framesDroppedCount: Int = 0,
    val lastCallbackSource: String = "-",
    val debugEvents: List<DebugEvent> = emptyList(),
    val infoMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application), BleManager.Listener {

    private val bleManager = BleManager(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private val debugTimeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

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
            addDebugEvent("Scan refusé : permissions BLE absentes")
            return
        }
        if (!state.bluetoothEnabled) {
            setInfoMessage("Activez le Bluetooth avant le scan.")
            addDebugEvent("Scan refusé : Bluetooth désactivé")
            return
        }
        addDebugEvent("Demande de scan BLE")
        bleManager.startScan()
    }

    fun stopScan() {
        addDebugEvent("Arrêt manuel du scan BLE")
        bleManager.stopScan()
    }

    fun connectTo(device: BleDiscoveredDevice) {
        _uiState.update {
            it.copy(
                selectedDevice = device,
                latestFrame = null,
                rawPayload = "",
                framesReceivedCount = 0,
                framesDroppedCount = 0,
                lastCallbackSource = "-",
                debugEvents = emptyList(),
                infoMessage = null,
            )
        }
        addDebugEvent("Connexion demandée vers ${device.displayName} (${device.address})")
        bleManager.connect(device)
    }

    fun disconnect() {
        addDebugEvent("Déconnexion demandée")
        bleManager.disconnect()
    }

    fun clearInfoMessage() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    private fun setInfoMessage(message: String) {
        _uiState.update { it.copy(infoMessage = message) }
    }

    private fun addDebugEvent(message: String) {
        val entry = DebugEvent(
            timeLabel = debugTimeFormat.format(Date()),
            message = message,
        )
        _uiState.update { current ->
            current.copy(debugEvents = (listOf(entry) + current.debugEvents).take(MAX_DEBUG_EVENTS))
        }
    }

    override fun onBluetoothAvailabilityChanged(isSupported: Boolean, isEnabled: Boolean) {
        addDebugEvent(
            "Environnement BLE : support=${if (isSupported) "oui" else "non"}, bluetooth=${if (isEnabled) "actif" else "inactif"}",
        )
        _uiState.update {
            it.copy(
                bleSupported = isSupported,
                bluetoothEnabled = isEnabled,
                connectionState = if (!isSupported) BleConnectionState.Unsupported else it.connectionState,
            )
        }
    }

    override fun onScanStateChanged(isScanning: Boolean) {
        addDebugEvent(if (isScanning) "Scan BLE démarré" else "Scan BLE arrêté")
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
        val previousCount = _uiState.value.discoveredDevices.size
        if (previousCount != devices.size) {
            addDebugEvent("Systèmes détectés : ${devices.size}")
        }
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
        addDebugEvent(
            "État BLE : ${state.name}" + (device?.let { " (${it.displayName})" } ?: ""),
        )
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
        source: String,
    ) {
        viewModelScope.launch {
            val previousSource = _uiState.value.lastCallbackSource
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
                    framesReceivedCount = current.framesReceivedCount + 1,
                    lastCallbackSource = source,
                    connectionState = BleConnectionState.Connected,
                    infoMessage = null,
                )
            }

            val stateAfterFrame = _uiState.value
            if (stateAfterFrame.framesReceivedCount == 1) {
                addDebugEvent("Première trame reçue via $source : $rawPayload")
            } else if (previousSource != source) {
                addDebugEvent("Source de réception active : $source")
            }
        }
    }

    override fun onError(message: String) {
        addDebugEvent("Erreur : $message")
        _uiState.update { current ->
            current.copy(
                infoMessage = message,
                framesDroppedCount = if (message.startsWith("Trame BLE ignorée")) {
                    current.framesDroppedCount + 1
                } else {
                    current.framesDroppedCount
                },
            )
        }
    }

    override fun onDebugEvent(message: String) {
        addDebugEvent(message)
    }

    override fun onCleared() {
        bleManager.release()
        super.onCleared()
    }
}

private const val MAX_DEBUG_EVENTS = 12


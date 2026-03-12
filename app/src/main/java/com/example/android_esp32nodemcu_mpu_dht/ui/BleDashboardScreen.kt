package com.example.android_esp32nodemcu_mpu_dht.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.android_esp32nodemcu_mpu_dht.ble.BleConnectionState
import com.example.android_esp32nodemcu_mpu_dht.data.BleDiscoveredDevice
import com.example.android_esp32nodemcu_mpu_dht.data.SensorFrame
import com.example.android_esp32nodemcu_mpu_dht.data.displayName
import com.example.android_esp32nodemcu_mpu_dht.data.engagementLevel
import com.example.android_esp32nodemcu_mpu_dht.data.engagementProgress
import com.example.android_esp32nodemcu_mpu_dht.data.shortAddress
import com.example.android_esp32nodemcu_mpu_dht.data.technicalName
import com.example.android_esp32nodemcu_mpu_dht.data.temperatureDisplay
import com.example.android_esp32nodemcu_mpu_dht.ui.theme.Androidesp32NodeMCUMPUDHTTheme
import com.example.android_esp32nodemcu_mpu_dht.viewmodel.DebugEvent
import com.example.android_esp32nodemcu_mpu_dht.viewmodel.MainUiState

private val ScreenPadding = 10.dp
private val CardPadding = 10.dp
private val BlockSpacing = 10.dp
private val ItemSpacing = 6.dp
private val CompactButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)

@Composable
fun BleDashboardScreen(
    uiState: MainUiState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectToDevice: (BleDiscoveredDevice) -> Unit,
    onDisconnect: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScreenPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(BlockSpacing),
    ) {
        Text(
            text = "Judo BLE Monitor",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        IntroCard(
            bleSupported = uiState.bleSupported,
            permissionsGranted = uiState.permissionsGranted,
            bluetoothEnabled = uiState.bluetoothEnabled,
            onRequestPermissions = onRequestPermissions,
            onEnableBluetooth = onEnableBluetooth,
        )

        if (uiState.infoMessage != null) {
            MessageCard(
                message = uiState.infoMessage,
                onDismiss = onDismissMessage,
            )
        }

        ScanControlsCard(
            uiState = uiState,
            onStartScan = onStartScan,
            onStopScan = onStopScan,
            onDisconnect = onDisconnect,
        )

        DeviceListCard(
            devices = uiState.discoveredDevices,
            selectedDevice = uiState.selectedDevice,
            connectionState = uiState.connectionState,
            onConnectToDevice = onConnectToDevice,
        )

        SensorVisualizationCard(
            selectedDevice = uiState.selectedDevice,
            connectionState = uiState.connectionState,
            latestFrame = uiState.latestFrame,
            rawPayload = uiState.rawPayload,
            framesReceivedCount = uiState.framesReceivedCount,
            framesDroppedCount = uiState.framesDroppedCount,
            lastCallbackSource = uiState.lastCallbackSource,
        )

        DebugPanelCard(debugEvents = uiState.debugEvents)
    }
}

@Composable
private fun IntroCard(
    bleSupported: Boolean,
    permissionsGranted: Boolean,
    bluetoothEnabled: Boolean,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Objectif", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Commencer avec un seul système BLE ESP32, puis étendre plus tard à plusieurs systèmes en parallèle.",
                style = MaterialTheme.typography.bodySmall,
            )
            StatusLine("BLE supporté", if (bleSupported) "Oui" else "Non")
            StatusLine("Permissions BLE", if (permissionsGranted) "Accordées" else "À demander")
            StatusLine("Bluetooth", if (bluetoothEnabled) "Actif" else "Désactivé")

            Row(horizontalArrangement = Arrangement.spacedBy(ItemSpacing)) {
                if (!permissionsGranted) {
                    Button(onClick = onRequestPermissions, contentPadding = CompactButtonPadding) {
                        Text("Autoriser BLE", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (permissionsGranted && !bluetoothEnabled) {
                    Button(onClick = onEnableBluetooth, contentPadding = CompactButtonPadding) {
                        Text("Activer Bluetooth", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCard(message: String, onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onDismiss, contentPadding = CompactButtonPadding) {
                Text("Fermer", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ScanControlsCard(
    uiState: MainUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Connexion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StatusLine("État", uiState.connectionState.name)
            StatusLine("Systèmes détectés", uiState.discoveredDevices.size.toString())
            StatusLine("Dernières trames mémorisées", uiState.latestFramesById.size.toString())

            Row(horizontalArrangement = Arrangement.spacedBy(ItemSpacing)) {
                Button(
                    onClick = onStartScan,
                    enabled = uiState.permissionsGranted && uiState.bluetoothEnabled && !uiState.isScanning,
                    contentPadding = CompactButtonPadding,
                ) {
                    Text("Scanner", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onStopScan,
                    enabled = uiState.isScanning,
                    contentPadding = CompactButtonPadding,
                ) {
                    Text("Arrêter", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    enabled = uiState.connectionState == BleConnectionState.Connected ||
                        uiState.connectionState == BleConnectionState.Connecting,
                    contentPadding = CompactButtonPadding,
                ) {
                    Text("Déconnecter", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DeviceListCard(
    devices: List<BleDiscoveredDevice>,
    selectedDevice: BleDiscoveredDevice?,
    connectionState: BleConnectionState,
    onConnectToDevice: (BleDiscoveredDevice) -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Choisir un système", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (devices.isEmpty()) {
                Text(
                    "Aucun système détecté pour le moment. Lance un scan BLE.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                devices.forEachIndexed { index, device ->
                    DeviceRow(
                        device = device,
                        isSelected = selectedDevice?.address == device.address,
                        isBusy = connectionState == BleConnectionState.Connecting,
                        onConnect = { onConnectToDevice(device) },
                    )
                    if (index != devices.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: BleDiscoveredDevice,
    isSelected: Boolean,
    isBusy: Boolean,
    onConnect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(device.displayName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text("Nom BLE : ${device.technicalName}", style = MaterialTheme.typography.bodySmall)
            Text("Adresse : ${device.address}", style = MaterialTheme.typography.bodySmall)
            Text("RSSI : ${device.rssi} dBm", style = MaterialTheme.typography.bodySmall)
            Text("ID annoncé : ${device.advertisedId ?: "inconnu"}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onConnect,
            enabled = !isBusy,
            contentPadding = CompactButtonPadding,
            colors = ButtonDefaults.buttonColors(),
        ) {
            Text(if (isSelected) "Reconnecter" else "Connecter", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SensorVisualizationCard(
    selectedDevice: BleDiscoveredDevice?,
    connectionState: BleConnectionState,
    latestFrame: SensorFrame?,
    rawPayload: String,
    framesReceivedCount: Int,
    framesDroppedCount: Int,
    lastCallbackSource: String,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Visualisation du système", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            StatusLine("Système choisi", selectedDevice?.displayName ?: "Aucun")
            if (selectedDevice != null) {
                StatusLine("Nom BLE", selectedDevice.technicalName)
                StatusLine("Adresse courte", selectedDevice.shortAddress)
            }
            StatusLine("État de connexion", connectionState.name)
            StatusLine("Trames reçues", framesReceivedCount.toString())
            StatusLine("Trames ignorées", framesDroppedCount.toString())
            StatusLine("Dernière source", lastCallbackSource)
            StatusLine("Dernière trame brute", rawPayload.ifBlank { "—" })

            if (latestFrame == null) {
                Text(
                    "En attente de données `id,mg,temp` ou `id=..;mg=..;temp=..` depuis le système BLE sélectionné.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                StatusLine("ID reçu", latestFrame.sensorId.toString())
                StatusLine(
                    "Engagement physique",
                    "${latestFrame.totalAccelerationMilliG} mg — ${latestFrame.engagementLevel().label}",
                )
                LinearProgressIndicator(
                    progress = { latestFrame.engagementProgress() },
                    modifier = Modifier.fillMaxWidth(),
                )
                StatusLine("Température corporelle", latestFrame.temperatureDisplay())
            }
        }
    }
}

@Composable
private fun DebugPanelCard(debugEvents: List<DebugEvent>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            Text("Panneau debug BLE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Historique récent des événements BLE pour comprendre où la connexion bloque.",
                style = MaterialTheme.typography.bodySmall,
            )

            if (debugEvents.isEmpty()) {
                Text(
                    "Aucun événement debug pour l'instant. Lance un scan puis une connexion.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    debugEvents.forEachIndexed { index, event ->
                        Text(
                            text = "[${event.timeLabel}] ${event.message}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (index != debugEvents.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontWeight = FontWeight.Medium)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Preview(showBackground = true)
@Composable
private fun BleDashboardScreenPreview() {
    Androidesp32NodeMCUMPUDHTTheme {
        BleDashboardScreen(
            uiState = MainUiState(
                discoveredDevices = listOf(
                    BleDiscoveredDevice(
                        name = "ESP32-BLE-MPU-SUM-03",
                        address = "AA:BB:CC:DD:EE:FF",
                        rssi = -53,
                    ),
                ),
                selectedDevice = BleDiscoveredDevice(
                    name = "ESP32-BLE-MPU-SUM-03",
                    address = "AA:BB:CC:DD:EE:FF",
                    rssi = -53,
                ),
                connectionState = BleConnectionState.Connected,
                latestFrame = SensorFrame(
                    sensorId = 3,
                    totalAccelerationMilliG = 981,
                    bodyTemperatureCelsius = 36.7f,
                ),
                rawPayload = "3,981,36.7",
                framesReceivedCount = 42,
                framesDroppedCount = 1,
                lastCallbackSource = "notify",
                debugEvents = listOf(
                    DebugEvent("10:00:00.101", "Connexion GATT vers Judo3 (AA:BB:CC:DD:EE:FF)"),
                    DebugEvent("10:00:00.522", "Découverte services GATT tentative 1 (mtu)"),
                    DebugEvent("10:00:00.890", "Première trame reçue via notify : 3,981,36.7"),
                ),
            ),
            onRequestPermissions = {},
            onEnableBluetooth = {},
            onStartScan = {},
            onStopScan = {},
            onConnectToDevice = {},
            onDisconnect = {},
            onDismissMessage = {},
        )
    }
}


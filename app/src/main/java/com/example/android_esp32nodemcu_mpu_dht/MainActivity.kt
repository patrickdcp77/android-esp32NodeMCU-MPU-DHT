package com.example.android_esp32nodemcu_mpu_dht

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.collectAsState
import com.example.android_esp32nodemcu_mpu_dht.permissions.BlePermissions
import com.example.android_esp32nodemcu_mpu_dht.ui.BleDashboardScreen
import com.example.android_esp32nodemcu_mpu_dht.ui.theme.Androidesp32NodeMCUMPUDHTTheme
import com.example.android_esp32nodemcu_mpu_dht.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Androidesp32NodeMCUMPUDHTTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MainScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshPermissions()
        viewModel.refreshEnvironmentState()
    }

    val bluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshEnvironmentState()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshPermissions()
        viewModel.refreshEnvironmentState()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.refreshEnvironmentState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopScan()
        }
    }

    BleDashboardScreen(
        uiState = uiState,
        onRequestPermissions = {
            permissionsLauncher.launch(BlePermissions.requiredPermissions())
        },
        onEnableBluetooth = {
            bluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        },
        onStartScan = viewModel::startScan,
        onStopScan = viewModel::stopScan,
        onConnectToDevice = viewModel::connectTo,
        onDisconnect = viewModel::disconnect,
        onDismissMessage = viewModel::clearInfoMessage,
    )
}
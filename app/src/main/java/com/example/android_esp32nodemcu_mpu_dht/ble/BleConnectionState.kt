package com.example.android_esp32nodemcu_mpu_dht.ble

enum class BleConnectionState {
    Idle,
    Scanning,
    Connecting,
    Connected,
    Disconnected,
    Unsupported,
}


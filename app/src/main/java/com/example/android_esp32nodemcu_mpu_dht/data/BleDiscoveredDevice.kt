package com.example.android_esp32nodemcu_mpu_dht.data

data class BleDiscoveredDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val advertisedId: Int? = extractAdvertisedId(name),
)

val BleDiscoveredDevice.displayName: String
    get() = advertisedId?.let { "Judo$it" } ?: technicalName

val BleDiscoveredDevice.technicalName: String
    get() = if (name.isBlank()) address else name

val BleDiscoveredDevice.shortAddress: String
    get() = address.takeLast(5)

private fun extractAdvertisedId(name: String): Int? {
    val suffix = name.substringAfterLast('-', missingDelimiterValue = "")
    return suffix.toIntOrNull()
}


package com.example.android_esp32nodemcu_mpu_dht.data

import kotlin.math.roundToInt

data class SensorFrame(
    val sensorId: Int,
    val totalAccelerationMilliG: Int,
    val bodyTemperatureCelsius: Float,
    val receivedAtMillis: Long = System.currentTimeMillis(),
)

enum class EngagementLevel(val label: String) {
    REPOS("Repos"),
    FAIBLE("Faible"),
    MODERE("Modéré"),
    INTENSE("Intense"),
}

fun SensorFrame.engagementLevel(): EngagementLevel = when {
    totalAccelerationMilliG < 200 -> EngagementLevel.REPOS
    totalAccelerationMilliG < 700 -> EngagementLevel.FAIBLE
    totalAccelerationMilliG < 1400 -> EngagementLevel.MODERE
    else -> EngagementLevel.INTENSE
}

fun SensorFrame.engagementProgress(): Float {
    val normalized = totalAccelerationMilliG / 3000f
    return normalized.coerceIn(0f, 1f)
}

fun SensorFrame.temperatureDisplay(): String =
    "${((bodyTemperatureCelsius * 10).roundToInt() / 10f)} °C"

fun parseBleFrame(raw: String): SensorFrame? {
    val parts = raw.trim().split(',')
    if (parts.size != 3) return null

    val id = parts[0].trim().toIntOrNull() ?: return null
    val acceleration = parts[1].trim().toIntOrNull() ?: return null
    val temperature = parts[2].trim().toFloatOrNull() ?: return null

    if (id <= 0 || acceleration < 0) return null

    return SensorFrame(
        sensorId = id,
        totalAccelerationMilliG = acceleration,
        bodyTemperatureCelsius = temperature,
    )
}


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
    val normalized = raw
        .replace("\u0000", "")
        .trim()
    if (normalized.isBlank()) return null

    return parseCsvFrame(normalized) ?: parseKeyValueFrame(normalized)
}

private fun parseCsvFrame(raw: String): SensorFrame? {
    val parts = raw.split(',')
    if (parts.size != 3) return null

    val id = parts[0].trim().toIntOrNull() ?: return null
    val acceleration = parts[1].trim().toIntOrNull() ?: return null
    val temperature = parts[2].trim().toFloatOrNull() ?: return null

    return toSensorFrame(id, acceleration, temperature)
}

private fun parseKeyValueFrame(raw: String): SensorFrame? {
    val values = raw
        .split(';')
        .mapNotNull { token ->
            val separatorIndex = token.indexOf('=')
            if (separatorIndex <= 0) return@mapNotNull null
            val key = token.substring(0, separatorIndex).trim().lowercase()
            val value = token.substring(separatorIndex + 1).trim()
            if (key.isBlank() || value.isBlank()) return@mapNotNull null
            key to value
        }
        .toMap()

    if (values.isEmpty()) return null

    val id = values["id"]?.toIntOrNull() ?: return null
    val acceleration = values["mg"]?.toIntOrNull() ?: return null
    val temperature = values["temp"]?.toFloatOrNull() ?: return null

    return toSensorFrame(id, acceleration, temperature)
}

private fun toSensorFrame(id: Int, acceleration: Int, temperature: Float): SensorFrame? {
    if (id <= 0 || acceleration < 0) return null

    return SensorFrame(
        sensorId = id,
        totalAccelerationMilliG = acceleration,
        bodyTemperatureCelsius = temperature,
    )
}

private val FRAME_REGEX = Regex("""(\d+)\s*,\s*(\d+)\s*,\s*(-?\d+(?:\.\d+)?)""")

fun parseBleFrames(raw: String): List<SensorFrame> {
    val normalized = raw
        .replace("\u0000", "")
        .trim()
    if (normalized.isBlank()) return emptyList()

    val matches = FRAME_REGEX.findAll(normalized).toList()
    if (matches.isEmpty()) return listOfNotNull(parseBleFrame(normalized))

    return matches.mapNotNull { match ->
        val id = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
        val acceleration = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
        val temperature = match.groupValues[3].toFloatOrNull() ?: return@mapNotNull null

        if (id <= 0 || acceleration < 0) {
            return@mapNotNull null
        }

        SensorFrame(
            sensorId = id,
            totalAccelerationMilliG = acceleration,
            bodyTemperatureCelsius = temperature,
        )
    }
}


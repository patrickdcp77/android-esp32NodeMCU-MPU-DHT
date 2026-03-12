package com.example.android_esp32nodemcu_mpu_dht

import com.example.android_esp32nodemcu_mpu_dht.data.BleDiscoveredDevice
import com.example.android_esp32nodemcu_mpu_dht.data.displayName
import com.example.android_esp32nodemcu_mpu_dht.data.parseBleFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun parseBleFrame_returnsFrame_whenPayloadIsValid() {
        val frame = parseBleFrame("3,981,36.7")

        assertNotNull(frame)
        assertEquals(3, frame?.sensorId)
        assertEquals(981, frame?.totalAccelerationMilliG)
        assertEquals(36.7f, frame?.bodyTemperatureCelsius)
    }

    @Test
    fun parseBleFrame_acceptsWhitespaceAroundValues() {
        val frame = parseBleFrame(" 2, 150 , 35.5 ")

        assertNotNull(frame)
        assertEquals(2, frame?.sensorId)
        assertEquals(150, frame?.totalAccelerationMilliG)
        assertEquals(35.5f, frame?.bodyTemperatureCelsius)
    }

    @Test
    fun parseBleFrame_returnsNull_whenPayloadIsMalformed() {
        assertNull(parseBleFrame("2;150;35.5"))
        assertNull(parseBleFrame("abc,150,35.5"))
        assertNull(parseBleFrame("2,-10,35.5"))
        assertNull(parseBleFrame("2,150"))
    }

    @Test
    fun discoveredDevice_displayName_usesJudoPrefixWhenIdIsAvailable() {
        val device = BleDiscoveredDevice(
            name = "ESP32-BLE-MPU-SUM-03",
            address = "AA:BB:CC:DD:EE:FF",
            rssi = -50,
        )

        assertEquals("Judo3", device.displayName)
    }

    @Test
    fun discoveredDevice_displayName_fallsBackToTechnicalNameWhenIdIsMissing() {
        val device = BleDiscoveredDevice(
            name = "MonCapteurBLE",
            address = "AA:BB:CC:DD:EE:11",
            rssi = -55,
        )

        assertEquals("MonCapteurBLE", device.displayName)
    }
}
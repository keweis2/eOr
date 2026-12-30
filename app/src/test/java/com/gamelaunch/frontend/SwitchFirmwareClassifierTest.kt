package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.usecase.SwitchFirmwareClassifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SwitchFirmwareClassifierTest {

    @Test fun `recognises firmware archives`() {
        listOf(
            "Firmware 20.0.1.zip", "Firmware.zip", "firmware.7z", "Firmware.19.0.1.zip",
            "firmware-v18.1.0.zip", "Firmware_17.0.0.ZIP", "Firmware 20.0.1 (Rebootless).zip",
            "Firmware 20.0.1(1).zip", "Firmware 20.0.1 [Global].zip", "Global Firmware 19.0.1.zip",
            "Nintendo Switch Firmware 20.0.1.zip", "Switch Firmware Update 20.0.1.zip"
        ).forEach { assertTrue(it, SwitchFirmwareClassifier.isFirmware(File(it))) }
    }

    @Test fun `keeps games whose names only resemble firmware`() {
        listOf(
            "Firmware Wars.zip", "The Firmware 2.zip", "Firm Wars 2.zip", "Firmwarehouse.zip",
            "Super Firmware Bros. 3.zip", "Firmware 2 The Reckoning.zip", "Hardware 20.0.1.zip",
            "Nintendo Switch Sports.zip", "Some Game (Firmware 20.0.1).zip",
            "Firmware 20.0.1.nsp", "Firmware 20.0.1.xci"
        ).forEach { assertFalse(it, SwitchFirmwareClassifier.isFirmware(File(it))) }
    }
}

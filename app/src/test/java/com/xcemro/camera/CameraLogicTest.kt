package com.xcemro.camera

import android.hardware.camera2.CameraCharacteristics
import com.xcemro.camera.model.CameraLensFacing
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.CaptureMode
import com.xcemro.camera.model.FlashMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraLogicTest {

    @Test
    fun buildZoomStops_includesUltraWideAndOpticalStops() {
        val stops = CameraLogic.buildZoomStops(minZoom = 0.6f, maxZoom = 10f)
        assertEquals(listOf(0.6f, 1.0f, 2.0f, 3.0f), stops)
    }

    @Test
    fun buildZoomStops_standardDeviceStartsAtOneX() {
        val stops = CameraLogic.buildZoomStops(minZoom = 1.0f, maxZoom = 4.0f)
        assertEquals(listOf(1.0f, 2.0f, 3.0f), stops)
    }

    @Test
    fun formatZoomLabel_formatsCleanly() {
        assertEquals("1x", CameraLogic.formatZoomLabel(1.0f))
        assertEquals("0.6x", CameraLogic.formatZoomLabel(0.6f))
        assertEquals("2.5x", CameraLogic.formatZoomLabel(2.5f))
    }

    @Test
    fun formatRecordingDuration_handlesMinutesAndHours() {
        assertEquals("00:00", CameraLogic.formatRecordingDuration(0L))
        assertEquals("01:05", CameraLogic.formatRecordingDuration(65_000L))
        assertEquals("01:01:01", CameraLogic.formatRecordingDuration(3_661_000L))
    }

    @Test
    fun nextFlashMode_cyclesProperlyForPhotoAndVideo() {
        assertEquals(
            FlashMode.AUTO,
            CameraLogic.nextFlashMode(FlashMode.OFF, CaptureMode.PHOTO, true, CameraLensFacing.BACK)
        )
        assertEquals(
            FlashMode.TORCH,
            CameraLogic.nextFlashMode(FlashMode.OFF, CaptureMode.VIDEO, true, CameraLensFacing.BACK)
        )
        assertEquals(
            FlashMode.OFF,
            CameraLogic.nextFlashMode(FlashMode.TORCH, CaptureMode.VIDEO, true, CameraLensFacing.BACK)
        )
        // Front camera without LED flash toggles screen flash ON/OFF
        assertEquals(
            FlashMode.ON,
            CameraLogic.nextFlashMode(FlashMode.OFF, CaptureMode.PHOTO, false, CameraLensFacing.FRONT)
        )
    }

    @Test
    fun isInfinixOrMediaTekQuirkDevice_detectsInfinixAndLimitedHardware() {
        assertTrue(
            CameraLogic.isInfinixOrMediaTekQuirkDevice(
                manufacturer = "INFINIX",
                hardware = "mt6789",
                board = "mt6789",
                hardwareLevel = CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL
            )
        )
        assertTrue(
            CameraLogic.isInfinixOrMediaTekQuirkDevice(
                manufacturer = "Google",
                hardware = "tensor",
                board = "tensor",
                hardwareLevel = CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED
            )
        )
        assertFalse(
            CameraLogic.isInfinixOrMediaTekQuirkDevice(
                manufacturer = "Google",
                hardware = "tensor",
                board = "tensor",
                hardwareLevel = CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEVEL_3
            )
        )
    }
}

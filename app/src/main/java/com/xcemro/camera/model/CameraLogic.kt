package com.xcemro.camera.model

import android.hardware.camera2.CameraCharacteristics
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object CameraLogic {

    /**
     * Builds quick-access zoom stops based on the sensor's real minZoom..maxZoom range.
     * Supports ultra-wide (<1f) if available on Infinix / multi-cam devices, plus 1x, 2x, 5x, etc.
     */
    fun buildZoomStops(minZoom: Float, maxZoom: Float): List<Float> {
        val safeMin = minZoom.coerceAtLeast(0.5f)
        val safeMax = maxZoom.coerceAtLeast(safeMin)
        val stops = mutableListOf<Float>()

        if (safeMin < 0.95f) {
            stops.add((safeMin * 10f).roundToInt() / 10f)
        }
        stops.add(1.0f)

        val candidates = listOf(2.0f, 3.0f, 5.0f, 8.0f, 10.0f)
        for (candidate in candidates) {
            if (candidate <= safeMax + 0.05f && stops.size < 4) {
                stops.add(candidate.coerceAtMost(safeMax))
            }
        }

        if (stops.size == 1 && safeMax > 1.25f) {
            stops.add(((safeMax * 10f).roundToInt() / 10f))
        }

        return stops.distinctBy { formatZoomLabel(it) }
    }

    fun formatZoomLabel(zoom: Float): String {
        val rounded = (zoom * 10f).roundToInt() / 10f
        return if (abs(rounded - rounded.toInt()) < 0.05f) {
            "${rounded.toInt()}x"
        } else {
            String.format(Locale.US, "%.1fx", rounded)
        }
    }

    fun clampZoomRatio(requestedZoom: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMax = maxZoom.coerceAtLeast(minZoom)
        return requestedZoom.coerceIn(minZoom, safeMax)
    }

    fun formatRecordingDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }

    /**
     * Cycles flash modes appropriately for Photo vs Video and Front vs Back camera.
     * In Photo mode on devices without front LED flash, ON enables Screen-Light Fill Flash.
     */
    fun nextFlashMode(
        current: FlashMode,
        captureMode: CaptureMode,
        hasHardwareFlash: Boolean,
        lensFacing: CameraLensFacing
    ): FlashMode {
        return when (captureMode) {
            CaptureMode.VIDEO -> {
                if (!hasHardwareFlash) {
                    FlashMode.OFF
                } else {
                    if (current == FlashMode.TORCH) FlashMode.OFF else FlashMode.TORCH
                }
            }
            CaptureMode.PHOTO -> {
                if (!hasHardwareFlash && lensFacing == CameraLensFacing.FRONT) {
                    // Front screen-flash toggle when hardware front LED is absent
                    when (current) {
                        FlashMode.OFF -> FlashMode.ON
                        else -> FlashMode.OFF
                    }
                } else if (!hasHardwareFlash) {
                    FlashMode.OFF
                } else {
                    when (current) {
                        FlashMode.OFF -> FlashMode.AUTO
                        FlashMode.AUTO -> FlashMode.ON
                        FlashMode.ON -> FlashMode.TORCH
                        FlashMode.TORCH -> FlashMode.OFF
                    }
                }
            }
        }
    }

    /**
     * Detects Infinix / Transsion / MediaTek hardware characteristics where CameraX
     * TextureView (COMPATIBLE) and single-use-case stream binding avoid SurfaceFlinger
     * or ISP buffer stalls on LIMITED / LEGACY Camera2 implementations.
     */
    fun isInfinixOrMediaTekQuirkDevice(
        manufacturer: String,
        hardware: String,
        board: String,
        hardwareLevel: Int
    ): Boolean {
        val mfg = manufacturer.lowercase(Locale.US)
        val hw = hardware.lowercase(Locale.US)
        val brd = board.lowercase(Locale.US)

        val isTranssionInfinix = mfg.contains("infinix") ||
            mfg.contains("transsion") ||
            mfg.contains("tecno") ||
            mfg.contains("itel")

        val isMediaTek = hw.startsWith("mt") ||
            brd.startsWith("mt") ||
            hw.contains("mediatek")

        val isLimitedOrLegacy = hardwareLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED ||
            hardwareLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY

        return isLimitedOrLegacy || (isTranssionInfinix && isMediaTek)
    }
}

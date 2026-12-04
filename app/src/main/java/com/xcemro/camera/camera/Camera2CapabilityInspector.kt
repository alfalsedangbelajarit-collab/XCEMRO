package com.xcemro.camera.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.HardwareCapabilityProfile

object Camera2CapabilityInspector {

    @OptIn(ExperimentalCamera2Interop::class)
    fun inspect(
        context: Context,
        cameraInfo: CameraInfo,
        availableCameraCount: Int
    ): HardwareCapabilityProfile {
        return try {
            val camera2Info = Camera2CameraInfo.from(cameraInfo)
            val cameraId = camera2Info.cameraId
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)

            val hwLevel = characteristics.get(
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL
            ) ?: CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED

            val hwLevelLabel = when (hwLevel) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                else -> "STANDARD"
            }

            val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true ||
                cameraInfo.hasFlashUnit()

            val oisModes = characteristics.get(
                CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION
            ) ?: intArrayOf()
            val supportsOis = oisModes.any {
                it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON
            }

            val videoStabModes = characteristics.get(
                CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES
            ) ?: intArrayOf()
            val supportsVideoStab = videoStabModes.any {
                it == CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON
            }

            val antiBandingModes = characteristics.get(
                CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES
            ) ?: intArrayOf()
            val supportsAntiBanding = antiBandingModes.any {
                it == CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_AUTO
            }

            val zoomState = cameraInfo.zoomState.value
            val minZoom = zoomState?.minZoomRatio ?: 1f
            val maxZoom = zoomState?.maxZoomRatio
                ?: characteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
                ?: 4f

            val isLimitedOrLegacy =
                hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED ||
                    hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY

            val useCompatible = CameraLogic.isInfinixOrMediaTekQuirkDevice(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                hardware = Build.HARDWARE.orEmpty(),
                board = Build.BOARD.orEmpty(),
                hardwareLevel = hwLevel
            )

            HardwareCapabilityProfile(
                cameraId = cameraId,
                deviceManufacturer = Build.MANUFACTURER.orEmpty(),
                deviceModel = Build.MODEL.orEmpty(),
                hardwareBoard = Build.HARDWARE.orEmpty(),
                hardwareLevelLabel = hwLevelLabel,
                isLimitedOrLegacy = isLimitedOrLegacy,
                useCompatiblePreviewMode = useCompatible,
                hasHardwareFlash = hasFlash,
                supportsOpticalStabilization = supportsOis,
                supportsVideoStabilization = supportsVideoStab,
                supportsAutoAntiBanding = supportsAntiBanding,
                minZoomRatio = minZoom,
                maxZoomRatio = maxZoom,
                availableCameraCount = availableCameraCount
            )
        } catch (_: Exception) {
            val zoomState = cameraInfo.zoomState.value
            HardwareCapabilityProfile(
                deviceManufacturer = Build.MANUFACTURER.orEmpty(),
                deviceModel = Build.MODEL.orEmpty(),
                hardwareBoard = Build.HARDWARE.orEmpty(),
                hasHardwareFlash = cameraInfo.hasFlashUnit(),
                minZoomRatio = zoomState?.minZoomRatio ?: 1f,
                maxZoomRatio = zoomState?.maxZoomRatio ?: 4f,
                availableCameraCount = availableCameraCount
            )
        }
    }
}

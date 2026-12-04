package com.xcemro.camera.model

import android.net.Uri

enum class CaptureMode(val label: String) {
    PHOTO("FOTO"),
    VIDEO("VIDEO")
}

enum class FlashMode(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class CameraLensFacing {
    BACK,
    FRONT
}

enum class CameraAspectRatio(val label: String) {
    FULL("FULL"),
    RATIO_4_3("4:3"),
    RATIO_16_9("16:9")
}

enum class RecordingState {
    IDLE,
    RECORDING,
    PAUSED,
    FINALIZING
}

data class HardwareCapabilityProfile(
    val cameraId: String = "0",
    val deviceManufacturer: String = "",
    val deviceModel: String = "",
    val hardwareBoard: String = "",
    val hardwareLevelLabel: String = "UNKNOWN",
    val isLimitedOrLegacy: Boolean = false,
    val useCompatiblePreviewMode: Boolean = false,
    val hasHardwareFlash: Boolean = false,
    val supportsOpticalStabilization: Boolean = false,
    val supportsVideoStabilization: Boolean = false,
    val supportsAutoAntiBanding: Boolean = false,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val availableCameraCount: Int = 1
)

data class FocusIndicatorState(
    val x: Float = 0f,
    val y: Float = 0f,
    val isVisible: Boolean = false,
    val isLocked: Boolean = false,
    val triggerId: Long = 0L
)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val width: Int = 0,
    val height: Int = 0
)

data class MediaExifDetails(
    val resolution: String,
    val fileSizeFormatted: String,
    val capturedAt: String,
    val deviceModel: String? = null,
    val iso: String? = null,
    val exposureTime: String? = null,
    val aperture: String? = null,
    val focalLength: String? = null
)

data class CameraUiState(
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasMediaReadPermission: Boolean = false,
    val captureMode: CaptureMode = CaptureMode.PHOTO,
    val lensFacing: CameraLensFacing = CameraLensFacing.BACK,
    val flashMode: FlashMode = FlashMode.OFF,
    val aspectRatio: CameraAspectRatio = CameraAspectRatio.FULL,
    val showGrid: Boolean = false,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 8f,
    val exposureIndex: Int = 0,
    val exposureRange: IntRange = 0..0,
    val recordingState: RecordingState = RecordingState.IDLE,
    val recordingDurationMs: Long = 0L,
    val isCapturingPhoto: Boolean = false,
    val isScreenFlashActive: Boolean = false,
    val showShutterFlashScrim: Boolean = false,
    val focusState: FocusIndicatorState = FocusIndicatorState(),
    val capabilityProfile: HardwareCapabilityProfile = HardwareCapabilityProfile(),
    val mediaItems: List<MediaItem> = emptyList(),
    val latestMediaItem: MediaItem? = null,
    val isCameraReady: Boolean = false,
    val statusMessage: String? = null
)

package com.xcemro.camera.viewmodel

import android.Manifest
import android.app.Application
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import androidx.camera.core.MeteringPointFactory
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.xcemro.camera.camera.XcemroCameraController
import com.xcemro.camera.data.DeleteMediaResult
import com.xcemro.camera.data.GalleryRepository
import com.xcemro.camera.model.CameraAspectRatio
import com.xcemro.camera.model.CameraLensFacing
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.CameraUiState
import com.xcemro.camera.model.CaptureMode
import com.xcemro.camera.model.FlashMode
import com.xcemro.camera.model.FocusIndicatorState
import com.xcemro.camera.model.MediaExifDetails
import com.xcemro.camera.model.MediaItem
import com.xcemro.camera.model.RecordingState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GalleryEvent {
    data class RequestDeleteConfirmation(val intentSender: IntentSender) : GalleryEvent
    data class Message(val text: String) : GalleryEvent
}

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = XcemroCameraController(application.applicationContext)
    private val galleryRepository = GalleryRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _galleryEvents = MutableSharedFlow<GalleryEvent>()
    val galleryEvents: SharedFlow<GalleryEvent> = _galleryEvents.asSharedFlow()

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        val hasCamera = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val hasAudio = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val hasMediaRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    ctx,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    ContextCompat.checkSelfPermission(
                        ctx,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED)
        } else {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }

        _uiState.update {
            it.copy(
                hasCameraPermission = hasCamera,
                hasAudioPermission = hasAudio,
                hasMediaReadPermission = hasMediaRead
            )
        }

        if (hasMediaRead || hasCamera) {
            refreshGallery()
        }
    }

    fun refreshGallery() {
        viewModelScope.launch {
            val items = galleryRepository.loadXcemroMedia()
            _uiState.update {
                it.copy(
                    mediaItems = items,
                    latestMediaItem = items.firstOrNull()
                )
            }
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val snapshot = _uiState.value
        if (!snapshot.hasCameraPermission) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCameraReady = false) }
            controller.bindCamera(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                lensFacing = snapshot.lensFacing,
                captureMode = snapshot.captureMode,
                aspectRatio = snapshot.aspectRatio,
                flashMode = snapshot.flashMode,
                onZoomChanged = { minZ, maxZ, currentZ ->
                    _uiState.update {
                        it.copy(
                            minZoomRatio = minZ,
                            maxZoomRatio = maxZ,
                            zoomRatio = currentZ
                        )
                    }
                },
                onExposureRangeDetected = { range, currentIdx ->
                    _uiState.update {
                        it.copy(
                            exposureRange = range,
                            exposureIndex = currentIdx
                        )
                    }
                },
                onCapabilityProfileReady = { profile ->
                    _uiState.update {
                        it.copy(
                            capabilityProfile = profile,
                            isCameraReady = true
                        )
                    }
                },
                onCameraError = { errorMsg ->
                    _uiState.update {
                        it.copy(
                            isCameraReady = false,
                            statusMessage = errorMsg
                        )
                    }
                }
            )
        }
    }

    fun setCaptureMode(mode: CaptureMode) {
        val current = _uiState.value
        if (current.recordingState != RecordingState.IDLE) return
        if (current.captureMode == mode) return

        val adjustedFlash = if (mode == CaptureMode.VIDEO && current.flashMode != FlashMode.TORCH) {
            FlashMode.OFF
        } else if (mode == CaptureMode.PHOTO && current.flashMode == FlashMode.TORCH) {
            FlashMode.OFF
        } else {
            current.flashMode
        }

        _uiState.update {
            it.copy(
                captureMode = mode,
                flashMode = adjustedFlash,
                zoomRatio = 1f
            )
        }
    }

    fun toggleLensFacing() {
        val current = _uiState.value
        if (current.recordingState != RecordingState.IDLE) return
        val nextFacing = if (current.lensFacing == CameraLensFacing.BACK) {
            CameraLensFacing.FRONT
        } else {
            CameraLensFacing.BACK
        }
        _uiState.update {
            it.copy(
                lensFacing = nextFacing,
                flashMode = FlashMode.OFF,
                zoomRatio = 1f,
                focusState = FocusIndicatorState()
            )
        }
    }

    fun cycleFlashMode() {
        val current = _uiState.value
        val next = CameraLogic.nextFlashMode(
            current = current.flashMode,
            captureMode = current.captureMode,
            hasHardwareFlash = current.capabilityProfile.hasHardwareFlash,
            lensFacing = current.lensFacing
        )
        _uiState.update { it.copy(flashMode = next) }
        controller.setFlashMode(next, current.capabilityProfile.hasHardwareFlash)
    }

    fun cycleAspectRatio() {
        val current = _uiState.value
        if (current.recordingState != RecordingState.IDLE) return
        val next = when (current.aspectRatio) {
            CameraAspectRatio.FULL -> CameraAspectRatio.RATIO_4_3
            CameraAspectRatio.RATIO_4_3 -> CameraAspectRatio.RATIO_16_9
            CameraAspectRatio.RATIO_16_9 -> CameraAspectRatio.FULL
        }
        _uiState.update { it.copy(aspectRatio = next) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun setZoomRatio(ratio: Float) {
        val state = _uiState.value
        val clamped = CameraLogic.clampZoomRatio(ratio, state.minZoomRatio, state.maxZoomRatio)
        _uiState.update { it.copy(zoomRatio = clamped) }
        controller.setZoomRatio(clamped)
    }

    fun setExposureIndex(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(state.exposureRange.first, state.exposureRange.last)
        _uiState.update { it.copy(exposureIndex = clamped) }
        controller.setExposureIndex(clamped)
    }

    fun tapToFocus(factory: MeteringPointFactory, x: Float, y: Float) {
        controller.focusAtPoint(factory, x, y)
        val trigger = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                focusState = FocusIndicatorState(
                    x = x,
                    y = y,
                    isVisible = true,
                    isLocked = true,
                    triggerId = trigger
                )
            )
        }
        viewModelScope.launch {
            delay(2600L)
            _uiState.update { state ->
                if (state.focusState.triggerId == trigger) {
                    state.copy(focusState = state.focusState.copy(isVisible = false))
                } else {
                    state
                }
            }
        }
    }

    fun updateTargetRotation(rotation: Int) {
        controller.updateTargetRotation(rotation)
    }

    fun capturePhoto() {
        val state = _uiState.value
        if (!state.isCameraReady || state.isCapturingPhoto) return

        val needsScreenFlash = state.lensFacing == CameraLensFacing.FRONT &&
            !state.capabilityProfile.hasHardwareFlash &&
            state.flashMode == FlashMode.ON

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCapturingPhoto = true,
                    isScreenFlashActive = needsScreenFlash
                )
            }

            if (needsScreenFlash) {
                delay(280L) // Allow screen brightness to illuminate face before exposure
            }

            controller.takePhoto(
                lensFacing = state.lensFacing,
                onSaved = {
                    viewModelScope.launch {
                        _uiState.update {
                            it.copy(
                                isCapturingPhoto = false,
                                isScreenFlashActive = false,
                                showShutterFlashScrim = true,
                                statusMessage = "Foto tersimpan ke Galeri"
                            )
                        }
                        refreshGallery()
                        delay(150L)
                        _uiState.update { it.copy(showShutterFlashScrim = false) }
                    }
                },
                onError = { error ->
                    _uiState.update {
                        it.copy(
                            isCapturingPhoto = false,
                            isScreenFlashActive = false,
                            statusMessage = error
                        )
                    }
                }
            )
        }
    }

    fun toggleVideoRecording() {
        val state = _uiState.value
        if (!state.isCameraReady) return

        when (state.recordingState) {
            RecordingState.IDLE -> {
                controller.startVideoRecording(
                    onStateChange = { recState ->
                        _uiState.update {
                            it.copy(
                                recordingState = recState,
                                recordingDurationMs = if (recState == RecordingState.IDLE) 0L else it.recordingDurationMs
                            )
                        }
                    },
                    onDurationTick = { durationMs ->
                        _uiState.update { it.copy(recordingDurationMs = durationMs) }
                    },
                    onSaved = {
                        _uiState.update {
                            it.copy(
                                recordingState = RecordingState.IDLE,
                                recordingDurationMs = 0L,
                                statusMessage = "Video tersimpan ke Galeri"
                            )
                        }
                        refreshGallery()
                    },
                    onError = { msg ->
                        _uiState.update {
                            it.copy(
                                recordingState = RecordingState.IDLE,
                                recordingDurationMs = 0L,
                                statusMessage = msg
                            )
                        }
                    }
                )
            }
            RecordingState.RECORDING, RecordingState.PAUSED -> {
                controller.stopVideoRecording {
                    _uiState.update { it.copy(recordingState = RecordingState.FINALIZING) }
                }
            }
            RecordingState.FINALIZING -> Unit
        }
    }

    fun togglePauseResumeVideo() {
        when (_uiState.value.recordingState) {
            RecordingState.RECORDING -> controller.pauseVideoRecording()
            RecordingState.PAUSED -> controller.resumeVideoRecording()
            else -> Unit
        }
    }

    fun deleteMediaItem(item: MediaItem) {
        viewModelScope.launch {
            when (val result = galleryRepository.deleteMediaItem(item)) {
                is DeleteMediaResult.Deleted -> {
                    refreshGallery()
                    _galleryEvents.emit(GalleryEvent.Message("Media dihapus dari galeri"))
                }
                is DeleteMediaResult.RequiresConfirmation -> {
                    _galleryEvents.emit(GalleryEvent.RequestDeleteConfirmation(result.intentSender))
                }
                is DeleteMediaResult.Failed -> {
                    _galleryEvents.emit(GalleryEvent.Message(result.message))
                }
            }
        }
    }

    suspend fun loadExifDetails(item: MediaItem): MediaExifDetails {
        return galleryRepository.readExifDetails(item)
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        controller.release()
    }
}

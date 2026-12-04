package com.xcemro.camera.camera

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MeteringPointFactory
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.xcemro.camera.model.CameraAspectRatio
import com.xcemro.camera.model.CameraLensFacing
import com.xcemro.camera.model.CaptureMode
import com.xcemro.camera.model.FlashMode
import com.xcemro.camera.model.HardwareCapabilityProfile
import com.xcemro.camera.model.RecordingState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class XcemroCameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var currentRotation: Int = Surface.ROTATION_0

    suspend fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: CameraLensFacing,
        captureMode: CaptureMode,
        aspectRatio: CameraAspectRatio,
        flashMode: FlashMode,
        onZoomChanged: (minZoom: Float, maxZoom: Float, currentZoom: Float) -> Unit,
        onExposureRangeDetected: (IntRange, Int) -> Unit,
        onCapabilityProfileReady: (HardwareCapabilityProfile) -> Unit,
        onCameraError: (String) -> Unit
    ) {
        try {
            val provider = cameraProvider ?: ProcessCameraProvider.getInstance(context).await().also {
                cameraProvider = it
            }

            val selector = selectAvailableCamera(provider, lensFacing)
            val availableCount = provider.availableCameraInfos.size

            val targetAspect = when (aspectRatio) {
                CameraAspectRatio.RATIO_4_3 -> AspectRatio.RATIO_4_3
                CameraAspectRatio.RATIO_16_9, CameraAspectRatio.FULL -> AspectRatio.RATIO_16_9
            }

            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(
                    AspectRatioStrategy(
                        targetAspect,
                        AspectRatioStrategy.FALLBACK_RULE_AUTO
                    )
                )
                .build()

            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(currentRotation)

            applyCamera2Tuning(previewBuilder, isVideo = captureMode == CaptureMode.VIDEO)
            val builtPreview = previewBuilder.build()

            val imageCaptureBuilder = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(currentRotation)
                .setFlashMode(mapImageCaptureFlashMode(flashMode))

            applyCamera2Tuning(imageCaptureBuilder, isVideo = false)
            val builtImageCapture = imageCaptureBuilder.build()

            // Infinix-compatible quality selector: prioritizes FHD -> HD -> SD with safe fallback
            val qualitySelector = QualitySelector.fromOrderedList(
                listOf(Quality.FHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .setExecutor(cameraExecutor)
                .build()
            val builtVideoCapture = VideoCapture.Builder(recorder)
                .setTargetRotation(currentRotation)
                .build()

            provider.unbindAll()

            // Try binding active mode's primary use cases cleanly.
            // On LIMITED/LEGACY Infinix hardware, binding only the active mode's use case avoids
            // stream-combination IllegalArgumentException; if combined fails we fall back automatically.
            val primaryUseCases: List<UseCase> = when (captureMode) {
                CaptureMode.PHOTO -> listOf(builtPreview, builtImageCapture)
                CaptureMode.VIDEO -> listOf(builtPreview, builtVideoCapture)
            }

            var usedFallback = false
            val boundCamera = try {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    *primaryUseCases.toTypedArray()
                )
            } catch (_: IllegalArgumentException) {
                usedFallback = true
                // Safe fallback with default resolution selector for strict MediaTek/Infinix ISP limits
                val fallbackPreview = Preview.Builder().setTargetRotation(currentRotation).build()
                val fallbackUseCase: UseCase = when (captureMode) {
                    CaptureMode.PHOTO -> ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setTargetRotation(currentRotation)
                        .build()
                    CaptureMode.VIDEO -> VideoCapture.withOutput(
                        Recorder.Builder()
                            .setQualitySelector(
                                QualitySelector.from(
                                    Quality.HD,
                                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                                )
                            )
                            .build()
                    )
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, fallbackPreview, fallbackUseCase).also {
                    preview = fallbackPreview
                    if (fallbackUseCase is ImageCapture) imageCapture = fallbackUseCase
                    if (fallbackUseCase is VideoCapture<*>) {
                        @Suppress("UNCHECKED_CAST")
                        videoCapture = fallbackUseCase as VideoCapture<Recorder>
                    }
                }
            }

            val profile = Camera2CapabilityInspector.inspect(
                context = context,
                cameraInfo = boundCamera.cameraInfo,
                availableCameraCount = availableCount
            )
            onCapabilityProfileReady(profile)

            previewView.implementationMode = if (profile.useCompatiblePreviewMode) {
                PreviewView.ImplementationMode.COMPATIBLE
            } else {
                PreviewView.ImplementationMode.PERFORMANCE
            }

            if (!usedFallback) {
                builtPreview.surfaceProvider = previewView.surfaceProvider
                preview = builtPreview
                imageCapture = builtImageCapture
                videoCapture = builtVideoCapture
            } else {
                preview?.surfaceProvider = previewView.surfaceProvider
            }

            camera = boundCamera

            // Apply torch state for video mode if requested and supported
            if (profile.hasHardwareFlash && flashMode == FlashMode.TORCH) {
                boundCamera.cameraControl.enableTorch(true)
            } else {
                boundCamera.cameraControl.enableTorch(false)
            }

            // Observe zoom state
            boundCamera.cameraInfo.zoomState.observe(lifecycleOwner) { state ->
                if (state != null) {
                    onZoomChanged(state.minZoomRatio, state.maxZoomRatio, state.zoomRatio)
                }
            }

            // Exposure compensation range
            val exposureState = boundCamera.cameraInfo.exposureState
            if (exposureState.isExposureCompensationSupported) {
                val range = exposureState.exposureCompensationRange
                onExposureRangeDetected(range.lower..range.upper, exposureState.exposureCompensationIndex)
            } else {
                onExposureRangeDetected(0..0, 0)
            }
        } catch (t: Throwable) {
            onCameraError(t.localizedMessage ?: "Gagal menginisialisasi kamera")
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun <T> applyCamera2Tuning(
        extenderTarget: androidx.camera.core.ExtendableBuilder<T>,
        isVideo: Boolean
    ) {
        val extender = Camera2Interop.Extender(extenderTarget)
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
            CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
        )
        extender.setCaptureRequestOption(
            CaptureRequest.CONTROL_AF_MODE,
            if (isVideo) {
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            } else {
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            }
        )
        if (isVideo) {
            extender.setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
            )
        }
    }

    private fun selectAvailableCamera(
        provider: ProcessCameraProvider,
        lensFacing: CameraLensFacing
    ): CameraSelector {
        val preferred = when (lensFacing) {
            CameraLensFacing.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
            CameraLensFacing.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
        }
        return if (provider.hasCamera(preferred)) {
            preferred
        } else if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
            CameraSelector.DEFAULT_BACK_CAMERA
        } else {
            CameraSelector.DEFAULT_FRONT_CAMERA
        }
    }

    fun updateTargetRotation(rotation: Int) {
        currentRotation = rotation
        imageCapture?.targetRotation = rotation
        videoCapture?.targetRotation = rotation
        preview?.targetRotation = rotation
    }

    fun setZoomRatio(ratio: Float) {
        val currentCamera = camera ?: return
        val zoomState = currentCamera.cameraInfo.zoomState.value
        val clamped = if (zoomState != null) {
            ratio.coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
        } else {
            ratio
        }
        currentCamera.cameraControl.setZoomRatio(clamped)
    }

    fun setExposureIndex(index: Int) {
        val currentCamera = camera ?: return
        val exposureState = currentCamera.cameraInfo.exposureState
        if (exposureState.isExposureCompensationSupported) {
            val range = exposureState.exposureCompensationRange
            currentCamera.cameraControl.setExposureCompensationIndex(
                index.coerceIn(range.lower, range.upper)
            )
        }
    }

    fun setFlashMode(flashMode: FlashMode, hasHardwareFlash: Boolean) {
        imageCapture?.flashMode = mapImageCaptureFlashMode(flashMode)
        if (hasHardwareFlash) {
            camera?.cameraControl?.enableTorch(flashMode == FlashMode.TORCH)
        }
    }

    private fun mapImageCaptureFlashMode(flashMode: FlashMode): Int {
        return when (flashMode) {
            FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON, FlashMode.TORCH -> ImageCapture.FLASH_MODE_ON
        }
    }

    fun focusAtPoint(factory: MeteringPointFactory, x: Float, y: Float) {
        val currentCamera = camera ?: return
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        currentCamera.cameraControl.startFocusAndMetering(action)
    }

    fun takePhoto(
        lensFacing: CameraLensFacing,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError("Kamera foto belum siap")
            return
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US)
            .format(System.currentTimeMillis())
        val fileName = "XCEMRO_IMG_$timestamp.jpg"

        val metadata = ImageCapture.Metadata().apply {
            isReversedHorizontal = (lensFacing == CameraLensFacing.FRONT)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/XCEMRO")
            }
            val outputOptions = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
                .setMetadata(metadata)
                .build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val savedUri = outputFileResults.savedUri
                        if (savedUri != null) {
                            onSaved(savedUri)
                        } else {
                            onError("Foto tersimpan tetapi URI tidak ditemukan")
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onError(exception.localizedMessage ?: "Gagal mengambil foto")
                    }
                }
            )
        } else {
            // Legacy Android 8.0 - 9 (API 26-28) support
            @Suppress("DEPRECATION")
            val dcimDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                "XCEMRO"
            )
            if (!dcimDir.exists()) dcimDir.mkdirs()
            val photoFile = File(dcimDir, fileName)

            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile)
                .setMetadata(metadata)
                .build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        MediaScannerConnection.scanFile(
                            context,
                            arrayOf(photoFile.absolutePath),
                            arrayOf("image/jpeg")
                        ) { _, uri ->
                            onSaved(uri ?: Uri.fromFile(photoFile))
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onError(exception.localizedMessage ?: "Gagal mengambil foto")
                    }
                }
            )
        }
    }

    fun startVideoRecording(
        onStateChange: (RecordingState) -> Unit,
        onDurationTick: (Long) -> Unit,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = videoCapture ?: run {
            onError("Kamera video belum siap")
            return
        }

        if (activeRecording != null) return

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            .format(System.currentTimeMillis())
        val fileName = "XCEMRO_VID_$timestamp.mp4"

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/XCEMRO")
            }
        }

        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
            .setContentValues(contentValues)
            .build()

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        var pendingRecording = capture.output.prepareRecording(context, mediaStoreOutput)
        if (hasAudioPermission) {
            pendingRecording = pendingRecording.withAudioEnabled()
        }

        onStateChange(RecordingState.RECORDING)

        activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    onStateChange(RecordingState.RECORDING)
                }
                is VideoRecordEvent.Status -> {
                    val durationMs = TimeUnit.NANOSECONDS.toMillis(
                        event.recordingStats.recordedDurationNanos
                    )
                    onDurationTick(durationMs)
                }
                is VideoRecordEvent.Pause -> {
                    onStateChange(RecordingState.PAUSED)
                }
                is VideoRecordEvent.Resume -> {
                    onStateChange(RecordingState.RECORDING)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    onStateChange(RecordingState.IDLE)
                    if (!event.hasError()) {
                        onSaved(event.outputResults.outputUri)
                    } else {
                        onError("Perekaman berhenti dengan galat (${event.error})")
                    }
                }
            }
        }
    }

    fun pauseVideoRecording() {
        activeRecording?.pause()
    }

    fun resumeVideoRecording() {
        activeRecording?.resume()
    }

    fun stopVideoRecording(onFinalizing: () -> Unit) {
        val recording = activeRecording ?: return
        onFinalizing()
        recording.stop()
    }

    fun release() {
        activeRecording?.stop()
        activeRecording = null
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
    }
}

package com.xcemro.camera.ui.screens

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.xcemro.camera.model.CameraAspectRatio
import com.xcemro.camera.model.CameraLensFacing
import com.xcemro.camera.model.CameraUiState
import com.xcemro.camera.model.CaptureMode
import com.xcemro.camera.model.FlashMode
import com.xcemro.camera.model.HardwareCapabilityProfile
import com.xcemro.camera.model.RecordingState
import com.xcemro.camera.ui.components.FocusReticleOverlay
import com.xcemro.camera.ui.components.LiquidGlassIconButton
import com.xcemro.camera.ui.components.LiquidGlassPillButton
import com.xcemro.camera.ui.components.LiquidGlassShutterButton
import com.xcemro.camera.ui.components.LiquidGlassSurface
import com.xcemro.camera.ui.components.ModeSwitcherBar
import com.xcemro.camera.ui.components.RecordingStatusPill
import com.xcemro.camera.ui.components.ZoomControlBar
import com.xcemro.camera.ui.theme.XcemroColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
fun CameraScreen(
    uiState: CameraUiState,
    onBindCamera: (androidx.lifecycle.LifecycleOwner, PreviewView) -> Unit,
    onSwitchMode: (CaptureMode) -> Unit,
    onFlipCamera: () -> Unit,
    onCycleFlash: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleGrid: () -> Unit,
    onSetZoom: (Float) -> Unit,
    onSetExposure: (Int) -> Unit,
    onTapToFocus: (androidx.camera.core.MeteringPointFactory, Float, Float) -> Unit,
    onCapturePhoto: () -> Unit,
    onToggleVideoRecording: () -> Unit,
    onTogglePauseResumeVideo: () -> Unit,
    onOpenGallery: () -> Unit,
    onClearStatusMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showZoomSlider by remember { mutableStateOf(false) }
    var showHardwareSheet by remember { mutableStateOf(false) }
    var flipRotationCount by remember { mutableStateOf(0) }

    val flipIconRotation by animateFloatAsState(
        targetValue = flipRotationCount * 180f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "flipRotation"
    )

    // Keep zoom ratio ref fresh for pinch gesture
    var latestZoom by remember { mutableFloatStateOf(uiState.zoomRatio) }
    var latestMinZoom by remember { mutableFloatStateOf(uiState.minZoomRatio) }
    var latestMaxZoom by remember { mutableFloatStateOf(uiState.maxZoomRatio) }
    latestZoom = uiState.zoomRatio
    latestMinZoom = uiState.minZoomRatio
    latestMaxZoom = uiState.maxZoomRatio

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // Rebind CameraX whenever lens, capture mode, aspect ratio, or permission changes
    LaunchedEffect(
        uiState.hasCameraPermission,
        uiState.lensFacing,
        uiState.captureMode,
        uiState.aspectRatio
    ) {
        if (uiState.hasCameraPermission) {
            previewView.implementationMode = if (uiState.capabilityProfile.useCompatiblePreviewMode) {
                PreviewView.ImplementationMode.COMPATIBLE
            } else {
                PreviewView.ImplementationMode.PERFORMANCE
            }
            onBindCamera(lifecycleOwner, previewView)
        }
    }

    // Auto-dismiss transient glass status banner
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(2400L)
            onClearStatusMessage()
        }
    }

    // Configure real pinch-to-zoom & tap-to-focus on PreviewView
    DisposableEffect(previewView) {
        val scaleDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val nextZoom = (latestZoom * detector.scaleFactor)
                        .coerceIn(latestMinZoom, latestMaxZoom)
                    onSetZoom(nextZoom)
                    return true
                }
            }
        )

        val tapDetector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    onTapToFocus(previewView.meteringPointFactory, e.x, e.y)
                    return true
                }
            }
        )

        previewView.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            if (!scaleDetector.isInProgress) {
                tapDetector.onTouchEvent(event)
            }
            true
        }

        onDispose {
            previewView.setOnTouchListener(null)
        }
    }

    val isRecording = uiState.recordingState == RecordingState.RECORDING ||
        uiState.recordingState == RecordingState.PAUSED

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(XcemroColors.ObsidianVoid)
    ) {
        // 1. Live CameraX Preview Surface (Fullscreen or selected Aspect Ratio)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val previewModifier = when (uiState.aspectRatio) {
                CameraAspectRatio.FULL -> Modifier.fillMaxSize()
                CameraAspectRatio.RATIO_4_3 -> Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                CameraAspectRatio.RATIO_16_9 -> Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f)
            }

            Box(
                modifier = previewModifier
                    .clip(
                        if (uiState.aspectRatio == CameraAspectRatio.FULL) {
                            RoundedCornerShape(0.dp)
                        } else {
                            RoundedCornerShape(24.dp)
                        }
                    )
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                if (uiState.showGrid) {
                    RuleOfThirdsGridOverlay(modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Top & bottom subtle obsidian scrims for crisp glass contrast
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.78f)
                        )
                    )
                )
        )

        // 2. Tap-to-Focus Liquid Glass Reticle
        FocusReticleOverlay(
            x = uiState.focusState.x,
            y = uiState.focusState.y,
            visible = uiState.focusState.isVisible
        )

        // 3. Top Control HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val flashIcon = when (uiState.flashMode) {
                    FlashMode.OFF -> Icons.Rounded.FlashOff
                    FlashMode.AUTO -> Icons.Rounded.FlashAuto
                    FlashMode.ON -> Icons.Rounded.FlashOn
                    FlashMode.TORCH -> Icons.Rounded.FlashlightOn
                }
                val flashActive = uiState.flashMode != FlashMode.OFF

                LiquidGlassPillButton(
                    text = if (uiState.lensFacing == CameraLensFacing.FRONT &&
                        !uiState.capabilityProfile.hasHardwareFlash &&
                        uiState.flashMode == FlashMode.ON
                    ) {
                        "SCREEN"
                    } else {
                        uiState.flashMode.label
                    },
                    leadingIcon = flashIcon,
                    isActive = flashActive,
                    activeColor = XcemroColors.AmberFlash,
                    onClick = onCycleFlash
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPillButton(
                        text = uiState.aspectRatio.label,
                        leadingIcon = Icons.Rounded.AspectRatio,
                        isActive = uiState.aspectRatio != CameraAspectRatio.FULL,
                        enabled = !isRecording,
                        onClick = onCycleAspectRatio
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.GridOn,
                        contentDescription = "Grid Komposisi",
                        isActive = uiState.showGrid,
                        size = 40.dp,
                        iconSize = 18.dp,
                        onClick = onToggleGrid
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "Info Kamera2",
                        isActive = showHardwareSheet,
                        size = 40.dp,
                        iconSize = 18.dp,
                        onClick = { showHardwareSheet = true }
                    )
                }
            }

            // Live Recording Timer Pill
            AnimatedVisibility(
                visible = isRecording,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                RecordingStatusPill(
                    durationMs = uiState.recordingDurationMs,
                    recordingState = uiState.recordingState
                )
            }

            // Exposure quick slider appears cleanly while focus reticle is active
            AnimatedVisibility(
                visible = uiState.focusState.isVisible &&
                    uiState.exposureRange.first < uiState.exposureRange.last,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(0.68f),
                    shape = CircleShape,
                    padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = "Exposure",
                            tint = XcemroColors.AmberFlash,
                            modifier = Modifier.size(16.dp)
                        )
                        Slider(
                            value = uiState.exposureIndex.toFloat(),
                            onValueChange = { onSetExposure(it.toInt()) },
                            valueRange = uiState.exposureRange.first.toFloat()..uiState.exposureRange.last.toFloat(),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = XcemroColors.AmberFlash,
                                activeTrackColor = XcemroColors.AmberFlash,
                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                            )
                        )
                    }
                }
            }
        }

        // Transient status toast pill
        AnimatedVisibility(
            visible = uiState.statusMessage != null,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 74.dp)
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                accentColor = XcemroColors.LiquidIceAccent,
                padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = uiState.statusMessage.orEmpty(),
                    color = XcemroColors.LiquidSilver,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 4. Bottom Control HUD (Zoom + Mode Switcher + Gallery / Shutter / Flip)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ZoomControlBar(
                zoomRatio = uiState.zoomRatio,
                minZoom = uiState.minZoomRatio,
                maxZoom = uiState.maxZoomRatio,
                showSlider = showZoomSlider,
                onToggleSlider = { showZoomSlider = !showZoomSlider },
                onZoomSelected = onSetZoom
            )

            AnimatedVisibility(
                visible = !isRecording,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                ModeSwitcherBar(
                    selectedMode = uiState.captureMode,
                    enabled = !isRecording,
                    onSelectMode = onSwitchMode
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Slot: Real Gallery Thumbnail Preview OR Video Pause/Resume while recording
                if (isRecording) {
                    LiquidGlassIconButton(
                        icon = if (uiState.recordingState == RecordingState.PAUSED) {
                            Icons.Rounded.PlayArrow
                        } else {
                            Icons.Rounded.Pause
                        },
                        contentDescription = "Jeda atau Lanjutkan Rekaman",
                        size = 54.dp,
                        iconSize = 24.dp,
                        isActive = uiState.recordingState == RecordingState.PAUSED,
                        activeColor = XcemroColors.AmberFlash,
                        onClick = onTogglePauseResumeVideo
                    )
                } else {
                    GalleryThumbnailButton(
                        latestMedia = uiState.latestMediaItem,
                        onClick = onOpenGallery
                    )
                }

                // Center Slot: Primary Liquid Glass Shutter
                LiquidGlassShutterButton(
                    captureMode = uiState.captureMode,
                    recordingState = uiState.recordingState,
                    isCapturingPhoto = uiState.isCapturingPhoto,
                    isCameraReady = uiState.isCameraReady,
                    onClick = {
                        when (uiState.captureMode) {
                            CaptureMode.PHOTO -> onCapturePhoto()
                            CaptureMode.VIDEO -> onToggleVideoRecording()
                        }
                    }
                )

                // Right Slot: Switch Front / Back Camera
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = "Ganti Kamera Depan / Belakang",
                    size = 54.dp,
                    iconSize = 24.dp,
                    enabled = !isRecording,
                    iconRotationY = flipIconRotation,
                    onClick = {
                        flipRotationCount++
                        onFlipCamera()
                    }
                )
            }
        }

        // 5. Shutter capture flash feedback scrim
        AnimatedVisibility(
            visible = uiState.showShutterFlashScrim,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.42f))
            )
        }

        // 6. Front Camera Screen-Light Fill Flash Overlay (for Infinix models without front LED)
        AnimatedVisibility(
            visible = uiState.isScreenFlashActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFFF8EE))
            )
        }
    }

    if (showHardwareSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHardwareSheet = false },
            sheetState = sheetState,
            containerColor = XcemroColors.ObsidianDeep,
            contentColor = XcemroColors.LiquidSilver
        ) {
            Camera2CapabilitySheet(profile = uiState.capabilityProfile)
        }
    }
}

@Composable
private fun GalleryThumbnailButton(
    latestMedia: com.xcemro.camera.model.MediaItem?,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (latestMedia != null) {
                AsyncImage(
                    model = latestMedia.uri,
                    contentDescription = "Pratinjau Galeri",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (latestMedia.isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = XcemroColors.LiquidSilver,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = "Buka Galeri",
                    tint = XcemroColors.LiquidSilver,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun RuleOfThirdsGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.dp.toPx()
        val lineColor = Color.White.copy(alpha = 0.20f)
        val w = size.width
        val h = size.height

        drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
        drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
        drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
        drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
    }
}

@Composable
private fun Camera2CapabilitySheet(profile: HardwareCapabilityProfile) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "XCEMRO Camera2 Hardware",
            color = XcemroColors.LiquidIceAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
        Text(
            text = "${profile.deviceManufacturer} ${profile.deviceModel}".trim().ifEmpty { "Perangkat Android" },
            color = XcemroColors.LiquidSilver,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            padding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CapabilityRow("Camera ID / Sensor", "#${profile.cameraId} (${profile.availableCameraCount} lensa)")
                CapabilityRow("Camera2 Hardware Level", profile.hardwareLevelLabel)
                CapabilityRow("Board / Chipset", profile.hardwareBoard.ifEmpty { "-" })
                CapabilityRow("Mode Preview Infinix/MTK", if (profile.useCompatiblePreviewMode) "COMPATIBLE (TextureView)" else "PERFORMANCE (SurfaceView)")
                CapabilityRow("Hardware Flash", if (profile.hasHardwareFlash) "Tersedia" else "Tidak Ada (Screen-Flash Aktif)")
                CapabilityRow("Optical / Video Stab", "OIS: ${yesNo(profile.supportsOpticalStabilization)} • EIS: ${yesNo(profile.supportsVideoStabilization)}")
                CapabilityRow("Auto Anti-Banding", yesNo(profile.supportsAutoAntiBanding))
                CapabilityRow("Rentang Zoom", "${profile.minZoomRatio}x – ${profile.maxZoomRatio}x")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = XcemroColors.LiquidMuted, fontSize = 13.sp)
        Text(text = value, color = XcemroColors.LiquidSilver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun yesNo(flag: Boolean): String = if (flag) "Aktif" else "Tidak"

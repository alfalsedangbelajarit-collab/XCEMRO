package com.xcemro.camera.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.CaptureMode
import com.xcemro.camera.model.RecordingState
import com.xcemro.camera.ui.theme.XcemroColors
import kotlin.math.roundToInt

/**
 * Core Liquid Glass Black container:
 * - Translucent obsidian depth layer
 * - Optional frosted blur on backing layer (Android 12+ API 31+) without blurring foreground text/icons
 * - Diagonal specular rim reflection + top-edge liquid glass highlight
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accentColor: Color? = null,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val borderBrush = remember(accentColor) {
        val topHighlight = accentColor?.copy(alpha = 0.72f) ?: XcemroColors.GlassSpecularTop
        val bottomRim = accentColor?.copy(alpha = 0.35f) ?: XcemroColors.GlassSpecularRim
        Brush.linearGradient(
            colors = listOf(
                topHighlight,
                XcemroColors.GlassSpecularMid,
                Color.White.copy(alpha = 0.04f),
                bottomRim
            ),
            start = Offset.Zero,
            end = Offset(300f, 300f)
        )
    }

    val bodyBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                (accentColor ?: Color(0xFF1F2430)).copy(alpha = if (accentColor != null) 0.24f else 0.74f),
                XcemroColors.ObsidianDeep.copy(alpha = 0.84f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bodyBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        // Frosted refractive backing (kept separate from foreground children)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(18.dp)
                    } else {
                        Modifier
                    }
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            (accentColor ?: Color.White).copy(alpha = 0.09f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Top curved glass sheen reflection
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.48f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            XcemroColors.GlassSheenTop,
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier.padding(padding),
            content = content
        )
    }
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    iconSize: Dp = 21.dp,
    isActive: Boolean = false,
    activeColor: Color = XcemroColors.LiquidIceAccent,
    enabled: Boolean = true,
    iconRotationY: Float = 0f
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glassButtonScale"
    )

    val tint by animateColorAsState(
        targetValue = when {
            !enabled -> XcemroColors.LiquidMuted.copy(alpha = 0.4f)
            isActive -> activeColor
            else -> XcemroColors.LiquidSilver
        },
        animationSpec = tween(180),
        label = "glassButtonTint"
    )

    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        shape = CircleShape,
        accentColor = if (isActive) activeColor else null
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        rotationY = iconRotationY
                        cameraDistance = 12f * density
                    }
            )
        }
    }
}

@Composable
fun LiquidGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isActive: Boolean = false,
    activeColor: Color = XcemroColors.LiquidIceAccent,
    enabled: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pillScale"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isActive) activeColor else XcemroColors.LiquidSilver,
        animationSpec = tween(180),
        label = "pillColor"
    )

    LiquidGlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        shape = CircleShape,
        accentColor = if (isActive) activeColor else null,
        padding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
        }
    }
}

@Composable
fun LiquidGlassShutterButton(
    captureMode: CaptureMode,
    recordingState: RecordingState,
    isCapturingPhoto: Boolean,
    isCameraReady: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isRecording = recordingState == RecordingState.RECORDING ||
        recordingState == RecordingState.PAUSED

    val outerScale by animateFloatAsState(
        targetValue = when {
            !isCameraReady -> 0.94f
            isPressed -> 0.90f
            isCapturingPhoto -> 0.93f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shutterOuterScale"
    )

    val coreSize by animateDpAsState(
        targetValue = when {
            isRecording -> 28.dp
            isPressed || isCapturingPhoto -> 54.dp
            else -> 60.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "shutterCoreSize"
    )

    val coreCornerRadius by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 30.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "shutterCoreCorner"
    )

    val coreColor by animateColorAsState(
        targetValue = when {
            captureMode == CaptureMode.VIDEO || isRecording -> XcemroColors.RecordingCrimson
            else -> XcemroColors.LiquidSilver
        },
        animationSpec = tween(220),
        label = "shutterCoreColor"
    )

    val pulseTransition = rememberInfiniteTransition(label = "recordingHalo")
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloAlpha"
    )

    Box(
        modifier = modifier
            .size(84.dp)
            .graphicsLayer {
                scaleX = outerScale
                scaleY = outerScale
            }
            .drawBehind {
                if (isRecording) {
                    drawCircle(
                        color = XcemroColors.RecordingCrimson.copy(alpha = haloAlpha * 0.35f),
                        radius = size.minDimension * 0.56f
                    )
                }
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0x551F2430),
                        Color(0xB8080A0E)
                    )
                )
            )
            .border(
                width = 2.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (isRecording) XcemroColors.RecordingCrimson else Color.White.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.22f),
                        if (isRecording) XcemroColors.RecordingCrimson.copy(alpha = 0.65f) else XcemroColors.LiquidIceAccent.copy(alpha = 0.55f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(
                enabled = isCameraReady && recordingState != RecordingState.FINALIZING,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(coreSize)
                .clip(RoundedCornerShape(coreCornerRadius))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            coreColor,
                            coreColor.copy(alpha = 0.84f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(coreCornerRadius)
                )
        )
    }
}

@Composable
fun ModeSwitcherBar(
    selectedMode: CaptureMode,
    enabled: Boolean,
    onSelectMode: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        padding = PaddingValues(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CaptureMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                val bgAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = tween(220),
                    label = "modeBgAlpha"
                )
                val textColor by animateColorAsState(
                    targetValue = when {
                        isSelected && mode == CaptureMode.VIDEO -> XcemroColors.RecordingCrimson
                        isSelected -> XcemroColors.LiquidSilver
                        else -> XcemroColors.LiquidMuted
                    },
                    animationSpec = tween(200),
                    label = "modeTextColor"
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Color.White.copy(alpha = 0.14f * bgAlpha)
                        )
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 0.8.dp,
                                    color = Color.White.copy(alpha = 0.28f),
                                    shape = CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = enabled) {
                            if (!isSelected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 1.1.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ZoomControlBar(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    showSlider: Boolean,
    onToggleSlider: () -> Unit,
    onZoomSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stops = remember(minZoom, maxZoom) {
        CameraLogic.buildZoomStops(minZoom, maxZoom)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showSlider && maxZoom > minZoom + 0.1f) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth(0.82f),
                shape = RoundedCornerShape(20.dp),
                padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = CameraLogic.formatZoomLabel(minZoom),
                        color = XcemroColors.LiquidMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = zoomRatio.coerceIn(minZoom, maxZoom),
                        onValueChange = onZoomSelected,
                        valueRange = minZoom..maxZoom.coerceAtLeast(minZoom + 0.1f),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = XcemroColors.LiquidSilver,
                            activeTrackColor = XcemroColors.LiquidIceAccent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                        )
                    )
                    Text(
                        text = CameraLogic.formatZoomLabel(maxZoom),
                        color = XcemroColors.LiquidMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        LiquidGlassSurface(
            shape = CircleShape,
            padding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stops.forEach { stop ->
                    val isNearStop = kotlin.math.abs(zoomRatio - stop) < 0.18f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isNearStop) Color.White.copy(alpha = 0.16f) else Color.Transparent
                            )
                            .clickable {
                                if (isNearStop) onToggleSlider() else onZoomSelected(stop)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isNearStop) CameraLogic.formatZoomLabel(zoomRatio) else CameraLogic.formatZoomLabel(stop),
                            color = if (isNearStop) XcemroColors.LiquidIceAccent else XcemroColors.LiquidSilver,
                            fontSize = 12.sp,
                            fontWeight = if (isNearStop) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                if (maxZoom > minZoom + 0.1f) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (showSlider) XcemroColors.LiquidIceAccent.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable(onClick = onToggleSlider)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (showSlider) "−" else "±",
                            color = if (showSlider) XcemroColors.LiquidIceAccent else XcemroColors.LiquidSilver,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FocusReticleOverlay(
    x: Float,
    y: Float,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(200),
        label = "focusAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 1.35f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "focusScale"
    )

    if (alpha > 0.02f) {
        val reticleSize = 72.dp
        Box(
            modifier = modifier
                .offset {
                    IntOffset(
                        x = (x - 36.dp.toPx()).roundToInt(),
                        y = (y - 36.dp.toPx()).roundToInt()
                    )
                }
                .size(reticleSize)
                .alpha(alpha)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            XcemroColors.LiquidIceAccent,
                            Color.White.copy(alpha = 0.7f),
                            XcemroColors.AmberFlash
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(XcemroColors.LiquidIceAccent)
            )
        }
    }
}

@Composable
fun RecordingStatusPill(
    durationMs: Long,
    recordingState: RecordingState,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recDot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recDotAlpha"
    )

    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        accentColor = XcemroColors.RecordingCrimson,
        padding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (recordingState == RecordingState.PAUSED) 1f else dotAlpha)
                    .clip(CircleShape)
                    .background(
                        if (recordingState == RecordingState.PAUSED) {
                            XcemroColors.AmberFlash
                        } else {
                            XcemroColors.RecordingCrimson
                        }
                    )
            )
            Text(
                text = if (recordingState == RecordingState.PAUSED) {
                    "JEDA  ${CameraLogic.formatRecordingDuration(durationMs)}"
                } else {
                    CameraLogic.formatRecordingDuration(durationMs)
                },
                color = XcemroColors.LiquidSilver,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

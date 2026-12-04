package com.xcemro.camera.ui.screens

import android.content.Intent
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.xcemro.camera.model.CameraLogic
import com.xcemro.camera.model.MediaExifDetails
import com.xcemro.camera.model.MediaItem
import com.xcemro.camera.ui.components.LiquidGlassIconButton
import com.xcemro.camera.ui.components.LiquidGlassSurface
import com.xcemro.camera.ui.theme.XcemroColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryPreviewScreen(
    mediaItems: List<MediaItem>,
    onBack: () -> Unit,
    onDeleteItem: (MediaItem) -> Unit,
    onLoadExif: suspend (MediaItem) -> MediaExifDetails,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExifSheet by remember { mutableStateOf(false) }
    var exifDetails by remember { mutableStateOf<MediaExifDetails?>(null) }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { mediaItems.size.coerceAtLeast(1) }
    )

    val currentItem = mediaItems.getOrNull(pagerState.currentPage)

    LaunchedEffect(currentItem?.id, showExifSheet) {
        if (showExifSheet && currentItem != null) {
            exifDetails = onLoadExif(currentItem)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(XcemroColors.ObsidianVoid)
    ) {
        if (mediaItems.isEmpty()) {
            EmptyGalleryState(
                onBack = onBack,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { idx -> mediaItems.getOrNull(idx)?.id ?: idx }
            ) { page ->
                val item = mediaItems[page]
                val isPageActive = pagerState.currentPage == page
                if (item.isVideo) {
                    VideoMediaViewer(
                        item = item,
                        isActive = isPageActive,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ZoomablePhotoViewer(
                        item = item,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Top Glass Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali ke Kamera",
                    onClick = onBack
                )

                if (currentItem != null) {
                    LiquidGlassSurface(
                        shape = CircleShape,
                        padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f, fill = false).padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = currentItem.displayName,
                            color = XcemroColors.LiquidSilver,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Detail Media",
                            size = 42.dp,
                            iconSize = 19.dp,
                            onClick = { showExifSheet = true }
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Bagikan",
                            size = 42.dp,
                            iconSize = 19.dp,
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = currentItem.mimeType
                                    putExtra(Intent.EXTRA_STREAM, currentItem.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Bagikan dari XCEMRO")
                                )
                            }
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus Media",
                            size = 42.dp,
                            iconSize = 19.dp,
                            activeColor = XcemroColors.RecordingCrimson,
                            isActive = false,
                            onClick = { onDeleteItem(currentItem) }
                        )
                    }
                }
            }

            // Bottom Filmstrip Thumbnail Selector
            if (mediaItems.size > 1) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(22.dp),
                    padding = PaddingValues(8.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(mediaItems, key = { _, it -> it.id }) { index, item ->
                            val selected = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) {
                                            XcemroColors.LiquidIceAccent
                                        } else {
                                            Color.White.copy(alpha = 0.16f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            ) {
                                AsyncImage(
                                    model = item.uri,
                                    contentDescription = item.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (item.isVideo) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExifSheet && currentItem != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showExifSheet = false },
            sheetState = sheetState,
            containerColor = XcemroColors.ObsidianDeep,
            contentColor = XcemroColors.LiquidSilver
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DETAIL MEDIA",
                    color = XcemroColors.LiquidIceAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = currentItem.displayName,
                    color = XcemroColors.LiquidSilver,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                exifDetails?.let { details ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        padding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExifRow("Resolusi", details.resolution)
                            ExifRow("Ukuran File", details.fileSizeFormatted)
                            ExifRow("Waktu Pengambilan", details.capturedAt)
                            details.deviceModel?.let { ExifRow("Perangkat", it) }
                            details.aperture?.let { ExifRow("Bukaan (Aperture)", it) }
                            details.exposureTime?.let { ExifRow("Shutter Speed", it) }
                            details.iso?.let { ExifRow("Sensitivitas", it) }
                            details.focalLength?.let { ExifRow("Focal Length", it) }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ZoomablePhotoViewer(
    item: MediaItem,
    modifier: Modifier = Modifier
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .pointerInput(item.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = nextScale
                    offset = if (nextScale > 1.02f) {
                        Offset(offset.x + pan.x, offset.y + pan.y)
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun VideoMediaViewer(
    item: MediaItem,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var durationMs by remember(item.id) { mutableIntStateOf(item.durationMs.toInt().coerceAtLeast(1)) }
    var positionMs by remember(item.id) { mutableIntStateOf(0) }

    val videoView = remember(item.id) {
        VideoView(context).apply {
            setVideoURI(item.uri)
            setOnPreparedListener { mp ->
                durationMs = mp.duration.coerceAtLeast(1)
                mp.isLooping = true
                if (isActive) {
                    start()
                    isPlaying = true
                }
            }
            setOnCompletionListener {
                isPlaying = false
            }
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive && videoView.isPlaying) {
            videoView.pause()
            isPlaying = false
        }
    }

    LaunchedEffect(isPlaying, isActive) {
        while (isPlaying && isActive) {
            positionMs = videoView.currentPosition
            delay(250L)
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            videoView.stopPlayback()
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { videoView },
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    if (videoView.isPlaying) {
                        videoView.pause()
                        isPlaying = false
                    } else {
                        videoView.start()
                        isPlaying = true
                    }
                }
        )

        AnimatedVisibility(
            visible = !isPlaying,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LiquidGlassIconButton(
                icon = Icons.Rounded.PlayArrow,
                contentDescription = "Putar Video",
                size = 72.dp,
                iconSize = 36.dp,
                onClick = {
                    videoView.start()
                    isPlaying = true
                }
            )
        }

        // Liquid Glass Video Scrubber Controls
        LiquidGlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 88.dp)
                .fillMaxWidth(),
            shape = CircleShape,
            padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Jeda" else "Putar",
                    tint = XcemroColors.LiquidSilver,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            if (isPlaying) {
                                videoView.pause()
                                isPlaying = false
                            } else {
                                videoView.start()
                                isPlaying = true
                            }
                        }
                )
                Text(
                    text = CameraLogic.formatRecordingDuration(positionMs.toLong()),
                    color = XcemroColors.LiquidSilver,
                    fontSize = 11.sp
                )
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                    onValueChange = { target ->
                        val ms = target.toInt()
                        positionMs = ms
                        videoView.seekTo(ms)
                    },
                    valueRange = 0f..durationMs.toFloat(),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = XcemroColors.LiquidIceAccent,
                        activeTrackColor = XcemroColors.LiquidIceAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )
                Text(
                    text = CameraLogic.formatRecordingDuration(durationMs.toLong()),
                    color = XcemroColors.LiquidMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun EmptyGalleryState(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        LiquidGlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Kembali",
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
        )
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            padding = PaddingValues(28.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = XcemroColors.LiquidIceAccent,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Galeri XCEMRO Kosong",
                    color = XcemroColors.LiquidSilver,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ambil foto atau rekam video untuk melihatnya di sini.",
                    color = XcemroColors.LiquidMuted,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = XcemroColors.LiquidMuted, fontSize = 13.sp)
        Text(text = value, color = XcemroColors.LiquidSilver, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

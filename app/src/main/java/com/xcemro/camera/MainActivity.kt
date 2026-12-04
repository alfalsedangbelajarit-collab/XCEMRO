package com.xcemro.camera

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xcemro.camera.ui.screens.CameraScreen
import com.xcemro.camera.ui.screens.GalleryPreviewScreen
import com.xcemro.camera.ui.screens.PermissionScreen
import com.xcemro.camera.ui.theme.XcemroTheme
import com.xcemro.camera.viewmodel.CameraViewModel
import com.xcemro.camera.viewmodel.GalleryEvent

class MainActivity : ComponentActivity() {

    private val viewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            XcemroTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var showGallery by remember { mutableStateOf(false) }
                var permissionRequestedOnce by remember { mutableStateOf(false) }

                val requiredPermissions = remember { buildRequiredPermissions() }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    permissionRequestedOnce = true
                    viewModel.refreshPermissions()
                }

                val deleteLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        viewModel.refreshGallery()
                    }
                }

                // Collect MediaStore delete confirmations & messages
                LaunchedEffect(Unit) {
                    viewModel.galleryEvents.collect { event ->
                        when (event) {
                            is GalleryEvent.RequestDeleteConfirmation -> {
                                deleteLauncher.launch(
                                    IntentSenderRequest.Builder(event.intentSender).build()
                                )
                            }
                            is GalleryEvent.Message -> {
                                Toast.makeText(this@MainActivity, event.text, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                // Request permissions on initial launch if camera not yet granted
                LaunchedEffect(uiState.hasCameraPermission) {
                    if (!uiState.hasCameraPermission && !permissionRequestedOnce) {
                        permissionRequestedOnce = true
                        permissionLauncher.launch(requiredPermissions)
                    }
                }

                // Boost screen brightness during front camera Screen-Light Fill Flash
                LaunchedEffect(uiState.isScreenFlashActive) {
                    val params = window.attributes
                    params.screenBrightness = if (uiState.isScreenFlashActive) {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
                    } else {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    window.attributes = params
                }

                // Listen to device orientation so photos/videos save upright even in portrait lock
                DisposableEffect(Unit) {
                    val orientationListener = object : OrientationEventListener(this@MainActivity) {
                        override fun onOrientationChanged(orientation: Int) {
                            if (orientation == ORIENTATION_UNKNOWN) return
                            val rotation = when (orientation) {
                                in 45..134 -> Surface.ROTATION_270
                                in 135..224 -> Surface.ROTATION_180
                                in 225..314 -> Surface.ROTATION_90
                                else -> Surface.ROTATION_0
                            }
                            viewModel.updateTargetRotation(rotation)
                        }
                    }
                    if (orientationListener.canDetectOrientation()) {
                        orientationListener.enable()
                    }
                    onDispose {
                        orientationListener.disable()
                    }
                }

                val permanentlyDenied = !uiState.hasCameraPermission &&
                    permissionRequestedOnce &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.CAMERA
                    )

                Crossfade(
                    targetState = Pair(uiState.hasCameraPermission, showGallery),
                    animationSpec = tween(260),
                    label = "rootScreenTransition"
                ) { (hasCamera, isGalleryOpen) ->
                    when {
                        !hasCamera -> {
                            PermissionScreen(
                                hasCameraPermission = uiState.hasCameraPermission,
                                hasAudioPermission = uiState.hasAudioPermission,
                                hasMediaPermission = uiState.hasMediaReadPermission,
                                permanentlyDenied = permanentlyDenied,
                                onRequestPermissions = {
                                    permissionLauncher.launch(requiredPermissions)
                                },
                                onOpenSettings = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", packageName, null)
                                    )
                                    startActivity(intent)
                                }
                            )
                        }
                        isGalleryOpen -> {
                            GalleryPreviewScreen(
                                mediaItems = uiState.mediaItems,
                                onBack = { showGallery = false },
                                onDeleteItem = viewModel::deleteMediaItem,
                                onLoadExif = viewModel::loadExifDetails
                            )
                        }
                        else -> {
                            CameraScreen(
                                uiState = uiState,
                                onBindCamera = viewModel::bindCamera,
                                onSwitchMode = viewModel::setCaptureMode,
                                onFlipCamera = viewModel::toggleLensFacing,
                                onCycleFlash = viewModel::cycleFlashMode,
                                onCycleAspectRatio = viewModel::cycleAspectRatio,
                                onToggleGrid = viewModel::toggleGrid,
                                onSetZoom = viewModel::setZoomRatio,
                                onSetExposure = viewModel::setExposureIndex,
                                onTapToFocus = viewModel::tapToFocus,
                                onCapturePhoto = viewModel::capturePhoto,
                                onToggleVideoRecording = viewModel::toggleVideoRecording,
                                onTogglePauseResumeVideo = viewModel::togglePauseResumeVideo,
                                onOpenGallery = {
                                    viewModel.refreshGallery()
                                    showGallery = true
                                },
                                onClearStatusMessage = viewModel::clearStatusMessage
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    private fun buildRequiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.READ_MEDIA_IMAGES)
            list.add(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            list.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                list.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        return list.toTypedArray()
    }
}

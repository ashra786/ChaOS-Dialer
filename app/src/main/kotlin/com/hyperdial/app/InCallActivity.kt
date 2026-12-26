package com.hyperdial.app

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.OrientationEventListener
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.util.ContactWallpaperStore
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.telecom.CallManager
import com.hyperdial.app.ui.incall.InCallScreen
import com.hyperdial.app.ui.theme.HyperDialTheme
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    private var pendingCameraAction: (() -> Unit)? = null
    private var orientationListener: OrientationEventListener? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(
                this,
                "Camera permission is required for video calls",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Configure translucent wallpaper window synchronously BEFORE super.onCreate so SurfaceFlinger
        // attaches the real phone wallpaper token on frame 0 (fixes black wallpaper on HyperOS/Android 12–16!).
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.attributes = window.attributes.apply {
            dimAmount = 0f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 72
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setBackgroundBlurRadius(72) }
        }
        super.onCreate(savedInstanceState)
        PhoneNumberHelper.configure(this)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val snapped = ((orientation + 45) / 90 * 90) % 360
                CallManager.setDeviceOrientation(snapped)
            }
        }.also {
            if (it.canDetectOrientation()) it.enable()
        }

        setContent {
            val state by CallManager.uiState.collectAsState()
            val primaryCall = state.primaryCall
            val hasContactImage = !primaryCall?.callingWallpaperUri.isNullOrBlank() ||
                !primaryCall?.photoUri.isNullOrBlank()
            var blurredWallpaper by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
            val wallpaperPalette = remember {
                ContactWallpaperStore.loadPhoneWallpaperPalette(this@InCallActivity)
            }
            val isKeyguardLocked = remember {
                runCatching { getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true }
                    .getOrDefault(false)
            }
            val crossWindowBlurEnabled = remember {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(true)
                } else {
                    false
                }
            }

            LaunchedEffect(hasContactImage) {
                if (!hasContactImage && blurredWallpaper == null) {
                    blurredWallpaper = ContactWallpaperStore.loadBlurredPhoneWallpaper(this@InCallActivity)
                }
            }

            // Show live OS wallpaper when no contact photo/wallpaper is set (zero black dim overlay!)
            val useSystemWallpaperWindow = !hasContactImage && blurredWallpaper == null &&
                primaryCall?.isVideoActive != true
            LaunchedEffect(useSystemWallpaperWindow) {
                if (useSystemWallpaperWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                    window.attributes = window.attributes.apply {
                        dimAmount = 0f
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            blurBehindRadius = 72
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching { window.setBackgroundBlurRadius(72) }
                    }
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching { window.setBackgroundBlurRadius(0) }
                        window.attributes = window.attributes.apply { blurBehindRadius = 0 }
                    }
                    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
                }
            }

            LaunchedEffect(state.primaryCall?.phase) {
                val phase = state.primaryCall?.phase
                if (phase == null || phase == CallPhase.IDLE) {
                    finishAndRemoveTask()
                } else if (phase == CallPhase.DISCONNECTED) {
                    delay(1100L)
                    finishAndRemoveTask()
                }
            }

            HyperDialTheme(darkTheme = true) {
                InCallScreen(
                    state = state,
                    blurredPhoneWallpaper = blurredWallpaper,
                    wallpaperPaletteColors = wallpaperPalette,
                    isKeyguardLocked = isKeyguardLocked,
                    crossWindowBlurEnabled = crossWindowBlurEnabled,
                    useSystemWallpaperWindow = useSystemWallpaperWindow,
                    onAnswerVoice = { CallManager.answerIncomingCall(asVideo = false) },
                    onAnswerVideo = {
                        runWithCameraPermission {
                            CallManager.answerIncomingCall(asVideo = true)
                        }
                    },
                    onDecline = CallManager::declineOrEndPrimaryCall,
                    onDeclineWithMessage = CallManager::declineWithMessage,
                    onEndCall = CallManager::declineOrEndPrimaryCall,
                    onToggleMute = CallManager::toggleMute,
                    onToggleSpeaker = CallManager::toggleSpeaker,
                    onSelectAudioRoute = CallManager::setAudioRoute,
                    onToggleHold = CallManager::toggleHold,
                    onSwapCalls = CallManager::swapCalls,
                    onMergeCalls = CallManager::mergeConference,
                    onPlayDtmf = CallManager::playDtmfTone,
                    onRequestVideoUpgrade = {
                        runWithCameraPermission {
                            CallManager.requestUpgradeToVideo()
                        }
                    },
                    onAcceptVideoUpgrade = {
                        runWithCameraPermission {
                            CallManager.acceptIncomingVideoRequest()
                        }
                    },
                    onDeclineVideoUpgrade = CallManager::declineIncomingVideoRequest,
                    onDowngradeToVoice = CallManager::downgradeToVoiceCall,
                    onToggleCameraEnabled = CallManager::toggleCameraEnabled,
                    onFlipCamera = CallManager::switchFrontBackCamera,
                    onSelectCameraLens = CallManager::selectCameraLens,
                    onZoomChange = CallManager::setZoom,
                    onToggleTorch = CallManager::toggleTorch,
                    onRemoteSurfaceReady = CallManager::setRemoteDisplaySurface,
                    onLocalSurfaceReady = CallManager::setLocalPreviewSurface,
                    onDismissNotice = CallManager::clearVideoNotice,
                    onAddCall = {
                        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { startActivity(dialIntent) }
                    },
                    onOpenContacts = {
                        val mainIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        runCatching { startActivity(mainIntent) }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        orientationListener?.disable()
        orientationListener = null
        super.onDestroy()
    }

    private fun runWithCameraPermission(action: () -> Unit) {
        if (PermissionsHelper.hasCameraPermission(this)) {
            action()
        } else {
            pendingCameraAction = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguard = getSystemService(KeyguardManager::class.java)
            keyguard?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

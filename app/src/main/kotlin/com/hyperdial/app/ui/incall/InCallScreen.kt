package com.hyperdial.app.ui.incall

import android.graphics.SurfaceTexture
import android.telecom.CallAudioState
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import coil.compose.AsyncImage
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.model.CameraLensOption
import com.hyperdial.app.data.model.InCallUiState
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.telecom.CameraLensHelper
import com.hyperdial.app.ui.components.ContactAvatar
import com.hyperdial.app.ui.theme.HyperBlue
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperRed
import com.hyperdial.app.ui.theme.OledBlack
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val DTMF_ROWS = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("*", "0", "#")
)

private val QUICK_SMS_REPLIES = listOf(
    "Can't talk right now. I'll call you back.",
    "I'm in a meeting. Text me?",
    "On my way!"
)

/**
 * HyperOS Frosted-Glass OLED In-Call & Native Carrier Video Call (ViLTE) Screen.
 * Supports mid-call upgrade/downgrade requests, multi-camera switching (front/back,
 * ultrawide, wide, telephoto), zoom slider, and rear torch with low-light indicator.
 * Strictly excludes all call recording / audio capture controls.
 */
@Composable
fun InCallScreen(
    state: InCallUiState,
    blurredPhoneWallpaper: android.graphics.Bitmap? = null,
    wallpaperPaletteColors: List<Int> = emptyList(),
    isKeyguardLocked: Boolean = false,
    crossWindowBlurEnabled: Boolean = true,
    useSystemWallpaperWindow: Boolean = false,
    onAnswerVoice: () -> Unit,
    onAnswerVideo: () -> Unit,
    onDecline: () -> Unit,
    onDeclineWithMessage: (String) -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSelectAudioRoute: (Int) -> Unit,
    onToggleHold: () -> Unit,
    onSwapCalls: () -> Unit,
    onMergeCalls: () -> Unit,
    onPlayDtmf: (Char) -> Unit,
    onRequestVideoUpgrade: () -> Unit,
    onAcceptVideoUpgrade: () -> Unit,
    onDeclineVideoUpgrade: () -> Unit,
    onDowngradeToVoice: () -> Unit,
    onToggleCameraEnabled: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectCameraLens: (CameraLensOption) -> Unit,
    onZoomChange: (Float, Boolean) -> Unit,
    onToggleTorch: () -> Unit,
    onRemoteSurfaceReady: (Surface?) -> Unit,
    onLocalSurfaceReady: (Surface?) -> Unit,
    onDismissNotice: () -> Unit,
    onAddCall: () -> Unit,
    onOpenContacts: () -> Unit
) {
    val call = state.primaryCall
    val view = LocalView.current
    val hideSavedNumbers = remember { DialerPreferences.isHideSavedContactNumbers(view.context) }
    var showKeypad by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var showQuickReply by remember { mutableStateOf(false) }

    val isVideoCallActive = call?.isVideoActive == true &&
        call.phase != CallPhase.RINGING_INCOMING &&
        call.phase != CallPhase.DISCONNECTED

    if (isVideoCallActive) {
        VideoInCallContent(
            state = state,
            onEndCall = onEndCall,
            onToggleMute = onToggleMute,
            onToggleSpeaker = onToggleSpeaker,
            onDowngradeToVoice = onDowngradeToVoice,
            onToggleCameraEnabled = onToggleCameraEnabled,
            onFlipCamera = onFlipCamera,
            onSelectCameraLens = onSelectCameraLens,
            onZoomChange = onZoomChange,
            onToggleTorch = onToggleTorch,
            onRemoteSurfaceReady = onRemoteSurfaceReady,
            onLocalSurfaceReady = onLocalSurfaceReady,
            onDismissNotice = onDismissNotice
        )
    } else {

    val ambientColor = when {
        call?.isSpam == true && call.phase != CallPhase.DISCONNECTED -> HyperRed.copy(alpha = 0.28f)
        call?.phase == CallPhase.RINGING_INCOMING -> HyperGreen.copy(alpha = 0.24f)
        call?.phase == CallPhase.ACTIVE -> HyperBlue.copy(alpha = 0.20f)
        call?.phase == CallPhase.HOLDING -> Color(0xFFFF9F0A).copy(alpha = 0.18f)
        call?.phase == CallPhase.DISCONNECTED -> HyperRed.copy(alpha = 0.22f)
        else -> HyperBlue.copy(alpha = 0.16f)
    }

    val callBackgroundUri = call?.callingWallpaperUri?.takeIf { it.isNotBlank() }
        ?: call?.photoUri?.takeIf { it.isNotBlank() }
    val hasFullScreenCallerPhoto = callBackgroundUri != null
    val hasLiveTranslucentWallpaper = !hasFullScreenCallerPhoto &&
        blurredPhoneWallpaper == null &&
        useSystemWallpaperWindow &&
        !isKeyguardLocked &&
        crossWindowBlurEnabled
    val hasPaletteWallpaperFallback = !hasFullScreenCallerPhoto &&
        blurredPhoneWallpaper == null &&
        !hasLiveTranslucentWallpaper &&
        wallpaperPaletteColors.isNotEmpty()
    val hasBlurredWallpaperFallback = !hasFullScreenCallerPhoto &&
        (blurredPhoneWallpaper != null || hasLiveTranslucentWallpaper || hasPaletteWallpaperFallback)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                when {
                    // Leave fully transparent so SurfaceFlinger's blurred live OS wallpaper shines through!
                    hasLiveTranslucentWallpaper -> Modifier.background(Color.Transparent)
                    hasPaletteWallpaperFallback -> {
                        val c0 = Color(wallpaperPaletteColors[0])
                        val c1 = Color(wallpaperPaletteColors.getOrElse(1) { wallpaperPaletteColors[0] })
                        val c2 = Color(wallpaperPaletteColors.getOrElse(2) { wallpaperPaletteColors[0] })
                        Modifier.background(
                            Brush.verticalGradient(
                                0.0f to c0.copy(alpha = 0.92f),
                                0.50f to c1.copy(alpha = 0.88f),
                                1.0f to c2.copy(alpha = 0.94f)
                            )
                        )
                    }
                    else -> Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(ambientColor, OledBlack, OledBlack),
                            radius = 980f
                        )
                    )
                }
            )
    ) {
        // Layer A: Full-bleed Calling Card wallpaper (crisp by default; blurs while talking only when user enabled per-contact blur toggle)
        if (hasFullScreenCallerPhoto) {
            val shouldBlurPhotoNow = call?.phase == CallPhase.ACTIVE && call.blurCallingWallpaper
            AsyncImage(
                model = callBackgroundUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (shouldBlurPhotoNow) {
                            Modifier.graphicsLayer {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                    renderEffect = android.graphics.RenderEffect
                                        .createBlurEffect(42f, 42f, android.graphics.Shader.TileMode.CLAMP)
                                        .asComposeRenderEffect()
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
            )
            // Soft readability scrim matching Google Phone Calling Card photo (keeps portrait crisp & vibrant!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = if (shouldBlurPhotoNow) 0.50f else 0.44f),
                            0.30f to Color.Black.copy(alpha = if (shouldBlurPhotoNow) 0.30f else 0.12f),
                            0.60f to Color.Black.copy(alpha = if (showKeypad) 0.55f else if (shouldBlurPhotoNow) 0.34f else 0.16f),
                            1.0f to Color.Black.copy(alpha = if (showKeypad) 0.78f else 0.58f)
                        )
                    )
            )
        } else if (blurredPhoneWallpaper != null) {
            // Layer B: Actual pre-blurred phone wallpaper bitmap
            Image(
                bitmap = blurredPhoneWallpaper.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.26f),
                            0.50f to Color.Black.copy(alpha = 0.14f),
                            1.0f to Color.Black.copy(alpha = 0.38f)
                        )
                    )
            )
        } else if (hasPaletteWallpaperFallback) {
            // Layer B2: Soft blurred mesh orbs derived from phone's real WallpaperColors (never pure black!)
            val orb1 = Color(wallpaperPaletteColors[0])
            val orb2 = Color(wallpaperPaletteColors.getOrElse(1) { wallpaperPaletteColors[0] })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb1.copy(alpha = 0.65f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(200f, 380f),
                            radius = 780f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb2.copy(alpha = 0.55f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(920f, 1500f),
                            radius = 920f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.50f to Color.Black.copy(alpha = 0.10f),
                            1.0f to Color.Black.copy(alpha = 0.34f)
                        )
                    )
            )
        } else if (hasLiveTranslucentWallpaper) {
            // Layer C: Whisper-light readability veil over live blurred FLAG_SHOW_WALLPAPER window
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.50f to Color.Black.copy(alpha = 0.10f),
                            1.0f to Color.Black.copy(alpha = 0.34f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            state.secondaryCall?.let { secondary ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC1C1C1E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.7.dp, Color(0x30FFFFFF), RoundedCornerShape(16.dp))
                        .clickable(onClick = onSwapCalls)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = Color(0xFFFF9F0A),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = secondary.displayName,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "On hold · Tap to swap",
                                color = Color(0xFF8E8E93),
                                fontSize = 11.sp
                            )
                        }
                        if (state.canMergeConference) {
                            TextButton(onClick = onMergeCalls) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CallMerge,
                                    contentDescription = null,
                                    tint = HyperBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Merge", color = HyperBlue, fontSize = 13.sp)
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SwapCalls,
                                contentDescription = "Swap calls",
                                tint = HyperBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (showKeypad) 12.dp else if (hasFullScreenCallerPhoto) 40.dp else 56.dp))

            // Frosted rimmed caller avatar (kept for callers without full-screen wallpaper/photo;
            // omitted when a full-screen Calling Card portrait is displayed so it matches Google Phone!)
            val isRingingOrDialing =
                call?.phase == CallPhase.RINGING_INCOMING || call?.phase == CallPhase.DIALING
            val ringColor = when {
                call?.isSpam == true -> HyperRed
                call?.phase == CallPhase.RINGING_INCOMING -> HyperGreen
                else -> HyperBlue
            }
            if (!hasFullScreenCallerPhoto) {
                Box(contentAlignment = Alignment.Center) {
                    if (isRingingOrDialing && !showKeypad) {
                        RingingPulseRings(ringColor = ringColor)
                    }
                    Box(
                        modifier = Modifier
                            .size(if (showKeypad) 74.dp else 132.dp)
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            .border(
                                1.5.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        if (call?.phase == CallPhase.RINGING_INCOMING) {
                                            HyperGreen.copy(alpha = 0.7f)
                                        } else {
                                            Color(0x66FFFFFF)
                                        },
                                        Color(0x18FFFFFF)
                                    )
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ContactAvatar(
                            displayName = call?.displayName ?: "Call",
                            photoUri = call?.photoUri,
                            size = if (showKeypad) 66.dp else 118.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(if (showKeypad) 12.dp else 26.dp))
            }

            if (hasFullScreenCallerPhoto && !showKeypad) {
                Text(
                    text = when (call?.phase) {
                        CallPhase.RINGING_INCOMING -> if (call.isIncomingVideoOffer) "Incoming video call from" else "Incoming call from"
                        CallPhase.DIALING -> "Calling..."
                        CallPhase.HOLDING -> "On hold"
                        CallPhase.DISCONNECTED -> call.disconnectReason ?: "Call ended"
                        else -> call?.locationLabel?.takeIf { it.isNotBlank() } ?: "On call"
                    },
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = call?.displayName ?: "Unknown",
                color = Color.White,
                fontSize = when {
                    showKeypad -> 22.sp
                    hasFullScreenCallerPhoto -> 40.sp
                    else -> 30.sp
                },
                lineHeight = if (hasFullScreenCallerPhoto && !showKeypad) 44.sp else 36.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (call?.isSpam == true) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HyperRed.copy(alpha = 0.22f),
                    modifier = Modifier.border(0.9.dp, HyperRed.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Spam warning",
                            tint = HyperRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (!call.spamReason.isNullOrBlank()) {
                                "SPAM · ${call.spamReason}"
                            } else {
                                "SPAM"
                            },
                            color = Color(0xFFFFB4AE),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (call?.isCarrierCallerId == true) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HyperBlue.copy(alpha = 0.20f),
                    modifier = Modifier.border(0.8.dp, HyperBlue.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = null,
                            tint = HyperBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Network ID",
                            color = Color(0xFFB5D8FF),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (call != null && call.displayName != call.formattedNumber) {
                val showDigits = !(hideSavedNumbers && call.isSavedContact)
                val subtitle = listOfNotNull(
                    if (showDigits) call.formattedNumber else null,
                    call.locationLabel?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = Color(0xFFB5B5BC),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            val statusLabel = when (call?.phase) {
                CallPhase.RINGING_INCOMING -> if (call.isIncomingVideoOffer) {
                    "Incoming video call"
                } else {
                    "Incoming call"
                }
                CallPhase.DIALING -> "Calling..."
                CallPhase.ACTIVE -> PhoneNumberHelper.formatCallTimer(state.durationSeconds)
                CallPhase.HOLDING -> "On hold"
                CallPhase.DISCONNECTING -> "Ending call..."
                CallPhase.DISCONNECTED -> call.disconnectReason ?: "Call ended"
                else -> ""
            }
            Text(
                text = statusLabel,
                color = when {
                    call?.isSpam == true && call.phase == CallPhase.RINGING_INCOMING -> HyperRed
                    call?.phase == CallPhase.RINGING_INCOMING -> HyperGreen
                    call?.phase == CallPhase.HOLDING -> Color(0xFFFF9F0A)
                    call?.phase == CallPhase.DISCONNECTED -> HyperRed
                    else -> Color(0xFFD1D1D6)
                },
                fontSize = if (call?.phase == CallPhase.ACTIVE) 20.sp else 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = if (call?.phase == CallPhase.ACTIVE) 1.5.sp else 0.sp
            )

            Spacer(modifier = Modifier.weight(1f))

            AnimatedContent(
                targetState = call?.phase == CallPhase.RINGING_INCOMING,
                label = "call_controls_mode"
            ) { isIncoming ->
                if (isIncoming) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 28.dp)
                    ) {
                        // Frosted Glass pills ("Reply with message" + optional "Voice" for incoming video)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { showQuickReply = true },
                                shape = RoundedCornerShape(22.dp),
                                color = Color(0xC41C1C1E),
                                modifier = Modifier.border(
                                    0.8.dp,
                                    Color(0x36FFFFFF),
                                    RoundedCornerShape(22.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sms,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Reply with message",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            if (call?.isIncomingVideoOffer == true) {
                                Surface(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onAnswerVoice()
                                    },
                                    shape = RoundedCornerShape(22.dp),
                                    color = Color(0xC41C1C1E),
                                    modifier = Modifier.border(
                                        0.8.dp,
                                        HyperGreen.copy(alpha = 0.55f),
                                        RoundedCornerShape(22.dp)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = "Answer with voice",
                                            tint = HyperGreen,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Voice",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(34.dp))

                        IncomingCallSlider(
                            callKey = call?.id ?: "incoming",
                            isVideoOffer = call?.isIncomingVideoOffer == true,
                            onAnswer = {
                                if (call?.isIncomingVideoOffer == true) {
                                    onAnswerVideo()
                                } else {
                                    onAnswerVoice()
                                }
                            },
                            onDecline = onDecline
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 22.dp)
                    ) {
                        AnimatedVisibility(
                            visible = showKeypad,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color(0xE6161618),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                                    .border(0.7.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (state.dtmfDigits.isNotEmpty()) {
                                        Text(
                                            text = state.dtmfDigits,
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 2.sp,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                    DTMF_ROWS.forEach { row ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            row.forEach { digit ->
                                                Surface(
                                                    onClick = {
                                                        view.performHapticFeedback(
                                                            HapticFeedbackConstants.KEYBOARD_TAP
                                                        )
                                                        onPlayDtmf(digit.first())
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = Color(0xFF262629),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(horizontal = 5.dp)
                                                        .height(48.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = digit,
                                                            color = Color.White,
                                                            fontSize = 22.sp,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(onClick = { showKeypad = false }) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = Color(0xFFAEAEB2)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Hide keypad", color = Color(0xFFAEAEB2))
                                    }
                                }
                            }
                        }

                        if (!showKeypad) {
                            val audioIcon = when {
                                state.isBluetoothActive -> Icons.Rounded.BluetoothAudio
                                state.currentAudioRoute == CallAudioState.ROUTE_WIRED_HEADSET ->
                                    Icons.Rounded.HeadsetMic
                                else -> Icons.AutoMirrored.Rounded.VolumeUp
                            }
                            val audioLabel = when {
                                state.isBluetoothActive -> "Bluetooth"
                                state.currentAudioRoute == CallAudioState.ROUTE_WIRED_HEADSET ->
                                    "Headset"
                                else -> "Speaker"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                InCallGlassTile(
                                    icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    label = "Mute",
                                    isActive = state.isMuted,
                                    onClick = onToggleMute
                                )
                                InCallGlassTile(
                                    icon = Icons.Rounded.Dialpad,
                                    label = "Keypad",
                                    isActive = showKeypad,
                                    onClick = { showKeypad = true }
                                )
                                InCallGlassTile(
                                    icon = audioIcon,
                                    label = audioLabel,
                                    isActive = state.isSpeakerOn || state.isBluetoothActive,
                                    activeGlowColor = HyperBlue,
                                    onClick = {
                                        if (state.isBluetoothAvailable ||
                                            (state.supportedAudioRoutes and CallAudioState.ROUTE_WIRED_HEADSET) != 0
                                        ) {
                                            showAudioPicker = true
                                        } else {
                                            onToggleSpeaker()
                                        }
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                InCallGlassTile(
                                    icon = Icons.Rounded.PersonAdd,
                                    label = "Add call",
                                    isActive = false,
                                    onClick = onAddCall
                                )
                                InCallGlassTile(
                                    icon = if (call?.phase == CallPhase.HOLDING) {
                                        Icons.Rounded.PlayArrow
                                    } else {
                                        Icons.Rounded.Pause
                                    },
                                    label = if (call?.phase == CallPhase.HOLDING) "Resume" else "Hold",
                                    isActive = call?.phase == CallPhase.HOLDING,
                                    activeGlowColor = Color(0xFFFF9F0A),
                                    onClick = onToggleHold
                                )
                                InCallGlassTile(
                                    icon = if (state.canMergeConference) {
                                        Icons.AutoMirrored.Rounded.CallMerge
                                    } else {
                                        Icons.Rounded.Videocam
                                    },
                                    label = when {
                                        state.canMergeConference -> "Merge"
                                        state.isOutgoingVideoRequestPending -> "Requesting…"
                                        else -> "Video call"
                                    },
                                    isActive = state.isOutgoingVideoRequestPending,
                                    activeGlowColor = HyperBlue,
                                    onClick = {
                                        if (state.canMergeConference) {
                                            onMergeCalls()
                                        } else if (!state.isOutgoingVideoRequestPending) {
                                            onRequestVideoUpgrade()
                                        }
                                    }
                                )
                            }

                            if (!state.videoStatusNotice.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    onClick = onDismissNotice,
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xD9242428),
                                    modifier = Modifier.border(0.6.dp, Color(0x30FFFFFF), RoundedCornerShape(14.dp))
                                ) {
                                    Text(
                                        text = state.videoStatusNotice,
                                        color = Color(0xFFE5E5EA),
                                        fontSize = 12.5.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(if (state.videoStatusNotice.isNullOrBlank()) 38.dp else 18.dp))
                        }

                        // Flat Clean Red End Call Button (no drop shadow)
                        Surface(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onEndCall()
                            },
                            shape = CircleShape,
                            color = HyperRed,
                            modifier = Modifier.size(78.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "End call",
                                    tint = Color.White,
                                    modifier = Modifier.size(37.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Receiver-side Mid-Call Video Upgrade Confirmation Dialog
    if (state.incomingVideoRequest != null) {
        AlertDialog(
            onDismissRequest = onDeclineVideoUpgrade,
            containerColor = Color(0xFF1C1C1E),
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(HyperBlue.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = HyperBlue,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Switch to video call?",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "${call?.displayName ?: "The caller"} wants to switch this voice call to a video call. Accept to turn on video, or decline to keep talking on voice.",
                    color = Color(0xFFD1D1D6),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onAcceptVideoUpgrade) {
                    Text("Accept", color = HyperBlue, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = onDeclineVideoUpgrade) {
                    Text("Decline", color = Color(0xFFAEAEB2), fontSize = 15.sp)
                }
            }
        )
    }

    if (showAudioPicker) {
        val routes = buildList {
            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_EARPIECE) != 0) {
                add(Triple(CallAudioState.ROUTE_EARPIECE, "Phone", Icons.Rounded.PhoneInTalk))
            }
            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_SPEAKER) != 0) {
                add(Triple(CallAudioState.ROUTE_SPEAKER, "Speaker", Icons.AutoMirrored.Rounded.VolumeUp))
            }
            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                add(Triple(CallAudioState.ROUTE_BLUETOOTH, "Bluetooth", Icons.Rounded.BluetoothAudio))
            }
            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
                add(Triple(CallAudioState.ROUTE_WIRED_HEADSET, "Headset", Icons.Rounded.HeadsetMic))
            }
        }
        AlertDialog(
            onDismissRequest = { showAudioPicker = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("Audio output", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    routes.forEach { (mask, label, icon) ->
                        val selected = state.currentAudioRoute == mask
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) HyperBlue.copy(alpha = 0.2f) else Color.Transparent
                                )
                                .clickable {
                                    showAudioPicker = false
                                    onSelectAudioRoute(mask)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) HyperBlue else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                color = if (selected) HyperBlue else Color.White,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioPicker = false }) {
                    Text("Close", color = HyperBlue)
                }
            }
        )
    }

    if (showQuickReply) {
        AlertDialog(
            onDismissRequest = { showQuickReply = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("Decline with message", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QUICK_SMS_REPLIES.forEach { reply ->
                        Surface(
                            onClick = {
                                showQuickReply = false
                                onDeclineWithMessage(reply)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2C2C2E),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reply,
                                color = Color.White,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickReply = false }) {
                    Text("Cancel", color = HyperBlue)
                }
            }
        )
    }
}

/**
 * HyperOS-style OLED horizontal slide-to-answer / slide-to-decline control.
 * Pure matrix/alpha/color transitions (zero per-frame RenderEffect rebuilds) for 120fps smoothness.
 */
@Composable
private fun IncomingCallSlider(
    callKey: String,
    isVideoOffer: Boolean,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentOnAnswer by rememberUpdatedState(onAnswer)
    val currentOnDecline by rememberUpdatedState(onDecline)

    val answerColor = if (isVideoOffer) HyperBlue else HyperGreen
    val answerIcon = if (isVideoOffer) Icons.Rounded.Videocam else Icons.Rounded.Call
    val answerLabel = if (isVideoOffer) "Slide to video" else "Slide to answer"

    val dragOffset = remember(callKey) { Animatable(0f) }
    var isDragging by remember(callKey) { mutableStateOf(false) }
    var isCommitted by remember(callKey) { mutableStateOf(false) }
    var crossedThreshold by remember(callKey) { mutableStateOf(false) }

    val idleTransition = rememberInfiniteTransition(label = "incoming_slider_idle")
    val chevronPhase by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_wave"
    )
    val hintNudgeDp by idleTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thumb_hint_nudge"
    )

    val thumbSize = 62.dp
    val trackHeight = 76.dp
    val trackHorizontalPadding = 7.dp
    val commitFraction = 0.76f

    LaunchedEffect(callKey) {
        dragOffset.snapTo(0f)
        isDragging = false
        isCommitted = false
        crossedThreshold = false
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Answer call") {
                        currentOnAnswer()
                        true
                    },
                    CustomAccessibilityAction("Decline call") {
                        currentOnDecline()
                        true
                    }
                )
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight),
            contentAlignment = Alignment.Center
        ) {
            val trackWidthPx = with(density) { maxWidth.toPx() }
            val thumbSizePx = with(density) { thumbSize.toPx() }
            val padPx = with(density) { trackHorizontalPadding.toPx() }
            val maxOffsetPx = ((trackWidthPx - thumbSizePx) / 2f - padPx).coerceAtLeast(1f)
            val nudgePx = if (!isDragging && !isCommitted && abs(dragOffset.value) < 0.5f) {
                with(density) { hintNudgeDp.dp.toPx() }
            } else {
                0f
            }

            val fraction = (dragOffset.value / maxOffsetPx).coerceIn(-1f, 1f)
            val declineProgress = (-fraction).coerceIn(0f, 1f)
            val answerProgress = fraction.coerceIn(0f, 1f)

            val trackTint = when {
                declineProgress > 0.01f -> lerp(Color(0xC21C1C1E), HyperRed.copy(alpha = 0.42f), declineProgress)
                answerProgress > 0.01f -> lerp(Color(0xC21C1C1E), answerColor.copy(alpha = 0.42f), answerProgress)
                else -> Color(0xC21C1C1E)
            }
            val borderTint = when {
                declineProgress > 0.01f -> lerp(Color(0x36FFFFFF), HyperRed.copy(alpha = 0.85f), declineProgress)
                answerProgress > 0.01f -> lerp(Color(0x36FFFFFF), answerColor.copy(alpha = 0.85f), answerProgress)
                else -> Color(0x36FFFFFF)
            }
            val thumbColor = when {
                declineProgress > 0.01f -> lerp(Color.White, HyperRed, (declineProgress * 1.15f).coerceIn(0f, 1f))
                answerProgress > 0.01f -> lerp(Color.White, answerColor, (answerProgress * 1.15f).coerceIn(0f, 1f))
                else -> Color.White
            }
            val thumbIconTint = when {
                declineProgress > 0.35f || answerProgress > 0.35f -> Color.White
                declineProgress > 0.01f -> lerp(Color(0xFF1C1C1E), Color.White, declineProgress / 0.35f)
                answerProgress > 0.01f -> lerp(Color(0xFF1C1C1E), Color.White, answerProgress / 0.35f)
                else -> answerColor
            }

            // Frosted Glass Track
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(trackTint)
                    .border(1.dp, borderTint, CircleShape)
                    .pointerInput(maxOffsetPx) {
                        detectTapGestures { offset ->
                            if (isCommitted) return@detectTapGestures
                            val tapNorm = (offset.x - size.width / 2f) / (size.width / 2f)
                            if (abs(tapNorm) > 0.35f) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                val nudgeTarget = with(density) { 26.dp.toPx() } * if (tapNorm > 0f) 1f else -1f
                                scope.launch {
                                    dragOffset.animateTo(
                                        targetValue = nudgeTarget,
                                        animationSpec = tween(130, easing = FastOutSlowInEasing)
                                    )
                                    dragOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.56f,
                                            stiffness = 400f
                                        )
                                    )
                                }
                            }
                        }
                    }
            )

            // Left Decline Target + sweeping left chevrons
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            val s = 1f + 0.14f * declineProgress
                            scaleX = s
                            scaleY = s
                            alpha = (1f - answerProgress * 0.85f).coerceIn(0.15f, 1f)
                        }
                        .clip(CircleShape)
                        .background(HyperRed.copy(alpha = 0.18f + 0.65f * declineProgress)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "Slide left to decline",
                        tint = if (declineProgress > 0.4f) Color.White else HyperRed,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                SliderChevronWave(
                    pointingRight = false,
                    phase = chevronPhase,
                    color = HyperRed,
                    visibility = ((1f - answerProgress * 1.4f) * (1f - declineProgress * 0.6f)).coerceIn(0f, 1f)
                )
            }

            // Right Answer Target + sweeping right chevrons
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SliderChevronWave(
                    pointingRight = true,
                    phase = chevronPhase,
                    color = answerColor,
                    visibility = ((1f - declineProgress * 1.4f) * (1f - answerProgress * 0.6f)).coerceIn(0f, 1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            val s = 1f + 0.14f * answerProgress
                            scaleX = s
                            scaleY = s
                            alpha = (1f - declineProgress * 0.85f).coerceIn(0.15f, 1f)
                        }
                        .clip(CircleShape)
                        .background(answerColor.copy(alpha = 0.18f + 0.65f * answerProgress)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = answerIcon,
                        contentDescription = "Slide right to answer",
                        tint = if (answerProgress > 0.4f) Color.White else answerColor,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            // Draggable Center Circular Thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset((dragOffset.value + nudgePx).roundToInt(), 0) }
                    .size(thumbSize)
                    .graphicsLayer {
                        val s = if (isDragging) 1.07f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(thumbColor)
                    .pointerInput(maxOffsetPx, isCommitted) {
                        if (isCommitted) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                crossedThreshold = false
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                scope.launch { dragOffset.stop() }
                            },
                            onDragCancel = {
                                isDragging = false
                                crossedThreshold = false
                                scope.launch {
                                    dragOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.62f,
                                            stiffness = 420f
                                        )
                                    )
                                }
                            },
                            onDragEnd = {
                                isDragging = false
                                val finalFraction = dragOffset.value / maxOffsetPx
                                when {
                                    finalFraction >= commitFraction -> {
                                        isCommitted = true
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        scope.launch {
                                            dragOffset.animateTo(
                                                targetValue = maxOffsetPx,
                                                animationSpec = tween(115, easing = FastOutSlowInEasing)
                                            )
                                            currentOnAnswer()
                                        }
                                    }
                                    finalFraction <= -commitFraction -> {
                                        isCommitted = true
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        scope.launch {
                                            dragOffset.animateTo(
                                                targetValue = -maxOffsetPx,
                                                animationSpec = tween(115, easing = FastOutSlowInEasing)
                                            )
                                            currentOnDecline()
                                        }
                                    }
                                    else -> {
                                        crossedThreshold = false
                                        scope.launch {
                                            dragOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.62f,
                                                    stiffness = 420f
                                                )
                                            )
                                        }
                                    }
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragOffset.value + dragAmount).coerceIn(-maxOffsetPx, maxOffsetPx)
                                val nextAbsFraction = abs(next) / maxOffsetPx
                                if (nextAbsFraction >= commitFraction && !crossedThreshold) {
                                    crossedThreshold = true
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                } else if (nextAbsFraction < commitFraction - 0.06f && crossedThreshold) {
                                    crossedThreshold = false
                                }
                                scope.launch { dragOffset.snapTo(next) }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val showDeclineGlyph = fraction < -0.22f
                Icon(
                    imageVector = if (showDeclineGlyph) Icons.Rounded.CallEnd else answerIcon,
                    contentDescription = "Drag left to decline or right to answer",
                    tint = thumbIconTint,
                    modifier = Modifier
                        .size(31.dp)
                        .graphicsLayer {
                            rotationZ = (fraction * 14f).coerceIn(-14f, 14f)
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val dragStatusText = when {
            isCommitted && dragOffset.value > 0f -> "Answering…"
            isCommitted && dragOffset.value < 0f -> "Declining…"
            crossedThreshold && dragOffset.value > 0f -> "Release to answer"
            crossedThreshold && dragOffset.value < 0f -> "Release to decline"
            else -> null
        }
        if (dragStatusText != null) {
            Text(
                text = dragStatusText,
                color = if (dragOffset.value > 0f) answerColor else HyperRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "← Slide to decline",
                    color = Color(0xFFAEAEB2),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$answerLabel →",
                    color = Color(0xFFAEAEB2),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SliderChevronWave(
    pointingRight: Boolean,
    phase: Float,
    color: Color,
    visibility: Float
) {
    if (visibility <= 0.02f) return
    Canvas(
        modifier = Modifier
            .width(30.dp)
            .height(16.dp)
            .graphicsLayer { alpha = visibility }
    ) {
        val count = 3
        val spacing = size.width / count
        val halfH = size.height * 0.36f
        val cy = size.height / 2f
        val strokeWidth = 2.dp.toPx()

        for (i in 0 until count) {
            val logicalIndex = if (pointingRight) i else (count - 1 - i)
            val dist = ((phase * count) - logicalIndex + count) % count
            val alpha = (1f - (dist / count)).coerceIn(0.18f, 0.95f) * (0.35f + 0.65f * (1f - (dist / 1.4f).coerceIn(0f, 1f)))
            val cx = spacing * i + spacing * 0.5f
            val tipDir = if (pointingRight) 1f else -1f
            val wingX = cx - tipDir * (spacing * 0.34f)
            val tipX = cx + tipDir * (spacing * 0.22f)

            val path = Path().apply {
                moveTo(wingX, cy - halfH)
                lineTo(tipX, cy)
                lineTo(wingX, cy + halfH)
            }
            drawPath(
                path = path,
                color = color.copy(alpha = alpha.coerceIn(0.16f, 0.95f)),
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun RingingPulseRings(ringColor: Color) {
    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
    val outerPulseScale = pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_pulse_scale"
    )
    val outerPulseAlpha = pulseTransition.animateFloat(
        initialValue = 0.26f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_pulse_alpha"
    )
    val innerPulseScale = pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_pulse_scale"
    )

    // Pure GPU scale & alpha inside graphicsLayer (zero root InCallScreen recompositions per frame!)
    Box(
        modifier = Modifier
            .size(134.dp)
            .graphicsLayer {
                val s = outerPulseScale.value
                scaleX = s
                scaleY = s
                alpha = outerPulseAlpha.value
            }
            .clip(CircleShape)
            .border(1.2.dp, ringColor, CircleShape)
            .background(ringColor.copy(alpha = 0.45f))
    )
    Box(
        modifier = Modifier
            .size(130.dp)
            .graphicsLayer {
                val s = innerPulseScale.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .border(1.dp, ringColor.copy(alpha = 0.28f), CircleShape)
            .background(ringColor.copy(alpha = 0.08f))
    )
}

@Composable
private fun InCallGlassTile(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeGlowColor: Color = Color.White,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "incall_btn_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(86.dp)
    ) {
        Surface(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
            interactionSource = interaction,
            shape = CircleShape,
            color = if (isActive) activeGlowColor.copy(alpha = 0.34f) else Color(0xBF1C1C1E),
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer {
                    val s = scale.value
                    scaleX = s
                    scaleY = s
                }
                .border(
                    width = if (isActive) 1.2.dp else 0.8.dp,
                    brush = Brush.verticalGradient(
                        if (isActive) {
                            listOf(Color(0xBBFFFFFF), activeGlowColor.copy(alpha = 0.65f))
                        } else {
                            listOf(Color(0x45FFFFFF), Color(0x14FFFFFF))
                        }
                    ),
                    shape = CircleShape
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = if (isActive) Color.White else Color(0xFFAEAEB2),
            fontSize = 12.5.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun VideoInCallContent(
    state: InCallUiState,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onDowngradeToVoice: () -> Unit,
    onToggleCameraEnabled: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectCameraLens: (CameraLensOption) -> Unit,
    onZoomChange: (Float, Boolean) -> Unit,
    onToggleTorch: () -> Unit,
    onRemoteSurfaceReady: (Surface?) -> Unit,
    onLocalSurfaceReady: (Surface?) -> Unit,
    onDismissNotice: () -> Unit
) {
    val call = state.primaryCall
    val view = LocalView.current
    val hideSavedNumbers = remember { DialerPreferences.isHideSavedContactNumbers(view.context) }
    var showZoomSlider by remember { mutableStateOf(false) }
    var pipOffsetX by remember { mutableFloatStateOf(0f) }
    var pipOffsetY by remember { mutableFloatStateOf(0f) }

    val activeLenses = state.activeFacingLenses
    val zoomMaxSafe = state.zoomMax.coerceAtLeast(1.1f)
    var sliderZoom by remember(state.selectedCameraId) {
        mutableFloatStateOf(state.currentZoom.coerceIn(1f, zoomMaxSafe))
    }
    var isScrubbingZoom by remember(state.selectedCameraId) { mutableStateOf(false) }
    val zoomPresets = remember(state.zoomMax, state.isZoomSupported) {
        if (state.isZoomSupported) CameraLensHelper.buildZoomPresets(state.zoomMax) else emptyList()
    }

    LaunchedEffect(state.currentZoom, state.zoomMax, state.selectedCameraId) {
        if (!isScrubbingZoom) {
            sliderZoom = state.currentZoom.coerceIn(1f, zoomMaxSafe)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onRemoteSurfaceReady(null)
            onLocalSurfaceReady(null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Full-bleed remote video TextureView
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            surface = Surface(st)
                            onRemoteSurfaceReady(surface)
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            onRemoteSurfaceReady(null)
                            surface?.release()
                            surface = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle dark top/bottom scrims for crisp readability over live video
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(listOf(Color(0xB8000000), Color.Transparent))
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xDC000000)))
                )
        )

        // Draggable local camera preview PiP (top-right)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 74.dp, end = 16.dp)
                .offset { IntOffset(pipOffsetX.roundToInt(), pipOffsetY.roundToInt()) }
                .size(width = 104.dp, height = 148.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1C1C1E))
                .border(1.dp, Color(0x4DFFFFFF), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        pipOffsetX = (pipOffsetX + dragAmount.x).coerceIn(-680f, 30f)
                        pipOffsetY = (pipOffsetY + dragAmount.y).coerceIn(-40f, 920f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (state.isCameraMuted) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.VideocamOff,
                        contentDescription = "Camera off",
                        tint = Color(0xFFAEAEB2),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Camera off", color = Color(0xFFAEAEB2), fontSize = 10.sp)
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                private var surface: Surface? = null
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    surface = Surface(st)
                                    onLocalSurfaceReady(surface)
                                }
                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    onLocalSurfaceReady(null)
                                    surface?.release()
                                    surface = null
                                    return true
                                }
                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Top Bar: Caller name, live duration timer, Voice-only downgrade pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call?.displayName ?: "Video call",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (call?.phase == CallPhase.ACTIVE) {
                            PhoneNumberHelper.formatCallTimer(state.durationSeconds)
                        } else {
                            "Connecting video…"
                        },
                        color = Color(0xFFD1D1D6),
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp
                    )
                    if (state.isLowLightDetected && !state.isFrontCameraActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xCCFF9F0A)
                        ) {
                            Text(
                                text = "Low light",
                                color = Color.Black,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = onDowngradeToVoice,
                shape = RoundedCornerShape(18.dp),
                color = Color(0xA61C1C1E),
                modifier = Modifier.border(0.7.dp, Color(0x38FFFFFF), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Voice", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Bottom Controls: Status pill + Multi-camera lens switcher + Zoom slider + Control Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!state.videoStatusNotice.isNullOrBlank()) {
                Surface(
                    onClick = onDismissNotice,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xD9242428),
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .border(0.6.dp, Color(0x30FFFFFF), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = state.videoStatusNotice,
                        color = Color(0xFFE5E5EA),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            // Smooth local-state camera zoom panel (throttled Binder IPC prevents IMS VT lag)
            AnimatedVisibility(visible = showZoomSlider && state.isZoomSupported && state.zoomMax > 1.05f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xB81C1C1E))
                        .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (zoomPresets.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            zoomPresets.forEach { preset ->
                                val selected = abs(sliderZoom - preset) < 0.12f
                                val label = if (preset == preset.toInt().toFloat()) {
                                    "${preset.toInt()}x"
                                } else {
                                    String.format(Locale.US, "%.1fx", preset)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) HyperBlue else Color(0x2EFFFFFF))
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            isScrubbingZoom = false
                                            sliderZoom = preset.coerceIn(1f, zoomMaxSafe)
                                            onZoomChange(sliderZoom, true)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1.0x",
                            color = Color(0xFFAEAEB2),
                            fontSize = 11.sp
                        )
                        Slider(
                            value = sliderZoom.coerceIn(1f, zoomMaxSafe),
                            onValueChange = { value ->
                                isScrubbingZoom = true
                                sliderZoom = value
                                onZoomChange(value, false)
                            },
                            onValueChangeFinished = {
                                isScrubbingZoom = false
                                onZoomChange(sliderZoom, true)
                            },
                            valueRange = 1f..zoomMaxSafe,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = HyperBlue,
                                inactiveTrackColor = Color(0x55FFFFFF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1fx", sliderZoom),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 42.dp)
                        )
                    }
                }
            }

            // Real hardware lens pills (e.g. Ultrawide 0.6x / Main 1x / Telephoto 2x, Front 0.8x / 1x)
            if (activeLenses.size > 1 || (state.isZoomSupported && state.zoomMax > 1.05f)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0x99161618),
                    modifier = Modifier
                        .padding(bottom = 14.dp)
                        .border(0.7.dp, Color(0x30FFFFFF), RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeLenses.forEach { lens ->
                            val selected = lens.cameraId == state.selectedCameraId
                            Surface(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onSelectCameraLens(lens)
                                },
                                shape = CircleShape,
                                color = if (selected) Color.White else Color.Transparent,
                                modifier = Modifier.height(32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = lens.label,
                                        color = if (selected) Color.Black else Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (state.isZoomSupported && state.zoomMax > 1.05f) {
                            Surface(
                                onClick = { showZoomSlider = !showZoomSlider },
                                shape = CircleShape,
                                color = if (showZoomSlider) HyperBlue else Color(0x33FFFFFF),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp)
                                ) {
                                    Text(
                                        text = if (showZoomSlider) {
                                            "Done"
                                        } else {
                                            String.format(Locale.US, "%.1fx", sliderZoom)
                                        },
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Frosted Glass Video Control Dock
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xC91C1C1E),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, Color(0x34FFFFFF), RoundedCornerShape(28.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoDockButton(
                        icon = Icons.Rounded.Cameraswitch,
                        label = "Flip",
                        isActive = false,
                        onClick = onFlipCamera
                    )

                    if (!state.isFrontCameraActive && state.isTorchSupported) {
                        VideoDockButton(
                            icon = if (state.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            label = "Torch",
                            isActive = state.isTorchOn || state.isLowLightDetected,
                            activeColor = if (state.isTorchOn) Color(0xFFFFD60A) else Color(0xFFFF9F0A),
                            onClick = onToggleTorch
                        )
                    } else {
                        VideoDockButton(
                            icon = if (state.isCameraMuted) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                            label = "Cam",
                            isActive = state.isCameraMuted,
                            onClick = onToggleCameraEnabled
                        )
                    }

                    VideoDockButton(
                        icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = "Mute",
                        isActive = state.isMuted,
                        onClick = onToggleMute
                    )

                    VideoDockButton(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        label = "Speaker",
                        isActive = state.isSpeakerOn,
                        activeColor = HyperBlue,
                        onClick = onToggleSpeaker
                    )

                    Surface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onEndCall()
                        },
                        shape = CircleShape,
                        color = HyperRed,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "End call",
                                tint = Color.White,
                                modifier = Modifier.size(29.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoDockButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color = Color.White,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
            shape = CircleShape,
            color = if (isActive) activeColor.copy(alpha = 0.28f) else Color(0x33FFFFFF),
            modifier = Modifier.size(50.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) activeColor else Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (isActive) activeColor else Color(0xFFD1D1D6),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

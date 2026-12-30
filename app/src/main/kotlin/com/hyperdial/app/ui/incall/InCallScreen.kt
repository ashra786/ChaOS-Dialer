package com.hyperdial.app.ui.incall

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.SurfaceTexture
import android.telecom.CallAudioState
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
import com.hyperdial.app.data.util.CallNoteSaveDestination
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.NotesIntegrationHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.CameraLensHelper
import com.hyperdial.app.ui.theme.HyperBlue
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperRed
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
    val context = view.context
    val quickResponsesEnabled = remember { DialerPreferences.quickResponsesEnabled.value }
    val quickResponses = remember { DialerPreferences.quickResponses.value }
    val hideSavedNumbers = remember { DialerPreferences.isHideSavedContactNumbers(context) }
    val preCallNotesEnabled = remember { DialerPreferences.preCallNotesEnabled.value }
    var showKeypad by remember { mutableStateOf(false) }
    var showMoreControls by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var showQuickReply by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    val noteLookupNumber = remember(call?.number, call?.formattedNumber, call?.id) {
        call?.number?.takeIf { it.isNotBlank() }
            ?: call?.formattedNumber?.takeIf { it.isNotBlank() }
            ?: call?.id.orEmpty()
    }
    var callNoteText by remember(noteLookupNumber) {
        mutableStateOf(PowerFeaturesStore.getCallNote(context, noteLookupNumber))
    }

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
        val callBackgroundUri = call?.callingWallpaperUri?.takeIf { it.isNotBlank() }
            ?: call?.photoUri?.takeIf { it.isNotBlank() }
        val hasFullScreenCallerPhoto = callBackgroundUri != null
        val isLightDefaultBackground = !hasFullScreenCallerPhoto && blurredPhoneWallpaper == null

        val primaryTextColor = if (isLightDefaultBackground) Color(0xFF111827) else Color.White
        val secondaryTextColor = if (isLightDefaultBackground) Color(0xFF4B5563) else Color(0xCCFFFFFF)
        val subtleCardBg = if (isLightDefaultBackground) Color(0xDEFFFFFF) else Color(0x661C2438)
        val subtleCardBorder = if (isLightDefaultBackground) Color(0x16000000) else Color(0x38FFFFFF)
        val controlInactiveBg = if (isLightDefaultBackground) Color(0xE8FFFFFF) else Color(0x521C2540)
        val controlInactiveBorder = if (isLightDefaultBackground) Color(0x14000000) else Color.Transparent
        val controlInactiveIconTint = if (isLightDefaultBackground) Color(0xFF1F2937) else Color(0xEEFFFFFF)
        val controlActiveBg = if (isLightDefaultBackground) Color(0xFF111827) else Color.White
        val controlActiveIconTint = if (isLightDefaultBackground) Color.White else Color(0xFF172036)
        val controlLabelColor = if (isLightDefaultBackground) Color(0xFF374151) else Color(0xD8FFFFFF)
        val controlLabelActiveColor = if (isLightDefaultBackground) Color(0xFF111827) else Color.White

        // Pre-compute an atmospheric, opaque blurred-wallpaper palette (never pitch black!)
        val meshPalette = remember(wallpaperPaletteColors) {
            buildCallWallpaperMeshPalette(wallpaperPaletteColors)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isLightDefaultBackground) Color(0xFFF3F6FC) else meshPalette.base)
        ) {
            // Layer A: Full-bleed Calling Card wallpaper (crisp by default; blurs while talking only when user enabled per-contact blur toggle)
            if (hasFullScreenCallerPhoto) {
                val shouldBlurPhotoNow = call?.phase == CallPhase.ACTIVE && call.blurCallingWallpaper
                val canGpuBlur = remember(context) {
                    com.hyperdial.app.ui.theme.DevicePerformanceProfile.shouldUseGpuBlur(context)
                }
                val photoBlurEffect = remember(canGpuBlur) {
                    if (canGpuBlur && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        android.graphics.RenderEffect
                            .createBlurEffect(42f, 42f, android.graphics.Shader.TileMode.CLAMP)
                            .asComposeRenderEffect()
                    } else {
                        null
                    }
                }
                AsyncImage(
                    model = callBackgroundUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (shouldBlurPhotoNow && photoBlurEffect != null) {
                                Modifier.graphicsLayer {
                                    renderEffect = photoBlurEffect
                                }
                            } else {
                                Modifier
                            }
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = if (shouldBlurPhotoNow) 0.46f else 0.40f),
                                0.35f to Color.Black.copy(alpha = if (shouldBlurPhotoNow) 0.28f else 0.14f),
                                0.65f to Color.Black.copy(alpha = if (showKeypad) 0.56f else if (shouldBlurPhotoNow) 0.36f else 0.20f),
                                1.0f to Color.Black.copy(alpha = if (showKeypad) 0.78f else 0.58f)
                            )
                        )
                )
            } else if (blurredPhoneWallpaper != null) {
                // Layer B: Real pre-blurred device wallpaper bitmap (100% opaque — zero ghosting!)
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
                                0.0f to Color.Black.copy(alpha = 0.20f),
                                0.50f to Color.Black.copy(alpha = 0.10f),
                                1.0f to Color.Black.copy(alpha = 0.30f)
                            )
                        )
                )
            } else {
                // Layer C: Truly dynamic, continuously flowing & color-shifting light aurora mesh
                // Seamless 16s trigonometric loop — orbs glide across the screen and morph pastel hues at 120fps!
                val auroraTransition = rememberInfiniteTransition(label = "light_aurora")
                val phase by auroraTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = (Math.PI * 2.0).toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 16000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "aurora_phase"
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Smooth normalized weights [0..1] for seamless color morphing
                    val m1 = (kotlin.math.sin(phase) + 1f) * 0.5f
                    val m2 = (kotlin.math.sin(phase + 2.094f) + 1f) * 0.5f
                    val m3 = (kotlin.math.cos(phase + 0.8f) + 1f) * 0.5f
                    val m4 = (kotlin.math.sin(phase * 1.0f + 4.189f) + 1f) * 0.5f

                    val baseTop = lerp(Color(0xFFEEF6FF), Color(0xFFF6F0FF), m1)
                    val baseMid = lerp(Color(0xFFEAF7F4), Color(0xFFFFF2F0), m2)
                    val baseBot = lerp(Color(0xFFF1E9FF), Color(0xFFEAF3FF), m3)

                    val orb1Color = lerp(lerp(Color(0xFF8CC4FF), Color(0xFFA5B4FC), m1), Color(0xFF7CE7DF), m2 * 0.55f)
                    val orb2Color = lerp(lerp(Color(0xFF8AEED2), Color(0xFF9CD8FF), m2), Color(0xFFBDEEC6), m3 * 0.55f)
                    val orb3Color = lerp(lerp(Color(0xFFC8A8FF), Color(0xFFFFBBD6), m3), Color(0xFFD6BCFA), m4 * 0.50f)
                    val orb4Color = lerp(lerp(Color(0xFFFFCAA8), Color(0xFFFFE2A8), m4), Color(0xFFFFBEB8), m1 * 0.50f)

                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to baseTop,
                            0.50f to baseMid,
                            1.0f to baseBot
                        )
                    )
                    // Orb 1: sweeps gracefully across upper half
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(orb1Color.copy(alpha = 0.62f), Color.Transparent),
                            center = Offset(
                                x = w * (0.50f + 0.36f * kotlin.math.cos(phase)),
                                y = h * (0.18f + 0.14f * kotlin.math.sin(phase))
                            ),
                            radius = w * 0.92f
                        )
                    )
                    // Orb 2: drifts opposite across mid-screen
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(orb2Color.copy(alpha = 0.58f), Color.Transparent),
                            center = Offset(
                                x = w * (0.48f + 0.38f * kotlin.math.sin(phase + 1.4f)),
                                y = h * (0.46f + 0.16f * kotlin.math.cos(phase + 0.9f))
                            ),
                            radius = w * 0.90f
                        )
                    )
                    // Orb 3: flows smoothly along lower-left / center-right
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(orb3Color.copy(alpha = 0.60f), Color.Transparent),
                            center = Offset(
                                x = w * (0.45f - 0.34f * kotlin.math.cos(phase + 0.6f)),
                                y = h * (0.78f + 0.13f * kotlin.math.sin(phase + 2.1f))
                            ),
                            radius = w * 0.94f
                        )
                    )
                    // Orb 4: warm accent gliding from lower-right toward center
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(orb4Color.copy(alpha = 0.54f), Color.Transparent),
                            center = Offset(
                                x = w * (0.56f + 0.32f * kotlin.math.sin(phase + 3.6f)),
                                y = h * (0.72f - 0.18f * kotlin.math.cos(phase + 1.7f))
                            ),
                            radius = w * 0.86f
                        )
                    )
                    // Soft luminous pearl veil keeps text & frosted buttons crisp everywhere
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.24f),
                            0.45f to Color.White.copy(alpha = 0.16f),
                            1.0f to Color.White.copy(alpha = 0.10f)
                        )
                    )
                }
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
                        color = if (isLightDefaultBackground) Color(0xE0FFFFFF) else Color(0x55182038),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.7.dp, subtleCardBorder, RoundedCornerShape(16.dp))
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
                                    color = primaryTextColor,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "On hold · Tap to swap",
                                    color = secondaryTextColor,
                                    fontSize = 11.5.sp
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

                // Subtle top call-quality / routing pill so top space feels balanced and intentional
                if (isLightDefaultBackground && state.secondaryCall == null && !showKeypad) {
                    val topBadgeText = when {
                        state.isBluetoothActive -> "Bluetooth audio"
                        state.isSpeakerOn -> "Speakerphone"
                        call?.phase == CallPhase.RINGING_INCOMING -> if (call.isIncomingVideoOffer) "Video call" else "Voice call"
                        else -> "HD Voice"
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0x9EFFFFFF),
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .border(0.75.dp, Color(0x88FFFFFF), CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    state.isBluetoothActive -> Icons.Rounded.BluetoothAudio
                                    state.isSpeakerOn -> Icons.AutoMirrored.Rounded.VolumeUp
                                    else -> Icons.Rounded.PhoneInTalk
                                },
                                contentDescription = null,
                                tint = Color(0xFF334155),
                                modifier = Modifier.size(13.5.dp)
                            )
                            Text(
                                text = topBadgeText,
                                color = Color(0xFF334155),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.2.sp
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        when {
                            showKeypad -> 14.dp
                            state.secondaryCall != null -> 24.dp
                            hasFullScreenCallerPhoto -> 48.dp
                            else -> 36.dp
                        }
                    )
                )

                // Elevated frosted initial avatar with concentric pulsing halo rings on default light background
                if (isLightDefaultBackground && !showKeypad) {
                    val initialChar = remember(call?.displayName) {
                        call?.displayName?.trim()?.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
                    }
                    val ringTransition = rememberInfiniteTransition(label = "avatar_halo")
                    val haloProgress by ringTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = if (call?.phase == CallPhase.RINGING_INCOMING) 1700 else 2800,
                                easing = FastOutSlowInEasing
                            ),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "halo_progress"
                    )
                    val haloTint = when (call?.phase) {
                        CallPhase.RINGING_INCOMING -> if (call.isSpam) HyperRed else HyperGreen
                        CallPhase.HOLDING -> Color(0xFFF59E0B)
                        CallPhase.ACTIVE -> Color(0xFF3B82F6)
                        else -> Color(0xFF6366F1)
                    }
                    Box(
                        modifier = Modifier.size(164.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (call?.phase == CallPhase.RINGING_INCOMING || call?.phase == CallPhase.ACTIVE || call?.phase == CallPhase.DIALING) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val baseR = 56.dp.toPx()
                                val maxExtra = 26.dp.toPx()
                                val r1 = baseR + haloProgress * maxExtra
                                val a1 = (1f - haloProgress) * if (call.phase == CallPhase.RINGING_INCOMING) 0.34f else 0.16f
                                drawCircle(
                                    color = haloTint.copy(alpha = a1),
                                    radius = r1,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                val p2 = (haloProgress + 0.5f) % 1f
                                val r2 = baseR + p2 * maxExtra
                                val a2 = (1f - p2) * if (call.phase == CallPhase.RINGING_INCOMING) 0.24f else 0.10f
                                drawCircle(
                                    color = haloTint.copy(alpha = a2),
                                    radius = r2,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = CircleShape,
                                    ambientColor = haloTint.copy(alpha = 0.25f),
                                    spotColor = haloTint.copy(alpha = 0.22f)
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFFFFFF),
                                            Color(0xFFDDEEFF),
                                            Color(0xFFEDE4FD),
                                            Color(0xFFDCF6EE)
                                        )
                                    )
                                )
                                .border(
                                    width = 2.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White,
                                            Color.White.copy(alpha = 0.55f)
                                        )
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initialChar,
                                color = Color(0xFF111827),
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = call?.displayName ?: "Unknown",
                    color = primaryTextColor,
                    fontSize = when {
                        showKeypad -> 26.sp
                        hasFullScreenCallerPhoto -> 40.sp
                        else -> 38.sp
                    },
                    lineHeight = when {
                        showKeypad -> 30.sp
                        hasFullScreenCallerPhoto -> 44.sp
                        else -> 42.sp
                    },
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (call?.isSpam == true) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HyperRed.copy(alpha = 0.24f),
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
                                color = if (isLightDefaultBackground) Color(0xFFB91C1C) else Color(0xFFFFB4AE),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (call?.isCarrierCallerId == true) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HyperBlue.copy(alpha = 0.22f),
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
                                color = if (isLightDefaultBackground) Color(0xFF1D4ED8) else Color(0xFFB5D8FF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (call != null && call.displayName != call.formattedNumber) {
                    val showDigits = !(hideSavedNumbers && call.isSavedContact)
                    val subtitle = listOfNotNull(
                        if (showDigits) call.formattedNumber else null,
                        call.locationLabel?.takeIf { it.isNotBlank() }
                    ).joinToString(" | ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = secondaryTextColor,
                            fontSize = 16.5.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                val statusLabel = when (call?.phase) {
                    CallPhase.RINGING_INCOMING -> if (call.isIncomingVideoOffer) {
                        "Incoming video call"
                    } else {
                        "Incoming call"
                    }
                    CallPhase.DIALING -> "Dialling"
                    CallPhase.ACTIVE -> PhoneNumberHelper.formatCallTimer(state.durationSeconds)
                    CallPhase.HOLDING -> "On hold"
                    CallPhase.DISCONNECTING -> "Ending call…"
                    CallPhase.DISCONNECTED -> call.disconnectReason ?: "Call ended"
                    else -> ""
                }
                val statusColor = when {
                    call?.isSpam == true && call.phase == CallPhase.RINGING_INCOMING ->
                        if (isLightDefaultBackground) Color(0xFFDC2626) else Color(0xFFFF8A80)
                    call?.phase == CallPhase.RINGING_INCOMING ->
                        if (isLightDefaultBackground) Color(0xFF16A34A) else Color(0xFF8CFFAC)
                    call?.phase == CallPhase.HOLDING ->
                        if (isLightDefaultBackground) Color(0xFFD97706) else Color(0xFFFFC15C)
                    call?.phase == CallPhase.DISCONNECTED ->
                        if (isLightDefaultBackground) Color(0xFFDC2626) else Color(0xFFFF8A80)
                    call?.phase == CallPhase.ACTIVE ->
                        if (isLightDefaultBackground) Color(0xFF111827) else Color.White
                    else -> secondaryTextColor
                }
                val showDot = call?.phase == CallPhase.ACTIVE || call?.phase == CallPhase.RINGING_INCOMING || call?.phase == CallPhase.HOLDING
                Surface(
                    shape = CircleShape,
                    color = if (isLightDefaultBackground) Color(0xCCFFFFFF) else Color(0x38000000),
                    modifier = Modifier.border(
                        0.7.dp,
                        if (isLightDefaultBackground) Color(0x18000000) else Color(0x28FFFFFF),
                        CircleShape
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showDot) {
                            val dotColor = when (call?.phase) {
                                CallPhase.HOLDING -> Color(0xFFF59E0B)
                                CallPhase.RINGING_INCOMING -> if (call.isSpam) HyperRed else HyperGreen
                                else -> HyperGreen
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = if (call?.phase == CallPhase.ACTIVE) 17.5.sp else 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = if (call?.phase == CallPhase.ACTIVE) 1.sp else 0.sp,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }

                // Calm decorative 5-bar animated pulse below status pill during active/ringing calls
                if (isLightDefaultBackground && !showKeypad && (call?.phase == CallPhase.ACTIVE || call?.phase == CallPhase.RINGING_INCOMING)) {
                    val waveTransition = rememberInfiniteTransition(label = "call_wave")
                    val wavePhase by waveTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = (Math.PI * 2).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1500, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "wave_phase"
                    )
                    val waveColor = if (call.phase == CallPhase.RINGING_INCOMING && !call.isSpam) {
                        HyperGreen.copy(alpha = 0.65f)
                    } else if (call.isSpam) {
                        HyperRed.copy(alpha = 0.60f)
                    } else {
                        Color(0xFF3B82F6).copy(alpha = 0.55f)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .width(58.dp)
                            .height(18.dp)
                    ) {
                        val bars = 5
                        val gap = size.width / (bars * 2f - 1f)
                        val barW = gap.coerceAtLeast(3.dp.toPx())
                        for (i in 0 until bars) {
                            val amp = 0.35f + 0.65f * ((kotlin.math.sin(wavePhase + i * 0.9f) + 1f) * 0.5f)
                            val barH = (size.height * amp).coerceAtLeast(4.dp.toPx())
                            val x = i * (gap * 2f)
                            drawRoundRect(
                                color = waveColor,
                                topLeft = Offset(x, (size.height - barH) / 2f),
                                size = androidx.compose.ui.geometry.Size(barW, barH),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }
                }

                // Smart DND Bypass badge (shows only when repeat caller / VIP rang through DND or Silent)
                if (!call?.dndBypassReason.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF30D158).copy(alpha = 0.20f),
                        modifier = Modifier.border(
                            0.8.dp,
                            Color(0xFF30D158).copy(alpha = 0.55f),
                            RoundedCornerShape(14.dp)
                        )
                    ) {
                        Text(
                            text = "DND bypassed · ${call?.dndBypassReason}",
                            color = if (isLightDefaultBackground) Color(0xFF15803D) else Color(0xFFB5FFCA),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.5.dp)
                        )
                    }
                }

                // Pre-Call Floating Context Card (shows last saved note for this caller; tap to edit)
                if (preCallNotesEnabled && callNoteText.isNotBlank() && !showKeypad) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        onClick = { showNotesDialog = true },
                        shape = RoundedCornerShape(18.dp),
                        color = subtleCardBg,
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth(0.90f)
                            .border(0.75.dp, subtleCardBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = "Call note",
                                tint = HyperBlue,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CALL NOTE",
                                    color = if (isLightDefaultBackground) HyperBlue else Color(0xFFA0CFFF),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = callNoteText,
                                    color = primaryTextColor,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Non-overlapping mode switch prevents dual-screen ghosting during incoming -> active transitions
                if (call?.phase == CallPhase.RINGING_INCOMING) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 28.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (quickResponsesEnabled) {
                                Surface(
                                    onClick = { showQuickReply = true },
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (isLightDefaultBackground) Color(0xE6FFFFFF) else Color(0x521B233B),
                                    modifier = Modifier.border(
                                        0.7.dp,
                                        subtleCardBorder,
                                        RoundedCornerShape(22.dp)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sms,
                                            contentDescription = null,
                                            tint = primaryTextColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Reply with message",
                                            color = primaryTextColor,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            if (call.isIncomingVideoOffer) {
                                Surface(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onAnswerVoice()
                                    },
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (isLightDefaultBackground) Color(0xE6FFFFFF) else Color(0x521B233B),
                                    modifier = Modifier.border(
                                        0.8.dp,
                                        HyperGreen.copy(alpha = 0.6f),
                                        RoundedCornerShape(22.dp)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = "Answer with voice",
                                            tint = HyperGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Voice",
                                            color = primaryTextColor,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(34.dp))

                        IncomingCallSlider(
                            callKey = call.id,
                            isVideoOffer = call.isIncomingVideoOffer,
                            isLightBackground = isLightDefaultBackground,
                            onAnswer = {
                                if (call.isIncomingVideoOffer) {
                                    onAnswerVideo()
                                } else {
                                    onAnswerVoice()
                                }
                            },
                            onDecline = onDecline
                        )
                    }
                } else {
                    // Clean translucent rounded frosted glass box (pure clip+background+border — zero inner shadow rectangle!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .then(
                                if (isLightDefaultBackground) {
                                    Modifier
                                        .clip(RoundedCornerShape(36.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color(0xBAFFFFFF),
                                                    Color(0x96FFFFFF)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.95f),
                                                    Color.White.copy(alpha = 0.42f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(36.dp)
                                        )
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = if (isLightDefaultBackground) 24.dp else 0.dp,
                                    bottom = if (isLightDefaultBackground) 24.dp else 26.dp,
                                    start = if (isLightDefaultBackground) 8.dp else 0.dp,
                                    end = if (isLightDefaultBackground) 8.dp else 0.dp
                                )
                        ) {
                        // Status notice sits cleanly above controls (never overlaps buttons/labels!)
                        if (!state.videoStatusNotice.isNullOrBlank()) {
                            Surface(
                                onClick = onDismissNotice,
                                shape = RoundedCornerShape(18.dp),
                                color = if (isLightDefaultBackground) Color(0xE8FFFFFF) else Color(0x701B233A),
                                modifier = Modifier
                                    .padding(bottom = 18.dp)
                                    .border(0.6.dp, subtleCardBorder, RoundedCornerShape(18.dp))
                            ) {
                                Text(
                                    text = state.videoStatusNotice,
                                    color = primaryTextColor,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Single non-overlapping slot prevents keypad exit from pushing Speaker/Hang up downward!
                        AnimatedContent(
                            targetState = showKeypad,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 6 })
                                    .togetherWith(fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 6 })
                                    .using(SizeTransform(clip = false))
                            },
                            contentAlignment = Alignment.BottomCenter,
                            label = "incall_panel_swap"
                        ) { keypadVisible ->
                            if (keypadVisible) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = if (isLightDefaultBackground) Color(0xECFFFFFF) else Color(0xCC182034),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 18.dp)
                                        .border(0.6.dp, subtleCardBorder, RoundedCornerShape(24.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (state.dtmfDigits.isNotEmpty()) {
                                            Text(
                                                text = state.dtmfDigits,
                                                color = primaryTextColor,
                                                fontSize = 23.sp,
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
                                                        color = if (isLightDefaultBackground) Color(0xFFF1F5F9) else Color(0x36FFFFFF),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(horizontal = 5.dp)
                                                            .height(50.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                text = digit,
                                                                color = primaryTextColor,
                                                                fontSize = 23.sp,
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
                                                tint = secondaryTextColor
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Hide keypad", color = secondaryTextColor)
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Expandable "More" row: Hold | Notes | Add call (or Merge when conference available)
                                    AnimatedVisibility(
                                        visible = showMoreControls,
                                        enter = fadeIn(tween(140)) + expandVertically(
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            expandFrom = Alignment.Bottom
                                        ),
                                        exit = fadeOut(tween(110)) + shrinkVertically(
                                            animationSpec = tween(130),
                                            shrinkTowards = Alignment.Bottom
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 26.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            InCallActionButton(
                                                icon = if (call?.phase == CallPhase.HOLDING) {
                                                    Icons.Rounded.PlayArrow
                                                } else {
                                                    Icons.Rounded.Pause
                                                },
                                                label = if (call?.phase == CallPhase.HOLDING) "Resume" else "Hold",
                                                isActive = call?.phase == CallPhase.HOLDING,
                                                activeBgColor = Color(0xE6FF9F0A),
                                                activeIconTint = Color.White,
                                                inactiveBgColor = controlInactiveBg,
                                                inactiveBorderColor = controlInactiveBorder,
                                                inactiveIconTint = controlInactiveIconTint,
                                                labelColor = controlLabelColor,
                                                activeLabelColor = controlLabelActiveColor,
                                                onClick = onToggleHold
                                            )
                                            InCallActionButton(
                                                icon = Icons.Rounded.Description,
                                                label = "Notes",
                                                isActive = callNoteText.isNotBlank(),
                                                activeBgColor = controlActiveBg,
                                                activeIconTint = controlActiveIconTint,
                                                inactiveBgColor = controlInactiveBg,
                                                inactiveBorderColor = controlInactiveBorder,
                                                inactiveIconTint = controlInactiveIconTint,
                                                labelColor = controlLabelColor,
                                                activeLabelColor = controlLabelActiveColor,
                                                onClick = {
                                                    val opened = NotesIntegrationHelper.openDefaultNotesApp(
                                                        context = context,
                                                        rawNumber = noteLookupNumber,
                                                        initialBody = callNoteText,
                                                        contactName = if (call?.isSavedContact == true) call.displayName else null
                                                    )
                                                    if (!opened) {
                                                        showNotesDialog = true
                                                    }
                                                }
                                            )
                                            InCallActionButton(
                                                icon = if (state.canMergeConference) {
                                                    Icons.AutoMirrored.Rounded.CallMerge
                                                } else {
                                                    Icons.Rounded.PersonAdd
                                                },
                                                label = if (state.canMergeConference) "Merge" else "Add call",
                                                isActive = false,
                                                activeBgColor = controlActiveBg,
                                                activeIconTint = controlActiveIconTint,
                                                inactiveBgColor = controlInactiveBg,
                                                inactiveBorderColor = controlInactiveBorder,
                                                inactiveIconTint = controlInactiveIconTint,
                                                labelColor = controlLabelColor,
                                                activeLabelColor = controlLabelActiveColor,
                                                onClick = {
                                                    if (state.canMergeConference) {
                                                        onMergeCalls()
                                                    } else {
                                                        onAddCall()
                                                    }
                                                }
                                            )
                                        }
                                    }

                                    // Row 1 (Stock HyperOS 2-row layout, strictly no Record): Mute | Video call | More
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        InCallActionButton(
                                            icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                            label = "Mute",
                                            isActive = state.isMuted,
                                            activeBgColor = controlActiveBg,
                                            activeIconTint = controlActiveIconTint,
                                            inactiveBgColor = controlInactiveBg,
                                            inactiveBorderColor = controlInactiveBorder,
                                            inactiveIconTint = controlInactiveIconTint,
                                            labelColor = controlLabelColor,
                                            activeLabelColor = controlLabelActiveColor,
                                            onClick = onToggleMute
                                        )
                                        InCallActionButton(
                                            icon = Icons.Rounded.Videocam,
                                            label = if (state.isOutgoingVideoRequestPending) "Requesting…" else "Video call",
                                            isActive = state.isOutgoingVideoRequestPending,
                                            activeBgColor = HyperBlue,
                                            activeIconTint = Color.White,
                                            inactiveBgColor = controlInactiveBg,
                                            inactiveBorderColor = controlInactiveBorder,
                                            inactiveIconTint = controlInactiveIconTint,
                                            labelColor = controlLabelColor,
                                            activeLabelColor = controlLabelActiveColor,
                                            onClick = {
                                                if (!state.isOutgoingVideoRequestPending) {
                                                    onRequestVideoUpgrade()
                                                }
                                            }
                                        )
                                        InCallActionButton(
                                            icon = Icons.Rounded.MoreHoriz,
                                            label = "More",
                                            isActive = showMoreControls,
                                            activeBgColor = controlActiveBg,
                                            activeIconTint = controlActiveIconTint,
                                            inactiveBgColor = controlInactiveBg,
                                            inactiveBorderColor = controlInactiveBorder,
                                            inactiveIconTint = controlInactiveIconTint,
                                            labelColor = controlLabelColor,
                                            activeLabelColor = controlLabelActiveColor,
                                            onClick = { showMoreControls = !showMoreControls }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(30.dp))
                                }
                            }
                        }

                        // Row 2 (Bottom dock row): Speaker | Hang up (red center) | Keypad
                        val audioIcon = when {
                            state.isBluetoothActive -> Icons.Rounded.BluetoothAudio
                            state.currentAudioRoute == CallAudioState.ROUTE_WIRED_HEADSET ->
                                Icons.Rounded.HeadsetMic
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        val audioLabel = when {
                            state.isBluetoothActive -> "Bluetooth"
                            state.currentAudioRoute == CallAudioState.ROUTE_WIRED_HEADSET -> "Headset"
                            else -> "Speaker"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Top
                        ) {
                            InCallActionButton(
                                icon = audioIcon,
                                label = audioLabel,
                                isActive = state.isSpeakerOn || state.isBluetoothActive,
                                showLabel = false,
                                activeBgColor = controlActiveBg,
                                activeIconTint = controlActiveIconTint,
                                inactiveBgColor = controlInactiveBg,
                                inactiveBorderColor = controlInactiveBorder,
                                inactiveIconTint = controlInactiveIconTint,
                                labelColor = controlLabelColor,
                                activeLabelColor = controlLabelActiveColor,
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

                            // Flat Clean Red End Call Button (centered, enlarged slightly for easier reach)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(94.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onEndCall()
                                    },
                                    shape = CircleShape,
                                    color = HyperRed,
                                    modifier = Modifier
                                        .size(78.dp)
                                        .shadow(
                                            elevation = 12.dp,
                                            shape = CircleShape,
                                            ambientColor = HyperRed.copy(alpha = 0.45f),
                                            spotColor = HyperRed.copy(alpha = 0.50f)
                                        )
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

                            InCallActionButton(
                                icon = Icons.Rounded.Dialpad,
                                label = "Keypad",
                                isActive = showKeypad,
                                showLabel = false,
                                activeBgColor = controlActiveBg,
                                activeIconTint = controlActiveIconTint,
                                inactiveBgColor = controlInactiveBg,
                                inactiveBorderColor = controlInactiveBorder,
                                inactiveIconTint = controlInactiveIconTint,
                                labelColor = controlLabelColor,
                                activeLabelColor = controlLabelActiveColor,
                                onClick = {
                                    showMoreControls = false
                                    showKeypad = !showKeypad
                                }
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    if (showNotesDialog) {
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = {
                Text(
                    text = "Call notes",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                OutlinedTextField(
                    value = callNoteText,
                    onValueChange = { callNoteText = it },
                    placeholder = {
                        Text(
                            text = "Write a quick note for this call…",
                            color = Color(0xFF8E8E93)
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = HyperBlue,
                        unfocusedBorderColor = Color(0x40FFFFFF),
                        cursorColor = HyperBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val result = NotesIntegrationHelper.saveCallNoteWithFallback(
                            context = context,
                            rawNumber = noteLookupNumber,
                            noteText = callNoteText,
                            contactName = if (call?.isSavedContact == true) call.displayName else null
                        )
                        showNotesDialog = false
                        val msg = when (result.destination) {
                            CallNoteSaveDestination.CLEARED -> "Note cleared"
                            CallNoteSaveDestination.OPENED_NOTES_APP ->
                                "Saved to ${result.appName ?: "Notes"} (${result.title})"
                            CallNoteSaveDestination.SAVED_LOCALLY ->
                                "Saved in ChaOS Dialer"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save", color = HyperBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    if (callNoteText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                cm?.setPrimaryClip(ClipData.newPlainText("Call note", callNoteText))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Copy", color = Color(0xFFD1D1D6))
                        }
                    }
                    TextButton(onClick = { showNotesDialog = false }) {
                        Text("Close", color = Color(0xFFAEAEB2))
                    }
                }
            }
        )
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
                    val replies = quickResponses.ifEmpty { QUICK_SMS_REPLIES }
                    replies.forEach { reply ->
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
    isLightBackground: Boolean = false,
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

    val thumbSize = 66.dp
    val trackHeight = 80.dp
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

            val baseTrackColor = if (isLightBackground) Color(0xE6FFFFFF) else Color(0xC21C1C1E)
            val baseBorderColor = if (isLightBackground) Color(0x1A000000) else Color(0x36FFFFFF)
            val baseThumbColor = if (isLightBackground) Color(0xFF111827) else Color.White
            val baseThumbIconTint = if (isLightBackground) Color.White else answerColor
            val trackTint = when {
                declineProgress > 0.01f -> lerp(baseTrackColor, HyperRed.copy(alpha = if (isLightBackground) 0.24f else 0.42f), declineProgress)
                answerProgress > 0.01f -> lerp(baseTrackColor, answerColor.copy(alpha = if (isLightBackground) 0.24f else 0.42f), answerProgress)
                else -> baseTrackColor
            }
            val borderTint = when {
                declineProgress > 0.01f -> lerp(baseBorderColor, HyperRed.copy(alpha = 0.85f), declineProgress)
                answerProgress > 0.01f -> lerp(baseBorderColor, answerColor.copy(alpha = 0.85f), answerProgress)
                else -> baseBorderColor
            }
            val thumbColor = when {
                declineProgress > 0.01f -> lerp(baseThumbColor, HyperRed, (declineProgress * 1.15f).coerceIn(0f, 1f))
                answerProgress > 0.01f -> lerp(baseThumbColor, answerColor, (answerProgress * 1.15f).coerceIn(0f, 1f))
                else -> baseThumbColor
            }
            val thumbIconTint = when {
                declineProgress > 0.35f || answerProgress > 0.35f -> Color.White
                declineProgress > 0.01f -> lerp(if (isLightBackground) Color.White else Color(0xFF1C1C1E), Color.White, declineProgress / 0.35f)
                answerProgress > 0.01f -> lerp(if (isLightBackground) Color.White else Color(0xFF1C1C1E), Color.White, answerProgress / 0.35f)
                else -> baseThumbIconTint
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
                val hintColor = if (isLightBackground) Color(0xFF4B5563) else Color(0xFFAEAEB2)
                Text(
                    text = "← Slide to decline",
                    color = hintColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$answerLabel →",
                    color = hintColor,
                    fontSize = 13.sp,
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

private data class CallWallpaperMeshPalette(
    val base: Color,
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val orbTopRight: Color,
    val orbMidRight: Color,
    val orbBottomLeft: Color,
    val orbBottomRight: Color
)

/**
 * Builds an atmospheric, opaque blurred-wallpaper gradient mesh.
 * Uses WallpaperManager.getWallpaperColors() when available and gracefully falls back to a
 * calm slate-blue/indigo/lavender palette so white text & controls always remain legible.
 */
private fun buildCallWallpaperMeshPalette(rawColors: List<Int>): CallWallpaperMeshPalette {
    // Rich luminous midnight-indigo aurora default (never flat black or dull grey)
    val defaultTop = Color(0xFF1F345C)
    val defaultMid = Color(0xFF232C4E)
    val defaultBottom = Color(0xFF1B2444)
    val defaultOrb1 = Color(0xFF3E6CB0)
    val defaultOrb2 = Color(0xFF6B428C)
    val defaultOrb3 = Color(0xFF1E7BA8)
    val defaultOrb4 = Color(0xFF4C3A8F)

    if (rawColors.isEmpty()) {
        return CallWallpaperMeshPalette(
            base = defaultMid,
            top = defaultTop,
            middle = defaultMid,
            bottom = defaultBottom,
            orbTopRight = defaultOrb1,
            orbMidRight = defaultOrb2,
            orbBottomLeft = defaultOrb3,
            orbBottomRight = defaultOrb4
        )
    }

    val c0 = Color(rawColors[0])
    val c1 = Color(rawColors.getOrElse(1) { rawColors[0] })
    val c2 = Color(rawColors.getOrElse(2) { rawColors[0] })
    val anchorDark = Color(0xFF1D2438)

    fun soften(c: Color, mixToDark: Float): Color = lerp(c, anchorDark, mixToDark).copy(alpha = 1f)

    return CallWallpaperMeshPalette(
        base = soften(c1, 0.45f),
        top = soften(c0, 0.34f),
        middle = soften(c1, 0.40f),
        bottom = soften(c2, 0.46f),
        orbTopRight = soften(lerp(c0, defaultOrb1, 0.25f), 0.16f),
        orbMidRight = soften(lerp(c2, defaultOrb2, 0.35f), 0.18f),
        orbBottomLeft = soften(lerp(c0, defaultOrb3, 0.20f), 0.14f),
        orbBottomRight = soften(lerp(c1, defaultOrb4, 0.30f), 0.18f)
    )
}

@Composable
private fun InCallActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    showLabel: Boolean = true,
    activeBgColor: Color = Color.White,
    activeIconTint: Color = Color(0xFF172036),
    inactiveBgColor: Color = Color(0x521C2540),
    inactiveBorderColor: Color = Color.Transparent,
    inactiveIconTint: Color = Color(0xEEFFFFFF),
    labelColor: Color = Color(0xD8FFFFFF),
    activeLabelColor: Color = Color.White,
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
        modifier = Modifier.width(94.dp)
    ) {
        Surface(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
            interactionSource = interaction,
            shape = CircleShape,
            color = if (isActive) activeBgColor else inactiveBgColor,
            modifier = Modifier
                .size(72.dp)
                .then(
                    if (!isActive && inactiveBorderColor != Color.Transparent) {
                        Modifier.border(
                            width = 0.9.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.95f),
                                    inactiveBorderColor
                                )
                            ),
                            shape = CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
                .graphicsLayer {
                    val s = scale.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) activeIconTint else inactiveIconTint,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                color = if (isActive) activeLabelColor else labelColor,
                fontSize = 13.5.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1
            )
        }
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

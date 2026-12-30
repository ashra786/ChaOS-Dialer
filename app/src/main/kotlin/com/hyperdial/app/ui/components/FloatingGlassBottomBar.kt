package com.hyperdial.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.ui.theme.HyperGreenBright
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.ui.theme.HyperGreenDeep
import com.hyperdial.app.ui.theme.HyperTheme
import kotlin.math.roundToInt

private val cachedBlurEffects = java.util.concurrent.ConcurrentHashMap<Int, androidx.compose.ui.graphics.RenderEffect>()

@Composable
fun Modifier.hyperBackdropBlur(radius: Dp): Modifier {
    val context = LocalView.current.context
    val canBlur = remember(context) {
        com.hyperdial.app.ui.theme.DevicePerformanceProfile.shouldUseGpuBlur(context)
    }
    return this.graphicsLayer {
        if (canBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5.dp) {
            val bucketPx = radius.toPx().roundToInt().coerceIn(1, 160)
            if (cachedBlurEffects.size > 16) cachedBlurEffects.clear()
            renderEffect = cachedBlurEffects.getOrPut(bucketPx) {
                android.graphics.RenderEffect
                    .createBlurEffect(bucketPx.toFloat(), bucketPx.toFloat(), android.graphics.Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
        } else {
            renderEffect = null
        }
    }
}

/**
 * Exact stock HyperOS 9-dot circular dialpad icon (measured 19.0×19.0dp ink box on 1236×2750 @ 480dpi).
 * Uses 9 crisp round circles instead of Material's sharp square Apps grid.
 */
@Composable
fun HyperDialpadDotsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 19.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val dotRadius = this.size.width * 0.105f
        val step = (this.size.width - dotRadius * 2f) / 2f
        for (row in 0..2) {
            for (col in 0..2) {
                drawCircle(
                    color = tint,
                    radius = dotRadius,
                    center = Offset(
                        x = dotRadius + col * step,
                        y = dotRadius + row * step
                    )
                )
            }
        }
    }
}

/**
 * Exact stock Xiaomi HyperOS Floating Dock Bar (measured from live 1236×2750 @ 480dpi):
 * - 184×57dp frosted pill with whisper-soft capsule & zero heavy borders
 * - 14dp gap to exact 57×57dp circular dialpad/add FAB
 * - Stock Phone handset for Recents, AccountCircle for Contacts, exact 19×19dp circular 9-dot icon
 * - Celebratory GPU spring pop on dialpad open/close for silky 120fps responsiveness
 */
@Composable
fun FloatingGlassBottomBar(
    pagePosition: Float,
    isDialpadExpanded: Boolean,
    hideRecentsFabDuringFlight: Boolean = false,
    onSelectRecents: () -> Unit,
    onSelectContacts: () -> Unit,
    onDockScrubStart: () -> Unit = {},
    onDockScrub: (Float) -> Unit,
    onDockScrubEnd: (Float, Int) -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val strings = LocalAppStrings.current
    val view = LocalView.current
    val density = LocalDensity.current

    val currentPagePos by androidx.compose.runtime.rememberUpdatedState(pagePosition)
    val currentOnDockScrubStart by androidx.compose.runtime.rememberUpdatedState(onDockScrubStart)
    val currentOnDockScrub by androidx.compose.runtime.rememberUpdatedState(onDockScrub)
    val currentOnDockScrubEnd by androidx.compose.runtime.rememberUpdatedState(onDockScrubEnd)

    var isDraggingDock by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(pagePosition) }
    var dragStartPage by remember { mutableIntStateOf(if (pagePosition < 0.5f) 0 else 1) }
    var lastHalfSide by remember { mutableIntStateOf(if (pagePosition < 0.5f) 0 else 1) }

    val effectivePos = (if (isDraggingDock) dragFraction else pagePosition).coerceIn(0f, 1f)
    val isRecentsSelected = effectivePos < 0.5f

    // Exact measured stock HyperOS dock dimensions
    val pillWidth = 184.dp
    val pillHeight = 57.dp
    val innerHorizontalPad = 3.dp
    val innerVerticalPad = 3.dp
    val baseTabWidth = (pillWidth - innerHorizontalPad * 2) / 2
    val tabWidthPx = with(density) { baseTabWidth.toPx() }.coerceAtLeast(1f)

    // Playful GPU-only FAB choreography: elastic squash-stretch bounce + 90° precision dot-grid swirl + close catch ring
    val fabBounce = remember { Animatable(1f) }
    val fabDotSpin = remember { Animatable(if (isDialpadExpanded) 90f else 0f) }
    val fabCatchRing = remember { Animatable(0f) }
    val neutralBlend = remember {
        Animatable(if (isDialpadExpanded && isRecentsSelected) 1f else 0f)
    }
    var didMountFab by remember { mutableStateOf(false) }
    LaunchedEffect(isDialpadExpanded) {
        if (!didMountFab) {
            didMountFab = true
            return@LaunchedEffect
        }
        launch {
            fabDotSpin.animateTo(
                targetValue = if (isDialpadExpanded) 90f else 0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 330f, visibilityThreshold = 0.05f)
            )
        }
        if (!isDialpadExpanded) {
            // Crisp emerald catch-ring pulse right as the dialpad tucks back inside the FAB
            launch {
                fabCatchRing.snapTo(0f)
                fabCatchRing.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(360, easing = CubicBezierEasing(0.18f, 0.9f, 0.35f, 1f))
                )
                fabCatchRing.snapTo(0f)
            }
        }
        fabBounce.snapTo(if (isDialpadExpanded) 0.78f else 0.72f)
        fabBounce.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.58f, stiffness = 380f, visibilityThreshold = 0.001f)
        )
    }

    val targetNeutral = if ((isDialpadExpanded || hideRecentsFabDuringFlight) && isRecentsSelected) 1f else 0f
    LaunchedEffect(targetNeutral) {
        neutralBlend.animateTo(
            targetValue = targetNeutral,
            animationSpec = tween(220, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f))
        )
    }

    val fabInteraction = remember { MutableInteractionSource() }
    val fabPressed by fabInteraction.collectIsPressedAsState()
    val fabPressScale by animateFloatAsState(
        targetValue = if (fabPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 540f),
        label = "fab_press_scale"
    )

    val showNeutralSlot = (isDialpadExpanded || hideRecentsFabDuringFlight) && isRecentsSelected
    val greenBrush = remember { Brush.linearGradient(listOf(HyperGreenBright, HyperGreen, HyperGreenDeep)) }
    val neutralBrush = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color(0xE6343438), Color(0xEC222226)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFCFFFFFF), Color(0xF6F4F4F6)))
    }
    val fabIconTint = lerpColor(Color.White, if (colors.isDark) Color.White else Color(0xFF141416), neutralBlend.value)

    val pillSurfaceColor = if (colors.isDark) Color(0xE818181C) else Color(0xF8FFFFFF)
    val outerBorder = if (colors.isDark) Color(0x28FFFFFF) else Color(0x10000000)

    Row(
        modifier = modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Exact 184×57dp Draggable Floating Glass Dock Pill
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(pillHeight)
                .then(
                    if (!colors.isDark) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = Color(0x1A000000),
                            spotColor = Color(0x1A000000)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(pillSurfaceColor)
                .border(0.5.dp, outerBorder, CircleShape)
                .pointerInput(tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDraggingDock = true
                            val startPos = currentPagePos.coerceIn(0f, 1f)
                            dragFraction = startPos
                            dragStartPage = if (startPos < 0.5f) 0 else 1
                            lastHalfSide = dragStartPage
                            currentOnDockScrubStart()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (dragFraction + dragAmount / tabWidthPx).coerceIn(0f, 1f)
                            dragFraction = next
                            val side = if (next < 0.5f) 0 else 1
                            if (side != lastHalfSide) {
                                lastHalfSide = side
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            currentOnDockScrub(next)
                        },
                        onDragEnd = {
                            val endFrac = dragFraction
                            val startPage = dragStartPage
                            isDraggingDock = false
                            currentOnDockScrubEnd(endFrac, startPage)
                        },
                        onDragCancel = {
                            val endFrac = dragFraction
                            val startPage = dragStartPage
                            isDraggingDock = false
                            currentOnDockScrubEnd(endFrac, startPage)
                        }
                    )
                }
                .padding(horizontal = innerHorizontalPad, vertical = innerVerticalPad)
        ) {
            // Soft borderless inner capsule matching stock HyperOS dock exactly
            Box(
                modifier = Modifier
                    .offset {
                        val travelPx = baseTabWidth.toPx() * effectivePos
                        IntOffset(x = travelPx.roundToInt().coerceAtLeast(0), y = 0)
                    }
                    .width(baseTabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        if (colors.isDark) Color(0x30FFFFFF) else Color(0x13000000)
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                GlassTabItem(
                    label = strings.recents,
                    selectionFraction = 1f - effectivePos,
                    onClick = {
                        view.playSystemTapSound()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelectRecents()
                    },
                    icon = { tint, iconScale ->
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = strings.recents,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    },
                    modifier = Modifier.weight(1f)
                )

                GlassTabItem(
                    label = strings.contacts,
                    selectionFraction = effectivePos,
                    onClick = {
                        view.playSystemTapSound()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelectContacts()
                    },
                    icon = { tint, iconScale ->
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = strings.contacts,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Exact 57×57dp Circular FAB with swirling 19×19dp circular 9-dot dialpad icon & close catch-ring
        Box(
            modifier = Modifier.size(57.dp),
            contentAlignment = Alignment.Center
        ) {
            val isCatchRingVisible by remember {
                androidx.compose.runtime.derivedStateOf { fabCatchRing.value in 0.005f..0.995f }
            }
            if (isCatchRingVisible) {
                Canvas(modifier = Modifier.size(57.dp)) {
                    val t = fabCatchRing.value.coerceIn(0f, 1f)
                    val baseR = size.minDimension / 2f
                    val r = baseR + baseR * 0.95f * t
                    drawCircle(
                        color = HyperGreenBright.copy(alpha = ((1f - t) * 0.72f).coerceIn(0f, 1f)),
                        radius = r,
                        style = Stroke(width = (3.5.dp.toPx() * (1f - t * 0.7f)).coerceAtLeast(1f))
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(57.dp)
                    .graphicsLayer {
                        val b = fabBounce.value
                        val squashDelta = (1f - b) * 0.42f
                        scaleX = fabPressScale * (b + squashDelta)
                        scaleY = fabPressScale * (b - squashDelta * 0.55f).coerceAtLeast(0.65f)
                    }
                    .then(
                        if (!colors.isDark && showNeutralSlot) {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = Color(0x1A000000),
                                spotColor = Color(0x1A000000)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(greenBrush)
                    .border(
                        width = 0.5.dp,
                        color = if (showNeutralSlot) outerBorder else Color(0x36FFFFFF),
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                        onClick = {
                            view.playSystemTapSound()
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onActionClick()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Smooth GPU alpha crossfade layer from emerald green → floating frosted neutral
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = neutralBlend.value.coerceIn(0f, 1f) }
                        .background(neutralBrush)
                )

                val dialAlpha = (1f - effectivePos).coerceIn(0f, 1f)
                if (dialAlpha > 0.02f) {
                    HyperDialpadDotsIcon(
                        tint = fabIconTint,
                        size = 19.dp,
                        modifier = Modifier.graphicsLayer {
                            alpha = dialAlpha
                            val s = 0.86f + 0.14f * dialAlpha
                            scaleX = s
                            scaleY = s
                            rotationZ = fabDotSpin.value
                        }
                    )
                }

                val addAlpha = effectivePos.coerceIn(0f, 1f)
                if (addAlpha > 0.02f) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New contact",
                        tint = Color.White,
                        modifier = Modifier
                            .size(27.dp)
                            .graphicsLayer {
                                alpha = addAlpha
                                val s = 0.86f + 0.14f * addAlpha
                                scaleX = s
                                scaleY = s
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassTabItem(
    label: String,
    selectionFraction: Float,
    onClick: () -> Unit,
    icon: @Composable (Color, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val activeColor = if (colors.isDark) Color.White else Color.Black
    val inactiveColor = colors.textSecondary
    val clamped = selectionFraction.coerceIn(0f, 1f)
    val tint = lerpColor(inactiveColor, activeColor, clamped)
    val iconScale = 0.96f + 0.04f * clamped

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon(tint, iconScale)
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = if (clamped > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color = Color(
    red = start.red + (end.red - start.red) * fraction,
    green = start.green + (end.green - start.green) * fraction,
    blue = start.blue + (end.blue - start.blue) * fraction,
    alpha = start.alpha + (end.alpha - start.alpha) * fraction
)

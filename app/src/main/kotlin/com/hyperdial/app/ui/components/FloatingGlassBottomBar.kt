package com.hyperdial.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperGreenBright
import com.hyperdial.app.ui.theme.HyperGreenDeep
import com.hyperdial.app.ui.theme.HyperTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

fun Modifier.hyperBackdropBlur(radius: Dp): Modifier = this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5.dp) {
        val px = radius.toPx()
        renderEffect = android.graphics.RenderEffect
            .createBlurEffect(px, px, android.graphics.Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    } else {
        renderEffect = null
    }
}

/**
 * Interactive HyperOS Floating Liquid-Glass Dock + Pure-Circle Saturated Green FAB.
 *
 * Uses pure Box + CircleShape + Canvas shockwave (NO Surface shadowElevation over Transparent!)
 * so there are ZERO octagonal or GPU clip artifacts on HyperOS/Adreno devices.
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

    val pillWidth = 204.dp
    val pillHeight = 58.dp
    val innerHorizontalPad = 4.dp
    val baseTabWidth = (pillWidth - innerHorizontalPad * 2) / 2
    val tabWidthPx = with(density) { baseTabWidth.toPx() }.coerceAtLeast(1f)

    // Refined taut capsule slide (no squishy jelly bulge or excessive stretch)
    val capsuleWidth = baseTabWidth

    val fabInteraction = remember { MutableInteractionSource() }
    val fabPressed by fabInteraction.collectIsPressedAsState()
    val fabPressScale by animateFloatAsState(
        targetValue = if (fabPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 620f),
        label = "fab_press_scale"
    )

    val fabDarkMode = isDialpadExpanded && isRecentsSelected
    val fabBgBrush = if (fabDarkMode) {
        if (colors.isDark) {
            Brush.verticalGradient(listOf(Color(0xE6343438), Color(0xEC222226)))
        } else {
            Brush.verticalGradient(listOf(Color(0xF5FFFFFF), Color(0xF0EAEAEE)))
        }
    } else {
        // High-contrast, rich saturated HyperOS emerald green gradient
        Brush.linearGradient(listOf(HyperGreenBright, HyperGreen, HyperGreenDeep))
    }
    val fabIconTint = if (fabDarkMode && !colors.isDark) Color(0xFF1C1C1E) else Color.White

    val pillSurfaceColor = if (colors.isDark) Color(0xE818181C) else Color(0xF5FFFFFF)
    val borderBrush = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(
                if (isDraggingDock) Color(0x88FFFFFF) else Color(0x52FFFFFF),
                Color(0x18FFFFFF),
                Color(0x2CFFFFFF)
            )
        )
    } else {
        Brush.verticalGradient(listOf(Color(0x24000000), Color(0x12000000)))
    }

    Row(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Draggable Floating Glass Dock Pill
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(pillHeight)
                .then(
                    if (!colors.isDark) {
                        Modifier.shadow(10.dp, RoundedCornerShape(29.dp), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
                    } else {
                        Modifier
                    }
                )
                .clip(RoundedCornerShape(29.dp))
                .background(pillSurfaceColor)
                .border(0.8.dp, borderBrush, RoundedCornerShape(29.dp))
                .pointerInput(tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            // Never jump on touch-down! Start smoothly from wherever the pill currently sits.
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
                .padding(innerHorizontalPad)
        ) {
            // Precision Sliding Indicator Capsule
            Box(
                modifier = Modifier
                    .offset {
                        val travelPx = baseTabWidth.toPx() * effectivePos
                        IntOffset(x = travelPx.roundToInt().coerceAtLeast(0), y = 0)
                    }
                    .width(capsuleWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(25.dp))
                    .background(
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(
                                    Color(0x3DFFFFFF),
                                    Color(0x21FFFFFF)
                                )
                            } else {
                                listOf(Color(0x22000000), Color(0x12000000))
                            }
                        )
                    )
                    .border(
                        0.65.dp,
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color(0x52FFFFFF), Color(0x16FFFFFF))
                            } else {
                                listOf(Color(0x20000000), Color(0x0C000000))
                            }
                        ),
                        RoundedCornerShape(25.dp)
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                GlassTabItem(
                    label = "Recents",
                    selectionFraction = 1f - effectivePos,
                    onClick = {
                        view.playSystemTapSound()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelectRecents()
                    },
                    icon = { tint, iconScale ->
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = "Recents",
                            tint = tint,
                            modifier = Modifier
                                .size(21.dp)
                                .scale(iconScale)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )

                GlassTabItem(
                    label = "Contacts",
                    selectionFraction = effectivePos,
                    onClick = {
                        view.playSystemTapSound()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelectContacts()
                    },
                    icon = { tint, iconScale ->
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Contacts",
                            tint = tint,
                            modifier = Modifier
                                .size(21.dp)
                                .scale(iconScale)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Pure circular FAB (shows neutral 3x3 grid slot cleanly while green orb flies during morph!)
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            val showNeutralSlot = (isDialpadExpanded || hideRecentsFabDuringFlight) && isRecentsSelected
            val slotBrush = if (showNeutralSlot) {
                if (colors.isDark) {
                    Brush.verticalGradient(listOf(Color(0xE6343438), Color(0xEC222226)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xF5FFFFFF), Color(0xF0EAEAEE)))
                }
            } else {
                fabBgBrush
            }
            val slotIconTint = if (showNeutralSlot && !colors.isDark) Color(0xFF1C1C1E) else Color.White

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .scale(fabPressScale)
                    .then(
                        if (!colors.isDark && showNeutralSlot) {
                            Modifier.shadow(8.dp, CircleShape, ambientColor = Color(0x20000000), spotColor = Color(0x20000000))
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(slotBrush)
                    .border(
                        width = 0.85.dp,
                        brush = Brush.verticalGradient(
                            if (showNeutralSlot) {
                                if (colors.isDark) {
                                    listOf(Color(0x48FFFFFF), Color(0x16FFFFFF))
                                } else {
                                    listOf(Color(0x26000000), Color(0x12000000))
                                }
                            } else {
                                listOf(Color(0x66FFFFFF), Color(0x18FFFFFF))
                            }
                        ),
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
                        onClick = {
                            view.playSystemTapSound()
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onActionClick()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                val dialAlpha = (1f - effectivePos).coerceIn(0f, 1f)
                if (dialAlpha > 0.02f) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = if (isDialpadExpanded) "Hide dialpad" else "Open dialpad",
                        tint = slotIconTint.copy(alpha = if (showNeutralSlot) 0.72f else 1f),
                        modifier = Modifier
                            .size(25.dp)
                            .alpha(dialAlpha)
                            .scale(0.86f + 0.14f * dialAlpha)
                    )
                }

                val addAlpha = effectivePos.coerceIn(0f, 1f)
                if (addAlpha > 0.02f) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New contact",
                        tint = Color.White,
                        modifier = Modifier
                            .size(29.dp)
                            .alpha(addAlpha)
                            .scale(0.86f + 0.14f * addAlpha)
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
    val iconScale = 0.97f + 0.03f * clamped

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(25.dp))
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
            fontSize = 10.sp,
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

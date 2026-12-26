package com.hyperdial.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.delay

/**
 * Animated HyperOS 3-dot overflow trigger button.
 * Smoothly rotates, compresses into a luminous pill ring, and hands off seamlessly to the
 * expanding popup card — instead of abruptly popping on/off!
 */
@Composable
fun HyperAnimatedMoreButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "more_rot"
    )
    val pressScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.80f
            expanded -> 0.88f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "more_scale"
    )
    val dotSpread by animateFloatAsState(
        targetValue = if (expanded) 0.55f else 1f,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 380f),
        label = "dot_spread"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (expanded) 0.22f else if (pressed) 0.14f else 0f,
        animationSpec = tween(160),
        label = "more_bg"
    )
    val dotColor by animateColorAsState(
        targetValue = if (expanded) Color.White else colors.accentBlue,
        animationSpec = tween(180),
        label = "dot_color"
    )
    val btnAlpha by animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = tween(140),
        label = "more_alpha"
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .scale(pressScale)
            .clip(CircleShape)
            .background(colors.accentBlue.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = colors.accentBlue.copy(alpha = 0.28f)),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .rotate(rotation)
                .alpha(btnAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((3.5f * dotSpread).dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(4.2.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

/**
 * Rich HyperOS / Telegram-style Liquid-Glass Overflow Popup.
 * Features elastic overshoot spring unfurl directly from the 3-dot origin, downward drop,
 * glossy top specular rim, animated rotating Filter chevron, and staggered row cascade.
 */
@Composable
fun HyperGlassPopupHost(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HyperTheme.colors

    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(120)) +
                slideInVertically(
                    initialOffsetY = { -28 },
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f)
                ) +
                scaleIn(
                    initialScale = 0.24f,
                    transformOrigin = TransformOrigin(0.92f, 0.0f),
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f)
                ),
            exit = fadeOut(tween(130)) +
                slideOutVertically(
                    targetOffsetY = { -20 },
                    animationSpec = tween(150, easing = FastOutSlowInEasing)
                ) +
                scaleOut(
                    targetScale = 0.24f,
                    transformOrigin = TransformOrigin(0.92f, 0.0f),
                    animationSpec = tween(155, easing = FastOutSlowInEasing)
                )
        ) {
            Column(
                modifier = Modifier
                    .width(204.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color(0xFC27272C), Color(0xFC1B1B1F))
                            } else {
                                listOf(Color(0xFDFFFFFF), Color(0xFDF4F4F8))
                            }
                        )
                    )
                    .border(
                        0.9.dp,
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color(0x60FFFFFF), Color(0x1EFFFFFF), Color(0x2AFFFFFF))
                            } else {
                                listOf(Color(0x22000000), Color(0x10000000))
                            }
                        ),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(vertical = 6.dp),
                content = content
            )
        }
    }
}

@Composable
fun HyperExpandableFilterSection(
    title: String = "Filter",
    activeSubtitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    optionsContent: @Composable ColumnScope.() -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "filter_chevron_rot"
    )
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(20)
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + slideInVertically(initialOffsetY = { -10 })
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = colors.accentBlue.copy(alpha = 0.22f))
                    ) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleExpanded()
                    }
                    .padding(horizontal = 15.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = activeSubtitle,
                        color = colors.accentBlue,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = 340f)) +
                    fadeIn(tween(160)),
                exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) +
                    fadeOut(tween(100))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = colors.hairline
                    )
                    optionsContent()
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = colors.hairline
                    )
                }
            }
        }
    }
}

@Composable
fun HyperPopupOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean = false,
    tintOverride: Color? = null,
    cascadeIndex: Int = 0,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val textColor = when {
        tintOverride != null -> tintOverride
        selected -> colors.accentBlue
        else -> colors.textPrimary
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((cascadeIndex * 35L).coerceAtMost(180L))
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInVertically(
            initialOffsetY = { -12 },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = colors.accentBlue.copy(alpha = 0.2f))
                ) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
                .padding(horizontal = 15.dp, vertical = 9.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

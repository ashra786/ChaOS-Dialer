package com.hyperdial.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.ui.theme.HyperTheme

/**
 * HyperOS Dialer 3-dot overflow button with lively spring bounce & native tap sound.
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

    val pressScale by animateFloatAsState(
        targetValue = when {
            expanded -> 0.80f
            pressed -> 0.88f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f),
        label = "more_scale"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (pressed && !expanded) 0.14f else 0f,
        animationSpec = tween(100),
        label = "more_bg"
    )
    val btnAlpha by animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = tween(durationMillis = if (expanded) 75 else 130, easing = FastOutSlowInEasing),
        label = "more_alpha"
    )
    val rippleTint = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.12f)
    val bgColor = if (colors.isDark) Color.White.copy(alpha = bgAlpha) else Color.Black.copy(alpha = bgAlpha)

    Box(
        modifier = modifier
            .size(44.dp)
            .scale(pressScale)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = rippleTint),
                onClick = {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(btnAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.6.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(4.2.dp)
                        .clip(CircleShape)
                        .background(colors.textPrimary)
                )
            }
        }
    }
}

/**
 * HyperOS Dialer bouncy overflow popup:
 * - No dark dim backdrop scrim — clean elevated squircle floating directly over 3-dot origin
 * - Open: elastic spring overshoot (dampingRatio 0.60, stiffness 340) past 1.0x with
 *   Gaussian blur sharpening smoothly (14dp → 0dp, API 31+)
 * - Close: snappy 140ms reverse morph back into top-right with blur ramping back up
 * - Width morphs with lively bounce on expand and crisp snap on collapse
 */
@Composable
fun HyperGlassPopupHost(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    filterExpanded: Boolean = false,
    collapsedWidth: Dp = 208.dp,
    expandedWidth: Dp = 268.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.60f, stiffness = 340f)
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    if (!expanded && p <= 0.005f) return

    // Transparent tap-outside catcher (no dim scrim, matching stock HyperOS)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    view.playSystemTapSound()
                    onDismiss()
                }
            )
    )

    // Bouncy width overshoot when expanding Filter; fast crisp snap when collapsing
    val cardWidth by animateDpAsState(
        targetValue = if (filterExpanded) expandedWidth else collapsedWidth,
        animationSpec = if (filterExpanded) {
            spring(dampingRatio = 0.62f, stiffness = 380f)
        } else {
            spring(dampingRatio = 0.74f, stiffness = 580f)
        },
        label = "popup_width_morph"
    )
    val cardShape = RoundedCornerShape(26.dp)
    val cardSurface = if (colors.isDark) Color(0xF8242428) else Color(0xFDFFFFFF)
    val cardBorder = if (colors.isDark) Color(0x30FFFFFF) else Color(0x14000000)

    Box(modifier = modifier) {
        // Allow scale to overshoot past 1.0f for genuine spring bounce!
        val blurFactor = ((1f - p) / 0.68f).coerceIn(0f, 1f)
        val scale = (0.34f + 0.66f * p).coerceAtLeast(0.28f)
        val alpha = (p * 2.3f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    transformOrigin = TransformOrigin(0.90f, 0.10f)
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val blurPx = (blurFactor * 14.dp.toPx())
                        renderEffect = if (blurPx > 0.6f) {
                            android.graphics.RenderEffect
                                .createBlurEffect(blurPx, blurPx, android.graphics.Shader.TileMode.CLAMP)
                                .asComposeRenderEffect()
                        } else {
                            null
                        }
                    }
                }
                .width(cardWidth)
                .shadow(
                    elevation = if (colors.isDark) 18.dp else 16.dp,
                    shape = cardShape,
                    ambientColor = if (colors.isDark) Color(0x66000000) else Color(0x28000000),
                    spotColor = if (colors.isDark) Color(0x88000000) else Color(0x30000000)
                )
                .clip(cardShape)
                .background(cardSurface)
                .border(0.6.dp, cardBorder, cardShape)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

/**
 * Bouncy, snappy HyperOS Filter morph:
 * - Single SizeTransform spring drives height cleanly (no fighting animateContentSize!)
 * - Expand: bouncy spring (dampingRatio 0.62, stiffness 390) + chevron overshoot (`>` → `^`)
 * - Collapse: fast snappy spring (dampingRatio 0.74, stiffness 620) — zero sluggish lag!
 * - Zero text ghosting between collapsed menu items and expanded filter options
 */
@Composable
fun HyperMenuMorphContent(
    filterTitle: String = "Filter",
    activeSubtitle: String,
    filterExpanded: Boolean,
    onToggleFilter: () -> Unit,
    filterOptionsContent: @Composable ColumnScope.() -> Unit,
    secondaryContent: @Composable ColumnScope.() -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (filterExpanded) -90f else 0f,
        animationSpec = if (filterExpanded) {
            spring(dampingRatio = 0.54f, stiffness = 430f)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 560f)
        },
        label = "filter_chevron_rot"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(
                        color = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                    )
                ) {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onToggleFilter()
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = filterTitle,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeSubtitle,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = if (filterExpanded) "Collapse filter" else "Expand filter",
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp),
            thickness = 0.6.dp,
            color = colors.hairline
        )

        AnimatedContent(
            targetState = filterExpanded,
            transitionSpec = {
                val expanding = targetState
                (fadeIn(tween(durationMillis = if (expanding) 90 else 70, delayMillis = 25, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(durationMillis = 45, easing = FastOutSlowInEasing)))
                    .using(
                        SizeTransform(
                            clip = true,
                            sizeAnimationSpec = { _, _ ->
                                if (expanding) {
                                    spring(dampingRatio = 0.62f, stiffness = 390f)
                                } else {
                                    spring(dampingRatio = 0.74f, stiffness = 620f)
                                }
                            }
                        )
                    )
            },
            label = "menu_filter_swap"
        ) { isExpanded ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                if (isExpanded) {
                    filterOptionsContent()
                } else {
                    secondaryContent()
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
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val textColor = when {
        tintOverride != null -> tintOverride
        selected -> colors.accentBlue
        else -> colors.textPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(
                    color = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                )
            ) {
                view.playSystemTapSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textColor,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.accentBlue,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

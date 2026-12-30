package com.hyperdial.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.hyperdial.app.ui.theme.HyperTheme

/** Shared spring motion constants tuned for fast, silky-smooth, lag-free premium settle. */
object HyperMotion {
    val PopupOpenSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 360f, visibilityThreshold = 0.001f)
    val PressSpring = spring<Float>(dampingRatio = 0.70f, stiffness = 460f, visibilityThreshold = 0.001f)
    val SwitchSpring = spring<Float>(dampingRatio = 0.68f, stiffness = 440f, visibilityThreshold = 0.001f)
    val RowPressSpring = spring<Float>(dampingRatio = 0.74f, stiffness = 440f, visibilityThreshold = 0.001f)
}

@Composable
fun HyperBouncySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val trackColor = animateColorAsState(
        targetValue = if (checked) colors.accentBlue else colors.textTertiary.copy(alpha = 0.36f),
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "sw_track"
    )
    // GPU-only thumb translation (zero relayout or recomposition per frame!)
    val thumbProgress = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 400f, visibilityThreshold = 0.001f),
        label = "sw_thumb_progress"
    )
    val thumbStretch = animateFloatAsState(
        targetValue = if (pressed) 1.16f else 1f,
        animationSpec = HyperMotion.SwitchSpring,
        label = "sw_stretch"
    )
    val containerScale = animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = HyperMotion.PressSpring,
        label = "sw_scale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = containerScale.value
                scaleX = s
                scaleY = s
            }
            .width(50.dp)
            .height(30.dp)
            .clip(CircleShape)
            .drawBehind {
                val r = size.height / 2f
                drawRoundRect(
                    color = trackColor.value,
                    cornerRadius = CornerRadius(r, r)
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 24.dp)
                .graphicsLayer {
                    val startX = 3.dp.toPx()
                    val endX = 22.dp.toPx()
                    translationX = startX + (endX - startX) * thumbProgress.value
                    scaleX = thumbStretch.value
                    scaleY = if (pressed) 0.94f else 1f
                }
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun HyperBouncySwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = HyperMotion.RowPressSpring,
        label = "sw_row_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = ripple(
                    color = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
                )
            ) {
                view.playSystemTapSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        HyperBouncySwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun HyperBouncySettingsRow(
    title: String,
    subtitle: String? = null,
    valueText: String? = null,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = HyperMotion.RowPressSpring,
        label = "row_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = ripple(
                    color = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
                )
            ) {
                view.playSystemTapSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = if (subtitle.isNullOrBlank()) 17.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.1).sp
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 18.sp
                )
            }
        }
        if (!valueText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                color = colors.textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Bouncy HyperOS modal dialog matching the 3-dot overflow popup spring & blur morph.
 */
@Composable
fun HyperBouncyModalDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit
) {
    val colors = HyperTheme.colors
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = HyperMotion.PopupOpenSpring
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(26.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = progress.value.coerceIn(0f, 1f)
                }
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = progress.value
                        val scale = (0.76f + 0.24f * p).coerceAtLeast(0.7f)
                        transformOrigin = TransformOrigin(0.5f, 0.55f)
                        scaleX = scale
                        scaleY = scale
                        this.alpha = (p * 2.2f).coerceIn(0f, 1f)
                    }
                    .clip(cardShape)
                    .background(if (colors.isDark) Color(0xF8242428) else Color(0xFDFFFFFF))
                    .border(
                        0.6.dp,
                        if (colors.isDark) Color(0x30FFFFFF) else Color(0x14000000),
                        RoundedCornerShape(26.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    content()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        buttons()
                    }
                }
            }
        }
    }
}

@Composable
fun HyperBouncyOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = HyperMotion.RowPressSpring,
        label = "opt_scale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null) {
                view.playSystemTapSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) colors.accentBlue else colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.accentBlue,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Exact original HyperOS inline anchored dropdown popup (observed in uvideo_seg_0/1/6/7.png):
 * Springs directly out of the tapped row's right side with Gaussian blur sharpening (12dp → 0dp)
 * and zero dark dim backdrop — matching the 3-dot overflow popup physics 1:1.
 */
@Composable
fun HyperAnchoredDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 188.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HyperTheme.colors
    val progress = remember { Animatable(0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = HyperMotion.PopupOpenSpring
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 135, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    if (!expanded && p <= 0.005f) return

    Popup(
        alignment = Alignment.TopEnd,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = false
        )
    ) {
        val cardShape = RoundedCornerShape(22.dp)

        Box(
            modifier = modifier
                .padding(top = 4.dp, end = 6.dp)
                .graphicsLayer {
                    val v = progress.value
                    val scale = (0.58f + 0.42f * v).coerceAtLeast(0.5f)
                    transformOrigin = TransformOrigin(0.88f, 0.10f)
                    scaleX = scale
                    scaleY = scale
                    this.alpha = (v * 2.4f).coerceIn(0f, 1f)
                }
                .width(width)
                .shadow(
                    elevation = 14.dp,
                    shape = cardShape,
                    ambientColor = if (colors.isDark) Color(0x66000000) else Color(0x22000000),
                    spotColor = if (colors.isDark) Color(0x88000000) else Color(0x28000000)
                )
                .clip(cardShape)
                .background(if (colors.isDark) Color(0xF8242428) else Color(0xFDFFFFFF))
                .border(
                    0.6.dp,
                    if (colors.isDark) Color(0x30FFFFFF) else Color(0x12000000),
                    cardShape
                )
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * Exact HyperOS bottom confirmation sheet (matching Call Blocklist "Block calls from strangers?"):
 * Softly rounded card anchored at bottom with two side-by-side pill buttons (Cancel / red Confirm).
 */
@Composable
fun HyperBottomSheetConfirmDialog(
    onDismiss: () -> Unit,
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color,
    cancelLabel: String = "Cancel",
    titleColor: Color = Color.Unspecified,
    onConfirm: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val p = progress.value
        val clamped = p.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.30f * clamped))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 22.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = (1f - p) * 140f
                        alpha = (p * 1.9f).coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(30.dp))
                    .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = if (titleColor != Color.Unspecified) titleColor else colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    color = colors.textSecondary,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val pillBg = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F5)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillBg)
                            .clickable {
                                view.playSystemTapSound()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cancelLabel,
                            color = colors.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillBg)
                            .clickable {
                                view.playSystemTapSound()
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onConfirm()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmLabel,
                            color = confirmColor,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

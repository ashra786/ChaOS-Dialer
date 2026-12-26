package com.hyperdial.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.model.T9MatchResult
import com.hyperdial.app.data.util.DialpadToneMode
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.QuickDialEntry
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme

private data class DialKey(
    val digit: String,
    val letters: String,
    val longPressDigit: String? = null
)

private val DIAL_KEYS_ROWS = listOf(
    listOf(DialKey("1", ""), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ",", longPressDigit = ","), DialKey("0", "+", longPressDigit = "+"), DialKey("#", ""))
)

/**
 * Floating frosted liquid-glass T9 dialpad matching frames 2.60s / 3.80s from the user's
 * HyperOS Dialer video 1:1: circular rimmed glass digit keys, centered green pill Call button,
 * compact floating predictive matches card above, and zero opaque slab behind it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun T9DialpadSheet(
    query: String,
    matches: List<T9MatchResult>,
    hideSavedNumbers: Boolean = false,
    dialpadTonesEnabled: Boolean = false,
    dialpadToneMode: DialpadToneMode = DialpadToneMode.NORMAL,
    quickDialMap: Map<String, QuickDialEntry> = emptyMap(),
    onQuickDialCall: (QuickDialEntry) -> Unit = {},
    onQuickDialUnassigned: (String) -> Unit = {},
    onDigitPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearQuery: () -> Unit,
    onCallClick: () -> Unit,
    onVoicemailClick: () -> Unit,
    onSmsClick: (String) -> Unit,
    onAddContactClick: (String) -> Unit,
    onMatchCallClick: (String) -> Unit,
    onMatchDetailsClick: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val view = LocalView.current

    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Predictive T9 contact match card floating above dialpad when typing
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (colors.isDark) Color(0xEC222226) else Color(0xF8FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color(0x45FFFFFF), Color(0x16FFFFFF))
                            } else {
                                listOf(Color(0x1F000000), Color(0x12000000))
                            }
                        ),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                if (matches.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 196.dp)
                    ) {
                        items(matches, key = { "${it.contact.id}_${it.matchedNumber}" }) { match ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        view.playSystemTapSound()
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onMatchCallClick(match.matchedNumber)
                                    }
                                    .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContactAvatar(
                                    displayName = match.contact.displayName,
                                    photoUri = match.contact.photoUri,
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = match.contact.displayName,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!hideSavedNumbers) {
                                        Text(
                                            text = PhoneNumberHelper.formatDisplayNumber(match.matchedNumber),
                                            color = colors.accentBlue,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        view.playSystemTapSound()
                                        onMatchDetailsClick(match.contact.id, match.matchedNumber)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Open contact details",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                thickness = 0.5.dp,
                                color = colors.hairline
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                view.playSystemTapSound()
                                onAddContactClick(query)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Add $query to contacts",
                            color = colors.accentBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Compact rounded Dialpad Card matching reference image (leaves 3 full Recents rows visible!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    if (colors.isDark) {
                        Brush.verticalGradient(
                            listOf(Color(0xF6252529), Color(0xF81B1B1E))
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(Color(0xFEFFFFFF), Color(0xFEFDFDFE))
                        )
                    }
                )
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        if (colors.isDark) {
                            listOf(Color(0x38FFFFFF), Color(0x14FFFFFF))
                        } else {
                            listOf(Color(0x14000000), Color(0x1C000000))
                        }
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Digit readout row smoothly expands only when typing (exact HyperOS behavior!)
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                view.playSystemTapSound()
                                onSmsClick(query)
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = "Message",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState(), reverseScrolling = true),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = query,
                                color = colors.textPrimary,
                                fontSize = if (query.length > 13) 22.sp else 28.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        view.playSystemTapSound()
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onBackspace()
                                    },
                                    onLongClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        onClearQuery()
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Backspace",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 4x3 Crisp Rimmed Circular Keys (compact sizing so 3 Recents rows stay visible)
                DIAL_KEYS_ROWS.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.forEach { key ->
                            GlassCircleKey(
                                key = key,
                                onClick = {
                                    if (dialpadTonesEnabled) {
                                        DialpadTonePlayer.playKey(view.context, key.digit, dialpadToneMode)
                                    } else {
                                        view.playSystemTapSound()
                                    }
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onDigitPress(key.digit)
                                },
                                onLongClick = when {
                                    key.longPressDigit != null -> {
                                        {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            onDigitPress(key.longPressDigit)
                                        }
                                    }
                                    key.digit == "1" -> {
                                        {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            onVoicemailClick()
                                        }
                                    }
                                    key.digit in "2".."9" -> {
                                        {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            val assigned = quickDialMap[key.digit]
                                            if (assigned != null) {
                                                onQuickDialCall(assigned)
                                            } else {
                                                onQuickDialUnassigned(key.digit)
                                            }
                                        }
                                    }
                                    else -> null
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Pure Circular Vibrant Green Call Button matching reference (NO shadow artifact!)
                val callInteraction = remember { MutableInteractionSource() }
                val callPressed by callInteraction.collectIsPressedAsState()
                val callScale by animateFloatAsState(
                    targetValue = if (callPressed) 0.92f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 580f),
                    label = "call_btn_scale"
                )
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .scale(callScale)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF1FDF56),
                                    HyperGreen,
                                    Color(0xFF10C844)
                                )
                            )
                        )
                        .clickable(
                            interactionSource = callInteraction,
                            indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
                            onClick = {
                                view.playSystemTapSound()
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onCallClick()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Call",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassCircleKey(
    key: DialKey,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val colors = HyperTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "key_scale"
    )

    val digitColor = if (colors.isDark) Color.White else Color(0xFF0A0A0C)
    val subColor = if (colors.isDark) Color(0xFFD1D1D6) else Color(0xFF1A1A1D)
    val keyFill = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF3E3E43), Color(0xFF323236)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F6F8), Color(0xFFEBEBEE)))
    }
    val keyBorder = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color(0x38FFFFFF), Color(0x16FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x14000000), Color(0x28000000)))
    }

    Box(
        modifier = Modifier
            .size(60.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(keyFill)
            .border(width = 0.9.dp, brush = keyBorder, shape = CircleShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(
                    bounded = true,
                    color = if (colors.isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)
                ),
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = key.digit,
                color = digitColor,
                fontSize = if (key.digit == "*") 31.sp else 27.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = if (key.digit == "*") 27.sp else 28.sp
            )
            when {
                key.digit == "1" -> {
                    Icon(
                        imageVector = Icons.Rounded.Voicemail,
                        contentDescription = "Voicemail",
                        tint = subColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                key.letters.isNotEmpty() -> {
                    Text(
                        text = key.letters,
                        color = subColor,
                        fontSize = if (key.letters == "+" || key.letters == ",") 11.sp else 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (key.letters.length > 1) 0.8.sp else 0.sp,
                        lineHeight = 10.sp
                    )
                }
                else -> {
                    Spacer(modifier = Modifier.height(9.dp))
                }
            }
        }
    }
}

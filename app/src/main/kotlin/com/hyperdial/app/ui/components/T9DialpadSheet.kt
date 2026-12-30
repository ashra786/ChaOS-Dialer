package com.hyperdial.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import android.telecom.PhoneAccountHandle
import com.hyperdial.app.data.model.T9MatchResult
import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.QuickDialEntry
import com.hyperdial.app.data.util.SimAccountInfo
import com.hyperdial.app.data.util.T9InputMode
import com.hyperdial.app.telecom.InternationalCallRouter
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme

private data class DialKey(
    val digit: String,
    val letters: String,
    val zhuyin: String = "",
    val zhuyinSubLabel: String? = null,
    val longPressDigit: String? = null
)

private val DIAL_KEYS_ROWS = listOf(
    listOf(
        DialKey("1", "", zhuyin = "ㄅㄆㄇㄈ"),
        DialKey("2", "ABC", zhuyin = "ㄉㄊㄋㄌ"),
        DialKey("3", "DEF", zhuyin = "ㄍㄎㄏ")
    ),
    listOf(
        DialKey("4", "GHI", zhuyin = "ㄐㄑㄒ"),
        DialKey("5", "JKL", zhuyin = "ㄓㄔㄕㄖ"),
        DialKey("6", "MNO", zhuyin = "ㄗㄘㄙ")
    ),
    listOf(
        DialKey("7", "PQRS", zhuyin = "ㄚㄛㄜㄝ"),
        DialKey("8", "TUV", zhuyin = "ㄞㄟㄠㄡ"),
        DialKey("9", "WXYZ", zhuyin = "ㄢㄣㄤㄥㄦ")
    ),
    listOf(
        DialKey("*", ",", zhuyin = "", zhuyinSubLabel = "P", longPressDigit = ","),
        DialKey("0", "+", zhuyin = "ㄧㄨㄩ", longPressDigit = "+"),
        DialKey("#", "␣", longPressDigit = " ")
    )
)

/**
 * Exact stock Xiaomi HyperOS Dialer floating T9 keypad dimensions (measured from 1236×2750 @ 3.0dp):
 * - 24dp outer horizontal margin, 34dp card corner radius
 * - Clean borderless open key surface (no circular rings around individual digits)
 * - 4 rows × 64dp pitch, 31sp regular digits, 62dp centered green Call button
 * - Supports Pinyin (default centered) and Zhuyin (side-by-side Bopomofo + Latin) layouts
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun T9DialpadSheet(
    query: String,
    matches: List<T9MatchResult>,
    hideSavedNumbers: Boolean = false,
    dialpadTonesEnabled: Boolean = false,
    t9InputMode: T9InputMode = T9InputMode.PINYIN,
    quickDialMap: Map<String, QuickDialEntry> = emptyMap(),
    ghostModeAvailable: Boolean = false,
    ghostCallArmed: Boolean = false,
    onToggleGhostCall: () -> Unit = {},
    revealProgress: () -> Float = { 1f },
    onQuickDialCall: (QuickDialEntry) -> Unit = {},
    onQuickDialUnassigned: (String) -> Unit = {},
    onDigitPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearQuery: () -> Unit,
    onCallClick: () -> Unit,
    simAccounts: List<SimAccountInfo> = emptyList(),
    onCallWithSim: ((PhoneAccountHandle) -> Unit)? = null,
    onVoicemailClick: () -> Unit,
    onSmsClick: (String) -> Unit,
    onAddContactClick: (String) -> Unit,
    onMatchCallClick: (String) -> Unit,
    onMatchDetailsClick: (Long, String) -> Unit,
    onPasteNumber: (String) -> Unit = {},
    onQueryChange: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val keyDropMaxPx = with(LocalDensity.current) { 24.dp.toPx() }
    val cardTapConsumer = remember { MutableInteractionSource() }
    val matchTapConsumer = remember { MutableInteractionSource() }

    // Pure-Compose cursor & selection (zero soft keyboard, zero OS ActionMode toolbar!)
    var cursorIndex by remember { mutableIntStateOf(query.length) }
    var selStart by remember { mutableIntStateOf(-1) }
    var selEnd by remember { mutableIntStateOf(-1) }
    var lastInternalQuery by remember { mutableStateOf(query) }
    var showClipboardBar by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    val hasSelection = selStart >= 0 && selEnd > selStart && selEnd <= query.length

    LaunchedEffect(query) {
        if (query != lastInternalQuery) {
            cursorIndex = query.length
            selStart = -1
            selEnd = -1
            lastInternalQuery = query
        } else {
            cursorIndex = cursorIndex.coerceIn(0, query.length)
        }
        if (query.isEmpty()) {
            showClipboardBar = false
            selStart = -1
            selEnd = -1
        }
    }

    LaunchedEffect(query.isNotEmpty(), cursorIndex, hasSelection) {
        if (query.isEmpty() || hasSelection) {
            cursorVisible = false
            return@LaunchedEffect
        }
        cursorVisible = true
        while (true) {
            delay(530L)
            cursorVisible = !cursorVisible
        }
    }

    fun clearSelection() {
        selStart = -1
        selEnd = -1
    }

    fun applyTextMutation(newText: String, newCursor: Int) {
        val clampedText = newText.take(32)
        val safeCursor = newCursor.coerceIn(0, clampedText.length)
        lastInternalQuery = clampedText
        cursorIndex = safeCursor
        clearSelection()
        if (onQueryChange != null) {
            onQueryChange(clampedText)
        } else {
            onPasteNumber(clampedText)
        }
    }

    fun insertAtCursor(token: String) {
        val text = query
        val start = if (hasSelection) selStart else cursorIndex.coerceIn(0, text.length)
        val end = if (hasSelection) selEnd else start
        val updated = (text.substring(0, start) + token + text.substring(end)).take(32)
        val nextCursor = (start + token.length).coerceAtMost(updated.length)
        showClipboardBar = false
        if (start == text.length && end == text.length && onQueryChange == null) {
            onDigitPress(token)
        } else {
            applyTextMutation(updated, nextCursor)
        }
    }

    fun backspaceAtCursor() {
        val text = query
        if (text.isEmpty()) return
        val start = if (hasSelection) selStart else cursorIndex.coerceIn(0, text.length)
        val end = if (hasSelection) selEnd else start
        showClipboardBar = false
        if (start != end) {
            applyTextMutation(text.removeRange(start, end), start)
        } else if (start > 0) {
            val updated = text.removeRange(start - 1, start)
            applyTextMutation(updated, start - 1)
        } else if (onQueryChange == null) {
            onBackspace()
        }
    }

    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Predictive T9 contact match card floating above dialpad when typing
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(150)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150, easing = FastOutSlowInEasing))
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (colors.isDark) Color(0xF0222226) else Color(0xFDFFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = matchTapConsumer,
                        indication = null,
                        onClick = {}
                    )
                    .border(
                        0.7.dp,
                        if (colors.isDark) Color(0x36FFFFFF) else Color(0x14000000),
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
                            text = String.format(LocalAppStrings.current.addToContactsFmt, query),
                            color = colors.accentBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ghostModeAvailable) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = {
                                    view.playSystemTapSound()
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onToggleGhostCall()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (ghostCallArmed) {
                                    Color(0xFF9F7AEA).copy(alpha = 0.28f)
                                } else {
                                    if (colors.isDark) Color(0xFF2C2C30) else Color(0xFFEDEDEF)
                                },
                                modifier = Modifier.border(
                                    0.7.dp,
                                    if (ghostCallArmed) Color(0xFFBF5AF2) else colors.hairline,
                                    RoundedCornerShape(12.dp)
                                )
                            ) {
                                Text(
                                    text = if (ghostCallArmed) "Ghost ON" else "Ghost 24h",
                                    color = if (ghostCallArmed) Color(0xFFDFB8FF) else colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Horizontal single-line floating clipboard pill toolbar (matches user's screenshot!)
        AnimatedVisibility(
            visible = showClipboardBar && query.isNotEmpty(),
            enter = fadeIn(tween(130)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f)
            ),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(120, easing = FastOutSlowInEasing))
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (colors.isDark) Color(0xF52C2C30) else Color(0xF8FFFFFF),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .border(
                        0.7.dp,
                        if (colors.isDark) Color(0x38FFFFFF) else Color(0x18000000),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dividerColor = if (colors.isDark) Color(0x28FFFFFF) else Color(0x18000000)

                    ClipboardPillAction(
                        label = "Paste",
                        textColor = colors.textPrimary,
                        onClick = {
                            view.playSystemTapSound()
                            val cm = view.context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val rawClip = cm?.primaryClip?.getItemAt(0)?.coerceToText(view.context)?.toString().orEmpty()
                            val sanitized = PhoneNumberHelper.sanitizeForDialing(rawClip)
                            if (sanitized.isNotEmpty()) {
                                insertAtCursor(sanitized)
                            } else {
                                showClipboardBar = false
                                Toast.makeText(view.context, "No phone number to paste", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    VerticalDivider(
                        modifier = Modifier.height(18.dp),
                        thickness = 0.7.dp,
                        color = dividerColor
                    )
                    ClipboardPillAction(
                        label = "Select",
                        textColor = colors.textPrimary,
                        onClick = {
                            view.playSystemTapSound()
                            if (query.isNotEmpty()) {
                                val c = cursorIndex.coerceIn(0, query.length)
                                val start = if (c >= query.length) (query.length - 1).coerceAtLeast(0) else c
                                selStart = start
                                selEnd = (start + 1).coerceAtMost(query.length)
                                cursorIndex = selEnd
                            }
                        }
                    )
                    VerticalDivider(
                        modifier = Modifier.height(18.dp),
                        thickness = 0.7.dp,
                        color = dividerColor
                    )
                    ClipboardPillAction(
                        label = "Select all",
                        textColor = colors.textPrimary,
                        onClick = {
                            view.playSystemTapSound()
                            if (query.isNotEmpty()) {
                                selStart = 0
                                selEnd = query.length
                                cursorIndex = query.length
                            }
                        }
                    )
                    VerticalDivider(
                        modifier = Modifier.height(18.dp),
                        thickness = 0.7.dp,
                        color = dividerColor
                    )
                    ClipboardPillAction(
                        label = "Copy",
                        textColor = if (hasSelection) colors.accentBlue else colors.textPrimary,
                        onClick = {
                            view.playSystemTapSound()
                            val textToCopy = if (hasSelection) {
                                query.substring(selStart.coerceIn(0, query.length), selEnd.coerceIn(0, query.length))
                            } else {
                                query
                            }
                            if (textToCopy.isNotEmpty()) {
                                val cm = view.context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Phone number", textToCopy))
                                Toast.makeText(view.context, "Number copied", Toast.LENGTH_SHORT).show()
                            }
                            showClipboardBar = false
                            clearSelection()
                        }
                    )
                }
            }
        }

        // Balanced exact-match HyperOS Dialpad Card (consumes empty-gap taps so scrim underneath never closes dialpad!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(34.dp))
                .background(if (colors.isDark) Color(0xF61C1C1E) else Color(0xFDFFFFFF))
                .border(
                    width = 0.65.dp,
                    color = if (colors.isDark) Color(0x28FFFFFF) else Color(0x14000000),
                    shape = RoundedCornerShape(34.dp)
                )
                .clickable(
                    interactionSource = cardTapConsumer,
                    indication = null,
                    onClick = {
                        if (showClipboardBar) showClipboardBar = false
                    }
                )
                .padding(start = 28.dp, end = 28.dp, top = 22.dp, bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Digit readout row expands smoothly only when typing (exact HyperOS behavior)
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                    ) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(140, easing = FastOutSlowInEasing)) + fadeOut(tween(110))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .padding(bottom = 8.dp),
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

                        val safeCursorColor = HyperGreen
                        val safeSelBg = colors.accentBlue.copy(alpha = 0.30f)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = query,
                                color = colors.textPrimary,
                                fontSize = if (query.length > 13) 22.sp else 28.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                onTextLayout = { textLayout = it },
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .pointerInput(query) {
                                        detectTapGestures(
                                            onTap = { pos ->
                                                val layout = textLayout
                                                val nextOffset = if (layout != null) {
                                                    layout.getOffsetForPosition(pos).coerceIn(0, query.length)
                                                } else {
                                                    query.length
                                                }
                                                cursorIndex = nextOffset
                                                clearSelection()
                                                showClipboardBar = false
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            },
                                            onLongPress = { pos ->
                                                val layout = textLayout
                                                val hitOffset = if (layout != null) {
                                                    layout.getOffsetForPosition(pos).coerceIn(0, query.length)
                                                } else {
                                                    query.length
                                                }
                                                cursorIndex = hitOffset
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                showClipboardBar = true
                                            }
                                        )
                                    }
                                    .pointerInput(query) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { startPos ->
                                                dragAccumPx = 0f
                                                val layout = textLayout ?: return@detectHorizontalDragGestures
                                                cursorIndex = layout.getOffsetForPosition(startPos).coerceIn(0, query.length)
                                                clearSelection()
                                                showClipboardBar = false
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                val layout = textLayout ?: return@detectHorizontalDragGestures
                                                val nextIdx = layout.getOffsetForPosition(change.position).coerceIn(0, query.length)
                                                if (nextIdx != cursorIndex) {
                                                    cursorIndex = nextIdx
                                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                }
                                            }
                                        )
                                    }
                                    .drawBehind {
                                        val layout = textLayout ?: return@drawBehind
                                        if (hasSelection && selStart in 0..query.length && selEnd in 0..query.length) {
                                            val startX = if (selStart < query.length) {
                                                layout.getCursorRect(selStart).left
                                            } else {
                                                layout.size.width.toFloat()
                                            }
                                            val endX = if (selEnd < query.length) {
                                                layout.getCursorRect(selEnd).left
                                            } else {
                                                layout.size.width.toFloat()
                                            }
                                            val left = minOf(startX, endX)
                                            val width = (maxOf(startX, endX) - left).coerceAtLeast(6f)
                                            drawRoundRect(
                                                color = safeSelBg,
                                                topLeft = Offset(left - 2f, 0f),
                                                size = Size(width + 4f, size.height),
                                                cornerRadius = CornerRadius(8f, 8f)
                                            )
                                        }
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        val layout = textLayout ?: return@drawWithContent
                                        if (cursorVisible && !hasSelection) {
                                            val safeIdx = cursorIndex.coerceIn(0, query.length)
                                            val cx = if (query.isEmpty()) {
                                                size.width / 2f
                                            } else {
                                                layout.getCursorRect(safeIdx).left.coerceIn(0f, size.width)
                                            }
                                            val strokeW = 2.4.dp.toPx()
                                            drawLine(
                                                color = safeCursorColor,
                                                start = Offset(cx, 2.dp.toPx()),
                                                end = Offset(cx, size.height - 2.dp.toPx()),
                                                strokeWidth = strokeW
                                            )
                                        }
                                    }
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
                                        backspaceAtCursor()
                                    },
                                    onLongClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        showClipboardBar = false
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

                    // Live country-code digit counter when user types '+' or IDD prefix
                    val hasIntlPrefix = remember(query) {
                        CountryDialingHelper.hasExplicitInternationalPrefix(query, PhoneNumberHelper.defaultCountryIso)
                    }
                    if (hasIntlPrefix) {
                        val (cc, national) = remember(query) {
                            CountryDialingHelper.detectCallingCodePrefix(query, PhoneNumberHelper.defaultCountryIso)
                        }
                        if (cc.isNotEmpty()) {
                            val iso = remember(cc) { InternationalCallRouter.primaryIsoForCallingCode(cc) }
                            val countryName = remember(iso) { CountryDialingHelper.resolveCountryName(iso).ifBlank { "+$cc" } }
                            val range = remember(iso) { CountryDialingHelper.nationalNumberLengthRange(iso) }
                            val expectedText = if (range.first == range.last) "${range.first}" else "${range.first}–${range.last}"
                            val hintColor = when {
                                national.length in range -> HyperGreen
                                national.length > range.last -> colors.accentRed
                                else -> colors.textSecondary
                            }
                            Text(
                                text = "$countryName (+$cc) · ${national.length} / $expectedText",
                                color = hintColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                }

                // 4x3 Clean Rimmed Circular Keys (56dp circles inside 62dp rows -> leaves ~4 Recents rows visible!)
                DIAL_KEYS_ROWS.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEachIndexed { colIndex, key ->
                            // Diagonal wave order: bottom-right (#) pops first, rippling up-left to (1)
                            val waveDelay = remember(rowIndex, colIndex) {
                                ((3 - rowIndex) * 0.68f + (2 - colIndex) * 0.52f) * 0.082f
                            }
                            HyperDialpadKey(
                                key = key,
                                t9InputMode = t9InputMode,
                                waveDelay = waveDelay,
                                keyDropMaxPx = keyDropMaxPx,
                                revealProgress = revealProgress,
                                onClick = {
                                    if (dialpadTonesEnabled) {
                                        DialpadTonePlayer.playKey(view.context, key.digit)
                                    } else {
                                        view.playSystemTapSound()
                                    }
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    insertAtCursor(key.digit)
                                },
                                onLongClick = when {
                                    key.longPressDigit != null -> {
                                        {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            insertAtCursor(key.longPressDigit)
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

                Spacer(modifier = Modifier.height(16.dp))

                // Dual-SIM: two vibrant green dial buttons left (SIM 1) & right (SIM 2); Single-SIM: centered circle
                val isDualSim = simAccounts.size >= 2 && onCallWithSim != null
                if (isDualSim) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        simAccounts.take(2).forEachIndexed { idx, sim ->
                            val simInteraction = remember(sim.slotNumber) { MutableInteractionSource() }
                            val simPressed by simInteraction.collectIsPressedAsState()
                            val simScale by animateFloatAsState(
                                targetValue = if (simPressed) 0.92f else 1f,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f, visibilityThreshold = 0.001f),
                                label = "sim_call_scale_${sim.slotNumber}"
                            )
                            val waveOffset = if (idx == 0) 0.06f else 0f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .padding(horizontal = if (idx == 0) 0.dp else 0.dp)
                                    .graphicsLayer {
                                        val p = revealProgress()
                                        if (p >= 0.995f) {
                                            scaleX = simScale
                                            scaleY = simScale
                                            translationY = 0f
                                            alpha = 1f
                                        } else {
                                            val t = ((p - waveOffset) / 0.62f).coerceIn(0f, 1f)
                                            val x = t - 1f
                                            val c1 = 2.0f
                                            val c3 = c1 + 1f
                                            val pop = (1f + c3 * x * x * x + c1 * x * x).coerceAtLeast(0f)
                                            val s = (0.32f + 0.68f * pop).coerceIn(0.22f, 1.22f)
                                            scaleX = simScale * s
                                            scaleY = simScale * s
                                            translationY = (1f - t) * keyDropMaxPx * 0.9f
                                            alpha = (t * 1.65f).coerceIn(0f, 1f)
                                        }
                                    }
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
                                        interactionSource = simInteraction,
                                        indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
                                        onClick = {
                                            view.playSystemTapSound()
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            onCallWithSim?.invoke(sim.handle)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Call with SIM ${sim.slotNumber}",
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp)
                                    )
                                    Text(
                                        text = "${sim.slotNumber}",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (idx == 0) {
                                Spacer(modifier = Modifier.width(24.dp))
                            }
                        }
                    }
                } else {
                    // Exact 60dp Circular Vibrant Green Call Button
                    val callInteraction = remember { MutableInteractionSource() }
                    val callPressed by callInteraction.collectIsPressedAsState()
                    val callScale by animateFloatAsState(
                        targetValue = if (callPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f, visibilityThreshold = 0.001f),
                        label = "call_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .graphicsLayer {
                                val p = revealProgress()
                                if (p >= 0.995f) {
                                    scaleX = callScale
                                    scaleY = callScale
                                    translationY = 0f
                                    rotationZ = 0f
                                    alpha = 1f
                                } else {
                                    val t = (p / 0.62f).coerceIn(0f, 1f)
                                    val x = t - 1f
                                    val c1 = 2.0f
                                    val c3 = c1 + 1f
                                    val pop = (1f + c3 * x * x * x + c1 * x * x).coerceAtLeast(0f)
                                    val s = (0.32f + 0.68f * pop).coerceIn(0.22f, 1.22f)
                                    scaleX = callScale * s
                                    scaleY = callScale * s
                                    translationY = (1f - t) * keyDropMaxPx * 0.9f
                                    rotationZ = (1f - pop.coerceIn(0f, 1.15f)) * -20f
                                    alpha = (t * 1.65f).coerceIn(0f, 1f)
                                }
                            }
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
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HyperDialpadKey(
    key: DialKey,
    t9InputMode: T9InputMode,
    waveDelay: Float = 0f,
    keyDropMaxPx: Float = 0f,
    revealProgress: () -> Float = { 1f },
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val colors = HyperTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f, visibilityThreshold = 0.001f),
        label = "key_scale"
    )

    val digitColor = if (colors.isDark) Color.White else Color(0xFF0A0A0C)
    val subColor = if (colors.isDark) Color(0xFFD1D1D6) else Color(0xFF1A1A1D)
    val keyFill = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF3E3E43), Color(0xFF323236)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F6F8), Color(0xFFECECEF)))
    }
    val keyBorder = if (colors.isDark) {
        Brush.verticalGradient(listOf(Color(0x36FFFFFF), Color(0x14FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x14000000), Color(0x28000000)))
    }
    val rippleTint = if (colors.isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                val p = revealProgress()
                if (p >= 0.995f) {
                    scaleX = scale
                    scaleY = scale
                    translationY = 0f
                    alpha = 1f
                } else {
                    // Pure GPU-phase diagonal domino pop (ease-out-back overshoot, zero recompositions!)
                    val t = ((p - waveDelay) / 0.62f).coerceIn(0f, 1f)
                    val x = t - 1f
                    val c1 = 1.65f
                    val c3 = c1 + 1f
                    val pop = (1f + c3 * x * x * x + c1 * x * x).coerceAtLeast(0f)
                    val revealScale = (0.36f + 0.64f * pop).coerceIn(0.24f, 1.18f)
                    scaleX = scale * revealScale
                    scaleY = scale * revealScale
                    translationY = (1f - pop.coerceIn(0f, 1.15f)) * keyDropMaxPx
                    alpha = (t * 1.55f).coerceIn(0f, 1f)
                }
            }
            .clip(CircleShape)
            .background(keyFill)
            .border(width = 0.9.dp, brush = keyBorder, shape = CircleShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = rippleTint),
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (t9InputMode == T9InputMode.ZHUYIN) {
            // Exact Zhuyin / Bopomofo side-by-side layout matching user's reference image
            if (key.digit == "#") {
                Text(
                    text = "#",
                    color = digitColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 32.sp
                )
            } else if (key.digit == "*") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "*",
                        color = digitColor,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 28.sp
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = key.zhuyinSubLabel ?: "P",
                        color = subColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = key.digit,
                        color = digitColor,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 32.sp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (key.digit == "0") {
                            Text(
                                text = key.zhuyin,
                                color = subColor,
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Text(
                                text = "+",
                                color = digitColor.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            if (key.zhuyin.isNotEmpty()) {
                                Text(
                                    text = key.zhuyin,
                                    color = subColor,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (key.letters.isNotEmpty()) {
                                Text(
                                    text = key.letters,
                                    color = subColor,
                                    fontSize = 9.5.sp,
                                    lineHeight = 11.sp,
                                    letterSpacing = 0.4.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        } else {
            // Exact stock cap-height (29sp Roboto ≈ 21.0dp matching original MiSans 21.0dp!)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = key.digit,
                    color = digitColor,
                    fontSize = if (key.digit == "*") 32.sp else 29.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.4).sp,
                    lineHeight = if (key.digit == "*") 26.sp else 29.sp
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
                            fontSize = if (key.letters == "+" || key.letters == ",") 11.5.sp else 9.2.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = if (key.letters.length > 1) 0.7.sp else 0.sp,
                            lineHeight = 10.sp
                        )
                    }
                    else -> {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardPillAction(
    label: String,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

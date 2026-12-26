package com.hyperdial.app.ui.recents

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.hyperdial.app.data.model.RawCallLogRecord
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.ui.components.HyperBottomSheetConfirmDialog
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

private data class BlockedCallerGroup(
    val groupKey: String,
    val contactId: Long?,
    val displayName: String,
    val rawNumber: String,
    val formattedNumber: String,
    val regionLabel: String?,
    val count: Int,
    val latestDateMs: Long,
    val callTimestampsMs: List<Long>
)

/**
 * Exact HyperOS "Blocked calls" screen matching user's reference screenshot:
 * - Back arrow (<), large title "Blocked calls"
 * - Grouped rounded card listing every blocked caller with red "Name (count)",
 *   subtitle region/number, right-aligned "Call blocklist" + latest time
 * - Tap opens exact phone number & all blocked call timestamps
 * - Long-press deletes that caller's blocked call log(s)
 * - Floating bottom pill "Delete all" clears all blocked call logs
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlockedCallsScreen(
    callLogRepository: CallLogRepository,
    onBack: () -> Unit,
    onOpenContactDetails: (Long?, String?) -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var groups by remember { mutableStateOf<List<BlockedCallerGroup>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var inspectingGroup by remember { mutableStateOf<BlockedCallerGroup?>(null) }
    var deletingGroup by remember { mutableStateOf<BlockedCallerGroup?>(null) }
    var showConfirmDeleteAll by remember { mutableStateOf(false) }

    suspend fun reload() {
        val raw = callLogRepository.getAllBlockedCallEntries(limit = 500)
        val map = LinkedHashMap<String, MutableList<RawCallLogRecord>>()
        raw.forEach { r ->
            val norm = PhoneNumberHelper.normalizeForGrouping(r.number)
            val key = when {
                r.contactId != null && r.contactId > 0L -> "c_${r.contactId}"
                norm.isNotEmpty() -> "n_$norm"
                else -> "private"
            }
            map.getOrPut(key) { mutableListOf() }.add(r)
        }
        groups = map.entries.map { (key, list) ->
            val latest = list.maxByOrNull { it.dateMs } ?: list.first()
            val trimmed = latest.number.trim()
            val formatted = when {
                trimmed.isEmpty() || trimmed == "-1" || trimmed == "-2" -> "Private number"
                else -> PhoneNumberHelper.formatDisplayNumber(trimmed)
            }
            val display = latest.cachedName?.takeIf { it.isNotBlank() } ?: formatted
            BlockedCallerGroup(
                groupKey = key,
                contactId = latest.contactId,
                displayName = display,
                rawNumber = latest.number,
                formattedNumber = formatted,
                regionLabel = list.firstNotNullOfOrNull { it.geocodedLocation },
                count = list.size,
                latestDateMs = latest.dateMs,
                callTimestampsMs = list.sortedByDescending { it.dateMs }.map { it.dateMs }
            )
        }.sortedByDescending { it.latestDateMs }
        isLoading = false
    }

    LaunchedEffect(Unit) { reload() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        view.playSystemTapSound()
                        onBack()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                        contentDescription = "Back",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Text(
                text = "Blocked calls",
                color = colors.textPrimary,
                fontSize = 33.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (!isLoading && groups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No blocked calls",
                            color = colors.textSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp)
                ) {
                    item {
                        HyperCard(cornerRadius = 20.dp) {
                            groups.forEachIndexed { idx, g ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                view.playSystemTapSound()
                                                inspectingGroup = g
                                            },
                                            onLongClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                deletingGroup = g
                                            }
                                        )
                                        .padding(horizontal = 18.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (g.count > 1) "${g.displayName} (${g.count})" else g.displayName,
                                            color = colors.accentRed,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = g.regionLabel ?: g.formattedNumber,
                                            color = colors.textSecondary,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Call blocklist",
                                            color = colors.textSecondary,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = PhoneNumberHelper.formatRecentsTimestamp(g.latestDateMs),
                                            color = colors.textSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (idx < groups.lastIndex) {
                                    HyperHairlineDivider(startIndent = 18.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating bottom "Delete all" pill (matches reference screenshot!)
        if (groups.isNotEmpty()) {
            Surface(
                onClick = {
                    view.playSystemTapSound()
                    showConfirmDeleteAll = true
                },
                shape = CircleShape,
                color = if (colors.isDark) Color(0xFF232327) else Color.White,
                shadowElevation = if (colors.isDark) 8.dp else 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .height(58.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete all",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Delete all",
                        color = colors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    // Tap caller -> show exact phone number & all blocked call times
    inspectingGroup?.let { g ->
        val scaleAnim = remember(g.groupKey) { Animatable(0.92f) }
        val alphaAnim = remember(g.groupKey) { Animatable(0f) }
        LaunchedEffect(g.groupKey) {
            alphaAnim.animateTo(1f, tween(130, easing = FastOutSlowInEasing))
        }
        LaunchedEffect(g.groupKey) {
            scaleAnim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 360f))
        }
        val pillBg = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F5)
        Dialog(
            onDismissRequest = { inspectingGroup = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { inspectingGroup = null }
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val s = scaleAnim.value
                            scaleX = s
                            scaleY = s
                            alpha = alphaAnim.value.coerceIn(0f, 1f)
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = g.displayName,
                        color = colors.accentRed,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pillBg)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text("Number", color = colors.textSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(g.formattedNumber, color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(thickness = 0.6.dp, color = colors.hairline)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Blocked times", color = colors.textSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        g.callTimestampsMs.take(10).forEachIndexed { idx, ts ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = colors.accentRed.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = PhoneNumberHelper.formatHistoryTimestamp(ts),
                                    color = colors.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (idx == 0) FontWeight.Medium else FontWeight.Normal
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(pillBg)
                                .clickable {
                                    view.playSystemTapSound()
                                    inspectingGroup = null
                                    deletingGroup = g
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Delete", color = colors.accentRed, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(pillBg)
                                .clickable {
                                    view.playSystemTapSound()
                                    val cId = g.contactId
                                    val num = g.rawNumber
                                    inspectingGroup = null
                                    onOpenContactDetails(cId, num)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Details", color = colors.accentBlue, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(pillBg)
                                .clickable {
                                    view.playSystemTapSound()
                                    inspectingGroup = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Close", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Long-press / Delete single blocked caller log(s)
    deletingGroup?.let { g ->
        HyperBottomSheetConfirmDialog(
            onDismiss = { deletingGroup = null },
            title = "Delete blocked calls",
            message = "Remove blocked call logs for ${g.displayName}?",
            confirmLabel = "Delete",
            confirmColor = colors.accentRed,
            onConfirm = {
                deletingGroup = null
                scope.launch {
                    callLogRepository.deleteBlockedCallsForCaller(g.contactId, g.rawNumber)
                    reload()
                }
            }
        )
    }

    if (showConfirmDeleteAll) {
        HyperBottomSheetConfirmDialog(
            onDismiss = { showConfirmDeleteAll = false },
            title = "Delete all blocked calls",
            message = "Clear all blocked call logs from Recents?",
            confirmLabel = "Delete all",
            confirmColor = colors.accentRed,
            onConfirm = {
                showConfirmDeleteAll = false
                scope.launch {
                    callLogRepository.deleteAllBlockedCalls()
                    reload()
                }
            }
        )
    }
}

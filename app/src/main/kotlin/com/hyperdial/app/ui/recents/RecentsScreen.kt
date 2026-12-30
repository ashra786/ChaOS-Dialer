package com.hyperdial.app.ui.recents

import android.content.Intent
import android.provider.ContactsContract
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsPhone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hyperdial.app.data.model.CallDirection
import com.hyperdial.app.data.model.CallHistoryEntry
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.GroupedCallLog
import com.hyperdial.app.data.model.RecentsFilter
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.data.util.SpamDetector
import com.hyperdial.app.telecom.PowerFeatureScheduler
import com.hyperdial.app.ui.components.CallbackReminderDialog
import com.hyperdial.app.ui.components.ContactAvatar
import com.hyperdial.app.ui.components.HyperAnimatedMoreButton
import com.hyperdial.app.ui.components.HyperGlassPopupHost
import com.hyperdial.app.ui.components.HyperMenuMorphContent
import com.hyperdial.app.ui.components.HyperPopupOptionRow
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.components.T9DialpadSheet
import com.hyperdial.app.ui.theme.HyperTheme

@Composable
fun RecentsScreen(
    viewModel: RecentsViewModel,
    onOpenContactDetails: (Long?, String?) -> Unit,
    onAddContactWithNumber: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenBlockedCalls: () -> Unit = {},
    onCollapseFractionChanged: (Float) -> Unit = {},
    showTopChrome: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
    val reportedSpam by DialerPreferences.reportedSpamNumbers.collectAsState()
    val spamDetectionEnabled by DialerPreferences.spamDetectionEnabled.collectAsState()
    val callbackRemindersEnabled by DialerPreferences.callbackRemindersEnabled.collectAsState()
    val ghostCallModeEnabled by DialerPreferences.ghostCallModeEnabled.collectAsState()
    val ghostExpiryMap by PowerFeaturesStore.ghostExpiryMap.collectAsState()
    var selectedForReminder by remember { mutableStateOf<GroupedCallLog?>(null) }
    var selectedForActions by remember { mutableStateOf<GroupedCallLog?>(null) }
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val listState = rememberLazyListState()

    var hasPermissions by remember { mutableStateOf(PermissionsHelper.hasAllCorePermissions(context)) }
    var isDefaultDialer by remember { mutableStateOf(PermissionsHelper.isDefaultDialer(context)) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var filterExpanded by remember { mutableStateOf(false) }
    var selectedForDelete by remember { mutableStateOf<GroupedCallLog?>(null) }
    var selectedBlockedEntry by remember { mutableStateOf<GroupedCallLog?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermissions = PermissionsHelper.hasAllCorePermissions(context)
                isDefaultDialer = PermissionsHelper.isDefaultDialer(context)
                viewModel.refresh(force = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Smooth HyperOS collapsing title fraction (video 11.56s - 16.18s)
    val isCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 72
        }
    }
    val collapseFraction by animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "recents_collapse"
    )
    val safeCollapse = collapseFraction.coerceIn(0f, 1f)
    androidx.compose.runtime.LaunchedEffect(safeCollapse) {
        onCollapseFractionChanged(safeCollapse)
    }
    val extraTopOffset = (26f * (1f - safeCollapse)).coerceAtLeast(0f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (showTopChrome) Modifier.statusBarsPadding() else Modifier)
        ) {
            if (showTopChrome) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = extraTopOffset)
                        .height(48.dp)
                        .background(
                            if (safeCollapse > 0.2f) {
                                colors.background.copy(alpha = 0.94f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = LocalAppStrings.current.recents,
                        color = colors.accentBlue,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer { alpha = safeCollapse }
                    )

                    HyperAnimatedMoreButton(
                        expanded = showOverflowMenu,
                        onClick = {
                            filterExpanded = false
                            showOverflowMenu = true
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }

            // Hoisted outside LazyColumn DSL scope so Compose remember() works cleanly
            val blockedEntries = remember(state.filteredCalls) {
                state.filteredCalls.filter { it.direction == CallDirection.BLOCKED }
            }
            val totalBlockedCallCount = remember(blockedEntries) {
                blockedEntries.sumOf { it.totalCount.coerceAtLeast(1) }
            }
            val latestBlocked = remember(blockedEntries) {
                blockedEntries.maxByOrNull { it.latestDateMs }
            }
            val normalCalls = remember(state.filteredCalls) {
                state.filteredCalls.filter { it.direction != CallDirection.BLOCKED }
            }
            val blockedInsertIndex = remember(normalCalls, latestBlocked) {
                if (latestBlocked == null) -1
                else normalCalls.indexOfFirst { it.latestDateMs <= latestBlocked.latestDateMs }
                    .let { if (it < 0) normalCalls.size else it }
            }

            // Virtualized 120fps LazyColumn directly on pure OLED black / light canvas
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp)
            ) {
                // Pill Search Bar (slides horizontally underneath stationary Recents/Contacts title!)
                item(key = "recents_header_block", contentType = "header_block") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        if (showTopChrome) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = LocalAppStrings.current.recents,
                                color = colors.accentBlue,
                                fontSize = 35.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .graphicsLayer { alpha = (1f - safeCollapse).coerceIn(0f, 1f) }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        HyperSearchPill(
                            query = state.searchQuery,
                            placeholder = LocalAppStrings.current.searchContacts,
                            onQueryChange = viewModel::updateSearchQuery
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (state.filter != RecentsFilter.ALL) {
                            Surface(
                                onClick = { viewModel.setFilter(RecentsFilter.ALL) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.accentBlue.copy(alpha = 0.16f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.filter.label,
                                        color = colors.accentBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear filter",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        if (!hasPermissions || !isDefaultDialer) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.card)
                                    .clickable { onOpenOnboarding() }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SettingsPhone,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (!hasPermissions) {
                                        "Grant permissions to view all calls"
                                    } else {
                                        "Set ChaOS Dialer as default phone app"
                                    },
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Setup",
                                    color = colors.accentBlue,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (state.filteredCalls.isEmpty() && state.matchingContacts.isEmpty() && !state.isLoading) {
                    item(key = "recents_empty", contentType = "empty") {
                        EmptyRecentsPlaceholder(
                            filter = state.filter,
                            hasPermissions = hasPermissions,
                            isSearching = state.searchQuery.isNotBlank(),
                            onSetupClick = onOpenOnboarding
                        )
                    }
                }

                if (state.searchQuery.isNotBlank() && state.matchingContacts.isNotEmpty()) {
                    item(key = "matched_contacts_hdr", contentType = "header") {
                        Text(
                            text = LocalAppStrings.current.contactsHeader,
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp)
                        )
                    }
                    items(
                        items = state.matchingContacts,
                        key = { "sc_${it.id}" },
                        contentType = { "contact_match" }
                    ) { contact ->
                        SearchMatchedContactRow(
                            contact = contact,
                            hideNumber = hideSavedNumbers,
                            onCallClick = {
                                contact.primaryNumber?.let { num ->
                                    com.hyperdial.app.telecom.InternationalCallDispatch.requestCall(context, num)
                                } ?: onOpenContactDetails(contact.id, null)
                            },
                            onInfoClick = {
                                onOpenContactDetails(contact.id, contact.primaryNumber)
                            }
                        )
                    }
                    if (state.filteredCalls.isNotEmpty()) {
                        item(key = "matched_calls_hdr", contentType = "header") {
                            Text(
                                text = LocalAppStrings.current.callHistoryHeader,
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp)
                            )
                        }
                    }
                }

                // Consolidate ALL blocked calls into one HyperOS "Blocked call logs(N)" row (exact reference design!)
                // Deduplicated Recents rows — NO count numbers next to contact names!
                items(
                    items = normalCalls,
                    key = { it.groupKey },
                    contentType = { "recent_row" }
                ) { entry ->
                    val rowIdx = normalCalls.indexOf(entry)
                    if (latestBlocked != null && rowIdx == blockedInsertIndex) {
                        HyperBlockedSummaryRow(
                            blockedCount = totalBlockedCallCount,
                            latestCallerLabel = latestBlocked.displayName,
                            latestTimeText = latestBlocked.timestampText,
                            onClick = onOpenBlockedCalls
                        )
                    }
                    val recentMissed24h = if (System.currentTimeMillis() - entry.latestDateMs <= 86_400_000L) {
                        entry.missedCount
                    } else {
                        0
                    }
                    val spamAssessment = remember(
                        entry.rawNumber,
                        entry.isSavedContact,
                        reportedSpam,
                        recentMissed24h,
                        spamDetectionEnabled
                    ) {
                        if (!spamDetectionEnabled) {
                            com.hyperdial.app.data.util.SpamAssessment(isSpam = false)
                        } else {
                            SpamDetector.evaluate(
                                rawNumber = entry.rawNumber,
                                isSavedContact = entry.isSavedContact,
                                userReportedSpamSet = reportedSpam,
                                recentMissedCount24h = recentMissed24h,
                                countryIso = PhoneNumberHelper.defaultCountryIso
                            )
                        }
                    }
                    val ghostHoursLeft = remember(entry.rawNumber, ghostExpiryMap) {
                        PowerFeaturesStore.getGhostHoursLeft(entry.rawNumber)
                    }
                    HyperRecentCallRow(
                        entry = entry,
                        hideNumber = hideSavedNumbers && entry.isSavedContact,
                        isSpam = spamAssessment.isSpam,
                        ghostHoursLeft = ghostHoursLeft,
                        onRowCallClick = {
                            com.hyperdial.app.telecom.InternationalCallDispatch.requestCall(context, entry.rawNumber)
                        },
                        onInfoClick = {
                            onOpenContactDetails(entry.contactId, entry.rawNumber)
                        },
                        onLongClick = {
                            val showActionSheet = callbackRemindersEnabled ||
                                ghostHoursLeft != null ||
                                (ghostCallModeEnabled && !entry.isSavedContact)
                            if (showActionSheet) {
                                selectedForActions = entry
                            } else {
                                selectedForDelete = entry
                            }
                        }
                    )
                }
                if (latestBlocked != null && blockedInsertIndex == normalCalls.size) {
                    item(key = "blocked_call_logs_summary_tail", contentType = "blocked_summary") {
                        HyperBlockedSummaryRow(
                            blockedCount = totalBlockedCallCount,
                            latestCallerLabel = latestBlocked.displayName,
                            latestTimeText = latestBlocked.timestampText,
                            onClick = onOpenBlockedCalls
                        )
                    }
                }
            }
        }

        // Bottom subtle OLED fade beneath floating glass bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(88.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            colors.background.copy(alpha = 0.72f),
                            colors.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        // Standalone dialpad & popup only rendered when showTopChrome = true
        // (when hosted inside HyperDialNavHost, stationary chrome & FAB morph live at root!)
        if (showTopChrome) {
            AnimatedVisibility(
                visible = state.isDialpadExpanded,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = viewModel::collapseDialpad
                        )
                )
            }

            HyperGlassPopupHost(
                expanded = showOverflowMenu,
                onDismiss = {
                    showOverflowMenu = false
                    filterExpanded = false
                },
                filterExpanded = filterExpanded,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = extraTopOffset + 4.dp, end = 6.dp)
            ) {
                HyperMenuMorphContent(
                    filterTitle = "Filter",
                    activeSubtitle = state.filter.label,
                    filterExpanded = filterExpanded,
                    onToggleFilter = { filterExpanded = !filterExpanded },
                    filterOptionsContent = {
                        RecentsFilter.entries.forEach { option ->
                            HyperPopupOptionRow(
                                title = option.label,
                                selected = state.filter == option,
                                onClick = {
                                    viewModel.setFilter(option)
                                    showOverflowMenu = false
                                    filterExpanded = false
                                }
                            )
                        }
                    },
                    secondaryContent = {
                        HyperPopupOptionRow(
                            title = "Settings",
                            onClick = {
                                showOverflowMenu = false
                                onOpenSettings()
                            }
                        )
                    }
                )
            }
        }
    }

    selectedForActions?.let { entry ->
        val ghostHours = remember(entry.rawNumber, ghostExpiryMap) {
            PowerFeaturesStore.getGhostHoursLeft(entry.rawNumber)
        }
        AlertDialog(
            onDismissRequest = { selectedForActions = null },
            containerColor = colors.cardElevated,
            title = {
                Text(
                    text = entry.displayName,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    if (callbackRemindersEnabled && entry.rawNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedForActions = null
                                    selectedForReminder = entry
                                }
                        ) {
                            Text(
                                text = "Remind me to call back",
                                color = colors.accentBlue,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                    if (ghostHours != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    PowerFeaturesStore.unmarkGhostCall(context, entry.rawNumber)
                                    selectedForActions = null
                                }
                        ) {
                            Text(
                                text = "Keep permanently (disable Ghost 24h)",
                                color = colors.accentGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    } else if (ghostCallModeEnabled && !entry.isSavedContact && entry.rawNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val exp = PowerFeaturesStore.markGhostCall(context, entry.rawNumber)
                                    if (exp > 0L) PowerFeatureScheduler.scheduleGhostCleanup(context, exp)
                                    selectedForActions = null
                                }
                        ) {
                            Text(
                                text = "Ghost call (auto-delete in 24h)",
                                color = Color(0xFFBF5AF2),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedForActions = null
                                selectedForDelete = entry
                            }
                    ) {
                        Text(
                            text = "Clear call history",
                            color = colors.accentRed,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedForActions = null }) {
                    Text("Close", color = colors.textSecondary)
                }
            }
        )
    }

    selectedForReminder?.let { entry ->
        CallbackReminderDialog(
            displayName = entry.displayName,
            phoneNumber = entry.rawNumber,
            onDismiss = { selectedForReminder = null }
        )
    }

    selectedForDelete?.let { entry ->
        com.hyperdial.app.ui.components.HyperBottomSheetConfirmDialog(
            onDismiss = { selectedForDelete = null },
            title = "Clear call history",
            titleColor = colors.accentBlue,
            message = "Clear all ${entry.displayName}'s history?",
            cancelLabel = LocalAppStrings.current.cancel,
            confirmLabel = LocalAppStrings.current.delete,
            confirmColor = colors.accentRed,
            onConfirm = {
                val target = entry
                selectedForDelete = null
                viewModel.deleteAllCallsForEntry(target)
            }
        )
    }

    val blockedEntry = selectedBlockedEntry
    if (blockedEntry != null) {
        BlockedCallDetailDialog(
            entry = blockedEntry,
            loadHistory = { viewModel.loadBlockedHistoryForEntry(blockedEntry) },
            onOpenDetails = {
                selectedBlockedEntry = null
                onOpenContactDetails(blockedEntry.contactId, blockedEntry.rawNumber)
            },
            onDismiss = { selectedBlockedEntry = null }
        )
    }
}

@Composable
private fun BlockedCallDetailDialog(
    entry: GroupedCallLog,
    loadHistory: suspend () -> List<CallHistoryEntry>,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    var history by remember(entry.groupKey, entry.latestCallId) { mutableStateOf<List<CallHistoryEntry>>(emptyList()) }
    val scaleAnim = remember { androidx.compose.animation.core.Animatable(0.92f) }
    val alphaAnim = remember { androidx.compose.animation.core.Animatable(0f) }

    androidx.compose.runtime.LaunchedEffect(entry.groupKey, entry.latestCallId) {
        alphaAnim.animateTo(1f, animationSpec = tween(140, easing = FastOutSlowInEasing))
    }
    androidx.compose.runtime.LaunchedEffect(entry.groupKey, entry.latestCallId) {
        scaleAnim.animateTo(1f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f))
    }
    androidx.compose.runtime.LaunchedEffect(entry.groupKey, entry.latestCallId) {
        history = loadHistory()
    }

    val displayNumber = remember(entry.rawNumber, entry.formattedNumber) {
        val raw = entry.rawNumber.trim()
        when {
            raw.isEmpty() || raw == "-1" || raw == "-2" -> "Private number"
            entry.formattedNumber.isNotBlank() -> entry.formattedNumber
            else -> PhoneNumberHelper.formatDisplayNumber(raw)
        }
    }
    val callTimes = remember(history, entry.latestDateMs) {
        if (history.isNotEmpty()) {
            history.take(8).map { PhoneNumberHelper.formatHistoryTimestamp(it.dateMs) }
        } else {
            listOf(PhoneNumberHelper.formatHistoryTimestamp(entry.latestDateMs)).filter { it.isNotBlank() }
        }
    }
    val pillBg = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F5)
    val surfaceBg = if (colors.isDark) Color(0xFF1C1C1E) else Color.White

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 20.dp, vertical = 24.dp),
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
                    .background(surfaceBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accentRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Blocked call",
                        tint = colors.accentRed,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Blocked call",
                    color = colors.accentRed,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (entry.isSavedContact && entry.displayName.isNotBlank() && entry.displayName != displayNumber) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = entry.displayName,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pillBg)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "Number",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = displayNumber,
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.6.dp, color = colors.hairline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (callTimes.size > 1) "Blocked times (${history.size})" else "Time called",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    callTimes.forEachIndexed { idx, timeText ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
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
                                text = timeText,
                                color = colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = if (idx == 0) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                    if (!entry.geocodedLocation.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = entry.geocodedLocation,
                            color = colors.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(pillBg)
                            .clickable {
                                view.playSystemTapSound()
                                onOpenDetails()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Details",
                            color = colors.accentBlue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(pillBg)
                            .clickable {
                                view.playSystemTapSound()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Close",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HyperBlockedSummaryRow(
    blockedCount: Int,
    latestCallerLabel: String,
    latestTimeText: String,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val dividerColor = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)
    val subtitle = buildString {
        if (latestTimeText.isNotEmpty()) append(latestTimeText)
        if (latestCallerLabel.isNotBlank()) {
            if (isNotEmpty()) append(' ')
            append(latestCallerLabel)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                }
                .padding(start = 16.dp, end = 8.dp, top = 11.5.dp, bottom = 11.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(47.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF7A00)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonOff,
                    contentDescription = "Blocked call logs",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (blockedCount > 1) "Blocked call logs($blockedCount)" else "Blocked call logs",
                    color = colors.accentRed,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onClick()
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Open blocked calls",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 77.dp, end = 16.dp),
            thickness = 0.6.dp,
            color = dividerColor
        )
    }
}

@Composable
fun HyperSearchPill(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val fill = if (colors.isDark) Color(0xFF1F1F22) else Color(0xFFE9E9EE)
    val borderColor = if (colors.isDark) Color(0xFF525258) else Color(0xFFC7C7CC)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(fill)
            .border(0.8.dp, borderColor, RoundedCornerShape(23.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = Color(0xFF8E8E93),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = Color(0xFF7C7C82),
                    fontSize = 15.5.sp
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(colors.accentBlue),
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 15.5.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = "Clear search",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HyperRecentCallRow(
    entry: GroupedCallLog,
    hideNumber: Boolean = false,
    isSpam: Boolean = false,
    ghostHoursLeft: Int? = null,
    onRowCallClick: () -> Unit,
    onInfoClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "row_press"
    )
    val isMissed = entry.direction.isMissedOrRejected
    val dividerColor = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = scale.value
                    scaleX = s
                    scaleY = s
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = androidx.compose.material3.ripple(color = colors.accentBlue.copy(alpha = 0.14f)),
                    onClick = {
                        view.playSystemTapSound()
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onRowCallClick()
                    },
                    onLongClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onLongClick()
                    }
                )
                .padding(start = 16.dp, end = 8.dp, top = 11.5.dp, bottom = 11.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                displayName = entry.displayName,
                photoUri = entry.photoUri,
                size = 47.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                // Clean contact name ONLY — no count numbers on side of contact!
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.displayName,
                        color = if (isMissed || isSpam) colors.accentRed else colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isSpam) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.accentRed.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "SPAM",
                                color = colors.accentRed,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    } else if (ghostHoursLeft != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFBF5AF2).copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (ghostHoursLeft <= 0) "Ghost" else "Ghost · ${ghostHoursLeft}h",
                                color = Color(0xFFDFB8FF),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                val isBlocked = entry.direction == CallDirection.BLOCKED
                val displaySubtitle = when {
                    isBlocked -> buildString {
                        if (entry.timestampText.isNotEmpty()) append(entry.timestampText).append(" · ")
                        append("Blocked call")
                    }
                    hideNumber -> buildString {
                        if (entry.timestampText.isNotEmpty()) append(entry.timestampText)
                        val trailing = when {
                            !entry.geocodedLocation.isNullOrBlank() -> entry.geocodedLocation
                            entry.direction == CallDirection.MISSED -> "Missed call"
                            entry.direction == CallDirection.REJECTED -> "Declined"
                            else -> ""
                        }
                        if (trailing.isNotEmpty()) {
                            if (isNotEmpty()) append(' ')
                            append(trailing)
                        }
                    }
                    else -> entry.subtitleText
                }

                if (displaySubtitle.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isBlocked) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = "Blocked call",
                                tint = colors.accentRed.copy(alpha = 0.90f),
                                modifier = Modifier.size(13.5.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = displaySubtitle,
                            color = if (isMissed) colors.accentRed.copy(alpha = 0.85f) else colors.textSecondary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!entry.simBadge.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = colors.cardElevated
                            ) {
                                Text(
                                    text = entry.simBadge,
                                    color = colors.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onInfoClick()
                },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Contact details",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(start = 77.dp, end = 16.dp),
            thickness = 0.6.dp,
            color = dividerColor
        )
    }
}

@Composable
private fun SearchMatchedContactRow(
    contact: ContactSummary,
    hideNumber: Boolean = false,
    onCallClick: () -> Unit,
    onInfoClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val dividerColor = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    view.playSystemTapSound()
                    onCallClick()
                }
                .padding(start = 16.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                displayName = contact.displayName,
                photoUri = contact.photoUri,
                size = 45.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    color = colors.textPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!hideNumber) {
                    contact.primaryNumber?.let { num ->
                        Text(
                            text = num,
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onInfoClick()
                },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Contact details",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 75.dp, end = 16.dp),
            thickness = 0.6.dp,
            color = dividerColor
        )
    }
}

@Composable
private fun EmptyRecentsPlaceholder(
    filter: RecentsFilter,
    hasPermissions: Boolean,
    isSearching: Boolean,
    onSetupClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.card),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = when {
                    !hasPermissions -> "Call log permission needed"
                    isSearching -> "No matches found"
                    filter != RecentsFilter.ALL -> "No ${filter.label.lowercase()}"
                    else -> "No recent calls yet"
                },
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    !hasPermissions -> "Grant Call Log permission to view calls."
                    isSearching -> "Try another name or number."
                    else -> "Tap the green dialpad button below to place a call."
                },
                color = colors.textSecondary,
                fontSize = 14.sp
            )
            if (!hasPermissions) {
                Spacer(modifier = Modifier.height(14.dp))
                TextButton(onClick = onSetupClick) {
                    Text("Open setup", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

package com.hyperdial.app.ui.settings

import android.telecom.TelecomManager
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hyperdial.app.data.model.ContactGroupInfo
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.GroupedCallLog
import com.hyperdial.app.data.repository.BlocklistEntryItem
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.repository.SystemBlocklistRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.ui.components.HyperBottomSheetConfirmDialog
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

private enum class BlocklistPage {
    MAIN,
    BLOCKED_LIST,
    EXCEPTIONS_LIST,
    ADD_NUMBER,
    ADD_PREFIX,
    ADD_CONTACTS_PICKER
}

/**
 * Exact HyperOS Call blocklist settings + full-screen Blocked numbers & regions +
 * Number & region exceptions + Add to list sheet + Add number/prefix screen +
 * Sliding 3-tab Add contacts picker (Recents | Contacts | Groups) —
 * synced two-way with Android's BlockedNumberContract & SEND_TO_VOICEMAIL!
 */
@Composable
fun CallBlocklistScreen(
    contactsRepository: ContactsRepository,
    callLogRepository: CallLogRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentPage by remember { mutableStateOf(BlocklistPage.MAIN) }
    var activeListIsBlocked by remember { mutableStateOf(true) }
    var showAddMethodSheet by remember { mutableStateOf(false) }

    var blockedEntries by remember { mutableStateOf<List<BlocklistEntryItem>>(emptyList()) }
    var exceptionEntries by remember { mutableStateOf<List<BlocklistEntryItem>>(emptyList()) }

    suspend fun refreshLists() {
        blockedEntries = SystemBlocklistRepository.loadMergedBlockedEntries(context, contactsRepository)
        exceptionEntries = SystemBlocklistRepository.loadExceptionEntries(context, contactsRepository)
    }

    LaunchedEffect(Unit) { refreshLists() }

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 360f)) { w ->
                if (forward) w / 4 else -w / 6
            } + fadeIn(tween(180))) togetherWith
                (slideOutHorizontally(tween(170)) { w ->
                    if (forward) -w / 6 else w / 4
                } + fadeOut(tween(140)))
        },
        label = "blocklist_page"
    ) { page ->
        when (page) {
            BlocklistPage.MAIN -> BlocklistSettingsMainPage(
                blockedCount = blockedEntries.size,
                exceptionsCount = exceptionEntries.size,
                onBack = onBack,
                onOpenBlocked = {
                    activeListIsBlocked = true
                    currentPage = BlocklistPage.BLOCKED_LIST
                },
                onOpenExceptions = {
                    activeListIsBlocked = false
                    currentPage = BlocklistPage.EXCEPTIONS_LIST
                }
            )

            BlocklistPage.BLOCKED_LIST -> BlocklistEntriesListPage(
                title = "Blocked numbers and regions",
                emptyLabel = "No blocked numbers.",
                isBlockedList = true,
                entries = blockedEntries,
                onBack = { currentPage = BlocklistPage.MAIN },
                onAddClick = { showAddMethodSheet = true },
                onRemoveEntry = { entry ->
                    scope.launch {
                        SystemBlocklistRepository.unblockEntry(context, entry.value)
                        refreshLists()
                        Toast.makeText(context, "Unblocked everywhere", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenSystemBlocklist = {
                    val telecom = context.getSystemService(TelecomManager::class.java)
                    val intent = runCatching { telecom?.createManageBlockedNumbersIntent() }.getOrNull()
                    if (intent != null) {
                        runCatching { context.startActivity(intent) }
                    } else {
                        Toast.makeText(context, "Set ChaOS Dialer as default phone app first", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            BlocklistPage.EXCEPTIONS_LIST -> BlocklistEntriesListPage(
                title = "Number and region exceptions",
                emptyLabel = "No exceptions.",
                isBlockedList = false,
                entries = exceptionEntries,
                onBack = { currentPage = BlocklistPage.MAIN },
                onAddClick = { showAddMethodSheet = true },
                onRemoveEntry = { entry ->
                    DialerPreferences.removeExceptionPattern(context, entry.value)
                    scope.launch { refreshLists() }
                },
                onOpenSystemBlocklist = {}
            )

            BlocklistPage.ADD_NUMBER, BlocklistPage.ADD_PREFIX -> {
                val isPrefix = page == BlocklistPage.ADD_PREFIX
                AddNumberOrPrefixPage(
                    isBlockedList = activeListIsBlocked,
                    isPrefix = isPrefix,
                    onCancel = {
                        currentPage = if (activeListIsBlocked) BlocklistPage.BLOCKED_LIST else BlocklistPage.EXCEPTIONS_LIST
                    },
                    onConfirm = { input, blockCalls, blockSms ->
                        scope.launch {
                            if (activeListIsBlocked) {
                                SystemBlocklistRepository.blockEntries(
                                    context = context,
                                    values = listOf(input),
                                    isPrefix = isPrefix,
                                    blockCalls = blockCalls,
                                    blockSms = blockSms
                                )
                                Toast.makeText(
                                    context,
                                    if (isPrefix) "Prefix added to blocklist" else "Blocked across dialers",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                DialerPreferences.addExceptionPattern(context, input)
                                Toast.makeText(context, "Added to exceptions", Toast.LENGTH_SHORT).show()
                            }
                            refreshLists()
                            currentPage = if (activeListIsBlocked) BlocklistPage.BLOCKED_LIST else BlocklistPage.EXCEPTIONS_LIST
                        }
                    }
                )
            }

            BlocklistPage.ADD_CONTACTS_PICKER -> BlocklistContactsPickerPage(
                contactsRepository = contactsRepository,
                callLogRepository = callLogRepository,
                onCancel = {
                    currentPage = if (activeListIsBlocked) BlocklistPage.BLOCKED_LIST else BlocklistPage.EXCEPTIONS_LIST
                },
                onConfirmNumbers = { selectedNumbers ->
                    scope.launch {
                        if (activeListIsBlocked) {
                            SystemBlocklistRepository.blockEntries(
                                context = context,
                                values = selectedNumbers,
                                isPrefix = false,
                                blockCalls = true,
                                blockSms = true
                            )
                            Toast.makeText(
                                context,
                                "Blocked ${selectedNumbers.size} number(s) across dialers",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            selectedNumbers.forEach { num ->
                                DialerPreferences.addExceptionPattern(context, num)
                            }
                            Toast.makeText(
                                context,
                                "Added ${selectedNumbers.size} exception(s)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        refreshLists()
                        currentPage = if (activeListIsBlocked) BlocklistPage.BLOCKED_LIST else BlocklistPage.EXCEPTIONS_LIST
                    }
                }
            )
        }
    }

    if (showAddMethodSheet) {
        AddToListBottomSheet(
            onDismiss = { showAddMethodSheet = false },
            onAddPhoneNumber = {
                showAddMethodSheet = false
                currentPage = BlocklistPage.ADD_NUMBER
            },
            onAddPrefix = {
                showAddMethodSheet = false
                currentPage = BlocklistPage.ADD_PREFIX
            },
            onAddContacts = {
                showAddMethodSheet = false
                currentPage = BlocklistPage.ADD_CONTACTS_PICKER
            }
        )
    }
}

@Composable
private fun BlocklistSettingsMainPage(
    blockedCount: Int,
    exceptionsCount: Int,
    onBack: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenExceptions: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors

    val blockAllCalls by DialerPreferences.blockAllCalls.collectAsState()
    val blockStrangers by DialerPreferences.blockStrangers.collectAsState()
    val blockForwarded by DialerPreferences.blockForwardedCalls.collectAsState()
    val blockBlank by DialerPreferences.blockBlankNumbers.collectAsState()

    var showConfirmStrangers by remember { mutableStateOf(false) }
    var showConfirmBlockAll by remember { mutableStateOf(false) }

    val showSubRules = !blockStrangers && !blockAllCalls

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
            text = "Call blocklist settings",
            color = colors.textPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Block all calls",
                        checked = blockAllCalls,
                        onCheckedChange = { enable ->
                            if (enable) showConfirmBlockAll = true
                            else DialerPreferences.setBlockAllCalls(context, false)
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Block calls from strangers",
                        checked = blockStrangers,
                        onCheckedChange = { enable ->
                            if (enable) showConfirmStrangers = true
                            else DialerPreferences.setBlockStrangers(context, false)
                        }
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = showSubRules,
                    enter = fadeIn() + expandVertically(spring(dampingRatio = 0.72f, stiffness = 380f)),
                    exit = fadeOut() + shrinkVertically(spring(dampingRatio = 0.80f, stiffness = 460f))
                ) {
                    Column {
                        HyperCardSectionLabel(
                            title = "Block calls from strangers",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 18.dp) {
                            HyperBouncySwitchRow(
                                title = "Forwarded calls",
                                checked = blockForwarded,
                                onCheckedChange = { DialerPreferences.setBlockForwardedCalls(context, it) }
                            )
                            HyperHairlineDivider()
                            HyperBouncySwitchRow(
                                title = "Blank numbers",
                                checked = blockBlank,
                                onCheckedChange = { DialerPreferences.setBlockBlankNumbers(context, it) }
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Manage blocklist",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        AnimatedVisibility(
                            visible = showSubRules,
                            enter = fadeIn() + expandVertically(spring(dampingRatio = 0.72f, stiffness = 380f)),
                            exit = fadeOut() + shrinkVertically(spring(dampingRatio = 0.80f, stiffness = 460f))
                        ) {
                            Column {
                                HyperBouncySettingsRow(
                                    title = "Blocked numbers and regions",
                                    subtitle = "Block calls and messages from specific numbers and regions",
                                    valueText = "$blockedCount items",
                                    onClick = onOpenBlocked
                                )
                                HyperHairlineDivider()
                            }
                        }
                        HyperBouncySettingsRow(
                            title = "Number and region exceptions",
                            subtitle = "Don't block calls and messages from numbers and regions in your exceptions",
                            valueText = "$exceptionsCount items",
                            onClick = onOpenExceptions
                        )
                    }
                }
            }
        }
    }

    if (showConfirmStrangers) {
        HyperBottomSheetConfirmDialog(
            onDismiss = { showConfirmStrangers = false },
            title = "Block calls from strangers?",
            message = "Calls from any number that isn't in your number and region exceptions or contacts will be ended automatically. Block anyway?",
            confirmLabel = "Block",
            confirmColor = colors.accentRed,
            onConfirm = {
                showConfirmStrangers = false
                DialerPreferences.setBlockStrangers(context, true)
            }
        )
    }

    if (showConfirmBlockAll) {
        HyperBottomSheetConfirmDialog(
            onDismiss = { showConfirmBlockAll = false },
            title = "Block all calls?",
            message = "All incoming calls except emergency numbers and your exceptions will be ended automatically. Block anyway?",
            confirmLabel = "Block",
            confirmColor = colors.accentRed,
            onConfirm = {
                showConfirmBlockAll = false
                DialerPreferences.setBlockAllCalls(context, true)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlocklistEntriesListPage(
    title: String,
    emptyLabel: String,
    isBlockedList: Boolean,
    entries: List<BlocklistEntryItem>,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onRemoveEntry: (BlocklistEntryItem) -> Unit,
    onOpenSystemBlocklist: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    var pendingRemove by remember { mutableStateOf<BlocklistEntryItem?>(null) }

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
                text = title,
                color = colors.textPrimary,
                fontSize = 31.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.textTertiary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = emptyLabel,
                            color = colors.textSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        HyperCard(cornerRadius = 20.dp) {
                            entries.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                view.playSystemTapSound()
                                                pendingRemove = entry
                                            },
                                            onLongClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                pendingRemove = entry
                                            }
                                        )
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.contactName ?: entry.value,
                                            color = colors.textPrimary,
                                            fontSize = 16.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.contactName != null || entry.isPrefix) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = if (entry.isPrefix) "Prefix" else entry.value,
                                                color = colors.textSecondary,
                                                fontSize = 13.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (isBlockedList) entry.modeLabel else "Allowed",
                                        color = colors.textSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.End,
                                        lineHeight = 17.sp
                                    )
                                }
                                if (idx < entries.lastIndex) {
                                    HyperHairlineDivider(startIndent = 18.dp)
                                }
                            }
                        }
                    }

                    if (isBlockedList && PermissionsHelper.isDefaultDialer(context)) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Manage system blocklist",
                                    color = colors.accentBlue,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onOpenSystemBlocklist)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Exact floating centered "+ Add" pill matching reference screenshots
        Surface(
            onClick = {
                view.playSystemTapSound()
                onAddClick()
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
                modifier = Modifier.padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddCircleOutline,
                    contentDescription = "Add",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(23.dp)
                )
                Text(
                    text = "Add",
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    pendingRemove?.let { entry ->
        HyperBottomSheetConfirmDialog(
            onDismiss = { pendingRemove = null },
            title = if (isBlockedList) "Remove from blocklist?" else "Remove exception?",
            message = if (isBlockedList) {
                "Unblock ${entry.contactName ?: entry.value} across all dialers on this phone?"
            } else {
                "Remove ${entry.contactName ?: entry.value} from exceptions?"
            },
            confirmLabel = if (isBlockedList) "Unblock" else "Remove",
            confirmColor = colors.accentRed,
            onConfirm = {
                val target = entry
                pendingRemove = null
                onRemoveEntry(target)
            }
        )
    }
}

@Composable
private fun AddToListBottomSheet(
    onDismiss: () -> Unit,
    onAddPhoneNumber: () -> Unit,
    onAddPrefix: () -> Unit,
    onAddContacts: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 340f))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f * progress.value.coerceIn(0f, 1f)))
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
                        translationY = (1f - progress.value) * 160f
                        alpha = (progress.value * 1.8f).coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(30.dp))
                    .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Add to list",
                    color = colors.textSecondary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(14.dp))
                SheetOptionRow("Add phone number") {
                    view.playSystemTapSound()
                    onAddPhoneNumber()
                }
                SheetOptionRow("Add prefix") {
                    view.playSystemTapSound()
                    onAddPrefix()
                }
                SheetOptionRow("Add contacts") {
                    view.playSystemTapSound()
                    onAddContacts()
                }
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F5))
                        .clickable {
                            view.playSystemTapSound()
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetOptionRow(label: String, onClick: () -> Unit) {
    val colors = HyperTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AddNumberOrPrefixPage(
    isBlockedList: Boolean,
    isPrefix: Boolean,
    onCancel: () -> Unit,
    onConfirm: (input: String, blockCalls: Boolean, blockSms: Boolean) -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    var input by remember { mutableStateOf("") }
    var blockSms by remember { mutableStateOf(true) }
    var blockCalls by remember { mutableStateOf(true) }
    val canSubmit = input.trim().isNotEmpty() && (!isBlockedList || blockCalls || blockSms)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onCancel()
                }
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textPrimary, modifier = Modifier.size(25.dp))
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                enabled = canSubmit,
                onClick = {
                    view.playSystemTapSound()
                    onConfirm(input.trim(), blockCalls, blockSms)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Save",
                    tint = if (canSubmit) colors.accentBlue else colors.textTertiary,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        Text(
            text = when {
                isBlockedList && isPrefix -> "Add prefix"
                isBlockedList -> "Add to blocklist"
                isPrefix -> "Add exception prefix"
                else -> "Add exception"
            },
            color = colors.textPrimary,
            fontSize = 31.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFEBEBF0))
                .border(1.8.dp, colors.accentBlue, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (input.isEmpty()) {
                Text(
                    text = if (isPrefix) "Enter prefix (e.g. 140, +4420)" else "Enter phone number",
                    color = colors.textTertiary,
                    fontSize = 16.5.sp
                )
            }
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                cursorBrush = SolidColor(colors.accentBlue),
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 17.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = when {
                isBlockedList && isPrefix -> "Block numbers starting with this prefix"
                isBlockedList -> "Add number to blocklist"
                else -> "Calls matching this will never be blocked"
            },
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
        )

        if (isBlockedList) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HyperCircularCheckOption("Block SMS", blockSms) {
                    view.playSystemTapSound()
                    blockSms = !blockSms
                }
                HyperCircularCheckOption("Block calls", blockCalls) {
                    view.playSystemTapSound()
                    blockCalls = !blockCalls
                }
            }
        }
    }
}

@Composable
private fun HyperCircularCheckOption(label: String, checked: Boolean, onClick: () -> Unit) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) colors.accentBlue else Color.Transparent)
                .border(1.5.dp, if (checked) colors.accentBlue else colors.textTertiary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, color = colors.textPrimary, fontSize = 15.5.sp)
    }
}

@Composable
private fun BlocklistContactsPickerPage(
    contactsRepository: ContactsRepository,
    callLogRepository: CallLogRepository,
    onCancel: () -> Unit,
    onConfirmNumbers: (List<String>) -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val tabs = remember { listOf("Recents", "Contacts", "Groups") }
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })

    var contacts by remember { mutableStateOf<List<ContactSummary>>(emptyList()) }
    var recents by remember { mutableStateOf<List<GroupedCallLog>>(emptyList()) }
    var groups by remember { mutableStateOf<List<ContactGroupInfo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    val selectedNumbers = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        contacts = contactsRepository.getContacts()
        recents = callLogRepository.getGroupedCallLogs(limit = 500)
        groups = contactsRepository.getContactGroups()
    }

    fun toggleNumber(raw: String) {
        val norm = PhoneNumberHelper.normalizeForGrouping(raw)
        val existingIdx = selectedNumbers.indexOfFirst { PhoneNumberHelper.normalizeForGrouping(it) == norm }
        if (existingIdx >= 0) {
            selectedNumbers.removeAt(existingIdx)
        } else if (selectedNumbers.size < 50) {
            selectedNumbers.add(raw)
        }
    }

    fun isSelected(raw: String): Boolean {
        val norm = PhoneNumberHelper.normalizeForGrouping(raw)
        return selectedNumbers.any { PhoneNumberHelper.normalizeForGrouping(it) == norm }
    }

    val pagePos = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = {
                    view.playSystemTapSound()
                    onCancel()
                },
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.accentBlue, modifier = Modifier.size(26.dp))
            }
            Text(
                text = "Add contacts",
                color = colors.accentBlue,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Smooth GPU Sliding 3-Segment Control: Recents | Contacts | Groups
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                .padding(3.dp)
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val segW = maxWidth / 3f
                Box(
                    modifier = Modifier
                        .width(segW)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = segW.toPx() * pagePos
                        }
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0x38FFFFFF) else Color(0xFFECECF1))
                )
            }
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, label ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable {
                                view.playSystemTapSound()
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        idx,
                                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.textPrimary else colors.textSecondary,
                            fontSize = 14.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Pill Search Bar showing total contact number count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFF1F1F22) else Color(0xFFEBEBF0))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "${contacts.sumOf { it.phoneNumbers.size }} numbers",
                        color = colors.textTertiary,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    cursorBrush = SolidColor(colors.accentBlue),
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val q = searchQuery.trim().lowercase()
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.weight(1f)
        ) { pageIdx ->
            when (pageIdx) {
                0 -> {
                    val filteredRecents = remember(recents, q) {
                        recents.filter {
                            it.rawNumber.isNotBlank() && (
                                q.isEmpty() || it.displayName.lowercase().contains(q) || it.rawNumber.contains(q)
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredRecents, key = { it.groupKey }) { entry ->
                            PickerCheckRow(
                                title = entry.displayName,
                                subtitle = entry.formattedNumber,
                                checked = isSelected(entry.rawNumber),
                                onClick = {
                                    view.playSystemTapSound()
                                    toggleNumber(entry.rawNumber)
                                }
                            )
                        }
                    }
                }

                1 -> {
                    val filteredContacts = remember(contacts, q) {
                        contacts.filter { c ->
                            c.phoneNumbers.isNotEmpty() && (
                                q.isEmpty() || c.displayName.lowercase().contains(q) ||
                                    c.phoneNumbers.any { it.contains(q) }
                            )
                        }
                    }
                    val favs = filteredContacts.filter { it.isStarred }
                    val grouped = filteredContacts.groupBy { PhoneNumberHelper.deriveSortLetter(it.displayName) }
                        .toSortedMap()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        if (favs.isNotEmpty()) {
                            item {
                                Text(
                                    text = "FAVOURITES",
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                            }
                            items(favs, key = { "fav_${it.id}" }) { c ->
                                val num = c.primaryNumber ?: return@items
                                PickerCheckRow(
                                    title = c.displayName,
                                    subtitle = PhoneNumberHelper.formatDisplayNumber(num),
                                    checked = isSelected(num),
                                    onClick = {
                                        view.playSystemTapSound()
                                        toggleNumber(num)
                                    }
                                )
                            }
                        }
                        grouped.forEach { (letter, list) ->
                            item(key = "hdr_$letter") {
                                Text(
                                    text = letter,
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                            }
                            items(list, key = { "c_${letter}_${it.id}" }) { c ->
                                val num = c.primaryNumber ?: return@items
                                PickerCheckRow(
                                    title = c.displayName,
                                    subtitle = PhoneNumberHelper.formatDisplayNumber(num),
                                    checked = isSelected(num),
                                    onClick = {
                                        view.playSystemTapSound()
                                        toggleNumber(num)
                                    }
                                )
                            }
                        }
                    }
                }

                else -> {
                    val filteredGroups = remember(groups, q) {
                        groups.filter { q.isEmpty() || it.title.lowercase().contains(q) }
                    }
                    if (filteredGroups.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No contact groups found", color = colors.textSecondary, fontSize = 15.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredGroups, key = { it.id }) { grp ->
                                HyperCard(cornerRadius = 16.dp) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                view.playSystemTapSound()
                                                Toast.makeText(
                                                    view.context,
                                                    "Tap contacts in ${grp.title} or switch to Contacts tab",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Group, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(grp.title, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                            Text("${grp.memberCount} contacts", color = colors.textSecondary, fontSize = 12.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom bar: Selected count (0/50) + blue OK pill
        HorizontalDivider(thickness = 0.6.dp, color = colors.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Selected (${selectedNumbers.size}/50)",
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selectedNumbers.isNotEmpty()) colors.accentBlue else colors.accentBlue.copy(alpha = 0.28f)
                    )
                    .clickable(enabled = selectedNumbers.isNotEmpty()) {
                        view.playSystemTapSound()
                        onConfirmNumbers(selectedNumbers.toList())
                    }
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("OK", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PickerCheckRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) colors.accentBlue else Color.Transparent)
                .border(1.5.dp, if (checked) colors.accentBlue else colors.textTertiary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

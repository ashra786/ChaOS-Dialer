package com.hyperdial.app.ui.contacts

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.ui.components.ContactAvatar
import com.hyperdial.app.ui.components.HyperAnimatedMoreButton
import com.hyperdial.app.ui.components.HyperGlassPopupHost
import com.hyperdial.app.ui.components.HyperMenuMorphContent
import com.hyperdial.app.ui.components.HyperPopupOptionRow
import com.hyperdial.app.ui.components.hyperBackdropBlur
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.recents.HyperSearchPill
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

private val FULL_INDEX_RAIL = listOf("♥") + ('A'..'Z').map { it.toString() } + listOf("#")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    onOpenContactDetails: (Long?, String?) -> Unit,
    onOpenSettings: () -> Unit,
    onCollapseFractionChanged: (Float) -> Unit = {},
    showTopChrome: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var filterExpanded by remember { mutableStateOf(false) }
    var activeScrollSymbol by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh(force = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Smooth HyperOS collapsing title fraction (video 18.21s - 20.74s)
    val isCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 72
        }
    }
    val collapseFraction by animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "contacts_collapse"
    )
    val safeCollapse = collapseFraction.coerceIn(0f, 1f)
    androidx.compose.runtime.LaunchedEffect(safeCollapse) {
        onCollapseFractionChanged(safeCollapse)
    }
    val extraTopOffset = (26f * (1f - safeCollapse)).coerceAtLeast(0f).dp

    val isOverlayOpen = state.showGroupsSheet || state.showSyncSheet
    val overlayDimAlpha = animateFloatAsState(
        targetValue = if (isOverlayOpen) 0.22f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "contacts_overlay_dim"
    )

    val symbolIndexMap = remember(state.sections, state.favorites, state.ownerProfile, state.searchQuery) {
        buildMap {
            var idx = 1 // header_block
            if (state.searchQuery.isBlank()) {
                idx += 1 // My groups
                if (state.ownerProfile != null) idx += 1 // Owner row
            }
            if (state.favorites.isNotEmpty()) {
                put("♥", idx)
                idx += 1 + state.favorites.size
            }
            state.sections.forEach { (letter, list) ->
                put(letter, idx)
                idx += 1 + list.size
            }
        }
    }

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
                        text = LocalAppStrings.current.contacts,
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

            // Animated Google sync status toast pill
            AnimatedVisibility(
                visible = state.statusBanner != null,
                enter = slideInVertically { -it / 2 } + fadeIn(),
                exit = slideOutVertically { -it / 2 } + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { viewModel.dismissBanner() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.syncSummary.isSyncing) {
                            CircularProgressIndicator(
                                color = colors.accentBlue,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = colors.accentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = state.statusBanner.orEmpty(),
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 0.dp, end = 28.dp, bottom = 112.dp)
                ) {
                    // Pill Search Bar (slides horizontally underneath stationary Contacts/Recents title!)
                    item(key = "contacts_header_block", contentType = "header_block") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            if (showTopChrome) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = LocalAppStrings.current.contacts,
                                        color = colors.accentBlue,
                                        fontSize = 35.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = (-0.5).sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 4.dp)
                                            .graphicsLayer { alpha = (1f - safeCollapse).coerceIn(0f, 1f) }
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            } else {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            HyperSearchPill(
                                query = state.searchQuery,
                                placeholder = LocalAppStrings.current.searchContacts,
                                onQueryChange = viewModel::updateSearchQuery
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    // "My groups" Row (green circular people icon + chevron)
                    if (state.searchQuery.isBlank()) {
                        item(key = "my_groups_row", contentType = "action") {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.openGroupsSheet() }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        com.hyperdial.app.ui.theme.HyperGreenBright,
                                                        HyperGreen,
                                                        com.hyperdial.app.ui.theme.HyperGreenDeep
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = "My groups",
                                        color = colors.textPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.textTertiary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 8.dp),
                                    thickness = 0.6.dp,
                                    color = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)
                                )
                            }
                        }

                        // Owner / My Card Row (exact match to screenshot 2!)
                        state.ownerProfile?.let { owner ->
                            item(key = "owner_profile_row", contentType = "owner") {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.openSyncSheet() }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ContactAvatar(
                                            displayName = owner.displayName,
                                            photoUri = owner.photoUri,
                                            size = 44.dp,
                                            useMonogramFallback = true,
                                            monogramColor = Color(0xFF7D625B)
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text(
                                            text = owner.displayName,
                                            color = colors.textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 76.dp, end = 8.dp),
                                        thickness = 0.6.dp,
                                        color = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)
                                    )
                                }
                            }
                        }
                    }

                    if (state.sections.isEmpty() && !state.isLoading) {
                        item(key = "contacts_empty", contentType = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Contacts,
                                        contentDescription = null,
                                        tint = colors.textTertiary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (state.searchQuery.isNotBlank()) {
                                            "No matching contacts"
                                        } else {
                                            "No contacts in this filter"
                                        },
                                        color = colors.textPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            if (state.selectedAccountKey != ContactsRepository.ACCOUNT_FILTER_ALL) {
                                                viewModel.selectAccountBucket(ContactsRepository.ACCOUNT_FILTER_ALL)
                                            } else {
                                                viewModel.openSyncSheet()
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue)
                                    ) {
                                        Text(
                                            if (state.selectedAccountKey != ContactsRepository.ACCOUNT_FILTER_ALL) {
                                                "Show all contacts"
                                            } else {
                                                "Sync Google contacts"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Pinned FAVOURITES section (divider ONLY between categories, not every row!)
                    if (state.favorites.isNotEmpty()) {
                        stickyHeader(key = "header_favourites", contentType = "section_hdr") {
                            SectionHeaderBand(title = "FAVOURITES", showTopDivider = false)
                        }
                        items(
                            items = state.favorites,
                            key = { "fav_${it.id}" },
                            contentType = { "contact_row" }
                        ) { fav ->
                            HyperContactRow(
                                contact = fav,
                                onClick = { onOpenContactDetails(fav.id, fav.primaryNumber) }
                            )
                        }
                    }

                    // Alphabetical sticky A–Z sections (divider strictly between category blocks!)
                    state.sections.entries.forEachIndexed { sectionIndex, (letter, contactsInSection) ->
                        stickyHeader(key = "header_$letter", contentType = "section_hdr") {
                            SectionHeaderBand(
                                title = letter,
                                showTopDivider = sectionIndex > 0 || state.favorites.isNotEmpty()
                            )
                        }
                        items(
                            items = contactsInSection,
                            key = { "c_${it.id}" },
                            contentType = { "contact_row" }
                        ) { contact ->
                            HyperContactRow(
                                contact = contact,
                                onClick = {
                                    onOpenContactDetails(contact.id, contact.primaryNumber)
                                }
                            )
                        }
                    }
                }

                // Signature Pill-Shaped Vertical Fast-Scroll Rail (♥ + A–Z + #)
                HyperIndexRail(
                    symbols = FULL_INDEX_RAIL,
                    availableSymbols = symbolIndexMap.keys,
                    onSymbolSelected = { symbol ->
                        activeScrollSymbol = symbol
                        symbolIndexMap[symbol]?.let { idx ->
                            scope.launch { listState.scrollToItem(idx) }
                        }
                    },
                    onDragEnd = { activeScrollSymbol = null },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp, top = 74.dp, bottom = 104.dp)
                )

                // Floating Letter Bubble Indicator during fast-scroll drag
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeScrollSymbol != null,
                    enter = fadeIn(tween(100)) + scaleIn(
                        initialScale = 0.65f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                    ),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.75f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.accentBlue.copy(alpha = 0.90f))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activeScrollSymbol.orEmpty(),
                            color = Color.White,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pure-GPU dim overlay replacing per-frame animated RenderEffect blur reallocations
        if (overlayDimAlpha.value > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = overlayDimAlpha.value }
                    .background(Color.Black)
            )
        }

        // Bottom subtle OLED fade beneath floating glass pill bar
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

        if (showTopChrome) {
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
                    activeSubtitle = state.selectedAccountLabel,
                    filterExpanded = filterExpanded,
                    onToggleFilter = { filterExpanded = !filterExpanded },
                    filterOptionsContent = {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            state.accountBuckets.forEach { bucket ->
                                HyperPopupOptionRow(
                                    title = bucket.label,
                                    subtitle = if (bucket.key == ContactsRepository.ACCOUNT_FILTER_ALL) null else bucket.subtitle,
                                    selected = state.selectedAccountKey == bucket.key,
                                    onClick = {
                                        viewModel.selectAccountBucket(bucket.key)
                                        showOverflowMenu = false
                                        filterExpanded = false
                                    }
                                )
                            }
                        }
                    },
                    secondaryContent = {
                        HyperPopupOptionRow(
                            title = "Sync Google contacts",
                            onClick = {
                                showOverflowMenu = false
                                viewModel.openSyncSheet()
                            }
                        )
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

    // "My groups" Modal Dialog
    if (state.showGroupsSheet) {
        AlertDialog(
            onDismissRequest = viewModel::dismissGroupsSheet,
            containerColor = colors.cardElevated,
            title = { Text("My groups", color = colors.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.accountBuckets.forEach { bucket ->
                        GroupSummaryItem(
                            title = bucket.label,
                            tint = when {
                                bucket.key == ContactsRepository.ACCOUNT_FILTER_ALL -> colors.accentBlue
                                bucket.accountType.equals(ContactsRepository.GOOGLE_ACCOUNT_TYPE, true) -> colors.accentGreen
                                else -> colors.accentOrange
                            },
                            onClick = {
                                viewModel.selectAccountBucket(bucket.key)
                                viewModel.dismissGroupsSheet()
                            }
                        )
                    }
                    if (state.groups.isNotEmpty()) {
                        HorizontalDivider(color = colors.hairline)
                        state.groups.forEach { grp ->
                            GroupSummaryItem(
                                title = "${grp.title} (${grp.memberCount})",
                                tint = colors.textSecondary,
                                onClick = viewModel::dismissGroupsSheet
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissGroupsSheet()
                        viewModel.openSyncSheet()
                    }
                ) {
                    Text("Sync Google", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissGroupsSheet) {
                    Text("Close", color = colors.textPrimary)
                }
            }
        )
    }

    // Google Contacts Sync Modal Dialog
    if (state.showSyncSheet) {
        val sync = state.syncSummary
        AlertDialog(
            onDismissRequest = viewModel::dismissSyncSheet,
            containerColor = colors.cardElevated,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Sync, null, tint = colors.accentBlue, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google Contacts Sync", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${sync.totalContacts} total · ${sync.googleContactsCount} from Google · ${sync.localContactsCount} other",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    if (sync.accounts.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.card,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No Google accounts found yet. Add your Google account or enable Contacts sync in system settings.",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        sync.accounts.forEach { acc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.card,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.accountName,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${acc.contactCount} contacts · Auto-sync ${if (acc.isAutoSyncEnabled) "ON" else "OFF"}",
                                            color = if (acc.isAutoSyncEnabled) colors.accentGreen else colors.accentOrange,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(viewModel.createSyncSettingsIntent()) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Account sync settings", color = colors.textPrimary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissSyncSheet()
                        viewModel.syncGoogleContacts()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue)
                ) {
                    Text("Sync now", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSyncSheet) {
                    Text("Close", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeaderBand(
    title: String,
    showTopDivider: Boolean = false
) {
    val colors = HyperTheme.colors
    val dividerColor = if (colors.isDark) Color(0xFF333338) else Color(0xFFD2D2DA)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.96f))
    ) {
        if (showTopDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp),
                thickness = 0.6.dp,
                color = dividerColor
            )
        }
        Text(
            text = title,
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 6.dp)
        )
    }
}

@Composable
private fun HyperContactRow(
    contact: ContactSummary,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "contact_press"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(color = colors.accentBlue.copy(alpha = 0.14f)),
                onClick = {
                    view.playSystemTapSound()
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(
            displayName = contact.displayName,
            photoUri = contact.photoUri,
            size = 44.dp
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = contact.displayName,
            color = colors.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GroupSummaryItem(
    title: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(tint)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun HyperIndexRail(
    symbols: List<String>,
    availableSymbols: Set<String>,
    onSymbolSelected: (String) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    var railHeightPx by remember { mutableIntStateOf(1) }
    var lastSymbol by remember { mutableStateOf<String?>(null) }

    fun selectAt(yPx: Float) {
        val fraction = (yPx / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
        val idx = (fraction * symbols.size).toInt().coerceIn(0, symbols.lastIndex)
        val sym = symbols[idx]
        if (sym != lastSymbol) {
            lastSymbol = sym
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onSymbolSelected(sym)
        }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .width(22.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (colors.isDark) Color(0xCC121214) else Color(0xCCF2F2F7))
            .border(
                0.5.dp,
                if (colors.isDark) Color(0x22FFFFFF) else Color(0x18000000),
                RoundedCornerShape(14.dp)
            )
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(symbols) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> selectAt(offset.y) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        selectAt(change.position.y)
                    },
                    onDragEnd = {
                        lastSymbol = null
                        onDragEnd()
                    },
                    onDragCancel = {
                        lastSymbol = null
                        onDragEnd()
                    }
                )
            }
            .padding(vertical = 6.dp)
    ) {
        // Adaptive symbol sizing so all 28 items (♥ A–Z #) fit cleanly on short 720p Moto G/E screens too
        val perItemDp = (maxHeight / symbols.size.coerceAtLeast(1))
        val adaptiveFontSp = (perItemDp.value * 0.62f).coerceIn(7f, 9.5f).sp
        val adaptiveLineSp = (perItemDp.value * 0.72f).coerceIn(8f, 11f).sp
        val adaptiveIconDp = (perItemDp.value * 0.68f).coerceIn(7f, 10f).dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            symbols.forEach { symbol ->
                if (symbol == "♥") {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Favorites",
                        tint = colors.accentRed,
                        modifier = Modifier
                            .size(adaptiveIconDp)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSymbolSelected("♥")
                                onDragEnd()
                            }
                    )
                } else {
                    val active = symbol in availableSymbols
                    Text(
                        text = symbol,
                        color = if (active) colors.textPrimary else colors.textTertiary.copy(alpha = 0.65f),
                        fontSize = adaptiveFontSp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        lineHeight = adaptiveLineSp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

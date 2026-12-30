package com.hyperdial.app.ui.details

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.HapticFeedbackConstants
import android.media.RingtoneManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.VideoProfile
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.hyperdial.app.data.model.CallDirection
import com.hyperdial.app.data.model.CallHistoryEntry
import com.hyperdial.app.data.model.ConnectedAppGroup
import com.hyperdial.app.data.model.ConnectedAppInfo
import com.hyperdial.app.data.model.PhoneNumberInfo
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.ui.components.CallNoteEditorDialog
import com.hyperdial.app.ui.components.CallbackReminderDialog
import com.hyperdial.app.ui.components.ContactAvatar
import com.hyperdial.app.ui.components.HyperAnimatedMoreButton
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperGlassPopupHost
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.HyperPopupOptionRow
import com.hyperdial.app.ui.components.VCardQrDialog
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailsScreen(
    viewModel: ContactDetailsViewModel,
    onEditContact: (Long?, String?) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
    val reportedSpam by DialerPreferences.reportedSpamNumbers.collectAsState()
    val preCallNotesEnabled by DialerPreferences.preCallNotesEnabled.collectAsState()
    val callbackRemindersEnabled by DialerPreferences.callbackRemindersEnabled.collectAsState()
    val privateVaultEnabled by DialerPreferences.privateVaultEnabled.collectAsState()
    val dndBypassEnabled by DialerPreferences.dndBypassEnabled.collectAsState()
    val vaultIds by PowerFeaturesStore.vaultContactIds.collectAsState()
    val vaultNumbers by PowerFeaturesStore.vaultNumbers.collectAsState()
    val vipNumbers by PowerFeaturesStore.vipNumbers.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var noteRefreshTick by remember { mutableStateOf(0) }
    var selectedAppGroup by remember { mutableStateOf<ConnectedAppGroup?>(null) }
    var pendingVideoNumber by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val number = pendingVideoNumber
        pendingVideoNumber = null
        if (granted && !number.isNullOrBlank()) {
            PermissionsHelper.placeCall(
                context = context,
                rawNumber = number,
                phoneAccountHandle = PermissionsHelper.findVideoCapablePhoneAccount(context),
                videoState = VideoProfile.STATE_BIDIRECTIONAL
            )
        } else if (!granted) {
            Toast.makeText(
                context,
                "Camera permission is required for video calls",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun startNativeVideoCall(number: String) {
        if (!PermissionsHelper.isNativeVideoCallingAvailable(context)) {
            Toast.makeText(
                context,
                "Carrier video calling (ViLTE) is unavailable on this SIM/network",
                Toast.LENGTH_LONG
            ).show()
        }
        if (PermissionsHelper.hasCameraPermission(context)) {
            PermissionsHelper.placeCall(
                context = context,
                rawNumber = number,
                phoneAccountHandle = PermissionsHelper.findVideoCapablePhoneAccount(context),
                videoState = VideoProfile.STATE_BIDIRECTIONAL
            )
        } else {
            pendingVideoNumber = number
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Smoothly show contact name in top bar when hero profile header scrolls away
    val showCollapsedTitle by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 220
        }
    }

    // Android Photo Picker (PickVisualMedia) for updating contact avatar
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updatePhoto(uri)
        }
    }

    // Android Photo Picker for per-contact Calling Wallpaper
    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateCallingWallpaper(uri)
        }
    }

    // System Ringtone Picker (ACTION_RINGTONE_PICKER) for CUSTOM_RINGTONE
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            viewModel.updateRingtone(pickedUri)
        }
    }

    // Refresh automatically on resume (e.g. after returning from in-app Edit Contact)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.loadAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(state.pendingShareIntent) {
        state.pendingShareIntent?.let { shareIntent ->
            runCatching { context.startActivity(shareIntent) }
            viewModel.consumeShareIntent()
        }
    }

    LaunchedEffect(state.shouldNavigateBack) {
        if (state.shouldNavigateBack) {
            viewModel.consumeNavigateBack()
            onBack()
        }
    }

    val detail = state.detail
    val primaryRawNumber = detail?.phoneNumbers?.firstOrNull()?.number.orEmpty()
    val normalizedPrimaryNumber = remember(primaryRawNumber) {
        PhoneNumberHelper.normalizeForGrouping(primaryRawNumber)
    }
    val isMarkedSpam = detail != null &&
        !detail.isSavedContact &&
        normalizedPrimaryNumber.isNotEmpty() &&
        reportedSpam.contains(normalizedPrimaryNumber)
    val isInVault = remember(detail, vaultIds, vaultNumbers, privateVaultEnabled) {
        detail != null && (
            (detail.id != null && detail.id in vaultIds) ||
                detail.phoneNumbers.any { PhoneNumberHelper.normalizeForGrouping(it.number) in vaultNumbers }
            )
    }
    val isVipDnd = remember(detail, vipNumbers) {
        detail != null && detail.phoneNumbers.any { PowerFeaturesStore.isVipForDnd(it.number) }
    }
    val savedCallNote = remember(primaryRawNumber, noteRefreshTick) {
        if (primaryRawNumber.isBlank()) "" else PowerFeaturesStore.getCallNote(context, primaryRawNumber)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Collapsing Top App Bar
            Surface(
                color = if (showCollapsedTitle) {
                    colors.background.copy(alpha = 0.96f)
                } else {
                    colors.background
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val actionCircleBg = if (colors.isDark) Color(0xCC1C1C1E) else Color(0xF2FFFFFF)
                        val actionCircleBorder = if (colors.isDark) Color(0x28FFFFFF) else Color(0x14000000)

                        Surface(
                            onClick = {
                                view.playSystemTapSound()
                                onBack()
                            },
                            shape = CircleShape,
                            color = actionCircleBg,
                            modifier = Modifier
                                .size(42.dp)
                                .border(0.7.dp, actionCircleBorder, CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showCollapsedTitle && detail != null,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Text(
                                    text = detail?.displayName.orEmpty(),
                                    color = colors.accentBlue,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // 1. Favorite Heart Toggle with bouncy spring pop animation!
                            val heartScale = animateFloatAsState(
                                targetValue = if (detail?.isStarred == true) 1.18f else 1f,
                                animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                                label = "heart_pop"
                            )
                            Surface(
                                onClick = {
                                    view.playSystemTapSound()
                                    viewModel.toggleFavorite()
                                },
                                shape = CircleShape,
                                color = actionCircleBg,
                                modifier = Modifier
                                    .size(42.dp)
                                    .border(0.7.dp, actionCircleBorder, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (detail?.isStarred == true) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Outlined.FavoriteBorder
                                        },
                                        contentDescription = "Toggle favorite",
                                        tint = if (detail?.isStarred == true) {
                                            colors.accentRed
                                        } else {
                                            colors.accentBlue
                                        },
                                        modifier = Modifier
                                            .size(21.dp)
                                            .graphicsLayer {
                                                val s = heartScale.value
                                                scaleX = s
                                                scaleY = s
                                            }
                                    )
                                }
                            }

                            // 2. Clean Edit Square Icon (matches stock Contact info screenshot!)
                            Surface(
                                onClick = {
                                    view.playSystemTapSound()
                                    val current = detail ?: return@Surface
                                    onEditContact(
                                        current.id,
                                        current.phoneNumbers.firstOrNull()?.number
                                    )
                                },
                                shape = CircleShape,
                                color = actionCircleBg,
                                modifier = Modifier
                                    .size(42.dp)
                                    .border(0.7.dp, actionCircleBorder, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (detail?.isSavedContact == true) {
                                        EditSquareIcon(
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = "Add contact",
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // 3. Matching circular 3-Dot Overflow Button (launches bubble spring popup!)
                            Surface(
                                shape = CircleShape,
                                color = actionCircleBg,
                                modifier = Modifier
                                    .size(42.dp)
                                    .border(0.7.dp, actionCircleBorder, CircleShape)
                            ) {
                                HyperAnimatedMoreButton(
                                    expanded = showOverflowMenu,
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    if (showCollapsedTitle) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                    }
                }
            }

            if (detail == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accentBlue)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Profile Header (ambient radial OLED halo + 96.dp tappable avatar + large contact name)
                    item(key = "profile_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            colors.accentBlue.copy(alpha = if (colors.isDark) 0.16f else 0.08f),
                                            Color.Transparent
                                        ),
                                        radius = 420f
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp, bottom = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                            Box(
                                modifier = Modifier
                                    .size(108.dp)
                                    .clickable {
                                        if (detail.isSavedContact) {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Save this number first to add a profile photo",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                ContactAvatar(
                                    displayName = detail.displayName,
                                    photoUri = detail.photoUri,
                                    size = 108.dp,
                                    cacheKeySalt = detail.photoVersion
                                )
                                if (state.isUpdatingPhoto) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                } else if (detail.isSavedContact) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentBlue)
                                            .border(2.dp, colors.background, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = "Change contact photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = detail.displayName,
                                color = colors.accentBlue,
                                fontSize = 29.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!detail.organization.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = detail.organization,
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }

                            if (isMarkedSpam) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.accentRedContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = colors.accentRed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Marked as spam",
                                            color = colors.accentRed,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            if (isVipDnd && dndBypassEnabled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.accentGreen.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "VIP · Always rings on DND",
                                        color = colors.accentGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (state.isBlocked) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.accentRedContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Block,
                                            contentDescription = null,
                                            tint = colors.accentRed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Blocked",
                                            color = colors.accentRed,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }

                    // Unified Actions Card (Phone numbers + Video call + Connected apps with right-aligned icons, 24.dp rounded!)
                    if (detail.phoneNumbers.isNotEmpty() || detail.connectedAppGroups.isNotEmpty()) {
                        item(key = "unified_actions_card") {
                            val primaryVideoNumber = detail.phoneNumbers
                                .firstOrNull { it.isRecent }?.number
                                ?: detail.phoneNumbers.firstOrNull()?.number.orEmpty()
                            HyperCard(cornerRadius = 24.dp) {
                                detail.phoneNumbers.forEachIndexed { _, phone ->
                                    PhoneNumberRow(
                                        phone = phone,
                                        hideNumber = hideSavedNumbers && detail.isSavedContact,
                                        onCall = {
                                            view.playSystemTapSound()
                                            com.hyperdial.app.telecom.InternationalCallDispatch.requestCall(context, phone.number)
                                        },
                                        onSms = {
                                            view.playSystemTapSound()
                                            PermissionsHelper.openSms(context, phone.number)
                                        }
                                    )
                                    HyperHairlineDivider()
                                }
                                if (primaryVideoNumber.isNotBlank()) {
                                    NativeVideoCallRow(
                                        onClick = {
                                            view.playSystemTapSound()
                                            startNativeVideoCall(primaryVideoNumber)
                                        }
                                    )
                                    if (detail.connectedAppGroups.isNotEmpty()) {
                                        HyperHairlineDivider()
                                    }
                                }
                                detail.connectedAppGroups.forEachIndexed { index, group ->
                                    ConnectedAppGroupRow(
                                        group = group,
                                        onClick = {
                                            if (group.actions.size == 1) {
                                                viewModel.openConnectedApp(group.actions.first(), context)
                                            } else {
                                                selectedAppGroup = group
                                            }
                                        }
                                    )
                                    if (index < detail.connectedAppGroups.lastIndex) {
                                        HyperHairlineDivider()
                                    }
                                }
                            }
                        }
                    }

                    // Contact Call History Card (latest 3 + Show more toggle)
                    item(key = "call_history_card") {
                        val visibleHistory = if (state.showAllHistory) {
                            state.callHistory
                        } else {
                            state.callHistory.take(3)
                        }
                        Column {
                            HyperCardSectionLabel(
                                title = "Call history",
                                modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 6.dp)
                            )
                            HyperCard(cornerRadius = 24.dp) {
                                if (visibleHistory.isEmpty()) {
                                    Text(
                                        text = "No calls recorded with this contact",
                                        color = colors.textSecondary,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                    )
                                } else {
                                    visibleHistory.forEachIndexed { index, entry ->
                                        CallHistoryRow(
                                            entry = entry,
                                            hideNumber = hideSavedNumbers && detail.isSavedContact,
                                            onClick = {
                                                view.playSystemTapSound()
                                                com.hyperdial.app.telecom.InternationalCallDispatch.requestCall(context, entry.rawNumber)
                                            }
                                        )
                                        if (index < visibleHistory.lastIndex || state.callHistory.size > 3) {
                                            HyperHairlineDivider()
                                        }
                                    }

                                    if (state.callHistory.size > 3) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(onClick = viewModel::toggleShowAllHistory)
                                                .padding(vertical = 13.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (state.showAllHistory) {
                                                    "Show less"
                                                } else {
                                                    "Show more"
                                                },
                                                color = colors.accentBlue,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // More Options Card (Default ringtone + QR code)
                    item(key = "more_options_card") {
                        Column {
                            HyperCardSectionLabel(
                                title = "More options",
                                modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 6.dp)
                            )
                            HyperCard(cornerRadius = 24.dp) {
                                if (preCallNotesEnabled && primaryRawNumber.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                view.playSystemTapSound()
                                                val savedName = if (detail?.isSavedContact == true) detail.displayName else null
                                                val opened = com.hyperdial.app.data.util.NotesIntegrationHelper.openDefaultNotesApp(
                                                    context = context,
                                                    rawNumber = primaryRawNumber,
                                                    initialBody = savedCallNote,
                                                    contactName = savedName
                                                )
                                                if (!opened) {
                                                    showNoteDialog = true
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentBlue.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = colors.accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Call note",
                                                color = colors.textPrimary,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = savedCallNote.ifBlank { "Add a note shown on ringing & active calls" },
                                                color = colors.textSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = colors.textTertiary
                                        )
                                    }
                                    HyperHairlineDivider(startIndent = 62.dp)
                                }

                                // Default ringtone
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!detail.isSavedContact) {
                                                Toast.makeText(
                                                    context,
                                                    "Save this contact first to set a custom ringtone",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                return@clickable
                                            }
                                            val currentUri = detail.customRingtoneUri?.let { Uri.parse(it) }
                                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Default ringtone")
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                                            }
                                            runCatching { ringtonePickerLauncher.launch(pickerIntent) }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentBlue.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = colors.accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Default ringtone",
                                            color = colors.textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = detail.customRingtoneTitle,
                                            color = colors.textSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.textTertiary
                                    )
                                }

                                HyperHairlineDivider(startIndent = 62.dp)

                                // Calling wallpaper (shown full-screen on incoming & active calls)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!detail.isSavedContact) {
                                                Toast.makeText(
                                                    context,
                                                    "Save this contact first to set a calling wallpaper",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                return@clickable
                                            }
                                            wallpaperPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentBlue.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!detail.callingWallpaperUri.isNullOrBlank()) {
                                            AsyncImage(
                                                model = detail.callingWallpaperUri,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Wallpaper,
                                                contentDescription = null,
                                                tint = colors.accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Calling wallpaper",
                                            color = colors.textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (!detail.callingWallpaperUri.isNullOrBlank()) {
                                                "Custom photo set · Tap to change"
                                            } else {
                                                "Pick from gallery for call screen"
                                            },
                                            color = colors.textSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!detail.callingWallpaperUri.isNullOrBlank()) {
                                        TextButton(
                                            onClick = viewModel::removeCallingWallpaper,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                text = "Remove",
                                                color = colors.accentRed,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = colors.textTertiary
                                        )
                                    }
                                }

                                if (!detail.callingWallpaperUri.isNullOrBlank()) {
                                    HyperHairlineDivider(startIndent = 62.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                view.playSystemTapSound()
                                                viewModel.setCallingWallpaperBlur(!detail.blurCallingWallpaper)
                                            }
                                            .padding(start = 62.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Blur during call",
                                                color = colors.textPrimary,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "Keep crisp on ringing, blur while talking",
                                                color = colors.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        com.hyperdial.app.ui.components.HyperBouncySwitch(
                                            checked = detail.blurCallingWallpaper,
                                            onCheckedChange = viewModel::setCallingWallpaperBlur
                                        )
                                    }
                                }

                                HyperHairlineDivider(startIndent = 62.dp)

                                // QR Code (vCard 3.0 ZXing)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = viewModel::openQrDialog)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentGreen.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = colors.accentGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "QR code",
                                            color = colors.textPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Share contact as vCard 3.0",
                                            color = colors.textSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.textTertiary
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )

        HyperGlassPopupHost(
            expanded = showOverflowMenu,
            onDismiss = { showOverflowMenu = false },
            collapsedWidth = 228.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 6.dp, end = 12.dp)
        ) {
            HyperPopupOptionRow(
                title = "Place on Home screen",
                onClick = {
                    showOverflowMenu = false
                    viewModel.requestPinShortcut()
                }
            )
            HyperPopupOptionRow(
                title = "Voicemail status",
                onClick = {
                    showOverflowMenu = false
                    viewModel.openVoicemailDialog()
                }
            )
            HyperPopupOptionRow(
                title = if (state.isBlocked) "Unblock" else "Block",
                tintOverride = if (state.isBlocked) colors.accentGreen else colors.accentOrange,
                onClick = {
                    showOverflowMenu = false
                    viewModel.toggleBlockContact()
                }
            )
            HyperPopupOptionRow(
                title = "Share",
                onClick = {
                    showOverflowMenu = false
                    viewModel.shareContactVCard()
                }
            )
            if (preCallNotesEnabled && primaryRawNumber.isNotBlank()) {
                HyperPopupOptionRow(
                    title = if (savedCallNote.isBlank()) "Add call note" else "Edit call note",
                    onClick = {
                        showOverflowMenu = false
                        val savedName = if (detail?.isSavedContact == true) detail.displayName else null
                        val opened = com.hyperdial.app.data.util.NotesIntegrationHelper.openDefaultNotesApp(
                            context = context,
                            rawNumber = primaryRawNumber,
                            initialBody = savedCallNote,
                            contactName = savedName
                        )
                        if (!opened) {
                            showNoteDialog = true
                        }
                    }
                )
            }
            if (callbackRemindersEnabled && primaryRawNumber.isNotBlank()) {
                HyperPopupOptionRow(
                    title = "Remind to call back",
                    onClick = {
                        showOverflowMenu = false
                        showReminderDialog = true
                    }
                )
            }
            if (dndBypassEnabled && primaryRawNumber.isNotBlank()) {
                HyperPopupOptionRow(
                    title = if (isVipDnd) "Remove DND VIP" else "Always ring on DND (VIP)",
                    tintOverride = if (isVipDnd) colors.accentGreen else null,
                    onClick = {
                        showOverflowMenu = false
                        val nextVip = !isVipDnd
                        detail?.phoneNumbers?.forEach {
                            PowerFeaturesStore.setVipForDnd(context, it.number, nextVip)
                        }
                        Toast.makeText(
                            context,
                            if (nextVip) "VIP enabled — rings through DND" else "Removed from DND VIP",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
            if (privateVaultEnabled && detail != null) {
                HyperPopupOptionRow(
                    title = if (isInVault) "Unhide from Vault" else "Hide in Private Vault",
                    tintOverride = Color(0xFFBF5AF2),
                    onClick = {
                        showOverflowMenu = false
                        val nums = detail.phoneNumbers.map { it.number }
                        if (isInVault) {
                            PowerFeaturesStore.unhideFromVault(context, detail.id, nums)
                            Toast.makeText(context, "Restored from Private Vault", Toast.LENGTH_SHORT).show()
                        } else {
                            if (!PowerFeaturesStore.hasVaultPin(context)) {
                                Toast.makeText(
                                    context,
                                    "Set a PIN in Settings → Advanced → Power features first",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                PowerFeaturesStore.hideInVault(context, detail.id, nums)
                                Toast.makeText(context, "Hidden in Private Vault", Toast.LENGTH_SHORT).show()
                                onBack()
                            }
                        }
                    }
                )
            }
            if (detail?.isSavedContact == true) {
                HyperPopupOptionRow(
                    title = "Delete contact",
                    tintOverride = colors.accentRed,
                    onClick = {
                        showOverflowMenu = false
                        viewModel.openDeleteDialog()
                    }
                )
            } else if (detail != null && primaryRawNumber.isNotBlank()) {
                HyperPopupOptionRow(
                    title = if (isMarkedSpam) "Not spam" else "Mark as spam",
                    tintOverride = if (isMarkedSpam) colors.accentGreen else colors.accentRed,
                    onClick = {
                        showOverflowMenu = false
                        val nextSpam = !isMarkedSpam
                        DialerPreferences.setSpamNumber(context, primaryRawNumber, nextSpam)
                        Toast.makeText(
                            context,
                            if (nextSpam) "Marked as spam" else "Removed from spam list",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }

    // Call Note Editor Dialog
    if (showNoteDialog && detail != null && primaryRawNumber.isNotBlank()) {
        CallNoteEditorDialog(
            displayName = detail.displayName,
            phoneNumber = primaryRawNumber,
            onSaved = { noteRefreshTick++ },
            onDismiss = { showNoteDialog = false }
        )
    }

    // One-Tap Callback Reminder Dialog
    if (showReminderDialog && detail != null && primaryRawNumber.isNotBlank()) {
        CallbackReminderDialog(
            displayName = detail.displayName,
            phoneNumber = primaryRawNumber,
            onDismiss = { showReminderDialog = false }
        )
    }

    // QR Code Modal Dialog
    if (state.showQrDialog && detail != null) {
        VCardQrDialog(
            displayName = detail.displayName,
            primaryNumber = if (hideSavedNumbers && detail.isSavedContact) {
                null
            } else {
                detail.phoneNumbers.firstOrNull()?.displayNumber
            },
            vCardPayload = state.qrVCardPayload,
            onShareVCard = viewModel::shareContactVCard,
            onDismiss = viewModel::dismissQrDialog
        )
    }

    // Voicemail Status Dialog
    if (state.showVoicemailDialog) {
        val vm = state.voicemailStatus
        AlertDialog(
            onDismissRequest = viewModel::dismissVoicemailDialog,
            containerColor = colors.cardElevated,
            title = {
                Text("Voicemail status", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!vm?.carrierLabel.isNullOrBlank()) {
                        Text(
                            text = "Carrier: ${vm.carrierLabel}",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!vm?.voicemailNumber.isNullOrBlank()) {
                        Text(
                            text = "Number: ${vm.voicemailNumber}",
                            color = colors.accentBlue,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = vm?.statusMessage ?: "Unavailable",
                        color = colors.textSecondary,
                        fontSize = 14.sp
                    )
                }
            },
            confirmButton = {
                if (vm?.isConfigured == true) {
                    TextButton(
                        onClick = {
                            viewModel.dismissVoicemailDialog()
                            PermissionsHelper.openVoicemail(context)
                        }
                    ) {
                        Text("Call voicemail", color = colors.accentGreen, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = viewModel::dismissVoicemailDialog) {
                        Text("OK", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                if (vm?.isConfigured == true) {
                    TextButton(onClick = viewModel::dismissVoicemailDialog) {
                        Text("Close", color = colors.textPrimary)
                    }
                }
            }
        )
    }

    // Connected App Actions Sheet (Message, Voice call, Video call for tapped app!)
    selectedAppGroup?.let { group ->
        val appIconBitmap: ImageBitmap? = remember(group.packageName) {
            runCatching {
                context.packageManager.getApplicationIcon(group.packageName)
                    .toBitmap(width = 112, height = 112)
                    .asImageBitmap()
            }.getOrNull()
        }
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { selectedAppGroup = null },
            containerColor = colors.cardElevated,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    if (appIconBitmap != null) {
                        Image(
                            bitmap = appIconBitmap,
                            contentDescription = group.appName,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = group.appName,
                            color = colors.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = detail?.displayName.orEmpty(),
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                HyperCard(cornerRadius = 18.dp, containerColor = colors.card) {
                    group.actions.forEachIndexed { index, action ->
                        val (icon, tint) = when (action.actionLabel) {
                            "Message" -> Icons.Rounded.ChatBubbleOutline to colors.accentBlue
                            "Voice call" -> Icons.Rounded.Call to colors.accentGreen
                            "Video call" -> Icons.Rounded.Videocam to colors.accentGreen
                            else -> Icons.Rounded.Apps to colors.accentBlue
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedAppGroup = null
                                    viewModel.openConnectedApp(action, context)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = action.actionLabel,
                                    color = colors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = action.detailText,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary
                            )
                        }
                        if (index < group.actions.lastIndex) {
                            HyperHairlineDivider(startIndent = 68.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    // Delete Contact Confirmation Dialog
    if (state.showDeleteDialog && detail != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            containerColor = colors.cardElevated,
            title = { Text("Delete contact?", color = colors.textPrimary) },
            text = {
                Text(
                    "\"${detail.displayName}\" will be permanently removed from your contacts.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDeleteContact) {
                    Text("Delete", color = colors.accentRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteDialog) {
                    Text("Cancel", color = colors.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun NativeVideoCallRow(
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Video call",
            color = colors.textPrimary,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = colors.accentBlue.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Native video call",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun PhoneNumberRow(
    phone: PhoneNumberInfo,
    hideNumber: Boolean = false,
    onCall: () -> Unit,
    onSms: () -> Unit
) {
    val colors = HyperTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onCall,
                onLongClick = {
                    if (!hideNumber && phone.number.isNotBlank()) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Phone number", phone.number))
                        Toast.makeText(context, "Number copied", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (hideNumber) "Number hidden" else phone.displayNumber,
                    color = if (hideNumber) colors.textSecondary else colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (phone.isRecent) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.accentBlue.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Recent",
                            color = colors.accentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = phone.combinedLabel,
                color = colors.textSecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Circular green Call Button
        Surface(
            onClick = onCall,
            shape = CircleShape,
            color = colors.accentGreen,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = if (hideNumber) "Call" else "Call ${phone.displayNumber}",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Circular green SMS Message Button (smsto:)
        Surface(
            onClick = onSms,
            shape = CircleShape,
            color = colors.accentGreen,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = if (hideNumber) "Message" else "Message ${phone.displayNumber}",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun ConnectedAppGroupRow(
    group: ConnectedAppGroup,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val context = LocalContext.current
    val appIconBitmap: ImageBitmap? = remember(group.packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(group.packageName)
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = group.appName,
            color = colors.textPrimary,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(12.dp))

        if (appIconBitmap != null) {
            Image(
                bitmap = appIconBitmap,
                contentDescription = group.appName,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CallHistoryRow(
    entry: CallHistoryEntry,
    hideNumber: Boolean = false,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val isMissed = entry.direction.isMissedOrRejected
    val timestamp = remember(entry.dateMs) {
        PhoneNumberHelper.formatHistoryTimestamp(entry.dateMs)
    }
    val statusText = remember(entry.direction, entry.durationSec) {
        when (entry.direction) {
            CallDirection.OUTGOING -> if (entry.durationSec > 0) {
                "Outgoing: ${PhoneNumberHelper.formatDurationVerbose(entry.durationSec)}"
            } else {
                "Outgoing: Didn't connect"
            }
            CallDirection.INCOMING -> if (entry.durationSec > 0) {
                "Incoming: ${PhoneNumberHelper.formatDurationVerbose(entry.durationSec)}"
            } else {
                "Incoming: Unanswered"
            }
            CallDirection.MISSED -> "Missed"
            CallDirection.REJECTED -> "Declined"
            CallDirection.BLOCKED -> "Blocked call"
            CallDirection.VOICEMAIL -> "Voicemail"
            CallDirection.UNKNOWN -> "Call"
        }
    }

    val (icon, tint) = when (entry.direction) {
        CallDirection.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade to colors.accentBlue
        CallDirection.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived to colors.accentGreen
        CallDirection.MISSED -> Icons.AutoMirrored.Rounded.CallMissed to colors.accentRed
        CallDirection.REJECTED -> Icons.Rounded.PhoneDisabled to colors.accentRed
        CallDirection.BLOCKED -> Icons.Rounded.Block to colors.accentRed
        CallDirection.VOICEMAIL -> Icons.Rounded.Voicemail to colors.accentBlue
        CallDirection.UNKNOWN -> Icons.AutoMirrored.Rounded.CallReceived to colors.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timestamp,
                    color = if (isMissed) colors.accentRed else colors.textPrimary,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.SemiBold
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
            if (!hideNumber) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.formattedNumber,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
        Text(
            text = statusText,
            color = if (isMissed) colors.accentRed else colors.textSecondary,
            fontSize = 13.5.sp,
            fontWeight = if (isMissed) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.End
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Crisp outlined square-with-pencil edit icon matching stock Contact info top bar.
 */
@Composable
private fun EditSquareIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val pad = stroke * 0.6f
        val boxSize = size.minDimension * 0.78f
        val topOffset = size.height - boxSize - pad
        drawRoundRect(
            color = tint,
            topLeft = Offset(pad, topOffset),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Diagonal pencil stroke cutting into the top-right corner
        drawLine(
            color = tint,
            start = Offset(size.width * 0.44f, size.height * 0.56f),
            end = Offset(size.width * 0.90f, size.height * 0.10f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

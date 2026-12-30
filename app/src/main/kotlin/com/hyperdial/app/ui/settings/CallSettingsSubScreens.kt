package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.hyperdial.app.data.util.AnswerVibrateMode
import com.hyperdial.app.data.util.CallWaitingNotifyMode
import com.hyperdial.app.data.util.ContactWallpaperStore
import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.DtmfToneLength
import com.hyperdial.app.data.util.ForwardingCallType
import com.hyperdial.app.data.util.ForwardingCondition
import com.hyperdial.app.data.util.OemSetupHelper
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.T9InputMode
import com.hyperdial.app.telecom.CallIslandHelper
import com.hyperdial.app.ui.components.HyperAnchoredDropdown
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncyOptionRow
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

@Composable
private fun SettingsPageScaffold(
    title: String,
    onBack: () -> Unit,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current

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
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        view.playSystemTapSound()
                        onBack()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
            }

            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }

        if (bottomBar != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
            ) {
                bottomBar()
            }
        }
    }
}

/**
 * Call forwarding (Voice / Video -> Always forward, When busy, When unanswered, When unreachable).
 * Matches HyperOS screenshots with contact-picker icon and Cancel / Turn on actions.
 */
@Composable
fun CallForwardingScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val forwardingRules by DialerPreferences.forwardingRules.collectAsState()

    var selectedType by remember { mutableStateOf<ForwardingCallType?>(null) }
    var editingCondition by remember { mutableStateOf<ForwardingCondition?>(null) }
    var numberInput by remember { mutableStateOf("") }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { contactUri ->
        if (contactUri != null) {
            val pickedNumber = queryPrimaryPhoneFromContactUri(context, contactUri)
            if (!pickedNumber.isNullOrBlank()) {
                numberInput = pickedNumber
            } else {
                Toast.makeText(context, "Selected contact has no phone number", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val activeType = selectedType
    SettingsPageScaffold(
        title = if (activeType == null) "Call forwarding" else "${activeType.label} forwarding",
        onBack = {
            if (activeType != null) selectedType = null else onBack()
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeType == null) {
                item {
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySettingsRow(
                            title = "Voice",
                            onClick = { selectedType = ForwardingCallType.VOICE }
                        )
                    }
                }
                item {
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySettingsRow(
                            title = "Video",
                            onClick = { selectedType = ForwardingCallType.VIDEO }
                        )
                    }
                }
            } else {
                item {
                    HyperCard(cornerRadius = 18.dp) {
                        ForwardingCondition.entries.forEachIndexed { idx, cond ->
                            val key = DialerPreferences.forwardingKey(activeType, cond)
                            val saved = forwardingRules[key].orEmpty()
                            HyperBouncySettingsRow(
                                title = cond.label,
                                subtitle = saved.ifBlank { "Off" },
                                onClick = {
                                    numberInput = saved
                                    editingCondition = cond
                                }
                            )
                            if (idx < ForwardingCondition.entries.lastIndex) {
                                HyperHairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    val cond = editingCondition
    if (activeType != null && cond != null) {
        val currentSaved = forwardingRules[DialerPreferences.forwardingKey(activeType, cond)].orEmpty()
        HyperBouncyModalDialog(
            onDismiss = { editingCondition = null },
            title = cond.label,
            subtitle = cond.dialogPrompt,
            content = {
                OutlinedTextField(
                    value = numberInput,
                    onValueChange = { numberInput = it },
                    singleLine = true,
                    placeholder = { Text("Enter phone number", color = colors.textTertiary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    trailingIcon = {
                        IconButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Pick from contacts",
                                tint = colors.textSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.hairline,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accentBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            buttons = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (currentSaved.isNotBlank()) {
                                DialerPreferences.setForwardingNumber(context, activeType, cond, "")
                                Toast.makeText(context, "${cond.label} turned off", Toast.LENGTH_SHORT).show()
                                dialMmiCodeIfVoice(context, activeType, "##${cond.mmiCode}#")
                            }
                            editingCondition = null
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (colors.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (currentSaved.isNotBlank()) "Turn off" else "Cancel",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = {
                            val clean = numberInput.trim()
                            DialerPreferences.setForwardingNumber(context, activeType, cond, clean)
                            editingCondition = null
                            if (clean.isNotEmpty()) {
                                Toast.makeText(context, "${cond.label} saved", Toast.LENGTH_SHORT).show()
                                dialMmiCodeIfVoice(context, activeType, "**${cond.mmiCode}*${clean}#")
                            }
                        },
                        enabled = numberInput.trim().isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Turn on",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        )
    }
}

private fun dialMmiCodeIfVoice(context: Context, type: ForwardingCallType, mmi: String) {
    if (type != ForwardingCallType.VOICE) return
    val encoded = Uri.encode(mmi)
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun queryPrimaryPhoneFromContactUri(context: Context, contactUri: Uri): String? {
    return runCatching {
        context.contentResolver.query(
            contactUri,
            arrayOf(ContactsContract.Contacts._ID),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val contactId = cursor.getLong(0)
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { phoneCursor ->
                if (phoneCursor.moveToFirst()) phoneCursor.getString(0) else null
            }
        }
    }.getOrNull()
}

/**
 * Call waiting toggle screen matching HyperOS reference.
 */
@Composable
fun CallWaitingScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val enabled by DialerPreferences.callWaitingEnabled.collectAsState()

    SettingsPageScaffold(title = "Call waiting", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Call waiting",
                        subtitle = "During a call, notify me of other incoming calls",
                        checked = enabled,
                        onCheckedChange = { DialerPreferences.setCallWaitingEnabled(context, it) }
                    )
                }
            }
        }
    }
}

/**
 * Incoming call settings including the reliable Default blurred calling wallpaper picker
 * (solves Android 14–16 / HyperOS SecurityException on WallpaperManager.getDrawable()).
 */
@Composable
fun IncomingCallSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()

    val autoSilent by DialerPreferences.autoSilentFlipOrCoverEnabled.collectAsState()
    val autoHoldDelaySec by DialerPreferences.autoHoldDelaySec.collectAsState()
    var showAutoHoldTimerDialog by remember { mutableStateOf(false) }
    var defaultWallpaperUri by remember {
        mutableStateOf(ContactWallpaperStore.getDefaultCallWallpaperUri(context))
    }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ContactWallpaperStore.saveDefaultCallWallpaper(context, uri)
                    .onSuccess { savedUri ->
                        defaultWallpaperUri = savedUri
                        Toast.makeText(context, "Blurred call wallpaper saved", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, "Could not save wallpaper", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    SettingsPageScaffold(title = "Incoming call settings", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Calling screen background",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    wallpaperPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF283552))
                                    .border(0.7.dp, colors.hairline, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!defaultWallpaperUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = defaultWallpaperUri,
                                        contentDescription = "Blurred call wallpaper preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Wallpaper,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Blurred phone wallpaper",
                                    color = colors.textPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (!defaultWallpaperUri.isNullOrBlank()) {
                                        "Active as your default calling background"
                                    } else {
                                        "Tap to pick your wallpaper (Android 14+ blocks apps from reading it automatically)"
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary
                            )
                        }
                        if (!defaultWallpaperUri.isNullOrBlank()) {
                            HyperHairlineDivider()
                            HyperBouncySettingsRow(
                                title = "Reset default call wallpaper",
                                subtitle = "Use adaptive wallpaper-color gradient instead",
                                onClick = {
                                    scope.launch {
                                        ContactWallpaperStore.removeDefaultCallWallpaper(context)
                                        defaultWallpaperUri = null
                                        Toast.makeText(context, "Wallpaper reset", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Call controls",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySwitchRow(
                            title = "Flip or cover to silence",
                            subtitle = "Flip phone face-down or cover top of screen to silence ringing",
                            checked = autoSilent,
                            onCheckedChange = { DialerPreferences.setAutoSilentFlipOrCoverEnabled(context, it) }
                        )
                        HyperHairlineDivider()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "Auto-hold away from ear",
                                subtitle = "Hold earpiece calls away from ear; auto-resumes when back at ear",
                                valueText = if (autoHoldDelaySec <= 0) "Off" else "${autoHoldDelaySec}s",
                                onClick = { showAutoHoldTimerDialog = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showAutoHoldTimerDialog,
                                onDismiss = { showAutoHoldTimerDialog = false },
                                width = 186.dp
                            ) {
                                DialerPreferences.AUTO_HOLD_DELAY_OPTIONS.forEach { sec ->
                                    HyperBouncyOptionRow(
                                        title = if (sec == 0) "Off" else "${sec} seconds",
                                        selected = sec == autoHoldDelaySec,
                                        onClick = {
                                            DialerPreferences.setAutoHoldDelaySec(context, sec)
                                            showAutoHoldTimerDialog = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Location & region settings.
 */
@Composable
fun LocationSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val locationEnabled by DialerPreferences.callerLocationEnabled.collectAsState()
    val countryIso = remember { PhoneNumberHelper.defaultCountryIso }
    val callingCode = remember(countryIso) { CountryDialingHelper.callingCodeForIso(countryIso) }

    SettingsPageScaffold(title = "Location", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Show caller location",
                        subtitle = "Display country or region under phone numbers on calls & Recents",
                        checked = locationEnabled,
                        onCheckedChange = { DialerPreferences.setCallerLocationEnabled(context, it) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Detected region",
                        valueText = "$countryIso (+$callingCode)",
                        onClick = {}
                    )
                }
            }
        }
    }
}

/**
 * Auto answer settings (handset ear lift + Bluetooth auto-answer timer).
 */
@Composable
fun AutoAnswerSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val autoAnswerEarLift by DialerPreferences.autoAnswerEarLiftEnabled.collectAsState()
    val btDelaySec by DialerPreferences.autoAnswerBluetoothDelaySec.collectAsState()
    var showBtTimerMenu by remember { mutableStateOf(false) }

    SettingsPageScaffold(title = "Auto answer", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Auto-answer on ear lift",
                        subtitle = "Automatically answer incoming calls when lifted to your ear",
                        checked = autoAnswerEarLift,
                        onCheckedChange = { DialerPreferences.setAutoAnswerEarLiftEnabled(context, it) }
                    )
                    HyperHairlineDivider()
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HyperBouncySettingsRow(
                            title = "Bluetooth auto-answer timer",
                            subtitle = "Auto-answer when a Bluetooth headset is connected",
                            valueText = if (btDelaySec <= 0) "Off" else "${btDelaySec}s",
                            onClick = { showBtTimerMenu = true }
                        )
                        HyperAnchoredDropdown(
                            expanded = showBtTimerMenu,
                            onDismiss = { showBtTimerMenu = false },
                            width = 186.dp
                        ) {
                            DialerPreferences.BLUETOOTH_AUTO_ANSWER_OPTIONS.forEach { sec ->
                                HyperBouncyOptionRow(
                                    title = if (sec == 0) "Off" else "${sec} seconds",
                                    selected = sec == btDelaySec,
                                    onClick = {
                                        DialerPreferences.setAutoAnswerBluetoothDelaySec(context, sec)
                                        showBtTimerMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Editable Quick responses screen matching HyperOS reference.
 */
@Composable
fun QuickResponsesScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val enabled by DialerPreferences.quickResponsesEnabled.collectAsState()
    val responses by DialerPreferences.quickResponses.collectAsState()

    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var draftText by remember { mutableStateOf("") }

    SettingsPageScaffold(
        title = "Quick responses",
        onBack = onBack,
        bottomBar = {
            Surface(
                onClick = {
                    DialerPreferences.restoreDefaultQuickResponses(context)
                    Toast.makeText(context, "Defaults restored", Toast.LENGTH_SHORT).show()
                },
                shape = CircleShape,
                color = if (colors.isDark) Color(0xFF1C1C1E) else Color.White,
                modifier = Modifier.border(0.7.dp, colors.hairline, CircleShape)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Restore defaults",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Restore defaults",
                        color = colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Quick responses",
                        subtitle = "Show buttons for ending call and sending SMS",
                        checked = enabled,
                        onCheckedChange = { DialerPreferences.setQuickResponsesEnabled(context, it) }
                    )
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Quick responses",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        responses.forEachIndexed { idx, message ->
                            HyperBouncySettingsRow(
                                title = message,
                                onClick = {
                                    draftText = message
                                    editingIndex = idx
                                }
                            )
                            if (idx < responses.lastIndex) {
                                HyperHairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    val idx = editingIndex
    if (idx != null) {
        HyperBouncyModalDialog(
            onDismiss = { editingIndex = null },
            title = "Edit quick response",
            content = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.hairline,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accentBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            buttons = {
                TextButton(onClick = { editingIndex = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
                TextButton(
                    enabled = draftText.trim().isNotEmpty(),
                    onClick = {
                        DialerPreferences.setQuickResponse(context, idx, draftText)
                        editingIndex = null
                    }
                ) {
                    Text("Save", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

/**
 * Structured Advanced settings screen:
 * - Dialer: Dialpad tones, T9 search input, Quick dial, Redial automatically
 * - Answering and calls: Missed call reminders, Vibrate when your call is answered,
 *                        Call waiting notification, Quick responses
 * - Other: Call barring (Coming soon), Caller ID (Coming soon), Fixed dialing numbers (Coming soon),
 *          Setup (Coming soon), DTMF tones (Normal, Long)
 * - More features: opens MoreFeaturesScreen with all remaining controls
 */
@Composable
fun AdvancedSettingsScreen(
    onOpenQuickDial: () -> Unit,
    onOpenQuickResponses: () -> Unit,
    onOpenPowerFeatures: () -> Unit,
    onOpenMoreFeatures: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors

    val dialpadTones by DialerPreferences.dialpadTonesEnabled.collectAsState()
    val t9InputMode by DialerPreferences.t9InputMode.collectAsState()
    val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
    val autoRedial by DialerPreferences.autoRedialBusyEnabled.collectAsState()
    val missedReminders by DialerPreferences.missedCallReminderCount.collectAsState()
    val answerVibrate by DialerPreferences.answerVibrateMode.collectAsState()
    val cwNotify by DialerPreferences.callWaitingNotifyMode.collectAsState()
    val quickRespEnabled by DialerPreferences.quickResponsesEnabled.collectAsState()
    val dtmfLength by DialerPreferences.dtmfToneLength.collectAsState()

    var showT9Menu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showVibrateMenu by remember { mutableStateOf(false) }
    var showCwNotifyMenu by remember { mutableStateOf(false) }
    var showDtmfMenu by remember { mutableStateOf(false) }

    fun reminderLabel(count: Int) = when (count) {
        0 -> "No reminder"
        1 -> "1 time"
        else -> "$count times"
    }

    fun showComingSoon(feature: String) {
        Toast.makeText(context, "$feature — Coming soon", Toast.LENGTH_SHORT).show()
    }

    SettingsPageScaffold(title = "Advanced settings", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Dialer",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySwitchRow(
                            title = "Dialpad tones",
                            subtitle = if (dialpadTones) {
                                "Plays keypad tone on dialpad presses"
                            } else {
                                "Off — uses system tap sounds instead"
                            },
                            checked = dialpadTones,
                            onCheckedChange = { DialerPreferences.setDialpadTonesEnabled(context, it) }
                        )
                        HyperHairlineDivider()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "T9 search input",
                                valueText = t9InputMode.label,
                                onClick = { showT9Menu = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showT9Menu,
                                onDismiss = { showT9Menu = false },
                                width = 186.dp
                            ) {
                                T9InputMode.entries.forEach { mode ->
                                    HyperBouncyOptionRow(
                                        title = mode.label,
                                        selected = mode == t9InputMode,
                                        onClick = {
                                            DialerPreferences.setT9InputMode(context, mode)
                                            showT9Menu = false
                                        }
                                    )
                                }
                            }
                        }
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Quick dial",
                            subtitle = if (quickDialMap.isEmpty()) {
                                "Press & hold keys 2–9 to call immediately"
                            } else {
                                "${quickDialMap.size} shortcut${if (quickDialMap.size == 1) "" else "s"} assigned"
                            },
                            onClick = onOpenQuickDial
                        )
                        HyperHairlineDivider()
                        HyperBouncySwitchRow(
                            title = "Redial automatically",
                            subtitle = "Automatically redial if the line is busy",
                            checked = autoRedial,
                            onCheckedChange = { DialerPreferences.setAutoRedialBusyEnabled(context, it) }
                        )
                    }
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Answering and calls",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "Missed call reminders",
                                valueText = reminderLabel(missedReminders),
                                onClick = { showReminderMenu = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showReminderMenu,
                                onDismiss = { showReminderMenu = false },
                                width = 198.dp
                            ) {
                                DialerPreferences.MISSED_CALL_REMINDER_OPTIONS.forEach { count ->
                                    HyperBouncyOptionRow(
                                        title = reminderLabel(count),
                                        selected = count == missedReminders,
                                        onClick = {
                                            DialerPreferences.setMissedCallReminderCount(context, count)
                                            showReminderMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        HyperHairlineDivider()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "Vibrate when your call is answered",
                                valueText = answerVibrate.label,
                                onClick = { showVibrateMenu = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showVibrateMenu,
                                onDismiss = { showVibrateMenu = false },
                                width = 176.dp
                            ) {
                                AnswerVibrateMode.entries.forEach { mode ->
                                    HyperBouncyOptionRow(
                                        title = mode.label,
                                        selected = mode == answerVibrate,
                                        onClick = {
                                            DialerPreferences.setAnswerVibrateMode(context, mode)
                                            showVibrateMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        HyperHairlineDivider()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "Call waiting notification",
                                subtitle = cwNotify.label,
                                onClick = { showCwNotifyMenu = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showCwNotifyMenu,
                                onDismiss = { showCwNotifyMenu = false },
                                width = 280.dp
                            ) {
                                CallWaitingNotifyMode.entries.forEach { mode ->
                                    HyperBouncyOptionRow(
                                        title = mode.label,
                                        selected = mode == cwNotify,
                                        onClick = {
                                            DialerPreferences.setCallWaitingNotifyMode(context, mode)
                                            showCwNotifyMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Quick responses",
                            valueText = if (quickRespEnabled) "On" else "Off",
                            onClick = onOpenQuickResponses
                        )
                    }
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Other",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySettingsRow(
                            title = "Call barring",
                            valueText = "Coming soon",
                            onClick = { showComingSoon("Call barring") }
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Caller ID",
                            valueText = "Coming soon",
                            onClick = { showComingSoon("Caller ID") }
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Fixed dialing numbers",
                            valueText = "Coming soon",
                            onClick = { showComingSoon("Fixed dialing numbers") }
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Setup",
                            valueText = "Coming soon",
                            onClick = { showComingSoon("Setup") }
                        )
                        HyperHairlineDivider()
                        Box(modifier = Modifier.fillMaxWidth()) {
                            HyperBouncySettingsRow(
                                title = "DTMF tones",
                                valueText = dtmfLength.label,
                                onClick = { showDtmfMenu = true }
                            )
                            HyperAnchoredDropdown(
                                expanded = showDtmfMenu,
                                onDismiss = { showDtmfMenu = false },
                                width = 166.dp
                            ) {
                                DtmfToneLength.entries.forEach { length ->
                                    HyperBouncyOptionRow(
                                        title = length.label,
                                        selected = length == dtmfLength,
                                        onClick = {
                                            DialerPreferences.setDtmfToneLength(context, length)
                                            showDtmfMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySettingsRow(
                        title = "Power features",
                        subtitle = "Fake call escape, call notes, reminders, Ghost 24h, Vault & DND bypass",
                        onClick = onOpenPowerFeatures
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "More features",
                        subtitle = "Spam protection, blocklist, privacy & sync",
                        onClick = onOpenMoreFeatures
                    )
                }
            }
        }
    }
}

/**
 * Remaining ChaOS Dialer features moved cleanly under Advanced settings -> More features.
 */
@Composable
fun MoreFeaturesScreen(
    onOpenCallBlocklist: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSyncGoogleContacts: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val spamDetection by DialerPreferences.spamDetectionEnabled.collectAsState()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
    val autoHoldDelaySec by DialerPreferences.autoHoldDelaySec.collectAsState()
    var showAutoHoldTimerDialog by remember { mutableStateOf(false) }
    val autoSilent by DialerPreferences.autoSilentFlipOrCoverEnabled.collectAsState()
    val autoMute by DialerPreferences.autoMuteOnCoverEnabled.collectAsState()

    SettingsPageScaffold(title = "More features", onBack = onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySwitchRow(
                        title = "Spam call detection",
                        subtitle = "Multi-signal protection against spam, fraud & Wangiri calls on-device",
                        checked = spamDetection,
                        onCheckedChange = { DialerPreferences.setSpamDetectionEnabled(context, it) }
                    )
                    HyperHairlineDivider()
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HyperBouncySettingsRow(
                            title = "Auto-hold away from ear",
                            subtitle = "Hold earpiece calls away from ear; auto-resumes when back at ear",
                            valueText = if (autoHoldDelaySec <= 0) "Off" else "${autoHoldDelaySec}s",
                            onClick = { showAutoHoldTimerDialog = true }
                        )
                        HyperAnchoredDropdown(
                            expanded = showAutoHoldTimerDialog,
                            onDismiss = { showAutoHoldTimerDialog = false },
                            width = 186.dp
                        ) {
                            DialerPreferences.AUTO_HOLD_DELAY_OPTIONS.forEach { sec ->
                                HyperBouncyOptionRow(
                                    title = if (sec == 0) "Off" else "${sec} seconds",
                                    selected = sec == autoHoldDelaySec,
                                    onClick = {
                                        DialerPreferences.setAutoHoldDelaySec(context, sec)
                                        showAutoHoldTimerDialog = false
                                    }
                                )
                            }
                        }
                    }
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Flip or cover to silence",
                        subtitle = "Flip face-down or cover top of screen to silence incoming calls",
                        checked = autoSilent,
                        onCheckedChange = { DialerPreferences.setAutoSilentFlipOrCoverEnabled(context, it) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Cover screen to mute call",
                        subtitle = "Place your hand over the top of the screen during a call to mute",
                        checked = autoMute,
                        onCheckedChange = { DialerPreferences.setAutoMuteOnCoverEnabled(context, it) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Call blocklist settings",
                        onClick = onOpenCallBlocklist
                    )
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Hide numbers for saved contacts",
                        subtitle = "Show contact name only for saved contacts",
                        checked = hideSavedNumbers,
                        onCheckedChange = { DialerPreferences.setHideSavedContactNumbers(context, it) }
                    )
                }
            }

            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySettingsRow(
                        title = "Sync Google contacts",
                        subtitle = "Pull contacts saved in your Google accounts",
                        onClick = {
                            onSyncGoogleContacts()
                            Toast.makeText(context, "Syncing Google contacts...", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Account sync settings",
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SYNC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Call island & Live Updates",
                        subtitle = CallIslandHelper.islandFeatureNameFor(),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    CallIslandHelper.createIslandSettingsIntent(context)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Permissions & default app",
                        subtitle = if (PermissionsHelper.isDefaultDialer(context)) {
                            "ChaOS Dialer is your default phone app"
                        } else {
                            "Setup guide for ${OemSetupHelper.detectOem().chipLabel} · ${OemSetupHelper.androidVersionLabel()}"
                        },
                        onClick = onOpenPermissions
                    )
                }
            }
        }
    }
}

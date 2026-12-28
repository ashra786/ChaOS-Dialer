package com.hyperdial.app.ui.settings

import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.PowerFeatureScheduler
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.VaultPinDialog
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * ChaOS Dialer Power Features Hub:
 * Every differentiator feature is 100% optional with its own ON/OFF toggle.
 */
@Composable
fun PowerFeaturesScreen(
    contactsRepository: ContactsRepository,
    onOpenContactDetails: (Long?, String?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()

    val fakeCallEnabled by DialerPreferences.fakeCallEnabled.collectAsState()
    val fakeCallName by DialerPreferences.fakeCallName.collectAsState()
    val fakeCallNumber by DialerPreferences.fakeCallNumber.collectAsState()
    val fakeCallDelay by DialerPreferences.fakeCallDelaySeconds.collectAsState()
    val preCallNotesEnabled by DialerPreferences.preCallNotesEnabled.collectAsState()
    val callbackRemindersEnabled by DialerPreferences.callbackRemindersEnabled.collectAsState()
    val ghostCallModeEnabled by DialerPreferences.ghostCallModeEnabled.collectAsState()
    val privateVaultEnabled by DialerPreferences.privateVaultEnabled.collectAsState()
    val dndBypassEnabled by DialerPreferences.dndBypassEnabled.collectAsState()

    val ghostMap by PowerFeaturesStore.ghostExpiryMap.collectAsState()
    val vaultIds by PowerFeaturesStore.vaultContactIds.collectAsState()
    val vaultNumbers by PowerFeaturesStore.vaultNumbers.collectAsState()
    val vipNumbers by PowerFeaturesStore.vipNumbers.collectAsState()

    var showFakeProfileDialog by remember { mutableStateOf(false) }
    var showVaultPinDialog by remember { mutableStateOf(false) }
    var vaultPinSetupMode by remember { mutableStateOf(false) }
    var showVaultContentsDialog by remember { mutableStateOf(false) }
    var allContacts by remember { mutableStateOf<List<ContactSummary>>(emptyList()) }

    val notificationManager = remember(context) {
        context.getSystemService(NotificationManager::class.java)
    }
    var hasDndAccess by remember {
        mutableStateOf(notificationManager?.isNotificationPolicyAccessGranted == true)
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasDndAccess = notificationManager?.isNotificationPolicyAccessGranted == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            showVaultContentsDialog = true
        }
    }

    LaunchedEffect(showVaultContentsDialog) {
        if (showVaultContentsDialog) {
            allContacts = contactsRepository.getContacts()
        }
    }

    fun requestUnlockVault() {
        if (!PowerFeaturesStore.hasVaultPin(context)) {
            vaultPinSetupMode = true
            showVaultPinDialog = true
            return
        }
        val km = context.getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val credentialIntent = km?.createConfirmDeviceCredentialIntent(
            "Unlock Private Vault",
            "Authenticate to view hidden contacts"
        )
        if (credentialIntent != null) {
            runCatching { deviceCredentialLauncher.launch(credentialIntent) }
                .onFailure {
                    vaultPinSetupMode = false
                    showVaultPinDialog = true
                }
        } else {
            vaultPinSetupMode = false
            showVaultPinDialog = true
        }
    }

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
                text = "Power features",
                color = colors.textPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            Text(
                text = "Every feature below is optional. Turn on only what you want.",
                color = colors.textSecondary,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Fake Incoming Call Escape
                item {
                    Column {
                        HyperCardSectionLabel(
                            title = "Fake call escape",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 22.dp) {
                            HyperBouncySwitchRow(
                                title = "Fake incoming call",
                                subtitle = "Trigger a realistic escape call from here or the Quick Settings tile",
                                checked = fakeCallEnabled,
                                onCheckedChange = { DialerPreferences.setFakeCallEnabled(context, it) }
                            )
                            if (fakeCallEnabled) {
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = "Caller profile",
                                    subtitle = "$fakeCallName · $fakeCallNumber",
                                    valueText = "${fakeCallDelay}s",
                                    onClick = { showFakeProfileDialog = true }
                                )
                                HyperHairlineDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DialerPreferences.FAKE_CALL_DELAY_OPTIONS.forEach { sec ->
                                        val selected = sec == fakeCallDelay
                                        Surface(
                                            onClick = {
                                                view.playSystemTapSound()
                                                DialerPreferences.setFakeCallProfile(
                                                    context,
                                                    fakeCallName,
                                                    fakeCallNumber,
                                                    sec
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                colors.accentBlue
                                            } else if (colors.isDark) {
                                                Color(0xFF2C2C30)
                                            } else {
                                                Color(0xFFEDEDEF)
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${sec}s",
                                                    color = if (selected) Color.White else colors.textPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                                HyperHairlineDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Quick Settings tile: Escape Call",
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            PowerFeatureScheduler.scheduleFakeCall(
                                                context = context,
                                                callerName = fakeCallName,
                                                callerNumber = fakeCallNumber,
                                                delaySeconds = fakeCallDelay
                                            )
                                            Toast.makeText(
                                                context,
                                                "Fake call ringing in ${fakeCallDelay}s",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accentGreen,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Test now", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Pre-Call Context Card & 3. Callback Reminders
                item {
                    Column {
                        HyperCardSectionLabel(
                            title = "Smart call workflow",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 22.dp) {
                            HyperBouncySwitchRow(
                                title = "Pre-call notes card",
                                subtitle = "Show the last saved note for a caller right on the ringing & active screen",
                                checked = preCallNotesEnabled,
                                onCheckedChange = { DialerPreferences.setPreCallNotesEnabled(context, it) }
                            )
                            HyperHairlineDivider()
                            HyperBouncySwitchRow(
                                title = "Callback reminders",
                                subtitle = "Long-press Recents or open Contact Info to schedule a 1-tap callback alert",
                                checked = callbackRemindersEnabled,
                                onCheckedChange = { DialerPreferences.setCallbackRemindersEnabled(context, it) }
                            )
                        }
                    }
                }

                // 4. Ghost Temporary Unsaved Calls
                item {
                    Column {
                        HyperCardSectionLabel(
                            title = "Ghost calls",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 22.dp) {
                            HyperBouncySwitchRow(
                                title = "Ghost call mode (24h auto-delete)",
                                subtitle = "Flag unsaved calls from the dialpad or Recents to auto-delete after 24 hours",
                                checked = ghostCallModeEnabled,
                                onCheckedChange = { DialerPreferences.setGhostCallModeEnabled(context, it) }
                            )
                            if (ghostCallModeEnabled || ghostMap.isNotEmpty()) {
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = "Active ghost entries",
                                    subtitle = if (ghostMap.isEmpty()) {
                                        "No numbers queued for auto-delete"
                                    } else {
                                        "Tap to clean up expired logs now"
                                    },
                                    valueText = ghostMap.size.toString(),
                                    onClick = {
                                        scope.launch {
                                            val deleted = PowerFeaturesStore.cleanupExpiredGhostCalls(context)
                                            Toast.makeText(
                                                context,
                                                if (deleted > 0) "Deleted $deleted expired log(s)" else "No expired ghost calls yet",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // 5. Private Contacts Vault
                item {
                    val hiddenTotal = vaultIds.size + vaultNumbers.size
                    Column {
                        HyperCardSectionLabel(
                            title = "Private contacts vault",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 22.dp) {
                            HyperBouncySwitchRow(
                                title = "Enable Private Vault",
                                subtitle = "Hide selected contacts from Recents, Contacts & T9 search behind PIN or screen lock",
                                checked = privateVaultEnabled,
                                onCheckedChange = { DialerPreferences.setPrivateVaultEnabled(context, it) }
                            )
                            if (privateVaultEnabled) {
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = "Open Private Vault",
                                    subtitle = if (hiddenTotal == 0) {
                                        "Hide a contact from Contact Info → ⋮ menu"
                                    } else {
                                        "$hiddenTotal hidden item(s)"
                                    },
                                    onClick = { requestUnlockVault() }
                                )
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = if (PowerFeaturesStore.hasVaultPin(context)) {
                                        "Change Vault PIN"
                                    } else {
                                        "Set Vault PIN"
                                    },
                                    onClick = {
                                        vaultPinSetupMode = true
                                        showVaultPinDialog = true
                                    }
                                )
                            }
                        }
                    }
                }

                // 6. Smart DND Bypass
                item {
                    Column {
                        HyperCardSectionLabel(
                            title = "Smart DND bypass",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 22.dp) {
                            HyperBouncySwitchRow(
                                title = "Repeat-caller & VIP ring-through",
                                subtitle = "Ring through Silent/DND if someone calls 2x in 3 min or is marked VIP",
                                checked = dndBypassEnabled,
                                onCheckedChange = { DialerPreferences.setDndBypassEnabled(context, it) }
                            )
                            if (dndBypassEnabled) {
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = "DND policy access",
                                    subtitle = if (hasDndAccess) {
                                        "Granted — works cleanly during Do Not Disturb"
                                    } else {
                                        "Tap to allow ChaOS Dialer to detect Do Not Disturb status"
                                    },
                                    valueText = if (hasDndAccess) "On" else "Allow",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                )
                                HyperHairlineDivider()
                                HyperBouncySettingsRow(
                                    title = "VIP contacts",
                                    subtitle = "Toggle per contact in Contact Info → ⋮ menu",
                                    valueText = vipNumbers.size.toString(),
                                    onClick = {}
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showFakeProfileDialog) {
        var nameDraft by remember { mutableStateOf(fakeCallName) }
        var numberDraft by remember { mutableStateOf(fakeCallNumber) }
        AlertDialog(
            onDismissRequest = { showFakeProfileDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Fake caller profile", color = colors.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Caller name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentBlue,
                            unfocusedBorderColor = colors.hairline,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = numberDraft,
                        onValueChange = { numberDraft = it },
                        label = { Text("Caller number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentBlue,
                            unfocusedBorderColor = colors.hairline,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DialerPreferences.setFakeCallProfile(context, nameDraft, numberDraft, fakeCallDelay)
                        showFakeProfileDialog = false
                    }
                ) {
                    Text("Save", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFakeProfileDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showVaultPinDialog) {
        VaultPinDialog(
            isSetupMode = vaultPinSetupMode,
            onSuccess = {
                showVaultPinDialog = false
                if (!vaultPinSetupMode) {
                    showVaultContentsDialog = true
                } else {
                    Toast.makeText(context, "Vault PIN saved", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showVaultPinDialog = false }
        )
    }

    if (showVaultContentsDialog) {
        val vaultedContacts = remember(allContacts, vaultIds, vaultNumbers) {
            allContacts.filter { c ->
                c.id in vaultIds || c.phoneNumbers.any {
                    PhoneNumberHelper.normalizeForGrouping(it) in vaultNumbers
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showVaultContentsDialog = false },
            containerColor = colors.cardElevated,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = Color(0xFFBF5AF2),
                    modifier = Modifier.size(24.dp)
                )
            },
            title = {
                Text("Private Vault", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vaultedContacts.isEmpty() && vaultNumbers.isEmpty()) {
                        Text(
                            text = "No hidden contacts yet. Open any contact → ⋮ → Hide in Private Vault.",
                            color = colors.textSecondary,
                            fontSize = 13.5.sp
                        )
                    } else {
                        vaultedContacts.forEach { contact ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            showVaultContentsDialog = false
                                            onOpenContactDetails(contact.id, contact.primaryNumber)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!contact.primaryNumber.isNullOrBlank()) {
                                            Text(
                                                text = contact.primaryNumber.orEmpty(),
                                                color = colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            PowerFeaturesStore.unhideFromVault(
                                                context,
                                                contact.id,
                                                contact.phoneNumbers
                                            )
                                        }
                                    ) {
                                        Text("Unhide", color = colors.accentBlue, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVaultContentsDialog = false }) {
                    Text("Close", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

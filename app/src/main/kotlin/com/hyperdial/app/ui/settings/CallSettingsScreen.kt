package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.BuildConfig
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.DialpadToneMode
import com.hyperdial.app.data.util.OemSetupHelper
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.telecom.CallIslandHelper
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.components.DialpadTonePlayer
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * HyperOS Call Settings screen.
 * Strictly excludes all Call Recording options and audio capture APIs.
 */
@Composable
fun CallSettingsScreen(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenQuickDial: () -> Unit,
    onSyncGoogleContacts: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
    val dialpadTonesEnabled by DialerPreferences.dialpadTonesEnabled.collectAsState()
    val dialpadToneMode by DialerPreferences.dialpadToneMode.collectAsState()
    val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTonePickerDialog by remember { mutableStateOf(false) }
    var foundUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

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
            text = "Call settings",
            color = colors.textPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HyperCard(cornerRadius = 18.dp) {
                    SettingsSwitchRowItem(
                        title = "Hide numbers for saved contacts",
                        subtitle = "Show contact name only for saved contacts",
                        checked = hideSavedNumbers,
                        onCheckedChange = { enabled ->
                            view.playSystemTapSound()
                            DialerPreferences.setHideSavedContactNumbers(context, enabled)
                        }
                    )
                    HyperHairlineDivider()
                    SettingsSwitchRowItem(
                        title = "Dialpad tones",
                        subtitle = if (dialpadTonesEnabled) {
                            "Plays ${dialpadToneMode.label} tone on keypad presses"
                        } else {
                            "Off — uses system tap sounds instead"
                        },
                        checked = dialpadTonesEnabled,
                        onCheckedChange = { enabled ->
                            view.playSystemTapSound()
                            DialerPreferences.setDialpadTonesEnabled(context, enabled)
                            if (enabled) {
                                DialpadTonePlayer.playPreview(context, dialpadToneMode)
                            }
                        }
                    )
                    if (dialpadTonesEnabled) {
                        HyperHairlineDivider()
                        SettingsRowItem(
                            title = "Dialpad tone style",
                            subtitle = dialpadToneMode.label,
                            onClick = { showTonePickerDialog = true }
                        )
                    }
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Quick dial",
                        subtitle = if (quickDialMap.isEmpty()) {
                            "Press & hold keys 2–9 to call immediately"
                        } else {
                            "${quickDialMap.size} shortcut${if (quickDialMap.size == 1) "" else "s"} set (keys 2–9)"
                        },
                        onClick = onOpenQuickDial
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Mobile networks",
                        onClick = { launchSafe(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Call-forwarding settings",
                        onClick = { launchSafe(context, Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)) }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Call waiting",
                        subtitle = "During a call, notify me of other incoming calls",
                        onClick = { launchSafe(context, Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)) }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Call blocklist settings",
                        onClick = {
                            val telecom = context.getSystemService(TelecomManager::class.java)
                            val blockIntent = runCatching {
                                telecom?.createManageBlockedNumbersIntent()
                            }.getOrNull()
                            if (blockIntent != null) {
                                launchSafe(context, blockIntent)
                            } else {
                                Toast.makeText(
                                    context,
                                    "Set HyperDial as default phone app to manage blocked numbers",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Sync Google contacts",
                        subtitle = "Pull contacts saved in your Google accounts",
                        onClick = {
                            onSyncGoogleContacts()
                            Toast.makeText(context, "Syncing Google contacts...", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Account sync settings",
                        onClick = { launchSafe(context, Intent(Settings.ACTION_SYNC_SETTINGS)) }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Permissions & default app",
                        subtitle = if (PermissionsHelper.isDefaultDialer(context)) {
                            "HyperDial is your default phone app"
                        } else {
                            "Setup guide for ${OemSetupHelper.detectOem().chipLabel} · ${OemSetupHelper.androidVersionLabel()}"
                        },
                        onClick = onOpenPermissions
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Call island & Live Updates",
                        subtitle = CallIslandHelper.islandFeatureNameFor(),
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            launchSafe(context, intent)
                        }
                    )
                }
            }

            item {
                HyperCard(cornerRadius = 18.dp) {
                    SettingsRowItem(
                        title = "Check for updates",
                        subtitle = "Check for new HyperDial features",
                        onClick = {
                            Toast.makeText(context, "Checking for updates…", Toast.LENGTH_SHORT).show()
                            scope.launch {
                                AppUpdateManager.checkForUpdate(context, ignoreSkipped = true)
                                    .onSuccess { info ->
                                        if (info != null) {
                                            foundUpdate = info
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "You're on the latest version (v${BuildConfig.VERSION_NAME})",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Could not check for updates",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            }
                        }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Privacy",
                        subtitle = "No call recording or audio capture",
                        onClick = { showPrivacyDialog = true }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "About HyperDial",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        onClick = {
                            Toast.makeText(context, "HyperDial v${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Privacy & Permissions", color = colors.textPrimary) },
            text = {
                Text(
                    "HyperDial operates strictly on-device. It contains zero call recording features, zero microphone capture APIs, and zero accessibility services. Contacts and call logs are read directly from Android system providers.",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        showPrivacyDialog = false
                    }
                ) {
                    Text("Got it", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showTonePickerDialog) {
        AlertDialog(
            onDismissRequest = { showTonePickerDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Dialpad tone style", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DialpadToneMode.entries.forEach { mode ->
                        val selected = mode == dialpadToneMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    DialerPreferences.setDialpadToneMode(context, mode)
                                    DialpadTonePlayer.playPreview(context, mode)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    DialerPreferences.setDialpadToneMode(context, mode)
                                    DialpadTonePlayer.playPreview(context, mode)
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.accentBlue,
                                    unselectedColor = colors.textSecondary
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) colors.accentBlue else colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    text = mode.subtitle,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        showTonePickerDialog = false
                    }
                ) {
                    Text("Done", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    foundUpdate?.let { update ->
        AppUpdateDialog(
            updateInfo = update,
            onDismiss = { foundUpdate = null },
            onSkipVersion = {
                AppUpdateManager.skipVersion(context, update.versionCode)
                foundUpdate = null
            }
        )
    }
}

@Composable
private fun SettingsSwitchRowItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = colors.textTertiary.copy(alpha = 0.45f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                view.playSystemTapSound()
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun launchSafe(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Setting unavailable on this device", Toast.LENGTH_SHORT).show()
    }
}

package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.BuildConfig
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.OemSetupHelper
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.T9InputMode
import com.hyperdial.app.telecom.CallIslandHelper
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncyOptionRow
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * HyperOS Call Settings screen with bouncy spring controls matching the 3-dot overflow popup.
 * Strictly excludes all Call Recording options and audio capture APIs.
 */
@Composable
fun CallSettingsScreen(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAdvancedFeatures: () -> Unit,
    onSyncGoogleContacts: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()
    val hideSavedNumbers by DialerPreferences.hideSavedContactNumbers.collectAsState()
    val dialpadTonesEnabled by DialerPreferences.dialpadTonesEnabled.collectAsState()
    val t9InputMode by DialerPreferences.t9InputMode.collectAsState()
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showT9PickerDialog by remember { mutableStateOf(false) }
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
                    HyperBouncySwitchRow(
                        title = "Hide numbers for saved contacts",
                        subtitle = "Show contact name only for saved contacts",
                        checked = hideSavedNumbers,
                        onCheckedChange = { enabled ->
                            DialerPreferences.setHideSavedContactNumbers(context, enabled)
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySwitchRow(
                        title = "Dialpad tones",
                        subtitle = if (dialpadTonesEnabled) {
                            "Plays standard keypad tone on dialpad presses"
                        } else {
                            "Off — uses system tap sounds instead"
                        },
                        checked = dialpadTonesEnabled,
                        onCheckedChange = { enabled ->
                            // Intentionally silent on toggle ON (no preview beep played)
                            DialerPreferences.setDialpadTonesEnabled(context, enabled)
                        }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "T9 search input",
                        valueText = t9InputMode.label,
                        onClick = { showT9PickerDialog = true }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Advanced features",
                        subtitle = "Quick dial, spam detection & call gestures",
                        onClick = onOpenAdvancedFeatures
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Mobile networks",
                        onClick = { launchSafe(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Call-forwarding settings",
                        onClick = { launchSafe(context, Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Call waiting",
                        subtitle = "During a call, notify me of other incoming calls",
                        onClick = { launchSafe(context, Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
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
                        onClick = { launchSafe(context, Intent(Settings.ACTION_SYNC_SETTINGS)) }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
                        title = "Permissions & default app",
                        subtitle = if (PermissionsHelper.isDefaultDialer(context)) {
                            "HyperDial is your default phone app"
                        } else {
                            "Setup guide for ${OemSetupHelper.detectOem().chipLabel} · ${OemSetupHelper.androidVersionLabel()}"
                        },
                        onClick = onOpenPermissions
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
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
                    HyperBouncySettingsRow(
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
                    HyperBouncySettingsRow(
                        title = "Privacy",
                        subtitle = "No call recording or audio capture",
                        onClick = { showPrivacyDialog = true }
                    )
                    HyperHairlineDivider()
                    HyperBouncySettingsRow(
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

    if (showT9PickerDialog) {
        HyperBouncyModalDialog(
            onDismiss = { showT9PickerDialog = false },
            title = "T9 search input",
            subtitle = "Choose the dialpad layout and predictive input style",
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T9InputMode.entries.forEach { mode ->
                        HyperBouncyOptionRow(
                            title = mode.label,
                            subtitle = mode.subtitle,
                            selected = mode == t9InputMode,
                            onClick = {
                                DialerPreferences.setT9InputMode(context, mode)
                                showT9PickerDialog = false
                            }
                        )
                    }
                }
            },
            buttons = {
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        showT9PickerDialog = false
                    }
                ) {
                    Text("Close", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        HyperBouncyModalDialog(
            onDismiss = { showPrivacyDialog = false },
            title = "Privacy & Permissions",
            content = {
                Text(
                    "HyperDial operates strictly on-device. It contains zero call recording features, zero microphone capture APIs, and zero accessibility services. Contacts, call logs, and motion gestures are processed directly on your device.",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            buttons = {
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

private fun launchSafe(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(context, "Setting unavailable on this device", Toast.LENGTH_SHORT).show()
    }
}

package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * Ringdew Call Settings screen organized into clean HyperOS labels:
 * - Call & network: Mobile networks, Call-forwarding settings, Call waiting,
 *                   Incoming call settings, Location, Auto answer, Advanced settings
 * - Bottom card: Check for updates, Privacy, About the app
 * Strictly excludes all Call Recording options and audio capture APIs.
 */
@Composable
fun CallSettingsScreen(
    onBack: () -> Unit,
    onOpenCallForwarding: () -> Unit,
    onOpenCallWaiting: () -> Unit,
    onOpenIncomingCallSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenAutoAnswer: () -> Unit,
    onOpenAdvancedSettings: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()
    var showPrivacyDialog by remember { mutableStateOf(false) }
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
            fontSize = 34.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Call & network",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySettingsRow(
                            title = "Mobile networks",
                            onClick = { launchSafe(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) }
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Call-forwarding settings",
                            onClick = onOpenCallForwarding
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Call waiting",
                            onClick = onOpenCallWaiting
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Incoming call settings",
                            onClick = onOpenIncomingCallSettings
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Location",
                            onClick = onOpenLocationSettings
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Auto answer",
                            onClick = onOpenAutoAnswer
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Advanced settings",
                            onClick = onOpenAdvancedSettings
                        )
                    }
                }
            }

            item {
                HyperCard(cornerRadius = 18.dp) {
                    HyperBouncySettingsRow(
                        title = "Check for updates",
                        subtitle = "Check for new Ringdew features",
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
                        title = "About Ringdew",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        onClick = {
                            Toast.makeText(context, "Ringdew v${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showPrivacyDialog) {
        HyperBouncyModalDialog(
            onDismiss = { showPrivacyDialog = false },
            title = "Privacy & Permissions",
            content = {
                Text(
                    "Ringdew operates strictly on-device. It contains zero call recording features, zero microphone capture APIs, and zero accessibility services. Contacts, call logs, and motion gestures are processed directly on your device.",
                    color = colors.textSecondary,
                    fontSize = 15.sp,
                    lineHeight = 21.sp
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

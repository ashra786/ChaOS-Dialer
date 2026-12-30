package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.hyperdial.app.data.util.AppLanguageOverride
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.InternationalRoutingMode
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipConfigStore
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.components.HyperAnchoredDropdown
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncyOptionRow
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * ChaOS Dialer Call Settings screen matching the stock dark layout & typography
 * (clean rounded #1C1C1E cards with zero internal divider lines).
 * Strictly excludes Call Recording and all audio capture APIs.
 */
@Composable
fun CallSettingsScreen(
    onBack: () -> Unit,
    onOpenCallForwarding: () -> Unit,
    onOpenCallWaiting: () -> Unit,
    onOpenIncomingCallSettings: () -> Unit,
    onOpenCallBlocklist: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenAutoAnswer: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onOpenVoipSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val autoAnswerEarLift by DialerPreferences.autoAnswerEarLiftEnabled.collectAsState()
    val btDelaySec by DialerPreferences.autoAnswerBluetoothDelaySec.collectAsState()
    val autoAnswerOn = autoAnswerEarLift || btDelaySec > 0
    val internationalMode by DialerPreferences.internationalRoutingMode.collectAsState()
    val languageOverride by DialerPreferences.languageOverride.collectAsState()
    val voipConfig by VoipConfigStore.config.collectAsState()
    var showInternationalModeMenu by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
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
                    contentDescription = strings.back,
                    tint = colors.textPrimary
                )
            }
        }

        Text(
            text = strings.callSettings,
            color = colors.textPrimary,
            fontSize = 34.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                // Clean divider-free card matching stock HyperOS Call settings screenshot
                HyperCard(cornerRadius = 22.dp) {
                    HyperBouncySettingsRow(
                        title = strings.mobileNetworks,
                        onClick = { launchSafe(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) }
                    )
                    HyperBouncySettingsRow(
                        title = strings.callForwarding,
                        onClick = onOpenCallForwarding
                    )
                    HyperBouncySettingsRow(
                        title = strings.callWaiting,
                        subtitle = strings.callWaitingSubtitle,
                        onClick = onOpenCallWaiting
                    )
                    HyperBouncySettingsRow(
                        title = strings.incomingCallSettings,
                        subtitle = strings.incomingCallSubtitle,
                        onClick = onOpenIncomingCallSettings
                    )
                    HyperBouncySettingsRow(
                        title = strings.callBlocklistSettings,
                        onClick = onOpenCallBlocklist
                    )
                    HyperBouncySettingsRow(
                        title = strings.location,
                        subtitle = strings.locationSubtitle,
                        onClick = onOpenLocationSettings
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val modeLabel = when (internationalMode) {
                            InternationalRoutingMode.AUTO -> strings.intlAutoLabel
                            InternationalRoutingMode.ASK -> strings.intlAlwaysAsk
                            InternationalRoutingMode.ALWAYS_SIM -> strings.intlAlwaysSim
                        }
                        val modeSubtitle = when (internationalMode) {
                            InternationalRoutingMode.AUTO -> strings.intlAutoSubtitle
                            InternationalRoutingMode.ASK -> strings.intlAlwaysAskSubtitle
                            InternationalRoutingMode.ALWAYS_SIM -> strings.intlAlwaysSimSubtitle
                        }
                        HyperBouncySettingsRow(
                            title = strings.internationalCalls,
                            subtitle = modeSubtitle,
                            valueText = modeLabel,
                            onClick = { showInternationalModeMenu = true }
                        )
                        HyperAnchoredDropdown(
                            expanded = showInternationalModeMenu,
                            onDismiss = { showInternationalModeMenu = false },
                            width = 236.dp
                        ) {
                            InternationalRoutingMode.entries.forEach { mode ->
                                val optLabel = when (mode) {
                                    InternationalRoutingMode.AUTO -> strings.intlAutoLabel
                                    InternationalRoutingMode.ASK -> strings.intlAlwaysAsk
                                    InternationalRoutingMode.ALWAYS_SIM -> strings.intlAlwaysSim
                                }
                                HyperBouncyOptionRow(
                                    title = optLabel,
                                    selected = mode == internationalMode,
                                    onClick = {
                                        DialerPreferences.setInternationalRoutingMode(context, mode)
                                        showInternationalModeMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val langValueLabel = if (languageOverride == AppLanguageOverride.AUTO) {
                            strings.languageAuto
                        } else {
                            languageOverride.displayName
                        }
                        HyperBouncySettingsRow(
                            title = strings.languageLabel,
                            subtitle = strings.languageSubtitle,
                            valueText = langValueLabel,
                            onClick = { showLanguageMenu = true }
                        )
                        HyperAnchoredDropdown(
                            expanded = showLanguageMenu,
                            onDismiss = { showLanguageMenu = false },
                            width = 228.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                AppLanguageOverride.entries.forEach { opt ->
                                    val optLabel = if (opt == AppLanguageOverride.AUTO) {
                                        strings.languageAuto
                                    } else {
                                        opt.displayName
                                    }
                                    HyperBouncyOptionRow(
                                        title = optLabel,
                                        selected = opt == languageOverride,
                                        onClick = {
                                            DialerPreferences.setLanguageOverride(context, opt)
                                            showLanguageMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HyperBouncySettingsRow(
                        title = strings.autoAnswer,
                        valueText = if (autoAnswerOn) strings.on else strings.off,
                        onClick = onOpenAutoAnswer
                    )
                    HyperBouncySwitchRow(
                        title = strings.internetCallingTitle,
                        subtitle = "Free encrypted calls for international numbers",
                        checked = voipConfig.enabled,
                        onCheckedChange = { enabled ->
                            VoipConfigStore.setEnabled(context, enabled)
                            if (enabled) {
                                VoipCallController.ensureConnectedIfEnabled()
                            } else {
                                VoipCallController.disconnectSignaling()
                            }
                        }
                    )
                    HyperBouncySettingsRow(
                        title = strings.advancedSettings,
                        onClick = onOpenAdvancedSettings
                    )
                }
            }

            item {
                HyperCard(cornerRadius = 22.dp) {
                    HyperBouncySettingsRow(
                        title = strings.checkForUpdates,
                        onClick = {
                            Toast.makeText(context, strings.checkingForUpdates, Toast.LENGTH_SHORT).show()
                            scope.launch {
                                AppUpdateManager.checkForUpdate(context, ignoreSkipped = true)
                                    .onSuccess { info ->
                                        if (info != null) {
                                            foundUpdate = info
                                        } else {
                                            Toast.makeText(
                                                context,
                                                String.format(strings.latestVersionFmt, BuildConfig.VERSION_NAME),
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
                    HyperBouncySettingsRow(
                        title = strings.privacy,
                        onClick = { showPrivacyDialog = true }
                    )
                    HyperBouncySettingsRow(
                        title = strings.aboutApp,
                        valueText = "v${BuildConfig.VERSION_NAME}",
                        onClick = {
                            Toast.makeText(context, "ChaOS Dialer v${BuildConfig.VERSION_NAME}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showPrivacyDialog) {
        HyperBouncyModalDialog(
            onDismiss = { showPrivacyDialog = false },
            title = strings.privacyDialogTitle,
            content = {
                Text(
                    strings.privacyDialogBody,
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
                    Text(strings.gotIt, color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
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

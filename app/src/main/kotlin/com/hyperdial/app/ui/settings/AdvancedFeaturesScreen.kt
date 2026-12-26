package com.hyperdial.app.ui.settings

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.ui.components.HyperBouncyModalDialog
import com.hyperdial.app.ui.components.HyperBouncyOptionRow
import com.hyperdial.app.ui.components.HyperBouncySettingsRow
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperTheme

@Composable
fun AdvancedFeaturesScreen(
    onOpenQuickDial: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors

    val quickDialMap by DialerPreferences.quickDialMap.collectAsState()
    val spamDetectionEnabled by DialerPreferences.spamDetectionEnabled.collectAsState()
    val autoAnswerEarLift by DialerPreferences.autoAnswerEarLiftEnabled.collectAsState()
    val btDelaySec by DialerPreferences.autoAnswerBluetoothDelaySec.collectAsState()
    val autoSilent by DialerPreferences.autoSilentFlipOrCoverEnabled.collectAsState()
    val autoMute by DialerPreferences.autoMuteOnCoverEnabled.collectAsState()
    val autoHold by DialerPreferences.autoHoldOnEarLeaveEnabled.collectAsState()

    var showBtTimerDialog by remember { mutableStateOf(false) }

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
            text = "Advanced features",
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
                        title = "Spam call detection",
                        subtitle = "Flag suspected spam, telemarketers & unverified numbers on-device",
                        checked = spamDetectionEnabled,
                        onCheckedChange = { DialerPreferences.setSpamDetectionEnabled(context, it) }
                    )
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Smart call gestures",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 18.dp) {
                        HyperBouncySwitchRow(
                            title = "Auto-answer on ear lift",
                            subtitle = "Automatically answer incoming calls when lifted to your ear",
                            checked = autoAnswerEarLift,
                            onCheckedChange = { DialerPreferences.setAutoAnswerEarLiftEnabled(context, it) }
                        )
                        HyperHairlineDivider()
                        HyperBouncySettingsRow(
                            title = "Bluetooth auto-answer timer",
                            subtitle = "Auto-answer incoming calls when a Bluetooth headset is connected",
                            valueText = if (btDelaySec <= 0) "Off" else "${btDelaySec}s",
                            onClick = { showBtTimerDialog = true }
                        )
                        HyperHairlineDivider()
                        HyperBouncySwitchRow(
                            title = "Flip or cover to silence",
                            subtitle = "Flip phone face-down or cover top of screen to silence ringing (Bluetooth & normal)",
                            checked = autoSilent,
                            onCheckedChange = { DialerPreferences.setAutoSilentFlipOrCoverEnabled(context, it) }
                        )
                        HyperHairlineDivider()
                        HyperBouncySwitchRow(
                            title = "Cover screen to mute call",
                            subtitle = "Place your hand over the top of the screen during a call to mute (Bluetooth & normal)",
                            checked = autoMute,
                            onCheckedChange = { DialerPreferences.setAutoMuteOnCoverEnabled(context, it) }
                        )
                        HyperHairlineDivider()
                        HyperBouncySwitchRow(
                            title = "Auto-hold away from ear",
                            subtitle = "Hold active earpiece calls if away from your ear for 8 seconds (off on speaker & Bluetooth)",
                            checked = autoHold,
                            onCheckedChange = { DialerPreferences.setAutoHoldOnEarLeaveEnabled(context, it) }
                        )
                    }
                }
            }
        }
    }

    if (showBtTimerDialog) {
        HyperBouncyModalDialog(
            onDismiss = { showBtTimerDialog = false },
            title = "Bluetooth auto-answer timer",
            subtitle = "Choose how long to wait before answering on Bluetooth",
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DialerPreferences.BLUETOOTH_AUTO_ANSWER_OPTIONS.forEach { sec ->
                        HyperBouncyOptionRow(
                            title = if (sec == 0) "Off" else "After $sec seconds",
                            subtitle = if (sec == 0) {
                                "Answer manually on Bluetooth"
                            } else {
                                "Shows countdown before answering automatically"
                            },
                            selected = sec == btDelaySec,
                            onClick = {
                                DialerPreferences.setAutoAnswerBluetoothDelaySec(context, sec)
                                showBtTimerDialog = false
                            }
                        )
                    }
                }
            },
            buttons = {
                TextButton(
                    onClick = {
                        view.playSystemTapSound()
                        showBtTimerDialog = false
                    }
                ) {
                    Text("Close", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

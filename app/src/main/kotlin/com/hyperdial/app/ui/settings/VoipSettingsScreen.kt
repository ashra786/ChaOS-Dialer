package com.hyperdial.app.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipConfigStore
import com.hyperdial.app.telecom.voip.VoipMediaType
import com.hyperdial.app.ui.components.HyperBouncySwitchRow
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperCardSectionLabel
import com.hyperdial.app.ui.components.playSystemTapSound
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme

@Composable
fun VoipSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = HyperTheme.colors
    val config by VoipConfigStore.config.collectAsState()
    val connected by VoipCallController.isSignalingConnected.collectAsState()

    var primaryUrl by remember(config.primaryServerUrl) { mutableStateOf(config.primaryServerUrl) }
    var fallbackUrl by remember(config.fallbackServerUrl) { mutableStateOf(config.fallbackServerUrl) }
    var userId by remember(config.userId) { mutableStateOf(config.userId) }
    var displayName by remember(config.displayName) { mutableStateOf(config.displayName) }
    var phoneToLink by remember { mutableStateOf("") }
    var testPeerId by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var pendingCallPeer by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val peer = pendingCallPeer
        pendingCallPeer = null
        if (grants.values.all { it } && !peer.isNullOrBlank()) {
            VoipCallController.startOutgoingCall(
                peerUserId = peer,
                peerDisplayNumber = peer,
                mediaType = VoipMediaType.AUDIO,
                onFailure = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
            )
        } else if (!grants.values.all { it }) {
            Toast.makeText(context, "Microphone permission is required for internet calls", Toast.LENGTH_SHORT).show()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = colors.accentBlue,
        unfocusedBorderColor = colors.hairline,
        focusedLabelColor = colors.accentBlue,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accentBlue
    )

    val statusText = when {
        connected -> "Connected"
        config.isConfigured -> "Configured (Offline)"
        else -> "Not configured"
    }
    val statusColor = when {
        connected -> HyperGreen
        config.isConfigured -> colors.accentBlue
        else -> colors.textSecondary
    }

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
            text = "Internet calling",
            color = colors.textPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Text(
            text = "Status: $statusText",
            color = statusColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HyperCard(cornerRadius = 20.dp) {
                    HyperBouncySwitchRow(
                        title = "Enable WebRTC calling",
                        subtitle = "GMS-free encrypted calls via your own server (zero call recording)",
                        checked = config.enabled,
                        onCheckedChange = { enabled ->
                            VoipConfigStore.setEnabled(context, enabled)
                            if (enabled) VoipCallController.ensureConnectedIfEnabled()
                        }
                    )
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Self-hosted server",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = primaryUrl,
                                onValueChange = { primaryUrl = it },
                                label = { Text("Primary server URL") },
                                placeholder = { Text("http://192.168.1.10:8443 or https://...") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = fallbackUrl,
                                onValueChange = { fallbackUrl = it },
                                label = { Text("Fallback URL (optional)") },
                                placeholder = { Text("https://eu.example.com") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = userId,
                                onValueChange = { userId = it },
                                label = { Text("User ID (3–40 chars)") },
                                placeholder = { Text("alice") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display name") },
                                placeholder = { Text("Alice") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = phoneToLink,
                                onValueChange = { phoneToLink = it },
                                label = { Text("Link phone # (optional, SHA-256 hashed)") },
                                placeholder = { Text("+919876543210") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !isBusy && primaryUrl.isNotBlank() && userId.isNotBlank(),
                                onClick = {
                                    isBusy = true
                                    VoipCallController.registerAndConnect(
                                        context = context,
                                        primaryServerUrl = primaryUrl,
                                        fallbackServerUrl = fallbackUrl,
                                        userId = userId,
                                        displayName = displayName,
                                        rawPhoneToLink = phoneToLink
                                    ) { result ->
                                        isBusy = false
                                        result.onSuccess {
                                            Toast.makeText(context, "Registered & connecting as ${it.userId}", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Registration failed", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HyperGreen, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBusy) "Connecting…" else "Register & Connect", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (config.isConfigured) {
                item {
                    Column {
                        HyperCardSectionLabel(
                            title = "Test call by User ID",
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                        HyperCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = testPeerId,
                                    onValueChange = { testPeerId = it },
                                    label = { Text("Peer User ID") },
                                    placeholder = { Text("bob") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    enabled = testPeerId.isNotBlank(),
                                    onClick = {
                                        val peer = testPeerId.trim()
                                        if (VoipCallController.hasMediaPermissions(context, VoipMediaType.AUDIO)) {
                                            VoipCallController.startOutgoingCall(
                                                peerUserId = peer,
                                                peerDisplayNumber = peer,
                                                mediaType = VoipMediaType.AUDIO,
                                                onFailure = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                            )
                                        } else {
                                            pendingCallPeer = peer
                                            micPermLauncher.launch(
                                                VoipCallController.requiredRuntimePermissions(VoipMediaType.AUDIO)
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Call via WebRTC", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

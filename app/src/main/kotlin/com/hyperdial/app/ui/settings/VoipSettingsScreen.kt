package com.hyperdial.app.ui.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipConfigStore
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

    var mobileNumber by remember(config.linkedPhoneDisplay) { mutableStateOf(config.linkedPhoneDisplay) }
    var userId by remember(config.userId) {
        mutableStateOf(if (config.isProfileLocked) config.userId else "")
    }
    var recoveryPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = colors.accentBlue,
        unfocusedBorderColor = colors.hairline,
        focusedLabelColor = colors.accentBlue,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accentBlue
    )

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
            text = "International Calling",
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
                HyperCard(cornerRadius = 22.dp) {
                    HyperBouncySwitchRow(
                        title = "International Calling",
                        subtitle = "Free calls for international numbers",
                        checked = config.enabled,
                        onCheckedChange = { enabled ->
                            VoipConfigStore.setEnabled(context, enabled)
                            if (enabled) {
                                VoipCallController.ensureConnectedIfEnabled()
                            } else {
                                VoipCallController.disconnectSignaling()
                            }
                        }
                    )
                }
            }

            item {
                Column {
                    HyperCardSectionLabel(
                        title = "Link your number",
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    HyperCard(cornerRadius = 22.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (config.isProfileLocked) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = HyperGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Connected & locked",
                                        color = HyperGreen,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Mobile number", color = colors.textSecondary, fontSize = 12.sp)
                                    Text(
                                        config.linkedPhoneDisplay,
                                        color = colors.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("User ID", color = colors.textSecondary, fontSize = 12.sp)
                                    Text(
                                        config.userId,
                                        color = colors.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (config.recoveryPinHash.isNotBlank()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Recovery PIN", color = colors.textSecondary, fontSize = 12.sp)
                                        Text(
                                            "Saved securely",
                                            color = colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Text(
                                    text = "Your number is kept private and cannot be changed once connected.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            } else {
                                OutlinedTextField(
                                    value = mobileNumber,
                                    onValueChange = { next ->
                                        errorText = null
                                        val filtered = next.filterIndexed { idx, ch ->
                                            ch.isDigit() || (ch == '+' && idx == 0) || ch == ' '
                                        }
                                        if (filtered.count(Char::isDigit) <= 20 && filtered.length <= 22) {
                                            mobileNumber = filtered
                                        }
                                    },
                                    label = { Text("Mobile number (with +country code)") },
                                    placeholder = { Text("+91 9876543210") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = userId,
                                    onValueChange = { next ->
                                        errorText = null
                                        val filtered = next.filter {
                                            it.isLetterOrDigit() || it == '.' || it == '_' || it == '-'
                                        }
                                        if (filtered.length <= 20) userId = filtered
                                    },
                                    label = { Text("User ID (unique, max 20)") },
                                    placeholder = { Text("your_unique_id") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = recoveryPin,
                                    onValueChange = { next ->
                                        errorText = null
                                        val digitsOnly = next.filter(Char::isDigit)
                                        if (digitsOnly.length <= 6) recoveryPin = digitsOnly
                                    },
                                    label = { Text("Recovery PIN (4–6 digits)") },
                                    placeholder = { Text("••••") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                errorText?.let { msg ->
                                    Text(
                                        text = msg,
                                        color = colors.accentRed,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "Your number is kept private. Save your Recovery PIN to restore your account if you switch phones. Once connected, your number and User ID cannot be changed.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                                Button(
                                    enabled = !isBusy && mobileNumber.isNotBlank() && userId.length >= 3 && recoveryPin.length >= 4,
                                    onClick = {
                                        errorText = null
                                        isBusy = true
                                        VoipCallController.linkProfileAndLock(
                                            context = context,
                                            rawPhoneNumber = mobileNumber,
                                            requestedUserId = userId,
                                            recoveryPin = recoveryPin
                                        ) { res ->
                                            isBusy = false
                                            res.onSuccess {
                                                Toast.makeText(context, "Connected as ${it.userId}", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                val msg = err.message ?: "Unable to connect. Try another User ID."
                                                errorText = msg
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HyperGreen,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isBusy) "Connecting…" else "Connect", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

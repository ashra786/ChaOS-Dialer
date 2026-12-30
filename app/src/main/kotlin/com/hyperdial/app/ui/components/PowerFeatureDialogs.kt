package com.hyperdial.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.PowerFeatureScheduler
import com.hyperdial.app.ui.theme.HyperTheme
import java.util.Calendar

private data class ReminderPreset(
    val label: String,
    val subtitle: String,
    val triggerAtMs: () -> Long
)

@Composable
fun CallbackReminderDialog(
    displayName: String,
    phoneNumber: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val presets = remember {
        listOf(
            ReminderPreset("In 15 minutes", "Quick callback nudge") {
                System.currentTimeMillis() + 15L * 60L * 1000L
            },
            ReminderPreset("In 1 hour", "Remind me later") {
                System.currentTimeMillis() + 60L * 60L * 1000L
            },
            ReminderPreset("Tonight · 8:00 PM", "Evening reminder") {
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 20)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }.timeInMillis
            },
            ReminderPreset("Tomorrow · 9:00 AM", "Morning reminder") {
                Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(26.dp)
            )
        },
        title = {
            Text(
                text = "Remind me to call back",
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = displayName.ifBlank { phoneNumber },
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                presets.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                PowerFeatureScheduler.scheduleCallbackReminder(
                                    context = context,
                                    displayName = displayName,
                                    phoneNumber = phoneNumber,
                                    triggerAtMs = preset.triggerAtMs()
                                )
                                Toast.makeText(
                                    context,
                                    "Reminder set · ${preset.label}",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = preset.subtitle,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun CallNoteEditorDialog(
    displayName: String,
    phoneNumber: String,
    onSaved: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    var noteText by remember(phoneNumber) {
        mutableStateOf(PowerFeaturesStore.getCallNote(context, phoneNumber))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = "Call note",
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Shows automatically on the calling screen for $displayName",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = {
                        Text(
                            text = "e.g. Confirm invoice #402 or ask about Friday",
                            color = colors.textTertiary
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.hairline,
                        cursorColor = colors.accentBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = noteText.trim()
                    val result = com.hyperdial.app.data.util.NotesIntegrationHelper.saveCallNoteWithFallback(
                        context = context,
                        rawNumber = phoneNumber,
                        noteText = trimmed,
                        contactName = displayName
                    )
                    onSaved(trimmed)
                    val msg = when (result.destination) {
                        com.hyperdial.app.data.util.CallNoteSaveDestination.CLEARED -> "Note cleared"
                        com.hyperdial.app.data.util.CallNoteSaveDestination.OPENED_NOTES_APP ->
                            "Saved to ${result.appName ?: "Notes"} (${result.title})"
                        com.hyperdial.app.data.util.CallNoteSaveDestination.SAVED_LOCALLY ->
                            "Saved in ChaOS Dialer"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) {
                Text("Save", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun VaultPinDialog(
    isSetupMode: Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = if (isSetupMode) "Set Private Vault PIN" else "Unlock Private Vault",
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isSetupMode) {
                        "Choose a 4-digit PIN to protect hidden contacts and call logs."
                    } else {
                        "Enter your 4-digit Vault PIN to view hidden contacts."
                    },
                    color = colors.textSecondary,
                    fontSize = 13.5.sp
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) {
                            pin = value
                            errorText = null
                        }
                    },
                    singleLine = true,
                    label = { Text(if (isSetupMode) "New 4-digit PIN" else "4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.hairline,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSetupMode) {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { value ->
                            if (value.length <= 4 && value.all { it.isDigit() }) {
                                confirmPin = value
                                errorText = null
                            }
                        },
                        singleLine = true,
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        color = colors.accentRed,
                        fontSize = 12.5.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (pin.length != 4) {
                        errorText = "PIN must be exactly 4 digits"
                        return@TextButton
                    }
                    if (isSetupMode) {
                        if (pin != confirmPin) {
                            errorText = "PINs do not match"
                            return@TextButton
                        }
                        PowerFeaturesStore.setVaultPin(context, pin)
                        onSuccess()
                    } else {
                        if (PowerFeaturesStore.verifyVaultPin(context, pin)) {
                            onSuccess()
                        } else {
                            errorText = "Incorrect PIN"
                            pin = ""
                        }
                    }
                }
            ) {
                Text(
                    text = if (isSetupMode) "Save & Open" else "Unlock",
                    color = colors.accentBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

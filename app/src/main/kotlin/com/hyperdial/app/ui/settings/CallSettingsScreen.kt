package com.hyperdial.app.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.BuildConfig
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.OemSetupHelper
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.telecom.CallIslandHelper
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.components.HyperCard
import com.hyperdial.app.ui.components.HyperHairlineDivider
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

/**
 * HyperOS Call Settings screen matching frames #59-#64 of the user's video.
 * Strictly excludes all Call Recording options and audio capture APIs.
 */
@Composable
fun CallSettingsScreen(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSyncGoogleContacts: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val scope = rememberCoroutineScope()
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showUpdateUrlDialog by remember { mutableStateOf(false) }
    var manifestUrlDraft by remember { mutableStateOf(AppUpdateManager.getManifestUrl(context)) }
    var foundUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (!AppUpdateManager.canInstallPackages(context)) {
                Toast.makeText(
                    context,
                    "Allow HyperDial to install apps, then select the APK again",
                    Toast.LENGTH_LONG
                ).show()
                runCatching {
                    context.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
                }
            } else {
                AppUpdateManager.launchApkInstallerFromUri(context, uri)
                    .onFailure { Toast.makeText(context, "Unable to open installer", Toast.LENGTH_SHORT).show() }
            }
        }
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
            IconButton(onClick = onBack) {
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
                        subtitle = if (AppUpdateManager.getManifestUrl(context).isBlank()) {
                            "Set an update URL or install an APK file"
                        } else {
                            "Check for new HyperDial features"
                        },
                        onClick = {
                            if (AppUpdateManager.getManifestUrl(context).isBlank()) {
                                manifestUrlDraft = AppUpdateManager.getManifestUrl(context)
                                showUpdateUrlDialog = true
                            } else {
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
                        }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Update source URL",
                        subtitle = AppUpdateManager.getManifestUrl(context).ifBlank { "Not configured" },
                        onClick = {
                            manifestUrlDraft = AppUpdateManager.getManifestUrl(context)
                            showUpdateUrlDialog = true
                        }
                    )
                    HyperHairlineDivider()
                    SettingsRowItem(
                        title = "Install update APK",
                        subtitle = "Pick a newer HyperDial .apk from storage",
                        onClick = {
                            runCatching {
                                apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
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
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Got it", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showUpdateUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateUrlDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Update source URL", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste the HTTPS link to your update.json manifest. HyperDial will check it on open and show an install popup when a newer version is available.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = manifestUrlDraft,
                        onValueChange = { manifestUrlDraft = it },
                        placeholder = { Text("https://.../update.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = manifestUrlDraft.trim()
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("https://", ignoreCase = true)) {
                            Toast.makeText(context, "URL must start with https://", Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        AppUpdateManager.setManifestUrl(context, trimmed)
                        AppUpdateManager.clearSkippedVersion(context)
                        showUpdateUrlDialog = false
                        Toast.makeText(
                            context,
                            if (trimmed.isEmpty()) "Update source cleared" else "Update source saved",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Save", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateUrlDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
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
private fun SettingsRowItem(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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

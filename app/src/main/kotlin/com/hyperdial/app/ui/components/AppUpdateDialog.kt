package com.hyperdial.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.BuildConfig
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.LocalAppStrings
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Popup shown when opening HyperDial if a newer release is published in update.json.
 * Downloads the APK with live progress, handles "Install unknown apps" permission,
 * and opens the Android package installer directly.
 */
@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun triggerInstall(apkFile: File) {
        if (!AppUpdateManager.canInstallPackages(context)) {
            Toast.makeText(
                context,
                "Allow ChaOS Dialer to install updates, then tap Install again",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                context.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
            }
            return
        }
        AppUpdateManager.launchApkInstaller(context, apkFile)
            .onFailure { err -> errorText = err.message ?: "Unable to launch installer" }
    }

    AlertDialog(
        onDismissRequest = {
            if (!updateInfo.mandatory && !isDownloading) onDismiss()
        },
        containerColor = colors.cardElevated,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(HyperGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = HyperGreen,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = strings.updateAvailable,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentBlue.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → v${updateInfo.versionName}",
                        color = colors.accentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.whatsNew,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = updateInfo.releaseNotes,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )
                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = HyperGreen,
                            trackColor = colors.hairline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Text(
                            text = String.format(strings.downloadingPctFmt, (progress * 100f).roundToInt()),
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        color = colors.accentRed,
                        fontSize = 12.5.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isDownloading,
                onClick = {
                    val readyFile = downloadedApk
                    if (readyFile != null && readyFile.exists()) {
                        triggerInstall(readyFile)
                    } else {
                        errorText = null
                        isDownloading = true
                        progress = 0f
                        scope.launch {
                            AppUpdateManager.downloadApk(context, updateInfo) { frac ->
                                progress = frac
                            }.onSuccess { file ->
                                isDownloading = false
                                downloadedApk = file
                                triggerInstall(file)
                            }.onFailure { err ->
                                isDownloading = false
                                errorText = err.message ?: "Download failed"
                            }
                        }
                    }
                }
            ) {
                Text(
                    text = when {
                        isDownloading -> strings.downloading
                        downloadedApk != null -> strings.install
                        else -> strings.updateNow
                    },
                    color = if (isDownloading) colors.textTertiary else HyperGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        },
        dismissButton = {
            if (!updateInfo.mandatory && !isDownloading) {
                Row {
                    TextButton(onClick = onSkipVersion) {
                        Text(strings.skip, color = colors.textTertiary)
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    TextButton(onClick = onDismiss) {
                        Text(strings.later, color = colors.textSecondary)
                    }
                }
            }
        }
    )
}

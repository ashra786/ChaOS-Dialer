package com.hyperdial.app.data.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.hyperdial.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val mandatory: Boolean = false
)

/**
 * Self-hosted in-app APK update checker & installer for HyperDial.
 * Reads a simple JSON manifest hosted over HTTPS (e.g., GitHub Releases / GitHub Pages):
 * {
 *   "versionCode": 6,
 *   "versionName": "1.2.1",
 *   "apkUrl": "https://example.com/HyperDial-v1.2.1.apk",
 *   "releaseNotes": "• Added ...",
 *   "mandatory": false
 * }
 */
object AppUpdateManager {

    private const val PREFS_NAME = "hyperdial_prefs"
    private const val KEY_MANIFEST_URL = "update_manifest_url"
    private const val KEY_SKIPPED_VERSION = "update_skipped_version_code"
    private const val UPDATES_DIR = "updates"
    private const val APK_FILE_NAME = "HyperDial-update.apk"

    // Hosted HTTPS update.json URL so automatic update checks work out of the box.
    const val DEFAULT_MANIFEST_URL = "https://raw.githubusercontent.com/ashra786/ChaOS-Dialer/main/update.json"

    fun getManifestUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_MANIFEST_URL, DEFAULT_MANIFEST_URL).orEmpty().trim()
    }

    fun setManifestUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MANIFEST_URL, url.trim())
            .apply()
    }

    fun getSkippedVersionCode(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SKIPPED_VERSION, -1)

    fun skipVersion(context: Context, versionCode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SKIPPED_VERSION, versionCode)
            .apply()
    }

    fun clearSkippedVersion(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SKIPPED_VERSION)
            .apply()
    }

    suspend fun checkForUpdate(
        context: Context,
        ignoreSkipped: Boolean = false
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        val baseUrl = getManifestUrl(context)
        if (baseUrl.isBlank()) {
            return@withContext Result.success(null)
        }
        if (!baseUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("Update URL must start with https://")
            )
        }

        // Bypass Android HTTP & GitHub Fastly CDN caches so newly published releases appear immediately
        val separator = if (baseUrl.contains('?')) '&' else '?'
        val urlString = "$baseUrl${separator}t=${System.currentTimeMillis()}"

        var lastError: Throwable? = null
        repeat(2) { attempt ->
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    useCaches = false
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("Update check failed (HTTP $code)"))
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val remoteCode = json.optInt("versionCode", -1)
                val remoteName = json.optString("versionName").trim()
                val apkUrl = json.optString("apkUrl").trim()
                val notes = json.optString("releaseNotes").trim()
                val mandatory = json.optBoolean("mandatory", false)

                if (remoteCode <= 0 || apkUrl.isBlank() || !apkUrl.startsWith("https://", ignoreCase = true)) {
                    return@withContext Result.failure(IllegalStateException("Invalid update manifest format"))
                }

                if (remoteCode <= BuildConfig.VERSION_CODE) {
                    return@withContext Result.success(null)
                }
                if (!ignoreSkipped && !mandatory && remoteCode == getSkippedVersionCode(context)) {
                    return@withContext Result.success(null)
                }

                return@withContext Result.success(
                    AppUpdateInfo(
                        versionCode = remoteCode,
                        versionName = remoteName.ifBlank { "v$remoteCode" },
                        apkUrl = apkUrl,
                        releaseNotes = notes.ifBlank { "Bug fixes and new ChaOS Dialer improvements." },
                        mandatory = mandatory
                    )
                )
            } catch (e: IOException) {
                lastError = e
                if (attempt == 0) delay(800L)
            } catch (e: Throwable) {
                return@withContext Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }
        return@withContext Result.failure(lastError ?: IOException("Update check failed"))
    }

    suspend fun downloadApk(
        context: Context,
        updateInfo: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!updateInfo.apkUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("APK URL must start with https://"))
        }

        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { if (!exists()) mkdirs() }
        val targetFile = File(updatesDir, APK_FILE_NAME)
        val tempFile = File(updatesDir, "$APK_FILE_NAME.part")

        var conn: HttpURLConnection? = null
        return@withContext try {
            conn = (URL(updateInfo.apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 12000
                readTimeout = 30000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (tempFile.length() < 100_000L) {
                tempFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded file is incomplete"))
            }

            // Basic safety check: confirm archive matches HyperDial's package name
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    tempFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(tempFile.absolutePath, 0)
            }
            if (archiveInfo != null && archiveInfo.packageName != context.packageName) {
                tempFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("APK package (${archiveInfo.packageName}) does not match ChaOS Dialer")
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            Result.success(targetFile)
        } catch (e: Throwable) {
            tempFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Also lets users install a newer HyperDial APK picked directly from Downloads / Files.
     */
    fun launchApkInstallerFromUri(context: Context, contentUri: Uri): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }
}

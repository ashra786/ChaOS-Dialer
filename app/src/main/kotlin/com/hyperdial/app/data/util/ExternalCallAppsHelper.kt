package com.hyperdial.app.data.util

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.Manifest
import androidx.core.content.ContextCompat

data class ExternalCallAppOption(
    val packageName: String,
    val label: String,
    val regionTag: String? = null,
    val isConnectedToContact: Boolean = false,
    val dataRowId: Long? = null,
    val mimeType: String? = null
)

/**
 * Discovers ALL calling/messaging apps installed on the device AND checks Android's
 * ContactsContract.Data for apps explicitly synced/connected to the target contact's number
 * (regardless of country/region — connected apps always appear at the top).
 */
object ExternalCallAppsHelper {

    private val APP_CATALOG: Map<String, ExternalCallAppOption> = mapOf(
        "com.whatsapp" to ExternalCallAppOption("com.whatsapp", "WhatsApp"),
        "com.whatsapp.w4b" to ExternalCallAppOption("com.whatsapp.w4b", "WhatsApp Business"),
        "org.telegram.messenger" to ExternalCallAppOption("org.telegram.messenger", "Telegram"),
        "org.telegram.messenger.web" to ExternalCallAppOption("org.telegram.messenger.web", "Telegram"),
        "com.tencent.mm" to ExternalCallAppOption("com.tencent.mm", "WeChat"),
        "com.tencent.mobileqq" to ExternalCallAppOption("com.tencent.mobileqq", "QQ"),
        "org.thoughtcrime.securesms" to ExternalCallAppOption("org.thoughtcrime.securesms", "Signal"),
        "jp.naver.line.android" to ExternalCallAppOption("jp.naver.line.android", "LINE"),
        "com.kakao.talk" to ExternalCallAppOption("com.kakao.talk", "KakaoTalk"),
        "com.viber.voip" to ExternalCallAppOption("com.viber.voip", "Viber"),
        "com.google.android.apps.tachyon" to ExternalCallAppOption("com.google.android.apps.tachyon", "Google Meet"),
        "com.google.android.apps.meetings" to ExternalCallAppOption("com.google.android.apps.meetings", "Google Meet"),
        "com.skype.raider" to ExternalCallAppOption("com.skype.raider", "Skype")
    )

    private val MIME_TO_APP_PACKAGE: List<Pair<String, String>> = listOf(
        "com.whatsapp.w4b" to "com.whatsapp.w4b",
        "com.whatsapp" to "com.whatsapp",
        "org.telegram" to "org.telegram.messenger",
        "com.tencent.mm" to "com.tencent.mm",
        "com.tencent.mobileqq" to "com.tencent.mobileqq",
        "org.thoughtcrime.securesms" to "org.thoughtcrime.securesms",
        "jp.naver.line" to "jp.naver.line.android",
        "com.kakao.talk" to "com.kakao.talk",
        "com.viber" to "com.viber.voip",
        "com.google.android.apps.tachyon" to "com.google.android.apps.tachyon",
        "com.google.android.apps.meetings" to "com.google.android.apps.meetings",
        "com.skype" to "com.skype.raider"
    )

    fun priorityPackagesForDestination(countryIso: String): List<String> {
        val all = APP_CATALOG.keys.toList()
        val head = when (countryIso.trim().uppercase()) {
            "CN" -> listOf("com.tencent.mm", "com.tencent.mobileqq")
            "JP", "TH", "TW" -> listOf("jp.naver.line.android")
            "KR" -> listOf("com.kakao.talk", "jp.naver.line.android")
            else -> listOf("com.whatsapp", "org.telegram.messenger")
        }
        return (head + all).distinct()
    }

    /**
     * Returns ALL installed calling apps without hiding any region's apps.
     * Any app that Android's ContactsContract.Data knows is actually linked to [rawNumber]
     * is boosted to the top with `isConnectedToContact = true` and a direct `dataRowId` URI.
     */
    fun getInstalledAppsForDestination(
        context: Context,
        destinationCountryIso: String,
        rawNumber: String = ""
    ): List<ExternalCallAppOption> {
        val pm = context.packageManager
        val connectedByPkg = if (rawNumber.isNotBlank()) {
            findConnectedAppsForNumber(context, rawNumber)
        } else {
            emptyMap()
        }

        val seenLabels = HashSet<String>()
        val connected = ArrayList<ExternalCallAppOption>()
        val installed = ArrayList<ExternalCallAppOption>()

        for (pkg in priorityPackagesForDestination(destinationCountryIso)) {
            val base = APP_CATALOG[pkg] ?: continue
            if (base.label in seenLabels) continue
            if (!isPackageInstalled(pm, pkg)) continue

            val link = connectedByPkg[pkg]
            seenLabels.add(base.label)
            if (link != null) {
                connected.add(
                    base.copy(
                        isConnectedToContact = true,
                        regionTag = "Connected",
                        dataRowId = link.first,
                        mimeType = link.second
                    )
                )
            } else {
                installed.add(base)
            }
        }
        return connected + installed
    }

    private fun findConnectedAppsForNumber(
        context: Context,
        rawNumber: String
    ): Map<String, Pair<Long, String>> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return emptyMap()
        }

        val contactId = runCatching {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawNumber.trim())
            )
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
        }.getOrNull() ?: return emptyMap()

        val result = LinkedHashMap<String, Pair<Long, String>>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE),
                "${ContactsContract.Data.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val rowId = cursor.getLong(0)
                    val mime = cursor.getString(1).orEmpty().lowercase()
                    val matchedPkg = MIME_TO_APP_PACKAGE.firstOrNull { (prefix, _) ->
                        mime.contains(prefix)
                    }?.second ?: continue
                    // Prefer voice/call mimetypes if multiple rows exist for the same app
                    val existing = result[matchedPkg]
                    val isCallRow = mime.contains("call") || mime.contains("voip") || mime.contains("video")
                    if (existing == null || isCallRow) {
                        result[matchedPkg] = rowId to mime
                    }
                }
            }
        }
        return result
    }

    fun launchAppForNumber(
        context: Context,
        option: ExternalCallAppOption,
        internationalDigits: String
    ): Boolean {
        // 1. Direct synced ContactsContract.Data action (works for connected WhatsApp/TG/WeChat/Signal/etc.)
        if (option.dataRowId != null && !option.mimeType.isNullOrBlank()) {
            val rowUri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, option.dataRowId)
            val dataIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(rowUri, option.mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = runCatching { context.startActivity(dataIntent); true }.getOrDefault(false)
            if (ok) return true
        }

        // 2. Direct deep-link by phone number where supported
        val digits = internationalDigits.filter(Char::isDigit)
        val deepLinkIntent = if (digits.isNotEmpty()) {
            when (option.packageName) {
                "com.whatsapp", "com.whatsapp.w4b" -> Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://api.whatsapp.com/send?phone=$digits")
                ).setPackage(option.packageName)

                "org.telegram.messenger", "org.telegram.messenger.web" -> Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://t.me/+$digits")
                ).setPackage(option.packageName)

                "com.viber.voip" -> Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("viber://chat?number=%2B$digits")
                ).setPackage(option.packageName)

                else -> null
            }
        } else {
            null
        }

        if (deepLinkIntent != null) {
            val launched = runCatching {
                deepLinkIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(deepLinkIntent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        // 3. Safe fallback: open the installed app directly
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(option.packageName)
                ?: return false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }
}

package com.hyperdial.app.data.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

data class ExternalCallAppOption(
    val packageName: String,
    val label: String,
    val regionTag: String? = null
)

/**
 * Region-aware discovery and launching of installed free internet calling apps.
 * Works completely without Google Play Services (e.g., prioritizes WeChat/QQ for +86 China,
 * Line for JP/TH/TW, KakaoTalk for KR, and WhatsApp/Telegram/Signal/Viber/Meet globally).
 */
object ExternalCallAppsHelper {

    private val APP_CATALOG: Map<String, ExternalCallAppOption> = mapOf(
        "com.tencent.mm" to ExternalCallAppOption("com.tencent.mm", "WeChat", "Recommended in China"),
        "com.tencent.mobileqq" to ExternalCallAppOption("com.tencent.mobileqq", "QQ", "China"),
        "jp.naver.line.android" to ExternalCallAppOption("jp.naver.line.android", "LINE", "Popular in Asia"),
        "com.kakao.talk" to ExternalCallAppOption("com.kakao.talk", "KakaoTalk", "Popular in Korea"),
        "com.whatsapp" to ExternalCallAppOption("com.whatsapp", "WhatsApp"),
        "com.whatsapp.w4b" to ExternalCallAppOption("com.whatsapp.w4b", "WhatsApp Business"),
        "org.telegram.messenger" to ExternalCallAppOption("org.telegram.messenger", "Telegram"),
        "org.telegram.messenger.web" to ExternalCallAppOption("org.telegram.messenger.web", "Telegram"),
        "org.thoughtcrime.securesms" to ExternalCallAppOption("org.thoughtcrime.securesms", "Signal"),
        "com.viber.voip" to ExternalCallAppOption("com.viber.voip", "Viber"),
        "com.google.android.apps.tachyon" to ExternalCallAppOption("com.google.android.apps.tachyon", "Google Meet"),
        "com.google.android.apps.meetings" to ExternalCallAppOption("com.google.android.apps.meetings", "Google Meet"),
        "com.skype.raider" to ExternalCallAppOption("com.skype.raider", "Skype")
    )

    fun priorityPackagesForDestination(countryIso: String): List<String> {
        return when (countryIso.trim().uppercase()) {
            "CN" -> listOf(
                "com.tencent.mm",
                "com.tencent.mobileqq",
                "com.whatsapp",
                "com.whatsapp.w4b",
                "org.telegram.messenger",
                "org.telegram.messenger.web",
                "org.thoughtcrime.securesms",
                "com.viber.voip",
                "com.skype.raider",
                "com.google.android.apps.tachyon",
                "com.google.android.apps.meetings"
            )
            "JP", "TH", "TW" -> listOf(
                "jp.naver.line.android",
                "com.whatsapp",
                "com.whatsapp.w4b",
                "org.telegram.messenger",
                "org.telegram.messenger.web",
                "org.thoughtcrime.securesms",
                "com.viber.voip",
                "com.tencent.mm",
                "com.google.android.apps.tachyon",
                "com.google.android.apps.meetings",
                "com.skype.raider"
            )
            "KR" -> listOf(
                "com.kakao.talk",
                "jp.naver.line.android",
                "com.whatsapp",
                "org.telegram.messenger",
                "org.telegram.messenger.web",
                "org.thoughtcrime.securesms",
                "com.viber.voip",
                "com.tencent.mm",
                "com.google.android.apps.tachyon",
                "com.google.android.apps.meetings"
            )
            else -> listOf(
                "com.whatsapp",
                "com.whatsapp.w4b",
                "org.telegram.messenger",
                "org.telegram.messenger.web",
                "org.thoughtcrime.securesms",
                "com.viber.voip",
                "com.google.android.apps.tachyon",
                "com.google.android.apps.meetings",
                "com.tencent.mm",
                "com.tencent.mobileqq",
                "jp.naver.line.android",
                "com.kakao.talk",
                "com.skype.raider"
            )
        }
    }

    fun getInstalledAppsForDestination(
        context: Context,
        destinationCountryIso: String
    ): List<ExternalCallAppOption> {
        val pm = context.packageManager
        val seenLabels = HashSet<String>()
        val result = ArrayList<ExternalCallAppOption>()

        for (pkg in priorityPackagesForDestination(destinationCountryIso)) {
            val option = APP_CATALOG[pkg] ?: continue
            if (option.label in seenLabels) continue
            if (isPackageInstalled(pm, pkg)) {
                seenLabels.add(option.label)
                result.add(option)
            }
        }
        return result
    }

    fun launchAppForNumber(
        context: Context,
        option: ExternalCallAppOption,
        internationalDigits: String
    ): Boolean {
        val digits = internationalDigits.filter(Char::isDigit)

        // Try direct deep-link where the app supports opening a chat/call target by number.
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

        // Safe fallback: open the installed calling app directly (WeChat, QQ, LINE, KakaoTalk, Signal, Meet).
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

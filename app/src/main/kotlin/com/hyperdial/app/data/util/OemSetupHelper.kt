package com.hyperdial.app.data.util

import android.os.Build

enum class OemFamily(
    val chipLabel: String,
    val displayName: String,
    val skinName: String
) {
    XIAOMI("Xiaomi", "Xiaomi / Redmi / POCO", "HyperOS / MIUI"),
    VIVO("Vivo", "Vivo / iQOO", "Funtouch OS / OriginOS"),
    SAMSUNG("Samsung", "Samsung", "One UI"),
    MOTOROLA("Motorola", "Motorola", "Hello UI / My UX"),
    OPPO("OPPO", "OPPO", "ColorOS"),
    ONEPLUS("OnePlus", "OnePlus", "OxygenOS"),
    REALME("Realme", "Realme", "Realme UI"),
    PIXEL("Pixel", "Google Pixel", "Pixel UI"),
    NOTHING("Nothing", "Nothing / CMF", "Nothing OS"),
    HONOR("Honor", "Honor", "MagicOS"),
    HUAWEI("Huawei", "Huawei", "EMUI / HarmonyOS"),
    ASUS("Asus", "Asus / ROG", "ZenUI"),
    TRANSSION("Infinix/Tecno", "Infinix / Tecno / itel", "XOS / HiOS"),
    SONY("Sony", "Sony Xperia", "Xperia UI"),
    NOKIA("Nokia/HMD", "Nokia / HMD", "Android One / Stock"),
    OTHER("Other", "Other Android", "Android")
}

enum class OsTier(
    val chipLabel: String,
    val rangeLabel: String,
    val sampleSdkInt: Int
) {
    ANDROID_15_PLUS("Android 15+", "Android 15+", 35),
    ANDROID_13_14("Android 13–14", "Android 13–14", 34),
    ANDROID_10_12("Android 10–12", "Android 10–12", 31),
    ANDROID_8_9("Android 8–9", "Android 8–9", 28)
}

data class OemRestrictedGuide(
    val oem: OemFamily,
    val osTier: OsTier,
    val badgeTitle: String,
    val whereLabel: String,
    val steps: List<String>,
    val missingOptionTip: String,
    val showSecuritySettingsButton: Boolean = false
)

object OemSetupHelper {

    fun detectOem(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty()
    ): OemFamily {
        val combined = "$manufacturer $brand".lowercase()
        return when {
            combined.contains("xiaomi") ||
                combined.contains("redmi") ||
                combined.contains("poco") -> OemFamily.XIAOMI

            combined.contains("vivo") ||
                combined.contains("iqoo") -> OemFamily.VIVO

            combined.contains("samsung") -> OemFamily.SAMSUNG

            combined.contains("motorola") ||
                combined.contains("moto") ||
                combined.contains("lenovo") -> OemFamily.MOTOROLA

            combined.contains("oneplus") -> OemFamily.ONEPLUS

            combined.contains("realme") -> OemFamily.REALME

            combined.contains("oppo") -> OemFamily.OPPO

            combined.contains("google") ||
                combined.contains("pixel") -> OemFamily.PIXEL

            combined.contains("nothing") ||
                combined.contains("cmf") -> OemFamily.NOTHING

            combined.contains("honor") -> OemFamily.HONOR

            combined.contains("huawei") -> OemFamily.HUAWEI

            combined.contains("asus") -> OemFamily.ASUS

            combined.contains("infinix") ||
                combined.contains("tecno") ||
                combined.contains("itel") ||
                combined.contains("transsion") -> OemFamily.TRANSSION

            combined.contains("sony") -> OemFamily.SONY

            combined.contains("nokia") ||
                combined.contains("hmd") -> OemFamily.NOKIA

            else -> OemFamily.OTHER
        }
    }

    fun osTierForSdk(sdkInt: Int = Build.VERSION.SDK_INT): OsTier = when {
        sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> OsTier.ANDROID_15_PLUS
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> OsTier.ANDROID_13_14
        sdkInt >= Build.VERSION_CODES.Q -> OsTier.ANDROID_10_12
        else -> OsTier.ANDROID_8_9
    }

    fun androidVersionLabel(
        sdkInt: Int = Build.VERSION.SDK_INT,
        currentSdkInt: Int = Build.VERSION.SDK_INT
    ): String {
        if (sdkInt == currentSdkInt) {
            val release = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() }
            if (release != null) return "Android $release"
        }
        val mapped = when (sdkInt) {
            26 -> "8.0"
            27 -> "8.1"
            28 -> "9"
            29 -> "10"
            30 -> "11"
            31 -> "12"
            32 -> "12L"
            33 -> "13"
            34 -> "14"
            35 -> "15"
            36 -> "16"
            else -> null
        }
        return if (mapped != null) "Android $mapped" else "API $sdkInt"
    }

    fun isRestrictedDialerRolePossible(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM

    fun guideFor(
        oem: OemFamily,
        detectedOem: OemFamily = detectOem(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        osTier: OsTier = osTierForSdk(sdkInt)
    ): OemRestrictedGuide {
        val detectedTier = osTierForSdk(Build.VERSION.SDK_INT)
        val versionText = if (oem == detectedOem && osTier == detectedTier && sdkInt == Build.VERSION.SDK_INT) {
            androidVersionLabel(sdkInt)
        } else if (sdkInt != osTier.sampleSdkInt && osTier == osTierForSdk(sdkInt)) {
            androidVersionLabel(sdkInt)
        } else {
            osTier.rangeLabel
        }

        val badge = if (oem == detectedOem && osTier == detectedTier) {
            "Detected: ${oem.displayName} · $versionText"
        } else {
            "${oem.displayName} (${oem.skinName}) · $versionText"
        }

        val defaultAppsPath = defaultAppsPathFor(oem, osTier)
        val appInfoPath = appInfoPathFor(oem, osTier)
        val dialLabel = defaultDialLabelFor(oem)

        return when (osTier) {
            OsTier.ANDROID_15_PLUS -> OemRestrictedGuide(
                oem = oem,
                osTier = osTier,
                badgeTitle = badge,
                whereLabel = "${oem.skinName} · $defaultAppsPath",
                steps = listOf(
                    "Grant Phone, Contacts, Call Log, and Notifications permissions, then tap Set as Default Phone App and choose ChaOS Dialer.",
                    "If ${oem.chipLabel} shows \"App was denied access\", tap Close once so Android unlocks the restricted-settings option.",
                    "Tap App info below ($appInfoPath), open ${restrictedMenuLocationFor(oem)}, turn on Allow restricted settings, and verify your PIN, pattern, or fingerprint.",
                    "Return and tap Set as Default Phone App (or $defaultAppsPath → $dialLabel → ChaOS Dialer)."
                ),
                missingOptionTip = restrictedTipFor(oem),
                showSecuritySettingsButton = needsSecurityShortcut(oem, osTier)
            )

            OsTier.ANDROID_13_14 -> OemRestrictedGuide(
                oem = oem,
                osTier = osTier,
                badgeTitle = badge,
                whereLabel = "${oem.skinName} · $defaultAppsPath",
                steps = listOf(
                    "Tap Grant Permissions & Set Default to allow Phone, Contacts, Call Log, and Notification access.",
                    "Select ChaOS Dialer on the system Default Phone App prompt to route incoming and outgoing calls through ChaOS Dialer.",
                    "If the prompt doesn't open, tap Default apps below and choose $defaultAppsPath → $dialLabel → ChaOS Dialer.",
                    "If ${oem.skinName} blocks any permission as \"Restricted setting\", open App info ($appInfoPath) → ${restrictedMenuLocationFor(oem)} → Allow restricted settings."
                ),
                missingOptionTip = android1314TipFor(oem),
                showSecuritySettingsButton = needsSecurityShortcut(oem, osTier)
            )

            OsTier.ANDROID_10_12 -> OemRestrictedGuide(
                oem = oem,
                osTier = osTier,
                badgeTitle = badge,
                whereLabel = "${oem.skinName} · $defaultAppsPath",
                steps = listOf(
                    "Tap Grant Permissions & Set Default to allow Phone, Contacts, and Call Log permissions.",
                    "Choose ChaOS Dialer in the \"Set ChaOS Dialer as your default phone app?\" dialog.",
                    "If it wasn't saved, tap Default apps below and go to $defaultAppsPath → $dialLabel → ChaOS Dialer.",
                    backgroundStepFor(oem)
                ),
                missingOptionTip = backgroundTipFor(oem),
                showSecuritySettingsButton = needsSecurityShortcut(oem, osTier)
            )

            OsTier.ANDROID_8_9 -> OemRestrictedGuide(
                oem = oem,
                osTier = osTier,
                badgeTitle = badge,
                whereLabel = "${oem.skinName} · $defaultAppsPath",
                steps = listOf(
                    "Tap Grant Permissions & Set Default and accept the Phone, Contacts, and Call Log requests.",
                    "On Android 8–9, confirm ChaOS Dialer when prompted to replace the default Phone app.",
                    "Or open Default apps below → $defaultAppsPath → $dialLabel → ChaOS Dialer manually.",
                    backgroundStepFor(oem)
                ),
                missingOptionTip = "Older Android 8–9 builds don't use Restricted settings. If calls still open the stock dialer, clear defaults on your previous Phone app in Settings → Apps, then pick ChaOS Dialer again.",
                showSecuritySettingsButton = false
            )
        }
    }

    private fun defaultAppsPathFor(oem: OemFamily, osTier: OsTier): String = when (oem) {
        OemFamily.XIAOMI -> if (osTier == OsTier.ANDROID_8_9) {
            "Settings → Installed apps → ⋮ → Default apps"
        } else {
            "Settings → Apps → Manage apps → ⋮ → Other settings → Default apps"
        }
        OemFamily.VIVO -> "Settings → Apps → Default apps"
        OemFamily.SAMSUNG -> if (osTier == OsTier.ANDROID_8_9) {
            "Settings → Apps → ⋮ → Default apps"
        } else {
            "Settings → Apps → Choose default apps"
        }
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME -> if (osTier == OsTier.ANDROID_8_9) {
            "Settings → App management → Default app"
        } else {
            "Settings → Apps → Default apps"
        }
        OemFamily.HONOR, OemFamily.HUAWEI -> "Settings → Apps → Default apps"
        OemFamily.TRANSSION -> "Settings → App management → Default apps"
        else -> "Settings → Apps → Default apps"
    }

    private fun defaultDialLabelFor(oem: OemFamily): String = when (oem) {
        OemFamily.XIAOMI -> "Dial"
        OemFamily.SAMSUNG -> "Calling app"
        OemFamily.HUAWEI, OemFamily.HONOR -> "Phone"
        else -> "Phone app"
    }

    private fun appInfoPathFor(oem: OemFamily, osTier: OsTier): String = when (oem) {
        OemFamily.XIAOMI -> "Settings → Apps → Manage apps → ChaOS Dialer"
        OemFamily.SAMSUNG -> "Settings → Apps → ChaOS Dialer"
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME ->
            if (osTier == OsTier.ANDROID_8_9) "Settings → App management → ChaOS Dialer"
            else "Settings → Apps → App management → ChaOS Dialer"
        OemFamily.TRANSSION -> "Settings → App management → App list → ChaOS Dialer"
        OemFamily.VIVO -> "Settings → Apps → See all apps → ChaOS Dialer"
        OemFamily.MOTOROLA, OemFamily.PIXEL, OemFamily.NOTHING, OemFamily.SONY, OemFamily.NOKIA, OemFamily.ASUS ->
            "Settings → Apps → See all apps → ChaOS Dialer"
        OemFamily.HONOR, OemFamily.HUAWEI -> "Settings → Apps → Apps → ChaOS Dialer"
        OemFamily.OTHER -> "Settings → Apps → See all apps → ChaOS Dialer"
    }

    private fun restrictedMenuLocationFor(oem: OemFamily): String = when (oem) {
        OemFamily.XIAOMI -> "the bottom of App info or More (⋮)"
        OemFamily.VIVO -> "top-right ⋮ (or Permissions / Special app access)"
        OemFamily.SAMSUNG -> "top-right ⋮ (or scroll to the bottom)"
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME -> "top-right ⋮ in App management"
        OemFamily.HONOR, OemFamily.HUAWEI -> "top-right ⋮ or Permissions → Special access"
        else -> "the top-right ⋮ menu"
    }

    private fun needsSecurityShortcut(oem: OemFamily, osTier: OsTier): Boolean = when {
        oem == OemFamily.SAMSUNG && osTier != OsTier.ANDROID_10_12 && osTier != OsTier.ANDROID_8_9 -> true
        oem == OemFamily.VIVO && osTier == OsTier.ANDROID_15_PLUS -> true
        (oem == OemFamily.HONOR || oem == OemFamily.HUAWEI) && osTier == OsTier.ANDROID_15_PLUS -> true
        else -> false
    }

    private fun restrictedTipFor(oem: OemFamily): String = when (oem) {
        OemFamily.XIAOMI ->
            "Don't see \"Allow restricted settings\" on HyperOS? Open Recent apps and long-press ChaOS Dialer → App info to reveal it. If installed straight from Telegram/WhatsApp, save the APK to Downloads and reinstall using the built-in Files app, then trigger the popup once. For HyperIsland, allow Focus / Live notifications in Notification settings."

        OemFamily.VIVO ->
            "Option missing on Funtouch OS / OriginOS? Check iManager / Security settings, or save the APK to Downloads and reinstall it via the built-in Files app (not directly inside Telegram/WhatsApp), then trigger the popup once and reopen App info. On OriginOS 6 (Android 16+), enable Live Updates in App notifications for Origin Island call chips."

        OemFamily.SAMSUNG ->
            "Option missing on One UI 6/7/8? Tap Security below, open Auto Blocker, turn it Off temporarily while setting ChaOS Dialer as default, then turn it back On afterwards."

        OemFamily.MOTOROLA ->
            "Don't see the ⋮ menu on Motorola (Hello UI / My UX)? Save the APK to Downloads, uninstall, reinstall using Files by Google (not inside Telegram/WhatsApp), trigger the popup once, and recheck App info."

        OemFamily.OPPO ->
            "ColorOS often hides ⋮ when installed straight from a chat app. Save the APK to Downloads, reinstall via Files by Google, trigger the popup once, and recheck App management → ChaOS Dialer. For Live Alerts, enable Live Alerts / Live Updates under Settings → Notifications & quick settings."

        OemFamily.ONEPLUS ->
            "OxygenOS often hides ⋮ for chat-app installs. Save the APK to Downloads, reinstall via Files by Google (or a Play Store APK installer), trigger the popup once, and recheck App info. For Live Alerts, enable Live Alerts / Live Updates under Settings → Notifications & quick settings."

        OemFamily.REALME ->
            "Realme UI often hides ⋮ for APKs installed straight from Telegram/WhatsApp. Save the APK to Downloads, reinstall via Files by Google, trigger the popup once, and recheck App info. For Live Alerts, enable Live Alerts / Live Updates under Settings → Notifications & quick settings."

        OemFamily.PIXEL ->
            "No ⋮ menu in App info? Make sure you tapped Close on the popup once. If it still doesn't show, reinstall the saved APK from Files by Google instead of a chat app, then try again."

        OemFamily.NOTHING ->
            "On Nothing OS, tap Close on the popup once, then check App info → ⋮. If missing, reinstall the saved APK via Files by Google and retry."

        OemFamily.HONOR, OemFamily.HUAWEI ->
            "If MagicOS / EMUI hides \"Allow restricted settings\", check Security settings below, disable Pure Mode / Enhanced Protection temporarily if present, or reinstall the saved APK from the Files app."

        OemFamily.ASUS ->
            "On ZenUI, make sure you tapped Close on the popup once before checking App info → ⋮. Reinstall via Files by Google if the menu is still hidden."

        OemFamily.TRANSSION ->
            "On Infinix / Tecno / itel (XOS / HiOS), save the APK to Downloads, reinstall using the built-in File Manager or Files by Google, then check App info → ⋮."

        OemFamily.SONY, OemFamily.NOKIA ->
            "No ⋮ menu in App info? Tap Close on the popup once, or reinstall the saved APK from Files by Google and check App info again."

        OemFamily.OTHER ->
            "Option missing on your phone? Save the APK to Downloads, reinstall using your phone's Files app (not directly inside Telegram/WhatsApp), trigger the popup once, and recheck App info."
    }

    private fun android1314TipFor(oem: OemFamily): String = when (oem) {
        OemFamily.SAMSUNG ->
            "On One UI 5/6 (Android 13–14), if Auto Blocker or Restricted settings stops permissions, tap Security below or open App info → ⋮ → Allow restricted settings."

        OemFamily.VIVO ->
            "On Funtouch OS / OriginOS (Android 13–14), also enable Autostart and set Battery to Unrestricted for ChaOS Dialer so incoming calls always ring promptly."

        OemFamily.XIAOMI ->
            "On MIUI 14 / HyperOS (Android 13–14), enable Autostart, Display pop-up windows while running in background, and Lock ChaOS Dialer in Recents if calls are delayed."

        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME ->
            "On Android 13–14, enable Allow background activity and Display over other apps in App info so incoming call screens show immediately on lock screen."

        else ->
            "Android 13–14 normally allows setting the default Phone app directly. If you see a \"Restricted setting\" notice, reinstall from Files and check App info → ⋮."
    }

    private fun backgroundStepFor(oem: OemFamily): String = when (oem) {
        OemFamily.XIAOMI ->
            "Open App info → enable Autostart, Show on Lock screen, and set Battery saver to No restrictions so calls always wake the screen."
        OemFamily.VIVO ->
            "Open App info → enable Autostart / Background power consumption so incoming calls appear reliably even when idle."
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME ->
            "Open App info → Battery usage → enable Allow background activity and Auto-launch so calls aren't delayed."
        OemFamily.SAMSUNG ->
            "Open App info → Battery → choose Unrestricted so One UI doesn't put ChaOS Dialer to sleep."
        OemFamily.HONOR, OemFamily.HUAWEI ->
            "Open App info → Power usage details → App launch → switch to Manage manually and keep Auto-launch & Run in background on."
        OemFamily.TRANSSION ->
            "Open App info → Battery → allow Unrestricted / Auto-start so incoming calls show immediately."
        else ->
            "Open App info → Battery → set ChaOS Dialer to Unrestricted so Android never delays incoming calls."
    }

    private fun backgroundTipFor(oem: OemFamily): String = when (oem) {
        OemFamily.XIAOMI ->
            "On MIUI (Android 10–12), open Security → Permissions → Autostart and enable ChaOS Dialer, and also turn on \"Display pop-up windows while running in the background\"."
        OemFamily.VIVO ->
            "On Funtouch OS / OriginOS (Android 10–12), check iManager → App manager → Autostart manager and allow ChaOS Dialer."
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME ->
            "On Android 10–12, Restricted settings does not apply. If ChaOS Dialer stops ringing in background, lock it in Recent apps."
        OemFamily.SAMSUNG ->
            "On One UI (Android 10–12), add ChaOS Dialer to Never sleeping apps under Device care → Battery."
        else ->
            "Android 10–12 does not show the \"App was denied access\" Restricted settings block — just pick ChaOS Dialer under Default apps → Phone app."
    }
}

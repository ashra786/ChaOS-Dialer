package com.hyperdial.app.data.util

import android.os.Build

enum class OemFamily(val chipLabel: String, val displayName: String) {
    XIAOMI("Xiaomi", "Xiaomi / HyperOS"),
    SAMSUNG("Samsung", "Samsung One UI"),
    MOTOROLA("Motorola", "Motorola"),
    PIXEL("Pixel", "Google Pixel"),
    ONEPLUS_OPPO("OnePlus/OPPO", "OnePlus / OPPO / Realme"),
    VIVO("Vivo", "Vivo / iQOO"),
    OTHER("Other", "Other Android")
}

data class OemRestrictedGuide(
    val oem: OemFamily,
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

            combined.contains("samsung") -> OemFamily.SAMSUNG

            combined.contains("motorola") ||
                combined.contains("moto") -> OemFamily.MOTOROLA

            combined.contains("google") ||
                combined.contains("pixel") -> OemFamily.PIXEL

            combined.contains("oneplus") ||
                combined.contains("oppo") ||
                combined.contains("realme") -> OemFamily.ONEPLUS_OPPO

            combined.contains("vivo") ||
                combined.contains("iqoo") -> OemFamily.VIVO

            else -> OemFamily.OTHER
        }
    }

    fun androidVersionLabel(sdkInt: Int = Build.VERSION.SDK_INT): String {
        val release = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "API $sdkInt"
        return "Android $release"
    }

    fun isRestrictedDialerRolePossible(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM

    fun guideFor(
        oem: OemFamily,
        detectedOem: OemFamily = detectOem(),
        sdkInt: Int = Build.VERSION.SDK_INT
    ): OemRestrictedGuide {
        val version = androidVersionLabel(sdkInt)
        val badge = if (oem == detectedOem) {
            "Detected: ${oem.displayName} · $version"
        } else {
            "Steps for ${oem.displayName}"
        }

        return when (oem) {
            OemFamily.XIAOMI -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: Bottom of App info or More (⋮)",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once so HyperOS unlocks the toggle.",
                    "Tap App info below (or Settings → Apps → Manage apps → HyperDial).",
                    "Scroll all the way to the bottom — or tap More / ⋮ at top-right — and turn on Allow restricted settings.",
                    "Confirm with your PIN, pattern, or fingerprint, then return and tap Set as Default Phone App (or Default apps → Dial)."
                ),
                missingOptionTip = "Don't see \"Allow restricted settings\"? On some HyperOS builds, open Recent apps and long-press HyperDial → App info to reveal it. If installed straight from Telegram/WhatsApp, save the APK to Downloads and reinstall using the built-in Files app, then trigger the popup once."
            )

            OemFamily.SAMSUNG -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: App info (⋮) or Auto Blocker",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once.",
                    "Tap App info below (or Settings → Apps → HyperDial).",
                    "Tap ⋮ in the top-right corner (or scroll down) → Allow restricted settings, and verify your screen lock.",
                    "Return and tap Default apps → Calling app → HyperDial."
                ),
                missingOptionTip = "Option missing on One UI 6/7? Tap Security settings below, open Auto Blocker, turn it Off temporarily while setting HyperDial as default, then turn it back On afterwards.",
                showSecuritySettingsButton = true
            )

            OemFamily.MOTOROLA -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "First-time setup · Settings → Apps → Default apps",
                steps = listOf(
                    "Grant Phone, Contacts, and Call Log permissions, then tap Set as Default Phone App and select HyperDial.",
                    "If Motorola blocks it with \"App was denied access\", tap Close once to unlock the restricted-settings toggle.",
                    "Tap App info below (or Settings → Apps → See all apps → HyperDial), then tap the top-right ⋮ menu → Allow restricted settings and confirm your PIN/fingerprint.",
                    "Return here and tap Set as Default Phone App (or Default apps → Phone app → HyperDial)."
                ),
                missingOptionTip = "Don't see the ⋮ menu on Motorola (MyUX / Hello UI)? Save the APK to Downloads, uninstall, reinstall using the Files app (not straight inside Telegram/WhatsApp), trigger the popup once, and recheck App info."
            )

            OemFamily.PIXEL -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: Top-right ⋮ in App info",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once.",
                    "Tap App info below (or Settings → Apps → See all apps → HyperDial).",
                    "Tap ⋮ (top-right corner) → Allow restricted settings and confirm with fingerprint or PIN.",
                    "Return and tap Set as Default Phone App (or Default apps → Phone app → HyperDial)."
                ),
                missingOptionTip = "No ⋮ menu in App info? Make sure you tapped Close on the popup once. If it still doesn't show, reinstall the saved APK from Files by Google instead of a chat app, then try again."
            )

            OemFamily.ONEPLUS_OPPO -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: Top-right ⋮ in App management",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once.",
                    "Tap App info below (or Settings → Apps → App management → HyperDial).",
                    "Tap ⋮ in the top-right corner → Allow restricted settings and verify your screen lock.",
                    "Return and tap Default apps → Phone app → HyperDial."
                ),
                missingOptionTip = "OxygenOS / ColorOS often hides ⋮ when an APK is installed from Telegram or older built-in file managers. Uninstall, save the APK to Downloads, and reinstall it using Files by Google (or a Play Store APK installer), then trigger the popup once."
            )

            OemFamily.VIVO -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: App info (⋮) or Permissions",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once.",
                    "Tap App info below (or Settings → Apps → See all apps → HyperDial).",
                    "Tap ⋮ in the top-right corner — or look inside Permissions / Special app access — and choose Allow restricted settings.",
                    "Confirm your PIN/fingerprint, then tap Default apps → Phone app → HyperDial."
                ),
                missingOptionTip = "Option missing on FuntouchOS / OriginOS? Save the APK to Downloads and install it via the built-in Files app (not directly inside Telegram/WhatsApp), then trigger the popup once and reopen App info."
            )

            OemFamily.OTHER -> OemRestrictedGuide(
                oem = oem,
                badgeTitle = badge,
                whereLabel = "Location: App info (⋮ or bottom)",
                steps = listOf(
                    "Tap Close on the \"App was denied access\" popup once.",
                    "Tap App info below (or Settings → Apps → See all apps → HyperDial).",
                    "Check the top-right ⋮ menu or scroll to the bottom for Allow restricted settings and confirm your screen lock.",
                    "Return and tap Default apps → Phone app (or Calling app / Dial) → HyperDial."
                ),
                missingOptionTip = "Option missing on your phone? Reinstall the saved APK using your phone's Files app (instead of directly inside Telegram/WhatsApp), trigger the popup once, and recheck App info."
            )
        }
    }
}

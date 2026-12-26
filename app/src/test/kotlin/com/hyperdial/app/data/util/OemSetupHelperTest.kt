package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemSetupHelperTest {

    @Test
    fun detectsAllMajorAndroidManufacturers() {
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("Xiaomi", "Xiaomi"))
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("Xiaomi", "Redmi"))
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("POCO", "POCO"))
        assertEquals(OemFamily.VIVO, OemSetupHelper.detectOem("vivo", "vivo"))
        assertEquals(OemFamily.VIVO, OemSetupHelper.detectOem("iQOO", "vivo"))
        assertEquals(OemFamily.SAMSUNG, OemSetupHelper.detectOem("samsung", "samsung"))
        assertEquals(OemFamily.MOTOROLA, OemSetupHelper.detectOem("motorola", "motorola"))
        assertEquals(OemFamily.OPPO, OemSetupHelper.detectOem("OPPO", "OPPO"))
        assertEquals(OemFamily.ONEPLUS, OemSetupHelper.detectOem("OnePlus", "OnePlus"))
        assertEquals(OemFamily.REALME, OemSetupHelper.detectOem("realme", "realme"))
        assertEquals(OemFamily.PIXEL, OemSetupHelper.detectOem("Google", "google"))
        assertEquals(OemFamily.NOTHING, OemSetupHelper.detectOem("Nothing", "Nothing"))
        assertEquals(OemFamily.HONOR, OemSetupHelper.detectOem("HONOR", "HONOR"))
        assertEquals(OemFamily.HUAWEI, OemSetupHelper.detectOem("HUAWEI", "HUAWEI"))
        assertEquals(OemFamily.ASUS, OemSetupHelper.detectOem("asus", "asus"))
        assertEquals(OemFamily.TRANSSION, OemSetupHelper.detectOem("INFINIX MOBILITY LIMITED", "Infinix"))
        assertEquals(OemFamily.TRANSSION, OemSetupHelper.detectOem("TECNO", "TECNO"))
        assertEquals(OemFamily.SONY, OemSetupHelper.detectOem("Sony", "Sony"))
        assertEquals(OemFamily.NOKIA, OemSetupHelper.detectOem("HMD Global", "Nokia"))
        assertEquals(OemFamily.OTHER, OemSetupHelper.detectOem("Fairphone", "Fairphone"))
    }

    @Test
    fun mapsSdkVersionsToCorrectOsTiersAndLabels() {
        assertEquals(OsTier.ANDROID_15_PLUS, OemSetupHelper.osTierForSdk(36))
        assertEquals(OsTier.ANDROID_15_PLUS, OemSetupHelper.osTierForSdk(35))
        assertEquals(OsTier.ANDROID_13_14, OemSetupHelper.osTierForSdk(34))
        assertEquals(OsTier.ANDROID_13_14, OemSetupHelper.osTierForSdk(33))
        assertEquals(OsTier.ANDROID_10_12, OemSetupHelper.osTierForSdk(31))
        assertEquals(OsTier.ANDROID_10_12, OemSetupHelper.osTierForSdk(29))
        assertEquals(OsTier.ANDROID_8_9, OemSetupHelper.osTierForSdk(28))
        assertEquals(OsTier.ANDROID_8_9, OemSetupHelper.osTierForSdk(26))

        assertEquals("Android 15", OemSetupHelper.androidVersionLabel(sdkInt = 35, currentSdkInt = 28))
        assertEquals("Android 12", OemSetupHelper.androidVersionLabel(sdkInt = 31, currentSdkInt = 35))
        assertEquals("Android 9", OemSetupHelper.androidVersionLabel(sdkInt = 28, currentSdkInt = 35))
    }

    @Test
    fun vivoGuideAdaptsAcrossAndroidOsVersions() {
        val vivo15 = OemSetupHelper.guideFor(OemFamily.VIVO, OemFamily.VIVO, sdkInt = 35, osTier = OsTier.ANDROID_15_PLUS)
        val vivo12 = OemSetupHelper.guideFor(OemFamily.VIVO, OemFamily.VIVO, sdkInt = 31, osTier = OsTier.ANDROID_10_12)
        val vivo9 = OemSetupHelper.guideFor(OemFamily.VIVO, OemFamily.VIVO, sdkInt = 28, osTier = OsTier.ANDROID_8_9)

        assertTrue(vivo15.whereLabel.contains("Funtouch OS / OriginOS"))
        assertTrue(vivo15.steps.any { it.contains("Allow restricted settings") })
        assertTrue(vivo15.showSecuritySettingsButton)

        assertFalse(vivo12.steps.any { it.contains("Allow restricted settings") })
        assertTrue(vivo12.missingOptionTip.contains("iManager"))
        assertFalse(vivo12.showSecuritySettingsButton)

        assertTrue(vivo9.steps.any { it.contains("Android 8–9") })
        assertNotEquals(vivo15.steps, vivo12.steps)
        assertNotEquals(vivo12.steps, vivo9.steps)
    }

    @Test
    fun samsungGuideIncludesAutoBlockerAndSecurityButton() {
        val guide = OemSetupHelper.guideFor(OemFamily.SAMSUNG, OemFamily.SAMSUNG, sdkInt = 35, osTier = OsTier.ANDROID_15_PLUS)
        assertTrue(guide.showSecuritySettingsButton)
        assertTrue(guide.missingOptionTip.contains("Auto Blocker"))
        assertTrue(guide.badgeTitle.contains("Samsung"))
    }

    @Test
    fun everyOemAndOsCombinationHasCompleteStepsAndTip() {
        OemFamily.entries.forEach { family ->
            OsTier.entries.forEach { tier ->
                val guide = OemSetupHelper.guideFor(
                    oem = family,
                    detectedOem = OemFamily.XIAOMI,
                    sdkInt = tier.sampleSdkInt,
                    osTier = tier
                )
                assertTrue("Expected non-blank badge for $family/$tier", guide.badgeTitle.isNotBlank())
                assertTrue("Expected non-blank whereLabel for $family/$tier", guide.whereLabel.isNotBlank())
                assertTrue("Expected >= 4 steps for $family/$tier", guide.steps.size >= 4)
                assertTrue("Expected missingOptionTip for $family/$tier", guide.missingOptionTip.isNotBlank())
            }
        }
    }
}

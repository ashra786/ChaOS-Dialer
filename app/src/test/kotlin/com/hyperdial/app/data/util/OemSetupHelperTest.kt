package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemSetupHelperTest {

    @Test
    fun detectsAllMajorAndroidManufacturers() {
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("Xiaomi", "Xiaomi"))
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("Xiaomi", "Redmi"))
        assertEquals(OemFamily.XIAOMI, OemSetupHelper.detectOem("POCO", "POCO"))
        assertEquals(OemFamily.SAMSUNG, OemSetupHelper.detectOem("samsung", "samsung"))
        assertEquals(OemFamily.MOTOROLA, OemSetupHelper.detectOem("motorola", "motorola"))
        assertEquals(OemFamily.PIXEL, OemSetupHelper.detectOem("Google", "google"))
        assertEquals(OemFamily.ONEPLUS_OPPO, OemSetupHelper.detectOem("OnePlus", "OnePlus"))
        assertEquals(OemFamily.ONEPLUS_OPPO, OemSetupHelper.detectOem("OPPO", "OPPO"))
        assertEquals(OemFamily.ONEPLUS_OPPO, OemSetupHelper.detectOem("realme", "realme"))
        assertEquals(OemFamily.VIVO, OemSetupHelper.detectOem("vivo", "vivo"))
        assertEquals(OemFamily.VIVO, OemSetupHelper.detectOem("iQOO", "vivo"))
        assertEquals(OemFamily.OTHER, OemSetupHelper.detectOem("Nothing", "Nothing"))
    }

    @Test
    fun samsungGuideIncludesAutoBlockerAndSecurityButton() {
        val guide = OemSetupHelper.guideFor(OemFamily.SAMSUNG, OemFamily.SAMSUNG, sdkInt = 35)
        assertTrue(guide.showSecuritySettingsButton)
        assertTrue(guide.missingOptionTip.contains("Auto Blocker"))
        assertTrue(guide.badgeTitle.contains("Detected: Samsung"))
    }

    @Test
    fun motorolaGuideCoversFirstTimeSetupAndRestrictedSettings() {
        val guide = OemSetupHelper.guideFor(OemFamily.MOTOROLA, OemFamily.MOTOROLA, sdkInt = 35)
        assertTrue(guide.badgeTitle.contains("Detected: Motorola"))
        assertTrue(guide.whereLabel.contains("First-time setup"))
        assertTrue(guide.steps.any { it.contains("Allow restricted settings") })
    }

    @Test
    fun everyOemGuideHasOrderedStepsAndMissingOptionTip() {
        OemFamily.entries.forEach { family ->
            val guide = OemSetupHelper.guideFor(family, OemFamily.MOTOROLA, sdkInt = 35)
            assertTrue("Expected steps for $family", guide.steps.size >= 4)
            assertTrue("Expected missingOptionTip for $family", guide.missingOptionTip.isNotBlank())
        }
    }
}

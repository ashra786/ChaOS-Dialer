package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamDetectorTest {

    @Test
    fun savedContactsAreNeverFlaggedEvenIfReportedOrTelemarketing() {
        val result = SpamDetector.evaluate(
            rawNumber = "1408881234",
            isSavedContact = true,
            userReportedSpamSet = setOf("1408881234"),
            recentMissedCount24h = 5,
            verificationFailed = true
        )
        assertFalse(result.isSpam)
    }

    @Test
    fun userReportedSpamIsFlaggedWithPriority() {
        val normalized = PhoneNumberHelper.normalizeForGrouping("+91 98765 43210", "IN")
        val result = SpamDetector.evaluate(
            rawNumber = "9876543210",
            isSavedContact = false,
            userReportedSpamSet = setOf(normalized),
            countryIso = "IN"
        )
        assertTrue(result.isSpam)
        assertTrue(result.isUserReported)
        assertEquals("Reported as spam", result.reason)
    }

    @Test
    fun trai140TelemarketingSeriesIsScopedToIndia() {
        val inResult = SpamDetector.evaluate("+911408881234", isSavedContact = false, countryIso = "IN")
        assertTrue(inResult.isSpam)
        assertTrue(inResult.reason.orEmpty().contains("140"))

        val localIn = SpamDetector.evaluate("1408881234", isSavedContact = false, countryIso = "IN")
        assertTrue(localIn.isSpam)

        // Same local digits in another country (e.g. Germany) must NOT false-positive as Indian TRAI 140
        val foreignResult = SpamDetector.evaluate("1408881234", isSavedContact = false, countryIso = "DE")
        assertFalse(foreignResult.isSpam)
    }

    @Test
    fun spoofedAndRepeatedDigitNumbersAreFlagged() {
        assertTrue(SpamDetector.evaluate("9999999999", isSavedContact = false).isSpam)
        assertTrue(SpamDetector.evaluate("91234567890", isSavedContact = false).isSpam)
        assertTrue(SpamDetector.evaluate("9811111111", isSavedContact = false).isSpam)
    }

    @Test
    fun tollFreeAndShortServiceCodesAreSafe() {
        assertFalse(SpamDetector.evaluate("112", isSavedContact = false, recentMissedCount24h = 5).isSpam)
        assertFalse(SpamDetector.evaluate("911", isSavedContact = false, verificationFailed = true, countryIso = "US").isSpam)
        assertFalse(SpamDetector.evaluate("000", isSavedContact = false, verificationFailed = true, countryIso = "AU").isSpam)
        assertFalse(SpamDetector.evaluate("1909", isSavedContact = false, verificationFailed = true).isSpam)
        assertFalse(SpamDetector.evaluate("18001112222", isSavedContact = false, countryIso = "IN").isSpam)
        assertFalse(SpamDetector.evaluate("18602667777", isSavedContact = false, countryIso = "IN").isSpam)
        assertFalse(SpamDetector.evaluate("+18005555555", isSavedContact = false, countryIso = "US").isSpam)
        assertFalse(SpamDetector.evaluate("08001111111", isSavedContact = false, countryIso = "GB").isSpam)
    }

    @Test
    fun telecomVerificationFailureAndRepeatedMissedCallsAreFlagged() {
        val unverified = SpamDetector.evaluate("9876501234", isSavedContact = false, verificationFailed = true)
        assertTrue(unverified.isSpam)

        val missedSpam = SpamDetector.evaluate("9876501234", isSavedContact = false, recentMissedCount24h = 3)
        assertTrue(missedSpam.isSpam)

        val normalMissed = SpamDetector.evaluate("9876501234", isSavedContact = false, recentMissedCount24h = 2)
        assertFalse(normalMissed.isSpam)
    }

    @Test
    fun cleanCarrierCallerNameStripsPlaceholdersAndAcceptsRealNames() {
        assertNull(SpamDetector.cleanCarrierCallerName(null))
        assertNull(SpamDetector.cleanCarrierCallerName(" "))
        assertNull(SpamDetector.cleanCarrierCallerName("Unknown"))
        assertNull(SpamDetector.cleanCarrierCallerName("Private Number"))
        assertNull(SpamDetector.cleanCarrierCallerName("RESTRICTED"))
        assertNull(SpamDetector.cleanCarrierCallerName("Anonymous"))
        assertEquals("Asha Telecom", SpamDetector.cleanCarrierCallerName("  Asha Telecom  "))
    }

    @Test
    fun detectsWangiriPremiumAlternatingAndBurstPatterns() {
        val wangiri = SpamDetector.evaluate("+88112345678", isSavedContact = false, countryIso = "IN")
        assertTrue(wangiri.isSpam)
        assertTrue(wangiri.riskScore >= 50)

        val bulk1600 = SpamDetector.evaluate("+911600123456", isSavedContact = false, countryIso = "IN")
        assertTrue(bulk1600.isSpam)
        assertEquals(SpamRiskLevel.HIGH, bulk1600.riskLevel)

        val us900 = SpamDetector.evaluate("+19005551234", isSavedContact = false, countryIso = "US")
        assertTrue(us900.isSpam)

        val burstOneRing = SpamDetector.evaluate(
            "9876501234",
            isSavedContact = false,
            recentMissedCount24h = 2,
            recentShortRingCount24h = 2
        )
        assertTrue(burstOneRing.isSpam)
    }
}

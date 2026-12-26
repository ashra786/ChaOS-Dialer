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
        val normalized = PhoneNumberHelper.normalizeForGrouping("+91 98765 43210")
        val result = SpamDetector.evaluate(
            rawNumber = "9876543210",
            isSavedContact = false,
            userReportedSpamSet = setOf(normalized)
        )
        assertTrue(result.isSpam)
        assertTrue(result.isUserReported)
        assertEquals("Reported as spam", result.reason)
    }

    @Test
    fun trai140TelemarketingSeriesIsFlagged() {
        val result = SpamDetector.evaluate("+911408881234", isSavedContact = false)
        assertTrue(result.isSpam)
        assertTrue(result.reason.orEmpty().contains("140"))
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
        assertFalse(SpamDetector.evaluate("1909", isSavedContact = false, verificationFailed = true).isSpam)
        assertFalse(SpamDetector.evaluate("18001112222", isSavedContact = false).isSpam)
        assertFalse(SpamDetector.evaluate("18602667777", isSavedContact = false).isSpam)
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
}

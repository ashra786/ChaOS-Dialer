package com.hyperdial.app

import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.T9MatchReason
import com.hyperdial.app.data.util.PhoneNumberHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberHelperTest {

    @Test
    fun normalizeForGrouping_matchesAcrossCountryCodeAndLeadingZero() {
        val withCountry = PhoneNumberHelper.normalizeForGrouping("+91 98765 43210")
        val withZero = PhoneNumberHelper.normalizeForGrouping("09876543210")
        val plain = PhoneNumberHelper.normalizeForGrouping("98765-43210")

        assertEquals("9876543210", withCountry)
        assertEquals(withCountry, withZero)
        assertEquals(withCountry, plain)
        assertTrue(PhoneNumberHelper.isSamePhoneNumber("+91 98765 43210", "09876543210"))
    }

    @Test
    fun normalizeForGrouping_preservesShortCodesAndEmergency() {
        assertEquals("112", PhoneNumberHelper.normalizeForGrouping("112"))
        assertEquals("198", PhoneNumberHelper.normalizeForGrouping("198"))
        assertFalse(PhoneNumberHelper.isSamePhoneNumber("112", "198"))
    }

    @Test
    fun textToT9Digits_mapsStandardLettersAccurately() {
        assertEquals("22233344455566677778889999", PhoneNumberHelper.textToT9Digits("ABCDEFGHIJKLMNOPQRSTUVWXYZ"))
        assertEquals("72485", PhoneNumberHelper.textToT9Digits("Rahul"))
    }

    @Test
    fun findT9Matches_findsByNameDigitsAndInitials() {
        val contacts = listOf(
            ContactSummary(1L, "k1", "Rahul Sharma", null, true, listOf("+91 98765 43210"), "+91 98765 43210", "R"),
            ContactSummary(2L, "k2", "Ananya Rao", null, false, listOf("+91 91234 56789"), "+91 91234 56789", "A"),
            ContactSummary(3L, "k3", "Vikram Patel", null, false, listOf("+91 99887 76655"), "+91 99887 76655", "V")
        )

        val nameMatch = PhoneNumberHelper.findT9Matches(contacts, "72485")
        assertEquals(1, nameMatch.size)
        assertEquals("Rahul Sharma", nameMatch.first().contact.displayName)
        assertEquals(T9MatchReason.NAME_T9, nameMatch.first().matchedReason)

        val initialsMatch = PhoneNumberHelper.findT9Matches(contacts, "77") // R=7, S=7
        assertTrue(initialsMatch.any { it.contact.displayName == "Rahul Sharma" && it.matchedReason == T9MatchReason.INITIALS })

        val digitMatch = PhoneNumberHelper.findT9Matches(contacts, "56789")
        assertEquals("Ananya Rao", digitMatch.first().contact.displayName)
        assertEquals(T9MatchReason.NUMBER_CONTAINS, digitMatch.first().matchedReason)
    }

    @Test
    fun formatDurationAndTimer_formatsExpectedStrings() {
        assertEquals("58 sec", PhoneNumberHelper.formatDurationVerbose(58))
        assertEquals("9m 33s", PhoneNumberHelper.formatDurationVerbose(573))
        assertEquals("1h 2m 3s", PhoneNumberHelper.formatDurationVerbose(3723))
        assertEquals("00:58", PhoneNumberHelper.formatCallTimer(58))
        assertEquals("09:33", PhoneNumberHelper.formatCallTimer(573))
        assertEquals("1:02:03", PhoneNumberHelper.formatCallTimer(3723))
    }
}

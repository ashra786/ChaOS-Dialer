package com.hyperdial.app

import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.T9MatchReason
import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PhoneNumberHelperTest {

    @Test
    fun normalizeForGrouping_matchesWorldwideFormatsAcrossCountries() {
        // India (+91, 10-digit, trunk 0)
        assertEquals("919876543210", PhoneNumberHelper.normalizeForGrouping("+91 98765 43210", "IN"))
        assertEquals("919876543210", PhoneNumberHelper.normalizeForGrouping("09876543210", "IN"))
        assertEquals("919876543210", PhoneNumberHelper.normalizeForGrouping("98765-43210", "IN"))
        assertEquals("919876543210", PhoneNumberHelper.normalizeForGrouping("00919876543210", "IN"))
        assertTrue(PhoneNumberHelper.isSamePhoneNumber("+91 98765 43210", "09876543210", "IN"))

        // US / Canada (+1, 10-digit, trunk 1, IDD 011)
        assertEquals("14155550199", PhoneNumberHelper.normalizeForGrouping("+1 (415) 555-0199", "US"))
        assertEquals("14155550199", PhoneNumberHelper.normalizeForGrouping("1-415-555-0199", "US"))
        assertEquals("14155550199", PhoneNumberHelper.normalizeForGrouping("4155550199", "US"))

        // Singapore (+65, 8-digit, no trunk prefix)
        assertEquals("6581234567", PhoneNumberHelper.normalizeForGrouping("+65 8123 4567", "SG"))
        assertEquals("6581234567", PhoneNumberHelper.normalizeForGrouping("81234567", "SG"))
        assertTrue(PhoneNumberHelper.isSamePhoneNumber("+65 8123 4567", "8123 4567", "SG"))

        // UAE (+971, 9-digit, trunk 0)
        assertEquals("971501234567", PhoneNumberHelper.normalizeForGrouping("+971 50 123 4567", "AE"))
        assertEquals("971501234567", PhoneNumberHelper.normalizeForGrouping("050 123 4567", "AE"))

        // UK (+44, 10-digit, trunk 0)
        assertEquals("447911123456", PhoneNumberHelper.normalizeForGrouping("+44 7911 123456", "GB"))
        assertEquals("447911123456", PhoneNumberHelper.normalizeForGrouping("07911 123456", "GB"))

        // Germany (+49, 11-digit, trunk 0)
        assertEquals("4915123456789", PhoneNumberHelper.normalizeForGrouping("+49 151 23456789", "DE"))
        assertEquals("4915123456789", PhoneNumberHelper.normalizeForGrouping("0151 23456789", "DE"))

        // China (+86, 11-digit — must NOT truncate to 10 digits!)
        val cn1 = PhoneNumberHelper.normalizeForGrouping("+86 138 0013 8000", "CN")
        val cn2 = PhoneNumberHelper.normalizeForGrouping("13800138000", "CN")
        val cnOther = PhoneNumberHelper.normalizeForGrouping("+86 158 0013 8000", "CN")
        assertEquals("8613800138000", cn1)
        assertEquals(cn1, cn2)
        assertNotEquals(cn1, cnOther)

        // Russia (+7, trunk 8)
        assertEquals("79123456789", PhoneNumberHelper.normalizeForGrouping("+7 912 345 67 89", "RU"))
        assertEquals("79123456789", PhoneNumberHelper.normalizeForGrouping("8 912 345 67 89", "RU"))

        // Cross-country numbers with identical subscriber digits MUST NOT collide!
        assertFalse(PhoneNumberHelper.isSamePhoneNumber("+1 9876543210", "+91 9876543210", "US"))
        assertEquals("0019876543210".let { CountryDialingHelper.toInternationalDigits(it, "KR") }, "9876543210")
    }

    @Test
    fun normalizeForGrouping_preservesShortCodesAndEmergency() {
        assertEquals("112", PhoneNumberHelper.normalizeForGrouping("112", "DE"))
        assertEquals("911", PhoneNumberHelper.normalizeForGrouping("911", "US"))
        assertEquals("000", PhoneNumberHelper.normalizeForGrouping("000", "AU"))
        assertEquals("198", PhoneNumberHelper.normalizeForGrouping("198", "IN"))
        assertFalse(PhoneNumberHelper.isSamePhoneNumber("112", "198", "IN"))
    }

    @Test
    fun formatRecentsTimestamp_respects12And24HourSettings() {
        val now = 1_700_000_000_000L
        val t24 = PhoneNumberHelper.formatRecentsTimestamp(now, nowMs = now, is24Hour = true, locale = Locale.UK)
        val t12 = PhoneNumberHelper.formatRecentsTimestamp(now, nowMs = now, is24Hour = false, locale = Locale.US)
        assertTrue("Expected 24h HH:mm format, got $t24", t24.matches(Regex("\\d{2}:\\d{2}")))
        assertTrue("Expected 12h AM/PM format, got $t12", t12.contains("AM", ignoreCase = true) || t12.contains("PM", ignoreCase = true))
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

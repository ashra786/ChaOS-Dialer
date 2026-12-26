package com.hyperdial.app.telecom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallBlocklistEvaluatorTest {

    @Test
    fun emergencyNumbersAndExceptionsAreNeverBlocked() {
        val rules = BlocklistRules(
            blockAllCalls = true,
            blockStrangers = true,
            blockBlankNumbers = true,
            exceptionPatterns = setOf("9876543210", "080")
        )
        assertNull(CallBlocklistEvaluator.evaluate("112", isEmergency = false, rules = rules, countryIso = "DE"))
        assertNull(CallBlocklistEvaluator.evaluate("000", isEmergency = false, rules = rules, countryIso = "AU"))
        assertNull(CallBlocklistEvaluator.evaluate("119", isEmergency = false, rules = rules, countryIso = "JP"))
        assertNull(CallBlocklistEvaluator.evaluate("+919876543210", isSavedContact = false, rules = rules, countryIso = "IN"))
        assertNull(CallBlocklistEvaluator.evaluate("08044556677", isSavedContact = false, rules = rules, countryIso = "IN"))
        assertNull(CallBlocklistEvaluator.evaluate("9990001111", isEmergency = true, rules = rules, countryIso = "IN"))
    }

    @Test
    fun blockAllBlocksSavedAndUnsavedExceptExceptions() {
        val rules = BlocklistRules(blockAllCalls = true)
        assertEquals(
            BlockReason.BLOCK_ALL,
            CallBlocklistEvaluator.evaluate("9123456789", isSavedContact = true, rules = rules)
        )
    }

    @Test
    fun blockStrangersAllowsSavedContactsOnly() {
        val rules = BlocklistRules(blockStrangers = true)
        assertNull(CallBlocklistEvaluator.evaluate("9123456789", isSavedContact = true, rules = rules))
        assertEquals(
            BlockReason.STRANGER,
            CallBlocklistEvaluator.evaluate("9123456789", isSavedContact = false, rules = rules)
        )
    }

    @Test
    fun blankAndForwardedRulesMatchWhenStrangerMasterIsOff() {
        val rules = BlocklistRules(blockBlankNumbers = true, blockForwardedCalls = true)
        assertEquals(
            BlockReason.BLANK_NUMBER,
            CallBlocklistEvaluator.evaluate("", isNumberPrivateOrHidden = true, rules = rules)
        )
        assertEquals(
            BlockReason.FORWARDED_CALL,
            CallBlocklistEvaluator.evaluate("9123456789", isForwarded = true, rules = rules)
        )
        assertNull(CallBlocklistEvaluator.evaluate("9123456789", isForwarded = false, rules = rules))
    }

    @Test
    fun blockedPrefixPatternMatchesNumbersAndCountryCodesWorldwide() {
        val rules = BlocklistRules(blockedPatterns = setOf("140", "+919876543210", "020", "+1415"))
        assertEquals(
            BlockReason.BLOCKED_PATTERN,
            CallBlocklistEvaluator.evaluate("+911408881234", rules = rules, countryIso = "IN")
        )
        assertEquals(
            BlockReason.BLOCKED_PATTERN,
            CallBlocklistEvaluator.evaluate("9876543210", rules = rules, countryIso = "IN")
        )
        assertEquals(
            BlockReason.BLOCKED_PATTERN,
            CallBlocklistEvaluator.evaluate("+442079460958", rules = rules, countryIso = "GB")
        )
        assertEquals(
            BlockReason.BLOCKED_PATTERN,
            CallBlocklistEvaluator.evaluate("4155550199", rules = rules, countryIso = "US")
        )
        assertNull(CallBlocklistEvaluator.evaluate("9876500001", rules = rules, countryIso = "IN"))
    }
}

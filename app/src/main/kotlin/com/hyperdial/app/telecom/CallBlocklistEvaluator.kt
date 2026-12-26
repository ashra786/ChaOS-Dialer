package com.hyperdial.app.telecom

import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.PhoneNumberHelper

enum class BlockReason {
    BLOCK_ALL,
    BLANK_NUMBER,
    FORWARDED_CALL,
    STRANGER,
    BLOCKED_PATTERN
}

data class BlocklistRules(
    val blockAllCalls: Boolean = false,
    val blockStrangers: Boolean = false,
    val blockForwardedCalls: Boolean = false,
    val blockBlankNumbers: Boolean = false,
    val blockedPatterns: Set<String> = emptySet(),
    val exceptionPatterns: Set<String> = emptySet()
)

/**
 * Pure, unit-testable worldwide incoming call blocklist evaluator matching HyperOS Call blocklist settings.
 * Always spares worldwide emergency calls and user-configured exception numbers/prefixes.
 */
object CallBlocklistEvaluator {

    fun matchesPattern(
        rawNumber: String,
        pattern: String,
        countryIso: String = PhoneNumberHelper.defaultCountryIso
    ): Boolean {
        val cleanPattern = pattern.filter { it.isDigit() || it == '+' }
        if (cleanPattern.isEmpty()) return false
        val cleanNumber = rawNumber.filter { it.isDigit() || it == '+' }
        if (cleanNumber.isEmpty()) return false

        val pDigits = cleanPattern.filter { it.isDigit() }
        val nDigits = cleanNumber.filter { it.isDigit() }
        if (pDigits.isEmpty() || nDigits.isEmpty()) return false

        // Exact canonical international match (handles E.164, IDD, and trunk prefixes in 200+ countries)
        val canonicalNumber = PhoneNumberHelper.normalizeForGrouping(cleanNumber, countryIso)
        val canonicalPattern = PhoneNumberHelper.normalizeForGrouping(cleanPattern, countryIso)
        if (canonicalNumber == canonicalPattern) {
            return true
        }
        // Explicit international prefix match (e.g. +4420 matches 020... on GB, +1415 matches 415... on US)
        if (cleanPattern.startsWith("+")) {
            return canonicalNumber.startsWith(pDigits)
        }
        // Raw leading digits prefix match (e.g. 140, 080, 020, 415)
        if (nDigits.startsWith(pDigits)) return true

        // Country-aware national prefix match (strips device/caller calling code & domestic trunk prefix)
        val (_, callerNational) = CountryDialingHelper.splitCallingCode(cleanNumber, countryIso)
        val trunk = CountryDialingHelper.trunkPrefixForIso(countryIso)
        val patternWithoutTrunk = if (trunk.isNotEmpty() && pDigits.startsWith(trunk) && pDigits.length > trunk.length) {
            pDigits.substring(trunk.length)
        } else {
            pDigits.trimStart('0')
        }
        val localNumber = CountryDialingHelper.stripCountryAndTrunkPrefix(cleanNumber, countryIso)
        return patternWithoutTrunk.isNotEmpty() &&
            (callerNational.startsWith(patternWithoutTrunk) || localNumber.startsWith(patternWithoutTrunk))
    }

    fun evaluate(
        rawNumber: String,
        isEmergency: Boolean = false,
        isNumberPrivateOrHidden: Boolean = false,
        isForwarded: Boolean = false,
        isSavedContact: Boolean = false,
        rules: BlocklistRules,
        countryIso: String = PhoneNumberHelper.defaultCountryIso
    ): BlockReason? {
        val digits = rawNumber.filter { it.isDigit() }
        if (isEmergency || digits in CountryDialingHelper.EMERGENCY_NUMBERS) return null

        // Exceptions always override every block rule (except explicit emergency guard above)
        if (digits.isNotEmpty() && rules.exceptionPatterns.any { matchesPattern(rawNumber, it, countryIso) }) {
            return null
        }

        if (rules.blockAllCalls) return BlockReason.BLOCK_ALL

        if (rules.blockStrangers) {
            if (!isSavedContact) return BlockReason.STRANGER
            return null
        }

        if (rules.blockBlankNumbers && (isNumberPrivateOrHidden || digits.isEmpty())) {
            return BlockReason.BLANK_NUMBER
        }

        if (rules.blockForwardedCalls && isForwarded) {
            return BlockReason.FORWARDED_CALL
        }

        if (digits.isNotEmpty() && rules.blockedPatterns.any { matchesPattern(rawNumber, it, countryIso) }) {
            return BlockReason.BLOCKED_PATTERN
        }

        return null
    }
}

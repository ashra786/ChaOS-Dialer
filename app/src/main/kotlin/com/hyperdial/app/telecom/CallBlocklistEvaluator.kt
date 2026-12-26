package com.hyperdial.app.telecom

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
 * Pure, unit-testable incoming call blocklist evaluator matching HyperOS Call blocklist settings.
 * Always spares emergency calls and user-configured exception numbers/prefixes.
 */
object CallBlocklistEvaluator {

    private val EMERGENCY_NUMBERS = setOf("112", "911", "999", "100", "101", "102", "108", "181", "1098")

    fun matchesPattern(rawNumber: String, pattern: String): Boolean {
        val cleanPattern = pattern.filter { it.isDigit() || it == '+' }
        if (cleanPattern.isEmpty()) return false
        val cleanNumber = rawNumber.filter { it.isDigit() || it == '+' }
        if (cleanNumber.isEmpty()) return false

        val pDigits = cleanPattern.filter { it.isDigit() }
        val nDigits = cleanNumber.filter { it.isDigit() }
        if (pDigits.isEmpty() || nDigits.isEmpty()) return false

        // Exact normalized match (handles +91 vs 0 vs 10-digit formats)
        if (PhoneNumberHelper.normalizeForGrouping(cleanNumber) ==
            PhoneNumberHelper.normalizeForGrouping(cleanPattern)
        ) {
            return true
        }
        // Region/country prefix match (e.g. +140, 140, 080, +9198)
        if (cleanPattern.startsWith("+") && cleanNumber.startsWith(cleanPattern)) return true
        if (nDigits.startsWith(pDigits)) return true
        // Strip Indian trunk/country prefix for regional area-code prefix checks
        val localNumber = nDigits.removePrefix("91").removePrefix("0")
        val localPattern = pDigits.removePrefix("91").removePrefix("0")
        return localPattern.isNotEmpty() && localNumber.startsWith(localPattern)
    }

    fun evaluate(
        rawNumber: String,
        isEmergency: Boolean = false,
        isNumberPrivateOrHidden: Boolean = false,
        isForwarded: Boolean = false,
        isSavedContact: Boolean = false,
        rules: BlocklistRules
    ): BlockReason? {
        val digits = rawNumber.filter { it.isDigit() }
        if (isEmergency || digits in EMERGENCY_NUMBERS) return null

        // Exceptions always override every block rule (except explicit emergency guard above)
        if (digits.isNotEmpty() && rules.exceptionPatterns.any { matchesPattern(rawNumber, it) }) {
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

        if (digits.isNotEmpty() && rules.blockedPatterns.any { matchesPattern(rawNumber, it) }) {
            return BlockReason.BLOCKED_PATTERN
        }

        return null
    }
}

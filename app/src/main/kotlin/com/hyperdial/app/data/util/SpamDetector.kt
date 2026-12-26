package com.hyperdial.app.data.util

data class SpamAssessment(
    val isSpam: Boolean,
    val reason: String? = null,
    val isUserReported: Boolean = false
)

/**
 * Private, 100% on-device worldwide spam detection for unsaved phone numbers.
 * Never flags saved contacts and never uploads call logs to any third-party server.
 */
object SpamDetector {

    // Known placeholder labels global carriers send instead of real caller names
    private val INVALID_CALLER_ID_LABELS = setOf(
        "unknown",
        "private",
        "private number",
        "restricted",
        "unavailable",
        "anonymous",
        "no caller id",
        "withheld",
        "payphone",
        "unidentified"
    )

    fun cleanCarrierCallerName(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 2) return null
        if (INVALID_CALLER_ID_LABELS.contains(trimmed.lowercase())) return null
        return trimmed
    }

    fun evaluate(
        rawNumber: String,
        isSavedContact: Boolean,
        userReportedSpamSet: Set<String> = emptySet(),
        recentMissedCount24h: Int = 0,
        verificationFailed: Boolean = false,
        countryIso: String = PhoneNumberHelper.defaultCountryIso
    ): SpamAssessment {
        if (isSavedContact) return SpamAssessment(isSpam = false)

        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber, countryIso)
        val digitsOnly = rawNumber.filter { it.isDigit() }
        val legacyKey = if (digitsOnly.length >= 10) digitsOnly.takeLast(10) else digitsOnly

        // 1. User-reported spam list always takes priority (supports both canonical E.164 and legacy 10-digit keys)
        if (normalized.isNotEmpty() &&
            (userReportedSpamSet.contains(normalized) || userReportedSpamSet.contains(legacyKey))
        ) {
            return SpamAssessment(
                isSpam = true,
                reason = "Reported as spam",
                isUserReported = true
            )
        }

        // Skip short emergency / carrier / service codes worldwide (<= 6 digits)
        if (digitsOnly.length <= 6 || digitsOnly in CountryDialingHelper.EMERGENCY_NUMBERS) {
            return SpamAssessment(isSpam = false)
        }

        // 2. Android Telecom STIR/SHAKEN / carrier verification failure (worldwide)
        if (verificationFailed) {
            return SpamAssessment(
                isSpam = true,
                reason = "Unverified caller ID · Suspected spam"
            )
        }

        // 3. Country-specific promotional telemarketing prefixes (scoped strictly to matching country!)
        val (callingCode, nationalDigits) = CountryDialingHelper.splitCallingCode(rawNumber, countryIso)
        if (callingCode == "91" && nationalDigits.startsWith("140") && nationalDigits.length >= 10) {
            return SpamAssessment(
                isSpam = true,
                reason = "Suspected spam · Telemarketing (140)"
            )
        }

        // Skip worldwide toll-free customer support numbers from repetitive-pattern checks
        val isTollFree = CountryDialingHelper.isTollFreeNumber(rawNumber, countryIso)

        // 4. Obvious spoof / synthetic digit patterns (worldwide)
        if (!isTollFree && digitsOnly.length >= 7) {
            val allSameDigit = digitsOnly.toSet().size == 1
            val tail = digitsOnly.takeLast(10)
            val hasLongRepeat = Regex("(\\d)\\1{6,}").containsMatchIn(tail)
            val isSequential = tail == "1234567890" || tail == "0123456789" || tail == "9876543210"
            if (allSameDigit || hasLongRepeat || isSequential) {
                return SpamAssessment(
                    isSpam = true,
                    reason = "Suspected spam · Spoofed number"
                )
            }
        }

        // 5. Repeated unanswered rings heuristic from local call log (worldwide)
        if (recentMissedCount24h >= 3) {
            return SpamAssessment(
                isSpam = true,
                reason = "Suspected spam · Repeated missed calls"
            )
        }

        return SpamAssessment(isSpam = false)
    }
}

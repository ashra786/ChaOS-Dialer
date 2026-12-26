package com.hyperdial.app.data.util

data class SpamAssessment(
    val isSpam: Boolean,
    val reason: String? = null,
    val isUserReported: Boolean = false
)

/**
 * Private, 100% on-device spam detection for unsaved phone numbers.
 * Never flags saved contacts and never uploads call logs to any third-party server.
 */
object SpamDetector {

    // Known placeholder labels networks send instead of real caller names
    private val INVALID_CALLER_ID_LABELS = setOf(
        "unknown",
        "private",
        "private number",
        "restricted",
        "unavailable",
        "anonymous",
        "no caller id",
        "withheld"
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
        verificationFailed: Boolean = false
    ): SpamAssessment {
        if (isSavedContact) return SpamAssessment(isSpam = false)

        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        val digitsOnly = rawNumber.filter { it.isDigit() }

        // 1. User-reported spam list always takes priority
        if (normalized.isNotEmpty() && userReportedSpamSet.contains(normalized)) {
            return SpamAssessment(
                isSpam = true,
                reason = "Reported as spam",
                isUserReported = true
            )
        }

        // Skip short emergency / carrier / service codes (e.g. 100, 112, 198, 1909)
        if (digitsOnly.length <= 6) {
            return SpamAssessment(isSpam = false)
        }

        // 2. Android Telecom STIR/SHAKEN / carrier verification failure
        if (verificationFailed) {
            return SpamAssessment(
                isSpam = true,
                reason = "Unverified caller ID · Suspected spam"
            )
        }

        // 3. Indian TRAI 140 promotional telemarketing series
        val localDigits = digitsOnly.removePrefix("91").removePrefix("0")
        if (localDigits.startsWith("140") && localDigits.length >= 10) {
            return SpamAssessment(
                isSpam = true,
                reason = "Suspected spam · Telemarketing (140)"
            )
        }

        // Skip toll-free customer support numbers from repetitive-pattern checks
        val isTollFree = localDigits.startsWith("1800") || localDigits.startsWith("1860")

        // 4. Obvious spoof / synthetic digit patterns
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

        // 5. Repeated unanswered rings heuristic from local call log
        if (recentMissedCount24h >= 3) {
            return SpamAssessment(
                isSpam = true,
                reason = "Suspected spam · Repeated missed calls"
            )
        }

        return SpamAssessment(isSpam = false)
    }
}

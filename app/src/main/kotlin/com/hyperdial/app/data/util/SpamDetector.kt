package com.hyperdial.app.data.util

enum class SpamRiskLevel {
    NONE,
    LOW,
    MEDIUM,
    HIGH
}

data class SpamAssessment(
    val isSpam: Boolean,
    val reason: String? = null,
    val isUserReported: Boolean = false,
    val riskScore: Int = 0,
    val riskLevel: SpamRiskLevel = SpamRiskLevel.NONE
)

/**
 * Private, 100% on-device multi-signal worldwide spam detection for unsaved phone numbers.
 * Never flags saved contacts, emergency lines, or toll-free customer support lines,
 * and never uploads call logs to any third-party server.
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
        "unidentified",
        "blocked",
        "spam"
    )

    // Commonly abused satellite / premium / one-ring "Wangiri" international prefixes
    private val HIGH_RISK_WANGIRI_PREFIXES = listOf(
        "881", "882", "883", // Global satellite / non-geographic networks
        "231", "232", "243", "247", "252", "269", "290", // High-incidence callback fraud
        "375", "381", "509", "675", "676", "678", "685", "686", "688", "690",
        "960", "979"
    )

    private val ALTERNATING_PAIR_REGEX = Regex("^(\\d\\d)\\1{3,}$")
    private val REPEATED_RUN_REGEX = Regex("(\\d)\\1{5,}")
    private val LEADING_ZEROS_REGEX = Regex("^0{4,}\\d+")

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
        countryIso: String = PhoneNumberHelper.defaultCountryIso,
        recentShortRingCount24h: Int = 0
    ): SpamAssessment {
        if (isSavedContact) return SpamAssessment(isSpam = false)

        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber, countryIso)
        val digitsOnly = rawNumber.filter { it.isDigit() }
        val legacyKey = if (digitsOnly.length >= 10) digitsOnly.takeLast(10) else digitsOnly

        // 1. User-reported spam list always takes priority (supports canonical E.164 & legacy 10-digit keys)
        if (normalized.isNotEmpty() &&
            (userReportedSpamSet.contains(normalized) || userReportedSpamSet.contains(legacyKey))
        ) {
            return SpamAssessment(
                isSpam = true,
                reason = "Reported as spam",
                isUserReported = true,
                riskScore = 100,
                riskLevel = SpamRiskLevel.HIGH
            )
        }

        // Skip short emergency / carrier / service codes worldwide (<= 6 digits)
        if (digitsOnly.length <= 6 || digitsOnly in CountryDialingHelper.EMERGENCY_NUMBERS) {
            return SpamAssessment(isSpam = false)
        }

        // Skip worldwide toll-free customer support numbers from heuristic checks
        val isTollFree = CountryDialingHelper.isTollFreeNumber(rawNumber, countryIso)

        var score = 0
        val signals = mutableListOf<String>()

        // 2. Android Telecom STIR/SHAKEN / carrier verification failure (worldwide)
        if (verificationFailed) {
            score += 80
            signals.add("Unverified caller ID")
        }

        val (callingCode, nationalDigits) = CountryDialingHelper.splitCallingCode(rawNumber, countryIso)
        val homeCallingCode = CountryDialingHelper.callingCodeForIso(countryIso)

        // 3. Country-specific promotional / premium / robocall series
        when {
            callingCode == "91" && (nationalDigits.startsWith("140") || nationalDigits.startsWith("1600")) &&
                nationalDigits.length >= 10 -> {
                score += 75
                signals.add(
                    if (nationalDigits.startsWith("1600")) "Transactional/bulk line (1600)"
                    else "Telemarketing (140)"
                )
            }
            callingCode == "1" && nationalDigits.startsWith("900") && nationalDigits.length >= 10 -> {
                score += 70
                signals.add("Premium-rate (900)")
            }
            callingCode == "44" && (nationalDigits.startsWith("09") || nationalDigits.startsWith("9")) &&
                nationalDigits.length >= 10 -> {
                score += 65
                signals.add("Premium-rate UK number")
            }
            callingCode == "61" && nationalDigits.startsWith("190") && nationalDigits.length >= 9 -> {
                score += 65
                signals.add("Premium-rate AU number")
            }
        }

        // 4. High-risk international Wangiri / satellite callback fraud (only when NOT user's home country)
        if (rawNumber.trim().startsWith("+") &&
            callingCode.isNotEmpty() &&
            callingCode != homeCallingCode &&
            HIGH_RISK_WANGIRI_PREFIXES.any { callingCode.startsWith(it) }
        ) {
            score += 60
            signals.add("High-risk international prefix (+$callingCode)")
        }

        // 5. Synthetic, spoofed, or malformed digit patterns (worldwide)
        if (!isTollFree && digitsOnly.length >= 7) {
            val tail = digitsOnly.takeLast(10)
            val allSameDigit = digitsOnly.toSet().size == 1
            val hasLongRepeat = REPEATED_RUN_REGEX.containsMatchIn(tail)
            val hasAlternatingPairs = tail.length >= 8 && ALTERNATING_PAIR_REGEX.matches(tail)
            val isSequential = isSequentialDigits(tail)
            val hasLeadingZeroAnomaly = LEADING_ZEROS_REGEX.matches(digitsOnly)
            val isAbnormallyLong = digitsOnly.length > 15

            when {
                allSameDigit || hasLongRepeat || isSequential -> {
                    score += 70
                    signals.add("Spoofed digit pattern")
                }
                hasAlternatingPairs -> {
                    score += 45
                    signals.add("Synthetic pattern")
                }
                hasLeadingZeroAnomaly || isAbnormallyLong -> {
                    score += 55
                    signals.add("Malformed caller ID")
                }
            }
        }

        // 6. Behavioral burst signals from local call history (worldwide, 100% private)
        if (recentMissedCount24h >= 4) {
            score += 70
            signals.add("Heavy repeat calling")
        } else if (recentMissedCount24h >= 3) {
            score += 55
            signals.add("Repeated missed calls")
        } else if (recentMissedCount24h == 2) {
            score += 30
            signals.add("Multiple missed calls")
        }

        if (recentShortRingCount24h >= 2) {
            score += 35
            signals.add("One-ring callback pattern")
        }

        val cappedScore = score.coerceIn(0, 100)
        val riskLevel = when {
            cappedScore >= 70 -> SpamRiskLevel.HIGH
            cappedScore >= 50 -> SpamRiskLevel.MEDIUM
            cappedScore >= 30 -> SpamRiskLevel.LOW
            else -> SpamRiskLevel.NONE
        }
        val isSpam = cappedScore >= 50
        val label = when {
            !isSpam -> null
            riskLevel == SpamRiskLevel.HIGH -> "High risk spam · ${signals.firstOrNull() ?: "Suspicious caller"}"
            else -> "Suspected spam · ${signals.firstOrNull() ?: "Suspicious caller"}"
        }

        return SpamAssessment(
            isSpam = isSpam,
            reason = label,
            isUserReported = false,
            riskScore = cappedScore,
            riskLevel = riskLevel
        )
    }

    private fun isSequentialDigits(digits: String): Boolean {
        if (digits.length < 7) return false
        var asc = 0
        var desc = 0
        for (i in 1 until digits.length) {
            val prev = digits[i - 1] - '0'
            val cur = digits[i] - '0'
            if ((prev + 1) % 10 == cur) asc++ else asc = 0
            if ((prev + 9) % 10 == cur) desc++ else desc = 0
            if (asc >= 6 || desc >= 6) return true
        }
        return false
    }
}

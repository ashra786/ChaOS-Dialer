package com.hyperdial.app.data.util

import android.content.Context
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.T9MatchReason
import com.hyperdial.app.data.model.T9MatchResult
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

object PhoneNumberHelper {

    @Volatile
    var defaultCountryIso: String = detectLocaleCountryIso()
        private set

    @Volatile
    var use24HourClock: Boolean = true
        private set

    private fun detectLocaleCountryIso(): String {
        val raw = runCatching { Locale.getDefault().country }.getOrDefault("")
        return CountryDialingHelper.normalizeIso(raw)
    }

    /**
     * Configures country calling-code detection and clock format from the live device
     * (prefers mobile network country -> SIM country -> system locale so international
     * travelers and English-UI users in any country get native formatting and grouping).
     */
    fun configure(context: Context) {
        val telephony = runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()
        val networkIso = CountryDialingHelper.normalizeIso(telephony?.networkCountryIso)
        val simIso = CountryDialingHelper.normalizeIso(telephony?.simCountryIso)
        val localeIso = detectLocaleCountryIso()
        defaultCountryIso = networkIso.ifEmpty { simIso }.ifEmpty { localeIso }
        use24HourClock = runCatching { DateFormat.is24HourFormat(context) }.getOrDefault(true)
    }

    private val T9_MAP: Map<Char, Char> = buildMap {
        "ABC".forEach { put(it, '2') }
        "DEF".forEach { put(it, '3') }
        "GHI".forEach { put(it, '4') }
        "JKL".forEach { put(it, '5') }
        "MNO".forEach { put(it, '6') }
        "PQRS".forEach { put(it, '7') }
        "TUV".forEach { put(it, '8') }
        "WXYZ".forEach { put(it, '9') }
    }

    /**
     * Strips formatting characters, keeping leading '+' only when requested.
     */
    fun digitsOnly(raw: String): String = buildString {
        for (ch in raw) {
            if (ch.isDigit()) append(ch)
        }
    }

    fun sanitizeForDialing(raw: String): String = buildString {
        raw.forEachIndexed { index, ch ->
            if (ch.isDigit() || ch == '*' || ch == '#' || ch == ',' || ch == ';' || (ch == '+' && index == 0)) {
                append(ch)
            }
        }
    }

    /**
     * Produces a canonical worldwide key for deduplicating call logs and matching numbers
     * across E.164, IDD exit prefixes, domestic trunk prefixes, and variable national lengths
     * (8-digit SG/HK, 9-digit AE/FR/AU, 10-digit IN/US/UK, 11-digit CN/BR/JP/DE, etc.).
     */
    fun normalizeForGrouping(raw: String, countryIso: String = defaultCountryIso): String =
        CountryDialingHelper.normalizeForGrouping(raw, countryIso)

    fun isSamePhoneNumber(a: String, b: String, countryIso: String = defaultCountryIso): Boolean {
        val normA = normalizeForGrouping(a, countryIso)
        val normB = normalizeForGrouping(b, countryIso)
        if (normA.isEmpty() || normB.isEmpty()) return false
        return normA == normB
    }

    fun formatDisplayNumber(raw: String, countryIso: String = defaultCountryIso): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Unknown"
        if (trimmed.equals("-1", ignoreCase = true) || trimmed.equals("-2", ignoreCase = true)) {
            return "Private number"
        }
        return try {
            val iso = countryIso.ifBlank { Locale.getDefault().country }.ifBlank { "US" }
            PhoneNumberUtils.formatNumber(trimmed, iso) ?: trimmed
        } catch (_: Throwable) {
            trimmed
        }
    }

    fun textToT9Digits(text: String): String = buildString {
        for (ch in text.uppercase(Locale.ROOT)) {
            when {
                ch.isDigit() -> append(ch)
                T9_MAP.containsKey(ch) -> append(T9_MAP[ch])
            }
        }
    }

    fun findT9Matches(
        contacts: List<ContactSummary>,
        rawQuery: String,
        maxResults: Int = 25
    ): List<T9MatchResult> {
        val query = digitsOnly(rawQuery)
        if (query.isEmpty()) return emptyList()

        val results = mutableListOf<T9MatchResult>()
        for (contact in contacts) {
            val primary = contact.primaryNumber ?: continue
            var bestResult: T9MatchResult? = null

            // 1. Direct name T9 prefix / word-start match
            val words = contact.displayName
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }

            val fullNameT9 = textToT9Digits(contact.displayName)
            if (fullNameT9.startsWith(query)) {
                bestResult = T9MatchResult(
                    contact = contact,
                    matchedNumber = primary,
                    matchedReason = T9MatchReason.NAME_T9,
                    score = 100 - max(0, fullNameT9.length - query.length)
                )
            } else if (words.size > 1) {
                val initialsT9 = buildString {
                    for (word in words) {
                        val mapped = textToT9Digits(word.take(1))
                        append(mapped)
                    }
                }
                if (initialsT9.startsWith(query)) {
                    bestResult = T9MatchResult(
                        contact = contact,
                        matchedNumber = primary,
                        matchedReason = T9MatchReason.INITIALS,
                        score = 88
                    )
                } else {
                    for (word in words) {
                        if (textToT9Digits(word).startsWith(query)) {
                            bestResult = T9MatchResult(
                                contact = contact,
                                matchedNumber = primary,
                                matchedReason = T9MatchReason.NAME_T9,
                                score = 82
                            )
                            break
                        }
                    }
                }
            }

            if (bestResult == null && fullNameT9.contains(query)) {
                bestResult = T9MatchResult(
                    contact = contact,
                    matchedNumber = primary,
                    matchedReason = T9MatchReason.NAME_T9,
                    score = 65
                )
            }

            // 2. Digit match across all numbers of the contact
            for (number in contact.phoneNumbers) {
                val numDigits = digitsOnly(number)
                val idx = numDigits.indexOf(query)
                if (idx >= 0) {
                    val numberScore = when {
                        numDigits == query -> 120
                        numDigits.startsWith(query) -> 95
                        numDigits.endsWith(query) -> 90
                        else -> 70
                    }
                    if (bestResult == null || numberScore > bestResult.score) {
                        bestResult = T9MatchResult(
                            contact = contact,
                            matchedNumber = number,
                            matchedReason = T9MatchReason.NUMBER_CONTAINS,
                            score = numberScore
                        )
                    }
                }
            }

            if (bestResult != null) {
                results.add(bestResult)
            }
        }

        return results
            .sortedWith(
                compareByDescending<T9MatchResult> { it.score }
                    .thenByDescending { it.contact.isStarred }
                    .thenBy { it.contact.displayName.lowercase(Locale.ROOT) }
            )
            .take(maxResults)
    }

    fun formatDurationVerbose(durationSec: Long): String {
        if (durationSec <= 0L) return "0 sec"
        val hours = durationSec / 3600
        val minutes = (durationSec % 3600) / 60
        val seconds = durationSec % 60
        return when {
            hours > 0 -> buildString {
                append("${hours}h")
                if (minutes > 0) append(" ${minutes}m")
                if (seconds > 0) append(" ${seconds}s")
            }
            minutes > 0 -> if (seconds > 0) "${minutes}m ${seconds}s" else "${minutes}m"
            else -> "$seconds sec"
        }
    }

    fun formatCallTimer(durationSec: Long): String {
        val safeSec = max(0L, durationSec)
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        val seconds = safeSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatRecentsTimestamp(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        is24Hour: Boolean = use24HourClock,
        locale: Locale = Locale.getDefault()
    ): String {
        if (timestampMs <= 0L) return ""
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calThen = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val sameYear = calNow.get(Calendar.YEAR) == calThen.get(Calendar.YEAR)
        val sameDay = sameYear && calNow.get(Calendar.DAY_OF_YEAR) == calThen.get(Calendar.DAY_OF_YEAR)

        val calYesterday = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = calYesterday.get(Calendar.YEAR) == calThen.get(Calendar.YEAR) &&
            calYesterday.get(Calendar.DAY_OF_YEAR) == calThen.get(Calendar.DAY_OF_YEAR)

        val diffDays = ((nowMs - timestampMs) / 86_400_000L).coerceAtLeast(0L)
        val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
        val dayMonthPattern = if (locale.country.equals("US", ignoreCase = true)) "MMM d" else "d MMM"
        val fullDatePattern = if (locale.country.equals("US", ignoreCase = true)) "MMM d, yyyy" else "d MMM yyyy"

        return when {
            sameDay -> SimpleDateFormat(timePattern, locale).format(Date(timestampMs))
            isYesterday -> "Yesterday"
            diffDays < 6 -> SimpleDateFormat("EEE", locale).format(Date(timestampMs))
            sameYear -> SimpleDateFormat(dayMonthPattern, locale).format(Date(timestampMs))
            else -> SimpleDateFormat(fullDatePattern, locale).format(Date(timestampMs))
        }
    }

    fun formatHistoryTimestamp(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        is24Hour: Boolean = use24HourClock,
        locale: Locale = Locale.getDefault()
    ): String {
        if (timestampMs <= 0L) return ""
        val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
        val dayMonthPattern = if (locale.country.equals("US", ignoreCase = true)) "MMM d" else "d MMM"
        val fullDatePattern = if (locale.country.equals("US", ignoreCase = true)) "MMM d, yyyy" else "d MMM yyyy"
        val timeText = SimpleDateFormat(timePattern, locale).format(Date(timestampMs))
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calThen = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val sameYear = calNow.get(Calendar.YEAR) == calThen.get(Calendar.YEAR)
        val sameDay = sameYear && calNow.get(Calendar.DAY_OF_YEAR) == calThen.get(Calendar.DAY_OF_YEAR)

        val calYesterday = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = calYesterday.get(Calendar.YEAR) == calThen.get(Calendar.YEAR) &&
            calYesterday.get(Calendar.DAY_OF_YEAR) == calThen.get(Calendar.DAY_OF_YEAR)

        return when {
            sameDay -> timeText
            isYesterday -> "Yesterday, $timeText"
            sameYear -> {
                val datePart = SimpleDateFormat(dayMonthPattern, locale).format(Date(timestampMs))
                "$datePart, $timeText"
            }
            else -> {
                val datePart = SimpleDateFormat(fullDatePattern, locale).format(Date(timestampMs))
                "$datePart, $timeText"
            }
        }
    }

    fun deriveSortLetter(displayName: String): String {
        val first = displayName.trim().firstOrNull() ?: return "#"
        return if (first.isLetter()) {
            first.uppercaseChar().toString()
        } else {
            "#"
        }
    }

    fun extractInitials(displayName: String): String {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return "?"
        val firstChar = parts.first().firstOrNull()?.takeIf { it.isLetterOrDigit() }
        if (firstChar == null) return "#"
        return if (parts.size >= 2) {
            val secondChar = parts[1].firstOrNull()?.takeIf { it.isLetterOrDigit() }
            if (secondChar != null) {
                "${firstChar.uppercaseChar()}${secondChar.uppercaseChar()}"
            } else {
                firstChar.uppercaseChar().toString()
            }
        } else {
            firstChar.uppercaseChar().toString()
        }
    }
}

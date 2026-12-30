package com.hyperdial.app.data.util

import java.util.Locale

/**
 * Pure-Kotlin worldwide ITU-T E.164 dialing helper covering 200+ countries and territories.
 * Zero network calls, zero extra APK dependencies, and 100% JVM unit-testable.
 */
object CountryDialingHelper {

    /** ISO-3166 alpha-2 (uppercase) -> ITU E.164 country calling code (digits only). */
    private val ISO_TO_CALLING_CODE: Map<String, String> = mapOf(
        // North America & Caribbean (NANP +1)
        "US" to "1", "CA" to "1", "PR" to "1", "DO" to "1", "JM" to "1", "TT" to "1",
        "BS" to "1", "BB" to "1", "LC" to "1", "VC" to "1", "GD" to "1", "AG" to "1",
        "DM" to "1", "KN" to "1", "BM" to "1", "KY" to "1", "VG" to "1", "VI" to "1",
        "TC" to "1", "AI" to "1", "MS" to "1", "SX" to "1", "GU" to "1", "AS" to "1",
        "MP" to "1",
        // Russia & Kazakhstan (+7)
        "RU" to "7", "KZ" to "7",
        // Europe
        "GR" to "30", "NL" to "31", "BE" to "32", "FR" to "33", "ES" to "34", "HU" to "36",
        "IT" to "39", "RO" to "40", "CH" to "41", "AT" to "43", "GB" to "44", "DK" to "45",
        "SE" to "46", "NO" to "47", "PL" to "48", "DE" to "49", "GI" to "350", "PT" to "351",
        "LU" to "352", "IE" to "353", "IS" to "354", "AL" to "355", "MT" to "356", "CY" to "357",
        "FI" to "358", "BG" to "359", "LT" to "370", "LV" to "371", "EE" to "372", "MD" to "373",
        "AM" to "374", "BY" to "375", "AD" to "376", "MC" to "377", "SM" to "378", "VA" to "379",
        "UA" to "380", "RS" to "381", "ME" to "382", "XK" to "383", "HR" to "385", "SI" to "386",
        "BA" to "387", "MK" to "389", "CZ" to "420", "SK" to "421", "LI" to "423", "FO" to "298",
        "GL" to "299", "JE" to "44", "GG" to "44", "IM" to "44", "AX" to "358",
        // Asia-Pacific & Oceania
        "MY" to "60", "AU" to "61", "ID" to "62", "PH" to "63", "NZ" to "64", "SG" to "65",
        "TH" to "66", "JP" to "81", "KR" to "82", "VN" to "84", "CN" to "86", "TR" to "90",
        "IN" to "91", "PK" to "92", "AF" to "93", "LK" to "94", "MM" to "95", "IR" to "98",
        "TL" to "670", "BN" to "673", "NR" to "674", "PG" to "675", "TO" to "676", "SB" to "677",
        "VU" to "678", "FJ" to "679", "PW" to "680", "WF" to "681", "CK" to "682", "NU" to "683",
        "WS" to "685", "KI" to "686", "NC" to "687", "TV" to "688", "PF" to "689", "TK" to "690",
        "FM" to "691", "MH" to "692", "KP" to "850", "HK" to "852", "MO" to "853", "KH" to "855",
        "LA" to "856", "BD" to "880", "TW" to "886", "MV" to "960", "BT" to "975", "MN" to "976",
        "NP" to "977", "TJ" to "992", "TM" to "993", "AZ" to "994", "GE" to "995", "KG" to "996",
        "UZ" to "998",
        // Middle East & Africa
        "EG" to "20", "ZA" to "27", "SS" to "211", "MA" to "212", "DZ" to "213", "TN" to "216",
        "LY" to "218", "GM" to "220", "SN" to "221", "MR" to "222", "ML" to "223", "GN" to "224",
        "CI" to "225", "BF" to "226", "NE" to "227", "TG" to "228", "BJ" to "229", "MU" to "230",
        "LR" to "231", "SL" to "232", "GH" to "233", "NG" to "234", "TD" to "235", "CF" to "236",
        "CM" to "237", "CV" to "238", "ST" to "239", "GQ" to "240", "GA" to "241", "CG" to "242",
        "CD" to "243", "AO" to "244", "GW" to "245", "IO" to "246", "SC" to "248", "SD" to "249",
        "RW" to "250", "ET" to "251", "SO" to "252", "DJ" to "253", "KE" to "254", "TZ" to "255",
        "UG" to "256", "BI" to "257", "MZ" to "258", "ZM" to "260", "MG" to "261", "RE" to "262",
        "YT" to "262", "ZW" to "263", "NA" to "264", "MW" to "265", "LS" to "266", "BW" to "267",
        "SZ" to "268", "KM" to "269", "ER" to "291", "SH" to "290", "EH" to "212",
        "LB" to "961", "JO" to "962", "SY" to "963", "IQ" to "964", "KW" to "965", "SA" to "966",
        "YE" to "967", "OM" to "968", "PS" to "970", "AE" to "971", "IL" to "972", "BH" to "973",
        "QA" to "974",
        // Central & South America
        "PE" to "51", "MX" to "52", "CU" to "53", "AR" to "54", "BR" to "55", "CL" to "56",
        "CO" to "57", "VE" to "58", "FK" to "500", "BZ" to "501", "GT" to "502", "SV" to "503",
        "HN" to "504", "NI" to "505", "CR" to "506", "PA" to "507", "PM" to "508", "HT" to "509",
        "GP" to "590", "BO" to "591", "GY" to "592", "EC" to "593", "GF" to "594", "PY" to "595",
        "MQ" to "596", "SR" to "597", "UY" to "598", "CW" to "599", "BQ" to "599", "AW" to "297",
        "BL" to "590", "MF" to "590"
    )

    /** Countries whose national trunk prefix is NOT "0" (empty = no trunk prefix). */
    private val CUSTOM_TRUNK_PREFIX: Map<String, String> = mapOf(
        // NANP uses "1"
        "US" to "1", "CA" to "1", "PR" to "1", "DO" to "1", "JM" to "1", "TT" to "1",
        "BS" to "1", "BB" to "1", "BM" to "1", "GU" to "1", "VI" to "1", "VG" to "1",
        // Russia/Kazakhstan/Belarus/Uzbekistan/Turkmenistan historically use "8"
        "RU" to "8", "KZ" to "8", "BY" to "8", "UZ" to "8", "TM" to "8",
        // Closed-plan countries with no domestic trunk prefix
        "SG" to "", "HK" to "", "MO" to "", "ES" to "", "PT" to "", "IT" to "",
        "DK" to "", "NO" to "", "PL" to "", "GR" to "", "CZ" to "", "SK" to "",
        "QA" to "", "KW" to "", "BH" to "", "OM" to "", "CY" to "", "MT" to "",
        "LU" to "", "IS" to "", "EE" to "", "LV" to "", "SM" to "", "MC" to "",
        "AD" to "", "LI" to "", "FO" to "", "GL" to "", "MX" to "", "CL" to "",
        "UY" to "", "PA" to "", "CR" to "", "SV" to "", "GT" to "", "HN" to "",
        "NI" to "", "HT" to "", "CU" to ""
    )

    /** Country-specific international exit (IDD) prefixes before the common "00". */
    private val IDD_PREFIXES_BY_COUNTRY: Map<String, List<String>> = mapOf(
        "US" to listOf("011"),
        "CA" to listOf("011"),
        "AU" to listOf("0011"),
        "JP" to listOf("010"),
        "KR" to listOf("001", "002", "010"),
        "RU" to listOf("810"),
        "KZ" to listOf("810"),
        "TH" to listOf("001", "009"),
        "SG" to listOf("001", "002", "008"),
        "TW" to listOf("002", "009"),
        "BR" to listOf("00"),
        "NG" to listOf("009"),
        "ID" to listOf("001", "007", "008"),
        "HK" to listOf("001", "0080"),
        "BY" to listOf("810"),
        "UZ" to listOf("810")
    )

    /** Worldwide emergency numbers (complemented at runtime by Telecom & TelephonyManager.isEmergencyNumber). */
    val EMERGENCY_NUMBERS: Set<String> = setOf(
        "000", "061", "08", "091", "100", "101", "102", "103", "104", "105", "106",
        "107", "108", "1098", "110", "111", "112", "1122", "113", "114", "115", "117",
        "118", "119", "120", "122", "123", "125", "131", "132", "133", "15", "155",
        "16", "1669", "17", "18", "180", "181", "190", "191", "192", "193", "199",
        "911", "991", "995", "997", "998", "999", "10111", "10177"
    )

    /** Sorted distinct calling codes longest-first (3 -> 2 -> 1 digits) for prefix parsing. */
    private val KNOWN_CALLING_CODES_DESC: List<String> = ISO_TO_CALLING_CODE.values
        .distinct()
        .sortedByDescending { it.length }

    fun normalizeIso(countryIso: String?): String {
        val cleaned = countryIso?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return if (cleaned.length == 2 && ISO_TO_CALLING_CODE.containsKey(cleaned)) cleaned else ""
    }

    fun callingCodeForIso(countryIso: String?): String {
        val iso = normalizeIso(countryIso)
        return ISO_TO_CALLING_CODE[iso].orEmpty()
    }

    fun trunkPrefixForIso(countryIso: String?): String {
        val iso = normalizeIso(countryIso)
        return CUSTOM_TRUNK_PREFIX[iso] ?: "0"
    }

    fun resolveCountryName(countryIso: String?): String {
        val iso = normalizeIso(countryIso)
        if (iso.isEmpty()) return ""
        return runCatching {
            Locale.Builder().setRegion(iso).build().getDisplayCountry(Locale.getDefault())
        }.getOrDefault("")
    }

    /**
     * Strips leading international exit (IDD) prefix such as "00", "011", "0011", "010", "810".
     * Returns pair(digitsWithoutIdd, hadInternationalPrefix).
     */
    private fun extractInternationalDigits(raw: String, countryIso: String?): Pair<String, Boolean> {
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter(Char::isDigit)
        if (digits.isEmpty()) return "" to false
        if (hasPlus) return digits to true

        val iso = normalizeIso(countryIso)
        val specificIdd = IDD_PREFIXES_BY_COUNTRY[iso].orEmpty()
        for (idd in specificIdd) {
            if (digits.length > idd.length + 6 && digits.startsWith(idd)) {
                return digits.substring(idd.length) to true
            }
        }
        if (digits.length > 8 && digits.startsWith("00")) {
            return digits.substring(2) to true
        }
        return digits to false
    }

    /**
     * Expected national subscriber digit count (excluding country calling code and trunk prefix)
     * for major worldwide numbering plans. Uses ITU-T E.164 bounds (7..15) as fallback.
     */
    private val NATIONAL_DIGIT_LENGTHS: Map<String, IntRange> = mapOf(
        "IN" to 10..10,
        "US" to 10..10, "CA" to 10..10, "MX" to 10..10,
        "CN" to 10..11,
        "JP" to 9..11,
        "KR" to 9..10,
        "GB" to 9..10,
        "DE" to 7..12,
        "FR" to 9..9,
        "IT" to 9..11,
        "ES" to 9..9,
        "NL" to 9..9,
        "CH" to 9..9,
        "RU" to 10..10,
        "BR" to 10..11,
        "AU" to 9..9,
        "NZ" to 8..10,
        "SG" to 8..8,
        "HK" to 8..8,
        "AE" to 9..9,
        "SA" to 9..9,
        "PK" to 10..10,
        "BD" to 10..10,
        "NP" to 10..10,
        "LK" to 9..9,
        "ID" to 9..12,
        "MY" to 9..10,
        "PH" to 10..10,
        "TH" to 9..9,
        "VN" to 9..10,
        "ZA" to 9..9,
        "EG" to 10..10,
        "NG" to 10..10,
        "TR" to 10..10
    )

    fun nationalNumberLengthRange(countryIso: String?): IntRange {
        val iso = normalizeIso(countryIso)
        return NATIONAL_DIGIT_LENGTHS[iso] ?: 7..15
    }

    fun hasExplicitInternationalPrefix(rawNumber: String, countryIso: String?): Boolean =
        extractInternationalDigits(rawNumber, countryIso).second

    /**
     * Detects (callingCode, remainingNationalDigits) for validation of short or incomplete
     * numbers that start with an explicit '+' or IDD prefix (e.g. "+91 98765" -> "91" to "98765").
     */
    fun detectCallingCodePrefix(rawNumber: String, countryIso: String?): Pair<String, String> {
        val (intl, hadIntl) = extractInternationalDigits(rawNumber, countryIso)
        if (!hadIntl || intl.isEmpty()) return "" to intl
        val homeCode = callingCodeForIso(countryIso)
        if (homeCode.isNotEmpty() && intl.startsWith(homeCode) && intl.length >= homeCode.length) {
            return homeCode to intl.substring(homeCode.length)
        }
        for (code in KNOWN_CALLING_CODES_DESC) {
            if (intl.startsWith(code) && intl.length >= code.length) {
                return code to intl.substring(code.length)
            }
        }
        return "" to intl
    }

    /**
     * Converts a local, trunk-prefixed, IDD-prefixed, or E.164 phone number to canonical
     * international digits (without leading '+') across 200+ countries.
     * Short codes / emergency numbers (<= 6 digits) are returned verbatim.
     */
    fun toInternationalDigits(rawNumber: String, countryIso: String?): String {
        val (digits, hadIntl) = extractInternationalDigits(rawNumber, countryIso)
        if (digits.isEmpty()) return ""
        if (digits.length <= 6) return digits
        if (hadIntl) return digits

        val iso = normalizeIso(countryIso)
        val callingCode = ISO_TO_CALLING_CODE[iso].orEmpty()
        val trunk = trunkPrefixForIso(iso)

        if (callingCode.isEmpty()) {
            return digits.trimStart('0').ifEmpty { digits }
        }

        // Case 1: Leading domestic trunk prefix (e.g. 09876543210 IN, 07911123456 GB, 0151... DE, 8912... RU)
        if (trunk.isNotEmpty() && digits.startsWith(trunk) && digits.length >= trunk.length + 7) {
            val national = digits.substring(trunk.length)
            return callingCode + national
        }

        // Case 2: Already prefixed with country calling code without '+' (e.g. 919876543210, 447911123456, 8613800138000)
        // Guard against colliding with national numbers that happen to begin with the same digit (e.g. 1-digit CC "1" or "7")
        val minWithCc = when (callingCode.length) {
            1 -> 11
            2 -> 10
            else -> 10
        }
        if (digits.startsWith(callingCode) && digits.length >= minWithCc) {
            return digits
        }

        // Case 3: Plain national subscriber number (7-11 digits depending on country: 8 SG/HK, 9 AE/FR/AU, 10 IN/US, 11 CN/BR)
        return if (digits.length in 7..11) {
            callingCode + digits
        } else {
            digits
        }
    }

    /**
     * Canonical key for deduplicating Recents, matching contacts, and checking spam/blocklist rules
     * cleanly across variable-length worldwide numbering plans without cross-country collisions.
     */
    fun normalizeForGrouping(rawNumber: String, countryIso: String?): String {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter(Char::isDigit)
        if (digits.isEmpty()) return trimmed.lowercase(Locale.ROOT)
        if (digits.length <= 6) return digits
        return toInternationalDigits(trimmed, countryIso)
    }

    /**
     * Extracts (detectedCallingCode, nationalDigits) for international-aware prefix checks
     * (toll-free detection, blocklist area/region prefixes, country-specific telemarketing rules).
     */
    fun splitCallingCode(rawNumber: String, countryIso: String?): Pair<String, String> {
        val intl = toInternationalDigits(rawNumber, countryIso)
        if (intl.isEmpty()) return "" to ""

        val homeCode = callingCodeForIso(countryIso)
        if (homeCode.isNotEmpty() && intl.startsWith(homeCode) && intl.length > homeCode.length + 5) {
            return homeCode to intl.substring(homeCode.length)
        }
        for (code in KNOWN_CALLING_CODES_DESC) {
            if (intl.startsWith(code) && intl.length > code.length + 5) {
                return code to intl.substring(code.length)
            }
        }
        return "" to intl.trimStart('0').ifEmpty { intl }
    }

    /** Strips country calling code and domestic trunk prefix for regional prefix matching. */
    fun stripCountryAndTrunkPrefix(rawDigitsOrNumber: String, countryIso: String?): String {
        val (_, national) = splitCallingCode(rawDigitsOrNumber, countryIso)
        val trunk = trunkPrefixForIso(countryIso)
        return if (trunk.isNotEmpty() && national.startsWith(trunk) && national.length > trunk.length + 4) {
            national.substring(trunk.length)
        } else {
            national
        }
    }

    /** Recognizes major worldwide toll-free customer service prefixes. */
    fun isTollFreeNumber(rawNumber: String, countryIso: String?): Boolean {
        val digits = rawNumber.filter(Char::isDigit)
        if (digits.length < 7) return false
        val (cc, national) = splitCallingCode(rawNumber, countryIso)
        return when (cc) {
            "1" -> national.take(3) in NANP_TOLL_FREE
            "91" -> national.startsWith("1800") || national.startsWith("1860") ||
                national.startsWith("800") || national.startsWith("860")
            "61", "65", "353", "60", "64" ->
                national.startsWith("1800") || national.startsWith("800") || national.startsWith("0800")
            "44", "49", "31", "32", "41", "43", "55", "33", "27" ->
                national.startsWith("800") || national.startsWith("808") || national.startsWith("0800")
            "81" -> national.startsWith("120") || national.startsWith("800") ||
                digits.startsWith("0120") || digits.startsWith("0800")
            "86", "852", "886" -> national.startsWith("400") || national.startsWith("800")
            else -> national.startsWith("800") || digits.startsWith("0800") || digits.startsWith("1800")
        }
    }

    private val NANP_TOLL_FREE = setOf("800", "888", "877", "866", "855", "844", "833")
}

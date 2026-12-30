package com.hyperdial.app.telecom

import android.content.Context
import android.os.Build
import android.telephony.TelephonyManager
import com.hyperdial.app.data.util.CountryDialingHelper
import com.hyperdial.app.data.util.InternationalRoutingMode
import com.hyperdial.app.data.util.PhoneNumberHelper

enum class CallRoute {
    SIM_EMERGENCY,
    SIM_MMI_OR_SHORT,
    SIM_LOCAL,
    INTERNATIONAL
}

data class CallRouteDecision(
    val route: CallRoute,
    val rawNumber: String,
    val internationalDigits: String = "",
    val destinationCallingCode: String = "",
    val destinationCountryIso: String = "",
    val homeCountryIso: String = "",
    val homeCallingCode: String = ""
) {
    val shouldShowHandoffSheet: Boolean
        get() = route == CallRoute.INTERNATIONAL
}

data class DialNumberValidation(
    val isValid: Boolean,
    val errorMessage: String? = null
)

/**
 * Pure-Kotlin call router deciding whether a dialed number should go straight
 * to the offline carrier SIM (emergency, MMI/USSD, domestic Voice/ViLTE) or
 * offer free region-aware internet calling apps (and future Phase 4 WebRTC).
 */
object InternationalCallRouter {

    private val PRIMARY_ISO_BY_CALLING_CODE: Map<String, String> = mapOf(
        "1" to "US",
        "7" to "RU",
        "20" to "EG",
        "27" to "ZA",
        "30" to "GR",
        "31" to "NL",
        "32" to "BE",
        "33" to "FR",
        "34" to "ES",
        "36" to "HU",
        "39" to "IT",
        "40" to "RO",
        "41" to "CH",
        "43" to "AT",
        "44" to "GB",
        "45" to "DK",
        "46" to "SE",
        "47" to "NO",
        "48" to "PL",
        "49" to "DE",
        "51" to "PE",
        "52" to "MX",
        "54" to "AR",
        "55" to "BR",
        "56" to "CL",
        "57" to "CO",
        "60" to "MY",
        "61" to "AU",
        "62" to "ID",
        "63" to "PH",
        "64" to "NZ",
        "65" to "SG",
        "66" to "TH",
        "81" to "JP",
        "82" to "KR",
        "84" to "VN",
        "86" to "CN",
        "90" to "TR",
        "91" to "IN",
        "92" to "PK",
        "94" to "LK",
        "98" to "IR",
        "234" to "NG",
        "254" to "KE",
        "351" to "PT",
        "353" to "IE",
        "358" to "FI",
        "380" to "UA",
        "852" to "HK",
        "853" to "MO",
        "855" to "KH",
        "880" to "BD",
        "886" to "TW",
        "965" to "KW",
        "966" to "SA",
        "968" to "OM",
        "971" to "AE",
        "972" to "IL",
        "974" to "QA",
        "977" to "NP"
    )

    fun primaryIsoForCallingCode(callingCode: String): String =
        PRIMARY_ISO_BY_CALLING_CODE[callingCode.trim()].orEmpty()

    fun isEmergencyNumberFallback(rawNumber: String): Boolean {
        val trimmed = rawNumber.trim()
        if (trimmed.contains('*') || trimmed.contains('#')) return false
        val digits = trimmed.filter(Char::isDigit)
        return digits.isNotEmpty() && digits in CountryDialingHelper.EMERGENCY_NUMBERS
    }

    /**
     * Validates dialed number length whenever an explicit country code ('+' or IDD prefix)
     * is entered — e.g. '+91' requires exactly 10 national digits (India).
     * Never blocks emergency numbers, MMI/USSD codes, or toll-free service numbers.
     */
    fun validateDialedNumber(
        rawNumber: String,
        homeCountryIso: String?,
        isEmergency: Boolean = false
    ): DialNumberValidation {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) {
            return DialNumberValidation(isValid = false, errorMessage = "Enter a phone number")
        }
        if (isEmergency || isEmergencyNumberFallback(trimmed)) {
            return DialNumberValidation(isValid = true)
        }
        if (trimmed.contains('*') || trimmed.contains('#')) {
            return DialNumberValidation(isValid = true)
        }
        val normHomeIso = CountryDialingHelper.normalizeIso(homeCountryIso)
        if (!CountryDialingHelper.hasExplicitInternationalPrefix(trimmed, normHomeIso)) {
            return DialNumberValidation(isValid = true)
        }
        if (CountryDialingHelper.isTollFreeNumber(trimmed, normHomeIso)) {
            return DialNumberValidation(isValid = true)
        }

        val (cc, nationalDigits) = CountryDialingHelper.detectCallingCodePrefix(trimmed, normHomeIso)
        if (cc.isEmpty()) {
            return DialNumberValidation(isValid = true)
        }
        val iso = primaryIsoForCallingCode(cc)
        val range = CountryDialingHelper.nationalNumberLengthRange(iso)
        if (nationalDigits.length !in range) {
            val countryName = CountryDialingHelper.resolveCountryName(iso).ifBlank { "+$cc" }
            val expected = if (range.first == range.last) {
                "${range.first} digits"
            } else {
                "${range.first}–${range.last} digits"
            }
            return DialNumberValidation(
                isValid = false,
                errorMessage = "Invalid number: $countryName (+$cc) requires $expected without country code (got ${nationalDigits.length})"
            )
        }
        return DialNumberValidation(isValid = true)
    }

    fun classify(
        rawNumber: String,
        homeCountryIso: String?,
        isEmergency: Boolean = false,
        routingMode: InternationalRoutingMode = InternationalRoutingMode.AUTO,
        networkCountryIso: String? = null,
        isNetworkRoaming: Boolean = false
    ): CallRouteDecision {
        val trimmed = rawNumber.trim()
        val normHomeIso = CountryDialingHelper.normalizeIso(homeCountryIso)
        val homeCc = CountryDialingHelper.callingCodeForIso(normHomeIso)

        // 1. Emergency calls ALWAYS go directly to SIM/carrier.
        if (isEmergency || isEmergencyNumberFallback(trimmed)) {
            return CallRouteDecision(
                route = CallRoute.SIM_EMERGENCY,
                rawNumber = trimmed,
                homeCountryIso = normHomeIso,
                homeCallingCode = homeCc
            )
        }

        // 2. Respect explicit user preference to bypass international handoff.
        if (routingMode == InternationalRoutingMode.ALWAYS_SIM) {
            return CallRouteDecision(
                route = CallRoute.SIM_LOCAL,
                rawNumber = trimmed,
                homeCountryIso = normHomeIso,
                homeCallingCode = homeCc
            )
        }

        // 3. MMI/USSD/service codes or short numbers ALWAYS go directly to SIM.
        val digits = trimmed.filter(Char::isDigit)
        if (trimmed.isEmpty() || trimmed.contains('*') || trimmed.contains('#') || digits.length <= 6) {
            return CallRouteDecision(
                route = CallRoute.SIM_MMI_OR_SHORT,
                rawNumber = trimmed,
                homeCountryIso = normHomeIso,
                homeCallingCode = homeCc
            )
        }

        // 4. Only intercept numbers with an explicit international prefix ('+' or IDD exit code)
        //    so domestic numbers starting with digits similar to calling codes are never hijacked.
        val hasIntlPrefix = CountryDialingHelper.hasExplicitInternationalPrefix(trimmed, normHomeIso)
        if (!hasIntlPrefix) {
            return CallRouteDecision(
                route = CallRoute.SIM_LOCAL,
                rawNumber = trimmed,
                homeCountryIso = normHomeIso,
                homeCallingCode = homeCc
            )
        }

        val intlDigits = CountryDialingHelper.toInternationalDigits(trimmed, normHomeIso)
        val (destCc, _) = CountryDialingHelper.splitCallingCode(trimmed, normHomeIso)
        val normNetIso = CountryDialingHelper.normalizeIso(networkCountryIso)
        val networkCc = CountryDialingHelper.callingCodeForIso(normNetIso)

        val isSameAsHome = homeCc.isNotEmpty() && destCc == homeCc
        // When SIM is actively roaming internationally, allow direct SIM calls to both
        // home country and the currently visited roaming country automatically.
        val isRoamingHomeOrVisited = isNetworkRoaming && (
            isSameAsHome || (networkCc.isNotEmpty() && destCc == networkCc)
            )

        if (destCc.isEmpty() || isSameAsHome || isRoamingHomeOrVisited) {
            return CallRouteDecision(
                route = CallRoute.SIM_LOCAL,
                rawNumber = trimmed,
                internationalDigits = intlDigits,
                destinationCallingCode = destCc,
                destinationCountryIso = when {
                    isSameAsHome -> normHomeIso
                    networkCc.isNotEmpty() && destCc == networkCc -> normNetIso
                    else -> ""
                },
                homeCountryIso = normHomeIso,
                homeCallingCode = homeCc
            )
        }

        return CallRouteDecision(
            route = CallRoute.INTERNATIONAL,
            rawNumber = trimmed,
            internationalDigits = intlDigits,
            destinationCallingCode = destCc,
            destinationCountryIso = primaryIsoForCallingCode(destCc),
            homeCountryIso = normHomeIso,
            homeCallingCode = homeCc
        )
    }

    fun evaluateWithContext(
        context: Context,
        rawNumber: String,
        routingMode: InternationalRoutingMode
    ): CallRouteDecision {
        val telephony = runCatching {
            context.getSystemService(TelephonyManager::class.java)
        }.getOrNull()

        val isCarrierEmergency = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && rawNumber.isNotBlank()) {
            runCatching { telephony?.isEmergencyNumber(rawNumber) == true }.getOrDefault(false)
        } else {
            false
        }

        val simIso = CountryDialingHelper.normalizeIso(telephony?.simCountryIso)
        val netIso = CountryDialingHelper.normalizeIso(telephony?.networkCountryIso)
        val homeIso = simIso.ifEmpty { netIso }.ifEmpty { PhoneNumberHelper.defaultCountryIso }
        val isRoaming = runCatching { telephony?.isNetworkRoaming == true }.getOrDefault(false)

        return classify(
            rawNumber = rawNumber,
            homeCountryIso = homeIso,
            isEmergency = isCarrierEmergency,
            routingMode = routingMode,
            networkCountryIso = netIso,
            isNetworkRoaming = isRoaming
        )
    }
}

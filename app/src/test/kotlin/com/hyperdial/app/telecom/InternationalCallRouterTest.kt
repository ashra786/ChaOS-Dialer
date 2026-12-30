package com.hyperdial.app.telecom

import com.hyperdial.app.data.util.ExternalCallAppsHelper
import com.hyperdial.app.data.util.InternationalRoutingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InternationalCallRouterTest {

    @Test
    fun emergencyNumbersAlwaysRouteToSimEmergency() {
        val cases = listOf("112", "911", "110", "120", "100", "999")
        for (num in cases) {
            val d = InternationalCallRouter.classify(
                rawNumber = num,
                homeCountryIso = "IN",
                routingMode = InternationalRoutingMode.ASK
            )
            assertEquals("Expected emergency route for $num", CallRoute.SIM_EMERGENCY, d.route)
            assertFalse(d.shouldShowHandoffSheet)
        }

        val carrierFlag = InternationalCallRouter.classify(
            rawNumber = "+861234567890",
            homeCountryIso = "IN",
            isEmergency = true,
            routingMode = InternationalRoutingMode.ASK
        )
        assertEquals(CallRoute.SIM_EMERGENCY, carrierFlag.route)
        assertFalse(carrierFlag.shouldShowHandoffSheet)
    }

    @Test
    fun mmiAndShortCodesStayOnSim() {
        val codes = listOf("*#06#", "*123#", "**21*9876543210#", "#31#9876543210", "198", "123456")
        for (code in codes) {
            val d = InternationalCallRouter.classify(code, homeCountryIso = "IN")
            assertEquals("Expected MMI/short route for $code", CallRoute.SIM_MMI_OR_SHORT, d.route)
            assertFalse(d.shouldShowHandoffSheet)
        }
    }

    @Test
    fun domesticNumbersWithoutPrefixStayLocal() {
        assertEquals(
            CallRoute.SIM_LOCAL,
            InternationalCallRouter.classify("9876543210", homeCountryIso = "IN").route
        )
        assertEquals(
            CallRoute.SIM_LOCAL,
            InternationalCallRouter.classify("09876543210", homeCountryIso = "IN").route
        )
        // Domestic number starting with digits resembling another CC must NOT trigger international sheet
        assertEquals(
            CallRoute.SIM_LOCAL,
            InternationalCallRouter.classify("8613800138000", homeCountryIso = "IN").route
        )
        assertEquals(
            CallRoute.SIM_LOCAL,
            InternationalCallRouter.classify("13800138000", homeCountryIso = "CN").route
        )
    }

    @Test
    fun sameCountryWithIntlPrefixStaysLocal() {
        val inWithPlus = InternationalCallRouter.classify("+919876543210", homeCountryIso = "IN")
        assertEquals(CallRoute.SIM_LOCAL, inWithPlus.route)
        assertFalse(inWithPlus.shouldShowHandoffSheet)

        val cnWithPlus = InternationalCallRouter.classify("+8613800138000", homeCountryIso = "CN")
        assertEquals(CallRoute.SIM_LOCAL, cnWithPlus.route)

        val inWithIdd = InternationalCallRouter.classify("00919876543210", homeCountryIso = "IN")
        assertEquals(CallRoute.SIM_LOCAL, inWithIdd.route)
    }

    @Test
    fun crossBorderNumbersDetectInternationalAndDestinationIso() {
        val toChina = InternationalCallRouter.classify("+86 138 0013 8000", homeCountryIso = "IN")
        assertEquals(CallRoute.INTERNATIONAL, toChina.route)
        assertTrue(toChina.shouldShowHandoffSheet)
        assertEquals("86", toChina.destinationCallingCode)
        assertEquals("CN", toChina.destinationCountryIso)
        assertEquals("8613800138000", toChina.internationalDigits)

        val toUs = InternationalCallRouter.classify("+1 415 555 0199", homeCountryIso = "CN")
        assertEquals(CallRoute.INTERNATIONAL, toUs.route)
        assertEquals("1", toUs.destinationCallingCode)
        assertEquals("US", toUs.destinationCountryIso)

        val toUkVia00 = InternationalCallRouter.classify("00447911123456", homeCountryIso = "IN")
        assertEquals(CallRoute.INTERNATIONAL, toUkVia00.route)
        assertEquals("44", toUkVia00.destinationCallingCode)
        assertEquals("GB", toUkVia00.destinationCountryIso)

        val usToChinaVia011 = InternationalCallRouter.classify("0118613800138000", homeCountryIso = "US")
        assertEquals(CallRoute.INTERNATIONAL, usToChinaVia011.route)
        assertEquals("86", usToChinaVia011.destinationCallingCode)
        assertEquals("CN", usToChinaVia011.destinationCountryIso)
    }

    @Test
    fun alwaysSimModeBypassesHandoffForInternationalNumbers() {
        val decision = InternationalCallRouter.classify(
            rawNumber = "+8613800138000",
            homeCountryIso = "IN",
            routingMode = InternationalRoutingMode.ALWAYS_SIM
        )
        assertEquals(CallRoute.SIM_LOCAL, decision.route)
        assertFalse(decision.shouldShowHandoffSheet)
    }

    @Test
    fun internationalRoamingAllowsHomeAndVisitedCountriesOnSim() {
        // Indian SIM roaming in Japan:
        val homeCall = InternationalCallRouter.classify(
            rawNumber = "+919876543210",
            homeCountryIso = "IN",
            routingMode = InternationalRoutingMode.AUTO,
            networkCountryIso = "JP",
            isNetworkRoaming = true
        )
        assertEquals(CallRoute.SIM_LOCAL, homeCall.route)

        val visitedCall = InternationalCallRouter.classify(
            rawNumber = "+819012345678",
            homeCountryIso = "IN",
            routingMode = InternationalRoutingMode.AUTO,
            networkCountryIso = "JP",
            isNetworkRoaming = true
        )
        assertEquals(CallRoute.SIM_LOCAL, visitedCall.route)

        // Calling a third country (US) while roaming in Japan still routes via online check/sheet
        val thirdCountry = InternationalCallRouter.classify(
            rawNumber = "+14155550199",
            homeCountryIso = "IN",
            routingMode = InternationalRoutingMode.AUTO,
            networkCountryIso = "JP",
            isNetworkRoaming = true
        )
        assertEquals(CallRoute.INTERNATIONAL, thirdCountry.route)
        assertTrue(thirdCountry.shouldShowHandoffSheet)
    }

    @Test
    fun regionAwareAppPriorityMatchesDestination() {
        assertEquals("com.tencent.mm", ExternalCallAppsHelper.priorityPackagesForDestination("CN").first())
        assertEquals("jp.naver.line.android", ExternalCallAppsHelper.priorityPackagesForDestination("JP").first())
        assertEquals("jp.naver.line.android", ExternalCallAppsHelper.priorityPackagesForDestination("TH").first())
        assertEquals("com.kakao.talk", ExternalCallAppsHelper.priorityPackagesForDestination("KR").first())
        assertEquals("com.whatsapp", ExternalCallAppsHelper.priorityPackagesForDestination("US").first())
        assertEquals("com.whatsapp", ExternalCallAppsHelper.priorityPackagesForDestination("IN").first())
    }

    @Test
    fun validatesCountryCodeNationalDigitLength() {
        assertTrue(InternationalCallRouter.validateDialedNumber("+91 9876543210", "IN").isValid)
        assertFalse(InternationalCallRouter.validateDialedNumber("+91 98765", "IN").isValid)
        assertFalse(InternationalCallRouter.validateDialedNumber("+91 987654321012", "IN").isValid)
        assertTrue(InternationalCallRouter.validateDialedNumber("+86 13800138000", "IN").isValid)
        assertFalse(InternationalCallRouter.validateDialedNumber("+86 1234567", "IN").isValid)
        assertTrue(InternationalCallRouter.validateDialedNumber("112", "IN").isValid)
        assertTrue(InternationalCallRouter.validateDialedNumber("*123#", "IN").isValid)
        assertTrue(InternationalCallRouter.validateDialedNumber("98765", "IN").isValid)
    }
}

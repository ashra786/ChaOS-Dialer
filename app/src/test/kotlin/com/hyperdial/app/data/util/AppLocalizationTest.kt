package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLocalizationTest {

    @Test
    fun systemLanguageTakesPriorityAcrossCountries() {
        assertEquals(
            AppLanguage.CHINESE,
            AppLocalization.detectLanguage("zh", simCountryIso = "IN", networkCountryIso = "US", localeCountryIso = "IN")
        )
        assertEquals(
            AppLanguage.CHINESE,
            AppLocalization.detectLanguage("zh-CN", simCountryIso = "US", networkCountryIso = "US", localeCountryIso = "US")
        )
        assertEquals(
            AppLanguage.JAPANESE,
            AppLocalization.detectLanguage("ja", simCountryIso = "IN", networkCountryIso = "IN", localeCountryIso = "IN")
        )
        assertEquals(
            AppLanguage.KOREAN,
            AppLocalization.detectLanguage("ko_KR", simCountryIso = "US", networkCountryIso = "US", localeCountryIso = "US")
        )
    }

    @Test
    fun countryFallbackDetectsChinaJapanKoreaAndDefaultsOthersToEnglish() {
        assertEquals(
            AppLanguage.CHINESE,
            AppLocalization.detectLanguage("en", simCountryIso = "CN", networkCountryIso = "", localeCountryIso = "US")
        )
        assertEquals(
            AppLanguage.JAPANESE,
            AppLocalization.detectLanguage("en", simCountryIso = "IN", networkCountryIso = "JP", localeCountryIso = "IN")
        )
        assertEquals(
            AppLanguage.KOREAN,
            AppLocalization.detectLanguage("en", simCountryIso = "KR", networkCountryIso = "KR", localeCountryIso = "US")
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLocalization.detectLanguage("en", simCountryIso = "IN", networkCountryIso = "IN", localeCountryIso = "IN")
        )
        assertEquals(
            AppLanguage.FRENCH,
            AppLocalization.detectLanguage("fr", simCountryIso = "FR", networkCountryIso = "DE", localeCountryIso = "US")
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLocalization.detectLanguage("sv", simCountryIso = "SE", networkCountryIso = "SE", localeCountryIso = "SE")
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLocalization.detectLanguage(null, simCountryIso = null, networkCountryIso = null, localeCountryIso = null)
        )
    }

    @Test
    fun stringsForEachLanguageAreTranslated() {
        assertEquals("Recents", AppLocalization.stringsFor(AppLanguage.ENGLISH).recents)
        assertEquals("通话记录", AppLocalization.stringsFor(AppLanguage.CHINESE).recents)
        assertEquals("履歴", AppLocalization.stringsFor(AppLanguage.JAPANESE).recents)
        assertEquals("최근 기록", AppLocalization.stringsFor(AppLanguage.KOREAN).recents)
    }

    @Test
    fun manualOverrideTakesPrecedenceOverSystemAndCountry() {
        assertEquals(
            AppLanguage.JAPANESE,
            AppLocalization.detectLanguage("en", "IN", "IN", "IN", override = AppLanguageOverride.JAPANESE)
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLocalization.detectLanguage("zh", "CN", "CN", "CN", override = AppLanguageOverride.ENGLISH)
        )
        assertEquals(
            AppLanguage.KOREAN,
            AppLocalization.detectLanguage("ja", "JP", "JP", "JP", override = AppLanguageOverride.KOREAN)
        )
        assertEquals(
            AppLanguage.CHINESE,
            AppLocalization.detectLanguage("en", "CN", "CN", "IN", override = AppLanguageOverride.AUTO)
        )
    }

    @Test
    fun expandedGlobalLanguagesAutoDetectAndTranslate() {
        val pairs = listOf(
            "hi" to AppLanguage.HINDI,
            "es-ES" to AppLanguage.SPANISH,
            "fr" to AppLanguage.FRENCH,
            "de-DE" to AppLanguage.GERMAN,
            "pt-BR" to AppLanguage.PORTUGUESE,
            "ar" to AppLanguage.ARABIC,
            "ru" to AppLanguage.RUSSIAN,
            "id" to AppLanguage.INDONESIAN,
            "tr" to AppLanguage.TURKISH,
            "it" to AppLanguage.ITALIAN,
            "vi" to AppLanguage.VIETNAMESE,
            "th" to AppLanguage.THAI,
            "bn" to AppLanguage.BENGALI
        )
        for ((sysLang, expected) in pairs) {
            assertEquals(expected, AppLocalization.detectLanguage(sysLang, "US", "US", "US"))
            assertTrue(AppLocalization.stringsFor(expected).recents.isNotBlank())
        }
    }
}

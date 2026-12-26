package com.hyperdial.app.ui.components

import com.hyperdial.app.data.util.T9InputMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DialpadTonePlayerTest {

    @Test
    fun allTwelveDialKeysMapToStandardDtmfTones() {
        val keys = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "#")
        val tones = keys.map { DialpadTonePlayer.dtmfToneForKey(it) }
        tones.forEach { assertNotNull(it) }
        assertEquals(12, tones.toSet().size)
        assertNull(DialpadTonePlayer.dtmfToneForKey("A"))
    }

    @Test
    fun t9InputModeDefaultsToPinyinAndRoundTripsZhuyin() {
        assertEquals(T9InputMode.PINYIN, T9InputMode.fromPref(null))
        assertEquals(T9InputMode.PINYIN, T9InputMode.fromPref("unknown"))
        assertEquals(T9InputMode.PINYIN, T9InputMode.fromPref("pinyin"))
        assertEquals(T9InputMode.ZHUYIN, T9InputMode.fromPref("zhuyin"))
        assertEquals(T9InputMode.ZHUYIN, T9InputMode.fromPref("ZHUYIN"))
    }
}

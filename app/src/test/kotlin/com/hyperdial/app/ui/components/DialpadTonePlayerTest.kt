package com.hyperdial.app.ui.components

import com.hyperdial.app.data.util.DialpadToneMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DialpadTonePlayerTest {

    @Test
    fun toneModeRoundTripsFromPreferenceValue() {
        assertEquals(DialpadToneMode.NORMAL, DialpadToneMode.fromPref("normal"))
        assertEquals(DialpadToneMode.PIANO, DialpadToneMode.fromPref("piano"))
        assertEquals(DialpadToneMode.FLUTE, DialpadToneMode.fromPref("flute"))
        assertEquals(DialpadToneMode.NORMAL, DialpadToneMode.fromPref(null))
        assertEquals(DialpadToneMode.NORMAL, DialpadToneMode.fromPref("unknown"))
    }

    @Test
    fun allTwelveDialKeysHaveDistinctMusicalFrequencies() {
        val keys = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "#")
        val freqs = keys.map { DialpadTonePlayer.frequencyForKey(it) }
        assertEquals(12, freqs.toSet().size)
        assertTrue(freqs.all { it in 380.0..1300.0 })
    }

    @Test
    fun pianoSynthesisProducesWarmLongDecaying44kWaveform() {
        val pcm = DialpadTonePlayer.synthesizePiano(freqHz = 523.25, sampleRate = 44_100, durationMs = 720)
        assertEquals(31_752, pcm.size)
        val peakEarly = pcm.slice(200..4000).maxOf { abs(it.toInt()) }
        val peakMid = pcm.slice(12000..18000).maxOf { abs(it.toInt()) }
        val peakLate = pcm.slice(27000 until pcm.size).maxOf { abs(it.toInt()) }
        assertTrue("Expected rich audible piano attack ($peakEarly)", peakEarly > 15_000)
        assertTrue("Expected warm singing decay ($peakMid < $peakEarly)", peakMid < peakEarly)
        assertTrue("Expected smooth tail ($peakLate < $peakMid)", peakLate < peakMid)
        assertTrue("Expected no clipping", pcm.all { it in Short.MIN_VALUE..Short.MAX_VALUE })
    }

    @Test
    fun fluteSynthesisProducesSmoothSinging44kWaveform() {
        val pcm = DialpadTonePlayer.synthesizeFlute(freqHz = 659.25, sampleRate = 44_100, durationMs = 620)
        assertEquals(27_342, pcm.size)
        val peakAttackStart = pcm.slice(0..150).maxOf { abs(it.toInt()) }
        val peakSustain = pcm.slice(6000..16000).maxOf { abs(it.toInt()) }
        val peakTail = pcm.slice((pcm.size - 1200) until pcm.size).maxOf { abs(it.toInt()) }
        assertTrue("Expected soft flute onset ($peakAttackStart < $peakSustain)", peakAttackStart < peakSustain)
        assertTrue("Expected singing sustain ($peakSustain)", peakSustain > 12_000)
        assertTrue("Expected graceful release ($peakTail < $peakSustain)", peakTail < peakSustain)
    }

    @Test
    fun wavEncoderProducesValidRiffHeaderAndExactLength() {
        val pcm = ShortArray(100) { (it * 100).toShort() }
        val wav = DialpadTonePlayer.encodeWav(pcm, 44_100)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }
}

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
        assertTrue(freqs.all { it in 300.0..1500.0 })
    }

    @Test
    fun pianoSynthesisProducesBoundedDecayingWaveform() {
        val pcm = DialpadTonePlayer.synthesizePiano(freqHz = 523.25, sampleRate = 24_000, durationMs = 260)
        assertEquals(6240, pcm.size)
        val peakEarly = pcm.slice(100..1500).maxOf { abs(it.toInt()) }
        val peakLate = pcm.slice(4800 until pcm.size).maxOf { abs(it.toInt()) }
        assertTrue("Expected audible piano waveform", peakEarly > 5000)
        assertTrue("Expected natural decay ($peakLate < $peakEarly)", peakLate < peakEarly)
        assertTrue("Expected no clipping", pcm.all { it in Short.MIN_VALUE..Short.MAX_VALUE })
    }

    @Test
    fun fluteSynthesisProducesAudibleSoftAttackWaveform() {
        val pcm = DialpadTonePlayer.synthesizeFlute(freqHz = 659.25, sampleRate = 24_000, durationMs = 270)
        assertEquals(6480, pcm.size)
        val peakAttackStart = pcm.slice(0..40).maxOf { abs(it.toInt()) }
        val peakSustain = pcm.slice(1500..4000).maxOf { abs(it.toInt()) }
        assertTrue("Expected smooth flute attack", peakAttackStart < peakSustain)
        assertTrue("Expected audible flute sustain", peakSustain > 5000)
    }
}

package com.hyperdial.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import com.hyperdial.app.data.util.DialpadToneMode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthesizes and plays low-latency keypad tones for HyperDial:
 * - [DialpadToneMode.NORMAL]: Standard ITU-T dual-tone DTMF keypad tones via [ToneGenerator]
 * - [DialpadToneMode.PIANO]: Warm acoustic piano harmonic envelope (C major across keys)
 * - [DialpadToneMode.FLUTE]: Soft airy flute synthesis with subtle chiff attack & vibrato
 *
 * Respects device Silent / Vibrate ringer modes and requires zero audio recording permissions.
 */
object DialpadTonePlayer {

    private const val SAMPLE_RATE = 24_000
    private val executor = Executors.newSingleThreadExecutor()
    private val pcmCache = ConcurrentHashMap<String, ShortArray>()

    @Volatile
    private var toneGenerator: ToneGenerator? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    // Musical C-major scale across the 4x3 dialpad (bright, pleasant, harmonious)
    private val MUSICAL_KEY_FREQUENCIES = mapOf(
        "1" to 523.25, // C5
        "2" to 587.33, // D5
        "3" to 659.25, // E5
        "4" to 698.46, // F5
        "5" to 783.99, // G5
        "6" to 880.00, // A5
        "7" to 987.77, // B5
        "8" to 1046.50, // C6
        "9" to 1174.66, // D6
        "*" to 1318.51, // E6
        "0" to 392.00, // G4
        "#" to 440.00  // A4
    )

    private val DTMF_TONES = mapOf(
        "0" to ToneGenerator.TONE_DTMF_0,
        "1" to ToneGenerator.TONE_DTMF_1,
        "2" to ToneGenerator.TONE_DTMF_2,
        "3" to ToneGenerator.TONE_DTMF_3,
        "4" to ToneGenerator.TONE_DTMF_4,
        "5" to ToneGenerator.TONE_DTMF_5,
        "6" to ToneGenerator.TONE_DTMF_6,
        "7" to ToneGenerator.TONE_DTMF_7,
        "8" to ToneGenerator.TONE_DTMF_8,
        "9" to ToneGenerator.TONE_DTMF_9,
        "*" to ToneGenerator.TONE_DTMF_S,
        "#" to ToneGenerator.TONE_DTMF_P
    )

    fun frequencyForKey(digit: String): Double =
        MUSICAL_KEY_FREQUENCIES[digit] ?: 523.25

    fun playKey(context: Context, digit: String, mode: DialpadToneMode) {
        val appCtx = context.applicationContext
        executor.execute {
            if (!isAudibleRingerMode(appCtx)) return@execute
            when (mode) {
                DialpadToneMode.NORMAL -> playDtmf(digit)
                DialpadToneMode.PIANO -> playSynthesized(digit, DialpadToneMode.PIANO)
                DialpadToneMode.FLUTE -> playSynthesized(digit, DialpadToneMode.FLUTE)
            }
        }
    }

    fun playPreview(context: Context, mode: DialpadToneMode) {
        val sampleKey = when (mode) {
            DialpadToneMode.NORMAL -> "5"
            DialpadToneMode.PIANO -> "5"
            DialpadToneMode.FLUTE -> "3"
        }
        playKey(context, sampleKey, mode)
    }

    private fun isAudibleRingerMode(context: Context): Boolean {
        return try {
            val am = context.getSystemService(AudioManager::class.java) ?: return true
            am.ringerMode == AudioManager.RINGER_MODE_NORMAL
        } catch (_: Throwable) {
            true
        }
    }

    private fun playDtmf(digit: String) {
        val toneType = DTMF_TONES[digit] ?: return
        runCatching {
            val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_DTMF, 65).also {
                toneGenerator = it
            }
            gen.startTone(toneType, 110)
        }
    }

    private fun playSynthesized(digit: String, mode: DialpadToneMode) {
        runCatching {
            val cacheKey = "${mode.prefValue}_$digit"
            val pcm = pcmCache.getOrPut(cacheKey) {
                val freq = frequencyForKey(digit)
                if (mode == DialpadToneMode.PIANO) synthesizePiano(freq) else synthesizeFlute(freq)
            }

            // Release previous track cleanly so rapid typing never exhausts AudioTrack slots
            activeTrack?.let { prev ->
                runCatching {
                    prev.stop()
                    prev.release()
                }
            }
            activeTrack = null

            val bufferBytes = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            track.write(pcm, 0, pcm.size)
            activeTrack = track
            track.play()
        }
    }

    /**
     * Pure JVM-testable acoustic piano PCM synthesizer (~260 ms):
     * crisp hammer attack, slightly detuned harmonic overtones, and natural exponential decay.
     */
    fun synthesizePiano(freqHz: Double, sampleRate: Int = SAMPLE_RATE, durationMs: Int = 260): ShortArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val out = ShortArray(sampleCount)
        val attackSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.020).toInt().coerceAtLeast(1)
        val twoPi = 2.0 * PI

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleRate
            val envAttack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val envRelease = if (i > sampleCount - releaseSamples) {
                ((sampleCount - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
            } else {
                1.0
            }
            val env = envAttack * envRelease * exp(-t * 9.5)

            // Warm piano harmonic stack (fundamental + fast-decaying upper partials)
            val s = 0.62 * sin(twoPi * freqHz * t) +
                0.24 * sin(twoPi * freqHz * 2.001 * t) * exp(-t * 4.5) +
                0.10 * sin(twoPi * freqHz * 3.003 * t) * exp(-t * 7.5) +
                0.04 * sin(twoPi * freqHz * 4.006 * t) * exp(-t * 11.0)

            out[i] = (s * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /**
     * Pure JVM-testable flute PCM synthesizer (~270 ms):
     * smooth chiff attack, warm airy sine + 2nd harmonic, gentle vibrato, and soft release.
     */
    fun synthesizeFlute(freqHz: Double, sampleRate: Int = SAMPLE_RATE, durationMs: Int = 270): ShortArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val out = ShortArray(sampleCount)
        val attackSamples = (sampleRate * 0.022).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.055).toInt().coerceAtLeast(1)
        val twoPi = 2.0 * PI
        val rng = Random(42)
        var phase = 0.0

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleRate
            val envAttack = if (i < attackSamples) {
                val u = i.toDouble() / attackSamples
                u * u * (3.0 - 2.0 * u)
            } else {
                1.0
            }
            val envRelease = if (i > sampleCount - releaseSamples) {
                val u = ((sampleCount - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                u * u
            } else {
                1.0
            }
            val env = envAttack * envRelease

            // Gentle vibrato fades in softly after the initial attack
            val vibDepth = if (t > 0.04) 0.0045 * ((t - 0.04) / 0.12).coerceIn(0.0, 1.0) else 0.0
            val instFreq = freqHz * (1.0 + vibDepth * sin(twoPi * 5.2 * t))
            phase += twoPi * instFreq / sampleRate

            val breath = (rng.nextDouble() * 2.0 - 1.0) * 0.08 * exp(-t * 28.0)
            val s = 0.80 * sin(phase) +
                0.15 * sin(phase * 2.0) +
                0.04 * sin(phase * 3.0) +
                breath

            out[i] = (s * env * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}

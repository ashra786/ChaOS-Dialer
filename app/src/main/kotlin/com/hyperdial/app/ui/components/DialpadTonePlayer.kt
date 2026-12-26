package com.hyperdial.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.media.ToneGenerator
import com.hyperdial.app.data.util.DialpadToneMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Polyphonic, low-latency dialpad tone engine for HyperDial:
 * - [DialpadToneMode.NORMAL]: Standard ITU-T dual-tone DTMF keypad tones via [ToneGenerator]
 * - [DialpadToneMode.PIANO]: Warm 44.1 kHz grand-piano synthesis (inharmonic overtones,
 *   unison twin-string detune, soft felt-hammer onset, 720 ms singing decay) played
 *   polyphonically through [SoundPool] so fast typing blends cleanly without cutting off!
 * - [DialpadToneMode.FLUTE]: Silky 44.1 kHz concert/bamboo flute synthesis (2-pole low-pass
 *   filtered breath chiff, pure warm fundamental + soft octave, delayed gentle vibrato,
 *   620 ms sustain & graceful release) played polyphonically through [SoundPool].
 *
 * Respects Silent / Vibrate ringer mode and requires zero audio recording permissions.
 */
object DialpadTonePlayer {

    const val SAMPLE_RATE = 44_100
    private const val TONE_CACHE_DIR = "dialpad_tones_v2"

    private val executor = Executors.newSingleThreadExecutor()
    private val loadedSoundIds = ConcurrentHashMap<String, Int>()
    private val loadedModes = ConcurrentHashMap.newKeySet<DialpadToneMode>()
    private val readySoundIds = ConcurrentHashMap.newKeySet<Int>()

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var toneGenerator: ToneGenerator? = null

    // Balanced sweet C-major musical scale audible cleanly on every phone speaker
    private val MUSICAL_KEY_FREQUENCIES = mapOf(
        "*" to 392.00, // G4
        "0" to 440.00, // A4
        "#" to 493.88, // B4
        "1" to 523.25, // C5
        "2" to 587.33, // D5
        "3" to 659.25, // E5
        "4" to 698.46, // F5
        "5" to 783.99, // G5
        "6" to 880.00, // A5
        "7" to 987.77, // B5
        "8" to 1046.50, // C6
        "9" to 1174.66  // D6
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

    fun warmUp(context: Context, mode: DialpadToneMode) {
        if (mode == DialpadToneMode.NORMAL) return
        val appCtx = context.applicationContext
        executor.execute {
            ensureModeLoaded(appCtx, mode)
        }
    }

    fun playKey(context: Context, digit: String, mode: DialpadToneMode) {
        val appCtx = context.applicationContext
        executor.execute {
            if (!isAudibleRingerMode(appCtx)) return@execute
            when (mode) {
                DialpadToneMode.NORMAL -> playDtmf(digit)
                DialpadToneMode.PIANO, DialpadToneMode.FLUTE -> playPolyphonic(appCtx, digit, mode)
            }
        }
    }

    fun playPreview(context: Context, mode: DialpadToneMode) {
        val appCtx = context.applicationContext
        when (mode) {
            DialpadToneMode.NORMAL -> playKey(appCtx, "5", mode)
            DialpadToneMode.PIANO -> {
                // Play a tiny warm 3-note arpeggio so the user hears real polyphonic Piano immediately
                executor.execute {
                    if (!isAudibleRingerMode(appCtx)) return@execute
                    ensureModeLoaded(appCtx, DialpadToneMode.PIANO)
                    listOf("1", "3", "5").forEachIndexed { idx, key ->
                        if (idx > 0) runCatching { Thread.sleep(105L) }
                        playPolyphonicLoaded(key, DialpadToneMode.PIANO)
                    }
                }
            }
            DialpadToneMode.FLUTE -> {
                executor.execute {
                    if (!isAudibleRingerMode(appCtx)) return@execute
                    ensureModeLoaded(appCtx, DialpadToneMode.FLUTE)
                    listOf("1", "3", "5").forEachIndexed { idx, key ->
                        if (idx > 0) runCatching { Thread.sleep(130L) }
                        playPolyphonicLoaded(key, DialpadToneMode.FLUTE)
                    }
                }
            }
        }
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

    private fun getOrCreateSoundPool(): SoundPool {
        soundPool?.let { return it }
        return synchronized(this) {
            soundPool ?: SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
                .apply {
                    setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            readySoundIds.add(sampleId)
                        }
                    }
                }
                .also { soundPool = it }
        }
    }

    private fun ensureModeLoaded(context: Context, mode: DialpadToneMode) {
        if (loadedModes.contains(mode)) return
        synchronized(this) {
            if (loadedModes.contains(mode)) return
            runCatching {
                val pool = getOrCreateSoundPool()
                val dir = File(context.cacheDir, TONE_CACHE_DIR).apply { mkdirs() }
                MUSICAL_KEY_FREQUENCIES.keys.forEach { digit ->
                    val cacheKey = "${mode.prefValue}_$digit"
                    val safeFileName = "${mode.prefValue}_${digit.replace("*", "star").replace("#", "hash")}.wav"
                    val wavFile = File(dir, safeFileName)
                    if (!wavFile.exists() || wavFile.length() < 1000L) {
                        val freq = frequencyForKey(digit)
                        val pcm = if (mode == DialpadToneMode.PIANO) {
                            synthesizePiano(freq)
                        } else {
                            synthesizeFlute(freq)
                        }
                        wavFile.writeBytes(encodeWav(pcm, SAMPLE_RATE))
                    }
                    val soundId = pool.load(wavFile.absolutePath, 1)
                    loadedSoundIds[cacheKey] = soundId
                }
                loadedModes.add(mode)
            }
        }
    }

    private fun playPolyphonic(context: Context, digit: String, mode: DialpadToneMode) {
        ensureModeLoaded(context, mode)
        playPolyphonicLoaded(digit, mode)
    }

    private fun playPolyphonicLoaded(digit: String, mode: DialpadToneMode) {
        val cacheKey = "${mode.prefValue}_$digit"
        val soundId = loadedSoundIds[cacheKey] ?: return
        val pool = soundPool ?: return
        // If SoundPool just kicked off async decode on first ever play, wait briefly (<= 80ms)
        var tries = 0
        while (!readySoundIds.contains(soundId) && tries < 8) {
            runCatching { Thread.sleep(10L) }
            tries++
        }
        runCatching {
            pool.play(soundId, 0.88f, 0.88f, 1, 0, 1.0f)
        }
    }

    /**
     * Studio-warm acoustic grand piano synthesis (44.1 kHz, ~720 ms singing ring):
     * - Realistic string inharmonicity (f_n = n * f0 * sqrt(1 + B * n^2))
     * - Twin unison strings subtly detuned for lush body shimmer
     * - Fast low-passed felt hammer onset transient
     * - Per-partial exponential decay (upper brightness dies fast; warm body sings)
     */
    fun synthesizePiano(freqHz: Double, sampleRate: Int = SAMPLE_RATE, durationMs: Int = 720): ShortArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val attackSamples = (sampleRate * 0.0028).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.045).toInt().coerceAtLeast(1)
        val twoPi = 2.0 * PI
        val inharmonicity = 0.00028
        val rng = Random(1337)
        var lpState = 0.0

        val harmonicAmps = doubleArrayOf(1.00, 0.44, 0.22, 0.11, 0.055, 0.025)
        val harmonicDecays = doubleArrayOf(3.4, 5.2, 7.6, 11.5, 16.0, 22.0)

        var maxAbs = 1e-6
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleRate
            val envAttack = if (i < attackSamples) {
                val u = i.toDouble() / attackSamples
                sqrt(u)
            } else {
                1.0
            }
            val envRelease = if (i > sampleCount - releaseSamples) {
                val u = ((sampleCount - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                u * u
            } else {
                1.0
            }

            // Soft low-passed felt hammer thump (decays within ~6 ms)
            val noise = rng.nextDouble() * 2.0 - 1.0
            lpState += 0.14 * (noise - lpState)
            val hammer = lpState * 0.16 * exp(-t * 280.0)

            var sum = hammer
            for (h in harmonicAmps.indices) {
                val n = h + 1
                val fn = n * freqHz * sqrt(1.0 + inharmonicity * n * n)
                if (fn >= sampleRate * 0.46) break
                val decay = exp(-t * harmonicDecays[h])
                val amp = harmonicAmps[h] * decay
                // Twin unison detune on lower partials gives authentic warm piano chorus
                val wave = if (n <= 2) {
                    0.5 * (sin(twoPi * (fn - 0.35) * t) + sin(twoPi * (fn + 0.35) * t))
                } else {
                    sin(twoPi * fn * t)
                }
                sum += amp * wave
            }

            // Subtle warm saturation
            val sample = tanh(sum * 0.85) * envAttack * envRelease
            raw[i] = sample
            val a = abs(sample)
            if (a > maxAbs) maxAbs = a
        }

        val gain = 26500.0 / maxAbs
        return ShortArray(sampleCount) { i ->
            (raw[i] * gain).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Silky bamboo/concert flute synthesis (44.1 kHz, ~620 ms expressive tone):
     * - 2-pole low-passed breath chiff onset (warm & airy, zero harsh static hiss)
     * - Pure singing fundamental + gentle warm 2nd harmonic + faint 3rd
     * - Smooth 42 ms onset, delayed gentle 5.1 Hz pitch/amp vibrato, graceful 95 ms release
     */
    fun synthesizeFlute(freqHz: Double, sampleRate: Int = SAMPLE_RATE, durationMs: Int = 620): ShortArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val attackSamples = (sampleRate * 0.042).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.095).toInt().coerceAtLeast(1)
        val twoPi = 2.0 * PI
        val rng = Random(2026)
        var lp1 = 0.0
        var lp2 = 0.0
        var phase = 0.0

        var maxAbs = 1e-6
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
                u * u * (3.0 - 2.0 * u)
            } else {
                1.0
            }
            val bodyDecay = 0.85 + 0.15 * exp(-t * 2.4)

            // Delayed expressive vibrato (pitch + subtle breath amplitude shimmer)
            val vibFade = if (t > 0.09) ((t - 0.09) / 0.16).coerceIn(0.0, 1.0) else 0.0
            val vib = sin(twoPi * 5.1 * t)
            val instFreq = freqHz * (1.0 + 0.0038 * vibFade * vib)
            val ampVib = 1.0 + 0.045 * vibFade * vib
            phase += twoPi * instFreq / sampleRate

            // 2-pole low-pass filtered breath noise (soft woody airiness, no static hiss)
            val white = rng.nextDouble() * 2.0 - 1.0
            lp1 += 0.09 * (white - lp1)
            lp2 += 0.09 * (lp1 - lp2)
            val breath = lp2 * (0.14 * exp(-t * 22.0) + 0.025)

            val tone = 0.84 * sin(phase) +
                0.13 * sin(phase * 2.0) +
                0.03 * sin(phase * 3.0)

            val sample = (tone * bodyDecay * ampVib + breath) * envAttack * envRelease
            raw[i] = sample
            val a = abs(sample)
            if (a > maxAbs) maxAbs = a
        }

        val gain = 23500.0 / maxAbs
        return ShortArray(sampleCount) { i ->
            (raw[i] * gain).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Encodes 16-bit mono PCM samples into a standard RIFF/WAVE byte array. */
    fun encodeWav(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataBytes = samples.size * 2
        val totalSize = 44 + dataBytes
        val out = ByteArrayOutputStream(totalSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2) // byte rate
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        out.write(header.array())

        val pcmBuf = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcmBuf.putShort(s)
        out.write(pcmBuf.array())
        return out.toByteArray()
    }
}

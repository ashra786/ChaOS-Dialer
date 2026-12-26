package com.hyperdial.app.ui.components

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import java.io.File
import java.util.concurrent.Executors

/**
 * Clean, lightweight ITU-T dual-tone DTMF keypad tone player.
 * Piano & Flute synthesis were removed in v1.2.7 per user request.
 * Respects Silent / Vibrate ringer modes and requires zero audio capture permissions.
 */
object DialpadTonePlayer {

    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var toneGenerator: ToneGenerator? = null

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

    fun dtmfToneForKey(digit: String): Int? = DTMF_TONES[digit]

    fun cleanupLegacyCache(context: Context) {
        val cacheDir = context.applicationContext.cacheDir
        executor.execute {
            listOf("dialpad_tones_v2", "dialpad_tones_v3").forEach { name ->
                runCatching {
                    val dir = File(cacheDir, name)
                    if (dir.exists()) dir.deleteRecursively()
                }
            }
        }
    }

    fun playKey(context: Context, digit: String) {
        val toneType = DTMF_TONES[digit] ?: return
        val appCtx = context.applicationContext
        executor.execute {
            if (!isAudibleRingerMode(appCtx)) return@execute
            runCatching {
                val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_DTMF, 65).also {
                    toneGenerator = it
                }
                gen.startTone(toneType, 100)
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
}

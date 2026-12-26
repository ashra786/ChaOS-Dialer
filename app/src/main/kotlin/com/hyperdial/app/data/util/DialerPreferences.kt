package com.hyperdial.app.data.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DialpadToneMode(val prefValue: String, val label: String, val subtitle: String) {
    NORMAL("normal", "Normal keypad", "Classic DTMF phone keypad tones"),
    PIANO("piano", "Piano", "Crystal-clear bright piano chime on each key"),
    FLUTE("flute", "Flute", "Pure silky bamboo flute notes on each key");

    companion object {
        fun fromPref(raw: String?): DialpadToneMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

data class QuickDialEntry(
    val digit: String,
    val name: String,
    val number: String
)

/**
 * Reactive app preferences backed by SharedPreferences.
 * Changes emit immediately to all open screens without restarting HyperDial.
 */
object DialerPreferences {

    private const val PREFS_NAME = "hyperdial_prefs"
    private const val KEY_HIDE_SAVED_NUMBERS = "hide_saved_contact_numbers"
    private const val KEY_DIALPAD_TONES_ENABLED = "dialpad_tones_enabled"
    private const val KEY_DIALPAD_TONE_MODE = "dialpad_tone_mode"
    private const val KEY_QUICK_DIAL_PREFIX = "quick_dial_"
    private const val KEY_SPAM_NUMBERS = "reported_spam_numbers"
    private const val QUICK_DIAL_SEP = "\u001F"

    val QUICK_DIAL_SLOTS = listOf("2", "3", "4", "5", "6", "7", "8", "9")

    private val _hideSavedContactNumbers = MutableStateFlow(false)
    val hideSavedContactNumbers: StateFlow<Boolean> = _hideSavedContactNumbers.asStateFlow()

    private val _dialpadTonesEnabled = MutableStateFlow(false)
    val dialpadTonesEnabled: StateFlow<Boolean> = _dialpadTonesEnabled.asStateFlow()

    private val _dialpadToneMode = MutableStateFlow(DialpadToneMode.NORMAL)
    val dialpadToneMode: StateFlow<DialpadToneMode> = _dialpadToneMode.asStateFlow()

    private val _quickDialMap = MutableStateFlow<Map<String, QuickDialEntry>>(emptyMap())
    val quickDialMap: StateFlow<Map<String, QuickDialEntry>> = _quickDialMap.asStateFlow()

    private val _reportedSpamNumbers = MutableStateFlow<Set<String>>(emptySet())
    val reportedSpamNumbers: StateFlow<Set<String>> = _reportedSpamNumbers.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _hideSavedContactNumbers.value = prefs.getBoolean(KEY_HIDE_SAVED_NUMBERS, false)
        _dialpadTonesEnabled.value = prefs.getBoolean(KEY_DIALPAD_TONES_ENABLED, false)
        _dialpadToneMode.value = DialpadToneMode.fromPref(prefs.getString(KEY_DIALPAD_TONE_MODE, null))
        _reportedSpamNumbers.value = prefs.getStringSet(KEY_SPAM_NUMBERS, emptySet())?.toSet().orEmpty()
        _quickDialMap.value = buildMap {
            QUICK_DIAL_SLOTS.forEach { digit ->
                val raw = prefs.getString("$KEY_QUICK_DIAL_PREFIX$digit", null) ?: return@forEach
                val parts = raw.split(QUICK_DIAL_SEP)
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    put(digit, QuickDialEntry(digit = digit, name = parts[0].ifBlank { parts[1] }, number = parts[1]))
                }
            }
        }
    }

    fun isHideSavedContactNumbers(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getBoolean(KEY_HIDE_SAVED_NUMBERS, false)
        if (_hideSavedContactNumbers.value != value) {
            _hideSavedContactNumbers.value = value
        }
        return value
    }

    fun setHideSavedContactNumbers(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIDE_SAVED_NUMBERS, enabled)
            .apply()
        _hideSavedContactNumbers.value = enabled
    }

    fun setDialpadTonesEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DIALPAD_TONES_ENABLED, enabled)
            .apply()
        _dialpadTonesEnabled.value = enabled
    }

    fun setDialpadToneMode(context: Context, mode: DialpadToneMode) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DIALPAD_TONE_MODE, mode.prefValue)
            .apply()
        _dialpadToneMode.value = mode
    }

    fun setQuickDial(context: Context, digit: String, name: String, number: String) {
        if (digit !in QUICK_DIAL_SLOTS || number.isBlank()) return
        val cleanName = name.trim().replace(QUICK_DIAL_SEP, " ").ifBlank { number.trim() }
        val cleanNumber = number.trim().replace(QUICK_DIAL_SEP, "")
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_QUICK_DIAL_PREFIX$digit", "$cleanName$QUICK_DIAL_SEP$cleanNumber")
            .apply()
        _quickDialMap.value = _quickDialMap.value.toMutableMap().apply {
            put(digit, QuickDialEntry(digit = digit, name = cleanName, number = cleanNumber))
        }
    }

    fun clearQuickDial(context: Context, digit: String) {
        if (digit !in QUICK_DIAL_SLOTS) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_QUICK_DIAL_PREFIX$digit")
            .apply()
        _quickDialMap.value = _quickDialMap.value.toMutableMap().apply {
            remove(digit)
        }
    }

    fun isSpamNumber(rawNumber: String): Boolean {
        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        return normalized.isNotEmpty() && _reportedSpamNumbers.value.contains(normalized)
    }

    fun setSpamNumber(context: Context, rawNumber: String, isSpam: Boolean) {
        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (normalized.isEmpty()) return
        val updated = _reportedSpamNumbers.value.toMutableSet().apply {
            if (isSpam) add(normalized) else remove(normalized)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SPAM_NUMBERS, updated)
            .apply()
        _reportedSpamNumbers.value = updated
    }
}

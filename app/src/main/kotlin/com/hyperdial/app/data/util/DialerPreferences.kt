package com.hyperdial.app.data.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DialpadToneMode(val prefValue: String, val label: String, val subtitle: String) {
    NORMAL("normal", "Normal keypad", "Classic DTMF phone keypad tones"),
    PIANO("piano", "Piano", "Warm acoustic piano notes on each key"),
    FLUTE("flute", "Flute", "Soft airy flute notes on each key");

    companion object {
        fun fromPref(raw: String?): DialpadToneMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

/**
 * Reactive app preferences backed by SharedPreferences.
 * Changes emit immediately to all open screens without restarting HyperDial.
 */
object DialerPreferences {

    private const val PREFS_NAME = "hyperdial_prefs"
    private const val KEY_HIDE_SAVED_NUMBERS = "hide_saved_contact_numbers"
    private const val KEY_DIALPAD_TONES_ENABLED = "dialpad_tones_enabled"
    private const val KEY_DIALPAD_TONE_MODE = "dialpad_tone_mode"

    private val _hideSavedContactNumbers = MutableStateFlow(false)
    val hideSavedContactNumbers: StateFlow<Boolean> = _hideSavedContactNumbers.asStateFlow()

    private val _dialpadTonesEnabled = MutableStateFlow(false)
    val dialpadTonesEnabled: StateFlow<Boolean> = _dialpadTonesEnabled.asStateFlow()

    private val _dialpadToneMode = MutableStateFlow(DialpadToneMode.NORMAL)
    val dialpadToneMode: StateFlow<DialpadToneMode> = _dialpadToneMode.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _hideSavedContactNumbers.value = prefs.getBoolean(KEY_HIDE_SAVED_NUMBERS, false)
        _dialpadTonesEnabled.value = prefs.getBoolean(KEY_DIALPAD_TONES_ENABLED, false)
        _dialpadToneMode.value = DialpadToneMode.fromPref(prefs.getString(KEY_DIALPAD_TONE_MODE, null))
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
}

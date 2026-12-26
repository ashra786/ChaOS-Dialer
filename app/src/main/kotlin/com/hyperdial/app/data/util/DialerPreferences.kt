package com.hyperdial.app.data.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reactive app preferences backed by SharedPreferences.
 * Changes emit immediately to all open screens without restarting HyperDial.
 */
object DialerPreferences {

    private const val PREFS_NAME = "hyperdial_prefs"
    private const val KEY_HIDE_SAVED_NUMBERS = "hide_saved_contact_numbers"

    private val _hideSavedContactNumbers = MutableStateFlow(false)
    val hideSavedContactNumbers: StateFlow<Boolean> = _hideSavedContactNumbers.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _hideSavedContactNumbers.value = prefs.getBoolean(KEY_HIDE_SAVED_NUMBERS, false)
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
}

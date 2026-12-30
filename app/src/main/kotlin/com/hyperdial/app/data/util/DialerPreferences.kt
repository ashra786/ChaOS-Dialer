package com.hyperdial.app.data.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class T9InputMode(val prefValue: String, val label: String, val subtitle: String) {
    PINYIN("pinyin", "Pinyin", "Standard Latin T9 letters (ABC, DEF…)"),
    ZHUYIN("zhuyin", "Zhuyin", "Bopomofo phonetic symbols with Latin letters");

    companion object {
        fun fromPref(raw: String?): T9InputMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: PINYIN
    }
}

enum class AnswerVibrateMode(val prefValue: String, val label: String) {
    NORMAL("normal", "Normal"),
    LIGHT("light", "Light"),
    NONE("none", "None");

    companion object {
        fun fromPref(raw: String?): AnswerVibrateMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class CallWaitingNotifyMode(val prefValue: String, val label: String) {
    CONTINUOUS_SOUND("continuous", "Play notification sound continuously"),
    TWICE_SOUND("twice_sound", "Play notification sound twice"),
    TWICE_SOUND_AND_VIBRATE("twice_sound_vibrate", "Play notification sound and vibrate twice");

    companion object {
        fun fromPref(raw: String?): CallWaitingNotifyMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: TWICE_SOUND_AND_VIBRATE
    }
}

enum class DtmfToneLength(val prefValue: String, val label: String, val durationMs: Long) {
    NORMAL("normal", "Normal", 140L),
    LONG("long", "Long", 450L);

    companion object {
        fun fromPref(raw: String?): DtmfToneLength =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class ForwardingCallType(val prefValue: String, val label: String) {
    VOICE("voice", "Voice"),
    VIDEO("video", "Video")
}

enum class ForwardingCondition(val prefValue: String, val label: String, val dialogPrompt: String, val mmiCode: String) {
    ALWAYS("always", "Always forward", "Always use this number", "21"),
    BUSY("busy", "When busy", "Use this number when busy", "67"),
    UNANSWERED("unanswered", "When unanswered", "Use this number when unanswered", "61"),
    UNREACHABLE("unreachable", "When unreachable", "Use this number when unreachable", "62")
}

enum class InternationalRoutingMode(
    val prefValue: String,
    val label: String,
    val subtitle: String
) {
    AUTO("auto", "Auto (Offline / Online)", "Offline SIM for local & roaming; WebRTC for international"),
    ASK("ask", "Always ask", "Offer free calling apps for international numbers"),
    ALWAYS_SIM("always_sim", "Always use SIM", "Place all calls directly through carrier network");

    companion object {
        fun fromPref(raw: String?): InternationalRoutingMode =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

data class QuickDialEntry(
    val digit: String,
    val name: String,
    val number: String
)

/**
 * Reactive app preferences backed by SharedPreferences.
 * Changes emit immediately to all open screens without restarting VeltroDial.
 */
object DialerPreferences {

    private const val PREFS_NAME = "hyperdial_prefs"
    private const val KEY_HIDE_SAVED_NUMBERS = "hide_saved_contact_numbers"
    private const val KEY_DIALPAD_TONES_ENABLED = "dialpad_tones_enabled"
    private const val KEY_T9_INPUT_MODE = "t9_input_mode"
    private const val KEY_SPAM_DETECTION_ENABLED = "spam_detection_enabled"
    private const val KEY_AUTO_ANSWER_EAR_LIFT = "auto_answer_ear_lift"
    private const val KEY_AUTO_ANSWER_BT_DELAY_SEC = "auto_answer_bt_delay_sec"
    private const val KEY_AUTO_SILENT_FLIP_COVER = "auto_silent_flip_cover"
    private const val KEY_AUTO_MUTE_ON_COVER = "auto_mute_on_cover"
    private const val KEY_AUTO_HOLD_EAR_LEAVE = "auto_hold_ear_leave"
    private const val KEY_AUTO_HOLD_DELAY_SEC = "auto_hold_ear_leave_delay_sec"
    private const val KEY_BLOCK_ALL_CALLS = "block_all_calls"
    private const val KEY_BLOCK_STRANGERS = "block_strangers"
    private const val KEY_BLOCK_FORWARDED_CALLS = "block_forwarded_calls"
    private const val KEY_BLOCK_BLANK_NUMBERS = "block_blank_numbers"
    private const val KEY_BLOCKED_PATTERNS = "blocked_numbers_and_regions"
    private const val KEY_EXCEPTION_PATTERNS = "exception_numbers_and_regions"
    private const val KEY_QUICK_DIAL_PREFIX = "quick_dial_"
    private const val KEY_SPAM_NUMBERS = "reported_spam_numbers"
    private const val KEY_AUTO_REDIAL_BUSY = "auto_redial_busy"
    private const val KEY_MISSED_CALL_REMINDERS = "missed_call_reminders"
    private const val KEY_ANSWER_VIBRATE_MODE = "answer_vibrate_mode"
    private const val KEY_CALL_WAITING_ENABLED = "call_waiting_enabled"
    private const val KEY_CALL_WAITING_NOTIFY_MODE = "call_waiting_notify_mode"
    private const val KEY_QUICK_RESPONSES_ENABLED = "quick_responses_enabled"
    private const val KEY_QUICK_RESPONSE_PREFIX = "quick_response_"
    private const val KEY_DTMF_TONE_LENGTH = "dtmf_tone_length"
    private const val KEY_CALLER_LOCATION_ENABLED = "caller_location_enabled"
    private const val KEY_FORWARDING_PREFIX = "forwarding_"
    private const val KEY_FAKE_CALL_ENABLED = "fake_call_enabled"
    private const val KEY_FAKE_CALL_NAME = "fake_call_name"
    private const val KEY_FAKE_CALL_NUMBER = "fake_call_number"
    private const val KEY_FAKE_CALL_DELAY = "fake_call_delay_sec"
    private const val KEY_PRE_CALL_NOTES_ENABLED = "pre_call_notes_enabled"
    private const val KEY_CALLBACK_REMINDERS_ENABLED = "callback_reminders_enabled"
    private const val KEY_GHOST_CALL_MODE_ENABLED = "ghost_call_mode_enabled"
    private const val KEY_PRIVATE_VAULT_ENABLED = "private_vault_enabled"
    private const val KEY_DND_BYPASS_ENABLED = "dnd_bypass_enabled"
    private const val KEY_INTERNATIONAL_ROUTING_MODE = "international_routing_mode"
    private const val KEY_APP_LANGUAGE = "app_language_override"
    private const val QUICK_DIAL_SEP = "\u001F"

    val FAKE_CALL_DELAY_OPTIONS = listOf(5, 10, 30, 60)

    val QUICK_DIAL_SLOTS = listOf("2", "3", "4", "5", "6", "7", "8", "9")
    val BLUETOOTH_AUTO_ANSWER_OPTIONS = listOf(0, 2, 3, 5, 10)
    val AUTO_HOLD_DELAY_OPTIONS = listOf(0, 15, 20, 22, 25, 27, 30)
    val MISSED_CALL_REMINDER_OPTIONS = listOf(0, 1, 2, 3, 5, 10)
    val DEFAULT_QUICK_RESPONSES = listOf(
        "Can't talk right now. What's up?",
        "I'll call you right back.",
        "I'll call you later.",
        "Please text or message me."
    )

    private val _hideSavedContactNumbers = MutableStateFlow(false)
    val hideSavedContactNumbers: StateFlow<Boolean> = _hideSavedContactNumbers.asStateFlow()

    private val _dialpadTonesEnabled = MutableStateFlow(false)
    val dialpadTonesEnabled: StateFlow<Boolean> = _dialpadTonesEnabled.asStateFlow()

    private val _t9InputMode = MutableStateFlow(T9InputMode.PINYIN)
    val t9InputMode: StateFlow<T9InputMode> = _t9InputMode.asStateFlow()

    private val _spamDetectionEnabled = MutableStateFlow(true)
    val spamDetectionEnabled: StateFlow<Boolean> = _spamDetectionEnabled.asStateFlow()

    private val _autoAnswerEarLiftEnabled = MutableStateFlow(false)
    val autoAnswerEarLiftEnabled: StateFlow<Boolean> = _autoAnswerEarLiftEnabled.asStateFlow()

    private val _autoAnswerBluetoothDelaySec = MutableStateFlow(0)
    val autoAnswerBluetoothDelaySec: StateFlow<Int> = _autoAnswerBluetoothDelaySec.asStateFlow()

    private val _autoSilentFlipOrCoverEnabled = MutableStateFlow(false)
    val autoSilentFlipOrCoverEnabled: StateFlow<Boolean> = _autoSilentFlipOrCoverEnabled.asStateFlow()

    private val _autoMuteOnCoverEnabled = MutableStateFlow(false)
    val autoMuteOnCoverEnabled: StateFlow<Boolean> = _autoMuteOnCoverEnabled.asStateFlow()

    private val _autoHoldOnEarLeaveEnabled = MutableStateFlow(false)
    val autoHoldOnEarLeaveEnabled: StateFlow<Boolean> = _autoHoldOnEarLeaveEnabled.asStateFlow()

    private val _autoHoldDelaySec = MutableStateFlow(0)
    val autoHoldDelaySec: StateFlow<Int> = _autoHoldDelaySec.asStateFlow()

    private val _blockAllCalls = MutableStateFlow(false)
    val blockAllCalls: StateFlow<Boolean> = _blockAllCalls.asStateFlow()

    private val _blockStrangers = MutableStateFlow(false)
    val blockStrangers: StateFlow<Boolean> = _blockStrangers.asStateFlow()

    private val _blockForwardedCalls = MutableStateFlow(false)
    val blockForwardedCalls: StateFlow<Boolean> = _blockForwardedCalls.asStateFlow()

    private val _blockBlankNumbers = MutableStateFlow(false)
    val blockBlankNumbers: StateFlow<Boolean> = _blockBlankNumbers.asStateFlow()

    private val _blockedPatterns = MutableStateFlow<Set<String>>(emptySet())
    val blockedPatterns: StateFlow<Set<String>> = _blockedPatterns.asStateFlow()

    private val _exceptionPatterns = MutableStateFlow<Set<String>>(emptySet())
    val exceptionPatterns: StateFlow<Set<String>> = _exceptionPatterns.asStateFlow()

    private val _quickDialMap = MutableStateFlow<Map<String, QuickDialEntry>>(emptyMap())
    val quickDialMap: StateFlow<Map<String, QuickDialEntry>> = _quickDialMap.asStateFlow()

    private val _reportedSpamNumbers = MutableStateFlow<Set<String>>(emptySet())
    val reportedSpamNumbers: StateFlow<Set<String>> = _reportedSpamNumbers.asStateFlow()

    private val _autoRedialBusyEnabled = MutableStateFlow(false)
    val autoRedialBusyEnabled: StateFlow<Boolean> = _autoRedialBusyEnabled.asStateFlow()

    private val _missedCallReminderCount = MutableStateFlow(0)
    val missedCallReminderCount: StateFlow<Int> = _missedCallReminderCount.asStateFlow()

    private val _answerVibrateMode = MutableStateFlow(AnswerVibrateMode.NORMAL)
    val answerVibrateMode: StateFlow<AnswerVibrateMode> = _answerVibrateMode.asStateFlow()

    private val _callWaitingEnabled = MutableStateFlow(true)
    val callWaitingEnabled: StateFlow<Boolean> = _callWaitingEnabled.asStateFlow()

    private val _callWaitingNotifyMode = MutableStateFlow(CallWaitingNotifyMode.TWICE_SOUND_AND_VIBRATE)
    val callWaitingNotifyMode: StateFlow<CallWaitingNotifyMode> = _callWaitingNotifyMode.asStateFlow()

    private val _quickResponsesEnabled = MutableStateFlow(true)
    val quickResponsesEnabled: StateFlow<Boolean> = _quickResponsesEnabled.asStateFlow()

    private val _quickResponses = MutableStateFlow(DEFAULT_QUICK_RESPONSES)
    val quickResponses: StateFlow<List<String>> = _quickResponses.asStateFlow()

    private val _dtmfToneLength = MutableStateFlow(DtmfToneLength.NORMAL)
    val dtmfToneLength: StateFlow<DtmfToneLength> = _dtmfToneLength.asStateFlow()

    private val _callerLocationEnabled = MutableStateFlow(true)
    val callerLocationEnabled: StateFlow<Boolean> = _callerLocationEnabled.asStateFlow()

    private val _forwardingRules = MutableStateFlow<Map<String, String>>(emptyMap())
    val forwardingRules: StateFlow<Map<String, String>> = _forwardingRules.asStateFlow()

    // Optional Power Features (user can toggle every single one ON/OFF in Settings)
    private val _fakeCallEnabled = MutableStateFlow(false)
    val fakeCallEnabled: StateFlow<Boolean> = _fakeCallEnabled.asStateFlow()

    private val _fakeCallName = MutableStateFlow("Mom")
    val fakeCallName: StateFlow<String> = _fakeCallName.asStateFlow()

    private val _fakeCallNumber = MutableStateFlow("+1 555 019 2834")
    val fakeCallNumber: StateFlow<String> = _fakeCallNumber.asStateFlow()

    private val _fakeCallDelaySeconds = MutableStateFlow(10)
    val fakeCallDelaySeconds: StateFlow<Int> = _fakeCallDelaySeconds.asStateFlow()

    private val _preCallNotesEnabled = MutableStateFlow(true)
    val preCallNotesEnabled: StateFlow<Boolean> = _preCallNotesEnabled.asStateFlow()

    private val _callbackRemindersEnabled = MutableStateFlow(true)
    val callbackRemindersEnabled: StateFlow<Boolean> = _callbackRemindersEnabled.asStateFlow()

    private val _ghostCallModeEnabled = MutableStateFlow(false)
    val ghostCallModeEnabled: StateFlow<Boolean> = _ghostCallModeEnabled.asStateFlow()

    private val _privateVaultEnabled = MutableStateFlow(false)
    val privateVaultEnabled: StateFlow<Boolean> = _privateVaultEnabled.asStateFlow()

    private val _dndBypassEnabled = MutableStateFlow(false)
    val dndBypassEnabled: StateFlow<Boolean> = _dndBypassEnabled.asStateFlow()

    private val _internationalRoutingMode = MutableStateFlow(InternationalRoutingMode.AUTO)
    val internationalRoutingMode: StateFlow<InternationalRoutingMode> = _internationalRoutingMode.asStateFlow()

    private val _languageOverride = MutableStateFlow(AppLanguageOverride.AUTO)
    val languageOverride: StateFlow<AppLanguageOverride> = _languageOverride.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _hideSavedContactNumbers.value = prefs.getBoolean(KEY_HIDE_SAVED_NUMBERS, false)
        _dialpadTonesEnabled.value = prefs.getBoolean(KEY_DIALPAD_TONES_ENABLED, false)
        _t9InputMode.value = T9InputMode.fromPref(prefs.getString(KEY_T9_INPUT_MODE, null))
        _spamDetectionEnabled.value = prefs.getBoolean(KEY_SPAM_DETECTION_ENABLED, true)
        _autoAnswerEarLiftEnabled.value = prefs.getBoolean(KEY_AUTO_ANSWER_EAR_LIFT, false)
        _autoAnswerBluetoothDelaySec.value = prefs.getInt(KEY_AUTO_ANSWER_BT_DELAY_SEC, 0)
            .let { if (it in BLUETOOTH_AUTO_ANSWER_OPTIONS) it else 0 }
        _autoSilentFlipOrCoverEnabled.value = prefs.getBoolean(KEY_AUTO_SILENT_FLIP_COVER, false)
        _autoMuteOnCoverEnabled.value = prefs.getBoolean(KEY_AUTO_MUTE_ON_COVER, false)
        val savedHoldDelay = if (prefs.contains(KEY_AUTO_HOLD_DELAY_SEC)) {
            prefs.getInt(KEY_AUTO_HOLD_DELAY_SEC, 0)
        } else if (prefs.getBoolean(KEY_AUTO_HOLD_EAR_LEAVE, false)) {
            15
        } else {
            0
        }
        val safeHoldDelay = if (savedHoldDelay in AUTO_HOLD_DELAY_OPTIONS) savedHoldDelay else 0
        _autoHoldDelaySec.value = safeHoldDelay
        _autoHoldOnEarLeaveEnabled.value = safeHoldDelay > 0
        _blockAllCalls.value = prefs.getBoolean(KEY_BLOCK_ALL_CALLS, false)
        _blockStrangers.value = prefs.getBoolean(KEY_BLOCK_STRANGERS, false)
        _blockForwardedCalls.value = prefs.getBoolean(KEY_BLOCK_FORWARDED_CALLS, false)
        _blockBlankNumbers.value = prefs.getBoolean(KEY_BLOCK_BLANK_NUMBERS, false)
        _blockedPatterns.value = prefs.getStringSet(KEY_BLOCKED_PATTERNS, emptySet())?.toSet().orEmpty()
        _exceptionPatterns.value = prefs.getStringSet(KEY_EXCEPTION_PATTERNS, emptySet())?.toSet().orEmpty()
        _reportedSpamNumbers.value = prefs.getStringSet(KEY_SPAM_NUMBERS, emptySet())?.toSet().orEmpty()
        _autoRedialBusyEnabled.value = prefs.getBoolean(KEY_AUTO_REDIAL_BUSY, false)
        _missedCallReminderCount.value = prefs.getInt(KEY_MISSED_CALL_REMINDERS, 0)
            .let { if (it in MISSED_CALL_REMINDER_OPTIONS) it else 0 }
        _answerVibrateMode.value = AnswerVibrateMode.fromPref(prefs.getString(KEY_ANSWER_VIBRATE_MODE, null))
        _callWaitingEnabled.value = prefs.getBoolean(KEY_CALL_WAITING_ENABLED, true)
        _callWaitingNotifyMode.value = CallWaitingNotifyMode.fromPref(prefs.getString(KEY_CALL_WAITING_NOTIFY_MODE, null))
        _quickResponsesEnabled.value = prefs.getBoolean(KEY_QUICK_RESPONSES_ENABLED, true)
        _quickResponses.value = DEFAULT_QUICK_RESPONSES.mapIndexed { idx, fallback ->
            prefs.getString("$KEY_QUICK_RESPONSE_PREFIX$idx", null)?.takeIf { it.isNotBlank() } ?: fallback
        }
        _dtmfToneLength.value = DtmfToneLength.fromPref(prefs.getString(KEY_DTMF_TONE_LENGTH, null))
        _callerLocationEnabled.value = prefs.getBoolean(KEY_CALLER_LOCATION_ENABLED, true)
        _forwardingRules.value = buildMap {
            ForwardingCallType.entries.forEach { type ->
                ForwardingCondition.entries.forEach { cond ->
                    val k = forwardingKey(type, cond)
                    val v = prefs.getString("$KEY_FORWARDING_PREFIX$k", "").orEmpty().trim()
                    if (v.isNotEmpty()) put(k, v)
                }
            }
        }
        _fakeCallEnabled.value = prefs.getBoolean(KEY_FAKE_CALL_ENABLED, false)
        _fakeCallName.value = prefs.getString(KEY_FAKE_CALL_NAME, "Mom").orEmpty().ifBlank { "Mom" }
        _fakeCallNumber.value = prefs.getString(KEY_FAKE_CALL_NUMBER, "+1 555 019 2834").orEmpty()
        _fakeCallDelaySeconds.value = prefs.getInt(KEY_FAKE_CALL_DELAY, 10)
            .let { if (it in FAKE_CALL_DELAY_OPTIONS) it else 10 }
        _preCallNotesEnabled.value = prefs.getBoolean(KEY_PRE_CALL_NOTES_ENABLED, true)
        _callbackRemindersEnabled.value = prefs.getBoolean(KEY_CALLBACK_REMINDERS_ENABLED, true)
        _ghostCallModeEnabled.value = prefs.getBoolean(KEY_GHOST_CALL_MODE_ENABLED, false)
        _privateVaultEnabled.value = prefs.getBoolean(KEY_PRIVATE_VAULT_ENABLED, false)
        _dndBypassEnabled.value = prefs.getBoolean(KEY_DND_BYPASS_ENABLED, false)
        _internationalRoutingMode.value = InternationalRoutingMode.fromPref(
            prefs.getString(KEY_INTERNATIONAL_ROUTING_MODE, null)
        )
        _languageOverride.value = AppLanguageOverride.fromPref(
            prefs.getString(KEY_APP_LANGUAGE, null)
        )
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
        prefs(context).edit().putBoolean(KEY_HIDE_SAVED_NUMBERS, enabled).apply()
        _hideSavedContactNumbers.value = enabled
    }

    fun setDialpadTonesEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DIALPAD_TONES_ENABLED, enabled).apply()
        _dialpadTonesEnabled.value = enabled
    }

    fun setT9InputMode(context: Context, mode: T9InputMode) {
        prefs(context).edit().putString(KEY_T9_INPUT_MODE, mode.prefValue).apply()
        _t9InputMode.value = mode
    }

    fun setSpamDetectionEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SPAM_DETECTION_ENABLED, enabled).apply()
        _spamDetectionEnabled.value = enabled
    }

    fun setAutoAnswerEarLiftEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ANSWER_EAR_LIFT, enabled).apply()
        _autoAnswerEarLiftEnabled.value = enabled
    }

    fun setAutoAnswerBluetoothDelaySec(context: Context, seconds: Int) {
        val safe = if (seconds in BLUETOOTH_AUTO_ANSWER_OPTIONS) seconds else 0
        prefs(context).edit().putInt(KEY_AUTO_ANSWER_BT_DELAY_SEC, safe).apply()
        _autoAnswerBluetoothDelaySec.value = safe
    }

    fun setAutoSilentFlipOrCoverEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_SILENT_FLIP_COVER, enabled).apply()
        _autoSilentFlipOrCoverEnabled.value = enabled
    }

    fun setAutoMuteOnCoverEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_MUTE_ON_COVER, enabled).apply()
        _autoMuteOnCoverEnabled.value = enabled
    }

    fun setAutoHoldOnEarLeaveEnabled(context: Context, enabled: Boolean) {
        setAutoHoldDelaySec(context, if (enabled) 15 else 0)
    }

    fun setAutoHoldDelaySec(context: Context, seconds: Int) {
        val safe = if (seconds in AUTO_HOLD_DELAY_OPTIONS) seconds else 0
        prefs(context).edit()
            .putInt(KEY_AUTO_HOLD_DELAY_SEC, safe)
            .putBoolean(KEY_AUTO_HOLD_EAR_LEAVE, safe > 0)
            .apply()
        _autoHoldDelaySec.value = safe
        _autoHoldOnEarLeaveEnabled.value = safe > 0
    }

    fun setBlockAllCalls(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BLOCK_ALL_CALLS, enabled).apply()
        _blockAllCalls.value = enabled
    }

    fun setBlockStrangers(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BLOCK_STRANGERS, enabled).apply()
        _blockStrangers.value = enabled
    }

    fun setBlockForwardedCalls(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BLOCK_FORWARDED_CALLS, enabled).apply()
        _blockForwardedCalls.value = enabled
    }

    fun setBlockBlankNumbers(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BLOCK_BLANK_NUMBERS, enabled).apply()
        _blockBlankNumbers.value = enabled
    }

    fun addBlockedPattern(context: Context, rawPattern: String) {
        val clean = rawPattern.trim()
        if (clean.isEmpty()) return
        val updated = _blockedPatterns.value.toMutableSet().apply { add(clean) }
        prefs(context).edit().putStringSet(KEY_BLOCKED_PATTERNS, updated).apply()
        _blockedPatterns.value = updated
    }

    fun removeBlockedPattern(context: Context, pattern: String) {
        val updated = _blockedPatterns.value.toMutableSet().apply { remove(pattern) }
        prefs(context).edit().putStringSet(KEY_BLOCKED_PATTERNS, updated).apply()
        _blockedPatterns.value = updated
    }

    fun replaceBlockedPatterns(context: Context, patterns: Set<String>) {
        val cleaned = patterns.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        prefs(context).edit().putStringSet(KEY_BLOCKED_PATTERNS, cleaned).apply()
        _blockedPatterns.value = cleaned
    }

    fun addExceptionPattern(context: Context, rawPattern: String) {
        val clean = rawPattern.trim()
        if (clean.isEmpty()) return
        val updated = _exceptionPatterns.value.toMutableSet().apply { add(clean) }
        prefs(context).edit().putStringSet(KEY_EXCEPTION_PATTERNS, updated).apply()
        _exceptionPatterns.value = updated
    }

    fun removeExceptionPattern(context: Context, pattern: String) {
        val updated = _exceptionPatterns.value.toMutableSet().apply { remove(pattern) }
        prefs(context).edit().putStringSet(KEY_EXCEPTION_PATTERNS, updated).apply()
        _exceptionPatterns.value = updated
    }

    fun setQuickDial(context: Context, digit: String, name: String, number: String) {
        if (digit !in QUICK_DIAL_SLOTS || number.isBlank()) return
        val cleanName = name.trim().replace(QUICK_DIAL_SEP, " ").ifBlank { number.trim() }
        val cleanNumber = number.trim().replace(QUICK_DIAL_SEP, "")
        prefs(context).edit()
            .putString("$KEY_QUICK_DIAL_PREFIX$digit", "$cleanName$QUICK_DIAL_SEP$cleanNumber")
            .apply()
        _quickDialMap.value = _quickDialMap.value.toMutableMap().apply {
            put(digit, QuickDialEntry(digit = digit, name = cleanName, number = cleanNumber))
        }
    }

    fun clearQuickDial(context: Context, digit: String) {
        if (digit !in QUICK_DIAL_SLOTS) return
        prefs(context).edit().remove("$KEY_QUICK_DIAL_PREFIX$digit").apply()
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
        prefs(context).edit().putStringSet(KEY_SPAM_NUMBERS, updated).apply()
        _reportedSpamNumbers.value = updated
    }

    fun setAutoRedialBusyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_REDIAL_BUSY, enabled).apply()
        _autoRedialBusyEnabled.value = enabled
    }

    fun setMissedCallReminderCount(context: Context, count: Int) {
        val safe = if (count in MISSED_CALL_REMINDER_OPTIONS) count else 0
        prefs(context).edit().putInt(KEY_MISSED_CALL_REMINDERS, safe).apply()
        _missedCallReminderCount.value = safe
    }

    fun setAnswerVibrateMode(context: Context, mode: AnswerVibrateMode) {
        prefs(context).edit().putString(KEY_ANSWER_VIBRATE_MODE, mode.prefValue).apply()
        _answerVibrateMode.value = mode
    }

    fun setCallWaitingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CALL_WAITING_ENABLED, enabled).apply()
        _callWaitingEnabled.value = enabled
    }

    fun setCallWaitingNotifyMode(context: Context, mode: CallWaitingNotifyMode) {
        prefs(context).edit().putString(KEY_CALL_WAITING_NOTIFY_MODE, mode.prefValue).apply()
        _callWaitingNotifyMode.value = mode
    }

    fun setQuickResponsesEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_QUICK_RESPONSES_ENABLED, enabled).apply()
        _quickResponsesEnabled.value = enabled
    }

    fun setQuickResponse(context: Context, index: Int, message: String) {
        if (index !in DEFAULT_QUICK_RESPONSES.indices) return
        val clean = message.trim().ifBlank { DEFAULT_QUICK_RESPONSES[index] }
        prefs(context).edit().putString("$KEY_QUICK_RESPONSE_PREFIX$index", clean).apply()
        _quickResponses.value = _quickResponses.value.toMutableList().apply { set(index, clean) }
    }

    fun restoreDefaultQuickResponses(context: Context) {
        val editor = prefs(context).edit()
        DEFAULT_QUICK_RESPONSES.indices.forEach { idx ->
            editor.remove("$KEY_QUICK_RESPONSE_PREFIX$idx")
        }
        editor.apply()
        _quickResponses.value = DEFAULT_QUICK_RESPONSES
    }

    fun setDtmfToneLength(context: Context, length: DtmfToneLength) {
        prefs(context).edit().putString(KEY_DTMF_TONE_LENGTH, length.prefValue).apply()
        _dtmfToneLength.value = length
    }

    fun setCallerLocationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CALLER_LOCATION_ENABLED, enabled).apply()
        _callerLocationEnabled.value = enabled
    }

    fun forwardingKey(type: ForwardingCallType, condition: ForwardingCondition): String =
        "${type.prefValue}_${condition.prefValue}"

    fun getForwardingNumber(type: ForwardingCallType, condition: ForwardingCondition): String =
        _forwardingRules.value[forwardingKey(type, condition)].orEmpty()

    fun setForwardingNumber(
        context: Context,
        type: ForwardingCallType,
        condition: ForwardingCondition,
        number: String
    ) {
        val key = forwardingKey(type, condition)
        val clean = number.trim()
        val editor = prefs(context).edit()
        val updated = _forwardingRules.value.toMutableMap()
        if (clean.isEmpty()) {
            editor.remove("$KEY_FORWARDING_PREFIX$key")
            updated.remove(key)
        } else {
            editor.putString("$KEY_FORWARDING_PREFIX$key", clean)
            updated[key] = clean
        }
        editor.apply()
        _forwardingRules.value = updated
    }

    fun setFakeCallEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FAKE_CALL_ENABLED, enabled).apply()
        _fakeCallEnabled.value = enabled
    }

    fun setFakeCallProfile(context: Context, name: String, number: String, delaySeconds: Int) {
        val cleanName = name.trim().ifBlank { "Mom" }
        val cleanNum = number.trim().ifBlank { "+1 555 019 2834" }
        val safeDelay = if (delaySeconds in FAKE_CALL_DELAY_OPTIONS) delaySeconds else 10
        prefs(context).edit()
            .putString(KEY_FAKE_CALL_NAME, cleanName)
            .putString(KEY_FAKE_CALL_NUMBER, cleanNum)
            .putInt(KEY_FAKE_CALL_DELAY, safeDelay)
            .apply()
        _fakeCallName.value = cleanName
        _fakeCallNumber.value = cleanNum
        _fakeCallDelaySeconds.value = safeDelay
    }

    fun setPreCallNotesEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PRE_CALL_NOTES_ENABLED, enabled).apply()
        _preCallNotesEnabled.value = enabled
    }

    fun setCallbackRemindersEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CALLBACK_REMINDERS_ENABLED, enabled).apply()
        _callbackRemindersEnabled.value = enabled
    }

    fun setGhostCallModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GHOST_CALL_MODE_ENABLED, enabled).apply()
        _ghostCallModeEnabled.value = enabled
    }

    fun setPrivateVaultEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PRIVATE_VAULT_ENABLED, enabled).apply()
        _privateVaultEnabled.value = enabled
    }

    fun setDndBypassEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DND_BYPASS_ENABLED, enabled).apply()
        _dndBypassEnabled.value = enabled
    }

    fun setInternationalRoutingMode(context: Context, mode: InternationalRoutingMode) {
        prefs(context).edit().putString(KEY_INTERNATIONAL_ROUTING_MODE, mode.prefValue).apply()
        _internationalRoutingMode.value = mode
    }

    fun getLanguageOverride(context: Context): AppLanguageOverride {
        val raw = prefs(context).getString(KEY_APP_LANGUAGE, null)
        return AppLanguageOverride.fromPref(raw).also { _languageOverride.value = it }
    }

    fun setLanguageOverride(context: Context, override: AppLanguageOverride) {
        prefs(context).edit().putString(KEY_APP_LANGUAGE, override.prefValue).apply()
        _languageOverride.value = override
        AppLocalization.configure(context)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

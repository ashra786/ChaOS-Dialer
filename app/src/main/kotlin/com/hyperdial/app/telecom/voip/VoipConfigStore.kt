package com.hyperdial.app.telecom.voip

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoipConfig(
    val enabled: Boolean = false,
    val primaryServerUrl: String = "",
    val fallbackServerUrl: String = "",
    val userId: String = "",
    val displayName: String = "",
    val sessionToken: String = "",
    val linkedPhoneHash: String = "",
    val linkedPhoneDisplay: String = "",
    val recoveryPinHash: String = "",
    val isProfileLocked: Boolean = false
) {
    val isConfigured: Boolean
        get() = enabled &&
            VoipPhoneHashHelper.normalizeServerBaseUrl(primaryServerUrl).isNotEmpty() &&
            userId.isNotBlank() &&
            sessionToken.isNotBlank()

    fun candidateServerUrls(): List<String> = buildList {
        val p = VoipPhoneHashHelper.normalizeServerBaseUrl(primaryServerUrl)
        val f = VoipPhoneHashHelper.normalizeServerBaseUrl(fallbackServerUrl)
        if (p.isNotEmpty()) add(p)
        if (f.isNotEmpty() && f != p) add(f)
    }
}

/**
 * Local storage for optional Phase 4 self-hosted WebRTC configuration.
 * Disabled by default (`enabled = false`, empty URLs) so existing users never make
 * network calls or get microphone permission prompts until they opt in.
 */
object VoipConfigStore {
    const val DEFAULT_SIGNALING_SERVER_URL = "https://chaos-dialer.onrender.com"
    const val DEFAULT_FALLBACK_SERVER_URL = ""

    private const val PREFS_NAME = "chaos_voip_prefs"
    private const val KEY_ENABLED = "voip_enabled"
    private const val KEY_PRIMARY_URL = "voip_primary_server_url"
    private const val KEY_FALLBACK_URL = "voip_fallback_server_url"
    private const val KEY_USER_ID = "voip_user_id"
    private const val KEY_DISPLAY_NAME = "voip_display_name"
    private const val KEY_SESSION_TOKEN = "voip_session_token"
    private const val KEY_PHONE_HASH = "voip_phone_hash"
    private const val KEY_PHONE_DISPLAY = "voip_phone_display"
    private const val KEY_RECOVERY_PIN_HASH = "voip_recovery_pin_hash"
    private const val KEY_PROFILE_LOCKED = "voip_profile_locked"

    private val _config = MutableStateFlow(VoipConfig())
    val config: StateFlow<VoipConfig> = _config.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedPrimary = prefs.getString(KEY_PRIMARY_URL, "").orEmpty()
        val savedFallback = prefs.getString(KEY_FALLBACK_URL, "").orEmpty()
        val defaultPrimary = VoipPhoneHashHelper.normalizeServerBaseUrl(DEFAULT_SIGNALING_SERVER_URL)
        val defaultFallback = VoipPhoneHashHelper.normalizeServerBaseUrl(DEFAULT_FALLBACK_SERVER_URL)

        _config.value = VoipConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, defaultPrimary.isNotEmpty()),
            primaryServerUrl = savedPrimary.ifBlank { defaultPrimary },
            fallbackServerUrl = savedFallback.ifBlank { defaultFallback },
            userId = prefs.getString(KEY_USER_ID, "").orEmpty(),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            sessionToken = prefs.getString(KEY_SESSION_TOKEN, "").orEmpty(),
            linkedPhoneHash = prefs.getString(KEY_PHONE_HASH, "").orEmpty(),
            linkedPhoneDisplay = prefs.getString(KEY_PHONE_DISPLAY, "").orEmpty(),
            recoveryPinHash = prefs.getString(KEY_RECOVERY_PIN_HASH, "").orEmpty(),
            isProfileLocked = prefs.getBoolean(KEY_PROFILE_LOCKED, false)
        )
    }

    fun generateDefaultUserId(seedHex: String = java.util.UUID.randomUUID().toString()): String {
        val clean = seedHex.lowercase().filter { it in 'a'..'f' || it in '0'..'9' }.take(12)
        return "chaos_${clean.padEnd(6, '0')}"
    }

    fun hasBuiltInDefaultServer(): Boolean =
        VoipPhoneHashHelper.normalizeServerBaseUrl(DEFAULT_SIGNALING_SERVER_URL).isNotEmpty()

    fun save(context: Context, updated: VoipConfig) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, updated.enabled)
            .putString(KEY_PRIMARY_URL, updated.primaryServerUrl.trim())
            .putString(KEY_FALLBACK_URL, updated.fallbackServerUrl.trim())
            .putString(KEY_USER_ID, updated.userId.trim())
            .putString(KEY_DISPLAY_NAME, updated.displayName.trim())
            .putString(KEY_SESSION_TOKEN, updated.sessionToken.trim())
            .putString(KEY_PHONE_HASH, updated.linkedPhoneHash.trim())
            .putString(KEY_PHONE_DISPLAY, updated.linkedPhoneDisplay.trim())
            .putString(KEY_RECOVERY_PIN_HASH, updated.recoveryPinHash.trim())
            .putBoolean(KEY_PROFILE_LOCKED, updated.isProfileLocked)
            .apply()
        _config.value = updated
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        save(context, _config.value.copy(enabled = enabled))
    }

    fun isReady(): Boolean = _config.value.isConfigured
}

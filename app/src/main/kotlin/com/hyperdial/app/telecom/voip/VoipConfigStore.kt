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
    val linkedPhoneHash: String = ""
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
    private const val PREFS_NAME = "chaos_voip_prefs"
    private const val KEY_ENABLED = "voip_enabled"
    private const val KEY_PRIMARY_URL = "voip_primary_server_url"
    private const val KEY_FALLBACK_URL = "voip_fallback_server_url"
    private const val KEY_USER_ID = "voip_user_id"
    private const val KEY_DISPLAY_NAME = "voip_display_name"
    private const val KEY_SESSION_TOKEN = "voip_session_token"
    private const val KEY_PHONE_HASH = "voip_phone_hash"

    private val _config = MutableStateFlow(VoipConfig())
    val config: StateFlow<VoipConfig> = _config.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _config.value = VoipConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            primaryServerUrl = prefs.getString(KEY_PRIMARY_URL, "").orEmpty(),
            fallbackServerUrl = prefs.getString(KEY_FALLBACK_URL, "").orEmpty(),
            userId = prefs.getString(KEY_USER_ID, "").orEmpty(),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            sessionToken = prefs.getString(KEY_SESSION_TOKEN, "").orEmpty(),
            linkedPhoneHash = prefs.getString(KEY_PHONE_HASH, "").orEmpty()
        )
    }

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
            .apply()
        _config.value = updated
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        save(context, _config.value.copy(enabled = enabled))
    }

    fun isReady(): Boolean = _config.value.isConfigured
}

package com.hyperdial.app.telecom.voip

import com.hyperdial.app.data.util.CountryDialingHelper
import java.security.MessageDigest

enum class VoipMediaType(val wireValue: String) {
    AUDIO("AUDIO"),
    VIDEO("VIDEO");

    companion object {
        fun fromWire(raw: String?): VoipMediaType =
            if (raw.equals("VIDEO", ignoreCase = true)) VIDEO else AUDIO
    }
}

enum class VoipCallPhase {
    IDLE,
    CONNECTING,
    RINGING_OUT,
    RINGING_IN,
    ACTIVE,
    ENDED
}

data class TurnServerConfig(
    val username: String,
    val password: String,
    val ttlSeconds: Int,
    val uris: List<String>
)

data class VoipLookupResult(
    val found: Boolean,
    val userId: String,
    val online: Boolean
)

data class VoipRegisterResult(
    val userId: String,
    val displayName: String,
    val sessionToken: String
)

data class VoipSignalEnvelope(
    val type: String,
    val callId: String = "",
    val from: String = "",
    val to: String = "",
    val mediaType: VoipMediaType = VoipMediaType.AUDIO,
    val payloadJson: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class VoipCallUiState(
    val phase: VoipCallPhase = VoipCallPhase.IDLE,
    val callId: String = "",
    val peerUserId: String = "",
    val peerDisplayNumber: String = "",
    val mediaType: VoipMediaType = VoipMediaType.AUDIO,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val statusMessage: String = ""
)

/**
 * Pure-Kotlin helper matching Phase 3 `server/signaling/main.go`.
 * Produces a 64-char lowercase salted SHA-256 hex digest of an E.164 phone number
 * so raw phone numbers or contact books are never sent in plaintext.
 */
object VoipPhoneHashHelper {
    private const val DOMAIN_PREFIX = "chaos-dialer-voip-v1:"

    fun hashInternationalDigits(rawNumber: String, countryIso: String?): String {
        val canonical = CountryDialingHelper.toInternationalDigits(rawNumber, countryIso)
        if (canonical.isEmpty()) return ""
        val input = "$DOMAIN_PREFIX$canonical".toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256")
            .digest(input)
            .joinToString("") { "%02x".format(it) }
    }

    fun normalizeServerBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            ""
        }
    }

    fun toWebSocketUrl(baseUrl: String): String {
        val clean = normalizeServerBaseUrl(baseUrl)
        if (clean.isEmpty()) return ""
        val wsBase = when {
            clean.startsWith("https://", ignoreCase = true) -> "wss://" + clean.substring(8)
            clean.startsWith("http://", ignoreCase = true) -> "ws://" + clean.substring(7)
            else -> return ""
        }
        return "$wsBase/ws"
    }
}

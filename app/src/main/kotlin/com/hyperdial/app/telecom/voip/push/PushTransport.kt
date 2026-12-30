package com.hyperdial.app.telecom.voip.push

enum class PushProviderKind(val wireValue: String) {
    NONE("NONE"),
    FCM("FCM"),
    UNIFIED_PUSH("UNIFIED_PUSH"),
    MIPUSH("MIPUSH"),
    HMS("HMS"),
    OPPO("OPPO"),
    VIVO("VIVO"),
    HONOR("HONOR")
}

data class PushWakeEvent(
    val callId: String,
    val callerId: String,
    val mediaType: String
)

/**
 * Pluggable wake-up transport interface keeping ChaOS Dialer free of mandatory
 * Google Play Services. Implementations can wrap FCM (global GMS), UnifiedPush
 * (de-Googled), or China OEM push SDKs (MiPush / HMS / OPPO / Vivo / Honor).
 */
interface PushTransport {
    val kind: PushProviderKind
    suspend fun currentToken(): String?
    fun onWakeSignal(event: PushWakeEvent)
}

class NoOpPushTransport : PushTransport {
    override val kind: PushProviderKind = PushProviderKind.NONE
    override suspend fun currentToken(): String? = null
    override fun onWakeSignal(event: PushWakeEvent) = Unit
}

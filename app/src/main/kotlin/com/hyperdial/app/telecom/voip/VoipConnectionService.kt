package com.hyperdial.app.telecom.voip

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

/**
 * Self-managed Android Telecom ConnectionService for opt-in international WebRTC calls.
 * Lets Android coordinate audio focus, Bluetooth routing, and incoming SIM call priority
 * cleanly without touching carrier SIM/ViLTE calls.
 */
class VoipConnectionService : ConnectionService() {

    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val conn = VoipConnection(isIncoming = false)
        request?.address?.let { conn.setAddress(it, TelecomManager.PRESENTATION_ALLOWED) }
        conn.setDialing()
        activeConnection = conn
        return conn
    }

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val conn = VoipConnection(isIncoming = true)
        request?.address?.let { conn.setAddress(it, TelecomManager.PRESENTATION_ALLOWED) }
        conn.setRinging()
        activeConnection = conn
        return conn
    }

    override fun onCreateOutgoingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        activeConnection = null
    }

    override fun onCreateIncomingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        activeConnection = null
    }

    companion object {
        private const val ACCOUNT_ID = "chaos_dialer_webrtc"

        @Volatile
        var activeConnection: VoipConnection? = null
            private set

        fun phoneAccountHandle(context: Context): PhoneAccountHandle =
            PhoneAccountHandle(
                ComponentName(context.applicationContext, VoipConnectionService::class.java),
                ACCOUNT_ID
            )

        fun registerSelfManagedAccount(context: Context) {
            runCatching {
                val tm = context.getSystemService(TelecomManager::class.java) ?: return
                val account = PhoneAccount.builder(phoneAccountHandle(context), "ChaOS Internet Call")
                    .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
                    .build()
                tm.registerPhoneAccount(account)
            }
        }

        fun buildCallUri(peerId: String): Uri = Uri.fromParts("sip", peerId, null)
    }
}

class VoipConnection(private val isIncoming: Boolean) : Connection() {

    init {
        connectionProperties = PROPERTY_SELF_MANAGED
        audioModeIsVoip = true
        connectionCapabilities = CAPABILITY_MUTE or CAPABILITY_HOLD or CAPABILITY_SUPPORT_HOLD
    }

    override fun onAnswer() {
        setActive()
        VoipCallController.onSystemAnswer()
    }

    override fun onReject() {
        setDisconnected(DisconnectCause(DisconnectCause.REJECTED))
        destroy()
        VoipCallController.hangUp()
    }

    override fun onDisconnect() {
        setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
        destroy()
        VoipCallController.hangUp()
    }

    override fun onAbort() {
        setDisconnected(DisconnectCause(DisconnectCause.CANCELED))
        destroy()
        VoipCallController.hangUp()
    }

    override fun onShowIncomingCallUi() {
        // Call UI is driven by VoipCallController.uiState / InCallActivity integration.
    }
}

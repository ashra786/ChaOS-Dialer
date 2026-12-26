package com.hyperdial.app.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ANSWER -> CallManager.answerIncomingCall()
            ACTION_DECLINE -> CallManager.declineOrEndPrimaryCall()
            ACTION_HANGUP -> CallManager.declineOrEndPrimaryCall()
            ACTION_TOGGLE_MUTE -> CallManager.toggleMute()
            ACTION_TOGGLE_SPEAKER -> CallManager.toggleSpeaker()
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.hyperdial.app.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE = "com.hyperdial.app.ACTION_DECLINE_CALL"
        const val ACTION_HANGUP = "com.hyperdial.app.ACTION_HANGUP_CALL"
        const val ACTION_TOGGLE_MUTE = "com.hyperdial.app.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.hyperdial.app.ACTION_TOGGLE_SPEAKER"
    }
}

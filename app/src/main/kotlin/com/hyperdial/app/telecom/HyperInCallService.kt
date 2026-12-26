package com.hyperdial.app.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

/**
 * System-bound Telecom InCallService for HyperDial (ROLE_DIALER).
 * Strictly provides call UI and controls only — zero audio capture or call recording.
 */
class HyperInCallService : InCallService() {

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallManager.onCallAdded(this, call)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallManager.onCallRemoved(call)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        CallManager.onServiceUnbound()
        return super.onUnbind(intent)
    }
}

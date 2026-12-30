package com.hyperdial.app.telecom

import android.content.Context
import android.telecom.PhoneAccountHandle
import android.telecom.VideoProfile
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class InternationalCallRequest(
    val decision: CallRouteDecision,
    val phoneAccountHandle: PhoneAccountHandle? = null,
    val videoState: Int = VideoProfile.STATE_AUDIO_ONLY
)

/**
 * Single dispatch gate used by dialpad, quick dial, Recents, and Contact Details.
 * - Emergency, MMI/USSD, domestic Voice/ViLTE, and ALWAYS_SIM go straight to PermissionsHelper.placeCall().
 * - Genuine international numbers trigger the global InternationalCallSheet host mounted in HyperDialNavHost.
 */
object InternationalCallDispatch {

    private val _pendingRequest = MutableStateFlow<InternationalCallRequest?>(null)
    val pendingRequest: StateFlow<InternationalCallRequest?> = _pendingRequest.asStateFlow()

    fun requestCall(
        context: Context,
        rawNumber: String,
        phoneAccountHandle: PhoneAccountHandle? = null,
        videoState: Int = VideoProfile.STATE_AUDIO_ONLY
    ): Boolean {
        val mode = DialerPreferences.internationalRoutingMode.value
        val decision = InternationalCallRouter.evaluateWithContext(context, rawNumber, mode)

        if (!decision.shouldShowHandoffSheet) {
            return PermissionsHelper.placeCall(
                context = context,
                rawNumber = rawNumber,
                phoneAccountHandle = phoneAccountHandle,
                videoState = videoState
            )
        }

        _pendingRequest.value = InternationalCallRequest(
            decision = decision,
            phoneAccountHandle = phoneAccountHandle,
            videoState = videoState
        )
        return true
    }

    fun proceedWithSim(context: Context, request: InternationalCallRequest): Boolean {
        _pendingRequest.value = null
        return PermissionsHelper.placeCall(
            context = context,
            rawNumber = request.decision.rawNumber,
            phoneAccountHandle = request.phoneAccountHandle,
            videoState = request.videoState
        )
    }

    fun dismiss() {
        _pendingRequest.value = null
    }
}

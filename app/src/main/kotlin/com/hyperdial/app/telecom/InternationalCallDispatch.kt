package com.hyperdial.app.telecom

import android.content.Context
import android.telecom.PhoneAccountHandle
import android.telecom.VideoProfile
import android.widget.Toast
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.InternationalRoutingMode
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipConfigStore
import com.hyperdial.app.telecom.voip.VoipMediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class InternationalCallRequest(
    val decision: CallRouteDecision,
    val phoneAccountHandle: PhoneAccountHandle? = null,
    val videoState: Int = VideoProfile.STATE_AUDIO_ONLY
)

/**
 * Single dispatch gate used by dialpad, quick dial, Recents, and Contact Details.
 * - Emergency, MMI/USSD, domestic Voice/ViLTE, roaming home/visited numbers, and ALWAYS_SIM
 *   go straight to offline SIM via PermissionsHelper.placeCall().
 * - In AUTO mode when WebRTC is configured, checks if the international peer is online on
 *   ChaOS Dialer and places a direct free WebRTC call automatically (falling back cleanly to
 *   the region-aware InternationalCallSheet + SIM option if not reachable).
 */
object InternationalCallDispatch {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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

        // Validate country-code digit count (e.g. +91 India requires 10 national digits)
        val validation = InternationalCallRouter.validateDialedNumber(
            rawNumber = rawNumber,
            homeCountryIso = decision.homeCountryIso,
            isEmergency = decision.route == CallRoute.SIM_EMERGENCY
        )
        if (!validation.isValid) {
            Toast.makeText(
                context,
                validation.errorMessage ?: "Invalid phone number",
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        if (!decision.shouldShowHandoffSheet) {
            return PermissionsHelper.placeCall(
                context = context,
                rawNumber = rawNumber,
                phoneAccountHandle = phoneAccountHandle,
                videoState = videoState
            )
        }

        val request = InternationalCallRequest(
            decision = decision,
            phoneAccountHandle = phoneAccountHandle,
            videoState = videoState
        )

        if (mode == InternationalRoutingMode.AUTO && VoipConfigStore.isReady()) {
            val appCtx = context.applicationContext
            scope.launch {
                val found = withTimeoutOrNull(2500L) {
                    VoipCallController.lookupByNumber(decision.rawNumber, decision.homeCountryIso)
                }
                if (found != null && found.found && found.online && found.userId.isNotBlank() &&
                    VoipCallController.hasMediaPermissions(appCtx, VoipMediaType.AUDIO)
                ) {
                    VoipCallController.startOutgoingCall(
                        peerUserId = found.userId,
                        peerDisplayNumber = decision.rawNumber,
                        mediaType = VoipMediaType.AUDIO,
                        onFailure = { _pendingRequest.value = request }
                    )
                } else {
                    _pendingRequest.value = request
                }
            }
            return true
        }

        _pendingRequest.value = request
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

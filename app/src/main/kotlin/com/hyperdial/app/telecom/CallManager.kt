package com.hyperdial.app.telecom

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.Connection.VideoProvider
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.VideoProfile
import android.view.Surface
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.hyperdial.app.HyperDialApp
import com.hyperdial.app.InCallActivity
import com.hyperdial.app.R
import com.hyperdial.app.data.model.ActiveCallInfo
import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.model.CameraLensOption
import com.hyperdial.app.data.model.InCallUiState
import com.hyperdial.app.data.model.VideoUpgradeRequest
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.CallerIdentity
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.AnswerVibrateMode
import com.hyperdial.app.data.util.CallWaitingNotifyMode
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.data.util.SpamDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.UUID
import kotlin.math.abs

object CallManager {

    private const val NOTIFICATION_ID = 4401
    private const val ZOOM_THROTTLE_MS = 60L
    private const val ZOOM_MIN_DELTA = 0.04f

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var appContext: Context? = null
    private var contactsRepository: ContactsRepository? = null
    private var callLogRepository: CallLogRepository? = null
    private var cameraLensHelper: CameraLensHelper? = null
    private var serviceRef: WeakReference<InCallService>? = null

    private val activeCalls = LinkedHashMap<String, Call>()
    private val callIds = HashMap<Call, String>()
    private val identityCache = HashMap<String, CallerIdentity>()
    private val cachedCarrierNames = HashMap<String, String>()
    private val callCallbacks = HashMap<Call, Call.Callback>()
    private val fallbackConnectTimes = HashMap<String, Long>()

    private var attachedVideoCall: InCallService.VideoCall? = null
    private var attachedVideoCallback: InCallService.VideoCall.Callback? = null
    private var remoteDisplaySurface: Surface? = null
    private var localPreviewSurface: Surface? = null
    private var cachedLenses: List<CameraLensOption> = emptyList()
    private var deviceOrientationDegrees: Int = 0
    private var clearNoticeJob: Job? = null
    private var zoomDispatchJob: Job? = null
    private var pendingZoomValue: Float = 1f
    private var lastSentZoom: Float = 1f
    private var lastSentZoomTimeMs: Long = 0L
    private var imsZoomSupported: Boolean? = null
    private var imsMaxZoom: Float? = null

    private var durationTickerJob: Job? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private var sensorController: CallSensorController? = null
    private var waitingToneJob: Job? = null
    private var autoRedialJob: Job? = null
    private var autoRedialAttempts = 0
    private var lastOutgoingNumber: String? = null
    private val lastCallStates = HashMap<String, Int>()
    private val dndBypassReasons = HashMap<String, String>()
    private var dndOverrideRingtone: Ringtone? = null
    private var fakeCallInfo: ActiveCallInfo? = null
    private var fakeRingtone: Ringtone? = null
    private var fakeDismissJob: Job? = null

    private val _uiState = MutableStateFlow(InCallUiState())
    val uiState: StateFlow<InCallUiState> = _uiState.asStateFlow()

    fun initialize(
        context: Context,
        repository: ContactsRepository,
        callLogRepo: CallLogRepository? = null
    ) {
        appContext = context.applicationContext
        contactsRepository = repository
        callLogRepository = callLogRepo
        cameraLensHelper = CameraLensHelper(context.applicationContext)
        sensorController = CallSensorController(
            context = context.applicationContext,
            scope = scope,
            onAutoAnswer = { answerIncomingCall(asVideo = false) },
            onAutoSilence = {},
            onAutoMute = {
                serviceRef?.get()?.setMuted(true)
            },
            onAutoHold = {
                val primary = pickPrimaryCall() ?: return@CallSensorController
                if (getCallState(primary) == Call.STATE_ACTIVE) {
                    primary.hold()
                }
            },
            onAutoUnhold = {
                val primary = pickPrimaryCall() ?: return@CallSensorController
                if (getCallState(primary) == Call.STATE_HOLDING) {
                    primary.unhold()
                }
            },
            onStatusNotice = { notice ->
                if (notice == null) {
                    clearVideoNotice()
                } else {
                    postVideoNotice(notice)
                }
            }
        )
    }

    fun onServiceUnbound() {
        serviceRef = null
        detachVideoCall()
        cleanupVideoHardware()
        sensorController?.stop()
        releaseProximityLock()
    }

    fun onCallAdded(service: InCallService, call: Call) {
        // Real call always wins: immediately dismiss any active fake escape call
        if (fakeCallInfo != null) {
            dismissFakeCallImmediately()
        }
        serviceRef = WeakReference(service)
        val id = callIds.getOrPut(call) { UUID.randomUUID().toString() }
        activeCalls[id] = call
        val initialState = getCallState(call)
        lastCallStates[id] = initialState
        if (initialState == Call.STATE_DIALING || initialState == Call.STATE_CONNECTING) {
            val num = extractCallNumber(call)
            if (num.isNotBlank() && num != lastOutgoingNumber) {
                lastOutgoingNumber = num
                autoRedialAttempts = 0
            }
            autoRedialJob?.cancel()
            autoRedialJob = null
        } else if (initialState == Call.STATE_RINGING && activeCalls.size >= 2) {
            handleCallWaitingAlert()
        }

        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                val prevState = lastCallStates.put(id, state)
                if (state == Call.STATE_ACTIVE) {
                    if (!fallbackConnectTimes.containsKey(id)) {
                        fallbackConnectTimes[id] = System.currentTimeMillis()
                    }
                    stopCallWaitingAlert()
                    stopDndOverrideRingtone()
                    autoRedialAttempts = 0
                    if (prevState == Call.STATE_DIALING || prevState == Call.STATE_CONNECTING) {
                        vibrateOnCallAnswered()
                    }
                } else if (state == Call.STATE_DISCONNECTED) {
                    stopCallWaitingAlert()
                    stopDndOverrideRingtone()
                    maybeScheduleAutoRedial(call)
                }
                refreshState()
                updateNotificationAndWakeLock()
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                refreshState()
                updateNotificationAndWakeLock()
            }

            override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
                refreshState()
            }

            override fun onVideoCallChanged(call: Call, videoCall: InCallService.VideoCall?) {
                if (call === pickPrimaryCall()) {
                    attachVideoCall(videoCall)
                }
                refreshState()
            }
        }
        callCallbacks[call] = callback
        call.registerCallback(callback)
        if (call === pickPrimaryCall()) {
            attachVideoCall(call.videoCall)
        }

        val rawNumber = extractCallNumber(call)
        val isIncoming = getCallState(call) == Call.STATE_RINGING
        if (isIncoming) {
            // Check fast blocklist rules synchronously first; stranger check waits for contact lookup
            val earlyBlock = evaluateCallBlocklist(call, rawNumber, isSavedContact = true)
            if (earlyBlock != null && earlyBlock != BlockReason.STRANGER) {
                rejectBlockedCall(call, rawNumber, cachedName = null)
                return
            }
            val (shouldBypass, bypassReason) = PowerFeaturesStore.recordIncomingAndCheckDndBypass(rawNumber)
            if (shouldBypass && !bypassReason.isNullOrBlank()) {
                dndBypassReasons[id] = bypassReason
                maybePlayDndOverrideRingtone()
            }
        }

        if (rawNumber.isNotBlank() && !identityCache.containsKey(id)) {
            scope.launch {
                val identity = contactsRepository?.lookupCallerIdentity(rawNumber)
                if (identity != null) {
                    identityCache[id] = identity
                    refreshState()
                    updateNotificationAndWakeLock()
                } else {
                    // Fallback: auto-detect previously captured carrier/CNAP name for unknown numbers
                    val cnapName = callLogRepository?.lookupCachedCallerName(rawNumber)
                    if (!cnapName.isNullOrBlank()) {
                        cachedCarrierNames[id] = cnapName
                        refreshState()
                        updateNotificationAndWakeLock()
                    }
                    if (isIncoming && activeCalls.containsKey(id) && getCallState(call) == Call.STATE_RINGING) {
                        val strangerBlock = evaluateCallBlocklist(call, rawNumber, isSavedContact = false)
                        if (strangerBlock != null) {
                            rejectBlockedCall(call, rawNumber, cachedName = cnapName)
                        }
                    }
                }
            }
        } else if (isIncoming && identityCache[id] == null) {
            val strangerBlock = evaluateCallBlocklist(call, rawNumber, isSavedContact = false)
            if (strangerBlock != null) {
                rejectBlockedCall(call, rawNumber, cachedName = null)
                return
            }
        }

        refreshState()
        updateNotificationAndWakeLock()
        launchInCallActivityIfNeeded()
    }

    fun onCallRemoved(call: Call) {
        callCallbacks.remove(call)?.let { call.unregisterCallback(it) }
        val id = callIds.remove(call)
        if (id != null) {
            activeCalls.remove(id)
            identityCache.remove(id)
            cachedCarrierNames.remove(id)
            fallbackConnectTimes.remove(id)
            lastCallStates.remove(id)
            dndBypassReasons.remove(id)
        }
        stopCallWaitingAlert()
        if (activeCalls.values.none { getCallState(it) == Call.STATE_RINGING }) {
            stopDndOverrideRingtone()
        }
        val nextPrimary = pickPrimaryCall()
        if (nextPrimary == null) {
            detachVideoCall()
            cleanupVideoHardware()
            _uiState.update {
                it.copy(
                    incomingVideoRequest = null,
                    isOutgoingVideoRequestPending = false,
                    isCameraMuted = false,
                    isTorchOn = false,
                    isLowLightDetected = false,
                    currentZoom = 1f
                )
            }
        } else {
            attachVideoCall(nextPrimary.videoCall)
        }
        refreshState()
        updateNotificationAndWakeLock()
    }

    @Suppress("DEPRECATION")
    fun onAudioStateChanged(audioState: CallAudioState) {
        _uiState.update { state ->
            state.copy(
                isMuted = audioState.isMuted,
                currentAudioRoute = audioState.route,
                supportedAudioRoutes = audioState.supportedRouteMask
            )
        }
        updateCallNotification()
        updateProximityWakeLock()
        val snap = _uiState.value
        sensorController?.updateCallState(
            phase = snap.primaryCall?.phase ?: CallPhase.IDLE,
            audioRoute = snap.currentAudioRoute,
            isVideoActive = snap.primaryCall?.isVideoActive == true,
            isMuted = snap.isMuted
        )
    }

    fun answerIncomingCall(asVideo: Boolean = false) {
        val fake = fakeCallInfo
        if (fake != null && activeCalls.isEmpty()) {
            stopFakeRingtone()
            fakeDismissJob?.cancel()
            val answered = fake.copy(
                phase = CallPhase.ACTIVE,
                connectTimeMs = System.currentTimeMillis()
            )
            fakeCallInfo = answered
            _uiState.update { it.copy(primaryCall = answered, durationSeconds = 0L) }
            startDurationTicker()
            return
        }
        val ringing = activeCalls.values.firstOrNull { getCallState(it) == Call.STATE_RINGING } ?: return
        stopDndOverrideRingtone()
        val targetVideoState = if (asVideo && VideoProfile.isVideo(ringing.details?.videoState ?: 0)) {
            VideoProfile.STATE_BIDIRECTIONAL
        } else {
            VideoProfile.STATE_AUDIO_ONLY
        }
        ringing.answer(targetVideoState)
        if (targetVideoState == VideoProfile.STATE_BIDIRECTIONAL) {
            enableSpeakerForVideo()
        } else {
            // Ensure proximity screen-off engages right away when answered and lifted to ear
            updateProximityWakeLock(forceEarpieceAssumed = true)
        }
    }

    fun requestUpgradeToVideo() {
        val primary = pickPrimaryCall() ?: return
        val videoCall = primary.videoCall ?: attachedVideoCall
        val info = buildCallInfo(primary)
        if (videoCall == null || (!info.supportsLocalVideo && !info.supportsRemoteVideo)) {
            postVideoNotice("Native video calling isn't supported by the other dialer or carrier")
            return
        }
        try {
            _uiState.update { it.copy(isOutgoingVideoRequestPending = true) }
            videoCall.sendSessionModifyRequest(VideoProfile(VideoProfile.STATE_BIDIRECTIONAL))
            postVideoNotice("Waiting for the other person to accept video...")
        } catch (_: Throwable) {
            _uiState.update { it.copy(isOutgoingVideoRequestPending = false) }
            postVideoNotice("Couldn't send video call request")
        }
    }

    fun acceptIncomingVideoRequest() {
        val req = _uiState.value.incomingVideoRequest ?: return
        val videoCall = pickPrimaryCall()?.videoCall ?: attachedVideoCall ?: return
        _uiState.update { it.copy(incomingVideoRequest = null, isCameraMuted = false) }
        try {
            videoCall.sendSessionModifyResponse(VideoProfile(req.requestedVideoState))
            enableSpeakerForVideo()
            bindActiveCameraToVideoCall()
        } catch (_: Throwable) {
            postVideoNotice("Unable to start video call")
        }
    }

    fun declineIncomingVideoRequest() {
        val videoCall = pickPrimaryCall()?.videoCall ?: attachedVideoCall
        _uiState.update { it.copy(incomingVideoRequest = null) }
        try {
            videoCall?.sendSessionModifyResponse(VideoProfile(VideoProfile.STATE_AUDIO_ONLY))
        } catch (_: Throwable) {
            // Keep continuing as voice call
        }
        postVideoNotice("Video request declined — continuing voice call")
    }

    fun downgradeToVoiceCall() {
        val videoCall = pickPrimaryCall()?.videoCall ?: attachedVideoCall ?: return
        turnOffTorchSilently()
        cameraLensHelper?.stopLowLightMonitor()
        _uiState.update {
            it.copy(
                isCameraMuted = false,
                isTorchOn = false,
                isLowLightDetected = false,
                isOutgoingVideoRequestPending = false
            )
        }
        runCatching {
            videoCall.setCamera(null)
            videoCall.setPreviewSurface(null)
            videoCall.setDisplaySurface(null)
            videoCall.sendSessionModifyRequest(VideoProfile(VideoProfile.STATE_AUDIO_ONLY))
        }
    }

    fun setRemoteDisplaySurface(surface: Surface?) {
        remoteDisplaySurface = surface
        runCatching { attachedVideoCall?.setDisplaySurface(surface) }
    }

    fun setLocalPreviewSurface(surface: Surface?) {
        localPreviewSurface = surface
        val vc = attachedVideoCall ?: return
        runCatching { vc.setPreviewSurface(surface) }
        if (surface != null && _uiState.value.primaryCall?.isVideoActive == true && !_uiState.value.isCameraMuted) {
            bindActiveCameraToVideoCall()
        }
    }

    fun setDeviceOrientation(degrees: Int) {
        deviceOrientationDegrees = degrees
        runCatching { attachedVideoCall?.setDeviceOrientation(degrees) }
    }

    fun toggleCameraEnabled() {
        val nextMuted = !_uiState.value.isCameraMuted
        _uiState.update { it.copy(isCameraMuted = nextMuted) }
        val vc = attachedVideoCall ?: return
        if (nextMuted) {
            turnOffTorchSilently()
            runCatching { vc.setCamera(null) }
        } else {
            bindActiveCameraToVideoCall()
        }
    }

    fun switchFrontBackCamera() {
        ensureLensesLoaded()
        val targetFront = !_uiState.value.isFrontCameraActive
        val preferredLens = cachedLenses
            .filter { it.isFront == targetFront }
            .firstOrNull { it.isPrimary }
            ?: cachedLenses.firstOrNull { it.isFront == targetFront }
            ?: return
        selectCameraLens(preferredLens)
    }

    fun selectCameraLens(lens: CameraLensOption) {
        if (lens.isFront) {
            turnOffTorchSilently()
            cameraLensHelper?.stopLowLightMonitor()
        } else {
            startLowLightMonitorIfRearVideo()
        }
        val torchCamId = if (!lens.isFront) {
            cameraLensHelper?.findFlashCameraId(lens.cameraId)
        } else {
            null
        }
        resetZoomSessionState()
        val fallbackZoomMax = resolveLensZoomMax(lens)
        _uiState.update { state ->
            state.copy(
                selectedCameraId = lens.cameraId,
                isFrontCameraActive = lens.isFront,
                isCameraMuted = false,
                currentZoom = 1f,
                zoomMax = fallbackZoomMax,
                isZoomSupported = fallbackZoomMax > 1.05f,
                isTorchSupported = torchCamId != null,
                isTorchOn = if (lens.isFront) false else state.isTorchOn,
                isLowLightDetected = if (lens.isFront) false else state.isLowLightDetected
            )
        }
        runCatching {
            val vc = attachedVideoCall ?: return@runCatching
            vc.setCamera(lens.cameraId)
            vc.setDeviceOrientation(deviceOrientationDegrees)
            dispatchVideoZoom(vc, 1f)
            localPreviewSurface?.let { vc.setPreviewSurface(it) }
        }
    }

    /**
     * Coalesces continuous zoom drag events into throttled Binder IPC calls off the main thread
     * so vendor IMS VT never builds up a command backlog.
     */
    fun setZoom(zoomValue: Float, immediate: Boolean = false) {
        val state = _uiState.value
        if (!state.isZoomSupported || !zoomValue.isFinite()) return
        val maxZoom = state.zoomMax.coerceAtLeast(1f)
        val clamped = zoomValue.coerceIn(1f, maxZoom)
        pendingZoomValue = clamped

        val vc = attachedVideoCall ?: return
        val now = SystemClock.elapsedRealtime()
        val isBoundary = clamped <= 1.01f || clamped >= maxZoom - 0.01f

        if (immediate || (now - lastSentZoomTimeMs >= ZOOM_THROTTLE_MS &&
                (abs(clamped - lastSentZoom) >= ZOOM_MIN_DELTA || isBoundary))
        ) {
            zoomDispatchJob?.cancel()
            zoomDispatchJob = null
            if (immediate || abs(clamped - lastSentZoom) >= 0.01f) {
                lastSentZoom = clamped
                lastSentZoomTimeMs = now
                _uiState.update { it.copy(currentZoom = clamped) }
                dispatchVideoZoom(vc, clamped)
            }
            return
        }

        if (zoomDispatchJob?.isActive != true) {
            val waitMs = (ZOOM_THROTTLE_MS - (now - lastSentZoomTimeMs)).coerceAtLeast(16L)
            zoomDispatchJob = scope.launch {
                delay(waitMs)
                val latest = pendingZoomValue.coerceIn(1f, _uiState.value.zoomMax.coerceAtLeast(1f))
                val activeVc = attachedVideoCall
                if (activeVc != null && abs(latest - lastSentZoom) >= 0.01f) {
                    lastSentZoom = latest
                    lastSentZoomTimeMs = SystemClock.elapsedRealtime()
                    _uiState.update { it.copy(currentZoom = latest) }
                    dispatchVideoZoom(activeVc, latest)
                }
            }
        }
    }

    private fun dispatchVideoZoom(videoCall: InCallService.VideoCall, zoomValue: Float) {
        scope.launch(Dispatchers.Default) {
            runCatching { videoCall.setZoom(zoomValue) }
        }
    }

    private fun resetZoomSessionState() {
        zoomDispatchJob?.cancel()
        zoomDispatchJob = null
        pendingZoomValue = 1f
        lastSentZoom = 1f
        lastSentZoomTimeMs = 0L
        imsZoomSupported = null
        imsMaxZoom = null
    }

    private fun resolveLensZoomMax(lens: CameraLensOption?): Float {
        if (lens == null) return 1f
        // Prefer CameraCharacteristics CONTROL_ZOOM_RATIO_RANGE upper bound (maxZoomRatio)
        // which already falls back to SCALER_AVAILABLE_MAX_DIGITAL_ZOOM on Android 8-10.
        return lens.maxZoomRatio.takeIf { it.isFinite() && it >= 1f }
            ?: lens.maxDigitalZoom.takeIf { it.isFinite() && it >= 1f }
            ?: 1f
    }

    fun toggleTorch() {
        val helper = cameraLensHelper ?: return
        if (_uiState.value.isFrontCameraActive) {
            postVideoNotice("Switch to the rear camera to use the torch")
            return
        }
        val flashId = helper.findFlashCameraId(_uiState.value.selectedCameraId)
        if (flashId == null) {
            postVideoNotice("Flashlight is unavailable on this camera")
            return
        }
        val target = !_uiState.value.isTorchOn
        helper.setTorchEnabled(flashId, target)
            .onSuccess { enabled ->
                _uiState.update { it.copy(isTorchOn = enabled) }
            }
            .onFailure { err ->
                postVideoNotice(err.message ?: "Torch unavailable while video call holds the camera")
            }
    }

    fun clearVideoNotice() {
        _uiState.update { it.copy(videoStatusNotice = null) }
    }

    private fun ensureLensesLoaded() {
        if (cachedLenses.isEmpty()) {
            cachedLenses = cameraLensHelper?.discoverCameraLenses().orEmpty()
        }
    }

    private fun attachVideoCall(videoCall: InCallService.VideoCall?) {
        if (attachedVideoCall === videoCall) return
        detachVideoCall()
        if (videoCall == null) return

        val callback = object : InCallService.VideoCall.Callback() {
            override fun onSessionModifyRequestReceived(videoProfile: VideoProfile) {
                val requestedState = videoProfile.videoState
                val currentlyVideo = _uiState.value.primaryCall?.isVideoActive == true
                if (VideoProfile.isVideo(requestedState) && !currentlyVideo) {
                    _uiState.update {
                        it.copy(
                            incomingVideoRequest = VideoUpgradeRequest(
                                requestedVideoState = requestedState,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    }
                    launchInCallActivityIfNeeded()
                } else if (!VideoProfile.isVideo(requestedState) && currentlyVideo) {
                    turnOffTorchSilently()
                    cameraLensHelper?.stopLowLightMonitor()
                    runCatching {
                        videoCall.sendSessionModifyResponse(VideoProfile(VideoProfile.STATE_AUDIO_ONLY))
                    }
                    postVideoNotice("Switched back to voice call")
                }
                refreshState()
            }

            override fun onSessionModifyResponseReceived(
                status: Int,
                requestedProfile: VideoProfile?,
                responseProfile: VideoProfile?
            ) {
                val responseState = responseProfile?.videoState ?: VideoProfile.STATE_AUDIO_ONLY
                _uiState.update { it.copy(isOutgoingVideoRequestPending = false) }
                if (status == VideoProvider.SESSION_MODIFY_REQUEST_SUCCESS &&
                    VideoProfile.isVideo(responseState)
                ) {
                    enableSpeakerForVideo()
                    bindActiveCameraToVideoCall()
                } else if (VideoProfile.isVideo(requestedProfile?.videoState ?: 0)) {
                    val reason = when (status) {
                        VideoProvider.SESSION_MODIFY_REQUEST_REJECTED_BY_REMOTE ->
                            "Video call request was declined — continuing voice call"
                        VideoProvider.SESSION_MODIFY_REQUEST_TIMED_OUT ->
                            "Video call request timed out"
                        else -> "Remote device doesn't support native video calling"
                    }
                    postVideoNotice(reason)
                }
                refreshState()
            }

            override fun onCallSessionEvent(event: Int) {
                when (event) {
                    VideoProvider.SESSION_EVENT_CAMERA_FAILURE ->
                        postVideoNotice("Camera couldn't be opened for video call")
                }
            }

            override fun onPeerDimensionsChanged(width: Int, height: Int) = Unit

            override fun onVideoQualityChanged(videoQuality: Int) = Unit

            override fun onCallDataUsageChanged(dataUsage: Long) = Unit

            override fun onCameraCapabilitiesChanged(cameraCapabilities: VideoProfile.CameraCapabilities?) {
                if (cameraCapabilities != null) {
                    val supported = cameraCapabilities.isZoomSupported
                    val capMax = if (supported) {
                        cameraCapabilities.maxZoom.takeIf { it.isFinite() && it >= 1f } ?: 1f
                    } else {
                        1f
                    }
                    imsZoomSupported = supported
                    imsMaxZoom = capMax
                    val effectiveMax = if (supported) capMax else 1f
                    val shouldClampNow = _uiState.value.currentZoom > effectiveMax
                    _uiState.update { state ->
                        state.copy(
                            isZoomSupported = supported && effectiveMax > 1.05f,
                            zoomMax = effectiveMax,
                            currentZoom = state.currentZoom.coerceIn(1f, effectiveMax)
                        )
                    }
                    if (shouldClampNow) {
                        lastSentZoom = effectiveMax
                        pendingZoomValue = effectiveMax
                        attachedVideoCall?.let { dispatchVideoZoom(it, effectiveMax) }
                    }
                }
            }
        }
        attachedVideoCall = videoCall
        attachedVideoCallback = callback
        runCatching { videoCall.registerCallback(callback) }
        cameraLensHelper?.startTorchMonitor { _, enabled ->
            if (!_uiState.value.isFrontCameraActive) {
                _uiState.update { it.copy(isTorchOn = enabled) }
            }
        }
        if (_uiState.value.primaryCall?.isVideoActive == true) {
            bindActiveCameraToVideoCall()
        }
    }

    private fun detachVideoCall() {
        resetZoomSessionState()
        val vc = attachedVideoCall
        val cb = attachedVideoCallback
        if (vc != null && cb != null) {
            runCatching { vc.unregisterCallback(cb) }
        }
        attachedVideoCall = null
        attachedVideoCallback = null
    }

    private fun bindActiveCameraToVideoCall() {
        val vc = attachedVideoCall ?: return
        ensureLensesLoaded()
        val chosen = cachedLenses.firstOrNull { it.cameraId == _uiState.value.selectedCameraId }
            ?: cachedLenses.firstOrNull { it.isFront && it.isPrimary }
            ?: cachedLenses.firstOrNull { it.isFront }
            ?: cachedLenses.firstOrNull()
        val torchCamId = if (chosen != null && !chosen.isFront) {
            cameraLensHelper?.findFlashCameraId(chosen.cameraId)
        } else {
            null
        }
        val activeZoomMax = imsMaxZoom?.takeIf { it.isFinite() && it >= 1f }
            ?: resolveLensZoomMax(chosen)
        val activeZoomSupported = imsZoomSupported?.let { it && activeZoomMax > 1.05f }
            ?: (activeZoomMax > 1.05f)
        _uiState.update {
            it.copy(
                availableLenses = cachedLenses,
                selectedCameraId = chosen?.cameraId,
                isFrontCameraActive = chosen?.isFront ?: true,
                isTorchSupported = torchCamId != null,
                isZoomSupported = activeZoomSupported,
                zoomMax = activeZoomMax,
                currentZoom = it.currentZoom.coerceIn(1f, activeZoomMax)
            )
        }
        runCatching {
            if (chosen != null) vc.setCamera(chosen.cameraId)
            vc.setDeviceOrientation(deviceOrientationDegrees)
            localPreviewSurface?.let { vc.setPreviewSurface(it) }
            remoteDisplaySurface?.let { vc.setDisplaySurface(it) }
        }
        if (chosen != null && !chosen.isFront) {
            startLowLightMonitorIfRearVideo()
        } else {
            cameraLensHelper?.stopLowLightMonitor()
        }
    }

    private fun startLowLightMonitorIfRearVideo() {
        cameraLensHelper?.startLowLightMonitor { isLow ->
            _uiState.update { it.copy(isLowLightDetected = isLow) }
        }
    }

    private fun turnOffTorchSilently() {
        val helper = cameraLensHelper ?: return
        if (!_uiState.value.isTorchOn) return
        val flashId = helper.findFlashCameraId(_uiState.value.selectedCameraId) ?: return
        helper.setTorchEnabled(flashId, false)
        _uiState.update { it.copy(isTorchOn = false) }
    }

    private fun cleanupVideoHardware() {
        turnOffTorchSilently()
        cameraLensHelper?.stopLowLightMonitor()
        cameraLensHelper?.stopTorchMonitor()
        remoteDisplaySurface = null
        localPreviewSurface = null
    }

    @Suppress("DEPRECATION")
    private fun enableSpeakerForVideo() {
        val service = serviceRef?.get() ?: return
        if (!_uiState.value.isBluetoothActive) {
            runCatching { service.setAudioRoute(CallAudioState.ROUTE_SPEAKER) }
        }
    }

    private fun postVideoNotice(message: String) {
        clearNoticeJob?.cancel()
        _uiState.update { it.copy(videoStatusNotice = message) }
        clearNoticeJob = scope.launch {
            delay(3600L)
            _uiState.update {
                if (it.videoStatusNotice == message) it.copy(videoStatusNotice = null) else it
            }
        }
    }

    fun declineOrEndPrimaryCall() {
        val fake = fakeCallInfo
        if (fake != null && activeCalls.isEmpty()) {
            stopFakeRingtone()
            stopDurationTicker()
            val ended = fake.copy(
                phase = CallPhase.DISCONNECTED,
                disconnectReason = if (fake.phase == CallPhase.RINGING_INCOMING) "Call declined" else "Call ended"
            )
            fakeCallInfo = ended
            _uiState.update { it.copy(primaryCall = ended) }
            fakeDismissJob?.cancel()
            fakeDismissJob = scope.launch {
                delay(900L)
                if (fakeCallInfo?.id == ended.id) {
                    fakeCallInfo = null
                    _uiState.update { it.copy(primaryCall = null, isMuted = false, durationSeconds = 0L) }
                }
            }
            return
        }
        val primary = pickPrimaryCall() ?: return
        val state = getCallState(primary)
        stopDndOverrideRingtone()
        if (state == Call.STATE_RINGING) {
            primary.reject(false, null)
        } else {
            primary.disconnect()
        }
    }

    fun declineWithMessage(message: String) {
        if (fakeCallInfo != null && activeCalls.isEmpty()) {
            declineOrEndPrimaryCall()
            return
        }
        val ringing = activeCalls.values.firstOrNull { getCallState(it) == Call.STATE_RINGING } ?: return
        stopDndOverrideRingtone()
        ringing.reject(true, message)
    }

    fun toggleMute() {
        if (fakeCallInfo != null && activeCalls.isEmpty()) {
            _uiState.update { it.copy(isMuted = !it.isMuted) }
            return
        }
        val service = serviceRef?.get() ?: return
        service.setMuted(!_uiState.value.isMuted)
    }

    @Suppress("DEPRECATION")
    fun toggleSpeaker() {
        if (fakeCallInfo != null && activeCalls.isEmpty()) {
            _uiState.update { state ->
                val next = if (state.currentAudioRoute == CallAudioState.ROUTE_SPEAKER) {
                    CallAudioState.ROUTE_EARPIECE
                } else {
                    CallAudioState.ROUTE_SPEAKER
                }
                state.copy(currentAudioRoute = next)
            }
            return
        }
        val service = serviceRef?.get() ?: return
        val current = _uiState.value.currentAudioRoute
        val target = if (current == CallAudioState.ROUTE_SPEAKER) {
            if (_uiState.value.isBluetoothAvailable) {
                CallAudioState.ROUTE_BLUETOOTH
            } else {
                CallAudioState.ROUTE_EARPIECE
            }
        } else {
            CallAudioState.ROUTE_SPEAKER
        }
        service.setAudioRoute(target)
    }

    @Suppress("DEPRECATION")
    fun setAudioRoute(routeMask: Int) {
        val service = serviceRef?.get() ?: return
        service.setAudioRoute(routeMask)
        _uiState.update { it.copy(currentAudioRoute = routeMask) }
        updateProximityWakeLock()
    }

    fun toggleHold() {
        val primary = pickPrimaryCall() ?: return
        val state = getCallState(primary)
        if (state == Call.STATE_HOLDING) {
            primary.unhold()
        } else if (state == Call.STATE_ACTIVE) {
            primary.hold()
        }
    }

    fun swapCalls() {
        val primary = pickPrimaryCall() ?: return
        val secondary = activeCalls.values.firstOrNull { it !== primary } ?: return
        if (getCallState(secondary) == Call.STATE_HOLDING) {
            secondary.unhold()
        } else if (getCallState(primary) == Call.STATE_ACTIVE) {
            primary.hold()
        }
    }

    fun mergeConference() {
        val primary = pickPrimaryCall() ?: return
        val confTarget = primary.conferenceableCalls.firstOrNull() ?: return
        primary.conference(confTarget)
    }

    fun playDtmfTone(digit: Char) {
        val primary = pickPrimaryCall() ?: return
        primary.playDtmfTone(digit)
        _uiState.update { it.copy(dtmfDigits = (it.dtmfDigits + digit).takeLast(24)) }
        val durationMs = DialerPreferences.dtmfToneLength.value.durationMs
        scope.launch {
            delay(durationMs)
            runCatching { primary.stopDtmfTone() }
        }
    }

    private fun vibrateOnCallAnswered() {
        val mode = DialerPreferences.answerVibrateMode.value
        if (mode == AnswerVibrateMode.NONE) return
        val ctx = appContext ?: return
        val durationMs = if (mode == AnswerVibrateMode.LIGHT) 30L else 75L
        val amplitude = if (mode == AnswerVibrateMode.LIGHT) 100 else VibrationEffect.DEFAULT_AMPLITUDE
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        }
    }

    private fun handleCallWaitingAlert() {
        if (!DialerPreferences.callWaitingEnabled.value) return
        val mode = DialerPreferences.callWaitingNotifyMode.value
        val ctx = appContext ?: return
        stopCallWaitingAlert()
        waitingToneJob = scope.launch {
            val toneGen = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70) }.getOrNull()
            try {
                when (mode) {
                    CallWaitingNotifyMode.CONTINUOUS_SOUND -> {
                        while (isActive && activeCalls.values.any { getCallState(it) == Call.STATE_RINGING }) {
                            toneGen?.startTone(ToneGenerator.TONE_SUP_CALL_WAITING, 320)
                            delay(2400L)
                        }
                    }
                    CallWaitingNotifyMode.TWICE_SOUND -> {
                        repeat(2) {
                            if (!isActive) return@launch
                            toneGen?.startTone(ToneGenerator.TONE_SUP_CALL_WAITING, 320)
                            delay(1400L)
                        }
                    }
                    CallWaitingNotifyMode.TWICE_SOUND_AND_VIBRATE -> {
                        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
                        } else {
                            @Suppress("DEPRECATION")
                            ctx.getSystemService(Vibrator::class.java)
                        }
                        repeat(2) {
                            if (!isActive) return@launch
                            toneGen?.startTone(ToneGenerator.TONE_SUP_CALL_WAITING, 320)
                            runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    vibrator?.vibrate(VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE))
                                } else {
                                    @Suppress("DEPRECATION")
                                    vibrator?.vibrate(120L)
                                }
                            }
                            delay(1400L)
                        }
                    }
                }
            } finally {
                runCatching { toneGen?.release() }
            }
        }
    }

    private fun stopCallWaitingAlert() {
        waitingToneJob?.cancel()
        waitingToneJob = null
    }

    private fun maybeScheduleAutoRedial(call: Call) {
        if (!DialerPreferences.autoRedialBusyEnabled.value) return
        val cause = call.details?.disconnectCause?.code ?: return
        if (cause != DisconnectCause.BUSY) return
        val number = extractCallNumber(call).takeIf { it.isNotBlank() } ?: return
        if (autoRedialAttempts >= 2) return
        autoRedialAttempts++
        val ctx = appContext ?: return
        autoRedialJob?.cancel()
        autoRedialJob = scope.launch {
            postVideoNotice("Line busy — redialing in 2s ($autoRedialAttempts/2)…")
            delay(2200L)
            if (activeCalls.isNotEmpty()) return@launch
            runCatching {
                val uri = android.net.Uri.fromParts("tel", number, null)
                val telecom = ctx.getSystemService(android.telecom.TelecomManager::class.java)
                telecom?.placeCall(uri, android.os.Bundle())
            }
        }
    }

    fun clearDtmfDisplay() {
        _uiState.update { it.copy(dtmfDigits = "") }
    }

    private fun refreshState() {
        val primaryCall = pickPrimaryCall()
        val secondaryCall = if (primaryCall != null) {
            activeCalls.values.firstOrNull { it !== primaryCall }
        } else {
            null
        }

        val primaryInfo = primaryCall?.let { buildCallInfo(it) }
        val secondaryInfo = secondaryCall?.let { buildCallInfo(it) }
        val canMerge = primaryCall != null && primaryCall.conferenceableCalls.isNotEmpty()
        if (primaryInfo?.isVideoActive == true) {
            ensureLensesLoaded()
            if (primaryCall.videoCall !== attachedVideoCall) {
                attachVideoCall(primaryCall.videoCall)
            }
        }

        val currentLens = cachedLenses.firstOrNull { it.cameraId == _uiState.value.selectedCameraId }
            ?: cachedLenses.firstOrNull { it.isFront && it.isPrimary }
            ?: cachedLenses.firstOrNull()
        val rearTorchAvailable = currentLens != null &&
            !currentLens.isFront &&
            cameraLensHelper?.findFlashCameraId(currentLens.cameraId) != null

        _uiState.update { state ->
            state.copy(
                primaryCall = primaryInfo,
                secondaryCall = secondaryInfo,
                callCount = activeCalls.size,
                canMergeConference = canMerge,
                availableLenses = cachedLenses,
                selectedCameraId = state.selectedCameraId ?: currentLens?.cameraId,
                isTorchSupported = rearTorchAvailable,
                durationSeconds = if (primaryInfo?.phase == CallPhase.ACTIVE) {
                    computeDurationSeconds(primaryInfo.connectTimeMs)
                } else {
                    0L
                },
                dtmfDigits = if (primaryInfo == null) "" else state.dtmfDigits
            )
        }

        if (primaryInfo?.isVideoActive == true) {
            if (primaryInfo.phase == CallPhase.ACTIVE && !_uiState.value.isCameraMuted) {
                if (_uiState.value.selectedCameraId == null) {
                    bindActiveCameraToVideoCall()
                }
            }
        }

        if (primaryInfo?.phase == CallPhase.ACTIVE) {
            startDurationTicker()
        } else {
            stopDurationTicker()
        }

        val latest = _uiState.value
        sensorController?.updateCallState(
            phase = primaryInfo?.phase ?: CallPhase.IDLE,
            audioRoute = latest.currentAudioRoute,
            isVideoActive = primaryInfo?.isVideoActive == true,
            isMuted = latest.isMuted
        )
    }

    private fun buildCallInfo(call: Call): ActiveCallInfo {
        val id = callIds[call].orEmpty()
        val rawNumber = extractCallNumber(call)
        val identity = identityCache[id]
        val formatted = PhoneNumberHelper.formatDisplayNumber(rawNumber)
        val isConference = call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true
        // Extract verified network/CNAP SIM-owner name across standard Telecom fields & OEM extras
        val api30ContactName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching { call.details?.contactDisplayName }.getOrNull()
        } else {
            null
        }
        val extraCarrierName = extractCarrierNameFromExtras(call.details?.extras)
            ?: extractCarrierNameFromExtras(call.details?.intentExtras)
        val liveCarrierName = SpamDetector.cleanCarrierCallerName(call.details?.callerDisplayName)
            ?: SpamDetector.cleanCarrierCallerName(api30ContactName)
            ?: extraCarrierName
        if (liveCarrierName != null) {
            cachedCarrierNames[id] = liveCarrierName
        }
        val carrierName = liveCarrierName ?: cachedCarrierNames[id]
        val isCarrierId = !isConference && identity == null && carrierName != null

        val verificationFailed = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                call.details?.callerNumberVerificationStatus ==
                    android.telecom.Connection.VERIFICATION_STATUS_FAILED
            }.getOrDefault(false)
        } else {
            false
        }
        val spamAssessment = if (isConference || !DialerPreferences.spamDetectionEnabled.value) {
            com.hyperdial.app.data.util.SpamAssessment(isSpam = false)
        } else {
            SpamDetector.evaluate(
                rawNumber = rawNumber,
                isSavedContact = identity != null,
                userReportedSpamSet = DialerPreferences.reportedSpamNumbers.value,
                verificationFailed = verificationFailed
            )
        }

        val displayName = when {
            isConference -> "Conference call"
            identity != null -> identity.displayName
            carrierName != null -> carrierName
            else -> formatted
        }
        val state = getCallState(call)
        val phase = when (state) {
            Call.STATE_RINGING -> CallPhase.RINGING_INCOMING
            Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW -> CallPhase.DIALING
            Call.STATE_ACTIVE -> CallPhase.ACTIVE
            Call.STATE_HOLDING -> CallPhase.HOLDING
            Call.STATE_DISCONNECTING -> CallPhase.DISCONNECTING
            Call.STATE_DISCONNECTED -> CallPhase.DISCONNECTED
            else -> CallPhase.IDLE
        }

        val systemConnectMs = call.details?.connectTimeMillis ?: 0L
        val connectMs = when {
            systemConnectMs > 0L -> systemConnectMs
            fallbackConnectTimes.containsKey(id) -> fallbackConnectTimes[id] ?: 0L
            else -> 0L
        }

        val caps = call.details?.callCapabilities ?: 0
        val canHold = (caps and Call.Details.CAPABILITY_HOLD) != 0 ||
            (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0
        val supportsLocalVideo = (caps and Call.Details.CAPABILITY_SUPPORTS_VT_LOCAL_BIDIRECTIONAL) != 0 ||
            (caps and Call.Details.CAPABILITY_SUPPORTS_VT_LOCAL_TX) != 0
        val supportsRemoteVideo = (caps and Call.Details.CAPABILITY_SUPPORTS_VT_REMOTE_BIDIRECTIONAL) != 0 ||
            (caps and Call.Details.CAPABILITY_SUPPORTS_VT_REMOTE_RX) != 0
        val videoState = call.details?.videoState ?: VideoProfile.STATE_AUDIO_ONLY

        val disconnectReason = if (phase == CallPhase.DISCONNECTED) {
            when (call.details?.disconnectCause?.code) {
                DisconnectCause.BUSY -> "User busy"
                DisconnectCause.REJECTED -> "Call declined"
                DisconnectCause.MISSED -> "No answer"
                DisconnectCause.LOCAL -> "Call ended"
                DisconnectCause.REMOTE -> "Call ended"
                else -> "Call ended"
            }
        } else {
            null
        }

        return ActiveCallInfo(
            id = id,
            number = rawNumber,
            formattedNumber = if (isConference) "${call.children.size} participants" else formatted,
            displayName = displayName,
            isSavedContact = identity != null,
            isCarrierCallerId = isCarrierId,
            isSpam = spamAssessment.isSpam,
            spamReason = spamAssessment.reason,
            photoUri = identity?.photoUri,
            callingWallpaperUri = identity?.callingWallpaperUri,
            blurCallingWallpaper = identity?.blurCallingWallpaper == true,
            locationLabel = if (DialerPreferences.callerLocationEnabled.value) identity?.locationLabel else null,
            phase = phase,
            connectTimeMs = connectMs,
            canHold = canHold,
            isConference = isConference,
            disconnectReason = disconnectReason,
            videoState = videoState,
            supportsLocalVideo = supportsLocalVideo,
            supportsRemoteVideo = supportsRemoteVideo,
            dndBypassReason = dndBypassReasons[id]
        )
    }

    // --- Fake Incoming Call Escape ---

    fun startFakeIncomingCall(context: Context, name: String, number: String) {
        val appCtx = context.applicationContext
        if (appContext == null) appContext = appCtx
        DialerPreferences.initialize(appCtx)
        PowerFeaturesStore.initialize(appCtx)
        if (!DialerPreferences.fakeCallEnabled.value) return
        if (activeCalls.isNotEmpty()) return // Never interrupt a real phone call

        fakeDismissJob?.cancel()
        val fake = ActiveCallInfo(
            id = "fake_${UUID.randomUUID()}",
            number = number,
            formattedNumber = PhoneNumberHelper.formatDisplayNumber(number),
            displayName = name.ifBlank { "Mom" },
            isSavedContact = true,
            photoUri = null,
            locationLabel = null,
            phase = CallPhase.RINGING_INCOMING,
            connectTimeMs = 0L,
            canHold = false,
            isConference = false,
            isFakeCall = true
        )
        fakeCallInfo = fake
        _uiState.update {
            it.copy(
                primaryCall = fake,
                secondaryCall = null,
                callCount = 1,
                durationSeconds = 0L,
                isMuted = false,
                currentAudioRoute = CallAudioState.ROUTE_EARPIECE
            )
        }
        startFakeRingtone(appCtx)
        launchInCallActivityIfNeeded()
    }

    private fun dismissFakeCallImmediately() {
        fakeDismissJob?.cancel()
        stopFakeRingtone()
        fakeCallInfo = null
    }

    private fun startFakeRingtone(context: Context) {
        stopFakeRingtone()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.play()
            fakeRingtone = ringtone
        }
    }

    private fun stopFakeRingtone() {
        runCatching { fakeRingtone?.stop() }
        fakeRingtone = null
    }

    // --- Smart DND Bypass Override Ringtone ---

    private fun maybePlayDndOverrideRingtone() {
        val ctx = appContext ?: return
        val audio = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val isSilentOrVibrate = audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL
        val isDndActive = nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (!isSilentOrVibrate && !isDndActive) return
        stopDndOverrideRingtone()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: return
            val ringtone = RingtoneManager.getRingtone(ctx, uri) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.play()
            dndOverrideRingtone = ringtone
        }
    }

    private fun stopDndOverrideRingtone() {
        runCatching { dndOverrideRingtone?.stop() }
        dndOverrideRingtone = null
    }

    private fun extractCarrierNameFromExtras(bundle: android.os.Bundle?): String? {
        if (bundle == null || bundle.isEmpty) return null
        val knownKeys = listOf(
            "android.telecom.extra.CALLER_DISPLAY_NAME",
            "callerDisplayName",
            "caller_name",
            "cnap",
            "CNAP",
            "asserted_display_name",
            "preferred_display_name",
            "call_id_name",
            "extra_name",
            "miui_caller_name",
            "com.miui.phone.extra.CALLER_NAME",
            "original_caller_name",
            "display_name"
        )
        for (key in knownKeys) {
            val raw = runCatching { bundle.getCharSequence(key)?.toString() }.getOrNull()
            val cleaned = SpamDetector.cleanCarrierCallerName(raw)
            if (cleaned != null) return cleaned
        }
        return null
    }

    private fun pickPrimaryCall(): Call? {
        if (activeCalls.isEmpty()) return null
        val list = activeCalls.values.toList()
        return list.firstOrNull { getCallState(it) == Call.STATE_RINGING }
            ?: list.firstOrNull { getCallState(it) == Call.STATE_ACTIVE }
            ?: list.firstOrNull {
                val s = getCallState(it)
                s == Call.STATE_DIALING || s == Call.STATE_CONNECTING
            }
            ?: list.firstOrNull { getCallState(it) == Call.STATE_HOLDING }
            ?: list.firstOrNull()
    }

    private fun extractCallNumber(call: Call): String {
        return try {
            call.details?.handle?.schemeSpecificPart.orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    @Suppress("DEPRECATION")
    private fun getCallState(call: Call): Int {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                call.details?.state ?: call.state
            } else {
                call.state
            }
        } catch (_: Throwable) {
            Call.STATE_NEW
        }
    }

    private fun computeDurationSeconds(connectTimeMs: Long): Long {
        if (connectTimeMs <= 0L) return 0L
        return ((System.currentTimeMillis() - connectTimeMs) / 1000L).coerceAtLeast(0L)
    }

    private fun startDurationTicker() {
        if (durationTickerJob?.isActive == true) return
        durationTickerJob = scope.launch {
            while (isActive) {
                val primary = _uiState.value.primaryCall ?: break
                if (primary.phase != CallPhase.ACTIVE) break
                val elapsedMs = (System.currentTimeMillis() - primary.connectTimeMs).coerceAtLeast(0L)
                val secs = elapsedMs / 1000L
                if (_uiState.value.durationSeconds != secs) {
                    _uiState.update { it.copy(durationSeconds = secs) }
                }
                val nextTickMs = (1000L - (elapsedMs % 1000L)).coerceIn(250L, 1000L)
                delay(nextTickMs)
            }
        }
    }

    private fun stopDurationTicker() {
        durationTickerJob?.cancel()
        durationTickerJob = null
    }

    private fun launchInCallActivityIfNeeded() {
        val ctx = appContext ?: return
        val primary = _uiState.value.primaryCall ?: return
        if (primary.phase == CallPhase.IDLE || primary.phase == CallPhase.DISCONNECTED) return
        try {
            val intent = Intent(ctx, InCallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            }
            ctx.startActivity(intent)
        } catch (_: Throwable) {
            // Notification full-screen intent will surface UI when background launch is restricted
        }
    }

    private fun updateNotificationAndWakeLock() {
        updateCallNotification()
        updateProximityWakeLock()
        val snap = _uiState.value
        sensorController?.updateCallState(
            phase = snap.primaryCall?.phase ?: CallPhase.IDLE,
            audioRoute = snap.currentAudioRoute,
            isVideoActive = snap.primaryCall?.isVideoActive == true,
            isMuted = snap.isMuted
        )
    }

    private fun updateCallNotification() {
        val ctx = appContext ?: return
        val manager = ctx.getSystemService(NotificationManager::class.java) ?: return
        val primary = _uiState.value.primaryCall

        if (primary == null || primary.phase == CallPhase.DISCONNECTED || primary.phase == CallPhase.IDLE) {
            serviceRef?.get()?.let { svc ->
                runCatching {
                    svc.stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
                }
            }
            manager.cancel(NOTIFICATION_ID)
            return
        }

        val fullScreenIntent = Intent(ctx, InCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        val contentPendingIntent = PendingIntent.getActivity(
            ctx,
            100,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val person = Person.Builder()
            .setName(primary.displayName.ifBlank { primary.formattedNumber })
            .setImportant(true)
            .build()

        val notification = if (primary.phase == CallPhase.RINGING_INCOMING) {
            val answerIntent = PendingIntent.getBroadcast(
                ctx,
                101,
                Intent(ctx, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_ANSWER),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val declineIntent = PendingIntent.getBroadcast(
                ctx,
                102,
                Intent(ctx, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_DECLINE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NotificationCompat.Builder(ctx, HyperDialApp.CHANNEL_INCOMING_CALLS)
                .setSmallIcon(R.drawable.ic_call_notification)
                .setContentTitle(primary.displayName.ifBlank { primary.formattedNumber })
                .setContentText(
                    when {
                        primary.isSpam -> "SPAM · ${primary.spamReason ?: "Suspected spam"}"
                        primary.isCarrierCallerId -> "Incoming call · Network ID"
                        else -> "Incoming call"
                    }
                )
                .setContentIntent(contentPendingIntent)
                .setFullScreenIntent(contentPendingIntent, true)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setColorized(false)
                .addPerson(person)
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, declineIntent, answerIntent))
                .build()
        } else {
            val hangupIntent = PendingIntent.getBroadcast(
                ctx,
                103,
                Intent(ctx, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_HANGUP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val muteIntent = PendingIntent.getBroadcast(
                ctx,
                104,
                Intent(ctx, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_MUTE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val speakerIntent = PendingIntent.getBroadcast(
                ctx,
                105,
                Intent(ctx, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_TOGGLE_SPEAKER),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val isMutedNow = _uiState.value.isMuted
            val isSpeakerNow = _uiState.value.currentAudioRoute == CallAudioState.ROUTE_SPEAKER
            val isBluetoothConnected = _uiState.value.isBluetoothAvailable ||
                _uiState.value.currentAudioRoute == CallAudioState.ROUTE_BLUETOOTH
            val audioLabel = when {
                isBluetoothConnected -> "Bluetooth"
                isSpeakerNow -> "Earpiece"
                else -> "Speaker"
            }
            val audioIconRes = if (isBluetoothConnected) {
                android.R.drawable.stat_sys_data_bluetooth
            } else {
                android.R.drawable.ic_lock_silent_mode_off
            }
            val builder = NotificationCompat.Builder(ctx, HyperDialApp.CHANNEL_ONGOING_CALLS)
                .setSmallIcon(R.drawable.ic_call_notification)
                .setContentIntent(contentPendingIntent)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setColorized(false)
                .addPerson(person)
                // Order: Left = Speaker/Bluetooth | Middle = Mute | Right = Hang up (CallStyle places hangup right)
                .setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hangupIntent))
                .addAction(
                    audioIconRes,
                    audioLabel,
                    speakerIntent
                )
                .addAction(
                    android.R.drawable.ic_lock_silent_mode,
                    if (isMutedNow) "Unmute" else "Mute",
                    muteIntent
                )
            // Opt into Android 16+ Live Updates & Xiaomi HyperOS HyperIsland (Speaker/BT left, Mute middle, Hang up right)
            CallIslandHelper.applyNativeIslandAndLiveUpdateExtras(
                context = ctx,
                builder = builder,
                call = primary,
                hangupIntent = hangupIntent,
                muteIntent = muteIntent,
                speakerIntent = speakerIntent,
                isMuted = isMutedNow,
                isSpeakerOn = isSpeakerNow,
                isBluetoothConnected = isBluetoothConnected
            )
            builder.build()
        }

        // Android 14/15 requires CallStyle notifications to either use foregroundService(phoneCall)
        // or fullScreenIntent. Try foreground promotion first, then safe notify fallback.
        val service = serviceRef?.get()
        var postedViaForeground = false
        if (service != null) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    service.startForeground(
                        NOTIFICATION_ID,
                        notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                    )
                } else {
                    service.startForeground(NOTIFICATION_ID, notification)
                }
                postedViaForeground = true
            } catch (_: Throwable) {
                // Fall back to NotificationManager.notify below
            }
        }
        if (!postedViaForeground) {
            try {
                manager.notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS denied on API 33+
            } catch (_: IllegalArgumentException) {
                // Defensive guard against OEM CallStyle restrictions
            }
        }
    }

    private fun rejectBlockedCall(call: Call, rawNumber: String, cachedName: String?) {
        val blockedAtMs = System.currentTimeMillis()
        runCatching { call.reject(false, null) }
        scope.launch {
            callLogRepository?.markOrInsertBlockedCall(rawNumber, cachedName, blockedAtMs)
        }
    }

    private fun evaluateCallBlocklist(
        call: Call,
        rawNumber: String,
        isSavedContact: Boolean
    ): BlockReason? {
        val details = call.details
        val isTelecomEmergency = details?.hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL) == true
        val isCarrierEmergency = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && rawNumber.isNotBlank()) {
            runCatching {
                appContext?.getSystemService(android.telephony.TelephonyManager::class.java)
                    ?.isEmergencyNumber(rawNumber) == true
            }.getOrDefault(false)
        } else {
            false
        }
        val isEmergency = isTelecomEmergency || isCarrierEmergency
        val presentation = details?.handlePresentation ?: android.telecom.TelecomManager.PRESENTATION_ALLOWED
        val isPrivateOrHidden = rawNumber.isBlank() ||
            presentation == android.telecom.TelecomManager.PRESENTATION_RESTRICTED ||
            presentation == android.telecom.TelecomManager.PRESENTATION_UNKNOWN ||
            presentation == android.telecom.TelecomManager.PRESENTATION_PAYPHONE
        val extras = details?.extras
        val isForwarded = extras?.let { b ->
            b.keySet().any { k ->
                val lk = k.lowercase()
                (lk.contains("forward") || lk.contains("diver")) &&
                    (b.getBoolean(k, false) || !b.getString(k).isNullOrBlank())
            }
        } == true

        val rules = BlocklistRules(
            blockAllCalls = DialerPreferences.blockAllCalls.value,
            blockStrangers = DialerPreferences.blockStrangers.value,
            blockForwardedCalls = DialerPreferences.blockForwardedCalls.value,
            blockBlankNumbers = DialerPreferences.blockBlankNumbers.value,
            blockedPatterns = DialerPreferences.blockedPatterns.value,
            exceptionPatterns = DialerPreferences.exceptionPatterns.value
        )
        return CallBlocklistEvaluator.evaluate(
            rawNumber = rawNumber,
            isEmergency = isEmergency,
            isNumberPrivateOrHidden = isPrivateOrHidden,
            isForwarded = isForwarded,
            isSavedContact = isSavedContact,
            rules = rules
        )
    }

    private fun updateProximityWakeLock(forceEarpieceAssumed: Boolean = false) {
        val ctx = appContext ?: return
        val state = _uiState.value
        val primaryCall = state.primaryCall
        val phase = primaryCall?.phase
        val route = state.currentAudioRoute
        val isEarpiece = route == CallAudioState.ROUTE_EARPIECE || route == 0 || forceEarpieceAssumed
        val isCallInProgress = phase == CallPhase.ACTIVE || phase == CallPhase.DIALING || forceEarpieceAssumed
        val shouldHoldProximity = isCallInProgress &&
            primaryCall?.isVideoActive != true &&
            isEarpiece

        if (shouldHoldProximity) {
            if (proximityWakeLock == null) {
                val pm = ctx.getSystemService(PowerManager::class.java)
                if (pm?.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK) == true) {
                    proximityWakeLock = pm.newWakeLock(
                        PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                        "HyperDial:ProximityCallLock"
                    )?.apply {
                        setReferenceCounted(false)
                    }
                }
            }
            try {
                if (proximityWakeLock?.isHeld == false) {
                    proximityWakeLock?.acquire(4 * 60 * 60 * 1000L) // safety timeout 4h
                }
            } catch (_: Throwable) {
                // Safe ignore on devices lacking proximity sensor
            }
        } else {
            releaseProximityLock()
        }
    }

    private fun releaseProximityLock() {
        try {
            if (proximityWakeLock?.isHeld == true) {
                proximityWakeLock?.release()
            }
        } catch (_: Throwable) {
            // Ignore
        }
    }
}

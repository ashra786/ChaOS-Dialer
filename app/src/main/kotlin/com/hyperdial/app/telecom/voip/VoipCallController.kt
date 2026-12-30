package com.hyperdial.app.telecom.voip

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription
import java.util.UUID

/**
 * Coordinates the optional Phase 4 WebRTC lifecycle with the Phase 3 signaling server.
 * Completely inactive unless the user configures and enables a self-hosted server in Settings.
 */
object VoipCallController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var appContext: Context? = null
    private var engine: WebRtcEngine? = null
    private val signaling = VoipSignalingClient()
    private var listenerStarted = false

    private val _uiState = MutableStateFlow(VoipCallUiState())
    val uiState: StateFlow<VoipCallUiState> = _uiState.asStateFlow()

    private var pendingIncomingOfferSdp: String? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        VoipConfigStore.initialize(context)
        VoipConnectionService.registerSelfManagedAccount(context)
        if (!listenerStarted) {
            listenerStarted = true
            scope.launch {
                signaling.incomingSignals.collect { handleIncomingSignal(it) }
            }
        }
    }

    fun requiredRuntimePermissions(mediaType: VoipMediaType): Array<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (mediaType == VoipMediaType.VIDEO) {
            add(Manifest.permission.CAMERA)
        }
    }.toTypedArray()

    fun hasMediaPermissions(context: Context, mediaType: VoipMediaType): Boolean =
        requiredRuntimePermissions(mediaType).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    fun ensureConnectedIfEnabled() {
        val cfg = VoipConfigStore.config.value
        if (cfg.isConfigured) {
            signaling.connectWebSocket(cfg)
            return
        }
        // Zero-config path: once DEFAULT_SIGNALING_SERVER_URL is populated for a live VPS,
        // silently register a unique device Chaos ID so users never need to paste a URL.
        val ctx = appContext ?: return
        if (cfg.enabled && VoipConfigStore.hasBuiltInDefaultServer() && cfg.sessionToken.isBlank()) {
            val autoId = cfg.userId.ifBlank { VoipConfigStore.generateDefaultUserId() }
            registerAndConnect(
                context = ctx,
                primaryServerUrl = cfg.primaryServerUrl.ifBlank { VoipConfigStore.DEFAULT_SIGNALING_SERVER_URL },
                fallbackServerUrl = cfg.fallbackServerUrl.ifBlank { VoipConfigStore.DEFAULT_FALLBACK_SERVER_URL },
                userId = autoId,
                displayName = cfg.displayName.ifBlank { autoId },
                rawPhoneToLink = "",
                onResult = {}
            )
        }
    }

    fun startOutgoingCall(
        peerUserId: String,
        peerDisplayNumber: String,
        mediaType: VoipMediaType = VoipMediaType.AUDIO,
        onFailure: (String) -> Unit = {}
    ) {
        val ctx = appContext ?: return onFailure("VoIP not initialized")
        val cfg = VoipConfigStore.config.value
        if (!cfg.isConfigured) return onFailure("Internet calling server is not configured")
        if (!hasMediaPermissions(ctx, mediaType)) return onFailure("Microphone permission required")

        val callId = UUID.randomUUID().toString()
        _uiState.value = VoipCallUiState(
            phase = VoipCallPhase.CONNECTING,
            callId = callId,
            peerUserId = peerUserId,
            peerDisplayNumber = peerDisplayNumber,
            mediaType = mediaType,
            statusMessage = "Connecting…"
        )

        scope.launch {
            signaling.connectWebSocket(cfg)
            val turnResult = signaling.fetchTurnCredentials(cfg)
            val turnConfig = turnResult.getOrElse {
                endCallLocally("Unable to reach TURN server")
                onFailure(it.message ?: "Unable to reach TURN server")
                return@launch
            }

            val rtc = ensureEngine(ctx)
            if (!rtc.startPeerConnection(turnConfig)) {
                endCallLocally("Unable to initialize WebRTC")
                onFailure("Unable to initialize WebRTC")
                return@launch
            }

            rtc.createOffer(
                wantVideo = mediaType == VoipMediaType.VIDEO,
                onCreated = { offer ->
                    val payload = JSONObject().put("sdp", offer.description).toString()
                    val sent = signaling.send(
                        VoipSignalEnvelope(
                            type = "call_invite",
                            callId = callId,
                            to = peerUserId,
                            mediaType = mediaType,
                            payloadJson = payload
                        )
                    )
                    if (sent) {
                        _uiState.update { it.copy(phase = VoipCallPhase.RINGING_OUT, statusMessage = "Ringing…") }
                    } else {
                        endCallLocally("Signaling server offline")
                        onFailure("Signaling server offline")
                    }
                },
                onError = { err ->
                    endCallLocally(err)
                    onFailure(err)
                }
            )
        }
    }

    fun onSystemAnswer() {
        val ctx = appContext ?: return
        val current = _uiState.value
        val offerSdp = pendingIncomingOfferSdp ?: return
        val cfg = VoipConfigStore.config.value
        if (!cfg.isConfigured || !hasMediaPermissions(ctx, current.mediaType)) {
            hangUp()
            return
        }

        scope.launch {
            val turnConfig = signaling.fetchTurnCredentials(cfg).getOrElse {
                hangUp()
                return@launch
            }
            val rtc = ensureEngine(ctx)
            if (!rtc.startPeerConnection(turnConfig)) {
                hangUp()
                return@launch
            }
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
            rtc.setRemoteDescriptionAndMaybeAnswer(
                remoteDesc = remoteOffer,
                shouldAnswer = true,
                wantVideo = current.mediaType == VoipMediaType.VIDEO,
                onAnswerCreated = { answer ->
                    signaling.send(
                        VoipSignalEnvelope(
                            type = "call_answer",
                            callId = current.callId,
                            to = current.peerUserId,
                            mediaType = current.mediaType,
                            payloadJson = JSONObject().put("sdp", answer.description).toString()
                        )
                    )
                    pendingIncomingOfferSdp = null
                    _uiState.update { it.copy(phase = VoipCallPhase.ACTIVE, statusMessage = "Connected") }
                },
                onError = { hangUp() }
            )
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        engine?.setMicrophoneMuted(next)
        _uiState.update { it.copy(isMuted = next) }
    }

    fun toggleSpeaker() {
        val ctx = appContext ?: return
        val next = !_uiState.value.isSpeakerOn
        runCatching {
            val am = ctx.getSystemService(AudioManager::class.java) ?: return@runCatching
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = next
        }
        _uiState.update { it.copy(isSpeakerOn = next) }
    }

    fun declineIncomingCall() {
        val current = _uiState.value
        if (current.callId.isNotBlank() && current.peerUserId.isNotBlank()) {
            signaling.send(
                VoipSignalEnvelope(
                    type = "call_reject",
                    callId = current.callId,
                    to = current.peerUserId
                )
            )
        }
        endCallLocally("Declined")
    }

    fun registerAndConnect(
        context: Context,
        primaryServerUrl: String,
        fallbackServerUrl: String,
        userId: String,
        displayName: String,
        rawPhoneToLink: String,
        onResult: (Result<VoipConfig>) -> Unit
    ) {
        val cleanPrimary = VoipPhoneHashHelper.normalizeServerBaseUrl(primaryServerUrl)
        val cleanFallback = VoipPhoneHashHelper.normalizeServerBaseUrl(fallbackServerUrl)
        val servers = listOf(cleanPrimary, cleanFallback).filter { it.isNotEmpty() }.distinct()
        if (servers.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("Enter a valid http:// or https:// server URL")))
            return
        }
        val phoneHash = if (rawPhoneToLink.isNotBlank()) {
            VoipPhoneHashHelper.hashInternationalDigits(rawPhoneToLink, null)
        } else {
            ""
        }
        scope.launch {
            val res = signaling.registerAccount(
                serverUrls = servers,
                userId = userId.trim(),
                displayName = displayName.trim().ifBlank { userId.trim() },
                phoneHash = phoneHash
            )
            res.onSuccess { reg ->
                val updated = VoipConfig(
                    enabled = true,
                    primaryServerUrl = cleanPrimary,
                    fallbackServerUrl = cleanFallback,
                    userId = reg.userId,
                    displayName = reg.displayName,
                    sessionToken = reg.sessionToken,
                    linkedPhoneHash = phoneHash
                )
                VoipConfigStore.save(context, updated)
                signaling.connectWebSocket(updated)
                onResult(Result.success(updated))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    val isSignalingConnected: StateFlow<Boolean>
        get() = signaling.connected

    fun linkProfileAndLock(
        context: Context,
        rawPhoneNumber: String,
        requestedUserId: String,
        recoveryPin: String,
        onResult: (Result<VoipConfig>) -> Unit
    ) {
        val current = VoipConfigStore.config.value
        if (current.isProfileLocked) {
            onResult(Result.failure(IllegalStateException("Your number and User ID are already locked")))
            return
        }
        val trimmedPhone = rawPhoneNumber.trim()
        if (!trimmedPhone.startsWith("+")) {
            onResult(Result.failure(IllegalArgumentException("Include your country code (e.g. +91 9876543210)")))
            return
        }
        val validation = com.hyperdial.app.telecom.InternationalCallRouter.validateDialedNumber(
            rawNumber = trimmedPhone,
            homeCountryIso = com.hyperdial.app.data.util.PhoneNumberHelper.defaultCountryIso,
            isEmergency = false
        )
        if (!validation.isValid) {
            onResult(Result.failure(IllegalArgumentException(validation.errorMessage ?: "Invalid mobile number")))
            return
        }
        val digits = trimmedPhone.filter(Char::isDigit)
        if (digits.length !in 7..20) {
            onResult(Result.failure(IllegalArgumentException("Enter a valid mobile number with country code (max 20 digits)")))
            return
        }
        val cleanId = requestedUserId.trim()
        if (!cleanId.matches(Regex("^[a-zA-Z0-9._-]{3,20}$"))) {
            onResult(Result.failure(IllegalArgumentException("User ID must be 3–20 characters (letters, numbers, . _ -)")))
            return
        }
        val cleanPin = recoveryPin.trim()
        if (!cleanPin.matches(Regex("^[0-9]{4,6}$"))) {
            onResult(Result.failure(IllegalArgumentException("Enter a 4–6 digit Recovery PIN")))
            return
        }
        val server = current.primaryServerUrl.ifBlank { VoipConfigStore.DEFAULT_SIGNALING_SERVER_URL }
        if (server.isBlank()) {
            onResult(Result.failure(IllegalStateException("Internet calling service is unavailable")))
            return
        }
        val phoneHash = VoipPhoneHashHelper.hashInternationalDigits(trimmedPhone, null)
        val pinHash = VoipPhoneHashHelper.hashInternationalDigits("pin:$cleanId:$cleanPin", null)
        scope.launch {
            val res = signaling.registerAccount(
                serverUrls = listOf(server),
                userId = cleanId,
                displayName = cleanId,
                phoneHash = phoneHash
            )
            res.onSuccess { reg ->
                val updated = VoipConfig(
                    enabled = true,
                    primaryServerUrl = server,
                    fallbackServerUrl = current.fallbackServerUrl,
                    userId = reg.userId,
                    displayName = reg.displayName,
                    sessionToken = reg.sessionToken,
                    linkedPhoneHash = phoneHash,
                    linkedPhoneDisplay = trimmedPhone.take(22),
                    recoveryPinHash = pinHash,
                    isProfileLocked = true
                )
                VoipConfigStore.save(context, updated)
                signaling.connectWebSocket(updated)
                onResult(Result.success(updated))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun disconnectSignaling() {
        signaling.disconnect()
    }

    fun hangUp() {
        val current = _uiState.value
        if (current.callId.isNotBlank() && current.peerUserId.isNotBlank()) {
            signaling.send(
                VoipSignalEnvelope(
                    type = "call_hangup",
                    callId = current.callId,
                    to = current.peerUserId
                )
            )
        }
        endCallLocally("")
    }

    suspend fun lookupByNumber(rawNumber: String, countryIso: String?): VoipLookupResult? {
        val cfg = VoipConfigStore.config.value
        if (!cfg.isConfigured) return null
        val hash = VoipPhoneHashHelper.hashInternationalDigits(rawNumber, countryIso)
        if (hash.isEmpty()) return null
        return signaling.lookupPeer(cfg, phoneHash = hash).getOrNull()
    }

    private fun handleIncomingSignal(env: VoipSignalEnvelope) {
        when (env.type) {
            "call_invite" -> {
                val sdp = runCatching { JSONObject(env.payloadJson).optString("sdp") }.getOrDefault("")
                if (sdp.isBlank()) return
                pendingIncomingOfferSdp = sdp
                _uiState.value = VoipCallUiState(
                    phase = VoipCallPhase.RINGING_IN,
                    callId = env.callId,
                    peerUserId = env.from,
                    peerDisplayNumber = env.from,
                    mediaType = env.mediaType,
                    statusMessage = "Incoming internet call…"
                )
                signaling.send(
                    VoipSignalEnvelope(
                        type = "call_ringing",
                        callId = env.callId,
                        to = env.from
                    )
                )
            }
            "call_answer" -> {
                val sdp = runCatching { JSONObject(env.payloadJson).optString("sdp") }.getOrDefault("")
                if (sdp.isBlank()) return
                val answer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                engine?.setRemoteDescriptionAndMaybeAnswer(
                    remoteDesc = answer,
                    shouldAnswer = false,
                    wantVideo = _uiState.value.mediaType == VoipMediaType.VIDEO,
                    onAnswerCreated = {},
                    onError = { hangUp() }
                )
                _uiState.update { it.copy(phase = VoipCallPhase.ACTIVE, statusMessage = "Connected") }
            }
            "ice_candidate" -> {
                val obj = runCatching { JSONObject(env.payloadJson) }.getOrNull() ?: return
                val candidate = IceCandidate(
                    obj.optString("sdpMid"),
                    obj.optInt("sdpMLineIndex"),
                    obj.optString("candidate")
                )
                engine?.addRemoteIceCandidate(candidate)
            }
            "call_hangup", "call_reject", "call_cancel", "peer_offline" -> {
                endCallLocally(if (env.type == "peer_offline") "Peer is offline" else "Call ended")
            }
        }
    }

    private fun ensureEngine(ctx: Context): WebRtcEngine {
        engine?.let { return it }
        return WebRtcEngine(
            context = ctx,
            onLocalIceCandidate = { cand ->
                val current = _uiState.value
                if (current.callId.isNotBlank() && current.peerUserId.isNotBlank()) {
                    val payload = JSONObject()
                        .put("sdpMid", cand.sdpMid)
                        .put("sdpMLineIndex", cand.sdpMLineIndex)
                        .put("candidate", cand.sdp)
                        .toString()
                    signaling.send(
                        VoipSignalEnvelope(
                            type = "ice_candidate",
                            callId = current.callId,
                            to = current.peerUserId,
                            payloadJson = payload
                        )
                    )
                }
            },
            onConnectionStateChanged = { state ->
                when (state) {
                    PeerConnection.PeerConnectionState.CONNECTED ->
                        _uiState.update { it.copy(phase = VoipCallPhase.ACTIVE, statusMessage = "Connected") }
                    PeerConnection.PeerConnectionState.FAILED,
                    PeerConnection.PeerConnectionState.CLOSED ->
                        endCallLocally("Disconnected")
                    else -> Unit
                }
            }
        ).also { engine = it }
    }

    private fun endCallLocally(message: String) {
        pendingIncomingOfferSdp = null
        appContext?.let { ctx ->
            runCatching {
                val am = ctx.getSystemService(AudioManager::class.java)
                @Suppress("DEPRECATION")
                am?.isSpeakerphoneOn = false
                am?.mode = AudioManager.MODE_NORMAL
            }
        }
        engine?.dispose()
        engine = null
        _uiState.value = VoipCallUiState(phase = VoipCallPhase.IDLE, statusMessage = message)
    }
}

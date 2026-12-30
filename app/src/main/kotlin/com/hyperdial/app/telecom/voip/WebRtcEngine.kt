package com.hyperdial.app.telecom.voip

import android.content.Context
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * Self-contained WebRTC media engine for opt-in international VoIP calls.
 * - Uses ONLY ephemeral STUN/TURN credentials returned by your Phase 3 signaling server
 *   (UDP 3478, TCP 3478, and TLS 443). Never calls `stun.l.google.com`.
 * - Strictly zero call recording / file capture.
 */
class WebRtcEngine(
    private val context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.PeerConnectionState) -> Unit
) {
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private fun ensureFactoryInitialized(): PeerConnectionFactory {
        factory?.let { return it }

        val initOptions = PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
            .setEnableInternalTracer(false)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)

        val egl = EglBase.create()
        eglBase = egl

        val adm = JavaAudioDeviceModule.builder(context.applicationContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val built = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        factory = built
        return built
    }

    fun startPeerConnection(turnConfig: TurnServerConfig): Boolean {
        val pcFactory = ensureFactoryInitialized()
        closePeerConnectionOnly()

        val iceServers = turnConfig.uris.map { uri ->
            val builder = PeerConnection.IceServer.builder(uri)
            if (uri.startsWith("turn", ignoreCase = true)) {
                builder.setUsername(turnConfig.username)
                builder.setPassword(turnConfig.password)
            }
            builder.createIceServer()
        }

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
        }

        val pc = pcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) onLocalIceCandidate(candidate)
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dataChannel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) = Unit
            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                if (newState != null) onConnectionStateChanged(newState)
            }
        }) ?: return false

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
        }
        val source = pcFactory.createAudioSource(constraints)
        val track = pcFactory.createAudioTrack("chaos_audio_0", source)
        track.setEnabled(true)
        audioSource = source
        localAudioTrack = track

        pc.addTrack(track, listOf("chaos_stream_0"))
        peerConnection = pc
        return true
    }

    fun createOffer(
        wantVideo: Boolean,
        onCreated: (SessionDescription) -> Unit,
        onError: (String) -> Unit
    ) {
        val pc = peerConnection ?: return onError("PeerConnection not initialized")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", wantVideo.toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) {
                    onError("Empty SDP offer")
                    return
                }
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() = onCreated(desc)
                    override fun onSetFailure(err: String?) = onError(err ?: "setLocalDescription failed")
                }, desc)
            }

            override fun onCreateFailure(err: String?) = onError(err ?: "createOffer failed")
        }, constraints)
    }

    fun setRemoteDescriptionAndMaybeAnswer(
        remoteDesc: SessionDescription,
        shouldAnswer: Boolean,
        wantVideo: Boolean,
        onAnswerCreated: (SessionDescription) -> Unit,
        onError: (String) -> Unit
    ) {
        val pc = peerConnection ?: return onError("PeerConnection not initialized")
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                if (!shouldAnswer) return
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", wantVideo.toString()))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer == null) {
                            onError("Empty SDP answer")
                            return
                        }
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() = onAnswerCreated(answer)
                            override fun onSetFailure(err: String?) = onError(err ?: "setLocalDescription failed")
                        }, answer)
                    }

                    override fun onCreateFailure(err: String?) = onError(err ?: "createAnswer failed")
                }, constraints)
            }

            override fun onSetFailure(err: String?) = onError(err ?: "setRemoteDescription failed")
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(candidate: IceCandidate) {
        peerConnection?.addIceCandidate(candidate)
    }

    fun restartIce() {
        peerConnection?.restartIce()
    }

    fun setMicrophoneMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    private fun closePeerConnectionOnly() {
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
    }

    fun dispose() {
        closePeerConnectionOnly()
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
        runCatching { factory?.dispose() }
        factory = null
        runCatching { eglBase?.release() }
        eglBase = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(err: String?) = Unit
        override fun onSetFailure(err: String?) = Unit
    }
}

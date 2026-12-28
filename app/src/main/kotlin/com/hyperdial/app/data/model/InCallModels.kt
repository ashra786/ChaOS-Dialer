package com.hyperdial.app.data.model

import android.hardware.camera2.CameraCharacteristics
import android.telecom.CallAudioState
import android.telecom.VideoProfile

enum class CallPhase {
    IDLE,
    RINGING_INCOMING,
    DIALING,
    ACTIVE,
    HOLDING,
    DISCONNECTING,
    DISCONNECTED
}

enum class AudioRouteOption(val routeMask: Int, val label: String) {
    EARPIECE(CallAudioState.ROUTE_EARPIECE, "Phone"),
    SPEAKER(CallAudioState.ROUTE_SPEAKER, "Speaker"),
    BLUETOOTH(CallAudioState.ROUTE_BLUETOOTH, "Bluetooth"),
    WIRED_HEADSET(CallAudioState.ROUTE_WIRED_HEADSET, "Headset")
}

data class CameraLensOption(
    val cameraId: String,
    val label: String,
    val lensFacing: Int = CameraCharacteristics.LENS_FACING_BACK,
    val focalLengthMm: Float = 0f,
    val equivalentZoom: Float = 1f,
    val isLogicalMultiCamera: Boolean = false,
    val hasFlash: Boolean = false,
    val maxDigitalZoom: Float = 4f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val isPrimary: Boolean = false
) {
    val isFront: Boolean
        get() = lensFacing == CameraCharacteristics.LENS_FACING_FRONT
}

data class VideoUpgradeRequest(
    val requestedVideoState: Int,
    val timestampMs: Long
)

data class ActiveCallInfo(
    val id: String,
    val number: String,
    val formattedNumber: String,
    val displayName: String,
    val isSavedContact: Boolean = false,
    val isCarrierCallerId: Boolean = false,
    val isSpam: Boolean = false,
    val spamReason: String? = null,
    val photoUri: String?,
    val callingWallpaperUri: String? = null,
    val blurCallingWallpaper: Boolean = false,
    val locationLabel: String?,
    val phase: CallPhase,
    val connectTimeMs: Long,
    val canHold: Boolean,
    val isConference: Boolean,
    val disconnectReason: String? = null,
    val videoState: Int = VideoProfile.STATE_AUDIO_ONLY,
    val supportsLocalVideo: Boolean = false,
    val supportsRemoteVideo: Boolean = false,
    val isFakeCall: Boolean = false,
    val dndBypassReason: String? = null
) {
    val isVideoActive: Boolean
        get() = VideoProfile.isVideo(videoState)

    val isSendingVideo: Boolean
        get() = VideoProfile.isTransmissionEnabled(videoState)

    val isReceivingVideo: Boolean
        get() = VideoProfile.isReceptionEnabled(videoState)

    val isIncomingVideoOffer: Boolean
        get() = phase == CallPhase.RINGING_INCOMING && VideoProfile.isVideo(videoState)

    val canRequestVideoUpgrade: Boolean
        get() = phase == CallPhase.ACTIVE && !isVideoActive && (supportsLocalVideo || supportsRemoteVideo)
}

data class InCallUiState(
    val primaryCall: ActiveCallInfo? = null,
    val secondaryCall: ActiveCallInfo? = null,
    val callCount: Int = 0,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val currentAudioRoute: Int = CallAudioState.ROUTE_EARPIECE,
    val supportedAudioRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
    val canMergeConference: Boolean = false,
    val dtmfDigits: String = "",
    val incomingVideoRequest: VideoUpgradeRequest? = null,
    val isOutgoingVideoRequestPending: Boolean = false,
    val videoStatusNotice: String? = null,
    val isCameraMuted: Boolean = false,
    val availableLenses: List<CameraLensOption> = emptyList(),
    val selectedCameraId: String? = null,
    val isFrontCameraActive: Boolean = true,
    val currentZoom: Float = 1f,
    val zoomMax: Float = 4f,
    val isZoomSupported: Boolean = true,
    val isTorchSupported: Boolean = false,
    val isTorchOn: Boolean = false,
    val isLowLightDetected: Boolean = false
) {
    val hasActiveCall: Boolean
        get() = primaryCall != null

    val isSpeakerOn: Boolean
        get() = currentAudioRoute == CallAudioState.ROUTE_SPEAKER

    val isBluetoothAvailable: Boolean
        get() = (supportedAudioRoutes and CallAudioState.ROUTE_BLUETOOTH) != 0

    val isBluetoothActive: Boolean
        get() = currentAudioRoute == CallAudioState.ROUTE_BLUETOOTH

    val activeFacingLenses: List<CameraLensOption>
        get() = availableLenses.filter { it.isFront == isFrontCameraActive }
}

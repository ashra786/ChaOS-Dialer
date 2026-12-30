package com.hyperdial.app.telecom

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.telecom.CallAudioState
import android.telecom.TelecomManager
import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.util.DialerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure, unit-testable gesture classification rules for HyperDial Advanced Features.
 */
object CallGestureEvaluator {
    const val AUTO_HOLD_DELAY_MS = 15_000L
    const val FACE_DOWN_ACCEL_Z = -7.5f
    const val FLAT_UP_ACCEL_Z = 5.0f
    const val EAR_VERTICAL_ACCEL_Y = 4.6f
    const val EAR_SIDE_ACCEL_Z_MAX = 6.8f

    fun isFaceDown(az: Float): Boolean = az < FACE_DOWN_ACCEL_Z

    /** True when the phone is held upright against the user's ear (not lying flat face-up). */
    fun isUprightEarOrientation(ax: Float, ay: Float, az: Float): Boolean =
        (abs(ay) >= EAR_VERTICAL_ACCEL_Y || abs(ax) >= 6.5f) && abs(az) < EAR_SIDE_ACCEL_Z_MAX

    /** True when a proximity NEAR event should be treated as a deliberate hand-cover mute gesture. */
    fun shouldAutoMuteOnCover(
        isBluetoothOrSpeaker: Boolean,
        ax: Float,
        ay: Float,
        az: Float
    ): Boolean = isBluetoothOrSpeaker || az >= FLAT_UP_ACCEL_Z || !isUprightEarOrientation(ax, ay, az)

    /** Auto-hold applies strictly to active voice calls in earpiece mode (never speaker or Bluetooth). */
    fun isAutoHoldEligible(
        phase: CallPhase,
        isVideoActive: Boolean,
        audioRoute: Int
    ): Boolean = phase == CallPhase.ACTIVE &&
        !isVideoActive &&
        audioRoute == CallAudioState.ROUTE_EARPIECE
}

/**
 * Hardware sensor controller managing:
 * - Auto-answer when lifted to ear (handset/non-Bluetooth)
 * - Bluetooth auto-answer timer
 * - Flip face-down or cover screen to silence incoming ring (Bluetooth & normal)
 * - Cover top of screen during active call to mute mic (Bluetooth & normal)
 * - Auto-hold after user-configured delay away from ear (earpiece mode ONLY),
 *   and auto-unhold when brought back to the ear
 *
 * Registers sensors ONLY while a call is present; uses zero microphone or accessibility APIs.
 */
class CallSensorController(
    context: Context,
    private val scope: CoroutineScope,
    private val onAutoAnswer: () -> Unit,
    private val onAutoSilence: () -> Unit,
    private val onAutoMute: () -> Unit,
    private val onAutoHold: () -> Unit,
    private val onAutoUnhold: () -> Unit = {},
    private val onStatusNotice: (String?) -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(SensorManager::class.java)
    private val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val accelerometerSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var proximityRegistered = false
    private var accelRegistered = false
    private var currentPhase: CallPhase = CallPhase.IDLE
    private var currentAudioRoute: Int = CallAudioState.ROUTE_EARPIECE
    private var currentIsVideo: Boolean = false
    private var currentIsMuted: Boolean = false

    private var isProximityNear: Boolean = false
    private var wasNearWhileActiveEarpiece: Boolean = false
    private var autoHeldBySensor: Boolean = false
    private var hasSeenFarDuringRing: Boolean = false
    private var ax: Float = 0f
    private var ay: Float = 0f
    private var az: Float = 9.8f
    private var lastMuteGestureMs: Long = 0L
    private var lastSilenceMs: Long = 0L

    private var earAnswerJob: Job? = null
    private var btAutoAnswerJob: Job? = null
    private var autoHoldJob: Job? = null

    fun updateCallState(
        phase: CallPhase,
        audioRoute: Int,
        isVideoActive: Boolean,
        isMuted: Boolean
    ) {
        val phaseChanged = phase != currentPhase
        currentPhase = phase
        currentAudioRoute = audioRoute
        currentIsVideo = isVideoActive
        currentIsMuted = isMuted

        if (phase == CallPhase.IDLE || phase == CallPhase.DISCONNECTED || phase == CallPhase.DISCONNECTING) {
            stop()
            return
        }

        if (phaseChanged) {
            val prevPhase = currentPhase
            earAnswerJob?.cancel()
            earAnswerJob = null
            btAutoAnswerJob?.cancel()
            btAutoAnswerJob = null
            autoHoldJob?.cancel()
            autoHoldJob = null
            hasSeenFarDuringRing = !isProximityNear
            if (phase == CallPhase.ACTIVE) {
                wasNearWhileActiveEarpiece = isProximityNear && audioRoute == CallAudioState.ROUTE_EARPIECE
                if (prevPhase != CallPhase.HOLDING) {
                    autoHeldBySensor = false
                }
            } else if (phase == CallPhase.HOLDING) {
                // Keep autoHeldBySensor intact when Telecom transitions ACTIVE -> HOLDING after auto-hold
                wasNearWhileActiveEarpiece = autoHeldBySensor && audioRoute == CallAudioState.ROUTE_EARPIECE
            } else {
                wasNearWhileActiveEarpiece = false
                autoHeldBySensor = false
            }
        }

        updateSensorRegistrations()

        if (phase == CallPhase.RINGING_INCOMING) {
            scheduleBluetoothAutoAnswerIfNeeded()
        } else {
            btAutoAnswerJob?.cancel()
            btAutoAnswerJob = null
            earAnswerJob?.cancel()
            earAnswerJob = null
        }

        if (!CallGestureEvaluator.isAutoHoldEligible(phase, isVideoActive, audioRoute) ||
            DialerPreferences.autoHoldDelaySec.value <= 0
        ) {
            autoHoldJob?.cancel()
            autoHoldJob = null
            if (phase != CallPhase.HOLDING) {
                autoHeldBySensor = false
            }
        } else if (wasNearWhileActiveEarpiece && !isProximityNear && autoHoldJob?.isActive != true) {
            startAutoHoldCountdown()
        }
    }

    fun stop() {
        earAnswerJob?.cancel()
        earAnswerJob = null
        btAutoAnswerJob?.cancel()
        btAutoAnswerJob = null
        autoHoldJob?.cancel()
        autoHoldJob = null
        wasNearWhileActiveEarpiece = false
        autoHeldBySensor = false
        hasSeenFarDuringRing = false
        if (proximityRegistered || accelRegistered) {
            runCatching { sensorManager?.unregisterListener(this) }
            proximityRegistered = false
            accelRegistered = false
        }
    }

    /**
     * Battery-aware sensor lifecycle: registers proximity and accelerometer ONLY when an
     * enabled call gesture actually needs them for the current call phase (zero idle wakeups).
     */
    private fun updateSensorRegistrations() {
        val sm = sensorManager ?: return
        val needsProximity = when (currentPhase) {
            CallPhase.RINGING_INCOMING ->
                DialerPreferences.autoAnswerEarLiftEnabled.value ||
                    DialerPreferences.autoSilentFlipOrCoverEnabled.value
            CallPhase.ACTIVE -> !currentIsVideo && (
                DialerPreferences.autoMuteOnCoverEnabled.value ||
                    (currentAudioRoute == CallAudioState.ROUTE_EARPIECE &&
                        DialerPreferences.autoHoldDelaySec.value > 0)
                )
            CallPhase.HOLDING -> !currentIsVideo &&
                autoHeldBySensor &&
                DialerPreferences.autoHoldDelaySec.value > 0
            else -> false
        }
        val needsAccel = when (currentPhase) {
            CallPhase.RINGING_INCOMING ->
                DialerPreferences.autoAnswerEarLiftEnabled.value ||
                    DialerPreferences.autoSilentFlipOrCoverEnabled.value
            CallPhase.ACTIVE -> !currentIsVideo && DialerPreferences.autoMuteOnCoverEnabled.value
            else -> false
        }

        proximitySensor?.let { sensor ->
            if (needsProximity && !proximityRegistered) {
                runCatching { sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL) }
                proximityRegistered = true
            } else if (!needsProximity && proximityRegistered) {
                runCatching { sm.unregisterListener(this, sensor) }
                proximityRegistered = false
            }
        }
        accelerometerSensor?.let { sensor ->
            if (needsAccel && !accelRegistered) {
                runCatching { sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL) }
                accelRegistered = true
            } else if (!needsAccel && accelRegistered) {
                runCatching { sm.unregisterListener(this, sensor) }
                accelRegistered = false
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                ax = event.values.getOrElse(0) { 0f }
                ay = event.values.getOrElse(1) { 0f }
                az = event.values.getOrElse(2) { 9.8f }
                if (currentPhase == CallPhase.RINGING_INCOMING &&
                    DialerPreferences.autoSilentFlipOrCoverEnabled.value &&
                    CallGestureEvaluator.isFaceDown(az)
                ) {
                    triggerSilenceOnce("Ringer silenced (face-down)")
                }
            }

            Sensor.TYPE_PROXIMITY -> {
                val maxRange = event.sensor.maximumRange.coerceAtLeast(1f)
                val nowNear = event.values.getOrElse(0) { maxRange } < maxRange.coerceAtMost(5f)
                val becameNear = nowNear && !isProximityNear
                val becameFar = !nowNear && isProximityNear
                isProximityNear = nowNear

                if (currentPhase == CallPhase.RINGING_INCOMING) {
                    if (!nowNear) hasSeenFarDuringRing = true
                    if (becameNear) {
                        handleIncomingNear()
                    } else if (becameFar) {
                        earAnswerJob?.cancel()
                        earAnswerJob = null
                    }
                } else if (currentPhase == CallPhase.HOLDING) {
                    if (becameNear &&
                        autoHeldBySensor &&
                        !currentIsVideo &&
                        currentAudioRoute == CallAudioState.ROUTE_EARPIECE &&
                        DialerPreferences.autoHoldDelaySec.value > 0
                    ) {
                        autoHeldBySensor = false
                        wasNearWhileActiveEarpiece = true
                        onStatusNotice("Resuming call…")
                        onAutoUnhold()
                    }
                } else if (currentPhase == CallPhase.ACTIVE) {
                    if (becameNear) {
                        autoHoldJob?.cancel()
                        autoHoldJob = null
                        if (currentAudioRoute == CallAudioState.ROUTE_EARPIECE && !currentIsVideo) {
                            wasNearWhileActiveEarpiece = true
                        }
                        handleActiveNear()
                    } else if (becameFar) {
                        if (CallGestureEvaluator.isAutoHoldEligible(
                                phase = currentPhase,
                                isVideoActive = currentIsVideo,
                                audioRoute = currentAudioRoute
                            ) &&
                            DialerPreferences.autoHoldDelaySec.value > 0 &&
                            wasNearWhileActiveEarpiece
                        ) {
                            startAutoHoldCountdown()
                        }
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun handleIncomingNear() {
        val btConnected = isBluetoothAudioConnected()
        // Auto-answer on ear lift (normal handset mode only; Bluetooth uses its timer!)
        if (!btConnected &&
            hasSeenFarDuringRing &&
            DialerPreferences.autoAnswerEarLiftEnabled.value &&
            CallGestureEvaluator.isUprightEarOrientation(ax, ay, az)
        ) {
            earAnswerJob?.cancel()
            earAnswerJob = scope.launch {
                delay(320L)
                if (currentPhase == CallPhase.RINGING_INCOMING && isProximityNear && !isBluetoothAudioConnected()) {
                    onStatusNotice("Answering call…")
                    onAutoAnswer()
                }
            }
            return
        }

        // Cover screen to silence incoming ring (works on both Bluetooth and normal!)
        if (DialerPreferences.autoSilentFlipOrCoverEnabled.value &&
            hasSeenFarDuringRing &&
            (btConnected || !CallGestureEvaluator.isUprightEarOrientation(ax, ay, az) || !DialerPreferences.autoAnswerEarLiftEnabled.value)
        ) {
            triggerSilenceOnce("Ringer silenced")
        }
    }

    private fun handleActiveNear() {
        if (!DialerPreferences.autoMuteOnCoverEnabled.value || currentIsMuted || currentIsVideo) return
        val isBtOrSpeaker = currentAudioRoute == CallAudioState.ROUTE_BLUETOOTH ||
            currentAudioRoute == CallAudioState.ROUTE_SPEAKER ||
            isBluetoothAudioConnected()
        if (!CallGestureEvaluator.shouldAutoMuteOnCover(isBtOrSpeaker, ax, ay, az)) return
        val now = System.currentTimeMillis()
        if (now - lastMuteGestureMs < 1_200L) return
        lastMuteGestureMs = now
        onAutoMute()
        onStatusNotice("Call muted by cover gesture")
    }

    private fun scheduleBluetoothAutoAnswerIfNeeded() {
        val delaySec = DialerPreferences.autoAnswerBluetoothDelaySec.value
        if (delaySec <= 0 || !isBluetoothAudioConnected()) {
            btAutoAnswerJob?.cancel()
            btAutoAnswerJob = null
            return
        }
        if (btAutoAnswerJob?.isActive == true) return
        btAutoAnswerJob = scope.launch {
            for (remaining in delaySec downTo 1) {
                if (currentPhase != CallPhase.RINGING_INCOMING || !isBluetoothAudioConnected()) {
                    onStatusNotice(null)
                    return@launch
                }
                onStatusNotice("Bluetooth auto-answer in ${remaining}s…")
                delay(1_000L)
            }
            if (currentPhase == CallPhase.RINGING_INCOMING && isBluetoothAudioConnected()) {
                onStatusNotice("Auto-answered via Bluetooth")
                onAutoAnswer()
            }
        }
    }

    private fun startAutoHoldCountdown() {
        val delaySec = DialerPreferences.autoHoldDelaySec.value
        if (delaySec <= 0) return
        autoHoldJob?.cancel()
        autoHoldJob = scope.launch {
            val totalMs = delaySec * 1_000L
            val graceMs = 5_000L.coerceAtMost(totalMs)
            delay(graceMs)
            if (!isStillAutoHoldEligible()) return@launch
            val countdownSeconds = ((totalMs - graceMs) / 1_000L).toInt().coerceAtLeast(1)
            for (remaining in countdownSeconds downTo 1) {
                if (!isStillAutoHoldEligible()) {
                    onStatusNotice(null)
                    return@launch
                }
                onStatusNotice("Auto-hold in ${remaining}s…")
                delay(1_000L)
            }
            if (isStillAutoHoldEligible()) {
                autoHeldBySensor = true
                onStatusNotice("Call held · return to ear to resume")
                onAutoHold()
            }
        }
    }

    private fun isStillAutoHoldEligible(): Boolean =
        !isProximityNear &&
            DialerPreferences.autoHoldDelaySec.value > 0 &&
            CallGestureEvaluator.isAutoHoldEligible(
                phase = currentPhase,
                isVideoActive = currentIsVideo,
                audioRoute = currentAudioRoute
            )

    private fun triggerSilenceOnce(notice: String) {
        val now = System.currentTimeMillis()
        if (now - lastSilenceMs < 1_500L) return
        lastSilenceMs = now
        val telecom = appContext.getSystemService(TelecomManager::class.java)
        runCatching { telecom?.silenceRinger() }
        onAutoSilence()
        onStatusNotice(notice)
    }

    fun isBluetoothAudioConnected(): Boolean {
        if (currentAudioRoute == CallAudioState.ROUTE_BLUETOOTH) return true
        return runCatching {
            val am = appContext.getSystemService(AudioManager::class.java) ?: return false
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                        (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            }
        }.getOrDefault(false)
    }
}

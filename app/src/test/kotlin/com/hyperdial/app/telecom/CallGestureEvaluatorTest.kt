package com.hyperdial.app.telecom

import android.telecom.CallAudioState
import com.hyperdial.app.data.model.CallPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallGestureEvaluatorTest {

    @Test
    fun autoHoldDelayIsFifteenSeconds() {
        assertEquals(15_000L, CallGestureEvaluator.AUTO_HOLD_DELAY_MS)
        assertEquals(
            listOf(0, 15, 20, 22, 25, 27, 30),
            com.hyperdial.app.data.util.DialerPreferences.AUTO_HOLD_DELAY_OPTIONS
        )
        assertEquals(0, com.hyperdial.app.data.util.DialerPreferences.autoHoldDelaySec.value)
    }

    @Test
    fun detectsFaceDownFlipReliably() {
        assertTrue(CallGestureEvaluator.isFaceDown(-9.6f))
        assertTrue(CallGestureEvaluator.isFaceDown(-7.8f))
        assertFalse(CallGestureEvaluator.isFaceDown(-2.0f))
        assertFalse(CallGestureEvaluator.isFaceDown(9.8f))
    }

    @Test
    fun detectsUprightEarOrientationVsFlatTable() {
        // Vertical phone held near ear
        assertTrue(CallGestureEvaluator.isUprightEarOrientation(ax = 1.2f, ay = 8.9f, az = 2.0f))
        // Flat face-up on table
        assertFalse(CallGestureEvaluator.isUprightEarOrientation(ax = 0.2f, ay = 0.3f, az = 9.7f))
    }

    @Test
    fun coverToMuteWorksOnBluetoothOrFlatButProtectsActiveEarCalls() {
        // On Bluetooth or Speaker: always allow cover-to-mute regardless of phone angle
        assertTrue(
            CallGestureEvaluator.shouldAutoMuteOnCover(
                isBluetoothOrSpeaker = true,
                ax = 1.0f,
                ay = 9.0f,
                az = 1.5f
            )
        )
        // Normal mode lying flat face-up: hand cover triggers mute
        assertTrue(
            CallGestureEvaluator.shouldAutoMuteOnCover(
                isBluetoothOrSpeaker = false,
                ax = 0.1f,
                ay = 0.4f,
                az = 9.6f
            )
        )
        // Normal earpiece call held upright against ear: must NOT mute by accident
        assertFalse(
            CallGestureEvaluator.shouldAutoMuteOnCover(
                isBluetoothOrSpeaker = false,
                ax = 1.2f,
                ay = 9.1f,
                az = 1.8f
            )
        )
    }

    @Test
    fun autoHoldAppliesOnlyToActiveVoiceCallsInEarpieceMode() {
        assertTrue(CallGestureEvaluator.isAutoHoldEligible(CallPhase.ACTIVE, false, CallAudioState.ROUTE_EARPIECE))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.ACTIVE, false, CallAudioState.ROUTE_SPEAKER))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.ACTIVE, false, CallAudioState.ROUTE_BLUETOOTH))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.ACTIVE, false, CallAudioState.ROUTE_WIRED_HEADSET))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.ACTIVE, true, CallAudioState.ROUTE_EARPIECE))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.RINGING_INCOMING, false, CallAudioState.ROUTE_EARPIECE))
        assertFalse(CallGestureEvaluator.isAutoHoldEligible(CallPhase.HOLDING, false, CallAudioState.ROUTE_EARPIECE))
    }
}

package com.hyperdial.app.telecom

import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.util.OemFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallIslandHelperTest {

    @Test
    fun activeCallPayloadPlacesCallerNameLeftAndLiveTimerRight() {
        val json = CallIslandHelper.buildHyperIslandJsonParam(
            callerName = "Jane \"Work\" Doe",
            phase = CallPhase.ACTIVE,
            connectTimeMs = 1700000000000L,
            nowMs = 1700000015000L
        )
        assertTrue(json.contains("\"param_v2\""))
        assertTrue(json.contains("\"protocol\":3"))
        assertTrue(json.contains("\"business\":\"call\""))
        assertTrue(json.contains("\"imageTextInfoLeft\""))
        assertTrue(json.contains("\"title\":\"Jane \\\"Work\\\" Doe\""))
        assertTrue(json.contains("\"sameWidthDigitInfo\""))
        assertTrue(json.contains("\"timerType\":1"))
        assertTrue(json.contains("\"timerWhen\":1700000000000"))
        assertTrue(json.contains("\"timerTotal\":0"))
        assertTrue(json.contains("\"timerSystemCurrent\":1700000015000"))
        assertTrue(json.contains("\"smallIslandArea\""))
        assertTrue(json.contains("\"miui.focus.pic_hyperdial_call\""))
        assertTrue(json.contains("\"miui.focus.action_speaker\""))
        assertTrue(json.contains("\"miui.focus.action_mute\""))
        assertTrue(json.contains("\"miui.focus.action_hangup\""))
        // Verify strict action order: Speaker/Bluetooth (left) -> Mute (middle) -> Hang up (right)
        val speakerIdx = json.indexOf("\"miui.focus.action_speaker\"")
        val muteIdx = json.indexOf("\"miui.focus.action_mute\"")
        val hangupIdx = json.indexOf("\"miui.focus.action_hangup\"")
        assertTrue(speakerIdx in 0 until muteIdx && muteIdx < hangupIdx)
        assertTrue(json.contains("\"Mute\""))
        assertTrue(json.contains("\"Speaker\""))
        assertTrue(json.contains("\"Hang up\""))
        assertTrue(json.contains("\"enableFloat\":false"))
        assertFalse(json.contains("\"cancel\":true"))
    }

    @Test
    fun activeCallUsesBluetoothLabelWhenBluetoothConnected() {
        val json = CallIslandHelper.buildHyperIslandJsonParam(
            callerName = "Sam",
            phase = CallPhase.ACTIVE,
            connectTimeMs = 1700000000000L,
            nowMs = 1700000005000L,
            isBluetoothConnected = true
        )
        assertTrue(json.contains("\"Bluetooth\""))
        assertFalse(json.contains("\"Speaker\""))
    }

    @Test
    fun dialingCallPayloadShowsStatusOnRightInsteadOfTimer() {
        val json = CallIslandHelper.buildHyperIslandJsonParam(
            callerName = "Alex",
            phase = CallPhase.DIALING,
            connectTimeMs = 0L,
            nowMs = 1700000015000L
        )
        assertTrue(json.contains("\"title\":\"Alex\""))
        assertTrue(json.contains("\"title\":\"Dialing\""))
        assertFalse(json.contains("\"sameWidthDigitInfo\""))
    }

    @Test
    fun activePhaseLeavesShortChipTextNullForLiveChronometer() {
        assertNull(CallIslandHelper.shortChipLabelForPhase(CallPhase.ACTIVE))
        assertEquals("Dialing", CallIslandHelper.shortChipLabelForPhase(CallPhase.DIALING))
        assertEquals("On hold", CallIslandHelper.shortChipLabelForPhase(CallPhase.HOLDING))
        assertEquals("Incoming", CallIslandHelper.shortChipLabelForPhase(CallPhase.RINGING_INCOMING))
    }

    @Test
    fun returnsExpectedIslandLabelsPerManufacturer() {
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.XIAOMI).contains("HyperIsland"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.VIVO).contains("Origin Island"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.OPPO).contains("Live Alerts"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.ONEPLUS).contains("Live Alerts"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.REALME).contains("Live Alerts"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.SAMSUNG).contains("Now Bar"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.HONOR).contains("Magic Capsule"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.HUAWEI).contains("Live View"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.PIXEL).contains("Live Updates"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.MOTOROLA).contains("Live Updates"))
        assertTrue(CallIslandHelper.islandFeatureNameFor(OemFamily.NOTHING).contains("Live Updates"))
    }
}

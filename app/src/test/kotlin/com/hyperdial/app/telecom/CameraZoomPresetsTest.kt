package com.hyperdial.app.telecom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraZoomPresetsTest {

    @Test
    fun returnsEmptyWhenZoomUnsupportedOrInvalid() {
        assertTrue(CameraLensHelper.buildZoomPresets(1f).isEmpty())
        assertTrue(CameraLensHelper.buildZoomPresets(Float.NaN).isEmpty())
        assertTrue(CameraLensHelper.buildZoomPresets(Float.POSITIVE_INFINITY).isEmpty())
    }

    @Test
    fun buildsStopsStrictlyWithinCameraMaxZoom() {
        assertEquals(listOf(1f, 1.5f, 2f), CameraLensHelper.buildZoomPresets(2f))
        assertEquals(listOf(1f, 2f, 3f, 4f), CameraLensHelper.buildZoomPresets(4f))
        assertEquals(listOf(1f, 2f, 5f, 8f), CameraLensHelper.buildZoomPresets(8f))
        assertEquals(listOf(1f, 2f, 5f, 10f), CameraLensHelper.buildZoomPresets(10f))
    }

    @Test
    fun handlesFractionalMaxZoomCleanly() {
        val presets = CameraLensHelper.buildZoomPresets(3.6f)
        assertEquals(1f, presets.first())
        assertEquals(3.6f, presets.last())
        assertTrue(presets.all { it <= 3.6f })
    }
}

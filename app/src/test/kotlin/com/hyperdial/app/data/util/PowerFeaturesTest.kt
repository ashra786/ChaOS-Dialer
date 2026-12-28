package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerFeaturesTest {

    @Test
    fun vipNumberAlwaysBypassesDnd() {
        val (bypass, reason) = DndBypassEvaluator.shouldBypassDnd(
            normalizedNumber = "9876543210",
            nowMs = 1_000_000L,
            recentCallTimestampsMs = emptyList(),
            vipNumbers = setOf("9876543210")
        )
        assertTrue(bypass)
        assertEquals("VIP contact", reason)
    }

    @Test
    fun firstCallFromNonVipDoesNotBypassDnd() {
        val (bypass, reason) = DndBypassEvaluator.shouldBypassDnd(
            normalizedNumber = "9876543210",
            nowMs = 1_000_000L,
            recentCallTimestampsMs = emptyList(),
            vipNumbers = emptySet()
        )
        assertFalse(bypass)
        assertNull(reason)
    }

    @Test
    fun secondCallWithinThreeMinutesBypassesDnd() {
        val now = 1_000_000L
        val twoMinutesAgo = now - 120_000L
        val (bypass, reason) = DndBypassEvaluator.shouldBypassDnd(
            normalizedNumber = "9876543210",
            nowMs = now,
            recentCallTimestampsMs = listOf(twoMinutesAgo),
            vipNumbers = emptySet()
        )
        assertTrue(bypass)
        assertTrue(reason?.contains("Repeat caller") == true)
    }

    @Test
    fun callOutsideThreeMinuteWindowDoesNotBypassDnd() {
        val now = 1_000_000L
        val fourMinutesAgo = now - 240_000L
        val (bypass, reason) = DndBypassEvaluator.shouldBypassDnd(
            normalizedNumber = "9876543210",
            nowMs = now,
            recentCallTimestampsMs = listOf(fourMinutesAgo),
            vipNumbers = emptySet()
        )
        assertFalse(bypass)
        assertNull(reason)
    }

    @Test
    fun noteKeyStripsFormattingAndSpaces() {
        assertEquals("note_+15550192834", PowerFeaturesStore.noteKeyForNumber("+1 (555) 019-2834"))
        assertEquals("", PowerFeaturesStore.noteKeyForNumber("   "))
    }
}

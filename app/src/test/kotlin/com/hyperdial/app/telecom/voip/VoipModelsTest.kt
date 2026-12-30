package com.hyperdial.app.telecom.voip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoipModelsTest {

    @Test
    fun hashesNormalizedPhoneNumbersConsistentlyWithoutPlaintext() {
        val h1 = VoipPhoneHashHelper.hashInternationalDigits("+86 138 0013 8000", "IN")
        val h2 = VoipPhoneHashHelper.hashInternationalDigits("008613800138000", "IN")
        val other = VoipPhoneHashHelper.hashInternationalDigits("+1 415 555 0199", "IN")

        assertEquals(64, h1.length)
        assertTrue(h1.matches(Regex("^[0-9a-f]{64}$")))
        assertEquals(h1, h2)
        assertTrue(h1 != other)
        assertFalse(h1.contains("13800138000"))
    }

    @Test
    fun normalizesServerAndWebSocketUrlsSafely() {
        assertEquals(
            "https://signal.example.com",
            VoipPhoneHashHelper.normalizeServerBaseUrl("  https://signal.example.com/  ")
        )
        assertEquals(
            "wss://signal.example.com/ws",
            VoipPhoneHashHelper.toWebSocketUrl("https://signal.example.com/")
        )
        assertEquals(
            "ws://127.0.0.1:8443/ws",
            VoipPhoneHashHelper.toWebSocketUrl("http://127.0.0.1:8443")
        )
        assertEquals("", VoipPhoneHashHelper.normalizeServerBaseUrl("ftp://invalid.example.com"))
        assertEquals("", VoipPhoneHashHelper.toWebSocketUrl("signal.example.com"))
    }

    @Test
    fun configRequiresEnabledFlagServerUserAndToken() {
        assertFalse(VoipConfig().isConfigured)
        assertFalse(
            VoipConfig(
                enabled = false,
                primaryServerUrl = "https://signal.example.com",
                userId = "alice",
                sessionToken = "tok"
            ).isConfigured
        )
        val ready = VoipConfig(
            enabled = true,
            primaryServerUrl = "https://sg.example.com/",
            fallbackServerUrl = "https://eu.example.com/",
            userId = "alice",
            sessionToken = "tok"
        )
        assertTrue(ready.isConfigured)
        assertEquals(
            listOf("https://sg.example.com", "https://eu.example.com"),
            ready.candidateServerUrls()
        )
    }

    @Test
    fun mediaTypeParsesSafely() {
        assertEquals(VoipMediaType.VIDEO, VoipMediaType.fromWire("video"))
        assertEquals(VoipMediaType.VIDEO, VoipMediaType.fromWire("VIDEO"))
        assertEquals(VoipMediaType.AUDIO, VoipMediaType.fromWire("audio"))
        assertEquals(VoipMediaType.AUDIO, VoipMediaType.fromWire(null))
    }

    @Test
    fun generatedDefaultUserIdMatchesServerRegex() {
        val id = VoipConfigStore.generateDefaultUserId("AB12-CD34-EF56-7890")
        assertTrue("Expected valid userId, got $id", id.matches(Regex("^[a-zA-Z0-9._-]{3,40}$")))
        assertTrue(id.startsWith("chaos_"))
        assertTrue(VoipConfigStore.hasBuiltInDefaultServer())
        assertTrue(VoipConfigStore.DEFAULT_SIGNALING_SERVER_URL.startsWith("https://"))
    }
}

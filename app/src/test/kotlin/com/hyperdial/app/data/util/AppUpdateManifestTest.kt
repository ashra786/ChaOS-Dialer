package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateManifestTest {

    @Test
    fun validatesHttpsUrlsOnly() {
        assertTrue(AppUpdateManifest.isHttpsUrl("https://example.com/app.apk"))
        assertTrue(AppUpdateManifest.isHttpsUrl("  HTTPS://cdn.example.com/update.json  "))
        assertFalse(AppUpdateManifest.isHttpsUrl("http://example.com/app.apk"))
        assertFalse(AppUpdateManifest.isHttpsUrl("https://"))
        assertFalse(AppUpdateManifest.isHttpsUrl(""))
        assertFalse(AppUpdateManifest.isHttpsUrl(null))
    }

    @Test
    fun normalizesValidSha256AndRejectsInvalid() {
        val upper = "E3B0C44298FC1C149AFBF4C8996FB92427AE41E4649B934CA495991B7852B855"
        assertEquals(upper.lowercase(), AppUpdateManifest.normalizeSha256("  $upper \n"))
        assertNull(AppUpdateManifest.normalizeSha256("abc123"))
        assertNull(AppUpdateManifest.normalizeSha256("g".repeat(64)))
        assertNull(AppUpdateManifest.normalizeSha256(""))
    }

    @Test
    fun buildsDeduplicatedHttpsCandidateLists() {
        val manifests = AppUpdateManifest.buildManifestCandidateUrls(
            primaryUrl = "https://github.example.com/update.json",
            fallbackUrls = listOf(
                "https://cdn.example.com/update.json",
                "http://insecure.example.com/update.json",
                "https://github.example.com/update.json"
            )
        )
        assertEquals(
            listOf("https://github.example.com/update.json", "https://cdn.example.com/update.json"),
            manifests
        )

        val info = AppUpdateInfo(
            versionCode = 31,
            versionName = "1.7.0",
            apkUrl = "https://github.example.com/app.apk",
            releaseNotes = "notes",
            apkMirrors = listOf(
                "https://cdn.example.com/app.apk",
                "http://bad.example.com/app.apk",
                "https://github.example.com/app.apk"
            )
        )
        assertEquals(
            listOf("https://github.example.com/app.apk", "https://cdn.example.com/app.apk"),
            AppUpdateManifest.buildApkCandidateUrls(info)
        )
    }

    @Test
    fun appendsCacheBusterCorrectly() {
        assertEquals(
            "https://example.com/update.json?t=12345",
            AppUpdateManifest.appendCacheBuster("https://example.com/update.json", 12345L)
        )
        assertEquals(
            "https://example.com/update.json?v=1&t=12345",
            AppUpdateManifest.appendCacheBuster("https://example.com/update.json?v=1", 12345L)
        )
    }

    @Test
    fun verifiesSha256ChecksumBackwardCompatibly() {
        val tmp = File.createTempFile("chaos_update_test", ".apk")
        try {
            tmp.writeBytes("ChaOS-Dialer-Test".toByteArray(Charsets.UTF_8))
            val actualHash = AppUpdateManifest.computeSha256Hex(tmp)

            // Null/blank hash remains compatible with legacy manifests
            assertTrue(AppUpdateManifest.verifySha256(tmp, null))
            assertTrue(AppUpdateManifest.verifySha256(tmp, "   "))

            // Matching hash (any case) passes
            assertTrue(AppUpdateManifest.verifySha256(tmp, actualHash))
            assertTrue(AppUpdateManifest.verifySha256(tmp, actualHash.uppercase()))

            // Wrong or malformed hash fails
            assertFalse(AppUpdateManifest.verifySha256(tmp, "0".repeat(64)))
            assertFalse(AppUpdateManifest.verifySha256(tmp, "not-a-hash"))
        } finally {
            tmp.delete()
        }
    }
}

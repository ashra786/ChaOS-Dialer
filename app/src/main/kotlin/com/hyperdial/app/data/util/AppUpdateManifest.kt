package com.hyperdial.app.data.util

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Pure-Kotlin helpers for multi-mirror HTTPS update manifests and SHA-256 verification.
 * Keeps update failover & integrity checks 100% JVM unit-testable.
 */
object AppUpdateManifest {

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun isHttpsUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > "https://".length
    }

    fun normalizeSha256(raw: String?): String? {
        val cleaned = raw?.trim()?.lowercase().orEmpty()
        return if (cleaned.matches(SHA256_REGEX)) cleaned else null
    }

    fun buildManifestCandidateUrls(
        primaryUrl: String,
        fallbackUrls: List<String>
    ): List<String> {
        val seen = LinkedHashSet<String>()
        val p = primaryUrl.trim()
        if (isHttpsUrl(p)) seen.add(p)
        fallbackUrls.forEach { candidate ->
            val clean = candidate.trim()
            if (isHttpsUrl(clean)) seen.add(clean)
        }
        return seen.toList()
    }

    fun buildApkCandidateUrls(info: AppUpdateInfo): List<String> {
        val seen = LinkedHashSet<String>()
        val primary = info.apkUrl.trim()
        if (isHttpsUrl(primary)) seen.add(primary)
        info.apkMirrors.forEach { mirror ->
            val clean = mirror.trim()
            if (isHttpsUrl(clean)) seen.add(clean)
        }
        return seen.toList()
    }

    fun appendCacheBuster(url: String, timestampMs: Long): String {
        val separator = if (url.contains('?')) '&' else '?'
        return "$url${separator}t=$timestampMs"
    }

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { b -> "%02x".format(b) }
    }

    /**
     * Backward-compatible SHA-256 check:
     * - If manifest omits `sha256`, returns true (allows older manifests to continue working).
     * - If manifest provides `sha256`, it must be a valid 64-char hex digest matching [file].
     */
    fun verifySha256(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank()) return true
        val normalized = normalizeSha256(expectedSha256) ?: return false
        return runCatching { computeSha256Hex(file) == normalized }.getOrDefault(false)
    }
}

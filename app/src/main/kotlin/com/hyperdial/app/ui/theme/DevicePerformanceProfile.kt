package com.hyperdial.app.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Lightweight device capability detector ensuring smooth 60/90/120fps animations
 * across every Android phone (budget, mid-range, flagship, low-RAM, and battery-saver).
 *
 * Expensive GPU RenderEffect blurs are automatically skipped on API < 31, low-RAM devices,
 * devices with < 4 GB RAM, when Battery Saver is active, or when system animations are disabled.
 */
object DevicePerformanceProfile {

    private const val MIN_SMOOTH_BLUR_RAM_MB = 3800L
    private const val RECHECK_INTERVAL_MS = 10_000L

    @Volatile
    private var cachedTotalRamMb: Long = -1L

    @Volatile
    private var cachedIsLowRam: Boolean? = null

    @Volatile
    private var lastDynamicCheckMs: Long = 0L

    @Volatile
    private var lastPowerSave: Boolean = false

    @Volatile
    private var lastAnimatorEnabled: Boolean = true

    fun shouldUseGpuBlur(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false

        val appCtx = context.applicationContext
        if (cachedIsLowRam == null || cachedTotalRamMb < 0L) {
            val am = appCtx.getSystemService(ActivityManager::class.java)
            cachedIsLowRam = am?.isLowRamDevice == true
            val info = ActivityManager.MemoryInfo()
            if (am != null) {
                runCatching { am.getMemoryInfo(info) }
                cachedTotalRamMb = info.totalMem / (1024L * 1024L)
            } else {
                cachedTotalRamMb = 4096L
            }
        }

        if (cachedIsLowRam == true || cachedTotalRamMb < MIN_SMOOTH_BLUR_RAM_MB) {
            return false
        }

        val now = System.currentTimeMillis()
        if (now - lastDynamicCheckMs > RECHECK_INTERVAL_MS) {
            lastDynamicCheckMs = now
            val pm = appCtx.getSystemService(PowerManager::class.java)
            lastPowerSave = pm?.isPowerSaveMode == true
            val animScale = runCatching {
                Settings.Global.getFloat(
                    appCtx.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                )
            }.getOrDefault(1f)
            lastAnimatorEnabled = animScale > 0.05f
        }

        return !lastPowerSave && lastAnimatorEnabled
    }
}

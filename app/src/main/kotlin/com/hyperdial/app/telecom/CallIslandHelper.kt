package com.hyperdial.app.telecom

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hyperdial.app.R
import com.hyperdial.app.data.model.ActiveCallInfo
import com.hyperdial.app.data.model.CallPhase
import com.hyperdial.app.data.util.OemFamily
import com.hyperdial.app.data.util.OemSetupHelper

/**
 * Native status-bar island / Live Update helper for HyperDial:
 * - Android 16+ (API 36+): Opts ongoing CallStyle notifications into Live Updates
 *   (POST_PROMOTED_NOTIFICATIONS + setRequestPromotedOngoing(true)) so Pixel, HyperOS 3+,
 *   OriginOS 6+, ColorOS 16+, OxygenOS 16+, Realme UI 7+, and One UI 8+ can promote
 *   the call chip natively with caller name + live ticking chronometer.
 * - Xiaomi / Redmi / POCO (HyperOS): Attaches verified HyperIsland (miui.focus.param)
 *   param_v2/param_island metadata with caller name on the left (imageTextInfoLeft)
 *   and live count-up call duration on the right end (sameWidthDigitInfo.timerInfo).
 * - Vivo / iQOO (Origin Island) & OPPO / OnePlus / Realme (Live Alerts / Fluid Cloud):
 *   Relies on clean, silent IMPORTANCE_DEFAULT CallStyle notifications + Android 16
 *   Live Updates (neither vendor provides a public unwhitelisted local Bundle extra on Android 15).
 */
object CallIslandHelper {

    const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    const val EXTRA_MIUI_FOCUS_PARAM = "miui.focus.param"
    const val EXTRA_MIUI_FOCUS_PICS = "miui.focus.pics"
    const val EXTRA_MIUI_FOCUS_ACTIONS = "miui.focus.actions"
    const val EXTRA_MIUI_FOCUS_TICKER = "miui.focus.ticker"

    private const val PIC_KEY_CALL_ICON = "miui.focus.pic_hyperdial_call"
    private const val ACTION_KEY_HANGUP = "miui.focus.action_hangup"
    private const val HYPER_ISLAND_ACCENT_GREEN = "#30D158"

    @Volatile
    private var cachedBadgeIcon: Icon? = null

    fun islandFeatureNameFor(oem: OemFamily = OemSetupHelper.detectOem()): String = when (oem) {
        OemFamily.XIAOMI -> "HyperIsland (Focus notifications)"
        OemFamily.VIVO -> "Origin Island / Live Updates"
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME -> "Live Alerts / Live Updates"
        OemFamily.SAMSUNG -> "Now Bar / Live Updates"
        else -> "Live Updates"
    }

    fun statusLabelForPhase(phase: CallPhase): String = when (phase) {
        CallPhase.RINGING_INCOMING -> "Incoming call"
        CallPhase.DIALING -> "Dialing…"
        CallPhase.ACTIVE -> "Ongoing call"
        CallPhase.HOLDING -> "On hold"
        CallPhase.DISCONNECTING -> "Ending…"
        CallPhase.DISCONNECTED -> "Call ended"
        CallPhase.IDLE -> "Call"
    }

    fun shortChipLabelForPhase(phase: CallPhase): String? = when (phase) {
        CallPhase.RINGING_INCOMING -> "Incoming"
        CallPhase.DIALING -> "Dialing"
        CallPhase.HOLDING -> "On hold"
        // Leave null when ACTIVE so Android 16+ renders the live ticking chronometer in the chip
        CallPhase.ACTIVE -> null
        else -> null
    }

    /**
     * Pure JVM-testable HyperOS HyperIsland payload builder (param_v2 / param_island schema).
     * Places the caller's name on the left side (`imageTextInfoLeft`) and either the live
     * count-up timer (`sameWidthDigitInfo.timerInfo`) or state label on the right side end.
     */
    fun buildHyperIslandJsonParam(
        callerName: String,
        phase: CallPhase,
        connectTimeMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val safeName = jsonEscape(callerName.trim().ifBlank { "Phone call" }.take(40))
        val statusText = jsonEscape(statusLabelForPhase(phase))
        val useLiveTimer = phase == CallPhase.ACTIVE && connectTimeMs > 0L

        val rightAreaJson = if (useLiveTimer) {
            """"sameWidthDigitInfo":{"timerInfo":{"timerType":1,"timerWhen":$connectTimeMs,"timerTotal":$connectTimeMs,"timerSystemCurrent":$nowMs},"showHighlightColor":true,"turnAnim":false}"""
        } else {
            val rightStatus = jsonEscape(shortChipLabelForPhase(phase) ?: statusLabelForPhase(phase))
            """"textInfo":{"title":"$rightStatus","showHighlightColor":false}"""
        }

        val enableFloat = phase == CallPhase.RINGING_INCOMING
        val actionsJson = """[{"type":0,"action":"$ACTION_KEY_HANGUP","actionIntentType":2,"actionTitle":"End call"}]"""

        return """{"param_v2":{"protocol":3,"business":"call","updatable":true,"ticker":"$safeName · $statusText","enableFloat":$enableFloat,"isShowNotification":true,"islandFirstFloat":false,"param_island":{"islandProperty":1,"islandPriority":2,"dismissIsland":false,"maxSize":false,"needCloseAnimation":true,"highlightColor":"$HYPER_ISLAND_ACCENT_GREEN","bigIslandArea":{"imageTextInfoLeft":{"type":1,"picInfo":{"type":1,"pic":"$PIC_KEY_CALL_ICON"},"textInfo":{"title":"$safeName","showHighlightColor":false}},$rightAreaJson},"smallIslandArea":{"picInfo":{"type":1,"pic":"$PIC_KEY_CALL_ICON"}}},"baseInfo":{"type":1,"title":"$safeName","content":"$statusText","picFunction":"$PIC_KEY_CALL_ICON","actions":$actionsJson},"actions":$actionsJson}}"""
    }

    private fun jsonEscape(value: String): String = buildString(value.length + 8) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
    }

    /**
     * Applies Android 16+ Live Updates (Promoted Ongoing) metadata and, on Xiaomi/Redmi/POCO
     * HyperOS devices with Focus/Island support, attaches the verified `miui.focus.*` bundle.
     */
    fun applyNativeIslandAndLiveUpdateExtras(
        context: Context,
        builder: NotificationCompat.Builder,
        call: ActiveCallInfo,
        hangupIntent: PendingIntent?,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val callerName = call.displayName.ifBlank { call.formattedNumber }.ifBlank { "Phone call" }
        val statusText = statusLabelForPhase(call.phase)
        val isActiveWithTime = call.phase == CallPhase.ACTIVE && call.connectTimeMs > 0L

        builder
            .setContentTitle(callerName)
            .setContentText(statusText)
            .setShowWhen(true)
            .setColorized(false)
            .setRequestPromotedOngoing(call.phase != CallPhase.RINGING_INCOMING)

        if (isActiveWithTime) {
            builder
                .setWhen(call.connectTimeMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(false)
        } else {
            builder.setUsesChronometer(false)
            shortChipLabelForPhase(call.phase)?.let { chipText ->
                builder.setShortCriticalText(chipText)
            }
        }

        // Reinforce the platform extra key for Android 16+ promoted ongoing Live Updates
        val extraBundle = Bundle()
        if (call.phase != CallPhase.RINGING_INCOMING) {
            extraBundle.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }

        if (shouldAttachXiaomiHyperIsland(context)) {
            runCatching {
                val jsonParam = buildHyperIslandJsonParam(
                    callerName = callerName,
                    phase = call.phase,
                    connectTimeMs = call.connectTimeMs,
                    nowMs = nowMs
                )
                extraBundle.putString(EXTRA_MIUI_FOCUS_PARAM, jsonParam)
                extraBundle.putString(EXTRA_MIUI_FOCUS_TICKER, "$callerName · $statusText")

                val badgeIcon = getOrCreateCallBadgeIcon(context)
                val picsBundle = Bundle().apply {
                    putParcelable(PIC_KEY_CALL_ICON, badgeIcon)
                }
                extraBundle.putBundle(EXTRA_MIUI_FOCUS_PICS, picsBundle)

                if (hangupIntent != null) {
                    val action = Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_call_notification),
                        "End call",
                        hangupIntent
                    ).build()
                    val actionsBundle = Bundle().apply {
                        putParcelable(ACTION_KEY_HANGUP, action)
                    }
                    extraBundle.putBundle(EXTRA_MIUI_FOCUS_ACTIONS, actionsBundle)
                }
            }
        }

        builder.addExtras(extraBundle)
    }

    fun shouldAttachXiaomiHyperIsland(context: Context): Boolean {
        if (OemSetupHelper.detectOem() != OemFamily.XIAOMI) return false
        return hasXiaomiFocusPermission(context) || isXiaomiIslandPropertyEnabled()
    }

    fun hasXiaomiFocusPermission(context: Context): Boolean {
        return try {
            val result = context.contentResolver.call(
                Uri.parse("content://miui.statusbar.notification.public"),
                "canShowFocus",
                null,
                Bundle().apply { putString("package", context.packageName) }
            )
            result?.getBoolean("canShowFocus", false) ?: false
        } catch (_: Throwable) {
            false
        }
    }

    private fun isXiaomiIslandPropertyEnabled(): Boolean {
        return try {
            val sysProps = Class.forName("android.os.SystemProperties")
            val getBoolean = sysProps.getDeclaredMethod(
                "getBoolean",
                String::class.java,
                Boolean::class.javaPrimitiveType
            )
            getBoolean.invoke(null, "persist.sys.feature.island", false) as? Boolean ?: false
        } catch (_: Throwable) {
            false
        }
    }

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return true
        return try {
            val nm = context.getSystemService(android.app.NotificationManager::class.java)
            val method = nm?.javaClass?.getMethod("canPostPromotedNotifications")
            method?.invoke(nm) as? Boolean ?: false
        } catch (_: Throwable) {
            false
        }
    }

    private fun getOrCreateCallBadgeIcon(context: Context): Icon {
        cachedBadgeIcon?.let { return it }
        return try {
            val size = 96
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF30D158.toInt()
            }
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, bgPaint)
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_call_notification)?.mutate()
            if (drawable != null) {
                drawable.setTint(0xFFFFFFFF.toInt())
                val inset = 22
                drawable.setBounds(inset, inset, size - inset, size - inset)
                drawable.draw(canvas)
            }
            Icon.createWithBitmap(bitmap).also { cachedBadgeIcon = it }
        } catch (_: Throwable) {
            Icon.createWithResource(context, R.drawable.ic_call_notification)
        }
    }
}

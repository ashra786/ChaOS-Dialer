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
 *   (POST_PROMOTED_NOTIFICATIONS + setRequestPromotedOngoing(true)) so Pixel, HyperOS 3+/4+,
 *   OriginOS 6+, ColorOS 16+, OxygenOS 16+, Realme UI 7+, and One UI 8+ promote the call chip
 *   natively with caller name on the left and live ticking duration timer on the right.
 * - Xiaomi / Redmi / POCO (HyperOS): Attaches HyperIsland (`miui.focus.param`) `param_v2` /
 *   `param_island` metadata with caller name on the left (`imageTextInfoLeft`), live count-up
 *   timer on the right (`sameWidthDigitInfo.timerInfo`, `timerTotal = 0`), and all 3 call
 *   controls (`Mute`, `Speaker`, `Hang up`).
 */
object CallIslandHelper {

    const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    const val EXTRA_MIUI_FOCUS_PARAM = "miui.focus.param"
    const val EXTRA_MIUI_FOCUS_PICS = "miui.focus.pics"
    const val EXTRA_MIUI_FOCUS_ACTIONS = "miui.focus.actions"
    const val EXTRA_MIUI_FOCUS_TICKER = "miui.focus.ticker"

    private const val PIC_KEY_CALL_ICON = "miui.focus.pic_hyperdial_call"
    private const val ACTION_KEY_MUTE = "miui.focus.action_mute"
    private const val ACTION_KEY_SPEAKER = "miui.focus.action_speaker"
    private const val ACTION_KEY_HANGUP = "miui.focus.action_hangup"
    private const val HYPER_ISLAND_ACCENT_GREEN = "#30D158"

    @Volatile
    private var cachedBadgeIcon: Icon? = null

    fun islandFeatureNameFor(oem: OemFamily = OemSetupHelper.detectOem()): String = when (oem) {
        OemFamily.XIAOMI -> "HyperIsland (Focus notifications)"
        OemFamily.VIVO -> "Origin Island / Live Updates"
        OemFamily.OPPO, OemFamily.ONEPLUS, OemFamily.REALME -> "Live Alerts / Fluid Cloud"
        OemFamily.SAMSUNG -> "Now Bar / Live Updates"
        OemFamily.HONOR -> "Magic Capsule / Live Updates"
        OemFamily.HUAWEI -> "Live View / Live Updates"
        OemFamily.PIXEL, OemFamily.MOTOROLA, OemFamily.NOTHING, OemFamily.SONY, OemFamily.ASUS -> "Live Updates"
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
        // Leave null when ACTIVE so HyperOS/Android 16+ renders the live ticking chronometer in the chip
        CallPhase.ACTIVE -> null
        else -> null
    }

    /**
     * Pure JVM-testable HyperOS HyperIsland payload builder (`param_v2` / `param_island`).
     * Places caller name on the left (`imageTextInfoLeft`), live count-up timer on the right
     * (`timerTotal = 0`, NOT epoch ms!), and includes Mute + Speaker + Hang up actions.
     */
    fun buildHyperIslandJsonParam(
        callerName: String,
        phase: CallPhase,
        connectTimeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        isMuted: Boolean = false,
        isSpeakerOn: Boolean = false,
        isBluetoothConnected: Boolean = false
    ): String {
        val safeName = jsonEscape(callerName.trim().ifBlank { "Phone call" }.take(40))
        val statusText = jsonEscape(statusLabelForPhase(phase))
        val useLiveTimer = phase == CallPhase.ACTIVE && connectTimeMs > 0L

        // HyperOS expects timerTotal = 0 for open-ended count-up timers (epoch ms breaks right-side timer!)
        val rightAreaJson = if (useLiveTimer) {
            """"sameWidthDigitInfo":{"timerInfo":{"timerType":1,"timerWhen":$connectTimeMs,"timerTotal":0,"timerSystemCurrent":$nowMs},"showHighlightColor":true,"turnAnim":false}"""
        } else {
            val rightStatus = jsonEscape(shortChipLabelForPhase(phase) ?: statusLabelForPhase(phase))
            """"textInfo":{"title":"$rightStatus","showHighlightColor":false}"""
        }

        val muteTitle = if (isMuted) "Unmute" else "Mute"
        val audioTitle = when {
            isBluetoothConnected -> "Bluetooth"
            isSpeakerOn -> "Earpiece"
            else -> "Speaker"
        }
        val enableFloat = phase == CallPhase.RINGING_INCOMING
        // Order: Left = Speaker/Bluetooth | Middle = Mute | Right = Hang up
        val actionsJson = buildString {
            append("[")
            append("""{"type":0,"action":"$ACTION_KEY_SPEAKER","actionIntentType":2,"actionTitle":"$audioTitle"},""")
            append("""{"type":0,"action":"$ACTION_KEY_MUTE","actionIntentType":2,"actionTitle":"$muteTitle"},""")
            append("""{"type":0,"action":"$ACTION_KEY_HANGUP","actionIntentType":2,"actionTitle":"Hang up"}""")
            append("]")
        }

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
     * HyperOS devices, attaches the `miui.focus.*` bundle with live timer + Mute / Speaker / Hang up.
     */
    fun applyNativeIslandAndLiveUpdateExtras(
        context: Context,
        builder: NotificationCompat.Builder,
        call: ActiveCallInfo,
        hangupIntent: PendingIntent?,
        muteIntent: PendingIntent? = null,
        speakerIntent: PendingIntent? = null,
        isMuted: Boolean = false,
        isSpeakerOn: Boolean = false,
        isBluetoothConnected: Boolean = false,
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
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setGroupSummary(false)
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
                    nowMs = nowMs,
                    isMuted = isMuted,
                    isSpeakerOn = isSpeakerOn,
                    isBluetoothConnected = isBluetoothConnected
                )
                extraBundle.putString(EXTRA_MIUI_FOCUS_PARAM, jsonParam)
                extraBundle.putString(EXTRA_MIUI_FOCUS_TICKER, "$callerName · $statusText")

                val badgeIcon = getOrCreateCallBadgeIcon(context)
                extraBundle.putBundle(
                    EXTRA_MIUI_FOCUS_PICS,
                    Bundle().apply { putParcelable(PIC_KEY_CALL_ICON, badgeIcon) }
                )

                val actionsBundle = Bundle()
                // Order: Left = Speaker/Bluetooth | Middle = Mute | Right = Hang up
                if (speakerIntent != null) {
                    val audioLabel = when {
                        isBluetoothConnected -> "Bluetooth"
                        isSpeakerOn -> "Earpiece"
                        else -> "Speaker"
                    }
                    val audioIconRes = if (isBluetoothConnected) {
                        android.R.drawable.stat_sys_data_bluetooth
                    } else {
                        android.R.drawable.ic_lock_silent_mode_off
                    }
                    actionsBundle.putParcelable(
                        ACTION_KEY_SPEAKER,
                        Notification.Action.Builder(
                            Icon.createWithResource(context, audioIconRes),
                            audioLabel,
                            speakerIntent
                        ).build()
                    )
                }
                if (muteIntent != null) {
                    val muteLabel = if (isMuted) "Unmute" else "Mute"
                    actionsBundle.putParcelable(
                        ACTION_KEY_MUTE,
                        Notification.Action.Builder(
                            Icon.createWithResource(context, android.R.drawable.ic_lock_silent_mode),
                            muteLabel,
                            muteIntent
                        ).build()
                    )
                }
                if (hangupIntent != null) {
                    actionsBundle.putParcelable(
                        ACTION_KEY_HANGUP,
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_call_notification),
                            "Hang up",
                            hangupIntent
                        ).build()
                    )
                }
                if (!actionsBundle.isEmpty) {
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

    /**
     * Opens the system's Live Updates / Promoted Notification settings on Android 16+ (or the
     * app's Notification settings on older Android versions) across every brand.
     */
    fun createIslandSettingsIntent(context: Context): android.content.Intent {
        if (Build.VERSION.SDK_INT >= 36) {
            val promoIntent = android.content.Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (promoIntent.resolveActivity(context.packageManager) != null) {
                return promoIntent
            }
        }
        return android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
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

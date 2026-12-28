package com.hyperdial.app.telecom

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.hyperdial.app.MainActivity
import com.hyperdial.app.R
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PowerFeaturesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight AlarmManager scheduler for Fake Incoming Call, Callback Reminders,
 * and 24-hour Ghost Call auto-deletion (zero background polling, zero battery waste).
 */
object PowerFeatureScheduler {

    const val ACTION_FAKE_CALL = "com.hyperdial.app.ACTION_TRIGGER_FAKE_CALL"
    const val ACTION_CALLBACK_REMINDER = "com.hyperdial.app.ACTION_CALLBACK_REMINDER"
    const val ACTION_GHOST_CLEANUP = "com.hyperdial.app.ACTION_GHOST_CLEANUP"

    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CALLER_NUMBER = "extra_caller_number"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"

    const val CHANNEL_REMINDERS = "chaos_dialer_reminders"

    private const val REQ_FAKE_CALL = 7101
    private const val REQ_GHOST_CLEANUP = 7102

    fun scheduleFakeCall(
        context: Context,
        callerName: String = DialerPreferences.fakeCallName.value,
        callerNumber: String = DialerPreferences.fakeCallNumber.value,
        delaySeconds: Int = DialerPreferences.fakeCallDelaySeconds.value
    ): Boolean {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return false
        val intent = Intent(appCtx, FakeCallReceiver::class.java).apply {
            action = ACTION_FAKE_CALL
            putExtra(EXTRA_CALLER_NAME, callerName.ifBlank { "Mom" })
            putExtra(EXTRA_CALLER_NUMBER, callerNumber.ifBlank { "+1 555 019 2834" })
        }
        val pending = PendingIntent.getBroadcast(
            appCtx,
            REQ_FAKE_CALL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + delaySeconds.coerceIn(1, 300) * 1000L
        scheduleAlarmSafe(am, triggerAt, pending)
        return true
    }

    fun cancelFakeCall(context: Context) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appCtx, FakeCallReceiver::class.java).apply { action = ACTION_FAKE_CALL }
        val pending = PendingIntent.getBroadcast(
            appCtx,
            REQ_FAKE_CALL,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) am.cancel(pending)
    }

    fun scheduleCallbackReminder(
        context: Context,
        displayName: String,
        phoneNumber: String,
        triggerAtMs: Long
    ) {
        val appCtx = context.applicationContext
        ensureReminderChannel(appCtx)
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
        val reminderId = (phoneNumber.hashCode() and 0x0FFFFFFF) + 8000
        val intent = Intent(appCtx, CallbackReminderReceiver::class.java).apply {
            action = ACTION_CALLBACK_REMINDER
            putExtra(EXTRA_CALLER_NAME, displayName.ifBlank { phoneNumber })
            putExtra(EXTRA_CALLER_NUMBER, phoneNumber)
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        val pending = PendingIntent.getBroadcast(
            appCtx,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmSafe(am, triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 5_000L), pending)
    }

    fun scheduleGhostCleanup(context: Context, triggerAtMs: Long) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(appCtx, GhostCleanupReceiver::class.java).apply {
            action = ACTION_GHOST_CLEANUP
        }
        val pending = PendingIntent.getBroadcast(
            appCtx,
            REQ_GHOST_CLEANUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmSafe(am, triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 10_000L), pending)
    }

    fun ensureReminderChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_REMINDERS) == null) {
            val ch = NotificationChannel(
                CHANNEL_REMINDERS,
                "Callback reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled reminders to return missed or important calls"
            }
            manager.createNotificationChannel(ch)
        }
    }

    private fun scheduleAlarmSafe(am: AlarmManager, triggerAtMs: Long, pending: PendingIntent) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
            }
        }.onFailure {
            runCatching { am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pending) }
        }
    }
}

class FakeCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PowerFeatureScheduler.ACTION_FAKE_CALL) return
        val name = intent.getStringExtra(PowerFeatureScheduler.EXTRA_CALLER_NAME).orEmpty().ifBlank { "Mom" }
        val number = intent.getStringExtra(PowerFeatureScheduler.EXTRA_CALLER_NUMBER).orEmpty().ifBlank { "+1 555 019 2834" }
        CallManager.startFakeIncomingCall(context.applicationContext, name, number)
    }
}

class CallbackReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PowerFeatureScheduler.ACTION_CALLBACK_REMINDER) return
        val name = intent.getStringExtra(PowerFeatureScheduler.EXTRA_CALLER_NAME).orEmpty()
        val number = intent.getStringExtra(PowerFeatureScheduler.EXTRA_CALLER_NUMBER).orEmpty()
        val notifId = intent.getIntExtra(PowerFeatureScheduler.EXTRA_REMINDER_ID, 8001)
        if (number.isBlank()) return

        PowerFeatureScheduler.ensureReminderChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val callIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val callPending = PendingIntent.getActivity(
            context,
            notifId + 1,
            callIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notifId + 2,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, PowerFeatureScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_call_notification)
            .setContentTitle("Call back $name")
            .setContentText("Reminder to call $number")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Call back", callPending)
            .build()

        runCatching { manager.notify(notifId, notif) }
    }
}

class GhostCleanupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PowerFeatureScheduler.ACTION_GHOST_CLEANUP) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                PowerFeaturesStore.initialize(context)
                PowerFeaturesStore.cleanupExpiredGhostCalls(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Android Quick Settings Tile ("Escape Call") so users can trigger a stealthy
 * fake incoming call directly from the notification shade in 1 tap.
 */
class FakeCallTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            val enabled = DialerPreferences.fakeCallEnabled.value
            state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Escape Call"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        DialerPreferences.initialize(applicationContext)
        if (!DialerPreferences.fakeCallEnabled.value) {
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = "Enable in App"
                updateTile()
            }
            return
        }
        val delaySec = DialerPreferences.fakeCallDelaySeconds.value
        PowerFeatureScheduler.scheduleFakeCall(applicationContext)
        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            label = "Ring in ${delaySec}s"
            updateTile()
        }
    }
}

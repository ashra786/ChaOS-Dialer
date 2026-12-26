package com.hyperdial.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.telecom.CallManager
import com.hyperdial.app.ui.components.DialpadTonePlayer

class HyperDialApp : Application() {

    lateinit var callLogRepository: CallLogRepository
        private set

    lateinit var contactsRepository: ContactsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        callLogRepository = CallLogRepository(this)
        contactsRepository = ContactsRepository(this, callLogRepository)
        PhoneNumberHelper.configure(this)
        DialerPreferences.initialize(this)
        DialpadTonePlayer.cleanupLegacyCache(this)
        CallManager.initialize(this, contactsRepository, callLogRepository)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        // Incoming calls channel: sound is null because Telecom system handles ringing & CUSTOM_RINGTONE
        val incomingChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            getString(R.string.channel_incoming_calls),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming call alerts and full-screen call controls"
            setSound(
                null,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build()
            )
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        // Remove obsolete low-importance channel so islands/Live Updates aren't suppressed
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ONGOING_CALLS) }

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING_CALLS,
            getString(R.string.channel_ongoing_calls),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Ongoing call status, live island timer, and hang-up controls"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(incomingChannel)
        manager.createNotificationChannel(ongoingChannel)
    }

    companion object {
        const val CHANNEL_INCOMING_CALLS = "hyperdial_incoming_calls"
        const val CHANNEL_ONGOING_CALLS = "hyperdial_ongoing_calls_v2"
        private const val LEGACY_CHANNEL_ONGOING_CALLS = "hyperdial_ongoing_calls"
    }
}

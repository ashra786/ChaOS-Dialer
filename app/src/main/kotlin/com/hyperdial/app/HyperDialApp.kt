package com.hyperdial.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.hyperdial.app.data.repository.CallLogRepository
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.AppLocalization
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.CallManager
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.ui.components.DialpadTonePlayer

class HyperDialApp : Application(), ImageLoaderFactory {

    lateinit var callLogRepository: CallLogRepository
        private set

    lateinit var contactsRepository: ContactsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        callLogRepository = CallLogRepository(this)
        contactsRepository = ContactsRepository(this, callLogRepository)
        PhoneNumberHelper.configure(this)
        AppLocalization.configure(this)
        DialerPreferences.initialize(this)
        PowerFeaturesStore.initialize(this)
        DialpadTonePlayer.cleanupLegacyCache(this)
        CallManager.initialize(this, contactsRepository, callLogRepository)
        VoipCallController.initialize(this)
        createNotificationChannels()
    }

    /**
     * Lean dialer image loader: caps RAM cache at 10% of heap, disk cache at 12 MB,
     * and prefers RGB_565 bitmaps to cut memory & storage footprint across all Android phones.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.10)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(12L * 1024L * 1024L)
                .build()
        }
        .allowRgb565(true)
        .respectCacheHeaders(false)
        .crossfade(100)
        .build()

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

package com.hyperdial.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.hyperdial.app.data.repository.ContactsRepository
import com.hyperdial.app.data.util.AppLocalization
import com.hyperdial.app.data.util.AppUpdateInfo
import com.hyperdial.app.data.util.AppUpdateManager
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.PowerFeaturesStore
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.ui.components.AppUpdateDialog
import com.hyperdial.app.ui.navigation.HyperDialNavHost
import com.hyperdial.app.ui.theme.HyperDialTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingDialNumber = mutableStateOf<String?>(null)
    private val pendingContactOpen = mutableStateOf<Pair<Long?, String?>?>(null)
    private val availableUpdate = mutableStateOf<AppUpdateInfo?>(null)
    private var lastUpdateCheckSuccessMs = 0L
    private var updateSnoozedUntilMs = 0L
    private var isCheckingForUpdate = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocalization.wrapContextWithDetectedLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)

        val app = application as HyperDialApp
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        val needsOnboarding = !onboardingDone && (
            !PermissionsHelper.hasAllCorePermissions(this) ||
                !PermissionsHelper.isDefaultDialer(this)
            )

        setContent {
            HyperDialTheme {
                HyperDialNavHost(
                    startOnOnboarding = needsOnboarding,
                    pendingDialNumber = pendingDialNumber.value,
                    onConsumeDialNumber = { pendingDialNumber.value = null },
                    pendingContactOpen = pendingContactOpen.value,
                    onConsumeContactOpen = { pendingContactOpen.value = null },
                    onOnboardingCompleted = {
                        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
                    },
                    callLogRepository = app.callLogRepository,
                    contactsRepository = app.contactsRepository
                )

                val update = availableUpdate.value
                if (update != null) {
                    AppUpdateDialog(
                        updateInfo = update,
                        onDismiss = {
                            updateSnoozedUntilMs = System.currentTimeMillis() + UPDATE_LATER_SNOOZE_MS
                            availableUpdate.value = null
                        },
                        onSkipVersion = {
                            AppUpdateManager.skipVersion(this@MainActivity, update.versionCode)
                            availableUpdate.value = null
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh network/SIM country code and 12h/24h clock format (e.g. roaming or SIM swaps)
        PhoneNumberHelper.configure(this)
        AppLocalization.configure(this)
        VoipCallController.ensureConnectedIfEnabled()
        // Clean up any expired 24h ghost call logs silently
        lifecycleScope.launch {
            PowerFeaturesStore.cleanupExpiredGhostCalls(this@MainActivity)
        }
        // Check for updates on resume (not just onCreate) because singleTop dialers stay alive in RAM
        checkForUpdateIfDue()
    }

    private fun checkForUpdateIfDue() {
        if (isCheckingForUpdate || availableUpdate.value != null) return
        val now = System.currentTimeMillis()
        if (now < updateSnoozedUntilMs) return
        if (lastUpdateCheckSuccessMs > 0L && now - lastUpdateCheckSuccessMs < UPDATE_CHECK_COOLDOWN_MS) return

        isCheckingForUpdate = true
        lifecycleScope.launch {
            try {
                AppUpdateManager.checkForUpdate(this@MainActivity, ignoreSkipped = false)
                    .onSuccess { info ->
                        lastUpdateCheckSuccessMs = System.currentTimeMillis()
                        if (info != null) {
                            availableUpdate.value = info
                        }
                    }
                // On failure (offline/Doze), leave lastUpdateCheckSuccessMs unchanged so next resume retries
            } finally {
                isCheckingForUpdate = false
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // Pinned Home screen shortcut deep link
        if (intent.hasExtra(ContactsRepository.EXTRA_OPEN_CONTACT_ID) ||
            intent.hasExtra(ContactsRepository.EXTRA_OPEN_PHONE_NUMBER)
        ) {
            val contactId = intent.getLongExtra(ContactsRepository.EXTRA_OPEN_CONTACT_ID, -1L)
                .takeIf { it > 0L }
            val number = intent.getStringExtra(ContactsRepository.EXTRA_OPEN_PHONE_NUMBER)
                ?.takeIf { it.isNotBlank() }
            if (contactId != null || number != null) {
                pendingContactOpen.value = contactId to number
                return
            }
        }

        // ACTION_DIAL / ACTION_VIEW with tel: scheme
        val action = intent.action
        if (action == Intent.ACTION_DIAL || action == Intent.ACTION_VIEW) {
            val data: Uri? = intent.data
            if (data != null && data.scheme.equals("tel", ignoreCase = true)) {
                val number = Uri.decode(data.schemeSpecificPart.orEmpty())
                if (number.isNotBlank()) {
                    pendingDialNumber.value = number
                }
            } else if (action == Intent.ACTION_DIAL) {
                // Empty ACTION_DIAL opens the dialpad ready for input
                pendingDialNumber.value = " "
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "hyperdial_prefs"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val UPDATE_CHECK_COOLDOWN_MS = 2L * 60L * 1000L
        private const val UPDATE_LATER_SNOOZE_MS = 6L * 60L * 60L * 1000L
    }
}

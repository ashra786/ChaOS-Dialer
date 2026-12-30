package com.hyperdial.app.data.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

enum class CallNoteSaveDestination {
    CLEARED,
    OPENED_NOTES_APP,
    SAVED_LOCALLY
}

data class CallNoteSaveResult(
    val destination: CallNoteSaveDestination,
    val appName: String? = null,
    val title: String = ""
)

/**
 * Opens the device's default Notes app directly using the saved contact name as the note
 * title (falling back to the mobile number only when the number is not saved in contacts).
 * Falls back to ChaOS Dialer's built-in note dialog only if no Notes app is installed.
 */
object NotesIntegrationHelper {

    private const val ACTION_CREATE_NOTE = "com.google.android.gms.actions.CREATE_NOTE"
    private const val EXTRA_NOTE_NAME = "com.google.android.gms.actions.extra.NAME"
    private const val EXTRA_NOTE_TEXT = "com.google.android.gms.actions.extra.TEXT"

    private val KNOWN_NOTES_PACKAGES = listOf(
        "com.miui.notes",
        "com.samsung.android.app.notes",
        "com.google.android.keep",
        "com.oneplus.note",
        "com.coloros.note",
        "com.heytap.notes",
        "com.vivo.notes",
        "com.android.notes",
        "org.fossify.notes",
        "com.simplemobiletools.notes.pro",
        "com.automattic.simplenote",
        "com.evernote",
        "com.microsoft.office.onenote"
    )

    /**
     * Pure JVM-testable title resolver:
     * Uses the saved contact name if provided & valid; otherwise falls back to the mobile number.
     */
    fun resolveNoteTitle(rawNumber: String, contactName: String?): String {
        val trimmedName = contactName?.trim().orEmpty()
        val formattedNumber = PhoneNumberHelper.formatDisplayNumber(rawNumber).ifBlank { rawNumber.trim() }
        val isGeneric = trimmedName.equals("Unknown", ignoreCase = true) ||
            trimmedName.equals("Private number", ignoreCase = true) ||
            trimmedName.equals("Hidden", ignoreCase = true)
        val isJustNumber = trimmedName == rawNumber.trim() || trimmedName == formattedNumber
        return if (trimmedName.isNotEmpty() && !isGeneric && !isJustNumber) {
            trimmedName
        } else {
            formattedNumber
        }
    }

    /**
     * Immediately launches the device's Notes app with the resolved title (contact name if saved,
     * else mobile number). Returns true if launched, false if no Notes app exists on the phone.
     */
    fun openDefaultNotesApp(
        context: Context,
        rawNumber: String,
        initialBody: String = "",
        contactName: String? = null
    ): Boolean {
        val title = resolveNoteTitle(rawNumber, contactName)
        val body = initialBody.trim()
        val pm = context.packageManager

        // 1. Standard Android CREATE_NOTE intent (Google Keep, Samsung Notes, etc.)
        val createNoteIntent = Intent(ACTION_CREATE_NOTE).apply {
            type = "text/plain"
            putExtra(EXTRA_NOTE_NAME, title)
            if (body.isNotEmpty()) putExtra(EXTRA_NOTE_TEXT, body)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val createResolved = runCatching { pm.resolveActivity(createNoteIntent, 0) }.getOrNull()
        if (createResolved?.activityInfo != null) {
            val launched = runCatching {
                context.startActivity(createNoteIntent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        // 2. Targeted ACTION_SEND directly into the phone's default/OEM Notes app
        //    (opens a new note with the title already filled on the first line!)
        val installedNotesPkg = findInstalledNotesPackage(pm)
        if (installedNotesPkg != null) {
            val textPayload = if (body.isNotEmpty()) "$title\n\n$body" else "$title\n"
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(installedNotesPkg)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TITLE, title)
                putExtra(Intent.EXTRA_TEXT, textPayload)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val sendResolved = runCatching { pm.resolveActivity(sendIntent, 0) }.getOrNull()
            if (sendResolved != null) {
                val launched = runCatching {
                    context.startActivity(sendIntent)
                    true
                }.getOrDefault(false)
                if (launched) return true
            }

            // 3. Direct launcher fallback for Notes apps that don't expose ACTION_SEND
            val launchIntent = runCatching {
                pm.getLaunchIntentForPackage(installedNotesPkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (launchIntent != null) {
                if (title.isNotBlank()) {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("Call note title", title))
                }
                val launched = runCatching {
                    context.startActivity(launchIntent)
                    true
                }.getOrDefault(false)
                if (launched) return true
            }
        }

        return false
    }

    fun saveCallNoteWithFallback(
        context: Context,
        rawNumber: String,
        noteText: String,
        contactName: String? = null
    ): CallNoteSaveResult {
        val trimmed = noteText.trim()
        PowerFeaturesStore.saveCallNote(context, rawNumber, trimmed)
        if (trimmed.isEmpty()) {
            return CallNoteSaveResult(destination = CallNoteSaveDestination.CLEARED)
        }

        val title = resolveNoteTitle(rawNumber, contactName)
        val opened = openDefaultNotesApp(context, rawNumber, trimmed, contactName)
        return if (opened) {
            CallNoteSaveResult(
                destination = CallNoteSaveDestination.OPENED_NOTES_APP,
                appName = findInstalledNotesLabel(context.packageManager) ?: "Notes",
                title = title
            )
        } else {
            CallNoteSaveResult(
                destination = CallNoteSaveDestination.SAVED_LOCALLY,
                title = title
            )
        }
    }

    private fun findInstalledNotesLabel(pm: PackageManager): String? {
        val pkg = findInstalledNotesPackage(pm) ?: return null
        return runCatching {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun findInstalledNotesPackage(pm: PackageManager): String? {
        val appNotesIntent = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_NOTES")
        val defaultNotes = runCatching { pm.resolveActivity(appNotesIntent, 0)?.activityInfo?.packageName }.getOrNull()
        if (!defaultNotes.isNullOrBlank()) return defaultNotes

        return KNOWN_NOTES_PACKAGES.firstOrNull { pkg ->
            runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
        }
    }
}

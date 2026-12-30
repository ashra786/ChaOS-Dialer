package com.hyperdial.app.data.util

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
 * Saves call notes into the device's default Notes app (using the contact's phone number
 * as the note title). Always keeps a local copy in PowerFeaturesStore so the Pre-Call
 * Context Card works offline, and gracefully falls back to ChaOS Dialer storage if no
 * Notes app is installed on the phone.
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

    fun saveCallNoteWithFallback(
        context: Context,
        rawNumber: String,
        noteText: String
    ): CallNoteSaveResult {
        val trimmed = noteText.trim()
        PowerFeaturesStore.saveCallNote(context, rawNumber, trimmed)
        if (trimmed.isEmpty()) {
            return CallNoteSaveResult(destination = CallNoteSaveDestination.CLEARED)
        }

        val title = PhoneNumberHelper.formatDisplayNumber(rawNumber).ifBlank { rawNumber.trim() }
        val pm = context.packageManager

        // 1. Standard Android CREATE_NOTE intent (supported by Google Keep, Samsung Notes, etc.)
        val createNoteIntent = Intent(ACTION_CREATE_NOTE).apply {
            type = "text/plain"
            putExtra(EXTRA_NOTE_NAME, title)
            putExtra(EXTRA_NOTE_TEXT, trimmed)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, trimmed)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val createResolved = runCatching { pm.resolveActivity(createNoteIntent, 0) }.getOrNull()
        if (createResolved != null && createResolved.activityInfo != null) {
            val label = runCatching { createResolved.loadLabel(pm).toString() }.getOrNull()
            val launched = runCatching {
                context.startActivity(createNoteIntent)
                true
            }.getOrDefault(false)
            if (launched) {
                return CallNoteSaveResult(
                    destination = CallNoteSaveDestination.OPENED_NOTES_APP,
                    appName = label?.takeIf { it.isNotBlank() } ?: "Notes",
                    title = title
                )
            }
        }

        // 2. Targeted ACTION_SEND directly into the user's installed OEM / default Notes app
        val installedNotesPkg = findInstalledNotesPackage(pm)
        if (installedNotesPkg != null) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(installedNotesPkg)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TITLE, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n\n$trimmed")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val sendResolved = runCatching { pm.resolveActivity(sendIntent, 0) }.getOrNull()
            if (sendResolved != null) {
                val label = runCatching { sendResolved.loadLabel(pm).toString() }.getOrNull()
                val launched = runCatching {
                    context.startActivity(sendIntent)
                    true
                }.getOrDefault(false)
                if (launched) {
                    return CallNoteSaveResult(
                        destination = CallNoteSaveDestination.OPENED_NOTES_APP,
                        appName = label?.takeIf { it.isNotBlank() } ?: "Notes",
                        title = title
                    )
                }
            }
        }

        // 3. Fallback: no Notes app installed on device -> stored strictly inside ChaOS Dialer
        return CallNoteSaveResult(
            destination = CallNoteSaveDestination.SAVED_LOCALLY,
            title = title
        )
    }

    private fun findInstalledNotesPackage(pm: PackageManager): String? {
        // First check explicit system APP_NOTES category
        val appNotesIntent = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_NOTES")
        val defaultNotes = runCatching { pm.resolveActivity(appNotesIntent, 0)?.activityInfo?.packageName }.getOrNull()
        if (!defaultNotes.isNullOrBlank()) return defaultNotes

        // Then check known OEM & popular Notes apps in order
        return KNOWN_NOTES_PACKAGES.firstOrNull { pkg ->
            runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
        }
    }
}

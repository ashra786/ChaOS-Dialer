package com.hyperdial.app.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.ContactsContract
import com.hyperdial.app.data.util.DialerPreferences
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Represents a single item in HyperDial's Blocked numbers & regions OR Exceptions list.
 */
data class BlocklistEntryItem(
    val value: String,
    val normalizedKey: String,
    val contactName: String?,
    val isPrefix: Boolean,
    val blockCalls: Boolean = true,
    val blockSms: Boolean = true,
    val isInSystemBlocklist: Boolean = false
) {
    val modeLabel: String
        get() = when {
            blockCalls && blockSms -> "Block calls and SMS"
            blockCalls -> "Block calls"
            blockSms -> "Block SMS"
            else -> "Calls only"
        }
}

/**
 * Two-way synchronizer between HyperDial's blocklist rules and Android's official cross-dialer
 * BlockedNumberContract + ContactsContract.SEND_TO_VOICEMAIL so blocking or unblocking in
 * HyperDial applies across every dialer on the phone (and vice versa).
 *
 * Note: Xiaomi's legacy proprietary AntiSpamProvider (`content://antispam/...`) is protected
 * by a system-signature permission on HyperOS, so Android exposes only BlockedNumberContract
 * and ContactsContract.SEND_TO_VOICEMAIL to third-party default dialers.
 */
object SystemBlocklistRepository {

    private const val META_PREFS = "hyperdial_blocklist_meta"
    private const val KEY_PREFIX_CALL_OFF = "calls_off_"
    private const val KEY_PREFIX_SMS_OFF = "sms_off_"
    private const val KEY_PREFIX_IS_PREFIX = "is_prefix_"

    fun canUseSystemBlocklist(context: Context): Boolean = try {
        BlockedNumberContract.canCurrentUserBlockNumbers(context)
    } catch (_: Throwable) {
        false
    }

    /**
     * Reads ALL numbers from Android's system BlockedNumberContract (plus HyperDial prefix/SMS flags
     * and contact-name resolution) and keeps DialerPreferences.blockedPatterns in sync.
     */
    suspend fun loadMergedBlockedEntries(
        context: Context,
        contactsRepository: ContactsRepository
    ): List<BlocklistEntryItem> = withContext(Dispatchers.IO) {
        val meta = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
        val systemEntries = LinkedHashMap<String, String>() // normalized -> original display

        if (canUseSystemBlocklist(context)) {
            try {
                context.contentResolver.query(
                    BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    arrayOf(
                        BlockedNumberContract.BlockedNumbers.COLUMN_ID,
                        BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER,
                        BlockedNumberContract.BlockedNumbers.COLUMN_E164_NUMBER
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val origIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER)
                    val e164Idx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_E164_NUMBER)
                    while (cursor.moveToNext()) {
                        val orig = if (origIdx >= 0) cursor.getString(origIdx).orEmpty().trim() else ""
                        val e164 = if (e164Idx >= 0) cursor.getString(e164Idx).orEmpty().trim() else ""
                        val display = orig.ifBlank { e164 }
                        if (display.isNotBlank()) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(display)
                            if (norm.isNotEmpty() && !systemEntries.containsKey(norm)) {
                                systemEntries[norm] = display
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Keep local preferences when platform provider is unavailable
            }
        }

        // Also include contacts marked SEND_TO_VOICEMAIL=1 by another dialer/Contacts app
        if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            try {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.SEND_TO_VOICEMAIL
                    ),
                    "${ContactsContract.CommonDataKinds.Phone.SEND_TO_VOICEMAIL} = 1",
                    null,
                    null
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext()) {
                        val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                        if (num.isNotBlank()) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(num)
                            if (norm.isNotEmpty() && !systemEntries.containsKey(norm)) {
                                systemEntries[norm] = num
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Optional cross-app sync
            }
        }

        val contactByNorm = runCatching { contactsRepository.getContacts() }
            .getOrDefault(emptyList())
            .flatMap { c -> c.phoneNumbers.map { num -> PhoneNumberHelper.normalizeForGrouping(num) to c.displayName } }
            .filter { it.first.isNotEmpty() }
            .toMap()

        val localPatterns = DialerPreferences.blockedPatterns.value
        val merged = LinkedHashMap<String, BlocklistEntryItem>()

        // 1. Add all system-blocked entries first
        systemEntries.forEach { (norm, raw) ->
            val blockCalls = !meta.getBoolean(KEY_PREFIX_CALL_OFF + norm, false)
            val blockSms = !meta.getBoolean(KEY_PREFIX_SMS_OFF + norm, false)
            val isPrefix = meta.getBoolean(KEY_PREFIX_IS_PREFIX + norm, false)
            merged[norm] = BlocklistEntryItem(
                value = raw,
                normalizedKey = norm,
                contactName = contactByNorm[norm],
                isPrefix = isPrefix,
                blockCalls = blockCalls,
                blockSms = blockSms,
                isInSystemBlocklist = true
            )
        }

        // 2. Add HyperDial local patterns (prefixes, SMS-only entries, or entries added before default-dialer role)
        localPatterns.forEach { pattern ->
            val cleaned = pattern.trim()
            if (cleaned.isEmpty()) return@forEach
            val norm = PhoneNumberHelper.normalizeForGrouping(cleaned)
            val key = norm.ifEmpty { cleaned }
            if (!merged.containsKey(key)) {
                val blockCalls = !meta.getBoolean(KEY_PREFIX_CALL_OFF + key, false)
                val blockSms = !meta.getBoolean(KEY_PREFIX_SMS_OFF + key, false)
                val isPrefix = meta.getBoolean(
                    KEY_PREFIX_IS_PREFIX + key,
                    cleaned.filter(Char::isDigit).length in 1..6
                )
                merged[key] = BlocklistEntryItem(
                    value = cleaned,
                    normalizedKey = key,
                    contactName = if (!isPrefix) contactByNorm[norm] else null,
                    isPrefix = isPrefix,
                    blockCalls = blockCalls,
                    blockSms = blockSms,
                    isInSystemBlocklist = false
                )
            }
        }

        // Keep DialerPreferences.blockedPatterns updated with all call-blocked entries for CallManager enforcement
        val mergedAllKeys = merged.values.map { it.value }.toSet()
        if (mergedAllKeys != localPatterns) {
            DialerPreferences.replaceBlockedPatterns(context, mergedAllKeys)
        }

        merged.values.sortedWith(
            compareBy<BlocklistEntryItem> { (it.contactName ?: it.value).lowercase() }
        )
    }

    suspend fun loadExceptionEntries(
        context: Context,
        contactsRepository: ContactsRepository
    ): List<BlocklistEntryItem> = withContext(Dispatchers.IO) {
        val contactByNorm = runCatching { contactsRepository.getContacts() }
            .getOrDefault(emptyList())
            .flatMap { c -> c.phoneNumbers.map { num -> PhoneNumberHelper.normalizeForGrouping(num) to c.displayName } }
            .filter { it.first.isNotEmpty() }
            .toMap()

        DialerPreferences.exceptionPatterns.value.map { raw ->
            val norm = PhoneNumberHelper.normalizeForGrouping(raw)
            val isPrefix = raw.filter(Char::isDigit).length in 1..6
            BlocklistEntryItem(
                value = raw,
                normalizedKey = norm.ifEmpty { raw },
                contactName = if (!isPrefix) contactByNorm[norm] else null,
                isPrefix = isPrefix,
                blockCalls = false,
                blockSms = false,
                isInSystemBlocklist = false
            )
        }.sortedBy { (it.contactName ?: it.value).lowercase() }
    }

    /**
     * Blocks a number/prefix or list of numbers in BOTH HyperDial and Android's system-wide
     * BlockedNumberContract (+ SEND_TO_VOICEMAIL for matching saved contacts) so EVERY dialer
     * on the phone enforces the block until unblocked.
     */
    suspend fun blockEntries(
        context: Context,
        values: List<String>,
        isPrefix: Boolean = false,
        blockCalls: Boolean = true,
        blockSms: Boolean = true
    ): Int = withContext(Dispatchers.IO) {
        val meta = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).edit()
        val canWriteSystem = canUseSystemBlocklist(context)
        val hasWriteContacts = PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)
        val hasReadContacts = PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)

        var addedCount = 0
        val currentLocal = DialerPreferences.blockedPatterns.value.toMutableSet()

        values.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { value ->
            val norm = PhoneNumberHelper.normalizeForGrouping(value).ifEmpty { value }
            meta.putBoolean(KEY_PREFIX_CALL_OFF + norm, !blockCalls)
            meta.putBoolean(KEY_PREFIX_SMS_OFF + norm, !blockSms)
            meta.putBoolean(KEY_PREFIX_IS_PREFIX + norm, isPrefix)

            if (blockCalls || blockSms) {
                currentLocal.add(value)
                addedCount++
            }

            // Write exact phone numbers to Android's cross-dialer BlockedNumberContract
            if (!isPrefix && blockCalls && canWriteSystem) {
                try {
                    if (!BlockedNumberContract.isBlocked(context, value)) {
                        val cv = ContentValues().apply {
                            put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, value)
                        }
                        context.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, cv)
                    }
                } catch (_: Throwable) {
                    // Fallback to local enforcement only
                }
            }

            // Mark matching saved contact SEND_TO_VOICEMAIL = 1 for universal cross-dialer blocking
            if (!isPrefix && blockCalls && hasWriteContacts && hasReadContacts) {
                setContactSendToVoicemail(context, value, sendToVoicemail = true)
            }
        }
        meta.apply()
        DialerPreferences.replaceBlockedPatterns(context, currentLocal)
        addedCount
    }

    /**
     * Unblocks a number/prefix everywhere: HyperDial prefs, Android's BlockedNumberContract,
     * and ContactsContract.SEND_TO_VOICEMAIL.
     */
    suspend fun unblockEntry(
        context: Context,
        rawValue: String
    ) = withContext(Dispatchers.IO) {
        val targetNorm = PhoneNumberHelper.normalizeForGrouping(rawValue).ifEmpty { rawValue.trim() }
        val meta = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).edit()
        meta.remove(KEY_PREFIX_CALL_OFF + targetNorm)
        meta.remove(KEY_PREFIX_SMS_OFF + targetNorm)
        meta.remove(KEY_PREFIX_IS_PREFIX + targetNorm)
        meta.apply()

        val updatedLocal = DialerPreferences.blockedPatterns.value.filterNot { existing ->
            existing.equals(rawValue, ignoreCase = true) ||
                PhoneNumberHelper.normalizeForGrouping(existing) == targetNorm
        }.toSet()
        DialerPreferences.replaceBlockedPatterns(context, updatedLocal)

        if (canUseSystemBlocklist(context)) {
            try {
                // Remove exact + any normalized matching rows (e.g. +91 vs 0 vs plain local)
                BlockedNumberContract.unblock(context, rawValue)
                val idsToDelete = mutableListOf<Long>()
                context.contentResolver.query(
                    BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    arrayOf(
                        BlockedNumberContract.BlockedNumbers.COLUMN_ID,
                        BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER,
                        BlockedNumberContract.BlockedNumbers.COLUMN_E164_NUMBER
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ID)
                    val origIdx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER)
                    val e164Idx = cursor.getColumnIndex(BlockedNumberContract.BlockedNumbers.COLUMN_E164_NUMBER)
                    while (cursor.moveToNext()) {
                        val orig = if (origIdx >= 0) cursor.getString(origIdx).orEmpty() else ""
                        val e164 = if (e164Idx >= 0) cursor.getString(e164Idx).orEmpty() else ""
                        if (PhoneNumberHelper.isSamePhoneNumber(orig, rawValue) ||
                            PhoneNumberHelper.isSamePhoneNumber(e164, rawValue)
                        ) {
                            if (idIdx >= 0) idsToDelete.add(cursor.getLong(idIdx))
                        }
                    }
                }
                idsToDelete.forEach { id ->
                    context.contentResolver.delete(
                        ContentUris.withAppendedId(BlockedNumberContract.BlockedNumbers.CONTENT_URI, id),
                        null,
                        null
                    )
                }
            } catch (_: Throwable) {
                // Safe ignore
            }
        }

        if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS) &&
            PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)
        ) {
            setContactSendToVoicemail(context, rawValue, sendToVoicemail = false)
        }
    }

    /** Returns true if a number should be blocked according to HyperDial call-block flags (ignoring SMS-only entries). */
    fun isCallBlockingEnabledFor(context: Context, pattern: String): Boolean {
        val norm = PhoneNumberHelper.normalizeForGrouping(pattern).ifEmpty { pattern.trim() }
        val meta = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
        return !meta.getBoolean(KEY_PREFIX_CALL_OFF + norm, false)
    }

    private fun setContactSendToVoicemail(context: Context, number: String, sendToVoicemail: Boolean) {
        try {
            val lookupUri = android.net.Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                android.net.Uri.encode(number)
            )
            val contactIds = mutableListOf<Long>()
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    contactIds.add(cursor.getLong(0))
                }
            }
            contactIds.distinct().forEach { contactId ->
                val cv = ContentValues().apply {
                    put(ContactsContract.Contacts.SEND_TO_VOICEMAIL, if (sendToVoicemail) 1 else 0)
                }
                context.contentResolver.update(
                    ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId),
                    cv,
                    null,
                    null
                )
            }
        } catch (_: Throwable) {
            // Optional cross-dialer flag
        }
    }
}

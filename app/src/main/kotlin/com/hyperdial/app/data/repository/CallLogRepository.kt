package com.hyperdial.app.data.repository

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.SubscriptionManager
import com.hyperdial.app.data.model.CallDirection
import com.hyperdial.app.data.model.CallHistoryEntry
import com.hyperdial.app.data.model.GroupedCallLog
import com.hyperdial.app.data.model.RawCallLogRecord
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class CallLogRepository(private val context: Context) {

    private val contentResolver: ContentResolver get() = context.contentResolver

    fun observeCallLogChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
        } catch (_: SecurityException) {
            // Permission not yet granted
        }
        awaitClose {
            try {
                contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
                // Safe ignore
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getGroupedCallLogs(limit: Int = Int.MAX_VALUE): List<GroupedCallLog> =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
                return@withContext emptyList()
            }

            val simMap = loadSimSlotMap()
            val contactLookupMap = loadNormalizedContactMap()
            val rawRecords = ArrayList<RawCallLogRecord>(512)

            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.CACHED_PHOTO_URI,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.GEOCODED_LOCATION,
                CallLog.Calls.PHONE_ACCOUNT_ID
            )

            try {
                // Use null projection first so OEM CNAP/firewall columns (asserted_display_name,
                // call_id_name, preferred_display_name, extra_name, firewalltype, block_reason)
                // load cleanly without throwing on non-Xiaomi devices.
                val cursor = runCatching {
                    contentResolver.query(
                        CallLog.Calls.CONTENT_URI,
                        null,
                        null,
                        null,
                        "${CallLog.Calls.DATE} DESC"
                    )
                }.getOrNull() ?: contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )
                cursor?.use { c ->
                    // Safe getColumnIndex (never throw on OEM ROMs omitting optional columns)
                    val idIdx = c.getColumnIndex(CallLog.Calls._ID)
                    val numIdx = c.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameIdx = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val assertedNameIdx = c.getColumnIndex("asserted_display_name")
                    val callIdNameIdx = c.getColumnIndex("call_id_name")
                    val prefNameIdx = c.getColumnIndex("preferred_display_name")
                    val extraNameIdx = c.getColumnIndex("extra_name")
                    val photoIdx = c.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
                    val typeIdx = c.getColumnIndex(CallLog.Calls.TYPE)
                    val firewallIdx = c.getColumnIndex("firewalltype")
                    val blockReasonIdx = c.getColumnIndex("block_reason")
                    val dateIdx = c.getColumnIndex(CallLog.Calls.DATE)
                    val durIdx = c.getColumnIndex(CallLog.Calls.DURATION)
                    val locIdx = c.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
                    val acctIdx = c.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)

                    var count = 0
                    while (c.moveToNext() && count < limit) {
                        val rawNumber = c.safeString(numIdx)
                        val normalized = PhoneNumberHelper.normalizeForGrouping(rawNumber)
                        val matchedContact = if (normalized.isNotEmpty()) {
                            contactLookupMap[normalized]
                        } else {
                            null
                        }
                        val cachedName = sequenceOf(
                            c.safeString(nameIdx),
                            c.safeString(assertedNameIdx),
                            c.safeString(callIdNameIdx),
                            c.safeString(prefNameIdx),
                            c.safeString(extraNameIdx)
                        ).mapNotNull { com.hyperdial.app.data.util.SpamDetector.cleanCarrierCallerName(it) }
                            .firstOrNull()
                        val cachedPhoto = c.safeString(photoIdx).takeIf { it.isNotBlank() }
                        val accountId = c.safeString(acctIdx).takeIf { it.isNotBlank() }
                        val rawType = c.safeInt(typeIdx)
                        val isOemBlocked = c.safeInt(firewallIdx) > 0 || c.safeInt(blockReasonIdx) > 0
                        val effectiveType = if (isOemBlocked) CallLog.Calls.BLOCKED_TYPE else rawType

                        rawRecords.add(
                            RawCallLogRecord(
                                id = c.safeLong(idIdx),
                                number = rawNumber,
                                cachedName = matchedContact?.displayName ?: cachedName,
                                contactId = matchedContact?.id,
                                lookupKey = matchedContact?.lookupKey,
                                photoUri = matchedContact?.photoUri ?: cachedPhoto,
                                type = effectiveType,
                                dateMs = c.safeLong(dateIdx),
                                durationSec = c.safeLong(durIdx),
                                geocodedLocation = c.safeString(locIdx).takeIf { it.isNotBlank() },
                                phoneAccountId = accountId,
                                simSlotLabel = accountId?.let { simMap[it] }
                            )
                        )
                        count++
                    }
                }
            } catch (_: Throwable) {
                return@withContext emptyList()
            }

            deduplicateCallLogs(rawRecords)
        }

    suspend fun getHistoryForNumbers(
        numbers: List<String>,
        limit: Int = 250
    ): List<CallHistoryEntry> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
            return@withContext emptyList()
        }
        val targetNormalized = numbers
            .map { PhoneNumberHelper.normalizeForGrouping(it) }
            .filter { it.isNotEmpty() }
            .toSet()

        if (targetNormalized.isEmpty()) return@withContext emptyList()

        val simMap = loadSimSlotMap()
        val entries = mutableListOf<CallHistoryEntry>()

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.GEOCODED_LOCATION,
            CallLog.Calls.PHONE_ACCOUNT_ID
        )

        try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val locIdx = cursor.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
                val acctIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)

                while (cursor.moveToNext() && entries.size < limit) {
                    val number = cursor.safeString(numIdx)
                    val normalized = PhoneNumberHelper.normalizeForGrouping(number)
                    if (normalized in targetNormalized) {
                        val accountId = cursor.safeString(acctIdx).takeIf { it.isNotBlank() }
                        entries.add(
                            CallHistoryEntry(
                                id = cursor.safeLong(idIdx),
                                rawNumber = number,
                                formattedNumber = PhoneNumberHelper.formatDisplayNumber(number),
                                direction = CallDirection.fromCallLogType(cursor.safeInt(typeIdx)),
                                dateMs = cursor.safeLong(dateIdx),
                                durationSec = cursor.safeLong(durIdx),
                                simBadge = accountId?.let { simMap[it] },
                                geocodedLocation = cursor.safeString(locIdx).takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }

        entries
    }

    suspend fun getLocationsForNumbers(numbers: List<String>): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
                return@withContext emptyMap()
            }
            val targets = numbers
                .map { PhoneNumberHelper.normalizeForGrouping(it) }
                .filter { it.isNotEmpty() }
                .toSet()
            if (targets.isEmpty()) return@withContext emptyMap()

            val locations = mutableMapOf<String, String>()
            try {
                contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.GEOCODED_LOCATION),
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val locIdx = cursor.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
                    if (numIdx >= 0 && locIdx >= 0) {
                        while (cursor.moveToNext() && locations.size < targets.size) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(cursor.safeString(numIdx))
                            val loc = cursor.safeString(locIdx).trim()
                            if (norm in targets && loc.isNotEmpty() && !locations.containsKey(norm)) {
                                locations[norm] = loc
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                return@withContext emptyMap()
            }
            locations
        }

    suspend fun deleteCallLogEntry(callId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext false
        }
        try {
            contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(callId.toString())
            ) > 0
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Ensures a call rejected by HyperDial's blocklist rules is recorded as CallLog.Calls.BLOCKED_TYPE
     * instead of REJECTED_TYPE (without creating duplicate rows when Telecom also logs it).
     */
    suspend fun markOrInsertBlockedCall(
        rawNumber: String,
        cachedName: String?,
        blockedAtMs: Long
    ) = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext
        }
        // Let Telecom finish writing its own call log entry first to prevent duplicates
        kotlinx.coroutines.delay(900L)
        val trimmed = rawNumber.trim()
        val isBlankOrPrivate = trimmed.isEmpty() || trimmed == "-1" || trimmed == "-2"

        var matchedExistingId: Long? = null
        var matchedType: Int? = null
        var matchedCachedName: String? = null

        if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
            try {
                val minTime = (blockedAtMs - 6_000L).coerceAtLeast(0L)
                contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(
                        CallLog.Calls._ID,
                        CallLog.Calls.NUMBER,
                        CallLog.Calls.TYPE,
                        CallLog.Calls.CACHED_NAME
                    ),
                    "${CallLog.Calls.DATE} >= ?",
                    arrayOf(minTime.toString()),
                    "${CallLog.Calls.DATE} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                    val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                    val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    var checked = 0
                    while (cursor.moveToNext() && checked < 15) {
                        checked++
                        val rowNum = cursor.safeString(numIdx).trim()
                        val matches = if (isBlankOrPrivate) {
                            rowNum.isEmpty() || rowNum == "-1" || rowNum == "-2"
                        } else {
                            PhoneNumberHelper.isSamePhoneNumber(rowNum, trimmed)
                        }
                        if (matches) {
                            matchedExistingId = cursor.safeLong(idIdx)
                            matchedType = cursor.safeInt(typeIdx)
                            matchedCachedName = cursor.safeString(nameIdx).takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
                // Fall back to direct insert below if query fails
            }
        }

        try {
            val existingId = matchedExistingId
            if (existingId != null && existingId > 0L) {
                if (matchedType == CallLog.Calls.REJECTED_TYPE || matchedType == CallLog.Calls.MISSED_TYPE) {
                    val values = android.content.ContentValues().apply {
                        put(CallLog.Calls.TYPE, CallLog.Calls.BLOCKED_TYPE)
                        if (matchedCachedName.isNullOrBlank() && !cachedName.isNullOrBlank()) {
                            put(CallLog.Calls.CACHED_NAME, cachedName)
                        }
                    }
                    contentResolver.update(
                        CallLog.Calls.CONTENT_URI,
                        values,
                        "${CallLog.Calls._ID} = ?",
                        arrayOf(existingId.toString())
                    )
                }
            } else {
                val values = android.content.ContentValues().apply {
                    put(CallLog.Calls.NUMBER, trimmed)
                    put(CallLog.Calls.TYPE, CallLog.Calls.BLOCKED_TYPE)
                    put(CallLog.Calls.DATE, blockedAtMs)
                    put(CallLog.Calls.DURATION, 0L)
                    put(CallLog.Calls.NEW, 1)
                    put(CallLog.Calls.IS_READ, 1)
                    if (!cachedName.isNullOrBlank()) {
                        put(CallLog.Calls.CACHED_NAME, cachedName)
                    }
                }
                contentResolver.insert(CallLog.Calls.CONTENT_URI, values)
            }
        } catch (_: Throwable) {
            // Some OEMs restrict direct call-log inserts if role was revoked
        }
    }

    /**
     * Loads blocked/call timestamps for a Recents entry, including blank/private blocked numbers
     * and all numbers belonging to a saved contact.
     */
    suspend fun getBlockedCallHistoryForEntry(
        contactId: Long?,
        rawNumber: String,
        limit: Int = 25
    ): List<CallHistoryEntry> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
            return@withContext emptyList()
        }
        val trimmed = rawNumber.trim()
        val isBlankOrPrivate = trimmed.isEmpty() || trimmed == "-1" || trimmed == "-2"
        val targets = LinkedHashSet<String>()
        if (!isBlankOrPrivate) {
            val norm = PhoneNumberHelper.normalizeForGrouping(trimmed)
            if (norm.isNotEmpty()) targets.add(norm)
        }
        if (contactId != null && contactId > 0L &&
            PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)
        ) {
            try {
                contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId.toString()),
                    null
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (numIdx >= 0) {
                        while (cursor.moveToNext()) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(cursor.safeString(numIdx))
                            if (norm.isNotEmpty()) targets.add(norm)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Keep fallback target
            }
        }
        val simMap = loadSimSlotMap()
        val entries = mutableListOf<CallHistoryEntry>()
        try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.GEOCODED_LOCATION,
                    CallLog.Calls.PHONE_ACCOUNT_ID
                ),
                "${CallLog.Calls.TYPE} = ?",
                arrayOf(CallLog.Calls.BLOCKED_TYPE.toString()),
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val locIdx = cursor.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
                val acctIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                while (cursor.moveToNext() && entries.size < limit) {
                    val number = cursor.safeString(numIdx).trim()
                    val matches = if (isBlankOrPrivate) {
                        number.isEmpty() || number == "-1" || number == "-2"
                    } else {
                        PhoneNumberHelper.normalizeForGrouping(number) in targets
                    }
                    if (matches) {
                        val accountId = cursor.safeString(acctIdx).takeIf { it.isNotBlank() }
                        entries.add(
                            CallHistoryEntry(
                                id = cursor.safeLong(idIdx),
                                rawNumber = number,
                                formattedNumber = PhoneNumberHelper.formatDisplayNumber(number),
                                direction = CallDirection.fromCallLogType(cursor.safeInt(typeIdx)),
                                dateMs = cursor.safeLong(dateIdx),
                                durationSec = cursor.safeLong(durIdx),
                                simBadge = accountId?.let { simMap[it] },
                                geocodedLocation = cursor.safeString(locIdx).takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        entries
    }

    /** Returns all raw blocked call logs (both platform BLOCKED_TYPE and OEM firewall-blocked rows), sorted latest first. */
    suspend fun getAllBlockedCallEntries(limit: Int = 500): List<RawCallLogRecord> =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
                return@withContext emptyList()
            }
            val simMap = loadSimSlotMap()
            val contactLookupMap = loadNormalizedContactMap()
            val out = mutableListOf<RawCallLogRecord>()
            val baseColumns = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.CACHED_PHOTO_URI,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.GEOCODED_LOCATION,
                CallLog.Calls.PHONE_ACCOUNT_ID
            )
            try {
                val cursor = runCatching {
                    contentResolver.query(
                        CallLog.Calls.CONTENT_URI,
                        null,
                        null,
                        null,
                        "${CallLog.Calls.DATE} DESC"
                    )
                }.getOrNull() ?: contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    baseColumns,
                    "${CallLog.Calls.TYPE} = ?",
                    arrayOf(CallLog.Calls.BLOCKED_TYPE.toString()),
                    "${CallLog.Calls.DATE} DESC"
                )
                cursor?.use { c ->
                    val idIdx = c.getColumnIndex(CallLog.Calls._ID)
                    val numIdx = c.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameIdx = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val assertedNameIdx = c.getColumnIndex("asserted_display_name")
                    val callIdNameIdx = c.getColumnIndex("call_id_name")
                    val photoIdx = c.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
                    val typeIdx = c.getColumnIndex(CallLog.Calls.TYPE)
                    val firewallIdx = c.getColumnIndex("firewalltype")
                    val blockReasonIdx = c.getColumnIndex("block_reason")
                    val dateIdx = c.getColumnIndex(CallLog.Calls.DATE)
                    val durIdx = c.getColumnIndex(CallLog.Calls.DURATION)
                    val locIdx = c.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
                    val acctIdx = c.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                    while (c.moveToNext() && out.size < limit) {
                        val isBlocked = c.safeInt(typeIdx) == CallLog.Calls.BLOCKED_TYPE ||
                            c.safeInt(firewallIdx) > 0 ||
                            c.safeInt(blockReasonIdx) > 0
                        if (!isBlocked) continue
                        val rawNumber = c.safeString(numIdx)
                        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
                        val matched = if (norm.isNotEmpty()) contactLookupMap[norm] else null
                        val cachedName = sequenceOf(
                            c.safeString(nameIdx),
                            c.safeString(assertedNameIdx),
                            c.safeString(callIdNameIdx)
                        ).mapNotNull { com.hyperdial.app.data.util.SpamDetector.cleanCarrierCallerName(it) }
                            .firstOrNull()
                        val accountId = c.safeString(acctIdx).takeIf { it.isNotBlank() }
                        out.add(
                            RawCallLogRecord(
                                id = c.safeLong(idIdx),
                                number = rawNumber,
                                cachedName = matched?.displayName ?: cachedName,
                                contactId = matched?.id,
                                lookupKey = matched?.lookupKey,
                                photoUri = matched?.photoUri ?: c.safeString(photoIdx).takeIf { it.isNotBlank() },
                                type = CallLog.Calls.BLOCKED_TYPE,
                                dateMs = c.safeLong(dateIdx),
                                durationSec = c.safeLong(durIdx),
                                geocodedLocation = c.safeString(locIdx).takeIf { it.isNotBlank() },
                                phoneAccountId = accountId,
                                simSlotLabel = accountId?.let { simMap[it] }
                            )
                        )
                    }
                }
            } catch (_: Throwable) {
                return@withContext emptyList()
            }
            out
        }

    /** Deletes all blocked call log entries across the entire call log. */
    suspend fun deleteAllBlockedCalls(): Int = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext 0
        }
        val entries = getAllBlockedCallEntries(limit = 1000)
        if (entries.isEmpty()) return@withContext 0
        var deleted = 0
        entries.map { it.id.toString() }.chunked(100).forEach { batch ->
            val ph = batch.joinToString(",") { "?" }
            runCatching {
                deleted += contentResolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    "${CallLog.Calls._ID} IN ($ph)",
                    batch.toTypedArray()
                )
            }
        }
        deleted
    }

    /** Deletes all blocked call log entries matching a single caller (or blank/private caller). */
    suspend fun deleteBlockedCallsForCaller(
        contactId: Long?,
        rawNumber: String
    ): Int = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG) ||
            !PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)
        ) {
            return@withContext 0
        }
        val entries = getBlockedCallHistoryForEntry(contactId, rawNumber, limit = 500)
        if (entries.isEmpty()) return@withContext 0
        var deleted = 0
        entries.map { it.id.toString() }.chunked(100).forEach { batch ->
            val ph = batch.joinToString(",") { "?" }
            runCatching {
                deleted += contentResolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    "${CallLog.Calls._ID} IN ($ph)",
                    batch.toTypedArray()
                )
            }
        }
        deleted
    }

    /**
     * Deletes every call log entry belonging to the given contact (all saved numbers)
     * or matching the normalized fallback phone number, instead of only the latest row.
     */
    suspend fun deleteAllCallHistoryForContact(
        contactId: Long?,
        fallbackNumber: String
    ): Int = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG) ||
            !PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)
        ) {
            return@withContext 0
        }

        val targetNormalized = LinkedHashSet<String>()
        val rawFall = fallbackNumber.trim()
        if (rawFall.isNotEmpty()) {
            val norm = PhoneNumberHelper.normalizeForGrouping(rawFall)
            if (norm.isNotEmpty()) targetNormalized.add(norm)
        }

        // Gather all phone numbers saved under this contact so every number's history is removed
        if (contactId != null && contactId > 0L &&
            PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)
        ) {
            try {
                contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(contactId.toString()),
                    null
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (numIdx >= 0) {
                        while (cursor.moveToNext()) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(cursor.safeString(numIdx))
                            if (norm.isNotEmpty()) targetNormalized.add(norm)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Continue with fallback number
            }
        }

        if (targetNormalized.isEmpty()) return@withContext 0

        val idsToDelete = mutableListOf<String>()
        try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                if (idIdx >= 0 && numIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val norm = PhoneNumberHelper.normalizeForGrouping(cursor.safeString(numIdx))
                        if (norm in targetNormalized) {
                            idsToDelete.add(cursor.safeLong(idIdx).toString())
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext 0
        }

        if (idsToDelete.isEmpty()) return@withContext 0

        var deletedTotal = 0
        idsToDelete.chunked(100).forEach { batch ->
            val placeholders = batch.joinToString(",") { "?" }
            try {
                deletedTotal += contentResolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    "${CallLog.Calls._ID} IN ($placeholders)",
                    batch.toTypedArray()
                )
            } catch (_: Throwable) {
                // Ignore partial batch failure
            }
        }
        deletedTotal
    }

    suspend fun clearAllCallLogs(): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext false
        }
        try {
            contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun loadSimSlotMap(): Map<String, String> {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE)) {
            return emptyMap()
        }
        return try {
            val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)
                ?: return emptyMap()
            val activeSubs = subscriptionManager.activeSubscriptionInfoList ?: return emptyMap()
            if (activeSubs.size <= 1) return emptyMap()
            buildMap {
                activeSubs.forEach { info ->
                    val label = "SIM ${info.simSlotIndex + 1}"
                    put(info.subscriptionId.toString(), label)
                    info.iccId?.takeIf { it.isNotBlank() }?.let { put(it, label) }
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private data class ContactMatch(
        val id: Long,
        val lookupKey: String,
        val displayName: String,
        val photoUri: String?
    )

    private fun loadNormalizedContactMap(): Map<String, ContactMatch> {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            return emptyMap()
        }
        val map = HashMap<String, ContactMatch>(512)
        try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val number = cursor.safeString(numIdx)
                    val normalized = PhoneNumberHelper.normalizeForGrouping(number)
                    if (normalized.isNotEmpty() && !map.containsKey(normalized)) {
                        val displayName = cursor.safeString(nameIdx).takeIf { it.isNotBlank() } ?: continue
                        map[normalized] = ContactMatch(
                            id = cursor.safeLong(idIdx),
                            lookupKey = cursor.safeString(lookupIdx),
                            displayName = displayName,
                            photoUri = cursor.safeString(photoIdx).takeIf { it.isNotBlank() }
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            return emptyMap()
        }
        return map
    }

    private fun Cursor.safeString(index: Int): String =
        if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""

    private fun Cursor.safeLong(index: Int): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else 0L

    private fun Cursor.safeInt(index: Int): Int =
        if (index >= 0 && !isNull(index)) getInt(index) else 0

    companion object {
        /**
         * Pure deduplication function: sorts records newest-first, groups by CONTACT_ID when
         * available or by normalized phone number otherwise, and precomputes display strings
         * off the UI thread so LazyColumn scrolling remains 120fps smooth.
         */
        fun deduplicateCallLogs(
            records: List<RawCallLogRecord>,
            nowMs: Long = System.currentTimeMillis(),
            countryIso: String = PhoneNumberHelper.defaultCountryIso
        ): List<GroupedCallLog> {
            if (records.isEmpty()) return emptyList()

            val sorted = records.sortedByDescending { it.dateMs }
            val groups = LinkedHashMap<String, MutableList<RawCallLogRecord>>(sorted.size / 2 + 1)

            for (record in sorted) {
                val normalized = PhoneNumberHelper.normalizeForGrouping(record.number, countryIso)
                val key = when {
                    record.contactId != null && record.contactId > 0L -> "contact_${record.contactId}"
                    normalized.isNotEmpty() -> "num_$normalized"
                    else -> "raw_${record.id}"
                }
                groups.getOrPut(key) { mutableListOf() }.add(record)
            }

            return groups.map { (key, entries) ->
                val latest = entries.first()
                val formatted = PhoneNumberHelper.formatDisplayNumber(latest.number)
                val resolvedName = latest.cachedName?.takeIf { it.isNotBlank() }
                val direction = CallDirection.fromCallLogType(latest.type)
                val missedCount = entries.count {
                    CallDirection.fromCallLogType(it.type).isMissedOrRejected
                }
                val firstLocation = entries.firstNotNullOfOrNull { it.geocodedLocation }
                val timestampText = PhoneNumberHelper.formatRecentsTimestamp(latest.dateMs, nowMs)
                val subtitleText = buildString {
                    if (timestampText.isNotEmpty()) append(timestampText)
                    val trailing = when {
                        direction == CallDirection.BLOCKED -> "Blocked call"
                        !firstLocation.isNullOrBlank() -> firstLocation
                        resolvedName != null && formatted.isNotBlank() && formatted != resolvedName -> formatted
                        direction == CallDirection.MISSED -> "Missed call"
                        direction == CallDirection.REJECTED -> "Declined"
                        else -> ""
                    }
                    if (trailing.isNotEmpty()) {
                        if (isNotEmpty()) append(if (direction == CallDirection.BLOCKED) " · " else " ")
                        append(trailing)
                    }
                }

                GroupedCallLog(
                    groupKey = key,
                    latestCallId = latest.id,
                    contactId = latest.contactId,
                    lookupKey = latest.lookupKey,
                    displayName = resolvedName ?: formatted,
                    isSavedContact = latest.contactId != null && latest.contactId > 0L,
                    rawNumber = latest.number,
                    formattedNumber = formatted,
                    photoUri = latest.photoUri,
                    direction = direction,
                    latestDateMs = latest.dateMs,
                    durationSec = latest.durationSec,
                    totalCount = entries.size,
                    missedCount = missedCount,
                    geocodedLocation = firstLocation,
                    simBadge = latest.simSlotLabel,
                    timestampText = timestampText,
                    subtitleText = subtitleText
                )
            }
        }
    }

    /**
     * Looks up a previously captured carrier/CNAP SIM-owner name from CallLog.Calls
     * for an unsaved incoming number (reads OEM columns safely without throwing).
     */
    suspend fun lookupCachedCallerName(rawNumber: String): String? = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CALL_LOG)) {
            return@withContext null
        }
        val targetNorm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (targetNorm.isEmpty()) return@withContext null

        val cursor = runCatching {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                null,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )
        }.getOrNull() ?: return@withContext null

        cursor.use { c ->
            val numIdx = c.getColumnIndex(CallLog.Calls.NUMBER)
            val candidateCols = listOf(
                c.getColumnIndex("asserted_display_name"),
                c.getColumnIndex("call_id_name"),
                c.getColumnIndex("preferred_display_name"),
                c.getColumnIndex("extra_name"),
                c.getColumnIndex(CallLog.Calls.CACHED_NAME)
            ).filter { it >= 0 }
            if (numIdx < 0 || candidateCols.isEmpty()) return@withContext null

            var scanned = 0
            while (c.moveToNext() && scanned < 250) {
                scanned++
                val num = c.getString(numIdx).orEmpty()
                if (PhoneNumberHelper.normalizeForGrouping(num) != targetNorm) continue
                for (colIdx in candidateCols) {
                    val cleaned = com.hyperdial.app.data.util.SpamDetector
                        .cleanCarrierCallerName(c.getString(colIdx))
                    if (cleaned != null) return@withContext cleaned
                }
            }
        }
        null
    }
}

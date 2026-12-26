package com.hyperdial.app.data.repository

import android.Manifest
import android.accounts.Account
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.database.ContentObserver
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.BlockedNumberContract
import android.provider.ContactsContract
import android.provider.Settings
import android.provider.VoicemailContract
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.hyperdial.app.MainActivity
import com.hyperdial.app.data.model.ConnectedAppGroup
import com.hyperdial.app.data.model.ConnectedAppInfo
import com.hyperdial.app.data.model.ContactAccountBucket
import com.hyperdial.app.data.model.ContactDetail
import com.hyperdial.app.data.model.SaveContactAccountOption
import com.hyperdial.app.data.model.SaveContactDraft
import com.hyperdial.app.data.model.ContactGroupInfo
import com.hyperdial.app.data.model.ContactSummary
import com.hyperdial.app.data.model.ContactsSyncSummary
import com.hyperdial.app.data.model.GoogleAccountSyncInfo
import com.hyperdial.app.data.model.OwnerProfileInfo
import com.hyperdial.app.data.model.PhoneNumberInfo
import com.hyperdial.app.data.model.StructuredNameParts
import com.hyperdial.app.data.model.VoicemailStatusInfo
import com.hyperdial.app.data.util.ContactWallpaperStore
import com.hyperdial.app.data.util.PermissionsHelper
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.data.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed class BlockOperationResult {
    data class Success(val isBlocked: Boolean) : BlockOperationResult()
    data object RequiresDefaultDialer : BlockOperationResult()
    data class Failure(val message: String) : BlockOperationResult()
}

data class CallerIdentity(
    val contactId: Long?,
    val displayName: String,
    val photoUri: String?,
    val locationLabel: String?,
    val callingWallpaperUri: String? = null
)

data class DuplicateContactMatch(
    val contactId: Long,
    val displayName: String,
    val matchedNumber: String
)

class ContactsRepository(
    private val context: Context,
    private val callLogRepository: CallLogRepository
) {
    private val contentResolver: ContentResolver get() = context.contentResolver

    fun observeContactsChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
        awaitClose {
            try {
                contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
                // Ignore
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Loads ALL contacts across device, SIM, and synced Google accounts by querying
     * Contacts.CONTENT_URI directly (without filtering out non-phone or hidden-group rows),
     * then joining all phone numbers and Google account attribution.
     */
    suspend fun getContacts(): List<ContactSummary> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            return@withContext emptyList()
        }

        // 1. Collect phone numbers indexed by CONTACT_ID
        val phoneMap = HashMap<Long, MutableList<String>>(512)
        val phoneSeenMap = HashMap<Long, MutableSet<String>>(512)
        try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idIdx >= 0 && numIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val contactId = cursor.safeLong(idIdx)
                        val num = cursor.safeString(numIdx).trim()
                        if (num.isNotEmpty()) {
                            val norm = PhoneNumberHelper.normalizeForGrouping(num)
                            val seen = phoneSeenMap.getOrPut(contactId) { HashSet() }
                            if (seen.add(norm)) {
                                phoneMap.getOrPut(contactId) { ArrayList(2) }.add(num)
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Continue with Contacts table
        }

        // 2. Discover account membership per contact (Google, Xiaomi, Telegram, WhatsApp, Meet, Signal, Device)
        val googleContactIds = HashSet<Long>(512)
        val contactAccountKeys = HashMap<Long, MutableSet<String>>(512)
        try {
            contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.RawContacts.CONTACT_ID,
                    ContactsContract.RawContacts.ACCOUNT_TYPE,
                    ContactsContract.RawContacts.ACCOUNT_NAME
                ),
                "${ContactsContract.RawContacts.DELETED} = 0",
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
                val typeIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
                val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                if (idIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val contactId = cursor.safeLong(idIdx)
                        val type = cursor.safeString(typeIdx).trim()
                        val name = cursor.safeString(nameIdx).trim()
                        if (GOOGLE_ACCOUNT_TYPE.equals(type, ignoreCase = true)) {
                            googleContactIds.add(contactId)
                        }
                        val accountKey = if (type.isNotEmpty()) "$type|$name" else "local|Device"
                        contactAccountKeys.getOrPut(contactId) { HashSet(2) }.add(accountKey)
                    }
                }
            }
        } catch (_: Throwable) {
            // Non-fatal
        }

        // 3. Query ALL Contacts rows (includes Google-synced, Xiaomi, SIM, WhatsApp-linked, email-only, etc.)
        val results = ArrayList<ContactSummary>(512)
        try {
            contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.LOOKUP_KEY,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.PHOTO_URI,
                    ContactsContract.Contacts.STARRED,
                    ContactsContract.Contacts.HAS_PHONE_NUMBER
                ),
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val keyIdx = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
                val starIdx = cursor.getColumnIndex(ContactsContract.Contacts.STARRED)

                if (idIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val contactId = cursor.safeLong(idIdx)
                        val numbers = phoneMap[contactId].orEmpty()
                        val rawName = cursor.safeString(nameIdx).trim()
                        val displayName = when {
                            rawName.isNotEmpty() -> rawName
                            numbers.isNotEmpty() -> numbers.first()
                            else -> continue
                        }
                        results.add(
                            ContactSummary(
                                id = contactId,
                                lookupKey = cursor.safeString(keyIdx),
                                displayName = displayName,
                                photoUri = cursor.safeString(photoIdx).takeIf { it.isNotBlank() },
                                isStarred = cursor.safeInt(starIdx) == 1,
                                phoneNumbers = numbers,
                                primaryNumber = numbers.firstOrNull(),
                                sortLetter = PhoneNumberHelper.deriveSortLetter(displayName),
                                isGoogleSynced = contactId in googleContactIds,
                                hasPhoneNumber = numbers.isNotEmpty(),
                                accountKeys = contactAccountKeys[contactId].orEmpty()
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }

        results.sortWith(
            compareBy<ContactSummary> { if (it.sortLetter == "#") 1 else 0 }
                .thenBy { it.sortLetter }
                .thenBy { it.displayName.lowercase(Locale.ROOT) }
        )
        results
    }

    /**
     * Builds dynamic HyperOS Contacts account filter buckets with exact member counts
     * (All contacts, Google accounts, Xiaomi Account, WhatsApp, Telegram, Meet, Signal, etc.).
     */
    fun buildAccountBuckets(contacts: List<ContactSummary>): List<ContactAccountBucket> {
        val counts = HashMap<String, Int>()
        contacts.forEach { contact ->
            contact.accountKeys.forEach { key ->
                counts[key] = (counts[key] ?: 0) + 1
            }
        }

        val dynamicBuckets = counts.entries
            .map { (key, count) ->
                val parts = key.split('|', limit = 2)
                val type = parts.getOrNull(0).orEmpty()
                val name = parts.getOrNull(1).orEmpty()
                val friendlyLabel = friendlyAccountLabel(type, name)
                val subtitle = if (name.isNotBlank()) name else friendlyLabel
                ContactAccountBucket(
                    key = key,
                    label = "$friendlyLabel ($count ${if (count == 1) "person" else "people"})",
                    subtitle = subtitle,
                    accountType = type.ifBlank { null },
                    accountName = name.ifBlank { null },
                    count = count
                )
            }
            .sortedWith(
                compareBy<ContactAccountBucket> {
                    when {
                        it.accountType.equals(GOOGLE_ACCOUNT_TYPE, ignoreCase = true) -> 0
                        it.accountType?.contains("xiaomi", ignoreCase = true) == true -> 1
                        else -> 2
                    }
                }.thenByDescending { it.count }
            )

        val allBucket = ContactAccountBucket(
            key = ACCOUNT_FILTER_ALL,
            label = "All contacts (${contacts.size} ${if (contacts.size == 1) "person" else "people"})",
            subtitle = "All synced accounts",
            accountType = null,
            accountName = null,
            count = contacts.size
        )
        return listOf(allBucket) + dynamicBuckets
    }

    private fun friendlyAccountLabel(accountType: String, accountName: String): String {
        val lower = accountType.lowercase(Locale.ROOT)
        return when {
            lower == "com.google" -> "Google"
            lower.contains("xiaomi") -> "Xiaomi Account"
            lower.contains("whatsapp") -> "WhatsApp"
            lower.contains("telegram") -> "Telegram"
            lower.contains("tachyon") || lower.contains("meetings") -> "Meet"
            lower.contains("securesms") || lower.contains("signal") -> "Signal"
            lower.contains("local") || lower.contains("phone") || lower.isEmpty() -> "Device"
            else -> accountName.ifBlank { accountType.substringAfterLast('.') }
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    suspend fun getOwnerProfile(): OwnerProfileInfo? = withContext(Dispatchers.IO) {
        if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            try {
                contentResolver.query(
                    ContactsContract.Profile.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Profile.DISPLAY_NAME_PRIMARY,
                        ContactsContract.Profile.PHOTO_URI
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                        val photo = cursor.getString(1)?.takeIf { it.isNotBlank() }
                        if (name != null) {
                            return@withContext OwnerProfileInfo(
                                displayName = name,
                                subtitle = "My card",
                                photoUri = photo
                            )
                        }
                    }
                }
            } catch (_: Throwable) {
                // Fall back to Google account
            }
        }

        val googleAccounts = discoverGoogleAccountNames()
        val firstAccount = googleAccounts.firstOrNull()
        if (firstAccount != null) {
            OwnerProfileInfo(
                displayName = firstAccount.substringBefore('@').replace('.', ' ').replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                },
                subtitle = firstAccount,
                photoUri = null
            )
        } else {
            null
        }
    }

    suspend fun getContactGroups(): List<ContactGroupInfo> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            return@withContext emptyList()
        }
        val groups = mutableListOf<ContactGroupInfo>()
        try {
            contentResolver.query(
                ContactsContract.Groups.CONTENT_SUMMARY_URI,
                arrayOf(
                    ContactsContract.Groups._ID,
                    ContactsContract.Groups.TITLE,
                    ContactsContract.Groups.ACCOUNT_NAME,
                    ContactsContract.Groups.ACCOUNT_TYPE,
                    ContactsContract.Groups.SUMMARY_COUNT
                ),
                "${ContactsContract.Groups.DELETED} = 0 AND ${ContactsContract.Groups.GROUP_VISIBLE} = 1",
                null,
                "${ContactsContract.Groups.TITLE} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Groups._ID)
                val titleIdx = cursor.getColumnIndex(ContactsContract.Groups.TITLE)
                val accNameIdx = cursor.getColumnIndex(ContactsContract.Groups.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndex(ContactsContract.Groups.ACCOUNT_TYPE)
                val countIdx = cursor.getColumnIndex(ContactsContract.Groups.SUMMARY_COUNT)

                if (idIdx >= 0 && titleIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val title = cursor.safeString(titleIdx).trim()
                        if (title.isEmpty() || title.startsWith("System Group:", ignoreCase = true)) continue
                        groups.add(
                            ContactGroupInfo(
                                id = cursor.safeLong(idIdx),
                                title = title,
                                accountName = cursor.safeString(accNameIdx).takeIf { it.isNotBlank() },
                                accountType = cursor.safeString(accTypeIdx).takeIf { it.isNotBlank() },
                                memberCount = cursor.safeInt(countIdx)
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        groups
    }

    suspend fun getGoogleSyncSummary(allContacts: List<ContactSummary>): ContactsSyncSummary =
        withContext(Dispatchers.IO) {
            val googleCount = allContacts.count { it.isGoogleSynced }
            val localCount = (allContacts.size - googleCount).coerceAtLeast(0)
            val perAccountCounts = HashMap<String, HashSet<Long>>()

            if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
                try {
                    contentResolver.query(
                        ContactsContract.RawContacts.CONTENT_URI,
                        arrayOf(
                            ContactsContract.RawContacts.CONTACT_ID,
                            ContactsContract.RawContacts.ACCOUNT_NAME,
                            ContactsContract.RawContacts.ACCOUNT_TYPE
                        ),
                        "${ContactsContract.RawContacts.DELETED} = 0 AND ${ContactsContract.RawContacts.ACCOUNT_TYPE} = ?",
                        arrayOf(GOOGLE_ACCOUNT_TYPE),
                        null
                    )?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
                        val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                        if (idIdx >= 0 && nameIdx >= 0) {
                            while (cursor.moveToNext()) {
                                val accName = cursor.safeString(nameIdx).takeIf { it.isNotBlank() } ?: continue
                                perAccountCounts.getOrPut(accName) { HashSet() }.add(cursor.safeLong(idIdx))
                            }
                        }
                    }
                } catch (_: Throwable) {
                    // Ignore
                }
            }

            val allAccountNames = (discoverGoogleAccountNames() + perAccountCounts.keys).distinct()
            val accountInfos = allAccountNames.map { name ->
                val account = Account(name, GOOGLE_ACCOUNT_TYPE)
                val autoSync = runCatching {
                    ContentResolver.getSyncAutomatically(account, ContactsContract.AUTHORITY)
                }.getOrDefault(false)
                val active = runCatching {
                    ContentResolver.isSyncActive(account, ContactsContract.AUTHORITY)
                }.getOrDefault(false)
                GoogleAccountSyncInfo(
                    accountName = name,
                    isAutoSyncEnabled = autoSync,
                    isSyncActive = active,
                    contactCount = perAccountCounts[name]?.size ?: 0
                )
            }

            ContactsSyncSummary(
                totalContacts = allContacts.size,
                googleContactsCount = googleCount,
                localContactsCount = localCount,
                accounts = accountInfos
            )
        }

    /**
     * Triggers an immediate manual expedited Google Contacts sync across all discovered
     * Google accounts on the device.
     */
    suspend fun triggerGoogleContactsSync(): Result<Int> = withContext(Dispatchers.IO) {
        val accountNames = discoverGoogleAccountNames()
        if (accountNames.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No Google accounts detected. Open Account Sync settings to sign in.")
            )
        }
        return@withContext try {
            val extras = Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
            }
            accountNames.forEach { name ->
                val account = Account(name, GOOGLE_ACCOUNT_TYPE)
                runCatching {
                    ContentResolver.setSyncAutomatically(account, ContactsContract.AUTHORITY, true)
                }
                ContentResolver.requestSync(account, ContactsContract.AUTHORITY, extras)
            }
            Result.success(accountNames.size)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun createAccountSyncSettingsIntent(): Intent {
        return Intent(Settings.ACTION_SYNC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun discoverGoogleAccountNames(): List<String> {
        val names = LinkedHashSet<String>()
        try {
            val accountManager = AccountManager.get(context)
            accountManager.getAccountsByType(GOOGLE_ACCOUNT_TYPE).forEach { account ->
                if (account.name.isNotBlank()) names.add(account.name)
            }
        } catch (_: Throwable) {
            // Fall back to RawContacts discovery
        }
        if (PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            try {
                contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.ACCOUNT_NAME),
                    "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                    arrayOf(GOOGLE_ACCOUNT_TYPE),
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        cursor.getString(0)?.takeIf { it.isNotBlank() }?.let { names.add(it) }
                    }
                }
            } catch (_: Throwable) {
                // Ignore
            }
        }
        return names.toList()
    }

    suspend fun lookupCallerIdentity(rawNumber: String): CallerIdentity = withContext(Dispatchers.IO) {
        val formatted = PhoneNumberHelper.formatDisplayNumber(rawNumber)
        if (rawNumber.isBlank() ||
            !PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)
        ) {
            return@withContext CallerIdentity(
                contactId = null,
                displayName = formatted,
                photoUri = null,
                locationLabel = null
            )
        }

        try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawNumber)
            )
            contentResolver.query(
                lookupUri,
                arrayOf(
                    ContactsContract.PhoneLookup._ID,
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.TYPE,
                    ContactsContract.PhoneLookup.LABEL
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: formatted
                    val photo = cursor.getString(2)?.takeIf { it.isNotBlank() }
                    val type = cursor.getInt(3)
                    val label = cursor.getString(4)
                    val typeLabel = ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, type, label)
                        .toString()
                    return@withContext CallerIdentity(
                        contactId = id,
                        displayName = name,
                        photoUri = photo,
                        locationLabel = typeLabel,
                        callingWallpaperUri = ContactWallpaperStore.getWallpaperUri(context, id)
                    )
                }
            }
        } catch (_: Throwable) {
            // Fall through
        }

        CallerIdentity(
            contactId = null,
            displayName = formatted,
            photoUri = null,
            locationLabel = null
        )
    }

    suspend fun getContactDetail(
        contactId: Long?,
        fallbackNumber: String?,
        photoVersion: Long = 0L
    ): ContactDetail = withContext(Dispatchers.IO) {
        val resolvedId = when {
            contactId != null && contactId > 0L -> contactId
            !fallbackNumber.isNullOrBlank() -> findContactIdByNumber(fallbackNumber)
            else -> null
        }

        if (resolvedId == null || resolvedId <= 0L) {
            val raw = fallbackNumber.orEmpty()
            val formatted = PhoneNumberHelper.formatDisplayNumber(raw)
            val locations = if (raw.isNotBlank()) {
                callLogRepository.getLocationsForNumbers(listOf(raw))
            } else {
                emptyMap()
            }
            val norm = PhoneNumberHelper.normalizeForGrouping(raw)
            val phoneList = if (raw.isNotBlank()) {
                listOf(
                    PhoneNumberInfo(
                        number = raw,
                        normalizedNumber = norm,
                        displayNumber = formatted,
                        type = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                        typeLabel = "Unknown",
                        regionLabel = locations[norm],
                        isRecent = true
                    )
                )
            } else {
                emptyList()
            }
            return@withContext ContactDetail(
                id = null,
                lookupKey = null,
                displayName = formatted,
                photoUri = null,
                photoVersion = photoVersion,
                isStarred = false,
                customRingtoneUri = null,
                customRingtoneTitle = resolveRingtoneTitle(null),
                phoneNumbers = phoneList,
                connectedApps = emptyList(),
                isSavedContact = false
            )
        }

        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            val raw = fallbackNumber.orEmpty()
            val formatted = PhoneNumberHelper.formatDisplayNumber(raw)
            return@withContext ContactDetail(
                id = resolvedId,
                lookupKey = null,
                displayName = formatted,
                phoneNumbers = if (raw.isNotBlank()) {
                    listOf(
                        PhoneNumberInfo(
                            number = raw,
                            normalizedNumber = PhoneNumberHelper.normalizeForGrouping(raw),
                            displayNumber = formatted,
                            type = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                            typeLabel = "Mobile",
                            regionLabel = null,
                            isRecent = true
                        )
                    )
                } else {
                    emptyList()
                },
                isSavedContact = true
            )
        }

        var lookupKey: String? = null
        var displayName = fallbackNumber?.let { PhoneNumberHelper.formatDisplayNumber(it) } ?: "Contact"
        var photoUri: String? = null
        var isStarred = false
        var customRingtoneUri: String? = null

        try {
            val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, resolvedId)
            contentResolver.query(
                contactUri,
                arrayOf(
                    ContactsContract.Contacts.LOOKUP_KEY,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.PHOTO_URI,
                    ContactsContract.Contacts.STARRED,
                    ContactsContract.Contacts.CUSTOM_RINGTONE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    lookupKey = cursor.getString(0)
                    displayName = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: displayName
                    photoUri = cursor.getString(2)?.takeIf { it.isNotBlank() }
                    isStarred = cursor.getInt(3) == 1
                    customRingtoneUri = cursor.getString(4)?.takeIf { it.isNotBlank() }
                }
            }
        } catch (_: Throwable) {
            // Keep fallbacks
        }

        val rawNumbers = mutableListOf<PhoneNumberInfo>()
        val seenNorm = mutableSetOf<String>()
        var structuredName: StructuredNameParts? = null
        var email: String? = null
        var organization: String? = null
        var note: String? = null
        val connectedApps = mutableListOf<ConnectedAppInfo>()
        val seenAppKey = mutableSetOf<String>()

        try {
            contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA2,
                    ContactsContract.Data.DATA3,
                    ContactsContract.Data.DATA4,
                    ContactsContract.Data.DATA5,
                    ContactsContract.Data.DATA6
                ),
                "${ContactsContract.Data.CONTACT_ID} = ?",
                arrayOf(resolvedId.toString()),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Data._ID)
                val mimeIdx = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val d1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                val d2Idx = cursor.getColumnIndex(ContactsContract.Data.DATA2)
                val d3Idx = cursor.getColumnIndex(ContactsContract.Data.DATA3)
                val d4Idx = cursor.getColumnIndex(ContactsContract.Data.DATA4)
                val d5Idx = cursor.getColumnIndex(ContactsContract.Data.DATA5)
                val d6Idx = cursor.getColumnIndex(ContactsContract.Data.DATA6)

                if (idIdx >= 0 && mimeIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val dataId = cursor.safeLong(idIdx)
                        val mime = cursor.safeString(mimeIdx)
                        val data1 = cursor.safeString(d1Idx).takeIf { it.isNotEmpty() }
                        val data2 = cursor.safeString(d2Idx).takeIf { it.isNotEmpty() }
                        val data3 = cursor.safeString(d3Idx).takeIf { it.isNotEmpty() }

                        when (mime) {
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                                val num = data1?.trim().orEmpty()
                                if (num.isNotEmpty()) {
                                    val norm = PhoneNumberHelper.normalizeForGrouping(num)
                                    if (seenNorm.add(norm)) {
                                        val typeInt = data2?.toIntOrNull()
                                            ?: ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                                        val typeLabel = ContactsContract.CommonDataKinds.Phone
                                            .getTypeLabel(context.resources, typeInt, data3)
                                            .toString()
                                        rawNumbers.add(
                                            PhoneNumberInfo(
                                                number = num,
                                                normalizedNumber = norm,
                                                displayNumber = PhoneNumberHelper.formatDisplayNumber(num),
                                                type = typeInt,
                                                typeLabel = typeLabel,
                                                regionLabel = null,
                                                isRecent = false
                                            )
                                        )
                                    }
                                }
                            }

                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                                structuredName = StructuredNameParts(
                                    givenName = data2.orEmpty(),
                                    familyName = data3.orEmpty(),
                                    prefix = cursor.safeString(d4Idx),
                                    middleName = cursor.safeString(d5Idx),
                                    suffix = cursor.safeString(d6Idx)
                                )
                            }

                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                                if (email.isNullOrBlank() && !data1.isNullOrBlank()) {
                                    email = data1.trim()
                                }
                            }

                            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                                if (organization.isNullOrBlank() && !data1.isNullOrBlank()) {
                                    organization = data1.trim()
                                }
                            }

                            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                                if (note.isNullOrBlank() && !data1.isNullOrBlank()) {
                                    note = data1.trim()
                                }
                            }

                            else -> {
                                if (mime.isNotBlank() && mime !in STANDARD_CONTACT_MIMETYPES) {
                                    resolveConnectedApp(dataId, mime, data1, data3)?.let { appInfo ->
                                        val key = "${appInfo.packageName}:${appInfo.mimeType}"
                                        if (seenAppKey.add(key)) {
                                            connectedApps.add(appInfo)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Keep collected entries
        }

        val allRawNums = rawNumbers.map { it.number }
        val locations = callLogRepository.getLocationsForNumbers(allRawNums)
        val latestCallNumberNorm = callLogRepository
            .getHistoryForNumbers(allRawNums, limit = 1)
            .firstOrNull()
            ?.let { PhoneNumberHelper.normalizeForGrouping(it.rawNumber) }
            ?: fallbackNumber?.let { PhoneNumberHelper.normalizeForGrouping(it) }

        val enrichedNumbers = rawNumbers.mapIndexed { index, phone ->
            val isRecent = if (!latestCallNumberNorm.isNullOrBlank()) {
                phone.normalizedNumber == latestCallNumberNorm
            } else {
                index == 0
            }
            phone.copy(
                regionLabel = locations[phone.normalizedNumber],
                isRecent = isRecent
            )
        }

        val fallbackPhone = enrichedNumbers.firstOrNull()?.number ?: fallbackNumber
        val sortedApps = connectedApps
            .map { if (it.phoneNumber.isNullOrBlank()) it.copy(phoneNumber = fallbackPhone) else it }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
        val appGroups = sortedApps
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                val orderedActions = list
                    .distinctBy { it.actionLabel }
                    .sortedBy { action ->
                        when (action.actionLabel) {
                            "Message" -> 0
                            "Voice call" -> 1
                            "Video call" -> 2
                            else -> 3
                        }
                    }
                ConnectedAppGroup(
                    packageName = pkg,
                    appName = list.first().appName,
                    actions = orderedActions
                )
            }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }

        ContactDetail(
            id = resolvedId,
            lookupKey = lookupKey,
            displayName = displayName,
            structuredName = structuredName,
            organization = organization,
            email = email,
            photoUri = photoUri,
            photoVersion = photoVersion,
            isStarred = isStarred,
            customRingtoneUri = customRingtoneUri,
            customRingtoneTitle = resolveRingtoneTitle(customRingtoneUri),
            callingWallpaperUri = ContactWallpaperStore.getWallpaperUri(context, resolvedId),
            phoneNumbers = enrichedNumbers,
            connectedApps = sortedApps,
            connectedAppGroups = appGroups,
            note = note,
            isSavedContact = true
        )
    }

    suspend fun getSaveAccountOptions(): List<SaveContactAccountOption> = withContext(Dispatchers.IO) {
        val googleAccounts = discoverGoogleAccountNames().map { name ->
            SaveContactAccountOption(
                accountName = name,
                accountType = GOOGLE_ACCOUNT_TYPE,
                label = "Google · $name"
            )
        }
        val localOption = SaveContactAccountOption(
            accountName = null,
            accountType = null,
            label = "Device storage"
        )
        googleAccounts + localOption
    }

    /**
     * Creates or updates a contact directly inside HyperDial using ContactsProvider batch ops.
     * Supports saving to a Google account (auto-syncing to cloud) or local device storage.
     */
    suspend fun saveContact(draft: SaveContactDraft): Result<Long> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)) {
            return@withContext Result.failure(SecurityException("Write contacts permission is required"))
        }

        val cleanFirst = draft.firstName.trim()
        val cleanLast = draft.lastName.trim()
        val cleanCompany = draft.company.trim()
        val cleanPhones = draft.phones
            .map { it.copy(number = it.number.trim()) }
            .filter { it.number.isNotEmpty() }
            .distinctBy { PhoneNumberHelper.normalizeForGrouping(it.number).ifEmpty { it.number } }
        val cleanEmail = draft.email.trim()
        val cleanNote = draft.note.trim()

        if (cleanFirst.isEmpty() && cleanLast.isEmpty() && cleanPhones.isEmpty() && cleanCompany.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a name or phone number"))
        }

        val displayName = listOf(cleanFirst, cleanLast)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { cleanCompany.ifEmpty { cleanPhones.first().number } }

        val photoBytes = draft.photoUri?.let { decodeResizeAndCompressPhoto(it) }

        return@withContext try {
            val ops = ArrayList<ContentProviderOperation>()
            val existingContactId = draft.contactId

            if (existingContactId == null || existingContactId <= 0L) {
                // CREATE NEW CONTACT
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, draft.accountType)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, draft.accountName)
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, displayName)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, cleanFirst)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, cleanLast)
                        .build()
                )
                cleanPhones.forEach { phone ->
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
                            .build()
                    )
                }
                if (cleanCompany.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                            .withValue(
                                ContactsContract.CommonDataKinds.Organization.TYPE,
                                ContactsContract.CommonDataKinds.Organization.TYPE_WORK
                            )
                            .build()
                    )
                }
                if (cleanEmail.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                            .withValue(ContactsContract.CommonDataKinds.Email.TYPE, draft.emailType)
                            .build()
                    )
                }
                if (cleanNote.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, cleanNote)
                            .build()
                    )
                }
                if (photoBytes != null) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                            .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                            .build()
                    )
                }

                val results = contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                val rawUri = results.firstOrNull()?.uri
                val newRawId = rawUri?.let { ContentUris.parseId(it) }
                val newContactId = newRawId?.let { resolveContactIdFromRawId(it) } ?: -1L
                if (newContactId > 0L && draft.isStarred) {
                    setStarred(newContactId, true)
                }
                if (draft.accountType == GOOGLE_ACCOUNT_TYPE && !draft.accountName.isNullOrBlank()) {
                    runCatching {
                        val account = Account(draft.accountName, GOOGLE_ACCOUNT_TYPE)
                        ContentResolver.requestSync(
                            account,
                            ContactsContract.AUTHORITY,
                            Bundle().apply { putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true) }
                        )
                    }
                }
                Result.success(newContactId)
            } else {
                // UPDATE EXISTING CONTACT (prefer writable Google/local raw contact)
                val rawContactId = findWritableRawContactId(existingContactId)
                    ?: return@withContext Result.failure(
                        IllegalStateException("This contact is read-only and cannot be modified")
                    )

                // Replace editable fields cleanly on this raw contact
                val replaceMimes = listOf(
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                )
                replaceMimes.forEach { mime ->
                    ops.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection(
                                "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                                arrayOf(rawContactId.toString(), mime)
                            )
                            .build()
                    )
                }
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, displayName)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, cleanFirst)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, cleanLast)
                        .build()
                )
                cleanPhones.forEach { phone ->
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phone.type)
                            .build()
                    )
                }
                if (cleanCompany.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                            .build()
                    )
                }
                if (cleanEmail.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                            .withValue(ContactsContract.CommonDataKinds.Email.TYPE, draft.emailType)
                            .build()
                    )
                }
                if (cleanNote.isNotEmpty()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, cleanNote)
                            .build()
                    )
                }
                if (photoBytes != null) {
                    val existingPhotoId = findExistingPhotoDataId(rawContactId)
                    if (existingPhotoId != null) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID} = ?", arrayOf(existingPhotoId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                                .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                                .build()
                        )
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                                .withValue(
                                    ContactsContract.Data.MIMETYPE,
                                    ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                                )
                                .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                                .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                                .build()
                        )
                    }
                }
                contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                setStarred(existingContactId, draft.isStarred)
                Result.success(existingContactId)
            }
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private fun resolveContactIdFromRawId(rawId: Long): Long? {
        return try {
            contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts.CONTACT_ID),
                "${ContactsContract.RawContacts._ID} = ?",
                arrayOf(rawId.toString()),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findWritableRawContactId(contactId: Long): Long? {
        var fallbackId: Long? = null
        try {
            contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.RawContacts._ID,
                    ContactsContract.RawContacts.ACCOUNT_TYPE
                ),
                "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val rawId = cursor.getLong(0)
                    val type = cursor.getString(1).orEmpty()
                    if (type.equals(GOOGLE_ACCOUNT_TYPE, ignoreCase = true) ||
                        type.isEmpty() ||
                        type.contains("xiaomi", ignoreCase = true)
                    ) {
                        return rawId
                    }
                    if (fallbackId == null &&
                        !type.contains("whatsapp", true) &&
                        !type.contains("telegram", true) &&
                        !type.contains("signal", true)
                    ) {
                        fallbackId = rawId
                    }
                }
            }
        } catch (_: Throwable) {
            return null
        }
        return fallbackId ?: findFirstRawContactId(contactId)
    }

    private fun resolveConnectedApp(
        dataId: Long,
        mimeType: String,
        data1: String?,
        data3: String?
    ): ConnectedAppInfo? {
        val lowerMime = mimeType.lowercase(Locale.ROOT)
        val pm = context.packageManager

        // 1. Prefer direct known package resolution verified against the exact mimeType + content URI
        //    so Android never returns ResolverActivity ("Intent resolver") or the wrong app variant.
        val dataUri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, dataId)
        val directPackage = findKnownPackageForMime(lowerMime, pm, dataUri, mimeType)
        val pkg: String = if (directPackage != null) {
            directPackage
        } else {
            val testIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dataUri, mimeType)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            val candidates = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(testIntent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(testIntent, 0)
                }
            } catch (_: Throwable) {
                emptyList()
            }
            candidates
                .mapNotNull { it.activityInfo }
                .firstOrNull { info ->
                    val p = info.packageName.orEmpty()
                    val name = info.name.orEmpty()
                    p.isNotBlank() &&
                        p != "android" &&
                        p != context.packageName &&
                        !p.contains("intentresolver", ignoreCase = true) &&
                        !name.contains("ResolverActivity", ignoreCase = true) &&
                        !name.contains("ChooserActivity", ignoreCase = true)
                }
                ?.packageName
                ?: return null
        }

        // Extra guard against generic system resolver packages
        if (pkg == "android" || pkg == context.packageName ||
            pkg.contains("intentresolver", ignoreCase = true) ||
            pkg.contains("resolver", ignoreCase = true)
        ) {
            return null
        }

        val appName = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            val label = pm.getApplicationLabel(appInfo).toString()
            if (label.contains("intent resolver", ignoreCase = true) ||
                label.equals("android system", ignoreCase = true)
            ) {
                knownAppName(mimeType, pkg)
            } else {
                label
            }
        } catch (_: Throwable) {
            knownAppName(mimeType, pkg)
        }

        val isVideo = lowerMime.contains("video")
        val actionLabel = when {
            lowerMime.contains("whatsapp") && lowerMime.contains("voip.call") -> "Voice call"
            lowerMime.contains("whatsapp") && isVideo -> "Video call"
            lowerMime.contains("whatsapp") -> "Message"
            lowerMime.contains("telegram") && lowerMime.contains("call.video") -> "Video call"
            lowerMime.contains("telegram") && lowerMime.contains("call") -> "Voice call"
            lowerMime.contains("telegram") -> "Message"
            lowerMime.contains("tachyon") || lowerMime.contains("meetings") -> "Video call"
            lowerMime.contains("video") -> "Video call"
            lowerMime.contains("call") || lowerMime.contains("voip") -> "Voice call"
            else -> "Open"
        }

        val detailText = data3?.takeIf { it.isNotBlank() }
            ?: data1?.takeIf { it.isNotBlank() }
            ?: "$actionLabel on $appName"

        return ConnectedAppInfo(
            dataId = dataId,
            mimeType = mimeType,
            packageName = pkg,
            appName = appName,
            actionLabel = actionLabel,
            detailText = detailText,
            isVideoAction = isVideo
        )
    }

    private fun findKnownPackageForMime(
        lowerMime: String,
        pm: PackageManager,
        dataUri: Uri,
        mimeType: String
    ): String? {
        val candidatePackages = when {
            lowerMime.contains("com.whatsapp.w4b") -> listOf("com.whatsapp.w4b")
            lowerMime.contains("whatsapp") -> listOf("com.whatsapp", "com.whatsapp.w4b")
            lowerMime.contains("telegram") -> listOf("org.telegram.messenger", "org.telegram.messenger.web")
            lowerMime.contains("tachyon") -> listOf("com.google.android.apps.tachyon", "com.google.android.apps.meetings")
            lowerMime.contains("meetings") -> listOf("com.google.android.apps.meetings", "com.google.android.apps.tachyon")
            lowerMime.contains("securesms") -> listOf("org.thoughtcrime.securesms")
            lowerMime.contains("viber") -> listOf("com.viber.voip")
            lowerMime.contains("skype") -> listOf("com.skype.raider")
            else -> emptyList()
        }
        // First prefer a candidate whose activity explicitly handles this exact content URI + mimeType
        candidatePackages.firstOrNull { pkg ->
            resolveTargetActivity(pm, pkg, dataUri, mimeType) != null
        }?.let { return it }

        return candidatePackages.firstOrNull { pkg ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun resolveTargetActivity(
        pm: PackageManager,
        pkg: String,
        dataUri: Uri,
        mimeType: String
    ): android.content.ComponentName? {
        val probe = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(dataUri, mimeType)
            addCategory(Intent.CATEGORY_DEFAULT)
            setPackage(pkg)
        }
        val matches = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probe, 0)
            }
        } catch (_: Throwable) {
            emptyList()
        }
        val info = matches.mapNotNull { it.activityInfo }.firstOrNull { candidate ->
            val name = candidate.name.orEmpty()
            candidate.packageName == pkg &&
                candidate.exported &&
                !name.contains("ResolverActivity", ignoreCase = true) &&
                !name.contains("ChooserActivity", ignoreCase = true)
        } ?: return null
        return android.content.ComponentName(info.packageName, info.name)
    }

    private fun unwrapActivity(ctx: Context): android.app.Activity? {
        var current: Context? = ctx
        while (current is android.content.ContextWrapper) {
            if (current is android.app.Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun launchConnectedApp(appInfo: ConnectedAppInfo, launcherContext: Context = context): Boolean {
        val activity = unwrapActivity(launcherContext)
        val startCtx: Context = activity ?: launcherContext
        val pm = startCtx.packageManager
        val dataUri = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, appInfo.dataId)
        val needsNewTask = activity == null

        val rawNumber = appInfo.phoneNumber
            ?: appInfo.detailText.takeIf { it.any(Char::isDigit) }
        val internationalDigits = rawNumber?.let { normalizeDigitsWithCountryCode(it) }.orEmpty()

        // 1. For WhatsApp / Telegram Message actions with a phone number, use direct deep links FIRST:
        //    they reliably open the exact chat without relying on ContactsProvider URI re-grants.
        if (internationalDigits.isNotEmpty() && appInfo.actionLabel == "Message") {
            val directLinks = when {
                appInfo.packageName.startsWith("com.whatsapp") -> listOf(
                    Uri.parse("whatsapp://send?phone=$internationalDigits"),
                    Uri.parse("https://api.whatsapp.com/send?phone=$internationalDigits")
                )
                appInfo.packageName.startsWith("org.telegram.messenger") -> listOf(
                    Uri.parse("tg://resolve?phone=+$internationalDigits")
                )
                else -> emptyList()
            }
            directLinks.forEach { uri ->
                try {
                    val dlIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage(appInfo.packageName)
                        if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startCtx.startActivity(dlIntent)
                    return true
                } catch (e: Throwable) {
                    android.util.Log.w("HyperDialApps", "Deep link failed ($uri): ${e.message}")
                }
            }
        }

        // 2. Explicit target component WITHOUT FLAG_GRANT_READ_URI_PERMISSION first!
        //    (ContactsProvider forbids third-party apps from re-granting content://com.android.contacts URIs.)
        val explicitComponent = resolveTargetActivity(pm, appInfo.packageName, dataUri, appInfo.mimeType)
        if (explicitComponent != null) {
            try {
                val explicitIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(dataUri, appInfo.mimeType)
                    addCategory(Intent.CATEGORY_DEFAULT)
                    component = explicitComponent
                    if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startCtx.startActivity(explicitIntent)
                return true
            } catch (e: Throwable) {
                android.util.Log.w("HyperDialApps", "Explicit component failed (${explicitComponent.flattenToShortString()}): ${e.message}")
            }
        }

        // 3. Package-scoped ACTION_VIEW without READ URI re-grant
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dataUri, appInfo.mimeType)
                addCategory(Intent.CATEGORY_DEFAULT)
                setPackage(appInfo.packageName)
                if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startCtx.startActivity(intent)
            return true
        } catch (e: Throwable) {
            android.util.Log.w("HyperDialApps", "Package ACTION_VIEW failed (${appInfo.packageName} / ${appInfo.mimeType}): ${e.message}")
        }

        // 4. Fallback with FLAG_ACTIVITY_NEW_TASK + package lookup
        try {
            val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dataUri, appInfo.mimeType)
                setPackage(appInfo.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startCtx.startActivity(fallbackIntent)
            return true
        } catch (e: Throwable) {
            android.util.Log.w("HyperDialApps", "Fallback NEW_TASK failed (${appInfo.packageName}): ${e.message}")
        }

        // 5. Fallback to opening WhatsApp/Telegram chat deep link even for call actions if URI failed
        if (internationalDigits.isNotEmpty() && appInfo.packageName.startsWith("com.whatsapp")) {
            runCatching {
                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$internationalDigits")).apply {
                    setPackage(appInfo.packageName)
                    if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startCtx.startActivity(waIntent)
                return true
            }
        }

        // 6. Last resort: open the app directly so tapping never appears dead
        return try {
            val launch = pm.getLaunchIntentForPackage(appInfo.packageName) ?: return false
            if (needsNewTask) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startCtx.startActivity(launch)
            true
        } catch (e: Throwable) {
            android.util.Log.e("HyperDialApps", "Launch intent failed (${appInfo.packageName}): ${e.message}")
            false
        }
    }

    private fun normalizeDigitsWithCountryCode(rawNumber: String): String {
        val trimmed = rawNumber.trim()
        val digits = trimmed.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        if (trimmed.startsWith("+") || digits.length > 10) return digits
        // If 10-digit local number (e.g. India), prepend SIM/network country calling code
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val iso = (telephony?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: telephony?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country)
            .lowercase(Locale.ROOT)
        val callingCode = when (iso) {
            "in" -> "91"
            "us", "ca" -> "1"
            "gb" -> "44"
            "ae" -> "971"
            "sa" -> "966"
            "au" -> "61"
            "sg" -> "65"
            "de" -> "49"
            else -> ""
        }
        return if (callingCode.isNotEmpty() && digits.length == 10) {
            callingCode + digits
        } else {
            digits
        }
    }

    suspend fun setStarred(contactId: Long, starred: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)) {
            return@withContext false
        }
        try {
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
            }
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            contentResolver.update(uri, values, null, null) > 0
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun updateCustomRingtone(contactId: Long, ringtoneUri: Uri?): String? =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)) {
                return@withContext null
            }
            try {
                val values = ContentValues().apply {
                    if (ringtoneUri == null) {
                        putNull(ContactsContract.Contacts.CUSTOM_RINGTONE)
                    } else {
                        put(ContactsContract.Contacts.CUSTOM_RINGTONE, ringtoneUri.toString())
                    }
                }
                val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
                val updated = contentResolver.update(uri, values, null, null)
                if (updated > 0) {
                    resolveRingtoneTitle(ringtoneUri?.toString())
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }

    fun resolveRingtoneTitle(ringtoneUriString: String?): String {
        if (ringtoneUriString.isNullOrBlank()) return "Default"
        return try {
            val uri = Uri.parse(ringtoneUriString)
            if (ringtoneUriString.equals("silent", ignoreCase = true)) {
                "Silent"
            } else {
                val ringtone = RingtoneManager.getRingtone(context, uri)
                ringtone?.getTitle(context)?.takeIf { it.isNotBlank() } ?: "Custom ringtone"
            }
        } catch (_: Throwable) {
            "Custom ringtone"
        }
    }

    suspend fun updateContactPhoto(contactId: Long, imageUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)) {
                return@withContext false
            }

            val jpegBytes = decodeResizeAndCompressPhoto(imageUri) ?: return@withContext false

            try {
                val rawContactId = findFirstRawContactId(contactId) ?: return@withContext false
                val existingPhotoDataId = findExistingPhotoDataId(rawContactId)

                val ops = ArrayList<ContentProviderOperation>()
                if (existingPhotoDataId != null) {
                    ops.add(
                        ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID} = ?", arrayOf(existingPhotoDataId.toString()))
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, jpegBytes)
                            .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                            .build()
                    )
                } else {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
                            .withValue(
                                ContactsContract.Data.MIMETYPE,
                                ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE
                            )
                            .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, jpegBytes)
                            .withValue(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
                            .withValue(ContactsContract.Data.IS_PRIMARY, 1)
                            .build()
                    )
                }
                contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                true
            } catch (_: Throwable) {
                false
            }
        }

    private fun decodeResizeAndCompressPhoto(imageUri: Uri): ByteArray? {
        return try {
            val rotationDegrees = contentResolver.openInputStream(imageUri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(imageUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            val maxTarget = 512
            var sampleSize = 1
            while (max(srcW, srcH) / sampleSize > maxTarget * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = contentResolver.openInputStream(imageUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotated = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val side = min(rotated.width, rotated.height)
            val xOff = (rotated.width - side) / 2
            val yOff = (rotated.height - side) / 2
            val square = Bitmap.createBitmap(rotated, xOff, yOff, side, side)
            val finalSize = min(side, maxTarget)
            val scaled = if (side != finalSize) {
                Bitmap.createScaledBitmap(square, finalSize, finalSize, true).also {
                    if (it !== square) square.recycle()
                }
            } else {
                square
            }
            if (rotated !== scaled && rotated !== square) rotated.recycle()

            val output = ByteArrayOutputStream()
            var quality = 88
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
            while (output.size() > 420_000 && quality > 45) {
                output.reset()
                quality -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
            }
            scaled.recycle()
            output.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun findDuplicateContacts(
        phones: List<String>,
        excludeContactId: Long? = null
    ): List<DuplicateContactMatch> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            return@withContext emptyList()
        }
        val targetNorms = phones
            .map { PhoneNumberHelper.normalizeForGrouping(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (targetNorms.isEmpty()) return@withContext emptyList()

        val matches = LinkedHashMap<Long, DuplicateContactMatch>()
        try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idIdx >= 0 && numIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val cId = cursor.safeLong(idIdx)
                        if (cId <= 0L || (excludeContactId != null && cId == excludeContactId)) continue
                        val rawNum = cursor.safeString(numIdx).trim()
                        val norm = PhoneNumberHelper.normalizeForGrouping(rawNum)
                        if (norm in targetNorms && !matches.containsKey(cId)) {
                            val name = cursor.safeString(nameIdx).trim().ifBlank {
                                PhoneNumberHelper.formatDisplayNumber(rawNum)
                            }
                            matches[cId] = DuplicateContactMatch(
                                contactId = cId,
                                displayName = name,
                                matchedNumber = PhoneNumberHelper.formatDisplayNumber(rawNum)
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        matches.values.toList()
    }

    suspend fun updateCallingWallpaper(contactId: Long, imageUri: Uri): Result<String> =
        ContactWallpaperStore.saveWallpaper(context, contactId, imageUri)

    suspend fun removeCallingWallpaper(contactId: Long): Boolean =
        ContactWallpaperStore.removeWallpaper(context, contactId)

    suspend fun deleteContact(contactId: Long, lookupKey: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.WRITE_CONTACTS)) {
                return@withContext false
            }
            try {
                val uri = if (!lookupKey.isNullOrBlank()) {
                    ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
                } else {
                    ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
                }
                val deleted = contentResolver.delete(uri, null, null) > 0
                if (deleted) {
                    ContactWallpaperStore.removeWallpaper(context, contactId)
                }
                deleted
            } catch (_: Throwable) {
                false
            }
        }

    suspend fun isAnyNumberBlocked(numbers: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (numbers.isEmpty()) return@withContext false
        if (!canBlockNumbers()) return@withContext false
        try {
            numbers.any { number ->
                BlockedNumberContract.isBlocked(context, number)
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun setNumbersBlocked(numbers: List<String>, block: Boolean): BlockOperationResult =
        withContext(Dispatchers.IO) {
            if (!canBlockNumbers()) {
                return@withContext BlockOperationResult.RequiresDefaultDialer
            }
            if (numbers.isEmpty()) {
                return@withContext BlockOperationResult.Failure("No phone number available")
            }
            return@withContext try {
                if (block) {
                    numbers.forEach { number ->
                        if (!BlockedNumberContract.isBlocked(context, number)) {
                            val values = ContentValues().apply {
                                put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number)
                            }
                            contentResolver.insert(
                                BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                                values
                            )
                        }
                    }
                    BlockOperationResult.Success(isBlocked = true)
                } else {
                    numbers.forEach { number ->
                        BlockedNumberContract.unblock(context, number)
                    }
                    BlockOperationResult.Success(isBlocked = false)
                }
            } catch (_: SecurityException) {
                BlockOperationResult.RequiresDefaultDialer
            } catch (e: Throwable) {
                BlockOperationResult.Failure(e.message ?: "Unable to update blocked status")
            }
        }

    private fun canBlockNumbers(): Boolean {
        return try {
            BlockedNumberContract.canCurrentUserBlockNumbers(context)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun getVoicemailStatus(): VoicemailStatusInfo = withContext(Dispatchers.IO) {
        val hasPhoneState = PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE)
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val telecom = context.getSystemService(TelecomManager::class.java)

        val carrierLabel = try {
            telephony?.simOperatorName?.takeIf { it.isNotBlank() }
                ?: telephony?.networkOperatorName?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }

        val vmNumber = if (hasPhoneState) {
            try {
                @Suppress("MissingPermission")
                telephony?.voiceMailNumber?.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            } ?: try {
                val account = telecom?.getDefaultOutgoingPhoneAccount("tel")
                @Suppress("MissingPermission")
                if (account != null) telecom.getVoiceMailNumber(account)?.takeIf { it.isNotBlank() } else null
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

        var visualStatus: String? = null
        try {
            contentResolver.query(
                VoicemailContract.Status.CONTENT_URI,
                arrayOf(
                    VoicemailContract.Status.CONFIGURATION_STATE,
                    VoicemailContract.Status.DATA_CHANNEL_STATE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val configState = cursor.getInt(0)
                    visualStatus = when (configState) {
                        VoicemailContract.Status.CONFIGURATION_STATE_OK -> "Visual voicemail active"
                        VoicemailContract.Status.CONFIGURATION_STATE_CONFIGURING -> "Configuring visual voicemail"
                        else -> "Visual voicemail not configured"
                    }
                }
            }
        } catch (_: Throwable) {
            // Standard on non-VVM devices
        }

        val statusMessage = when {
            visualStatus != null -> visualStatus!!
            !vmNumber.isNullOrBlank() -> "Carrier voicemail is set up and ready."
            !hasPhoneState -> "Phone permission is required to read carrier voicemail settings."
            else -> "No voicemail number reported by your carrier."
        }

        VoicemailStatusInfo(
            voicemailNumber = vmNumber,
            carrierLabel = carrierLabel,
            statusMessage = statusMessage,
            isConfigured = !vmNumber.isNullOrBlank() || visualStatus == "Visual voicemail active"
        )
    }

    suspend fun createVCardShareIntent(contact: ContactDetail): Intent? = withContext(Dispatchers.IO) {
        try {
            val vCardText = QrCodeGenerator.buildVCard3(contact)
            val vcardDir = File(context.cacheDir, "vcards").apply { mkdirs() }
            val fileName = "${QrCodeGenerator.sanitizeFileName(contact.displayName)}.vcf"
            val vcfFile = File(vcardDir, fileName)
            vcfFile.writeText(vCardText, Charsets.UTF_8)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                vcfFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/x-vcard"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, contact.displayName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share contact")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun pinContactShortcut(contact: ContactDetail): Result<Unit> = withContext(Dispatchers.IO) {
        val shortcutManager = context.getSystemService(ShortcutManager::class.java)
            ?: return@withContext Result.failure(IllegalStateException("Shortcuts are not supported on this device"))

        if (!shortcutManager.isRequestPinShortcutSupported) {
            return@withContext Result.failure(IllegalStateException("Your home launcher does not support pinned shortcuts"))
        }

        val primaryNum = contact.phoneNumbers.firstOrNull()?.number.orEmpty()
        val shortcutId = if (contact.id != null) {
            "hyperdial_contact_${contact.id}"
        } else {
            "hyperdial_number_${PhoneNumberHelper.normalizeForGrouping(primaryNum)}"
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_OPEN_CONTACT_ID, contact.id ?: -1L)
            putExtra(EXTRA_OPEN_PHONE_NUMBER, primaryNum)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val iconBitmap = loadShortcutAvatarBitmap(contact.photoUri, contact.displayName)
        val shortcutInfo = ShortcutInfo.Builder(context, shortcutId)
            .setShortLabel(contact.displayName.take(24).ifBlank { "Contact" })
            .setLongLabel(contact.displayName.ifBlank { primaryNum })
            .setIcon(Icon.createWithAdaptiveBitmap(iconBitmap))
            .setIntent(launchIntent)
            .build()

        val pinned = shortcutManager.requestPinShortcut(shortcutInfo, null)
        if (pinned) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Unable to request pinned shortcut"))
        }
    }

    private fun loadShortcutAvatarBitmap(photoUri: String?, displayName: String): Bitmap {
        val size = 216
        if (!photoUri.isNullOrBlank()) {
            try {
                contentResolver.openInputStream(Uri.parse(photoUri))?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        val side = min(bmp.width, bmp.height)
                        val cropped = Bitmap.createBitmap(
                            bmp,
                            (bmp.width - side) / 2,
                            (bmp.height - side) / 2,
                            side,
                            side
                        )
                        return Bitmap.createScaledBitmap(cropped, size, size, true)
                    }
                }
            } catch (_: Throwable) {
                // Fall back to monogram
            }
        }

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val palette = listOf(
            0xFF0A84FF.toInt() to 0xFF0055D4.toInt(),
            0xFF30D158.toInt() to 0xFF168A38.toInt(),
            0xFFFF9F0A.toInt() to 0xFFD96D00.toInt(),
            0xFFBF5AF2.toInt() to 0xFF7D2AC2.toInt(),
            0xFFFF453A.toInt() to 0xFFC42018.toInt()
        )
        val pair = palette[abs(displayName.hashCode()) % palette.size]
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), pair.first, pair.second, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), bgPaint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 78f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val initials = PhoneNumberHelper.extractInitials(displayName)
        val y = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(initials, size / 2f, y, textPaint)
        return bmp
    }

    private fun findContactIdByNumber(rawNumber: String): Long? {
        if (!PermissionsHelper.isPermissionGranted(context, Manifest.permission.READ_CONTACTS)) {
            return null
        }
        return try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawNumber)
            )
            contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findFirstRawContactId(contactId: Long): Long? {
        return try {
            contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                arrayOf(contactId.toString()),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findExistingPhotoDataId(rawContactId: Long): Long? {
        return try {
            contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun knownAppName(mimeType: String, packageName: String): String {
        val lower = mimeType.lowercase(Locale.ROOT)
        return when {
            lower.contains("whatsapp") || packageName.contains("whatsapp") -> "WhatsApp"
            lower.contains("telegram") || packageName.contains("telegram") -> "Telegram"
            lower.contains("tachyon") || lower.contains("meetings") -> "Google Meet"
            lower.contains("securesms") -> "Signal"
            lower.contains("viber") -> "Viber"
            lower.contains("skype") -> "Skype"
            else -> packageName.substringAfterLast('.')
        }
    }

    private fun Cursor.safeString(index: Int): String =
        if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""

    private fun Cursor.safeLong(index: Int): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else 0L

    private fun Cursor.safeInt(index: Int): Int =
        if (index >= 0 && !isNull(index)) getInt(index) else 0

    companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        const val ACCOUNT_FILTER_ALL = "ALL"
        const val EXTRA_OPEN_CONTACT_ID = "com.hyperdial.app.EXTRA_OPEN_CONTACT_ID"
        const val EXTRA_OPEN_PHONE_NUMBER = "com.hyperdial.app.EXTRA_OPEN_PHONE_NUMBER"

        private val STANDARD_CONTACT_MIMETYPES = setOf(
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE,
            "vnd.android.cursor.item/sip_address",
            "vnd.android.cursor.item/im",
            ContactsContract.CommonDataKinds.Identity.CONTENT_ITEM_TYPE
        )
    }
}

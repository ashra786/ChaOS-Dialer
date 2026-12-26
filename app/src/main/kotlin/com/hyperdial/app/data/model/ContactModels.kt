package com.hyperdial.app.data.model

import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Immutable

@Immutable
data class ContactAccountBucket(
    val key: String, // "ALL" or "$accountType|$accountName"
    val label: String,
    val subtitle: String,
    val accountType: String?,
    val accountName: String?,
    val count: Int
)

@Immutable
data class ContactSummary(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val photoUri: String?,
    val isStarred: Boolean,
    val phoneNumbers: List<String>,
    val primaryNumber: String?,
    val sortLetter: String,
    val isGoogleSynced: Boolean = false,
    val hasPhoneNumber: Boolean = phoneNumbers.isNotEmpty(),
    val accountKeys: Set<String> = emptySet()
) {
    val lookupUri: Uri
        get() = Uri.withAppendedPath(
            ContactsContract.Contacts.CONTENT_LOOKUP_URI,
            "${Uri.encode(lookupKey)}/$id"
        )
}

@Immutable
data class ContactGroupInfo(
    val id: Long,
    val title: String,
    val accountName: String?,
    val accountType: String?,
    val memberCount: Int
)

@Immutable
data class OwnerProfileInfo(
    val displayName: String,
    val subtitle: String?,
    val photoUri: String?
)

@Immutable
data class GoogleAccountSyncInfo(
    val accountName: String,
    val isAutoSyncEnabled: Boolean,
    val isSyncActive: Boolean,
    val contactCount: Int
)

@Immutable
data class ContactsSyncSummary(
    val totalContacts: Int = 0,
    val googleContactsCount: Int = 0,
    val localContactsCount: Int = 0,
    val accounts: List<GoogleAccountSyncInfo> = emptyList(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
)

@Immutable
data class PhoneNumberInfo(
    val number: String,
    val normalizedNumber: String,
    val displayNumber: String,
    val type: Int,
    val typeLabel: String,
    val regionLabel: String?,
    val isRecent: Boolean = false
) {
    val combinedLabel: String
        get() = if (!regionLabel.isNullOrBlank()) {
            "$typeLabel | $regionLabel"
        } else {
            typeLabel
        }
}

@Immutable
data class ConnectedAppInfo(
    val dataId: Long,
    val mimeType: String,
    val packageName: String,
    val appName: String,
    val actionLabel: String,
    val detailText: String,
    val isVideoAction: Boolean = false,
    val phoneNumber: String? = null
)

@Immutable
data class ConnectedAppGroup(
    val packageName: String,
    val appName: String,
    val actions: List<ConnectedAppInfo>
) {
    val summaryText: String
        get() = actions.map { it.actionLabel }.distinct().joinToString(", ")
}

@Immutable
data class SaveContactPhoneInput(
    val number: String,
    val type: Int = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
)

@Immutable
data class SaveContactAccountOption(
    val accountName: String?,
    val accountType: String?,
    val label: String
)

@Immutable
data class SaveContactDraft(
    val contactId: Long? = null,
    val firstName: String = "",
    val lastName: String = "",
    val company: String = "",
    val phones: List<SaveContactPhoneInput> = listOf(SaveContactPhoneInput("")),
    val email: String = "",
    val emailType: Int = ContactsContract.CommonDataKinds.Email.TYPE_HOME,
    val note: String = "",
    val isStarred: Boolean = false,
    val accountName: String? = null,
    val accountType: String? = null,
    val photoUri: Uri? = null,
    val existingPhotoUri: String? = null
)

@Immutable
data class StructuredNameParts(
    val prefix: String = "",
    val givenName: String = "",
    val middleName: String = "",
    val familyName: String = "",
    val suffix: String = ""
)

@Immutable
data class ContactDetail(
    val id: Long?,
    val lookupKey: String?,
    val displayName: String,
    val structuredName: StructuredNameParts? = null,
    val organization: String? = null,
    val email: String? = null,
    val photoUri: String? = null,
    val photoVersion: Long = 0L,
    val isStarred: Boolean = false,
    val customRingtoneUri: String? = null,
    val customRingtoneTitle: String = "Default",
    val callingWallpaperUri: String? = null,
    val blurCallingWallpaper: Boolean = false,
    val phoneNumbers: List<PhoneNumberInfo> = emptyList(),
    val connectedApps: List<ConnectedAppInfo> = emptyList(),
    val connectedAppGroups: List<ConnectedAppGroup> = emptyList(),
    val note: String? = null,
    val isSavedContact: Boolean = id != null && id > 0L
)

@Immutable
data class VoicemailStatusInfo(
    val voicemailNumber: String?,
    val carrierLabel: String?,
    val statusMessage: String,
    val isConfigured: Boolean
)

@Immutable
data class T9MatchResult(
    val contact: ContactSummary,
    val matchedNumber: String,
    val matchedReason: T9MatchReason,
    val score: Int
)

enum class T9MatchReason {
    NUMBER_CONTAINS,
    NAME_T9,
    INITIALS
}

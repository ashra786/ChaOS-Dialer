package com.hyperdial.app.data.model

import android.provider.CallLog
import androidx.compose.runtime.Immutable

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    BLOCKED,
    VOICEMAIL,
    UNKNOWN;

    val isMissedOrRejected: Boolean
        get() = this == MISSED || this == REJECTED || this == BLOCKED

    companion object {
        fun fromCallLogType(type: Int): CallDirection = when (type) {
            CallLog.Calls.INCOMING_TYPE -> INCOMING
            CallLog.Calls.OUTGOING_TYPE -> OUTGOING
            CallLog.Calls.MISSED_TYPE -> MISSED
            CallLog.Calls.REJECTED_TYPE -> REJECTED
            CallLog.Calls.BLOCKED_TYPE -> BLOCKED
            CallLog.Calls.VOICEMAIL_TYPE -> VOICEMAIL
            else -> UNKNOWN
        }
    }
}

data class RawCallLogRecord(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val contactId: Long?,
    val lookupKey: String?,
    val photoUri: String?,
    val type: Int,
    val dateMs: Long,
    val durationSec: Long,
    val geocodedLocation: String?,
    val phoneAccountId: String?,
    val simSlotLabel: String?
)

@Immutable
data class GroupedCallLog(
    val groupKey: String,
    val latestCallId: Long,
    val contactId: Long?,
    val lookupKey: String?,
    val displayName: String,
    val isSavedContact: Boolean,
    val rawNumber: String,
    val formattedNumber: String,
    val photoUri: String?,
    val direction: CallDirection,
    val latestDateMs: Long,
    val durationSec: Long,
    val totalCount: Int,
    val missedCount: Int,
    val geocodedLocation: String?,
    val simBadge: String?,
    val timestampText: String = "",
    val subtitleText: String = ""
)

@Immutable
data class CallHistoryEntry(
    val id: Long,
    val rawNumber: String,
    val formattedNumber: String,
    val direction: CallDirection,
    val dateMs: Long,
    val durationSec: Long,
    val simBadge: String?,
    val geocodedLocation: String?
)

enum class RecentsFilter(val label: String) {
    ALL("All calls"),
    MISSED("Missed calls"),
    OUTGOING("Outgoing calls"),
    ANSWERED("Answered calls"),
    INTERNATIONAL("International calls"),
    UNKNOWN("Calls from unknown numbers")
}

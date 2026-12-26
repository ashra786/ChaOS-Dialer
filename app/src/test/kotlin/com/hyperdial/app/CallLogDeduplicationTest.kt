package com.hyperdial.app

import android.provider.CallLog
import com.hyperdial.app.data.model.CallDirection
import com.hyperdial.app.data.model.RawCallLogRecord
import com.hyperdial.app.data.repository.CallLogRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class CallLogDeduplicationTest {

    @Test
    fun deduplicateCallLogs_groupsByContactIdAcrossMultipleNumbers() {
        val records = listOf(
            RawCallLogRecord(
                id = 1L,
                number = "+91 98765 43210",
                cachedName = "Rahul Sharma",
                contactId = 42L,
                lookupKey = "lk42",
                photoUri = null,
                type = CallLog.Calls.OUTGOING_TYPE,
                dateMs = 1000L,
                durationSec = 45L,
                geocodedLocation = "Karnataka",
                phoneAccountId = "1",
                simSlotLabel = "SIM 1"
            ),
            RawCallLogRecord(
                id = 2L,
                number = "+91 90000 11111", // Different number, SAME contactId
                cachedName = "Rahul Sharma",
                contactId = 42L,
                lookupKey = "lk42",
                photoUri = null,
                type = CallLog.Calls.MISSED_TYPE,
                dateMs = 5000L,
                durationSec = 0L,
                geocodedLocation = "Karnataka",
                phoneAccountId = "2",
                simSlotLabel = "SIM 2"
            )
        )

        val grouped = CallLogRepository.deduplicateCallLogs(records)
        assertEquals(1, grouped.size)
        assertEquals(2L, grouped.first().latestCallId)
        assertEquals(CallDirection.MISSED, grouped.first().direction)
        assertEquals(2, grouped.first().totalCount)
        assertEquals(1, grouped.first().missedCount)
        assertEquals("SIM 2", grouped.first().simBadge)
    }

    @Test
    fun deduplicateCallLogs_groupsUnsavedByNormalizedPhoneNumberAndOrdersLatestFirst() {
        val records = listOf(
            RawCallLogRecord(10L, "09876543210", null, null, null, null, CallLog.Calls.INCOMING_TYPE, 2000L, 12L, null, null, null),
            RawCallLogRecord(11L, "+91 98765 43210", null, null, null, null, CallLog.Calls.OUTGOING_TYPE, 6000L, 30L, null, null, null),
            RawCallLogRecord(12L, "+91 91111 22222", null, null, null, null, CallLog.Calls.MISSED_TYPE, 4000L, 0L, null, null, null)
        )

        val grouped = CallLogRepository.deduplicateCallLogs(records, countryIso = "IN")
        assertEquals(2, grouped.size)
        assertEquals(11L, grouped[0].latestCallId)
        assertEquals(2, grouped[0].totalCount)
        assertEquals(CallDirection.OUTGOING, grouped[0].direction)
        assertEquals(12L, grouped[1].latestCallId)
        assertEquals(1, grouped[1].totalCount)
        assertEquals(CallDirection.MISSED, grouped[1].direction)

        // Worldwide deduplication: Singapore 8-digit local vs +65 E.164 must collapse into ONE row
        val sgRecords = listOf(
            RawCallLogRecord(20L, "8123 4567", null, null, null, null, CallLog.Calls.INCOMING_TYPE, 2000L, 12L, null, null, null),
            RawCallLogRecord(21L, "+65 8123 4567", null, null, null, null, CallLog.Calls.OUTGOING_TYPE, 6000L, 30L, null, null, null),
            RawCallLogRecord(22L, "+49 151 23456789", null, null, null, null, CallLog.Calls.MISSED_TYPE, 4000L, 0L, null, null, null)
        )
        val sgGrouped = CallLogRepository.deduplicateCallLogs(sgRecords, countryIso = "SG")
        assertEquals(2, sgGrouped.size)
        assertEquals(21L, sgGrouped[0].latestCallId)
        assertEquals(2, sgGrouped[0].totalCount)
        assertEquals(22L, sgGrouped[1].latestCallId)
    }

    @Test
    fun deduplicateCallLogs_alwaysLabelsBlockedCallsClearly() {
        val records = listOf(
            RawCallLogRecord(
                id = 30L,
                number = "+91 98765 00001",
                cachedName = "Blocked Contact",
                contactId = 77L,
                lookupKey = "lk77",
                photoUri = null,
                type = android.provider.CallLog.Calls.BLOCKED_TYPE,
                dateMs = 1_700_000_000_000L,
                durationSec = 0L,
                geocodedLocation = "India",
                phoneAccountId = "1",
                simSlotLabel = "SIM 1"
            )
        )
        val grouped = CallLogRepository.deduplicateCallLogs(records, nowMs = 1_700_000_000_000L, countryIso = "IN")
        assertEquals(1, grouped.size)
        assertEquals(CallDirection.BLOCKED, grouped[0].direction)
        assertEquals(true, grouped[0].subtitleText.contains("Blocked call"))
    }
}

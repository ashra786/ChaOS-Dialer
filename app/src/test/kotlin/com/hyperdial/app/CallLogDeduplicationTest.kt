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

        val grouped = CallLogRepository.deduplicateCallLogs(records)
        assertEquals(2, grouped.size)
        assertEquals(11L, grouped[0].latestCallId)
        assertEquals(2, grouped[0].totalCount)
        assertEquals(CallDirection.OUTGOING, grouped[0].direction)
        assertEquals(12L, grouped[1].latestCallId)
        assertEquals(1, grouped[1].totalCount)
        assertEquals(CallDirection.MISSED, grouped[1].direction)
    }
}

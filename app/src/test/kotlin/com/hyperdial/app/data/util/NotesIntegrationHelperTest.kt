package com.hyperdial.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Test

class NotesIntegrationHelperTest {

    @Test
    fun usesSavedContactNameWhenAvailable() {
        assertEquals(
            "Mom",
            NotesIntegrationHelper.resolveNoteTitle("+919876543210", "Mom")
        )
        assertEquals(
            "Rahul Office",
            NotesIntegrationHelper.resolveNoteTitle("9876543210", "  Rahul Office  ")
        )
    }

    @Test
    fun fallsBackToMobileNumberWhenUnsavedOrGeneric() {
        val number = "+919876543210"
        val formatted = PhoneNumberHelper.formatDisplayNumber(number)
        assertEquals(formatted, NotesIntegrationHelper.resolveNoteTitle(number, null))
        assertEquals(formatted, NotesIntegrationHelper.resolveNoteTitle(number, ""))
        assertEquals(formatted, NotesIntegrationHelper.resolveNoteTitle(number, "Unknown"))
        assertEquals(formatted, NotesIntegrationHelper.resolveNoteTitle(number, "Private number"))
        assertEquals(formatted, NotesIntegrationHelper.resolveNoteTitle(number, number))
    }
}

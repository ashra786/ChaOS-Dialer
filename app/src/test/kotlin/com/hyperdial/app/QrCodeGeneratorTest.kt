package com.hyperdial.app

import android.provider.ContactsContract
import com.hyperdial.app.data.model.PhoneNumberInfo
import com.hyperdial.app.data.model.StructuredNameParts
import com.hyperdial.app.data.util.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun buildVCard3_containsValidHeadersEscapingAndNumbers() {
        val vcard = QrCodeGenerator.buildVCard3(
            displayName = "Aarav; Mehta",
            structuredName = StructuredNameParts(givenName = "Aarav", familyName = "Mehta"),
            phoneNumbers = listOf(
                PhoneNumberInfo(
                    number = "+919876543210",
                    normalizedNumber = "9876543210",
                    displayNumber = "+91 98765 43210",
                    type = ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                    typeLabel = "Mobile",
                    regionLabel = "Karnataka",
                    isRecent = true
                ),
                PhoneNumberInfo(
                    number = "+918012345678",
                    normalizedNumber = "8012345678",
                    displayNumber = "+91 80 1234 5678",
                    type = ContactsContract.CommonDataKinds.Phone.TYPE_WORK,
                    typeLabel = "Work",
                    regionLabel = null,
                    isRecent = false
                )
            ),
            email = "aarav@example.com",
            organization = "Hyper Labs, Inc."
        )

        assertTrue(vcard.startsWith("BEGIN:VCARD\r\nVERSION:3.0\r\n"))
        assertTrue(vcard.contains("FN:Aarav\\; Mehta\r\n"))
        assertTrue(vcard.contains("N:Mehta;Aarav;;;\r\n"))
        assertTrue(vcard.contains("TEL;TYPE=CELL:+919876543210\r\n"))
        assertTrue(vcard.contains("TEL;TYPE=WORK:+918012345678\r\n"))
        assertTrue(vcard.contains("EMAIL;TYPE=INTERNET:aarav@example.com\r\n"))
        assertTrue(vcard.contains("ORG:Hyper Labs\\, Inc.\r\n"))
        assertTrue(vcard.endsWith("END:VCARD\r\n"))
    }

    @Test
    fun sanitizeFileName_replacesUnsupportedChars() {
        assertEquals("Aarav_Mehta", QrCodeGenerator.sanitizeFileName("Aarav / Mehta"))
        assertEquals("contact", QrCodeGenerator.sanitizeFileName("   "))
    }
}

package com.hyperdial.app.data.util

import android.graphics.Bitmap
import android.graphics.Color
import android.provider.ContactsContract
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.hyperdial.app.data.model.ContactDetail
import com.hyperdial.app.data.model.PhoneNumberInfo
import com.hyperdial.app.data.model.StructuredNameParts

object QrCodeGenerator {

    fun buildVCard3(contact: ContactDetail): String = buildVCard3(
        displayName = contact.displayName,
        structuredName = contact.structuredName,
        phoneNumbers = contact.phoneNumbers,
        email = contact.email,
        organization = contact.organization
    )

    fun buildVCard3(
        displayName: String,
        structuredName: StructuredNameParts? = null,
        phoneNumbers: List<PhoneNumberInfo>,
        email: String? = null,
        organization: String? = null
    ): String = buildString {
        append("BEGIN:VCARD\r\n")
        append("VERSION:3.0\r\n")

        val safeName = escapeVCardValue(displayName.ifBlank {
            phoneNumbers.firstOrNull()?.displayNumber ?: "Contact"
        })
        append("FN:$safeName\r\n")

        if (structuredName != null && (
                structuredName.familyName.isNotBlank() ||
                    structuredName.givenName.isNotBlank()
                )
        ) {
            append(
                "N:${escapeVCardValue(structuredName.familyName)};" +
                    "${escapeVCardValue(structuredName.givenName)};" +
                    "${escapeVCardValue(structuredName.middleName)};" +
                    "${escapeVCardValue(structuredName.prefix)};" +
                    "${escapeVCardValue(structuredName.suffix)}\r\n"
            )
        } else {
            val tokens = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val given = tokens.firstOrNull().orEmpty()
            val family = if (tokens.size > 1) tokens.drop(1).joinToString(" ") else ""
            append("N:${escapeVCardValue(family)};${escapeVCardValue(given)};;;\r\n")
        }

        phoneNumbers.forEach { phone ->
            val vcardType = when (phone.type) {
                ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "HOME"
                ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "WORK"
                ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME,
                ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK -> "FAX"
                else -> "CELL"
            }
            append("TEL;TYPE=$vcardType:${phone.number.trim()}\r\n")
        }

        if (!email.isNullOrBlank()) {
            append("EMAIL;TYPE=INTERNET:${escapeVCardValue(email.trim())}\r\n")
        }

        if (!organization.isNullOrBlank()) {
            append("ORG:${escapeVCardValue(organization.trim())}\r\n")
        }

        append("END:VCARD\r\n")
    }

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            null
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_')
        return cleaned.ifBlank { "contact" }.take(40)
    }

    private fun escapeVCardValue(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")
}

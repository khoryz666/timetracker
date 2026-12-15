package com.khoryz666.waypoint.ui.care

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract

data class TrustedContact(val name: String, val number: String)

/** The hard day screen's own messaging and dial intents; the app never contacts anyone itself. */
object CareContacts {
    fun smsIntent(number: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + clean(number)))

    fun dialIntent(number: String): Intent =
        Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits(number)))

    fun pickContactIntent(): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    /** Reads the contact returned by ACTION_PICK; a denied or unreadable pick returns null. */
    fun readPickedContact(context: Context, uri: Uri): TrustedContact? = runCatching {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val number = cursor.getString(0)?.trim().orEmpty()
            if (number.isEmpty()) return null
            val name = cursor.getString(1)?.trim().orEmpty()
            TrustedContact(name.ifEmpty { number }, number)
        }
    }.getOrNull()

    private fun clean(number: String) = number.filter { it.isDigit() || it == '+' }

    private fun digits(number: String) = number.filter(Char::isDigit)
}

package com.sonic.dialer2.data

import android.Manifest
import android.content.Context
import android.provider.ContactsContract
import com.sonic.dialer2.telecom.DialerRoleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceContact(
    val id: String,
    val name: String,
    val number: String,
    val photoUri: String?,
    val starred: Boolean
)

class ContactsRepository(private val context: Context) {

    suspend fun loadContacts(query: String = ""): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!DialerRoleManager.hasPermission(context, Manifest.permission.READ_CONTACTS)) {
            return@withContext emptyList()
        }

        val results = mutableListOf<DeviceContact>()
        val seenNumbers = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )

        val selection = if (query.isBlank()) {
            null
        } else {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        }
        val selectionArgs = if (query.isBlank()) null else arrayOf("%$query%", "%$query%")

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)

                while (cursor.moveToNext() && results.size < 400) {
                    val number = cursor.getString(numIdx).orEmpty().trim()
                    val normalized = number.filter { it.isDigit() || it == '+' }
                    if (normalized.isEmpty() || !seenNumbers.add(normalized)) continue

                    results.add(
                        DeviceContact(
                            id = cursor.getString(idIdx).orEmpty(),
                            name = cursor.getString(nameIdx).orEmpty().ifBlank { number },
                            number = number,
                            photoUri = cursor.getString(photoIdx),
                            starred = cursor.getInt(starIdx) == 1
                        )
                    )
                }
            }
        }
        results
    }
}

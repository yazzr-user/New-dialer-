package com.sonic.dialer2.data

import android.Manifest
import android.content.Context
import android.provider.CallLog
import com.sonic.dialer2.telecom.DialerRoleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceCallLogEntry(
    val id: Long,
    val name: String,
    val number: String,
    val type: Int, // CallLog.Calls.INCOMING_TYPE / OUTGOING_TYPE / MISSED_TYPE
    val dateMillis: Long,
    val durationSec: Long,
    val phoneAccountId: String?
)

class CallLogRepository(private val context: Context) {

    suspend fun loadRecentCalls(limit: Int = 120): List<DeviceCallLogEntry> = withContext(Dispatchers.IO) {
        if (!DialerRoleManager.hasPermission(context, Manifest.permission.READ_CALL_LOG)) {
            return@withContext emptyList()
        }

        val entries = mutableListOf<DeviceCallLogEntry>()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.PHONE_ACCOUNT_ID
        )

        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                val accIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)

                while (cursor.moveToNext() && entries.size < limit) {
                    val number = cursor.getString(numIdx).orEmpty()
                    val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: number
                    entries.add(
                        DeviceCallLogEntry(
                            id = cursor.getLong(idIdx),
                            name = name,
                            number = number,
                            type = cursor.getInt(typeIdx),
                            dateMillis = cursor.getLong(dateIdx),
                            durationSec = cursor.getLong(durIdx),
                            phoneAccountId = cursor.getString(accIdx)
                        )
                    )
                }
            }
        }
        entries
    }
}

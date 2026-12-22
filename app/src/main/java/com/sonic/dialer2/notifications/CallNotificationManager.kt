package com.sonic.dialer2.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sonic.dialer2.InCallActivity
import com.sonic.dialer2.R

/**
 * Manages Incoming, Ongoing, and Missed Call notifications.
 * Does NOT override system ringtone or vibration (uses channel importance only).
 * Callback PendingIntent routes strictly through CentralSimRouter inside CallActionReceiver.
 */
class CallNotificationManager(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || manager == null) return

        val incoming = NotificationChannel(
            CHANNEL_INCOMING,
            context.getString(R.string.channel_incoming_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_incoming_desc)
            setSound(null, null) // Respect system ringtone managed by Telecom
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            context.getString(R.string.channel_ongoing_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_ongoing_desc)
            setSound(null, null)
            enableVibration(false)
        }

        val missed = NotificationChannel(
            CHANNEL_MISSED,
            context.getString(R.string.channel_missed_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_missed_desc)
        }

        manager.createNotificationChannels(listOf(incoming, ongoing, missed))
    }

    fun showIncomingCallNotification(name: String, number: String) {
        val fullScreenIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, 1001, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val answerPi = broadcastPendingIntent(1002, CallActionReceiver.ACTION_ANSWER, number)
        val declinePi = broadcastPendingIntent(1003, CallActionReceiver.ACTION_DECLINE, number)

        val notif = NotificationCompat.Builder(context, CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText("Incoming call · $number")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, context.getString(R.string.action_decline), declinePi)
            .addAction(0, context.getString(R.string.action_answer), answerPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    fun showOngoingCallNotification(name: String, number: String) {
        val openIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPi = PendingIntent.getActivity(
            context, 1004, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangupPi = broadcastPendingIntent(1005, CallActionReceiver.ACTION_HANGUP, number)

        val notif = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText("Ongoing call · $number")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setUsesChronometer(true)
            .addAction(0, context.getString(R.string.action_hangup), hangupPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    fun showMissedCallNotification(name: String, number: String) {
        val callbackPi = broadcastPendingIntent(2000 + (number.hashCode() and 0x7FF), CallActionReceiver.ACTION_CALLBACK, number)
        val notif = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Missed call")
            .setContentText("$name · $number")
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.action_callback), callbackPi)
            .build()

        runCatching { manager?.notify(NOTIF_MISSED_BASE_ID + (number.hashCode() and 0xFF), notif) }
    }

    fun cancelActiveCallNotification() {
        manager?.cancel(NOTIF_ACTIVE_CALL_ID)
    }

    private fun broadcastPendingIntent(requestCode: Int, action: String, number: String): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            putExtra(CallActionReceiver.EXTRA_NUMBER, number)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_INCOMING = "dialer2_incoming"
        const val CHANNEL_ONGOING = "dialer2_ongoing"
        const val CHANNEL_MISSED = "dialer2_missed"
        private const val NOTIF_ACTIVE_CALL_ID = 4101
        private const val NOTIF_MISSED_BASE_ID = 4200
    }
}

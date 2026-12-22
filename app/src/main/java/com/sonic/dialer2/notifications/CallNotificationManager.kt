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
 * Manages Incoming, Ongoing, Gaming-Mode Heads-Up/Shade, and Missed Call notifications.
 * Strictly respects Android Silent/Vibrate mode (channels carry null sound / disabled vibration
 * so system Telecom ringtone policy stays authoritative).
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
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val gamingIncoming = NotificationChannel(
            CHANNEL_GAMING_INCOMING,
            context.getString(R.string.channel_gaming_incoming_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_gaming_incoming_desc)
            setSound(null, null)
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

        val gamingOngoing = NotificationChannel(
            CHANNEL_GAMING_ONGOING,
            context.getString(R.string.channel_gaming_ongoing_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_gaming_ongoing_desc)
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

        manager.createNotificationChannels(
            listOf(incoming, gamingIncoming, ongoing, gamingOngoing, missed)
        )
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
            .setSilent(true)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, context.getString(R.string.action_decline), declinePi)
            .addAction(0, context.getString(R.string.action_answer), answerPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    /**
     * Gaming Mode compact heads-up incoming call notification:
     * - NO fullScreenIntent (keeps the active game undisturbed in foreground)
     * - Answer/Decline buttons directly in heads-up strip
     * - Swipe-dismiss triggers ACTION_HEADSUP_DISMISSED so the call stays alive in the shade
     */
    fun showGamingIncomingHeadsUp(name: String, number: String) {
        val openPi = openInCallPendingIntent(1101)
        val answerPi = broadcastPendingIntent(1102, CallActionReceiver.ACTION_ANSWER, number)
        val declinePi = broadcastPendingIntent(1103, CallActionReceiver.ACTION_DECLINE, number)
        val dismissPi = broadcastPendingIntent(
            1104,
            CallActionReceiver.ACTION_HEADSUP_DISMISSED,
            number,
            extraName = name
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_GAMING_INCOMING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText("Gaming Mode · Incoming · $number")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(openPi)
            .setDeleteIntent(dismissPi)
            .setAutoCancel(false)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, context.getString(R.string.action_decline), declinePi)
            .addAction(0, context.getString(R.string.action_answer), answerPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    /**
     * Posted silently into the notification shade if the user swipes away the heads-up banner
     * while a call is still ringing — keeps Answer/Decline reachable without rejecting the call.
     */
    fun showRingingInShadeNotification(name: String, number: String) {
        val openPi = openInCallPendingIntent(1105)
        val answerPi = broadcastPendingIntent(1106, CallActionReceiver.ACTION_ANSWER, number)
        val declinePi = broadcastPendingIntent(1107, CallActionReceiver.ACTION_DECLINE, number)

        val notif = NotificationCompat.Builder(context, CHANNEL_GAMING_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText("Ringing in background · $number")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, context.getString(R.string.action_decline), declinePi)
            .addAction(0, context.getString(R.string.action_answer), answerPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    fun showOngoingCallNotification(
        name: String,
        number: String,
        isSpeakerOn: Boolean = false,
        isMuted: Boolean = false,
        gamingMode: Boolean = false
    ) {
        val openPi = openInCallPendingIntent(1004)
        val speakerPi = broadcastPendingIntent(1006, CallActionReceiver.ACTION_TOGGLE_SPEAKER, number)
        val mutePi = broadcastPendingIntent(1007, CallActionReceiver.ACTION_TOGGLE_MUTE, number)
        val hangupPi = broadcastPendingIntent(1005, CallActionReceiver.ACTION_HANGUP, number)

        val channelId = if (gamingMode) CHANNEL_GAMING_ONGOING else CHANNEL_ONGOING
        val speakerLabel = context.getString(if (isSpeakerOn) R.string.action_speaker_on else R.string.action_speaker)
        val muteLabel = context.getString(if (isMuted) R.string.action_unmute else R.string.action_mute)
        val subtitle = buildString {
            if (gamingMode) append("In game · ") else append("Ongoing call · ")
            if (number.isNotBlank()) append(number)
            if (isSpeakerOn) append(" · Speaker")
            if (isMuted) append(" · Muted")
        }

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText(subtitle)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .addAction(0, speakerLabel, speakerPi)
            .addAction(0, muteLabel, mutePi)
            .addAction(0, context.getString(R.string.action_hangup), hangupPi)
            .build()

        runCatching { manager?.notify(NOTIF_ACTIVE_CALL_ID, notif) }
    }

    fun showMissedCallNotification(name: String, number: String) {
        val callbackPi = broadcastPendingIntent(
            2000 + (number.hashCode() and 0x7FF),
            CallActionReceiver.ACTION_CALLBACK,
            number
        )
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

    private fun openInCallPendingIntent(requestCode: Int): PendingIntent {
        val openIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context, requestCode, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun broadcastPendingIntent(
        requestCode: Int,
        action: String,
        number: String,
        extraName: String? = null
    ): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            putExtra(CallActionReceiver.EXTRA_NUMBER, number)
            if (!extraName.isNullOrBlank()) {
                putExtra(CallActionReceiver.EXTRA_CALLER_NAME, extraName)
            }
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_INCOMING = "dialer2_incoming"
        const val CHANNEL_GAMING_INCOMING = "dialer2_gaming_incoming"
        const val CHANNEL_ONGOING = "dialer2_ongoing"
        const val CHANNEL_GAMING_ONGOING = "dialer2_gaming_ongoing"
        const val CHANNEL_MISSED = "dialer2_missed"
        private const val NOTIF_ACTIVE_CALL_ID = 4101
        private const val NOTIF_MISSED_BASE_ID = 4200
    }
}

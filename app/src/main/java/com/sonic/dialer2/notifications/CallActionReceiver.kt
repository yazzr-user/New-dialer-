package com.sonic.dialer2.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.Call
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.MainActivity
import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.CallRouteResult
import com.sonic.dialer2.telecom.CallStateRepository

/**
 * Handles notification actions (Answer, Decline, Hangup, Speaker, Mute,
 * Gaming Heads-Up Dismiss keepalive, and Missed-Call Callback).
 * Callback action strictly routes through [CentralSimRouter] — never uses incoming SIM.
 */
class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as DialerApplication
        when (intent.action) {
            ACTION_ANSWER -> {
                CallStateRepository.answer()
                val snapshot = CallStateRepository.primaryCall.value
                val number = snapshot?.number ?: intent.getStringExtra(EXTRA_NUMBER).orEmpty()
                val name = snapshot?.displayName?.takeIf { it.isNotBlank() } ?: number
                val gaming = app.gamingMode.shouldKeepGameForegroundOnAnswer()
                app.callNotifications.showOngoingCallNotification(
                    name = name,
                    number = number,
                    isSpeakerOn = snapshot?.isSpeakerOn ?: false,
                    isMuted = snapshot?.isMuted ?: false,
                    gamingMode = gaming
                )
            }
            ACTION_DECLINE -> {
                CallStateRepository.reject()
                app.gamingMode.clearIncomingGamingSession()
            }
            ACTION_HANGUP -> {
                CallStateRepository.disconnect()
                app.gamingMode.clearIncomingGamingSession()
            }
            ACTION_TOGGLE_SPEAKER -> {
                CallStateRepository.toggleSpeaker()
                refreshOngoingNotification(app)
            }
            ACTION_TOGGLE_MUTE -> {
                CallStateRepository.toggleMute()
                refreshOngoingNotification(app)
            }
            ACTION_HEADSUP_DISMISSED -> {
                val snapshot = CallStateRepository.primaryCall.value
                if (snapshot != null && snapshot.state == Call.STATE_RINGING) {
                    if (app.gamingMode.config.value.keepCallAliveOnHeadsUpDismiss) {
                        val fallbackName = intent.getStringExtra(EXTRA_CALLER_NAME)
                            ?.takeIf { it.isNotBlank() } ?: snapshot.displayName
                        app.callNotifications.showRingingInShadeNotification(
                            name = fallbackName,
                            number = snapshot.number
                        )
                    }
                }
            }
            ACTION_CALLBACK -> {
                val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
                if (number.isBlank()) return
                val result = app.simRouter.placeCall(number, CallEntryPoint.NOTIFICATION_ACTION)
                if (result is CallRouteResult.NeedsSelection || result is CallRouteResult.BlockedUnavailable) {
                    val launch = Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_NUMBER, number)
                    }
                    context.startActivity(launch)
                }
            }
        }
    }

    private fun refreshOngoingNotification(app: DialerApplication) {
        val snap = CallStateRepository.primaryCall.value ?: return
        app.callNotifications.showOngoingCallNotification(
            name = snap.displayName.ifBlank { snap.number },
            number = snap.number,
            isSpeakerOn = snap.isSpeakerOn,
            isMuted = snap.isMuted,
            gamingMode = app.gamingMode.shouldKeepGameForegroundOnAnswer()
        )
    }

    companion object {
        const val ACTION_ANSWER = "com.sonic.dialer2.ACTION_ANSWER"
        const val ACTION_DECLINE = "com.sonic.dialer2.ACTION_DECLINE"
        const val ACTION_HANGUP = "com.sonic.dialer2.ACTION_HANGUP"
        const val ACTION_TOGGLE_SPEAKER = "com.sonic.dialer2.ACTION_TOGGLE_SPEAKER"
        const val ACTION_TOGGLE_MUTE = "com.sonic.dialer2.ACTION_TOGGLE_MUTE"
        const val ACTION_HEADSUP_DISMISSED = "com.sonic.dialer2.ACTION_HEADSUP_DISMISSED"
        const val ACTION_CALLBACK = "com.sonic.dialer2.ACTION_CALLBACK"
        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
    }
}

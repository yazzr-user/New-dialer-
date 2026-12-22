package com.sonic.dialer2.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.MainActivity
import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.CallRouteResult
import com.sonic.dialer2.telecom.CallStateRepository

/**
 * Handles notification actions (Answer, Decline, Hangup, Missed-Call Callback).
 * Callback action strictly routes through [CentralSimRouter] — never uses incoming SIM.
 */
class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ANSWER -> CallStateRepository.answer()
            ACTION_DECLINE -> CallStateRepository.reject()
            ACTION_HANGUP -> CallStateRepository.disconnect()
            ACTION_CALLBACK -> {
                val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
                if (number.isBlank()) return
                val app = context.applicationContext as DialerApplication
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

    companion object {
        const val ACTION_ANSWER = "com.sonic.dialer2.ACTION_ANSWER"
        const val ACTION_DECLINE = "com.sonic.dialer2.ACTION_DECLINE"
        const val ACTION_HANGUP = "com.sonic.dialer2.ACTION_HANGUP"
        const val ACTION_CALLBACK = "com.sonic.dialer2.ACTION_CALLBACK"
        const val EXTRA_NUMBER = "extra_number"
    }
}

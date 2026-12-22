package com.sonic.dialer2.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.InCallActivity

/**
 * Genuine Android [InCallService] handling incoming, outgoing, and ongoing calls,
 * call waiting, audio routing, and full-screen presentation without overriding
 * system ringtone or vibration configuration.
 */
class SonicInCallService : InCallService() {

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallStateRepository.onCallStateChanged(call)
            updateNotificationOrScreen(call, state)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            CallStateRepository.emitSnapshot()
        }
    }

    override fun onCreate() {
        super.onCreate()
        CallStateRepository.attachService(this)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        call.registerCallback(callCallback)
        CallStateRepository.addCall(call)

        val state = call.details?.state ?: Call.STATE_RINGING
        updateNotificationOrScreen(call, state)

        // Launch native InCallActivity immediately when full-screen presentation is active
        val intent = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        CallStateRepository.removeCall(call)

        if (CallStateRepository.activeCallsCount() == 0) {
            val app = application as DialerApplication
            app.callNotifications.cancelActiveCallNotification()
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        CallStateRepository.onAudioStateChanged(audioState)
    }

    override fun onDestroy() {
        CallStateRepository.detachService()
        super.onDestroy()
    }

    private fun updateNotificationOrScreen(call: Call, state: Int) {
        val app = application as DialerApplication
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
        when (state) {
            Call.STATE_RINGING -> {
                app.callNotifications.showIncomingCallNotification(displayName, number)
            }
            Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_HOLDING -> {
                app.callNotifications.showOngoingCallNotification(displayName, number)
            }
            Call.STATE_DISCONNECTED -> {
                val disconnectCode = call.details?.disconnectCause?.code
                if (disconnectCode == android.telecom.DisconnectCause.MISSED) {
                    app.callNotifications.showMissedCallNotification(displayName, number)
                }
                app.callNotifications.cancelActiveCallNotification()
            }
        }
    }
}

package com.sonic.dialer2.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.InCallActivity
import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.island.DynamicIslandOverlayService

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
        val app = application as DialerApplication
        val state = CallStateRepository.getCallStateCompat(call)
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()

        // Respect local offline block list on incoming ringing calls
        if (state == Call.STATE_RINGING && app.blockList.isBlocked(number)) {
            runCatching { call.reject(false, null) }
            return
        }

        call.registerCallback(callCallback)
        CallStateRepository.addCall(call)

        val fallback = app.layoutStorage.config.value.defaultIncomingMode
        val mode = if (state == Call.STATE_RINGING) {
            app.gamingMode.resolvePresentationMode(fallback)
        } else {
            AppPresentationMode.FULL_SCREEN
        }

        val suppressFullScreen = state == Call.STATE_RINGING && mode != AppPresentationMode.FULL_SCREEN
        updateNotificationOrScreen(call, state, suppressFullScreen)

        if (state == Call.STATE_RINGING && mode == AppPresentationMode.DYNAMIC_ISLAND) {
            val islandCfg = app.layoutStorage.config.value.dynamicIsland
            if (islandCfg.enabled && islandCfg.useOverlayWhenPermitted) {
                DynamicIslandOverlayService.showIfPermitted(this)
            }
        }

        val shouldOpenFullScreen = when {
            suppressFullScreen -> false
            state != Call.STATE_RINGING -> true
            else -> app.layoutStorage.config.value.fullScreenIncoming
        }
        if (shouldOpenFullScreen) {
            val intent = Intent(this, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(intent) }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        CallStateRepository.removeCall(call)

        if (CallStateRepository.activeCallsCount() == 0) {
            val app = application as DialerApplication
            DynamicIslandOverlayService.hide(this)
            app.gamingMode.clearIncomingGamingSession()
            app.callNotifications.cancelActiveCallNotification()
        }
    }

    @Deprecated("Deprecated in API 34, kept for API 26–33 compatibility including Realme 8 5G Android 13")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        CallStateRepository.onAudioStateChanged(audioState)
        val snap = CallStateRepository.primaryCall.value ?: return
        if (snap.state == Call.STATE_ACTIVE || snap.state == Call.STATE_DIALING || snap.state == Call.STATE_HOLDING) {
            val app = application as DialerApplication
            app.callNotifications.showOngoingCallNotification(
                name = snap.displayName.ifBlank { snap.number },
                number = snap.number,
                isSpeakerOn = snap.isSpeakerOn,
                isMuted = snap.isMuted,
                gamingMode = app.gamingMode.shouldKeepGameForegroundOnAnswer()
            )
        }
    }

    override fun onDestroy() {
        DynamicIslandOverlayService.hide(this)
        CallStateRepository.detachService()
        super.onDestroy()
    }

    private fun updateNotificationOrScreen(
        call: Call,
        state: Int,
        suppressFullScreenOverride: Boolean? = null
    ) {
        val app = application as DialerApplication
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
        val snap = CallStateRepository.primaryCall.value

        when (state) {
            Call.STATE_RINGING -> {
                val gamingSuppress = suppressFullScreenOverride ?: app.gamingMode.shouldSuppressFullScreenIncoming()
                if (gamingSuppress) {
                    app.callNotifications.showGamingIncomingHeadsUp(displayName, number)
                } else {
                    app.callNotifications.showIncomingCallNotification(displayName, number)
                }
            }
            Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_HOLDING -> {
                val gamingOngoing = app.gamingMode.shouldKeepGameForegroundOnAnswer()
                app.callNotifications.showOngoingCallNotification(
                    name = displayName,
                    number = number,
                    isSpeakerOn = snap?.isSpeakerOn ?: false,
                    isMuted = snap?.isMuted ?: false,
                    gamingMode = gamingOngoing
                )
            }
            Call.STATE_DISCONNECTED -> {
                val disconnectCode = call.details?.disconnectCause?.code
                if (disconnectCode == android.telecom.DisconnectCause.MISSED) {
                    app.callNotifications.showMissedCallNotification(displayName, number)
                }
                DynamicIslandOverlayService.hide(this)
                app.gamingMode.clearIncomingGamingSession()
                app.callNotifications.cancelActiveCallNotification()
            }
        }
    }
}

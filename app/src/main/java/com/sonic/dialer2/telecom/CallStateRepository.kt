package com.sonic.dialer2.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveCallSnapshot(
    val number: String,
    val displayName: String,
    val state: Int,
    val connectTimeMillis: Long,
    val simLabel: String,
    val hasHoldingCall: Boolean,
    val isMuted: Boolean,
    val isSpeakerOn: Boolean,
    val isBluetoothOn: Boolean
)

/**
 * Process-wide reactive bridge between [SonicInCallService] and Compose UI.
 * Never simulates fake calls — reflects strictly genuine Telecom [Call] objects.
 */
object CallStateRepository {

    private var boundService: InCallService? = null
    private val trackedCalls = mutableListOf<Call>()

    private val _primaryCall = MutableStateFlow<ActiveCallSnapshot?>(null)
    val primaryCall: StateFlow<ActiveCallSnapshot?> = _primaryCall.asStateFlow()

    fun getCallStateCompat(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details?.state ?: Call.STATE_DISCONNECTED
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }

    fun attachService(service: InCallService) {
        boundService = service
    }

    fun detachService() {
        boundService = null
        trackedCalls.clear()
        _primaryCall.value = null
    }

    fun addCall(call: Call) {
        if (!trackedCalls.contains(call)) trackedCalls.add(call)
        emitSnapshot()
    }

    fun removeCall(call: Call) {
        trackedCalls.remove(call)
        emitSnapshot()
    }

    fun onCallStateChanged(call: Call) {
        emitSnapshot()
    }

    fun onAudioStateChanged(audioState: CallAudioState?) {
        emitSnapshot()
    }

    fun activeCallsCount(): Int = trackedCalls.size

    private fun pickPrimaryCall(): Call? {
        return trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
            ?: trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: trackedCalls.firstOrNull {
                val st = getCallStateCompat(it)
                st == Call.STATE_DIALING || st == Call.STATE_CONNECTING
            }
            ?: trackedCalls.firstOrNull()
    }

    fun emitSnapshot() {
        val primary = pickPrimaryCall()
        if (primary == null) {
            _primaryCall.value = null
            return
        }
        val details = primary.details
        @Suppress("DEPRECATION")
        val audio = boundService?.callAudioState
        val route = audio?.route ?: CallAudioState.ROUTE_EARPIECE
        val number = details?.handle?.schemeSpecificPart.orEmpty()
        val callerDisplay = details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
        val accountLabel = details?.accountHandle?.id?.let { "SIM ($it)" } ?: "Carrier"

        _primaryCall.value = ActiveCallSnapshot(
            number = number,
            displayName = callerDisplay,
            state = getCallStateCompat(primary),
            connectTimeMillis = details?.connectTimeMillis ?: 0L,
            simLabel = accountLabel,
            hasHoldingCall = trackedCalls.any { it != primary && getCallStateCompat(it) == Call.STATE_HOLDING },
            isMuted = audio?.isMuted ?: false,
            isSpeakerOn = (route and CallAudioState.ROUTE_SPEAKER) != 0,
            isBluetoothOn = (route and CallAudioState.ROUTE_BLUETOOTH) != 0
        )
    }

    fun answer() {
        pickPrimaryCall()?.answer(0)
    }

    fun reject() {
        pickPrimaryCall()?.reject(false, null)
    }

    fun disconnect() {
        pickPrimaryCall()?.disconnect()
    }

    fun toggleHold() {
        val call = pickPrimaryCall() ?: return
        if (getCallStateCompat(call) == Call.STATE_HOLDING) call.unhold() else call.hold()
    }

    fun swapCalls() {
        val held = trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_HOLDING }
        held?.unhold()
    }

    fun toggleMute() {
        @Suppress("DEPRECATION")
        val audio = boundService?.callAudioState ?: return
        boundService?.setMuted(!audio.isMuted)
    }

    fun toggleSpeaker() {
        @Suppress("DEPRECATION")
        val audio = boundService?.callAudioState ?: return
        val onSpeaker = (audio.route and CallAudioState.ROUTE_SPEAKER) != 0
        @Suppress("DEPRECATION")
        boundService?.setAudioRoute(
            if (onSpeaker) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
        )
    }

    fun toggleBluetooth() {
        @Suppress("DEPRECATION")
        val audio = boundService?.callAudioState ?: return
        val onBt = (audio.route and CallAudioState.ROUTE_BLUETOOTH) != 0
        @Suppress("DEPRECATION")
        boundService?.setAudioRoute(
            if (onBt) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_BLUETOOTH
        )
    }

    fun playDtmf(digit: Char) {
        pickPrimaryCall()?.playDtmfTone(digit)
    }

    fun stopDtmf() {
        pickPrimaryCall()?.stopDtmfTone()
    }
}

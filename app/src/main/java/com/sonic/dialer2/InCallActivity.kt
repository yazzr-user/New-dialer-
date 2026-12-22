package com.sonic.dialer2

import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.telecom.CallStateRepository
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.Dialer2Theme
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = application as DialerApplication

        setContent {
            val config by app.layoutStorage.config.collectAsState()
            val call by CallStateRepository.primaryCall.collectAsState()
            var elapsedSec by remember { mutableLongStateOf(0L) }

            LaunchedEffect(call) {
                if (call == null) {
                    finish()
                }
            }

            LaunchedEffect(call?.state, call?.connectTimeMillis) {
                while (call?.state == Call.STATE_ACTIVE) {
                    val start = call?.connectTimeMillis ?: 0L
                    elapsedSec = if (start > 0L) (System.currentTimeMillis() - start) / 1000L else elapsedSec + 1L
                    delay(1000L)
                }
            }

            Dialer2Theme(darkTheme = config.darkTheme) {
                val activeCall = call ?: return@Dialer2Theme
                val screenType = when (activeCall.state) {
                    Call.STATE_RINGING -> ScreenType.INCOMING
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> ScreenType.OUTGOING
                    else -> ScreenType.ONGOING
                }
                val screen = config.screens[screenType] ?: return@Dialer2Theme
                var animTime by remember(screenType, config.lowPerformanceMode) {
                    mutableFloatStateOf(if (config.lowPerformanceMode) screen.durationSec else 0f)
                }

                LaunchedEffect(screenType, config.lowPerformanceMode, screen.durationSec) {
                    if (config.lowPerformanceMode) {
                        animTime = screen.durationSec
                    } else {
                        animTime = 0f
                        val startNanos = System.nanoTime()
                        while (animTime < screen.durationSec) {
                            animTime = ((System.nanoTime() - startNanos) / 1_000_000_000f)
                                .coerceAtMost(screen.durationSec)
                            delay(16L)
                        }
                    }
                }

                val mm = elapsedSec / 60L
                val ss = elapsedSec % 60L
                val status = when (activeCall.state) {
                    Call.STATE_RINGING -> "Incoming · ${activeCall.simLabel}"
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling via ${activeCall.simLabel}"
                    Call.STATE_HOLDING -> "On hold"
                    else -> activeCall.simLabel
                }

                SharedLayoutRenderer(
                    screen = screen,
                    timeSec = animTime,
                    darkTheme = config.darkTheme,
                    lowPerformanceMode = config.lowPerformanceMode,
                    callerName = activeCall.displayName,
                    phoneNumber = activeCall.number,
                    statusText = status,
                    durationText = "%02d:%02d".format(mm, ss),
                    isMuted = activeCall.isMuted,
                    isSpeakerOn = activeCall.isSpeakerOn,
                    onElementAction = { id ->
                        when (id) {
                            "accept_btn" -> CallStateRepository.answer()
                            "decline_btn" -> CallStateRepository.reject()
                            "end_btn" -> CallStateRepository.disconnect()
                            "mute_btn" -> CallStateRepository.toggleMute()
                            "speaker_btn" -> CallStateRepository.toggleSpeaker()
                            "hold_btn" -> CallStateRepository.toggleHold()
                        }
                    }
                )
            }
        }
    }
}

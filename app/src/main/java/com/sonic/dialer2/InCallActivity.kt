package com.sonic.dialer2

import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.telecom.CallStateRepository
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.Dialer2Theme
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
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
            var showDtmfSheet by remember { mutableStateOf(false) }
            var dtmfEntered by remember { mutableStateOf("") }
            var swipeAccum by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(call) {
                if (call == null) finish()
            }

            LaunchedEffect(call?.state, call?.connectTimeMillis) {
                while (call?.state == Call.STATE_ACTIVE) {
                    val start = call?.connectTimeMillis ?: 0L
                    elapsedSec = if (start > 0L) (System.currentTimeMillis() - start) / 1000L else elapsedSec + 1L
                    delay(1000L)
                }
            }

            val isLow = config.lowPerformanceMode || config.performanceProfile == PerformanceProfile.LOW_RAM

            Dialer2Theme(darkTheme = config.darkTheme, palette = config.palette) {
                val activeCall = call ?: return@Dialer2Theme
                val screenType = when (activeCall.state) {
                    Call.STATE_RINGING -> ScreenType.INCOMING
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> ScreenType.OUTGOING
                    else -> ScreenType.ONGOING
                }
                val screen = config.screens[screenType] ?: return@Dialer2Theme
                var animTime by remember(screenType, isLow, config.reducedMotion) {
                    mutableFloatStateOf(if (isLow || config.reducedMotion) screen.durationSec else 0f)
                }

                LaunchedEffect(screenType, isLow, config.reducedMotion, screen.durationSec) {
                    if (isLow || config.reducedMotion) {
                        animTime = screen.durationSec
                    } else {
                        val hasLoop = screen.elements.any { it.animation.repeatCount < 0 }
                        val startNanos = System.nanoTime()
                        while (hasLoop || animTime < screen.durationSec) {
                            animTime = (System.nanoTime() - startNanos) / 1_000_000_000f
                            delay(24L)
                        }
                    }
                }

                val hh = elapsedSec / 3600L
                val mm = (elapsedSec % 3600L) / 60L
                val ss = elapsedSec % 60L
                val timerFormatted = if (hh > 0L) "%02d:%02d:%02d".format(hh, mm, ss) else "%02d:%02d".format(mm, ss)
                val status = when (activeCall.state) {
                    Call.STATE_RINGING -> "Incoming call"
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
                    Call.STATE_HOLDING -> "On hold"
                    else -> "Connected"
                }

                Box(Modifier.fillMaxSize()) {
                    SharedLayoutRenderer(
                        screen = screen,
                        timeSec = animTime,
                        darkTheme = config.darkTheme,
                        lowPerformanceMode = isLow,
                        performanceProfile = config.performanceProfile,
                        reducedMotion = config.reducedMotion,
                        assetManager = app.assetManager,
                        globalFontFamilyId = config.globalFontFamilyId,
                        callerName = activeCall.displayName,
                        phoneNumber = activeCall.number,
                        statusText = status,
                        simBadgeText = activeCall.simLabel,
                        durationText = timerFormatted,
                        isMuted = activeCall.isMuted,
                        isSpeakerOn = activeCall.isSpeakerOn,
                        isBluetoothOn = activeCall.isBluetoothOn,
                        isHeld = activeCall.state == Call.STATE_HOLDING,
                        onElementAction = { id ->
                            app.soundHaptic.triggerHaptic(config.soundHaptic)
                            when (id) {
                                "accept_btn" -> CallStateRepository.answer()
                                "decline_btn" -> CallStateRepository.reject()
                                "end_btn" -> CallStateRepository.disconnect()
                                "mute_btn" -> CallStateRepository.toggleMute()
                                "speaker_btn" -> CallStateRepository.toggleSpeaker()
                                "hold_btn" -> CallStateRepository.toggleHold()
                                "bt_btn" -> CallStateRepository.toggleBluetooth()
                                "swap_btn" -> CallStateRepository.swapCalls()
                                "keypad_btn" -> showDtmfSheet = true
                            }
                        }
                    )

                    // Swipe-to-answer / Swipe-to-decline pill bar on incoming call
                    if (activeCall.state == Call.STATE_RINGING) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp, start = 48.dp, end = 48.dp)
                                .fillMaxWidth()
                                .liquidGlassSurface(999.dp, config.darkTheme, isLow, config.performanceProfile)
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            when {
                                                swipeAccum > 140f -> CallStateRepository.answer()
                                                swipeAccum < -140f -> CallStateRepository.reject()
                                            }
                                            swipeAccum = 0f
                                        },
                                        onDragCancel = { swipeAccum = 0f },
                                        onHorizontalDrag = { change, dx ->
                                            change.consume()
                                            swipeAccum += dx
                                        }
                                    )
                                }
                                .padding(vertical = 10.dp, horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("← Decline", color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text("Swipe", color = Color.LightGray, fontSize = 11.sp)
                                Text("Answer →", color = Color(0xFF4ADE80), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Real in-call DTMF keypad modal
                if (showDtmfSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showDtmfSheet = false },
                        containerColor = Color(0xFF0D1420)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(dtmfEntered.ifEmpty { "In-call Keypad" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#"))
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    row.forEach { d ->
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x22FFFFFF))
                                                .let { m ->
                                                    m
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Button(
                                                onClick = {
                                                    dtmfEntered += d
                                                    CallStateRepository.playDtmf(d.first())
                                                    CallStateRepository.stopDtmf()
                                                },
                                                shape = CircleShape,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Text(d, fontSize = 20.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            Button(onClick = { showDtmfSheet = false }, shape = RoundedCornerShape(14.dp)) {
                                Text("Close")
                            }
                        }
                    }
                }
            }
        }
    }
}

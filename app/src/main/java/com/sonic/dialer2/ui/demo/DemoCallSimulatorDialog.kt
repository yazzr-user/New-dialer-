package com.sonic.dialer2.ui.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sonic.dialer2.data.AssetManager
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.island.DynamicIslandPill
import com.sonic.dialer2.island.IslandCallPhase
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import kotlinx.coroutines.delay

/**
 * Full interactive DEMO CALL SIMULATOR.
 * Renders the EXACT same SharedLayoutRenderer and DynamicIslandPill as live Telecom calls.
 * Clearly labeled DEMO MODE — never places real telephone calls.
 */
@Composable
fun DemoCallSimulatorDialog(
    config: DialerLayoutConfig,
    assetManager: AssetManager,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(AppPresentationMode.DYNAMIC_ISLAND) }
    var screenType by remember { mutableStateOf(ScreenType.INCOMING) }
    var callerName by remember { mutableStateOf("Aarav Sharma") }
    var phoneNumber by remember { mutableStateOf("+91 98765 43210") }
    var simLabel by remember { mutableStateOf("SIM 1 · Demo") }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(false) }
    var islandExpanded by remember { mutableStateOf(true) }
    var islandVisible by remember { mutableStateOf(true) }
    var statusOverride by remember { mutableStateOf<String?>(null) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var animTime by remember { mutableFloatStateOf(0f) }

    val screen = config.screens[screenType] ?: config.screens.values.first()
    val isLow = config.lowPerformanceMode || config.performanceProfile == PerformanceProfile.LOW_RAM

    LaunchedEffect(screenType, isLow, config.reducedMotion) {
        animTime = 0f
        if (!isLow && !config.reducedMotion) {
            val start = System.nanoTime()
            while (animTime < screen.durationSec.coerceAtLeast(1.8f)) {
                animTime = (System.nanoTime() - start) / 1_000_000_000f
                delay(24L)
            }
        } else {
            animTime = screen.durationSec
        }
    }

    LaunchedEffect(screenType) {
        if (screenType == ScreenType.ONGOING) {
            elapsedSec = 0L
            while (true) {
                delay(1000L)
                elapsedSec++
            }
        }
    }

    val hh = elapsedSec / 3600L
    val mm = (elapsedSec % 3600L) / 60L
    val ss = elapsedSec % 60L
    val timerText = if (hh > 0L) "%02d:%02d:%02d".format(hh, mm, ss) else "%02d:%02d".format(mm, ss)

    val phase = when (screenType) {
        ScreenType.INCOMING -> IslandCallPhase.INCOMING
        ScreenType.OUTGOING -> IslandCallPhase.OUTGOING
        else -> IslandCallPhase.ONGOING
    }
    val statusText = statusOverride ?: when (screenType) {
        ScreenType.INCOMING -> "Incoming call"
        ScreenType.OUTGOING -> "Calling..."
        ScreenType.ONGOING -> "Connected"
        ScreenType.DIALPAD -> "Ready"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF02050A))
        ) {
            // Clear Demo Mode Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF2B1C06))
                    .border(1.dp, Color(0x66F59E0B))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("DEMO MODE — NO REAL CALL", color = Color(0xFFFCD34D), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Uses live call layout & Dynamic Island renderer", color = Color(0xFFE5E7EB), fontSize = 10.sp)
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Exit Demo", color = Color.White, fontSize = 11.sp)
                }
            }

            // Live Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF050A14))
            ) {
                when (mode) {
                    AppPresentationMode.FULL_SCREEN -> {
                        SharedLayoutRenderer(
                            screen = screen,
                            timeSec = animTime,
                            darkTheme = config.darkTheme,
                            lowPerformanceMode = isLow,
                            performanceProfile = config.performanceProfile,
                            reducedMotion = config.reducedMotion,
                            assetManager = assetManager,
                            globalFontFamilyId = config.globalFontFamilyId,
                            callerName = callerName,
                            phoneNumber = phoneNumber,
                            statusText = statusText,
                            simBadgeText = simLabel,
                            durationText = timerText,
                            isMuted = isMuted,
                            isSpeakerOn = isSpeakerOn,
                            onElementAction = { id ->
                                when (id) {
                                    "accept_btn" -> {
                                        statusOverride = null
                                        screenType = ScreenType.ONGOING
                                    }
                                    "decline_btn", "end_btn" -> {
                                        statusOverride = "Simulated call ended"
                                    }
                                    "mute_btn" -> isMuted = !isMuted
                                    "speaker_btn" -> isSpeakerOn = !isSpeakerOn
                                }
                            }
                        )
                    }
                    AppPresentationMode.DYNAMIC_ISLAND -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Text(
                                text = "Simulated active game / app background\nTap Island to expand or collapse",
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            if (islandVisible) {
                                DynamicIslandPill(
                                    config = config.dynamicIsland,
                                    callerName = callerName,
                                    phoneNumber = phoneNumber,
                                    statusText = statusText,
                                    simBadgeText = simLabel,
                                    durationText = timerText,
                                    phase = phase,
                                    expanded = islandExpanded,
                                    isMuted = isMuted,
                                    isSpeakerOn = isSpeakerOn,
                                    reducedMotion = config.reducedMotion || isLow,
                                    onToggleExpanded = { islandExpanded = !islandExpanded },
                                    onAnswer = {
                                        statusOverride = null
                                        screenType = ScreenType.ONGOING
                                    },
                                    onDecline = { statusOverride = "Simulated call declined" },
                                    onEnd = { statusOverride = "Simulated call ended" },
                                    onToggleMute = { isMuted = !isMuted },
                                    onToggleSpeaker = { isSpeakerOn = !isSpeakerOn },
                                    onDismissPopup = { islandVisible = false }
                                )
                            } else {
                                Button(
                                    onClick = { islandVisible = true },
                                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                                ) {
                                    Text("Show Hidden Island (Call still active!)", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    AppPresentationMode.NOTIFICATION_ONLY, AppPresentationMode.ANDROID_DEFAULT -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF101827))
                                .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(18.dp))
                                .padding(14.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(callerName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("$statusText · $phoneNumber · $simLabel", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Decline",
                                        color = Color(0xFFF87171),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable { statusOverride = "Simulated decline" }.padding(6.dp)
                                    )
                                    Text(
                                        "Answer",
                                        color = Color(0xFF4ADE80),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable {
                                            statusOverride = null
                                            screenType = ScreenType.ONGOING
                                        }.padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Demo Controls Drawer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A111D))
                    .border(1.dp, Color(0x22FFFFFF))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AppPresentationMode.DYNAMIC_ISLAND to "Island",
                        AppPresentationMode.FULL_SCREEN to "Full Screen",
                        AppPresentationMode.NOTIFICATION_ONLY to "Banner"
                    ).forEach { (m, label) ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m; islandVisible = true },
                            label = { Text(label, fontSize = 10.5.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ScreenType.INCOMING to "Incoming",
                        ScreenType.OUTGOING to "Outgoing",
                        ScreenType.ONGOING to "Ongoing"
                    ).forEach { (st, label) ->
                        FilterChip(
                            selected = screenType == st,
                            onClick = { statusOverride = null; screenType = st },
                            label = { Text(label, fontSize = 10.5.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = callerName,
                        onValueChange = { callerName = it },
                        label = { Text("Caller name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

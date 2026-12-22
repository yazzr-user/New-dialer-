package com.sonic.dialer2.ui.editor

import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.gaming.GamingIncomingAction
import com.sonic.dialer2.gaming.GamingModeManager
import com.sonic.dialer2.gaming.InstalledLauncherApp

@Composable
fun GamingModePanel(
    gamingMode: GamingModeManager,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val cfg by gamingMode.config.collectAsState()
    var appFilter by remember { mutableStateOf("") }
    var showOnlyLikelyGames by remember { mutableStateOf(false) }
    var statusRefreshKey by remember { mutableStateOf(0) }

    val status = remember(cfg, statusRefreshKey) { gamingMode.evaluateRuntimeStatus() }
    val installedApps = remember(statusRefreshKey) { gamingMode.queryLaunchableApps() }
    val enabledPackages = remember(cfg.configuredGames) {
        cfg.configuredGames.associateBy { it.packageName }
    }

    val filteredApps = remember(installedApps, appFilter, showOnlyLikelyGames) {
        installedApps.filter { app ->
            (!showOnlyLikelyGames || app.likelyGame) &&
                (appFilter.isBlank() ||
                    app.label.contains(appFilter, ignoreCase = true) ||
                    app.packageName.contains(appFilter, ignoreCase = true))
        }.take(40)
    }

    val ringerLabel = when (status.systemRingerMode) {
        AudioManager.RINGER_MODE_SILENT -> "Silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
        else -> "Normal"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Gaming Mode Call Controls", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(
            "Suppresses full-screen incoming interruptions during games, keeps the game in foreground on Answer, provides live Speaker/Mute/End controls in the shade, and strictly respects Android Silent Mode ($ringerLabel).",
            color = Color.LightGray,
            fontSize = 11.sp
        )

        // Runtime Status Summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (status.isGamingActive) Color(0xFF102B22) else Color(0xFF0E1624))
                .border(1.dp, if (status.isGamingActive) Color(0xFF4ADE80) else Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (status.isGamingActive) "Active · Gaming call rules engaged" else "Standby · Normal call screen",
                color = if (status.isGamingActive) Color(0xFF4ADE80) else Color(0xFF93C5FD),
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
            Text(status.reason, color = Color.LightGray, fontSize = 11.sp)
            Text(
                "Usage Access: ${if (status.usageAccessGranted) "Granted" else "Not granted"} · System Ringer: $ringerLabel",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (!status.usageAccessGranted) {
                    Button(onClick = {
                        runCatching { context.startActivity(gamingMode.buildUsageAccessSettingsIntent()) }
                            .onFailure { onShowMessage("Unable to open Usage Access settings.") }
                    }) { Text("Grant Usage Access", fontSize = 11.sp) }
                }
                OutlinedButton(onClick = { statusRefreshKey++ }) {
                    Text("Refresh", fontSize = 11.sp)
                }
            }
        }

        // Core Toggles
        ToggleRow("Enable Gaming Mode", cfg.masterEnabled) {
            gamingMode.setMasterEnabled(it)
            statusRefreshKey++
        }
        ToggleRow("Manual Override (force active)", cfg.manualOverrideActive) {
            gamingMode.setManualOverride(it)
            statusRefreshKey++
        }
        ToggleRow("No full-screen on incoming", cfg.suppressFullScreenGloballyInGaming) {
            gamingMode.saveConfig(cfg.copy(suppressFullScreenGloballyInGaming = it))
        }
        ToggleRow("Keep game foreground on Answer", cfg.keepGameInForegroundOnAnswer) {
            gamingMode.saveConfig(cfg.copy(keepGameInForegroundOnAnswer = it))
        }
        ToggleRow("Keep call in shade if banner dismissed", cfg.keepCallAliveOnHeadsUpDismiss) {
            gamingMode.saveConfig(cfg.copy(keepCallAliveOnHeadsUpDismiss = it))
        }
        ToggleRow("Respect Android Silent/Vibrate mode", cfg.respectSystemSilentMode) {
            gamingMode.saveConfig(cfg.copy(respectSystemSilentMode = it))
        }

        // Configured Rules
        if (cfg.configuredGames.isNotEmpty()) {
            Text("Configured Games (${cfg.configuredGames.count { it.enabled }} enabled)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            cfg.configuredGames.forEach { rule ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1624))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.displayLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(rule.packageName, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { gamingMode.updateGameRule(rule.copy(enabled = it)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GamingIncomingAction.entries.forEach { act ->
                            val label = when (act) {
                                GamingIncomingAction.HEADS_UP_ONLY -> "Heads-up"
                                GamingIncomingAction.AUTO_SILENCE_HEADS_UP -> "Quiet"
                                GamingIncomingAction.ALLOW_FULLSCREEN -> "Full"
                            }
                            FilterChip(
                                selected = rule.incomingAction == act,
                                onClick = { gamingMode.updateGameRule(rule.copy(incomingAction = act)) },
                                label = { Text(label, fontSize = 10.sp) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "Remove",
                            color = Color(0xFFF87171),
                            fontSize = 10.sp,
                            modifier = Modifier.clickable { gamingMode.removeGameRule(rule.packageName) }.padding(4.dp)
                        )
                    }
                }
            }
        }

        // Legal Launcher App Picker
        Text("Pick Installed Apps & Games (${installedApps.size})", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        OutlinedTextField(
            value = appFilter,
            onValueChange = { appFilter = it },
            label = { Text("Filter apps by name or package") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showOnlyLikelyGames,
                onClick = { showOnlyLikelyGames = false },
                label = { Text("All apps", fontSize = 10.sp) }
            )
            FilterChip(
                selected = showOnlyLikelyGames,
                onClick = { showOnlyLikelyGames = true },
                label = { Text("Game category", fontSize = 10.sp) }
            )
        }
        filteredApps.forEach { app: InstalledLauncherApp ->
            val existing = enabledPackages[app.packageName]
            val isSelected = existing?.enabled == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) Color(0xFF14243B) else Color(0xFF0A111D))
                    .clickable { gamingMode.toggleGameRule(app) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { gamingMode.toggleGameRule(app) }
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (app.likelyGame) "${app.label} · Game" else app.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(app.packageName, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

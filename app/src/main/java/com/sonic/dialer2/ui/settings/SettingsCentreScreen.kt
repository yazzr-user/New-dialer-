package com.sonic.dialer2.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.LocalCatalogue
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.permissions.PermissionRegistry
import com.sonic.dialer2.permissions.PermissionSection
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.ui.editor.ProjectUpdatePanel
import com.sonic.dialer2.ui.theme.liquidGlassSurface

/**
 * Dedicated Settings tab unifying:
 *   1. Default Configuration Centre (SIM, Presentation, AMOLED, Performance, Reset)
 *   2. Permission Centre (Basic, Advanced, Special Access, live honest status)
 *   3. Block List & Privacy Controls
 *   4. Demo Call Simulator & Offline Local Catalogue
 *   5. Project ZIP & APK In-Place Update Manager
 */
@Composable
fun SettingsCentreScreen(
    config: DialerLayoutConfig,
    isDefaultDialer: Boolean,
    onRequestDefaultDialer: () -> Unit,
    onSaveConfig: (DialerLayoutConfig) -> Unit,
    onResetDefault: () -> Unit,
    onLaunchDemo: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as DialerApplication
    val simPolicy by app.simRouter.policy.collectAsState()
    val blockedNumbers by app.blockList.blockedNumbers.collectAsState()
    val blockUnknown by app.blockList.blockUnknown.collectAsState()
    val gamingCfg by app.gamingMode.config.collectAsState()

    var section by remember { mutableStateOf("Defaults") }
    var permTick by remember { mutableIntStateOf(0) }
    var newBlockInput by remember { mutableStateOf("") }

    val singlePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permTick++
        onShowMessage(if (granted) "Permission granted." else "Permission denied. You can enable it later in App Info.")
    }

    val permissions = remember(permTick, isDefaultDialer) { PermissionRegistry.inspectAll(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "Settings Centre",
            color = if (config.darkTheme) Color.White else Color(0xFF0F172A),
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Defaults", "Permissions", "Blocklist", "Demo & Packs", "Updates")) { tab ->
                FilterChip(
                    selected = section == tab,
                    onClick = { section = tab },
                    label = { Text(tab, fontSize = 11.sp) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (section) {
                "Defaults" -> {
                    item {
                        SectionCard("Default Phone & SIM Routing", config) {
                            Text(
                                text = if (isDefaultDialer) "Dialer 2.0 holds the Default Phone role." else "Set as Default Phone to handle custom incoming/ongoing screens & Dynamic Island.",
                                color = if (isDefaultDialer) Color(0xFF4ADE80) else Color(0xFFFCD34D),
                                fontSize = 11.sp
                            )
                            if (!isDefaultDialer) {
                                Button(onClick = onRequestDefaultDialer) { Text("Set Default Phone App", fontSize = 11.sp) }
                            }
                            Text("Outgoing SIM Policy (never silently falls back)", color = Color.LightGray, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SimPolicy.entries.forEach { sp ->
                                    FilterChip(
                                        selected = simPolicy == sp,
                                        onClick = { app.simRouter.setPolicy(sp) },
                                        label = { Text(sp.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SectionCard("Default Call Presentation", config) {
                            Text("Default for Games:", color = Color.LightGray, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppPresentationMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = gamingCfg.defaultGameMode == m,
                                        onClick = { app.gamingMode.saveConfig(gamingCfg.copy(defaultGameMode = m)) },
                                        label = { Text(m.name.substringBefore("_").lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                                    )
                                }
                            }
                            Text("Default for Normal Apps:", color = Color.LightGray, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppPresentationMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = gamingCfg.defaultNormalAppMode == m,
                                        onClick = { app.gamingMode.saveConfig(gamingCfg.copy(defaultNormalAppMode = m)) },
                                        label = { Text(m.name.substringBefore("_").lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SectionCard("Display, AMOLED & Performance (4 GB RAM)", config) {
                            SettingSwitch("AMOLED Pure Black", config.amoledMode) {
                                onSaveConfig(config.copy(amoledMode = it, darkTheme = if (it) true else config.darkTheme))
                            }
                            SettingSwitch("Dark Theme", config.darkTheme) { onSaveConfig(config.copy(darkTheme = it)) }
                            SettingSwitch("One-Handed Dialpad", config.oneHandedMode) { onSaveConfig(config.copy(oneHandedMode = it)) }
                            SettingSwitch("Large Text Mode", config.largeTextMode) { onSaveConfig(config.copy(largeTextMode = it)) }
                            SettingSwitch("High Contrast Mode", config.highContrastMode) { onSaveConfig(config.copy(highContrastMode = it)) }
                            SettingSwitch("Clear number after call", config.autoClearAfterCall) { onSaveConfig(config.copy(autoClearAfterCall = it)) }
                            SettingSwitch("Reduced Motion", config.reducedMotion) { onSaveConfig(config.copy(reducedMotion = it)) }
                            SettingSwitch("Low Performance Mode", config.lowPerformanceMode) { onSaveConfig(config.copy(lowPerformanceMode = it)) }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(PerformanceProfile.entries) { pp ->
                                    FilterChip(
                                        selected = config.performanceProfile == pp,
                                        onClick = { onSaveConfig(config.copy(performanceProfile = pp)) },
                                        label = { Text(pp.name.replace("_", " "), fontSize = 10.sp) }
                                    )
                                }
                            }
                            OutlinedButton(onClick = onResetDefault) {
                                Text("Restore All Factory Defaults", color = Color(0xFFF87171), fontSize = 11.sp)
                            }
                        }
                    }
                }

                "Permissions" -> {
                    val grantedCount = permissions.count { it.supported && it.granted }
                    val supportedCount = permissions.count { it.supported }
                    item {
                        SectionCard("Permission Dashboard ($grantedCount / $supportedCount granted)", config) {
                            Text(
                                "Permissions are requested only when you tap Grant below — never silently all at once. Unsupported Android 13 privileges are shown honestly.",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.5.sp
                            )
                            OutlinedButton(onClick = { permTick++ }) { Text("Recheck Live Status", fontSize = 11.sp) }
                        }
                    }
                    PermissionSection.entries.forEach { sec ->
                        val itemsInSec = permissions.filter { it.section == sec }
                        item {
                            Text(sec.label, color = Color(0xFF93C5FD), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        items(itemsInSec, key = { it.id }) { item ->
                            val badgeColor = when {
                                !item.supported -> Color(0xFF94A3B8)
                                item.granted -> Color(0xFF4ADE80)
                                item.optional -> Color(0xFFFCD34D)
                                else -> Color(0xFFF87171)
                            }
                            val statusText = when {
                                !item.supported -> "Unsupported"
                                item.granted -> "Granted"
                                item.optional -> "Optional"
                                else -> "Required"
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0E1624))
                                    .border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(statusText, color = badgeColor, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                }
                                Text("Used by: ${item.featureUsedBy} · ${item.minApiNote}", color = Color(0xFF93C5FD), fontSize = 10.sp)
                                Text(item.reason, color = Color.LightGray, fontSize = 10.5.sp)
                                if (item.troubleTip.isNotBlank() && !item.granted && item.supported) {
                                    Text(item.troubleTip, color = Color(0xFF94A3B8), fontSize = 9.5.sp)
                                }
                                if (item.supported && !item.granted) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        if (item.runtimePermission != null) {
                                            Button(onClick = { singlePermLauncher.launch(item.runtimePermission) }) {
                                                Text("Request", fontSize = 10.sp)
                                            }
                                        }
                                        item.settingsIntent?.let { intent ->
                                            OutlinedButton(onClick = {
                                                runCatching { context.startActivity(intent) }
                                                    .onFailure { onShowMessage("Could not open settings screen.") }
                                            }) { Text("Open Settings", fontSize = 10.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Blocklist" -> {
                    item {
                        SectionCard("Offline Call Block List & Privacy", config) {
                            SettingSwitch("Block unknown / empty numbers", blockUnknown) { app.blockList.setBlockUnknown(it) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newBlockInput,
                                    onValueChange = { newBlockInput = it },
                                    label = { Text("Phone number to block") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    if (newBlockInput.isNotBlank()) {
                                        app.blockList.addBlocked(newBlockInput)
                                        newBlockInput = ""
                                        onShowMessage("Added to local block list.")
                                    }
                                }) { Text("Block", fontSize = 11.sp) }
                            }
                            if (blockedNumbers.isEmpty()) {
                                Text("No blocked numbers yet.", color = Color.Gray, fontSize = 11.sp)
                            } else {
                                blockedNumbers.forEach { num ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(num, color = Color.White, fontSize = 12.sp)
                                        Text(
                                            "Remove",
                                            color = Color(0xFFF87171),
                                            fontSize = 11.sp,
                                            modifier = Modifier.clickable { app.blockList.removeBlocked(num) }.padding(4.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "Privacy: Contacts, call logs, and block lists stay strictly on device. Nothing is uploaded.",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                "Demo & Packs" -> {
                    item {
                        SectionCard("Interactive Demo Call Simulator", config) {
                            Text("Test Full Screen, Dynamic Island, or Notification banner without placing any real call.", color = Color.LightGray, fontSize = 11.sp)
                            Button(onClick = onLaunchDemo) { Text("Launch Demo Call Simulator", fontSize = 11.5.sp) }
                        }
                    }
                    item {
                        SectionCard("Offline Theme & Island Catalogue", config) {
                            Text(
                                "Local versioned catalogue — works 100% offline. Remote online marketplace backend is not configured (no broken URLs).",
                                color = Color(0xFFFCD34D),
                                fontSize = 10.sp
                            )
                        }
                    }
                    items(LocalCatalogue.packs, key = { it.id }) { pack ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(14.dp, config.darkTheme, config.lowPerformanceMode)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(pack.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${pack.kind.label} · ${pack.sizeKb} KB", color = Color(0xFF93C5FD), fontSize = 10.sp)
                            }
                            Text(pack.description, color = Color.LightGray, fontSize = 11.sp)
                            Button(onClick = {
                                onSaveConfig(pack.applyToConfig(config))
                                onShowMessage("Applied ${pack.name}")
                            }) { Text("Apply Pack", fontSize = 11.sp) }
                        }
                    }
                }

                "Updates" -> {
                    item {
                        ProjectUpdatePanel(projectWorkspace = app.projectWorkspace, onShowMessage = onShowMessage)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SectionCard(title: String, config: DialerLayoutConfig, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(16.dp, config.darkTheme, config.lowPerformanceMode)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = if (config.darkTheme) Color.White else Color(0xFF0F172A), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        content()
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

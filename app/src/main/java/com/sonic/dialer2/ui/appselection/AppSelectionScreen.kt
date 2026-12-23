package com.sonic.dialer2.ui.appselection

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.gaming.GamingModeManager
import com.sonic.dialer2.gaming.InstalledLauncherApp
import com.sonic.dialer2.ui.theme.liquidGlassSurface

private fun modeShortLabel(mode: AppPresentationMode): String = when (mode) {
    AppPresentationMode.DYNAMIC_ISLAND -> "Island"
    AppPresentationMode.FULL_SCREEN -> "Full"
    AppPresentationMode.NOTIFICATION_ONLY -> "Notify"
    AppPresentationMode.ANDROID_DEFAULT -> "Default"
}

private fun modeColor(mode: AppPresentationMode): Color = when (mode) {
    AppPresentationMode.DYNAMIC_ISLAND -> Color(0xFF38BDF8)
    AppPresentationMode.FULL_SCREEN -> Color(0xFF4ADE80)
    AppPresentationMode.NOTIFICATION_ONLY -> Color(0xFFFCD34D)
    AppPresentationMode.ANDROID_DEFAULT -> Color(0xFF94A3B8)
}

private fun drawableToSafeBitmap(drawable: Drawable, sizePx: Int = 72): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bmp
}

/**
 * Dedicated App Selection Centre tab:
 *   - Discovers installed launchable apps via legal <queries> manifest intent
 *   - Displays app icons, names, game vs normal categories, and live rule status
 *   - Supports all 4 modes: Dynamic Island, Full Screen, Notification Only, Android Default
 *   - Supports search, multi-select bulk assignment, manual override, and Usage/Overlay status
 */
@Composable
fun AppSelectionScreen(
    gamingMode: GamingModeManager,
    darkTheme: Boolean,
    lowPerformanceMode: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val cfg by gamingMode.config.collectAsState()
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") } // All / Games / Normal / Custom
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val status = remember(cfg, refreshTick) { gamingMode.evaluateRuntimeStatus() }
    val overlayGranted = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val apps = remember(refreshTick) { gamingMode.queryLaunchableApps() }
    val rulesByPkg = remember(cfg.configuredGames) { cfg.configuredGames.associateBy { it.packageName } }

    val filtered = remember(apps, query, categoryFilter, rulesByPkg) {
        apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesCat = when (categoryFilter) {
                "Games" -> app.likelyGame
                "Normal" -> !app.likelyGame
                "Custom" -> rulesByPkg.containsKey(app.packageName)
                else -> true
            }
            matchesQuery && matchesCat
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("App Selection Centre", color = if (darkTheme) Color.White else Color(0xFF0F172A), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Games default to Dynamic Island · Normal apps to Full Screen", color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            OutlinedButton(onClick = { refreshTick++ }) { Text("Refresh", fontSize = 11.sp) }
        }

        // Honest Permission & Runtime Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(16.dp, darkTheme, lowPerformanceMode)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (status.isGamingActive) "Active: ${status.reason}" else "Auto-switch: ${if (status.usageAccessGranted) "Ready" else "Needs Usage Access"}",
                    color = if (status.isGamingActive) Color(0xFF4ADE80) else Color(0xFF93C5FD),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text("Manual", color = Color(0xFF94A3B8), fontSize = 10.sp)
                Spacer(Modifier.width(4.dp))
                Switch(
                    checked = cfg.manualOverrideActive,
                    onCheckedChange = { gamingMode.setManualOverride(it); refreshTick++ }
                )
            }
            Text(
                text = "Overlay Island: ${if (overlayGranted) "Granted (floating pill over games)" else "Not granted (safe heads-up fallback)"}",
                color = if (overlayGranted) Color(0xFF4ADE80) else Color(0xFFFCD34D),
                fontSize = 10.sp
            )
            if (!status.usageAccessGranted || !overlayGranted) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!status.usageAccessGranted) {
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(gamingMode.buildUsageAccessSettingsIntent()) }
                                .onFailure { onShowMessage("Could not open Usage Access settings.") }
                        }) { Text("Grant Usage", fontSize = 10.sp) }
                    }
                    if (!overlayGranted) {
                        OutlinedButton(onClick = {
                            val intent = android.content.Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                                .onFailure { onShowMessage("Could not open Overlay settings.") }
                        }) { Text("Grant Overlay", fontSize = 10.sp) }
                    }
                }
            }
        }

        // Search & Category Filter
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search installed apps (${apps.size})") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("All", "Games", "Normal", "Custom")) { cat ->
                FilterChip(
                    selected = categoryFilter == cat,
                    onClick = { categoryFilter = cat },
                    label = { Text(cat, fontSize = 11.sp) }
                )
            }
        }

        // Bulk Action Bar when multi-selecting
        if (selectedPackages.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF10243E))
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${selectedPackages.size} sel", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                AppPresentationMode.entries.forEach { m ->
                    Text(
                        modeShortLabel(m),
                        color = modeColor(m),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x22FFFFFF))
                            .clickable {
                                val targets = apps.filter { it.packageName in selectedPackages }
                                gamingMode.bulkSetAppMode(targets, m)
                                onShowMessage("Set ${targets.size} apps to ${modeShortLabel(m)}")
                                selectedPackages = emptySet()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // App List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.packageName }) { app: InstalledLauncherApp ->
                val rule = rulesByPkg[app.packageName]
                val activeMode = rule?.presentationMode ?: if (app.likelyGame) cfg.defaultGameMode else cfg.defaultNormalAppMode
                val isSelected = app.packageName in selectedPackages
                val iconBitmap = remember(app.packageName) {
                    runCatching {
                        val d = context.packageManager.getApplicationIcon(app.packageName)
                        drawableToSafeBitmap(d, 72).asImageBitmap()
                    }.getOrNull()
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(14.dp, darkTheme, lowPerformanceMode, accentRim = if (rule != null) modeColor(activeMode).copy(alpha = 0.5f) else null)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                selectedPackages = if (checked) selectedPackages + app.packageName else selectedPackages - app.packageName
                            },
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = app.label,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x22FFFFFF)))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (app.likelyGame) "${app.label} · Game" else app.label,
                                color = if (darkTheme) Color.White else Color(0xFF0F172A),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${modeShortLabel(activeMode)}${if (rule != null) " (custom)" else " (default)"}",
                                color = modeColor(activeMode),
                                fontSize = 10.sp
                            )
                        }
                        if (rule != null) {
                            Text(
                                "Reset",
                                color = Color(0xFFF87171),
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { gamingMode.removeGameRule(app.packageName) }.padding(6.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        AppPresentationMode.entries.forEach { m ->
                            val chosen = activeMode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (chosen) modeColor(m).copy(alpha = 0.22f) else Color(0x14FFFFFF))
                                    .border(1.dp, if (chosen) modeColor(m) else Color(0x18FFFFFF), RoundedCornerShape(8.dp))
                                    .clickable {
                                        gamingMode.setAppPresentationMode(app, m)
                                    }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    modeShortLabel(m),
                                    color = if (chosen) modeColor(m) else Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

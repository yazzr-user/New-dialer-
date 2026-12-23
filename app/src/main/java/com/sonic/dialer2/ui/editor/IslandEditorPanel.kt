package com.sonic.dialer2.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.sonic.dialer2.island.DynamicIslandConfig
import com.sonic.dialer2.island.DynamicIslandPill
import com.sonic.dialer2.island.IslandCallPhase
import com.sonic.dialer2.island.IslandMaterial
import com.sonic.dialer2.island.IslandTextAlign
import kotlin.math.roundToInt

/**
 * Live Dynamic Island Editor rendered inside the unified Customise Centre.
 * Uses the exact same DynamicIslandPill renderer as Demo Call Simulator and Overlay Service.
 */
@Composable
fun IslandEditorPanel(
    config: DynamicIslandConfig,
    onChange: (DynamicIslandConfig) -> Unit
) {
    var previewExpanded by remember { mutableStateOf(true) }
    var previewPhase by remember { mutableStateOf(IslandCallPhase.INCOMING) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Dynamic Island Live Editor", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF04070D))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.TopCenter
        ) {
            DynamicIslandPill(
                config = config,
                callerName = "Maya Patel",
                phoneNumber = "+91 98765 01234",
                statusText = when (previewPhase) {
                    IslandCallPhase.INCOMING -> "Incoming call"
                    IslandCallPhase.OUTGOING -> "Calling..."
                    IslandCallPhase.ONGOING -> "Connected"
                },
                simBadgeText = "SIM 1",
                durationText = "01:24",
                phase = previewPhase,
                expanded = previewExpanded,
                draggable = true,
                onToggleExpanded = { previewExpanded = !previewExpanded },
                onDragOffset = { dx, dy ->
                    onChange(
                        config.copy(
                            offsetXDp = (config.offsetXDp + dx).coerceIn(-60f, 60f),
                            offsetYDp = (config.offsetYDp + dy).coerceIn(0f, 64f)
                        )
                    )
                },
                onAnswer = { previewPhase = IslandCallPhase.ONGOING },
                onDecline = { previewPhase = IslandCallPhase.INCOMING },
                onEnd = { previewPhase = IslandCallPhase.INCOMING }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslandCallPhase.entries.forEach { ph ->
                FilterChip(
                    selected = previewPhase == ph,
                    onClick = { previewPhase = ph },
                    label = { Text(ph.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                )
            }
            Text(
                if (previewExpanded) "Collapse" else "Expand",
                color = Color(0xFF93C5FD),
                fontSize = 10.5.sp,
                modifier = Modifier.align(Alignment.CenterVertically).clickable { previewExpanded = !previewExpanded }.padding(6.dp)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslandMaterial.entries.forEach { mat ->
                FilterChip(
                    selected = config.material == mat,
                    onClick = { onChange(config.copy(material = mat)) },
                    label = { Text(mat.name.lowercase().replace("_", " "), fontSize = 10.sp) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IslandTextAlign.entries.forEach { al ->
                FilterChip(
                    selected = config.textAlign == al,
                    onClick = { onChange(config.copy(textAlign = al)) },
                    label = { Text("Align ${al.name.lowercase()}", fontSize = 10.sp) }
                )
            }
        }

        IslandSlider("Collapsed Width: ${config.widthDp.roundToInt()}dp", config.widthDp, 180f..320f) { onChange(config.copy(widthDp = it)) }
        IslandSlider("Expanded Width: ${config.expandedWidthDp.roundToInt()}dp", config.expandedWidthDp, 240f..360f) { onChange(config.copy(expandedWidthDp = it)) }
        IslandSlider("Corner Radius: ${config.cornerRadiusDp.roundToInt()}dp", config.cornerRadiusDp, 12f..44f) { onChange(config.copy(cornerRadiusDp = it)) }
        IslandSlider("Vertical Offset: ${config.offsetYDp.roundToInt()}dp", config.offsetYDp, 0f..64f) { onChange(config.copy(offsetYDp = it)) }
        IslandSlider("Border Width: ${"%.1f".format(config.borderWidthDp)}dp", config.borderWidthDp, 0f..4f) { onChange(config.copy(borderWidthDp = it)) }
        IslandSlider("Photo Size: ${config.photoSizeDp.roundToInt()}dp", config.photoSizeDp, 24f..48f) { onChange(config.copy(photoSizeDp = it)) }
        IslandSlider("Spacing: ${config.contentSpacingDp.roundToInt()}dp", config.contentSpacingDp, 6f..16f) { onChange(config.copy(contentSpacingDp = it)) }
        IslandSlider("Shadow: ${config.shadowElevationDp.roundToInt()}dp", config.shadowElevationDp, 0f..20f) { onChange(config.copy(shadowElevationDp = it)) }
        IslandSlider("Anim Speed: ${"%.1f".format(config.animationSpeed)}x", config.animationSpeed, 0.5f..2.0f) { onChange(config.copy(animationSpeed = it)) }

        IslandToggle("Enable Dynamic Island", config.enabled) { onChange(config.copy(enabled = it)) }
        IslandToggle("Use Overlay Window when permitted", config.useOverlayWhenPermitted) { onChange(config.copy(useOverlayWhenPermitted = it)) }
        IslandToggle("Show live waveform", config.showWaveform) { onChange(config.copy(showWaveform = it)) }
        IslandToggle("Show SIM badge", config.showSimBadge) { onChange(config.copy(showSimBadge = it)) }
        IslandToggle("Start expanded on incoming", config.startExpandedOnIncoming) { onChange(config.copy(startExpandedOnIncoming = it)) }
    }
}

@Composable
private fun IslandSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, color = Color.LightGray, fontSize = 10.sp)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun IslandToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

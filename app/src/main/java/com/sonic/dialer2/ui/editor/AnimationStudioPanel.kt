package com.sonic.dialer2.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.animation.AnimationCategory
import com.sonic.dialer2.animation.AnimationEvaluator
import com.sonic.dialer2.animation.AnimationLibrary
import com.sonic.dialer2.data.AnimDirection
import com.sonic.dialer2.data.EasingKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.KeyframeSpec
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnimationStudioPanel(
    element: ElementSpec,
    screenDurationSec: Float,
    playhead: Float,
    onPlayheadChange: (Float) -> Unit,
    onUpdateElement: ((ElementSpec) -> ElementSpec) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AnimationCategory?>(null) }
    var previewSample by remember { mutableStateOf("Text") }
    var previewPlaying by remember { mutableStateOf(true) }
    var previewProgress by remember { mutableFloatStateOf(0f) }
    var previewPresetId by remember(element.animation.presetId) { mutableStateOf(element.animation.presetId.ifBlank { "blur_combo" }) }
    var selectedKfId by remember(element.id) { mutableStateOf(element.keyframes.firstOrNull()?.id) }

    val filtered = remember(search, selectedCategory) { AnimationLibrary.search(search, selectedCategory) }
    val activeMeta = AnimationLibrary.find(previewPresetId) ?: AnimationLibrary.allPresets.first()

    LaunchedEffect(previewPlaying, activeMeta.id, element.animation.speed) {
        while (previewPlaying) {
            delay(24L)
            val step = 0.024f * element.animation.speed.coerceIn(0.25f, 3f) / activeMeta.defaultDurationSec.coerceAtLeast(0.35f)
            previewProgress = (previewProgress + step) % 1f
        }
    }

    val previewMotion = AnimationEvaluator.evaluatePreset(
        presetId = activeMeta.id,
        rawProgress = previewProgress,
        intensity = element.animation.intensity,
        direction = element.animation.direction
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Animation Studio · ${element.label}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text("47 offline presets (25 Combo + 22 Effects)", color = Color.LightGray, fontSize = 11.sp)

        // Large Live Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A111D))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = previewMotion.dx
                        translationY = previewMotion.dy
                        scaleX = previewMotion.scaleX
                        scaleY = previewMotion.scaleY
                        rotationZ = previewMotion.rotation
                        alpha = previewMotion.opacity.coerceIn(0.05f, 1f)
                    }
                    .let { m ->
                        if (previewMotion.blurDp > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            m.blur(previewMotion.blurDp.dp)
                        } else m
                    }
                    .drawWithContent {
                        val wipe = previewMotion.wipeProgress.coerceIn(0.02f, 1f)
                        val rev = previewMotion.revealProgress.coerceIn(0.02f, 1f)
                        if (wipe < 0.999f) {
                            clipRect(right = size.width * wipe) { this@drawWithContent.drawContent() }
                        } else if (rev < 0.999f) {
                            val half = size.width * rev * 0.5f
                            clipRect(left = size.width * 0.5f - half, right = size.width * 0.5f + half) {
                                this@drawWithContent.drawContent()
                            }
                        } else drawContent()
                        if (kotlin.math.abs(previewMotion.glitchOffset) > 0.5f) {
                            drawRect(Color(0x44FF0055), Offset(previewMotion.glitchOffset, 0f), Size(size.width, size.height * 0.25f))
                            drawRect(Color(0x4400FFFF), Offset(-previewMotion.glitchOffset, size.height * 0.65f), Size(size.width, size.height * 0.25f))
                        }
                        if (previewMotion.shatterProgress > 0.02f) {
                            for (i in 0 until 8) {
                                val ang = i * (2.0 * PI / 8.0)
                                val sx = size.width * 0.5f + (cos(ang) * 70f * previewMotion.shatterProgress).toFloat()
                                val sy = size.height * 0.5f + (sin(ang) * 50f * previewMotion.shatterProgress).toFloat()
                                drawRect(Color.White.copy(alpha = (1f - previewMotion.shatterProgress).coerceIn(0f, 0.7f)), Offset(sx - 5f, sy - 5f), Size(10f, 8f))
                            }
                        }
                    }
                    .clip(if (previewSample == "Shape") CircleShape else RoundedCornerShape(16.dp))
                    .background(Color(0xFF1E3A5F))
                    .border(
                        width = (1.5f + 2f * previewMotion.neonGlow).dp,
                        color = if (previewMotion.neonGlow > 0.1f) Color(0xFFC084FC) else Color(0x6638BDF8),
                        shape = if (previewSample == "Shape") CircleShape else RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val baseTxt = if (previewSample == "Text") "Aarav Patel" else if (previewSample == "Element") element.label else previewSample
                val chars = (baseTxt.length * previewMotion.typewriterProgress).roundToInt().coerceIn(1, baseTxt.length)
                Text(
                    text = if (previewMotion.typewriterProgress < 0.99f) baseTxt.take(chars) else baseTxt,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
            Text(
                activeMeta.name,
                color = Color(0xFF93C5FD),
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
            )
            Text(
                "${activeMeta.group} · ${activeMeta.defaultDurationSec}s",
                color = Color.LightGray,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            )
        }

        // Preview controls + sample switch
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { previewPlaying = !previewPlaying }) { Text(if (previewPlaying) "Pause" else "Play", fontSize = 11.sp) }
            OutlinedButton(onClick = { previewProgress = 0f; previewPlaying = true }) { Text("Replay", fontSize = 11.sp) }
            Spacer(Modifier.weight(1f))
            listOf("Text", "Shape", "Element").forEach { mode ->
                FilterChip(selected = previewSample == mode, onClick = { previewSample = mode }, label = { Text(mode, fontSize = 10.sp) })
            }
        }

        Text(activeMeta.description, color = Color.LightGray, fontSize = 11.sp)

        // Apply Primary / Stack Combo
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                onUpdateElement { el ->
                    el.copy(
                        animation = el.animation.copy(
                            presetId = activeMeta.id,
                            durationSec = activeMeta.defaultDurationSec,
                            repeatCount = if (activeMeta.defaultLoop) -1 else 0
                        )
                    )
                }
            }) { Text("Apply to ${element.label}", fontSize = 11.sp) }

            val stacked = element.comboPresetIds.contains(activeMeta.id)
            OutlinedButton(onClick = {
                onUpdateElement { el ->
                    val next = if (stacked) el.comboPresetIds - activeMeta.id else (el.comboPresetIds + activeMeta.id).take(3)
                    el.copy(comboPresetIds = next)
                }
            }) { Text(if (stacked) "Remove Combo" else "+ Stack Combo", fontSize = 11.sp) }
        }

        // Search & Category filter
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search 47 animations") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All (${AnimationLibrary.allPresets.size})", fontSize = 10.sp) })
            }
            items(AnimationCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.name.lowercase().replace("_", " "), fontSize = 10.sp) }
                )
            }
        }

        // Preset Cards Horizontal Carousel
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.id }) { preset ->
                val isAssigned = element.animation.presetId == preset.id || element.comboPresetIds.contains(preset.id)
                val isPreviewed = previewPresetId == preset.id
                Column(
                    modifier = Modifier
                        .width(134.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isPreviewed) Color(0xFF172B47) else Color(0xFF0E1624))
                        .border(1.dp, if (isAssigned) Color(0xFF4ADE80) else if (isPreviewed) Color(0xFF38BDF8) else Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                        .clickable {
                            previewPresetId = preset.id
                            previewProgress = 0f
                            previewPlaying = true
                        }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(preset.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    Text("${preset.group} · ${preset.defaultDurationSec}s", color = Color(0xFF93C5FD), fontSize = 10.sp)
                    Text(if (isAssigned) "Active" else "Tap to preview", color = if (isAssigned) Color(0xFF4ADE80) else Color.Gray, fontSize = 10.sp)
                }
            }
        }

        // Timing & Easing Controls
        val a = element.animation
        Text("Duration: ${"%.2f".format(a.durationSec)}s · Delay: ${"%.2f".format(a.delaySec)}s", color = Color.LightGray, fontSize = 11.sp)
        Slider(value = a.durationSec, onValueChange = { d -> onUpdateElement { it.copy(animation = it.animation.copy(durationSec = d)) } }, valueRange = 0.2f..4.0f)
        Slider(value = a.delaySec, onValueChange = { d -> onUpdateElement { it.copy(animation = it.animation.copy(delaySec = d)) } }, valueRange = 0f..2.0f)

        Text("Speed: ${"%.2f".format(a.speed)}x · Intensity: ${(a.intensity * 100).roundToInt()}%", color = Color.LightGray, fontSize = 11.sp)
        Slider(value = a.speed, onValueChange = { s -> onUpdateElement { it.copy(animation = it.animation.copy(speed = s)) } }, valueRange = 0.3f..3.0f)
        Slider(value = a.intensity, onValueChange = { i -> onUpdateElement { it.copy(animation = it.animation.copy(intensity = i)) } }, valueRange = 0.2f..2.0f)

        Text("Direction", color = Color.LightGray, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AnimDirection.entries.forEach { d ->
                FilterChip(selected = a.direction == d, onClick = { onUpdateElement { it.copy(animation = it.animation.copy(direction = d)) } }, label = { Text(d.name, fontSize = 10.sp) })
            }
        }

        Text("Easing Curve", color = Color.LightGray, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EasingKind.entries) { ek ->
                FilterChip(selected = a.easing == ek, onClick = { onUpdateElement { it.copy(animation = it.animation.copy(easing = ek)) } }, label = { Text(ek.name.replace("_", " "), fontSize = 10.sp) })
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Loop forever", color = Color.LightGray, fontSize = 12.sp)
            Switch(checked = a.repeatCount < 0, onCheckedChange = { loop -> onUpdateElement { it.copy(animation = it.animation.copy(repeatCount = if (loop) -1 else 0)) } })
            Text("Reverse", color = Color.LightGray, fontSize = 12.sp)
            Switch(checked = a.reverse, onCheckedChange = { r -> onUpdateElement { it.copy(animation = it.animation.copy(reverse = r)) } })
        }

        // Keyframe Timeline Editor
        Text("Keyframe Timeline (${element.keyframes.size} keys)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = {
                val kf = KeyframeSpec(id = "kf_${System.currentTimeMillis()}", timeSec = playhead, easing = a.easing)
                selectedKfId = kf.id
                onUpdateElement { el -> el.copy(keyframes = (el.keyframes + kf).sortedBy { it.timeSec }) }
            }) { Text("+ Key", fontSize = 11.sp) }

            val selKf = element.keyframes.firstOrNull { it.id == selectedKfId }
            OutlinedButton(enabled = selKf != null, onClick = {
                val src = selKf ?: return@OutlinedButton
                val copy = src.copy(id = "kf_${System.currentTimeMillis()}", timeSec = (src.timeSec + 0.25f).coerceAtMost(screenDurationSec))
                selectedKfId = copy.id
                onUpdateElement { el -> el.copy(keyframes = (el.keyframes + copy).sortedBy { it.timeSec }) }
            }) { Text("Duplicate", fontSize = 11.sp) }

            OutlinedButton(enabled = selKf != null, onClick = {
                val id = selKf?.id ?: return@OutlinedButton
                onUpdateElement { el -> el.copy(keyframes = el.keyframes.filterNot { it.id == id }) }
                selectedKfId = null
            }) { Text("Delete", fontSize = 11.sp) }
        }

        if (element.keyframes.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(element.keyframes.sortedBy { it.timeSec }, key = { it.id }) { kf ->
                    FilterChip(
                        selected = kf.id == selectedKfId,
                        onClick = { selectedKfId = kf.id; onPlayheadChange(kf.timeSec) },
                        label = { Text("${"%.2f".format(kf.timeSec)}s", fontSize = 10.sp) }
                    )
                }
            }
            val kf = element.keyframes.firstOrNull { it.id == selectedKfId }
            if (kf != null) {
                fun patchKf(t: (KeyframeSpec) -> KeyframeSpec) {
                    onUpdateElement { el -> el.copy(keyframes = el.keyframes.map { if (it.id == kf.id) t(it) else it }.sortedBy { it.timeSec }) }
                }
                Text("Time ${"%.2f".format(kf.timeSec)}s · X ${kf.dx.roundToInt()} · Y ${kf.dy.roundToInt()}", color = Color.LightGray, fontSize = 11.sp)
                Slider(value = kf.timeSec, onValueChange = { patchKf { k -> k.copy(timeSec = it) } }, valueRange = 0f..screenDurationSec)
                Slider(value = kf.dx, onValueChange = { patchKf { k -> k.copy(dx = it) } }, valueRange = -150f..150f)
                Slider(value = kf.dy, onValueChange = { patchKf { k -> k.copy(dy = it) } }, valueRange = -150f..150f)
                Text("Scale ${"%.2f".format(kf.scale)}x · Rotate ${kf.rotation.roundToInt()}° · Opacity ${(kf.opacity * 100).roundToInt()}%", color = Color.LightGray, fontSize = 11.sp)
                Slider(value = kf.scale, onValueChange = { patchKf { k -> k.copy(scale = it) } }, valueRange = 0.2f..2.0f)
                Slider(value = kf.rotation, onValueChange = { patchKf { k -> k.copy(rotation = it) } }, valueRange = -180f..180f)
                Slider(value = kf.opacity, onValueChange = { patchKf { k -> k.copy(opacity = it) } }, valueRange = 0f..1f)
            }
        }
    }
}

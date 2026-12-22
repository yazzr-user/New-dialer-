package com.sonic.dialer2.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.data.GlobalThemePalette
import com.sonic.dialer2.data.GradientKind
import com.sonic.dialer2.ui.theme.parseHexColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun colorToHex(color: Color): String {
    val a = (color.alpha * 255).roundToInt().coerceIn(0, 255)
    val r = (color.red * 255).roundToInt().coerceIn(0, 255)
    val g = (color.green * 255).roundToInt().coerceIn(0, 255)
    val b = (color.blue * 255).roundToInt().coerceIn(0, 255)
    return if (a == 255) "#%02X%02X%02X".format(r, g, b) else "#%02X%02X%02X%02X".format(a, r, g, b)
}

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    val argb = android.graphics.Color.argb(
        (color.alpha * 255).roundToInt(),
        (color.red * 255).roundToInt(),
        (color.green * 255).roundToInt(),
        (color.blue * 255).roundToInt()
    )
    android.graphics.Color.colorToHSV(argb, hsv)
    return hsv
}

@Composable
fun ColourStudioPanel(
    targetLabel: String,
    initialHex: String,
    palette: GlobalThemePalette,
    gradientKind: GradientKind,
    gradientEndHex: String?,
    gradientAngle: Float,
    onApplyHex: (String) -> Unit,
    onApplyGradient: (GradientKind, String?, Float) -> Unit,
    onUpdatePalette: (GlobalThemePalette) -> Unit
) {
    val context = LocalContext.current
    val initialColor = remember(initialHex) { parseHexColor(initialHex, Color(0xFF3898FF)) }
    val initHsv = remember(initialHex) { colorToHsv(initialColor) }

    var hue by remember(initialHex) { mutableFloatStateOf(initHsv[0]) }
    var sat by remember(initialHex) { mutableFloatStateOf(initHsv[1]) }
    var value by remember(initialHex) { mutableFloatStateOf(initHsv[2]) }
    var alpha by remember(initialHex) { mutableFloatStateOf(initialColor.alpha) }
    var hexInput by remember(initialHex) { mutableStateOf(initialHex) }

    val currentColor = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)).copy(alpha = alpha.coerceIn(0f, 1f))
    val currentHex = colorToHex(currentColor)

    fun syncHex(c: Color) {
        hexInput = colorToHex(c)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Colour Studio · $targetLabel", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)

        // Circular Hue Wheel + Preview Swatch
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .pointerInput(Unit) {
                        fun updateHue(offset: Offset) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val ang = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble())).toFloat()
                            hue = (ang + 360f) % 360f
                            syncHex(Color.hsv(hue, sat, value).copy(alpha = alpha))
                        }
                        detectTapGestures { updateHue(it) }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val ang = Math.toDegrees(atan2((change.position.y - cy).toDouble(), (change.position.x - cx).toDouble())).toFloat()
                            hue = (ang + 360f) % 360f
                            syncHex(Color.hsv(hue, sat, value).copy(alpha = alpha))
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(128.dp)) {
                    val radius = size.minDimension / 2f - 10f
                    val segments = 36
                    for (i in 0 until segments) {
                        val a0 = i * (360f / segments)
                        drawArc(
                            color = Color.hsv(a0, 1f, 1f),
                            startAngle = a0,
                            sweepAngle = 360f / segments + 1f,
                            useCenter = false,
                            style = Stroke(width = 20f)
                        )
                    }
                    val rad = hue * PI / 180.0
                    val marker = Offset(center.x + (cos(rad) * radius).toFloat(), center.y + (sin(rad) * radius).toFloat())
                    drawCircle(Color.White, radius = 9f, center = marker)
                    drawCircle(Color.hsv(hue, 1f, 1f), radius = 6f, center = marker)
                    drawCircle(currentColor, radius = radius - 22f)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentColor)
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(10.dp))
                )
                Text(
                    "RGB ${(currentColor.red * 255).roundToInt()}, ${(currentColor.green * 255).roundToInt()}, ${(currentColor.blue * 255).roundToInt()}",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
                Text(
                    "HSV ${hue.roundToInt()}°, ${(sat * 100).roundToInt()}%, ${(value * 100).roundToInt()}%",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("hex", currentHex))
                    }) { Text("Copy", fontSize = 11.sp) }
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                        if (!clip.isNullOrBlank()) {
                            hexInput = clip
                            val parsed = parseHexColor(clip, currentColor)
                            val h = colorToHsv(parsed)
                            hue = h[0]; sat = h[1]; value = h[2]; alpha = parsed.alpha
                        }
                    }) { Text("Paste", fontSize = 11.sp) }
                }
            }
        }

        // Saturation, Brightness & Alpha Sliders
        Text("Saturation ${(sat * 100).roundToInt()}%", color = Color.LightGray, fontSize = 11.sp)
        Slider(value = sat, onValueChange = { sat = it; syncHex(Color.hsv(hue, sat, value).copy(alpha = alpha)) })

        Text("Brightness ${(value * 100).roundToInt()}%", color = Color.LightGray, fontSize = 11.sp)
        Slider(value = value, onValueChange = { value = it; syncHex(Color.hsv(hue, sat, value).copy(alpha = alpha)) })

        Text("Opacity ${(alpha * 100).roundToInt()}%", color = Color.LightGray, fontSize = 11.sp)
        Slider(value = alpha, onValueChange = { alpha = it; syncHex(Color.hsv(hue, sat, value).copy(alpha = alpha)) })

        // HEX Input + Apply + Favourite
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw
                    runCatching {
                        val parsed = Color(android.graphics.Color.parseColor(raw.trim()))
                        val h = colorToHsv(parsed)
                        hue = h[0]; sat = h[1]; value = h[2]; alpha = parsed.alpha
                    }
                },
                label = { Text("HEX") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                onApplyHex(currentHex)
                val nextRecent = (listOf(currentHex) + palette.recentColors.filterNot { it == currentHex }).take(10)
                onUpdatePalette(palette.copy(recentColors = nextRecent))
            }) { Text("Apply") }
            OutlinedButton(onClick = {
                val favs = if (palette.favoriteColors.contains(currentHex)) {
                    palette.favoriteColors.filterNot { it == currentHex }
                } else {
                    (listOf(currentHex) + palette.favoriteColors).take(16)
                }
                onUpdatePalette(palette.copy(favoriteColors = favs))
            }) { Text("★") }
        }

        // Favourites & History Swatches
        Text("Favourites", color = Color.LightGray, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(palette.favoriteColors) { hx ->
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(hx, Color.Gray))
                        .border(1.dp, Color(0x66FFFFFF), CircleShape)
                        .clickable {
                            hexInput = hx
                            val p = parseHexColor(hx, currentColor)
                            val h = colorToHsv(p)
                            hue = h[0]; sat = h[1]; value = h[2]; alpha = p.alpha
                            onApplyHex(hx)
                        }
                )
            }
        }

        Text("Recent", color = Color.LightGray, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(palette.recentColors) { hx ->
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(hx, Color.Gray))
                        .border(1.dp, Color(0x44FFFFFF), CircleShape)
                        .clickable {
                            hexInput = hx
                            val p = parseHexColor(hx, currentColor)
                            val h = colorToHsv(p)
                            hue = h[0]; sat = h[1]; value = h[2]; alpha = p.alpha
                            onApplyHex(hx)
                        }
                )
            }
        }

        // Gradient Controls
        Text("Gradient Fill", color = Color.LightGray, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GradientKind.entries.forEach { gk ->
                FilterChip(
                    selected = gradientKind == gk,
                    onClick = {
                        onApplyGradient(gk, if (gk == GradientKind.NONE) null else (gradientEndHex ?: "#0F62C5"), gradientAngle)
                    },
                    label = { Text(gk.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                )
            }
        }
        if (gradientKind != GradientKind.NONE) {
            Text("Gradient Angle ${gradientAngle.roundToInt()}°", color = Color.LightGray, fontSize = 11.sp)
            Slider(
                value = gradientAngle,
                onValueChange = { onApplyGradient(gradientKind, gradientEndHex ?: currentHex, it) },
                valueRange = 0f..360f
            )
            OutlinedButton(onClick = { onApplyGradient(gradientKind, currentHex, gradientAngle) }) {
                Text("Use current colour as Gradient Stop 2", fontSize = 11.sp)
            }
        }
    }
}

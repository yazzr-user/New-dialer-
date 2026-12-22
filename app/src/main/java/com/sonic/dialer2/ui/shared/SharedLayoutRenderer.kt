package com.sonic.dialer2.ui.shared

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sonic.dialer2.R
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.KeyframeEvaluator
import com.sonic.dialer2.data.ScreenLayoutSpec
import com.sonic.dialer2.data.ShapeKind
import com.sonic.dialer2.data.SurfaceMode
import java.io.File
import kotlin.math.roundToInt

private const val LOGICAL_W = 360f
private const val LOGICAL_H = 800f

private fun parseHex(hex: String, fallback: Color = Color.White): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

@Composable
fun SharedLayoutRenderer(
    screen: ScreenLayoutSpec,
    timeSec: Float,
    darkTheme: Boolean,
    lowPerformanceMode: Boolean,
    modifier: Modifier = Modifier,
    dialedNumber: String = "",
    callerName: String = "",
    phoneNumber: String = "",
    statusText: String = "",
    durationText: String = "00:00",
    photoUri: String? = null,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = false,
    onDialKey: (String) -> Unit = {},
    onDeleteDigit: () -> Unit = {},
    onElementAction: (String) -> Unit = {},
    editorMode: Boolean = false,
    selectedElementId: String? = null,
    onSelectElement: (String) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragElement: (String, Float, Float) -> Unit = { _, _, _ -> }
) {
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(0xFF05080F))) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val unitScale = minOf(maxW / LOGICAL_W, maxH / LOGICAL_H).coerceAtLeast(0.1f)
        val originX = (maxW - LOGICAL_W * unitScale) / 2f
        val originY = (maxH - LOGICAL_H * unitScale) / 2f

        when {
            screen.wallpaperUri == "res://alpine_dusk" -> {
                Image(
                    painter = painterResource(R.drawable.wallpaper_alpine_dusk),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            screen.wallpaperUri == "res://mist_glass" -> {
                Image(
                    painter = painterResource(R.drawable.wallpaper_mist_glass),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            screen.wallpaperUri.startsWith("file://") -> {
                val file = File(Uri.parse(screen.wallpaperUri).path.orEmpty())
                if (file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            screen.wallpaperUri.startsWith("content://") -> {
                AsyncImage(
                    model = Uri.parse(screen.wallpaperUri),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    (if (darkTheme) Color(0xFF04070D) else Color(0xFFF8FAFC))
                        .copy(alpha = screen.scrimAlpha.coerceIn(0f, 0.9f))
                )
        )

        val sorted = screen.elements.filter { it.visible }.sortedBy { it.zIndex }
        sorted.forEach { el ->
            val motion = KeyframeEvaluator.evaluate(el, timeSec, enabled = !lowPerformanceMode)
            val pxX = originX + (el.x + motion.dx) * unitScale
            val pxY = originY + (el.y + motion.dy) * unitScale
            val pxW = (el.width * unitScale).coerceAtLeast(1f)
            val pxH = (el.height * unitScale).coerceAtLeast(1f)

            val dpW = with(density) { pxW.toDp() }
            val dpH = with(density) { pxH.toDp() }
            val dpCorner = with(density) { (el.cornerRadius * unitScale).toDp() }
            val textScale = (unitScale / density.density).coerceIn(0.42f, 1.35f)

            val shape = when (el.shape) {
                ShapeKind.CIRCLE -> CircleShape
                ShapeKind.PILL -> RoundedCornerShape(999.dp)
                ShapeKind.SQUARE -> RoundedCornerShape(0.dp)
                ShapeKind.ROUNDED -> RoundedCornerShape(dpCorner)
            }
            val selected = editorMode && selectedElementId == el.id
            val baseColor = parseHex(el.backgroundHex, Color(0x22FFFFFF))
            val textColor = parseHex(el.textHex, if (darkTheme) Color.White else Color(0xFF0F172A))

            val boxMod = Modifier
                .offset { IntOffset(pxX.roundToInt(), pxY.roundToInt()) }
                .size(dpW, dpH)
                .graphicsLayer {
                    scaleX = motion.scale
                    scaleY = motion.scale
                    rotationZ = el.rotation + motion.rotation
                    alpha = (el.opacity * motion.opacity).coerceIn(if (editorMode) 0.25f else 0f, 1f)
                }
                .clip(shape)
                .let { mod ->
                    if (el.surfaceMode == SurfaceMode.LIQUID_GLASS && !lowPerformanceMode) {
                        mod
                            .background(
                                Brush.linearGradient(listOf(Color(0x38FFFFFF), baseColor, Color(0x1682B4FF))),
                                shape
                            )
                            .border(1.dp, Color(0x55FFFFFF), shape)
                    } else if (baseColor.alpha > 0.01f) {
                        mod.background(baseColor, shape)
                    } else {
                        mod
                    }
                }
                .let { mod ->
                    if (selected) mod.border(2.dp, Color(0xFF38BDF8), shape) else mod
                }
                .let { mod ->
                    if (editorMode) {
                        mod
                            .clickable { onSelectElement(el.id) }
                            .pointerInput(el.id, el.locked, unitScale) {
                                if (!el.locked) {
                                    detectDragGestures(
                                        onDragStart = {
                                            onSelectElement(el.id)
                                            onDragStart()
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            onDragElement(el.id, dragAmount.x / unitScale, dragAmount.y / unitScale)
                                        }
                                    )
                                }
                            }
                    } else if (el.kind == ElementKind.DIAL_KEY || el.kind == ElementKind.BUTTON) {
                        mod.clickable {
                            when (el.kind) {
                                ElementKind.DIAL_KEY -> if (el.dialValue.isNotEmpty()) onDialKey(el.dialValue)
                                ElementKind.BUTTON -> if (el.id == "delete_btn") onDeleteDigit() else onElementAction(el.id)
                                else -> Unit
                            }
                        }
                    } else {
                        mod
                    }
                }

            Box(modifier = boxMod, contentAlignment = Alignment.Center) {
                RenderElementContent(
                    el = el,
                    textColor = textColor,
                    textScale = textScale,
                    dialedNumber = dialedNumber,
                    callerName = callerName,
                    phoneNumber = phoneNumber,
                    statusText = statusText,
                    durationText = durationText,
                    photoUri = photoUri,
                    isMuted = isMuted,
                    isSpeakerOn = isSpeakerOn
                )
            }
        }
    }
}

@Composable
private fun RenderElementContent(
    el: ElementSpec,
    textColor: Color,
    textScale: Float,
    dialedNumber: String,
    callerName: String,
    phoneNumber: String,
    statusText: String,
    durationText: String,
    photoUri: String?,
    isMuted: Boolean,
    isSpeakerOn: Boolean
) {
    when (el.kind) {
        ElementKind.PHOTO -> {
            if (!photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = Uri.parse(photoUri),
                    contentDescription = callerName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Text(
                    text = callerName.split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .take(2)
                        .joinToString("")
                        .ifEmpty { "CL" },
                    color = Color.White,
                    fontSize = (30f * textScale).sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        ElementKind.DISPLAY -> {
            Text(
                text = dialedNumber.ifEmpty { "Enter number" },
                color = if (dialedNumber.isEmpty()) textColor.copy(alpha = 0.45f) else textColor,
                fontSize = ((if (dialedNumber.length > 11) 20f else 28f) * textScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        ElementKind.DIAL_KEY -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    el.text,
                    color = textColor,
                    fontSize = (el.fontSizeSp * textScale).sp,
                    fontWeight = FontWeight.Medium
                )
                if (el.subText.isNotEmpty()) {
                    Text(
                        el.subText,
                        color = textColor.copy(alpha = 0.65f),
                        fontSize = (10f * textScale).sp
                    )
                }
            }
        }
        ElementKind.NAME -> Text(
            text = callerName.ifEmpty { el.text.ifEmpty { "Caller" } },
            color = textColor,
            fontSize = ((if (callerName.length > 20) 20f else el.fontSizeSp) * textScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        ElementKind.NUMBER -> Text(
            text = phoneNumber.ifEmpty { el.text },
            color = textColor.copy(alpha = 0.8f),
            fontSize = (el.fontSizeSp * textScale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        ElementKind.STATUS -> Text(
            text = statusText.ifEmpty { el.text },
            color = textColor.copy(alpha = 0.85f),
            fontSize = (el.fontSizeSp * textScale).sp,
            maxLines = 1
        )
        ElementKind.DURATION -> Text(
            durationText,
            color = textColor,
            fontSize = (el.fontSizeSp * textScale).sp,
            fontWeight = FontWeight.Medium
        )
        ElementKind.BUTTON -> {
            val tint = if ((el.id == "mute_btn" && isMuted) || (el.id == "speaker_btn" && isSpeakerOn)) {
                Color(0xFF38BDF8)
            } else {
                textColor
            }
            val iconRes = when (el.iconKey) {
                "phone" -> R.drawable.ic_call
                "phone_off" -> R.drawable.ic_call_end
                "mute" -> if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic
                "speaker" -> R.drawable.ic_volume_up
                "hold" -> R.drawable.ic_pause
                "delete" -> R.drawable.ic_backspace
                else -> R.drawable.ic_call
            }
            Icon(
                painter = painterResource(iconRes),
                contentDescription = el.label,
                tint = tint,
                modifier = Modifier.size((26f * textScale).coerceAtLeast(12f).dp)
            )
        }
    }
}

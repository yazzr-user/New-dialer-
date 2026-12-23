package com.sonic.dialer2.island

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sonic.dialer2.R
import com.sonic.dialer2.ui.theme.parseHexColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

enum class IslandCallPhase {
    INCOMING,
    OUTGOING,
    ONGOING
}

/**
 * Shared Dynamic Island renderer used identically by:
 *   1. Customise Centre live Island editor
 *   2. Demo Call Simulator
 *   3. Optional Overlay Service (when SYSTEM_ALERT_WINDOW is granted)
 * Dismissing never terminates an active call — only hides/collapses the pill.
 */
@Composable
fun DynamicIslandPill(
    config: DynamicIslandConfig,
    callerName: String,
    phoneNumber: String,
    statusText: String,
    simBadgeText: String,
    durationText: String,
    phase: IslandCallPhase,
    expanded: Boolean,
    photoUri: String? = null,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = false,
    reducedMotion: Boolean = false,
    draggable: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    onDragOffset: (Float, Float) -> Unit = { _, _ -> },
    onAnswer: () -> Unit = {},
    onDecline: () -> Unit = {},
    onEnd: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onDismissPopup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val baseColor = parseHexColor(config.backgroundHex, Color(0xE804070D))
    val borderColor = parseHexColor(config.borderColorHex, Color(0x5538BDF8))
    val shape = RoundedCornerShape(config.cornerRadiusDp.coerceIn(10f, 44f).dp)
    val bgBrush = when (config.material) {
        IslandMaterial.AMOLED -> Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF05070B)))
        IslandMaterial.FROSTED -> Brush.verticalGradient(listOf(baseColor.copy(alpha = 0.88f), Color(0xDC0B1322)))
        IslandMaterial.LIQUID_GLASS -> Brush.linearGradient(
            listOf(Color(0xEE08101E), Color(0xD804070E), Color(0xCC122845))
        )
    }

    val targetWidth = if (expanded) config.expandedWidthDp.coerceIn(220f, 360f).dp else config.widthDp.coerceIn(170f, 330f).dp
    val photoSize = config.photoSizeDp.coerceIn(24f, 52f).dp
    val initials = callerName.split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
        .ifEmpty { "CL" }

    val animStiffness = (Spring.StiffnessMediumLow * config.animationSpeed.coerceIn(0.4f, 2.2f))

    val pillMod = modifier
        .offset { IntOffset(config.offsetXDp.roundToInt(), config.offsetYDp.roundToInt()) }
        .let { m ->
            if (config.shadowElevationDp > 0f && !reducedMotion) {
                m.shadow(config.shadowElevationDp.coerceIn(0f, 20f).dp, shape, clip = false)
            } else m
        }
        .widthIn(min = 160.dp, max = targetWidth)
        .clip(shape)
        .background(bgBrush, shape)
        .border(config.borderWidthDp.coerceIn(0f, 4f).dp, borderColor, shape)
        .animateContentSize(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = animStiffness)
        )
        .let { m ->
            if (draggable) {
                m.pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onDragOffset(drag.x * 0.45f, drag.y * 0.45f)
                    }
                }
            } else m
        }
        .clickable { onToggleExpanded() }
        .padding(
            horizontal = (config.contentSpacingDp + 4f).coerceIn(8f, 20f).dp,
            vertical = if (expanded) 12.dp else 8.dp
        )

    Box(modifier = pillMod) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (expanded) 10.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(config.contentSpacingDp.coerceIn(6f, 16f).dp)
            ) {
                // Caller Photo / Initials
                Box(
                    modifier = Modifier
                        .size(photoSize)
                        .clip(CircleShape)
                        .background(
                            when (phase) {
                                IslandCallPhase.INCOMING -> Color(0xFF1D4ED8).copy(alpha = 0.45f)
                                IslandCallPhase.OUTGOING -> Color(0xFF0EA5E9).copy(alpha = 0.35f)
                                IslandCallPhase.ONGOING -> Color(0xFF16A34A).copy(alpha = 0.40f)
                            }
                        )
                        .border(1.dp, Color(0x44FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(photoUri),
                            contentDescription = callerName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(photoSize).clip(CircleShape)
                        )
                    } else {
                        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                // Caller info
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = if (config.textAlign == IslandTextAlign.CENTER) Alignment.CenterHorizontally else Alignment.Start
                ) {
                    Text(
                        text = callerName.ifBlank { phoneNumber.ifBlank { "Unknown" } },
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (expanded) 14.sp else 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (config.textAlign == IslandTextAlign.CENTER) TextAlign.Center else TextAlign.Start
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (phase == IslandCallPhase.ONGOING) durationText else statusText,
                            color = when (phase) {
                                IslandCallPhase.INCOMING -> Color(0xFF93C5FD)
                                IslandCallPhase.OUTGOING -> Color(0xFFFCD34D)
                                IslandCallPhase.ONGOING -> Color(0xFF4ADE80)
                            },
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                        if (config.showSimBadge && simBadgeText.isNotBlank()) {
                            Text(
                                text = "· $simBadgeText",
                                color = Color(0xFF94A3B8),
                                fontSize = 9.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Compact live waveform or quick actions when collapsed
                if (!expanded) {
                    if (config.showWaveform && !reducedMotion) {
                        IslandWaveformBars(
                            tint = if (phase == IslandCallPhase.ONGOING) Color(0xFF4ADE80) else Color(0xFF38BDF8)
                        )
                    } else if (phase == IslandCallPhase.INCOMING) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF16A34A))
                                .clickable { onAnswer() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.ic_call), contentDescription = "Answer", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                } else {
                    Text(
                        text = "Hide",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x1EFFFFFF))
                            .clickable { onDismissPopup() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (expanded) {
                if (phoneNumber.isNotBlank()) {
                    Text(
                        text = phoneNumber,
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Phase-aware Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (phase) {
                        IslandCallPhase.INCOMING -> {
                            IslandActionChip(
                                label = "Decline",
                                bg = Color(0xFFDC2626),
                                iconRes = R.drawable.ic_call_end,
                                onClick = onDecline,
                                modifier = Modifier.weight(1f)
                            )
                            IslandActionChip(
                                label = "Answer",
                                bg = Color(0xFF16A34A),
                                iconRes = R.drawable.ic_call,
                                onClick = onAnswer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IslandCallPhase.OUTGOING, IslandCallPhase.ONGOING -> {
                            IslandActionChip(
                                label = if (isMuted) "Unmute" else "Mute",
                                bg = if (isMuted) Color(0xFF0284C7) else Color(0x28FFFFFF),
                                iconRes = if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic,
                                onClick = onToggleMute,
                                modifier = Modifier.weight(1f)
                            )
                            IslandActionChip(
                                label = if (isSpeakerOn) "Spk On" else "Speaker",
                                bg = if (isSpeakerOn) Color(0xFF0284C7) else Color(0x28FFFFFF),
                                iconRes = R.drawable.ic_volume_up,
                                onClick = onToggleSpeaker,
                                modifier = Modifier.weight(1f)
                            )
                            IslandActionChip(
                                label = "End",
                                bg = Color(0xFFDC2626),
                                iconRes = R.drawable.ic_call_end,
                                onClick = onEnd,
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandActionChip(
    label: String,
    bg: Color,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(iconRes), contentDescription = label, tint = Color.White, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun IslandWaveformBars(tint: Color) {
    val transition = rememberInfiniteTransition(label = "islandWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    Canvas(modifier = Modifier.width(22.dp).height(18.dp)) {
        val bars = 4
        val barW = 3.dp.toPx()
        val gap = (size.width - bars * barW) / (bars - 1).coerceAtLeast(1)
        for (i in 0 until bars) {
            val hFrac = (0.35f + 0.6f * abs(sin(phase + i * 1.15f))).coerceIn(0.25f, 1f)
            val h = size.height * hFrac
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = tint,
                topLeft = Offset(i * (barW + gap), top),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

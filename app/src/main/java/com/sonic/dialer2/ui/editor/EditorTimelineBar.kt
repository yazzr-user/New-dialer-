package com.sonic.dialer2.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.KeyframeSpec

/**
 * CapCut-style collapsible horizontal multi-track timeline bar with playhead scrubber,
 * element track strips, and diamond keyframe markers.
 */
@Composable
fun EditorTimelineBar(
    elements: List<ElementSpec>,
    selectedElementId: String?,
    durationSec: Float,
    playheadSec: Float,
    isPlaying: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectElement: (String) -> Unit,
    onAddKeyframe: () -> Unit,
    onDuplicateElement: () -> Unit
) {
    val safeDuration = durationSec.coerceAtLeast(0.5f)
    val trackWidthDp = 240.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A101B))
            .border(width = 1.dp, color = Color(0x22FFFFFF))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        // Compact Transport Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E3A5F))
                    .clickable { onTogglePlay() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(if (isPlaying) "Pause" else "Play", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "${"%.2f".format(playheadSec)}s / ${"%.1f".format(safeDuration)}s",
                color = Color(0xFF93C5FD),
                fontSize = 10.5.sp
            )
            Slider(
                value = playheadSec.coerceIn(0f, safeDuration),
                onValueChange = onSeek,
                valueRange = 0f..safeDuration,
                modifier = Modifier.weight(1f).height(24.dp)
            )
            TextButton(onClick = onAddKeyframe) {
                Text("+ Key", color = Color(0xFFFCD34D), fontSize = 10.5.sp)
            }
            TextButton(onClick = onToggleExpanded) {
                Text(if (expanded) "Hide" else "Tracks", color = Color.LightGray, fontSize = 10.5.sp)
            }
        }

        if (expanded) {
            val hScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .horizontalScroll(hScroll)
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val trackList = elements.sortedByDescending { it.zIndex }.take(8)
                trackList.forEach { el ->
                    val isSel = el.id == selectedElementId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSel) Color(0xFF172C48) else Color(0xFF111927))
                            .border(
                                width = 1.dp,
                                color = if (isSel) Color(0xFF38BDF8) else Color(0x1FFFFFFF),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelectElement(el.id) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = el.label,
                            color = if (isSel) Color.White else Color.LightGray,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(74.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        // Timeline strip with keyframe diamonds and playhead line
                        Canvas(modifier = Modifier.width(trackWidthDp).height(16.dp)) {
                            val w = size.width
                            val cy = size.height / 2f
                            val trackColor = if (el.animation.presetId != "none") Color(0x5538BDF8) else Color(0x3364748B)
                            drawRoundRect(
                                color = trackColor,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                            )
                            // Keyframe diamonds
                            el.keyframes.forEach { kf: KeyframeSpec ->
                                val x = (kf.timeSec / safeDuration).coerceIn(0f, 1f) * w
                                val r = 5.5f
                                val diamond = Path().apply {
                                    moveTo(x, cy - r)
                                    lineTo(x + r, cy)
                                    lineTo(x, cy + r)
                                    lineTo(x - r, cy)
                                    close()
                                }
                                drawPath(diamond, color = Color(0xFFFCD34D))
                            }
                            // Playhead vertical line
                            val px = (playheadSec / safeDuration).coerceIn(0f, 1f) * w
                            drawLine(
                                color = Color(0xFFF8FAFC),
                                start = Offset(px, 0f),
                                end = Offset(px, size.height),
                                strokeWidth = 2f
                            )
                        }
                    }
                }
                if (selectedElementId != null) {
                    Text(
                        "Duplicate selected layer",
                        color = Color(0xFF93C5FD),
                        fontSize = 10.sp,
                        modifier = Modifier.clickable { onDuplicateElement() }.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

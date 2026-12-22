package com.sonic.dialer2.ui.editor

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.EasingKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.KeyframeSpec
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.data.SurfaceMode
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import kotlinx.coroutines.delay
import java.io.File

private fun copyWallpaperToInternalStorage(context: Context, uri: Uri, screenType: ScreenType): String? {
    return runCatching {
        val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val dest = File(dir, "wp_${screenType.name.lowercase()}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        Uri.fromFile(dest).toString()
    }.getOrNull()
}

@Composable
fun CustomiseCentreScreen(
    config: DialerLayoutConfig,
    onSaveAndApply: (DialerLayoutConfig) -> Unit,
    onResetDefault: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember(config) { mutableStateOf(config) }
    var past by remember { mutableStateOf(listOf<DialerLayoutConfig>()) }
    var future by remember { mutableStateOf(listOf<DialerLayoutConfig>()) }

    var activeScreenType by remember { mutableStateOf(ScreenType.INCOMING) }
    val activeScreen = draft.screens[activeScreenType] ?: return

    var selectedId by remember(activeScreenType) {
        mutableStateOf(activeScreen.elements.firstOrNull()?.id)
    }
    val selectedElement: ElementSpec? = activeScreen.elements.firstOrNull { it.id == selectedId }

    var playhead by remember { mutableFloatStateOf(0.6f) }
    var playing by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val persistentUri = copyWallpaperToInternalStorage(context, uri, activeScreenType) ?: uri.toString()
            past = (past + draft).takeLast(20)
            future = emptyList()
            val updated = activeScreen.copy(wallpaperUri = persistentUri)
            draft = draft.copy(screens = draft.screens + (activeScreenType to updated))
        }
    }

    LaunchedEffect(playing, activeScreen.durationSec) {
        while (playing) {
            delay(32L)
            val next = playhead + 0.032f
            playhead = if (next >= activeScreen.durationSec) 0f else next
        }
    }

    fun mutateElement(id: String, transform: (ElementSpec) -> ElementSpec) {
        val nextElements = activeScreen.elements.map { if (it.id == id) transform(it) else it }
        val nextScreen = activeScreen.copy(elements = nextElements)
        draft = draft.copy(screens = draft.screens + (activeScreenType to nextScreen))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ScreenType.entries) { st ->
                FilterChip(
                    selected = activeScreenType == st,
                    onClick = {
                        activeScreenType = st
                        playing = false
                        playhead = 0.6f
                    },
                    label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(16.dp, draft.darkTheme, draft.lowPerformanceMode)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                enabled = past.isNotEmpty(),
                onClick = {
                    val prev = past.last()
                    future = listOf(draft) + future
                    past = past.dropLast(1)
                    draft = prev
                }
            ) { Text("Undo", fontSize = 12.sp) }

            OutlinedButton(
                enabled = future.isNotEmpty(),
                onClick = {
                    val nxt = future.first()
                    past = (past + draft).takeLast(20)
                    future = future.drop(1)
                    draft = nxt
                }
            ) { Text("Redo", fontSize = 12.sp) }

            OutlinedButton(
                onClick = {
                    wallpaperPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) { Text("Photo", fontSize = 12.sp) }

            Spacer(Modifier.weight(1f))

            Button(onClick = { onSaveAndApply(draft) }) {
                Text("Apply", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        val previewShape = RoundedCornerShape(24.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(previewShape)
                .border(1.dp, Color(0x33FFFFFF), previewShape)
        ) {
            SharedLayoutRenderer(
                screen = activeScreen,
                timeSec = playhead,
                darkTheme = draft.darkTheme,
                lowPerformanceMode = draft.lowPerformanceMode,
                dialedNumber = "9820451230",
                callerName = "Aarav Patel",
                phoneNumber = "+91 98204 51230",
                statusText = "Incoming call",
                durationText = "00:42",
                editorMode = true,
                selectedElementId = selectedId,
                onSelectElement = { selectedId = it },
                onDragStart = {
                    past = (past + draft).takeLast(20)
                    future = emptyList()
                },
                onDragElement = { id, dx, dy ->
                    mutateElement(id) { el ->
                        el.copy(
                            x = (el.x + dx).coerceIn(-30f, 330f),
                            y = (el.y + dy).coerceIn(0f, 760f)
                        )
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(18.dp, draft.darkTheme, draft.lowPerformanceMode)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { playing = !playing }) {
                    Text(if (playing) "Pause" else "Play")
                }
                Text(
                    "%.2fs / %.2fs".format(playhead, activeScreen.durationSec),
                    color = Color.White,
                    fontSize = 12.sp
                )
                Spacer(Modifier.weight(1f))
                if (selectedElement != null) {
                    OutlinedButton(onClick = {
                        past = (past + draft).takeLast(20)
                        future = emptyList()
                        val kf = KeyframeSpec(
                            id = "kf_${System.currentTimeMillis()}",
                            timeSec = playhead,
                            scale = 1.0f,
                            opacity = 1.0f,
                            easing = EasingKind.SPRING
                        )
                        mutateElement(selectedElement.id) { el ->
                            el.copy(keyframes = (el.keyframes + kf).sortedBy { it.timeSec })
                        }
                    }) { Text("+ Keyframe", fontSize = 12.sp) }
                }
            }
            Slider(
                value = playhead,
                onValueChange = {
                    playing = false
                    playhead = it
                },
                valueRange = 0f..activeScreen.durationSec
            )
        }

        if (selectedElement != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(18.dp, draft.darkTheme, draft.lowPerformanceMode)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${selectedElement.label} Inspector", color = Color.White, fontWeight = FontWeight.SemiBold)

                Text("Width: ${selectedElement.width.toInt()}dp", color = Color.LightGray, fontSize = 12.sp)
                Slider(
                    value = selectedElement.width,
                    onValueChange = { w -> mutateElement(selectedElement.id) { it.copy(width = w) } },
                    valueRange = 36f..340f
                )

                Text("Opacity: ${(selectedElement.opacity * 100).toInt()}%", color = Color.LightGray, fontSize = 12.sp)
                Slider(
                    value = selectedElement.opacity,
                    onValueChange = { op -> mutateElement(selectedElement.id) { it.copy(opacity = op) } },
                    valueRange = 0.1f..1f
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SurfaceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedElement.surfaceMode == mode,
                            onClick = { mutateElement(selectedElement.id) { it.copy(surfaceMode = mode) } },
                            label = { Text(mode.name.lowercase().replace("_", " "), fontSize = 11.sp) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Visible", color = Color.LightGray, modifier = Modifier.weight(1f))
                    Switch(
                        checked = selectedElement.visible,
                        onCheckedChange = { v -> mutateElement(selectedElement.id) { it.copy(visible = v) } }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Locked", color = Color.LightGray, modifier = Modifier.weight(1f))
                    Switch(
                        checked = selectedElement.locked,
                        onCheckedChange = { l -> mutateElement(selectedElement.id) { it.copy(locked = l) } }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(lowPerformanceMode = !draft.lowPerformanceMode)
                        }
                    ) { Text(if (draft.lowPerformanceMode) "Low-Perf ON" else "Liquid Glass ON") }

                    Spacer(Modifier.width(4.dp))

                    OutlinedButton(onClick = onResetDefault) {
                        Text("Reset Default")
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

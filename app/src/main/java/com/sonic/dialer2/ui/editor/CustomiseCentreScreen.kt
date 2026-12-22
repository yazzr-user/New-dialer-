package com.sonic.dialer2.ui.editor

import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.R
import com.sonic.dialer2.data.AssetKind
import com.sonic.dialer2.data.BackgroundKind
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.GradientKind
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenLayoutSpec
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.data.ShapeKind
import com.sonic.dialer2.data.SurfaceMode
import com.sonic.dialer2.data.TextAlignKind
import com.sonic.dialer2.data.TextTransformKind
import com.sonic.dialer2.data.VibrationPatternKind
import com.sonic.dialer2.telecom.DialerRoleManager
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import com.sonic.dialer2.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class StudioPanel(val title: String) {
    VISUAL("Visual"),
    LAYERS("Layers"),
    ANIMATION("Animation"),
    FONTS("Fonts"),
    COLOURS("Colours"),
    PHOTOS("Photos"),
    ICONS("Icons"),
    SOUND("Sound"),
    THEMES("Themes"),
    ASSETS("Assets"),
    SYSTEM("System & SIM")
}

private val BUILT_IN_ICONS = listOf(
    "phone" to R.drawable.ic_call,
    "phone_off" to R.drawable.ic_call_end,
    "mute" to R.drawable.ic_mic,
    "speaker" to R.drawable.ic_volume_up,
    "hold" to R.drawable.ic_pause,
    "delete" to R.drawable.ic_backspace,
    "dialpad" to R.drawable.ic_dialpad,
    "bluetooth" to R.drawable.ic_bluetooth,
    "refresh" to R.drawable.ic_refresh,
    "sim" to R.drawable.ic_sim,
    "contacts" to R.drawable.ic_contacts,
    "history" to R.drawable.ic_history,
    "tune" to R.drawable.ic_tune
)

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "${"%.2f".format(bytes / (1024f * 1024f))} MB"
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun snapVal(v: Float, enabled: Boolean, grid: Float = 4f): Float =
    if (!enabled) v else ((v / grid).roundToInt() * grid)

/**
 * Unified CapCut-style Customise Centre containing all 11 studio panels:
 * Visual Editor, Layer Manager, Animation Studio (47 presets + keyframes), Font Studio,
 * Colour Studio (HSV wheel + gradients), Photo & Background Studio, Icon & Shape Studio,
 * Sound & Haptic Studio, Theme Library (offline ZIP export/import), Asset Manager,
 * and System/SIM Routing Settings + Audit Log.
 */
@Composable
fun CustomiseCentreScreen(
    config: DialerLayoutConfig,
    isDefaultDialer: Boolean,
    onRequestDefaultDialer: () -> Unit,
    onSaveAndApply: (DialerLayoutConfig) -> Unit,
    onResetDefault: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as DialerApplication
    val assetManager = app.assetManager
    val themeManager = app.themeManager
    val simRouter = app.simRouter
    val soundHaptic = app.soundHaptic

    val assets by assetManager.assets.collectAsState()
    val themeLibrary by themeManager.library.collectAsState()
    val simPolicy by simRouter.policy.collectAsState()
    val auditLogs by simRouter.auditLogs.collectAsState()

    var draft by remember(config.themeId) { mutableStateOf(config) }
    var activeScreenType by remember { mutableStateOf(ScreenType.INCOMING) }
    var activePanel by remember { mutableStateOf(StudioPanel.VISUAL) }
    var selectedElementId by remember(activeScreenType) {
        mutableStateOf(draft.screens[activeScreenType]?.elements?.firstOrNull()?.id)
    }

    val undoStack = remember { mutableStateListOf<DialerLayoutConfig>() }
    val redoStack = remember { mutableStateListOf<DialerLayoutConfig>() }

    var isPlaying by remember { mutableStateOf(false) }
    var playhead by remember(activeScreenType) { mutableFloatStateOf(0.8f) }
    var colourTarget by remember { mutableStateOf("element_bg") } // element_bg, element_text, element_border, bg_solid, global_accent
    var newThemeName by remember { mutableStateOf("") }
    var layerRenameText by remember(selectedElementId) { mutableStateOf("") }

    val currentScreen = draft.screens[activeScreenType] ?: return
    val selectedElement = currentScreen.elements.firstOrNull { it.id == selectedElementId }
        ?: currentScreen.elements.firstOrNull()

    fun commitDraft(next: DialerLayoutConfig, pushHistory: Boolean = true) {
        if (pushHistory) {
            undoStack.add(draft)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        draft = next
        if (next.autosaveEnabled) {
            app.layoutStorage.save(next)
        }
    }

    fun updateScreen(pushHistory: Boolean = true, transform: (ScreenLayoutSpec) -> ScreenLayoutSpec) {
        val nextScreens = draft.screens.toMutableMap()
        nextScreens[activeScreenType] = transform(currentScreen)
        commitDraft(draft.copy(screens = nextScreens), pushHistory = pushHistory)
    }

    fun updateSelectedElement(pushHistory: Boolean = true, transform: (ElementSpec) -> ElementSpec) {
        val targetId = selectedElement?.id ?: return
        updateScreen(pushHistory = pushHistory) { sc ->
            sc.copy(elements = sc.elements.map { if (it.id == targetId) transform(it) else it })
        }
    }

    // Playback loop for editor preview
    LaunchedEffect(isPlaying, currentScreen.durationSec) {
        while (isPlaying) {
            delay(28L)
            playhead += 0.028f
            if (playhead >= currentScreen.durationSec) playhead = 0f
        }
    }

    // SAF & Photo Picker Launchers
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            assetManager.importFont(uri).onSuccess { imported ->
                if (selectedElement != null) {
                    updateSelectedElement { it.copy(font = it.font.copy(fontFamilyId = imported.id)) }
                }
                onShowMessage("Font imported: ${imported.displayName}")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to import font.")
            }
        }
    }

    val bgPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            assetManager.importImage(uri).onSuccess { img ->
                val resolved = assetManager.resolveImageUri(img.id) ?: return@onSuccess
                updateScreen { sc ->
                    sc.copy(
                        wallpaperUri = resolved,
                        background = sc.background.copy(kind = BackgroundKind.IMAGE, imageUri = resolved)
                    )
                }
                onShowMessage("Background photo imported safely.")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to import image.")
            }
        }
    }

    val elementPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            assetManager.importImage(uri).onSuccess { img ->
                val resolved = assetManager.resolveImageUri(img.id) ?: return@onSuccess
                updateSelectedElement { it.copy(imageUri = resolved) }
                onShowMessage("Element image applied.")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to import image.")
            }
        }
    }

    val customIconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            assetManager.importIcon(uri).onSuccess { ico ->
                val resolved = assetManager.resolveImageUri(ico.id) ?: return@onSuccess
                updateSelectedElement { it.copy(customIconUri = resolved) }
                onShowMessage("Custom icon imported.")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to import icon.")
            }
        }
    }

    val exportThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) {
            themeManager.exportThemeZip(uri, draft).onSuccess { bytes ->
                onShowMessage("Theme ZIP exported (${formatBytes(bytes)}).")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Export failed.")
            }
        }
    }

    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            themeManager.importThemeZip(uri).onSuccess { item ->
                commitDraft(item.config)
                onSaveAndApply(item.config)
                onShowMessage("Imported theme: ${item.name}")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Invalid theme ZIP rejected.")
            }
        }
    }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            commitDraft(draft.copy(soundHaptic = draft.soundHaptic.copy(customRingtoneUri = uri?.toString())))
            onShowMessage("Call ringtone preference saved.")
        }
    }

    val notifSoundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            commitDraft(draft.copy(soundHaptic = draft.soundHaptic.copy(notificationSoundUri = uri?.toString())))
            onShowMessage("Notification sound preference saved.")
        }
    }

    val primaryText = parseHexColor(draft.palette.textPrimaryHex, if (draft.darkTheme) Color.White else Color(0xFF0F172A))
    val secondaryText = parseHexColor(draft.palette.textSecondaryHex, if (draft.darkTheme) Color(0xFF94A3B8) else Color(0xFF475569))
    val accent = parseHexColor(draft.palette.accentHex, Color(0xFF3898FF))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "Customise Centre",
                color = primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(
                enabled = undoStack.isNotEmpty(),
                onClick = {
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    redoStack.add(draft)
                    draft = prev
                    if (prev.autosaveEnabled) app.layoutStorage.save(prev)
                }
            ) { Text("Undo", fontSize = 11.sp) }
            OutlinedButton(
                enabled = redoStack.isNotEmpty(),
                onClick = {
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    undoStack.add(draft)
                    draft = next
                    if (next.autosaveEnabled) app.layoutStorage.save(next)
                }
            ) { Text("Redo", fontSize = 11.sp) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onSaveAndApply(draft) },
                modifier = Modifier.weight(1f)
            ) { Text("Save & Apply", fontSize = 12.sp) }
            OutlinedButton(
                onClick = {
                    undoStack.add(draft)
                    onResetDefault()
                    draft = config
                }
            ) { Text("Reset", fontSize = 12.sp) }
        }

        // Screen Tabs
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ScreenType.entries) { st ->
                FilterChip(
                    selected = activeScreenType == st,
                    onClick = {
                        activeScreenType = st
                        selectedElementId = draft.screens[st]?.elements?.firstOrNull()?.id
                    },
                    label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                )
            }
        }

        // Live Interactive CapCut-Style Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
        ) {
            SharedLayoutRenderer(
                screen = currentScreen,
                timeSec = playhead,
                darkTheme = draft.darkTheme,
                lowPerformanceMode = draft.lowPerformanceMode,
                performanceProfile = draft.performanceProfile,
                reducedMotion = draft.reducedMotion,
                assetManager = assetManager,
                globalFontFamilyId = draft.globalFontFamilyId,
                dialedNumber = "98765",
                callerName = "Aarav Patel",
                phoneNumber = "+91 98765 43210",
                statusText = if (activeScreenType == ScreenType.OUTGOING) "Calling..." else "Incoming call",
                simBadgeText = "SIM 1",
                durationText = "01:24",
                editorMode = true,
                showGrid = draft.showGrid,
                showSafeGuides = draft.showSafeGuides,
                snapToGrid = draft.snapToGrid,
                selectedElementId = selectedElement?.id,
                onSelectElement = { selectedElementId = it },
                onDragStart = { undoStack.add(draft) },
                onDragElement = { id, dx, dy ->
                    updateScreen(pushHistory = false) { sc ->
                        sc.copy(
                            elements = sc.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(
                                        x = snapVal((el.x + dx).coerceIn(0f, 340f), draft.snapToGrid),
                                        y = snapVal((el.y + dy).coerceIn(0f, 770f), draft.snapToGrid)
                                    )
                                } else el
                            }
                        )
                    }
                },
                onResizeElement = { id, dw, dh ->
                    updateScreen(pushHistory = false) { sc ->
                        sc.copy(
                            elements = sc.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(
                                        width = snapVal((el.width + dw).coerceIn(28f, 340f), draft.snapToGrid),
                                        height = snapVal((el.height + dh).coerceIn(24f, 340f), draft.snapToGrid)
                                    )
                                } else el
                            }
                        )
                    }
                },
                onRotateElement = { id, deg ->
                    updateScreen(pushHistory = false) { sc ->
                        sc.copy(
                            elements = sc.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(rotation = ((el.rotation + deg) % 360f))
                                } else el
                            }
                        )
                    }
                }
            )
        }

        // Playback Bar + Grid/Snap/Safe Guide Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(onClick = { isPlaying = !isPlaying }) { Text(if (isPlaying) "Pause" else "Play", fontSize = 11.sp) }
            Text("${"%.2f".format(playhead)}s", color = primaryText, fontSize = 11.sp)
            Slider(
                value = playhead.coerceIn(0f, currentScreen.durationSec),
                onValueChange = { isPlaying = false; playhead = it },
                valueRange = 0f..currentScreen.durationSec.coerceAtLeast(0.5f),
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = draft.showGrid,
                    onClick = { commitDraft(draft.copy(showGrid = !draft.showGrid)) },
                    label = { Text("Grid", fontSize = 10.sp) }
                )
            }
            item {
                FilterChip(
                    selected = draft.snapToGrid,
                    onClick = { commitDraft(draft.copy(snapToGrid = !draft.snapToGrid)) },
                    label = { Text("Snap", fontSize = 10.sp) }
                )
            }
            item {
                FilterChip(
                    selected = draft.showSafeGuides,
                    onClick = { commitDraft(draft.copy(showSafeGuides = !draft.showSafeGuides)) },
                    label = { Text("Guides", fontSize = 10.sp) }
                )
            }
            item {
                FilterChip(
                    selected = draft.autosaveEnabled,
                    onClick = { commitDraft(draft.copy(autosaveEnabled = !draft.autosaveEnabled)) },
                    label = { Text("Autosave", fontSize = 10.sp) }
                )
            }
        }

        // Studio Panel Tabs (11 Studios)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(StudioPanel.entries) { panel ->
                FilterChip(
                    selected = activePanel == panel,
                    onClick = { activePanel = panel },
                    label = { Text(panel.title, fontSize = 11.sp) }
                )
            }
        }

        // Active Studio Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(20.dp, draft.darkTheme, draft.lowPerformanceMode, draft.performanceProfile)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activePanel) {
                // ==================== 1. VISUAL EDITOR ====================
                StudioPanel.VISUAL -> {
                    if (selectedElement != null) {
                        val el = selectedElement
                        Text("Selected: ${el.label} (${el.kind.name})", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Tip: Drag element to move, blue dot to resize, amber dot to rotate.", color = secondaryText, fontSize = 11.sp)

                        // Quick Element Actions
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                OutlinedButton(onClick = {
                                    app.layoutStorage.copyStyleFrom(el)
                                    onShowMessage("Style copied from ${el.label}.")
                                }) { Text("Copy Style", fontSize = 11.sp) }
                            }
                            item {
                                OutlinedButton(
                                    enabled = app.layoutStorage.copiedStyle != null && !el.locked,
                                    onClick = {
                                        updateSelectedElement { app.layoutStorage.applyCopiedStyle(it) }
                                        onShowMessage("Style pasted to ${el.label}.")
                                    }
                                ) { Text("Paste Style", fontSize = 11.sp) }
                            }
                            item {
                                OutlinedButton(onClick = {
                                    val copy = el.copy(
                                        id = "custom_${System.currentTimeMillis()}",
                                        label = "${el.label} Copy",
                                        x = (el.x + 14f).coerceAtMost(320f),
                                        y = (el.y + 14f).coerceAtMost(740f),
                                        isProtected = false
                                    )
                                    updateScreen { it.copy(elements = it.elements + copy) }
                                    selectedElementId = copy.id
                                }) { Text("Duplicate", fontSize = 11.sp) }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { updateSelectedElement { it.copy(locked = !it.locked) } }
                                ) { Text(if (el.locked) "Unlock" else "Lock", fontSize = 11.sp) }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { updateSelectedElement { it.copy(visible = !it.visible) } }
                                ) { Text(if (el.visible) "Hide" else "Show", fontSize = 11.sp) }
                            }
                            if (!el.isProtected) {
                                item {
                                    OutlinedButton(onClick = {
                                        updateScreen { sc -> sc.copy(elements = sc.elements.filterNot { it.id == el.id }) }
                                        selectedElementId = currentScreen.elements.firstOrNull()?.id
                                    }) { Text("Delete", fontSize = 11.sp, color = Color(0xFFF87171)) }
                                }
                            }
                        }

                        Text("Add Custom Element", color = secondaryText, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                val item = ElementSpec(
                                    id = "label_${System.currentTimeMillis()}",
                                    label = "Custom Label",
                                    kind = ElementKind.LABEL,
                                    x = 100f, y = 260f, width = 160f, height = 40f,
                                    surfaceMode = SurfaceMode.FROSTED,
                                    text = "SONIC VIP",
                                    fontSizeSp = 15f
                                )
                                updateScreen { it.copy(elements = it.elements + item) }
                                selectedElementId = item.id
                            }) { Text("+ Text", fontSize = 11.sp) }
                            OutlinedButton(onClick = {
                                val item = ElementSpec(
                                    id = "shape_${System.currentTimeMillis()}",
                                    label = "Glass Shape",
                                    kind = ElementKind.SHAPE,
                                    x = 110f, y = 300f, width = 140f, height = 80f,
                                    shape = ShapeKind.ROUNDED, cornerRadius = 24f,
                                    surfaceMode = SurfaceMode.LIQUID_GLASS
                                )
                                updateScreen { it.copy(elements = it.elements + item) }
                                selectedElementId = item.id
                            }) { Text("+ Shape", fontSize = 11.sp) }
                        }

                        Text("Surface Material", color = secondaryText, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SurfaceMode.entries.forEach { sm ->
                                FilterChip(
                                    selected = el.surfaceMode == sm,
                                    onClick = { updateSelectedElement { it.copy(surfaceMode = sm) } },
                                    label = { Text(sm.name.replace("_", " "), fontSize = 10.sp) }
                                )
                            }
                        }

                        Text("X: ${el.x.roundToInt()} · Y: ${el.y.roundToInt()} · W: ${el.width.roundToInt()} · H: ${el.height.roundToInt()}", color = secondaryText, fontSize = 11.sp)
                        Slider(value = el.x, onValueChange = { v -> updateSelectedElement(false) { it.copy(x = snapVal(v, draft.snapToGrid)) } }, valueRange = 0f..330f)
                        Slider(value = el.y, onValueChange = { v -> updateSelectedElement(false) { it.copy(y = snapVal(v, draft.snapToGrid)) } }, valueRange = 0f..740f)
                        Slider(value = el.width, onValueChange = { v -> updateSelectedElement(false) { it.copy(width = v) } }, valueRange = 28f..340f)
                        Slider(value = el.height, onValueChange = { v -> updateSelectedElement(false) { it.copy(height = v) } }, valueRange = 24f..320f)

                        Text("Rotation: ${el.rotation.roundToInt()}° · Opacity: ${(el.opacity * 100).roundToInt()}% · Padding: ${el.paddingDp.roundToInt()}dp", color = secondaryText, fontSize = 11.sp)
                        Slider(value = el.rotation, onValueChange = { v -> updateSelectedElement(false) { it.copy(rotation = v) } }, valueRange = -180f..180f)
                        Slider(value = el.opacity, onValueChange = { v -> updateSelectedElement(false) { it.copy(opacity = v) } }, valueRange = 0.05f..1f)
                        Slider(value = el.paddingDp, onValueChange = { v -> updateSelectedElement(false) { it.copy(paddingDp = v) } }, valueRange = 0f..24f)

                        Text("Corner Radius: ${el.cornerRadius.roundToInt()} · Border: ${"%.1f".format(el.borderWidthDp)}dp · Shadow: ${el.shadowElevationDp.roundToInt()}dp", color = secondaryText, fontSize = 11.sp)
                        Slider(value = el.cornerRadius, onValueChange = { v -> updateSelectedElement(false) { it.copy(cornerRadius = v) } }, valueRange = 0f..60f)
                        Slider(value = el.borderWidthDp, onValueChange = { v -> updateSelectedElement(false) { it.copy(borderWidthDp = v) } }, valueRange = 0f..8f)
                        Slider(value = el.shadowElevationDp, onValueChange = { v -> updateSelectedElement(false) { it.copy(shadowElevationDp = v) } }, valueRange = 0f..24f)

                        if (el.kind == ElementKind.LABEL || el.kind == ElementKind.STATUS || el.kind == ElementKind.SIM_BADGE) {
                            OutlinedTextField(
                                value = el.text,
                                onValueChange = { v -> updateSelectedElement(false) { it.copy(text = v) } },
                                label = { Text("Display Text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // ==================== 2. LAYER MANAGER ====================
                StudioPanel.LAYERS -> {
                    Text("Layers (${currentScreen.elements.size})", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (selectedElement != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = layerRenameText,
                                onValueChange = { layerRenameText = it },
                                label = { Text("Rename ${selectedElement.label}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (layerRenameText.isNotBlank()) {
                                    updateSelectedElement { it.copy(label = layerRenameText.trim().take(30)) }
                                    layerRenameText = ""
                                }
                            }) { Text("Set", fontSize = 11.sp) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { updateSelectedElement { it.copy(x = 12f) } }) { Text("Left", fontSize = 11.sp) }
                            OutlinedButton(onClick = { updateSelectedElement { it.copy(x = ((360f - it.width) * 0.5f).coerceAtLeast(0f)) } }) { Text("Center", fontSize = 11.sp) }
                            OutlinedButton(onClick = { updateSelectedElement { it.copy(x = (348f - it.width).coerceAtLeast(0f)) } }) { Text("Right", fontSize = 11.sp) }
                        }
                    }
                    val sorted = currentScreen.elements.sortedByDescending { it.zIndex }
                    sorted.forEach { el ->
                        val isSel = el.id == selectedElement?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) accent.copy(alpha = 0.22f) else Color(0x14FFFFFF))
                                .border(1.dp, if (isSel) accent else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { selectedElementId = el.id }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(el.label, color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text("z=${el.zIndex} · ${if (el.visible) "Shown" else "Hidden"}${if (el.locked) " · Locked" else ""}", color = secondaryText, fontSize = 10.sp)
                            }
                            Text("↑", color = primaryText, modifier = Modifier.clickable {
                                updateScreen { sc -> sc.copy(elements = sc.elements.map { if (it.id == el.id) it.copy(zIndex = it.zIndex + 2) else it }) }
                            }.padding(6.dp))
                            Text("↓", color = primaryText, modifier = Modifier.clickable {
                                updateScreen { sc -> sc.copy(elements = sc.elements.map { if (it.id == el.id) it.copy(zIndex = (it.zIndex - 2).coerceAtLeast(0)) else it }) }
                            }.padding(6.dp))
                            Text(if (el.visible) "Eye" else "Off", color = if (el.visible) accent else secondaryText, fontSize = 10.sp, modifier = Modifier.clickable {
                                updateScreen { sc -> sc.copy(elements = sc.elements.map { if (it.id == el.id) it.copy(visible = !it.visible) else it }) }
                            }.padding(6.dp))
                            Text(if (el.locked) "Unl" else "Lck", color = if (el.locked) Color(0xFFF59E0B) else secondaryText, fontSize = 10.sp, modifier = Modifier.clickable {
                                updateScreen { sc -> sc.copy(elements = sc.elements.map { if (it.id == el.id) it.copy(locked = !it.locked) else it }) }
                            }.padding(6.dp))
                        }
                    }
                }

                // ==================== 3. ANIMATION STUDIO (47 PRESETS + KEYFRAMES) ====================
                StudioPanel.ANIMATION -> {
                    if (selectedElement != null) {
                        AnimationStudioPanel(
                            element = selectedElement,
                            screenDurationSec = currentScreen.durationSec,
                            playhead = playhead,
                            onPlayheadChange = { playhead = it; isPlaying = false },
                            onUpdateElement = { transform -> updateSelectedElement(true, transform) }
                        )
                    }
                }

                // ==================== 4. FONT STUDIO ====================
                StudioPanel.FONTS -> {
                    Text("Font Studio", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { fontPicker.launch(arrayOf("*/*")) }) {
                            Text("Import .TTF / .OTF", fontSize = 11.sp)
                        }
                        if (selectedElement != null) {
                            OutlinedButton(onClick = {
                                commitDraft(draft.copy(globalFontFamilyId = selectedElement.font.fontFamilyId))
                                onShowMessage("Global font updated.")
                            }) { Text("Set Global", fontSize = 11.sp) }
                        }
                    }

                    val builtInFonts = listOf("system" to "System", "sans" to "Sans", "serif" to "Serif", "mono" to "Mono")
                    val importedFonts = assets.filter { it.kind == AssetKind.FONT }.map { it.id to it.displayName }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(builtInFonts + importedFonts) { (id, label) ->
                            val isSel = selectedElement?.font?.fontFamilyId == id
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (selectedElement != null) {
                                        updateSelectedElement { it.copy(font = it.font.copy(fontFamilyId = id)) }
                                    } else {
                                        commitDraft(draft.copy(globalFontFamilyId = id))
                                    }
                                },
                                label = { Text(label.take(18), fontSize = 11.sp) }
                            )
                        }
                    }

                    selectedElement?.let { el ->
                        val f = el.font
                        Text("Size: ${el.fontSizeSp.roundToInt()}sp · Weight: ${f.weight} · Letter Spacing: ${"%.1f".format(f.letterSpacingSp)}", color = secondaryText, fontSize = 11.sp)
                        Slider(value = el.fontSizeSp, onValueChange = { v -> updateSelectedElement(false) { it.copy(fontSizeSp = v) } }, valueRange = 9f..52f)
                        Slider(value = f.weight.toFloat(), onValueChange = { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(weight = (v / 100f).roundToInt() * 100)) } }, valueRange = 100f..900f)
                        Slider(value = f.letterSpacingSp, onValueChange = { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(letterSpacingSp = v)) } }, valueRange = -1f..8f)

                        Text("Line Height: ${if (f.lineHeightSp <= 0f) "Auto" else "${f.lineHeightSp.roundToInt()}sp"} · Shadow: ${f.shadowRadius.roundToInt()} · Opacity: ${(f.opacity * 100).roundToInt()}%", color = secondaryText, fontSize = 11.sp)
                        Slider(value = f.lineHeightSp, onValueChange = { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(lineHeightSp = v)) } }, valueRange = 0f..64f)
                        Slider(value = f.shadowRadius, onValueChange = { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(shadowRadius = v)) } }, valueRange = 0f..20f)
                        Slider(value = f.opacity, onValueChange = { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(opacity = v)) } }, valueRange = 0.1f..1f)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Italic", color = secondaryText, fontSize = 12.sp)
                            Switch(checked = f.italic, onCheckedChange = { itl -> updateSelectedElement { it.copy(font = it.font.copy(italic = itl)) } })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextAlignKind.entries.forEach { al ->
                                FilterChip(selected = f.textAlign == al, onClick = { updateSelectedElement { it.copy(font = it.font.copy(textAlign = al)) } }, label = { Text(al.name, fontSize = 10.sp) })
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TextTransformKind.entries) { tt ->
                                FilterChip(selected = f.textTransform == tt, onClick = { updateSelectedElement { it.copy(font = it.font.copy(textTransform = tt)) } }, label = { Text(tt.name, fontSize = 10.sp) })
                            }
                        }
                    }
                }

                // ==================== 5. COLOUR STUDIO ====================
                StudioPanel.COLOURS -> {
                    val targets = listOf(
                        "element_bg" to "Element Fill",
                        "element_text" to "Text",
                        "element_border" to "Border",
                        "bg_solid" to "Screen BG",
                        "global_accent" to "Accent"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(targets) { (key, label) ->
                            FilterChip(selected = colourTarget == key, onClick = { colourTarget = key }, label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                    val targetHex = when (colourTarget) {
                        "element_text" -> selectedElement?.textHex ?: "#FFFFFF"
                        "element_border" -> selectedElement?.borderColorHex ?: "#40FFFFFF"
                        "bg_solid" -> currentScreen.background.colorHex
                        "global_accent" -> draft.palette.accentHex
                        else -> selectedElement?.backgroundHex ?: "#1F2937"
                    }
                    ColourStudioPanel(
                        targetLabel = targets.firstOrNull { it.first == colourTarget }?.second ?: "Element",
                        initialHex = targetHex,
                        palette = draft.palette,
                        gradientKind = selectedElement?.gradientKind ?: GradientKind.NONE,
                        gradientEndHex = selectedElement?.gradientEndHex,
                        gradientAngle = selectedElement?.gradientAngle ?: 135f,
                        onApplyHex = { hx ->
                            when (colourTarget) {
                                "element_text" -> updateSelectedElement { it.copy(textHex = hx) }
                                "element_border" -> updateSelectedElement { it.copy(borderColorHex = hx) }
                                "bg_solid" -> updateScreen { it.copy(background = it.background.copy(colorHex = hx)) }
                                "global_accent" -> commitDraft(draft.copy(palette = draft.palette.copy(accentHex = hx)))
                                else -> updateSelectedElement { it.copy(backgroundHex = hx) }
                            }
                        },
                        onApplyGradient = { gk, endHex, angle ->
                            if (colourTarget == "bg_solid") {
                                val stops = if (gk == GradientKind.NONE) listOf(currentScreen.background.colorHex)
                                else listOf(currentScreen.background.colorHex, endHex ?: draft.palette.accentHex)
                                updateScreen { it.copy(background = it.background.copy(kind = BackgroundKind.GRADIENT, gradientKind = gk, gradientStops = stops, gradientAngle = angle)) }
                            } else {
                                updateSelectedElement { it.copy(gradientKind = gk, gradientEndHex = endHex, gradientAngle = angle) }
                            }
                        },
                        onUpdatePalette = { nextPal -> commitDraft(draft.copy(palette = nextPal)) }
                    )
                }

                // ==================== 6. PHOTO & BACKGROUND STUDIO ====================
                StudioPanel.PHOTOS -> {
                    val bg = currentScreen.background
                    Text("Photo & Background Studio", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text("Pick Background", fontSize = 11.sp)
                        }
                        if (selectedElement != null) {
                            OutlinedButton(onClick = { elementPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                Text("Element Image", fontSize = 11.sp)
                            }
                        }
                    }

                    Text("Background Type", color = secondaryText, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BackgroundKind.entries) { bk ->
                            FilterChip(selected = bg.kind == bk, onClick = { updateScreen { it.copy(background = it.background.copy(kind = bk)) } }, label = { Text(bk.name, fontSize = 10.sp) })
                        }
                    }

                    Text("Built-in Wallpapers", color = secondaryText, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { updateScreen { it.copy(background = it.background.copy(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk")) } }) { Text("Alpine Dusk", fontSize = 11.sp) }
                        OutlinedButton(onClick = { updateScreen { it.copy(background = it.background.copy(kind = BackgroundKind.IMAGE, imageUri = "res://mist_glass")) } }) { Text("Mist Glass", fontSize = 11.sp) }
                    }

                    Text("Scrim: ${(bg.scrimAlpha * 100).roundToInt()}% · Blur: ${bg.blurDp.roundToInt()}dp · Zoom: ${"%.2f".format(bg.zoom)}x", color = secondaryText, fontSize = 11.sp)
                    Slider(value = bg.scrimAlpha, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(scrimAlpha = v)) } }, valueRange = 0f..0.9f)
                    Slider(value = bg.blurDp, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(blurDp = v)) } }, valueRange = 0f..24f)
                    Slider(value = bg.zoom, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(zoom = v)) } }, valueRange = 1f..2.6f)

                    Text("Brightness: ${"%.2f".format(bg.brightness)} · Contrast: ${"%.2f".format(bg.contrast)} · Saturation: ${"%.2f".format(bg.saturation)}", color = secondaryText, fontSize = 11.sp)
                    Slider(value = bg.brightness, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(brightness = v)) } }, valueRange = -0.6f..0.6f)
                    Slider(value = bg.contrast, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(contrast = v)) } }, valueRange = 0.5f..1.8f)
                    Slider(value = bg.saturation, onValueChange = { v -> updateScreen(false) { it.copy(background = it.background.copy(saturation = v)) } }, valueRange = 0f..2f)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = bg.grayscale, onClick = { updateScreen { it.copy(background = it.background.copy(grayscale = !bg.grayscale)) } }, label = { Text("Grayscale", fontSize = 10.sp) }) }
                        item { FilterChip(selected = bg.sepia, onClick = { updateScreen { it.copy(background = it.background.copy(sepia = !bg.sepia)) } }, label = { Text("Sepia", fontSize = 10.sp) }) }
                        item { FilterChip(selected = bg.flipHorizontal, onClick = { updateScreen { it.copy(background = it.background.copy(flipHorizontal = !bg.flipHorizontal)) } }, label = { Text("Flip H", fontSize = 10.sp) }) }
                        item { FilterChip(selected = bg.flipVertical, onClick = { updateScreen { it.copy(background = it.background.copy(flipVertical = !bg.flipVertical)) } }, label = { Text("Flip V", fontSize = 10.sp) }) }
                    }

                    if (!selectedElement?.imageUri.isNullOrBlank()) {
                        OutlinedButton(onClick = { updateSelectedElement { it.copy(imageUri = null) } }) {
                            Text("Remove Element Photo", fontSize = 11.sp)
                        }
                    }
                }

                // ==================== 7. ICON & SHAPE STUDIO ====================
                StudioPanel.ICONS -> {
                    Text("Icon & Shape Studio", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (selectedElement != null) {
                        Text("Shape", color = secondaryText, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShapeKind.entries.forEach { sk ->
                                FilterChip(
                                    selected = selectedElement.shape == sk,
                                    onClick = { updateSelectedElement { it.copy(shape = sk) } },
                                    label = { Text(sk.name, fontSize = 10.sp) }
                                )
                            }
                        }

                        Text("Corner Radius: ${selectedElement.cornerRadius.roundToInt()} · Icon Size: ${selectedElement.iconSizeDp.roundToInt()}dp", color = secondaryText, fontSize = 11.sp)
                        Slider(value = selectedElement.cornerRadius, onValueChange = { v -> updateSelectedElement(false) { it.copy(cornerRadius = v) } }, valueRange = 0f..56f)
                        Slider(value = selectedElement.iconSizeDp, onValueChange = { v -> updateSelectedElement(false) { it.copy(iconSizeDp = v) } }, valueRange = 14f..56f)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { customIconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                Text("Import Custom Icon", fontSize = 11.sp)
                            }
                            if (!selectedElement.customIconUri.isNullOrBlank()) {
                                OutlinedButton(onClick = { updateSelectedElement { it.copy(customIconUri = null) } }) {
                                    Text("Clear", fontSize = 11.sp)
                                }
                            }
                        }

                        Text("Built-in Icons", color = secondaryText, fontSize = 11.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BUILT_IN_ICONS) { (key, res) ->
                                val sel = selectedElement.iconKey == key && selectedElement.customIconUri.isNullOrBlank()
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (sel) accent.copy(alpha = 0.28f) else Color(0x18FFFFFF))
                                        .border(1.dp, if (sel) accent else Color(0x33FFFFFF), CircleShape)
                                        .clickable { updateSelectedElement { it.copy(iconKey = key, customIconUri = null) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(res), contentDescription = key, tint = primaryText, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                // ==================== 8. SOUND & HAPTIC STUDIO ====================
                StudioPanel.SOUND -> {
                    val sh = draft.soundHaptic
                    Text("Sound & Haptic Studio", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Keypad DTMF tones", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = sh.keypadSoundEnabled, onCheckedChange = { commitDraft(draft.copy(soundHaptic = sh.copy(keypadSoundEnabled = it))) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Button click sound", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = sh.buttonSoundEnabled, onCheckedChange = { commitDraft(draft.copy(soundHaptic = sh.copy(buttonSoundEnabled = it))) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Vibration / Haptics", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = sh.vibrationEnabled, onCheckedChange = { commitDraft(draft.copy(soundHaptic = sh.copy(vibrationEnabled = it))) })
                    }
                    Text("Vibration Pattern", color = secondaryText, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VibrationPatternKind.entries.forEach { pat ->
                            FilterChip(
                                selected = sh.vibrationPattern == pat,
                                onClick = {
                                    val next = sh.copy(vibrationPattern = pat)
                                    commitDraft(draft.copy(soundHaptic = next))
                                    soundHaptic.triggerHaptic(next)
                                },
                                label = { Text(pat.name, fontSize = 10.sp) }
                            )
                        }
                    }
                    Text("Haptic Intensity: ${(sh.hapticIntensity * 100).roundToInt()}%", color = secondaryText, fontSize = 11.sp)
                    Slider(value = sh.hapticIntensity, onValueChange = { v -> commitDraft(draft.copy(soundHaptic = sh.copy(hapticIntensity = v)), false) }, valueRange = 0.2f..1f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            soundHaptic.playKeyTone("5", sh)
                            soundHaptic.triggerHaptic(sh)
                        }) { Text("Test Tone & Buzz", fontSize = 11.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            ringtonePicker.launch(soundHaptic.buildRingtonePickerIntent(sh.customRingtoneUri, isNotification = false))
                        }) { Text("Call Ringtone", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            notifSoundPicker.launch(soundHaptic.buildRingtonePickerIntent(sh.notificationSoundUri, isNotification = true))
                        }) { Text("Notification Sound", fontSize = 11.sp) }
                    }
                    Text("Note: Selected ringtone URI is stored inside Dialer 2.0 preferences (Android blocks silent global system ringtone changes).", color = secondaryText, fontSize = 10.sp)
                }

                // ==================== 9. THEME LIBRARY + ZIP EXPORT / IMPORT ====================
                StudioPanel.THEMES -> {
                    Text("Theme Library & Offline ZIP", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val fileName = "${draft.presetName.lowercase().replace(" ", "_")}.zip"
                            exportThemeLauncher.launch(fileName)
                        }) { Text("Export ZIP", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            importThemeLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        }) { Text("Import ZIP", fontSize = 11.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newThemeName,
                            onValueChange = { newThemeName = it },
                            label = { Text("Save current as theme") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val saved = themeManager.saveTheme(newThemeName.ifBlank { "My Theme" }, draft)
                            newThemeName = ""
                            onShowMessage("Saved theme: ${saved.name}")
                        }) { Text("Save", fontSize = 11.sp) }
                    }
                    themeLibrary.forEach { item ->
                        val active = draft.themeId == item.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else Color(0x14FFFFFF))
                                .border(1.dp, if (active) accent else Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${item.category} · ${if (item.isBuiltIn) "Built-in" else "Saved"}", color = secondaryText, fontSize = 10.sp)
                            }
                            Button(onClick = {
                                undoStack.add(draft)
                                draft = item.config
                                onSaveAndApply(item.config)
                            }) { Text("Apply", fontSize = 10.sp) }
                            Spacer(Modifier.width(4.dp))
                            if (!item.isBuiltIn) {
                                OutlinedButton(onClick = { themeManager.deleteTheme(item.id) }) { Text("Del", fontSize = 10.sp) }
                            }
                        }
                    }
                }

                // ==================== 10. ASSET MANAGER ====================
                StudioPanel.ASSETS -> {
                    val total = assetManager.totalStorageBytes()
                    Text("Asset Manager (${assets.size} files · ${formatBytes(total)})", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    OutlinedButton(onClick = {
                        val used = mutableSetOf<String>()
                        draft.screens.values.forEach { sc ->
                            used.add(sc.wallpaperUri)
                            used.add(sc.background.imageUri)
                            sc.elements.forEach { el ->
                                el.imageUri?.let(used::add)
                                el.customIconUri?.let(used::add)
                                used.add(el.font.fontFamilyId)
                            }
                        }
                        used.add(draft.globalFontFamilyId)
                        assetManager.clearUnused(used)
                        onShowMessage("Unused imported assets removed.")
                    }) { Text("Remove Unused Assets", fontSize = 11.sp) }

                    if (assets.isEmpty()) {
                        Text("No imported fonts, images, or icons yet.", color = secondaryText, fontSize = 12.sp)
                    } else {
                        assets.forEach { a ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x14FFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(a.displayName, color = primaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${a.kind.name} · ${formatBytes(a.sizeBytes)}", color = secondaryText, fontSize = 10.sp)
                                }
                                OutlinedButton(onClick = {
                                    assetManager.removeAsset(a.id)
                                    onShowMessage("Deleted ${a.displayName}")
                                }) { Text("Delete", fontSize = 10.sp) }
                            }
                        }
                    }
                }

                // ==================== 11. SYSTEM, PERFORMANCE & SIM SETTINGS ====================
                StudioPanel.SYSTEM -> {
                    Text("System, Performance & Dual-SIM", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (!isDefaultDialer) {
                        Button(onClick = onRequestDefaultDialer, modifier = Modifier.fillMaxWidth()) {
                            Text("Set Dialer 2.0 as Default Phone App", fontSize = 12.sp)
                        }
                    } else {
                        Text("Role status: Default Phone App active.", color = Color(0xFF4ADE80), fontSize = 12.sp)
                    }

                    Text("Performance Profile (RMX3241 · 4 GB RAM)", color = secondaryText, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PerformanceProfile.entries.forEach { prof ->
                            FilterChip(
                                selected = draft.performanceProfile == prof,
                                onClick = {
                                    commitDraft(draft.copy(performanceProfile = prof, lowPerformanceMode = prof == PerformanceProfile.LOW_RAM))
                                },
                                label = { Text(prof.name.replace("_", " "), fontSize = 10.sp) }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Dark Theme", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = draft.darkTheme, onCheckedChange = { commitDraft(draft.copy(darkTheme = it)) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Reduced Motion", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = draft.reducedMotion, onCheckedChange = { commitDraft(draft.copy(reducedMotion = it)) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Full-Screen Incoming Calls", color = primaryText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = draft.fullScreenIncoming, onCheckedChange = { commitDraft(draft.copy(fullScreenIncoming = it)) })
                    }

                    Text("Default Outgoing SIM Policy", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SimPolicy.entries) { p ->
                            FilterChip(
                                selected = simPolicy == p,
                                onClick = { simRouter.setPolicy(p) },
                                label = { Text(p.name.replace("_", " "), fontSize = 10.sp) }
                            )
                        }
                    }
                    Text("No silent SIM fallback: if your chosen SIM is unavailable, calls are blocked with an explanation.", color = secondaryText, fontSize = 10.sp)

                    val sims = remember(simPolicy, isDefaultDialer) { simRouter.listSimAccounts() }
                    if (sims.isEmpty()) {
                        Text("No active SIM accounts visible (grant READ_PHONE_STATE permission).", color = secondaryText, fontSize = 11.sp)
                    } else {
                        sims.forEach { acc ->
                            Text("• ${acc.displayName}: ${acc.carrierName}${if (acc.available) " (Ready)" else " (Unavailable)"}", color = primaryText, fontSize = 11.sp)
                        }
                    }

                    if (auditLogs.isNotEmpty()) {
                        Text("Recent SIM Routing Audit (${auditLogs.size})", color = secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                        auditLogs.take(6).forEach { log ->
                            Text(
                                "${fmt.format(Date(log.timestampMillis))} · ${log.entryPoint.name} -> ${log.outcome} (${log.destinationNumber})",
                                color = secondaryText,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text("Missing Permissions: ${DialerRoleManager.missingPermissions(context).size}", color = secondaryText, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

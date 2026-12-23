package com.sonic.dialer2.ui.editor

import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.R
import com.sonic.dialer2.data.BackgroundKind
import com.sonic.dialer2.data.BackgroundSpec
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.EditorToolTarget
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.GradientKind
import com.sonic.dialer2.data.KeyframeSpec
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenLayoutSpec
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.data.SettingsSearchEntry
import com.sonic.dialer2.data.SettingsSearchIndex
import com.sonic.dialer2.data.ShapeKind
import com.sonic.dialer2.data.SurfaceMode
import com.sonic.dialer2.data.TextAlignKind
import com.sonic.dialer2.data.TextTransformKind
import com.sonic.dialer2.data.VibrationPatternKind
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.ui.shared.LOGICAL_CANVAS_W
import com.sonic.dialer2.ui.shared.ReusableBackgroundLayer
import com.sonic.dialer2.ui.shared.SharedLayoutRenderer
import com.sonic.dialer2.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BACKGROUND_SLOTS = listOf(
    "MAIN" to "Main App",
    "DIALPAD" to "Dialpad",
    "RECENTS" to "Recents",
    "CONTACTS" to "Contacts",
    "CONTACT_DETAILS" to "Contact Details",
    "INCOMING" to "Incoming",
    "OUTGOING" to "Outgoing",
    "ONGOING" to "Ongoing",
    "CUSTOMISE_CENTRE" to "Editor Studio"
)

private val IMPLEMENTED_FX = listOf(
    "47 offline animation presets (25 Combo + 22 Effects)",
    "Cubic-bezier & spring keyframe timeline interpolation",
    "Hardware blur & scrim overlays (Android 12+ RenderEffect)",
    "ColorMatrix filters (Brightness, Contrast, Saturation, Sepia, Grayscale)",
    "Linear & radial gradient fills, patterns & border glow",
    "Wipe, center reveal, glitch RGB shift, shatter burst & typewriter effects"
)

private val UNIMPLEMENTED_VIDEO_ENGINE_FX = listOf(
    "MP4 / video-track decoding & frame export",
    "Chroma key (green-screen removal)",
    "AI background removal / subject segmentation",
    "Optical-flow motion tracking & video stabilisation",
    "Speech-to-text auto captions"
)

/**
 * Full-Screen CapCut-Inspired Customise Centre (4 strict non-overlapping zones):
 *   1. Top Compact Toolbar (Screen switcher, Search, Undo/Redo, Zoom reset, Save & Apply)
 *   2. Max-Area Live Preview Canvas (pinch-to-zoom, pan, drag, rotate, resize, grid, safe guides)
 *   3. Collapsible Horizontal Multi-Track Timeline Bar (keyframes, scrub, play/pause)
 *   4. Contextual Slide-In Property Drawer + Scrollable Bottom Tool Strip (all 17 tools)
 */
@Composable
fun CustomiseCentreScreen(
    config: DialerLayoutConfig,
    isDefaultDialer: Boolean,
    onRequestDefaultDialer: () -> Unit,
    onSaveAndApply: (DialerLayoutConfig) -> Unit,
    onResetDefault: () -> Unit,
    onShowMessage: (String) -> Unit,
    onLaunchDemo: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as DialerApplication
    val assets by app.assetManager.assets.collectAsState()
    val themeLibrary by app.themeManager.library.collectAsState()
    val simPolicy by app.simRouter.policy.collectAsState()

    var draft by remember { mutableStateOf(config) }
    var undoStack by remember { mutableStateOf<List<DialerLayoutConfig>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<DialerLayoutConfig>>(emptyList()) }

    var activeScreenType by remember { mutableStateOf(ScreenType.DIALPAD) }
    var selectedElementId by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeTool by remember { mutableStateOf<EditorToolTarget?>(null) }
    var activeBgSlot by remember { mutableStateOf("DIALPAD") }
    var colourTarget by remember { mutableStateOf("Background") }

    var canvasZoom by remember { mutableFloatStateOf(1f) }
    var canvasPan by remember { mutableStateOf(Offset.Zero) }

    var playheadSec by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var timelineExpanded by remember { mutableStateOf(false) }

    var showSearchModal by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var saveThemeName by remember { mutableStateOf("") }

    // Sync when external reset happens
    LaunchedEffect(config.themeId, config.version) {
        if (undoStack.isEmpty()) draft = config
    }

    val currentScreen: ScreenLayoutSpec = draft.screens[activeScreenType] ?: draft.screens.values.first()
    val selectedElement: ElementSpec? = currentScreen.elements.firstOrNull { it.id == selectedElementId }
        ?: currentScreen.elements.firstOrNull()

    LaunchedEffect(activeScreenType) {
        if (currentScreen.elements.none { it.id == selectedElementId }) {
            selectedElementId = currentScreen.elements.firstOrNull()?.id
        }
        playheadSec = 0f
    }

    // Timeline playback loop
    LaunchedEffect(isPlaying, currentScreen.durationSec) {
        val dur = currentScreen.durationSec.coerceAtLeast(0.5f)
        while (isPlaying) {
            delay(24L)
            playheadSec = (playheadSec + 0.024f) % dur
        }
    }

    fun pushDraft(next: DialerLayoutConfig, recordUndo: Boolean = true) {
        if (recordUndo) {
            undoStack = (undoStack + draft).takeLast(25)
            redoStack = emptyList()
        }
        draft = next
    }

    fun updateCurrentScreen(recordUndo: Boolean = true, transform: (ScreenLayoutSpec) -> ScreenLayoutSpec) {
        val updated = transform(currentScreen)
        pushDraft(draft.copy(screens = draft.screens + (activeScreenType to updated)), recordUndo)
    }

    fun updateSelectedElement(recordUndo: Boolean = true, transform: (ElementSpec) -> ElementSpec) {
        val targetId = selectedElement?.id ?: return
        updateCurrentScreen(recordUndo) { scr ->
            scr.copy(elements = scr.elements.map { if (it.id == targetId) transform(it) else it })
        }
    }

    fun resolveBackgroundSlot(slot: String): BackgroundSpec {
        draft.screenBackgrounds[slot]?.let { return it }
        return when (slot) {
            "DIALPAD" -> draft.screens[ScreenType.DIALPAD]?.background ?: BackgroundSpec()
            "INCOMING" -> draft.screens[ScreenType.INCOMING]?.background ?: BackgroundSpec()
            "OUTGOING" -> draft.screens[ScreenType.OUTGOING]?.background ?: BackgroundSpec()
            "ONGOING" -> draft.screens[ScreenType.ONGOING]?.background ?: BackgroundSpec()
            else -> draft.screenBackgrounds["MAIN"] ?: BackgroundSpec(kind = BackgroundKind.SOLID, colorHex = draft.palette.backgroundHex)
        }
    }

    fun updateBackgroundSlot(slot: String, bg: BackgroundSpec) {
        val nextMap = draft.screenBackgrounds + (slot to bg)
        val nextScreens = when (slot) {
            "DIALPAD" -> draft.screens[ScreenType.DIALPAD]?.let { draft.screens + (ScreenType.DIALPAD to it.copy(background = bg)) } ?: draft.screens
            "INCOMING" -> draft.screens[ScreenType.INCOMING]?.let { draft.screens + (ScreenType.INCOMING to it.copy(background = bg)) } ?: draft.screens
            "OUTGOING" -> draft.screens[ScreenType.OUTGOING]?.let { draft.screens + (ScreenType.OUTGOING to it.copy(background = bg)) } ?: draft.screens
            "ONGOING" -> draft.screens[ScreenType.ONGOING]?.let { draft.screens + (ScreenType.ONGOING to it.copy(background = bg)) } ?: draft.screens
            else -> draft.screens
        }
        pushDraft(draft.copy(screenBackgrounds = nextMap, screens = nextScreens))
    }

    // Activity result launchers for SAF media/fonts/icons/themes
    val importFontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            app.assetManager.importFont(uri)
                .onSuccess { font ->
                    if (selectedElement != null) {
                        updateSelectedElement { it.copy(font = it.font.copy(fontFamilyId = font.id)) }
                    } else {
                        pushDraft(draft.copy(globalFontFamilyId = font.id))
                    }
                    onShowMessage("Imported font: ${font.displayName}")
                }
                .onFailure { onShowMessage("Font import failed: ${it.message}") }
        }
    }

    val importBgImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            app.assetManager.importImage(uri)
                .onSuccess { img ->
                    val imgUri = app.assetManager.resolveImageUri(img.id) ?: return@onSuccess
                    val cur = resolveBackgroundSlot(activeBgSlot)
                    updateBackgroundSlot(activeBgSlot, cur.copy(kind = BackgroundKind.IMAGE, imageUri = imgUri))
                    onShowMessage("Applied background to $activeBgSlot")
                }
                .onFailure { onShowMessage("Image import failed: ${it.message}") }
        }
    }

    val importElementImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            app.assetManager.importImage(uri)
                .onSuccess { img ->
                    val imgUri = app.assetManager.resolveImageUri(img.id) ?: return@onSuccess
                    updateSelectedElement { it.copy(imageUri = imgUri) }
                    onShowMessage("Applied image to ${selectedElement?.label ?: "element"}")
                }
                .onFailure { onShowMessage("Image import failed: ${it.message}") }
        }
    }

    val importIconLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            app.assetManager.importIcon(uri)
                .onSuccess { icon ->
                    val iconUri = app.assetManager.resolveImageUri(icon.id) ?: return@onSuccess
                    updateSelectedElement { it.copy(customIconUri = iconUri) }
                    onShowMessage("Applied custom icon")
                }
                .onFailure { onShowMessage("Icon import failed: ${it.message}") }
        }
    }

    val exportThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            app.themeManager.exportThemeZip(uri, draft)
                .onSuccess { bytes -> onShowMessage("Exported theme ZIP (${bytes / 1024} KB)") }
                .onFailure { onShowMessage("Theme export failed: ${it.message}") }
        }
    }

    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            app.themeManager.importThemeZip(uri)
                .onSuccess { saved ->
                    pushDraft(saved.config)
                    onShowMessage("Imported theme: ${saved.name}")
                }
                .onFailure { onShowMessage("Theme import failed: ${it.message}") }
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            pushDraft(draft.copy(soundHaptic = draft.soundHaptic.copy(customRingtoneUri = pickedUri?.toString())))
            onShowMessage("Updated ringtone reference.")
        }
    }

    val effectiveLow = draft.lowPerformanceMode ||
        draft.performanceProfile == PerformanceProfile.LOW_RAM ||
        draft.performanceProfile == PerformanceProfile.GAMING

    val studioBg = draft.screenBackgrounds["CUSTOMISE_CENTRE"]

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF040811))) {
        if (studioBg != null) {
            ReusableBackgroundLayer(
                bg = studioBg,
                darkTheme = draft.darkTheme,
                allowBlur = !effectiveLow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // ==================== ZONE 1: COMPACT TOP TOOLBAR ====================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE609101C))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScreenType.entries.forEach { st ->
                        val active = st == activeScreenType
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF1D4ED8) else Color(0xFF151F30))
                                .clickable {
                                    activeScreenType = st
                                    activeBgSlot = st.name
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = st.name.lowercase().replaceFirstChar { it.uppercase() },
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
                TextButton(onClick = { showSearchModal = true }) {
                    Text("Search", color = Color(0xFF93C5FD), fontSize = 11.sp)
                }
                TextButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        val prev = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                        redoStack = redoStack + draft
                        draft = prev
                    }
                ) { Text("Undo", color = if (undoStack.isNotEmpty()) Color.White else Color.Gray, fontSize = 11.sp) }
                TextButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        val next = redoStack.last()
                        redoStack = redoStack.dropLast(1)
                        undoStack = undoStack + draft
                        draft = next
                    }
                ) { Text("Redo", color = if (redoStack.isNotEmpty()) Color.White else Color.Gray, fontSize = 11.sp) }
                Button(
                    onClick = { onSaveAndApply(draft) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Apply", fontSize = 11.sp, color = Color.White)
                }
            }

            // ==================== ZONE 2: MAX-AREA LIVE CANVAS ====================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0x6602050A))
            ) {
                SharedLayoutRenderer(
                    screen = currentScreen,
                    timeSec = playheadSec,
                    darkTheme = draft.darkTheme,
                    lowPerformanceMode = draft.lowPerformanceMode,
                    performanceProfile = draft.performanceProfile,
                    reducedMotion = draft.reducedMotion,
                    assetManager = app.assetManager,
                    globalFontFamilyId = draft.globalFontFamilyId,
                    dialedNumber = "98765",
                    callerName = "Caller Preview",
                    phoneNumber = "+91 98765 43210",
                    statusText = if (activeScreenType == ScreenType.INCOMING) "Incoming call" else "00:42",
                    simBadgeText = if (simPolicy == SimPolicy.SIM_2) "SIM 2" else "SIM 1",
                    durationText = "00:42",
                    editorMode = true,
                    showGrid = draft.showGrid,
                    showSafeGuides = draft.showSafeGuides,
                    snapToGrid = draft.snapToGrid,
                    canvasZoom = canvasZoom,
                    canvasPanOffset = canvasPan,
                    selectedElementId = selectedElement?.id,
                    selectedIds = selectedIds,
                    onSelectElement = { id -> selectedElementId = id },
                    onCanvasTransform = { zoomDelta, panDelta ->
                        canvasZoom = (canvasZoom * zoomDelta).coerceIn(0.6f, 2.5f)
                        canvasPan = Offset(canvasPan.x + panDelta.x, canvasPan.y + panDelta.y)
                    },
                    onDragElement = { id, dx, dy ->
                        val step = if (draft.snapToGrid) 4f else 1f
                        updateCurrentScreen(recordUndo = false) { scr ->
                            scr.copy(elements = scr.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    val nx = (((el.x + dx) / step).roundToInt() * step).coerceIn(0f, LOGICAL_CANVAS_W - 24f)
                                    val ny = (((el.y + dy) / step).roundToInt() * step).coerceIn(0f, 776f)
                                    el.copy(x = nx, y = ny)
                                } else el
                            })
                        }
                    },
                    onElementTransform = { id, zoom, rotDelta, pan ->
                        updateCurrentScreen(recordUndo = false) { scr ->
                            scr.copy(elements = scr.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(
                                        x = (el.x + pan.x).coerceIn(0f, LOGICAL_CANVAS_W - 20f),
                                        y = (el.y + pan.y).coerceIn(0f, 780f),
                                        width = (el.width * zoom).coerceIn(28f, LOGICAL_CANVAS_W),
                                        height = (el.height * zoom).coerceIn(24f, 400f),
                                        rotation = (el.rotation + rotDelta).coerceIn(-180f, 180f)
                                    )
                                } else el
                            })
                        }
                    },
                    onResizeElement = { id, dw, dh ->
                        updateCurrentScreen(recordUndo = false) { scr ->
                            scr.copy(elements = scr.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(
                                        width = (el.width + dw).coerceIn(28f, LOGICAL_CANVAS_W),
                                        height = (el.height + dh).coerceIn(24f, 420f)
                                    )
                                } else el
                            })
                        }
                    },
                    onRotateElement = { id, dDeg ->
                        updateCurrentScreen(recordUndo = false) { scr ->
                            scr.copy(elements = scr.elements.map { el ->
                                if (el.id == id && !el.locked) {
                                    el.copy(rotation = (el.rotation + dDeg).coerceIn(-180f, 180f))
                                } else el
                            })
                        }
                    }
                )

                // Lightweight canvas corner pill (zoom reset + quick selected chip)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB809101C))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedElement?.label ?: "No layer",
                        color = Color(0xFF93C5FD),
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                    if (canvasZoom != 1f || canvasPan != Offset.Zero) {
                        Text(
                            text = "${(canvasZoom * 100).roundToInt()}% · Reset",
                            color = Color(0xFFFCD34D),
                            fontSize = 10.sp,
                            modifier = Modifier.clickable {
                                canvasZoom = 1f
                                canvasPan = Offset.Zero
                            }
                        )
                    }
                }
            }

            // ==================== ZONE 3: COLLAPSIBLE MULTI-TRACK TIMELINE ====================
            EditorTimelineBar(
                elements = currentScreen.elements,
                selectedElementId = selectedElement?.id,
                durationSec = currentScreen.durationSec,
                playheadSec = playheadSec,
                isPlaying = isPlaying,
                expanded = timelineExpanded,
                onToggleExpanded = { timelineExpanded = !timelineExpanded },
                onTogglePlay = { isPlaying = !isPlaying },
                onSeek = { playheadSec = it; isPlaying = false },
                onSelectElement = { selectedElementId = it },
                onAddKeyframe = {
                    val el = selectedElement ?: return@EditorTimelineBar
                    val kf = KeyframeSpec(
                        id = "kf_${System.currentTimeMillis()}",
                        timeSec = playheadSec,
                        opacity = el.opacity,
                        rotation = el.rotation,
                        easing = el.animation.easing
                    )
                    updateSelectedElement { cur ->
                        cur.copy(keyframes = (cur.keyframes + kf).sortedBy { it.timeSec })
                    }
                    onShowMessage("Added keyframe at ${"%.2f".format(playheadSec)}s")
                },
                onDuplicateElement = {
                    val src = selectedElement ?: return@EditorTimelineBar
                    if (src.isProtected) {
                        onShowMessage("Protected call action cannot be duplicated.")
                        return@EditorTimelineBar
                    }
                    val dup = src.copy(
                        id = "${src.kind.name.lowercase()}_${System.currentTimeMillis() % 100000}",
                        label = "${src.label} Copy",
                        x = (src.x + 14f).coerceAtMost(LOGICAL_CANVAS_W - 40f),
                        y = (src.y + 14f).coerceAtMost(740f),
                        zIndex = (currentScreen.elements.maxOfOrNull { it.zIndex } ?: 10) + 1
                    )
                    updateCurrentScreen { it.copy(elements = it.elements + dup) }
                    selectedElementId = dup.id
                    onShowMessage("Duplicated ${src.label}")
                }
            )

            // ==================== ZONE 4A: CONTEXTUAL SLIDE-IN DRAWER ====================
            AnimatedVisibility(
                visible = activeTool != null,
                enter = expandVertically(expandFrom = Alignment.Bottom),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                val tool = activeTool ?: return@AnimatedVisibility
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .background(Color(0xF50A111D))
                        .border(1.dp, Color(0x28FFFFFF))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0E1726))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tool.label,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { activeTool = null }) {
                            Text("Close", color = Color(0xFF93C5FD), fontSize = 11.sp)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (tool) {
                            EditorToolTarget.LAYOUT -> {
                                val el = selectedElement
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = draft.showGrid, onClick = { pushDraft(draft.copy(showGrid = !draft.showGrid)) }, label = { Text("Grid", fontSize = 10.sp) })
                                    FilterChip(selected = draft.snapToGrid, onClick = { pushDraft(draft.copy(snapToGrid = !draft.snapToGrid)) }, label = { Text("Snap", fontSize = 10.sp) })
                                    FilterChip(selected = draft.showSafeGuides, onClick = { pushDraft(draft.copy(showSafeGuides = !draft.showSafeGuides)) }, label = { Text("Guides", fontSize = 10.sp) })
                                    if (el != null) {
                                        OutlinedButton(onClick = {
                                            updateSelectedElement { it.copy(x = (LOGICAL_CANVAS_W - it.width) / 2f) }
                                        }) { Text("Center X", fontSize = 10.sp) }
                                    }
                                }
                                if (el != null) {
                                    SliderRow("X: ${el.x.roundToInt()}", el.x, 0f..340f) { v -> updateSelectedElement(false) { it.copy(x = v) } }
                                    SliderRow("Y: ${el.y.roundToInt()}", el.y, 0f..760f) { v -> updateSelectedElement(false) { it.copy(y = v) } }
                                    SliderRow("Width: ${el.width.roundToInt()}", el.width, 28f..360f) { v -> updateSelectedElement(false) { it.copy(width = v) } }
                                    SliderRow("Height: ${el.height.roundToInt()}", el.height, 24f..320f) { v -> updateSelectedElement(false) { it.copy(height = v) } }
                                    SliderRow("Corner: ${el.cornerRadius.roundToInt()}dp", el.cornerRadius, 0f..60f) { v -> updateSelectedElement(false) { it.copy(cornerRadius = v) } }
                                    SliderRow("Padding: ${el.paddingDp.roundToInt()}dp", el.paddingDp, 0f..24f) { v -> updateSelectedElement(false) { it.copy(paddingDp = v) } }
                                    SliderRow("Margin: ${el.marginDp.roundToInt()}dp", el.marginDp, 0f..24f) { v -> updateSelectedElement(false) { it.copy(marginDp = v) } }
                                    SliderRow("Rotate: ${el.rotation.roundToInt()}°", el.rotation, -180f..180f) { v -> updateSelectedElement(false) { it.copy(rotation = v) } }
                                    SliderRow("Opacity: ${(el.opacity * 100).roundToInt()}%", el.opacity, 0.1f..1f) { v -> updateSelectedElement(false) { it.copy(opacity = v) } }
                                } else {
                                    Text("Select an element on the canvas to adjust geometry.", color = Color.Gray, fontSize = 11.sp)
                                }
                            }

                            EditorToolTarget.BACKGROUND -> {
                                val bg = resolveBackgroundSlot(activeBgSlot)
                                Text("Screen Slot (independent per-screen backgrounds)", color = Color.LightGray, fontSize = 11.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BACKGROUND_SLOTS) { (slotKey, slotLabel) ->
                                        FilterChip(
                                            selected = activeBgSlot == slotKey,
                                            onClick = { activeBgSlot = slotKey },
                                            label = { Text(slotLabel, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BackgroundKind.entries) { kind ->
                                        FilterChip(
                                            selected = bg.kind == kind,
                                            onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(kind = kind)) },
                                            label = { Text(kind.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(onClick = { importBgImageLauncher.launch(arrayOf("image/*")) }) {
                                        Text("Pick Photo", fontSize = 11.sp)
                                    }
                                    OutlinedButton(onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk")) }) {
                                        Text("Alpine", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(kind = BackgroundKind.IMAGE, imageUri = "res://mist_glass")) }) {
                                        Text("Mist", fontSize = 10.sp)
                                    }
                                }
                                SliderRow("Scrim ${(bg.scrimAlpha * 100).roundToInt()}%", bg.scrimAlpha, 0f..0.92f) { updateBackgroundSlot(activeBgSlot, bg.copy(scrimAlpha = it)) }
                                SliderRow("Blur ${bg.blurDp.roundToInt()}dp", bg.blurDp, 0f..25f) { updateBackgroundSlot(activeBgSlot, bg.copy(blurDp = it)) }
                                SliderRow("Zoom ${"%.2f".format(bg.zoom)}x", bg.zoom, 0.8f..2.5f) { updateBackgroundSlot(activeBgSlot, bg.copy(zoom = it)) }
                                SliderRow("Brightness ${"%.2f".format(bg.brightness)}", bg.brightness, -0.6f..0.6f) { updateBackgroundSlot(activeBgSlot, bg.copy(brightness = it)) }
                                SliderRow("Contrast ${"%.2f".format(bg.contrast)}", bg.contrast, 0.5f..1.8f) { updateBackgroundSlot(activeBgSlot, bg.copy(contrast = it)) }
                                SliderRow("Saturation ${"%.2f".format(bg.saturation)}", bg.saturation, 0f..2f) { updateBackgroundSlot(activeBgSlot, bg.copy(saturation = it)) }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = bg.grayscale, onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(grayscale = !bg.grayscale)) }, label = { Text("Grayscale", fontSize = 10.sp) })
                                    FilterChip(selected = bg.sepia, onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(sepia = !bg.sepia)) }, label = { Text("Sepia", fontSize = 10.sp) })
                                    FilterChip(selected = bg.flipHorizontal, onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(flipHorizontal = !bg.flipHorizontal)) }, label = { Text("Flip X", fontSize = 10.sp) })
                                    FilterChip(selected = bg.flipVertical, onClick = { updateBackgroundSlot(activeBgSlot, bg.copy(flipVertical = !bg.flipVertical)) }, label = { Text("Flip Y", fontSize = 10.sp) })
                                }
                            }

                            EditorToolTarget.COLOUR -> {
                                val el = selectedElement
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Background", "Text", "Border", "Accent").forEach { tgt ->
                                        item { FilterChip(selected = colourTarget == tgt, onClick = { colourTarget = tgt }, label = { Text(tgt, fontSize = 10.sp) }) }
                                    }
                                }
                                val initialHex = when (colourTarget) {
                                    "Text" -> el?.textHex ?: draft.palette.textPrimaryHex
                                    "Border" -> el?.borderColorHex ?: "#40FFFFFF"
                                    "Accent" -> draft.palette.accentHex
                                    else -> el?.backgroundHex ?: draft.palette.surfaceHex
                                }
                                ColourStudioPanel(
                                    targetLabel = if (colourTarget == "Accent") "Global Accent" else "${el?.label ?: "Screen"} · $colourTarget",
                                    initialHex = initialHex,
                                    palette = draft.palette,
                                    gradientKind = el?.gradientKind ?: GradientKind.NONE,
                                    gradientEndHex = el?.gradientEndHex,
                                    gradientAngle = el?.gradientAngle ?: 135f,
                                    onApplyHex = { hex ->
                                        when (colourTarget) {
                                            "Accent" -> pushDraft(draft.copy(palette = draft.palette.copy(accentHex = hex)))
                                            "Text" -> updateSelectedElement { it.copy(textHex = hex) }
                                            "Border" -> updateSelectedElement { it.copy(borderColorHex = hex) }
                                            else -> updateSelectedElement { it.copy(backgroundHex = hex) }
                                        }
                                    },
                                    onApplyGradient = { gk, endHex, angle ->
                                        updateSelectedElement { it.copy(gradientKind = gk, gradientEndHex = endHex, gradientAngle = angle) }
                                    },
                                    onUpdatePalette = { p -> pushDraft(draft.copy(palette = p)) }
                                )
                            }

                            EditorToolTarget.FONT -> {
                                val el = selectedElement
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { importFontLauncher.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream")) }) {
                                        Text("Import TTF/OTF", fontSize = 11.sp)
                                    }
                                    if (el != null) {
                                        OutlinedButton(onClick = {
                                            pushDraft(draft.copy(globalFontFamilyId = el.font.fontFamilyId))
                                            onShowMessage("Applied font globally.")
                                        }) { Text("Apply Global", fontSize = 10.sp) }
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val builtins = listOf("system" to "System", "sans" to "Sans", "serif" to "Serif", "mono" to "Mono")
                                    items(builtins) { (id, label) ->
                                        FilterChip(
                                            selected = (el?.font?.fontFamilyId ?: draft.globalFontFamilyId) == id,
                                            onClick = {
                                                if (el != null) updateSelectedElement { it.copy(font = it.font.copy(fontFamilyId = id)) }
                                                else pushDraft(draft.copy(globalFontFamilyId = id))
                                            },
                                            label = { Text(label, fontSize = 10.sp) }
                                        )
                                    }
                                    items(assets.filter { it.kind == com.sonic.dialer2.data.AssetKind.FONT }) { font ->
                                        FilterChip(
                                            selected = el?.font?.fontFamilyId == font.id,
                                            onClick = { updateSelectedElement { it.copy(font = it.font.copy(fontFamilyId = font.id)) } },
                                            label = { Text(font.displayName.take(14), fontSize = 10.sp) }
                                        )
                                    }
                                }
                                if (el != null) {
                                    SliderRow("Size: ${el.fontSizeSp.roundToInt()}sp", el.fontSizeSp, 9f..48f) { v -> updateSelectedElement(false) { it.copy(fontSizeSp = v) } }
                                    SliderRow("Weight: ${el.font.weight}", el.font.weight.toFloat(), 100f..900f) { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(weight = v.roundToInt())) } }
                                    SliderRow("Letter spacing: ${"%.1f".format(el.font.letterSpacingSp)}sp", el.font.letterSpacingSp, -1f..8f) { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(letterSpacingSp = v)) } }
                                    SliderRow("Shadow: ${el.font.shadowRadius.roundToInt()}", el.font.shadowRadius, 0f..14f) { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(shadowRadius = v)) } }
                                    SliderRow("Stroke width: ${"%.1f".format(el.font.strokeWidthDp)}dp", el.font.strokeWidthDp, 0f..4f) { v -> updateSelectedElement(false) { it.copy(font = it.font.copy(strokeWidthDp = v)) } }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(selected = el.font.italic, onClick = { updateSelectedElement { it.copy(font = it.font.copy(italic = !it.font.italic)) } }, label = { Text("Italic", fontSize = 10.sp) })
                                        FilterChip(
                                            selected = !el.font.textBgHex.isNullOrBlank(),
                                            onClick = {
                                                updateSelectedElement {
                                                    it.copy(font = it.font.copy(textBgHex = if (it.font.textBgHex.isNullOrBlank()) "#80000000" else null))
                                                }
                                            },
                                            label = { Text("Text Pill BG", fontSize = 10.sp) }
                                        )
                                        TextAlignKind.entries.forEach { al ->
                                            FilterChip(selected = el.font.textAlign == al, onClick = { updateSelectedElement { it.copy(font = it.font.copy(textAlign = al)) } }, label = { Text(al.name.take(1), fontSize = 10.sp) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextTransformKind.entries.forEach { tt ->
                                            FilterChip(selected = el.font.textTransform == tt, onClick = { updateSelectedElement { it.copy(font = it.font.copy(textTransform = tt)) } }, label = { Text(tt.name.lowercase(), fontSize = 10.sp) })
                                        }
                                    }
                                }
                            }

                            EditorToolTarget.PHOTO -> {
                                Text("Attach photos to the active screen background or selected layer.", color = Color.LightGray, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { importBgImageLauncher.launch(arrayOf("image/*")) }) { Text("Screen Wallpaper", fontSize = 11.sp) }
                                    OutlinedButton(enabled = selectedElement != null, onClick = { importElementImageLauncher.launch(arrayOf("image/*")) }) {
                                        Text("Layer Photo", fontSize = 11.sp)
                                    }
                                }
                                if (selectedElement?.imageUri != null) {
                                    TextButton(onClick = { updateSelectedElement { it.copy(imageUri = null) } }) {
                                        Text("Remove image from ${selectedElement.label}", color = Color(0xFFF87171), fontSize = 11.sp)
                                    }
                                }
                            }

                            EditorToolTarget.ICONS -> {
                                val el = selectedElement
                                if (el != null) {
                                    Text("Shape & Border · ${el.label}", color = Color.LightGray, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ShapeKind.entries.forEach { sk ->
                                            FilterChip(selected = el.shape == sk, onClick = { updateSelectedElement { it.copy(shape = sk) } }, label = { Text(sk.name.lowercase(), fontSize = 10.sp) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SurfaceMode.entries.forEach { sm ->
                                            FilterChip(selected = el.surfaceMode == sm, onClick = { updateSelectedElement { it.copy(surfaceMode = sm) } }, label = { Text(sm.name.lowercase().replace("_", " "), fontSize = 10.sp) })
                                        }
                                    }
                                    SliderRow("Border: ${"%.1f".format(el.borderWidthDp)}dp", el.borderWidthDp, 0f..5f) { v -> updateSelectedElement(false) { it.copy(borderWidthDp = v) } }
                                    Button(onClick = { importIconLauncher.launch(arrayOf("image/png", "image/webp", "image/jpeg")) }) {
                                        Text("Import Custom Icon", fontSize = 11.sp)
                                    }
                                } else {
                                    Text("Select a button or element to customize shape & icon.", color = Color.Gray, fontSize = 11.sp)
                                }
                            }

                            EditorToolTarget.LAYERS -> {
                                val ordered = currentScreen.elements.sortedByDescending { it.zIndex }
                                ordered.forEach { el ->
                                    val isSel = el.id == selectedElement?.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) Color(0xFF172C48) else Color(0xFF0E1624))
                                            .clickable { selectedElementId = el.id }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (el.locked) "[L] ${el.label}" else el.label,
                                            color = if (el.visible) Color.White else Color.Gray,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            if (el.id in selectedIds) "✓" else "+",
                                            color = Color(0xFF93C5FD),
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable {
                                                selectedIds = if (el.id in selectedIds) selectedIds - el.id else selectedIds + el.id
                                            }.padding(horizontal = 4.dp)
                                        )
                                        Text(
                                            if (el.visible) "Hide" else "Show",
                                            color = Color.LightGray,
                                            fontSize = 10.sp,
                                            modifier = Modifier.clickable {
                                                updateCurrentScreen { scr ->
                                                    scr.copy(elements = scr.elements.map { if (it.id == el.id) it.copy(visible = !it.visible) else it })
                                                }
                                            }.padding(horizontal = 4.dp)
                                        )
                                        Text(
                                            if (el.locked) "Unlock" else "Lock",
                                            color = Color(0xFFFCD34D),
                                            fontSize = 10.sp,
                                            modifier = Modifier.clickable {
                                                updateCurrentScreen { scr ->
                                                    scr.copy(elements = scr.elements.map { if (it.id == el.id) it.copy(locked = !it.locked) else it })
                                                }
                                            }.padding(horizontal = 4.dp)
                                        )
                                        Text(
                                            "↑",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable {
                                                updateCurrentScreen { scr ->
                                                    scr.copy(elements = scr.elements.map { if (it.id == el.id) it.copy(zIndex = it.zIndex + 2) else it })
                                                }
                                            }.padding(horizontal = 4.dp)
                                        )
                                        if (!el.isProtected) {
                                            Text(
                                                "Del",
                                                color = Color(0xFFF87171),
                                                fontSize = 10.sp,
                                                modifier = Modifier.clickable {
                                                    updateCurrentScreen { scr -> scr.copy(elements = scr.elements.filterNot { it.id == el.id }) }
                                                }.padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            EditorToolTarget.ANIMATE -> {
                                val el = selectedElement
                                if (el != null) {
                                    AnimationStudioPanel(
                                        element = el,
                                        screenDurationSec = currentScreen.durationSec,
                                        playhead = playheadSec,
                                        onPlayheadChange = { playheadSec = it; isPlaying = false },
                                        onUpdateElement = { patch -> updateSelectedElement(transform = patch) }
                                    )
                                } else {
                                    Text("Select an element to assign animations.", color = Color.Gray, fontSize = 11.sp)
                                }
                            }

                            EditorToolTarget.KEYFRAMES -> {
                                val el = selectedElement
                                Text("Screen Duration: ${"%.1f".format(currentScreen.durationSec)}s", color = Color.LightGray, fontSize = 11.sp)
                                Slider(
                                    value = currentScreen.durationSec,
                                    onValueChange = { d -> updateCurrentScreen(false) { it.copy(durationSec = d) } },
                                    valueRange = 0.8f..6.0f
                                )
                                if (el != null) {
                                    Text("${el.label} has ${el.keyframes.size} keyframes. Use the timeline bar above to scrub and drop diamonds.", color = Color.LightGray, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val kf = KeyframeSpec(id = "kf_${System.currentTimeMillis()}", timeSec = playheadSec, easing = el.animation.easing)
                                            updateSelectedElement { it.copy(keyframes = (it.keyframes + kf).sortedBy { k -> k.timeSec }) }
                                        }) { Text("+ Keyframe Here", fontSize = 11.sp) }
                                        OutlinedButton(
                                            enabled = el.keyframes.isNotEmpty(),
                                            onClick = { updateSelectedElement { it.copy(keyframes = emptyList()) } }
                                        ) { Text("Clear Keys", fontSize = 11.sp) }
                                    }
                                }
                            }

                            EditorToolTarget.EFFECTS -> {
                                Text("Implemented Compose / Canvas FX", color = Color(0xFF4ADE80), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                IMPLEMENTED_FX.forEach { item ->
                                    Text("• $item", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Not Implemented (Requires Full Video Engine / ML)", color = Color(0xFFFBBF24), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                UNIMPLEMENTED_VIDEO_ENGINE_FX.forEach { item ->
                                    Text("• $item", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                }
                            }

                            EditorToolTarget.THEMES -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = saveThemeName,
                                        onValueChange = { saveThemeName = it },
                                        label = { Text("Theme name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        app.themeManager.saveTheme(saveThemeName.ifBlank { "My Theme" }, draft)
                                        saveThemeName = ""
                                        onShowMessage("Saved theme to library.")
                                    }) { Text("Save", fontSize = 11.sp) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { exportThemeLauncher.launch("dialer2-theme.zip") }) { Text("Export ZIP", fontSize = 11.sp) }
                                    OutlinedButton(onClick = { importThemeLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Import ZIP", fontSize = 11.sp) }
                                }
                                themeLibrary.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF0E1624))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text(if (item.isBuiltIn) "Built-in · ${item.category}" else "Custom", color = Color.Gray, fontSize = 10.sp)
                                        }
                                        TextButton(onClick = { pushDraft(item.config); onShowMessage("Loaded ${item.name}") }) {
                                            Text("Load", fontSize = 11.sp)
                                        }
                                        if (!item.isBuiltIn) {
                                            TextButton(onClick = { app.themeManager.deleteTheme(item.id) }) {
                                                Text("Del", color = Color(0xFFF87171), fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            EditorToolTarget.SOUND -> {
                                val sh = draft.soundHaptic
                                SwitchRow("Keypad DTMF tones", sh.keypadSoundEnabled) { pushDraft(draft.copy(soundHaptic = sh.copy(keypadSoundEnabled = it))) }
                                SwitchRow("Button click sounds", sh.buttonSoundEnabled) { pushDraft(draft.copy(soundHaptic = sh.copy(buttonSoundEnabled = it))) }
                                SwitchRow("Vibration feedback", sh.vibrationEnabled) { pushDraft(draft.copy(soundHaptic = sh.copy(vibrationEnabled = it))) }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VibrationPatternKind.entries.forEach { vp ->
                                        FilterChip(
                                            selected = sh.vibrationPattern == vp,
                                            onClick = { pushDraft(draft.copy(soundHaptic = sh.copy(vibrationPattern = vp))) },
                                            label = { Text(vp.name.lowercase(), fontSize = 10.sp) }
                                        )
                                    }
                                }
                                SliderRow("Haptic Intensity: ${(sh.hapticIntensity * 100).roundToInt()}%", sh.hapticIntensity, 0.1f..1f) {
                                    pushDraft(draft.copy(soundHaptic = sh.copy(hapticIntensity = it)), false)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { app.soundHaptic.triggerHaptic(sh); app.soundHaptic.playKeyTone("5", sh) }) { Text("Test", fontSize = 11.sp) }
                                    OutlinedButton(onClick = {
                                        ringtonePickerLauncher.launch(app.soundHaptic.buildRingtonePickerIntent(sh.customRingtoneUri, isNotification = false))
                                    }) { Text("Pick Ringtone", fontSize = 11.sp) }
                                }
                            }

                            EditorToolTarget.SIM -> {
                                Text(
                                    if (isDefaultDialer) "Dialer 2.0 is currently the default Phone app." else "Set Dialer 2.0 as default Phone app for live call screens & Gaming Mode.",
                                    color = if (isDefaultDialer) Color(0xFF4ADE80) else Color(0xFFFCD34D),
                                    fontSize = 11.sp
                                )
                                if (!isDefaultDialer) {
                                    Button(onClick = onRequestDefaultDialer) { Text("Set as Default Dialer", fontSize = 11.sp) }
                                }
                                Text("Outgoing SIM Policy", color = Color.LightGray, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SimPolicy.entries.forEach { sp ->
                                        FilterChip(
                                            selected = simPolicy == sp,
                                            onClick = { app.simRouter.setPolicy(sp) },
                                            label = { Text(sp.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                                        )
                                    }
                                }
                                SwitchRow("Full-screen incoming calls (when not gaming)", draft.fullScreenIncoming) {
                                    pushDraft(draft.copy(fullScreenIncoming = it))
                                }
                            }

                            EditorToolTarget.GAMING -> {
                                GamingModePanel(gamingMode = app.gamingMode, onShowMessage = onShowMessage)
                            }

                            EditorToolTarget.ISLAND -> {
                                IslandEditorPanel(
                                    config = draft.dynamicIsland,
                                    onChange = { nextIsland -> pushDraft(draft.copy(dynamicIsland = nextIsland), recordUndo = false) }
                                )
                            }

                            EditorToolTarget.DEMO -> {
                                Text("Preview the exact live call screens and Dynamic Island without placing a real call.", color = Color.LightGray, fontSize = 11.sp)
                                Button(onClick = onLaunchDemo) {
                                    Text("Launch Demo Call Simulator", fontSize = 11.5.sp)
                                }
                            }

                            EditorToolTarget.MARKET -> {
                                Text("Offline Local Catalogue (remote online backend not configured).", color = Color(0xFFFCD34D), fontSize = 10.5.sp)
                                com.sonic.dialer2.data.LocalCatalogue.packs.forEach { pack ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0E1624))
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(pack.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                                            Text("${pack.kind.label} · ${pack.sizeKb} KB · ${pack.description}", color = Color(0xFF94A3B8), fontSize = 9.5.sp, maxLines = 2)
                                        }
                                        TextButton(onClick = {
                                            pushDraft(pack.applyToConfig(draft))
                                            onShowMessage("Applied ${pack.name}")
                                        }) { Text("Apply", fontSize = 11.sp) }
                                    }
                                }
                            }

                            EditorToolTarget.PROJECT -> {
                                ProjectUpdatePanel(projectWorkspace = app.projectWorkspace, onShowMessage = onShowMessage)
                            }

                            EditorToolTarget.PERFORMANCE -> {
                                Text("Profile (tuned for Realme 8 5G · 4 GB RAM)", color = Color.LightGray, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PerformanceProfile.entries.forEach { pp ->
                                        FilterChip(
                                            selected = draft.performanceProfile == pp,
                                            onClick = { pushDraft(draft.copy(performanceProfile = pp)) },
                                            label = { Text(pp.name.replace("_", " "), fontSize = 10.sp) }
                                        )
                                    }
                                }
                                SwitchRow("Dark theme", draft.darkTheme) { pushDraft(draft.copy(darkTheme = it)) }
                                SwitchRow("Low performance mode", draft.lowPerformanceMode) { pushDraft(draft.copy(lowPerformanceMode = it)) }
                                SwitchRow("Reduced motion", draft.reducedMotion) { pushDraft(draft.copy(reducedMotion = it)) }
                            }

                            EditorToolTarget.SYSTEM -> {
                                SwitchRow("Autosave edits", draft.autosaveEnabled) { pushDraft(draft.copy(autosaveEnabled = it)) }
                                SwitchRow("Show alignment grid", draft.showGrid) { pushDraft(draft.copy(showGrid = it)) }
                                SwitchRow("Show safe-area guides", draft.showSafeGuides) { pushDraft(draft.copy(showSafeGuides = it)) }
                                OutlinedButton(onClick = {
                                    undoStack = emptyList()
                                    redoStack = emptyList()
                                    onResetDefault()
                                }) {
                                    Text("Restore Factory Default Layout", color = Color(0xFFF87171), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            // ==================== ZONE 4B: SCROLLABLE BOTTOM TOOL STRIP ====================
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070D18))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(EditorToolTarget.entries) { tool ->
                    val selected = activeTool == tool
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color(0xFF1D4ED8) else Color(0xFF111927))
                            .border(1.dp, if (selected) Color(0xFF60A5FA) else Color(0x1EFFFFFF), RoundedCornerShape(10.dp))
                            .clickable { activeTool = if (selected) null else tool }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = tool.label,
                            color = if (selected) Color.White else Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Settings Search Modal
        if (showSearchModal) {
            val matches = remember(searchQuery) { SettingsSearchIndex.search(searchQuery) }
            AlertDialog(
                onDismissRequest = { showSearchModal = false },
                containerColor = Color(0xFF0E1624),
                title = { Text("Search Customise & Settings", color = Color.White, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Type e.g. gaming, font, recents, apk") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(matches, key = { it.id }) { entry: SettingsSearchEntry ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF141E30))
                                        .clickable {
                                            entry.screenType?.let { activeScreenType = it }
                                            entry.backgroundSlot?.let { activeBgSlot = it }
                                            activeTool = entry.target
                                            showSearchModal = false
                                        }
                                        .padding(10.dp)
                                ) {
                                    Text(entry.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text("${entry.target.label} · ${entry.subtitle}", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSearchModal = false }) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, color = Color.LightGray, fontSize = 10.5.sp)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, modifier = Modifier.height(26.dp))
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

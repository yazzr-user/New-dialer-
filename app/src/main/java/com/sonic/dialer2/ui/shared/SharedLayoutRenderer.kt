package com.sonic.dialer2.ui.shared

import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sonic.dialer2.R
import com.sonic.dialer2.animation.AnimationEvaluator
import com.sonic.dialer2.data.AssetManager
import com.sonic.dialer2.data.BackgroundKind
import com.sonic.dialer2.data.BackgroundSpec
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.GradientKind
import com.sonic.dialer2.data.InterpolatedMotion
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenLayoutSpec
import com.sonic.dialer2.data.ShapeKind
import com.sonic.dialer2.data.SurfaceMode
import com.sonic.dialer2.data.TextAlignKind
import com.sonic.dialer2.data.TextTransformKind
import com.sonic.dialer2.ui.theme.parseHexColor
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

const val LOGICAL_CANVAS_W = 360f
const val LOGICAL_CANVAS_H = 800f
private const val LOGICAL_W = LOGICAL_CANVAS_W
private const val LOGICAL_H = LOGICAL_CANVAS_H

private fun applyTextTransform(input: String, transform: TextTransformKind): String = when (transform) {
    TextTransformKind.NONE -> input
    TextTransformKind.UPPER -> input.uppercase()
    TextTransformKind.LOWER -> input.lowercase()
    TextTransformKind.TITLE -> input.split(" ").joinToString(" ") { w ->
        w.lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun makeColorMatrixFilter(bg: BackgroundSpec): ColorFilter? {
    val needsFilter = bg.grayscale || bg.sepia || bg.brightness != 0f || bg.contrast != 1f || bg.saturation != 1f
    if (!needsFilter) return null
    val matrix = ColorMatrix()
    if (bg.grayscale) {
        matrix.setToSaturation(0f)
    } else if (bg.saturation != 1f) {
        matrix.setToSaturation(bg.saturation.coerceIn(0f, 2f))
    }
    if (bg.sepia) {
        val sepia = ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.timesAssign(sepia)
    }
    val c = bg.contrast.coerceIn(0.4f, 2.2f)
    val b = bg.brightness.coerceIn(-1f, 1f) * 255f
    if (c != 1f || b != 0f) {
        val t = (1f - c) * 128f + b
        val bc = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.timesAssign(bc)
    }
    return ColorFilter.colorMatrix(matrix)
}

private fun makeBrush(primary: Color, kind: GradientKind, endHex: String?, angleDeg: Float): Brush? {
    if (kind == GradientKind.NONE || endHex.isNullOrBlank()) return null
    val end = parseHexColor(endHex, primary)
    return if (kind == GradientKind.RADIAL) {
        Brush.radialGradient(listOf(primary, end))
    } else {
        val rad = angleDeg * PI / 180.0
        val dx = (cos(rad) * 400).toFloat()
        val dy = (sin(rad) * 400).toFloat()
        Brush.linearGradient(listOf(primary, end), start = Offset.Zero, end = Offset(dx.coerceAtLeast(1f), dy.coerceAtLeast(1f)))
    }
}

/**
 * SINGLE SHARED RENDERER (Jetpack Compose)
 * Used identically by:
 *   1. Customise Centre interactive canvas (with selection handles, resize, rotate, grid, safe guides)
 *   2. Main Classic Dialpad screen
 *   3. InCallActivity Incoming / Outgoing / Ongoing screens
 */
@Composable
fun SharedLayoutRenderer(
    screen: ScreenLayoutSpec,
    timeSec: Float,
    darkTheme: Boolean,
    lowPerformanceMode: Boolean,
    modifier: Modifier = Modifier,
    performanceProfile: PerformanceProfile = if (lowPerformanceMode) PerformanceProfile.LOW_RAM else PerformanceProfile.BALANCED,
    reducedMotion: Boolean = false,
    assetManager: AssetManager? = null,
    globalFontFamilyId: String = "system",
    dialedNumber: String = "",
    callerName: String = "",
    phoneNumber: String = "",
    statusText: String = "",
    simBadgeText: String = "SIM",
    durationText: String = "00:00",
    photoUri: String? = null,
    isMuted: Boolean = false,
    isSpeakerOn: Boolean = false,
    isBluetoothOn: Boolean = false,
    isHeld: Boolean = false,
    showBackground: Boolean = true,
    onDialKey: (String) -> Unit = {},
    onDeleteDigit: () -> Unit = {},
    onElementAction: (String) -> Unit = {},
    editorMode: Boolean = false,
    showGrid: Boolean = false,
    showSafeGuides: Boolean = false,
    snapToGrid: Boolean = true,
    canvasZoom: Float = 1f,
    canvasPanOffset: Offset = Offset.Zero,
    selectedElementId: String? = null,
    selectedIds: Set<String> = emptySet(),
    onSelectElement: (String) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragElement: (String, Float, Float) -> Unit = { _, _, _ -> },
    onResizeElement: (String, Float, Float) -> Unit = { _, _, _ -> },
    onRotateElement: (String, Float) -> Unit = { _, _ -> },
    onCanvasTransform: (zoomFactor: Float, panDelta: Offset) -> Unit = { _, _ -> },
    onElementTransform: (String, Float, Float, Offset) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sysScale = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
    val effectiveLow = lowPerformanceMode || performanceProfile == PerformanceProfile.LOW_RAM || performanceProfile == PerformanceProfile.GAMING
    val animationsEnabled = !effectiveLow && !reducedMotion && sysScale > 0.05f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (showBackground) parseHexColor(screen.background.colorHex, Color(0xFF05080F)) else Color.Transparent)
            .let { m ->
                if (editorMode) {
                    m.pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (zoom != 1f || pan != Offset.Zero) {
                                onCanvasTransform(zoom, pan)
                            }
                        }
                    }
                } else m
            }
    ) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val baseUnitScale = minOf(maxW / LOGICAL_W, maxH / LOGICAL_H).coerceAtLeast(0.1f)
        val unitScale = baseUnitScale * (if (editorMode) canvasZoom.coerceIn(0.6f, 2.5f) else 1f)
        val originX = (maxW - LOGICAL_W * unitScale) / 2f + (if (editorMode) canvasPanOffset.x else 0f)
        val originY = (maxH - LOGICAL_H * unitScale) / 2f + (if (editorMode) canvasPanOffset.y else 0f)

        if (showBackground) {
            RenderScreenBackground(
                screen = screen,
                darkTheme = darkTheme,
                allowBlur = !effectiveLow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            )
        }

        // Editor Alignment Grid & Safe-Area Guides
        if (editorMode && (showGrid || showSafeGuides)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showGrid) {
                    val step = 20f * unitScale
                    var gx = originX
                    while (gx <= originX + LOGICAL_W * unitScale) {
                        drawLine(Color(0x22FFFFFF), Offset(gx, originY), Offset(gx, originY + LOGICAL_H * unitScale), 1f)
                        gx += step
                    }
                    var gy = originY
                    while (gy <= originY + LOGICAL_H * unitScale) {
                        drawLine(Color(0x22FFFFFF), Offset(originX, gy), Offset(originX + LOGICAL_W * unitScale, gy), 1f)
                        gy += step
                    }
                    // Center vertical guide
                    drawLine(
                        Color(0x5538BDF8),
                        Offset(originX + LOGICAL_W * 0.5f * unitScale, originY),
                        Offset(originX + LOGICAL_W * 0.5f * unitScale, originY + LOGICAL_H * unitScale),
                        1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }
                if (showSafeGuides) {
                    drawRect(
                        color = Color(0x66F59E0B),
                        topLeft = Offset(originX + 16f * unitScale, originY + 44f * unitScale),
                        size = Size((LOGICAL_W - 32f) * unitScale, (LOGICAL_H - 84f) * unitScale),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    )
                }
            }
        }

        val sorted = screen.elements.filter { it.visible }.sortedBy { it.zIndex }
        sorted.forEach { el ->
            val motion: InterpolatedMotion = AnimationEvaluator.evaluateElement(
                element = el,
                timeSec = timeSec,
                animationsEnabled = animationsEnabled || editorMode && !reducedMotion,
                reducedMotion = reducedMotion && !editorMode
            )
            if (!motion.visible && !editorMode) return@forEach

            val pxX = originX + (el.x + motion.dx) * unitScale
            val pxY = originY + (el.y + motion.dy) * unitScale
            val pxW = (el.width * unitScale).coerceAtLeast(1f)
            val pxH = (el.height * unitScale).coerceAtLeast(1f)

            val dpW = with(density) { pxW.toDp() }
            val dpH = with(density) { pxH.toDp() }
            val cornerVal = motion.cornerRadiusOverride ?: el.cornerRadius
            val dpCorner = with(density) { (cornerVal * unitScale).toDp() }
            val textScale = (unitScale / density.density).coerceIn(0.42f, 1.35f)

            val shape = when (el.shape) {
                ShapeKind.CIRCLE -> CircleShape
                ShapeKind.PILL -> RoundedCornerShape(999.dp)
                ShapeKind.SQUARE -> RoundedCornerShape(0.dp)
                ShapeKind.ROUNDED -> RoundedCornerShape(dpCorner)
            }
            val selected = editorMode && (selectedElementId == el.id || el.id in selectedIds)
            val baseColor = parseHexColor(motion.colorHexOverride ?: el.backgroundHex, Color(0x22FFFFFF))
            val textColor = parseHexColor(el.textHex, if (darkTheme) Color.White else Color(0xFF0F172A))
            val borderColor = parseHexColor(el.borderColorHex, Color(0x40FFFFFF))
            val gradientBrush = makeBrush(baseColor, el.gradientKind, el.gradientEndHex, el.gradientAngle)
            val effectiveFontId = if (el.font.fontFamilyId == "system" && globalFontFamilyId != "system") {
                globalFontFamilyId
            } else {
                el.font.fontFamilyId
            }
            val fontFamily = assetManager?.resolveFontFamily(effectiveFontId) ?: FontFamily.Default

            val boxMod = Modifier
                .offset { IntOffset(pxX.roundToInt(), pxY.roundToInt()) }
                .size(dpW, dpH)
                .let { mod ->
                    if (el.shadowElevationDp > 0f && !effectiveLow) {
                        mod.shadow(el.shadowElevationDp.dp, shape, clip = false)
                    } else mod
                }
                .graphicsLayer {
                    scaleX = motion.scaleX
                    scaleY = motion.scaleY
                    rotationZ = el.rotation + motion.rotation
                    alpha = (el.opacity * motion.opacity).coerceIn(if (editorMode) 0.25f else 0f, 1f)
                }
                .let { mod ->
                    if (motion.blurDp > 0.5f && !effectiveLow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        mod.blur(motion.blurDp.dp)
                    } else mod
                }
                .drawWithContent {
                    val wipe = motion.wipeProgress.coerceIn(0.02f, 1f)
                    val reveal = motion.revealProgress.coerceIn(0.02f, 1f)
                    if (wipe < 0.999f) {
                        clipRect(right = size.width * wipe) { this@drawWithContent.drawContent() }
                    } else if (reveal < 0.999f) {
                        val half = size.width * reveal * 0.5f
                        val cx = size.width * 0.5f
                        clipRect(left = cx - half, right = cx + half) { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                    // Glitch RGB displacement overlay
                    if (kotlin.math.abs(motion.glitchOffset) > 0.5f && !effectiveLow) {
                        drawRect(Color(0x33FF0055), Offset(motion.glitchOffset, 0f), size = Size(size.width, size.height * 0.22f))
                        drawRect(Color(0x3300FFFF), Offset(-motion.glitchOffset, size.height * 0.65f), size = Size(size.width, size.height * 0.22f))
                    }
                    // Lightweight Shatter shard particle burst
                    if (motion.shatterProgress > 0.02f && !effectiveLow) {
                        val sp = motion.shatterProgress
                        val shards = 8
                        for (i in 0 until shards) {
                            val ang = i * (2.0 * PI / shards)
                            val sx = size.width * 0.5f + (cos(ang) * size.width * 0.65f * sp).toFloat()
                            val sy = size.height * 0.5f + (sin(ang) * size.height * 0.65f * sp).toFloat()
                            drawRect(
                                color = Color.White.copy(alpha = (1f - sp).coerceIn(0f, 0.7f)),
                                topLeft = Offset(sx - 6f, sy - 6f),
                                size = Size(12f, 10f)
                            )
                        }
                    }
                }
                .clip(shape)
                .let { mod ->
                    when {
                        gradientBrush != null -> mod.background(gradientBrush, shape)
                        el.surfaceMode == SurfaceMode.LIQUID_GLASS && !effectiveLow -> mod.background(
                            Brush.linearGradient(listOf(Color(0x3DFFFFFF), baseColor, Color(0x1882B4FF))),
                            shape
                        )
                        el.surfaceMode == SurfaceMode.FROSTED -> mod.background(baseColor.copy(alpha = (baseColor.alpha * 0.85f).coerceAtLeast(0.14f)), shape)
                        baseColor.alpha > 0.01f -> mod.background(baseColor, shape)
                        else -> mod
                    }
                }
                .let { mod ->
                    when {
                        motion.neonGlow > 0.05f -> mod.border((1.5f + 2f * motion.neonGlow).dp, Color(0xFFC084FC).copy(alpha = 0.5f + 0.5f * motion.neonGlow), shape)
                        el.borderWidthDp > 0f -> mod.border(el.borderWidthDp.dp, borderColor, shape)
                        else -> mod
                    }
                }
                .let { mod ->
                    if (selected) mod.border(2.dp, Color(0xFF38BDF8), shape) else mod
                }
                .let { mod ->
                    if (editorMode) {
                        mod
                            .clickable { onSelectElement(el.id) }
                            .pointerInput(el.id, el.locked, unitScale, snapToGrid) {
                                if (!el.locked) {
                                    detectTransformGestures { _, pan, zoom, rotation ->
                                        onSelectElement(el.id)
                                        if (zoom != 1f || rotation != 0f) {
                                            onElementTransform(el.id, zoom, rotation, Offset(pan.x / unitScale, pan.y / unitScale))
                                        } else if (pan != Offset.Zero) {
                                            onDragElement(el.id, pan.x / unitScale, pan.y / unitScale)
                                        }
                                    }
                                }
                            }
                    } else if (el.kind == ElementKind.DIAL_KEY || el.kind == ElementKind.BUTTON || el.kind == ElementKind.SIM_BADGE) {
                        mod.clickable {
                            when (el.kind) {
                                ElementKind.DIAL_KEY -> if (el.dialValue.isNotEmpty()) onDialKey(el.dialValue)
                                ElementKind.BUTTON -> if (el.id == "delete_btn") onDeleteDigit() else onElementAction(el.id)
                                ElementKind.SIM_BADGE -> onElementAction("sim_badge")
                                else -> Unit
                            }
                        }
                    } else {
                        mod
                    }
                }

            Box(
                modifier = boxMod
                    .let { m -> if (el.marginDp > 0f) m.padding(el.marginDp.dp) else m }
                    .padding(el.paddingDp.dp)
                    .let { m ->
                        val textBg = el.font.textBgHex
                        if (!textBg.isNullOrBlank()) {
                            m.background(parseHexColor(textBg, Color.Transparent), RoundedCornerShape(6.dp))
                        } else m
                    },
                contentAlignment = Alignment.Center
            ) {
                if (!el.imageUri.isNullOrBlank()) {
                    val imgFile = File(Uri.parse(el.imageUri).path.orEmpty())
                    if (imgFile.exists()) {
                        AsyncImage(
                            model = imgFile,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = Uri.parse(el.imageUri),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                RenderElementContent(
                    el = el,
                    fontFamily = fontFamily,
                    textColor = textColor,
                    textScale = textScale,
                    typewriterProgress = motion.typewriterProgress,
                    dialedNumber = dialedNumber,
                    callerName = callerName,
                    phoneNumber = phoneNumber,
                    statusText = statusText,
                    simBadgeText = simBadgeText,
                    durationText = durationText,
                    photoUri = photoUri,
                    isMuted = isMuted,
                    isSpeakerOn = isSpeakerOn,
                    isBluetoothOn = isBluetoothOn,
                    isHeld = isHeld
                )
            }

            // CapCut-style selection Resize + Rotate handles in Editor Mode
            if (selected && !el.locked) {
                // Bottom-Right Resize Handle
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((pxX + pxW - 12f).roundToInt(), (pxY + pxH - 12f).roundToInt())
                        }
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8))
                        .border(2.dp, Color.White, CircleShape)
                        .pointerInput(el.id, unitScale) {
                            detectDragGestures(
                                onDragStart = { onDragStart() },
                                onDrag = { change, drag ->
                                    change.consume()
                                    onResizeElement(el.id, drag.x / unitScale, drag.y / unitScale)
                                }
                            )
                        }
                )
                // Top-Center Rotate Handle
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((pxX + pxW * 0.5f - 11f).roundToInt(), (pxY - 28f).roundToInt())
                        }
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                        .border(2.dp, Color.White, CircleShape)
                        .pointerInput(el.id) {
                            detectDragGestures(
                                onDragStart = { onDragStart() },
                                onDrag = { change, drag ->
                                    change.consume()
                                    onRotateElement(el.id, drag.x * 0.45f)
                                }
                            )
                        }
                )
            }
        }
    }
}

@Composable
fun ReusableBackgroundLayer(
    bg: BackgroundSpec,
    darkTheme: Boolean,
    allowBlur: Boolean,
    modifier: Modifier = Modifier,
    fallbackWallpaperUri: String = "res://alpine_dusk"
) {
    Box(modifier = modifier.fillMaxSize()) {
        RenderScreenBackground(
            screen = ScreenLayoutSpec(
                screenType = com.sonic.dialer2.data.ScreenType.DIALPAD,
                title = "",
                wallpaperUri = fallbackWallpaperUri,
                background = bg,
                elements = emptyList()
            ),
            darkTheme = darkTheme,
            allowBlur = allowBlur
        )
    }
}

@Composable
private fun RenderScreenBackground(
    screen: ScreenLayoutSpec,
    darkTheme: Boolean,
    allowBlur: Boolean
) {
    val bg = screen.background
    val colorFilter = remember(bg.grayscale, bg.sepia, bg.brightness, bg.contrast, bg.saturation) {
        makeColorMatrixFilter(bg)
    }
    val imgModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = (bg.zoom.coerceIn(0.8f, 3f)) * (if (bg.flipHorizontal) -1f else 1f)
            scaleY = (bg.zoom.coerceIn(0.8f, 3f)) * (if (bg.flipVertical) -1f else 1f)
            translationX = bg.offsetX
            translationY = bg.offsetY
        }
        .let { m -> if (allowBlur && bg.blurDp > 0.5f) m.blur(bg.blurDp.dp) else m }

    when (bg.kind) {
        BackgroundKind.TRANSPARENT -> Unit
        BackgroundKind.SOLID -> {
            Box(Modifier.fillMaxSize().background(parseHexColor(bg.colorHex, Color(0xFF05080F))))
        }
        BackgroundKind.GRADIENT -> {
            val colors = bg.gradientStops.map { parseHexColor(it, Color(0xFF071120)) }.ifEmpty {
                listOf(Color(0xFF071120), Color(0xFF03050A))
            }
            val brush = if (bg.gradientKind == GradientKind.RADIAL) {
                Brush.radialGradient(colors)
            } else {
                Brush.verticalGradient(colors)
            }
            Box(Modifier.fillMaxSize().background(brush))
        }
        BackgroundKind.PATTERN -> {
            Box(Modifier.fillMaxSize().background(parseHexColor(bg.colorHex, Color(0xFF060B14))))
            Canvas(Modifier.fillMaxSize()) {
                val step = 36f
                var y = 0f
                while (y < size.height) {
                    var x = 0f
                    while (x < size.width) {
                        drawCircle(Color(0x14FFFFFF), radius = 1.6f, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
        }
        BackgroundKind.IMAGE -> {
            val uriStr = bg.imageUri.ifBlank { screen.wallpaperUri }
            when {
                uriStr == "res://alpine_dusk" -> Image(
                    painter = painterResource(R.drawable.wallpaper_alpine_dusk),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = imgModifier
                )
                uriStr == "res://mist_glass" -> Image(
                    painter = painterResource(R.drawable.wallpaper_mist_glass),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = imgModifier
                )
                uriStr.startsWith("file://") -> {
                    val file = File(Uri.parse(uriStr).path.orEmpty())
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            modifier = imgModifier
                        )
                    }
                }
                uriStr.startsWith("content://") -> AsyncImage(
                    model = Uri.parse(uriStr),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = imgModifier
                )
            }
        }
    }

    // Contrast scrim
    val scrim = bg.scrimAlpha.coerceIn(0f, 0.92f)
    if (scrim > 0f) {
        Box(
            Modifier
                .fillMaxSize()
                .background((if (darkTheme) Color(0xFF04070D) else Color(0xFFF8FAFC)).copy(alpha = scrim))
        )
    }
}

@Composable
private fun RenderElementContent(
    el: ElementSpec,
    fontFamily: FontFamily,
    textColor: Color,
    textScale: Float,
    typewriterProgress: Float,
    dialedNumber: String,
    callerName: String,
    phoneNumber: String,
    statusText: String,
    simBadgeText: String,
    durationText: String,
    photoUri: String?,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    isBluetoothOn: Boolean,
    isHeld: Boolean
) {
    val align = when (el.font.textAlign) {
        TextAlignKind.START -> TextAlign.Start
        TextAlignKind.END -> TextAlign.End
        TextAlignKind.CENTER -> TextAlign.Center
    }
    val weight = FontWeight(el.font.weight.coerceIn(100, 900))
    val fontStyle = if (el.font.italic) FontStyle.Italic else FontStyle.Normal
    val resolvedColor = textColor.copy(alpha = (textColor.alpha * el.font.opacity).coerceIn(0f, 1f))
    val baseStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = weight,
        fontStyle = fontStyle,
        letterSpacing = el.font.letterSpacingSp.sp,
        lineHeight = if (el.font.lineHeightSp > 0f) (el.font.lineHeightSp * textScale).sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        color = resolvedColor,
        textAlign = align,
        shadow = if (el.font.shadowRadius > 0f) {
            androidx.compose.ui.graphics.Shadow(
                color = parseHexColor(el.font.shadowColorHex, Color(0x80000000)),
                offset = Offset(0f, 2f),
                blurRadius = el.font.shadowRadius
            )
        } else null
    )

    fun tw(raw: String): String {
        val transformed = applyTextTransform(raw, el.font.textTransform)
        if (typewriterProgress >= 0.99f || transformed.isEmpty()) return transformed
        val count = (transformed.length * typewriterProgress).roundToInt().coerceIn(0, transformed.length)
        return transformed.take(count)
    }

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
                    style = baseStyle.copy(fontSize = (30f * textScale).sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                )
            }
        }
        ElementKind.DISPLAY -> {
            val txt = if (dialedNumber.isEmpty()) "Enter number" else tw(dialedNumber)
            Text(
                text = txt,
                style = baseStyle.copy(
                    color = if (dialedNumber.isEmpty()) resolvedColor.copy(alpha = 0.4f) else resolvedColor,
                    fontSize = ((if (dialedNumber.length > 12) 21f else el.fontSizeSp) * textScale).sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        ElementKind.DIAL_KEY -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    tw(el.text),
                    style = baseStyle.copy(fontSize = (el.fontSizeSp * textScale).sp)
                )
                if (el.subText.isNotEmpty()) {
                    Text(
                        applyTextTransform(el.subText, el.font.textTransform),
                        style = baseStyle.copy(color = resolvedColor.copy(alpha = 0.62f), fontSize = (9.5f * textScale).sp, letterSpacing = 0.8.sp)
                    )
                }
            }
        }
        ElementKind.NAME -> Text(
            text = tw(callerName.ifEmpty { el.text.ifEmpty { "Caller" } }),
            style = baseStyle.copy(fontSize = ((if (callerName.length > 20) 20f else el.fontSizeSp) * textScale).sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        ElementKind.NUMBER -> Text(
            text = tw(phoneNumber.ifEmpty { el.text }),
            style = baseStyle.copy(color = resolvedColor.copy(alpha = 0.82f), fontSize = (el.fontSizeSp * textScale).sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        ElementKind.STATUS -> Text(
            text = tw(statusText.ifEmpty { el.text }),
            style = baseStyle.copy(color = resolvedColor.copy(alpha = 0.88f), fontSize = (el.fontSizeSp * textScale).sp),
            maxLines = 1
        )
        ElementKind.DURATION -> Text(
            text = durationText,
            style = baseStyle.copy(fontSize = (el.fontSizeSp * textScale).sp)
        )
        ElementKind.SIM_BADGE -> Text(
            text = tw(simBadgeText.ifEmpty { el.text }),
            style = baseStyle.copy(fontSize = (el.fontSizeSp * textScale).sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        ElementKind.LABEL -> Text(
            text = tw(el.text.ifEmpty { el.label }),
            style = baseStyle.copy(fontSize = (el.fontSizeSp * textScale).sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        ElementKind.DIVIDER, ElementKind.SHAPE -> Unit
        ElementKind.BUTTON -> {
            val activeTint = when {
                el.id == "mute_btn" && isMuted -> Color(0xFF38BDF8)
                el.id == "speaker_btn" && isSpeakerOn -> Color(0xFF38BDF8)
                el.id == "bt_btn" && isBluetoothOn -> Color(0xFF38BDF8)
                el.id == "hold_btn" && isHeld -> Color(0xFFF59E0B)
                else -> resolvedColor
            }
            if (!el.customIconUri.isNullOrBlank()) {
                val f = File(Uri.parse(el.customIconUri).path.orEmpty())
                if (f.exists()) {
                    AsyncImage(
                        model = f,
                        contentDescription = el.label,
                        modifier = Modifier.size((el.iconSizeDp * textScale).coerceAtLeast(14f).dp)
                    )
                    return
                }
            }
            val iconRes = when (el.iconKey) {
                "phone" -> R.drawable.ic_call
                "phone_off" -> R.drawable.ic_call_end
                "mute" -> if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic
                "speaker" -> R.drawable.ic_volume_up
                "hold" -> R.drawable.ic_pause
                "delete" -> R.drawable.ic_backspace
                "dialpad" -> R.drawable.ic_dialpad
                "bluetooth" -> R.drawable.ic_bluetooth
                "refresh" -> R.drawable.ic_refresh
                "sim" -> R.drawable.ic_sim
                "contacts" -> R.drawable.ic_contacts
                "history" -> R.drawable.ic_history
                "tune" -> R.drawable.ic_tune
                else -> R.drawable.ic_call
            }
            Icon(
                painter = painterResource(iconRes),
                contentDescription = el.label,
                tint = activeTint,
                modifier = Modifier.size((el.iconSizeDp * textScale).coerceAtLeast(12f).dp)
            )
        }
    }
}

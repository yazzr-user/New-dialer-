package com.sonic.dialer2.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sonic.dialer2.R
import com.sonic.dialer2.data.AssetManager
import com.sonic.dialer2.data.BackgroundKind
import com.sonic.dialer2.data.BackgroundSpec
import com.sonic.dialer2.data.DeviceCallLogEntry
import com.sonic.dialer2.data.DeviceContact
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.GradientKind
import com.sonic.dialer2.data.PerformanceProfile
import com.sonic.dialer2.data.ScreenType
import com.sonic.dialer2.data.ShapeKind
import com.sonic.dialer2.data.SurfaceMode
import com.sonic.dialer2.data.TextTransformKind
import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.SimPolicy
import com.sonic.dialer2.telecom.SoundHapticManager
import com.sonic.dialer2.ui.theme.liquidGlassSurface
import com.sonic.dialer2.ui.theme.parseHexColor
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val T9_MAP = mapOf(
    'a' to '2', 'b' to '2', 'c' to '2',
    'd' to '3', 'e' to '3', 'f' to '3',
    'g' to '4', 'h' to '4', 'i' to '4',
    'j' to '5', 'k' to '5', 'l' to '5',
    'm' to '6', 'n' to '6', 'o' to '6',
    'p' to '7', 'q' to '7', 'r' to '7', 's' to '7',
    't' to '8', 'u' to '8', 'v' to '8',
    'w' to '9', 'x' to '9', 'y' to '9', 'z' to '9'
)

private fun toT9Digits(input: String): String = buildString(input.length) {
    for (ch in input.lowercase(Locale.ROOT)) {
        val mapped = T9_MAP[ch]
        if (mapped != null) append(mapped)
        else if (ch.isDigit()) append(ch)
    }
}

private fun formatRelativeTime(timestampMillis: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        diffSec < 172800L -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMillis))
    }
}

private fun formatDuration(sec: Long): String {
    if (sec <= 0L) return "0s"
    val m = sec / 60L
    val s = sec % 60L
    return if (m > 0L) "${m}m ${s}s" else "${s}s"
}

private fun applyTransform(text: String, kind: TextTransformKind): String = when (kind) {
    TextTransformKind.NONE -> text
    TextTransformKind.UPPER -> text.uppercase()
    TextTransformKind.LOWER -> text.lowercase()
    TextTransformKind.TITLE -> text.split(" ").joinToString(" ") { w ->
        w.lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun resolveElementShape(el: ElementSpec): Shape = when (el.shape) {
    ShapeKind.CIRCLE -> CircleShape
    ShapeKind.PILL -> RoundedCornerShape(999.dp)
    ShapeKind.SQUARE -> RoundedCornerShape(0.dp)
    ShapeKind.ROUNDED -> RoundedCornerShape(el.cornerRadius.coerceIn(0f, 48f).dp)
}

private fun makeElementBrush(primary: Color, kind: GradientKind, endHex: String?, angleDeg: Float): Brush? {
    if (kind == GradientKind.NONE || endHex.isNullOrBlank()) return null
    val end = parseHexColor(endHex, primary)
    return if (kind == GradientKind.RADIAL) {
        Brush.radialGradient(listOf(primary, end))
    } else {
        val rad = angleDeg * PI / 180.0
        Brush.linearGradient(
            listOf(primary, end),
            start = Offset.Zero,
            end = Offset((cos(rad) * 300).toFloat().coerceAtLeast(1f), (sin(rad) * 300).toFloat().coerceAtLeast(1f))
        )
    }
}

private fun makeBgColorFilter(bg: BackgroundSpec): ColorFilter? {
    val needsFilter = bg.grayscale || bg.sepia || bg.brightness != 0f || bg.contrast != 1f || bg.saturation != 1f
    if (!needsFilter) return null
    val matrix = ColorMatrix()
    if (bg.grayscale) matrix.setToSaturation(0f)
    else if (bg.saturation != 1f) matrix.setToSaturation(bg.saturation.coerceIn(0f, 2f))
    if (bg.sepia) {
        matrix.timesAssign(
            ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    val c = bg.contrast.coerceIn(0.4f, 2.2f)
    val b = bg.brightness.coerceIn(-1f, 1f) * 255f
    if (c != 1f || b != 0f) {
        val t = (1f - c) * 128f + b
        matrix.timesAssign(
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    return ColorFilter.colorMatrix(matrix)
}

/**
 * Classic Main Phone Screen:
 *   - Upper ~48%: Crisp thumb-friendly Dialpad styled live from config.screens[ScreenType.DIALPAD]
 *   - Lower ~52%: Real Recent Calls list (with instant T9/name/number filtering as you type)
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DialerHomeScreen(
    config: DialerLayoutConfig,
    dialedNumber: String,
    contacts: List<DeviceContact>,
    recents: List<DeviceCallLogEntry>,
    simPolicy: SimPolicy,
    assetManager: AssetManager,
    soundHaptic: SoundHapticManager,
    onDialedChange: (String) -> Unit,
    onPlaceCall: (number: String, entryPoint: CallEntryPoint) -> Unit,
    onRefreshRecents: () -> Unit,
    onToggleSimPolicy: () -> Unit
) {
    val context = LocalContext.current
    val screen = config.screens[ScreenType.DIALPAD]
    val effectiveLow = config.lowPerformanceMode || config.performanceProfile == PerformanceProfile.LOW_RAM
    val accent = parseHexColor(config.palette.accentHex, Color(0xFF3898FF))
    val acceptColor = parseHexColor(config.palette.acceptHex, Color(0xFF16A34A))
    val primaryText = parseHexColor(config.palette.textPrimaryHex, if (config.darkTheme) Color.White else Color(0xFF0F172A))
    val secondaryText = parseHexColor(config.palette.textSecondaryHex, if (config.darkTheme) Color(0xFF94A3B8) else Color(0xFF475569))

    var selectedCallLog by remember { mutableStateOf<DeviceCallLogEntry?>(null) }

    val elementById = remember(screen) {
        screen?.elements?.associateBy { it.id }.orEmpty()
    }
    val displayEl = elementById["dial_display"]
    val callBtnEl = elementById["call_btn"]
    val deleteBtnEl = elementById["delete_btn"]
    val simBadgeEl = elementById["sim_badge"]

    val queryClean = dialedNumber.trim()
    val queryDigits = queryClean.filter { it.isDigit() }

    val matchingContacts = remember(contacts, queryClean, queryDigits) {
        if (queryClean.isEmpty()) emptyList()
        else contacts.filter { c ->
            c.number.filter { it.isDigit() }.contains(queryDigits.ifEmpty { queryClean }) ||
                c.name.contains(queryClean, ignoreCase = true) ||
                (queryDigits.isNotEmpty() && toT9Digits(c.name).contains(queryDigits))
        }.take(6)
    }

    val filteredRecents = remember(recents, queryClean, queryDigits) {
        if (queryClean.isEmpty()) recents
        else recents.filter { r ->
            r.number.filter { it.isDigit() }.contains(queryDigits.ifEmpty { queryClean }) ||
                r.name.contains(queryClean, ignoreCase = true) ||
                (queryDigits.isNotEmpty() && toT9Digits(r.name).contains(queryDigits))
        }
    }

    val simLabel = when (simPolicy) {
        SimPolicy.SIM_1 -> "SIM 1"
        SimPolicy.SIM_2 -> "SIM 2"
        SimPolicy.ASK_EVERY_TIME -> "Ask SIM"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Screen Background (respects Background Studio filters, image, gradient, pattern, scrim)
        val bg = screen?.background ?: BackgroundSpec()
        val colorFilter = remember(bg.grayscale, bg.sepia, bg.brightness, bg.contrast, bg.saturation) {
            makeBgColorFilter(bg)
        }
        val bgImgMod = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = bg.zoom.coerceIn(0.8f, 3f) * if (bg.flipHorizontal) -1f else 1f
                scaleY = bg.zoom.coerceIn(0.8f, 3f) * if (bg.flipVertical) -1f else 1f
                translationX = bg.offsetX
                translationY = bg.offsetY
            }
            .let { m -> if (!effectiveLow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && bg.blurDp > 0.5f) m.blur(bg.blurDp.dp) else m }

        when (bg.kind) {
            BackgroundKind.TRANSPARENT -> Unit
            BackgroundKind.SOLID -> Box(Modifier.fillMaxSize().background(parseHexColor(bg.colorHex, Color(0xFF05080F))))
            BackgroundKind.GRADIENT -> {
                val stops = bg.gradientStops.map { parseHexColor(it, Color(0xFF071120)) }
                    .ifEmpty { listOf(Color(0xFF071120), Color(0xFF03050A)) }
                val brush = if (bg.gradientKind == GradientKind.RADIAL) Brush.radialGradient(stops) else Brush.verticalGradient(stops)
                Box(Modifier.fillMaxSize().background(brush))
            }
            BackgroundKind.PATTERN -> {
                Box(Modifier.fillMaxSize().background(parseHexColor(bg.colorHex, Color(0xFF060B14))))
                Canvas(Modifier.fillMaxSize()) {
                    var y = 0f
                    while (y < size.height) {
                        var x = 0f
                        while (x < size.width) {
                            drawCircle(Color(0x14FFFFFF), radius = 1.6f, center = Offset(x, y))
                            x += 36f
                        }
                        y += 36f
                    }
                }
            }
            BackgroundKind.IMAGE -> {
                val uriStr = bg.imageUri.ifBlank { screen?.wallpaperUri ?: "res://alpine_dusk" }
                when {
                    uriStr == "res://alpine_dusk" -> Image(
                        painter = painterResource(R.drawable.wallpaper_alpine_dusk),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = bgImgMod
                    )
                    uriStr == "res://mist_glass" -> Image(
                        painter = painterResource(R.drawable.wallpaper_mist_glass),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = bgImgMod
                    )
                    uriStr.startsWith("file://") -> {
                        val f = File(Uri.parse(uriStr).path.orEmpty())
                        if (f.exists()) {
                            AsyncImage(model = f, contentDescription = null, contentScale = ContentScale.Crop, colorFilter = colorFilter, modifier = bgImgMod)
                        }
                    }
                    uriStr.startsWith("content://") -> {
                        AsyncImage(model = Uri.parse(uriStr), contentDescription = null, contentScale = ContentScale.Crop, colorFilter = colorFilter, modifier = bgImgMod)
                    }
                }
            }
        }
        val scrimAlpha = bg.scrimAlpha.coerceIn(0f, 0.92f)
        if (scrimAlpha > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background((if (config.darkTheme) Color(0xFF04070D) else Color(0xFFF8FAFC)).copy(alpha = scrimAlpha))
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // ==================== UPPER ~48% : CLASSIC DIALPAD ====================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Number Display + Delete
                val displayFontId = displayEl?.font?.fontFamilyId?.takeIf { it != "system" } ?: config.globalFontFamilyId
                val displayFontFamily = assetManager.resolveFontFamily(displayFontId)
                val displayColor = parseHexColor(displayEl?.textHex, primaryText)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .liquidGlassSurface(16.dp, config.darkTheme, effectiveLow, config.performanceProfile)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (dialedNumber.isEmpty()) "Enter number or name"
                        else {
                            val raw = if (dialedNumber.length > 18) "…" + dialedNumber.takeLast(18) else dialedNumber
                            applyTransform(raw, displayEl?.font?.textTransform ?: TextTransformKind.NONE)
                        },
                        style = TextStyle(
                            fontFamily = displayFontFamily,
                            fontWeight = FontWeight((displayEl?.font?.weight ?: 600).coerceIn(100, 900)),
                            fontStyle = if (displayEl?.font?.italic == true) FontStyle.Italic else FontStyle.Normal,
                            letterSpacing = (displayEl?.font?.letterSpacingSp ?: 1f).sp,
                            fontSize = if (dialedNumber.isEmpty()) 15.sp else if (dialedNumber.length > 13) 20.sp else 27.sp,
                            color = if (dialedNumber.isEmpty()) secondaryText.copy(alpha = 0.7f) else displayColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                    if (dialedNumber.isNotEmpty()) {
                        val delShape = deleteBtnEl?.let { resolveElementShape(it) } ?: CircleShape
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(delShape)
                                .background(Color(0x1EFFFFFF))
                                .combinedClickable(
                                    onClick = {
                                        soundHaptic.triggerHaptic(config.soundHaptic)
                                        onDialedChange(dialedNumber.dropLast(1))
                                    },
                                    onLongClick = {
                                        soundHaptic.triggerHaptic(config.soundHaptic)
                                        onDialedChange("")
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_backspace),
                                contentDescription = "Delete (hold to clear all)",
                                tint = primaryText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // 4x3 Numeric Keypad Grid
                val keyRows = listOf(
                    listOf("1" to "VM", "2" to "ABC", "3" to "DEF"),
                    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                    listOf("*" to "", "0" to "+", "#" to "")
                )

                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                ) {
                    keyRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { (digit, sub) ->
                                val keyId = "key_${digit.replace("*", "star").replace("#", "hash")}"
                                val el = elementById[keyId]
                                val kShape = el?.let { resolveElementShape(it) } ?: RoundedCornerShape(18.dp)
                                val kBase = parseHexColor(el?.backgroundHex, if (config.darkTheme) Color(0x1AFFFFFF) else Color(0xB8FFFFFF))
                                val kText = parseHexColor(el?.textHex, primaryText)
                                val kBorder = parseHexColor(el?.borderColorHex, if (config.darkTheme) Color(0x2EFFFFFF) else Color(0x220F172A))
                                val kGrad = el?.let { makeElementBrush(kBase, it.gradientKind, it.gradientEndHex, it.gradientAngle) }
                                val kFontId = el?.font?.fontFamilyId?.takeIf { it != "system" } ?: config.globalFontFamilyId
                                val kFontFamily: FontFamily = assetManager.resolveFontFamily(kFontId)

                                val keyMod = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(kShape)
                                    .let { mod ->
                                        when {
                                            kGrad != null -> mod.background(kGrad, kShape)
                                            el?.surfaceMode == SurfaceMode.LIQUID_GLASS && !effectiveLow -> mod.background(
                                                Brush.linearGradient(listOf(Color(0x30FFFFFF), kBase, Color(0x1482B4FF))),
                                                kShape
                                            )
                                            else -> mod.background(kBase, kShape)
                                        }
                                    }
                                    .let { mod ->
                                        val bw = el?.borderWidthDp ?: 1f
                                        if (bw > 0f) mod.border(bw.dp, kBorder, kShape) else mod
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            soundHaptic.playKeyTone(digit, config.soundHaptic)
                                            soundHaptic.triggerHaptic(config.soundHaptic)
                                            if (dialedNumber.length < 20) onDialedChange(dialedNumber + digit)
                                        },
                                        onLongClick = {
                                            if (digit == "0") {
                                                soundHaptic.triggerHaptic(config.soundHaptic)
                                                if (dialedNumber.length < 20) onDialedChange("$dialedNumber+")
                                            }
                                        }
                                    )

                                Box(modifier = keyMod, contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = digit,
                                            style = TextStyle(
                                                fontFamily = kFontFamily,
                                                fontWeight = FontWeight((el?.font?.weight ?: 500).coerceIn(100, 900)),
                                                fontSize = 23.sp,
                                                color = kText
                                            )
                                        )
                                        if (sub.isNotEmpty()) {
                                            Text(
                                                text = sub,
                                                fontSize = 8.5.sp,
                                                letterSpacing = 0.8.sp,
                                                color = kText.copy(alpha = 0.58f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Row: SIM Badge | Call Button | Quick Clear
                Row(
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val simShape = simBadgeEl?.let { resolveElementShape(it) } ?: RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(simShape)
                            .background(parseHexColor(simBadgeEl?.backgroundHex, if (config.darkTheme) Color(0x22FFFFFF) else Color(0xCCF1F5F9)))
                            .border(1.dp, accent.copy(alpha = 0.45f), simShape)
                            .clickable {
                                soundHaptic.playButtonClick(config.soundHaptic)
                                soundHaptic.triggerHaptic(config.soundHaptic)
                                onToggleSimPolicy()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(painterResource(R.drawable.ic_sim), contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(simLabel, color = primaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }

                    val callShape = callBtnEl?.let { resolveElementShape(it) } ?: CircleShape
                    val callBg = parseHexColor(callBtnEl?.backgroundHex, acceptColor)
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(callShape)
                            .background(callBg)
                            .clickable {
                                soundHaptic.playButtonClick(config.soundHaptic)
                                soundHaptic.triggerHaptic(config.soundHaptic)
                                val target = if (dialedNumber.isNotBlank()) dialedNumber else recents.firstOrNull()?.number.orEmpty()
                                if (target.isNotBlank()) {
                                    if (dialedNumber.isBlank()) onDialedChange(target)
                                    else onPlaceCall(target, CallEntryPoint.DIALPAD)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_call),
                            contentDescription = "Call",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (dialedNumber.isNotEmpty()) Color(0x1EE53935) else Color(0x12FFFFFF))
                            .combinedClickable(
                                onClick = {
                                    if (dialedNumber.isNotEmpty()) {
                                        soundHaptic.triggerHaptic(config.soundHaptic)
                                        onDialedChange(dialedNumber.dropLast(1))
                                    } else {
                                        onRefreshRecents()
                                    }
                                },
                                onLongClick = {
                                    if (dialedNumber.isNotEmpty()) {
                                        soundHaptic.triggerHaptic(config.soundHaptic)
                                        onDialedChange("")
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (dialedNumber.isNotEmpty()) "Clear" else "Refresh",
                            color = if (dialedNumber.isNotEmpty()) Color(0xFFF87171) else secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Subtle divider separating Dialpad & Recent Calls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(if (config.darkTheme) Color(0x1EFFFFFF) else Color(0x1A0F172A))
            )

            // ==================== LOWER ~50% : REAL RECENT CALLS & LIVE MATCHES ====================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (queryClean.isEmpty()) "Recent Calls" else "Matches (${matchingContacts.size + filteredRecents.size})",
                        color = primaryText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefreshRecents, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Refresh recent calls",
                            tint = secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (filteredRecents.isEmpty() && matchingContacts.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (queryClean.isEmpty()) "No recent calls yet.\nGrant Call Log permission to view history."
                            else "No matching contacts or recent calls for \"$queryClean\".",
                            color = secondaryText,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (matchingContacts.isNotEmpty()) {
                            items(matchingContacts, key = { "c_${it.id}_${it.number}" }) { c ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassSurface(14.dp, config.darkTheme, effectiveLow, config.performanceProfile, accentRim = accent.copy(alpha = 0.4f))
                                        .clickable {
                                            soundHaptic.playButtonClick(config.soundHaptic)
                                            onPlaceCall(c.number, CallEntryPoint.CONTACTS)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            c.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifEmpty { "?" },
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(c.number, color = secondaryText, fontSize = 11.sp, maxLines = 1)
                                    }
                                    Icon(painterResource(R.drawable.ic_call), contentDescription = "Call", tint = acceptColor, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        items(filteredRecents, key = { "r_${it.id}" }) { entry ->
                            val isMissed = entry.type == CallLog.Calls.MISSED_TYPE || entry.type == CallLog.Calls.REJECTED_TYPE
                            val typeLabel = when (entry.type) {
                                CallLog.Calls.INCOMING_TYPE -> "Incoming"
                                CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                                CallLog.Calls.MISSED_TYPE -> "Missed"
                                CallLog.Calls.REJECTED_TYPE -> "Rejected"
                                else -> "Call"
                            }
                            val typeColor = when (entry.type) {
                                CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> Color(0xFFF87171)
                                CallLog.Calls.INCOMING_TYPE -> Color(0xFF60A5FA)
                                else -> Color(0xFF4ADE80)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSurface(14.dp, config.darkTheme, effectiveLow, config.performanceProfile)
                                    .clickable { selectedCallLog = entry }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(typeColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        entry.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifEmpty { "#" },
                                        color = typeColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        color = if (isMissed) Color(0xFFF87171) else primaryText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(typeLabel, color = typeColor, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                                        Text("· ${formatRelativeTime(entry.dateMillis)}", color = secondaryText, fontSize = 10.5.sp)
                                        if (entry.durationSec > 0L) {
                                            Text("· ${formatDuration(entry.durationSec)}", color = secondaryText, fontSize = 10.5.sp)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val ep = if (entry.type == CallLog.Calls.MISSED_TYPE) CallEntryPoint.MISSED_CALLBACK else CallEntryPoint.RECENTS
                                        onPlaceCall(entry.number, ep)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(painterResource(R.drawable.ic_call), contentDescription = "Call back", tint = acceptColor, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Call Details ModalBottomSheet
        selectedCallLog?.let { entry ->
            ModalBottomSheet(
                onDismissRequest = { selectedCallLog = null },
                containerColor = if (config.darkTheme) Color(0xFF0E1624) else Color(0xFFF8FAFC)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(entry.name, color = primaryText, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(entry.number, color = secondaryText, fontSize = 14.sp)
                    val timeFmt = SimpleDateFormat("EEE, MMM d · hh:mm a", Locale.getDefault()).format(Date(entry.dateMillis))
                    val typeName = when (entry.type) {
                        CallLog.Calls.INCOMING_TYPE -> "Incoming Call"
                        CallLog.Calls.OUTGOING_TYPE -> "Outgoing Call"
                        CallLog.Calls.MISSED_TYPE -> "Missed Call"
                        CallLog.Calls.REJECTED_TYPE -> "Rejected Call"
                        else -> "Call"
                    }
                    Text("$typeName · $timeFmt · Duration ${formatDuration(entry.durationSec)}", color = secondaryText, fontSize = 12.sp)
                    if (!entry.phoneAccountId.isNullOrBlank()) {
                        Text("Account ID: ${entry.phoneAccountId.take(28)}", color = secondaryText, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp)) {
                        Button(
                            onClick = {
                                selectedCallLog = null
                                val ep = if (entry.type == CallLog.Calls.MISSED_TYPE) CallEntryPoint.MISSED_CALLBACK else CallEntryPoint.RECENTS
                                onPlaceCall(entry.number, ep)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = acceptColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Call Back")
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("number", entry.number))
                                selectedCallLog = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                onDialedChange(entry.number)
                                selectedCallLog = null
                            }
                        ) {
                            Text("Edit")
                        }
                    }
                }
            }
        }
    }
}

package com.sonic.dialer2.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonic.dialer2.data.GlobalThemePalette
import com.sonic.dialer2.data.PerformanceProfile

object DialerColors {
    val Obsidian = Color(0xFF03050A)
    val GlassTint = Color(0xFF3898FF)
    val CallGreen = Color(0xFF16A34A)
    val CallRed = Color(0xFFDC2626)
}

fun parseHexColor(hex: String?, fallback: Color = Color.White): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrDefault(fallback)
}

@Composable
fun Dialer2Theme(
    darkTheme: Boolean,
    palette: GlobalThemePalette = GlobalThemePalette(),
    content: @Composable () -> Unit
) {
    val primary = parseHexColor(palette.accentHex, DialerColors.GlassTint)
    val bg = parseHexColor(palette.backgroundHex, if (darkTheme) DialerColors.Obsidian else Color(0xFFEEF2F7))
    val surface = parseHexColor(palette.surfaceHex, if (darkTheme) Color(0xFF0E1420) else Color(0xFFF8FAFC))
    val onBg = parseHexColor(palette.textPrimaryHex, if (darkTheme) Color(0xFFF3F6FC) else Color(0xFF0D1420))

    val colors = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            background = bg,
            surface = surface,
            onPrimary = Color.White,
            onBackground = onBg,
            onSurface = onBg
        )
    } else {
        lightColorScheme(
            primary = primary,
            background = bg,
            surface = surface,
            onPrimary = Color.White,
            onBackground = onBg,
            onSurface = onBg
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/**
 * Unified Liquid Glass modifier tuned for Realme 8 5G (RMX3241 · 4 GB RAM).
 * Scales visual fidelity cleanly across STANDARD / BALANCED / LOW_RAM profiles.
 */
fun Modifier.liquidGlassSurface(
    cornerRadius: Dp = 20.dp,
    darkTheme: Boolean = true,
    lowPerformanceMode: Boolean = false,
    profile: PerformanceProfile = if (lowPerformanceMode) PerformanceProfile.LOW_RAM else PerformanceProfile.BALANCED,
    accentRim: Color? = null
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val isLow = lowPerformanceMode || profile == PerformanceProfile.LOW_RAM
    val bgBrush = when {
        isLow && darkTheme -> Brush.verticalGradient(listOf(Color(0xE6101622), Color(0xEE0A0F18)))
        isLow && !darkTheme -> Brush.verticalGradient(listOf(Color(0xF5FFFFFF), Color(0xF0F1F5F9)))
        darkTheme -> Brush.linearGradient(listOf(Color(0x2EFFFFFF), Color(0x10FFFFFF), Color(0x1A82B4FF)))
        else -> Brush.linearGradient(listOf(Color(0xD8FFFFFF), Color(0xA6F1F5FB)))
    }
    val rimBrush = if (accentRim != null) {
        Brush.linearGradient(listOf(accentRim.copy(alpha = 0.85f), accentRim.copy(alpha = 0.25f)))
    } else {
        Brush.linearGradient(
            if (darkTheme) listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF), Color(0x2882B4FF))
            else listOf(Color(0xE6FFFFFF), Color(0x330F172A))
        )
    }
    return this
        .clip(shape)
        .background(bgBrush, shape)
        .border(if (isLow) 0.75.dp else 1.dp, rimBrush, shape)
}

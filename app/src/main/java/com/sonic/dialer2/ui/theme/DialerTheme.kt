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

object DialerColors {
    val Obsidian = Color(0xFF03050A)
    val GlassTint = Color(0xFF3898FF)
    val CallGreen = Color(0xFF16A34A)
    val CallRed = Color(0xFFDC2626)
}

private val DarkColors = darkColorScheme(
    primary = DialerColors.GlassTint,
    background = DialerColors.Obsidian,
    surface = Color(0xFF0E1420),
    onPrimary = Color.White,
    onBackground = Color(0xFFF3F6FC),
    onSurface = Color(0xFFF3F6FC)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F62C5),
    background = Color(0xFFEEF2F7),
    surface = Color(0xFFF8FAFC),
    onPrimary = Color.White,
    onBackground = Color(0xFF0D1420),
    onSurface = Color(0xFF0D1420)
)

@Composable
fun Dialer2Theme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

/**
 * Native Liquid Glass modifier tuned for Realme 8 5G (RMX3241 · 4 GB RAM).
 * Avoids continuous full-screen RenderEffect blur loops in low-performance mode.
 */
fun Modifier.liquidGlassSurface(
    cornerRadius: Dp = 20.dp,
    darkTheme: Boolean = true,
    lowPerformanceMode: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = when {
        lowPerformanceMode && darkTheme -> Brush.verticalGradient(listOf(Color(0xE6101622), Color(0xEE0A0F18)))
        lowPerformanceMode && !darkTheme -> Brush.verticalGradient(listOf(Color(0xF5FFFFFF), Color(0xF0F1F5F9)))
        darkTheme -> Brush.linearGradient(listOf(Color(0x2BFFFFFF), Color(0x10FFFFFF), Color(0x1682B4FF)))
        else -> Brush.linearGradient(listOf(Color(0xCCFFFFFF), Color(0x99F1F5FB)))
    }
    val rimBrush = Brush.linearGradient(
        if (darkTheme) listOf(Color(0x45FFFFFF), Color(0x14FFFFFF), Color(0x2282B4FF))
        else listOf(Color(0xDDFFFFFF), Color(0x330F172A))
    )
    return this
        .clip(shape)
        .background(bgBrush, shape)
        .border(1.dp, rimBrush, shape)
}

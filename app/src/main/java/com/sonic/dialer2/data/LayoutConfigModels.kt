package com.sonic.dialer2.data

import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.island.DynamicIslandConfig
import kotlinx.serialization.Serializable

@Serializable
enum class PerformanceProfile {
    STANDARD,
    BALANCED,
    LOW_RAM,
    GAMING
}

@Serializable
enum class ScreenType {
    DIALPAD,
    INCOMING,
    OUTGOING,
    ONGOING
}

@Serializable
enum class ElementKind {
    PHOTO,
    NAME,
    NUMBER,
    STATUS,
    DURATION,
    BUTTON,
    DIAL_KEY,
    DISPLAY,
    LABEL,
    DIVIDER,
    SHAPE,
    SIM_BADGE
}

@Serializable
enum class SurfaceMode {
    SOLID,
    FROSTED,
    LIQUID_GLASS
}

@Serializable
enum class ShapeKind {
    CIRCLE,
    ROUNDED,
    PILL,
    SQUARE
}

@Serializable
enum class EasingKind {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT,
    SPRING,
    BEZIER
}

@Serializable
enum class TextTransformKind {
    NONE,
    UPPER,
    LOWER,
    TITLE
}

@Serializable
enum class TextAlignKind {
    START,
    CENTER,
    END
}

@Serializable
enum class GradientKind {
    NONE,
    LINEAR,
    RADIAL
}

@Serializable
enum class BackgroundKind {
    SOLID,
    GRADIENT,
    IMAGE,
    PATTERN,
    TRANSPARENT
}

@Serializable
enum class VibrationPatternKind {
    CRISP,
    SOFT,
    DOUBLE,
    PULSE
}

@Serializable
enum class AnimDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT
}

@Serializable
data class FontStyleSpec(
    val fontFamilyId: String = "system", // "system", "sans", "serif", "mono", or imported id
    val weight: Int = 500, // 100..900
    val italic: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val wordSpacingSp: Float = 0f,
    val lineHeightSp: Float = 0f, // 0 = auto
    val textAlign: TextAlignKind = TextAlignKind.CENTER,
    val textTransform: TextTransformKind = TextTransformKind.NONE,
    val shadowRadius: Float = 0f,
    val shadowColorHex: String = "#80000000",
    val outlineColorHex: String? = null,
    val strokeWidthDp: Float = 0f,
    val textBgHex: String? = null,
    val gradientEndHex: String? = null,
    val opacity: Float = 1f
)

@Serializable
data class AnimationSlotSpec(
    val presetId: String = "none",
    val inPresetId: String = "none",
    val outPresetId: String = "none",
    val durationSec: Float = 0.7f,
    val delaySec: Float = 0f,
    val speed: Float = 1f,
    val intensity: Float = 1f,
    val direction: AnimDirection = AnimDirection.UP,
    val easing: EasingKind = EasingKind.SPRING,
    val reverse: Boolean = false,
    val repeatCount: Int = 0, // -1 = infinite loop
    val bezierX1: Float = 0.25f,
    val bezierY1: Float = 0.1f,
    val bezierX2: Float = 0.25f,
    val bezierY2: Float = 1.0f
)

@Serializable
data class KeyframeSpec(
    val id: String,
    val timeSec: Float,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val widthScale: Float = 1f,
    val heightScale: Float = 1f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val blurDp: Float = 0f,
    val cornerRadius: Float? = null,
    val colorHex: String? = null,
    val visible: Boolean = true,
    val easing: EasingKind = EasingKind.SPRING
)

@Serializable
data class BackgroundSpec(
    val kind: BackgroundKind = BackgroundKind.IMAGE,
    val colorHex: String = "#050911",
    val gradientStops: List<String> = listOf("#071120", "#0C1F38", "#040812"),
    val gradientKind: GradientKind = GradientKind.LINEAR,
    val gradientAngle: Float = 135f,
    val imageUri: String = "res://alpine_dusk",
    val scrimAlpha: Float = 0.48f,
    val noiseAlpha: Float = 0.04f,
    val blurDp: Float = 0f,
    val brightness: Float = 0f, // -1..1
    val contrast: Float = 1f, // 0.5..2
    val saturation: Float = 1f, // 0..2
    val grayscale: Boolean = false,
    val sepia: Boolean = false,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

@Serializable
data class ElementSpec(
    val id: String,
    val label: String,
    val kind: ElementKind,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float = 0f,
    val paddingDp: Float = 0f,
    val marginDp: Float = 0f,
    val opacity: Float = 1f,
    val zIndex: Int = 10,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val isProtected: Boolean = false,
    val groupId: String? = null,
    val shape: ShapeKind = ShapeKind.CIRCLE,
    val cornerRadius: Float = 38f,
    val borderWidthDp: Float = 1f,
    val borderColorHex: String = "#40FFFFFF",
    val shadowElevationDp: Float = 0f,
    val surfaceMode: SurfaceMode = SurfaceMode.LIQUID_GLASS,
    val backgroundHex: String = "#1F2937",
    val gradientKind: GradientKind = GradientKind.NONE,
    val gradientEndHex: String? = null,
    val gradientAngle: Float = 135f,
    val imageUri: String? = null,
    val textHex: String = "#FFFFFF",
    val fontSizeSp: Float = 24f,
    val subText: String = "",
    val text: String = "",
    val dialValue: String = "",
    val iconKey: String = "none",
    val iconSizeDp: Float = 24f,
    val customIconUri: String? = null,
    val font: FontStyleSpec = FontStyleSpec(),
    val animation: AnimationSlotSpec = AnimationSlotSpec(),
    val comboPresetIds: List<String> = emptyList(),
    val keyframes: List<KeyframeSpec> = emptyList()
)

@Serializable
data class ScreenLayoutSpec(
    val screenType: ScreenType,
    val title: String,
    val durationSec: Float = 2.0f,
    val wallpaperUri: String = "res://alpine_dusk",
    val scrimAlpha: Float = 0.48f,
    val background: BackgroundSpec = BackgroundSpec(),
    val elements: List<ElementSpec>
)

@Serializable
data class GlobalThemePalette(
    val accentHex: String = "#3898FF",
    val surfaceHex: String = "#111A28",
    val backgroundHex: String = "#03050A",
    val textPrimaryHex: String = "#F8FAFC",
    val textSecondaryHex: String = "#94A3B8",
    val acceptHex: String = "#16A34A",
    val declineHex: String = "#DC2626",
    val favoriteColors: List<String> = listOf(
        "#3898FF", "#16A34A", "#DC2626", "#F59E0B", "#A855F7", "#06B6D4", "#F43F5E", "#E2E8F0"
    ),
    val recentColors: List<String> = listOf("#3898FF", "#16A34A", "#DC2626", "#FFFFFF")
)

@Serializable
data class SoundHapticSpec(
    val keypadSoundEnabled: Boolean = true,
    val buttonSoundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val vibrationPattern: VibrationPatternKind = VibrationPatternKind.CRISP,
    val hapticIntensity: Float = 0.8f,
    val customRingtoneUri: String? = null,
    val notificationSoundUri: String? = null
)

@Serializable
data class DialerLayoutConfig(
    val version: Int = 5,
    val themeId: String = "theme_obsidian_classic",
    val presetName: String = "Obsidian Classic",
    val darkTheme: Boolean = true,
    val amoledMode: Boolean = false,
    val oneHandedMode: Boolean = false,
    val highContrastMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val autoClearAfterCall: Boolean = false,
    val rememberLastTab: Boolean = true,
    val lastTabIndex: Int = 0,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val lowPerformanceMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val fullScreenIncoming: Boolean = true,
    val defaultIncomingMode: AppPresentationMode = AppPresentationMode.FULL_SCREEN,
    val defaultOutgoingMode: AppPresentationMode = AppPresentationMode.FULL_SCREEN,
    val defaultOngoingMode: AppPresentationMode = AppPresentationMode.FULL_SCREEN,
    val dynamicIsland: DynamicIslandConfig = DynamicIslandConfig(),
    val autosaveEnabled: Boolean = true,
    val showGrid: Boolean = false,
    val snapToGrid: Boolean = true,
    val showSafeGuides: Boolean = false,
    val globalFontFamilyId: String = "system",
    val palette: GlobalThemePalette = GlobalThemePalette(),
    val soundHaptic: SoundHapticSpec = SoundHapticSpec(),
    val screenBackgrounds: Map<String, BackgroundSpec> = emptyMap(),
    val screens: Map<ScreenType, ScreenLayoutSpec>
)

@Serializable
data class InterpolatedMotion(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val blurDp: Float = 0f,
    val wipeProgress: Float = 1f, // 0..1 visible fraction
    val revealProgress: Float = 1f, // 0..1 center reveal
    val typewriterProgress: Float = 1f, // 0..1 visible text chars
    val glitchOffset: Float = 0f, // px horizontal RGB shift
    val shatterProgress: Float = 0f, // 0 intact .. 1 shattered
    val neonGlow: Float = 0f, // 0..1 extra glowing rim
    val cornerRadiusOverride: Float? = null,
    val colorHexOverride: String? = null,
    val visible: Boolean = true
) {
    val scale: Float get() = (scaleX + scaleY) * 0.5f
}

/**
 * Real cubic-bezier solver + spring/easing evaluation used by both
 * keyframe timeline interpolation and the 47-preset animation library.
 */
object KeyframeEvaluator {

    fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
        val target = x.coerceIn(0f, 1f)
        if (target == 0f || target == 1f) return target
        var lo = 0f
        var hi = 1f
        var t = target
        for (i in 0 until 12) {
            t = (lo + hi) * 0.5f
            val inv = 1f - t
            val bx = 3f * inv * inv * t * x1 + 3f * inv * t * t * x2 + t * t * t
            if (bx < target) lo = t else hi = t
        }
        val inv = 1f - t
        return (3f * inv * inv * t * y1 + 3f * inv * t * t * y2 + t * t * t).coerceIn(-0.4f, 1.4f)
    }

    fun applyEasing(
        t: Float,
        easing: EasingKind,
        bx1: Float = 0.25f,
        by1: Float = 0.1f,
        bx2: Float = 0.25f,
        by2: Float = 1.0f
    ): Float {
        val c = t.coerceIn(0f, 1f)
        return when (easing) {
            EasingKind.LINEAR -> c
            EasingKind.EASE_IN -> c * c * c
            EasingKind.EASE_OUT -> 1f - (1f - c) * (1f - c) * (1f - c)
            EasingKind.EASE_IN_OUT ->
                if (c < 0.5f) 4f * c * c * c
                else {
                    val f = -2f * c + 2f
                    1f - (f * f * f) / 2f
                }
            EasingKind.SPRING -> {
                if (c == 0f || c == 1f) c
                else {
                    val c4 = (2.0 * Math.PI) / 3.2
                    (Math.pow(2.0, -9.2 * c) * Math.sin((c * 10.0 - 0.75) * c4) + 1.0).toFloat()
                }
            }
            EasingKind.BEZIER -> cubicBezier(bx1, by1, bx2, by2, c)
        }
    }

    fun evaluate(element: ElementSpec, timeSec: Float, enabled: Boolean = true): InterpolatedMotion {
        if (!enabled || element.keyframes.isEmpty()) return InterpolatedMotion()
        val sorted = element.keyframes.sortedBy { it.timeSec }
        if (timeSec <= sorted.first().timeSec) {
            val k = sorted.first()
            return InterpolatedMotion(
                dx = k.dx,
                dy = k.dy,
                scaleX = k.scale * k.widthScale,
                scaleY = k.scale * k.heightScale,
                rotation = k.rotation,
                opacity = k.opacity.coerceIn(0f, 1f),
                blurDp = k.blurDp.coerceAtLeast(0f),
                cornerRadiusOverride = k.cornerRadius,
                colorHexOverride = k.colorHex,
                visible = k.visible
            )
        }
        val last = sorted.last()
        if (timeSec >= last.timeSec) {
            return InterpolatedMotion(
                dx = last.dx,
                dy = last.dy,
                scaleX = last.scale * last.widthScale,
                scaleY = last.scale * last.heightScale,
                rotation = last.rotation,
                opacity = last.opacity.coerceIn(0f, 1f),
                blurDp = last.blurDp.coerceAtLeast(0f),
                cornerRadiusOverride = last.cornerRadius,
                colorHexOverride = last.colorHex,
                visible = last.visible
            )
        }

        var prev = sorted.first()
        var next = last
        for (i in 0 until sorted.lastIndex) {
            if (timeSec >= sorted[i].timeSec && timeSec <= sorted[i + 1].timeSec) {
                prev = sorted[i]
                next = sorted[i + 1]
                break
            }
        }

        val span = next.timeSec - prev.timeSec
        val rawT = if (span > 0.0001f) (timeSec - prev.timeSec) / span else 1f
        val p = applyEasing(rawT, next.easing)

        val sx0 = prev.scale * prev.widthScale
        val sx1 = next.scale * next.widthScale
        val sy0 = prev.scale * prev.heightScale
        val sy1 = next.scale * next.heightScale
        val cr = if (prev.cornerRadius != null && next.cornerRadius != null) {
            prev.cornerRadius + (next.cornerRadius - prev.cornerRadius) * p
        } else {
            next.cornerRadius ?: prev.cornerRadius
        }

        return InterpolatedMotion(
            dx = prev.dx + (next.dx - prev.dx) * p,
            dy = prev.dy + (next.dy - prev.dy) * p,
            scaleX = sx0 + (sx1 - sx0) * p,
            scaleY = sy0 + (sy1 - sy0) * p,
            rotation = prev.rotation + (next.rotation - prev.rotation) * p,
            opacity = (prev.opacity + (next.opacity - prev.opacity) * p).coerceIn(0f, 1f),
            blurDp = (prev.blurDp + (next.blurDp - prev.blurDp) * p).coerceAtLeast(0f),
            cornerRadiusOverride = cr,
            colorHexOverride = if (p < 0.5f) prev.colorHex else next.colorHex,
            visible = if (p < 0.5f) prev.visible else next.visible
        )
    }
}

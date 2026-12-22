package com.sonic.dialer2.data

import kotlinx.serialization.Serializable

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
    DISPLAY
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
    EASE_OUT,
    EASE_IN_OUT,
    SPRING
}

@Serializable
data class KeyframeSpec(
    val id: String,
    val timeSec: Float,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val easing: EasingKind = EasingKind.SPRING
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
    val opacity: Float = 1f,
    val zIndex: Int = 10,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val shape: ShapeKind = ShapeKind.CIRCLE,
    val cornerRadius: Float = 38f,
    val surfaceMode: SurfaceMode = SurfaceMode.LIQUID_GLASS,
    val backgroundHex: String = "#1F2937",
    val textHex: String = "#FFFFFF",
    val fontSizeSp: Float = 24f,
    val subText: String = "",
    val text: String = "",
    val dialValue: String = "",
    val iconKey: String = "none",
    val keyframes: List<KeyframeSpec> = emptyList()
)

@Serializable
data class ScreenLayoutSpec(
    val screenType: ScreenType,
    val title: String,
    val durationSec: Float = 2.0f,
    val wallpaperUri: String = "res://alpine_dusk",
    val scrimAlpha: Float = 0.48f,
    val elements: List<ElementSpec>
)

@Serializable
data class DialerLayoutConfig(
    val version: Int = 2,
    val presetName: String = "Classic Liquid Glass",
    val darkTheme: Boolean = true,
    val lowPerformanceMode: Boolean = false,
    val fullScreenIncoming: Boolean = true,
    val customFontUri: String? = null,
    val screens: Map<ScreenType, ScreenLayoutSpec>
)

@Serializable
data class InterpolatedMotion(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f
)

object KeyframeEvaluator {

    fun applyEasing(t: Float, easing: EasingKind): Float {
        val c = t.coerceIn(0f, 1f)
        return when (easing) {
            EasingKind.LINEAR -> c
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
        }
    }

    fun evaluate(element: ElementSpec, timeSec: Float, enabled: Boolean = true): InterpolatedMotion {
        if (!enabled || element.keyframes.isEmpty()) return InterpolatedMotion()
        val sorted = element.keyframes.sortedBy { it.timeSec }
        if (timeSec <= sorted.first().timeSec) {
            val k = sorted.first()
            return InterpolatedMotion(k.dx, k.dy, k.scale, k.rotation, k.opacity)
        }
        val last = sorted.last()
        if (timeSec >= last.timeSec) {
            return InterpolatedMotion(last.dx, last.dy, last.scale, last.rotation, last.opacity)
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

        return InterpolatedMotion(
            dx = prev.dx + (next.dx - prev.dx) * p,
            dy = prev.dy + (next.dy - prev.dy) * p,
            scale = prev.scale + (next.scale - prev.scale) * p,
            rotation = prev.rotation + (next.rotation - prev.rotation) * p,
            opacity = (prev.opacity + (next.opacity - prev.opacity) * p).coerceIn(0f, 1f)
        )
    }
}

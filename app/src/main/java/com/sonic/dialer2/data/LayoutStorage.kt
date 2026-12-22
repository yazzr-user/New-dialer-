package com.sonic.dialer2.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Atomic JSON persistence for layout, font, colour, animation, sound/haptic settings,
 * plus in-memory Copy/Paste Style clipboard.
 */
class LayoutStorage(context: Context) {

    private val configFile = AtomicFile(File(context.filesDir, "dialer_layout_config.json"))
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _config = MutableStateFlow(loadOrDefault())
    val config: StateFlow<DialerLayoutConfig> = _config.asStateFlow()

    var copiedStyle: ElementStyleClip? = null
        private set

    fun copyStyleFrom(el: ElementSpec) {
        copiedStyle = ElementStyleClip(
            opacity = el.opacity,
            shape = el.shape,
            cornerRadius = el.cornerRadius,
            borderWidthDp = el.borderWidthDp,
            borderColorHex = el.borderColorHex,
            shadowElevationDp = el.shadowElevationDp,
            surfaceMode = el.surfaceMode,
            backgroundHex = el.backgroundHex,
            gradientKind = el.gradientKind,
            gradientEndHex = el.gradientEndHex,
            gradientAngle = el.gradientAngle,
            textHex = el.textHex,
            fontSizeSp = el.fontSizeSp,
            font = el.font,
            animation = el.animation,
            comboPresetIds = el.comboPresetIds
        )
    }

    fun applyCopiedStyle(target: ElementSpec): ElementSpec {
        val s = copiedStyle ?: return target
        return target.copy(
            opacity = s.opacity,
            shape = s.shape,
            cornerRadius = s.cornerRadius,
            borderWidthDp = s.borderWidthDp,
            borderColorHex = s.borderColorHex,
            shadowElevationDp = s.shadowElevationDp,
            surfaceMode = s.surfaceMode,
            backgroundHex = s.backgroundHex,
            gradientKind = s.gradientKind,
            gradientEndHex = s.gradientEndHex,
            gradientAngle = s.gradientAngle,
            textHex = s.textHex,
            fontSizeSp = s.fontSizeSp,
            font = s.font,
            animation = s.animation,
            comboPresetIds = s.comboPresetIds
        )
    }

    fun save(next: DialerLayoutConfig) {
        _config.value = next
        val bytes = json.encodeToString(next).toByteArray(Charsets.UTF_8)
        val stream = runCatching { configFile.startWrite() }.getOrNull() ?: return
        runCatching {
            stream.write(bytes)
            configFile.finishWrite(stream)
        }.onFailure {
            configFile.failWrite(stream)
        }
    }

    fun resetToDefault() {
        save(DefaultLayouts.createDefault())
    }

    private fun loadOrDefault(): DialerLayoutConfig {
        return runCatching {
            if (!configFile.baseFile.exists()) return DefaultLayouts.createDefault()
            val raw = configFile.readFully().toString(Charsets.UTF_8)
            val decoded = json.decodeFromString<DialerLayoutConfig>(raw)
            // Ensure all 4 required screens always exist even after upgrading from v2 config
            val defaults = DefaultLayouts.createDefault()
            val mergedScreens = defaults.screens + decoded.screens
            decoded.copy(screens = mergedScreens)
        }.getOrElse {
            DefaultLayouts.createDefault()
        }
    }
}

data class ElementStyleClip(
    val opacity: Float,
    val shape: ShapeKind,
    val cornerRadius: Float,
    val borderWidthDp: Float,
    val borderColorHex: String,
    val shadowElevationDp: Float,
    val surfaceMode: SurfaceMode,
    val backgroundHex: String,
    val gradientKind: GradientKind,
    val gradientEndHex: String?,
    val gradientAngle: Float,
    val textHex: String,
    val fontSizeSp: Float,
    val font: FontStyleSpec,
    val animation: AnimationSlotSpec,
    val comboPresetIds: List<String>
)

object DefaultLayouts {

    private fun createDialKeys(): List<ElementSpec> {
        val defs = listOf(
            Triple("1", "VM", 0 to 0), Triple("2", "ABC", 0 to 1), Triple("3", "DEF", 0 to 2),
            Triple("4", "GHI", 1 to 0), Triple("5", "JKL", 1 to 1), Triple("6", "MNO", 1 to 2),
            Triple("7", "PQRS", 2 to 0), Triple("8", "TUV", 2 to 1), Triple("9", "WXYZ", 2 to 2),
            Triple("*", "", 3 to 0), Triple("0", "+", 3 to 1), Triple("#", "", 3 to 2)
        )
        val startX = 36f
        val startY = 172f
        val size = 80f
        val gapX = 24f
        val gapY = 20f
        return defs.mapIndexed { idx, (digit, sub, rc) ->
            ElementSpec(
                id = "key_${digit.replace("*", "star").replace("#", "hash")}",
                label = "Key $digit",
                kind = ElementKind.DIAL_KEY,
                x = startX + rc.second * (size + gapX),
                y = startY + rc.first * (size + gapY),
                width = size,
                height = size,
                zIndex = 10 + idx,
                isProtected = true,
                text = digit,
                subText = sub,
                dialValue = digit,
                fontSizeSp = 30f,
                backgroundHex = "#1AFFFFFF",
                borderColorHex = "#33FFFFFF",
                font = FontStyleSpec(weight = 500),
                animation = AnimationSlotSpec(presetId = "fade", durationSec = 0.45f, delaySec = rc.first * 0.04f),
                keyframes = listOf(
                    KeyframeSpec("kf_${digit}_0", 0f, dy = 14f, scale = 0.94f, opacity = 0f, easing = EasingKind.SPRING),
                    KeyframeSpec("kf_${digit}_1", 0.28f + rc.first * 0.05f, dy = 0f, scale = 1f, opacity = 1f, easing = EasingKind.SPRING)
                )
            )
        }
    }

    fun createDefault(): DialerLayoutConfig {
        val dialpad = ScreenLayoutSpec(
            screenType = ScreenType.DIALPAD,
            title = "Dialpad",
            durationSec = 1.6f,
            background = BackgroundSpec(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk", scrimAlpha = 0.56f),
            elements = buildList {
                add(
                    ElementSpec(
                        id = "dial_display",
                        label = "Number Display",
                        kind = ElementKind.DISPLAY,
                        x = 22f, y = 44f, width = 316f, height = 96f,
                        zIndex = 5, isProtected = true, shape = ShapeKind.ROUNDED, cornerRadius = 22f,
                        surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f,
                        fontSizeSp = 34f, font = FontStyleSpec(weight = 600, letterSpacingSp = 1.2f)
                    )
                )
                addAll(createDialKeys())
                add(
                    ElementSpec(
                        id = "call_btn", label = "Call Button", kind = ElementKind.BUTTON,
                        x = 138f, y = 590f, width = 84f, height = 84f, zIndex = 30,
                        isProtected = true, surfaceMode = SurfaceMode.SOLID,
                        backgroundHex = "#16A34A", borderWidthDp = 0f, iconKey = "phone", iconSizeDp = 30f,
                        shadowElevationDp = 6f,
                        animation = AnimationSlotSpec(presetId = "bounce_2", durationSec = 0.65f, delaySec = 0.1f)
                    )
                )
                add(
                    ElementSpec(
                        id = "delete_btn", label = "Delete", kind = ElementKind.BUTTON,
                        x = 248f, y = 604f, width = 56f, height = 56f, zIndex = 31,
                        isProtected = true, surfaceMode = SurfaceMode.FROSTED,
                        backgroundHex = "#26FFFFFF", iconKey = "delete", iconSizeDp = 22f
                    )
                )
                add(
                    ElementSpec(
                        id = "sim_badge", label = "Default SIM", kind = ElementKind.SIM_BADGE,
                        x = 42f, y = 614f, width = 80f, height = 36f, zIndex = 31,
                        shape = ShapeKind.PILL, surfaceMode = SurfaceMode.FROSTED,
                        backgroundHex = "#24FFFFFF", fontSizeSp = 11f, text = "SIM"
                    )
                )
            }
        )

        val incoming = ScreenLayoutSpec(
            screenType = ScreenType.INCOMING,
            title = "Incoming Call",
            durationSec = 2.2f,
            background = BackgroundSpec(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk", scrimAlpha = 0.46f),
            elements = listOf(
                ElementSpec(id = "status", label = "Status", kind = ElementKind.STATUS, x = 40f, y = 78f, width = 280f, height = 32f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 14f, text = "Incoming call", animation = AnimationSlotSpec(presetId = "fade", durationSec = 0.5f)),
                ElementSpec(
                    id = "caller_photo", label = "Caller Photo", kind = ElementKind.PHOTO,
                    x = 100f, y = 138f, width = 160f, height = 160f, zIndex = 10, isProtected = true,
                    borderWidthDp = 2f, borderColorHex = "#66FFFFFF",
                    animation = AnimationSlotSpec(presetId = "breathing", durationSec = 2.2f, repeatCount = -1),
                    keyframes = listOf(
                        KeyframeSpec("ph0", 0f, scale = 0.85f, opacity = 0f, easing = EasingKind.SPRING),
                        KeyframeSpec("ph1", 0.5f, scale = 1f, opacity = 1f, easing = EasingKind.SPRING)
                    )
                ),
                ElementSpec(id = "caller_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 320f, width = 312f, height = 60f, zIndex = 12, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 28f, font = FontStyleSpec(weight = 700), animation = AnimationSlotSpec(presetId = "rise_spin", durationSec = 0.75f)),
                ElementSpec(id = "phone_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 384f, width = 288f, height = 34f, zIndex = 13, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 15f),
                ElementSpec(id = "sim_badge", label = "SIM Badge", kind = ElementKind.SIM_BADGE, x = 122f, y = 428f, width = 116f, height = 30f, zIndex = 14, shape = ShapeKind.PILL, surfaceMode = SurfaceMode.FROSTED, backgroundHex = "#24FFFFFF", fontSizeSp = 11f, text = "SIM"),
                ElementSpec(id = "decline_btn", label = "Decline", kind = ElementKind.BUTTON, x = 52f, y = 626f, width = 78f, height = 78f, zIndex = 20, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", borderWidthDp = 0f, text = "Decline", iconKey = "phone_off", iconSizeDp = 30f, animation = AnimationSlotSpec(presetId = "pulse", durationSec = 1.5f, repeatCount = -1)),
                ElementSpec(id = "accept_btn", label = "Accept", kind = ElementKind.BUTTON, x = 230f, y = 626f, width = 78f, height = 78f, zIndex = 22, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#16A34A", borderWidthDp = 0f, text = "Accept", iconKey = "phone", iconSizeDp = 30f, animation = AnimationSlotSpec(presetId = "bounce_2", durationSec = 1.4f, repeatCount = -1))
            )
        )

        val outgoing = ScreenLayoutSpec(
            screenType = ScreenType.OUTGOING,
            title = "Outgoing Call",
            durationSec = 2.0f,
            background = BackgroundSpec(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk", scrimAlpha = 0.50f),
            elements = listOf(
                ElementSpec(id = "out_status", label = "Calling Status", kind = ElementKind.STATUS, x = 40f, y = 84f, width = 280f, height = 30f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 14f, text = "Calling...", animation = AnimationSlotSpec(presetId = "breathing", durationSec = 1.6f, repeatCount = -1)),
                ElementSpec(id = "out_photo", label = "Contact Photo", kind = ElementKind.PHOTO, x = 110f, y = 148f, width = 140f, height = 140f, zIndex = 10, isProtected = true),
                ElementSpec(id = "out_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 318f, width = 312f, height = 52f, zIndex = 11, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 26f, font = FontStyleSpec(weight = 700)),
                ElementSpec(id = "out_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 374f, width = 288f, height = 30f, zIndex = 12, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 14f),
                ElementSpec(id = "sim_badge", label = "SIM Badge", kind = ElementKind.SIM_BADGE, x = 122f, y = 418f, width = 116f, height = 30f, zIndex = 13, shape = ShapeKind.PILL, surfaceMode = SurfaceMode.FROSTED, backgroundHex = "#24FFFFFF", fontSizeSp = 11f, text = "SIM"),
                ElementSpec(id = "speaker_btn", label = "Speaker", kind = ElementKind.BUTTON, x = 68f, y = 520f, width = 68f, height = 68f, zIndex = 15, text = "Speaker", iconKey = "speaker"),
                ElementSpec(id = "mute_btn", label = "Mute", kind = ElementKind.BUTTON, x = 224f, y = 520f, width = 68f, height = 68f, zIndex = 16, text = "Mute", iconKey = "mute"),
                ElementSpec(id = "end_btn", label = "End Call", kind = ElementKind.BUTTON, x = 141f, y = 636f, width = 78f, height = 78f, zIndex = 25, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", borderWidthDp = 0f, text = "End", iconKey = "phone_off", iconSizeDp = 30f)
            )
        )

        val ongoing = ScreenLayoutSpec(
            screenType = ScreenType.ONGOING,
            title = "Ongoing Call",
            durationSec = 2.0f,
            background = BackgroundSpec(kind = BackgroundKind.IMAGE, imageUri = "res://alpine_dusk", scrimAlpha = 0.50f),
            elements = listOf(
                ElementSpec(id = "on_duration", label = "Call Duration", kind = ElementKind.DURATION, x = 110f, y = 74f, width = 140f, height = 32f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 17f, font = FontStyleSpec(weight = 600)),
                ElementSpec(id = "on_photo", label = "Contact Photo", kind = ElementKind.PHOTO, x = 122f, y = 124f, width = 116f, height = 116f, zIndex = 10, isProtected = true),
                ElementSpec(id = "on_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 256f, width = 312f, height = 46f, zIndex = 11, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 24f, font = FontStyleSpec(weight = 700)),
                ElementSpec(id = "on_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 304f, width = 288f, height = 26f, zIndex = 12, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", borderWidthDp = 0f, fontSizeSp = 13f),
                ElementSpec(id = "sim_badge", label = "SIM Badge", kind = ElementKind.SIM_BADGE, x = 122f, y = 340f, width = 116f, height = 28f, zIndex = 13, shape = ShapeKind.PILL, surfaceMode = SurfaceMode.FROSTED, backgroundHex = "#24FFFFFF", fontSizeSp = 11f, text = "SIM"),
                ElementSpec(id = "mute_btn", label = "Mute", kind = ElementKind.BUTTON, x = 44f, y = 414f, width = 68f, height = 68f, zIndex = 15, text = "Mute", iconKey = "mute"),
                ElementSpec(id = "hold_btn", label = "Hold", kind = ElementKind.BUTTON, x = 146f, y = 414f, width = 68f, height = 68f, zIndex = 16, text = "Hold", iconKey = "hold"),
                ElementSpec(id = "speaker_btn", label = "Speaker", kind = ElementKind.BUTTON, x = 248f, y = 414f, width = 68f, height = 68f, zIndex = 17, text = "Speaker", iconKey = "speaker"),
                ElementSpec(id = "keypad_btn", label = "Keypad", kind = ElementKind.BUTTON, x = 44f, y = 508f, width = 68f, height = 68f, zIndex = 18, text = "Keypad", iconKey = "dialpad"),
                ElementSpec(id = "bt_btn", label = "Bluetooth", kind = ElementKind.BUTTON, x = 146f, y = 508f, width = 68f, height = 68f, zIndex = 19, text = "BT", iconKey = "bluetooth"),
                ElementSpec(id = "swap_btn", label = "Swap", kind = ElementKind.BUTTON, x = 248f, y = 508f, width = 68f, height = 68f, zIndex = 20, text = "Swap", iconKey = "refresh"),
                ElementSpec(id = "end_btn", label = "End Call", kind = ElementKind.BUTTON, x = 141f, y = 636f, width = 78f, height = 78f, zIndex = 25, isProtected = true, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", borderWidthDp = 0f, text = "End", iconKey = "phone_off", iconSizeDp = 30f)
            )
        )

        return DialerLayoutConfig(
            screens = mapOf(
                ScreenType.DIALPAD to dialpad,
                ScreenType.INCOMING to incoming,
                ScreenType.OUTGOING to outgoing,
                ScreenType.ONGOING to ongoing
            )
        )
    }
}

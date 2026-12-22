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
 * Persists Dialer 2.0 layout, theme, animation keyframes, and presets atomically
 * inside app-private storage so changes apply immediately without rebuilding the APK.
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
            json.decodeFromString<DialerLayoutConfig>(raw)
        }.getOrElse {
            DefaultLayouts.createDefault()
        }
    }
}

object DefaultLayouts {

    private fun createDialKeys(): List<ElementSpec> {
        val defs = listOf(
            Triple("1", "VM", 0 to 0), Triple("2", "ABC", 0 to 1), Triple("3", "DEF", 0 to 2),
            Triple("4", "GHI", 1 to 0), Triple("5", "JKL", 1 to 1), Triple("6", "MNO", 1 to 2),
            Triple("7", "PQRS", 2 to 0), Triple("8", "TUV", 2 to 1), Triple("9", "WXYZ", 2 to 2),
            Triple("*", "", 3 to 0), Triple("0", "+", 3 to 1), Triple("#", "", 3 to 2)
        )
        val startX = 42f
        val startY = 268f
        val size = 76f
        val gapX = 24f
        val gapY = 18f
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
                text = digit,
                subText = sub,
                dialValue = digit,
                fontSizeSp = 28f,
                backgroundHex = "#1AFFFFFF",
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
            elements = buildList {
                add(
                    ElementSpec(
                        id = "dial_display",
                        label = "Number Display",
                        kind = ElementKind.DISPLAY,
                        x = 24f, y = 112f, width = 312f, height = 92f,
                        zIndex = 5, shape = ShapeKind.ROUNDED, cornerRadius = 20f,
                        surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 32f
                    )
                )
                addAll(createDialKeys())
                add(
                    ElementSpec(
                        id = "call_btn", label = "Call Button", kind = ElementKind.BUTTON,
                        x = 142f, y = 652f, width = 76f, height = 76f, zIndex = 30,
                        surfaceMode = SurfaceMode.SOLID, backgroundHex = "#16A34A", iconKey = "phone"
                    )
                )
                add(
                    ElementSpec(
                        id = "delete_btn", label = "Delete", kind = ElementKind.BUTTON,
                        x = 246f, y = 662f, width = 56f, height = 56f, zIndex = 31,
                        surfaceMode = SurfaceMode.FROSTED, backgroundHex = "#26FFFFFF", iconKey = "delete"
                    )
                )
            }
        )

        val incoming = ScreenLayoutSpec(
            screenType = ScreenType.INCOMING,
            title = "Incoming Call",
            durationSec = 2.2f,
            elements = listOf(
                ElementSpec(id = "status", label = "Status", kind = ElementKind.STATUS, x = 40f, y = 78f, width = 280f, height = 30f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 14f, text = "Incoming call"),
                ElementSpec(
                    id = "caller_photo", label = "Caller Photo", kind = ElementKind.PHOTO,
                    x = 102f, y = 138f, width = 156f, height = 156f, zIndex = 10,
                    keyframes = listOf(
                        KeyframeSpec("ph0", 0f, scale = 0.85f, opacity = 0f, easing = EasingKind.SPRING),
                        KeyframeSpec("ph1", 0.5f, scale = 1f, opacity = 1f, easing = EasingKind.SPRING)
                    )
                ),
                ElementSpec(id = "caller_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 320f, width = 312f, height = 56f, zIndex = 12, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 28f),
                ElementSpec(id = "phone_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 382f, width = 288f, height = 34f, zIndex = 13, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 15f),
                ElementSpec(id = "decline_btn", label = "Decline", kind = ElementKind.BUTTON, x = 52f, y = 626f, width = 78f, height = 78f, zIndex = 20, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", text = "Decline", iconKey = "phone_off"),
                ElementSpec(id = "accept_btn", label = "Accept", kind = ElementKind.BUTTON, x = 230f, y = 626f, width = 78f, height = 78f, zIndex = 22, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#16A34A", text = "Accept", iconKey = "phone")
            )
        )

        val outgoing = ScreenLayoutSpec(
            screenType = ScreenType.OUTGOING,
            title = "Outgoing Call",
            durationSec = 2.0f,
            elements = listOf(
                ElementSpec(id = "out_status", label = "Calling Status", kind = ElementKind.STATUS, x = 40f, y = 84f, width = 280f, height = 30f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 14f, text = "Calling..."),
                ElementSpec(id = "out_photo", label = "Contact Photo", kind = ElementKind.PHOTO, x = 110f, y = 148f, width = 140f, height = 140f, zIndex = 10),
                ElementSpec(id = "out_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 318f, width = 312f, height = 52f, zIndex = 11, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 26f),
                ElementSpec(id = "out_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 374f, width = 288f, height = 30f, zIndex = 12, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 14f),
                ElementSpec(id = "speaker_btn", label = "Speaker", kind = ElementKind.BUTTON, x = 68f, y = 520f, width = 68f, height = 68f, zIndex = 15, text = "Speaker", iconKey = "speaker"),
                ElementSpec(id = "mute_btn", label = "Mute", kind = ElementKind.BUTTON, x = 224f, y = 520f, width = 68f, height = 68f, zIndex = 16, text = "Mute", iconKey = "mute"),
                ElementSpec(id = "end_btn", label = "End Call", kind = ElementKind.BUTTON, x = 141f, y = 636f, width = 78f, height = 78f, zIndex = 25, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", text = "End", iconKey = "phone_off")
            )
        )

        val ongoing = ScreenLayoutSpec(
            screenType = ScreenType.ONGOING,
            title = "Ongoing Call",
            durationSec = 2.0f,
            elements = listOf(
                ElementSpec(id = "on_duration", label = "Call Duration", kind = ElementKind.DURATION, x = 110f, y = 78f, width = 140f, height = 30f, zIndex = 5, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 16f),
                ElementSpec(id = "on_photo", label = "Contact Photo", kind = ElementKind.PHOTO, x = 122f, y = 124f, width = 116f, height = 116f, zIndex = 10),
                ElementSpec(id = "on_name", label = "Caller Name", kind = ElementKind.NAME, x = 24f, y = 256f, width = 312f, height = 46f, zIndex = 11, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 24f),
                ElementSpec(id = "on_number", label = "Phone Number", kind = ElementKind.NUMBER, x = 36f, y = 304f, width = 288f, height = 26f, zIndex = 12, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#00000000", fontSizeSp = 13f),
                ElementSpec(id = "mute_btn", label = "Mute", kind = ElementKind.BUTTON, x = 46f, y = 410f, width = 68f, height = 68f, zIndex = 15, text = "Mute", iconKey = "mute"),
                ElementSpec(id = "hold_btn", label = "Hold", kind = ElementKind.BUTTON, x = 146f, y = 410f, width = 68f, height = 68f, zIndex = 16, text = "Hold", iconKey = "hold"),
                ElementSpec(id = "speaker_btn", label = "Speaker", kind = ElementKind.BUTTON, x = 246f, y = 410f, width = 68f, height = 68f, zIndex = 17, text = "Speaker", iconKey = "speaker"),
                ElementSpec(id = "end_btn", label = "End Call", kind = ElementKind.BUTTON, x = 141f, y = 636f, width = 78f, height = 78f, zIndex = 25, surfaceMode = SurfaceMode.SOLID, backgroundHex = "#DC2626", text = "End", iconKey = "phone_off")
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

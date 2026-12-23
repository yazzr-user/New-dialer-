package com.sonic.dialer2.data

import com.sonic.dialer2.island.DynamicIslandConfig
import com.sonic.dialer2.island.IslandMaterial

enum class CataloguePackKind(val label: String) {
    THEME("Theme"),
    ISLAND("Island Preset"),
    ANIMATION("Animation Pack"),
    BACKGROUND("Background Pack"),
    LAYOUT("Call Layout")
}

data class LocalCataloguePack(
    val id: String,
    val name: String,
    val kind: CataloguePackKind,
    val version: String,
    val sizeKb: Int,
    val description: String,
    val accentHex: String,
    val applyToConfig: (DialerLayoutConfig) -> DialerLayoutConfig
)

/**
 * Reliable offline local catalogue for themes, Island presets, backgrounds, and call layouts.
 * Zero broken URLs — online remote download backend is honestly labelled as not configured.
 */
object LocalCatalogue {

    val packs: List<LocalCataloguePack> = listOf(
        LocalCataloguePack(
            id = "cat_amoled_stealth",
            name = "AMOLED Stealth Black",
            kind = CataloguePackKind.THEME,
            version = "3.0.0",
            sizeKb = 14,
            description = "Pure #000000 AMOLED surface, sharp sapphire accent, zero-blur low-RAM tuning.",
            accentHex = "#38BDF8",
            applyToConfig = { cfg ->
                cfg.copy(
                    darkTheme = true,
                    amoledMode = true,
                    performanceProfile = PerformanceProfile.LOW_RAM,
                    palette = cfg.palette.copy(backgroundHex = "#000000", surfaceHex = "#070B12", accentHex = "#38BDF8"),
                    screenBackgrounds = cfg.screenBackgrounds + ("MAIN" to BackgroundSpec(kind = BackgroundKind.SOLID, colorHex = "#000000", scrimAlpha = 0f)),
                    dynamicIsland = cfg.dynamicIsland.copy(material = IslandMaterial.AMOLED, borderColorHex = "#4438BDF8")
                )
            }
        ),
        LocalCataloguePack(
            id = "cat_aurora_glass",
            name = "Aurora Liquid Glass",
            kind = CataloguePackKind.THEME,
            version = "3.0.0",
            sizeKb = 18,
            description = "Controlled translucent blue-cyan glass gradient across dialer and call screens.",
            accentHex = "#22D3EE",
            applyToConfig = { cfg ->
                val bg = BackgroundSpec(
                    kind = BackgroundKind.GRADIENT,
                    gradientStops = listOf("#03101F", "#092B48", "#040812"),
                    scrimAlpha = 0.35f
                )
                cfg.copy(
                    darkTheme = true,
                    amoledMode = false,
                    palette = cfg.palette.copy(accentHex = "#22D3EE", backgroundHex = "#030A14"),
                    screenBackgrounds = cfg.screenBackgrounds + mapOf("MAIN" to bg, "DIALPAD" to bg, "RECENTS" to bg, "CONTACTS" to bg),
                    dynamicIsland = cfg.dynamicIsland.copy(material = IslandMaterial.LIQUID_GLASS, borderColorHex = "#6622D3EE")
                )
            }
        ),
        LocalCataloguePack(
            id = "cat_gaming_compact_island",
            name = "Esports Compact Island",
            kind = CataloguePackKind.ISLAND,
            version = "3.0.0",
            sizeKb = 8,
            description = "Slim top-notch pill sized for Free Fire MAX / BGMI so thumb controls stay unobstructed.",
            accentHex = "#4ADE80",
            applyToConfig = { cfg ->
                cfg.copy(
                    dynamicIsland = DynamicIslandConfig(
                        enabled = true,
                        widthDp = 216f,
                        expandedWidthDp = 304f,
                        heightDp = 44f,
                        cornerRadiusDp = 24f,
                        offsetYDp = 8f,
                        material = IslandMaterial.AMOLED,
                        borderColorHex = "#664ADE80",
                        photoSizeDp = 30f,
                        showWaveform = false,
                        startExpandedOnIncoming = false
                    )
                )
            }
        ),
        LocalCataloguePack(
            id = "cat_mist_editorial",
            name = "Mist Glass Wallpaper Pack",
            kind = CataloguePackKind.BACKGROUND,
            version = "3.0.0",
            sizeKb = 120,
            description = "Uses bundled lightweight mist glass backdrop with balanced contrast scrim.",
            accentHex = "#93C5FD",
            applyToConfig = { cfg ->
                val bg = BackgroundSpec(kind = BackgroundKind.IMAGE, imageUri = "res://mist_glass", scrimAlpha = 0.45f)
                cfg.copy(
                    screenBackgrounds = cfg.screenBackgrounds + mapOf(
                        "MAIN" to bg, "DIALPAD" to bg, "RECENTS" to bg, "CONTACTS" to bg, "CUSTOMISE_CENTRE" to bg
                    )
                )
            }
        ),
        LocalCataloguePack(
            id = "cat_crimson_minimal",
            name = "Crimson Velocity",
            kind = CataloguePackKind.THEME,
            version = "3.0.0",
            sizeKb = 12,
            description = "High-contrast AMOLED obsidian paired with crisp ruby accents.",
            accentHex = "#F43F5E",
            applyToConfig = { cfg ->
                cfg.copy(
                    darkTheme = true,
                    amoledMode = true,
                    palette = cfg.palette.copy(accentHex = "#F43F5E", backgroundHex = "#030306"),
                    dynamicIsland = cfg.dynamicIsland.copy(material = IslandMaterial.AMOLED, borderColorHex = "#66F43F5E")
                )
            }
        )
    )
}

package com.sonic.dialer2

import com.sonic.dialer2.data.BlockListStore
import com.sonic.dialer2.data.DefaultLayouts
import com.sonic.dialer2.data.DialerLayoutConfig
import com.sonic.dialer2.data.EditorToolTarget
import com.sonic.dialer2.data.LocalCatalogue
import com.sonic.dialer2.data.SettingsSearchIndex
import com.sonic.dialer2.gaming.AppPresentationMode
import com.sonic.dialer2.gaming.GameAppRule
import com.sonic.dialer2.gaming.GamingModeConfig
import com.sonic.dialer2.island.DynamicIslandConfig
import com.sonic.dialer2.island.IslandMaterial
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicIslandAndAppPolicyTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun dynamicIslandConfigRoundTrips() {
        val cfg = DynamicIslandConfig(
            enabled = true,
            useOverlayWhenPermitted = true,
            widthDp = 240f,
            expandedWidthDp = 328f,
            heightDp = 50f,
            cornerRadiusDp = 30f,
            material = IslandMaterial.AMOLED,
            showWaveform = false
        )
        val encoded = json.encodeToString(cfg)
        val decoded = json.decodeFromString<DynamicIslandConfig>(encoded)
        assertEquals(cfg, decoded)
    }

    @Test
    fun v5LayoutConfigRoundTripsWithIslandAndDefaults() {
        val original = DefaultLayouts.createDefault().copy(
            amoledMode = true,
            oneHandedMode = true,
            defaultIncomingMode = AppPresentationMode.DYNAMIC_ISLAND,
            dynamicIsland = DynamicIslandConfig(material = IslandMaterial.FROSTED, widthDp = 222f)
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<DialerLayoutConfig>(encoded)
        assertEquals(true, decoded.amoledMode)
        assertEquals(true, decoded.oneHandedMode)
        assertEquals(AppPresentationMode.DYNAMIC_ISLAND, decoded.defaultIncomingMode)
        assertEquals(IslandMaterial.FROSTED, decoded.dynamicIsland.material)
        assertEquals(222f, decoded.dynamicIsland.widthDp)
    }

    @Test
    fun appPresentationModeDefaultsAndPersistence() {
        val cfg = GamingModeConfig(
            defaultGameMode = AppPresentationMode.DYNAMIC_ISLAND,
            defaultNormalAppMode = AppPresentationMode.FULL_SCREEN,
            configuredGames = listOf(
                GameAppRule(
                    packageName = "com.dts.freefiremax",
                    displayLabel = "Free Fire MAX",
                    isGameCategory = true,
                    presentationMode = AppPresentationMode.DYNAMIC_ISLAND
                ),
                GameAppRule(
                    packageName = "com.google.android.youtube",
                    displayLabel = "YouTube",
                    isGameCategory = false,
                    presentationMode = AppPresentationMode.FULL_SCREEN
                )
            )
        )
        val decoded = json.decodeFromString<GamingModeConfig>(json.encodeToString(cfg))
        assertEquals(AppPresentationMode.DYNAMIC_ISLAND, decoded.configuredGames[0].presentationMode)
        assertEquals(AppPresentationMode.FULL_SCREEN, decoded.configuredGames[1].presentationMode)
    }

    @Test
    fun searchFindsIslandDemoAndMarketplace() {
        assertTrue(SettingsSearchIndex.search("dynamic island").any { it.target == EditorToolTarget.ISLAND })
        assertTrue(SettingsSearchIndex.search("demo call").any { it.target == EditorToolTarget.DEMO })
        assertTrue(SettingsSearchIndex.search("marketplace").any { it.target == EditorToolTarget.MARKET })
    }

    @Test
    fun localCatalogueAppliesCleanly() {
        val base = DefaultLayouts.createDefault()
        LocalCatalogue.packs.forEach { pack ->
            val updated = pack.applyToConfig(base)
            assertEquals(base.screens.size, updated.screens.size)
        }
    }

    @Test
    fun blockListNormalizationStripsFormatting() {
        assertEquals("+919876543210", BlockListStore.normalize("+91 98765-43210"))
    }
}

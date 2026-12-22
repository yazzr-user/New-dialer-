package com.sonic.dialer2

import com.sonic.dialer2.data.EditorToolTarget
import com.sonic.dialer2.data.SettingsSearchIndex
import com.sonic.dialer2.gaming.GameAppRule
import com.sonic.dialer2.gaming.GamingIncomingAction
import com.sonic.dialer2.gaming.GamingModeConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchAndGamingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun searchFindsGamingMode() {
        val results = SettingsSearchIndex.search("gaming")
        assertTrue(results.any { it.target == EditorToolTarget.GAMING })
    }

    @Test
    fun searchFindsPerScreenBackgrounds() {
        val recents = SettingsSearchIndex.search("recents background")
        assertTrue(recents.any { it.backgroundSlot == "RECENTS" })

        val dialpad = SettingsSearchIndex.search("dialpad wallpaper")
        assertTrue(dialpad.any { it.backgroundSlot == "DIALPAD" })

        val contacts = SettingsSearchIndex.search("contacts background")
        assertTrue(contacts.any { it.backgroundSlot == "CONTACTS" })
    }

    @Test
    fun searchFindsApkUpdateManager() {
        val apk = SettingsSearchIndex.search("apk sha-256")
        assertTrue(apk.any { it.target == EditorToolTarget.PROJECT })
    }

    @Test
    fun gamingConfigRoundTripsThroughJson() {
        val original = GamingModeConfig(
            masterEnabled = true,
            manualOverrideActive = false,
            suppressFullScreenGloballyInGaming = true,
            keepGameInForegroundOnAnswer = true,
            keepCallAliveOnHeadsUpDismiss = true,
            respectSystemSilentMode = true,
            configuredGames = listOf(
                GameAppRule(
                    packageName = "com.example.game",
                    displayLabel = "Example Game",
                    enabled = true,
                    incomingAction = GamingIncomingAction.HEADS_UP_ONLY
                )
            )
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<GamingModeConfig>(encoded)
        assertEquals(original, decoded)
    }
}

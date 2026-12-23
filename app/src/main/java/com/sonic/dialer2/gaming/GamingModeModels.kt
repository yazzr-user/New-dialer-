package com.sonic.dialer2.gaming

import kotlinx.serialization.Serializable

@Serializable
enum class GamingIncomingAction {
    HEADS_UP_ONLY,
    AUTO_SILENCE_HEADS_UP,
    ALLOW_FULLSCREEN
}

@Serializable
enum class AppPresentationMode {
    DYNAMIC_ISLAND,
    FULL_SCREEN,
    NOTIFICATION_ONLY,
    ANDROID_DEFAULT
}

@Serializable
data class GameAppRule(
    val packageName: String,
    val displayLabel: String,
    val enabled: Boolean = true,
    val suppressFullScreenIncoming: Boolean = true,
    val keepGameForegroundOnAnswer: Boolean = true,
    val showSpeakerMuteNotification: Boolean = true,
    val respectSilentMode: Boolean = true,
    val incomingAction: GamingIncomingAction = GamingIncomingAction.HEADS_UP_ONLY,
    val presentationMode: AppPresentationMode = AppPresentationMode.DYNAMIC_ISLAND,
    val isGameCategory: Boolean = false,
    val customVibrationEnabled: Boolean = true,
    val customSoundEnabled: Boolean = true,
    val islandOffsetYDp: Float = 12f
)

@Serializable
data class GamingModeConfig(
    val masterEnabled: Boolean = true,
    val manualOverrideActive: Boolean = false,
    val suppressFullScreenGloballyInGaming: Boolean = true,
    val keepGameInForegroundOnAnswer: Boolean = true,
    val keepCallAliveOnHeadsUpDismiss: Boolean = true,
    val respectSystemSilentMode: Boolean = true,
    val defaultSpeakerOnGameAnswer: Boolean = false,
    val defaultGameMode: AppPresentationMode = AppPresentationMode.DYNAMIC_ISLAND,
    val defaultNormalAppMode: AppPresentationMode = AppPresentationMode.FULL_SCREEN,
    val configuredGames: List<GameAppRule> = emptyList()
)

data class InstalledLauncherApp(
    val packageName: String,
    val label: String,
    val likelyGame: Boolean
)

data class GamingRuntimeStatus(
    val isGamingActive: Boolean,
    val reason: String,
    val foregroundPackage: String?,
    val matchedRule: GameAppRule?,
    val usageAccessGranted: Boolean,
    val systemRingerMode: Int
)

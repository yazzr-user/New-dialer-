package com.sonic.dialer2.gaming

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Manages Gaming Mode rules, UsageStatsManager foreground detection (with explicit
 * manual override fallback when Usage Access isn't granted), and legal launcher app discovery.
 * Strictly respects Android Silent/Vibrate mode and never overrides system ringtone policy.
 */
class GamingModeManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<GamingModeConfig> = _config.asStateFlow()

    @Volatile
    var lastIncomingHandledInGaming: Boolean = false
        private set

    fun saveConfig(next: GamingModeConfig) {
        _config.value = next
        runCatching {
            prefs.edit().putString(KEY_CONFIG_JSON, json.encodeToString(next)).apply()
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        saveConfig(_config.value.copy(masterEnabled = enabled))
    }

    fun setManualOverride(active: Boolean) {
        saveConfig(_config.value.copy(manualOverrideActive = active))
    }

    fun toggleGameRule(app: InstalledLauncherApp) {
        val current = _config.value.configuredGames
        val existing = current.find { it.packageName == app.packageName }
        val updated = if (existing != null) {
            current.map {
                if (it.packageName == app.packageName) it.copy(enabled = !it.enabled) else it
            }
        } else {
            val defaultMode = if (app.likelyGame) _config.value.defaultGameMode else _config.value.defaultNormalAppMode
            current + GameAppRule(
                packageName = app.packageName,
                displayLabel = app.label,
                enabled = true,
                isGameCategory = app.likelyGame,
                presentationMode = defaultMode,
                suppressFullScreenIncoming = defaultMode != AppPresentationMode.FULL_SCREEN
            )
        }
        saveConfig(_config.value.copy(configuredGames = updated))
    }

    fun setAppPresentationMode(app: InstalledLauncherApp, mode: AppPresentationMode) {
        val current = _config.value.configuredGames
        val existing = current.find { it.packageName == app.packageName }
        val rule = GameAppRule(
            packageName = app.packageName,
            displayLabel = app.label,
            enabled = true,
            isGameCategory = app.likelyGame,
            presentationMode = mode,
            suppressFullScreenIncoming = mode != AppPresentationMode.FULL_SCREEN,
            keepGameForegroundOnAnswer = mode != AppPresentationMode.FULL_SCREEN,
            incomingAction = when (mode) {
                AppPresentationMode.FULL_SCREEN -> GamingIncomingAction.ALLOW_FULLSCREEN
                AppPresentationMode.NOTIFICATION_ONLY -> GamingIncomingAction.AUTO_SILENCE_HEADS_UP
                else -> GamingIncomingAction.HEADS_UP_ONLY
            }
        )
        val updated = if (existing != null) {
            current.map { if (it.packageName == app.packageName) rule else it }
        } else {
            current + rule
        }
        saveConfig(_config.value.copy(configuredGames = updated))
    }

    fun bulkSetAppMode(apps: List<InstalledLauncherApp>, mode: AppPresentationMode) {
        val currentMap = _config.value.configuredGames.associateBy { it.packageName }.toMutableMap()
        apps.forEach { app ->
            currentMap[app.packageName] = GameAppRule(
                packageName = app.packageName,
                displayLabel = app.label,
                enabled = true,
                isGameCategory = app.likelyGame,
                presentationMode = mode,
                suppressFullScreenIncoming = mode != AppPresentationMode.FULL_SCREEN,
                keepGameForegroundOnAnswer = mode != AppPresentationMode.FULL_SCREEN
            )
        }
        saveConfig(_config.value.copy(configuredGames = currentMap.values.toList()))
    }

    fun updateGameRule(rule: GameAppRule) {
        val updated = _config.value.configuredGames.map {
            if (it.packageName == rule.packageName) rule else it
        }
        saveConfig(_config.value.copy(configuredGames = updated))
    }

    fun removeGameRule(packageName: String) {
        saveConfig(
            _config.value.copy(
                configuredGames = _config.value.configuredGames.filterNot { it.packageName == packageName }
            )
        )
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun currentSystemRingerMode(): Int {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    }

    /**
     * Lists user-launchable apps discovered legally via the manifest `<queries>` launcher intent.
     */
    fun queryLaunchableApps(): List<InstalledLauncherApp> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())

        val myPkg = context.packageName
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == myPkg) return@mapNotNull null
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                val appInfo = info.activityInfo.applicationInfo
                val isGameCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appInfo.category == ApplicationInfo.CATEGORY_GAME
                } else {
                    @Suppress("DEPRECATION")
                    (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                }
                InstalledLauncherApp(
                    packageName = pkg,
                    label = label,
                    likelyGame = isGameCategory
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledLauncherApp> { it.likelyGame }.thenBy { it.label.lowercase() })
    }

    /**
     * Uses UsageStatsManager event stream over the past 15 minutes to detect the
     * most recent resumed foreground package (excluding our own dialer package).
     */
    fun detectForegroundPackage(): String? {
        if (!hasUsageAccess()) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val start = now - 15 * 60 * 1000L
        var latestPkg: String? = null
        var latestTs = 0L

        runCatching {
            val events = usm.queryEvents(start, now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val type = event.eventType
                val isForegroundEvent = type == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION")
                    (type == UsageEvents.Event.MOVE_TO_FOREGROUND)
                if (isForegroundEvent && event.timeStamp >= latestTs) {
                    val pkg = event.packageName
                    if (!pkg.isNullOrBlank()) {
                        latestPkg = pkg
                        latestTs = event.timeStamp
                    }
                }
            }
        }
        return latestPkg
    }

    fun evaluateRuntimeStatus(): GamingRuntimeStatus {
        val cfg = _config.value
        val usageGranted = hasUsageAccess()
        val ringerMode = currentSystemRingerMode()
        if (!cfg.masterEnabled) {
            return GamingRuntimeStatus(
                isGamingActive = false,
                reason = "Gaming Mode is turned off",
                foregroundPackage = null,
                matchedRule = null,
                usageAccessGranted = usageGranted,
                systemRingerMode = ringerMode
            )
        }
        if (cfg.manualOverrideActive) {
            return GamingRuntimeStatus(
                isGamingActive = true,
                reason = "Manual Gaming Mode override is active",
                foregroundPackage = detectForegroundPackage(),
                matchedRule = null,
                usageAccessGranted = usageGranted,
                systemRingerMode = ringerMode
            )
        }
        val fgPkg = if (usageGranted) detectForegroundPackage() else null
        val matched = fgPkg?.let { pkg ->
            cfg.configuredGames.firstOrNull { it.enabled && it.packageName == pkg }
        }
        val reason = when {
            matched != null -> "Detected active game: ${matched.displayLabel}"
            !usageGranted -> "Usage Access not granted (use manual override or grant access)"
            fgPkg == null -> "No recent foreground app detected"
            else -> "Foreground app is not in your gaming list"
        }
        return GamingRuntimeStatus(
            isGamingActive = matched != null,
            reason = reason,
            foregroundPackage = fgPkg,
            matchedRule = matched,
            usageAccessGranted = usageGranted,
            systemRingerMode = ringerMode
        )
    }

    fun resolvePresentationMode(fallbackMode: AppPresentationMode = AppPresentationMode.FULL_SCREEN): AppPresentationMode {
        val cfg = _config.value
        val status = evaluateRuntimeStatus()
        if (cfg.manualOverrideActive) {
            lastIncomingHandledInGaming = true
            return AppPresentationMode.DYNAMIC_ISLAND
        }
        val matched = status.matchedRule
        if (matched != null && matched.enabled) {
            val resolved = matched.presentationMode
            lastIncomingHandledInGaming = resolved != AppPresentationMode.FULL_SCREEN
            return resolved
        }
        lastIncomingHandledInGaming = fallbackMode != AppPresentationMode.FULL_SCREEN
        return fallbackMode
    }

    fun shouldSuppressFullScreenIncoming(): Boolean {
        return resolvePresentationMode() != AppPresentationMode.FULL_SCREEN
    }

    fun shouldKeepGameForegroundOnAnswer(): Boolean {
        val status = evaluateRuntimeStatus()
        val cfg = _config.value
        if (!status.isGamingActive && !lastIncomingHandledInGaming) return false
        return status.matchedRule?.keepGameForegroundOnAnswer ?: cfg.keepGameInForegroundOnAnswer
    }

    fun clearIncomingGamingSession() {
        lastIncomingHandledInGaming = false
    }

    private fun loadConfig(): GamingModeConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return GamingModeConfig()
        return runCatching {
            json.decodeFromString<GamingModeConfig>(raw)
        }.getOrDefault(GamingModeConfig())
    }

    companion object {
        private const val PREFS_NAME = "sonic_dialer2_gaming"
        private const val KEY_CONFIG_JSON = "gaming_config_v1"
    }
}

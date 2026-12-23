package com.sonic.dialer2.permissions

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import com.sonic.dialer2.telecom.DialerRoleManager

enum class PermissionSection(val label: String) {
    BASIC("Basic Permissions"),
    ADVANCED("Advanced Permissions"),
    SPECIAL("Special Android Access")
}

data class PermissionAuditItem(
    val id: String,
    val name: String,
    val section: PermissionSection,
    val featureUsedBy: String,
    val reason: String,
    val optional: Boolean,
    val minApiNote: String,
    val granted: Boolean,
    val supported: Boolean = true,
    val runtimePermission: String? = null,
    val settingsIntent: Intent? = null,
    val troubleTip: String = ""
)

/**
 * Honest live permission & special-access auditor.
 * Never fakes grants, never requests all permissions silently, and marks unsupported
 * Android privileges clearly so the user knows exact Realme 8 5G / Android 13 status.
 */
object PermissionRegistry {

    fun inspectAll(context: Context): List<PermissionAuditItem> {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val notifSettingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val overlayIntent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val usageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val dndIntent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val unknownSourcesIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else appDetailsIntent

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val isIgnoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true

        val usageGranted = hasUsageAccess(context)
        val overlayGranted = Settings.canDrawOverlays(context)
        val canInstallApk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
        val notifPosted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            DialerRoleManager.hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else true
        val notifPolicyGranted = nm?.isNotificationPolicyAccessGranted == true

        return listOf(
            // Basic Permissions
            PermissionAuditItem(
                id = "call_phone",
                name = "Make & Manage Calls",
                section = PermissionSection.BASIC,
                featureUsedBy = "Dialpad, Recents, Contacts, Callback",
                reason = "Places outgoing calls directly through your selected default SIM.",
                optional = false,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.CALL_PHONE),
                runtimePermission = Manifest.permission.CALL_PHONE,
                settingsIntent = appDetailsIntent,
                troubleTip = "If permanently denied, open App Info → Permissions → Phone → Allow."
            ),
            PermissionAuditItem(
                id = "read_phone_state",
                name = "Phone State & SIM Info",
                section = PermissionSection.BASIC,
                featureUsedBy = "Dual-SIM Router, In-Call Screen",
                reason = "Reads active SIM subscriptions to enforce default SIM routing without silent fallback.",
                optional = false,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.READ_PHONE_STATE),
                runtimePermission = Manifest.permission.READ_PHONE_STATE,
                settingsIntent = appDetailsIntent
            ),
            PermissionAuditItem(
                id = "read_contacts",
                name = "Read Contacts",
                section = PermissionSection.BASIC,
                featureUsedBy = "Contacts, Caller ID, T9 Search",
                reason = "Displays contact names, photos, and T9 search suggestions offline on device.",
                optional = false,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.READ_CONTACTS),
                runtimePermission = Manifest.permission.READ_CONTACTS,
                settingsIntent = appDetailsIntent
            ),
            PermissionAuditItem(
                id = "read_call_log",
                name = "Read Call Logs",
                section = PermissionSection.BASIC,
                featureUsedBy = "Recent Calls, Missed Filters, Insights",
                reason = "Loads call history, timestamps, durations, and SIM labels locally.",
                optional = false,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.READ_CALL_LOG),
                runtimePermission = Manifest.permission.READ_CALL_LOG,
                settingsIntent = appDetailsIntent
            ),
            PermissionAuditItem(
                id = "answer_calls",
                name = "Answer Phone Calls",
                section = PermissionSection.BASIC,
                featureUsedBy = "Heads-up Banner, Dynamic Island, In-Call UI",
                reason = "Lets notification buttons and Dynamic Island answer or decline incoming calls.",
                optional = false,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.ANSWER_PHONE_CALLS),
                runtimePermission = Manifest.permission.ANSWER_PHONE_CALLS,
                settingsIntent = appDetailsIntent
            ),
            PermissionAuditItem(
                id = "notifications",
                name = "Post Notifications",
                section = PermissionSection.BASIC,
                featureUsedBy = "Gaming Heads-Up, Ongoing Call Controls, Missed Calls",
                reason = "Required on Android 13+ for incoming call banners and live Speaker/Mute/End notifications.",
                optional = false,
                minApiNote = "Android 13+ runtime",
                granted = notifPosted,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else null,
                settingsIntent = notifSettingsIntent,
                troubleTip = "Realme UI may disable heads-up banners per channel; enable Banner inside Notification Settings."
            ),

            // Advanced Permissions
            PermissionAuditItem(
                id = "default_dialer",
                name = "Default Phone App Role",
                section = PermissionSection.ADVANCED,
                featureUsedBy = "InCallService, Full-Screen Call UI, Dynamic Island",
                reason = "Android requires the default dialer role to render custom incoming/outgoing/ongoing screens.",
                optional = false,
                minApiNote = "Android 10+ RoleManager",
                granted = DialerRoleManager.isDefaultDialer(context),
                settingsIntent = DialerRoleManager.buildRequestRoleIntent(context) ?: appDetailsIntent,
                troubleTip = "If prompted role dialog doesn't show, set in Settings → Apps → Default Apps → Phone."
            ),
            PermissionAuditItem(
                id = "write_call_log",
                name = "Write Call Log",
                section = PermissionSection.ADVANCED,
                featureUsedBy = "Call Log Notes / Delete Selected",
                reason = "Needed only if modifying or deleting device call log entries.",
                optional = true,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.WRITE_CALL_LOG),
                runtimePermission = Manifest.permission.WRITE_CALL_LOG,
                settingsIntent = appDetailsIntent
            ),
            PermissionAuditItem(
                id = "phone_numbers",
                name = "Read Phone Numbers",
                section = PermissionSection.ADVANCED,
                featureUsedBy = "Dual-SIM Labels",
                reason = "Shows SIM slot numbers alongside carrier names in the SIM picker.",
                optional = true,
                minApiNote = "Android 8+",
                granted = DialerRoleManager.hasPermission(context, Manifest.permission.READ_PHONE_NUMBERS),
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Manifest.permission.READ_PHONE_NUMBERS else null,
                settingsIntent = appDetailsIntent
            ),

            // Special Android Access
            PermissionAuditItem(
                id = "overlay",
                name = "Display Over Other Apps",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "Floating Dynamic Island Over Games",
                reason = "Shows the interactive Dynamic Island pill floating cleanly over active games and apps.",
                optional = true,
                minApiNote = "SYSTEM_ALERT_WINDOW",
                granted = overlayGranted,
                settingsIntent = overlayIntent,
                troubleTip = "Without this, Gaming Mode safely uses compact heads-up notifications instead of interrupting games."
            ),
            PermissionAuditItem(
                id = "usage_access",
                name = "Usage Access",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "App Selection Centre & Auto Game Detection",
                reason = "Detects which foreground app/game is open to apply Dynamic Island vs Full Screen automatically.",
                optional = true,
                minApiNote = "PACKAGE_USAGE_STATS",
                granted = usageGranted,
                settingsIntent = usageIntent,
                troubleTip = "You can also toggle Manual Gaming Mode override without granting Usage Access."
            ),
            PermissionAuditItem(
                id = "battery_opt",
                name = "Ignore Battery Optimizations",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "Reliable Call Notifications on Realme UI",
                reason = "Prevents aggressive background kills on 4 GB RAM Realme UI during long gaming sessions.",
                optional = true,
                minApiNote = "Android 6+",
                granted = isIgnoringBattery,
                settingsIntent = batteryIntent
            ),
            PermissionAuditItem(
                id = "install_unknown",
                name = "Install Unknown Apps",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "In-Place APK Update Installer",
                reason = "Required only if launching a verified signed update APK from inside Project & APK Manager.",
                optional = true,
                minApiNote = "Android 8+",
                granted = canInstallApk,
                settingsIntent = unknownSourcesIntent
            ),
            PermissionAuditItem(
                id = "dnd_policy",
                name = "Do Not Disturb Policy Access",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "Status Indicator (Silent Mode respected)",
                reason = "Optional policy check; Dialer 3.0 always respects your Android Silent/Vibrate mode automatically.",
                optional = true,
                minApiNote = "Android 6+",
                granted = notifPolicyGranted,
                settingsIntent = dndIntent
            ),
            PermissionAuditItem(
                id = "unsupported_call_rec",
                name = "Secret / Unrestricted Call Recording",
                section = PermissionSection.SPECIAL,
                featureUsedBy = "Not Supported",
                reason = "Android 13 restricts third-party call audio capture for privacy and legal compliance. Not faked.",
                optional = true,
                minApiNote = "Blocked on Android 10–13",
                granted = false,
                supported = false
            )
        )
    }

    private fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}

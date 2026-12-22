package com.sonic.dialer2.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.SubscriptionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Single central outgoing-call routing manager for Dialer 2.0.
 *
 * Every entry point (Dialpad, Contacts, Recents, Missed Callbacks, Notification
 * Actions, Favorites) MUST invoke placeCall(...) or resolveRoute(...).
 *
 * Guarantees:
 * 1. Incoming call SIM metadata NEVER overrides the configured default SIM.
 * 2. If SIM 2 is configured and unavailable, returns BlockedUnavailable —
 *    NEVER silently falls back to SIM 1.
 * 3. Emergency numbers always bypass user SIM policy.
 */
class CentralSimRouter(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _policy = MutableStateFlow(loadPolicy())
    val policy: StateFlow<SimPolicy> = _policy.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<RouteAuditEntry>>(emptyList())
    val auditLogs: StateFlow<List<RouteAuditEntry>> = _auditLogs.asStateFlow()

    fun setPolicy(next: SimPolicy) {
        _policy.value = next
        prefs.edit().putString(KEY_POLICY, next.name).apply()
    }

    private fun loadPolicy(): SimPolicy {
        val raw = prefs.getString(KEY_POLICY, SimPolicy.ASK_EVERY_TIME.name)
        return runCatching { SimPolicy.valueOf(raw ?: SimPolicy.ASK_EVERY_TIME.name) }
            .getOrDefault(SimPolicy.ASK_EVERY_TIME)
    }

    @SuppressLint("MissingPermission")
    fun listSimAccounts(): List<SimAccountInfo> {
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return emptyList()
        val subMgr = context.getSystemService(SubscriptionManager::class.java)
        val hasPhoneState = DialerRoleManager.hasPermission(context, Manifest.permission.READ_PHONE_STATE)
        if (!hasPhoneState) return emptyList()

        val activeSubs = runCatching { subMgr?.activeSubscriptionInfoList.orEmpty() }.getOrDefault(emptyList())
        val handles: List<PhoneAccountHandle> = runCatching { telecom.callCapablePhoneAccounts.orEmpty() }.getOrDefault(emptyList())

        return handles.mapIndexed { index, handle ->
            val account: PhoneAccount? = runCatching { telecom.getPhoneAccount(handle) }.getOrNull()
            val matchedSub = activeSubs.firstOrNull { sub ->
                handle.id.contains(sub.subscriptionId.toString()) ||
                    (sub.iccId != null && handle.id.contains(sub.iccId))
            } ?: activeSubs.getOrNull(index)

            val slotIndex = matchedSub?.simSlotIndex ?: index
            val carrier = matchedSub?.carrierName?.toString()
                ?: account?.label?.toString()
                ?: "SIM ${slotIndex + 1}"
            val number = matchedSub?.number.orEmpty()

            SimAccountInfo(
                slotIndex = slotIndex,
                subscriptionId = matchedSub?.subscriptionId ?: -1,
                accountHandle = handle,
                handleKey = "${handle.componentName.flattenToShortString()}/${handle.id}",
                displayName = "SIM ${slotIndex + 1}",
                carrierName = carrier,
                number = number,
                available = account?.isEnabled ?: true
            )
        }.sortedBy { it.slotIndex }
    }

    /**
     * Pure resolution logic testable on JVM without an Android device.
     */
    fun resolveRoutePure(
        number: String,
        entryPoint: CallEntryPoint,
        configuredPolicy: SimPolicy,
        availableAccounts: List<SimAccountInfo>,
        isEmergency: Boolean,
        incomingSimSlotIgnored: Int? = null
    ): CallRouteResult {
        if (isEmergency) {
            recordAudit(number, CallEntryPoint.EMERGENCY, configuredPolicy, "EMERGENCY", "emergency_bypass")
            return CallRouteResult.Routed(handle = null, isEmergency = true, simLabel = "Emergency")
        }

        if (configuredPolicy == SimPolicy.ASK_EVERY_TIME) {
            recordAudit(number, entryPoint, configuredPolicy, null, "prompted")
            return CallRouteResult.NeedsSelection(
                accounts = availableAccounts.filter { it.available },
                number = number,
                entryPoint = entryPoint
            )
        }

        val targetSlot = if (configuredPolicy == SimPolicy.SIM_1) 0 else 1
        val target = availableAccounts.firstOrNull { it.slotIndex == targetSlot }

        if (target == null || !target.available || target.accountHandle == null) {
            val label = "SIM ${targetSlot + 1}"
            val message = "$label is unavailable. Call blocked to prevent silent fallback to another SIM."
            recordAudit(number, entryPoint, configuredPolicy, null, "blocked_unavailable", message)
            return CallRouteResult.BlockedUnavailable(message)
        }

        val ignoredNote = if (incomingSimSlotIgnored != null && incomingSimSlotIgnored != targetSlot) {
            " (ignored incoming SIM ${incomingSimSlotIgnored + 1})"
        } else {
            ""
        }

        recordAudit(
            destinationNumber = number,
            entryPoint = entryPoint,
            policy = configuredPolicy,
            resolvedHandleKey = target.handleKey,
            outcome = "routed$ignoredNote"
        )
        return CallRouteResult.Routed(
            handle = target.accountHandle,
            isEmergency = false,
            simLabel = "${target.displayName} · ${target.carrierName}"
        )
    }

    @SuppressLint("MissingPermission")
    fun placeCall(
        rawNumber: String,
        entryPoint: CallEntryPoint,
        explicitSimSlotOverride: Int? = null,
        incomingSimSlotIgnored: Int? = null
    ): CallRouteResult {
        val number = rawNumber.trim()
        if (number.isEmpty()) {
            return CallRouteResult.BlockedUnavailable("Phone number is empty.")
        }

        if (!DialerRoleManager.hasPermission(context, Manifest.permission.CALL_PHONE)) {
            return CallRouteResult.BlockedUnavailable("CALL_PHONE permission is required to place calls.")
        }

        val isEmergency = PhoneNumberUtils.isEmergencyNumber(number)
        val accounts = listSimAccounts()

        val resolution = if (explicitSimSlotOverride != null && !isEmergency) {
            val chosen = accounts.firstOrNull { it.slotIndex == explicitSimSlotOverride && it.available }
            if (chosen?.accountHandle != null) {
                recordAudit(number, entryPoint, _policy.value, chosen.handleKey, "user_selected")
                CallRouteResult.Routed(chosen.accountHandle, false, "${chosen.displayName} · ${chosen.carrierName}")
            } else {
                CallRouteResult.BlockedUnavailable("Selected SIM ${explicitSimSlotOverride + 1} is unavailable.")
            }
        } else {
            resolveRoutePure(
                number = number,
                entryPoint = entryPoint,
                configuredPolicy = _policy.value,
                availableAccounts = accounts,
                isEmergency = isEmergency,
                incomingSimSlotIgnored = incomingSimSlotIgnored
            )
        }

        if (resolution is CallRouteResult.Routed) {
            val telecom = context.getSystemService(TelecomManager::class.java)
                ?: return CallRouteResult.BlockedUnavailable("Telecom service unavailable.")

            val uri = Uri.fromParts("tel", number, null)
            val extras = Bundle().apply {
                if (!resolution.isEmergency && resolution.handle != null) {
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, resolution.handle)
                }
            }

            runCatching {
                telecom.placeCall(uri, extras)
            }.onFailure { err ->
                return CallRouteResult.BlockedUnavailable(err.message ?: "Unable to initiate call.")
            }
        }

        return resolution
    }

    private fun recordAudit(
        destinationNumber: String,
        entryPoint: CallEntryPoint,
        policy: SimPolicy,
        resolvedHandleKey: String?,
        outcome: String,
        blockedReason: String? = null
    ) {
        val entry = RouteAuditEntry(
            timestampMillis = System.currentTimeMillis(),
            destinationNumber = destinationNumber,
            entryPoint = entryPoint,
            policy = policy,
            resolvedHandleKey = resolvedHandleKey,
            outcome = outcome,
            blockedReason = blockedReason
        )
        _auditLogs.value = (listOf(entry) + _auditLogs.value).take(50)
        runCatching {
            prefs.edit().putString(KEY_LOGS, json.encodeToString(_auditLogs.value)).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "dialer2_sim_router"
        private const val KEY_POLICY = "default_sim_policy"
        private const val KEY_LOGS = "routing_audit_logs"
    }
}

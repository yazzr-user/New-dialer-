package com.sonic.dialer2.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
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

class CentralSimRouter(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _policy = MutableStateFlow(loadPolicy())
    val policy: StateFlow<SimPolicy> = _policy.asStateFlow()

    private val _auditLogs = MutableStateFlow(loadAuditLogs())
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

    private fun loadAuditLogs(): List<RouteAuditEntry> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RouteAuditEntry>>(raw) }.getOrDefault(emptyList())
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
            val number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && matchedSub != null) {
                runCatching { subMgr?.getPhoneNumber(matchedSub.subscriptionId).orEmpty() }.getOrDefault("")
            } else {
                @Suppress("DEPRECATION")
                matchedSub?.number.orEmpty()
            }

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

        @Suppress("DEPRECATION")
        val isEmergency = PhoneNumberUtils.isEmergencyNumber(number)
        val accounts = listSimAccounts()

        val decision = if (explicitSimSlotOverride != null && !isEmergency) {
            val chosen = accounts.firstOrNull { it.slotIndex == explicitSimSlotOverride && it.available }
            if (chosen?.accountHandle != null) {
                PureRouteDecision(
                    result = CallRouteResult.Routed(chosen.accountHandle, false, "${chosen.displayName} · ${chosen.carrierName}"),
                    entryPoint = entryPoint,
                    handleKey = chosen.handleKey,
                    outcome = "user_selected"
                )
            } else {
                val msg = "Selected SIM ${explicitSimSlotOverride + 1} is unavailable."
                PureRouteDecision(
                    result = CallRouteResult.BlockedUnavailable(msg),
                    entryPoint = entryPoint,
                    handleKey = null,
                    outcome = "blocked_unavailable",
                    blockedReason = msg
                )
            }
        } else {
            evaluateRoutePolicy(
                number = number,
                entryPoint = entryPoint,
                configuredPolicy = _policy.value,
                availableAccounts = accounts,
                isEmergency = isEmergency,
                incomingSimSlotIgnored = incomingSimSlotIgnored,
                requireNonNullHandle = true
            )
        }

        recordAudit(
            destinationNumber = number,
            entryPoint = decision.entryPoint,
            policy = _policy.value,
            resolvedHandleKey = decision.handleKey,
            outcome = decision.outcome,
            blockedReason = decision.blockedReason
        )

        val resolution = decision.result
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

    data class PureRouteDecision(
        val result: CallRouteResult,
        val entryPoint: CallEntryPoint,
        val handleKey: String?,
        val outcome: String,
        val blockedReason: String? = null
    )

    companion object {
        private const val PREFS_NAME = "dialer2_sim_router"
        private const val KEY_POLICY = "default_sim_policy"
        private const val KEY_LOGS = "routing_audit_logs"

        fun evaluateRoutePolicy(
            number: String,
            entryPoint: CallEntryPoint,
            configuredPolicy: SimPolicy,
            availableAccounts: List<SimAccountInfo>,
            isEmergency: Boolean,
            incomingSimSlotIgnored: Int? = null,
            requireNonNullHandle: Boolean = true
        ): PureRouteDecision {
            if (isEmergency) {
                return PureRouteDecision(
                    result = CallRouteResult.Routed(handle = null, isEmergency = true, simLabel = "Emergency"),
                    entryPoint = CallEntryPoint.EMERGENCY,
                    handleKey = "EMERGENCY",
                    outcome = "emergency_bypass"
                )
            }

            if (configuredPolicy == SimPolicy.ASK_EVERY_TIME) {
                return PureRouteDecision(
                    result = CallRouteResult.NeedsSelection(
                        accounts = availableAccounts.filter { it.available },
                        number = number,
                        entryPoint = entryPoint
                    ),
                    entryPoint = entryPoint,
                    handleKey = null,
                    outcome = "prompted"
                )
            }

            val targetSlot = if (configuredPolicy == SimPolicy.SIM_1) 0 else 1
            val target = availableAccounts.firstOrNull { it.slotIndex == targetSlot }

            if (target == null || !target.available || (requireNonNullHandle && target.accountHandle == null)) {
                val label = "SIM ${targetSlot + 1}"
                val message = "$label is unavailable. Call blocked to prevent silent fallback to another SIM."
                return PureRouteDecision(
                    result = CallRouteResult.BlockedUnavailable(message),
                    entryPoint = entryPoint,
                    handleKey = null,
                    outcome = "blocked_unavailable",
                    blockedReason = message
                )
            }

            val ignoredNote = if (incomingSimSlotIgnored != null && incomingSimSlotIgnored != targetSlot) {
                " (ignored incoming SIM ${incomingSimSlotIgnored + 1})"
            } else {
                ""
            }

            return PureRouteDecision(
                result = CallRouteResult.Routed(
                    handle = target.accountHandle,
                    isEmergency = false,
                    simLabel = "${target.displayName} · ${target.carrierName}"
                ),
                entryPoint = entryPoint,
                handleKey = target.handleKey,
                outcome = "routed$ignoredNote"
            )
        }
    }
}

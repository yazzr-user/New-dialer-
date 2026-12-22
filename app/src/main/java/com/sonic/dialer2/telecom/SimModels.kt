package com.sonic.dialer2.telecom

import android.telecom.PhoneAccountHandle
import kotlinx.serialization.Serializable

@Serializable
enum class SimPolicy {
    SIM_1,
    SIM_2,
    ASK_EVERY_TIME
}

@Serializable
enum class CallEntryPoint {
    DIALPAD,
    CONTACTS,
    RECENTS,
    MISSED_CALLBACK,
    NOTIFICATION_ACTION,
    FAVORITES,
    EMERGENCY
}

data class SimAccountInfo(
    val slotIndex: Int, // 0 = SIM 1, 1 = SIM 2
    val subscriptionId: Int,
    val accountHandle: PhoneAccountHandle?,
    val handleKey: String,
    val displayName: String,
    val carrierName: String,
    val number: String,
    val available: Boolean
)

@Serializable
data class RouteAuditEntry(
    val timestampMillis: Long,
    val destinationNumber: String,
    val entryPoint: CallEntryPoint,
    val policy: SimPolicy,
    val resolvedHandleKey: String?,
    val outcome: String,
    val blockedReason: String? = null
)

sealed class CallRouteResult {
    data class Routed(val handle: PhoneAccountHandle?, val isEmergency: Boolean, val simLabel: String) : CallRouteResult()
    data class NeedsSelection(val accounts: List<SimAccountInfo>, val number: String, val entryPoint: CallEntryPoint) : CallRouteResult()
    data class BlockedUnavailable(val message: String) : CallRouteResult()
}

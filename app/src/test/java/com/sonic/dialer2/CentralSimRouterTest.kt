package com.sonic.dialer2

import com.sonic.dialer2.telecom.CallEntryPoint
import com.sonic.dialer2.telecom.CallRouteResult
import com.sonic.dialer2.telecom.CentralSimRouter
import com.sonic.dialer2.telecom.SimAccountInfo
import com.sonic.dialer2.telecom.SimPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CentralSimRouterTest {

    private val sim1 = SimAccountInfo(
        slotIndex = 0,
        subscriptionId = 1,
        accountHandle = null,
        handleKey = "sim1",
        displayName = "SIM 1",
        carrierName = "Jio",
        number = "+919000000001",
        available = true
    )

    private val sim2Available = SimAccountInfo(
        slotIndex = 1,
        subscriptionId = 2,
        accountHandle = null,
        handleKey = "sim2",
        displayName = "SIM 2",
        carrierName = "Airtel",
        number = "+919000000002",
        available = true
    )

    private val sim2Unavailable = sim2Available.copy(available = false)

    @Test
    fun sim2UnavailableNeverSilentlyFallsBackToSim1() {
        val decision = CentralSimRouter.evaluateRoutePolicy(
            number = "+919820451230",
            entryPoint = CallEntryPoint.DIALPAD,
            configuredPolicy = SimPolicy.SIM_2,
            availableAccounts = listOf(sim1, sim2Unavailable),
            isEmergency = false,
            requireNonNullHandle = false
        )
        assertTrue(decision.result is CallRouteResult.BlockedUnavailable)
        assertEquals("blocked_unavailable", decision.outcome)
    }

    @Test
    fun incomingSimNeverOverridesConfiguredDefaultSim() {
        val decision = CentralSimRouter.evaluateRoutePolicy(
            number = "+919820451230",
            entryPoint = CallEntryPoint.MISSED_CALLBACK,
            configuredPolicy = SimPolicy.SIM_2,
            availableAccounts = listOf(sim1, sim2Available),
            isEmergency = false,
            incomingSimSlotIgnored = 0,
            requireNonNullHandle = false
        )
        val routed = decision.result as CallRouteResult.Routed
        assertTrue(routed.simLabel.startsWith("SIM 2"))
        assertTrue(decision.outcome.contains("ignored incoming SIM 1"))
    }

    @Test
    fun askEveryTimeReturnsOnlyAvailableAccounts() {
        val decision = CentralSimRouter.evaluateRoutePolicy(
            number = "+919820451230",
            entryPoint = CallEntryPoint.CONTACTS,
            configuredPolicy = SimPolicy.ASK_EVERY_TIME,
            availableAccounts = listOf(sim1, sim2Unavailable),
            isEmergency = false,
            requireNonNullHandle = false
        )
        val prompt = decision.result as CallRouteResult.NeedsSelection
        assertEquals(1, prompt.accounts.size)
        assertEquals("sim1", prompt.accounts.first().handleKey)
    }

    @Test
    fun emergencyCallAlwaysBypassesSimPolicy() {
        val decision = CentralSimRouter.evaluateRoutePolicy(
            number = "112",
            entryPoint = CallEntryPoint.DIALPAD,
            configuredPolicy = SimPolicy.SIM_2,
            availableAccounts = listOf(sim1, sim2Unavailable),
            isEmergency = true,
            requireNonNullHandle = false
        )
        val routed = decision.result as CallRouteResult.Routed
        assertTrue(routed.isEmergency)
        assertEquals(CallEntryPoint.EMERGENCY, decision.entryPoint)
    }
}

package com.murodai.app

import com.murodai.app.ai.orchestrator.RouteDecision
import com.murodai.app.ai.orchestrator.RoutingInput
import com.murodai.app.ai.orchestrator.RoutingPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingPolicyTest {
    private fun input(
        local: Boolean = false, online: Boolean = false, net: Boolean = true,
        offlineOnly: Boolean = false, preferOnline: Boolean = false, stressed: Boolean = false,
    ) = RoutingInput(local, online, net, offlineOnly, preferOnline, stressed)

    @Test fun localPreferredWhenReady() =
        assertEquals(RouteDecision.Local, RoutingPolicy.decide(input(local = true, online = true)))

    @Test fun onlineWhenNoLocal() =
        assertEquals(RouteDecision.Online, RoutingPolicy.decide(input(online = true)))

    @Test fun offlineOnlyNeverGoesOnline() =
        assertTrue(RoutingPolicy.decide(input(online = true, offlineOnly = true)) is RouteDecision.Unavailable)

    @Test fun noNetworkFallsBackToLocal() =
        assertEquals(RouteDecision.Local, RoutingPolicy.decide(input(local = true, online = true, net = false, preferOnline = true)))

    @Test fun stressedDeviceOffloadsToOnline() =
        assertEquals(RouteDecision.Online, RoutingPolicy.decide(input(local = true, online = true, stressed = true)))

    @Test fun stressedButOfflineStaysLocal() =
        assertEquals(RouteDecision.Local, RoutingPolicy.decide(input(local = true, online = true, stressed = true, offlineOnly = true)))

    @Test fun nothingAvailable() =
        assertTrue(RoutingPolicy.decide(input()) is RouteDecision.Unavailable)
}

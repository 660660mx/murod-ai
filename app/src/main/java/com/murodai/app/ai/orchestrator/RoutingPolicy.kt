package com.murodai.app.ai.orchestrator

data class RoutingInput(
    val localReady: Boolean,
    val onlineConfigured: Boolean,
    val networkAvailable: Boolean,
    val offlineOnly: Boolean,
    val preferOnline: Boolean,
    val deviceStressed: Boolean,
)

sealed interface RouteDecision {
    data object Local : RouteDecision
    data object Online : RouteDecision
    data class Unavailable(val reason: String) : RouteDecision
}

/** Offline-first marshrutlash qoidalari. Sof funksiya — unit-testlar bilan tekshiriladi. */
object RoutingPolicy {
    fun decide(i: RoutingInput): RouteDecision {
        val onlinePossible = !i.offlineOnly && i.onlineConfigured && i.networkAvailable
        return when {
            i.localReady && !i.preferOnline && !(i.deviceStressed && onlinePossible) -> RouteDecision.Local
            onlinePossible -> RouteDecision.Online
            i.localReady -> RouteDecision.Local
            i.offlineOnly -> RouteDecision.Unavailable("Faqat-offlayn rejim yoqilgan, lekin lokal model yuklanmagan. \"Modellar\" bo'limida model tanlang.")
            !i.onlineConfigured -> RouteDecision.Unavailable("Lokal model yuklanmagan va onlayn provayder sozlanmagan.")
            else -> RouteDecision.Unavailable("Internet yo'q va lokal model yuklanmagan.")
        }
    }
}

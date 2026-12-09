package com.murodai.app.ai.orchestrator

import com.murodai.app.ai.provider.ChatTurn
import com.murodai.app.ai.provider.OpenAiCompatibleProvider
import com.murodai.app.ai.provider.ProviderConfig
import com.murodai.app.ai.runtime.LlmRuntime
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.core.system.DeviceMonitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

data class OrchestratedResponse(val route: RouteDecision, val intent: Intent, val stream: Flow<String>)

data class RoutingPrefs(val offlineOnly: Boolean, val preferOnline: Boolean)

/**
 * Markaziy orkestrator: Intent -> Marshrut (lokal/onlayn) -> Runtime -> Stream.
 * Barcha AI so'rovlar (chat, tarjima, OCR tushuntirish, kod generatsiya) shu yerdan o'tadi.
 */
class AiOrchestrator(
    private val localRuntime: LlmRuntime?,
    private val onlineProvider: OpenAiCompatibleProvider,
    private val deviceMonitor: DeviceMonitor,
) {
    fun route(prefs: RoutingPrefs, config: ProviderConfig): RouteDecision {
        val snapshot = deviceMonitor.snapshot()
        return RoutingPolicy.decide(
            RoutingInput(
                localReady = localRuntime?.state?.value is RuntimeState.Ready,
                onlineConfigured = config.isComplete,
                networkAvailable = snapshot.networkAvailable,
                offlineOnly = prefs.offlineOnly,
                preferOnline = prefs.preferOnline,
                deviceStressed = snapshot.isStressed,
            )
        )
    }

    fun chat(
        userText: String,
        history: List<ChatTurn>,
        basePrompt: String,
        memories: List<String>,
        prefs: RoutingPrefs,
        config: ProviderConfig,
        forcedIntent: Intent? = null,
    ): OrchestratedResponse {
        val intent = forcedIntent ?: IntentDetector.detect(userText)
        val system = PromptBuilder.systemPrompt(basePrompt, intent, memories)
        val route = route(prefs, config)
        val stream: Flow<String> = when (route) {
            RouteDecision.Local -> localRuntime!!.generate(PromptBuilder.localPrompt(system, history, userText))
            RouteDecision.Online -> onlineProvider.stream(config, PromptBuilder.onlineTurns(system, history, userText))
            is RouteDecision.Unavailable -> flowOf(route.reason)
        }
        return OrchestratedResponse(route, intent, stream)
    }
}

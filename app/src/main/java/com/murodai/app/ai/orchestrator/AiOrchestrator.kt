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

/**
 * Markaziy orkestrator: Intent -> Marshrut (lokal/onlayn) -> Runtime -> Stream.
 * Hamma so'rovlar shu yerdan o'tadi; UI dvigatellarni bevosita chaqirmaydi.
 */
class AiOrchestrator(
    private val localRuntime: LlmRuntime?,
    private val onlineProvider: OpenAiCompatibleProvider,
    private val deviceMonitor: DeviceMonitor,
) {
    fun handle(
        userText: String,
        history: List<ChatTurn>,
        basePrompt: String,
        offlineOnly: Boolean,
        preferOnline: Boolean,
        providerConfig: ProviderConfig,
    ): OrchestratedResponse {
        val intent = IntentDetector.detect(userText)
        val system = IntentDetector.systemPromptFor(intent, basePrompt)
        val snapshot = deviceMonitor.snapshot()
        val route = RoutingPolicy.decide(
            RoutingInput(
                localReady = localRuntime?.state?.value is RuntimeState.Ready,
                onlineConfigured = providerConfig.isComplete,
                networkAvailable = snapshot.networkAvailable,
                offlineOnly = offlineOnly,
                preferOnline = preferOnline,
                deviceStressed = snapshot.isStressed,
            )
        )
        val stream: Flow<String> = when (route) {
            RouteDecision.Local -> localRuntime!!.generate(userText, system)
            RouteDecision.Online -> {
                val turns = buildList {
                    add(ChatTurn("system", system))
                    addAll(history.takeLast(MAX_HISTORY_TURNS))
                    add(ChatTurn("user", userText))
                }
                onlineProvider.stream(providerConfig, turns)
            }
            is RouteDecision.Unavailable -> flowOf(route.reason)
        }
        return OrchestratedResponse(route, intent, stream)
    }

    companion object { const val MAX_HISTORY_TURNS = 20 }
}

package com.murodai.app.ai.service

import com.murodai.app.ai.orchestrator.AiOrchestrator
import com.murodai.app.ai.orchestrator.Intent
import com.murodai.app.ai.orchestrator.OrchestratedResponse
import com.murodai.app.ai.orchestrator.RouteDecision
import com.murodai.app.ai.orchestrator.RoutingPrefs
import com.murodai.app.ai.provider.ChatTurn
import com.murodai.app.ai.provider.ProviderConfig
import com.murodai.app.core.security.SecretStore
import com.murodai.app.core.settings.SettingsRepository
import com.murodai.app.memory.MemoryStore
import kotlinx.coroutines.flow.first

/** Ekranlar uchun yagona AI kirish nuqtasi: sozlamalar, kalit va xotirani o'zi qo'shadi. */
class AiService(
    private val orchestrator: AiOrchestrator,
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
    private val memory: MemoryStore,
) {
    private suspend fun context(): Triple<RoutingPrefs, ProviderConfig, String> {
        val s = settings.settings.first()
        val config = ProviderConfig(s.providerBaseUrl, s.providerModel, secrets.get(SecretStore.PROVIDER_API_KEY).orEmpty())
        return Triple(RoutingPrefs(s.offlineOnly, s.preferOnline), config, s.systemPrompt)
    }

    suspend fun chat(userText: String, history: List<ChatTurn>, useMemory: Boolean = true): OrchestratedResponse {
        val (prefs, config, base) = context()
        val memories = if (useMemory) memory.relevant(userText) else emptyList()
        return orchestrator.chat(userText, history, base, memories, prefs, config)
    }

    /** Bir martalik vazifa (tarjima, tushuntirish, kod yaratish). Suhbat tarixiga ta'sir qilmaydi. */
    suspend fun task(instruction: String, intent: Intent): OrchestratedResponse {
        val (prefs, config, base) = context()
        return orchestrator.chat(instruction, emptyList(), base, emptyList(), prefs, config, forcedIntent = intent)
    }

    /** Javobni to'liq matn sifatida yig'adi. Marshrut mavjud bo'lmasa sababini xato sifatida tashlaydi. */
    suspend fun taskText(instruction: String, intent: Intent, onChunk: (String) -> Unit = {}): String {
        val r = task(instruction, intent)
        if (r.route is RouteDecision.Unavailable) throw IllegalStateException(r.route.reason)
        val sb = StringBuilder()
        r.stream.collect { sb.append(it); onChunk(sb.toString()) }
        return sb.toString().trim()
    }

    suspend fun routeLabel(): String {
        val (prefs, config, _) = context()
        return when (orchestrator.route(prefs, config)) {
            RouteDecision.Local -> "Lokal AI"
            RouteDecision.Online -> "Onlayn AI"
            is RouteDecision.Unavailable -> "AI mavjud emas"
        }
    }
}

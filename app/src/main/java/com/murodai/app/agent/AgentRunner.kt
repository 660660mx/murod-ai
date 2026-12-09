package com.murodai.app.agent

import com.murodai.app.core.AppSettings
import com.murodai.app.engine.EngineHub
import com.murodai.app.engine.LlmEngine
import com.murodai.app.engine.Msg
import com.murodai.app.engine.Route
import com.murodai.app.knowledge.KHit
import com.murodai.app.knowledge.KnowledgeDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AgentEvent {
    /** Hozir yozilayotgan javob (asbob bloklarisiz). */
    data class Draft(val text: String) : AgentEvent
    data class ToolStarted(val name: String, val args: String) : AgentEvent
    data class ToolFinished(val name: String, val result: String) : AgentEvent
    data class Final(val text: String, val engine: String) : AgentEvent
    data class Failed(val message: String) : AgentEvent
}

/** Tizim promptini yig'ish — sof funksiya (unit-test). */
object AgentPrompt {
    fun build(
        persona: String,
        profilePersona: String,
        userName: String,
        facts: List<String>,
        hits: List<KHit>,
        toolsText: String,
        now: Date = Date(),
    ): String = buildString {
        append(persona.trim())
        if (profilePersona.isNotBlank()) append("\n\nROLING: ").append(profilePersona.trim())
        append("\n\nBugun: ").append(SimpleDateFormat("yyyy-MM-dd, EEEE", Locale.US).format(now)).append('.')
        if (userName.isNotBlank()) append(" Foydalanuvchi ismi: ").append(userName.trim()).append('.')
        if (facts.isNotEmpty()) {
            append("\n\nFOYDALANUVCHI HAQIDA XOTIRA:\n"); facts.forEach { append("- ").append(it).append('\n') }
        }
        if (hits.isNotEmpty()) {
            append("\n\nBILIM BAZASIDAN (kerak bo'lsa foydalan, manbasini ayt):\n")
            hits.forEach { append("• [").append(it.title).append("] ").append(it.text.take(600).replace('\n', ' ')).append('\n') }
        }
        if (toolsText.isNotBlank()) append("\n\n").append(toolsText)
    }
}

/**
 * Agent tsikli: model o'ylaydi → kerak bo'lsa asbob chaqiradi → natijani ko'radi → yana o'ylaydi.
 * Har qanday dvigatel bilan ishlaydi (lokal GGUF/LiteRT yoki onlayn API).
 */
class AgentRunner(
    private val hub: EngineHub,
    private val db: KnowledgeDb,
    private val tools: BuiltinTools,
) {
    fun pickEngine(profile: AgentProfile, s: AppSettings): Pair<LlmEngine?, String?> {
        profile.engine?.let { name ->
            if (name.equals("local", true)) hub.activeLocal.value?.let { return it to null }
            else hub.remote(name)?.let { if (!s.offlineOnly) return it to null }
        }
        return when (val r = hub.route(s)) {
            is Route.Use -> r.engine to null
            is Route.None -> null to r.reason
        }
    }

    fun run(history: List<Msg>, profile: AgentProfile, s: AppSettings, ctx: ToolContext, useTools: Boolean = true): Flow<AgentEvent> = flow {
        val (engine, reason) = pickEngine(profile, s)
        if (engine == null) { emit(AgentEvent.Failed(reason ?: "AI tayyor emas")); return@flow }
        val query = history.lastOrNull { it.role == "user" }?.content.orEmpty()
        val facts = runCatching { db.relevantFacts(query, 8) }.getOrDefault(emptyList())
        val hits = runCatching { db.search(query, 3) }.getOrDefault(emptyList())
        val toolList = if (useTools) tools.forProfile(profile) else emptyList()
        val system = AgentPrompt.build(s.persona, profile.persona, s.userName, facts, hits, if (toolList.isEmpty()) "" else ToolProtocol.instructions(toolList))
        val convo = mutableListOf(Msg("system", system)).apply { addAll(history) }
        val seen = HashSet<String>()
        val maxSteps = s.agentMaxSteps.coerceIn(1, 12)

        try {
            for (step in 0..maxSteps) {
                val last = step == maxSteps
                if (last) convo += Msg("user", "Endi asboblarsiz, to'plangan ma'lumot asosida yakuniy javob ber.")
                val sb = StringBuilder()
                engine.generate(convo, 1536).collect { piece ->
                    sb.append(piece)
                    emit(AgentEvent.Draft(visible(sb.toString())))
                }
                val text = sb.toString()
                val call = if (last || toolList.isEmpty()) null else ToolProtocol.parse(text)
                val tool = call?.let { c -> toolList.firstOrNull { it.name == c.name } }
                if (call == null) {
                    emit(AgentEvent.Final(ToolProtocol.strip(text).ifBlank { "(bo'sh javob)" }, engine.title)); return@flow
                }
                val key = call.name + call.args.toString()
                emit(AgentEvent.ToolStarted(call.name, call.args.toString()))
                val result = when {
                    tool == null -> "Xato: \"${call.name}\" degan asbob yo'q. Mavjud: ${toolList.joinToString { it.name }}"
                    !seen.add(key) -> "Bu asbob shu argumentlar bilan allaqachon chaqirildi. Natijadan foydalanib javob ber."
                    else -> try { tool.run(call.args, ctx) } catch (c: CancellationException) { throw c } catch (t: Throwable) { "Xato: ${t.message}" }
                }
                emit(AgentEvent.ToolFinished(call.name, result))
                convo += Msg("assistant", text)
                convo += Msg("user", "ASBOB NATIJASI (${call.name}):\n" + result.take(6000))
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            emit(AgentEvent.Failed("${engine.title}: ${t.message ?: t::class.simpleName}"))
        }
    }

    /** Bir martalik oddiy vazifa (tarjima, tavsif, kod) — asboblarsiz, oqim bilan. */
    suspend fun task(prompt: String, s: AppSettings, system: String? = null, onPartial: (String) -> Unit = {}): String {
        val (engine, reason) = pickEngine(BuiltinAgents.UNIVERSAL, s)
        engine ?: return reason ?: "AI tayyor emas"
        val msgs = listOfNotNull(Msg("system", system ?: s.persona), Msg("user", prompt))
        val sb = StringBuilder()
        engine.generate(msgs, 2048).collect { sb.append(it); onPartial(sb.toString()) }
        return sb.toString().trim()
    }

    companion object {
        fun visible(text: String): String {
            val i = listOf(text.indexOf("```tool"), text.indexOf("<tool>")).filter { it >= 0 }.minOrNull() ?: return text
            return text.substring(0, i).trimEnd()
        }

        fun extractCodeBlock(text: String, preferLang: String? = null): String? {
            val re = Regex("```([a-zA-Z0-9_+-]*)[ \\t]*\\r?\\n([\\s\\S]*?)```")
            val blocks = re.findAll(text).map { it.groupValues[1].lowercase() to it.groupValues[2] }.toList()
            if (blocks.isEmpty()) return null
            return (blocks.firstOrNull { preferLang != null && it.first == preferLang } ?: blocks.maxBy { it.second.length }).second.trim()
        }
    }
}

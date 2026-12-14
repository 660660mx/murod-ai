package com.murodai.app.buildx.ai

import com.murodai.app.engine.Msg
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** Tayyor HTTP so'rov (tarmoqqa bog'liq emas — unit-test qilinadi). */
data class HttpSpec(val url: String, val headers: Map<String, String>, val body: String) {
    /** Diagnostika uchun: kalitlar yashirilgan ko'rinish. */
    fun redacted(): String = "POST " + com.murodai.app.buildx.core.Redactor.redact(url) + " " +
        headers.mapValues { (k, v) -> if (k.equals("authorization", true) || k.contains("key", true)) "***" else v }
}

/** Javobdan ajratilgan natija. Token soni faqat provayder qaytargan bo'lsa (taxmin emas). */
data class ParsedReply(val text: String, val inputTokens: Int? = null, val outputTokens: Int? = null)

class AdapterException(message: String) : Exception(message)

/**
 * Har bir protokol uchun so'rov yasash va javobni o'qish (master prompt 3.1: "barcha provayderlar bir xil formatda deb o'ylamang").
 */
object ProtocolAdapters {

    fun buildRequest(p: ProviderConfig, model: String, messages: List<Msg>, maxTokens: Int, key: String?): HttpSpec {
        val base = p.baseUrl.trimEnd('/')
        val headers = linkedMapOf("Content-Type" to "application/json")
        val (path, body) = when (p.protocol) {
            ApiProtocol.OPENAI_CHAT -> "/chat/completions" to JSONObject()
                .put("model", model).put("max_tokens", maxTokens).put("stream", false)
                .put("messages", JSONArray().apply { messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) } })
                .toString()

            ApiProtocol.ANTHROPIC_MESSAGES -> {
                headers["anthropic-version"] = "2023-06-01"
                val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }
                val turns = mergeTurns(messages.filter { it.role != "system" })
                "/messages" to JSONObject().put("model", model).put("max_tokens", maxTokens)
                    .apply { if (system.isNotBlank()) put("system", system) }
                    .put("messages", JSONArray().apply { turns.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) } })
                    .toString()
            }

            ApiProtocol.GEMINI_GENERATE -> {
                val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }
                val turns = mergeTurns(messages.filter { it.role != "system" })
                "/models/${model}:generateContent" to JSONObject()
                    .apply { if (system.isNotBlank()) put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))) }
                    .put("contents", JSONArray().apply {
                        turns.forEach {
                            put(JSONObject().put("role", if (it.role == "assistant") "model" else "user")
                                .put("parts", JSONArray().put(JSONObject().put("text", it.content))))
                        }
                    })
                    .put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens))
                    .toString()
            }

            ApiProtocol.CUSTOM_TEMPLATE -> {
                if (p.bodyTemplate.isBlank()) throw AdapterException("${p.name}: so'rov shabloni bo'sh")
                (p.path.ifBlank { "" }) to fillTemplate(p.bodyTemplate, model, messages, maxTokens)
            }
        }
        var url = base + (if (p.protocol == ApiProtocol.CUSTOM_TEMPLATE) p.path.takeIf { it.isNotBlank() }?.let { "/" + it.trimStart('/') }.orEmpty() else path)
        if (!key.isNullOrBlank()) when (p.auth) {
            AuthType.BEARER -> headers["Authorization"] = "Bearer $key"
            AuthType.HEADER -> headers[p.authName.ifBlank { defaultHeader(p.protocol) }] = key
            AuthType.QUERY -> url += (if ('?' in url) "&" else "?") + p.authName.ifBlank { "key" } + "=" + URLEncoder.encode(key, "UTF-8")
            AuthType.NONE -> Unit
        }
        return HttpSpec(url, headers, body)
    }

    fun parseReply(p: ProviderConfig, raw: String): ParsedReply {
        val o = try { JSONObject(raw) } catch (e: Exception) { throw AdapterException("Javob JSON emas: ${raw.take(160)}") }
        o.optJSONObject("error")?.let { throw AdapterException("Provayder xatosi: " + (it.optString("message").ifBlank { it.toString().take(200) })) }
        return when (p.protocol) {
            ApiProtocol.OPENAI_CHAT -> {
                val text = o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                    ?: throw AdapterException("choices[0].message.content topilmadi")
                val u = o.optJSONObject("usage")
                ParsedReply(text, u?.optIntOrNull("prompt_tokens"), u?.optIntOrNull("completion_tokens"))
            }
            ApiProtocol.ANTHROPIC_MESSAGES -> {
                val parts = o.optJSONArray("content") ?: throw AdapterException("content topilmadi")
                val text = (0 until parts.length()).mapNotNull { parts.optJSONObject(it) }
                    .filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
                val u = o.optJSONObject("usage")
                ParsedReply(text, u?.optIntOrNull("input_tokens"), u?.optIntOrNull("output_tokens"))
            }
            ApiProtocol.GEMINI_GENERATE -> {
                val parts = o.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    ?: throw AdapterException("candidates[0].content.parts topilmadi")
                val text = (0 until parts.length()).joinToString("") { parts.optJSONObject(it)?.optString("text").orEmpty() }
                val u = o.optJSONObject("usageMetadata")
                ParsedReply(text, u?.optIntOrNull("promptTokenCount"), u?.optIntOrNull("candidatesTokenCount"))
            }
            ApiProtocol.CUSTOM_TEMPLATE -> {
                val v = JsonPath.read(o, p.responsePath.ifBlank { "choices.0.message.content" })
                    ?: throw AdapterException("Javobda '${p.responsePath}' yo'li topilmadi")
                ParsedReply(v.toString())
            }
        }
    }

    /** Anthropic va Gemini bir xil roldagi ketma-ket xabarni qabul qilmaydi — birlashtiramiz; birinchisi user bo'lishi shart. */
    fun mergeTurns(turns: List<Msg>): List<Msg> {
        val out = mutableListOf<Msg>()
        turns.forEach { m ->
            val role = if (m.role == "assistant") "assistant" else "user"
            if (out.isNotEmpty() && out.last().role == role) out[out.lastIndex] = Msg(role, out.last().content + "\n\n" + m.content)
            else out += Msg(role, m.content)
        }
        if (out.firstOrNull()?.role == "assistant") out.add(0, Msg("user", "(davom)"))
        return out
    }

    fun fillTemplate(template: String, model: String, messages: List<Msg>, maxTokens: Int): String {
        val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }
        val prompt = messages.lastOrNull { it.role == "user" }?.content.orEmpty()
        val msgs = JSONArray().apply { messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) } }.toString()
        // Matnlar JSON satri ichiga tushadi: qo'shtirnoq va yangi qatorlar ekranlanadi.
        return template
            .replace("{{model}}", jsonInner(model))
            .replace("{{prompt}}", jsonInner(prompt))
            .replace("{{system}}", jsonInner(system))
            .replace("{{messages_json}}", msgs)
            .replace("{{max_tokens}}", maxTokens.toString())
    }

    private fun jsonInner(s: String) = JSONObject.quote(s).let { it.substring(1, it.length - 1) }

    private fun defaultHeader(p: ApiProtocol) = when (p) {
        ApiProtocol.ANTHROPIC_MESSAGES -> "x-api-key"
        ApiProtocol.GEMINI_GENERATE -> "x-goog-api-key"
        else -> "Authorization"
    }

    private fun JSONObject.optIntOrNull(name: String): Int? = if (has(name) && !isNull(name)) optInt(name) else null
}

/** "a.b.0.c" ko'rinishidagi oddiy JSON yo'l o'quvchi. */
object JsonPath {
    fun read(root: Any, path: String): Any? {
        var cur: Any? = root
        for (seg in path.split('.').filter { it.isNotEmpty() }) {
            cur = when (val c = cur) {
                is JSONObject -> if (c.has(seg)) c.get(seg) else return null
                is JSONArray -> seg.toIntOrNull()?.takeIf { it in 0 until c.length() }?.let { c.get(it) } ?: return null
                else -> return null
            }
        }
        return if (cur == JSONObject.NULL) null else cur
    }
}

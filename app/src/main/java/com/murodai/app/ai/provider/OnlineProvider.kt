package com.murodai.app.ai.provider

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ProviderConfig(val baseUrl: String, val model: String, val apiKey: String) {
    val isComplete: Boolean get() = baseUrl.startsWith("https://") && model.isNotBlank() && apiKey.isNotBlank()
}

data class ChatTurn(val role: String, val content: String) // role: system | user | assistant

class ProviderException(message: String, val kind: Kind) : Exception(message) {
    enum class Kind { AUTH, RATE_LIMIT, SERVER, NETWORK, BAD_RESPONSE }
}

/**
 * OpenAI-mos "chat/completions" API uchun provayder (OpenAI, OpenRouter, Groq, DeepSeek,
 * Together, Mistral va boshqa mos xizmatlar). Kalit hech qachon log'ga yozilmaydi.
 */
class OpenAiCompatibleProvider(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build(),
) {
    fun stream(config: ProviderConfig, turns: List<ChatTurn>): Flow<String> = callbackFlow {
        val messages = JSONArray()
        turns.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }
        val body = JSONObject()
            .put("model", config.model)
            .put("stream", true)
            .put("messages", messages)
            .toString()
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(config.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Accept", "text/event-stream")
            .post(body)
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                close(ProviderException("Tarmoq xatosi: ${e.message}", ProviderException.Kind.NETWORK))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val kind = when (resp.code) {
                            401, 403 -> ProviderException.Kind.AUTH
                            429 -> ProviderException.Kind.RATE_LIMIT
                            else -> ProviderException.Kind.SERVER
                        }
                        close(ProviderException("Provayder xatosi: HTTP ${resp.code}", kind))
                        return
                    }
                    val source = resp.body?.source()
                    if (source == null) {
                        close(ProviderException("Bo'sh javob", ProviderException.Kind.BAD_RESPONSE)); return
                    }
                    try {
                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            val delta = SseParser.parseDelta(line) ?: continue
                            if (delta == SseParser.DONE) break
                            trySend(delta)
                        }
                        close()
                    } catch (e: IOException) {
                        close(if (call.isCanceled()) null else ProviderException("Oqim uzildi", ProviderException.Kind.NETWORK))
                    }
                }
            }
        })
        awaitClose { call.cancel() }
    }
}

/** SSE qatorlarini ajratuvchi — sof funksiya, unit-testlar bilan qoplangan. */
object SseParser {
    const val DONE = "\u0000[DONE]"

    fun parseDelta(line: String): String? {
        if (!line.startsWith("data:")) return null
        val payload = line.removePrefix("data:").trim()
        if (payload.isEmpty()) return null
        if (payload == "[DONE]") return DONE
        return try {
            val choices = JSONObject(payload).optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return null
            if (delta.isNull("content")) null else delta.optString("content").ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }
}

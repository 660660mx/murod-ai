package com.murodai.app.engine

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import java.util.concurrent.atomic.AtomicInteger

/** Onlayn AI hisobi: bitta provayder, bir nechta kalit (kalitlar puli), tanlangan model. */
data class ProviderAccount(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val keyCount: Int,
    val enabled: Boolean = true,
)

/** Mashhur provayderlar shablonlari (hammasi OpenAI-mos "chat/completions" interfeysi orqali). */
data class ProviderPreset(val name: String, val baseUrl: String, val exampleModel: String, val keyUrl: String)

val ProviderPresets = listOf(
    ProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", "https://platform.openai.com/api-keys"),
    ProviderPreset("Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash", "https://aistudio.google.com/apikey"),
    ProviderPreset("Anthropic Claude", "https://api.anthropic.com/v1", "claude-sonnet-4-5", "https://console.anthropic.com/settings/keys"),
    ProviderPreset("OpenRouter (yuzlab model)", "https://openrouter.ai/api/v1", "openrouter/auto", "https://openrouter.ai/keys"),
    ProviderPreset("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "https://console.groq.com/keys"),
    ProviderPreset("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", "https://platform.deepseek.com/api_keys"),
    ProviderPreset("Mistral", "https://api.mistral.ai/v1", "mistral-small-latest", "https://console.mistral.ai/api-keys"),
    ProviderPreset("Together AI", "https://api.together.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct-Turbo", "https://api.together.xyz/settings/api-keys"),
    ProviderPreset("Boshqa (OpenAI-mos)", "https://", "", ""),
)

class ProviderException(message: String, val retryable: Boolean) : Exception(message)

/**
 * OpenAI-mos onlayn dvigatel. Kalitlar pulidan navbat bilan foydalanadi:
 * 401/403/429/5xx bo'lsa keyingi kalitga o'tadi. Kalitlar hech qachon log'ga yozilmaydi.
 */
class RemoteEngine(
    val account: ProviderAccount,
    private val keys: () -> List<String>,
    private val client: OkHttpClient = sharedClient,
) : LlmEngine {
    override val id = "remote:" + account.id
    override val title = "${account.name} · ${account.model}"
    override val isLocal = false
    override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Ready(account.model, account.name))
    private val cursor = AtomicInteger(0)

    override fun generate(messages: List<Msg>, maxTokens: Int): Flow<String> = callbackFlow {
        val pool = keys()
        if (pool.isEmpty()) { close(ProviderException("${account.name}: API kalit kiritilmagan", false)); return@callbackFlow }
        val body = JSONObject()
            .put("model", account.model)
            .put("stream", true)
            .put("max_tokens", maxTokens)
            .put("messages", JSONArray().apply { messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) } })
            .toString()
        var current: Call? = null

        fun attempt(n: Int) {
            if (n >= pool.size) { close(ProviderException("${account.name}: barcha kalitlar rad etildi yoki limitga yetdi", true)); return }
            val key = pool[Math.floorMod(cursor.getAndIncrement(), pool.size)]
            val req = Request.Builder()
                .url(account.baseUrl.trimEnd('/') + "/chat/completions")
                .header("Authorization", "Bearer $key")
                .header("Accept", "text/event-stream")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            val call = client.newCall(req)
            current = call
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!call.isCanceled()) close(ProviderException("${account.name}: tarmoq xatosi (${e.message})", true))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        if (!resp.isSuccessful) {
                            val code = resp.code
                            if (code == 401 || code == 403 || code == 429 || code >= 500) { attempt(n + 1); return }
                            val detail = runCatching { resp.body?.string()?.take(300) }.getOrNull().orEmpty()
                            close(ProviderException("${account.name}: HTTP $code $detail", false)); return
                        }
                        val source = resp.body?.source() ?: run { close(ProviderException("Bo'sh javob", true)); return }
                        try {
                            while (!source.exhausted()) {
                                val line = source.readUtf8Line() ?: break
                                val delta = SseParser.parseDelta(line) ?: continue
                                if (delta == SseParser.DONE) break
                                trySend(delta)
                            }
                            close()
                        } catch (e: IOException) {
                            close(if (call.isCanceled()) null else ProviderException("Oqim uzildi", true))
                        }
                    }
                }
            })
        }
        attempt(0)
        awaitClose { current?.cancel() }
    }

    companion object {
        val sharedClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }
}

/** SSE qatorlarini ajratuvchi — sof funksiya. */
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

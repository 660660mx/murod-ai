package com.murodai.app.buildx.ai

import com.murodai.app.buildx.core.EventBus
import com.murodai.app.engine.Msg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AiResult(val text: String, val model: ModelProfile, val latencyMs: Long, val inputTokens: Int?, val outputTokens: Int?, val attempts: List<String>)

class AiCallException(message: String, val attempts: List<String>) : Exception(message)

/**
 * Model federatsiyasi ijrochisi: router tanlagan modelga so'rov yuboradi, kalitlar pulida aylanadi,
 * xato bo'lsa zaxira modelga o'tadi. Har bir chaqiriq o'lchanadi (kechikish, token, xato) va EventBus'ga yoziladi.
 */
class FederatedClient(
    private val store: ModelCenterStore,
    private val events: EventBus,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _stats = MutableStateFlow<Map<String, ModelStats>>(emptyMap())
    val stats: StateFlow<Map<String, ModelStats>> = _stats.asStateFlow()
    private val _fallbacks = MutableStateFlow(0)
    val fallbacks: StateFlow<Int> = _fallbacks.asStateFlow()
    private val _lastDecision = MutableStateFlow<String?>(null)
    val lastDecision: StateFlow<String?> = _lastDecision.asStateFlow()
    private val cursors = HashMap<String, AtomicInteger>()

    private val baseClient = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build()

    fun decide(task: TaskKind): RouteDecision? =
        ModelRouter.route(task, store.models.value, store.providers.value, _stats.value, clock())

    /** Vazifa uchun eng mos model, xato bo'lsa zaxiralar (eng ko'pi bilan [maxModels] ta model). */
    suspend fun complete(task: TaskKind, messages: List<Msg>, maxTokens: Int = 2048, maxModels: Int = 3): AiResult {
        val decision = decide(task) ?: throw AiCallException("«${task.title}» uchun mos va tayyor model yo'q. Model markazida model qo'shing.", emptyList())
        _lastDecision.value = "${decision.model.displayName} — ${decision.reason}"
        val chain = (listOf(decision.model) + decision.fallbacks).take(maxModels)
        val attempts = mutableListOf<String>()
        chain.forEachIndexed { i, m ->
            if (i > 0) { _fallbacks.value++; events.warn("ai", "Zaxiraga o'tildi: ${m.displayName}") }
            try {
                return callModel(m, messages, maxTokens).copy(attempts = attempts.toList() + "${m.displayName}: OK")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                attempts += "${m.displayName}: ${e.message}"
            }
        }
        events.error("ai", "${task.title}: barcha modellar xato berdi (${attempts.size})")
        throw AiCallException("Barcha modellar xato berdi:\n" + attempts.joinToString("\n"), attempts)
    }

    /** Aynan bitta modelni chaqirish (ulanishni sinash, reviewer va h.k.). */
    suspend fun callModel(m: ModelProfile, messages: List<Msg>, maxTokens: Int): AiResult = withContext(Dispatchers.IO) {
        val p = store.provider(m.providerId) ?: throw AiCallException("Provayder topilmadi", emptyList())
        val keys: List<String?> = if (p.auth == AuthType.NONE) listOf(null) else store.keys(p.id)
        if (keys.isEmpty()) throw AiCallException("${p.name}: kalit yo'q", emptyList())
        val client = baseClient.newBuilder().readTimeout(p.timeoutSec.toLong().coerceIn(10, 600), TimeUnit.SECONDS).build()
        val cursor = synchronized(cursors) { cursors.getOrPut(p.id) { AtomicInteger(0) } }
        val started = clock()
        var lastErr = "noma'lum xato"
        for (attempt in keys.indices) {
            val key = keys[Math.floorMod(cursor.getAndIncrement(), keys.size)]
            val spec = ProtocolAdapters.buildRequest(p, m.modelName, messages, maxTokens, key)
            val reqB = Request.Builder().url(spec.url).post(spec.body.toRequestBody("application/json".toMediaType()))
            spec.headers.forEach { (k, v) -> if (!k.equals("Content-Type", true)) reqB.header(k, v) }
            val (code, body) = try { execute(client, reqB.build()) } catch (e: IOException) {
                lastErr = "tarmoq: ${e.message}"; continue
            }
            if (code in 200..299) {
                val parsed = try { ProtocolAdapters.parseReply(p, body) } catch (e: AdapterException) {
                    record(m.id) { it.onFailure(e.message ?: "parse", clock()) }
                    events.error("ai", "${m.displayName}: ${e.message}")
                    throw AiCallException(e.message ?: "Javobni o'qib bo'lmadi", emptyList())
                }
                val latency = clock() - started
                record(m.id) { it.onSuccess(latency, parsed.inputTokens, parsed.outputTokens, clock()) }
                events.info("ai", "${m.displayName}: javob ${latency} ms")
                return@withContext AiResult(parsed.text, m, latency, parsed.inputTokens, parsed.outputTokens, emptyList())
            }
            lastErr = "HTTP $code ${body.take(200)}"
            // 401/403 — kalit yaroqsiz, 429 — limit, 5xx — server: keyingi kalitga o'tamiz. Boshqasi — so'rov xatosi, to'xtaymiz.
            if (!(code == 401 || code == 403 || code == 429 || code >= 500)) break
        }
        record(m.id) { it.onFailure(lastErr, clock()) }
        events.error("ai", "${m.displayName}: $lastErr")
        throw AiCallException(lastErr, emptyList())
    }

    /** Model markazidagi «Ulanishni sinash». */
    suspend fun test(m: ModelProfile): Result<AiResult> = runCatching {
        callModel(m, listOf(Msg("user", "Reply with exactly: OK")), 16)
    }

    private fun record(id: String, f: (ModelStats) -> ModelStats) = synchronized(this) {
        _stats.value = _stats.value + (id to f(_stats.value[id] ?: ModelStats()))
    }

    private suspend fun execute(client: OkHttpClient, req: Request): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (cont.isActive) cont.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                val r = response.use { it.code to (it.body?.string() ?: "") }
                if (cont.isActive) cont.resume(r)
            }
        })
    }
}

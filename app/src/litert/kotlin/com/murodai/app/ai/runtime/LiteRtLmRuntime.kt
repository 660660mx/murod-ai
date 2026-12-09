package com.murodai.app.ai.runtime

import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * LiteRT-LM adapteri (.litertlm modellar, masalan Gemma).
 * Rasmiy API: https://developers.google.com/edge/litert-lm/android
 * Faqat hujjatlashtirilgan chaqiriqlar ishlatiladi: Engine, EngineConfig, Backend.CPU/GPU,
 * initialize(), createConversation(), sendMessageAsync(String): Flow<Message>, close().
 */
class LiteRtLmRuntime : LlmRuntime {
    override val id = "litert_lm"
    override val displayName = "LiteRT-LM"
    override val supportedExtensions = setOf("litertlm")

    private val _state = MutableStateFlow<RuntimeState>(RuntimeState.Idle)
    override val state: StateFlow<RuntimeState> = _state.asStateFlow()
    private val _stats = MutableStateFlow<GenerationStats?>(null)
    override val lastStats: StateFlow<GenerationStats?> = _stats.asStateFlow()

    private val lock = Mutex()
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var conversationFresh = true

    override suspend fun load(modelPath: String, backend: BackendPreference) {
        withContext(Dispatchers.IO) { lock.withLock {
            closeAllLocked()
            val name = File(modelPath).name
            _state.value = RuntimeState.Loading(name)
            val start = SystemClock.elapsedRealtime()
            try {
                val created = createEngine(modelPath, backend)
                engine = created.first
                conversation = created.first.createConversation()
                conversationFresh = true
                _state.value = RuntimeState.Ready(name, created.second, SystemClock.elapsedRealtime() - start)
            } catch (c: CancellationException) {
                closeAllLocked(); _state.value = RuntimeState.Idle; throw c
            } catch (t: Throwable) {
                closeAllLocked()
                _state.value = RuntimeState.Error("Model yuklanmadi: ${t.message ?: t.javaClass.simpleName}")
            }
        } }
    }

    /** GPU so'ralsa va ishlamasa — CPU ga avtomatik qaytadi (graceful fallback). */
    private fun createEngine(path: String, pref: BackendPreference): Pair<Engine, BackendPreference> {
        if (pref == BackendPreference.GPU) {
            try {
                val e = Engine(EngineConfig(modelPath = path, backend = Backend.GPU()))
                e.initialize()
                return e to BackendPreference.GPU
            } catch (t: Throwable) {
                // GPU mavjud emas yoki mos emas: CPU bilan davom etamiz
            }
        }
        val e = Engine(EngineConfig(modelPath = path, backend = Backend.CPU()))
        e.initialize()
        return e to BackendPreference.CPU
    }

    override fun generate(userMessage: String, systemPrompt: String): Flow<String> = flow {
        val conv = conversation ?: error("Lokal model yuklanmagan")
        val text = if (conversationFresh && systemPrompt.isNotBlank()) {
            "$systemPrompt\n\n$userMessage"
        } else userMessage
        conversationFresh = false
        val start = SystemClock.elapsedRealtime()
        var chunks = 0
        var completed = false
        try {
            conv.sendMessageAsync(text).collect { message ->
                chunks++
                emit(message.toString())
            }
            completed = true
        } finally {
            _stats.value = GenerationStats(chunks, SystemClock.elapsedRealtime() - start)
            if (!completed) {
                // Bekor qilingan/xato suhbatni qayta ishlatmaymiz: yangisini ochamiz.
                recreateConversation()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun recreateConversation() {
        runCatching { conversation?.close() }
        conversation = runCatching { engine?.createConversation() }.getOrNull()
        conversationFresh = true
    }

    override suspend fun resetContext() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (engine != null) {
                    recreateConversation()
                }
            }
        }
    }

    override suspend fun unload() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                closeAllLocked()
                _state.value = RuntimeState.Idle
            }
        }
    }

    private fun closeAllLocked() {
        runCatching { conversation?.close() }
        runCatching { engine?.close() }
        conversation = null
        engine = null
    }
}

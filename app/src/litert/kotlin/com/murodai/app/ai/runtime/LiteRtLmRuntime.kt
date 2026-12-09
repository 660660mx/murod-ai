package com.murodai.app.ai.runtime

import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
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
 * Faqat hujjatlashtirilgan chaqiriqlar: Engine, EngineConfig, Backend.CPU/GPU, initialize(),
 * createConversation(), sendMessageAsync(String): Flow<Message>, close().
 */
class LiteRtLmRuntime : LlmRuntime {
    override val id = "litert_lm"
    override val displayName = "LiteRT-LM"
    override val supportedExtensions = setOf("litertlm")

    private val _state = MutableStateFlow<RuntimeState>(RuntimeState.Idle)
    override val state: StateFlow<RuntimeState> = _state.asStateFlow()
    private val _stats = MutableStateFlow<GenerationStats?>(null)
    override val lastStats: StateFlow<GenerationStats?> = _stats.asStateFlow()

    /** Bir vaqtda faqat bitta generatsiya yoki yuklash. */
    private val lock = Mutex()
    private var engine: Engine? = null

    override suspend fun load(modelPath: String, backend: BackendPreference) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                closeEngine()
                val name = File(modelPath).name
                _state.value = RuntimeState.Loading(name)
                val start = SystemClock.elapsedRealtime()
                try {
                    val created = createEngine(modelPath, backend)
                    engine = created.first
                    _state.value = RuntimeState.Ready(name, created.second, SystemClock.elapsedRealtime() - start)
                } catch (c: CancellationException) {
                    closeEngine()
                    _state.value = RuntimeState.Idle
                    throw c
                } catch (t: Throwable) {
                    closeEngine()
                    _state.value = RuntimeState.Error("Model yuklanmadi: ${t.message ?: t.javaClass.simpleName}")
                }
            }
        }
    }

    /** GPU so'ralsa va ishlamasa, CPU ga avtomatik qaytadi. */
    private fun createEngine(path: String, pref: BackendPreference): Pair<Engine, BackendPreference> {
        if (pref == BackendPreference.GPU) {
            try {
                val e = Engine(EngineConfig(modelPath = path, backend = Backend.GPU()))
                e.initialize()
                return Pair(e, BackendPreference.GPU)
            } catch (t: Throwable) {
                // GPU mos emas: CPU bilan davom etamiz
            }
        }
        val e = Engine(EngineConfig(modelPath = path, backend = Backend.CPU()))
        e.initialize()
        return Pair(e, BackendPreference.CPU)
    }

    override fun generate(prompt: String): Flow<String> = flow {
        lock.withLock {
            val eng = engine ?: throw IllegalStateException("Lokal model yuklanmagan")
            val conversation = eng.createConversation()
            val start = SystemClock.elapsedRealtime()
            var chunks = 0
            try {
                conversation.sendMessageAsync(prompt).collect { message ->
                    chunks++
                    emit(message.toString())
                }
            } finally {
                _stats.value = GenerationStats(chunks, SystemClock.elapsedRealtime() - start)
                runCatching { conversation.close() }
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun unload() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                closeEngine()
                _state.value = RuntimeState.Idle
            }
        }
    }

    private fun closeEngine() {
        runCatching { engine?.close() }
        engine = null
    }
}

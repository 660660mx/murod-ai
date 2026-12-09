package com.murodai.app.engine

import android.content.Context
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
 * LiteRT-LM dvigateli (.litertlm, Gemma oilasi). Rasmiy API: https://developers.google.com/edge/litert-lm/android
 * Faqat hujjatlashtirilgan chaqiriqlar ishlatiladi.
 */
class LiteRtEngine : LocalEngine {
    override val id = "litert_lm"
    override val title = "LiteRT-LM"
    override val format = ModelFormat.LITERTLM

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private val lock = Mutex()
    private var engine: Engine? = null

    override suspend fun load(path: String, preferGpu: Boolean) {
        withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching { engine?.close() }
                engine = null
                val name = File(path).name
                _state.value = EngineState.Loading(name)
                val start = System.currentTimeMillis()
                try {
                    var backendName = "CPU"
                    var e: Engine? = null
                    if (preferGpu) {
                        e = runCatching { Engine(EngineConfig(modelPath = path, backend = Backend.GPU())).also { it.initialize() } }.getOrNull()
                        if (e != null) backendName = "GPU"
                    }
                    if (e == null) e = Engine(EngineConfig(modelPath = path, backend = Backend.CPU())).also { it.initialize() }
                    engine = e
                    _state.value = EngineState.Ready(name, "$backendName · ${System.currentTimeMillis() - start} ms")
                } catch (c: CancellationException) {
                    _state.value = EngineState.Idle
                    throw c
                } catch (t: Throwable) {
                    _state.value = EngineState.Failed("Model yuklanmadi: ${t.message ?: t.javaClass.simpleName}")
                }
            }
        }
    }

    override fun generate(messages: List<Msg>, maxTokens: Int): Flow<String> = flow {
        lock.withLock {
            val eng = engine ?: throw IllegalStateException("LiteRT model yuklanmagan")
            val (system, prompt) = TranscriptFormat.render(messages)
            val conversation = eng.createConversation()
            try {
                val text = if (system.isBlank()) prompt else "$system\n\n$prompt"
                conversation.sendMessageAsync(text).collect { emit(it.toString()) }
            } finally {
                runCatching { conversation.close() }
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun unload() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching { engine?.close() }
                engine = null
                _state.value = EngineState.Idle
            }
        }
    }
}

object LiteRtFactory {
    fun create(context: Context): LocalEngine? = LiteRtEngine()
}

package com.murodai.app.engine

import android.content.Context
import com.murodai.llama.LlamaBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

/** GGUF modellar uchun llama.cpp dvigateli (Qwen, Llama, DeepSeek, Mistral, Phi, Gemma GGUF va h.k.). */
@OptIn(ExperimentalCoroutinesApi::class)
class LlamaEngine(private val context: Context) : LocalEngine {
    override val id = "llama_cpp"
    override val title = "llama.cpp (GGUF)"
    override val format = ModelFormat.GGUF

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val lock = Mutex()
    private var loaded = false

    override suspend fun load(path: String, preferGpu: Boolean) {
        withContext(dispatcher) {
            lock.withLock {
                if (loaded) { LlamaBridge.unload(); loaded = false }
                val name = File(path).name
                _state.value = EngineState.Loading(name)
                val initError = LlamaBridge.ensureInit(context.applicationInfo.nativeLibraryDir)
                if (initError != null) { _state.value = EngineState.Failed(initError); return@withLock }
                val start = System.currentTimeMillis()
                if (LlamaBridge.load(path) != 0) { _state.value = EngineState.Failed("GGUF model yuklanmadi: $name"); return@withLock }
                if (LlamaBridge.prepare() != 0) {
                    LlamaBridge.unload()
                    _state.value = EngineState.Failed("Kontekst yaratilmadi (xotira yetmasligi mumkin)")
                    return@withLock
                }
                loaded = true
                _state.value = EngineState.Ready(name, "CPU · ${System.currentTimeMillis() - start} ms")
            }
        }
    }

    override fun generate(messages: List<Msg>, maxTokens: Int): Flow<String> = flow {
        lock.withLock {
            check(loaded) { "GGUF model yuklanmagan" }
            val (system, prompt) = TranscriptFormat.render(messages)
            if (LlamaBridge.processSystemPrompt(system.ifBlank { "You are a helpful assistant." }) != 0) error("Tizim ko'rsatmasi qayta ishlanmadi")
            if (LlamaBridge.processUserPrompt(prompt, maxTokens) != 0) error("So'rov qayta ishlanmadi")
            while (true) {
                currentCoroutineContext().ensureActive()
                val piece = LlamaBridge.generateNextToken() ?: break
                if (piece.isNotEmpty()) emit(piece)
            }
        }
    }.flowOn(dispatcher)

    override suspend fun unload() {
        withContext(dispatcher) {
            lock.withLock {
                if (loaded) LlamaBridge.unload()
                loaded = false
                _state.value = EngineState.Idle
            }
        }
    }
}

object LlamaFactory {
    fun create(context: Context): LocalEngine? = LlamaEngine(context)
}

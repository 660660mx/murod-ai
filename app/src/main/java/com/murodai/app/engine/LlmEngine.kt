package com.murodai.app.engine

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Suhbat xabari. role: system | user | assistant */
data class Msg(val role: String, val content: String)

sealed interface EngineState {
    data object Unavailable : EngineState
    data object Idle : EngineState
    data class Loading(val model: String) : EngineState
    data class Ready(val model: String, val detail: String) : EngineState
    data class Failed(val message: String) : EngineState
}

/** Model fayl formatlari. Yangi format = yangi adapter, qolgan ilova o'zgarmaydi. */
enum class ModelFormat(val ext: String, val title: String) {
    GGUF("gguf", "GGUF · llama.cpp"),
    LITERTLM("litertlm", "LiteRT-LM"),
    ;

    companion object {
        fun detect(fileName: String): ModelFormat? = entries.firstOrNull { fileName.lowercase().endsWith("." + it.ext) }
    }
}

/**
 * Barcha AI dvigatellari (lokal va onlayn) uchun yagona shartnoma.
 * Holatsiz: har chaqiriqda to'liq xabarlar ro'yxati beriladi.
 */
interface LlmEngine {
    val id: String
    val title: String
    val isLocal: Boolean
    val state: StateFlow<EngineState>

    /** Javob matnini bo'laklab qaytaradi; Flow bekor qilinsa generatsiya to'xtaydi. */
    fun generate(messages: List<Msg>, maxTokens: Int = 1024): Flow<String>
}

/** Fayldan yuklanadigan lokal dvigatel. */
interface LocalEngine : LlmEngine {
    val format: ModelFormat
    suspend fun load(path: String, preferGpu: Boolean)
    suspend fun unload()
    override val isLocal: Boolean get() = true
}

/** Lokal modellar uchun xabarlarni bitta matnga yig'ish (o'z shabloni bo'lmagan dvigatellar uchun). */
object TranscriptFormat {
    const val MAX_CHARS = 16_000

    fun render(messages: List<Msg>): Pair<String, String> {
        val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }
        val turns = messages.filter { it.role != "system" }.toMutableList()
        val last = turns.removeLastOrNull()
        fun body() = buildString {
            turns.forEach { append(if (it.role == "user") "Foydalanuvchi: " else "Assistent: ").append(it.content).append("\n\n") }
            if (last != null) append(last.content)
        }
        var text = body()
        while (text.length > MAX_CHARS && turns.isNotEmpty()) { turns.removeAt(0); text = body() }
        if (text.length > MAX_CHARS) text = text.takeLast(MAX_CHARS)
        return Pair(system, text)
    }
}

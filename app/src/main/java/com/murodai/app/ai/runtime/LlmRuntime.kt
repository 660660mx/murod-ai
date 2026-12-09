package com.murodai.app.ai.runtime

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Hisoblash backend'i. NPU ataylab yo'q: u qurilmada sinovdan o'tmaguncha reklama qilinmaydi. */
enum class BackendPreference { CPU, GPU }

sealed interface RuntimeState {
    data object NotAvailable : RuntimeState
    data object Idle : RuntimeState
    data class Loading(val modelName: String) : RuntimeState
    data class Ready(val modelName: String, val backend: BackendPreference, val loadMillis: Long) : RuntimeState
    data class Error(val message: String) : RuntimeState
}

data class GenerationStats(val chunks: Int, val millis: Long) {
    val chunksPerSecond: Double get() = if (millis <= 0) 0.0 else chunks * 1000.0 / millis
}

/**
 * Barcha lokal AI dvigatellari uchun umumiy shartnoma (LiteRT-LM, kelajakda llama.cpp, ONNX...).
 * Runtime "holatsiz": har chaqiriqda to'liq prompt (tizim ko'rsatmasi + suhbat tarixi) beriladi.
 * Shu sababli bir nechta suhbat va bir martalik vazifalar (tarjima, OCR tushuntirish) bir-biriga aralashmaydi.
 */
interface LlmRuntime {
    val id: String
    val displayName: String
    val supportedExtensions: Set<String>
    val state: StateFlow<RuntimeState>
    val lastStats: StateFlow<GenerationStats?>

    /** Modelni yuklaydi. Asosiy oqimda chaqirmang. */
    suspend fun load(modelPath: String, backend: BackendPreference)

    /** Javobni bo'laklab qaytaradi. Flow'ni bekor qilish = generatsiyani to'xtatish. */
    fun generate(prompt: String): Flow<String>

    suspend fun unload()
}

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
 * UI va Orchestrator faqat shu interfeysni biladi.
 */
interface LlmRuntime {
    val id: String
    val displayName: String
    val supportedExtensions: Set<String>
    val state: StateFlow<RuntimeState>
    val lastStats: StateFlow<GenerationStats?>

    /** Modelni yuklaydi. Asosiy oqimda chaqirmang (uzoq davom etadi). */
    suspend fun load(modelPath: String, backend: BackendPreference)

    /**
     * Javobni bo'laklab (stream) qaytaradi. Flow'ni bekor qilish = generatsiyani to'xtatish.
     * Lokal runtime suhbat kontekstini o'zi saqlaydi, shuning uchun faqat yangi xabar yuboriladi.
     */
    fun generate(userMessage: String, systemPrompt: String): Flow<String>

    /** Suhbat kontekstini tozalaydi (yangi suhbat). */
    suspend fun resetContext()

    /** Xotirani bo'shatadi. */
    suspend fun unload()
}

package com.murodai.llama

/**
 * llama.cpp JNI ko'prigi (GGUF modellar). Native funksiyalar: src/main/cpp/murod_llama.cpp.
 * Bir vaqtda bitta model; barcha chaqiriqlar bitta oqimdan qilinishi kerak.
 */
object LlamaBridge {
    @Volatile private var libraryLoaded = false
    @Volatile private var backendReady = false

    /** @return null bo'lsa muvaffaqiyatli, aks holda xato matni. */
    @Synchronized
    fun ensureInit(nativeLibDir: String): String? {
        return try {
            if (!libraryLoaded) {
                System.loadLibrary("murod-llama")
                libraryLoaded = true
            }
            if (!backendReady) {
                init(nativeLibDir)
                backendReady = true
            }
            null
        } catch (t: Throwable) {
            "llama.cpp yuklanmadi: ${t.message}"
        }
    }

    external fun init(nativeLibDir: String)
    external fun load(modelPath: String): Int
    external fun prepare(): Int
    external fun systemInfo(): String
    external fun benchModel(pp: Int, tg: Int, pl: Int, nr: Int): String
    external fun processSystemPrompt(systemPrompt: String): Int
    external fun processUserPrompt(userPrompt: String, predictLength: Int): Int
    external fun generateNextToken(): String?
    external fun unload()
    external fun shutdown()
}

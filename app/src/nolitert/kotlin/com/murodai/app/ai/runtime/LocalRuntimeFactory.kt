package com.murodai.app.ai.runtime

/** LiteRT-LM o'chirilgan build (gradle.properties: murod.litert=false). Lokal runtime yo'q. */
object LocalRuntimeFactory {
    fun create(): LlmRuntime? = null
}

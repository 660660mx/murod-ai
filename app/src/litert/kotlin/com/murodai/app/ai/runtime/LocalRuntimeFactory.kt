package com.murodai.app.ai.runtime

object LocalRuntimeFactory {
    fun create(): LlmRuntime? = LiteRtLmRuntime()
}

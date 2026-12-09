package com.murodai.app.ai.orchestrator

import com.murodai.app.ai.provider.ChatTurn

/** Lokal model uchun matnli prompt va onlayn model uchun xabarlar ro'yxatini quradi. Sof funksiyalar. */
object PromptBuilder {
    const val MAX_HISTORY_TURNS = 16
    const val MAX_LOCAL_CHARS = 12_000

    fun systemPrompt(base: String, intent: Intent, memories: List<String>): String = buildString {
        append(IntentDetector.systemPromptFor(intent, base))
        if (memories.isNotEmpty()) {
            append("\n\nFoydalanuvchi haqida eslab qolingan ma'lumotlar (kerak bo'lsa foydalan):\n")
            memories.forEach { append("- ").append(it).append('\n') }
        }
    }

    /** Lokal model uchun: tizim + tarix + yangi savol, uzunligi cheklangan (eski xabarlar birinchi kesiladi). */
    fun localPrompt(system: String, history: List<ChatTurn>, userText: String): String {
        val tail = "Foydalanuvchi: $userText\nAssistent:"
        val turns = history.takeLast(MAX_HISTORY_TURNS).map {
            (if (it.role == "user") "Foydalanuvchi: " else "Assistent: ") + it.content
        }.toMutableList()
        fun build() = buildString {
            append(system).append("\n\n")
            turns.forEach { append(it).append('\n') }
            append(tail)
        }
        var text = build()
        while (text.length > MAX_LOCAL_CHARS && turns.isNotEmpty()) {
            turns.removeAt(0)
            text = build()
        }
        return text
    }

    fun onlineTurns(system: String, history: List<ChatTurn>, userText: String): List<ChatTurn> = buildList {
        add(ChatTurn("system", system))
        addAll(history.takeLast(MAX_HISTORY_TURNS))
        add(ChatTurn("user", userText))
    }

    /** AI javobidan birinchi ``` kod blokini ajratadi (til ko'rsatilgan bo'lsa ham). Topilmasa null. */
    fun extractCodeBlock(text: String, preferLang: String? = null): String? {
        val regex = Regex("```([a-zA-Z0-9_+-]*)[ \\t]*\\r?\\n([\\s\\S]*?)```")
        val blocks = regex.findAll(text).map { it.groupValues[1].lowercase() to it.groupValues[2] }.toList()
        if (blocks.isEmpty()) return null
        if (preferLang != null) blocks.firstOrNull { it.first == preferLang }?.let { return it.second.trimEnd() }
        return blocks.maxBy { it.second.length }.second.trimEnd()
    }
}

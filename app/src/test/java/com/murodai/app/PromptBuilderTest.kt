package com.murodai.app

import com.murodai.app.ai.orchestrator.Intent
import com.murodai.app.ai.orchestrator.PromptBuilder
import com.murodai.app.ai.provider.ChatTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test fun localPromptContainsHistoryAndQuestion() {
        val p = PromptBuilder.localPrompt("SYS", listOf(ChatTurn("user", "salom"), ChatTurn("assistant", "va alaykum")), "qalaysan")
        assertTrue(p.startsWith("SYS"))
        assertTrue(p.contains("Foydalanuvchi: salom"))
        assertTrue(p.contains("Assistent: va alaykum"))
        assertTrue(p.endsWith("Foydalanuvchi: qalaysan\nAssistent:"))
    }

    @Test fun localPromptTrimsOldHistory() {
        val long = (1..40).map { ChatTurn("user", "x".repeat(1000) + it) }
        val p = PromptBuilder.localPrompt("SYS", long, "oxirgi")
        assertTrue(p.length <= PromptBuilder.MAX_LOCAL_CHARS)
        assertTrue(p.contains("oxirgi"))
    }

    @Test fun memoriesInSystemPrompt() {
        val s = PromptBuilder.systemPrompt("BASE", Intent.CHAT, listOf("ismi Murod"))
        assertTrue(s.contains("- ismi Murod"))
    }

    @Test fun extractsHtmlBlock() {
        val t = "Mana:\n```js\nconsole.log(1)\n```\nva\n```html\n<html><body>Hi</body></html>\n```"
        assertEquals("<html><body>Hi</body></html>", PromptBuilder.extractCodeBlock(t, "html"))
    }

    @Test fun extractsLongestWhenNoPreferred() {
        val t = "```\nqisqa\n```\n```kotlin\nfun main() { println(\"uzunroq\") }\n```"
        assertEquals("fun main() { println(\"uzunroq\") }", PromptBuilder.extractCodeBlock(t))
    }

    @Test fun noBlock() = assertNull(PromptBuilder.extractCodeBlock("kod yo'q"))
}

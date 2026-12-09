package com.murodai.app

import com.murodai.app.agent.AgentPrompt
import com.murodai.app.agent.AgentRunner
import com.murodai.app.agent.Calculator
import com.murodai.app.agent.ExpressionArt
import com.murodai.app.agent.ToolProtocol
import com.murodai.app.engine.ModelFormat
import com.murodai.app.engine.Msg
import com.murodai.app.engine.RoutingRules
import com.murodai.app.engine.SseParser
import com.murodai.app.engine.TranscriptFormat
import com.murodai.app.knowledge.KHit
import com.murodai.app.knowledge.MemoryRanker
import com.murodai.app.knowledge.TextChunker
import com.murodai.app.ui.screens.UrlInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingRulesTest {
    private fun c(local: Boolean, online: Int, net: Boolean, off: Boolean = false, pref: Boolean = true) =
        RoutingRules.choose(RoutingRules.Input(local, online, net, off, pref))

    @Test fun prefersLocalWhenReady() = assertEquals(RoutingRules.Choice.LOCAL, c(true, 2, true))
    @Test fun onlineWhenLocalNotPreferred() = assertEquals(RoutingRules.Choice.ONLINE, c(true, 1, true, pref = false))
    @Test fun offlineOnlyNeverOnline() = assertEquals(RoutingRules.Choice.NONE, c(false, 3, true, off = true))
    @Test fun noNetworkFallsBackToLocal() = assertEquals(RoutingRules.Choice.LOCAL, c(true, 3, false, pref = false))
    @Test fun nothingAvailable() = assertEquals(RoutingRules.Choice.NONE, c(false, 0, true))
    @Test fun onlineOnly() = assertEquals(RoutingRules.Choice.ONLINE, c(false, 1, true))
}

class ToolProtocolTest {
    @Test fun parsesFenced() {
        val t = "Qidiraman.\n```tool\n{\"tool\": \"web_search\", \"args\": {\"query\": \"Toshkent ob-havo\"}}\n```"
        val call = ToolProtocol.parse(t)!!
        assertEquals("web_search", call.name)
        assertEquals("Toshkent ob-havo", call.args.getString("query"))
        assertEquals("Qidiraman.", ToolProtocol.strip(t))
    }

    @Test fun parsesTagged() {
        val call = ToolProtocol.parse("<tool>{\"tool\":\"calculate\",\"args\":{\"expr\":\"2+2\"}}</tool>")!!
        assertEquals("calculate", call.name)
    }

    @Test fun toleratesNoise() {
        val call = ToolProtocol.parse("```tool\njson: {\"tool\":\"current_time\"} ok\n```")!!
        assertEquals("current_time", call.name)
        assertEquals(0, call.args.length())
    }

    @Test fun noToolReturnsNull() {
        assertNull(ToolProtocol.parse("Oddiy javob, asbob yo'q"))
        assertNull(ToolProtocol.parse("```tool\nbuzilgan\n```"))
    }

    @Test fun visibleHidesToolBlock() {
        assertEquals("Ko'raman", AgentRunner.visible("Ko'raman\n```tool\n{\"tool\":"))
        assertEquals("Salom", AgentRunner.visible("Salom"))
    }

    @Test fun extractsPreferredCode() {
        val t = "a\n```css\nbody{}\n```\n```html\n<p>x</p>\n```"
        assertEquals("<p>x</p>", AgentRunner.extractCodeBlock(t, "html"))
        assertNull(AgentRunner.extractCodeBlock("kod yo'q"))
    }
}

class CalculatorTest {
    @Test fun precedence() = assertEquals(14.0, Calculator.eval("2+3*4"), 1e-9)
    @Test fun parensAndPower() = assertEquals(81.0, Calculator.eval("(1+2)^4"), 1e-9)
    @Test fun functions() = assertEquals(3.0, Calculator.eval("sqrt(9)"), 1e-9)
    @Test fun unaryMinus() = assertEquals(-5.0, Calculator.eval("-(2+3)"), 1e-9)
    @Test fun formatInt() = assertEquals("42", Calculator.format(42.0))
    @Test(expected = Exception::class) fun rejectsGarbage() { Calculator.eval("2+*") }
}

class TextAndMemoryTest {
    @Test fun chunksLongText() {
        val text = (1..200).joinToString(" ") { "so'z$it" }
        val chunks = TextChunker.chunk(text, 300)
        assertTrue(chunks.size > 2)
        assertTrue(chunks.all { it.length <= 400 })
    }

    @Test fun termsDropShortAndDuplicates() {
        val t = TextChunker.terms("Toshkent toshkent ob havo va AI")
        assertTrue(t.contains("toshken"))
        assertEquals(t.distinct(), t)
    }

    @Test fun extractsFacts() {
        assertEquals("men Python o'rganyapman", MemoryRanker.extractFact("Eslab qol: men Python o'rganyapman"))
        assertEquals("Mening ismim Murod", MemoryRanker.extractFact("Mening ismim Murod"))
        assertNull(MemoryRanker.extractFact("Bugun havo qanday?"))
    }

    @Test fun ranksRelevantFirst() {
        val r = MemoryRanker.rank(listOf("Foydalanuvchi futbolni yoqtiradi", "Ismi Murod", "Python dasturchi"), "python kod yoz", 2)
        assertEquals("Python dasturchi", r.first())
    }
}

class EngineFormatTest {
    @Test fun detectsFormats() {
        assertEquals(ModelFormat.GGUF, ModelFormat.detect("Qwen2.5-7B.Q4_K_M.GGUF"))
        assertEquals(ModelFormat.LITERTLM, ModelFormat.detect("gemma.litertlm"))
        assertNull(ModelFormat.detect("model.bin"))
    }

    @Test fun transcriptKeepsSystemAndLast() {
        val (sys, text) = TranscriptFormat.render(listOf(Msg("system", "S"), Msg("user", "a"), Msg("assistant", "b"), Msg("user", "c")))
        assertEquals("S", sys)
        assertTrue(text.startsWith("Foydalanuvchi: a"))
        assertTrue(text.endsWith("c"))
    }

    @Test fun transcriptTrimsOldTurns() {
        val many = (1..100).flatMap { listOf(Msg("user", "x".repeat(500)), Msg("assistant", "y".repeat(500))) } + Msg("user", "OXIRGI")
        val (_, text) = TranscriptFormat.render(many)
        assertTrue(text.length <= TranscriptFormat.MAX_CHARS)
        assertTrue(text.endsWith("OXIRGI"))
    }

    @Test fun sseDelta() {
        assertEquals("Sa", SseParser.parseDelta("data: {\"choices\":[{\"delta\":{\"content\":\"Sa\"}}]}"))
        assertEquals(SseParser.DONE, SseParser.parseDelta("data: [DONE]"))
        assertNull(SseParser.parseDelta(": keep-alive"))
    }
}

class AgentPromptTest {
    @Test fun includesMemoryKnowledgeAndTools() {
        val p = AgentPrompt.build("PERSONA", "ROL", "Murod", listOf("futbolni yoqtiradi"), listOf(KHit(1, "Doc", "u", "matn", 1)), "ASBOBLAR...")
        assertTrue(p.startsWith("PERSONA"))
        listOf("ROLING: ROL", "Murod", "futbolni yoqtiradi", "[Doc] matn", "ASBOBLAR...").forEach { assertTrue(it, p.contains(it)) }
    }

    @Test fun omitsEmptySections() {
        val p = AgentPrompt.build("P", "", "", emptyList(), emptyList(), "")
        assertFalse(p.contains("XOTIRA")); assertFalse(p.contains("BILIM")); assertFalse(p.contains("ROLING"))
    }
}

class ExpressionArtTest {
    @Test fun escapesAndValidates() {
        val html = ExpressionArt.render("happy", listOf("#123456", "red;</style><script>", "#ABCDEF"), 0.8, "<b>", "<img onerror=x>")
        assertTrue(html.contains("\"#123456\",\"#ABCDEF\""))
        assertFalse(html.contains("<img onerror"))
        assertFalse(html.contains("red;</style>"))
        assertTrue(html.contains("&lt;b&gt;"))
    }

    @Test fun unknownMoodFallsBack() {
        assertEquals("thinking", ExpressionArt.find("noma'lum").key)
        assertEquals("calm", ExpressionArt.find("Xotirjamlik").key)
    }
}

class UrlInputTest {
    @Test fun keepsUrls() = assertEquals("https://kun.uz/news", UrlInput.normalize(" https://kun.uz/news "))
    @Test fun addsScheme() = assertEquals("https://kun.uz", UrlInput.normalize("kun.uz"))
    @Test fun searchesText() = assertTrue(UrlInput.normalize("ob havo toshkent").startsWith("https://duckduckgo.com/?q=ob+havo"))
}

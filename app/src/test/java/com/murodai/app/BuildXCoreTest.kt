package com.murodai.app

import com.murodai.app.buildx.ai.AdapterException
import com.murodai.app.buildx.ai.ApiProtocol
import com.murodai.app.buildx.ai.AuthType
import com.murodai.app.buildx.ai.Capability
import com.murodai.app.buildx.ai.JsonPath
import com.murodai.app.buildx.ai.ModelProfile
import com.murodai.app.buildx.ai.ModelRouter
import com.murodai.app.buildx.ai.ModelStats
import com.murodai.app.buildx.ai.ProtocolAdapters
import com.murodai.app.buildx.ai.ProviderConfig
import com.murodai.app.buildx.ai.TaskKind
import com.murodai.app.buildx.core.EventBus
import com.murodai.app.buildx.core.LedgerException
import com.murodai.app.buildx.core.LedgerTask
import com.murodai.app.buildx.core.Redactor
import com.murodai.app.buildx.core.TaskLedger
import com.murodai.app.buildx.core.TaskStatus
import com.murodai.app.buildx.telemetry.HealthScores
import com.murodai.app.buildx.telemetry.Priority
import com.murodai.app.buildx.telemetry.RecommendationEngine
import com.murodai.app.buildx.telemetry.TelemetrySnapshot
import com.murodai.app.engine.Msg
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskLedgerTest {
    @Test fun verifiedRequiresEvidence() {
        val l = TaskLedger { 0 }
        l.add(LedgerTask("a", "A"))
        try { l.transition("a", TaskStatus.VERIFIED); throw AssertionError("dalilsiz tasdiq o'tib ketdi") } catch (e: LedgerException) { }
        assertEquals(TaskStatus.VERIFIED, l.transition("a", TaskStatus.VERIFIED, evidence = "test o'tdi"))
    }

    @Test fun dependencyBlocksExecution() {
        val l = TaskLedger { 0 }
        l.add(LedgerTask("a", "A")); l.add(LedgerTask("b", "B", dependsOn = listOf("a")))
        assertEquals(TaskStatus.WAITING, l.transition("b", TaskStatus.EXECUTING))
        assertEquals(listOf("a"), l.ready().map { it.id })
        l.transition("a", TaskStatus.VERIFIED, evidence = "ok")
        assertEquals(TaskStatus.EXECUTING, l.transition("b", TaskStatus.EXECUTING))
    }

    @Test fun unknownDependencyRejected() {
        val l = TaskLedger { 0 }
        try { l.add(LedgerTask("b", "B", dependsOn = listOf("x"))); throw AssertionError() } catch (e: LedgerException) { }
    }

    @Test fun progressIsWeightedAndIgnoresCancelled() {
        val l = TaskLedger { 0 }
        l.add(LedgerTask("a", "A", weight = 3)); l.add(LedgerTask("b", "B", weight = 1)); l.add(LedgerTask("c", "C", weight = 6))
        assertNull(TaskLedger { 0 }.progress().percent)
        l.transition("a", TaskStatus.VERIFIED, evidence = "ok")
        l.transition("c", TaskStatus.CANCELLED)
        assertEquals(75, l.progress().percent)
    }

    @Test fun terminalStateIsFinal() {
        val l = TaskLedger { 0 }
        l.add(LedgerTask("a", "A")); l.transition("a", TaskStatus.FAILED)
        try { l.transition("a", TaskStatus.EXECUTING); throw AssertionError() } catch (e: LedgerException) { }
    }
}

class RedactorAndEventsTest {
    @Test fun redactsSecrets() {
        val r = Redactor.redact("Authorization: Bearer abcdef1234567890 key sk-proj-ABCDEFGHIJKLMN url?key=AIzaSyXXXXXXXXXXXXXXXXXXXXXX&x=1 password=hunter2")
        assertFalse(r.contains("abcdef1234567890")); assertFalse(r.contains("ABCDEFGHIJKLMN"))
        assertFalse(r.contains("AIzaSy")); assertFalse(r.contains("hunter2"))
    }

    @Test fun busKeepsCapacityAndCounts() {
        val bus = EventBus(capacity = 3) { 1000 }
        bus.info("a", "1"); bus.warn("a", "2"); bus.error("b", "3"); bus.error("b", "4")
        assertEquals(3, bus.recent.value.size)
        assertEquals("4", bus.recent.value.first().message)
        val s = bus.stats()
        assertEquals(2, s.errors); assertEquals(1, s.warnings); assertEquals(2, s.bySource["b"])
    }

    @Test fun busRedactsMessages() {
        val bus = EventBus { 0 }
        assertFalse(bus.error("ai", "HTTP 401 Bearer sk-1234567890abcdef").message.contains("1234567890abcdef"))
    }
}

class ProtocolAdaptersTest {
    private val msgs = listOf(Msg("system", "Sen yordamchisan"), Msg("user", "Salom"), Msg("user", "\"qo'shtirnoq\"\nyangi qator"))
    private fun prov(proto: ApiProtocol, auth: AuthType = AuthType.BEARER, name: String = "", body: String = "", path: String = "", resp: String = "") =
        ProviderConfig("p", "P", "https://api.example.com/v1/", proto, auth, name, path, body, resp)

    @Test fun openAiRequest() {
        val s = ProtocolAdapters.buildRequest(prov(ApiProtocol.OPENAI_CHAT), "m1", msgs, 100, "KEY")
        assertEquals("https://api.example.com/v1/chat/completions", s.url)
        assertEquals("Bearer KEY", s.headers["Authorization"])
        val o = JSONObject(s.body)
        assertEquals("m1", o.getString("model")); assertEquals(3, o.getJSONArray("messages").length())
        assertFalse(s.redacted().contains("KEY"))
    }

    @Test fun anthropicMovesSystemAndMergesTurns() {
        val s = ProtocolAdapters.buildRequest(prov(ApiProtocol.ANTHROPIC_MESSAGES, AuthType.HEADER, "x-api-key"), "claude", msgs, 50, "K")
        assertEquals("https://api.example.com/v1/messages", s.url)
        assertEquals("K", s.headers["x-api-key"]); assertEquals("2023-06-01", s.headers["anthropic-version"])
        val o = JSONObject(s.body)
        assertEquals("Sen yordamchisan", o.getString("system"))
        assertEquals(1, o.getJSONArray("messages").length())
    }

    @Test fun geminiShapeAndQueryKey() {
        val s = ProtocolAdapters.buildRequest(prov(ApiProtocol.GEMINI_GENERATE, AuthType.QUERY, "key"), "gemini-x", msgs, 10, "a b")
        assertTrue(s.url.endsWith("/models/gemini-x:generateContent?key=a+b"))
        val o = JSONObject(s.body)
        assertEquals("user", o.getJSONArray("contents").getJSONObject(0).getString("role"))
        assertNotNull(o.optJSONObject("systemInstruction"))
    }

    @Test fun customTemplateEscapesText() {
        val p = prov(ApiProtocol.CUSTOM_TEMPLATE, AuthType.NONE, body = "{\"m\":\"{{model}}\",\"p\":\"{{prompt}}\",\"n\":{{max_tokens}},\"all\":{{messages_json}}}", path = "gen", resp = "out.0.text")
        val s = ProtocolAdapters.buildRequest(p, "mm", msgs, 7, null)
        assertEquals("https://api.example.com/v1/gen", s.url)
        val o = JSONObject(s.body) // yaroqli JSON bo'lishi shart
        assertEquals("\"qo'shtirnoq\"\nyangi qator", o.getString("p"))
        assertEquals(7, o.getInt("n")); assertEquals(3, o.getJSONArray("all").length())
        assertEquals("salom", ProtocolAdapters.parseReply(p, "{\"out\":[{\"text\":\"salom\"}]}").text)
    }

    @Test fun parsesUsage() {
        val r = ProtocolAdapters.parseReply(prov(ApiProtocol.OPENAI_CHAT), "{\"choices\":[{\"message\":{\"content\":\"hi\"}}],\"usage\":{\"prompt_tokens\":5,\"completion_tokens\":2}}")
        assertEquals("hi", r.text); assertEquals(5, r.inputTokens); assertEquals(2, r.outputTokens)
        val a = ProtocolAdapters.parseReply(prov(ApiProtocol.ANTHROPIC_MESSAGES), "{\"content\":[{\"type\":\"text\",\"text\":\"a\"},{\"type\":\"text\",\"text\":\"b\"}]}")
        assertEquals("ab", a.text); assertNull(a.inputTokens)
        val g = ProtocolAdapters.parseReply(prov(ApiProtocol.GEMINI_GENERATE), "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"g\"}]}}],\"usageMetadata\":{\"promptTokenCount\":3}}")
        assertEquals("g", g.text); assertEquals(3, g.inputTokens)
    }

    @Test(expected = AdapterException::class) fun providerErrorSurfaces() {
        ProtocolAdapters.parseReply(prov(ApiProtocol.OPENAI_CHAT), "{\"error\":{\"message\":\"quota\"}}")
    }

    @Test fun jsonPath() {
        val o = JSONObject("{\"a\":{\"b\":[1,{\"c\":\"x\"}]}}")
        assertEquals("x", JsonPath.read(o, "a.b.1.c")); assertNull(JsonPath.read(o, "a.b.5")); assertNull(JsonPath.read(o, "a.z"))
    }
}

class ModelRouterTest {
    private val providers = listOf(
        ProviderConfig("p1", "A", "https://a", ApiProtocol.OPENAI_CHAT, keyCount = 1),
        ProviderConfig("p2", "B", "https://b", ApiProtocol.ANTHROPIC_MESSAGES, keyCount = 1),
        ProviderConfig("p3", "NoKey", "https://c", ApiProtocol.OPENAI_CHAT, keyCount = 0),
    )
    private val coder = ModelProfile("coder", "p1", "c", capabilities = setOf(Capability.TEXT, Capability.CODE))
    private val thinker = ModelProfile("thinker", "p2", "t", capabilities = setOf(Capability.TEXT, Capability.REASONING, Capability.CODE))
    private val vision = ModelProfile("vision", "p3", "v", capabilities = setOf(Capability.TEXT, Capability.VISION))
    private val all = listOf(coder, thinker, vision)

    @Test fun skipsProvidersWithoutKeys() = assertNull(ModelRouter.route(TaskKind.IMAGE_ANALYSIS, all, providers, emptyMap(), 0))

    @Test fun prefersMatchingCapabilities() =
        assertEquals("thinker", ModelRouter.route(TaskKind.DEBUG, all, providers, emptyMap(), 0)!!.model.id)

    @Test fun measuredFailuresDemote() {
        var s = ModelStats(); repeat(3) { s = s.onFailure("429", 1000) }
        assertTrue(s.circuitOpenUntil > 1000)
        val d = ModelRouter.route(TaskKind.DEBUG, all, providers, mapOf("thinker" to s), 1000)!!
        assertEquals("coder", d.model.id); assertEquals("thinker", d.fallbacks.first().id)
    }

    @Test fun reviewerUsesOtherProvider() =
        assertEquals("thinker", ModelRouter.reviewer(coder, all, providers, emptyMap(), 0)!!.id)

    @Test fun statsAverages() {
        val s = ModelStats().onSuccess(100, 10, 5, 0).onSuccess(300, null, null, 0).onFailure("x", 0)
        assertEquals(200L, s.avgLatencyMs); assertEquals(1, s.callsWithoutUsage); assertEquals(0L, s.circuitOpenUntil)
        assertEquals(0.000025, s.costUsd(coder.copy(inputPricePerM = 1.0, outputPricePerM = 3.0))!!, 1e-9)
        assertNull(s.costUsd(coder))
    }
}

class HealthAndRecommendationsTest {
    private fun snap(
        errors: Int = 0, crash: String? = null, provTotal: Int = 1, provUsable: Int = 1, local: Boolean = false,
        low: Boolean = false, free: Long? = 50_000, calls: Int = 0, fails: Int = 0, models: Int = 2,
    ) = TelemetrySnapshot(
        takenAt = 0, totalRamMb = 12_000, availRamMb = 6_000, lowMemory = low, appHeapUsedMb = 100, appHeapMaxMb = 512,
        freeStorageMb = free, appStorageMb = 10, thermalStatus = 0, batteryPercent = 80, charging = false, networkAvailable = true,
        processCpuPercent = null, uptimeMs = 1000, lastCrash = crash, errorsLastHour = errors, warningsLastHour = 0,
        providersTotal = provTotal, providersUsable = provUsable, modelsTotal = models, modelsEnabled = models,
        aiCalls = calls, aiFailures = fails, aiFallbacks = 0, aiAvgLatencyMs = null, modelsWithOpenCircuit = 0,
        localModelReady = local, localModelName = null, tasksTotal = 0, tasksVerified = 0, tasksFailed = 0, tasksBlocked = 0,
        tasksActive = 0, secretStoreOk = true, keysStored = 1,
    )

    @Test fun stabilityFormula() {
        assertEquals(100, HealthScores.stability(snap()).value)
        assertEquals(40, HealthScores.stability(snap(errors = 3, crash = "x")).value)
    }

    @Test fun unmeasurableIsNull() {
        assertNull(HealthScores.aiAvailability(snap(provTotal = 0, provUsable = 0)).value)
        assertNull(HealthScores.taskCompleteness(snap()).value)
    }

    @Test fun aiScoreUsesMeasuredCalls() = assertEquals(75, HealthScores.aiAvailability(snap(calls = 4, fails = 1)).value)

    @Test fun recommendationsAreEvidenceBasedAndSorted() {
        val recs = RecommendationEngine.evaluate(snap(crash = "NPE", provTotal = 1, provUsable = 0, low = true, free = 300))
        assertEquals(Priority.CRITICAL, recs.first().priority)
        assertTrue(recs.any { it.id == "no_ai" }); assertTrue(recs.any { it.id == "storage" }); assertTrue(recs.any { it.id == "low_mem" })
        assertTrue(recs.all { it.evidence.isNotBlank() && it.verification.isNotBlank() })
    }

    @Test fun healthySystemHasNoRecommendations() = assertTrue(RecommendationEngine.evaluate(snap()).isEmpty())
}

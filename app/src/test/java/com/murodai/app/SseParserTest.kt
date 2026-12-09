package com.murodai.app

import com.murodai.app.ai.provider.SseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SseParserTest {
    @Test fun parsesDelta() = assertEquals("Salom", SseParser.parseDelta("""data: {"choices":[{"delta":{"content":"Salom"}}]}"""))
    @Test fun done() = assertEquals(SseParser.DONE, SseParser.parseDelta("data: [DONE]"))
    @Test fun ignoresComments() = assertNull(SseParser.parseDelta(": keep-alive"))
    @Test fun ignoresRoleOnly() = assertNull(SseParser.parseDelta("""data: {"choices":[{"delta":{"role":"assistant"}}]}"""))
    @Test fun nullContent() = assertNull(SseParser.parseDelta("""data: {"choices":[{"delta":{"content":null}}]}"""))
    @Test fun badJson() = assertNull(SseParser.parseDelta("data: {oops"))
}

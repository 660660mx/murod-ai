package uz.m1.core

import org.junit.Assert.*
import org.junit.Test

class OmniTest {
    private val l = listOf(
        Omni.Entry("https://www.youtube.com/watch?v=1", "Kuy — YouTube", 40, 2f), Omni.Entry("https://kun.uz/news/1", "Kun.uz yangiliklar", 12, 30f),
        Omni.Entry("https://kun.uz/news/2", "Ob-havo", 3, 5f), Omni.Entry("https://uz.wikipedia.org/wiki/Toshkent", "Toshkent — Vikipediya", 1, 400f, mark = true),
        Omni.Entry("https://example.com", "Namuna", 1, 900f),
    )
    @Test fun `manzil qatori takliflari`() {
        val h = Omni.hints("you", l); assertEquals("https://www.youtube.com/watch?v=1", h[0].url); assertEquals(Omni.Kind.SEARCH, h.last().kind)
        val k = Omni.hints("kun.uz", l); assertEquals(Omni.Kind.GO, k[0].kind); assertEquals("https://kun.uz", k[0].url); assertTrue(k.any { it.url.startsWith("https://kun.uz/news") })
        assertEquals("https://uz.wikipedia.org/wiki/Toshkent", Omni.hints("toshk", l)[0].url)
        assertTrue(Omni.hints("", l).isEmpty()); assertEquals(1, Omni.hints("qwzx", l).size)
    }
    @Test fun `tezkor kataklar - har saytdan bittasi, qadrlisi oldin`() {
        val t = Omni.top(l, 3); assertEquals(listOf("youtube.com", "kun.uz", "uz.wikipedia.org"), t.map { Omni.host(it.url) }); assertEquals(15, t[1].visits)
    }
}

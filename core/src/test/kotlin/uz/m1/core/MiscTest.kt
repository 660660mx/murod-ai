package uz.m1.core

import org.junit.Assert.*
import org.junit.Test

class MiscTest {
    @Test fun `manzil va qidiruv`() {
        assertEquals("https://kun.uz", AddressInput.toUrl(" kun.uz "))
        assertEquals("http://example.com/a?b=1", AddressInput.toUrl("http://example.com/a?b=1"))
        assertEquals("http://192.168.1.1:8080/", AddressInput.toUrl("192.168.1.1:8080/"))
        assertEquals("http://localhost:3000", AddressInput.toUrl("localhost:3000"))
        assertEquals("https://сайт.рф/x", AddressInput.toUrl("сайт.рф/x"))
        assertEquals("https://www.google.com/search?q=ob-havo+Toshkent", AddressInput.toUrl("ob-havo Toshkent"))
        assertEquals("https://www.google.com/search?q=3.14", AddressInput.toUrl("3.14"))
        assertTrue(AddressInput.toUrl("javascript:alert(1)")!!.startsWith("https://www.google.com/search"))
        assertTrue(AddressInput.toUrl("file:///sdcard/a")!!.startsWith("https://www.google.com/search"))
        assertNull(AddressInput.toUrl("   "))
    }

    @Test fun `kadr hisobi`() {
        val s = FrameStats()
        for (i in 0 until 60) s.add(i * 33L, 20)
        assertTrue(s.fps(59 * 33L) in 30..31)
        assertEquals(20, s.latencyMs())
        assertEquals(0, s.fps(10_000))
    }
}

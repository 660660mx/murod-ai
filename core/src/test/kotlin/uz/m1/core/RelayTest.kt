package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*
import uz.m1.core.net.*
import java.io.DataInputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList

/** Sinov uchun kichik MQTT pochtasi: ochiq pochtalar kabi xabarni obunachilarga uzatadi, xohlasak takrorlaydi va uzadi. */
class MiniBroker(private val dup: Boolean = false) {
    private val ss = ServerSocket(0); val port get() = ss.localPort
    private inner class C(val s: Socket) { val topics = CopyOnWriteArrayList<String>(); var id = ""; val o = s.getOutputStream()
        @Synchronized fun write(h: Int, b: ByteArray) { val l = ArrayList<Byte>(); var n = b.size; do { var d = n % 128; n /= 128; if (n > 0) d = d or 128; l += d.toByte() } while (n > 0); o.write(byteArrayOf(h.toByte()) + l.toByteArray() + b); o.flush() } }
    private val all = CopyOnWriteArrayList<C>(); val seen = ConcurrentLinkedQueue<ByteArray>(); @Volatile var count = 0
    init { Thread { while (true) { val s = runCatching { ss.accept() }.getOrNull() ?: break; Thread { serve(C(s)) }.apply { isDaemon = true; start() } } }.apply { isDaemon = true; start() } }
    private fun serve(c: C) {
        all += c; val i = DataInputStream(c.s.getInputStream())
        try { while (true) {
            val h = i.readUnsignedByte(); var m = 1; var len = 0; while (true) { val d = i.readUnsignedByte(); len += (d and 127) * m; if (d and 128 == 0) break; m *= 128 }
            val b = ByteArray(len); i.readFully(b)
            when (h shr 4) {
                1 -> { val pl = 10; val idl = ((b[pl].toInt() and 255) shl 8) or (b[pl + 1].toInt() and 255); c.id = String(b, pl + 2, idl); c.write(0x20, byteArrayOf(0, 0)) }
                8 -> { val tl = ((b[2].toInt() and 255) shl 8) or (b[3].toInt() and 255); c.topics += String(b, 4, tl); c.write(0x90, byteArrayOf(b[0], b[1], 1)) }
                3 -> { val tl = ((b[0].toInt() and 255) shl 8) or (b[1].toInt() and 255); val topic = String(b, 2, tl); var at = 2 + tl; if ((h shr 1) and 3 > 0) { c.write(0x40, b.copyOfRange(at, at + 2)); at += 2 }
                    val data = b.copyOfRange(at, b.size); seen += data; count++; val out = byteArrayOf((tl shr 8).toByte(), tl.toByte()) + topic.toByteArray() + data
                    for (x in all) if (topic in x.topics) runCatching { x.write(0x30, out); if (dup) x.write(0x30, out) } }
                12 -> c.write(0xD0, ByteArray(0))
                14 -> break
            }
        } } catch (_: Throwable) { } finally { all.remove(c); runCatching { c.s.close() } }
    }
    /** Shu nomli mijozning aloqasini uzadi (mobil tarmoq uzilishi kabi). */
    fun kick(prefix: String) { for (c in all) if (c.id.startsWith(prefix)) runCatching { c.s.close() } }
    fun stop() { ss.close(); for (c in all) runCatching { c.s.close() } }
}

class RelayTest {
    private fun local(b: MiniBroker) { Invite.brokers = listOf(Invite.Broker('H', "127.0.0.1", 0, b.port)) }

    @Test fun `taklif kodi, havola va shifr`() {
        val code = Invite.make(Invite.brokers[0]); assertEquals(9, code.length); assertEquals(code, Invite.clean(code.lowercase())); assertEquals(code, Invite.clean(Invite.link(code)))
        assertEquals(code, Invite.clean(" ${code.replace("-", "")} ")); assertNull(Invite.clean("ZZZZ-ZZZZ")); assertNull(Invite.clean("H12")); assertNotEquals(Invite.topic(code), Invite.topic(Invite.make(Invite.brokers[0])))
        val box = Invite.seal(Invite.key(code), "salom\tdunyo"); assertEquals("salom\tdunyo", Invite.open(Invite.key(code), box)); assertNull(Invite.open(Invite.key("HAAA-AAAA"), box))
        box[20] = (box[20] + 1).toByte(); assertNull("buzilgan xabar ochilmasligi kerak", Invite.open(Invite.key(code), box))
    }

    inner class Guest(code: String, val name: String) {
        val q = ConcurrentLinkedQueue<String>(); var last = emptyList<Session.Place>(); var bot: Robot? = null; var game: StageGame? = null; @Volatile var state = Client.State.CLOSED
        val pipe = RelayClient(code, { name }, { 2 }, { q += it }, { state = it })
        val s = Session { f -> pipe.send(*f) }.also { it.began = { g -> bot = Robot(g, 7 + name.length.toLong()); game = g }; it.ended = { l -> last = l } }
        fun step(now: Long) { while (true) s.take(q.poll() ?: break, now); val g = s.game; if (g != null) { if (g is Turns<*>) g.auto(); bot!!.go() }; s.frame(now) }
    }
    private fun until(sec: Int, vararg g: Guest, ok: () -> Boolean): Boolean { val end = System.currentTimeMillis() + sec * 1000; while (System.currentTimeMillis() < end) { val t = System.currentTimeMillis(); g.forEach { it.step(t) }; if (ok()) return true; Thread.sleep(8) }; return false }

    private fun game(dup: Boolean, cut: Boolean) {
        val broker = MiniBroker(dup); local(broker); val server = Server(0).open()
        var code: String? = null; val host = RelayHost(server).open { code = it }
        val t0 = System.currentTimeMillis(); while (code == null && System.currentTimeMillis() - t0 < 5000) Thread.sleep(10); assertNotNull("kod chiqmadi", code)
        val a = Guest(code!!, "Ali"); val b = Guest(code!!, "Vali"); a.pipe.open(); b.pipe.open()
        assertTrue("ulanmadi", until(10, a, b) { a.state == Client.State.ONLINE && b.state == Client.State.ONLINE })
        a.s.list(); a.s.make(Catalog.of(1)!!, 0, open = false); assertTrue(until(5, a, b) { a.s.room != null }); b.s.join(a.s.room!!.code)
        assertTrue(until(5, a, b) { a.s.people.size == 2 }); a.s.start(); assertTrue(until(8, a, b) { a.s.game != null && b.s.game != null })
        if (cut) { until(2, a, b) { false }; broker.kick("g"); assertTrue("qayta ulanmadi", until(15, a, b) { a.state == Client.State.ONLINE && b.state == Client.State.ONLINE }) }
        assertTrue("o‘yin tugamadi", until(120, a, b) { a.last.isNotEmpty() && b.last.isNotEmpty() })
        val ga = a.game as Turns<*>; val gb = b.game as Turns<*>; assertTrue(ga.over && gb.over); assertEquals(ga.result, gb.result)
        for (d in broker.seen) { val t = String(d, Charsets.ISO_8859_1); assertFalse("pochta ochiq matnni ko‘rmasligi kerak", "hello" in t || "Vali" in t || "welcome" in t) }
        println("relay: ${broker.count} xabar, takror=$dup, uzilish=$cut, ping ${a.pipe.pingMs} ms")
        a.pipe.close(); b.pipe.close(); host.close(); server.shutdown(); broker.stop()
    }
    @Test fun `internet orqali shaxmat - pochta faqat shifrni koradi`() = game(dup = false, cut = false)
    @Test fun `takror kelgan xabarlar tashlanadi`() = game(dup = true, cut = false)
    @Test fun `aloqa uzilsa ozi tiklanadi va oyin davom etadi`() = game(dup = false, cut = true)
}

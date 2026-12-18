package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.net.*
import java.util.concurrent.ConcurrentLinkedQueue

class NetTest {
    private class Fake : Link { val got = ArrayList<String>(); var closed = false; override fun send(text: String) { got += text }; override fun close() { closed = true }; fun last(c: String) = got.last { it.startsWith("$c\t") || it == c }.split("\t"); fun has(c: String) = got.any { it.startsWith("$c\t") || it == c } }
    private var t = 1_000_000L
    private fun rooms() = Rooms({ t }, java.util.Random(4))

    @Test fun `navbatli xona - yurishlar hammaga bir xil tartibda`() {
        val r = rooms(); val a = Fake(); val b = Fake(); val c = Fake(); val pa = r.hello(a, "Ali", 1, "x"); val pb = r.hello(b, "Vali", 2, "x"); val pc = r.hello(c, "G", 2, "x")
        r.handle(pa, "make\t50\t0\tturn\t2\t0\t\t100"); val code = a.last("room")[1]; r.handle(pa, "start"); assertTrue("yolg'iz boshlanmaydi", a.has("err"))
        r.handle(pb, "join\t${code.lowercase()}"); r.handle(pc, "join\t$code"); assertEquals("full", c.last("err")[1]); r.handle(pb, "start"); assertFalse("faqat egasi boshlaydi", b.has("begin")); r.handle(pa, "start")
        assertEquals(a.last("begin")[1], b.last("begin")[1]); assertEquals("${pa.id},${pb.id}", b.last("begin")[5])
        r.handle(pa, "move\tbir"); r.handle(pb, "move\tikki"); assertEquals(a.got.filter { it.startsWith("move") }, b.got.filter { it.startsWith("move") })
        // Uzilib qayta ulanish: yurishlar qaytadan keladi.
        r.lost(pb, b); t += 10_000; r.tick(); val b2 = Fake(); assertEquals(pb.id, r.hello(b2, "Vali", 2, pb.token).id); assertEquals(2, b2.got.count { it.startsWith("move") })
        r.lost(pb, b2); t += 60_000; repeat(15) { r.tick() }; assertEquals(1, r.rooms[code]!!.people.size); assertEquals("gone", a.got.last { it.startsWith("gone") }.split("\t")[0])
        r.leave(pa); assertTrue(r.rooms.isEmpty())
    }
    @Test fun `soxta ochko va spam otmaydi`() {
        val r = rooms(); val a = Fake(); val b = Fake(); val pa = r.hello(a, "Ali", 1, "x"); val pb = r.hello(b, "admin", 1, "x"); assertEquals("O‘yinchi", pb.name)
        r.handle(pa, "make\t1\t0\tscore\t50\t1\t\t1000"); r.handle(pb, "quick\t1\t0\tscore\t50\t1000"); assertEquals(pa.room, pb.room); r.handle(pa, "start"); t += 4000
        r.handle(pa, "score\t999999\t0"); assertEquals(0, pa.score); t += 20_000; r.handle(pa, "score\t700\t0"); assertEquals(700, pa.score); r.handle(pb, "score\t5000\t0"); assertTrue(pb.score <= 1000)
        repeat(500) { r.handle(pb, "say\t1") }; assertTrue("${a.got.count { it.startsWith("say") }}", a.got.count { it.startsWith("say") } <= 121)
    }
    @Test fun `turnir - har bosqichda yarmi qoladi`() {
        val r = rooms(); val l = List(17) { Fake() }; val p = l.mapIndexed { i, f -> r.hello(f, "O$i", 0, "x") }; r.handle(p[0], "make\t3\t0\tcup\t100\t1\t\t1000"); val code = l[0].last("room")[1]; p.drop(1).forEach { r.handle(it, "join\t$code") }; r.handle(p[0], "start")
        val left = ArrayList<Int>()
        for (k in 0..4) { t += 60_000; val live = p.filter { !it.out }; left += live.size; live.forEachIndexed { i, q -> r.handle(q, "score\t${100 + i * 10}\t1") } }
        assertEquals(listOf(17, 9, 5, 3, 2), left); assertTrue(l[0].has("end"))
    }
    /** Haqiqiy tarmoq orqali: 1000 ta mijoz bitta xonada. */
    @Test fun `ming kishi bitta turnirda`() {
        val port = 47999; val s = Server(port).open(); val n = if (System.getenv("CI") != null) 120 else 1000; val ok = java.util.concurrent.atomic.AtomicInteger(); val ranks = java.util.concurrent.atomic.AtomicInteger(); val begun = java.util.concurrent.atomic.AtomicInteger()
        val code = java.util.concurrent.atomic.AtomicReference(""); val sel = java.nio.channels.Selector.open(); val rnd = java.util.Random(1)
        class C(val ch: java.nio.channels.SocketChannel, val i: Int) { var head = true; var place = 0; val f = Frames({ t -> val q = t.split("\t"); when (q[0]) { "welcome" -> if (i == 0) say("make\t7\t0\tscore\t1000\t1\t\t1000"); "room" -> { ok.incrementAndGet(); if (i == 0) code.set(q[1]) }; "begin" -> begun.incrementAndGet(); "rank" -> { if (place == 0) ranks.incrementAndGet(); place = q[2].toInt() } } }, { _, _ -> })
            fun say(x: String) { val b = java.nio.ByteBuffer.wrap(Wire.frame(1, x.toByteArray(), byteArrayOf(1, 2, 3, 4))); while (b.hasRemaining()) ch.write(b) } }
        val cs = ArrayList<C>(); val buf = java.nio.ByteBuffer.allocate(65536)
        fun add(i: Int) { val ch = java.nio.channels.SocketChannel.open(java.net.InetSocketAddress("127.0.0.1", port)); ch.write(java.nio.ByteBuffer.wrap("GET / HTTP/1.1\r\nHost: x\r\nUpgrade: websocket\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n\r\n".toByteArray())); ch.configureBlocking(false); val c = C(ch, i); ch.register(sel, 1, c); cs += c }
        fun pump(ms: Long, until: () -> Boolean) { val end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end && !until()) { sel.select(10); val it = sel.selectedKeys().iterator(); while (it.hasNext()) { val k = it.next(); it.remove(); val c = k.attachment() as C; buf.clear(); val r = c.ch.read(buf); if (r < 0) { k.cancel(); continue }; var from = 0
            if (c.head) { val h = String(buf.array(), 0, r, Charsets.ISO_8859_1); val e = h.indexOf("\r\n\r\n"); from = e + 4; c.head = false; c.say("hello\t${Server.VERSION}\tBot${c.i}\t0\tx") }; c.f.feed(buf.array(), from, r - from) } } }
        try {
            val t0 = System.currentTimeMillis(); add(0); pump(3000) { code.get() != "" }; for (i in 1 until n) { add(i); if (i % 50 == 0) pump(20) { false } }; pump(4000) { s.rooms.online == n }; assertEquals(n, s.rooms.online)
            for (c in cs.drop(1)) c.say("join\t${code.get()}"); pump(15000) { ok.get() >= n }; assertEquals("hammasi kirdi", n, ok.get()); cs[0].say("start"); pump(8000) { begun.get() >= n }; assertEquals(n, begun.get())
            pump(3700) { false }; for (c in cs) c.say("score\t${rnd.nextInt(200)}\t0"); val t1 = System.currentTimeMillis(); pump(15000) { ranks.get() >= n }; assertEquals("jadval hammaga yetdi", n, ranks.get())
            println("$n mijoz: ulanish va kirish ${t1 - t0 - 3700} ms ichida, jadval ${System.currentTimeMillis() - t1} ms da hammaga yetdi")
        } finally { cs.forEach { it.ch.close() }; s.shutdown() }
    }
    @Test fun `mijoz ulanadi, uziladi va qayta ulanadi`() {
        val port = 47998; var s = Server(port).open(); val got = ConcurrentLinkedQueue<String>(); val st = ConcurrentLinkedQueue<Client.State>()
        val c = Client("127.0.0.1:$port", { "Murodjon" }, { 3 }, { got += it }, { st += it }).open()
        fun wait(f: () -> Boolean) { val e = System.currentTimeMillis() + 6000; while (!f() && System.currentTimeMillis() < e) Thread.sleep(10); assertTrue(f()) }
        wait { Client.State.ONLINE in st }; c.send("make", 5, 0, "score", 10, 1, "", 100); wait { got.any { it.startsWith("room") } }; wait { c.pingMs >= 0 }
        s.shutdown(); wait { Client.State.RETRY in st }; st.clear(); s = Server(port).open(); wait { Client.State.ONLINE in st }; c.close(); s.shutdown()
        assertEquals("wss://abc.onrender.com/", Client.normal("https://abc.onrender.com/")); assertEquals("ws://10.0.0.2:${Wire.PORT}/", Client.normal("10.0.0.2"))
    }
}

package uz.m1.core.net

import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel

/**
 * WebSocket server, bitta oqim va kutubxonasiz. Xuddi shu kod telefonda (bitta Wi-Fi ichida o'ynash uchun)
 * va bulutda (masofadan, 1000+ kishi) ishlaydi.
 */
class Server(private val port: Int = Wire.PORT, val rooms: Rooms = Rooms(), private val log: (String) -> Unit = {}) : Thread("M1-Server") {
    private inner class Conn(val ch: SocketChannel, val key: SelectionKey) : Link {
        val out = ArrayDeque<ByteBuffer>(); var queued = 0; var open = false; val head = StringBuilder(); var player: Rooms.Player? = null; var seen = System.currentTimeMillis(); var closing = false
        val frames = Frames(::text, { op, d -> if (op == Wire.PING) raw(Wire.frame(Wire.PONG, d)) else if (op == Wire.CLOSE) closing = true })
        fun text(s: String) {
            val p = player
            if (p != null) { rooms.handle(p, s); return }
            val f = Wire.split(s); if (f[0] != "hello" || f.size < 5) { closing = true; return }
            if (f[1] != VERSION) { send(Wire.pack("err", "version", "Ilovani yangilang")); closing = true; return }
            player = runCatching { rooms.hello(this, f[2], f[3].toIntOrNull() ?: 0, f[4]) }.getOrElse { closing = true; null }
        }
        fun raw(b: ByteArray) { if (closing && open.not()) return; if (queued > 1_500_000) { closing = true; return }; out.addLast(ByteBuffer.wrap(b)); queued += b.size; if (key.isValid) key.interestOps(SelectionKey.OP_READ or SelectionKey.OP_WRITE) }
        override fun send(text: String) = raw(Wire.frame(Wire.TEXT, text.toByteArray()))
        override fun close() { closing = true }
    }
    /** Boshqa oqimlardan kelgan ishlar (relay va Nearby eshiklari) shu oqimda bajariladi. */
    private val jobs = java.util.concurrent.ConcurrentLinkedQueue<() -> Unit>()
    fun post(job: () -> Unit) { jobs.add(job); selector.wakeup() }
    /**
     * Tarmoq soketisiz kiruvchi eshik: matn internet relay yoki Bluetooth/Wi-Fi Direct orqali keladi,
     * xonalar esa xuddi WebSocket o'yinchisidek ko'radi. [text] va [gone] istalgan oqimdan chaqiriladi.
     */
    inner class Gate(private val out: (String) -> Unit, private val shut: () -> Unit) : Link {
        private var player: Rooms.Player? = null
        fun text(s: String) = post {
            val p = player
            if (p != null && !s.startsWith("hello\t")) rooms.handle(p, s)
            else { val f = Wire.split(s); if (f[0] == "hello" && f.size >= 5) { if (f[1] != VERSION) send(Wire.pack("err", "version", "Ilovani yangilang")) else player = runCatching { rooms.hello(this, f[2], f[3].toIntOrNull() ?: 0, f[4]) }.getOrNull() } }
        }
        fun gone() = post { player?.let { rooms.lost(it, this) }; player = null }
        override fun send(text: String) = out(text)
        override fun close() = shut()
    }
    private val selector = Selector.open(); private val server = ServerSocketChannel.open(); @Volatile private var run = true
    private val conns = LinkedHashSet<Conn>(); private val buf = ByteBuffer.allocateDirect(32 * 1024); private val tmp = ByteArray(32 * 1024)
    val connections get() = conns.size

    fun open(): Server { server.socket().reuseAddress = true; server.bind(InetSocketAddress(port), 512); server.configureBlocking(false); server.register(selector, SelectionKey.OP_ACCEPT); isDaemon = true; start(); return this }
    fun shutdown() { run = false; selector.wakeup(); runCatching { join(1500) } }

    override fun run() {
        var last = 0L
        try {
            while (run) {
                selector.select(20)
                while (true) { val j = jobs.poll() ?: break; runCatching(j).onFailure { e -> log("job: $e") } }
                val it = selector.selectedKeys().iterator()
                while (it.hasNext()) { val k = it.next(); it.remove(); if (!k.isValid) continue
                    if (k.isAcceptable) accept() else { val c = k.attachment() as Conn; runCatching { if (k.isReadable) read(c); if (k.isValid && k.isWritable) write(c) }.onFailure { drop(c) } } }
                val now = System.currentTimeMillis()
                if (now - last >= 66) { last = now; runCatching { rooms.tick() }.onFailure { e -> log("tick: $e") }
                    for (c in conns.toList()) if (c.closing && c.out.isEmpty() || now - c.seen > 70_000 || !c.open && now - c.seen > 8000) drop(c) }
            }
        } catch (e: Throwable) { log("server: $e") } finally { conns.toList().forEach(::drop); runCatching { server.close() }; runCatching { selector.close() } }
    }
    private fun accept() { while (true) { val ch = runCatching { server.accept() }.getOrNull() ?: return; if (conns.size >= Rooms.LIMIT) { ch.close(); continue }; ch.configureBlocking(false); ch.socket().tcpNoDelay = true; val k = ch.register(selector, SelectionKey.OP_READ); val c = Conn(ch, k); k.attach(c); conns += c } }
    private fun read(c: Conn) {
        buf.clear(); val n = c.ch.read(buf); if (n < 0) { drop(c); return }; if (n == 0) return
        c.seen = System.currentTimeMillis(); buf.flip(); buf.get(tmp, 0, n)
        if (c.open) { c.frames.feed(tmp, 0, n); return }
        c.head.append(String(tmp, 0, n, Charsets.ISO_8859_1)); if (c.head.length > 8192) { drop(c); return }
        val end = c.head.indexOf("\r\n\r\n"); if (end < 0) return
        val lines = c.head.substring(0, end).split("\r\n"); val h = lines.drop(1).associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }; val key = h["sec-websocket-key"]
        if (key != null) {
            c.open = true; c.raw("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${Wire.accept(key)}\r\n\r\n".toByteArray())
            val rest = c.head.substring(end + 4).toByteArray(Charsets.ISO_8859_1); if (rest.isNotEmpty()) c.frames.feed(rest, 0, rest.size)
        } else {
            val body = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'><title>3D M1</title><body style='font:18px system-ui;background:#0d1117;color:#e6edf3;padding:32px'><h1>3D M1 serveri ishlayapti</h1><p>Onlayn: ${rooms.online}<p>Xonalar: ${rooms.rooms.size}<p>Eng ko‘p bir vaqtda: ${rooms.peak}<p>Ilovada shu sahifa manzilini kiriting.".toByteArray()
            c.raw("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray() + (if (lines[0].startsWith("HEAD")) ByteArray(0) else body)); c.closing = true
        }
    }
    private fun write(c: Conn) {
        while (c.out.isNotEmpty()) { val b = c.out.first(); c.queued -= c.ch.write(b); if (b.hasRemaining()) return; c.out.removeFirst() }
        c.key.interestOps(SelectionKey.OP_READ); if (c.closing) drop(c)
    }
    private fun drop(c: Conn) { if (!conns.remove(c)) return; runCatching { c.key.cancel() }; runCatching { c.ch.close() }; c.player?.let { rooms.lost(it, c) } }

    companion object {
        const val VERSION = "4"
        @JvmStatic fun main(a: Array<String>) {
            val port = (System.getenv("PORT") ?: a.firstOrNull() ?: "${Wire.PORT}").toInt()
            val s = Server(port, log = ::println); s.open(); println("3D M1 server: $port"); while (true) { sleep(60_000); println("onlayn ${s.rooms.online}, xona ${s.rooms.rooms.size}, eng ko'p ${s.rooms.peak}") }
        }
    }
}

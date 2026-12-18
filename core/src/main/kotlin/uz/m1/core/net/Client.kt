package uz.m1.core.net

import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory

/** Serverga ulanish: uzilsa o'zi qayta ulanadi va o'yinni davom ettiradi. Xabarlar [onText] orqali fon oqimida keladi. */
class Client(address: String, private val name: () -> String, private val face: () -> Int, private val onText: (String) -> Unit, private val onState: (State) -> Unit) : Pipe {
    enum class State { CONNECTING, ONLINE, RETRY, CLOSED }
    private val uri = URI(normal(address)); @Volatile private var run = true; @Volatile private var socket: Socket? = null
    private val out = LinkedBlockingQueue<ByteArray>(800); private val rnd = java.util.Random()
    @Volatile var session = "new"; @Volatile override var pingMs = -1; private set
    @Volatile private var pingAt = 0L

    override fun open(): Client { Thread(::loop, "M1-Net").apply { isDaemon = true; start() }; return this }
    override fun send(vararg f: Any) { if (!out.offer(frame(Wire.TEXT, Wire.pack(*f).toByteArray()))) Unit }
    override fun close() { run = false; runCatching { socket?.close() }; onState(State.CLOSED) }
    private fun frame(op: Int, d: ByteArray) = Wire.frame(op, d, ByteArray(4).also(rnd::nextBytes))

    private fun loop() {
        var wait = 600L
        while (run) {
            onState(State.CONNECTING)
            runCatching { connect(); wait = 600 }
            runCatching { socket?.close() }
            if (!run) break
            onState(State.RETRY); Thread.sleep(wait); wait = minOf(8000, wait * 2)
        }
    }
    private fun connect() {
        val tls = uri.scheme == "wss"; val port = if (uri.port > 0) uri.port else if (tls) 443 else 80
        // Bepul bulut server uyquda bo'lsa, birinchi javob bir daqiqagacha kechikishi mumkin.
        var s = Socket(); s.connect(InetSocketAddress(uri.host, port), 12_000); if (tls) s = SSLSocketFactory.getDefault().let { (it as SSLSocketFactory).createSocket(s, uri.host, port, true) }
        socket = s; s.tcpNoDelay = true; s.soTimeout = 75_000; val o = s.getOutputStream(); val i = s.getInputStream().buffered(32 * 1024)
        if (tls) (s as javax.net.ssl.SSLSocket).let { it.sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }; it.startHandshake() }
        val key = java.util.Base64.getEncoder().encodeToString(ByteArray(16).also(rnd::nextBytes))
        o.write("GET ${uri.rawPath.ifEmpty { "/" }} HTTP/1.1\r\nHost: ${uri.host}${if (uri.port > 0) ":$port" else ""}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n\r\n".toByteArray()); o.flush()
        val head = StringBuilder(); while (!head.endsWith("\r\n\r\n")) { val b = i.read(); if (b < 0 || head.length > 8192) throw java.io.IOException("javob yo'q"); head.append(b.toChar()) }
        if (!head.startsWith("HTTP/1.1 101") || Wire.accept(key) !in head) throw java.io.IOException("server rad etdi")
        s.soTimeout = 25_000; out.clear(); o.write(frame(Wire.TEXT, Wire.pack("hello", Server.VERSION, name(), face(), session).toByteArray()))
        val alive = java.util.concurrent.atomic.AtomicBoolean(true); val w = Thread({ writer(o, alive) }, "M1-Net-out").apply { isDaemon = true; start() }
        try {
            val f = Frames({ t ->
                if (t.startsWith("welcome\t")) { session = Wire.split(t)[2]; onState(State.ONLINE) }
                if (t.startsWith("pong\t")) pingMs = (System.nanoTime() / 1_000_000 - pingAt).toInt().coerceAtLeast(0)
                onText(t)
            }, { op, d -> if (op == Wire.PING) out.offer(frame(Wire.PONG, d)) else if (op == Wire.CLOSE) alive.set(false) })
            val b = ByteArray(16 * 1024); while (run && alive.get()) { val n = i.read(b); if (n < 0) break; f.feed(b, 0, n) }
        } finally { alive.set(false); w.interrupt() }
    }
    private fun writer(o: OutputStream, alive: java.util.concurrent.atomic.AtomicBoolean) {
        try { var last = 0L
            while (alive.get()) { val m = out.poll(1, TimeUnit.SECONDS); if (m != null) { o.write(m); while (true) o.write(out.poll() ?: break); o.flush() }
                val t = System.nanoTime() / 1_000_000; if (t - last > 5000) { last = t; pingAt = t; o.write(frame(Wire.TEXT, Wire.pack("ping", t).toByteArray())); o.flush() } }
        } catch (_: Exception) { alive.set(false); runCatching { socket?.close() } }
    }

    companion object {
        /** `https://...`, `ws://...` yoki oddiy `192.168.1.5` ham qabul qilinadi. */
        fun normal(a: String): String { val s = a.trim().trimEnd('/'); return when { s.startsWith("https://") -> "wss://" + s.drop(8); s.startsWith("http://") -> "ws://" + s.drop(7); s.startsWith("ws") && "://" in s -> s; s.matches(Regex("[0-9.]+")) -> "ws://$s:${Wire.PORT}"; s.matches(Regex("[0-9.]+:[0-9]+")) -> "ws://$s"; else -> "wss://$s" } + "/" }
        /** Bitta Wi-Fi tarmog'idagi 3D M1 xonalarini topadi: 254 manzil parallel tekshiriladi. */
        fun discover(prefixes: List<String>, skip: Set<String> = emptySet(), timeoutMs: Int = 450): List<String> {
            val pool = java.util.concurrent.Executors.newFixedThreadPool(64); val found = java.util.Collections.synchronizedList(ArrayList<String>())
            for (p in prefixes) for (k in 1..254) { val ip = "$p.$k"; if (ip in skip) continue; pool.execute { runCatching { Socket().use { it.connect(InetSocketAddress(ip, Wire.PORT), timeoutMs); found += ip } } } }
            pool.shutdown(); pool.awaitTermination(8, TimeUnit.SECONDS); return found.toList()
        }
    }
}

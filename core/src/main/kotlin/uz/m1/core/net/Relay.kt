package uz.m1.core.net

import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** Telefonlararo har qanday aloqa: WebSocket, internet relay yoki Bluetooth / Wi-Fi Direct. */
interface Pipe { val pingMs: Int; fun open(): Pipe; fun send(vararg f: Any); fun close() }

/**
 * Taklif kodi: masalan "HK7Q-M9XA". Birinchi harf — qaysi ochiq MQTT pochtasi ishlatilgani, qolgani tasodifiy.
 * Koddan mavzu nomi va shifr kaliti chiqariladi: pochta faqat shifrlangan baytlarni ko'radi, kalit hech qayerga yuborilmaydi.
 */
object Invite {
    class Broker(val letter: Char, val host: String, val tlsPort: Int = 8883, val plainPort: Int = 1883)
    /** Ro'yxatdan ro'yxatsiz ishlaydigan ochiq pochtalar. Ular bizniki emas: ba'zan band bo'lishi mumkin, shuning uchun bir nechta. */
    @Volatile var brokers = listOf(Broker('H', "broker.hivemq.com"), Broker('E', "broker.emqx.io"), Broker('C', "mqtt.eclipseprojects.io"))
    /** Adashtiradigan 0, O, 1, I, L harflari yo'q. */
    private const val ALPHA = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    private val rnd = SecureRandom()
    fun make(b: Broker): String { val s = StringBuilder().append(b.letter); repeat(7) { s.append(ALPHA[rnd.nextInt(ALPHA.length)]) }; return s.insert(4, '-').toString() }
    /** Foydalanuvchi yozgan yoki havoladan olingan kodni tekshiradi: noto'g'ri bo'lsa null. */
    fun clean(raw: String): String? {
        val t = raw.trim().substringAfterLast("/j/").uppercase().replace('O', '0').filter { it.isLetterOrDigit() }
        if (t.length != 8 || t.any { it !in ALPHA } || brokers.none { it.letter == t[0] }) return null
        return t.substring(0, 4) + "-" + t.substring(4)
    }
    fun broker(code: String) = brokers.first { it.letter == code[0] }
    fun topic(code: String) = "m1v4/" + hex(sha("m1-topic:$code")).take(24)
    fun key(code: String) = SecretKeySpec(sha("m1-key:$code"), "AES")
    fun link(code: String) = "m1oyin://j/${code.replace("-", "")}"
    internal fun sha(s: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    fun id(n: Int = 10): String { val s = StringBuilder(); repeat(n) { s.append(ALPHA[rnd.nextInt(ALPHA.length)]) }; return s.toString().lowercase() }

    /** AES-GCM: har xabarga yangi 12 baytli tasodifiy nonce; buzilgan yoki begona xabar ochilmaydi. */
    fun seal(key: SecretKeySpec, text: String): ByteArray {
        val iv = ByteArray(12).also(rnd::nextBytes); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + c.doFinal(text.toByteArray())
    }
    fun open(key: SecretKeySpec, b: ByteArray): String? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, b, 0, 12)); String(c.doFinal(b, 12, b.size - 12))
    }.getOrNull()
}

/**
 * Kutubxonasiz MQTT 3.1.1 mijozi: faqat kerakli qismi (ulanish, obuna, QoS 1 yuborish, ping).
 * Avval TLS (8883), bo'lmasa oddiy port: xabarlarning o'zi baribir shifrlangan.
 */
class Mqtt private constructor(private val sock: Socket, private val onMessage: (String, ByteArray) -> Unit, private val onDrop: () -> Unit) {
    private val out: OutputStream = sock.getOutputStream(); private val inp = DataInputStream(sock.getInputStream().buffered(16 * 1024))
    @Volatile var alive = true; private set
    private var ids = 1
    @Volatile private var lastOut = System.currentTimeMillis()

    private fun start() {
        Thread({ try { while (alive) read() } catch (_: Throwable) { } finally { drop() } }, "M1-Mqtt").apply { isDaemon = true; start() }
        Thread({ while (alive) { Thread.sleep(2000); if (System.currentTimeMillis() - lastOut > 20_000) runCatching { write(0xC0, ByteArray(0)) }.onFailure { drop() } } }, "M1-Mqtt-ping").apply { isDaemon = true; start() }
    }
    private fun read() {
        val h = inp.readUnsignedByte(); val len = varLen(); val b = ByteArray(len); inp.readFully(b)
        when (h shr 4) {
            3 -> { val qos = (h shr 1) and 3; val tl = ((b[0].toInt() and 255) shl 8) or (b[1].toInt() and 255); val topic = String(b, 2, tl); var at = 2 + tl
                if (qos > 0) { val id = b.copyOfRange(at, at + 2); at += 2; write(0x40, id) }
                onMessage(topic, b.copyOfRange(at, b.size)) }
        }
    }
    private fun varLen(): Int { var m = 1; var v = 0; while (true) { val d = inp.readUnsignedByte(); v += (d and 127) * m; if (d and 128 == 0) return v; m *= 128; if (m > 128 * 128 * 128) throw IOException("uzunlik") } }
    @Synchronized private fun write(head: Int, body: ByteArray) {
        val l = ArrayList<Byte>(); var n = body.size; do { var d = n % 128; n /= 128; if (n > 0) d = d or 128; l += d.toByte() } while (n > 0)
        out.write(byteArrayOf(head.toByte()) + l.toByteArray() + body); out.flush(); lastOut = System.currentTimeMillis()
    }
    fun subscribe(topic: String) { val id = next(); write(0x82, id + str(topic) + byteArrayOf(1)) }
    /** QoS 1: pochta yetkazganini tasdiqlaydi; takror kelgan xabarni tartib raqami bo'yicha o'zimiz tashlaymiz. */
    fun publish(topic: String, data: ByteArray): Boolean = runCatching { write(0x32, str(topic) + next() + data) }.onFailure { drop() }.isSuccess
    fun close() { if (!alive) return; runCatching { write(0xE0, ByteArray(0)) }; drop() }
    private fun drop() { if (!alive) return; alive = false; runCatching { sock.close() }; onDrop() }
    @Synchronized private fun next(): ByteArray { ids = if (ids >= 65535) 1 else ids + 1; return byteArrayOf((ids shr 8).toByte(), ids.toByte()) }

    companion object {
        private fun str(s: String): ByteArray { val b = s.toByteArray(); return byteArrayOf((b.size shr 8).toByte(), b.size.toByte()) + b }
        /** Pochtaga ulanadi: avval shifrlangan port, keyin oddiy. Ikkalasi ham bo'lmasa — xato. */
        fun dial(b: Invite.Broker, clientId: String, onMessage: (String, ByteArray) -> Unit, onDrop: () -> Unit): Mqtt {
            var last: Throwable? = null
            for (tls in listOf(true, false)) {
                val port = if (tls) b.tlsPort else b.plainPort; if (port <= 0) continue
                try {
                    var s = Socket(); s.connect(InetSocketAddress(b.host, port), 8000); s.tcpNoDelay = true
                    if (tls) { s = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(s, b.host, port, true); (s as SSLSocket).let { it.sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }; it.startHandshake() } }
                    s.soTimeout = 9000
                    val m = Mqtt(s, onMessage, onDrop)
                    m.write(0x10, str("MQTT") + byteArrayOf(4, 2, 0, 60) + str(clientId))
                    val h = m.inp.readUnsignedByte(); val len = m.varLen(); val ack = ByteArray(len); m.inp.readFully(ack)
                    if (h shr 4 != 2 || len < 2 || ack[1].toInt() != 0) { s.close(); throw IOException("pochta rad etdi") }
                    s.soTimeout = 0; m.start(); return m
                } catch (e: Throwable) { last = e }
            }
            throw IOException("${b.host} bilan aloqa yo‘q", last)
        }
    }
}

/**
 * Internet orqali xona ochish, o'z serverimizsiz: xonalarning o'zi shu telefonda ([server]) ishlaydi,
 * mehmonlar xabari esa ochiq MQTT pochtasi orqali shifrlangan holda keladi va ketadi.
 */
class RelayHost(private val server: Server, private val log: (String) -> Unit = {}) {
    private class Peer(val gate: Server.Gate) { var seq = 0L; var outSeq = 0L; @Volatile var seen = System.currentTimeMillis() }
    private val peers = ConcurrentHashMap<String, Peer>()
    @Volatile var code: String? = null; private set
    @Volatile var online = false; private set
    @Volatile private var run = true; @Volatile private var mqtt: Mqtt? = null
    private val me = "h" + Invite.id()
    val guests get() = peers.size

    /** Ochiq pochtalardan birinchi ishlaganini tanlaydi; [ready] kod bilan (yoki hech biri ishlamasa null bilan) chaqiriladi. */
    fun open(ready: (String?) -> Unit): RelayHost {
        Thread({
            var b: Invite.Broker? = null
            for (x in Invite.brokers) { if (connect(x, Invite.make(x))) { b = x; break } }
            ready(code); if (b == null) return@Thread
            var wait = 1000L
            while (run) {
                Thread.sleep(2000); val now = System.currentTimeMillis()
                for ((k, p) in peers) if (now - p.seen > 20_000) { peers.remove(k); p.gate.gone() }
                if (mqtt?.alive != true && run) { online = false; if (connect(b, code!!)) wait = 1000 else { Thread.sleep(wait); wait = minOf(15_000, wait * 2) } }
            }
        }, "M1-RelayHost").apply { isDaemon = true; start() }
        return this
    }
    private fun connect(b: Invite.Broker, c: String): Boolean = runCatching {
        val key = Invite.key(c); val t = Invite.topic(c)
        val m = Mqtt.dial(b, me, { _, d -> take(c, key, t, d) }, { online = false })
        m.subscribe("$t/h"); mqtt = m; code = c; online = true; true
    }.onFailure { log("relay: ${it.message}") }.getOrDefault(false)

    private fun take(c: String, key: SecretKeySpec, t: String, d: ByteArray) {
        val s = Invite.open(key, d) ?: return; val f = s.split('\t', limit = 3); if (f.size < 3) return
        val sess = f[0].take(16); val seq = f[1].toLongOrNull() ?: return
        val p = peers.getOrPut(sess) { if (peers.size >= 32) return; Peer(server.Gate({ text -> send(sess, key, t, text) }, { peers.remove(sess)?.gate?.gone() })) }
        if (seq == 1L && p.seq > 1) p.seq = 0
        if (seq <= p.seq) return
        p.seq = seq; p.seen = System.currentTimeMillis(); p.gate.text(f[2])
    }
    private fun send(sess: String, key: SecretKeySpec, t: String, text: String) { val p = peers[sess] ?: return; val n = synchronized(p) { ++p.outSeq }; mqtt?.publish("$t/c/$sess", Invite.seal(key, "$n\t$text")) }
    fun close() { run = false; online = false; mqtt?.close(); for (p in peers.values) p.gate.gone(); peers.clear() }
}

/** Mehmon tomoni: koddagi pochtaga ulanadi va xonaga oddiy server o'yinchisidek kiradi. */
class RelayClient(private val code: String, private val name: () -> String, private val face: () -> Int, private val onText: (String) -> Unit, private val onState: (Client.State) -> Unit) : Pipe {
    private val key = Invite.key(code); private val topic = Invite.topic(code); private val sess = Invite.id(12)
    @Volatile private var run = true; @Volatile private var mqtt: Mqtt? = null
    @Volatile var session = "new"; private set
    @Volatile override var pingMs = -1; private set
    @Volatile private var seq = 0L; private var inSeq = 0L; @Volatile private var heard = 0L; @Volatile private var pingAt = 0L; @Volatile private var welcomed = false

    override fun open(): RelayClient {
        Thread({
            var wait = 800L
            while (run) {
                onState(Client.State.CONNECTING)
                val m = runCatching { Mqtt.dial(Invite.broker(code), "g" + sess, { _, d -> take(d) }, {}) }.getOrNull()
                if (m != null) {
                    mqtt = m; m.subscribe("$topic/c/$sess"); welcomed = false; heard = System.currentTimeMillis(); hello(); wait = 800
                    while (run && m.alive) {
                        Thread.sleep(500); val now = System.currentTimeMillis()
                        if (welcomed && now - pingAt > 4000) { pingAt = now; send("ping", now) }
                        // Uy egasidan 12 soniya javob bo'lmasa: qayta salomlashamiz (o'rnimiz 30 soniya saqlanadi).
                        if (now - heard > 12_000) { if (welcomed) { welcomed = false; onState(Client.State.RETRY) }; heard = now; hello() }
                    }
                    m.close()
                }
                if (!run) break
                onState(Client.State.RETRY); Thread.sleep(wait); wait = minOf(8000, wait * 2)
            }
        }, "M1-Relay").apply { isDaemon = true; start() }
        return this
    }
    private fun hello() = send("hello", Server.VERSION, name(), face(), session)
    private fun take(d: ByteArray) {
        val s = Invite.open(key, d) ?: return; val f = s.split('\t', limit = 2); if (f.size < 2) return
        val n = f[0].toLongOrNull() ?: return
        synchronized(this) { if (n == 1L) inSeq = 0; if (n <= inSeq) return; inSeq = n }
        heard = System.currentTimeMillis(); val t = f[1]
        if (t.startsWith("welcome\t")) { session = Wire.split(t)[2]; welcomed = true; onState(Client.State.ONLINE) }
        if (t.startsWith("pong\t")) pingMs = (System.currentTimeMillis() - pingAt).toInt().coerceAtLeast(0)
        onText(t)
    }
    override fun send(vararg f: Any) { val n = synchronized(this) { ++seq }; mqtt?.publish("$topic/h", Invite.seal(key, "$sess\t$n\t${Wire.pack(*f)}")) }
    override fun close() { run = false; mqtt?.close(); onState(Client.State.CLOSED) }
}

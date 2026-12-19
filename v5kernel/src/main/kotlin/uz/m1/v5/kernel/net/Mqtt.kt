package uz.m1.v5.kernel.net

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocketFactory

/**
 * MQTT 3.1.1 kodeki (faqat bizga kerakli qismi: QoS 0, retained, last will).
 * Bepul ochiq "pochta" serverlari (broker) orqali uzoqdagi o'yinchilar akkauntsiz, kalitsiz ulanadi (R-305).
 */
object MqttCodec {
    const val CONNECT = 1; const val CONNACK = 2; const val PUBLISH = 3; const val SUBSCRIBE = 8
    const val SUBACK = 9; const val UNSUBSCRIBE = 10; const val PINGREQ = 12; const val PINGRESP = 13; const val DISCONNECT = 14

    class Packet(val type: Int, val flags: Int, val body: ByteArray)
    class Publish(val topic: String, val payload: ByteArray, val retain: Boolean)

    private fun ByteArrayOutputStream.u16(v: Int) { write(v shr 8 and 255); write(v and 255) }
    private fun ByteArrayOutputStream.str(s: String) { val b = s.toByteArray(); u16(b.size); write(b) }
    private fun ByteArrayOutputStream.bin(b: ByteArray) { u16(b.size); write(b) }

    fun remainingLength(n: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var x = n
        do {
            var d = x % 128; x /= 128
            if (x > 0) d = d or 0x80
            out.write(d)
        } while (x > 0)
        return out.toByteArray()
    }

    private fun packet(type: Int, flags: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(type shl 4 or flags)
        out.write(remainingLength(body.size))
        out.write(body)
        return out.toByteArray()
    }

    fun connect(clientId: String, keepAliveSec: Int, willTopic: String? = null, willPayload: ByteArray? = null, willRetain: Boolean = false): ByteArray {
        val b = ByteArrayOutputStream()
        b.str("MQTT"); b.write(4)
        var flags = 0x02 // toza seans
        if (willTopic != null) flags = flags or 0x04 or (if (willRetain) 0x20 else 0)
        b.write(flags); b.u16(keepAliveSec)
        b.str(clientId)
        if (willTopic != null) { b.str(willTopic); b.bin(willPayload ?: ByteArray(0)) }
        return packet(CONNECT, 0, b.toByteArray())
    }

    fun publish(topic: String, payload: ByteArray, retain: Boolean = false): ByteArray {
        val b = ByteArrayOutputStream()
        b.str(topic); b.write(payload)
        return packet(PUBLISH, if (retain) 1 else 0, b.toByteArray())
    }

    fun subscribe(packetId: Int, topics: List<String>): ByteArray {
        val b = ByteArrayOutputStream()
        b.u16(packetId)
        for (t in topics) { b.str(t); b.write(0) }
        return packet(SUBSCRIBE, 0x02, b.toByteArray())
    }

    fun unsubscribe(packetId: Int, topics: List<String>): ByteArray {
        val b = ByteArrayOutputStream()
        b.u16(packetId)
        for (t in topics) b.str(t)
        return packet(UNSUBSCRIBE, 0x02, b.toByteArray())
    }

    val PING: ByteArray = byteArrayOf(0xC0.toByte(), 0)
    val BYE: ByteArray = byteArrayOf(0xE0.toByte(), 0)

    /** Oqimdan bitta paketni o'qiydi (bloklanadi). */
    fun read(input: InputStream, maxSize: Int = 256 * 1024): Packet {
        val d = DataInputStream(input)
        val h = d.read()
        if (h < 0) throw EOFException()
        var mult = 1; var len = 0
        while (true) {
            val b = d.read(); if (b < 0) throw EOFException()
            len += (b and 127) * mult
            if (b and 128 == 0) break
            mult *= 128
            if (mult > 128 * 128 * 128) throw IllegalStateException("noto'g'ri uzunlik")
        }
        if (len > maxSize) throw IllegalStateException("paket juda katta")
        val body = ByteArray(len)
        d.readFully(body)
        return Packet(h ushr 4, h and 15, body)
    }

    fun parsePublish(p: Packet): Publish {
        val tl = (p.body[0].toInt() and 255 shl 8) or (p.body[1].toInt() and 255)
        val topic = String(p.body, 2, tl)
        val qos = p.flags shr 1 and 3
        val start = 2 + tl + if (qos > 0) 2 else 0
        return Publish(topic, p.body.copyOfRange(start, p.body.size), p.flags and 1 == 1)
    }

    /** MQTT mavzu filtri (+ va #) mosligi. */
    fun matches(filter: String, topic: String): Boolean {
        val f = filter.split('/'); val t = topic.split('/')
        for (i in f.indices) {
            if (f[i] == "#") return true
            if (i >= t.size) return false
            if (f[i] != "+" && f[i] != t[i]) return false
        }
        return f.size == t.size
    }
}

/** Ulanish manzili: bir nechta bepul broker, biri ishlamasa keyingisi. */
data class Broker(val host: String, val port: Int, val tls: Boolean) {
    override fun toString() = "$host:$port"

    companion object {
        val PUBLIC = listOf(
            Broker("broker.hivemq.com", 8883, true),
            Broker("broker.emqx.io", 8883, true),
            Broker("test.mosquitto.org", 8883, true),
        )
        fun parse(s: String): Broker? {
            val t = s.trim().removePrefix("mqtts://").removePrefix("ssl://")
            val host = t.substringBefore(':').ifBlank { return null }
            val port = t.substringAfter(':', "8883").toIntOrNull() ?: return null
            return Broker(host, port, port != 1883)
        }
    }
}

/**
 * Oddiy, chidamli MQTT mijoz: o'z oqimida o'qiydi, uzilsa qayta ulanadi (1→2→4→…→30 s),
 * obunalarni qayta tiklaydi, keep-alive yuboradi. Hamma callback'lar o'qish oqimida.
 */
class MqttClient(
    private val clientId: String,
    private val brokers: () -> List<Broker>,
    private val will: Pair<String, ByteArray>? = null,
    private val keepAliveSec: Int = 30,
    private val connector: (Broker) -> Socket = ::defaultSocket,
) {
    interface Listener {
        fun onConnected(broker: Broker)
        fun onDisconnected(reason: String)
        fun onMessage(topic: String, payload: ByteArray, retained: Boolean)
    }

    @Volatile var listener: Listener? = null
    @Volatile var connected = false; private set
    @Volatile var broker: Broker? = null; private set
    private val subs = LinkedHashSet<String>()
    private var out: OutputStream? = null
    private var socket: Socket? = null
    @Volatile private var running = false
    private var thread: Thread? = null
    private var pid = 1
    private val lock = Any()

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "m1-mqtt").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        runCatching { send(MqttCodec.BYE) }
        runCatching { socket?.close() }
        thread?.interrupt()
    }

    fun subscribe(topic: String) {
        synchronized(lock) { if (!subs.add(topic)) return }
        if (connected) runCatching { send(MqttCodec.subscribe(nextId(), listOf(topic))) }
    }

    fun unsubscribe(topic: String) {
        synchronized(lock) { if (!subs.remove(topic)) return }
        if (connected) runCatching { send(MqttCodec.unsubscribe(nextId(), listOf(topic))) }
    }

    /** @return yuborildi (ulanish bo'lmasa false — xabar yo'qoladi, o'yin buni o'zi takrorlaydi). */
    fun publish(topic: String, payload: ByteArray, retain: Boolean = false): Boolean =
        connected && runCatching { send(MqttCodec.publish(topic, payload, retain)) }.isSuccess

    private fun nextId(): Int = synchronized(lock) { pid = pid % 65000 + 1; pid }

    private fun send(b: ByteArray) {
        val o = out ?: throw IllegalStateException("ulanmagan")
        synchronized(o) { o.write(b); o.flush() }
    }

    private fun loop() {
        var backoff = 1000L
        var index = 0
        while (running) {
            val list = brokers()
            val b = list[index % list.size]
            try {
                val s = connector(b)
                socket = s
                s.soTimeout = keepAliveSec * 1000 * 3 / 2
                out = s.getOutputStream()
                val input = s.getInputStream().buffered()
                send(MqttCodec.connect(clientId, keepAliveSec, will?.first, will?.second, willRetain = true))
                val ack = MqttCodec.read(input)
                if (ack.type != MqttCodec.CONNACK || ack.body.size < 2 || ack.body[1].toInt() != 0) throw IllegalStateException("rad etildi")
                connected = true; broker = b; backoff = 1000L
                val topics = synchronized(lock) { subs.toList() }
                if (topics.isNotEmpty()) send(MqttCodec.subscribe(nextId(), topics))
                listener?.onConnected(b)
                val pinger = Thread({
                    try { while (connected) { Thread.sleep(keepAliveSec * 500L); send(MqttCodec.PING) } } catch (_: Exception) {}
                }, "m1-mqtt-ping").apply { isDaemon = true; start() }
                while (running) {
                    val p = MqttCodec.read(input)
                    if (p.type == MqttCodec.PUBLISH) {
                        val m = MqttCodec.parsePublish(p)
                        runCatching { listener?.onMessage(m.topic, m.payload, m.retain) }
                    }
                }
                pinger.interrupt()
            } catch (e: Exception) {
                val was = connected
                connected = false
                runCatching { socket?.close() }
                if (was) listener?.onDisconnected(e.message ?: "uzildi")
                if (!running) break
                index++ // keyingi broker
                try { Thread.sleep(backoff) } catch (_: InterruptedException) {}
                backoff = minOf(backoff * 2, 30_000L)
            }
        }
        connected = false
    }

    companion object {
        fun defaultSocket(b: Broker): Socket {
            val s = if (b.tls) SSLSocketFactory.getDefault().createSocket() else Socket()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(b.host, b.port), 8000)
            if (s is javax.net.ssl.SSLSocket) s.startHandshake()
            return s
        }
    }
}

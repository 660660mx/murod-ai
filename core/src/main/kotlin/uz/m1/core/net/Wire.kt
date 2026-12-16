package uz.m1.core.net

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64

/** Xabar: buyruq va maydonlar, tab bilan ajratilgan. Sodda va telefonda ham, serverda ham tez. */
object Wire {
    fun pack(vararg f: Any): String = f.joinToString("\t") { it.toString().replace('\t', ' ').replace('\n', ' ').replace('\r', ' ') }
    fun split(s: String): List<String> = s.split('\t')

    const val PORT = 47810
    const val MAX = 64 * 1024

    fun accept(key: String): String = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key.trim() + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()))

    /** WebSocket kadri. Mijozdan serverga ketadigani niqoblanadi (RFC 6455). */
    fun frame(op: Int, data: ByteArray, mask: ByteArray? = null): ByteArray {
        val n = data.size; val head = if (n < 126) 2 else if (n < 65536) 4 else 10
        val out = ByteArray(head + (if (mask != null) 4 else 0) + n); val m = if (mask != null) 0x80 else 0
        out[0] = (0x80 or op).toByte()
        when (head) { 2 -> out[1] = (m or n).toByte(); 4 -> { out[1] = (m or 126).toByte(); out[2] = (n shr 8).toByte(); out[3] = n.toByte() }
            else -> { out[1] = (m or 127).toByte(); for (k in 0..7) out[2 + k] = (n.toLong() shr (56 - 8 * k)).toByte() } }
        var at = head
        if (mask != null) { mask.copyInto(out, at); at += 4; for (i in 0 until n) out[at + i] = (data[i].toInt() xor mask[i and 3].toInt()).toByte() } else data.copyInto(out, at)
        return out
    }
    const val TEXT = 1; const val CLOSE = 8; const val PING = 9; const val PONG = 10
}

/** Kelgan baytlardan to'liq WebSocket xabarlarini yig'adi. */
class Frames(private val onText: (String) -> Unit, private val onControl: (Int, ByteArray) -> Unit) {
    private var buf = ByteArray(4096); private var len = 0; private val parts = ByteArrayOutputStream()
    fun feed(b: ByteArray, from: Int, count: Int) {
        if (len + count > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, len + count)); System.arraycopy(b, from, buf, len, count); len += count
        var at = 0
        while (true) {
            if (len - at < 2) break
            val fin = buf[at].toInt() and 0x80 != 0; val op = buf[at].toInt() and 15; val masked = buf[at + 1].toInt() and 0x80 != 0; var n = (buf[at + 1].toInt() and 127).toLong(); var h = 2
            if (n == 126L) { if (len - at < 4) break; n = ((buf[at + 2].toInt() and 255) shl 8 or (buf[at + 3].toInt() and 255)).toLong(); h = 4 }
            else if (n == 127L) { if (len - at < 10) break; n = 0; for (k in 0..7) n = n shl 8 or (buf[at + 2 + k].toLong() and 255); h = 10 }
            if (n < 0 || n > Wire.MAX) throw IllegalStateException("xabar juda katta")
            val mask = if (masked) h else -1; if (masked) h += 4
            if (len - at < h + n) break
            val d = ByteArray(n.toInt()) { i -> val v = buf[at + h + i]; if (mask >= 0) (v.toInt() xor buf[at + mask + (i and 3)].toInt()).toByte() else v }
            at += h + n.toInt()
            if (op >= 8) onControl(op, d) else { if (parts.size() + d.size > Wire.MAX) throw IllegalStateException("xabar juda katta"); parts.write(d); if (fin) { val s = parts.toString("UTF-8"); parts.reset(); onText(s) } }
        }
        if (at > 0) { System.arraycopy(buf, at, buf, 0, len - at); len -= at }
    }
}

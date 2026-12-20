package uz.m1.v5.kernel.net

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Ilova xabari: tur, yuboruvchi va maydonlar. Matn ko'rinishi sodda va tez:
 * "tur\nkimdan\nkalit=qiymat\n…", maxsus belgilar %-kodlanadi.
 */
data class Msg(val type: String, val from: String, val fields: Map<String, String> = emptyMap()) {
    operator fun get(k: String) = fields[k]

    fun encode(): ByteArray = buildString {
        append(esc(type)).append('\n').append(esc(from))
        for ((k, v) in fields) append('\n').append(esc(k)).append('=').append(esc(v))
    }.toByteArray()

    companion object {
        private fun esc(s: String) = s.replace("%", "%25").replace("\n", "%0A").replace("=", "%3D")
        private fun unesc(s: String) = s.replace("%3D", "=").replace("%0A", "\n").replace("%25", "%")

        fun decode(b: ByteArray): Msg? = runCatching {
            val lines = String(b).split('\n')
            if (lines.size < 2) return null
            val f = LinkedHashMap<String, String>()
            for (l in lines.drop(2)) {
                val i = l.indexOf('=')
                if (i > 0) f[unesc(l.substring(0, i))] = unesc(l.substring(i + 1))
            }
            Msg(unesc(lines[0]), unesc(lines[1]), f)
        }.getOrNull()
    }
}

/**
 * Xabarlarni shifrlash (AES-GCM). Ochiq brokerdan o'tadi, shuning uchun mazmunni faqat
 * xona kodini (yoki do'st identifikatorini) biladiganlar o'qiydi va o'zgartira olmaydi.
 */
class SealedBox(secret: String) {
    private val key = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest("m1v5:$secret".toByteArray()), "AES")
    private val rnd = SecureRandom()

    fun seal(plain: ByteArray): ByteArray {
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + c.doFinal(plain)
    }

    fun open(box: ByteArray): ByteArray? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, box, 0, 12))
        c.doFinal(box, 12, box.size - 12)
    }.getOrNull()
}

/** Mavzular (topic) va kodlar. */
object Topics {
    const val ROOT = "m1v5"
    fun presence(id: String) = "$ROOT/p/$id"
    fun inbox(id: String) = "$ROOT/u/${hash(id)}"
    fun room(code: String) = "$ROOT/r/${hash(code)}"
    fun stats(id: String) = "$ROOT/s/$id"
    fun matchmaking(game: String) = "$ROOT/mm/$game"
    /** Ko'p kishilik o'yinlarning ochiq xonalari e'loni. */
    fun openRooms(game: String) = "$ROOT/mo/$game"

    /** Mavzu nomidan kod yoki identifikatorni bilib bo'lmasin. */
    fun hash(s: String): String = MessageDigest.getInstance("SHA-256").digest("t:$s".toByteArray())
        .take(9).joinToString("") { "%02x".format(it) }

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val rnd = SecureRandom()

    /** Adashtiradigan belgilarsiz kod (0/O, 1/I yo'q). */
    fun code(len: Int = 6) = String(CharArray(len) { ALPHABET[rnd.nextInt(ALPHABET.length)] })
    fun userId() = code(10).lowercase()

    fun normalizeCode(s: String) = s.uppercase().filter { it in ALPHABET }
}

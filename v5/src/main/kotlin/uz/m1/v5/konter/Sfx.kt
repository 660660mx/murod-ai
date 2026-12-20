package uz.m1.v5.konter

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * O'yin ovozlari: fayl yo'q — birinchi ishga tushishda sintez qilinadi (shovqin, rezonans, tebranish).
 * SoundPool orqali kechikishsiz va bir vaqtda bir nechta ovoz.
 */
class Sfx(ctx: Context) {
    enum class S { PISTOL, RIFLE, SNIPER, SMG, BOOM, BIG_BOOM, BEEP, HIT, HEAD, RELOAD, HURT, CLICK, PLANT, KICK, WHISTLE, CHEER, POST, PING, PONG, NET }

    private val pool = SoundPool.Builder().setMaxStreams(12)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = HashMap<S, Int>()
    private val rate = 22050

    init {
        val dir = File(ctx.cacheDir, "sfx1").apply { mkdirs() }
        for (s in S.entries) {
            val f = File(dir, "${s.name.lowercase()}.wav")
            if (!f.exists()) write(f, synth(s))
            ids[s] = pool.load(f.path, 1)
        }
    }

    /** [pan] −1 (chap) … 1 (o'ng), [vol] 0..1. */
    fun play(s: S, vol: Float = 1f, pan: Float = 0f, pitch: Float = 1f) {
        val id = ids[s] ?: return
        val v = vol.coerceIn(0f, 1f)
        val l = v * (1f - pan.coerceIn(-1f, 1f)).coerceAtMost(1f)
        val r = v * (1f + pan.coerceIn(-1f, 1f)).coerceAtMost(1f)
        pool.play(id, l, r, 1, 0, pitch.coerceIn(0.5f, 2f))
    }

    fun release() = pool.release()

    private fun synth(s: S): ShortArray {
        val rnd = Random(s.ordinal)
        fun buf(sec: Float) = FloatArray((sec * rate).toInt())
        fun noiseShot(len: Float, decay: Float, body: Float, bodyHz: Float, lp: Float): FloatArray {
            val b = buf(len); var y = 0f
            for (i in b.indices) {
                val t = i.toFloat() / rate
                y += (rnd.nextFloat() * 2 - 1 - y) * lp
                b[i] = y * exp(-t * decay) + body * sin(2 * PI * bodyHz * t).toFloat() * exp(-t * decay * 1.6f)
            }
            return b
        }
        val out: FloatArray = when (s) {
            S.PISTOL -> noiseShot(0.25f, 28f, 0.5f, 140f, 0.55f)
            S.SMG -> noiseShot(0.18f, 36f, 0.4f, 170f, 0.6f)
            S.RIFLE -> noiseShot(0.32f, 20f, 0.7f, 95f, 0.45f)
            S.SNIPER -> noiseShot(0.7f, 9f, 0.9f, 70f, 0.35f)
            S.BOOM -> noiseShot(1.0f, 4.5f, 0.8f, 45f, 0.12f)
            S.BIG_BOOM -> noiseShot(1.8f, 2.6f, 1f, 35f, 0.08f)
            S.BEEP -> buf(0.09f).also { b -> for (i in b.indices) b[i] = 0.5f * sin(2 * PI * 2100 * i / rate).toFloat() }
            S.HIT -> buf(0.06f).also { b -> for (i in b.indices) b[i] = 0.6f * sin(2 * PI * 1500 * i / rate).toFloat() * exp(-i / (rate * 0.015f)) }
            S.HEAD -> buf(0.12f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.7f * sin(2 * PI * (2600 - 9000 * t) * t).toFloat() * exp(-t * 30) } }
            S.RELOAD -> buf(0.35f).also { b -> for (k in 0..2) { val st = (k * 0.12f * rate).toInt(); for (i in 0 until 500) if (st + i < b.size) b[st + i] += (rnd.nextFloat() * 2 - 1) * exp(-i / 80f) * 0.7f } }
            S.HURT -> buf(0.22f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.6f * sin(2 * PI * 110 * t).toFloat() * exp(-t * 14) + (rnd.nextFloat() - 0.5f) * 0.3f * exp(-t * 25) } }
            S.CLICK -> buf(0.03f).also { b -> for (i in b.indices) b[i] = (rnd.nextFloat() * 2 - 1) * exp(-i / 60f) * 0.6f }
            S.PLANT -> buf(0.5f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.4f * sin(2 * PI * (600 + 900 * t) * t).toFloat() } }
            S.KICK -> buf(0.16f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.9f * sin(2 * PI * (150 - 300 * t) * t).toFloat() * exp(-t * 32) + (rnd.nextFloat() * 2 - 1) * 0.5f * exp(-t * 180) } }
            S.WHISTLE -> buf(0.7f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; val env = minOf(1f, t * 30) * minOf(1f, (0.7f - t) * 12); b[i] = 0.6f * env * sin(2 * PI * 2900 * t + 6 * sin(2 * PI * 28 * t)).toFloat() + (rnd.nextFloat() - 0.5f) * 0.08f * env } }
            S.CHEER -> buf(2.2f).also { b -> var y = 0f; var y2 = 0f; for (i in b.indices) { val t = i.toFloat() / rate; y += (rnd.nextFloat() * 2 - 1 - y) * 0.25f; y2 += (y - y2) * 0.5f; val env = minOf(1f, t * 2.5f) * minOf(1f, (2.2f - t) * 1.2f); b[i] = (y - y2 * 0.6f) * env * (0.8f + 0.2f * sin(2 * PI * 3 * t).toFloat()) } }
            // Tennis: raketka "tik" (rezina + yog'och), stol "tak" (bo'sh quti), to'r — yumshoq.
            S.PING -> buf(0.09f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.8f * sin(2 * PI * 1250 * t).toFloat() * exp(-t * 70) + 0.35f * sin(2 * PI * 2750 * t).toFloat() * exp(-t * 120) + (rnd.nextFloat() * 2 - 1) * 0.6f * exp(-t * 700) } }
            S.PONG -> buf(0.11f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = 0.8f * sin(2 * PI * 960 * t).toFloat() * exp(-t * 55) + 0.35f * sin(2 * PI * 480 * t).toFloat() * exp(-t * 38) + (rnd.nextFloat() * 2 - 1) * 0.4f * exp(-t * 900) } }
            S.NET -> buf(0.12f).also { b -> var y = 0f; for (i in b.indices) { val t = i.toFloat() / rate; y += (rnd.nextFloat() * 2 - 1 - y) * 0.15f; b[i] = y * exp(-t * 40) + 0.3f * sin(2 * PI * 210 * t).toFloat() * exp(-t * 45) } }
            S.POST -> buf(0.6f).also { b -> for (i in b.indices) { val t = i.toFloat() / rate; b[i] = (0.5f * sin(2 * PI * 920 * t).toFloat() + 0.3f * sin(2 * PI * 1390 * t).toFloat() + 0.2f * sin(2 * PI * 2210 * t).toFloat()) * exp(-t * 7) } }
        }
        var peak = 1e-6f
        for (v in out) peak = maxOf(peak, kotlin.math.abs(v))
        return ShortArray(out.size) { (out[it] / peak * 0.9f * 32767).toInt().toShort() }
    }

    private fun write(f: File, pcm: ShortArray) {
        val data = pcm.size * 2
        val bb = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        bb.put("data".toByteArray()).putInt(data)
        for (v in pcm) bb.putShort(v)
        FileOutputStream(f).use { it.write(bb.array()) }
    }
}

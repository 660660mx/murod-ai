package uz.m1.browser

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import uz.m1.core.games.Sound
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Hamma tovush hisoblab yasaladi: fayl kerak emas, kechikish kam. */
class Sounds {
    private val maker = Executors.newSingleThreadExecutor()
    private val ready = HashMap<String, ShortArray>()
    private val voices = ArrayDeque<AudioTrack>()
    private var motor: AudioTrack? = null
    private var closed = false
    var on = true

    /** [pan] — -1 chap, 1 o'ng: tovush narsa turgan tomondan eshitiladi. */
    fun play(s: Sound, pan: Float = 0f, volume: Float = .7f) = emit(s.name, pan, volume) { make(s) }
    fun note(midi: Int, volume: Float = .8f) = emit("n$midi", ((midi - 72) / 18f).coerceIn(-.6f, .6f), volume) { piano(midi) }

    private fun emit(key: String, pan: Float, volume: Float, build: () -> ShortArray) {
        if (!on || closed) return
        maker.execute {
            if (closed) return@execute
            val data = ready.getOrPut(key, build)
            runCatching {
                while (voices.size >= 12) voices.removeFirst().let { it.release() }
                val t = track(data.size, AudioTrack.MODE_STATIC)
                t.write(data, 0, data.size)
                @Suppress("DEPRECATION") t.setStereoVolume(volume * (1 - pan.coerceIn(0f, 1f)), volume * (1 + pan.coerceIn(-1f, 0f)))
                t.play(); voices.addLast(t)
            }
        }
    }

    /** Dvigatel: bitta uzluksiz to'lqin, balandligi aylanishga qarab o'zgaradi. */
    fun engine(level: Float?) {
        maker.execute {
            if (level == null || !on || closed) { motor?.release(); motor = null; return@execute }
            val m = motor ?: runCatching {
                val n = RATE / 2; val d = ShortArray(n) { i -> val t = i / RATE.toFloat(); var v = 0f; for (h in 1..7) v += sin(2 * PI.toFloat() * 60 * h * t + h) / h * if (h % 2 == 0) 1f else .6f; (v * 5200).toInt().toShort() }
                track(n, AudioTrack.MODE_STATIC).also { it.write(d, 0, n); it.setLoopPoints(0, n, -1); it.play() }
            }.getOrNull()?.also { motor = it } ?: return@execute
            runCatching { m.playbackRate = (RATE * (.55f + level * 1.5f)).toInt(); m.setVolume(.10f + level * .16f) }
        }
    }

    fun close() { closed = true; maker.execute { voices.forEach { it.release() }; voices.clear(); motor?.release(); motor = null }; maker.shutdown() }

    private fun track(samples: Int, mode: Int) = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(samples * 2).setTransferMode(mode).build()

    private fun wave(sec: Float, f: (Float) -> Float) = ShortArray((sec * RATE).toInt()) { i -> val t = i / RATE.toFloat(); val edge = minOf(1f, t * 900, (sec - t) * 300); (f(t) * edge * 15000).toInt().coerceIn(-32000, 32000).toShort() }
    private fun s(hz: Float, t: Float) = sin(2 * PI.toFloat() * hz * t)
    private val rnd = Random(5)
    private fun noise() = rnd.nextFloat() * 2 - 1

    private fun make(x: Sound): ShortArray { var low = 0f; return when (x) {
        Sound.CLICK -> wave(.05f) { s(1500f, it) * exp(-it * 130) * .5f }
        Sound.WOOD -> wave(.16f) { (s(310f, it) + .6f * s(742f, it)) * exp(-it * 42) + noise() * exp(-it * 300) * .5f }
        Sound.STONE -> wave(.11f) { (s(2100f, it) + .7f * s(3370f, it)) * exp(-it * 70) * .6f + noise() * exp(-it * 420) * .5f }
        Sound.BALL -> wave(.14f) { s(170f - it * 300, it) * exp(-it * 32) * 1.1f + noise() * exp(-it * 260) * .25f }
        Sound.PIN -> wave(.42f) { t -> var v = 0f; for (k in 0..5) { val d = t - k * .028f; if (d > 0) v += (s(880f + k * 170, d) + .5f * s(1710f + k * 90, d)) * exp(-d * 34) * .4f }; v + noise() * exp(-t * 60) * .3f }
        Sound.WIN -> wave(.65f) { t -> var v = 0f; for ((k, h) in listOf(523f, 659f, 784f, 1047f).withIndex()) { val d = t - k * .09f; if (d > 0) v += (s(h, d) + .3f * s(h * 2, d)) * exp(-d * 6) * .45f }; v }
        Sound.LOSE -> wave(.5f) { t -> var v = 0f; for ((k, h) in listOf(392f, 311f).withIndex()) { val d = t - k * .16f; if (d > 0) v += (s(h, d) + .3f * s(h * 3, d)) * exp(-d * 7) * .5f }; v }
        Sound.TURN -> wave(.09f) { (noise() * .5f + s(420f, it) * .5f) * exp(-it * 60) }
        Sound.WHOOSH -> wave(.28f) { t -> val k = .02f + .16f * sin(PI.toFloat() * t / .28f); low += k * (noise() - low); low * sin(PI.toFloat() * t / .28f) * 2.4f }
        Sound.HORN -> wave(.45f) { (s(415f, it) + s(522f, it) + .5f * s(830f, it) + .4f * s(1245f, it)) * .34f }
        Sound.TICK -> wave(.07f) { s(980f, it) * exp(-it * 60) * .8f }
        Sound.CRASH -> wave(.7f) { t -> low += .25f * (noise() - low); (low * 1.6f + noise() * .4f) * exp(-t * 7) + s(70f, t) * exp(-t * 10) }
        Sound.BELT -> wave(.12f) { (s(1250f, it) * exp(-it * 90) + noise() * exp(-it * 200)) * .7f + if (it > .05f) s(820f, it) * exp(-(it - .05f) * 120) * .7f else 0f }
        // Konter AR: qurollar va effektlar (hammasi telefonda sintez qilinadi, fayl yo'q).
        Sound.GUN -> wave(.22f) { t -> low += .35f * (noise() - low); (noise() * exp(-t * 90) * .9f + low * exp(-t * 22) * 1.3f + s(95f - t * 120, t) * exp(-t * 30) * .9f).coerceIn(-1f, 1f) }
        Sound.SNIPER -> wave(.75f) { t -> low += .12f * (noise() - low); (noise() * exp(-t * 60) + low * exp(-t * 6) * 2.2f + s(60f, t) * exp(-t * 9) * 1.1f).coerceIn(-1f, 1f) * .95f }
        Sound.SHOTGUN -> wave(.45f) { t -> low += .22f * (noise() - low); (noise() * exp(-t * 40) * 1.1f + low * exp(-t * 11) * 1.8f + s(70f, t) * exp(-t * 16)).coerceIn(-1f, 1f) }
        Sound.RELOAD -> wave(.42f) { t -> val a = if (t < .06f) s(2400f, t) * exp(-t * 120) else 0f; val d = t - .28f; a + (if (d > 0) (s(1700f, d) + noise() * .6f) * exp(-d * 90) else 0f) + noise() * exp(-t * 300) * .3f }
        Sound.BOOM -> wave(1.3f) { t -> low += .08f * (noise() - low); (low * 3.2f * exp(-t * 3.5f) + noise() * exp(-t * 25) * .8f + s(42f, t) * exp(-t * 4) * 1.2f).coerceIn(-1f, 1f) }
        Sound.ZAP -> wave(.3f) { t -> (s(1800f - t * 4800, t) * .6f + s(900f - t * 2000, t) * .4f) * exp(-t * 9) }
        Sound.HIT -> wave(.12f) { t -> (s(180f - t * 400, t) * 1.2f + noise() * exp(-t * 80) * .6f) * exp(-t * 30) }
        Sound.FREEZE -> wave(.8f) { t -> var v = 0f; for (k in 0..4) v += s(1400f + k * 610f + sin(t * 30) * 40, t) * .18f; v * exp(-t * 3.5f) + noise() * exp(-t * 12) * .15f }
        Sound.EMPTY -> wave(.06f) { s(3100f, it) * exp(-it * 160) * .7f }
        Sound.GEAR -> wave(.13f) { (s(210f, it) + .4f * s(640f, it)) * exp(-it * 48) + noise() * exp(-it * 220) * .4f }
    } }

    private fun piano(midi: Int): ShortArray {
        val f = 440f * 2.0.pow((midi - 69) / 12.0).toFloat(); val decay = 1.7f + (midi - 60) * .05f
        return wave(1.9f) { t -> var v = 0f; for (h in 1..7) v += sin(2 * PI.toFloat() * f * h * (1 + .0004f * h * h) * t) * exp(-t * decay * (1 + h * .35f)) / h.toFloat().pow(1.35f); v * .62f + noise() * exp(-t * 180) * .08f }
    }
    private companion object { const val RATE = 32000 }
}

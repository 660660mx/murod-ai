package uz.m1.v5.car

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/** Dvigatel, shamol, shina chiyillashi va yomg'ir ovozi — real vaqtda sintez (fayl yo'q). */
class EngineSound {
    @Volatile var rpm = 900f
    @Volatile var throttle = 0f
    @Volatile var speed = 0f
    @Volatile var skid = 0f
    @Volatile var rain = 0f
    @Volatile var volume = 0.8f
    /** Dvigatel o'chiq (piyoda yurganda): faqat shamol/yomg'ir qoladi, ovoz silliq so'nadi. */
    @Volatile var engineOn = true
    @Volatile private var running = false
    private val rate = 22050

    fun start() {
        if (running) return
        running = true
        thread(name = "dvigatel-ovozi", priority = Thread.MAX_PRIORITY) {
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(min, 2048 * 2)).setTransferMode(AudioTrack.MODE_STREAM).build()
            track.play()
            val buf = ShortArray(512)
            var ph = 0.0; var ph2 = 0.0; var lp = 0f; var lp2 = 0f; var hp = 0f
            var curRpm = rpm; var curThr = 0f; var curOn = if (engineOn) 1f else 0f
            val rnd = java.util.Random()
            while (running) {
                for (i in buf.indices) {
                    curRpm += (rpm - curRpm) * 0.0015f; curThr += (throttle - curThr) * 0.002f; curOn += ((if (engineOn) 1f else 0f) - curOn) * 0.0004f
                    val f = curRpm / 60.0 * 2.0 // 4 silindr: aylanishiga 2 chaqnash
                    ph += 2 * PI * f / rate; if (ph > 2 * PI) ph -= 2 * PI
                    ph2 += 2 * PI * f * 0.5 / rate; if (ph2 > 2 * PI) ph2 -= 2 * PI
                    val pulse = (sin(ph) + 0.5 * sin(2 * ph) + 0.33 * sin(3 * ph) + 0.4 * sin(ph2)).toFloat()
                    val n = rnd.nextFloat() * 2 - 1
                    lp += (n - lp) * 0.08f; lp2 += (n - lp2) * 0.5f; hp = n - lp2
                    val eng = (pulse * (0.25f + curThr * 0.35f) + lp * curThr * 0.4f) * curOn
                    val wind = lp * (speed / 45f).coerceAtMost(1f) * 0.5f
                    val tire = hp * skid * 0.5f * sin(ph2 * 3).toFloat().let { 0.7f + 0.3f * it }
                    val rn = hp * rain * 0.18f
                    val s = (eng * 0.55f + wind + tire + rn) * volume
                    buf[i] = (s.coerceIn(-1f, 1f) * 30000).toInt().toShort()
                }
                track.write(buf, 0, buf.size)
            }
            track.stop(); track.release()
        }
    }

    fun stop() { running = false }
}

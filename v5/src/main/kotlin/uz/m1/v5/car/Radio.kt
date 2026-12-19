package uz.m1.v5.car

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.net.ChatHub
import uz.m1.v5.net.NetHub
import kotlin.concurrent.thread

/**
 * Ratsiya (R-403): bosib gapirish. 8 kHz, μ-law (64 kbit/s), 160 ms bo'laklar, kanal kodi bilan shifrlangan.
 * Bir vaqtda bitta odam gapiradi; boshqalar real vaqtda eshitadi.
 */
class Radio(private val channel: ChatHub.Channel) {
    private val rate = 8000
    private val box = SealedBox(channel.code)
    @Volatile private var talking = false
    @Volatile var speaker: String? = null; private set
    private var lastHeard = 0L
    private var track: AudioTrack? = null
    var onSpeaker: ((String?) -> Unit)? = null

    fun start() {
        NetHub.roomHandlers[channel.audioTopic] = { p -> receive(p) }
        NetHub.subscribe(channel.audioTopic)
        track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(rate) // 0.5 s
            .setTransferMode(AudioTrack.MODE_STREAM).build().also { it.play() }
    }

    fun stop() {
        talking = false
        NetHub.roomHandlers.remove(channel.audioTopic); NetHub.unsubscribe(channel.audioTopic)
        track?.release(); track = null
    }

    @SuppressLint("MissingPermission")
    fun pressTalk() {
        if (talking) return
        talking = true
        thread(name = "ratsiya") {
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = try { AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 4096)) } catch (e: Exception) { talking = false; return@thread }
            if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); talking = false; return@thread }
            rec.startRecording()
            val buf = ShortArray(1280)
            val id = NetHub.myId.toByteArray(); val name = NetHub.myName.toByteArray().take(40).toByteArray()
            var seq = 0
            while (talking) {
                var got = 0
                while (got < buf.size && talking) { val n = rec.read(buf, got, buf.size - got); if (n <= 0) break; got += n }
                if (got == 0) continue
                val out = ByteArray(2 + id.size + 1 + name.size + 2 + got)
                var o = 0
                out[o++] = id.size.toByte(); out[o++] = 0; System.arraycopy(id, 0, out, o, id.size); o += id.size
                out[o++] = name.size.toByte(); System.arraycopy(name, 0, out, o, name.size); o += name.size
                out[o++] = (seq shr 8).toByte(); out[o++] = seq.toByte(); seq++
                for (i in 0 until got) out[o++] = MuLaw.encode(buf[i])
                NetHub.publish(channel.audioTopic, box.seal(out))
            }
            rec.stop(); rec.release()
        }
    }

    fun releaseTalk() { talking = false }

    private fun receive(p: ByteArray) {
        val b = box.open(p) ?: return
        var o = 0
        val idLen = b[o++].toInt(); o++
        val id = String(b, o, idLen); o += idLen
        if (id == NetHub.myId) return
        val nl = b[o++].toInt(); val name = String(b, o, nl); o += nl
        o += 2
        val pcm = ShortArray(b.size - o) { MuLaw.decode(b[o + it]) }
        track?.write(pcm, 0, pcm.size)
        lastHeard = System.currentTimeMillis()
        if (speaker != name) { speaker = name; onSpeaker?.invoke(name) }
    }

    /** Gapiruvchi 0.6 s jim bo'lsa — bo'sh. */
    fun tick() { if (speaker != null && System.currentTimeMillis() - lastHeard > 600) { speaker = null; onSpeaker?.invoke(null) } }
}

/** G.711 μ-law. */
object MuLaw {
    fun encode(s: Short): Byte {
        var pcm = s.toInt()
        val sign = if (pcm < 0) { pcm = -pcm; 0x80 } else 0
        if (pcm > 32635) pcm = 32635
        pcm += 0x84
        var exp = 7; var mask = 0x4000
        while (exp > 0 && pcm and mask == 0) { exp--; mask = mask shr 1 }
        val mant = (pcm shr (exp + 3)) and 0x0F
        return (sign or (exp shl 4) or mant).inv().toByte()
    }
    fun decode(b: Byte): Short {
        val u = b.toInt().inv() and 0xFF
        val sign = u and 0x80; val exp = (u shr 4) and 7; val mant = u and 0x0F
        var s = ((mant shl 3) + 0x84) shl exp
        s -= 0x84
        return (if (sign != 0) -s else s).toShort()
    }
}

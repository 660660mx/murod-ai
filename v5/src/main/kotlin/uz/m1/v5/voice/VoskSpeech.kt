package uz.m1.v5.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.SpeakerModel
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

/**
 * To'liq oflayn o'zbekcha tanib olish (Vosk, Apache 2.0). Internet va kalit kerak emas.
 * Model (≈50 MB) bir marta yuklab olinadi va telefonda saqlanadi.
 * Uzluksiz tinglaydi: "Pegasus, ..." deb chaqirish shu orqali ishlaydi.
 */
class VoskSpeech(private val ctx: Context) : SpeechInput {
    override val name = "Oflayn (Vosk)"
    override val continuous = true

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var model: Model? = null
    private var spkModel: SpeakerModel? = null
    private var service: SpeechService? = null

    private val dir get() = File(ctx.filesDir, "vosk-uz")
    private val spkDir get() = File(ctx.filesDir, "vosk-spk")
    val installed get() = File(dir, "am/final.mdl").exists() || File(dir, "final.mdl").exists() || File(dir, "conf").isDirectory
    /** Ovozdan odamni tanish modeli (x-vektor, ≈13 MB) o'rnatilganmi. */
    val speakerInstalled get() = File(spkDir, "mfcc.conf").exists() && File(spkDir, "final.ext.raw").exists()

    /** Oxirgi gapning ovoz belgisi (spk modeli bo'lsa): vektor, kadrlar soni, vaqt. */
    class Spk(val vector: FloatArray, val frames: Int, val timeMs: Long)
    @Volatile var lastSpeaker: Spk? = null; private set

    /** Oxirgi ovoz belgisini olish (bir marta: keyingi gapga eskisi o'tib ketmasin). */
    fun takeSpeaker(maxAgeMs: Long = 2000): Spk? {
        val s = lastSpeaker ?: return null
        lastSpeaker = null
        return s.takeIf { android.os.SystemClock.uptimeMillis() - it.timeMs <= maxAgeMs }
    }

    /** Modelni yuklab olish. [progress] 0..1 asosiy oqimda chaqiriladi. */
    fun install(progress: (Float) -> Unit, done: (String?) -> Unit) {
        io.execute {
            val err = runCatching { download(MODEL_URL, dir, 50_000_000L, progress) }.exceptionOrNull()
            main.post { done(err?.let { "Yuklab bo'lmadi: ${it.message}" }) }
        }
    }

    /** Ovozdan tanish modelini yuklab olish. Keyingi tinglashdan boshlab ishlaydi. */
    fun installSpeaker(progress: (Float) -> Unit, done: (String?) -> Unit) {
        io.execute {
            val err = runCatching { download(SPK_URL, spkDir, 14_000_000L, progress) }.exceptionOrNull()
            main.post {
                // Ishlab turgan tinglash yangi model bilan qayta ochilsin.
                if (err == null && service != null) restart?.invoke()
                done(err?.let { "Yuklab bo'lmadi: ${it.message}" })
            }
        }
    }

    private var restart: (() -> Unit)? = null

    private fun download(url: String, target: File, guess: Long, progress: (Float) -> Unit) {
        val tmp = File(ctx.cacheDir, target.name + ".zip")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        val total = c.contentLengthLong.takeIf { it > 0 } ?: guess
        c.inputStream.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var got = 0L
                var last = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n); got += n
                    if (got - last > 512 * 1024) { last = got; val f = got.toFloat() / total; main.post { progress(f * 0.9f) } }
                }
            }
        }
        target.deleteRecursively(); target.mkdirs()
        ZipInputStream(tmp.inputStream().buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                // Arxiv ichidagi birinchi papka nomi tashlanadi: fayllar to'g'ridan-to'g'ri model papkasiga.
                val rel = e.name.substringAfter('/', "")
                if (rel.isEmpty() || rel.contains("..")) continue
                val f = File(target, rel)
                if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { zip.copyTo(it) } }
            }
        }
        tmp.delete()
        main.post { progress(1f) }
    }

    override fun start(listener: SpeechInput.Listener) {
        if (service != null) return
        if (!installed) { listener.onError("Oflayn model o'rnatilmagan"); return }
        io.execute {
            val m = model ?: runCatching { Model(dir.absolutePath) }.getOrNull()?.also { model = it }
            val spk = if (!speakerInstalled) null else spkModel ?: runCatching { SpeakerModel(spkDir.absolutePath) }.getOrNull()?.also { spkModel = it }
            main.post {
                if (m == null) { listener.onError("Oflayn model ochilmadi"); return@post }
                restart = { stop(); start(listener) }
                try {
                    val rec = if (spk != null) Recognizer(m, 16000f, spk) else Recognizer(m, 16000f)
                    val s = SpeechService(rec, 16000f)
                    service = s
                    s.startListening(object : RecognitionListener {
                        override fun onPartialResult(h: String?) {
                            val t = h?.let { JSONObject(it).optString("partial") }.orEmpty()
                            if (t.isNotBlank()) listener.onPartial(t)
                            listener.onLevel(if (t.isNotBlank()) 0.6f else 0.1f)
                        }
                        override fun onResult(h: String?) {
                            val j = h?.let { runCatching { JSONObject(it) }.getOrNull() }
                            val t = j?.optString("text").orEmpty()
                            // Ovoz belgisi gap matnidan oldin e'lon qilinadi: suhbatdosh uni gap bilan birga oladi.
                            j?.optJSONArray("spk")?.let { a ->
                                val v = FloatArray(a.length()) { i -> a.optDouble(i).toFloat() }
                                lastSpeaker = Spk(v, j.optInt("spk_frames"), android.os.SystemClock.uptimeMillis())
                            }
                            if (t.isNotBlank()) listener.onFinal(t)
                        }
                        override fun onFinalResult(h: String?) = onResult(h)
                        override fun onError(e: Exception?) = listener.onError("Mikrofon: ${e?.message}")
                        override fun onTimeout() {}
                    })
                    listener.onListening(true)
                } catch (e: Exception) {
                    listener.onError("Mikrofon ochilmadi: ${e.message}")
                }
            }
        }
    }

    override fun pause(paused: Boolean) { service?.setPause(paused) }

    override fun stop() {
        service?.let { runCatching { it.stop() }; runCatching { it.shutdown() } }
        service = null
    }

    override fun release() {
        stop()
        io.execute { model?.close(); model = null; spkModel?.close(); spkModel = null }
    }

    companion object {
        const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-uz-0.22.zip"
        /** Ovozdan odamni tanish (speaker identification) modeli, Apache 2.0. */
        const val SPK_URL = "https://alphacephei.com/vosk/models/vosk-model-spk-0.4.zip"
    }
}

package uz.m1.v5.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Telefonning tizim tanib olgichi (Google/Samsung), bepul. Avval qurilmaning o'zida (oflayn)
 * ishlashga urinadi; o'zbek tili oflayn o'rnatilmagan bo'lsa, oddiy rejimga o'tadi.
 * Bir martalik: bitta gapni eshitib to'xtaydi.
 */
class AndroidSpeech(private val ctx: Context) : SpeechInput {
    override val name = "Tizim tanib olgichi"
    override val continuous = false
    private var rec: SpeechRecognizer? = null
    private var preferOffline = true

    val available get() = SpeechRecognizer.isRecognitionAvailable(ctx)

    override fun start(listener: SpeechInput.Listener) {
        stop()
        if (!available) { listener.onError("Telefonda nutqni tanib olish xizmati yo'q"); return }
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) = listener.onListening(true)
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(db: Float) = listener.onLevel(((db + 2f) / 12f).coerceIn(0f, 1f))
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() = listener.onListening(false)
            override fun onError(code: Int) {
                listener.onListening(false)
                // 12/13: til oflayn yo'q — keyingi safar oddiy rejimda.
                if (preferOffline && (code == 12 || code == 13)) { preferOffline = false; start(listener); return }
                listener.onError(when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Hech narsa eshitilmadi"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet yo'q: oflayn modelni yuklang"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon ruxsati yo'q"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Tanib olgich band"
                    else -> "Tanib olishda xato ($code)"
                })
            }
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (t.isBlank()) listener.onError("Hech narsa eshitilmadi") else listener.onFinal(t)
            }
            override fun onPartialResults(b: Bundle?) {
                b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) listener.onPartial(it) }
            }
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "uz-UZ")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
        }
        r.startListening(i)
    }

    override fun stop() {
        rec?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
        rec = null
    }

    override fun release() = stop()
}

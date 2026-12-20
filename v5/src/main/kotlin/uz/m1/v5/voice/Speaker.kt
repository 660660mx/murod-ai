package uz.m1.v5.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Ovozli javob (TTS). O'zbek ovozi bo'lsa — o'zbekcha; bo'lmasa turkcha ovoz (eng yaqin talaffuz).
 * Javob matni har doim ekranda ham ko'rinadi, shuning uchun ovoz bo'lmasa ham tushunarli.
 */
class Speaker(ctx: Context, private val onSpeaking: (Boolean) -> Unit) {
    private var ready = false
    var voiceName = "—"; private set
    var muted = false
    var rate = 1.05f
        set(v) { field = v; if (ready) tts.setSpeechRate(v) }
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
            pickVoice()
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = onSpeaking(true)
            override fun onDone(id: String?) = onSpeaking(false)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = onSpeaking(false)
        })
    }

    private fun pickVoice() {
        for (loc in listOf(Locale("uz", "UZ"), Locale("uz"), Locale("tr", "TR"))) {
            val r = tts.isLanguageAvailable(loc)
            if (r >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = loc
                voiceName = if (loc.language == "uz") "o'zbekcha" else "turkcha (o'zbek ovozi yo'q)"
                break
            }
        }
        tts.setSpeechRate(rate)
    }

    fun say(text: String) {
        if (!ready || muted || text.isBlank()) { if (muted) onSpeaking(false); return }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "p${System.nanoTime()}")
    }

    fun stop() { if (ready) tts.stop() }
    fun release() { tts.shutdown() }
}

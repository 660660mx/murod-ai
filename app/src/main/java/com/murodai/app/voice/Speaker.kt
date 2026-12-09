package com.murodai.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Matnni ovozga aylantirish (TTS) — Android TextToSpeech (offlayn ovozlar telefonga o'rnatilgan bo'lsa internetsiz).
 * Uzun matn bo'laklarga bo'linadi. O'zbek ovozi bo'lmasa, foydalanuvchiga aniq aytiladi.
 */
class Speaker(context: Context) {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private var onDone: (() -> Unit)? = null
    private var lastId = ""
    var rate: Float = 1.0f

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        _ready.value = status == TextToSpeech.SUCCESS
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { _speaking.value = true }
            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastId) {
                    _speaking.value = false
                    val cb = onDone
                    onDone = null
                    cb?.invoke()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { _speaking.value = false }
        })
    }

    /** @return null bo'lsa muvaffaqiyatli; aks holda ogohlantirish matni */
    fun speak(text: String, languageTag: String, onFinished: (() -> Unit)? = null): String? {
        if (!_ready.value) return "Ovoz sintezatori tayyor emas"
        val locale = Locale.forLanguageTag(languageTag)
        val res = tts.setLanguage(locale)
        var warning: String? = null
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            warning = "Telefonda ${locale.displayLanguage} ovozi yo'q. Sozlamalar → Matnni nutqqa aylantirish bo'limidan ovoz yuklang."
            tts.setLanguage(Locale.getDefault())
        }
        tts.setSpeechRate(rate)
        val chunks = chunk(cleanForSpeech(text))
        if (chunks.isEmpty()) { onFinished?.invoke(); return warning }
        onDone = onFinished
        chunks.forEachIndexed { i, c ->
            val id = "murod-${System.nanoTime()}-$i"
            if (i == chunks.lastIndex) lastId = id
            tts.speak(c, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
        return warning
    }

    fun stop() {
        onDone = null
        tts.stop()
        _speaking.value = false
    }

    fun shutdown() { tts.stop(); tts.shutdown() }

    companion object {
        /** Kod bloklari va markdown belgilarini o'qimaslik uchun tozalash. */
        fun cleanForSpeech(text: String): String = text
            .replace(Regex("```[\\s\\S]*?```"), " (kod bloki) ")
            .replace(Regex("[*#`_>|]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun chunk(text: String, max: Int = 300): List<String> {
            if (text.isBlank()) return emptyList()
            val out = mutableListOf<String>()
            val sentences = text.split(Regex("(?<=[.!?…])\\s+"))
            val sb = StringBuilder()
            for (s in sentences) {
                if (sb.length + s.length + 1 > max && sb.isNotEmpty()) { out += sb.toString(); sb.clear() }
                if (s.length > max) { s.chunked(max).forEach { out += it } } else { if (sb.isNotEmpty()) sb.append(' '); sb.append(s) }
            }
            if (sb.isNotEmpty()) out += sb.toString()
            return out
        }
    }
}

data class Lang(val tag: String, val name: String)

val SupportedLanguages = listOf(
    Lang("uz-UZ", "O'zbekcha"), Lang("ru-RU", "Русский"), Lang("en-US", "English"),
    Lang("tr-TR", "Türkçe"), Lang("kk-KZ", "Qazaqsha"), Lang("ko-KR", "한국어"),
    Lang("ar-SA", "العربية"), Lang("de-DE", "Deutsch"), Lang("zh-CN", "中文"),
)

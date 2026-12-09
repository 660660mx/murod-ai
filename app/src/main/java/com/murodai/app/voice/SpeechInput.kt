package com.murodai.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ListenState {
    data object Idle : ListenState
    data object Listening : ListenState
    data class Partial(val text: String) : ListenState
    data class Final(val text: String) : ListenState
    data class Error(val message: String) : ListenState
}

/**
 * Nutqni matnga aylantirish (STT) — Android'ning o'rnatilgan SpeechRecognizer xizmati.
 * EXTRA_PREFER_OFFLINE: til paketi telefonga yuklangan bo'lsa internetsiz ishlaydi.
 * Faqat asosiy (main) oqimdan chaqiring.
 */
class SpeechInput(private val context: Context) {
    private val _state = MutableStateFlow<ListenState>(ListenState.Idle)
    val state: StateFlow<ListenState> = _state.asStateFlow()
    private var recognizer: SpeechRecognizer? = null

    val isAvailable: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(languageTag: String, onFinal: (String) -> Unit = {}) {
        if (!isAvailable) {
            _state.value = ListenState.Error("Telefonda nutqni aniqlash xizmati topilmadi (Google ilovasini o'rnating)")
            return
        }
        stop()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _state.value = ListenState.Listening }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) { _state.value = ListenState.Error(errorText(error)) }
            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) _state.value = ListenState.Partial(t)
            }
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (t.isBlank()) {
                    _state.value = ListenState.Error("Hech narsa eshitilmadi")
                } else {
                    _state.value = ListenState.Final(t)
                    onFinal(t)
                }
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        _state.value = ListenState.Listening
        r.startListening(intent)
    }

    fun stop() {
        recognizer?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
        recognizer = null
        if (_state.value is ListenState.Listening || _state.value is ListenState.Partial) _state.value = ListenState.Idle
    }

    fun reset() { _state.value = ListenState.Idle }

    private fun errorText(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Nutq tanilmadi, qaytadan gapiring"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ovoz eshitilmadi"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon ruxsati berilmagan"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Bu til uchun offlayn paket yo'q: Sozlamalar → Google → Nutq → Offlayn tanib olishdan yuklab oling"
        SpeechRecognizer.ERROR_AUDIO -> "Mikrofon xatosi"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Aniqlash xizmati band"
        else -> "Nutqni aniqlash xatosi ($code)"
    }
}

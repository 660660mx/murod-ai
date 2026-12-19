package uz.m1.v5.voice

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import uz.m1.v5.MainActivity
import uz.m1.v5.diag.Diag
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.CommandParser
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.kernel.voice.Replies
import uz.m1.v5.kernel.voice.UzText

/**
 * Pegasus — ovozli yordamchi (R-104, R-105).
 *  - Mikrofon tugmasi: bir gap eshitadi va bajaradi.
 *  - "Pegasus" rejimi (oflayn model bilan): doim tinglaydi, "Pegasus, ..." deb boshlangan gapni bajaradi;
 *    chaqirilgandan keyin 8 soniya ichida "Pegasus" demasdan ham buyruq berish mumkin.
 *  - Diktovka: aytilgan hamma narsa yoziladi, "yozishni to'xtat" degunicha.
 * Javob ovoz bilan va ekranda. Hammasi asosiy oqimda, lekin og'ir ish (tanib olish) o'z oqimida.
 */
class Pegasus(private val host: MainActivity) : SpeechInput.Listener {
    enum class State { IDLE, LISTENING, THINKING, SPEAKING }

    interface View {
        fun onState(state: State, wakeMode: Boolean)
        fun onLevel(level: Float)
        fun onText(heard: String?, reply: String?)
    }

    val parser = CommandParser()
    val system = AndroidSpeech(host)
    val offline = VoskSpeech(host)
    private val main = Handler(Looper.getMainLooper())
    val speaker = Speaker(host) { speaking -> main.post { onSpeaking(speaking) } }
    private val prefs = host.getSharedPreferences("pegasus", 0)

    var view: View? = null
    private var input: SpeechInput? = null
    var state = State.IDLE; private set
    var wakeMode = false; private set
    var dictating = false; private set
    private var awakeUntil = 0L
    var lastReply = ""; private set

    /** Bajarilgan asosiy buyruqlar (PLAN M2: 20 ta asosiy buyruq telefonda ishlaydi). */
    val done: MutableSet<Intent> = prefs.getStringSet("done", emptySet())!!
        .mapNotNull { runCatching { Intent.valueOf(it) }.getOrNull() }.toMutableSet()
    var onDoneChanged: (() -> Unit)? = null

    val engineName get() = if (offline.installed) offline.name else system.name

    /** Mikrofon tugmasi. */
    fun tap() {
        if (!host.hasMic) { host.requestMic(); return }
        speaker.stop()
        if (wakeMode) { awakeUntil = SystemClock.uptimeMillis() + 8000; set(State.LISTENING); say("Eshitaman."); return }
        if (state == State.LISTENING) { stopListening(); return }
        listenOnce()
    }

    fun setWake(on: Boolean) {
        if (on && !offline.installed) { reply("Doimiy tinglash uchun avval oflayn modelni yuklang."); return }
        if (on && !host.hasMic) { host.requestMic(); return }
        wakeMode = on
        stopListening()
        if (on) start(offline)
        set(if (on) State.LISTENING else State.IDLE)
        Diag.voice = if (on) "Pegasus rejimi" else "kutmoqda"
    }

    private fun listenOnce() = start(if (offline.installed) offline else system)

    private fun start(src: SpeechInput) {
        input?.stop()
        input = src
        src.start(this)
        set(State.LISTENING)
    }

    fun stopListening() {
        input?.stop(); input = null
        if (state == State.LISTENING) set(State.IDLE)
    }

    fun startDictation() { dictating = true; if (state != State.LISTENING) listenOnce() }
    fun stopDictation() { dictating = false }

    // ---------- Tanib olgich javoblari ----------

    override fun onPartial(text: String) {
        view?.onText(text, null)
    }

    override fun onFinal(text: String) {
        val t0 = SystemClock.uptimeMillis()
        val tokens = UzText.tokens(text)
        if (wakeMode) {
            val (woke, rest) = parser.stripWake(tokens)
            val awake = woke || t0 < awakeUntil
            if (!awake) return
            if (woke && rest.isEmpty()) { awakeUntil = t0 + 8000; say("Eshitaman."); return }
            awakeUntil = t0 + 8000
        }
        view?.onText(text, null)
        if (dictating) {
            val c = parser.parse(text)
            if (c.intent == Intent.DICTATE_STOP || c.intent == Intent.STOP) handle(c)
            else host.insertText(text.trim() + " ")
            if (dictating && input?.continuous != true) main.postDelayed({ if (dictating) listenOnce() }, 150)
            return
        }
        set(State.THINKING)
        handle(parser.parse(text))
        Diag.voiceMs = (SystemClock.uptimeMillis() - t0).toInt()
        if (!wakeMode && state == State.THINKING) set(State.IDLE)
    }

    override fun onLevel(level: Float) { view?.onLevel(level) }

    override fun onListening(on: Boolean) {
        if (!on && !wakeMode && state == State.LISTENING) set(State.IDLE)
    }

    override fun onError(message: String) {
        if (wakeMode) return
        set(State.IDLE)
        if (dictating && message.startsWith("Hech narsa")) { main.postDelayed({ if (dictating) listenOnce() }, 150); return }
        view?.onText(null, message)
    }

    // ---------- Bajarish ----------

    fun handle(c: Command) {
        Diag.voice = "\"${c.heard.take(24)}\" → ${c.intent.name.lowercase()}"
        if (c.intent == Intent.UNKNOWN) { reply(Replies.UNKNOWN); return }
        if (c.intent == Intent.REPEAT) { reply(lastReply.ifBlank { "Hali hech narsa demadim." }, remember = false); markDone(c.intent); return }
        if (c.intent == Intent.STOP) { dictating = false; if (!wakeMode) stopListening() }
        val r = host.execute(c)
        if (r != null) {
            markDone(c.intent)
            reply(r)
        } else reply(Replies.NOT_YET)
    }

    private fun markDone(i: Intent) {
        if (done.add(i)) {
            prefs.edit().putStringSet("done", done.map { it.name }.toSet()).apply()
            onDoneChanged?.invoke()
        }
    }

    fun resetChecklist() {
        done.clear(); prefs.edit().remove("done").apply(); onDoneChanged?.invoke()
    }

    private fun say(s: String) { view?.onText(null, s); speaker.say(s) }

    private fun reply(s: String, remember: Boolean = true) {
        if (remember) lastReply = s
        say(s)
    }

    private fun onSpeaking(on: Boolean) {
        input?.pause(on)
        if (on) set(State.SPEAKING) else set(if (wakeMode) State.LISTENING else State.IDLE)
    }

    private fun set(s: State) { state = s; view?.onState(s, wakeMode) }

    fun pauseAll() { stopListening(); speaker.stop() }
    fun resumeAll() { if (wakeMode && host.hasMic) start(offline) }

    fun release() { input?.release(); offline.release(); system.release(); speaker.release() }

    companion object {
        /** M2 da telefonda sinaladigan 21 ta asosiy buyruq. */
        val CORE = listOf(
            Intent.HOME, Intent.BACK, Intent.OPEN_LAB, Intent.OPEN_CLICK_TEST, Intent.OPEN_PARALLAX,
            Intent.HAND_ON, Intent.HAND_OFF, Intent.DIAG_SHOW, Intent.DIAG_HIDE, Intent.TIME, Intent.DATE,
            Intent.HELP, Intent.WHO, Intent.REPEAT, Intent.DICTATE_START, Intent.DICTATE_STOP, Intent.TYPE,
            Intent.CLEAR, Intent.VOLUME_UP, Intent.VOLUME_DOWN, Intent.MUTE,
        )
    }
}

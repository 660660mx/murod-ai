package uz.m1.v5.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import uz.m1.v5.MainActivity
import uz.m1.v5.diag.Diag
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.CommandParser
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.kernel.voice.Replies
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.kernel.voice.uvi.Brain
import uz.m1.v5.kernel.voice.uvi.Candidate
import uz.m1.v5.kernel.voice.uvi.Ctx
import uz.m1.v5.kernel.voice.uvi.Decision
import uz.m1.v5.kernel.voice.uvi.Need
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Pegasus — ovozli yordamchi. Ilova bo'ylab yagona (ilova yopiq bo'lsa ham xizmat orqali ishlaydi).
 *
 *  - Gap [Brain] ga beriladi: aniq bo'lsa bajariladi, shubhali bo'lsa "Shuni demoqchimisiz?" deb so'raladi,
 *    javobdan keyin o'zi yana tinglaydi; tasdiqlangan gap o'rganiladi.
 *  - Ilova ochiq bo'lsa ilova buyruqlari ([MainActivity.execute]); yopiq bo'lsa tizim amallari
 *    ([SystemActions], [PegasusAccessibility]); ilova kerak bo'lsa — ilova ochilib, buyruq bajariladi.
 *  - Tinglash: tugma (bir gap), "Pegasus" rejimi (oflayn model, doim), diktovka.
 */
class Pegasus private constructor(private val app: Context) : SpeechInput.Listener {
    enum class State { IDLE, LISTENING, THINKING, SPEAKING }

    interface View {
        fun onState(state: State, wakeMode: Boolean)
        fun onLevel(level: Float)
        fun onText(heard: String?, reply: String?)
    }

    val brain = Brain()
    private val store = PegasusStore(app)
    val parser = CommandParser()
    val system = AndroidSpeech(app)
    val offline = VoskSpeech(app)
    private val main = Handler(Looper.getMainLooper())
    val speaker = Speaker(app) { speaking -> main.post { onSpeaking(speaking) } }
    val actions = SystemActions(app)
    private val prefs = app.getSharedPreferences("pegasus", 0)

    private val views = CopyOnWriteArraySet<View>()
    /** Eski moslik: bitta ko'rinish o'rnatish (ilova ichidagi tugma). */
    var view: View?
        get() = views.firstOrNull()
        set(v) { if (v != null) views += v }
    fun removeView(v: View) { views -= v }

    /** Hozir ekranda turgan ilova oynasi (yo'q bo'lsa — ilova fonda yoki yopiq). */
    var activity: MainActivity? = null
        set(v) { field = v; refreshCtx() }

    private var input: SpeechInput? = null
    var state = State.IDLE; private set
    var wakeMode = false; private set
    var dictating = false; private set
    private var awakeUntil = 0L
    private var expectAnswer = false
    var lastReply = ""; private set
    var lastHeard = ""; private set
    private var entitiesAt = 0L

    /** Ilova yopiq bo'lsa ham ishlash (fon xizmati). */
    var everywhere: Boolean
        get() = prefs.getBoolean("everywhere", false)
        set(v) { prefs.edit().putBoolean("everywhere", v).apply() }

    var onChanged: (() -> Unit)? = null

    /**
     * Erkin suhbat (masalan suhbatdosh bo'limi): gap avval shu yerga beriladi.
     * [Conversation.onHeard] true qaytarsa, gap buyruq sifatida bajarilmaydi.
     */
    interface Conversation {
        fun onHeard(text: String): Boolean
        /** Javob aytib bo'lingach mikrofon o'zi yana yoqilsinmi. */
        val keepListening: Boolean
    }
    var conversation: Conversation? = null
        set(v) { field = v; silentRetries = 0 }
    private var silentRetries = 0

    init {
        store.load(brain)
        brain.onChanged = { store.save(brain); main.post { onChanged?.invoke() } }
        brain.matcher.sites = parser.sites
        brain.matcher.games = parser.games
        speaker.rate = prefs.getFloat("rate", 1.05f)
        speaker.muted = prefs.getBoolean("muted", false)
    }

    val engineName get() = if (offline.installed) offline.name else system.name
    val hasMic get() = ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ---------- Tinglash ----------

    /** Ilova ichidagi mikrofon tugmasi. */
    fun tap() {
        if (!hasMic) { activity?.requestMic(); return }
        speaker.stop()
        if (wakeMode) { awakeUntil = SystemClock.uptimeMillis() + 8000; set(State.LISTENING); say("Eshitaman."); return }
        if (state == State.LISTENING) { stopListening(); return }
        listenOnce()
    }

    /** Boshqa ilovalar ustidagi kichik tugma. */
    fun tapFromAnywhere() {
        if (!hasMic) { say("Mikrofon ruxsatini ilovada bering."); return }
        speaker.stop()
        if (wakeMode) { awakeUntil = SystemClock.uptimeMillis() + 8000; set(State.LISTENING); return }
        listenOnce()
    }

    fun setWake(on: Boolean) {
        if (on && !offline.installed) { reply("Doimiy tinglash uchun avval oflayn modelni yuklang (Pegasus markazi)."); return }
        if (on && !hasMic) { activity?.requestMic(); return }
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

    override fun onPartial(text: String) { views.forEach { it.onText(text, null) } }

    override fun onFinal(text: String) {
        val t0 = SystemClock.uptimeMillis()
        val tokens = UzText.tokens(text)
        if (wakeMode) {
            val (woke, rest) = parser.stripWake(tokens)
            val awake = woke || t0 < awakeUntil || brain.waiting || conversation?.keepListening == true
            if (!awake) return
            if (woke && rest.isEmpty()) { awakeUntil = t0 + 8000; say("Eshitaman."); return }
            awakeUntil = t0 + 8000
        }
        views.forEach { it.onText(text, null) }
        silentRetries = 0
        val conv = conversation
        if (conv != null && !dictating) {
            set(State.THINKING)
            lastHeard = text
            if (conv.onHeard(text)) {
                Diag.voiceMs = (SystemClock.uptimeMillis() - t0).toInt()
                if (!wakeMode && state == State.THINKING) set(State.IDLE)
                return
            }
        }
        if (dictating) {
            val c = brain.matcher.rank(text, brain.ctx, 1).firstOrNull()
            if (c != null && c.score > 0.8f && (c.def.action == "DICTATE_STOP" || c.def.action == "STOP")) { dictating = false; reply(Replies.forIntent(Intent.DICTATE_STOP)) }
            else if (activity?.insertText(text.trim() + " ") != true) PegasusAccessibility.instance?.run(fakeType(text))
            if (dictating && input?.continuous != true) main.postDelayed({ if (dictating) listenOnce() }, 150)
            return
        }
        set(State.THINKING)
        hear(text)
        Diag.voiceMs = (SystemClock.uptimeMillis() - t0).toInt()
        if (!wakeMode && state == State.THINKING) set(State.IDLE)
    }

    private fun fakeType(text: String): Candidate {
        val def = brain.all.first { it.action == "sys.screen.type" }
        return Candidate(def, 1f, text.trim())
    }

    override fun onLevel(level: Float) { views.forEach { it.onLevel(level) } }

    override fun onListening(on: Boolean) {
        if (!on && !wakeMode && state == State.LISTENING) set(State.IDLE)
    }

    override fun onError(message: String) {
        if (wakeMode) return
        set(State.IDLE)
        if (dictating && message.startsWith("Hech narsa")) { main.postDelayed({ if (dictating) listenOnce() }, 150); return }
        if (expectAnswer && message.startsWith("Hech narsa")) { expectAnswer = false; return }
        // Suhbatda jim qolinsa: ikki marta qayta tinglaymiz, keyin tugma bilan.
        if (conversation?.keepListening == true && message.startsWith("Hech narsa")) {
            if (++silentRetries <= 2) main.postDelayed({ if (conversation?.keepListening == true) listenOnce() }, 300)
            return
        }
        views.forEach { it.onText(null, message) }
    }

    // ---------- Tushunish va bajarish ----------

    private fun refreshCtx() {
        val acc = PegasusAccessibility.instance
        brain.ctx = Ctx(inApp = activity != null, accessibility = acc != null, cursorOn = acc?.cursorOn == true, labelsOn = acc?.labelsOn == true)
    }

    private fun refreshEntities() {
        val now = SystemClock.uptimeMillis()
        if (now - entitiesAt < 120_000 && entitiesAt != 0L) return
        entitiesAt = now
        runCatching { brain.matcher.apps = actions.installedApps() }
        runCatching { brain.matcher.contacts = actions.contacts() }
    }

    /** Matnli buyruq (ovozsiz ham: Pegasus markazidagi yozish maydonidan). */
    fun hear(text: String) {
        lastHeard = text
        refreshCtx(); refreshEntities()
        when (val d = brain.hear(text, SystemClock.uptimeMillis())) {
            is Decision.Run -> {
                val r = execute(d.c)
                reply(if (d.learned) "$r (Eslab qoldim.)" else r)
            }
            is Decision.Ask -> { reply(d.text); expectAnswer = true; awakeUntil = SystemClock.uptimeMillis() + 15000 }
            is Decision.Say -> {
                reply(d.text)
                // O'rgatish suhbati davom etmoqda: javobni kutamiz.
                if (brain.waiting) { expectAnswer = true; awakeUntil = SystemClock.uptimeMillis() + 15000 }
            }
            is Decision.Macro -> runMacro(d.title, d.steps)
        }
        Diag.voice = "\"${text.take(24)}\""
    }

    private fun runMacro(title: String, steps: List<String>) {
        reply("$title.")
        steps.forEachIndexed { i, s ->
            main.postDelayed({
                refreshCtx()
                when (val d = brain.hear(s, SystemClock.uptimeMillis())) {
                    is Decision.Run -> views.forEach { v -> v.onText(s, execute(d.c)) }
                    else -> Unit
                }
            }, 400L + i * 900L)
        }
    }

    /** Bitta buyruqni bajaradi va javob matnini qaytaradi. */
    fun execute(c: Candidate): String {
        val a = c.def.action
        if (a.startsWith("peg.")) return pegasusSelf(a)
        if (a.startsWith("sys.") || a == "calc") return actions.run(c, PegasusAccessibility.instance)
        val intent = runCatching { Intent.valueOf(a) }.getOrNull() ?: return "Bu buyruq hali bajarilmaydi."
        val text = c.slotValue ?: c.slotText
        val cmd = Command(intent, text, c.number, c.score, lastHeard, if (intent == Intent.OPEN_SITE) c.slotValue else null)
        when (intent) {
            Intent.REPEAT -> return lastReply.ifBlank { "Hali hech narsa demadim." }
            Intent.STOP -> { dictating = false; expectAnswer = false; if (!wakeMode) stopListening(); return Replies.BYE }
            Intent.TIME -> return Replies.time()
            Intent.DATE -> return Replies.date()
            Intent.HELP -> return "Men telefonni ovoz bilan boshqaraman: ilova ochaman, qo'ng'iroq raqamini teraman, budilnik va taymer qo'yaman, " +
                "chiroq, ovoz, Wi-Fi, ekran, kursor, ekrandagi tugmani bosish, ekranni o'qish, hisoblash. Tushunmasam — eng yaqinini taklif qilaman. " +
                "\"Yangi buyruq\" deb meni o'rgatishingiz mumkin. Ro'yxat: \"buyruqlar ro'yxati\"."
            Intent.WHO -> return Replies.WHO
            else -> Unit
        }
        val act = activity
        if (act != null) return act.execute(cmd) ?: Replies.NOT_YET
        // Ilova yopiq: tizimdagi o'xshash amal bo'lsa — shu.
        val acc = PegasusAccessibility.instance
        when (intent) {
            Intent.BACK -> return acc?.run(c.copy(def = c.def.copy(action = "sys.nav.back"))) ?: openApp(cmd)
            Intent.SCROLL_DOWN, Intent.SCROLL_UP, Intent.CLICK, Intent.TYPE -> if (acc != null) return acc.run(c)
            Intent.PAUSE -> { actions.mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE); return "Pauza." }
            Intent.PLAY -> { actions.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY); return "Davom." }
            Intent.NEXT -> { actions.mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT); return "Keyingisi." }
            Intent.PREVIOUS -> { actions.mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS); return "Oldingisi." }
            Intent.VOLUME_UP, Intent.VOLUME_DOWN, Intent.MUTE -> return actions.run(c, acc)
            else -> Unit
        }
        return openApp(cmd)
    }

    /** Ilovani ochib, buyruqni o'sha yerda bajarish. */
    private fun openApp(cmd: Command): String {
        val i = android.content.Intent(app, MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("peg_intent", cmd.intent.name).putExtra("peg_text", cmd.text).putExtra("peg_number", cmd.number ?: Int.MIN_VALUE)
        runCatching { app.startActivity(i) }
        return "3D M1 ni ochyapman."
    }

    private fun pegasusSelf(a: String): String = when (a) {
        "peg.wake.on" -> { setWake(true); if (wakeMode) "Doim tinglayman. \"Pegasus\" deb chaqiring." else lastReply }
        "peg.wake.off" -> { setWake(false); "Doimiy tinglash o'chirildi." }
        "peg.everywhere.on" -> { activity?.let { PegasusService.start(it) }; if (activity == null) "Buni ilova ichida yoqing." else "Endi ilova yopiq bo'lsa ham ishlayman." }
        "peg.everywhere.off" -> { PegasusService.stop(app); "Fonda ishlash o'chirildi." }
        "peg.speak.faster" -> { speaker.rate = (speaker.rate + 0.15f).coerceAtMost(1.8f); prefs.edit().putFloat("rate", speaker.rate).apply(); "Tezroq gapiraman." }
        "peg.speak.slower" -> { speaker.rate = (speaker.rate - 0.15f).coerceAtLeast(0.6f); prefs.edit().putFloat("rate", speaker.rate).apply(); "Sekinroq gapiraman." }
        "peg.quiet" -> { speaker.muted = true; prefs.edit().putBoolean("muted", true).apply(); "Endi faqat yozib javob beraman." }
        "peg.loud" -> { speaker.muted = false; prefs.edit().putBoolean("muted", false).apply(); "Ovoz bilan javob beraman." }
        else -> "Bajarildi."
    }

    fun onAccessibility(on: Boolean) { refreshCtx(); main.post { onChanged?.invoke() } }

    private fun say(s: String) { views.forEach { it.onText(null, s) }; speaker.say(s) }

    /** Suhbat javobini aytish (matn ham ko'rinadi). */
    fun talk(s: String) = reply(s)

    /** Mikrofonni bir gapga yoqish (ruxsat bo'lsa). */
    fun listen() { if (hasMic && state != State.LISTENING && !wakeMode) listenOnce() }

    private fun reply(s: String) {
        lastReply = s
        say(s)
    }

    private fun onSpeaking(on: Boolean) {
        input?.pause(on)
        if (on) set(State.SPEAKING) else {
            set(if (wakeMode) State.LISTENING else State.IDLE)
            // Savol berilgan bo'lsa — javobni o'zi tinglaydi (tugmani qayta bosish shart emas).
            if (expectAnswer && !wakeMode) { expectAnswer = false; main.postDelayed({ listenOnce() }, 250) }
            else if (!wakeMode && conversation?.keepListening == true && hasMic) main.postDelayed({ if (state == State.IDLE) listenOnce() }, 250)
        }
    }

    private fun set(s: State) {
        state = s
        views.forEach { it.onState(s, wakeMode) }
        PegasusAccessibility.instance?.setOrbState(s == State.LISTENING)
    }

    /** Ilova fonga o'tdi: fon rejimi bo'lmasa tinglash to'xtaydi. */
    fun pauseAll() { if (!everywhere || !PegasusService.running) { stopListening(); speaker.stop() } }
    fun resumeAll() { if (wakeMode && hasMic && input == null) start(offline) }

    fun release() { /* Yagona nusxa: ilova jarayoni bilan yashaydi. */ }

    /** Fon xizmati uchun: doimiy tinglashni xizmat ichida boshlash. */
    fun startBackgroundListening(): Boolean {
        if (!offline.installed || !hasMic) return false
        wakeMode = true
        if (input == null) start(offline)
        return true
    }

    fun stopBackgroundListening() { if (activity == null) { wakeMode = false; stopListening() } }

    companion object {
        @Volatile private var inst: Pegasus? = null
        fun get(c: Context): Pegasus = inst ?: synchronized(this) { inst ?: Pegasus(c.applicationContext).also { inst = it } }

        /** Bu buyruq ishlashi uchun telefonda nima yoqilmagan (Pegasus markazida ko'rsatish uchun). */
        fun missing(n: Set<Need>, c: Context): List<Need> = n.filter { need ->
            when (need) {
                Need.ACCESSIBILITY -> !PegasusAccessibility.enabled
                Need.CONTACTS -> ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
                Need.WRITE_SETTINGS -> !android.provider.Settings.System.canWrite(c)
                else -> false
            }
        }
    }
}

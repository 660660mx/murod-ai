package uz.m1.v5.companion

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.companion.FaceChip
import uz.m1.v5.kernel.companion.FaceNet
import uz.m1.v5.kernel.companion.Hamroh
import uz.m1.v5.kernel.companion.People
import uz.m1.v5.kernel.companion.Person
import uz.m1.v5.screens.Screen
import uz.m1.v5.track.FaceCrop
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import uz.m1.v5.voice.Pegasus
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Suhbatdosh: old kamera yuzni, mikrofon ovozni kuzatadi; [Hamroh] odamni taniydi va suhbatlashadi.
 *
 * Oqimlar: yuz bo'lagi MediaPipe oqimidan keladi → "yuz" oqimida tekislanadi va FaceNet (2 oqim) bilan
 * belgi olinadi → asosiy oqimda [Hamroh] ga beriladi. Hamroh bilan ishlash faqat asosiy oqimda.
 */
class CompanionScreen(host: MainActivity) : Screen(host) {
    override val title = "Suhbatdosh"
    override val features: Set<Feature> get() = setOf(Feature.FACE)
    override val handCursor: Boolean get() = false
    override val wantsPreview: Boolean get() = true

    private val main = Handler(Looper.getMainLooper())
    private val peg get() = host.pegasus
    private lateinit var hamroh: Hamroh
    private var ready = false

    private var overlay: FaceTagView? = null
    private var status: TextView? = null
    private var hint: TextView? = null
    private var diag: TextView? = null
    private var transcript: TextView? = null
    private var voiceBtn: TextView? = null
    private var panel: View? = null
    private var root: FrameLayout? = null
    private val lines = ArrayList<String>()

    private val busy = AtomicBoolean(false)
    @Volatile private var lastEmbedAt = 0L
    @Volatile private var lastFaceSeen = 0L
    @Volatile private var faceBox: FloatArray? = null
    @Volatile private var faceAspect = 0.75f
    @Volatile private var lastHint: String? = null
    @Volatile private var embedMs = 0
    private var lastTick = 0L
    private var keepListening = false
    private var pendingSay: Hamroh.Reply? = null
    private var shown = false

    // ---------------- Ko'rinish ----------------

    override fun createView(): View {
        val h = host
        val fl = FrameLayout(h)
        root = fl
        overlay = FaceTagView(h).also { fl.addView(it, FrameLayout.LayoutParams(-1, -1)) }

        val top = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(h.dp(16), h.dp(12), h.dp(16), h.dp(12))
            background = rounded(Color.argb(200, 11, 15, 23), h.dp(18f))
        }
        status = Ui.label(h, "Tayyorlanmoqda…", 18f, Palette.text, bold = true).also { top.addView(it) }
        hint = Ui.label(h, "Kameraga qarang va gapiring. Sizni tanib, ismingiz bilan salomlashaman.", 14f, Palette.textDim).also { top.addView(it) }
        diag = Ui.label(h, "", 12f, Palette.textDim).also { top.addView(it) }
        fl.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { setMargins(h.dp(12), h.dp(56), h.dp(12), 0) })

        val bottom = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(h.dp(14), h.dp(12), h.dp(14), h.dp(12))
            background = rounded(Color.argb(210, 11, 15, 23), h.dp(18f))
        }
        transcript = Ui.label(h, "", 15f, Palette.text).also { it.maxLines = 7; bottom.addView(it) }
        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(Ui.button(h, "Gapirish") { talkTap() }, LinearLayout.LayoutParams(0, -2, 1.2f))
        row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        row.addView(Ui.button(h, "Odamlar", primary = false) { showPeople() }, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(10) })
        voiceBtn = Ui.button(h, "", primary = false) { voiceTap() }.also { bottom.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) }) }
        refreshVoiceBtn()
        // O'ng pastdagi Pegasus tugmasiga joy qoldiriladi.
        fl.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(h.dp(12), 0, h.dp(12), h.dp(84)) })
        return fl
    }

    override fun onShown() {
        shown = true
        Brain.load(host) { book, err ->
            if (!shown) return@load
            if (err != null) { status?.text = "Yuz modeli ochilmadi"; hint?.text = err; return@load }
            hamroh = Hamroh(book)
            ready = true
            status?.text = "Yuzingizni ko'rsating"
        }
        host.setFaceCrop(::onCrop, 350L)
        peg.conversation = conversation
        peg.view = pegView
        if (!host.hasCamera) host.requestCamera()
    }

    override fun onHidden() {
        shown = false
        host.setFaceCrop(null)
        if (peg.conversation === conversation) peg.conversation = null
        peg.removeView(pegView)
        peg.speaker.stop()
        if (ready) save(force = true)
    }

    override fun onPauseScreen() { if (ready) save(force = true) }

    override fun onBack(): Boolean {
        val p = panel ?: return false
        root?.removeView(p); panel = null
        return true
    }

    // ---------------- Yuz ----------------

    /** MediaPipe oqimi: tez qaytish shart. */
    private fun onCrop(c: FaceCrop) {
        if (!ready) return
        val now = SystemClock.uptimeMillis()
        val interval = if (::hamroh.isInitialized && hamroh.person != null) 2500L else 700L
        if (now - lastEmbedAt < interval || !busy.compareAndSet(false, true)) return
        Brain.work.execute {
            try {
                val chip = FaceChip.extract(c.px, c.w, c.h, c.five)
                val why = chip?.let { if (it.eyePx >= 26f && kotlin.math.abs(it.yaw) < 0.3f && it.brightness in 40f..230f && it.sharpness >= 8f) null else it.why() ?: "Kameraga to'g'ri qarang" }
                lastHint = why
                if (chip != null && why == null) {
                    val t0 = SystemClock.uptimeMillis()
                    val e = Brain.net!!.embed(chip.rgb, Brain.pool, 2)
                    embedMs = (SystemClock.uptimeMillis() - t0).toInt()
                    lastEmbedAt = SystemClock.uptimeMillis()
                    main.post { if (shown) onEmbedding(e) }
                }
            } catch (_: Throwable) {
            } finally { busy.set(false) }
        }
    }

    private fun onEmbedding(e: FloatArray) {
        val r = hamroh.face(e, System.currentTimeMillis())
        // Odam gapirayotgan yoki Pegasus gapirayotgan bo'lsa — salom keyinroq aytiladi.
        if (r != null) { if (peg.state == Pegasus.State.IDLE) say(r) else pendingSay = r }
        refreshStatus()
    }

    override fun onFrame(frame: TrackFrame) {
        val m = frame.face?.mesh ?: return
        lastFaceSeen = SystemClock.uptimeMillis()
        var x0 = 1f; var y0 = 1f; var x1 = 0f; var y1 = 0f
        var i = 0
        while (i + 1 < m.size) { x0 = minOf(x0, m[i]); x1 = maxOf(x1, m[i]); y0 = minOf(y0, m[i + 1]); y1 = maxOf(y1, m[i + 1]); i += 2 }
        faceBox = floatArrayOf(x0, y0, x1, y1)
        faceAspect = frame.aspect
    }

    override fun onVsync(nowMs: Long) {
        overlay?.let { o ->
            val visible = nowMs - lastFaceSeen < 500
            o.box = if (visible) faceBox else null
            o.aspect = faceAspect
            o.tag = if (ready && hamroh.talkingTo != null) hamroh.talkingTo else if (visible && ready && hamroh.mode != Hamroh.Mode.CHAT) "Tanishyapmiz…" else null
            o.invalidate()
        }
        if (!ready || nowMs - lastTick < 1000) return
        lastTick = nowMs
        val wall = System.currentTimeMillis()
        if (nowMs - lastFaceSeen < 1500) hamroh.faceSeen(wall) else hamroh.noFace(wall)
        // Odam gapirayotgan paytda kelgan salomni keyinroq aytamiz.
        pendingSay?.let { if (peg.state == Pegasus.State.IDLE) { pendingSay = null; say(it) } }
        refreshStatus()
        save(force = false)
    }

    // ---------------- Ovoz ----------------

    private val conversation = object : Pegasus.Conversation {
        override val keepListening: Boolean get() = shown && keepListening
        override fun onHeard(text: String): Boolean {
            if (!ready) return false
            val now = System.currentTimeMillis()
            addLine("Siz: $text")
            // Shu gapning ovoz belgisi (Vosk spk modeli bo'lsa): yuz ko'rinmasa ham ovozdan taniydi.
            val g = peg.offline.takeSpeaker()?.let { sp -> hamroh.voice(sp.vector, sp.frames, now) }
            val r = hamroh.heard(text, now)
            if (g != null) {
                val extra = r.understood && !r.text.startsWith("Assalomu") && !r.text.startsWith("Xayrli")
                say(Hamroh.Reply(if (extra) g.text + " " + r.text else g.text, listen = g.listen || r.listen))
                return true
            }
            if (!r.understood) {
                // Tushunilmagan gap aniq buyruq bo'lsa (masalan "orqaga", "soat necha") — Pegasus bajaradi.
                val c = peg.brain.matcher.rank(text, peg.brain.ctx, 1).firstOrNull()
                if (c != null && c.score >= 0.86f) { this@CompanionScreen.keepListening = false; return false }
            }
            say(r)
            return true
        }
    }

    private val pegView = object : Pegasus.View {
        override fun onState(state: Pegasus.State, wakeMode: Boolean) { refreshStatus() }
        override fun onLevel(level: Float) {}
        override fun onText(heard: String?, reply: String?) {
            if (heard != null && reply == null) hint?.text = "… $heard"
        }
    }

    private fun say(r: Hamroh.Reply) {
        keepListening = r.listen
        addLine("Pegasus: ${r.text}")
        peg.talk(r.text)
        if (r.listen && (peg.speaker.muted || !host.hasMic)) { if (host.hasMic) peg.listen() else host.requestMic() }
    }

    private fun talkTap() {
        if (!host.hasMic) { host.requestMic(); return }
        keepListening = true
        peg.speaker.stop()
        peg.listen()
    }

    private fun voiceTap() {
        val off = peg.offline
        val b = voiceBtn ?: return
        when {
            !off.installed -> { b.text = "Oflayn nutq modeli yuklanmoqda…"; off.install({ p -> b.text = "Nutq modeli: ${(p * 100).toInt()}%" }) { err -> if (err != null) host.toast(err); refreshVoiceBtn() } }
            !off.speakerInstalled -> { b.text = "Ovoz modeli yuklanmoqda…"; off.installSpeaker({ p -> b.text = "Ovoz modeli: ${(p * 100).toInt()}%" }) { err -> if (err != null) host.toast(err); refreshVoiceBtn() } }
            else -> host.toast("Ovozdan tanish yoqilgan: gapirganingizda ovozingiz ham eslab qolinadi.")
        }
    }

    private fun refreshVoiceBtn() {
        val off = peg.offline
        voiceBtn?.text = when {
            !off.installed -> "Ovozdan tanish: oflayn nutq modelini yuklash (≈50 MB)"
            !off.speakerInstalled -> "Ovozdan tanish: ovoz modelini yuklash (≈13 MB)"
            else -> "Ovozdan tanish yoqilgan ✓"
        }
    }

    // ---------------- Holat ----------------

    private fun refreshStatus() {
        if (!ready) return
        val who = hamroh.talkingTo
        status?.text = when {
            hamroh.mode == Hamroh.Mode.ASK_NAME -> "Yangi odam: tanishyapmiz"
            hamroh.mode == Hamroh.Mode.ASK_IS_IT -> "Tanishga o'xshaysiz…"
            hamroh.mode == Hamroh.Mode.ASK_CALL || hamroh.mode == Hamroh.Mode.ASK_CONSENT -> "Tanishyapmiz"
            who != null -> "Suhbat: $who"
            SystemClock.uptimeMillis() - lastFaceSeen < 1500 -> "Yuzingizni ko'ryapman…"
            else -> "Yuzingizni ko'rsating yoki gapiring"
        }
        if (SystemClock.uptimeMillis() - lastFaceSeen < 1500) lastHint?.let { hint?.text = it }
        val fd = hamroh.lastFaceDist
        val vs = hamroh.lastVoiceSim
        diag?.text = buildString {
            append("Yuz: ").append(hamroh.lastFaceBest)
            if (!fd.isNaN()) append(" (masofa %.2f)".format(fd))
            append(" · Ovoz: ").append(hamroh.lastVoiceBest)
            if (!vs.isNaN()) append(" (%.2f)".format(vs))
            if (embedMs > 0) append(" · ").append(embedMs).append(" ms")
            append(" · Taniydi: ").append(hamroh.people.all.size).append(" kishi")
            when (peg.state) { Pegasus.State.LISTENING -> append(" · tinglayapman"); Pegasus.State.SPEAKING -> append(" · gapiryapman"); else -> Unit }
        }
    }

    private fun addLine(s: String) {
        lines += s
        while (lines.size > 6) lines.removeAt(0)
        transcript?.text = lines.joinToString("\n")
    }

    private var lastSave = 0L
    private fun save(force: Boolean) {
        if (!hamroh.dirty) return
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastSave < 3000) return
        lastSave = now
        hamroh.dirty = false
        Brain.save(host, hamroh.people.encode())
    }

    // ---------------- Odamlar ro'yxati ----------------

    private fun showPeople() {
        if (!ready) return
        val h = host
        panel?.let { root?.removeView(it) }
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(18), h.dp(18), h.dp(28)) }
        col.addView(Ui.title(h, "Tanish odamlar"))
        col.addView(Ui.label(h, "Hammasi faqat shu telefonda saqlanadi. Yuz va ovoz belgilari faqat rozilik bilan yoziladi.", 14f, Palette.textDim))
        if (hamroh.people.all.isEmpty()) col.addView(Ui.label(h, "Hozircha hech kim yo'q. Kameraga qarab tanishing.", 16f).apply { setPadding(0, h.dp(16), 0, 0) })
        for (p in hamroh.people.all.sortedByDescending { it.lastSeen }) col.addView(personCard(p), LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(12) })
        if (hamroh.people.all.isNotEmpty()) {
            var armed = false
            val all = Ui.button(h, "Hammasini o'chirish", primary = false) {}
            all.setOnClickListener {
                if (!armed) { armed = true; all.text = "Rostdan hammasi o'chirilsinmi? Yana bosing"; all.setTextColor(Palette.bad) }
                else { hamroh.people.all.map { it.id }.forEach { id -> hamroh.removed(id) }; hamroh.people.all.clear(); hamroh.dirty = true; save(force = true); showPeople() }
            }
            col.addView(all, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(20) })
        }
        col.addView(Ui.button(h, "Yopish") { onBack() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(12) })
        val sv = ScrollView(h).apply { setBackgroundColor(Palette.bg); addView(col); isClickable = true }
        root?.addView(sv, FrameLayout.LayoutParams(-1, -1))
        panel = sv
    }

    private fun personCard(p: Person): View {
        val h = host
        val card = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(h.dp(16), h.dp(14), h.dp(16), h.dp(14))
            background = rounded(Palette.surface, h.dp(16f), h.dp(1), Palette.line)
        }
        card.addView(Ui.label(h, p.call + if (p.call != p.name) "  (${p.name})" else "", 18f, bold = true))
        val seen = if (p.lastSeen > 0) android.text.format.DateUtils.getRelativeTimeSpanString(p.lastSeen).toString() else "—"
        val bio = (if (p.consent) "Yuz: ${p.faces.size} surat · Ovoz: ${p.voices.size}" else "Yuz va ovoz saqlanmagan") + " · Oxirgi marta: $seen"
        card.addView(Ui.label(h, bio, 13f, Palette.textDim))
        card.addView(Ui.label(h, hamroh.summary(p), 14f).apply { setPadding(0, h.dp(6), 0, 0) })
        var armed = false
        val del = Ui.button(h, "O'chirish", primary = false) {}
        del.setOnClickListener {
            if (!armed) { armed = true; del.text = "Rostdan o'chirilsinmi? Yana bosing"; del.setTextColor(Palette.bad) }
            else { hamroh.people.remove(p.id); hamroh.removed(p.id); hamroh.dirty = true; save(force = true); showPeople() }
        }
        card.addView(del, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(10) })
        return card
    }

    /** Yuz modeli, oqimlar va odamlar fayli: ilova bo'yi yagona (bo'lim qayta ochilganda qayta yuklanmaydi). */
    object Brain {
        @Volatile var net: FaceNet? = null
        private var book: People? = null
        val work = Executors.newSingleThreadExecutor { r -> Thread(r, "m1-yuz").apply { priority = Thread.NORM_PRIORITY - 1 } }
        val pool = Executors.newFixedThreadPool(2) { r -> Thread(r, "m1-yuz-hisob").apply { priority = Thread.NORM_PRIORITY - 1 } }
        private val io = Executors.newSingleThreadExecutor()
        private val main = Handler(Looper.getMainLooper())

        private fun file(c: Context) = File(c.filesDir, "companion/people.txt")

        fun load(c: Context, done: (People, String?) -> Unit) {
            val b = book
            if (net != null && b != null) { done(b, null); return }
            work.execute {
                val err = runCatching {
                    if (net == null) {
                        val man = c.assets.open("face/face_recognition_model-weights_manifest.json").bufferedReader().use { it.readText() }
                        val bin = c.assets.open("face/face_recognition_model.bin").use { it.readBytes() }
                        net = FaceNet.load(man, bin)
                    }
                    if (book == null) book = People().also { p -> file(c).takeIf { it.exists() }?.let { p.decode(it.readText()) } }
                }.exceptionOrNull()
                main.post { done(book ?: People().also { book = it }, err?.message) }
            }
        }

        fun save(c: Context, text: String) {
            io.execute {
                runCatching {
                    val f = file(c); f.parentFile?.mkdirs()
                    val tmp = File(f.parentFile, "people.tmp")
                    tmp.writeText(text)
                    if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
                }
            }
        }
    }
}

/** Kamera tasviri ustida yuz ramkasi va ism yorlig'i. */
class FaceTagView(context: Context) : View(context) {
    var box: FloatArray? = null
    var aspect = 0.75f
    var tag: String? = null
    private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(2.5f); color = Palette.face }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = context.dp(18f); color = Color.WHITE; typeface = android.graphics.Typeface.DEFAULT_BOLD }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 20, 26, 38) }
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val b = box ?: return
        val w = width.toFloat(); val h = height.toFloat()
        // Kamera ko'rinishi (FILL_CENTER) bilan bir xil joylash.
        val scale = maxOf(w / aspect, h)
        val sx = aspect * scale; val sy = scale
        val ox = (w - sx) / 2f; val oy = (h - sy) / 2f
        r.set(ox + b[0] * sx, oy + b[1] * sy, ox + b[2] * sx, oy + b[3] * sy)
        frame.color = if (tag != null) Palette.good else Palette.face
        c.drawRoundRect(r, context.dp(18f), context.dp(18f), frame)
        val t = tag ?: return
        val tw = label.measureText(t)
        val px = context.dp(12f); val ph = context.dp(34f)
        val left = (r.centerX() - tw / 2 - px).coerceIn(0f, w - tw - 2 * px)
        val top = (r.top - ph - context.dp(8f)).coerceAtLeast(0f)
        c.drawRoundRect(left, top, left + tw + 2 * px, top + ph, ph / 2, ph / 2, pill)
        c.drawText(t, left + px, top + ph * 0.68f, label)
    }
}

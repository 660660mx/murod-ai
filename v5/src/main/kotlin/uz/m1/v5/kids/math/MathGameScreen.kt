package uz.m1.v5.kids.math

import android.graphics.Color
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.kids.math.Attempt
import uz.m1.v5.kernel.kids.math.BuildView
import uz.m1.v5.kernel.kids.math.Clock
import uz.m1.v5.kernel.kids.math.GameId
import uz.m1.v5.kernel.kids.math.Item
import uz.m1.v5.kernel.kids.math.Kind
import uz.m1.v5.kernel.kids.math.MathSession
import uz.m1.v5.kernel.kids.math.MathWords
import uz.m1.v5.kernel.kids.math.Pal
import uz.m1.v5.kernel.kids.math.PadStyle
import uz.m1.v5.kernel.kids.math.PlayAnchor
import uz.m1.v5.kernel.kids.math.PlayKind
import uz.m1.v5.kernel.kids.math.PlayLayout
import uz.m1.v5.kernel.kids.math.Question
import uz.m1.v5.kernel.kids.math.RoomFit
import uz.m1.v5.kernel.kids.math.Shape
import uz.m1.v5.kernel.kids.math.StandSelector
import uz.m1.v5.kernel.kids.math.Stars
import uz.m1.v5.kernel.kids.math.Topic
import uz.m1.v5.kernel.kids.math.Tutor
import uz.m1.v5.kernel.kids.math.Validator
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.konter.ArBackend
import uz.m1.v5.konter.Joystick
import uz.m1.v5.konter.Sfx
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.tennis.TennisSurface
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/**
 * VIRTUAL MATH WORLD 3D — bitta mini-o'yin. Uch rejim:
 *  - AR: savol sahnasi va javob joylari haqiqiy xona poliga qo'yiladi, bola yurib borib to'g'ri javob ustida turadi;
 *  - 3D olam: joystik bilan qahramon yuradi (olamga mos manzara);
 *  - joyda turib: harakatsiz, bosish yoki ovoz bilan (kichik xona, nogironlik, xavfsizlik).
 * Har rejimda bosish va ovoz bilan ham javob berish mumkin. Yolg'iz, robot do'st bilan, bir telefonda navbat bilan yoki onlayn.
 */
class MathGameScreen(host: MainActivity, private val cfg: MathConfig) : Screen(host) {
    override val title = cfg.game.title
    override val handCursor = false
    override val showHandSkin = false
    override val ownsCamera: Boolean get() = ar != null
    override val edgeToEdge = true

    private enum class St { SAFETY, PLACING, INTRO, PLAY, FEEDBACK, RESULTS, TIMEUP }

    private class Player(val name: String, val color: Int, val robo: Boolean) {
        var correct = 0; var total = 0
    }

    private val main = Handler(Looper.getMainLooper())
    private val room = (cfg.mode as? PlayMode.Online)?.room
    private val online = room != null
    private val settings = MathStore.settings(host)
    private val learner = MathStore.learner(host)
    private var kind = cfg.kind
    private val rnd = Random(cfg.seed xor System.nanoTime())

    private val players: List<Player> = when {
        cfg.mode is PlayMode.Local -> (1..(cfg.mode as PlayMode.Local).players).map { Player("$it-o'yinchi", MathComposer.PAD_COLORS[(it - 1) % 8], false) }
        cfg.robo > 0 -> listOf(Player("Sen", Pal.BLUE, false), Player("🤖 Robo", Pal.SILVER, true))
        else -> listOf(Player(if (online) NetHub.myName.take(10) else "Sen", Pal.BLUE, false))
    }
    /** Onlayn o'yinchilar: id → [javob bergani, to'g'ri]. */
    private val remote = LinkedHashMap<String, IntArray>()
    private var turn = 0

    // ---------- Render ----------
    private val gl = MathGl()
    private val labels = LabelMaker(gl)
    private val comp = MathComposer(labels)
    private var surface: TennisSurface? = null
    private var ar: ArBackend? = null
    private var sfx: Sfx? = null
    private lateinit var root: FrameLayout
    private lateinit var hud: MathHud
    private lateinit var touch: MathTouch
    private var joy: Joystick? = null
    private lateinit var controls: LinearLayout
    private lateinit var answers: LinearLayout
    private lateinit var answersScroll: HorizontalScrollView
    private var panel: View? = null
    private val view = FloatArray(16)
    private val invVp = FloatArray(16)
    private val tmpV = FloatArray(16)

    // ---------- O'yin holati ----------
    private var st = St.INTRO
    private var stUntil = 0L
    private var paused = false
    private var session = MathSession(cfg.game, cfg.level, cfg.seed, cfg.count, adaptive = !online)
    private var shown: Question = session.current
    private var layout = PlayLayout(4, 1f, cfg.kind == PlayKind.STATIONARY)
    private var scale = 1f
    private var anchor: PlayAnchor? = null
    private var tentative: PlayAnchor? = null
    private var obstacles: List<RoomFit.Poly> = emptyList()
    private var selector = StandSelector()
    private var guardUntil = 0L
    private var qStart = 0L
    private var hints = 0
    private var buildValue = 0
    private var revealT = 0f
    private var fbChosen = -1
    private var fbCorrectPad = -1
    private var fbCorrect = false
    private val padFlash = LongArray(16)
    private var arStart = 0L
    private var lastMs = 0L
    private var playSeconds = 0f
    private val results = ArrayList<Boolean>()
    private val myAttempts = ArrayList<Attempt>()
    private var lastMgo = 0L
    private var lastWarn = 0L
    private var prevBody: FloatArray? = null

    // Qahramon va robot.
    private val child = Avatar.child(cfg.game.world.color).also { it.z = 0.35f }
    private val robo = Avatar.robot().also { it.visible = cfg.robo > 0 }
    private var camYaw = 0f
    private val eye = floatArrayOf(0f, 3.3f, 2.65f)
    private var roboTarget = -1
    private var roboValue = 0
    private var roboThinkUntil = 0L
    private var roboArrive = 0L

    private val world get() = cfg.game.world
    private val isAr get() = kind == PlayKind.AR && ar != null
    private val me get() = players[turn]
    private val myTurn get() = !me.robo

    // =====================================================================
    // Ko'rinish
    // =====================================================================

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        touch = MathTouch(h).apply { onTap = { x, y -> onTap(x, y) } }
        root.addView(touch, FrameLayout.LayoutParams(-1, -1))
        hud = MathHud(h)
        root.addView(hud, FrameLayout.LayoutParams(-1, -1))
        joy = Joystick(h).also { root.addView(it, FrameLayout.LayoutParams(-1, -1)) }

        val bottom = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        answers = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        answersScroll = HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(answers); visibility = View.GONE }
        bottom.addView(answersScroll, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = h.dp(8) })
        controls = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        bottom.addView(controls, LinearLayout.LayoutParams(-2, -2))
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = h.dp(14) })
        bottom.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> hud.bottomReserve = v.height + h.dp(14) }
        return root
    }

    override fun onInsets(safe: android.graphics.Rect) {
        hud.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        panel?.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    }

    override fun onShown() {
        room?.let { r -> r.onMessage = { m -> main.post { onNet(m) } } }
        Thread { val s = Sfx(host); main.post { if (::root.isInitialized && root.isAttachedToWindow) sfx = s else s.release() } }.start()
        if (kind == PlayKind.AR && !ArBackend.ready(host)) { host.toast("Bu telefonda ARCore yo'q — 3D olamda o'ynaymiz"); kind = PlayKind.VIRTUAL }
        if (kind == PlayKind.AR && !host.hasCamera) { host.requestCamera(); host.toast("AR uchun kamera ruxsati kerak — hozircha 3D olamda"); kind = PlayKind.VIRTUAL }
        setupRender()
        lastMs = 0L
        if (kind == PlayKind.AR) { if (MathStore.safetyOk(host)) startPlacing() else showSafety() } else startIntro()
    }

    override fun onHidden() {
        releaseRender()
        sfx?.release(); sfx = null
        if (st == St.PLAY || st == St.FEEDBACK || st == St.INTRO) saveTime()
        host.pegasus.speaker.stop()
    }

    override fun onPauseScreen() { ar?.pause(); surface?.onPause() }
    override fun onResumeScreen() { ar?.resume(); surface?.onResume() }

    override fun onBack(): Boolean {
        if (panel != null && st != St.RESULTS && st != St.TIMEUP && st != St.SAFETY) { closePanel(); paused = false; return true }
        if (st == St.PLAY || st == St.FEEDBACK) { showPause(); return true }
        return false
    }

    private fun setupRender() {
        releaseRender()
        if (kind == PlayKind.AR) {
            val b = ArBackend(host, findFloor = true, r3d = gl)
            b.scanning = true
            ar = b
            root.addView(b.view, 0, FrameLayout.LayoutParams(-1, -1))
            b.resume()
            arStart = System.currentTimeMillis()
        } else {
            val s = TennisSurface(host, gl)
            s.fovY = if (kind == PlayKind.STATIONARY) 64f else 60f
            surface = s
            root.addView(s, 0, FrameLayout.LayoutParams(-1, -1))
        }
        joy?.visibility = if (kind == PlayKind.VIRTUAL) View.VISIBLE else View.GONE
        touch.lookEnabled = kind == PlayKind.VIRTUAL
        host.applyTracking()
    }

    private fun releaseRender() {
        ar?.let { it.release(); if (::root.isInitialized) root.removeView(it.view) }; ar = null
        surface?.let { it.onPause(); if (::root.isInitialized) root.removeView(it) }; surface = null
    }

    // =====================================================================
    // Bosqichlar
    // =====================================================================

    private fun showSafety() {
        st = St.SAFETY
        val h = host
        val col = panelColumn()
        col.addView(Ui.label(h, "🛡️ Xavfsiz o'yin", 22f, bold = true))
        col.addView(Ui.label(h, listOf(
            "• Atrofda kamida 2×2 m bo'sh joy bo'lsin: stol, stul, o'yinchoq yo'q.",
            "• Zinapoya, balkon, eshik va oyna yonida o'ynamang.",
            "• Yugurmang — sekin yuring. Telefonni ikki qo'llab ushlang.",
            "• Kattalar yonida bo'lsin.",
            "• O'yin chegaradan chiqsangiz yoki oldinda to'siq bo'lsa ogohlantiradi, lekin hamma narsani ko'ra olmaydi.",
        ).joinToString("\n"), 16f, Palette.text).apply { setPadding(0, h.dp(12), 0, h.dp(16)) })
        col.addView(Ui.button(h, "Tushundim, joyni tanlaymiz") { MathStore.setSafety(h); closePanel(); startPlacing() })
        col.addView(Ui.vspace(h, 10))
        col.addView(Ui.button(h, "AR'siz o'ynash (3D olam)", primary = false) { closePanel(); switchKind(PlayKind.VIRTUAL) })
        showPanel(col)
    }

    private fun startPlacing() {
        st = St.PLACING
        anchor = null; tentative = null
        ar?.scanning = true
        arStart = System.currentTimeMillis()
        setControls(listOf(
            ctrl("✅ Shu yerda boshlash", wide = true) { confirmPlace() },
            ctrl("🖐 Joyda turib") { switchKind(PlayKind.STATIONARY) },
        ))
        say("Telefonni polga qarating. Oldingizda bo'sh joy bo'lsin.")
    }

    /** Qayta joylash: joy tanlangandan keyin shu holatga qaytiladi (null — o'yin boshidan). */
    private var resumeAfterPlace: St? = null

    private fun confirmPlace() {
        val t = tentative ?: run { host.toast("Avval polni toping: telefonni pastga qarating"); return }
        anchor = t
        obstacles = ar?.planes?.map { toPoly(it, t) } ?: emptyList()
        ar?.scanning = false
        hud.center = null; hud.centerSub = null
        val back = resumeAfterPlace
        resumeAfterPlace = null
        if (back == null) { startIntro(); return }
        layout = PlayLayout(padCount(shown), scale, false)
        st = back
        selector.reset(); guardUntil = lastMs + 1000
        if (back == St.FEEDBACK) setFeedbackControls() else setPlayControls()
    }

    private fun switchKind(k: PlayKind) {
        kind = k
        if (::root.isInitialized) setupRender()
        if (k == PlayKind.AR) startPlacing() else if (st == St.PLACING || st == St.SAFETY) startIntro() else { layout = PlayLayout(padCount(shown), scale, k == PlayKind.STATIONARY); setPlayControls(); rebuildAnswers() }
    }

    private fun startIntro() {
        st = St.INTRO
        stUntil = lastMs + 2600
        layout = PlayLayout(padCount(shown), scale, kind == PlayKind.STATIONARY)
        hud.title = "${cfg.game.emoji} ${cfg.game.title}"
        hud.question = cfg.game.intro
        hud.turn = when {
            online -> "Onlayn: hamma bir xil savollarni yechadi — jamoa bo'lib!"
            cfg.robo > 0 -> "Robo do'st bilan navbatma-navbat. U adashsa — tushuntiraman."
            players.size > 1 -> "${players.size} kishi navbat bilan. Telefonni navbatdagiga bering."
            else -> null
        }
        hud.center = null
        setPlayControls()
        say(cfg.game.intro)
    }

    private fun padCount(q: Question) = if (q.kind == Kind.BUILD) (q.build?.steps?.size ?: 0) + 1 else q.options.size

    private fun beginQuestion() {
        shown = session.current
        buildValue = shown.build?.start ?: 0
        hints = 0; revealT = 0f
        fbChosen = -1; fbCorrectPad = -1
        layout = PlayLayout(padCount(shown), scale, kind == PlayKind.STATIONARY)
        selector.reset()
        guardUntil = lastMs + 1400
        qStart = lastMs
        st = St.PLAY
        hud.hint = null; hud.center = null
        if (players.size > 1 && !me.robo && kind == PlayKind.VIRTUAL) { child.x = 0f; child.z = 0.35f; child.yaw = 0f; camYaw = 0f }
        child.colors[0] = Avatar.rgb(me.color.takeIf { !me.robo } ?: Pal.BLUE)
        updateHud()
        setPlayControls()
        rebuildAnswers()
        val prefix = when {
            me.robo -> "Robo navbati. "
            players.size > 1 -> "${me.name} navbati. "
            else -> ""
        }
        say(prefix + shown.speech)
        if (me.robo) planRobo()
    }

    private fun updateHud() {
        val q = shown
        hud.title = "${cfg.game.emoji} ${cfg.game.title}  ·  ${minOf(session.index + 1, session.count)}/${session.count}  ·  ${q.level}-daraja"
        hud.question = q.text
        hud.turn = when {
            st == St.PLAY && me.robo -> if (lastMs < roboThinkUntil) "🤖 Robo o'ylayapti…" else "🤖 Robo javob tanladi"
            players.size > 1 -> "Navbat: ${me.name}"
            online -> "Jamoa: ${teamCorrect()} ta to'g'ri"
            else -> null
        }
        hud.dots = (0 until session.count).map { results.getOrNull(it) }
        hud.current = session.index
        hud.chips = chips()
    }

    private fun teamCorrect() = players.sumOf { it.correct } + remote.values.sumOf { it[1] }

    private fun chips(): List<MathHud.Chip> = when {
        online -> listOf(MathHud.Chip(players[0].name, "${players[0].correct}/${players[0].total}", Pal.BLUE, true)) +
            remote.entries.mapIndexed { i, (id, v) -> MathHud.Chip(room!!.name(id).take(10), "${v[1]}/${v[0]}", MathComposer.PAD_COLORS[(i + 1) % 8], false) }
        players.size > 1 -> players.mapIndexed { i, p -> MathHud.Chip(p.name, "${p.correct}/${p.total}", p.color, i == turn && st != St.RESULTS) }
        else -> emptyList()
    }

    // =====================================================================
    // Har kadr
    // =====================================================================

    override fun onVsync(nowMs: Long) {
        if (!::root.isInitialized) return
        val dt = if (lastMs == 0L) 0.016f else ((nowMs - lastMs) / 1000f).coerceIn(0f, 0.05f)
        if (lastMs == 0L && st == St.INTRO) stUntil = nowMs + 2600
        lastMs = nowMs
        if (paused) {
            val shift = (dt * 1000).toLong()
            stUntil += shift; qStart += shift; guardUntil += shift; roboThinkUntil += shift; roboArrive += shift
        } else comp.time += dt

        when (st) {
            St.PLACING -> placingStep(nowMs)
            St.INTRO -> if (!paused && nowMs >= stUntil) beginQuestion()
            St.PLAY -> if (!paused) playStep(nowMs, dt)
            St.FEEDBACK -> if (!paused) {
                revealT = (revealT + dt * 2f).coerceAtMost(1f)
                if (nowMs >= stUntil) afterFeedback()
            }
            else -> {}
        }
        if (!paused && (st == St.PLAY || st == St.FEEDBACK)) playSeconds += dt
        if (st != St.PLACING && st != St.SAFETY) safety(nowMs, dt)
        if (kind == PlayKind.VIRTUAL) moveChild(dt)
        roboStep(nowMs, dt)
        if (online && room!!.isHost && st != St.RESULTS && nowMs - lastMgo > 4000) { lastMgo = nowMs; sendMgo() }
        publish(dt)
        hud.invalidate()
    }

    private fun placingStep(now: Long) {
        val b = ar ?: return
        val ps = b.pose
        if (!ps.ok) { hud.center = b.status; hud.centerSub = null; hud.centerColor = Color.WHITE; return }
        val floor = b.floorY ?: if (System.currentTimeMillis() - arStart > 7000) ps.real.y - 1.2f else null
        if (floor == null) { hud.center = "Polga qarating…"; hud.centerSub = "Telefonni sekin aylantiring — pol topilsin"; hud.centerColor = Color.WHITE; return }
        val f = ps.axes.forward
        val l = hypot(f.x, f.z).coerceAtLeast(1e-3f)
        val ox = ps.real.x - f.x / l * 0.22f; val oz = ps.real.z - f.z / l * 0.22f
        val t = PlayAnchor(ox, oz, ps.axes.yaw, floor)
        tentative = t
        val polys = b.planes.map { toPoly(it, t) }
        val depth = RoomFit.depthAhead(polys)
        val width = RoomFit.widthAt(polys, -1.1f)
        val target = (RoomFit.scale(depth, width) * 20).toInt() / 20f
        scale += (target - scale) * 0.08f
        if (abs(scale - layout.scale) > 0.03f || layout.count != 4) layout = PlayLayout(4, scale, false)
        hud.center = "Joy shu yerda"
        hud.centerSub = (if (depth != null) "Oldingizda bo'sh joy ~${"%.1f".format(depth)} m. " else "Joy o'lchanmoqda… ") +
            "Sahna va javob joylari ko'rinib turibdi. Joy yaxshi bo'lsa — «Shu yerda boshlash»."
        hud.centerColor = Palette.good
    }

    private fun toPoly(p: uz.m1.v5.kernel.konter.RoomScan.Plane, a: PlayAnchor): RoomFit.Poly {
        val xz = FloatArray(p.pts.size)
        for (i in 0 until p.pts.size / 2) { val rx = p.pts[i * 2]; val rz = p.pts[i * 2 + 1]; xz[i * 2] = a.x(rx, rz); xz[i * 2 + 1] = a.z(rx, rz) }
        return RoomFit.Poly(p.vertical, a.y(p.y), xz)
    }

    /** Bolaning gavdasi qayerda (o'yin maydonida): AR — telefon ortidan, 3D — qahramon. */
    private fun bodyPos(): FloatArray? {
        if (kind == PlayKind.VIRTUAL) return floatArrayOf(child.x, child.z)
        if (!isAr) return null
        val a = anchor ?: return null
        val ps = ar!!.pose
        if (!ps.ok) return null
        val f = ps.axes.forward
        val l = hypot(f.x, f.z).coerceAtLeast(1e-3f)
        val bx = ps.real.x - f.x / l * 0.22f; val bz = ps.real.z - f.z / l * 0.22f
        return floatArrayOf(a.x(bx, bz), a.z(bx, bz))
    }

    private fun playStep(now: Long, dt: Float) {
        if (myTurn && now >= guardUntil) {
            bodyPos()?.let { p ->
                val i = selector.update(layout, p[0], p[1], now)
                if (i >= 0) onPad(i, turn)
            }
        }
        if (me.robo) hud.turn = if (now < roboThinkUntil) "🤖 Robo o'ylayapti…" else "🤖 Robo javob tanladi"
    }

    /** AR xavfsizligi: maydondan chiqish, to'siq, yugurish, kuzatuv yo'qolishi. */
    private fun safety(now: Long, dt: Float) {
        if (!isAr) { hud.warn = null; return }
        val ps = ar!!.pose
        var w: String? = null
        if (!ps.ok) w = "Kuzatuv yo'qoldi — to'xtang va telefonni sekin atrofga qarating"
        else {
            val p = bodyPos()
            if (p != null) {
                val prev = prevBody
                if (prev != null) {
                    val sp = hypot(p[0] - prev[0], p[1] - prev[1]) / dt.coerceAtLeast(0.008f)
                    if (sp > 2.2f && sp < 12f) w = "Yugurmang — sekin yuring"
                }
                prevBody = p
                val far = hypot(p[0], p[1] - layout.padZ(0) * 0.5f) > layout.radius + 1.1f
                if (far) w = "O'yin maydonidan chiqdingiz — orqaga qayting"
                for (o in obstacles) if (o.vertical || o.y in 0.2f..1.4f) {
                    if (near(o, p[0], p[1])) { w = "Ehtiyot bo'ling: yaqinda to'siq bor!"; break }
                }
            }
        }
        if (w != null && hud.warn == null && now - lastWarn > 2500) { lastWarn = now; sfx?.play(Sfx.S.BEEP, 0.6f, pitch = 0.7f) }
        hud.warn = w
    }

    private fun near(o: RoomFit.Poly, x: Float, z: Float): Boolean {
        if (!o.vertical) return RoomFit.inside(x, z, o.xz)
        val n = o.xz.size / 2
        for (i in 0 until n) {
            val ax = o.xz[i * 2]; val az = o.xz[i * 2 + 1]; val bx = o.xz[((i + 1) % n) * 2]; val bz = o.xz[((i + 1) % n) * 2 + 1]
            val dx = bx - ax; val dz = bz - az; val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-9f) 0f else (((x - ax) * dx + (z - az) * dz) / l2).coerceIn(0f, 1f)
            if (hypot(x - (ax + t * dx), z - (az + t * dz)) < 0.4f) return true
        }
        return false
    }

    // ---------- Harakat (3D olam) ----------

    private fun moveChild(dt: Float) {
        val j = joy
        camYaw -= touch.takeX() * 0.006f
        touch.takeY()
        var sx = j?.stickX ?: 0f; var sy = j?.stickY ?: 0f
        if (paused || st == St.RESULTS || st == St.TIMEUP) { sx = 0f; sy = 0f }
        val fx = -sin(camYaw); val fz = -cos(camYaw)
        val rx = cos(camYaw); val rz = -sin(camYaw)
        val mag = hypot(sx, sy).coerceAtMost(1f)
        val vx = (rx * sx + fx * sy) * 1.5f; val vz = (rz * sx + fz * sy) * 1.5f
        child.x += vx * dt; child.z += vz * dt
        val sc = layout.scale
        child.x = child.x.coerceIn(-2.4f * sc, 2.4f * sc)
        child.z = child.z.coerceIn(layout.stageZ + 0.55f * sc + 0.22f, 1.6f)
        child.speed = child.speed + (mag * 1.5f - child.speed) * (dt * 10f).coerceAtMost(1f)
        if (mag > 0.05f) {
            val want = atan2(-vx, -vz)
            var d = want - child.yaw
            while (d > Math.PI) d -= (2 * Math.PI).toFloat(); while (d < -Math.PI) d += (2 * Math.PI).toFloat()
            child.yaw += d * (dt * 10f).coerceAtMost(1f)
        }
    }

    // ---------- Robot do'st ----------

    private fun roboHome() = floatArrayOf(layout.radius * 0.95f + 0.45f, 0.25f)

    private fun planRobo() {
        val q = shown
        val p = when (cfg.robo) { 1 -> 0.6; 2 -> 0.75; else -> 0.9 }
        val right = rnd.nextDouble() < p
        if (q.kind == Kind.BUILD) {
            roboTarget = padCount(q) - 1
            roboValue = if (right) q.answer else q.answer + listOf(1, -1, 10, -10).filter { q.answer + it >= 0 }.random(rnd)
        } else {
            val ok = q.options.indexOfFirst { it.value in q.accepted }.coerceAtLeast(0)
            val wrong = q.options.indices.filter { q.options[it].value !in q.accepted }
            roboTarget = if (right || wrong.isEmpty()) ok else wrong.random(rnd)
            roboValue = q.options[roboTarget].value
        }
        roboThinkUntil = lastMs + 1800 + rnd.nextLong(1400)
        roboArrive = 0L
    }

    private fun roboStep(now: Long, dt: Float) {
        if (!robo.visible) return
        val active = st == St.PLAY && me.robo && !paused
        val (tx, tz) = if (active && now >= roboThinkUntil && roboTarget >= 0) layout.padX(roboTarget) to layout.padZ(roboTarget) else roboHome().let { it[0] to it[1] }
        val dx = tx - robo.x; val dz = tz - robo.z
        val d = hypot(dx, dz)
        if (d > 0.04f) {
            val sp = minOf(1.1f, d * 3f)
            robo.x += dx / d * sp * dt; robo.z += dz / d * sp * dt
            robo.speed = sp
            robo.yaw = atan2(-dx, -dz)
        } else {
            robo.speed = 0f
            if (active && now >= roboThinkUntil) {
                if (roboArrive == 0L) roboArrive = now
                if (now - roboArrive > 500) {
                    roboArrive = Long.MAX_VALUE / 2
                    if (shown.kind == Kind.BUILD) { buildValue = roboValue; submit(roboValue, turn, roboTarget) } else onPad(roboTarget, turn)
                }
            } else robo.yaw += (atan2(-(0f - robo.x), -(layout.stageZ - robo.z)) - robo.yaw) * (dt * 4f).coerceAtMost(1f)
        }
    }

    // =====================================================================
    // Javob
    // =====================================================================

    private fun onPad(i: Int, who: Int) {
        if (st != St.PLAY || i < 0 || i >= padCount(shown)) return
        if (who != turn) return
        val q = shown
        if (q.kind == Kind.BUILD) {
            val b = q.build!!
            if (i < b.steps.size) {
                buildValue = b.apply(buildValue, b.steps[i].first)
                padFlash[i] = lastMs
                sfx?.play(Sfx.S.CLICK, 0.7f)
                selector = StandSelector() // turgan joyda qolsa qadam takrorlanadi
                return
            }
            submit(buildValue, who, i)
        } else submit(q.options[i].value, who, i)
    }

    private fun submit(value: Int, who: Int, pad: Int) {
        if (st != St.PLAY) return
        val q = shown
        val p = players[who]
        val ms = lastMs - qStart
        val out = session.answer(value, if (p.robo) 0 else hints, ms, adapt = !p.robo)
        val att = session.attempts.last()
        if (!p.robo) {
            myAttempts += att
            if (cfg.mode !is PlayMode.Local) learner.record(att)
        }
        p.total++; if (out.correct) p.correct++
        results += out.correct
        fbChosen = pad; fbCorrect = out.correct
        fbCorrectPad = if (q.kind == Kind.BUILD) padCount(q) - 1 else q.options.indexOfFirst { it.value in q.accepted }
        st = St.FEEDBACK
        revealT = 0f
        hud.hint = null
        val who2 = if (p.robo) "Robo: " else if (players.size > 1) "${p.name}: " else ""
        hud.center = if (out.correct) "✓ ${who2}To'g'ri!" else "✗ ${who2}To'g'ri javob — ${q.answerLabel}"
        hud.centerColor = if (out.correct) Palette.good else Palette.warn
        hud.centerSub = if (settings.subtitles) out.feedback else null
        if (out.correct) {
            sfx?.play(Sfx.S.CHEER, 0.45f); sfx?.play(Sfx.S.PING, 0.6f, pitch = 1.3f)
            val px = if (pad in 0 until layout.count) layout.padX(pad) else 0f
            val pz = if (pad in 0 until layout.count) layout.padZ(pad) else layout.stageZ
            comp.burst(px, 0.35f, pz, 46, intArrayOf(Pal.YELLOW, Pal.GOLD, Pal.GREEN, Pal.PINK, Pal.WHITE), rnd)
            comp.burst(0f, 0.9f * layout.scale, layout.stageZ, 30, intArrayOf(Pal.YELLOW, Pal.BLUE, Pal.ORANGE), rnd)
        } else sfx?.play(Sfx.S.BEEP, 0.5f, pitch = 0.55f)
        val said = if (q.kind == Kind.BUILD) (if (q.build?.clock == true) Clock.speech(value) else MathWords.words(value)) else q.options.getOrNull(pad)?.speech ?: "$value"
        say((if (p.robo) "Robo javobi: $said. " else "") + out.feedback)
        val len = out.feedback.length
        stUntil = lastMs + if (out.correct) (2300L + len * 25L).coerceAtMost(4200L) else (4200L + len * 45L).coerceAtMost(9000L)
        updateHud()
        setFeedbackControls()
        rebuildAnswers()
        if (online) room!!.send(Msg("mans", NetHub.myId, mapOf("d" to "${players[0].total}", "c" to "${players[0].correct}", "ok" to if (out.correct) "1" else "0")))
    }

    private fun afterFeedback() {
        if (session.done) { showResults(); return }
        if (timeIsUp()) { showTimeUp(); return }
        if (players.size > 1) turn = (turn + 1) % players.size
        beginQuestion()
    }

    private fun timeIsUp() = MathStore.secondsLeft(host) - playSeconds.toInt() <= 0

    private fun hint() {
        if (st != St.PLAY || !myTurn) return
        val h = Tutor.hint(shown, hints)
        if (h == null) { hud.hint = "Boshqa maslahat yo'q. Javoblarni birma-bir tekshirib ko'ring."; return }
        hints++
        hud.hint = h
        say(h)
    }

    // ---------- Bosish va ovoz ----------

    private fun onTap(x: Float, y: Float) {
        when (st) {
            St.FEEDBACK -> stUntil = minOf(stUntil, lastMs + 250)
            St.PLAY -> if (myTurn) rayPad(x, y)?.let { onPad(it, turn) }
            St.PLACING -> confirmPlace()
            else -> {}
        }
    }

    /** Ekrandagi nuqta → 3D nur → javob joyi. */
    private fun rayPad(x: Float, y: Float): Int? {
        val w = root.width.toFloat(); val h = root.height.toFloat()
        if (w <= 0 || h <= 0) return null
        val nx = x / w * 2f - 1f; val ny = 1f - y / h * 2f
        Matrix.multiplyMM(tmpV, 0, gl.lastProj, 0, gl.lastView, 0)
        if (!Matrix.invertM(invVp, 0, tmpV, 0)) return null
        val a = floatArrayOf(nx, ny, -1f, 1f); val b = floatArrayOf(nx, ny, 1f, 1f)
        val pa = FloatArray(4); val pb = FloatArray(4)
        Matrix.multiplyMV(pa, 0, invVp, 0, a, 0); Matrix.multiplyMV(pb, 0, invVp, 0, b, 0)
        val ox = pa[0] / pa[3]; val oy = pa[1] / pa[3]; val oz = pa[2] / pa[3]
        val dx = pb[0] / pb[3] - ox; val dy = pb[1] / pb[3] - oy; val dz = pb[2] / pb[3] - oz
        val l = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
        val i = layout.rayPad(ox, oy, oz, dx / l, dy / l, dz / l, if (shown.padStyle == PadStyle.GATE) 1.7f * layout.scale else 0.8f * layout.scale)
        return i.takeIf { it >= 0 }
    }

    override fun onCommand(c: Command): String? {
        val heard = c.heard.ifBlank { c.text }
        if (c.intent == Intent.RESTART) {
            if (online && !room!!.isHost) return "Yangi o'yinni xona egasi boshlaydi."
            restart(cfg.seed + rnd.nextLong(1_000_000)); return "Qaytadan boshladik."
        }
        if (st != St.PLAY || !myTurn) return null
        if (Regex("maslahat|yordam|bilmayman").containsMatchIn(heard.lowercase())) { hint(); return "" }
        if (Regex("takrorla|qayta ayt|savol").containsMatchIn(heard.lowercase())) { say(shown.speech); return "" }
        val v = Validator.voice(shown, heard)
        if (v == null) return if (c.intent == Intent.UNKNOWN) "Javobni tushunmadim. Javobni aniq ayting yoki ustiga boring." else null
        val q = shown
        if (q.kind == Kind.BUILD) { buildValue = v; submit(v, turn, padCount(q) - 1) }
        else {
            val i = q.options.indexOfFirst { it.value == v }
            if (i >= 0) onPad(i, turn) else submit(v, turn, -1)
        }
        return ""
    }

    private fun say(s: String) { if (settings.voice) host.pegasus.speaker.say(s) }

    // =====================================================================
    // Kadr
    // =====================================================================

    private fun publish(dt: Float) {
        val f = gl.frames.begin()
        f.time = comp.time
        if (isAr) {
            f.ar = true
            val a = if (st == St.PLACING) tentative else anchor
            f.anchor = a; f.pose = ar!!.pose
            val ps = ar!!.pose
            if (a != null) { comp.camX = a.x(ps.real.x, ps.real.z); comp.camY = a.y(ps.real.y); comp.camZ = a.z(ps.real.x, ps.real.z) }
            comp.sky(f, world)
        } else {
            f.ar = false
            camera()
            System.arraycopy(view, 0, f.view, 0, 16)
            comp.world(f, world)
        }
        val placing = st == St.PLACING || st == St.SAFETY
        if (placing) {
            if (!isAr || tentative != null) {
                comp.platform(f, layout, platformColor(), 0.55f)
                for (i in 0 until layout.count) comp.pad(f, layout, i, MathComposer.PadLook(MathComposer.PAD_COLORS[i % 8], "", emptyList(), 0, 0f, 0, 0.55f))
            }
            gl.frames.publish(); return
        }
        comp.platform(f, layout, platformColor())
        val q = shown
        val clock = if (q.kind == Kind.BUILD && q.build?.clock == true) buildValue else null
        val show = st == St.PLAY || st == St.FEEDBACK || st == St.RESULTS || st == St.TIMEUP
        if (show) {
            comp.stage(f, layout, q.scene, if (st == St.FEEDBACK || st == St.RESULTS) revealT else 0f, clock)
            if (q.kind == Kind.BUILD && st != St.INTRO) buildExtras(f, q)
            pads(f, q)
        }
        comp.avatar(f, robo, dt)
        if (kind == PlayKind.VIRTUAL) comp.avatar(f, child, dt)
        comp.sparks(f, dt)
        gl.frames.publish()
    }

    private fun platformColor() = MathComposer.mix(world.color, Pal.WHITE, 0.55f)

    /** Qurish rejimi: hozirgi son bloklarda (yoki soat) va yozuvda. */
    private fun buildExtras(f: MFrame, q: Question) {
        val b = q.build ?: return
        val items = ArrayList<Item>()
        if (b.clock) items += Item(Shape.TEXT, 0.75f, 0.95f, 0.1f, 0.16f, Pal.GREEN, Clock.label(buildValue))
        else {
            if (!(st == St.FEEDBACK && fbCorrect)) items += BuildView.blocks(buildValue).map { it.copy(z = it.z + 0.28f) }
            items += Item(Shape.TEXT, 0.95f, 0.45f, 0.15f, 0.2f, Pal.GREEN, "$buildValue")
        }
        comp.stage(f, layout, items, 1f)
    }

    private fun pads(f: MFrame, q: Question) {
        val style = when (q.padStyle) { PadStyle.GATE -> 1; PadStyle.TILE -> 2; else -> 0 }
        val showLabel = q.topic != Topic.SHAPES2D && q.topic != Topic.SHAPES3D
        for (i in 0 until minOf(layout.count, padCount(q))) {
            val state = when {
                st != St.FEEDBACK -> 0
                i == fbChosen -> if (fbCorrect) 1 else 2
                i == fbCorrectPad && !fbCorrect -> 3
                else -> 0
            }
            val progress = if (st == St.PLAY && selector.pad == i && myTurn) selector.progress
                else if (lastMs - padFlash[i] < 300) 1f - (lastMs - padFlash[i]) / 300f else 0f
            val dim = if (st == St.FEEDBACK && state == 0) 0.45f else 1f
            val look = if (q.kind == Kind.BUILD) {
                val b = q.build!!
                if (i < b.steps.size) {
                    val (step, lbl) = b.steps[i]
                    MathComposer.PadLook(if (step > 0) Pal.GREEN else Pal.RED, lbl, listOfNotNull(BuildView.stepItem(step, b.clock)), style, progress, state, dim)
                } else MathComposer.PadLook(Pal.GOLD, "✓", emptyList(), style, progress, state, dim)
            } else {
                val o = q.options[i]
                MathComposer.PadLook(MathComposer.PAD_COLORS[i % 8], o.label, o.items, style, progress, state, dim, showLabel)
            }
            comp.pad(f, layout, i, look)
        }
    }

    private fun camera() {
        val sc = layout.scale
        val aspect = surface?.aspect ?: 0.5f
        val tall = aspect < 0.8f
        if (kind == PlayKind.STATIONARY) {
            val fov = Math.toRadians(64.0 / 2).toFloat()
            val hf = atan2(tan(fov) * aspect, 1f)
            val need = (1.25f * sc) / tan(hf)
            val ez = (layout.stageZ + need * 0.82f).coerceAtLeast(1.2f)
            val ey = if (tall) 2.3f * sc + 0.6f else 1.5f
            eye[0] = 0f; eye[1] = ey; eye[2] = ez
            Matrix.setLookAtM(view, 0, 0f, ey, ez, 0f, 0.35f * sc, layout.stageZ * 0.62f, 0f, 1f, 0f)
        } else {
            // Uchinchi shaxs, yuqoridan ~40°: qahramon pastda, javob joylari va sahna uning oldida (qahramon ularni to'smaydi).
            val fx = -sin(camYaw); val fz = -cos(camYaw)
            val back = if (tall) 2.3f else 2.2f; val up = if (tall) 3.3f else 2.4f; val ahead = if (tall) 1.9f else 1.6f
            val tx = child.x - fx * back; val ty = up; val tz = child.z - fz * back
            val k = 0.12f
            eye[0] += (tx - eye[0]) * k; eye[1] += (ty - eye[1]) * k; eye[2] += (tz - eye[2]) * k
            Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], child.x + fx * ahead, 0.2f, child.z + fz * ahead, 0f, 1f, 0f)
        }
        comp.camX = eye[0]; comp.camY = eye[1]; comp.camZ = eye[2]
    }

    // =====================================================================
    // Tugmalar va panellar
    // =====================================================================

    private fun ctrl(text: String, wide: Boolean = false, onClick: () -> Unit) = TextView(host).apply {
        this.text = text; textSize = if (wide) 16f else 20f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        minHeight = host.dp(54); minWidth = host.dp(54)
        setPadding(host.dp(if (wide) 20 else 12), 0, host.dp(if (wide) 20 else 12), 0)
        background = pressable(0xCC1B2333.toInt(), host.dp(27f), host.dp(1), 0x55FFFFFF)
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun setControls(views: List<View>) {
        controls.removeAllViews()
        for (v in views) controls.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginStart = host.dp(5); marginEnd = host.dp(5) })
    }

    private fun setPlayControls() {
        val list = arrayListOf<View>(
            ctrl("🔊") { say(shown.speech) },
            ctrl("💡") { hint() },
            ctrl("🎤") { host.pegasus.tap() },
        )
        if (kind == PlayKind.AR) list += ctrl("🎯") { startPlacingAgain() }
        list += ctrl("⏸") { showPause() }
        setControls(list)
    }

    private fun startPlacingAgain() {
        if (!isAr) return
        paused = false
        resumeAfterPlace = if (st == St.FEEDBACK || st == St.PLAY) st else null
        anchor = null; tentative = null
        ar?.scanning = true; arStart = System.currentTimeMillis()
        st = St.PLACING
        setControls(listOf(ctrl("✅ Shu yerda", wide = true) { confirmPlace() }))
    }

    private fun setFeedbackControls() {
        setControls(listOf(ctrl("Keyingisi ▶", wide = true) { stUntil = minOf(stUntil, lastMs) }, ctrl("⏸") { showPause() }))
    }

    /** Joyda turib rejimi (yoki istalgan rejim) uchun pastdagi javob tugmalari. */
    private fun rebuildAnswers() {
        answers.removeAllViews()
        val show = st == St.PLAY && myTurn && (kind == PlayKind.STATIONARY)
        answersScroll.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) return
        val q = shown
        val showLabel = q.topic != Topic.SHAPES2D && q.topic != Topic.SHAPES3D
        val n = padCount(q)
        for (i in 0 until n) {
            val (label, color) = if (q.kind == Kind.BUILD) {
                val b = q.build!!
                if (i < b.steps.size) b.steps[i].second to (if (b.steps[i].first > 0) Pal.GREEN else Pal.RED) else "✓ Tayyor" to Pal.GOLD
            } else {
                val o = q.options[i]
                (if (o.items.isEmpty() || showLabel) o.label else "${i + 1}") to MathComposer.PAD_COLORS[i % 8]
            }
            answers.addView(TextView(host).apply {
                text = label; textSize = if (label.length > 12) 14f else 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                minHeight = host.dp(56); minWidth = host.dp(64); maxWidth = host.dp(220)
                setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(6))
                background = pressable(color, host.dp(18f), host.dp(2), 0x66FFFFFF)
                isClickable = true; setOnClickListener { onPad(i, turn) }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = host.dp(4); marginEnd = host.dp(4) })
        }
    }

    private fun panelColumn() = LinearLayout(host).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(host.dp(22), host.dp(22), host.dp(22), host.dp(22))
        background = rounded(0xF2141B28.toInt(), host.dp(24f), host.dp(1), Palette.line)
    }

    private fun showPanel(content: View) {
        closePanel()
        val wrap = FrameLayout(host).apply {
            setBackgroundColor(0x99000000.toInt()); isClickable = true
            val sv = ScrollView(host).apply { addView(content); isFillViewport = false }
            addView(sv, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply { val m = host.dp(18); setMargins(m, m, m, m) })
        }
        panel = wrap
        root.addView(wrap, FrameLayout.LayoutParams(-1, -1))
    }

    private fun closePanel() { panel?.let { root.removeView(it) }; panel = null }

    private fun showPause() {
        if (st == St.RESULTS || st == St.TIMEUP) return
        paused = true
        val h = host
        val col = panelColumn()
        col.addView(Ui.label(h, "⏸ Pauza", 22f, bold = true))
        col.addView(Ui.vspace(h, 14))
        col.addView(Ui.button(h, "Davom etish") { paused = false; closePanel() })
        col.addView(Ui.vspace(h, 8))
        val kinds = PlayKind.entries.filter { it != kind && !(it == PlayKind.AR && (settings.stationaryOnly || !ArBackend.supported(h))) && !(it == PlayKind.VIRTUAL && settings.stationaryOnly) }
        for (k in kinds) { col.addView(Ui.button(h, "Rejim: ${k.title}", primary = false) { paused = false; closePanel(); switchKind(k) }); col.addView(Ui.vspace(h, 8)) }
        col.addView(Ui.button(h, "Qaytadan boshlash", primary = false) { paused = false; closePanel(); restart(cfg.seed + rnd.nextLong(1_000_000)) })
        col.addView(Ui.vspace(h, 8))
        col.addView(Ui.button(h, "Chiqish", primary = false) { saveTime(); st = St.RESULTS; closePanel(); host.back() })
        showPanel(col)
    }

    // =====================================================================
    // Natija
    // =====================================================================

    private fun saveTime() {
        if (playSeconds < 1f) return
        if (st != St.RESULTS) learner.addTime(MathStore.today(), playSeconds.toInt())
        playSeconds = 0f
        MathStore.saveLearner(host)
    }

    private fun showResults() {
        st = St.RESULTS
        hud.center = null; hud.hint = null; hud.warn = null
        answersScroll.visibility = View.GONE
        setControls(emptyList())
        val p0 = players[0]
        val oldLevel = learner.level[cfg.game.num]
        val oldBadges = learner.badges()
        val seconds = playSeconds.toInt(); playSeconds = 0f
        val stars = if (cfg.mode !is PlayMode.Local && p0.total > 0) learner.finish(cfg.game, session.level, p0.correct, p0.total, MathStore.today(), seconds)
            else { learner.addTime(MathStore.today(), seconds); Stars.of(p0.correct, p0.total) }
        MathStore.saveLearner(host)
        val newBadges = learner.badges() - oldBadges.toSet()
        updateHud()
        hud.question = "O'yin tugadi"

        val h = host
        val col = panelColumn()
        col.addView(Ui.label(h, "${cfg.game.emoji} ${cfg.game.title}", 15f, Palette.textDim))
        col.addView(Ui.label(h, "⭐".repeat(stars) + "☆".repeat(3 - stars), 40f).apply { gravity = Gravity.CENTER; setPadding(0, h.dp(8), 0, h.dp(4)) })
        when {
            players.size > 1 -> {
                val team = players.sumOf { it.correct }; val total = players.sumOf { it.total }
                col.addView(Ui.label(h, if (cfg.robo > 0) "Jamoa: $team / $total to'g'ri" else "Natijalar", 20f, bold = true))
                for (p in players) col.addView(Ui.label(h, "${p.name}: ${p.correct} / ${p.total}  ${"⭐".repeat(Stars.of(p.correct, p.total))}", 16f, Palette.text).apply { setPadding(0, h.dp(4), 0, 0) })
            }
            online -> {
                col.addView(Ui.label(h, "Siz: ${p0.correct} / ${p0.total} to'g'ri", 20f, bold = true))
                for ((id, v) in remote) col.addView(Ui.label(h, "${room!!.name(id)}: ${v[1]} / ${v[0]}", 16f, Palette.text))
                col.addView(Ui.label(h, "Jamoa bo'lib: ${teamCorrect()} ta to'g'ri javob!", 16f, Palette.good).apply { setPadding(0, h.dp(6), 0, 0) })
            }
            else -> col.addView(Ui.label(h, "${p0.correct} / ${p0.total} to'g'ri", 20f, bold = true))
        }
        col.addView(Ui.label(h, Tutor.summary(myAttempts), 15f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
        if (cfg.mode !is PlayMode.Local) {
            val nl = learner.level[cfg.game.num]
            val line = when { nl > oldLevel && oldLevel > 0 -> "Daraja oshdi: $oldLevel → $nl 🚀"; nl < oldLevel -> "Keyingi safar $nl-darajadan davom etamiz."; else -> "Daraja: $nl" }
            col.addView(Ui.label(h, line, 15f, Palette.accent).apply { setPadding(0, h.dp(6), 0, 0) })
        }
        for (b in newBadges) col.addView(Ui.label(h, "Yangi nishon: $b", 16f, Palette.warn, bold = true).apply { setPadding(0, h.dp(6), 0, 0) })
        col.addView(Ui.vspace(h, 16))
        if (!online || room!!.isHost) {
            col.addView(Ui.button(h, "Yana o'ynash") { closePanel(); restart(cfg.seed + rnd.nextLong(1_000_000)) })
            col.addView(Ui.vspace(h, 8))
        } else col.addView(Ui.label(h, "Xona egasi yangi o'yinni boshlashini kuting…", 14f, Palette.textDim).apply { setPadding(0, 0, 0, h.dp(8)) })
        col.addView(Ui.button(h, "Boshqa o'yin", primary = false) { host.back() })
        showPanel(col)
        say(if (stars >= 2) "Barakalla! Siz $stars ta yulduz oldingiz." else "Yaxshi urinish! Yana mashq qilamiz.")
        if (newBadges.isNotEmpty()) comp.burst(0f, 1f, layout.stageZ, 80, intArrayOf(Pal.GOLD, Pal.YELLOW, Pal.PINK, Pal.BLUE), rnd)
    }

    private fun showTimeUp() {
        st = St.TIMEUP
        saveTime()
        hud.center = null
        setControls(emptyList()); answersScroll.visibility = View.GONE
        val h = host
        val col = panelColumn()
        col.addView(Ui.label(h, "⏰ Bugungi vaqt tugadi", 22f, bold = true))
        col.addView(Ui.label(h, "Juda yaxshi o'ynadingiz! Endi ko'zlarni dam oldiring, biroz yuguring yoki rasm chizing. Ertaga davom etamiz.", 16f, Palette.text).apply { setPadding(0, h.dp(10), 0, h.dp(16)) })
        col.addView(Ui.button(h, "Chiqish") { host.back() })
        showPanel(col)
        say("Bugungi o'yin vaqti tugadi. Ko'zlaringizga dam bering!")
    }

    private fun restart(seed: Long) {
        if (timeIsUp()) { showTimeUp(); return }
        val lvl = if (online) cfg.level else (if (cfg.mode is PlayMode.Local) session.level else learner.startLevel(cfg.game, settings.age))
        session = MathSession(cfg.game, lvl, seed, cfg.count, adaptive = !online)
        players.forEach { it.correct = 0; it.total = 0 }
        remote.values.forEach { it[0] = 0; it[1] = 0 }
        results.clear(); myAttempts.clear(); turn = 0
        shown = session.current
        closePanel(); paused = false
        if (online && room!!.isHost) { currentSeed = seed; currentLevel = lvl; sendMgo() }
        if (st == St.PLACING) return
        startIntro()
    }

    // ---------- Onlayn ----------

    private var currentSeed = cfg.seed
    private var currentLevel = cfg.level

    private fun sendMgo() {
        room?.send(Msg("mgo", NetHub.myId, mapOf("g" to "${cfg.game.num}", "l" to "$currentLevel", "s" to "$currentSeed", "k" to "${cfg.count}")))
    }

    private fun onNet(m: Msg) {
        val r = room ?: return
        if (m.from == NetHub.myId) return
        when (m.type) {
            "mans" -> {
                val v = remote.getOrPut(m.from) { IntArray(2) }
                v[0] = m["d"]?.toIntOrNull() ?: v[0]; v[1] = m["c"]?.toIntOrNull() ?: v[1]
                updateHud()
                if (m["ok"] == "1") hud.turn = "${r.name(m.from)} to'g'ri topdi! Jamoa: ${teamCorrect()}"
            }
            "mgo" -> {
                if (m.from != r.hostId) return
                val g = m["g"]?.toIntOrNull() ?: return
                val s = m["s"]?.toLongOrNull() ?: return
                if (g != cfg.game.num) {
                    // Xona egasi boshqa o'yinni tanladi.
                    val l = m["l"]?.toIntOrNull() ?: 1
                    host.back()
                    host.open(MathGameScreen(host, cfg.copy(game = GameId.byNum(g), level = l, seed = s, count = m["k"]?.toIntOrNull() ?: cfg.count)))
                    return
                }
                if (s != currentSeed) {
                    currentSeed = s; currentLevel = m["l"]?.toIntOrNull() ?: currentLevel
                    session = MathSession(cfg.game, currentLevel, s, cfg.count, adaptive = false)
                    players.forEach { it.correct = 0; it.total = 0 }; remote.values.forEach { it[0] = 0; it[1] = 0 }
                    results.clear(); myAttempts.clear(); shown = session.current
                    closePanel()
                    if (st != St.PLACING && st != St.SAFETY) startIntro()
                }
            }
        }
    }
}

package uz.m1.v5.tennis

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HandIdx
import uz.m1.v5.kernel.HeadAnalysis
import uz.m1.v5.kernel.HeadParallax
import uz.m1.v5.kernel.OneEuro
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Rig
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.tennis.Ball
import uz.m1.v5.kernel.tennis.BallEvent
import uz.m1.v5.kernel.tennis.Drill
import uz.m1.v5.kernel.tennis.Opponent
import uz.m1.v5.kernel.tennis.PhoneRacket
import uz.m1.v5.kernel.tennis.Physics
import uz.m1.v5.kernel.tennis.Shot
import uz.m1.v5.kernel.tennis.Stages
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TableAnchor
import uz.m1.v5.kernel.tennis.TennisMatch
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.konter.ArBackend
import uz.m1.v5.konter.Sfx
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Stol tennisi (fix 6, docs/v5/prompts/tennis.txt). Uch boshqaruv:
 *  - AR: orqa kamera, stol xonangizda haqiqiy o'lchamda (2.74 × 1.525 m, 76 sm), telefon — raketka (ARCore 6DoF joyi va tezligi);
 *  - Kaft: old kamera, kaftingiz — raketka, bosh harakati bilan stolga boshqa burchakdan qaraysiz;
 *  - Barmoq: raketka barmoq ostida.
 * Rejimlar: bosqichli bot (10 raqib), mashq (to'p otuvchi mashina + nishon, moslashuvchan), onlayn (2 o'yinchi, qolganlar tomosha
 * qiladi, g'olib qoladi). Zarba turlari, tezlik, aylanish va murabbiy maslahati — faqat o'lchangan qiymatlardan.
 */
class TennisScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    enum class Input(val label: String, val about: String) {
        AR("AR: telefon — raketka", "Orqa kamera: stol xonangizda haqiqiy o'lchamda paydo bo'ladi. Telefoningiz — raketka: to'p kelganda telefonni unga qarab silting. Stol atrofida yurishingiz mumkin. Oldingizda 3–4 m bo'sh joy kerak."),
        PALM("Kaft (old kamera)", "Telefonni stolga tik qo'ying, 50–70 sm orqaga turing. Kaftingiz — raketka: to'pga qarab tez siltang. Boshingizni qimirlatsangiz, stolga boshqa burchakdan qaraysiz."),
        TOUCH("Barmoq", "Raketka barmog'ingiz ostida: to'p kelganda unga qarab tez suring — zarba kuchli bo'ladi."),
    }

    override val title = "Stol tennisi"
    override val features: Set<Feature> get() = if (active && !watching && input == Input.PALM) setOf(Feature.HAND, Feature.FACE) else emptySet()
    override val handCursor = false
    override val ownsCamera: Boolean get() = active && !watching && input == Input.AR
    override val showHandSkin = false
    override val edgeToEdge = true

    private val room = (mode as? PlayMode.Online)?.room
    private val prefs = host.getSharedPreferences("tennis", 0)
    private val main = Handler(Looper.getMainLooper())
    private var input = runCatching { Input.valueOf(prefs.getString("input", "") ?: "") }.getOrNull() ?: Input.PALM
    private var sameRoom = prefs.getBoolean("sameRoom", false)

    private lateinit var root: FrameLayout
    private lateinit var hud: TennisHud
    private var pauseBtn: TextView? = null
    private var panel: View? = null
    private val gl = TennisGl()
    private var surface: TennisSurface? = null
    private var ar: ArBackend? = null
    private var sfx: Sfx? = null

    // O'yin holati
    private var stage = -1
    private var match: TennisMatch? = null
    private var drill: Drill? = null
    private var watching = false
    private val active get() = match != null || drill != null || watching
    private var paused = false

    // AR
    private var anchor: TableAnchor? = null
    private var placed = false
    private var arStart = 0L
    private var lastStamp = 0L
    private var arPrev: Vec3? = null
    private var arVel = Vec3.ZERO

    // Kaft
    private val parallax = HeadParallax(gain = 1.6f)
    private val fx = OneEuro(2.2f, 6f, 1f); private val fy = OneEuro(2.2f, 6f, 1f); private val fz = OneEuro(1.2f, 2f, 1f)
    @Volatile private var handPos: Vec3? = null
    @Volatile private var handAt = 0L
    @Volatile private var handLatency = 0f
    @Volatile private var handPts: FloatArray? = null
    @Volatile private var frameAspect = 0.75f
    private var handVel = Vec3.ZERO
    private var lastHand: Vec3? = null
    private var lastHandT = 0L
    private var neutralSize = 0f
    private var sizeSamples = 0
    @Volatile private var headEye = Vec3(0f, 0f, 40f)
    @Volatile private var faceAt = 0L

    // Barmoq
    private var touch: FloatArray? = null

    // Raketka (o'yin koordinatasi)
    private var paddle = Vec3(0f, 1f, Table.L + 0.25f)
    private var paddleN = Vec3(0f, 0.12f, -1f)
    private var prevPaddle = paddle
    private var lastVsync = 0L

    // Ko'rinish
    private val viewM = FloatArray(16); private val projM = FloatArray(16); private val vpM = FloatArray(16); private val invVp = FloatArray(16)
    private val trail = ArrayDeque<Vec3>()
    private var flashAge = 1f; private var flashP = Vec3.ZERO
    private val oppRig = Rig(); private val nearRig = Rig()
    private var oppBody: Vec3? = null; private var nearBody: Vec3? = null
    private var oppShown: Vec3? = null; private var oppShownN = Vec3(0f, 0f, 1f)
    private var prevBallV = Vec3.ZERO
    private var lastHitter: TennisMatch.Side? = null
    private var lastReturns = 0; private var lastFeeds = 0

    // Tarmoq
    private var oppTarget: Vec3? = null; private var oppTargetN = Vec3(0f, 0f, 1f)
    private var lastPaddleSent = 0L
    private var recorded = false
    private var rotateScheduled = false
    private var lastRestart = 0L
    // Tomoshabin: kanonik (0-o'rin) koordinatada to'p, raketkalar, hisob.
    private var specBall: Ball? = null
    private val specPad = arrayOfNulls<Vec3>(2); private val specPadShown = arrayOfNulls<Vec3>(2)
    private val specScore = IntArray(2)
    private var specMsg: String? = null; private var specMsgAt = 0L

    // ---------- Ko'rinish ----------

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        hud = TennisHud(h).apply { myName = NetHub.myName.take(10) }
        root.addView(hud, FrameLayout.LayoutParams(-1, -1))
        @SuppressLint("ClickableViewAccessibility")
        hud.setOnTouchListener { v, e -> onTouch(v, e); true }
        pauseBtn = TextView(h).apply {
            text = "II"; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(0x99101722.toInt(), h.dp(22f)); isFakeBoldText()
            setOnClickListener { showPause() }
            contentDescription = "Pauza"
        }
        root.addView(pauseBtn, FrameLayout.LayoutParams(h.dp(44), h.dp(44), Gravity.TOP or Gravity.END).apply { setMargins(0, h.dp(12), h.dp(12), 0) })
        pauseBtn?.visibility = View.GONE
        sfx = runCatching { Sfx(h) }.getOrNull()
        if (room != null) main.post { restartOnline() } else showMenu()
        return root
    }

    private fun TextView.isFakeBoldText() { paint.isFakeBoldText = true }

    override fun onInsets(safe: android.graphics.Rect) {
        hud.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        panel?.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        (pauseBtn?.layoutParams as? FrameLayout.LayoutParams)?.let { it.topMargin = safe.top + host.dp(12); it.rightMargin = safe.right + host.dp(12); pauseBtn?.layoutParams = it }
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { msg -> onNet(msg) }
            r.onSeats = { _ -> if (::root.isInitialized) restartOnline() }
        }
    }

    override fun onHidden() {
        releaseRender()
        sfx?.release(); sfx = null
        match = null; drill = null; watching = false
    }

    override fun onPauseScreen() { ar?.pause(); surface?.onPause() }
    override fun onResumeScreen() { ar?.resume(); surface?.onResume() }

    // ---------- Boshqaruv turi va render ----------

    private val isAr get() = input == Input.AR && !watching && ar != null

    /** Tanlangan boshqaruvga mos render: AR — ARCore ko'rinishi (stol kamera tasviri ustida), boshqalar — virtual zal. */
    private fun setupRender() {
        releaseRender()
        var want = input
        if (want == Input.AR && !watching) {
            when {
                !host.hasCamera -> { host.requestCamera(); host.toast("AR uchun kamera ruxsati kerak — hozircha barmoq bilan"); want = Input.TOUCH }
                !ArBackend.ready(host) -> { host.toast("Bu telefonda ARCore yo'q — kaft rejimi"); want = Input.PALM }
            }
        }
        if (want != input) input = want
        if (input == Input.AR && !watching) {
            val b = ArBackend(host, findFloor = true, r3d = gl)
            ar = b
            root.addView(b.view, 0, FrameLayout.LayoutParams(-1, -1))
            b.resume()
            anchor = null; placed = false; arStart = System.currentTimeMillis(); arPrev = null; lastStamp = 0L
        } else {
            val s = TennisSurface(host, gl)
            surface = s
            root.addView(s, 0, FrameLayout.LayoutParams(-1, -1))
        }
        host.applyTracking()
    }

    private fun releaseRender() {
        ar?.let { it.release(); if (::root.isInitialized) root.removeView(it.view) }; ar = null
        surface?.let { it.onPause(); if (::root.isInitialized) root.removeView(it) }; surface = null
    }

    private fun setInput(i: Input) {
        if (i == Input.AR && !ArBackend.supported(host)) { host.toast("Bu telefonda ARCore qo'llab-quvvatlanmaydi"); return }
        input = i
        prefs.edit().putString("input", i.name).apply()
        if (active) setupRender()
    }

    // ---------- Menyu ----------

    private fun stars(i: Int) = prefs.getInt("stars$i", 0)
    private fun unlocked(i: Int) = i == 0 || stars(i - 1) > 0

    private fun inputChooser(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val arOk = ArBackend.supported(host)
        for (i in Input.entries) {
            if (i == Input.AR && !arOk) continue
            row.addView(Ui.chip(h, i.label, i == input) { setInput(i); panel?.let { rebuildPanel() } })
            row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        }
        col.addView(android.widget.HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(row) })
        col.addView(Ui.label(h, input.about, 12f, Palette.textDim).apply { setPadding(0, h.dp(6), 0, 0) })
        return col
    }

    private var rebuildPanel: () -> Unit = {}

    private fun showMenu() {
        match = null; drill = null; watching = false; paused = false
        releaseRender(); host.applyTracking()
        pauseBtn?.visibility = View.GONE
        hud.hand = null; hud.center = null; hud.message = null; hud.hint = null
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(100)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        b.addFull(Ui.label(h, "Boshqaruv", 13f, Palette.textDim), 4)
        b.addFull(inputChooser(), 6)
        b.addFull(Ui.label(h, "Mashq", 13f, Palette.textDim), 16)
        b.addFull(Ui.card(h, "To'p otuvchi mashina", "To'p sizga keladi, uni stolning nishon doirasiga qaytaring. Yaxshi o'ynasangiz tezlashadi, aylanish qo'shiladi.", "★ ${prefs.getInt("drillBest", 0)}", true) { startDrill() }, 6)
        b.addFull(Ui.label(h, "Bot bilan: 10 bosqich", 13f, Palette.textDim), 16)
        for ((i, o) in Stages.list.withIndex()) {
            val st = stars(i)
            val open = unlocked(i)
            b.addFull(Ui.card(h, "${i + 1}. ${o.name}", "${o.pointsToWin} ochkogacha · " + when {
                i < 3 -> "zarbaga yordam ko'p"; i < 6 -> "aylanishli zarbalar"; i < 8 -> "tez va aniq"; else -> "eng kuchli"
            }, if (!open) "yopiq" else "★".repeat(st) + "☆".repeat(3 - st), open) { startMatch(o, i) }, 8)
        }
        setPanel(ScrollView(h).apply { setBackgroundColor(Palette.bg); addView(col) }, full = true)
        rebuildPanel = { showMenu() }
    }

    private fun setPanel(v: View?, full: Boolean = false) {
        panel?.let { root.removeView(it) }
        panel = v
        if (v == null) { rebuildPanel = {}; return }
        if (full) root.addView(v, FrameLayout.LayoutParams(-1, -1))
        else root.addView(v, FrameLayout.LayoutParams(host.dp(330), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun card(): LinearLayout {
        val h = host
        return LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(18), h.dp(20), h.dp(18))
            background = rounded(0xF0151B26.toInt(), h.dp(20f))
        }
    }

    private fun showPause() {
        if (!active) return
        paused = true
        val h = host
        val p = card()
        p.addView(Ui.label(h, "Pauza", 20f, Color.WHITE, bold = true))
        if (!watching) {
            p.addView(Ui.label(h, "Boshqaruv", 13f, Palette.textDim).apply { setPadding(0, h.dp(12), 0, h.dp(4)) })
            p.addView(inputChooser())
            if (input == Input.AR) {
                p.addView(Ui.button(h, "Stolni qayta joylash", primary = false) { placed = false; anchor = null; arStart = System.currentTimeMillis(); resume() })
                if (room != null) p.addView(Ui.chip(h, "Bir xonada: raqib ro'paramda", sameRoom) { sameRoom = !sameRoom; prefs.edit().putBoolean("sameRoom", sameRoom).apply(); rebuildPanel() })
            }
        }
        p.addView(Ui.button(h, "Davom etish") { resume() })
        if (room == null) p.addView(Ui.button(h, "Menyu", primary = false) { showMenu() })
        else p.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
        setPanel(p)
        rebuildPanel = { showPause() }
    }

    private fun resume() { paused = false; lastVsync = 0L; setPanel(null) }

    // ---------- Boshlash ----------

    private fun prepareCommon() {
        setPanel(null); paused = false
        pauseBtn?.visibility = View.VISIBLE
        trail.clear(); flashAge = 1f; recorded = false; lastHitter = null; lastReturns = 0; lastFeeds = 0
        oppBody = null; nearBody = null; oppShown = null; oppTarget = null
        val needAr = input == Input.AR && !watching
        if ((surface == null && ar == null) || needAr != (ar != null)) setupRender() else host.applyTracking()
        hud.center = null; hud.message = null
    }

    private fun startMatch(o: Opponent, stageIdx: Int = -1) {
        stage = stageIdx
        drill = null; watching = false
        val online = room != null
        val m = TennisMatch(o, botOpponent = !online, firstServer = if (!online || room!!.mySeat == 0) TennisMatch.Side.ME else TennisMatch.Side.OPP)
        if (online) {
            m.remoteJudge = true
            m.onPoint = { w, reason ->
                val me = room!!.mySeat
                val s0 = if (me == 0) m.myScore else m.oppScore
                val s1 = if (me == 0) m.oppScore else m.myScore
                val wSeat = if (w == TennisMatch.Side.ME) me else 1 - me
                room.send(Msg("tpt", NetHub.myId, mapOf("s0" to s0.toString(), "s1" to s1.toString(), "w" to wSeat.toString(), "r" to reason)))
            }
        }
        m.onMyShot = { s -> onShot(s) }
        m.start()
        match = m
        prepareCommon()
        hud.oppName = if (online) seatName(1 - room!!.mySeat) else o.name
        hud.myName = NetHub.myName.take(10)
    }

    private fun startDrill() {
        stage = -1; match = null; watching = false
        val d = Drill(startLevel = prefs.getInt("drillLevel", 0))
        d.onMyShot = { s -> onShot(s) }
        d.onResult = { r ->
            hud.message = Drill.label(r)
            hud.messageColor = when (r) { Drill.Result.TARGET -> Palette.good; Drill.Result.ON_TABLE -> Color.WHITE; else -> Palette.bad }
            if (r == Drill.Result.TARGET) sfx?.play(Sfx.S.BEEP, 0.5f)
            main.postDelayed({ if (drill === d && d.resultAge >= 0.6f) hud.message = null }, 900)
        }
        drill = d
        prepareCommon()
        hud.oppName = "Mashina"
    }

    private fun startWatching() {
        match = null; drill = null; watching = true
        specBall = null; specScore.fill(0); specPad.fill(null); specPadShown.fill(null); specMsg = null
        prepareCommon()
    }

    private fun restartOnline() {
        val r = room ?: return
        val now = System.currentTimeMillis()
        if (now - lastRestart < 400) return
        lastRestart = now
        rotateScheduled = false
        if (r.spectating) startWatching() else startMatch(Opponent("Raqib", 0f, 0f, 0f, 0f, 0f, 0f, 0.4f, 11))
    }

    private fun seatName(seat: Int): String {
        val r = room ?: return "?"
        val id = r.seats?.playing?.getOrNull(seat) ?: return if (seat == r.mySeat) NetHub.myName else r.players.values.firstOrNull { it.id != NetHub.myId }?.name ?: "Raqib"
        return r.name(id).take(10)
    }

    // ---------- Kirish ----------

    private fun onTouch(v: View, e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (isAr && !placed) { if (anchor != null) { placed = true; host.window.decorView.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }; return }
                match?.toss()
                if (input == Input.TOUCH) touch = floatArrayOf(e.x / v.width, e.y / v.height)
            }
            MotionEvent.ACTION_MOVE -> if (input == Input.TOUCH) touch = floatArrayOf(e.x / v.width, e.y / v.height)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touch = null
        }
    }

    override fun onFrame(frame: TrackFrame) {
        if (input != Input.PALM || !active || watching) return
        frame.face?.let {
            val head = HeadAnalysis.analyze(it)
            headEye = parallax.update(head.eye, frame.timeMs)
            faceAt = frame.timeMs
        }
        val hand = frame.hands.maxByOrNull { it.score } ?: return
        val pts = hand.image
        var cx = 0f; var cy = 0f
        for (i in intArrayOf(HandIdx.WRIST, HandIdx.INDEX_MCP, HandIdx.MIDDLE_MCP, HandIdx.RING_MCP, HandIdx.PINKY_MCP)) { cx += pts[i].x; cy += pts[i].y }
        cx /= 5; cy /= 5
        val size = hypot(pts[HandIdx.WRIST].x - pts[HandIdx.MIDDLE_MCP].x, pts[HandIdx.WRIST].y - pts[HandIdx.MIDDLE_MCP].y)
        if (sizeSamples < 20) { neutralSize = (neutralSize * sizeSamples + size) / (sizeSamples + 1); sizeSamples++ }
        val dt = if (lastHandT == 0L) 0.033f else ((frame.timeMs - lastHandT) / 1000f).coerceIn(0.005f, 0.2f)
        val x = fx.filter(cx, dt); val y = fy.filter(cy, dt)
        val depth = fz.filter(if (neutralSize > 0) size / neutralSize else 1f, dt)
        val p = palmToGame(x, y, depth)
        lastHand?.let { lp -> handVel = handVel * 0.4f + (p - lp) * (0.6f / dt) }
        lastHand = p; lastHandT = frame.timeMs
        // Skelet: kaft markaziga nisbatan (ekranda raketka atrofida chiziladi).
        val rel = FloatArray(42)
        for (i in 0 until 21) { rel[i * 2] = (pts[i].x - cx); rel[i * 2 + 1] = (pts[i].y - cy) }
        handPts = rel; frameAspect = frame.aspect
        handPos = p; handAt = System.currentTimeMillis(); handLatency = frame.latencyMs
    }

    /** Kaft (normallashgan, ko'zgu) → raketka (metr). */
    private fun palmToGame(x: Float, y: Float, depth: Float): Vec3 {
        val px = -0.72f + 1.44f * ((x - 0.15f) / 0.7f).coerceIn(0f, 1f)
        val py = 1.32f - 0.52f * ((y - 0.2f) / 0.6f).coerceIn(0f, 1f)
        val pz = (Table.L + 0.3f - (depth - 1f) * 0.6f).coerceIn(Table.L - 0.15f, Table.L + 0.55f)
        return Vec3(px, py, pz)
    }

    /** Barmoq: ekrandagi nuqtadan nur, raketka tekisligi z = L + 0.25 bilan kesishish — raketka aynan barmoq ostida. */
    private fun touchToGame(tx: Float, ty: Float): Vec3? {
        if (!Matrix.invertM(invVp, 0, vpM, 0)) return null
        val nx = tx * 2 - 1; val ny = 1 - ty * 2
        val a = FloatArray(4); val b = FloatArray(4)
        Matrix.multiplyMV(a, 0, invVp, 0, floatArrayOf(nx, ny, -1f, 1f), 0)
        Matrix.multiplyMV(b, 0, invVp, 0, floatArrayOf(nx, ny, 1f, 1f), 0)
        val p0 = Vec3(a[0] / a[3], a[1] / a[3], a[2] / a[3]); val p1 = Vec3(b[0] / b[3], b[1] / b[3], b[2] / b[3])
        val d = p1 - p0
        if (abs(d.z) < 1e-5f) return null
        val zPlane = Table.L + 0.25f
        val t = (zPlane - p0.z) / d.z
        if (t < 0) return null
        val p = p0 + d * t
        return Vec3(p.x.coerceIn(-1.1f, 1.1f), p.y.coerceIn(Table.H + 0.03f, 1.6f), zPlane)
    }

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        if (!active) return
        val dt = if (lastVsync == 0L) 0.016f else ((nowMs - lastVsync) / 1000f).coerceIn(0.001f, 0.05f)
        lastVsync = nowMs
        val now = System.currentTimeMillis()
        if (!isAr) updateVirtualCamera()
        if (watching) { watchStep(dt, nowMs); publish(dt, nowMs); hud.invalidate(); return }

        // AR: stolni joylash.
        if (isAr && !placed) {
            val b = ar!!; val ps = b.pose
            if (ps.ok) {
                val floor = b.floorY ?: if (now - arStart > 8000) ps.real.y - 1.35f else null
                if (floor != null) {
                    anchor = TableAnchor(ps.real.x, ps.real.z, ps.axes.yaw, floor)
                    hud.center = if (room != null && sameRoom) "Raqibingiz ro'parangizda ~3.8 m narida tursin.\nIkkalangiz bir-biringizga qarab ekranga bosing"
                        else "Stol oldingizda.\nJoy yaxshi bo'lsa — ekranga bosing"
                } else hud.center = "Polga qarating…\nTelefonni sekin aylantiring"
            } else hud.center = b.status
            publish(dt, nowMs); hud.invalidate(); return
        }
        hud.center = null
        if (paused) { publish(dt, nowMs); hud.invalidate(); return }

        val vel = computePaddle(dt, now)
        val m = match; val d = drill
        // Raketka tezligi: AR — haqiqiy siltash; kaft/barmoq — oldinga qo'shimcha kuch (kamerada chuqurlik kam seziladi).
        val pv = if (isAr) vel else {
            val swing = sqrt(vel.x * vel.x + vel.y * vel.y)
            Vec3(vel.x * 0.6f, vel.y * 0.6f, minOf(vel.z, 0f) - 1.2f - swing * 0.8f)
        }
        val reach = if (isAr) PhoneRacket.REACH else Table.PADDLE_R * 1.25f
        val ball: Ball
        if (m != null) {
            m.reach = reach; m.bodyX = if (isAr) (anchor?.toGame(ar!!.pose.real)?.x ?: 0f) else 0f
            if (m.state == TennisMatch.State.SERVE_WAIT && m.server == TennisMatch.Side.ME && (m.stateTime > 1.5f || vel.y > 1.2f)) m.toss()
            m.update(dt, paddle, paddleN, pv)
            ball = m.ball
            netSend(m, nowMs)
            if (m.lastHitter != lastHitter && m.lastHitter != null) onAnyHit(m.lastHitter == TennisMatch.Side.ME)
            lastHitter = m.lastHitter
            matchHud(m)
            if (m.state == TennisMatch.State.OVER) onMatchOver(m)
        } else if (d != null) {
            d.reach = reach; d.bodyX = if (isAr) (anchor?.toGame(ar!!.pose.real)?.x ?: 0f) else 0f
            d.update(dt, paddle, paddleN, pv)
            ball = d.ball
            if (d.returns != lastReturns) { lastReturns = d.returns; onAnyHit(true) }
            if (d.feeds != lastFeeds) { lastFeeds = d.feeds; playAt(Sfx.S.PING, d.ball.p, 0.7f) }
            drillHud(d)
        } else return
        bounceSounds(ball)
        publish(dt, nowMs)
        hud.invalidate()
    }

    /** Raketka joyi va tezligi (o'yin koordinatasi). */
    private fun computePaddle(dt: Float, now: Long): Vec3 {
        prevPaddle = paddle
        when {
            isAr -> {
                val ps = ar!!.pose; val a = anchor
                if (ps.ok && a != null) {
                    val e = a.toGame(ps.real); val f = a.dirToGame(ps.axes.forward); val up = a.dirToGame(ps.axes.up)
                    val c = PhoneRacket.center(e, f, up)
                    // Kamera 30 Hz, ekran 60 Hz: tezlik faqat yangi ARCore kadrida, haqiqiy vaqt oralig'i bilan.
                    if (ps.stamp != lastStamp) {
                        val dts = if (lastStamp == 0L) 0.033f else ((ps.stamp - lastStamp) / 1e9f).coerceIn(0.008f, 0.1f)
                        arPrev?.let { arVel = arVel * 0.3f + (c - it) * (0.7f / dts) }
                        arPrev = c; lastStamp = ps.stamp
                    }
                    paddle = c; paddleN = f
                    return arVel
                }
                return Vec3.ZERO
            }
            input == Input.TOUCH -> {
                val t = touch
                if (t != null) touchToGame(t[0], t[1])?.let { paddle = it }
                paddleN = norm(Vec3(-paddle.x * 0.25f, 0.12f, -1f))
            }
            else -> {
                val hp = handPos
                val fresh = hp != null && now - handAt < 400
                // Kechikishni kompensatsiya qilish uchun tezlik bo'yicha oldinga taxmin (≤ 80 ms).
                if (fresh) paddle = hp!! + handVel * (((now - handAt) + handLatency) / 1000f).coerceIn(0f, 0.08f)
                val v = (paddle - prevPaddle) * (1f / dt)
                paddleN = norm(Vec3(-paddle.x * 0.25f + v.x * 0.03f, 0.12f + v.y * 0.02f, -1f))
                return v
            }
        }
        return (paddle - prevPaddle) * (1f / dt)
    }

    private fun norm(v: Vec3): Vec3 { val l = v.length(); return if (l < 1e-6f) v else v * (1f / l) }

    private fun updateVirtualCamera() {
        val s = surface ?: return
        val asp = s.aspect; val fov = s.fovY
        val tanH = tan(Math.toRadians(fov / 2.0)).toFloat() * asp
        if (watching) {
            // Tomosha: yon-orqadan, balandroq — ikkala o'yinchi ham ko'rinadi.
            val dist = max(2.6f, 1.25f / tanH)
            Matrix.setLookAtM(viewM, 0, 1.5f, 2.8f, Table.L + dist * 0.8f, 0f, 0.75f, -0.3f, 0f, 1f, 0f)
        } else {
            val now = System.currentTimeMillis()
            val e = if (input == Input.PALM && now - faceAt < 800) headEye else Vec3(0f, 0f, 40f)
            // Baland va yaqin (mobil tennis o'yinlaridagi kabi): stol ekranni to'ldiradi, raketka chegarasi (±0.72 m) ko'rinadi.
            val ex = (e.x * 0.025f).coerceIn(-0.6f, 0.6f)
            val ey = CAM_Y + (e.y * 0.02f).coerceIn(-0.4f, 0.4f)
            val dist = max(1.5f, CAM_K / tanH) + ((e.z - 40f) * 0.01f).coerceIn(-0.4f, 0.4f)
            Matrix.setLookAtM(viewM, 0, ex, ey, Table.L + dist, ex * 0.3f, LOOK_Y, LOOK_Z, 0f, 1f, 0f)
        }
        Matrix.perspectiveM(projM, 0, fov, asp, 0.05f, 60f)
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0)
    }

    private fun project(p: Vec3, out: FloatArray): Boolean {
        val v = FloatArray(4)
        Matrix.multiplyMV(v, 0, vpM, 0, floatArrayOf(p.x, p.y, p.z, 1f), 0)
        if (v[3] <= 0.01f) return false
        out[0] = (v[0] / v[3] + 1) / 2; out[1] = (1 - v[1] / v[3]) / 2
        return true
    }

    // ---------- Zarbalar, tovush ----------

    private fun onShot(s: Shot) {
        val sub = "${s.speedKmh.toInt()} km/soat · ${"%.0f".format(s.spinRps)} aylanish/s" + if (s.confidence < 0.6f) " · taxminan" else ""
        hud.showShot(s.label, sub)
    }

    private fun onAnyHit(mine: Boolean) {
        val b = match?.ball ?: drill?.ball ?: return
        flashP = b.p; flashAge = 0f
        playAt(Sfx.S.PING, b.p, if (mine) 1f else 0.8f)
        if (mine) host.window.decorView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun bounceSounds(b: Ball) {
        val pv = prevBallV
        if (pv.y < -0.3f && b.v.y > 0f && b.p.y in Table.H..Table.H + 0.08f && Table.onTable(b.p.x, b.p.z)) playAt(Sfx.S.PONG, b.p, 0.9f)
        else if (pv.y < -0.3f && b.v.y > 0f && b.p.y < 0.1f) playAt(Sfx.S.PONG, b.p, 0.35f, 0.7f)
        if (pv.z != 0f && (pv.z > 0) != (b.v.z > 0) && abs(b.p.z) < 0.12f && b.p.y < Table.H + Table.NET + 0.05f) playAt(Sfx.S.NET, b.p, 0.8f)
        prevBallV = b.v
    }

    /** Fazoviy tovush: chap-o'ng va masofa ko'zga nisbatan. */
    private fun playAt(s: Sfx.S, p: Vec3, vol: Float, pitch: Float = 1f) {
        val eye = eyeGame()
        val dist = p.dist(eye)
        sfx?.play(s, (vol * (1.3f - dist * 0.22f)).coerceIn(0.15f, 1f), ((p.x - eye.x) / 1.6f).coerceIn(-0.8f, 0.8f), pitch)
    }

    private fun eyeGame(): Vec3 {
        if (isAr) { val a = anchor; val ps = ar?.pose; if (a != null && ps != null) return a.toGame(ps.real) }
        val inv = FloatArray(16)
        return if (Matrix.invertM(inv, 0, viewM, 0)) Vec3(inv[12], inv[13], inv[14]) else Vec3(0f, 1.75f, Table.L + 2.5f)
    }

    // ---------- Yozuvlar ----------

    private fun matchHud(m: TennisMatch) {
        hud.myScore = m.myScore; hud.oppScore = m.oppScore
        hud.serveMe = m.server == TennisMatch.Side.ME
        hud.subline = "${m.opp.pointsToWin} ochkogacha · rally ${m.rally}" + if (stage >= 0) " · ${stage + 1}-bosqich" else ""
        hud.message = when (m.state) {
            TennisMatch.State.POINT_OVER -> (if (m.pointWinner == TennisMatch.Side.ME) "Ochko sizga! " else "Raqibga. ") + m.pointReason
            TennisMatch.State.OVER -> if (m.winner == TennisMatch.Side.ME) "G'alaba! ${m.myScore}:${m.oppScore}" else "Mag'lubiyat ${m.myScore}:${m.oppScore}"
            else -> null
        }
        hud.messageColor = if (m.pointWinner == TennisMatch.Side.ME || m.winner == TennisMatch.Side.ME) Palette.good else Palette.bad
        hud.hint = commonHint() ?: if (m.state == TennisMatch.State.SERVE_WAIT && m.server == TennisMatch.Side.ME)
            (if (isAr) "Uzatish: telefonni yuqoriga silting yoki kuting" else "Uzatish: raketkani ko'taring yoki kuting") else null
    }

    private fun drillHud(d: Drill) {
        hud.myScore = d.targets; hud.oppScore = d.feeds; hud.serveMe = null
        hud.myName = "Nishon"; hud.oppName = "To'p"
        hud.subline = "Daraja ${d.level + 1}/${Drill.MAX_LEVEL + 1} · ketma-ket ${d.streak} (eng ko'p ${d.bestStreak}) · stolga ${d.onTable}"
        hud.hint = commonHint()
        if (d.bestStreak > prefs.getInt("drillBest", 0)) prefs.edit().putInt("drillBest", d.bestStreak).apply()
        if (d.level != prefs.getInt("drillLevel", 0)) prefs.edit().putInt("drillLevel", d.level).apply()
    }

    private fun commonHint(): String? {
        val now = System.currentTimeMillis()
        return when {
            isAr && ar?.pose?.ok != true -> "Kuzatuv yo'qoldi: sekinroq harakatlaning, yorug' joyda o'ynang"
            input == Input.PALM && !host.hasCamera -> "Kamera ruxsati kerak (yoki pauzadan barmoq rejimini tanlang)"
            input == Input.PALM && (handPos == null || now - handAt > 400) -> "Kaftingizni old kameraga ko'rsating"
            input == Input.TOUCH && touch == null -> "Raketkani barmoq bilan suring"
            else -> null
        }
    }

    // ---------- Sahna ----------

    private fun publish(dt: Float, nowMs: Long) {
        val sc = TScene()
        sc.ar = isAr
        if (isAr) { sc.pose = ar?.pose; sc.anchor = anchor; sc.phoneRacket = true; sc.ghost = !placed }
        else sc.fixedView = viewM.copyOf()
        val m = match; val d = drill
        val b: Ball? = m?.ball ?: d?.ball ?: specBall
        if (b != null && b.p.y > -1f && (!isAr || placed)) {
            sc.ballX = b.p.x; sc.ballY = b.p.y; sc.ballZ = b.p.z
            trail.addLast(b.p); while (trail.size > 9) trail.removeFirst()
            val tr = FloatArray(trail.size * 3)
            for ((i, p) in trail.withIndex()) { tr[i * 3] = p.x; tr[i * 3 + 1] = p.y; tr[i * 3 + 2] = p.z }
            sc.trail = tr
        }
        flashAge = (flashAge + dt * 5f).coerceAtMost(1f)
        sc.flashX = flashP.x; sc.flashY = flashP.y; sc.flashZ = flashP.z; sc.flashAge = flashAge
        // Raketkalar va odamlar
        val rigs = ArrayList<Pair<Rig.Pose, Array<FloatArray>>>()
        if (watching) {
            for (seat in 0..1) {
                val tgt = specPad[seat] ?: Vec3(0f, 1.0f, if (seat == 0) Table.L + 0.3f else -Table.L - 0.3f)
                val shown = smooth(specPadShown[seat], tgt, dt); specPadShown[seat] = shown
                val n = Vec3(0f, 0.1f, if (seat == 0) -1f else 1f)
                if (seat == 0) { sc.myPaddle = pad(shown, n); rigs += bodyFor(nearRig, shown, false, dt, BLUE) }
                else { sc.oppPaddle = pad(shown, n); rigs += bodyFor(oppRig, shown, true, dt, RED) }
            }
        } else if (!isAr || placed) {
            if (!isAr) sc.myPaddle = pad(paddle, paddleN)
            val opp: Vec3? = when {
                m != null && m.botOpponent -> m.oppPaddle
                m != null -> oppTarget
                else -> null
            }
            if (opp != null) {
                val shown = if (m?.botOpponent == true) opp else smooth(oppShown, opp, dt)
                oppShown = shown
                if (m?.botOpponent != true) oppShownN = norm(oppShownN * 0.7f + oppTargetN * 0.3f)
                val n = if (m?.botOpponent == true) norm(Vec3(-shown.x * 0.2f, 0.1f, 1f)) else oppShownN
                sc.oppPaddle = pad(shown, n)
                if (!(isAr && sameRoom && room != null)) rigs += bodyFor(oppRig, shown, true, dt, RED)
            }
        }
        if (rigs.isNotEmpty()) {
            val nParts = rigs.size * Rig.Part.entries.size
            sc.parts = FloatArray(nParts * 16); sc.partColors = FloatArray(nParts * 3); sc.partShapes = IntArray(nParts)
            var pi = 0
            for ((pose, cols) in rigs) for (k in pose.parts.indices) {
                System.arraycopy(pose.parts[k], 0, sc.parts, pi * 16, 16)
                val c = cols[pose.colorIdx[k]]
                sc.partColors[pi * 3] = c[0]; sc.partColors[pi * 3 + 1] = c[1]; sc.partColors[pi * 3 + 2] = c[2]
                sc.partShapes[pi] = if (k == Rig.Part.HEAD.ordinal || k == Rig.Part.HELMET.ordinal) 1 else 0
                pi++
            }
            sc.partCount = pi
        }
        // Doiralar: mashq nishoni; boshlang'ich bosqichlarda — kelayotgan to'p tushadigan joy (chuqurlikni sezishga yordam).
        val rings = ArrayList<Float>()
        d?.let { rings += listOf(it.targetX, Table.H + 0.003f, it.targetZ, it.targetR, 1f, 0.8f, 0.2f, -0.95f) }
        val helpLanding = d != null || (m != null && (m.botOpponent && m.opp.assist >= 0.5f || isAr))
        if (b != null && helpLanding && b.v.z > 0 && (m?.lastHitter == TennisMatch.Side.OPP || (d != null && d.inFlight))) {
            predictNearBounce(b)?.let { p -> rings += listOf(p.x, Table.H + 0.004f, p.z, 0.07f, 0.3f, 0.9f, 1f, 0.6f) }
        }
        sc.rings = rings.toFloatArray()
        gl.scene = sc
        // Kaft skeleti: raketka atrofida (ekranda).
        val hp = handPts
        if (input == Input.PALM && !isAr && !watching && hp != null && System.currentTimeMillis() - handAt < 400) {
            val o = FloatArray(2)
            if (project(paddle, o)) {
                val asp = surface?.aspect ?: 0.5f
                val k = 0.75f
                val out = FloatArray(42)
                for (i in 0 until 21) { out[i * 2] = o[0] + hp[i * 2] * frameAspect * k / asp; out[i * 2 + 1] = o[1] + hp[i * 2 + 1] * k }
                hud.hand = out
            }
        } else hud.hand = null
    }

    private fun smooth(cur: Vec3?, target: Vec3, dt: Float): Vec3 {
        if (cur == null) return target
        val k = (dt * 14f).coerceAtMost(1f)
        return cur + (target - cur) * k
    }

    private fun pad(p: Vec3, n: Vec3) = floatArrayOf(p.x, p.y, p.z, n.x, n.y, n.z)

    /**
     * Raketkani ushlagan odam: [far] — stolning narigi tomoni (+Z ga qaraydi). Tana raketkaning chap yonida (o'ng qo'l),
     * raketkaga sekinroq ergashadi (oyoqlar yuradi), qo'l IK bilan dastaga cho'ziladi.
     */
    private fun bodyFor(rig: Rig, padP: Vec3, far: Boolean, dt: Float, shirt: FloatArray): Pair<Rig.Pose, Array<FloatArray>> {
        val side = if (far) 1f else -1f
        val target = Vec3(padP.x + side * 0.25f, 0f, padP.z + (if (far) -0.35f else 0.35f))
        val cur = (if (far) oppBody else nearBody) ?: target
        val d = target - cur
        val l = d.length()
        val step = 3.2f * dt
        var nb = if (l <= step) target else cur + d * (step / l)
        // Qo'l yetishi uchun tana raketkadan 0.5 m dan uzoqlashmaydi.
        val rx = (padP.x - nb.x) * side
        if (rx < -0.5f) nb = Vec3(padP.x + side * 0.5f, 0f, nb.z)
        if (rx > 0.05f) nb = Vec3(padP.x - side * 0.05f, 0f, nb.z)
        val speed = (nb - cur).length() / dt.coerceAtLeast(1e-3f)
        if (far) oppBody = nb else nearBody = nb
        rig.advance(dt, speed)
        val handle = floatArrayOf(padP.x, padP.y - 0.1f, padP.z)
        val pose = rig.pose(nb.x, nb.z, if (far) Math.PI.toFloat() else 0f, speed, false, 0f, 9f, -1f, true, handR = handle)
        return pose to arrayOf(shirt, SKIN, SHORTS, SHOES, SHORTS, HAIR)
    }

    /** Kelayotgan to'p o'yinchi tomonida qayerga tushadi (fizika bilan, tez: 8 ms qadam). */
    private fun predictNearBounce(src: Ball): Vec3? {
        val b = src.copy(); var t = 0f
        while (t < 2f) {
            val ev = Physics.step(b, 0.008f); t += 0.008f
            if (ev == BallEvent.TABLE_NEAR) return b.p
            if (ev != BallEvent.NONE && ev != BallEvent.TABLE_FAR) return null
        }
        return null
    }

    // ---------- O'yin oxiri ----------

    private fun onMatchOver(m: TennisMatch) {
        if (recorded) return
        recorded = true
        val won = m.winner == TennisMatch.Side.ME
        val r = room
        NetHub.record("tennis", if (won) Outcome.WIN else Outcome.LOSS, if (r == null) 800 + stage.coerceAtLeast(0) * 120 else 1000,
            vsBot = r == null, withFriend = r?.players?.keys?.any { it != NetHub.myId && NetHub.friends.containsKey(it) } == true)
        if (won && stage >= 0) {
            val margin = m.myScore - m.oppScore
            val st = if (m.oppScore <= 1) 3 else if (margin >= 3) 2 else 1
            if (st > stars(stage)) prefs.edit().putInt("stars$stage", st).apply()
        }
        if (won && r == null) sfx?.play(Sfx.S.CHEER, 0.6f)
        maybeRotate(if (won) r?.mySeat else r?.mySeat?.let { 1 - it })
        main.postDelayed({ if (match === m) showFinish(m) }, 1500)
    }

    private fun showFinish(m: TennisMatch) {
        val h = host
        val won = m.winner == TennisMatch.Side.ME
        val p = card()
        p.addView(Ui.label(h, if (won) "G'alaba! ${m.myScore}:${m.oppScore}" else "Mag'lubiyat ${m.myScore}:${m.oppScore}", 22f, if (won) Palette.good else Palette.bad, bold = true))
        p.addView(Ui.label(h, "Eng uzun rally: ${m.longestRally} · ${m.stats.summary()}", 13f, Palette.textDim).apply { setPadding(0, h.dp(6), 0, 0) })
        if (m.landings.isNotEmpty()) {
            p.addView(Ui.label(h, "To'plaringiz qayerga tushdi:", 12f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, h.dp(4)) })
            p.addView(Heatmap(h, m.landings.toFloatArray()), LinearLayout.LayoutParams(h.dp(150), h.dp(118)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        }
        for (tip in m.stats.tips()) p.addView(Ui.label(h, "• $tip", 13f, Color.WHITE).apply { setPadding(0, h.dp(6), 0, 0) })
        val r = room
        if (r == null) {
            if (won && stage in 0 until Stages.list.size - 1) p.addView(Ui.button(h, "Keyingi bosqich: ${Stages.list[stage + 1].name}") { startMatch(Stages.list[stage + 1], stage + 1) })
            p.addView(Ui.button(h, "Qayta o'ynash", primary = !won) { startMatch(m.opp, stage) })
            p.addView(Ui.button(h, "Menyu", primary = false) { showMenu() })
        } else {
            if (r.seats?.queue.isNullOrEmpty()) p.addView(Ui.button(h, "Yana o'ynash") { r.send(Msg("tagain", NetHub.myId)); restartOnline() })
            else p.addView(Ui.label(h, "5 soniyadan keyin navbatdagi o'yinchi kiradi (g'olib qoladi).", 13f, Palette.textDim).apply { setPadding(0, h.dp(8), 0, 0) })
            p.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
        }
        setPanel(ScrollView(h).apply { addView(p) })
    }

    /** Hakam (xona egasi): navbat bo'lsa 5 s dan keyin g'olib qoladi, yutqazgan navbat oxiriga, navbatdagi kiradi. */
    private fun maybeRotate(winnerSeat: Int?) {
        val r = room ?: return
        if (!r.isHost || rotateScheduled || r.seats?.queue.isNullOrEmpty()) return
        val winnerId = winnerSeat?.let { r.seats?.playing?.getOrNull(it) }
        rotateScheduled = true
        main.postDelayed({
            if (room !== r) return@postDelayed
            r.rotate(winnerId)
            r.send(Msg("tagain", NetHub.myId))
            restartOnline()
        }, 5000)
    }

    // ---------- Tarmoq ----------

    /** Kanonik koordinata — 0-o'rindagi o'yinchiniki; 1-o'rin uchun stol teskari (x, z ishorasi). */
    private fun canon(v: Vec3) = if ((room?.mySeat ?: 0) == 0 || watching) v else Vec3(-v.x, v.y, -v.z)

    private fun f3(v: Vec3) = "${v.x},${v.y},${v.z}"

    private fun netSend(m: TennisMatch, nowMs: Long) {
        val r = room ?: return
        if (m.lastHitter == TennisMatch.Side.ME && lastHitter != TennisMatch.Side.ME) {
            val b = m.ball
            r.send(Msg("tb", NetHub.myId, mapOf("b" to "${f3(canon(b.p))},${f3(canon(b.v))},${f3(canon(b.w))}", "s" to r.mySeat.toString())))
        }
        if (nowMs - lastPaddleSent > 80) {
            lastPaddleSent = nowMs
            r.send(Msg("tpd", NetHub.myId, mapOf("p" to "${f3(canon(paddle))},${f3(canon(paddleN))}", "s" to r.mySeat.toString())))
        }
    }

    private fun onNet(msg: Msg) {
        when (msg.type) {
            "tagain" -> { main.post { restartOnline() }; return }
        }
        val seat = msg["s"]?.toIntOrNull()
        val m = match
        when (msg.type) {
            "tb" -> {
                val f = msg["b"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                if (f.size != 9 || seat == null) return
                val b = Ball(canon(Vec3(f[0], f[1], f[2])), canon(Vec3(f[3], f[4], f[5])), canon(Vec3(f[6], f[7], f[8])))
                // Tarmoq kechikishi (~100 ms) uchun oldinga surish.
                Physics.step(b, 0.1f)
                if (watching) { specBall = b; flashP = b.p; flashAge = 0f; playAt(Sfx.S.PING, b.p, 0.8f) }
                else if (m != null && seat != room?.mySeat) m.remoteHit(b)
            }
            "tpd" -> {
                val f = msg["p"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                if (f.size != 6 || seat == null) return
                val p = canon(Vec3(f[0], f[1], f[2])); val n = canon(Vec3(f[3], f[4], f[5]))
                if (watching) { if (seat in 0..1) specPad[seat] = p }
                else if (seat != room?.mySeat) { oppTarget = p; oppTargetN = n }
            }
            "tpt" -> {
                val s0 = msg["s0"]?.toIntOrNull() ?: return; val s1 = msg["s1"]?.toIntOrNull() ?: return
                val w = msg["w"]?.toIntOrNull() ?: return
                val reason = msg["r"] ?: ""
                if (watching) {
                    specScore[0] = s0; specScore[1] = s1
                    specMsg = "${seatName(w)}: $reason"; specMsgAt = System.currentTimeMillis()
                    if ((s0 >= 11 || s1 >= 11) && abs(s0 - s1) >= 2) maybeRotate(if (s0 > s1) 0 else 1)
                } else if (m != null) {
                    val me = room?.mySeat ?: 0
                    m.setScore(if (me == 0) s0 else s1, if (me == 0) s1 else s0, reason, if (w == me) TennisMatch.Side.ME else TennisMatch.Side.OPP)
                }
            }
        }
    }

    /** Tomoshabin: to'pni o'zi davom ettiradi (fizika), hisob va xabarlar tarmoqdan. */
    private fun watchStep(dt: Float, nowMs: Long) {
        specBall?.let { b -> Physics.step(b, dt); bounceSounds(b); if (abs(b.p.z) > 5f || b.p.y < 0f) specBall = null }
        hud.myName = seatName(0); hud.oppName = seatName(1)
        hud.myScore = specScore[0]; hud.oppScore = specScore[1]; hud.serveMe = null
        val q = room?.seats?.queue.orEmpty()
        hud.subline = "Tomosha · " + if (NetHub.myId in q) "navbatingiz: ${q.indexOf(NetHub.myId) + 1}" else "g'olib qoladi"
        hud.message = specMsg?.takeIf { System.currentTimeMillis() - specMsgAt < 2000 }
        hud.messageColor = Color.WHITE
        hud.hint = null
    }

    // ---------- Ovoz ----------

    override fun onCommand(c: Command): String? {
        if (c.intent == Intent.RESTART) {
            when { drill != null -> startDrill(); match != null && room == null -> startMatch(match!!.opp, stage) }
            return "Yangi o'yin."
        }
        if (c.intent == Intent.RECENTER) {
            if (input == Input.AR) { placed = false; anchor = null; arStart = System.currentTimeMillis(); return "Stolni qayta joylang." }
            parallax.recenter(); sizeSamples = 0; return "Markazlandi."
        }
        val s = UzText.normalize(c.heard)
        if (s.contains("uzat")) { match?.toss(); return null }
        if (s.contains("pauza") || s.contains("to'xta")) { showPause(); return "Pauza." }
        if (s.contains("davom")) { resume(); return null }
        return null
    }

    /** Raqib tomonidagi tushish nuqtalari (yuqoridan ko'rinish). */
    private class Heatmap(ctx: android.content.Context, private val pts: FloatArray) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            // Faqat raqib yarmi: x ∈ [−W, W] → eni, z ∈ [−L, 0] → bo'yi (to'r pastda).
            p.color = 0xFF12366B.toInt(); c.drawRect(0f, 0f, w, h, p)
            p.color = Color.WHITE; p.strokeWidth = 3f
            c.drawLine(w / 2, 0f, w / 2, h, p); c.drawLine(0f, h - 2f, w, h - 2f, p)
            p.style = Paint.Style.STROKE; c.drawRect(1f, 1f, w - 1f, h - 1f, p); p.style = Paint.Style.FILL
            p.color = 0xCCFFC107.toInt()
            for (i in 0 until pts.size / 2) {
                val x = (pts[i * 2] / Table.W + 1f) / 2f * w
                val y = (1f + pts[i * 2 + 1] / Table.L) * h
                c.drawCircle(x.coerceIn(0f, w), y.coerceIn(0f, h), 5f * resources.displayMetrics.density, p)
            }
        }
    }

    companion object {
        /** Virtual kamera: balandlik, masofa koeffitsienti (yarim kenglik / tan), qarash nuqtasi. */
        const val CAM_Y = 2.6f
        const val CAM_K = 0.62f
        const val LOOK_Y = 0.55f
        const val LOOK_Z = -0.5f
        private val RED = floatArrayOf(0.8f, 0.16f, 0.18f)
        private val BLUE = floatArrayOf(0.14f, 0.38f, 0.82f)
        private val SKIN = floatArrayOf(0.86f, 0.66f, 0.5f)
        private val SHORTS = floatArrayOf(0.1f, 0.1f, 0.13f)
        private val SHOES = floatArrayOf(0.93f, 0.93f, 0.95f)
        private val HAIR = floatArrayOf(0.12f, 0.08f, 0.06f)

        fun register() { Games.register("tennis") { h, m -> TennisScreen(h, m) } }
    }
}

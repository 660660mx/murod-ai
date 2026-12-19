package uz.m1.v5.tennis

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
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
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.tennis.Ball
import uz.m1.v5.kernel.tennis.Opponent
import uz.m1.v5.kernel.tennis.Stages
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TennisMatch
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Stol tennisi (R-404): raketka — qo'lingiz (old kamera), stolga qarash burchagi — boshingiz.
 * 10 bosqich: har raqib tezroq, aniqroq va ko'proq aylantiradi; boshida zarbaga yordam ko'p, keyin kamayadi.
 */
class TennisScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Stol tennisi"
    override val features = setOf(Feature.HAND, Feature.FACE)
    override val handCursor = false
    override val edgeToEdge = true

    private val room = (mode as? PlayMode.Online)?.room
    private val prefs = host.getSharedPreferences("tennis", 0)
    private var stage = 0
    private var match: TennisMatch? = null
    private lateinit var root: FrameLayout
    private lateinit var view: TennisView
    private var menu: View? = null
    private val parallax = HeadParallax(gain = 1.6f)

    // Raketka kuzatuvi
    private val fx = OneEuro(2.2f, 6f, 1f); private val fy = OneEuro(2.2f, 6f, 1f); private val fz = OneEuro(1.2f, 2f, 1f)
    @Volatile private var handPos: Vec3? = null
    @Volatile private var handAt = 0L
    @Volatile private var handLatency = 0f
    private var handVel = Vec3.ZERO
    private var lastHand: Vec3? = null
    private var lastHandT = 0L
    private var neutralSize = 0f
    private var sizeSamples = 0
    @Volatile private var headEye = Vec3(0f, 0f, 40f)
    @Volatile private var faceAt = 0L
    private var touch: Vec3? = null
    private var paddle = Vec3(0f, 1f, Table.L + 0.25f)
    private var prevPaddle = paddle
    private var lastVsync = 0L
    private var lastHitter: TennisMatch.Side? = null
    private var recorded = false
    private var lastPaddleSent = 0L

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        view = TennisView(h).apply { myName = NetHub.myName.take(10) }
        root.addView(view)
        @SuppressLint("ClickableViewAccessibility")
        view.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    touch = Vec3(e.x / v.width, e.y / v.height, 0f)
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) match?.toss()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touch = null
            }
            true
        }
        if (room != null) startMatch(Opponent("Raqib", 0f, 0f, 0f, 0f, 0f, 0f, 0.4f, 11)) else showMenu()
        return root
    }

    override fun onInsets(safe: android.graphics.Rect) {
        view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        menu?.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    }

    // ---------- Bosqichlar ----------

    private fun stars(i: Int) = prefs.getInt("stars$i", 0)
    private fun unlocked(i: Int) = i == 0 || stars(i - 1) > 0

    private fun showMenu() {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(100)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        b.addFull(Ui.label(h, "Telefonni stolga tik qo'ying (old kamera sizga qarasin), 50–70 sm orqaga turing. Kaftingiz — raketka: chapga-o'ngga, yuqori-pastga suring, urish uchun to'pga qarab tez siltang. Boshingizni qimirlatsangiz, stolga boshqa burchakdan qaraysiz.", 14f, Palette.textDim), 4)
        b.addFull(Ui.label(h, "Kamera bo'lmasa barmoq bilan ham o'ynasa bo'ladi.", 12f, Palette.textDim), 6)
        for ((i, o) in Stages.list.withIndex()) {
            val st = stars(i)
            val open = unlocked(i)
            b.addFull(Ui.card(h, "${i + 1}. ${o.name}", "${o.pointsToWin} ochkogacha · " + when {
                i < 3 -> "zarbaga yordam ko'p"; i < 6 -> "aylanishli zarbalar"; i < 8 -> "tez va aniq"; else -> "eng kuchli"
            }, if (!open) "yopiq" else "★".repeat(st) + "☆".repeat(3 - st), open) { startMatch(o, i) }, 8)
        }
        val sv = ScrollView(h).apply { setBackgroundColor(Palette.bg); addView(col) }
        menu?.let { root.removeView(it) }
        menu = sv
        root.addView(sv)
    }

    private fun startMatch(o: Opponent, stageIdx: Int = -1) {
        stage = stageIdx
        menu?.let { root.removeView(it) }; menu = null
        val m = TennisMatch(o, botOpponent = room == null, firstServer = if (room == null || room.isHost) TennisMatch.Side.ME else TennisMatch.Side.OPP)
        if (room != null) {
            m.remoteJudge = true
            m.onPoint = { w, reason ->
                // Hisobni raqibga uning nuqtai nazaridan yuboramiz.
                room.send(Msg("tpt", NetHub.myId, mapOf("me" to m.oppScore.toString(), "op" to m.myScore.toString(), "r" to reason, "w" to if (w == TennisMatch.Side.ME) "op" else "me")))
            }
        }
        m.start()
        // Tarmoqda: xona ochgan birinchi uzatadi; qo'shilgan uchun hisob nuqtai nazari teskari.
        match = m
        view.match = m
        view.oppName = if (room != null) room.players.values.firstOrNull { it.id != NetHub.myId }?.name ?: "Raqib" else o.name
        recorded = false
        lastHitter = null
    }

    override fun onShown() {
        room?.onMessage = { msg -> onNet(msg) }
    }

    // ---------- Kuzatuv ----------

    override fun onFrame(frame: TrackFrame) {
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
        val p = map(x, y, depth)
        lastHand?.let { lp -> handVel = handVel * 0.4f + (p - lp) * (0.6f / dt) }
        lastHand = p; lastHandT = frame.timeMs
        handPos = p; handAt = System.currentTimeMillis(); handLatency = frame.latencyMs
    }

    /** Kaft (normallashgan, ko'zgu) → raketka (metr). */
    private fun map(x: Float, y: Float, depth: Float): Vec3 {
        val px = -0.72f + 1.44f * ((x - 0.15f) / 0.7f).coerceIn(0f, 1f)
        val py = 1.32f - 0.52f * ((y - 0.2f) / 0.6f).coerceIn(0f, 1f)
        val pz = (Table.L + 0.3f - (depth - 1f) * 0.6f).coerceIn(Table.L - 0.15f, Table.L + 0.55f)
        return Vec3(px, py, pz)
    }

    // ---------- Sikl ----------

    override fun onVsync(nowMs: Long) {
        val m = match ?: return
        val dt = if (lastVsync == 0L) 0.016f else ((nowMs - lastVsync) / 1000f).coerceIn(0.001f, 0.05f)
        lastVsync = nowMs
        val now = System.currentTimeMillis()
        val hp = handPos
        val t = touch
        val handFresh = hp != null && now - handAt < 400
        // Raketka: kechikishni kompensatsiya qilish uchun tezlik bo'yicha oldinga taxmin (≤ 80 ms).
        val target = when {
            t != null -> map(t.x, t.y * 0.8f + 0.1f, 1f)
            handFresh -> hp!! + handVel * (((now - handAt) + handLatency) / 1000f).coerceIn(0f, 0.08f)
            else -> paddle
        }
        prevPaddle = paddle
        paddle = target
        val vel = (paddle - prevPaddle) * (1f / dt)
        // Yon va yuqoriga siltash ham oldinga zarba kuchi beradi (kamerada chuqurlik kam seziladi).
        val swing = sqrt(vel.x * vel.x + vel.y * vel.y)
        val pv = Vec3(vel.x * 0.6f, vel.y * 0.6f, minOf(vel.z, 0f) - 1.2f - swing * 0.8f)
        val n = norm(Vec3(-paddle.x * 0.25f + vel.x * 0.03f, 0.12f + vel.y * 0.02f, -1f))
        // Uzatish: 1.5 s kutib turilsa yoki raketka ko'tarilsa to'p avtomatik otiladi.
        if (m.state == TennisMatch.State.SERVE_WAIT && m.server == TennisMatch.Side.ME && (m.stateTime > 1.5f || vel.y > 1.2f)) m.toss()
        m.update(dt, paddle, n, pv)
        // Tarmoq: men urgan to'p raqibga.
        if (room != null && m.lastHitter == TennisMatch.Side.ME && lastHitter != TennisMatch.Side.ME) {
            val b = m.ball.mirrored()
            room.send(Msg("tb", NetHub.myId, mapOf("b" to "${b.p.x},${b.p.y},${b.p.z},${b.v.x},${b.v.y},${b.v.z},${b.w.x},${b.w.y},${b.w.z}")))
        }
        if (room != null && nowMs - lastPaddleSent > 100) {
            lastPaddleSent = nowMs
            room.send(Msg("tpd", NetHub.myId, mapOf("p" to "${-paddle.x},${paddle.y},${-paddle.z - 0.05f}")))
        }
        if (lastHitter != m.lastHitter && m.lastHitter == TennisMatch.Side.ME) host.window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        lastHitter = m.lastHitter
        // Kamera: bosh holatiga ergashadi.
        val e = if (now - faceAt < 800 || faceAt == 0L) headEye else Vec3(0f, 0f, 40f)
        view.eye = Vec3(e.x * 0.03f, 3.2f + e.y * 0.02f, Table.L + 2.0f + (e.z - 40f) * 0.015f)
        view.paddle = paddle; view.paddleNormal = n
        view.message = when (m.state) {
            TennisMatch.State.POINT_OVER -> (if (m.pointWinner == TennisMatch.Side.ME) "Ochko sizga! " else "Raqibga. ") + m.pointReason
            TennisMatch.State.OVER -> if (m.winner == TennisMatch.Side.ME) "G'alaba! ${m.myScore}:${m.oppScore}" else "Mag'lubiyat ${m.myScore}:${m.oppScore}"
            else -> null
        }
        view.messageColor = if (m.pointWinner == TennisMatch.Side.ME || m.winner == TennisMatch.Side.ME) Palette.good else Palette.bad
        view.hint = when {
            !host.hasCamera && t == null -> "Barmoq bilan suring (kamera ruxsati yo'q)"
            !handFresh && t == null -> "Kaftingizni kameraga ko'rsating"
            m.state == TennisMatch.State.SERVE_WAIT && m.server == TennisMatch.Side.ME -> "Uzatish: raketkani ko'taring yoki kuting"
            else -> null
        }
        if (m.state == TennisMatch.State.OVER && !recorded) finish(m)
    }

    private fun norm(v: Vec3): Vec3 { val l = v.length(); return if (l < 1e-6f) v else v * (1f / l) }

    private fun finish(m: TennisMatch) {
        recorded = true
        val won = m.winner == TennisMatch.Side.ME
        val vsBot = room == null
        NetHub.record("tennis", if (won) Outcome.WIN else Outcome.LOSS, if (vsBot) 800 + stage.coerceAtLeast(0) * 120 else 1000,
            vsBot = vsBot, withFriend = room?.players?.keys?.any { it != NetHub.myId && NetHub.friends.containsKey(it) } == true)
        if (won && stage >= 0) {
            val margin = m.myScore - m.oppScore
            val st = if (m.oppScore <= 1) 3 else if (margin >= 3) 2 else 1
            if (st > stars(stage)) prefs.edit().putInt("stars$stage", st).apply()
        }
        root.postDelayed({
            if (match !== m) return@postDelayed
            val h = host
            val panel = LinearLayout(h).apply {
                orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(20))
                background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
            }
            panel.addView(Ui.label(h, if (won) "G'alaba! ${m.myScore}:${m.oppScore}" else "Mag'lubiyat ${m.myScore}:${m.oppScore}", 22f, if (won) Palette.good else Palette.bad, bold = true))
            panel.addView(Ui.label(h, "Eng uzun rally: ${m.longestRally} · zarbalaringiz: ${m.myHits}", 14f, Palette.textDim))
            if (room == null) {
                if (won && stage + 1 < Stages.list.size) panel.addView(Ui.button(h, "Keyingi bosqich: ${Stages.list[stage + 1].name}") { root.removeView(panel); startMatch(Stages.list[stage + 1], stage + 1) })
                panel.addView(Ui.button(h, "Qayta o'ynash", primary = !won) { root.removeView(panel); startMatch(m.opp, stage) })
                panel.addView(Ui.button(h, "Bosqichlar", primary = false) { root.removeView(panel); match = null; view.match = null; showMenu() })
            } else panel.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
            root.addView(panel, FrameLayout.LayoutParams(h.dp(320), FrameLayout.LayoutParams.WRAP_CONTENT, android.view.Gravity.CENTER))
        }, 1500)
    }

    // ---------- Tarmoq ----------

    private fun onNet(msg: Msg) {
        val m = match ?: return
        when (msg.type) {
            "tb" -> {
                val f = msg["b"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                if (f.size != 9) return
                val b = Ball(Vec3(f[0], f[1], f[2]), Vec3(f[3], f[4], f[5]), Vec3(f[6], f[7], f[8]))
                // Tarmoq kechikishi (~120 ms) uchun oldinga surish.
                uz.m1.v5.kernel.tennis.Physics.step(b, 0.12f)
                m.remoteHit(b)
            }
            "tpd" -> {
                val f = msg["p"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                if (f.size == 3) m.oppPaddle = Vec3(f[0], f[1], f[2])
            }
            "tpt" -> {
                val me = msg["me"]?.toIntOrNull() ?: return; val op = msg["op"]?.toIntOrNull() ?: return
                m.setScore(me, op, msg["r"] ?: "", if (msg["w"] == "me") TennisMatch.Side.ME else TennisMatch.Side.OPP)
            }
        }
    }

    // ---------- Ovoz ----------

    override fun onCommand(c: Command): String? {
        if (c.intent == Intent.RESTART) { match?.let { startMatch(it.opp, stage) }; return "Yangi o'yin." }
        if (c.intent == Intent.RECENTER) { parallax.recenter(); sizeSamples = 0; return "Markazlandi." }
        val s = UzText.normalize(c.heard)
        if (s.contains("uzat")) { match?.toss(); return null }
        return null
    }

    companion object {
        fun register() { Games.register("tennis") { h, m -> TennisScreen(h, m) } }
    }
}

package uz.m1.v5.football

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.ar.core.ArCoreApk
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.net.TurnDuel
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.football.BallEventKind
import uz.m1.v5.kernel.football.Field
import uz.m1.v5.kernel.football.FloorRay
import uz.m1.v5.kernel.football.FootballGame
import uz.m1.v5.kernel.football.KickDetector
import uz.m1.v5.kernel.football.Player
import uz.m1.v5.kernel.konter.Anchor
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.konter.ArBackend
import uz.m1.v5.konter.ImageMapper
import uz.m1.v5.konter.KonterBackend
import uz.m1.v5.konter.SensorBackend
import uz.m1.v5.konter.Sfx
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.cameraNeeded
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max

/**
 * Futbol AR (R-405, R-409): orqa kamera ustida virtual to'p va darvoza. To'pni oyoq bilan tepasiz — ekran bosilmaydi.
 * Yurish ARCore (yoki qadamlar) orqali o'yinga o'tadi, to'pni yurib surish (dribling) ham mumkin.
 * Rejimlar: penalti (darvozabon bot), yugurish mashqi (konuslar), bot bilan o'yin, do'stlar bilan bitta maydonda.
 */
class FootballScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Futbol AR"
    override val edgeToEdge = true
    override val ownsCamera = true

    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val isHost = room?.isHost ?: true
    private val prefs = host.getSharedPreferences("futbol", 0)
    private val me get() = NetHub.myId

    /** Bir telefonda navbat bilan: penalti dueli (2–4 kishi). */
    private val localPlayers = (mode as? PlayMode.Local)?.players ?: 0
    private var duel: TurnDuel? = null
    private var lastPhase: FootballGame.Phase? = null
    private var gameMode = when {
        room != null -> FootballGame.Mode.FRIENDS
        localPlayers > 1 -> FootballGame.Mode.PENALTY
        else -> FootballGame.Mode.entries[prefs.getInt("mode", 0).coerceIn(0, 2)]
    }
    private var fieldIdx = prefs.getInt("field", 0).coerceIn(0, Field.ALL.size - 1)
    private var level = (mode as? PlayMode.Bot)?.level ?: prefs.getInt("level", 2)
    private var useAr = prefs.getBoolean("ar", true)

    private var game: FootballGame? = null
    private var backend: KonterBackend? = null
    private var sfx: Sfx? = null
    private val anchor = Anchor(scale = 1f, baseEye = 1.3f)
    private var anchored = false
    private var anchorRealY = 0f
    private var playing = false
    private var lastVsync = 0L
    private var lastNet = 0L
    private var overShown = false
    private val teams = LinkedHashMap<String, Int>()

    private lateinit var root: FrameLayout
    private lateinit var scene: FrameLayout
    private lateinit var fv: FootballView
    private lateinit var controls: FrameLayout
    private lateinit var lobby: View
    private val bounds = android.graphics.Rect()

    // Kamera va zarba
    @Volatile private var curView = Mat.identity()
    @Volatile private var curProj = Mat.identity()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "futbol-kick").apply { isDaemon = true } }
    private val busy = AtomicBoolean(false)
    private var detector: KickDetector? = null
    private var stillSince = 0L

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        if (!h.hasCamera) {
            val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Palette.bg) }
            col.addView(header(h, title))
            col.addView(cameraNeeded(h, "Futbol orqa kamera ustida o'ynaladi: to'p va darvoza polingizda paydo bo'ladi, to'pni oyoq bilan tepasiz."))
            root.addView(col)
            return root
        }
        scene = FrameLayout(h)
        fv = FootballView(h).apply { me = this@FootballScreen.me }
        scene.addView(fv, match())
        root.addView(scene, match())
        controls = FrameLayout(h)
        root.addView(controls, match())
        buildControls()
        controls.visibility = View.GONE
        lobby = buildLobby()
        root.addView(lobby, match())
        return root
    }

    private fun match() = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    override fun onInsets(safe: android.graphics.Rect) {
        bounds.set(safe)
        if (!::fv.isInitialized) return
        fv.safeTop = safe.top; fv.safeBottom = safe.bottom
        controls.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        lobby.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    }

    // ---------- Lobbi ----------

    private fun buildLobby(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(110)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        fun section(s: String) = Ui.label(h, s, 13f, Palette.textDim)
        fun chips(options: List<String>, selected: Int, onPick: (Int) -> Unit): View {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
            options.forEachIndexed { i, s ->
                row.addView(Ui.chip(h, s, i == selected) { onPick(i); save(); rebuildLobby() })
                row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
            }
            return android.widget.HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        }
        b.addFull(Ui.label(h, "Telefonni ko'krak oldida ushlang, kamerani oldinga-pastga qarating. To'p va darvoza polingizda paydo bo'ladi. To'pga yuring va uni oyoq bilan teping — kamera oyog'ingiz harakatini ko'radi. Ekranni bosish shart emas.", 14f, Palette.textDim), 4)
        b.addFull(Ui.label(h, "Atrofda to'siq, zinapoya va mebel yo'qligiga ishonch hosil qiling. Haqiqiy narsalarni tepmang!", 13f, Palette.warn), 8)

        if (localPlayers > 1) {
            b.addFull(Ui.label(h, "Penalti dueli: $localPlayers kishi navbat bilan, har kim 5 tadan zarba. Teng bo'lsa — bittadan qo'shimcha. Zarbadan keyin telefonni navbatdagi o'yinchiga bering.", 14f, Palette.accent), 16)
        } else if (room == null) {
            b.addFull(section("Rejim"), 16)
            b.addFull(chips(listOf("Penalti", "Yugurish mashqi", "Bot bilan o'yin"), gameMode.ordinal) { gameMode = FootballGame.Mode.entries[it] }, 6)
            b.addFull(Ui.label(h, when (gameMode) {
                FootballGame.Mode.PENALTY -> "10 ta zarba, darvozabon to'pni ushlashga harakat qiladi."
                FootballGame.Mode.DRILL -> "90 soniya: to'pni olib yurib, ikki konus orasidan o'tkazing. Konuslar maydonning turli joyida chiqadi — yugurasiz."
                else -> "Bot raqib to'pni oladi va darvozangizga uradi. 5 gol yoki 4 daqiqa."
            }, 12f, Palette.textDim), 4)
        } else {
            b.addFull(Ui.label(h, "Do'stlar bilan: hamma bitta xona yoki maydonda. Boshlashda hamma maydon markazida yonma-yon, bir tomonga qarab turadi — shunda virtual maydon hammada bir joyda bo'ladi.", 13f, Palette.textDim), 12)
        }
        b.addFull(section("Joy"), 16)
        b.addFull(chips(Field.ALL.map { it.name }, fieldIdx) { fieldIdx = it }, 6)
        val arOk = ArBackend.ready(host); val arSupported = ArBackend.supported(host)
        b.addFull(section("Harakat"), 16)
        b.addFull(chips(listOf("ARCore (aniq)", "Sensor (qadam)"), if (useAr && arOk) 0 else 1) { useAr = it == 0 }, 6)
        if (!arOk) b.addFull(Ui.label(h, if (arSupported) "ARCore o'rnatilsa yurish santimetr aniqlikda va pol avtomatik topiladi." else "Bu telefon ARCore'ni qo'llamaydi: sensor rejimi ishlaydi, lekin pol va yurish taxminiy.", 12f, Palette.warn), 4)
        if (!arOk && arSupported) b.addFull(Ui.button(h, "ARCore o'rnatish", primary = false) { runCatching { ArCoreApk.getInstance().requestInstall(host, true) } }, 6)
        if (room == null && gameMode != FootballGame.Mode.DRILL) {
            b.addFull(section(if (gameMode == FootballGame.Mode.PENALTY) "Darvozabon" else "Bot"), 16)
            b.addFull(chips(listOf("Oson", "O'rta", "Qiyin"), (level - 1).coerceIn(0, 2)) { level = it + 1 }, 6)
        }
        if (room != null) {
            b.addFull(section("Xonadagilar"), 16)
            val list = Ui.label(h, "", 15f).apply { tag = "players" }
            b.addFull(list, 6)
            refreshPlayers(list)
        }
        b.addFull(if (room == null || isHost) Ui.button(h, "Boshlash") { startPressed() }
            else Ui.label(h, "Xona egasi boshlashini kuting…", 15f, Palette.textDim), 22)
        b.addFull(Ui.label(h, "Kadrlar faqat telefonda ishlanadi: saqlanmaydi va yuborilmaydi.", 12f, Palette.textDim), 12)
        return ScrollView(h).apply { setBackgroundColor(0xF20B0F17.toInt()); addView(col) }
    }

    private fun rebuildLobby() {
        if (playing || !::lobby.isInitialized) return
        val i = root.indexOfChild(lobby)
        root.removeView(lobby)
        lobby = buildLobby()
        root.addView(lobby, i, match())
        onInsets(bounds)
    }

    private fun save() = prefs.edit().putInt("mode", if (gameMode == FootballGame.Mode.FRIENDS) 0 else gameMode.ordinal)
        .putInt("field", fieldIdx).putInt("level", level).putBoolean("ar", useAr).apply()

    private fun refreshPlayers(v: TextView? = lobby.findViewWithTag("players")) {
        val r = room ?: return
        v ?: return
        val ids = r.players.keys.toList()
        v.text = ids.mapIndexed { i, id -> "● ${r.players[id]?.name} — ${if (i % 2 == 0) "ko'k" else "qizil"} jamoa" }.joinToString("\n")
    }

    // ---------- Boshqaruv ----------

    private fun buildControls() {
        val h = host
        val exit = Ui.button(h, "Chiqish", primary = false) { host.back() }
        controls.addView(exit, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(14); bottomMargin = h.dp(30) })
        val recall = Ui.button(h, "To'pni chaqirish", primary = false) { recallBall() }
        controls.addView(recall, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(14); bottomMargin = h.dp(30) })
        val recenter = Ui.button(h, "Maydonni shu yerga", primary = false) { anchored = false; fv.say("Maydon ko'chirildi", Palette.accent, 1200) }
        if (room == null) controls.addView(recenter, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = h.dp(30) })
    }

    /** To'p haqiqiy to'siq ortida qolsa: oldingizga qaytaradi (o'yinda 3 s turgandan keyin). */
    private fun recallBall() {
        val g = game ?: return
        val p = g.players[me] ?: return
        if (g.mode == FootballGame.Mode.BOT || g.mode == FootballGame.Mode.FRIENDS) {
            if (g.ball.groundSpeed > 0.2f || System.currentTimeMillis() - stillSince < 3000) { fv.say("To'p to'xtagach chaqiring", Palette.warn, 1200); return }
        }
        val fwd = Mat.cameraForward(curView)
        val l = max(hypot(fwd.x, fwd.z), 1e-3f)
        val x = (p.x + fwd.x / l * 1.0f).coerceIn(-g.field.halfW + 0.2f, g.field.halfW - 0.2f)
        val z = (p.z + fwd.z / l * 1.0f).coerceIn(-g.field.halfL + 0.2f, g.field.halfL - 0.2f)
        if (isHost) g.ball.place(x, z, g.field.ballR) else room?.send(Msg("fr", me, mapOf("x" to x.toString(), "z" to z.toString())))
    }

    // ---------- Boshlash ----------

    private fun startPressed() {
        save()
        room?.let { r ->
            val ids = r.players.keys.toList()
            val t = ids.mapIndexed { i, id -> "$id:${i % 2}" }.joinToString(",")
            r.send(Msg("fgo", me, mapOf("f" to fieldIdx.toString(), "t" to t)))
            parseTeams(t)
        }
        begin()
    }

    private fun parseTeams(t: String) {
        teams.clear()
        for (e in t.split(',')) { val kv = e.split(':'); if (kv.size == 2) teams[kv[0]] = kv[1].toIntOrNull() ?: 0 }
    }

    private fun begin() {
        if (playing) return
        playing = true
        overShown = false
        val f = Field.ALL[fieldIdx]
        val g = FootballGame(f, gameMode, level.coerceIn(1, 3))
        val myTeam = teams[me] ?: 0
        g.addPlayer(Player(me, NetHub.myName, myTeam))
        room?.let { r -> for ((id, pl) in r.players) if (id != me) g.addPlayer(Player(id, pl.name, teams[id] ?: 1)) }
        if (localPlayers > 1) { g.shotsPerSet = 1000; duel = TurnDuel(localPlayers, 5); lastPhase = null }
        g.start()
        game = g
        fv.game = g
        updateDuelHud()
        anchored = false
        root.removeView(lobby)
        controls.visibility = View.VISIBLE
        startBackend()
        sfx = Sfx(host)
        sfx?.play(Sfx.S.WHISTLE, 0.8f)
        fv.say(when (gameMode) {
            FootballGame.Mode.PENALTY -> "Penalti!"
            FootballGame.Mode.DRILL -> "Konuslar orasidan!"
            else -> "Boshladik!"
        }, Color.WHITE, 1500)
        host.pegasus.speaker.say(when (gameMode) {
            FootballGame.Mode.PENALTY -> "To'pga yuring va darvozaga teping."
            FootballGame.Mode.DRILL -> "To'pni olib yurib, ikki to'q sariq konus orasidan o'tkazing."
            FootballGame.Mode.BOT -> "Bot raqib. To'pni oling va oldingizdagi darvozaga uring."
            else -> "Hamma markazda bir tomonga qarab tursin. O'yin boshlandi."
        })
    }

    private fun startBackend() {
        backend?.release()
        val b: KonterBackend = if (useAr && ArBackend.ready(host)) ArBackend(host, findFloor = true) else SensorBackend(host, host).also { it.stepLength = 0.7f }
        b.grabMs = 66; b.grabSide = 160
        backend = b
        scene.addView(b.view, 0, match())
        b.onBitmap = { bmp, map -> onFrame(bmp, map) }
        b.resume()
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { m -> onNet(m) }
            r.onPlayers = { if (!playing) refreshPlayers() }
        }
        if (playing) main.post { backend?.resume() }
    }

    override fun onHidden() {
        backend?.release(); backend = null
        sfx?.release(); sfx = null
        if (::scene.isInitialized) scene.removeViews(0, (scene.childCount - 1).coerceAtLeast(0))
        if (playing) { playing = false; game = null }
    }

    override fun onPauseScreen() { backend?.pause() }
    override fun onResumeScreen() { if (playing) backend?.resume() }

    // ---------- Zarbani tanish (kamera oqimi, asosiy oqimdan tashqarida) ----------

    private fun onFrame(bmp: Bitmap, map: ImageMapper) {
        val g = game ?: return
        if (!busy.compareAndSet(false, true)) return
        val view = curView; val proj = curProj
        val w = fv.width.toFloat(); val hh = fv.height.toFloat()
        if (w <= 0f) { busy.set(false); return }
        // To'pning ekrandagi joyi → bitmap pikseli (affin teskari).
        val o = FloatArray(3)
        val vp = Mat.mul(proj, view)
        val b = g.ball
        val visible = Mat.project(vp, view, Vec3(b.x, b.y, b.z), w, hh, o)
        val sx = o[0]; val sy = o[1]; val depth = o[2]
        val rScreen = if (visible) g.field.ballR * proj[5] * hh / 2 / depth.coerceAtLeast(0.15f) else 0f
        val p0 = FloatArray(2); val pu = FloatArray(2); val pv = FloatArray(2)
        map.map(0f, 0f, p0); map.map(1f, 0f, pu); map.map(0f, 1f, pv)
        val ax = pu[0] - p0[0]; val ay = pu[1] - p0[1]; val bx = pv[0] - p0[0]; val by = pv[1] - p0[1]
        val det = ax * by - ay * bx
        if (kotlin.math.abs(det) < 1e-3f) { busy.set(false); return }
        val dx = sx - p0[0]; val dy = sy - p0[1]
        val u = (dx * by - dy * bx) / det; val v = (ax * dy - ay * dx) / det
        val bw = bmp.width; val bh = bmp.height
        val pxPerScreen = bw / hypot(ax, ay)
        val ballU = u * bw; val ballV = v * bh; val ballR = rScreen * pxPerScreen
        val inFrame = visible && ballU in -ballR..(bw + ballR) && ballV in -ballR..(bh + ballR)
        val t = System.currentTimeMillis()
        worker.execute {
            try {
                val px = IntArray(bw * bh)
                bmp.getPixels(px, 0, bw, 0, 0, bw, bh)
                val gray = ByteArray(bw * bh) { i -> val c = px[i]; (((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8).toByte() }
                val kd = detector?.takeIf { it.w == bw && it.h == bh } ?: KickDetector(bw, bh).also { detector = it }
                val obs = kd.push(gray, t, ballU, ballV, ballR, inFrame && depth < 3.5f)
                val fu = kd.motionU; val fvv = kd.motionV
                main.post {
                    if (!fu.isNaN()) { val s = FloatArray(2); map.map(fu / bw, fvv / bh, s); fv.footX = s[0]; fv.footY = s[1] } else fv.footX = Float.NaN
                }
                if (obs != null) {
                    // Oyoq harakati: ekran → pol (metr/s).
                    val dtS = 0.066f
                    val s1 = FloatArray(2); val s2 = FloatArray(2)
                    map.map((obs.u - obs.vu * dtS) / bw, (obs.v - obs.vv * dtS) / bh, s1)
                    map.map(obs.u / bw, obs.v / bh, s2)
                    fun ndc(s: FloatArray) = floatArrayOf(s[0] / w * 2 - 1, 1 - s[1] / hh * 2)
                    val n1 = ndc(s1); val n2 = ndc(s2)
                    val q1 = FloorRay.hit(view, proj, n1[0], n1[1]); val q2 = FloorRay.hit(view, proj, n2[0], n2[1])
                    if (q1 != null && q2 != null) main.post { applyKick(q1, q2, dtS, obs.confidence) }
                }
            } finally { busy.set(false) }
        }
    }

    private fun applyKick(q1: Vec3, q2: Vec3, dt: Float, conf: Float) {
        val g = game ?: return
        val vx = (q2.x - q1.x) / dt; val vz = (q2.z - q1.z) / dt
        val footSpeed = hypot(vx, vz).coerceIn(1.5f, 12f)
        // Yo'nalish: oyoq harakati va oyoqdan to'pga yo'nalish aralashmasi (to'qnashuv geometriyasi).
        val bx = g.ball.x - q2.x; val bz = g.ball.z - q2.z
        val bl = max(hypot(bx, bz), 1e-3f); val vl = max(hypot(vx, vz), 1e-3f)
        val dx = vx / vl * 0.65f + bx / bl * 0.35f; val dz = vz / vl * 0.65f + bz / bl * 0.35f
        // Tez zarba biroz ko'tariladi.
        val lift = ((footSpeed - 6f) / 20f).coerceIn(0f, 0.3f)
        if (isHost) g.kick(me, dx, dz, footSpeed, lift)
        else if (g.canKick(me)) {
            room?.send(Msg("fk", me, mapOf("x" to dx.toString(), "z" to dz.toString(), "s" to footSpeed.toString(), "l" to lift.toString())))
            g.kick(me, dx, dz, footSpeed, lift) // darhol ko'rinsin; hakam holati keyin tuzatadi
        }
        if (conf < 0.4f) fv.status = "Zarba kuchsiz ko'rindi — oyoqni to'liq kadrga kiriting"
    }

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        val g = game ?: return
        val b = backend ?: return
        val dt = if (lastVsync == 0L) 0f else ((nowMs - lastVsync) / 1000f).coerceAtMost(0.1f)
        lastVsync = nowMs
        val w = fv.width; val h = fv.height
        if (w == 0) return
        val pose = b.pose
        fv.status = b.status + if (b.floorY == null && b is ArBackend) " · pol qidirilmoqda (kamerani polga qarating)" else ""
        if (!pose.ok) { fv.invalidate(); return }
        val axes = pose.axes
        val my = g.players[me] ?: return
        if (!anchored) {
            // Boshlang'ich joy: yakkada — rejimga qarab; do'stlar bilan — hamma markazda bir tomonga qarab.
            val (sx, sz) = when (g.mode) {
                FootballGame.Mode.PENALTY -> 0f to (-g.field.halfL + g.field.spot + 1.0f)
                FootballGame.Mode.DRILL -> 0f to 0.9f
                FootballGame.Mode.BOT -> 0f to 0.9f
                FootballGame.Mode.FRIENDS -> 0f to 0f
            }
            anchor.reset(pose.real, axes.yaw, sx, sz, 0f)
            anchorRealY = pose.real.y
            anchored = true
        }
        b.floorY?.let { fy -> anchor.baseEye = (anchorRealY - fy).coerceIn(0.6f, 2.0f) }
        val eye = anchor.pos(pose.real, b.realEye)
        val viewM = anchor.view(axes, eye)
        val proj = b.projection(w, h)
        curView = viewM; curProj = proj
        g.setPlayer(me, eye.x, eye.z, Mat.yawOf(Mat.cameraForward(viewM)), dt)
        if (isHost) g.update(dt) else g.extrapolate(dt)
        if (g.ball.groundSpeed > 0.2f) stillSince = nowMs
        processEvents(g)
        duelStep(g)
        if (room != null && nowMs - lastNet > 66) { lastNet = nowMs; netTick(g) }
        fv.view = viewM; fv.proj = proj
        fv.canKick = g.canKick(me)
        val distBall = hypot(g.ball.x - my.x, g.ball.z - my.z)
        fv.hint = when {
            g.phase == FootballGame.Phase.OVER -> ""
            fv.canKick -> "Teping! Oyoqni to'pga qarab tez silkiting"
            distBall > 1.5f -> "To'pga yuguring · ${"%.1f".format(distBall)} m"
            else -> ""
        }
        if (g.phase == FootballGame.Phase.OVER && !overShown) { overShown = true; matchOver(g) }
        fv.invalidate()
    }

    // ---------- Bir telefonda penalti dueli ----------

    private fun duelStep(g: FootballGame) {
        val d = duel ?: return
        val ph = g.phase
        if (lastPhase == FootballGame.Phase.PLAY && ph == FootballGame.Phase.GOAL && !d.finished) {
            val shooter = d.turn
            d.record(g.lastGoalSide >= 0)
            updateDuelHud()
            if (d.finished) main.postDelayed({ duelOver(d) }, 1800)
            else {
                val next = d.turn + 1
                fv.say("${shooter + 1}-o'yinchi: ${if (g.lastGoalSide >= 0) "GOL" else "o'tmadi"} · endi $next-o'yinchi", Color.WHITE, 2200)
                host.pegasus.speaker.say("Telefonni $next-o'yinchiga bering.")
            }
        }
        lastPhase = ph
    }

    private fun updateDuelHud() {
        val d = duel ?: run { fv.hudTitle = null; return }
        val score = d.score.indices.joinToString("  ") { "${it + 1}: ${d.score[it]}" }
        fv.hudTitle = if (d.finished) score else "${d.turn + 1}-o'yinchi · $score" + if (d.suddenDeath) " · qo'shimcha" else ""
    }

    private fun duelOver(d: TurnDuel) {
        if (!playing) return
        sfx?.play(Sfx.S.WHISTLE, 1f)
        val h = host
        val w = d.winner ?: 0
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(20))
            background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, "${w + 1}-o'yinchi yutdi!", 24f, Palette.good, bold = true))
        for (i in d.score.indices.sortedByDescending { d.score[it] })
            panel.addView(Ui.label(h, "${i + 1}-o'yinchi — ${d.score[i]} gol, ${d.taken[i]} zarbadan", 16f, if (i == w) Palette.accent else Palette.text))
        panel.addView(Ui.button(h, "Yana duel") {
            controls.removeView(panel)
            duel = TurnDuel(localPlayers, 5); lastPhase = null
            game?.start(); updateDuelHud()
            sfx?.play(Sfx.S.WHISTLE, 0.8f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(14) })
        panel.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
        controls.addView(panel, FrameLayout.LayoutParams(h.dp(320), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        host.pegasus.speaker.say("${w + 1}-o'yinchi yutdi!")
    }

    private val pendingEv = ArrayList<Int>()

    private fun processEvents(g: FootballGame) {
        if (g.events.isEmpty()) return
        val list = ArrayList(g.events); g.events.clear()
        for (e in list) { if (isHost && room != null) pendingEv += e.kind.ordinal * 2 + e.side.coerceIn(0, 1); sound(g, e.kind, e.side, e.strength, e.who) }
    }

    private fun sound(g: FootballGame, k: BallEventKind, side: Int, strength: Float, who: String) {
        val s = sfx
        when (k) {
            BallEventKind.KICK -> s?.play(Sfx.S.KICK, (0.4f + strength / 15f).coerceAtMost(1f))
            BallEventKind.TOUCH -> s?.play(Sfx.S.KICK, 0.3f, pitch = 1.3f)
            BallEventKind.POST -> { s?.play(Sfx.S.POST, 0.9f); fv.say("Ustun!", Palette.warn, 1200) }
            BallEventKind.SAVE -> { s?.play(Sfx.S.KICK, 0.6f, pitch = 0.8f); fv.say("Darvozabon ushladi!", Palette.warn) }
            BallEventKind.WALL, BallEventKind.BOUNCE -> if (strength > 1.5f) s?.play(Sfx.S.KICK, (strength / 10f).coerceAtMost(0.5f), pitch = 1.5f)
            BallEventKind.OUT -> fv.say("Yaqin o'tdi", Palette.textDim, 1200)
            BallEventKind.GOAL -> {
                s?.play(Sfx.S.CHEER, 0.9f); s?.play(Sfx.S.WHISTLE, 0.6f)
                val myTeam = g.players[me]?.team ?: 0
                val scoringTeam = if (side == 0) 0 else 1
                when (g.mode) {
                    FootballGame.Mode.DRILL -> fv.say("+1 🚩", Palette.good, 900)
                    FootballGame.Mode.PENALTY -> { fv.say("GOL!", Palette.good); host.pegasus.speaker.say(listOf("Gol!", "Zo'r zarba!", "Ajoyib!").random()) }
                    else -> fv.say(if (scoringTeam == myTeam) "GOL!" else "Gol o'tkazdingiz", if (scoringTeam == myTeam) Palette.good else Palette.bad)
                }
            }
        }
    }

    private fun matchOver(g: FootballGame) {
        sfx?.play(Sfx.S.WHISTLE, 1f)
        val mine = g.players[me] ?: return
        val myTeam = mine.team
        val (title, won) = when (g.mode) {
            FootballGame.Mode.PENALTY -> "Penalti: ${g.score[0]} / ${g.shots}" to (g.score[0] * 2 > g.shots)
            FootballGame.Mode.DRILL -> "Mashq: ${g.gates} ta konus" to (g.gates >= 5)
            else -> {
                val a = g.score[myTeam]; val o = g.score[1 - myTeam]
                (if (a > o) "G'alaba! $a:$o" else if (a == o) "Durang $a:$o" else "Mag'lubiyat $a:$o") to (a > o)
            }
        }
        val vsBot = room == null
        NetHub.record("futbol", if (won) Outcome.WIN else Outcome.LOSS, if (vsBot) intArrayOf(800, 900, 1100, 1300)[level.coerceIn(0, 3)] else 1000,
            vsBot = vsBot, withFriend = room?.players?.keys?.any { it != me && NetHub.friends.containsKey(it) } == true)
        val h = host
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(20))
            background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, title, 22f, if (won) Palette.good else Palette.text, bold = true))
        panel.addView(Ui.label(h, "Yugurdingiz: ${"%.0f".format(mine.run)} m · zarbalar: ${mine.kicks} · tez yugurish: ${"%.0f".format(mine.sprint)} s", 15f, Palette.textDim).apply { setPadding(0, h.dp(8), 0, 0) })
        if (g.mode == FootballGame.Mode.BOT || g.mode == FootballGame.Mode.FRIENDS)
            for (pl in g.players.values.sortedByDescending { it.goals }) panel.addView(Ui.label(h, "${pl.name}${if (pl.bot) " (bot)" else ""} — ${pl.goals} gol", 15f, if (pl.id == me) Palette.accent else Palette.text))
        panel.addView(Ui.button(h, "Yana o'ynash") {
            controls.removeView(panel)
            overShown = false
            g.start()
            if (isHost) room?.send(Msg("fgo", me, mapOf("f" to fieldIdx.toString(), "t" to teams.entries.joinToString(",") { "${it.key}:${it.value}" })))
            sfx?.play(Sfx.S.WHISTLE, 0.8f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(14) })
        panel.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
        controls.addView(panel, FrameLayout.LayoutParams(h.dp(320), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        host.pegasus.speaker.say(title.replace(":", " ga ").replace("/", "dan"))
    }

    // ---------- Tarmoq ----------

    private fun netTick(g: FootballGame) {
        val r = room ?: return
        if (isHost) {
            r.send(Msg("fs", me, mapOf("s" to g.snapshot(), "e" to pendingEv.joinToString(","))))
            pendingEv.clear()
        } else {
            val p = g.players[me] ?: return
            r.send(Msg("fp", me, mapOf("x" to p.x.toString(), "z" to p.z.toString())))
        }
    }

    private fun onNet(m: Msg) {
        val g = game
        when (m.type) {
            "fgo" -> if (!isHost) {
                fieldIdx = (m["f"]?.toIntOrNull() ?: 0).coerceIn(0, Field.ALL.size - 1)
                parseTeams(m["t"].orEmpty())
                if (!playing) begin() else { g?.start(); main.post { controls.removeAllViews(); buildControls(); overShown = false } }
            }
            "fs" -> if (!isHost && g != null) {
                g.applySnapshot(m["s"] ?: return, me)
                m["e"]?.split(',')?.mapNotNull { it.toIntOrNull() }?.forEach { code ->
                    val k = BallEventKind.entries.getOrNull(code / 2) ?: return@forEach
                    if (k != BallEventKind.KICK) sound(g, k, code % 2, 3f, "")
                }
            }
            "fp" -> if (isHost && g != null) {
                val x = m["x"]?.toFloatOrNull() ?: return; val z = m["z"]?.toFloatOrNull() ?: return
                if (g.players[m.from] == null) g.addPlayer(Player(m.from, room?.players?.get(m.from)?.name ?: "?", teams[m.from] ?: 1))
                g.setPlayer(m.from, x, z, 0f, 0.066f)
            }
            "fk" -> if (isHost && g != null) {
                val ok = g.kick(m.from, m["x"]?.toFloatOrNull() ?: return, m["z"]?.toFloatOrNull() ?: return, m["s"]?.toFloatOrNull() ?: 4f, m["l"]?.toFloatOrNull() ?: 0f)
                if (!ok) return
            }
            "fr" -> if (isHost && g != null && g.ball.groundSpeed < 0.2f) {
                g.ball.place(m["x"]?.toFloatOrNull() ?: return, m["z"]?.toFloatOrNull() ?: return, g.field.ballR)
            }
        }
    }

    // ---------- Ovoz ----------

    override fun onCommand(c: Command): String? {
        if (!playing) return null
        val s = UzText.normalize(c.heard.ifEmpty { c.text })
        fun has(vararg k: String) = k.any { s.contains(it) }
        return when {
            has("to'pni chaqir", "to'pni qaytar", "to'p bu yerga", "to'pni ber") -> { recallBall(); "To'p oldingizda." }
            has("maydonni ko'chir", "maydon shu yerda", "markazla") -> { if (room == null) { anchored = false; "Maydon shu yerga ko'chirildi." } else "Do'stlar bilan o'yinda maydon ko'chirilmaydi." }
            has("hisob", "necha") -> game?.let { g -> if (g.mode == FootballGame.Mode.PENALTY) "${g.score[0]} gol, ${g.shots} zarbadan." else "${g.score[0]} ga ${g.score[1]}." }
            else -> null
        }
    }

    companion object {
        fun register() { Games.register("futbol") { h, m -> FootballScreen(h, m) } }
    }
}

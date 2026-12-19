package uz.m1.v5.konter

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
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
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Actor
import uz.m1.v5.kernel.konter.Anchor
import uz.m1.v5.kernel.konter.Gun
import uz.m1.v5.kernel.konter.KEvent
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.Marker
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.Team
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.cameraNeeded
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.tan

/**
 * Konter kamera (R-401, R-409): haqiqiy kamera ustida jamoaviy otishma. Bomba rejimi, iqtisod, botlar,
 * tarmoqdagi o'yinchilar va kameradagi haqiqiy odamlar (kiyimdagi rangli belgi orqali).
 */
class KonterScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Konter kamera"
    override val edgeToEdge = true

    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val isHost = room?.isHost ?: true
    private val prefs = host.getSharedPreferences("konter", 0)

    // Sozlamalar
    private var team = Team.valueOf(prefs.getString("team", "CT")!!)
    private var marker = Marker.entries[prefs.getInt("marker", 0)]
    private var perTeam = prefs.getInt("perTeam", 3)
    private var scale = prefs.getFloat("scale", 4f)
    private var level = (mode as? PlayMode.Bot)?.level ?: prefs.getInt("level", 2)
    private var useAr = prefs.getBoolean("ar", true)

    private var game: KonterGame? = null
    private var backend: KonterBackend? = null
    private var detector: PersonDetector? = null
    private var sfx: Sfx? = null
    private val anchor = Anchor()
    private val me get() = NetHub.myId
    private var playing = false
    private var anchored = false

    private lateinit var root: FrameLayout
    private lateinit var scene: FrameLayout
    private lateinit var world: WorldView
    private lateinit var hud: HudView
    private lateinit var controls: FrameLayout
    private lateinit var lobby: View
    private lateinit var actionBtn: TextView
    private lateinit var buyBtn: TextView
    private lateinit var scopeBtn: TextView
    private var buyPanel: View? = null
    private val profiles = LinkedHashMap<String, Triple<String, Team, Marker>>()  // id → (ism, jamoa, belgi)

    // Kiritish holati
    private var firing = false
    private var firedThisPress = false
    private var holdingAction = false
    private var scoped = false
    private var lastVsync = 0L
    private var lastNet = 0L
    private var proj = Mat.identity()
    private val bounds = android.graphics.Rect()

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        if (!h.hasCamera) {
            val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Palette.bg) }
            col.addView(header(h, title))
            col.addView(cameraNeeded(h, "Konter haqiqiy kamera ustida o'ynaladi: orqa kamera atrofni ko'rsatadi, dushmanlar shu yerda paydo bo'ladi."))
            root.addView(col)
            return root
        }
        scene = FrameLayout(h)
        world = WorldView(h)
        scene.addView(world, match())
        root.addView(scene, match())
        hud = HudView(h).apply { me = this@KonterScreen.me }
        root.addView(hud, match())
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
        if (!::hud.isInitialized) return
        hud.safeTop = safe.top; hud.safeBottom = safe.bottom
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
        b.addFull(Ui.label(h, "Telefonni tik ushlang, atrofingizda bo'sh joy bo'lsin. Dushmanlar haqiqiy xonangizda paydo bo'ladi: yashiklar ortiga yashirining, yurib bomba nuqtasiga boring.", 14f, Palette.textDim), 4)

        val arOk = ArBackend.ready(host); val arSupported = ArBackend.supported(host)
        b.addFull(section("Harakat"), 16)
        b.addFull(chips(listOf("ARCore (haqiqiy yurish)", "Sensor (qadam)"), if (useAr && arOk) 0 else 1) { useAr = it == 0 }, 6)
        if (!arOk) b.addFull(Ui.label(h, if (arSupported) "ARCore o'rnatilmagan: o'rnatsangiz real yurish santimetr aniqlikda sezildi." else "Bu telefon ARCore'ni qo'llamaydi: sensor rejimi ishlaydi (burilish — giroskop, yurish — qadamlar).", 12f, Palette.warn), 4)
        if (!arOk && arSupported) b.addFull(Ui.button(h, "ARCore o'rnatish", primary = false) {
            runCatching { ArCoreApk.getInstance().requestInstall(host, true) }
        }, 6)
        b.addFull(section("Joy"), 16)
        val scales = listOf(4f, 2f, 1f)
        b.addFull(chips(listOf("Xona (1 qadam = 4 m)", "Hovli (×2)", "Maydon (×1)"), scales.indexOf(scale).coerceAtLeast(0)) { scale = scales[it] }, 6)
        b.addFull(section("Jamoa"), 16)
        b.addFull(chips(listOf("Himoyachilar", "Hujumchilar"), if (team == Team.CT) 0 else 1) { team = if (it == 0) Team.CT else Team.T; announce() }, 6)
        b.addFull(section("Kiyimdagi belgingiz (haqiqiy odamlar bir-birini shu rang bilan otadi)"), 16)
        b.addFull(chips(Marker.entries.map { it.label }, marker.ordinal) { marker = Marker.entries[it]; announce() }, 6)
        if (room == null || isHost) {
            b.addFull(section("Har jamoada (botlar bilan to'ldiriladi)"), 16)
            b.addFull(chips(listOf("1", "2", "3", "4", "5"), perTeam - 1) { perTeam = it + 1 }, 6)
            b.addFull(section("Botlar darajasi"), 16)
            b.addFull(chips(listOf("Oson", "O'rta", "Qiyin"), level - 1) { level = it + 1 }, 6)
        }
        if (room != null) {
            b.addFull(section("Xonadagilar"), 16)
            val list = Ui.label(h, "", 15f).apply { tag = "players" }
            b.addFull(list, 6)
            refreshPlayers(list)
        }
        b.addFull(if (room == null || isHost) Ui.button(h, "Boshlash") { startPressed() }
            else Ui.label(h, "Xona egasi boshlashini kuting…", 15f, Palette.textDim), 22)
        b.addFull(Ui.label(h, "Kadrlar faqat telefonda ishlanadi: saqlanmaydi va hech qayerga yuborilmaydi.", 12f, Palette.textDim), 12)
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

    private fun save() = prefs.edit().putString("team", team.name).putInt("marker", marker.ordinal).putInt("perTeam", perTeam)
        .putFloat("scale", scale).putInt("level", level).putBoolean("ar", useAr).apply()

    private fun refreshPlayers(v: TextView? = lobby.findViewWithTag("players")) {
        val r = room ?: return
        v ?: return
        profiles[me] = Triple(NetHub.myName, team, marker)
        v.text = r.players.values.joinToString("\n") { p ->
            val pr = profiles[p.id]
            "● ${p.name}" + (pr?.let { " — ${it.second.label}, ${it.third.label} belgi" } ?: " — tanlamoqda…")
        }
    }

    private fun announce() {
        room?.send(Msg("kp", me, mapOf("t" to team.name, "m" to marker.ordinal.toString(), "n" to NetHub.myName)))
    }

    // ---------- Boshqaruv tugmalari ----------

    @SuppressLint("ClickableViewAccessibility")
    private fun buildControls() {
        val h = host
        fun round(text: String, size: Int, color: Int): TextView = TextView(h).apply {
            this.text = text; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = if (size > 80) 18f else 13f
            paint.isFakeBoldText = true
            background = pressable(color, h.dp(size / 2f), h.dp(2), 0x66FFFFFF)
        }
        fun place(v: View, size: Int, gravity: Int, mx: Int, my: Int) {
            controls.addView(v, FrameLayout.LayoutParams(h.dp(size), h.dp(size), gravity).apply {
                if (gravity and Gravity.END == Gravity.END) rightMargin = h.dp(mx) else leftMargin = h.dp(mx)
                if (gravity and Gravity.BOTTOM == Gravity.BOTTOM) bottomMargin = h.dp(my) else topMargin = h.dp(my)
            })
        }
        val fire = round("OT", 104, 0xAAD32F2F.toInt())
        fire.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { firing = true; firedThisPress = false; fire.isPressed = true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { firing = false; fire.isPressed = false }
            }
            true
        }
        place(fire, 104, Gravity.BOTTOM or Gravity.END, 18, 110)
        place(round("O'QLASH", 64, 0x99263238.toInt()).apply { setOnClickListener { reload() } }, 64, Gravity.BOTTOM or Gravity.END, 132, 116)
        place(round("QUROL", 64, 0x99263238.toInt()).apply { setOnClickListener { game?.switchGun(me); sfx?.play(Sfx.S.CLICK, 0.6f) } }, 64, Gravity.BOTTOM or Gravity.END, 40, 226)
        place(round("GRANATA", 64, 0x99263238.toInt()).apply { setOnClickListener { grenade() } }, 64, Gravity.BOTTOM or Gravity.END, 120, 196)
        scopeBtn = round("NISHON", 64, 0x99263238.toInt()).apply { setOnClickListener { setScope(!scoped) } }
        place(scopeBtn, 64, Gravity.BOTTOM or Gravity.END, 18, 300)
        actionBtn = TextView(h).apply {
            gravity = Gravity.CENTER; setTextColor(Color.BLACK); textSize = 15f; paint.isFakeBoldText = true
            background = pressable(0xEEFFC24B.toInt(), h.dp(28f)); visibility = View.GONE
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { holdingAction = true; isPressed = true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { holdingAction = false; isPressed = false; game?.cancelPlantDefuse() }
                }
                true
            }
        }
        controls.addView(actionBtn, FrameLayout.LayoutParams(h.dp(220), h.dp(56), Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(16); bottomMargin = h.dp(150) })
        buyBtn = Ui.button(h, "Sotib olish") { toggleBuy() }
        controls.addView(buyBtn, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { rightMargin = h.dp(14); topMargin = h.dp(140) })
        val exit = Ui.button(h, "Chiqish", primary = false) { host.back() }
        controls.addView(exit, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(14); bottomMargin = h.dp(40) })
    }

    private fun toggleBuy() {
        buyPanel?.let { controls.removeView(it); buyPanel = null; return }
        val h = host
        val g = game ?: return
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(16), h.dp(16), h.dp(16), h.dp(16))
            background = uz.m1.v5.ui.rounded(0xEE151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, "Sotib olish · $${g.actors[me]?.money ?: 0}", 17f, bold = true))
        for (item in KonterGame.Item.entries) {
            if (item == KonterGame.Item.KIT && team != Team.CT) continue
            panel.addView(Ui.button(h, "${item.label} — $${item.price}", primary = false) {
                val err = buy(item)
                if (err != null) hud.say(err, 1500) else { sfx?.play(Sfx.S.CLICK); toggleBuy(); toggleBuy() }
            }, LinearLayout.LayoutParams(h.dp(260), ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(8) })
        }
        buyPanel = panel
        controls.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun setScope(on: Boolean) {
        val a = game?.actors?.get(me)
        scoped = on && a?.current == Gun.SNIPER
        val k = if (scoped) 2.6f else 1f
        scene.scaleX = k; scene.scaleY = k
        hud.scoped = scoped
    }

    // ---------- Boshlash ----------

    private fun startPressed() {
        save()
        if (room != null) {
            room.send(Msg("kgo", me, mapOf("p" to perTeam.toString(), "l" to level.toString())))
        }
        begin()
    }

    private fun begin() {
        if (playing) return
        playing = true
        val g = KonterGame(botLevel = level, roundsToWin = 8, authority = isHost)
        g.homeTeam = team
        g.add(Actor(me, NetHub.myName, team, false).also { it.marker = marker })
        if (room != null && isHost) {
            for ((id, pr) in profiles) if (id != me && room.players.containsKey(id))
                g.add(Actor(id, pr.first, pr.second, false).also { it.remote = true; it.marker = pr.third })
        }
        if (isHost) { g.fillBots(perTeam); g.startMatch() }
        game = g
        world.game = g; world.me = me
        hud.game = g; hud.me = me
        anchor.scale = scale
        anchored = false
        root.removeView(lobby)
        controls.visibility = View.VISIBLE
        startBackend()
        sfx = Sfx(host)
        hud.say(if (isHost) "Raund 1 — xarid vaqti" else "Hakamdan holat kutilmoqda…", 2500)
    }

    private fun startBackend() {
        backend?.release()
        val b: KonterBackend = if (useAr && ArBackend.ready(host)) ArBackend(host) else SensorBackend(host, host).also { it.stepLength = 0.7f }
        backend = b
        scene.addView(b.view, 0, match())
        detector = PersonDetector(host)
        b.onBitmap = { bmp, map -> detector?.submit(bmp, map) }
        b.resume()
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { m -> onNet(m) }
            r.onPlayers = { if (!playing) refreshPlayers() }
            announce()
        }
        if (playing) main.post { backend?.resume() }
    }

    override fun onHidden() {
        backend?.release(); backend = null
        detector?.release(); detector = null
        sfx?.release(); sfx = null
        if (::scene.isInitialized) scene.removeViews(0, (scene.childCount - 1).coerceAtLeast(0))
        if (playing) { playing = false; game = null }
    }

    override fun onPauseScreen() { backend?.pause() }
    override fun onResumeScreen() { if (playing) backend?.resume() }

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        val g = game ?: return
        val b = backend ?: return
        val dt = if (lastVsync == 0L) 0f else ((nowMs - lastVsync) / 1000f).coerceAtMost(0.1f)
        lastVsync = nowMs
        val w = world.width; val h = world.height
        if (w == 0) return
        val a = g.actors[me] ?: return
        val pose = b.pose
        hud.status = b.status + (detector?.error?.let { " · $it" } ?: "")
        if (!pose.ok) { hud.invalidate(); return }
        val axes = pose.axes
        if (!anchored) { anchor.reset(pose.real, axes.yaw, a.x, a.z, a.yaw); anchored = true }
        val eyePos = anchor.pos(pose.real, b.realEye)
        val viewM = anchor.view(axes, eyePos)
        proj = b.projection(w, h)
        val fwd = Mat.cameraForward(viewM)
        g.setPose(me, eyePos.x, eyePos.z, Mat.yawOf(fwd), eyePos.y, dt)
        a.crouch = b.realEye && eyePos.y < 1.1f
        // O'q
        if (firing && a.alive && (a.current.auto || !firedThisPress)) {
            if (g.canShoot(a)) { firedThisPress = true; shoot(g, a, Mat.cameraPos(viewM), fwd, w, h) }
            else if (a.ammo() == 0 && !firedThisPress) { firedThisPress = true; sfx?.play(Sfx.S.CLICK); reload() }
        }
        // Bomba
        updateAction(g, a, dt)
        g.update(dt)
        processEvents(g, a)
        // Tarmoq
        if (room != null && nowMs - lastNet > 100) { lastNet = nowMs; netTick(g, a) }
        // Ko'rinish
        world.view = viewM; world.proj = proj
        world.showPersons = detector?.persons ?: emptyList()
        hud.view = viewM
        hud.fovY = Math.toDegrees(2 * atan(1.0 / proj[5])).toFloat()
        hud.onTarget = g.trace(Mat.cameraPos(viewM), fwd, a, a.current.range, assist = true).victim?.let { it.team != a.team } == true ||
            personAtCenter(w, h)?.let { p -> g.actors.values.any { it.marker == p.marker && it.team != a.team && it.alive } } == true
        buyBtn.visibility = if (g.phase == KonterGame.Phase.BUY && a.alive) View.VISIBLE else View.GONE
        if (g.phase != KonterGame.Phase.BUY && buyPanel != null) toggleBuy()
        scopeBtn.visibility = if (a.current == Gun.SNIPER) View.VISIBLE else View.GONE
        if (scoped && a.current != Gun.SNIPER) setScope(false)
        world.invalidate(); hud.invalidate()
    }

    private fun personAtCenter(w: Int, h: Int): Person? = detector?.persons?.firstOrNull { it.contains(w / 2f, h / 2f) && it.marker != null }

    private fun shoot(g: KonterGame, a: Actor, origin: Vec3, dir: Vec3, w: Int, h: Int) {
        val res = g.fire(me, origin, dir) ?: return
        sfx?.play(when (a.current) { Gun.PISTOL -> Sfx.S.PISTOL; Gun.SMG -> Sfx.S.SMG; Gun.RIFLE -> Sfx.S.RIFLE; Gun.SNIPER -> Sfx.S.SNIPER }, 0.9f)
        host.window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        val now = System.currentTimeMillis()
        val gun = Vec3(origin.x, origin.y - 0.25f, origin.z) + Mat.cameraRight(world.view) * 0.15f
        world.fx += Fx(0, gun, res.end, now, 90)
        // Kameradagi haqiqiy odam (belgi rangi bilan).
        val person = personAtCenter(w, h)
        val owner = person?.let { p -> g.actors.values.firstOrNull { it.id != me && it.marker == p.marker && it.alive && !it.bot } }
        val personDist = person?.let { 0.4f * (proj[5] * h / 2) / it.shoulderPx.coerceAtLeast(1f) } ?: Float.MAX_VALUE
        if (owner != null && (res.victim == null || res.dist > personDist)) {
            val head = person.isHead(w / 2f, h / 2f)
            if (isHost) g.hitPerson(me, owner.id, head, personDist)
            else room?.send(Msg("kh", me, mapOf("v" to owner.id, "h" to if (head) "1" else "0", "d" to personDist.toString())))
            markHit(head)
            return
        }
        val v = res.victim ?: return
        if (!isHost) room?.send(Msg("kh", me, mapOf("v" to v.id, "h" to if (res.head) "1" else "0", "d" to res.dist.toString())))
        if (v.team != a.team) markHit(res.head)
        if (!isHost) room?.send(Msg("kf", me, mapOf("x" to res.end.x.toString(), "y" to res.end.y.toString(), "z" to res.end.z.toString())))
    }

    private fun markHit(head: Boolean) {
        val now = System.currentTimeMillis()
        if (head) { hud.headAt = now; sfx?.play(Sfx.S.HEAD) } else { hud.hitAt = now; sfx?.play(Sfx.S.HIT, 0.7f) }
    }

    private fun reload() {
        val g = game ?: return
        g.reload(me)
    }

    private fun grenade() {
        val g = game ?: return
        val origin = Mat.cameraPos(world.view); val dir = Mat.cameraForward(world.view)
        if (isHost) { if (!g.throwGrenade(me, origin, dir)) hud.say("Granata yo'q", 1200) }
        else {
            val a = g.actors[me] ?: return
            if (a.grenades <= 0) { hud.say("Granata yo'q", 1200); return }
            a.grenades--
            room?.send(Msg("kg", me, mapOf("o" to "${origin.x},${origin.y},${origin.z}", "d" to "${dir.x},${dir.y},${dir.z}")))
        }
    }

    private fun buy(item: KonterGame.Item): String? {
        val g = game ?: return "?"
        val err = g.buy(me, item)
        if (err == null && !isHost) room?.send(Msg("kb", me, mapOf("i" to item.name)))
        return err
    }

    private fun updateAction(g: KonterGame, a: Actor, dt: Float) {
        val site = g.siteAt(a.x, a.z)
        val canPlant = a.alive && a.hasBomb && site != null && g.phase == KonterGame.Phase.LIVE && !g.bombPlanted
        val canDefuse = a.alive && a.team == Team.CT && g.bombPlanted && hypot(a.x - g.bombX, a.z - g.bombZ) < 1.6f
        actionBtn.visibility = if (canPlant || canDefuse) View.VISIBLE else View.GONE
        actionBtn.text = if (canPlant) "Bomba qo'yish (bosib turing)" else "Zararsizlantirish (bosib turing)"
        a.holding = holdingAction && (canPlant || canDefuse)
        if (holdingAction && isHost) {
            val p = if (canPlant) g.plant(me, dt) else if (canDefuse) g.defuse(me, dt) else 0f
            hud.progress = if (p in 0.001f..0.999f) p else -1f
            hud.progressLabel = if (canPlant) "Bomba qo'yilmoqda…" else "Zararsizlantirilmoqda…"
        } else hud.progress = if (holdingAction && (canPlant || canDefuse)) 0.5f else -1f
    }

    // ---------- Hodisalar ----------

    private fun processEvents(g: KonterGame, a: Actor) {
        if (g.events.isEmpty()) return
        val list = ArrayList(g.events)
        g.events.clear()
        if (room != null && isHost) pendingEvents += list
        handle(list, g, a)
    }

    private val pendingEvents = ArrayList<KEvent>()

    private fun handle(list: List<KEvent>, g: KonterGame, a: Actor) {
        val now = System.currentTimeMillis()
        fun spatial(x: Float, z: Float): Pair<Float, Float> {
            val d = hypot(x - a.x, z - a.z)
            val vol = (1f / (1f + d * 0.08f)).coerceIn(0.08f, 1f)
            val r = Mat.cameraRight(world.view)
            val dx = x - a.x; val dz = z - a.z
            val pan = if (d < 0.5f) 0f else ((r.x * dx + r.z * dz) / d)
            return vol to pan
        }
        for (e in list) when (e) {
            is KEvent.Shot -> if (e.shooter != me) {
                val (vol, pan) = spatial(e.x, e.z)
                sfx?.play(when (e.gun) { Gun.PISTOL -> Sfx.S.PISTOL; Gun.SMG -> Sfx.S.SMG; Gun.RIFLE -> Sfx.S.RIFLE; Gun.SNIPER -> Sfx.S.SNIPER }, vol, pan)
                val sh = g.actors[e.shooter]
                val start = Vec3(e.x, (sh?.headY ?: 1.6f) - 0.25f, e.z) + Mat.dirFromYaw(sh?.yaw ?: 0f) * 0.6f
                world.fx += Fx(0, start, Vec3(e.endX, e.endY, e.endZ), now, 90)
                world.fx += Fx(1, start, start, now, 60)
            }
            is KEvent.Damage -> if (e.victim == me) {
                hud.damageFrom(e.fromX, e.fromZ); sfx?.play(Sfx.S.HURT)
                host.window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
            is KEvent.Kill -> {
                world.deaths[e.victim] = now
                val k = g.actors[e.killer]?.name ?: "Bomba"
                val v = g.actors[e.victim]?.name ?: "?"
                val mine = e.killer == me || e.victim == me
                hud.feed += Feed("$k  ✕ ${e.gun}${if (e.head) " (bosh)" else ""}  $v", if (mine) 0xFFFFEB3B.toInt() else Color.WHITE, now)
                if (e.killer == me && e.victim != me) hud.say(if (e.head) "Boshga! $v yo'q qilindi" else "$v yo'q qilindi", 1400)
            }
            is KEvent.Explosion -> {
                world.fx += Fx(if (e.big) 3 else 2, Vec3(e.x, 0.6f, e.z), Vec3.ZERO, now, if (e.big) 1400L else 700L)
                val (vol, pan) = spatial(e.x, e.z)
                sfx?.play(if (e.big) Sfx.S.BIG_BOOM else Sfx.S.BOOM, (vol * 1.5f).coerceAtMost(1f), pan)
            }
            is KEvent.Message -> hud.say(e.text, 2500)
            is KEvent.RoundEnd -> {
                hud.say("${e.winner.label} yutdi — ${e.reason}", 4000)
                setScope(false)
            }
            is KEvent.MatchEnd -> matchOver(g, e.winner)
            KEvent.RoundStart -> { anchored = false; hud.say("Raund ${g.round} — xarid vaqti, bomba ${if (a.team == Team.T) "qo'yish" else "himoya"}", 2500); world.deaths.clear() }
            KEvent.BombPlanted -> { sfx?.play(Sfx.S.PLANT); hud.say("Bomba qo'yildi!", 2500) }
            KEvent.BombBeep -> { val (vol, pan) = spatial(g.bombX, g.bombZ); sfx?.play(Sfx.S.BEEP, vol * 0.8f, pan) }
            KEvent.Reload -> sfx?.play(Sfx.S.RELOAD, 0.8f)
        }
    }

    private fun matchOver(g: KonterGame, winner: Team) {
        val a = g.actors[me] ?: return
        val won = a.team == winner
        val vsBot = room == null
        NetHub.record("konter", if (won) Outcome.WIN else Outcome.LOSS, if (vsBot) intArrayOf(1000, 800, 1200, 1600)[level] else 1000,
            vsBot = vsBot, withFriend = room?.players?.keys?.any { it != me && NetHub.friends.containsKey(it) } == true)
        val h = host
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(20))
            background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, if (won) "G'alaba! ${g.scoreT}:${g.scoreCT}" else "Mag'lubiyat ${g.scoreT}:${g.scoreCT}", 22f, if (won) Palette.good else Palette.bad, bold = true))
        val mvp = g.actors.values.maxByOrNull { it.kills * 100 + it.damageDealt / 10 }
        for (t in listOf(Team.CT, Team.T)) {
            panel.addView(Ui.label(h, t.label, 13f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
            for (x in g.actors.values.filter { it.team == t }.sortedByDescending { it.kills })
                panel.addView(Ui.label(h, "${if (x === mvp) "★ " else ""}${x.name}${if (x.bot) " (bot)" else ""} — ${x.kills} / ${x.deaths}, bosh: ${x.headshots}", 15f, if (x.id == me) Palette.accent else Palette.text))
        }
        panel.addView(Ui.button(h, "Yana o'ynash") {
            controls.removeView(panel)
            if (isHost) { g.startMatch(); room?.send(Msg("kgo", me, mapOf("p" to perTeam.toString(), "l" to level.toString()))) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(14) })
        panel.addView(Ui.button(h, "Chiqish", primary = false) { host.back() })
        controls.addView(panel, FrameLayout.LayoutParams(h.dp(320), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    // ---------- Tarmoq ----------

    private fun netTick(g: KonterGame, a: Actor) {
        val r = room ?: return
        if (isHost) {
            val ev = g.encodeEvents(pendingEvents); pendingEvents.clear()
            r.send(Msg("ks", me, mapOf("s" to g.snapshot(), "e" to ev)))
        } else {
            r.send(Msg("kpo", me, mapOf("x" to a.x.toString(), "z" to a.z.toString(), "y" to a.yaw.toString(), "e" to a.eye.toString(),
                "g" to a.current.ordinal.toString(), "h" to if (a.holding) "1" else "0", "c" to if (a.crouch) "1" else "0")))
        }
    }

    private fun onNet(m: Msg) {
        val g = game
        when (m.type) {
            "kp" -> {
                profiles[m.from] = Triple(m["n"] ?: "?", Team.valueOf(m["t"] ?: "CT"), Marker.entries[(m["m"]?.toIntOrNull() ?: 0).coerceIn(0, 3)])
                if (!playing) { refreshPlayers(); if (m["r"] == null) room?.send(Msg("kp", me, mapOf("t" to team.name, "m" to marker.ordinal.toString(), "n" to NetHub.myName, "r" to "1"))) }
            }
            "kgo" -> if (!isHost) { if (!playing) begin() }
            "ks" -> if (!isHost && g != null) {
                g.applySnapshot(m["s"] ?: return, me)
                val a = g.actors[me]
                val ev = g.decodeEvents(m["e"].orEmpty())
                if (a != null) handle(ev, g, a)
            }
            "kpo" -> if (isHost && g != null) {
                val x = m["x"]?.toFloatOrNull() ?: return; val z = m["z"]?.toFloatOrNull() ?: return
                g.setPose(m.from, x, z, m["y"]?.toFloatOrNull() ?: 0f, m["e"]?.toFloatOrNull() ?: 1.45f, 0.1f)
                g.actors[m.from]?.let { ac ->
                    ac.current = Gun.entries[(m["g"]?.toIntOrNull() ?: 0).coerceIn(0, Gun.entries.size - 1)]
                    ac.holding = m["h"] == "1"; ac.crouch = m["c"] == "1"
                }
            }
            "kh" -> if (isHost && g != null) g.hitPerson(m.from, m["v"] ?: return, m["h"] == "1", m["d"]?.toFloatOrNull() ?: 10f)
            "kf" -> if (isHost && g != null) {
                val s = g.actors[m.from] ?: return
                g.events += KEvent.Shot(s.id, s.current, s.x, s.z, m["x"]?.toFloatOrNull() ?: s.x, m["y"]?.toFloatOrNull() ?: 1f, m["z"]?.toFloatOrNull() ?: s.z)
            }
            "kb" -> if (isHost && g != null) runCatching { g.buy(m.from, KonterGame.Item.valueOf(m["i"] ?: "")) }
            "kg" -> if (isHost && g != null) {
                val o = m["o"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                val d = m["d"]?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return
                if (o.size == 3 && d.size == 3) { g.actors[m.from]?.let { it.grenades = maxOf(it.grenades, 1) }; g.throwGrenade(m.from, Vec3(o[0], o[1], o[2]), Vec3(d[0], d[1], d[2])) }
            }
        }
    }

    // ---------- Ovoz ----------

    override fun onCommand(c: Command): String? {
        if (!playing) return null
        val s = UzText.normalize(c.heard.ifEmpty { c.text })
        fun has(vararg k: String) = k.any { s.contains(it) }
        return when {
            has("o'qla", "zaryad", "qayta yukla") -> { reload(); "O'qlanmoqda." }
            has("granata") -> { grenade(); "Granata!" }
            has("almashtir", "qurolni") -> { game?.switchGun(me); "Qurol almashtirildi." }
            has("avtomat") -> buy(KonterGame.Item.RIFLE) ?: "Avtomat olindi."
            has("snayper") -> buy(KonterGame.Item.SNIPER) ?: "Snayper olindi."
            has("zirh") -> buy(KonterGame.Item.ARMOR) ?: "Zirh olindi."
            has("nishon", "yaqinlashtir") -> { setScope(!scoped); null }
            else -> null
        }
    }

    companion object {
        fun register() { Games.register("konter") { h, m -> KonterScreen(h, m) } }
    }
}

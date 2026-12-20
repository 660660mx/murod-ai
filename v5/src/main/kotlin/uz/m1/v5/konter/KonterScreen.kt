package uz.m1.v5.konter

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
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
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Actor
import uz.m1.v5.kernel.konter.Arena
import uz.m1.v5.kernel.konter.Box
import uz.m1.v5.kernel.konter.Device
import uz.m1.v5.kernel.konter.Gun
import uz.m1.v5.kernel.konter.KEvent
import uz.m1.v5.kernel.konter.KMode
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.MapDef
import uz.m1.v5.kernel.konter.Marker
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.MovementOrchestrator
import uz.m1.v5.kernel.konter.Profile
import uz.m1.v5.kernel.konter.Quality
import uz.m1.v5.kernel.konter.QualitySettings
import uz.m1.v5.kernel.konter.Rig
import uz.m1.v5.kernel.konter.RoomScan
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
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Konter kamera (pro): haqiqiy kamera ustida 3D jamoaviy otishma.
 *
 *  - Harakat: real yurish (ARCore yoki qadam) + joystik + ekranni surib burilish + sakrash/cho'kish (MovementOrchestrator).
 *  - Xaritalar: Kvartira, Ombor, Hovli va "Mening xonam" — ARCore skanerlagan haqiqiy xonangiz (devor va mebel to'siq).
 *  - Rejimlar: bomba, jamoaviy jang, omon qolish (to'lqinlar).
 *  - 3D: OpenGL ES 3 — yorug'lik, soya, materiallar, skeletli odamlar, qo'ldagi qurol; ARCore chuqurligi bo'lsa
 *    haqiqiy narsalar virtual narsalarni to'sadi.
 *  - Tarmoq: xona orqali do'stlar bilan (hakam telefon hisoblaydi), kameradagi haqiqiy odamlar kiyim belgisi bilan.
 */
class KonterScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Konter kamera"
    override val edgeToEdge = true
    override val ownsCamera = true

    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val isHost = room?.isHost ?: true
    private val prefs = host.getSharedPreferences("konter", 0)

    // ---------- Sozlamalar ----------
    private var team = Team.valueOf(prefs.getString("team", "CT")!!)
    private var marker = Marker.entries[prefs.getInt("marker", 0).coerceIn(0, Marker.entries.size - 1)]
    private var perTeam = prefs.getInt("perTeam", 3)
    private var level = (mode as? PlayMode.Bot)?.level ?: prefs.getInt("level", 2)
    private var useAr = prefs.getBoolean("ar", true)
    private var kmode = KMode.entries[prefs.getInt("mode", 0).coerceIn(0, KMode.entries.size - 1)]
    private var mapIdx = prefs.getInt("map", 0)
    private var style = MovementOrchestrator.Style.entries[prefs.getInt("style", 0).coerceIn(0, 2)]
    private var realScale = prefs.getFloat("rscale", 1f)
    private var sens = prefs.getFloat("sens", 1f)
    private var forcedProfile: Profile? = prefs.getString("profile", null)?.let { runCatching { Profile.valueOf(it) }.getOrNull() }
    private var depthPref = prefs.getBoolean("depth", true)

    private val maps get() = Arena.ALL
    private val myRoomIdx get() = maps.size
    private val wantsMyRoom get() = room == null && mapIdx == myRoomIdx

    // ---------- Holat ----------
    private var game: KonterGame? = null
    private var backend: KonterBackend? = null
    private var detector: PersonDetector? = null
    private var sfx: Sfx? = null
    private val gl3d = KonterGl()
    private var mo = MovementOrchestrator(MapDef.YARD)
    private lateinit var device: Device
    private lateinit var quality: QualitySettings
    private val me get() = NetHub.myId
    private var playing = false
    private var paused = false
    private var scanning = false
    private var placed = false
    /** "Mening xonam": o'yin real xonaga bog'langan — joy faqat real yurish bilan o'zgaradi. */
    private var anchoredRoom = false
    private var mapVersion = 0
    private var mapBoxes = FloatArray(0)
    private var mapSites = FloatArray(0)
    private var mapShadows = FloatArray(0)
    private val rigs = HashMap<String, Rig>()
    private val fx = ArrayList<Fx>()
    private val deathT = HashMap<String, Float>()
    private val shotT = HashMap<String, Float>()
    private val lastPos = HashMap<String, FloatArray>()
    private val look = LookInput()
    private var crouchOn = false
    private var jumpQueued = false
    private var walkPhase = 0f
    private var lastThermalCheck = 0L
    private var lastScanStat = 0L
    private var scanResult: RoomScan.Result? = null

    // ---------- Ko'rinish ----------
    private lateinit var root: FrameLayout
    private lateinit var scene: FrameLayout
    private lateinit var hud: HudView
    private lateinit var controls: FrameLayout
    private lateinit var lobby: View
    private lateinit var joystick: Joystick
    private lateinit var actionBtn: TextView
    private lateinit var buyBtn: TextView
    private lateinit var scopeBtn: RoundButton
    private lateinit var crouchBtn: RoundButton
    private lateinit var jumpBtn: RoundButton
    private var buyPanel: View? = null
    private var pausePanel: View? = null
    private var scanPanel: LinearLayout? = null
    private var scanInfo: TextView? = null
    private var scanDone: TextView? = null
    private val profiles = LinkedHashMap<String, Triple<String, Team, Marker>>()  // id → (ism, jamoa, belgi)

    // ---------- Kiritish ----------
    private var firing = false
    private var firedThisPress = false
    private var holdingAction = false
    private var scoped = false
    private var lastVsync = 0L
    private var lastNet = 0L
    private var viewM = Mat.identity()
    private var proj = Mat.identity()
    private val bounds = android.graphics.Rect()

    override fun createView(): View {
        val h = host
        device = readDevice()
        quality = Quality.settings(device, forcedProfile)
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        if (!h.hasCamera) {
            val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Palette.bg) }
            col.addView(header(h, title))
            col.addView(cameraNeeded(h, "Konter haqiqiy kamera ustida o'ynaladi: orqa kamera atrofni ko'rsatadi, dushmanlar shu yerda paydo bo'ladi."))
            root.addView(col)
            return root
        }
        scene = FrameLayout(h)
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

    /** Telefon imkoniyati: xotira, yadrolar, ARCore, harorat. */
    private fun readDevice(): Device {
        val am = host.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val ar = ArBackend.ready(host)
        return Device(
            ramMb = (mi.totalMem / (1024 * 1024)).toInt(),
            cores = Runtime.getRuntime().availableProcessors(),
            arcore = ar, depth = ar, thermal = thermal(), sdk = Build.VERSION.SDK_INT,
        )
    }

    private fun thermal(): Int = if (Build.VERSION.SDK_INT >= 29)
        runCatching { (host.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus }.getOrDefault(0) else 0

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
        val host2 = room == null || isHost
        val arOk = ArBackend.ready(host); val arSupported = ArBackend.supported(host)
        b.addFull(Ui.label(h, "Telefonni tik ushlang. Chap pastda joystik — yurish, o'ng tomonni surish — burilish, OT tugmasini bosib turib surish — nishonni to'g'rilash. Real yursangiz ham o'yinda yurasiz.", 14f, Palette.textDim), 4)

        if (host2) {
            b.addFull(section("Rejim"), 16)
            b.addFull(chips(KMode.entries.map { it.label }, kmode.ordinal) { kmode = KMode.entries[it] }, 6)
            b.addFull(Ui.label(h, kmode.about, 12f, Palette.textDim), 4)
            b.addFull(section("Xarita"), 16)
            val names = maps.map { it.name } + if (room == null) listOf("Mening xonam (skaner)") else emptyList()
            b.addFull(chips(names, mapIdx.coerceIn(0, names.size - 1)) { mapIdx = it }, 6)
            if (wantsMyRoom) b.addFull(Ui.label(h, if (arOk) "Xonangizni 20–30 soniya skanerlaysiz: devorlar va mebel o'yinda to'siq bo'ladi, botlar ular ortiga yashirinadi. Harakat faqat real yurish bilan (devordan o'tib ketmaslik uchun)." else "Skaner uchun ARCore kerak — bu telefonda yo'q, oddiy xarita tanlang.", 12f, if (arOk) Palette.textDim else Palette.warn), 4)
        }
        if (!wantsMyRoom) {
            b.addFull(section("Harakat"), 16)
            b.addFull(chips(MovementOrchestrator.Style.entries.map { it.label }, style.ordinal) { style = MovementOrchestrator.Style.entries[it] }, 6)
            if (style != MovementOrchestrator.Style.STICK_ONLY) {
                val scales = listOf(1f, 2f, 4f)
                b.addFull(section("Real qadam (kichik xonada kattaroq)"), 12)
                b.addFull(chips(listOf("×1 (haqiqiy)", "×2", "×4"), scales.indexOf(realScale).coerceAtLeast(0)) { realScale = scales[it] }, 6)
            }
        }
        b.addFull(section("Kamera"), 16)
        b.addFull(chips(listOf("ARCore (aniq yurish)", "Sensor (qadam)"), if (useAr && arOk) 0 else 1) { useAr = it == 0 }, 6)
        if (!arOk) b.addFull(Ui.label(h, if (arSupported) "ARCore o'rnatilmagan: o'rnatsangiz yurish santimetr aniqlikda sezildi va haqiqiy narsalar virtual narsalarni to'sadi." else "Bu telefon ARCore'ni qo'llamaydi: sensor rejimi ishlaydi (burilish — giroskop, yurish — qadam yoki joystik).", 12f, Palette.warn), 4)
        if (!arOk && arSupported) b.addFull(Ui.button(h, "ARCore o'rnatish", primary = false) {
            runCatching { ArCoreApk.getInstance().requestInstall(host, true) }
        }, 6)
        if (kmode != KMode.SURVIVAL || !host2) {
            b.addFull(section("Jamoa"), 16)
            b.addFull(chips(listOf("Himoyachilar", "Hujumchilar"), if (team == Team.CT) 0 else 1) { team = if (it == 0) Team.CT else Team.T; announce() }, 6)
        }
        if (room != null) {
            b.addFull(section("Kiyimdagi belgingiz (bir xonadagi odamlar bir-birini shu rang bilan otadi)"), 16)
            b.addFull(chips(Marker.entries.map { it.label }, marker.ordinal) { marker = Marker.entries[it]; announce() }, 6)
        }
        if (host2) {
            val maxPer = quality.maxBotsPerTeam
            if (kmode != KMode.SURVIVAL) {
                b.addFull(section("Har jamoada (botlar bilan to'ldiriladi)"), 16)
                b.addFull(chips((1..maxPer).map { "$it" }, (perTeam.coerceIn(1, maxPer)) - 1) { perTeam = it + 1 }, 6)
            }
            b.addFull(section("Botlar darajasi"), 16)
            b.addFull(chips(listOf("Oson", "O'rta", "Qiyin"), level - 1) { level = it + 1 }, 6)
        }
        b.addFull(section("Sifat (avto: ${Quality.profile(device).label})"), 16)
        val profs = listOf<Profile?>(null) + Profile.entries
        b.addFull(chips(profs.map { it?.label ?: "Avto" }, profs.indexOf(forcedProfile).coerceAtLeast(0)) {
            forcedProfile = profs[it]; quality = Quality.settings(device, forcedProfile)
        }, 6)
        if (arOk) b.addFull(chips(listOf("Haqiqiy narsalar to'sadi", "To'smasin"), if (depthPref) 0 else 1) { depthPref = it == 0 }, 8)
        if (room != null) {
            b.addFull(section("Xonadagilar"), 16)
            val list = Ui.label(h, "", 15f).apply { tag = "players" }
            b.addFull(list, 6)
            refreshPlayers(list)
        }
        b.addFull(if (host2) Ui.button(h, if (wantsMyRoom) "Xonani skanerlash" else "Boshlash") { startPressed() }
            else Ui.label(h, "Xona egasi boshlashini kuting…", 15f, Palette.textDim), 22)
        b.addFull(Ui.label(h, "Kadrlar faqat telefonda ishlanadi: saqlanmaydi va hech qayerga yuborilmaydi.", 12f, Palette.textDim), 12)
        return ScrollView(h).apply { setBackgroundColor(0xF20B0F17.toInt()); addView(col) }
    }

    private fun rebuildLobby() {
        if (playing || scanning || !::lobby.isInitialized) return
        val i = root.indexOfChild(lobby)
        if (i < 0) return
        root.removeView(lobby)
        lobby = buildLobby()
        root.addView(lobby, i, match())
        onInsets(bounds)
    }

    private fun save() = prefs.edit().putString("team", team.name).putInt("marker", marker.ordinal).putInt("perTeam", perTeam)
        .putInt("level", level).putBoolean("ar", useAr).putInt("mode", kmode.ordinal).putInt("map", mapIdx)
        .putInt("style", style.ordinal).putFloat("rscale", realScale).putFloat("sens", sens)
        .putString("profile", forcedProfile?.name).putBoolean("depth", depthPref).apply()

    private fun refreshPlayers(v: TextView? = if (::lobby.isInitialized) lobby.findViewWithTag("players") else null) {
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

    // ---------- Boshqaruv ----------

    private fun buildControls() {
        val h = host
        val lookPad = LookPad(h, look).apply { onTap = { if (scoped) setScope(false) } }
        controls.addView(lookPad, match())
        joystick = Joystick(h)
        controls.addView(joystick, match())
        fun place(v: View, size: Int, gravity: Int, mx: Int, my: Int) {
            controls.addView(v, FrameLayout.LayoutParams(h.dp(size), h.dp(size), gravity).apply {
                if (gravity and Gravity.END == Gravity.END) rightMargin = h.dp(mx) else leftMargin = h.dp(mx)
                if (gravity and Gravity.BOTTOM == Gravity.BOTTOM) bottomMargin = h.dp(my) else topMargin = h.dp(my)
            })
        }
        val br = Gravity.BOTTOM or Gravity.END
        val fire = RoundButton(h, "OT", 0x99D32F2F.toInt(), look).apply {
            onDown = { firing = true; firedThisPress = false }
            onUp = { firing = false }
        }
        place(fire, 100, br, 22, 92)
        jumpBtn = RoundButton(h, "SAKRASH", 0x88263238.toInt()).apply { onDown = { jumpQueued = true } }
        place(jumpBtn, 60, br, 132, 160)
        crouchBtn = RoundButton(h, "CHO'K", 0x88263238.toInt()).apply { onClick = { crouchOn = !crouchOn; active = crouchOn } }
        place(crouchBtn, 60, br, 132, 84)
        place(RoundButton(h, "O'QLASH", 0x88263238.toInt()).apply { onClick = { reload() } }, 54, br, 26, 206)
        place(RoundButton(h, "QUROL", 0x88263238.toInt()).apply { onClick = { game?.switchGun(me); sfx?.play(Sfx.S.CLICK, 0.6f) } }, 54, br, 88, 236)
        place(RoundButton(h, "GRANATA", 0x88263238.toInt()).apply { onClick = { grenade() } }, 54, br, 200, 116)
        scopeBtn = RoundButton(h, "NISHON", 0x88263238.toInt()).apply { onClick = { setScope(!scoped) } }
        place(scopeBtn, 54, br, 26, 270)
        val pause = RoundButton(h, "II", 0x88263238.toInt()).apply { onClick = { togglePause() } }
        place(pause, 44, Gravity.TOP or Gravity.END, 14, 12)
        actionBtn = TextView(h).apply {
            gravity = Gravity.CENTER; setTextColor(Color.BLACK); textSize = 15f; paint.isFakeBoldText = true
            background = uz.m1.v5.ui.pressable(0xEEFFC24B.toInt(), h.dp(28f)); visibility = View.GONE
            @Suppress("ClickableViewAccessibility")
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { holdingAction = true; isPressed = true }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { holdingAction = false; isPressed = false; game?.cancelPlantDefuse() }
                }
                true
            }
        }
        controls.addView(actionBtn, FrameLayout.LayoutParams(h.dp(230), h.dp(56), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = h.dp(250) })
        buyBtn = Ui.button(h, "Sotib olish") { toggleBuy() }
        controls.addView(buyBtn, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { rightMargin = h.dp(14); topMargin = h.dp(190) })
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

    private fun togglePause() {
        pausePanel?.let { controls.removeView(it); pausePanel = null; paused = false; return }
        val h = host
        paused = room == null   // tarmoqda o'yin to'xtamaydi
        firing = false; joystick.release()
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(18), h.dp(18), h.dp(18))
            background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, if (paused) "Pauza" else "Menyu (o'yin davom etyapti)", 19f, bold = true))
        panel.addView(Ui.label(h, "Burilish sezgirligi", 13f, Palette.textDim).apply { setPadding(0, h.dp(12), 0, h.dp(4)) })
        val sensRow = LinearLayout(h)
        val sensVals = listOf(0.6f, 1f, 1.5f, 2.2f)
        sensVals.forEachIndexed { i, v ->
            sensRow.addView(Ui.chip(h, listOf("Sekin", "O'rta", "Tez", "Juda tez")[i], kotlin.math.abs(sens - v) < 0.01f) { sens = v; save(); togglePause(); togglePause() })
            sensRow.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        }
        panel.addView(android.widget.HorizontalScrollView(h).apply { addView(sensRow) })
        if (!anchoredRoom) {
            panel.addView(Ui.label(h, "Harakat", 13f, Palette.textDim).apply { setPadding(0, h.dp(12), 0, h.dp(4)) })
            val stRow = LinearLayout(h)
            MovementOrchestrator.Style.entries.forEach { st ->
                stRow.addView(Ui.chip(h, st.label, st == style) { style = st; mo.style = st; save(); togglePause(); togglePause() })
                stRow.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
            }
            panel.addView(android.widget.HorizontalScrollView(h).apply { addView(stRow) })
        }
        panel.addView(Ui.label(h, "Sifat: ${quality.profile.label}" + if (gl3d.depthEnabled && (backend as? ArBackend)?.depthOn == true) " · chuqurlik yoqilgan" else "", 12f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
        panel.addView(Ui.button(h, "Davom etish") { togglePause() }, LinearLayout.LayoutParams(h.dp(280), ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(14) })
        panel.addView(Ui.button(h, "Chiqish", primary = false) { host.back() }, LinearLayout.LayoutParams(h.dp(280), ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(8) })
        pausePanel = panel
        controls.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun setScope(on: Boolean) {
        val a = game?.actors?.get(me)
        scoped = on && a?.current == Gun.SNIPER
        backend?.setZoom(if (scoped) 2.6f else 1f)
        hud.scoped = scoped
    }

    // ---------- Boshlash ----------

    private fun startPressed() {
        save()
        if (wantsMyRoom) { startScan(); return }
        if (room != null) room.send(Msg("kgo", me, goArgs()))
        begin(maps[mapIdx.coerceIn(0, maps.size - 1)], kmode)
    }

    private fun goArgs() = mapOf("p" to perTeam.toString(), "l" to level.toString(), "md" to kmode.name, "mp" to mapIdx.coerceIn(0, maps.size - 1).toString())

    private fun ensureBackend(scan: Boolean) {
        if (backend != null) return
        val wantDepth = quality.depthOcclusion && depthPref
        val b: KonterBackend = if ((useAr || scan) && ArBackend.ready(host)) ArBackend(host, findFloor = false, r3d = gl3d, depth = wantDepth)
            else SensorBackend(host, host, gl3d).also { it.stepLength = 0.7f }
        backend = b
        b.grabMs = quality.personGrabMs
        scene.addView(b.view, 0, match())
        if (room != null) {
            detector = PersonDetector(host)
            b.onBitmap = { bmp, map -> detector?.submit(bmp, map) }
        }
        b.resume()
    }

    /** "Mening xonam": avval xonani skanerlash. */
    private fun startScan() {
        if (!ArBackend.ready(host)) { hud.say("Skaner uchun ARCore kerak", 2500); return }
        scanning = true
        root.removeView(lobby)
        ensureBackend(scan = true)
        (backend as? ArBackend)?.scanning = true
        val h = host
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(16), h.dp(18), h.dp(16))
            background = uz.m1.v5.ui.rounded(0xE6151B26.toInt(), h.dp(20f))
        }
        panel.addView(Ui.label(h, "Xonani skanerlash", 18f, bold = true))
        panel.addView(Ui.label(h, "1. Telefonni pastga qaratib polni sekin aylantiring.\n2. Keyin devorlarni va stol, divan kabi mebelni ko'rsating.\n3. Xonaning bir chetida, ichkariga qarab turib \"Tayyor\" ni bosing.", 14f, Palette.textDim).apply { setPadding(0, h.dp(6), 0, h.dp(6)) })
        scanInfo = Ui.label(h, "Pol qidirilmoqda…", 14f, Palette.accent)
        panel.addView(scanInfo)
        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        scanDone = Ui.button(h, "Tayyor") { finishScan() }.also { it.alpha = 0.4f }
        row.addView(scanDone, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        row.addView(Ui.button(h, "Bekor", primary = false) { host.back() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        panel.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(10) })
        scanPanel = panel
        root.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            leftMargin = h.dp(12); rightMargin = h.dp(12); bottomMargin = bounds.bottom + h.dp(16)
        })
    }

    private fun updateScan(nowMs: Long) {
        val b = backend as? ArBackend ?: return
        val pose = b.pose
        hud.status = b.status
        val sc = KScene()
        sc.theta = 0f
        sc.eyeX = pose.real.x; sc.eyeY = pose.real.y; sc.eyeZ = pose.real.z
        sc.scanTris = b.planeTris
        gl3d.scene = sc
        if (nowMs - lastScanStat < 500 || !pose.ok) return
        lastScanStat = nowMs
        val r = RoomScan.build(b.planes, pose.real.x, pose.real.z, pose.axes.yaw, pose.real.y)
        scanResult = r
        val w = r.maxX - r.minX; val d = r.maxZ - r.minZ
        scanInfo?.text = if (!r.floorFound) "Pol qidirilmoqda… telefonni pastga qarating" else
            "Pol: %.1f × %.1f m · devor: %d · mebel: %d".format(w, d, r.wallCount, r.furnitureCount)
        scanDone?.alpha = if (r.floorFound) 1f else 0.4f
    }

    private fun finishScan() {
        val b = backend as? ArBackend ?: return
        val pose = b.pose
        if (!pose.ok) { hud.say("Kamera holati yo'qoldi — biroz aylantiring", 1800); return }
        val r = RoomScan.build(b.planes, pose.real.x, pose.real.z, pose.axes.yaw, pose.real.y)
        if (!r.floorFound) { hud.say("Avval polni ko'rsating", 1800); return }
        b.scanning = false
        scanning = false
        scanPanel?.let { root.removeView(it) }; scanPanel = null
        anchoredRoom = true
        val map = r.map(seed = (System.currentTimeMillis() % 10000).toInt())
        begin(map, kmode)
        // Real xona bilan aynan mos: o'yinchi (0,0) da, qarab turgan tomoni −Z, real qadam = o'yin qadami.
        mo.style = MovementOrchestrator.Style.WALK_ONLY
        mo.realScale = 1f
        mo.reset(0f, 0f, 0f, pose.real, pose.axes.yaw)
        placed = true
    }

    private fun begin(map: MapDef, m: KMode) {
        if (playing) return
        playing = true
        val g = KonterGame(map = map, botLevel = level, roundsToWin = 8, authority = isHost, mode = m)
        g.homeTeam = team
        g.add(Actor(me, NetHub.myName, team, false).also { it.marker = marker })
        if (room != null && isHost) {
            for ((id, pr) in profiles) if (id != me && room.players.containsKey(id))
                g.add(Actor(id, pr.first, pr.second, false).also { it.remote = true; it.marker = pr.third })
        }
        if (isHost) { g.fillBots(perTeam.coerceIn(1, quality.maxBotsPerTeam)); g.startMatch() }
        game = g
        hud.game = g; hud.me = me; hud.mode = m
        mo = MovementOrchestrator(map).apply {
            style = if (anchoredRoom) MovementOrchestrator.Style.WALK_ONLY else this@KonterScreen.style
            realScale = if (anchoredRoom) 1f else this@KonterScreen.realScale
        }
        placed = false
        loadMap(map, m)
        rigs.clear(); fx.clear(); deathT.clear(); shotT.clear(); lastPos.clear()
        if (::lobby.isInitialized) root.removeView(lobby)
        controls.visibility = View.VISIBLE
        jumpBtn.visibility = if (anchoredRoom) View.GONE else View.VISIBLE
        joystick.visibility = if (anchoredRoom || style == MovementOrchestrator.Style.WALK_ONLY) View.GONE else View.VISIBLE
        ensureBackend(scan = false)
        gl3d.depthEnabled = quality.depthOcclusion && depthPref
        if (sfx == null) sfx = Sfx(host)
        hud.say(when {
            !isHost -> "Hakamdan holat kutilmoqda…"
            m == KMode.TDM -> "Jamoaviy jang — ${g.killsToWin} ta o'ldirgan jamoa yutadi"
            m == KMode.SURVIVAL -> "Omon qolish — dushmanlar keladi!"
            else -> "Raund 1 — xarid vaqti"
        }, 2500)
        if (!prefs.getBoolean("hintShown", false)) {
            hud.hint = if (anchoredRoom) "Real yuring — o'yinda ham yurasiz.\nDevorlaringiz o'q va botlarni to'sadi." else "Chap pastda joystik · o'ngni surib buriling\nOT ni bosib turib surish — nishonni to'g'rilash"
            main.postDelayed({ hud.hint = null }, 7000)
            prefs.edit().putBoolean("hintShown", true).apply()
        }
    }

    /** Xaritani GPU sahnasi uchun tayyorlash (bir marta). */
    private fun loadMap(map: MapDef, m: KMode) {
        mapVersion++
        mapBoxes = FloatArray(map.boxes.size * 6).also { a ->
            map.boxes.forEachIndexed { i, b -> a[i * 6] = b.x0; a[i * 6 + 1] = b.z0; a[i * 6 + 2] = b.x1; a[i * 6 + 3] = b.z1; a[i * 6 + 4] = b.h; a[i * 6 + 5] = b.kind.ordinal.toFloat() }
        }
        mapSites = if (m == KMode.BOMB) FloatArray(map.sites.size * 3).also { a -> map.sites.forEachIndexed { i, s -> a[i * 3] = s.x; a[i * 3 + 1] = s.z; a[i * 3 + 2] = s.r } } else FloatArray(0)
        val vis = map.boxes.filter { it.kind != Box.Kind.REAL }
        mapShadows = FloatArray(vis.size * 5).also { a ->
            vis.forEachIndexed { i, b -> a[i * 5] = (b.x0 + b.x1) / 2; a[i * 5 + 1] = (b.z0 + b.z1) / 2; a[i * 5 + 2] = (b.x1 - b.x0) / 2 + 0.18f; a[i * 5 + 3] = (b.z1 - b.z0) / 2 + 0.18f; a[i * 5 + 4] = 0.75f }
        }
    }

    override fun onShown() {
        room?.let { r ->
            r.onMessage = { m -> onNet(m) }
            r.onPlayers = { if (!playing) refreshPlayers() }
            announce()
        }
        if (playing || scanning) main.post { backend?.resume() }
    }

    override fun onHidden() {
        backend?.release(); backend = null
        detector?.release(); detector = null
        sfx?.release(); sfx = null
        if (::scene.isInitialized) scene.removeAllViews()
        if (playing) { playing = false; game = null }
        scanning = false
    }

    override fun onPauseScreen() { backend?.pause() }
    override fun onResumeScreen() { if (playing || scanning) backend?.resume() }

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        val dt = if (lastVsync == 0L) 0f else ((nowMs - lastVsync) / 1000f).coerceAtMost(0.1f)
        lastVsync = nowMs
        if (scanning) { updateScan(nowMs); return }
        val g = game ?: return
        val b = backend ?: return
        val w = root.width; val h = root.height
        if (w == 0) return
        val a = g.actors[me] ?: return
        val pose = b.pose
        hud.status = b.status + (detector?.error?.let { " · $it" } ?: "")
        checkThermal(nowMs)
        val axes = pose.axes
        val realYaw = axes.yaw
        val real = if (pose.ok) pose.real else null
        if (!placed) {
            // Birinchi haqiqiy kamera holatini kutamiz — aks holda burilish keyin sakraydi.
            if (!pose.ok) { hud.invalidate(); return }
            mo.reset(a.x, a.z, a.yaw, real, realYaw); placed = true
        }
        val turnDx = look.take() / w * sens
        val stickX = if (paused) 0f else joystick.stickX
        val stickY = if (paused) 0f else joystick.stickY
        if (!paused) {
            mo.update(dt, real, realYaw, pose.ok, stickX, stickY, turnDx, jumpQueued, crouchOn, b.realEye)
        }
        jumpQueued = false
        viewM = mo.view(axes)
        proj = b.projection(w, h)
        val fwd = Mat.cameraForward(viewM)
        val eyePos = Vec3(mo.x, mo.eyeY, mo.z)
        if (!paused) {
            g.setPose(me, mo.x, mo.z, mo.yaw, mo.eyeY, dt)
            // O'yin chegarasi (xarid vaqtida spawn atrofi, xarita cheti) — joystik o'yinchisi shu yerda to'xtaydi.
            if (!anchoredRoom && a.alive && hypot(a.x - mo.x, a.z - mo.z) > 0.02f) mo.place(a.x, a.z)
            a.crouch = crouchOn || mo.eyeY < 1.15f
            // O'q
            if (firing && a.alive && (a.current.auto || !firedThisPress)) {
                if (g.canShoot(a)) { firedThisPress = true; shoot(g, a, eyePos, fwd, w, h) }
                else if (a.ammo() == 0 && !firedThisPress) { firedThisPress = true; sfx?.play(Sfx.S.CLICK); reload() }
            }
            updateAction(g, a, dt)
            g.update(dt)
            // Qayta tug'ilish yoki yangi raund: joy o'yin bergan spawn'ga ko'chadi.
            if (!anchoredRoom && hypot(a.x - mo.x, a.z - mo.z) > 0.75f) mo.reset(a.x, a.z, a.yaw, real, realYaw)
        }
        processEvents(g, a)
        if (room != null && nowMs - lastNet > 100) { lastNet = nowMs; netTick(g, a) }
        // Ko'rinish
        buildScene(g, a, dt, nowMs)
        hud.view = viewM
        hud.fovY = Math.toDegrees(2 * atan(1.0 / proj[5])).toFloat()
        val persons = detector?.persons ?: emptyList()
        hud.persons = persons
        hud.onTarget = g.trace(eyePos, fwd, a, a.current.range, assist = true).victim?.let { it.team != a.team } == true ||
            personAtCenter(w, h)?.let { p -> g.actors.values.any { it.marker == p.marker && it.team != a.team && it.alive } } == true
        buyBtn.visibility = if (g.phase == KonterGame.Phase.BUY && a.alive && kmode == KMode.BOMB) View.VISIBLE else View.GONE
        if (g.phase != KonterGame.Phase.BUY && buyPanel != null) toggleBuy()
        scopeBtn.visibility = if (a.current == Gun.SNIPER) View.VISIBLE else View.GONE
        if (scoped && a.current != Gun.SNIPER) setScope(false)
        hud.invalidate()
    }

    private fun checkThermal(nowMs: Long) {
        if (nowMs - lastThermalCheck < 10_000) return
        lastThermalCheck = nowMs
        val th = thermal()
        if (th >= 3 && quality.profile != Profile.LOW) {
            quality = Quality.settings(device.copy(thermal = th), Quality.cooler(quality.profile))
            gl3d.depthEnabled = quality.depthOcclusion && depthPref
            backend?.grabMs = quality.personGrabMs
            hud.say("Telefon qizidi — sifat pasaytirildi (${quality.profile.label})", 2500)
        }
    }

    // ---------- 3D sahna ----------

    private val teamUniform = mapOf(Team.CT to floatArrayOf(0.24f, 0.33f, 0.48f), Team.T to floatArrayOf(0.58f, 0.47f, 0.30f))
    private val teamPants = mapOf(Team.CT to floatArrayOf(0.17f, 0.20f, 0.26f), Team.T to floatArrayOf(0.33f, 0.29f, 0.22f))
    private val teamHelmet = mapOf(Team.CT to floatArrayOf(0.16f, 0.22f, 0.32f), Team.T to floatArrayOf(0.36f, 0.30f, 0.20f))
    private val skin = floatArrayOf(0.76f, 0.58f, 0.45f)
    private val boots = floatArrayOf(0.09f, 0.09f, 0.1f)
    private val gunCol = floatArrayOf(0.1f, 0.1f, 0.11f)

    private fun buildScene(g: KonterGame, a: Actor, dt: Float, nowMs: Long) {
        val sc = KScene()
        sc.theta = mo.theta; sc.eyeX = mo.x; sc.eyeY = mo.eyeY; sc.eyeZ = mo.z
        sc.boxes = mapBoxes; sc.mapVersion = mapVersion; sc.sites = mapSites
        // Odamlar
        val shown = g.actors.values.filter { o ->
            if (o.id == me) return@filter false
            if (o.alive) return@filter true
            val dead = g.t - (deathT[o.id] ?: o.diedAt)
            dead in 0f..5f
        }
        val nParts = shown.size * Rig.Part.entries.size
        sc.parts = FloatArray(nParts * 16); sc.partColors = FloatArray(nParts * 3); sc.partShapes = IntArray(nParts)
        val shadowList = FloatArray(shown.size * 5 + 10 * 5)
        var ns = 0
        var pi = 0
        for (o in shown) {
            // Tezlik (tarmoqdagi o'yinchilar uchun ham) — joy o'zgarishidan.
            val lp = lastPos.getOrPut(o.id) { floatArrayOf(o.x, o.z, 0f) }
            val inst = if (dt > 0f) hypot(o.x - lp[0], o.z - lp[1]) / dt else 0f
            lp[2] = lp[2] * 0.8f + 0.2f * inst.coerceAtMost(8f); lp[0] = o.x; lp[1] = o.z
            val spd = if (o.alive) lp[2] else 0f
            val rig = rigs.getOrPut(o.id) { Rig() }
            rig.advance(dt, spd)
            val deadAge = if (o.alive) -1f else g.t - (deathT[o.id] ?: o.diedAt)
            val shotAge = g.t - maxOf(o.lastShotAt, shotT[o.id] ?: -10f)
            // Nishonga qarash: menga qarab otayotgan bo'lsa — mening boshimga.
            val pitch = if (shotAge < 1f) kotlin.math.atan2(mo.eyeY - 1.45f, hypot(mo.x - o.x, mo.z - o.z).coerceAtLeast(0.5f)).coerceIn(-0.6f, 0.6f) else 0f
            val pose = rig.pose(o.x, o.z, o.yaw, spd, o.crouch, pitch, shotAge, deadAge, o.armor > 0)
            val cols = arrayOf(teamUniform[o.team]!!, skin, teamPants[o.team]!!, boots, gunCol, teamHelmet[o.team]!!)
            for (k in pose.parts.indices) {
                System.arraycopy(pose.parts[k], 0, sc.parts, pi * 16, 16)
                val c = cols[pose.colorIdx[k]]
                sc.partColors[pi * 3] = c[0]; sc.partColors[pi * 3 + 1] = c[1]; sc.partColors[pi * 3 + 2] = c[2]
                sc.partShapes[pi] = if (k == Rig.Part.HEAD.ordinal || k == Rig.Part.HELMET.ordinal) 1 else 0
                pi++
            }
            if (quality.shadows) {
                shadowList[ns * 5] = o.x; shadowList[ns * 5 + 1] = o.z; shadowList[ns * 5 + 2] = 0.34f; shadowList[ns * 5 + 3] = 0.34f
                shadowList[ns * 5 + 4] = if (o.alive) 0.85f else 0.5f; ns++
            }
        }
        sc.partCount = pi
        // Granata va bomba
        val props = ArrayList<Float>()
        val glows = ArrayList<Float>()
        for (gr in g.grenades) {
            props += listOf(gr.x, gr.y, gr.z, 0.08f, 0.2f, 0.26f, 0.17f)
            if (quality.shadows && ns < shadowList.size / 5) { shadowList[ns * 5] = gr.x; shadowList[ns * 5 + 1] = gr.z; shadowList[ns * 5 + 2] = 0.08f; shadowList[ns * 5 + 3] = 0.08f; shadowList[ns * 5 + 4] = 0.6f; ns++ }
        }
        if (g.bombPlanted) {
            props += listOf(g.bombX, 0.07f, g.bombZ, 0.22f, 0.22f, 0.09f, 0.07f)
            if ((nowMs / 250) % 2 == 0L) glows += listOf(g.bombX, 0.2f, g.bombZ, 0.12f, 0f, 2f)
        }
        sc.props = props.toFloatArray(); sc.propCount = props.size / 7
        // Soyalar: xarita (o'zgarmas) + odamlar
        if (quality.shadows) {
            sc.shadows = mapShadows + shadowList.copyOf(ns * 5); sc.shadowCount = mapShadows.size / 5 + ns
        }
        // Effektlar
        val tr = ArrayList<Float>()
        val it = fx.iterator()
        while (it.hasNext()) {
            val f = it.next()
            val k = (nowMs - f.start).toFloat() / f.dur
            if (k >= 1f) { it.remove(); continue }
            when (f.kind) {
                0 -> tr += listOf(f.a.x, f.a.y, f.a.z, f.b.x, f.b.y, f.b.z, k)
                1 -> glows += listOf(f.a.x, f.a.y, f.a.z, 0.16f, k, 0f)
                2 -> glows += listOf(f.a.x, 0.6f, f.a.z, 2.2f, k, 1f)
                3 -> glows += listOf(f.a.x, 0.8f, f.a.z, 4.5f, k, 1f)
            }
        }
        sc.tracers = tr.toFloatArray(); sc.tracerCount = tr.size / 7
        sc.glows = glows.toFloatArray(); sc.glowCount = glows.size / 6
        // Qo'ldagi qurol
        if (a.alive && !scoped) {
            sc.vmGun = a.current.ordinal
            val since = g.t - a.lastShotAt
            sc.vmRecoil = if (since in 0f..0.12f) 1f - since / 0.12f else 0f
            sc.vmFlash = if (since in 0f..0.05f) 1f - since / 0.05f else 0f
            sc.vmReload = if (a.reloading(g.t)) sin(((a.reloadUntil - g.t) / a.current.reloadS).coerceIn(0f, 1f) * Math.PI.toFloat()) else 0f
            walkPhase += dt * (2f + mo.speed * 2.2f)
            val bob = (mo.speed / 3.6f).coerceIn(0f, 1f)
            sc.vmBobX = sin(walkPhase * 3.1f) * 0.012f * bob
            sc.vmBobY = -kotlin.math.abs(cos(walkPhase * 3.1f)) * 0.014f * bob
        }
        gl3d.scene = sc
    }

    // ---------- O'q, granata, xarid ----------

    private fun personAtCenter(w: Int, h: Int): Person? = detector?.persons?.firstOrNull { it.contains(w / 2f, h / 2f) && it.marker != null }

    private fun shoot(g: KonterGame, a: Actor, origin: Vec3, dir: Vec3, w: Int, h: Int) {
        val res = g.fire(me, origin, dir) ?: return
        sfx?.play(when (a.current) { Gun.PISTOL -> Sfx.S.PISTOL; Gun.SMG -> Sfx.S.SMG; Gun.RIFLE -> Sfx.S.RIFLE; Gun.SNIPER -> Sfx.S.SNIPER }, 0.9f)
        host.window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        val now = System.currentTimeMillis()
        val gun = Vec3(origin.x, origin.y - 0.2f, origin.z) + Mat.cameraRight(viewM) * 0.17f + dir * 0.5f
        fx += Fx(0, gun, res.end, now, 90)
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

    private fun reload() { game?.reload(me) }

    private fun grenade() {
        val g = game ?: return
        val origin = Mat.cameraPos(viewM); val dir = Mat.cameraForward(viewM)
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
        if (g.mode != KMode.BOMB) { actionBtn.visibility = View.GONE; return }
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
            val r = Mat.cameraRight(viewM)
            val dx = x - a.x; val dz = z - a.z
            val pan = if (d < 0.5f) 0f else ((r.x * dx + r.z * dz) / d)
            return vol to pan
        }
        for (e in list) when (e) {
            is KEvent.Shot -> if (e.shooter != me) {
                shotT[e.shooter] = g.t
                val (vol, pan) = spatial(e.x, e.z)
                sfx?.play(when (e.gun) { Gun.PISTOL -> Sfx.S.PISTOL; Gun.SMG -> Sfx.S.SMG; Gun.RIFLE -> Sfx.S.RIFLE; Gun.SNIPER -> Sfx.S.SNIPER }, vol, pan)
                val sh = g.actors[e.shooter]
                val crouch = sh?.crouch == true
                val start = Vec3(e.x, if (crouch) 0.95f else 1.35f, e.z) + Mat.dirFromYaw(sh?.yaw ?: 0f) * 0.75f
                fx += Fx(0, start, Vec3(e.endX, e.endY, e.endZ), now, 90)
                fx += Fx(1, start, start, now, 60)
            }
            is KEvent.Damage -> if (e.victim == me) {
                hud.damageFrom(e.fromX, e.fromZ); sfx?.play(Sfx.S.HURT)
                host.window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
            is KEvent.Kill -> {
                deathT[e.victim] = g.t
                val k = g.actors[e.killer]?.name ?: "Bomba"
                val v = g.actors[e.victim]?.name ?: "?"
                val mine = e.killer == me || e.victim == me
                hud.feed += Feed("$k  ✕ ${e.gun}${if (e.head) " (bosh)" else ""}  $v", if (mine) 0xFFFFEB3B.toInt() else Color.WHITE, now)
                if (e.killer == me && e.victim != me) hud.say(if (e.head) "Boshga! $v yo'q qilindi" else "$v yo'q qilindi", 1400)
                if (e.victim == me) { setScope(false); firing = false }
            }
            is KEvent.Explosion -> {
                fx += Fx(if (e.big) 3 else 2, Vec3(e.x, 0.6f, e.z), Vec3.ZERO, now, if (e.big) 1400L else 700L)
                val (vol, pan) = spatial(e.x, e.z)
                sfx?.play(if (e.big) Sfx.S.BIG_BOOM else Sfx.S.BOOM, (vol * 1.5f).coerceAtMost(1f), pan)
            }
            is KEvent.Message -> hud.say(e.text, 2500)
            is KEvent.RoundEnd -> {
                hud.say("${e.winner.label} yutdi — ${e.reason}", 4000)
                setScope(false)
            }
            is KEvent.MatchEnd -> matchOver(g, e.winner)
            KEvent.RoundStart -> {
                if (g.mode == KMode.BOMB) hud.say("Raund ${g.round} — xarid vaqti, bomba ${if (a.team == Team.T) "qo'yish" else "himoya"}", 2500)
                deathT.clear()
                mo.recalibrateEye(backend?.pose?.real)
            }
            KEvent.BombPlanted -> { sfx?.play(Sfx.S.PLANT); hud.say("Bomba qo'yildi!", 2500) }
            KEvent.BombBeep -> { val (vol, pan) = spatial(g.bombX, g.bombZ); sfx?.play(Sfx.S.BEEP, vol * 0.8f, pan) }
            KEvent.Reload -> sfx?.play(Sfx.S.RELOAD, 0.8f)
        }
    }

    private fun matchOver(g: KonterGame, winner: Team) {
        val a = g.actors[me] ?: return
        val won = if (g.mode == KMode.SURVIVAL) g.scoreCT >= 3 else a.team == winner
        val vsBot = room == null
        NetHub.record("konter", if (won) Outcome.WIN else Outcome.LOSS, if (vsBot) intArrayOf(1000, 800, 1200, 1600)[level] else 1000,
            vsBot = vsBot, withFriend = room?.players?.keys?.any { it != me && NetHub.friends.containsKey(it) } == true)
        val h = host
        firing = false; setScope(false)
        val panel = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(20))
            background = uz.m1.v5.ui.rounded(0xF0151B26.toInt(), h.dp(20f))
        }
        val title = when (g.mode) {
            KMode.SURVIVAL -> "${g.scoreCT} ta to'lqinga chidadingiz"
            else -> (if (won) "G'alaba! " else "Mag'lubiyat ") + "${g.scoreT}:${g.scoreCT}"
        }
        panel.addView(Ui.label(h, title, 22f, if (won) Palette.good else Palette.bad, bold = true))
        val mvp = g.actors.values.maxByOrNull { it.kills * 100 + it.damageDealt / 10 }
        for (t in listOf(Team.CT, Team.T)) {
            val members = g.actors.values.filter { it.team == t }
            if (members.isEmpty()) continue
            panel.addView(Ui.label(h, t.label, 13f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
            for (x in members.sortedByDescending { it.kills }.take(6))
                panel.addView(Ui.label(h, "${if (x === mvp) "★ " else ""}${x.name}${if (x.bot) " (bot)" else ""} — ${x.kills} / ${x.deaths}, bosh: ${x.headshots}", 15f, if (x.id == me) Palette.accent else Palette.text))
        }
        panel.addView(Ui.button(h, "Yana o'ynash") {
            controls.removeView(panel)
            if (isHost) { g.startMatch(); room?.send(Msg("kgo", me, goArgs())) }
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
                profiles[m.from] = Triple(m["n"] ?: "?", Team.valueOf(m["t"] ?: "CT"), Marker.entries[(m["m"]?.toIntOrNull() ?: 0).coerceIn(0, Marker.entries.size - 1)])
                if (!playing) { refreshPlayers(); if (m["r"] == null) room?.send(Msg("kp", me, mapOf("t" to team.name, "m" to marker.ordinal.toString(), "n" to NetHub.myName, "r" to "1"))) }
            }
            "kgo" -> if (!isHost && !playing) {
                val md = runCatching { KMode.valueOf(m["md"] ?: "BOMB") }.getOrDefault(KMode.BOMB)
                val mp = (m["mp"]?.toIntOrNull() ?: 0).coerceIn(0, maps.size - 1)
                kmode = md
                begin(maps[mp], md)
            }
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
            has("cho'k", "o'tir") -> { crouchOn = !crouchOn; crouchBtn.active = crouchOn; null }
            has("sakra") -> { jumpQueued = true; null }
            has("pauza", "to'xtat") -> { togglePause(); null }
            else -> null
        }
    }

    companion object {
        fun register() { Games.register("konter") { h, m -> KonterScreen(h, m) } }
    }
}


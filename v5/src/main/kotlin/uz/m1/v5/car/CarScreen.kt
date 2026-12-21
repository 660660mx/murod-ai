package uz.m1.v5.car

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HeadAnalysis
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.car.CarCollision
import uz.m1.v5.kernel.car.CarPhysics
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.Environment
import uz.m1.v5.kernel.car.LatLon
import uz.m1.v5.kernel.car.Traffic
import uz.m1.v5.kernel.car.UzNav
import uz.m1.v5.kernel.car.Walker
import uz.m1.v5.kernel.konter.Rig
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.konter.Joystick
import uz.m1.v5.konter.LookInput
import uz.m1.v5.konter.LookPad
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Mashina (GTA uslubida): o'yin mashinangiz yonida piyoda boshlanadi — yurib (yoki yugurib) haydovchi eshigiga borasiz
 * va "O'tirish" bilan haydaysiz, to'xtab "Chiqish" bilan tushasiz. Haqiqiy Toshkent ko'chalari (OpenStreetMap),
 * transport, sutka vaqti va haqiqiy ob-havo. Kabinada: rul, asboblar paneli, markaziy ekranda haqiqiy xarita va tezlik,
 * salon va ikki yon ko'zgu (haqiqiy aks), bosh burilishi bilan atrofga qarash (old kamera, ixtiyoriy).
 * Haqiqiy xarita va GPS: joyingiz, yo'l (OSRM), burilishlar, km, vaqt, yetib borish soati, ovozli ko'rsatma.
 * Monitor: Navigator, YouTube, Brauzer, Chat, Ratsiya, Botlar, O'yinlar — xarita doim ko'rinib turadi.
 */
class CarScreen(host: MainActivity, private val mode: PlayMode) : Screen(host), SensorEventListener {
    override val title = "Mashina: Toshkent"
    override val edgeToEdge = true
    override val features: Set<Feature> get() = if (!onFoot && camMode == 1 && headLook) setOf(Feature.FACE) else emptySet()

    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val prefs = host.getSharedPreferences("mashina", 0)
    private val me get() = NetHub.myId

    private var city: CityData? = null
    private var renderer: CarRenderer? = null
    private var gl: GLSurfaceView? = null
    private val car = CarPhysics()
    private var traffic: Traffic? = null
    private val env = Environment()
    private val sound = EngineSound()
    private val tiles = TileCache(host)
    private val geo = GeoLocator(host)
    private var nav: NavController? = null
    private var monitor: Monitor? = null
    private var monitorShown = false

    // Piyoda
    private val walker = Walker()
    private val rig = Rig()
    private var onFoot = true
    private var running = false
    private val look = LookInput()
    private var orbitYaw = 0f
    private var lastLook = 0L
    private val walkerColors = FloatArray(Rig.PARTS.size * 3)

    // Kamera va kabina
    private var camMode = prefs.getInt("cam", 0)  // 0 orqadan, 1 kabina, 2 yuqoridan
    private var chaseYaw = 0f
    private var dragYaw = 0f
    private var headLook = prefs.getBoolean("headLook", false)
    @Volatile private var headYaw = 0f
    @Volatile private var headPitch = 0f
    @Volatile private var headAt = 0L
    private var lookYaw = 0f; private var lookPitch = 0f
    private val camPos = FloatArray(3); private var camInit = false

    // GPS va navigator
    private var gpsSource = prefs.getBoolean("gps", false)
    private var firstFix = true
    private var lastNav = 0L; private var lastMini = 0L

    // Boshqaruv
    private var gas = 0f; private var brake = 0f; private var handbrake = false
    private var steerTouch = 0f; private var steerTilt = 0f
    private var tilt = prefs.getBoolean("tilt", true)
    private var lights = false
    private var realTime = prefs.getBoolean("realTime", true)
    private var bodyColor = prefs.getInt("color", 0xFF1F4E9A.toInt())
    private var lastVsync = 0L; private var simT = 0f; private var lastNet = 0L; private var shake = 0f
    private val others = HashMap<String, FloatArray>() // id → x,z,yaw,color,time
    private var rotation = Surface.ROTATION_0

    // Kabina ekrani (xarita + tezlik), 2 ta bitmap navbat bilan
    private var screenMap: RealMapView? = null
    private val screenBmp = arrayOfNulls<Bitmap>(2)
    private var screenIdx = 0; private var lastScreen = 0L

    private lateinit var root: FrameLayout
    private lateinit var hud: Hud
    private lateinit var mini: RealMapView
    private lateinit var banner: NavBanner
    private lateinit var controls: FrameLayout
    private lateinit var loading: TextView
    private var wheelView: WheelView? = null
    private var joystick: Joystick? = null
    private var enterBtn: TextView? = null
    private var exitBtn: TextView? = null
    private var menu: View? = null
    private val bounds = android.graphics.Rect()
    private var sensors: SensorManager? = null

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        loading = Ui.label(h, "Toshkent yuklanmoqda…", 17f).apply { gravity = Gravity.CENTER }
        root.addView(loading, match())
        thread(name = "shahar-yuklash") {
            val c = try { host.assets.open("city/tashkent.bin").use { CityData.decode(it.readBytes()) } } catch (e: Exception) { null }
            c?.graph // grafni ham oldindan quramiz
            main.post { if (c == null) loading.text = "Shahar faylini o'qib bo'lmadi" else onCity(c) }
        }
        return root
    }

    private fun onCity(c: CityData) {
        city = c
        val h = host
        // Boshlanish: Amir Temur xiyoboni yonidagi katta ko'cha (GPS joyi o'yin xaritasida bo'lsa — o'sha yerda).
        c.nearestRoad(70f, 0f, 200f)?.let { placeCar(it) }
        traffic = Traffic(c).also { it.maxCars = 36 }
        nav = NavController(h, c).also { n -> n.onToast = { s -> if (::hud.isInitialized) hud.toast(s) } }
        val rd = CarRenderer(c)
        renderer = rd
        val g = GLSurfaceView(h).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(rd)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        gl = g
        root.removeAllViews()
        root.addView(g, match())
        hud = Hud(h)
        root.addView(hud, match())
        controls = FrameLayout(h)
        root.addView(controls, match())
        mini = RealMapView(h, tiles, mini = true).apply {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, h.dp(16f)) } }
            elevation = h.dp(4f)
            setOnClickListener { openMonitor(Monitor.T_NAV) }
        }
        root.addView(mini, FrameLayout.LayoutParams(h.dp(196), h.dp(124), Gravity.TOP or Gravity.END).apply { topMargin = h.dp(60); rightMargin = h.dp(10) })
        banner = NavBanner(h, compact = true).apply { visibility = View.GONE }
        root.addView(banner, FrameLayout.LayoutParams(h.dp(330), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { topMargin = h.dp(60); leftMargin = h.dp(10) })
        setupWalkerColors()
        buildControls()
        applyRealTime()
        onInsets(bounds)
        sound.engineOn = false
        sound.start()
        startSensors()
        // Haqiqiy joy: ruxsat so'raladi, joylashuv o'chiq bo'lsa yoqish taklif qilinadi.
        geo.onFix = { ll -> onGps(ll) }
        geo.start { s -> hud.toast(s) }
        h.pegasus.speaker.say("Toshkentga xush kelibsiz. Mashinangiz yoningizda: eshik oldiga borib, O'tirish tugmasini bosing.")
    }

    private fun match() = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    private fun placeCar(hit: CityData.RoadHit) {
        val c = city ?: return
        val r = c.roads[hit.road]; val s = hit.seg
        car.place(hit.x, hit.z, atan2(r.xs[s + 1] - r.xs[s], -(r.zs[s + 1] - r.zs[s])))
        // Odam haydovchi eshigi yonida, mashinaga qarab turadi.
        val (dx, dz) = Walker.door(car)
        walker.place(dx - car.rightX * 1.1f, dz - car.rightZ * 1.1f, PI.toFloat() / 2 - car.yaw + PI.toFloat())
        // Kamera odam orqasida, mashinaga qarab (biroz yon tomondan).
        orbitYaw = walker.yaw - 0.35f
        camInit = false
    }

    private fun setupWalkerColors() {
        val skin = floatArrayOf(0.80f, 0.62f, 0.50f); val shirt = floatArrayOf(0.16f, 0.32f, 0.55f); val pants = floatArrayOf(0.15f, 0.16f, 0.2f)
        val shoes = floatArrayOf(0.08f, 0.08f, 0.09f); val hair = floatArrayOf(0.1f, 0.08f, 0.07f)
        for (p in Rig.PARTS) {
            val col = when (p) {
                Rig.Part.HEAD -> skin; Rig.Part.HELMET -> hair
                Rig.Part.TORSO, Rig.Part.UPPER_ARM_L, Rig.Part.UPPER_ARM_R -> shirt
                Rig.Part.FORE_ARM_L, Rig.Part.FORE_ARM_R -> skin
                Rig.Part.FOOT_L, Rig.Part.FOOT_R -> shoes
                else -> pants
            }
            col.copyInto(walkerColors, p.ordinal * 3)
        }
    }

    override fun onInsets(safe: android.graphics.Rect) {
        bounds.set(safe)
        @Suppress("DEPRECATION")
        rotation = host.windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_0
        if (!::controls.isInitialized) return
        controls.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        hud.safeTop = safe.top; hud.safeBottom = safe.bottom; hud.safeLeft = safe.left
        (mini.layoutParams as FrameLayout.LayoutParams).apply { topMargin = safe.top + host.dp(60); rightMargin = safe.right + host.dp(10) }; mini.requestLayout()
        (banner.layoutParams as FrameLayout.LayoutParams).apply { topMargin = safe.top + host.dp(60); leftMargin = safe.left + host.dp(10) }; banner.requestLayout()
        monitor?.setPad(safe.left, safe.top, safe.right, safe.bottom)
    }

    // ---------- Boshqaruv ----------

    @SuppressLint("ClickableViewAccessibility")
    private fun buildControls() {
        val h = host
        controls.removeAllViews()
        menu = null; wheelView = null; joystick = null; enterBtn = null; exitBtn = null
        // Ekranni surib qarash (eng pastki qatlam: qolgan tugmalar ustida).
        controls.addView(LookPad(h, look).apply { onTap = { } }, match())
        if (onFoot) {
            val js = Joystick(h).apply { areaW = 0.5f; areaTop = 0.3f }
            joystick = js
            controls.addView(js, match())
            val runBtn = TextView(h).apply {
                text = "🏃\nYugurish"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f; paint.isFakeBoldText = true
                background = pressable(0x99263238.toInt(), h.dp(40f), h.dp(2), 0x66FFFFFF)
                setOnTouchListener { v, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { running = true; v.isPressed = true }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { running = false; v.isPressed = false } }; true }
            }
            controls.addView(runBtn, FrameLayout.LayoutParams(h.dp(84), h.dp(84), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(22); bottomMargin = h.dp(30) })
            val enter = TextView(h).apply {
                text = "🚗  O'tirish"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 18f; paint.isFakeBoldText = true
                background = pressable(0xEE2E7D32.toInt(), h.dp(26f), h.dp(2), 0x88FFFFFF.toInt()); setPadding(h.dp(26), 0, h.dp(26), 0); minHeight = h.dp(56)
                visibility = View.GONE
                setOnClickListener { enterCar() }
            }
            enterBtn = enter
            controls.addView(enter, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = h.dp(40) })
        } else {
            fun pedal(text: String, color: Int, set: (Float) -> Unit): TextView = TextView(h).apply {
                this.text = text; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 15f; paint.isFakeBoldText = true
                background = pressable(color, h.dp(18f), h.dp(2), 0x55FFFFFF)
                setOnTouchListener { v, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { set((1f - e.y / v.height * 0.35f).coerceIn(0.5f, 1f)); v.isPressed = true }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { set(0f); v.isPressed = false }
                    }
                    true
                }
            }
            controls.addView(pedal("GAZ", 0xAA2E7D32.toInt()) { gas = it }, FrameLayout.LayoutParams(h.dp(84), h.dp(140), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(16); bottomMargin = h.dp(22) })
            controls.addView(pedal("TORMOZ\n(orqaga)", 0xAAC62828.toInt()) { brake = it }, FrameLayout.LayoutParams(h.dp(96), h.dp(92), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(110); bottomMargin = h.dp(22) })
            val hb = TextView(h).apply {
                text = "QO'L\nTORMOZI"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 11f; paint.isFakeBoldText = true
                background = pressable(0x99263238.toInt(), h.dp(30f), h.dp(2), 0x55FFFFFF)
                setOnTouchListener { v, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { handbrake = true; v.isPressed = true }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { handbrake = false; v.isPressed = false } }; true }
            }
            controls.addView(hb, FrameLayout.LayoutParams(h.dp(64), h.dp(64), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(126); bottomMargin = h.dp(124) })
            if (!tilt) {
                val wv = WheelView(h) { steerTouch = it }
                wheelView = wv
                controls.addView(wv, FrameLayout.LayoutParams(h.dp(160), h.dp(160), Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(12); bottomMargin = h.dp(16) })
            } else controls.addView(Ui.label(h, "Rul: telefonni rul kabi chapga-o'ngga buring", 12f, 0xCCFFFFFF.toInt()).apply { background = rounded(0x88000000.toInt(), h.dp(12f)); setPadding(h.dp(10), h.dp(6), h.dp(10), h.dp(6)) },
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(14); bottomMargin = h.dp(26) })
            val ex = TextView(h).apply {
                text = "🚶 Chiqish"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 14f; paint.isFakeBoldText = true
                background = pressable(0xCC37474F.toInt(), h.dp(20f), h.dp(1), 0x66FFFFFF); setPadding(h.dp(16), 0, h.dp(16), 0); minHeight = h.dp(44)
                visibility = View.GONE
                setOnClickListener { exitCar() }
            }
            exitBtn = ex
            controls.addView(ex, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = h.dp(120) })
        }
        // Yuqori tugmalar
        val top = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; setPadding(h.dp(10), h.dp(8), h.dp(10), 0) }
        fun small(s: String, on: Boolean = false, click: () -> Unit) {
            top.addView(TextView(h).apply {
                text = s; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f
                background = pressable(if (on) 0xCC1E5BB8.toInt() else 0x99151B26.toInt(), h.dp(16f), h.dp(1), 0x44FFFFFF); setPadding(h.dp(12), 0, h.dp(12), 0); minHeight = h.dp(44)
                setOnClickListener { click() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = h.dp(6) })
        }
        small("✕") { host.back() }
        if (!onFoot) {
            small(when (camMode) { 0 -> "🎥 Orqadan"; 1 -> "🎥 Kabina"; else -> "🎥 Yuqoridan" }) { camMode = (camMode + 1) % 3; camInit = false; dragYaw = 0f; chaseYaw = 0f; prefs.edit().putInt("cam", camMode).apply(); buildControls(); host.applyTracking() }
            if (camMode == 1) small("👤 Bosh bilan qarash", headLook) { headLook = !headLook; prefs.edit().putBoolean("headLook", headLook).apply(); if (headLook) hud.toast("Boshingizni chapga-o'ngga burib qarang (old kamera)"); buildControls(); host.applyTracking() }
            small("💡 Fara", lights) { lights = !lights; buildControls() }
            small("📯") { horn() }
        }
        small("🖥 Monitor") { openMonitor(Monitor.T_NAV) }
        small("▶ YouTube") { openMonitor(Monitor.T_YT) }
        small("☀ Vaqt / ob-havo") { toggleMenu() }
        if (!onFoot) small(if (tilt) "⚙ Rul: egish" else "⚙ Rul: ekranda") { tilt = !tilt; prefs.edit().putBoolean("tilt", tilt).apply(); buildControls() }
        controls.addView(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(top) }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply { rightMargin = h.dp(212) })
    }

    private fun enterCar() {
        if (!walker.canEnter(car)) return
        onFoot = false
        gas = 0f; brake = 0f; running = false
        camInit = false; chaseYaw = 0f; dragYaw = 0f
        sound.engineOn = true
        root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        buildControls()
        host.applyTracking()
        hud.toast("Dvigatel o't oldi")
    }

    private fun exitCar() {
        if (car.speed > 0.6f) { hud.toast("Avval to'xtang"); return }
        val c = city ?: return
        onFoot = true
        gas = 0f; brake = 0f; steerTouch = 0f
        val (dx, dz) = Walker.door(car)
        // Eshikdan tashqariga 0.6 m, mashinadan uzoqqa qarab.
        walker.place(dx - car.rightX * 0.6f, dz - car.rightZ * 0.6f, PI.toFloat() / 2 - car.yaw)
        walker.collide(c)
        orbitYaw = -car.yaw
        camInit = false
        sound.engineOn = false
        buildControls()
        host.applyTracking()
    }

    private fun horn() {
        runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 90).startTone(android.media.ToneGenerator.TONE_SUP_DIAL, 400) }
    }

    private fun toggleMenu() {
        menu?.let { controls.removeView(it); menu = null; return }
        val h = host
        val p = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(16), h.dp(14), h.dp(16), h.dp(14)); background = rounded(0xF0151B26.toInt(), h.dp(18f)) }
        p.addView(Ui.label(h, "Sutka vaqti", 13f, Palette.textDim))
        val times = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        for ((n, hr) in listOf("Hozir" to -1f, "Tong" to 6.3f, "Kun" to 13f, "Shom" to 19.2f, "Tun" to 23f)) {
            times.addView(Ui.chip(h, n, if (hr < 0) realTime else !realTime && abs(env.hour - hr) < 0.5f) { if (hr < 0) { realTime = true; applyRealTime() } else { realTime = false; env.hour = hr }; prefs.edit().putBoolean("realTime", realTime).apply(); toggleMenu(); toggleMenu() })
            times.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        }
        p.addView(HorizontalScrollView(h).apply { addView(times) })
        p.addView(Ui.label(h, "Ob-havo", 13f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
        val ws = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        for (w in Environment.Weather.entries) { ws.addView(Ui.chip(h, w.label, env.weather == w) { realTime = false; env.weather = w; toggleMenu(); toggleMenu() }); ws.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1)) }
        p.addView(HorizontalScrollView(h).apply { addView(ws) })
        p.addView(Ui.label(h, "\"Hozir\" — telefon soati va Toshkentdagi haqiqiy ob-havo (Open-Meteo, internet kerak).", 11f, Palette.textDim).apply { setPadding(0, h.dp(8), 0, 0) })
        p.addView(Ui.label(h, "Mashina rangi", 13f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
        val cs = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        for (col in intArrayOf(0xFF1F4E9A.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1A1A.toInt(), 0xFF8E1B1B.toInt(), 0xFFB0B5BA.toInt(), 0xFFE0A100.toInt(), 0xFF2E7D32.toInt())) {
            cs.addView(View(h).apply { background = rounded(col, h.dp(16f)); setOnClickListener { bodyColor = col; prefs.edit().putInt("color", col).apply() } }, LinearLayout.LayoutParams(h.dp(34), h.dp(34)).apply { rightMargin = h.dp(8) })
        }
        p.addView(cs)
        p.addView(Ui.label(h, "Xarita: © OpenStreetMap hissadorlari, ODbL litsenziyasi. Binolar soddalashtirilgan.", 11f, Palette.textDim).apply { setPadding(0, h.dp(10), 0, 0) })
        menu = p
        controls.addView(p, FrameLayout.LayoutParams(h.dp(340), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = h.dp(60) })
    }

    /** Telefon soati (Toshkent vaqti) va haqiqiy ob-havo. */
    private fun applyRealTime() {
        if (!realTime) return
        applyRealTimeClockOnly()
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tashkent"))
        env.dayOfYear = cal.get(java.util.Calendar.DAY_OF_YEAR)
        thread(name = "ob-havo") {
            val code = runCatching {
                val u = java.net.URL("https://api.open-meteo.com/v1/forecast?latitude=41.31&longitude=69.28&current=weather_code")
                val c = u.openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 5000; c.readTimeout = 5000
                val s = c.inputStream.bufferedReader().readText()
                Regex("\"weather_code\"\\s*:\\s*(\\d+)").findAll(s).lastOrNull()?.groupValues?.get(1)?.toInt()
            }.getOrNull() ?: return@thread
            val w = when (code) {
                0, 1 -> Environment.Weather.CLEAR
                2, 3 -> Environment.Weather.CLOUDY
                45, 48 -> Environment.Weather.FOG
                in 71..77, 85, 86 -> Environment.Weather.SNOW
                else -> if (code >= 51) Environment.Weather.RAIN else Environment.Weather.CLEAR
            }
            main.post { if (realTime) { env.weather = w; hud.toast("Toshkentda hozir: ${w.label.lowercase()}") } }
        }
    }

    private fun applyRealTimeClockOnly() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tashkent"))
        env.hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f
    }

    // ---------- Haqiqiy joy va xarita ----------

    /** Xaritadagi "men": GPS yoki o'yindagi mashina/odam. Yo'nalish — shimoldan soat mili bo'yicha (gradus). */
    private fun myPos(): MapPos {
        val c = city ?: return MapPos(null, Float.NaN, 0f, true)
        if (gpsSource) return MapPos(geo.last, geo.bearing, geo.accuracy, false)
        val x: Float; val z: Float; val brg: Float
        if (onFoot) { x = walker.x; z = walker.z; brg = Math.toDegrees(-walker.yaw.toDouble()).toFloat() }
        else { x = car.x; z = car.z; brg = Math.toDegrees(car.yaw.toDouble()).toFloat() }
        val (la, lo) = c.toGeo(x, z)
        return MapPos(LatLon(la, lo), brg, 0f, true)
    }

    private fun onGps(ll: LatLon) {
        if (!firstFix) return
        firstFix = false
        val c = city ?: return
        val (x, z) = c.toLocal(ll.lat, ll.lon)
        val hit = c.nearestRoad(x, z, 300f)
        if (hit != null && car.speed < 1f) {
            placeCar(hit)
            if (!onFoot) { onFoot = true; sound.engineOn = false; buildControls() }
            hud.toast("Siz turgan joy: mashina shu yerga qo'yildi")
        } else if (hit == null) hud.toast("Siz o'yin xaritasidan tashqaridasiz: haqiqiy xaritada joyingiz ko'rinadi")
        // Joy topilgach xarita ochiladi (bir marta).
        if (!monitorShown && car.speed < 1f) openMonitor(Monitor.T_NAV)
    }

    private fun placeCarHere() {
        val c = city ?: return
        val g = geo.last
        if (g == null) { geo.start { s -> hud.toast(s) }; hud.toast("Joyingiz aniqlanmoqda…"); return }
        if (car.speed > 1f) { hud.toast("Avval to'xtang"); return }
        val (x, z) = c.toLocal(g.lat, g.lon)
        val hit = c.nearestRoad(x, z, 300f) ?: run { hud.toast("Bu joy o'yin xaritasida yo'q (faqat Toshkent markazi)"); return }
        placeCar(hit)
        if (!onFoot) { onFoot = true; sound.engineOn = false; buildControls() }
        hud.toast("Mashina haqiqiy joyingizga qo'yildi")
    }

    private fun toggleSource() {
        gpsSource = !gpsSource
        prefs.edit().putBoolean("gps", gpsSource).apply()
        if (gpsSource) geo.start { s -> hud.toast(s) }
        hud.toast(if (gpsSource) "Xarita va navigator: haqiqiy joyingiz (GPS)" else "Xarita va navigator: o'yindagi mashina")
    }

    // ---------- Monitor ----------

    private fun openMonitor(tab: Int) {
        val c = city ?: return
        val n = nav ?: return
        val m = monitor ?: Monitor(host, c, tiles, n, onClose = { closeMonitor() }, position = { myPos() },
            sourceLabel = { if (gpsSource) "📍 Haqiqiy joyim (GPS)" else "🚗 O'yindagi mashina" },
            onSourceToggle = { toggleSource() }, onPlaceCarHere = { placeCarHere() }).also { monitor = it }
        if (!monitorShown) { root.addView(m.root, match()); monitorShown = true; m.setPad(bounds.left, bounds.top, bounds.right, bounds.bottom) }
        m.showTab(tab)
    }

    private fun closeMonitor() {
        monitor?.let { root.removeView(it.root) }
        monitorShown = false
    }

    // ---------- Sensorlar (rul egish) ----------

    private fun startSensors() {
        val sm = host.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensors = sm
        sm.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        // Telefon ekran bo'yicha og'irlik: yotiq holatda ham to'g'ri (qurilma o'qlari ekran o'qlariga aylantiriladi).
        val x = e.values[0]; val y = e.values[1]
        val (sx, sy) = when (rotation) { Surface.ROTATION_90 -> -y to x; Surface.ROTATION_180 -> -x to -y; Surface.ROTATION_270 -> y to -x; else -> x to y }
        val ang = atan2(sx, sy) // radian, 0 — tik (ekran bo'yicha)
        val dead = 0.05f
        val a = if (abs(ang) < dead) 0f else (ang - dead * kotlin.math.sign(ang))
        steerTilt += ((-a / 0.6f).coerceIn(-1f, 1f) - steerTilt) * 0.35f
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    // ---------- Old kamera: bosh burilishi (kabinada atrofga qarash) ----------

    override fun onFrame(frame: TrackFrame) {
        val f = frame.face ?: return
        val hs = HeadAnalysis.analyze(f)
        // 4° o'lik zona: bosh ozgina qimirlaganda ko'rinish titramaydi.
        headYaw = if (abs(hs.yaw) < 4f) 0f else hs.yaw - 4f * kotlin.math.sign(hs.yaw)
        headPitch = if (abs(hs.pitch) < 4f) 0f else hs.pitch - 4f * kotlin.math.sign(hs.pitch)
        headAt = SystemClock.uptimeMillis()
    }

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        val c = city ?: return
        val rd = renderer ?: return
        val dt = if (lastVsync == 0L) 0f else ((nowMs - lastVsync) / 1000f).coerceAtMost(0.05f)
        lastVsync = nowMs
        simT += dt
        if (monitorShown) monitor?.tick()
        val lookDx = look.take()
        if (lookDx != 0f) lastLook = nowMs
        val tr = traffic!!
        // Fizika: piyoda bo'lsa mashina qo'l tormozida turadi.
        val steer = if (tilt) steerTilt else steerTouch
        car.surface = if (c.onRoad(car.x, car.z)) env.surface else uz.m1.v5.kernel.car.Surface.GRASS.let { if (env.surface == uz.m1.v5.kernel.car.Surface.SNOW) env.surface else it }
        val drive = !onFoot && !monitorShown
        car.step(dt, if (drive) gas else 0f, if (drive) brake else if (onFoot) 0f else 1f, if (onFoot) 0f else steer, handbrake || onFoot)
        val hit = CarCollision.resolve(car, c)
        if (!onFoot && hit > 3f) { shake = (hit / 12f).coerceAtMost(1f); root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); if (hit > 8f) hud.toast("Urildingiz!") }
        // Piyoda
        var pose: Rig.Pose? = null
        if (onFoot) {
            val js = joystick
            walker.step(dt, js?.stickX ?: 0f, js?.stickY ?: 0f, running, orbitYaw)
            walker.collide(c)
            walker.pushFromBox(car.x, car.z, car.yaw, 4.5f, 1.85f)
            for (t in tr.cars) if (abs(t.x - walker.x) < 6f && abs(t.z - walker.z) < 6f) walker.pushFromBox(t.x, t.z, t.yaw, 4.5f, 1.85f)
            rig.advance(dt, walker.speed)
            pose = rig.pose(walker.x, walker.z, walker.yaw, walker.speed, false, 0f, 99f, -1f, true, armsFree = true)
            val can = walker.canEnter(car)
            enterBtn?.let { b -> val want = if (can) View.VISIBLE else View.GONE; if (b.visibility != want) b.visibility = want }
            orbitYaw -= lookDx * 0.006f
            // Yugurib borayotganda kamera asta odam orqasiga o'tadi (surib qaralmagan bo'lsa).
            if (walker.speed > 2f && nowMs - lastLook > 1500) orbitYaw += wrap(walker.yaw - orbitYaw) * (dt * 1.2f).coerceAtMost(1f)
        } else {
            exitBtn?.let { b -> val want = if (car.speed < 0.6f) View.VISIBLE else View.GONE; if (b.visibility != want) b.visibility = want }
            if (camMode == 0) chaseYaw += lookDx * 0.006f else if (camMode == 1) dragYaw = (dragYaw + lookDx * 0.006f).coerceIn(-2.2f, 2.2f)
            if (camMode == 0 && nowMs - lastLook > 1800) chaseYaw += (0f - chaseYaw) * (dt * 2f).coerceAtMost(1f)
        }
        // Transport: piyoda bo'lsangiz odam oldida to'xtaydi.
        val px = if (onFoot) walker.x else car.x; val pz = if (onFoot) walker.z else car.z
        tr.update(dt, px, pz, px, pz)
        for (t in tr.cars) {
            val dx = car.x - t.x; val dz = car.z - t.z; val d = hypot(dx, dz)
            if (d < 2.4f && d > 0.01f) { car.pushOut(dx / d, dz / d, 2.4f - d, 0.3f); t.speed = 0f }
        }
        // Navigator (5 marta/s)
        val n = nav
        if (n != null && nowMs - lastNav > 200) {
            lastNav = nowMs
            val mp = myPos()
            mp.at?.let { n.update(it, SystemClock.elapsedRealtime() / 1000.0) }
            val st = n.state
            val show = n.active && st != null && !monitorShown
            if (show) banner.state = st
            val want = if (show) View.VISIBLE else View.GONE
            if (banner.visibility != want) banner.visibility = want
        }
        // Tarmoq (do'stlar bilan bitta shaharda)
        if (room != null && nowMs - lastNet > 100) {
            lastNet = nowMs
            room.send(Msg("cp", me, mapOf("x" to "%.2f".format(java.util.Locale.US, car.x), "z" to "%.2f".format(java.util.Locale.US, car.z), "y" to "%.3f".format(java.util.Locale.US, car.yaw), "c" to bodyColor.toString())))
        }
        others.entries.removeAll { nowMs - it.value[4].toLong() > 3000 }
        // Kamera
        val eye = FloatArray(3); val tgt = FloatArray(3)
        var fov = 62f; var near = 0.3f
        val cockpit = !onFoot && camMode == 1
        if (onFoot) {
            val fx = -sin(orbitYaw); val fz = -cos(orbitYaw)
            val want = 3.4f + walker.speed * 0.12f
            val frac = Walker.clearFraction(c, walker.x, walker.z, walker.x - fx * want, walker.z - fz * want)
            val dist = want * frac
            val w = floatArrayOf(walker.x - fx * dist, 1.65f + (1f - frac) * 0.6f, walker.z - fz * dist)
            if (!camInit) { w.copyInto(camPos); camInit = true }
            val k = (dt * 9f).coerceAtMost(1f)
            for (i in 0..2) camPos[i] += (w[i] - camPos[i]) * k
            camPos.copyInto(eye)
            tgt[0] = walker.x + fx * 2.5f; tgt[1] = 1.25f; tgt[2] = walker.z + fz * 2.5f
            fov = 64f
        } else when (camMode) {
            0 -> {
                val yaw = car.yaw + chaseYaw
                val fx = sin(yaw); val fz = -cos(yaw)
                val back = 6.3f + car.speed * 0.04f
                val want = floatArrayOf(car.x - fx * back, 2.3f + car.speed * 0.01f, car.z - fz * back)
                if (!camInit) { want.copyInto(camPos); camInit = true }
                val k = (dt * 6f).coerceAtMost(1f)
                for (i in 0..2) camPos[i] += (want[i] - camPos[i]) * k
                camPos.copyInto(eye)
                tgt[0] = car.x + fx * 4f; tgt[1] = 1.1f; tgt[2] = car.z + fz * 4f
                fov = 62f + (car.speed * 0.25f).coerceAtMost(10f)
            }
            1 -> {
                // Bosh burilishi (old kamera) va surish: chapga-o'ngga ±85°, yuqori-pastga ±30°.
                val fresh = headLook && SystemClock.uptimeMillis() - headAt < 600
                val hy = if (fresh) Math.toRadians((headYaw * 2.2f).coerceIn(-85f, 85f).toDouble()).toFloat() else 0f
                val hp = if (fresh) Math.toRadians((headPitch * 1.4f).coerceIn(-30f, 30f).toDouble()).toFloat() else 0f
                val k = (dt * 10f).coerceAtMost(1f)
                lookYaw += (hy + dragYaw - lookYaw) * k; lookPitch += (hp - lookPitch) * k
                val e = CockpitMesh.EYE
                // Bosh burilganda ko'z ozgina siljiydi (bo'yin aylanadi).
                val ex = e[0] + sin(lookYaw) * 0.06f; val ez = e[2] - (1f - cos(lookYaw)) * 0.05f
                eye[0] = car.x + car.rightX * ex - car.fwdX * ez; eye[1] = e[1]; eye[2] = car.z + car.rightZ * ex - car.fwdZ * ez
                val yaw = car.yaw + lookYaw
                val cp = cos(lookPitch - 0.03f)
                tgt[0] = eye[0] + sin(yaw) * cp * 10f; tgt[1] = eye[1] + sin(lookPitch - 0.03f) * 10f; tgt[2] = eye[2] - cos(yaw) * cp * 10f
                fov = 68f; near = 0.05f
            }
            else -> {
                eye[0] = car.x - car.fwdX * 2f; eye[1] = 38f; eye[2] = car.z - car.fwdZ * 2f
                tgt[0] = car.x + car.fwdX * 12f; tgt[1] = 0f; tgt[2] = car.z + car.fwdZ * 12f
            }
        }
        if (shake > 0f) { eye[0] += (Math.random().toFloat() - 0.5f) * shake * 0.4f; eye[1] += (Math.random().toFloat() - 0.5f) * shake * 0.3f; shake = (shake - dt * 2.5f).coerceAtLeast(0f) }
        if (realTime && (nowMs / 60000L) != ((nowMs - (dt * 1000).toLong()) / 60000L)) applyRealTimeClockOnly()
        val f = SceneFrame()
        eye.copyInto(f.eye); tgt.copyInto(f.target)
        f.fov = fov; f.near = near
        f.cockpit = cockpit; f.steer = if (onFoot) 0f else steer
        f.walker = pose?.parts; f.walkerColors = if (pose != null) walkerColors else null
        val cnt = 1 + tr.cars.size + others.size
        val arr = FloatArray(cnt * 7)
        fun put(i: Int, x: Float, z: Float, y: Float, col: Int, brk: Float) {
            val o = i * 7; arr[o] = x; arr[o + 1] = z; arr[o + 2] = y
            arr[o + 3] = Color.red(col) / 255f; arr[o + 4] = Color.green(col) / 255f; arr[o + 5] = Color.blue(col) / 255f; arr[o + 6] = brk
        }
        put(0, car.x, car.z, car.yaw, bodyColor, if (!onFoot && brake > 0.1f && car.vx > 0.5f) 1f else 0f)
        var i = 1
        for (t in tr.cars) put(i++, t.x, t.z, t.yaw, t.color, if (t.braking) 1f else 0f)
        for (o in others.values) put(i++, o[0], o[1], o[2], o[3].toInt(), 0f)
        f.cars = arr; f.carCount = cnt
        f.headlights = lights || env.streetLights
        f.hour = env.hour; f.weather = env.weather; f.dayOfYear = env.dayOfYear; f.timeSec = simT
        rd.frame = f
        if (cockpit && nowMs - lastScreen > 300) { lastScreen = nowMs; drawScreen(rd) }
        // Ovoz
        sound.rpm = if (onFoot) 800f else car.rpm; sound.throttle = if (drive) gas else 0f; sound.speed = car.speed
        sound.skid = if (onFoot) 0f else (car.skid * (car.speed / 10f).coerceAtMost(1f)).coerceAtLeast(car.wheelSpin * 0.6f)
        sound.rain = if (env.weather == Environment.Weather.RAIN) 1f else 0f
        // HUD va kichik xarita (20 marta/s)
        if (nowMs - lastMini > 50) {
            lastMini = nowMs
            val mp = myPos()
            mini.me = mp.at; mini.meHeading = mp.heading; mini.meAccuracy = mp.accuracy; mini.meIsCar = mp.isCar
            mini.route = n?.route; mini.routeAlong = n?.state?.along ?: 0.0; mini.dest = n?.dest?.at
            mini.headingUp = true
            mini.invalidate()
        }
        hud.kmh = car.kmh; hud.gear = if (car.reverse) "R" else if (car.speed < 0.3f && gas == 0f) "P" else "D${car.gear}"; hud.fps = rd.fps
        hud.onFoot = onFoot
        hud.carDist = if (onFoot) hypot(car.x - walker.x, car.z - walker.z) else 0f
        hud.street = c.nearestRoad(px, pz, 30f)?.let { c.name(c.roads[it.road].name) } ?: ""
        hud.invalidate()
    }

    private fun wrap(a: Float): Float { var d = a; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); return d }

    /** Kabinadagi markaziy ekran: chapda tezlik va navigator, o'ngda haqiqiy xarita (mashina yo'nalishida). */
    private fun drawScreen(rd: CarRenderer) {
        val w = 768; val hgt = 470
        val sm = screenMap ?: RealMapView(host, tiles, mini = true).also { v ->
            v.zoom = 16.5
            v.measure(View.MeasureSpec.makeMeasureSpec(w - 250, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hgt, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, w - 250, hgt)
            screenMap = v
        }
        val mp = myPos()
        val n = nav
        sm.me = mp.at; sm.meHeading = mp.heading; sm.meIsCar = mp.isCar; sm.meAccuracy = mp.accuracy
        sm.route = n?.route; sm.routeAlong = n?.state?.along ?: 0.0; sm.dest = n?.dest?.at; sm.headingUp = true
        val bmp = screenBmp[screenIdx] ?: Bitmap.createBitmap(w, hgt, Bitmap.Config.ARGB_8888).also { screenBmp[screenIdx] = it }
        val cv = Canvas(bmp)
        cv.drawColor(0xFF0B0F14.toInt())
        cv.save(); cv.translate(250f, 0f); sm.draw(cv); cv.restore()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
        p.textSize = 96f; cv.drawText("${car.kmh.toInt()}", 125f, 150f, p)
        p.textSize = 26f; p.isFakeBoldText = false; p.color = 0xFF9AA6B8.toInt(); cv.drawText("km/soat", 125f, 188f, p)
        p.textSize = 34f; p.color = Color.WHITE; p.isFakeBoldText = true
        cv.drawText(if (car.reverse) "R" else if (car.speed < 0.3f && gas == 0f) "P" else "D", 125f, 250f, p)
        val st = n?.state
        if (n != null && n.active && st != null) {
            p.textSize = 44f; p.color = 0xFF7EE2A8.toInt()
            cv.drawText(NavBanner.glyph(st.next?.arrow ?: uz.m1.v5.kernel.car.Arrow.ARRIVE) + " " + UzNav.distance(st.toNext), 125f, 330f, p)
            p.textSize = 22f; p.isFakeBoldText = false; p.color = 0xFFCFD8E3.toInt()
            cv.drawText(st.next?.name?.take(18).orEmpty(), 125f, 362f, p)
            cv.drawText("${UzNav.duration(st.remainingSec)} · ${UzNav.distance(st.remaining)}", 125f, 400f, p)
            cv.drawText("yetib borish ${Monitor.etaClock(st.remainingSec)}", 125f, 430f, p)
        } else {
            p.textSize = 22f; p.isFakeBoldText = false; p.color = 0xFF9AA6B8.toInt()
            val cal = java.util.Calendar.getInstance()
            cv.drawText(String.format(java.util.Locale.US, "%02d:%02d", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE)), 125f, 330f, p)
            cv.drawText("Monitor: manzil tanlang", 125f, 370f, p)
        }
        rd.screenBitmap = bmp
        rd.screenVersion = rd.screenVersion + 1
        screenIdx = 1 - screenIdx
    }

    override fun onShown() {
        host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        room?.onMessage = { m ->
            if (m.type == "cp" && m.from != me) {
                val x = m["x"]?.toFloatOrNull(); val z = m["z"]?.toFloatOrNull(); val y = m["y"]?.toFloatOrNull()
                if (x != null && z != null && y != null) others[m.from] = floatArrayOf(x, z, y, (m["c"]?.toIntOrNull() ?: -1).toFloat(), System.currentTimeMillis().toFloat())
            }
        }
        gl?.onResume()
        monitor?.resumeMedia()
        if (city != null) { sound.start(); startSensors(); if (geo.permitted && geo.enabled) geo.start { } }
    }

    override fun onHidden() {
        host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        gl?.onPause()
        sound.stop()
        sensors?.unregisterListener(this)
        geo.stop()
        monitor?.pauseMedia()
    }

    override fun onBack(): Boolean {
        if (monitorShown) { monitor?.close(); return true }
        menu?.let { controls.removeView(it); menu = null; return true }
        return false
    }

    override fun onPauseScreen() { gl?.onPause(); sound.stop(); geo.stop(); monitor?.pauseMedia() }
    override fun onResumeScreen() { gl?.onResume(); monitor?.resumeMedia(); if (city != null) { sound.start(); if (geo.permitted && geo.enabled) geo.start { } } }

    // ---------- Ovoz buyruqlari ----------

    override fun onCommand(c: Command): String? {
        val cd = city ?: return null
        val n = nav ?: return null
        val s = UzText.normalize(c.heard.ifEmpty { c.text })
        fun has(vararg k: String) = k.any { s.contains(it) }
        return when {
            has("olib bor", "yo'l ko'rsat", "qanday boraman", "ga bor") -> {
                val q = s.replace(Regex("(ga|ka|qa)? ?(olib bor|yo'l ko'rsat|qanday boraman|bor).*"), "").replace("pegasus", "").trim()
                val from = myPos().at ?: return "Joyingiz hali aniqlanmadi."
                n.search(q, from) { items, final -> if (final) { val p = items.firstOrNull(); if (p == null) hud.toast("\"$q\" topilmadi") else n.routeTo(p, from, start = true) } }
                "$q qidirilmoqda."
            }
            has("yo'lni bekor", "navigatorni o'chir") -> { n.cancel(); "Yo'l bekor qilindi." }
            has("mashinaga o'tir", "o'tir") -> { if (onFoot) { if (walker.canEnter(car)) { enterCar(); null } else "Mashinaga yaqinroq boring." } else null }
            has("mashinadan tush", "chiq") && !onFoot -> { exitCar(); null }
            has("fara") -> { lights = !lights; if (lights) "Faralar yoqildi." else "Faralar o'chirildi." }
            has("youtube", "yutub") -> { openMonitor(Monitor.T_YT); null }
            has("monitor") -> { openMonitor(Monitor.T_NAV); null }
            has("xarita", "navigator") -> { openMonitor(Monitor.T_NAV); null }
            has("ratsiya") -> { openMonitor(Monitor.T_RADIO); null }
            has("chat", "kanal", "guruh") -> { openMonitor(Monitor.T_CHAT); null }
            has("yomg'ir") -> { realTime = false; env.weather = Environment.Weather.RAIN; "Yomg'ir." }
            has("qor") -> { realTime = false; env.weather = Environment.Weather.SNOW; "Qor yog'moqda." }
            has("tuman") -> { realTime = false; env.weather = Environment.Weather.FOG; "Tuman." }
            has("ochiq havo", "quyosh") -> { realTime = false; env.weather = Environment.Weather.CLEAR; "Havo ochiq." }
            has("tun", "kechasi") -> { realTime = false; env.hour = 23f; "Tun." }
            has("kunduz", "kun qil") -> { realTime = false; env.hour = 13f; "Kunduzi." }
            has("kamera") -> { if (!onFoot) { camMode = (camMode + 1) % 3; camInit = false; buildControls(); host.applyTracking() }; null }
            has("signal") -> { horn(); null }
            has("tezlik", "qancha tez") -> "${car.kmh.toInt()} kilometr soatiga."
            has("qancha qoldi", "qachon yetaman") -> n.state?.let { "${UzNav.distance(it.remaining)}, taxminan ${UzNav.duration(it.remainingSec).replace("daq", "daqiqa")}, yetib borish ${Monitor.etaClock(it.remainingSec)}." } ?: "Yo'l tanlanmagan."
            has("qayerdaman", "qaysi ko'cha") -> cd.nearestRoad(car.x, car.z, 40f)?.let { "Siz ${cd.name(cd.roads[it.road].name).ifEmpty { "nomsiz ko'cha" }}dasiz." } ?: "Ko'chadan tashqaridasiz."
            else -> if (monitorShown && s.startsWith("och")) { monitor?.go(s.removePrefix("och").trim()); null } else null
        }
    }

    // ---------- HUD ----------

    private class Hud(ctx: Context) : View(ctx) {
        var kmh = 0f; var gear = "P"; var fps = 0f; var street = ""; var onFoot = true; var carDist = 0f
        var safeTop = 0; var safeBottom = 0; var safeLeft = 0
        private var toastText = ""; private var toastUntil = 0L
        private val d = resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        private val f = Paint(Paint.ANTI_ALIAS_FLAG)
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val r = RectF()
        fun toast(s: String) { toastText = s; toastUntil = System.currentTimeMillis() + 2600; invalidate() }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val cx = w / 2
            if (!onFoot) {
                // Spidometr
                val cy = h - safeBottom - 60 * d
                f.color = 0xAA000000.toInt(); c.drawCircle(cx, cy, 44 * d, f)
                arc.strokeWidth = 5 * d; arc.color = 0x44FFFFFF
                r.set(cx - 38 * d, cy - 38 * d, cx + 38 * d, cy + 38 * d)
                c.drawArc(r, 135f, 270f, false, arc)
                arc.color = if (kmh > 100) 0xFFFF5D6C.toInt() else 0xFF3DDC97.toInt()
                c.drawArc(r, 135f, 270f * (kmh / 200f).coerceIn(0f, 1f), false, arc)
                p.color = Color.WHITE; p.textSize = 25 * d; c.drawText("${kmh.toInt()}", cx, cy + 8 * d, p)
                p.textSize = 10 * d; p.color = 0xFFB0B8C4.toInt(); c.drawText("km/soat · $gear", cx, cy + 23 * d, p)
            } else if (carDist > Walker.ENTER) {
                p.textSize = 14 * d; p.color = Color.WHITE
                val s = "🚗 Mashinangiz: ${carDist.toInt()} m"
                f.color = 0x88000000.toInt(); val tw = p.measureText(s) / 2 + 14 * d
                c.drawRoundRect(cx - tw, h - safeBottom - 64 * d, cx + tw, h - safeBottom - 38 * d, 13 * d, 13 * d, f)
                c.drawText(s, cx, h - safeBottom - 46 * d, p)
            }
            if (street.isNotEmpty()) {
                p.textSize = 13 * d; p.color = Color.WHITE
                val y = if (onFoot) h - safeBottom - 84 * d else h - safeBottom - 120 * d
                f.color = 0x88000000.toInt(); val tw = p.measureText(street) / 2 + 12 * d
                c.drawRoundRect(cx - tw, y - 16 * d, cx + tw, y + 6 * d, 11 * d, 11 * d, f)
                c.drawText(street, cx, y, p)
            }
            p.textSize = 9 * d; p.color = 0x88FFFFFF.toInt(); p.textAlign = Paint.Align.LEFT
            c.drawText("${fps.toInt()} fps · © OpenStreetMap (ODbL)", safeLeft + 8 * d, h - safeBottom - 4 * d, p)
            p.textAlign = Paint.Align.CENTER
            if (System.currentTimeMillis() < toastUntil) {
                p.textSize = 16 * d; p.color = Color.WHITE
                f.color = 0xCC000000.toInt(); val tw = p.measureText(toastText) / 2 + 16 * d
                c.drawRoundRect(cx - tw, h * 0.3f - 24 * d, cx + tw, h * 0.3f + 12 * d, 18 * d, 18 * d, f)
                c.drawText(toastText, cx, h * 0.3f, p)
                postInvalidateDelayed(100)
            }
        }
    }

    /** Ekrandagi rul: chapga-o'ngga suring, qo'yib yuborsangiz markazga qaytadi. */
    @SuppressLint("ViewConstructor")
    private class WheelView(ctx: Context, val onSteer: (Float) -> Unit) : View(ctx) {
        private var ang = 0f; private var startX = 0f; private var base = 0f
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xCCFFFFFF.toInt() }
        private val d = resources.displayMetrics.density
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = e.x; base = ang }
                MotionEvent.ACTION_MOVE -> { ang = (base + (e.x - startX) / (width * 0.45f)).coerceIn(-1f, 1f); onSteer(ang); invalidate() }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { ang = 0f; onSteer(0f); invalidate() }
            }
            return true
        }
        override fun onDraw(c: Canvas) {
            val cx = width / 2f; val cy = height / 2f; val r = minOf(cx, cy) - 8 * d
            c.save(); c.rotate(ang * 120f, cx, cy)
            p.strokeWidth = 12 * d; c.drawCircle(cx, cy, r, p)
            p.strokeWidth = 8 * d; c.drawLine(cx - r, cy, cx + r, cy, p); c.drawLine(cx, cy, cx, cy + r, p)
            p.strokeWidth = 4 * d; p.color = 0xFFFF5D6C.toInt(); c.drawLine(cx, cy - r - 6 * d, cx, cy - r + 6 * d, p); p.color = 0xCCFFFFFF.toInt()
            c.restore()
        }
    }

    companion object {
        fun register() { Games.register("mashina") { h, m -> CarScreen(h, m) } }
    }
}

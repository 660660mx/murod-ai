package uz.m1.v5.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.car.CarCollision
import uz.m1.v5.kernel.car.CarPhysics
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.Environment
import uz.m1.v5.kernel.car.Route
import uz.m1.v5.kernel.car.Traffic
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Mashina (R-402, R-403, R-409): haqiqiy Toshkent ko'chalarida (OpenStreetMap) haydash, transport, sutka vaqti va ob-havo,
 * mashina ichidagi monitor (brauzer, navigator, chat, ratsiya, botlar, o'yinlar). Do'stlar bilan bitta shaharda.
 */
class CarScreen(host: MainActivity, private val mode: PlayMode) : Screen(host), SensorEventListener {
    override val title = "Mashina: Toshkent"
    override val edgeToEdge = true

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
    private var monitor: Monitor? = null
    private var route: Route? = null
    private var routeTarget: CityData.Place? = null
    private var offSince = 0L
    private var spokenTurn = -1; private var spokenNear = -1

    // Boshqaruv
    private var gas = 0f; private var brake = 0f; private var handbrake = false
    private var steerTouch = 0f; private var steerTilt = 0f
    private var tilt = prefs.getBoolean("tilt", true)
    private var camMode = prefs.getInt("cam", 0)  // 0 orqadan, 1 kabina, 2 yuqoridan
    private var lights = false
    private var realTime = prefs.getBoolean("realTime", true)
    private var bodyColor = prefs.getInt("color", 0xFF1F4E9A.toInt())
    private val camPos = FloatArray(3); private var camInit = false
    private var lastVsync = 0L; private var simT = 0f; private var lastNet = 0L; private var shake = 0f
    private val others = HashMap<String, FloatArray>() // id → x,z,yaw,color,time

    private lateinit var root: FrameLayout
    private lateinit var hud: Hud
    private lateinit var mini: MapView
    private lateinit var controls: FrameLayout
    private lateinit var loading: TextView
    private lateinit var navBanner: TextView
    private lateinit var wheelView: WheelView
    private var menu: View? = null
    private var monitorShown = false
    private val bounds = android.graphics.Rect()
    private var sensors: SensorManager? = null

    override fun createView(): View {
        val h = host
        root = FrameLayout(h).apply { setBackgroundColor(Color.BLACK) }
        loading = Ui.label(h, "Toshkent yuklanmoqda…", 17f).apply { gravity = Gravity.CENTER }
        root.addView(loading, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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
        // Boshlanish: Amir Temur xiyoboni yonidagi katta ko'cha
        val start = c.nearestRoad(70f, 0f, 200f)
        if (start != null) {
            val r = c.roads[start.road]
            val s = start.seg
            car.place(start.x, start.z, kotlin.math.atan2(r.xs[s + 1] - r.xs[s], -(r.zs[s + 1] - r.zs[s])))
        }
        traffic = Traffic(c).also { it.maxCars = 36 }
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
        mini = MapView(h, c, mini = true)
        root.addView(mini, FrameLayout.LayoutParams(h.dp(132), h.dp(132), Gravity.TOP or Gravity.END).apply { topMargin = h.dp(64); rightMargin = h.dp(12) })
        mini.setOnClickListener { openMonitor(1) }
        navBanner = TextView(h).apply {
            setTextColor(Color.WHITE); textSize = 16f; paint.isFakeBoldText = true; visibility = View.GONE
            background = rounded(0xEE1E5BB8.toInt(), h.dp(16f)); setPadding(h.dp(14), h.dp(10), h.dp(14), h.dp(10))
        }
        root.addView(navBanner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { topMargin = h.dp(64); leftMargin = h.dp(12); rightMargin = h.dp(156) })
        controls = FrameLayout(h)
        root.addView(controls, match())
        buildControls()
        applyRealTime()
        onInsets(bounds)
        sound.start()
        startSensors()
        h.pegasus.speaker.say("Toshkentga xush kelibsiz. Gazni bosing.")
    }

    private fun match() = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    override fun onInsets(safe: android.graphics.Rect) {
        bounds.set(safe)
        if (!::controls.isInitialized) return
        controls.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        hud.safeTop = safe.top; hud.safeBottom = safe.bottom
        (mini.layoutParams as FrameLayout.LayoutParams).topMargin = safe.top + host.dp(64); mini.requestLayout()
        (navBanner.layoutParams as FrameLayout.LayoutParams).topMargin = safe.top + host.dp(64); navBanner.requestLayout()
        monitor?.setPad(safe.left, safe.top, safe.right, safe.bottom)
    }

    // ---------- Boshqaruv ----------

    @SuppressLint("ClickableViewAccessibility")
    private fun buildControls() {
        val h = host
        controls.removeAllViews()
        fun pedal(text: String, color: Int, w: Int, hh: Int, set: (Float) -> Unit): TextView = TextView(h).apply {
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
        controls.addView(pedal("GAZ", 0xAA2E7D32.toInt(), 84, 150) { gas = it }, FrameLayout.LayoutParams(h.dp(84), h.dp(150), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(14); bottomMargin = h.dp(24) })
        controls.addView(pedal("TORMOZ\n(orqaga)", 0xAAC62828.toInt(), 96, 96) { brake = it }, FrameLayout.LayoutParams(h.dp(96), h.dp(96), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(108); bottomMargin = h.dp(24) })
        val hb = TextView(h).apply {
            text = "QO'L\nTORMOZI"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 11f; paint.isFakeBoldText = true
            background = pressable(0x99263238.toInt(), h.dp(30f), h.dp(2), 0x55FFFFFF)
            setOnTouchListener { v, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { handbrake = true; v.isPressed = true }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { handbrake = false; v.isPressed = false } }; true }
        }
        controls.addView(hb, FrameLayout.LayoutParams(h.dp(64), h.dp(64), Gravity.BOTTOM or Gravity.END).apply { rightMargin = h.dp(124); bottomMargin = h.dp(132) })
        wheelView = WheelView(h) { steerTouch = it }
        wheelView.visibility = if (tilt) View.GONE else View.VISIBLE
        controls.addView(wheelView, FrameLayout.LayoutParams(h.dp(170), h.dp(170), Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(10); bottomMargin = h.dp(20) })
        if (tilt) controls.addView(Ui.label(h, "Rul: telefonni rul kabi buring", 12f, 0xCCFFFFFF.toInt()).apply { background = rounded(0x88000000.toInt(), h.dp(12f)); setPadding(h.dp(10), h.dp(6), h.dp(10), h.dp(6)) },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { leftMargin = h.dp(14); bottomMargin = h.dp(30) })
        // Yuqori tugmalar
        val top = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; setPadding(h.dp(10), h.dp(8), h.dp(10), 0) }
        fun small(s: String, on: () -> Unit) = TextView(h).apply {
            text = s; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 13f
            background = pressable(0x99151B26.toInt(), h.dp(16f), h.dp(1), 0x44FFFFFF); setPadding(h.dp(12), 0, h.dp(12), 0); minHeight = h.dp(44)
            setOnClickListener { on() }
        }
        top.addView(small("✕") { host.back() }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("🎥 Kamera") { camMode = (camMode + 1) % 3; camInit = false; prefs.edit().putInt("cam", camMode).apply() }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("💡 Fara") { lights = !lights }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("📯") { horn() }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("🖥 Monitor") { openMonitor(0) }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("☀ Vaqt / ob-havo") { toggleMenu() }); top.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        top.addView(small("⚙ Rul") { tilt = !tilt; prefs.edit().putBoolean("tilt", tilt).apply(); buildControls() })
        controls.addView(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(top) }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))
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
        controls.addView(p, FrameLayout.LayoutParams(h.dp(330), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = h.dp(60) })
    }

    /** Telefon soati (Toshkent vaqti) va haqiqiy ob-havo. */
    private fun applyRealTime() {
        if (!realTime) return
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tashkent"))
        env.hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f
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

    // ---------- Monitor ----------

    private fun openMonitor(tab: Int) {
        val c = city ?: return
        val m = monitor ?: Monitor(host, c, onRoute = { p -> setRoute(p); monitor?.route = route }, onClose = { closeMonitor() }, carPos = { Triple(car.x, car.z, car.yaw) }).also { monitor = it }
        if (!monitorShown) { root.addView(m.root, match()); monitorShown = true; m.setPad(bounds.left, bounds.top, bounds.right, bounds.bottom) }
        m.route = route
        m.showTab(tab)
    }

    private fun closeMonitor() {
        monitor?.let { root.removeView(it.root) }
        monitorShown = false
    }

    private fun setRoute(p: CityData.Place) {
        val c = city ?: return
        val g = c.graph
        val steps = g.route(g.nearestNode(car.x, car.z), g.nearestNode(p.x, p.z))
        if (steps == null) { hud.toast("Bu joyga yo'l topilmadi"); return }
        route = Route(c, steps, p.name); routeTarget = p
        spokenTurn = -1; spokenNear = -1
        mini.route = route
        val km = route!!.length / 1000
        host.pegasus.speaker.say("Yo'l tayyor: ${p.name}, ${"%.1f".format(km).replace('.', ',')} kilometr. ${route!!.instruction(0f)}")
    }

    // ---------- Sensorlar (rul egish) ----------

    private fun startSensors() {
        val sm = host.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensors = sm
        sm.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        // Tik ushlangan telefonni rul kabi burish: og'irlik kuchining x tashkil etuvchisi.
        val gx = e.values[0]; val gy = e.values[1]
        val ang = kotlin.math.atan2(gx, gy) // radian, 0 — tik
        val dead = 0.05f
        val a = if (abs(ang) < dead) 0f else (ang - dead * kotlin.math.sign(ang))
        steerTilt += ((-a / 0.6f).coerceIn(-1f, 1f) - steerTilt) * 0.35f
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    // ---------- Asosiy sikl ----------

    override fun onVsync(nowMs: Long) {
        val c = city ?: return
        val rd = renderer ?: return
        val dt = if (lastVsync == 0L) 0f else ((nowMs - lastVsync) / 1000f).coerceAtMost(0.05f)
        lastVsync = nowMs
        simT += dt
        if (monitorShown) monitor?.tickMap()
        // Fizika
        val steer = if (tilt) steerTilt else steerTouch
        car.surface = if (c.onRoad(car.x, car.z)) env.surface else uz.m1.v5.kernel.car.Surface.GRASS.let { if (env.surface == uz.m1.v5.kernel.car.Surface.SNOW) env.surface else it }
        car.step(dt, if (monitorShown) 0f else gas, if (monitorShown) 1f else brake, steer, handbrake)
        val hit = CarCollision.resolve(car, c)
        if (hit > 3f) { shake = (hit / 12f).coerceAtMost(1f); root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); if (hit > 8f) hud.toast("Urildingiz!") }
        // Transport
        val tr = traffic!!
        tr.update(dt, car.x, car.z, car.x, car.z)
        for (t in tr.cars) {
            val dx = car.x - t.x; val dz = car.z - t.z; val d = hypot(dx, dz)
            if (d < 2.4f && d > 0.01f) { car.pushOut(dx / d, dz / d, 2.4f - d, 0.3f); t.speed = 0f }
        }
        // Navigatsiya
        route?.let { navTick(it) }
        // Tarmoq (do'stlar bilan bitta shaharda)
        if (room != null && nowMs - lastNet > 100) {
            lastNet = nowMs
            room.send(Msg("cp", me, mapOf("x" to "%.2f".format(java.util.Locale.US, car.x), "z" to "%.2f".format(java.util.Locale.US, car.z), "y" to "%.3f".format(java.util.Locale.US, car.yaw), "c" to bodyColor.toString())))
        }
        others.entries.removeAll { nowMs - it.value[4].toLong() > 3000 }
        // Kamera
        val fx = car.fwdX; val fz = car.fwdZ
        val eye = FloatArray(3); val tgt = FloatArray(3)
        when (camMode) {
            0 -> {
                val back = 6.5f + car.speed * 0.04f
                val want = floatArrayOf(car.x - fx * back, 2.4f + car.speed * 0.01f, car.z - fz * back)
                if (!camInit) { want.copyInto(camPos); camInit = true }
                val k = (dt * 6f).coerceAtMost(1f)
                for (i in 0..2) camPos[i] += (want[i] - camPos[i]) * k
                camPos.copyInto(eye)
                tgt[0] = car.x + fx * 4f; tgt[1] = 1.1f; tgt[2] = car.z + fz * 4f
            }
            1 -> {
                eye[0] = car.x + fx * 0.1f - car.rightX * 0.36f; eye[1] = 1.18f; eye[2] = car.z + fz * 0.1f - car.rightZ * 0.36f
                tgt[0] = eye[0] + fx * 10f; tgt[1] = 1.0f; tgt[2] = eye[2] + fz * 10f
            }
            else -> {
                eye[0] = car.x - fx * 2f; eye[1] = 38f; eye[2] = car.z - fz * 2f
                tgt[0] = car.x + fx * 12f; tgt[1] = 0f; tgt[2] = car.z + fz * 12f
            }
        }
        if (shake > 0f) { eye[0] += (Math.random().toFloat() - 0.5f) * shake * 0.4f; eye[1] += (Math.random().toFloat() - 0.5f) * shake * 0.3f; shake = (shake - dt * 2.5f).coerceAtLeast(0f) }
        if (realTime && (nowMs / 60000L) != ((nowMs - (dt * 1000).toLong()) / 60000L)) applyRealTimeClockOnly()
        val f = SceneFrame()
        eye.copyInto(f.eye); tgt.copyInto(f.target)
        f.fov = if (camMode == 1) 70f else 62f + (car.speed * 0.25f).coerceAtMost(10f)
        val n = 1 + tr.cars.size + others.size
        val arr = FloatArray(n * 7)
        fun put(i: Int, x: Float, z: Float, y: Float, col: Int, brk: Float) {
            val o = i * 7; arr[o] = x; arr[o + 1] = z; arr[o + 2] = y
            arr[o + 3] = Color.red(col) / 255f; arr[o + 4] = Color.green(col) / 255f; arr[o + 5] = Color.blue(col) / 255f; arr[o + 6] = brk
        }
        put(0, car.x, car.z, car.yaw, bodyColor, if (brake > 0.1f && car.vx > 0.5f) 1f else 0f)
        var i = 1
        for (t in tr.cars) put(i++, t.x, t.z, t.yaw, t.color, if (t.braking) 1f else 0f)
        for (o in others.values) put(i++, o[0], o[1], o[2], o[3].toInt(), 0f)
        f.cars = arr; f.carCount = n
        f.headlights = lights || env.streetLights
        f.hour = env.hour; f.weather = env.weather; f.dayOfYear = env.dayOfYear; f.timeSec = simT
        rd.frame = f
        // Ovoz
        sound.rpm = car.rpm; sound.throttle = gas; sound.speed = car.speed; sound.skid = (car.skid * (car.speed / 10f).coerceAtMost(1f)).coerceAtLeast(car.wheelSpin * 0.6f)
        sound.rain = if (env.weather == Environment.Weather.RAIN) 1f else 0f
        // HUD
        mini.carX = car.x; mini.carZ = car.z; mini.carYaw = car.yaw
        mini.others = others.values.map { it[0] to it[1] }
        mini.invalidate()
        hud.kmh = car.kmh; hud.gear = if (car.reverse) "R" else car.gear.toString(); hud.fps = rd.fps
        hud.cockpit = camMode == 1
        hud.street = c.nearestRoad(car.x, car.z, 30f)?.let { c.name(c.roads[it.road].name) } ?: ""
        hud.invalidate()
    }

    private fun applyRealTimeClockOnly() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tashkent"))
        env.hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f
    }

    private fun navTick(r: Route) {
        val (done, off) = r.progress(car.x, car.z)
        val now = System.currentTimeMillis()
        if (off > 35f) { if (offSince == 0L) offSince = now else if (now - offSince > 3000) { offSince = 0L; routeTarget?.let { hud.toast("Yo'l qayta hisoblandi"); setRoute(it) }; return } } else offSince = 0L
        val text = r.instruction(done)
        navBanner.text = "➜ $text"
        navBanner.visibility = View.VISIBLE
        val idx = r.turns.indexOfFirst { it.at > done - 5f }
        if (idx >= 0) {
            val d = r.turns[idx].at - done
            if (d < 160f && d > 60f && spokenTurn != idx) { spokenTurn = idx; host.pegasus.speaker.say(text) }
            if (d < 40f && spokenNear != idx) { spokenNear = idx; host.pegasus.speaker.say(if (r.turns[idx].dir == 2) "Yetib keldingiz" else text.substringAfter("keyin ").ifEmpty { text }) }
            if (r.turns[idx].dir == 2 && d < 20f) { route = null; mini.route = null; monitor?.route = null; navBanner.visibility = View.GONE; hud.toast("Yetib keldingiz: ${r.targetName}") }
        }
    }

    override fun onShown() {
        room?.onMessage = { m ->
            if (m.type == "cp" && m.from != me) {
                val x = m["x"]?.toFloatOrNull(); val z = m["z"]?.toFloatOrNull(); val y = m["y"]?.toFloatOrNull()
                if (x != null && z != null && y != null) others[m.from] = floatArrayOf(x, z, y, (m["c"]?.toIntOrNull() ?: -1).toFloat(), System.currentTimeMillis().toFloat())
            }
        }
        gl?.onResume()
        if (city != null) { sound.start(); startSensors() }
    }

    override fun onHidden() {
        gl?.onPause()
        sound.stop()
        sensors?.unregisterListener(this)
    }

    override fun onPauseScreen() { gl?.onPause(); sound.stop() }
    override fun onResumeScreen() { gl?.onResume(); if (city != null) sound.start() }

    // ---------- Ovoz buyruqlari ----------

    override fun onCommand(c: Command): String? {
        val cd = city ?: return null
        val s = UzText.normalize(c.heard.ifEmpty { c.text })
        fun has(vararg k: String) = k.any { s.contains(it) }
        return when {
            has("olib bor", "yo'l ko'rsat", "qanday boraman", "ga bor") -> {
                val q = s.replace(Regex("(ga|ka|qa)? ?(olib bor|yo'l ko'rsat|qanday boraman|bor).*"), "").replace("pegasus", "").trim()
                val p = cd.search(q).firstOrNull() ?: return "\"$q\" topilmadi."
                setRoute(p); null
            }
            has("yo'lni bekor", "navigatorni o'chir") -> { route = null; mini.route = null; navBanner.visibility = View.GONE; "Yo'l bekor qilindi." }
            has("fara") -> { lights = !lights; if (lights) "Faralar yoqildi." else "Faralar o'chirildi." }
            has("monitor") -> { openMonitor(0); null }
            has("xarita", "navigator") -> { openMonitor(1); null }
            has("ratsiya") -> { openMonitor(3); null }
            has("chat", "kanal", "guruh") -> { openMonitor(2); null }
            has("yomg'ir") -> { realTime = false; env.weather = Environment.Weather.RAIN; "Yomg'ir." }
            has("qor") -> { realTime = false; env.weather = Environment.Weather.SNOW; "Qor yog'moqda." }
            has("tuman") -> { realTime = false; env.weather = Environment.Weather.FOG; "Tuman." }
            has("ochiq havo", "quyosh") -> { realTime = false; env.weather = Environment.Weather.CLEAR; "Havo ochiq." }
            has("tun", "kechasi") -> { realTime = false; env.hour = 23f; "Tun." }
            has("kunduz", "kun qil") -> { realTime = false; env.hour = 13f; "Kunduzi." }
            has("kamera") -> { camMode = (camMode + 1) % 3; camInit = false; null }
            has("signal") -> { horn(); null }
            has("tezlik", "qancha tez") -> "${car.kmh.toInt()} kilometr soatiga."
            has("qayerdaman", "qaysi ko'cha") -> cd.nearestRoad(car.x, car.z, 40f)?.let { "Siz ${cd.name(cd.roads[it.road].name).ifEmpty { "nomsiz ko'cha" }}dasiz." } ?: "Ko'chadan tashqaridasiz."
            else -> if (monitorShown && s.startsWith("och")) { monitor?.go(s.removePrefix("och").trim()); null } else null
        }
    }

    // ---------- HUD ----------

    private class Hud(ctx: Context) : View(ctx) {
        var kmh = 0f; var gear = "1"; var fps = 0f; var street = ""; var cockpit = false
        var safeTop = 0; var safeBottom = 0
        private var toastText = ""; private var toastUntil = 0L
        private val d = resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        private val f = Paint(Paint.ANTI_ALIAS_FLAG)
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        fun toast(s: String) { toastText = s; toastUntil = System.currentTimeMillis() + 2500; invalidate() }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (cockpit) {
                // Asboblar paneli
                f.color = 0xF0101418.toInt(); c.drawRect(0f, h * 0.72f, w, h, f)
                f.color = 0xFF1C232C.toInt(); c.drawRoundRect(RectF(w * 0.3f, h * 0.745f, w * 0.7f, h * 0.83f), 14 * d, 14 * d, f)
                p.textSize = 12 * d; p.color = 0xFF4DA3FF.toInt(); c.drawText("🖥 Monitor — bosing", w / 2, h * 0.795f, p)
                arc.color = 0xFF2A323C.toInt(); arc.strokeWidth = 14 * d
                c.drawArc(RectF(w * 0.18f, h * 0.84f, w * 0.82f, h * 1.2f), 200f, 140f, false, arc)
            }
            // Spidometr
            val cx = w / 2; val cy = h - safeBottom - 64 * d
            f.color = 0xAA000000.toInt(); c.drawCircle(cx, cy, 46 * d, f)
            arc.strokeWidth = 5 * d; arc.color = 0x44FFFFFF
            val r = RectF(cx - 40 * d, cy - 40 * d, cx + 40 * d, cy + 40 * d)
            c.drawArc(r, 135f, 270f, false, arc)
            arc.color = if (kmh > 100) 0xFFFF5D6C.toInt() else 0xFF3DDC97.toInt()
            c.drawArc(r, 135f, 270f * (kmh / 200f).coerceIn(0f, 1f), false, arc)
            p.color = Color.WHITE; p.textSize = 26 * d; c.drawText("${kmh.toInt()}", cx, cy + 8 * d, p)
            p.textSize = 10 * d; p.color = 0xFFB0B8C4.toInt(); c.drawText("km/soat · $gear", cx, cy + 24 * d, p)
            if (street.isNotEmpty()) {
                p.textSize = 13 * d; p.color = Color.WHITE
                f.color = 0x88000000.toInt(); val tw = p.measureText(street) / 2 + 12 * d
                c.drawRoundRect(cx - tw, cy - 80 * d, cx + tw, cy - 58 * d, 11 * d, 11 * d, f)
                c.drawText(street, cx, cy - 64 * d, p)
            }
            p.textSize = 9 * d; p.color = 0x88FFFFFF.toInt(); p.textAlign = Paint.Align.LEFT
            c.drawText("${fps.toInt()} fps · © OpenStreetMap (ODbL)", 8 * d, h - safeBottom - 6 * d, p)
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

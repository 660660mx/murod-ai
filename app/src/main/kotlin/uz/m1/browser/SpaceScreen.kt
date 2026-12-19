package uz.m1.browser

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.view.PreviewView
import uz.m1.core.*
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

interface SpaceHost {
    val activity: MainActivity
    /** Tab mazmuni: sayt, bosh sahifa yoki xato. */
    fun contentFor(tab: Tab): View
    fun focus(tab: Tab)
    fun close(tab: Tab)
    fun openTab(url: String?): Tab
    fun openMedia(find: PageFind, opener: Tab)
    fun pageMenu()
    fun leave()
    fun command(c: Command): (() -> Unit)?
    fun withCamera(done: () -> Unit)
    fun say(text: String)
    fun pickModel()
    /** Hozir eng ustda turgan oyna (dialog yoki ilovaning o'zi). */
    fun topWindow(): android.view.Window
    fun load(url: String)
    /** Uxlayotgan oynaning sahifasini xotiradan bo'shatadi, holatini saqlaydi. */
    fun park(tab: Tab)
    fun fullScreen(on: Boolean)
    fun withMicrophone(done: () -> Unit)
    /** Bluetooth / Wi-Fi Direct orqali yaqindagi o'yin ruxsatlari. */
    fun withNearby(done: (Boolean) -> Unit)
    /** Video studiya: ekranni videoga yozish (yana chaqirilsa to'xtaydi). */
    fun recordScreen()
}

/** Fazoviy rejim ekrani: oynalar, qo'llar, 3D jismlar va boshqaruv paneli. */
@SuppressLint("ViewConstructor")
class SpaceScreen(internal val host: SpaceHost, internal val prefs: Prefs, internal val flat: Boolean = false) : FrameLayout(host.activity), Choreographer.FrameCallback {
    internal val act = host.activity
    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()

    internal val physics = Physics()
    internal val ui = Interaction(physics)
    internal val space = HandSpace()
    private val predictor = HandPredictor()
    internal val gestures = GestureEngine()
    internal val air = AirPointer()
    internal val face = FaceLogic()
    internal var faceSeen = false
    private val skins = java.util.concurrent.ConcurrentHashMap<Int, SkinEstimate>()
    private var light = LightEstimator().light

    private val rear = PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; visibility = GONE }
    /** AIRTE X uslubi orqa kamera foniga. */
    internal val looks = Looks(rear)
    internal fun look(i: Int) { prefs.look = i; looks.set(i); stage.look = i }
    private val arBack = TextureView(context).apply { visibility = GONE }
    internal val layer = SpatialLayer(context, ui)
    /** Fazoda turadigan oddiy ko'rinishlar: mashina ekrani. Qo'l qatlami ostida. */
    internal val panels = PanelLayer(context).apply { visibility = GONE }
    private val front = TextureView(context).apply { isOpaque = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    internal val chrome = FrameLayout(context)
    internal val dock = LinearLayout(context)
    internal val status = context.label("", 13f)
    private val monitor = context.label("", 12f, Palette.muted)
    private val undoChip = context.label("", 14f)
    internal val sheet = LinearLayout(context)
    internal val keyboard = AirKeyboard(this)
    private val fingerTaps = FingerTaps()
    internal val assist = Assist(this)
    private val snaps = HashMap<Int, Snap>()
    /** Chimchilash paytida ko'rsatkich nishonda turadi: bosish boshidagi siljish. */
    private val pull = HashMap<Int, FloatArray>()
    private val cursors = HashMap<Int, FloatArray>()
    internal val palmMenu = LinearLayout(context)
    internal val ink = InkLayer(context, this)
    internal val sounds = Sounds()
    internal var gameView: GameView? = null
    internal val log by lazy { GameLog(prefs) }
    /** Ochiq xona varag'i server xabari kelganda shu orqali yangilanadi. */
    internal var lobby: (() -> Unit)? = null
    /** Katta xonada xabar ko'p: varaq bir nechtasiga bir marta yangilanadi va surilgan joyi saqlanadi. */
    private val renew = Runnable {
        gameView?.netChanged(); val go = lobby
        if (sheet.visibility == VISIBLE && go != null) { val y = (sheet.getChildAt(1) as? android.widget.ScrollView)?.scrollY ?: 0; go(); (sheet.getChildAt(1) as? android.widget.ScrollView)?.let { v -> v.post { v.scrollTo(0, y) } } }
    }
    private val netLazy = lazy { NetPlay(this).also { n ->
        n.session.changed = { main.removeCallbacks(renew); main.postDelayed(renew, 130) }
        n.session.began = { g -> openStage(g) }
        n.session.ended = { l -> if (gameView?.online == true) closeGame(); roomSheet(l) }
        n.session.said = { p, k -> val t = uz.m1.core.net.Session.PHRASES.getOrNull(k); if (t != null) { if (gameView != null) gameView?.bubble("${p.name}: $t") else host.say("${p.name}: $t") } }
        n.session.note = { host.say(it) }
    } }
    internal val net by netLazy
    internal fun netGame(): uz.m1.core.games.Game? = if (netLazy.isInitialized()) net.session.game else null
    private val rings = HashMap<Int, HandRing>()

    internal val stage = GlStage(front, arBack, { name, a, b -> main.post { deviceReady(name, a, b) } }, { m -> main.post { host.say(m) } })
    internal val objects = Objects(physics, stage)
    internal var governor: PerfGovernor? = null
    internal var plan = PerfPlan(Tier.LITE, .6f, 60, 20, "")
    private val stats = RenderStats()
    internal val engine = HandEngine(act, prefs, ::onHands, ::cameraFailed, { s -> cameraNote = s }, ::onFace)
    private var cameraNote: String? = null
    internal var cameraOn = false
    internal var dual = false
    internal var dualSupported = false

    internal var mode = SpaceMode.SCREEN; private set
    private var ar: ArCamera? = null
    internal var camera = Pose.IDENTITY; private set
    private var yaw = 0f; private var pitch = 0f; private var zoom = 0f
    private var sensorRot: Quat? = null; private var sensorBase = 0f
    private var tiltNow = 0f
    private var fov = FOV
    internal var view3 = View3(1080f, 1800f, FOV)
    private var floorY = -FLOOR

    private var lastFrame: HandFrame? = null
    internal var tracked: List<TrackedHand> = emptyList()
    internal var placed: List<SpaceHand> = emptyList()
    internal var states: Map<Int, HandState> = emptyMap()
    private var handLatency = 0f
    private var glow = Vec3(.14f, .17f, .22f)
    private var glowAt = 0L
    private var lastNs = 0L; private var lastPlan = 0L; private var lastFrameStat = 0L
    private var active = false
    private var startedAt = 0L
    private var cpuAt = 0L; private var cpuMs = 0L; private var cpuLoad = 0
    private var undo: (() -> Unit)? = null
    private var meshCell = 0f
    internal var calibrating: CalibrationFlow? = null
    internal var studio: StudioRun? = null
    internal var studioThing: Thing? = null
    internal var calibrationDot: View? = null
    internal var onTick: (() -> Unit)? = null
    private var buttonError: Float? = null
    private var held: Pair<Body, Pose>? = null
    private var heldMove = 0f; private var heldTurn = 0f; private var heldScale = 1f; private var releasedOnce = false

    init {
        // Konter AR modellari: assets dan, birinchi kerak bo'lganda fon oqimida pishiriladi.
        uz.m1.core.games.ArStrike.loader = { n -> act.assets.open(n).use { it.readBytes() } }
        Thread({ runCatching { uz.m1.core.games.Army.load(uz.m1.core.games.ArStrike.loader!!); uz.m1.core.games.Army.ball.load(uz.m1.core.games.ArStrike.loader!!); uz.m1.core.games.Garage.load(uz.m1.core.games.ArStrike.loader!!) } }, "M1-Army").apply { priority = Thread.MIN_PRIORITY; isDaemon = true; start() }
        if (!flat) background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1B2430"), Color.parseColor("#0E1116"), Color.parseColor("#141B24")))
        for (v in if (flat) listOf(front) else listOf(rear, arBack, layer, panels, ink, front)) addView(v, LayoutParams(MATCH, MATCH))
        if (!flat) arBack.visibility = VISIBLE // muhit shu qatlamda chiziladi
        addView(chrome, LayoutParams(MATCH, MATCH))
        buildChrome()
        gestures.profile = prefs.calibration.profile
        gestures.templates += prefs.templates
        applySettings()
        ui.rescale = { b, k -> objects.rescale(b, k) }
        layer.onLook = { dx, dy -> look(dx * .0016f, dy * .0016f) }
        layer.onZoom = { k -> zoom = (zoom + (k - 1) * .35f).coerceIn(-.9f, .30f) }
        layer.onTouched = { v -> if (v.tab !== act.currentTab) host.focus(v.tab) }
        stage.hands = ::freshHands
        stage.start()
    }

    // ---------- Hayot sikli ----------

    fun whenSized(go: () -> Unit) {
        if (width > 0 && height > 0) { go(); return }
        addOnLayoutChangeListener(object : OnLayoutChangeListener {
            override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                if (r - l > 0 && b - t > 0) { removeOnLayoutChangeListener(this); post(go) }
            }
        })
    }

    fun start() {
        if (active) return
        active = true
        lastNs = 0; stats.reset(); startedAt = SystemClock.uptimeMillis()
        ar?.let { a -> stage.post { a.resume() } }
        if (mode == SpaceMode.WORLD && ar == null) sensors(true)
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        active = false
        predictor.clear(); placed = emptyList(); tracked = emptyList(); clearRings()
        sounds.engine(null)
        sensors(false)
        ar?.let { a -> stage.post { a.pause() } }
        Choreographer.getInstance().removeFrameCallback(this)
        saveProfile()
    }

    fun destroy() {
        stop()
        if (netLazy.isInitialized()) net.destroy()
        engine.stop()
        stage.finish()
        sounds.close(); reader?.shutdown(); reader = null; speech?.destroy(); speech = null
        loader.shutdownNow()
        main.removeCallbacksAndMessages(null)
        refreshRate(0)
    }

    internal fun saveProfile() { prefs.calibration = prefs.calibration.copy(profile = gestures.profile) }

    private fun deviceReady(gpu: String, major: Int, minor: Int) {
        val am = act.getSystemService(ActivityManager::class.java); val m = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        @Suppress("DEPRECATION") val rates = act.windowManager.defaultDisplay.supportedModes.map { it.refreshRate }.distinct()
        governor = PerfGovernor(DeviceCaps(Runtime.getRuntime().availableProcessors(), (m.totalMem / 1048576).toInt(), am.isLowRamDevice, major, minor, gpu, rates)).also { it.manual = prefs.tier }
        gpuName = gpu
        val cell = if (governor!!.ceiling == Tier.LITE) 64 else 128; loader.execute { stage.setGlyphs(glyphAtlas(cell)) }
        apply(governor!!.plan())
        engine.concurrentSupported { dualSupported = it }
    }
    internal var gpuName = ""

    internal fun apply(p: PerfPlan) {
        val changed = p.tier != plan.tier
        if (p.targetFps != plan.targetFps || meshCell == 0f) refreshRate(p.targetFps)
        plan = p; stage.patience = 1000L / p.targetFps.coerceAtLeast(24) + 6
        engine.inferenceFps = p.inferenceFps; engine.highFps = p.tier >= Tier.ADVANCED; engine.lowMemory = p.tier == Tier.LITE
        ar?.imageIntervalMs = 1000L / p.inferenceFps
        if (engine.analysisHeight != p.tier.cameraHeight) engine.analysisHeight = p.tier.cameraHeight // keyingi ochilishda
        if (meshCell != p.tier.meshCell) {
            meshCell = p.tier.meshCell
            val c = meshCell
            loader.execute { val m = HandMeshBuilder.build(c); stage.setHandMesh(m) }
        }
        if (changed && p.reason.isNotEmpty()) host.say("Grafika: ${p.tier.title} (${p.reason.lowercase()})")
    }

    private fun refreshRate(fps: Int) {
        val a = act.window.attributes
        @Suppress("DEPRECATION") val d = act.windowManager.defaultDisplay
        val id = if (fps == 0) 0 else d.supportedModes.filter { it.physicalWidth == d.mode.physicalWidth && it.refreshRate >= fps - 1 }.minByOrNull { it.refreshRate }?.modeId ?: 0
        if (a.preferredDisplayModeId != id) { a.preferredDisplayModeId = id; act.window.attributes = a }
    }

    internal fun applySettings() {
        val c = prefs.calibration
        space.handScale = c.handScale; space.tilt = c.tilt; space.bones = c.bones.takeIf { it.size == Lm.COUNT }?.toFloatArray()
        space.reach = if (width > height) Calibration().reach else c.reach
        fingerTaps.sensitivity = c.tap; air.tapOn = prefs.airTap; air.dwellMs = if (prefs.dwell) 800 else 0; air.sensitivity = c.tap
        engine.faceOn = prefs.faceOn; sounds.on = prefs.sound
        space.depth.mode = prefs.distance; space.depth.custom = prefs.customDistance
        space.depth.offsetLeft = prefs.offsetLeft; space.depth.offsetRight = prefs.offsetRight
        ui.confirmTouch = prefs.confirmTouch; easyHands()
        physics.gravity = if (prefs.gravity) -5.5f else 0f
        physics.bodies.forEach { physics.release(it, it.velocity) }
        monitor.visibility = if (prefs.monitor) VISIBLE else GONE
        engine.applyPrefs()
    }

    /** Oson rejimda qo'l oyna oldida yuradi va masofadan bosadi; aks holda oynaga tegib, ortiga ham o'tadi. */
    internal fun easyHands() {
        val near = prefs.easy && mode == SpaceMode.SCREEN && studio == null || gameView != null
        space.nearest = if (near) .30f else .12f; space.farthest = if (near) (if (gameView != null) .52f else .47f) else 2.5f
        space.depth.gain = if (near) .8f else 1.25f; space.size = prefs.handSize * (gameView?.game?.handScale ?: 1f)
        ui.pokeOn = !(prefs.easy && mode == SpaceMode.SCREEN && studio == null)
    }

    // ---------- Kamera ----------

    internal fun cameraStart() = host.withCamera {
        cameraOn = true
        when {
            ar != null -> engine.start(CameraUse.EXTERNAL, null)
            mode == SpaceMode.WORLD && dual -> { engine.start(CameraUse.BOTH, null, rear); rear.visibility = VISIBLE; rear.post { look(prefs.look) } }
            mode == SpaceMode.WORLD -> { engine.start(CameraUse.REAR, rear); rear.visibility = VISIBLE; rear.post { look(prefs.look) } }
            else -> { rear.visibility = GONE; engine.start(if (prefs.frontCamera) CameraUse.FRONT else CameraUse.REAR, null) }
        }
        space.reset()
        keepScreenOn = true; cameraSince = SystemClock.uptimeMillis(); face.reset()
        refreshDock()
    }
    private var cameraSince = 0L

    internal fun cameraStop() {
        cameraOn = false
        engine.stop()
        rear.visibility = GONE
        predictor.clear(); placed = emptyList(); tracked = emptyList(); clearRings(); faceSeen = false
        keepScreenOn = false
        refreshDock()
    }

    private fun cameraFailed(message: String) { cameraStop(); if (mode == SpaceMode.WORLD) setMode(SpaceMode.SCREEN); host.say(message) }

    /** 3D skaner: haqiqiy buyumni kamera chuqurligidan nuqtalar bulutiga aylantiradi. */
    internal val scan = uz.m1.core.Scan()
    internal var scanning = false
    internal var scanDepthSeen = false
    private var scanAt = 0L
    private fun scanFrame(f: HandFrame) {
        val d = f.meta.depth ?: return; val cam = f.meta.camera ?: return; val now = android.os.SystemClock.uptimeMillis(); if (now - scanAt < 250) return; scanAt = now; scanDepthSeen = true
        val img = f.image; if (img.isRecycled) return; val w = img.width; val h = img.height
        scan.capture(cam, f.meta.focal, f.aspect, { u, v -> d.at(u, v) }, { u, v -> img.getPixel((u * w).toInt().coerceIn(0, w - 1), (v * h).toInt().coerceIn(0, h - 1)) and 0xFFFFFF })
    }

    /** Konter AR: haqiqiy pol va o'yinchi belgilarini o'yinga uzatish. */
    private val markers by lazy { MarkerEye() }
    private fun arGame(f: HandFrame) {
        (gameView?.game as? uz.m1.core.games.ArFootball)?.floorHint = ar?.floorY
        val g = gameView?.game as? uz.m1.core.games.ArStrike ?: return
        g.floorHint = ar?.floorY
        if (g.netSeats.size >= 2 && !f.mirrored) markers.look(f.image, width, height, android.os.SystemClock.uptimeMillis()) { l -> g.seen = l; g.seenAt = System.currentTimeMillis() }
    }

    private fun onHands(f: HandFrame) {
        if (scanning) scanFrame(f)
        arGame(f)
        lastFrame = f
        tracked = f.hands
        handLatency += (f.latencyMs - handLatency) * .2f
        // Qo'l bosh siljishisiz, asosiy kameraga nisbatan joylashadi; siljish hammaga birdek qo'llanadi.
        val view = f.meta.camera?.let { base.copy(camera = it) } ?: base
        val rearBackdrop = !f.mirrored && mode == SpaceMode.WORLD && gameView == null
        val now = space.place(f.hands, f.aspect, f.meta.focal, f.mirrored, view, rearBackdrop, f.capturedAt) { h ->
            val p = h.points; val c = (p[0] + p[5] + p[17]) * (1f / 3)
            f.meta.depth?.at(c.x, c.y)
        }
        predictor.push(now)
        light = f.light
        skins.keys.retainAll(f.skins.keys); skins.putAll(f.skins)
        f.palmLuma?.let { engine.adjustExposure(it) }
        f.hands.firstOrNull()?.let { h -> val c = HandMath.palmCenter(h.points, 1f); if (c.x in 0f..1f && c.y in 0f..1f) engine.focusAt(c.x, c.y) }
        if (f.hands.isNotEmpty() && (if (f.mirrored) prefs.realFront else prefs.realRear) > .02f) stage.setFrame(f.image)
    }

    private fun onFace(f: FaceFrame) {
        faceSeen = f.head != null
        val signs = face.update(f.head, f.shape, f.at)
        if (calibrating != null || studio != null) return
        for (s in signs) onSign(s)
    }

    private fun onSign(s: FaceSign) {
        when (s) {
            FaceSign.CLOSE -> { if (prefs.eyeCare) host.say("Ekran ko‘zga juda yaqin. Biroz uzoqlashtiring."); return }
            FaceSign.AWAY -> { if (prefs.pauseAway) { pausedAway = true; host.command(Command.PAUSE) }; return }
            FaceSign.BACK -> { if (pausedAway) { pausedAway = false; host.command(Command.PLAY) }; return }
            else -> Unit
        }
        // Qo'l ish bilan band yoki o'yin ketayotgan bo'lsa, yuz buyruq bermaydi.
        if (!prefs.faceCommands || gameView != null || sheet.visibility == VISIBLE || keyboard.visibility == VISIBLE || ui.busyHands.isNotEmpty() || uiHands.isNotEmpty()) return
        if ((s == FaceSign.TURN_LEFT || s == FaceSign.TURN_RIGHT) && wide && prefs.headLook) return
        run(prefs.command("f:${s.name}"), s.title, true)
    }
    private var pausedAway = false

    // ---------- Rejimlar ----------

    internal fun setMode(m: SpaceMode) {
        if (m == SpaceMode.WORLD && !act.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA)) { host.say("Bu rejim uchun orqa kamera kerak"); return }
        val on = cameraOn
        val old = camera
        engine.stop(); rear.visibility = GONE
        if (ar != null) { stage.setCamera(null); ar = null }
        mode = m; prefs.mode = m; easyHands()
        yaw = 0f; pitch = 0f; zoom = 0f; fov = FOV; sensorRot = null
        sensors(m == SpaceMode.WORLD)
        arReady = false
        camera = Pose.IDENTITY
        rebase(old, camera)
        if (m == SpaceMode.WORLD) host.withCamera { enterWorld() } else if (on) cameraStart()
        refreshDock()
    }

    private fun enterWorld() {
        if (dual) { cameraStart(); return }
        when (runCatching { ArCamera.support(act) }.getOrDefault(ArCamera.Companion.Support.UNKNOWN)) {
            ArCamera.Companion.Support.YES -> startAr()
            ArCamera.Companion.Support.INSTALL -> {
                // Aniq kuzatuv uchun Google Play Services for AR kerak; rad etilsa giroskop bilan ishlaymiz.
                val ok = runCatching { ArCamera.install(act) }.getOrNull()
                if (ok == true) startAr() else { if (ok == null) host.say("AR xizmatisiz: joylashuv faqat burilish bo‘yicha saqlanadi"); cameraStart() }
            }
            else -> { host.say("Bu telefonda ARCore yo‘q: oynalar burilish bo‘yicha joyida turadi"); cameraStart() }
        }
    }

    private fun startAr() {
        val a = ArCamera(act, { @Suppress("DEPRECATION") act.windowManager.defaultDisplay.rotation }, { width to height }, { b, t, meta -> main.post { if (cameraOn) engine.submit(b, t, meta) } }) { main.post { arFailed() } }
        a.imageIntervalMs = 1000L / plan.inferenceFps
        ar = a
        arReady = false
        stage.setCamera(a)
        cameraStart()
    }
    private var arReady = false
    private fun arFailed() {
        if (ar == null) return
        ar = null; arReady = false; sensorRot = null
        host.say("AR kamera ochilmadi: joylashuv burilish bo‘yicha saqlanadi")
        if (mode == SpaceMode.WORLD) cameraStart()
    }

    /** AR langarlari: foydalanuvchi qo'zg'atgan oyna to'xtagach yangi joyiga mahkamlanadi. */
    private class Hold(var pose: Pose, var since: Long, var fixed: Boolean)
    private val holds = HashMap<Int, Hold>()
    private fun anchors(a: ArCamera) {
        val now = SystemClock.uptimeMillis(); val fixed = a.anchored
        for (w in ui.windows) {
            val h = holds.getOrPut(w.id) { Hold(w.pose, now, false) }
            if (w.pose !== h.pose) { if (h.fixed) a.anchor(w.id, null); h.pose = w.pose; h.since = now; h.fixed = false }
            else if (!h.fixed) { if (now - h.since > 300 && !ui.gripped(w)) { a.anchor(w.id, w.pose); h.fixed = true } }
            else fixed[w.id]?.let { w.pose = it; h.pose = it }
        }
    }

    /** Oynalar yangi joyiga silliq suriladi. */
    private val moves = HashMap<SpaceWindow, Pose>()
    internal fun glide(w: SpaceWindow, to: Pose) { moves[w] = to }
    /** Qo'yib yuborilgan oyna yaqin oynaga o'zi jipslashadi va tekislanadi. */
    private fun settle(v: WindowView) { val w = v.window; if (!prefs.snapWindows || w.locked || w.group != 0) return; val near = Settle.place(w, layer.windows.map { it.window }, camera) ?: return; if ((near.pos - w.pose.pos).length() > .004f) buzz(); glide(w, near) }
    private fun animate(dt: Float) {
        val k = 1 - Math.exp((-dt / .09f).toDouble()).toFloat()
        val it = moves.entries.iterator()
        while (it.hasNext()) {
            val (w, to) = it.next()
            if (ui.gripped(w) || w !in ui.windows) { it.remove(); continue }
            w.pose = Pose.blend(w.pose, to, k)
            if ((w.pose.pos - to.pos).length() < .0008f && (w.pose.rot * to.rot.inverse()).angle() < .004f) { w.pose = to; it.remove() }
        }
    }

    /** Ekran rejimida tanlangan orqadagi oyna oldingisi bilan o'rin almashadi. */
    fun front(tab: Tab) {
        if (mode != SpaceMode.SCREEN || prefs.layout != Layout.FOCUS) return
        val w = windowFor(tab)?.window ?: return
        val first = ui.windows.maxByOrNull { (moves[it] ?: it.pose).pos.z } ?: return
        val a = moves[w] ?: w.pose; val b = moves[first] ?: first.pose
        if (first !== w && b.pos.z - a.pos.z > .05f && !ui.gripped(w)) { glide(w, b); glide(first, a) }
    }

    /** Klaviatura ochilganda bosilgan joy ko'rinib turadi, oynalar o'lchami o'zgarmaydi. */
    fun keyboard(px: Int) {
        val typing = sheet.visibility == VISIBLE
        chrome.translationY = if (typing) -px.toFloat() else 0f
        val shift = if (typing || px == 0 || !layer.hasFocus()) 0f else (layer.lastTouchY - (height - px) * .5f).coerceIn(0f, px.toFloat())
        for (v in listOf(rear, arBack, layer, ink, front)) v.animate().translationY(-shift).setDuration(160).start()
    }

    private fun rebase(old: Pose, new: Pose) {
        val change = new * old.inverse()
        for (w in ui.windows) w.pose = change * w.pose
        objects.rebase(change)
        floorY = new.pos.y - FLOOR
        moves.clear(); holds.clear()
        predictor.clear()
    }

    private val sensorListener = object : SensorEventListener {
        private val m = FloatArray(4)
        override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        override fun onSensorChanged(e: SensorEvent) {
            SensorManager.getQuaternionFromVector(m, e.values)
            @Suppress("DEPRECATION") val turn = act.windowManager.defaultDisplay.rotation
            // Android dunyosida z tepaga; sahnada y tepaga.
            val q = Quat.axis(Vec3(1f, 0f, 0f), -Math.PI.toFloat() / 2) * Quat(m[1], m[2], m[3], m[0]) * Quat.axis(Vec3(0f, 0f, 1f), -turn * Math.PI.toFloat() / 2)
            val f = q.rotate(Vec3(0f, 0f, -1f))
            tiltNow = kotlin.math.asin(f.y.coerceIn(-1f, 1f))
            if (sensorRot == null) sensorBase = kotlin.math.atan2(-f.x, -f.z)
            sensorRot = (Quat.axis(Vec3(0f, 1f, 0f), -sensorBase) * q).normalized()
        }
    }
    private fun sensors(on: Boolean) {
        val sm = act.getSystemService(SensorManager::class.java)
        sm.unregisterListener(sensorListener)
        if (on) (sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR))?.let { sm.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME) }
    }
    /** Kalibrovka telefon egilishini o'qishi uchun. */
    internal fun readTilt(): Float = tiltNow
    internal fun needTilt(on: Boolean) { if (on || mode != SpaceMode.WORLD) sensors(on) }

    /** Bosh siljishisiz asosiy ko'rinish. */
    internal var base = View3(1080f, 1800f, FOV); private set
    private var eyeX = 0f; private var eyeY = 0f
    /** Oynalar atrofga yoyilganmi: shunda bosh burish va tortish atrofga qaratadi. */
    private val wide get() = !flat && (prefs.layout != Layout.FOCUS || mode == SpaceMode.FREE)
    internal fun look(y: Float, p: Float) { if (mode != SpaceMode.WORLD) { yaw = (yaw + y).coerceIn(-2.6f, 2.6f); pitch = (pitch + p).coerceIn(-.9f, .9f) } }
    internal fun lookHome() { yaw = 0f; pitch = 0f; zoom = 0f }

    private fun updateCamera(dt: Float) {
        val w = max(1, width).toFloat(); val h = max(1, height).toFloat()
        // Fokus uzun tomondan olinadi: telefon yonboshlasa oyna o'lchami va matn o'zgarmaydi.
        var focal = max(w, h) / 2 / kotlin.math.tan(FOV / 2)
        val g = gameView?.game
        if (g != null) {
            val a = ar; val p = a?.pose; val q = sensorRot
            if (g.worldLocked && mode == SpaceMode.WORLD && a != null && p != null) { focal = h / 2 / kotlin.math.tan(a.fovY / 2); camera = p }
            else if (g.worldLocked && mode == SpaceMode.WORLD && a == null && q != null) { camera = Pose(ZERO, q); val f = lastFrame?.takeIf { !it.mirrored }; if (f != null) { val shown = min(1f, h / w * f.aspect); focal = h / shown * f.meta.focal } }
            else { focal = min(focal, min(w / 2 / g.needWide, h / 2 / g.needTall)); camera = g.camera }
        } else when (mode) {
            SpaceMode.SCREEN -> {
                if (wide && prefs.headLook && faceSeen && kotlin.math.abs(face.yaw) > .17f && calibrating == null) yaw = (yaw - (face.yaw - Math.copySign(.17f, face.yaw)) * 2.4f * dt).coerceIn(-2.6f, 2.6f)
                val r = Quat.axis(Vec3(0f, 1f, 0f), yaw) * Quat.axis(Vec3(1f, 0f, 0f), pitch)
                camera = Pose(r.rotate(Vec3(0f, 0f, -zoom)), r)
            }
            SpaceMode.FREE -> {
                val r = Quat.axis(Vec3(0f, 1f, 0f), yaw) * Quat.axis(Vec3(1f, 0f, 0f), pitch); val c = Vec3(0f, 0f, -.55f)
                camera = Pose(c + r.rotate(Vec3(0f, 0f, .55f - zoom)), r)
            }
            SpaceMode.WORLD -> {
                val a = ar; val p = a?.pose
                if (a != null && p != null) {
                    focal = h / 2 / kotlin.math.tan(a.fovY / 2)
                    if (!arReady) { arReady = true; rebase(camera, p) }
                    camera = p
                    anchors(a)
                } else if (a == null) sensorRot?.let { q ->
                    val next = Pose(ZERO, q)
                    if (!arReady) { arReady = true; rebase(camera, next) }
                    camera = next
                    // Ekran orqa kamera tasvirining o'rtasini qoplaydi.
                    val f = lastFrame?.takeIf { !it.mirrored }
                    if (f != null) { val shown = min(1f, h / w * f.aspect); focal = h / shown * f.meta.focal }
                }
            }
        }
        base = View3(w, h, 2 * kotlin.math.atan(h / 2 / focal), camera)
        // Derazadan qarash: bosh qayerga siljisa, olam o'shanga mos ko'rinadi.
        val on = prefs.parallax && faceSeen && mode != SpaceMode.WORLD && !flat
        val k = min(1f, dt * 9)
        eyeX = lerp(eyeX, if (on) (face.x * .55f).coerceIn(-.075f, .075f) else 0f, k); eyeY = lerp(eyeY, if (on) (face.y * .55f).coerceIn(-.06f, .06f) else 0f, k)
        view3 = if (kotlin.math.abs(eyeX) + kotlin.math.abs(eyeY) < .0004f) base else base.eye(eyeX, eyeY, if (g != null) max(.35f, (g.camera.pos - Vec3(0f, 0f, 0f)).length()) else .55f)
    }

    // ---------- Oynalar ----------

    internal fun windowFor(tab: Tab) = layer.windows.firstOrNull { it.tab === tab }
    internal fun focused(): WindowView? = layer.windows.firstOrNull { it.tab === host.activity.currentTab }

    /** Tabni fazoda ko'rsatadi yoki mazmunini yangilaydi. */
    fun sync(tab: Tab) {
        if (flat) return
        var v = windowFor(tab)
        if (v == null) { v = addWindow(tab) }
        // Uxlayotgan oynani fon hodisalari uyg'otmaydi, faqat foydalanuvchi tanlasa uyg'onadi.
        if (v.sleeping && tab !== act.currentTab) return
        if (v.sleeping) { v.sleeping = false }
        rest(v)
        val c = host.contentFor(tab)
        if (v.body.childCount != 1 || v.body.getChildAt(0) !== c) {
            v.body.removeAllViews(); (c.parent as? ViewGroup)?.removeView(c)
            v.body.addView(c, LayoutParams(MATCH, MATCH))
        }
        v.refresh()
    }

    private fun addWindow(tab: Tab): WindowView {
        val w = SpaceWindow((ui.windows.maxOfOrNull { it.id } ?: 0) + 1, defaultWidth(), defaultHeight())
        w.pose = freePlace()
        val v = WindowView(context, w, tab, ::onWindow)
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        ui.windows += w
        layer.addView(v)
        return v
    }

    /** Tabni sahifasini yuklamasdan, surat yoki nom bilan ko'rsatadi: o'nlab oyna uchun. */
    fun show(tab: Tab) {
        if (flat || windowFor(tab) != null) return
        if (tab.web != null && live() < most()) { sync(tab); return }
        val v = addWindow(tab); v.sleep(tab.shot); if (tab.web != null) host.park(tab)
    }

    private fun live() = layer.windows.count { !it.sleeping && !it.tab.home }
    private fun most() = when (plan.tier) { Tier.LITE -> 2; Tier.STANDARD -> 3; Tier.ADVANCED -> 5; Tier.ULTRA -> 7 }
    /** Xotira cheklangan: eng ko'p ishlatilmagan oynalar so'nggi ko'rinishi suratga olinib uxlaydi. */
    private fun rest(keep: WindowView) {
        while (live() - (if (keep.sleeping || keep.tab.home) 0 else 1) >= most()) {
            val old = layer.windows.filter { !it.sleeping && !it.tab.home && it.tab.media == null && it !== keep && it.tab !== act.currentTab }.minByOrNull { it.tab.usedAt } ?: return
            old.tab.web?.let { w -> if (w.width > 0 && w.height > 0) runCatching { old.tab.shot = Bitmap.createBitmap(w.width / 2, w.height / 2, Bitmap.Config.RGB_565).also { b -> android.graphics.Canvas(b).apply { scale(.5f, .5f); translate(-w.scrollX.toFloat(), -w.scrollY.toFloat()); w.draw(this) } } } }
            old.sleep(old.tab.shot); host.park(old.tab)
        }
    }

    private fun defaultWidth() = (min(width, height) / focalBase() * SpatialLayer.REF * .86f).takeIf { width > 0 }?.coerceIn(.14f, .30f) ?: .20f
    private fun defaultHeight() = if (width > height) .20f else .33f
    private fun focalBase() = max(1, max(width, height)) / 2f / kotlin.math.tan(FOV / 2)

    /** Yangi oyna ko'z oldida ochiladi, keyin joylashuvga qo'shiladi. */
    private fun freePlace(): Pose {
        val n = ui.windows.count { (camera.inverse().apply(it.pose.pos) - Vec3(0f, .01f, -.55f)).let { d -> kotlin.math.abs(d.x) < .08f && kotlin.math.abs(d.y) < .08f } }
        return camera * Pose(Vec3(.03f * (n % 4), .015f - .02f * (n % 4), -.55f + .03f * (n % 4)))
    }

    fun remove(tab: Tab) {
        val v = windowFor(tab) ?: return
        ar?.anchor(v.window.id, null); holds.remove(v.window.id); moves.remove(v.window)
        v.body.removeAllViews(); layer.removeView(v); ui.remove(v.window)
    }

    internal fun arrange(undoable: Boolean = true, layout: Layout = prefs.layout) {
        prefs.layout = layout
        val order = layer.windows.filter { !it.window.locked }.sortedWith(compareByDescending<WindowView> { it.tab === act.currentTab }.thenByDescending { it.tab.usedAt })
        val before = ui.windows.associateWith { it.pose to it.scale }
        if (mode != SpaceMode.WORLD) { lookHome() }
        val from = if (mode == SpaceMode.WORLD) level(camera) else Pose.IDENTITY
        val put = Layouts.place(layout, order.map { it.window.width to it.window.height })
        order.forEachIndexed { i, v -> v.window.scale = put[i].scale; glide(v.window, from * put[i].pose) }
        if (undoable) offerUndo("${layout.title}: ${order.size} oyna") { for ((w, s) in before) { w.scale = s.second; glide(w, s.first) } }
    }

    private fun level(p: Pose): Pose { val f = p.rot.rotate(Vec3(0f, 0f, 1f)); return Pose(p.pos, Quat.axis(Vec3(0f, 1f, 0f), kotlin.math.atan2(f.x, f.z))) }

    private fun onWindow(v: WindowView, a: WindowView.Action) {
        host.focus(v.tab)
        when (a) {
            WindowView.Action.BACK -> host.command(Command.BACK)
            WindowView.Action.CLOSE -> host.close(v.tab)
            WindowView.Action.MORE -> windowSheet(v)
        }
    }

    // ---------- Kadr ----------

    override fun doFrame(ns: Long) {
        if (!active) return
        Choreographer.getInstance().postFrameCallback(this)
        val hz = plan.targetFps.toFloat()
        if (lastNs != 0L && ns - lastNs < 1e9 / hz * .72) return
        val dt = if (lastNs == 0L) .016f else ((ns - lastNs) / 1e9f).coerceIn(.001f, .05f)
        lastNs = ns
        val began = System.nanoTime()
        val now = SystemClock.uptimeMillis()
        updateCamera(dt)
        animate(dt)
        placed = predictor.at(now)
        val (st, events) = gestures.update(placed, now, camera, ui.busyHands + uiHands.keys)
        states = st
        val g = gameView
        // Kalibrovka paytidagi harakatlar hech narsani bosmaydi.
        val quiet = calibrating != null
        val blocked = if (g == null && !flat && ui.pokeOn) placed.filter { ui.near(it) }.map { it.id }.toSet() else emptySet()
        val taps = air.update(placed, st, view3, now, blocked)
        aim(g, now)
        if (keyboard.isShown && !quiet) {
            val kx = keyboard.left.toFloat(); val ky = keyboard.top + chrome.translationY
            val typed = fingerTaps.update(placed, st, view3, now); fun local(t: FingerTaps.Tip) = t.copy(x = t.x - kx, y = t.y - ky)
            keyboard.fingers(fingerTaps.tips.filter { onKeyboard(it.x, it.y) }.map(::local)); typed.filter { onKeyboard(it.x, it.y) }.forEach { keyboard.fingerTap(local(it), now) }
        }
        // Ekrandagi tugmalar (panel, dialog, menyu) birinchi navbatda; qolgan qo'llar fazoda ishlaydi.
        val clicks = if (quiet) emptyList() else taps.filterNot(::chromeClick)
        val free = if (quiet) emptyMap() else chromeTouch(st, now)
        if (g == null) for (e in events) onGesture(e)
        if (!flat) { val want = if (ar != null || env() != null || g != null) VISIBLE else GONE; if (arBack.visibility != want) arBack.visibility = want }
        if (flat) { rings(now); if (stage.ready) stage.draw(scene(now)); perf(ns, began, now); return }
        if (g != null) g.frame(dt, now, placed, free, clicks) else {
            val out = ui.update(placed, free, view3, now) { predictor.velocity(it) }
            buttonError = null
            out.forEach(::onSpace)
            clicks.forEach(::airClick)
            // Chimchilab bosilgan fazodagi tugma.
            for (k in air.releases) if (k.tap && calibrating == null) ui.target(k.x, k.y, view3)?.let { t -> if (t.button != null) { buttonError = Vec3(t.u, t.v, 0f).length(); rings[k.hand]?.flash(); buzz() } }
            ink.frame(placed, free, view3)
            objects.inspect(view3, now)
            physics.floorY = floorY
            physics.step(dt)
            layer.update(view3)
        }
        trackHeld()
        studioTick(now)
        calibrating?.let { c ->
            c.update(CalibrationFlow.Input(tracked, placed, face.head.takeIf { faceSeen }, prefs.calibration.swapSides, space.handScale, tiltNow, lastFrame?.mirrored ?: true, lastFrame?.aspect ?: .75f, now, tracked.firstOrNull()?.let { space.learned(it.id) }))
        }
        onTick?.invoke()
        rings(now)
        stage.draw(scene(now))
        if (g == null) sampleGlow(now)
        if (prefs.breaks && cameraOn && now - cameraSince > 25 * 60_000) { cameraSince = now; host.say("25 daqiqa bo‘ldi. Qo‘l va ko‘zingizga biroz dam bering.") }
        perf(ns, began, now)
    }

    /** Ko'rsatkichlarni nishonga tortadi va har qo'lga barqaror mo'ljal nuqtasi beradi. */
    private fun aim(g: GameView?, now: Long) {
        val ids = air.cursors.map { it.hand }.toSet()
        snaps.keys.retainAll(ids); pull.keys.retainAll(ids); cursors.clear()
        for (p in air.presses) snaps[p.hand]?.let { pull[p.hand] = floatArrayOf(it.x - p.x, it.y - p.y) }
        for (c in air.cursors) {
            var x = c.x; var y = c.y
            if (c.down) {
                // Nishonda bosildi: surish boshlanmaguncha aynan o'sha nuqta ushlanadi.
                pull[c.hand]?.let { x += it[0]; y += it[1] }
                if (c.dragging) snaps.remove(c.hand)
            } else {
                pull.remove(c.hand)
                val free = g != null && !overUi(x, y)
                val hit = if (free) null else assist.find(c.hand, x, y, overUi(x, y), view3)
                if (hit == null) snaps.remove(c.hand) else { snaps[c.hand] = hit; x = hit.x; y = hit.y }
            }
            cursors[c.hand] = floatArrayOf(x, y, c.x, c.y)
        }
        // Qo'yib yuborilgan kadrda ham mo'ljal o'sha joyda qoladi.
        placed = placed.map { h ->
            val c = cursors[h.id] ?: return@map h
            if (states[h.id]?.fist == true) return@map h
            val z = view3.project(h.pinchPoint)?.z ?: return@map h
            h.copy(aim = view3.unproject(c[0], c[1], z))
        }
    }

    internal fun clickAt(c: AirPointer.Click) = snaps[c.hand]?.let { it.x to it.y } ?: (c.x to c.y)

    /** Masofadan bosish: ko'rsatkich ostidagi narsa bosiladi. */
    private fun airClick(c: AirPointer.Click) {
        val s = snaps[c.hand] ?: assist.find(c.hand, c.x, c.y, false, view3)
        val x = s?.x ?: c.x; val y = s?.y ?: c.y
        val t = ui.target(x, y, view3) ?: return
        rings[c.hand]?.flash(); buzz(); sounds.play(uz.m1.core.games.Sound.CLICK, (x / width - .5f) * 1.4f, .35f)
        t.button?.let { buttonError = Vec3(t.u, t.v, 0f).length(); return }
        t.body?.let { b -> objects.thing(b)?.let { o -> physics.release(b, view3.camera.rot.rotate(Vec3(0f, .5f, -.7f))); if (o.inspecting) objects.stopInspect(o) }; return }
        val v = layer.windows.firstOrNull { it.window === t.window } ?: return
        if (v.tab !== act.currentTab) host.focus(v.tab)
        if (v.sleeping) return
        layer.tap(v.window.id, t.u, t.v); typingSoon()
    }

    /** Yozish maydoni tanlangan bo'lsa, havo klaviaturasi ochiladi. */
    internal fun typingSoon() {
        if (!prefs.airKeyboard || !cameraOn || placed.isEmpty()) return
        main.postDelayed({ act.currentTab.web?.let { w -> Media.editing(w) { on -> if (on && placed.isNotEmpty()) { act.hideIme(); keyboard.open() } } } }, 280)
    }

    /** GL oqimi asosiy oqim kechikkanda qo'llarni shu orqali oladi. */
    @Volatile private var showGameHands = true
    private fun freshHands(): List<HandDraw>? = if (gameView == null || showGameHands) predictor.at(SystemClock.uptimeMillis()).map { h -> HandDraw(h.side == Side.LEFT, HandSkeleton.matrices(h.points, h.side), h.toImage, skins[h.id] ?: LightEstimator.DEFAULT_SKIN) } else null

    private fun scene(now: Long): Scene {
        showGameHands = gameView?.game?.let { it.showHands && it.ghosts.isEmpty() } ?: true
        gameView?.let { return it.scene(view3, plan, light, now / 1000f % 600f) }
        val lite = plan.tier == Tier.LITE
        val tips = FloatArray(min(Shaders.MAX_TIPS, placed.size * 5) * 4)
        placed.flatMap { h -> Lm.TIPS.map { Triple(h.points[it], RestHand.radius[it] * h.palmSize / RestHand.PALM_LENGTH, 0) } }.take(Shaders.MAX_TIPS).forEachIndexed { i, (p, r, _) ->
            tips[i * 4] = p.x; tips[i * 4 + 1] = p.y; tips[i * 4 + 2] = p.z; tips[i * 4 + 3] = r
        }
        val heldBodies = placed.mapNotNull { ui.heldBody(it.id) }.toSet()
        val focus = focused()
        return Scene(
            view3,
            layer.windows.map { v ->
                val on = v === focus; val grip = ui.gripped(v.window)
                QuadDraw(v.window.pose, v.window.w, v.window.h, if (grip) GRIP else if (on && layer.childCount > 1) FOCUS else PLAIN)
            },
            objects.draws(heldBodies) { ui.scales[it.id] ?: 1f },
            ui.buttons.map { b ->
                val depth = b.travel * (1 - b.press * .85f) + .004f
                ButtonDraw(Mat4.mul(b.pose.matrix(), Mat4.trs(Vec3(0f, 0f, depth / 2 - .002f), Quat.IDENTITY, Vec3(b.halfW * 2, b.halfH * 2, depth))), b.press, KNOB)
            },
            handDraws(),
            ui.markers.toList(), tips, light, focus?.window?.pose?.pos ?: camera.apply(Vec3(0f, 0f, -.55f)), glow,
            if (flat || physics.bodies.isEmpty() && env() == null) null else floorY, 0f,
            if (lastFrame?.mirrored != false) prefs.realFront else prefs.realRear,
            plan.tier, plan.renderScale, if (lite) .85f else 1f,
            env(now),
        )
    }

    internal fun skinOf(id: Int) = skins[id]
    internal fun handDraws(keep: (SpaceHand) -> Boolean = { true }) = placed.filter(keep).map { h -> HandDraw(h.side == Side.LEFT, HandSkeleton.matrices(h.points, h.side), h.toImage, skins[h.id] ?: LightEstimator.DEFAULT_SKIN) }

    /** Xona haqiqiy xonangiz yorug'ligiga qarab yorishadi yoki qorayadi. */
    internal fun tint() = (.72f + light.brightness * .55f).let { k -> Vec3(k, k, k) }
    private fun env(now: Long = 0): EnvDraw? = if (flat || mode == SpaceMode.WORLD || prefs.env < 0) null else
        EnvDraw(prefs.env, floorY, true, tint(), envScale(), plan.tier >= Tier.ADVANCED, now / 1000f % 600f)
    internal fun envScale() = when (plan.tier) { Tier.LITE -> .34f; Tier.STANDARD -> .45f; Tier.ADVANCED -> .6f; Tier.ULTRA -> .8f }

    /** Oynadan qo'lga tushadigan nur: sahifaning o'rtacha rangi. */
    private val tiny = Bitmap.createBitmap(6, 8, Bitmap.Config.ARGB_8888)
    private fun sampleGlow(now: Long) {
        if (plan.tier < Tier.STANDARD || now - glowAt < 900 || placed.isEmpty()) return
        val w = focused() ?: return
        val r = Rect(); if (!getGlobalVisibleRect(r)) return
        val a = view3.project(w.window.pose.apply(Vec3(-w.window.w * .4f, w.window.h * .35f, 0f))) ?: return
        val b = view3.project(w.window.pose.apply(Vec3(w.window.w * .4f, -w.window.h * .4f, 0f))) ?: return
        val box = Rect(min(a.x, b.x).toInt() + r.left, min(a.y, b.y).toInt() + r.top, max(a.x, b.x).toInt() + r.left, max(a.y, b.y).toInt() + r.top)
        if (!box.intersect(r) || box.width() < 8 || box.height() < 8) return
        glowAt = now
        runCatching {
            PixelCopy.request(act.window, box, tiny, { ok ->
                if (ok == PixelCopy.SUCCESS) {
                    var s = ZERO
                    for (y in 0 until 8) for (x in 0 until 6) { val c = tiny.getPixel(x, y); s += Vec3((c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f) }
                    glow = lerp(glow, s * (1f / 48) * .32f, .5f)
                }
            }, main)
        }
    }

    private fun perf(ns: Long, began: Long, now: Long) {
        // Tizim so'ralgan chastotani bermasa (quvvat tejash), bu telefon sekinligi hisoblanmaydi.
        @Suppress("DEPRECATION") val goal = min(plan.targetFps.toFloat(), act.windowManager.defaultDisplay.refreshRate + 1)
        stats.frame(ns, max((System.nanoTime() - began) / 1e6f, stage.gpuMs), goal)
        if (now - lastPlan < 500) return
        val dt = (now - lastPlan).coerceAtMost(1000) / 1000f
        lastPlan = now
        val pm = act.getSystemService(PowerManager::class.java); val bm = act.getSystemService(BatteryManager::class.java)
        val heat = if (Build.VERSION.SDK_INT >= 29) pm.currentThermalStatus else 0
        val m = ActivityManager.MemoryInfo().also(act.getSystemService(ActivityManager::class.java)::getMemoryInfo)
        val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).let { if (it in 1..100) it else 100 }
        val inference = lastFrame?.takeIf { cameraOn }?.inferenceMs?.toFloat() ?: 0f
        governor?.let { g -> if (now - startedAt > 3500) apply(g.update(PerfSample(stats.fps, stats.frameMs, goal, inference, heat, battery, bm.isCharging, ((m.availMem - m.threshold) / 1048576).toInt()), dt)) }
        val cpu = Process.getElapsedCpuTime(); val wall = SystemClock.elapsedRealtime()
        if (cpuAt != 0L) cpuLoad = ((cpu - cpuMs) * 100 / max(1, wall - cpuAt) / Runtime.getRuntime().availableProcessors()).toInt()
        cpuAt = wall; cpuMs = cpu
        status.text = statusText()
        if (prefs.monitor) monitor.text = monitorText(heat, battery)
    }

    internal fun statusText(): String {
        cameraNote?.let { return it }
        if (!cameraOn) return if (flat) "Kamera ochilmoqda…" else "Kamera o‘chiq"
        if (flat) return (if (placed.isEmpty()) "Qo‘l ko‘rinmayapti" else "Qo‘l boshqaruvi yoniq") + ". O‘chirish"
        if (mode == SpaceMode.WORLD && ar?.tracking == false) return "Telefonni sekin aylantirib, xonani ko‘rsating"
        return when (placed.size) { 0 -> "Kamera yoniq, qo‘l yo‘q"; 1 -> "1 ta qo‘l"; else -> "${placed.size} ta qo‘l" }
    }

    internal fun monitorText(heat: Int, battery: Int): String {
        val f = lastFrame
        val depth = placed.joinToString(", ") { "${if (it.side == Side.LEFT) "chap" else "o‘ng"} ${(it.distance * 100).toInt()} sm ${if (it.source == DepthSource.ARCORE) "(ARCore)" else "(taxminiy)"}" }
        return "${stats.fps.toInt()}/${plan.targetFps} FPS, kadr ${stats.frameMs.toInt()} ms, GPU ${stage.gpuMs.toInt()} ms, tushgan ${stats.dropped}\n" +
            "${plan.tier.title}, tasvir ${(plan.renderScale * 100).toInt()}%, CPU $cpuLoad%, batareya $battery%, ${HEAT.getOrElse(heat) { "juda qizigan" }}\n" +
            (if (cameraOn && f != null) "AI ${f.inferenceMs} ms (${if (f.gpu) "GPU" else "CPU"}), kechikish ${f.latencyMs} ms, kamera ${f.fps} FPS" else "Kamera o‘chiq") +
            (if (depth.isEmpty()) "" else "\nMasofa: $depth")
    }

    // ---------- Hodisalar ----------

    private var pressedAt = 0L
    private fun onSpace(e: SpaceEvent) {
        when (e) {
            is SpaceEvent.Touch -> {
                val a = when (e.phase) { SpaceEvent.Phase.DOWN -> MotionEvent.ACTION_DOWN; SpaceEvent.Phase.MOVE -> MotionEvent.ACTION_MOVE; SpaceEvent.Phase.UP -> MotionEvent.ACTION_UP; else -> MotionEvent.ACTION_CANCEL }
                if (a == MotionEvent.ACTION_UP) { typingSoon(); assist.stale() }
                if (a == MotionEvent.ACTION_DOWN) { layer.windows.firstOrNull { it.window.id == e.window }?.let { if (it.tab !== host.activity.currentTab) host.focus(it.tab) }; buzz() }
                val at = SystemClock.uptimeMillis()
                if (a == MotionEvent.ACTION_DOWN) pressedAt = at
                // Qisqa bosishda sayt tugmani "bosilgan" deb sezishi uchun barmoq biroz keyin ko'tariladi.
                if (a == MotionEvent.ACTION_UP && at - pressedAt < 30) main.postDelayed({ layer.touch(e.window, a, e.x, e.y) }, 40) else layer.touch(e.window, a, e.x, e.y)
            }
            is SpaceEvent.LongPress -> layer.windows.firstOrNull { it.window.id == e.window }?.let { v ->
                buzz()
                val web = v.tab.web ?: return@let
                val top = act.dp(WindowView.TITLE_DP) / v.height.toFloat()
                if (e.y > top && v.body.getChildAt(0) === web) Media.inspect(web, e.x, (e.y - top) / (1 - top)) { f -> if (f.isNotEmpty()) findsSheet(v.tab, f) }
            }
            is SpaceEvent.TwoTouch -> layer.twoTouch(e)
            is SpaceEvent.Look -> look(e.yaw, -e.pitch)
            is SpaceEvent.Button -> { buzz(); buttonError = e.error }
            is SpaceEvent.Grabbed -> {
                buzz()
                e.body?.let { id -> physics.bodies.firstOrNull { it.id == id }?.let { b -> objects.thing(b)?.inspecting = false; held = b to b.pose; heldMove = 0f; heldTurn = 0f; heldScale = 1f; releasedOnce = false } }
            }
            is SpaceEvent.Released -> { if (e.body != null) releasedOnce = true; layer.windows.firstOrNull { it.window.id == e.window }?.let(::settle) }
            is SpaceEvent.Resized -> layer.requestLayout()
        }
    }

    private fun trackHeld() {
        val (b, start) = held ?: return
        if (b !in physics.bodies && physics.bodies.isEmpty()) { held = null; return }
        if (b.held) { heldMove = max(heldMove, (b.pose.pos - start.pos).length()); heldTurn = max(heldTurn, (b.pose.rot * start.rot.inverse()).angle()) }
        heldScale = max(heldScale, ui.scales[b.id] ?: 1f)
    }

    private fun studioTick(now: Long) {
        val s = studio ?: return
        s.update(StudioRun.Frame(placed, states, now, stats.fps, handLatency, stats.dropped, plan.tier.shadowSize > 0, focused()?.window ?: ui.windows.firstOrNull(), view3,
            buttonError, heldMove, heldTurn, heldScale, releasedOnce))
    }

    private fun buzz() = performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

    private fun onGesture(e: GestureEvent) {
        if (calibrating != null || studio != null || sheet.visibility == VISIBLE || keyboard.visibility == VISIBLE || ink.active) return
        if (flat && !prefs.gestures2d) return
        val key = e.custom?.let { "c:$it" } ?: e.gesture?.name ?: return
        val h = placed.firstOrNull { it.id == e.handId } ?: return
        // Ikki qo'l bilan ishlanayotganda ochiq kaft va siltash — shunchaki tayyor turish.
        if (placed.size > 1 && (e.gesture == Gesture.OPEN_PALM || e.gesture == Gesture.FIST)) return
        if (e.gesture == Gesture.PINCH || e.gesture == Gesture.TAP || e.gesture == Gesture.LONG_PRESS) return
        if (e.gesture == Gesture.DOUBLE_PINCH && (snaps[h.id] != null || cursors[h.id]?.let { overUi(it[0], it[1]) } == true)) return
        if (e.gesture == Gesture.DOUBLE_PINCH && (flat || ui.target(view3.project(h.pinchPoint)?.x ?: -1f, view3.project(h.pinchPoint)?.y ?: -1f, view3) != null)) return
        if (e.gesture == Gesture.FIST && ui.windows.any { w -> val q = w.pose.inverse().apply(h.palm.pos); kotlin.math.abs(q.x) < w.w / 2 && kotlin.math.abs(q.y) < w.h / 2 }) return
        val c = prefs.command(key)
        if (c == Command.MENU) { openPalmMenu(h); return }
        run(c, c.title, true)
    }

    /** Buyruq: fazoga tegishlisi shu yerda, sahifaga tegishlisi brauzerda bajariladi. */
    internal fun run(c: Command, title: String, learn: Boolean) {
        when (c) {
            Command.NONE -> return
            Command.ARRANGE -> { arrange(); return }
            Command.UNDO -> { if (!ui.undo()) host.say("Bekor qiladigan harakat yo‘q"); return }
            Command.MENU -> { placed.firstOrNull()?.let(::openPalmMenu) ?: if (!flat) moreSheet() else Unit; return }
            Command.KEYBOARD -> { if (keyboard.visibility == VISIBLE) keyboard.close() else keyboard.open(); return }
            Command.VOICE -> { listen(); return }
            Command.READ -> { readPage(); return }
            Command.GAMES -> { if (flat) host.command(Command.GAMES) else gamesSheet(); return }
            Command.SHOT -> { photo(); return }
            Command.LAYOUT -> { if (!flat) arrange(layout = Layout.entries[(prefs.layout.ordinal + 1) % Layout.entries.size]); return }
            else -> Unit
        }
        val back = host.command(c)
        buzz()
        if (back != null) offerUndo(title, learn, back) else if (learn) gestures.feedback(false)
    }

    /** Buyruqdan keyin to'rt soniya bekor qilish mumkin; bekor qilinsa sezgirlik kamayadi. */
    internal fun offerUndo(title: String, learn: Boolean = false, action: () -> Unit) {
        main.removeCallbacks(hideUndo)
        undo = { action(); if (learn) gestures.feedback(true) }
        learning = learn
        undoChip.text = "$title. Bekor qilish"
        undoChip.visibility = VISIBLE
        main.postDelayed(hideUndo, 4000)
    }
    private var learning = false
    private val hideUndo = Runnable { if (undo != null && learning) gestures.feedback(false); undo = null; undoChip.visibility = GONE }

    // ---------- Ekran tugmalari, dialoglar va butun ilovani qo'l bilan bosish ----------

    private class UiTouch(var x: Float, var y: Float, val down: Long, val root: View) { var sent = false; var keys = false }
    private val uiHands = HashMap<Int, UiTouch>()
    private val here = IntArray(2); private val there = IntArray(2)

    private fun onKeyboard(x: Float, y: Float) = keyboard.isShown && host.topWindow() === act.window && x >= keyboard.left && x <= keyboard.right && y >= keyboard.top + chrome.translationY - act.dp(10)

    /** Nuqta ekran tugmalari ustidami: panel, menyu, dialog, yuqori qator; 2D rejimda — butun ilova. */
    private fun overUi(x: Float, y: Float): Boolean {
        if (flat || host.topWindow() !== act.window) return true
        if (y < 0 || x < 0 || x > width || y > height) return true
        return listOf(dock, sheet, undoChip, palmMenu, keyboard, status, gameView?.bar, gameView?.panel).any { v -> v != null && v.isShown && x >= v.left + v.translationX && x <= v.right + v.translationX && y >= v.top + v.translationY + chrome.translationY && y <= v.bottom + v.translationY + chrome.translationY }
    }

    private fun emit(a: Int, t: UiTouch) {
        getLocationOnScreen(here); t.root.getLocationOnScreen(there)
        val e = MotionEvent.obtain(t.down, SystemClock.uptimeMillis(), a, t.x + here[0] - there[0], t.y + here[1] - there[1], 0)
        e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        runCatching { t.root.dispatchTouchEvent(e) }; e.recycle()
    }
    private fun root() = host.topWindow().decorView

    /** To'liq qisqa bosish: bir vaqtda boshqa qo'l surayotgan bo'lsa ham o'z tugmasiga tushadi. */
    private fun tapUi(x: Float, y: Float) {
        val t = UiTouch(x, y, SystemClock.uptimeMillis(), root())
        emit(MotionEvent.ACTION_DOWN, t); main.postDelayed({ emit(MotionEvent.ACTION_UP, t); if (flat) typingSoon(); assist.stale() }, 35)
    }

    /** Havoda bosish ekran tugmasi ustida bo'lsa, u bosiladi. */
    private fun chromeClick(c: AirPointer.Click): Boolean {
        if (onKeyboard(c.x, c.y)) { if (!c.byDwell) return true; keyboard.tap(c.x - keyboard.left, c.y - keyboard.top - chrome.translationY); rings[c.hand]?.flash(); return true }
        val s = snaps[c.hand]?.takeIf { it.ui }
        if (s == null && !overUi(c.x, c.y)) return false
        tapUi(s?.x ?: c.x, s?.y ?: c.y)
        rings[c.hand]?.flash(); buzz()
        return true
    }

    /**
     * Panel ustidagi qo'l fazodagi oynalarga tegmaydi. Har qo'l o'zi bosadi: siljimagan chimchilash — to'liq bosish,
     * siljigani — surish. Qolgan qo'llar holatini qaytaradi.
     */
    private val dwells = HashMap<Int, FloatArray>()
    private fun chromeTouch(st: Map<Int, HandState>, now: Long): Map<Int, HandState> {
        val out = HashMap(st)
        for ((id, t) in uiHands.toMap()) if (id !in st) { if (t.keys) keyboard.leave(id) else if (t.sent) emit(MotionEvent.ACTION_CANCEL, t); uiHands.remove(id) }
        for (p in air.presses) {
            val c = cursors[p.hand] ?: continue; val s = snaps[p.hand]
            if (p.hand in ui.busyHands || gameView?.busy(p.hand) == true) continue
            val keys = onKeyboard(p.x, p.y)
            if (!keys && s?.ui != true && !overUi(p.x, p.y)) continue
            uiHands[p.hand] = UiTouch(c[0], c[1], now, root()).also { it.keys = keys }
            if (keys) keyboard.press(p.hand, now) else buzz()
        }
        for (c in air.cursors) {
            val t = uiHands[c.hand]; val at = cursors[c.hand] ?: continue
            if (onKeyboard(c.x, c.y) && (t == null || t.keys)) keyboard.point(c.hand, c.x - keyboard.left, c.y - keyboard.top - chrome.translationY, now) else if (t?.keys != true) keyboard.leave(c.hand)
            if (t != null) {
                if (!t.keys && c.down && (c.dragging || t.sent || c.heldMs > 450) && (t.sent || uiHands.values.none { it !== t && it.sent })) {
                    if (!t.sent) { t.sent = true; emit(MotionEvent.ACTION_DOWN, t) }
                    if (c.dragging) { t.x = at[0]; t.y = at[1]; emit(MotionEvent.ACTION_MOVE, t) }
                }
            }
            if (t != null || onKeyboard(c.x, c.y) || snaps[c.hand]?.ui == true || c.hand !in ui.busyHands && gameView?.busy(c.hand) != true && overUi(c.x, c.y)) st[c.hand]?.let { out[c.hand] = it.copy(pinching = false, fist = false, pointing = false, openPalm = true) }
        }
        // Qarab turib bosish (sozlamada yoqiladi): qo'l menyu yoki panel tugmasi ustida 1 soniya qimirlamasa — bosiladi.
        if (prefs.dwellClick) for (c in air.cursors) {
            val at = cursors[c.hand] ?: continue; val ring = rings[c.hand]
            val ok = !c.down && uiHands[c.hand] == null && !onKeyboard(c.x, c.y) && overUi(c.x, c.y)
            val d = dwells[c.hand]
            if (!ok) { dwells.remove(c.hand); ring?.dwell = 0f; continue }
            if (d == null || kotlin.math.hypot(at[0] - d[0], at[1] - d[1]) > act.dp(16)) { dwells[c.hand] = floatArrayOf(at[0], at[1], now.toFloat()); ring?.dwell = 0f; continue }
            val k = ((now - d[2]) / 1000f).coerceIn(0f, 1f); ring?.dwell = k
            if (k >= 1f) { tapUi(at[0], at[1]); ring?.flash(); ring?.dwell = 0f; dwells[c.hand] = floatArrayOf(at[0], at[1], now + 900f) }
        }
        for (r in air.releases) uiHands.remove(r.hand)?.let { t ->
            if (t.keys) keyboard.release(r.hand)
            else if (t.sent) { emit(MotionEvent.ACTION_UP, t); assist.stale(); if (flat) typingSoon() }
            else if (r.tap) { tapUi(t.x, t.y); rings[r.hand]?.flash() }
        }
        return out
    }

    /** Ko'rsatkich halqasi eng ustki oynada chiziladi, shuning uchun dialog ustida ham ko'rinadi. */
    private fun rings(now: Long) {
        val show = air.cursors.filter { c -> (gameView?.game?.showRing != false || snaps[c.hand] != null || overUi(c.x, c.y)) && calibrating == null }
        val ids = show.map { it.hand }.toSet()
        for (id in rings.keys - ids) rings.remove(id)?.detach()
        if (show.isEmpty()) return
        val r = root(); getLocationOnScreen(here); r.getLocationOnScreen(there); val dx = (here[0] - there[0]).toFloat(); val dy = (here[1] - there[1]).toFloat()
        for (c in show) {
            val at = cursors[c.hand] ?: continue
            rings.getOrPut(c.hand) { HandRing(act.dp(14).toFloat()) }.move(r, at[0] + dx, at[1] + dy, max(c.dip, c.progress), c.down, now, snaps[c.hand]?.quad?.let { q -> FloatArray(8) { q[it] + if (it % 2 == 0) dx else dy } })
        }
    }
    private fun clearRings() { rings.values.forEach { it.detach() }; rings.clear() }

    // ---------- Boshqaruv paneli ----------

    private fun buildChrome() {
        status.apply {
            background = rounded(0xCC0E1116.toInt(), act.dp(14)); setPadding(act.dp(12), act.dp(6), act.dp(12), act.dp(6))
            setOnClickListener { prefs.monitor = !prefs.monitor; applySettings() }
        }
        monitor.apply { background = rounded(0xCC0E1116.toInt(), act.dp(10)); setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6)) }
        undoChip.apply {
            background = act.ripple(rounded(Palette.raised, act.dp(20)), 20); gravity = Gravity.CENTER; minimumHeight = act.dp(44)
            setPadding(act.dp(18), 0, act.dp(18), 0); setTextColor(Palette.amber); visibility = GONE
            setOnClickListener { undo?.invoke(); undo = null; main.removeCallbacks(hideUndo); visibility = GONE }
        }
        palmMenu.apply { orientation = LinearLayout.VERTICAL; background = rounded(0xF01A2029.toInt(), act.dp(22)); setPadding(act.dp(6), act.dp(6), act.dp(6), act.dp(6)); visibility = GONE; isClickable = true }
        dock.apply { background = rounded(0xE61A2029.toInt(), act.dp(20)); setPadding(act.dp(4), act.dp(4), act.dp(4), act.dp(4)); isClickable = true }
        sheet.apply { orientation = LinearLayout.VERTICAL; background = rounded(0xF21A2029.toInt(), act.dp(20)); visibility = GONE; isClickable = true }
        chrome.addView(status, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.dp(8) })
        chrome.addView(monitor, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.dp(44) })
        chrome.addView(undoChip, LayoutParams(WRAP, act.dp(44), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = act.dp(88) })
        chrome.addView(dock, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(act.dp(8), 0, act.dp(8), act.dp(8)) })
        chrome.addView(sheet, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(act.dp(8), 0, act.dp(8), act.dp(84)) })
        chrome.addView(keyboard, LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        chrome.addView(palmMenu, LayoutParams(WRAP, WRAP))
        if (flat) { dock.visibility = GONE; status.setOnClickListener { host.leave() } }
        refreshDock()
    }

    internal fun dockButton(icon: Int, text: String, on: Boolean = false, tint: Int? = null, click: () -> Unit) = TextView(context).apply {
        this.text = text; textSize = 11f; gravity = Gravity.CENTER; maxLines = 1
        val c = tint ?: if (on) Palette.amber else Palette.text
        setTextColor(c)
        val d = context.getDrawable(icon)!!.mutate().apply { setTint(c); setBounds(0, 0, act.dp(24), act.dp(24)) }
        setCompoundDrawables(null, d, null, null); compoundDrawablePadding = act.dp(3)
        background = act.ripple(null, 14); setPadding(0, act.dp(8), 0, act.dp(6))
        setOnClickListener { click() }
    }

    internal fun refreshDock() {
        dock.removeAllViews()
        fun add(v: View) = dock.addView(v, LinearLayout.LayoutParams(0, act.dp(60), 1f))
        add(dockButton(R.drawable.ic_flat, "2D") { host.leave() })
        add(dockButton(R.drawable.ic_space, when (mode) { SpaceMode.SCREEN -> "Ekran"; SpaceMode.WORLD -> "Xona"; SpaceMode.FREE -> "Erkin" }) { modeSheet() })
        add(dockButton(R.drawable.ic_hand, if (cameraOn) "O‘chirish" else "Qo‘l", tint = if (cameraOn) Palette.red else null) { if (cameraOn) stopHands() else cameraStart() })
        add(dockButton(R.drawable.ic_plus, "Oyna") { host.focus(host.openTab(null)) })
        add(dockButton(R.drawable.ic_grid, "Joylash") { layoutSheet() })
        add(dockButton(R.drawable.ic_game, "O‘yinlar") { gamesSheet() })
        add(dockButton(R.drawable.ic_menu, "Yana") { moreSheet() })
        status.text = statusText()
    }

    private fun stopHands() { if (mode == SpaceMode.WORLD) setMode(SpaceMode.SCREEN); cameraStop() }


    /** Orqaga: avval ochiq panel yopiladi. */
    fun back(): Boolean { if (keyboard.visibility == VISIBLE) { keyboard.close(); return true }; if (palmMenu.visibility == VISIBLE) { palmMenu.visibility = GONE; return true }; if (gameView != null && sheet.visibility != VISIBLE) { leaveGame(); return true }; if (ink.active) { ink.active = false; return true }; if (sheet.visibility == VISIBLE) { closeSheet(); return true }; return false }

    fun loadModel(name: String, data: ByteArray) {
        host.say("3D model tayyorlanmoqda…")
        val size = plan.tier.textureSize
        loader.execute {
            val r = runCatching { objects.decode(data, size) }
            main.post { r.onSuccess { objects.add(name, it, view3); host.say("Model ko‘z oldingizda") }.onFailure { host.say("Model ochilmadi: ${it.message ?: "fayl buzilgan"}") } }
        }
    }

    /** Telefon yonboshlaganda: paneller ixcham, kamera kadri va ko'rinish moslashadi. */
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        val side = w > h
        fun at(v: View, f: LayoutParams.() -> Unit) { v.layoutParams = (v.layoutParams as LayoutParams).apply(f) }
        post {
            at(dock) { width = if (side) act.dp(430) else MATCH; gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL }
            at(sheet) { width = if (side) act.dp(400) else MATCH; gravity = if (side) Gravity.BOTTOM or Gravity.END else Gravity.BOTTOM; bottomMargin = act.dp(if (side) 8 else 84) }
            if (!flat) host.fullScreen(side || gameView != null)
            gameView?.turned(side)
        }
        if (ow > 0 && (ow > oh) != side) {
            @Suppress("DEPRECATION") engine.rotated(act.windowManager.defaultDisplay.rotation)
            predictor.clear(); space.reset(); air.reset(); applySettings()
        }
    }

    // O'rgatish mashqlari uchun o'lchovlar.
    internal fun tutorTap() = buttonError != null
    internal fun heldFar() = heldMove
    internal fun heldTurned() = heldTurn
    internal fun heldGrown() = heldScale
    internal fun heldNow() = held?.first?.held == true
    internal fun resetHeld() { held = null; heldMove = 0f; heldTurn = 0f; heldScale = 1f; releasedOnce = false }
    internal fun buzzOk() { buzz(); sounds.play(uz.m1.core.games.Sound.WIN, 0f, .4f) }

    internal fun handVelocity(id: Int) = predictor.velocity(id)

    // ---------- O'yin ----------

    /** Katalogdagi o'yin: tanlangan bosqich va daraja bilan. */
    internal fun openStage(d: uz.m1.core.games.GameDef, stage: Int) { leaveGame(); log.opened(d.id); openGame { d.start(stage, System.nanoTime(), prefs.hard) } }
    private fun openStage(g: uz.m1.core.games.StageGame) { if (gameView != null) closeGame(); log.opened(g.def.id); openGame { g } }
    /** O'yindan chiqish; tarmoq o'yinida xonadan ham chiqiladi, aks holda boshqalar kutib qoladi. */
    internal fun leaveGame() { val g = gameView ?: return; val online = g.online; closeGame(); if (online) net.session.leave() }
    internal fun openGame(make: () -> uz.m1.core.games.Game) {
        closeSheet(); palmMenu.visibility = GONE; keyboard.close()
        val made = make()
        // AR o'yin modellari hali pishmagan bo'lsa: ekranni qotirmasdan fonda tayyorlab, keyin ochamiz.
        val read = uz.m1.core.games.ArStrike.loader!!
        val prepare: (() -> Unit)? = when (made) {
            is uz.m1.core.games.ArStrike -> if (uz.m1.core.games.Army.strike.lib == null) ({ uz.m1.core.games.Army.strike.load(read); Unit }) else null
            is uz.m1.core.games.ArFootball -> if (uz.m1.core.games.Army.ball.lib == null) ({ uz.m1.core.games.Army.ball.load(read); Unit }) else null
            is uz.m1.core.games.CityDrive -> if (uz.m1.core.games.Garage.lib == null) ({ uz.m1.core.games.Garage.load(read); Unit }) else null
            else -> null
        }
        if (prepare != null) {
            host.say("3D modellar tayyorlanmoqda…")
            Thread({ runCatching { prepare() }; post { if (gameView == null) openGame { made } } }, "M1-Models").start(); return
        }
        (made as? uz.m1.core.games.ArStrike)?.myCode = prefs.tagCode
        // Haqiqiy dunyoga qotirilgan o'yin (Konter AR) xona rejimida, orqa kamera va ARCore bilan o'ynaladi.
        if (made.worldLocked) { if (mode != SpaceMode.WORLD) setMode(SpaceMode.WORLD) } else if (mode == SpaceMode.WORLD) setMode(SpaceMode.SCREEN)
        val g = GameView(this, made); gameView = g; easyHands(); engine.expectTwo = true; assist.forget()
        layer.visibility = INVISIBLE; ink.visibility = INVISIBLE; dock.visibility = GONE; undoChip.visibility = GONE
        chrome.addView(g, 0, LayoutParams(MATCH, MATCH)); g.turned(width > height)
        predictor.clear(); air.reset(); host.fullScreen(true)
        if (!cameraOn && prefs.cameraExplained) cameraStart()
    }
    internal fun closeGame() {
        val g = gameView ?: return
        gameView = null; g.finish(); chrome.removeView(g); easyHands(); engine.expectTwo = false; assist.forget()
        layer.visibility = VISIBLE; ink.visibility = VISIBLE; dock.visibility = VISIBLE
        predictor.clear(); sounds.engine(null); host.fullScreen(width > height)
    }

    // ---------- Ovoz ----------

    private var speech: android.speech.SpeechRecognizer? = null
    private var reader: android.speech.tts.TextToSpeech? = null

    /** Ovozli yozish: yozish maydoni tanlangan bo'lsa matn, bo'lmasa qidiruv. */
    internal fun listen() = host.withMicrophone {
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(act)) { host.say("Telefonda ovoz tanish xizmati yo‘q"); return@withMicrophone }
        val r = speech ?: android.speech.SpeechRecognizer.createSpeechRecognizer(act).also { speech = it }
        r.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(p: android.os.Bundle?) = host.say("Gapiring…")
            override fun onResults(b: android.os.Bundle) {
                val t = b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                val w = act.currentTab.web
                if (act.currentFocus is android.widget.EditText) { act.typeText(t); return }
                if (w == null || act.currentTab.home) { host.load(AddressInput.toUrl(t) ?: return); return }
                Media.editing(w) { on -> if (on) act.typeText(t) else AddressInput.toUrl(t)?.let(host::load) }
            }
            override fun onError(e: Int) = host.say(if (e == android.speech.SpeechRecognizer.ERROR_NO_MATCH || e == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT) "Eshitilmadi, qaytadan urining" else "Ovoz tanish ishlamadi")
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(v: Float) = Unit
            override fun onBufferReceived(b: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(b: android.os.Bundle?) = Unit
            override fun onEvent(t: Int, b: android.os.Bundle?) = Unit
        })
        val lang = keyboard.speechTag
        r.startListening(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang))
    }

    /** Sahifani ovoz chiqarib o'qiydi; qayta chaqirilsa to'xtaydi. */
    internal fun readPage() {
        reader?.let { if (it.isSpeaking) { it.stop(); return } }
        val w = act.currentTab.web ?: run { host.say("Avval sayt oching"); return }
        Media.text(w) { lang, text ->
            if (text.isBlank()) { host.say("O‘qiladigan matn topilmadi"); return@text }
            var t: android.speech.tts.TextToSpeech? = null
            val go = {
                val v = t!!; val want = java.util.Locale.forLanguageTag(lang.ifBlank { "uz" })
                if (v.isLanguageAvailable(want) < 0) host.say("“$lang” tili uchun ovoz yo‘q, standart ovozda o‘qiladi") else v.language = want
                text.chunked(3500).forEachIndexed { i, part -> v.speak(part, if (i == 0) android.speech.tts.TextToSpeech.QUEUE_FLUSH else android.speech.tts.TextToSpeech.QUEUE_ADD, null, "m$i") }
            }
            val old = reader
            if (old != null) { t = old; go() } else { t = android.speech.tts.TextToSpeech(act) { ok -> main.post { if (ok == android.speech.tts.TextToSpeech.SUCCESS) go() else host.say("O‘qish xizmati ishlamadi") } }; reader = t }
        }
    }

    /** Sahna surati: oynalar, qo'l va muhit birga, galereyaga. */
    internal fun photo() {
        val b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888); getLocationInWindow(here)
        chrome.visibility = INVISIBLE
        main.postDelayed({
            PixelCopy.request(act.window, Rect(here[0], here[1], here[0] + width, here[1] + height), b, { ok ->
                chrome.visibility = VISIBLE
                if (ok != PixelCopy.SUCCESS) host.say("Surat olinmadi") else loader.execute { val saved = runCatching { Media.save(act, b) }.getOrDefault(false); main.post { host.say(if (saved) "Surat galereyaga saqlandi" else "Surat saqlanmadi") } }
            }, main)
        }, 90)
    }

    // ---------- Kaft menyusi ----------

    internal fun openPalmMenu(h: SpaceHand) {
        if (palmMenu.visibility == VISIBLE) { palmMenu.visibility = GONE; return }
        palmMenu.removeAllViews()
        val items = if (flat) listOf(Triple(R.drawable.ic_back, "Orqaga", Command.BACK), Triple(R.drawable.ic_home, "Bosh", Command.HOME), Triple(R.drawable.ic_space, "3D", Command.SWITCH), Triple(R.drawable.ic_keyboard, "Yozish", Command.KEYBOARD), Triple(R.drawable.ic_mic, "Ovoz", Command.VOICE), Triple(R.drawable.ic_plus, "Yangi", Command.NEW_TAB))
        else listOf(Triple(R.drawable.ic_back, "Orqaga", Command.BACK), Triple(R.drawable.ic_home, "Bosh", Command.HOME), Triple(R.drawable.ic_grid, "Joylash", Command.LAYOUT), Triple(R.drawable.ic_keyboard, "Yozish", Command.KEYBOARD), Triple(R.drawable.ic_mic, "Ovoz", Command.VOICE), Triple(R.drawable.ic_plus, "Yangi", Command.NEW_TAB), Triple(R.drawable.ic_sound_down, "Past", Command.VOLUME_DOWN), Triple(R.drawable.ic_sound, "Baland", Command.VOLUME_UP), Triple(R.drawable.ic_game, "O‘yin", Command.GAMES))
        for (row in items.chunked(3)) palmMenu.addView(LinearLayout(context).apply { for ((i, t, c) in row) addView(dockButton(i, t) { if (c != Command.VOLUME_DOWN && c != Command.VOLUME_UP) palmMenu.visibility = GONE; run(c, t, false) }, LinearLayout.LayoutParams(act.dp(74), act.dp(64))) })
        val p = view3.project(h.palm.pos); val w = act.dp(234); val hh = act.dp(64 * ((items.size + 2) / 3) + 12)
        palmMenu.translationX = ((p?.x ?: width / 2f) - w / 2).coerceIn(0f, max(0, width - w).toFloat()); palmMenu.translationY = ((p?.y ?: height / 2f) - hh - act.dp(40)).coerceIn(0f, max(0, height - hh).toFloat())
        palmMenu.visibility = VISIBLE; buzz()
        main.removeCallbacks(hideMenu); main.postDelayed(hideMenu, 7000)
    }
    private val hideMenu = Runnable { palmMenu.visibility = GONE }

    internal companion object {
        const val FOV = .87f
        const val FLOOR = .165f
        val PLAIN = floatArrayOf(0f, 0f, 0f, 0f)
        val FOCUS = floatArrayOf(.44f, .72f, 1f, .8f)
        val GRIP = floatArrayOf(1f, .71f, .33f, 1f)
        val KNOB = floatArrayOf(.86f, .33f, .07f, 1f)
        val HEAT = listOf("salqin", "iliq", "issiq", "qizigan", "juda qizigan")
    }
}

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
}

/** Fazoviy rejim ekrani: oynalar, qo'llar, 3D jismlar va boshqaruv paneli. */
@SuppressLint("ViewConstructor")
class SpaceScreen(internal val host: SpaceHost, internal val prefs: Prefs) : FrameLayout(host.activity), Choreographer.FrameCallback {
    internal val act = host.activity
    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()

    internal val physics = Physics()
    internal val ui = Interaction(physics)
    internal val space = HandSpace()
    private val predictor = HandPredictor()
    internal val gestures = GestureEngine()
    private val estimator = LightEstimator()
    private val skins = HashMap<Int, SkinEstimate>()

    private val rear = PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; visibility = GONE }
    private val arBack = TextureView(context).apply { visibility = GONE }
    internal val layer = SpatialLayer(context, ui)
    private val front = TextureView(context).apply { isOpaque = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    internal val chrome = FrameLayout(context)
    internal val dock = LinearLayout(context)
    private val status = context.label("", 13f)
    private val monitor = context.label("", 12f, Palette.muted)
    private val undoChip = context.label("", 14f)
    internal val sheet = LinearLayout(context)
    private val cursor = View(context)

    internal val stage = GlStage(front, arBack, { name, a, b -> main.post { deviceReady(name, a, b) } }, { m -> main.post { host.say(m) } })
    internal val objects = Objects(physics, stage)
    internal var governor: PerfGovernor? = null
    internal var plan = PerfPlan(Tier.LITE, .6f, 60, 20, "")
    private val stats = RenderStats()
    internal val engine = HandEngine(act, prefs, ::onHands, ::cameraFailed) { s -> cameraNote = s }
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
    internal var onTick: (() -> Unit)? = null
    private var buttonError: Float? = null
    private var held: Pair<Body, Pose>? = null
    private var heldMove = 0f; private var heldTurn = 0f; private var heldScale = 1f; private var releasedOnce = false

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1B2430"), Color.parseColor("#0E1116"), Color.parseColor("#141B24")))
        for (v in listOf(rear, arBack, layer, front)) addView(v, LayoutParams(MATCH, MATCH))
        addView(chrome, LayoutParams(MATCH, MATCH))
        buildChrome()
        gestures.profile = prefs.calibration.profile
        gestures.templates += prefs.templates
        applySettings()
        ui.rescale = { b, k -> objects.rescale(b, k) }
        layer.onLook = { dx, dy -> if (mode == SpaceMode.FREE) { yaw += dx * .0032f; pitch = (pitch + dy * .0032f).coerceIn(-1.1f, 1.1f) } }
        layer.onZoom = { k -> if (mode == SpaceMode.FREE) zoom = (zoom + (k - 1) * .35f).coerceIn(-.6f, .35f) }
        layer.onTouched = { v -> if (v.tab !== act.currentTab) host.focus(v.tab) }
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
        predictor.clear(); placed = emptyList(); tracked = emptyList()
        sensors(false)
        ar?.let { a -> stage.post { a.pause() } }
        Choreographer.getInstance().removeFrameCallback(this)
        saveProfile()
    }

    fun destroy() {
        stop()
        engine.stop()
        stage.finish()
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
        apply(governor!!.plan())
        engine.concurrentSupported { dualSupported = it }
    }
    internal var gpuName = ""

    internal fun apply(p: PerfPlan) {
        val changed = p.tier != plan.tier
        if (p.targetFps != plan.targetFps || meshCell == 0f) refreshRate(p.targetFps)
        plan = p
        engine.inferenceFps = p.inferenceFps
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
        space.handScale = c.handScale; space.tilt = c.tilt; space.reach = c.reach
        space.depth.mode = prefs.distance; space.depth.custom = prefs.customDistance
        space.depth.offsetLeft = prefs.offsetLeft; space.depth.offsetRight = prefs.offsetRight
        ui.confirmTouch = prefs.confirmTouch
        physics.gravity = if (prefs.gravity) -5.5f else 0f
        physics.bodies.forEach { physics.release(it, it.velocity) }
        monitor.visibility = if (prefs.monitor) VISIBLE else GONE
        engine.applyPrefs()
    }

    // ---------- Kamera ----------

    internal fun cameraStart() = host.withCamera {
        cameraOn = true
        when {
            ar != null -> engine.start(CameraUse.EXTERNAL, null)
            mode == SpaceMode.WORLD && dual -> { engine.start(CameraUse.BOTH, null, rear); rear.visibility = VISIBLE }
            mode == SpaceMode.WORLD -> { engine.start(CameraUse.REAR, rear); rear.visibility = VISIBLE }
            else -> { rear.visibility = GONE; engine.start(if (prefs.frontCamera) CameraUse.FRONT else CameraUse.REAR, null) }
        }
        space.reset()
        keepScreenOn = true
        refreshDock()
    }

    internal fun cameraStop() {
        cameraOn = false
        engine.stop()
        rear.visibility = GONE
        predictor.clear(); placed = emptyList(); tracked = emptyList()
        keepScreenOn = false
        refreshDock()
    }

    private fun cameraFailed(message: String) { cameraStop(); if (mode == SpaceMode.WORLD) setMode(SpaceMode.SCREEN); host.say(message) }

    private fun onHands(f: HandFrame) {
        lastFrame = f
        tracked = f.hands
        handLatency += (f.latencyMs - handLatency) * .2f
        val view = f.meta.camera?.let { view3.copy(camera = it) } ?: view3
        val rearBackdrop = !f.mirrored && mode == SpaceMode.WORLD
        val now = space.place(f.hands, f.aspect, f.meta.focal, f.mirrored, view, rearBackdrop, f.capturedAt) { h ->
            val p = h.points; val c = (p[0] + p[5] + p[17]) * (1f / 3)
            f.meta.depth?.at(c.x, c.y)
        }
        predictor.push(now)
        val b = f.image
        if (!b.isRecycled) {
            val px = { u: Float, v: Float -> b.getPixel((u * (b.width - 1)).toInt(), (v * (b.height - 1)).toInt()) }
            if (SystemClock.uptimeMillis() / 200 % 2 == 0L) estimator.update(f.mirrored, px)
            for (h in f.hands) skins[h.id] = estimator.skin(h, px)
            f.hands.firstOrNull()?.let { h ->
                val c = HandMath.palmCenter(h.points, 1f)
                if (c.x in 0f..1f && c.y in 0f..1f) {
                    val k = px(c.x, c.y)
                    engine.adjustExposure((.3f * (k shr 16 and 255) + .59f * (k shr 8 and 255) + .11f * (k and 255)) / 255)
                    engine.focusAt(c.x, c.y)
                }
            }
            if (f.hands.isNotEmpty()) stage.setFrame(b)
        }
        skins.keys.retainAll(f.hands.map { it.id }.toSet())
    }

    // ---------- Rejimlar ----------

    internal fun setMode(m: SpaceMode) {
        if (m == SpaceMode.WORLD && !act.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA)) { host.say("Bu rejim uchun orqa kamera kerak"); return }
        val on = cameraOn
        val old = camera
        engine.stop(); rear.visibility = GONE
        if (ar != null) { stage.setCamera(null); ar = null }
        arBack.visibility = GONE
        mode = m; prefs.mode = m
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
        arBack.visibility = VISIBLE
        stage.setCamera(a)
        cameraStart()
    }
    private var arReady = false
    private fun arFailed() {
        if (ar == null) return
        ar = null; arBack.visibility = GONE; arReady = false; sensorRot = null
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
        if (mode != SpaceMode.SCREEN) return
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
        for (v in listOf(rear, arBack, layer, front)) v.animate().translationY(-shift).setDuration(160).start()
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

    private fun updateCamera() {
        when (mode) {
            SpaceMode.SCREEN -> camera = Pose.IDENTITY
            SpaceMode.FREE -> {
                // Oynalar markazi atrofida aylanib qarash.
                val r = Quat.axis(Vec3(0f, 1f, 0f), yaw) * Quat.axis(Vec3(1f, 0f, 0f), pitch)
                val c = Vec3(0f, 0f, -.55f)
                camera = Pose(c + r.rotate(Vec3(0f, 0f, .55f - zoom)), r)
            }
            SpaceMode.WORLD -> {
                val a = ar; val p = a?.pose
                if (a != null && p != null) {
                    fov = a.fovY
                    if (!arReady) { arReady = true; rebase(camera, p) }
                    camera = p
                    anchors(a)
                } else if (a == null) sensorRot?.let { q ->
                    val next = Pose(ZERO, q)
                    if (!arReady) { arReady = true; rebase(camera, next) }
                    camera = next
                    // Ekran orqa kamera tasvirining o'rtasini qoplaydi.
                    val f = lastFrame?.takeIf { !it.mirrored }
                    if (f != null && height > 0) { val shown = min(1f, height.toFloat() / width * f.aspect); fov = 2 * kotlin.math.atan(.5f * shown / f.meta.focal) }
                }
            }
        }
        view3 = View3(max(1, width).toFloat(), max(1, height).toFloat(), fov, camera)
    }

    // ---------- Oynalar ----------

    internal fun windowFor(tab: Tab) = layer.windows.firstOrNull { it.tab === tab }
    internal fun focused(): WindowView? = layer.windows.firstOrNull { it.tab === host.activity.currentTab }

    /** Tabni fazoda ko'rsatadi yoki mazmunini yangilaydi. */
    fun sync(tab: Tab) {
        var v = windowFor(tab)
        if (v == null) {
            makeRoom()
            val w = SpaceWindow((ui.windows.maxOfOrNull { it.id } ?: 0) + 1, defaultWidth(), defaultHeight())
            w.pose = freePlace(w)
            v = WindowView(context, w, tab, ::onWindow)
            v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            ui.windows += w
            layer.addView(v)
        }
        val c = host.contentFor(tab)
        if (v.body.childCount != 1 || v.body.getChildAt(0) !== c) {
            v.body.removeAllViews(); (c.parent as? ViewGroup)?.removeView(c)
            v.body.addView(c, LayoutParams(MATCH, MATCH))
        }
        v.refresh()
    }

    private fun defaultWidth() = (layer.view3.width / layer.view3.focal * SpatialLayer.REF * .86f).takeIf { width > 0 }?.coerceIn(.14f, .40f) ?: .20f
    private fun defaultHeight() = .33f

    /** Har jonli sahifa xotira oladi: chegaradan oshsa eng eski oyna tablar ro'yxatiga qaytadi. */
    private fun makeRoom() {
        val most = when (plan.tier) { Tier.LITE -> 3; Tier.STANDARD -> 4; else -> 6 }
        while (layer.childCount >= most) {
            val old = layer.windows.filter { !it.window.locked && it.tab !== act.currentTab }.minByOrNull { it.tab.usedAt } ?: return
            host.say("“${old.tab.title.take(24)}” tablar ro‘yxatiga o‘tdi")
            remove(old.tab); old.tab.web?.onPause()
        }
    }

    /** Yangi oyna ko'z oldida, boshqasi turgan bo'lsa biroz yonroqda va oldinroqda ochiladi. */
    private fun freePlace(w: SpaceWindow): Pose {
        val n = ui.windows.count { (camera.inverse().apply(it.pose.pos) - Vec3(0f, .01f, -.55f)).let { d -> kotlin.math.abs(d.x) < .08f } }
        return camera * Pose(Vec3(.035f * (n % 4), .015f - .02f * (n % 4), -.55f + .03f * (n % 4)))
    }

    fun remove(tab: Tab) {
        val v = windowFor(tab) ?: return
        ar?.anchor(v.window.id, null); holds.remove(v.window.id); moves.remove(v.window)
        v.body.removeAllViews(); layer.removeView(v); ui.remove(v.window)
    }

    internal fun arrange(undoable: Boolean = true) {
        val order = layer.windows.filter { !it.window.locked }.sortedByDescending { it.tab === host.activity.currentTab }
        if (mode == SpaceMode.FREE) { yaw = 0f; pitch = 0f; zoom = 0f }
        // Ekran rejimida kamera qimirlamaydi, shuning uchun boshqa oynalar asosiysining ortidan ko'rinib turadi.
        val poses = if (mode == SpaceMode.SCREEN) List(order.size) { i ->
            if (i == 0) Pose(Vec3(0f, -.035f, -.55f))
            else { val s = if (i % 2 == 1) 1f else -1f; val row = (i - 1) / 2; Pose(Vec3(s * .10f, .10f + .05f * row, -.74f - .10f * row), Quat.axis(Vec3(0f, 1f, 0f), -s * .38f)) }
        } else Interaction.arrange(order.size, view3.copy(camera = if (mode == SpaceMode.FREE) Pose.IDENTITY else level(camera)), (order.maxOfOrNull { it.window.width } ?: .2f), .55f)
        val before = ui.windows.associateWith { it.pose to it.scale }
        order.forEachIndexed { i, v -> v.window.scale = 1f; glide(v.window, poses[i]) }
        if (undoable) offerUndo("Oynalar yoyildi") { for ((w, s) in before) { w.scale = s.second; glide(w, s.first) } }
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
        updateCamera()
        animate(dt)
        placed = predictor.at(now)
        val (st, events) = gestures.update(placed, now, camera, ui.busyHands + uiHands.keys)
        states = st
        for (e in events) onGesture(e)
        val free = chromeTouch(st)
        val out = ui.update(placed, free, view3, now) { predictor.velocity(it) }
        buttonError = null
        out.forEach(::onSpace)
        objects.inspect(view3, now)
        physics.floorY = floorY
        physics.step(dt)
        layer.update(view3)
        trackHeld()
        studioTick(now)
        calibrating?.let { c ->
            c.update(tracked, placed, prefs.calibration.swapSides, space.handScale, tiltNow, lastFrame?.mirrored ?: true, lastFrame?.aspect ?: .75f, now)
        }
        onTick?.invoke()
        stage.draw(scene())
        sampleGlow(now)
        perf(ns, began, now)
    }

    private fun scene(): Scene {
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
            placed.map { h -> HandDraw(h.side == Side.LEFT, HandSkeleton.matrices(h.points, h.side), h.toImage, skins[h.id] ?: LightEstimator.DEFAULT_SKIN) },
            ui.markers.toList(), tips, estimator.light, focus?.window?.pose?.pos ?: camera.apply(Vec3(0f, 0f, -.55f)), glow,
            if (physics.bodies.isEmpty()) null else floorY, if (mode == SpaceMode.WORLD) 0f else 1f,
            if (lastFrame?.mirrored != false) prefs.realFront else prefs.realRear,
            plan.tier, plan.renderScale, if (lite) .8f else 1f,
        )
    }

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
        if (!cameraOn) return "Kamera o‘chiq"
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

    private fun onSpace(e: SpaceEvent) {
        when (e) {
            is SpaceEvent.Touch -> {
                val a = when (e.phase) { SpaceEvent.Phase.DOWN -> MotionEvent.ACTION_DOWN; SpaceEvent.Phase.MOVE -> MotionEvent.ACTION_MOVE; SpaceEvent.Phase.UP -> MotionEvent.ACTION_UP; else -> MotionEvent.ACTION_CANCEL }
                if (a == MotionEvent.ACTION_DOWN) { layer.windows.firstOrNull { it.window.id == e.window }?.let { if (it.tab !== host.activity.currentTab) host.focus(it.tab) }; buzz() }
                layer.touch(e.window, a, e.x, e.y)
            }
            is SpaceEvent.LongPress -> layer.windows.firstOrNull { it.window.id == e.window }?.let { v ->
                buzz()
                val web = v.tab.web ?: return@let
                val top = act.dp(WindowView.TITLE_DP) / v.height.toFloat()
                if (e.y > top && v.body.getChildAt(0) === web) Media.inspect(web, e.x, (e.y - top) / (1 - top)) { f -> if (f.isNotEmpty()) findsSheet(v.tab, f) }
            }
            is SpaceEvent.Button -> { buzz(); buttonError = e.error }
            is SpaceEvent.Grabbed -> {
                buzz()
                e.body?.let { id -> physics.bodies.firstOrNull { it.id == id }?.let { b -> objects.thing(b)?.inspecting = false; held = b to b.pose; heldMove = 0f; heldTurn = 0f; heldScale = 1f; releasedOnce = false } }
            }
            is SpaceEvent.Released -> if (e.body != null) releasedOnce = true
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
        if (calibrating != null || studio != null || sheet.visibility == VISIBLE) return
        val key = e.custom?.let { "c:$it" } ?: e.gesture?.name ?: return
        // Tugma yoki oyna ustidagi chimchilash va musht bu yerda buyruq emas.
        val h = placed.firstOrNull { it.id == e.handId } ?: return
        if (e.gesture == Gesture.PINCH || e.gesture == Gesture.TAP || e.gesture == Gesture.LONG_PRESS) return
        if (e.gesture == Gesture.FIST && ui.windows.any { w -> val q = w.pose.inverse().apply(h.palm.pos); kotlin.math.abs(q.x) < w.w / 2 && kotlin.math.abs(q.y) < w.h / 2 }) return
        val c = prefs.command(key)
        if (c == Command.NONE) return
        val undoIt = if (c == Command.ARRANGE) { arrange(); return } else if (c == Command.UNDO) { if (!ui.undo()) host.say("Bekor qiladigan harakat yo‘q"); return } else host.command(c)
        buzz()
        if (undoIt != null) offerUndo(c.title, learn = true, undoIt) else gestures.feedback(false)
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

    // ---------- Ekran tugmalarini qo'l bilan bosish ----------

    private class UiTouch(var x: Float, var y: Float, val down: Long)
    private val uiHands = HashMap<Int, UiTouch>()
    private fun overChrome(x: Float, y: Float) = listOf(dock, sheet, undoChip).any { it.visibility == VISIBLE && x >= it.left && x <= it.right && y >= it.top && y <= it.bottom }

    /** Panel ustidagi qo'l fazodagi oynalarga tegmaydi. Qolgan qo'llar holatini qaytaradi. */
    private fun chromeTouch(st: Map<Int, HandState>): Map<Int, HandState> {
        val out = HashMap(st)
        var shown = false
        for ((id, t) in uiHands.toMap()) if (st[id]?.pinching != true) {
            emit(if (id in st) MotionEvent.ACTION_UP else MotionEvent.ACTION_CANCEL, t); uiHands.remove(id)
        }
        for (h in placed) {
            val s = st[h.id] ?: continue
            val p = view3.project(h.pinchPoint) ?: continue
            val t = uiHands[h.id]
            if (t == null && (h.id in ui.busyHands || !overChrome(p.x, p.y))) continue
            out[h.id] = s.copy(pinching = false, fist = false, pointing = false, openPalm = true)
            cursor.translationX = p.x - cursor.width / 2; cursor.translationY = p.y - cursor.height / 2
            val k = 1.15f - .5f * s.pinchStrength; cursor.scaleX = k; cursor.scaleY = k
            shown = true
            if (t != null) { t.x = p.x; t.y = p.y; emit(MotionEvent.ACTION_MOVE, t) }
            else if (s.pinching && h.id !in wasPinching && uiHands.isEmpty()) UiTouch(p.x, p.y, SystemClock.uptimeMillis()).let { uiHands[h.id] = it; emit(MotionEvent.ACTION_DOWN, it); buzz() }
        }
        wasPinching = st.filterValues { it.pinching }.keys.toSet()
        cursor.visibility = if (shown) VISIBLE else GONE
        return out
    }
    private var wasPinching: Set<Int> = emptySet()

    private fun emit(a: Int, t: UiTouch) {
        val e = MotionEvent.obtain(t.down, SystemClock.uptimeMillis(), a, t.x, t.y, 0)
        chrome.dispatchTouchEvent(e); e.recycle()
    }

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
        cursor.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(act.dp(3), Palette.amber) }
        cursor.visibility = GONE
        dock.apply { background = rounded(0xE61A2029.toInt(), act.dp(20)); setPadding(act.dp(4), act.dp(4), act.dp(4), act.dp(4)); isClickable = true }
        sheet.apply { orientation = LinearLayout.VERTICAL; background = rounded(0xF21A2029.toInt(), act.dp(20)); visibility = GONE; isClickable = true }
        chrome.addView(status, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.dp(8) })
        chrome.addView(monitor, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.dp(44) })
        chrome.addView(undoChip, LayoutParams(WRAP, act.dp(44), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = act.dp(88) })
        chrome.addView(dock, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(act.dp(8), 0, act.dp(8), act.dp(8)) })
        chrome.addView(sheet, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(act.dp(8), 0, act.dp(8), act.dp(84)) })
        chrome.addView(cursor, LayoutParams(act.dp(34), act.dp(34)))
        refreshDock()
    }

    private fun dockButton(icon: Int, text: String, on: Boolean = false, tint: Int? = null, click: () -> Unit) = TextView(context).apply {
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
        add(dockButton(R.drawable.ic_grid, "Yoyish") { arrange() })
        add(dockButton(R.drawable.ic_cube, "Jismlar") { objectsSheet() })
        add(dockButton(R.drawable.ic_menu, "Yana") { moreSheet() })
        status.text = statusText()
    }

    private fun stopHands() { if (mode == SpaceMode.WORLD) setMode(SpaceMode.SCREEN); cameraStop() }


    /** Orqaga: avval ochiq panel yopiladi. */
    fun back(): Boolean { if (sheet.visibility == VISIBLE) { closeSheet(); return true }; return false }

    fun loadModel(name: String, data: ByteArray) {
        host.say("3D model tayyorlanmoqda…")
        val size = plan.tier.textureSize
        loader.execute {
            val r = runCatching { objects.decode(data, size) }
            main.post { r.onSuccess { objects.add(name, it, view3); host.say("Model ko‘z oldingizda") }.onFailure { host.say("Model ochilmadi: ${it.message ?: "fayl buzilgan"}") } }
        }
    }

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

package uz.m1.browser

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.core.*
import uz.m1.core.games.*
import java.util.concurrent.Executors

/** O'yin ekrani: qo'l va ekran barmog'ini o'yinga uzatadi, hisob va tugmalarni ko'rsatadi. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class GameView(private val s: SpaceScreen, val game: Game) : FrameLayout(s.act) {
    private val act = s.act
    private val thinker = Executors.newSingleThreadExecutor()
    private var alive = true
    private val status: TextView = act.label("", 17f).apply { gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt()) }
    private val score: TextView = act.label("", 14f).apply { gravity = Gravity.CENTER; setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt()) }
    val bar = LinearLayout(act).apply { background = rounded(0xE61A2029.toInt(), act.dp(20)); setPadding(act.dp(4), act.dp(4), act.dp(4), act.dp(4)); isClickable = true }
    private val meshId = HashMap<Int, Int>()
    private val was = HashMap<Int, Boolean>()
    private val fingers = HashMap<Int, FloatArray>()
    private var hintUntil = 0L
    private var pads: LinearLayout? = null

    init {
        space()
        // To'rlar o'yin ochilganda bir marta yuklanadi.
        for ((k, shape) in game.meshes) { val id = BASE + k; meshId[k] = id; s.stage.addMesh(id, shape.vertices, shape.indices, WHITE, 0f, .5f, null) }
        game.background = { work -> runCatching { thinker.execute { val done = work(); post { if (alive) done() } } } }
        addView(status, LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = act.dp(44); leftMargin = act.dp(16); rightMargin = act.dp(16) })
        addView(score, LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = act.dp(72) })
        addView(bar, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(act.dp(8), 0, act.dp(8), act.dp(8)) })
        if (game is Driving) pads = LinearLayout(act).apply {
            for ((name, f) in listOf<Pair<String, (Float) -> Unit>>("Tormoz" to { v -> game.pedalBrake = v }, "Gaz" to { v -> game.pedalGas = v })) addView(act.label(name, 15f).apply {
                gravity = Gravity.CENTER; background = rounded(0x99252D38.toInt(), act.dp(16))
                setOnTouchListener { v, e -> val on = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL; f(if (on) 1f else 0f); v.alpha = if (on) 1f else .75f; true }
            }, LinearLayout.LayoutParams(act.dp(92), act.dp(64)).apply { setMargins(act.dp(6), 0, act.dp(6), 0) })
            this@GameView.addView(this, LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply { bottomMargin = act.dp(84); rightMargin = act.dp(6) })
        }
        hintUntil = android.os.SystemClock.uptimeMillis() + 7000
        buttons()
    }

    fun turned(side: Boolean) {
        (bar.layoutParams as LayoutParams).let { it.width = if (side) act.dp(430) else MATCH; it.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bar.layoutParams = it }
        (status.layoutParams as LayoutParams).let { it.topMargin = act.dp(if (side) 34 else 44); status.layoutParams = it }
        (score.layoutParams as LayoutParams).let { it.topMargin = act.dp(if (side) 58 else 72); score.layoutParams = it }
    }

    private fun buttons() {
        bar.removeAllViews()
        fun add(icon: Int, t: String, f: () -> Unit) = bar.addView(s.dockButton(icon, t) { f() }, LinearLayout.LayoutParams(0, act.dp(58), 1f))
        add(R.drawable.ic_back, "Chiqish") { s.closeGame() }
        add(R.drawable.ic_reload, "Yangidan") { game.reset() }
        add(R.drawable.ic_hand, if (s.cameraOn) "Kamera" else "Qo‘l") { if (s.cameraOn) s.cameraStop() else s.cameraStart(); post { buttons() } }
        if (game.options().isNotEmpty()) add(R.drawable.ic_menu, "Sozlash") { s.openSheet(game.title) { for ((t, f) in game.options()) row(t) { f(); s.closeSheet() } } }
        add(R.drawable.ic_game, "O‘yinlar") { s.gamesSheet() }
    }

    private fun space() { s.space.size = s.prefs.handSize * game.handScale }

    /** Mashinadagi ekran: jonli Android ko'rinishi salon ichida turadi. */
    val screen: CarScreen? = (game as? Driving)?.let { CarScreen(s, it) }
    init { screen?.let { s.panels.addView(it); s.panels.visibility = View.VISIBLE } }

    /** O'yin hozir shu qo'lni ushlab turibdimi. */
    fun busy(id: Int) = was[id] == true || game.owns(id)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) fingers[FINGER + e.getPointerId(i)] = floatArrayOf(e.getX(i), e.getY(i))
            MotionEvent.ACTION_POINTER_UP -> fingers.remove(FINGER + e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> fingers.clear()
        }
        return true
    }

    fun frame(dt: Float, now: Long, hands: List<SpaceHand>, states: Map<Int, HandState>, clicks: List<AirPointer.Click>) {
        val v = s.view3; val list = ArrayList<Pointer>(); val seen = HashSet<Int>()
        for (h in hands) {
            val st = states[h.id] ?: continue
            val down = st.pinching || st.fist; val before = was[h.id] ?: false
            val at = if (st.fist && !st.pinching) h.palm.pos else h.aim ?: h.pinchPoint
            val ray = Ray(v.camera.pos, (at - v.camera.pos).normalized(Vec3(0f, 0f, -1f)))
            list += Pointer(h.id, at, ray, down, down && !before, !down && before, s.handVelocity(h.id), h.palm.rot, h, st, clicks.firstOrNull { it.hand == h.id }?.let { c -> s.clickAt(c).let { v.ray(it.first, it.second) } })
            was[h.id] = down; seen += h.id
        }
        for ((id, p) in fingers) { val r = v.ray(p[0], p[1]); val before = was[id] ?: false; list += Pointer(id, r.at(.45f), r, true, !before, false, ZERO, v.camera.rot, null, null); was[id] = true; seen += id }
        // Ko'tarilgan ekran barmog'i bir kadr "qo'yib yuborildi" bo'lib keladi.
        for ((id, b) in was.toMap()) if (id !in seen) { if (b && id >= FINGER) lastRay[id]?.let { r -> list += Pointer(id, r.at(.45f), r, false, false, true, ZERO, v.camera.rot, null, null) }; was.remove(id); lastRay.remove(id) }
        for (p in list) if (p.id >= FINGER) lastRay[p.id] = p.ray
        screen?.frame(list, v, now)
        game.update(GameInput(list, v, dt, now, if (s.faceSeen && s.prefs.headLook) s.face.yaw else 0f, s.face.roll, s.face.x))
        while (game.sounds.isNotEmpty()) s.sounds.play(game.sounds.removeFirst(), list.firstOrNull()?.let { (v.project(it.pos)?.x ?: v.width / 2) / v.width - .5f } ?: 0f)
        while (game.notes.isNotEmpty()) s.sounds.note(game.notes.removeFirst())
        if (game.engine != null || engineOn) { engineOn = game.engine != null; if (now - engineAt > 60) { engineAt = now; s.sounds.engine(game.engine) } }
        val text = if (now < hintUntil) game.hint else game.status
        if (status.text != text) status.text = text
        if (score.text != game.score) score.text = game.score
    }
    private val lastRay = HashMap<Int, Ray>(); private var engineOn = false; private var engineAt = 0L

    fun scene(v: View3, plan: PerfPlan, light: LightEstimate, time: Float): Scene {
        val road = game.place == Place.ROAD
        val ghosts = game.ghosts.map { HandDraw(it.side == Side.LEFT, HandSkeleton.matrices(it.points, it.side), Mat4.identity(), it.owner?.let { o -> s.skinOf(o) } ?: SkinEstimate(it.color, 0f, 0f, 1f, 1f)) }
        // O'yin yorug'ligi barqaror: tepadan va biroz chapdan.
        val l = LightEstimate(light.direction, Vec3(1.45f, 1.36f, 1.22f), Vec3(.34f, .37f, .42f), light.brightness)
        val p = when (game.place) { Place.ROOM -> s.prefs.env.coerceAtLeast(0); Place.ROAD -> 4; Place.ALLEY -> 5; Place.COURT -> 6 }
        val owned = game.ghosts.mapNotNull { it.owner }
        val shown = if (game.showHands) s.handDraws { it.id !in owned } else emptyList()
        return Scene(
            v, listOfNotNull(screen?.takeIf { it.visible }?.let { c -> QuadDraw(c.game.screen, c.game.screenW, c.game.screenH, SpaceScreen.PLAIN) }), game.items.map(::item), emptyList(), shown + ghosts, emptyList(), FloatArray(0), l,
            v.camera.apply(Vec3(0f, .3f, -.8f)), Vec3(.10f, .12f, .15f), game.ground?.takeIf { !road }, 0f, if (ghosts.isEmpty()) s.prefs.realFront else 0f,
            plan.tier, plan.renderScale, 1f,
            EnvDraw(p, game.ground ?: -.30f, game.ground != null && game.place == Place.ROOM, if (game.place == Place.ROOM) s.tint() else Vec3(1f, 1f, 1f), s.envScale(), plan.tier >= Tier.ADVANCED, time, game.heading),
            if (road) 1f else 0f, if (road) 400f else 30f, if (game.place == Place.ALLEY) .62f else .42f, when (game.place) { Place.ALLEY -> 1.1f; Place.COURT -> .9f; else -> .5f }, LIGHT,
            game.rearView?.let { RearDraw(it, game.rear.map(::item)) },
        )
    }
    private fun item(i: Item) = ObjectDraw(meshId.getValue(i.mesh), i.matrix, 0f, i.color, i.metal, i.rough, i.glow, i.mirror)

    fun finish() { alive = false; screen?.let { it.close(); s.panels.removeView(it); s.panels.visibility = View.GONE }; thinker.shutdownNow(); meshId.values.forEach(s.stage::removeMesh) }

    private companion object {
        const val BASE = 100_000; const val FINGER = 10_000
        val WHITE = floatArrayOf(1f, 1f, 1f, 1f); val LIGHT = Vec3(-.35f, .85f, .40f).normalized()
    }
}

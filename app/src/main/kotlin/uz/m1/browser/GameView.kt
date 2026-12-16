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
    private val stageGame = game as? StageGame
    /** Tarmoqdagi o'yinmi. */
    val online = stageGame != null && s.netGame() === game
    private val score: TextView = act.label("", 14f).apply { gravity = Gravity.CENTER; setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt()) }
    val bar = LinearLayout(act).apply { background = rounded(0xE61A2029.toInt(), act.dp(20)); setPadding(act.dp(4), act.dp(4), act.dp(4), act.dp(4)); isClickable = true }
    private val table: TextView = act.label("", 13f).apply { background = rounded(0xB30E1116.toInt(), act.dp(10)); setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6)); visibility = GONE }
    private val chat: TextView = act.label("", 16f).apply { background = rounded(0xE6252D38.toInt(), act.dp(18)); setPadding(act.dp(16), act.dp(8), act.dp(16), act.dp(8)); visibility = GONE }
    /** Bosqich tugaganda chiqadigan natija oynasi. */
    val panel = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = rounded(0xF21A2029.toInt(), act.dp(24)); setPadding(act.dp(18), act.dp(16), act.dp(18), act.dp(16)); visibility = GONE; isClickable = true }
    private var overAt = 0L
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
        addView(table, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply { topMargin = act.dp(98); rightMargin = act.dp(8) })
        addView(chat, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = act.dp(104) })
        addView(panel, LayoutParams(act.dp(320), WRAP, Gravity.CENTER))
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
        (bar.layoutParams as LayoutParams).let { it.width = if (side) act.dp(300) else MATCH; it.gravity = if (side) Gravity.TOP or Gravity.END else Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bar.alpha = if (side) .82f else 1f; bar.layoutParams = it }
        (status.layoutParams as LayoutParams).let { it.topMargin = act.dp(if (side) 8 else 44); it.rightMargin = act.dp(if (side) 320 else 16); status.layoutParams = it; status.gravity = if (side) Gravity.START else Gravity.CENTER }
        (score.layoutParams as LayoutParams).let { it.topMargin = act.dp(if (side) 34 else 72); it.leftMargin = act.dp(16); it.gravity = if (side) Gravity.TOP or Gravity.START else Gravity.TOP; score.layoutParams = it; score.gravity = if (side) Gravity.START else Gravity.CENTER }
    }

    private fun buttons() {
        bar.removeAllViews()
        fun add(icon: Int, t: String, f: () -> Unit) = bar.addView(s.dockButton(icon, t) { f() }, LinearLayout.LayoutParams(0, act.dp(58), 1f))
        add(R.drawable.ic_back, "Chiqish") { s.leaveGame(); if (stageGame != null) s.gameSheet(stageGame.def) }
        if (!online) add(R.drawable.ic_reload, "Yangidan") { again() }
        add(R.drawable.ic_hand, if (s.cameraOn) "Kamera" else "Qo‘l") { if (s.cameraOn) s.cameraStop() else s.cameraStart(); post { buttons() } }
        if (game.options().isNotEmpty()) add(R.drawable.ic_menu, "Sozlash") { s.openSheet(game.title) { for ((t, f) in game.options()) row(t) { f(); s.closeSheet() } } }
        if (stageGame != null) add(R.drawable.ic_menu, "Qoidalar") { s.helpSheet(stageGame.def) }
        if (online) add(R.drawable.ic_mic, "Xabar") { s.phraseSheet() } else add(R.drawable.ic_game, "O‘yinlar") { s.gamesSheet() }
    }

    private fun again() { panel.visibility = GONE; overAt = 0; stageGame?.let { it.seed = System.nanoTime() }; game.reset() }

    // ---------- Natija va tarmoq ----------

    private fun finished(g: StageGame) {
        if (!online) s.log.add(g)
        panel.removeAllViews(); val won = g.state == StageGame.State.WON
        fun line(t: String, size: Float, color: Int = Palette.text) = panel.addView(act.label(t, size, color).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(MATCH, WRAP))
        fun key(t: String, main: Boolean, f: () -> Unit) = panel.addView(act.label(t, 17f, if (main) Palette.bg else Palette.text).apply { gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = act.ripple(rounded(if (main) Palette.amber else Palette.raised, act.dp(16)), 16); setOnClickListener { f() } }, LinearLayout.LayoutParams(MATCH, act.dp(54)).apply { topMargin = act.dp(8) })
        line(if (won) "G‘alaba!" else "Bu safar bo‘lmadi", 24f, if (won) Palette.amber else Palette.text)
        line("★".repeat(g.stars) + "☆".repeat(3 - g.stars), 34f, Palette.amber); line("${g.points} ochko  ·  ${g.stage + 1}-bosqich: ${g.def.stages[g.stage]}", 14f, Palette.muted)
        if (online) line("Boshqalar tugatishini kutamiz…", 15f) else {
            if (won && g.stage < 4) key("Keyingi bosqich  ▶", true) { panel.visibility = GONE; overAt = 0; g.next(); hintUntil = 0 }
            else if (won) line("Hamma bosqich tugadi. Siz ustasiz!", 15f)
            key("Qayta o‘ynash", !won) { again() }; key("Chiqish", false) { s.leaveGame(); s.gameSheet(g.def) }
        }
        panel.alpha = 0f; panel.scaleX = .9f; panel.scaleY = .9f; panel.visibility = VISIBLE; panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start()
    }
    private val hide = Runnable { chat.visibility = GONE }
    fun bubble(t: String) { chat.text = t; chat.visibility = VISIBLE; removeCallbacks(hide); postDelayed(hide, 3200) }
    fun netChanged() {
        if (!online) return; val q = s.net.session; val l = q.ranking.take(5)
        val t = if (!s.net.online) "Qayta ulanmoqda…" else if (l.isEmpty()) "" else l.mapIndexed { i, p -> "${i + 1}. ${p.name}  ${p.score}" + if (p.done) " ✓" else "" }.joinToString("\n") + if (q.total > 5) "\nSiz: ${q.place} / ${q.total}" else ""
        table.text = t; table.visibility = if (t.isEmpty()) GONE else VISIBLE
    }

    // ---------- Geympad va klaviatura ----------

    private val held = HashSet<Int>(); private var stickX = 0f; private var stickY = 0f; private var padSeen = false
    fun key(e: android.view.KeyEvent): Boolean {
        val k = e.keyCode; if (k !in KEYS) return false; padSeen = true
        if (e.action == android.view.KeyEvent.ACTION_DOWN) held += k else held -= k; return true
    }
    fun stick(e: MotionEvent): Boolean {
        if (e.source and android.view.InputDevice.SOURCE_JOYSTICK != android.view.InputDevice.SOURCE_JOYSTICK) return false
        fun a(x: Int) = e.getAxisValue(x).let { if (kotlin.math.abs(it) < .12f) 0f else it }
        padSeen = true; stickX = a(MotionEvent.AXIS_X) + a(MotionEvent.AXIS_HAT_X); stickY = -a(MotionEvent.AXIS_Y) - a(MotionEvent.AXIS_HAT_Y); return true
    }
    private fun pad(): Pad? {
        if (!padSeen) return null; fun on(vararg k: Int) = k.any { it in held }
        val x = stickX + (if (on(22, 32)) 1 else 0) - (if (on(21, 29)) 1 else 0); val y = stickY + (if (on(19, 51)) 1 else 0) - (if (on(20, 47)) 1 else 0)
        return Pad(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f), on(96, 62, 66, 23), on(97, 59, 60, 99))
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
        game.update(GameInput(list, v, dt, now, if (s.faceSeen && s.prefs.headLook) s.face.yaw else 0f, s.face.roll, s.face.x, pad()))
        stageGame?.let { g -> if (online) s.net.session.frame(now); if (g.state != StageGame.State.PLAY) { if (overAt == 0L) overAt = now else if (now - overAt > 900 && panel.visibility != VISIBLE) finished(g) } }
        while (game.sounds.isNotEmpty()) s.sounds.play(game.sounds.removeFirst(), list.firstOrNull()?.let { (v.project(it.pos)?.x ?: v.width / 2) / v.width - .5f } ?: 0f)
        while (game.notes.isNotEmpty()) s.sounds.note(game.notes.removeFirst())
        if (game.engine != null || engineOn) { engineOn = game.engine != null; if (now - engineAt > 60) { engineAt = now; s.sounds.engine(game.engine) } }
        val text = if (now < hintUntil && (stageGame == null || stageGame.countdown <= 0)) game.hint else game.status
        if (status.text != text) status.text = text
        if (score.text != game.score) score.text = game.score
    }
    private val lastRay = HashMap<Int, Ray>(); private var engineOn = false; private var engineAt = 0L

    fun scene(v: View3, plan: PerfPlan, light: LightEstimate, time: Float): Scene {
        val road = game.place == Place.ROAD; val vast = game.vast; val (half, deep) = game.shadow
        val ghosts = game.ghosts.map { HandDraw(it.side == Side.LEFT, HandSkeleton.matrices(it.points, it.side), Mat4.identity(), it.owner?.let { o -> s.skinOf(o) } ?: SkinEstimate(it.color, 0f, 0f, 1f, 1f)) }
        // O'yin yorug'ligi barqaror: tepadan va biroz chapdan.
        val l = LightEstimate(light.direction, game.light, Vec3(.34f, .37f, .42f), light.brightness)
        val p = when (game.place) { Place.ROOM -> s.prefs.env.coerceAtLeast(0); Place.ROAD -> 4; Place.ALLEY -> 5; Place.COURT -> 6; else -> game.place.ordinal + 3 }
        val owned = game.ghosts.mapNotNull { it.owner }
        val shown = if (game.showHands) s.handDraws { it.id !in owned } else emptyList()
        return Scene(
            v, listOfNotNull(screen?.takeIf { it.visible }?.let { c -> QuadDraw(c.game.screen, c.game.screenW, c.game.screenH, SpaceScreen.PLAIN) }), game.items.map(::item), emptyList(), shown + ghosts, emptyList(), FloatArray(0), l,
            v.camera.apply(Vec3(0f, .3f, -.8f)), Vec3(.10f, .12f, .15f), game.ground?.takeIf { !road }, 0f, if (ghosts.isEmpty()) s.prefs.realFront else 0f,
            plan.tier, plan.renderScale, 1f,
            EnvDraw(p, game.ground ?: -.30f, game.ground != null && game.place == Place.ROOM, if (game.place == Place.ROOM) s.tint() else if (road || !vast) Vec3(1f, 1f, 1f) else game.haze, s.envScale(), plan.tier >= Tier.ADVANCED, time, game.heading),
            if (vast) 1f else 0f, if (vast) 400f else 30f, half, deep, LIGHT,
            game.rearView?.let { RearDraw(it, game.rear.map(::item)) }, game.haze,
        )
    }
    private fun item(i: Item) = ObjectDraw(meshId.getValue(i.mesh), i.matrix, 0f, i.color, i.metal, i.rough, i.glow, i.mirror, i.glyph)

    fun finish() { alive = false; screen?.let { it.close(); s.panels.removeView(it); s.panels.visibility = View.GONE }; thinker.shutdownNow(); meshId.values.forEach(s.stage::removeMesh) }

    private companion object {
        /** Strelkalar, WASD, probel, Enter, geympad A/B/X, Shift. */
        val KEYS = setOf(19, 20, 21, 22, 23, 29, 32, 47, 51, 59, 60, 62, 66, 96, 97, 99)
        const val BASE = 100_000; const val FINGER = 10_000
        val WHITE = floatArrayOf(1f, 1f, 1f, 1f); val LIGHT = Vec3(-.35f, .85f, .40f).normalized()
    }
}

/** O'yinlardagi yozuv va belgilar bitta rasmga chiziladi: rangli belgilar telefonning o'z shriftidan. */
fun glyphAtlas(cell: Int): android.graphics.Bitmap {
    val b = android.graphics.Bitmap.createBitmap(cell * 16, cell * 16, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = -1; textAlign = android.graphics.Paint.Align.CENTER }
    for ((i, g) in Glyphs.all.withIndex()) {
        val colored = Glyphs.colored(i); p.typeface = if (colored) android.graphics.Typeface.DEFAULT else android.graphics.Typeface.DEFAULT_BOLD; p.textSize = cell * (if (colored) .72f else .80f)
        // Keng belgi katakdan chiqib, qo'shnisiga tegmasin.
        val w = p.measureText(g); if (w > cell * .94f) p.textSize *= cell * .94f / w
        val m = p.fontMetrics; c.save(); c.clipRect(i % 16 * cell, i / 16 * cell, (i % 16 + 1) * cell, (i / 16 + 1) * cell)
        c.drawText(g, (i % 16 + .5f) * cell, (i / 16 + .5f) * cell - (m.ascent + m.descent) / 2, p); c.restore()
    }
    return b
}

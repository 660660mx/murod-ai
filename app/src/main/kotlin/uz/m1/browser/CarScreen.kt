package uz.m1.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.core.*
import uz.m1.core.games.Driving
import uz.m1.core.games.Pointer

/** Oddiy Android ko'rinishlarini fazodagi tekislikda chizadi va teginishni ularga qaytaradi. */
class PanelLayer(context: Context) : ViewGroup(context) {
    private val places = HashMap<View, Matrix>()
    init { setWillNotDraw(false); clipChildren = false }
    fun place(v: View, m: FloatArray?) { if (m == null) places.remove(v) else places[v] = Matrix().apply { setValues(m) }; invalidate() }
    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); for (i in 0 until childCount) getChildAt(i).let { c -> c.measure(MeasureSpec.makeMeasureSpec(c.layoutParams.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(c.layoutParams.height, MeasureSpec.EXACTLY)) } }
    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) { for (i in 0 until childCount) getChildAt(i).let { it.layout(0, 0, it.measuredWidth, it.measuredHeight) } }
    override fun dispatchDraw(c: Canvas) { for (i in 0 until childCount) { val v = getChildAt(i); val m = places[v] ?: continue; c.save(); c.concat(m); drawChild(c, v, drawingTime); c.restore() } }
    override fun dispatchTouchEvent(e: MotionEvent) = false // barmoq va qo'lni GameView uzatadi
}

/**
 * Mashinaning markaziy ekrani. Chapda tezlik, uzatma va atrofdagi mashinalar; o'ngda xarita, klip, musiqa, brauzer.
 * Klip — haqiqiy sayt yoki telefondagi video: u yo'lda ham ijro etilaveradi.
 */
@SuppressLint("ViewConstructor", "SetTextI18n")
class CarScreen(private val s: SpaceScreen, val game: Driving) : LinearLayout(s.act) {
    private val act = s.act
    private val wide = act.dp(520); private val high = wide * 116 / 186
    private val speed = text("0", 38f, INK); private val unit = text("km/soat", 11f, SOFT)
    private val limit = text("${game.limit}", 15f, INK).apply { background = ring() }
    private val cruise = text("", 16f, INK); private val pilot = key("Avtopilot") { game.pilot() }
    private val gears = "PRND".map { g -> text("$g", 20f, SOFT).apply { setOnClickListener { game.shift(g) }; background = act.ripple(null, 12) } }
    private val road = Road(); private val map = MapView(); private val body = FrameLayout(act); private val light = text("", 13f, INK)
    private val tabs = ArrayList<Pair<TextView, () -> View>>(); private var open = 0
    private var web: Tab? = null; private var clip: Clip? = null
    val visible get() = game.gear != 'R'

    init {
        orientation = HORIZONTAL; setBackgroundColor(BG); setLayerType(View.LAYER_TYPE_HARDWARE, null); layoutParams = ViewGroup.LayoutParams(wide, high)
        addView(LinearLayout(act).apply {
            orientation = VERTICAL; setPadding(act.dp(6), act.dp(5), act.dp(6), act.dp(6)); setBackgroundColor(PANEL)
            addView(LinearLayout(act).apply { for (g in gears) addView(g, LayoutParams(0, act.dp(44), 1f)) }, LayoutParams(MATCH, act.dp(44)))
            addView(LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; addView(speed, LayoutParams(0, WRAP, 1f)); addView(unit, LayoutParams(WRAP, WRAP)); addView(limit, LayoutParams(act.dp(32), act.dp(32)).apply { leftMargin = act.dp(5) }) }, LayoutParams(MATCH, act.dp(46)))
            addView(road, LayoutParams(MATCH, 0, 1f))
            addView(light, LayoutParams(MATCH, act.dp(20)))
            addView(LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL
                addView(key("−") { game.faster(-10) }, LayoutParams(act.dp(46), act.dp(40))); addView(cruise, LayoutParams(0, WRAP, 1f)); addView(key("+") { game.faster(10) }, LayoutParams(act.dp(46), act.dp(40))) }, LayoutParams(MATCH, act.dp(42)))
            addView(pilot, LayoutParams(MATCH, act.dp(42)).apply { topMargin = act.dp(3) })
        }, LayoutParams(act.dp(164), MATCH))
        addView(LinearLayout(act).apply {
            orientation = VERTICAL
            addView(body, LayoutParams(MATCH, 0, 1f))
            addView(LinearLayout(act).apply {
                setBackgroundColor(BAR); gravity = Gravity.CENTER
                fun tab(t: String, make: () -> View) { val n = tabs.size; val v = text(t, 13.5f, 0xFFB8C2CC.toInt()).apply { background = act.ripple(null, 10); setOnClickListener { show(n) } }; tabs += v to make; addView(v, LayoutParams(0, MATCH, 1f)) }
                tab("Xarita") { map }; tab("Klip") { site("https://m.youtube.com/results?search_query=uzbek+klip+2026") }; tab("Musiqa") { site("https://music.youtube.com") }; tab("Brauzer") { site("https://www.google.com") }; tab("Telefondan") { phone() }
                addView(text("◁", 19f, 0xFFB8C2CC.toInt()).apply { background = act.ripple(null, 10); setOnClickListener { web?.web?.let { if (it.canGoBack()) it.goBack() } } }, LayoutParams(act.dp(34), MATCH))
                addView(text("⤢", 19f, 0xFFB8C2CC.toInt()).apply { background = act.ripple(null, 10); setOnClickListener { game.closeUp = !game.closeUp; if (game.closeUp && !game.autopilot) game.pilot() } }, LayoutParams(act.dp(38), MATCH))
            }, LayoutParams(MATCH, act.dp(48)))
        }, LayoutParams(0, MATCH, 1f))
        show(0)
    }

    private fun text(t: String, size: Float, color: Int) = TextView(act).apply { text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER; maxLines = 1; typeface = android.graphics.Typeface.create("sans-serif-medium", 0) }
    private fun key(t: String, f: () -> Unit) = text(t, 16f, INK).apply { background = act.ripple(rounded(0xFFE3E6EA.toInt(), act.dp(12)), 12); setOnClickListener { f() } }
    private fun ring() = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0xFFFFFFFF.toInt()); setStroke(act.dp(4), 0xFFD7263D.toInt()) }

    private fun show(n: Int) {
        open = n; body.removeAllViews()
        val v = tabs[n].second(); (v.parent as? ViewGroup)?.removeView(v); body.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
        tabs.forEachIndexed { i, t -> t.first.setTextColor(if (i == n) 0xFFFFFFFF.toInt() else 0xFF8C98A4.toInt()) }
    }

    private var siteUrl = ""
    private fun site(url: String): View {
        clip?.pause()
        val t = web ?: Tab(false, url, "Mashina ekrani").also { t -> t.web = createWebView(act, t, s.prefs, act).apply { settings.mediaPlaybackRequiresUserGesture = false; settings.setSupportMultipleWindows(false) }; web = t }
        if (siteUrl != url) { siteUrl = url; t.web?.loadUrl(url) }
        // Sahifa jarayoni to'xtab qolgan bo'lsa, keyingi bosishda qaytadan ochiladi.
        return t.web ?: text("Sahifa yopildi. Yana bir marta bosing.", 15f, INK).also { web = null; siteUrl = "" }
    }
    private fun phone(): View = clip ?: LinearLayout(act).apply { orientation = VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(BG)
        addView(text("Telefoningizdagi klip yoki video", 17f, INK)); addView(key("Video tanlash") { act.pickVideo { uri -> clip?.release(); clip = Clip(uri); if (open == 4) show(4) } }, LayoutParams(act.dp(220), act.dp(54)).apply { topMargin = act.dp(14) }) }

    /** Telefondagi video: tasvir oddiy yuzaga chiziladi, shuning uchun ekran bilan birga qiyshayadi. */
    private inner class Clip(uri: Uri) : FrameLayout(act), TextureView.SurfaceTextureListener {
        private val view = TextureView(act); private var ready = false
        private val player: MediaPlayer? = runCatching { MediaPlayer().apply { setDataSource(act, uri); isLooping = true; setOnPreparedListener { ready = true; fit(); it.start() }; setOnErrorListener { _, _, _ -> s.host.say("Bu videoni ochib bo‘lmadi"); true } } }.getOrNull()
        init {
            setBackgroundColor(0xFF000000.toInt()); addView(view, LayoutParams(MATCH, MATCH, Gravity.CENTER)); view.surfaceTextureListener = this
            setOnClickListener { player?.let { if (ready) if (it.isPlaying) it.pause() else it.start() } }
            addView(key("Boshqa video") { act.pickVideo { u -> release(); clip = Clip(u); if (open == 4) show(4) } }, LayoutParams(act.dp(130), act.dp(40), Gravity.TOP or Gravity.END).apply { setMargins(0, act.dp(8), act.dp(8), 0) })
            if (player == null) s.host.say("Bu videoni ochib bo‘lmadi") else player.prepareAsync()
        }
        private fun fit() { val p = player ?: return; if (p.videoWidth == 0 || width == 0) return; val k = minOf(width / p.videoWidth.toFloat(), height / p.videoHeight.toFloat()); view.layoutParams = LayoutParams((p.videoWidth * k).toInt(), (p.videoHeight * k).toInt(), Gravity.CENTER) }
        fun pause() { if (ready) runCatching { player?.pause() } }
        fun release() { ready = false; runCatching { player?.release() } }
        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { post { fit() } }
        override fun onSurfaceTextureAvailable(t: android.graphics.SurfaceTexture, w: Int, h: Int) { runCatching { player?.setSurface(Surface(t)) } }
        override fun onSurfaceTextureSizeChanged(t: android.graphics.SurfaceTexture, w: Int, h: Int) = Unit
        override fun onSurfaceTextureDestroyed(t: android.graphics.SurfaceTexture): Boolean { runCatching { player?.setSurface(null) }; return true }
        override fun onSurfaceTextureUpdated(t: android.graphics.SurfaceTexture) = Unit
    }

    fun close() { web?.web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }; web = null; clip?.release(); clip = null }

    // ---------- Fazodagi joyi va bosish ----------

    private var view: View3? = null; private var drawnAt = 0L
    private fun local(x: Float, y: Float): FloatArray? {
        val v = view ?: return null; val r = v.ray(x, y); val q = game.screen.inverse(); val o = q.apply(r.from); val d = q.rot.rotate(r.dir); if (d.z >= -1e-4f) return null
        val p = o + d * (-o.z / d.z); return floatArrayOf((p.x / game.screenW + .5f) * wide, (.5f - p.y / game.screenH) * high)
    }
    private fun matrix(v: View3) = v.homography(game.screen, game.screenW, game.screenH, wide.toFloat(), high.toFloat())

    private class Touch(var x: Float, var y: Float, val at: Long)
    private val touches = HashMap<Int, Touch>()
    private var streaming: Int? = null
    private fun send(a: Int, t: Touch) { val e = MotionEvent.obtain(t.at, SystemClock.uptimeMillis(), a, t.x, t.y, 0); e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN; dispatchTouchEvent(e); e.recycle() }
    private fun inside(p: FloatArray, m: Float = 0f) = p[0] >= -m && p[1] >= -m && p[0] <= wide + m && p[1] <= high + m

    private val sticky = HashMap<Int, Any>()
    /** Ko'rsatkich ekranga yaqin bo'lsa, undagi eng yaqin tugma yoki havola. */
    fun snap(hand: Int, x: Float, y: Float): Snap? {
        if (game.owns(hand) || !visible) { sticky.remove(hand); return null }
        val p = local(x, y) ?: return null
        val hit = if (inside(p, wide * .06f)) s.assist.inside(this, p[0], p[1], act.dp(34).toFloat(), sticky[hand]) else null
        val m = view?.let(::matrix)
        if (hit == null || m == null) { sticky.remove(hand); return null }
        sticky[hand] = hit.key
        fun map(a: Float, b: Float): Pair<Float, Float> { val w = m[6] * a + m[7] * b + m[8]; return (m[0] * a + m[1] * b + m[2]) / w to (m[3] * a + m[4] * b + m[5]) / w }
        val (ax, ay) = hit.anchor(p[0], p[1]); val (sx, sy) = map(ax, ay); val c = listOf(map(hit.left, hit.top), map(hit.right, hit.top), map(hit.right, hit.bottom), map(hit.left, hit.bottom))
        return Snap(sx, sy, hit.key, FloatArray(8) { if (it % 2 == 0) c[it / 2].first else c[it / 2].second }, false)
    }

    /** Rulda band bo'lmagan qo'l yoki ekran barmog'i: bosish va surish. Ishlatilgani ro'yxatdan olinadi. */
    fun frame(list: MutableList<Pointer>, v: View3, now: Long) {
        view = v
        (parent as? PanelLayer)?.place(this, if (visible) matrix(v) else null)
        val ids = list.map { p -> p.id }.toSet(); val it = list.iterator()
        while (it.hasNext()) {
            val p = it.next(); if (game.owns(p.id)) continue
            val on = v.project(p.ray.at(.4f))?.let { q -> local(q.x, q.y) }
            val click = p.clickRay?.let { r -> v.project(r.at(.4f))?.let { q -> local(q.x, q.y) } }
            if (click != null && visible && inside(click)) { tap(click[0], click[1]); it.remove(); continue }
            val t = touches[p.id]
            if (t == null) { if (p.pressed && on != null && visible && inside(on)) { touches[p.id] = Touch(on[0], on[1], SystemClock.uptimeMillis()); it.remove() } else if (on != null && visible && inside(on) && p.hand != null) it.remove(); continue }
            it.remove()
            if (on != null && p.down) {
                if (streaming == null && kotlin.math.hypot(on[0] - t.x, on[1] - t.y) > act.dp(9)) { streaming = p.id; send(MotionEvent.ACTION_DOWN, t) }
                if (streaming == p.id) { t.x = on[0]; t.y = on[1]; send(MotionEvent.ACTION_MOVE, t) }
            }
            if (!p.down) { touches.remove(p.id); if (streaming == p.id) { streaming = null; send(MotionEvent.ACTION_UP, t); s.assist.stale() } else tap(t.x, t.y) }
        }
        for (id in touches.keys.filter { k -> k !in ids }) touches.remove(id)?.let { t -> if (streaming == id) { streaming = null; send(MotionEvent.ACTION_CANCEL, t) } }
        if (now - drawnAt > 60) { drawnAt = now; refresh() }
    }
    private fun tap(x: Float, y: Float) { val t = Touch(x, y, SystemClock.uptimeMillis()); send(MotionEvent.ACTION_DOWN, t); postDelayed({ send(MotionEvent.ACTION_UP, t); s.assist.stale(); typing() }, 40); s.sounds.play(uz.m1.core.games.Sound.CLICK, .2f, .3f) }
    /** Saytda yozish maydoni tanlansa, katta klaviatura ochiladi. */
    private fun typing() { val w = web?.web ?: return; if (body.getChildAt(0) === w) postDelayed({ Media.editing(w) { on -> if (on && s.cameraOn) { act.hideIme(); act.typeInto = w; s.keyboard.open() } } }, 250) }

    private fun refresh() {
        fun set(v: TextView, t: String) { if (v.text != t) v.text = t }
        set(speed, "${kotlin.math.abs(game.speed * 3.6f).toInt()}"); set(cruise, "${game.cruise}")
        "PRND".forEachIndexed { i, g -> gears[i].setTextColor(if (g == game.gear) INK else 0xFFB3BAC2.toInt()) }
        pilot.background.setTint(if (game.autopilot) 0xFF2F6FED.toInt() else 0xFFE3E6EA.toInt()); pilot.setTextColor(if (game.autopilot) 0xFFFFFFFF.toInt() else INK)
        val l = game.nextLight(); set(light, if (l == null) "" else "Svetofor ${l.first} m"); light.setTextColor(listOf(0xFF1E9E54.toInt(), 0xFFC98A00.toInt(), 0xFFD7263D.toInt())[l?.second ?: 0])
        road.invalidate(); if (body.getChildAt(0) === map) map.invalidate()
    }

    /** Atrofdagi mashinalar va qator chiziqlari, yuqoridan orqadan qaragandek. */
    private inner class Road : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path()
        private fun at(x: Float, d: Float): Triple<Float, Float, Float> { val k = 15f / (d + 17f); return Triple(width / 2f + x * k * width * .085f, height * (.16f + .62f * k), k) }
        override fun onDraw(c: Canvas) {
            val m = game.map()
            for ((side, color) in listOf(-7.7f to 0xFF9AA4AE.toInt(), 0f to 0xFFD9A400.toInt(), 3.85f to 0xFFC5CBD2.toInt(), 7.7f to 0xFF9AA4AE.toInt())) {
                path.rewind(); var pen = false
                for (i in 0 until m.size - 1) { val (x, d) = m[i]; if (d < -7f || d > 90f) continue; val (x1, d1) = m[i + 1]; val l = kotlin.math.hypot(x1 - x, d1 - d).coerceAtLeast(.01f); val q = at(x + (d1 - d) / l * side, d - (x1 - x) / l * side); if (pen) path.lineTo(q.first, q.second) else path.moveTo(q.first, q.second); pen = true }
                p.style = Paint.Style.STROKE; p.strokeWidth = act.dp(2).toFloat(); p.color = color; c.drawPath(path, p)
            }
            p.style = Paint.Style.FILL
            for ((x, d, truck) in game.around().sortedByDescending { it.second }) if (d > -8f) car(c, x, d, 0xFF8D97A1.toInt(), if (truck) 1.35f else 1f)
            car(c, 0f, 0f, 0xFF1F2933.toInt(), 1f)
        }
        private fun car(c: Canvas, x: Float, d: Float, color: Int, tall: Float) {
            val (a, b, k) = at(x, d); val w = width * .155f * k; val h = w * .78f * tall; p.color = 0x22000000; c.drawOval(a - w * .58f, b - h * .12f, a + w * .58f, b + h * .12f, p)
            p.color = color; c.drawRoundRect(a - w / 2, b - h * .62f, a + w / 2, b, w * .14f, w * .14f, p); c.drawRoundRect(a - w * .38f, b - h, a + w * .38f, b - h * .4f, w * .16f, w * .16f, p)
            p.color = 0x55FFFFFF; c.drawRoundRect(a - w * .31f, b - h * .92f, a + w * .31f, b - h * .62f, w * .08f, w * .08f, p); p.color = 0xFFE0433A.toInt(); c.drawRect(a - w * .46f, b - h * .42f, a - w * .24f, b - h * .33f, p); c.drawRect(a + w * .24f, b - h * .42f, a + w * .46f, b - h * .33f, p)
        }
    }

    /** O'yindagi haqiqiy yo'l xaritasi. */
    private inner class MapView : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }; private val path = Path()
        override fun onDraw(c: Canvas) {
            c.drawColor(0xFFE9EDE6.toInt()); val k = height / 190f; val ox = width / 2f; val oy = height * .74f
            p.style = Paint.Style.FILL; p.color = 0xFFD3E4C8.toInt(); for (i in 0..5) { val d = ((i * 71f - game.distance) % 426f + 426f) % 426f - 90f; c.drawRoundRect(ox + (if (i % 2 == 0) 34 else -74) * k, oy - (d + 22) * k, ox + (if (i % 2 == 0) 74 else -34) * k, oy - d * k, 4 * k, 4 * k, p) }
            path.rewind(); game.map().forEachIndexed { i, (x, d) -> if (i == 0) path.moveTo(ox + x * k, oy - d * k) else path.lineTo(ox + x * k, oy - d * k) }
            p.style = Paint.Style.STROKE; p.strokeWidth = 19 * k; p.color = 0xFFB9C1C9.toInt(); c.drawPath(path, p); p.strokeWidth = 16 * k; p.color = 0xFFFFFFFF.toInt(); c.drawPath(path, p); p.strokeWidth = 4 * k; p.color = 0xFF3B82F6.toInt(); c.drawPath(path, p)
            p.style = Paint.Style.FILL; for ((x, d, _) in game.around()) { p.color = 0xFF7C8792.toInt(); c.drawCircle(ox + x * k, oy - d * k, 2.4f * k, p) }
            path.rewind(); path.moveTo(ox, oy - 8 * k); path.lineTo(ox + 5.5f * k, oy + 6 * k); path.lineTo(ox, oy + 3 * k); path.lineTo(ox - 5.5f * k, oy + 6 * k); path.close(); p.color = 0xFFFFFFFF.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * k; c.drawPath(path, p); p.style = Paint.Style.FILL; p.color = 0xFFD7263D.toInt(); c.drawPath(path, p)
            p.color = 0xFF2B3540.toInt(); p.textSize = act.dp(15).toFloat(); c.drawText("%.1f km yurildi".format(java.util.Locale.US, game.distance / 1000), act.dp(14).toFloat(), act.dp(26).toFloat(), p)
            game.nextLight()?.let { (m, st) -> p.color = listOf(0xFF1E9E54.toInt(), 0xFFC98A00.toInt(), 0xFFD7263D.toInt())[st]; c.drawCircle(act.dp(20).toFloat(), act.dp(44).toFloat(), act.dp(6).toFloat(), p); p.color = 0xFF2B3540.toInt(); c.drawText("$m m", act.dp(34).toFloat(), act.dp(49).toFloat(), p) }
        }
    }

    private companion object { const val BG = 0xFFF2F4F6.toInt(); const val PANEL = 0xFFFAFBFC.toInt(); const val BAR = 0xFF14181D.toInt(); const val INK = 0xFF1B232B.toInt(); const val SOFT = 0xFF6B7783.toInt() }
}

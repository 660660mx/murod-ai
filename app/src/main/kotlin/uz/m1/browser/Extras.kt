package uz.m1.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.core.*

/** Ko'rsatkich halqasi. Har qanday oynaning ustki qatlamida chiziladi va teginishni to'smaydi. */
class HandRing(private val r: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var host: View? = null
    private var x = 0f; private var y = 0f; private var press = 0f; private var down = false; private var flashAt = 0L; private var now = 0L

    fun move(root: View, x: Float, y: Float, press: Float, down: Boolean, now: Long) {
        if (host !== root) { detach(); host = root; root.overlay.add(this) }
        this.x = x; this.y = y; this.press = press; this.down = down; this.now = now
        val m = (r * 2.2f).toInt(); setBounds(x.toInt() - m, y.toInt() - m, x.toInt() + m, y.toInt() + m); invalidateSelf()
    }
    fun flash() { flashAt = android.os.SystemClock.uptimeMillis() }
    fun detach() { host?.overlay?.remove(this); host = null }

    override fun draw(c: Canvas) {
        val f = (1 - (now - flashAt) / 260f).coerceIn(0f, 1f)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * .30f; p.color = 0x66000000; c.drawCircle(x, y, r * (1.05f - .45f * press), p)
        p.strokeWidth = r * .18f; p.color = if (down || press > .9f) Palette.amber else Palette.blue; c.drawCircle(x, y, r * (1.05f - .45f * press), p)
        p.style = Paint.Style.FILL; p.alpha = if (down) 255 else 190; c.drawCircle(x, y, r * .20f, p)
        if (f > 0) { p.style = Paint.Style.STROKE; p.strokeWidth = r * .14f; p.color = Palette.amber; p.alpha = (f * 255).toInt(); c.drawCircle(x, y, r * (1f + (1 - f) * 1.1f), p) }
    }
    override fun setAlpha(a: Int) = Unit
    override fun setColorFilter(f: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Havoda yozish uchun yirik klaviatura: o'zbek lotin, kirill, rus va ingliz. */
@SuppressLint("ViewConstructor")
class AirKeyboard(private val s: SpaceScreen) : LinearLayout(s.act) {
    private val act = s.act
    private var page = s.prefs.keyboardPage; private var shift = false; private var digits = false
    val speechTag get() = listOf("uz-UZ", "uz-UZ", "ru-RU", "en-US")[page]

    init { orientation = VERTICAL; background = rounded(0xF71A2029.toInt(), act.dp(18)); setPadding(act.dp(4), act.dp(6), act.dp(4), act.dp(8)); visibility = GONE; isClickable = true }

    fun open() { visibility = VISIBLE; s.palmMenu.visibility = GONE; build() }
    fun close() { visibility = GONE }

    private fun key(t: String, w: Float, color: Int = Palette.raised, f: () -> Unit) = TextView(act).apply {
        text = t; textSize = if (t.length > 2) 13f else 19f; gravity = Gravity.CENTER; setTextColor(Palette.text); background = act.ripple(rounded(color, act.dp(8)), 8)
        setOnClickListener { s.sounds.play(uz.m1.core.games.Sound.CLICK, 0f, .25f); f() }
    } to w

    private fun build() {
        removeAllViews()
        val rows = if (digits) SYMBOLS else PAGES[page]
        for ((n, r) in rows.withIndex()) line(
            (if (n == rows.lastIndex && !digits) listOf(key("⇧", 1.4f, if (shift) 0xFF8A5A1C.toInt() else Palette.surface) { shift = !shift; build() }) else emptyList()) +
                r.split(" ").map { k -> val v = if (shift) k.uppercase() else k; key(v, 1f) { act.typeText(v); if (shift) { shift = false; build() } } } +
                (if (n == rows.lastIndex) listOf(key("⌫", 1.4f, Palette.surface) { act.backspace() }) else emptyList()),
        )
        line(listOf(
            key(if (digits) "ABC" else "123", 1.3f, Palette.surface) { digits = !digits; build() },
            key(listOf("Lot", "Кир", "Рус", "Eng")[page], 1.3f, Palette.surface) { page = (page + 1) % 4; s.prefs.keyboardPage = page; digits = false; build() },
            key("Ovoz", 1.3f, Palette.surface) { s.listen() }, key("bo‘sh joy", 3.6f) { act.typeText(" ") }, key(".", .9f) { act.typeText(".") },
            key("Kiritish", 1.7f, 0xFF8A5A1C.toInt()) { act.enter() }, key("✕", 1f, Palette.surface) { close() },
        ))
    }
    private fun line(k: List<Pair<View, Float>>) = addView(LinearLayout(act).apply { for ((v, w) in k) addView(v, LayoutParams(0, act.dp(if (s.width > s.height) 40 else 52), w).apply { setMargins(act.dp(2), act.dp(2), act.dp(2), act.dp(2)) }) }, LayoutParams(MATCH, WRAP))

    private companion object {
        val PAGES = listOf(
            listOf("q w e r t y u i o p", "a s d f g h j k l ‘", "oʻ gʻ z x c v b n m"),
            listOf("й ў у к е н г ш қ з х", "ф ғ в а п р о л д ж э", "я ч с м и т ь б ю ҳ ъ"),
            listOf("й ц у к е н г ш щ з х", "ф ы в а п р о л д ж э", "я ч с м и т ь б ю ъ ё"),
            listOf("q w e r t y u i o p", "a s d f g h j k l", "z x c v b n m"),
        )
        val SYMBOLS = listOf("1 2 3 4 5 6 7 8 9 0", "@ # \$ % & - + ( ) /", "* \" ' : ; ! ? , _ =")
    }
}

/** Havoda chizish: chiziqlar fazoda qoladi, atrofga qaraganda joyida turadi. */
@SuppressLint("ViewConstructor")
class InkLayer(context: Context, private val s: SpaceScreen) : View(context) {
    private class Stroke(val color: Int) { val p = ArrayList<Vec3>() }
    private val strokes = ArrayList<Stroke>(); private val live = HashMap<Int, Stroke>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    var active = false; set(v) { field = v; live.clear() }
    var color = Palette.amber
    private var view: View3? = null

    fun clear() { strokes.clear(); live.clear(); invalidate() }
    fun undo() { strokes.removeLastOrNull(); invalidate() }

    /** Chimchilab turganda ko'rsatkich ostida chiziq qoladi. */
    fun frame(hands: List<SpaceHand>, st: Map<Int, HandState>, v: View3) {
        view = v
        if (active) for (h in hands) {
            if (st[h.id]?.pinching != true || s.ui.busyHands.any { it == h.id && s.ui.heldBody(it) != null }) { live.remove(h.id); continue }
            val k = live.getOrPut(h.id) { Stroke(color).also { strokes += it; if (strokes.size > 400) strokes.removeAt(0) } }
            if (k.p.isEmpty() || (k.p.last() - h.pinchPoint).length() > .0025f) k.p += h.pinchPoint
        }
        if (strokes.isNotEmpty()) invalidate()
    }
    override fun onDraw(c: Canvas) {
        val v = view ?: return; val path = Path()
        for (k in strokes) {
            path.rewind(); var pen = false; var depth = .5f
            for (q in k.p) { val p = v.project(q); if (p == null) { pen = false; continue }; if (pen) path.lineTo(p.x, p.y) else path.moveTo(p.x, p.y); pen = true; depth = p.z }
            paint.strokeWidth = (v.focal * .0035f / depth).coerceIn(2f, 60f); paint.color = k.color; c.drawPath(path, paint)
        }
    }
}

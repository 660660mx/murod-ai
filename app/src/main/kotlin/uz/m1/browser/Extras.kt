package uz.m1.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View
import uz.m1.core.*

/** Ko'rsatkich halqasi va yonib turgan nishon. Har qanday oynaning ustki qatlamida chiziladi va teginishni to'smaydi. */
class HandRing(private val r: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var host: View? = null
    private var x = 0f; private var y = 0f; private var press = 0f; private var down = false; private var flashAt = 0L; private var now = 0L
    private var quad: FloatArray? = null; private val path = Path()

    fun move(root: View, x: Float, y: Float, press: Float, down: Boolean, now: Long, quad: FloatArray? = null) {
        if (host !== root) { detach(); host = root; root.overlay.add(this) }
        this.x = x; this.y = y; this.press = press; this.down = down; this.now = now; this.quad = quad
        var l = x - r * 2.2f; var t = y - r * 2.2f; var rr = x + r * 2.2f; var b = y + r * 2.2f
        quad?.let { q -> for (i in 0..3) { l = minOf(l, q[i * 2] - r); rr = maxOf(rr, q[i * 2] + r); t = minOf(t, q[i * 2 + 1] - r); b = maxOf(b, q[i * 2 + 1] + r) } }
        setBounds(l.toInt(), t.toInt(), rr.toInt(), b.toInt()); root.invalidate()
    }
    fun flash() { flashAt = android.os.SystemClock.uptimeMillis() }
    /** Qarab turib bosish: 0..1 to'layotgan yoy. */
    var dwell = 0f
    fun detach() { host?.overlay?.remove(this); host = null }

    override fun draw(c: Canvas) {
        val f = (1 - (now - flashAt) / 260f).coerceIn(0f, 1f); val hot = down || press > .9f || f > 0
        quad?.let { q ->
            path.rewind(); path.moveTo(q[0], q[1]); for (i in 1..3) path.lineTo(q[i * 2], q[i * 2 + 1]); path.close()
            p.strokeJoin = Paint.Join.ROUND
            p.style = Paint.Style.FILL; p.color = if (hot) 0x66FFB454 else 0x336FB7FF; c.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = r * (if (hot) .34f else .2f); p.color = if (hot) Palette.amber else Palette.blue; c.drawPath(path, p)
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = r * .30f; p.color = 0x66000000; c.drawCircle(x, y, r * (1.05f - .45f * press), p)
        p.strokeWidth = r * .18f; p.color = if (hot) Palette.amber else Palette.blue; c.drawCircle(x, y, r * (1.05f - .45f * press), p)
        p.style = Paint.Style.FILL; p.alpha = if (down) 255 else 190; c.drawCircle(x, y, r * .20f, p)
        if (dwell > .03f) { p.style = Paint.Style.STROKE; p.strokeWidth = r * .22f; p.color = Palette.amber; c.drawArc(x - r * 1.5f, y - r * 1.5f, x + r * 1.5f, y + r * 1.5f, -90f, 360f * dwell, false, p) }
        if (f > 0) { p.style = Paint.Style.STROKE; p.strokeWidth = r * .14f; p.color = Palette.amber; p.alpha = (f * 255).toInt(); c.drawCircle(x, y, r * (1f + (1 - f) * 1.1f), p) }
    }
    override fun setAlpha(a: Int) = Unit
    override fun setColorFilter(f: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * Havoda yozish klaviaturasi: o'zbek lotin, kirill, rus va ingliz.
 * Ikkala qo'l mustaqil yozadi; qo'l ostidagi tugma kattalashib yonadi va chimchilagan zahoti bosiladi.
 * Chegaraga tushgan bosishni lug'at to'g'ri harfga buradi, tepadagi takliflar so'zni bir bosishda tugatadi.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class AirKeyboard(private val s: SpaceScreen) : View(s.act) {
    private val act = s.act
    private var page = s.prefs.keyboardPage; private var shift = false; private var digits = false
    val speechTag get() = listOf("uz-UZ", "uz-UZ", "ru-RU", "en-US")[page]
    private var keys = emptyList<Key>(); private var words = emptyList<String>()
    private var typing = Typing(Typing.words(page), s.prefs.learned)
    private var word = ""
    private class Hover(var key: Key?, var pressAt: Long, var down: Boolean, var repeatAt: Long) { val path = ArrayList<Pair<Float, Float>>(); var swipe = false; var typed = false; var since = 0L; var dwell = 0f }
    private var tips = emptyList<FingerTaps.Tip>(); private val quiet = HashMap<Int, Long>()
    private val hover = HashMap<Int, Hover>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) }
    private val pad = act.dp(4).toFloat()

    init { background = rounded(0xF2141A22.toInt(), act.dp(18)); visibility = GONE; isClickable = true }

    fun open() {
        visibility = VISIBLE; s.palmMenu.visibility = GONE; word = ""; last = ""; choices = emptyList(); (parent as? android.view.ViewGroup)?.clipChildren = false; s.engine.expectTwo = true; build()
        // Parol maydonida taklif chiqmaydi va hech narsa eslab qolinmaydi.
        secret = false; (act.typeInto ?: act.currentTab.web)?.let { w -> if (act.typeInto != null || act.currentFocus !is android.widget.EditText) Media.secret(w) { secret = it; build() } }
    }
    private var secret = false
    fun close() { if (visibility != VISIBLE) return; visibility = GONE; hover.clear(); tips = emptyList(); act.typeInto = null; s.engine.expectTwo = s.gameView != null }

    private fun rowHeight() = act.dp(if (s.width > s.height) 46 else 62).toFloat()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (rowHeight() * (if (digits) 3.85f else 4.85f) + pad * 2).toInt())
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { if (w > 0) build() }

    private fun build() {
        val rh = rowHeight(); val out = ArrayList<Key>(); val width = width - pad * 2
        requestLayout(); if (width <= 0) return
        fun line(top: Float, list: List<Triple<String, Float, Key.Kind>>, height: Float = rh) {
            val sum = list.sumOf { it.second.toDouble() }.toFloat(); var x = pad
            for ((t, w, k) in list) { val e = x + width * w / sum; out += Key(t, t, x, top, e, top + height, k); x = e }
        }
        words = if (digits || secret) emptyList() else if (word.isEmpty()) choices else typing.suggest(word)
        var y = pad
        // Takliflar qatori doim joyida turadi: tugmalar sakramaydi.
        line(y, List(3) { Triple(words.getOrElse(it) { "" }, 1f, Key.Kind.WORD) } + Triple("✕", .42f, Key.Kind.CLOSE), rh * .85f); y += rh * .85f
        val rows = if (digits) SYMBOLS else PAGES[page]
        for ((n, r) in rows.withIndex()) {
            val l = r.split(" ").map { Triple(if (shift) it.uppercase() else it, 1f, Key.Kind.LETTER) }; val last = n == rows.lastIndex
            line(y, (if (last && !digits) listOf(Triple("⇧", 1.25f, Key.Kind.SHIFT)) else emptyList()) + l + (if (last) listOf(Triple("⌫", 1.35f, Key.Kind.DELETE)) else emptyList())); y += rh
        }
        line(y, listOf(Triple(if (digits) "ABC" else "123", 1.3f, Key.Kind.DIGITS), Triple(listOf("Lot", "Кир", "Рус", "Eng")[page], 1.2f, Key.Kind.LANGUAGE), Triple("Ovoz", 1.2f, Key.Kind.VOICE),
            Triple("bo‘sh joy", 3.4f, Key.Kind.SPACE), Triple(".", .9f, Key.Kind.LETTER), Triple("Kiritish", 1.7f, Key.Kind.ENTER)))
        keys = out; invalidate()
    }

    // ---------- Bosish ----------

    private fun at(x: Float, y: Float, now: Key?): Key? = typing.pick(x, y, keys.filter { it.label.isNotEmpty() }, if (digits || secret) "" else word, now)

    /** Qo'l ko'rsatkichi klaviatura ustida; koordinata shu ko'rinishga nisbatan. Yongan tugma markazini qaytaradi. */
    fun point(hand: Int, x: Float, y: Float, now: Long): Key? {
        val h = hover.getOrPut(hand) { Hover(null, 0, false, 0) }
        if (h.down) {
            h.path += x to y
            val k0 = h.key
            // Chimchilab harflar ustidan surilsa — butun so'z bir harakatda yoziladi.
            if (!h.swipe && k0 != null && k0.kind == Key.Kind.LETTER && !digits && !secret && kotlin.math.hypot(x - h.path[0].first, y - h.path[0].second) > k0.w * 1.15f) { h.swipe = true; if (h.typed) { act.backspace(); word = word.dropLast(k0.value.length); h.typed = false } }
            if (h.swipe) { invalidate(); return k0 }
            // O'chirish tugmasi ushlab turilsa, takrorlanadi.
            if (h.key?.kind == Key.Kind.DELETE && now - h.pressAt > 420 && now - h.repeatAt > 70) { h.repeatAt = now; act.backspace(); word = word.dropLast(1) }
            return h.key
        }
        val k = at(x, y, h.key); if (k !== h.key) { h.key = k; h.since = now; h.dwell = 0f; invalidate() }
        // Qarab turib yozish: qo'l tugma ustida 0,65 soniya tursa, chimchilamasdan bosiladi (ikki marta — yana kuting).
        if (hand >= 0 && s.prefs.dwellType && k != null && k.kind in DWELL && now >= (quiet[hand] ?: 0)) {
            h.dwell = ((now - h.since) / DWELL_MS.toFloat()).coerceIn(0f, 1f); invalidate()
            if (h.dwell >= 1f) { h.since = now + 450; h.dwell = 0f; flash = k; flashAt = now; hit(k) }
        }
        return k
    }
    fun press(hand: Int, now: Long) {
        val h = hover[hand] ?: return; if (h.down || now < (quiet[hand] ?: 0)) return
        quiet[hand] = now + 220; h.down = true; h.pressAt = now; h.repeatAt = now; h.swipe = false; h.path.clear(); val k = h.key; h.typed = k?.kind == Key.Kind.LETTER
        if (k != null) { h.path += k.cx to k.cy; hit(k) }
        invalidate()
    }
    private fun swiped(h: Hover) {
        val l = typing.swipe(h.path, keys); if (l.isEmpty()) { build(); return }
        val up = shift; if (word.isNotEmpty()) { act.typeText(" "); finish() }
        val w = if (up) l[0].replaceFirstChar { it.uppercase() } else l[0]; act.typeText("$w "); shift = false; last = w; choices = l.drop(1); word = ""; s.prefs.learned = if (act.privateNow()) s.prefs.learned else typing.learn(l[0])
        s.sounds.play(uz.m1.core.games.Sound.CLICK, 0f, .3f); build()
    }
    /** Surib yozilgan oxirgi so'z va uning o'rniga taklif qilinadiganlari. */
    private var last = ""; private var choices = emptyList<String>()

    /** Barmoqlar: har biri o'zi turgan tugmani bosadi, pianinodagidek. Koordinatalar shu ko'rinishniki. */
    fun fingers(now: List<FingerTaps.Tip>) { if (now.isNotEmpty() || tips.isNotEmpty()) { tips = now; invalidate() } }
    fun fingerTap(t: FingerTaps.Tip, now: Long) { if (now < (quiet[t.hand] ?: 0)) return; quiet[t.hand] = now + 130; flash = at(t.x, t.y, null); flashAt = now; flash?.let(::hit) }
    private var flash: Key? = null; private var flashAt = 0L
    fun release(hand: Int) { hover[hand]?.let { if (it.down && it.swipe) swiped(it); it.down = false; it.swipe = false; it.path.clear(); invalidate() } }
    fun leave(hand: Int) { if (hover.remove(hand) != null) invalidate() }
    fun tap(x: Float, y: Float) { at(x, y, null)?.let(::hit) }

    private fun hit(k: Key) {
        if (k.kind != Key.Kind.WORD) { choices = emptyList(); last = "" }
        s.sounds.play(uz.m1.core.games.Sound.CLICK, (k.cx / width - .5f), .25f); performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        when (k.kind) {
            Key.Kind.LETTER -> { act.typeText(k.value); if (k.value.all { it.isLetter() || it in "ʻ‘’" }) word += k.value else finish(); if (shift) shift = false }
            Key.Kind.SPACE -> {
                // Avtomatik tuzatish: bitta harf xatosi tuzatiladi, asl so'z takliflar qatorida qoladi (bosilsa qaytadi).
                val typed = word; val fix = if (!secret && !digits && !act.privateNow()) typing.correct(typed) else null
                if (fix != null) { repeat(typed.length) { act.backspace() }; act.typeText("$fix "); word = fix; finish(); last = fix; choices = listOf(typed) } else { act.typeText(" "); finish() }
            }
            Key.Kind.DELETE -> { act.backspace(); word = word.dropLast(1) }
            Key.Kind.ENTER -> { finish(); act.enter() }
            Key.Kind.SHIFT -> shift = !shift
            Key.Kind.DIGITS -> digits = !digits
            Key.Kind.LANGUAGE -> { page = (page + 1) % 4; s.prefs.keyboardPage = page; digits = false; word = ""; typing = Typing(Typing.words(page), s.prefs.learned) }
            Key.Kind.VOICE -> { s.listen(); return }
            Key.Kind.CLOSE -> { close(); return }
            Key.Kind.WORD -> if (word.isEmpty() && last.isNotEmpty()) { repeat(last.length + 1) { act.backspace() }; act.typeText(k.value + " "); choices = choices.filter { it != k.value } + last; last = k.value } else { val same = k.value.commonPrefixWith(word); repeat(word.length - same.length) { act.backspace() }; act.typeText(k.value.drop(same.length) + " "); word = k.value; finish() }
        }
        build()
    }
    private fun finish() { if (word.length > 2 && !secret && !act.privateNow()) s.prefs.learned = typing.learn(word); word = "" }

    /** Oddiy barmoq bilan ham ishlaydi. */
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        val i = e.actionIndex; val id = -1 - e.getPointerId(i); val t = e.eventTime
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_POINTER_DOWN -> { point(id, e.getX(i), e.getY(i), t); press(id, t) }
            android.view.MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) point(-1 - e.getPointerId(k), e.getX(k), e.getY(k), t)
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_POINTER_UP -> { release(id); leave(id) }
            android.view.MotionEvent.ACTION_CANCEL -> hover.keys.filter { it < 0 }.forEach(::leave)
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val lit = if (android.os.SystemClock.uptimeMillis() - flashAt < 140) flash?.label else null
        val hot = (if (lit != null) mapOf(lit to true) else emptyMap()) + hover.values.mapNotNull { h -> h.key?.let { it.label to h.down } }.toMap(); val g = act.dp(2).toFloat()
        // Yongan tugma qo'shnilari ustida, shuning uchun oxirida chiziladi.
        for (pass in 0..1) for (k in keys) {
            if (k.label.isEmpty()) continue
            val on = hot[k.label]; if ((on != null) != (pass == 1)) continue
            val grow = if (on != null && k.w < act.dp(90)) k.w * .13f else 0f
            p.color = when { on == true -> Palette.amber; on == false -> 0xFF3F6E9E.toInt(); k.kind == Key.Kind.ENTER || k.kind == Key.Kind.SHIFT && shift -> 0xFF8A5A1C.toInt(); k.kind == Key.Kind.LETTER || k.kind == Key.Kind.SPACE -> Palette.raised; else -> Palette.surface }
            c.drawRoundRect(k.left + g - grow, k.top + g - grow, k.right - g + grow, k.bottom - g + grow, act.dp(9).toFloat(), act.dp(9).toFloat(), p)
            p.color = if (on == true) 0xFF1A1206.toInt() else Palette.text
            var size = k.h * (if (k.label.length > 2) .27f else .40f) * (1 + (if (on != null) .15f else 0f)); p.textSize = size
            while (p.measureText(k.label) > k.w * .92f && size > 8) { size *= .92f; p.textSize = size }
            c.drawText(k.label, k.cx, k.cy - (p.descent() + p.ascent()) / 2, p)
        }
        // Qarab turib yozish: tugma atrofida to'layotgan halqa.
        p.style = Paint.Style.STROKE; p.strokeWidth = act.dp(3).toFloat(); p.color = Palette.amber
        for (h in hover.values) { val k = h.key ?: continue; if (h.down || h.dwell <= .05f) continue; val r = minOf(k.w, k.h) * .46f; c.drawArc(k.cx - r, k.cy - r, k.cx + r, k.cy + r, -90f, 360f * h.dwell, false, p) }
        p.style = Paint.Style.FILL
        // Surilayotgan iz va barmoq uchlari.
        p.style = Paint.Style.STROKE; p.strokeWidth = act.dp(5).toFloat(); p.strokeCap = Paint.Cap.ROUND; p.color = 0xCCFFB454.toInt()
        for (h in hover.values) if (h.swipe) for (i in 1 until h.path.size) c.drawLine(h.path[i - 1].first, h.path[i - 1].second, h.path[i].first, h.path[i].second, p)
        for (t in tips) { p.strokeWidth = act.dp(2).toFloat(); p.color = if (t.press > .5f) Palette.amber else 0xCC9CD0FF.toInt(); c.drawCircle(t.x, t.y, act.dp(9) * (1 - .45f * t.press), p) }
        p.style = Paint.Style.FILL
        // Yozilayotgan so'z klaviaturaning o'zida ko'rinadi: ko'z maydonga qarab yugurmaydi.
        if (word.isNotEmpty()) { p.textSize = act.dp(17).toFloat(); val w = p.measureText(word); p.color = 0xF2141A22.toInt(); c.drawRoundRect(width / 2f - w / 2 - act.dp(12), -act.dp(30).toFloat(), width / 2f + w / 2 + act.dp(12), act.dp(2).toFloat(), act.dp(10).toFloat(), act.dp(10).toFloat(), p); p.color = Palette.amber; c.drawText(word, width / 2f, -act.dp(9).toFloat(), p) }
    }

    private companion object {
        const val DWELL_MS = 650; val DWELL = setOf(Key.Kind.LETTER, Key.Kind.SPACE, Key.Kind.DELETE, Key.Kind.WORD, Key.Kind.SHIFT, Key.Kind.ENTER)
        val PAGES = listOf(
            listOf("q w e r t y u i o p", "a s d f g h j k l ’", "oʻ gʻ z x c v b n m"),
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
            val at = h.aim ?: h.pinchPoint
            if (k.p.isEmpty() || (k.p.last() - at).length() > .0025f) k.p += at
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

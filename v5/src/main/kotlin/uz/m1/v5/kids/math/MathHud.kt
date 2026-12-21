package uz.m1.v5.kids.math

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * O'yin ustidagi yozuvlar (Canvas): savol kartasi, javoblar nuqtalari, o'yinchilar, maslahat, ogohlantirish va katta xabar.
 * Bosishlarni olmaydi — ostidagi qatlamga o'tkazadi.
 */
class MathHud(ctx: Context) : View(ctx) {
    class Chip(val name: String, val score: String, val color: Int, val active: Boolean)

    var title = ""
    var question = ""
    var turn: String? = null
    /** Har savol natijasi: null — hali, true/false — to'g'ri/xato. */
    var dots: List<Boolean?> = emptyList()
    var current = -1
    var chips: List<Chip> = emptyList()
    var hint: String? = null
    var warn: String? = null
    var center: String? = null
    var centerSub: String? = null
    var centerColor = 0xFFFFFFFF.toInt()
    /** Pastdagi tugmalar egallagan joy (px) — markaziy xabar ularga tegmasin. */
    var bottomReserve = 0
    var showCard = true

    private val d = resources.displayMetrics.density
    private val sp = resources.displayMetrics.scaledDensity
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB9C4D6.toInt(); textSize = 13 * sp; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val tQ = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 21 * sp; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val tTurn = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD25A.toInt(); textSize = 14 * sp; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val tChip = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 13 * sp; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val tHint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B2410.toInt(); textSize = 16 * sp }
    private val tWarn = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 17 * sp; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val tBig = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 30 * sp; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val tSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE6ECF5.toInt(); textSize = 16 * sp }
    private val r = RectF()

    /** Matn joylashuvi keshda: har kadrda qayta hisoblanmaydi (60 Hz da ortiqcha xotira ajratilmasin). */
    private val cache = HashMap<String, StaticLayout>()

    private fun layout(text: String, p: TextPaint, w: Int, center: Boolean = false): StaticLayout {
        val key = "${System.identityHashCode(p)}|${p.color}|$w|$center|$text"
        cache[key]?.let { return it }
        if (cache.size > 48) cache.clear()
        return StaticLayout.Builder.obtain(text, 0, text.length, p, w.coerceAtLeast(10))
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.05f).build()
            .also { cache[key] = it }
    }

    override fun onDraw(c: Canvas) {
        val padL = paddingLeft + 12 * d; val padR = paddingRight + 12 * d
        val w = width - padL - padR
        var y = paddingTop + 10 * d
        if (showCard && (question.isNotEmpty() || title.isNotEmpty())) {
            val inner = (w - 32 * d).toInt()
            val lt = layout(title, tTitle, inner)
            val lq = layout(question, tQ, inner)
            val lturn = turn?.let { layout(it, tTurn, inner) }
            val dotsH = if (dots.isNotEmpty()) 18 * d else 0f
            val h = 14 * d + lt.height + 6 * d + lq.height + (lturn?.let { it.height + 6 * d } ?: 0f) + dotsH + 14 * d
            r.set(padL, y, padL + w, y + h)
            bg.color = 0xE0141B28.toInt(); c.drawRoundRect(r, 20 * d, 20 * d, bg)
            var yy = y + 14 * d
            c.save(); c.translate(padL + 16 * d, yy); lt.draw(c); c.restore(); yy += lt.height + 6 * d
            c.save(); c.translate(padL + 16 * d, yy); lq.draw(c); c.restore(); yy += lq.height
            if (lturn != null) { yy += 6 * d; c.save(); c.translate(padL + 16 * d, yy); lturn.draw(c); c.restore(); yy += lturn.height }
            if (dots.isNotEmpty()) {
                yy += 10 * d
                val step = min(18 * d, (inner) / dots.size.toFloat())
                for ((i, v) in dots.withIndex()) {
                    bg.color = when (v) { true -> 0xFF3DDC97.toInt(); false -> 0xFFFF5D6C.toInt(); null -> if (i == current) 0xFFFFFFFF.toInt() else 0x55FFFFFF }
                    c.drawCircle(padL + 16 * d + step * i + 5 * d, yy + 3 * d, if (i == current) 5 * d else 4 * d, bg)
                }
            }
            y += h + 8 * d
        }
        if (chips.isNotEmpty()) {
            var x = padL
            val ch = 30 * d
            for (chip in chips) {
                val label = "${chip.name}  ${chip.score}"
                val tw = tChip.measureText(label) + 24 * d
                if (x + tw > padL + w) { x = padL; y += ch + 6 * d }
                r.set(x, y, x + tw, y + ch)
                bg.color = if (chip.active) chip.color else 0xCC1B2333.toInt(); c.drawRoundRect(r, ch / 2, ch / 2, bg)
                if (!chip.active) { bg.color = chip.color; c.drawCircle(x + 10 * d, y + ch / 2, 4 * d, bg) }
                c.drawText(label, x + 12 * d + (if (chip.active) 0f else 4 * d), y + ch / 2 + tChip.textSize / 3, tChip)
                x += tw + 6 * d
            }
            y += ch + 8 * d
        }
        hint?.let {
            val l = layout("💡 $it", tHint, (w - 28 * d).toInt())
            r.set(padL, y, padL + w, y + l.height + 20 * d)
            bg.color = 0xF2FFF1BF.toInt(); c.drawRoundRect(r, 16 * d, 16 * d, bg)
            c.save(); c.translate(padL + 14 * d, y + 10 * d); l.draw(c); c.restore()
            y += l.height + 28 * d
        }
        warn?.let {
            val l = layout("⚠️ $it", tWarn, (w - 28 * d).toInt(), true)
            val top = y.coerceAtLeast(height * 0.3f)
            r.set(padL, top, padL + w, top + l.height + 22 * d)
            val pulse = 0.75f + 0.25f * kotlin.math.sin(SystemClock.uptimeMillis() / 140.0).toFloat()
            bg.color = ((pulse * 255).toInt() shl 24) or 0xE5484D; c.drawRoundRect(r, 16 * d, 16 * d, bg)
            c.save(); c.translate(padL + 14 * d, top + 11 * d); l.draw(c); c.restore()
        }
        center?.let { big ->
            tBig.color = centerColor
            val inner = (w - 36 * d).toInt()
            val lb = layout(big, tBig, inner, true)
            val ls = centerSub?.let { layout(it, tSub, inner, true) }
            val h = 20 * d + lb.height + (ls?.let { it.height + 10 * d } ?: 0f) + 20 * d
            val bottom = height - paddingBottom - bottomReserve - 16 * d
            val top = (height * 0.5f - h / 2).coerceAtMost(bottom - h).coerceAtLeast(y)
            r.set(padL, top, padL + w, top + h)
            bg.color = 0xE6101622.toInt(); c.drawRoundRect(r, 22 * d, 22 * d, bg)
            c.save(); c.translate(padL + 18 * d, top + 20 * d); lb.draw(c); c.restore()
            if (ls != null) { c.save(); c.translate(padL + 18 * d, top + 20 * d + lb.height + 10 * d); ls.draw(c); c.restore() }
        }
        if (warn != null) postInvalidateOnAnimation()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?) = false
}

/**
 * Sahnani surib atrofga qarash va bosib tanlash (bosilgan joy koordinatasi bilan). Joystik hududidan tashqaridagi barmoq shu yerga keladi.
 */
class MathTouch(ctx: Context) : View(ctx) {
    var onTap: ((Float, Float) -> Unit)? = null
    var lookEnabled = true
    @Volatile private var dx = 0f
    @Volatile private var dy = 0f
    private var pid = -1
    private var sx = 0f; private var sy = 0f; private var lx = 0f; private var ly = 0f; private var t0 = 0L
    private var moved = false
    private val slop = 10 * resources.displayMetrics.density

    @Synchronized fun takeX(): Float { val v = dx; dx = 0f; return v }
    @Synchronized fun takeY(): Float { val v = dy; dy = 0f; return v }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pid != -1) return true
                val i = e.actionIndex
                pid = e.getPointerId(i); sx = e.getX(i); sy = e.getY(i); lx = sx; ly = sy; t0 = SystemClock.uptimeMillis(); moved = false
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pid); if (i < 0) return true
                val x = e.getX(i); val y = e.getY(i)
                if (!moved && hypot(x - sx, y - sy) > slop) moved = true
                if (moved && lookEnabled) synchronized(this) { dx += x - lx; dy += y - ly }
                lx = x; ly = y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                if (e.getPointerId(i) == pid) {
                    if (!moved && SystemClock.uptimeMillis() - t0 < 450) onTap?.invoke(e.getX(i), e.getY(i))
                    else if (!lookEnabled && abs(e.getX(i) - sx) < slop * 3 && abs(e.getY(i) - sy) < slop * 3) onTap?.invoke(e.getX(i), e.getY(i))
                    pid = -1
                }
            }
            MotionEvent.ACTION_CANCEL -> pid = -1
        }
        return true
    }
}

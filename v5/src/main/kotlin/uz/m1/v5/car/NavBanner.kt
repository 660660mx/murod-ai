package uz.m1.v5.car

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import uz.m1.v5.kernel.car.Arrow
import uz.m1.v5.kernel.car.NavStep
import uz.m1.v5.kernel.car.NavTracker
import uz.m1.v5.kernel.car.UzNav
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * Navigator paneli (haqiqiy navigator ilovalaridagidek): katta burilish belgisi, manevrgacha masofa, ko'cha nomi,
 * undan keyingi manevr ("keyin ↰"), pastda — qolgan vaqt, masofa va yetib borish soati.
 */
class NavBanner(ctx: Context, private val compact: Boolean = false) : View(ctx) {
    var state: NavTracker.State? = null
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; isFakeBoldText = true }
    private val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xDDFFFFFF.toInt() }
    private val path = Path()
    private val r = RectF()

    private val cardH get() = (if (compact) 74 else 92) * d
    private val etaH get() = (if (compact) 30 else 36) * d

    override fun onMeasure(wm: Int, hm: Int) {
        val w = MeasureSpec.getSize(wm)
        setMeasuredDimension(w, (cardH + etaH + 6 * d).toInt())
    }

    override fun onDraw(c: Canvas) {
        val st = state ?: return
        val w = width.toFloat()
        val next = st.next
        // Manevr kartasi
        bg.color = if (st.off > 45) 0xF0B3261E.toInt() else 0xF0176B3A.toInt()
        r.set(0f, 0f, w, cardH); c.drawRoundRect(r, 18 * d, 18 * d, bg)
        val icon = cardH - 18 * d
        drawArrow(c, next?.arrow ?: Arrow.ARRIVE, next, 9 * d + icon / 2, cardH / 2 - 6 * d, icon * 0.78f)
        small.textSize = (if (compact) 13f else 15f) * d; small.isFakeBoldText = true; small.color = Color.WHITE
        small.textAlign = Paint.Align.CENTER
        c.drawText(UzNav.distance(st.toNext), 9 * d + icon / 2, cardH - 8 * d, small)
        small.textAlign = Paint.Align.LEFT; small.isFakeBoldText = false
        val tx = 18 * d + icon
        val tw = w - tx - 12 * d
        val street = next?.name.orEmpty()
        val action = next?.let { UzNav.action(it).substringBefore(" — ") } ?: "Manzilga yetib keldingiz"
        big.textSize = (if (compact) 18f else 22f) * d
        small.textSize = (if (compact) 13f else 15f) * d; small.color = 0xDDFFFFFF.toInt()
        if (street.isNotBlank()) {
            c.drawText(TextUtils.ellipsize(street, big, tw, TextUtils.TruncateAt.END).toString(), tx, cardH * 0.46f, big)
            c.drawText(TextUtils.ellipsize(action, small, tw, TextUtils.TruncateAt.END).toString(), tx, cardH * 0.76f, small)
        } else {
            c.drawText(TextUtils.ellipsize(action, big, tw, TextUtils.TruncateAt.END).toString(), tx, cardH * 0.58f, big)
        }
        if (st.off > 45) {
            small.color = Color.WHITE
            c.drawText("Yo'ldan chiqdingiz — qayta hisoblanmoqda", tx, cardH * 0.93f, small)
        }
        // Keyingi manevr juda yaqin bo'lsa: "keyin" belgisi.
        val after = st.after
        if (after != null && next != null && after.at - next.at < 250 && st.toNext < 400 && after.type != "arrive") {
            val bw = 64 * d; val bh = 30 * d
            r.set(w - bw - 8 * d, cardH - bh - 6 * d, w - 8 * d, cardH - 6 * d)
            bg.color = 0xFF0F4D29.toInt(); c.drawRoundRect(r, 10 * d, 10 * d, bg)
            small.textSize = 11 * d; small.color = Color.WHITE
            c.drawText("keyin", r.left + 6 * d, r.centerY() + 4 * d, small)
            drawArrow(c, after.arrow, after, r.right - 15 * d, r.centerY(), bh * 0.7f)
        }
        // Yetib borish qatori
        val y0 = cardH + 6 * d
        bg.color = 0xEE10151C.toInt()
        r.set(0f, y0, w, y0 + etaH); c.drawRoundRect(r, 14 * d, 14 * d, bg)
        val cal = Calendar.getInstance().apply { add(Calendar.SECOND, st.remainingSec.toInt()) }
        val eta = String.format(java.util.Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        small.textSize = (if (compact) 13f else 15f) * d
        small.isFakeBoldText = true; small.color = 0xFF7EE2A8.toInt()
        val mins = UzNav.duration(st.remainingSec)
        c.drawText(mins, 12 * d, y0 + etaH * 0.66f, small)
        val mw = small.measureText(mins)
        small.isFakeBoldText = false; small.color = 0xDDFFFFFF.toInt()
        c.drawText("  ·  ${UzNav.distance(st.remaining)}  ·  yetib borish $eta", 12 * d + mw, y0 + etaH * 0.66f, small)
    }

    /** Burilish belgisi: [cx],[cy] markaz, [s] o'lcham. */
    private fun drawArrow(c: Canvas, a: Arrow, step: NavStep?, cx: Float, cy: Float, s: Float) {
        ink.strokeWidth = s * 0.13f
        val h = s / 2
        path.reset()
        fun head(x: Float, y: Float, ang: Float) {
            // ang: 0 — yuqoriga, musbat — soat mili bo'yicha (gradus).
            val rad = Math.toRadians(ang.toDouble())
            val dx = sin(rad).toFloat(); val dy = -cos(rad).toFloat()
            val px = -dy; val py = dx
            val l = s * 0.26f; val wd = s * 0.2f
            val t = Path()
            t.moveTo(x + dx * l * 0.55f, y + dy * l * 0.55f)
            t.lineTo(x - dx * l * 0.45f + px * wd, y - dy * l * 0.45f + py * wd)
            t.lineTo(x - dx * l * 0.45f - px * wd, y - dy * l * 0.45f - py * wd)
            t.close()
            c.drawPath(t, fill)
        }
        fun turn(deg: Float) {
            val rad = Math.toRadians(deg.toDouble())
            val ex = cx + sin(rad).toFloat() * h * 0.75f; val ey = cy - h * 0.1f - cos(rad).toFloat() * h * 0.75f
            path.moveTo(cx, cy + h); path.lineTo(cx, cy - h * 0.1f); path.lineTo(ex, ey)
            c.drawPath(path, ink)
            head(ex, ey, deg)
        }
        when (a) {
            Arrow.DEPART, Arrow.STRAIGHT -> { path.moveTo(cx, cy + h); path.lineTo(cx, cy - h * 0.6f); c.drawPath(path, ink); head(cx, cy - h * 0.62f, 0f) }
            Arrow.SLIGHT_RIGHT -> turn(40f)
            Arrow.RIGHT -> turn(90f)
            Arrow.SHARP_RIGHT -> turn(135f)
            Arrow.SLIGHT_LEFT -> turn(-40f)
            Arrow.LEFT -> turn(-90f)
            Arrow.SHARP_LEFT -> turn(-135f)
            Arrow.UTURN -> {
                path.moveTo(cx + h * 0.35f, cy + h); path.lineTo(cx + h * 0.35f, cy - h * 0.25f)
                path.arcTo(RectF(cx - h * 0.35f, cy - h * 0.95f, cx + h * 0.35f, cy - h * 0.25f + h * 0.45f), 0f, -180f)
                path.lineTo(cx - h * 0.35f, cy + h * 0.25f)
                c.drawPath(path, ink); head(cx - h * 0.35f, cy + h * 0.3f, 180f)
            }
            Arrow.ROUNDABOUT -> {
                val rr = h * 0.38f; val oy = cy - h * 0.15f
                c.drawCircle(cx, oy, rr, ink)
                path.moveTo(cx, cy + h); path.lineTo(cx, oy + rr); c.drawPath(path, ink)
                // Chiqish: modifikatorga qarab (odatda o'ngga-yuqoriga).
                val deg = when (step?.modifier) { "left", "sharp left" -> -90f; "slight left" -> -45f; "straight" -> 0f; "sharp right" -> 135f; "right" -> 90f; else -> 45f }
                val rad = Math.toRadians(deg.toDouble())
                val sx = cx + sin(rad).toFloat() * rr; val sy = oy - cos(rad).toFloat() * rr
                val ex = cx + sin(rad).toFloat() * h * 0.92f; val ey = oy - cos(rad).toFloat() * h * 0.92f
                path.reset(); path.moveTo(sx, sy); path.lineTo(ex, ey); c.drawPath(path, ink)
                head(ex, ey, deg)
                step?.exit?.takeIf { it > 0 }?.let { small.textSize = s * 0.26f; small.textAlign = Paint.Align.CENTER; small.color = Color.WHITE; c.drawText("$it", cx, oy + s * 0.09f, small); small.textAlign = Paint.Align.LEFT }
            }
            Arrow.ARRIVE -> {
                // Manzil belgisi
                fill.color = Color.WHITE
                c.drawCircle(cx, cy - h * 0.25f, h * 0.45f, fill)
                path.moveTo(cx - h * 0.36f, cy - h * 0.05f); path.lineTo(cx + h * 0.36f, cy - h * 0.05f); path.lineTo(cx, cy + h * 0.8f); path.close()
                c.drawPath(path, fill)
                fill.color = 0xFF176B3A.toInt(); c.drawCircle(cx, cy - h * 0.25f, h * 0.18f, fill); fill.color = Color.WHITE
            }
        }
    }

    companion object {
        /** Ro'yxatlar uchun qisqa belgi. */
        fun glyph(a: Arrow) = when (a) {
            Arrow.DEPART, Arrow.STRAIGHT -> "↑"; Arrow.SLIGHT_RIGHT -> "↗"; Arrow.RIGHT -> "↱"; Arrow.SHARP_RIGHT -> "↘"
            Arrow.SLIGHT_LEFT -> "↖"; Arrow.LEFT -> "↰"; Arrow.SHARP_LEFT -> "↙"; Arrow.UTURN -> "↶"; Arrow.ROUNDABOUT -> "⟳"; Arrow.ARRIVE -> "🏁"
        }
    }
}

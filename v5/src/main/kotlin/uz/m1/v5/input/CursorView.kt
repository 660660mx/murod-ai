package uz.m1.v5.input

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import uz.m1.v5.kernel.HandIdx
import uz.m1.v5.kernel.Vec2
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp

/**
 * Qo'l kursori va ekrandagi qo'l tasviri.
 *
 * Qo'l tasviri haqiqiy kuzatilgan 21 nuqtadan chiziladi (qo'lning shakli, barmoqlar bukilishi
 * aynan foydalanuvchinikidek) va kursor nuqtasiga bog'lanadi: ko'rsatkich va bosh barmoq orasidagi
 * nuqta doim kursor halqasida turadi. Shu bilan qo'l qayerda ekanini va bosish qayerga tushishini
 * ko'z bilan ko'rish mumkin.
 *
 * Halqa barmoqlar yaqinlashgan sari to'lib boradi. Teginishlarni ushlamaydi.
 */
class CursorView(context: Context) : View(context) {
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(2.5f); color = 0xE6FFFFFF.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(3.5f); strokeCap = Paint.Cap.ROUND; color = Palette.accent }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.accent }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val skinOut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = 0x66000000
    }
    private val skin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val palm = Paint(Paint.ANTI_ALIAS_FLAG)
    private val palmOut = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; color = 0x66000000 }
    private val nail = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }
    private val oval = RectF()
    private val path = Path()
    private var pos: Vec2? = null
    private var progress = 0f
    private var down = false
    private val r = context.dp(16f)

    /** Qo'l nuqtalari ekran px da (x0,y0,x1,y1…), 21 ta; null = qo'l chizilmaydi. */
    private var hand: FloatArray? = null
    private var handScale = 1f

    init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun show(p: Vec2?, pinchProgress: Float, isDown: Boolean) {
        pos = p; progress = pinchProgress; down = isDown
        invalidate()
    }

    /** [pts] — 42 ta son (ekran px), [scale] — kaft kengligi px da (chiziq qalinligi shunga qarab). */
    fun showHand(pts: FloatArray?, scale: Float) {
        hand = pts; handScale = scale
    }

    fun hide() { if (pos != null || hand != null) { pos = null; hand = null; invalidate() } }

    override fun onDraw(c: Canvas) {
        val p = pos ?: return
        hand?.let { drawHand(c, it) }
        val rr = if (down) r * 0.7f else r * (1f - 0.2f * progress)
        c.drawCircle(p.x, p.y + context.dp(1.5f), rr + context.dp(2f), shadow)
        c.drawCircle(p.x, p.y, rr, ring)
        if (down) {
            c.drawCircle(p.x, p.y, rr - context.dp(2f), dot)
        } else {
            if (progress > 0.02f) {
                oval.set(p.x - rr, p.y - rr, p.x + rr, p.y + rr)
                c.drawArc(oval, -90f, 360f * progress, false, arc)
            }
            c.drawCircle(p.x, p.y, context.dp(2.5f), dot)
        }
    }

    private fun drawHand(c: Canvas, q: FloatArray) {
        // Barmoq qalinligi kaft kengligiga mutanosib: qo'l kameraga yaqinlashsa tasvir ham yo'g'onlashadi.
        val w = (handScale * 0.2f).coerceIn(context.dp(7f), context.dp(26f))
        val tone = if (down) 0xD9FFD7B0.toInt() else 0xB3F2C9A5.toInt()
        skin.color = tone; palm.color = tone
        skin.strokeWidth = w; skinOut.strokeWidth = w + context.dp(2.5f)
        palmOut.strokeWidth = context.dp(2.5f)

        // Kaft: bilak va barmoq asoslaridan ko'pburchak.
        path.reset()
        val palmIdx = intArrayOf(HandIdx.WRIST, HandIdx.THUMB_CMC, HandIdx.INDEX_MCP, HandIdx.MIDDLE_MCP, HandIdx.RING_MCP, HandIdx.PINKY_MCP)
        path.moveTo(q[palmIdx[0] * 2], q[palmIdx[0] * 2 + 1])
        for (k in 1 until palmIdx.size) path.lineTo(q[palmIdx[k] * 2], q[palmIdx[k] * 2 + 1])
        path.close()
        c.drawPath(path, palmOut)

        // Barmoqlar: avval kontur (soya), keyin teri — barmoqlar bir-birining ustida tabiiy ko'rinadi.
        for (pass in 0..1) {
            val paint = if (pass == 0) skinOut else skin
            for (f in HandIdx.FINGERS) {
                path.reset()
                path.moveTo(q[f[0] * 2], q[f[0] * 2 + 1])
                for (k in 1 until f.size) path.lineTo(q[f[k] * 2], q[f[k] * 2 + 1])
                c.drawPath(path, paint)
            }
            if (pass == 0) {
                path.reset()
                path.moveTo(q[palmIdx[0] * 2], q[palmIdx[0] * 2 + 1])
                for (k in 1 until palmIdx.size) path.lineTo(q[palmIdx[k] * 2], q[palmIdx[k] * 2 + 1])
                path.close()
                c.drawPath(path, palm)
            }
        }
        // Tirnoqlar: barmoq uchida kichik yorug' nuqta, uchlari qayerdaligi aniq ko'rinsin.
        for (f in HandIdx.FINGERS) {
            val t = f[f.size - 1]
            c.drawCircle(q[t * 2], q[t * 2 + 1], w * 0.28f, nail)
        }
    }
}

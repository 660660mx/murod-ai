package uz.m1.v5.input

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import uz.m1.v5.kernel.Vec2
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp

/**
 * Qo'l kursori. Halqa barmoqlar yaqinlashgan sari to'lib boradi: foydalanuvchi bosish
 * qachon sodir bo'lishini oldindan ko'radi. Bosilganda halqa kichrayib to'q rangga kiradi.
 * Faqat kerakli joy qayta chiziladi; teginishlarni ushlamaydi.
 */
class CursorView(context: Context) : View(context) {
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(2.5f); color = 0xE6FFFFFF.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(3.5f); strokeCap = Paint.Cap.ROUND; color = Palette.accent }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.accent }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val oval = RectF()
    private var pos: Vec2? = null
    private var progress = 0f
    private var down = false
    private val r = context.dp(16f)

    init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun show(p: Vec2?, pinchProgress: Float, isDown: Boolean) {
        if (p == pos && pinchProgress == progress && isDown == down) return
        pos = p; progress = pinchProgress; down = isDown
        invalidate()
    }

    fun hide() { if (pos != null) { pos = null; invalidate() } }

    override fun onDraw(c: Canvas) {
        val p = pos ?: return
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
}

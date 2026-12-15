package uz.m1.browser

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import uz.m1.core.Lm
import uz.m1.core.Side

/** Aniqlangan 21 nuqtani kamera tasviri ustiga chizadi. */
class HandOverlay(context: Context) : View(context) {
    private var frame: HandFrame? = null
    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val joint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val xs = FloatArray(Lm.COUNT)
    private val ys = FloatArray(Lm.COUNT)

    fun show(f: HandFrame?) { frame = f; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val f = frame ?: return
        if (f.hands.isEmpty()) return
        // Kamera oqimi to'xtab qolsa, qo'l eski joyida osilib qolmaydi.
        val age = SystemClock.uptimeMillis() - f.receivedAt
        if (age > STALE_MS) { frame = null; return }
        postInvalidateDelayed(STALE_MS - age + 1)

        // PreviewView FILL_CENTER bilan bir xil joylashuv.
        val h = maxOf(height.toFloat(), width / f.aspect)
        val w = h * f.aspect
        val left = (width - w) / 2
        val top = (height - h) / 2
        val unit = minOf(width, height) / 100f
        for (hand in f.hands) {
            for (i in 0 until Lm.COUNT) {
                val p = hand.points[i]
                xs[i] = left + (if (f.mirrored) 1f - p.x else p.x) * w
                ys[i] = top + p.y * h
            }
            bone.color = if (hand.side == Side.LEFT) Palette.blue else Palette.amber
            bone.strokeWidth = unit * 1.4f
            for ((a, b) in Lm.BONES) canvas.drawLine(xs[a], ys[a], xs[b], ys[b], bone)
            for (i in 0 until Lm.COUNT) {
                val r = unit * if (i in Lm.TIPS) 2.4f else 1.5f
                joint.color = Palette.bg
                canvas.drawCircle(xs[i], ys[i], r + unit * 0.5f, joint)
                joint.color = if (i in Lm.TIPS) Palette.text else bone.color
                canvas.drawCircle(xs[i], ys[i], r, joint)
            }
        }
    }

    private companion object { const val STALE_MS = 300L }
}

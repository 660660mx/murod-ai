package uz.m1.browser

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.TextView

/** Androiddagi oddiy ko'rinishlarni 3D tekislikka joylashtiruvchi qatlam (o'yin panellari uchun). */
class PanelLayer(context: Context) : ViewGroup(context) {
    private val places = HashMap<View, Matrix>()
    init { setWillNotDraw(false); clipChildren = false }
    fun place(v: View, m: FloatArray?) { if (m == null) places.remove(v) else places[v] = Matrix().apply { setValues(m) }; invalidate() }
    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); for (i in 0 until childCount) getChildAt(i).let { c -> c.measure(MeasureSpec.makeMeasureSpec(c.layoutParams.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(c.layoutParams.height, MeasureSpec.EXACTLY)) } }
    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) { for (i in 0 until childCount) getChildAt(i).let { it.layout(0, 0, it.measuredWidth, it.measuredHeight) } }
    override fun dispatchDraw(c: Canvas) { for (i in 0 until childCount) { val v = getChildAt(i); val m = places[v] ?: continue; c.save(); c.concat(m); drawChild(c, v, drawingTime); c.restore() } }
    override fun dispatchTouchEvent(e: MotionEvent) = false // barmoq va qo'lni GameView uzatadi
}

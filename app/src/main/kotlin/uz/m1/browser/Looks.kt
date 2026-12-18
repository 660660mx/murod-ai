package uz.m1.browser

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import uz.m1.core.Reality

/**
 * AIRTE X: oddiy (ARCore'siz) kamera foniga uslub beradi. Android 13+ da to'liq GPU shader (AGSL),
 * eskiroq telefonlarda esa rang matritsasi bilan yaqin ko'rinish; qolgan uslublar u yerda tabiiy ko'rinadi.
 */
class Looks(private val view: View) {
    var style = 0; private set
    private var shader: Any? = null
    private var start = System.nanoTime()
    private val tick = object : Runnable { override fun run() { if (!Reality.styles[style].moving || view.visibility != View.VISIBLE) return; apply(); view.postOnAnimationDelayed(this, 50) } }
    /** Shu telefonda bu uslub to'liq ishlaydimi. */
    fun full(i: Int) = i == 0 || Build.VERSION.SDK_INT >= 33 || Reality.styles[i].matrix != null

    fun set(i: Int) {
        style = i.coerceIn(0, Reality.styles.size - 1); view.removeCallbacks(tick); apply()
        if (Reality.styles[style].moving) view.postOnAnimation(tick)
    }
    private fun apply() {
        val w = view.width.coerceAtLeast(1).toFloat(); val h = view.height.coerceAtLeast(1).toFloat()
        if (Build.VERSION.SDK_INT >= 33) {
            if (style == 0) { view.setRenderEffect(null); return }
            val s = (shader as? RuntimeShader) ?: runCatching { RuntimeShader(Reality.AGSL) }.getOrNull()?.also { shader = it } ?: return fallback()
            s.setIntUniform("uStyle", style); s.setFloatUniform("uSize", w, h); s.setFloatUniform("uTime", (System.nanoTime() - start) / 1e9f)
            view.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "img"))
        } else fallback()
    }
    private fun fallback() {
        val m = Reality.styles[style].matrix
        if (m == null) { view.setLayerType(View.LAYER_TYPE_NONE, null); return }
        view.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(m)) })
    }
}

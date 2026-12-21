package uz.m1.v5.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import uz.m1.v5.kernel.car.LatLon
import uz.m1.v5.kernel.car.NavRoute
import uz.m1.v5.kernel.car.TileMath
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/**
 * Haqiqiy xarita (OpenStreetMap plitkalari): joyingiz (GPS yoki o'yindagi mashina) ko'k nuqta va yo'nalish strelkasi bilan,
 * yo'l (ko'k chiziq, o'tilgani kulrang), manzil belgisi. Surish, ikki barmoq bilan kattalashtirish, ikki marta bosish,
 * uzoq bosib manzil tanlash. Navigatsiyada xarita harakat yo'nalishi bo'yicha buriladi (yo'nalish — yuqoriga).
 */
class RealMapView(ctx: Context, private val tiles: TileCache, val mini: Boolean = false) : View(ctx) {
    var zoom = if (mini) 16.0 else 15.5
    var center = LatLon(41.3111, 69.2797)
    var follow = true
    /** Navigatsiya: xarita harakat yo'nalishiga buriladi. */
    var headingUp = false
    var me: LatLon? = null
    var meHeading = Float.NaN
    var meAccuracy = 0f
    var meIsCar = true
    var route: NavRoute? = null
    var routeAlong = 0.0
    var dest: LatLon? = null
    var onUserMove: (() -> Unit)? = null
    var onLongPress: ((LatLon) -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF333333.toInt(); textSize = 9 * resources.displayMetrics.density }
    private val path = Path()
    private val src = Rect(); private val dst = RectF()

    private val onTile: () -> Unit = { invalidate() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); tiles.listeners += onTile }
    override fun onDetachedFromWindow() { tiles.listeners -= onTile; super.onDetachedFromWindow() }

    private var zi = 16; private var sc = 1.0; private var cx = 0.0; private var cy = 0.0; private var ax = 0f; private var ay = 0f; private var rot = 0f

    private fun frame() {
        zi = floor(zoom).toInt().coerceIn(2, 19)
        sc = 2.0.pow(zoom - zi)
        val c = if (follow) me ?: center else center
        cx = TileMath.x(c.lon, zi.toDouble()); cy = TileMath.y(c.lat, zi.toDouble())
        rot = if (headingUp && follow && !meHeading.isNaN()) meHeading else 0f
        ax = width / 2f; ay = height * (if (rot != 0f) 0.68f else 0.5f)
    }

    /** Geografik nuqta → ekran. */
    fun toScreen(ll: LatLon, out: FloatArray) {
        val x = (TileMath.x(ll.lon, zi.toDouble()) - cx) * sc; val y = (TileMath.y(ll.lat, zi.toDouble()) - cy) * sc
        val r = Math.toRadians(-rot.toDouble()); val c = cos(r); val s = sin(r)
        out[0] = (ax + x * c - y * s).toFloat(); out[1] = (ay + x * s + y * c).toFloat()
    }

    private fun fromScreen(sx: Float, sy: Float): LatLon {
        val x = (sx - ax).toDouble(); val y = (sy - ay).toDouble()
        val r = Math.toRadians(rot.toDouble()); val c = cos(r); val s = sin(r)
        val wx = (x * c - y * s) / sc + cx; val wy = (x * s + y * c) / sc + cy
        return LatLon(TileMath.lat(wy, zi.toDouble()), TileMath.lon(wx, zi.toDouble()))
    }

    override fun onDraw(c: Canvas) {
        frame()
        c.drawColor(0xFFE8E4DC.toInt())
        c.save()
        c.translate(ax, ay); c.rotate(-rot); c.scale(sc.toFloat(), sc.toFloat())
        val r = hypot(width.toDouble(), height.toDouble()) / sc
        val tx0 = floor((cx - r) / 256).toInt(); val tx1 = floor((cx + r) / 256).toInt()
        val ty0 = floor((cy - r) / 256).toInt(); val ty1 = floor((cy + r) / 256).toInt()
        val n = 1 shl zi
        var missing = 0
        for (ty in ty0..ty1) {
            if (ty < 0 || ty >= n) continue
            for (tx in tx0..tx1) {
                val left = (tx * 256 - cx).toFloat(); val top = (ty * 256 - cy).toFloat()
                dst.set(left, top, left + 256.5f, top + 256.5f)
                val b = tiles.get(zi, tx, ty)
                if (b != null) { c.drawBitmap(b, null, dst, p); continue }
                missing++
                val f = tiles.fallback(zi, tx, ty)
                if (f != null) {
                    val s = 256 / f.sub
                    src.set(f.ox * s, f.oy * s, (f.ox + 1) * s, (f.oy + 1) * s)
                    c.drawBitmap(f.bmp, src, dst, p)
                } else {
                    line.color = 0x22000000; line.strokeWidth = 1f
                    c.drawRect(dst, line)
                }
            }
        }
        // Yo'l: o'tilgani kulrang, qolgani ko'k (oq hoshiya bilan).
        route?.let { rt ->
            val z = zi.toDouble()
            val k = 1f / sc.toFloat()
            fun build(from: Int, to: Int) {
                path.reset()
                for (i in from..to) {
                    val x = (TileMath.x(rt.pts[i].lon, z) - cx).toFloat(); val y = (TileMath.y(rt.pts[i].lat, z) - cy).toFloat()
                    if (i == from) path.moveTo(x, y) else path.lineTo(x, y)
                }
            }
            var split = rt.cum.indexOfFirst { it > routeAlong }.let { if (it < 0) rt.pts.size - 1 else it }
            split = split.coerceIn(1, rt.pts.size - 1)
            build(0, split)
            line.color = 0xAA8A94A6.toInt(); line.strokeWidth = (if (mini) 5f else 7f) * d * k; c.drawPath(path, line)
            build(split - 1, rt.pts.size - 1)
            line.color = Color.WHITE; line.strokeWidth = (if (mini) 8f else 11f) * d * k; c.drawPath(path, line)
            line.color = 0xFF1A73E8.toInt(); line.strokeWidth = (if (mini) 5f else 7f) * d * k; c.drawPath(path, line)
        }
        c.restore()
        val o = FloatArray(2)
        dest?.let { ll ->
            toScreen(ll, o)
            p.color = 0xFFD93025.toInt(); c.drawCircle(o[0], o[1] - 14 * d, 9 * d, p)
            path.reset(); path.moveTo(o[0] - 7 * d, o[1] - 10 * d); path.lineTo(o[0] + 7 * d, o[1] - 10 * d); path.lineTo(o[0], o[1]); path.close(); c.drawPath(path, p)
            p.color = Color.WHITE; c.drawCircle(o[0], o[1] - 14 * d, 3.5f * d, p)
        }
        me?.let { ll ->
            toScreen(ll, o)
            val mpp = TileMath.metersPerPx(ll.lat, zoom)
            if (!meIsCar && meAccuracy > 0f) {
                p.color = 0x221A73E8; c.drawCircle(o[0], o[1], (meAccuracy / mpp).toFloat().coerceIn(10 * d, 400 * d), p)
            }
            if (!meHeading.isNaN()) {
                // Yo'nalish strelkasi (xarita burilgan bo'lsa — yuqoriga).
                c.save(); c.translate(o[0], o[1]); c.rotate(meHeading - rot)
                path.reset(); path.moveTo(0f, -15 * d); path.lineTo(9 * d, 9 * d); path.lineTo(0f, 4 * d); path.lineTo(-9 * d, 9 * d); path.close()
                p.color = Color.WHITE; c.scale(1.25f, 1.25f); c.drawPath(path, p); c.scale(0.8f, 0.8f)
                p.color = 0xFF1A73E8.toInt(); c.drawPath(path, p)
                c.restore()
            } else {
                p.color = Color.WHITE; c.drawCircle(o[0], o[1], 9 * d, p)
                p.color = 0xFF1A73E8.toInt(); c.drawCircle(o[0], o[1], 6.5f * d, p)
            }
        }
        if (mini) {
            txt.textAlign = Paint.Align.RIGHT
            c.drawText("© OSM", width - 4 * d, height - 4 * d, txt)
        } else {
            txt.textAlign = Paint.Align.RIGHT
            p.color = 0xB3FFFFFF.toInt(); val tw = txt.measureText(ATTR)
            c.drawRect(width - tw - 8 * d, height - 14 * d, width.toFloat(), height.toFloat(), p)
            c.drawText(ATTR, width - 4 * d, height - 4 * d, txt)
            if (missing > 0 && tiles.offline) { txt.textAlign = Paint.Align.LEFT; c.drawText("Internet yo'q: xaritaning bir qismi ko'rinmaydi", 6 * d, height - 4 * d, txt) }
        }
    }

    // ---------- Imo-ishoralar ----------

    private val scale = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(det: ScaleGestureDetector): Boolean {
            zoom = (zoom + ln(det.scaleFactor.toDouble()) / ln(2.0)).coerceIn(3.0, 19.0)
            invalidate(); return true
        }
    })
    private val gest = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (mini) return false
            frame()
            if (follow) { center = me ?: center; follow = false; onUserMove?.invoke() }
            frame()
            center = fromScreen(ax + dx, ay + dy)
            invalidate(); return true
        }
        override fun onDoubleTap(e: MotionEvent): Boolean { if (mini) return false; zoom = (zoom + 1).coerceAtMost(19.0); invalidate(); return true }
        override fun onLongPress(e: MotionEvent) { if (!mini) { frame(); onLongPress?.invoke(fromScreen(e.x, e.y)) } }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (mini) return super.onTouchEvent(e)
        scale.onTouchEvent(e)
        if (!scale.isInProgress) gest.onTouchEvent(e)
        return true
    }

    fun recenter() { follow = true; invalidate() }

    companion object { const val ATTR = "© OpenStreetMap hissadorlari" }
}

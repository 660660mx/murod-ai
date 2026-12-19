package uz.m1.v5.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.RoadKind
import uz.m1.v5.kernel.car.Route
import kotlin.math.cos
import kotlin.math.sin

/**
 * Toshkent xaritasi (OSM ma'lumoti). Ikki rejim: kichik xarita (mashina yo'nalishida aylanadi) va katta xarita
 * (shimol tepada, barmoq bilan surish/kattalashtirish, bosib manzil tanlash).
 */
class MapView(ctx: Context, private val city: CityData, val mini: Boolean) : View(ctx) {
    var carX = 0f; var carZ = 0f; var carYaw = 0f
    var route: Route? = null
    var others: List<Pair<Float, Float>> = emptyList()
    var onPick: ((Float, Float) -> Unit)? = null
    /** Metrga piksel. */
    var scale = if (mini) 0.55f else 0.35f
    var centerX = 0f; var centerZ = 0f
    var follow = true

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val f = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val roads = HashSet<Int>(); private val blds = HashSet<Int>()

    private val scaler = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(det: ScaleGestureDetector): Boolean { scale = (scale * det.scaleFactor).coerceIn(0.03f, 4f); invalidate(); return true }
    })
    private var lx = 0f; private var ly = 0f; private var moved = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (mini) return false
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y; moved = false }
            MotionEvent.ACTION_MOVE -> if (!scaler.isInProgress && e.pointerCount == 1) {
                val dx = e.x - lx; val dy = e.y - ly
                if (moved || dx * dx + dy * dy > 100) { moved = true; follow = false; centerX -= dx / scale; centerZ -= dy / scale; lx = e.x; ly = e.y; invalidate() }
            }
            MotionEvent.ACTION_UP -> if (!moved && e.pointerCount == 1) {
                val (cx, cz) = center()
                onPick?.invoke(cx + (e.x - width / 2f) / scale, cz + (e.y - height / 2f) / scale)
            }
        }
        return true
    }

    private fun center() = if (follow) carX to carZ else centerX to centerZ

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val (cx, cz) = center()
        if (follow) { centerX = cx; centerZ = cz }
        f.color = 0xEE1B222C.toInt()
        if (mini) c.drawCircle(w / 2, h / 2, w / 2, f) else c.drawRect(0f, 0f, w, h, f)
        c.save()
        if (mini) { path.reset(); path.addCircle(w / 2, h / 2, w / 2 - 2 * d, Path.Direction.CW); c.clipPath(path) }
        c.translate(w / 2, h / 2)
        val rot = if (mini) -Math.toDegrees(carYaw.toDouble()).toFloat() else 0f
        c.rotate(rot)
        c.scale(scale, scale)
        c.translate(-cx, -cz)
        val ext = (if (mini) w * 0.75f else maxOf(w, h) * 0.75f) / scale
        // Binolar (kattalashtirilganda)
        if (scale > 0.25f) {
            blds.clear(); city.buildingsIn(cx - ext, cz - ext, cx + ext, cz + ext, blds)
            f.color = 0xFF2E3846.toInt()
            for (i in blds) {
                val b = city.buildings[i]
                path.reset(); path.moveTo(b.xs[0], b.zs[0]); for (k in 1 until b.xs.size) path.lineTo(b.xs[k], b.zs[k]); path.close()
                c.drawPath(path, f)
            }
        }
        roads.clear(); city.roadsIn(cx - ext, cz - ext, cx + ext, cz + ext, roads)
        for (pass in 0..1) for (ri in roads) {
            val r = city.roads[ri]
            if (r.kind == RoadKind.RAIL || (r.kind == RoadKind.FOOT && scale < 0.4f) || (r.kind >= RoadKind.SERVICE && scale < 0.12f)) continue
            val wpx = maxOf(r.width, 1.5f / scale)
            p.strokeWidth = if (pass == 0) wpx + 2f / scale else wpx
            p.color = if (pass == 0) 0xFF0E1218.toInt() else when (r.kind) { 0, 1 -> 0xFFE8C46A.toInt(); 2, 3 -> 0xFFD6D9DE.toInt(); RoadKind.FOOT -> 0xFF5B6573.toInt(); else -> 0xFF9AA3AF.toInt() }
            path.reset(); path.moveTo(r.xs[0], r.zs[0]); for (k in 1 until r.xs.size) path.lineTo(r.xs[k], r.zs[k])
            c.drawPath(path, p)
        }
        route?.let { rt ->
            p.color = 0xFF2F8CFF.toInt(); p.strokeWidth = 6f / scale
            path.reset(); path.moveTo(rt.xs[0], rt.zs[0]); for (k in 1 until rt.xs.size) path.lineTo(rt.xs[k], rt.zs[k])
            c.drawPath(path, p)
            f.color = 0xFFFF5D6C.toInt(); c.drawCircle(rt.xs.last(), rt.zs.last(), 8f / scale, f)
        }
        f.color = 0xFFFFC24B.toInt()
        for ((ox, oz) in others) c.drawCircle(ox, oz, 4f / scale, f)
        // Mashhur joylar nomi
        c.restore()
        if (!mini) {
            t.textSize = 12 * d
            for (l in city.landmarks) {
                val sx = w / 2 + (l.x - cx) * scale; val sy = h / 2 + (l.z - cz) * scale
                if (sx in 0f..w && sy in 0f..h) { f.color = 0xFF4DA3FF.toInt(); c.drawCircle(sx, sy, 5 * d, f); t.color = Color.WHITE; c.drawText(city.name(l.name), sx, sy - 9 * d, t) }
            }
        }
        // Mashina belgisi
        c.save()
        val mx = w / 2 + if (follow) 0f else (carX - cx) * scale
        val my = h / 2 + if (follow) 0f else (carZ - cz) * scale
        c.translate(mx, my)
        if (!mini) c.rotate(Math.toDegrees(carYaw.toDouble()).toFloat())
        path.reset(); path.moveTo(0f, -10 * d); path.lineTo(7 * d, 8 * d); path.lineTo(0f, 4 * d); path.lineTo(-7 * d, 8 * d); path.close()
        f.color = 0xFF3DDC97.toInt(); c.drawPath(path, f)
        c.restore()
        if (mini) {
            // Shimol belgisi
            val a = -carYaw
            t.textSize = 11 * d; t.color = 0xFFFF5D6C.toInt()
            c.drawText("N", w / 2 + sin(a) * (w / 2 - 10 * d), h / 2 - cos(a) * (h / 2 - 10 * d) + 4 * d, t)
        } else {
            t.textSize = 10 * d; t.color = 0xAAFFFFFF.toInt(); t.textAlign = Paint.Align.RIGHT
            c.drawText("© OpenStreetMap hissadorlari (ODbL)", w - 6 * d, h - 6 * d, t)
            t.textAlign = Paint.Align.CENTER
        }
    }
}

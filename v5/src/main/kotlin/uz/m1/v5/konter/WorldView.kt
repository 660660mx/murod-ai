package uz.m1.v5.konter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Actor
import uz.m1.v5.kernel.konter.Box
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.Team
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** O'yindagi qisqa effekt: o'q izi, olov, portlash. */
class Fx(val kind: Int, val a: Vec3, val b: Vec3, val start: Long, val dur: Long)

/**
 * O'yin dunyosi kamera tasviri ustida: yashiklar, nuqtalar, bomba, o'yinchilar, effektlar.
 * Hammasi chuqurlik bo'yicha tartiblanadi (uzoqdagi avval), yaqin tekislikda kesiladi.
 */
class WorldView(ctx: Context) : View(ctx) {
    var game: KonterGame? = null
    var me: String = ""
    var view = Mat.identity()
    var proj = Mat.identity()
    val deaths = HashMap<String, Long>()
    val fx = ArrayList<Fx>()
    var showPersons: List<Person> = emptyList()
    private val walkPhase = HashMap<String, Float>()
    private val lastPos = HashMap<String, Pair<Float, Float>>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val path = Path()
    private var vp = Mat.identity()
    private val o = FloatArray(3)
    private var focal = 1f

    private abstract inner class Drawable(val depth: Float) { abstract fun draw(c: Canvas) }

    override fun onDraw(c: Canvas) {
        val g = game ?: return
        val w = width.toFloat(); val h = height.toFloat()
        vp = Mat.mul(proj, view)
        focal = proj[5] * h / 2
        val cam = Mat.cameraPos(view)
        val now = System.currentTimeMillis()
        val items = ArrayList<Drawable>()

        // Pol: nuqtalar va chegaralar (har doim eng ostida).
        for (s in g.map.sites) floorRing(c, s.x, s.z, s.r, 0x66FFC24B, 0xCCFFC24B.toInt(), s.name)
        if (g.phase == KonterGame.Phase.BUY) {
            val home = g.actors[me]?.let { a -> if (a.team == g.homeTeam) g.map.homeSpawns[0] else g.map.farSpawns[0] }
            home?.let { floorRing(c, it.first, it.second, 3f, 0x2244D07B, 0x8844D07B.toInt(), null) }
        }
        floorRect(c, g.map.minX, g.map.minZ, g.map.maxX, g.map.maxZ, 0x55FFFFFF)

        for (b in g.map.boxes) items += object : Drawable(cam.dist(Vec3(b.cx, b.h / 2, b.cz))) { override fun draw(c: Canvas) = drawBox(c, b, cam) }
        if (g.bombPlanted) items += object : Drawable(cam.dist(Vec3(g.bombX, 0.1f, g.bombZ))) {
            override fun draw(c: Canvas) {
                val blink = (now / 250) % 2 == 0L
                drawBox(c, Box(g.bombX - 0.18f, g.bombZ - 0.12f, g.bombX + 0.18f, g.bombZ + 0.12f, 0.14f), cam, if (blink) 0xFFD32F2F.toInt() else 0xFF5D2A2A.toInt())
            }
        }
        for (a in g.actors.values) {
            if (a.id == me) continue
            val died = deaths[a.id]
            if (!a.alive && (died == null || now - died > 6000)) continue
            items += object : Drawable(cam.dist(Vec3(a.x, 1f, a.z))) { override fun draw(c: Canvas) = drawActor(c, a, now, died) }
        }
        for (gr in g.grenades) items += object : Drawable(cam.dist(Vec3(gr.x, gr.y, gr.z))) {
            override fun draw(c: Canvas) {
                if (!Mat.project(vp, view, Vec3(gr.x, gr.y, gr.z), w, h, o)) return
                fill.color = 0xFF2E3B2E.toInt(); c.drawCircle(o[0], o[1], (0.07f * focal / o[2]).coerceAtLeast(3f), fill)
            }
        }
        items.sortByDescending { it.depth }
        for (it in items) it.draw(c)

        // Effektlar ustida.
        val itf = fx.iterator()
        while (itf.hasNext()) {
            val f = itf.next()
            val k = (now - f.start).toFloat() / f.dur
            if (k >= 1f) { itf.remove(); continue }
            when (f.kind) {
                0 -> { // o'q izi
                    val okA = Mat.project(vp, view, f.a, w, h, o); val ax = o[0]; val ay = o[1]
                    val okB = Mat.project(vp, view, f.b, w, h, o)
                    if (okA && okB) { line.color = Color.argb((200 * (1 - k)).toInt(), 255, 230, 140); line.strokeWidth = 3f; c.drawLine(ax, ay, o[0], o[1], line) }
                }
                1 -> if (Mat.project(vp, view, f.a, w, h, o)) { // og'iz olovi
                    val r = (0.18f * focal / o[2]).coerceIn(4f, 60f) * (1 - k * 0.5f)
                    fill.color = Color.argb((255 * (1 - k)).toInt(), 255, 210, 90); c.drawCircle(o[0], o[1], r, fill)
                    fill.color = Color.argb((255 * (1 - k)).toInt(), 255, 255, 220); c.drawCircle(o[0], o[1], r * 0.45f, fill)
                }
                2, 3 -> if (Mat.project(vp, view, f.a, w, h, o)) { // portlash
                    val big = f.kind == 3
                    val r = ((if (big) 4.5f else 2.2f) * focal / o[2]) * (0.3f + k * 0.9f)
                    fill.color = Color.argb((230 * (1 - k)).toInt(), 255, (150 + 80 * (1 - k)).toInt(), 40); c.drawCircle(o[0], o[1], r, fill)
                    fill.color = Color.argb((160 * (1 - k)).toInt(), 60, 60, 60); c.drawCircle(o[0], o[1] - r * 0.4f * k, r * 0.7f * k, fill)
                }
            }
        }
        // Topilgan haqiqiy odamlar (belgi rangi bilan ramka).
        for (p in showPersons) {
            line.strokeWidth = 4f
            line.color = p.marker?.rgb ?: 0x88FFFFFF.toInt()
            c.drawRoundRect(p.left, p.top, p.right, p.bottom, 16f, 16f, line)
            p.marker?.let { m ->
                val owner = g.actors.values.firstOrNull { it.marker == m && it.id != me }
                if (owner != null) {
                    text.textSize = 34f; text.color = m.rgb
                    c.drawText(owner.name + if (!owner.alive) " ✝" else "", (p.left + p.right) / 2, p.top - 10f, text)
                }
            }
        }
        if (fx.isNotEmpty() || g.phase == KonterGame.Phase.LIVE) postInvalidateOnAnimation()
    }

    // ---------- Pol ----------

    private fun floorRing(c: Canvas, x: Float, z: Float, r: Float, fillColor: Int, edge: Int, label: String?) {
        val pts = ArrayList<Vec3>()
        for (i in 0 until 40) { val a = i * 2 * Math.PI.toFloat() / 40; pts += Vec3(x + cos(a) * r, 0.01f, z + sin(a) * r) }
        if (poly(pts)) {
            fill.color = fillColor; c.drawPath(path, fill)
            line.color = edge; line.strokeWidth = 4f; c.drawPath(path, line)
        }
        if (label != null && Mat.project(vp, view, Vec3(x, 0.02f, z), width.toFloat(), height.toFloat(), o)) {
            text.textSize = (1.4f * focal / o[2]).coerceIn(18f, 120f); text.color = edge
            c.drawText(label, o[0], o[1] + text.textSize / 3, text)
        }
    }

    private fun floorRect(c: Canvas, x0: Float, z0: Float, x1: Float, z1: Float, color: Int) {
        line.color = color; line.strokeWidth = 3f
        val corners = listOf(Vec3(x0, 0f, z0), Vec3(x1, 0f, z0), Vec3(x1, 0f, z1), Vec3(x0, 0f, z1))
        for (i in 0..3) seg(c, corners[i], corners[(i + 1) % 4])
    }

    /** Kesma: yaqin tekislik orqasidagi qismi kesiladi. */
    private fun seg(c: Canvas, a0: Vec3, b0: Vec3) {
        var a = a0; var b = b0
        val za = camZ(a); val zb = camZ(b)
        val near = -0.1f
        if (za > near && zb > near) return
        if (za > near) a = a + (b - a) * ((za - near) / (za - zb))
        if (zb > near) b = b + (a - b) * ((zb - near) / (zb - za))
        val w = width.toFloat(); val h = height.toFloat()
        if (!Mat.project(vp, view, a, w, h, o)) return
        val ax = o[0]; val ay = o[1]
        if (!Mat.project(vp, view, b, w, h, o)) return
        c.drawLine(ax, ay, o[0], o[1], line)
    }

    private fun camZ(p: Vec3) = view[2] * p.x + view[6] * p.y + view[10] * p.z + view[14]

    /** Ko'pburchakni yaqin tekislikda kesib, [path] ga proyeksiya qiladi. */
    private fun poly(pts: List<Vec3>): Boolean {
        val near = -0.1f
        val clipped = ArrayList<Vec3>(pts.size + 4)
        for (i in pts.indices) {
            val a = pts[i]; val b = pts[(i + 1) % pts.size]
            val za = camZ(a); val zb = camZ(b)
            val ina = za <= near; val inb = zb <= near
            if (ina) clipped += a
            if (ina != inb) clipped += a + (b - a) * ((za - near) / (za - zb))
        }
        if (clipped.size < 3) return false
        path.reset()
        val w = width.toFloat(); val h = height.toFloat()
        for ((i, p) in clipped.withIndex()) {
            if (!Mat.project(vp, view, p, w, h, o)) return false
            if (i == 0) path.moveTo(o[0], o[1]) else path.lineTo(o[0], o[1])
        }
        path.close()
        return true
    }

    // ---------- Yashik ----------

    private fun drawBox(c: Canvas, b: Box, cam: Vec3, base: Int = 0) {
        val tall = b.h > 1.5f
        val col = if (base != 0) base else if (tall) 0xFF8A8F98.toInt() else 0xFFB07A3E.toInt()
        // Faqat kameraga qaragan yuzlar.
        val faces = ArrayList<Pair<List<Vec3>, Float>>()
        if (cam.y > b.h) faces += listOf(Vec3(b.x0, b.h, b.z0), Vec3(b.x1, b.h, b.z0), Vec3(b.x1, b.h, b.z1), Vec3(b.x0, b.h, b.z1)) to 1.15f
        if (cam.z > b.z1) faces += listOf(Vec3(b.x0, 0f, b.z1), Vec3(b.x1, 0f, b.z1), Vec3(b.x1, b.h, b.z1), Vec3(b.x0, b.h, b.z1)) to 0.95f
        if (cam.z < b.z0) faces += listOf(Vec3(b.x0, 0f, b.z0), Vec3(b.x1, 0f, b.z0), Vec3(b.x1, b.h, b.z0), Vec3(b.x0, b.h, b.z0)) to 0.8f
        if (cam.x > b.x1) faces += listOf(Vec3(b.x1, 0f, b.z0), Vec3(b.x1, 0f, b.z1), Vec3(b.x1, b.h, b.z1), Vec3(b.x1, b.h, b.z0)) to 0.7f
        if (cam.x < b.x0) faces += listOf(Vec3(b.x0, 0f, b.z0), Vec3(b.x0, 0f, b.z1), Vec3(b.x0, b.h, b.z1), Vec3(b.x0, b.h, b.z0)) to 0.85f
        for ((f, shade) in faces) {
            if (!poly(f)) continue
            fill.color = shadeColor(col, shade); c.drawPath(path, fill)
            line.color = shadeColor(col, 0.45f); line.strokeWidth = 2.5f; c.drawPath(path, line)
            if (!tall && base == 0 && shade < 1.1f) {
                // Yashik taxtalari: diagonal.
                line.strokeWidth = 2f
                seg(c, f[0], f[2])
            }
        }
    }

    private fun shadeColor(c: Int, k: Float) = Color.rgb(
        (Color.red(c) * k).toInt().coerceIn(0, 255), (Color.green(c) * k).toInt().coerceIn(0, 255), (Color.blue(c) * k).toInt().coerceIn(0, 255))

    // ---------- O'yinchi ----------

    private fun drawActor(c: Canvas, a: Actor, now: Long, died: Long?) {
        val (px, pz) = lastPos[a.id] ?: (a.x to a.z)
        val moved = kotlin.math.hypot(a.x - px, a.z - pz)
        lastPos[a.id] = a.x to a.z
        val ph = (walkPhase[a.id] ?: 0f) + moved * 3.2f
        walkPhase[a.id] = ph
        val swing = sin(ph) * min(1f, moved * 20f + 0.15f) * 0.28f
        val dead = !a.alive
        val fall = if (dead && died != null) min(1f, (now - died) / 450f) else 0f
        val alpha = if (dead && died != null) (1f - ((now - died - 3500) / 2500f).coerceIn(0f, 1f)) else 1f
        val cy = cos(a.yaw); val sy = sin(a.yaw)
        // Mahalliy (o'ng, yuqori, oldinga) → dunyo. Yiqilganda orqaga ag'dariladi.
        fun P(lx: Float, ly0: Float, lf0: Float): Vec3 {
            val ly = ly0 * (1 - fall) + (lf0 * 0.2f + 0.12f) * fall
            val lf = lf0 * (1 - fall) - ly0 * fall
            return Vec3(a.x + cy * lx - sy * lf, ly, a.z - sy * lx - cy * lf)
        }
        val cr = a.crouch
        val hip = if (cr) 0.6f else 0.92f; val chest = if (cr) 0.95f else 1.32f; val head = a.headY
        val team = if (a.team == Team.T) 0xFFC8873A.toInt() else 0xFF3F72C9.toInt()
        val dark = shadeColor(team, 0.55f)
        val skin = 0xFFE2B48C.toInt()
        val w = width.toFloat(); val h = height.toFloat()
        fun limb(p1: Vec3, p2: Vec3, thick: Float, color: Int) {
            if (!Mat.project(vp, view, p1, w, h, o)) return
            val x1 = o[0]; val y1 = o[1]; val d = o[2]
            if (!Mat.project(vp, view, p2, w, h, o)) return
            line.color = color; line.alpha = (255 * alpha).toInt()
            line.strokeWidth = (thick * focal / d).coerceAtLeast(1.5f)
            c.drawLine(x1, y1, o[0], o[1], line)
        }
        val kneeL = P(-0.12f, hip * 0.5f, swing * 0.5f + if (cr) 0.25f else 0f)
        val kneeR = P(0.12f, hip * 0.5f, -swing * 0.5f + if (cr) 0.25f else 0f)
        limb(P(-0.11f, hip, 0f), kneeL, 0.15f, dark); limb(kneeL, P(-0.12f, 0.05f, swing), 0.13f, dark)
        limb(P(0.11f, hip, 0f), kneeR, 0.15f, dark); limb(kneeR, P(0.12f, 0.05f, -swing), 0.13f, dark)
        limb(P(0f, hip, 0f), P(0f, chest, 0.02f), 0.34f, team)                   // gavda
        limb(P(-0.2f, chest, 0f), P(-0.08f, chest - 0.12f, 0.36f), 0.1f, team)   // qo'llar oldinga (qurol)
        limb(P(0.2f, chest, 0f), P(0.06f, chest - 0.1f, 0.3f), 0.1f, team)
        limb(P(0.02f, chest - 0.08f, 0.15f), P(0.02f, chest - 0.06f, if (a.current.ordinal >= 2) 0.85f else 0.5f), 0.06f, 0xFF222222.toInt()) // qurol
        limb(P(0f, chest + 0.06f, 0f), P(0f, head - 0.1f, 0f), 0.1f, skin)       // bo'yin
        val hp = P(0f, head, 0f)
        if (Mat.project(vp, view, hp, w, h, o)) {
            val r = 0.13f * focal / o[2]
            fill.color = skin; fill.alpha = (255 * alpha).toInt(); c.drawCircle(o[0], o[1], r, fill)
            fill.color = dark; fill.alpha = (255 * alpha).toInt()
            c.drawArc(o[0] - r * 1.05f, o[1] - r * 1.1f, o[0] + r * 1.05f, o[1] + r * 0.4f, 180f, 180f, true, fill)  // dubulg'a
            fill.alpha = 255
            val myTeam = game?.actors?.get(me)?.team
            if (!dead && a.team == myTeam) {
                text.textSize = (0.22f * focal / o[2]).coerceIn(22f, 44f); text.color = Color.WHITE
                text.setShadowLayer(4f, 0f, 1f, Color.BLACK)
                c.drawText(a.name, o[0], o[1] - r * 1.6f, text)
                text.clearShadowLayer()
            }
        }
        line.alpha = 255
    }
}

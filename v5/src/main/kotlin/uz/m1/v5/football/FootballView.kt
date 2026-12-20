package uz.m1.v5.football

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.football.FootballGame
import uz.m1.v5.kernel.football.Player
import uz.m1.v5.kernel.konter.Mat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Futbol sahnasi kamera tasviri ustida: pol chiziqlari, darvozalar va to'r, darvozabon, o'yinchilar, konuslar, to'p va soyasi.
 * Hammasi haqiqiy o'lchamda (metr) va kamera holatiga qarab proyeksiya qilinadi.
 */
class FootballView(ctx: Context) : View(ctx) {
    var game: FootballGame? = null
    var me = ""
    var view = Mat.identity()
    var proj = Mat.identity()
    var canKick = false
    /** Oxirgi topilgan oyoq harakati (ekran px), diagnostika uchun. */
    var footX = Float.NaN; var footY = Float.NaN
    var safeTop = 0; var safeBottom = 0
    var status = ""
    var hint = ""
    /** Bir telefonda navbat bilan o'ynashda tepadagi yozuv (kim navbatda, hisob). */
    var hudTitle: String? = null

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.WHITE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val o = FloatArray(3); private val o2 = FloatArray(3)
    private var vp = Mat.identity()
    private val path = Path()
    private var banner = ""; private var bannerColor = Color.WHITE; private var bannerUntil = 0L

    fun say(s: String, color: Int = Color.WHITE, ms: Long = 1800) { banner = s; bannerColor = color; bannerUntil = System.currentTimeMillis() + ms }

    private fun focalPx() = proj[5] * height / 2f

    private fun p(x: Float, y: Float, z: Float, out: FloatArray = o) = Mat.project(vp, view, Vec3(x, y, z), width.toFloat(), height.toFloat(), out)

    /** Kesma: ikki uchi ham kamera oldida bo'lsa chiziladi; uzun kesmalar bo'laklanadi (perspektiva to'g'ri). */
    private fun seg(c: Canvas, a: Vec3, b: Vec3, widthM: Float, color: Int, steps: Int = 1) {
        line.color = color
        for (i in 0 until steps) {
            val t0 = i.toFloat() / steps; val t1 = (i + 1f) / steps
            val ax = a.x + (b.x - a.x) * t0; val ay = a.y + (b.y - a.y) * t0; val az = a.z + (b.z - a.z) * t0
            val bx = a.x + (b.x - a.x) * t1; val by = a.y + (b.y - a.y) * t1; val bz = a.z + (b.z - a.z) * t1
            if (!p(ax, ay, az, o) || !p(bx, by, bz, o2)) continue
            val depth = (o[2] + o2[2]) / 2
            line.strokeWidth = (widthM * focalPx() / depth.coerceAtLeast(0.2f)).coerceIn(1f, 40f * d)
            c.drawLine(o[0], o[1], o2[0], o2[1], line)
        }
    }

    override fun onDraw(c: Canvas) {
        val g = game ?: return
        val f = g.field
        vp = Mat.mul(proj, view)
        val cam = Mat.cameraPos(view)
        val lc = 0xB4FFFFFF.toInt()
        val lw = 0.05f
        // Maydon qoplamasi (yarim shaffof yashil) — maydon chegarasini sezish uchun.
        val corners = listOf(Vec3(-f.halfW, 0f, -f.halfL), Vec3(f.halfW, 0f, -f.halfL), Vec3(f.halfW, 0f, f.halfL), Vec3(-f.halfW, 0f, f.halfL))
        // Chiziqlar
        val st = 12
        for (i in 0..3) seg(c, corners[i], corners[(i + 1) % 4], lw, lc, st)
        if (g.mode != FootballGame.Mode.DRILL) {
            seg(c, Vec3(-f.halfW, 0f, 0f), Vec3(f.halfW, 0f, 0f), lw, lc, st)
            val cr = min(f.halfW * 0.45f, 3f)
            for (i in 0 until 32) {
                val a0 = i * 2 * PI.toFloat() / 32; val a1 = (i + 1) * 2 * PI.toFloat() / 32
                seg(c, Vec3(cos(a0) * cr, 0f, sin(a0) * cr), Vec3(cos(a1) * cr, 0f, sin(a1) * cr), lw, lc)
            }
            // Jarima maydonchalari
            for (side in 0..1) {
                val gz = if (side == 0) -f.halfL else f.halfL; val dz = if (side == 0) 1f else -1f
                val bw = f.goalHalfW * 2.2f; val bd = min(f.spot * 0.8f, f.halfL * 0.35f)
                seg(c, Vec3(-bw, 0f, gz), Vec3(-bw, 0f, gz + dz * bd), lw, lc, 4)
                seg(c, Vec3(bw, 0f, gz), Vec3(bw, 0f, gz + dz * bd), lw, lc, 4)
                seg(c, Vec3(-bw, 0f, gz + dz * bd), Vec3(bw, 0f, gz + dz * bd), lw, lc, 6)
                // penalti nuqtasi
                if (p(0f, 0f, gz + dz * f.spot)) { fill.color = lc; c.drawCircle(o[0], o[1], (0.07f * focalPx() / o[2].coerceAtLeast(0.2f)).coerceIn(2f, 20f * d), fill) }
            }
        }

        // Chuqurlik bo'yicha tartiblangan narsalar
        val items = ArrayList<Pair<Float, (Canvas) -> Unit>>()
        val goals = when (g.mode) { FootballGame.Mode.PENALTY -> listOf(0); FootballGame.Mode.DRILL -> emptyList(); else -> listOf(0, 1) }
        for (side in goals) {
            val gz = if (side == 0) -f.halfL else f.halfL
            items += cam.dist(Vec3(0f, f.goalH / 2, gz)) to { cv -> drawGoal(cv, side) }
        }
        for (k in g.keepers) {
            val gz = if (k.side == 0) -f.halfL + 0.12f else f.halfL - 0.12f
            items += cam.dist(Vec3(k.x, 0.8f, gz)) to { cv -> drawKeeper(cv, k.span(f), k.height(f), gz, k.dive) }
        }
        for (pl in g.players.values) if (pl.id != me) items += cam.dist(Vec3(pl.x, 0.9f, pl.z)) to { cv -> drawPlayer(cv, pl) }
        if (g.mode == FootballGame.Mode.DRILL) {
            val cc = cos(g.gateYaw); val ss = sin(g.gateYaw)
            for (sgn in floatArrayOf(-1f, 1f)) {
                val cx = g.gateX + cc * g.gateHalf * sgn; val cz = g.gateZ + ss * g.gateHalf * sgn
                items += cam.dist(Vec3(cx, 0.2f, cz)) to { cv -> drawCone(cv, cx, cz) }
            }
        }
        val b = g.ball
        items += cam.dist(Vec3(b.x, b.y, b.z)) to { cv -> drawBall(cv, g) }
        items.sortByDescending { it.first }
        for ((_, fn) in items) fn(c)

        // To'p ko'rinmasa — chetda ko'rsatkich
        if (!p(b.x, b.y, b.z) || o[0] < 0 || o[0] > width || o[1] < 0 || o[1] > height) arrowTo(c, Vec3(b.x, b.y, b.z), 0xFFFFFFFF.toInt())
        if (g.mode == FootballGame.Mode.DRILL && (!p(g.gateX, 0.2f, g.gateZ) || o[0] !in 0f..width.toFloat())) arrowTo(c, Vec3(g.gateX, 0.2f, g.gateZ), 0xFFFF9800.toInt())

        hud(c, g)
        postInvalidateOnAnimation()
    }

    private fun drawGoal(c: Canvas, side: Int) {
        val f = game!!.field
        val gz = if (side == 0) -f.halfL else f.halfL
        val back = if (side == 0) gz - 0.6f else gz + 0.6f
        val w = f.goalHalfW; val h = f.goalH
        val net = 0x66FFFFFF
        // To'r: orqa devor va yonlar
        for (i in 0..8) { val x = -w + 2 * w * i / 8; seg(c, Vec3(x, h, gz), Vec3(x, 0f, back), 0.01f, net) }
        for (j in 0..4) { val t = j / 4f; seg(c, Vec3(-w, h * (1 - t), gz + (back - gz) * t), Vec3(w, h * (1 - t), gz + (back - gz) * t), 0.01f, net, 4) }
        for (sx in floatArrayOf(-w, w)) for (j in 0..3) { val t = j / 3f; seg(c, Vec3(sx, h * t, gz), Vec3(sx, 0f, back - (back - gz) * (1 - t) * 0f), 0.01f, net) }
        // Ustunlar va to'sin
        val post = Color.WHITE
        seg(c, Vec3(-w, 0f, gz), Vec3(-w, h, gz), 0.1f, post)
        seg(c, Vec3(w, 0f, gz), Vec3(w, h, gz), 0.1f, post)
        seg(c, Vec3(-w, h, gz), Vec3(w, h, gz), 0.1f, post, 4)
    }

    private fun quad(c: Canvas, pts: List<Vec3>, color: Int) {
        path.reset()
        for ((i, q) in pts.withIndex()) { if (!p(q.x, q.y, q.z)) return; if (i == 0) path.moveTo(o[0], o[1]) else path.lineTo(o[0], o[1]) }
        path.close(); fill.color = color; fill.shader = null; c.drawPath(path, fill)
    }

    private fun drawKeeper(c: Canvas, span: Pair<Float, Float>, h: Float, z: Float, dive: Float) {
        val (lo, hi) = span
        val mid = (lo + hi) / 2
        if (dive == 0f) {
            // Tik turgan: tana, qo'llar yon tomonga
            quad(c, listOf(Vec3(mid - 0.12f * (hi - lo) * 2, 0f, z), Vec3(mid + 0.12f * (hi - lo) * 2, 0f, z), Vec3(mid + 0.2f * (hi - lo), h * 0.82f, z), Vec3(mid - 0.2f * (hi - lo), h * 0.82f, z)), 0xEEFF8F00.toInt())
            quad(c, listOf(Vec3(lo, h * 0.7f, z), Vec3(hi, h * 0.7f, z), Vec3(hi, h * 0.62f, z), Vec3(lo, h * 0.62f, z)), 0xEEFF8F00.toInt())
            if (p(mid, h * 0.91f, z)) { fill.color = 0xFFFFCC80.toInt(); c.drawCircle(o[0], o[1], (h * 0.09f * focalPx() / o[2].coerceAtLeast(0.2f)), fill) }
        } else {
            // Sakrash: yotiq tana
            val y0 = h * 0.15f; val y1 = h * 0.45f
            quad(c, listOf(Vec3(lo, y0, z), Vec3(hi, y0, z), Vec3(hi, y1, z), Vec3(lo, y1, z)), 0xEEFF8F00.toInt())
            val hx = if (dive > 0) hi else lo
            if (p(hx, (y0 + y1) / 2, z)) { fill.color = 0xFFFFCC80.toInt(); c.drawCircle(o[0], o[1], (h * 0.08f * focalPx() / o[2].coerceAtLeast(0.2f)), fill) }
        }
    }

    private fun drawPlayer(c: Canvas, pl: Player) {
        val color = if (pl.team == 0) 0xEE2979FF.toInt() else 0xEEE53935.toInt()
        val hgt = 1.7f
        if (!p(pl.x, 0f, pl.z, o) || !p(pl.x, hgt, pl.z, o2)) return
        val hPx = o[1] - o2[1]
        val wPx = hPx * 0.26f
        fill.shader = null; fill.color = 0x55000000
        c.drawOval(o[0] - wPx, o[1] - wPx * 0.25f, o[0] + wPx, o[1] + wPx * 0.25f, fill)
        fill.color = color
        c.drawRoundRect(o[0] - wPx / 2, o2[1] + hPx * 0.14f, o[0] + wPx / 2, o[1], wPx / 2, wPx / 2, fill)
        fill.color = 0xFFFFCC80.toInt(); c.drawCircle(o2[0], o2[1] + hPx * 0.07f, hPx * 0.07f, fill)
        text.textSize = (14 * d).coerceAtMost(hPx * 0.18f).coerceAtLeast(10 * d); text.color = Color.WHITE
        c.drawText(pl.name + if (pl.bot) " 🤖" else "", o2[0], o2[1] - 6 * d, text)
    }

    private fun drawCone(c: Canvas, x: Float, z: Float) {
        if (!p(x, 0f, z, o) || !p(x, 0.32f, z, o2)) return
        val hPx = o[1] - o2[1]; val w = hPx * 0.45f
        path.reset(); path.moveTo(o2[0], o2[1]); path.lineTo(o[0] + w, o[1]); path.lineTo(o[0] - w, o[1]); path.close()
        fill.shader = null; fill.color = 0xFFFF6D00.toInt(); c.drawPath(path, fill)
        fill.color = Color.WHITE; c.drawRect(o[0] - w * 0.55f, o[1] - hPx * 0.5f, o[0] + w * 0.55f, o[1] - hPx * 0.38f, fill)
    }

    private fun drawBall(c: Canvas, g: FootballGame) {
        val b = g.ball; val r = g.field.ballR
        // Soya
        if (p(b.x, 0f, b.z)) {
            val sr = r * focalPx() / o[2].coerceAtLeast(0.15f) * (1f / (1f + b.y))
            fill.shader = null; fill.color = Color.argb((110 / (1 + b.y * 2)).toInt(), 0, 0, 0)
            c.drawOval(o[0] - sr * 1.1f, o[1] - sr * 0.4f, o[0] + sr * 1.1f, o[1] + sr * 0.4f, fill)
        }
        if (!p(b.x, b.y, b.z)) return
        val rp = (r * focalPx() / o[2].coerceAtLeast(0.15f)).coerceAtLeast(2f)
        val cx = o[0]; val cy = o[1]
        if (canKick) { line.color = 0xCC3DDC97.toInt(); line.strokeWidth = 3 * d; c.drawCircle(cx, cy, rp * 1.6f, line) }
        fill.shader = RadialGradient(cx - rp * 0.35f, cy - rp * 0.4f, rp * 1.4f, intArrayOf(Color.WHITE, 0xFFE0E0E0.toInt(), 0xFF8A8A8A.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, rp, fill)
        fill.shader = null
        // Naqsh: aylanish bilan siljiydigan qora beshburchaklar.
        fill.color = 0xFF222222.toInt()
        c.save(); path.reset(); path.addCircle(cx, cy, rp, Path.Direction.CW); c.clipPath(path)
        val ang = b.spinA
        val dirS = atan2(-b.spinX, b.spinZ) // ekrandagi taxminiy yo'nalish
        for (k in 0 until 6) {
            val ph = ang + k * (PI.toFloat() / 3)
            val along = sin(ph); val vis = cos(ph)
            if (vis < -0.2f) continue
            val side = ((k % 3) - 1) * 0.55f
            val px = cx + (cos(dirS) * along + -sin(dirS) * side) * rp * 0.8f
            val py = cy + (sin(dirS) * along + cos(dirS) * side) * rp * 0.8f
            pent(c, px, py, rp * 0.28f * (0.6f + 0.4f * abs(vis)))
        }
        c.restore()
    }

    private fun pent(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        for (i in 0 until 5) { val a = -PI.toFloat() / 2 + i * 2 * PI.toFloat() / 5; val px = x + cos(a) * s; val py = y + sin(a) * s; if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
        path.close(); c.drawPath(path, fill)
    }

    private fun arrowTo(c: Canvas, target: Vec3, color: Int) {
        // Kamera fazosida yo'nalish → ekran chetidagi o'q.
        val dx = target.x - Mat.cameraPos(view).x; val dy = target.y - Mat.cameraPos(view).y; val dz = target.z - Mat.cameraPos(view).z
        val rx = view[0] * dx + view[4] * dy + view[8] * dz
        val ry = view[1] * dx + view[5] * dy + view[9] * dz
        val a = atan2(-ry, rx)
        val cx = width / 2f; val cy = height / 2f
        val rr = min(width, height) * 0.42f
        val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
        path.reset()
        path.moveTo(x + cos(a) * 22 * d, y + sin(a) * 22 * d)
        path.lineTo(x + cos(a + 2.5f) * 16 * d, y + sin(a + 2.5f) * 16 * d)
        path.lineTo(x + cos(a - 2.5f) * 16 * d, y + sin(a - 2.5f) * 16 * d)
        path.close(); fill.shader = null; fill.color = color; c.drawPath(path, fill)
    }

    private fun hud(c: Canvas, g: FootballGame) {
        val w = width.toFloat()
        val top = safeTop + 16 * d
        fill.shader = null; fill.color = 0x99000000.toInt()
        c.drawRoundRect(w / 2 - 120 * d, top, w / 2 + 120 * d, top + 52 * d, 26 * d, 26 * d, fill)
        text.color = Color.WHITE; text.textSize = 24 * d
        val title = hudTitle ?: when (g.mode) {
            FootballGame.Mode.PENALTY -> "⚽ ${g.score[0]} / ${g.shots}  ·  ${g.shotsPerSet - g.shots} qoldi"
            FootballGame.Mode.DRILL -> "🚩 ${g.gates}  ·  ${g.timeLeft.toInt()} s"
            else -> "${g.score[0]} : ${g.score[1]}  ·  ${(g.timeLeft / 60).toInt()}:${"%02d".format(g.timeLeft.toInt() % 60)}"
        }
        text.textSize = 20 * d
        c.drawText(title, w / 2, top + 34 * d, text)
        val mine = g.players[me]
        if (mine != null) {
            text.textSize = 13 * d; text.color = 0xFFDDE3EA.toInt()
            c.drawText("Yugurdingiz: ${"%.0f".format(mine.run)} m · tezlik ${"%.1f".format(mine.speed)} m/s", w / 2, top + 74 * d, text)
        }
        if (status.isNotEmpty()) { text.textSize = 12 * d; text.color = 0xFFFFC24B.toInt(); c.drawText(status, w / 2, top + 94 * d, text) }
        val now = System.currentTimeMillis()
        if (now < bannerUntil) {
            val k = ((bannerUntil - now) / 400f).coerceAtMost(1f)
            text.textSize = 44 * d; text.color = Color.argb((255 * k).toInt(), Color.red(bannerColor), Color.green(bannerColor), Color.blue(bannerColor))
            c.drawText(banner, w / 2, height * 0.38f, text)
        }
        if (hint.isNotEmpty()) {
            text.textSize = 15 * d; text.color = Color.WHITE
            fill.color = 0x88000000.toInt()
            val y = height - safeBottom - 110 * d
            c.drawRoundRect(24 * d, y - 26 * d, w - 24 * d, y + 12 * d, 18 * d, 18 * d, fill)
            c.drawText(hint, w / 2, y, text)
        }
        if (!footX.isNaN()) { fill.color = 0x883DDC97.toInt(); c.drawCircle(footX, footY, 10 * d, fill) }
    }
}

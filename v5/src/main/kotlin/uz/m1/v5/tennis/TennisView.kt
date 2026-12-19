package uz.m1.v5.tennis

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TennisMatch

/**
 * Stol tennisi sahnasi (Canvas, 60 fps). Kamera bosh harakatiga ergashadi (R-404): boshni qimirlatsangiz,
 * stolga boshqa burchakdan qaraysiz. To'p soyasi — chuqurlikni sezish uchun asosiy belgi.
 */
class TennisView(ctx: Context) : View(ctx) {
    var match: TennisMatch? = null
    var paddle = Vec3(0f, 1f, Table.L + 0.25f)
    var paddleNormal = Vec3(0f, 0f, -1f)
    var eye = Vec3(0f, 3.2f, Table.L + 2.0f)
    var oppName = ""
    var myName = "Siz"
    var message: String? = null
    var messageColor = Color.WHITE
    var hint: String? = null
    private val trail = ArrayDeque<Vec3>()

    private var view = Mat.identity()
    private var vp = Mat.identity()
    private var focal = 1f
    private val o = FloatArray(3)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true; setShadowLayer(6f, 0f, 2f, 0xAA000000.toInt()) }
    private val path = Path()
    private val d = resources.displayMetrics.density
    private var bg: LinearGradient? = null

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bg = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF0E1726.toInt(), 0xFF1B2A3F.toInt(), 0xFF101820.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    }

    private fun pr(v: Vec3) = Mat.project(vp, view, v, width.toFloat(), height.toFloat(), o)

    private fun quad(a: Vec3, b: Vec3, c: Vec3, dd: Vec3): Boolean {
        path.reset()
        for ((i, v) in listOf(a, b, c, dd).withIndex()) {
            if (!pr(v)) return false
            if (i == 0) path.moveTo(o[0], o[1]) else path.lineTo(o[0], o[1])
        }
        path.close(); return true
    }

    private fun line(a: Vec3, b: Vec3) {
        if (!pr(a)) return
        val x = o[0]; val y = o[1]
        if (!pr(b)) return
        lastCanvas?.drawLine(x, y, o[0], o[1], s)
    }
    private var lastCanvas: Canvas? = null

    override fun onDraw(c: Canvas) {
        val m = match ?: return
        lastCanvas = c
        val w = width.toFloat(); val h = height.toFloat()
        view = Mat.lookAt(eye, Vec3(0f, Table.H, 0.35f))
        val proj = Mat.perspective(60f, w / h)
        vp = Mat.mul(proj, view)
        focal = proj[5] * h / 2
        p.shader = bg; c.drawRect(0f, 0f, w, h, p); p.shader = null

        // Pol
        p.color = 0xFF1F3B2F.toInt()
        if (quad(Vec3(-6f, 0f, -8f), Vec3(6f, 0f, -8f), Vec3(6f, 0f, 4f), Vec3(-6f, 0f, 4f))) c.drawPath(path, p)
        s.color = 0x22FFFFFF; s.strokeWidth = 1.5f
        for (i in -6..6 step 2) line(Vec3(i.toFloat(), 0f, -8f), Vec3(i.toFloat(), 0f, 4f))

        val ball = m.ball.p
        // Raqib
        drawOpponent(c, m.oppPaddle)
        if (ball.z < -Table.L) drawBall(c, ball)
        // Stol oyoqlari va old yuzasi
        p.color = 0xFF111111.toInt()
        for ((x, z) in listOf(-0.65f to -1.2f, 0.65f to -1.2f, -0.65f to 1.2f, 0.65f to 1.2f)) {
            if (quad(Vec3(x - 0.03f, 0f, z), Vec3(x + 0.03f, 0f, z), Vec3(x + 0.03f, Table.H - 0.03f, z), Vec3(x - 0.03f, Table.H - 0.03f, z))) c.drawPath(path, p)
        }
        p.color = 0xFF143E70.toInt()
        if (quad(Vec3(-Table.W, Table.H - 0.03f, Table.L), Vec3(Table.W, Table.H - 0.03f, Table.L), Vec3(Table.W, Table.H, Table.L), Vec3(-Table.W, Table.H, Table.L))) c.drawPath(path, p)
        // Stol usti
        p.color = 0xFF1D5FA8.toInt()
        if (quad(Vec3(-Table.W, Table.H, -Table.L), Vec3(Table.W, Table.H, -Table.L), Vec3(Table.W, Table.H, Table.L), Vec3(-Table.W, Table.H, Table.L))) c.drawPath(path, p)
        s.color = Color.WHITE; s.strokeWidth = 2.5f * d
        val y = Table.H + 0.001f
        line(Vec3(-Table.W, y, -Table.L), Vec3(Table.W, y, -Table.L)); line(Vec3(-Table.W, y, Table.L), Vec3(Table.W, y, Table.L))
        line(Vec3(-Table.W, y, -Table.L), Vec3(-Table.W, y, Table.L)); line(Vec3(Table.W, y, -Table.L), Vec3(Table.W, y, Table.L))
        s.strokeWidth = 1.2f * d; line(Vec3(0f, y, -Table.L), Vec3(0f, y, Table.L))

        // Soya
        val shadowY = if (Table.onTable(ball.x, ball.z) && ball.y >= Table.H) Table.H + 0.002f else 0.002f
        if (pr(Vec3(ball.x, shadowY, ball.z))) {
            val height = (ball.y - shadowY).coerceAtLeast(0f)
            val r = 0.025f * focal / o[2]
            p.color = Color.argb((140 / (1 + height * 4)).toInt(), 0, 0, 0)
            c.drawOval(o[0] - r * 1.3f, o[1] - r * 0.5f, o[0] + r * 1.3f, o[1] + r * 0.5f, p)
        }
        if (ball.z in -Table.L..0f) drawBall(c, ball)
        // To'r
        p.color = 0x88E0E0E0.toInt()
        val nTop = Table.H + Table.NET
        if (quad(Vec3(-Table.W - 0.15f, Table.H, 0f), Vec3(Table.W + 0.15f, Table.H, 0f), Vec3(Table.W + 0.15f, nTop, 0f), Vec3(-Table.W - 0.15f, nTop, 0f))) {
            p.color = 0x55222222; c.drawPath(path, p)
        }
        s.color = 0x66FFFFFF; s.strokeWidth = 1f
        var xx = -Table.W - 0.15f
        while (xx <= Table.W + 0.15f) { line(Vec3(xx, Table.H, 0f), Vec3(xx, nTop, 0f)); xx += 0.06f }
        s.color = Color.WHITE; s.strokeWidth = 3f * d; line(Vec3(-Table.W - 0.15f, nTop, 0f), Vec3(Table.W + 0.15f, nTop, 0f))
        if (ball.z > 0f) drawBall(c, ball)
        // O'yinchi raketkasi
        drawPaddle(c, paddle, 0xCCD32F2F.toInt(), near = true)

        // Hisob
        t.textSize = 16 * d; t.color = 0xCCFFFFFF.toInt()
        val top = paddingTop + 18 * d
        c.drawText("$myName  ${m.myScore} : ${m.oppScore}  $oppName", w / 2, top + 10 * d, t)
        t.textSize = 12 * d; t.color = 0x99FFFFFF.toInt()
        c.drawText((if (m.server == TennisMatch.Side.ME) "Uzatish: siz" else "Uzatish: raqib") + " · ${m.opp.pointsToWin} ochkogacha · rally ${m.rally}", w / 2, top + 30 * d, t)
        message?.let { t.textSize = 24 * d; t.color = messageColor; c.drawText(it, w / 2, h * 0.32f, t) }
        hint?.let { t.textSize = 14 * d; t.color = 0xDDFFFFFF.toInt(); c.drawText(it, w / 2, h - paddingBottom - 24 * d, t) }
        postInvalidateOnAnimation()
    }

    private fun drawBall(c: Canvas, b: Vec3) {
        trail.addLast(b); while (trail.size > 8) trail.removeFirst()
        var i = 0
        for (q in trail) {
            i++
            if (!pr(q)) continue
            p.color = Color.argb(18 * i, 255, 200, 120)
            c.drawCircle(o[0], o[1], (Table.R * focal / o[2]).coerceAtLeast(2f), p)
        }
        if (!pr(b)) return
        val r = (Table.R * focal / o[2]).coerceAtLeast(3f)
        p.color = 0xFFFFF3E0.toInt(); c.drawCircle(o[0], o[1], r, p)
        p.color = 0x55FF9800; c.drawCircle(o[0] + r * 0.25f, o[1] + r * 0.25f, r * 0.7f, p)
    }

    private fun drawPaddle(c: Canvas, at: Vec3, color: Int, near: Boolean) {
        if (!pr(at)) return
        val x = o[0]; val yy = o[1]; val dist = o[2]
        val r = Table.PADDLE_R * focal / dist
        // Dasta
        if (pr(at + Vec3(0f, -0.13f, if (near) 0.03f else -0.03f))) {
            s.color = 0xFF8D6E63.toInt(); s.strokeWidth = r * 0.45f
            c.drawLine(x, yy, o[0], o[1], s)
        }
        p.color = color; c.drawOval(x - r, yy - r * 1.08f, x + r, yy + r * 1.08f, p)
        s.color = 0xFF212121.toInt(); s.strokeWidth = r * 0.08f
        c.drawOval(x - r, yy - r * 1.08f, x + r, yy + r * 1.08f, s)
    }

    private fun drawOpponent(c: Canvas, pad: Vec3) {
        // Soddalashtirilgan raqib: gavda va bosh raketka orqasida.
        val body = Vec3(pad.x * 0.5f, 1.15f, -Table.L - 0.7f)
        if (pr(body)) {
            val k = focal / o[2]
            p.color = 0xFF37474F.toInt()
            c.drawRoundRect(o[0] - 0.22f * k, o[1] - 0.35f * k, o[0] + 0.22f * k, o[1] + 0.4f * k, 0.08f * k, 0.08f * k, p)
            p.color = 0xFFE2B48C.toInt(); c.drawCircle(o[0], o[1] - 0.5f * k, 0.12f * k, p)
            t.textSize = (0.12f * k).coerceIn(10f, 40f); t.color = 0xCCFFFFFF.toInt()
            c.drawText(oppName, o[0], o[1] - 0.7f * k, t)
        }
        drawPaddle(c, pad, 0xFFD32F2F.toInt(), near = false)
    }
}

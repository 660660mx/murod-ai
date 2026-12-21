package uz.m1.v5.kernel.kids.math

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hajmli raqamlar va belgilar: har belgi chiziqlardan (stroke) iborat, chiziq — yumaloq qirrali "naycha".
 * Raqam balandligi 1, eni ~0.62, chuqurligi [DEPTH]. Oddiy yassi yozuv emas — yorug'lik va soya tushadi.
 */
object Glyphs {
    const val ADV = 0.74f
    private const val T = 0.075f      // chiziq yarim qalinligi
    const val DEPTH = 0.26f

    private fun arc(cx: Float, cy: Float, rx: Float, ry: Float, a0: Double, a1: Double, n: Int = 14): List<Pair<Float, Float>> =
        (0..n).map { i -> val t = Math.toRadians(a0 + (a1 - a0) * i / n); (cx + rx * cos(t)).toFloat() to (cy + ry * sin(t)).toFloat() }

    private fun line(vararg p: Float): List<Pair<Float, Float>> = (0 until p.size / 2).map { p[it * 2] to p[it * 2 + 1] }

    /** Belgi chiziqlari (x 0..0.62, y 0..1). */
    private val strokes: Map<Char, List<List<Pair<Float, Float>>>> = mapOf(
        '0' to listOf(arc(0.31f, 0.5f, 0.26f, 0.44f, 0.0, 360.0, 24)),
        '1' to listOf(line(0.12f, 0.78f, 0.34f, 0.97f, 0.34f, 0.03f), line(0.14f, 0.03f, 0.54f, 0.03f)),
        '2' to listOf(arc(0.31f, 0.7f, 0.25f, 0.26f, 160.0, -40.0) + line(0.05f, 0.03f, 0.6f, 0.03f)),
        '3' to listOf(arc(0.3f, 0.75f, 0.22f, 0.22f, 150.0, -90.0), arc(0.3f, 0.28f, 0.26f, 0.25f, 90.0, -150.0)),
        '4' to listOf(line(0.46f, 0.03f, 0.46f, 0.97f, 0.03f, 0.33f, 0.62f, 0.33f)),
        '5' to listOf(line(0.56f, 0.97f, 0.13f, 0.97f, 0.1f, 0.56f) + arc(0.31f, 0.32f, 0.26f, 0.29f, 125.0, -150.0)),
        '6' to listOf(line(0.5f, 0.97f, 0.3f, 0.84f, 0.13f, 0.6f, 0.06f, 0.34f), arc(0.31f, 0.3f, 0.25f, 0.27f, 0.0, 360.0, 20)),
        '7' to listOf(line(0.03f, 0.97f, 0.6f, 0.97f, 0.22f, 0.03f)),
        '8' to listOf(arc(0.31f, 0.75f, 0.2f, 0.21f, 0.0, 360.0, 18), arc(0.31f, 0.27f, 0.25f, 0.26f, 0.0, 360.0, 20)),
        '9' to listOf(arc(0.31f, 0.7f, 0.25f, 0.27f, 0.0, 360.0, 20), line(0.56f, 0.66f, 0.49f, 0.4f, 0.32f, 0.16f, 0.12f, 0.03f)),
        '+' to listOf(line(0.06f, 0.45f, 0.56f, 0.45f), line(0.31f, 0.2f, 0.31f, 0.7f)),
        '-' to listOf(line(0.08f, 0.45f, 0.54f, 0.45f)),
        '−' to listOf(line(0.08f, 0.45f, 0.54f, 0.45f)),
        '×' to listOf(line(0.11f, 0.25f, 0.51f, 0.65f), line(0.11f, 0.65f, 0.51f, 0.25f)),
        '÷' to listOf(line(0.06f, 0.45f, 0.56f, 0.45f), line(0.31f, 0.73f), line(0.31f, 0.17f)),
        '=' to listOf(line(0.06f, 0.31f, 0.56f, 0.31f), line(0.06f, 0.59f, 0.56f, 0.59f)),
        '?' to listOf(arc(0.31f, 0.74f, 0.23f, 0.22f, 160.0, -60.0) + line(0.31f, 0.42f, 0.31f, 0.3f), line(0.31f, 0.05f)),
        '<' to listOf(line(0.56f, 0.76f, 0.08f, 0.45f, 0.56f, 0.14f)),
        '>' to listOf(line(0.06f, 0.76f, 0.54f, 0.45f, 0.06f, 0.14f)),
        '/' to listOf(line(0.08f, 0.0f, 0.54f, 1.0f)),
        ':' to listOf(line(0.31f, 0.2f), line(0.31f, 0.66f)),
        '%' to listOf(line(0.08f, 0.02f, 0.54f, 0.98f), arc(0.15f, 0.8f, 0.09f, 0.11f, 0.0, 360.0, 10), arc(0.47f, 0.2f, 0.09f, 0.11f, 0.0, 360.0, 10)),
        '(' to listOf(arc(0.58f, 0.5f, 0.36f, 0.56f, 120.0, 240.0, 10)),
        ')' to listOf(arc(0.04f, 0.5f, 0.36f, 0.56f, 60.0, -60.0, 10)),
        '.' to listOf(line(0.31f, 0.05f)),
        ',' to listOf(line(0.33f, 0.07f, 0.24f, -0.1f)),
        '✓' to listOf(line(0.04f, 0.46f, 0.24f, 0.16f, 0.6f, 0.9f)),
    )

    fun supported(c: Char) = c in strokes || c == ' '
    private fun advance(c: Char) = when (c) { ' ' -> 0.34f; ':', '.', ',' -> 0.4f; '(', ')' -> 0.5f; else -> ADV }

    /** Matn eni (balandlik 1 bo'lganda). */
    fun width(text: String): Float = text.sumOf { advance(it).toDouble() }.toFloat()

    /** Matn mesh'i: markazi x=0, tag chizig'i y=0, chuqurligi markazda. Rang — narsa rangi. */
    fun mesh(text: String): FloatArray {
        val m = MB(); m.mat = MathMesh.M_GLOW; m.itemColor()
        build(m, text, -width(text) / 2f, 0f, 0f, 1f)
        return m.toArray()
    }

    /** Boshqa meshga belgilarni qo'shish: markazi [cx], tag chizig'i [y], balandligi [h], rangi [color]. */
    fun into(m: MB, text: String, cx: Float, y: Float, z: Float, h: Float, color: Int) {
        val mat = m.mat
        m.color(color); m.mat = MathMesh.M_MATTE
        build(m, text, cx - width(text) * h / 2f, y, z, h)
        m.mat = mat
    }

    private fun build(m: MB, text: String, x0: Float, y0: Float, z: Float, h: Float) {
        var x = x0
        val t = T * h; val d = DEPTH * h / 2f
        for (c in text) {
            val adv = advance(c) * h
            val off = (adv - 0.62f * h) / 2f
            strokes[c]?.forEach { st ->
                val pts = st.map { (px, py) -> (x + off + px * h) to (y0 + py * h) }
                for (i in 0 until pts.size - 1) seg(m, pts[i], pts[i + 1], t, z, d)
                for (p in pts) joint(m, p.first, p.second, t, z, d)
            }
            x += adv
        }
    }

    /** Chiziq bo'lagi: to'rt yon tomonli quti (uchlari bo'g'imlar bilan yopiladi). */
    private fun seg(m: MB, a: Pair<Float, Float>, b: Pair<Float, Float>, t: Float, z: Float, d: Float) {
        val dx = b.first - a.first; val dy = b.second - a.second
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-5f) return
        val nx = -dy / len * t; val ny = dx / len * t
        fun p(px: Float, py: Float, pz: Float) = floatArrayOf(px, py, pz)
        val a1 = p(a.first + nx, a.second + ny, z + d); val a2 = p(a.first - nx, a.second - ny, z + d)
        val b1 = p(b.first + nx, b.second + ny, z + d); val b2 = p(b.first - nx, b.second - ny, z + d)
        val a1b = p(a.first + nx, a.second + ny, z - d); val a2b = p(a.first - nx, a.second - ny, z - d)
        val b1b = p(b.first + nx, b.second + ny, z - d); val b2b = p(b.first - nx, b.second - ny, z - d)
        m.quad(a1, b1, b2, a2, MB.FRONT)
        m.quad(a1b, a2b, b2b, b1b, MB.BACK)
        val side = MB.norm(nx, ny, 0f); val side2 = floatArrayOf(-side[0], -side[1], 0f)
        m.quad(a1, a1b, b1b, b1, side)
        m.quad(a2, b2, b2b, a2b, side2)
    }

    /** Bo'g'im: Z bo'ylab sakkiz qirrali qisqa silindr — burilishlar va uchlar yumaloq. */
    private fun joint(m: MB, cx: Float, cy: Float, t: Float, z: Float, d: Float) {
        val n = 10
        for (i in 0 until n) {
            val t0 = 2 * PI.toFloat() * i / n; val t1 = 2 * PI.toFloat() * (i + 1) / n
            val c0 = cos(t0); val s0 = sin(t0); val c1 = cos(t1); val s1 = sin(t1)
            val f0 = floatArrayOf(cx + c0 * t, cy + s0 * t, z + d); val f1 = floatArrayOf(cx + c1 * t, cy + s1 * t, z + d)
            val k0 = floatArrayOf(cx + c0 * t, cy + s0 * t, z - d); val k1 = floatArrayOf(cx + c1 * t, cy + s1 * t, z - d)
            m.tri(floatArrayOf(cx, cy, z + d), f0, f1, MB.FRONT)
            m.tri(floatArrayOf(cx, cy, z - d), k0, k1, MB.BACK)
            val n0 = floatArrayOf(c0, s0, 0f); val n1 = floatArrayOf(c1, s1, 0f)
            m.tri(f0, k0, k1, n0, n0, n1); m.tri(f0, k1, f1, n0, n1, n1)
        }
    }
}

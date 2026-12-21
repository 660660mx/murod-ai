package uz.m1.v5.kernel.kids.math

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mesh yig'uvchi: uchlik = pozitsiya(3) + normal(3) + material(1) + rang(3) = 10 float.
 * Rang r < 0 — "narsa rangi" (shader uColor oladi). Uchburchak aylanish tartibi berilgan normalga qarab o'zi to'g'rilanadi (CCW tashqaridan).
 */
class MB {
    private var a = FloatArray(4096)
    var size = 0; private set
    var mat = 0f
    var r = -1f; var g = -1f; var b = -1f

    fun color(c: Int) { r = ((c shr 16) and 255) / 255f; g = ((c shr 8) and 255) / 255f; b = (c and 255) / 255f }
    fun itemColor() { r = -1f; g = -1f; b = -1f }

    private fun put(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        if (size + STRIDE > a.size) a = a.copyOf(a.size * 2)
        a[size] = x; a[size + 1] = y; a[size + 2] = z; a[size + 3] = nx; a[size + 4] = ny; a[size + 5] = nz
        a[size + 6] = mat; a[size + 7] = r; a[size + 8] = g; a[size + 9] = b
        size += STRIDE
    }

    /** Uchburchak; normallar har uchlikda (silliq sirt uchun). */
    fun tri(p0: FloatArray, p1: FloatArray, p2: FloatArray, n0: FloatArray, n1: FloatArray = n0, n2: FloatArray = n0) {
        val ex = p1[0] - p0[0]; val ey = p1[1] - p0[1]; val ez = p1[2] - p0[2]
        val fx = p2[0] - p0[0]; val fy = p2[1] - p0[1]; val fz = p2[2] - p0[2]
        val cx = ey * fz - ez * fy; val cy = ez * fx - ex * fz; val cz = ex * fy - ey * fx
        val dot = cx * (n0[0] + n1[0] + n2[0]) + cy * (n0[1] + n1[1] + n2[1]) + cz * (n0[2] + n1[2] + n2[2])
        if (dot >= 0f) { put(p0[0], p0[1], p0[2], n0[0], n0[1], n0[2]); put(p1[0], p1[1], p1[2], n1[0], n1[1], n1[2]); put(p2[0], p2[1], p2[2], n2[0], n2[1], n2[2]) }
        else { put(p0[0], p0[1], p0[2], n0[0], n0[1], n0[2]); put(p2[0], p2[1], p2[2], n2[0], n2[1], n2[2]); put(p1[0], p1[1], p1[2], n1[0], n1[1], n1[2]) }
    }

    fun quad(p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, n: FloatArray) { tri(p0, p1, p2, n); tri(p0, p2, p3, n) }

    fun box(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float) {
        fun p(sx: Int, sy: Int, sz: Int) = floatArrayOf(cx + sx * hx, cy + sy * hy, cz + sz * hz)
        quad(p(1, -1, -1), p(1, 1, -1), p(1, 1, 1), p(1, -1, 1), floatArrayOf(1f, 0f, 0f))
        quad(p(-1, -1, -1), p(-1, -1, 1), p(-1, 1, 1), p(-1, 1, -1), floatArrayOf(-1f, 0f, 0f))
        quad(p(-1, 1, -1), p(-1, 1, 1), p(1, 1, 1), p(1, 1, -1), floatArrayOf(0f, 1f, 0f))
        quad(p(-1, -1, -1), p(1, -1, -1), p(1, -1, 1), p(-1, -1, 1), floatArrayOf(0f, -1f, 0f))
        quad(p(-1, -1, 1), p(1, -1, 1), p(1, 1, 1), p(-1, 1, 1), floatArrayOf(0f, 0f, 1f))
        quad(p(-1, -1, -1), p(-1, 1, -1), p(1, 1, -1), p(1, -1, -1), floatArrayOf(0f, 0f, -1f))
    }

    /** Y o'qi bo'ylab silindr (yoki konus: [r1] tepadagi radius). [caps] — qopqoqlar. */
    fun cylY(cx: Float, y0: Float, cz: Float, r0: Float, r1: Float, h: Float, seg: Int = 24, caps: Boolean = true) {
        val slope = (r0 - r1) / h
        for (i in 0 until seg) {
            val t0 = 2 * PI.toFloat() * i / seg; val t1 = 2 * PI.toFloat() * (i + 1) / seg
            val c0 = cos(t0); val s0 = sin(t0); val c1 = cos(t1); val s1 = sin(t1)
            val n0 = norm(c0, slope, s0); val n1 = norm(c1, slope, s1)
            val a0 = floatArrayOf(cx + c0 * r0, y0, cz + s0 * r0); val a1 = floatArrayOf(cx + c1 * r0, y0, cz + s1 * r0)
            val b0 = floatArrayOf(cx + c0 * r1, y0 + h, cz + s0 * r1); val b1 = floatArrayOf(cx + c1 * r1, y0 + h, cz + s1 * r1)
            tri(a0, a1, b1, n0, n1, n1)
            if (r1 > 1e-4f) tri(a0, b1, b0, n0, n1, n0)
            if (caps) {
                tri(floatArrayOf(cx, y0, cz), a0, a1, DOWN)
                if (r1 > 1e-4f) tri(floatArrayOf(cx, y0 + h, cz), b0, b1, UP)
            }
        }
    }

    /** Z o'qi bo'ylab silindr (tik turgan disk: tanga, soat yuzi). */
    fun cylZ(cx: Float, cy: Float, z0: Float, r: Float, d: Float, seg: Int = 28) {
        for (i in 0 until seg) {
            val t0 = 2 * PI.toFloat() * i / seg; val t1 = 2 * PI.toFloat() * (i + 1) / seg
            val c0 = cos(t0); val s0 = sin(t0); val c1 = cos(t1); val s1 = sin(t1)
            val a0 = floatArrayOf(cx + c0 * r, cy + s0 * r, z0); val a1 = floatArrayOf(cx + c1 * r, cy + s1 * r, z0)
            val b0 = floatArrayOf(cx + c0 * r, cy + s0 * r, z0 + d); val b1 = floatArrayOf(cx + c1 * r, cy + s1 * r, z0 + d)
            val n0 = floatArrayOf(c0, s0, 0f); val n1 = floatArrayOf(c1, s1, 0f)
            tri(a0, a1, b1, n0, n1, n1); tri(a0, b1, b0, n0, n1, n0)
            tri(floatArrayOf(cx, cy, z0 + d), b0, b1, FRONT); tri(floatArrayOf(cx, cy, z0), a0, a1, BACK)
        }
    }

    fun sphere(cx: Float, cy: Float, cz: Float, rad: Float, seg: Int = 16) {
        fun p(i: Int, j: Int): FloatArray {
            val th = PI.toFloat() * i / seg; val ph = 2 * PI.toFloat() * j / seg
            return floatArrayOf(sin(th) * cos(ph), cos(th), sin(th) * sin(ph))
        }
        for (i in 0 until seg) for (j in 0 until seg) {
            val n0 = p(i, j); val n1 = p(i + 1, j); val n2 = p(i + 1, j + 1); val n3 = p(i, j + 1)
            fun pos(n: FloatArray) = floatArrayOf(cx + n[0] * rad, cy + n[1] * rad, cz + n[2] * rad)
            if (i != seg - 1) tri(pos(n0), pos(n1), pos(n2), n0, n1, n2)
            if (i != 0) tri(pos(n0), pos(n2), pos(n3), n0, n2, n3)
        }
    }

    /** Tekis ko'pburchak (x, y) ni Z bo'ylab [z0]..[z1] ga cho'zish (qavariq yoki yulduzsimon — markazdan yelpig'ich). */
    fun extrudeXY(pts: List<Pair<Float, Float>>, z0: Float, z1: Float, cx: Float = 0f, cy: Float = 0.5f) {
        val n = pts.size
        for (i in 0 until n) {
            val (x0, y0) = pts[i]; val (x1, y1) = pts[(i + 1) % n]
            tri(floatArrayOf(cx, cy, z1), floatArrayOf(x0, y0, z1), floatArrayOf(x1, y1, z1), FRONT)
            tri(floatArrayOf(cx, cy, z0), floatArrayOf(x0, y0, z0), floatArrayOf(x1, y1, z0), BACK)
            val ex = x1 - x0; val ey = y1 - y0
            val len = sqrt(ex * ex + ey * ey).coerceAtLeast(1e-6f)
            // Tashqi normal: markazdan uzoqlashadigan tomonga.
            var nx = ey / len; var ny = -ex / len
            val mx = (x0 + x1) / 2 - cx; val my = (y0 + y1) / 2 - cy
            if (nx * mx + ny * my < 0) { nx = -nx; ny = -ny }
            quad(floatArrayOf(x0, y0, z0), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y1, z1), floatArrayOf(x0, y0, z1), floatArrayOf(nx, ny, 0f))
        }
    }

    fun toArray(): FloatArray = a.copyOf(size)

    companion object {
        const val STRIDE = 10
        val UP = floatArrayOf(0f, 1f, 0f); val DOWN = floatArrayOf(0f, -1f, 0f)
        val FRONT = floatArrayOf(0f, 0f, 1f); val BACK = floatArrayOf(0f, 0f, -1f)
        fun norm(x: Float, y: Float, z: Float): FloatArray { val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f); return floatArrayOf(x / l, y / l, z / l) }
    }
}

/**
 * Matematika olami meshlari (birlik o'lchamda; narsa [Item.s] bilan kattalashtiriladi).
 * Qoida: jism pastki markazi (0, 0, 0) da, balandligi 1; tik plitalar X-Y tekisligida, bolaga (+Z) qaragan.
 */
object MathMesh {
    /** Materiallar (shader shu bo'yicha yaltiroqlik/naqsh tanlaydi). */
    const val M_PLASTIC = 0f; const val M_WOOD = 2f; const val M_METAL = 3f; const val M_GLASS = 4f; const val M_GLOW = 5f; const val M_PAPER = 6f; const val M_MATTE = 1f
    const val M_FLOOR = 7f; const val M_SKY = 8f; const val M_PAD = 9f

    private val cache = HashMap<String, FloatArray>()

    /** [Item] uchun mesh kaliti: o'zgaruvchan shakllar (matn, chizg'ich, panjara) o'z parametrlari bilan. */
    fun key(it: Item): String = when (it.shape) {
        Shape.TEXT -> "TEXT:${it.text}"
        Shape.RULER -> "RULER:${it.a.toInt()}"
        Shape.BAR -> "BAR:${it.a.toInt()}"
        Shape.GRID -> "GRID:${it.text}"
        Shape.COIN -> "COIN:${it.a.toInt()}"
        Shape.NOTE -> "NOTE:${it.a.toInt()}"
        else -> it.shape.name
    }

    @Synchronized fun get(key: String): FloatArray = cache.getOrPut(key) { build(key) }

    private fun build(key: String): FloatArray {
        val m = MB()
        val arg = key.substringAfter(':', "")
        when (key.substringBefore(':')) {
            "CUBE", "BRICK" -> { m.mat = M_PLASTIC; m.box(0f, 0.5f, 0f, 0.5f, 0.5f, 0.5f) }
            "UNIT" -> { m.mat = M_PLASTIC; m.box(0f, 0.5f, 0f, 0.46f, 0.46f, 0.46f) }
            "ROD10" -> { m.mat = M_PLASTIC; for (i in 0 until 10) m.box(0f, i * 1.06f + 0.5f, 0f, 0.47f, 0.47f, 0.47f) }
            "FLAT100" -> { m.mat = M_PLASTIC; for (i in 0 until 10) for (j in 0 until 10) m.box((i - 4.5f) * 1.04f, j * 1.04f + 0.5f, 0f, 0.48f, 0.48f, 0.48f) }
            "SPHERE" -> { m.mat = M_PLASTIC; m.sphere(0f, 0.5f, 0f, 0.5f, 20) }
            "CYLINDER" -> { m.mat = M_PLASTIC; m.cylY(0f, 0f, 0f, 0.5f, 0.5f, 1f, 28) }
            "CONE" -> { m.mat = M_PLASTIC; m.cylY(0f, 0f, 0f, 0.5f, 0f, 1f, 28) }
            "PYRAMID" -> { m.mat = M_PLASTIC; pyramid(m) }
            "PRISM" -> { m.mat = M_PLASTIC; m.extrudeXY(listOf(-0.5f to 0f, 0.5f to 0f, 0f to 0.87f), -0.5f, 0.5f, 0f, 0.29f) }
            "HEXPRISM" -> { m.mat = M_PLASTIC; hexPrism(m) }
            "STAR" -> { m.mat = M_PLASTIC; m.extrudeXY(starPts(0.52f, 0.22f), -0.15f, 0.15f) }
            "TEXT" -> return Glyphs.mesh(arg)
            "CLOCK" -> clock(m)
            "HAND_H" -> { m.mat = M_METAL; m.color(Pal.DARK); m.box(0f, 0.12f, 0f, 0.035f, 0.15f, 0.02f) }
            "HAND_M" -> { m.mat = M_METAL; m.color(Pal.RED); m.box(0f, 0.17f, 0f, 0.022f, 0.21f, 0.02f) }
            "RULER" -> ruler(m, arg.toIntOrNull() ?: 10)
            "BAR" -> pencil(m, arg.toIntOrNull() ?: 5)
            "GRID" -> grid(m, arg)
            "COIN" -> coin(m, arg.toIntOrNull() ?: 1)
            "NOTE" -> note(m, arg.toIntOrNull() ?: 1000)
            "FRUIT" -> { m.mat = M_PLASTIC; m.sphere(0f, 0.45f, 0f, 0.45f, 18); m.color(Pal.BROWN); m.mat = M_WOOD; m.cylY(0f, 0.85f, 0f, 0.04f, 0.03f, 0.18f, 8); m.color(Pal.GREEN); m.mat = M_MATTE; m.extrudeXY(listOf(0.04f to 0.95f, 0.2f to 1.05f, 0.3f to 0.98f, 0.18f to 0.92f), -0.02f, 0.02f, 0.18f, 0.98f) }
            "BOTTLE" -> { m.mat = M_GLASS; m.cylY(0f, 0f, 0f, 0.3f, 0.3f, 0.6f, 20); m.cylY(0f, 0.6f, 0f, 0.3f, 0.12f, 0.15f, 20, caps = false); m.cylY(0f, 0.75f, 0f, 0.12f, 0.12f, 0.17f, 16); m.color(Pal.RED); m.mat = M_PLASTIC; m.cylY(0f, 0.92f, 0f, 0.14f, 0.14f, 0.08f, 16); m.color(Pal.WHITE); m.mat = M_PAPER; m.cylY(0f, 0.18f, 0f, 0.305f, 0.305f, 0.24f, 20, caps = false) }
            "GIFT" -> { m.mat = M_PAPER; m.box(0f, 0.42f, 0f, 0.42f, 0.42f, 0.42f); m.color(Pal.YELLOW); m.mat = M_GLOW; m.box(0f, 0.42f, 0f, 0.43f, 0.43f, 0.07f); m.box(0f, 0.42f, 0f, 0.07f, 0.43f, 0.43f); m.sphere(-0.1f, 0.9f, 0f, 0.1f, 10); m.sphere(0.1f, 0.9f, 0f, 0.1f, 10) }
            "BALL" -> { m.mat = M_PLASTIC; m.sphere(0f, 0.5f, 0f, 0.5f, 20); m.color(Pal.WHITE); m.cylY(0f, 0.45f, 0f, 0.505f, 0.505f, 0.1f, 28, caps = false) }
            "HOUSE" -> house(m)
            "TREE" -> { m.color(Pal.BROWN); m.mat = M_WOOD; m.cylY(0f, 0f, 0f, 0.09f, 0.07f, 0.35f, 10); m.color(Pal.GREEN); m.mat = M_MATTE; m.cylY(0f, 0.28f, 0f, 0.42f, 0f, 0.45f, 16); m.cylY(0f, 0.55f, 0f, 0.32f, 0f, 0.45f, 16) }
            "FLAG" -> { m.color(Pal.GREY); m.mat = M_METAL; m.cylY(-0.3f, 0f, 0f, 0.03f, 0.03f, 1f, 8); m.itemColor(); m.mat = M_PAPER; m.box(0.02f, 0.82f, 0f, 0.3f, 0.16f, 0.01f) }
            "LABEL" -> { m.mat = M_PAPER; m.box(0f, 0.5f, 0f, 0.5f, 0.5f, 0.02f) }
            // Ilova uchun yordamchi meshlar: markazlashgan kub/shar (odam skeleti), pol, osmon, javob joyi, darvoza.
            "CCUBE" -> { m.mat = M_MATTE; m.box(0f, 0f, 0f, 0.5f, 0.5f, 0.5f) }
            "CSPHERE" -> { m.mat = M_MATTE; m.sphere(0f, 0f, 0f, 0.5f, 14) }
            "FLOOR" -> { m.mat = M_FLOOR; m.cylY(0f, -0.02f, 0f, 1f, 1f, 0.02f, 64) }
            "SKY" -> { m.mat = M_SKY; m.sphere(0f, 0f, 0f, 1f, 18) }
            "PAD" -> { m.mat = M_PAD; m.cylY(0f, 0f, 0f, 0.5f, 0.5f, 0.03f, 40) }
            "GATE" -> { m.mat = M_PLASTIC; m.box(-0.5f, 0.8f, 0f, 0.07f, 0.8f, 0.07f); m.box(0.5f, 0.8f, 0f, 0.07f, 0.8f, 0.07f); m.box(0f, 1.62f, 0f, 0.6f, 0.09f, 0.1f)
                m.color(Pal.YELLOW); m.mat = M_GLOW; m.sphere(-0.5f, 1.72f, 0f, 0.09f, 10); m.sphere(0.5f, 1.72f, 0f, 0.09f, 10) }
            "CLOUD" -> { m.mat = M_MATTE; m.sphere(0f, 0.5f, 0f, 0.5f, 12); m.sphere(0.45f, 0.4f, 0f, 0.38f, 12); m.sphere(-0.45f, 0.4f, 0.05f, 0.36f, 12); m.sphere(0.1f, 0.75f, 0.1f, 0.34f, 12) }
            else -> {
                val shape = runCatching { Shape.valueOf(key) }.getOrNull()
                if (shape != null && shape.name.startsWith("TILE_")) { m.mat = M_PLASTIC; m.extrudeXY(outline(shape, smooth = true), -0.05f, 0.05f) }
                else m.box(0f, 0.5f, 0f, 0.5f, 0.5f, 0.5f)
            }
        }
        return m.toArray()
    }

    /** Tekis shakl chegarasi (birlik qutida, markazi (0, 0.5)). [smooth] — doira uchun ko'p nuqta. */
    fun outline(s: Shape, smooth: Boolean = false): List<Pair<Float, Float>> {
        fun reg(n: Int, r: Float, start: Double = PI / 2) = (0 until n).map { i -> val t = start + 2 * PI * i / n; (r * cos(t)).toFloat() to (0.5 + r * sin(t)).toFloat() }
        return when (s) {
            Shape.TILE_CIRCLE -> if (smooth) reg(40, 0.5f) else emptyList()
            Shape.TILE_SQUARE -> listOf(-0.42f to 0.08f, 0.42f to 0.08f, 0.42f to 0.92f, -0.42f to 0.92f)
            Shape.TILE_RECT -> listOf(-0.5f to 0.22f, 0.5f to 0.22f, 0.5f to 0.78f, -0.5f to 0.78f)
            Shape.TILE_TRIANGLE -> reg(3, 0.55f)
            Shape.TILE_RTRI -> listOf(-0.45f to 0.05f, 0.45f to 0.05f, -0.45f to 0.95f)
            Shape.TILE_PENTAGON -> reg(5, 0.5f)
            Shape.TILE_HEXAGON -> reg(6, 0.5f)
            Shape.TILE_RHOMBUS -> listOf(0f to 0f, 0.36f to 0.5f, 0f to 1f, -0.36f to 0.5f)
            Shape.TILE_STAR -> starPts(0.52f, 0.22f)
            else -> emptyList()
        }
    }

    private fun starPts(ro: Float, ri: Float) = (0 until 10).map { i -> val r = if (i % 2 == 0) ro else ri; val t = PI / 2 + PI * i / 5; (r * cos(t)).toFloat() to (0.5 + r * sin(t)).toFloat() }

    /** Simmetriya o'qining burchagi (radian, tik chiziqdan soat miliga teskari) — [Shapes.axes] tartibida. */
    fun axisAngle(s: Shape, i: Int): Float {
        val step = when (s) { Shape.TILE_SQUARE -> 45.0; Shape.TILE_RECT, Shape.TILE_RHOMBUS -> 90.0; Shape.TILE_TRIANGLE -> 60.0
            Shape.TILE_PENTAGON, Shape.TILE_STAR -> 36.0; Shape.TILE_HEXAGON -> 30.0; else -> 45.0 }
        return Math.toRadians(step * i).toFloat()
    }

    /** Ko'pyoqli uchlari (birlik o'lchamda). */
    fun vertices(s: Shape): List<Triple<Float, Float, Float>> = when (s) {
        Shape.CUBE -> listOf(-0.5f, 0.5f).flatMap { x -> listOf(0f, 1f).flatMap { y -> listOf(-0.5f, 0.5f).map { z -> Triple(x, y, z) } } }
        Shape.PYRAMID -> listOf(Triple(0f, 1f, 0f)) + listOf(-0.5f, 0.5f).flatMap { x -> listOf(-0.5f, 0.5f).map { z -> Triple(x, 0f, z) } }
        Shape.PRISM -> listOf(-0.5f, 0.5f).flatMap { z -> listOf(Triple(-0.5f, 0f, z), Triple(0.5f, 0f, z), Triple(0f, 0.87f, z)) }
        else -> emptyList()
    }

    private fun pyramid(m: MB) {
        val apex = floatArrayOf(0f, 1f, 0f)
        val b = listOf(floatArrayOf(-0.5f, 0f, -0.5f), floatArrayOf(0.5f, 0f, -0.5f), floatArrayOf(0.5f, 0f, 0.5f), floatArrayOf(-0.5f, 0f, 0.5f))
        for (i in 0 until 4) {
            val p0 = b[i]; val p1 = b[(i + 1) % 4]
            val mx = (p0[0] + p1[0]) / 2; val mz = (p0[2] + p1[2]) / 2
            m.tri(p0, p1, apex, MB.norm(mx, 0.5f, mz))
        }
        m.quad(b[0], b[1], b[2], b[3], MB.DOWN)
    }

    private fun hexPrism(m: MB) {
        val pts = (0 until 6).map { i -> val t = PI / 6 + PI * i / 3; floatArrayOf((0.5 * cos(t)).toFloat(), (0.5 * sin(t)).toFloat()) }
        for (i in 0 until 6) {
            val a = pts[i]; val b = pts[(i + 1) % 6]
            val n = MB.norm((a[0] + b[0]) / 2, 0f, (a[1] + b[1]) / 2)
            m.quad(floatArrayOf(a[0], 0f, a[1]), floatArrayOf(b[0], 0f, b[1]), floatArrayOf(b[0], 1f, b[1]), floatArrayOf(a[0], 1f, a[1]), n)
            m.tri(floatArrayOf(0f, 1f, 0f), floatArrayOf(a[0], 1f, a[1]), floatArrayOf(b[0], 1f, b[1]), MB.UP)
            m.tri(floatArrayOf(0f, 0f, 0f), floatArrayOf(a[0], 0f, a[1]), floatArrayOf(b[0], 0f, b[1]), MB.DOWN)
        }
    }

    private fun clock(m: MB) {
        m.color(Pal.WHITE); m.mat = M_PAPER; m.cylZ(0f, 0.5f, -0.04f, 0.47f, 0.06f, 40)
        m.itemColor(); m.color(Pal.INDIGO); m.mat = M_PLASTIC
        for (i in 0 until 36) { // gardish
            val t = 2 * PI * i / 36
            m.box((0.49 * cos(t)).toFloat(), (0.5 + 0.49 * sin(t)).toFloat(), 0.0f, 0.045f, 0.045f, 0.06f)
        }
        m.color(Pal.DARK); m.mat = M_MATTE
        for (i in 0 until 60) {
            val t = PI / 2 - 2 * PI * i / 60
            val big = i % 5 == 0
            val r = if (big) 0.405f else 0.42f
            val cx = (r * cos(t)).toFloat(); val cy = (0.5 + r * sin(t)).toFloat()
            m.box(cx, cy, 0.025f, if (big) 0.012f else 0.005f, if (big) 0.012f else 0.005f, 0.008f)
        }
        for (h in 1..12) {
            val t = PI / 2 - 2 * PI * h / 12
            val cx = (0.33 * cos(t)).toFloat(); val cy = (0.5 + 0.33 * sin(t)).toFloat()
            Glyphs.into(m, h.toString(), cx, cy - 0.045f, 0.035f, 0.09f, Pal.DARK)
        }
        m.color(Pal.DARK); m.mat = M_METAL; m.cylZ(0f, 0.5f, 0.02f, 0.03f, 0.04f, 12)
    }

    private fun ruler(m: MB, n: Int) {
        val step = if (n > 30) 10 else 1
        m.color(Pal.YELLOW); m.mat = M_WOOD; m.box(n / 2f, 0.6f, 0f, n / 2f + 0.4f, 0.6f, 0.12f)
        m.color(Pal.DARK); m.mat = M_MATTE
        for (i in 0..n) {
            val major = i % (if (step == 10) 10 else 5) == 0
            val h = if (major) 0.5f else 0.3f
            m.box(i.toFloat(), 1.2f - h / 2f, 0.125f, if (step == 10) 0.06f else 0.035f, h / 2f, 0.01f)
            if (i % step == 0) Glyphs.into(m, i.toString(), i.toFloat(), 0.12f, 0.13f, if (step == 10) 3.2f else 0.38f, Pal.DARK)
        }
    }

    private fun pencil(m: MB, n: Int) {
        val tip = minOf(1.5f, n * 0.25f)
        m.itemColor(); m.mat = M_PLASTIC
        m.box((n - tip) / 2f, 0.4f, 0f, (n - tip) / 2f, 0.4f, 0.4f)
        m.color(Pal.WOOD); m.mat = M_WOOD
        val t0 = n - tip
        for (i in 0 until 12) { // uchli konus X bo'ylab
            val a0 = 2 * PI.toFloat() * i / 12; val a1 = 2 * PI.toFloat() * (i + 1) / 12
            val p0 = floatArrayOf(t0, 0.4f + 0.4f * cos(a0), 0.4f * sin(a0)); val p1 = floatArrayOf(t0, 0.4f + 0.4f * cos(a1), 0.4f * sin(a1))
            val ap = floatArrayOf(n.toFloat(), 0.4f, 0f)
            m.tri(p0, p1, ap, MB.norm(0.4f / tip, cos((a0 + a1) / 2), sin((a0 + a1) / 2)))
        }
        m.color(Pal.PINK); m.mat = M_MATTE; m.box(-0.3f, 0.4f, 0f, 0.3f, 0.38f, 0.38f)
    }

    private fun grid(m: MB, pattern: String) {
        val rows = pattern.split('/')
        val nr = rows.size
        for ((r, row) in rows.withIndex()) for ((c, ch) in row.withIndex()) {
            val x = c - (row.length - 1) / 2f; val y = (nr - 1 - r) + 0.5f
            if (ch == '1') { m.itemColor(); m.mat = M_PLASTIC; m.box(x, y, 0f, 0.46f, 0.46f, 0.35f) }
            else { m.color(Pal.WHITE); m.mat = M_PAPER; m.box(x, y, -0.3f, 0.47f, 0.47f, 0.05f) }
        }
    }

    private fun coin(m: MB, v: Int) {
        m.itemColor(); m.mat = M_METAL; m.cylZ(0f, 0.5f, -0.06f, 0.5f, 0.12f, 32)
        m.cylZ(0f, 0.5f, 0.06f, 0.42f, 0.02f, 32)
        Glyphs.into(m, v.toString(), 0f, 0.36f, 0.09f, if (v >= 100) 0.2f else 0.32f, Pal.DARK)
    }

    private fun note(m: MB, v: Int) {
        m.color(0xFF7FC8A0.toInt()); m.mat = M_PAPER; m.box(0f, 0.5f, 0f, 1f, 0.5f, 0.02f)
        m.color(0xFF2E7D5B.toInt()); m.box(-0.7f, 0.5f, 0.022f, 0.18f, 0.35f, 0.004f)
        Glyphs.into(m, v.toString(), 0.15f, 0.32f, 0.03f, 0.36f, Pal.DARK)
    }

    private fun house(m: MB) {
        m.color(Pal.WHITE); m.mat = M_MATTE; m.box(0f, 0.3f, 0f, 0.4f, 0.3f, 0.4f)
        m.itemColor(); m.mat = M_PLASTIC
        val apex = floatArrayOf(0f, 1f, 0f)
        val b = listOf(floatArrayOf(-0.48f, 0.58f, -0.48f), floatArrayOf(0.48f, 0.58f, -0.48f), floatArrayOf(0.48f, 0.58f, 0.48f), floatArrayOf(-0.48f, 0.58f, 0.48f))
        for (i in 0 until 4) { val p0 = b[i]; val p1 = b[(i + 1) % 4]; m.tri(p0, p1, apex, MB.norm((p0[0] + p1[0]) / 2, 0.45f, (p0[2] + p1[2]) / 2)) }
        m.quad(b[0], b[1], b[2], b[3], MB.DOWN)
        m.color(Pal.BROWN); m.mat = M_WOOD; m.box(0f, 0.13f, 0.405f, 0.08f, 0.13f, 0.01f)
        m.color(0xFF9ED8FF.toInt()); m.mat = M_GLASS; m.box(-0.22f, 0.36f, 0.405f, 0.08f, 0.07f, 0.01f); m.box(0.22f, 0.36f, 0.405f, 0.08f, 0.07f, 0.01f)
    }

    /** Polda markaz atrofidagi burchak (radian) — test va joylash uchun. */
    fun angleOf(x: Float, z: Float) = atan2(x, -z)
}

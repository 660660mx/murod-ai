package uz.m1.v5.car

import uz.m1.v5.kernel.konter.MeshKit
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Mashina ichi (kabina) va piyoda odam uchun modellar. Mahalliy koordinata CarMesh bilan bir xil: x o'ng, y yuqori, −z oldinga.
 * Haydovchi chapda o'tiradi (ko'z: x −0.36, y 1.1, z 0.32). Kabina: asboblar paneli, kapot (kuzov rangi), oyna ustunlari,
 * tom, eshik panellari, o'rta konsol, yo'lovchi o'rindig'i, ko'zgular korpusi. Rul — alohida model (rul burchagiga buriladi).
 */
object CockpitMesh {
    val EYE = floatArrayOf(-0.36f, 1.1f, 0.32f)
    val WHEEL = floatArrayOf(-0.36f, 0.87f, -0.2f)
    /** Markaziy ekran: markaz, eni, bo'yi, orqaga og'ish (gradus). */
    val SCREEN = floatArrayOf(0.08f, 0.99f, -0.42f, 0.32f, 0.2f, 15f)
    /** Ko'zgular: x, y, z, eni, bo'yi, haydovchi tomon burilish (gradus). */
    val MIRROR_REAR = floatArrayOf(0f, 1.235f, -0.3f, 0.24f, 0.065f, -20f)
    val MIRROR_L = floatArrayOf(-1.0f, 0.98f, -0.42f, 0.17f, 0.11f, 32f)
    val MIRROR_R = floatArrayOf(1.0f, 0.98f, -0.42f, 0.17f, 0.11f, -42f)

    private const val DARK = 0.07f

    fun interior(): MeshData {
        val m = MeshData(0, 0)
        // Kapot: kuzov rangi (material 8), oyna ostidan old tomonga ozgina pasayadi.
        quad(m, floatArrayOf(-0.86f, 0.79f, -0.56f), floatArrayOf(0.86f, 0.79f, -0.56f), floatArrayOf(0.84f, 0.74f, -2.2f), floatArrayOf(-0.84f, 0.74f, -2.2f), 1f, 1f, 1f, 8f)
        // Asboblar paneli: yumshoq qora, ustki qismi to'qroq (oynada aks etmasin).
        Landmarks.box(m, 0f, -0.47f, 0.86f, 0.16f, 0.62f, 0.86f, 0.11f, 0.11f, 0.12f)
        Landmarks.box(m, 0f, -0.33f, 0.86f, 0.03f, 0.66f, 0.80f, 0.32f, 0.29f, 0.26f)  // yog'och/alyuminiy chiziq
        // Markaziy ekran oyog'i (ekran o'zi va ramkasi renderda, ekran burchagiga mos)
        beam(m, floatArrayOf(SCREEN[0], SCREEN[1] - 0.06f, SCREEN[2] - 0.05f), floatArrayOf(SCREEN[0], 0.84f, SCREEN[2] - 0.02f), 0.05f, DARK, DARK, DARK)
        // Rul ustuni
        beam(m, floatArrayOf(WHEEL[0], WHEEL[1] - 0.03f, WHEEL[2] - 0.03f), floatArrayOf(WHEEL[0], 0.78f, -0.42f), 0.05f, 0.1f, 0.1f, 0.11f)
        // Oyna ustunlari (A), o'rta ustunlar (B), tom
        for (s in floatArrayOf(-1f, 1f)) {
            beam(m, floatArrayOf(s * 0.84f, 0.80f, -0.56f), floatArrayOf(s * 0.72f, 1.31f, -0.2f), 0.07f, 0.16f, 0.16f, 0.17f)
            beam(m, floatArrayOf(s * 0.84f, 0.86f, 0.62f), floatArrayOf(s * 0.74f, 1.31f, 0.6f), 0.09f, 0.42f, 0.41f, 0.39f)
            // Eshik paneli va oyna tokchasi
            Landmarks.box(m, s * 0.86f, 0.35f, 0.04f, 0.95f, 0.3f, 0.82f, 0.13f, 0.13f, 0.14f)
            Landmarks.box(m, s * 0.83f, 0.35f, 0.05f, 0.95f, 0.82f, 0.87f, 0.2f, 0.19f, 0.18f)
            // Tutqich (qo'l qo'yish joyi)
            Landmarks.box(m, s * 0.79f, 0.3f, 0.04f, 0.3f, 0.6f, 0.65f, 0.25f, 0.23f, 0.21f)
        }
        // Tom ichi (och kulrang mato)
        quad(m, floatArrayOf(-0.76f, 1.31f, -0.22f), floatArrayOf(0.76f, 1.31f, -0.22f), floatArrayOf(0.76f, 1.33f, 1.05f), floatArrayOf(-0.76f, 1.33f, 1.05f), 0.5f, 0.49f, 0.47f, 0f)
        // Old oyna yuqori ramkasi
        Landmarks.box(m, 0f, -0.21f, 0.76f, 0.03f, 1.28f, 1.32f, 0.14f, 0.14f, 0.15f)
        // O'rta konsol va qo'l tayanchi
        Landmarks.box(m, 0.04f, 0.05f, 0.13f, 0.4f, 0.4f, 0.62f, 0.09f, 0.09f, 0.1f)
        Landmarks.box(m, 0.04f, 0.45f, 0.14f, 0.15f, 0.62f, 0.68f, 0.2f, 0.19f, 0.18f)
        // Yo'lovchi o'rindig'i (charm, to'q)
        Landmarks.box(m, 0.4f, 0.42f, 0.25f, 0.24f, 0.32f, 0.5f, 0.12f, 0.12f, 0.13f)
        beam(m, floatArrayOf(0.4f, 0.5f, 0.66f), floatArrayOf(0.4f, 1.05f, 0.76f), 0.46f, 0.13f, 0.13f, 0.14f)
        Landmarks.box(m, 0.4f, 0.79f, 0.13f, 0.06f, 1.08f, 1.24f, 0.13f, 0.13f, 0.14f)
        // Pol
        quad(m, floatArrayOf(-0.84f, 0.3f, -0.6f), floatArrayOf(0.84f, 0.3f, -0.6f), floatArrayOf(0.84f, 0.3f, 1.1f), floatArrayOf(-0.84f, 0.3f, 1.1f), 0.06f, 0.06f, 0.065f, 0f)
        // Ko'zgu oyoqlari (oynasi va korpusi renderda, ko'zgu burchagiga mos)
        beam(m, floatArrayOf(MIRROR_REAR[0], MIRROR_REAR[1] + 0.02f, MIRROR_REAR[2] - 0.02f), floatArrayOf(0f, 1.31f, -0.24f), 0.02f, DARK, DARK, DARK)
        for (mr in listOf(MIRROR_L, MIRROR_R)) beam(m, floatArrayOf(mr[0] * 0.95f, mr[1] - 0.03f, mr[2] - 0.04f), floatArrayOf(mr[0] * 0.86f, 0.84f, mr[2] - 0.08f), 0.035f, DARK, DARK, DARK)
        return m
    }

    /** Rul: halqa (r 0.18), 3 ta parrak, o'rta qism. Mahalliy: halqa XY tekisligida, +Z — haydovchiga. */
    fun wheel(): MeshData {
        val m = MeshData(0, 0)
        val seg = 28; val tube = 8; val R = 0.17f; val r = 0.022f
        for (i in 0 until seg) for (j in 0 until tube) {
            fun p(ii: Int, jj: Int): FloatArray {
                val a = (ii % seg) * 2 * Math.PI.toFloat() / seg; val b = (jj % tube) * 2 * Math.PI.toFloat() / tube
                val cx = cos(a); val cy = sin(a)
                val nx = cx * cos(b); val ny = cy * cos(b); val nz = sin(b)
                return floatArrayOf(cx * (R + r * cos(b)), cy * (R + r * cos(b)), r * sin(b), nx, ny, nz)
            }
            val q = arrayOf(p(i, j), p(i + 1, j), p(i + 1, j + 1), p(i, j + 1))
            // Ushlash joylari (yon tomonlar) charm, qolgani to'q
            val grip = abs(cos(i * 2 * Math.PI / seg)) > 0.55
            val c = if (grip) 0.06f else 0.1f
            for (k in intArrayOf(0, 1, 2, 0, 2, 3)) m.vert(q[k][0], q[k][1], q[k][2], q[k][3], q[k][4], q[k][5], c, c, c * 1.05f, 0f, 0f, 0f)
        }
        // Parraklar: chapga, o'ngga, pastga
        for (deg in floatArrayOf(180f, 0f, 270f)) {
            val a = Math.toRadians(deg.toDouble()).toFloat()
            beam(m, floatArrayOf(cos(a) * 0.05f, sin(a) * 0.05f, -0.01f), floatArrayOf(cos(a) * (R - 0.01f), sin(a) * (R - 0.01f), 0f), 0.035f, 0.14f, 0.14f, 0.15f)
        }
        // O'rta qism (yostiqcha) va belgisiz nishon
        Landmarks.box(m, 0f, -0.015f, 0.06f, 0.025f, -0.05f, 0.05f, 0.09f, 0.09f, 0.1f)
        Landmarks.box(m, 0f, 0.012f, 0.02f, 0.002f, -0.012f, 0.012f, 0.6f, 0.62f, 0.65f)
        return m
    }

    /** Ekran va ko'zgu uchun birlik to'rtburchak [-0.5, 0.5]² (XY), +Z ga qaragan: x, y, z, u, v. */
    val QUAD = floatArrayOf(
        -0.5f, -0.5f, 0f, 0f, 1f, 0.5f, -0.5f, 0f, 1f, 1f, 0.5f, 0.5f, 0f, 1f, 0f,
        -0.5f, -0.5f, 0f, 0f, 1f, 0.5f, 0.5f, 0f, 1f, 0f, -0.5f, 0.5f, 0f, 0f, 0f,
    )

    /** Piyoda odam qismlari uchun: birlik kub va shar (material 13 — rang uBody dan). */
    fun cube(): MeshData = fromKit(MeshKit.cube())
    fun sphere(): MeshData = fromKit(MeshKit.sphere(14))

    private fun fromKit(a: FloatArray): MeshData {
        val m = MeshData(0, 0)
        var i = 0
        while (i + 5 < a.size) { m.vert(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5], 1f, 1f, 1f, 0f, 0f, 13f); i += 6 }
        return m
    }

    private fun quad(m: MeshData, a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, r: Float, g: Float, bl: Float, mat: Float) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = d[0] - a[0]; val vy = d[1] - a[1]; val vz = d[2] - a[2]
        var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
        val l = hypot(hypot(nx, ny), nz).coerceAtLeast(1e-6f); nx /= l; ny /= l; nz /= l
        if (ny < 0) { nx = -nx; ny = -ny; nz = -nz }
        for (p in arrayOf(a, b, c, a, c, d)) m.vert(p[0], p[1], p[2], nx, ny, nz, r, g, bl, 0f, 0f, mat)
    }

    /** Ikki nuqta orasidagi to'rtburchak kesimli brus ([t] — qalinligi). */
    fun beam(m: MeshData, a: FloatArray, b: FloatArray, t: Float, r: Float, g: Float, bl: Float) {
        val dx = b[0] - a[0]; val dy = b[1] - a[1]; val dz = b[2] - a[2]
        val len = hypot(hypot(dx, dy), dz).coerceAtLeast(1e-5f)
        val f = floatArrayOf(dx / len, dy / len, dz / len)
        val up = if (kotlin.math.abs(f[1]) > 0.9f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(0f, 1f, 0f)
        val s = norm(cross(f, up)); val u = cross(s, f)
        val h = t / 2
        val corners = Array(8) { k ->
            val sx = if (k and 1 == 0) -h else h; val sy = if (k and 2 == 0) -h else h; val base = if (k and 4 == 0) a else b
            floatArrayOf(base[0] + s[0] * sx + u[0] * sy, base[1] + s[1] * sx + u[1] * sy, base[2] + s[2] * sx + u[2] * sy)
        }
        fun face(i0: Int, i1: Int, i2: Int, i3: Int, n: FloatArray) {
            for (k in intArrayOf(i0, i1, i2, i0, i2, i3)) m.vert(corners[k][0], corners[k][1], corners[k][2], n[0], n[1], n[2], r, g, bl, 0f, 0f, 0f)
        }
        val ns = floatArrayOf(-s[0], -s[1], -s[2]); val nu = floatArrayOf(-u[0], -u[1], -u[2])
        face(0, 2, 6, 4, ns); face(1, 5, 7, 3, s); face(0, 4, 5, 1, nu); face(2, 3, 7, 6, u)
        face(0, 1, 3, 2, floatArrayOf(-f[0], -f[1], -f[2])); face(4, 6, 7, 5, f)
    }

    private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun norm(v: FloatArray): FloatArray { val l = hypot(hypot(v[0], v[1]), v[2]).coerceAtLeast(1e-6f); return floatArrayOf(v[0] / l, v[1] / l, v[2] / l) }
    private fun abs(v: Double) = kotlin.math.abs(v)
}

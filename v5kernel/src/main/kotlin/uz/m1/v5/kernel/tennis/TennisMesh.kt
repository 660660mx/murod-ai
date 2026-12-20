package uz.m1.v5.kernel.tennis

import uz.m1.v5.kernel.konter.M
import uz.m1.v5.kernel.konter.MeshKit
import kotlin.math.sqrt

/**
 * Tennis geometriyasi (Android'siz — JVM'da tekshiriladi va rasmga olinadi). Uchlik: joy 3, normal 3, material 1, rang 3.
 * Materiallar: 0 oddiy, 1 stol usti (oq chiziqlar shaderda), 2 zal poli, 3 to'r matosi, 4 to'siq, 5 yog'och, 6 to'p, 7 rezina, 8 zal devori.
 */
object TennisMesh {
    const val STRIDE = 10

    /** Stol, to'r va (virtual rejimda) sport zali. */
    fun static(ar: Boolean): FloatArray {
        val out = ArrayList<Float>(30000)
        val cube = MeshKit.cube()
        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, mat: Float, r: Float, g: Float, b: Float) {
            for (v in 0 until cube.size / 6) {
                val p = v * 6
                out += x0 + (cube[p] + 0.5f) * (x1 - x0); out += y0 + (cube[p + 1] + 0.5f) * (y1 - y0); out += z0 + (cube[p + 2] + 0.5f) * (z1 - z0)
                out += cube[p + 3]; out += cube[p + 4]; out += cube[p + 5]; out += mat; out += r; out += g; out += b
            }
        }
        val L = Table.L; val W = Table.W; val H = Table.H
        // Stol usti (ko'k) va qora qirrasi.
        box(-W, H - 0.025f, -L, W, H, L, 1f, 0.07f, 0.2f, 0.42f)
        box(-W - 0.004f, H - 0.045f, -L - 0.004f, W + 0.004f, H - 0.025f, L + 0.004f, 0f, 0.05f, 0.05f, 0.06f)
        // Oyoqlar va ostki rama.
        for (sx in listOf(-1f, 1f)) for (sz in listOf(-1f, 1f)) box(sx * (W - 0.12f) - 0.025f, 0f, sz * (L - 0.25f) - 0.025f, sx * (W - 0.12f) + 0.025f, H - 0.045f, sz * (L - 0.25f) + 0.025f, 0f, 0.12f, 0.12f, 0.13f)
        for (sz in listOf(-1f, 1f)) box(-W + 0.1f, 0.12f, sz * (L - 0.25f) - 0.02f, W - 0.1f, 0.16f, sz * (L - 0.25f) + 0.02f, 0f, 0.12f, 0.12f, 0.13f)
        // To'r: ustunlar, yuqori oq tasma, mato.
        for (sx in listOf(-1f, 1f)) box(sx * (W + 0.15f) - 0.012f, H - 0.04f, -0.012f, sx * (W + 0.15f) + 0.012f, H + Table.NET, 0.012f, 0f, 0.1f, 0.1f, 0.12f)
        box(-W - 0.15f, H + Table.NET - 0.012f, -0.004f, W + 0.15f, H + Table.NET, 0.004f, 0f, 0.95f, 0.95f, 0.95f)
        box(-W - 0.15f, H, -0.002f, W + 0.15f, H + Table.NET - 0.012f, 0.002f, 3f, 0.08f, 0.08f, 0.1f)
        if (!ar) {
            // Sport zali: pol (taxta), to'siqlar (bannerlar), devorlar.
            box(-7f, -0.02f, -9f, 7f, 0f, 9f, 2f, 0.5f, 0.17f, 0.12f)
            for (sz in listOf(-1f, 1f)) box(-4.5f, 0f, sz * 6f - 0.03f, 4.5f, 0.7f, sz * 6f + 0.03f, 4f, 0.08f, 0.18f, 0.4f)
            for (sx in listOf(-1f, 1f)) box(sx * 4.5f - 0.03f, 0f, -6f, sx * 4.5f + 0.03f, 0.7f, 6f, 4f, 0.08f, 0.18f, 0.4f)
            box(-7f, 0f, -9.1f, 7f, 6f, -9f, 8f, 0.2f, 0.25f, 0.33f)
            for (sx in listOf(-1f, 1f)) box(sx * 7f - 0.05f, 0f, -9f, sx * 7f + 0.05f, 6f, 9f, 8f, 0.2f, 0.25f, 0.33f)
        }
        return out.toFloatArray()
    }

    class Part(val model: FloatArray, val r: Float, val g: Float, val b: Float, val mat: Float, val sphere: Boolean)

    /**
     * Raketka qismlari: [p] = (x, y, z, nx, ny, nz) — markaz va yuz normali. Yog'och asos, old rezina ([r], [g], [b]),
     * orqa qora rezina, dasta pastda (raketka "yuqorisi" dunyo yuqorisiga yaqin).
     */
    fun racket(p: FloatArray, r: Float, g: Float, b: Float, backR: Float = 0.06f, backG: Float = 0.06f, backB: Float = 0.07f): List<Part> {
        val nx = p[3]; val ny = p[4]; val nz = p[5]
        var ux = 0f; var uy = 1f; var uz = 0f
        val d = ux * nx + uy * ny + uz * nz
        ux -= d * nx; uy -= d * ny; uz -= d * nz
        val ul = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-4f); ux /= ul; uy /= ul; uz /= ul
        val xx = uy * nz - uz * ny; val xy = uz * nx - ux * nz; val xz = ux * ny - uy * nx
        val basis = floatArrayOf(xx, xy, xz, 0f, ux, uy, uz, 0f, nx, ny, nz, 0f, p[0], p[1], p[2], 1f)
        fun part(tx: Float, ty: Float, tz: Float, sx: Float, sy: Float, sz: Float, cr: Float, cg: Float, cb: Float, sphere: Boolean, mat: Float) =
            Part(M.mul(basis, M.mul(M.translate(tx, ty, tz), M.scale(sx, sy, sz))), cr, cg, cb, mat, sphere)
        return listOf(
            part(0f, 0f, 0f, 0.158f, 0.15f, 0.006f, 0.55f, 0.4f, 0.25f, true, 5f),            // yog'och asos
            part(0f, 0f, 0.0035f, 0.152f, 0.144f, 0.003f, r, g, b, true, 7f),                 // old rezina
            part(0f, 0f, -0.0035f, 0.152f, 0.144f, 0.003f, backR, backG, backB, true, 7f),   // orqa rezina
            part(0f, -0.125f, 0f, 0.026f, 0.1f, 0.022f, 0.62f, 0.45f, 0.27f, false, 5f),      // dasta
        )
    }
}

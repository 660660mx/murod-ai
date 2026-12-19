package uz.m1.v5.car

/**
 * Umumiy sedan modeli (hech qaysi brend emas): kuzov, kabina oynalari, g'ildiraklar, faralar va orqa chiroqlar.
 * Mahalliy koordinata: x o'ng, y yuqori, −z oldinga. Rang — material 8 (kuzov rangi uniform orqali almashtiriladi).
 * Materiallar: 8 kuzov (uBody rangi), 9 oyna, 10 g'ildirak, 11 fara (oldingi chiroq), 12 orqa chiroq.
 */
object CarMesh {
    fun build(): MeshData {
        val m = MeshData(0, 0)
        val w = 0.9f
        // Pastki kuzov (silliqroq: old va orqa pastroq)
        Landmarks.box(m, 0f, 0f, w, 2.25f, 0.28f, 0.78f, 1f, 1f, 1f, 8f)
        Landmarks.box(m, 0f, -1.95f, w * 0.98f, 0.3f, 0.3f, 0.72f, 1f, 1f, 1f, 8f)
        // Kabina: oyna qatlami va tom
        trapezoid(m, -0.55f, 1.05f, 0.78f, 1.28f, w * 0.92f, w * 0.78f)
        Landmarks.box(m, 0f, 0.3f, w * 0.78f, 0.72f, 1.28f, 1.36f, 1f, 1f, 1f, 8f)
        // G'ildiraklar
        for (sx in floatArrayOf(-1f, 1f)) for (sz in floatArrayOf(-1.4f, 1.35f)) {
            wheel(m, sx * (w - 0.02f), 0.31f, sz, sx)
        }
        // Faralar va orqa chiroqlar
        Landmarks.box(m, -0.6f, -2.26f, 0.22f, 0.02f, 0.55f, 0.66f, 1f, 1f, 0.95f, 11f)
        Landmarks.box(m, 0.6f, -2.26f, 0.22f, 0.02f, 0.55f, 0.66f, 1f, 1f, 0.95f, 11f)
        Landmarks.box(m, -0.65f, 2.26f, 0.2f, 0.02f, 0.6f, 0.7f, 0.9f, 0.05f, 0.05f, 12f)
        Landmarks.box(m, 0.65f, 2.26f, 0.2f, 0.02f, 0.6f, 0.7f, 0.9f, 0.05f, 0.05f, 12f)
        // Raqam belgisi
        Landmarks.box(m, 0f, 2.255f, 0.26f, 0.01f, 0.4f, 0.52f, 0.95f, 0.95f, 0.95f, 0f)
        return m
    }

    /** Oynali kabina: pastki to'rtburchakdan yuqoriga torayadi. */
    private fun trapezoid(m: MeshData, zFront: Float, zBack: Float, y0: Float, y1: Float, w0: Float, w1: Float) {
        val zf1 = zFront + 0.45f; val zb1 = zBack - 0.3f
        val p = arrayOf(
            floatArrayOf(-w0, y0, zFront), floatArrayOf(w0, y0, zFront), floatArrayOf(w0, y0, zBack), floatArrayOf(-w0, y0, zBack),
            floatArrayOf(-w1, y1, zf1), floatArrayOf(w1, y1, zf1), floatArrayOf(w1, y1, zb1), floatArrayOf(-w1, y1, zb1),
        )
        fun q(a: Int, b: Int, c: Int, d: Int, nx: Float, ny: Float, nz: Float) {
            for (i in intArrayOf(a, b, c, a, c, d)) m.vert(p[i][0], p[i][1], p[i][2], nx, ny, nz, 0.1f, 0.13f, 0.16f, 0f, 0f, 9f)
        }
        q(0, 1, 5, 4, 0f, 0.7f, -0.7f)   // old oyna
        q(2, 3, 7, 6, 0f, 0.6f, 0.8f)    // orqa oyna
        q(1, 2, 6, 5, 1f, 0.1f, 0f)      // o'ng
        q(3, 0, 4, 7, -1f, 0.1f, 0f)     // chap
    }

    private fun wheel(m: MeshData, x: Float, y: Float, z: Float, side: Float) {
        val seg = 12; val r = 0.31f; val hw = 0.11f
        for (i in 0 until seg) {
            val a0 = (i * 2 * Math.PI / seg).toFloat(); val a1 = ((i + 1) * 2 * Math.PI / seg).toFloat()
            val y0 = y + kotlin.math.sin(a0) * r; val z0 = z + kotlin.math.cos(a0) * r
            val y1 = y + kotlin.math.sin(a1) * r; val z1 = z + kotlin.math.cos(a1) * r
            val ny = kotlin.math.sin((a0 + a1) / 2); val nz = kotlin.math.cos((a0 + a1) / 2)
            // Shina
            for (v in arrayOf(floatArrayOf(x - hw, y0, z0), floatArrayOf(x + hw, y1, z1), floatArrayOf(x + hw, y0, z0), floatArrayOf(x - hw, y0, z0), floatArrayOf(x - hw, y1, z1), floatArrayOf(x + hw, y1, z1)))
                m.vert(v[0], v[1], v[2], 0f, ny, nz, 0.06f, 0.06f, 0.06f, 0f, 0f, 10f)
            // Disk (tashqi tomon)
            val ox = x + side * hw
            m.vert(ox, y, z, side, 0f, 0f, 0.55f, 0.56f, 0.58f, 0f, 0f, 10f)
            m.vert(ox, y0 * 0.6f + y * 0.4f, z0 * 0.6f + z * 0.4f, side, 0f, 0f, 0.55f, 0.56f, 0.58f, 0f, 0f, 10f)
            m.vert(ox, y1 * 0.6f + y * 0.4f, z1 * 0.6f + z * 0.4f, side, 0f, 0f, 0.55f, 0.56f, 0.58f, 0f, 0f, 10f)
        }
    }
}

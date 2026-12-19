package uz.m1.v5.kernel.car

/** Ko'pburchakni uchburchaklarga bo'lish (quloq kesish). Bino tomlari uchun. Natija — indekslar uchligi. */
object Triangulate {
    fun ear(xs: FloatArray, zs: FloatArray): IntArray {
        val n = xs.size
        if (n < 3) return IntArray(0)
        // Yo'nalish: maydon ishorasi
        var area = 0f
        for (i in 0 until n) { val j = (i + 1) % n; area += xs[i] * zs[j] - xs[j] * zs[i] }
        val idx = ArrayList<Int>(n).apply { for (i in 0 until n) add(if (area > 0) i else n - 1 - i) }
        val out = ArrayList<Int>((n - 2) * 3)
        var guard = 0
        while (idx.size > 3 && guard++ < n * n) {
            var cut = false
            for (k in idx.indices) {
                val a = idx[(k + idx.size - 1) % idx.size]; val b = idx[k]; val c = idx[(k + 1) % idx.size]
                val cr = (xs[b] - xs[a]) * (zs[c] - zs[a]) - (zs[b] - zs[a]) * (xs[c] - xs[a])
                if (cr <= 1e-6f) continue
                var inside = false
                for (p in idx) {
                    if (p == a || p == b || p == c) continue
                    if (inTri(xs[p], zs[p], xs[a], zs[a], xs[b], zs[b], xs[c], zs[c])) { inside = true; break }
                }
                if (inside) continue
                out += a; out += b; out += c
                idx.removeAt(k); cut = true; break
            }
            if (!cut) break
        }
        if (idx.size == 3) { out += idx[0]; out += idx[1]; out += idx[2] }
        else if (idx.size > 3) for (k in 1 until idx.size - 1) { out += idx[0]; out += idx[k]; out += idx[k + 1] } // zaxira: yelpig'ich
        return out.toIntArray()
    }

    private fun inTri(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float): Boolean {
        val d1 = (px - bx) * (az - bz) - (ax - bx) * (pz - bz)
        val d2 = (px - cx) * (bz - cz) - (bx - cx) * (pz - cz)
        val d3 = (px - ax) * (cz - az) - (cx - ax) * (pz - az)
        val neg = d1 < 0 || d2 < 0 || d3 < 0; val pos = d1 > 0 || d2 > 0 || d3 > 0
        return !(neg && pos)
    }
}

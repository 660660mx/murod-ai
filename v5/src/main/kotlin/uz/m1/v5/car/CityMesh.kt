package uz.m1.v5.car

import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.RoadKind
import uz.m1.v5.kernel.car.Triangulate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Shahar bo'lagi (chunk) geometriyasi — fon oqimida quriladi, GL oqimida yuklanadi.
 * Cho'qqi: pos(3) normal(3) rang(3) uv(2) material(1) = 12 float.
 * Materiallar: 0 tekis, 1 asfalt (u: −1..1 ko'ndalang, v: metr bo'ylab, rang.b = bo'laklar), 2 bino devori (u, v metr), 3 tom,
 * 4 yorug'lik chiqaruvchi (oyna/chiroq), 5 daraxt barg, 6 piyodalar yo'lagi, 7 relslar.
 */
class MeshData(val cx: Int, val cz: Int) {
    var v = FloatArray(1 shl 14); var n = 0
    val vertexCount get() = n / STRIDE
    fun ensure(k: Int) { if (n + k > v.size) v = v.copyOf(maxOf(v.size * 2, n + k)) }
    fun vert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float, u: Float, w: Float, m: Float) {
        ensure(STRIDE)
        val a = v; var i = n
        a[i++] = x; a[i++] = y; a[i++] = z; a[i++] = nx; a[i++] = ny; a[i++] = nz; a[i++] = r; a[i++] = g; a[i++] = b; a[i++] = u; a[i++] = w; a[i++] = m
        n = i
    }
    companion object { const val STRIDE = 12 }
}

object CityMesh {
    const val CHUNK = 200f

    private fun hash(i: Int): Float { var h = i * 374761393 + 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }

    // Toshkent binolari ranglari: oq panel, krem, och jigarrang, kulrang beton, sariq g'isht.
    private val WALLS = arrayOf(
        floatArrayOf(0.86f, 0.84f, 0.79f), floatArrayOf(0.90f, 0.85f, 0.72f), floatArrayOf(0.78f, 0.70f, 0.60f), floatArrayOf(0.70f, 0.70f, 0.68f),
        floatArrayOf(0.85f, 0.76f, 0.58f), floatArrayOf(0.93f, 0.92f, 0.88f), floatArrayOf(0.66f, 0.56f, 0.47f), floatArrayOf(0.80f, 0.82f, 0.84f),
    )

    fun build(city: CityData, cx: Int, cz: Int): MeshData {
        val m = MeshData(cx, cz)
        val x0 = cx * CHUNK; val z0 = cz * CHUNK; val x1 = x0 + CHUNK; val z1 = z0 + CHUNK
        // Yer
        val gr = 0.42f; val gg = 0.42f; val gb = 0.38f
        quadUp(m, x0, z0, x1, z1, 0f, gr, gg, gb, 0f)
        // Yo'llar: bo'lakka tegishli kesmalar (kesma o'rtasi shu bo'lakda bo'lsa — takrorlanmasin).
        val roads = HashSet<Int>()
        city.roadsIn(x0 - 20, z0 - 20, x1 + 20, z1 + 20, roads)
        val order = roads.sortedByDescending { city.roads[it].kind } // kichik yo'llar avval, katta yo'llar ustida
        for (ri in order) {
            val r = city.roads[ri]
            val w = r.width / 2
            val y = 0.03f + (8 - r.kind) * 0.004f
            val (mat, cr, cg, cb) = when (r.kind) {
                RoadKind.FOOT -> Quad(6f, 0.62f, 0.6f, 0.56f)
                RoadKind.RAIL -> Quad(7f, 0.36f, 0.31f, 0.27f)
                else -> Quad(1f, 0.2f, 0.2f, 0.21f)
            }
            val lanes = RoadKind.LANES[r.kind].toFloat()
            val cbl = if (mat == 1f) lanes else cb
            var along = 0f
            for (s in 0 until r.xs.size - 1) {
                val ax = r.xs[s]; val az = r.zs[s]; val bx = r.xs[s + 1]; val bz = r.zs[s + 1]
                val len = hypot(bx - ax, bz - az)
                val mx = (ax + bx) / 2; val mz = (az + bz) / 2
                if (mx < x0 || mx >= x1 || mz < z0 || mz >= z1 || len < 0.05f) { along += len; continue }
                val dx = (bx - ax) / len; val dz = (bz - az) / len
                val nx = -dz * w; val nz = dx * w
                // Kesma uchlari biroz uzaytiriladi — burilishda bo'shliq qolmasin.
                val ex = dx * w * 0.5f; val ez = dz * w * 0.5f
                val pax = ax - ex; val paz = az - ez; val pbx = bx + ex; val pbz = bz + ez
                val v0 = along - w * 0.5f; val v1 = along + len + w * 0.5f
                m.vert(pax - nx, y, paz - nz, 0f, 1f, 0f, cr, cg, cbl, -1f, v0, mat)
                m.vert(pbx - nx, y, pbz - nz, 0f, 1f, 0f, cr, cg, cbl, -1f, v1, mat)
                m.vert(pbx + nx, y, pbz + nz, 0f, 1f, 0f, cr, cg, cbl, 1f, v1, mat)
                m.vert(pax - nx, y, paz - nz, 0f, 1f, 0f, cr, cg, cbl, -1f, v0, mat)
                m.vert(pbx + nx, y, pbz + nz, 0f, 1f, 0f, cr, cg, cbl, 1f, v1, mat)
                m.vert(pax + nx, y, paz + nz, 0f, 1f, 0f, cr, cg, cbl, 1f, v0, mat)
                // Yo'lak va daraxtlar katta ko'chalar bo'yida
                if (r.kind in RoadKind.PRIMARY..RoadKind.RESIDENTIAL) {
                    val sw = 2.2f
                    for (side in intArrayOf(-1, 1)) {
                        val ox = -dz * side; val oz = dx * side
                        val i0 = w; val i1 = w + sw
                        val sy = 0.12f
                        m.vert(ax + ox * i0, sy, az + oz * i0, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        m.vert(bx + ox * i0, sy, bz + oz * i0, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        m.vert(bx + ox * i1, sy, bz + oz * i1, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        m.vert(ax + ox * i0, sy, az + oz * i0, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        m.vert(bx + ox * i1, sy, bz + oz * i1, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        m.vert(ax + ox * i1, sy, az + oz * i1, 0f, 1f, 0f, 0.58f, 0.57f, 0.54f, 0f, 0f, 6f)
                        // Daraxtlar har ~13 m (Toshkent ko'chalari yashil)
                        var t = (13f - (along % 13f)) % 13f
                        while (t < len) {
                            val k = ri * 131 + s * 17 + (t * 10).toInt() + side
                            val px = ax + dx * t + ox * (w + sw + 1.2f + hash(k) * 0.8f)
                            val pz = az + dz * t + oz * (w + sw + 1.2f + hash(k) * 0.8f)
                            if (hash(k + 7) > 0.18f) tree(m, px, pz, 5f + hash(k + 3) * 5f, k)
                            t += 11f + hash(k + 5) * 5f
                        }
                    }
                    // Ko'cha chiroqlari (har ~32 m, o'ng tomonda)
                    var t = (32f - (along % 32f)) % 32f
                    while (t < len) {
                        val px = ax + dx * t + -dz * (w + 0.6f); val pz = az + dz * t + dx * (w + 0.6f)
                        lamp(m, px, pz, -dz, dx)
                        t += 32f
                    }
                }
                along += len
            }
        }
        // Binolar: markazi shu bo'lakda bo'lganlari
        val bs = HashSet<Int>()
        city.buildingsIn(x0, z0, x1, z1, bs)
        for (bi in bs) {
            val b = city.buildings[bi]
            val mx = (b.minX + b.maxX) / 2; val mz = (b.minZ + b.maxZ) / 2
            if (mx < x0 || mx >= x1 || mz < z0 || mz >= z1) continue
            building(m, b, bi)
        }
        for (l in city.landmarks) if (l.x >= x0 && l.x < x1 && l.z >= z0 && l.z < z1) Landmarks.build(m, l)
        return m
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

    fun quadUp(m: MeshData, x0: Float, z0: Float, x1: Float, z1: Float, y: Float, r: Float, g: Float, b: Float, mat: Float) {
        m.vert(x0, y, z0, 0f, 1f, 0f, r, g, b, x0, z0, mat); m.vert(x0, y, z1, 0f, 1f, 0f, r, g, b, x0, z1, mat); m.vert(x1, y, z1, 0f, 1f, 0f, r, g, b, x1, z1, mat)
        m.vert(x0, y, z0, 0f, 1f, 0f, r, g, b, x0, z0, mat); m.vert(x1, y, z1, 0f, 1f, 0f, r, g, b, x1, z1, mat); m.vert(x1, y, z0, 0f, 1f, 0f, r, g, b, x1, z0, mat)
    }

    private fun building(m: MeshData, b: CityData.Building, id: Int) {
        val h = b.height
        val c = when (b.type) {
            1 -> WALLS[(id % 3) + 1]
            2 -> WALLS[if (hash(id) > 0.5f) 0 else 5]
            4 -> WALLS[3]
            else -> WALLS[(hash(id) * WALLS.size).toInt().coerceIn(0, WALLS.size - 1)]
        }
        val shade = 0.92f + hash(id + 9) * 0.16f
        val r = c[0] * shade; val g = c[1] * shade; val bl = c[2] * shade
        val n = b.xs.size
        var u = 0f
        // Devorlar (soat strelkasiga qarshi tartib → tashqi normal)
        var area = 0f
        for (i in 0 until n) { val j = (i + 1) % n; area += b.xs[i] * b.zs[j] - b.xs[j] * b.zs[i] }
        val sgn = if (area > 0) 1f else -1f
        // Uylarda deraza naqshi kam (material 2, rang orqali qavat balandligi beriladi: uv bilan)
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ax = b.xs[i]; val az = b.zs[i]; val bx = b.xs[j]; val bz = b.zs[j]
            val len = hypot(bx - ax, bz - az); if (len < 0.05f) continue
            // Tashqi normal: (dz, −dx)·sgn (maydon ishorasiga qarab)
            val nx = (bz - az) / len * sgn; val nz = -(bx - ax) / len * sgn
            val u1 = u + len
            m.vert(ax, 0f, az, nx, 0f, nz, r, g, bl, u, 0f, 2f); m.vert(bx, 0f, bz, nx, 0f, nz, r, g, bl, u1, 0f, 2f); m.vert(bx, h, bz, nx, 0f, nz, r, g, bl, u1, h, 2f)
            m.vert(ax, 0f, az, nx, 0f, nz, r, g, bl, u, 0f, 2f); m.vert(bx, h, bz, nx, 0f, nz, r, g, bl, u1, h, 2f); m.vert(ax, h, az, nx, 0f, nz, r, g, bl, u, h, 2f)
            u = u1
        }
        // Tom
        val tri = Triangulate.ear(b.xs, b.zs)
        val rr = r * 0.62f; val rg = g * 0.6f; val rb = bl * 0.58f
        for (k in tri.indices step 3) {
            // Yuqoriga qaragan tartib
            val a0 = tri[k]; val a1 = tri[k + 1]; val a2 = tri[k + 2]
            m.vert(b.xs[a0], h, b.zs[a0], 0f, 1f, 0f, rr, rg, rb, b.xs[a0], b.zs[a0], 3f)
            m.vert(b.xs[a1], h, b.zs[a1], 0f, 1f, 0f, rr, rg, rb, b.xs[a1], b.zs[a1], 3f)
            m.vert(b.xs[a2], h, b.zs[a2], 0f, 1f, 0f, rr, rg, rb, b.xs[a2], b.zs[a2], 3f)
        }
    }

    /** Past poligonli daraxt: tana (4 qirra) va toj (oktaedr). */
    private fun tree(m: MeshData, x: Float, z: Float, h: Float, k: Int) {
        val tw = 0.18f; val th = h * 0.4f
        prism(m, x, z, tw, 0f, th, 4, 0.36f, 0.27f, 0.2f, 0f)
        val cr = h * 0.32f; val cy = th + cr * 0.9f
        val g = 0.25f + hash(k) * 0.12f
        val pts = arrayOf(floatArrayOf(cr, 0f, 0f), floatArrayOf(0f, 0f, cr), floatArrayOf(-cr, 0f, 0f), floatArrayOf(0f, 0f, -cr))
        for (i in 0 until 4) {
            val p = pts[i]; val q = pts[(i + 1) % 4]
            for (top in intArrayOf(1, -1)) {
                val ty = top * cr * 1.25f
                val nx = (p[0] + q[0]) * 0.5f; val nz = (p[2] + q[2]) * 0.5f; val nl = hypot(nx, nz)
                val ny = top * 0.6f
                val a = if (top > 0) p else q; val bq = if (top > 0) q else p
                m.vert(x + a[0], cy, z + a[2], nx / nl, ny, nz / nl, 0.2f, g + 0.05f, 0.12f, 0f, 0f, 5f)
                m.vert(x + bq[0], cy, z + bq[2], nx / nl, ny, nz / nl, 0.2f, g + 0.05f, 0.12f, 0f, 0f, 5f)
                m.vert(x, cy + ty, z, 0f, top.toFloat(), 0f, 0.24f, g + 0.12f, 0.14f, 0f, 0f, 5f)
            }
        }
    }

    private fun lamp(m: MeshData, x: Float, z: Float, ox: Float, oz: Float) {
        prism(m, x, z, 0.08f, 0f, 8f, 4, 0.3f, 0.3f, 0.32f, 0f)
        // Chiroq (yorug'lik chiqaradi)
        val lx = x - ox * 1.2f; val lz = z - oz * 1.2f
        prism(m, lx, lz, 0.25f, 7.7f, 7.9f, 4, 1f, 0.85f, 0.6f, 4f)
    }

    /** Tik prizma (silindr taxmini). */
    fun prism(m: MeshData, x: Float, z: Float, rad: Float, y0: Float, y1: Float, sides: Int, r: Float, g: Float, b: Float, mat: Float, rTop: Float = rad) {
        for (i in 0 until sides) {
            val a0 = (i * 2 * PI / sides).toFloat(); val a1 = ((i + 1) * 2 * PI / sides).toFloat(); val am = (a0 + a1) / 2
            val nx = cos(am); val nz = sin(am)
            m.vert(x + cos(a0) * rad, y0, z + sin(a0) * rad, nx, 0f, nz, r, g, b, 0f, y0, mat)
            m.vert(x + cos(a1) * rTop, y1, z + sin(a1) * rTop, nx, 0f, nz, r, g, b, 0f, y1, mat)
            m.vert(x + cos(a1) * rad, y0, z + sin(a1) * rad, nx, 0f, nz, r, g, b, 0f, y0, mat)
            m.vert(x + cos(a0) * rad, y0, z + sin(a0) * rad, nx, 0f, nz, r, g, b, 0f, y0, mat)
            m.vert(x + cos(a0) * rTop, y1, z + sin(a0) * rTop, nx, 0f, nz, r, g, b, 0f, y1, mat)
            m.vert(x + cos(a1) * rTop, y1, z + sin(a1) * rTop, nx, 0f, nz, r, g, b, 0f, y1, mat)
            // qopqoq
            m.vert(x, y1, z, 0f, 1f, 0f, r, g, b, 0f, y1, mat); m.vert(x + cos(a1) * rTop, y1, z + sin(a1) * rTop, 0f, 1f, 0f, r, g, b, 0f, y1, mat); m.vert(x + cos(a0) * rTop, y1, z + sin(a0) * rTop, 0f, 1f, 0f, r, g, b, 0f, y1, mat)
        }
    }

    /** Gumbaz (yarim shar), [squash] — balandlik koeffitsienti. */
    fun dome(m: MeshData, x: Float, y: Float, z: Float, rad: Float, r: Float, g: Float, b: Float, squash: Float = 1f, mat: Float = 0f) {
        val seg = 16; val rings = 6
        for (j in 0 until rings) {
            val t0 = (j * PI / 2 / rings).toFloat(); val t1 = ((j + 1) * PI / 2 / rings).toFloat()
            for (i in 0 until seg) {
                val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
                fun p(t: Float, a: Float) = floatArrayOf(x + cos(a) * cos(t) * rad, y + sin(t) * rad * squash, z + sin(a) * cos(t) * rad, cos(a) * cos(t), sin(t), sin(a) * cos(t))
                val q00 = p(t0, a0); val q01 = p(t0, a1); val q10 = p(t1, a0); val q11 = p(t1, a1)
                for (q in arrayOf(q00, q11, q01, q00, q10, q11)) m.vert(q[0], q[1], q[2], q[3], q[4], q[5], r, g, b, 0f, q[1], mat)
            }
        }
    }

    fun chunkOf(v: Float) = floor(v / CHUNK).toInt()
    @Suppress("unused") private fun dummy() = abs(0f)
}

/** Mashhur joylar: qo'lda yasalgan soddalashtirilgan modellar (X-04: fotorealizm emas). */
object Landmarks {
    fun build(m: MeshData, l: CityData.Landmark) {
        val x = l.x; val z = l.z
        when (l.type) {
            0 -> { // Teleminora: uch oyoqli asos, ingichka ustun, kuzatuv "sharcha"si va antenna (375 m)
                for (k in 0 until 3) {
                    val a = (k * 2 * PI / 3).toFloat()
                    val fx = x + cos(a) * 18f; val fz = z + sin(a) * 18f
                    CityMesh.prism(m, fx, fz, 2.2f, 0f, 60f, 6, 0.8f, 0.8f, 0.82f, 0f, 1.2f)
                }
                CityMesh.prism(m, x, z, 6f, 0f, 240f, 8, 0.82f, 0.82f, 0.85f, 0f, 3.2f)
                CityMesh.prism(m, x, z, 13f, 96f, 112f, 12, 0.35f, 0.55f, 0.8f, 0f)
                CityMesh.prism(m, x, z, 9f, 220f, 232f, 10, 0.75f, 0.75f, 0.78f, 0f)
                CityMesh.prism(m, x, z, 1.5f, 240f, 375f, 6, 0.85f, 0.2f, 0.2f, 0f, 0.4f)
                CityMesh.prism(m, x, z, 1.2f, 374f, 375.5f, 6, 1f, 0.2f, 0.2f, 4f)
            }
            1 -> { // Amir Temur xiyoboni: dumaloq bog', yo'lak va haykal poydevori
                for (ring in 0 until 1) {
                    val seg = 32
                    for (i in 0 until seg) {
                        val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
                        val r0 = 14f; val r1 = l.size
                        m.vert(x + cos(a0) * r0, 0.15f, z + sin(a0) * r0, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                        m.vert(x + cos(a1) * r1, 0.15f, z + sin(a1) * r1, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                        m.vert(x + cos(a1) * r0, 0.15f, z + sin(a1) * r0, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                        m.vert(x + cos(a0) * r0, 0.15f, z + sin(a0) * r0, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                        m.vert(x + cos(a0) * r1, 0.15f, z + sin(a0) * r1, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                        m.vert(x + cos(a1) * r1, 0.15f, z + sin(a1) * r1, 0f, 1f, 0f, 0.2f, 0.45f, 0.2f, 0f, 0f, 0f)
                    }
                }
                CityMesh.prism(m, x, z, 14f, 0f, 0.3f, 24, 0.7f, 0.68f, 0.64f, 6f)
                CityMesh.prism(m, x, z, 3.2f, 0f, 5f, 4, 0.45f, 0.42f, 0.4f, 0f, 2.8f)
                // Otliq haykal (soddalashtirilgan bronza shakl)
                CityMesh.prism(m, x, z, 1.4f, 5f, 7f, 6, 0.42f, 0.33f, 0.2f, 0f, 1.1f)
                CityMesh.prism(m, x, z, 0.6f, 7f, 9.5f, 6, 0.45f, 0.35f, 0.22f, 0f, 0.4f)
                CityMesh.dome(m, x, 9.5f, z, 0.45f, 0.45f, 0.35f, 0.22f)
            }
            2, 5 -> { // Masjid: asosiy bino, ko'k/oq gumbaz, ikki minora
                val s = l.size.coerceIn(20f, 70f)
                box(m, x, z, s * 0.42f, s * 0.42f, 0f, s * 0.38f, 0.93f, 0.92f, 0.88f)
                val domeR = s * 0.26f
                CityMesh.prism(m, x, z, domeR, s * 0.38f, s * 0.44f, 16, 0.92f, 0.92f, 0.9f, 0f)
                CityMesh.dome(m, x, s * 0.44f, z, domeR, if (l.type == 2) 0.92f else 0.15f, if (l.type == 2) 0.93f else 0.45f, if (l.type == 2) 0.95f else 0.75f, 1.15f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    val mx = x + sx * s * 0.55f; val mz = z - s * 0.4f
                    CityMesh.prism(m, mx, mz, 1.8f, 0f, s * 1.15f, 10, 0.94f, 0.93f, 0.9f, 0f, 1.4f)
                    CityMesh.prism(m, mx, mz, 2.4f, s * 0.95f, s * 1.0f, 10, 0.92f, 0.9f, 0.86f, 0f)
                    CityMesh.dome(m, mx, s * 1.15f, mz, 1.4f, 0.2f, 0.5f, 0.8f, 1.4f)
                }
            }
            3 -> { // Madrasa: ichki hovlili to'rtburchak, baland peshtoq, burchak minoralari, ikki gumbaz
                val s = l.size.coerceIn(30f, 70f) * 1.1f
                val hw = s / 2; val t = 6f; val hh = 9f
                box(m, x, z - hw + t / 2, hw, t / 2, 0f, hh, 0.78f, 0.66f, 0.5f)
                box(m, x, z + hw - t / 2, hw, t / 2, 0f, hh, 0.78f, 0.66f, 0.5f)
                box(m, x - hw + t / 2, z, t / 2, hw, 0f, hh, 0.78f, 0.66f, 0.5f)
                box(m, x + hw - t / 2, z, t / 2, hw, 0f, hh, 0.78f, 0.66f, 0.5f)
                box(m, x, z + hw, 9f, 2.5f, 0f, 20f, 0.76f, 0.63f, 0.47f)       // peshtoq
                box(m, x, z + hw + 2.6f, 4.5f, 0.1f, 2f, 16f, 0.12f, 0.42f, 0.7f) // ko'k koshin
                for ((px, pz) in listOf(-hw to -hw, hw to -hw, -hw to hw, hw to hw)) CityMesh.prism(m, x + px, z + pz, 2.2f, 0f, 14f, 10, 0.78f, 0.66f, 0.5f, 0f, 1.8f)
                CityMesh.dome(m, x - hw * 0.55f, hh, z + hw - t / 2, 4.5f, 0.15f, 0.45f, 0.72f, 1.2f)
                CityMesh.dome(m, x + hw * 0.55f, hh, z + hw - t / 2, 4.5f, 0.15f, 0.45f, 0.72f, 1.2f)
            }
            4 -> { // Chorsu bozori: katta, past ko'k gumbaz
                val r = l.size * 0.55f
                CityMesh.prism(m, x, z, r, 0f, 8f, 24, 0.85f, 0.8f, 0.7f, 0f)
                CityMesh.dome(m, x, 8f, z, r, 0.1f, 0.42f, 0.75f, 0.45f)
                CityMesh.prism(m, x, z, 3f, 8f + r * 0.45f, 8f + r * 0.45f + 3f, 12, 0.9f, 0.85f, 0.7f, 0f)
            }
        }
    }

    fun box(m: MeshData, x: Float, z: Float, hx: Float, hz: Float, y0: Float, y1: Float, r: Float, g: Float, b: Float, mat: Float = 0f) {
        val xs = floatArrayOf(x - hx, x + hx, x + hx, x - hx); val zs = floatArrayOf(z - hz, z - hz, z + hz, z + hz)
        val nrm = arrayOf(floatArrayOf(0f, -1f), floatArrayOf(1f, 0f), floatArrayOf(0f, 1f), floatArrayOf(-1f, 0f))
        for (i in 0 until 4) {
            val j = (i + 1) % 4; val n = nrm[i]
            m.vert(xs[i], y0, zs[i], n[0], 0f, n[1], r, g, b, 0f, y0, mat); m.vert(xs[j], y1, zs[j], n[0], 0f, n[1], r, g, b, 0f, y1, mat); m.vert(xs[j], y0, zs[j], n[0], 0f, n[1], r, g, b, 0f, y0, mat)
            m.vert(xs[i], y0, zs[i], n[0], 0f, n[1], r, g, b, 0f, y0, mat); m.vert(xs[i], y1, zs[i], n[0], 0f, n[1], r, g, b, 0f, y1, mat); m.vert(xs[j], y1, zs[j], n[0], 0f, n[1], r, g, b, 0f, y1, mat)
        }
        m.vert(xs[0], y1, zs[0], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat); m.vert(xs[2], y1, zs[2], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat); m.vert(xs[1], y1, zs[1], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat)
        m.vert(xs[0], y1, zs[0], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat); m.vert(xs[3], y1, zs[3], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat); m.vert(xs[2], y1, zs[2], 0f, 1f, 0f, r * 0.8f, g * 0.8f, b * 0.8f, 0f, y1, mat)
    }
}

package uz.m1.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Tinch holatdagi o'ng qo'l: kaft tekisligi XY, barmoqlar +y ga, kaft yuzi -z ga, qo'l orqasi +z ga qaragan.
 * Orqasidan qaralganda o'ng qo'lning bosh barmog'i chapda (-x). O'lchamlar metrda (kattalar o'rtachasi).
 */
object RestHand {
    val joints: List<Vec3> = listOf(
        v(0f, 0f, 0f),
        v(-22f, 22f, -5f), v(-41f, 47f, -10f), v(-54f, 72f, -13f), v(-64f, 96f, -15f),
        v(-25f, 89f, 0f), v(-29f, 131f, 0f), v(-31f, 156f, 0f), v(-32f, 177f, 0f),
        v(-4f, 92f, 1f), v(-5f, 138f, 1f), v(-5f, 167f, 1f), v(-5f, 190f, 1f),
        v(15f, 87f, 0f), v(19f, 129f, 0f), v(21f, 156f, 0f), v(22f, 178f, 0f),
        v(33f, 78f, -3f), v(41f, 110f, -3f), v(45f, 130f, -3f), v(48f, 150f, -3f),
    )
    /** Suyak: boshlanish va tugash nuqtasi. 0–3 kaft, 4–6 bosh barmoq, qolgani barmoq bo'g'inlari. */
    val bones: List<Pair<Int, Int>> = listOf(
        0 to 5, 0 to 9, 0 to 13, 0 to 17, 1 to 2, 2 to 3, 3 to 4,
        5 to 6, 6 to 7, 7 to 8, 9 to 10, 10 to 11, 11 to 12, 13 to 14, 14 to 15, 15 to 16, 17 to 18, 18 to 19, 19 to 20,
    )
    /** Har bir nuqtadagi yarim qalinlik. */
    val radius: FloatArray = floatArrayOf(
        .0215f, .0165f, .0135f, .0108f, .0088f, .0122f, .0099f, .0088f, .0075f, .0124f, .0102f, .0091f, .0078f,
        .0118f, .0096f, .0085f, .0073f, .0106f, .0085f, .0075f, .0065f,
    )
    const val PALM_LENGTH = 0.092f
    private fun v(x: Float, y: Float, z: Float) = Vec3(x / 1000, y / 1000, z / 1000)
}

/**
 * Har tugun uchun 14 son: joy(3), normal(3), suyak(2), og'irlik(2), belgi(4: tirnoq, kaft yuzi, bo'g'im, uch).
 */
class HandMesh(val vertices: FloatArray, val indices: IntArray) {
    val vertexCount get() = vertices.size / STRIDE
    companion object { const val STRIDE = 14 }
}

/** Anatomik shaklni masofa maydonidan quradi (surface nets) va suyaklarga bog'laydi. */
object HandMeshBuilder {
    private class Cone(val a: Vec3, val b: Vec3, val ra: Float, val rb: Float, val flat: Float = 1f)

    private fun distance(c: Cone, p: Vec3): Float {
        val ab = c.b - c.a
        val t = ((p - c.a).dot(ab) / ab.dot(ab)).coerceIn(0f, 1f)
        val q = p - (c.a + ab * t)
        val d = Vec3(q.x, q.y, q.z / c.flat).length()
        return (d - lerp(c.ra, c.rb, t)) * min(1f, c.flat)
    }

    private val palm: List<Cone>
    private val fingers: List<List<Cone>>

    init {
        val j = RestHand.joints; val r = RestHand.radius
        val mm = { x: Float, y: Float, z: Float -> Vec3(x / 1000, y / 1000, z / 1000) }
        palm = listOf(
            Cone(mm(0f, -70f, 0f), mm(0f, -8f, 0f), .027f, .0255f, .72f), // bilak
            Cone(mm(-13f, 12f, -2f), j[5], .0185f, .0135f, .85f),
            Cone(mm(-3f, 10f, 0f), j[9], .0185f, .0138f, .85f),
            Cone(mm(7f, 10f, 0f), j[13], .0185f, .0132f, .85f),
            Cone(mm(15f, 12f, -2f), j[17], .0180f, .0122f, .88f),
            Cone(mm(-14f, 14f, -8f), j[2] + mm(2f, -4f, 0f), .0185f, .0145f), // bosh barmoq asosi
            Cone(mm(22f, 18f, -8f), mm(29f, 56f, -7f), .0140f, .0125f), // jimjiloq tomoni
            Cone(mm(-20f, 79f, -4f), mm(27f, 70f, -5f), .0110f, .0105f), // barmoq asoslari yostig'i
        )
        fun chain(vararg ids: Int) = ids.toList().zipWithNext().flatMap { (a, b) ->
            // Bo'g'im biroz keng, o'rtasi ingichka: barmoq naychaga o'xshab qolmaydi.
            val mid = lerp(j[a], j[b], 0.5f) + Vec3(0f, 0f, -0.0007f)
            val rm = (r[a] + r[b]) / 2 * 0.955f
            listOf(Cone(j[a], mid, r[a], rm, 0.94f), Cone(mid, j[b], rm, r[b], 0.94f))
        }
        fingers = listOf(chain(1, 2, 3, 4), chain(5, 6, 7, 8), chain(9, 10, 11, 12), chain(13, 14, 15, 16), chain(17, 18, 19, 20))
    }

    private fun blend(ds: List<Float>, k: Float): Float {
        val m = ds.min()
        var s = 0f
        for (d in ds) s += exp(-(d - m) / k)
        return m - ln(s) * k
    }

    private fun sdf(p: Vec3): Float {
        val body = blend(palm.map { distance(it, p) }, 0.0035f)
        val f = fingers.map { chain -> blend(chain.map { distance(it, p) }, 0.0009f) }
        // Barmoqlar kaftga silliq, bir-biriga esa yopishmay ulanadi.
        var d = body
        for (x in f) d = smoothMin(d, x, 0.007f)
        // Kaft chuqurchasi.
        val hollow = (p - Vec3(-0.002f, 0.048f, -0.030f)).length() - 0.0165f
        d = -smoothMin(-d, hollow, 0.010f)
        return d
    }

    private fun smoothMin(a: Float, b: Float, k: Float): Float {
        val h = max(k - abs(a - b), 0f) / k
        return min(a, b) - h * h * k / 4
    }

    fun build(cell: Float = 0.0026f): HandMesh {
        val lo = Vec3(-0.082f, -0.052f, -0.036f); val hi = Vec3(0.066f, 0.206f, 0.030f)
        val nx = ((hi.x - lo.x) / cell).toInt() + 2; val ny = ((hi.y - lo.y) / cell).toInt() + 2; val nz = ((hi.z - lo.z) / cell).toInt() + 2
        fun at(x: Int, y: Int, z: Int) = Vec3(lo.x + x * cell, lo.y + y * cell, lo.z + z * cell)
        val field = FloatArray(nx * ny * nz) { Float.NaN }
        fun id(x: Int, y: Int, z: Int) = (z * ny + y) * nx + x
        // Avval siyrak tekshiruv: yuzadan uzoq bloklar hisoblanmaydi.
        val step = 4
        for (z in 0 until nz step step) for (y in 0 until ny step step) for (x in 0 until nx step step) {
            val half = step / 2f * cell
            val d = sdf(at(x, y, z) + Vec3(half, half, half))
            val far = abs(d) > step * cell * 1.9f
            for (c in z until min(z + step, nz)) for (b in y until min(y + step, ny)) for (a in x until min(x + step, nx)) {
                field[id(a, b, c)] = if (far) d else sdf(at(a, b, c))
            }
        }
        val cellVertex = IntArray(field.size) { -1 }
        val pos = ArrayList<Vec3>()
        for (z in 0 until nz - 1) for (y in 0 until ny - 1) for (x in 0 until nx - 1) {
            var mask = 0
            val c = FloatArray(8) { i -> field[id(x + (i and 1), y + (i shr 1 and 1), z + (i shr 2))].also { if (it < 0) mask = mask or (1 shl i) } }
            if (mask == 0 || mask == 255) continue
            var s = ZERO; var n = 0
            for (i in 0..7) for (bit in intArrayOf(1, 2, 4)) {
                val k = i or bit
                if (i and bit != 0 || (c[i] < 0) == (c[k] < 0)) continue
                val t = c[i] / (c[i] - c[k])
                val a = Vec3((i and 1).toFloat(), (i shr 1 and 1).toFloat(), (i shr 2).toFloat())
                val b = Vec3((k and 1).toFloat(), (k shr 1 and 1).toFloat(), (k shr 2).toFloat())
                s += lerp(a, b, t); n++
            }
            var p = at(x, y, z) + s * (cell / n)
            // Yuzaga aniq tushirish.
            repeat(2) { p -= gradient(p) * sdf(p) }
            cellVertex[id(x, y, z)] = pos.size
            pos += p
        }
        val index = ArrayList<Int>()
        fun quad(a: Int, b: Int, c: Int, d: Int, flip: Boolean) {
            if (a < 0 || b < 0 || c < 0 || d < 0) return
            if (flip) { index += a; index += c; index += b; index += a; index += d; index += c }
            else { index += a; index += b; index += c; index += a; index += c; index += d }
        }
        for (z in 1 until nz - 1) for (y in 1 until ny - 1) for (x in 1 until nx - 1) {
            val v = field[id(x, y, z)] < 0
            if (v != field[id(x + 1, y, z)] < 0) quad(
                cellVertex[id(x, y - 1, z - 1)], cellVertex[id(x, y, z - 1)], cellVertex[id(x, y, z)], cellVertex[id(x, y - 1, z)], !v)
            if (v != field[id(x, y + 1, z)] < 0) quad(
                cellVertex[id(x - 1, y, z - 1)], cellVertex[id(x - 1, y, z)], cellVertex[id(x, y, z)], cellVertex[id(x, y, z - 1)], !v)
            if (v != field[id(x, y, z + 1)] < 0) quad(
                cellVertex[id(x - 1, y - 1, z)], cellVertex[id(x, y - 1, z)], cellVertex[id(x, y, z)], cellVertex[id(x - 1, y, z)], !v)
        }
        val out = FloatArray(pos.size * HandMesh.STRIDE)
        pos.forEachIndexed { i, p ->
            val n = gradient(p).normalized()
            var o = i * HandMesh.STRIDE
            for (f in floatArrayOf(p.x, p.y, p.z, n.x, n.y, n.z)) out[o++] = f
            val (b, w) = weights(p)
            out[o++] = b[0].toFloat(); out[o++] = b[1].toFloat(); out[o++] = w[0]; out[o++] = w[1]
            for (f in marks(p, n)) out[o++] = f
        }
        return HandMesh(out, index.toIntArray())
    }

    private fun gradient(p: Vec3): Vec3 {
        val e = 0.0004f
        return Vec3(
            sdf(Vec3(p.x + e, p.y, p.z)) - sdf(Vec3(p.x - e, p.y, p.z)),
            sdf(Vec3(p.x, p.y + e, p.z)) - sdf(Vec3(p.x, p.y - e, p.z)),
            sdf(Vec3(p.x, p.y, p.z + e)) - sdf(Vec3(p.x, p.y, p.z - e)),
        ) * (1 / (2 * e))
    }

    private fun segment(p: Vec3, a: Vec3, b: Vec3): Pair<Float, Float> {
        val ab = b - a
        val t = (p - a).dot(ab) / ab.dot(ab)
        return (p - (a + ab * t.coerceIn(0f, 1f))).length() to t
    }

    /** Eng yaqin ikki suyak; bo'g'im atrofida silliq o'tish. */
    private fun weights(p: Vec3): Pair<IntArray, FloatArray> {
        val j = RestHand.joints
        val d = RestHand.bones.mapIndexed { i, (a, b) ->
            val (dist, _) = segment(p, j[a], j[b])
            i to max(0f, dist - (RestHand.radius[a] + RestHand.radius[b]) * 0.5f * 0.85f)
        }.sortedBy { it.second }
        val first = d[0]
        // Ikkinchi suyak faqat shu bo'g'im qo'shnisi yoki kaft bo'lishi mumkin: barmoqlar bir-birini tortmaydi.
        val (fa, fb) = RestHand.bones[first.first]
        val second = d.drop(1).first { (i, _) ->
            val (a, b) = RestHand.bones[i]
            i != first.first && (a == fb || b == fa || (first.first < 4 && i < 5) || (first.first == 4 && i < 4) )
        }
        val k = 0.0042f
        val w0 = exp(-first.second / k); val w1 = exp(-second.second / k)
        val s = w0 + w1
        return intArrayOf(first.first, second.first) to
            if (s < 1e-6f) floatArrayOf(1f, 0f) else floatArrayOf(w0 / s, w1 / s)
    }

    private fun marks(p: Vec3, n: Vec3): FloatArray {
        val j = RestHand.joints; val r = RestHand.radius
        var nail = 0f; var knuckle = 0f; var tip = 0f
        for ((f, t) in listOf(4, 8, 12, 16, 20).withIndex()) {
            val dir = (j[t] - j[t - 1]).normalized()
            val side = dir.cross(Vec3(0f, 0f, 1f)).normalized()
            val q = p - j[t]
            val along = q.dot(dir) / r[t]; val across = q.dot(side) / r[t]
            // Yumaloq to'rtburchak tirnoq, orqa tomonda.
            val box = (abs((along + 0.12f) / 0.92f)).let { it * it * it * it } + (abs(across) / 0.74f).let { it * it * it * it }
            if (n.z > 0.05f && q.length() < 2.2f * r[t]) nail = max(nail, 1 - smoothstep(0.75f, 1.15f, box))
            tip = max(tip, 1 - smoothstep(0.5f, 2.2f, q.length() / r[t]))
            val first = if (f == 0) 2 else t - 3
            for (k in first until t) {
                // Kaftdagi katta bo'g'imlarda faqat yengil qizarish, burmalar yo'q.
                val strength = if (k == t - 3) 0.35f else 1f
                knuckle = max(knuckle, strength * (1 - smoothstep(0.1f, 0.75f, abs((p - j[k]).dot(dir)) / r[k]) -
                    smoothstep(1.2f, 2f, (p - j[k]).length() / r[k])))
            }
        }
        return floatArrayOf(nail, 1 - smoothstep(-0.55f, 0.15f, n.z), max(0f, knuckle), tip)
    }
}

/** Tirik nuqtalardan suyak matritsalari: tinch holat -> hozirgi holat. */
object HandSkeleton {
    val BONES = RestHand.bones.size

    private fun frame(dir: Vec3, normal: Vec3): Quat {
        val y = dir.normalized()
        val x = y.cross(normal).normalized(Vec3(1f, 0f, 0f))
        return Quat.basis(x, y, x.cross(y).normalized(Vec3(0f, 0f, 1f)))
    }

    /** Qo'l orqasiga yo'nalgan normal. */
    fun backNormal(p: List<Vec3>, side: Side): Vec3 {
        val n = (p[Lm.PINKY_MCP] - p[0]).cross(p[Lm.INDEX_MCP] - p[0]).normalized(Vec3(0f, 0f, 1f))
        return if (side == Side.RIGHT) n else -n
    }

    /** Kaft holati: markazi, +y barmoqlarga, +z qo'l orqasiga. */
    fun palmPose(p: List<Vec3>, side: Side): Pose {
        val c = (p[0] + p[Lm.INDEX_MCP] + p[Lm.MIDDLE_MCP] + p[Lm.RING_MCP] + p[Lm.PINKY_MCP]) * 0.2f
        return Pose(c, frame(p[Lm.MIDDLE_MCP] - p[0], backNormal(p, side)))
    }

    /** Haqiqiy kaftning tinch modelga nisbatan kattaligi. */
    fun scale(p: List<Vec3>): Float {
        val ids = intArrayOf(5, 9, 13, 17)
        var a = 0f; var b = 0f
        for (i in ids) { a += (p[i] - p[0]).length(); b += (RestHand.joints[i] - RestHand.joints[0]).length() }
        return (a / b).coerceIn(0.3f, 3f)
    }

    /** [out] — har suyakka 16 son. Chap qo'l uchun model x bo'yicha ko'zgulanadi. */
    fun matrices(p: List<Vec3>, side: Side, out: FloatArray = FloatArray(BONES * 16)): FloatArray {
        val mirror = if (side == Side.LEFT) -1f else 1f
        val rest = RestHand.joints
        val s = scale(p)
        val back = backNormal(p, side)
        val palmX = (p[Lm.PINKY_MCP] - p[Lm.INDEX_MCP]).normalized(Vec3(1f, 0f, 0f)) * mirror
        for ((i, b) in RestHand.bones.withIndex()) {
            val (a, e) = b
            val live = p[e] - p[a]
            val r = rest[e] - rest[a]
            val restM = Vec3(r.x * mirror, r.y, r.z)
            // Buklanish o'qi kaft bo'ylab: barmoq bukilganda teri buralib ketmaydi.
            val normal = when {
                i < 4 -> back
                i < 7 -> thumbNormal(p, back, palmX * mirror)
                // Barmoq bukilganda uning orqa tomoni ham bo'g'im o'qi atrofida u bilan birga aylanadi.
                else -> palmX.cross(live.normalized()).normalized(back)
            }
            val restNormal = if (i in 4..6) thumbNormal(restMirrored(mirror), Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f)) else Vec3(0f, 0f, 1f)
            val q = frame(live, normal) * frame(restM, restNormal).inverse()
            val stretch = (live.length() / (r.length() * s)).coerceIn(0.6f, 1.5f)
            // M = T(jonli) * Q * cho'zish * T(-tinch) * ko'zgu
            val axis = restM.normalized()
            val o = i * 16
            for (c in 0..2) {
                val e0 = Vec3(if (c == 0) mirror else 0f, if (c == 1) 1f else 0f, if (c == 2) 1f else 0f)
                val st = e0 + axis * (axis.dot(e0) * (stretch - 1))
                val col = q.rotate(st) * s
                out[o + c * 4] = col.x; out[o + c * 4 + 1] = col.y; out[o + c * 4 + 2] = col.z; out[o + c * 4 + 3] = 0f
            }
            val rs = Vec3(rest[a].x * mirror, rest[a].y, rest[a].z)
            val rst = rs + axis * (axis.dot(rs) * (stretch - 1))
            val t = p[a] - q.rotate(rst) * s
            out[o + 12] = t.x; out[o + 13] = t.y; out[o + 14] = t.z; out[o + 15] = 1f
        }
        return out
    }

    private fun restMirrored(m: Float) = RestHand.joints.map { Vec3(it.x * m, it.y, it.z) }

    /** Bosh barmoq orqasi kaft chetiga, biroz tashqariga qaraydi. */
    private fun thumbNormal(p: List<Vec3>, back: Vec3, across: Vec3): Vec3 {
        val away = (p[Lm.INDEX_MCP] - p[Lm.PINKY_MCP]).normalized(-across)
        return (back * 0.8f + away * 0.6f).normalized(back)
    }
}

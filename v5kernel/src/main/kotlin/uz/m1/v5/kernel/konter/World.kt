package uz.m1.v5.kernel.konter

import uz.m1.v5.kernel.Vec3
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class Team(val label: String) {
    T("Hujumchilar"), CT("Himoyachilar");
    val other get() = if (this == T) CT else T
}

/** Qurollar: qiymatlar Counter-Strike'dagi nisbatlarga yaqin (zarar, tezlik, o'q soni, narx). */
enum class Gun(
    val label: String, val price: Int, val damage: Int, val rpm: Int, val mag: Int, val reserve: Int,
    val reloadS: Float, val spreadDeg: Float, val moveSpreadDeg: Float, val range: Float, val auto: Boolean,
    val headMul: Float, val armorPen: Float, val killReward: Int,
) {
    PISTOL("To'pponcha", 0, 30, 380, 12, 36, 2.0f, 0.9f, 2.0f, 40f, false, 3.5f, 0.5f, 300),
    SMG("Pistolet-pulemyot", 1250, 24, 800, 25, 100, 2.3f, 2.0f, 2.5f, 35f, true, 3.0f, 0.6f, 600),
    RIFLE("Avtomat", 2700, 34, 600, 30, 90, 2.5f, 1.0f, 3.5f, 70f, true, 4.0f, 0.78f, 300),
    SNIPER("Snayper", 4750, 115, 41, 5, 20, 3.6f, 0.05f, 7.0f, 150f, false, 4.0f, 0.97f, 100);

    val interval get() = 60f / rpm
}

/**
 * To'siq: yerdan [h] metr balandlikda.
 * [kind]: CRATE — yog'och yashik, WALL — beton devor, METAL — temir konteyner,
 * REAL — xonangizning haqiqiy devori (ARCore topgan): chizilmaydi, lekin o'q, ko'rish va botlarni to'sadi.
 */
data class Box(val x0: Float, val z0: Float, val x1: Float, val z1: Float, val h: Float, val kind: Kind = Kind.CRATE) {
    enum class Kind { CRATE, WALL, METAL, REAL }
    val cx get() = (x0 + x1) / 2
    val cz get() = (z0 + z1) / 2
    fun contains(x: Float, z: Float, pad: Float = 0f) = x > x0 - pad && x < x1 + pad && z > z0 - pad && z < z1 + pad
}

data class Site(val name: String, val x: Float, val z: Float, val r: Float) {
    fun inside(x: Float, z: Float) = (x - this.x) * (x - this.x) + (z - this.z) * (z - this.z) <= r * r
}

/**
 * Xarita: "uy" tomoni — o'yinchi turgan joy (0,0) atrofida, "uzoq" tomon — oldinda (−Z).
 * O'yinchi o'z jamoasi bilan har doim uy tomonda boshlaydi: real xonada orqaga yurish shart emas.
 */
class MapDef(
    val name: String,
    val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float,
    val boxes: List<Box>, val sites: List<Site>,
    val homeSpawns: List<Pair<Float, Float>>, val farSpawns: List<Pair<Float, Float>>,
) {
    fun blocked(x: Float, z: Float, pad: Float = 0.35f) =
        x < minX || x > maxX || z < minZ || z > maxZ || boxes.any { it.contains(x, z, pad) }

    companion object {
        val YARD = MapDef(
            "Hovli", -14f, 14f, -27f, 4f,
            boxes = listOf(
                Box(-9.5f, -14.5f, -8f, -13f, 1.1f), Box(-6f, -11f, -4.8f, -9.8f, 1.1f),     // A
                Box(8f, -14.5f, 9.5f, -13f, 1.1f), Box(4.8f, -11f, 6f, -9.8f, 1.1f),         // B
                Box(-4.5f, -14f, 4.5f, -13f, 2.2f, Box.Kind.WALL),                                           // o'rta devor
                Box(-14f, -18f, -4.5f, -17.2f, 2.2f, Box.Kind.WALL), Box(4.5f, -18f, 14f, -17.2f, 2.2f, Box.Kind.WALL),    // uzoq tomon devori (o'rtada o'tish)
                Box(-3.5f, -6f, -2.3f, -4.8f, 1.1f), Box(2.3f, -6f, 3.5f, -4.8f, 1.1f),      // uy oldi
                Box(-4f, -20f, -2.6f, -18.6f, 1.1f), Box(2.6f, -20f, 4f, -18.6f, 1.1f),      // uzoq tomon
                Box(-12f, -7f, -10.8f, -5.8f, 1.1f), Box(10.8f, -7f, 12f, -5.8f, 1.1f),
            ),
            sites = listOf(Site("A", -7.5f, -12f, 2.6f), Site("B", 7.5f, -12f, 2.6f)),
            homeSpawns = listOf(0f to 0f, -1.5f to 1f, 1.5f to 1f, -3f to 2f, 3f to 2f),
            farSpawns = listOf(0f to -23f, -2f to -24f, 2f to -24f, -4f to -25f, 4f to -25f),
        )
    }
}

object Geo {
    /** Nur (o'q) va tik silindr kesishuvi: masofa yoki -1. */
    fun rayCylinder(o: Vec3, d: Vec3, cx: Float, cz: Float, r: Float, y0: Float, y1: Float): Float {
        val ox = o.x - cx; val oz = o.z - cz
        val a = d.x * d.x + d.z * d.z
        if (a < 1e-8f) return -1f
        val b = 2 * (ox * d.x + oz * d.z)
        val c = ox * ox + oz * oz - r * r
        val disc = b * b - 4 * a * c
        if (disc < 0) return -1f
        val sq = sqrt(disc)
        for (t in floatArrayOf((-b - sq) / (2 * a), (-b + sq) / (2 * a))) {
            if (t < 0) continue
            val y = o.y + d.y * t
            if (y in y0..y1) return t
        }
        return -1f
    }

    fun raySphere(o: Vec3, d: Vec3, c: Vec3, r: Float): Float {
        val oc = o - c
        val b = oc.dot(d)
        val cc = oc.dot(oc) - r * r
        val disc = b * b - cc
        if (disc < 0) return -1f
        val t = -b - sqrt(disc)
        return if (t >= 0) t else if (-b + sqrt(disc) >= 0) 0f else -1f
    }

    /** Nur va to'siq (AABB) kesishuvi: masofa yoki -1. */
    fun rayBox(o: Vec3, d: Vec3, b: Box): Float {
        var tmin = 0f; var tmax = Float.MAX_VALUE
        val lo = floatArrayOf(b.x0, 0f, b.z0); val hi = floatArrayOf(b.x1, b.h, b.z1)
        val oo = floatArrayOf(o.x, o.y, o.z); val dd = floatArrayOf(d.x, d.y, d.z)
        for (i in 0..2) {
            if (abs(dd[i]) < 1e-8f) { if (oo[i] < lo[i] || oo[i] > hi[i]) return -1f; continue }
            var t1 = (lo[i] - oo[i]) / dd[i]; var t2 = (hi[i] - oo[i]) / dd[i]
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
            tmin = max(tmin, t1); tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }
        return tmin
    }

    fun norm(v: Vec3): Vec3 { val l = v.length(); return if (l < 1e-6f) Vec3(0f, 0f, -1f) else v * (1f / l) }
}

/** Yer bo'yicha yo'l topish: 0.5 m katakli A*. Botlar to'siqlarni aylanib o'tadi. */
class NavGrid(private val map: MapDef, private val cell: Float = 0.5f) {
    private companion object { val DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1) }
    private val w = ((map.maxX - map.minX) / cell).toInt() + 1
    private val h = ((map.maxZ - map.minZ) / cell).toInt() + 1
    private val free = BooleanArray(w * h) { i -> !map.blocked(map.minX + (i % w) * cell, map.minZ + (i / w) * cell, 0.45f) }

    private fun idx(x: Float, z: Float): Int {
        val cx = ((x - map.minX) / cell + 0.5f).toInt().coerceIn(0, w - 1)
        val cz = ((z - map.minZ) / cell + 0.5f).toInt().coerceIn(0, h - 1)
        return cz * w + cx
    }

    private fun nearestFree(i: Int): Int {
        if (free[i]) return i
        val cx = i % w; val cz = i / w
        for (r in 1..6) for (dz in -r..r) for (dx in -r..r) {
            val x = cx + dx; val z = cz + dz
            if (x in 0 until w && z in 0 until h && free[z * w + x]) return z * w + x
        }
        return i
    }

    /** Ikki nuqta orasida yurib o'tsa bo'ladigan yo'l bormi (xaritani tekshirish uchun). */
    fun reachable(fx: Float, fz: Float, tx: Float, tz: Float): Boolean {
        val s = nearestFree(idx(fx, fz)); val g = nearestFree(idx(tx, tz))
        if (!free[s] || !free[g]) return false
        val seen = BooleanArray(w * h); val q = ArrayDeque<Int>()
        q.add(s); seen[s] = true
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (c == g) return true
            val cx = c % w; val cz = c / w
            for ((dx, dz) in DIRS) {
                val x = cx + dx; val z = cz + dz
                if (x !in 0 until w || z !in 0 until h) continue
                val n = z * w + x
                if (free[n] && !seen[n]) { seen[n] = true; q.add(n) }
            }
        }
        return false
    }

    /** Erkin kataklar ulushi (xarita qanchalik ochiq). */
    val openRatio get() = free.count { it }.toFloat() / free.size

    fun path(fx: Float, fz: Float, tx: Float, tz: Float): List<Pair<Float, Float>> {
        val s = nearestFree(idx(fx, fz)); val g = nearestFree(idx(tx, tz))
        if (s == g) return listOf(tx to tz)
        val gs = FloatArray(w * h) { Float.MAX_VALUE }
        val from = IntArray(w * h) { -1 }
        val open = java.util.PriorityQueue<Pair<Float, Int>>(compareBy { it.first })
        fun heur(i: Int): Float { val dx = (i % w - g % w).toFloat(); val dz = (i / w - g / w).toFloat(); return sqrt(dx * dx + dz * dz) }
        gs[s] = 0f; open.add(heur(s) to s)
        val closed = BooleanArray(w * h)
        while (open.isNotEmpty()) {
            val cur = open.poll().second
            if (cur == g) break
            if (closed[cur]) continue
            closed[cur] = true
            val cx = cur % w; val cz = cur / w
            for (dz in -1..1) for (dx in -1..1) {
                if (dx == 0 && dz == 0) continue
                val x = cx + dx; val z = cz + dz
                if (x !in 0 until w || z !in 0 until h) continue
                val n = z * w + x
                if (!free[n]) continue
                if (dx != 0 && dz != 0 && (!free[cz * w + x] || !free[z * w + cx])) continue
                val ng = gs[cur] + if (dx != 0 && dz != 0) 1.414f else 1f
                if (ng < gs[n]) { gs[n] = ng; from[n] = cur; open.add((ng + heur(n)) to n) }
            }
        }
        if (from[g] == -1) return listOf(tx to tz)
        val cells = ArrayList<Int>()
        var c = g
        while (c != s && c != -1) { cells += c; c = from[c] }
        cells.reverse()
        // Yo'lni soddalashtirish: har 3-katak va oxirgisi.
        val out = ArrayList<Pair<Float, Float>>()
        for ((k, i) in cells.withIndex()) if (k % 3 == 2 || k == cells.lastIndex)
            out += (map.minX + (i % w) * cell) to (map.minZ + (i / w) * cell)
        out[out.lastIndex] = tx to tz
        return out
    }
}

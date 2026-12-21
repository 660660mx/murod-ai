package uz.m1.v5.kernel.kids.math

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Haqiqiy xona → o'yin maydoni. Bola boshlagan joy (0, 0) da, qarab turgan tomoni −Z; pol y = 0.
 * o'yin = R(θ)·(real − origin), θ = −realYaw.
 */
class PlayAnchor(val originX: Float, val originZ: Float, realYaw: Float, val floorY: Float) {
    val theta = -realYaw
    private val c = cos(theta); private val s = sin(theta)
    fun x(rx: Float, rz: Float) = c * (rx - originX) + s * (rz - originZ)
    fun z(rx: Float, rz: Float) = -s * (rx - originX) + c * (rz - originZ)
    fun y(ry: Float) = ry - floorY
    /** Real yo'nalish → o'yin yo'nalishi (x, z). */
    fun dirX(dx: Float, dz: Float) = c * dx + s * dz
    fun dirZ(dx: Float, dz: Float) = -s * dx + c * dz
}

/**
 * Xonaga moslash: ARCore topgan pol bo'laklari va to'siqlar (devor, mebel) bo'yicha oldinda qancha bo'sh joy borligini baholaydi.
 * Natija taxminiy: ARCore har bir to'siqni topmaydi — shuning uchun o'yin xavfsizlik ogohlantirishini doim ko'rsatadi.
 */
object RoomFit {
    /** Tekislik o'yin koordinatasida: gorizontal pol/mebel ([y] — poldan balandlik) yoki tik devor. */
    class Poly(val vertical: Boolean, val y: Float, val xz: FloatArray)

    fun inside(px: Float, pz: Float, xz: FloatArray): Boolean {
        var ins = false
        val n = xz.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = xz[i * 2]; val zi = xz[i * 2 + 1]; val xj = xz[j * 2]; val zj = xz[j * 2 + 1]
            if ((zi > pz) != (zj > pz) && px < (xj - xi) * (pz - zi) / (zj - zi + 1e-9f) + xi) ins = !ins
            j = i
        }
        return ins
    }

    /** Oldinga (−Z) bo'sh masofa: pol ichida va to'siqqa yetguncha. Pol umuman topilmasa — null. */
    fun depthAhead(polys: List<Poly>, maxD: Float = 4f): Float? {
        val floors = polys.filter { !it.vertical && abs(it.y) < 0.15f }
        if (floors.isEmpty()) return null
        val obstacles = polys.filter { it.vertical || it.y in 0.2f..1.4f }
        var d = 0f
        while (d < maxD) {
            val z = -d
            val onFloor = floors.any { inside(0f, z, it.xz) } || d < 0.4f
            val blocked = obstacles.any { o -> if (o.vertical) nearSegment(o.xz, 0f, z, 0.25f) else inside(0f, z, o.xz) }
            if (!onFloor || blocked) break
            d += 0.05f
        }
        return d
    }

    /** Berilgan chuqurlikda (z) chap-o'ngga bo'sh kenglik. */
    fun widthAt(polys: List<Poly>, z: Float, maxW: Float = 3f): Float {
        val floors = polys.filter { !it.vertical && abs(it.y) < 0.15f }
        if (floors.isEmpty()) return maxW
        fun free(x: Float) = floors.any { inside(x, z, it.xz) } && polys.none { o -> (o.vertical && nearSegment(o.xz, x, z, 0.2f)) || (!o.vertical && o.y in 0.2f..1.4f && inside(x, z, o.xz)) }
        var l = 0f; while (l < maxW / 2 && free(-l)) l += 0.05f
        var r = 0f; while (r < maxW / 2 && free(r)) r += 0.05f
        return l + r
    }

    private fun nearSegment(xz: FloatArray, px: Float, pz: Float, r: Float): Boolean {
        val n = xz.size / 2
        for (i in 0 until n) {
            val ax = xz[i * 2]; val az = xz[i * 2 + 1]; val bx = xz[((i + 1) % n) * 2]; val bz = xz[((i + 1) % n) * 2 + 1]
            val dx = bx - ax; val dz = bz - az
            val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-9f) 0f else (((px - ax) * dx + (pz - az) * dz) / l2).coerceIn(0f, 1f)
            if (hypot(px - (ax + t * dx), pz - (az + t * dz)) < r) return true
        }
        return false
    }

    /** Maydon masshtabi 0.55..1: kichik xonada javob joylari yaqinroq va zichroq. */
    fun scale(depth: Float?, width: Float): Float {
        if (depth == null) return 0.8f
        return minOf(depth / 2.6f, width / 2.3f, 1f).coerceAtLeast(0.55f)
    }
}

/**
 * O'yin maydoni joylashuvi: javob joylari bola atrofida yoy bo'ylab (har biri bolaga teng uzoqlikda), sahna ularning ortida.
 * Joyda turib rejimida joylar yaqinroq — yurish shart emas, bosish yoki ovoz bilan tanlanadi.
 */
class PlayLayout(val count: Int, val scale: Float = 1f, val stationary: Boolean = false) {
    val radius = (if (stationary) 0.85f else 1.1f + 0.06f * maxOf(0, count - 4)) * scale
    private val step = if (count <= 1) 0f else (2.2f / (count - 1)).coerceIn(0.35f, 0.6f)
    /** Joy radiusi: qo'shnisiga tegmaydi (vatar uzunligining 40%). */
    val padR = minOf((if (count > 5) 0.2f else 0.26f) * scale.coerceAtLeast(0.75f), if (count <= 1) 0.3f else radius * sin(step / 2) * 0.8f)
    val stageZ = -(radius + 0.95f * scale)

    fun angle(i: Int) = (i - (count - 1) / 2f) * step
    fun padX(i: Int) = radius * sin(angle(i))
    fun padZ(i: Int) = -radius * cos(angle(i))

    /** (x, z) qaysi joy ichida; [grow] — chiqish uchun kattaroq radius (gisterezis). */
    fun padAt(x: Float, z: Float, grow: Float = 1f): Int {
        var best = -1; var bd = Float.MAX_VALUE
        for (i in 0 until count) {
            val d = hypot(x - padX(i), z - padZ(i))
            if (d < padR * grow && d < bd) { bd = d; best = i }
        }
        return best
    }

    /**
     * Ekrandan bosish: nur (o, d) javob joylari ustidagi ustun (radius padR·1.3, balandligi [h]) yoki pol bilan kesishadi.
     * @return eng yaqin joy yoki −1.
     */
    fun rayPad(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, h: Float = 0.8f): Int {
        var best = -1; var bt = Float.MAX_VALUE
        val r = padR * 1.35f
        for (i in 0 until count) {
            val cx = padX(i); val cz = padZ(i)
            // Nur va vertikal silindr (XZ tekislikda doira) kesishishi.
            val fx = ox - cx; val fz = oz - cz
            val a = dx * dx + dz * dz; val b = 2 * (fx * dx + fz * dz); val c = fx * fx + fz * fz - r * r
            val disc = b * b - 4 * a * c
            if (a < 1e-9f || disc < 0) continue
            val sq = sqrt(disc)
            for (t in floatArrayOf((-b - sq) / (2 * a), (-b + sq) / (2 * a))) {
                if (t <= 0f) continue
                val y = oy + dy * t
                if (y in -0.05f..h && t < bt) { bt = t; best = i }
            }
        }
        return best
    }
}

/**
 * Joyga turib tanlash: bola joy ustida [dwellMs] tursa (va deyarli qimirlamasa) tanlanadi. Yurib o'tib ketish tanlamaydi.
 * Tanlangandan keyin shu joydan chiqib, qayta kirmaguncha yana tanlanmaydi.
 */
class StandSelector(private val dwellMs: Long = 900, private val maxSpeed: Float = 0.45f) {
    var pad = -1; private set
    var progress = 0f; private set
    private var since = 0L
    private var locked = -1
    /** Oxirgi ~0.5 s dagi joylar: tezlik shu oynada o'lchanadi — gavda chayqalishi va kuzatuv titrashi tezlik hisoblanmaydi. */
    private val hx = FloatArray(32); private val hz = FloatArray(32); private val ht = LongArray(32)
    private var hn = 0; private var hi = 0
    var speed = 0f; private set

    /** @return tanlangan joy (bir marta) yoki −1. */
    fun update(layout: PlayLayout, x: Float, z: Float, nowMs: Long): Int {
        hx[hi] = x; hz[hi] = z; ht[hi] = nowMs; hi = (hi + 1) % hx.size; if (hn < hx.size) hn++
        var oldest = (hi - 1 + hx.size) % hx.size
        for (k in 1 until hn) { val j = (hi - 1 - k + 2 * hx.size) % hx.size; if (nowMs - ht[j] > 500) break; oldest = j }
        val dt = (nowMs - ht[oldest]) / 1000f
        speed = if (dt >= 0.2f) hypot(x - hx[oldest], z - hz[oldest]) / dt else speed
        val inside = if (pad >= 0) layout.padAt(x, z, grow = 1.25f).takeIf { it == pad } ?: layout.padAt(x, z) else layout.padAt(x, z)
        if (locked >= 0 && inside != locked) locked = -1
        if (inside != pad) { pad = inside; since = nowMs; progress = 0f }
        if (pad < 0 || pad == locked) { progress = 0f; return -1 }
        if (speed > maxSpeed) { since = nowMs; progress = 0f; return -1 }
        progress = ((nowMs - since).toFloat() / dwellMs).coerceIn(0f, 1f)
        if (progress >= 1f) { locked = pad; progress = 0f; return pad }
        return -1
    }

    /** Yangi savol: hozir turgan joy darhol tanlanib qolmasin. */
    fun reset() { locked = pad; progress = 0f; since = 0L }
}

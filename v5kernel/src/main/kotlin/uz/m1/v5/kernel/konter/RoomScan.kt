package uz.m1.v5.kernel.konter

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * ARCore skanerlagan tekisliklardan o'yin xonasini quradi ("Mening xonam").
 *
 * O'yin koordinatasi: o'yinchi skan tugaganda turgan joy (0,0), qarab turgan tomoni −Z.
 * Real → o'yin: g = R(θ)·(real − origin), θ = −realYaw (o'yinchining yo'nalishi −Z ga tushadi).
 *
 *  - Pol: ko'zdan kamida 0.5 m pastdagi eng katta gorizontal tekislik; shu balandlikdagi hamma pol bo'laklari xona chegarasi.
 *  - Devor: tik tekislik → polga tushgan kesma → 0.25 m lik bo'laklar (har biri kichik REAL to'siq). Qiya devor ham
 *    aniq chiziladi, bitta katta to'rtburchak bo'lib xonani yopib qo'ymaydi.
 *  - Mebel: poldan 0.25–1.3 m balanddagi gorizontal tekislik (stol, divan, karavot) — REAL to'siq, balandligi o'sha.
 */
object RoomScan {
    /** Tekislik: [pts] — chegara ko'pburchagi, real dunyoda (x, z) juftlari; [y] — balandligi (gorizontal uchun). */
    class Plane(val vertical: Boolean, val y: Float, val pts: FloatArray)

    class Result(
        val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float,
        val walls: List<Box>, val floorY: Float, val floorFound: Boolean,
        val wallCount: Int, val furnitureCount: Int,
    ) {
        fun map(seed: Int = 1) = Arena.realRoom(minX, maxX, minZ, maxZ, walls, seed)
    }

    const val MAX_SIDE = 12f
    private const val PIECE = 0.25f
    private const val THICK = 0.08f

    fun build(planes: List<Plane>, originX: Float, originZ: Float, realYaw: Float, eyeY: Float): Result {
        val th = -realYaw
        val c = cos(th); val s = sin(th)
        fun gx(x: Float, z: Float) = c * (x - originX) + s * (z - originZ)
        fun gz(x: Float, z: Float) = -s * (x - originX) + c * (z - originZ)
        fun area(p: Plane): Float {
            var a = 0f
            val n = p.pts.size / 2
            for (i in 0 until n) { val j = (i + 1) % n; a += p.pts[i * 2] * p.pts[j * 2 + 1] - p.pts[j * 2] * p.pts[i * 2 + 1] }
            return abs(a) / 2
        }
        val horiz = planes.filter { !it.vertical && it.pts.size >= 6 }
        val floor = horiz.filter { it.y < eyeY - 0.5f }.maxByOrNull { area(it) }
        val floorY = floor?.y ?: (eyeY - 1.45f)

        // Chegara: pol balandligidagi barcha bo'laklar.
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        for (p in horiz) {
            if (abs(p.y - floorY) > 0.15f) continue
            for (i in 0 until p.pts.size / 2) {
                val x = gx(p.pts[i * 2], p.pts[i * 2 + 1]); val z = gz(p.pts[i * 2], p.pts[i * 2 + 1])
                x0 = min(x0, x); x1 = max(x1, x); z0 = min(z0, z); z1 = max(z1, z)
            }
        }
        if (x0 > x1) { x0 = -2f; x1 = 2f; z0 = -5f; z1 = 1f }
        // Juda katta bo'lmasin; o'yinchi atrofida kesiladi.
        x0 = max(x0, -MAX_SIDE / 2); x1 = min(x1, MAX_SIDE / 2); z0 = max(z0, -MAX_SIDE + 1f); z1 = min(z1, 2f)

        val boxes = ArrayList<Box>()
        var wallN = 0; var furnN = 0
        for (p in planes) {
            if (!p.vertical || p.pts.size < 4) continue
            // Polga tushgan kesma: eng uzoq ikki nuqta.
            val n = p.pts.size / 2
            var best = 0f; var ai = 0; var bi = 0
            for (i in 0 until n) for (j in i + 1 until n) {
                val d = hypot(p.pts[i * 2] - p.pts[j * 2], p.pts[i * 2 + 1] - p.pts[j * 2 + 1])
                if (d > best) { best = d; ai = i; bi = j }
            }
            if (best < 0.4f) continue
            val ax = gx(p.pts[ai * 2], p.pts[ai * 2 + 1]); val az = gz(p.pts[ai * 2], p.pts[ai * 2 + 1])
            val bx = gx(p.pts[bi * 2], p.pts[bi * 2 + 1]); val bz = gz(p.pts[bi * 2], p.pts[bi * 2 + 1])
            if (pieces(ax, az, bx, bz, 2.4f, x0, x1, z0, z1, boxes)) wallN++
        }
        for (p in horiz) {
            val hgt = p.y - floorY
            if (hgt < 0.25f || hgt > 1.3f) continue
            var fx0 = Float.MAX_VALUE; var fx1 = -Float.MAX_VALUE; var fz0 = Float.MAX_VALUE; var fz1 = -Float.MAX_VALUE
            for (i in 0 until p.pts.size / 2) {
                val x = gx(p.pts[i * 2], p.pts[i * 2 + 1]); val z = gz(p.pts[i * 2], p.pts[i * 2 + 1])
                fx0 = min(fx0, x); fx1 = max(fx1, x); fz0 = min(fz0, z); fz1 = max(fz1, z)
            }
            if (fx1 - fx0 > 3f || fz1 - fz0 > 3f || fx1 - fx0 < 0.2f || fz1 - fz0 < 0.2f) continue
            // O'yinchi turgan joyni to'smasin.
            if (0f in fx0 - 0.4f..fx1 + 0.4f && 0f in fz0 - 0.4f..fz1 + 0.4f) continue
            boxes += Box(fx0, fz0, fx1, fz1, hgt, Box.Kind.REAL)
            furnN++
        }
        return Result(x0, x1, z0, z1, boxes, floorY, floor != null, wallN, furnN)
    }

    /** Kesmani 0.5 m lik bo'laklarga bo'lib REAL to'siqlar qo'shadi; o'yinchi (0,0) yaqinidagi bo'laklar tashlanadi. */
    private fun pieces(ax: Float, az: Float, bx: Float, bz: Float, h: Float, x0: Float, x1: Float, z0: Float, z1: Float, out: MutableList<Box>): Boolean {
        val len = hypot(bx - ax, bz - az)
        val n = (len / PIECE).toInt().coerceAtLeast(1)
        var added = false
        for (k in 0 until n) {
            val t0 = k.toFloat() / n; val t1 = (k + 1).toFloat() / n
            val px0 = ax + (bx - ax) * t0; val pz0 = az + (bz - az) * t0
            val px1 = ax + (bx - ax) * t1; val pz1 = az + (bz - az) * t1
            val b = Box(min(px0, px1) - THICK, min(pz0, pz1) - THICK, max(px0, px1) + THICK, max(pz0, pz1) + THICK, h, Box.Kind.REAL)
            if (b.contains(0f, 0f, 0.5f)) continue
            if (b.x1 < x0 - 0.5f || b.x0 > x1 + 0.5f || b.z1 < z0 - 0.5f || b.z0 > z1 + 0.5f) continue
            out += b; added = true
        }
        return added
    }
}

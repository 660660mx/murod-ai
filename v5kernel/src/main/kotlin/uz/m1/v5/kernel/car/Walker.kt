package uz.m1.v5.kernel.car

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Piyoda odam (GTA uslubida): joystik kamera yo'nalishiga nisbatan, yurish 1.6 m/s, yugurish 5.2 m/s,
 * tezlanish va burilish silliq, binolar va mashinalardan o'tib ketmaydi. Haydovchi eshigi yonida mashinaga o'tiradi.
 * Yo'nalish: yaw 0 — −Z, oldinga (−sin yaw, −cos yaw).
 */
class Walker {
    var x = 0f; var z = 0f; var yaw = 0f
    var vx = 0f; var vz = 0f
    val speed get() = hypot(vx, vz)
    private val near = HashSet<Int>()

    companion object {
        const val WALK = 1.6f
        const val RUN = 5.2f
        const val R = 0.32f
        /** Eshikdan shu masofada "O'tirish" tugmasi chiqadi. */
        const val ENTER = 2.2f

        /** Haydovchi eshigi (chap tomon, O'zbekistonda rul chapda): mashina markazidan chapga 1.15 m, oldinga 0.25 m. */
        fun door(car: CarPhysics): Pair<Float, Float> =
            (car.x - car.rightX * 1.15f + car.fwdX * 0.25f) to (car.z - car.rightZ * 1.15f + car.fwdZ * 0.25f)

        /**
         * Kamera devor ichiga kirib qolmasin: ([ax],[az]) dan ([bx],[bz]) gacha 16 nuqtada bino tekshiriladi.
         * @return 0..1 — birinchi bino ichidagi nuqtagacha ulush (0.4 m zaxira bilan), bino bo'lmasa 1.
         */
        fun clearFraction(city: CityData, ax: Float, az: Float, bx: Float, bz: Float): Float {
            val set = HashSet<Int>()
            city.buildingsIn(minOf(ax, bx) - 1f, minOf(az, bz) - 1f, maxOf(ax, bx) + 1f, maxOf(az, bz) + 1f, set)
            if (set.isEmpty()) return 1f
            val len = hypot(bx - ax, bz - az).coerceAtLeast(1e-3f)
            for (k in 1..16) {
                val t = k / 16f
                val px = ax + (bx - ax) * t; val pz = az + (bz - az) * t
                for (i in set) { val b = city.buildings[i]; if (inside(px, pz, b.xs, b.zs)) return ((t * len - 0.4f) / len).coerceIn(0.12f, 1f) }
            }
            return 1f
        }

        fun inside(px: Float, pz: Float, xs: FloatArray, zs: FloatArray): Boolean {
            var c = false
            var j = xs.size - 1
            for (i in xs.indices) {
                if ((zs[i] > pz) != (zs[j] > pz) && px < (xs[j] - xs[i]) * (pz - zs[i]) / (zs[j] - zs[i]) + xs[i]) c = !c
                j = i
            }
            return c
        }
    }

    fun place(px: Float, pz: Float, h: Float) { x = px; z = pz; yaw = h; vx = 0f; vz = 0f }

    /**
     * [ix] o'ng(+)/chap, [iz] oldinga(+) — joystik (−1..1); [camYaw] — kamera yo'nalishi; [run] — yugurish.
     */
    fun step(dt: Float, ix: Float, iz: Float, run: Boolean, camYaw: Float) {
        val mag = hypot(ix, iz).coerceAtMost(1f)
        val top = if (run) RUN else WALK
        val fx = -sin(camYaw); val fz = -cos(camYaw)
        val rx = cos(camYaw); val rz = -sin(camYaw)
        var wx = rx * ix + fx * iz; var wz = rz * ix + fz * iz
        val wl = hypot(wx, wz)
        if (wl > 1e-4f) { wx = wx / wl * mag * top; wz = wz / wl * mag * top } else { wx = 0f; wz = 0f }
        // Tezlanish (to'xtash tezroq): odam bir zumda to'xtamaydi, lekin sirpanmaydi ham.
        val k = (dt * if (mag > 0.05f) 7f else 11f).coerceAtMost(1f)
        vx += (wx - vx) * k; vz += (wz - vz) * k
        x += vx * dt; z += vz * dt
        val sp = speed
        if (sp > 0.15f) {
            val want = atan2(-vx, -vz)
            var d = want - yaw
            while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat()
            yaw += d * (dt * 12f).coerceAtMost(1f)
        }
    }

    /** Binolar bilan to'qnashuv (shahar indeksidan). */
    fun collide(city: CityData) {
        near.clear()
        city.buildingsIn(x - 2f, z - 2f, x + 2f, z + 2f, near)
        for (i in near) { val b = city.buildings[i]; pushFromPolygon(b.xs, b.zs) }
    }

    /** Doira ([R]) va ko'pburchak: ichida yoki qirraga [R] dan yaqin bo'lsa — eng yaqin qirradan tashqariga suriladi. */
    fun pushFromPolygon(xs: FloatArray, zs: FloatArray): Boolean {
        val n = xs.size
        if (n < 3) return false
        var best = Float.MAX_VALUE; var cx = 0f; var cz = 0f
        for (k in 0 until n) {
            val j = (k + 1) % n
            val ax = xs[k]; val az = zs[k]; val dx = xs[j] - ax; val dz = zs[j] - az
            val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-9f) 0f else (((x - ax) * dx + (z - az) * dz) / l2).coerceIn(0f, 1f)
            val px = ax + dx * t; val pz = az + dz * t
            val d = hypot(x - px, z - pz)
            if (d < best) { best = d; cx = px; cz = pz }
        }
        val inside = pip(x, z, xs, zs)
        if (!inside && best >= R) return false
        // Tashqariga yo'nalish: ichida bo'lsa — qirra nuqtasi tomon, tashqarida — qirradan uzoqlashish.
        var nx = if (inside) cx - x else x - cx; var nz = if (inside) cz - z else z - cz
        val l = hypot(nx, nz)
        if (l < 1e-5f) return false
        nx /= l; nz /= l
        x = cx + nx * (R + 0.005f); z = cz + nz * (R + 0.005f)
        // Devorga qarab tezlik yo'qoladi, bo'ylab qoladi.
        val vn = vx * nx + vz * nz
        if (vn < 0f) { vx -= vn * nx; vz -= vn * nz }
        return true
    }

    /** Doira va mashina (yo'naltirilgan to'rtburchak, uzunlik [len], kenglik [wid]). */
    fun pushFromBox(cx: Float, cz: Float, yaw: Float, len: Float, wid: Float): Boolean {
        val fx = sin(yaw); val fz = -cos(yaw)
        val rx = cos(yaw); val rz = sin(yaw)
        val dx = x - cx; val dz = z - cz
        val lf = dx * fx + dz * fz; val lr = dx * rx + dz * rz
        val hl = len / 2; val hw = wid / 2
        val qf = lf.coerceIn(-hl, hl); val qr = lr.coerceIn(-hw, hw)
        val ex = lf - qf; val er = lr - qr
        val d = sqrt(ex * ex + er * er)
        if (d >= R) return false
        val (nf, nr, depth) = if (d > 1e-4f) Triple(ex / d, er / d, R - d) else {
            // Ichida: eng yaqin yon tomonga.
            val toF = hl - kotlin.math.abs(lf); val toR = hw - kotlin.math.abs(lr)
            if (toF < toR) Triple(kotlin.math.sign(lf), 0f, toF + R) else Triple(0f, kotlin.math.sign(lr), toR + R)
        }
        val nx = fx * nf + rx * nr; val nz = fz * nf + rz * nr
        x += nx * depth; z += nz * depth
        val vn = vx * nx + vz * nz
        if (vn < 0f) { vx -= vn * nx; vz -= vn * nz }
        return true
    }

    fun canEnter(car: CarPhysics): Boolean { val (dx, dz) = door(car); return hypot(x - dx, z - dz) < ENTER && car.speed < 1.5f }

    private fun pip(px: Float, pz: Float, xs: FloatArray, zs: FloatArray) = inside(px, pz, xs, zs)
}

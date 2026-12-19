package uz.m1.v5.kernel.konter

import uz.m1.v5.kernel.Vec3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** 4×4 matritsalar, OpenGL tartibida (ustun bo'yicha). ARCore matritsalari ham shu ko'rinishda. */
object Mat {
    fun identity() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }

    fun perspective(fovYDeg: Float, aspect: Float, near: Float = 0.05f, far: Float = 200f): FloatArray {
        val f = 1f / tan(Math.toRadians(fovYDeg / 2.0)).toFloat()
        return FloatArray(16).also {
            it[0] = f / aspect; it[5] = f
            it[10] = (far + near) / (near - far); it[11] = -1f
            it[14] = 2f * far * near / (near - far)
        }
    }

    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (c in 0 until 4) for (rr in 0 until 4) {
            var s = 0f
            for (k in 0 until 4) s += a[k * 4 + rr] * b[c * 4 + k]
            r[c * 4 + rr] = s
        }
        return r
    }

    /**
     * Dunyo nuqtasini ekranga: [out] = (x px, y px, chuqurlik m). Kamera orqasida bo'lsa false.
     */
    fun project(viewProj: FloatArray, view: FloatArray, p: Vec3, w: Float, h: Float, out: FloatArray): Boolean {
        val x = viewProj[0] * p.x + viewProj[4] * p.y + viewProj[8] * p.z + viewProj[12]
        val y = viewProj[1] * p.x + viewProj[5] * p.y + viewProj[9] * p.z + viewProj[13]
        val ww = viewProj[3] * p.x + viewProj[7] * p.y + viewProj[11] * p.z + viewProj[15]
        if (ww <= 0.05f) return false
        out[0] = (x / ww * 0.5f + 0.5f) * w
        out[1] = (1f - (y / ww * 0.5f + 0.5f)) * h
        // Kamera fazosidagi masofa (−z).
        out[2] = -(view[2] * p.x + view[6] * p.y + view[10] * p.z + view[14])
        return true
    }

    /** Ko'rish matritsasidan kamera holati va qarash yo'nalishi (dunyo fazosida). */
    fun cameraPos(view: FloatArray): Vec3 {
        // V = [R | t] → pozitsiya = −Rᵀ t
        val tx = view[12]; val ty = view[13]; val tz = view[14]
        return Vec3(
            -(view[0] * tx + view[1] * ty + view[2] * tz),
            -(view[4] * tx + view[5] * ty + view[6] * tz),
            -(view[8] * tx + view[9] * ty + view[10] * tz),
        )
    }
    fun cameraForward(view: FloatArray) = Vec3(-view[2], -view[6], -view[10])
    fun cameraUp(view: FloatArray) = Vec3(view[1], view[5], view[9])
    fun cameraRight(view: FloatArray) = Vec3(view[0], view[4], view[8])

    /** Ko'rish matritsasi: [eye] dan [target] ga qarab. */
    fun lookAt(eye: Vec3, target: Vec3, up: Vec3 = Vec3(0f, 1f, 0f)): FloatArray {
        fun norm(v: Vec3): Vec3 { val l = v.length(); return if (l < 1e-6f) v else v * (1f / l) }
        fun cross(a: Vec3, b: Vec3) = Vec3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)
        val zb = norm(eye - target)
        val xr = norm(cross(up, zb))
        val yu = cross(zb, xr)
        val v = FloatArray(16)
        v[0] = xr.x; v[4] = xr.y; v[8] = xr.z
        v[1] = yu.x; v[5] = yu.y; v[9] = yu.z
        v[2] = zb.x; v[6] = zb.y; v[10] = zb.z
        v[12] = -xr.dot(eye); v[13] = -yu.dot(eye); v[14] = -zb.dot(eye); v[15] = 1f
        return v
    }

    /** Gorizontal yo'nalish burchagi (radian): 0 = −Z (oldinga), musbat = chapga burilish. */
    fun yawOf(dir: Vec3) = atan2(-dir.x, -dir.z)

    fun dirFromYaw(yaw: Float) = Vec3(-sin(yaw), 0f, -cos(yaw))

    /**
     * Telefon aylanish sensori (SensorManager.getRotationMatrixFromVector, 3×3, qator bo'yicha) dan ko'rish matritsasi.
     * Sensor dunyosi: X sharq, Y shimol, Z yuqori → o'yin dunyosi: x sharq, y yuqori, z janub.
     * [yaw0]: boshlanishdagi yo'nalish, o'yin "oldinga"si shu tomonga to'g'ri keladi.
     */
    fun viewFromRotation(r: FloatArray, pos: Vec3, yaw0: Float): FloatArray {
        // Qurilma o'qlari (orqa kamera = qurilma o'qlari) dunyoda: ustunlar R.
        fun col(i: Int) = Vec3(r[i], r[3 + i], r[6 + i])
        fun toGame(v: Vec3) = Vec3(v.x, v.z, -v.y)
        val c = cos(-yaw0); val s = sin(-yaw0)
        fun rotY(v: Vec3) = Vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z)
        val xr = rotY(toGame(col(0))); val yr = rotY(toGame(col(1))); val zr = rotY(toGame(col(2)))
        val v = FloatArray(16)
        // Ko'rish aylanishi = (kamera→dunyo)ᵀ: qatorlar = kamera o'qlari.
        v[0] = xr.x; v[4] = xr.y; v[8] = xr.z
        v[1] = yr.x; v[5] = yr.y; v[9] = yr.z
        v[2] = zr.x; v[6] = zr.y; v[10] = zr.z
        v[12] = -(xr.x * pos.x + xr.y * pos.y + xr.z * pos.z)
        v[13] = -(yr.x * pos.x + yr.y * pos.y + yr.z * pos.z)
        v[14] = -(zr.x * pos.x + zr.y * pos.y + zr.z * pos.z)
        v[15] = 1f
        return v
    }

    /** Aylanish sensoridan kamera qarashining o'yin dunyosidagi yaw'i (boshlanishdagi yo'nalish [yaw0] uchun). */
    fun sensorYaw(r: FloatArray): Float {
        // Kamera qarashi = qurilma −Z; o'yin dunyosida (−r2, −r8, r5).
        return yawOf(Vec3(-r[2], -r[8], r[5]))
    }
}

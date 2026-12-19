package uz.m1.v5.kernel.konter

import uz.m1.v5.kernel.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** Kamera o'qlari (o'ng, yuqori, orqa) — yuqori = +Y bo'lgan "real" dunyoda. */
class Axes(val right: Vec3, val up: Vec3, val back: Vec3) {
    val forward get() = back * -1f
    /** Gorizontal qarash yo'nalishi. */
    val yaw get() = Mat.yawOf(forward)

    companion object {
        /** SensorManager.getRotationMatrixFromVector (3×3) dan: X sharq, Y shimol, Z yuqori → x, y yuqori, z janub. */
        fun fromSensor(r: FloatArray): Axes {
            fun col(i: Int) = Vec3(r[i], r[6 + i], -r[3 + i])
            return Axes(col(0), col(1), col(2))
        }
        /** ARCore (yoki istalgan GL) ko'rish matritsasidan. */
        fun fromView(v: FloatArray) = Axes(Vec3(v[0], v[4], v[8]), Vec3(v[1], v[5], v[9]), Vec3(v[2], v[6], v[10]))
    }
}

/**
 * Real dunyo → o'yin dunyosi bog'lovchisi. Har raund boshida o'yinchi qayerda va qaysi tomonga qarab turgan bo'lsa,
 * o'sha joy uning spawn nuqtasiga to'g'ri keladi. Shuning uchun real xonada orqaga qaytish shart emas.
 * [scale]: real 1 m qadam o'yinda necha metr (kichik xonada katta).
 */
class Anchor(var scale: Float = 1f, var baseEye: Float = 1.45f) {
    private var rx = 0f; private var ry = 0f; private var rz = 0f
    private var sx = 0f; private var sz = 0f
    var theta = 0f; private set

    fun reset(real: Vec3, realYaw: Float, spawnX: Float, spawnZ: Float, spawnYaw: Float) {
        rx = real.x; ry = real.y; rz = real.z
        sx = spawnX; sz = spawnZ
        theta = spawnYaw - realYaw
    }

    /** O'yindagi ko'z holati. */
    fun pos(real: Vec3, eyeFromReal: Boolean): Vec3 {
        val dx = (real.x - rx) * scale; val dz = (real.z - rz) * scale
        val c = cos(theta); val s = sin(theta)
        val eye = if (eyeFromReal) (baseEye + (real.y - ry)).coerceIn(0.4f, 2.1f) else baseEye
        return Vec3(sx + c * dx + s * dz, eye, sz - s * dx + c * dz)
    }

    /** O'yin dunyosidagi ko'rish matritsasi. */
    fun view(a: Axes, pos: Vec3): FloatArray {
        val c = cos(theta); val s = sin(theta)
        fun rot(v: Vec3) = Vec3(c * v.x + s * v.z, v.y, -s * v.x + c * v.z)
        val xr = rot(a.right); val yr = rot(a.up); val zr = rot(a.back)
        val v = FloatArray(16)
        v[0] = xr.x; v[4] = xr.y; v[8] = xr.z
        v[1] = yr.x; v[5] = yr.y; v[9] = yr.z
        v[2] = zr.x; v[6] = zr.y; v[10] = zr.z
        v[12] = -(xr.x * pos.x + xr.y * pos.y + xr.z * pos.z)
        v[13] = -(yr.x * pos.x + yr.y * pos.y + yr.z * pos.z)
        v[14] = -(zr.x * pos.x + zr.y * pos.y + zr.z * pos.z)
        v[15] = 1f
        return v
    }
}

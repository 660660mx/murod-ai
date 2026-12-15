package uz.m1.core

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// O'qlar: x — o'ngga, y — tepaga, z — tomoshabinga qarab. Uzunlik birligi — metr.

fun Vec3.cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
fun Vec3.normalized(fallback: Vec3 = Vec3(0f, 1f, 0f)): Vec3 {
    val l = length()
    return if (l > 1e-7f) this * (1f / l) else fallback
}
operator fun Vec3.unaryMinus() = Vec3(-x, -y, -z)
fun lerp(a: Vec3, b: Vec3, t: Float) = a + (b - a) * t
fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun smoothstep(a: Float, b: Float, v: Float): Float {
    val t = ((v - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}
val ZERO = Vec3(0f, 0f, 0f)

data class Quat(val x: Float, val y: Float, val z: Float, val w: Float) {
    operator fun times(o: Quat) = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z,
    )
    fun inverse() = Quat(-x, -y, -z, w)
    fun rotate(v: Vec3): Vec3 {
        val u = Vec3(x, y, z)
        val t = u.cross(v) * 2f
        return v + t * w + u.cross(t)
    }
    fun normalized(): Quat {
        val l = sqrt(x * x + y * y + z * z + w * w)
        return if (l < 1e-8f) IDENTITY else Quat(x / l, y / l, z / l, w / l)
    }
    /** Burilish burchagi, radian. */
    fun angle() = 2 * acos(abs(w).coerceAtMost(1f))

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)
        fun axis(a: Vec3, rad: Float): Quat {
            val n = a.normalized(); val s = sin(rad / 2)
            return Quat(n.x * s, n.y * s, n.z * s, cos(rad / 2))
        }
        fun between(from: Vec3, to: Vec3): Quat {
            val a = from.normalized(); val b = to.normalized()
            val d = a.dot(b)
            if (d < -0.9999f) {
                val side = if (abs(a.x) < 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)
                return axis(a.cross(side), Math.PI.toFloat())
            }
            val c = a.cross(b)
            return Quat(c.x, c.y, c.z, 1 + d).normalized()
        }
        /** Ustunlari ortonormal x, y, z bo'lgan burilish. */
        fun basis(x: Vec3, y: Vec3, z: Vec3): Quat {
            val tr = x.x + y.y + z.z
            return when {
                tr > 0 -> { val s = sqrt(tr + 1) * 2; Quat((y.z - z.y) / s, (z.x - x.z) / s, (x.y - y.x) / s, s / 4) }
                x.x > y.y && x.x > z.z -> {
                    val s = sqrt(1 + x.x - y.y - z.z) * 2
                    Quat(s / 4, (y.x + x.y) / s, (z.x + x.z) / s, (y.z - z.y) / s)
                }
                y.y > z.z -> {
                    val s = sqrt(1 + y.y - x.x - z.z) * 2
                    Quat((y.x + x.y) / s, s / 4, (z.y + y.z) / s, (z.x - x.z) / s)
                }
                else -> {
                    val s = sqrt(1 + z.z - x.x - y.y) * 2
                    Quat((z.x + x.z) / s, (z.y + y.z) / s, s / 4, (x.y - y.x) / s)
                }
            }.normalized()
        }
        fun slerp(a: Quat, b: Quat, t: Float): Quat {
            var d = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w
            val s = if (d < 0) -1f else 1f
            d = abs(d)
            var ka = 1 - t; var kb = t
            if (d < 0.9995f) {
                val th = acos(d); val si = sin(th)
                ka = sin((1 - t) * th) / si; kb = sin(t * th) / si
            }
            kb *= s
            return Quat(a.x * ka + b.x * kb, a.y * ka + b.y * kb, a.z * ka + b.z * kb, a.w * ka + b.w * kb).normalized()
        }
    }
}

/** Joylashuv va burilish. */
data class Pose(val pos: Vec3 = ZERO, val rot: Quat = Quat.IDENTITY) {
    fun apply(p: Vec3) = rot.rotate(p) + pos
    fun inverse(): Pose { val i = rot.inverse(); return Pose(i.rotate(-pos), i) }
    operator fun times(o: Pose) = Pose(apply(o.pos), (rot * o.rot).normalized())
    fun matrix(scale: Float = 1f) = Mat4.trs(pos, rot, Vec3(scale, scale, scale))
    companion object {
        val IDENTITY = Pose()
        fun blend(a: Pose, b: Pose, t: Float) = Pose(lerp(a.pos, b.pos, t), Quat.slerp(a.rot, b.rot, t))
    }
}

/** 4x4 matritsa, OpenGL tartibida (ustunlar bo'yicha). */
object Mat4 {
    fun identity() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }

    fun trs(t: Vec3, r: Quat, s: Vec3): FloatArray {
        val x = r.rotate(Vec3(s.x, 0f, 0f)); val y = r.rotate(Vec3(0f, s.y, 0f)); val z = r.rotate(Vec3(0f, 0f, s.z))
        return floatArrayOf(x.x, x.y, x.z, 0f, y.x, y.y, y.z, 0f, z.x, z.y, z.z, 0f, t.x, t.y, t.z, 1f)
    }

    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val o = FloatArray(16)
        for (c in 0..3) for (r in 0..3) {
            var s = 0f
            for (k in 0..3) s += a[k * 4 + r] * b[c * 4 + k]
            o[c * 4 + r] = s
        }
        return o
    }

    fun point(m: FloatArray, p: Vec3) = Vec3(
        m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12],
        m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13],
        m[2] * p.x + m[6] * p.y + m[10] * p.z + m[14],
    )

    fun perspective(fovY: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val f = 1 / tan(fovY / 2)
        return FloatArray(16).also {
            it[0] = f / aspect; it[5] = f
            it[10] = (far + near) / (near - far); it[11] = -1f; it[14] = 2 * far * near / (near - far)
        }
    }

    fun ortho(half: Float, near: Float, far: Float) = FloatArray(16).also {
        it[0] = 1 / half; it[5] = 1 / half; it[10] = -2 / (far - near); it[14] = -(far + near) / (far - near); it[15] = 1f
    }
}

data class Ray(val from: Vec3, val dir: Vec3) {
    fun at(t: Float) = from + dir * t
}

/** Virtual kamera: ekran piksellari bilan fazo orasidagi bog'lanish. */
data class View3(
    val width: Float, val height: Float, val fovY: Float, val camera: Pose = Pose.IDENTITY,
    /** Bosh nuqtaning ekran markazidan siljishi, piksel: bosh harakatiga mos "derazadan qarash" uchun. */
    val shiftX: Float = 0f, val shiftY: Float = 0f,
) {
    /** Ko'z [x], [y] metrga siljiganda [plane] masofadagi tekislik joyida qoladi, qolgani chuqurligiga mos suriladi. */
    fun eye(x: Float, y: Float, plane: Float) = copy(camera = camera * Pose(Vec3(x, y, 0f)), shiftX = focal * x / plane, shiftY = -focal * y / plane)

    val aspect get() = width / height
    val focal get() = height / 2 / tan(fovY / 2)
    val worldToCamera: Pose = camera.inverse()

    /** Ekran nuqtasi (x, y — piksel, z — kameradan oldindagi masofa) yoki kamera ortida bo'lsa null. */
    fun project(p: Vec3): Vec3? {
        val c = worldToCamera.apply(p)
        if (c.z > -0.01f) return null
        return Vec3(width / 2 + shiftX + focal * c.x / -c.z, height / 2 + shiftY - focal * c.y / -c.z, -c.z)
    }

    fun ray(px: Float, py: Float): Ray {
        val d = Vec3((px - shiftX - width / 2) / focal, (height / 2 - py + shiftY) / focal, -1f)
        return Ray(camera.pos, camera.rot.rotate(d.normalized()))
    }

    /** Kameradan [depth] metr oldindagi, ekranda ([px], [py]) da ko'rinadigan nuqta. */
    fun unproject(px: Float, py: Float, depth: Float) = camera.apply(
        Vec3((px - shiftX - width / 2) / focal * depth, (height / 2 - py + shiftY) / focal * depth, -depth),
    )

    fun projection(near: Float = 0.02f, far: Float = 30f) = Mat4.perspective(fovY, aspect, near, far).also { it[8] = -2 * shiftX / width; it[9] = 2 * shiftY / height }

    /**
     * Fazodagi to'rtburchakning ([pose], [w] x [h] metr) mahalliy piksellaridan ekran piksellariga
     * gomografiya: 9 qiymat, qatorlar bo'yicha. Kamera ortiga o'tgan burchak bo'lsa null.
     */
    fun homography(pose: Pose, w: Float, h: Float, localW: Float, localH: Float): FloatArray? {
        val m = worldToCamera * pose
        val ox = m.apply(Vec3(-w / 2, h / 2, 0f))
        val ex = m.rot.rotate(Vec3(w / localW, 0f, 0f))
        val ey = m.rot.rotate(Vec3(0f, -h / localH, 0f))
        for (c in listOf(ox, ox + ex * localW, ox + ey * localH, ox + ex * localW + ey * localH)) if (c.z > -0.03f) return null
        // Musbat w bo'lishi uchun -z olinadi.
        fun row(k: (Vec3) -> Float) = floatArrayOf(k(ex), k(ey), k(ox))
        val cx = width / 2 + shiftX; val cy = height / 2 + shiftY
        val a = row { focal * it.x - cx * it.z }
        val b = row { -focal * it.y - cy * it.z }
        val c = row { -it.z }
        val n = 1 / c[2]
        return FloatArray(9) { (if (it < 3) a[it] else if (it < 6) b[it - 3] else c[it - 6]) * n }
    }
}

fun angleDelta(a: Float, b: Float): Float {
    var d = (a - b) % 360f
    if (d > 180) d -= 360f
    if (d < -180) d += 360f
    return d
}

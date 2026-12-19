package uz.m1.v5.kernel

import kotlin.math.sqrt

/** Ekran yoki tasvir tekisligidagi nuqta. Kuzatuvda normallashgan (0..1) qiymatlar ishlatiladi. */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)
    fun length() = sqrt(x * x + y * y)
    fun dist(o: Vec2) = (this - o).length()

    companion object { val ZERO = Vec2(0f, 0f) }
}

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun length() = sqrt(dot(this))
    fun dist(o: Vec3) = (this - o).length()
    fun xy() = Vec2(x, y)

    companion object { val ZERO = Vec3(0f, 0f, 0f) }
}

/** Ekrandagi to'g'ri to'rtburchak (piksel). Bosish nishonlari va magnit uchun. */
data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val cx get() = (left + right) / 2f
    val cy get() = (top + bottom) / 2f
    val width get() = right - left
    val height get() = bottom - top
    fun contains(p: Vec2) = p.x in left..right && p.y in top..bottom

    /** Nuqtadan to'rtburchak chetigacha masofa (ichida bo'lsa 0). */
    fun distanceTo(p: Vec2): Float {
        val dx = maxOf(left - p.x, 0f, p.x - right)
        val dy = maxOf(top - p.y, 0f, p.y - bottom)
        return sqrt(dx * dx + dy * dy)
    }
}

internal fun clamp01(v: Float) = v.coerceIn(0f, 1f)

/** 0 dan 1 gacha silliq o'tish (Hermite). */
internal fun smoothstep(edge0: Float, edge1: Float, v: Float): Float {
    val t = clamp01((v - edge0) / (edge1 - edge0))
    return t * t * (3f - 2f * t)
}

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

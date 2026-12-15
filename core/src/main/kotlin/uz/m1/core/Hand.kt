package uz.m1.core

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun length() = sqrt(dot(this))
    val isFinite get() = x.isFinite() && y.isFinite() && z.isFinite()
}

enum class Side { LEFT, RIGHT }

/** Detektor bergan xom natija. [points] — kadrga nisbatan 0..1, [world] — metrda (model bahosi). */
data class RawHand(
    val points: List<Vec3>,
    val world: List<Vec3>,
    val side: Side,
    val score: Float,
)

/** MediaPipe qo'l modelidagi 21 nuqta tartibi. */
object Lm {
    const val COUNT = 21
    const val WRIST = 0
    const val INDEX_MCP = 5
    const val MIDDLE_MCP = 9
    const val RING_MCP = 13
    const val PINKY_MCP = 17

    /** Har barmoq uchun asosiy, o'rta bo'g'im va uch. Bosh barmoq birinchi. */
    val FINGERS = listOf(
        Triple(2, 3, 4), Triple(5, 6, 8), Triple(9, 10, 12), Triple(13, 14, 16), Triple(17, 18, 20),
    )
    val TIPS = setOf(4, 8, 12, 16, 20)
    val BONES = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4,
        0 to 5, 5 to 6, 6 to 7, 7 to 8,
        5 to 9, 9 to 10, 10 to 11, 11 to 12,
        9 to 13, 13 to 14, 14 to 15, 15 to 16,
        13 to 17, 17 to 18, 18 to 19, 19 to 20, 0 to 17,
    )
}

object HandMath {
    /** Kaft markazi. Natija kadr balandligi birligida: x o'qi [aspect] (eni/bo'yi) ga ko'paytirilgan. */
    fun palmCenter(p: List<Vec3>, aspect: Float): Vec3 {
        val ids = intArrayOf(Lm.WRIST, Lm.INDEX_MCP, Lm.MIDDLE_MCP, Lm.RING_MCP, Lm.PINKY_MCP)
        var s = Vec3(0f, 0f, 0f)
        for (i in ids) s += p[i]
        s *= 1f / ids.size
        return Vec3(s.x * aspect, s.y, s.z)
    }

    /** Kaft o'lchami: bo'yi va enining kattasi, shunda qo'l yon tursa ham nolga tushib ketmaydi. */
    fun palmSize(p: List<Vec3>, aspect: Float): Float = maxOf(
        dist2(p[Lm.WRIST], p[Lm.MIDDLE_MCP], aspect),
        dist2(p[Lm.INDEX_MCP], p[Lm.PINKY_MCP], aspect) * 1.2f,
        0.01f,
    )

    fun dist2(a: Vec3, b: Vec3, aspect: Float): Float {
        val dx = (a.x - b.x) * aspect
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    /** 0 — barmoq to'liq yozilgan, 1 — to'liq bukilgan. */
    fun curl(p: List<Vec3>, finger: Int): Float {
        val (base, mid, tip) = Lm.FINGERS[finger]
        val a = p[mid] - p[base]
        val b = p[tip] - p[mid]
        val len = a.length() * b.length()
        if (len < 1e-9f) return 0f
        val bend = Math.toDegrees(acos((a.dot(b) / len).coerceIn(-1f, 1f)).toDouble()).toFloat()
        val full = if (finger == 0) 80f else 130f
        return (bend / full).coerceIn(0f, 1f)
    }

    /** Bilakdan o'rta barmoq asosiga yo'nalish, gradus: 0 — o'ngga, 90 — tepaga. */
    fun directionDeg(p: List<Vec3>, aspect: Float): Float {
        val d = p[Lm.MIDDLE_MCP] - p[Lm.WRIST]
        return Math.toDegrees(atan2(-d.y.toDouble(), (d.x * aspect).toDouble())).toFloat()
    }
}

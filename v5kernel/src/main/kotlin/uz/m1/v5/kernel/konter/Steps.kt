package uz.m1.v5.kernel.konter

import kotlin.math.sqrt

/**
 * Qadamni akselerometrdan aniqlash (tizim qadam sensori ba'zi telefonlarda 1–2 s kechikadi).
 * Tortishish past chastotali filtr bilan ayriladi, vertikal tebranish cho'qqisi = qadam.
 */
class StepDetector(
    private val threshold: Float = 1.25f,
    private val minIntervalMs: Long = 280,
    private val maxIntervalMs: Long = 2000,
) {
    private var gravity = 9.81f
    private var smooth = 0f
    private var armed = false
    private var lastStepMs = 0L
    private var peak = 0f
    var steps = 0; private set

    /** @return true — shu namunada qadam tugadi. */
    fun add(ax: Float, ay: Float, az: Float, tMs: Long): Boolean {
        val mag = sqrt(ax * ax + ay * ay + az * az)
        gravity += (mag - gravity) * 0.02f
        val lin = mag - gravity
        smooth += (lin - smooth) * 0.35f
        if (!armed && smooth > threshold) { armed = true; peak = smooth }
        if (armed) {
            if (smooth > peak) peak = smooth
            if (smooth < 0f) {
                armed = false
                val dt = tMs - lastStepMs
                if (dt >= minIntervalMs) {
                    lastStepMs = tMs
                    steps++
                    return true
                }
            }
        }
        return false
    }

    /** Oxirgi qadamdan beri vaqt: yurish to'xtaganini bilish uchun. */
    fun walking(nowMs: Long) = nowMs - lastStepMs < maxIntervalMs
}

/** Kiyimdagi belgi rangi: jamoa yoki o'yinchini tanish (R-401). */
enum class Marker(val label: String, val rgb: Int) {
    RED("qizil", 0xFFE53935.toInt()), BLUE("ko'k", 0xFF1E88E5.toInt()), GREEN("yashil", 0xFF43A047.toInt()), YELLOW("sariq", 0xFFFDD835.toInt());

    companion object {
        /** O'rtacha rang (0..255) bo'yicha: to'yinganlik past (oq/kulrang/qora) bo'lsa — null. */
        fun classify(r: Int, g: Int, b: Int): Marker? {
            val max = maxOf(r, g, b); val min = minOf(r, g, b)
            if (max < 50) return null
            val sat = (max - min).toFloat() / max
            if (sat < 0.35f) return null
            val d = (max - min).toFloat()
            var h = when (max) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }
            if (h < 0) h += 360f
            return when {
                h < 20f || h >= 330f -> RED
                h < 70f -> YELLOW
                h < 165f -> GREEN
                h in 190f..260f -> BLUE
                else -> null
            }
        }
    }
}

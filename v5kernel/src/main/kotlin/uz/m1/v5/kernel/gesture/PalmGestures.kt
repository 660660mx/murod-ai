package uz.m1.v5.kernel.gesture

import uz.m1.v5.kernel.HandPose
import uz.m1.v5.kernel.HandShape
import uz.m1.v5.kernel.Vec2
import kotlin.math.abs

/**
 * Ochiq kaft ishoralari: media va sahifani qo'l bilan boshqarish (R-202).
 *  - SWIPE_LEFT/RIGHT/UP/DOWN: ochiq kaft bilan tez siltash;
 *  - HOLD: ochiq kaftni ~0.7 s qimirlatmay tutish (pauza / davom).
 * Chimchilash va kursor bilan to'qnashmaydi: faqat OPEN shaklda ishlaydi,
 * har ishoradan keyin qisqa tanaffus bor (bitta harakat ikki marta sanalmaydi).
 */
class PalmGestures(
    private val minTravel: Float = 0.16f,
    private val maxDurationMs: Long = 420,
    private val holdMs: Long = 700,
    private val holdMaxSpeed: Float = 0.10f,
    private val cooldownMs: Long = 650,
) {
    enum class Gesture { SWIPE_LEFT, SWIPE_RIGHT, SWIPE_UP, SWIPE_DOWN, HOLD }

    private class Sample(val t: Long, val p: Vec2)
    private val trail = ArrayDeque<Sample>()
    private var cooldownUntil = 0L
    private var stillSince = -1L
    private var holdFired = false

    fun reset() { trail.clear(); stillSince = -1; holdFired = false }

    /** @param pose null = qo'l yo'q. @return aniqlangan ishora yoki null. */
    fun update(pose: HandPose?, timeMs: Long): Gesture? {
        if (pose == null || pose.shape != HandShape.OPEN) { reset(); return null }
        val p = pose.anchor
        trail.addLast(Sample(timeMs, p))
        while (trail.isNotEmpty() && timeMs - trail.first().t > maxDurationMs) trail.removeFirst()
        if (timeMs < cooldownUntil) return null

        // Siltash: oynadagi eng uzoq siljish.
        val first = trail.first()
        val d = p - first.p
        val ax = abs(d.x); val ay = abs(d.y)
        if (trail.size >= 3 && maxOf(ax, ay) >= minTravel) {
            val g = if (ax > ay * 1.6f) (if (d.x > 0) Gesture.SWIPE_RIGHT else Gesture.SWIPE_LEFT)
            else if (ay > ax * 1.6f) (if (d.y > 0) Gesture.SWIPE_DOWN else Gesture.SWIPE_UP)
            else null
            if (g != null) { fire(timeMs); return g }
        }

        // Ushlab turish: tezlik past bo'lsa vaqt sanaladi.
        val prev = if (trail.size >= 2) trail[trail.size - 2] else null
        val speed = if (prev == null || timeMs == prev.t) 0f else p.dist(prev.p) / ((timeMs - prev.t) / 1000f)
        if (speed < holdMaxSpeed) {
            if (stillSince < 0) stillSince = timeMs
            if (!holdFired && timeMs - stillSince >= holdMs) { holdFired = true; cooldownUntil = timeMs + cooldownMs; return Gesture.HOLD }
        } else {
            stillSince = -1
        }
        return null
    }

    private fun fire(t: Long) {
        cooldownUntil = t + cooldownMs
        trail.clear(); stillSince = -1
    }
}

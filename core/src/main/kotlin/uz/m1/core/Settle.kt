package uz.m1.core

import kotlin.math.abs

/**
 * Oynani "taxminan" qo'yish yetarli: qo'yib yuborilganda u yaqin oynaning chetiga o'zi jipslashadi, tekislanadi va
 * foydalanuvchiga qaraydi. Millimetrlab mo'ljallash shart emas.
 */
object Settle {
    const val GAP = .012f
    private const val NEAR = .055f

    /** [w] uchun yangi joy; o'zgarish kerak bo'lmasa null. */
    fun place(w: SpaceWindow, others: List<SpaceWindow>, camera: Pose): Pose? {
        val inv = camera.inverse(); val p = inv * w.pose; val n = p.rot.rotate(Vec3(0f, 0f, 1f))
        // Atayin qattiq burib qo'yilgan oynaga tegilmaydi.
        if (n.z < .80f) return null
        var x = p.pos.x; var y = p.pos.y; var z = p.pos.z; var rot = face(p.pos); var best = NEAR; var hit: Pose? = null
        for (o in others) { if (o === w) continue
            val q = inv * o.pose; if (q.rot.rotate(Vec3(0f, 0f, 1f)).z < .6f || abs(q.pos.z - p.pos.z) > .22f) continue
            val dx = (o.w + w.w) / 2 + GAP; val dy = (o.h + w.h) / 2 + GAP
            val side = abs(p.pos.y - q.pos.y) < (o.h + w.h) / 2 * .8f; val over = abs(p.pos.x - q.pos.x) < (o.w + w.w) / 2 * .8f
            for (s in intArrayOf(-1, 1)) {
                // Yonma-yon: qo'shni oynaning o'z tekisligida.
                if (side) { val at = q * Vec3(s * dx, 0f, 0f); val d = abs(at.x - p.pos.x); if (d < best) { best = d; val y0 = align(p.pos.y - q.pos.y, o.h, w.h); hit = Pose(q * Vec3(s * dx, y0, 0f), q.rot) } }
                if (over) { val at = q * Vec3(0f, s * dy, 0f); val d = abs(at.y - p.pos.y); if (d < best) { best = d; val x0 = align(p.pos.x - q.pos.x, o.w, w.w); hit = Pose(q * Vec3(x0, s * dy, 0f), q.rot) } }
            }
        }
        hit?.let { x = it.pos.x; y = it.pos.y; z = it.pos.z; rot = it.rot }
        return camera * Pose(Vec3(x, y, z), rot)
    }
    /** Markazi yoki cheti deyarli bir chiziqda bo'lsa, aynan tekislanadi. */
    private fun align(d: Float, a: Float, b: Float): Float { val e = (a - b) / 2; return listOf(0f, e, -e).minByOrNull { abs(it - d) }!!.takeIf { abs(it - d) < NEAR } ?: d }
    private fun face(p: Vec3): Quat { val z = (p * -1f).normalized(); val x = Vec3(0f, 1f, 0f).cross(z).normalized(Vec3(1f, 0f, 0f)); return Quat.basis(x, z.cross(x), z) }
    private operator fun Pose.times(v: Vec3) = apply(v)
}

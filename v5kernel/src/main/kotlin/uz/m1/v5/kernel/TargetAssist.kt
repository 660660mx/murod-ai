package uz.m1.v5.kernel

/**
 * Nishon magniti: kursor tugmaga yaqinlashganda unga yumshoq tortiladi.
 * Kichik tugmalarni ham qo'l bilan aniq bosish uchun. Kursor faqat ko'rinishda tortiladi,
 * qo'l harakati o'zgarmaydi, shuning uchun nishondan chiqib ketish ham oson.
 */
class TargetAssist(
    /** Tugma chetidan shu masofada (px) tortish boshlanadi. */
    var radiusPx: Float = 56f,
    /** Chetga tortish kuchi (0..1). */
    var edgeStrength: Float = 0.65f,
    /** Ichida markazga tortish kuchi (0..1). */
    var centerStrength: Float = 0.22f,
) {
    @Volatile var targets: List<Rect> = emptyList()

    /** Kursorga eng yaqin nishon va tortilgan holat. */
    fun apply(p: Vec2): Pair<Vec2, Rect?> {
        val list = targets
        if (list.isEmpty()) return p to null
        var best: Rect? = null
        var bestD = Float.MAX_VALUE
        for (r in list) {
            val d = r.distanceTo(p)
            // Bir nechta nishon ichida bo'lsa, markazi yaqinrog'i tanlanadi.
            val score = if (d == 0f) -1f / (1f + p.dist(Vec2(r.cx, r.cy))) else d
            if (score < bestD) { bestD = score; best = r }
        }
        val r = best ?: return p to null
        val d = r.distanceTo(p)
        if (d == 0f) {
            val c = Vec2(r.cx, r.cy)
            return (p + (c - p) * centerStrength) to r
        }
        if (d > radiusPx) return p to null
        val edge = Vec2(p.x.coerceIn(r.left, r.right), p.y.coerceIn(r.top, r.bottom))
        // Chetdan biroz ichkariga: aynan chegarada qolib ketmasin.
        val inside = edge + (Vec2(r.cx, r.cy) - edge) * 0.15f
        val k = edgeStrength * (1f - d / radiusPx)
        return (p + (inside - p) * k) to r
    }
}

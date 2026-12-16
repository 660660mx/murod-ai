package uz.m1.core

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Bosiladigan narsaning chegarasi; [key] — uni boshqalaridan ajratadi. */
class Box(val left: Float, val top: Float, val right: Float, val bottom: Float, val key: Any) {
    val width get() = right - left
    val height get() = bottom - top
    /** Nuqtadan chetgacha masofa; ichida bo'lsa 0. */
    fun gap(x: Float, y: Float) = hypot(max(0f, max(left - x, x - right)), max(0f, max(top - y, y - bottom)))
    /** Nuqta ichida bo'lsa chetgacha eng yaqin masofa. */
    fun depth(x: Float, y: Float) = min(min(x - left, right - x), min(y - top, bottom - y))
    /** Bosiladigan joy: ko'rsatkichga yaqin, lekin chetdan ichkarida. */
    fun anchor(x: Float, y: Float): Pair<Float, Float> {
        val mx = min(width * .3f, height * .5f); val my = height * .35f
        return x.coerceIn(left + mx, right - mx) to y.coerceIn(top + my, bottom - my)
    }
}

/** Yaqin nishonga tortilish: kichik tugma ham adashmay tanlanadi, chegarada esa tanlov miltillamaydi. */
object Magnet {
    fun pick(x: Float, y: Float, boxes: List<Box>, radius: Float, current: Any? = null): Box? {
        val inside = boxes.filter { it.gap(x, y) == 0f }.minByOrNull { it.width * it.height }
        val old = boxes.firstOrNull { it.key == current }
        if (old != null && old !== inside) {
            // Tanlangan nishon qo'yib yuborilishi uchun ko'rsatkich undan sezilarli uzoqlashishi kerak.
            val keep = min(radius * .5f, min(old.width, old.height) * .28f)
            if (old.gap(x, y) < keep && (inside == null || inside.width * inside.height > old.width * old.height * 3 || inside.depth(x, y) < keep)) return old
        }
        if (inside != null) {
            // Katta qator ichidagi kichik tugma yaqin bo'lsa, u afzal.
            val small = boxes.filter { it.width * it.height < inside.width * inside.height * .25f && it.gap(x, y) < radius * .35f }.minByOrNull { it.gap(x, y) }
            return small ?: inside
        }
        return boxes.map { it to it.gap(x, y) }.filter { it.second < radius }.minByOrNull { it.second }?.first
    }
}

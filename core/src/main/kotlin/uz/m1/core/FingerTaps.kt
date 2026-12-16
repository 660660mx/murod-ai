package uz.m1.core

/**
 * Pianinodagidek bosish: ko'rsatkich, o'rta va nomsiz barmoqlarning har biri o'zi turgan tugmani bosadi.
 * Barmoq bukila boshlagandayoq joyi eslab qolinadi va bukilish sekinlashishi bilan bosiladi: barmoq qaytishi kutilmaydi.
 */
class FingerTaps {
    /** [finger] — 1 ko'rsatkich, 2 o'rta, 3 nomsiz. [press] — 0..1. */
    data class Tip(val hand: Int, val finger: Int, val x: Float, val y: Float, val press: Float)

    private class Sample(val ms: Long, val x: Float, val y: Float)
    private class F { var base = -1f; var last = 0f; var speed = 0f; var top = 0f; var at = 0L; var lock: Sample? = null; var rest = 0L; val past = ArrayDeque<Sample>(); val fx = OneEuro(1.6f, .014f); val fy = OneEuro(1.6f, .014f) }
    private val fingers = HashMap<Int, Array<F>>(); private val times = HashMap<Int, Long>()
    val tips = ArrayList<Tip>()
    /** 0,5 — kuchli bukish kerak, 2 — yengil. */
    var sensitivity = 1f

    fun reset() { fingers.clear(); times.clear(); tips.clear() }

    fun update(hands: List<SpaceHand>, states: Map<Int, HandState>, view: View3, now: Long): List<Tip> {
        val ids = hands.map { it.id }.toSet(); fingers.keys.retainAll(ids); times.keys.retainAll(ids); tips.clear(); val out = ArrayList<Tip>()
        for (h in hands) {
            val st = states[h.id] ?: continue; val dt = ((now - (times[h.id] ?: (now - 16))) / 1000f).coerceIn(.004f, .1f); times[h.id] = now
            val set = fingers.getOrPut(h.id) { Array(4) { F() } }
            // Chimchilash alohida harakat: u paytda barmoq bosishi hisoblanmaydi.
            val idle = st.fist || st.pinching || st.pinchStrength > .72f
            var best: F? = null; var bestFinger = 0
            for (k in 1..3) {
                val f = set[k]; val c = h.curls[k]; val q = view.project(h.points[k * 4 + 4]) ?: continue
                val x = f.fx.filter(q.x, dt); val y = f.fy.filter(q.y, dt)
                if (f.base < 0) { f.base = c; f.last = c }
                f.speed = lerp(f.speed, (c - f.last) / dt, .6f); f.last = c
                f.past.addLast(Sample(now, x, y)); while (now - f.past.first().ms > 300) f.past.removeFirst()
                if (f.at == 0L) f.base = if (c < f.base) lerp(f.base, c, .5f) else lerp(f.base, c, minOf(1f, dt * 3))
                val need = .11f / sensitivity; val depth = c - f.base
                if (idle || c > .85f && f.at == 0L) { f.at = 0; f.lock = null; f.rest = now + 160; f.base = c }
                else if (f.at == 0L) { if (now > f.rest && f.speed > 1.1f * need / .11f && depth > need * .30f) { f.at = now; f.top = f.speed; f.lock = f.past.lastOrNull { now - it.ms >= 70 } ?: f.past.first() } }
                else {
                    f.top = maxOf(f.top, f.speed)
                    if (now - f.at > 260) { f.at = 0; f.lock = null; f.base = c; f.rest = now + 60 }
                    else if (depth > need && f.speed < f.top * .45f && (best == null || f.top > best!!.top)) { best = f; bestFinger = k }
                }
                val l = f.lock; tips += Tip(h.id, k, l?.x ?: x, l?.y ?: y, (depth / need).coerceIn(0f, 1f))
            }
            // Barmoqlar birga ergashib bukiladi: faqat eng tez bukilgani bosadi.
            best?.let { f ->
                val rival = (1..3).maxOf { if (set[it] === f) 0f else if (set[it].at != 0L) set[it].top else 0f }
                if (f.top >= rival) { val l = f.lock!!; out += Tip(h.id, bestFinger, l.x, l.y, 1f); for (k in 1..3) set[k].let { it.at = 0; it.lock = null; it.rest = now + if (it === f) 110 else 130; it.base = it.last } }
            }
        }
        return out
    }
}

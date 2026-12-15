package uz.m1.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Masofadan boshqarish: ko'rsatkich barmoq ekranda nimaga qarab turgan bo'lsa, o'sha nishon.
 * Bosish — barmoqni havoda qisqa bukib yozish (havoda bosish) yoki nishonda ushlab turish.
 * Barmoq bukilganda nishon siljib ketmasligi uchun bosish bukilish boshlanishidagi joyga tushadi.
 */
class AirPointer {
    /** [x], [y] — ekran pikseli; [progress] — ushlab turish bo'yicha 0..1; [dip] — barmoq hozir bukilmoqda. */
    data class Cursor(val hand: Int, val x: Float, val y: Float, val progress: Float, val dip: Float, val at: Vec3)
    data class Click(val hand: Int, val x: Float, val y: Float, val byDwell: Boolean, val at: Vec3)

    private class Sample(val ms: Long, val x: Float, val y: Float, val curl: Float, val at: Vec3)
    private class S(val born: Long) {
        val past = ArrayDeque<Sample>()
        var fx = OneEuro(1.3f, .012f); var fy = OneEuro(1.3f, .012f)
        var base = .1f; var dipAt = 0L; var lock: Sample? = null; var deepest = 0f; var last = -10_000L
        var dwellX = 0f; var dwellY = 0f; var dwellAt = 0L; var dwellDone = false; var lastMs = 0L
    }
    private val states = HashMap<Int, S>()
    var tapOn = true
    /** 0 — o'chiq. */
    var dwellMs = 0L
    /** 0,5 — katta harakat kerak, 2 — juda yengil. */
    var sensitivity = 1f
    val cursors = ArrayList<Cursor>()

    fun reset() = states.clear()

    /** [skip] — band qo'llar. [radius] — ushlab turishda ruxsat etilgan siljish, piksel. */
    fun update(hands: List<SpaceHand>, states3: Map<Int, HandState>, view: View3, now: Long, skip: Set<Int>, radius: Float = view.width * .035f): List<Click> {
        states.keys.retainAll(hands.map { it.id }.toSet())
        cursors.clear()
        val out = ArrayList<Click>()
        for (h in hands) {
            val s = states.getOrPut(h.id) { S(now) }
            val st = states3[h.id]
            if (st == null || h.id in skip || st.pinching || st.fist) { s.past.clear(); s.dipAt = 0; s.dwellAt = 0; s.fx.reset(); s.fy.reset(); continue }
            val curl = h.curls[1]
            val others = h.curls.drop(2).average().toFloat()
            // Ko'rsatayotgan qo'l: ko'rsatkich ochiq, qolganlari undan ko'proq bukilgan. Bukilish paytida shakl saqlanadi.
            val pointing = others > .30f && (s.dipAt != 0L || curl < .42f) && others > s.base + .12f
            if (!pointing) { s.past.clear(); s.dipAt = 0; s.dwellAt = 0; s.fx.reset(); s.fy.reset(); continue }
            val q = view.project(h.indexTip) ?: continue
            val dt = ((now - s.lastMs) / 1000f).coerceIn(.001f, .1f); s.lastMs = now
            val x = s.fx.filter(q.x, dt); val y = s.fy.filter(q.y, dt)
            val cur = Sample(now, x, y, curl, h.indexTip)
            s.past.addLast(cur); while (now - s.past.first().ms > 400) s.past.removeFirst()
            val low = s.past.minOf { it.curl }
            s.base = if (s.dipAt == 0L) lerp(s.base, min(curl, low + .05f), min(1f, dt * 5)) else s.base
            val need = .15f / sensitivity
            var dip = ((curl - s.base) / need).coerceIn(0f, 1f)
            if (tapOn && now - s.born > 350) {
                if (s.dipAt == 0L) {
                    if (dip > .35f && s.past.size > 3) {
                        s.dipAt = now; s.deepest = curl
                        // Bukilishdan taxminan 110 ms oldingi joy.
                        s.lock = s.past.lastOrNull { now - it.ms >= 110 } ?: s.past.first()
                    }
                } else {
                    s.deepest = max(s.deepest, curl)
                    val long = now - s.dipAt
                    val back = curl < s.base + (s.deepest - s.base) * .55f
                    if (s.deepest - s.base > need && back && long in 40..520) {
                        val l = s.lock!!
                        if (now - s.last > 220) { out += Click(h.id, l.x, l.y, false, l.at); s.last = now }
                        s.dipAt = 0; s.dwellAt = 0; s.lock = null
                    } else if (long > 520 || (dip < .15f && long > 60)) { s.dipAt = 0; s.lock = null; if (long > 520) s.base = curl }
                }
            } else dip = 0f
            // Ushlab turib bosish.
            var progress = 0f
            if (dwellMs > 0 && s.dipAt == 0L) {
                if (s.dwellAt == 0L || abs(x - s.dwellX) > radius || abs(y - s.dwellY) > radius) { s.dwellX = x; s.dwellY = y; s.dwellAt = now; s.dwellDone = false }
                else if (!s.dwellDone) {
                    progress = ((now - s.dwellAt - 250) / dwellMs.toFloat()).coerceIn(0f, 1f)
                    if (progress >= 1f) { s.dwellDone = true; out += Click(h.id, s.dwellX, s.dwellY, true, h.indexTip) }
                }
            }
            val shown = s.lock ?: cur
            cursors += Cursor(h.id, shown.x, shown.y, progress, dip, h.indexTip)
        }
        return out
    }
}

/** Keng fazoda ko'p oynani joylashtirish. */
enum class Layout(val title: String, val hint: String) {
    FOCUS("Asosiy", "Bittasi oldinda, qolganlari ortida"),
    ROW("Qator", "Yonma-yon, atrofingizda yarim doira"),
    WALL("Keng devor", "O‘nlab oyna bitta egik devorda"),
    MOSAIC("Mozaika", "Har xil o‘lchamli oynalar zich birikadi"),
    DESK("Ish stoli", "Katta oyna oldinda, kichiklari ikki yonda"),
}

object Layouts {
    class Place(val pose: Pose, val scale: Float)

    /** Silindr devordagi joy: [a] — yon burchak, [y] — balandlik. */
    private fun on(r: Float, a: Float, y: Float): Pose {
        val q = Quat.axis(Vec3(0f, 1f, 0f), -a)
        return Pose(q.rotate(Vec3(0f, 0f, -r)) + Vec3(0f, y, 0f), q)
    }

    /** [sizes] — oynalar eni va bo'yi (metr), birinchisi asosiy. Natija kamera boshidan qaralganda. */
    fun place(l: Layout, sizes: List<Pair<Float, Float>>, gap: Float = .018f): List<Place> {
        if (sizes.isEmpty()) return emptyList()
        return when (l) {
            Layout.FOCUS -> List(sizes.size) { i ->
                if (i == 0) Place(Pose(Vec3(0f, -.02f, -.55f)), 1f)
                else { val s = if (i % 2 == 1) 1f else -1f; val row = (i - 1) / 2; Place(Pose(Vec3(s * .10f, .10f + .05f * row, -.74f - .10f * row), Quat.axis(Vec3(0f, 1f, 0f), -s * .38f)), 1f) }
            }
            Layout.ROW -> {
                val r = max(.60f, sizes.sumOf { (it.first + gap).toDouble() }.toFloat() / 4.2f)
                val order = center(sizes.indices.toList())
                val total = sizes.sumOf { (it.first + gap).toDouble() }.toFloat()
                val out = arrayOfNulls<Place>(sizes.size)
                var x = 0f; val mid = centerOf(order, sizes, gap)
                for (i in order) { val w = sizes[i].first + gap; out[i] = Place(on(r, (x + w / 2 - mid) / r, 0f), 1f); x += w }
                check(total >= 0); out.map { it!! }
            }
            Layout.WALL -> shelves(sizes, gap, if (sizes.size <= 3) 1 else if (sizes.size <= 8) 2 else if (sizes.size <= 18) 3 else 4)
            Layout.MOSAIC -> mosaic(sizes, gap)
            Layout.DESK -> {
                val r = .62f; val half = (sizes[0].first * 1.35f / 2 + gap) / r
                List(sizes.size) { i ->
                    if (i == 0) return@List Place(on(r, 0f, 0f), 1.35f)
                    val k = i - 1; val side = if (k % 2 == 0) 1f else -1f; val n = k / 2
                    val row = n % 2; val col = n / 2
                    Place(on(r, side * (half + (.13f + col * .20f + .02f) / r), if (row == 0) .10f else -.11f), .60f)
                }
            }
        }
    }

    /** Asosiy oyna o'rtada: 4 2 0 1 3. */
    private fun center(ids: List<Int>) = ids.filter { it % 2 == 0 }.reversed() + ids.filter { it % 2 == 1 }
    private fun centerOf(order: List<Int>, s: List<Pair<Float, Float>>, gap: Float): Float {
        var x = 0f
        for (i in order) { if (i == 0) return x + (s[i].first + gap) / 2; x += s[i].first + gap }
        return x / 2
    }

    private fun shelves(s: List<Pair<Float, Float>>, gap: Float, rows: Int): List<Place> {
        val k = when (rows) { 1 -> 1f; 2 -> .78f; 3 -> .62f; else -> .52f }
        val lines = List(rows) { ArrayList<Int>() }; val width = FloatArray(rows)
        val mid = rows / 2
        lines[mid] += 0; width[mid] += s[0].first * k + gap
        for (i in 1 until s.size) { val r = width.indices.minByOrNull { width[it] + abs(it - mid) * .01f }!!; lines[r] += i; width[r] += s[i].first * k + gap }
        val heights = lines.map { l -> (l.maxOfOrNull { s[it].second } ?: 0f) * k }
        val total = heights.sum() + gap * (rows - 1)
        val r = max(.62f, (width.max()) / 4.4f)
        val out = arrayOfNulls<Place>(s.size); var top = total / 2
        for ((n, l) in lines.withIndex()) {
            val o = center(l.indices.toList()).map { l[it] }
            var x = -width[n] / 2
            for (i in o) { val w = s[i].first * k + gap; out[i] = Place(on(r, (x + w / 2) / r, top - heights[n] / 2), k); x += w }
            top -= heights[n] + gap
        }
        return out.map { it!! }
    }

    /** Ustunlarga zich terish: har oyna eng past ustunga tushadi, balandligi o'z nisbatida qoladi. */
    private fun mosaic(s: List<Pair<Float, Float>>, gap: Float): List<Place> {
        val k = if (s.size <= 4) .85f else if (s.size <= 10) .68f else .54f
        val cols = max(1, if (s.size <= 3) s.size else Math.ceil(Math.sqrt(s.size * 1.9)).toInt())
        val colW = s.map { it.first }.average().toFloat() * k
        val h = FloatArray(cols); val at = Array(s.size) { Triple(0, 0f, 1f) }
        val order = center((0 until cols).toList())
        for (i in s.indices) {
            val c = if (i == 0) 0 else (0 until cols).minByOrNull { h[it] + it * .001f }!!
            val sc = colW / s[i].first; val hh = s[i].second * sc
            at[i] = Triple(c, h[c] + hh / 2, sc); h[c] += hh + gap
        }
        val r = max(.62f, cols * (colW + gap) / 4.2f)
        return s.indices.map { i ->
            val (c, y, sc) = at[i]; val slot = order.indexOf(c)
            Place(on(r, (slot - (cols - 1) / 2f) * (colW + gap) / r, (h[c] - gap) / 2 - y), sc)
        }
    }
}

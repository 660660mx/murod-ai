package uz.m1.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Har qo'lning barqaror ko'rsatkichi. U barmoq uchidan emas, kaftga nisbatan o'rganilgan nuqtadan olinadi:
 * barmoq bukilganda yoki chimchilaganda joyidan qo'zg'almaydi.
 *
 * Bosish uch xil: chimchilash (bosib qo'yib yuborish), barmoqni havoda bukib yozish, nishonda ushlab turish.
 * Chimchilab siljitilsa — surish; kichik qaltirash surish hisoblanmaydi.
 */
class AirPointer {
    /** [x], [y] — ekran pikseli; [progress] — ushlab turish 0..1; [dip] — bosish 0..1; [down] — chimchilangan. */
    data class Cursor(
        val hand: Int, val x: Float, val y: Float, val progress: Float, val dip: Float, val at: Vec3,
        val down: Boolean = false, val dragging: Boolean = false, val heldMs: Long = 0,
    )
    data class Click(val hand: Int, val x: Float, val y: Float, val byDwell: Boolean, val at: Vec3)
    /** Chimchilash boshlandi. */
    data class Press(val hand: Int, val x: Float, val y: Float)
    /** Chimchilash tugadi; [tap] — siljitilmagan, ya'ni bosish. */
    data class Release(val hand: Int, val x: Float, val y: Float, val tap: Boolean, val ms: Long)

    private class Sample(val ms: Long, val x: Float, val y: Float, val curl: Float, val at: Vec3)
    private class S(val born: Long) {
        val past = ArrayDeque<Sample>()
        val fx = OneEuro(1.5f, .014f); val fy = OneEuro(1.5f, .014f)
        var local: Vec3? = null; var lastMs = 0L; var strength = 0f
        var closingAt = 0L; var hold: Sample? = null; var openMs = 0L
        var down = false; var downAt = 0L; var drag = false; var gx = 0f; var gy = 0f
        var ox = 0f; var oy = 0f
        var base = .1f; var dipAt = 0L; var lock: Sample? = null; var deepest = 0f; var last = -10_000L
        var dwellX = 0f; var dwellY = 0f; var dwellAt = 0L; var dwellDone = false
    }
    private val states = HashMap<Int, S>()
    var tapOn = true
    /** 0 — o'chiq. */
    var dwellMs = 0L
    /** 0,5 — katta harakat kerak, 2 — juda yengil. */
    var sensitivity = 1f
    val cursors = ArrayList<Cursor>()
    val presses = ArrayList<Press>()
    val releases = ArrayList<Release>()

    fun reset() { states.clear(); cursors.clear(); presses.clear(); releases.clear() }

    /** [skip] — band qo'llar bosmaydi, lekin ko'rsatkichi saqlanadi. [radius] — ushlab turishda ruxsat etilgan siljish, piksel. */
    fun update(hands: List<SpaceHand>, states3: Map<Int, HandState>, view: View3, now: Long, skip: Set<Int>, radius: Float = view.width * .035f): List<Click> {
        states.keys.retainAll(hands.map { it.id }.toSet())
        cursors.clear(); presses.clear(); releases.clear()
        val out = ArrayList<Click>()
        val slop = view.focal * .0125f
        for (h in hands) {
            val s = states.getOrPut(h.id) { S(now) }
            val st = states3[h.id] ?: continue
            val dt = if (s.lastMs == 0L) .016f else ((now - s.lastMs) / 1000f).coerceIn(.001f, .1f); s.lastMs = now
            val curl = h.curls[1]; val others = h.curls.drop(2).average().toFloat()
            val rise = (st.pinchStrength - s.strength) / dt; s.strength = lerp(s.strength, st.pinchStrength, .5f)

            // Yopilish boshlandimi: chimchilash yoki barmoq bukilishi.
            val closing = st.pinching || s.dipAt != 0L || st.pinchStrength > .80f || st.pinchStrength > .40f && rise > 2.2f || s.closingAt != 0L && st.pinchStrength > .45f
            val tip = h.palm.inverse().apply(h.indexTip)
            val meet = MEET.getValue(h.side) * (h.palmSize / RestHand.PALM_LENGTH)
            val want = lerp(meet, tip, smoothstep(.10f, .34f, others - curl))
            val old = s.local
            s.local = if (old == null) want else if (closing) old else lerp(old, want, 1 - kotlin.math.exp(-dt / .085f))
            val aim = h.palm.apply(s.local!!)
            val q = view.project(aim) ?: continue
            val x = s.fx.filter(q.x, dt); val y = s.fy.filter(q.y, dt)
            val cur = Sample(now, x, y, curl, aim)
            if (s.closingAt == 0L) { if (closing) { s.closingAt = now; s.hold = s.past.lastOrNull { now - it.ms >= 60 } ?: cur } }
            else if (!closing && !s.down) { s.closingAt = 0; s.ox = (s.hold?.x ?: x) - x; s.oy = (s.hold?.y ?: y) - y; s.hold = null }
            s.past.addLast(cur); while (now - s.past.first().ms > 400) s.past.removeFirst()

            // Chimchilash.
            var px: Float; var py: Float
            if (st.pinching && !s.down) {
                val at = s.hold ?: cur
                s.down = true; s.downAt = now; s.drag = false; s.hold = at; s.gx = x; s.gy = y; s.dipAt = 0; s.lock = null
                if (h.id !in skip) presses += Press(h.id, at.x, at.y)
            }
            if (s.down) {
                val at = s.hold!!; val dx = x - s.gx; val dy = y - s.gy; val d = kotlin.math.hypot(dx, dy)
                // Tez bosishda qo'l biroz qimirlaydi: boshida ko'proq, keyin kamroq siljish kechiriladi.
                val free = slop * lerp(2.7f, 1.2f, ((now - s.downAt) / 380f).coerceAtMost(1f))
                if (!s.drag && d > free) { s.drag = true; s.gx += dx / d * free; s.gy += dy / d * free }
                px = at.x + if (s.drag) x - s.gx else 0f; py = at.y + if (s.drag) y - s.gy else 0f
                if (!st.pinching) {
                    s.down = false; releases += Release(h.id, px, py, !s.drag, now - s.downAt)
                    s.ox = px - x; s.oy = py - y; s.hold = null; s.closingAt = 0; s.last = now
                }
                cursors += Cursor(h.id, px, py, 0f, 1f, aim, st.pinching, s.drag, now - s.downAt)
                s.dwellAt = 0
                continue
            }
            // Qo'yib yuborilganda ko'rsatkich sakramay, o'z joyiga qaytadi.
            val fade = kotlin.math.exp(-dt / .10f); s.ox *= fade; s.oy *= fade
            px = x + s.ox; py = y + s.oy
            s.hold?.let { k ->
                // Yarim yopilgan qo'l uzoqqa siljisa, ushlab turilmaydi.
                if (kotlin.math.hypot(x - k.x, y - k.y) > slop * 3 || now - s.closingAt > 600) { s.ox = k.x - x; s.oy = k.y - y; s.hold = null } else { px = k.x; py = k.y }
            }

            // Ko'rsatayotgan qo'l: ko'rsatkich ochiq, qolganlari undan ko'proq bukilgan. Bukilish paytida shakl saqlanadi.
            val pointing = h.id !in skip && !st.fist && others > .30f && (s.dipAt != 0L || curl < .42f) && others > s.base + .12f
            if (!pointing) { s.dipAt = 0; s.lock = null; s.dwellAt = 0; if (!st.fist) cursors += Cursor(h.id, px, py, 0f, st.pinchStrength * .8f, aim); continue }
            val low = s.past.minOf { it.curl }
            s.base = if (s.dipAt == 0L) lerp(s.base, min(curl, low + .05f), min(1f, dt * 5)) else s.base
            val need = .15f / sensitivity
            var dip = ((curl - s.base) / need).coerceIn(0f, 1f)
            if (tapOn && now - s.born > 300) {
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
                        if (now - s.last > 170) { out += Click(h.id, l.x, l.y, false, l.at); s.last = now }
                        s.dipAt = 0; s.dwellAt = 0; s.ox = l.x - x; s.oy = l.y - y; s.lock = null
                    } else if (long > 520 || (dip < .15f && long > 60)) { s.dipAt = 0; s.lock = null; if (long > 520) s.base = curl }
                }
            } else dip = 0f
            // Ushlab turib bosish.
            var progress = 0f
            if (dwellMs > 0 && s.dipAt == 0L) {
                if (s.dwellAt == 0L || abs(px - s.dwellX) > radius || abs(py - s.dwellY) > radius) { s.dwellX = px; s.dwellY = py; s.dwellAt = now; s.dwellDone = false }
                else if (!s.dwellDone) {
                    progress = ((now - s.dwellAt - 250) / dwellMs.toFloat()).coerceIn(0f, 1f)
                    if (progress >= 1f) { s.dwellDone = true; out += Click(h.id, s.dwellX, s.dwellY, true, aim) }
                }
            }
            s.lock?.let { px = it.x; py = it.y }
            cursors += Cursor(h.id, px, py, progress, dip, aim)
        }
        return out
    }

    private companion object {
        /** Bosh va ko'rsatkich barmoq uchrashadigan joy, kaftga nisbatan. */
        val MEET = Side.entries.associateWith { side -> HandPoser.points(side, pinch = 1f).let { p -> HandSkeleton.palmPose(p, side).inverse().apply((p[4] + p[8]) * .5f) } }
    }
}

/**
 * Qaysi AI nusxasi ishlaydi. Bitta qo'lda tez nusxa yetadi; ikki qo'l bir marta ko'rinsa, tez nusxaga qaytilmaydi
 * (u bitta qo'lni ko'radi va ikkinchisi yo'qolib, ikkalasi "yopishib" qolardi). Qo'llar yaqin kelganda
 * har kadrda kaft qidiradigan nusxa ishlaydi: kuzatuv hududlari bitta qo'lga qo'shilib ketmaydi.
 */
class ModelChoice {
    enum class Kind { SOLO, PAIR, CLOSE }
    private var pairAt = -100_000L; private var closeAt = -100_000L; private var probeAt = -100_000L; private var count = 0; private var gap = 9f
    /** O'yin yoki klaviatura ikki qo'lni kutmoqda. */
    var expectTwo = false

    /** [hands] — so'nggi natija; masofa kaft uzunligida. */
    fun seen(hands: List<TrackedHand>, aspect: Float, now: Long) {
        if (hands.size >= 2) {
            val (a, b) = hands.take(2)
            gap = (HandMath.palmCenter(a.points, aspect) - HandMath.palmCenter(b.points, aspect)).let { Vec3(it.x, it.y, 0f).length() } / maxOf(HandMath.palmSize(a.points, aspect), HandMath.palmSize(b.points, aspect))
            pairAt = now; if (gap < NEAR) closeAt = now
        }
        count = hands.size
    }

    fun next(now: Long): Kind {
        val pair = now - pairAt < 2500; val close = now - closeAt < 900
        return when {
            count == 0 -> Kind.PAIR
            close -> Kind.CLOSE
            pair || expectTwo || count >= 2 -> Kind.PAIR
            now - probeAt >= 150 -> { probeAt = now; Kind.PAIR }
            else -> Kind.SOLO
        }
    }
    fun reset() { pairAt = -100_000; closeAt = -100_000; probeAt = -100_000; count = 0 }
    companion object { const val NEAR = 2.3f }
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
                val out = arrayOfNulls<Place>(sizes.size)
                var x = 0f; val mid = centerOf(order, sizes, gap)
                for (i in order) { val w = sizes[i].first + gap; out[i] = Place(on(r, (x + w / 2 - mid) / r, 0f), 1f); x += w }
                out.map { it!! }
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

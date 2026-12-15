package uz.m1.core

import kotlin.math.abs

data class TrackedHand(
    val id: Int,
    val side: Side,
    val score: Float,
    val points: List<Vec3>,
    val world: List<Vec3>,
    /** Bosh barmoqdan jimjiloqqacha, 0 — yozilgan, 1 — bukilgan. */
    val curls: List<Float>,
    val directionDeg: Float,
    /** Tezlik: soniyasiga necha kaft uzunligi. */
    val speed: Float,
) {
    val extendedFingers get() = curls.count { it < 0.35f }
}

data class Zone(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f)

/**
 * Detektor natijalarini barqaror qo'llarga aylantiradi.
 *
 * Qat'iy qoidalar (talablar, 4-bo'lim):
 *  - chiqishdagi qo'llar soni hech qachon detektor bergan sondan oshmaydi;
 *  - bitta qo'lning ikki marta topilgani bittaga birlashtiriladi;
 *  - qo'l ko'rinmagan kadrda u darhol yo'qoladi, faqat identifikatori qisqa vaqt eslab turiladi.
 */
class HandTracker(
    var maxHands: Int = 2,
    /** Kamera chap/o'ngni teskari bersa, kalibrovkada yoqiladi. */
    var swapSides: Boolean = false,
    /** Qo'l aniqlanadigan hudud, kadrga nisbatan 0..1. */
    var zone: Zone = Zone(),
    private val minScore: Float = 0.5f,
    private val memoryMs: Long = 700,
) {
    private class Track(val id: Int, var vote: Float) {
        var side = if (vote >= 0) Side.RIGHT else Side.LEFT
        var center = Vec3(0f, 0f, 0f)
        var velocity = Vec3(0f, 0f, 0f)
        var size = 0.1f
        var lastSeen = 0L
        var visible = false
        val filters = Array(Lm.COUNT * 3) { OneEuro(minCutoff = 2.2f, beta = 45f) }
        val worldFilters = Array(Lm.COUNT * 3) { OneEuro(minCutoff = 2.0f, beta = 90f) }
    }

    private val tracks = mutableListOf<Track>()
    private var nextId = 1

    var lostCount = 0; private set
    var recoveredCount = 0; private set
    var duplicatesRemoved = 0; private set

    fun reset() {
        tracks.clear()
        lostCount = 0; recoveredCount = 0; duplicatesRemoved = 0
    }

    fun update(raw: List<RawHand>, timeMs: Long, aspect: Float): List<TrackedHand> {
        tracks.removeAll { timeMs - it.lastSeen > memoryMs }
        val hands = dedupe(raw.filter(::valid), aspect).take(maxHands)
        val centers = hands.map { HandMath.palmCenter(it.points, aspect) }
        val match = assign(hands, centers, timeMs, aspect)

        val used = match.filterNotNull().toSet()
        for (t in tracks) if (t.visible && t !in used) {
            t.visible = false
            t.velocity = Vec3(0f, 0f, 0f)
            lostCount++
        }

        val live = hands.mapIndexed { i, hand ->
            val strength = signed(hand)
            val track = match[i]
            if (track == null) {
                val t = Track(nextId++, if (strength >= 0) 0.6f else -0.6f)
                tracks += t
                t to smooth(t, hand, centers[i], timeMs, aspect, fresh = true)
            } else {
                val returning = !track.visible
                if (returning) recoveredCount++
                track.vote += 0.15f * (strength - track.vote)
                if (track.vote > 0.35f) track.side = Side.RIGHT
                if (track.vote < -0.35f) track.side = Side.LEFT
                track to smooth(track, hand, centers[i], timeMs, aspect, fresh = returning)
            }
        }
        val sides = resolveSides(live.map { it.first })
        return live.mapIndexed { i, (_, h) -> h.copy(side = sides[i]) }.sortedBy { it.id }
    }

    private fun valid(h: RawHand) = h.score >= minScore && h.points.size == Lm.COUNT &&
        h.points.all { it.isFinite } && (h.world.isEmpty() || h.world.size == Lm.COUNT) && h.world.all { it.isFinite } &&
        zone.let { z -> HandMath.palmCenter(h.points, 1f).let { it.x in z.left..z.right && it.y in z.top..z.bottom } }

    private fun signed(h: RawHand): Float =
        if ((h.side == Side.RIGHT) != swapSides) h.score else -h.score

    private fun dedupe(raw: List<RawHand>, aspect: Float): List<RawHand> {
        val kept = mutableListOf<RawHand>()
        for (h in raw.sortedByDescending { it.score }) {
            val copy = kept.any { k ->
                var sum = 0f
                for (i in 0 until Lm.COUNT) sum += HandMath.dist2(h.points[i], k.points[i], aspect)
                val size = maxOf(HandMath.palmSize(h.points, aspect), HandMath.palmSize(k.points, aspect))
                sum / Lm.COUNT < 0.4f * size
            }
            if (copy) duplicatesRemoved++ else kept += h
        }
        return kept
    }

    /** Umumiy masofasi eng kichik juftlik; qo'llar kesishganda almashib ketmasligi uchun tezlik ham hisobda. */
    private fun assign(hands: List<RawHand>, centers: List<Vec3>, timeMs: Long, aspect: Float): List<Track?> {
        val newCost = 4f
        var best: List<Track?> = hands.map { null }
        var bestCost = Float.MAX_VALUE

        fun cost(i: Int, t: Track): Float {
            val dt = ((timeMs - t.lastSeen) / 1000f).coerceIn(0f, 0.1f)
            val gap = centers[i] - (t.center + t.velocity * dt)
            val d = Vec3(gap.x, gap.y, 0f).length() / maxOf(t.size, HandMath.palmSize(hands[i].points, aspect))
            val sameSide = (signed(hands[i]) >= 0) == (t.side == Side.RIGHT)
            return d + if (sameSide) 0f else 0.5f
        }

        fun search(i: Int, chosen: List<Track?>, total: Float) {
            if (total >= bestCost) return
            if (i == hands.size) { best = chosen; bestCost = total; return }
            for (t in tracks) if (t !in chosen) {
                val c = cost(i, t)
                if (c < newCost) search(i + 1, chosen + t, total + c)
            }
            search(i + 1, chosen + null, total + newCost)
        }
        search(0, emptyList(), 0f)
        return best
    }

    private fun smooth(
        t: Track, h: RawHand, center: Vec3, timeMs: Long, aspect: Float, fresh: Boolean,
    ): TrackedHand {
        val dt = (timeMs - t.lastSeen) / 1000f
        if (fresh) {
            t.filters.forEach { it.reset() }
            t.worldFilters.forEach { it.reset() }
            t.velocity = Vec3(0f, 0f, 0f)
        } else if (dt > 0f) {
            t.velocity += ((center - t.center) * (1f / dt) - t.velocity) * 0.5f
        }
        t.center = center
        t.size = HandMath.palmSize(h.points, aspect)
        t.lastSeen = timeMs
        t.visible = true
        val pts = h.points.mapIndexed { i, p ->
            Vec3(
                t.filters[i * 3].filter(p.x, dt),
                t.filters[i * 3 + 1].filter(p.y, dt),
                t.filters[i * 3 + 2].filter(p.z, dt),
            )
        }
        val world = h.world.mapIndexed { i, p ->
            Vec3(
                t.worldFilters[i * 3].filter(p.x, dt),
                t.worldFilters[i * 3 + 1].filter(p.y, dt),
                t.worldFilters[i * 3 + 2].filter(p.z, dt),
            )
        }
        // Metrdagi nuqtalar bo'lsa bukilish aniqroq chiqadi: kamera burchagi ta'sir qilmaydi.
        val shape = if (world.size == Lm.COUNT) world else pts.map { Vec3(it.x * aspect, it.y, it.z * aspect) }
        return TrackedHand(
            id = t.id, side = t.side, score = h.score, points = pts, world = world,
            curls = List(5) { HandMath.curl(shape, it) },
            directionDeg = HandMath.directionDeg(pts, aspect),
            speed = Vec3(t.velocity.x, t.velocity.y, 0f).length() / t.size,
        )
    }

    /** Bir odamda ikkita chap qo'l bo'lmaydi: ziddiyatda ishonchi kuchli qo'l o'z tomonini saqlaydi. */
    private fun resolveSides(live: List<Track>): List<Side> {
        val sides = live.map { it.side }.toMutableList()
        if (live.size == 2 && sides[0] == sides[1]) {
            val older = if (live[0].id < live[1].id) 0 else 1
            val younger = 1 - older
            val keep = if (abs(live[younger].vote) > abs(live[older].vote) + 0.3f) younger else older
            sides[1 - keep] = if (sides[keep] == Side.LEFT) Side.RIGHT else Side.LEFT
        }
        return sides
    }
}

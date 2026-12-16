package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** Ikki qo'l birga: yopishib qolmasligi, almashmasligi va bosish barqarorligi. */
class TwoHandTest {
    private val A = .75f; private val F = .95f; private val V = View3(1080f, 2100f, .87f)
    private val rnd = Random(7)

    /** Old kamera oldidagi qo'l: [x], [y] metr, [d] kameragacha. Kamera x o'qi ko'zgulanmagan. */
    private fun cam(side: Side, x: Float, y: Float, d: Float, curl: List<Float> = List(5) { .06f }): List<Vec3> {
        val p = HandPoser.points(side, curl); val c = HandSkeleton.palmPose(p, side).pos
        return p.map { val q = it - c; Vec3(-q.x - x, -q.y - y, q.z + d) }
    }
    private fun raw(c: List<Vec3>, side: Side, noise: Float = .0012f): RawHand {
        fun n() = (rnd.nextFloat() - .5f) * 2 * noise
        val m = c.fold(ZERO) { a, b -> a + b } * (1f / 21)
        return RawHand(c.map { Vec3(it.x / it.z * F / A + .5f + n(), it.y / it.z * F + .5f + n(), 0f) }, c.map { it - m }, side, .95f)
    }
    private fun chain(size: Float = 1f) = Triple(HandTracker(), HandSpace().apply { depth.mode = DistanceMode.MID; this.size = size }, HandPredictor())

    @Test fun `qollar orasidagi masofa haqiqiy nisbatda qoladi`() {
        for (d in listOf(.40f, .50f, .60f)) for (gap in listOf(.12f, .16f, .20f)) {
            val (tr, sp, _) = chain(); sp.depth.mode = DistanceMode.CUSTOM; sp.depth.custom = d
            val h = tr.update(listOf(raw(cam(Side.LEFT, -gap / 2, 0f, d), Side.LEFT, 0f), raw(cam(Side.RIGHT, gap / 2, 0f, d), Side.RIGHT, 0f)), 0, A)
            val s = sp.place(h, A, F, true, V, false, 0)
            val real = gap / (HandPoser.points()[9] - HandPoser.points()[0]).length()
            val shown = abs(s[0].palm.pos.x - s[1].palm.pos.x) / ((s[0].palmSize + s[1].palmSize) / 2)
            assertEquals("$d m, oraliq $gap", real, shown, real * .12f)
        }
    }

    @Test fun `telefonga qarab yurgan qol ekranda chetga qochmaydi`() {
        val (_, sp, _) = chain(); val tr = HandTracker()
        fun x(d: Float, t: Long): Float { val h = tr.update(listOf(raw(cam(Side.RIGHT, .07f, 0f, d), Side.RIGHT, 0f)), t, A); return V.project(sp.place(h, A, F, true, V, false, t)[0].palm.pos)!!.x }
        var t = 0L; var a = 0f; repeat(40) { a = x(.40f, t); t += 33 }; var b = 0f; repeat(40) { b = x(.32f, t); t += 33 }
        // Kamera tasvirida bu 25% siljish bo'lardi.
        assertTrue("${a - 540} -> ${b - 540}", abs(b - a) < .10f * (a - 540))
    }

    /** Qo'llar yaqinlashadi, bir necha kadr bittasi yo'qoladi (modelda shunday bo'ladi), keyin ajraladi. */
    @Test fun `bir qol tosilsa ikkalasi ham joyida va raqami saqlanadi`() {
        val (tr, sp, pr) = chain(); val st = GestureEngine()
        var two = 0; var n = 0; var first: Set<Int>? = null; var minGap = 9f; val sides = HashMap<Int, Side>()
        for (k in 0..240) {
            val ms = k * 16L
            if (k % 2 == 0) {
                val g = .05f + .09f * abs(Math.cos(k * .02)).toFloat()
                val l = raw(cam(Side.LEFT, -g, 0f, .42f), Side.LEFT); val r = raw(cam(Side.RIGHT, g, .01f, .42f), Side.RIGHT)
                // Yaqin paytda har to'rt kadrdan birida bitta qo'l tushib qoladi.
                val seen = if (g < .085f && k % 8 == 0) listOf(if (k % 16 == 0) l else r) else listOf(r, l).shuffled(rnd)
                pr.push(sp.place(tr.update(seen, ms, A), A, F, true, V, false, ms))
            }
            val h = pr.at(ms + 40); st.update(h, ms, Pose.IDENTITY)
            if (k > 10) { n++; if (h.size == 2) { two++; minGap = minOf(minGap, abs(h[0].palm.pos.x - h[1].palm.pos.x) / h[0].palmSize); if (first == null) first = h.map { it.id }.toSet(); assertEquals(first, h.map { it.id }.toSet()); h.forEach { sides.putIfAbsent(it.id, it.side); assertEquals(sides[it.id], it.side) } } }
        }
        assertEquals("ikkala qo'l har kadrda", n, two); assertTrue("eng yaqin $minGap", minGap > .6f)
    }

    @Test fun `kadrdan chiqqan qol darhol yoqoladi, tosilgani qisqa ushlanadi`() {
        val (tr, sp, pr) = chain()
        pr.push(sp.place(tr.update(listOf(raw(cam(Side.RIGHT, .14f, 0f, .40f), Side.RIGHT)), 0, A), A, F, true, V, false, 0)); pr.at(10)
        pr.push(emptyList()); assertTrue(pr.at(20).isEmpty())
        pr.push(sp.place(tr.update(listOf(raw(cam(Side.RIGHT, .02f, 0f, .40f), Side.RIGHT)), 1000, A), A, F, true, V, false, 1000)); pr.at(1010)
        pr.push(emptyList()); assertEquals(1, pr.at(1040).size); assertTrue(pr.at(1260).isEmpty())
    }

    @Test fun `ikki qol korinsa tez nusxaga otilmaydi`() {
        val c = ModelChoice(); val tr = HandTracker()
        fun see(g: Float?, t: Long) = c.seen(tr.update(if (g == null) listOf(raw(cam(Side.RIGHT, .06f, 0f, .42f), Side.RIGHT)) else listOf(raw(cam(Side.LEFT, -g, 0f, .42f), Side.LEFT), raw(cam(Side.RIGHT, g, 0f, .42f), Side.RIGHT)), t, A), A, t)
        assertEquals(ModelChoice.Kind.PAIR, c.next(0))
        see(.12f, 10); assertEquals(ModelChoice.Kind.PAIR, c.next(20))
        see(.06f, 40); assertEquals(ModelChoice.Kind.CLOSE, c.next(50))
        see(null, 80); assertEquals("bitta kadr tushsa ham", ModelChoice.Kind.CLOSE, c.next(90))
        see(null, 1500); assertEquals(ModelChoice.Kind.PAIR, c.next(1600))
        see(null, 3000); c.next(3100); assertEquals(ModelChoice.Kind.SOLO, c.next(3133))
        c.expectTwo = true; assertEquals(ModelChoice.Kind.PAIR, c.next(3166))
    }

    // ---------- Bosish aniqligi ----------

    /** Kamera shovqini va qo'l qaltirashi bilan to'liq zanjir: nishonga chimchilab bosish. */
    @Test fun `chimchilaganda korsatkich nishondan siljimaydi`() {
        val off = ArrayList<Float>(); var taps = 0
        repeat(12) { n ->
            val (tr, sp, pr) = chain(.8f); val ge = GestureEngine(); val air = AirPointer(); var before = 0f to 0f
            for (k in 0..130) {
                val ms = k * 16L
                if (k % 2 == 0) {
                    val t = ms / 1000f; val p = if (ms in 1100..1330) Math.sin((ms - 1100) / 230.0 * Math.PI).toFloat().let { minOf(1f, it * 1.6f) } else 0f
                    val shake = .0025f * Math.sin(t * 9.0 + n).toFloat()
                    val side = if (n % 2 == 0) Side.RIGHT else Side.LEFT
                    val rest = HandPoser.points(side); val c0 = HandSkeleton.palmPose(rest, side).pos
                    val q = HandPoser.points(side, pinch = p).map { val v = it - c0; Vec3(-v.x - .02f * (n % 5 - 2) - shake, -v.y + shake + .005f * p, v.z + .42f) }
                    pr.push(sp.place(tr.update(listOf(raw(q, side)), ms, A), A, F, true, V, false, ms))
                }
                val h = pr.at(ms + 45); val (st, _) = ge.update(h, ms, Pose.IDENTITY)
                air.update(h, st, V, ms, emptySet())
                if (ms in 1000..1090) air.cursors.firstOrNull()?.let { before = it.x to it.y }
                air.releases.forEach { r -> if (r.tap) taps++; off += hypot(r.x - before.first, r.y - before.second) }
            }
        }
        assertEquals("har chimchilash bitta bosish", 12, taps)
        // Klaviatura tugmasi ~105 px; xato yarmidan ham kichik.
        assertTrue("siljish o'rtacha ${off.average()}, eng ko'p ${off.max()}", off.average() < 22 && off.max() < 45)
    }

    @Test fun `chimchilab surish - surish, bosish emas`() {
        val air = AirPointer(); val side = Side.RIGHT; var drag = false; var tap = false; var last = 0f; var first = 0f
        for (k in 0..80) {
            val x = if (k in 30..60) (k - 30) * .002f else if (k > 60) .06f else 0f; val on = k in 20..70
            val p = HandPoser.points(side, pinch = if (on) 1f else 0f).map { it + Vec3(x, 0f, -.4f) }
            val h = SpaceHand(1, side, p, HandSkeleton.palmPose(p, side), List(5) { HandMath.curl(p, it) }, .95f, .4f, DepthSource.ESTIMATED, Mat4.identity(), k * 16L, 0)
            air.update(listOf(h), mapOf(1 to HandState(on, if (on) 1f else 0f, false, false, false, null, true)), V, k * 16L, emptySet())
            air.cursors.forEach { drag = drag || it.dragging; last = it.x; if (k == 19) first = it.x }; air.releases.forEach { tap = it.tap }
        }
        assertTrue(drag); assertFalse(tap); assertTrue(last > first + V.focal * .04f / .4f)
    }
}

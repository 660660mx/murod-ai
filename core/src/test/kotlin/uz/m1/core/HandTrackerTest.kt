package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

private const val ASPECT = 0.75f

/** Sun'iy ochiq qo'l; bukilish [bend] gradusda. */
private fun hand(
    cx: Float, cy: Float, side: Side = Side.RIGHT, score: Float = 0.95f,
    size: Float = 0.12f, bend: Double = 0.0, noise: Float = 0f, rnd: Random = Random(1),
): RawHand {
    val dir = if (side == Side.RIGHT) 1f else -1f
    val p = MutableList(Lm.COUNT) { Vec3(0f, 0f, 0f) }
    p[0] = Vec3(0f, 0.6f, 0f)
    for (f in 0..4) {
        val x = (f - 2) * 0.25f * dir
        val s = f * 4 + 1
        val rad = Math.toRadians(bend)
        val step = 0.3f
        p[s] = Vec3(x, -0.4f, 0f)
        p[s + 1] = Vec3(x, -0.4f - step, 0f)
        // Bosh barmoqda bukiladigan bo'g'im bitta keyin turadi.
        if (f == 0) p[s + 2] = p[s + 1] + Vec3(0f, -step, 0f)
        for (k in (if (f == 0) 3 else 2)..3) p[s + k] = p[s + k - 1] +
            Vec3(0f, (-step * Math.cos(rad)).toFloat(), (-step * Math.sin(rad)).toFloat())
    }
    fun n() = if (noise == 0f) 0f else (rnd.nextFloat() - 0.5f) * 2 * noise
    return RawHand(
        p.map { Vec3(cx + it.x * size / ASPECT + n(), cy + it.y * size + n(), it.z * size) },
        p.map { it * 0.09f }, side, score,
    )
}

class HandTrackerTest {
    private val t = HandTracker()
    private fun step(ms: Long, vararg h: RawHand) = t.update(h.toList(), ms, ASPECT)

    @Test fun `A - bitta qol bitta bolib qoladi`() {
        for (i in 0..60) assertEquals(1, step(i * 33L, hand(0.3f + i * 0.005f, 0.5f)).size)
        assertEquals(1, step(2100, hand(0.6f, 0.5f)).single().id)
    }

    @Test fun `A - bitta qolning ikki nusxasi birlashtiriladi`() {
        // Detektor bitta qo'lni sal siljigan holda, hatto boshqa tomon deb ham qaytarishi mumkin.
        val copy = hand(0.51f, 0.505f, Side.RIGHT, 0.7f).copy(side = Side.LEFT)
        assertEquals(Side.RIGHT, step(0, copy, hand(0.5f, 0.5f, Side.RIGHT, 0.9f)).single().side)
        assertEquals(1, t.duplicatesRemoved)
    }

    @Test fun `B - ikki qol mustaqil kuzatiladi`() {
        val first = step(0, hand(0.25f, 0.5f, Side.LEFT), hand(0.75f, 0.5f, Side.RIGHT))
        assertEquals(2, first.map { it.id }.toSet().size)
        var r = first
        for (i in 1..30) r = step(i * 33L, hand(0.75f, 0.5f - i * 0.005f, Side.RIGHT), hand(0.25f, 0.5f, Side.LEFT))
        val still = r.first { it.side == Side.LEFT }
        val moving = r.first { it.side == Side.RIGHT }
        assertEquals(first.first { it.side == Side.LEFT }.id, still.id)
        assertTrue(still.speed < 0.05f)
        assertTrue(moving.speed > 0.5f)
    }

    @Test fun `C - qol yoq bolsa qol yaratilmaydi`() {
        for (i in 0..10) assertTrue(step(i * 33L).isEmpty())
        assertTrue(step(500, hand(0.5f, 0.5f, score = 0.2f)).isEmpty())
        assertTrue(step(600, RawHand(emptyList(), emptyList(), Side.LEFT, 1f)).isEmpty())
    }

    @Test fun `C - chiqish soni kirishdan oshmaydi`() {
        val rnd = Random(7)
        var ms = 0L
        repeat(3000) {
            val input = List(rnd.nextInt(0, 4)) {
                hand(rnd.nextFloat(), rnd.nextFloat(), if (rnd.nextBoolean()) Side.LEFT else Side.RIGHT, rnd.nextFloat())
            }
            ms += rnd.nextLong(1, 400)
            val out = t.update(input, ms, ASPECT)
            assertTrue(out.size <= minOf(2, input.size))
            assertEquals(out.size, out.map { it.id }.toSet().size)
            if (out.size == 2) assertNotEquals(out[0].side, out[1].side)
        }
    }

    @Test fun `J - qol chiqib ketsa oz kadrida yoqoladi`() {
        step(0, hand(0.5f, 0.5f))
        assertTrue(step(33).isEmpty())
        assertEquals(1, t.lostCount)
    }

    @Test fun `J - ikkitadan biri ketsa bittasi qoladi`() {
        val a = step(0, hand(0.25f, 0.5f, Side.LEFT), hand(0.75f, 0.5f, Side.RIGHT))
        val r = step(33, hand(0.75f, 0.5f, Side.RIGHT))
        assertEquals(a.first { it.side == Side.RIGHT }.id, r.single().id)
    }

    @Test fun `K - tez qaytsa identifikator tiklanadi va eski joyidan surilib kelmaydi`() {
        val id = step(0, hand(0.4f, 0.5f)).single().id
        step(33); step(66)
        val back = hand(0.5f, 0.5f)
        val r = step(400, back).single()
        assertEquals(id, r.id)
        assertEquals(back.points[8].x, r.points[8].x, 1e-5f)
        assertEquals(1, t.recoveredCount)
    }

    @Test fun `K - uzoq vaqtdan keyin yangi qol`() {
        val id = step(0, hand(0.4f, 0.5f)).single().id
        step(33)
        assertNotEquals(id, step(2000, hand(0.4f, 0.5f)).single().id)
    }

    @Test fun `bir kadrlik xato chap-ongni almashtirmaydi`() {
        for (i in 0..20) step(i * 33L, hand(0.5f, 0.5f, Side.RIGHT))
        val h = hand(0.5f, 0.5f, Side.RIGHT)
        assertEquals(Side.RIGHT, step(700, h.copy(side = Side.LEFT)).single().side)
        // Detektor uzoq vaqt boshqacha desa, tuzatiladi.
        var r = Side.RIGHT
        for (i in 0..30) r = step(733 + i * 33L, h.copy(side = Side.LEFT)).single().side
        assertEquals(Side.LEFT, r)
    }

    @Test fun `qollar kesishganda identifikator almashmaydi`() {
        var r = step(0, hand(0.2f, 0.45f, Side.LEFT), hand(0.8f, 0.6f, Side.RIGHT))
        val left = r.first { it.side == Side.LEFT }.id
        for (i in 1..40) {
            val k = i / 40f
            r = step(i * 33L, hand(0.8f - 0.6f * k, 0.6f, Side.RIGHT), hand(0.2f + 0.6f * k, 0.45f, Side.LEFT))
            assertEquals(2, r.size)
        }
        val l = r.first { it.id == left }
        assertEquals(Side.LEFT, l.side)
        assertTrue(l.points[0].x > 0.7f)
    }

    @Test fun `chap-ong almashtirish kalibrovkasi`() {
        t.swapSides = true
        assertEquals(Side.LEFT, step(0, hand(0.5f, 0.5f, Side.RIGHT)).single().side)
    }

    @Test fun `barmoq bukilishi`() {
        assertEquals(5, step(0, hand(0.5f, 0.5f, bend = 0.0)).single().extendedFingers)
        val fist = HandTracker().update(listOf(hand(0.5f, 0.5f, bend = 120.0)), 0, ASPECT).single()
        assertEquals(0, fist.extendedFingers)
        assertEquals(90f, fist.directionDeg, 1f)
    }

    @Test fun `filtr titrashni kamaytiradi va kechikmaydi`() {
        val rnd = Random(3)
        var rawErr = 0f; var outErr = 0f
        for (i in 0..200) {
            val h = hand(0.5f, 0.5f, noise = 0.004f, rnd = rnd)
            val o = step(i * 33L, h).single()
            val truth = hand(0.5f, 0.5f)
            if (i > 10) {
                rawErr += HandMath.dist2(h.points[8], truth.points[8], ASPECT)
                outErr += HandMath.dist2(o.points[8], truth.points[8], ASPECT)
            }
        }
        assertTrue("titrash: $outErr / $rawErr", outErr < rawErr * 0.7f)

        val f = HandTracker()
        var lag = 0f
        for (i in 0..30) { // ekran enini 1 soniyada bosib o'tadigan harakat
            val h = hand(0.1f + i * 0.033f * 0.8f, 0.5f)
            lag = h.points[8].x - f.update(listOf(h), i * 33L, ASPECT).single().points[8].x
        }
        assertTrue("ortda qolish: $lag", lag < 0.02f)
    }

    @Test fun `bitta qol rejimi`() {
        t.maxHands = 1
        assertEquals(1, step(0, hand(0.25f, 0.5f, Side.LEFT), hand(0.75f, 0.5f)).size)
    }
}

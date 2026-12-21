package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.kids.math.Adaptive
import uz.m1.v5.kernel.kids.math.Attempt
import uz.m1.v5.kernel.kids.math.GameId
import uz.m1.v5.kernel.kids.math.Kind
import uz.m1.v5.kernel.kids.math.Learner
import uz.m1.v5.kernel.kids.math.MathSession
import uz.m1.v5.kernel.kids.math.ParentSettings
import uz.m1.v5.kernel.kids.math.PlayAnchor
import uz.m1.v5.kernel.kids.math.PlayKind
import uz.m1.v5.kernel.kids.math.PlayLayout
import uz.m1.v5.kernel.kids.math.RoomFit
import uz.m1.v5.kernel.kids.math.StandSelector
import uz.m1.v5.kernel.kids.math.Stars
import uz.m1.v5.kernel.kids.math.Topic
import uz.m1.v5.kernel.kids.math.Tutor
import uz.m1.v5.kernel.kids.math.World
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Moslashuv, saqlash, joylashuv va "yurib borib turish" tanlovi — bolaning harakati taqlid qilinadi. */
class MathPlayTest {
    @Test fun starsAndAdaptiveLevels() {
        assertEquals(3, Stars.of(8, 8)); assertEquals(2, Stars.of(6, 8)); assertEquals(1, Stars.of(4, 8)); assertEquals(0, Stars.of(3, 8))
        val a = Adaptive(3)
        repeat(3) { a.onAnswer(true, 0) }; assertEquals(4, a.level)
        a.onAnswer(true, 1); a.onAnswer(true, 0); a.onAnswer(true, 0); assertEquals("maslahat seriyani to'xtatadi", 4, a.level)
        a.onAnswer(true, 0); assertEquals(5, a.level)
        a.onAnswer(false, 0); a.onAnswer(false, 0); assertEquals(4, a.level)
        val off = Adaptive(3, enabled = false); repeat(6) { off.onAnswer(true, 0) }; assertEquals(3, off.level)
    }

    @Test fun sessionRunsAndRewards() {
        for (g in GameId.entries) {
            val s = MathSession(g, 2, seed = 7)
            var guard = 0
            while (!s.done && guard++ < 20) s.answer(s.current.answer, 0, 3000)
            assertEquals(8, s.attempts.size); assertEquals(8, s.correct); assertEquals(3, s.stars)
            assertTrue("$g daraja oshdi", s.level > 2)
        }
        // Bir xil urug' — bir xil savollar ketma-ketligi (onlayn: hamma bir xil savol oladi).
        val a = MathSession(GameId.MUL_TOWERS, 5, 99, adaptive = false); val b = MathSession(GameId.MUL_TOWERS, 5, 99, adaptive = false)
        repeat(8) { assertEquals(a.current.id + a.current.text, b.current.id + b.current.text); a.answer(a.current.answer, 0, 1); b.answer(-1, 0, 1) }
        // Xato javob — tushuntirish bilan.
        val c = MathSession(GameId.ADD_TOWN, 3, 5)
        val o = c.answer(c.current.answer + 1, 0, 1000)
        assertFalse(o.correct); assertTrue("To'g'ri javob" in o.feedback)
    }

    @Test fun learnerPersistsAndUnlocks() {
        val l = Learner()
        assertEquals(2, l.startLevel(GameId.HUNT, 6))
        assertFalse(l.unlocked(World.ARITHMETIC))
        l.record(Attempt("x", GameId.HUNT, 2, Topic.COUNTING, true, null, 0, 1000))
        l.finish(GameId.HUNT, 3, 8, 8, day = 100, seconds = 240)
        l.finish(GameId.BRIDGE, 2, 6, 8, day = 100, seconds = 200)
        assertTrue(l.unlocked(World.ARITHMETIC)); assertFalse(l.unlocked(World.GEOMETRY)); assertTrue(l.unlocked(World.GEOMETRY, unlockAll = true))
        assertEquals(440, l.secondsToday)
        val copy = Learner(); copy.decode(l.encode())
        assertEquals(l.encode(), copy.encode())
        assertEquals(3, copy.level[GameId.HUNT.num]); assertEquals(3, copy.best[GameId.HUNT.num]); assertEquals(2, copy.history.size)
        assertTrue(copy.badges().isNotEmpty())
        val p = ParentSettings(age = 8, minutes = 20, voice = false, unlockAll = true, kind = PlayKind.AR, stationaryOnly = true)
        assertEquals(p, ParentSettings.decode(p.encode()))
        assertEquals(ParentSettings(), ParentSettings.decode("buzilgan"))
    }

    @Test fun tutorSummaryNamesTopicsAndErrors() {
        val s = MathSession(GameId.SUB_FIELD, 6, 3)
        repeat(8) { i -> s.answer(if (i % 3 == 0) s.current.answer + 1 else s.current.answer, 0, 1000) }
        val sum = Tutor.summary(s.attempts)
        assertTrue(sum, "Ayirish" in sum && "Mashq qilamiz" in sum)
    }

    @Test fun padsDoNotOverlapAndRayHits() {
        for (n in 2..7) for (sc in listOf(0.55f, 0.8f, 1f)) for (st in listOf(false, true)) {
            val l = PlayLayout(n, sc, st)
            for (i in 0 until n) for (j in i + 1 until n) assertTrue("n=$n s=$sc", hypot(l.padX(i) - l.padX(j), l.padZ(i) - l.padZ(j)) > 2.3f * l.padR)
            for (i in 0 until n) {
                // Ko'z (0, 1.2, 0) dan joy ustidagi narsaga qarab bosish.
                val tx = l.padX(i); val ty = 0.35f; val tz = l.padZ(i)
                assertEquals(i, l.rayPad(0f, 1.2f, 0f, tx, ty - 1.2f, tz))
            }
            assertTrue(l.stageZ < l.padZ(n / 2) - 0.3f)
        }
    }

    @Test fun standingSelectsWalkingPastDoesNot() {
        val rnd = Random(1)
        var falseSelect = 0; var hits = 0; var tries = 0
        repeat(200) {
            val l = PlayLayout(4, 1f)
            val sel = StandSelector()
            val target = rnd.nextInt(4)
            var t = 0L; var x = 0f; var z = 0f
            var picked = -1
            fun step(nx: Float, nz: Float) {
                val jx = (rnd.nextFloat() - 0.5f) * 0.06f; val jz = (rnd.nextFloat() - 0.5f) * 0.06f
                val r = sel.update(l, nx + jx, nz + jz, t)
                if (r >= 0 && picked < 0) picked = r else if (r >= 0) falseSelect++
                t += 33
            }
            // 1) Boshqa joy ustidan 0.8 m/s tezlikda yurib o'tadi.
            val other = (target + 1) % 4
            val ox = l.padX(other); val oz = l.padZ(other)
            for (k in 0..30) { val f = k / 30f; step(ox - 0.6f + 1.2f * f, oz) }
            if (picked >= 0) falseSelect++
            picked = -1
            // 2) Kerakli joyga 0.7 m/s yurib borib, 1.5 s turadi (gavdasi chayqaladi).
            val tx = l.padX(target); val tz = l.padZ(target)
            x = ox + 0.6f; z = oz
            val d = hypot(tx - x, tz - z); val n = (d / (0.7f * 0.033f)).toInt().coerceAtLeast(1)
            for (k in 0..n) { val f = k.toFloat() / n; step(x + (tx - x) * f, z + (tz - z) * f) }
            repeat(45) { step(tx + 0.05f * sin(it * 0.3f), tz + 0.04f * cos(it * 0.2f)) }
            tries++
            if (picked == target) hits++
        }
        assertEquals("yurib o'tishda tanlanmadi", 0, falseSelect)
        assertTrue("turib tanlash $hits / $tries", hits >= tries * 0.98)
    }

    @Test fun roomFitShrinksInSmallRooms() {
        val floor = RoomFit.Poly(false, 0f, floatArrayOf(-1.5f, 1f, 1.5f, 1f, 1.5f, -3.5f, -1.5f, -3.5f))
        val wall = RoomFit.Poly(true, 0f, floatArrayOf(-2f, -2f, 2f, -2f))
        val d = RoomFit.depthAhead(listOf(floor, wall))!!
        assertTrue("devorgacha $d", d in 1.6f..1.85f)
        assertTrue(RoomFit.scale(d, 3f) < 0.75f)
        val big = RoomFit.depthAhead(listOf(floor))!!
        assertTrue(big > 3f); assertEquals(1f, RoomFit.scale(big, 3f), 0.01f)
        assertEquals(null, RoomFit.depthAhead(emptyList()))
        // Real → o'yin: bola qaragan tomon −Z bo'ladi.
        val a = PlayAnchor(2f, 3f, realYaw = (Math.PI / 2).toFloat(), floorY = -1.4f)
        val fx = 2f - 1f; val fz = 3f // yaw π/2 → oldinga −X
        assertEquals(0f, a.x(fx, fz), 1e-4f); assertEquals(-1f, a.z(fx, fz), 1e-4f); assertEquals(1.4f, a.y(0f), 1e-4f)
        assertTrue(Kind.entries.isNotEmpty())
    }
}

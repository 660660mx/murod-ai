package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.tennis.Ball
import uz.m1.v5.kernel.tennis.BallEvent
import uz.m1.v5.kernel.tennis.Opponent
import uz.m1.v5.kernel.tennis.Physics
import uz.m1.v5.kernel.tennis.Stages
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TennisMatch
import kotlin.math.abs
import kotlin.random.Random

class TennisTest {
    @Test fun ballBouncesRealistically() {
        val b = Ball(Vec3(0f, Table.H + Table.R + 0.3f, 0.5f))
        var ev: BallEvent
        var t = 0f
        do { ev = Physics.step(b, 0.005f); t += 0.005f } while (ev != BallEvent.TABLE_NEAR && t < 2f)
        assertEquals(BallEvent.TABLE_NEAR, ev)
        var top = 0f
        repeat(200) { Physics.step(b, 0.002f); top = maxOf(top, b.p.y - Table.H - Table.R) }
        // Haqiqiy to'p 30 sm dan ~23–25 sm ga sakraydi.
        assertTrue("sakrash: $top", top in 0.2f..0.27f)
    }

    @Test fun solverHitsTarget() {
        val from = Vec3(0.3f, 1.0f, -1.6f)
        val target = Vec3(-0.4f, Table.H + Table.R, 0.9f)
        for (spin in listOf(Vec3.ZERO, Vec3(80f, 0f, 0f), Vec3(-60f, 0f, 20f))) {
            val v = Physics.solve(from, target, 0.45f, spin)
            val b = Ball(from, v, spin)
            var ev = BallEvent.NONE; var t = 0f
            while (ev == BallEvent.NONE && t < 2f) { ev = Physics.step(b, 0.002f); t += 0.002f }
            assertEquals(BallEvent.TABLE_NEAR, ev)
            assertTrue("x xato ${b.p.x - target.x}", abs(b.p.x - target.x) < 0.04f)
            assertTrue("z xato ${b.p.z - target.z}", abs(b.p.z - target.z) < 0.04f)
        }
    }

    @Test fun topspinDipsAndKicks() {
        val from = Vec3(0f, 1.0f, -1.5f)
        fun land(spin: Vec3): Float {
            val b = Ball(from, Vec3(0f, 1.2f, 7f), spin)
            while (Physics.step(b, 0.002f) == BallEvent.NONE && b.p.z < 3f) {}
            return b.p.z
        }
        assertTrue("yuqori aylanish yaqinroq tushadi", land(Vec3(120f, 0f, 0f)) < land(Vec3.ZERO))
        assertTrue("pastki aylanish uzoqroq uchadi", land(Vec3(-120f, 0f, 0f)) > land(Vec3.ZERO))
    }

    @Test fun paddleReturnsBall() {
        val b = Ball(Vec3(0f, 1.0f, Table.L + 0.1f), Vec3(0f, 0f, 5f))
        val prev = b.p
        b.p = Vec3(0f, 1.0f, Table.L + 0.21f)
        val hit = Physics.paddleHit(b, prev, Vec3(0f, 1.0f, Table.L + 0.2f), Vec3(0f, 0f, -1f), Vec3(0f, 0.5f, -2f))
        assertTrue(hit)
        assertTrue("qaytdi: ${b.v.z}", b.v.z < -4f)
        assertTrue("yuqori aylanish", b.w.x < 0f)
    }

    @Test fun botServesLegally() {
        var legal = 0
        repeat(100) { seed ->
            val m = TennisMatch(Stages.list[9], Random(seed))
            m.start()
            // Raqib uzatadigan holatga o'tkazamiz: 2 ochko.
            m.point(TennisMatch.Side.ME, "t"); repeat(100) { m.update(0.02f, Vec3(0f, 1f, 3f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
            m.point(TennisMatch.Side.ME, "t"); repeat(100) { m.update(0.02f, Vec3(0f, 1f, 3f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
            assertEquals(TennisMatch.Side.OPP, m.server)
            var first: BallEvent? = null
            val far = Vec3(0f, 3f, 5f)  // raketka uzoqda — urmaymiz
            repeat(300) {
                val before = m.myScore + m.oppScore
                m.update(0.01f, far, Vec3(0f, 0f, -1f), Vec3.ZERO)
                if (first == null && m.bouncesNear > 0) first = BallEvent.TABLE_NEAR
                if (first == null && m.myScore + m.oppScore > before) first = BallEvent.NONE
            }
            if (first == BallEvent.TABLE_NEAR) legal++
        }
        assertTrue("to'g'ri uzatish: $legal/100", legal >= 95)
    }

    /** Ideal o'yinchi: har kelgan to'pni stolga qaytaradi — botning qaytarish sifatini o'lchash uchun. */
    private fun rallyStats(opp: Opponent, seeds: Int): Pair<Float, Float> {
        var rallies = 0; var points = 0; var oppErrors = 0
        repeat(seeds) { seed ->
            val m = TennisMatch(opp, Random(seed))
            m.start()
            var pts = 0
            var steps = 0
            while (m.state != TennisMatch.State.OVER && steps < 20000) {
                steps++
                // O'yinchi raketkasi to'p yo'lida (aniq), oldinga urib yuboradi.
                val bp = m.ball.p
                // Uzatishda raketka to'pga yaqin turadi.
                val paddle = if (m.lastHitter == null && m.server == TennisMatch.Side.ME) Vec3(bp.x, bp.y, bp.z + 0.03f) else Vec3(bp.x, bp.y, Table.L + 0.25f)
                if (m.state == TennisMatch.State.SERVE_WAIT && m.server == TennisMatch.Side.ME && m.stateTime > 0.5f) m.toss()
                val vel = Vec3(0f, 1.0f, -4.5f)
                val before = m.oppScore + m.myScore
                m.update(1 / 120f, paddle, Vec3(0f, 0f, -1f), vel)
                if (m.oppScore + m.myScore > before) {
                    pts++
                    rallies += m.rally
                    if (m.pointWinner == TennisMatch.Side.ME && m.pointReason.contains("Raqib")) oppErrors++
                }
            }
            points += pts
        }
        return rallies.toFloat() / points.coerceAtLeast(1) to oppErrors.toFloat() / points.coerceAtLeast(1)
    }

    @Test fun ralliesHappenAndHardBotErrsLess() {
        val (easyRally, easyErr) = rallyStats(Stages.list[0], 12)
        val (hardRally, hardErr) = rallyStats(Stages.list[9], 12)
        println("    O'rtacha rally: oson ${"%.1f".format(easyRally)}, qiyin ${"%.1f".format(hardRally)}; raqib xatosi: oson ${"%.2f".format(easyErr)}, qiyin ${"%.2f".format(hardErr)}")
        assertTrue("rally bo'lishi kerak", easyRally >= 2f && hardRally >= 2f)
        assertTrue(hardErr < easyErr)
    }

    @Test fun scoringAndServeRotation() {
        val m = TennisMatch(Stages.list[0], Random(1))
        m.start()
        val servers = ArrayList<TennisMatch.Side>()
        repeat(6) {
            servers += m.server
            m.point(TennisMatch.Side.ME, "test")
            repeat(100) { m.update(0.02f, Vec3(0f, 1f, 3f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
        }
        assertEquals(listOf(TennisMatch.Side.ME, TennisMatch.Side.ME, TennisMatch.Side.OPP, TennisMatch.Side.OPP, TennisMatch.Side.ME, TennisMatch.Side.ME), servers)
        // 5 ochkoda (bosqich 1) g'alaba
        assertEquals(TennisMatch.State.OVER, m.state)
        assertEquals(TennisMatch.Side.ME, m.winner)
    }

    @Test fun missingBallGivesPointToOpponent() {
        val m = TennisMatch(Stages.list[3], Random(2))
        m.start()
        m.point(TennisMatch.Side.ME, "t"); repeat(100) { m.update(0.02f, Vec3(0f, 1f, 3f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
        m.point(TennisMatch.Side.ME, "t"); repeat(100) { m.update(0.02f, Vec3(0f, 1f, 3f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
        val before = m.oppScore
        repeat(400) { m.update(0.01f, Vec3(0f, 3f, 5f), Vec3(0f, 0f, -1f), Vec3.ZERO) }
        assertEquals(before + 1, m.oppScore)
        assertTrue(m.pointReason, m.pointReason.contains("Qaytara olmadingiz"))
    }
}

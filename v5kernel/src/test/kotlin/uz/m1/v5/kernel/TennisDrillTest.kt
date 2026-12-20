package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.tennis.BallEvent
import uz.m1.v5.kernel.tennis.Drill
import uz.m1.v5.kernel.tennis.Physics
import uz.m1.v5.kernel.tennis.Table
import kotlin.random.Random

class TennisDrillTest {
    private val away = Vec3(0f, -5f, 9f)
    private val n = Vec3(0f, 0f, -1f)

    /** Mashina to'plari o'yinchi tomoniga tushadi (barcha darajalarda). */
    @Test fun feedsLandOnPlayerSide() {
        var near = 0; var total = 0
        for (lvl in 0..Drill.MAX_LEVEL) {
            val d = Drill(Random(lvl), lvl)
            var seen = d.feeds
            var frames = 0
            while (total < (lvl + 1) * 30 && frames++ < 200_000) {
                d.update(1 / 60f, away, n, Vec3.ZERO)
                if (d.inFlight && d.feeds != seen) {
                    seen = d.feeds; total++
                    val b = d.ball.copy()
                    var ev = BallEvent.NONE; var t = 0f
                    while (ev == BallEvent.NONE && t < 3f) { ev = Physics.step(b, 0.004f); t += 0.004f }
                    if (ev == BallEvent.TABLE_NEAR) near++
                }
            }
        }
        assertTrue("o'yinchi tomoniga $near / $total", near * 100 >= total * 97)
    }

    /** To'p yo'liga qo'yilgan raketka: qaytarish ≥ 95%, stolga tushish ≥ 85%, daraja oshadi. */
    @Test fun scriptedReturnsLandAndLevelUp() {
        val d = Drill(Random(7))
        var frames = 0
        var maxLevel = 0
        var paddle = away
        while (d.feeds < 120 && frames++ < 400_000) {
            if (d.inFlight && d.ball.v.z > 0 && paddle === away) {
                // Sakragandan keyin to'p z = L + 0.15 ga yetadigan joy.
                val b = d.ball.copy(); var bounced = false; var t = 0f
                while (t < 3f) {
                    val ev = Physics.step(b, 0.004f); t += 0.004f
                    if (ev == BallEvent.TABLE_NEAR) bounced = true
                    if (bounced && b.p.z >= Table.L + 0.15f) break
                }
                paddle = b.p
            }
            if (!d.inFlight) paddle = away
            d.update(1 / 60f, paddle, Vec3(0f, 0.196f, -0.981f), Vec3(0f, 0.4f, -1.2f))
            maxLevel = maxOf(maxLevel, d.level)
        }
        assertTrue("qaytarildi ${d.returns} / ${d.feeds}", d.returns * 100 >= (d.feeds - 1) * 95)
        assertTrue("stolga ${d.onTable} / ${d.returns}", d.onTable * 100 >= d.returns * 85)
        assertTrue("nishon ${d.targets}", d.targets > 0)
        assertTrue("daraja oshmadi", maxLevel > 0)
        assertEquals(d.onTable, d.landings.size / 2)
    }

    /** Ketma-ket 4 ta o'tkazib yuborilsa daraja pasayadi. */
    @Test fun levelDropsAfterMisses() {
        val d = Drill(Random(3), 3)
        var frames = 0
        while (d.feeds < 5 && frames++ < 100_000) d.update(1 / 60f, away, n, Vec3.ZERO)
        while (d.inFlight && frames++ < 200_000) d.update(1 / 60f, away, n, Vec3.ZERO)
        assertEquals(2, d.level)
        assertEquals(0, d.streak)
    }
}

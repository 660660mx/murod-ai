package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.M
import uz.m1.v5.kernel.konter.Rig
import uz.m1.v5.kernel.tennis.Ball
import uz.m1.v5.kernel.tennis.Opponent
import uz.m1.v5.kernel.tennis.Physics
import uz.m1.v5.kernel.tennis.PhoneRacket
import uz.m1.v5.kernel.tennis.ShotKind
import uz.m1.v5.kernel.tennis.Shots
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TableAnchor
import uz.m1.v5.kernel.tennis.TennisMatch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class TennisProTest {
    private val n = Vec3(0f, 0f, -1f)

    /** Tez to'p + tez siltash, kadr 33 ms (sekin telefon): to'p raketkadan "o'tib ketmasligi" kerak. */
    @Test fun fastSwingDoesNotTunnel() {
        var hits = 0
        val trials = 60
        val rnd = Random(3)
        repeat(trials) {
            val m = TennisMatch(Opponent("t", 0.3f, 2f, 6f, 0f, 0.5f, 0f, 0f, 11), rnd = Random(1), botOpponent = false)
            m.start(); m.toss()
            // To'p raqibdan kelyapti (raqib urgan): 9–12 m/s.
            val sp = 9f + rnd.nextFloat() * 3f
            m.remoteHit(Ball(Vec3(0f, Table.H + 0.25f, Table.L - 0.05f), Vec3(0f, 0.2f, sp), Vec3.ZERO))
            // Raketka: 0.25 m oldinga 33 ms da (7.5 m/s), to'p yo'lida.
            val dt = 0.033f
            var pz = Table.L + 0.55f
            val pv = Vec3(0f, 0f, -7.5f)
            var hit = false
            repeat(4) {
                m.update(dt, Vec3(0f, Table.H + 0.26f, pz), n, pv)
                pz -= 7.5f * dt
                if (m.lastHitter == TennisMatch.Side.ME) hit = true
            }
            if (hit) hits++
        }
        println("Tez siltash (33 ms kadr): $hits / $trials zarba ushlandi")
        assertEquals(trials, hits)
    }

    private fun hit(ballV: Vec3, pv: Vec3, normal: Vec3 = n): Pair<Ball, Vec3> {
        val b = Ball(Vec3(0f, 1.0f, Table.L + 0.3f), ballV, Vec3.ZERO)
        val prev = Vec3(0f, 1.0f, Table.L + 0.28f)
        b.p = Vec3(0f, 1.0f, Table.L + 0.305f)
        val vIn = b.v
        assertTrue(Physics.paddleHit(b, prev, Vec3(0f, 1.0f, Table.L + 0.3f), normal, pv, 0.1f))
        return b to vIn
    }

    @Test fun shotKindsFromMotion() {
        // Topspin: raketka pastdan yuqoriga va oldinga siltanadi.
        val (t, tIn) = hit(Vec3(0f, -0.5f, 5f), Vec3(0f, 3f, -3f))
        val st = Shots.classify(Vec3(0f, 3f, -3f), tIn, t.v, t.w, false, true)
        assertEquals(ShotKind.TOPSPIN, st.kind)
        assertTrue(st.topspin > 0)
        // Blok: raketka deyarli qimirlamaydi.
        val (b, bIn) = hit(Vec3(0f, -0.3f, 6f), Vec3(0f, 0f, -0.3f))
        assertEquals(ShotKind.BLOCK, Shots.classify(Vec3(0f, 0f, -0.3f), bIn, b.v, b.w, false, true).kind)
        // Chop: raketka yuqoridan pastga kesadi — pastki aylanish.
        val (c, cIn) = hit(Vec3(0f, -0.3f, 5f), Vec3(0f, -3f, -1f))
        val sc = Shots.classify(Vec3(0f, -3f, -1f), cIn, c.v, c.w, false, false)
        assertTrue("${sc.kind} top=${sc.topspin}", sc.kind == ShotKind.CHOP || sc.kind == ShotKind.PUSH)
        assertTrue(sc.topspin < 0)
        // Smesh: tez, pastga.
        val sm = Shots.classify(Vec3(0f, -2f, -9f), Vec3(0f, -1f, 5f), Vec3(0f, -2f, -14f), Vec3.ZERO, false, true)
        assertEquals(ShotKind.SMASH, sm.kind)
        assertEquals(14.14f * 3.6f, sm.speedKmh, 1f)
        // Uzatish har doim uzatish.
        assertEquals(ShotKind.SERVE, Shots.classify(Vec3(0f, 0f, -3f), Vec3.ZERO, Vec3(0f, 1f, -4f), Vec3.ZERO, true, true).kind)
    }

    @Test fun statsAndTips() {
        val m = TennisMatch(Opponent("t", 0.3f, 2f, 6f, 0f, 0.5f, 0f, 0f, 11), rnd = Random(1), botOpponent = false)
        m.stats.add(Shots.classify(Vec3(0f, 3f, -4f), Vec3(0f, 0f, 5f), Vec3(0f, 1f, -7f), Vec3(-80f, 0f, 0f), false, true))
        m.stats.add(Shots.classify(Vec3(0f, 0f, -0.2f), Vec3(0f, 0f, 5f), Vec3(0f, 1f, -4f), Vec3.ZERO, false, true))
        m.stats.add(Shots.classify(Vec3(0f, 0f, -0.2f), Vec3(0f, 0f, 5f), Vec3(0f, 1f, -4f), Vec3.ZERO, false, true))
        m.stats.landed = 1
        assertEquals(3, m.stats.total)
        assertEquals(33, m.stats.accuracy)
        assertTrue(m.stats.summary().contains("Blok 2"))
        assertTrue(m.stats.tips().isNotEmpty())
    }

    @Test fun arTableAnchor() {
        repeat(20) { i ->
            val yaw = (i / 20f) * 2 * PI.toFloat() - PI.toFloat()
            val ox = 1.3f * i; val oz = -0.7f * i
            val a = TableAnchor(ox, oz, yaw, floorY = -1.4f)
            // O'yinchi: stolning yaqin chetidan 0.55 m orqada, ko'z balandligi poldan.
            val me = a.toGame(Vec3(ox, 0.1f, oz))
            assertEquals(0f, me.x, 1e-4f); assertEquals(1.5f, me.y, 1e-4f); assertEquals(Table.L + 0.55f, me.z, 1e-4f)
            // Qarab turgan tomoni −Z.
            val f = a.dirToGame(Vec3(-sin(yaw), 0f, -cos(yaw)))
            assertEquals(0f, f.x, 1e-4f); assertEquals(-1f, f.z, 1e-4f)
            // 2 m oldinda — stol markazidan o'tib, raqib tomonida.
            val p = a.toGame(Vec3(ox - sin(yaw) * 2f, 0f, oz - cos(yaw) * 2f))
            assertEquals(Table.L + 0.55f - 2f, p.z, 1e-4f)
        }
    }

    @Test fun opponentHandReachesRacket() {
        val rig = Rig()
        for (dx in listOf(-0.5f, -0.3f, 0f)) {
            val target = floatArrayOf(dx, 1.0f, -Table.L - 0.3f)
            val p = rig.pose(0f, -Table.L - 0.65f, PI.toFloat(), 0f, false, 0f, 9f, -1f, false, handR = target)
            val hand = M.apply(p.parts[Rig.Part.FORE_ARM_R.ordinal], 0f, -0.5f, 0f)
            val d = kotlin.math.sqrt((hand[0] - target[0]) * (hand[0] - target[0]) + (hand[1] - target[1]) * (hand[1] - target[1]) + (hand[2] - target[2]) * (hand[2] - target[2]))
            assertTrue("qo'l raketkadan $d m (dx $dx)", d < 0.12f)
        }
    }

    @Test fun phoneRacketInFrontOfCamera() {
        // Kamera xonada (2, 1.3, −1), sharqqa qaragan (yaw −90°), pol 0.05 m da.
        val a = TableAnchor(2f, -1f, -PI.toFloat() / 2, 0.05f)
        val eye = a.toGame(Vec3(2f, 1.3f, -1f))
        assertEquals(0f, eye.x, 1e-4f); assertEquals(1.25f, eye.y, 1e-4f); assertEquals(Table.L + 0.55f, eye.z, 1e-4f)
        val fwd = a.dirToGame(Vec3(1f, 0f, 0f))
        assertEquals(-1f, fwd.z, 1e-4f)
        val c = PhoneRacket.center(eye, fwd, Vec3(0f, 1f, 0f))
        assertEquals(Table.L + 0.55f - PhoneRacket.AHEAD, c.z, 1e-4f)
        assertEquals(1.25f - PhoneRacket.DOWN, c.y, 1e-4f)
        // Raketka stol ustidagi odatiy to'p balandligida (0.9–1.25 m) va stol chetidan oldinda.
        assertTrue(c.y in 0.9f..1.25f && c.z > Table.L)
    }
}

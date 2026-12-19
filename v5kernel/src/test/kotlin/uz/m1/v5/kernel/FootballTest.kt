package uz.m1.v5.kernel

import uz.m1.v5.kernel.football.*
import uz.m1.v5.kernel.konter.Mat
import kotlin.math.*
import kotlin.random.Random
import org.junit.Assert
import org.junit.Test

private fun assertTrue(c: Boolean, msg: String = "") = Assert.assertTrue(msg, c)
private fun assertFalse(c: Boolean, msg: String = "") = Assert.assertFalse(msg, c)
private fun assertEquals(a: Int, b: Int) = Assert.assertEquals(a.toLong(), b.toLong())
private fun <T> assertEquals(a: T, b: T) = Assert.assertEquals(a, b)
private fun assertEquals(a: Float, b: Float, d: Float) = Assert.assertEquals(a, b, d)
private fun fail(msg: String): Nothing { Assert.fail(msg); throw AssertionError(msg) }

class FootballTest {
    private fun run(g: FootballGame, sec: Float, dt: Float = 1 / 60f) { var t = 0f; while (t < sec) { g.update(dt); t += dt } }

    @Test fun ballRollsAndStops() {
        val f = Field.PITCH
        val b = Ball(0f, f.ballR, 10f); b.vz = -6f
        val ev = ArrayList<BallEvent>()
        var t = 0f
        while (b.groundSpeed > 0f && t < 30f) { BallPhysics.step(b, f, 1 / 60f, ev); t += 1 / 60f }
        // v²/(2a) ≈ 30 m, havo qarshiligi bilan biroz kam.
        val dist = 10f - b.z
        println("Dumalash: 6 m/s → ${"%.1f".format(dist)} m, ${"%.1f".format(t)} s")
        assertTrue(dist in 20f..30.5f, "masofa $dist")
        assertTrue(t < 11f)
    }

    @Test fun ballBouncesAndSettles() {
        val f = Field.YARD
        val b = Ball(0f, 2f, 0f)
        val ev = ArrayList<BallEvent>()
        repeat(600) { BallPhysics.step(b, f, 1 / 60f, ev) }
        assertTrue(ev.count { it.kind == BallEventKind.BOUNCE } >= 3)
        assertEquals(f.ballR, b.y, 1e-3f)
        assertEquals(0f, b.vy, 1e-3f)
    }

    @Test fun goalPostAndWalls() {
        val f = Field.ROOM
        // To'g'ri darvozaga — gol.
        run {
            val b = Ball(0f, f.ballR, 0f); b.vz = -5f
            val ev = ArrayList<BallEvent>()
            repeat(120) { BallPhysics.step(b, f, 1 / 60f, ev) }
            assertTrue(ev.any { it.kind == BallEventKind.GOAL && it.side == 0 })
        }
        // Ustunga — qaytadi, gol emas.
        run {
            val b = Ball(f.goalHalfW, f.ballR, 0f); b.vz = -5f
            val ev = ArrayList<BallEvent>()
            repeat(120) { BallPhysics.step(b, f, 1 / 60f, ev) }
            assertTrue(ev.any { it.kind == BallEventKind.POST }); assertFalse(ev.any { it.kind == BallEventKind.GOAL })
        }
        // To'sin ustidan — gol emas.
        run {
            val b = Ball(0f, 1.0f, 0f); b.vz = -6f; b.vy = 1.5f
            val ev = ArrayList<BallEvent>()
            repeat(120) { BallPhysics.step(b, f, 1 / 60f, ev) }
            assertFalse(ev.any { it.kind == BallEventKind.GOAL })
        }
        // Yon tomonga kuchli zarba — maydondan chiqmaydi.
        val b = Ball(0f, f.ballR, 0f); b.vx = 8f; b.vz = 3f
        val ev = ArrayList<BallEvent>()
        repeat(600) { BallPhysics.step(b, f, 1 / 60f, ev); assertTrue(abs(b.x) <= f.halfW && abs(b.z) <= f.halfL + 0.81f) }
        assertTrue(ev.any { it.kind == BallEventKind.WALL })
    }

    @Test fun floorRayInvertsProjection() {
        val view = Mat.lookAt(Vec3(0.3f, 1.4f, 2f), Vec3(0.1f, 0f, 0.5f))
        val proj = Mat.perspective(62f, 9f / 19f)
        proj[8] = 0.02f; proj[9] = -0.015f // ARCore'dagidek markazdan siljish
        val vp = Mat.mul(proj, view)
        val o = FloatArray(3)
        val rnd = Random(3)
        repeat(50) {
            val p = Vec3(rnd.nextFloat() * 2 - 1, 0f, rnd.nextFloat() * 1.5f - 0.5f)
            if (!Mat.project(vp, view, p, 1000f, 2000f, o)) return@repeat
            val nx = o[0] / 1000f * 2 - 1; val ny = 1 - o[1] / 2000f * 2
            val q = FloorRay.hit(view, proj, nx, ny) ?: fail("nur polga tushmadi")
            assertTrue(q.dist(p) < 1e-3f, "$p → $q")
        }
    }

    @Test fun keeperDifficulty() {
        val f = Field.YARD
        fun saves(level: Int, corner: Boolean): Float {
            val rnd = Random(level * 10 + if (corner) 1 else 0)
            var s = 0
            repeat(200) {
                val k = Keeper(0, level); k.reset()
                val b = Ball(0f, f.ballR, -f.halfL + f.spot)
                val tx = if (corner) (if (rnd.nextBoolean()) 1 else -1) * f.goalHalfW * (0.7f + rnd.nextFloat() * 0.2f) else (rnd.nextFloat() * 2 - 1) * f.goalHalfW * 0.3f
                Kick.apply(b, f, tx - b.x, -f.halfL - b.z, 7f + rnd.nextFloat() * 2f, rnd.nextFloat() * 0.12f)
                val ev = ArrayList<BallEvent>()
                repeat(120) { k.update(b, f, 1 / 60f, rnd); k.collide(b, f, ev); BallPhysics.step(b, f, 1 / 60f, ev) }
                if (ev.any { it.kind == BallEventKind.SAVE }) s++
            }
            return s / 200f
        }
        val r = (0..3).map { saves(it, false) to saves(it, true) }
        r.forEachIndexed { i, (c, k) -> println("Darvozabon $i: markaz ${"%.2f".format(c)}, burchak ${"%.2f".format(k)}") }
        assertTrue(r[3].first > 0.8f, "qiyin markazni ushlasin")
        assertTrue(r[3].second < 0.75f, "burchak hatto qiyinda ham ba'zan kiradi")
        assertTrue(r[0].second < r[3].second, "oson darvozabon kamroq ushlaydi")
        assertTrue(r[0].second < 0.35f)
    }

    @Test fun dribbleByWalking() {
        val g = FootballGame(Field.YARD, FootballGame.Mode.DRILL, 1, Random(1))
        g.addPlayer(Player("me", "Men", 0)); g.start()
        g.setPlayer("me", 0f, 1f, 0f, 0f)
        // To'p tomonga 2 m/s da yuramiz.
        var z = 1f; val dt = 1 / 60f
        repeat(90) { z -= 2f * dt; g.setPlayer("me", 0f, z, 0f, dt); g.update(dt) }
        assertTrue(g.ball.z < z - 0.2f, "to'p oldinda: ball ${g.ball.z}, men $z")
        assertTrue(g.ball.groundSpeed > 1f)
        assertTrue(g.players["me"]!!.run > 2.5f)
    }

    @Test fun kickNeedsReachAndCooldown() {
        val g = FootballGame(Field.ROOM, FootballGame.Mode.FRIENDS, 1)
        g.addPlayer(Player("a", "A", 0)); g.start()
        g.setPlayer("a", 0f, 2f, 0f, 0f)
        assertFalse(g.kick("a", 0f, -1f, 5f, 0f), "uzoqdan tepib bo'lmaydi")
        g.setPlayer("a", 0f, 0.5f, 0f, 0f)
        assertTrue(g.kick("a", 0f, -1f, 5f, 0f))
        assertFalse(g.kick("a", 0f, -1f, 5f, 0f), "qayta tepish oralig'i")
        assertTrue(g.ball.vz < -5f)
    }

    @Test fun penaltySetEnds() {
        val g = FootballGame(Field.ROOM, FootballGame.Mode.PENALTY, 1, Random(2))
        g.addPlayer(Player("me", "Men", 0)); g.start()
        val rnd = Random(5)
        var guard = 0
        while (g.phase != FootballGame.Phase.OVER && guard++ < 20000) {
            if (g.phase == FootballGame.Phase.PLAY && !g.shotLive) {
                g.setPlayer("me", g.ball.x, g.ball.z + 0.4f, 0f, 0f)
                val tx = (rnd.nextFloat() * 2 - 1) * g.field.goalHalfW
                g.kick("me", tx - g.ball.x, -g.field.halfL - g.ball.z, 4f + rnd.nextFloat() * 2, 0f)
            }
            g.update(1 / 60f)
        }
        println("Penalti: ${g.score[0]} / ${g.shots}")
        assertEquals(FootballGame.Phase.OVER, g.phase)
        assertEquals(g.shotsPerSet, g.shots)
        assertTrue(g.score[0] in 1 until g.shotsPerSet)
    }

    @Test fun botScoresAgainstStandingPlayer() {
        for (lvl in 0..3) {
            val g = FootballGame(Field.YARD, FootballGame.Mode.BOT, lvl, Random(lvl))
            g.addPlayer(Player("me", "Men", 0)); g.start()
            g.setPlayer("me", 3f, 5f, 0f, 0f)
            var t = 0f
            while (t < 241f) { g.update(1 / 60f); t += 1 / 60f
}
            println("Bot $lvl: ${g.score[1]} gol, ${"%.0f".format(g.players["bot"]!!.run)} m yugurdi")
            assertTrue(g.score[1] >= 1, "bot $lvl gol ura olsin")
            assertEquals(FootballGame.Phase.OVER, g.phase)
        }
    }

    @Test fun drillGatesCount() {
        val g = FootballGame(Field.YARD, FootballGame.Mode.DRILL, 1, Random(4))
        g.addPlayer(Player("me", "Men", 0)); g.start()
        // To'pni darvoza orqali to'g'ridan-to'g'ri o'tkazamiz.
        repeat(3) {
            val c = cos(g.gateYaw); val s = sin(g.gateYaw)
            g.ball.place(g.gateX + s * 0.4f, g.gateZ - c * 0.4f, g.field.ballR)
            g.ball.vx = -s * 2f; g.ball.vz = c * 2f
            repeat(60) { g.update(1 / 60f) }
        }
        assertEquals(3, g.gates)
    }

    @Test fun snapshotRoundTrip() {
        val g = FootballGame(Field.ROOM, FootballGame.Mode.FRIENDS)
        g.addPlayer(Player("a", "A", 0)); g.addPlayer(Player("b", "B", 1)); g.start()
        g.setPlayer("b", 0.7f, -1.2f, 0f, 0f); g.ball.vx = 1.5f; g.score[1] = 2
        val c = FootballGame(Field.ROOM, FootballGame.Mode.FRIENDS)
        c.applySnapshot(g.snapshot(), "a")
        assertEquals(2, c.score[1]); assertEquals(1.5f, c.ball.vx, 1e-3f)
        assertEquals(0.7f, c.players["b"]!!.x, 1e-3f); assertEquals(1, c.players["b"]!!.team)
    }

    // ── Zarbani kamera orqali tanish: inson harakatini taqlid qiluvchi sintetik kadrlar ──

    private class Scene(seed: Int) {
        val w = 160; val h = 213
        private val tex: FloatArray
        private val tw = 400; private val th = 450
        init {
            // Pol naqshi: silliq tasodifiy dog'lar (plitka, gilam).
            val r = Random(seed)
            val g = Array(th / 10 + 2) { FloatArray(tw / 10 + 2) { r.nextFloat() } }
            tex = FloatArray(tw * th) { i ->
                val x = i % tw / 10f; val y = i / tw / 10f
                val x0 = x.toInt(); val y0 = y.toInt(); val fx = x - x0; val fy = y - y0
                val v = g[y0][x0] * (1 - fx) * (1 - fy) + g[y0][x0 + 1] * fx * (1 - fy) + g[y0 + 1][x0] * (1 - fx) * fy + g[y0 + 1][x0 + 1] * fx * fy
                60 + v * 140
            }
        }
        /** Kadr: fon siljishi (ox, oy), oyoq (ellips) markazi va yo'nalishi. */
        fun frame(ox: Float, oy: Float, foot: FloatArray?, rnd: Random): ByteArray {
            val out = ByteArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val tx = (x + ox + 120).toInt().coerceIn(0, tw - 1); val ty = (y + oy + 120).toInt().coerceIn(0, th - 1)
                var v = tex[ty * tw + tx] + (rnd.nextFloat() - 0.5f) * 8 // sensor shovqini
                if (foot != null) {
                    // oyoq: uzun ellips, yo'nalishi bo'yicha
                    val dx = x - foot[0]; val dy = y - foot[1]
                    val ca = foot[2]; val sa = foot[3]
                    val a = (dx * ca + dy * sa) / foot[4]; val b = (-dx * sa + dy * ca) / foot[5]
                    if (a * a + b * b <= 1f) v = 28f + (rnd.nextFloat() - 0.5f) * 6
                }
                out[y * w + x] = v.toInt().coerceIn(0, 255).toByte()
            }
            return out
        }
    }

    private data class KickRun(val detected: Boolean, val angErr: Float, val falseBefore: Boolean)

    /** Oyoq pastdan to'pga [speedR] (to'p radiusi/s) tezlikda, [angDeg] burchakda keladi; kamera titraydi. */
    private fun simulateKick(seed: Int, angDeg: Float, speedR: Float, shake: Float): KickRun {
        val sc = Scene(seed); val rnd = Random(seed * 7 + 1)
        val det = KickDetector(sc.w, sc.h)
        val R = 8f
        val bu0 = 80f; val bv0 = 135f
        val ang = Math.toRadians(angDeg.toDouble())
        val dirU = sin(ang).toFloat(); val dirV = -cos(ang).toFloat() // yuqoriga (to'p tomonga)
        val speed = speedR * R
        val dt = 66L
        var ox = 0f; var oy = 0f
        var t = 1000L
        // Oyoq ekran pastidan tashqarida boshlanadi; oyoq uchi markazdan ~1.6R oldinda.
        val startDist = 140f
        var detected = false; var err = 180f; var falseBefore = false
        // Avval 0.6 s titrash, oyoqsiz.
        repeat(9) {
            ox += (rnd.nextFloat() - 0.5f) * shake; oy += (rnd.nextFloat() - 0.5f) * shake
            val g = sc.frame(ox, oy, null, rnd)
            if (det.push(g, t, bu0 - ox, bv0 - oy, R) != null) falseBefore = true
            t += dt
        }
        var d = startDist
        while (d > -30f) {
            ox += (rnd.nextFloat() - 0.5f) * shake; oy += (rnd.nextFloat() - 0.5f) * shake
            val fu = bu0 - dirU * (d + 1.6f * R); val fv = bv0 - dirV * (d + 1.6f * R)
            // Fon siljishi oyoqqa ham ta'sir qiladi (kamera harakati).
            val foot = floatArrayOf(fu - ox, fv - oy, dirU, dirV, 3.2f * R, 1.6f * R)
            val g = sc.frame(ox, oy, foot, rnd)
            val obs = det.push(g, t, bu0 - ox, bv0 - oy, R)
            if (obs != null && !detected) {
                detected = true
                val a1 = atan2(obs.vv, obs.vu); val a0 = atan2(dirV, dirU)
                var e = Math.toDegrees((a1 - a0).toDouble()).toFloat()
                while (e > 180) e -= 360; while (e < -180) e += 360
                err = abs(e)
            }
            d -= speed * dt / 1000f
            t += dt
        }
        return KickRun(detected, err, falseBefore)
    }

    @Test fun kickDetectionRateAndDirection() {
        val rnd = Random(11)
        val runs = (0 until 120).map { simulateKick(it, rnd.nextFloat() * 100 - 50, 18f + rnd.nextFloat() * 30f, 4f) }
        val rate = runs.count { it.detected } / runs.size.toFloat()
        val errs = runs.filter { it.detected }.map { it.angErr }.sorted()
        val med = errs[errs.size / 2]; val p90 = errs[(errs.size * 0.9).toInt()]
        val fp = runs.count { it.falseBefore }
        println("Zarba tanish: ${"%.1f".format(rate * 100)}%, yo'nalish xatosi mediana ${"%.1f".format(med)}°, 90% ${"%.1f".format(p90)}°, titrashda soxta: $fp")
        assertTrue(rate >= 0.95f, "aniqlik $rate")
        assertTrue(med < 12f && p90 < 25f)
        assertEquals(0, fp)
    }

    @Test fun slowFootIsNotAKick() {
        val runs = (0 until 30).map { simulateKick(100 + it, (it % 7 - 3) * 12f, 3f, 3f) }
        val n = runs.count { it.detected }
        println("Sekin oyoq (3R/s): $n/30 zarba deb topildi")
        assertEquals(0, n)
    }

    @Test fun shakeAndFarMotionNoKicks() {
        val sc = Scene(77); val rnd = Random(77)
        val det = KickDetector(sc.w, sc.h)
        var ox = 0f; var oy = 0f; var t = 0L; var kicks = 0
        // 20 s: kuchli titrash + ekran tepasida (to'pdan uzoqda) yurib o'tayotgan odam oyog'i.
        repeat(300) { i ->
            ox += (rnd.nextFloat() - 0.5f) * 8f; oy += (rnd.nextFloat() - 0.5f) * 8f
            val px = (i * 9 % 260) - 50f
            val foot = floatArrayOf(px - ox, 30f - oy, 1f, 0f, 22f, 10f)
            if (det.push(sc.frame(ox, oy, foot, rnd), t, 80f - ox, 150f - oy, 8f) != null) kicks++
            t += 66
        }
        println("Titrash va uzoqdagi harakat, 20 s: $kicks soxta zarba")
        assertEquals(0, kicks)
    }
}

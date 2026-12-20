package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.konter.Actor
import uz.m1.v5.kernel.konter.Arena
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.kernel.konter.Box
import uz.m1.v5.kernel.konter.KEvent
import uz.m1.v5.kernel.konter.KMode
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.MapDef
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.MovementOrchestrator
import uz.m1.v5.kernel.konter.MovementOrchestrator.Style
import uz.m1.v5.kernel.konter.Team
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class KonterProTest {
    private val open = MapDef("ochiq", -30f, 30f, -30f, 30f, emptyList(), MapDef.YARD.sites, MapDef.YARD.homeSpawns, MapDef.YARD.farSpawns)
    private val axes = Axes(Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f))

    // ---------- Harakat ----------

    @Test fun joystickMovesForwardAtSpeed() {
        val m = MovementOrchestrator(open)
        m.reset(0f, 0f, 0f, Vec3.ZERO, 0f)
        repeat(60) { m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 1f, 0f, false, false, false) }
        assertEquals(0f, m.x, 1e-3f)
        assertEquals(-m.stickSpeed, m.z, 0.05f)   // 1 s da ~3.6 m oldinga (−Z)
        // O'ngga burilib (90°) oldinga — endi +X tomonga.
        m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 0f, 0.5f / 0.9f, false, false, false)
        assertEquals(-PI.toFloat() / 2, m.yaw, 0.02f)
        val x0 = m.x
        repeat(30) { m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 1f, 0f, false, false, false) }
        assertTrue("o'ngga burilgandan keyin +X: ${m.x - x0}", m.x - x0 > 1.5f)
    }

    @Test fun realWalkingIsScaledAndRotated() {
        val m = MovementOrchestrator(open).apply { realScale = 2f }
        // Telefon real dunyoda +X ga qaragan (yaw −90°), o'yinda esa spawn −Z ga qarab boshlanadi.
        m.reset(0f, 0f, 0f, Vec3.ZERO, -PI.toFloat() / 2)
        // Real 1 m +X ga (oldinga) yurdi → o'yinda 2 m oldinga (−Z).
        for (i in 1..10) m.update(0.05f, Vec3(i * 0.1f, 0f, 0f), -PI.toFloat() / 2, true, 0f, 0f, 0f, false, false, false)
        assertEquals(0f, m.x, 0.02f); assertEquals(-2f, m.z, 0.02f)
        // Faqat joystik uslubida real yurish e'tiborsiz.
        m.style = Style.STICK_ONLY
        for (i in 11..20) m.update(0.05f, Vec3(i * 0.1f, 0f, 0f), -PI.toFloat() / 2, true, 0f, 0f, 0f, false, false, false)
        assertEquals(-2f, m.z, 0.02f)
    }

    @Test fun trackingLossNeverTeleports() {
        val m = MovementOrchestrator(open)
        m.reset(0f, 0f, 0f, Vec3.ZERO, 0f)
        m.update(0.05f, Vec3(0f, 0f, -0.1f), 0f, true, 0f, 0f, 0f, false, false, false)
        val z0 = m.z
        // Kuzatuv yo'qoldi, keyin ARCore 3 m nariga "sakradi".
        repeat(10) { m.update(0.05f, null, 0f, false, 0f, 0f, 0f, false, false, false) }
        assertTrue(m.trackingLost)
        m.update(0.05f, Vec3(0f, 0f, -3.1f), 0f, true, 0f, 0f, 0f, false, false, false)
        assertEquals(z0, m.z, 1e-4f)
        assertFalse(m.trackingLost)
        // Keyin oddiy yurish yana ishlaydi.
        m.update(0.05f, Vec3(0f, 0f, -3.2f), 0f, true, 0f, 0f, 0f, false, false, false)
        assertEquals(z0 - 0.1f, m.z, 1e-3f)
    }

    @Test fun jumpIsVirtualAndLands() {
        val m = MovementOrchestrator(open)
        m.reset(0f, 0f, 0f, Vec3.ZERO, 0f)
        m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 0f, 0f, true, false, false)
        var maxY = 0f; var air = 0
        repeat(120) { m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 0f, 0f, false, false, false); maxY = maxOf(maxY, m.jumpY); if (m.airborne) air++ }
        assertEquals(0.5f, maxY, 0.04f)
        assertTrue("havoda ~0.64 s: ${air / 60f}", air / 60f in 0.55f..0.7f)
        assertEquals(0f, m.jumpY, 1e-6f)
        assertEquals(m.standEye, m.eyeY, 1e-4f)
        // Cho'kish ko'zni pasaytiradi va sekinlashtiradi.
        m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 0f, 0f, false, true, false)
        assertEquals(m.crouchEye, m.eyeY, 1e-4f)
    }

    @Test fun collisionSlidesAlongWall() {
        val wall = MapDef("devor", -10f, 10f, -10f, 10f, listOf(Box(-5f, -2.2f, 5f, -2f, 2.4f, Box.Kind.WALL)),
            MapDef.YARD.sites, MapDef.YARD.homeSpawns, MapDef.YARD.farSpawns)
        val m = MovementOrchestrator(wall)
        m.reset(0f, 0f, 0f, Vec3.ZERO, 0f)
        // Diagonal oldinga-o'ngga 2 s: devorga tegib, bo'ylab o'ngga sirpanadi, ichiga kirmaydi.
        repeat(120) { m.update(1 / 60f, Vec3.ZERO, 0f, true, 0.7f, 0.7f, 0f, false, false, false) }
        assertTrue("devordan o'tmadi: ${m.z}", m.z > -2f + 0.29f - 0.01f)
        assertTrue("sirpandi: ${m.x}", m.x > 3f)
        // Tez siljish ham yupqa devordan o'tmaydi.
        val fast = MovementOrchestrator(wall).apply { stickSpeed = 60f }
        fast.reset(0f, 0f, 0f, Vec3.ZERO, 0f)
        fast.update(0.1f, Vec3.ZERO, 0f, true, 0f, 1f, 0f, false, false, false)
        assertTrue(fast.z > -2f)
    }

    @Test fun viewMatrixLooksWhereYawSays() {
        val m = MovementOrchestrator(open)
        m.reset(3f, -4f, 0f, Vec3.ZERO, 0f)
        m.update(1 / 60f, Vec3.ZERO, 0f, true, 0f, 0f, 0.25f / 0.9f, false, false, false)
        val v = m.view(axes)
        val p = Mat.cameraPos(v); val f = Mat.cameraForward(v)
        assertEquals(3f, p.x, 1e-3f); assertEquals(-4f, p.z, 1e-3f); assertEquals(m.eyeY, p.y, 1e-3f)
        assertEquals(m.yaw, Mat.yawOf(f), 1e-3f)
    }

    // ---------- Xaritalar ----------

    @Test fun mapsAreValid() {
        for (map in Arena.ALL) assertEquals(emptyList<String>(), Arena.validate(map))
        // "Mening xonam": 4×5 m xona, ikki haqiqiy devor — 50 xil urug'da ham to'g'ri.
        repeat(50) { seed ->
            val walls = listOf(Box(-2.1f, -4.6f, 2.1f, -4.4f, 2.5f), Box(2f, -4.5f, 2.2f, 0.8f, 2.5f))
            val r = Arena.realRoom(-2f, 2f, -4.4f, 0.8f, walls, seed)
            assertEquals("seed $seed", emptyList<String>(), Arena.validate(r))
            assertTrue(r.boxes.count { it.kind == Box.Kind.REAL } == 2)
            val (hx, hz) = r.homeSpawns[0]; val (fx, fz) = r.farSpawns[0]
            assertTrue(r.boxes.none { it.kind == Box.Kind.CRATE && Arena.segDist(it.cx, it.cz, hx, hz, fx, fz) < 0.7f })
            assertTrue(r.boxes.any { it.kind == Box.Kind.CRATE })
        }
    }

    @Test fun realWallBlocksShots() {
        val r = Arena.realRoom(-2f, 2f, -5f, 1f, listOf(Box(-2f, -2.1f, 2f, -2f, 2.5f)), 3)
        val g = KonterGame(r, rnd = Random(1), mode = KMode.TDM)
        assertFalse(g.los(Vec3(0f, 1.5f, 0f), Vec3(0f, 1.5f, -4f)))
    }

    // ---------- Rejimlar ----------

    private fun human(g: KonterGame, team: Team = Team.CT) = g.add(Actor("me", "Men", team, false)).also { it.remote = true }

    @Test fun teamDeathmatchRespawnsAndEnds() {
        val g = KonterGame(Arena.FLAT, botLevel = 2, authority = true, rnd = Random(4), mode = KMode.TDM).apply { killsToWin = 10 }
        g.homeTeam = Team.CT
        g.fillBots(3)
        g.startMatch()
        var respawns = 0
        var t = 0f
        val wasDead = HashSet<String>()
        while (g.phase != KonterGame.Phase.OVER && t < 400f) {
            g.update(0.05f); t += 0.05f
            for (a in g.actors.values) { if (!a.alive) wasDead += a.id else if (a.id in wasDead) { wasDead -= a.id; respawns++ } }
        }
        assertEquals(KonterGame.Phase.OVER, g.phase)
        assertTrue("kimdir 10 ga yetdi: ${g.scoreT}:${g.scoreCT}", g.scoreT >= 10 || g.scoreCT >= 10 || t >= 360f)
        assertTrue("qayta tug'ilishlar: $respawns", respawns >= 8)
        println("Jamoaviy jang (3×3 bot, Kvartira): ${g.scoreT}:${g.scoreCT}, ${"%.0f".format(t)} s, qayta tug'ilish $respawns, tiqilib qolish ${g.unstuckCount}")
    }

    @Test fun survivalWavesGrowAndEnd() {
        val g = KonterGame(Arena.WAREHOUSE, botLevel = 2, rnd = Random(9), mode = KMode.SURVIVAL)
        g.homeTeam = Team.CT
        val me = human(g)
        g.fillBots(2)   // 1 ta ittifoqchi bot; dushman botlar o'chiriladi va to'lqin bilan keladi
        g.startMatch()
        assertTrue(g.actors.values.none { it.team == Team.T })
        me.primary = uz.m1.v5.kernel.konter.Gun.RIFLE; me.give(me.primary!!); me.current = me.primary!!
        var maxWave = 0; var t = 0f; var maxEnemies = 0
        while (g.phase != KonterGame.Phase.OVER && t < 900f) {
            // Odam joyida turib, ko'ringan eng yaqin dushmanga o'q uzadi (o'rtacha o'yinchi).
            if (me.alive) {
                me.z = 0f; me.x = 0f
                val eye = Vec3(me.x, 1.6f, me.z)
                g.actors.values.filter { it.team == Team.T && it.alive && g.visible(eye, it) }.minByOrNull { hypot(it.x, it.z) }?.let { e ->
                    if (me.ammo() == 0) g.reload("me")
                    val aim = Vec3(e.x - me.x, 1.2f - 1.6f, e.z - me.z)
                    g.fire("me", eye, aim * (1f / aim.length()))
                }
            }
            g.update(0.05f); t += 0.05f
            maxWave = maxOf(maxWave, g.round)
            maxEnemies = maxOf(maxEnemies, g.actors.values.count { it.team == Team.T && it.alive })
        }
        assertTrue("dushmanlar bir vaqtda 8 tadan oshmaydi: $maxEnemies", maxEnemies <= 8)
        assertTrue("kamida 2-to'lqinga yetdi: $maxWave", maxWave >= 2)
        val end = if (g.phase == KonterGame.Phase.OVER) "yiqildi" else "chidadi"
        println("Omon qolish (o'rtacha o'yinchi + 1 bot, Ombor): $maxWave-to'lqingacha, ${"%.0f".format(t)} s, $end")
    }

    // ---------- Botlar ----------

    @Test fun strongerBotsWinMoreAndRecoverFromStuck() {
        var strongWins = 0; val n = 40
        var unstuck = 0
        repeat(n) { i ->
            // Himoyachilar 3-daraja, hujumchilar 1-daraja, 3x3, bitta raund, uchta xaritada navbat bilan.
            val g = KonterGame(Arena.ALL[i % 3], botLevel = 2, roundsToWin = 1, rnd = Random(100 + i), mode = KMode.BOMB)
            g.homeTeam = Team.CT
            g.teamLevel[Team.CT] = 3; g.teamLevel[Team.T] = 1
            g.fillBots(3)
            g.startMatch()
            var t = 0f
            while (g.phase != KonterGame.Phase.OVER && t < 300f) { g.update(0.05f); t += 0.05f }
            unstuck += g.unstuckCount
            if (g.scoreCT > g.scoreT) strongWins++
        }
        println("Bot sinovi: 3-daraja 1-darajaga qarshi $n raunddan $strongWins tasini yutdi; tiqilib qolib yo'l almashtirish o'rtacha ${"%.1f".format(unstuck / n.toFloat())} marta/raund")
        assertTrue("kuchli bot ko'proq yutishi kerak: $strongWins/$n", strongWins >= n * 0.7f)
    }

    @Test fun botsHearGunfireAndShareIntel() {
        val g = KonterGame(open, botLevel = 2, rnd = Random(2), mode = KMode.TDM)
        g.homeTeam = Team.CT
        val me = g.add(Actor("me", "Men", Team.CT, false)).also { it.remote = true }
        val a = g.add(Actor("b1", "A", Team.T, true)); val b = g.add(Actor("b2", "B", Team.T, true))
        g.startMatch()
        while (g.phase == KonterGame.Phase.BUY) g.update(0.1f)
        // Bot orqasida (ko'rmaydi), 12 m: o'q uzamiz — eshitadi va o'girilib keladi.
        me.x = 0f; me.z = 0f; a.x = 0f; a.z = -12f; a.yaw = PI.toFloat(); b.x = 20f; b.z = -20f
        me.give(uz.m1.v5.kernel.konter.Gun.RIFLE); me.primary = uz.m1.v5.kernel.konter.Gun.RIFLE; me.current = uz.m1.v5.kernel.konter.Gun.RIFLE
        g.fire("me", Vec3(0f, 1.6f, 0f), Vec3(1f, 0f, 0f))
        val d0 = hypot(a.x - me.x, a.z - me.z)
        repeat(40) { me.x = 0f; me.z = 0f; g.update(0.05f) }
        assertTrue("eshitib yaqinlashdi yoki ko'rdi", hypot(a.x - me.x, a.z - me.z) < d0 - 1f || !me.alive || me.hp < 100)
    }
}

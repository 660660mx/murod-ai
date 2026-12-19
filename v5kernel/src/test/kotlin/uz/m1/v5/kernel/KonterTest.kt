package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.konter.Actor
import uz.m1.v5.kernel.konter.Geo
import uz.m1.v5.kernel.konter.Gun
import uz.m1.v5.kernel.konter.KEvent
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.MapDef
import uz.m1.v5.kernel.konter.Marker
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.StepDetector
import uz.m1.v5.kernel.konter.Team
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class KonterTest {
    private fun live(game: KonterGame) { game.startMatch(); while (game.phase == KonterGame.Phase.BUY) game.update(0.1f) }
    private fun empty() = MapDef("bo'sh", -30f, 30f, -30f, 30f, emptyList(), MapDef.YARD.sites, MapDef.YARD.homeSpawns, MapDef.YARD.farSpawns)

    @Test fun projectionCentersPointAhead() {
        val view = Mat.viewFromRotation(floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f), Vec3(0f, 1.5f, 0f), 0f)
        // Qurilma tik: orqa kamera shimolga (sensor Y) qaraydi → o'yinda −Z.
        val f = Mat.cameraForward(view)
        assertEquals(0f, f.x, 1e-4f); assertEquals(0f, f.y, 1e-4f); assertEquals(-1f, f.z, 1e-4f)
        val proj = Mat.perspective(60f, 0.5f)
        val out = FloatArray(3)
        assertTrue(Mat.project(Mat.mul(proj, view), view, Vec3(0f, 1.5f, -5f), 1000f, 2000f, out))
        assertEquals(500f, out[0], 0.5f); assertEquals(1000f, out[1], 0.5f); assertEquals(5f, out[2], 1e-3f)
        assertFalse(Mat.project(Mat.mul(proj, view), view, Vec3(0f, 1.5f, 5f), 1000f, 2000f, out))
        val p = Mat.cameraPos(view)
        assertEquals(1.5f, p.y, 1e-4f)
    }

    @Test fun yawZeroingMakesStartDirectionForward() {
        // Telefon sharqqa qaragan: sensor R ustunlari: qurilma X=janub? — burilishni sensorYaw orqali nolga tenglaymiz.
        val a = PI.toFloat() / 3
        // Tik telefon, Z o'qi atrofida a ga burilgan.
        val r = floatArrayOf(cos(a), 0f, -sin(a), sin(a), 0f, cos(a), 0f, 1f, 0f)
        val yaw0 = Mat.sensorYaw(r)
        val view = Mat.viewFromRotation(r, Vec3(0f, 1.5f, 0f), yaw0)
        val f = Mat.cameraForward(view)
        assertEquals(0f, f.x, 1e-4f); assertEquals(-1f, f.z, 1e-4f)
    }

    @Test fun rayHitsHeadAndBody() {
        val o = Vec3(0f, 1.62f, 0f); val d = Vec3(0f, 0f, -1f)
        assertEquals(4.86f, Geo.raySphere(o, d, Vec3(0f, 1.62f, -5f), 0.14f), 1e-3f)
        assertEquals(4.72f, Geo.rayCylinder(Vec3(0f, 1f, 0f), d, 0f, -5f, 0.28f, 0f, 1.45f), 1e-3f)
        assertEquals(-1f, Geo.rayCylinder(Vec3(0f, 2f, 0f), d, 0f, -5f, 0.28f, 0f, 1.45f), 1e-3f)
    }

    @Test fun headshotKillsAndArmorReducesDamage() {
        val g = KonterGame(empty(), roundsToWin = 3, rnd = Random(1))
        val me = g.add(Actor("me", "Men", Team.CT, false))
        val enemy = g.add(Actor("e", "Dushman", Team.T, false)).also { it.remote = true }
        live(g)
        me.x = 0f; me.z = 0f; enemy.x = 0f; enemy.z = -6f
        me.primary = Gun.RIFLE; me.give(Gun.RIFLE); me.current = Gun.RIFLE
        enemy.armor = 100; enemy.hp = 100
        // Ko'krakka: zirh bilan 34 → ~26 atrofida
        val body = g.fire("me", Vec3(0f, 1.1f, 0f), Vec3(0f, 0f, -1f))!!
        assertEquals(enemy, body.victim); assertFalse(body.head)
        assertTrue(enemy.hp in 70..80)
        g.update(0.2f)
        // Boshga: 34×4 → o'ldiradi
        val head = g.fire("me", Vec3(0f, 1.62f, 0f), Vec3(0f, 0f, -1f))!!
        assertTrue(head.head)
        assertFalse(enemy.alive)
        assertEquals(1, me.kills); assertEquals(1, me.headshots)
        assertTrue(g.events.any { it is KEvent.Kill && it.head })
    }

    @Test fun boxBlocksShotsAndSight() {
        val g = KonterGame(MapDef.YARD, rnd = Random(2))
        val a = Vec3(0f, 1.5f, -11f); val b = Vec3(0f, 1.5f, -16f)
        assertFalse(g.los(a, b))              // o'rta devor
        assertTrue(g.los(Vec3(0f, 2.5f, -11f), Vec3(0f, 2.5f, -16f)))
        // Spawnlar bir-birini to'g'ridan-to'g'ri ko'rmaydi (CS'dagidek: avval yurish kerak).
        for ((hx, hz) in MapDef.YARD.homeSpawns) for ((fx, fz) in MapDef.YARD.farSpawns)
            assertFalse("($hx,$hz)→($fx,$fz)", g.los(Vec3(hx, 1.55f, hz), Vec3(fx, 1.55f, fz)))
        val crouched = Actor("c", "c", Team.T, true).also { it.x = -8.75f; it.z = -14.8f; it.crouch = true }
        assertFalse(g.visible(Vec3(-8.75f, 1.5f, -10f), crouched))  // yashik ortida cho'kkan
        crouched.crouch = false
        assertTrue(g.visible(Vec3(-8.75f, 1.5f, -10f), crouched))   // tursa boshi ko'rinadi
    }

    @Test fun eliminationWinsRoundAndPaysMoney() {
        val g = KonterGame(empty(), roundsToWin = 2, rnd = Random(3))
        val me = g.add(Actor("me", "Men", Team.CT, false))
        val e = g.add(Actor("e", "E", Team.T, false)).also { it.remote = true }
        live(g)
        me.x = 0f; me.z = 0f; e.x = 0f; e.z = -4f
        repeat(10) { if (e.alive) { g.fire("me", Vec3(0f, 1.62f, 0f), Vec3(0f, 0f, -1f)); g.update(0.4f) } }
        assertFalse(e.alive)
        g.update(0.1f)
        assertEquals(1, g.scoreCT)
        assertTrue(g.events.any { it is KEvent.RoundEnd && it.winner == Team.CT })
        assertTrue(me.money >= 800 + 3250)
        assertEquals(KonterGame.Phase.POST, g.phase)
        repeat(60) { g.update(0.1f) }
        assertEquals(2, g.round)
        assertTrue(e.alive)
    }

    @Test fun bombPlantExplodeAndDefuse() {
        val g = KonterGame(empty(), rnd = Random(4))
        val t = g.add(Actor("t", "T", Team.T, false)).also { it.remote = true }
        val ct = g.add(Actor("ct", "CT", Team.CT, false)).also { it.remote = true }
        live(g)
        t.hasBomb = true
        val site = g.map.sites[0]
        t.x = site.x; t.z = site.z; ct.x = 0f; ct.z = 3f
        var p = 0f
        repeat(40) { if (p < 1f) p = g.plant("t", 0.1f) }
        assertEquals(1f, p, 0f)
        assertTrue(g.bombPlanted)
        // Zararsizlantirish: kalitsiz 7 s
        ct.x = g.bombX; ct.z = g.bombZ + 1f
        repeat(80) { g.defuse("ct", 0.1f); g.update(0.1f) }
        assertTrue(g.events.any { it is KEvent.RoundEnd && it.winner == Team.CT && it.reason.contains("zararsiz") })

        // Ikkinchi raund: portlash
        repeat(60) { g.update(0.1f) }
        while (g.phase == KonterGame.Phase.BUY) g.update(0.1f)
        t.hasBomb = true; t.x = site.x; t.z = site.z; ct.x = site.x + 2f; ct.z = site.z
        repeat(40) { g.plant("t", 0.1f) }
        g.events.clear()
        repeat(410) { g.update(0.1f) }
        assertTrue(g.events.any { it is KEvent.Explosion && it.big })
        assertFalse(ct.alive)
        assertEquals(1, g.scoreT)
    }

    @Test fun grenadeDamagesNearbyNotFar() {
        val g = KonterGame(empty(), rnd = Random(5))
        val me = g.add(Actor("me", "Men", Team.CT, false))
        val near = g.add(Actor("n", "N", Team.T, false)).also { it.remote = true }
        val far = g.add(Actor("f", "F", Team.T, false)).also { it.remote = true }
        live(g)
        // Avval qayerga tushishini aniqlaymiz (fizika tasodifiy emas).
        val probe = KonterGame(empty(), rnd = Random(5))
        probe.add(Actor("me", "Men", Team.CT, false)).grenades = 1
        live(probe)
        probe.actors["me"]!!.grenades = 1
        probe.throwGrenade("me", Vec3(0f, 1.5f, 0f), Vec3(0f, 0f, -1f))
        var boom: KEvent.Explosion? = null
        repeat(30) { probe.update(0.1f); if (boom == null) boom = probe.events.filterIsInstance<KEvent.Explosion>().firstOrNull() }
        val bx = boom!!.x; val bz = boom!!.z
        me.grenades = 1
        me.x = 0f; me.z = 0f; near.x = bx + 1.5f; near.z = bz; far.x = bx; far.z = bz - 8f
        assertTrue(g.throwGrenade("me", Vec3(0f, 1.5f, 0f), Vec3(0f, 0f, -1f)))
        repeat(30) { g.update(0.1f) }
        assertTrue("yaqindagi jon: ${near.hp}", near.hp < 100)
        assertEquals(100, far.hp)
    }

    @Test fun botsFightAndRoundsFinish() {
        // To'liq botlar o'yini: 3×3, raundlar oxirigacha yetadi, xatosiz.
        val g = KonterGame(MapDef.YARD, botLevel = 3, roundsToWin = 3, rnd = Random(6))
        g.fillBots(3)
        g.startMatch()
        var steps = 0
        while (g.phase != KonterGame.Phase.OVER && steps < 30 * 60 * 25) { g.update(1f / 30f); steps++ }
        assertEquals(KonterGame.Phase.OVER, g.phase)
        g.events.filterIsInstance<KEvent.RoundEnd>().forEach { println("    raund: ${it.winner} — ${it.reason}") }
        val kills = g.actors.values.sumOf { it.kills }
        assertTrue("o'ldirishlar: $kills", kills > 5)
        println("    Botlar o'yini: ${g.scoreT}:${g.scoreCT}, ${g.round} raund, ${steps / 30} s o'yin vaqti, $kills o'ldirish")
    }

    @Test fun botAccuracyDropsWithDistanceAndLevel() {
        fun rate(level: Int, dist: Float): Float {
            var hits = 0; var shots = 0
            repeat(40) { seed ->
                val g = KonterGame(empty(), botLevel = level, rnd = Random(seed))
                val me = g.add(Actor("me", "Men", Team.CT, false)).also { it.remote = true }
                val b = g.add(Actor("b", "B", Team.T, true))
                live(g)
                b.x = 0f; b.z = -dist; b.yaw = PI.toFloat(); me.x = 0f; me.z = 0f
                me.hp = 100000
                repeat(90) { g.update(1f / 30f); b.x = 0f; b.z = -dist }
                shots += g.events.count { it is KEvent.Shot && it.shooter == "b" }
                hits += g.events.count { it is KEvent.Damage && it.attacker == "b" }
            }
            return hits.toFloat() / shots.coerceAtLeast(1)
        }
        val nearHard = rate(3, 5f); val farHard = rate(3, 30f); val nearEasy = rate(1, 5f)
        println("    Bot aniqligi: qiyin 5m ${"%.2f".format(nearHard)}, qiyin 30m ${"%.2f".format(farHard)}, oson 5m ${"%.2f".format(nearEasy)}")
        assertTrue(nearHard > farHard); assertTrue(nearHard > nearEasy)
        assertTrue(nearHard < 0.8f)  // adolatli: har o'q tegmaydi
    }

    @Test fun navigationGoesAroundBoxes() {
        val g = KonterGame(MapDef.YARD)
        val path = g.nav.path(0f, -11f, 0f, -16f)
        assertTrue(path.size >= 2)
        for ((x, z) in path) assertFalse("($x,$z)", g.map.blocked(x, z, 0.1f))
    }

    @Test fun snapshotAndEventsRoundTrip() {
        val host = KonterGame(MapDef.YARD, rnd = Random(7))
        host.add(Actor("me", "Men", Team.CT, false))
        host.add(Actor("you", "Sen", Team.T, false)).also { it.remote = true; it.marker = Marker.RED }
        host.fillBots(2)
        host.startMatch()
        val client = KonterGame(MapDef.YARD, authority = false)
        client.add(Actor("you", "Sen", Team.T, false))
        client.applySnapshot(host.snapshot(), "you")
        assertEquals(host.actors.keys, client.actors.keys)
        assertEquals(host.phase, client.phase)
        assertEquals(Marker.RED, client.actors["you"]!!.marker)
        assertEquals(host.actors["bot0"]!!.x, client.actors["bot0"]!!.x, 0.01f)
        val ev = listOf(KEvent.Kill("a", "b", "Avtomat", true), KEvent.Explosion(1f, 2f, true), KEvent.RoundEnd(Team.T, "Bomba portladi"), KEvent.BombPlanted)
        assertEquals(ev, client.decodeEvents(host.encodeEvents(ev)))
    }

    @Test fun buyRules() {
        val g = KonterGame(empty())
        val me = g.add(Actor("me", "Men", Team.T, false))
        g.startMatch()
        assertNotNull(g.buy("me", KonterGame.Item.RIFLE))     // 800 yetmaydi
        assertNull(g.buy("me", KonterGame.Item.ARMOR))
        assertEquals(150, me.money)
        assertNotNull(g.buy("me", KonterGame.Item.KIT))       // hujumchiga kalit yo'q
        me.money = 5000
        assertNull(g.buy("me", KonterGame.Item.RIFLE))
        assertEquals(Gun.RIFLE, me.current); assertEquals(30, me.ammo())
    }

    @Test fun stepDetectorCountsWalking() {
        val d = StepDetector()
        var steps = 0
        val rnd = Random(8)
        // 20 qadam, 1.8 qadam/s, vertikal tebranish ±2.5 m/s² + shovqin.
        val hz = 50; val total = (20 / 1.8f * hz).toInt()
        for (i in 0 until total + hz) {
            val tt = i.toFloat() / hz
            val walk = if (i < total) 2.5f * sin(2 * PI.toFloat() * 1.8f * tt) else 0f
            if (d.add(0.3f, 9.81f + walk + (rnd.nextFloat() - 0.5f) * 0.6f, 0.2f, (tt * 1000).toLong())) steps++
        }
        assertTrue("qadamlar: $steps", abs(steps - 20) <= 1)
        // Qo'lni silkitish (kichik) — qadam emas.
        val d2 = StepDetector()
        var false2 = 0
        for (i in 0 until 500) { val tt = i / 50f; if (d2.add(0f, 9.81f + 0.6f * sin(2 * PI.toFloat() * 3f * tt), 0f, (tt * 1000).toLong())) false2++ }
        assertEquals(0, false2)
    }

    @Test fun markerColors() {
        assertEquals(Marker.RED, Marker.classify(210, 40, 45))
        assertEquals(Marker.BLUE, Marker.classify(30, 80, 200))
        assertEquals(Marker.GREEN, Marker.classify(40, 160, 60))
        assertEquals(Marker.YELLOW, Marker.classify(230, 200, 40))
        assertNull(Marker.classify(200, 200, 200))
        assertNull(Marker.classify(20, 20, 25))
    }
}

class AnchorTest {
    @org.junit.Test fun realPoseMapsToSpawnAndWalksForward() {
        val a = uz.m1.v5.kernel.konter.Anchor(scale = 3f)
        // Real: odam sharqqa qaragan (yaw = −π/2), o'yinda uzoq spawn'da +Z ga (yaw π) qarashi kerak.
        val realYaw = (-Math.PI / 2).toFloat()
        a.reset(Vec3(5f, 1.4f, 5f), realYaw, 0f, -23f, Math.PI.toFloat())
        val p0 = a.pos(Vec3(5f, 1.4f, 5f), true)
        org.junit.Assert.assertEquals(0f, p0.x, 1e-4f); org.junit.Assert.assertEquals(-23f, p0.z, 1e-4f)
        org.junit.Assert.assertEquals(1.45f, p0.y, 1e-4f)
        // Real 1 m oldinga (sharqqa, +x) → o'yinda 3 m +Z ga.
        val p1 = a.pos(Vec3(6f, 1.4f, 5f), true)
        org.junit.Assert.assertEquals(0f, p1.x, 1e-3f); org.junit.Assert.assertEquals(-20f, p1.z, 1e-3f)
        // Kamera ham o'yinda +Z ga qaraydi.
        val axes = uz.m1.v5.kernel.konter.Axes(Vec3(0f, 0f, 1f), Vec3(0f, 1f, 0f), Vec3(-1f, 0f, 0f))  // oldinga = +x
        val v = a.view(axes, p1)
        val f = uz.m1.v5.kernel.konter.Mat.cameraForward(v)
        org.junit.Assert.assertEquals(0f, f.x, 1e-4f); org.junit.Assert.assertEquals(1f, f.z, 1e-4f)
        val cp = uz.m1.v5.kernel.konter.Mat.cameraPos(v)
        org.junit.Assert.assertEquals(-20f, cp.z, 1e-3f)
    }

    @org.junit.Test fun sensorAxesMatchOldFunction() {
        val r = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        val ax = uz.m1.v5.kernel.konter.Axes.fromSensor(r)
        org.junit.Assert.assertEquals(-1f, ax.forward.z, 1e-4f)
        org.junit.Assert.assertEquals(1f, ax.up.y, 1e-4f)
    }
}

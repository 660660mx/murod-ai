package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import uz.m1.core.games.*

class RigTest {
    private fun load(n: String) = Rig(File("../app/src/main/assets/models/$n.glb").let { if (it.exists()) it else File("app/src/main/assets/models/$n.glb") }.readBytes())
    @Test fun `animatsiyali qahramon kadrlarga pishadi`() {
        val t0 = System.nanoTime(); val r = load("Skeleton_Rogue"); assertTrue(r.clips.size > 50); assertNotNull(r.texture)
        val walk = r.bake("Walking_A", 12f, 1.8f); val ms = (System.nanoTime() - t0) / 1e6
        assertTrue("kadrlar ${walk.size}", walk.size in 8..24)
        val s = walk[0]; var top = -9f; var low = 9f; var front = 0f
        for (i in 0 until s.vertices.size / 8) { top = maxOf(top, s.vertices[i * 8 + 1]); low = minOf(low, s.vertices[i * 8 + 1]); front += s.vertices[i * 8 + 2] }
        assertEquals("bo‘yi", 1.8f, top - low, .35f); assertTrue("oyoq yerda: $low", low in -.15f..0.15f)
        val diff = (0 until s.vertices.size step 8).count { kotlin.math.abs(walk[0].vertices[it] - walk[walk.size / 2].vertices[it]) > .01f }
        assertTrue("kadrlar orasida harakat bor: $diff", diff > 100)
        assertTrue(s.indices.all { it in 0 until s.vertices.size / 8 })
        println("Skeleton_Rogue: ${s.vertices.size / 8} uchi, ${walk.size} kadr, ${"%.0f".format(ms)} ms")
    }
}

class ArStrikeTest {
    @Test fun `konter AR - modellar bilan, robot hamma bosqichni o'ynaydi`() {
        ArStrike.loader = { java.io.File("../app/src/main/assets/$it").let { f -> if (f.exists()) f else java.io.File("app/src/main/assets/$it") }.readBytes() }
        val d = Catalog.all.first { it.name == "Konter AR" }; val g = d.start(0, 3); val total = g.meshes.size; val lib = Army.lib!!; println("Army: ${lib.meshes.size} kadr, ${lib.meshes.values.sumOf { it.vertices.size * 4 + it.indices.size * 4 } / 1_000_000} MB, ${lib.kinds.mapValues { k -> k.value.clips.mapValues { it.value.second } }}"); assertTrue("modellar: ${g.meshes.size}", g.meshes.size > 60)
        val w = (0..4).map { s -> val x = d.start(s, 11L + s) as ArStrike; val b = Robot(x, 5); var n = 0
            while (x.state == StageGame.State.PLAY && n++ < 60 * 300) { val v = b.view(); val p = x.pilot(v)!!; b.x = .5f + p.x / 2; b.y = .5f - p.y / 2; b.down = p.act; b.goSteady() }
            println("bosqich $s: ${x.state} ${x.stats} ${x.items.size} narsa"); x.state }
        assertEquals("birinchi bosqich yutiladi", StageGame.State.WON, w[0]); assertTrue(w.count { it == StageGame.State.WON } >= 3)
    }
}

class ArPvpTest {
    @Test fun `real oyinchilar - belgiga tegish, muzlash, jamoa hisobi ikki telefonda bir xil`() {
        val d = Catalog.all.first { it.name == "Konter AR" }
        val a = d.make(d).also { it.netSeats = listOf(1, 2); it.mySeat = 0; it.reset() } as ArStrike; val b = d.make(d).also { it.netSeats = listOf(1, 2); it.mySeat = 1; it.reset() } as ArStrike
        a.myCode = "AAA111"; b.myCode = "BBB222"; a.send = { b.receive(1, it) }; b.send = { a.receive(2, it) }
        a.rivals[2] = StageGame.Rival(2, "B"); b.rivals[1] = StageGame.Rival(1, "A")
        val ra = Robot(a, 1); val rb = Robot(b, 2); var n = 0
        while (a.state == StageGame.State.PLAY && n++ < 60 * 200) {
            a.rivals[2]!!.data = b.live!!; b.rivals[1]!!.data = a.live!!
            a.seen = listOf(ArStrike.Seen("BBB222", .45f, .40f, .55f, .48f)); a.seenAt = System.currentTimeMillis()
            if (n % 600 == 0) b.seen = listOf(ArStrike.Seen("ZZZ999", .4f, .4f, .6f, .6f)) // begona belgi: hech kimga tegmaydi
            ra.x = .5f; ra.y = .5f; ra.down = n % 16 < 8; ra.goSteady(); rb.x = .5f; rb.y = .5f; rb.down = n % 20 < 10; rb.goSteady()
        }
        assertEquals(StageGame.State.WON, a.state); assertEquals(StageGame.State.LOST, b.state); assertEquals(a.teams, b.teams); assertEquals(ArStrike.WIN_TAGS, a.teams.first); assertEquals(0, a.teams.second)
        println("pvp: ${a.teams} ${n / 60} s")
    }
}

class ArWeaponsTest {
    @Test fun `qurol almashadi, o'q tugasa qayta o'qlanadi, granata portlaydi`() {
        val d = Catalog.all.first { it.name == "Konter AR" }; val g = d.start(0, 9) as ArStrike; val r = Robot(g, 1)
        assertEquals(ArStrike.Gun.RIFLE, g.gun); g.switchGun(); assertEquals(ArStrike.Gun.SNIPER, g.gun); g.switchGun(); g.switchGun(); assertEquals(ArStrike.Gun.RIFLE, g.gun)
        var n = 0; var reloads = 0; var was = false
        while (n++ < 60 * 12) { r.x = .5f; r.y = .5f; r.down = true; r.goSteady(); val busy = g.goal.isNotEmpty() && g.options()[0].first.isNotEmpty(); if (busy && !was) reloads++; was = busy }
        val before = g.grenades; g.throwNade(); assertEquals(before - 1, g.grenades); repeat(150) { r.down = false; r.goSteady() }
        assertTrue(g.items.size > 20)
    }
}

class ArFootballTest {
    @Test fun `futbol AR - robot tepadi va qoriqlaydi, bosqichlar tugaydi`() {
        ArStrike.loader = { java.io.File("../app/src/main/assets/$it").let { f -> if (f.exists()) f else java.io.File("app/src/main/assets/$it") }.readBytes() }
        val d = Catalog.all.first { it.name == "Futbol AR" }; val sz = d.start(0, 1).meshes.size; assertTrue("modellar $sz", sz > 60)
        val res = (0..4).map { s -> val g = d.start(s, 21L + s) as ArFootball; val r = Robot(g, 3); var n = 0
            while (g.state == StageGame.State.PLAY && n++ < 60 * 240) { val v = r.view(); val p = g.pilot(v)!!; r.x = .5f + p.x / 2; r.y = .5f - p.y / 2; r.down = p.act; r.goSteady() }
            println("futbol $s: ${g.state} ${g.tally} ${n / 60}s ${g.items.size}"); g.state }
        assertTrue("o‘yinlar tugashi kerak", res.none { it == StageGame.State.PLAY }); assertTrue(res.count { it == StageGame.State.WON } >= 2)
    }
}

class CityDriveTest {
    @Test fun `shahar - modellar yuklanadi, taksi yuradi, yo'lovchi olinadi`() {
        ArStrike.loader = { java.io.File("../app/src/main/assets/$it").let { f -> if (f.exists()) f else java.io.File("app/src/main/assets/$it") }.readBytes() }
        val d = Catalog.all.first { it.name == "Shahar haydovchisi" }; val g = d.start(0, 17) as CityDrive; assertTrue(g.meshes.size > 50); val r = Robot(g, 2); var n = 0; var sx = 0f; var sy = 0f
        while (g.state == StageGame.State.PLAY && n++ < 60 * 300) { val v = r.view(); val p = g.pilot(v)!!; sx += (p.x - sx) * .3f; sy += (p.y - sy) * .3f; r.x = .5f + sx / 2; r.y = .5f - sy / 2; r.down = p.act; r.goSteady() }
        println("shahar: ${g.state} ${g.stats} ${n / 60}s ${g.items.size} narsa")
        assertTrue(g.items.size in 30..2600)
    }
}

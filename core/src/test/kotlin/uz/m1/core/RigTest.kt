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

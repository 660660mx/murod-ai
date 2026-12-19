package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*
import kotlin.random.Random

/** Robot o'yinchi: qo'lni tasodifiy, ammo silliq yuritadi va vaqti-vaqti bilan chimchilaydi. */
class Robot(val g: StageGame, seed: Long, val w: Float = 1080f, val h: Float = 2100f) {
    private val r = Random(seed); var x = .5f; var y = .5f; private var tx = .5f; private var ty = .5f; private var next = 0f; var down = false; private var ox = .5f; private var oy = .5f; var now = 0L
    fun view(): View3 { val f = minOf(maxOf(w, h) / 2 / .465f, w / 2 / g.needWide, h / 2 / g.needTall); return View3(w, h, 2 * kotlin.math.atan(h / 2 / f), g.camera) }
    private var was = false
    /** x, y va down tashqaridan berilgan holda bitta kadr. */
    fun goSteady(dt: Float = 1 / 60f) { now += (dt * 1000).toLong(); val v = view(); val ray = v.ray(x * w, y * h); g.update(GameInput(listOf(Pointer(-1, ray.at(1f), ray, down, down && !was, was && !down, ZERO, Quat.IDENTITY, null, null)), v, dt, now)); was = down }
    fun go(dt: Float = 1 / 60f) {
        next -= dt; if (next <= 0) { next = .15f + r.nextFloat() * .5f; tx = .1f + r.nextFloat() * .8f; ty = .12f + r.nextFloat() * .76f }; x += (tx - x) * .25f; y += (ty - y) * .25f
        val was = down; down = if (down) r.nextInt(14) != 0 else r.nextInt(9) == 0; now += (dt * 1000).toLong(); val v = view(); val ray = v.ray(x * w, y * h)
        g.update(GameInput(listOf(Pointer(-1, ray.at(1f), ray, down, down && !was, was && !down, Vec3((x - ox) / dt, (oy - y) / dt, 0f), Quat.IDENTITY, null, null)), v, dt, now)); ox = x; oy = y
    }
}

class CatalogTest {
    @Test fun `oyinlar, har birida besh bosqich va toliq malumot`() {
        assertEquals(10, Catalog.all.size); assertEquals((1..10).toSet(), Catalog.all.map { it.id }.toSet()); assertEquals(10, Catalog.all.map { it.name }.toSet().size)
        for (d in Catalog.all) { assertEquals(d.name, 5, d.stages.size); assertTrue(d.about.length > 10 && d.control.length > 20 && d.rules.length > 8); for (s in listOf(d.name, d.about, d.rules, d.control) + d.stages) assertFalse("${d.name}: $s", s.contains("'")) }
        assertTrue(Catalog.find("shaxmat").any { it.id == 1 }); assertTrue(Catalog.find("matematika").any { it.id == 7 }); assertEquals(3, Catalog.find("", Genre.SHOOTER).size)
    }
    /** Maqsadga qarab o'ynaydigan robot: har bosqichni haqiqatan yutish mumkinligini ko'rsatadi. */
    private fun smart(d: GameDef, stage: Int, seed: Long, sloppy: Float): StageGame {
        val g = d.start(stage, seed); val b = Robot(g, seed); var now = 0L; var down = false; var hit = 0; val r = Random(seed); var x = 0f; var y = 0f; var n = 0
        while (n++ < 60 * 420 && g.state == StageGame.State.PLAY) { now += 16; val v = b.view(); val p = g.pilot(v)!!; x += (p.x + (r.nextFloat() - .5f) * sloppy - x) * .30f; y += (p.y + (r.nextFloat() - .5f) * sloppy - y) * .30f; hit = if (hit > 0) hit - 1 else if (p.strike && r.nextInt(10) == 0) 3 else 0; val was = down; down = p.act || hit > 0; val ray = v.ray((x / 2 + .5f) * v.width, (.5f - y / 2) * v.height)
            g.update(GameInput(listOf(Pointer(-1, ray.at(1f), ray, down, down && !was, was && !down, ZERO, Quat.IDENTITY, null, null)), v, 1 / 60f, now)) }
        return g
    }
    @Test fun `oyinlarni yutish mumkin - birinchi bosqich oson, oxirgisi qiyinroq`() {
        for (d in Catalog.all.filter { it.start().pilot(View3(1080f, 2100f, 1.2f, Pose.IDENTITY)) != null }) { val w = List(5) { s -> (1L..4L).count { smart(d, s, it * 17, .25f).state == StageGame.State.WON } }; println("%3d %-24s %s".format(d.id, d.name, w)); if (w[0] < 3 || w.sum() < 8) bad += "${d.id} ${d.name} $w" }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
    private val bad = ArrayList<String>()
    private fun run(range: IntRange) {
        for (d in Catalog.all.filter { it.id in range }) for (s in 0..4) {
            val g = d.start(s, 1000L + s); val r = Robot(g, s * 31L + d.id, if (s % 2 == 0) 1080f else 2200f, if (s % 2 == 0) 2100f else 1000f); var most = 0; var t = 0L; var n = 0; val lost = HashSet<String>()
            try { while (n < 60 * 40 && g.state == StageGame.State.PLAY) { if (n % 20 == 0 && g is Turns<*>) g.auto(); val a = System.nanoTime(); r.go(); t += System.nanoTime() - a; n++; most = maxOf(most, g.items.size); if (n % 50 == 1) for (i in g.items) { assertTrue("${d.name} $s: ${g.meshes.size}", i.mesh in g.meshes); for (k in i.matrix) assertTrue("${d.name} $s matritsa", k.isFinite()) } } } catch (e: Throwable) { throw AssertionError("${d.id} ${d.name} ${s + 1}-bosqich: $e", e) }
            repeat(5) { r.go() }; assertTrue("${d.name}: narsa $most", most in 20..2600); for (c in g.status + g.score) if (c.isLetterOrDigit() && Glyphs.of(c.toString()) < 0) lost += c.toString()
            if (s == 4) println("%3d %-26s %5d narsa  %.2f ms  %s %d ochko".format(d.id, d.name, most, t / 1e6 / n, g.state, g.points))
        }
    }
    @Test fun `hamma oyinlar tasodifiy qolda buzilmaydi`() = run(1..10)
}

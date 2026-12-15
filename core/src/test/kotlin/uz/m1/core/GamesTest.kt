package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*
import kotlin.math.abs
import kotlin.random.Random

class GamesTest {
    private var now = 0L
    private fun view(g: Game) = View3(1080f, 2100f, 1.2f, g.camera)
    /** Ekran barmog'i: dunyo nuqtasi ustida. */
    private fun ptr(g: Game, at: Vec3, down: Boolean, pressed: Boolean = false, click: Boolean = false, id: Int = -1): Pointer { val r = Ray(g.camera.pos, (at - g.camera.pos).normalized()); return Pointer(id, at, r, down, pressed, !down, ZERO, Quat.IDENTITY, null, null, if (click) r else null) }
    private fun Game.go(vararg p: Pointer, dt: Float = 1 / 60f, n: Int = 1) = repeat(n) { now += (dt * 1000).toLong(); update(GameInput(p.toList(), view(this), dt, now)) }

    @Test fun `shaxmat qoidalari - yurishlar soni`() {
        assertEquals(20L, ChessState().perft(1)); assertEquals(8902L, ChessState().perft(3)); assertEquals(197281L, ChessState().perft(4))
        val k = ChessState.fen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -")
        assertEquals(48L, k.perft(1)); assertEquals(2039L, k.perft(2)); assertEquals(97862L, k.perft(3))
        assertEquals(43238L, ChessState.fen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -").perft(4))
        assertEquals(9467L, ChessState.fen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -").perft(3))
    }
    @Test fun `shaxmat kompyuteri mot qoyadi va tekin farzinni oladi`() {
        val m = ChessState.fen("6k1/5ppp/8/8/8/8/8/R6K w - -"); for (l in 1..2) assertEquals(56, m.best(l)!!.to)
        assertEquals(35, ChessState.fen("4k3/8/8/3q4/4P3/8/8/4K3 w - -").best(1)!!.to)
    }
    @Test fun `shaxmatda dona bilan yurish va javob`() {
        val g = Chess(); val from = Vec3(.5f * .031f, .012f, 2.5f * .031f); val to = Vec3(.5f * .031f, 0f, .5f * .031f)
        g.go(ptr(g, from, true, true)); g.go(ptr(g, (from + to) * .5f, true)); g.go(ptr(g, to, true)); g.go(ptr(g, to, false)); g.go()
        assertEquals(1, g.state.b[28]); assertTrue(g.state.white); assertEquals(31, g.state.b.count { it == 0 }.let { if (it in 31..33) 31 else it })
        val h = Chess(); h.go(ptr(h, from, false, click = true)); h.go(ptr(h, to, false, click = true)); assertEquals("masofadan bosib yurish", 1, h.state.b[28])
    }
    @Test fun `shashka - majburiy urish, damka, oyin tugaydi`() {
        val s = CheckersState(IntArray(64)); s.b[0] = 1; s.b[9] = -1; s.b[27] = -1; s.b[63] = -1
        val m = s.moves(); assertEquals(1, m.size); assertEquals(listOf(0, 18, 36), m[0].path); assertEquals(2, m[0].taken.size)
        val k = CheckersState(IntArray(64)); k.b[0] = 2; k.b[27] = -1; assertEquals(4, k.moves().size)
        for (seed in 0..5) { var g = CheckersState(); var n = 0; val r = Random(seed); while (n < 300) { val x = g.best(if (n % 2 == 0) 1 else 0, r) ?: break; g = g.play(x); n++ }; assertTrue(g.b.all { abs(it) <= 2 }); if (n < 300) assertTrue(g.moves().isEmpty()) }
    }
    @Test fun `rubik - aralashtirish va yechish`() {
        val g = Rubik(); assertTrue(g.solved()); val r = Random(1)
        repeat(40) { g.apply(r.nextInt(3), r.nextInt(3) - 1, if (r.nextBoolean()) 1 else -1) }; assertFalse(g.solved())
        g.options().first { it.first == "O‘zi yechsin" }.second(); g.go(n = 1200); assertTrue(g.solved())
        // Oddiy burish: bitta qatlam, to'rt marta — joyiga qaytadi.
        repeat(4) { g.apply(0, 1, 1) }; assertTrue(g.solved()); g.apply(1, 1, 1); assertFalse(g.solved())
    }
    @Test fun `rubik - barmoq bilan qatlam buriladi`() {
        val g = Rubik(); val o = Quat.axis(Vec3(1f, 0f, 0f), .5f) * Quat.axis(Vec3(0f, 1f, 0f), -.65f); val a = o.rotate(Vec3(.030f, .030f, .045f)); val b = o.rotate(Vec3(-.035f, .030f, .045f))
        g.go(ptr(g, a, true, true)); for (k in 1..20) g.go(ptr(g, lerp(a, b, k / 20f), true)); g.go(ptr(g, b, false)); g.go(n = 60)
        assertEquals(1, g.log.size); assertEquals(1, g.log[0].first); assertEquals(1, g.log[0].second)
    }
    @Test fun `bouling hisobi va kegli yiqiladi`() {
        val g = Bowling(); fun t(vararg r: Int): Int { g.rolls.clear(); g.rolls += r.toList(); return g.total() }
        assertEquals(300, t(*IntArray(12) { 10 })); assertTrue(g.over()); assertEquals(150, t(*IntArray(21) { 5 })); assertEquals(90, t(*IntArray(20) { if (it % 2 == 0) 9 else 0 })); assertTrue(g.over()); assertEquals(28, t(10, 5, 4)); assertFalse(g.over())
        val b = Bowling(); b.go(n = 60); assertTrue("keglilar o'zi yiqilmaydi: ${b.status}", b.rolls.isEmpty())
        b.go(ptr(b, Vec3(0f, .042f, .16f), true, true)); for (k in 0..8) b.go(ptr(b, Vec3(0f, .045f, .30f), true)); for (k in 0..10) b.go(ptr(b, Vec3(0f, .045f, .30f - k * .022f), true)); b.go(ptr(b, Vec3(0f, .045f, .05f), false)); b.go(n = 420)
        assertEquals(1, b.rolls.size); assertTrue("yiqildi ${b.rolls}", b.rolls[0] >= 5)
    }
    @Test fun `basketbol - yaxshi otilgan top halqaga tushadi`() {
        var made = 0
        for (k in 0..9) { val g = Basketball(); val a = Vec3(0f, .12f, .16f); g.go(ptr(g, a, true, true)); for (j in 0..7) g.go(ptr(g, a + Vec3(0f, -.02f, 0f), true)); for (j in 1..7) g.go(ptr(g, a + Vec3((k - 5) * .0004f * j, j * .017f - .02f, -j * .016f), true)); g.go(ptr(g, a + Vec3(0f, .10f, -.11f), false)); g.go(n = 170); if (!g.score.startsWith("0")) made++ }
        assertTrue("$made / 10", made >= 5)
    }
    @Test fun `stol tennisi - raketka qaytaradi, ochko yuriladi`() {
        val g = TableTennis(); var rally = 0; var top = 0
        repeat(60 * 40) { val b = g.items.firstOrNull { it.mesh == 1 }?.matrix; val x = b?.get(12) ?: 0f; val y = b?.get(13) ?: .07f; g.go(ptr(g, Vec3(x, y, .19f), true)); if ("zarba" in g.status) { rally = g.status.substringBefore(" ").toInt(); top = maxOf(top, rally) } }
        assertTrue("eng uzun o'yin $top", top >= 4); assertTrue(g.score != "0 : 0")
    }
    @Test fun `beshtosh - otish, terish, ilish`() {
        var ok = false
        for (seed in 0..4) { val g = FiveStones(); g.go(); val st = g.items.map { Vec3(it.matrix[12], it.matrix[13], it.matrix[14]) }; val a = st[0]
            g.go(ptr(g, a, true, true)); for (k in 0..20) g.go(ptr(g, Vec3(0f, .05f, -.01f), true)); for (k in 1..5) g.go(ptr(g, Vec3(0f, .05f + k * .02f, -.01f), true)); g.go(ptr(g, Vec3(0f, .16f, -.01f), false)); g.go(n = 6)
            g.go(ptr(g, st[1], true, true)); for (k in 0..80) { val s = g.items[0].matrix; g.go(ptr(g, Vec3(s[12], s[13], s[14]), false)) }; if (g.score.startsWith("10")) ok = true }
        assertTrue(ok)
    }
    @Test fun `tosh qaychi qogoz shakllari`() {
        val g = RockPaperScissors(); fun c(v: List<Float>) = HandPoser.points(curl = v).let { p -> List(5) { HandMath.curl(p, it) } }
        assertEquals(0, g.read(c(HandPoser.FIST))); assertEquals(1, g.read(c(List(5) { .04f }))); assertEquals(2, g.read(c(listOf(.8f, .04f, .04f, .95f, .95f))))
    }
    @Test fun `pianino - barmoq bitta nota beradi`() {
        val g = Piano(); g.go(ptr(g, Vec3(-6.5f * .0182f, .01f, .04f), true, true)); g.go(ptr(g, Vec3(-6.5f * .0182f, .01f, .04f), true), n = 5); assertEquals(listOf(60), g.notes.toList())
        val k = Piano(); fun hand(y: Float): Pointer { val p = HandPoser.points(); val at = Vec3(-2.5f * .0182f, y, .04f); val w = p.map { it - p[8] + at }.mapIndexed { i, v -> if (i == 8) v else v + Vec3(0f, .1f, 0f) }; val h = SpaceHand(1, Side.RIGHT, w, Pose.IDENTITY, List(5) { 0f }, 1f, .4f, DepthSource.ESTIMATED, Mat4.identity(), 0, 0); return Pointer(1, at, Ray(k.camera.pos, at), false, false, false, ZERO, Quat.IDENTITY, h, null) }
        for (j in 0..20) k.go(hand(.04f - j * .0014f)); assertEquals(listOf(67), k.notes.toList())
    }
    @Test fun `mashina tartib bilan yuradi va rulga bosim`() {
        val g = Driving(); fun at(v: Vec3) = g.camera.pos + v - Vec3(-.075f, .055f, 0f)
        val belt = Vec3(.020f, -.190f, -.285f); val start = Vec3(.047f, -.108f, -.420f); val hand = Vec3(.060f, -.155f, -.335f); fun gearAt(k: Int) = Vec3(.125f, -.125f, -.355f + k * .017f)
        fun click(v: Vec3) = g.go(ptr(g, v, false, click = true))
        click(belt); assertTrue(g.belt); click(start); assertTrue(g.on); g.pedalGas = 1f; g.go(n = 60); assertEquals("uzatmasiz yurmaydi", 0f, g.speed, .01f)
        click(gearAt(0)); assertEquals('D', g.gear); g.go(n = 30); assertEquals("qo'l tormozi ushlaydi", 0f, g.speed, .01f); click(hand); assertFalse(g.hand); g.go(n = 150); assertTrue("${g.speed}", g.speed in 4f..14f)
        // Rulni o'ngga (soat strelkasi bo'yicha) burish.
        val c = Vec3(-.075f, -.115f, -.345f); val q = Quat.axis(Vec3(1f, 0f, 0f), rad(-24f)); fun rim(a: Float) = c + q.rotate(Vec3(kotlin.math.cos(a) * .075f, kotlin.math.sin(a) * .075f, 0f))
        g.go(ptr(g, rim(2.6f), true, true)); for (k in 0..10) g.go(ptr(g, rim(2.6f - k * .06f), true)); assertTrue("${g.steer}", g.steer > .4f)
        g.pedalGas = 0f; g.pedalBrake = 1f; g.go(n = 240); assertEquals(0f, g.speed, .01f); assertTrue(at(belt).isFinite)
    }
    @Test fun `hamma oyin tasodifiy harakatda buzilmaydi`() {
        for ((name, make) in Games.all) { val g = make(); val r = Random(9); var down = false; var pos = ZERO; var most = 0
            repeat(1500) { n -> val was = down; if (r.nextInt(12) == 0) down = !down; pos = Vec3(r.nextFloat() * .5f - .25f, r.nextFloat() * .4f - .1f, -r.nextFloat() * .3f)
                val h = SpaceHand(1, Side.RIGHT, HandPoser.points(curl = if (n / 50 % 2 == 0) HandPoser.FIST else List(5) { .05f }, pose = Pose(pos)), Pose(pos), List(5) { if (n / 50 % 2 == 0) .9f else .05f }, 1f, .4f, DepthSource.ESTIMATED, Mat4.identity(), now, 0)
                val ray = Ray(g.camera.pos, (pos - g.camera.pos).normalized()); now += 16
                g.update(GameInput(listOf(Pointer(1, pos, ray, down, down && !was, !down && was, Vec3(0f, .3f, -.3f), Quat.IDENTITY, h, null, if (r.nextInt(20) == 0) ray else null)), view(g), .016f, now)); most = maxOf(most, g.items.size)
                if (n % 300 == 299) g.options().forEach { it.second() } ; assertTrue(name, g.items.all { i -> i.mesh in g.meshes && i.matrix.all { it.isFinite() } }); g.sounds.clear(); g.notes.clear() }
            assertTrue("$name: $most", most in 1..420); g.reset() }
    }
    private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
}

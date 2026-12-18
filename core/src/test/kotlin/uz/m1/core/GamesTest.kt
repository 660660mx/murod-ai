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
    @Test fun `stol tennisi - raketka qaytaradi, ochko yuriladi`() {
        val g = TableTennis(); g.options()[0].second(); g.options()[0].second(); var rally = 0; var top = 0
        repeat(60 * 40) { val b = g.items.firstOrNull { it.mesh == 1 }?.matrix; val x = b?.get(12) ?: 0f; val y = b?.get(13) ?: .07f; g.go(ptr(g, Vec3(x, y, .19f), true)); if ("zarba" in g.status) { rally = g.status.substringBefore(" ").toInt(); top = maxOf(top, rally) } }
        assertTrue("eng uzun o'yin $top", top >= 4); assertTrue(g.score != "0 : 0")
    }
    @Test fun `pianino - barmoq bitta nota beradi`() {
        val g = Piano(); g.go(ptr(g, Vec3(-6.5f * .0182f, .01f, .04f), true, true)); g.go(ptr(g, Vec3(-6.5f * .0182f, .01f, .04f), true), n = 5); assertEquals(listOf(60), g.notes.toList())
        val k = Piano(); fun hand(y: Float): Pointer { val p = HandPoser.points(); val at = Vec3(-2.5f * .0182f, y, .04f); val w = p.map { it - p[8] + at }.mapIndexed { i, v -> if (i == 8) v else v + Vec3(0f, .1f, 0f) }; val h = SpaceHand(1, Side.RIGHT, w, Pose.IDENTITY, List(5) { 0f }, 1f, .4f, DepthSource.ESTIMATED, Mat4.identity(), 0, 0); return Pointer(1, at, Ray(k.camera.pos, at), false, false, false, ZERO, Quat.IDENTITY, h, null) }
        for (j in 0..20) k.go(hand(.04f - j * .0014f)); assertEquals(listOf(67), k.notes.toList())
    }
    /** Rul atrofidagi qo'l; [x], [y] — rul radiusida. */
    @Test fun `hamma oyin tasodifiy harakatda buzilmaydi`() {
        for ((name, make) in Games.all) { val g = make(); val r = Random(9); var down = false; var pos = ZERO; var most = 0
            repeat(1500) { n -> val was = down; if (r.nextInt(12) == 0) down = !down; pos = Vec3(r.nextFloat() * .5f - .25f, r.nextFloat() * .4f - .1f, -r.nextFloat() * .3f)
                val h = SpaceHand(1, Side.RIGHT, HandPoser.points(curl = if (n / 50 % 2 == 0) HandPoser.FIST else List(5) { .05f }, pose = Pose(pos)), Pose(pos), List(5) { if (n / 50 % 2 == 0) .9f else .05f }, 1f, .4f, DepthSource.ESTIMATED, Mat4.identity(), now, 0)
                val ray = Ray(g.camera.pos, (pos - g.camera.pos).normalized()); now += 16
                g.update(GameInput(listOf(Pointer(1, pos, ray, down, down && !was, !down && was, Vec3(0f, .3f, -.3f), Quat.IDENTITY, h, null, if (r.nextInt(20) == 0) ray else null)), view(g), .016f, now)); most = maxOf(most, g.items.size)
                if (n % 300 == 299) g.options().forEach { it.second() } ; assertTrue(name, g.items.all { i -> i.mesh in g.meshes && i.matrix.all { it.isFinite() } }); g.sounds.clear(); g.notes.clear() }
            assertTrue("$name: $most", most in 1..620); g.reset() }
    }
    private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
}

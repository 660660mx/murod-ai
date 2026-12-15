package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class InteractTest {
    private val ph = Physics(); private val ui = Interaction(ph)
    private val win = SpaceWindow(1, .20f, .30f, Pose(Vec3(0f, 0f, -.5f)))
    private var now = 0L
    private val log = ArrayList<SpaceEvent>()
    init { ui.windows += win }

    private fun at(tip: Vec3, curl: List<Float> = SynthHand.POINT, id: Int = 1, pinch: Float = 0f, side: Side = Side.RIGHT, fist: Boolean = false): SpaceHand {
        val p = SynthHand.points(side, curl, pinch = pinch)
        val ref = if (fist) HandSkeleton.palmPose(p, side).pos else if (pinch > 0) (p[4] + p[8]) * .5f else p[8]
        val w = p.map { it - ref + tip }
        return SpaceHand(id, side, w, HandSkeleton.palmPose(w, side), List(5) { HandMath.curl(w, it) }, .95f, .4f, DepthSource.ESTIMATED, Mat4.identity(), now, 0)
    }
    private fun state(pinch: Boolean = false, fist: Boolean = false, point: Boolean = !pinch && !fist) = HandState(pinch, if (pinch) 1f else 0f, fist, false, point, null, true)
    private fun step(vararg h: Pair<SpaceHand, HandState>, v: Vec3 = ZERO) {
        now += 16; log += ui.update(h.map { it.first }, h.associate { it.first.id to it.second }, VIEW, now) { v }
    }
    private fun touches() = log.filterIsInstance<SpaceEvent.Touch>().map { it.phase }

    @Test fun `barmoq bilan bosish bitta DOWN va UP beradi`() {
        for (i in 0..20) step(at(Vec3(.05f, .06f, -.46f - i * .0025f)) to state())
        for (i in 0..20) step(at(Vec3(.05f, .06f, -.51f + i * .0025f)) to state())
        assertEquals(listOf(SpaceEvent.Phase.DOWN, SpaceEvent.Phase.UP), touches())
        val d = log.filterIsInstance<SpaceEvent.Touch>().first()
        assertEquals(.75f, d.x, .01f); assertEquals(.3f, d.y, .01f)
    }

    @Test fun `orqadan kelgan yoki titragan barmoq bosmaydi`() {
        for (i in 0..20) step(at(Vec3(0f, 0f, -.54f + i * .001f)) to state())
        for (i in 0..40) step(at(Vec3(0f, 0f, -.494f + (i % 2) * .003f)) to state())
        assertTrue(touches().isEmpty())
    }

    @Test fun `qol oynadan otib ketsa bosish bekor boladi`() {
        for (i in 0..60) step(at(Vec3(0f, 0f, -.46f - i * .003f)) to state())
        assertEquals(listOf(SpaceEvent.Phase.DOWN, SpaceEvent.Phase.CANCEL), touches())
    }

    @Test fun `qol yoqolsa bosish bekor boladi va narsa qoyib yuboriladi`() {
        for (i in 0..20) step(at(Vec3(0f, 0f, -.46f - i * .0025f)) to state())
        step()
        assertEquals(SpaceEvent.Phase.CANCEL, touches().last())
        assertTrue(ui.busyHands.isEmpty())
    }

    /** Ekranda oynaning (x, y) nuqtasi ustida turgan, undan [z] oldindagi nuqta. */
    private fun over(x: Float, y: Float, z: Float = -.40f) = Vec3(x, y, -.5f) * (z / -.5f)

    @Test fun `chimchilab surish sahifani varaqlaydi`() {
        step(at(over(0f, -.05f), pinch = 1f) to state())
        for (i in 0..20) step(at(over(0f, -.05f + i * .005f), pinch = 1f) to state(pinch = true))
        step(at(over(0f, .05f), pinch = 1f) to state())
        val t = log.filterIsInstance<SpaceEvent.Touch>()
        assertEquals(SpaceEvent.Phase.DOWN, t.first().phase); assertEquals(SpaceEvent.Phase.UP, t.last().phase)
        assertTrue(t.first().y - t.last().y > .25f)
        assertEquals(Vec3(0f, 0f, -.5f), win.pose.pos)
    }

    @Test fun `sarlavhadan ushlab kochirish va bekor qilish`() {
        step(at(over(0f, .14f), pinch = 1f) to state())
        step(at(over(0f, .14f), pinch = 1f) to state(pinch = true))
        step(at(over(.06f, .14f), pinch = 1f) to state(pinch = true))
        assertEquals(.06f, win.pose.pos.x, .003f)
        step(at(over(.06f, .14f), pinch = 1f) to state())
        assertEquals(listOf(SpaceEvent.Grabbed(1, null), SpaceEvent.Released(1, null)), log.filter { it !is SpaceEvent.Touch })
        assertTrue(ui.undo()); assertEquals(0f, win.pose.pos.x, 1e-6f)
    }

    @Test fun `sarlavhadagi qisqa chimchilash tugmani bosadi`() {
        step(at(over(.09f, .145f), pinch = 1f) to state())
        for (i in 0..8) step(at(over(.09f + i * .0002f, .145f), pinch = 1f) to state(pinch = true))
        step(at(over(.09f, .145f), pinch = 1f) to state())
        assertEquals(listOf(SpaceEvent.Phase.DOWN, SpaceEvent.Phase.UP), touches()); assertEquals(0f, win.pose.pos.x, 0f)
    }

    @Test fun `qulflangan oyna kochmaydi, guruh birga kochadi`() {
        val b = SpaceWindow(2, .2f, .3f, Pose(Vec3(.3f, 0f, -.5f))); ui.windows += b
        win.group = 1; b.group = 1
        step(at(over(0f, .14f), pinch = 1f) to state(pinch = true)); step(at(over(-.05f, .14f), pinch = 1f) to state(pinch = true))
        assertEquals(.25f, b.pose.pos.x, .003f)
        step()
        win.locked = true; val was = win.pose
        step(at(over(0f, 0f), fist = true, curl = SynthHand.FIST) to state(fist = true)); step(at(over(.1f, 0f), fist = true, curl = SynthHand.FIST) to state(fist = true))
        assertEquals(was, win.pose)
    }

    @Test fun `ikki qol kattalashtiradi va aylantiradi`() {
        val l = { x: Float, y: Float, on: Boolean -> at(over(x, y), pinch = 1f, id = 1, side = Side.LEFT) to state(pinch = on) }
        val r = { x: Float, y: Float, on: Boolean -> at(over(x, y), pinch = 1f, id = 2) to state(pinch = on) }
        step(l(-.04f, 0f, false), r(.04f, 0f, false)); step(l(-.04f, 0f, true), r(.04f, 0f, false)); step(l(-.04f, 0f, true), r(.04f, 0f, true))
        for (i in 0..10) step(l(-.04f - i * .004f, 0f, true), r(.04f + i * .004f, 0f, true))
        assertEquals(2f, win.scale, .05f)
        for (i in 0..10) { val a = i * .05f; step(l(-.08f * Math.cos(a.toDouble()).toFloat(), -.08f * Math.sin(a.toDouble()).toFloat(), true), r(.08f * Math.cos(a.toDouble()).toFloat(), .08f * Math.sin(a.toDouble()).toFloat(), true)) }
        assertEquals(.5f, win.pose.rot.angle(), .03f)
        assertTrue("birinchi qo'lning bosishi bekor bo'lgan", SpaceEvent.Phase.UP !in touches() && SpaceEvent.Phase.CANCEL in touches())
        // Bir qo'l qo'yib yuborsa, oyna sakramaydi.
        val p = win.pose.pos
        step(l(-.07f, -.0383f, true), r(.07f, .0383f, false)); step(l(-.07f, -.0383f, true))
        assertTrue((win.pose.pos - p).length() < .006f)
    }

    @Test fun `qol oyna ortida bolsa uni tanlamaydi`() {
        step(at(Vec3(0f, 0f, -.62f), pinch = 1f) to state(pinch = true))
        assertTrue(log.isEmpty())
    }

    @Test fun `uzoq ushlash`() {
        for (i in 0..60) step(at(over(0f, 0f), pinch = 1f) to state(pinch = true))
        step(at(over(0f, 0f), pinch = 1f) to state())
        assertEquals(1, log.filterIsInstance<SpaceEvent.LongPress>().size)
        assertFalse(SpaceEvent.Phase.UP in touches())
    }

    @Test fun `burchakdan olchamini ozgartirish`() {
        step(at(over(.095f, -.145f), pinch = 1f) to state(pinch = true)); step(at(over(.145f, -.195f), pinch = 1f) to state(pinch = true))
        assertEquals(.25f, win.width, .004f); assertEquals(.35f, win.height, .004f)
        assertEquals(-.1f, win.pose.pos.x - win.width / 2, .002f)
    }

    @Test fun `virtual tugma faqat oldidan va bir marta`() {
        ui.windows.clear(); ui.buttons += SpaceButton(7, Pose(Vec3(0f, 0f, -.5f)), .03f, .03f)
        for (i in 0..40) step(at(Vec3(.004f, 0f, -.45f - i * .0015f)) to state())
        for (i in 0..40) step(at(Vec3(.004f, 0f, -.50f + i * .0015f)) to state())
        assertEquals(1, log.filterIsInstance<SpaceEvent.Button>().size)
        assertEquals(.004f, log.filterIsInstance<SpaceEvent.Button>()[0].error, .001f)
        for (i in 0..40) step(at(Vec3(.004f, 0f, -.45f - i * .0015f)) to state())
        assertEquals(2, log.filterIsInstance<SpaceEvent.Button>().size)
    }

    @Test fun `jismni ushlash, kotarish va otish`() {
        ui.windows.clear()
        val s = Shape.box(.05f, .05f, .05f)
        val b = Body(5, s.particles, s.particleRadius, .08f, Material(), Pose(Vec3(0f, 0f, -.45f))); ph.bodies += b
        step(at(Vec3(0f, 0f, -.43f), pinch = 1f) to state(pinch = true))
        assertTrue(b.held)
        for (i in 0..60) { step(at(Vec3(.0015f * i, .001f * i, -.43f), pinch = 1f) to state(pinch = true)); ph.step(.016f) }
        assertTrue(b.center.x > .075f && b.center.y > .045f)
        step(at(Vec3(.09f, .06f, -.43f), pinch = 1f) to state(), v = Vec3(.6f, .5f, 0f)); ph.step(.03f)
        assertFalse(b.held); assertTrue(b.velocity.x > .2f)
    }

    // ---------- Imo-ishoralar ----------

    private val ge = GestureEngine()
    private fun gesture(ms: Int, curl: List<Float>, pinch: Float = 0f, pos: (Float) -> Vec3 = { Vec3(0f, 0f, -.4f) }): List<Gesture?> {
        val out = ArrayList<Gesture?>()
        for (i in 0..ms / 16) { now += 16; out += ge.update(listOf(at(pos(i * 16f / ms), curl, pinch = pinch)), now, Pose.IDENTITY).second.map { it.gesture } }
        return out
    }
    private val OPEN = List(5) { .03f }

    @Test fun `chimchilash, qosh chimchilash, musht, kaft`() {
        gesture(400, OPEN)
        assertEquals(listOf<Gesture?>(Gesture.PINCH), gesture(100, OPEN, 1f))
        gesture(150, OPEN)
        assertEquals(listOf<Gesture?>(Gesture.DOUBLE_PINCH), gesture(100, OPEN, 1f))
        assertEquals(listOf<Gesture?>(Gesture.OPEN_PALM), gesture(1500, OPEN))
        assertEquals(listOf<Gesture?>(Gesture.FIST), gesture(800, SynthHand.FIST))
        gesture(200, OPEN)
        assertEquals(listOf<Gesture?>(Gesture.PINCH, Gesture.LONG_PRESS), gesture(1000, OPEN, 1f))
    }

    @Test fun `siltash bir marta, sekin harakat hech narsa`() {
        gesture(400, OPEN)
        val fast = gesture(200, OPEN) { Vec3(-.1f + .25f * it, 0f, -.4f) }
        assertEquals(listOf<Gesture?>(Gesture.SWIPE_RIGHT), fast)
        gesture(900, OPEN) { Vec3(.15f, 0f, -.4f) }
        assertTrue(gesture(650, OPEN) { Vec3(.15f - .15f * it, 0f, -.4f) }.none { it in setOf(Gesture.SWIPE_LEFT, Gesture.SWIPE_RIGHT) })
    }

    @Test fun `kadrga endi kirgan qol buyruq bermaydi`() {
        now = 1000
        assertTrue(gesture(200, OPEN, 1f).isEmpty())
    }

    @Test fun `oz imo-ishorasi`() {
        val two = listOf(.8f, .03f, .03f, .9f, .9f)
        ge.templates += PoseTemplate("ikki", PoseTemplate.features(at(Vec3(0f, 0f, -.4f), two), Pose.IDENTITY))
        assertEquals(ge.templates[0], PoseTemplate.decode(ge.templates[0].encode()))
        now += 16; gesture(300, OPEN)
        var name: String? = null
        for (i in 0..80) { now += 16; ge.update(listOf(at(Vec3(0f, 0f, -.4f), two)), now, Pose.IDENTITY).second.forEach { name = it.custom } }
        assertEquals("ikki", name)
    }

    @Test fun `moslashuvchi sezgirlik`() {
        val p0 = ge.profile
        repeat(10) { ge.feedback(true) }
        assertTrue(ge.profile.holdMs > p0.holdMs && ge.profile.pinchOn < p0.pinchOn)
        repeat(100) { ge.feedback(false) }
        assertTrue(ge.profile.falseRate < .01f)
        assertEquals(ge.profile, GestureProfile.decode(ge.profile.encode())); assertEquals(GestureProfile(), GestureProfile.decode("buzuq"))
    }
}

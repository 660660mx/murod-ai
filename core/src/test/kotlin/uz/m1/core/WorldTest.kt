package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class WorldTest {
    private fun body(s: Shape, y: Float, m: Material = Material(), mass: Float = .1f, rot: Quat = Quat.IDENTITY, x: Float = 0f) =
        Body(1, s.particles, s.particleRadius, mass, m, Pose(Vec3(x, y, 0f), rot))
    private fun Physics.run(sec: Float) { var t = 0f; while (t < sec) { step(1 / 60f); t += 1 / 60f } }

    @Test fun `quti yiqilib polda tinchiydi`() {
        val p = Physics().apply { floorY = 0f }
        val b = body(Shape.box(.06f, .06f, .06f), .2f, rot = Quat.axis(Vec3(1f, 0f, .4f), .5f)); p.bodies += b
        p.run(4f)
        assertTrue("balandlik ${b.center.y}", b.center.y in .025f..0.034f)
        assertTrue(b.asleep); assertTrue(b.velocity.length() < .01f)
    }

    @Test fun `shar sakraydi, ogir material kamroq`() {
        fun peak(bounce: Float): Float {
            val p = Physics().apply { floorY = 0f }; val b = body(Shape.sphere(.03f), .3f, Material(bounce = bounce, drag = 0f)); p.bodies += b
            var hit = false; var top = 0f
            repeat(150) { p.step(1 / 60f); if (b.contacts > 0) hit = true; if (hit) top = maxOf(top, b.center.y) }
            return top
        }
        val hi = peak(.75f); val lo = peak(.05f)
        assertTrue("$hi $lo", hi > .09f && lo < .06f && hi < .3f)
    }

    @Test fun `qutilar ustma-ust turadi`() {
        val p = Physics().apply { floorY = 0f }
        val s = Shape.box(.06f, .06f, .06f)
        p.bodies += body(s, .032f); p.bodies += body(s, .095f)
        p.run(3f)
        assertTrue("${p.bodies[1].center.y}", p.bodies[1].center.y in .078f..0.096f)
        assertTrue(abs(p.bodies[1].center.x) < .02f)
    }

    @Test fun `barmoq jismni suradi`() {
        val p = Physics().apply { floorY = 0f }; val b = body(Shape.box(.05f, .05f, .05f), .026f); p.bodies += b
        p.run(1f)
        for (i in 0..60) { p.pushers = listOf(Pusher(Vec3(-.06f + i * .0012f, .025f, 0f), .01f, Vec3(.072f, 0f, 0f))); p.step(1 / 60f) }
        assertTrue("${b.center.x}", b.center.x > .03f)
        assertTrue(b.center.y < .035f)
    }

    @Test fun `ogir jism kamroq siljiydi`() {
        fun run(mass: Float): Float {
            val p = Physics().apply { floorY = 0f; gravity = 0f }; val a = body(Shape.sphere(.03f), .1f, mass = mass); val b = body(Shape.sphere(.03f), .1f, x = -.1f)
            p.bodies += a; p.bodies += b; p.release(b, Vec3(2f, 0f, 0f)); p.run(.5f); return a.center.x
        }
        assertTrue(run(.05f) > run(2f) * 3)
    }

    @Test fun `yumshoq jism eziladi va tiklanadi`() {
        val p = Physics().apply { floorY = 0f }; val b = body(Shape.sphere(.04f), .25f, Material(stiffness = .12f, bounce = .1f)); p.bodies += b
        var squash = 1f
        repeat(120) { p.step(1 / 60f); squash = minOf(squash, abs(Vec3(b.deform[0], b.deform[1], b.deform[2]).length()), Vec3(b.deform[3], b.deform[4], b.deform[5]).length(), Vec3(b.deform[6], b.deform[7], b.deform[8]).length()) }
        assertTrue("ezilish $squash", squash < .95f)
        p.run(3f)
        assertTrue(b.center.y in .02f..0.05f); assertTrue(b.center.isFinite)
    }

    @Test fun `jism oynadan otib ketmaydi`() {
        val p = Physics().apply { gravity = 0f; floorY = -5f; slabs = listOf(Slab(Pose(Vec3(0f, 0f, -.2f)), .2f, .2f)) }
        val b = body(Shape.sphere(.03f), 0f); p.bodies += b; p.release(b, Vec3(0f, 0f, -2f)); p.run(1f)
        assertTrue("${b.center.z}", b.center.z > -.2f)
    }

    @Test fun `fps ga bogliq emas va portlamaydi`() {
        fun y(fps: Int): Float { val p = Physics().apply { floorY = -9f }; val b = body(Shape.box(.05f, .05f, .05f), 0f); p.bodies += b; repeat(fps) { p.step(1f / fps) }; return b.center.y }
        assertEquals(y(60), y(120), .06f); assertEquals(y(30), y(120), .1f)
        val p = Physics().apply { floorY = 0f }; val s = Shape.box(.05f, .03f, .07f)
        repeat(8) { p.bodies += body(s, .05f + it * .01f, x = it * .004f) }
        p.run(5f)
        assertTrue(p.bodies.all { it.center.isFinite && it.center.length() < 2f })
    }

    private val caps = DeviceCaps(8, 8000, false, 3, 2, "Adreno", listOf(60f, 90f, 120f))
    private fun s(fps: Float, t: Int = 0, inf: Float = 20f, work: Float = 6f, bat: Int = 80, want: Float = 60f) = PerfSample(fps, work, want, inf, t, bat, false, 2000)

    @Test fun `unumdorlik boshqaruvi`() {
        val g = PerfGovernor(caps)
        assertEquals(Tier.ADVANCED, g.ceiling)
        var p = g.plan(); repeat(60) { p = g.update(s(35f), .5f) }
        assertEquals(Tier.LITE, p.tier)
        repeat(400) { p = g.update(s(60f), .5f) }
        assertTrue("sekin ko'tariladi", p.tier >= Tier.LITE)
        val hot = PerfGovernor(caps); repeat(3) { p = hot.update(s(60f, 3), .5f) }
        assertEquals(30, p.targetFps); assertTrue(p.tier < Tier.ADVANCED); assertTrue(p.inferenceFps <= 15)
        assertEquals(30, PerfGovernor(caps).update(s(60f, bat = 10), .5f).targetFps)
        assertEquals(90, PerfGovernor(caps).plan().targetFps)
        assertEquals(Tier.LITE, PerfGovernor(caps.copy(ramMb = 2000)).ceiling)
        assertEquals(Tier.ULTRA, PerfGovernor(caps.copy(ramMb = 12000)).ceiling)
        val m = PerfGovernor(caps); m.manual = Tier.ULTRA
        assertEquals("qurilma ko'tarmaydigan daraja berilmaydi", Tier.ADVANCED, m.plan().tier)
        repeat(60) { p = m.update(s(30f), .5f) }; assertEquals(Tier.ADVANCED, p.tier)
    }

    @Test fun `daraja tebranmaydi`() {
        val g = PerfGovernor(caps); var changes = 0; var last = g.plan().tier
        // Advanced'da sekin, Standard'da tez ishlaydigan telefon.
        repeat(1200) { val t = g.plan().tier; val p = g.update(s(if (t >= Tier.ADVANCED) 40f else 60f), .5f); if (p.tier != last) { changes++; last = p.tier } }
        assertTrue("$changes", changes <= 2)
    }

    @Test fun `tushgan kadrlar`() {
        val r = RenderStats(); var t = 0L
        repeat(120) { t += if (it == 50) 50_000_000 else 16_666_667; r.frame(t, 5f, 60f) }
        assertEquals(2, r.dropped); assertTrue(r.fps in 58f..62f)
    }

    private fun space(cam: List<Vec3>, t: Long, curl: List<Float> = List(5) { .05f }, scale: Float = 1f, side: Side = Side.RIGHT): Pair<TrackedHand, SpaceHand> {
        val o = observe(cam, side = side, curl = curl)
        return o to HandSpace().apply { handScale = scale }.place(listOf(o), .75f, .95f, true, VIEW, false, t).single()
    }

    @Test fun `kalibrovka toliq otadi`() {
        val f = CalibrationFlow(Calibration()); var t = 0L
        // Bu odamning qo'li modelnikidan kichik: 29,7 sm da turgan qo'l 33 sm deb ko'rinadi.
        fun feed(ms: Int, d: Float = .33f, side: Side = Side.LEFT, x: Float = 0f, y: Float = 0f, pts: List<Vec3> = SynthHand.points()) = repeat(ms / 33) {
            t += 33; val (a, b) = space(frontCam(d, x, y, pts), t, side = side); f.update(listOf(a), listOf(b), false, 1f, .2f, true, .75f, t) }
        feed(2000); assertEquals(CalibrationFlow.Step.DISTANCE, f.step)
        assertTrue("o'ng qo'l chap deb ko'ringan edi", f.result.swapSides)
        feed(2200); assertEquals(CalibrationFlow.Step.PINCH, f.step); assertEquals(.9f, f.result.handScale, .03f)
        repeat(6) { feed(200); feed(200, pts = SynthHand.points(pinch = 1f)) }
        assertEquals(CalibrationFlow.Step.REACH, f.step)
        for (k in 0..40) feed(33, x = -.09f + k * .0045f, y = -.1f + k * .005f)
        feed(200, x = .09f, y = .1f)
        assertEquals(CalibrationFlow.Step.NEUTRAL, f.step)
        feed(2500, .45f); assertEquals(CalibrationFlow.Step.DONE, f.step); assertEquals(.45f, f.result.neutral, .02f)
    }

    private fun studio(test: StudioTest, ms: Int, hands: (Long) -> List<SpaceHand>, err: (Long) -> Float? = { null }, win: SpaceWindow? = null): StudioResult? {
        val r = StudioRun(test, 0); var t = 0L
        while (t < ms && r.result == null) { t += 16; val h = hands(t); r.update(StudioRun.Frame(h, h.associate { it.id to HandState(false, 0f, false, true, false, null, true) }, t, 60f, 55f, 0, true, win, VIEW, err(t), 0f, 0f, 1f, false)) }
        return r.result
    }

    @Test fun `studiya sinovlari halol baholaydi`() {
        val one = { t: Long -> listOf(space(frontCam(.4f), t).second) }
        assertTrue(studio(StudioTest.ONE, 9000, one)!!.passed!!)
        assertFalse(studio(StudioTest.ONE, 9000, { emptyList() })!!.passed!!)
        assertFalse("ortiqcha qo'l yiqitadi", studio(StudioTest.ONE, 9000, { t -> one(t) + if (t == 4000L) one(t).map { it.copy(id = 2) } else emptyList() })!!.passed!!)
        assertTrue(studio(StudioTest.NONE, 9000, { emptyList() })!!.passed!!)
        assertTrue(studio(StudioTest.LOSS, 20000, { t -> if (t / 1000 % 2 == 0L) one(t) else emptyList() })!!.passed!!)
        assertTrue(studio(StudioTest.DEPTH, 25000, { t -> listOf(space(frontCam(if (t < 4000) .31f else .58f), t).second) })!!.passed!!)
        assertFalse(studio(StudioTest.DEPTH, 25000, { t -> listOf(space(frontCam(if (t < 4000) .31f else .85f), t).second) })!!.passed!!)
        assertTrue(studio(StudioTest.BUTTON, 9000, one, { if (it % 496 == 0L) .005f else null })!!.passed!!)
        val w = SpaceWindow(1, .3f, .4f, Pose(Vec3(0f, 0f, -.5f)))
        fun z(d: Float, t: Long) = listOf(space(frontCam(.4f), t).second.let { h -> h.copy(palm = h.palm.copy(pos = Vec3(0f, 0f, d))) })
        assertTrue(studio(StudioTest.OCCLUSION, 25000, { t -> z(if (t < 2000) -.4f else -.6f, t) }, win = w)!!.passed!!)
        assertFalse(studio(StudioTest.OCCLUSION, 26000, { t -> z(-.4f, t) }, win = w)!!.passed!!)
    }

    private fun glb(json: String, bin: ByteArray): ByteArray {
        val j = json.toByteArray().let { it + ByteArray((4 - it.size % 4) % 4) { 32 } }
        return ByteBuffer.allocate(28 + j.size + bin.size).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46546C67).putInt(2).putInt(28 + j.size + bin.size)
            .putInt(j.size).putInt(0x4E4F534A).put(j).putInt(bin.size).putInt(0x004E4942).put(bin).array()
    }

    @Test fun `glb oqiladi, buzugi rad etiladi`() {
        val bin = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        for (f in floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f)) bin.putFloat(f)
        for (s in shortArrayOf(0, 1, 2)) bin.putShort(s)
        fun json(x: String = "", c: Int = 3) = """{"asset":{"version":"2.0"}$x,"scenes":[{"nodes":[0]}],"nodes":[{"children":[1,2]},{"name":"AA","mesh":0},{"mesh":0,"translation":[2,0,0]}],
            "meshes":[{"primitives":[{"attributes":{"POSITION":0},"indices":1,"material":0}]}],"materials":[{"pbrMetallicRoughness":{"baseColorFactor":[1,0,0.5,1],"metallicFactor":0}}],
            "bufferViews":[{"byteOffset":0,"byteLength":36},{"byteOffset":36,"byteLength":6}],"accessors":[{"bufferView":0,"componentType":5126,"count":$c,"type":"VEC3"},{"bufferView":1,"componentType":5123,"count":3,"type":"SCALAR"}]}"""
        val p = Glb.parse(glb(json(), bin.array()), .3f)
        assertEquals(2, p.size); assertEquals("AA", p[0].name); assertEquals(.5f, p[0].color[2], 1e-6f)
        assertEquals(-.15f, p[0].vertices[0], 1e-5f); assertEquals(.05f, p[1].vertices[0], 1e-5f)
        assertEquals(1f, abs(p[0].vertices[5]), 1e-5f)
        val (ps, r) = Shape.particlesFor(p.flatMap { it.points() }); assertTrue(ps.size >= 6 && r > 0)
        for (bad in listOf(glb(json(), bin.array()).copyOf(60), ByteArray(50), glb(json(c = 9000), bin.array()), glb(json(",\"extensionsRequired\":[\"KHR_draco_mesh_compression\"]"), bin.array()), glb("{", bin.array())))
            assertTrue(runCatching { Glb.parse(bad) }.isFailure)
    }

    @Test fun `oynalar yoyilganda ustma-ust tushmaydi`() {
        val p = Interaction.arrange(5, VIEW, .2f)
        for (i in p.indices) for (j in 0 until i) assertTrue((p[i].pos - p[j].pos).length() > .19f)
        for (q in p) assertTrue(q.rot.rotate(Vec3(0f, 0f, 1f)).dot((VIEW.camera.pos - q.pos).normalized()) > .99f)
    }
}

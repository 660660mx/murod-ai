package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

private const val ASPECT = 0.75f
private const val FOCAL = 0.95f
private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
val VIEW = View3(1080f, 2100f, rad(50f))

/** Sahnadagi qo'ldan kamera ko'radigan kuzatuv ma'lumotini yasaydi. */
fun observe(cam: List<Vec3>, id: Int = 1, side: Side = Side.RIGHT, curl: List<Float> = List(5) { .05f }, noise: Float = 0f, rnd: Random = Random(1)): TrackedHand {
    var c = ZERO
    for (p in cam) c += p
    c *= 1f / cam.size
    fun n() = (rnd.nextFloat() - .5f) * 2 * noise
    return TrackedHand(id, side, .95f,
        cam.map { Vec3(it.x / it.z * FOCAL / ASPECT + .5f + n(), it.y / it.z * FOCAL + .5f + n(), 0f) },
        cam.map { it - c }, curl, 90f, 0f)
}
/** Old kamera oldidagi qo'l: barmoqlari tepaga, foydalanuvchi tomondan orqasi ko'rinadi. */
fun frontCam(dist: Float, x: Float = 0f, y: Float = 0f, pts: List<Vec3> = HandPoser.points()): List<Vec3> {
    val c = HandSkeleton.palmPose(pts, Side.RIGHT).pos
    return pts.map { val q = it - c; Vec3(-q.x - x, -q.y - y, q.z + dist) }
}

class SpaceTest {
    @Test fun `masofa aniq tiklanadi`() {
        for (d in listOf(.2f, .35f, .5f, .8f)) {
            val h = observe(frontCam(d, .03f, -.02f))
            val s = DepthSolver.solve(h.points, h.world, ASPECT, FOCAL)!!
            val c = frontCam(d, .03f, -.02f)
            for (i in 0 until 21) assertTrue((s[i] - c[i]).length() < .002f)
        }
    }

    @Test fun `shovqinli nuqtalarda masofa xatosi kichik`() {
        val rnd = Random(5)
        for (d in listOf(.25f, .4f, .6f)) {
            var err = 0f
            repeat(200) { val h = observe(frontCam(d), noise = .003f, rnd = rnd); err += abs(DepthSolver.solve(h.points, h.world, ASPECT, FOCAL)!![9].z - frontCam(d)[9].z) }
            assertTrue("$d: ${err / 200}", err / 200 < d * .04f)
        }
    }

    @Test fun `old kamerada qol fazoga togri joylashadi`() {
        val sp = HandSpace(DepthMapper().apply { mode = DistanceMode.MID })
        fun place(d: Float, x: Float, t: Long) = sp.place(listOf(observe(frontCam(d, x))), ASPECT, FOCAL, true, VIEW, false, t).single()
        val mid = place(.4f, 0f, 0)
        assertEquals(.40f, -mid.palm.pos.z, .01f)
        // Foydalanuvchiga qo'lning orqasi ko'rinadi, barmoqlar tepada.
        assertTrue(mid.palm.rot.rotate(Vec3(0f, 0f, 1f)).z > .8f)
        assertTrue(mid.palm.rot.rotate(Vec3(0f, 1f, 0f)).y > .9f)
        assertEquals(DepthSource.ESTIMATED, mid.source)
        var near = mid
        for (i in 1..40) near = place(.4f - .004f * i, 0f, i * 33L)
        assertTrue("telefonga yaqinlashganda chuqurroq kiradi", -near.palm.pos.z > .5f)
        val sp2 = HandSpace()
        val r = sp2.place(listOf(observe(frontCam(.4f, .08f))), ASPECT, FOCAL, true, VIEW, false, 0).single()
        assertTrue("foydalanuvchining o'ngi ekranning o'ngida", r.palm.pos.x > .02f)
    }

    @Test fun `orqa kamerada qol kamera tasviri ustiga tushadi`() {
        // Ekran kadrni markazdan to'ldiradi: fovY kadrning o'zinikidan olinadi.
        val v = View3(900f, 1200f, 2 * Math.atan(.5 / FOCAL).toFloat())
        val pts = HandPoser.points(pose = Pose(Vec3(.03f, .01f, 0f), Quat.axis(Vec3(0f, 1f, 0f), rad(180f))))
        val cam = pts.map { Vec3(it.x, -it.y, -it.z + .45f) }
        val t = observe(cam)
        val h = HandSpace().place(listOf(t), ASPECT, FOCAL, false, v, true, 0).single()
        for (i in 0 until 21) {
            val s = v.project(h.points[i])!!
            assertEquals(t.points[i].x * 900, s.x, 6f); assertEquals(t.points[i].y * 1200, s.y, 6f)
        }
    }

    @Test fun `qol nuqtasidan kamera pikseliga qaytish`() {
        for (front in listOf(true, false)) {
            val t = observe(frontCam(.4f, .02f, .03f))
            val h = HandSpace().place(listOf(t), ASPECT, FOCAL, front, VIEW, false, 0).single()
            for (i in 0 until 21) {
                val p = h.points[i]; val m = h.toImage
                val w = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]; val q = Mat4.point(m, p)
                assertEquals(t.points[i].x, q.x / w, .008f); assertEquals(t.points[i].y, q.y / w, .008f)
            }
        }
    }

    @Test fun `suyak matritsalari bogimlarga tushadi va teskari ogirilmaydi`() {
        val poses = listOf(List(5) { .05f }, HandPoser.FIST, HandPoser.POINT, List(5) { .5f })
        for (side in Side.entries) for (c in poses) for (a in 0..5) {
            val p = HandPoser.points(side, c, Pose(Vec3(.1f, .2f, -.4f), Quat.axis(Vec3(.3f, 1f, .2f), a.toFloat())))
            val m = HandSkeleton.matrices(p, side)
            for ((i, b) in RestHand.bones.withIndex()) {
                val k = m.copyOfRange(i * 16, i * 16 + 16)
                assertTrue((Mat4.point(k, RestHand.joints[b.first]) - p[b.first]).length() < .0015f)
                assertTrue((Mat4.point(k, RestHand.joints[b.second]) - p[b.second]).length() < .0015f)
                val det = Vec3(k[0], k[1], k[2]).dot(Vec3(k[4], k[5], k[6]).cross(Vec3(k[8], k[9], k[10])))
                assertEquals(if (side == Side.RIGHT) 1f else -1f, Math.signum(det), 0f)
                assertTrue(abs(det) in .3f..2f)
            }
        }
    }

    @Test fun `qol tori butun va yopiq`() {
        val m = HandMeshBuilder.build(.0042f)
        assertTrue(m.vertexCount in 2000..8000)
        val edges = HashMap<Long, Int>()
        for (t in 0 until m.indices.size / 3) for (e in 0..2) {
            val a = m.indices[t * 3 + e]; val b = m.indices[t * 3 + (e + 1) % 3]
            edges.merge(minOf(a, b).toLong() shl 32 or maxOf(a, b).toLong(), 1, Int::plus)
        }
        assertTrue("ochiq qirralar: ${edges.values.count { it == 1 }}", edges.values.count { it == 1 } < 100) // faqat bilak kesimi
        for (i in 0 until m.vertexCount) {
            val o = i * HandMesh.STRIDE
            assertEquals(1f, m.vertices[o + 8] + m.vertices[o + 9], .001f)
            assertTrue((o until o + 14).all { m.vertices[it].isFinite() })
        }
    }

    @Test fun `bashorat kechikishni kamaytiradi va qol osilib qolmaydi`() {
        val sp = HandSpace(); val pr = HandPredictor()
        var ahead = 0f; var plain = 0f; var n = 0
        // Qo'l 0,3 m/s tezlikda; kadr 30 FPS, ekran 90 FPS, kechikish 50 ms.
        var last = emptyList<SpaceHand>()
        for (ms in 0..1500L step 11) {
            if (ms % 33 < 11) {
                last = sp.place(listOf(observe(frontCam(.4f, -.15f + .3f * ((ms - 50).coerceAtLeast(0)) / 1000f))), ASPECT, FOCAL, true, VIEW, false, ms - 50)
                pr.push(last)
            }
            val shown = pr.at(ms).firstOrNull() ?: continue
            val truth = HandSpace().place(listOf(observe(frontCam(.4f, -.15f + .3f * ms / 1000f))), ASPECT, FOCAL, true, VIEW, false, 0).single()
            if (ms > 500) { ahead += abs(shown.points[8].x - truth.points[8].x); plain += abs(last[0].points[8].x - truth.points[8].x); n++ }
        }
        assertTrue("bashorat ${ahead / n}, oddiy ${plain / n}", ahead < plain * .75f)
        assertTrue(pr.at(5000).isEmpty())
        pr.push(last); pr.push(emptyList())
        assertTrue(pr.at(last[0].timeMs).isEmpty())
    }

    @Test fun `masofa rejimlari`() {
        val d = DepthMapper()
        assertEquals(.40f, d.neutral, 0f)
        for (i in 0..600) d.learn(.55f, .033f)
        assertEquals(.55f, d.neutral, .03f)
        val before = d.neutral
        for (i in 0..8) d.learn(.42f, .033f) // tez cho'zilish markazni surmaydi
        assertEquals(before, d.neutral, .01f)
        d.mode = DistanceMode.NEAR; assertEquals(.25f, d.neutral, 0f)
        d.offsetLeft = .05f
        assertEquals(.05f, d.toVirtual(.3f, true, Side.LEFT, .4f) - d.toVirtual(.3f, true, Side.RIGHT, .4f), 1e-5f)
    }

    @Test fun `gomografiya proyeksiyaga teng`() {
        val pose = Pose(Vec3(.05f, -.04f, -.6f), Quat.axis(Vec3(.2f, 1f, .1f), .6f))
        val v = VIEW.copy(camera = Pose(Vec3(.1f, 0f, .1f), Quat.axis(Vec3(0f, 1f, 0f), .2f)))
        val m = v.homography(pose, .2f, .3f, 800f, 1200f)!!
        for ((x, y) in listOf(0f to 0f, 800f to 0f, 800f to 1200f, 300f to 700f)) {
            val w = m[6] * x + m[7] * y + m[8]
            val s = v.project(pose.apply(Vec3((x / 800 - .5f) * .2f, (.5f - y / 1200) * .3f, 0f)))!!
            assertEquals(s.x, (m[0] * x + m[1] * y + m[2]) / w, .05f); assertEquals(s.y, (m[3] * x + m[4] * y + m[5]) / w, .05f)
            assertTrue(w > 0)
        }
        assertNull(v.homography(Pose(Vec3(0f, 0f, 1f)), .2f, .3f, 8f, 12f))
    }

    @Test fun `yorugh va teri bahosi`() {
        val e = LightEstimator()
        repeat(80) { e.update(false) { u, _ -> if (u > .6f) 0xF0F0F0 else 0x303030 } }
        assertTrue("yorug' tomon o'ngda", e.light.direction.x > .2f)
        val s = e.skin(observe(frontCam(.4f))) { _, _ -> 0xC68642 }
        assertTrue(s.color.x > s.color.y && s.color.y > s.color.z)
        assertTrue(s.spreadCb < .01f)
    }

    @Test fun `anatomiya titrashni kamaytiradi va uzunlikni saqlaydi`() {
        val rnd = Random(2); val a = Anatomy(); var raw = 0f; var out = 0f
        val truth = HandPoser.points(curl = listOf(.2f, .5f, .4f, .4f, .4f))
        var last: List<Vec3>? = null; var stretch = 0f
        repeat(200) { n ->
            val noisy = truth.mapIndexed { i, p -> if (i % 4 == 1 || i == 0) p else p + Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f) * .012f }
            val r = a.refine(noisy, Side.RIGHT)
            if (n > 60) { for (i in 0..20) { raw += (noisy[i] - truth[i]).length(); out += (r[i] - truth[i]).length() }; last?.let { l -> stretch = maxOf(stretch, abs((r[8] - r[7]).length() - (l[8] - l[7]).length())) }; last = r }
        }
        assertTrue("$out / $raw", out < raw * 1.0f); assertTrue("$stretch", stretch < .0003f)
        for (side in Side.entries) for (c in listOf(List(5) { .05f }, HandPoser.FIST, HandPoser.POINT)) { val p = HandPoser.points(side, c); val r = Anatomy().refine(p, side); for (i in 0..20) assertTrue("$side $c $i ${(r[i] - p[i]).length()}", (r[i] - p[i]).length() < .012f) }
    }

    @Test fun `bosh siljisa oyna tekisligi joyida qoladi`() {
        val v = VIEW.eye(.05f, .03f, .55f)
        val a = VIEW.project(Vec3(.04f, .02f, -.55f))!!; val b = v.project(Vec3(.04f, .02f, -.55f))!!
        assertEquals(a.x, b.x, .1f); assertEquals(a.y, b.y, .1f)
        assertTrue("yaqin narsa teskari suriladi", v.project(Vec3(0f, 0f, -.3f))!!.x < VIEW.project(Vec3(0f, 0f, -.3f))!!.x)
        val m = Mat4.mul(v.projection(), v.worldToCamera.matrix()); val p = Vec3(.07f, -.05f, -.8f); val w = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]; val q = Mat4.point(m, p); val s = v.project(p)!!
        assertEquals(s.x, (q.x / w + 1) / 2 * v.width, .2f); assertEquals(s.y, (1 - q.y / w) / 2 * v.height, .2f)
        val u = v.unproject(s.x, s.y, s.z); assertTrue((u - p).length() < 1e-3f); val r = v.ray(s.x, s.y); assertTrue(r.dir.dot((p - v.camera.pos).normalized()) > .99999f)
    }
}

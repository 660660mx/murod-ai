package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.konter.M
import uz.m1.v5.kernel.konter.MeshKit
import uz.m1.v5.kernel.konter.Rig
import kotlin.math.abs

class RigTest {
    private fun footBottom(p: Rig.Pose, part: Rig.Part) = M.apply(p.parts[part.ordinal], 0f, -0.5f, 0f)

    @Test fun stanceFootDoesNotSlide() {
        for (speed in listOf(1.2f, 2.5f, 4.0f)) {
            val rig = Rig()
            val dt = 1 / 120f
            var z = 0f
            var worstSlip = 0f; var worstSink = 0f
            var prev: FloatArray? = null; var prevStance = false
            repeat(480) {
                rig.advance(dt, speed); z -= speed * dt
                val pose = rig.pose(0f, z, 0f, speed, false, 0f, 9f, -1f, true)
                val f = footBottom(pose, Rig.Part.FOOT_L)
                val stance = rig.phase < Rig.stance(speed) * 0.92f && rig.phase > 0.05f
                if (it > 120 && stance && prevStance && prev != null) worstSlip = maxOf(worstSlip, abs(f[2] - prev!![2]) / dt)
                if (it > 120 && stance) worstSink = maxOf(worstSink, abs(f[1]))
                prev = f; prevStance = stance
            }
            println("Yurish ${speed} m/s: tayanch oyoq sirpanishi ${"%.3f".format(worstSlip)} m/s, yerdan farq ${"%.3f".format(worstSink)} m")
            assertTrue("tayanch oyoq deyarli qimirlamaydi ($speed m/s): $worstSlip", worstSlip < speed * 0.12f)
            assertTrue("oyoq yerda: $worstSink", worstSink < 0.06f)
        }
    }

    @Test fun standingAndCrouchingHeights() {
        val rig = Rig()
        val stand = rig.pose(0f, 0f, 0f, 0f, false, 0f, 9f, -1f, false)
        val head = M.apply(stand.parts[Rig.Part.HEAD.ordinal], 0f, 0.5f, 0f)
        assertTrue("tik turgan bosh tepasi ~1.7–1.85 m: ${head[1]}", head[1] in 1.65f..1.9f)
        val fl = footBottom(stand, Rig.Part.FOOT_L)
        assertEquals(0f, fl[1], 0.05f)
        val crouch = rig.pose(0f, 0f, 0f, 0f, true, 0f, 9f, -1f, false)
        val ch = M.apply(crouch.parts[Rig.Part.HEAD.ordinal], 0f, 0.5f, 0f)
        assertTrue("cho'kkanda past: ${ch[1]}", ch[1] < 1.35f)
        // Yiqilgan: bosh yerga yaqin.
        val dead = rig.pose(0f, 0f, 0f, 0f, false, 0f, 9f, 2f, false)
        val dh = M.apply(dead.parts[Rig.Part.HEAD.ordinal], 0f, 0f, 0f)
        assertTrue("yiqilgan: ${dh[1]}", dh[1] < 0.5f)
    }

    @Test fun handsHoldTheGun() {
        val rig = Rig()
        for (pitch in listOf(-0.4f, 0f, 0.4f)) {
            val p = rig.pose(0f, 0f, 0.7f, 0f, false, pitch, 9f, -1f, false)
            val gun = M.apply(p.parts[Rig.Part.GUN.ordinal], 0f, 0f, 0f)
            for (fore in listOf(Rig.Part.FORE_ARM_R, Rig.Part.FORE_ARM_L)) {
                val hand = M.apply(p.parts[fore.ordinal], 0f, -0.5f, 0f)
                val d = kotlin.math.sqrt((hand[0] - gun[0]) * (hand[0] - gun[0]) + (hand[1] - gun[1]) * (hand[1] - gun[1]) + (hand[2] - gun[2]) * (hand[2] - gun[2]))
                assertTrue("$fore qo'l quroldan uzoq: $d (pitch $pitch)", d < 0.3f)
            }
        }
    }

    @Test fun meshesAreClosedAndOutward() {
        val c = MeshKit.cube()
        assertEquals(36 * 6, c.size)
        // Har uchburchak normali markazdan tashqariga.
        for (i in 0 until 36 step 3) {
            val px = (c[i * 6] + c[(i + 1) * 6] + c[(i + 2) * 6]) / 3; val py = (c[i * 6 + 1] + c[(i + 1) * 6 + 1] + c[(i + 2) * 6 + 1]) / 3
            val pz = (c[i * 6 + 2] + c[(i + 1) * 6 + 2] + c[(i + 2) * 6 + 2]) / 3
            assertTrue(px * c[i * 6 + 3] + py * c[i * 6 + 4] + pz * c[i * 6 + 5] > 0.2f)
        }
        // Kub uchburchaklari ham soat miliga teskari (normal bilan bir tomonda).
        for (i in 0 until 36 step 3) {
            val bx = c[(i + 1) * 6] - c[i * 6]; val by = c[(i + 1) * 6 + 1] - c[i * 6 + 1]; val bz = c[(i + 1) * 6 + 2] - c[i * 6 + 2]
            val cx = c[(i + 2) * 6] - c[i * 6]; val cy = c[(i + 2) * 6 + 1] - c[i * 6 + 1]; val cz = c[(i + 2) * 6 + 2] - c[i * 6 + 2]
            val nx = by * cz - bz * cy; val ny = bz * cx - bx * cz; val nz = bx * cy - by * cx
            assertTrue("kub uchburchagi $i", nx * c[i * 6 + 3] + ny * c[i * 6 + 4] + nz * c[i * 6 + 5] > 0f)
        }
        val s = MeshKit.sphere(10)
        assertEquals(10 * 10 * 6 * 6, s.size)
        // Shar ham tashqariga o'ralgan (aks holda GPU uni orqa yuz deb kesib tashlaydi — bosh ko'rinmaydi).
        var outward = 0; var total = 0
        for (i in 0 until s.size / 6 step 3) {
            val ax = s[i * 6]; val ay = s[i * 6 + 1]; val az = s[i * 6 + 2]
            val bx = s[(i + 1) * 6] - ax; val by = s[(i + 1) * 6 + 1] - ay; val bz = s[(i + 1) * 6 + 2] - az
            val cx = s[(i + 2) * 6] - ax; val cy = s[(i + 2) * 6 + 1] - ay; val cz = s[(i + 2) * 6 + 2] - az
            val nx = by * cz - bz * cy; val ny = bz * cx - bx * cz; val nz = bx * cy - by * cx
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1e-7f) continue   // qutbdagi siqilgan uchburchak
            total++
            if (nx * ax + ny * ay + nz * az > 0f) outward++
        }
        assertEquals(total, outward)
    }
}

class QualityTest {
    @Test fun profilesFollowDevice() {
        val q = uz.m1.v5.kernel.konter.Quality
        val hi = uz.m1.v5.kernel.konter.Device(8000, 8, arcore = true, depth = true)
        val mid = uz.m1.v5.kernel.konter.Device(4000, 8, arcore = true, depth = false)
        val lo = uz.m1.v5.kernel.konter.Device(2000, 4, arcore = false, depth = false)
        assertEquals(uz.m1.v5.kernel.konter.Profile.HIGH, q.profile(hi))
        assertEquals(uz.m1.v5.kernel.konter.Profile.MEDIUM, q.profile(mid))
        assertEquals(uz.m1.v5.kernel.konter.Profile.LOW, q.profile(lo))
        assertTrue(q.settings(hi).depthOcclusion)
        assertTrue(!q.settings(mid).depthOcclusion)      // chuqurlik yo'q — o'chirilgan
        assertEquals(uz.m1.v5.kernel.konter.Profile.LOW, q.profile(hi.copy(thermal = 3)))
        assertEquals(uz.m1.v5.kernel.konter.Profile.MEDIUM, q.profile(hi.copy(thermal = 2)))
    }

    @Test fun walkerArmsSwingWithoutGun() {
        val rig = Rig()
        rig.advance(0.5f, 1.6f)
        val p = rig.pose(0f, 0f, 0f, 1.6f, false, 0f, 9f, -1f, false, armsFree = true)
        val gun = p.parts[Rig.Part.GUN.ordinal]
        assertTrue(gun[0] == 0f && gun[5] == 0f && gun[10] == 0f)
        for (part in listOf(Rig.Part.FORE_ARM_L, Rig.Part.FORE_ARM_R)) {
            val hand = M.apply(p.parts[part.ordinal], 0f, -0.5f, 0f)
            assertTrue("qo'l bel atrofida: ${hand[1]}", hand[1] in 0.7f..1.15f)
        }
    }
}

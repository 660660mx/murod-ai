package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.konter.Arena
import uz.m1.v5.kernel.konter.Box
import uz.m1.v5.kernel.konter.RoomScan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * "Mening xonam": ARCore tekisliklaridan xona. Real xona 4.2 × 5.6 m, ichida stol; o'yinchi xonaning bir chetida,
 * ixtiyoriy tomonga qarab turibdi. Xona o'yin koordinatasiga to'g'ri o'tishi va o'ynasa bo'ladigan xarita chiqishi kerak.
 */
class RoomScanTest {
    /** Real dunyo: markaz (cx, cz), burchak [rot] ga burilgan to'rtburchak (x, z juftlari). */
    private fun rect(cx: Float, cz: Float, hw: Float, hd: Float, rot: Float): FloatArray {
        val c = cos(rot); val s = sin(rot)
        val pts = listOf(-hw to -hd, hw to -hd, hw to hd, -hw to hd)
        return pts.flatMap { (x, z) -> listOf(cx + c * x + s * z, cz - s * x + c * z) }.toFloatArray()
    }

    private fun wall(ax: Float, az: Float, bx: Float, bz: Float) = RoomScan.Plane(true, 1.2f, floatArrayOf(ax, az, bx, bz, bx, bz, ax, az))

    private fun room(rot: Float, cx: Float, cz: Float, withTable: Boolean = true): List<RoomScan.Plane> {
        val c = cos(rot); val s = sin(rot)
        fun p(x: Float, z: Float) = (cx + c * x + s * z) to (cz - s * x + c * z)
        val hw = 2.1f; val hd = 2.8f
        val corners = listOf(p(-hw, -hd), p(hw, -hd), p(hw, hd), p(-hw, hd))
        val list = ArrayList<RoomScan.Plane>()
        list += RoomScan.Plane(false, 0f, rect(cx, cz, hw - 0.1f, hd - 0.1f, rot))          // pol
        for (i in 0..3) { val (ax, az) = corners[i]; val (bx, bz) = corners[(i + 1) % 4]; list += wall(ax, az, bx, bz) }
        if (withTable) { val (tx, tz) = p(1.0f, -1.2f); list += RoomScan.Plane(false, 0.75f, rect(tx, tz, 0.5f, 0.35f, rot)) }
        list += RoomScan.Plane(false, 2.5f, rect(cx, cz, 1f, 1f, rot))                          // ship — e'tiborsiz
        return list
    }

    @Test fun roomTransformsAndPlays() {
        val rnd = Random(7)
        repeat(40) { trial ->
            val roomRot = rnd.nextFloat() * 2 * PI.toFloat()
            val cx = rnd.nextFloat() * 6 - 3; val cz = rnd.nextFloat() * 6 - 3
            // O'yinchi xona ichida, eshik tomonda.
            val c = cos(roomRot); val s = sin(roomRot)
            val px = cx + c * 0f + s * 1.8f; val pz = cz - s * 0f + c * 1.8f
            // Skan oxirida o'yinchi xona ichiga qarab turadi (±60°): ekranda shunday so'raladi.
            val toCenter = kotlin.math.atan2(-(cx - px), -(cz - pz))
            val yaw = toCenter + (rnd.nextFloat() - 0.5f) * 2.1f
            val r = RoomScan.build(room(roomRot, cx, cz), px, pz, yaw, 1.5f)
            assertTrue(r.floorFound)
            assertEquals(0f, r.floorY, 1e-4f)
            assertEquals(4, r.wallCount)
            assertEquals(1, r.furnitureCount)
            // Maydon taxminan xona maydoniga teng (burilgan bo'lsa AABB kattaroq).
            val area = (r.maxX - r.minX) * (r.maxZ - r.minZ)
            assertTrue("maydon $area", area > 15f && area < 70f)
            // Devor bo'laklari: perimetr 19.6 m / 0.25 ≈ 78.
            val pieces = r.walls.count { it.kind == Box.Kind.REAL && it.h > 2f }
            assertTrue("bo'laklar $pieces", pieces in 60..90)
            // O'yinchi turgan joy bo'sh.
            assertTrue(r.walls.none { it.contains(0f, 0f, 0.3f) })
            val map = r.map(trial)
            assertTrue("$trial: ${Arena.validate(map)}", Arena.validate(map).isEmpty())
        }
    }

    @Test fun noPlanesGivesDefaultRoom() {
        val r = RoomScan.build(emptyList(), 0f, 0f, 0f, 1.5f)
        assertTrue(!r.floorFound)
        assertEquals(-2f, r.minX); assertEquals(2f, r.maxX)
        assertTrue(Arena.validate(r.map()).isEmpty())
    }

    @Test fun facingMapsToMinusZ() {
        // Oldinda (qarash tomonida) 2 m da devor: o'yinda z ≈ −2 da bo'lishi kerak.
        val yaw = 1.1f
        val fx = -sin(yaw); val fz = -cos(yaw)
        val rx = cos(yaw); val rz = -sin(yaw)
        val ax = fx * 2 - rx * 1.5f; val az = fz * 2 - rz * 1.5f
        val bx = fx * 2 + rx * 1.5f; val bz = fz * 2 + rz * 1.5f
        val r = RoomScan.build(listOf(wall(ax, az, bx, bz)), 0f, 0f, yaw, 1.5f)
        assertTrue(r.walls.isNotEmpty())
        for (b in r.walls) assertEquals(-2f, (b.z0 + b.z1) / 2, 0.05f)
    }
}

package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*

class ScanTest {
    @Test fun `devor bir tekislikda chiqadi, takror kadr nuqta qoshmaydi, PLY yoziladi`() {
        val s = Scan(); val cam = Pose(Vec3(0f, 1.5f, 0f))
        val a = s.capture(cam, 1.1f, .75f, { _, _ -> 1.2f }, { _, _ -> 0x336699 }); assertTrue(a > 1000)
        for (i in 0 until s.count) assertEquals(-1.2f, s.point(i).z, .02f)
        assertEquals("o‘sha kadr qayta — yangi nuqta yo‘q", 0, s.capture(cam, 1.1f, .75f, { _, _ -> 1.2f }, { _, _ -> 0x336699 }))
        val b = s.capture(Pose(Vec3(0f, 1.5f, 0f), Game.axisY(.6f)), 1.1f, .75f, { u, _ -> if (u > .5f) 1.5f else null }, { _, _ -> 0xff0000 }); assertTrue(b > 0)
        assertEquals(0x336699, s.color(0)); val ply = s.ply(); assertTrue(ply.startsWith("ply\n")); assertEquals(s.count + 11, ply.trim().lines().size)
        val v = ScanView(s); v.update(GameInput(emptyList(), View3(1080f, 2100f, 1.2f, v.camera), .016f, 0)); assertTrue(v.items.size in 100..6100)
    }
}

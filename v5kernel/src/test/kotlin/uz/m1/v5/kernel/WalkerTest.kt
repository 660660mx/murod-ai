package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.car.CarPhysics
import uz.m1.v5.kernel.car.Walker
import kotlin.math.PI
import kotlin.math.hypot

class WalkerTest {
    @Test fun walksAndRunsAtHumanSpeedFacingMotion() {
        val w = Walker()
        repeat(120) { w.step(1 / 60f, 0f, 1f, false, 0f) }   // 2 s oldinga (kamera −Z ga qaraydi)
        assertEquals(Walker.WALK, w.speed, 0.05f)
        assertTrue("oldinga (−Z) yurdi: ${w.z}", w.z < -2.4f && kotlin.math.abs(w.x) < 0.01f)
        assertEquals(0f, w.yaw, 0.02f)
        repeat(120) { w.step(1 / 60f, 1f, 0f, true, 0f) }    // o'ngga yugurish
        assertEquals(Walker.RUN, w.speed, 0.1f)
        assertEquals(-(PI / 2).toFloat(), w.yaw, 0.05f)       // o'ngga (+X) qaraydi: oldinga (−sin, −cos) = (1, 0)
        repeat(30) { w.step(1 / 60f, 0f, 0f, false, 0f) }
        assertTrue("to'xtadi: ${w.speed}", w.speed < 0.05f)
    }

    @Test fun cameraRelativeJoystick() {
        val w = Walker()
        // Kamera sharqqa (+X) qaraydi: yaw −90°. Joystik oldinga → +X.
        repeat(60) { w.step(1 / 60f, 0f, 1f, false, -(PI / 2).toFloat()) }
        assertTrue(w.x > 1f && kotlin.math.abs(w.z) < 0.01f)
    }

    @Test fun cannotWalkThroughBuildingsOrCars() {
        val w = Walker(); w.place(0f, 5f, 0f)
        val xs = floatArrayOf(-3f, 3f, 3f, -3f); val zs = floatArrayOf(-3f, -3f, 3f, 3f)
        repeat(300) { w.step(1 / 60f, 0f, 1f, true, 0f); w.pushFromPolygon(xs, zs) }
        assertTrue("devor oldida to'xtadi: z=${w.z}", w.z >= 3f + Walker.R - 0.01f)
        // Devor bo'ylab sirpanib yuradi.
        repeat(60) { w.step(1 / 60f, 1f, 1f, false, 0f); w.pushFromPolygon(xs, zs) }
        assertTrue(w.x > 0.5f && w.z >= 3f + Walker.R - 0.01f)
        // Mashina: (10, 0), shimolga qaragan (yaw 0), 4.5 × 1.8.
        val v = Walker(); v.place(14f, 0f, 0f)
        repeat(300) { v.step(1 / 60f, -1f, 0f, false, 0f); v.pushFromBox(10f, 0f, 0f, 4.5f, 1.8f) }
        assertTrue("mashina yonida: x=${v.x}", v.x >= 10f + 0.9f + Walker.R - 0.02f)
    }

    @Test fun entersOnlyNearDriverDoorAndStopped() {
        val car = CarPhysics(); car.place(0f, 0f, 0f)            // shimolga (−Z) qaragan
        val (dx, dz) = Walker.door(car)
        assertTrue("eshik chapda: $dx", dx < -1f)
        val w = Walker(); w.place(dx - 0.5f, dz, 0f)
        assertTrue(w.canEnter(car))
        w.place(4f, 0f, 0f)
        assertFalse(w.canEnter(car))
        assertTrue(hypot(4f - dx, dz) > Walker.ENTER)
    }
}

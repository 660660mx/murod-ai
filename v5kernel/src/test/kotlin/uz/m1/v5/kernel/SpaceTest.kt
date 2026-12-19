package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.gesture.PalmGestures
import uz.m1.v5.kernel.space.SpaceLayout
import uz.m1.v5.kernel.space.Spring
import kotlin.math.abs
import kotlin.random.Random

class SpaceLayoutTest {
    @Test fun centeredWindowFillsItsWidth() {
        val s = SpaceLayout()
        val w = s.add(0f, 60f)
        val p = s.place(1000f, 2000f).first { it.id == w.id }
        assertEquals(500f, p.cx, 0.5f)
        assertEquals(1000f * 60f / 70f, p.width, 1f)
        assertEquals(0f, p.rotationY, 1e-4f)
    }

    @Test fun sideWindowsAreSmallerAndTurned() {
        val s = SpaceLayout()
        s.add(0f); val right = s.add(50f)
        val p = s.place(1000f, 2000f).first { it.id == right.id }
        assertTrue(p.cx > 500f)
        assertTrue(p.scale < 1f)
        assertTrue(p.rotationY > 0f)
    }

    @Test fun newWindowsDoNotOverlap() {
        val s = SpaceLayout()
        repeat(5) { s.add() }
        val ws = s.windows
        for (i in ws.indices) for (j in i + 1 until ws.size) {
            val gap = abs(SpaceLayout.angleDiff(ws[i].yaw, ws[j].yaw))
            assertTrue("oynalar ustma-ust: $gap", gap >= (ws[i].widthDeg + ws[j].widthDeg) / 2f)
        }
    }

    @Test fun focusTurnsCameraTheShortWay() {
        val s = SpaceLayout()
        s.camera.snap(170f)
        val w = s.add(-170f)
        s.focus(w.id)
        assertEquals(190f, s.camera.target, 1e-3f)
        repeat(120) { s.step(1 / 60f) }
        assertEquals(w.id, s.focused()?.id)
    }

    @Test fun farWindowsHidden() {
        val s = SpaceLayout()
        val w = s.add(150f)
        assertTrue(!s.place(1000f, 2000f).first { it.id == w.id }.visible)
    }

    @Test fun springSettlesWithoutOvershootAtAnyFrameRate() {
        for (dt in floatArrayOf(1 / 120f, 1 / 60f, 1 / 20f)) {
            val sp = Spring(0f, 60f).apply { target = 100f }
            var max = 0f
            repeat((3f / dt).toInt()) { max = maxOf(max, sp.step(dt)) }
            assertTrue("dt=$dt max=$max", max <= 100.01f)
            assertEquals(100f, sp.value, 0.5f)
        }
    }
}

class PalmGesturesTest {
    private fun pose(x: Float, y: Float, shape: HandShape = HandShape.OPEN) =
        HandPose(Side.RIGHT, 0.95f, FloatArray(5), 1f, Vec2(x, y), shape)

    @Test fun swipeRightDetectedOnce() {
        val g = PalmGestures()
        val out = (0..10).mapNotNull { i -> g.update(pose(0.3f + i * 0.04f, 0.5f), i * 33L) }
        assertEquals(listOf(PalmGestures.Gesture.SWIPE_RIGHT), out)
    }

    @Test fun swipeUp() {
        val g = PalmGestures()
        val out = (0..8).mapNotNull { i -> g.update(pose(0.5f, 0.7f - i * 0.04f), i * 33L) }
        assertEquals(listOf(PalmGestures.Gesture.SWIPE_UP), out)
    }

    @Test fun holdDetected() {
        val g = PalmGestures()
        val r = Random(2)
        val out = (0..40).mapNotNull { i -> g.update(pose(0.5f + r.nextFloat() * 0.002f, 0.5f), i * 33L) }
        assertEquals(listOf(PalmGestures.Gesture.HOLD), out)
    }

    @Test fun slowDriftIsNotASwipe() {
        val g = PalmGestures()
        // 1 soniyada 0.2 siljish: kursor harakati, siltash emas.
        val out = (0..30).mapNotNull { i -> g.update(pose(0.3f + i * 0.0066f, 0.5f), i * 33L) }
        assertTrue(out.none { it != PalmGestures.Gesture.HOLD })
    }

    @Test fun pinchingHandIgnored() {
        val g = PalmGestures()
        val out = (0..10).mapNotNull { i -> g.update(pose(0.3f + i * 0.05f, 0.5f, HandShape.PINCH), i * 33L) }
        assertNull(out.firstOrNull())
    }
}

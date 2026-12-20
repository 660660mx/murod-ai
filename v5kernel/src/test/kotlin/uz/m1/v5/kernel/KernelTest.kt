package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class OneEuroTest {
    @Test fun jitterIsSuppressedWhenStill() {
        val r = Random(1)
        val c = CursorMapper.Config()
        val f = OneEuro(c.minCutoff, c.beta, c.dCutoff)
        val out = (0 until 600).map { f.filter(0.5f + (r.nextFloat() - 0.5f) * 0.01f, 1 / 30f) }.drop(30)
        val mean = out.average()
        val sd = sqrt(out.map { (it - mean) * (it - mean) }.average())
        // Kirish titrashi ±0.005 (sd ≈ 0.0029). Kursor sozlamasida chiqish ~3 baravar tinchroq.
        println("Titrash: kirish sd=0.00289, chiqish sd=$sd")
        assertTrue("sd=$sd", sd < 0.001)
    }

    @Test fun fastMotionHasLittleLag() {
        val c = CursorMapper.Config()
        val f = OneEuro(c.minCutoff, c.beta, c.dCutoff)
        var last = 0f
        for (i in 0..30) last = f.filter(i / 30f, 1 / 30f) // 1 ekran/soniya
        assertTrue("lag=${1f - last}", 1f - last < 0.06f)
    }

    @Test fun twoDimensionalMatchesScalarOnAxis() {
        val a = OneEuro(1f, 5f)
        val b = OneEuro2(1f, 5f)
        for (i in 0..20) {
            val x = i * 0.03f
            assertEquals(a.filter(x, 1 / 30f), b.filter(Vec2(x, 0f), 1 / 30f).x, 1e-5f)
        }
    }
}

class HandAnalysisTest {
    @Test fun openHandIsOpen() {
        val p = HandAnalysis.analyze(SynthHand.make(curl = 0f))
        for (i in 1..4) assertTrue("curl[$i]=${p.curls[i]}", p.curls[i] < 0.2f)
        assertEquals(HandShape.OPEN, p.shape)
        assertTrue(p.pinch > 0.6f)
    }

    @Test fun fistIsFist() {
        val p = HandAnalysis.analyze(SynthHand.make(curl = 1f))
        for (i in 1..4) assertTrue("curl[$i]=${p.curls[i]}", p.curls[i] > 0.7f)
        assertEquals(HandShape.FIST, p.shape)
    }

    @Test fun pointingIsPoint() {
        val p = HandAnalysis.analyze(SynthHand.make(curl = 1f, indexCurl = 0f))
        assertEquals(HandShape.POINT, p.shape)
    }

    @Test fun pinchIsPinch() {
        val p = HandAnalysis.analyze(SynthHand.make(pinch = 1f))
        assertTrue("pinch=${p.pinch}", p.pinch < 0.1f)
        assertEquals(HandShape.PINCH, p.shape)
    }

    @Test fun anchorBarelyMovesWhenPinching() {
        val a = HandAnalysis.analyze(SynthHand.make(pinch = 0f)).anchor
        val b = HandAnalysis.analyze(SynthHand.make(pinch = 1f)).anchor
        assertTrue(a.dist(b) < 1e-4f)
    }

    @Test fun curlIsScaleInvariant() {
        val a = HandAnalysis.analyze(SynthHand.make(curl = 0.5f, scale = 0.1f)).curls
        val b = HandAnalysis.analyze(SynthHand.make(curl = 0.5f, scale = 0.3f)).curls
        for (i in 0..4) assertEquals(a[i], b[i], 1e-3f)
    }
}

class PinchDetectorTest {
    @Test fun singleFrameDipDoesNotClick() {
        val d = PinchDetector()
        val seq = listOf(0.9f, 0.9f, 0.2f, 0.9f, 0.9f)
        assertTrue(seq.map { d.update(it, 0.9f) }.none { it == PinchDetector.Edge.DOWN })
    }

    @Test fun noiseAroundThresholdGivesOneClick() {
        val d = PinchDetector()
        val r = Random(3)
        val edges = mutableListOf<PinchDetector.Edge>()
        repeat(5) { edges += d.update(0.9f, 0.9f) }
        // Chimchilangan, lekin qiymat chegaraning ikki tomonida titraydi (0.25..0.42).
        repeat(40) { edges += d.update(0.25f + r.nextFloat() * 0.17f, 0.9f) }
        repeat(5) { edges += d.update(0.9f, 0.9f) }
        assertEquals(1, edges.count { it == PinchDetector.Edge.DOWN })
        assertEquals(1, edges.count { it == PinchDetector.Edge.UP })
    }

    @Test fun lostHandCancelsInsteadOfClicking() {
        val d = PinchDetector()
        repeat(3) { d.update(0.1f, 0.9f) }
        assertTrue(d.isDown)
        assertEquals(PinchDetector.Edge.CANCEL, d.update(null, 0f))
        assertTrue(!d.isDown)
    }

    @Test fun lowConfidenceNeverClicks() {
        val d = PinchDetector()
        assertTrue((0 until 10).map { d.update(0.1f, 0.3f) }.none { it == PinchDetector.Edge.DOWN })
    }
}

class CursorTest {
    @Test fun regionMapsToFullScreen() {
        val c = CursorMapper()
        assertEquals(Vec2(0f, 0f), c.mapRegion(Vec2(0.0f, 0.0f)))
        assertEquals(Vec2(1f, 1f), c.mapRegion(Vec2(1f, 1f)))
        val mid = c.mapRegion(Vec2((0.14f + 0.86f) / 2, (0.10f + 0.78f) / 2))
        assertEquals(0.5f, mid.x, 1e-5f); assertEquals(0.5f, mid.y, 1e-5f)
    }

    @Test fun samplesBetweenFramesMoveSmoothly() {
        val c = CursorMapper().apply { width = 1000f; height = 1000f }
        var t = 0L
        for (i in 0..20) { c.update(Vec2(0.2f + i * 0.01f, 0.4f), t); t += 33 }
        val last = t - 33
        val a = c.sample(last)!!
        val b = c.sample(last + 16)!!
        assertTrue("kursor oldinga yurishi kerak: ${a.x} -> ${b.x}", b.x > a.x)
        assertTrue("sakrash yo'q", b.x - a.x < 20f)
    }

    @Test fun hiddenWhenTrackingStops() {
        val c = CursorMapper()
        c.update(Vec2(0.5f, 0.5f), 0)
        assertNotNull(c.sample(100))
        assertNull(c.sample(1000))
    }

    @Test fun holdPinsCursor() {
        val c = CursorMapper().apply { width = 1000f; height = 1000f }
        c.update(Vec2(0.5f, 0.5f), 0)
        c.update(Vec2(0.5f, 0.5f), 33)
        c.setHold(1f, 33)
        val pinned = c.sample(33)!!
        c.update(Vec2(0.6f, 0.5f), 66)
        assertEquals(pinned.x, c.sample(66)!!.x, 0.01f)
    }
}

class TargetAssistTest {
    @Test fun pullsTowardNearbyTarget() {
        val a = TargetAssist().apply { targets = listOf(Rect(100f, 100f, 200f, 200f)) }
        val (p, t) = a.apply(Vec2(220f, 150f))
        assertNotNull(t)
        assertTrue(p.x < 220f)
    }

    @Test fun ignoresFarTarget() {
        val a = TargetAssist().apply { targets = listOf(Rect(100f, 100f, 200f, 200f)) }
        val (p, t) = a.apply(Vec2(500f, 500f))
        assertNull(t)
        assertEquals(Vec2(500f, 500f), p)
    }
}

class HeadTest {
    private fun yawMatrix(deg: Float, tx: Float = 0f, tz: Float = -40f): FloatArray {
        val r = Math.toRadians(deg.toDouble())
        val c = kotlin.math.cos(r).toFloat(); val s = kotlin.math.sin(r).toFloat()
        // Ustun bo'yicha Ry va siljish.
        return floatArrayOf(c, 0f, -s, 0f, 0f, 1f, 0f, 0f, s, 0f, c, 0f, tx, 0f, tz, 1f)
    }

    @Test fun yawFromMatrix() {
        val f = FaceObs(1f, emptyList(), yawMatrix(30f), emptyMap())
        assertEquals(30f, abs(HeadAnalysis.analyze(f).yaw), 0.5f)
        assertEquals(40f, HeadAnalysis.analyze(f).eye.z, 0.01f)
    }

    @Test fun mirroringFlipsX() {
        val f = FaceObs(1f, emptyList(), yawMatrix(0f, tx = 5f), emptyMap())
        assertEquals(-5f, HeadAnalysis.analyze(f, mirrored = true).eye.x, 1e-4f)
        assertEquals(5f, HeadAnalysis.analyze(f, mirrored = false).eye.x, 1e-4f)
    }

    @Test fun landmarkFallbackDistance() {
        // Ko'zlar orasi kadr kengligining 0.18 qismi, tik old kamera (~53°) ≈ 50 sm.
        val e = HeadAnalysis.eyeFromLandmarks(Vec2(0.41f, 0.5f), Vec2(0.59f, 0.5f))
        assertEquals(50f, e.z, 1f)
        assertEquals(0f, e.x, 0.01f)
        // Ko'zgu kadrda yuz o'ngga va yuqoriga siljisa, ko'z ham o'ngga (+x) va yuqoriga (+y).
        val m = HeadAnalysis.eyeFromLandmarks(Vec2(0.51f, 0.4f), Vec2(0.69f, 0.4f))
        assertTrue(m.x > 4f && m.y > 4f)
        assertEquals(50f, m.z, 1f)
    }

    @Test fun frustumShiftsOppositeToEye() {
        val p = HeadParallax()
        val c = p.frustum(1f, Vec3(0f, 0f, 40f))
        assertEquals(-c[0], c[1], 1e-5f)
        val moved = p.frustum(1f, Vec3(3f, 0f, 40f))
        // Ko'z o'ngga yurdi: ekranning chap cheti ko'zdan uzoqlashadi.
        assertTrue(moved[0] < c[0] && moved[1] < c[1])
    }

    @Test fun parallaxCalibratesNeutral() {
        val p = HeadParallax(neutralFrames = 5)
        var t = 0L
        repeat(5) { p.update(Vec3(2f, 1f, 45f), t); t += 33 }
        assertTrue(p.calibrated)
        repeat(30) { p.update(Vec3(2f, 1f, 45f), t); t += 33 }
        assertEquals(0f, p.eye.x, 0.01f)
        assertEquals(40f, p.eye.z, 0.1f)
    }
}

class MetricsTest {
    @Test fun rateMeterMeasuresFps() {
        val m = RateMeter()
        var t = 0L
        repeat(90) { m.tick(t); t += 33 }
        assertEquals(30.3f, m.rate(t - 33), 1.5f)
    }

    @Test fun rateDropsToZeroWhenIdle() {
        val m = RateMeter()
        m.tick(0); m.tick(33)
        assertEquals(0f, m.rate(5000), 1e-5f)
    }

    @Test fun percentiles() {
        val s = LatencyStats()
        for (i in 1..100) s.add(i.toFloat())
        assertEquals(50f, s.percentile(0.5f), 1.01f)
        assertEquals(95f, s.percentile(0.95f), 1.01f)
    }

    @Test fun jankCounted() {
        val j = JankMeter()
        var t = 0L
        repeat(10) { j.frame(t); t += 16_600_000 }
        j.frame(t + 40_000_000)
        assertEquals(1, j.janks)
    }
}

class QualityGovernorTest {
    @Test fun downgradesWhenSlowAndRecoversSlowly() {
        val g = QualityGovernor()
        var t = 0L
        var changed: QualityGovernor.Tier? = null
        while (t < 3000) { changed = g.update(t, 18f, 0) ?: changed; t += 100 }
        assertEquals(QualityGovernor.Tier.MEDIUM, changed)
        // 5 soniya yaxshi: hali ko'tarilmaydi.
        val start = t
        while (t < start + 5000) { assertNull(g.update(t, 30f, 0)); t += 100 }
        while (t < start + 9000) { g.update(t, 30f, 0); t += 100 }
        assertEquals(QualityGovernor.Tier.HIGH, g.tier)
    }

    @Test fun heatDowngrades() {
        val g = QualityGovernor()
        var t = 0L
        while (t <= 2100) { g.update(t, 30f, 4); t += 100 }
        assertEquals(QualityGovernor.Tier.MEDIUM, g.tier)
    }
}

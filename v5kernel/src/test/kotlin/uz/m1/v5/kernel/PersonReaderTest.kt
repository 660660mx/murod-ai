package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonReaderTest {
    // Tik turgan odam (kadr 3:4, ko'zgulanmagan: odamning chap tomoni tasvirda o'ngda).
    private fun standing(): MutableList<Vec3> {
        val p = MutableList(33) { Vec3(0.5f, 0.5f, 0f) }
        fun set(i: Int, x: Float, y: Float) { p[i] = Vec3(x, y, 0f) }
        set(PoseIdx.NOSE, 0.5f, 0.15f)
        set(PoseIdx.L_EAR, 0.55f, 0.14f); set(PoseIdx.R_EAR, 0.45f, 0.14f)
        set(PoseIdx.L_SHOULDER, 0.62f, 0.25f); set(PoseIdx.R_SHOULDER, 0.38f, 0.25f)
        set(PoseIdx.L_ELBOW, 0.66f, 0.38f); set(PoseIdx.R_ELBOW, 0.34f, 0.38f)
        set(PoseIdx.L_WRIST, 0.67f, 0.5f); set(PoseIdx.R_WRIST, 0.33f, 0.5f)
        set(PoseIdx.L_HIP, 0.58f, 0.52f); set(PoseIdx.R_HIP, 0.42f, 0.52f)
        set(PoseIdx.L_KNEE, 0.58f, 0.7f); set(PoseIdx.R_KNEE, 0.42f, 0.7f)
        set(PoseIdx.L_ANKLE, 0.58f, 0.88f); set(PoseIdx.R_ANKLE, 0.42f, 0.88f)
        set(PoseIdx.L_HEEL, 0.58f, 0.9f); set(PoseIdx.R_HEEL, 0.42f, 0.9f)
        set(PoseIdx.L_FOOT, 0.6f, 0.93f); set(PoseIdx.R_FOOT, 0.40f, 0.93f)
        return p
    }

    private fun obs(p: List<Vec3>) = PoseObs(p, List(33) { 0.95f })

    @Test fun standingIsNeutral() {
        val b = BodyAnalysis.analyze(obs(standing()))
        assertEquals(0f, b.shoulderTilt, 1f)
        assertEquals(180f, b.leftKneeDeg, 2f)
        assertTrue("cho'kkalamagan: ${b.squat}", b.squat < 0.2f)
        assertFalse(b.leftArmUp || b.rightArmUp)
        assertEquals(null, b.liftedFoot)
    }

    @Test fun armsUpAndOut() {
        val p = standing()
        p[PoseIdx.L_WRIST] = Vec3(0.64f, 0.05f, 0f); p[PoseIdx.L_ELBOW] = Vec3(0.64f, 0.15f, 0f)
        val b = BodyAnalysis.analyze(obs(p))
        assertTrue(b.leftArmUp); assertFalse(b.rightArmUp)
        val q = standing()
        q[PoseIdx.L_ELBOW] = Vec3(0.75f, 0.25f, 0f); q[PoseIdx.L_WRIST] = Vec3(0.9f, 0.25f, 0f)
        q[PoseIdx.R_ELBOW] = Vec3(0.25f, 0.25f, 0f); q[PoseIdx.R_WRIST] = Vec3(0.1f, 0.25f, 0f)
        assertTrue(BodyAnalysis.analyze(obs(q)).armsOut)
    }

    @Test fun squatDetected() {
        val p = standing()
        // Sonlar pastga tushgan, tizzalar oldinga-yonga chiqqan.
        p[PoseIdx.L_HIP] = Vec3(0.58f, 0.66f, 0f); p[PoseIdx.R_HIP] = Vec3(0.42f, 0.66f, 0f)
        p[PoseIdx.L_KNEE] = Vec3(0.7f, 0.7f, 0f); p[PoseIdx.R_KNEE] = Vec3(0.3f, 0.7f, 0f)
        p[PoseIdx.L_SHOULDER] = Vec3(0.62f, 0.4f, 0f); p[PoseIdx.R_SHOULDER] = Vec3(0.38f, 0.4f, 0f)
        val b = BodyAnalysis.analyze(obs(p))
        assertTrue("cho'kkalash ${b.squat}", b.squat > 0.55f)
        assertTrue(b.leftKneeDeg < 120f)
    }

    @Test fun shoulderTiltAndLiftedFoot() {
        val p = standing()
        p[PoseIdx.L_SHOULDER] = Vec3(0.62f, 0.21f, 0f) // chap yelka (tasvirda o'ngda) balandroq
        val b = BodyAnalysis.analyze(obs(p))
        assertTrue("qiyalik ${b.shoulderTilt}", b.shoulderTilt > 5f)
        val q = standing()
        q[PoseIdx.R_ANKLE] = Vec3(0.42f, 0.74f, 0f); q[PoseIdx.R_KNEE] = Vec3(0.44f, 0.64f, 0f)
        assertEquals(Side.RIGHT, BodyAnalysis.analyze(obs(q)).liftedFoot)
    }

    private fun hand(curls: FloatArray, thumbUp: Boolean = false): HandObs {
        // Tik qo'l: bilak pastda, barmoqlar yuqoriga. Bukilgan barmoq kaft tomon qaytadi.
        val p = MutableList(21) { Vec3(0f, 0f, 0f) }
        val wrist = Vec3(0.5f, 0.8f, 0f)
        p[0] = wrist
        val bases = floatArrayOf(0.43f, 0.46f, 0.5f, 0.54f, 0.58f)
        for (f in 0..4) {
            val j = HandIdx.FINGERS[f]
            val bx = bases[f]; val by = if (f == 0) 0.72f else 0.6f
            var x = bx; var y = by
            p[j[0]] = Vec3(x, y, 0f)
            var ang = if (f == 0) -2.4f else -Math.PI.toFloat() / 2
            if (f == 0 && thumbUp) ang = -Math.PI.toFloat() / 2
            val bendStep = curls[f] * (if (f == 0) 0.9f else 1.3f)
            for (k in 1..3) {
                ang += bendStep
                x += 0.04f * kotlin.math.cos(ang); y += 0.04f * kotlin.math.sin(ang)
                p[j[k]] = Vec3(x, y, 0f)
            }
        }
        return HandObs(Side.RIGHT, 0.95f, p, null)
    }

    @Test fun gestures() {
        assertEquals(HandGesture.OPEN, PersonReader.hand(hand(floatArrayOf(0f, 0f, 0f, 0f, 0f))).gesture)
        assertEquals(HandGesture.VICTORY, PersonReader.hand(hand(floatArrayOf(0.9f, 0f, 0f, 0.95f, 0.95f))).gesture)
        assertEquals(HandGesture.THUMBS_UP, PersonReader.hand(hand(floatArrayOf(0f, 0.95f, 0.95f, 0.95f, 0.95f), thumbUp = true)).gesture)
        assertEquals(5, PersonReader.hand(hand(floatArrayOf(0f, 0f, 0f, 0f, 0f))).fingers)
    }

    @Test fun mouthPixelsTeethAndTongue() {
        // Sun'iy kadr: teri rangi, og'iz ichi oq (tish) yoki qizil (til).
        val w = 200; val h = 200
        val mesh = FloatArray(478 * 2) { 0.5f }
        // Ichki lab aylanasi: markaz (0.5,0.6), radius 0.08×0.04.
        for ((k, idx) in FaceDetailAnalysis.INNER_LIPS.withIndex()) {
            val a = k * 2 * Math.PI / FaceDetailAnalysis.INNER_LIPS.size
            mesh[idx * 2] = 0.5f + 0.08f * kotlin.math.cos(a).toFloat()
            mesh[idx * 2 + 1] = 0.6f + 0.04f * kotlin.math.sin(a).toFloat()
        }
        for ((k, idx) in FaceDetailAnalysis.LOWER_LIP_OUTER.withIndex()) {
            mesh[idx * 2] = 0.4f + 0.02f * k; mesh[idx * 2 + 1] = 0.66f
        }
        mesh[205 * 2] = 0.3f; mesh[205 * 2 + 1] = 0.55f
        val skin = 0xFFD2A07C.toInt()
        fun inMouth(x: Int, y: Int) = ((x / 200f - 0.5f) / 0.08f).let { it * it } + ((y / 200f - 0.6f) / 0.04f).let { it * it } < 1f
        val teeth = FaceDetailAnalysis.mouthPixels({ x, y -> if (inMouth(x, y)) 0xFFF2F0EA.toInt() else skin }, w, h, mesh)!!
        assertTrue("tish ${teeth.teeth}", teeth.teeth > 0.8f)
        val tongue = FaceDetailAnalysis.mouthPixels({ x, y -> if (inMouth(x, y)) 0xFFC8505A.toInt() else skin }, w, h, mesh)!!
        assertTrue("til ${tongue.tongue}", tongue.tongue > 0.8f)
        val out = FaceDetailAnalysis.mouthPixels({ x, y -> if (y > 133) 0xFFC8404A.toInt() else skin }, w, h, mesh)!!
        assertTrue("chiqarilgan til ${out.below}", out.below > 0.6f)
    }
}

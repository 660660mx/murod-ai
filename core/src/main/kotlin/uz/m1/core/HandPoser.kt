package uz.m1.core

/** Anatomik qo‘l: barmoq bukilishlaridan 21 nuqta, raqib qo‘li va sinovlar uchun (to'g'ri kinematika). */
object HandPoser {
    /** [curl] — bosh barmoqdan jimjiloqqacha 0..1; [pinch] — ko'rsatkich uchi bosh barmoq uchiga qancha yaqin. */
    fun points(
        side: Side = Side.RIGHT, curl: List<Float> = List(5) { 0.05f }, pose: Pose = Pose.IDENTITY,
        pinch: Float = 0f, scale: Float = 1f,
    ): List<Vec3> {
        val r = RestHand.joints
        val out = r.toMutableList()
        for (f in 1..4) {
            val s = f * 4 + 1
            var rot = Quat.IDENTITY
            for (k in 0..2) {
                // Kaft tomonga (-z) bukilish: +y -> -z, ya'ni x o'qi atrofida manfiy.
                val deg = floatArrayOf(85f, 100f, 65f)[k] * curl[f]
                rot = rot * Quat.axis(Vec3(1f, 0f, 0f), Math.toRadians(-deg.toDouble()).toFloat())
                out[s + k + 1] = out[s + k] + rot.rotate(r[s + k + 1] - r[s + k])
            }
        }
        var rot = Quat.IDENTITY
        for (k in 1..3) {
            val deg = floatArrayOf(18f, 45f, 60f)[k - 1] * curl[0]
            rot = rot * Quat.axis(Vec3(0.35f, 1f, 0.1f), Math.toRadians(deg.toDouble()).toFloat()) *
                Quat.axis(Vec3(0f, 0f, 1f), Math.toRadians((-deg * 0.9f).toDouble()).toFloat())
            out[k + 1] = out[k] + rot.rotate(r[k + 1] - r[k])
        }
        if (pinch > 0) {
            val meet = Vec3(-0.036f, 0.118f, -0.052f)
            for (chain in listOf(intArrayOf(1, 2, 3, 4), intArrayOf(5, 6, 7, 8))) {
                val goal = meet + Vec3(0f, 0f, if (chain[0] == 1) -0.004f else 0.004f)
                ik(out, chain, lerp(out[chain[3]], goal, pinch))
            }
        }
        val m = if (side == Side.LEFT) -1f else 1f
        return out.map { pose.apply(Vec3(it.x * m, it.y, it.z) * scale) }
    }

    private fun ik(p: MutableList<Vec3>, c: IntArray, goal: Vec3) { // FABRIK
        val len = FloatArray(3) { (p[c[it + 1]] - p[c[it]]).length() }
        val root = p[c[0]]
        repeat(30) {
            p[c[3]] = goal
            for (i in 2 downTo 0) p[c[i]] = p[c[i + 1]] + (p[c[i]] - p[c[i + 1]]).normalized() * len[i]
            p[c[0]] = root
            for (i in 0..2) p[c[i + 1]] = p[c[i]] + (p[c[i + 1]] - p[c[i]]).normalized() * len[i]
        }
    }

    val FIST = listOf(0.75f, 0.95f, 0.95f, 0.95f, 0.95f)
    val POINT = listOf(0.7f, 0.04f, 0.9f, 0.92f, 0.92f)
}

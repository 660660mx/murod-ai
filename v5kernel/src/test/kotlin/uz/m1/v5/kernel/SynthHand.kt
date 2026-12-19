package uz.m1.v5.kernel

import kotlin.math.cos
import kotlin.math.sin

/** Sinovlar uchun sun'iy, anatomik jihatdan ishonarli qo'l. */
object SynthHand {
    /**
     * @param anchor qo'l tayanch nuqtasi tasvirda qayerda bo'lsin (0..1).
     * @param curl barmoqlar bukilishi 0..1 (bosh barmoqdan tashqari to'rttasi).
     * @param pinch 0 = bosh barmoq ochiq, 1 = ko'rsatkich uchiga tegdi.
     */
    fun make(
        anchor: Vec2 = Vec2(0.5f, 0.5f),
        scale: Float = 0.16f,
        curl: Float = 0f,
        indexCurl: Float = curl,
        pinch: Float = 0f,
        side: Side = Side.RIGHT,
        score: Float = 0.95f,
    ): HandObs {
        val pts = build(1f, curl, indexCurl, pinch)
        val img0 = pts.map { Vec3(it.x * scale, it.y * scale, it.z * scale) }
        val a = img0[HandIdx.INDEX_MCP].xy() * 0.45f + img0[HandIdx.MIDDLE_MCP].xy() * 0.35f + img0[HandIdx.WRIST].xy() * 0.2f
        val off = anchor - a
        val img = img0.map { Vec3(it.x + off.x, it.y + off.y, it.z) }
        val world = pts.map { it * 0.09f }
        return HandObs(side, score, img, world)
    }

    private fun build(s: Float, curl: Float, indexCurl: Float, pinch: Float): List<Vec3> {
        val p = Array(21) { Vec3.ZERO }
        val mcp = listOf(Vec3(-0.35f, -0.95f, 0f), Vec3(0f, -1f, 0f), Vec3(0.3f, -0.93f, 0f), Vec3(0.55f, -0.8f, 0f))
        val segs = floatArrayOf(0.45f, 0.28f, 0.22f)
        for (f in 0 until 4) {
            val idx = HandIdx.FINGERS[f + 1]
            val c = if (f == 0) indexCurl else curl
            var pos = mcp[f] * s
            p[idx[0]] = pos
            var ang = 0f
            for (j in 0 until 3) {
                ang += c * 1.25f
                // Barmoq yuqoriga (-y) cho'zilgan, bukilganda kamera tomon (-z) egiladi.
                pos += Vec3(0f, -cos(ang), -sin(ang)) * (segs[j] * s * if (f == 3) 0.8f else 1f)
                p[idx[j + 1]] = pos
            }
        }
        p[HandIdx.WRIST] = Vec3.ZERO
        p[HandIdx.THUMB_CMC] = Vec3(-0.35f, -0.25f, 0f) * s
        p[HandIdx.THUMB_MCP] = Vec3(-0.6f, -0.45f, 0f) * s
        p[HandIdx.THUMB_IP] = Vec3(-0.78f, -0.65f, 0f) * s
        val open = Vec3(-0.95f, -0.85f, 0f) * s
        val target = p[HandIdx.INDEX_TIP] + Vec3(-0.02f, 0.02f, 0f) * s
        p[HandIdx.THUMB_TIP] = open + (target - open) * pinch
        return p.toList()
    }
}

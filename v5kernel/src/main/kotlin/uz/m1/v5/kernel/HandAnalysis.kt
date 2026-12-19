package uz.m1.v5.kernel

import kotlin.math.acos

/** Qo'lning shakli: kursor va bosish uchun yetarli, ishonchli sinflar. */
enum class HandShape { UNKNOWN, OPEN, FIST, POINT, PINCH }

/**
 * Bitta qo'l kadrining tahlili.
 * @param curls barmoq bukilishi 0 (to'g'ri) .. 1 (to'liq bukilgan): bosh, ko'rsatkich, o'rta, nomsiz, jimjiloq.
 * @param pinch bosh va ko'rsatkich barmoq uchlari orasidagi masofa / kaft uzunligi. Kichik qiymat = chimchilangan.
 * @param anchor kursor uchun tayanch nuqta (tasvirda, 0..1). Barmoq bukilganda deyarli siljimaydi.
 */
class HandPose(
    val side: Side,
    val score: Float,
    val curls: FloatArray,
    val pinch: Float,
    val anchor: Vec2,
    val shape: HandShape,
)

object HandAnalysis {
    /** Bukilish yig'indisi shu burchakka (radian) yetganda barmoq "to'liq bukilgan" hisoblanadi. */
    private const val FINGER_FULL_BEND = 3.6f
    private const val THUMB_FULL_BEND = 1.9f

    fun analyze(h: HandObs, pinchClosed: Float = PinchDetector.Config().enter): HandPose {
        // Dunyo (metr) nuqtalari qo'l kameraga burilganda ham burchaklarni to'g'ri beradi.
        val p = h.world ?: h.image
        val curls = FloatArray(5) { f -> fingerCurl(p, f) }
        val scale = p[HandIdx.WRIST].dist(p[HandIdx.MIDDLE_MCP]).coerceAtLeast(1e-4f)
        val pinch = p[HandIdx.THUMB_TIP].dist(p[HandIdx.INDEX_TIP]) / scale
        val img = h.image
        val anchor = img[HandIdx.INDEX_MCP].xy() * 0.45f +
            img[HandIdx.MIDDLE_MCP].xy() * 0.35f +
            img[HandIdx.WRIST].xy() * 0.20f
        return HandPose(h.side, h.score, curls, pinch, anchor, classify(curls, pinch, pinchClosed))
    }

    fun fingerCurl(p: List<Vec3>, finger: Int): Float {
        val j = HandIdx.FINGERS[finger]
        val base = p[HandIdx.WRIST]
        // Har bo'g'imdagi bukilish: oldingi va keyingi suyak orasidagi burchak (to'g'ri = 0).
        var bend = bendAt(base, p[j[0]], p[j[1]]) * (if (finger == 0) 0.5f else 1f)
        bend += bendAt(p[j[0]], p[j[1]], p[j[2]])
        bend += bendAt(p[j[1]], p[j[2]], p[j[3]])
        val full = if (finger == 0) THUMB_FULL_BEND else FINGER_FULL_BEND
        return clamp01(bend / full)
    }

    /** a→b va b→c yo'nalishlari orasidagi burchak, radian. */
    fun bendAt(a: Vec3, b: Vec3, c: Vec3): Float {
        val u = b - a
        val v = c - b
        val lu = u.length()
        val lv = v.length()
        if (lu < 1e-6f || lv < 1e-6f) return 0f
        return acos((u.dot(v) / (lu * lv)).coerceIn(-1f, 1f))
    }

    fun classify(c: FloatArray, pinch: Float, pinchClosed: Float): HandShape {
        val others = maxOf(c[2], c[3], c[4])
        val othersMin = minOf(c[2], c[3], c[4])
        return when {
            pinch < pinchClosed -> HandShape.PINCH
            c[1] < 0.3f && othersMin > 0.5f -> HandShape.POINT
            c[1] > 0.55f && othersMin > 0.55f -> HandShape.FIST
            c[1] < 0.35f && others < 0.35f -> HandShape.OPEN
            else -> HandShape.UNKNOWN
        }
    }
}

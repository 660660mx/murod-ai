package uz.m1.v5.kernel

/** Qaysi modellar yoqilgan. Har bo'lim faqat o'ziga keraklisini yoqadi (NF-03). */
enum class Feature { HAND, FACE, POSE }

enum class Side { LEFT, RIGHT }

/**
 * Bitta qo'l kuzatuvi.
 * @param image 21 nuqta, tasvirga nisbatan normallashgan (x,y 0..1, oldingi kamerada ko'zgu qilingan).
 * @param world 21 nuqta metrda, qo'l markaziga nisbatan (aylanishga chidamli o'lchovlar uchun). Bo'lmasligi mumkin.
 */
class HandObs(
    val side: Side,
    val score: Float,
    val image: List<Vec3>,
    val world: List<Vec3>?,
) {
    init { require(image.size == HandIdx.COUNT) { "Qo'lda 21 nuqta bo'lishi kerak" } }
}

/**
 * Yuz kuzatuvi.
 * @param keyPoints [HeadAnalysis.KP_LEFT_EYE], [HeadAnalysis.KP_RIGHT_EYE], [HeadAnalysis.KP_NOSE] tartibida.
 * @param mesh yuz to'ri nuqtalari x,y juftlarida (faqat chizish uchun), bo'lmasligi mumkin.
 * @param matrix yuzning kameraga nisbatan 4x4 o'zgartirish matritsasi (ustun bo'yicha, sm), bo'lmasligi mumkin.
 * @param blend yuz blendshape qiymatlari (0..1), nomlari MediaPipe'dagidek.
 */
class FaceObs(
    val score: Float,
    val keyPoints: List<Vec3>,
    val matrix: FloatArray?,
    val blend: Map<String, Float>,
    val mesh: FloatArray? = null,
    /** Og'iz ichi piksel tahlili (tish va til taxmini); kadr bo'lmasa null. */
    val mouth: MouthPixels? = null,
)

/**
 * Og'iz ichidagi piksellar ulushi: [teeth] — oqish, to'yinmagan (tish); [tongue] — qizg'ish-pushti (til);
 * [dark] — qorong'i bo'shliq. [below] — pastki labdan pastga chiqqan qizg'ish piksellar (til chiqarilgan).
 * Bu taxmin: model tish va tilni nuqta sifatida bermaydi.
 */
data class MouthPixels(val teeth: Float, val tongue: Float, val dark: Float, val below: Float)

/** Tana pozasi: 33 nuqta va har birining ko'rinish ishonchi. */
class PoseObs(
    val image: List<Vec3>,
    val visibility: List<Float>,
) {
    init { require(image.size == PoseIdx.COUNT && visibility.size == PoseIdx.COUNT) }
}

/**
 * Bitta kamera kadri bo'yicha natija.
 * @param timeMs kadr olingan vaqt (monoton soat, ms).
 * @param latencyMs kadr kelganidan natija tayyor bo'lguncha o'tgan vaqt.
 */
class TrackFrame(
    val timeMs: Long,
    val latencyMs: Float,
    val hands: List<HandObs> = emptyList(),
    val face: FaceObs? = null,
    val pose: PoseObs? = null,
    /** Tik holatdagi kadr eni/bo'yi (odatda 3:4 = 0.75). Nuqtalar shu kadrga nisbatan 0..1. */
    val aspect: Float = 0.75f,
) {
    fun hand(side: Side) = hands.firstOrNull { it.side == side }
}

/** MediaPipe qo'l nuqtalari tartibi. */
object HandIdx {
    const val COUNT = 21
    const val WRIST = 0
    const val THUMB_CMC = 1; const val THUMB_MCP = 2; const val THUMB_IP = 3; const val THUMB_TIP = 4
    const val INDEX_MCP = 5; const val INDEX_PIP = 6; const val INDEX_DIP = 7; const val INDEX_TIP = 8
    const val MIDDLE_MCP = 9; const val MIDDLE_PIP = 10; const val MIDDLE_DIP = 11; const val MIDDLE_TIP = 12
    const val RING_MCP = 13; const val RING_PIP = 14; const val RING_DIP = 15; const val RING_TIP = 16
    const val PINKY_MCP = 17; const val PINKY_PIP = 18; const val PINKY_DIP = 19; const val PINKY_TIP = 20

    /** Har barmoqning 4 nuqtasi: asos, 1-bo'g'im, 2-bo'g'im, uchi. */
    val FINGERS = arrayOf(
        intArrayOf(THUMB_CMC, THUMB_MCP, THUMB_IP, THUMB_TIP),
        intArrayOf(INDEX_MCP, INDEX_PIP, INDEX_DIP, INDEX_TIP),
        intArrayOf(MIDDLE_MCP, MIDDLE_PIP, MIDDLE_DIP, MIDDLE_TIP),
        intArrayOf(RING_MCP, RING_PIP, RING_DIP, RING_TIP),
        intArrayOf(PINKY_MCP, PINKY_PIP, PINKY_DIP, PINKY_TIP),
    )

    /** Skelet chizish uchun suyaklar. */
    val BONES = arrayOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4, 0 to 5, 5 to 6, 6 to 7, 7 to 8,
        5 to 9, 9 to 10, 10 to 11, 11 to 12, 9 to 13, 13 to 14, 14 to 15, 15 to 16,
        13 to 17, 0 to 17, 17 to 18, 18 to 19, 19 to 20,
    )
}

/** MediaPipe tana nuqtalari (33 ta) ichidan kerakli qismi. */
object PoseIdx {
    const val COUNT = 33
    const val NOSE = 0
    const val L_EYE = 2; const val R_EYE = 5
    const val L_EAR = 7; const val R_EAR = 8
    const val MOUTH_L = 9; const val MOUTH_R = 10
    const val L_PINKY = 17; const val R_PINKY = 18
    const val L_INDEX = 19; const val R_INDEX = 20
    const val L_THUMB = 21; const val R_THUMB = 22
    const val L_HEEL = 29; const val R_HEEL = 30
    const val L_SHOULDER = 11; const val R_SHOULDER = 12
    const val L_ELBOW = 13; const val R_ELBOW = 14
    const val L_WRIST = 15; const val R_WRIST = 16
    const val L_HIP = 23; const val R_HIP = 24
    const val L_KNEE = 25; const val R_KNEE = 26
    const val L_ANKLE = 27; const val R_ANKLE = 28
    const val L_FOOT = 31; const val R_FOOT = 32

    val BONES = arrayOf(
        11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16, 11 to 23, 12 to 24, 23 to 24,
        23 to 25, 25 to 27, 27 to 31, 24 to 26, 26 to 28, 28 to 32,
        27 to 29, 29 to 31, 28 to 30, 30 to 32, 15 to 19, 16 to 20, 15 to 21, 16 to 22,
    )
}

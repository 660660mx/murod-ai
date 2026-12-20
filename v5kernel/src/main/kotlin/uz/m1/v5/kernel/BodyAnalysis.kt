package uz.m1.v5.kernel

import kotlin.math.abs
import kotlin.math.atan2

/**
 * Tana pozasining to'liq tahlili: bosh, yelka, qo'l, tana (ko'krak-qorin), son, tizza, to'piq,
 * tovon va oyoq barmoqlari. Burchaklar kadrning haqiqiy eni/bo'yi nisbatida hisoblanadi
 * (normallashgan 0..1 nuqtalarda en siqilgan bo'ladi, shuning uchun [aspect] kerak).
 *
 * Chap/o'ng — odamning o'z chap/o'ngi (MediaPipe nomlari shunday).
 */
data class BodyState(
    val upperVisible: Float,
    val lowerVisible: Float,
    val feetVisible: Float,
    val leftElbowDeg: Float,
    val rightElbowDeg: Float,
    val leftKneeDeg: Float,
    val rightKneeDeg: Float,
    val leftHipDeg: Float,
    val rightHipDeg: Float,
    /** Yelkalar chizig'ining qiyaligi, gradus (+ = o'ng yelka balandroq). */
    val shoulderTilt: Float,
    /** Yelka ko'tarilishi: quloq–yelka masofasi kichrayishi, 0..1. */
    val shrug: Float,
    /** Tana yonga egilishi, gradus (+ = o'ngga). */
    val torsoLean: Float,
    /** Tana oldinga egilishi (ta'zim), 0..1: yelka sonlarga yaqinlashgani. */
    val bendForward: Float,
    /** Bosh yonga egilishi (quloqlar bo'yicha), gradus. */
    val headTilt: Float,
    val leftArmUp: Boolean,
    val rightArmUp: Boolean,
    /** Qo'llar yonga yoyilgan (T-poza). */
    val armsOut: Boolean,
    /** Cho'kkalash darajasi 0..1 (tizza bukilishi + son pasayishi). */
    val squat: Float,
    /** Oyoq panjasi yo'nalishi (tovon → barmoq), gradus; 0 = o'ngga, 90 = pastga (kameraga). */
    val leftFootDir: Float,
    val rightFootDir: Float,
    /** Oyoq ko'tarilgan (bir oyoqda turish), ko'tarilgan tomon yoki null. */
    val liftedFoot: Side?,
    /** Oyoqlar orasi yelka kengligiga nisbatan. */
    val stance: Float,
)

object BodyAnalysis {
    private const val DEG = (180.0 / Math.PI).toFloat()

    fun analyze(p: PoseObs, aspect: Float = 0.75f): BodyState {
        val v = p.visibility
        // Nuqtalar bir xil masshtabga: x en bo'yicha qisqartirilgan bo'ladi.
        val q = p.image.map { Vec3(it.x * aspect, it.y, it.z * aspect) }
        fun vis(vararg i: Int) = i.map { v[it] }.average().toFloat()
        fun angle(a: Int, b: Int, c: Int): Float = 180f - HandAnalysis.bendAt(q[a], q[b], q[c]) * DEG
        fun mid(a: Int, b: Int) = (q[a] + q[b]) * 0.5f
        fun lineDeg(a: Vec3, b: Vec3) = atan2(b.y - a.y, b.x - a.x) * DEG

        val ls = q[PoseIdx.L_SHOULDER]; val rs = q[PoseIdx.R_SHOULDER]
        val lh = q[PoseIdx.L_HIP]; val rh = q[PoseIdx.R_HIP]
        val shoulderW = ls.xy().dist(rs.xy()).coerceAtLeast(1e-3f)
        val sMid = mid(PoseIdx.L_SHOULDER, PoseIdx.R_SHOULDER)
        val hMid = mid(PoseIdx.L_HIP, PoseIdx.R_HIP)
        val torsoLen = sMid.xy().dist(hMid.xy())

        // Kadrda odamning chap yelkasi o'ngda (ko'zgulanmagan) yoki chapda (ko'zgu) bo'lishi mumkin:
        // qiyalikni tartibga bog'liq bo'lmasligi uchun chapdan o'ngga yo'nalgan chiziq bo'yicha olamiz.
        val (sa, sb) = if (ls.x <= rs.x) ls to rs else rs to ls
        val tilt = -lineDeg(sa, sb)
        val earMid = mid(PoseIdx.L_EAR, PoseIdx.R_EAR)
        val shrug = (1f - ((sMid.y - earMid.y) / shoulderW) / 0.55f).coerceIn(0f, 1f)
        val lean = atan2(sMid.x - hMid.x, hMid.y - sMid.y) * DEG
        val (ea, eb) = q[PoseIdx.L_EAR].let { l -> q[PoseIdx.R_EAR].let { r -> if (l.x <= r.x) l to r else r to l } }
        val headTilt = -lineDeg(ea, eb)
        // Tik turganda tana uzunligi ≈ 1.5 × yelka kengligi; egilganda qisqaradi.
        val bend = (1f - torsoLen / (shoulderW * 1.5f)).coerceIn(0f, 1f)

        val lArmUp = q[PoseIdx.L_WRIST].y < ls.y - shoulderW * 0.2f && v[PoseIdx.L_WRIST] > 0.5f
        val rArmUp = q[PoseIdx.R_WRIST].y < rs.y - shoulderW * 0.2f && v[PoseIdx.R_WRIST] > 0.5f
        val lOut = abs(q[PoseIdx.L_WRIST].y - ls.y) < shoulderW * 0.35f && abs(q[PoseIdx.L_WRIST].x - ls.x) > shoulderW * 1.1f
        val rOut = abs(q[PoseIdx.R_WRIST].y - rs.y) < shoulderW * 0.35f && abs(q[PoseIdx.R_WRIST].x - rs.x) > shoulderW * 1.1f

        val lKnee = angle(PoseIdx.L_HIP, PoseIdx.L_KNEE, PoseIdx.L_ANKLE)
        val rKnee = angle(PoseIdx.R_HIP, PoseIdx.R_KNEE, PoseIdx.R_ANKLE)
        val legsSeen = vis(PoseIdx.L_KNEE, PoseIdx.R_KNEE, PoseIdx.L_ANKLE, PoseIdx.R_ANKLE)
        // Cho'kkalash: ikkala tizza bukilgan (180 → 90) va son tizzaga yaqinlashgan.
        val kneeBend = ((180f - (lKnee + rKnee) / 2f) / 90f).coerceIn(0f, 1f)
        val thigh = (hMid.y - mid(PoseIdx.L_KNEE, PoseIdx.R_KNEE).y) / shoulderW
        val hipDrop = (1f - (-thigh) / 1.1f).coerceIn(0f, 1f)
        val squat = if (legsSeen < 0.5f) 0f else (kneeBend * 0.6f + hipDrop * 0.4f).coerceIn(0f, 1f)

        fun footDir(heel: Int, toe: Int) = lineDeg(q[heel], q[toe])
        val la = q[PoseIdx.L_ANKLE]; val ra = q[PoseIdx.R_ANKLE]
        val lifted = when {
            legsSeen < 0.6f -> null
            la.y < ra.y - shoulderW * 0.35f -> Side.LEFT
            ra.y < la.y - shoulderW * 0.35f -> Side.RIGHT
            else -> null
        }
        return BodyState(
            upperVisible = vis(PoseIdx.L_SHOULDER, PoseIdx.R_SHOULDER, PoseIdx.L_ELBOW, PoseIdx.R_ELBOW, PoseIdx.L_WRIST, PoseIdx.R_WRIST),
            lowerVisible = vis(PoseIdx.L_HIP, PoseIdx.R_HIP, PoseIdx.L_KNEE, PoseIdx.R_KNEE, PoseIdx.L_ANKLE, PoseIdx.R_ANKLE),
            feetVisible = vis(PoseIdx.L_HEEL, PoseIdx.R_HEEL, PoseIdx.L_FOOT, PoseIdx.R_FOOT),
            leftElbowDeg = angle(PoseIdx.L_SHOULDER, PoseIdx.L_ELBOW, PoseIdx.L_WRIST),
            rightElbowDeg = angle(PoseIdx.R_SHOULDER, PoseIdx.R_ELBOW, PoseIdx.R_WRIST),
            leftKneeDeg = lKnee,
            rightKneeDeg = rKnee,
            leftHipDeg = angle(PoseIdx.L_SHOULDER, PoseIdx.L_HIP, PoseIdx.L_KNEE),
            rightHipDeg = angle(PoseIdx.R_SHOULDER, PoseIdx.R_HIP, PoseIdx.R_KNEE),
            shoulderTilt = tilt,
            shrug = shrug,
            torsoLean = lean,
            bendForward = bend,
            headTilt = headTilt,
            leftArmUp = lArmUp, rightArmUp = rArmUp,
            armsOut = lOut && rOut,
            squat = squat,
            leftFootDir = footDir(PoseIdx.L_HEEL, PoseIdx.L_FOOT),
            rightFootDir = footDir(PoseIdx.R_HEEL, PoseIdx.R_FOOT),
            liftedFoot = lifted,
            stance = la.xy().dist(ra.xy()) / shoulderW,
        )
    }
}

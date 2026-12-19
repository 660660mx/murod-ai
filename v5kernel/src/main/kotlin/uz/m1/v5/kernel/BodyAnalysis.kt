package uz.m1.v5.kernel

/**
 * Tana pozasi tahlili: qaysi qismlar ko'rinadi va asosiy bo'g'im burchaklari.
 * Keyingi bosqichlarda (futbol, konter, bolalar o'yinlari) shu ma'lumot ishlatiladi.
 */
data class BodyState(
    val upperVisible: Float,
    val lowerVisible: Float,
    val leftElbowDeg: Float,
    val rightElbowDeg: Float,
    val leftKneeDeg: Float,
    val rightKneeDeg: Float,
)

object BodyAnalysis {
    private const val DEG = (180.0 / Math.PI).toFloat()

    fun analyze(p: PoseObs): BodyState {
        val v = p.visibility
        fun vis(vararg i: Int) = i.map { v[it] }.average().toFloat()
        fun angle(a: Int, b: Int, c: Int): Float {
            val pa = p.image[a]; val pb = p.image[b]; val pc = p.image[c]
            // Bo'g'imdagi ichki burchak: 180 = to'g'ri, 0 = to'liq bukilgan.
            return 180f - HandAnalysis.bendAt(pa, pb, pc) * DEG
        }
        return BodyState(
            upperVisible = vis(PoseIdx.L_SHOULDER, PoseIdx.R_SHOULDER, PoseIdx.L_ELBOW, PoseIdx.R_ELBOW, PoseIdx.L_WRIST, PoseIdx.R_WRIST),
            lowerVisible = vis(PoseIdx.L_HIP, PoseIdx.R_HIP, PoseIdx.L_KNEE, PoseIdx.R_KNEE, PoseIdx.L_ANKLE, PoseIdx.R_ANKLE),
            leftElbowDeg = angle(PoseIdx.L_SHOULDER, PoseIdx.L_ELBOW, PoseIdx.L_WRIST),
            rightElbowDeg = angle(PoseIdx.R_SHOULDER, PoseIdx.R_ELBOW, PoseIdx.R_WRIST),
            leftKneeDeg = angle(PoseIdx.L_HIP, PoseIdx.L_KNEE, PoseIdx.L_ANKLE),
            rightKneeDeg = angle(PoseIdx.R_HIP, PoseIdx.R_KNEE, PoseIdx.R_ANKLE),
        )
    }
}

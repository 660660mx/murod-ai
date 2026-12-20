package uz.m1.v5.track

import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import uz.m1.v5.kernel.FaceObs
import uz.m1.v5.kernel.HandObs
import uz.m1.v5.kernel.PoseObs
import uz.m1.v5.kernel.Side
import uz.m1.v5.kernel.Vec3

/**
 * MediaPipe natijalarini yadro turlariga o'tkazish.
 * Oldingi kamerada tasvir ko'zgu qilinadi (x → 1 − x): foydalanuvchi o'zini oynadagidek ko'radi,
 * qo'l o'ngga yursa kursor ham o'ngga yuradi.
 */
internal object Convert {
    private const val LEFT_EYE_OUTER = 263
    private const val RIGHT_EYE_OUTER = 33
    private const val NOSE_TIP = 1

    fun hands(r: HandLandmarkerResult, front: Boolean): List<HandObs> {
        val lms = r.landmarks()
        if (lms.isEmpty()) return emptyList()
        val out = ArrayList<HandObs>(lms.size)
        for (i in lms.indices) {
            val cat = r.handedness().getOrNull(i)?.firstOrNull() ?: continue
            val pts = lms[i]
            if (pts.size != 21) continue
            val image = pts.map { Vec3(if (front) 1f - it.x() else it.x(), it.y(), it.z()) }
            val world = r.worldLandmarks().getOrNull(i)?.takeIf { it.size == 21 }
                ?.map { Vec3(if (front) -it.x() else it.x(), it.y(), it.z()) }
            // MediaPipe kirish tasvirini ko'zgu (selfi) deb hisoblaydi. Biz unga ko'zgulanmagan
            // kadr beramiz (oldingi va orqa kamerada ham), shuning uchun yorliq doim teskari.
            val isLeftLabel = cat.categoryName().equals("Left", ignoreCase = true)
            val side = if (isLeftLabel) Side.RIGHT else Side.LEFT
            out += HandObs(side, cat.score(), image, world)
        }
        return out
    }

    fun face(r: FaceLandmarkerResult, front: Boolean, mouth: uz.m1.v5.kernel.MouthPixels? = null): FaceObs? {
        val pts = r.faceLandmarks().firstOrNull() ?: return null
        if (pts.size <= LEFT_EYE_OUTER) return null
        fun p(i: Int) = pts[i].let { Vec3(if (front) 1f - it.x() else it.x(), it.y(), it.z()) }
        val a = p(LEFT_EYE_OUTER)
        val b = p(RIGHT_EYE_OUTER)
        val (l, rr) = if (a.x <= b.x) a to b else b to a
        val mesh = FloatArray(pts.size * 2)
        for (i in pts.indices) {
            mesh[i * 2] = if (front) 1f - pts[i].x() else pts[i].x()
            mesh[i * 2 + 1] = pts[i].y()
        }
        val blend = r.faceBlendshapes().orElse(null)?.firstOrNull()
            ?.associate { it.categoryName() to it.score() }.orEmpty()
        val matrix = r.facialTransformationMatrixes().orElse(null)?.firstOrNull()
        return FaceObs(1f, listOf(l, rr, p(NOSE_TIP)), matrix, blend, mesh, mouth)
    }

    fun pose(r: PoseLandmarkerResult, front: Boolean): PoseObs? {
        val pts = r.landmarks().firstOrNull() ?: return null
        if (pts.size != 33) return null
        return PoseObs(
            pts.map { Vec3(if (front) 1f - it.x() else it.x(), it.y(), it.z()) },
            pts.map { it.visibility().orElse(0f) },
        )
    }
}

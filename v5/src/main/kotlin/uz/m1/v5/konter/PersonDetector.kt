package uz.m1.v5.konter

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import uz.m1.v5.kernel.konter.Marker
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Kameradagi haqiqiy odam: ekrandagi joyi va kiyimidagi belgi rangi. */
class Person(
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val headX: Float, val headY: Float, val headR: Float,
    val shoulderPx: Float, val marker: Marker?,
) {
    fun contains(x: Float, y: Float, pad: Float = 0.12f): Boolean {
        val pw = (right - left) * pad; val ph = (bottom - top) * pad
        return x in (left - pw)..(right + pw) && y in (top - ph)..(bottom + ph)
    }
    fun isHead(x: Float, y: Float) = (x - headX) * (x - headX) + (y - headY) * (y - headY) <= headR * headR
}

/**
 * Orqa kamerada odamlarni topadi (MediaPipe Pose, telefonning o'zida) va ko'kragidagi belgi rangini aniqlaydi.
 * Kadrlar saqlanmaydi va hech qayerga yuborilmaydi.
 */
class PersonDetector(ctx: Context) {
    @Volatile var persons: List<Person> = emptyList(); private set
    @Volatile var lastMs = 0L; private set
    @Volatile var error: String? = null; private set
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "konter-person").apply { isDaemon = true } }
    private val busy = AtomicBoolean(false)
    private var landmarker: PoseLandmarker? = null
    private val app = ctx.applicationContext

    init {
        worker.execute {
            landmarker = listOf(Delegate.GPU, Delegate.CPU).firstNotNullOfOrNull { d ->
                runCatching {
                    PoseLandmarker.createFromOptions(app, PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").setDelegate(d).build())
                        .setRunningMode(RunningMode.VIDEO)
                        .setNumPoses(3)
                        .setMinPoseDetectionConfidence(0.55f)
                        .setMinPosePresenceConfidence(0.55f)
                        .setMinTrackingConfidence(0.5f)
                        .build())
                }.getOrNull()
            }
            if (landmarker == null) error = "Odam topish modeli ochilmadi"
        }
    }

    fun submit(bmp: Bitmap, map: ImageMapper) {
        if (!busy.compareAndSet(false, true)) return
        worker.execute {
            try { detect(bmp, map) } catch (e: Exception) { error = e.message } finally { busy.set(false) }
        }
    }

    private fun detect(bmp: Bitmap, map: ImageMapper) {
        val lm = landmarker ?: return
        val t0 = System.currentTimeMillis()
        val r = lm.detectForVideo(BitmapImageBuilder(bmp).build(), t0)
        val out = ArrayList<Person>()
        val p = FloatArray(2)
        for (pose in r.landmarks()) {
            if (pose.size < 25) continue
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var rr = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            for (i in listOf(0, 11, 12, 23, 24, 25, 26, 27, 28)) {
                val k = pose[i]
                if (k.visibility().orElse(1f) < 0.3f && i > 24) continue
                map.map(k.x(), k.y(), p)
                l = minOf(l, p[0]); rr = maxOf(rr, p[0]); t = minOf(t, p[1]); b = maxOf(b, p[1])
            }
            map.map(pose[11].x(), pose[11].y(), p); val s1x = p[0]; val s1y = p[1]
            map.map(pose[12].x(), pose[12].y(), p); val s2x = p[0]; val s2y = p[1]
            val shoulder = kotlin.math.hypot(s1x - s2x, s1y - s2y)
            map.map(pose[0].x(), pose[0].y(), p)
            val hx = p[0]; val hy = p[1]
            out += Person(l - shoulder * 0.2f, minOf(t, hy - shoulder * 0.55f), rr + shoulder * 0.2f, b,
                hx, hy, shoulder * 0.42f, shoulder, torsoMarker(bmp, pose))
        }
        persons = out
        lastMs = System.currentTimeMillis() - t0
    }

    /** Ko'krak (yelka va son orasi) o'rtacha rangi → belgi. */
    private fun torsoMarker(bmp: Bitmap, pose: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): Marker? {
        val xs = listOf(11, 12, 23, 24).map { pose[it].x() }; val ys = listOf(11, 12, 23, 24).map { pose[it].y() }
        val x0 = xs.min(); val x1 = xs.max(); val y0 = ys.min(); val y1 = ys.max()
        var rs = 0; var gs = 0; var bs = 0; var n = 0
        for (iy in 1..5) for (ix in 1..5) {
            val u = x0 + (x1 - x0) * (0.2f + 0.6f * ix / 6f)
            val v = y0 + (y1 - y0) * (0.1f + 0.6f * iy / 6f)
            val px = (u * bmp.width).toInt(); val py = (v * bmp.height).toInt()
            if (px !in 0 until bmp.width || py !in 0 until bmp.height) continue
            val c = bmp.getPixel(px, py)
            rs += (c shr 16) and 0xFF; gs += (c shr 8) and 0xFF; bs += c and 0xFF; n++
        }
        if (n < 8) return null
        return Marker.classify(rs / n, gs / n, bs / n)
    }

    fun release() { worker.execute { landmarker?.close(); landmarker = null }; worker.shutdown() }
}

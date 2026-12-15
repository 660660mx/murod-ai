package uz.m1.browser

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import uz.m1.core.FrameStats
import uz.m1.core.HandTracker
import uz.m1.core.RawHand
import uz.m1.core.Side
import uz.m1.core.TrackedHand
import uz.m1.core.Vec3
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class HandFrame(
    val hands: List<TrackedHand>,
    /** Kadr eni / bo'yi. */
    val aspect: Float,
    val mirrored: Boolean,
    val fps: Int,
    val latencyMs: Int,
    val lost: Int,
    val recovered: Int,
    val duplicates: Int,
    val gpu: Boolean,
    val receivedAt: Long,
)

/**
 * Kamera -> MediaPipe -> HandTracker. Kadrlar faqat xotirada qayta ishlanadi:
 * hech qayerga yozilmaydi va yuborilmaydi.
 */
class HandEngine(
    private val activity: ComponentActivity,
    private val preview: PreviewView,
    private val prefs: Prefs,
    private val onFrame: (HandFrame) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val context: Context = activity.applicationContext
    private val tracker = HandTracker()
    private val stats = FrameStats()

    private var provider: ProcessCameraProvider? = null
    private var session: Session? = null
    var running = false; private set

    fun start() {
        stop()
        running = true
        val s = Session(prefs.frontCamera, prefs.gpu)
        session = s
        synchronized(tracker) {
            tracker.reset()
            stats.clear()
            tracker.maxHands = if (prefs.twoHands) 2 else 1
            tracker.swapSides = prefs.swapSides
        }
        s.worker.execute { s.open(if (prefs.twoHands) 2 else 1) }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (session !== s) return@addListener
            try {
                provider = future.get().also { bind(it, s) }
            } catch (e: Exception) {
                Log.e(TAG, "kamera", e)
                fail("Kamera ochilmadi. Uni boshqa ilova band qilgan bo‘lishi mumkin.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        running = false
        provider?.unbindAll()
        session?.close()
        session = null
    }

    private fun fail(message: String) {
        stop()
        onError(message)
    }

    private fun bind(p: ProcessCameraProvider, s: Session) {
        val wanted = if (s.front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!p.hasCamera(wanted)) {
            fail(if (s.front) "Bu telefonda old kamera topilmadi." else "Bu telefonda orqa kamera topilmadi.")
            return
        }
        // Ko'rinish va tahlil bir xil 4:3 nisbatda, shunda nuqtalar rasmga aniq tushadi.
        val previewCase = Preview.Builder().setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build(),
        ).build()
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    ).build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setOutputImageRotationEnabled(true)
            .build()
        analysis.setAnalyzer(s.worker) { s.detect(it) }
        p.unbindAll()
        p.bindToLifecycle(activity, wanted, previewCase, analysis)
        previewCase.setSurfaceProvider(preview.surfaceProvider)
    }

    /** Bitta kamera seansi: o'z oqimi va modeli bor, yopilgach kelgan natijalar tashlab yuboriladi. */
    private inner class Session(val front: Boolean, private var gpu: Boolean) {
        val worker: ExecutorService = Executors.newSingleThreadExecutor()
        @Volatile private var closed = false
        private var landmarker: HandLandmarker? = null
        private var lastStamp = 0L

        fun open(hands: Int) {
            if (closed) return
            landmarker = if (gpu) tryCreate(hands, Delegate.GPU) else null
            if (landmarker == null) {
                gpu = false
                landmarker = tryCreate(hands, Delegate.CPU)
            }
            if (landmarker == null) main.post {
                if (session === this) fail("Qo‘l aniqlash modeli bu telefonda ishga tushmadi.")
            }
        }

        private fun tryCreate(hands: Int, delegate: Delegate): HandLandmarker? = try {
            HandLandmarker.createFromOptions(
                context,
                HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(
                        BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(delegate).build(),
                    )
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumHands(hands)
                    .setMinHandDetectionConfidence(0.6f)
                    .setMinHandPresenceConfidence(0.6f)
                    .setMinTrackingConfidence(0.5f)
                    .setResultListener { r: HandLandmarkerResult, image: MPImage -> deliver(r, image) }
                    .setErrorListener { e: RuntimeException -> Log.e(TAG, "model", e) }
                    .build(),
            )
        } catch (e: RuntimeException) {
            Log.w(TAG, "$delegate ishlamadi", e)
            null
        }

        fun detect(frame: ImageProxy) {
            val bitmap: Bitmap = frame.use {
                if (closed || landmarker == null) return
                it.toBitmap()
            }
            val stamp = maxOf(SystemClock.uptimeMillis(), lastStamp + 1)
            lastStamp = stamp
            try {
                landmarker?.detectAsync(BitmapImageBuilder(bitmap).build(), stamp)
            } catch (e: RuntimeException) {
                Log.e(TAG, "kadr", e)
            }
        }

        private fun deliver(r: HandLandmarkerResult, image: MPImage) {
            if (closed) return
            val aspect = image.width.toFloat() / image.height
            val raw = r.landmarks().mapIndexedNotNull { i, points ->
                val label = r.handedness().getOrNull(i)?.firstOrNull() ?: return@mapIndexedNotNull null
                RawHand(
                    points.map { Vec3(it.x(), it.y(), it.z()) },
                    r.worldLandmarks().getOrNull(i).orEmpty().map { Vec3(it.x(), it.y(), it.z()) },
                    // Model qo'l egasining tomonini beradi; unga ko'zgulanmagan kadr yuboriladi.
                    if (label.categoryName() == "Left") Side.LEFT else Side.RIGHT,
                    label.score(),
                )
            }
            val now = SystemClock.uptimeMillis()
            val out = synchronized(tracker) {
                if (closed) return
                val hands = tracker.update(raw, r.timestampMs(), aspect)
                stats.add(now, now - r.timestampMs())
                HandFrame(
                    hands, aspect, front, stats.fps(now), stats.latencyMs(),
                    tracker.lostCount, tracker.recoveredCount, tracker.duplicatesRemoved, gpu, now,
                )
            }
            main.post { if (session === this) onFrame(out) }
        }

        fun close() {
            closed = true
            worker.execute {
                runCatching { landmarker?.close() }
                landmarker = null
            }
            worker.shutdown()
        }
    }

    private companion object { const val TAG = "M1Hand" }
}

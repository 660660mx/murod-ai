package uz.m1.browser

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCaseGroup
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
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import uz.m1.core.Face
import uz.m1.core.FrameStats
import uz.m1.core.HandMath
import uz.m1.core.HeadPose
import uz.m1.core.LightEstimate
import uz.m1.core.ModelChoice
import uz.m1.core.LightEstimator
import uz.m1.core.SkinEstimate
import uz.m1.core.HandTracker
import uz.m1.core.RawHand
import uz.m1.core.Side
import uz.m1.core.TrackedHand
import uz.m1.core.Vec3
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class HandFrame(
    val hands: List<TrackedHand>,
    /** Kadr eni / bo'yi. */
    val aspect: Float,
    val mirrored: Boolean,
    val fps: Int,
    /** Kadr olingandan natijagacha, ms. */
    val latencyMs: Int,
    /** Modelning o'zi sarflagan vaqt, ms. */
    val inferenceMs: Int,
    val lost: Int,
    val recovered: Int,
    val duplicates: Int,
    val gpu: Boolean,
    val receivedAt: Long,
    /** Kadr olingan vaqt (uptimeMillis). */
    val capturedAt: Long,
    val image: Bitmap,
    val meta: FrameMeta,
    val light: LightEstimate,
    val skins: Map<Int, SkinEstimate>,
    /** Kaft markazidagi yorqinlik 0..1 yoki qo'l yo'q bo'lsa null. */
    val palmLuma: Float?,
)

class FaceFrame(val head: HeadPose?, val shape: Map<String, Float>, val at: Long)

enum class CameraUse { FRONT, REAR, BOTH, EXTERNAL }

/**
 * Kamera -> MediaPipe -> HandTracker. Kadrlar faqat xotirada qayta ishlanadi:
 * hech qayerga yozilmaydi va yuborilmaydi.
 */
class HandEngine(
    private val activity: ComponentActivity,
    private val prefs: Prefs,
    private val onFrame: (HandFrame) -> Unit,
    private val onError: (String) -> Unit,
    private val onStatus: (String?) -> Unit,
    private val onFace: (FaceFrame) -> Unit = {},
) {
    /** Asinxron: ekran chizish navbatini kutib qolmaydi, natija bir kadr oldin yetib keladi. */
    private val main = Handler.createAsync(Looper.getMainLooper())
    private val context: Context = activity.applicationContext
    private val tracker = HandTracker()
    private val stats = FrameStats()
    private val choice = ModelChoice()
    /** O'yin yoki klaviatura ikki qo'lni kutmoqda: ikkinchi qo'l har kadrda qidiriladi. */
    var expectTwo get() = choice.expectTwo; set(v) { choice.expectTwo = v }

    private var provider: ProcessCameraProvider? = null
    private var session: Session? = null
    private var camera: Camera? = null
    private var retries = 0
    private var exposureAt = 0L
    private var focusAt = 0L
    var running = false; private set
    var use = CameraUse.FRONT; private set

    /** Unumdorlik boshqaruvidan: sekundiga necha kadr tahlil qilinadi va kadr balandligi. */
    @Volatile var inferenceFps = 30
    var analysisHeight = 480
    /** Yuz kuzatuvi yoqilganmi; faqat old kamerada ishlaydi. */
    @Volatile var faceOn = true
    private var analysisCase: ImageAnalysis? = null
    private var previewCases = emptyList<Preview>()

    /** Telefon yonboshlaganda kadr ham buriladi. */
    fun rotated(rotation: Int) {
        analysisCase?.targetRotation = rotation
        previewCases.forEach { it.targetRotation = rotation }
        synchronized(tracker) { tracker.reset() }
    }

    private var preview: PreviewView? = null
    private var background: PreviewView? = null

    /** [preview] — qo'l kamerasi oynasi, [background] — ikki kamera rejimida orqa fon. */
    fun start(use: CameraUse, preview: PreviewView?, background: PreviewView? = null) {
        stop()
        this.use = use; this.preview = preview; this.background = background
        running = true
        retries = 0
        open()
    }

    private fun open() {
        val front = use == CameraUse.FRONT || use == CameraUse.BOTH
        val s = Session(front, prefs.gpu, focal(front))
        session = s
        synchronized(tracker) {
            tracker.reset()
            stats.clear(); choice.reset()
            applyPrefs()
        }
        s.worker.execute { s.open(if (prefs.twoHands) 2 else 1) }
        if (use == CameraUse.EXTERNAL) return
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (session !== s) return@addListener
            try {
                provider = future.get().also { bind(it, s) }
            } catch (e: Exception) {
                Log.e(TAG, "kamera", e)
                retry(s, "Kamera ochilmadi. Uni boshqa ilova band qilgan bo‘lishi mumkin.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /** Sozlamalar kuzatuvni to'xtatmasdan qo'llanadi. */
    fun applyPrefs() = synchronized(tracker) {
        tracker.maxHands = if (prefs.twoHands) 2 else 1
        tracker.swapSides = prefs.calibration.swapSides
        tracker.zone = prefs.zone
    }

    fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
        provider?.unbindAll()
        camera = null
        session?.close()
        session = null
        onStatus(null)
    }

    private fun fail(message: String) { stop(); onError(message) }

    /** Kamera uzilsa, uch marta o'zi qayta ulanadi. */
    private fun retry(s: Session, message: String) {
        if (session !== s) return
        if (retries >= 3) { fail(message); return }
        retries++
        onStatus("Kamera uzildi, qayta ulanmoqda ($retries/3)")
        provider?.unbindAll()
        s.close(); session = null
        main.postDelayed({ if (running) open() }, 700L * retries)
    }

    /** Fokus masofasi, tik kadr balandligi birligida. Kadr sensorning to'liq 4:3 maydonidan olinadi. */
    private fun focal(front: Boolean): Float = runCatching {
        val m = context.getSystemService(CameraManager::class.java)
        val want = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val c = m.cameraIdList.map { m.getCameraCharacteristics(it) }.first { it.get(CameraCharacteristics.LENS_FACING) == want }
        val f = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)!!.first()
        val size = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)!!
        val full = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)!!; val active = c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)!!
        val w = size.width * active.width() / full.width; val h = size.height * active.height() / full.height
        f / minOf(maxOf(w, h), minOf(w, h) * 4f / 3f)
    }.getOrDefault(0.95f).takeIf { it in 0.4f..2.5f } ?: 0.95f

    /**
     * Kamera qorong'ida o'zicha 15 kadrga tushib ketmasin: eng kami 30 kadr so'raladi, qo'llasa 60.
     * Video barqarorlashtirish kadrni ushlab turadi, shuning uchun o'chiriladi.
     */
    private fun fast(b: ImageAnalysis.Builder, front: Boolean) {
        runCatching {
            val m = context.getSystemService(CameraManager::class.java)
            val want = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val c = m.cameraIdList.map { m.getCameraCharacteristics(it) }.first { it.get(CameraCharacteristics.LENS_FACING) == want }
            val ranges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
            val best = (if (highFps) ranges.filter { it.lower >= 30 && it.upper >= 60 }.minByOrNull { it.lower } else null)
                ?: ranges.filter { it.upper == 30 }.maxByOrNull { it.lower } ?: ranges.maxByOrNull { it.lower }
            val x = Camera2Interop.Extender(b)
            if (best != null) x.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, best)
            x.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
            x.setCaptureRequestOption(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_FAST)
            x.setCaptureRequestOption(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_FAST)
        }.onFailure { Log.w(TAG, "kadr chastotasi", it) }
    }
    /** Kuchli telefonlarda 60 kadrli kamera. */
    var highFps = false
    /** Xotirasi kam telefonda uchinchi (yaqin qo'llar uchun) nusxa ochilmaydi. */
    var lowMemory = false

    /** Old kamera kengroq ko'ra olsa, eng keng holatga o'tkaziladi: ikkala qo'l kadrga bemalol sig'adi. */
    @Volatile private var wide = 1f
    private fun widen(c: Camera?) {
        wide = 1f
        val z = c?.cameraInfo?.zoomState?.value?.minZoomRatio ?: return
        if (z < .95f) { c.cameraControl.setZoomRatio(z); wide = z }
    }

    private fun ratio() = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)

    private fun previewCase(view: PreviewView?): Preview? {
        view ?: return null
        val b = Preview.Builder().setResolutionSelector(ratio().build())
        return b.build().also { it.setSurfaceProvider(view.surfaceProvider) }
    }

    private fun bind(p: ProcessCameraProvider, s: Session) {
        val wanted = if (s.front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!p.hasCamera(wanted)) {
            fail(if (s.front) "Bu telefonda old kamera topilmadi." else "Bu telefonda orqa kamera topilmadi.")
            return
        }
        // Ko'rinish va tahlil bir xil 4:3 nisbatda, shunda nuqtalar rasmga aniq tushadi.
        val builder = ImageAnalysis.Builder()
        fast(builder, s.front)
        val analysis = builder
            .setResolutionSelector(
                ratio().setResolutionStrategy(
                    ResolutionStrategy(Size(analysisHeight * 4 / 3, analysisHeight), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                ).build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setOutputImageRotationEnabled(true)
            .build()
        analysis.setAnalyzer(s.worker) { s.detect(it) }
        analysisCase = analysis
        p.unbindAll()
        val shown = previewCase(preview)
        previewCases = listOfNotNull(shown)
        if (use == CameraUse.BOTH) {
            val rear = previewCase(background) ?: error("fon"); previewCases = listOf(rear)
            fun group(vararg u: androidx.camera.core.UseCase) = UseCaseGroup.Builder().also { b -> u.forEach { b.addUseCase(it) } }.build()
            val both = p.bindToLifecycle(listOf(
                ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, group(analysis), activity),
                ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, group(rear), activity),
            ))
            camera = both.cameras.firstOrNull()
        } else {
            camera = if (shown == null) p.bindToLifecycle(activity, wanted, analysis) else p.bindToLifecycle(activity, wanted, shown, analysis)
        }
        wide = 1f
        camera?.cameraInfo?.cameraState?.observe(activity) { state ->
            if (session !== s) return@observe
            val e = state.error
            when {
                e == null -> if (state.type == CameraState.Type.OPEN) { onStatus(null); retries = 0; if (s.front && use != CameraUse.BOTH) widen(camera) }
                e.code == CameraState.ERROR_CAMERA_DISABLED -> fail("Telefon sozlamalarida kamera o‘chirilgan.")
                e.code == CameraState.ERROR_CAMERA_IN_USE || e.code == CameraState.ERROR_MAX_CAMERAS_IN_USE ->
                    onStatus("Kamera boshqa ilovada band. Bo‘shashi kutilmoqda.")
                e.code == CameraState.ERROR_CAMERA_FATAL_ERROR || e.code == CameraState.ERROR_STREAM_CONFIG -> main.post { retry(s, "Kamera ishdan chiqdi. Telefonni qayta yoqib ko‘ring.") }
            }
        }
    }

    /** Ikki kamerani birga ishlata oladimi. */
    fun concurrentSupported(done: (Boolean) -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({ done(runCatching { future.get().availableConcurrentCameraInfos.any { it.size >= 2 } }.getOrDefault(false)) }, ContextCompat.getMainExecutor(context))
    }

    // ---------- Yorug'lik va fokus ----------

    /** Qo'l juda qorong'i yoki oqarib ketgan bo'lsa ekspozitsiyani bir pog'ona suradi. */
    fun adjustExposure(handBrightness: Float) {
        val c = camera ?: return
        val now = SystemClock.uptimeMillis()
        if (now - exposureAt < 900) return
        val e = c.cameraInfo.exposureState
        if (!e.isExposureCompensationSupported) return
        val step = if (handBrightness < .24f) 1 else if (handBrightness > .80f) -1 else return
        exposureAt = now
        val next = (e.exposureCompensationIndex + step * maxOf(1, (.5f / e.exposureCompensationStep.toFloat()).toInt())).coerceIn(e.exposureCompensationRange.lower, e.exposureCompensationRange.upper)
        if (next != e.exposureCompensationIndex) c.cameraControl.setExposureCompensationIndex(next)
    }

    /** Fokus qo'lga qaratiladi; (u, v) — tik kadr nuqtasi. */
    fun focusAt(u: Float, v: Float, force: Boolean = false) {
        val c = camera ?: return
        val now = SystemClock.uptimeMillis()
        if (!force && now - focusAt < 4000) return
        focusAt = now
        val turn = c.cameraInfo.sensorRotationDegrees
        // Tik kadr nuqtasi sensor koordinatasiga qaytariladi.
        val (x, y) = when (turn) { 90 -> v to 1 - u; 270 -> 1 - v to u; 180 -> 1 - u to 1 - v; else -> u to v }
        val point = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        val action = FocusMeteringAction.Builder(point).setAutoCancelDuration(5, TimeUnit.SECONDS).build()
        if (c.cameraInfo.isFocusMeteringSupported(action)) c.cameraControl.startFocusAndMetering(action)
    }

    fun submit(image: Bitmap, capturedAt: Long, meta: FrameMeta) { session?.external(image, capturedAt, meta) }

    private class Pending(val image: Bitmap, val captured: Long, val meta: FrameMeta, val sent: Long)

    /** Bitta kamera seansi: o'z oqimi va modeli bor, yopilgach kelgan natijalar tashlab yuboriladi. */
    private inner class Session(val front: Boolean, private var gpu: Boolean, private val focal: Float) {
        val worker: ExecutorService = Executors.newSingleThreadExecutor()
        @Volatile private var closed = false
        @Volatile private var landmarker: HandLandmarker? = null
        /** Bitta qo'l uchun tez nusxa: ikkinchi qo'lni har kadrda qidirmaydi. */
        @Volatile private var solo: HandLandmarker? = null
        private val faceWorker: ExecutorService = Executors.newSingleThreadExecutor()
        @Volatile private var face: FaceLandmarker? = null
        private var faceAt = 0L; private var faceStamp = 0L
        @Volatile private var faceBusy = false
        /** Qo'llar bir-biriga yaqin kelganda: kaft har kadrda qaytadan qidiriladi, kuzatuv hududlari qo'shilib ketmaydi. */
        @Volatile private var close: HandLandmarker? = null
        private var sentAt = 0L
        @Volatile private var busy = false
        private var waiting: Pending? = null
        private var delivered = 0L
        private val estimator = LightEstimator()
        private var lightAt = 0L
        private var lastStamp = 0L
        private var lastRun = 0L
        private var lastFrameAt = 0L
        private val pending = HashMap<Long, Pending>()

        fun open(hands: Int) {
            if (closed) return
            runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY) }
            landmarker = if (gpu) tryCreate(hands, Delegate.GPU) else null
            if (landmarker == null) {
                gpu = false
                landmarker = tryCreate(hands, Delegate.CPU)
            }
            if (landmarker == null) main.post {
                if (session === this) fail("Qo‘l aniqlash modeli bu telefonda ishga tushmadi.")
            } else if (hands > 1) {
                val d = if (gpu) Delegate.GPU else Delegate.CPU
                solo = tryCreate(1, d)
                if (!lowMemory) close = tryCreate(3, d, .75f)
            }
            if (front) runCatching { faceWorker.execute { if (!closed) face = createFace(Delegate.GPU) ?: createFace(Delegate.CPU) } }
        }

        private fun createFace(d: Delegate): FaceLandmarker? = try {
            FaceLandmarker.createFromOptions(context, FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").setDelegate(d).build())
                .setRunningMode(RunningMode.LIVE_STREAM).setNumFaces(1)
                .setMinFaceDetectionConfidence(.5f).setMinFacePresenceConfidence(.5f).setMinTrackingConfidence(.5f)
                .setOutputFaceBlendshapes(true)
                .setResultListener { r: FaceLandmarkerResult, image: MPImage -> faceResult(r, image) }
                .setErrorListener { e: RuntimeException -> faceBusy = false; Log.e(TAG, "yuz", e) }.build())
        } catch (e: RuntimeException) { Log.w(TAG, "yuz $d", e); null }

        private fun faceResult(r: FaceLandmarkerResult, image: MPImage) {
            faceBusy = false
            if (closed) return
            val p = r.faceLandmarks().firstOrNull()?.map { Vec3(it.x(), it.y(), it.z()) }
            val aspect = image.width.toFloat() / image.height
            val f = (if (image.width > image.height) focal * aspect else focal) * wide
            val head = p?.let { Face.pose(it, aspect, f) }
            val shape = r.faceBlendshapes().orElse(null)?.firstOrNull()?.associate { it.categoryName() to it.score() }.orEmpty()
            val out = FaceFrame(head, shape, SystemClock.uptimeMillis())
            main.post { if (session === this) onFace(out) }
        }

        /** Yuz sekinroq o'zgaradi: sekundiga ~12 marta va faqat qo'l modeliga xalaqit bermasdan. */
        private fun lookAtFace(image: Bitmap, now: Long) {
            val m = face ?: return
            if (!faceOn || faceBusy || now - faceAt < 80) return
            faceAt = now; faceBusy = true
            runCatching { faceWorker.execute {
                if (closed) return@execute
                faceStamp = maxOf(now, faceStamp + 1)
                try { m.detectAsync(BitmapImageBuilder(image).build(), faceStamp) } catch (e: RuntimeException) { faceBusy = false }
            } }
        }

        private fun tryCreate(hands: Int, delegate: Delegate, overlap: Float = .5f): HandLandmarker? = try {
            HandLandmarker.createFromOptions(
                context,
                HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(
                        BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(delegate).build(),
                    )
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumHands(hands)
                    .setMinHandDetectionConfidence(0.5f)
                    .setMinHandPresenceConfidence(0.5f)
                    // Oqim rejimida bu — ikki qo'l hududi qancha ustma-ust tushsa "bitta qo'l" deyilishi.
                    .setMinTrackingConfidence(overlap)
                    .setResultListener { r: HandLandmarkerResult, _: MPImage -> deliver(r) }
                    .setErrorListener { e: RuntimeException -> busy = false; Log.e(TAG, "model", e) }
                    .build(),
            )
        } catch (e: RuntimeException) {
            Log.w(TAG, "$delegate ishlamadi", e)
            null
        }

        fun detect(frame: ImageProxy) {
            val now = SystemClock.uptimeMillis()
            var captured = now
            val bitmap: Bitmap = frame.use {
                if (closed || landmarker == null || now - lastFrameAt < 1000 / inferenceFps - 12) return
                lastFrameAt = now
                // Kamera vaqti telefonga qarab ikki xil soatda keladi.
                val t = it.imageInfo.timestamp
                for (clock in longArrayOf(SystemClock.elapsedRealtimeNanos(), System.nanoTime())) {
                    val age = (clock - t) / 1_000_000
                    if (age in 0..250) { captured = now - age; break }
                }
                it.toBitmap()
            }
            // Yotiq kadrda balandlik — qisqa tomon.
            val f = if (bitmap.width > bitmap.height) focal * bitmap.width / bitmap.height * wide else focal * wide
            run(bitmap, captured, FrameMeta(null, f, null))
        }

        fun external(image: Bitmap, captured: Long, meta: FrameMeta) {
            if (!closed) runCatching { worker.execute { if (!closed && SystemClock.uptimeMillis() - captured < 120) run(image, captured, meta) } }
        }

        /**
         * Navbat yo'q: model band bo'lsa faqat eng yangi kadr kutib turadi va natija kelishi bilan darhol yuboriladi.
         * Shunda sekin telefonda ham qo'l eski kadrlarni "tugatib" ortda qolmaydi.
         */
        private fun run(image: Bitmap, captured: Long, meta: FrameMeta) {
            val now = SystemClock.uptimeMillis()
            if (meta.camera == null && front) lookAtFace(image, now)
            if (busy && now - sentAt < 250) { waiting = Pending(image, captured, meta, now); return }
            send(image, captured, meta)
        }

        private fun send(image: Bitmap, captured: Long, meta: FrameMeta) {
            val full = landmarker ?: return
            waiting = null
            lastRun = SystemClock.uptimeMillis()
            val l = when (synchronized(tracker) { choice.next(lastRun) }) {
                ModelChoice.Kind.SOLO -> solo ?: full
                ModelChoice.Kind.CLOSE -> close ?: full
                ModelChoice.Kind.PAIR -> full
            }
            val stamp = maxOf(lastRun, lastStamp + 1)
            lastStamp = stamp
            synchronized(pending) {
                pending.keys.removeAll { stamp - it > 1000 }
                pending[stamp] = Pending(image, captured, meta, stamp)
            }
            busy = true; sentAt = lastRun
            try {
                l.detectAsync(BitmapImageBuilder(image).build(), stamp)
            } catch (e: RuntimeException) {
                busy = false
                Log.e(TAG, "kadr", e)
            }
        }

        private fun nextFrame() {
            busy = false
            if (closed) return
            runCatching { worker.execute { val w = waiting; if (!closed && !busy && w != null) { if (SystemClock.uptimeMillis() - w.captured < 160) send(w.image, w.captured, w.meta) else waiting = null } } }
        }

        private fun deliver(r: HandLandmarkerResult) {
            nextFrame()
            if (closed) return
            val p = synchronized(pending) { pending.remove(r.timestampMs()) } ?: return
            val aspect = p.image.width.toFloat() / p.image.height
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
                // Nusxalar navbatma-navbat ishlaydi: kechikib kelgan eski natija yangisini buzmasin.
                if (closed || r.timestampMs() <= delivered) return
                delivered = r.timestampMs()
                val hands = tracker.update(raw, r.timestampMs(), aspect)
                choice.seen(hands, aspect, r.timestampMs())
                stats.add(now, now - p.captured)
                HandFrame(
                    hands, aspect, front, stats.fps(now), stats.latencyMs(), (now - p.sent).toInt(),
                    tracker.lostCount, tracker.recoveredCount, tracker.duplicatesRemoved, gpu, now, p.captured, p.image, p.meta,
                    estimator.light, emptyMap(), null,
                )
            }
            // Yorug'lik va teri rangi ham shu yerda: asosiy oqim faqat chizadi.
            val b = p.image
            val px = { u: Float, v: Float -> b.getPixel((u * (b.width - 1)).toInt(), (v * (b.height - 1)).toInt()) }
            if (now - lightAt > 250) { lightAt = now; estimator.update(front, px) }
            val skins = out.hands.associate { it.id to estimator.skin(it, px) }
            val luma = out.hands.firstOrNull()?.let { HandMath.palmCenter(it.points, 1f) }?.takeIf { it.x in 0f..1f && it.y in 0f..1f }
                ?.let { px(it.x, it.y) }?.let { k -> (.3f * (k shr 16 and 255) + .59f * (k shr 8 and 255) + .11f * (k and 255)) / 255 }
            val full = out.copy(light = estimator.light, skins = skins, palmLuma = luma)
            main.post { if (session === this) onFrame(full) }
        }

        fun close() {
            closed = true
            worker.execute {
                runCatching { landmarker?.close() }; runCatching { solo?.close() }; runCatching { close?.close() }
                landmarker = null; solo = null; close = null
            }
            worker.shutdown()
            faceWorker.execute { runCatching { face?.close() }; face = null }
            faceWorker.shutdown()
        }
    }

    private companion object { const val TAG = "M1Hand" }
}

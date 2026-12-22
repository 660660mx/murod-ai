package uz.m1.v5.track

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.util.Log
import android.util.Range
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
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
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import uz.m1.v5.diag.Diag
import uz.m1.v5.kernel.FaceObs
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HandObs
import uz.m1.v5.kernel.PoseObs
import uz.m1.v5.kernel.QualityGovernor
import uz.m1.v5.kernel.TrackFrame
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Kuzatuv dvigateli: CameraX kadrlari → MediaPipe (qo'l, yuz, tana; GPU, bo'lmasa CPU) → [TrackFrame].
 *
 * Tezlik uchun qarorlar:
 *  - kamera faqat eng oxirgi kadrni beradi (KEEP_ONLY_LATEST), navbat to'planmaydi;
 *  - ko'pi bilan 2 kadr ishlovda; undan ko'p bo'lsa yangi kadr tashlanadi, kechikish o'smaydi;
 *  - Bitmap'lar qayta ishlatiladi (har kadrda 1.2 MB ajratilmaydi, GC qotishi yo'q);
 *  - uchala model parallel ishlaydi, natijalar kadr vaqti bo'yicha birlashtiriladi;
 *  - faqat bo'lim so'ragan modellar yuklanadi (NF-03).
 *
 * [sink] MediaPipe oqimida chaqiriladi: u tez bo'lishi va asosiy oqimni kutmasligi kerak.
 */
class TrackingEngine(
    private val activity: ComponentActivity,
    private val sink: (TrackFrame) -> Unit,
) {
    private val worker: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "m1-kuzatuv").apply { priority = Thread.NORM_PRIORITY + 2 }
    }

    private var provider: ProcessCameraProvider? = null
    private var features: Set<Feature> = emptySet()
    private var tier = QualityGovernor.Tier.HIGH
    private var previewView: PreviewView? = null
    private var bound = false

    // Faqat worker oqimida o'zgartiriladi.
    private var hand: HandLandmarker? = null
    private var face: FaceLandmarker? = null
    private var pose: PoseLandmarker? = null
    private var poseFull = false
    private val delegates = HashMap<Feature, String>()

    @Volatile private var active: Set<Feature> = emptySet()
    @Volatile private var front = true
    private val assembler = FrameAssembler(sink)
    private val bitmaps = BitmapRing(3)
    private var lastStamp = 0L
    private var aspect = 0.75f

    val running get() = bound

    /**
     * Yuz suratini so'raydigan bo'lim (suhbatdosh): yuz atrofidagi piksellar va 5 nuqta beriladi.
     * MediaPipe oqimida chaqiriladi — qabul qiluvchi og'ir ishni o'z oqimida qilishi kerak.
     */
    @Volatile var faceCrop: ((FaceCrop) -> Unit)? = null
    /** Yuz surati ko'pi bilan shuncha ms da bir marta olinadi. */
    @Volatile var faceCropEveryMs = 400L
    private var lastCropAt = 0L

    /** Asosiy oqimdan: qaysi modellar kerakligini aytish. Bo'sh to'plam = kamera o'chadi. */
    fun configure(want: Set<Feature>, newTier: QualityGovernor.Tier = tier) {
        val tierChanged = newTier != tier
        features = want; tier = newTier
        Diag.tier = newTier.label
        if (want.isEmpty()) { stop(); return }
        worker.execute { prepareModels(want, newTier) }
        if (!bound || tierChanged) bindCamera()
    }

    /** Kamera tasvirini ko'rsatish (kuzatuv laboratoriyasi uchun). null = tasvirsiz, tejamkor. */
    fun setPreview(view: PreviewView?) {
        if (previewView === view) return
        previewView = view
        if (bound) bindCamera()
    }

    fun stop() {
        // Faqat o'zimiz ulagan bo'lsak: kamerani o'zi boshqaradigan bo'lim (Konter) ulanishini buzmaslik uchun.
        if (bound) provider?.unbindAll()
        bound = false
        active = emptySet()
        Diag.camera = "—"; Diag.models = "o'chiq"
        worker.execute { closeModels(emptySet()); assembler.clear() }
    }

    fun release() {
        stop()
        worker.shutdown()
    }

    // ---------- Kamera ----------

    private fun bindCamera() {
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            val p = runCatching { future.get() }.getOrElse { e -> Diag.lastError = "Kamera: ${e.message}"; return@addListener }
            provider = p
            if (features.isEmpty()) return@addListener
            bindUseCases(p)
        }, ContextCompat.getMainExecutor(activity))
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun bindUseCases(p: ProcessCameraProvider) {
        p.unbindAll()
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(tier.width, tier.height), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val analysisBuilder = ImageAnalysis.Builder()
            .setResolutionSelector(selector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            // Kadrni CameraX o'zi tik holatga buradi (libyuv, tez). Avval burilish MediaPipe'ga
            // berilardi va nuqtalar burilmagan kadrga nisbatan qaytib, skelet qo'lga nisbatan 90° qiyshiq
            // chizilardi. Endi model ham, ekran ham bir xil tik kadrni ko'radi.
            .setOutputImageRotationEnabled(true)
        // Xira yorug'likda ham kamera 24 fps dan tushmasin: kuzatuv silliqligi uchun.
        Camera2Interop.Extender(analysisBuilder)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(24, 30))
        val analysis = analysisBuilder.build().also { it.setAnalyzer(worker, ::analyze) }
        val cases = mutableListOf<UseCase>(analysis)
        previewView?.let { pv ->
            cases += Preview.Builder().setResolutionSelector(selector).build().also { it.setSurfaceProvider(pv.surfaceProvider) }
        }
        val selectors = listOf(CameraSelector.DEFAULT_FRONT_CAMERA, CameraSelector.DEFAULT_BACK_CAMERA)
        for (s in selectors) {
            try {
                p.bindToLifecycle(activity, s, *cases.toTypedArray())
                front = s == CameraSelector.DEFAULT_FRONT_CAMERA
                bound = true
                val res = analysis.resolutionInfo?.resolution
                Diag.camera = (if (front) "old " else "orqa ") + (res?.let { "${it.width}×${it.height}" } ?: "")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Kamera ulanmadi: $s", e)
            }
        }
        Diag.lastError = "Kamera topilmadi"
    }

    // ---------- Modellar ----------

    private fun prepareModels(want: Set<Feature>, t: QualityGovernor.Tier) {
        closeModels(want)
        if (Feature.HAND in want && hand == null) hand = create(Feature.HAND) { d ->
            HandLandmarker.createFromOptions(activity, HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(base("hand_landmarker.task", d))
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setResultListener { r: HandLandmarkerResult, _: MPImage -> onHand(r) }
                .setErrorListener { e -> Diag.lastError = "Qo'l: ${e.message}" }
                .build())
        }
        if (Feature.FACE in want && face == null) face = create(Feature.FACE) { d ->
            FaceLandmarker.createFromOptions(activity, FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(base("face_landmarker.task", d))
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setOutputFaceBlendshapes(true)
                .setOutputFacialTransformationMatrixes(true)
                .setResultListener { r: FaceLandmarkerResult, _: MPImage -> onFace(r) }
                .setErrorListener { e -> Diag.lastError = "Yuz: ${e.message}" }
                .build())
        }
        val wantFull = t == QualityGovernor.Tier.HIGH
        if (pose != null && poseFull != wantFull) { pose?.close(); pose = null }
        if (Feature.POSE in want && pose == null) {
            poseFull = wantFull
            pose = create(Feature.POSE) { d ->
                PoseLandmarker.createFromOptions(activity, PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(base(if (wantFull) "pose_landmarker_full.task" else "pose_landmarker_lite.task", d))
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumPoses(1)
                    .setMinPoseDetectionConfidence(0.5f)
                    .setMinPosePresenceConfidence(0.5f)
                    .setMinTrackingConfidence(0.5f)
                    .setOutputSegmentationMasks(false)
                    .setResultListener { r: PoseLandmarkerResult, _: MPImage -> onPose(r) }
                    .setErrorListener { e -> Diag.lastError = "Tana: ${e.message}" }
                    .build())
            }
        }
        active = buildSet {
            if (hand != null) add(Feature.HAND)
            if (face != null) add(Feature.FACE)
            if (pose != null) add(Feature.POSE)
        }
        assembler.clear()
        Diag.resetTracking()
        Diag.models = if (active.isEmpty()) "o'chiq" else active.joinToString("  ") { f ->
            val n = when (f) { Feature.HAND -> "qo'l"; Feature.FACE -> "yuz"; Feature.POSE -> if (poseFull) "tana+" else "tana" }
            "$n ${delegates[f] ?: "?"}"
        }
    }

    private fun base(file: String, d: Delegate) = BaseOptions.builder().setModelAssetPath(file).setDelegate(d).build()

    /** Avval GPU, ishlamasa CPU. Qaysi biri ishlagani diagnostikada ko'rinadi. */
    private fun <T> create(f: Feature, make: (Delegate) -> T): T? {
        for (d in listOf(Delegate.GPU, Delegate.CPU)) {
            try {
                val m = make(d)
                delegates[f] = if (d == Delegate.GPU) "GPU" else "CPU"
                return m
            } catch (e: Throwable) {
                Log.w(TAG, "$f $d ishlamadi", e)
            }
        }
        Diag.lastError = "$f modeli yuklanmadi"
        return null
    }

    private fun closeModels(keep: Set<Feature>) {
        if (Feature.HAND !in keep) { hand?.close(); hand = null }
        if (Feature.FACE !in keep) { face?.close(); face = null }
        if (Feature.POSE !in keep) { pose?.close(); pose = null }
        active = active intersect keep
    }

    // ---------- Kadr ----------

    private fun analyze(image: ImageProxy) {
        val now = SystemClock.uptimeMillis()
        Diag.cameraFps.tick(now)
        val want = active
        if (want.isEmpty() || assembler.inFlight() >= 2) {
            if (want.isNotEmpty()) Diag.droppedFrames++
            image.close(); return
        }
        // Kamera kadri olingan paytdan hisoblanadigan kechikish (sensor vaqti bir xil soatda bo'lsa).
        val camDelay = ((SystemClock.elapsedRealtimeNanos() - image.imageInfo.timestamp) / 1_000_000L)
            .takeIf { it in 0..300 } ?: 0L
        // Burilish yoqilgan bo'lsa 0 bo'ladi; ba'zi qurilmalarda e'tiborsiz qolsa, shu yerda hisobga olinadi.
        val rotation = image.imageInfo.rotationDegrees
        val bmp = try { bitmaps.fill(image, rotation) } finally { image.close() }
        aspect = bmp.width.toFloat() / bmp.height
        val stamp = maxOf(now, lastStamp + 1)
        lastStamp = stamp
        assembler.open(stamp, now - camDelay, want, front, aspect, bmp)
        val mp = BitmapImageBuilder(bmp).build()
        // Kadr allaqachon tik: modelga burilish berilmaydi (nuqtalar aynan shu kadrga nisbatan qaytadi).
        val opts = ImageProcessingOptions.builder().setRotationDegrees(0).build()
        try {
            hand?.detectAsync(mp, opts, stamp)
            face?.detectAsync(mp, opts, stamp)
            pose?.detectAsync(mp, opts, stamp)
        } catch (e: RuntimeException) {
            Diag.lastError = e.message
            assembler.drop(stamp)
        }
    }

    private fun onHand(r: HandLandmarkerResult) {
        val f = assembler.frontOf(r.timestampMs())
        assembler.put(r.timestampMs(), Feature.HAND) { it.hands = Convert.hands(r, f) }
    }

    private fun onFace(r: FaceLandmarkerResult) {
        val f = assembler.frontOf(r.timestampMs())
        // Tish va til modelda yo'q: og'iz ichidagi piksellardan taxmin (kadr hali band, xavfsiz o'qiladi).
        val mouth = runCatching {
            val bmp = assembler.bitmapOf(r.timestampMs())
            val pts = r.faceLandmarks().firstOrNull()
            if (bmp == null || pts == null || pts.size < 478) null
            else {
                val mesh = FloatArray(pts.size * 2)
                for (i in pts.indices) { mesh[i * 2] = pts[i].x(); mesh[i * 2 + 1] = pts[i].y() }
                uz.m1.v5.kernel.FaceDetailAnalysis.mouthPixels({ x, y -> bmp.getPixel(x, y) }, bmp.width, bmp.height, mesh)
            }
        }.getOrNull()
        // Kadr Bitmap'i slot yopilguncha (put'dan oldin) yaroqli: surat shu yerda olinadi.
        faceCrop?.let { sinkCrop -> runCatching { cropFace(r, sinkCrop) } }
        assembler.put(r.timestampMs(), Feature.FACE) { it.face = Convert.face(r, f, mouth) }
    }

    /** Yuz atrofini (35% zaxira bilan) nusxalab, 5 nuqtani shu bo'lakka nisbatan beradi. */
    private fun cropFace(r: FaceLandmarkerResult, sinkCrop: (FaceCrop) -> Unit) {
        val now = SystemClock.uptimeMillis()
        if (now - lastCropAt < faceCropEveryMs) return
        val pts = r.faceLandmarks().firstOrNull() ?: return
        if (pts.size < 468) return
        val bmp = assembler.bitmapOf(r.timestampMs()) ?: return
        val w = bmp.width; val h = bmp.height
        var x0 = 1f; var y0 = 1f; var x1 = 0f; var y1 = 0f
        for (p in pts) { x0 = minOf(x0, p.x()); x1 = maxOf(x1, p.x()); y0 = minOf(y0, p.y()); y1 = maxOf(y1, p.y()) }
        val mx = (x1 - x0) * 0.35f; val my = (y1 - y0) * 0.35f
        val left = ((x0 - mx) * w).toInt().coerceIn(0, w - 1)
        val top = ((y0 - my) * h).toInt().coerceIn(0, h - 1)
        val right = ((x1 + mx) * w).toInt().coerceIn(left + 1, w)
        val bottom = ((y1 + my) * h).toInt().coerceIn(top + 1, h)
        val rw = right - left; val rh = bottom - top
        if (rw < 24 || rh < 24) return
        lastCropAt = now
        val px = IntArray(rw * rh)
        runCatching { bmp.getPixels(px, 0, rw, left, top, rw, rh) }.onFailure { return }
        val five = FloatArray(10)
        for ((k, i) in uz.m1.v5.kernel.companion.FaceChip.MESH5.withIndex()) {
            five[k * 2] = pts[i].x() * w - left
            five[k * 2 + 1] = pts[i].y() * h - top
        }
        sinkCrop(FaceCrop(px, rw, rh, five, now))
    }

    private fun onPose(r: PoseLandmarkerResult) {
        val f = assembler.frontOf(r.timestampMs())
        assembler.put(r.timestampMs(), Feature.POSE) { it.pose = Convert.pose(r, f) }
    }

    companion object { private const val TAG = "M1v5" }
}

/** Yuz bo'lagi: piksellar (ARGB), o'lchami va 5 nuqta (bo'lak koordinatalarida). */
class FaceCrop(val px: IntArray, val w: Int, val h: Int, val five: FloatArray, val timeMs: Long)

/** Kamera kadrini qayta ishlatiladigan Bitmap'ga ko'chiradi (qator kengligi to'ldirmasini hisobga olib). */
private class BitmapRing(size: Int) {
    private val ring = arrayOfNulls<Bitmap>(size)
    private var i = 0
    private var scratch: ByteBuffer? = null

    private val upright = arrayOfNulls<Bitmap>(size)
    private val matrix = android.graphics.Matrix()
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    /** [rotation] ≠ 0 bo'lsa (qurilma kadrni o'zi burmagan), kadr shu yerda tik holatga buriladi. */
    fun fill(image: ImageProxy, rotation: Int): Bitmap {
        val raw = copy(image)
        if (rotation % 360 == 0) return raw
        val swap = rotation % 180 != 0
        val tw = if (swap) raw.height else raw.width
        val th = if (swap) raw.width else raw.height
        // copy() halqani bir qadam surgan: shu indeksdagi tik nusxa ham ishlovda emas.
        var u = upright[i]
        if (u == null || u.width != tw || u.height != th) {
            u?.recycle()
            u = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888); upright[i] = u
        }
        matrix.reset()
        matrix.postTranslate(-raw.width / 2f, -raw.height / 2f)
        matrix.postRotate(rotation.toFloat())
        matrix.postTranslate(tw / 2f, th / 2f)
        android.graphics.Canvas(u!!).drawBitmap(raw, matrix, paint)
        return u
    }

    private fun copy(image: ImageProxy): Bitmap {
        val w = image.width; val h = image.height
        i = (i + 1) % ring.size
        var b = ring[i]
        if (b == null || b.width != w || b.height != h) {
            b?.recycle()
            b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            ring[i] = b
        }
        val plane = image.planes[0]
        val src = plane.buffer.apply { rewind() }
        val row = w * 4
        if (plane.rowStride == row) {
            b!!.copyPixelsFromBuffer(src)
        } else {
            val buf = scratch?.takeIf { it.capacity() >= row * h } ?: ByteBuffer.allocateDirect(row * h).also { scratch = it }
            buf.clear()
            for (y in 0 until h) {
                src.limit(minOf(src.capacity(), y * plane.rowStride + row))
                src.position(y * plane.rowStride)
                buf.put(src)
            }
            src.clear()
            buf.flip()
            b!!.copyPixelsFromBuffer(buf)
        }
        return b
    }
}

/** Bir kadrning uchta model natijasini bitta [TrackFrame] ga yig'adi. */
private class FrameAssembler(private val sink: (TrackFrame) -> Unit) {
    class Slot(val stamp: Long, val captureMs: Long, val need: Set<Feature>, val front: Boolean, val aspect: Float, val bitmap: Bitmap?) {
        val got = HashSet<Feature>(3)
        var hands: List<HandObs> = emptyList()
        var face: FaceObs? = null
        var pose: PoseObs? = null
    }

    private val slots = LinkedHashMap<Long, Slot>()

    @Synchronized fun inFlight(): Int {
        // Javobi kelmay qolgan eski kadrlar (xato yoki model almashgan) tozalanadi.
        val now = SystemClock.uptimeMillis()
        val it = slots.values.iterator()
        while (it.hasNext()) if (now - it.next().stamp > 500) { it.remove(); Diag.droppedFrames++ }
        return slots.size
    }

    @Synchronized fun open(stamp: Long, captureMs: Long, need: Set<Feature>, front: Boolean, aspect: Float, bitmap: Bitmap?) {
        slots[stamp] = Slot(stamp, captureMs, need, front, aspect, bitmap)
    }

    @Synchronized fun drop(stamp: Long) { slots.remove(stamp) }
    @Synchronized fun clear() { slots.clear() }
    @Synchronized fun frontOf(stamp: Long) = slots[stamp]?.front ?: true
    /** Kadr hali ishlovda ekan, uning Bitmap'i qayta yozilmaydi (halqa 3, ishlovda ko'pi bilan 2). */
    @Synchronized fun bitmapOf(stamp: Long) = slots[stamp]?.bitmap

    fun put(stamp: Long, f: Feature, fill: (Slot) -> Unit) {
        val done: Slot
        synchronized(this) {
            val s = slots[stamp] ?: return
            fill(s)
            s.got += f
            if (!s.got.containsAll(s.need)) return
            slots.remove(stamp)
            // Bu kadrdan eskilari endi kerak emas: tartib buzilmasin.
            val it = slots.entries.iterator()
            while (it.hasNext()) if (it.next().key < stamp) { it.remove(); Diag.droppedFrames++ }
            done = s
        }
        val now = SystemClock.uptimeMillis()
        val latency = (now - done.captureMs).toFloat()
        Diag.trackFps.tick(now)
        Diag.latency.add(latency)
        if (Feature.HAND in done.need) Diag.hand.add(done.hands.maxOfOrNull { it.score })
        if (Feature.FACE in done.need) Diag.face.add(done.face?.score)
        if (Feature.POSE in done.need) Diag.pose.add(done.pose?.visibility?.let { v -> (v[11] + v[12] + v[23] + v[24]) / 4f })
        sink(TrackFrame(done.captureMs, latency, done.hands, done.face, done.pose, done.aspect))
    }
}

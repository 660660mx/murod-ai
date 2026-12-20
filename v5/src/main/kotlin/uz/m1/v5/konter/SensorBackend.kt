package uz.m1.v5.konter

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.StepDetector
import java.util.concurrent.Executors
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.tan

/**
 * ARCore bo'lmagan telefonlar uchun: orqa kamera tasviri, burilish — aylanish sensori, yurish — qadamlar.
 * Har qadam ~0.7 m oldinga (qarash tomoniga) silliq suriladi.
 */
class SensorBackend(private val ctx: Context, private val owner: LifecycleOwner, private val r3d: KonterGl? = null) : KonterBackend, SensorEventListener {
    override val name = "Sensor rejimi"
    override val realEye = false
    override val pose = PoseSample()
    override var status = "Kamera ochilmoqda…"
    override var onBitmap: ((Bitmap, ImageMapper) -> Unit)? = null
    @Volatile override var grabMs = 140L
    @Volatile override var grabSide = 320

    private val preview = PreviewView(ctx).apply {
        implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        scaleType = PreviewView.ScaleType.FILL_CENTER
    }
    /** O'yin dunyosi kamera tasviri ustida alohida shaffof GL sirtda (kamera CameraX'da). */
    private val glOverlay: GLSurfaceView? = r3d?.let { r ->
        r.overlay = true
        GLSurfaceView(ctx).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setZOrderMediaOverlay(true)
            preserveEGLContextOnPause = true
            setRenderer(object : GLSurfaceView.Renderer {
                private var sw = 1; private var sh = 1
                override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) { r.onSurfaceCreated() }
                override fun onSurfaceChanged(g: GL10?, w: Int, h: Int) { sw = w; sh = h; r.onSurfaceChanged(w, h) }
                override fun onDrawFrame(g: GL10?) { r.draw(if (pose.ok) pose.axes else null, projection(sw, sh)) }
            })
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }
    private val container = FrameLayout(ctx).apply {
        addView(preview, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        glOverlay?.let { addView(it, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }
    }
    override val view: View get() = container

    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rot = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val steps = StepDetector()
    private val r = FloatArray(9)
    private var target = Vec3.ZERO
    private var cur = Vec3.ZERO
    private var vfov = 62f
    private val worker = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var lastGrab = 0L
    @Volatile private var lastAxes: Axes? = null
    var stepLength = 0.7f
    @Volatile private var zoom = 1f
    private var camera: androidx.camera.core.Camera? = null
    override fun setZoom(z: Float) {
        zoom = z.coerceIn(1f, 4f)
        camera?.let { cam ->
            val st = cam.cameraInfo.zoomState.value
            val zr = zoom.coerceIn(st?.minZoomRatio ?: 1f, st?.maxZoomRatio ?: 1f)
            zoom = zr
            cam.cameraControl.setZoomRatio(zr)
        }
    }

    override fun projection(w: Int, h: Int): FloatArray {
        val imgAspect = 3f / 4f
        val viewAspect = w.toFloat() / h
        val f = if (viewAspect < imgAspect) vfov
            else Math.toDegrees(2 * atan(tan(Math.toRadians(vfov / 2.0)) * imgAspect / viewAspect)).toFloat()
        val fz = if (zoom > 1.01f) Math.toDegrees(2 * atan(tan(Math.toRadians(f / 2.0)) / zoom)).toFloat() else f
        return Mat.perspective(fz, viewAspect)
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun resume() {
        glOverlay?.onResume()
        rot?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        acc?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (rot == null) status = "Aylanish sensori yo'q: burilish sezilmaydi"
        val fut = ProcessCameraProvider.getInstance(ctx)
        fut.addListener({
            val p = runCatching { fut.get() }.getOrNull() ?: run { status = "Kamera ochilmadi"; return@addListener }
            provider = p
            p.unbindAll()
            val sel = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val pv = Preview.Builder().setResolutionSelector(sel).build().also { it.setSurfaceProvider(preview.surfaceProvider) }
            val an = ImageAnalysis.Builder().setResolutionSelector(sel)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build()
            an.setAnalyzer(worker) { img ->
                val now = System.currentTimeMillis()
                val cb = onBitmap
                if (cb == null || now - lastGrab < grabMs) { img.close(); return@setAnalyzer }
                lastGrab = now
                val raw = img.toBitmap()
                val deg = img.imageInfo.rotationDegrees
                img.close()
                val scale = grabSide.toFloat() / maxOf(raw.width, raw.height)
                val m = Matrix().apply { postRotate(deg.toFloat()); postScale(scale, scale) }
                val bmp = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                val vw = preview.width.toFloat(); val vh = preview.height.toFloat()
                val s = maxOf(vw / bmp.width, vh / bmp.height)
                val ox = (vw - bmp.width * s) / 2; val oy = (vh - bmp.height * s) / 2
                cb(bmp, ImageMapper { u, v, out -> out[0] = ox + u * bmp.width * s; out[1] = oy + v * bmp.height * s })
            }
            try {
                val cam = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, pv, an)
                camera = cam
                runCatching {
                    val info = Camera2CameraInfo.from(cam.cameraInfo)
                    val size = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    val fl = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                    if (size != null && fl != null && fl > 0) vfov = Math.toDegrees(2 * atan(maxOf(size.width, size.height) / (2.0 * fl))).toFloat()
                }
                status = "Yuring — har qadam o'yinda ham yuradi"
            } catch (e: Exception) { status = "Orqa kamera ochilmadi: ${e.message}" }
        }, ContextCompat.getMainExecutor(ctx))
    }

    override fun pause() {
        glOverlay?.onPause()
        sm.unregisterListener(this)
        provider?.unbindAll()
    }

    override fun release() { pause(); worker.shutdown() }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(r, e.values)
                val ax = Axes.fromSensor(r)
                lastAxes = ax
                pose.axes = ax
                // Qadamni silliq surish (≈250 ms).
                cur = cur + (target - cur) * 0.12f
                pose.real = Vec3(cur.x, 0f, cur.z)
                pose.ok = true
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (steps.add(e.values[0], e.values[1], e.values[2], e.timestamp / 1_000_000)) {
                    val ax = lastAxes ?: return
                    val f = ax.forward
                    val l = hypot(f.x, f.z)
                    if (l > 0.2f) target = target + Vec3(f.x / l, 0f, f.z / l) * stepLength
                }
            }
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}

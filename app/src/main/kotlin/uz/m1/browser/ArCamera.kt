package uz.m1.browser

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.os.SystemClock
import android.util.Log
import com.google.ar.core.Anchor
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import uz.m1.core.Pose
import uz.m1.core.Quat
import uz.m1.core.Vec3
import java.nio.ByteOrder
import kotlin.math.atan

/** Bitta kamera kadri bilan birga olingan fazoviy ma'lumot. */
class FrameMeta(val camera: Pose?, val focal: Float, val depth: DepthGrid?)

/** ARCore chuqurlik xaritasi. Tik turgan kadrning (u, v) nuqtasidan metr qaytaradi. */
class DepthGrid(private val w: Int, private val h: Int, private val mm: ShortArray, private val map: FloatArray) {
    fun at(u: Float, v: Float): Float? {
        val x = map[0] + map[1] * u + map[2] * v; val y = map[3] + map[4] * u + map[5] * v
        if (x !in 0f..0.999f || y !in 0f..0.999f) return null
        val d = mm[(y * h).toInt() * w + (x * w).toInt()].toInt() and 0x1FFF
        return if (d in 80..3000) d / 1000f else null
    }
}

/**
 * ARCore: 6 o'lchamli kuzatuv, chuqurlik va fon. GL oqimida ishlaydi.
 * Kamera ARCore'da bo'lgani uchun qo'l modeli kadrni ham shu yerdan oladi.
 */
class ArCamera(
    private val context: Context, private val rotation: () -> Int, private val size: () -> Pair<Int, Int>,
    private val onImage: (Bitmap, Long, FrameMeta) -> Unit, private val onFail: () -> Unit,
) : GlCamera {
    private var session: Session? = null
    private var uv: FloatArray? = null
    private var geometry = Triple(-1, 0, 0)
    private var depthOn = false
    private var resumed = false
    @Volatile var imageIntervalMs = 33L
    private var lastImage = 0L
    private val anchors = HashMap<Int, Anchor>()
    private val wishes = HashMap<Int, Pose?>()

    /** Asosiy oqim o'qiydigan so'nggi holat. */
    @Volatile var pose: Pose? = null; private set
    /** ARCore topgan eng past gorizontal tekislik (pol), metr; topilmagan bo'lsa null. */
    @Volatile var floorY: Float? = null; private set
    private var planeTick = 0
    @Volatile var fovY = 1f; private set
    @Volatile var tracking = false; private set
    @Volatile var anchored: Map<Int, Pose> = emptyMap(); private set
    val hasDepth get() = depthOn

    /** Oynani real joyga mahkamlaydi; null — bo'shatadi. */
    fun anchor(id: Int, at: Pose?) { synchronized(wishes) { wishes[id] = at } }

    override val backgroundUv get() = uv

    override fun attach(texture: Int) {
        val s = Session(context)
        val c = Config(s)
        depthOn = s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
        c.depthMode = if (depthOn) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
        c.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
        c.focusMode = Config.FocusMode.AUTO
        c.lightEstimationMode = Config.LightEstimationMode.DISABLED
        c.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
        s.configure(c)
        s.setCameraTextureName(texture)
        session = s
        // Oldingi kamera seansi yopilib ulgurmagan bo'lishi mumkin.
        for (attempt in 1..8) try { s.resume(); break } catch (e: CameraNotAvailableException) { if (attempt == 8) throw e; Thread.sleep(200) }
        resumed = true
    }

    override fun failed() = onFail()

    fun pause() { if (resumed) { session?.pause(); resumed = false; tracking = false } }
    fun resume() { if (!resumed) try { session?.resume(); resumed = session != null } catch (e: Exception) { Log.e("M1AR", "resume", e); onFail() } }

    override fun update() {
        val s = session ?: return
        if (!resumed) return
        val (w, h) = size()
        if (w < 8 || h < 8) return
        val g = Triple(rotation(), w, h)
        if (g != geometry) { s.setDisplayGeometry(g.first, w, h); geometry = g; uv = null }
        val f = s.update()
        if (f.timestamp == 0L) return
        if (++planeTick % 30 == 0) runCatching {
            val camY = pose?.pos?.y ?: return@runCatching
            floorY = s.getAllTrackables(com.google.ar.core.Plane::class.java).filter { it.trackingState == TrackingState.TRACKING && it.subsumedBy == null && it.type == com.google.ar.core.Plane.Type.HORIZONTAL_UPWARD_FACING && it.centerPose.ty() < camY - .5f }.minOfOrNull { it.centerPose.ty() } ?: floorY
        }
        if (uv == null || f.hasDisplayGeometryChanged()) {
            val out = FloatArray(8)
            f.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f), Coordinates2d.TEXTURE_NORMALIZED, out)
            uv = out
        }
        val cam = f.camera
        val m = FloatArray(16)
        cam.getProjectionMatrix(m, 0, .02f, 30f)
        fovY = 2 * atan(1 / m[5])
        tracking = cam.trackingState == TrackingState.TRACKING
        if (!tracking) return
        val p = from(cam.displayOrientedPose)
        pose = p
        updateAnchors(s)
        val now = SystemClock.uptimeMillis()
        if (now - lastImage >= imageIntervalMs - 3) {
            try {
                f.acquireCameraImage().use { image -> lastImage = now; deliver(f, image, p, cam.imageIntrinsics.focalLength, now) }
            } catch (e: Exception) {
                // Kadr hali tayyor emas: navbatdagisi olinadi.
            }
        }
    }

    private fun updateAnchors(s: Session) {
        val w = synchronized(wishes) { HashMap(wishes).also { wishes.clear() } }
        for ((id, at) in w) {
            anchors.remove(id)?.detach()
            if (at != null) anchors[id] = s.createAnchor(com.google.ar.core.Pose(floatArrayOf(at.pos.x, at.pos.y, at.pos.z), floatArrayOf(at.rot.x, at.rot.y, at.rot.z, at.rot.w)))
        }
        anchored = anchors.filterValues { it.trackingState == TrackingState.TRACKING }.mapValues { from(it.value.pose) }
    }

    private fun deliver(f: Frame, image: Image, camera: Pose, focal: FloatArray, now: Long) {
        // Sensor tasviri yotiq; telefon tik turganda 90° buriladi.
        val turn = when (geometry.first) { 0 -> 90; 1 -> 0; 2 -> 270; else -> 180 }
        val b = YuvConverter.upright(image, turn)
        val depth = if (depthOn) runCatching { f.acquireDepthImage16Bits().use { d -> grid(f, d, turn) } }.getOrNull() else null
        val fp = if (turn % 180 == 0) focal[1] / image.height else focal[0] / image.width
        onImage(b, now, FrameMeta(camera, fp, depth))
    }

    private fun grid(f: Frame, d: Image, turn: Int): DepthGrid {
        // Tik kadr (u, v) -> yotiq kadr -> chuqurlik xaritasi: uch nuqtadan affin bog'lanish.
        fun raw(u: Float, v: Float) = when (turn) { 90 -> floatArrayOf(v, 1 - u); 270 -> floatArrayOf(1 - v, u); 180 -> floatArrayOf(1 - u, 1 - v); else -> floatArrayOf(u, v) }
        val i = raw(0f, 0f) + raw(1f, 0f) + raw(0f, 1f); val o = FloatArray(6)
        f.transformCoordinates2d(Coordinates2d.IMAGE_NORMALIZED, i, Coordinates2d.TEXTURE_NORMALIZED, o)
        val p = d.planes[0]; val src = p.buffer.order(ByteOrder.nativeOrder()).asShortBuffer(); val row = p.rowStride / 2
        val out = ShortArray(d.width * d.height)
        for (y in 0 until d.height) { src.position(y * row); src.get(out, y * d.width, d.width) }
        return DepthGrid(d.width, d.height, out, floatArrayOf(o[0], o[2] - o[0], o[4] - o[0], o[1], o[3] - o[1], o[5] - o[1]))
    }

    private fun from(p: com.google.ar.core.Pose) = Pose(Vec3(p.tx(), p.ty(), p.tz()), Quat(p.qx(), p.qy(), p.qz(), p.qw()).normalized())

    override fun detach() {
        anchors.values.forEach { it.detach() }; anchors.clear()
        pause()
        session?.close(); session = null; tracking = false; pose = null; uv = null
    }

    companion object {
        enum class Support { YES, INSTALL, NO, UNKNOWN }

        fun support(context: Context): Support = when (ArCoreApk.getInstance().checkAvailability(context)) {
            ArCoreApk.Availability.SUPPORTED_INSTALLED -> Support.YES
            ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED, ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD -> Support.INSTALL
            ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> Support.NO
            else -> Support.UNKNOWN
        }

        /** true — o'rnatilgan; false — Play Market oynasi ochildi. Foydalanuvchi rad etsa xato otiladi. */
        fun install(activity: Activity) = ArCoreApk.getInstance().requestInstall(activity, true) == ArCoreApk.InstallStatus.INSTALLED
    }
}

/** YUV_420_888 -> tik turgan ARGB rasm. */
object YuvConverter {
    private var pixels = IntArray(0)
    fun upright(image: Image, turn: Int): Bitmap {
        val w = image.width; val h = image.height
        val (py, pu, pv) = image.planes
        val y = py.buffer; val u = pu.buffer; val v = pv.buffer
        val ow = if (turn % 180 == 0) w else h; val oh = if (turn % 180 == 0) h else w
        if (pixels.size != w * h) pixels = IntArray(w * h)
        val yr = py.rowStride; val ys = py.pixelStride; val cr = pu.rowStride; val cs = pu.pixelStride
        val row = ByteArray(yr.coerceAtLeast(w * ys))
        for (j in 0 until h) {
            y.position(j * yr); y.get(row, 0, minOf((w - 1) * ys + 1, y.remaining()))
            val c0 = j / 2 * cr
            for (i in 0 until w) {
                val c = c0 + i / 2 * cs
                val yy = (row[i * ys].toInt() and 255) - 16; val uu = (u.get(c).toInt() and 255) - 128; val vv = (v.get(c).toInt() and 255) - 128
                val a = 1192 * yy.coerceAtLeast(0)
                val r = (a + 1634 * vv shr 10).coerceIn(0, 255); val g = (a - 833 * vv - 400 * uu shr 10).coerceIn(0, 255); val b = (a + 2066 * uu shr 10).coerceIn(0, 255)
                val o = when (turn) { 90 -> i * ow + (ow - 1 - j); 270 -> (oh - 1 - i) * ow + j; 180 -> (oh - 1 - j) * ow + (ow - 1 - i); else -> j * ow + i }
                pixels[o] = -0x1000000 or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, ow, oh, Bitmap.Config.ARGB_8888)
    }
}

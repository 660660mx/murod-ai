package uz.m1.v5.konter

import android.app.Activity
import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.Surface
import android.view.View
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.kernel.konter.RoomScan
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * ARCore: telefon fazoda qayerda turganini santimetr aniqlikda biladi — real yursangiz, o'yinda ham yurasiz.
 * Fon (kamera tasviri) GL bilan chiziladi; [r3d] berilsa o'yin dunyosi shu kadrning o'zida, eng yangi kamera holati bilan
 * 3D chiziladi (kechikish yo'q). [depth] — ARCore chuqurligi: haqiqiy narsalar virtual narsalarni to'sadi.
 */
class ArBackend(
    private val activity: Activity,
    private val findFloor: Boolean = false,
    private val r3d: ArOverlay? = null,
    private val depth: Boolean = false,
) : KonterBackend, GLSurfaceView.Renderer {
    override val name = "ARCore"
    override val realEye = true
    override val pose = PoseSample()
    @Volatile override var status = "ARCore ishga tushmoqda…"
    @Volatile override var onBitmap: ((Bitmap, ImageMapper) -> Unit)? = null
    @Volatile override var grabMs = 150L
    @Volatile override var grabSide = 320
    @Volatile override var floorY: Float? = null
    private var lastPlaneScan = 0L

    private val gl = GLSurfaceView(activity).apply {
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(if (r3d != null) 3 else 2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(this@ArBackend)
        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }
    override val view: View get() = gl

    private var session: Session? = null
    private var config: Config? = null
    /** Chuqurlik shu telefonda bormi (sessiya ochilgandan keyin ma'lum). */
    @Volatile var depthSupported = false; private set
    @Volatile var depthOn = false; private set
    /** Xonani skanerlash: pol va devor tekisliklari (har 0.4 s yangilanadi). */
    @Volatile var scanning = false
        set(v) { field = v; reconfigure() }
    @Volatile var planes: List<RoomScan.Plane> = emptyList(); private set
    /** Skanerda topilgan tekisliklar uchburchaklari (real dunyo, x,y,z), chizish uchun. */
    @Volatile var planeTris: FloatArray = FloatArray(0); private set
    private var lastPlanes = 0L
    private val depthA = FloatArray(4); private val depthB = FloatArray(2)
    private val proj = FloatArray(16)
    private val viewM = FloatArray(16)
    @Volatile private var projReady = false
    private var w = 1; private var h = 1
    private var lastGrab = 0L

    companion object {
        /** ARCore shu telefonda bormi (o'rnatilgan va qo'llab-quvvatlanadi). */
        fun ready(a: Activity): Boolean = runCatching {
            ArCoreApk.getInstance().checkAvailability(a) == ArCoreApk.Availability.SUPPORTED_INSTALLED
        }.getOrDefault(false)

        fun supported(a: Activity): Boolean = runCatching { ArCoreApk.getInstance().checkAvailability(a).isSupported }.getOrDefault(false)
    }

    override fun projection(w: Int, h: Int): FloatArray = synchronized(proj) { proj.copyOf() }.also { it[0] *= zoom; it[5] *= zoom }
    @Volatile private var zoom = 1f
    override fun setZoom(z: Float) { zoom = z.coerceIn(1f, 4f) }
    private val uvZoom: FloatBuffer = floatBuf(FloatArray(8))
    private val projZ = FloatArray(16)
    fun hasProjection() = projReady

    override fun resume() {
        if (session == null) {
            try {
                session = Session(activity).also { s ->
                    val c = Config(s)
                    c.focusMode = Config.FocusMode.AUTO
                    c.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                    depthSupported = s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                    config = c
                    applyConfig(s, c)
                }
            } catch (e: Exception) { status = "ARCore ochilmadi: ${e.javaClass.simpleName}"; return }
        }
        try { session?.resume() } catch (e: Exception) { status = "Kamera band: ${e.message}"; return }
        gl.onResume()
    }

    private fun applyConfig(s: Session, c: Config) {
        c.planeFindingMode = when {
            scanning -> Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
            findFloor -> Config.PlaneFindingMode.HORIZONTAL
            else -> Config.PlaneFindingMode.DISABLED
        }
        c.lightEstimationMode = if (r3d != null) Config.LightEstimationMode.AMBIENT_INTENSITY else Config.LightEstimationMode.DISABLED
        depthOn = depth && depthSupported && r3d != null
        c.depthMode = if (depthOn) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
        runCatching { s.configure(c) }.onFailure { depthOn = false }
    }

    private fun reconfigure() {
        val s = session ?: return
        val c = config ?: return
        gl.queueEvent { applyConfig(s, c) }
    }

    override fun pause() { gl.onPause(); session?.pause() }

    override fun release() { pause(); session?.close(); session = null }

    /** Skanerlangan tekisliklar: real dunyo ko'pburchaklari (RoomScan uchun) va chizish uchun uchburchaklar. */
    private fun collectPlanes(s: Session) {
        val list = ArrayList<RoomScan.Plane>()
        val tris = ArrayList<Float>()
        val tmp = FloatArray(3)
        for (pl in s.getAllTrackables(com.google.ar.core.Plane::class.java)) {
            if (pl.trackingState != TrackingState.TRACKING || pl.subsumedBy != null) continue
            val poly = pl.polygon ?: continue
            val n = poly.limit() / 2
            if (n < 3) continue
            val cp = pl.centerPose
            val xz = FloatArray(n * 2); val ys = FloatArray(n)
            for (i in 0 until n) {
                cp.transformPoint(floatArrayOf(poly.get(i * 2), 0f, poly.get(i * 2 + 1)), 0, tmp, 0)
                xz[i * 2] = tmp[0]; xz[i * 2 + 1] = tmp[2]; ys[i] = tmp[1]
            }
            val vertical = pl.type == com.google.ar.core.Plane.Type.VERTICAL
            if (pl.type == com.google.ar.core.Plane.Type.HORIZONTAL_DOWNWARD_FACING) continue
            list += RoomScan.Plane(vertical, cp.ty(), xz)
            // Yelpig'ich uchburchaklar (ARCore ko'pburchagi qavariq).
            for (i in 1 until n - 1) for (k in intArrayOf(0, i, i + 1)) { tris += xz[k * 2]; tris += ys[k] + 0.01f; tris += xz[k * 2 + 1] }
        }
        planes = list
        planeTris = tris.toFloatArray()
    }

    // ---------- GL ----------

    private var tex = 0
    private var program = 0
    private var aPos = 0; private var aTex = 0
    private val quad: FloatBuffer = floatBuf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uv: FloatBuffer = floatBuf(FloatArray(8))

    private fun floatBuf(a: FloatArray) = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0); tex = t[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        program = link(
            "attribute vec4 a_Pos; attribute vec2 a_Tex; varying vec2 v_Tex; void main(){ gl_Position=a_Pos; v_Tex=a_Tex; }",
            "#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying vec2 v_Tex; uniform samplerExternalOES s; void main(){ gl_FragColor=texture2D(s,v_Tex); }",
        )
        aPos = GLES20.glGetAttribLocation(program, "a_Pos"); aTex = GLES20.glGetAttribLocation(program, "a_Tex")
        r3d?.onSurfaceCreated()
    }

    private fun link(vs: String, fs: String): Int {
        fun sh(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, sh(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(p, sh(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(p)
        return p
    }

    override fun onSurfaceChanged(g: GL10?, width: Int, height: Int) {
        w = width; h = height
        GLES20.glViewport(0, 0, width, height)
        @Suppress("DEPRECATION")
        val rot = activity.windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_0
        session?.setDisplayGeometry(rot, width, height)
        r3d?.onSurfaceChanged(width, height)
    }

    override fun onDrawFrame(g: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = session ?: return
        val frame = try { s.setCameraTextureName(tex); s.update() } catch (e: Exception) { status = "ARCore: ${e.javaClass.simpleName}"; return }
        if (frame.hasDisplayGeometryChanged()) {
            quad.position(0); uv.position(0)
            frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quad, Coordinates2d.TEXTURE_NORMALIZED, uv)
            quad.position(0); uv.position(0)
            // Ekran NDC → chuqurlik teksturasi (kamera teksturasi bilan bir xil yo'nalishda): afin o'zgartirish.
            val o = FloatArray(6)
            frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f), Coordinates2d.TEXTURE_NORMALIZED, o)
            depthA[0] = o[2] - o[0]; depthA[1] = o[4] - o[0]; depthA[2] = o[3] - o[1]; depthA[3] = o[5] - o[1]
            depthB[0] = o[0]; depthB[1] = o[1]
        }
        if (frame.timestamp == 0L) return
        // Fon
        GLES20.glUseProgram(program)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad)
        val z = zoom
        if (z > 1.01f) {
            // Kattalashtirish: tekstura koordinatalarini markazga qisamiz (burilishdan qat'i nazar to'g'ri).
            var mx = 0f; var my = 0f
            for (i in 0 until 4) { mx += uv.get(i * 2); my += uv.get(i * 2 + 1) }
            mx /= 4; my /= 4
            for (i in 0 until 4) { uvZoom.put(i * 2, mx + (uv.get(i * 2) - mx) / z); uvZoom.put(i * 2 + 1, my + (uv.get(i * 2 + 1) - my) / z) }
            uvZoom.position(0)
        }
        GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, if (z > 1.01f) uvZoom else uv)
        GLES20.glEnableVertexAttribArray(aPos); GLES20.glEnableVertexAttribArray(aTex)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        val cam = frame.camera
        synchronized(proj) { cam.getProjectionMatrix(proj, 0, 0.05f, 200f) }
        projReady = true
        if (cam.trackingState == TrackingState.TRACKING) {
            cam.getViewMatrix(viewM, 0)
            val p = cam.pose
            pose.axes = Axes.fromView(viewM)
            pose.real = Vec3(p.tx(), p.ty(), p.tz())
            pose.ok = true
            pose.stamp = frame.timestamp
            status = if (depthOn) "ARCore + chuqurlik: haqiqiy narsalar to'sadi" else "ARCore: yuring — o'yinda ham yurasiz"
        } else {
            pose.ok = false
            status = when (cam.trackingFailureReason) {
                TrackingFailureReason.INSUFFICIENT_LIGHT -> "Yorug'lik kam"
                TrackingFailureReason.EXCESSIVE_MOTION -> "Sekinroq harakatlaning"
                TrackingFailureReason.INSUFFICIENT_FEATURES -> "Kamerani naqshli joyga qarating (oq devor emas)"
                else -> "Kamerani atrofga sekin aylantiring…"
            }
        }
        val now = System.currentTimeMillis()
        // 3D o'yin dunyosi: yorug'lik, chuqurlik, keyin sahna.
        r3d?.let { r ->
            runCatching {
                val le = frame.lightEstimate
                if (le.state == com.google.ar.core.LightEstimate.State.VALID) r.envLight = r.envLight * 0.9f + 0.1f * (le.pixelIntensity / 0.45f).coerceIn(0.35f, 1.6f)
            }
            if (depthOn && pose.ok) {
                try {
                    frame.acquireDepthImage16Bits().use { img ->
                        val p0 = img.planes[0]
                        r.uploadDepth(img.width, img.height, p0.buffer, p0.rowStride, depthA, depthB)
                    }
                } catch (_: Exception) { /* hali tayyor emas */ }
            }
            synchronized(proj) { System.arraycopy(proj, 0, projZ, 0, 16) }
            projZ[0] *= zoom; projZ[5] *= zoom
            r.draw(if (pose.ok) pose.axes else null, projZ)
        }
        if (scanning && now - lastPlanes > 400) { lastPlanes = now; collectPlanes(s) }
        // Pol: kameradan kamida 0.5 m pastdagi eng katta gorizontal tekislik.
        if (findFloor && pose.ok && now - lastPlaneScan > 500) {
            lastPlaneScan = now
            var best: com.google.ar.core.Plane? = null
            for (pl in s.getAllTrackables(com.google.ar.core.Plane::class.java)) {
                if (pl.trackingState != TrackingState.TRACKING || pl.type != com.google.ar.core.Plane.Type.HORIZONTAL_UPWARD_FACING || pl.subsumedBy != null) continue
                if (pl.centerPose.ty() > pose.real.y - 0.5f) continue
                if (best == null || pl.extentX * pl.extentZ > best.extentX * best.extentZ) best = pl
            }
            best?.let { floorY = it.centerPose.ty() }
        }
        // Odamlarni topish uchun kichik kadr.
        val cb = onBitmap ?: return
        if (now - lastGrab < grabMs) return
        lastGrab = now
        val img = try { frame.acquireCameraImage() } catch (e: Exception) { return }
        val bmp: Bitmap
        try { bmp = Yuv.toBitmapRotated90(img, grabSide) } finally { img.close() }
        // Tik bitmap (u,v) → CPU tasvir (v, 1−u) → ekran (ARCore o'zgartirishi).
        val pts = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f)
        val outV = FloatArray(6)
        frame.transformCoordinates2d(Coordinates2d.IMAGE_NORMALIZED, pts, Coordinates2d.VIEW_NORMALIZED, outV)
        val vw = w.toFloat(); val vh = h.toFloat()
        // Affin: P(x,y) = o + x·ex + y·ey (CPU tasvir normallashgan → ekran).
        val ox = outV[0]; val oy = outV[1]; val exx = outV[2] - ox; val exy = outV[3] - oy; val eyx = outV[4] - ox; val eyy = outV[5] - oy
        cb(bmp, ImageMapper { u, v, out ->
            val x = v; val y = 1f - u
            out[0] = (ox + x * exx + y * eyx) * vw
            out[1] = (oy + x * exy + y * eyy) * vh
        })
    }
}

/** ARCore YUV_420_888 kadrini kichik, 90° burilgan (tik) RGB bitmapga. */
object Yuv {
    fun toBitmapRotated90(img: android.media.Image, maxSide: Int): Bitmap {
        val iw = img.width; val ih = img.height
        val step = maxOf(1, maxOf(iw, ih) / maxSide)
        val ow = ih / step; val oh = iw / step  // burilgandan keyin
        val y = img.planes[0]; val u = img.planes[1]; val v = img.planes[2]
        val yb = y.buffer; val ub = u.buffer; val vb = v.buffer
        val yRow = y.rowStride; val uvRow = u.rowStride; val uvPix = u.pixelStride
        val px = IntArray(ow * oh)
        for (oy in 0 until oh) {
            val sx = oy * step
            for (ox in 0 until ow) {
                val sy = (ih - 1) - ox * step
                val yy = (yb.get(sy * yRow + sx).toInt() and 0xFF)
                val uvi = (sy / 2) * uvRow + (sx / 2) * uvPix
                val uu = (ub.get(uvi).toInt() and 0xFF) - 128
                val vv = (vb.get(uvi).toInt() and 0xFF) - 128
                val r = (yy + 1.402f * vv).toInt().coerceIn(0, 255)
                val g = (yy - 0.344f * uu - 0.714f * vv).toInt().coerceIn(0, 255)
                val b = (yy + 1.772f * uu).toInt().coerceIn(0, 255)
                px[oy * ow + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(px, ow, oh, Bitmap.Config.ARGB_8888)
    }
}

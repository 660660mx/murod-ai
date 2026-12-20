package uz.m1.v5.screens

import android.graphics.Rect
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HeadAnalysis
import uz.m1.v5.kernel.HeadParallax
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * "Deraza" (R-103): yuz kuzatuvidan ko'z joyi olinadi va 3D xona qiyshiq proyeksiya bilan chiziladi.
 * Faqat yuz modeli ishlaydi (NF-03). Kuzatuv 30 Gs, chizish ekran chastotasida (60–120 Gs) silliq.
 */
class ParallaxScreen(host: MainActivity) : Screen(host) {
    override val title = "Deraza: bosh-parallaks"
    override val features = setOf(Feature.FACE)
    override val handCursor = false
    override val edgeToEdge = true

    private val parallax = HeadParallax()
    @Volatile private var eye = Vec3(0f, 0f, 40f)
    @Volatile private var faceAt = 0L
    @Volatile private var yaw = 0f
    private var gl: GLSurfaceView? = null
    private var status: TextView? = null
    private var overlay: LinearLayout? = null
    private var lastStatus = 0L

    override fun createView(): View {
        val h = host
        if (!h.hasCamera) return FrameLayout(h).apply {
            addView(cameraNeeded(h, "Deraza boshingiz qayerdaligini old kamera orqali biladi."))
        }
        val root = FrameLayout(h)
        val dm = h.resources.displayMetrics
        val view = GLSurfaceView(h).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 16, 4)
            preserveEGLContextOnPause = true
            setRenderer(ParallaxRenderer(dm.xdpi, dm.ydpi, parallax) { eye })
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        gl = view
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        col.addView(header(h, title))
        col.addView(View(h), LinearLayout.LayoutParams(1, 0, 1f))
        val bottom = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(0xB30B0F17.toInt(), h.dp(18f))
            setPadding(h.dp(16), h.dp(12), h.dp(16), h.dp(12))
        }
        status = Ui.label(h, "Yuzingizni kameraga qarating", 14f, Palette.textDim).apply { gravity = Gravity.CENTER }
        bottom.addView(status)
        bottom.addView(Ui.button(h, "Markazlash", primary = false) { parallax.recenter() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = h.dp(10)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(10) })
        col.addView(bottom, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(h.dp(16), 0, h.dp(16), h.dp(16))
        })
        overlay = col
        root.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    override fun onInsets(safe: Rect) { overlay?.setPadding(safe.left, safe.top, safe.right, safe.bottom) }

    override fun onCommand(c: uz.m1.v5.kernel.voice.Command): String? =
        if (c.intent == uz.m1.v5.kernel.voice.Intent.RECENTER) { parallax.recenter(); "Markazlandi." } else null

    override fun onShown() { gl?.onResume() }
    override fun onHidden() { gl?.onPause() }

    override fun onFrame(frame: TrackFrame) {
        val f = frame.face ?: return
        val head = HeadAnalysis.analyze(f)
        yaw = head.yaw
        // Ko'z joyi to'g'ridan-to'g'ri ko'z nuqtalaridan (ko'zgu kadr, tik): belgilar ekrandagi
        // ko'rinish bilan bir xil, burilish matritsasining o'q almashinuvlariga bog'liq emas.
        val l = f.keyPoints[HeadAnalysis.KP_LEFT_EYE].xy()
        val r = f.keyPoints[HeadAnalysis.KP_RIGHT_EYE].xy()
        val raw = HeadAnalysis.eyeFromLandmarks(l, r, aspect = frame.aspect)
        eye = parallax.update(raw, frame.timeMs)
        faceAt = frame.timeMs
    }

    override fun onVsync(nowMs: Long) {
        if (nowMs - lastStatus < 200) return
        lastStatus = nowMs
        val s = status ?: return
        s.text = when {
            nowMs - faceAt > 700 -> "Yuz topilmadi: telefonni yuzingizga qarating"
            !parallax.calibrated -> "Markazlanmoqda… to'g'ri qarab turing"
            else -> "Boshni chapga-o'ngga, yaqin-uzoq qimirlating · ${eye.z.toInt()} sm · burilish ${yaw.toInt()}°"
        }
    }
}

/**
 * Xona: orqa devor, pol, ship va yon devorlarda 2 sm katak; turli chuqurlikda kublar,
 * bittasi ekrandan oldinga chiqib turadi. Hammasi santimetrda, ekran tekisligi z = 0.
 */
private class ParallaxRenderer(
    private val xdpi: Float,
    private val ydpi: Float,
    private val parallax: HeadParallax,
    private val eyeSource: () -> Vec3,
) : GLSurfaceView.Renderer {
    private var program = 0
    private var uMvp = 0
    private var uTint = 0
    private lateinit var lines: FloatBuffer
    private var lineCount = 0
    private lateinit var cube: FloatBuffer
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var halfW = 3.4f
    private var halfH = 7.3f
    private var depth = 24f
    private var smooth = Vec3(0f, 0f, 40f)
    private var lastNs = 0L
    private val start = SystemClock.uptimeMillis()

    // x, y, z (sm, ekran tekisligi z = 0), yarim o'lcham, rang. Turli chuqurlikda: yaqinlari
    // kichik, uzoqdagilari kattaroq — parallaks (bir-biriga nisbatan siljish) aniq seziladi.
    private val cubes = arrayOf(
        floatArrayOf(-1.5f, -4.0f, -6f, 0.7f, 0.30f, 0.64f, 1f),
        floatArrayOf(1.6f, 2.2f, -12f, 0.9f, 1f, 0.72f, 0.42f),
        floatArrayOf(-1.0f, 4.6f, -19f, 1.0f, 0.72f, 0.55f, 1f),
        floatArrayOf(1.2f, -1.6f, -3f, 0.5f, 0.95f, 0.45f, 0.45f),
        floatArrayOf(0.0f, 0.4f, 1.6f, 0.4f, 0.24f, 0.86f, 0.59f),
    )

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        program = link(
            """#version 300 es
            uniform mat4 uMvp;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec4 aCol;
            out vec4 vCol;
            void main() { gl_Position = uMvp * vec4(aPos, 1.0); vCol = aCol; }""",
            """#version 300 es
            precision mediump float;
            uniform vec4 uTint;
            in vec4 vCol;
            out vec4 o;
            void main() { o = vCol * uTint; }""",
        )
        uMvp = GLES30.glGetUniformLocation(program, "uMvp")
        uTint = GLES30.glGetUniformLocation(program, "uTint")
        cube = buildCube()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glLineWidth(2f)
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        // Ekranning haqiqiy fizik o'lchami: parallaks fizik jihatdan to'g'ri bo'lsin.
        halfW = width / xdpi * 2.54f / 2f
        halfH = height / ydpi * 2.54f / 2f
        parallax.halfWidthCm = halfW
        parallax.halfHeightCm = halfH
        depth = halfH * 3.2f
        lines = buildRoom()
    }

    override fun onDrawFrame(unused: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 1f / 60f else ((now - lastNs) / 1e9f).coerceIn(0.001f, 0.1f)
        lastNs = now
        // Kuzatuv 30 Gs, ekran 60–120 Gs: oraliq kadrlarni yumshoq to'ldirish (vaqtga bog'liq, fps'ga emas).
        val target = eyeSource()
        val k = 1f - kotlin.math.exp(-dt * 18f)
        smooth = smooth + (target - smooth) * k

        GLES30.glClearColor(0.03f, 0.05f, 0.08f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val near = 1f
        val f = parallax.frustum(near, smooth)
        Matrix.frustumM(proj, 0, f[0], f[1], f[2], f[3], near, 200f)
        Matrix.setIdentityM(view, 0)
        Matrix.translateM(view, 0, -smooth.x, -smooth.y, -smooth.z)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, vp, 0)
        GLES30.glUniform4f(uTint, 1f, 1f, 1f, 1f)
        draw(lines, GLES30.GL_LINES, lineCount)

        val t = (SystemClock.uptimeMillis() - start) / 1000f
        for ((i, c) in cubes.withIndex()) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, c[0], c[1], c[2])
            Matrix.rotateM(model, 0, t * (18f + i * 7f), 0.3f, 1f, 0.2f)
            Matrix.scaleM(model, 0, c[3], c[3], c[3])
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES30.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
            GLES30.glUniform4f(uTint, c[4], c[5], c[6], 1f)
            drawCube()
        }
    }

    private fun draw(buf: FloatBuffer, mode: Int, count: Int) {
        val stride = 7 * 4
        buf.position(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, buf)
        GLES30.glEnableVertexAttribArray(0)
        buf.position(3)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, stride, buf)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glDrawArrays(mode, 0, count)
    }

    private fun drawCube() {
        // Kub: pozitsiya + yorug'lik koeffitsienti; rang uTint bilan ko'paytiriladi, yuzlar soyalanadi.
        val stride = 7 * 4
        cube.position(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, cube)
        GLES30.glEnableVertexAttribArray(0)
        cube.position(3)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, stride, cube)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
    }

    private fun buildRoom(): FloatBuffer {
        val v = ArrayList<Float>(8000)
        fun line(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float) {
            for ((x, y, z) in listOf(Triple(x1, y1, z1), Triple(x2, y2, z2))) {
                // Chuqurlashgan sari xira: masofa hissi.
                val fade = 1f - abs(z) / depth * 0.75f
                v += x; v += y; v += z
                v += 0.25f * fade; v += 0.62f * fade; v += 1f * fade; v += 0.85f
            }
        }
        val step = 2f
        val w = halfW; val h = halfH; val d = depth
        var z = 0f
        while (z >= -d - 0.01f) {
            line(-w, -h, z, w, -h, z); line(-w, h, z, w, h, z)
            line(-w, -h, z, -w, h, z); line(w, -h, z, w, h, z)
            z -= step
        }
        var x = -w
        while (x <= w + 0.01f) {
            line(x, -h, 0f, x, -h, -d); line(x, h, 0f, x, h, -d); line(x, -h, -d, x, h, -d)
            x += step
        }
        var y = -h
        while (y <= h + 0.01f) {
            line(-w, y, 0f, -w, y, -d); line(w, y, 0f, w, y, -d); line(-w, y, -d, w, y, -d)
            y += step
        }
        lineCount = v.size / 7
        return floatBuffer(v.toFloatArray())
    }

    private fun buildCube(): FloatBuffer {
        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f), floatArrayOf(1f, 0f, 0f),
            floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f),
        )
        val light = floatArrayOf(0.35f, 0.8f, 0.5f)
        val out = ArrayList<Float>(36 * 7)
        for (n in faces) {
            // Yuzning ikki o'qi.
            val u = if (abs(n[1]) > 0.5f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(0f, 1f, 0f)
            val w = floatArrayOf(n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
            val shade = 0.45f + 0.55f * maxOf(0f, n[0] * light[0] + n[1] * light[1] + n[2] * light[2])
            val corners = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)
            for ((a, b) in corners) {
                out += n[0] + u[0] * a + w[0] * b; out += n[1] + u[1] * a + w[1] * b; out += n[2] + u[2] * a + w[2] * b
                out += shade; out += shade; out += shade; out += 1f
            }
        }
        return floatBuffer(out.toFloatArray())
    }

    private fun floatBuffer(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    private fun link(vs: String, fs: String): Int {
        fun compile(type: Int, src: String): Int {
            val s = GLES30.glCreateShader(type)
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
            return s
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, compile(GLES30.GL_VERTEX_SHADER, vs))
        GLES30.glAttachShader(p, compile(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glLinkProgram(p)
        return p
    }
}

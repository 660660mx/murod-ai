package uz.m1.browser

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.util.Log
import android.view.TextureView
import uz.m1.core.games.Glyphs
import uz.m1.core.HandMesh
import uz.m1.core.HandSkeleton
import uz.m1.core.LightEstimate
import uz.m1.core.Marker
import uz.m1.core.Mat4
import uz.m1.core.Pose
import uz.m1.core.Quat
import uz.m1.core.Shaders
import uz.m1.core.Shape
import uz.m1.core.SkinEstimate
import uz.m1.core.Tier
import uz.m1.core.Vec3
import uz.m1.core.View3
import uz.m1.core.cross
import uz.m1.core.normalized
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer

class QuadDraw(val pose: Pose, val w: Float, val h: Float, val edge: FloatArray)
/** [color] berilsa, to'rning o'z rangi o'rniga ishlatiladi (o'yinlar). */
class ObjectDraw(val mesh: Int, val matrix: FloatArray, val highlight: Float, val color: FloatArray? = null, val metal: Float = 0f, val rough: Float = .5f, val glow: Float = 0f, val mirror: Boolean = false, val glyph: Int = -1)
/** Orqa ko'rinish: shu kameradan chizilgan rasm oynalar yuzasiga tushadi. */
class RearDraw(val view: View3, val objects: List<ObjectDraw>)
/** Virtual muhit; [place] — Shaders.ENV_FRAGMENT dagi raqam. */
class EnvDraw(val place: Int, val table: Float, val hasTable: Boolean, val tint: Vec3, val scale: Float, val detail: Boolean, val time: Float, val yaw: Float = 0f)
class ButtonDraw(val matrix: FloatArray, val press: Float, val color: FloatArray)
class HandDraw(val mirrored: Boolean, val bones: FloatArray, val toImage: FloatArray, val skin: SkinEstimate)

/** Bitta kadrning o'zgarmas tavsifi: asosiy oqim yasaydi, GL oqimi chizadi. */
class Scene(
    val view: View3, val windows: List<QuadDraw>, val objects: List<ObjectDraw>, val buttons: List<ButtonDraw>,
    val hands: List<HandDraw>, val markers: List<Marker>, val tips: FloatArray, val light: LightEstimate,
    val glowPos: Vec3, val glowColor: Vec3, val floorY: Float?, val grid: Float, val real: Float,
    val tier: Tier, val scale: Float, val shadowPower: Float,
    val env: EnvDraw? = null, val fog: Float = 0f, val far: Float = 30f, val shadowHalf: Float = .40f, val shadowDepth: Float = .5f, val lightWorld: Vec3? = null,
    val rear: RearDraw? = null, val fogColor: Vec3 = Vec3(.62f, .72f, .80f),
) {
    /** Shu sahna, faqat qo'llar yangi: asosiy oqim band bo'lsa ham qo'l silliq yuradi. */
    fun with(h: List<HandDraw>) = Scene(view, windows, objects, buttons, h, markers, tips, light, glowPos, glowColor, floorY, grid, real, tier, scale, shadowPower, env, fog, far, shadowHalf, shadowDepth, lightWorld, rear, fogColor)
}

/** ARCore kabi GL oqimida ishlaydigan kamera manbasi. */
interface GlCamera {
    fun attach(texture: Int)
    /** Yangi kadrni oladi. */
    fun update()
    /** Fon uchun 4 uchning tekstura koordinatalari yoki hali kadr yo'q bo'lsa null. */
    val backgroundUv: FloatArray?
    fun detach()
    fun failed()
}

/** O'z oqimidagi EGL: shaffof ustki qatlam va (AR rejimida) ostki kamera foni. */
class GlStage(private val front: TextureView, private val back: TextureView, private val onInfo: (String, Int, Int) -> Unit, private val onFail: (String) -> Unit) : Thread("M1-GL") {
    init { priority = MAX_PRIORITY }
    private val lock = Object()
    private var scene: Scene? = null
    private val jobs = ArrayDeque<() -> Unit>()
    private var quit = false
    private var camera: GlCamera? = null

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var idle: EGLSurface = EGL14.EGL_NO_SURFACE
    private inner class Target(val view: TextureView) {
        var texture: SurfaceTexture? = null
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var size = 0L
    }
    private val top = Target(front)
    private val bottom = Target(back)

    /** GPU bitta kadrga sarflagan taxminiy vaqt, ms. */
    @Volatile var gpuMs = 0f; private set
    @Volatile var ready = false; private set

    /** Asosiy oqim kechiksa, shu funksiya qo'llarning hozirgi holatini beradi (GL oqimida chaqiriladi). */
    @Volatile var hands: (() -> List<HandDraw>?)? = null
    /** Yangi kadrni shuncha kutadi, ms; ekran tezligiga qarab belgilanadi. */
    @Volatile var patience = 22L

    fun draw(s: Scene) { synchronized(lock) { scene = s; lock.notifyAll() } }
    fun post(job: () -> Unit) { synchronized(lock) { if (!quit) { jobs.addLast(job); lock.notifyAll() } } }
    fun setCamera(c: GlCamera?) = post {
        camera?.detach()
        camera = c
        if (c != null) runCatching { c.attach(cameraTexture) }.onFailure { Log.e(TAG, "kamera", it); camera = null; runCatching { c.detach() }; c.failed() }
    }

    fun finish() {
        synchronized(lock) { quit = true; lock.notifyAll() }
        join(1500)
    }

    override fun run() {
        try {
            createEgl()
            setup()
            ready = true
            var last: Scene? = null; var spare = 0
            while (true) {
                var s: Scene?
                val work = ArrayList<() -> Unit>()
                synchronized(lock) {
                    // Oxirgi kadrdan keyin vaqtida yangisi kelmasa, o'sha sahna yangi qo'l holati bilan chiziladi.
                    val live = last?.hands?.isNotEmpty() == true && hands != null && camera == null && spare < 12
                    if (!quit && scene == null && jobs.isEmpty()) { if (live) lock.wait(patience) else while (!quit && scene == null && jobs.isEmpty()) lock.wait() }
                    if (quit) return@run
                    s = scene; scene = null
                    work += jobs; jobs.clear()
                }
                work.forEach { it() }
                if (s != null) { last = s; spare = 0; frame(s!!) }
                else if (work.isEmpty()) { val l = last; val h = hands?.let { f -> runCatching { f() }.getOrNull() }; spare++; if (l != null && !h.isNullOrEmpty()) frame(l.with(h)) }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "GL", e)
            onFail("3D grafika bu telefonda ishga tushmadi (${e.message ?: e.javaClass.simpleName})")
        } finally {
            runCatching { camera?.detach() }
            destroyEgl()
        }
    }

    // ---------- EGL ----------

    private fun createEgl() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val v = IntArray(2)
        check(EGL14.eglInitialize(display, v, 0, v, 1)) { "EGL" }
        fun pick(samples: Int): EGLConfig? {
            val a = intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE,
            )
            val out = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            return if (EGL14.eglChooseConfig(display, a, 0, out, 0, 1, n, 0) && n[0] > 0) out[0] else null
        }
        config = pick(4) ?: pick(0) ?: error("OpenGL ES 3 topilmadi")
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "OpenGL ES 3 topilmadi" }
        idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(display, idle, idle, context)
    }

    /** TextureView yuzasi almashgan yoki o'lchami o'zgargan bo'lsa moslaydi. */
    private fun use(t: Target, scale: Float): Boolean {
        val st = t.view.surfaceTexture
        val w = (t.view.width * scale).toInt(); val h = (t.view.height * scale).toInt()
        if (st == null || !t.view.isAvailable || w < 8 || h < 8) { drop(t); return false }
        val size = w.toLong() shl 32 or h.toLong()
        if (t.texture !== st || t.size != size) {
            drop(t)
            st.setDefaultBufferSize(w, h)
            val s = runCatching { EGL14.eglCreateWindowSurface(display, config, st, intArrayOf(EGL14.EGL_NONE), 0) }.getOrNull()
            if (s == null || s == EGL14.EGL_NO_SURFACE) return false
            t.surface = s; t.texture = st; t.size = size
        }
        if (!EGL14.eglMakeCurrent(display, t.surface, t.surface, context)) { drop(t); return false }
        glViewport(0, 0, w, h)
        return true
    }

    private fun drop(t: Target) {
        if (t.surface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(display, idle, idle, context)
            EGL14.eglDestroySurface(display, t.surface)
        }
        t.surface = EGL14.EGL_NO_SURFACE; t.texture = null; t.size = 0
        if (t === bottom) shown = null
    }

    private fun swap(t: Target) { if (!EGL14.eglSwapBuffers(display, t.surface)) drop(t) }

    private fun destroyEgl() {
        if (display == EGL14.EGL_NO_DISPLAY) return
        drop(top); drop(bottom)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (idle != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, idle)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
        display = EGL14.EGL_NO_DISPLAY
    }

    // ---------- Resurslar ----------

    private class Program(v: String, f: String) {
        val id = glCreateProgram()
        private val places = HashMap<String, Int>()
        init {
            for ((type, src) in listOf(GL_VERTEX_SHADER to v, GL_FRAGMENT_SHADER to f)) {
                val s = glCreateShader(type)
                glShaderSource(s, src); glCompileShader(s)
                val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
                check(ok[0] == GL_TRUE) { "shader: " + glGetShaderInfoLog(s) }
                glAttachShader(id, s); glDeleteShader(s)
            }
            glLinkProgram(id)
            val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
            check(ok[0] == GL_TRUE) { "dastur: " + glGetProgramInfoLog(id) }
        }
        fun at(n: String) = places.getOrPut(n) { glGetUniformLocation(id, n) }
        fun mat(n: String, m: FloatArray, count: Int = 1) = glUniformMatrix4fv(at(n), count, false, m, 0)
        fun v3(n: String, v: Vec3) = glUniform3f(at(n), v.x, v.y, v.z)
        fun v4(n: String, v: FloatArray) = glUniform4fv(at(n), v.size / 4, v, 0)
        fun f(n: String, v: Float) = glUniform1f(at(n), v)
        fun i(n: String, v: Int) = glUniform1i(at(n), v)
    }

    private class Mesh(val vao: Int, val buffers: IntArray, val count: Int, val texture: Int, val color: FloatArray, val metal: Float, val rough: Float)

    private class Set(samples: Int) {
        val hand = Program(Shaders.handVertex(), Shaders.handFragment(samples))
        val window = Program(Shaders.objectVertex(), Shaders.windowFragment(samples))
        val floor = Program(Shaders.objectVertex(), Shaders.floorFragment(samples))
        val thing = Program(Shaders.thingVertex(), Shaders.objectFragment(samples))
        fun free() = listOf(hand, window, floor, thing).forEach { glDeleteProgram(it.id) }
    }

    private var set: Set? = null
    private var setTier: Tier? = null
    private lateinit var marker: Program
    private lateinit var shadowHand: Program
    private lateinit var shadowThing: Program
    private var cameraProgram: Program? = null
    /** AIRTE X uslubi: ARCore kamera foniga qo'llanadi. */
    @Volatile var look = 0
    private var hand: Mesh? = null
    private val meshes = HashMap<Int, Mesh>()
    private lateinit var quad: Mesh
    private lateinit var knob: Mesh
    private val shadowTexture = IntArray(1)
    private val shadowFrame = IntArray(1)
    private var shadowSize = 0
    private var cameraTexture = 0
    private var frameTexture = 0
    private var frameBitmap: Bitmap? = null
    private var fence = 0L
    private var fenceAt = 0L

    private fun setup() {
        val gl = IntArray(2)
        glGetIntegerv(GL_MAJOR_VERSION, gl, 0); glGetIntegerv(GL_MINOR_VERSION, gl, 1)
        onInfo(glGetString(GL_RENDERER).orEmpty(), gl[0], gl[1])
        marker = Program(Shaders.objectVertex(), Shaders.markerFragment())
        shadowHand = Program(Shaders.shadowHandVertex(), Shaders.shadowFragment())
        shadowThing = Program(Shaders.shadowThingVertex(), Shaders.shadowFragment())
        quad = mesh(floatArrayOf(
            -.5f, -.5f, 0f, 0f, 0f, 1f, 0f, 1f, .5f, -.5f, 0f, 0f, 0f, 1f, 1f, 1f, .5f, .5f, 0f, 0f, 0f, 1f, 1f, 0f, -.5f, .5f, 0f, 0f, 0f, 1f, 0f, 0f,
        ), intArrayOf(0, 1, 2, 0, 2, 3), OBJECT, Shape.STRIDE)
        val k = Shape.box(1f, 1f, 1f, .18f)
        knob = mesh(k.vertices, k.indices, OBJECT, Shape.STRIDE)
        val t = IntArray(2)
        glGenTextures(2, t, 0)
        cameraTexture = t[0]; frameTexture = t[1]
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture)
        for ((p, v) in FILTERS) glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, p, v)
        glBindTexture(GL_TEXTURE_2D, frameTexture)
        for ((p, v) in FILTERS) glTexParameteri(GL_TEXTURE_2D, p, v)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun floats(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).also { (it as Buffer).position(0) }
    private fun ints(a: IntArray): IntBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer().put(a).also { (it as Buffer).position(0) }

    private fun mesh(v: FloatArray, idx: IntArray, layout: IntArray, stride: Int, texture: Int = 0, color: FloatArray = WHITE, metal: Float = 0f, rough: Float = .5f): Mesh {
        val vao = IntArray(1); val b = IntArray(2)
        glGenVertexArrays(1, vao, 0); glGenBuffers(2, b, 0)
        glBindVertexArray(vao[0])
        glBindBuffer(GL_ARRAY_BUFFER, b[0]); glBufferData(GL_ARRAY_BUFFER, v.size * 4, floats(v), GL_STATIC_DRAW)
        var at = 0
        layout.forEachIndexed { i, n -> glEnableVertexAttribArray(i); glVertexAttribPointer(i, n, GL_FLOAT, false, stride * 4, at * 4); at += n }
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, b[1]); glBufferData(GL_ELEMENT_ARRAY_BUFFER, idx.size * 4, ints(idx), GL_STATIC_DRAW)
        glBindVertexArray(0)
        return Mesh(vao[0], b, idx.size, texture, color, metal, rough)
    }

    private fun free(m: Mesh?) {
        m ?: return
        glDeleteVertexArrays(1, intArrayOf(m.vao), 0); glDeleteBuffers(2, m.buffers, 0)
        if (m.texture != 0) glDeleteTextures(1, intArrayOf(m.texture), 0)
    }

    fun setHandMesh(m: HandMesh) = post { free(hand); hand = mesh(m.vertices, m.indices, intArrayOf(3, 3, 2, 2, 4), HandMesh.STRIDE) }

    fun addMesh(id: Int, v: FloatArray, idx: IntArray, color: FloatArray, metal: Float, rough: Float, image: Bitmap?) = post {
        var tex = 0
        if (image != null) {
            val t = IntArray(1); glGenTextures(1, t, 0); tex = t[0]
            glBindTexture(GL_TEXTURE_2D, tex); GLUtils.texImage2D(GL_TEXTURE_2D, 0, image, 0); glGenerateMipmap(GL_TEXTURE_2D)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        }
        free(meshes[id]); meshes[id] = mesh(v, idx, OBJECT, Shape.STRIDE, tex, color, metal, rough)
    }

    fun removeMesh(id: Int) = post { free(meshes.remove(id)) }

    /** Qo'l yuzasiga tushiriladigan kamera kadri. */
    fun setFrame(b: Bitmap?) { synchronized(lock) { frameBitmap = b } }

    private fun prepare(tier: Tier) {
        if (setTier != tier) {
            set?.free(); set = Set(tier.shadowSamples); setTier = tier
        }
        if (tier.shadowSize != shadowSize) {
            if (shadowSize > 0) { glDeleteFramebuffers(1, shadowFrame, 0); glDeleteTextures(1, shadowTexture, 0) }
            shadowSize = tier.shadowSize
            if (shadowSize > 0) {
                glGenTextures(1, shadowTexture, 0); glBindTexture(GL_TEXTURE_2D, shadowTexture[0])
                glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, shadowSize, shadowSize, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, null)
                for (p in intArrayOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, p, GL_NEAREST)
                for (p in intArrayOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) glTexParameteri(GL_TEXTURE_2D, p, GL_CLAMP_TO_EDGE)
                glGenFramebuffers(1, shadowFrame, 0); glBindFramebuffer(GL_FRAMEBUFFER, shadowFrame[0])
                glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTexture[0], 0)
                glDrawBuffers(1, intArrayOf(GL_NONE), 0); glReadBuffer(GL_NONE)
                check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "soya xotirasi" }
                glBindFramebuffer(GL_FRAMEBUFFER, 0)
            }
        }
    }

    // ---------- Kadr ----------

    private fun frame(s: Scene) {
        checkFence()
        camera?.let { c ->
            c.backgroundUv?.let { uv -> if (use(bottom, 1f)) { background(uv); swap(bottom) } }
        }
        if (camera == null) s.env?.let { e -> if (moved(s, e) && use(bottom, e.scale)) { environment(s.view, e); swap(bottom) } }
        if (use(top, s.scale)) {
            prepare(s.tier)
            render(s)
            if (fence == 0L) { fence = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0); fenceAt = System.nanoTime() }
            swap(top)
        }
        // Keyingi kadr uchun kamera holati: fon va sahna bir xil holatdan chiziladi.
        camera?.let { c -> runCatching { c.update() }.onFailure { Log.w(TAG, "AR kadr", it) } }
    }

    private fun checkFence() {
        if (fence == 0L) return
        val r = glClientWaitSync(fence, 0, 0)
        if (r == GL_ALREADY_SIGNALED || r == GL_CONDITION_SATISFIED) {
            val ms = (System.nanoTime() - fenceAt) / 1e6f
            gpuMs += (ms - gpuMs) * .1f
            glDeleteSync(fence); fence = 0
        }
    }

    private fun background(uv: FloatArray) {
        val p = cameraProgram ?: (runCatching { Program(Shaders.CAMERA_VERTEX, uz.m1.core.Reality.GLSL) }.getOrNull() ?: Program(Shaders.CAMERA_VERTEX, Shaders.CAMERA_FRAGMENT)).also { cameraProgram = it }
        glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND)
        glUseProgram(p.id); glActiveTexture(GL_TEXTURE0); glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture); p.i("uTex", 0)
        p.i("uStyle", look); glUniform2f(p.at("uTexel"), 1f / 1280f, 1f / 720f); p.f("uTime", (System.nanoTime() % 1_000_000_000_000L) / 1e9f)
        glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, SCREEN)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 2, GL_FLOAT, false, 0, floats(uv))
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisableVertexAttribArray(0); glDisableVertexAttribArray(1)
        glEnable(GL_DEPTH_TEST)
    }

    private var envProgram: Program? = null
    /**
     * Muhit og'ir hisoblanadi. Kamera joyida tursa, u qayta chizilmaydi: bo'shagan GPU qo'l modeliga ishlaydi,
     * shuning uchun qo'l tezroq javob beradi.
     */
    private var shown: View3? = null; private var shownPlace = -1; private var shownAt = 0L; private var shownTint = 0f; private var shownYaw = 0f
    private fun moved(s: Scene, e: EnvDraw): Boolean {
        val now = System.nanoTime() / 1_000_000; val a = shown; val v = s.view
        val still = a != null && bottom.texture === back.surfaceTexture && shownPlace == e.place && a.width == v.width && a.height == v.height && a.fovY == v.fovY &&
            (a.camera.pos - v.camera.pos).length() < .0004f && (a.camera.rot * v.camera.rot.inverse()).let { q -> kotlin.math.abs(q.x) + kotlin.math.abs(q.y) + kotlin.math.abs(q.z) < .0006f } &&
            kotlin.math.abs(a.shiftX - v.shiftX) + kotlin.math.abs(a.shiftY - v.shiftY) < 1.5f && kotlin.math.abs(shownTint - e.tint.x) < .02f && kotlin.math.abs(shownYaw - e.yaw) < .0025f
        if (still && now - shownAt < (if (e.place == 0) 1000 else 140)) return false
        shown = v; shownPlace = e.place; shownAt = now; shownTint = e.tint.x; shownYaw = e.yaw
        return true
    }

    private val rearTexture = IntArray(1); private val rearFrame = IntArray(1); private val rearDepth = IntArray(1); private var rearTurn = 0
    /** Uchta oyna uchun bitta keng rasm; ikki kadrda bir yangilanadi. */
    private fun rearView(s: Scene, r: RearDraw, light: Vec3) {
        val w = r.view.width.toInt(); val h = r.view.height.toInt()
        if (rearFrame[0] == 0) {
            glGenTextures(1, rearTexture, 0); glBindTexture(GL_TEXTURE_2D, rearTexture[0]); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
            for ((p, v) in FILTERS) glTexParameteri(GL_TEXTURE_2D, p, v)
            glGenRenderbuffers(1, rearDepth, 0); glBindRenderbuffer(GL_RENDERBUFFER, rearDepth[0]); glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT16, w, h)
            glGenFramebuffers(1, rearFrame, 0); glBindFramebuffer(GL_FRAMEBUFFER, rearFrame[0])
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, rearTexture[0], 0); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, rearDepth[0])
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) Log.w(TAG, "oyna xotirasi")
        } else if (rearTurn++ % 2 == 1) return
        glBindFramebuffer(GL_FRAMEBUFFER, rearFrame[0]); glViewport(0, 0, w, h); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        s.env?.let { environment(r.view, it) }
        glEnable(GL_BLEND)
        val p = set!!.thing
        glUseProgram(p.id)
        p.mat("uViewProj", Mat4.mul(r.view.projection(.05f, s.far), r.view.worldToCamera.matrix())); p.v3("uEye", r.view.camera.pos); p.v3("uLightDir", light)
        p.v3("uLightColor", s.light.color); p.v3("uAmbient", s.light.ambient); p.v3("uGlowPos", s.glowPos); p.v3("uGlowColor", s.glowColor); p.f("uShadowPower", 0f); p.i("uTipCount", 0)
        p.i("uShadowMap", 0)
        if (shadowSize > 0) { glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, shadowTexture[0]); p.mat("uShadowMat", shadowMatrix(s, light)); p.f("uShadowRange", RANGE) }
        things(p, batch(r.objects), s)
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, (front.width * s.scale).toInt(), (front.height * s.scale).toInt())
    }

    private fun environment(v0: View3, e: EnvDraw) {
        val v = if (e.yaw == 0f) v0 else v0.copy(camera = Pose(v0.camera.pos, Quat.axis(Vec3(0f, 1f, 0f), -e.yaw) * v0.camera.rot))
        val p = envProgram ?: Program(Shaders.ENV_VERTEX, Shaders.ENV_FRAGMENT).also { envProgram = it }
        glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glUseProgram(p.id)
        val r = v.camera.rot; val f = v.focal
        p.v3("uEye", v.camera.pos)
        p.v3("uX", r.rotate(Vec3(v.width / 2 / f, 0f, 0f))); p.v3("uY", r.rotate(Vec3(0f, v.height / 2 / f, 0f)))
        // Bosh siljishida nur markazi ham siljiydi.
        p.v3("uZ", r.rotate(Vec3(-v.shiftX / f, v.shiftY / f, -1f)))
        p.i("uPlace", e.place); p.f("uTable", e.table); p.f("uHasTable", if (e.hasTable) 1f else 0f); p.f("uTime", e.time); p.v3("uTint", e.tint); p.f("uDetail", if (e.detail) 1f else 0f)
        glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, SCREEN)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisableVertexAttribArray(0); glEnable(GL_DEPTH_TEST)
    }

    // ---------- Ko'p nusxali chizish ----------

    private class Batch(val mesh: Mesh, val mirror: Boolean, val glyph: Boolean, val from: Int, val count: Int)
    private var pile = FloatArray(28 * 256); private var pileBuffer: FloatBuffer = floats(pile); private val pileId = IntArray(1)
    private val order = LinkedHashMap<Long, ArrayList<ObjectDraw>>()
    /** Bir xil shakllar bitta to'plamga yig'iladi: minglab narsa bir necha o'nta buyruq bilan chiziladi. */
    private fun batch(list: List<ObjectDraw>, buttons: List<ButtonDraw> = emptyList()): List<Batch> {
        order.values.forEach { it.clear() }
        for (o in list) order.getOrPut(o.mesh.toLong() * 4 + (if (o.mirror) 1 else 0) + (if (o.glyph >= 0) 2 else 0)) { ArrayList() } += o
        val n = list.size + buttons.size; if (pile.size < n * 28) { pile = FloatArray(n * 28 * 3 / 2); pileBuffer = floats(pile) }
        val out = ArrayList<Batch>(); var at = 0
        fun put(m: FloatArray, c: FloatArray, metal: Float, rough: Float, glow: Float, high: Float, glyph: Int) {
            val k = at * 28; System.arraycopy(m, 0, pile, k, 16); System.arraycopy(c, 0, pile, k + 16, 4); pile[k + 20] = metal; pile[k + 21] = rough; pile[k + 22] = glow; pile[k + 23] = high
            if (glyph >= 0) { pile[k + 24] = (glyph and 15) / 16f; pile[k + 25] = (glyph shr 4) / 16f; pile[k + 26] = 1 / 16f; pile[k + 27] = if (Glyphs.colored(glyph)) 2f else 1f } else { pile[k + 24] = 0f; pile[k + 25] = 0f; pile[k + 26] = 0f; pile[k + 27] = 0f }
            at++
        }
        val it = order.entries.iterator(); val late = ArrayList<Batch>()
        while (it.hasNext()) {
            val (key, l) = it.next(); if (l.isEmpty()) { it.remove(); continue }
            val m = meshes[(key shr 2).toInt()] ?: continue; val from = at
            for (o in l) put(o.matrix, o.color ?: m.color, if (o.color != null) o.metal else m.metal, if (o.color != null) o.rough else m.rough, o.glow, o.highlight, o.glyph)
            val b = Batch(m, key and 1L != 0L, key and 2L != 0L, from, l.size); if (b.glyph) late += b else out += b
        }
        // Shaffof belgilar oxirida.
        if (buttons.isNotEmpty()) { val from = at; for (b in buttons) put(b.matrix, b.color, 0f, .35f, 0f, b.press * .5f, -1); out += Batch(knob, false, false, from, buttons.size) }
        out += late
        if (at > 0) {
            if (pileId[0] == 0) glGenBuffers(1, pileId, 0)
            (pileBuffer as Buffer).clear(); pileBuffer.put(pile, 0, at * 28); (pileBuffer as Buffer).position(0)
            glBindBuffer(GL_ARRAY_BUFFER, pileId[0]); glBufferData(GL_ARRAY_BUFFER, at * 112, pileBuffer, GL_STREAM_DRAW)
        }
        return out
    }
    private fun drawBatch(b: Batch) {
        glBindVertexArray(b.mesh.vao); glBindBuffer(GL_ARRAY_BUFFER, pileId[0])
        for (k in 0..6) { glEnableVertexAttribArray(3 + k); glVertexAttribPointer(3 + k, 4, GL_FLOAT, false, 112, b.from * 112 + k * 16); glVertexAttribDivisor(3 + k, 1) }
        glDrawElementsInstanced(GL_TRIANGLES, b.mesh.count, GL_UNSIGNED_INT, 0, b.count)
    }
    private var glyphTexture = 0
    /** Harf, raqam va belgilar rasmi; birinchi marta kerak bo'lganda yuklanadi. */
    fun setGlyphs(b: Bitmap) = post {
        val t = IntArray(1); glGenTextures(1, t, 0); glyphTexture = t[0]; glBindTexture(GL_TEXTURE_2D, glyphTexture); GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); b.recycle()
    }
    private fun things(p: Program, list: List<Batch>, s: Scene) {
        p.i("uTex", 2); p.f("uFog", s.fog); p.v3("uFogColor", s.fogColor); glActiveTexture(GL_TEXTURE2)
        for (b in list) {
            glBindTexture(GL_TEXTURE_2D, if (b.glyph) glyphTexture else if (b.mirror) rearTexture[0] else if (b.mesh.texture != 0) b.mesh.texture else frameTexture)
            p.f("uFlat", if (b.mirror) 1f else 0f); p.f("uHasTex", if (b.mesh.texture != 0) 1f else 0f)
            if (b.glyph) glDepthMask(false)
            drawBatch(b)
            if (b.glyph) glDepthMask(true)
        }
    }

    private fun bind(m: Mesh) = glBindVertexArray(m.vao)
    private fun drawMesh(m: Mesh) { bind(m); glDrawElements(GL_TRIANGLES, m.count, GL_UNSIGNED_INT, 0) }

    private fun render(s: Scene) {
        val set = set ?: return
        val light = s.lightWorld ?: s.view.camera.rot.rotate(s.light.direction).normalized()
        val shadowMat = shadowMatrix(s, light)
        // Orqa ko'rinish o'z to'plamini yuklaydi, shuning uchun asosiysidan oldin.
        s.rear?.let { glClearColor(0f, 0f, 0f, 0f); glDepthMask(true); rearView(s, it, light) }
        val pack = batch(s.objects, s.buttons)
        if (shadowSize > 0) {
            glBindFramebuffer(GL_FRAMEBUFFER, shadowFrame[0]); glViewport(0, 0, shadowSize, shadowSize)
            glClear(GL_DEPTH_BUFFER_BIT); glDisable(GL_BLEND)
            glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.5f, 2f)
            hand?.let { m ->
                glUseProgram(shadowHand.id); shadowHand.mat("uViewProj", shadowMat)
                for (h in s.hands) { shadowHand.mat("uBones", h.bones, HandSkeleton.BONES); drawMesh(m) }
            }
            glUseProgram(shadowThing.id); shadowThing.mat("uViewProj", shadowMat)
            for (b in pack) if (!b.glyph) drawBatch(b)
            glDisable(GL_POLYGON_OFFSET_FILL)
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glViewport(0, 0, (front.width * s.scale).toInt(), (front.height * s.scale).toInt())
        }
        glClearColor(0f, 0f, 0f, 0f); glDepthMask(true); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND)
        val vp = Mat4.mul(s.view.projection(if (s.far > 100f) .05f else .02f, s.far), s.view.worldToCamera.matrix())
        val eye = s.view.camera.pos

        fun begin(p: Program) {
            glUseProgram(p.id)
            p.mat("uViewProj", vp); p.v3("uEye", eye); p.v3("uLightDir", light)
            p.v3("uLightColor", s.light.color); p.v3("uAmbient", s.light.ambient)
            p.v3("uGlowPos", s.glowPos); p.v3("uGlowColor", s.glowColor); p.f("uShadowPower", s.shadowPower)
            p.i("uTipCount", s.tips.size / 4); if (s.tips.isNotEmpty()) p.v4("uTips[0]", s.tips)
            p.i("uShadowMap", 0)
            if (shadowSize > 0) {
                glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, shadowTexture[0])
                p.mat("uShadowMat", shadowMat); p.f("uShadowRange", RANGE)
            }
        }

        // Oynalar yaqindan uzoqqa: yopilgan oynaning soyasi ustiga chiqmaydi.
        begin(set.window)
        for (w in s.windows.sortedBy { (it.pose.pos - eye).length() }) {
            set.window.mat("uModel", Mat4.trs(w.pose.pos, w.pose.rot, Vec3(w.w, w.h, 1f)))
            glUniform2f(set.window.at("uSize"), w.w, w.h); set.window.f("uCorner", CORNER); set.window.v4("uEdge", w.edge)
            drawMesh(quad)
        }
        if (s.floorY != null) {
            begin(set.floor)
            val c = s.view.camera.apply(Vec3(0f, 0f, -.55f))
            set.floor.mat("uModel", Mat4.trs(Vec3(c.x, s.floorY, c.z), Quat.axis(Vec3(1f, 0f, 0f), -Math.PI.toFloat() / 2), Vec3(1.6f, 1.6f, 1f)))
            set.floor.f("uGrid", s.grid)
            glDepthMask(false); drawMesh(quad); glDepthMask(true)
        }
        if (pack.isNotEmpty()) { begin(set.thing); things(set.thing, pack, s) }
        hand?.takeIf { s.hands.isNotEmpty() }?.let { m ->
            val b = synchronized(lock) { frameBitmap.also { frameBitmap = null } }
            glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, frameTexture)
            if (b != null && !b.isRecycled) GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0)
            val p = set.hand
            begin(p); p.i("uCam", 1); p.f("uReal", s.real); p.f("uGhost", 1f)
            // Bilak kesimidan ichki devor ko'rinmasin; chap qo'l ko'zgulangani uchun yo'nalishi teskari.
            glEnable(GL_CULL_FACE)
            for (h in s.hands) {
                glFrontFace(if (h.mirrored) GL_CW else GL_CCW)
                p.mat("uBones", h.bones, HandSkeleton.BONES); p.mat("uCamMat", h.toImage); p.v3("uSkin", h.skin.color)
                glUniform4f(p.at("uChroma"), h.skin.cb, h.skin.cr, h.skin.spreadCb * 1.6f, h.skin.spreadCr * 1.6f)
                drawMesh(m)
            }
            glFrontFace(GL_CCW); glDisable(GL_CULL_FACE)
        }
        if (s.markers.isNotEmpty()) {
            glUseProgram(marker.id); marker.mat("uViewProj", vp); glDepthMask(false)
            for (k in s.markers) {
                val r = .022f - .009f * k.press
                marker.mat("uModel", Mat4.trs(k.at + k.normal * .001f, Quat.between(Vec3(0f, 0f, 1f), k.normal), Vec3(r, r, 1f)))
                marker.f("uPress", k.press); marker.v4("uColor", if (k.touching) TOUCH else AIM)
                drawMesh(quad)
            }
            glDepthMask(true)
        }
        glBindVertexArray(0)
    }

    private fun shadowMatrix(s: Scene, light: Vec3): FloatArray {
        val c = s.view.camera.apply(Vec3(0f, 0f, -s.shadowDepth))
        val x = Vec3(0f, 1f, 0f).cross(light).normalized(Vec3(1f, 0f, 0f))
        // Katta dunyoda soya xaritasi chuqurligi ham shunga mos kattalashadi.
        val range = maxOf(RANGE, s.shadowHalf * 4)
        val eye = Pose(c + light * (range / 2), Quat.basis(x, light.cross(x), light))
        return Mat4.mul(Mat4.ortho(s.shadowHalf, 0f, range), eye.inverse().matrix())
    }

    private companion object {
        const val TAG = "M1GL"
        const val RANGE = 1.6f
        const val CORNER = .008f
        val OBJECT = intArrayOf(3, 3, 2)
        val WHITE = floatArrayOf(1f, 1f, 1f, 1f)
        val TOUCH = floatArrayOf(1f, .71f, .33f, 1f)
        val AIM = floatArrayOf(.44f, .72f, 1f, .9f)
        val FILTERS = listOf(GL_TEXTURE_MIN_FILTER to GL_LINEAR, GL_TEXTURE_MAG_FILTER to GL_LINEAR, GL_TEXTURE_WRAP_S to GL_CLAMP_TO_EDGE, GL_TEXTURE_WRAP_T to GL_CLAMP_TO_EDGE)
        val SCREEN: FloatBuffer = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
            .put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).also { (it as Buffer).position(0) }
    }
}

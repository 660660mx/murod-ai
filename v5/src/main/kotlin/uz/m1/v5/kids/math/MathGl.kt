package uz.m1.v5.kids.math

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import uz.m1.v5.kernel.kids.math.MathMesh
import uz.m1.v5.kernel.kids.math.PlayAnchor
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.konter.ArOverlay
import uz.m1.v5.konter.PoseSample
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bitta kadr: nima chiziladi (asosiy oqim to'ldiradi, GL oqimi chizadi). Uchta bufer almashadi — oqimlar bir-birini kutmaydi.
 * Koordinata — o'yin maydoni: bola boshlagan joy (0, 0, 0), oldinga −Z, pol y = 0.
 */
class MFrame {
    var ar = false
    /** Virtual/joyda turib: tayyor ko'rinish matritsasi. AR: ko'z va yo'nalish GL oqimida eng yangi ARCore holatidan. */
    val view = FloatArray(16)
    var anchor: PlayAnchor? = null
    var pose: PoseSample? = null
    var skyTop = 0xFF6FB7FF.toInt(); var skyHorizon = 0xFFDDEFFF.toInt(); var floorColor = 0xFFB9E6A0.toInt(); var floorPattern = 0
    var time = 0f

    var n = 0; private set
    var keys = arrayOfNulls<String>(256); private set
    var model = FloatArray(256 * 16); private set
    var color = FloatArray(256 * 4); private set
    var glow = FloatArray(256); private set

    var ln = 0; private set
    var lkeys = arrayOfNulls<String>(48); private set
    var lmodel = FloatArray(48 * 16); private set
    var lalpha = FloatArray(48); private set

    /** Pol dog'lari: x, y, z, radius, r, g, b, a (a < 0 — halqa). */
    var blobs = FloatArray(64 * 8); private set
    var bn = 0; private set
    /** Uchqunlar (billboard, yorug'): x, y, z, o'lcham, r, g, b, a. */
    var sparks = FloatArray(64 * 8); private set
    var sn = 0; private set

    fun clear() { n = 0; ln = 0; bn = 0; sn = 0; anchor = null; pose = null }

    fun add(key: String, m: FloatArray, argb: Int, alpha: Float = 1f, glowAmt: Float = 0f) {
        if (n == keys.size) { keys = keys.copyOf(n * 2); model = model.copyOf(n * 32); color = color.copyOf(n * 8); glow = glow.copyOf(n * 2) }
        keys[n] = key; System.arraycopy(m, 0, model, n * 16, 16)
        color[n * 4] = ((argb shr 16) and 255) / 255f; color[n * 4 + 1] = ((argb shr 8) and 255) / 255f; color[n * 4 + 2] = (argb and 255) / 255f; color[n * 4 + 3] = alpha
        glow[n] = glowAmt
        n++
    }

    fun label(key: String, m: FloatArray, alpha: Float) {
        if (ln == lkeys.size) { lkeys = lkeys.copyOf(ln * 2); lmodel = lmodel.copyOf(ln * 32); lalpha = lalpha.copyOf(ln * 2) }
        lkeys[ln] = key; System.arraycopy(m, 0, lmodel, ln * 16, 16); lalpha[ln] = alpha; ln++
    }

    fun blob(x: Float, y: Float, z: Float, r: Float, argb: Int, a: Float) {
        if ((bn + 1) * 8 > blobs.size) blobs = blobs.copyOf(blobs.size * 2)
        val o = bn * 8
        blobs[o] = x; blobs[o + 1] = y; blobs[o + 2] = z; blobs[o + 3] = r
        blobs[o + 4] = ((argb shr 16) and 255) / 255f; blobs[o + 5] = ((argb shr 8) and 255) / 255f; blobs[o + 6] = (argb and 255) / 255f; blobs[o + 7] = a
        bn++
    }

    fun spark(x: Float, y: Float, z: Float, size: Float, argb: Int, a: Float) {
        if ((sn + 1) * 8 > sparks.size) sparks = sparks.copyOf(sparks.size * 2)
        val o = sn * 8
        sparks[o] = x; sparks[o + 1] = y; sparks[o + 2] = z; sparks[o + 3] = size
        sparks[o + 4] = ((argb shr 16) and 255) / 255f; sparks[o + 5] = ((argb shr 8) and 255) / 255f; sparks[o + 6] = (argb and 255) / 255f; sparks[o + 7] = a
        sn++
    }
}

/** Uch buferli almashish: asosiy oqim yozadi, GL oqimi eng so'nggi tayyorini o'qiydi. */
class FrameSwap {
    private val bufs = arrayOf(MFrame(), MFrame(), MFrame())
    private var ready = -1; private var reading = -1; private var writing = -1

    @Synchronized fun begin(): MFrame {
        for (i in 0..2) if (i != ready && i != reading) { writing = i; return bufs[i].also { it.clear() } }
        writing = 0; return bufs[0].also { it.clear() }
    }

    @Synchronized fun publish() { ready = writing; writing = -1 }

    @Synchronized fun acquire(): MFrame? {
        if (ready >= 0) { reading = ready; ready = -1 }
        return if (reading >= 0) bufs[reading] else null
    }
}

/**
 * VIRTUAL MATH WORLD 3D renderi (OpenGL ES 3.0). AR'da kamera tasviri ustida, virtualda — osmon, pol va olam bezaklari bilan.
 * Yorug'lik: yarim shar + quyosh + yaltiroqlik, materiallar (plastik, yog'och, metall, shisha, yorug' raqam, qog'oz).
 * Yumshoq soyalar — narsalar ostidagi xira dog'lar (telefon uchun arzon, ko'zga tabiiy).
 */
class MathGl : ArOverlay {
    val frames = FrameSwap()
    @Volatile override var envLight = 1f
    /** Yozuv tasvirlari: asosiy oqim tayyorlaydi, GL oqimi yuklaydi. */
    val labelBitmaps = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    private var lit = 0; private var fx = 0; private var tex = 0
    private val meshes = HashMap<String, IntArray>() // vbo, count
    private val textures = HashMap<String, Int>()
    private var quadVbo = 0; private var dynVbo = 0
    private val u = HashMap<String, Int>()
    private val view = FloatArray(16); private val vp = FloatArray(16); private val inv = FloatArray(16)
    private var w = 1; private var h = 1
    private var dyn: FloatBuffer = ByteBuffer.allocateDirect(4 * 9 * 6 * 160).order(ByteOrder.nativeOrder()).asFloatBuffer()

    /** Oxirgi kadrdagi ko'rinish va proyeksiya (ekrandan bosishni nurga aylantirish uchun; asosiy oqim o'qiydi). */
    @Volatile var lastView: FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }; private set
    @Volatile var lastProj: FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }; private set

    override fun onSurfaceCreated() {
        lit = link(LIT_VS, LIT_FS); fx = link(FX_VS, FX_FS); tex = link(TEX_VS, TEX_FS); u.clear()
        meshes.clear(); textures.clear()
        val ids = IntArray(2); GLES30.glGenBuffers(2, ids, 0); quadVbo = ids[0]; dynVbo = ids[1]
        // x, y, z, u, v (v yuqoriga): pastki chap, pastki o'ng, yuqori o'ng; pastki chap, yuqori o'ng, yuqori chap.
        val q = floatArrayOf(-0.5f, 0f, 0f, 0f, 0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0f, 1f, 1f, -0.5f, 0f, 0f, 0f, 0f, 0.5f, 1f, 0f, 1f, 1f, -0.5f, 1f, 0f, 0f, 1f)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, q.size * 4, fb(q), GLES30.GL_STATIC_DRAW)
    }

    override fun onSurfaceChanged(width: Int, height: Int) { w = width; h = height }

    private fun fb(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(maxOf(4, a.size * 4)).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).also { it.position(0) }

    private fun mesh(key: String): IntArray = meshes.getOrPut(key) {
        val a = MathMesh.get(key)
        val id = IntArray(1); GLES30.glGenBuffers(1, id, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, fb(a), GLES30.GL_STATIC_DRAW)
        // Juda ko'p turli yozuv to'planib qolmasin.
        if (meshes.size > 400) meshes.entries.removeIf { (k, v) -> if (k.startsWith("TEXT:") || k.startsWith("GRID:")) { GLES30.glDeleteBuffers(1, intArrayOf(v[0]), 0); true } else false }
        intArrayOf(id[0], a.size / 10)
    }

    private fun texture(key: String): Int {
        textures[key]?.let { return it }
        val bmp = labelBitmaps[key] ?: return 0
        val id = IntArray(1); GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        if (textures.size > 120) { for ((_, t) in textures) GLES30.glDeleteTextures(1, intArrayOf(t), 0); textures.clear() }
        textures[key] = id[0]
        return id[0]
    }

    override fun draw(axes: Axes?, proj: FloatArray) {
        val f = frames.acquire() ?: return
        if (f.ar) {
            val a = f.anchor; val ps = f.pose
            if (axes == null || a == null || ps == null) { cleanup(); return }
            arView(axes, a, ps)
        } else System.arraycopy(f.view, 0, view, 0, 16)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.invertM(inv, 0, view, 0)
        lastView = view.copyOf(); lastProj = proj.copyOf()
        val camX = inv[12]; val camY = inv[13]; val camZ = inv[14]
        GLES30.glViewport(0, 0, w, h)
        if (!f.ar) {
            GLES30.glClearColor(((f.skyHorizon shr 16) and 255) / 255f, ((f.skyHorizon shr 8) and 255) / 255f, (f.skyHorizon and 255) / 255f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        } else GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glUseProgram(lit)
        GLES30.glUniformMatrix4fv(loc(lit, "uVP"), 1, false, vp, 0)
        GLES30.glUniform3f(loc(lit, "uLight"), 0.35f, 0.85f, 0.4f)
        val el = if (f.ar) envLight else 1f
        GLES30.glUniform1f(loc(lit, "uAmb"), (0.6f * el).coerceIn(0.3f, 1f))
        GLES30.glUniform1f(loc(lit, "uSun"), (0.7f * el).coerceIn(0.3f, 1f))
        GLES30.glUniform3f(loc(lit, "uCam"), camX, camY, camZ)
        GLES30.glUniform1f(loc(lit, "uTime"), f.time)
        GLES30.glUniform3f(loc(lit, "uSkyTop"), ((f.skyTop shr 16) and 255) / 255f, ((f.skyTop shr 8) and 255) / 255f, (f.skyTop and 255) / 255f)
        GLES30.glUniform3f(loc(lit, "uSkyHor"), ((f.skyHorizon shr 16) and 255) / 255f, ((f.skyHorizon shr 8) and 255) / 255f, (f.skyHorizon and 255) / 255f)
        GLES30.glUniform1i(loc(lit, "uPattern"), f.floorPattern)
        // Shaffof bo'lmaganlar avval, keyin shaffoflar (chuqurlik yozmasdan).
        for (pass in 0..1) {
            if (pass == 1) GLES30.glDepthMask(false)
            for (i in 0 until f.n) {
                val a = f.color[i * 4 + 3]
                if ((pass == 0) != (a >= 0.999f)) continue
                val key = f.keys[i] ?: continue
                val cull = key != "SKY" && !key.startsWith("TILE_") && key != "FLOOR"
                if (cull) GLES30.glEnable(GLES30.GL_CULL_FACE) else GLES30.glDisable(GLES30.GL_CULL_FACE)
                val m = mesh(key)
                GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, f.model, i * 16)
                GLES30.glUniform4f(loc(lit, "uColor"), f.color[i * 4], f.color[i * 4 + 1], f.color[i * 4 + 2], a)
                GLES30.glUniform1f(loc(lit, "uGlow"), f.glow[i])
                bindLit(m[0]); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, m[1])
            }
        }
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        // Yozuvli taxtachalar.
        if (f.ln > 0) {
            GLES30.glUseProgram(tex)
            GLES30.glUniformMatrix4fv(loc(tex, "uVP"), 1, false, vp, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glUniform1i(loc(tex, "uTex"), 0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
            GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0)
            GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12)
            for (k in 2..3) GLES30.glDisableVertexAttribArray(k)
            for (i in 0 until f.ln) {
                val t = texture(f.lkeys[i] ?: continue)
                if (t == 0) continue
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t)
                GLES30.glUniformMatrix4fv(loc(tex, "uModel"), 1, false, f.lmodel, i * 16)
                GLES30.glUniform1f(loc(tex, "uAlpha"), f.lalpha[i])
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
            }
        }

        // Soyalar, halqalar, uchqunlar.
        GLES30.glUseProgram(fx)
        GLES30.glUniformMatrix4fv(loc(fx, "uVP"), 1, false, vp, 0)
        dyn.clear()
        for (i in 0 until f.bn) {
            val o = i * 8; val b = f.blobs
            quadFlat(b[o], b[o + 1], b[o + 2], b[o + 3], b[o + 4], b[o + 5], b[o + 6], b[o + 7])
        }
        flush()
        for (i in 0 until f.sn) { val o = i * 8; val s = f.sparks; billboard(s[o], s[o + 1], s[o + 2], s[o + 3], s[o + 4], s[o + 5], s[o + 6], s[o + 7]) }
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ZERO, GLES30.GL_ONE)
        flush()
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(true)
        cleanup()
    }

    /** ARCore foni mijoz massivlari bilan chiziladi — holatni tozalab qo'yamiz. */
    private fun cleanup() {
        GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        for (i in 0..3) GLES30.glDisableVertexAttribArray(i)
    }

    private fun arView(ax: Axes, a: PlayAnchor, ps: PoseSample) {
        val c = cos(a.theta); val s = sin(a.theta)
        fun rx(x: Float, z: Float) = c * x + s * z
        fun rz(x: Float, z: Float) = -s * x + c * z
        val xr = floatArrayOf(rx(ax.right.x, ax.right.z), ax.right.y, rz(ax.right.x, ax.right.z))
        val yr = floatArrayOf(rx(ax.up.x, ax.up.z), ax.up.y, rz(ax.up.x, ax.up.z))
        val zr = floatArrayOf(rx(ax.back.x, ax.back.z), ax.back.y, rz(ax.back.x, ax.back.z))
        val ex = a.x(ps.real.x, ps.real.z); val ey = a.y(ps.real.y); val ez = a.z(ps.real.x, ps.real.z)
        view[0] = xr[0]; view[4] = xr[1]; view[8] = xr[2]
        view[1] = yr[0]; view[5] = yr[1]; view[9] = yr[2]
        view[2] = zr[0]; view[6] = zr[1]; view[10] = zr[2]
        view[3] = 0f; view[7] = 0f; view[11] = 0f
        view[12] = -(xr[0] * ex + xr[1] * ey + xr[2] * ez)
        view[13] = -(yr[0] * ex + yr[1] * ey + yr[2] * ez)
        view[14] = -(zr[0] * ex + zr[1] * ey + zr[2] * ez)
        view[15] = 1f
    }

    private fun bindLit(vbo: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 40, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 40, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, 40, 24)
        GLES30.glEnableVertexAttribArray(3); GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, 40, 28)
    }

    private fun ensure(n: Int) {
        if (dyn.remaining() >= n) return
        val bigger = ByteBuffer.allocateDirect((dyn.capacity() * 2 + n) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        dyn.flip(); bigger.put(dyn); dyn = bigger
    }

    private fun vtx(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float, uu: Float, vv: Float) {
        dyn.put(x); dyn.put(y); dyn.put(z); dyn.put(r); dyn.put(g); dyn.put(b); dyn.put(a); dyn.put(uu); dyn.put(vv)
    }

    private fun quadFlat(cx: Float, y: Float, cz: Float, r: Float, cr: Float, cg: Float, cb: Float, a: Float) {
        ensure(54)
        vtx(cx - r, y, cz - r, cr, cg, cb, a, 0f, 0f); vtx(cx + r, y, cz - r, cr, cg, cb, a, 1f, 0f); vtx(cx + r, y, cz + r, cr, cg, cb, a, 1f, 1f)
        vtx(cx - r, y, cz - r, cr, cg, cb, a, 0f, 0f); vtx(cx + r, y, cz + r, cr, cg, cb, a, 1f, 1f); vtx(cx - r, y, cz + r, cr, cg, cb, a, 0f, 1f)
    }

    private fun billboard(x: Float, y: Float, z: Float, size: Float, r: Float, g: Float, b: Float, a: Float) {
        ensure(54)
        val rx = view[0] * size; val ry = view[4] * size; val rz = view[8] * size
        val ux = view[1] * size; val uy = view[5] * size; val uz = view[9] * size
        vtx(x - rx - ux, y - ry - uy, z - rz - uz, r, g, b, a, 0f, 0f); vtx(x + rx - ux, y + ry - uy, z + rz - uz, r, g, b, a, 1f, 0f)
        vtx(x + rx + ux, y + ry + uy, z + rz + uz, r, g, b, a, 1f, 1f)
        vtx(x - rx - ux, y - ry - uy, z - rz - uz, r, g, b, a, 0f, 0f); vtx(x + rx + ux, y + ry + uy, z + rz + uz, r, g, b, a, 1f, 1f)
        vtx(x - rx + ux, y - ry + uy, z - rz + uz, r, g, b, a, 0f, 1f)
    }

    private fun flush() {
        val n = dyn.position() / 9
        if (n == 0) return
        dyn.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 36, dyn, GLES30.GL_STREAM_DRAW)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 36, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 36, 28)
        GLES30.glDisableVertexAttribArray(3)
        GLES30.glDepthMask(false)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, n)
        dyn.clear()
    }

    private fun loc(p: Int, name: String): Int = u.getOrPut("$p:$name") { GLES30.glGetUniformLocation(p, name) }

    private fun link(vs: String, fs: String): Int {
        fun sh(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src); GLES30.glCompileShader(it)
            val ok = IntArray(1); GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) android.util.Log.e("MathGl", GLES30.glGetShaderInfoLog(it))
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, sh(GLES30.GL_VERTEX_SHADER, vs)); GLES30.glAttachShader(p, sh(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glBindAttribLocation(p, 0, "aPos"); GLES30.glBindAttribLocation(p, 1, "aNrm"); GLES30.glBindAttribLocation(p, 2, "aMat"); GLES30.glBindAttribLocation(p, 3, "aCol")
        GLES30.glLinkProgram(p)
        return p
    }

    companion object {
        val LIT_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNrm; layout(location=2) in float aMat; layout(location=3) in vec3 aCol;
uniform mat4 uVP; uniform mat4 uModel; uniform vec4 uColor;
out vec3 vW; out vec3 vN; out float vMat; out vec3 vCol; out vec3 vL;
void main(){
  vec4 w = uModel * vec4(aPos, 1.0);
  vW = w.xyz; vN = mat3(uModel) * aNrm; vMat = aMat; vL = aPos;
  vCol = aCol.r < 0.0 ? uColor.rgb : aCol;
  gl_Position = uVP * w;
}"""

        val LIT_FS = """#version 300 es
precision highp float;
in vec3 vW; in vec3 vN; in float vMat; in vec3 vCol; in vec3 vL;
uniform vec3 uLight; uniform float uAmb; uniform float uSun; uniform vec3 uCam; uniform vec4 uColor; uniform float uGlow; uniform float uTime;
uniform vec3 uSkyTop; uniform vec3 uSkyHor; uniform int uPattern;
out vec4 o;
float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }
void main(){
  int m = int(vMat + 0.5);
  vec3 base = vCol;
  float alpha = uColor.a;
  if (m == 8) {                                   // osmon: yorug'liksiz gradient + yumshoq bulut naqshi
    float k = clamp(normalize(vL).y * 1.4, 0.0, 1.0);
    vec3 sky = mix(uSkyHor, uSkyTop, k);
    sky += vec3(0.08) * smoothstep(0.55, 0.8, noise(normalize(vL).xz * 4.0 + uTime * 0.01)) * (1.0 - k);
    o = vec4(sky, 1.0); return;
  }
  vec3 n = normalize(vN);
  float shin = 32.0; float ks = 0.25;
  if (m == 1) { ks = 0.05; shin = 8.0; }
  else if (m == 2) { base *= 0.82 + 0.25 * noise(vec2(vW.y * 40.0 + vW.x * 3.0, vW.z * 4.0)); ks = 0.12; shin = 14.0; }
  else if (m == 3) { ks = 0.75; shin = 70.0; base *= 0.85; }
  else if (m == 4) { ks = 0.8; shin = 90.0; alpha *= 0.62; }
  else if (m == 5) { ks = 0.5; shin = 50.0; base *= 1.12; }
  else if (m == 6) { ks = 0.03; shin = 6.0; }
  else if (m == 7) {                              // pol: olamga qarab naqsh, uzoqda tumanga singadi
    vec2 p = vW.xz;
    float t;
    if (uPattern == 1) { vec2 g = abs(fract(p * 2.0) - 0.5); t = smoothstep(0.47, 0.5, max(g.x, g.y)); base = mix(base, base * 0.75, t); }
    else if (uPattern == 2) { float c = mod(floor(p.x * 1.5) + floor(p.y * 1.5), 2.0); base = mix(base, base * 0.86, c); }
    else if (uPattern == 3) { base *= 0.85 + 0.3 * noise(p * 3.0); base = mix(base, base * 0.7, smoothstep(0.45, 0.5, abs(fract(p.x * 0.8) - 0.5)) * 0.4); }
    else if (uPattern == 4) { vec2 g = abs(fract(p * vec2(1.0, 2.0)) - 0.5); t = smoothstep(0.46, 0.5, max(g.x, g.y)); base = mix(base, vec3(0.75, 0.7, 0.62), t * 0.6); }
    else { base *= 0.9 + 0.18 * noise(p * 6.0); }
    float d = length(p - uCam.xz);
    ks = 0.06; shin = 10.0;
    vec3 L0 = normalize(uLight);
    vec3 col0 = base * (uAmb * 0.95 + max(dot(n, L0), 0.0) * uSun * 0.6);
    col0 = mix(col0, uSkyHor, smoothstep(9.0, 22.0, d));
    o = vec4(col0, alpha); return;
  }
  else if (m == 9) {                              // javob joyi: yorug' halqa naqshi
    float r = length(vL.xz) * 2.0;
    float ring = smoothstep(0.78, 0.86, r) * smoothstep(1.0, 0.92, r);
    base = mix(base * 0.55, base * 1.25 + 0.15, ring);
    ks = 0.3; shin = 30.0;
  }
  vec3 L = normalize(uLight);
  float diff = max(dot(n, L), 0.0);
  float hemi = 0.5 + 0.5 * n.y;
  vec3 V = normalize(uCam - vW); vec3 H = normalize(L + V);
  float spec = pow(max(dot(n, H), 0.0), shin) * ks;
  float rim = pow(1.0 - max(dot(n, V), 0.0), 3.0) * 0.18;
  vec3 col = base * (uAmb * (0.55 + 0.45 * hemi) + diff * uSun) + spec + rim * base;
  col += base * uGlow * (0.6 + 0.4 * sin(uTime * 5.0));
  o = vec4(col, alpha);
}"""

        val FX_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec4 aCol; layout(location=2) in vec2 aUv;
uniform mat4 uVP;
out vec4 vCol; out vec2 vUv;
void main(){ vCol = aCol; vUv = aUv; gl_Position = uVP * vec4(aPos, 1.0); }"""

        val FX_FS = """#version 300 es
precision highp float;
in vec4 vCol; in vec2 vUv;
out vec4 o;
void main(){
  vec2 q = vUv * 2.0 - 1.0;
  float r2 = dot(q, q);
  float blob = smoothstep(1.0, 0.0, r2);
  float ring = smoothstep(0.55, 0.72, r2) * smoothstep(1.0, 0.85, r2) + 0.12 * step(r2, 0.6);
  float a = (vCol.a < 0.0 ? ring : blob) * abs(vCol.a);
  if (a < 0.01) discard;
  o = vec4(vCol.rgb, a);
}"""

        val TEX_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec2 aUv;
uniform mat4 uVP; uniform mat4 uModel;
out vec2 vUv;
void main(){ vUv = aUv; gl_Position = uVP * uModel * vec4(aPos, 1.0); }"""

        val TEX_FS = """#version 300 es
precision mediump float;
in vec2 vUv; uniform sampler2D uTex; uniform float uAlpha;
out vec4 o;
void main(){ vec4 c = texture(uTex, vec2(vUv.x, 1.0 - vUv.y)); if (c.a < 0.02) discard; o = vec4(c.rgb, c.a * uAlpha); }"""
    }
}

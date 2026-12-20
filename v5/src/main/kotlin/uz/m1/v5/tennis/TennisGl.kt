package uz.m1.v5.tennis

import android.opengl.GLES30
import android.opengl.Matrix
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.kernel.konter.MeshKit
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.tennis.PhoneRacket
import uz.m1.v5.kernel.tennis.Table
import uz.m1.v5.kernel.tennis.TableAnchor
import uz.m1.v5.kernel.tennis.TennisMesh
import uz.m1.v5.konter.ArOverlay
import uz.m1.v5.konter.PoseSample
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/** Bitta kadr uchun tennis sahnasi (asosiy oqim to'ldiradi, GL oqimi chizadi). O'yin koordinatasi: stol markazi (0, 0, 0) polda. */
class TScene {
    /** Virtual arena: tayyor ko'rinish matritsasi. AR: [theta] va ko'z (eyeX..) — kamera o'qlari GL oqimida qo'shiladi. */
    var fixedView: FloatArray? = null
    var theta = 0f; var eyeX = 0f; var eyeY = 1.5f; var eyeZ = 2f
    var ar = false
    /** To'p (x, y, z) va izi (oxirgi joylar, eskisi avval). */
    var ballX = 0f; var ballY = -10f; var ballZ = 0f
    var trail = FloatArray(0)
    /** Raketkalar: markaz va normal (o'zimniki null bo'lishi mumkin — AR'da kamera oldida chiziladi). */
    var myPaddle: FloatArray? = null
    var oppPaddle: FloatArray? = null
    /** Odamlar (Rig): 16 float matritsa, rang, shakl (1 — shar). */
    var parts = FloatArray(0); var partColors = FloatArray(0); var partShapes = IntArray(0); var partCount = 0
    /** Zarba chaqnashi: joy va yoshi 0..1 (≥1 — yo'q). */
    var flashX = 0f; var flashY = 0f; var flashZ = 0f; var flashAge = 1f
    /** AR: ko'z va telefon-raketka GL oqimida eng yangi ARCore joyidan olinadi (asosiy oqim kechikishisiz). */
    var pose: PoseSample? = null
    var anchor: TableAnchor? = null
    var phoneRacket = false
    /** Stol ustidagi doiralar: (x, y, z, radius, r, g, b, a) — a < 0 halqa, a > 0 to'la dog'. Nishon, to'p tushadigan joy. */
    var rings = FloatArray(0)
    /** Stol hali joylanmagan (AR): stol xiraroq chiziladi. */
    var ghost = false
}

/**
 * Stol tennisi 3D renderi (OpenGL ES 3.0): haqiqiy o'lchamdagi stol (ko'k qoplama, oq chiziqlar), to'r va ustunlar,
 * sport zali (pol, to'siqlar) yoki AR'da haqiqiy xona, to'p (soya va iz bilan), raketkalar (qizil/qora rezina, yog'och dasta),
 * raqibning skeletli tanasi. Yorug'lik: yarim shar + quyosh + yaltiroq.
 */
class TennisGl : ArOverlay {
    @Volatile var scene = TScene()
    @Volatile override var envLight = 1f

    private var lit = 0; private var fx = 0
    private var staticVbo = 0; private var staticN = 0; private var staticAr = -1
    private var cubeVbo = 0; private var cubeN = 0
    private var sphereVbo = 0; private var sphereN = 0
    private var dynVbo = 0
    private val u = HashMap<String, Int>()
    private val view = FloatArray(16); private val vp = FloatArray(16); private val invView = FloatArray(16)
    private val model = FloatArray(16)
    private var w = 1; private var h = 1
    private var dyn: FloatBuffer = ByteBuffer.allocateDirect(4 * 9 * 6 * 128).order(ByteOrder.nativeOrder()).asFloatBuffer()

    override fun onSurfaceCreated() {
        lit = link(LIT_VS, LIT_FS); fx = link(FX_VS, FX_FS); u.clear()
        cubeVbo = upload(withAttr(MeshKit.cube(), 0f, 1f, 1f, 1f)); cubeN = MeshKit.cube().size / 6
        val sph = MeshKit.sphere(14)
        sphereVbo = upload(withAttr(sph, 0f, 1f, 1f, 1f)); sphereN = sph.size / 6
        val ids = IntArray(2); GLES30.glGenBuffers(2, ids, 0); staticVbo = ids[0]; dynVbo = ids[1]
        staticAr = -1
    }

    override fun onSurfaceChanged(width: Int, height: Int) { w = width; h = height }

    /** Pozitsiya+normal (6) → +material+rang (10). */
    private fun withAttr(src: FloatArray, mat: Float, r: Float, g: Float, b: Float): FloatArray {
        val n = src.size / 6
        val out = FloatArray(n * 10)
        for (i in 0 until n) { System.arraycopy(src, i * 6, out, i * 10, 6); out[i * 10 + 6] = mat; out[i * 10 + 7] = r; out[i * 10 + 8] = g; out[i * 10 + 9] = b }
        return out
    }

    private fun upload(a: FloatArray, id: Int = 0): Int {
        val vbo = if (id != 0) id else IntArray(1).also { GLES30.glGenBuffers(1, it, 0) }[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val b = ByteBuffer.allocateDirect(maxOf(4, a.size * 4)).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, b, GLES30.GL_STATIC_DRAW)
        return vbo
    }

    // ---------- O'zgarmas geometriya: stol, to'r, zal ----------

    private fun buildStatic(ar: Boolean) {
        staticAr = if (ar) 1 else 0
        val a = TennisMesh.static(ar)
        staticN = a.size / TennisMesh.STRIDE
        upload(a, staticVbo)
    }

    // ---------- Chizish ----------

    override fun draw(axes: Axes?, proj: FloatArray) {
        val s = scene
        val fv = s.fixedView
        var myRacket = s.myPaddle
        when {
            fv != null -> System.arraycopy(fv, 0, view, 0, 16)
            axes != null -> {
                val a = s.anchor; val ps = s.pose
                if (a != null && ps != null) {
                    val e = a.toGame(ps.real)
                    s.theta = a.theta; s.eyeX = e.x; s.eyeY = e.y; s.eyeZ = e.z
                    if (s.phoneRacket) {
                        val f = a.dirToGame(axes.forward); val up = a.dirToGame(axes.up)
                        val c = PhoneRacket.center(e, f, up)
                        myRacket = floatArrayOf(c.x, c.y, c.z, f.x, f.y, f.z)
                    }
                }
                viewFrom(axes, s)
            }
            else -> return
        }
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.invertM(invView, 0, view, 0)
        val camX = invView[12]; val camY = invView[13]; val camZ = invView[14]
        GLES30.glViewport(0, 0, w, h)
        if (!s.ar) { GLES30.glClearColor(0.05f, 0.06f, 0.09f, 1f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT) }
        else GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glUseProgram(lit)
        GLES30.glUniformMatrix4fv(loc(lit, "uVP"), 1, false, vp, 0)
        GLES30.glUniform3f(loc(lit, "uLight"), 0.3f, 0.9f, 0.35f)
        GLES30.glUniform1f(loc(lit, "uAmb"), (0.55f * envLight).coerceIn(0.25f, 0.95f))
        GLES30.glUniform1f(loc(lit, "uSun"), (0.75f * envLight).coerceIn(0.3f, 1f))
        GLES30.glUniform3f(loc(lit, "uCam"), camX, camY, camZ)
        if (staticAr != (if (s.ar) 1 else 0)) buildStatic(s.ar)
        // O'zgarmas: rang uchlikda.
        Matrix.setIdentityM(model, 0)
        setModel(model); GLES30.glUniform1i(loc(lit, "uUseColor"), 0)
        GLES30.glUniform1f(loc(lit, "uAlpha"), if (s.ghost) 0.55f else 1f)
        if (s.ghost) GLES30.glDepthMask(false)
        bind(staticVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, staticN)
        GLES30.glDepthMask(true)
        GLES30.glUniform1f(loc(lit, "uAlpha"), 1f)
        // Odamlar
        GLES30.glUniform1i(loc(lit, "uUseColor"), 1); GLES30.glUniform1f(loc(lit, "uMat"), 0f)
        for (i in 0 until s.partCount) {
            GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, s.parts, i * 16)
            GLES30.glUniform3f(loc(lit, "uColor"), s.partColors[i * 3], s.partColors[i * 3 + 1], s.partColors[i * 3 + 2])
            if (s.partShapes[i] == 1) { bind(sphereVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereN) }
            else { bind(cubeVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cubeN) }
        }
        // Raketkalar
        s.oppPaddle?.let { racket(it, 0.75f, 0.08f, 0.08f) }
        // O'zimniki: menga qaragan (orqa) tomoni qizil — stol ustida yaxshi ko'rinadi.
        if (!s.phoneRacket) myRacket?.let { racket(it, 0.06f, 0.06f, 0.07f, RED_RUBBER) }
        // To'p
        if (s.ballY > -1f) {
            Matrix.setIdentityM(model, 0); Matrix.translateM(model, 0, s.ballX, s.ballY, s.ballZ); Matrix.scaleM(model, 0, 0.04f, 0.04f, 0.04f)
            setModel(model); GLES30.glUniform3f(loc(lit, "uColor"), 1f, 0.97f, 0.92f); GLES30.glUniform1f(loc(lit, "uMat"), 6f)
            bind(sphereVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereN)
        }

        // Telefon-raketka: yarim shaffof — orqasidagi to'p ko'rinib tursin.
        if (s.phoneRacket) myRacket?.let {
            GLES30.glDepthMask(false)
            GLES30.glUniform1f(loc(lit, "uAlpha"), 0.5f)
            racket(it, 0.06f, 0.06f, 0.07f, RED_RUBBER)
            GLES30.glUniform1f(loc(lit, "uAlpha"), 1f)
            GLES30.glDepthMask(true)
        }

        // ---- Shaffof: soyalar, iz, chaqnash ----
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(fx)
        GLES30.glUniformMatrix4fv(loc(fx, "uVP"), 1, false, vp, 0)
        dyn.clear()
        if (s.ballY > -1f) {
            // Soya stolda yoki polda; balandroq — kattaroq va xiraroq (balandlikni sezish uchun eng muhim belgi).
            val onTable = Table.onTable(s.ballX, s.ballZ)
            val base = if (onTable) Table.H + 0.002f else 0.004f
            val hgt = (s.ballY - base).coerceAtLeast(0f)
            val r = 0.025f + hgt * 0.05f
            shadow(s.ballX, base, s.ballZ, r, (0.55f - hgt * 0.35f).coerceIn(0.12f, 0.55f))
        }
        val rg = s.rings
        for (i in 0 until rg.size / 8) {
            val o = i * 8; val r = rg[o + 3]
            ensure(54)
            val x = rg[o]; val y = rg[o + 1]; val z = rg[o + 2]
            vtx(x - r, y, z - r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 0f, 0f); vtx(x + r, y, z - r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 1f, 0f); vtx(x + r, y, z + r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 1f, 1f)
            vtx(x - r, y, z - r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 0f, 0f); vtx(x + r, y, z + r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 1f, 1f); vtx(x - r, y, z + r, rg[o + 4], rg[o + 5], rg[o + 6], rg[o + 7], 0f, 1f)
        }
        // Raketkalar soyasi: stol ustida bo'lsa stolda, aks holda polda — balandlikni sezish uchun.
        for (rp in listOf(s.oppPaddle, if (s.phoneRacket) null else myRacket)) rp?.let {
            val on = Table.onTable(it[0], it[2])
            val base = if (on) Table.H + 0.002f else 0.004f
            val hgt = (it[1] - base).coerceAtLeast(0f)
            shadow(it[0], base, it[2], 0.07f + hgt * 0.06f, (0.4f - hgt * 0.25f).coerceIn(0.08f, 0.4f))
        }
        // Odamlar soyasi (virtual zalda).
        if (!s.ar) for (i in 0 until s.partCount) if (s.partShapes[i] == 1) {
            val o = i * 16; shadow(s.parts[o + 12], 0.004f, s.parts[o + 14], 0.32f, 0.35f)
        }
        flush()
        // Iz: eskisi xiraroq va kichikroq.
        val tr = s.trail
        val nT = tr.size / 3
        for (i in 0 until nT) {
            val k = (i + 1f) / (nT + 1f)
            billboard(tr[i * 3], tr[i * 3 + 1], tr[i * 3 + 2], 0.016f * (0.4f + 0.6f * k), 1f, 0.9f, 0.7f, 0.35f * k)
        }
        if (s.ballY > -1f) billboard(s.ballX, s.ballY, s.ballZ, 0.045f, 1f, 0.95f, 0.8f, 0.25f)
        if (s.flashAge < 1f) billboard(s.flashX, s.flashY, s.flashZ, 0.06f + 0.1f * s.flashAge, 1f, 0.85f, 0.5f, 0.8f * (1f - s.flashAge))
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ZERO, GLES30.GL_ONE)
        flush()
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(true)
        // Holatni tozalash (ARCore foni mijoz massivlari bilan chiziladi).
        GLES30.glDisable(GLES30.GL_BLEND); GLES30.glDisable(GLES30.GL_DEPTH_TEST); GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        for (i in 0..3) GLES30.glDisableVertexAttribArray(i)
    }

    /** Raketka: [p] = (x, y, z, nx, ny, nz). Old tomoni rangli rezina, orqasi qora, dastasi yog'och. */
    private fun racket(p: FloatArray, r: Float, g: Float, b: Float, back: FloatArray = BLACK) {
        for (pt in TennisMesh.racket(p, r, g, b, back[0], back[1], back[2])) {
            setModel(pt.model); GLES30.glUniform3f(loc(lit, "uColor"), pt.r, pt.g, pt.b); GLES30.glUniform1f(loc(lit, "uMat"), pt.mat)
            if (pt.sphere) { bind(sphereVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereN) } else { bind(cubeVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cubeN) }
        }
    }

    private fun viewFrom(a: Axes, s: TScene) {
        val c = cos(s.theta); val sn = sin(s.theta)
        fun rx(x: Float, z: Float) = c * x + sn * z
        fun rz(x: Float, z: Float) = -sn * x + c * z
        val xr = floatArrayOf(rx(a.right.x, a.right.z), a.right.y, rz(a.right.x, a.right.z))
        val yr = floatArrayOf(rx(a.up.x, a.up.z), a.up.y, rz(a.up.x, a.up.z))
        val zr = floatArrayOf(rx(a.back.x, a.back.z), a.back.y, rz(a.back.x, a.back.z))
        view[0] = xr[0]; view[4] = xr[1]; view[8] = xr[2]
        view[1] = yr[0]; view[5] = yr[1]; view[9] = yr[2]
        view[2] = zr[0]; view[6] = zr[1]; view[10] = zr[2]
        view[3] = 0f; view[7] = 0f; view[11] = 0f
        view[12] = -(xr[0] * s.eyeX + xr[1] * s.eyeY + xr[2] * s.eyeZ)
        view[13] = -(yr[0] * s.eyeX + yr[1] * s.eyeY + yr[2] * s.eyeZ)
        view[14] = -(zr[0] * s.eyeX + zr[1] * s.eyeY + zr[2] * s.eyeZ)
        view[15] = 1f
    }

    private fun setModel(m: FloatArray) = GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, m, 0)

    private fun bind(vbo: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 40, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 40, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, 40, 24)
        GLES30.glEnableVertexAttribArray(3); GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, 40, 28)
    }

    // ---------- Effektlar (pos3, rgba4, uv2) ----------

    private fun ensure(n: Int) {
        if (dyn.remaining() >= n) return
        val bigger = ByteBuffer.allocateDirect((dyn.capacity() * 2 + n) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        dyn.flip(); bigger.put(dyn); dyn = bigger
    }

    private fun vtx(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float, uu: Float, vv: Float) {
        dyn.put(x); dyn.put(y); dyn.put(z); dyn.put(r); dyn.put(g); dyn.put(b); dyn.put(a); dyn.put(uu); dyn.put(vv)
    }

    private fun shadow(cx: Float, y: Float, cz: Float, r: Float, a: Float) {
        ensure(54)
        vtx(cx - r, y, cz - r, 0f, 0f, 0f, a, 0f, 0f); vtx(cx + r, y, cz - r, 0f, 0f, 0f, a, 1f, 0f); vtx(cx + r, y, cz + r, 0f, 0f, 0f, a, 1f, 1f)
        vtx(cx - r, y, cz - r, 0f, 0f, 0f, a, 0f, 0f); vtx(cx + r, y, cz + r, 0f, 0f, 0f, a, 1f, 1f); vtx(cx - r, y, cz + r, 0f, 0f, 0f, a, 0f, 1f)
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
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, n)
        dyn.clear()
    }

    private fun loc(p: Int, name: String): Int = u.getOrPut("$p:$name") { GLES30.glGetUniformLocation(p, name) }

    private fun link(vs: String, fs: String): Int {
        fun sh(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src); GLES30.glCompileShader(it)
            val ok = IntArray(1); GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) android.util.Log.e("TennisGl", GLES30.glGetShaderInfoLog(it))
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, sh(GLES30.GL_VERTEX_SHADER, vs)); GLES30.glAttachShader(p, sh(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glBindAttribLocation(p, 0, "aPos"); GLES30.glBindAttribLocation(p, 1, "aNrm"); GLES30.glBindAttribLocation(p, 2, "aMat"); GLES30.glBindAttribLocation(p, 3, "aCol")
        GLES30.glLinkProgram(p)
        return p
    }

    companion object {
        private val BLACK = floatArrayOf(0.06f, 0.06f, 0.07f)
        private val RED_RUBBER = floatArrayOf(0.78f, 0.1f, 0.1f)

        val LIT_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNrm; layout(location=2) in float aMat; layout(location=3) in vec3 aCol;
uniform mat4 uVP; uniform mat4 uModel; uniform int uUseColor; uniform vec3 uColor; uniform float uMat;
out vec3 vW; out vec3 vN; out float vMatO; out vec3 vCol;
void main(){
  vec4 w = uModel * vec4(aPos, 1.0);
  vW = w.xyz; vN = mat3(uModel) * aNrm;
  vMatO = uUseColor == 1 ? uMat : aMat;
  vCol = uUseColor == 1 ? uColor : aCol;
  gl_Position = uVP * w;
}"""

        val LIT_FS = """#version 300 es
precision highp float;
in vec3 vW; in vec3 vN; in float vMatO; in vec3 vCol;
uniform vec3 uLight; uniform float uAmb; uniform float uSun; uniform vec3 uCam; uniform float uAlpha;
out vec4 o;
float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }
const float TL = ${Table.L}; const float TW = ${Table.W};
void main(){
  vec3 n = normalize(vN);
  vec3 base = vCol;
  int m = int(vMatO + 0.5);
  float shin = 20.0; float ks = 0.15;
  if (m == 1 && n.y > 0.5) {               // stol usti: oq chiziqlar (2 sm chet, 3 mm o'rta)
    float edge = step(TW - 0.02, abs(vW.x)) + step(TL - 0.02, abs(vW.z));
    float mid = step(abs(vW.x), 0.0015);
    base = mix(base * (0.92 + 0.08 * noise(vW.xz * 40.0)), vec3(0.95), clamp(edge + mid, 0.0, 1.0));
    shin = 40.0; ks = 0.35;
  } else if (m == 2) {                     // sport zali poli: taxtalar
    float plank = fract(vW.x * 4.0);
    float seam = smoothstep(0.0, 0.03, plank) * smoothstep(1.0, 0.97, plank);
    base = base * (0.85 + 0.2 * noise(vec2(vW.x * 4.0, vW.z * 0.6))) * (0.8 + 0.2 * seam);
    shin = 30.0; ks = 0.25;
  } else if (m == 3) {                     // to'r matosi: kataklar
    vec2 g = fract(vec2(vW.x, vW.y) * 70.0);
    if (min(g.x, g.y) > 0.22) discard;
  } else if (m == 4) {                     // to'siqlar: banner chiziqlari
    float band = step(0.5, fract((vW.x + vW.z) * 0.5));
    base = mix(base, vec3(0.9, 0.55, 0.1), band * step(0.25, vW.y) * step(vW.y, 0.45));
  } else if (m == 8) {                     // zal devori: pastda yorug'roq, vertikal panellar, tepada chiroqlar qatori
    float panel = smoothstep(0.0, 0.02, fract(vW.x * 0.5 + vW.z * 0.5)) * smoothstep(1.0, 0.98, fract(vW.x * 0.5 + vW.z * 0.5));
    base = base * (0.55 + 0.6 * smoothstep(6.0, 0.5, vW.y)) * (0.85 + 0.15 * panel);
    float lamp = step(4.6, vW.y) * step(vW.y, 4.9) * step(0.6, fract(vW.x * 0.35 + vW.z * 0.35));
    base = mix(base, vec3(1.0, 0.97, 0.88) * 2.2, lamp);
  } else if (m == 5) {                     // yog'och
    base = base * (0.8 + 0.25 * noise(vec2(vW.y * 60.0, vW.x * 6.0)));
  } else if (m == 6) {                     // to'p: yaltiroq
    shin = 60.0; ks = 0.5;
  } else if (m == 7) {                     // rezina: mayda donador
    base = base * (0.9 + 0.1 * noise(vW.xy * 300.0)); shin = 8.0; ks = 0.08;
  }
  vec3 L = normalize(uLight);
  float diff = max(dot(n, L), 0.0);
  float hemi = 0.5 + 0.5 * n.y;
  vec3 V = normalize(uCam - vW); vec3 H = normalize(L + V);
  float spec = pow(max(dot(n, H), 0.0), shin) * ks;
  vec3 col = base * (uAmb * (0.55 + 0.45 * hemi) + diff * uSun) + spec;
  o = vec4(col, uAlpha);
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
  // a < 0: halqa (ichi xira), a > 0: yumshoq dog'.
  float ring = smoothstep(0.55, 0.72, r2) * smoothstep(1.0, 0.85, r2) + 0.15 * step(r2, 0.6);
  float a = (vCol.a < 0.0 ? ring : blob) * abs(vCol.a);
  if (a < 0.01) discard;
  o = vec4(vCol.rgb, a);
}"""
    }
}

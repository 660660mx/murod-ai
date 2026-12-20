package uz.m1.v5.konter

import android.opengl.GLES30
import android.opengl.Matrix
import uz.m1.v5.kernel.konter.Axes
import uz.m1.v5.kernel.konter.Box
import uz.m1.v5.kernel.konter.MeshKit
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bitta kadr uchun sahna (asosiy oqim to'ldiradi, GL oqimi chizadi). Hammasi o'yin dunyosi koordinatasida (metr, +Y yuqori).
 */
class KScene {
    /** Kamera: real o'qlar [theta] ga burilgan, ko'z (eyeX, eyeY, eyeZ) da. ARCore bo'lmasa — tayyor [fixedView]. */
    var theta = 0f; var eyeX = 0f; var eyeY = 1.6f; var eyeZ = 0f
    var fixedView: FloatArray? = null

    /** Xarita: har to'siq 6 float (x0, z0, x1, z1, h, tur). [mapVersion] o'zgarsa GPU'ga qayta yuklanadi. */
    var boxes = FloatArray(0); var mapVersion = 0
    /** Nuqtalar (A/B): x, z, r. */
    var sites = FloatArray(0)

    /** Odam qismlari: har biri 16 float matritsa + rang (RGB) + shakl (0 kub, 1 shar). */
    var parts = FloatArray(0); var partColors = FloatArray(0); var partShapes = IntArray(0); var partCount = 0
    /** Yerdagi soyalar: x, z, radiusX, radiusZ, kuch. */
    var shadows = FloatArray(0); var shadowCount = 0
    /** O'q izlari: x0,y0,z0, x1,y1,z1, yoshi 0..1. */
    var tracers = FloatArray(0); var tracerCount = 0
    /** Yorug' nuqtalar (olov, portlash): x, y, z, o'lcham, yoshi 0..1, tur (0 olov, 1 portlash, 2 bomba chirog'i). */
    var glows = FloatArray(0); var glowCount = 0
    /** Mayda jismlar (granata, bomba): x, y, z, o'lcham, r, g, b. */
    var props = FloatArray(0); var propCount = 0

    /** Qo'ldagi qurol: −1 yo'q, 0 to'pponcha, 1 PP, 2 avtomat, 3 snayper; tepki va o'qlash 0..1; yurish tebranishi. */
    var vmGun = -1; var vmRecoil = 0f; var vmReload = 0f; var vmBobX = 0f; var vmBobY = 0f; var vmFlash = 0f
    var ambient = 1f
    /** Skaner: topilgan tekisliklar uchburchaklari (x, y, z) — yarim shaffof ko'k parda. */
    var scanTris = FloatArray(0)
}


/**
 * Konter 3D renderi (OpenGL ES 3.0): kamera tasviri ustiga yorug'lik va soya bilan chizadi.
 *  - Yashiklar (yog'och taxta), beton devorlar, temir konteynerlar — protsedural materiallar.
 *  - Odamlar: skelet bo'yicha 15 qism, yurish/cho'kish/otish/yiqilish animatsiyasi.
 *  - Yerdagi yumshoq soyalar — narsalar polga "o'tirgan" ko'rinadi.
 *  - O'q izlari, olov, portlash (qo'shiluvchi yorug'lik).
 *  - Haqiqiy narsalar virtual narsalarni to'sadi (ARCore Depth bo'lsa): stol ortidagi bot stol bilan yopiladi.
 *  - Qo'ldagi qurol (pastki o'ngda): tepki, o'qlash, qadam tebranishi.
 */
class KonterGl : ArOverlay {
    @Volatile var scene = KScene()
    @Volatile var depthEnabled = true
    /** Atrof yorug'ligi (ARCore baholaydi): qorong'i xonada virtual narsalar ham qorong'iroq. */
    @Volatile override var envLight = 1f
    /** Shaffof fon ustida (sensor rejimi: kamera tasviri boshqa sirtda). */
    var overlay = false
    private var depthReady = false
    private val depthA = FloatArray(4); private val depthB = FloatArray(2)

    private var lit = 0; private var fx = 0
    private var cubeVbo = 0; private var cubeN = 0
    private var sphereVbo = 0; private var sphereN = 0
    private var mapVbo = 0; private var mapN = 0; private var mapVer = -1
    private var dynVbo = 0
    private var depthTex = 0
    private val u = HashMap<String, Int>()
    private val vp = FloatArray(16); private val view = FloatArray(16); private val invView = FloatArray(16)
    private val tmp = FloatArray(16); private val model = FloatArray(16)
    private var w = 1; private var h = 1
    private var dyn: FloatBuffer = ByteBuffer.allocateDirect(4 * 9 * 6 * 512).order(ByteOrder.nativeOrder()).asFloatBuffer()

    override fun onSurfaceCreated() {
        lit = link(LIT_VS, LIT_FS)
        fx = link(FX_VS, FX_FS)
        u.clear()
        val cube = withMat(MeshKit.cube(), 0f)
        cubeVbo = upload(cube); cubeN = cube.size / 7
        val sph = withMat(MeshKit.sphere(12), 0f)
        sphereVbo = upload(sph); sphereN = sph.size / 7
        val ids = IntArray(2); GLES30.glGenBuffers(2, ids, 0); mapVbo = ids[0]; dynVbo = ids[1]
        mapVer = -1
        val t = IntArray(1); GLES30.glGenTextures(1, t, 0); depthTex = t[0]
        depthReady = false
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTex)
        // Chiziqli filtr to'g'ri: (R + 256·G) chiziqli bo'lgani uchun baytlarni alohida aralashtirish qiymatni aralashtirishga teng.
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    override fun onSurfaceChanged(width: Int, height: Int) { w = width; h = height }

    /**
     * ARCore chuqurlik kadrini GPU'ga yuklash (GL oqimida, kadr yopilishidan oldin).
     * [buf] — DEPTH16 (millimetr, kichik bayt oldin), [rowStride] baytda; [a]/[b] — ekran NDC → tekstura uv afinasi.
     */
    override fun uploadDepth(dw: Int, dh: Int, buf: ByteBuffer, rowStride: Int, a: FloatArray, b: FloatArray) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTex)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 2)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ROW_LENGTH, rowStride / 2)
        buf.position(0)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RG8, dw, dh, 0, GLES30.GL_RG, GLES30.GL_UNSIGNED_BYTE, buf)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ROW_LENGTH, 0)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        System.arraycopy(a, 0, depthA, 0, 4); System.arraycopy(b, 0, depthB, 0, 2)
        depthReady = true
    }

    /** Pozitsiya+normal (6) → pozitsiya+normal+material (7). */
    private fun withMat(src: FloatArray, mat: Float): FloatArray {
        val n = src.size / 6
        val out = FloatArray(n * 7)
        for (i in 0 until n) { System.arraycopy(src, i * 6, out, i * 7, 6); out[i * 7 + 6] = mat }
        return out
    }

    private fun upload(a: FloatArray): Int {
        val ids = IntArray(1); GLES30.glGenBuffers(1, ids, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        val b = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, b, GLES30.GL_STATIC_DRAW)
        return ids[0]
    }

    /**
     * Kadrni chizish. Fon (kamera) allaqachon chizilgan bo'lishi kerak.
     * @param axes eng yangi kamera o'qlari (ARCore/sensor) — burilish kechikmasin deb shu yerda qo'llanadi
     */
    override fun draw(axes: Axes?, proj: FloatArray) {
        val s = scene
        val v = s.fixedView
        if (axes != null && v == null) viewFrom(axes, s) else if (v != null) System.arraycopy(v, 0, view, 0, 16) else return
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.invertM(invView, 0, view, 0)
        val camX = invView[12]; val camY = invView[13]; val camZ = invView[14]

        GLES30.glViewport(0, 0, w, h)
        if (overlay) { GLES30.glClearColor(0f, 0f, 0f, 0f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT) }
        else GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        blendNormal()

        // Chuqurlik teksturasi.
        val d = depthEnabled && depthReady
        if (d) { GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTex) }

        // ---- Yorug'lik bilan: xarita va odamlar ----
        GLES30.glUseProgram(lit)
        GLES30.glUniformMatrix4fv(loc(lit, "uVP"), 1, false, vp, 0)
        GLES30.glUniformMatrix4fv(loc(lit, "uView"), 1, false, view, 0)
        GLES30.glUniform3f(loc(lit, "uLight"), 0.35f, 0.85f, 0.4f)
        GLES30.glUniform1f(loc(lit, "uAmb"), (0.55f * s.ambient * envLight).coerceIn(0.22f, 0.95f))
        GLES30.glUniform1f(loc(lit, "uSun"), (0.7f * envLight).coerceIn(0.3f, 1f))
        GLES30.glUniform3f(loc(lit, "uCam"), camX, camY, camZ)
        GLES30.glUniform2f(loc(lit, "uViewport"), w.toFloat(), h.toFloat())
        GLES30.glUniform1f(loc(lit, "uAlpha"), 1f)
        depthUniforms(lit, d)

        if (mapVer != s.mapVersion) buildMap(s)
        if (mapN > 0) {
            Matrix.setIdentityM(model, 0)
            GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, model, 0)
            GLES30.glUniform3f(loc(lit, "uColor"), 1f, 1f, 1f)
            bindLit(mapVbo)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mapN)
        }
        // Odamlar.
        for (i in 0 until s.partCount) {
            GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, s.parts, i * 16)
            GLES30.glUniform3f(loc(lit, "uColor"), s.partColors[i * 3], s.partColors[i * 3 + 1], s.partColors[i * 3 + 2])
            if (s.partShapes[i] == 1) { bindLit(sphereVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereN) }
            else { bindLit(cubeVbo); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cubeN) }
        }
        // Mayda jismlar.
        bindLit(sphereVbo)
        for (i in 0 until s.propCount) {
            val o = i * 7
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, s.props[o], s.props[o + 1], s.props[o + 2])
            Matrix.scaleM(model, 0, s.props[o + 3], s.props[o + 3] * 0.8f, s.props[o + 3])
            GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, model, 0)
            GLES30.glUniform3f(loc(lit, "uColor"), s.props[o + 4], s.props[o + 5], s.props[o + 6])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereN)
        }

        // ---- Shaffof: soyalar, nuqtalar, izlar, olov ----
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(fx)
        GLES30.glUniformMatrix4fv(loc(fx, "uVP"), 1, false, vp, 0)
        GLES30.glUniformMatrix4fv(loc(fx, "uView"), 1, false, view, 0)
        GLES30.glUniform2f(loc(fx, "uViewport"), w.toFloat(), h.toFloat())
        depthUniforms(fx, d)

        // Soyalar va nuqta halqalari (oddiy aralashtirish).
        dyn.clear()
        for (i in 0 until s.shadowCount) {
            val o = i * 5
            floorQuad(s.shadows[o], s.shadows[o + 1], s.shadows[o + 2], s.shadows[o + 3], 0f, 0f, 0f, s.shadows[o + 4] * 0.55f, 0f)
        }
        for (i in 0 until s.sites.size / 3) {
            val o = i * 3
            floorQuad(s.sites[o], s.sites[o + 1], s.sites[o + 2], s.sites[o + 2], 1f, 0.76f, 0.29f, 0.55f, 1f)
        }
        val st = s.scanTris
        for (i in 0 until st.size / 3) { ensure(9); vtx(st[i * 3], st[i * 3 + 1], st[i * 3 + 2], 0.25f, 0.8f, 1f, 0.28f, 0.5f, 0.5f) }
        flushFx()

        // Qo'shiluvchi yorug'lik: izlar va olov.
        blendAdd()
        dyn.clear()
        for (i in 0 until s.tracerCount) {
            val o = i * 7
            val age = s.tracers[o + 6]
            tracer(s.tracers[o], s.tracers[o + 1], s.tracers[o + 2], s.tracers[o + 3], s.tracers[o + 4], s.tracers[o + 5], camX, camY, camZ, 1f - age)
        }
        for (i in 0 until s.glowCount) {
            val o = i * 6
            val age = s.glows[o + 4]
            val kind = s.glows[o + 5].toInt()
            val (r, g, b) = when (kind) { 0 -> Triple(1f, 0.82f, 0.45f); 1 -> Triple(1f, 0.55f, 0.18f); else -> Triple(1f, 0.1f, 0.08f) }
            val size = s.glows[o + 3] * (if (kind == 1) (0.4f + age * 1.2f) else 1f)
            billboard(s.glows[o], s.glows[o + 1], s.glows[o + 2], size, r, g, b, (1f - age).coerceIn(0f, 1f))
        }
        flushFx()
        blendNormal()
        GLES30.glDepthMask(true)

        // ---- Qo'ldagi qurol (doim ustida) ----
        if (s.vmGun >= 0) drawViewModel(s, proj)
        // Holatni tozalash: keyingi kadrda kamera foni (GLES2, mijoz massivlari) bilan to'qnashmasin.
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        for (i in 0..2) GLES30.glDisableVertexAttribArray(i)
    }

    private fun viewFrom(a: Axes, s: KScene) {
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

    // ---------- Xarita geometriyasi ----------

    private fun buildMap(s: KScene) {
        mapVer = s.mapVersion
        val out = ArrayList<Float>(4096)
        val cube = MeshKit.cube()
        val n = s.boxes.size / 6
        for (i in 0 until n) {
            val o = i * 6
            val kind = Box.Kind.entries[s.boxes[o + 5].toInt()]
            if (kind == Box.Kind.REAL) continue   // haqiqiy devor — chizilmaydi
            val x0 = s.boxes[o]; val z0 = s.boxes[o + 1]; val x1 = s.boxes[o + 2]; val z1 = s.boxes[o + 3]; val hh = s.boxes[o + 4]
            val mat = when (kind) { Box.Kind.CRATE -> 1f; Box.Kind.WALL -> 2f; else -> 3f }
            for (v in 0 until cube.size / 6) {
                val p = v * 6
                out += x0 + (cube[p] + 0.5f) * (x1 - x0); out += (cube[p + 1] + 0.5f) * hh; out += z0 + (cube[p + 2] + 0.5f) * (z1 - z0)
                out += cube[p + 3]; out += cube[p + 4]; out += cube[p + 5]; out += mat
            }
        }
        val a = out.toFloatArray()
        mapN = a.size / 7
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mapVbo)
        val b = ByteBuffer.allocateDirect(maxOf(4, a.size * 4)).order(ByteOrder.nativeOrder()).asFloatBuffer().put(a).position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, a.size * 4, b, GLES30.GL_STATIC_DRAW)
    }

    private fun bindLit(vbo: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 28, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 28, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, 28, 24)
    }

    // ---------- Effektlar (pos3, rgba4, uv2 = 9 float) ----------

    private fun ensure(nFloats: Int) {
        if (dyn.remaining() >= nFloats) return
        val bigger = ByteBuffer.allocateDirect((dyn.capacity() * 2 + nFloats) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        dyn.flip(); bigger.put(dyn); dyn = bigger
    }

    private fun vtx(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float, uu: Float, vv: Float) {
        dyn.put(x); dyn.put(y); dyn.put(z); dyn.put(r); dyn.put(g); dyn.put(b); dyn.put(a); dyn.put(uu); dyn.put(vv)
    }

    /** Polda yumshoq dog' yoki halqa ([ring] = 1). */
    private fun floorQuad(cx: Float, cz: Float, rx: Float, rz: Float, r: Float, g: Float, b: Float, a: Float, ring: Float) {
        ensure(54)
        val y = 0.012f
        val v = if (ring > 0.5f) 20f else 10f   // uv.y: [10,11] soya, [20,21] halqa
        vtx(cx - rx, y, cz - rz, r, g, b, a, 0f, v); vtx(cx + rx, y, cz - rz, r, g, b, a, 1f, v); vtx(cx + rx, y, cz + rz, r, g, b, a, 1f, v + 1f)
        vtx(cx - rx, y, cz - rz, r, g, b, a, 0f, v); vtx(cx + rx, y, cz + rz, r, g, b, a, 1f, v + 1f); vtx(cx - rx, y, cz + rz, r, g, b, a, 0f, v + 1f)
    }

    private fun billboard(x: Float, y: Float, z: Float, size: Float, r: Float, g: Float, b: Float, a: Float) {
        ensure(54)
        val rx = view[0] * size; val ry = view[4] * size; val rz = view[8] * size
        val ux = view[1] * size; val uy = view[5] * size; val uz = view[9] * size
        vtx(x - rx - ux, y - ry - uy, z - rz - uz, r, g, b, a, 0f, 0f)
        vtx(x + rx - ux, y + ry - uy, z + rz - uz, r, g, b, a, 1f, 0f)
        vtx(x + rx + ux, y + ry + uy, z + rz + uz, r, g, b, a, 1f, 1f)
        vtx(x - rx - ux, y - ry - uy, z - rz - uz, r, g, b, a, 0f, 0f)
        vtx(x + rx + ux, y + ry + uy, z + rz + uz, r, g, b, a, 1f, 1f)
        vtx(x - rx + ux, y - ry + uy, z - rz + uz, r, g, b, a, 0f, 1f)
    }

    /** O'q izi: kameraga qaragan ingichka lenta. */
    private fun tracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, cx: Float, cy: Float, cz: Float, a: Float) {
        ensure(54)
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val mx = (x0 + x1) / 2 - cx; val my = (y0 + y1) / 2 - cy; val mz = (z0 + z1) / 2 - cz
        var sx = dy * mz - dz * my; var sy = dz * mx - dx * mz; var sz = dx * my - dy * mx
        val l = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-4f)
        val wdt = 0.012f
        sx = sx / l * wdt; sy = sy / l * wdt; sz = sz / l * wdt
        val r = 1f; val g = 0.85f; val b = 0.55f
        // uv.x = −1: iz belgisi; uv.y 0..1 — lenta kesimi (o'rtasi yorqin).
        vtx(x0 - sx, y0 - sy, z0 - sz, r, g, b, a * 0.2f, -1f, 0f); vtx(x0 + sx, y0 + sy, z0 + sz, r, g, b, a * 0.2f, -1f, 1f)
        vtx(x1 + sx, y1 + sy, z1 + sz, r, g, b, a, -1f, 1f)
        vtx(x0 - sx, y0 - sy, z0 - sz, r, g, b, a * 0.2f, -1f, 0f); vtx(x1 + sx, y1 + sy, z1 + sz, r, g, b, a, -1f, 1f)
        vtx(x1 - sx, y1 - sy, z1 - sz, r, g, b, a, -1f, 0f)
    }

    private fun flushFx() {
        val n = dyn.position() / 9
        if (n == 0) return
        dyn.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 36, dyn, GLES30.GL_STREAM_DRAW)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 36, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 36, 28)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, n)
        dyn.clear()
    }

    // ---------- Qo'ldagi qurol ----------

    private fun drawViewModel(s: KScene, proj: FloatArray) {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glUseProgram(lit)
        GLES30.glUniform1i(loc(lit, "uDepthOn"), 0)
        bindLit(cubeVbo)
        val len = when (s.vmGun) { 0 -> 0.2f; 1 -> 0.36f; 2 -> 0.55f; else -> 0.68f }
        // Kamera fazosida: ekranning o'ng pastida (tik telefonda ko'rish burchagi tor — joy proyeksiyadan hisoblanadi);
        // tepki — orqaga va yuqoriga, o'qlash — pastga burilish.
        val depth = 0.42f
        val gx = 0.5f * depth / proj[0].coerceAtLeast(0.3f)
        val gy = -0.6f * depth / proj[5].coerceAtLeast(0.3f)
        val base = FloatArray(16)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, gx + s.vmBobX, gy + s.vmBobY - s.vmReload * 0.12f, -depth + s.vmRecoil * 0.06f)
        Matrix.rotateM(base, 0, s.vmRecoil * 7f - s.vmReload * 35f, 1f, 0f, 0f)
        Matrix.rotateM(base, 0, 4f, 0f, 1f, 0f)
        // Tik ekranda gorizontal ko'rish burchagi tor (~30°): yaqin qurol juda katta ko'rinmasin.
        val k = if (proj[0] > proj[5]) 0.62f else 1f
        Matrix.scaleM(base, 0, k, k, k)
        Matrix.multiplyMM(tmp, 0, invView, 0, base, 0)
        val dark = floatArrayOf(0.12f, 0.13f, 0.14f); val metal = floatArrayOf(0.3f, 0.32f, 0.34f); val wood = floatArrayOf(0.42f, 0.27f, 0.14f)
        fun part(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, c: FloatArray) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z); Matrix.scaleM(model, 0, sx, sy, sz)
            val m = FloatArray(16); Matrix.multiplyMM(m, 0, tmp, 0, model, 0)
            GLES30.glUniformMatrix4fv(loc(lit, "uModel"), 1, false, m, 0)
            GLES30.glUniform3f(loc(lit, "uColor"), c[0], c[1], c[2])
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, cubeN)
        }
        part(0f, 0f, -len * 0.35f, 0.05f, 0.075f, len * 0.7f, dark)                 // korpus
        part(0f, 0.012f, -len * 0.85f, 0.022f, 0.022f, len * 0.5f, metal)           // stvol
        if (s.vmGun >= 1) part(0f, -0.08f, -len * 0.42f, 0.035f, 0.12f, 0.05f, dark) // magazin
        part(0f, -0.07f, -0.02f, 0.04f, 0.1f, 0.05f, dark)                           // dasta
        if (s.vmGun >= 2) part(0f, -0.01f, len * 0.18f, 0.045f, 0.08f, 0.22f, if (s.vmGun == 3) dark else wood) // qo'ndoq
        if (s.vmGun == 3) part(0f, 0.065f, -len * 0.35f, 0.035f, 0.035f, 0.22f, metal)  // optika
        if (s.vmGun >= 1) part(0f, 0.05f, -len * 0.62f, 0.012f, 0.03f, 0.012f, metal) // mushka
        // Qo'l (teri): dasta va oldingi qism ushlab turadi.
        part(0.01f, -0.12f, 0.02f, 0.06f, 0.07f, 0.12f, floatArrayOf(0.78f, 0.6f, 0.46f))
        if (s.vmGun >= 1) part(-0.01f, -0.05f, -len * 0.6f, 0.06f, 0.05f, 0.1f, floatArrayOf(0.78f, 0.6f, 0.46f))
        // Olov stvol uchida.
        if (s.vmFlash > 0f) {
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glEnable(GLES30.GL_BLEND)
            blendAdd()
            GLES30.glDepthMask(false)
            val tip = FloatArray(4); Matrix.multiplyMV(tip, 0, tmp, 0, floatArrayOf(0f, 0.012f, -len * 1.12f, 1f), 0)
            GLES30.glUseProgram(fx)
            GLES30.glUniform1i(loc(fx, "uDepthOn"), 0)
            dyn.clear()
            billboard(tip[0], tip[1], tip[2], 0.09f + 0.05f * s.vmFlash, 1f, 0.8f, 0.4f, s.vmFlash)
            flushFx()
            GLES30.glDepthMask(true)
            blendNormal()
        }
    }

    /**
     * Aralashtirish (alfa ham to'g'ri yig'iladi): shaffof sirtda (sensor rejimi) Android kompozitori premultiplied alfa kutadi.
     * Oddiy: rang = src·a + dst·(1−a), alfa = a + dst.a·(1−a). Qo'shiluvchi: rang qo'shiladi, alfa o'zgarmaydi — yorug'lik fonni qoplamaydi.
     */
    private fun blendNormal() = GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    private fun blendAdd() = GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ZERO, GLES30.GL_ONE)

    private fun depthUniforms(p: Int, on: Boolean) {
        GLES30.glUniform2f(loc(p, "uViewport"), w.toFloat(), h.toFloat())
        if (!on) { GLES30.glUniform1i(loc(p, "uDepthOn"), 0); return }
        GLES30.glUniform1i(loc(p, "uDepthOn"), 1)
        GLES30.glUniform1i(loc(p, "uDepth"), 0)
        GLES30.glUniform4f(loc(p, "uDepthA"), depthA[0], depthA[1], depthA[2], depthA[3])
        GLES30.glUniform2f(loc(p, "uDepthB"), depthB[0], depthB[1])
    }

    // ---------- Shader yordamchilari ----------

    private fun loc(p: Int, name: String): Int = u.getOrPut("$p:$name") { GLES30.glGetUniformLocation(p, name) }

    private fun link(vs: String, fs: String): Int {
        fun sh(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src); GLES30.glCompileShader(it)
            val ok = IntArray(1); GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) android.util.Log.e("KonterGl", GLES30.glGetShaderInfoLog(it))
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, sh(GLES30.GL_VERTEX_SHADER, vs)); GLES30.glAttachShader(p, sh(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glBindAttribLocation(p, 0, "aPos"); GLES30.glBindAttribLocation(p, 1, "aNrm"); GLES30.glBindAttribLocation(p, 2, "aMat")
        GLES30.glLinkProgram(p)
        return p
    }

    companion object {
        private const val DEPTH_FN = """
uniform int uDepthOn; uniform sampler2D uDepth; uniform vec4 uDepthA; uniform vec2 uDepthB; uniform vec2 uViewport;
float realDepth(){
  vec2 ndc = gl_FragCoord.xy / uViewport * 2.0 - 1.0;
  vec2 uv = vec2(uDepthA.x * ndc.x + uDepthA.y * ndc.y + uDepthB.x, uDepthA.z * ndc.x + uDepthA.w * ndc.y + uDepthB.y);
  vec2 d = texture(uDepth, uv).rg;
  return (d.y * 65280.0 + d.x * 255.0) / 1000.0;
}
float occl(float viewZ){
  if (uDepthOn == 0) return 1.0;
  float r = realDepth();
  if (r <= 0.0) return 1.0;
  return 1.0 - smoothstep(0.0, 0.15, viewZ - r);
}
"""

        val LIT_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNrm; layout(location=2) in float aMat;
uniform mat4 uVP; uniform mat4 uModel; uniform mat4 uView;
out vec3 vW; out vec3 vN; out float vMat; out float vViewZ;
void main(){
  vec4 w = uModel * vec4(aPos, 1.0);
  vW = w.xyz; vN = mat3(uModel) * aNrm; vMat = aMat;
  vViewZ = -(uView * w).z;
  gl_Position = uVP * w;
}"""

        val LIT_FS = """#version 300 es
precision highp float;
in vec3 vW; in vec3 vN; in float vMat; in float vViewZ;
uniform vec3 uColor; uniform vec3 uLight; uniform float uAmb; uniform float uSun; uniform vec3 uCam; uniform float uAlpha;
$DEPTH_FN
out vec4 o;
float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }
void main(){
  vec3 n = normalize(vN);
  vec3 base = uColor;
  int m = int(vMat + 0.5);
  vec2 uv = abs(n.y) > 0.5 ? vW.xz : (abs(n.x) > 0.5 ? vW.zy : vW.xy);
  if (m == 1) {
    float plank = fract(uv.y * 5.0);
    float seam = smoothstep(0.0, 0.05, plank) * smoothstep(1.0, 0.95, plank);
    float grain = noise(vec2(uv.x * 2.0, uv.y * 30.0)) * 0.6 + noise(uv * 9.0) * 0.4;
    base = mix(vec3(0.40, 0.25, 0.12), vec3(0.66, 0.46, 0.24), grain) * (0.7 + 0.3 * seam);
  } else if (m == 2) {
    float k = noise(vW.xz * 3.0 + vW.y * 2.0) * 0.6 + noise(uv * 11.0) * 0.4;
    base = vec3(0.56, 0.55, 0.52) * (0.8 + 0.25 * k);
  } else if (m == 3) {
    float rib = 0.5 + 0.5 * sin((abs(n.x) > 0.5 ? vW.z : vW.x) * 22.0);
    base = mix(vec3(0.13, 0.30, 0.42), vec3(0.20, 0.42, 0.56), rib) * (0.85 + 0.15 * noise(uv * 4.0));
  }
  vec3 L = normalize(uLight);
  float diff = max(dot(n, L), 0.0);
  float hemi = 0.5 + 0.5 * n.y;
  vec3 V = normalize(uCam - vW); vec3 H = normalize(L + V);
  float shin = m == 3 ? 48.0 : (m == 0 ? 24.0 : 10.0);
  float spec = pow(max(dot(n, H), 0.0), shin) * (m == 3 ? 0.45 : 0.12);
  // Yerga yaqin joy biroz qorong'iroq (atrof yopilishi).
  float ao = mix(0.72, 1.0, smoothstep(0.0, 0.35, vW.y));
  vec3 col = base * (uAmb * (0.6 + 0.4 * hemi) + diff * uSun) * ao + spec;
  float a = uAlpha * occl(vViewZ);
  if (a < 0.02) discard;
  o = vec4(col, a);
}"""

        val FX_VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec4 aCol; layout(location=2) in vec2 aUv;
uniform mat4 uVP; uniform mat4 uView;
out vec4 vCol; out vec2 vUv; out float vViewZ;
void main(){ vCol = aCol; vUv = aUv; vViewZ = -(uView * vec4(aPos, 1.0)).z; gl_Position = uVP * vec4(aPos, 1.0); }"""

        val FX_FS = """#version 300 es
precision highp float;
in vec4 vCol; in vec2 vUv; in float vViewZ;
$DEPTH_FN
out vec4 o;
void main(){
  float a;
  if (vUv.y > 15.0) {           // nuqta halqasi
    float r = length(vec2(vUv.x, vUv.y - 20.0) * 2.0 - 1.0);
    a = smoothstep(0.80, 0.86, r) * smoothstep(1.0, 0.94, r) + 0.12 * step(r, 0.86);
  } else if (vUv.y > 5.0) {     // yumshoq soya
    vec2 q = vec2(vUv.x, vUv.y - 10.0) * 2.0 - 1.0;
    a = smoothstep(1.0, 0.0, dot(q, q));
  } else if (vUv.x < -0.5) {    // o'q izi
    a = 1.0 - abs(vUv.y * 2.0 - 1.0);
  } else {                      // yorug' nuqta
    vec2 q = vUv * 2.0 - 1.0;
    a = smoothstep(1.0, 0.0, length(q));
  }
  a *= vCol.a * occl(vViewZ);
  if (a < 0.01) discard;
  o = vec4(vCol.rgb, a);
}"""
    }
}

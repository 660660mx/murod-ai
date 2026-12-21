package uz.m1.v5.car

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.Environment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Bitta kadr uchun sahna holati (asosiy oqim yozadi, GL oqimi o'qiydi). */
class SceneFrame {
    val eye = FloatArray(3); val target = FloatArray(3)
    var fov = 62f
    /** Mashinalar: x, z, yaw, r, g, b, tormoz (har biri 7 float). 0-chi — o'yinchi. */
    var cars = FloatArray(0); var carCount = 0
    var headlights = false
    var hour = 14f; var weather = Environment.Weather.CLEAR; var dayOfYear = 172
    var timeSec = 0f
    /** Kabina ko'rinishi: o'yinchi mashinasi o'rniga ichki qism, rul, ekran va ko'zgular chiziladi. */
    var cockpit = false
    /** Rul burchagi −1..1 (o'ngga musbat). */
    var steer = 0f
    /** Piyoda odam: 15 qism matritsasi (Rig) va har qism rangi (r, g, b). null — chizilmaydi. */
    var walker: Array<FloatArray>? = null
    var walkerColors: FloatArray? = null
    /** Yaqin kesish tekisligi (kabinada kichik). */
    var near = 0.3f
}

/**
 * Shahar renderi (OpenGL ES 3.0): bo'laklar fon oqimida quriladi va kadrga 2 tadan yuklanadi (qotish bo'lmasin).
 * Kun/tun, tuman, ho'l yo'l aksi, faralar, yomg'ir/qor zarralari. Sifat telefonga qarab o'zgaradi (ko'rish masofasi).
 */
class CarRenderer(private val city: CityData) : GLSurfaceView.Renderer {
    @Volatile var frame = SceneFrame()
    @Volatile var viewDist = 650f
    @Volatile var fps = 0f
    @Volatile var frameMs = 0f
    @Volatile var chunksLoaded = 0

    private class Gpu(val vbo: Int, val count: Int, val cx: Int, val cz: Int)
    private val gpu = HashMap<Long, Gpu>()
    private val pending = ConcurrentHashMap.newKeySet<Long>()
    private val ready = ConcurrentLinkedQueue<Pair<Long, ByteBuffer>>()
    private val builder = Executors.newFixedThreadPool(2) { r -> Thread(r, "shahar-quruvchi").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    private val env = Environment()

    /** Kabinadagi markaziy ekran tasviri (asosiy oqim chizadi, [screenVersion] oshiriladi). */
    @Volatile var screenBitmap: Bitmap? = null
    @Volatile var screenVersion = 0
    private var screenTexVersion = -1
    private var screenTex = 0

    private class Mirror(val spec: FloatArray, val w: Int, val h: Int, val fov: Float, val out: Float) { var fbo = 0; var tex = 0; var depth = 0; var ready = false }
    private val mirrors = arrayOf(
        Mirror(CockpitMesh.MIRROR_REAR, 320, 88, 15f, 0f),
        Mirror(CockpitMesh.MIRROR_L, 176, 112, 26f, -1.7f),
        Mirror(CockpitMesh.MIRROR_R, 176, 112, 26f, 1.7f),
    )
    private var mirrorTurn = 0

    private var tex = 0
    private var quadVbo = 0
    private var interiorVbo = 0; private var interiorCount = 0
    private var wheelVbo = 0; private var wheelCount = 0
    private var cubeVbo = 0; private var cubeCount = 0
    private var sphereVbo = 0; private var sphereCount = 0
    private val carM = FloatArray(16); private val tmp = FloatArray(16); private val tmp2 = FloatArray(16); private val mvp = FloatArray(16)
    private val mView = FloatArray(16); private val mProj = FloatArray(16); private val mVp = FloatArray(16); private val mInv = FloatArray(16)

    // Kadr yorug'ligi (bir marta hisoblanadi, asosiy va ko'zgu o'tishlarida ishlatiladi)
    private var sunV = FloatArray(3); private var lightDir = FloatArray(3); private var sunCol = FloatArray(3); private var skySun = FloatArray(3)
    private var top = FloatArray(3); private var hor = FloatArray(3)
    private var night = 0f; private var fogK = 0f; private var lamps = 0f; private var cloud = 0f

    private var world = 0; private var sky = 0; private var fx = 0
    private var carVbo = 0; private var carCount = 0
    private var skyVbo = 0; private var fxVbo = 0; private val fxDrops = 1600
    private val vp = FloatArray(16); private val view = FloatArray(16); private val proj = FloatArray(16); private val inv = FloatArray(16)
    private val model = FloatArray(16); private val ident = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var w = 1; private var h = 1
    private var lastT = 0L; private var frames = 0; private var fpsT = 0L
    private val u = HashMap<String, Int>()

    private fun key(cx: Int, cz: Int) = (cx.toLong() shl 32) xor (cz.toLong() and 0xFFFFFFFFL)

    override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) {
        gpu.clear(); pending.clear(); ready.clear()
        world = link(Shaders.WORLD_VS, Shaders.WORLD_FS)
        sky = link(Shaders.SKY_VS, Shaders.SKY_FS)
        fx = link(Shaders.FX_VS, Shaders.FX_FS)
        u.clear()
        val car = pack(CarMesh.build())
        carCount = car.capacity() / STRIDE_B
        carVbo = upload(car)
        skyVbo = upload(ByteBuffer.allocateDirect(6 * 4).order(ByteOrder.nativeOrder()).apply { asFloatBuffer().put(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)) })
        val rnd = java.util.Random(7)
        val fb = ByteBuffer.allocateDirect(fxDrops * 2 * 16).order(ByteOrder.nativeOrder())
        repeat(fxDrops) { val x = rnd.nextFloat(); val y = rnd.nextFloat(); val z = rnd.nextFloat(); for (e in 0..1) { fb.putFloat(x); fb.putFloat(y); fb.putFloat(z); fb.putFloat(e.toFloat()) } }
        fb.position(0)
        fxVbo = upload(fb)
        tex = link(Shaders.TEX_VS, Shaders.TEX_FS)
        val qb = ByteBuffer.allocateDirect(CockpitMesh.QUAD.size * 4).order(ByteOrder.nativeOrder()); qb.asFloatBuffer().put(CockpitMesh.QUAD)
        quadVbo = upload(qb)
        pack(CockpitMesh.interior()).let { interiorCount = it.capacity() / STRIDE_B; interiorVbo = upload(it) }
        pack(CockpitMesh.wheel()).let { wheelCount = it.capacity() / STRIDE_B; wheelVbo = upload(it) }
        pack(CockpitMesh.cube()).let { cubeCount = it.capacity() / STRIDE_B; cubeVbo = upload(it) }
        pack(CockpitMesh.sphere()).let { sphereCount = it.capacity() / STRIDE_B; sphereVbo = upload(it) }
        screenTex = genTex(); screenTexVersion = -1
        for (m in mirrors) { m.ready = false; createMirror(m) }
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
    }

    override fun onSurfaceChanged(g: GL10?, width: Int, height: Int) { w = width; h = height; GLES30.glViewport(0, 0, w, h) }

    private fun uni(p: Int, n: String): Int = u.getOrPut("$p$n") { GLES30.glGetUniformLocation(p, n) }

    override fun onDrawFrame(g: GL10?) {
        val t0 = System.nanoTime()
        val f = frame
        env.hour = f.hour; env.weather = f.weather; env.dayOfYear = f.dayOfYear
        computeLight(f)
        manageChunks(f.eye[0], f.eye[2])
        // Kabina ko'zgulari: har kadrda bittasi (navbat bilan), kichik o'lchamda va qisqa masofada.
        if (f.cockpit && f.carCount > 0) {
            val m = mirrors[mirrorTurn]; mirrorTurn = (mirrorTurn + 1) % mirrors.size
            if (m.fbo != 0) renderMirror(f, m)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, w, h)
        Matrix.perspectiveM(proj, 0, f.fov, w.toFloat() / h, f.near, viewDist + 400f)
        Matrix.setLookAtM(view, 0, f.eye[0], f.eye[1], f.eye[2], f.target[0], f.target[1], f.target[2], 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.invertM(inv, 0, vp, 0)
        val drawn = scenePass(f, vp, inv, f.eye, f.target, viewDist, includePlayer = !f.cockpit)
        if (f.cockpit && f.carCount > 0) drawCockpit(f)
        // Yomg'ir / qor
        if (f.weather == Environment.Weather.RAIN || f.weather == Environment.Weather.SNOW) {
            val snow = f.weather == Environment.Weather.SNOW
            GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glUseProgram(fx)
            GLES30.glUniformMatrix4fv(uni(fx, "uVP"), 1, false, vp, 0)
            GLES30.glUniform3fv(uni(fx, "uCam"), 1, f.eye, 0)
            GLES30.glUniform1f(uni(fx, "uTime"), f.timeSec)
            GLES30.glUniform1f(uni(fx, "uSnow"), if (snow) 1f else 0f)
            GLES30.glUniform3f(uni(fx, "uWind"), 1.2f, 0f, 0.4f)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, fxVbo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 4, GLES30.GL_FLOAT, false, 16, 0)
            for (i in 1..3) GLES30.glDisableVertexAttribArray(i)
            if (snow) GLES30.glDrawArrays(GLES30.GL_POINTS, 0, fxDrops * 2) else GLES30.glDrawArrays(GLES30.GL_LINES, 0, fxDrops * 2)
            GLES30.glDepthMask(true); GLES30.glDisable(GLES30.GL_BLEND)
        }
        // O'lchov va avtomatik sifat
        val ms = (System.nanoTime() - t0) / 1e6f
        frameMs = frameMs * 0.95f + ms * 0.05f
        frames++
        val now = System.currentTimeMillis()
        if (now - fpsT > 1000) {
            fps = frames * 1000f / (now - fpsT).coerceAtLeast(1); frames = 0; fpsT = now
            if (fps < 45f && viewDist > 350f) viewDist -= 50f else if (fps > 58f && frameMs < 9f && viewDist < 900f) viewDist += 25f
        }
        chunksLoaded = drawn
        lastT = now
    }

    private fun computeLight(f: SceneFrame) {
        sunV = env.sunDir()
        val day = env.daylight()
        night = (1f - day * 1.6f).coerceIn(0f, 1f)
        val (t, hz) = env.skyColors(); top = t; hor = hz
        val sunK = if (sunV[1] > 0f) day * when (f.weather) { Environment.Weather.CLEAR -> 1.0f; Environment.Weather.CLOUDY -> 0.45f; else -> 0.25f } else 0f
        val warm = (1f - sunV[1] * 3f).coerceIn(0f, 1f)
        sunCol = floatArrayOf(sunK * (1.0f), sunK * (0.93f - warm * 0.25f), sunK * (0.82f - warm * 0.45f))
        skySun = floatArrayOf(sunK * 1.2f + 0.05f, sunK * 1.1f + 0.05f, sunK + 0.05f)
        lightDir = if (sunV[1] > 0.02f) sunV else floatArrayOf(0.3f, 0.8f, 0.2f).also { n -> val l = hypot(hypot(n[0], n[1]), n[2]); for (i in 0..2) n[i] /= l }
        fogK = env.fog * if (viewDist < 500f) 1.25f else 1f
        lamps = if (env.streetLights) night.coerceAtLeast(0.4f) else 0f
        cloud = when (f.weather) { Environment.Weather.CLEAR -> 0.15f; Environment.Weather.CLOUDY -> 0.75f; Environment.Weather.RAIN, Environment.Weather.SNOW -> 1f; Environment.Weather.FOG -> 0.6f }
    }

    /** Osmon, shahar, mashinalar, piyoda odam: asosiy kamera va ko'zgular uchun umumiy. @return chizilgan bo'laklar. */
    private fun scenePass(f: SceneFrame, vpM: FloatArray, invM: FloatArray, eye: FloatArray, target: FloatArray, dist: Float, includePlayer: Boolean): Int {
        GLES30.glClearColor(hor[0], hor[1], hor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        // Osmon
        GLES30.glDepthMask(false); GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(sky)
        GLES30.glUniformMatrix4fv(uni(sky, "uInvVP"), 1, false, invM, 0)
        GLES30.glUniform3fv(uni(sky, "uCam"), 1, eye, 0)
        GLES30.glUniform3fv(uni(sky, "uSun"), 1, sunV, 0)
        GLES30.glUniform3fv(uni(sky, "uSunCol"), 1, skySun, 0)
        GLES30.glUniform3fv(uni(sky, "uSkyTop"), 1, top, 0)
        GLES30.glUniform3fv(uni(sky, "uSkyHor"), 1, hor, 0)
        GLES30.glUniform3fv(uni(sky, "uFogCol"), 1, hor, 0)
        GLES30.glUniform1f(uni(sky, "uNight"), night)
        GLES30.glUniform1f(uni(sky, "uCloud"), cloud)
        GLES30.glUniform1f(uni(sky, "uTime"), f.timeSec)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        for (i in 1..3) GLES30.glDisableVertexAttribArray(i)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDepthMask(true); GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // Shahar
        worldUniforms(f, vpM, eye)
        val fwdX = target[0] - eye[0]; val fwdZ = target[2] - eye[2]
        val fl = max(hypot(fwdX, fwdZ), 1e-3f)
        var drawn = 0
        for (c in gpu.values) {
            val ccx = (c.cx + 0.5f) * CityMesh.CHUNK; val ccz = (c.cz + 0.5f) * CityMesh.CHUNK
            val dx = ccx - eye[0]; val dz = ccz - eye[2]
            val d = hypot(dx, dz)
            if (d > dist + 150f) continue
            // Orqadagi bo'laklar chizilmaydi (bo'lak radiusi hisobga olinadi)
            if (d > 160f && (dx * fwdX + dz * fwdZ) / (d * fl) < -0.25f) continue
            draw(c.vbo, c.count); drawn++
        }
        // Mashinalar
        GLES30.glUniform3f(uni(world, "uHeadPos"), 0f, -1000f, 0f)
        for (i in 0 until f.carCount) {
            if (i == 0 && !includePlayer) continue
            val o = i * 7
            carMatrix(f, i, model)
            GLES30.glUniformMatrix4fv(uni(world, "uModel"), 1, false, model, 0)
            GLES30.glUniform3f(uni(world, "uBody"), f.cars[o + 3], f.cars[o + 4], f.cars[o + 5])
            GLES30.glUniform1f(uni(world, "uBrake"), f.cars[o + 6])
            GLES30.glUniform1f(uni(world, "uHead"), if (lamps > 0f || (i == 0 && f.headlights)) 1f else 0f)
            draw(carVbo, carCount)
        }
        // Piyoda odam
        val parts = f.walker; val cols = f.walkerColors
        if (parts != null && cols != null) {
            GLES30.glUniform1f(uni(world, "uHead"), 0f); GLES30.glUniform1f(uni(world, "uBrake"), 0f)
            for (k in parts.indices) {
                val p = parts[k]
                if (p[0] == 0f && p[5] == 0f && p[10] == 0f) continue   // chizilmaydigan qism (masshtab 0)
                GLES30.glUniformMatrix4fv(uni(world, "uModel"), 1, false, p, 0)
                GLES30.glUniform3f(uni(world, "uBody"), cols[k * 3], cols[k * 3 + 1], cols[k * 3 + 2])
                if (k == HEAD || k == HAIR) draw(sphereVbo, sphereCount) else draw(cubeVbo, cubeCount)
            }
        }
        return drawn
    }

    private fun worldUniforms(f: SceneFrame, vpM: FloatArray, eye: FloatArray) {
        GLES30.glUseProgram(world)
        GLES30.glUniformMatrix4fv(uni(world, "uVP"), 1, false, vpM, 0)
        GLES30.glUniformMatrix4fv(uni(world, "uModel"), 1, false, ident, 0)
        GLES30.glUniform3fv(uni(world, "uSun"), 1, lightDir, 0)
        GLES30.glUniform3fv(uni(world, "uSunCol"), 1, sunCol, 0)
        GLES30.glUniform3fv(uni(world, "uSkyTop"), 1, top, 0)
        GLES30.glUniform3fv(uni(world, "uSkyHor"), 1, hor, 0)
        GLES30.glUniform3fv(uni(world, "uCam"), 1, eye, 0)
        GLES30.glUniform3fv(uni(world, "uFogCol"), 1, hor, 0)
        GLES30.glUniform1f(uni(world, "uFog"), fogK)
        GLES30.glUniform1f(uni(world, "uWet"), env.wetness)
        GLES30.glUniform1f(uni(world, "uNight"), night)
        GLES30.glUniform1f(uni(world, "uLamps"), lamps)
        GLES30.glUniform1f(uni(world, "uBrake"), 0f)
        if (f.carCount > 0) {
            val px = f.cars[0]; val pz = f.cars[1]; val py = f.cars[2]
            val hx = sin(py); val hz = -cos(py)
            GLES30.glUniform3f(uni(world, "uHeadPos"), px + hx * 2.3f, 0.7f, pz + hz * 2.3f)
            GLES30.glUniform3f(uni(world, "uHeadDir"), hx * 0.97f, -0.12f, hz * 0.97f)
            GLES30.glUniform1f(uni(world, "uHead"), if (f.headlights) 1f else 0f)
        } else GLES30.glUniform1f(uni(world, "uHead"), 0f)
    }

    private fun carMatrix(f: SceneFrame, i: Int, out: FloatArray) {
        val o = i * 7
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, f.cars[o], 0f, f.cars[o + 1])
        Matrix.rotateM(out, 0, -Math.toDegrees(f.cars[o + 2].toDouble()).toFloat(), 0f, 1f, 0f)
    }

    /** Mashina mahalliy nuqtasi → dunyo. */
    private fun local(x: Float, y: Float, z: Float, out: FloatArray) {
        out[0] = carM[0] * x + carM[8] * z + carM[12]; out[1] = y; out[2] = carM[2] * x + carM[10] * z + carM[14]
    }

    private fun renderMirror(f: SceneFrame, m: Mirror) {
        carMatrix(f, 0, carM)
        val eye = FloatArray(3); val tgt = FloatArray(3)
        val sp = m.spec
        // Ko'zgu kamerasi: ko'zgu joyidan orqaga (salon ko'zgusi — tom ostidan, yon ko'zgular — tashqariga biroz).
        if (m.out == 0f) { local(0f, 1.24f, 0.2f, eye); local(0f, 1.05f, 30f, tgt) }
        else { local(sp[0], sp[1], sp[2] + 0.05f, eye); local(sp[0] + m.out, sp[1] - 0.25f, 30f, tgt) }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, m.fbo)
        GLES30.glViewport(0, 0, m.w, m.h)
        Matrix.perspectiveM(mProj, 0, m.fov, m.w.toFloat() / m.h, 0.3f, 400f)
        Matrix.setLookAtM(mView, 0, eye[0], eye[1], eye[2], tgt[0], tgt[1], tgt[2], 0f, 1f, 0f)
        Matrix.multiplyMM(mVp, 0, mProj, 0, mView, 0)
        Matrix.invertM(mInv, 0, mVp, 0)
        scenePass(f, mVp, mInv, eye, tgt, 230f, includePlayer = m.out != 0f)
        m.ready = true
    }

    /** Kabina: ichki qism, rul, markaziy ekran va ko'zgular (asosiy kamera bilan). */
    private fun drawCockpit(f: SceneFrame) {
        carMatrix(f, 0, carM)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)   // kabina har doim shahar ustida (devor ichiga kirib ketmasin)
        worldUniforms(f, vp, f.eye)
        GLES30.glUniform1f(uni(world, "uHead"), 0f)
        GLES30.glUniform3f(uni(world, "uBody"), f.cars[3], f.cars[4], f.cars[5])
        GLES30.glUniformMatrix4fv(uni(world, "uModel"), 1, false, carM, 0)
        draw(interiorVbo, interiorCount)
        // Rul: ustun ustida, haydovchiga qaragan, rul burchagiga buriladi.
        val wpos = CockpitMesh.WHEEL
        Matrix.translateM(tmp, 0, carM, 0, wpos[0], wpos[1], wpos[2])
        Matrix.rotateM(tmp, 0, -24f, 1f, 0f, 0f)
        Matrix.rotateM(tmp, 0, -f.steer * 160f, 0f, 0f, 1f)
        GLES30.glUniformMatrix4fv(uni(world, "uModel"), 1, false, tmp, 0)
        draw(wheelVbo, wheelCount)
        // Teksturali to'rtburchaklar
        GLES30.glUseProgram(tex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uni(tex, "uTex"), 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12)
        GLES30.glDisableVertexAttribArray(2); GLES30.glDisableVertexAttribArray(3)
        // Markaziy ekran (xarita va tezlik)
        val bmp = screenBitmap
        val ver = screenVersion
        if (bmp != null && ver != screenTexVersion && !bmp.isRecycled) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, screenTex)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            screenTexVersion = ver
        }
        // Markaziy ekran: qora ramka, ichida xarita va tezlik (ekran yoqilmaguncha qora).
        val sc = CockpitMesh.SCREEN
        quad(sc[0], sc[1], sc[2], sc[3] + 0.024f, sc[4] + 0.024f, 0f, -sc[5], 0, solid = SOLID_DARK)
        if (screenTexVersion >= 0) quad(sc[0], sc[1], sc[2] + 0.003f, sc[3], sc[4], 0f, -sc[5], screenTex, bright = 0.55f + 0.45f * (1f - night * 0.5f))
        // Ko'zgular: korpus (yon ko'zgular kuzov rangida), ramka va aks (gorizontal aylantirilgan).
        body[0] = f.cars[3] * 0.85f; body[1] = f.cars[4] * 0.85f; body[2] = f.cars[5] * 0.85f
        for (m in mirrors) {
            val sp = m.spec
            if (m.out != 0f) quad(sp[0], sp[1], sp[2] - 0.03f, sp[3] + 0.05f, sp[4] + 0.05f, sp[5], 0f, 0, solid = body)
            quad(sp[0], sp[1], sp[2] - 0.004f, sp[3] + 0.018f, sp[4] + 0.018f, sp[5], 0f, 0, solid = SOLID_DARK)
            if (m.ready) quad(sp[0], sp[1], sp[2], sp[3], sp[4], sp[5], 0f, m.tex, flip = true, flipV = true, bright = 0.92f)
        }
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private val body = floatArrayOf(0f, 0f, 0f, 1f)

    private fun quad(x: Float, y: Float, z: Float, qw: Float, qh: Float, yawDeg: Float, tiltDeg: Float, texId: Int, flip: Boolean = false, flipV: Boolean = false, bright: Float = 1f, solid: FloatArray? = null) {
        Matrix.translateM(tmp, 0, carM, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(tmp, 0, yawDeg, 0f, 1f, 0f)
        if (tiltDeg != 0f) Matrix.rotateM(tmp, 0, tiltDeg, 1f, 0f, 0f)
        Matrix.scaleM(tmp2, 0, tmp, 0, qw, qh, 1f)
        Matrix.multiplyMM(mvp, 0, vp, 0, tmp2, 0)
        GLES30.glUniformMatrix4fv(uni(tex, "uMVP"), 1, false, mvp, 0)
        GLES30.glUniform1f(uni(tex, "uFlip"), if (flip) 1f else 0f)
        GLES30.glUniform1f(uni(tex, "uFlipV"), if (flipV) 1f else 0f)
        GLES30.glUniform1f(uni(tex, "uBright"), bright)
        if (solid != null) GLES30.glUniform4f(uni(tex, "uSolid"), solid[0], solid[1], solid[2], 1f) else GLES30.glUniform4f(uni(tex, "uSolid"), 0f, 0f, 0f, 0f)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (solid != null) screenTex else texId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    private fun genTex(): Int {
        val t = IntArray(1); GLES30.glGenTextures(1, t, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return t[0]
    }

    private fun createMirror(m: Mirror) {
        m.tex = genTex()
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, m.w, m.h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        val rb = IntArray(1); GLES30.glGenRenderbuffers(1, rb, 0); m.depth = rb[0]
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, m.depth)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, m.w, m.h)
        val fb = IntArray(1); GLES30.glGenFramebuffers(1, fb, 0); m.fbo = fb[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, m.fbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, m.tex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, m.depth)
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) m.fbo = 0
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0)
    }

    private fun draw(vbo: Int, count: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_B, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_BYTE, true, STRIDE_B, 12)
        GLES30.glEnableVertexAttribArray(2); GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STRIDE_B, 16)
        GLES30.glEnableVertexAttribArray(3); GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, STRIDE_B, 20)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, count)
    }

    private fun manageChunks(cx: Float, cz: Float) {
        // Tayyorlarini yuklash (kadrga 2 ta)
        var up = 0
        while (up < 2) {
            val (k, buf) = ready.poll() ?: break
            pending.remove(k)
            if (buf.capacity() == 0) continue
            gpu[k] = Gpu(upload(buf), buf.capacity() / STRIDE_B, (k shr 32).toInt(), k.toInt())
            up++
        }
        // So'rash: yaqindan uzoqqa
        val r = ((viewDist + 100f) / CityMesh.CHUNK).toInt() + 1
        val c0x = CityMesh.chunkOf(cx); val c0z = CityMesh.chunkOf(cz)
        val want = ArrayList<Triple<Float, Int, Int>>()
        for (dz in -r..r) for (dx in -r..r) {
            val x = c0x + dx; val z = c0z + dz
            val d = hypot((x + 0.5f) * CityMesh.CHUNK - cx, (z + 0.5f) * CityMesh.CHUNK - cz)
            if (d > viewDist + 150f) continue
            val k = key(x, z)
            if (gpu.containsKey(k) || pending.contains(k)) continue
            if ((x + 1) * CityMesh.CHUNK < city.minX - 200 || x * CityMesh.CHUNK > city.maxX + 200 || (z + 1) * CityMesh.CHUNK < city.minZ - 200 || z * CityMesh.CHUNK > city.maxZ + 200) continue
            want += Triple(d, x, z)
        }
        want.sortBy { it.first }
        for ((_, x, z) in want.take(4)) {
            val k = key(x, z)
            if (pending.size > 6) break
            pending += k
            builder.execute {
                val buf = try { pack(CityMesh.build(city, x, z)) } catch (e: Throwable) { ByteBuffer.allocateDirect(0) }
                ready += k to buf
            }
        }
        // Uzoqlarini bo'shatish
        val it = gpu.entries.iterator()
        while (it.hasNext()) {
            val e = it.next(); val c = e.value
            val d = hypot((c.cx + 0.5f) * CityMesh.CHUNK - cx, (c.cz + 0.5f) * CityMesh.CHUNK - cz)
            if (d > viewDist + 450f) { GLES30.glDeleteBuffers(1, intArrayOf(c.vbo), 0); it.remove() }
        }
    }

    private fun upload(b: ByteBuffer): Int {
        val id = IntArray(1); GLES30.glGenBuffers(1, id, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id[0])
        b.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, b.capacity(), b, GLES30.GL_STATIC_DRAW)
        return id[0]
    }

    private fun link(vs: String, fs: String): Int {
        fun sh(type: Int, src: String) = GLES30.glCreateShader(type).also {
            GLES30.glShaderSource(it, src); GLES30.glCompileShader(it)
            val ok = IntArray(1); GLES30.glGetShaderiv(it, GLES30.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) android.util.Log.e("CarRenderer", GLES30.glGetShaderInfoLog(it))
        }
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, sh(GLES30.GL_VERTEX_SHADER, vs)); GLES30.glAttachShader(p, sh(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glLinkProgram(p)
        return p
    }

    fun release() { builder.shutdownNow() }

    companion object {
        /** pos 3f (12) + normal·mat 4 bayt + rang 4 bayt + uv 2f (8) = 28 bayt. */
        const val STRIDE_B = 28
        /** Rig qismlari: bosh va soch (shar), qolgani kub. */
        val HEAD = uz.m1.v5.kernel.konter.Rig.Part.HEAD.ordinal
        val HAIR = uz.m1.v5.kernel.konter.Rig.Part.HELMET.ordinal
        private val SOLID_DARK = floatArrayOf(0.035f, 0.037f, 0.042f, 1f)

        fun pack(m: MeshData): ByteBuffer {
            val n = m.vertexCount
            val b = ByteBuffer.allocateDirect(n * STRIDE_B).order(ByteOrder.nativeOrder())
            val a = m.v
            fun sb(v: Float) = (v.coerceIn(-1f, 1f) * 127f).toInt().toByte()
            fun ub(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
            for (i in 0 until n) {
                val o = i * MeshData.STRIDE
                b.putFloat(a[o]); b.putFloat(a[o + 1]); b.putFloat(a[o + 2])
                b.put(sb(a[o + 3])); b.put(sb(a[o + 4])); b.put(sb(a[o + 5])); b.put(a[o + 11].toInt().toByte())
                val mat = a[o + 11].toInt()
                b.put(ub(a[o + 6])); b.put(ub(a[o + 7]))
                if (mat == 1) { b.put(ub(a[o + 6])); b.put(ub(a[o + 8] / 4f)) } else { b.put(ub(a[o + 8])); b.put(ub(1f)) }
                b.putFloat(a[o + 9]); b.putFloat(a[o + 10])
            }
            b.position(0)
            return b
        }
    }
}

package uz.m1.v5.tennis

import android.content.Context
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/**
 * Virtual sport zali uchun GL ko'rinish (kaft va barmoq rejimlari, tomoshabin). OpenGL ES 3.0, imkon bo'lsa 4× MSAA —
 * stol chiziqlari va to'r qirralari tishsiz. Kamera [TScene.fixedView] dan, proyeksiya ekran nisbatidan.
 */
class TennisSurface(ctx: Context, private val gl: uz.m1.v5.konter.ArOverlay) : GLSurfaceView(ctx) {
    /** Vertikal ko'rish burchagi (daraja). */
    @Volatile var fovY = 66f
    /** Kenglik / balandlik — kamera masofasini hisoblash uchun (asosiy oqim o'qiydi). */
    @Volatile var aspect = 0.5f; private set
    private val proj = FloatArray(16)

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(Msaa())
        preserveEGLContextOnPause = true
        setRenderer(object : Renderer {
            override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) = gl.onSurfaceCreated()
            override fun onSurfaceChanged(g: GL10?, w: Int, h: Int) {
                aspect = w.toFloat() / h.coerceAtLeast(1)
                gl.onSurfaceChanged(w, h)
            }
            override fun onDrawFrame(g: GL10?) {
                Matrix.perspectiveM(proj, 0, fovY, aspect, 0.05f, 60f)
                gl.draw(null, proj)
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    /** 4× MSAA, bo'lmasa oddiy RGBA8 + chuqurlik 16. */
    private class Msaa : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val es3 = 0x40 // EGL_OPENGL_ES3_BIT_KHR
            fun pick(samples: Int): EGLConfig? {
                val attrs = if (samples > 0) intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                    EGL10.EGL_RENDERABLE_TYPE, es3, EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE,
                ) else intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                    EGL10.EGL_RENDERABLE_TYPE, es3, EGL10.EGL_NONE,
                )
                val n = IntArray(1)
                val out = arrayOfNulls<EGLConfig>(1)
                return if (egl.eglChooseConfig(display, attrs, out, 1, n) && n[0] > 0) out[0] else null
            }
            return pick(4) ?: pick(0) ?: throw IllegalStateException("EGL config yo'q")
        }
    }
}

package uz.m1.v5.konter

import android.graphics.Bitmap
import android.view.View
import uz.m1.v5.kernel.Vec3
import uz.m1.v5.kernel.konter.Axes

/** Bitta kadrda kamera holati: o'qlar va real joy (metr, +Y yuqori). */
class PoseSample {
    @Volatile var axes: Axes = Axes(Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), Vec3(0f, 0f, 1f))
    @Volatile var real: Vec3 = Vec3.ZERO
    @Volatile var ok = false
    /** Kadr vaqti (ns): yangi joy kelganini bilish uchun (kamera 30 Hz, ekran 60 Hz). */
    @Volatile var stamp = 0L
}

/** Tasvirdagi normallashgan nuqta (tik holatdagi bitmap) → ekran pikseli. */
fun interface ImageMapper { fun map(u: Float, v: Float, out: FloatArray) }

/** ARCore kadrining o'zida (kamera fonidan keyin) chiziladigan 3D qatlam: Konter, tennis. */
interface ArOverlay {
    var envLight: Float
    fun onSurfaceCreated()
    fun onSurfaceChanged(width: Int, height: Int)
    /** ARCore chuqurligi (millimetr, DEPTH16) — haqiqiy narsalar to'sishi uchun; kerak bo'lmasa e'tiborsiz. */
    fun uploadDepth(dw: Int, dh: Int, buf: java.nio.ByteBuffer, rowStride: Int, a: FloatArray, b: FloatArray) {}
    fun draw(axes: Axes?, proj: FloatArray)
}

/**
 * Konter uchun kamera manbasi: ARCore (haqiqiy yurish, 6 erkinlik darajasi) yoki sensorlar (giroskop + qadam).
 */
interface KonterBackend {
    val name: String
    val view: View
    /** Ko'z balandligi real o'lchanadimi (cho'kish ham sezildi). */
    val realEye: Boolean
    val pose: PoseSample
    var status: String
    /** Odamlarni topish uchun kichik kadr (har ~150 ms). Asosiy oqimda emas. */
    var onBitmap: ((Bitmap, ImageMapper) -> Unit)?
    /** Kadr olish oralig'i (ms) va kadrning uzun tomoni (px). Futbolda tezroq va kichikroq. */
    var grabMs: Long
    var grabSide: Int
    /** Topilgan pol balandligi (real dunyo Y), topilmagan bo'lsa null. */
    val floorY: Float? get() = null
    fun projection(w: Int, h: Int): FloatArray
    /** Optik nishon (snayper): kamera tasviri va o'yin dunyosi birga kattalashadi. */
    fun setZoom(z: Float) {}
    fun resume()
    fun pause()
    fun release()
}

package uz.m1.core

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 3D skaner: kamera chuqurligi (ARCore Depth) va telefon joylashuvidan haqiqiy buyum yoki xonaning rangli nuqtalar buluti.
 * Har kadrdan siyrak to'r olinadi, bir xil 1,5 sm katakka tushgan nuqtalar birlashadi (rang o'rtachalanadi).
 * Natija PLY faylga yoziladi: uni boshqa 3D dasturlar ochadi. Hammasi telefonda, internetsiz.
 */
class Scan(private val cell: Float = .015f, val max: Int = 80_000) {
    private val index = HashMap<Long, Int>()
    private var xs = FloatArray(1024); private var ys = FloatArray(1024); private var zs = FloatArray(1024)
    private var rs = IntArray(1024); private var gs = IntArray(1024); private var bs = IntArray(1024); private var ns = IntArray(1024)
    var count = 0; private set
    /** Qamrab olingan hajm markazi (ko'rish uchun). */
    val center: Vec3 get() { if (count == 0) return ZERO; var x = 0f; var y = 0f; var z = 0f; for (i in 0 until count) { x += xs[i]; y += ys[i]; z += zs[i] }; return Vec3(x / count, y / count, z / count) }

    private fun key(p: Vec3): Long { val a = floor(p.x / cell).toLong() + 1_000_000; val b = floor(p.y / cell).toLong() + 1_000_000; val c = floor(p.z / cell).toLong() + 1_000_000; return (a shl 42) or (b shl 21) or c }
    private fun grow() { val n = xs.size * 2; xs = xs.copyOf(n); ys = ys.copyOf(n); zs = zs.copyOf(n); rs = rs.copyOf(n); gs = gs.copyOf(n); bs = bs.copyOf(n); ns = ns.copyOf(n) }

    /** Nuqta qo'shadi; o'sha katakda bor bo'lsa, joyi va rangi o'rtachalanadi. */
    fun add(p: Vec3, rgb: Int): Boolean {
        val k = key(p); val i = index[k]
        if (i != null) { val n = ns[i]; if (n < 30) { xs[i] = (xs[i] * n + p.x) / (n + 1); ys[i] = (ys[i] * n + p.y) / (n + 1); zs[i] = (zs[i] * n + p.z) / (n + 1); rs[i] += rgb shr 16 and 255; gs[i] += rgb shr 8 and 255; bs[i] += rgb and 255; ns[i] = n + 1 }; return false }
        if (count >= max) return false
        if (count == xs.size) grow()
        xs[count] = p.x; ys[count] = p.y; zs[count] = p.z; rs[count] = rgb shr 16 and 255; gs[count] = rgb shr 8 and 255; bs[count] = rgb and 255; ns[count] = 1
        index[k] = count++; return true
    }

    /**
     * Bitta kadr: [fp] — fokus masofasi kadr eniga nisbatan, [aspect] — en/bo'y, [depth] (u, v) → metr, [color] (u, v) → RGB.
     * Kamera −z tomonga qaraydi (ARCore). Qaytaradi: yangi qo'shilgan nuqtalar soni.
     */
    fun capture(camera: Pose, fp: Float, aspect: Float, depth: (Float, Float) -> Float?, color: (Float, Float) -> Int, cols: Int = 64): Int {
        val rows = (cols / aspect).roundToInt().coerceAtLeast(1); var added = 0
        for (r in 0 until rows) for (c in 0 until cols) {
            val u = (c + .5f) / cols; val v = (r + .5f) / rows; val d = depth(u, v) ?: continue
            if (d < .15f || d > 4f) continue
            val p = camera.apply(Vec3((u - .5f) / fp * d, -(v - .5f) / (fp * aspect) * d, -d))
            if (add(p, color(u, v))) added++
        }
        return added
    }

    fun point(i: Int) = Vec3(xs[i], ys[i], zs[i])
    fun color(i: Int): Int { val n = ns[i].coerceAtLeast(1); return (rs[i] / n shl 16) or (gs[i] / n shl 8) or (bs[i] / n) }
    fun clear() { index.clear(); count = 0 }

    /** ASCII PLY: istalgan 3D dastur (Blender, MeshLab, onlayn ko'ruvchilar) ochadi. */
    fun ply(): String {
        val s = StringBuilder("ply\nformat ascii 1.0\ncomment 3D M1 skaner\nelement vertex $count\nproperty float x\nproperty float y\nproperty float z\nproperty uchar red\nproperty uchar green\nproperty uchar blue\nend_header\n")
        for (i in 0 until count) { val c = color(i); s.append("%.4f %.4f %.4f %d %d %d\n".format(java.util.Locale.US, xs[i], ys[i], zs[i], c shr 16 and 255, c shr 8 and 255, c and 255)) }
        return s.toString()
    }
}

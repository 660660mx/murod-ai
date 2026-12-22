package uz.m1.v5.kernel.companion

import uz.m1.v5.kernel.MiniJson
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Yuz belgisi: 150×150 tekislangan yuz suratidan 128 ta son (ResNet-29).
 *
 * Og'irliklar: dlib "face recognition resnet v1" (CC0), face-api.js porti (MIT) — `assets/face/`.
 * Bir odamning ikki surati orasidagi Evklid masofasi odatda 0.6 dan kichik, boshqa odamlarniki katta.
 *
 * Toza Kotlin, Android'siz. Hisob: ≈300 mln ko'paytirish; telefonda fon oqimida bir yuz uchun
 * taxminan 0.2–0.8 s. Shuning uchun har kadrda emas, sifatli kadr kelganda (≈1–2 s da bir) ishlatiladi.
 * Arxitektura face-api.js `FaceRecognitionNet` bilan aynan bir xil (tfjs natijasi bilan solishtirib sinalgan).
 */
class FaceNet private constructor(private val layers: Map<String, Conv>, private val fc: FloatArray) {

    /** Bitta konvolyutsiya: filtr [ky][kx][ci][co] (masshtab ichiga qo'shilgan) va umumiy siljish. */
    class Conv(val k: Int, val ci: Int, val co: Int, val w: FloatArray, val b: FloatArray)

    /** Oraliq tensor: [h][w][c]. */
    private class T(val h: Int, val w: Int, val c: Int, val d: FloatArray = FloatArray(h * w * c))

    /**
     * @param rgb 150*150*3 son, qatorma-qator, har piksel R,G,B (0..255).
     * @param pool bo'lsa — qatorlar shu oqimlarga bo'lib hisoblanadi (tezroq).
     */
    fun embed(rgb: FloatArray, pool: ExecutorService? = null, threads: Int = 1): FloatArray {
        require(rgb.size == SIZE * SIZE * 3) { "Kirish 150×150×3 bo'lishi kerak" }
        val x = T(SIZE, SIZE, 3)
        for (i in 0 until SIZE * SIZE) {
            x.d[i * 3] = (rgb[i * 3] - MEAN_R) / 255f
            x.d[i * 3 + 1] = (rgb[i * 3 + 1] - MEAN_G) / 255f
            x.d[i * 3 + 2] = (rgb[i * 3 + 2] - MEAN_B) / 255f
        }
        val run = Runner(pool, threads)
        var o = run.conv(x, conv("conv32_down"), 2, same = false, relu = true)
        o = maxPool3s2(o)
        for (n in listOf("conv32_1", "conv32_2", "conv32_3")) o = residual(run, o, n)
        o = residualDown(run, o, "conv64_down")
        for (n in listOf("conv64_1", "conv64_2", "conv64_3")) o = residual(run, o, n)
        o = residualDown(run, o, "conv128_down")
        for (n in listOf("conv128_1", "conv128_2")) o = residual(run, o, n)
        o = residualDown(run, o, "conv256_down")
        for (n in listOf("conv256_1", "conv256_2")) o = residual(run, o, n)
        o = residualDown(run, o, "conv256_down_out")
        // O'rtacha (global average) va to'liq ulangan qatlam 256 → 128.
        val avg = FloatArray(o.c)
        val n = o.h * o.w
        for (p in 0 until n) for (c in 0 until o.c) avg[c] += o.d[p * o.c + c]
        for (c in 0 until o.c) avg[c] /= n
        val out = FloatArray(DIM)
        for (i in 0 until o.c) { val v = avg[i]; if (v == 0f) continue; val base = i * DIM; for (j in 0 until DIM) out[j] += v * fc[base + j] }
        return out
    }

    private fun conv(name: String) = layers[name] ?: error("Qatlam yo'q: $name")

    private fun residual(run: Runner, x: T, name: String): T {
        var o = run.conv(x, conv("$name/conv1"), 1, same = true, relu = true)
        o = run.conv(o, conv("$name/conv2"), 1, same = true, relu = false)
        for (i in o.d.indices) { val v = o.d[i] + x.d[i]; o.d[i] = if (v > 0f) v else 0f }
        return o
    }

    private fun residualDown(run: Runner, x: T, name: String): T {
        var o = run.conv(x, conv("$name/conv1"), 2, same = false, relu = true)
        o = run.conv(o, conv("$name/conv2"), 1, same = true, relu = false)
        val ph = x.h / 2; val pw = x.w / 2
        // face-api.js: o'lcham bir kam bo'lsa, oxiriga nol qator va ustun qo'shiladi.
        if (o.h != ph || o.w != pw) {
            val g = T(ph, pw, o.c)
            for (y in 0 until minOf(o.h, ph)) for (xx in 0 until minOf(o.w, pw)) {
                System.arraycopy(o.d, (y * o.w + xx) * o.c, g.d, (y * pw + xx) * o.c, o.c)
            }
            o = g
        }
        // 2×2 o'rtacha (valid), kanallar nol bilan to'ldiriladi.
        for (y in 0 until ph) for (xx in 0 until pw) {
            val ob = (y * pw + xx) * o.c
            val a = ((2 * y) * x.w + 2 * xx) * x.c
            val b = a + x.c
            val c = ((2 * y + 1) * x.w + 2 * xx) * x.c
            val d = c + x.c
            for (ch in 0 until o.c) {
                val pooled = if (ch < x.c) (x.d[a + ch] + x.d[b + ch] + x.d[c + ch] + x.d[d + ch]) * 0.25f else 0f
                val v = o.d[ob + ch] + pooled
                o.d[ob + ch] = if (v > 0f) v else 0f
            }
        }
        return o
    }

    private fun maxPool3s2(x: T): T {
        val oh = (x.h - 3) / 2 + 1; val ow = (x.w - 3) / 2 + 1
        val o = T(oh, ow, x.c)
        for (y in 0 until oh) for (xx in 0 until ow) {
            val ob = (y * ow + xx) * x.c
            for (ch in 0 until x.c) {
                var m = -Float.MAX_VALUE
                for (ky in 0 until 3) for (kx in 0 until 3) m = max(m, x.d[((2 * y + ky) * x.w + 2 * xx + kx) * x.c + ch])
                o.d[ob + ch] = m
            }
        }
        return o
    }

    /** Konvolyutsiyani bir yoki bir necha oqimda hisoblash (chiqish qatorlari bo'linadi). */
    private class Runner(val pool: ExecutorService?, val threads: Int) {
        fun conv(x: T, l: Conv, stride: Int, same: Boolean, relu: Boolean): T {
            val pad = if (same) (l.k - 1) / 2 else 0
            val oh = if (same) x.h else (x.h - l.k) / stride + 1
            val ow = if (same) x.w else (x.w - l.k) / stride + 1
            val o = T(oh, ow, l.co)
            if (pool == null || threads <= 1 || oh < 4) {
                rows(x, l, stride, pad, o, 0, oh, relu)
            } else {
                val n = minOf(threads, oh)
                val tasks = (0 until n).map { t ->
                    val a = oh * t / n; val b = oh * (t + 1) / n
                    Callable { rows(x, l, stride, pad, o, a, b, relu) }
                }
                pool.invokeAll(tasks).forEach { it.get() }
            }
            return o
        }

        private fun rows(x: T, l: Conv, s: Int, pad: Int, o: T, y0: Int, y1: Int, relu: Boolean) {
            val co = l.co; val ci = l.ci; val k = l.k
            val w = l.w; val xd = x.d; val od = o.d
            for (oy in y0 until y1) for (ox in 0 until o.w) {
                val ob = (oy * o.w + ox) * co
                System.arraycopy(l.b, 0, od, ob, co)
                for (ky in 0 until k) {
                    val iy = oy * s + ky - pad
                    if (iy < 0 || iy >= x.h) continue
                    for (kx in 0 until k) {
                        val ix = ox * s + kx - pad
                        if (ix < 0 || ix >= x.w) continue
                        val xb = (iy * x.w + ix) * ci
                        val wb = (ky * k + kx) * ci * co
                        for (c in 0 until ci) {
                            val v = xd[xb + c]
                            if (v == 0f) continue // ReLU'dan keyin yarmi nol: tejaladi
                            var wo = wb + c * co
                            var oo = ob
                            val end = ob + co
                            while (oo < end) { od[oo] += v * w[wo]; oo++; wo++ }
                        }
                    }
                }
                if (relu) for (j in ob until ob + co) if (od[j] < 0f) od[j] = 0f
            }
        }
    }

    companion object {
        const val SIZE = 150
        const val DIM = 128
        /** dlib tavsiyasi: bir odam < 0.6. */
        const val SAME_PERSON = 0.6f
        private const val MEAN_R = 122.782f
        private const val MEAN_G = 117.001f
        private const val MEAN_B = 104.298f

        /** tfjs og'irliklar manifesti (JSON) va .bin fayl baytlaridan yuklash. */
        fun load(manifest: String, bin: ByteArray): FaceNet {
            val groups = MiniJson.arr(MiniJson.parse(manifest)) ?: error("Manifest noto'g'ri")
            val raw = HashMap<String, Pair<IntArray, FloatArray>>()
            var off = 0
            for (g in groups) {
                for (wv in MiniJson.arr(MiniJson.obj(g)?.get("weights")).orEmpty()) {
                    val w = MiniJson.obj(wv) ?: continue
                    val name = MiniJson.str(w["name"]) ?: continue
                    val shape = MiniJson.arr(w["shape"]).orEmpty().map { MiniJson.num(it)!!.toInt() }.toIntArray()
                    val count = shape.fold(1) { a, b -> a * b }
                    val q = MiniJson.obj(w["quantization"])
                    val data = FloatArray(count)
                    if (q != null && MiniJson.str(q["dtype"]) == "uint8") {
                        val scale = MiniJson.num(q["scale"])!!.toFloat(); val min = MiniJson.num(q["min"])!!.toFloat()
                        for (i in 0 until count) data[i] = (bin[off + i].toInt() and 0xFF) * scale + min
                        off += count
                    } else {
                        for (i in 0 until count) {
                            val b = off + i * 4
                            val bits = (bin[b].toInt() and 0xFF) or ((bin[b + 1].toInt() and 0xFF) shl 8) or
                                ((bin[b + 2].toInt() and 0xFF) shl 16) or ((bin[b + 3].toInt() and 0xFF) shl 24)
                            data[i] = java.lang.Float.intBitsToFloat(bits)
                        }
                        off += count * 4
                    }
                    raw[name] = shape to data
                }
            }
            require(off == bin.size) { "Og'irlik fayli hajmi mos emas: $off ≠ ${bin.size}" }
            val layers = HashMap<String, Conv>()
            for ((name, v) in raw) {
                if (!name.endsWith("/conv/filters")) continue
                val p = name.removeSuffix("/conv/filters")
                val (shape, f) = v
                val k = shape[0]; val ci = shape[2]; val co = shape[3]
                val bias = raw["$p/conv/bias"]!!.second
                val sw = raw["$p/scale/weights"]!!.second
                val sb = raw["$p/scale/biases"]!!.second
                // (conv + bias)·s + b  =  conv·s + (bias·s + b): masshtab filtrga qo'shiladi.
                for (i in f.indices) f[i] *= sw[i % co]
                val b = FloatArray(co) { bias[it] * sw[it] + sb[it] }
                layers[p] = Conv(k, ci, co, f, b)
            }
            val fc = raw["fc"]?.second ?: error("fc yo'q")
            return FaceNet(layers, fc)
        }

        fun distance(a: FloatArray, b: FloatArray): Float {
            var s = 0f
            for (i in a.indices) { val d = a[i] - b[i]; s += d * d }
            return sqrt(s)
        }
    }
}

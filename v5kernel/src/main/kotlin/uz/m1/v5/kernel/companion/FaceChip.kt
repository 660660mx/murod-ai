package uz.m1.v5.kernel.companion

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Yuzni [FaceNet] uchun tekislash: 5 nuqta (ikki ko'z burchaklari va burun osti) dlib andozasidagi joyiga
 * o'xshashlik almashtirishi (burish + masshtab + siljish) bilan olib kelinadi va 150×150 surat kesiladi.
 * Bosh qiyshaygan, yaqin yoki uzoq turgan bo'lsa ham surat bir xil ko'rinishda chiqadi.
 *
 * Kadr ko'zgudagidek aks ettirilgan bo'lsa (ba'zi old kameralar), bu aniqlanadi va to'g'rilanadi.
 */
object FaceChip {
    /** MediaPipe yuz to'ri: chap ko'z tashqi, ichki; o'ng ko'z tashqi, ichki; burun osti. */
    val MESH5 = intArrayOf(263, 362, 33, 133, 2)
    /** 68 nuqtali (dlib/face-api) belgilar uchun aynan shu 5 nuqta. */
    val LM68_5 = intArrayOf(45, 42, 36, 39, 33)

    /** dlib `get_face_chip_details` 5 nuqtali andozasi (0..1, yuz kengligi va bo'yiga nisbatan). */
    private val TEMPLATE = floatArrayOf(
        0.8595674595992f, 0.2134981538014f,
        0.6460604764104f, 0.2289674387677f,
        0.1205750620789f, 0.2137274526848f,
        0.3340850613712f, 0.2290642403242f,
        0.4901123135679f, 0.6277975316475f,
    )

    class Chip(
        /** size*size*3, R,G,B 0..255. */
        val rgb: FloatArray,
        /** Ko'zlar orasidagi masofa asl kadrda (piksel): kichik bo'lsa yuz uzoqda, aniqlik pasayadi. */
        val eyePx: Float,
        /** Boshning yonga burilishi taxmini: 0 — to'g'ri qaragan, ±0.3 dan katta — yonboshdan. */
        val yaw: Float,
        /** Boshning yuqori-pastga egilishi taxmini: 0 — to'g'ri. */
        val pitch: Float,
        /** Bosh qiyshayishi (radian). */
        val roll: Float,
        /** Tiniqlik (Laplas dispersiyasi, 0..): xira suratda kichik. */
        val sharpness: Float,
        /** O'rtacha yorug'lik 0..255. */
        val brightness: Float,
        val mirrored: Boolean,
    ) {
        /** Tanish uchun yaroqlimi: yuz yetarli katta, to'g'ri qaragan, tiniq va yorug'. */
        fun good(): Boolean = eyePx >= 28f && abs(yaw) < 0.28f && abs(pitch) < 0.3f &&
            sharpness >= 12f && brightness in 45f..225f
        fun why(): String? = when {
            eyePx < 28f -> "Yaqinroq keling"
            abs(yaw) >= 0.28f -> "Kameraga to'g'ri qarang"
            abs(pitch) >= 0.3f -> "Boshingizni to'g'ri tuting"
            brightness < 45f -> "Juda qorong'i"
            brightness > 225f -> "Juda yorug'"
            sharpness < 12f -> "Surat xira, qimirlamang"
            else -> null
        }
    }

    /**
     * @param px kadr piksellari (ARGB), qatorma-qator, [w]×[h].
     * @param pts 5 nuqta piksel koordinatalarida: x0,y0,…,x4,y4 ([MESH5] tartibida).
     */
    fun extract(px: IntArray, w: Int, h: Int, pts: FloatArray, size: Int = FaceNet.SIZE, padding: Float = 0.25f): Chip? {
        if (pts.size < 10 || w < 8 || h < 8) return null
        val eyeL = mid(pts, 0, 1); val eyeR = mid(pts, 2, 3)
        val ex = eyeL[0] - eyeR[0]; val ey = eyeL[1] - eyeR[1]
        val eyePx = sqrt(ex * ex + ey * ey)
        if (eyePx < 4f) return null
        val cx = (eyeL[0] + eyeR[0]) / 2; val cy = (eyeL[1] + eyeR[1]) / 2
        val nx = pts[8] - cx; val ny = pts[9] - cy
        // Ko'z o'qi va burun yo'nalishi: oddiy (ko'zgusiz) kadrda vektor ko'paytmasi musbat.
        val mirrored = ex * ny - ey * nx < 0f
        // Andoza nuqtalari chip piksellarida.
        val to = FloatArray(10)
        for (i in 0 until 5) {
            var u = (padding + TEMPLATE[i * 2]) / (2 * padding + 1) * size
            val v = (padding + TEMPLATE[i * 2 + 1]) / (2 * padding + 1) * size
            if (mirrored) u = size - 1 - u
            to[i * 2] = u; to[i * 2 + 1] = v
        }
        // Eng kichik kvadratlar: chip (u,v) → kadr (x,y) = (a·u − b·v + tx, b·u + a·v + ty).
        var mu = 0f; var mv = 0f; var mx = 0f; var my = 0f
        for (i in 0 until 5) { mu += to[i * 2]; mv += to[i * 2 + 1]; mx += pts[i * 2]; my += pts[i * 2 + 1] }
        mu /= 5; mv /= 5; mx /= 5; my /= 5
        var num1 = 0f; var num2 = 0f; var den = 0f
        for (i in 0 until 5) {
            val u = to[i * 2] - mu; val v = to[i * 2 + 1] - mv
            val x = pts[i * 2] - mx; val y = pts[i * 2 + 1] - my
            num1 += u * x + v * y; num2 += u * y - v * x; den += u * u + v * v
        }
        if (den <= 0f) return null
        val a = num1 / den; val b = num2 / den
        val tx = mx - a * mu + b * mv; val ty = my - b * mu - a * mv
        val scale = sqrt(a * a + b * b)
        // Kichraytirishda tishli chiziqlar bo'lmasligi uchun piksel ichida bir nechta nuqta o'rtachasi.
        val sub = ceil(scale.toDouble()).toInt().coerceIn(1, 3)
        val rgb = FloatArray(size * size * 3)
        val tmp = FloatArray(3)
        for (j in 0 until size) for (i in 0 until size) {
            var r = 0f; var g = 0f; var bl = 0f
            for (sy in 0 until sub) for (sx in 0 until sub) {
                val uu0 = i + (sx + 0.5f) / sub - 0.5f
                val vv = j + (sy + 0.5f) / sub - 0.5f
                val uu = if (mirrored) size - 1 - uu0 else uu0
                val x = a * uu - b * vv + tx; val y = b * uu + a * vv + ty
                bilinear(px, w, h, x, y, tmp)
                r += tmp[0]; g += tmp[1]; bl += tmp[2]
            }
            val n = (sub * sub).toFloat()
            val o = (j * size + i) * 3
            rgb[o] = r / n; rgb[o + 1] = g / n; rgb[o + 2] = bl / n
        }
        // Burilish taxmini: burun ko'zlar o'rtasidan qancha yonga siljigan (ko'z masofasiga nisbatan).
        val along = (nx * ex + ny * ey) / (eyePx * eyePx)
        val yaw = if (mirrored) -along else along
        val down = abs(ex * ny - ey * nx) / (eyePx * eyePx)
        // Andozada burun osti ko'z o'rtasidan ≈0.83 ko'z masofasi pastda (ichki burchaklar o'rtasiga nisbatan).
        val pitch = down - PITCH_ZERO
        // Chip → kadr burilishi = boshning kadrdagi qiyshayishi; ko'zgu kadrda ishorasi teskari.
        val roll = atan2(b, a).let { if (mirrored) -it else it }
        return Chip(rgb, eyePx, yaw, pitch, roll, sharpness(rgb, size), brightness(rgb, size), mirrored)
    }

    private val PITCH_ZERO: Float = run {
        val lx = (TEMPLATE[0] + TEMPLATE[2]) / 2; val ly = (TEMPLATE[1] + TEMPLATE[3]) / 2
        val rx = (TEMPLATE[4] + TEMPLATE[6]) / 2; val ry = (TEMPLATE[5] + TEMPLATE[7]) / 2
        val ex = lx - rx; val ey = ly - ry
        val nx = TEMPLATE[8] - (lx + rx) / 2; val ny = TEMPLATE[9] - (ly + ry) / 2
        abs(ex * ny - ey * nx) / (ex * ex + ey * ey)
    }

    private fun mid(p: FloatArray, i: Int, j: Int) = floatArrayOf((p[i * 2] + p[j * 2]) / 2, (p[i * 2 + 1] + p[j * 2 + 1]) / 2)

    private fun bilinear(px: IntArray, w: Int, h: Int, x: Float, y: Float, out: FloatArray) {
        val xc = x.coerceIn(0f, (w - 1).toFloat()); val yc = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = xc.toInt(); val y0 = yc.toInt()
        val x1 = minOf(x0 + 1, w - 1); val y1 = minOf(y0 + 1, h - 1)
        val fx = xc - x0; val fy = yc - y0
        val p00 = px[y0 * w + x0]; val p10 = px[y0 * w + x1]; val p01 = px[y1 * w + x0]; val p11 = px[y1 * w + x1]
        for (c in 0 until 3) {
            val sh = 16 - c * 8
            val a = (p00 shr sh) and 0xFF; val b = (p10 shr sh) and 0xFF
            val cc = (p01 shr sh) and 0xFF; val d = (p11 shr sh) and 0xFF
            out[c] = (a + (b - a) * fx) * (1 - fy) + (cc + (d - cc) * fx) * fy
        }
    }

    private fun luma(rgb: FloatArray, i: Int) = 0.299f * rgb[i * 3] + 0.587f * rgb[i * 3 + 1] + 0.114f * rgb[i * 3 + 2]

    /** Yuz markazidagi Laplas dispersiyasi. */
    private fun sharpness(rgb: FloatArray, size: Int): Float {
        val a = size / 4; val b = size * 3 / 4
        var s = 0.0; var s2 = 0.0; var n = 0
        for (y in a until b) for (x in a until b) {
            val c = luma(rgb, y * size + x)
            val l = luma(rgb, (y - 1) * size + x) + luma(rgb, (y + 1) * size + x) + luma(rgb, y * size + x - 1) + luma(rgb, y * size + x + 1) - 4 * c
            s += l; s2 += l * l; n++
        }
        val m = s / n
        return (s2 / n - m * m).toFloat()
    }

    private fun brightness(rgb: FloatArray, size: Int): Float {
        val a = size / 4; val b = size * 3 / 4
        var s = 0f; var n = 0
        for (y in a until b) for (x in a until b) { s += luma(rgb, y * size + x); n++ }
        return s / n
    }
}

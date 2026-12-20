package uz.m1.v5.kernel

/**
 * Yuzning to'liq tahlili: qosh, ko'z, burun, yonoq, og'iz, jag', tish va til.
 * Qiymatlar 0..1 (yoki −1..1 yo'nalishlar uchun). Chap/o'ng — foydalanuvchining o'zinikiga nisbatan.
 *
 * Manba: MediaPipe yuz modeli 52 ta ifoda koeffitsienti (blendshape) beradi. Ularda til va tish yo'q,
 * shuning uchun bu ikkisi og'iz ichidagi piksellardan ([MouthPixels]) taxmin qilinadi.
 */
data class FaceDetail(
    val browUpLeft: Float, val browUpRight: Float, val browInnerUp: Float,
    val browDownLeft: Float, val browDownRight: Float,
    val blinkLeft: Float, val blinkRight: Float,
    val eyeWideLeft: Float, val eyeWideRight: Float,
    val squintLeft: Float, val squintRight: Float,
    val gazeX: Float, val gazeY: Float,
    val noseSneer: Float,
    val cheekPuff: Float,
    val jawOpen: Float, val jawSide: Float, val jawForward: Float,
    val smileLeft: Float, val smileRight: Float,
    val frown: Float, val pucker: Float, val funnel: Float,
    val lipsPressed: Float, val mouthSide: Float,
    val teethVisible: Float,
    val tongueOut: Float,
) {
    val smile get() = (smileLeft + smileRight) / 2f
    val blink get() = (blinkLeft + blinkRight) / 2f
}

object FaceDetailAnalysis {
    fun analyze(f: FaceObs): FaceDetail {
        val b = f.blend
        fun s(n: String) = b[n] ?: 0f
        // Model nomlari tasvir tomoniga qarab emas, odamning o'z chap/o'ngi bo'yicha ("Left" = odamning chapi).
        val gx = (s("eyeLookOutLeft") + s("eyeLookInRight") - s("eyeLookInLeft") - s("eyeLookOutRight")) / 2f
        val gy = (s("eyeLookUpLeft") + s("eyeLookUpRight") - s("eyeLookDownLeft") - s("eyeLookDownRight")) / 2f
        val jaw = s("jawOpen")
        val m = f.mouth
        // Tish: og'iz ochiq va ichida oqish piksellar ko'p; yoki keng tabassumda lab ko'tarilgan.
        val lipsApart = maxOf(jaw, (s("mouthUpperUpLeft") + s("mouthUpperUpRight") + s("mouthLowerDownLeft") + s("mouthLowerDownRight")) / 4f)
        val teeth = if (m != null) (m.teeth * 3f).coerceIn(0f, 1f) * smoothStep(0.06f, 0.2f, lipsApart)
            else smoothStep(0.25f, 0.55f, (lipsApart + (s("mouthSmileLeft") + s("mouthSmileRight")) / 4f))
        // Til: og'iz ochiq va ichi qizg'ish, yoki qizg'ish piksellar pastki labdan pastga chiqqan.
        val tongue = if (m == null) 0f
            else maxOf((m.tongue * 2.2f - 0.25f).coerceIn(0f, 1f) * smoothStep(0.1f, 0.3f, jaw), (m.below * 4f).coerceIn(0f, 1f))
        return FaceDetail(
            browUpLeft = s("browOuterUpLeft"), browUpRight = s("browOuterUpRight"), browInnerUp = s("browInnerUp"),
            browDownLeft = s("browDownLeft"), browDownRight = s("browDownRight"),
            blinkLeft = s("eyeBlinkLeft"), blinkRight = s("eyeBlinkRight"),
            eyeWideLeft = s("eyeWideLeft"), eyeWideRight = s("eyeWideRight"),
            squintLeft = s("eyeSquintLeft"), squintRight = s("eyeSquintRight"),
            gazeX = gx.coerceIn(-1f, 1f), gazeY = gy.coerceIn(-1f, 1f),
            noseSneer = (s("noseSneerLeft") + s("noseSneerRight")) / 2f,
            cheekPuff = s("cheekPuff"),
            jawOpen = jaw, jawSide = (s("jawLeft") - s("jawRight")).coerceIn(-1f, 1f), jawForward = s("jawForward"),
            smileLeft = s("mouthSmileLeft"), smileRight = s("mouthSmileRight"),
            frown = (s("mouthFrownLeft") + s("mouthFrownRight")) / 2f,
            pucker = s("mouthPucker"), funnel = s("mouthFunnel"),
            lipsPressed = (s("mouthPressLeft") + s("mouthPressRight")) / 2f,
            mouthSide = (s("mouthLeft") - s("mouthRight")).coerceIn(-1f, 1f),
            teethVisible = teeth,
            tongueOut = tongue,
        )
    }

    /** Og'iz ichki chegarasi (MediaPipe yuz to'ri indekslari, aylana bo'ylab). */
    val INNER_LIPS = intArrayOf(78, 191, 80, 81, 82, 13, 312, 311, 310, 415, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95)
    /** Pastki labning tashqi chegarasi (chapdan o'ngga) — til shu chiziqdan pastga chiqsa sezamiz. */
    val LOWER_LIP_OUTER = intArrayOf(61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291)

    /**
     * Og'iz ichi piksellarini tasniflaydi. [argb] — kadr piksellari ([w]×[h]), [mesh] — yuz to'ri (0..1, x,y juftlari).
     * Faqat og'izni o'rab turgan kichik to'rtburchak o'qiladi, shuning uchun arzon.
     */
    fun mouthPixels(argb: (Int, Int) -> Int, w: Int, h: Int, mesh: FloatArray): MouthPixels? {
        val n = INNER_LIPS.size
        if (mesh.size < 478 * 2) return null
        val px = FloatArray(n); val py = FloatArray(n)
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -1f; var y1 = -1f
        for (k in 0 until n) {
            px[k] = mesh[INNER_LIPS[k] * 2] * w; py[k] = mesh[INNER_LIPS[k] * 2 + 1] * h
            x0 = minOf(x0, px[k]); x1 = maxOf(x1, px[k]); y0 = minOf(y0, py[k]); y1 = maxOf(y1, py[k])
        }
        if (x1 - x0 < 4f || y1 - y0 < 2f) return MouthPixels(0f, 0f, 0f, 0f)
        // Teri rangi: og'iz chetidagi yonoqdan (mesh 205/425 — yonoq nuqtalari).
        val skin = argb(
            (mesh[205 * 2] * w).toInt().coerceIn(0, w - 1), (mesh[205 * 2 + 1] * h).toInt().coerceIn(0, h - 1))
        val skinL = luma(skin)
        var inside = 0; var teeth = 0; var tongue = 0; var dark = 0
        val step = maxOf(1, ((x1 - x0) / 24f).toInt())
        var y = y0.toInt()
        while (y <= y1.toInt()) {
            var x = x0.toInt()
            while (x <= x1.toInt()) {
                if (x in 0 until w && y in 0 until h && inPoly(x + 0.5f, y + 0.5f, px, py)) {
                    inside++
                    val c = argb(x, y)
                    val r = (c shr 16) and 255; val g = (c shr 8) and 255; val bl = c and 255
                    val l = luma(c)
                    val mx = maxOf(r, g, bl); val mn = minOf(r, g, bl)
                    val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx
                    when {
                        l < skinL * 0.35f -> dark++
                        sat < 0.28f && l > skinL * 0.85f -> teeth++
                        r > g * 1.35f && r > bl * 1.15f && l > skinL * 0.4f -> tongue++
                    }
                }
                x += step
            }
            y += step
        }
        // Pastki lab ostidagi tasma: til chiqarilganda bu yerda qizg'ish, labdan pastroq piksellar paydo bo'ladi.
        var belowN = 0; var belowRed = 0
        val lipH = (y1 - y0).coerceAtLeast(4f)
        for (k in 2 until LOWER_LIP_OUTER.size - 2) {
            val bx = (mesh[LOWER_LIP_OUTER[k] * 2] * w).toInt()
            val by = (mesh[LOWER_LIP_OUTER[k] * 2 + 1] * h)
            for (d in 1..3) {
                val yy = (by + lipH * 0.35f * d).toInt()
                if (bx !in 0 until w || yy !in 0 until h) continue
                belowN++
                val c = argb(bx, yy)
                val r = (c shr 16) and 255; val g = (c shr 8) and 255; val bl = c and 255
                val sr = (skin shr 16) and 255; val sg = (skin shr 8) and 255
                // Teridan sezilarli qizilroq.
                if (r > g * 1.45f && (r - g) > (sr - sg) * 1.6f + 12 && r > bl * 1.2f) belowRed++
            }
        }
        if (inside == 0) return MouthPixels(0f, 0f, 0f, if (belowN > 0) belowRed.toFloat() / belowN else 0f)
        return MouthPixels(teeth.toFloat() / inside, tongue.toFloat() / inside, dark.toFloat() / inside,
            if (belowN > 0) belowRed.toFloat() / belowN else 0f)
    }

    private fun luma(c: Int): Float = 0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)

    private fun inPoly(x: Float, y: Float, px: FloatArray, py: FloatArray): Boolean {
        var c = false
        var j = px.size - 1
        for (i in px.indices) {
            if ((py[i] > y) != (py[j] > y) && x < (px[j] - px[i]) * (y - py[i]) / (py[j] - py[i]) + px[i]) c = !c
            j = i
        }
        return c
    }

    private fun smoothStep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}

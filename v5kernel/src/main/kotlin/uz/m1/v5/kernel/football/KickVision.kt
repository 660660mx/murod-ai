package uz.m1.v5.kernel.football

import uz.m1.v5.kernel.Vec3
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Ekran nuqtasidan pol (y = 0) ga nur. [view] — ko'rish matritsasi, [proj] — proyeksiya (ARCore'dagi markazdan siljish ham hisobga olinadi).
 * [nx], [ny] — NDC (−1..1, y yuqoriga).
 */
object FloorRay {
    fun hit(view: FloatArray, proj: FloatArray, nx: Float, ny: Float, floorY: Float = 0f): Vec3? {
        val right = Vec3(view[0], view[4], view[8]); val up = Vec3(view[1], view[5], view[9]); val back = Vec3(view[2], view[6], view[10])
        val tx = view[12]; val ty = view[13]; val tz = view[14]
        val cam = Vec3(-(view[0] * tx + view[1] * ty + view[2] * tz), -(view[4] * tx + view[5] * ty + view[6] * tz), -(view[8] * tx + view[9] * ty + view[10] * tz))
        val a = (nx + proj[8]) / proj[0]
        val b = (ny + proj[9]) / proj[5]
        val dir = right * a + up * b - back
        if (dir.y > -1e-4f) return null
        val t = (floorY - cam.y) / dir.y
        if (t <= 0f || t > 80f) return null
        return cam + dir * t
    }
}

/** Kamera ko'rgan zarba: ekrandagi oyoq harakati yo'nalishi (piksel/s) va to'qnashuv nuqtasi. */
data class KickObs(val u: Float, val v: Float, val vu: Float, val vv: Float, val speedPx: Float, val confidence: Float)

/**
 * Orqa kamerada oyoq bilan tepishni tanish (R-405). MediaPipe emas: oyoq ko'pincha qisman ko'rinadi, poza modeli adashadi.
 * Usul: kichik kulrang kadrlar (≈160 px).
 *  1. Kamera titrashini butun kadr siljishi sifatida topamiz (to'p atrofi hisobga olinmaydi) va olib tashlaymiz.
 *  2. To'p atrofidagi doirada o'zgargan piksellar (harakatlanayotgan oyoq) markazini kuzatamiz.
 *  3. Markaz to'p tomonga tez yaqinlashib, to'pga tegsa — zarba. Sekin yaqinlashish (oyoqni qo'yish) zarba emas.
 */
class KickDetector(val w: Int, val h: Int) {
    private var prev: ByteArray? = null
    private var prevT = 0L
    private val track = ArrayDeque<FloatArray>() // t, cx, cy, frac
    private var lastKick = -10_000L
    var lastShiftX = 0; private set
    var lastShiftY = 0; private set
    var lastMotion = 0f; private set
    /** Oxirgi harakat markazi (ko'rsatish/diagnostika uchun), yo'q bo'lsa NaN. */
    var motionU = Float.NaN; private set
    var motionV = Float.NaN; private set

    var diffThreshold = 26
    var minFrac = 0.035f
    /** To'p radiusi birligida, sekundiga: shundan sekin — zarba emas. */
    var minSpeedR = 9f
    var cooldownMs = 450L

    /**
     * [gray] — w×h kulrang kadr (tik), [ballU], [ballV] — to'p markazi piksel (shu kadrda), [ballR] — radius piksel.
     * Zarba bo'lsa natija, aks holda null.
     */
    fun push(gray: ByteArray, tMs: Long, ballU: Float, ballV: Float, ballR: Float, ballVisible: Boolean = true): KickObs? {
        val p = prev
        prev = gray.copyOf()
        val dtMs = tMs - prevT
        prevT = tMs
        if (p == null || dtMs <= 0 || dtMs > 400) { track.clear(); return null }
        if (!ballVisible || ballR <= 0.5f) { track.clear(); motionU = Float.NaN; return null }
        val roiR = max(ballR * 4.5f, w * 0.14f)
        val (sx, sy) = shift(p, gray, ballU, ballV, roiR)
        lastShiftX = sx; lastShiftY = sy
        // ROI ichida harakat
        val x0 = max(abs(sx), (ballU - roiR).toInt()); val x1 = min(w - 1 - abs(sx), (ballU + roiR).toInt())
        val y0 = max(abs(sy), (ballV - roiR).toInt()); val y1 = min(h - 1 - abs(sy), (ballV + roiR).toInt())
        var n = 0; var tot = 0; var sumX = 0f; var sumY = 0f
        val r2 = roiR * roiR
        var y = y0
        while (y <= y1) {
            var x = x0
            val dy = y - ballV
            while (x <= x1) {
                val dx = x - ballU
                if (dx * dx + dy * dy <= r2) {
                    tot++
                    val a = gray[y * w + x].toInt() and 0xFF
                    val b = p[(y - sy) * w + (x - sx)].toInt() and 0xFF
                    if (abs(a - b) > diffThreshold) { n++; sumX += x; sumY += y }
                }
                x++
            }
            y++
        }
        val frac = if (tot > 0) n.toFloat() / tot else 0f
        lastMotion = frac
        if (frac < minFrac || n < 6) { track.clear(); motionU = Float.NaN; motionV = Float.NaN; return null }
        val cx = sumX / n; val cy = sumY / n
        motionU = cx; motionV = cy
        track.addLast(floatArrayOf(tMs.toFloat(), cx, cy, frac))
        while (track.size > 4) track.removeFirst()
        if (track.size < 2 || tMs - lastKick < cooldownMs) return null
        val a = track.first(); val b = track.last()
        val dt = (b[0] - a[0]) / 1000f
        if (dt <= 0f) return null
        val vu = (b[1] - a[1]) / dt; val vv = (b[2] - a[2]) / dt
        val sp = hypot(vu, vv)
        if (sp < minSpeedR * ballR) return null
        // To'p tomonga harakat: tezlik va (to'p − oldingi markaz) bir yo'nalishda.
        val tu = ballU - a[1]; val tv = ballV - a[2]
        val tl = hypot(tu, tv)
        val toward = if (tl > 1e-3f) (vu * tu + vv * tv) / (sp * tl) else 1f
        val distNow = hypot(ballU - cx, ballV - cy)
        // Oyoq massasining markazi to'pga emas, oyoq uchi tegadi: markaz to'pdan ~2R gacha yetsa yetarli.
        if (toward < 0.45f || distNow > ballR * 2.6f) return null
        lastKick = tMs
        track.clear()
        val conf = (min(1f, frac / 0.15f) * 0.5f + min(1f, sp / (minSpeedR * ballR * 3)) * 0.5f)
        return KickObs(cx, cy, vu, vv, sp, conf)
    }

    /** Butun kadr siljishi (kamera titrashi): to'p atrofidan tashqarida, ±6 px qidiruv, siyrak namunalar. */
    private fun shift(a: ByteArray, b: ByteArray, bu: Float, bv: Float, roiR: Float): Pair<Int, Int> {
        val s = 6
        var best = Long.MAX_VALUE; var bx = 0; var by = 0
        val r2 = roiR * roiR
        for (dy in -s..s) for (dx in -s..s) {
            var sum = 0L; var cnt = 0
            var y = s + 1
            while (y < h - s - 1) {
                var x = s + 1
                val ddy = y - bv
                while (x < w - s - 1) {
                    val ddx = x - bu
                    if (ddx * ddx + ddy * ddy > r2) {
                        sum += abs((b[y * w + x].toInt() and 0xFF) - (a[(y - dy) * w + (x - dx)].toInt() and 0xFF))
                        cnt++
                    }
                    x += 3
                }
                y += 3
            }
            if (cnt == 0) continue
            val score = sum * 1024 / cnt + (dx * dx + dy * dy) // kichik siljishni afzal ko'rish
            if (score < best) { best = score; bx = dx; by = dy }
        }
        return bx to by
    }
}

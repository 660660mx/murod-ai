package uz.m1.v5.kernel.space

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Kritik so'ndirilgan prujina: qiymat maqsadga sakrashsiz, tebranishsiz va
 * kadr chastotasidan qat'i nazar bir xil tezlikda yetib boradi.
 */
class Spring(var value: Float = 0f, var stiffness: Float = 90f) {
    var target = value
    var velocity = 0f; private set

    fun step(dt: Float): Float {
        // Analitik yechim: katta dt da ham barqaror (sekin telefonda ham "uchib ketmaydi").
        val w = kotlin.math.sqrt(stiffness)
        val x0 = value - target
        val e = exp(-w * dt)
        val c = velocity + w * x0
        value = target + (x0 + c * dt) * e
        velocity = (c - w * (x0 + c * dt)) * e
        return value
    }

    fun snap(v: Float) { value = v; target = v; velocity = 0f }
    val settled get() = abs(value - target) < 1e-3f && abs(velocity) < 1e-3f
}

/** Fazodagi oyna: silindr devorida burchak (gradus), balandlik (-1..1) va kenglik (gradus). */
data class SpaceWindow(
    val id: Int,
    var yaw: Float,
    var height: Float = 0f,
    var widthDeg: Float = 60f,
    var aspect: Float = 1.45f,
)

/** Ekrandagi joylashuv: markaz, o'lcham, burilish va chuqurlik tartibi. */
data class Placement(
    val id: Int,
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float,
    val scale: Float,
    val rotationY: Float,
    val depth: Float,
    val visible: Boolean,
)

/**
 * Virtual 3D brauzer devori (R-201): oynalar foydalanuvchi atrofidagi silindrda turadi.
 * Kamera burchagi ([camera]) barmoq, qo'l yoki bosh bilan buriladi; oynani ushlab boshqa joyga qo'yish mumkin.
 * Hisob arzon (har oyna uchun bir necha trigonometriya), har kadrda chaqirsa bo'ladi.
 */
class SpaceLayout {
    val windows = ArrayList<SpaceWindow>()
    val camera = Spring(0f, 60f)
    /** Silindr chuqurligi effekti: kattaroq = yon oynalar kichikroq. */
    var depthK = 0.9f
    /** Ko'rinish chegarasi: kamera yo'nalishidan shuncha gradusdan uzoq oyna yashiriladi (va pauza qilinadi). */
    var visibleDeg = 85f
    /** Bosh burilishidan qo'shimcha qarash burchagi (prujinasiz: bosh filtri o'zi silliq). */
    var lookOffset = 0f
    private var nextId = 1

    fun add(yaw: Float? = null, widthDeg: Float = 60f): SpaceWindow {
        val y = yaw ?: freeYaw(widthDeg)
        val w = SpaceWindow(nextId++, y, 0f, widthDeg)
        windows += w
        return w
    }

    fun remove(id: Int) { windows.removeAll { it.id == id } }
    fun get(id: Int) = windows.firstOrNull { it.id == id }

    /** Kamera yo'nalishiga eng yaqin bo'sh joy (oynalar ustma-ust tushmasin). */
    fun freeYaw(widthDeg: Float): Float {
        val c = camera.target
        val gap = 6f
        for (step in 0..12) {
            for (sign in intArrayOf(1, -1)) {
                val cand = c + sign * step * (widthDeg + gap) / 2f
                if (windows.none { abs(angleDiff(it.yaw, cand)) < (it.widthDeg + widthDeg) / 2f + gap * 0.5f }) return cand
                if (step == 0) break
            }
        }
        return c + windows.size * (widthDeg + gap)
    }

    /** Oynani kamera markaziga keltirish (silliq). */
    fun focus(id: Int) { get(id)?.let { camera.target = nearestEquivalent(it.yaw, camera.value) } }

    /** Kamera yo'nalishiga eng yaqin oyna. */
    fun focused(): SpaceWindow? = windows.minByOrNull { abs(angleDiff(it.yaw, camera.value + lookOffset)) }

    /** Bo'sh joyni surish: devor barmoq ostida qoladi. */
    fun pan(dxPx: Float, viewWidth: Float) {
        val degPerPx = 70f / viewWidth
        camera.target -= dxPx * degPerPx
        camera.snap(camera.target)
    }

    /** Oynani ushlab siljitish (piksel → gradus va balandlik). */
    fun move(id: Int, dxPx: Float, dyPx: Float, viewWidth: Float, viewHeight: Float) {
        val w = get(id) ?: return
        w.yaw += dxPx * 70f / viewWidth
        w.height = (w.height + dyPx / (viewHeight * 0.45f)).coerceIn(-0.8f, 0.8f)
    }

    fun resize(id: Int, factor: Float) {
        val w = get(id) ?: return
        w.widthDeg = (w.widthDeg * factor).coerceIn(30f, 110f)
    }

    fun step(dt: Float) = camera.step(dt)

    /**
     * Ekrandagi joylashuv. 70° ko'rish burchagi ekran kengligiga teng.
     * Yon tomondagi oyna kichrayadi va o'z o'qi atrofida buriladi — silindr ichida turgandek.
     */
    fun place(viewWidth: Float, viewHeight: Float): List<Placement> {
        val pxPerDeg = viewWidth / 70f
        val radius = viewWidth / (70f * PI.toFloat() / 180f) // shu radiusda 70° = ekran kengligi
        val out = ArrayList<Placement>(windows.size)
        for (w in windows) {
            val rel = angleDiff(w.yaw, camera.value + lookOffset)
            val r = rel * PI.toFloat() / 180f
            val depth = (1f - cos(r))
            val scale = 1f / (1f + depth * depthK)
            val cx = viewWidth / 2f + sin(r) * radius * scale
            val width = w.widthDeg * pxPerDeg * scale
            val height = width / w.aspect
            val cy = viewHeight / 2f + w.height * viewHeight * 0.45f * scale
            out += Placement(w.id, cx, cy, width, height, scale, rel * 0.8f, depth, abs(rel) < visibleDeg)
        }
        // Uzoqdagilar avval chiziladi.
        out.sortByDescending { it.depth }
        return out
    }

    companion object {
        /** a − b, [-180, 180) oralig'ida. */
        fun angleDiff(a: Float, b: Float): Float {
            var d = (a - b) % 360f
            if (d >= 180f) d -= 360f
            if (d < -180f) d += 360f
            return d
        }

        fun nearestEquivalent(target: Float, from: Float) = from + angleDiff(target, from)
    }
}

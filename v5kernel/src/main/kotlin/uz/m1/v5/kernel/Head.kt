package uz.m1.v5.kernel

import kotlin.math.asin
import kotlin.math.atan2

/**
 * Bosh holati va yuz ifodasi.
 * @param yaw chapga-o'ngga burilish, gradus (+ = foydalanuvchi o'ngiga).
 * @param pitch yuqoriga-pastga, gradus (+ = yuqoriga).
 * @param roll yonga egilish, gradus.
 * @param eye ko'zlar o'rtasining ekran markaziga nisbatan joyi, sm (x o'ngga, y yuqoriga, z ekrandan uzoqlik).
 */
data class HeadState(
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
    val eye: Vec3,
    val gazeX: Float,
    val gazeY: Float,
    val mouthOpen: Float,
    val smile: Float,
    val blinkLeft: Float,
    val blinkRight: Float,
    val browUp: Float,
)

object HeadAnalysis {
    private const val DEG = (180.0 / Math.PI).toFloat()

    /** Yuz kalit nuqtalari [FaceObs.keyPoints] tartibi (ilova shu tartibda beradi). */
    const val KP_LEFT_EYE = 0
    const val KP_RIGHT_EYE = 1
    const val KP_NOSE = 2

    /**
     * @param mirrored kamera tasviri ko'zgu emas (xom) bo'lsa true: oldingi kamerada foydalanuvchi
     *   o'ngga yursa tasvirda chapga siljiydi, shuning uchun x belgisi almashtiriladi.
     */
    fun analyze(f: FaceObs, mirrored: Boolean = true): HeadState {
        val sx = if (mirrored) -1f else 1f
        val m = f.matrix
        val yaw: Float
        val pitch: Float
        val roll: Float
        val eye: Vec3
        if (m != null && m.size == 16) {
            // Ustun bo'yicha: m[c*4 + r]. Aylanish YXZ tartibida ajratiladi.
            fun at(r: Int, c: Int) = m[c * 4 + r]
            yaw = atan2(at(0, 2), at(2, 2)) * DEG * sx
            pitch = asin((-at(1, 2)).coerceIn(-1f, 1f)) * DEG
            roll = atan2(at(1, 0), at(1, 1)) * DEG * sx
            // Kamera -Z tomonga qaraydi: yuz oldida bo'lsa tz manfiy.
            eye = Vec3(at(0, 3) * sx, at(1, 3), -at(2, 3))
        } else {
            val l = f.keyPoints.getOrNull(KP_LEFT_EYE)
            val r = f.keyPoints.getOrNull(KP_RIGHT_EYE)
            val n = f.keyPoints.getOrNull(KP_NOSE)
            eye = if (l != null && r != null) eyeFromLandmarks(l.xy(), r.xy()) else Vec3(0f, 0f, 40f)
            yaw = if (l != null && r != null && n != null) {
                val mid = (l.x + r.x) / 2f
                val half = ((r.x - l.x) / 2f).let { if (kotlin.math.abs(it) < 1e-4f) 1e-4f else it }
                (n.x - mid) / half * 45f
            } else 0f
            pitch = 0f; roll = 0f
        }
        val b = f.blend
        fun s(name: String) = b[name] ?: 0f
        val gx = (s("eyeLookOutRight") + s("eyeLookInLeft") - s("eyeLookInRight") - s("eyeLookOutLeft")) / 2f
        val gy = (s("eyeLookUpLeft") + s("eyeLookUpRight") - s("eyeLookDownLeft") - s("eyeLookDownRight")) / 2f
        return HeadState(
            yaw = yaw, pitch = pitch, roll = roll, eye = eye,
            gazeX = (gx * -sx).coerceIn(-1f, 1f), gazeY = gy.coerceIn(-1f, 1f),
            mouthOpen = s("jawOpen"),
            smile = (s("mouthSmileLeft") + s("mouthSmileRight")) / 2f,
            blinkLeft = s("eyeBlinkLeft"), blinkRight = s("eyeBlinkRight"),
            browUp = (s("browInnerUp") + s("browOuterUpLeft") + s("browOuterUpRight")) / 3f,
        )
    }

    /**
     * Ko'z nuqtalaridan bosh joyi (sm): ko'zlar orasidagi masofa uzoqlikni, ularning o'rtasi esa
     * yon va yuqori siljishni beradi. Nuqtalar tik kadrda (0..1, x eni bo'yicha, y bo'yi bo'yicha).
     *
     * @param widthPerDistance kadr eni / masofa: old kamera tik holatda ~53° (2·tan 26.5° ≈ 1.0).
     * @param aspect kadr eni/bo'yi (3:4 = 0.75). Bo'yi bo'yicha ko'rish = en / aspect.
     */
    fun eyeFromLandmarks(l: Vec2, r: Vec2, eyeSpanCm: Float = 9f, widthPerDistance: Float = 1.0f, aspect: Float = 0.75f): Vec3 {
        val dx = r.x - l.x
        val dy = (r.y - l.y) / aspect
        val span = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
        val z = eyeSpanCm / (span * widthPerDistance)
        val mid = (l + r) * 0.5f
        return Vec3((mid.x - 0.5f) * widthPerDistance * z, (0.5f - mid.y) * widthPerDistance / aspect * z, z)
    }
}

/**
 * "Deraza" parallaksi (R-103): ekran fazoga ochilgan derazadek ko'rinadi.
 * Ko'z joyidan qiyshiq (off-axis) proyeksiya hisoblanadi: bosh chapga yursa, sahna ichi o'ngdan ko'rinadi.
 */
class HeadParallax(
    /** Ekran yarim kengligi va balandligi, sm (Galaxy S24 tik holatda ≈ 3.4 × 7.3). */
    var halfWidthCm: Float = 3.4f,
    var halfHeightCm: Float = 7.3f,
    /** Effektni kuchaytirish: 1 = fizik aniq, 1.5–2 telefonda yaxshiroq seziladi. */
    var gain: Float = 1.3f,
    var neutralFrames: Int = 15,
) {
    private val fx = OneEuro(1.4f, 0.35f)
    private val fy = OneEuro(1.4f, 0.35f)
    private val fz = OneEuro(0.8f, 0.2f)
    private var sum = Vec3.ZERO
    private var count = 0
    private var neutral: Vec3? = null
    private var lastT = -1L

    /** Ko'zning hozirgi (silliqlangan) joyi, sm. Neytral holatda (0, 0, ~40). */
    var eye = Vec3(0f, 0f, 40f); private set
    val calibrated get() = neutral != null

    /** Hozirgi bosh holatini "to'g'ri qarash" deb belgilash. */
    fun recenter() { neutral = null; sum = Vec3.ZERO; count = 0 }

    fun update(raw: Vec3, timeMs: Long): Vec3 {
        val dt = if (lastT < 0) 0f else (timeMs - lastT) / 1000f
        lastT = timeMs
        val n = neutral ?: run {
            sum += raw; count++
            if (count >= neutralFrames) neutral = sum * (1f / count)
            return eye
        }
        val zNominal = 40f
        val tx = (raw.x - n.x) * gain
        val ty = (raw.y - n.y) * gain
        val tz = (zNominal * raw.z / n.z.coerceAtLeast(1f)).coerceIn(15f, 90f)
        eye = Vec3(fx.filter(tx, dt), fy.filter(ty, dt), fz.filter(tz, dt))
        return eye
    }

    /**
     * Qiyshiq proyeksiya chegaralari (glFrustum uchun): left, right, bottom, top.
     * Ekran tekisligi z = 0, sahna ekran orqasida (z < 0). Ko'rinish matritsasi: (-eye) ga siljitish.
     */
    fun frustum(near: Float, e: Vec3 = eye): FloatArray {
        val k = near / e.z.coerceAtLeast(1f)
        return floatArrayOf(
            (-halfWidthCm - e.x) * k, (halfWidthCm - e.x) * k,
            (-halfHeightCm - e.y) * k, (halfHeightCm - e.y) * k,
        )
    }
}

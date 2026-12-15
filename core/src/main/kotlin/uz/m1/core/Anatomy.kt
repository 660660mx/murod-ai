package uz.m1.core

import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/**
 * Qo'lni haqiqiydek qattiq ushlab turadi: suyak uzunligi o'zgarmaydi, bo'g'imlar faqat tabiiy
 * yo'nalishda va tabiiy burchakda bukiladi. Modelning kadrdan kadrga titrashi shu bilan yo'qoladi.
 */
class Anatomy {
    private val lengths = FloatArray(Lm.COUNT)
    private var samples = 0

    /** Foydalanuvchining barmoq uzunliklari (kalibrovkadan), metr. */
    fun load(v: FloatArray) { if (v.size == Lm.COUNT) { v.copyInto(lengths); samples = 60 } }
    fun save(): FloatArray? = if (samples >= 30) lengths.copyOf() else null

    private fun learn(p: List<Vec3>, scale: Float) {
        val k = if (samples == 0) 1f else if (samples < 30) .12f else .01f
        samples++
        for (f in 0..4) for (j in 0..2) {
            val a = f * 4 + 1 + j; val b = a + 1
            val rest = (RestHand.joints[b] - RestHand.joints[a]).length() * scale
            val now = (p[b] - p[a]).length().coerceIn(rest * .72f, rest * 1.35f)
            lengths[b] = lerp(lengths[b], now, k)
        }
    }

    /** [p] — metrdagi 21 nuqta (istalgan fazoda). */
    fun refine(p: List<Vec3>, side: Side): List<Vec3> {
        learn(p, HandSkeleton.scale(p))
        val out = p.toMutableList()
        val back = HandSkeleton.backNormal(p, side)
        val across = (p[Lm.PINKY_MCP] - p[Lm.INDEX_MCP]).normalized(Vec3(1f, 0f, 0f)) * (if (side == Side.LEFT) -1f else 1f)
        for (f in 1..4) {
            val m = f * 4 + 1
            val d1 = (p[m + 1] - p[m]).normalized()
            out[m + 1] = p[m] + d1 * lengths[m + 1]
            // Bukilish o'qi: kaft bo'ylab, barmoqqa tik.
            val h = (across - d1 * across.dot(d1)).normalized(across)
            val up = h.cross(d1) // barmoq orqasi
            fun bend(d: Vec3, from: Vec3, upFrom: Vec3): Float {
                val q = d - h * d.dot(h) * .9f
                return kotlin.math.atan2(-q.dot(upFrom), q.dot(from))
            }
            // Har bo'g'im tuzatilgan oldingisidan o'lchanadi, xato uchga yig'ilib bormaydi.
            // Yon tomonga og'ish faqat yarim va kichik miqdorda qoladi.
            fun lean(d: Vec3) = h * (d.dot(h) * .5f).coerceIn(-.16f, .16f)
            val v1 = (p[m + 2] - out[m + 1]).normalized()
            val a1 = bend(v1, d1, up).coerceIn(rad(-8f), rad(112f))
            val b2 = d1 * cos(a1) - up * sin(a1); val up2 = h.cross(b2); val d2 = (b2 + lean(v1)).normalized()
            out[m + 2] = out[m + 1] + d2 * lengths[m + 2]
            val v2 = (p[m + 3] - out[m + 2]).normalized()
            val raw = bend(v2, b2, up2)
            // Uchdagi bo'g'im pay orqali o'rtadagisiga bog'langan.
            val a2 = lerp(raw, a1 * .65f, .12f).coerceIn(rad(-10f), rad(85f))
            out[m + 3] = out[m + 2] + (b2 * cos(a2) - up2 * sin(a2) + lean(v2)).normalized() * lengths[m + 3]
        }
        for (j in 2..4) out[j] = out[j - 1] + (p[j] - out[j - 1]).normalized(back) * lengths[j]
        return out
    }

    private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()
}

/** Yuz holati: ko'zga nisbatan burilishlar radianda, joylashuv kamera fazosida metrda. */
data class HeadPose(val yaw: Float, val pitch: Float, val roll: Float, val x: Float, val y: Float, val distance: Float)

object Face {
    const val IRIS = 0.0117f // odamlarda deyarli bir xil: 11,7 ± 0,5 mm

    /** [p] — 478 nuqta, kadrga nisbatan; [focal] — kadr balandligi birligida. Ko'zgulanmagan kadr. */
    fun pose(p: List<Vec3>, aspect: Float, focal: Float): HeadPose? {
        if (p.size < 468) return null
        fun v(i: Int) = Vec3(p[i].x * aspect, -p[i].y, -p[i].z * aspect)
        val right = v(33); val left = v(263) // foydalanuvchining o'ng ko'zi kadrda chapda
        val x = (left - right).normalized(Vec3(1f, 0f, 0f))
        val u = v(10) - v(152)
        val y = (u - x * u.dot(x)).normalized()
        val z = x.cross(y)
        val mid = (right + left) * .5f
        val iris = if (p.size >= 478) (span(p, 469, 471, aspect) + span(p, 474, 476, aspect)) / 2 else 0f
        val d = if (iris > .004f) focal * IRIS / iris else focal * .090f / (left - right).length().coerceAtLeast(.01f)
        // Musbat yaw — foydalanuvchi o'z o'ngiga qaradi, musbat roll — boshini o'ng yelkasiga egdi.
        return HeadPose(
            -kotlin.math.atan2(z.x, z.z), kotlin.math.asin(z.y.coerceIn(-1f, 1f)), kotlin.math.atan2(x.y, x.x),
            -(mid.x - aspect / 2) / focal * d, (mid.y + .5f) / focal * d, d,
        )
    }
    private fun span(p: List<Vec3>, a: Int, b: Int, aspect: Float) = HandMath.dist2(p[a], p[b], aspect)
}

enum class FaceSign(val title: String) {
    TURN_LEFT("Boshni chapga burish"), TURN_RIGHT("Boshni o‘ngga burish"), TILT_LEFT("Boshni chapga egish"), TILT_RIGHT("Boshni o‘ngga egish"),
    BROWS("Qoshni ko‘tarish"), MOUTH("Og‘izni ochish"), SMILE("Kulish"), EYES("Ko‘zni yumib turish"), AWAY("Ekrandan ketish"), BACK("Qaytib kelish"), CLOSE("Ekranga juda yaqin"),
}

/** Yuz belgilarini buyruqqa aylantiradi. Tinch holatni o'zi o'rganadi, har belgi ushlab turilganda bir marta ishlaydi. */
class FaceLogic {
    private class Hold(val need: Long, val repeat: Long = 0) { var since = 0L; var fired = 0L }
    private val holds = mapOf(
        FaceSign.TURN_LEFT to Hold(300), FaceSign.TURN_RIGHT to Hold(300), FaceSign.TILT_LEFT to Hold(380, 260), FaceSign.TILT_RIGHT to Hold(380, 260),
        FaceSign.BROWS to Hold(420), FaceSign.MOUTH to Hold(480), FaceSign.SMILE to Hold(800), FaceSign.EYES to Hold(800), FaceSign.CLOSE to Hold(6000),
    )
    private var base: HeadPose? = null
    var head: HeadPose? = null; private set
    /** Tinch holatga nisbatan, silliqlangan. */
    var yaw = 0f; private set
    var pitch = 0f; private set
    var roll = 0f; private set
    var x = 0f; private set
    var y = 0f; private set
    var shape: Map<String, Float> = emptyMap(); private set
    private var seen = 0L; private var away = false; private var last = 0L

    fun calibrate(h: HeadPose) { base = h }
    fun reset() { head = null; seen = 0; away = false; yaw = 0f; pitch = 0f; roll = 0f; holds.values.forEach { it.since = 0; it.fired = 0 } }

    fun update(h: HeadPose?, blend: Map<String, Float>, now: Long): List<FaceSign> {
        val out = ArrayList<FaceSign>()
        val dt = ((now - last) / 1000f).coerceIn(0f, .3f); last = now
        if (h == null) {
            head = null; shape = emptyMap()
            val k = kotlin.math.exp(-dt / .4f); yaw *= k; pitch *= k; roll *= k
            holds.values.forEach { it.since = 0; it.fired = 0 }
            if (seen != 0L && !away && now - seen > 5000) { away = true; out += FaceSign.AWAY }
            return out
        }
        head = h; shape = blend
        if (away) { away = false; out += FaceSign.BACK }
        seen = now
        val b = base ?: h.also { base = it }
        val dy = h.yaw - b.yaw; val dp = h.pitch - b.pitch; val dr = h.roll - b.roll
        // O'tirish holati asta o'zgarsa, tinch holat ham ergashadi; ataylab burilish ergashtirmaydi.
        if (kotlin.math.abs(dy) < .14f && kotlin.math.abs(dr) < .10f) {
            val k = (dt * .08f).coerceAtMost(1f)
            base = HeadPose(lerp(b.yaw, h.yaw, k), lerp(b.pitch, h.pitch, k), lerp(b.roll, h.roll, k), lerp(b.x, h.x, k), lerp(b.y, h.y, k), h.distance)
        }
        val k = 1 - kotlin.math.exp(-dt / .07f)
        yaw = lerp(yaw, dy, k); pitch = lerp(pitch, dp, k); roll = lerp(roll, dr, k); x = lerp(x, h.x - b.x, k); y = lerp(y, h.y - b.y, k)
        fun s(n: String) = blend[n] ?: 0f
        fun test(sign: FaceSign, on: Boolean, off: Boolean) {
            val q = holds.getValue(sign)
            if (q.since == 0L) { if (on) q.since = now } else if (off) { q.since = 0; q.fired = 0 }
            if (q.since == 0L) return
            if (q.fired == 0L && now - q.since >= q.need || q.repeat > 0 && q.fired != 0L && now - q.fired >= q.repeat) { q.fired = now; out += sign }
        }
        val straight = kotlin.math.abs(roll) < .2f
        test(FaceSign.TURN_RIGHT, yaw > .38f && straight, yaw < .24f); test(FaceSign.TURN_LEFT, yaw < -.38f && straight, yaw > -.24f)
        val level = kotlin.math.abs(yaw) < .25f
        test(FaceSign.TILT_RIGHT, roll > .27f && level, roll < .17f); test(FaceSign.TILT_LEFT, roll < -.27f && level, roll > -.17f)
        val front = level && kotlin.math.abs(roll) < .2f
        test(FaceSign.BROWS, front && s("browInnerUp") > .62f && s("browOuterUpLeft") > .4f, s("browInnerUp") < .4f)
        test(FaceSign.MOUTH, front && s("jawOpen") > .5f, s("jawOpen") < .25f)
        test(FaceSign.SMILE, front && (s("mouthSmileLeft") + s("mouthSmileRight")) / 2 > .65f, s("mouthSmileLeft") < .4f)
        val eyes = minOf(s("eyeBlinkLeft"), s("eyeBlinkRight"))
        test(FaceSign.EYES, front && eyes > .6f, eyes < .35f)
        test(FaceSign.CLOSE, h.distance < .20f, h.distance > .24f)
        return out
    }
}

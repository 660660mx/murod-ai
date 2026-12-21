package uz.m1.v5.kernel.konter

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Odam skeleti va animatsiyasi (botlar va tarmoqdagi o'yinchilar uchun).
 * Har qism — birlik kub ([-0.5, 0.5]³) ni joyiga qo'yuvchi 4×4 matritsa (ustun bo'yicha, GL tartibi).
 *
 * Yurish: tayanch oyoq yerda qimirlamaydi — tayanch bosqichida son burchagi chiziqli o'zgaradi va
 * son+boldir uzunligi bilan qadam uzunligiga moslanadi (oyoq "sirpanmaydi"). Son burilganda tos tabiiy ko'tariladi-tushadi.
 * Cho'kish, nishonga olish (qurol yelka balandligida, qo'llar qurolda), o'q tepkisi, yiqilish.
 */
class Rig {
    enum class Part { PELVIS, TORSO, HEAD, HELMET, UPPER_ARM_L, FORE_ARM_L, UPPER_ARM_R, FORE_ARM_R, THIGH_L, SHIN_L, THIGH_R, SHIN_R, FOOT_L, FOOT_R, GUN }

    companion object {
        const val THIGH = 0.42f
        const val SHIN = 0.42f
        const val LEG = THIGH + SHIN
        const val UPPER = 0.3f
        const val FORE = 0.28f
        /** Ikki qadam (to'liq sikl) uzunligi tezlikka qarab: sekin — qisqa, yugurish — uzun. */
        fun stride(speed: Float) = (0.9f + speed * 0.32f).coerceIn(0.9f, 2.2f)
        /** Tayanch bosqichi ulushi: yurishda 0.62, yugurishda 0.45. */
        fun stance(speed: Float) = (0.66f - speed * 0.06f).coerceIn(0.45f, 0.66f)
        val PARTS = Part.entries
    }

    var phase = 0f; private set
    private var moveAmt = 0f

    /** Animatsiya vaqtini oldinga suradi: faza bosib o'tilgan masofaga bog'liq (vaqtga emas). */
    fun advance(dt: Float, speed: Float) {
        val s = speed.coerceIn(0f, 6f)
        moveAmt += ((if (s > 0.15f) 1f else 0f) - moveAmt) * (dt * 6f).coerceAtMost(1f)
        if (s > 0.05f) phase = (phase + s * dt / stride(s)) % 1f
    }

    /**
     * Son burchagi (oldinga musbat) va tizza bukilishi bir oyoq uchun: [p] — shu oyoqning fazasi 0..1.
     * Tayanchda: son +A dan −A gacha chiziqli, tizza to'g'ri; havoda: tez oldinga, tizza bukiladi.
     */
    fun legAngles(p: Float, speed: Float): Pair<Float, Float> {
        val st = stance(speed)
        // Tayanchda tos st·stride yuradi — oyoq ham aynan shuncha orqaga suriladi: 2·L·sin(a) = st·stride.
        val a = asin((stride(speed) * stance(speed) / 2f / LEG).coerceIn(0f, 0.9f))
        return if (p < st) {
            val k = p / st
            (a - 2 * a * k) to 0f
        } else {
            val k = (p - st) / (1 - st)
            val e = k * k * (3 - 2 * k)
            (-a + 2 * a * e) to (sin(k * PI.toFloat()) * (0.5f + speed * 0.18f).coerceAtMost(1.3f))
        }
    }

    class Pose(val parts: Array<FloatArray>, val colorIdx: IntArray)

    /**
     * @param x,z,yaw dunyodagi joy va yo'nalish; [aimPitch] — nishonga qarash (yuqori musbat, radian)
     * @param crouch cho'kkan; [shotAge] — oxirgi o'qdan beri (s), [deadAge] — o'lganidan beri (s, <0 tirik)
     */
    fun pose(
        x: Float, z: Float, yaw: Float, speed: Float, crouch: Boolean, aimPitch: Float, shotAge: Float, deadAge: Float, helmet: Boolean,
        /** Berilsa (dunyo koordinatasi): o'ng qo'l shu nuqtaga cho'ziladi (masalan tennis raketkasi), qurol chizilmaydi. */
        handR: FloatArray? = null,
        /** Piyoda odam: qurol yo'q, qo'llar osilib qadamga qarama-qarshi tebranadi. */
        armsFree: Boolean = false,
    ): Pose {
        val out = Array(PARTS.size) { FloatArray(16) }
        val walk = moveAmt
        val pL = phase; val pR = (phase + 0.5f) % 1f
        val (tL0, kL0) = legAngles(pL, speed); val (tR0, kR0) = legAngles(pR, speed)
        val tL = tL0 * walk; val kL = kL0 * walk; val tR = tR0 * walk; val kR = kR0 * walk
        // Tos balandligi: tayanch oyoq yerga tegib turadi.
        val stanceT = if (pL < stance(speed)) tL else tR
        // Son bo'g'imi tosdan 0.04 pastda, oyoq panjasi to'pig'idan 0.08 pastda: tovon yerda (y = 0).
        var hipY = LEG * cos(stanceT) + 0.12f
        var thighBias = 0f; var kneeBias = 0f; var lean = 0.05f + speed * 0.03f
        if (crouch) { hipY = 0.46f; thighBias = 1.3f; kneeBias = 2.3f; lean = 0.35f }
        val kick = if (shotAge in 0f..0.09f) (1f - shotAge / 0.09f) * 0.08f else 0f

        // Ildiz: dunyo → tana (yaw), yiqilishda oyoq atrofida orqaga ag'dariladi.
        var root = M.mul(M.translate(x, 0f, z), M.rotY(yaw))
        if (deadAge >= 0f) {
            val k = (deadAge / 0.55f).coerceIn(0f, 1f)
            val fall = k * k * (PI.toFloat() / 2 - 0.08f)
            root = M.mul(root, M.rotX(fall))
            hipY = hipY * (1 - k) + 0.12f * k
        }
        val pelvis = M.mul(root, M.translate(0f, hipY, 0f))
        out[Part.PELVIS.ordinal] = M.mul(pelvis, M.scale(0.34f, 0.16f, 0.2f))
        // Gavda: tosdan yuqoriga, oldinga engashgan va tepki bilan orqaga.
        val chest = M.mul(pelvis, M.mul(M.translate(0f, 0.06f, 0f), M.rotX(-(lean + aimPitch * 0.25f) + kick)))
        out[Part.TORSO.ordinal] = M.mul(chest, M.mul(M.translate(0f, 0.27f, 0f), M.scale(0.4f, 0.46f, 0.24f)))
        val neck = M.mul(chest, M.mul(M.translate(0f, 0.5f, 0f), M.rotX(aimPitch * 0.6f)))
        out[Part.HEAD.ordinal] = M.mul(neck, M.mul(M.translate(0f, 0.12f, 0f), M.scale(0.22f, 0.25f, 0.24f)))
        out[Part.HELMET.ordinal] = if (helmet) M.mul(neck, M.mul(M.translate(0f, 0.21f, 0f), M.scale(0.26f, 0.12f, 0.28f))) else M.scale(0f, 0f, 0f)
        // Qurol: ko'krak oldida, nishon tomonga.
        val gunF = M.mul(chest, M.mul(M.translate(0.06f, 0.36f, -0.42f + kick), M.rotX(aimPitch)))
        out[Part.GUN.ordinal] = if (handR == null && !armsFree) M.mul(gunF, M.scale(0.07f, 0.11f, 0.62f)) else M.scale(0f, 0f, 0f)
        // Qo'llar: ikki bo'g'imli IK — o'ng qo'l dastada, chap qo'l qurol oldida; tirsak pastga va tashqariga bukiladi.
        val chestUp = norm3(chest[4], chest[5], chest[6])
        val chestRight = norm3(chest[0], chest[1], chest[2])
        for ((upper, fore, side, grip) in listOf(
            Arm(Part.UPPER_ARM_R, Part.FORE_ARM_R, 1f, floatArrayOf(0.01f, -0.07f, 0.17f)),
            Arm(Part.UPPER_ARM_L, Part.FORE_ARM_L, -1f, floatArrayOf(-0.01f, -0.06f, -0.1f)),
        )) {
            val sh = M.apply(chest, side * 0.22f, 0.44f, 0f)
            val hand = when {
                armsFree -> {
                    // Qo'l qarama-qarshi oyoq bilan birga oldinga: o'ng qo'l — chap son burchagi.
                    val sw = (if (side > 0) tL0 else tR0) * 1.25f * walk
                    M.apply(chest, side * 0.25f, 0.44f - 0.5f * cos(sw), -0.5f * sin(sw) - 0.04f)
                }
                handR == null -> M.apply(gunF, grip[0], grip[1], grip[2])
                side > 0 -> handR
                else -> M.apply(chest, -0.26f, 0.02f, -0.2f)   // bo'sh qo'l: bel oldida, bo'shashgan
            }
            val chestBack = norm3(chest[8], chest[9], chest[10])
            val pole = if (armsFree) FloatArray(3) { chestBack[it] + chestRight[it] * side * 0.3f } else FloatArray(3) { -chestUp[it] + chestRight[it] * side * 0.7f }
            val elbow = ik(sh, hand, UPPER, FORE, pole)
            out[upper.ordinal] = bone(sh, elbow, 0.1f)
            out[fore.ordinal] = bone(elbow, hand, 0.09f)
        }
        // Oyoqlar.
        for ((thigh, shin, foot, side, ang) in listOf(
            Leg(Part.THIGH_L, Part.SHIN_L, Part.FOOT_L, -1f, tL to kL), Leg(Part.THIGH_R, Part.SHIN_R, Part.FOOT_R, 1f, tR to kR),
        )) {
            val hip = M.mul(pelvis, M.mul(M.translate(side * 0.11f, -0.04f, 0f), M.rotX(ang.first + thighBias * (if (side > 0) 1f else 0.7f))))
            out[thigh.ordinal] = M.mul(hip, M.mul(M.translate(0f, -THIGH / 2, 0f), M.scale(0.15f, THIGH, 0.15f)))
            val knee = M.mul(hip, M.mul(M.translate(0f, -THIGH, 0f), M.rotX(-(ang.second + kneeBias * (if (side > 0) 1f else 0.8f)))))
            out[shin.ordinal] = M.mul(knee, M.mul(M.translate(0f, -SHIN / 2, 0f), M.scale(0.12f, SHIN, 0.12f)))
            val ankle = M.mul(knee, M.mul(M.translate(0f, -SHIN, 0f), M.rotX(-(ang.first + thighBias) + (ang.second + kneeBias))))
            out[foot.ordinal] = M.mul(ankle, M.mul(M.translate(0f, -0.04f, -0.06f), M.scale(0.12f, 0.08f, 0.26f)))
        }
        return Pose(out, COLORS)
    }

    private data class Arm(val a: Part, val b: Part, val side: Float, val grip: FloatArray)

    private fun norm3(x: Float, y: Float, z: Float): FloatArray { val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f); return floatArrayOf(x / l, y / l, z / l) }

    /** Ikki bo'g'imli IK: yelka [a] dan qo'l [c] gacha, tirsak [pole] tomonga. Yetmasa qo'l to'g'ri cho'ziladi. */
    private fun ik(a: FloatArray, c: FloatArray, l1: Float, l2: Float, pole: FloatArray): FloatArray {
        val dx = c[0] - a[0]; val dy = c[1] - a[1]; val dz = c[2] - a[2]
        val d = sqrt(dx * dx + dy * dy + dz * dz).coerceIn(1e-4f, (l1 + l2) * 0.999f)
        val u = norm3(dx, dy, dz)
        val pd = pole[0] * u[0] + pole[1] * u[1] + pole[2] * u[2]
        val n = norm3(pole[0] - pd * u[0], pole[1] - pd * u[1], pole[2] - pd * u[2])
        val cosA = ((l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)).coerceIn(-1f, 1f)
        val sinA = sqrt(1 - cosA * cosA)
        return FloatArray(3) { a[it] + l1 * (cosA * u[it] + sinA * n[it]) }
    }

    /** Suyak: [a] dan [b] gacha cho'zilgan quti (mahalliy −Y bo'ylab), qalinligi [t]. */
    private fun bone(a: FloatArray, b: FloatArray, t: Float): FloatArray {
        val dx = a[0] - b[0]; val dy = a[1] - b[1]; val dz = a[2] - b[2]
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        val y = floatArrayOf(dx / len, dy / len, dz / len)
        val ref = if (abs(y[1]) < 0.9f) floatArrayOf(0f, 1f, 0f) else floatArrayOf(1f, 0f, 0f)
        val x = norm3(ref[1] * y[2] - ref[2] * y[1], ref[2] * y[0] - ref[0] * y[2], ref[0] * y[1] - ref[1] * y[0])
        val z = floatArrayOf(x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0])
        val m = FloatArray(16)
        m[0] = x[0] * t; m[1] = x[1] * t; m[2] = x[2] * t
        m[4] = y[0] * len; m[5] = y[1] * len; m[6] = y[2] * len
        m[8] = z[0] * t; m[9] = z[1] * t; m[10] = z[2] * t
        m[12] = (a[0] + b[0]) / 2; m[13] = (a[1] + b[1]) / 2; m[14] = (a[2] + b[2]) / 2; m[15] = 1f
        return m
    }
    private data class Leg(val thigh: Part, val shin: Part, val foot: Part, val side: Float, val ang: Pair<Float, Float>)

    /** Qism rangi indeksi: 0 — forma, 1 — teri, 2 — shim, 3 — etik, 4 — qurol, 5 — dubulg'a. */
    private val COLORS = intArrayOf(2, 0, 1, 5, 0, 1, 0, 1, 2, 2, 2, 2, 3, 3, 4)
}

/** 4×4 matritsalar (ustun bo'yicha, OpenGL tartibi). */
object M {
    fun ident() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    fun translate(x: Float, y: Float, z: Float) = ident().also { it[12] = x; it[13] = y; it[14] = z }
    fun scale(x: Float, y: Float, z: Float) = FloatArray(16).also { it[0] = x; it[5] = y; it[10] = z; it[15] = 1f }
    fun rotX(a: Float): FloatArray { val c = cos(a); val s = sin(a); return ident().also { it[5] = c; it[6] = s; it[9] = -s; it[10] = c } }
    fun rotY(a: Float): FloatArray { val c = cos(a); val s = sin(a); return ident().also { it[0] = c; it[2] = -s; it[8] = s; it[10] = c } }
    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (c in 0..3) for (rr in 0..3) {
            var s = 0f
            for (k in 0..3) s += a[k * 4 + rr] * b[c * 4 + k]
            r[c * 4 + rr] = s
        }
        return r
    }
    /** Matritsa bilan nuqtani o'zgartirish. */
    fun apply(m: FloatArray, x: Float, y: Float, z: Float) = floatArrayOf(
        m[0] * x + m[4] * y + m[8] * z + m[12], m[1] * x + m[5] * y + m[9] * z + m[13], m[2] * x + m[6] * y + m[10] * z + m[14],
    )
    fun near(a: Float, b: Float, eps: Float = 1e-4f) = abs(a - b) < eps
}

/** Oddiy jismlar: pozitsiya + normal (6 float) uchburchaklar ro'yxati. */
object MeshKit {
    /** Birlik kub [-0.5, 0.5]³, tashqariga qaragan normallar. */
    fun cube(): FloatArray {
        val out = ArrayList<Float>()
        val faces = listOf(
            floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f),
            floatArrayOf(0f, -1f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f),
        )
        for (n in faces) {
            // Yuzning ikki o'qi.
            val u = if (abs(n[1]) > 0.5f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(0f, 1f, 0f)
            val v = floatArrayOf(n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
            fun corner(a: Float, b: Float) = floatArrayOf(
                n[0] * 0.5f + u[0] * a + v[0] * b, n[1] * 0.5f + u[1] * a + v[1] * b, n[2] * 0.5f + u[2] * a + v[2] * b,
            )
            val c = listOf(corner(-0.5f, -0.5f), corner(0.5f, -0.5f), corner(0.5f, 0.5f), corner(-0.5f, 0.5f))
            // Aylanish tartibi normalga mos (CCW tashqaridan).
            val order = if (dotCross(c[0], c[1], c[2], n) > 0) intArrayOf(0, 1, 2, 0, 2, 3) else intArrayOf(0, 2, 1, 0, 3, 2)
            for (i in order) { out += c[i][0]; out += c[i][1]; out += c[i][2]; out += n[0]; out += n[1]; out += n[2] }
        }
        return out.toFloatArray()
    }

    private fun dotCross(a: FloatArray, b: FloatArray, c: FloatArray, n: FloatArray): Float {
        val e1 = floatArrayOf(b[0] - a[0], b[1] - a[1], b[2] - a[2]); val e2 = floatArrayOf(c[0] - a[0], c[1] - a[1], c[2] - a[2])
        val x = e1[1] * e2[2] - e1[2] * e2[1]; val y = e1[2] * e2[0] - e1[0] * e2[2]; val z = e1[0] * e2[1] - e1[1] * e2[0]
        return x * n[0] + y * n[1] + z * n[2]
    }

    /** Birlik shar (radius 0.5), [seg] — kenglik/uzunlik bo'laklari. */
    fun sphere(seg: Int = 12): FloatArray {
        val out = ArrayList<Float>()
        fun p(i: Int, j: Int): FloatArray {
            val th = PI.toFloat() * i / seg; val ph = 2 * PI.toFloat() * j / seg
            return floatArrayOf(sin(th) * cos(ph), cos(th), sin(th) * sin(ph))
        }
        for (i in 0 until seg) for (j in 0 until seg) {
            val a = p(i, j); val b = p(i + 1, j); val c = p(i + 1, j + 1); val d = p(i, j + 1)
            // Tashqaridan qaraganda soat miliga teskari: orqa yuzlar kesilganda ham shar ko'rinadi.
            for (q in listOf(a, c, b, a, d, c)) { out += q[0] * 0.5f; out += q[1] * 0.5f; out += q[2] * 0.5f; out += q[0]; out += q[1]; out += q[2] }
        }
        return out.toFloatArray()
    }
}

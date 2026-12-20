package uz.m1.v5.kernel.tennis

import uz.m1.v5.kernel.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Zarba turlari (o'zbekcha nomlar ekranda ko'rsatiladi). */
enum class ShotKind(val label: String) {
    SERVE("Uzatish"), SMASH("Smesh"), TOPSPIN("Topspin"), DRIVE("Drayv"), CHOP("Chop"),
    PUSH("Itarish"), BLOCK("Blok"), SIDESPIN("Yon aylanish"),
}

/**
 * Tanilgan zarba. [speedKmh] — to'pning chiqish tezligi, [spinRps] — aylanish (aylanish/s), [topspin] musbat — yuqori aylanish.
 * [confidence] 0..1: raketka sekin yurgan yoki kuzatuv ishonchsiz bo'lsa past (ekranda "taxminan" deyiladi).
 */
data class Shot(val kind: ShotKind, val forehand: Boolean, val speedKmh: Float, val spinRps: Float, val topspin: Float, val confidence: Float) {
    val label get() = (if (kind == ShotKind.SERVE) kind.label else "${if (forehand) "Forhend" else "Bekhend"} ${kind.label.lowercase()}")
}

/**
 * Zarbani raketka harakati va to'pning chiqishidan taniydi. Faqat o'lchangan qiymatlar: raketka tezligi va yo'nalishi,
 * to'pning kirish va chiqish tezligi, aylanishi. O'yinchi −Z tomonga uradi.
 */
object Shots {
    fun classify(paddleVel: Vec3, vIn: Vec3, vOut: Vec3, wOut: Vec3, serve: Boolean, forehand: Boolean): Shot {
        val speed = vOut.length()
        // −Z ga uchayotgan to'pda yuqori aylanish ωx < 0 (to'pning tepasi oldinga aylanadi).
        val top = -wOut.x
        val side = wOut.y
        val spinRps = wOut.length() / (2 * Math.PI.toFloat())
        val ps = paddleVel.length()
        val kind = when {
            serve -> ShotKind.SERVE
            vOut.y < -0.8f && speed > 10f -> ShotKind.SMASH
            ps < 1.0f && speed < 6.5f -> if (top < -40f) ShotKind.PUSH else ShotKind.BLOCK
            abs(side) > 70f && abs(side) > abs(top) -> ShotKind.SIDESPIN
            top > 55f && paddleVel.y > 0.3f -> ShotKind.TOPSPIN
            top < -45f && paddleVel.y < -0.6f -> ShotKind.CHOP
            top < -40f && speed < 7f -> ShotKind.PUSH
            else -> ShotKind.DRIVE
        }
        val conf = (0.35f + ps / 4f).coerceIn(0.35f, 1f)
        return Shot(kind, forehand, speed * 3.6f, spinRps, top, conf)
    }
}

/** O'yin statistikasi va murabbiy maslahati (faqat o'lchanganlardan). */
class ShotStats {
    val counts = IntArray(ShotKind.entries.size)
    var forehand = 0; var backhand = 0
    var total = 0
    var landed = 0
    var fastestKmh = 0f
    var topspinSum = 0f

    fun reset() { counts.fill(0); forehand = 0; backhand = 0; total = 0; landed = 0; fastestKmh = 0f; topspinSum = 0f }

    fun add(s: Shot) {
        counts[s.kind.ordinal]++; total++
        if (s.kind != ShotKind.SERVE) { if (s.forehand) forehand++ else backhand++ }
        if (s.speedKmh > fastestKmh) fastestKmh = s.speedKmh
        topspinSum += s.topspin
    }

    /** To'p raqib tomoniga tushgan zarbalar ulushi, %. */
    val accuracy get() = if (total == 0) 0 else (landed * 100 / total)

    fun summary(): String {
        if (total == 0) return "Zarba yo'q"
        val top = ShotKind.entries.filter { counts[it.ordinal] > 0 }.sortedByDescending { counts[it.ordinal] }.take(3)
            .joinToString(", ") { "${it.label} ${counts[it.ordinal]}" }
        return "Zarbalar: $total (aniqlik $accuracy%) · eng tez ${fastestKmh.toInt()} km/soat · $top"
    }

    /** 1–2 ta maslahat. */
    fun tips(): List<String> {
        val out = ArrayList<String>()
        if (total < 3) return listOf("Ko'proq zarba bering — tahlil uchun kamida 3 ta kerak.")
        if (accuracy < 50) out += "To'pning yarmidan ko'pi stolga tushmadi: sekinroq, raketkani biroz yuqoriga qaratib uring."
        val tops = counts[ShotKind.TOPSPIN.ordinal]
        if (tops * 4 < total && out.size < 2) out += "Topspin kam: urayotganda raketkani pastdan yuqoriga siltang — to'p stolga egilib tushadi."
        if (backhand * 5 < forehand && out.size < 2) out += "Deyarli hammasi forhend: chap tomonga kelgan to'pni bekhend bilan qaytarishni mashq qiling."
        if (fastestKmh < 25f && out.size < 2) out += "Zarbalar sekin: siltashni tezroq va oldinga qiling."
        if (out.isEmpty()) out += "Zo'r! Endi kuchliroq raqib bilan o'ynab ko'ring."
        return out
    }
}

/**
 * AR stol: haqiqiy xonada, o'yinchi oldida, haqiqiy o'lchamda. Real dunyo (ARCore, metr) → o'yin koordinatasi
 * (stol markazi (0, ·, 0), o'yinchi +Z tomonda, raqib −Z). Joylash paytida o'yinchi stolning yaqin chetidan [gap] m orqada.
 */
class TableAnchor(originX: Float, originZ: Float, realYaw: Float, val floorY: Float, val gap: Float = 0.55f) {
    /** O'yin = R(θ)·(real − origin) + (0, −floorY, L + gap); θ = −realYaw: o'yinchi qarab turgan tomon −Z. */
    val theta = -realYaw
    private val ox = originX; private val oz = originZ
    private val c = cos(theta); private val s = sin(theta)

    fun toGame(real: Vec3): Vec3 {
        val dx = real.x - ox; val dz = real.z - oz
        return Vec3(c * dx + s * dz, real.y - floorY, -s * dx + c * dz + Table.L + gap)
    }

    /** Real yo'nalish (vektor) → o'yin yo'nalishi. */
    fun dirToGame(d: Vec3) = Vec3(c * d.x + s * d.z, d.y, -s * d.x + c * d.z)
}

/**
 * AR'da telefon — raketka: raketka kamera oldida [AHEAD] m va [DOWN] m pastda turadi, yuzi kamera qaragan tomonga.
 * Telefonni siltasangiz raketka ham shunday siltanadi (tezlik ARCore joylaridan olinadi).
 */
object PhoneRacket {
    const val AHEAD = 0.38f
    const val DOWN = 0.12f
    /** AR'da raketka qamrovi: kuzatuv 30 Hz va silliqlanadi — diskdan biroz kattaroq. */
    const val REACH = Table.PADDLE_R * 2f

    fun center(eye: Vec3, fwd: Vec3, up: Vec3): Vec3 = eye + fwd * AHEAD - up * DOWN
}

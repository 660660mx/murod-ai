package uz.m1.v5.kernel

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * One Euro filtri (Casiez, Roussel, Vogel, CHI 2012).
 * Sekin harakatda kuchli silliqlaydi (titrash yo'q), tez harakatda deyarli kechikmaydi.
 *
 * @param minCutoff tinch turgandagi kesish chastotasi, Gs. Kichikroq: silliqroq, lekin sekinroq.
 * @param beta tezlik ortganda kesish chastotasi qanchalik ko'tarilishi. Kattaroq: kechikish kamroq.
 */
class OneEuro(
    var minCutoff: Float = 1f,
    var beta: Float = 0f,
    var dCutoff: Float = 1f,
) {
    var value = 0f; private set
    /** Silliqlangan tezlik (birlik/soniya). Bashorat uchun kerak. */
    var velocity = 0f; private set
    var started = false; private set

    fun reset() { started = false; velocity = 0f }

    fun filter(x: Float, dtSec: Float): Float {
        if (!started) { started = true; value = x; velocity = 0f; return x }
        if (dtSec <= 1e-5f) return value
        val rawV = (x - value) / dtSec
        velocity += alpha(dCutoff, dtSec) * (rawV - velocity)
        value += alpha(minCutoff + beta * abs(velocity), dtSec) * (x - value)
        return value
    }

    companion object {
        fun alpha(cutoff: Float, dt: Float): Float {
            val r = (2.0 * PI * cutoff * dt).toFloat()
            return r / (r + 1f)
        }
    }
}

/**
 * Ikki o'lchamli One Euro: tezlik vektor uzunligi bo'yicha hisoblanadi,
 * shuning uchun diagonal harakat ham x/y alohida filtrdagidek "zinapoya" bermaydi.
 */
class OneEuro2(var minCutoff: Float = 1f, var beta: Float = 0f, var dCutoff: Float = 1f) {
    var x = 0f; private set
    var y = 0f; private set
    var vx = 0f; private set
    var vy = 0f; private set
    var started = false; private set

    val speed get() = sqrt(vx * vx + vy * vy)
    val value get() = Vec2(x, y)
    val velocity get() = Vec2(vx, vy)

    fun reset() { started = false; vx = 0f; vy = 0f }

    /** Filtrni bevosita bir nuqtaga qo'yish (masalan, muzlatishdan chiqqanda sakrash bo'lmasligi uchun). */
    fun snapTo(p: Vec2) { x = p.x; y = p.y; vx = 0f; vy = 0f; started = true }

    fun filter(p: Vec2, dtSec: Float): Vec2 {
        if (!started) { snapTo(p); return p }
        if (dtSec <= 1e-5f) return value
        val ad = OneEuro.alpha(dCutoff, dtSec)
        vx += ad * ((p.x - x) / dtSec - vx)
        vy += ad * ((p.y - y) / dtSec - vy)
        val a = OneEuro.alpha(minCutoff + beta * speed, dtSec)
        x += a * (p.x - x)
        y += a * (p.y - y)
        return value
    }
}

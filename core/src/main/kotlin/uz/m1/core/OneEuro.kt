package uz.m1.core

import kotlin.math.PI
import kotlin.math.abs

/**
 * One Euro filtri (Casiez va b., 2012): sekin harakatda titrashni yo'qotadi,
 * tez harakatda kechikishni kamaytiradi.
 */
class OneEuro(private val minCutoff: Float, private val beta: Float, private val dCutoff: Float = 1f) {
    private var x = 0f
    private var dx = 0f
    private var started = false

    fun reset() { started = false; dx = 0f }

    fun filter(value: Float, dtSec: Float): Float {
        if (!started) { started = true; x = value; return value }
        if (dtSec <= 0f) return x
        dx += alpha(dCutoff, dtSec) * ((value - x) / dtSec - dx)
        x += alpha(minCutoff + beta * abs(dx), dtSec) * (value - x)
        return x
    }

    private fun alpha(cutoff: Float, dt: Float): Float {
        val r = (2.0 * PI * cutoff * dt).toFloat()
        return r / (r + 1f)
    }
}

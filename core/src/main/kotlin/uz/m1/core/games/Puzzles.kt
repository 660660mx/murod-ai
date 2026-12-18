package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Tik turgan taxtali boshqotirmalar uchun kamera: taxta markazi nolda, kengligi [half] * 2. */
abstract class WallGame(def: GameDef, private val half: Float, private val halfTall: Float) : TapGame(def) {
    override val camera get() = Pose(Vec3(0f, 0f, 12f)); override val needWide get() = half / 12f; override val needTall get() = halfTall / 12f; override val shadow get() = 8f to 12f
    override val place get() = listOf(Place.SWEET, Place.MOUNTAIN, Place.DUSK, Place.CITY, Place.SPACE)[(stage + def.id) % 5]; override val haze get() = when (place) { Place.SWEET -> Vec3(.78f, .64f, .72f); Place.MOUNTAIN -> Vec3(.60f, .70f, .78f); Place.DUSK -> Vec3(.62f, .34f, .26f); Place.CITY -> Vec3(.06f, .07f, .13f); else -> Vec3(.04f, .04f, .09f) }
    protected fun panel(w: Float, h: Float, y: Float = 0f, c: FloatArray = rgb(.045f, .055f, .085f)) { put(Kit.BOX, Vec3(0f, y, -.6f), floatArrayOf(c[0] * 3, c[1] * 3, c[2] * 3, 1f), Vec3(w + .5f, h + .5f, .5f), rough = .3f); put(Kit.BOX, Vec3(0f, y, -.5f), c, Vec3(w + .1f, h + .1f, .5f), rough = .8f) }
}

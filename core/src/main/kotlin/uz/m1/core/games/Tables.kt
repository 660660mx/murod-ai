package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ======================== Karta stoli ========================

abstract class GridRules : Rules() { override val seats = 2; abstract fun at(s: Int): Int; abstract val tip: String; override val turn get() = if (white) 0 else 1; abstract val white: Boolean }

class ChessRules(val s: ChessState, private val seen: HashMap<Int, Int> = HashMap(), private val odds: Int = 0) : GridRules() {
    override val white get() = s.white; private val l by lazy(LazyThreadSafetyMode.NONE) { s.moves() }; private var list: List<ChessState.Move>? = null; private val all get() = list ?: s.moves().also { list = it }
    override fun at(s: Int) = this.s.b[s]
    override val over get() = all.isEmpty() || s.half >= 100 || seen.values.any { it >= 3 } || s.b.none { abs(it) in intArrayOf(1, 4, 5) } && s.b.count { abs(it) in 2..3 } <= 1
    override fun legal() = all.filter { it.promo == 0 || it.promo == 5 }.map { "${it.from}-${it.to}" }
    override fun play(m: String) { val (a, b) = m.split("-").map { it.toInt() }; s.play(all.first { it.from == a && it.to == b && (it.promo == 0 || it.promo == 5) }); list = null; seen.merge(s.b.contentHashCode() * 31 + (if (s.white) 1 else 0) + s.castle * 7 + s.ep, 1, Int::plus) }
    override fun copy() = ChessRules(s.copy(), HashMap(seen))
    override fun worth(seat: Int) = if (all.isEmpty() && s.inCheck()) (if (seat == turn) -1f else 1f) else 0f
    override fun think(level: Int, r: Random) = s.copy().best(level.coerceAtMost(2), r)!!.let { "${it.from}-${it.to}" }
    override val tip get() = if (all.isEmpty()) (if (s.inCheck()) "Mot!" else "Pat: durang") else if (over) "Durang" else if (s.inCheck()) "Shoh!" else ""
}
class CheckersRules(var s: CheckersState, private var quiet: Int = 0) : GridRules() {
    override val white get() = s.white; private var list: List<CheckersState.Move>? = null; private val all get() = list ?: s.moves().also { list = it }
    override fun at(s: Int) = this.s.b[s]
    override val over get() = all.isEmpty() || quiet > 40
    private fun text(m: CheckersState.Move) = m.path.joinToString("-")
    override fun legal() = all.map { text(it) }.distinct()
    override fun play(m: String) { val k = all.first { text(it) == m }; quiet = if (k.taken.isEmpty()) quiet + 1 else 0; s = s.play(k); list = null }
    override fun copy() = CheckersRules(s.copy(), quiet)
    override fun worth(seat: Int) = if (all.isEmpty()) (if (seat == turn) -1f else 1f) else 0f
    override fun think(level: Int, r: Random) = text(s.copy().best(level.coerceAtMost(2), r)!!)
    override val tip get() = if (over) (if (all.isEmpty()) "Yurish qolmadi" else "Durang") else if (all[0].taken.isNotEmpty()) "Urish majburiy" else ""
}

class GridTable(def: GameDef, private val chess: Boolean) : Turns<GridRules>(def) {
    override fun deal(r: Random, seats: Int): GridRules = if (chess) ChessRules(ChessState().also { if (!online) { if (stage == 0) it.b[59] = 0; if (stage == 1) it.b[56] = 0; if (stage <= 1) it.castle = it.castle and 3 } }) else CheckersRules(CheckersState().also { if (!online && stage == 0) for (k in listOf(60, 62, 58)) if (it.b[k] < 0) it.b[k] = 0 })
    override val meshes get() = ALL
    override val camera get() = look(Vec3(0f, 11.2f, 7.4f), Vec3(0f, 0f, .25f)); override val needWide get() = .385f; override val needTall get() = .40f; override val shadow get() = 5.5f to 13f
    override val place get() = listOf(Place.SWEET, Place.MOUNTAIN, Place.DUSK, Place.CITY, Place.SPACE)[stage]; override val haze get() = listOf(Vec3(.74f, .60f, .66f), Vec3(.56f, .66f, .74f), Vec3(.56f, .32f, .24f), Vec3(.06f, .07f, .13f), Vec3(.04f, .04f, .09f))[stage]
    private var pick = -1; private var anim: Triple<Int, Int, Float>? = null; private var lost = ArrayList<Int>(); private var hold = false
    override fun fresh() { pick = -1; anim = null; lost.clear(); hold = false; if (stage == 4 && !online) left = 600f }
    private fun spot(s: Int): Vec3 { val f = me == 1; val x = (if (f) 7 - s % 8 else s % 8) - 3.5f; val z = 3.5f - (if (f) 7 - s / 8 else s / 8); return Vec3(x, 0f, z) }
    private fun ends(a: Int) = g.legal().map { it.split("-") }.filter { it[0].toInt() == a }
    override fun targets() { if (!mine) return; val from = g.legal().map { it.substringBefore('-').toInt() }.toSet(); if (pick >= 0) for (m in ends(pick)) spots += Spot(m.last().toInt(), spot(m.last().toInt()), .5f); if (!hold) for (s in from) spots += Spot(s, spot(s) + Vec3(0f, .25f, 0f), .48f) }
    override fun tap(id: Int) { val m = if (pick >= 0) ends(pick).firstOrNull { it.last().toInt() == id } else null; if (m != null) { commit(m.joinToString("-")); pick = -1; hold = false } else { pick = if (pick == id) -1 else id; hold = pick >= 0; play(Sound.CLICK) } }
    override fun tick(dt: Float) { super.tick(dt); if (c.release && hold) { if (mine && hover >= 0 && hover != pick && ends(pick).any { it.last().toInt() == hover }) tap(hover) else hold = false }; anim?.let { (a, b, t) -> anim = if (t > 1) null else Triple(a, b, t + dt * 3.2f) } }
    override fun before(seat: Int, m: String) { val p = m.split("-").map { it.toInt() }; if (g.at(p.last()) != 0) lost += g.at(p.last()); anim = Triple(p.first(), p.last(), 0f) }
    override fun after(seat: Int, m: String) = play(Sound.WOOD)
    override fun paint(i: GameInput) {
        put(Kit.SOFT, Vec3(0f, -.26f, 0f), rgb(.11f, .05f, .02f), Vec3(9.1f, .42f, 9.1f), rough = .3f); val l = lastMove.split("-").mapNotNull { it.toIntOrNull() }
        for (s in 0..63) { val dark = (s / 8 + s % 8) % 2 == 0; box(spot(s) + Vec3(0f, -.04f, 0f), Vec3(.985f, .08f, .985f), if (s in l) rgb(.42f, .38f, .10f) else if (dark) rgb(.17f, .075f, .03f) else rgb(.66f, .48f, .28f), rough = .28f) }
        if (mine) { if (hover >= 0) put(Kit.CYL, spot(hover) + Vec3(0f, .02f, 0f), BLUE, Vec3(.94f, .04f, .94f), glow = .8f); if (pick >= 0) { put(Kit.CYL, spot(pick) + Vec3(0f, .025f, 0f), GOLD, Vec3(.94f, .04f, .94f), glow = .8f); for (m in ends(pick)) { val t = m.last().toInt(); if (g.at(t) != 0) put(Kit.RING, spot(t) + Vec3(0f, .04f, 0f), RED, Vec3(.95f, .95f, .95f), FLAT, glow = 1f) else put(Kit.CYL, spot(t) + Vec3(0f, .02f, 0f), GREEN, Vec3(.36f, .05f, .36f), glow = .8f) } } }
        for (s in 0..63) { val p = g.at(s); if (p == 0) continue; var at = spot(s); anim?.let { (a, b, t) -> if (s == b) { val k = smoothstep(0f, 1f, t); at = lerp(spot(a), spot(b), k) + Vec3(0f, 2.4f * k * (1 - k), 0f) } }; if (s == pick) { at += Vec3(0f, .35f, 0f); if (hold && c.act) cursor?.let { at = Vec3(it.x.coerceIn(-4.2f, 4.2f), .55f, it.z.coerceIn(-4.2f, 4.2f)) } }; piece(p, at, if (s == pick) .3f else 0f) }
        lost.forEachIndexed { k, p -> val mineSide = p < 0; piece(p, Vec3((k % 8 - 3.5f) * .62f, -.3f, if (mineSide) 5.6f + k / 8 * .7f else -5.6f - k / 8 * .7f), 0f, .55f) }
        paintKeys(); goal = (if (g.over) "" else if (g.turn == me) "Siz yurasiz" else "${name(g.turn)} o‘ylayapti") + (if (g.tip.isEmpty()) "" else "  ·  ${g.tip}")
    }
    private fun piece(p: Int, at: Vec3, glow: Float, z: Float = 1f) { val col = if (p > 0) rgb(.80f, .67f, .47f) else rgb(.045f, .03f, .026f); val s = ONE * (30f * z); if (chess) draw(100 + abs(p), Pose(at, if (abs(p) == 2) axisY(rad(if (p > 0 == (me == 0)) 90f else -90f)) else Quat.IDENTITY), col, 0f, .26f, glow, s) else { put(Kit.CYL, at + Vec3(0f, .11f * z, 0f), col, Vec3(.80f, .20f, .80f) * z, rough = .3f, glow = glow); put(Kit.RING, at + Vec3(0f, .21f * z, 0f), floatArrayOf(col[0] * .7f + .02f, col[1] * .7f + .02f, col[2] * .7f + .02f, 1f), Vec3(.52f, .52f, .4f) * z, FLAT); if (abs(p) == 2) { put(Kit.CYL, at + Vec3(0f, .30f * z, 0f), col, Vec3(.72f, .18f, .72f) * z, rough = .3f); flat("★", at + Vec3(0f, .41f * z, 0f), .5f * z, GOLD) } } }
    override fun finish() { val w = g.worth(me); if (w > 0) win(650 + stage * 80) else if (w == 0f) win(300) else lose() }
    private companion object { val ALL by lazy { Kit.meshes + (1..6).associate { 100 + it to Chess.piece(it) } } }
}

// ======================== Ludo ========================

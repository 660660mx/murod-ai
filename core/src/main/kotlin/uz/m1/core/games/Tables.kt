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

/** Hamma karta o'yini uchun stol: kartalar o'zi uchib joyiga boradi, yurish mumkin bo'lgani ko'tarilib turadi. */
class CardTable(def: GameDef, private val start: Float = -1f, private val count: (Int) -> Int = { def.seats.last }, private val make: (stage: Int, seats: Int, seed: Long) -> CardRules) : Turns<CardRules>(def) {
    override val seatsWanted get() = count(stage)
    override fun deal(r: Random, seats: Int) = make(stage, seats, r.nextLong())
    private var tall = true
    override val camera get() = look(Vec3(0f, 15.2f, if (tall) 6.4f else 5.0f), Vec3(0f, 0f, if (tall) .15f else .5f))
    override val needWide get() = .345f; override val needTall get() = if (tall) .56f else .395f
    override val place get() = Place.CITY; override val haze get() = Vec3(.05f, .06f, .10f); override val shadow get() = 8f to 15f
    private class Fly(var p: Vec3, var s: Float, var a: Float); private val fly = HashMap<Int, Fly>(); private var seen = 0; private var noteFor = 0f; private var noteText = ""; private var lap = 0; private var showEnd = 0f; private var endCards = emptyList<Pair<Int, Int>>()
    private val zHand get() = if (tall) 6.1f else 4.6f
    override fun fresh() { fly.clear(); noteFor = 2f; noteText = g.note; lap = 0; showEnd = 0f }
    override fun after(seat: Int, m: String) {
        play(if (m[0] == 'c') Sound.CLICK else Sound.TURN); if (g.note != noteText && g.note.isNotEmpty()) { noteText = g.note; noteFor = 2.2f }
        if (g.lap != lap || g.over) { lap = g.lap; waitFor(2.6f); showEnd = 2.4f; endCards = g.last.zip(g.lastBy); noteFor = 2.6f } else if (g is TrickRules && g.table.isEmpty() && g.last.isNotEmpty() && m[0] == 'c') { waitFor(1.05f); showEnd = 1.0f; endCards = g.last.zip(g.lastBy) }
    }
    private fun rel(seat: Int) = ((seat - me) % g.seats + g.seats) % g.seats
    /** O'yinchi o'tirgan tomon: 0 — biz pastda. */
    private fun side(seat: Int): Vec3 { val k = rel(seat); val top = if (tall) -6.3f else -4.6f; val w = if (tall) 3.9f else 8.6f
        return when { k == 0 -> Vec3(0f, 0f, zHand); g.seats == 2 -> Vec3(0f, 0f, top); g.seats == 3 -> Vec3(if (k == 1) -w * .72f else w * .72f, 0f, top + (if (tall) .2f else .6f)); k == 2 -> Vec3(0f, 0f, top); else -> Vec3(if (k == 1) -w else w, 0f, if (tall) -2.9f else -1.3f) } }
    private fun slots(n: Int, wide: Float, size: Float): List<Pair<Float, Int>> { val per = if (n <= 8 || !tall) n else (n + 1) / 2; return List(n) { i -> val row = i / max(1, per); val m = if (row == 0) per else n - per; val step = min(size * 1.02f, (wide - size) / max(1, m - 1)); ((i % max(1, per)) - (m - 1) / 2f) * step to row } }
    private fun mySeatCards() = if (mine && g.from != me && g.open(g.from)) g.from else me
    private fun handAt(seat: Int): List<Vec3> { val h = g.hands[seat]; val big = seat == me; val base = side(seat); if (big) { val rows = if (h.size > 8 && tall) 2 else 1; return slots(h.size, if (tall) 9.6f else 15.5f, HAND).map { (x, r) -> Vec3(x, .02f + r * .05f, zHand - (rows - 1 - r) * 1.55f) } }
        if (g.open(seat)) { val per = if (tall) 7 else 13; return h.indices.map { i -> val m = min(per, h.size - i / per * per); Vec3(((i % per) - (m - 1) / 2f) * 1.26f, .05f + i / per * .03f, (if (tall) 1.35f else 2.1f) + (i / per) * 1.3f) } }
        return h.indices.map { i -> base + Vec3((i - (h.size - 1) / 2f) * min(.34f, 2.2f / max(1, h.size)), .02f + i * .012f, 0f) } }
    private fun tableAt(list: List<Int>, by: List<Int>): List<Pair<Vec3, Float>> = list.indices.map { i -> val mid = if (tall) -1.9f else -1.0f; when (g) {
        is TrickRules -> { val s = side(by[i]); val d = Vec3(s.x, 0f, s.z - mid).normalized(); Vec3(d.x * 1.55f, .03f + i * .02f, mid + d.z * 1.25f) to 1.3f }
        is ShedRules -> { val k = i * 37 % 7 - 3; Vec3(.95f + k * .05f, .02f + min(i, 30) * .012f, mid + (i * 13 % 5 - 2) * .05f) to 1.35f }
        is RummyRules -> Vec3(.95f, .02f + min(i, 40) * .010f, mid) to 1.35f
        is DurakRules -> { val n = (list.size + 1) / 2; val per = 3; val q = i / 2; val row = q / per; val m = min(per, n - row * per); Vec3((q % per - (m - 1) / 2f) * 2.15f + (i % 2) * .42f, .03f + (i % 2) * .03f, mid - .7f + row * 2.1f + (i % 2) * .40f) to 1.2f }
        is BuraRules -> { val n = if (g.v[3] == 2) g.v[2] else list.size; Vec3(((i % max(1, n)) - (n - 1) / 2f) * 1.7f, .03f, mid + (if (i < n) -.95f else .95f)) to 1.3f }
        else -> Vec3((i - (max(list.size, if (g is PokerRules) 5 else 2) - 1) / 2f) * (if (tall) 1.62f else 1.8f), .03f, mid) to 1.4f } }
    private val stockAt get() = Vec3(if (g is ShedRules || g is RummyRules) -.95f else if (tall) -4.1f else -5.6f, .02f, if (tall) -1.9f else -1f)

    override fun targets() {
        if (!mine) return; val l = g.legal(); val seat = mySeatCards(); val at = handAt(seat)
        for ((i, c0) in g.hands[seat].withIndex()) if ("c$c0" in l) spots += Spot(c0, at[i], HAND * .5f)
        if ("stock" in l) { spots += Spot(-10, stockAt, .9f); spots += Spot(-11, Vec3(.95f, .1f, stockAt.z), .9f) }; if ("draw" in l) spots += Spot(-12, stockAt, .9f)
        val b = l.filter { it[0] != 'c' }; if (b.isEmpty()) return; val per = if (b.size > 8) (if (tall) 5 else 7) else if (b.size > 5) (if (tall) 4 else 8) else if (tall && b.any { g.label(it).length > 9 }) 3 else 5; val rows = (g.hands[me].size > 8 && tall); keyRow(b.map { Triple(it, g.label(it), if (it in listOf("pas", "fold", "take", "pass", "stand")) rgb(.30f, .10f, .09f) else if (it[0] == 'k' || it == "all") GOLD else rgb(.06f, .24f, .42f)) }, Vec3(0f, .25f, zHand - (if (rows) 3.35f else 2.0f)), if (tall) 9.6f else 13f, .92f, per)
    }
    override fun tap(id: Int) { if (id >= 0) commit("c$id") else commit(when (id) { -10 -> "stock"; -11 -> "pile"; else -> "draw" }) }
    override fun key(id: String) = commit(id)
    override fun finish() { if (start >= 0) { val s = g.worth(me); add((s - start).toInt().coerceAtLeast(0)); if (s > start) win(350 + stage * 70) else lose() } else super.finish() }

    override fun paint(i: GameInput) {
        tall = i.view.height > i.view.width; noteFor -= i.dt; showEnd -= i.dt; val green = listOf(rgb(.03f, .17f, .10f), rgb(.05f, .10f, .24f), rgb(.22f, .05f, .06f), rgb(.10f, .07f, .20f), rgb(.05f, .05f, .055f))[stage]
        box(Vec3(0f, -.45f, 0f), Vec3(if (tall) 12.4f else 25f, .8f, if (tall) 25f else 14.5f), rgb(.16f, .07f, .03f), rough = .35f); put(Kit.SOFT, Vec3(0f, -.08f, 0f), green, Vec3(if (tall) 11.6f else 24f, .16f, if (tall) 24.2f else 13.7f), rough = .95f)
        val mid = if (tall) -1.9f else -1f; put(Kit.RING, Vec3(0f, .012f, mid), floatArrayOf(green[0] * 2.2f, green[1] * 2.2f, green[2] * 2.2f, 1f), Vec3(6.6f, 6.6f, .3f), FLAT)
        val k = min(1f, i.dt * 11); val want = HashMap<Int, Triple<Vec3, Float, Boolean>>(); val legal = if (mine) g.legal() else emptyList(); val seat = mySeatCards()
        fun add(c0: Int, p: Vec3, s: Float, up: Boolean) { want[c0] = Triple(p, s, up) }
        for (s in 0 until g.seats) { val at = handAt(s); for ((j, c0) in g.hands[s].withIndex()) { val play = s == seat && "c$c0" in legal; val lift = if (s == me || s == seat) (if (c0 == hover && play) .62f else if (play && legal.count { it[0] == 'c' } < g.hands[s].size) .24f else 0f) else 0f; add(c0, at[j] + Vec3(0f, lift * .5f + (if (c0 == hover && play) .5f else 0f), -lift), if (s == me) HAND * (if (c0 == hover && play) 1.14f else 1f) else if (g.open(s)) 1.2f else .95f, s == me || g.open(s)) } }
        val end = showEnd > 0 && endCards.isNotEmpty(); val list = if (end) endCards.map { it.first } else g.table; val who = if (end) endCards.map { it.second } else g.by; val at = tableAt(list, who); val from = if (g is ShedRules || g is RummyRules) max(0, list.size - 8) else 0; for (j in from until list.size) add(list[j], at[j].first, at[j].second, !(g is BlackjackRules && !end && j == 1 && g.v[0] == 1))
        for ((c0, w) in want) { val f = fly.getOrPut(c0) { Fly(stockAt + Vec3(0f, .4f, 0f), 1f, 0f) }; f.p = lerp(f.p, w.first, k) + Vec3(0f, if ((f.p - w.first).length() > .8f) .02f else 0f, 0f); f.s = lerp(f.s, w.second, k); card(c0, f.p, f.s, w.third, if (w.third && mine && c0 in g.hands[seat] && "c$c0" !in legal && legal.any { it[0] == 'c' }) .55f else 1f, c0 == hover) }; fly.keys.retainAll(want.keys)
        if (g.stock.isNotEmpty() && g !is BlackjackRules && g !is PokerRules) { for (j in 0 until min(6, g.stock.size)) draw(Kit.CARD, Pose(stockAt + Vec3(0f, j * .03f, 0f)), BACK, 0f, .4f, if (hover == -10 || hover == -12) .6f else 0f, ONE * (1.35f * U)); put(Kit.CARD, stockAt + Vec3(0f, min(6, g.stock.size) * .03f - .015f, 0f), BACK2, Vec3(1.1f, 1.35f, 1.16f) * U, rough = .5f); flat("◆", stockAt + Vec3(0f, min(6, g.stock.size) * .03f + .005f, 0f), .6f, GOLD); if (g is DurakRules || g is BuraRules) { val t = if (g is DurakRules) g.v[5] else g.v[8]; if (t in g.stock) card(t, stockAt + Vec3(.75f, -.004f, 0f), 1.25f, true, 1f, false) } }
        if (g.trump >= 0) { val p = Vec3(if (tall) -4.2f else -8.6f, .05f, if (tall) .4f else 2.1f); put(Kit.CYL, p, DARK, Vec3(1.2f, .06f, 1.2f)); flat(Cards.SUITS[g.trump].toString(), p + Vec3(0f, .05f, 0f), .95f, if (g.trump in 1..2) RED else INKW) }
        (g as? PokerRules)?.let { for (j in 0 until min(14, 2 + it.pot / 60)) put(Kit.COIN, Vec3(-.9f + (j % 4) * .6f, .06f + (j / 4) * .075f, mid + 1.75f), PAINT[j % 4], Vec3(.52f, .52f, .52f), FLAT, rough = .35f) }
        for (s in 0 until g.seats) { val on = !g.over && g.turn == s; val b = side(s); val p = if (s == me) Vec3(0f, .04f, zHand + 1.45f) else b + Vec3(0f, .04f, if (tall || rel(s) == 2) -1.35f else -1.35f); val w = if (s == me) 5.6f else 2.9f; put(Kit.SOFT, p, if (on) rgb(.10f, .34f, .20f) else rgb(.035f, .045f, .06f), Vec3(w, .10f, .86f), glow = if (on) .5f + .2f * sin(time * 5) else 0f); val inf = g.info(s); if (s == me) flat("Siz  ·  $inf", p + Vec3(0f, .09f, 0f), .44f, WHITE, 5.3f) else { flat(name(s), p + Vec3(0f, .09f, -.19f), .36f, if (g.team(s) == g.team(me) && g.team(0) != g.team(1)) GOLD else WHITE, 2.7f); flat(inf, p + Vec3(0f, .09f, .20f), .31f, rgb(.62f, .72f, .80f), 2.7f) } }
        if (noteFor > 0 && noteText.isNotEmpty()) { val p = Vec3(0f, .9f, mid + (if (tall) 2.6f else 1.9f)); put(Kit.SOFT, p, rgb(.02f, .03f, .05f), Vec3(min(9.8f, noteText.length * .36f + 1), .12f, .95f)); flat(noteText, p + Vec3(0f, .09f, 0f), .52f, GOLD, 9f) }
        paintKeys(); goal = (if (g.over) g.note else if (mine) "Navbat sizda. " else if (g.turn != me) "${name(g.turn)} o‘ylayapti. " else "") + (if (g.over) "" else g.title)
    }
    private fun card(c0: Int, p: Vec3, s: Float, up: Boolean, dim: Float, hot: Boolean) {
        val z = s * U; val w = floatArrayOf(.86f * dim, .85f * dim, .80f * dim, 1f); draw(Kit.CARD, Pose(p), if (up) w else BACK, 0f, .45f, if (hot) .25f else .05f, Vec3(z, z * 2f, z)); val y = p.y + .013f * s
        if (!up) { put(Kit.CARD, Vec3(p.x, p.y + .004f, p.z), BACK2, Vec3(z * .82f, z * 2f, z * .86f), rough = .5f); flat("◆", Vec3(p.x, y + .012f, p.z), s * .5f, GOLD); return }
        val s0 = Cards.suit(c0); val ink = if (s0 in 1..2) rgb(.72f * dim, .02f, .02f) else rgb(.015f, .015f, .02f); val suit = Cards.SUITS[s0].toString()
        flat(Cards.face(c0), Vec3(p.x - s * .30f, y, p.z - s * .46f), s * .42f, ink, s * .36f); flat(suit, Vec3(p.x - s * .30f, y, p.z - s * .12f), s * .30f, ink); flat(suit, Vec3(p.x + s * .13f, y, p.z + s * .22f), s * .74f, ink)
    }
    private companion object { const val U = 15.87f; const val HAND = 1.42f; val BACK = rgb(.78f, .76f, .70f); val BACK2 = rgb(.06f, .12f, .40f) }
}

// ======================== Shaxmat va shashka ========================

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

class LudoRules(override val seats: Int, val men: Int, private var seed: Long) : Rules() {
    var pos = Array(seats) { IntArray(men) { -1 } }; var dice = 0; var cur = 0; var six = 0; var done = false; var last = 0
    override val turn get() = cur
    override val over get() = done
    private fun next() { cur = (cur + 1) % seats; six = 0 }
    fun can(p: Int, k: Int): Boolean { val q = pos[p][k]; return if (q < 0) dice == 6 else q + dice <= 56 && q != 56 }
    override fun legal(): List<String> = if (dice == 0) listOf("roll") else (0 until men).filter { can(cur, it) }.map { "t$it" }.ifEmpty { listOf("pass") }
    fun cell(p: Int, q: Int) = (q + p * 13) % 52
    fun safe(cell: Int) = cell % 13 == 0 || cell % 13 == 8
    override fun play(m: String) {
        if (m == "roll") { seed = seed * 6364136223846793005L + 1442695040888963407L; dice = ((seed ushr 33) % 6).toInt() + 1; last = dice; return }
        if (m == "pass") { val again = dice == 6 && six < 2; dice = 0; if (again) six++ else next(); return }
        val k = m.drop(1).toInt(); val d = dice; pos[cur][k] = if (pos[cur][k] < 0) 0 else pos[cur][k] + d; var hit = false; val q = pos[cur][k]
        if (q in 0..50) { val c = cell(cur, q); if (!safe(c)) for (p in 0 until seats) if (p != cur) for (j in 0 until men) if (pos[p][j] in 0..50 && cell(p, pos[p][j]) == c) { pos[p][j] = -1; hit = true } }
        dice = 0; if (pos[cur].all { it == 56 }) { done = true; return }; if ((d == 6 || hit || q == 56) && six < 2) six++ else next()
    }
    override fun copy() = LudoRules(seats, men, seed).also { o -> o.pos = Array(seats) { pos[it].copyOf() }; o.dice = dice; o.cur = cur; o.six = six; o.done = done; o.last = last }
    override fun worth(seat: Int) = pos[seat].sumOf { it + 1 }.toFloat() - (0 until seats).filter { it != seat }.sumOf { p -> pos[p].sumOf { it + 1 } } / (seats - 1f) + if (pos[seat].all { it == 56 }) 400f else 0f
    override fun think(level: Int, r: Random): String { val l = legal(); if (l.size == 1) return l[0]; if (level == 0 && r.nextBoolean()) return l.random(r); val me = cur; return l.maxByOrNull { m -> val g = copy(); g.play(m); val k = m.drop(1).toInt(); val q = g.pos[me][k]; g.worth(me) * 1f + (if (q in 0..50 && safe(cell(me, q))) 9 else 0) + (if (q == 56) 20 else 0) - if (q in 1..50 && !safe(cell(me, q)) && (0 until seats).any { p -> p != me && pos[p].any { it in 0..50 && (cell(me, q) - cell(p, it) + 52) % 52 in 1..6 } }) q * .5f else 0f }!! }
}
class LudoTable(def: GameDef) : Turns<LudoRules>(def) {
    override val seatsWanted get() = listOf(2, 3, 4, 4, 4)[stage]
    override fun deal(r: Random, seats: Int) = LudoRules(seats, listOf(1, 2, 2, 3, 4)[stage], r.nextLong())
    override val camera get() = look(Vec3(0f, 19f, 8.5f), Vec3(0f, 0f, .7f)); override val needWide get() = .39f; override val needTall get() = .45f; override val shadow get() = 9f to 20f
    private var roll = 0f; private val show = HashMap<Int, Vec3>()
    override fun fresh() { show.clear(); roll = 0f }
    private val turn get() = axisY((1 + me) * PI.toFloat() / 2)
    /** Taxta shunday buriladiki, o'z uyimiz doim pastda chapda. */
    private fun w(x: Int, y: Int): Vec3 { var a = x - 7; var b = y - 7; repeat(1 + me) { val t = a; a = b; b = -t }; return Vec3(a.toFloat(), 0f, b.toFloat()) }
    private fun spot(p: Int, k: Int, q: Int): Vec3 = when { q < 0 -> { val h = YARD[p]; w(h.first, h.second) + Vec3((k % 2) * 2f - 1f, 0f, (k / 2) * 2f - 1f) }; q > 50 -> { val s = q - 50; val (x, y) = when (p) { 0 -> s to 7; 1 -> 7 to s; 2 -> 14 - s to 7; else -> 7 to 14 - s }; w(x, y) }; else -> PATH[g.cell(p, q)].let { w(it.first, it.second) } }
    override fun targets() { if (!mine) return; val l = g.legal(); for (k in 0 until g.men) if ("t$k" in l) spots += Spot(k, show[me * 8 + k] ?: spot(me, k, g.pos[me][k]), .8f); if ("roll" in l) { keys += Key("roll", "Tashlash", Vec3(0f, .4f, 9.6f), 5f, 1.5f, GREEN); spots += Spot(99, Vec3(0f, .5f, 0f), 1.4f) }; if ("pass" in l) keys += Key("pass", "O‘tkazish", Vec3(0f, .4f, 9.6f), 5f, 1.5f, rgb(.14f, .20f, .28f)) }
    override fun tap(id: Int) = commit(if (id == 99) "roll" else "t$id")
    override fun key(id: String) = commit(id)
    override fun after(seat: Int, m: String) { if (m == "roll") { roll = 1f; play(Sound.STONE) } else play(Sound.WOOD) }
    override fun paint(i: GameInput) {
        roll = max(0f, roll - i.dt * 1.8f); put(Kit.SOFT, Vec3(0f, -.35f, 0f), rgb(.82f, .80f, .74f), Vec3(16f, .6f, 16f), rough = .5f)
        for (p in 0..3) { val h = YARD[p]; put(Kit.SOFT, w(h.first, h.second) + Vec3(0f, -.02f, 0f), COL[p], Vec3(5.6f, .14f, 5.6f), rough = .5f); put(Kit.SOFT, w(h.first, h.second) + Vec3(0f, .03f, 0f), WHITE, Vec3(4f, .12f, 4f)); if (p < g.seats) flat(name(p), w(h.first, h.second) + Vec3(0f, .07f, if (w(h.first, h.second).z < 0) -2.35f else 2.35f), .72f, WHITE, 5f); for (s in 1..5) box(spotHome(p, s) + Vec3(0f, 0f, 0f), Vec3(.94f, .08f, .94f), COL[p]) }
        for ((k, q) in PATH.withIndex()) { box(w(q.first, q.second), Vec3(.94f, .08f, .94f), if (k % 13 == 0) COL[k / 13] else WHITE, rough = .5f); if (k % 13 == 8) flat("★", w(q.first, q.second) + Vec3(0f, .06f, 0f), .8f, STEEL) }
        for (p in 0..3) put(Kit.PRISM, Vec3(0f, .02f, 0f) + (turn * axisY(p * -PI.toFloat() / 2)).rotate(Vec3(-.95f, 0f, 0f)), COL[p], Vec3(2.7f, 1.8f, .1f), turn * axisY(-p * PI.toFloat() / 2 - PI.toFloat() / 2) * FLAT)
        for (p in 0 until g.seats) for (k in 0 until g.men) { val id = p * 8 + k; val same = (0 until g.seats).flatMap { a -> (0 until g.men).map { a to it } }.filter { (a, b) -> a * 8 + b != id && (spot(a, b, g.pos[a][b]) - spot(p, k, g.pos[p][k])).length() < .1f }; val off = if (same.isEmpty()) ZERO else Vec3(((id * 5) % 3 - 1) * .24f, 0f, ((id * 3) % 3 - 1) * .24f); val to = spot(p, k, g.pos[p][k]) + off; val at = lerp(show[id] ?: to, to, min(1f, i.dt * 8)); show[id] = at; val hot = mine && p == me && "t$k" in g.legal(); val up = if (hot) .18f * abs(sin(time * 5)) else 0f
            put(Kit.CYL, at + Vec3(0f, .10f + up, 0f), COL[p], Vec3(.66f, .12f, .66f), rough = .25f); put(Kit.CONE, at + Vec3(0f, .55f + up, 0f), COL[p], Vec3(.52f, .95f, .52f), rough = .25f, glow = if (hot) .4f else 0f); ball(at + Vec3(0f, 1.0f + up, 0f), .44f, COL[p], .2f, if (hot && hover == k) 1f else 0f) }
        val d = g.last.coerceAtLeast(1); val q = if (roll > 0) axisX(roll * 14) * axisZ(roll * 11) else FACE[d - 1]; val at = Vec3(0f, 1.15f + sin(roll * PI.toFloat()) * 2.5f, 0f); put(Kit.SOFT, at, WHITE, Vec3(1.5f, 1.5f, 1.5f), q, rough = .2f, glow = if (g.dice > 0) .15f else 0f)
        for (f in 0..5) { val n = FACE[f].inverse().rotate(Vec3(0f, 1f, 0f)); val u = FACE[f].inverse().rotate(Vec3(1f, 0f, 0f)); val v = FACE[f].inverse().rotate(Vec3(0f, 0f, 1f)); for ((a, b) in PIPS[f]) ball(at + q.rotate(n * .745f + u * (a * .38f) + v * (b * .38f)), .25f, if (f == 0) RED else DARK, .2f) }
        paintKeys(); goal = if (g.over) "Tugadi" else if (g.turn == me) (if (g.dice == 0) "Soqqa tashlang" else "${g.dice} tushdi. Donani tanlang") else "${name(g.turn)} yuryapti"
    }
    private fun spotHome(p: Int, s: Int) = when (p) { 0 -> w(s, 7); 1 -> w(7, s); 2 -> w(14 - s, 7); else -> w(7, 14 - s) }
    override val pace get() = .55f
    private companion object {
        val COL = listOf(rgb(.80f, .08f, .06f), rgb(.06f, .55f, .16f), rgb(.95f, .66f, .06f), rgb(.06f, .28f, .85f)); val YARD = listOf(2 to 2, 12 to 2, 12 to 12, 2 to 12)
        val PATH = (1..5).map { it to 6 } + (5 downTo 0).map { 6 to it } + listOf(7 to 0) + (0..5).map { 8 to it } + (9..13).map { it to 6 } + listOf(14 to 6, 14 to 7, 14 to 8) + (13 downTo 9).map { it to 8 } + (9..14).map { 8 to it } + listOf(7 to 14) + (14 downTo 9).map { 6 to it } + (5 downTo 1).map { it to 8 } + listOf(0 to 8, 0 to 7, 0 to 6)
        val H = PI.toFloat() / 2; val FACE = listOf(Quat.IDENTITY, axisX(H), axisZ(H), axisZ(-H), axisX(-H), axisX(2 * H))
        val PIPS = listOf(listOf(0 to 0), listOf(-1 to -1, 1 to 1), listOf(-1 to -1, 0 to 0, 1 to 1), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1, 0 to 0), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1, -1 to 0, 1 to 0))
    }
}

// ======================== Domino ========================

class DominoRules(n: Int, seed: Long, deals: Int) : CardRules(n, seed, deals) {
    /** Zanjir: tosh raqami * 2 + teskariligi. */
    val chain get() = table
    init { dealIt() }
    override fun blank() = DominoRules(seats, seed, deals)
    private fun dealIt() { seed = seed * 31 + 17; stock = ArrayList((0..27).shuffled(Random(seed))); table.clear(); by.clear(); for (i in 0 until seats) { hands[i].clear(); give(i, 7) }; v[1] = 0; cur = (0 until seats).maxByOrNull { p -> hands[p].maxOf { if (A[it] == B[it]) 10 + A[it] else 0 } }!! }
    override fun sort(seat: Int) { hands[seat].sort() }
    private val left get() = table.first().let { if (it % 2 == 0) A[it / 2] else B[it / 2] }; private val right get() = table.last().let { if (it % 2 == 0) B[it / 2] else A[it / 2] }
    override fun legal(): List<String> { if (table.isEmpty()) return hands[cur].map { "R$it" }; val l = ArrayList<String>(); for (t in hands[cur]) { if (A[t] == left || B[t] == left) l += "L$t"; if (A[t] == right || B[t] == right) l += "R$t" }; return if (l.isNotEmpty()) l else if (stock.isNotEmpty()) listOf("draw") else listOf("pass") }
    override fun label(m: String) = if (m == "draw") "Bozordan olish" else if (m == "pass") "O‘tkazish" else if (m[0] == 'L') "Chapga" else "O‘ngga"
    override val title get() = if (table.isEmpty()) "Istalgan tosh bilan boshlang" else "Uchlari: $left va $right"
    override fun play(m: String) {
        when (m) { "draw" -> give(cur, 1); "pass" -> { v[1]++; if (v[1] >= seats) { end(hands.indices.minByOrNull { sum(it) }!!); return }; cur = next(cur) }
            else -> { v[1] = 0; val t = m.drop(1).toInt(); hands[cur].remove(t); if (table.isEmpty()) table += t * 2 else if (m[0] == 'L') table.add(0, t * 2 + if (B[t] == left) 0 else 1) else table += t * 2 + if (A[t] == right) 0 else 1; if (hands[cur].isEmpty()) end(cur) else cur = next(cur) } }
    }
    private fun sum(p: Int) = hands[p].sumOf { A[it] + B[it] }
    private fun end(w: Int) { val s = hands.indices.sumOf { sum(it) } - sum(w); score[w] += s; note = "Qo‘l tugadi: +$s"; dealNo++; if (dealNo >= deals) done = true else dealIt() }
    override fun info(seat: Int) = "${score[seat]}  ·  ${hands[seat].size} tosh"
    companion object { val A = IntArray(28); val B = IntArray(28); init { var k = 0; for (a in 0..6) for (b in a..6) { A[k] = a; B[k++] = b } } }
}
class DominoTable(def: GameDef) : Turns<DominoRules>(def) {
    override val seatsWanted get() = listOf(2, 2, 3, 4, 4)[stage]
    override fun deal(r: Random, seats: Int) = DominoRules(seats, r.nextLong(), listOf(1, 2, 2, 2, 3)[stage])
    override val camera get() = look(Vec3(0f, 17f, 6.5f), Vec3(0f, 0f, .3f)); override val needWide get() = .34f; override val needTall get() = .46f; override val shadow get() = 8f to 18f
    private var pick = -1; private val show = HashMap<Int, Vec3>(); private var noteFor = 0f; private var lap = 0
    override fun fresh() { pick = -1; show.clear(); noteFor = 0f; lap = 0 }
    private fun handAt(n: Int): List<Vec3> { val per = min(7, n); return List(n) { k -> val row = k / 7; val m = min(per, n - row * 7); Vec3((k % 7 - (m - 1) / 2f) * 1.32f, .25f, 5.3f + row * 1.35f - (n - 1) / 7 * 1.0f) } }
    override fun targets() { if (!mine) return; val l = g.legal(); val at = handAt(g.hands[me].size); for ((k, t) in g.hands[me].withIndex()) if ("L$t" in l || "R$t" in l) spots += Spot(t, at[k], .64f); if (pick >= 0) { keys += Key("L$pick", "← Chapga", Vec3(-2.4f, .4f, 3.0f), 4.2f, 1.1f, BLUE); keys += Key("R$pick", "O‘ngga →", Vec3(2.4f, .4f, 3.0f), 4.2f, 1.1f, BLUE) } else l.firstOrNull { it.length > 3 }?.let { keys += Key(it, g.label(it), Vec3(0f, .4f, 3.0f), 6f, 1.2f, GREEN) } }
    override fun tap(id: Int) { val l = g.legal().filter { it.drop(1) == "$id" }; if (l.size == 2 && DominoRules.A[id] != DominoRules.B[id] && g.chain.isNotEmpty()) pick = id else { pick = -1; l.firstOrNull()?.let { commit(it) } } }
    override fun key(id: String) { pick = -1; commit(id) }
    override fun after(seat: Int, m: String) { play(if (m.length > 3) Sound.TURN else Sound.STONE); if (g.lap != lap || g.over) { lap = g.lap; noteFor = 2.6f; waitFor(2.6f) } }
    override fun paint(i: GameInput) {
        noteFor -= i.dt; put(Kit.SOFT, Vec3(0f, -.3f, 0f), rgb(.16f, .07f, .03f), Vec3(13.4f, .5f, 26f)); put(Kit.SOFT, Vec3(0f, -.1f, 0f), rgb(.04f, .15f, .22f), Vec3(12.8f, .2f, 25.4f), rough = .95f)
        // Ilonsimon zanjir: qator to'lsa pastga buriladi.
        val n = g.chain.size; val z = if (n <= 12) .95f else if (n <= 20) .78f else .66f; var x = -5.2f; var row = 0; var dir = 1; val place = ArrayList<Triple<Vec3, Quat, Int>>()
        for (t in g.chain) { val a = DominoRules.A[t / 2]; val b = DominoRules.B[t / 2]; val w = (if (a == b) 1f else 2f) * z; if (dir > 0 && x + w > 5.5f || dir < 0 && x - w < -5.5f) { row++; dir = -dir; x = if (dir > 0) -5.2f else 5.2f }; val c0 = x + dir * w / 2; place += Triple(Vec3(c0, .12f, -4.6f + row * 2.15f * z), if (a == b) Quat.IDENTITY else axisY((if (dir > 0) 1 else -1) * PI.toFloat() / 2 * (if (t % 2 == 0) 1 else -1)), t / 2); x += dir * (w + .05f) }
        for ((p, q, t) in place) { val at = lerp(show[t] ?: Vec3(0f, 1f, 4f), p, min(1f, i.dt * 10)); show[t] = at; tile(t, at, q, z) }
        val at = handAt(g.hands[me].size); val l = if (mine) g.legal() else emptyList(); for ((k, t) in g.hands[me].withIndex()) { val ok = "L$t" in l || "R$t" in l; tile(t, at[k] + Vec3(0f, if (t == hover || t == pick) .5f else 0f, if (ok) -.22f else 0f), Quat.IDENTITY, 1.12f, if (t == pick) .5f else if (t == hover) .3f else 0f, if (mine && !ok) .5f else 1f); show[t] = at[k] }
        for (s in 0 until g.seats) { val k = ((s - me) % g.seats + g.seats) % g.seats; val on = !g.over && g.turn == s; val p = if (k == 0) Vec3(0f, .05f, 8.1f) else Vec3((k - g.seats / 2f) * 3.9f, .05f, -7.6f); put(Kit.SOFT, p, if (on) rgb(.10f, .34f, .20f) else rgb(.035f, .045f, .06f), Vec3(3.6f, .12f, 1.1f), glow = if (on) .5f else 0f); flat(name(s), p + Vec3(0f, .1f, -.22f), .46f, WHITE, 3.3f); flat(g.info(s), p + Vec3(0f, .1f, .26f), .38f, rgb(.62f, .72f, .80f), 3.3f) }
        for (j in 0 until min(g.stock.size, 14)) put(Kit.SOFT, Vec3(-4.6f + (j % 7) * .55f, .12f, 2.0f - (j / 7) * .9f + 1.1f - 1.1f), rgb(.10f, .10f, .12f), Vec3(.45f, .2f, .8f))
        if (noteFor > 0) { put(Kit.SOFT, Vec3(0f, .9f, 1f), DARK, Vec3(9f, .14f, 1.3f)); flat(g.note, Vec3(0f, 1.0f, 1f), .7f, GOLD, 8.6f) }
        paintKeys(); goal = (if (g.over) g.note else if (mine) "Navbat sizda. ${g.title}" else if (g.turn != me) "${name(g.turn)} o‘ylayapti" else g.title)
    }
    private fun tile(t: Int, p: Vec3, q: Quat, z: Float, glow: Float = 0f, dim: Float = 1f) { put(Kit.SOFT, p, floatArrayOf(.84f * dim, .82f * dim, .74f * dim, 1f), Vec3(.98f, .24f, 1.98f) * z, q, rough = .2f, glow = glow); box(p + Vec3(0f, .121f * z, 0f), Vec3(.8f, .01f, .04f) * z, DARK, q); for ((h, n) in listOf(-1 to DominoRules.A[t], 1 to DominoRules.B[t])) for ((a, b) in PIPS[n]) put(Kit.BALL, p + q.rotate(Vec3(a * .26f, .118f, h * .49f + b * .26f) * z), DARK, Vec3(.19f, .05f, .19f) * z, rough = .25f) }
    private companion object { val PIPS = listOf(emptyList(), listOf(0 to 0), listOf(-1 to -1, 1 to 1), listOf(-1 to -1, 0 to 0, 1 to 1), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1, 0 to 0), listOf(-1 to -1, 1 to 1, -1 to 1, 1 to -1, -1 to 0, 1 to 0)) }
}

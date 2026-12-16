package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.cos
import kotlin.math.sin

/** Shaxmat qoidalari. Donalar: 1 piyoda, 2 ot, 3 fil, 4 ruh, 5 farzin, 6 shoh; qora manfiy. */
class ChessState(
    val b: IntArray = START.copyOf(), var white: Boolean = true,
    /** bit: 1 oq qisqa, 2 oq uzun, 4 qora qisqa, 8 qora uzun. */
    var castle: Int = 15, var ep: Int = -1, var half: Int = 0,
) {
    class Move(val from: Int, val to: Int, val promo: Int = 0) { override fun toString() = "$from-$to" + if (promo > 0) "=$promo" else "" }
    class Undo(val taken: Int, val castle: Int, val ep: Int, val half: Int)

    fun copy() = ChessState(b.copyOf(), white, castle, ep, half)

    fun attacked(s: Int, byWhite: Boolean): Boolean {
        val x = s % 8; val y = s / 8; val c = if (byWhite) 1 else -1
        val py = y - c
        if (py in 0..7) { if (x > 0 && b[py * 8 + x - 1] == c) return true; if (x < 7 && b[py * 8 + x + 1] == c) return true }
        for (i in 0..7) { val nx = x + KX[i]; val ny = y + KY[i]; if (nx in 0..7 && ny in 0..7 && b[ny * 8 + nx] == 2 * c) return true }
        for (d in 0..7) {
            var nx = x + DX[d]; var ny = y + DY[d]; var first = true
            while (nx in 0..7 && ny in 0..7) {
                val p = b[ny * 8 + nx] * c
                if (p != 0) { if (p == 5 || (p == 6 && first) || (p == 4 && d < 4) || (p == 3 && d >= 4)) return true; break }
                nx += DX[d]; ny += DY[d]; first = false
            }
        }
        return false
    }
    fun king(w: Boolean) = b.indexOf(if (w) 6 else -6)
    fun inCheck(w: Boolean = white) = attacked(king(w), !w)

    private fun pseudo(out: MutableList<Move>, captures: Boolean) {
        val c = if (white) 1 else -1
        for (s in 0..63) {
            val p = b[s] * c; if (p <= 0) continue
            val x = s % 8; val y = s / 8
            when (p) {
                1 -> {
                    fun add(t: Int) { if (t / 8 == 0 || t / 8 == 7) for (q in intArrayOf(5, 2, 4, 3)) out += Move(s, t, q) else out += Move(s, t) }
                    val f = s + 8 * c
                    if (!captures || f / 8 == 0 || f / 8 == 7) if (b[f] == 0) { add(f); if (!captures && y == (if (white) 1 else 6) && b[f + 8 * c] == 0) out += Move(s, f + 8 * c) }
                    for (d in intArrayOf(-1, 1)) if (x + d in 0..7) { val t = f + d; if (b[t] * c < 0 || t == ep && ep >= 0) add(t) }
                }
                2 -> for (i in 0..7) { val nx = x + KX[i]; val ny = y + KY[i]; if (nx in 0..7 && ny in 0..7) { val t = ny * 8 + nx; val q = b[t] * c; if (q < 0 || q == 0 && !captures) out += Move(s, t) } }
                else -> {
                    val a = if (p == 3) 4 else 0; val z = if (p == 4) 3 else 7
                    for (d in a..z) {
                        var nx = x + DX[d]; var ny = y + DY[d]
                        while (nx in 0..7 && ny in 0..7) { val t = ny * 8 + nx; val q = b[t] * c; if (q < 0 || q == 0 && !captures) out += Move(s, t); if (q != 0 || p == 6) break; nx += DX[d]; ny += DY[d] }
                    }
                    if (p == 6 && !captures) {
                        val r = if (white) 0 else 56; val bits = if (white) castle else castle shr 2
                        if (s == r + 4 && bits != 0 && !attacked(s, !white)) {
                            if (bits and 1 != 0 && b[r + 7] == 4 * c && b[r + 5] == 0 && b[r + 6] == 0 && !attacked(r + 5, !white)) out += Move(s, r + 6)
                            if (bits and 2 != 0 && b[r] == 4 * c && b[r + 1] == 0 && b[r + 2] == 0 && b[r + 3] == 0 && !attacked(r + 3, !white)) out += Move(s, r + 2)
                        }
                    }
                }
            }
        }
    }

    fun play(m: Move): Undo {
        val p = b[m.from]; val c = if (p > 0) 1 else -1; var taken = b[m.to]
        val u: Undo
        b[m.to] = if (m.promo > 0) m.promo * c else p; b[m.from] = 0
        if (abs(p) == 1 && m.to == ep && ep >= 0) { taken = -c; b[m.to - 8 * c] = 0 }
        u = Undo(taken, castle, ep, half)
        if (abs(p) == 6 && abs(m.to - m.from) == 2) { val r = if (m.to > m.from) m.from + 3 else m.from - 4; b[(m.from + m.to) / 2] = b[r]; b[r] = 0 }
        for (s in intArrayOf(m.from, m.to)) castle = castle and when (s) { 4 -> 12; 60 -> 3; 7 -> 14; 0 -> 13; 63 -> 11; 56 -> 7; else -> 15 }
        ep = if (abs(p) == 1 && abs(m.to - m.from) == 16) (m.from + m.to) / 2 else -1
        half = if (abs(p) == 1 || taken != 0) 0 else half + 1
        white = !white
        return u
    }
    fun undo(m: Move, u: Undo) {
        white = !white; val c = if (white) 1 else -1
        val p = if (m.promo > 0) c else b[m.to]
        b[m.from] = p; b[m.to] = u.taken
        if (abs(p) == 1 && m.to == u.ep && u.ep >= 0) { b[m.to] = 0; b[m.to - 8 * c] = u.taken }
        if (abs(p) == 6 && abs(m.to - m.from) == 2) { val r = if (m.to > m.from) m.from + 3 else m.from - 4; b[r] = b[(m.from + m.to) / 2]; b[(m.from + m.to) / 2] = 0 }
        castle = u.castle; ep = u.ep; half = u.half
    }
    fun moves(captures: Boolean = false): List<Move> {
        val all = ArrayList<Move>(48); pseudo(all, captures); val w = white
        return all.filter { val u = play(it); val ok = !attacked(king(w), !w); undo(it, u); ok }
    }
    fun perft(d: Int): Long = if (d == 0) 1 else moves().sumOf { val u = play(it); val n = perft(d - 1); undo(it, u); n }

    private fun eval(): Int {
        var s = 0; var heavy = 0
        for (i in 0..63) heavy += when (abs(b[i])) { 5 -> 4; 4 -> 2; 2, 3 -> 1; else -> 0 }
        for (i in 0..63) {
            val p = b[i]; if (p == 0) continue
            val y = if (p > 0) i / 8 else 7 - i / 8; val x = i % 8; val mid = 3.5f - max(abs(x - 3.5f), abs(y - 3.5f))
            val v = when (abs(p)) {
                1 -> 100 + y * y * (if (heavy < 9) 3 else 1) + (if (x in 2..5) y * 5 else 0)
                2 -> 310 + (mid * 14).toInt(); 3 -> 325 + (mid * 8).toInt() - if (y == 0) 12 else 0
                4 -> 500 + if (y == 6) 22 else 0; 5 -> 910 + (mid * 4).toInt()
                else -> if (heavy < 9) (mid * 12).toInt() else (if (y == 0 && (x <= 2 || x >= 6)) 35 else -y * 18)
            }
            s += if (p > 0) v else -v
        }
        return if (white) s else -s
    }
    private fun order(l: List<Move>) = l.sortedByDescending { m -> val t = abs(b[m.to]); if (t > 0) VAL[t] * 10 - VAL[abs(b[m.from])] else if (m.promo == 5) 8000 else 0 }
    private var nodes = 0; private var limit = Int.MAX_VALUE
    private fun quiet(a0: Int, beta: Int, depth: Int): Int {
        nodes++
        var a = max(a0, eval()); if (a >= beta || depth == 0) return a
        for (m in order(moves(true))) { val u = play(m); val v = -quiet(-beta, -a, depth - 1); undo(m, u); if (v > a) a = v; if (a >= beta) return a }
        return a
    }
    private fun search(d: Int, a0: Int, beta: Int, ply: Int): Int {
        if (nodes > limit) return eval()
        val l = moves()
        if (l.isEmpty()) return if (inCheck()) -100000 + ply else 0
        if (half >= 100) return 0
        if (d <= 0) return quiet(a0, beta, 6)
        var a = a0
        for (m in order(l)) { val u = play(m); val v = -search(d - 1, -beta, -a, ply + 1); undo(m, u); if (v > a) a = v; if (a >= beta) break }
        nodes++
        return a
    }
    /** [level] 0..2. Oson darajada ba'zan ikkinchi yaxshi yurishni tanlaydi. */
    fun best(level: Int, random: kotlin.random.Random = kotlin.random.Random.Default): Move? {
        val l = order(moves()); if (l.isEmpty()) return null
        nodes = 0; limit = intArrayOf(8_000, 90_000, 420_000)[level]
        var ranked = l.map { it to 0 }
        for (d in 1..intArrayOf(1, 3, 5)[level]) {
            val now = ArrayList<Pair<Move, Int>>(); var a = -200000
            for ((m, _) in ranked) { val u = play(m); val v = -search(d - 1, -200000, if (level == 0) 200000 else -a + 12, 1); undo(m, u); now += m to v; a = max(a, v) }
            if (nodes > limit && d > 1) break
            ranked = now.sortedByDescending { it.second }
            if (nodes > limit / 3) break
        }
        val near = ranked.takeWhile { it.second >= ranked[0].second - if (level == 0) 60 else if (level == 1) 10 else 2 }
        return near[random.nextInt(near.size.coerceAtMost(4))].first
    }

    companion object {
        val START = intArrayOf(4, 2, 3, 5, 6, 3, 2, 4, 1, 1, 1, 1, 1, 1, 1, 1) + IntArray(32) + intArrayOf(-1, -1, -1, -1, -1, -1, -1, -1, -4, -2, -3, -5, -6, -3, -2, -4)
        private val KX = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1); private val KY = intArrayOf(2, 1, -1, -2, -2, -1, 1, 2)
        private val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1); private val DY = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
        private val VAL = intArrayOf(0, 1, 3, 3, 5, 9, 50)
        fun fen(f: String): ChessState {
            val p = f.split(" "); val s = ChessState(IntArray(64)); var i = 56
            for (c in p[0]) when { c == '/' -> i -= 16; c.isDigit() -> i += c - '0'; else -> { s.b[i++] = ("pnbrqk".indexOf(c.lowercaseChar()) + 1) * if (c.isUpperCase()) 1 else -1 } }
            s.white = p[1] == "w"; s.castle = "KQkq".indices.sumOf { if ("KQkq"[it] in p[2]) 1 shl it else 0 }
            if (p[3] != "-") s.ep = (p[3][1] - '1') * 8 + (p[3][0] - 'a')
            return s
        }
    }
}

class Chess : BoardGame("Shaxmat", "Donani chimchilab oling va katakka qo‘ying. Yoki donani, so‘ng katakni havoda bosing.") {
    var state = ChessState(); private set
    private val seen = HashMap<String, Int>()
    private val history = ArrayList<Pair<ChessState.Move, ChessState.Undo>>()
    private var legal = emptyList<ChessState.Move>()

    override val meshes: Map<Int, Shape> = board(cell) + (1..6).associate { 10 + it to piece(it) }

    init { reset() }
    override fun reset() { state = ChessState(); seen.clear(); history.clear(); start(); settle() }

    private fun settle() {
        whiteTurn = state.white; legal = state.moves()
        val key = state.b.joinToString("") + state.white + state.castle + state.ep; val n = seen.merge(key, 1, Int::plus)!!
        val who = if (state.white) "Oq" else "Qora"
        over = true
        status = when {
            legal.isEmpty() && state.inCheck() -> { play(if (vsComputer && state.white) Sound.LOSE else Sound.WIN); "Mot! ${if (state.white) "Qora" else "Oq"} yutdi" }
            legal.isEmpty() -> "Pat: durang"
            state.half >= 100 -> "50 yurish qoidasi: durang"
            n >= 3 -> "Uch marta takror: durang"
            state.b.none { abs(it) in intArrayOf(1, 4, 5) } && state.b.count { abs(it) in 2..3 } <= 1 -> "Donalar yetmaydi: durang"
            else -> { over = false; (if (state.inCheck()) "Shoh! " else "") + if (vsComputer) (if (state.white) "Sizning yurishingiz" else "Kompyuter o‘ylayapti…") else "$who yuradi" }
        }
        val d = intArrayOf(0, 1, 3, 3, 5, 9, 0); val sum = state.b.sumOf { if (it > 0) d[it] else -d[-it] }
        score = if (sum == 0) "Teng" else if (sum > 0) "Oq +$sum" else "Qora +${-sum}"
    }
    override fun options() = super.options() + ("Yurishni qaytarish" to { back() })
    private fun back() {
        if (thinking) return
        repeat(if (vsComputer && state.white) 2 else 1) { history.removeLastOrNull()?.let { (m, u) -> state.undo(m, u) } }
        seen.clear(); lastFrom = -1; lastTo = -1; settle()
    }
    override fun mine(s: Int) = state.b[s] != 0 && (state.b[s] > 0) == state.white
    override fun height(s: Int) = H[abs(state.b[s])]
    override fun occupied(s: Int) = state.b[s] != 0
    override fun targets(from: Int) = legal.filter { it.from == from }.map { it.to }.distinct()
    override fun move(from: Int, to: Int) {
        val m = legal.firstOrNull { it.from == from && it.to == to } ?: return
        if (abs(state.b[from]) == 6 && abs(to - from) == 2) animate(if (to > from) from + 3 else from - 4, (from + to) / 2, clock())
        history += m to state.play(m); lastFrom = from; lastTo = to; settle()
    }
    override fun computer(): () -> Pair<Int, Int>? { val s = state.copy(); val l = level; return { s.best(l)?.let { it.from to it.to } } }
    override fun drawPiece(s: Int, pose: Pose, lifted: Boolean) {
        val p = state.b[s]
        draw(10 + abs(p), Pose(pose.pos, if (abs(p) == 2) axisY(if (p > 0) rad(90f) else rad(-90f)) else Quat.IDENTITY), if (p > 0) WHITE else BLACK, rough = .28f, glow = if (lifted) .35f else 0f)
    }

    internal companion object {
        val H = floatArrayOf(0f, .026f, .034f, .038f, .031f, .045f, .050f)
        val WHITE = rgb(.80f, .67f, .47f); val BLACK = rgb(.045f, .03f, .026f)
        fun base(r: Float) = listOf(0f to 0f, r to 0f, r to .0030f, r * .92f to .0045f, r * .70f to .0062f, r * .74f to .0078f)
        internal fun piece(k: Int): Shape = when (k) {
            1 -> Solids.lathe(base(.0098f) + listOf(.0050f to .0105f, .0040f to .0155f, .0066f to .0170f, .0066f to .0180f, .0040f to .0187f, .0056f to .0210f, .0060f to .0232f, .0048f to .0256f, .0024f to .0272f, 0f to .0277f))
            3 -> Solids.lathe(base(.0112f) + listOf(.0056f to .0125f, .0044f to .0220f, .0074f to .0238f, .0074f to .0248f, .0044f to .0258f, .0060f to .0290f, .0062f to .0315f, .0044f to .0352f, .0016f to .0376f, .0022f to .0388f, .0016f to .0402f, 0f to .0406f))
            4 -> Solids.join(Solids.lathe(base(.0115f) + listOf(.0072f to .0120f, .0064f to .0220f, .0092f to .0240f, .0094f to .0300f, .0062f to .0300f, .0062f to .0270f, 0f to .0270f)) to Mat4.identity(),
                *Array(5) { n -> val a = n * 2 * Math.PI.toFloat() / 5; Shape.box(.0034f, .0032f, .0052f, .0004f) to Solids.at(cos(a) * .0078f, .0312f, sin(a) * .0078f, Quat.axis(Vec3(0f, 1f, 0f), -a)) })
            5 -> Solids.join(Solids.lathe(base(.0124f) + listOf(.0060f to .0140f, .0046f to .0280f, .0084f to .0300f, .0084f to .0312f, .0052f to .0322f, .0084f to .0395f, .0066f to .0400f, .0040f to .0420f, 0f to .0428f)) to Mat4.identity(),
                Shape.sphere(.0022f, 12) to Solids.at(0f, .0445f, 0f), *Array(8) { n -> val a = n * Math.PI.toFloat() / 4; Shape.sphere(.0015f, 8) to Solids.at(cos(a) * .0078f, .0400f, sin(a) * .0078f) })
            6 -> Solids.join(Solids.lathe(base(.0126f) + listOf(.0062f to .0145f, .0048f to .0300f, .0086f to .0320f, .0086f to .0332f, .0054f to .0342f, .0080f to .0410f, .0070f to .0425f, .0030f to .0442f, 0f to .0444f)) to Mat4.identity(),
                Shape.box(.0022f, .0090f, .0022f, .0003f) to Solids.at(0f, .0482f, 0f), Shape.box(.0066f, .0022f, .0022f, .0003f) to Solids.at(0f, .0492f, 0f))
            else -> { // ot: boshi yon tomondan
                val q = listOf(-.0062f to .0070f, .0066f to .0070f, .0058f to .0120f, .0030f to .0165f, .0034f to .0185f, .0078f to .0172f, .0098f to .0190f, .0104f to .0215f, .0072f to .0262f, .0048f to .0300f, .0030f to .0335f, .0012f to .0305f, -.0030f to .0290f, -.0062f to .0245f, -.0076f to .0180f)
                Solids.join(Solids.lathe(base(.0112f) + listOf(.0060f to .0088f, 0f to .0092f)) to Mat4.identity(), Solids.extrude(q, .0078f, .16f) to Mat4.identity())
            }
        }
    }
}

/** Rus shashkasi: majburiy urish, orqaga urish, uzoqqa yuradigan damka. */
class CheckersState(val b: IntArray = START.copyOf(), var white: Boolean = true) {
    class Move(val path: List<Int>, val taken: List<Int>) { val from get() = path.first(); val to get() = path.last() }
    fun copy() = CheckersState(b.copyOf(), white)

    private fun jumps(s: Int, p: Int, path: List<Int>, taken: List<Int>, out: MutableList<Move>) {
        val c = if (p > 0) 1 else -1; var any = false
        for (dx in intArrayOf(-1, 1)) for (dy in intArrayOf(-1, 1)) {
            var x = s % 8 + dx; var y = s / 8 + dy
            if (abs(p) == 2) while (x in 0..7 && y in 0..7 && b[y * 8 + x] == 0) { x += dx; y += dy }
            if (x !in 0..7 || y !in 0..7) continue
            val v = y * 8 + x; if (b[v] * c >= 0 || v in taken) continue
            x += dx; y += dy
            val land = ArrayList<Int>()
            while (x in 0..7 && y in 0..7 && b[y * 8 + x] == 0) { land += y * 8 + x; if (abs(p) == 1) break; x += dx; y += dy }
            if (land.isEmpty()) continue
            any = true
            // Damka urishni davom ettira oladigan katakka tushishi shart.
            val next = land.map { t -> val np = if (abs(p) == 1 && t / 8 == (if (c > 0) 7 else 0)) 2 * c else p; val sub = ArrayList<Move>(); jumps(t, np, path + t, taken + v, sub); sub to (sub.any { it.taken.size > taken.size + 1 }) }
            val must = next.any { it.second }
            for ((l, more) in next) if (!must || more) out += l
        }
        if (!any && taken.isNotEmpty()) out += Move(path, taken)
    }
    fun moves(): List<Move> {
        val c = if (white) 1 else -1; val hits = ArrayList<Move>()
        for (s in 0..63) if (b[s] * c > 0) { val p = b[s]; b[s] = 0; jumps(s, p, listOf(s), emptyList(), hits); b[s] = p }
        if (hits.isNotEmpty()) return hits
        val out = ArrayList<Move>()
        for (s in 0..63) if (b[s] * c > 0) for (dx in intArrayOf(-1, 1)) for (dy in if (abs(b[s]) == 2) intArrayOf(-1, 1) else intArrayOf(c)) {
            var x = s % 8 + dx; var y = s / 8 + dy
            while (x in 0..7 && y in 0..7 && b[y * 8 + x] == 0) { out += Move(listOf(s, y * 8 + x), emptyList()); if (abs(b[s]) == 1) break; x += dx; y += dy }
        }
        return out
    }
    fun play(m: Move): CheckersState {
        val n = copy(); var p = n.b[m.from]; n.b[m.from] = 0
        for (t in m.taken) n.b[t] = 0
        for (s in m.path.drop(1)) if (abs(p) == 1 && s / 8 == (if (p > 0) 7 else 0)) p *= 2
        n.b[m.to] = p; n.white = !white; return n
    }
    private fun eval(): Int { var s = 0; for (i in 0..63) { val p = b[i]; if (p != 0) { val y = if (p > 0) i / 8 else 7 - i / 8; val v = if (abs(p) == 2) 330 else 100 + y * 4 + (if (i % 8 in 2..5) 4 else 0) + if (y == 0) 8 else 0; s += if (p > 0) v else -v } }; return if (white) s else -s }
    private fun search(d: Int, a0: Int, beta: Int, ply: Int, left: IntArray): Int {
        val l = moves(); if (l.isEmpty()) return -100000 + ply
        if ((d <= 0 && l[0].taken.isEmpty()) || left[0]-- <= 0 || ply > 24) return eval()
        var a = a0
        for (m in l) { val v = -play(m).search(d - 1, -beta, -a, ply + 1, left); if (v > a) a = v; if (a >= beta) break }
        return a
    }
    fun best(level: Int, r: kotlin.random.Random = kotlin.random.Random.Default): Move? {
        val l = moves(); if (l.size <= 1) return l.firstOrNull()
        val left = intArrayOf(intArrayOf(2_000, 40_000, 260_000)[level])
        val v = l.map { it to -play(it).search(intArrayOf(1, 4, 7)[level], -200000, 200000, 1, left) }; val top = v.maxOf { it.second }
        return v.filter { it.second >= top - if (level == 0) 40 else 0 }.random(r).first
    }
    companion object { val START = IntArray(64) { s -> val y = s / 8; if ((y + s % 8) % 2 != 0) 0 else if (y < 3) 1 else if (y > 4) -1 else 0 } }
}

class Checkers : BoardGame("Shashka", "Donani chimchilab oling va katakka qo‘ying. Urish majburiy.") {
    var state = CheckersState(); private set
    private var legal = emptyList<CheckersState.Move>()
    private var chain = emptyList<Int>(); private var quiet = 0
    override val meshes = board(cell) + mapOf(
        10 to Solids.lathe(listOf(0f to 0f, .0122f to 0f, .0128f to .0012f, .0128f to .0052f, .0120f to .0064f, .0098f to .0064f, .0092f to .0056f, .0070f to .0056f, .0064f to .0064f, 0f to .0064f), 32),
        11 to Solids.lathe(listOf(.0042f to .0118f, .0058f to .0118f, .0074f to .0180f, .0050f to .0150f, .0030f to .0150f, 0f to .0150f), 8),
    )
    init { reset() }
    override fun reset() { state = CheckersState(); chain = emptyList(); quiet = 0; start(); settle() }
    private fun settle() {
        whiteTurn = state.white; legal = state.moves()
        score = "Oq ${state.b.count { it > 0 }} : ${state.b.count { it < 0 }} Qora"
        over = legal.isEmpty() || quiet > 60
        status = when {
            legal.isEmpty() -> { play(if (vsComputer && state.white) Sound.LOSE else Sound.WIN); if (state.white) "Qora yutdi" else "Oq yutdi" }
            over -> "Durang"
            else -> (if (legal[0].taken.isNotEmpty()) "Urish majburiy. " else "") + if (vsComputer) (if (state.white) "Sizning yurishingiz" else "Kompyuter o‘ylayapti…") else if (state.white) "Oq yuradi" else "Qora yuradi"
        }
    }
    /** Ketma-ket urishda har sakrash alohida qilinadi. */
    private fun options2() = legal.filter { it.path.size > chain.size && it.path.subList(0, chain.size) == chain }
    override fun mine(s: Int) = if (chain.size > 1) s == chain.last() else state.b[s] != 0 && (state.b[s] > 0) == state.white
    override fun height(s: Int) = .008f
    override fun occupied(s: Int) = if (chain.size > 1) s == chain.last() || (s != chain.first() && state.b[s] != 0 && s !in gone()) else state.b[s] != 0
    private fun gone(): List<Int> = options2().firstOrNull()?.taken?.take(chain.size - 1).orEmpty()
    override fun targets(from: Int) = if (chain.size > 1) (if (from == chain.last()) options2().map { it.path[chain.size] } else emptyList()) else legal.filter { it.from == from }.map { it.path[1] }.distinct()
    override fun move(from: Int, to: Int) {
        if (chain.isEmpty()) chain = listOf(from)
        // Kompyuter butun yo'lni birdan yuradi.
        val whole = if (chain.size == 1) planned?.takeIf { it.from == from && it.to == to } else null; planned = null
        val fit = whole ?: run { chain = chain + to; legal.filter { it.path.size >= chain.size && it.path.subList(0, chain.size) == chain }.let { l -> if (l.any { it.path.size > chain.size }) { keep(to); status = "Yana urishingiz kerak"; return }; l.first() } }
        lastFrom = fit.from; lastTo = fit.to; quiet = if (fit.taken.isEmpty() && abs(state.b[fit.from]) == 2) quiet + 1 else 0
        if (fit.taken.isNotEmpty()) play(Sound.STONE)
        state = state.play(fit); chain = emptyList(); settle()
    }
    private var planned: CheckersState.Move? = null
    override fun computer(): () -> Pair<Int, Int>? { val s = state.copy(); val l = level; return { s.best(l)?.also { planned = it }?.let { it.from to it.to } } }
    override fun drawPiece(s: Int, pose: Pose, lifted: Boolean) {
        val p = state.b[if (chain.size > 1 && s == chain.last()) chain.first() else s]; val c = if (p > 0) rgb(.82f, .74f, .60f) else rgb(.06f, .035f, .03f)
        draw(10, pose, c, rough = .3f, glow = if (lifted) .35f else 0f)
        if (abs(p) == 2) { draw(10, Pose(pose.pos + Vec3(0f, .0062f, 0f)), c, rough = .3f); draw(11, pose, rgb(.85f, .55f, .12f), 1f, .25f) }
    }
}

/** Kubik-rubik: bir qo'l bilan ushlab, ikkinchisi bilan qatlamni buring. */
class Rubik : Game("Kubik-rubik", "Rangli katakni chimchilab suring: qatlam buriladi. Ikkinchi qo‘lingiz bilan kubni mushtda ushlab buring.") {
    class Cubie(var p: Vec3, var q: Quat, val home: Vec3)
    val cubies = ArrayList<Cubie>()
    private val size = .030f
    private val center = Vec3(0f, 0f, 0f)
    override val camera = look(Vec3(0f, .05f, .46f), Vec3(0f, 0f, 0f))
    override val ground: Float? = null
    private var orient = Quat.axis(Vec3(1f, 0f, 0f), .5f) * Quat.axis(Vec3(0f, 1f, 0f), -.65f)
    class Turn(val axis: Int, val layer: Int, var angle: Float, var goal: Float? = null)
    private var turn: Turn? = null
    private class Drag(val id: Int, val normal: Vec3, val at: Vec3, val plane: Float) { var u: Vec3? = null; var axis = 0; var layer = 0; var sign = 1f }
    private var drag: Drag? = null
    private var spin: Pair<Int, Vec3>? = null; private var spinRot: Quat? = null
    val log = ArrayList<Triple<Int, Int, Int>>()
    private val queue = ArrayDeque<Triple<Int, Int, Int>>()
    private var moves = 0; private var started = 0L; private var scrambled = false; private var now = 0L
    override val meshes = mapOf(1 to Shape.box(size * .985f, size * .985f, size * .985f, .0022f), 2 to Shape.box(size * .84f, size * .84f, .0016f, .0006f))
    private val rnd = kotlin.random.Random(System.nanoTime())
    init { reset() }
    override fun reset() {
        cubies.clear(); log.clear(); queue.clear(); turn = null; drag = null; moves = 0; started = 0; scrambled = false
        for (x in -1..1) for (y in -1..1) for (z in -1..1) if (x != 0 || y != 0 || z != 0) { val v = Vec3(x.toFloat(), y.toFloat(), z.toFloat()); cubies += Cubie(v, Quat.IDENTITY, v) }
        status = "“Aralashtirish”ni bosing"; score = "0 yurish"
    }
    override fun options() = listOf(
        "Aralashtirish" to { reset(); var last = -1; repeat(22) { var a: Int; do a = rnd.nextInt(3) while (a == last); last = a; queue += Triple(a, rnd.nextInt(3) - 1, if (rnd.nextBoolean()) 1 else -1) }; scrambled = true; status = "Aralashtirilmoqda…" },
        "O‘zi yechsin" to { if (queue.isEmpty() && turn == null) { for (t in log.reversed()) queue += Triple(t.first, t.second, -t.third); solving = true; status = "Yechilmoqda…" } },
        "Yurishni qaytarish" to { if (queue.isEmpty() && turn == null) log.lastOrNull()?.let { queue += Triple(it.first, it.second, -it.third); undoing = true } },
    )
    private var solving = false; private var undoing = false

    fun solved(): Boolean { val q = cubies[0].q.inverse(); return cubies.all { c -> (c.q * q).angle() < .1f || isCenter(c) } }
    private fun isCenter(c: Cubie) = abs(c.home.x) + abs(c.home.y) + abs(c.home.z) < 1.5f
    private fun unit(a: Int) = Vec3(if (a == 0) 1f else 0f, if (a == 1) 1f else 0f, if (a == 2) 1f else 0f)
    private fun part(v: Vec3, a: Int) = if (a == 0) v.x else if (a == 1) v.y else v.z

    fun apply(axis: Int, layer: Int, quarter: Int) {
        val r = Quat.axis(unit(axis), quarter * Math.PI.toFloat() / 2)
        for (c in cubies) if (Math.round(part(c.p, axis)) == layer) { val p = r.rotate(c.p); c.p = Vec3(Math.round(p.x).toFloat(), Math.round(p.y).toFloat(), Math.round(p.z).toFloat()); c.q = (r * c.q).normalized() }
        if (log.lastOrNull()?.let { it.first == axis && it.second == layer && it.third == -quarter } == true) log.removeAt(log.lastIndex) else log += Triple(axis, layer, quarter)
    }

    private fun hit(r: Ray): Pair<Vec3, Vec3>? {
        val inv = orient.inverse(); val o = inv.rotate(r.from - center); val d = inv.rotate(r.dir); val h = size * 1.5f
        var best: Pair<Vec3, Vec3>? = null; var t0 = 9f
        for (a in 0..2) for (s in intArrayOf(-1, 1)) {
            val dn = part(d, a); if (dn * s >= -1e-4f) continue
            val t = (h * s - part(o, a)) / dn; val p = o + d * t
            if (t > 0 && t < t0 && (0..2).all { it == a || abs(part(p, it)) <= h }) { t0 = t; best = p to unit(a) * s.toFloat() }
        }
        return best
    }

    override fun step(i: GameInput) {
        now = i.nowMs
        val busy = queue.isNotEmpty() || turn?.goal != null
        for (p in i.pointers) {
            // Musht kubni ushlab turadi va buradi, ikkinchi qo'l qatlamni aylantiradi.
            if (p.pressed && drag == null && !busy && p.state?.fist != true) { val h = hit(p.ray); if (h != null) drag = Drag(p.id, h.second, h.first, part(h.first, axisOf(h.second))) else if (spin == null) { spin = p.id to p.pos; spinRot = p.rot } }
            else if (p.pressed && drag?.id != p.id && spin == null) { spin = p.id to p.pos; spinRot = p.rot }
            drag?.takeIf { it.id == p.id }?.let { d ->
                if (!p.down) { turn?.let { t -> t.goal = Math.round(t.angle / HALF) * HALF }; drag = null; return@let }
                // Sudrash shu yuz tekisligida o'lchanadi.
                val inv = orient.inverse(); val o = inv.rotate(p.ray.from - center); val v = inv.rotate(p.ray.dir); val a = axisOf(d.normal)
                if (abs(part(v, a)) < .05f) return@let
                val q = o + v * ((d.plane - part(o, a)) / part(v, a)) - d.at
                if (d.u == null && q.length() > size * .22f && turn == null) {
                    val u = (0..2).filter { it != a }.maxByOrNull { abs(part(q, it)) }!!; d.u = unit(u)
                    val ax = d.normal.cross(unit(u)); d.axis = axisOf(ax); d.sign = part(ax, d.axis)
                    d.layer = Math.round(part(d.at, d.axis) / size).coerceIn(-1, 1); turn = Turn(d.axis, d.layer, 0f); play(Sound.CLICK)
                }
                d.u?.let { u -> turn?.angle = (q.dot(u) / (size * 1.5f) * d.sign).coerceIn(-3.3f, 3.3f) }
            }
            spin?.takeIf { it.first == p.id }?.let { (_, was) ->
                if (!p.down) { spin = null; return@let }
                val d = p.pos - was; spin = p.id to p.pos
                var r = Quat.axis(Vec3(0f, 1f, 0f), d.x * 13f) * Quat.axis(Vec3(1f, 0f, 0f), -d.y * 13f)
                // Qo'lning o'z burilishi ham kubni aylantiradi.
                spinRot?.let { w -> if (p.hand != null) r = Quat.slerp(Quat.IDENTITY, p.rot * w.inverse(), .8f) * r }; spinRot = p.rot
                orient = (r * orient).normalized()
            }
        }
        if (drag != null && i.pointers.none { it.id == drag!!.id }) { turn?.let { it.goal = Math.round(it.angle / HALF) * HALF }; drag = null }
        if (spin != null && i.pointers.none { it.id == spin!!.first }) spin = null
        if (turn == null) queue.removeFirstOrNull()?.let { turn = Turn(it.first, it.second, 0f, it.third * HALF) }
        turn?.let { t ->
            val g = t.goal ?: return@let
            val speed = if (queue.isNotEmpty() || scrambled && !solving && started == 0L) 22f else 9f
            val left = g - t.angle; t.angle += left.coerceIn(-speed * i.dt, speed * i.dt)
            if (abs(g - t.angle) < .004f) {
                turn = null; val n = Math.round(g / HALF)
                if (n != 0) {
                    repeat(abs(n)) { apply(t.axis, t.layer, if (n > 0) 1 else -1) }; play(Sound.TURN)
                    if (queue.isEmpty()) {
                        if (solving) { solving = false; scrambled = false; status = "Yechildi"; log.clear() }
                        else if (undoing) undoing = false
                        else if (scrambled && started == 0L) { started = now; status = "Boshladik!" }
                        else { moves++; if (scrambled && solved()) { status = "Barakalla! ${(now - started) / 1000} soniya, $moves yurish"; scrambled = false; play(Sound.WIN) } }
                    }
                }
            }
        }
        score = if (started > 0 && scrambled) "${(now - started) / 1000} s, $moves yurish" else "$moves yurish"
        val t = turn
        for (c in cubies) {
            var q = Quat.IDENTITY; if (t != null && Math.round(part(c.p, t.axis)) == t.layer) q = Quat.axis(unit(t.axis), t.angle)
            val pose = Pose(center + orient.rotate(q.rotate(c.p * size)), (orient * q * c.q).normalized())
            draw(1, pose, rgb(.018f, .018f, .02f), rough = .35f)
            for (a in 0..2) { val s = part(c.home, a); if (s == 0f) continue
                val n = unit(a) * s; draw(2, pose * Pose(n * (size * .493f), Quat.between(Vec3(0f, 0f, 1f), n)), COLORS[a * 2 + if (s > 0) 0 else 1], rough = .25f) }
        }
    }
    private fun axisOf(v: Vec3) = if (abs(v.x) > .5f) 0 else if (abs(v.y) > .5f) 1 else 2
    private companion object {
        const val HALF = Math.PI.toFloat() / 2
        val COLORS = listOf(rgb(.70f, .03f, .03f), rgb(.95f, .26f, .02f), rgb(.85f, .85f, .85f), rgb(.90f, .70f, .02f), rgb(.02f, .42f, .10f), rgb(.02f, .12f, .60f))
    }
}

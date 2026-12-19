package uz.m1.v5.kernel.board

import kotlin.random.Random

/**
 * Shashka (rus/o'zbek qoidalari, R-407): oddiy dona oldinga yuradi, orqaga ham uradi;
 * urish majburiy va ketma-ket davom etadi; dama (shoh) uzoqqa yuradi va uzoqdan uradi;
 * urish paytida oxirgi qatorga yetgan dona darhol dama bo'lib urishni davom ettiradi;
 * urilgan donalar yurish oxirida olinadi (bitta donani ikki marta urib bo'lmaydi).
 * Taxta: 8×8, indeks = qator*8 + ustun, qator 0 — oq tomoni. Qora kataklar: (qator+ustun) toq.
 */
class Checkers {
    companion object {
        const val MAN = 1; const val KING = 2
        const val WHITE = 1; const val BLACK = -1
        private val DIRS = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        fun idx(r: Int, c: Int) = r * 8 + c
        fun dark(r: Int, c: Int) = (r + c) % 2 == 1
    }

    /** Yurish: bosib o'tilgan kataklar (birinchisi — boshlang'ich) va urilganlar. */
    data class Move(val path: List<Int>, val captured: List<Int>, val promotes: Boolean) {
        val from get() = path.first()
        val to get() = path.last()
        fun code() = path.joinToString("-")
    }

    val board = IntArray(64)
    var side = WHITE; private set
    var quietMoves = 0; private set
    private class Undo(val move: Move, val piece: Int, val capturedPieces: List<Int>, val quiet: Int)
    private val history = ArrayList<Undo>()
    val moveCount get() = history.size
    val lastMove get() = history.lastOrNull()?.move

    init { reset() }

    fun reset() {
        board.fill(0)
        for (r in 0 until 8) for (c in 0 until 8) if (dark(r, c)) {
            if (r < 3) board[idx(r, c)] = MAN
            if (r > 4) board[idx(r, c)] = -MAN
        }
        side = WHITE; quietMoves = 0; history.clear()
    }

    private fun inside(r: Int, c: Int) = r in 0..7 && c in 0..7
    private fun own(v: Int, s: Int) = v != 0 && (v > 0) == (s > 0)
    private fun enemy(v: Int, s: Int) = v != 0 && (v > 0) != (s > 0)

    fun legalMoves(): List<Move> {
        val caps = ArrayList<Move>()
        for (i in 0 until 64) if (own(board[i], side)) captures(i, board[i], caps)
        if (caps.isNotEmpty()) return caps
        val out = ArrayList<Move>()
        for (i in 0 until 64) {
            val v = board[i]; if (!own(v, side)) continue
            val r = i / 8; val c = i % 8
            if (kotlin.math.abs(v) == MAN) {
                for (dc in intArrayOf(-1, 1)) {
                    val nr = r + side; val nc = c + dc
                    if (inside(nr, nc) && board[idx(nr, nc)] == 0) out += Move(listOf(i, idx(nr, nc)), emptyList(), nr == lastRow(side))
                }
            } else {
                for (d in DIRS) {
                    var nr = r + d[0]; var nc = c + d[1]
                    while (inside(nr, nc) && board[idx(nr, nc)] == 0) { out += Move(listOf(i, idx(nr, nc)), emptyList(), false); nr += d[0]; nc += d[1] }
                }
            }
        }
        return out
    }

    private fun lastRow(s: Int) = if (s == WHITE) 7 else 0

    /** Hamma urish ketma-ketliklari (chuqurlik bo'yicha), urilganlar yurish oxirigacha taxtada qoladi. */
    private fun captures(start: Int, piece: Int, out: MutableList<Move>) {
        val path = arrayListOf(start)
        val taken = ArrayList<Int>()
        board[start] = 0 // o'z katagidan o'tib ketishi mumkin
        fun rec(pos: Int, king: Boolean, promoted: Boolean) {
            val r = pos / 8; val c = pos % 8
            var extended = false
            for (d in DIRS) {
                if (!king) {
                    val mr = r + d[0]; val mc = c + d[1]; val lr = r + 2 * d[0]; val lc = c + 2 * d[1]
                    if (!inside(lr, lc)) continue
                    val mid = idx(mr, mc); val land = idx(lr, lc)
                    if (enemy(board[mid], side) && mid !in taken && board[land] == 0) {
                        extended = true
                        taken += mid; path += land
                        val becomes = lr == lastRow(side)
                        rec(land, becomes, promoted || becomes)
                        taken.removeAt(taken.lastIndex); path.removeAt(path.lastIndex)
                    }
                } else {
                    var nr = r + d[0]; var nc = c + d[1]
                    while (inside(nr, nc) && board[idx(nr, nc)] == 0) { nr += d[0]; nc += d[1] }
                    if (!inside(nr, nc)) continue
                    val mid = idx(nr, nc)
                    if (!enemy(board[mid], side) || mid in taken) continue
                    var lr = nr + d[0]; var lc = nc + d[1]
                    while (inside(lr, lc) && board[idx(lr, lc)] == 0) {
                        extended = true
                        val land = idx(lr, lc)
                        taken += mid; path += land
                        rec(land, true, promoted)
                        taken.removeAt(taken.lastIndex); path.removeAt(path.lastIndex)
                        lr += d[0]; lc += d[1]
                    }
                }
            }
            if (!extended && taken.isNotEmpty()) out += Move(path.toList(), taken.toList(), promoted && kotlin.math.abs(piece) == MAN)
        }
        rec(start, kotlin.math.abs(piece) == KING, false)
        board[start] = piece
    }

    fun make(m: Move) {
        val piece = board[m.from]
        val caps = m.captured.map { board[it] }
        history += Undo(m, piece, caps, quietMoves)
        board[m.from] = 0
        for (c in m.captured) board[c] = 0
        board[m.to] = if (m.promotes || (kotlin.math.abs(piece) == MAN && m.to / 8 == lastRow(side))) KING * side else piece
        quietMoves = if (m.captured.isNotEmpty() || kotlin.math.abs(piece) == MAN) 0 else quietMoves + 1
        side = -side
    }

    fun undo() {
        val u = history.removeAt(history.lastIndex)
        side = -side
        board[u.move.to] = 0
        board[u.move.from] = u.piece
        u.move.captured.forEachIndexed { i, s -> board[s] = u.capturedPieces[i] }
        quietMoves = u.quiet
    }

    enum class Status { PLAYING, WHITE_WINS, BLACK_WINS, DRAW }

    fun status(): Status = when {
        legalMoves().isEmpty() -> if (side == WHITE) Status.BLACK_WINS else Status.WHITE_WINS
        quietMoves >= 30 -> Status.DRAW
        else -> Status.PLAYING
    }

    fun evaluate(): Int {
        var s = 0
        for (i in 0 until 64) {
            val v = board[i]; if (v == 0) continue
            val r = i / 8; val c = i % 8
            val center = if (c in 2..5 && r in 2..5) 8 else 0
            val score = if (kotlin.math.abs(v) == KING) 320 + center else 100 + (if (v > 0) r else 7 - r) * 6 + center +
                (if ((v > 0 && r == 0) || (v < 0 && r == 7)) 10 else 0) // orqa qatorni saqlash
            s += if (v > 0) score else -score
        }
        return s * side
    }

    private var deadline = 0L
    private var stopped = false

    private fun negamax(depth: Int, a0: Int, beta: Int, ply: Int): Int {
        if (System.currentTimeMillis() > deadline) { stopped = true; return 0 }
        val moves = legalMoves()
        if (moves.isEmpty()) return -100_000 + ply
        // Majburiy urishda chuqurlikni kamaytirmaymiz (taktika ko'rinsin).
        if (depth <= 0 && moves.first().captured.isEmpty()) return evaluate()
        var alpha = a0
        var best = -1_000_000
        for (m in moves.sortedByDescending { it.captured.size * 10 + (if (it.promotes) 5 else 0) }) {
            make(m)
            val sc = -negamax(depth - 1, -beta, -alpha, ply + 1)
            undo()
            if (stopped) return 0
            if (sc > best) best = sc
            if (sc > alpha) alpha = sc
            if (alpha >= beta) break
        }
        return best
    }

    fun search(maxDepth: Int, timeMs: Long): Move? {
        val moves = legalMoves()
        if (moves.size <= 1) return moves.firstOrNull()
        deadline = System.currentTimeMillis() + timeMs
        stopped = false
        var best = moves.first()
        for (d in 1..maxDepth) {
            var bestScore = -1_000_000
            var cand = best
            for (m in listOf(best) + moves.filter { it != best }) {
                make(m)
                val sc = -negamax(d - 1, -1_000_000, -bestScore, 1)
                undo()
                if (stopped) break
                if (sc > bestScore) { bestScore = sc; cand = m }
            }
            if (stopped) break
            best = cand
        }
        return best
    }

    fun botMove(level: Int, rnd: Random = Random.Default): Move? {
        val moves = legalMoves()
        if (moves.isEmpty()) return null
        return when (level) {
            1 -> if (rnd.nextFloat() < 0.4f) moves.random(rnd) else search(2, 300)
            2 -> search(6, 600)
            else -> search(40, 1500)
        }
    }

    fun parse(code: String): Move? = legalMoves().firstOrNull { it.code() == code }
}

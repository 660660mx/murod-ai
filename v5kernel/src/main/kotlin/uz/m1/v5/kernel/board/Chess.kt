package uz.m1.v5.kernel.board

import kotlin.random.Random

/**
 * Shaxmat qoidalari va kuchli oflayn bot (R-408).
 * 10×12 "pochta qutisi" taxta, to'liq qoidalar (rokirovka, o'tib olish, aylantirish, shoh/mat/pat,
 * 50 yurish, uch marta takror, yetarli bo'lmagan material). Qidiruv: iterativ chuqurlashuv,
 * alfa-beta, tinchlik qidiruvi, transpozitsiya jadvali, killer va tarix evristikasi.
 * To'g'riligi perft sinovlari bilan tekshirilgan.
 */
class Chess {
    companion object {
        const val P = 1; const val N = 2; const val B = 3; const val R = 4; const val Q = 5; const val K = 6
        const val OFF = 99
        const val WHITE = 1; const val BLACK = -1
        const val START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        const val F_CAPTURE = 1; const val F_EP = 2; const val F_CASTLE = 4; const val F_DOUBLE = 8

        fun from(m: Int) = m and 127
        fun toSq(m: Int) = (m shr 7) and 127
        fun promo(m: Int) = (m shr 14) and 7
        fun flags(m: Int) = (m shr 17) and 15
        fun move(f: Int, t: Int, promo: Int = 0, flags: Int = 0) = f or (t shl 7) or (promo shl 14) or (flags shl 17)

        fun sq(file: Int, rank: Int) = 21 + file + rank * 10
        fun file(s: Int) = s % 10 - 1
        fun rank(s: Int) = s / 10 - 2
        fun name(s: Int) = "${'a' + file(s)}${rank(s) + 1}"
        fun parseSq(s: String) = sq(s[0] - 'a', s[1] - '1')

        private val KNIGHT = intArrayOf(-21, -19, -12, -8, 8, 12, 19, 21)
        private val KING = intArrayOf(-11, -10, -9, -1, 1, 9, 10, 11)
        private val BISHOP = intArrayOf(-11, -9, 9, 11)
        private val ROOK = intArrayOf(-10, -1, 1, 10)
        val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 20000)

        // Zobrist kalitlari: doimiy urug', har ishga tushishda bir xil.
        private val rnd = Random(20261219)
        private val ZP = Array(13) { LongArray(120) { rnd.nextLong() } }
        private val ZSIDE = rnd.nextLong()
        private val ZCASTLE = LongArray(16) { rnd.nextLong() }
        private val ZEP = LongArray(120) { rnd.nextLong() }

        // Oddiy baholash jadvallari (oq tomondan, a1..h8 tartibida).
        private val PST_P = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 5, 10, 10, -20, -20, 10, 10, 5, 5, -5, -10, 0, 0, -10, -5, 5, 0, 0, 0, 20, 20, 0, 0, 0, 5, 5, 10, 25, 25, 10, 5, 5, 10, 10, 20, 30, 30, 20, 10, 10, 50, 50, 50, 50, 50, 50, 50, 50, 0, 0, 0, 0, 0, 0, 0, 0)
        private val PST_N = intArrayOf(-50, -40, -30, -30, -30, -30, -40, -50, -40, -20, 0, 5, 5, 0, -20, -40, -30, 5, 10, 15, 15, 10, 5, -30, -30, 0, 15, 20, 20, 15, 0, -30, -30, 5, 15, 20, 20, 15, 5, -30, -30, 0, 10, 15, 15, 10, 0, -30, -40, -20, 0, 0, 0, 0, -20, -40, -50, -40, -30, -30, -30, -30, -40, -50)
        private val PST_B = intArrayOf(-20, -10, -10, -10, -10, -10, -10, -20, -10, 5, 0, 0, 0, 0, 5, -10, -10, 10, 10, 10, 10, 10, 10, -10, -10, 0, 10, 10, 10, 10, 0, -10, -10, 5, 5, 10, 10, 5, 5, -10, -10, 0, 5, 10, 10, 5, 0, -10, -10, 0, 0, 0, 0, 0, 0, -10, -20, -10, -10, -10, -10, -10, -10, -20)
        private val PST_R = intArrayOf(0, 0, 0, 5, 5, 0, 0, 0, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, 5, 10, 10, 10, 10, 10, 10, 5, 0, 0, 0, 0, 0, 0, 0, 0)
        private val PST_Q = intArrayOf(-20, -10, -10, -5, -5, -10, -10, -20, -10, 0, 5, 0, 0, 0, 0, -10, -10, 5, 5, 5, 5, 5, 0, -10, 0, 0, 5, 5, 5, 5, 0, -5, -5, 0, 5, 5, 5, 5, 0, -5, -10, 0, 5, 5, 5, 5, 0, -10, -10, 0, 0, 0, 0, 0, 0, -10, -20, -10, -10, -5, -5, -10, -10, -20)
        private val PST_K = intArrayOf(20, 30, 10, 0, 0, 10, 30, 20, 20, 20, 0, 0, 0, 0, 20, 20, -10, -20, -20, -20, -20, -20, -20, -10, -20, -30, -30, -40, -40, -30, -30, -20, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30)
        private val PST_KE = intArrayOf(-50, -30, -30, -30, -30, -30, -30, -50, -30, -30, 0, 0, 0, 0, -30, -30, -30, -10, 20, 30, 30, 20, -10, -30, -30, -10, 30, 40, 40, 30, -10, -30, -30, -10, 30, 40, 40, 30, -10, -30, -30, -10, 20, 30, 30, 20, -10, -30, -30, -20, -10, 0, 0, -10, -20, -30, -50, -40, -30, -20, -20, -30, -40, -50)
        private val PST = arrayOf(PST_P, PST_P, PST_N, PST_B, PST_R, PST_Q, PST_K)
    }

    val board = IntArray(120) { OFF }
    var side = WHITE; private set
    var castling = 0; private set
    var ep = 0; private set
    var halfmove = 0; private set
    var fullmove = 1; private set
    var hash = 0L; private set

    private class Undo(val move: Int, val captured: Int, val castling: Int, val ep: Int, val halfmove: Int, val hash: Long)
    private val history = ArrayList<Undo>(256)
    val moveCount get() = history.size
    val lastMove get() = history.lastOrNull()?.move ?: 0

    init { load(START) }

    fun load(fen: String) {
        val p = fen.trim().split(Regex("\\s+"))
        for (i in 0 until 120) board[i] = OFF
        for (r in 0 until 8) for (f in 0 until 8) board[sq(f, r)] = 0
        var r = 7; var f = 0
        for (c in p[0]) {
            when {
                c == '/' -> { r--; f = 0 }
                c.isDigit() -> f += c - '0'
                else -> {
                    val t = when (c.lowercaseChar()) { 'p' -> P; 'n' -> N; 'b' -> B; 'r' -> R; 'q' -> Q; else -> K }
                    board[sq(f, r)] = if (c.isUpperCase()) t else -t; f++
                }
            }
        }
        side = if (p.getOrNull(1) == "b") BLACK else WHITE
        castling = 0
        p.getOrNull(2)?.forEach { when (it) { 'K' -> castling = castling or 1; 'Q' -> castling = castling or 2; 'k' -> castling = castling or 4; 'q' -> castling = castling or 8 } }
        ep = p.getOrNull(3)?.takeIf { it != "-" }?.let { parseSq(it) } ?: 0
        halfmove = p.getOrNull(4)?.toIntOrNull() ?: 0
        fullmove = p.getOrNull(5)?.toIntOrNull() ?: 1
        history.clear()
        hash = computeHash()
    }

    fun fen(): String = buildString {
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0 until 8) {
                val v = board[sq(f, r)]
                if (v == 0) { empty++; continue }
                if (empty > 0) { append(empty); empty = 0 }
                val c = " pnbrqk"[kotlin.math.abs(v)]
                append(if (v > 0) c.uppercaseChar() else c)
            }
            if (empty > 0) append(empty)
            if (r > 0) append('/')
        }
        append(if (side == WHITE) " w " else " b ")
        append(if (castling == 0) "-" else buildString { if (castling and 1 != 0) append('K'); if (castling and 2 != 0) append('Q'); if (castling and 4 != 0) append('k'); if (castling and 8 != 0) append('q') })
        append(' ').append(if (ep == 0) "-" else name(ep)).append(' ').append(halfmove).append(' ').append(fullmove)
    }

    private fun pieceIndex(v: Int) = v + 6

    private fun computeHash(): Long {
        var h = 0L
        for (s in 21..98) { val v = board[s]; if (v != 0 && v != OFF) h = h xor ZP[pieceIndex(v)][s] }
        if (side == BLACK) h = h xor ZSIDE
        h = h xor ZCASTLE[castling]
        if (ep != 0) h = h xor ZEP[ep]
        return h
    }

    // ---------- Hujum va yurishlar ----------

    fun attacked(s: Int, att: Int): Boolean {
        // Piyoda
        val pd = if (att == WHITE) -10 else 10
        if (board[s + pd - 1] == P * att || board[s + pd + 1] == P * att) return true
        for (d in KNIGHT) if (board[s + d] == N * att) return true
        for (d in KING) if (board[s + d] == K * att) return true
        for (d in BISHOP) {
            var t = s + d
            while (board[t] == 0) t += d
            if (board[t] == B * att || board[t] == Q * att) return true
        }
        for (d in ROOK) {
            var t = s + d
            while (board[t] == 0) t += d
            if (board[t] == R * att || board[t] == Q * att) return true
        }
        return false
    }

    fun kingSquare(c: Int): Int { for (s in 21..98) if (board[s] == K * c) return s; return 0 }
    fun inCheck(c: Int = side) = attacked(kingSquare(c), -c)

    /** Psevdo-qonuniy yurishlar [out] ga; capturesOnly — tinchlik qidiruvi uchun. */
    fun pseudo(out: IntArray, capturesOnly: Boolean = false): Int {
        var n = 0
        val us = side
        for (s in 21..98) {
            val v = board[s]
            if (v == OFF || v == 0 || (v > 0) != (us > 0)) continue
            when (kotlin.math.abs(v)) {
                P -> {
                    val fwd = 10 * us
                    val lastRank = if (us == WHITE) 7 else 0
                    val startRank = if (us == WHITE) 1 else 6
                    val t = s + fwd
                    if (board[t] == 0) {
                        if (rank(t) == lastRank) { for (pr in intArrayOf(Q, N, R, B)) out[n++] = move(s, t, pr) }
                        else if (!capturesOnly) {
                            out[n++] = move(s, t)
                            if (rank(s) == startRank && board[t + fwd] == 0) out[n++] = move(s, t + fwd, 0, F_DOUBLE)
                        }
                    }
                    for (d in intArrayOf(fwd - 1, fwd + 1)) {
                        val c = s + d; val tv = board[c]
                        if (tv != OFF && tv != 0 && (tv > 0) != (us > 0)) {
                            if (rank(c) == lastRank) { for (pr in intArrayOf(Q, N, R, B)) out[n++] = move(s, c, pr, F_CAPTURE) }
                            else out[n++] = move(s, c, 0, F_CAPTURE)
                        } else if (c == ep && ep != 0) out[n++] = move(s, c, 0, F_CAPTURE or F_EP)
                    }
                }
                N -> for (d in KNIGHT) n = step(out, n, s, s + d, us, capturesOnly)
                K -> {
                    for (d in KING) n = step(out, n, s, s + d, us, capturesOnly)
                    if (!capturesOnly) n = castles(out, n, us)
                }
                B -> n = slide(out, n, s, BISHOP, us, capturesOnly)
                R -> n = slide(out, n, s, ROOK, us, capturesOnly)
                Q -> { n = slide(out, n, s, BISHOP, us, capturesOnly); n = slide(out, n, s, ROOK, us, capturesOnly) }
            }
        }
        return n
    }

    private fun step(out: IntArray, n0: Int, s: Int, t: Int, us: Int, capOnly: Boolean): Int {
        var n = n0
        val tv = board[t]
        if (tv == OFF) return n
        if (tv == 0) { if (!capOnly) out[n++] = move(s, t) }
        else if ((tv > 0) != (us > 0)) out[n++] = move(s, t, 0, F_CAPTURE)
        return n
    }

    private fun slide(out: IntArray, n0: Int, s: Int, dirs: IntArray, us: Int, capOnly: Boolean): Int {
        var n = n0
        for (d in dirs) {
            var t = s + d
            while (board[t] == 0) { if (!capOnly) out[n++] = move(s, t); t += d }
            val tv = board[t]
            if (tv != OFF && (tv > 0) != (us > 0)) out[n++] = move(s, t, 0, F_CAPTURE)
        }
        return n
    }

    private fun castles(out: IntArray, n0: Int, us: Int): Int {
        var n = n0
        if (us == WHITE) {
            if (castling and 1 != 0 && board[26] == 0 && board[27] == 0 && board[28] == R && !attacked(25, BLACK) && !attacked(26, BLACK) && !attacked(27, BLACK)) out[n++] = move(25, 27, 0, F_CASTLE)
            if (castling and 2 != 0 && board[24] == 0 && board[23] == 0 && board[22] == 0 && board[21] == R && !attacked(25, BLACK) && !attacked(24, BLACK) && !attacked(23, BLACK)) out[n++] = move(25, 23, 0, F_CASTLE)
        } else {
            if (castling and 4 != 0 && board[96] == 0 && board[97] == 0 && board[98] == -R && !attacked(95, WHITE) && !attacked(96, WHITE) && !attacked(97, WHITE)) out[n++] = move(95, 97, 0, F_CASTLE)
            if (castling and 8 != 0 && board[94] == 0 && board[93] == 0 && board[92] == 0 && board[91] == -R && !attacked(95, WHITE) && !attacked(94, WHITE) && !attacked(93, WHITE)) out[n++] = move(95, 93, 0, F_CASTLE)
        }
        return n
    }

    private val castleMask = IntArray(120) { 15 }.also { it[25] = 15 and 3.inv(); it[21] = 15 and 2.inv(); it[28] = 15 and 1.inv(); it[95] = 15 and 12.inv(); it[91] = 15 and 8.inv(); it[98] = 15 and 4.inv() }

    /** Yurishni qiladi. @return qonuniy bo'lsa true (aks holda qaytarib qo'yiladi). */
    fun make(m: Int): Boolean {
        val f = from(m); val t = toSq(m); val fl = flags(m)
        val piece = board[f]
        val captured = if (fl and F_EP != 0) board[t - 10 * side] else board[t]
        history += Undo(m, captured, castling, ep, halfmove, hash)
        var h = hash
        h = h xor ZCASTLE[castling]
        if (ep != 0) h = h xor ZEP[ep]
        // Olib tashlash
        if (fl and F_EP != 0) { val cs = t - 10 * side; h = h xor ZP[pieceIndex(board[cs])][cs]; board[cs] = 0 }
        else if (captured != 0) h = h xor ZP[pieceIndex(captured)][t]
        h = h xor ZP[pieceIndex(piece)][f]
        board[f] = 0
        val placed = if (promo(m) != 0) promo(m) * side else piece
        board[t] = placed
        h = h xor ZP[pieceIndex(placed)][t]
        if (fl and F_CASTLE != 0) {
            val (rf, rt) = when (t) { 27 -> 28 to 26; 23 -> 21 to 24; 97 -> 98 to 96; else -> 91 to 94 }
            val rook = board[rf]
            board[rt] = rook; board[rf] = 0
            h = h xor ZP[pieceIndex(rook)][rf] xor ZP[pieceIndex(rook)][rt]
        }
        castling = castling and castleMask[f] and castleMask[t]
        ep = if (fl and F_DOUBLE != 0) f + 10 * side else 0
        halfmove = if (kotlin.math.abs(piece) == P || captured != 0) 0 else halfmove + 1
        if (side == BLACK) fullmove++
        side = -side
        h = h xor ZSIDE xor ZCASTLE[castling]
        if (ep != 0) h = h xor ZEP[ep]
        hash = h
        if (attacked(kingSquare(-side), side)) { undo(); return false }
        return true
    }

    fun undo() {
        val u = history.removeAt(history.lastIndex)
        val m = u.move
        side = -side
        if (side == BLACK) fullmove--
        val f = from(m); val t = toSq(m); val fl = flags(m)
        val moved = if (promo(m) != 0) P * side else board[t]
        board[f] = moved
        if (fl and F_EP != 0) { board[t] = 0; board[t - 10 * side] = u.captured } else board[t] = u.captured
        if (fl and F_CASTLE != 0) {
            val (rf, rt) = when (t) { 27 -> 28 to 26; 23 -> 21 to 24; 97 -> 98 to 96; else -> 91 to 94 }
            board[rf] = board[rt]; board[rt] = 0
        }
        castling = u.castling; ep = u.ep; halfmove = u.halfmove; hash = u.hash
    }

    fun legalMoves(): List<Int> {
        val buf = IntArray(256)
        val n = pseudo(buf)
        val out = ArrayList<Int>(n)
        for (i in 0 until n) if (make(buf[i])) { undo(); out += buf[i] }
        return out
    }

    fun perft(depth: Int): Long {
        if (depth == 0) return 1
        val buf = IntArray(256)
        val n = pseudo(buf)
        var total = 0L
        for (i in 0 until n) if (make(buf[i])) { total += perft(depth - 1); undo() }
        return total
    }

    fun uci(m: Int) = name(from(m)) + name(toSq(m)) + (if (promo(m) != 0) " pnbrq"[promo(m)].toString() else "")
    fun parseUci(s: String): Int? = legalMoves().firstOrNull { uci(it) == s }

    // ---------- O'yin holati ----------

    enum class Status { PLAYING, CHECKMATE, STALEMATE, DRAW_50, DRAW_REPETITION, DRAW_MATERIAL }

    fun status(): Status {
        if (legalMoves().isEmpty()) return if (inCheck()) Status.CHECKMATE else Status.STALEMATE
        if (halfmove >= 100) return Status.DRAW_50
        if (repetitions() >= 3) return Status.DRAW_REPETITION
        if (insufficient()) return Status.DRAW_MATERIAL
        return Status.PLAYING
    }

    private fun repetitions(): Int {
        var c = 1
        var i = history.size - 2
        val stop = history.size - halfmove
        while (i >= 0 && i >= stop - 1) { if (history[i].hash == hash) c++; i -= 2 }
        return c
    }

    private fun insufficient(): Boolean {
        var minors = 0
        for (s in 21..98) {
            val v = kotlin.math.abs(board[s]); if (v == OFF || v == 0 || v == K) continue
            if (v == P || v == R || v == Q) return false
            minors++
        }
        return minors <= 1
    }

    // ---------- Baholash ----------

    fun evaluate(): Int {
        var score = 0
        var phase = 0
        for (s in 21..98) {
            val v = board[s]; if (v == OFF || v == 0) continue
            val t = kotlin.math.abs(v)
            if (t in N..Q) phase += intArrayOf(0, 0, 1, 1, 2, 4)[t]
        }
        val endgame = phase <= 6
        for (s in 21..98) {
            val v = board[s]; if (v == OFF || v == 0) continue
            val t = kotlin.math.abs(v)
            val idx = if (v > 0) rank(s) * 8 + file(s) else (7 - rank(s)) * 8 + file(s)
            val pst = if (t == K && endgame) PST_KE[idx] else PST[t][idx]
            val val0 = VALUE[t] + pst
            score += if (v > 0) val0 else -val0
        }
        return score * side
    }

    // ---------- Qidiruv ----------

    class SearchResult(val move: Int, val score: Int, val depth: Int, val nodes: Long)

    private val TT_SIZE = 1 shl 18
    private val ttKey = LongArray(TT_SIZE)
    private val ttData = LongArray(TT_SIZE) // move(24) | depth(8) | flag(2) | score(+32768, 16)
    private val killers = Array(64) { IntArray(2) }
    private val historyH = Array(120) { IntArray(120) }
    private var nodes = 0L
    private var deadline = 0L
    private var stopped = false
    private val MATE = 30000

    private fun ttPut(depth: Int, score: Int, flag: Int, m: Int) {
        val i = (hash ushr 46).toInt() and (TT_SIZE - 1)
        ttKey[i] = hash
        ttData[i] = (m.toLong() and 0xFFFFFF) or (depth.toLong() shl 24) or (flag.toLong() shl 32) or ((score + 32768).toLong() shl 34)
    }

    /**
     * Eng yaxshi yurishni topadi.
     * @param maxDepth chuqurlik chegarasi, @param timeMs vaqt chegarasi.
     */
    fun search(maxDepth: Int, timeMs: Long): SearchResult {
        nodes = 0; stopped = false
        deadline = System.currentTimeMillis() + timeMs
        for (k in killers) { k[0] = 0; k[1] = 0 }
        for (h in historyH) java.util.Arrays.fill(h, 0)
        val root = legalMoves()
        if (root.isEmpty()) return SearchResult(0, 0, 0, 0)
        var best = root[0]; var bestScore = 0; var reached = 0
        for (d in 1..maxDepth) {
            val (m, sc) = rootSearch(d, root, best)
            if (stopped && d > 1) break
            best = m; bestScore = sc; reached = d
            if (kotlin.math.abs(sc) > MATE - 100) break
            if (System.currentTimeMillis() > deadline) break
        }
        return SearchResult(best, bestScore, reached, nodes)
    }

    private fun rootSearch(depth: Int, moves: List<Int>, pv: Int): Pair<Int, Int> {
        var alpha = -MATE - 1; val beta = MATE + 1
        var best = pv; var bestScore = -MATE - 1
        val ordered = moves.sortedByDescending { if (it == pv) 1_000_000 else orderScore(it, 0) }
        for (m in ordered) {
            make(m)
            val sc = -negamax(depth - 1, -beta, -alpha, 1)
            undo()
            if (stopped) break
            if (sc > bestScore) { bestScore = sc; best = m }
            if (sc > alpha) alpha = sc
        }
        return best to bestScore
    }

    private fun orderScore(m: Int, ply: Int): Int {
        val fl = flags(m)
        if (fl and F_CAPTURE != 0) {
            val victim = if (fl and F_EP != 0) P else kotlin.math.abs(board[toSq(m)])
            return 100_000 + VALUE[victim] * 10 - VALUE[kotlin.math.abs(board[from(m)])] / 10
        }
        if (promo(m) == Q) return 90_000
        if (ply < 64 && (killers[ply][0] == m || killers[ply][1] == m)) return 80_000
        return historyH[from(m)][toSq(m)]
    }

    private fun negamax(depth0: Int, alpha0: Int, beta: Int, ply: Int): Int {
        if ((++nodes and 2047L) == 0L && System.currentTimeMillis() > deadline) stopped = true
        if (stopped) return 0
        if (ply > 0 && (halfmove >= 100 || repetitionsInSearch())) return 0
        val check = inCheck()
        val depth = if (check) depth0 + 1 else depth0
        if (depth <= 0) return quiesce(alpha0, beta, ply)
        var alpha = alpha0

        val ti = (hash ushr 46).toInt() and (TT_SIZE - 1)
        var ttMove = 0
        if (ttKey[ti] == hash) {
            val d = ttData[ti]
            ttMove = (d and 0xFFFFFF).toInt()
            val tDepth = ((d shr 24) and 0xFF).toInt()
            val flag = ((d shr 32) and 3).toInt()
            val sc = ((d shr 34) and 0xFFFF).toInt() - 32768
            if (tDepth >= depth) {
                if (flag == 0) return sc
                if (flag == 1 && sc >= beta) return sc
                if (flag == 2 && sc <= alpha) return sc
            }
        }

        val buf = IntArray(256)
        val n = pseudo(buf)
        val scores = IntArray(n) { if (buf[it] == ttMove) 2_000_000 else orderScore(buf[it], ply) }
        var legal = 0
        var bestScore = -MATE - 1
        var bestMove = 0
        for (i in 0 until n) {
            // Tanlash bo'yicha tartiblash: eng yaxshisi oldinga.
            var bi = i
            for (j in i + 1 until n) if (scores[j] > scores[bi]) bi = j
            val m = buf[bi]; buf[bi] = buf[i]; buf[i] = m
            val s0 = scores[bi]; scores[bi] = scores[i]; scores[i] = s0
            if (!make(m)) continue
            legal++
            val sc = -negamax(depth - 1, -beta, -alpha, ply + 1)
            undo()
            if (stopped) return 0
            if (sc > bestScore) { bestScore = sc; bestMove = m }
            if (sc > alpha) alpha = sc
            if (alpha >= beta) {
                if (flags(m) and F_CAPTURE == 0 && ply < 64) {
                    if (killers[ply][0] != m) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                    historyH[from(m)][toSq(m)] += depth * depth
                }
                break
            }
        }
        if (legal == 0) return if (check) -MATE + ply else 0
        ttPut(depth, bestScore, if (bestScore >= beta) 1 else if (bestScore <= alpha0) 2 else 0, bestMove)
        return bestScore
    }

    private fun repetitionsInSearch(): Boolean {
        var i = history.size - 2
        val stop = history.size - halfmove
        while (i >= 0 && i >= stop - 1) { if (history[i].hash == hash) return true; i -= 2 }
        return false
    }

    private fun quiesce(alpha0: Int, beta: Int, ply: Int): Int {
        if ((++nodes and 2047L) == 0L && System.currentTimeMillis() > deadline) stopped = true
        if (stopped) return 0
        val stand = evaluate()
        if (stand >= beta) return stand
        var alpha = maxOf(alpha0, stand)
        if (ply > 60) return stand
        val buf = IntArray(128)
        val n = pseudo(buf, capturesOnly = true)
        val scores = IntArray(n) { orderScore(buf[it], ply) }
        for (i in 0 until n) {
            var bi = i
            for (j in i + 1 until n) if (scores[j] > scores[bi]) bi = j
            val m = buf[bi]; buf[bi] = buf[i]; buf[i] = m
            val s0 = scores[bi]; scores[bi] = scores[i]; scores[i] = s0
            if (!make(m)) continue
            val sc = -quiesce(-beta, -alpha, ply + 1)
            undo()
            if (stopped) return 0
            if (sc >= beta) return sc
            if (sc > alpha) alpha = sc
        }
        return alpha
    }

    /** Bot darajasi: 1 — yangi boshlovchi (tasodif bor), 2 — havaskor, 3 — kuchli. */
    fun botMove(level: Int, rnd: Random = Random.Default): Int {
        val moves = legalMoves()
        if (moves.isEmpty()) return 0
        return when (level) {
            1 -> if (rnd.nextFloat() < 0.35f) moves.random(rnd) else search(2, 300).move
            2 -> search(4, 700).move
            else -> search(64, 1800).move
        }
    }
}

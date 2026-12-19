package uz.m1.v5.kernel.board

import kotlin.random.Random

/**
 * Bitta umumiy taxta interfeysi: ekran shaxmat va shashkani bir xil chizadi va boshqaradi.
 * Kataklar: 0..63, `qator * 8 + ustun`, 0-qator — oqlar tomoni (pastda).
 * Dona: 0 — bo'sh, ishora — rang (+oq, -qora), mutlaq qiymat — turi (o'yin o'zi biladi).
 */
interface BoardRules {
    val id: String
    val side: Int
    val moves: List<String>
    fun piece(cell: Int): Int
    /** Yura oladigan donalar. */
    fun movable(): Set<Int>
    /** Shu donaning boradigan joylari. */
    fun targets(from: Int): Set<Int>
    /** Piyoda oxirgi qatorga yetadimi (shaxmatda shakl tanlanadi). */
    fun needsPromotion(from: Int, to: Int): Boolean = false
    /** Yurish kodini qaytaradi yoki null (noqonuniy). [promo] shaxmatda: 2..5 (N,B,R,Q). */
    fun play(from: Int, to: Int, promo: Int = 5): String?
    fun playCode(code: String): Boolean
    fun undo(): Boolean
    fun reset()
    /** Oxirgi yurishda qatnashgan kataklar (ajratib ko'rsatish uchun). */
    fun lastCells(): List<Int>
    /** Shoh shohda bo'lsa uning katagi, aks holda -1. */
    fun checkCell(): Int = -1
    fun result(): Result
    /** Mustaqil nusxa: bot alohida oqimda o'ylaydi, asl taxtaga tegmaydi. */
    fun copy(): BoardRules
    /** Bot yurishi (kod). Og'ir: asosiy oqimdan tashqarida chaqiriladi. */
    fun botMove(level: Int, rnd: Random = Random.Default): String?

    enum class Outcome { PLAYING, WHITE_WINS, BLACK_WINS, DRAW }
    data class Result(val outcome: Outcome, val text: String)

    companion object {
        fun create(id: String): BoardRules = if (id == "shashka") CheckersRules() else ChessRules()
        fun name(cell: Int) = "${'a' + cell % 8}${cell / 8 + 1}"
    }
}

class ChessRules : BoardRules {
    private var g = Chess()
    override val id = "shaxmat"
    override val side get() = g.side
    override val moves = ArrayList<String>()
    private fun sq(cell: Int) = Chess.sq(cell % 8, cell / 8)
    private fun cell(sq: Int) = Chess.rank(sq) * 8 + Chess.file(sq)
    private var cache: List<Int>? = null
    private fun legal() = cache ?: g.legalMoves().also { cache = it }

    override fun piece(cell: Int) = g.board[sq(cell)]
    override fun movable() = legal().map { cell(Chess.from(it)) }.toSet()
    override fun targets(from: Int) = legal().filter { cell(Chess.from(it)) == from }.map { cell(Chess.toSq(it)) }.toSet()
    override fun needsPromotion(from: Int, to: Int) = legal().any { cell(Chess.from(it)) == from && cell(Chess.toSq(it)) == to && Chess.promo(it) != 0 }
    override fun play(from: Int, to: Int, promo: Int): String? {
        val m = legal().filter { cell(Chess.from(it)) == from && cell(Chess.toSq(it)) == to }
            .let { c -> c.firstOrNull { Chess.promo(it) == promo } ?: c.firstOrNull { Chess.promo(it) == 0 } } ?: return null
        return apply(m)
    }
    private fun apply(m: Int): String { val u = g.uci(m); g.make(m); moves += u; cache = null; return u }
    override fun playCode(code: String): Boolean { val m = g.parseUci(code) ?: return false; apply(m); return true }
    override fun undo(): Boolean { if (moves.isEmpty()) return false; g.undo(); moves.removeAt(moves.lastIndex); cache = null; return true }
    override fun reset() { g = Chess(); moves.clear(); cache = null }
    override fun lastCells(): List<Int> { val m = g.lastMove; return if (m == 0) emptyList() else listOf(cell(Chess.from(m)), cell(Chess.toSq(m))) }
    override fun checkCell() = if (g.inCheck()) cell(g.kingSquare(g.side)) else -1
    override fun result(): BoardRules.Result = when (g.status()) {
        Chess.Status.CHECKMATE -> if (g.side == Chess.WHITE) BoardRules.Result(BoardRules.Outcome.BLACK_WINS, "Mat! Qoralar yutdi.")
            else BoardRules.Result(BoardRules.Outcome.WHITE_WINS, "Mat! Oqlar yutdi.")
        Chess.Status.STALEMATE -> BoardRules.Result(BoardRules.Outcome.DRAW, "Pat: durang.")
        Chess.Status.DRAW_50 -> BoardRules.Result(BoardRules.Outcome.DRAW, "50 yurish qoidasi: durang.")
        Chess.Status.DRAW_REPETITION -> BoardRules.Result(BoardRules.Outcome.DRAW, "Uch marta takrorlandi: durang.")
        Chess.Status.DRAW_MATERIAL -> BoardRules.Result(BoardRules.Outcome.DRAW, "Mat qilishga dona yetmaydi: durang.")
        Chess.Status.PLAYING -> BoardRules.Result(BoardRules.Outcome.PLAYING,
            (if (g.side == Chess.WHITE) "Oqlar" else "Qoralar") + " yuradi" + if (g.inCheck()) " — shoh!" else "")
    }
    override fun copy(): BoardRules = ChessRules().also { c -> moves.forEach { c.playCode(it) } }
    override fun botMove(level: Int, rnd: Random): String? { val m = g.botMove(level, rnd); return if (m == 0) null else g.uci(m) }
}

class CheckersRules : BoardRules {
    private val g = Checkers()
    override val id = "shashka"
    override val side get() = g.side
    override val moves = ArrayList<String>()
    private var cache: List<Checkers.Move>? = null
    private fun legal() = cache ?: g.legalMoves().also { cache = it }

    override fun piece(cell: Int) = g.board[cell]
    override fun movable() = legal().map { it.from }.toSet()
    override fun targets(from: Int) = legal().filter { it.from == from }.map { it.to }.toSet()
    override fun play(from: Int, to: Int, promo: Int): String? {
        // Bir joyga bir necha yo'l bo'lsa — eng ko'p uradigani.
        val m = legal().filter { it.from == from && it.to == to }.maxByOrNull { it.captured.size } ?: return null
        return apply(m)
    }
    private fun apply(m: Checkers.Move): String { g.make(m); moves += m.code(); cache = null; return m.code() }
    override fun playCode(code: String): Boolean { val m = g.parse(code) ?: return false; apply(m); return true }
    override fun undo(): Boolean { if (moves.isEmpty()) return false; g.undo(); moves.removeAt(moves.lastIndex); cache = null; return true }
    override fun reset() { g.reset(); moves.clear(); cache = null }
    override fun lastCells(): List<Int> = g.lastMove?.path ?: emptyList()
    /** Majburiy urish: urilishi kerak bo'lgan donalarni ko'rsatish uchun. */
    fun mustCapture() = legal().any { it.captured.isNotEmpty() }
    override fun result(): BoardRules.Result = when (g.status()) {
        Checkers.Status.WHITE_WINS -> BoardRules.Result(BoardRules.Outcome.WHITE_WINS, "Oqlar yutdi!")
        Checkers.Status.BLACK_WINS -> BoardRules.Result(BoardRules.Outcome.BLACK_WINS, "Qoralar yutdi!")
        Checkers.Status.DRAW -> BoardRules.Result(BoardRules.Outcome.DRAW, "Durang.")
        Checkers.Status.PLAYING -> BoardRules.Result(BoardRules.Outcome.PLAYING,
            (if (g.side == Checkers.WHITE) "Oqlar" else "Qoralar") + " yuradi" + if (mustCapture()) " — urish majburiy" else "")
    }
    override fun copy(): BoardRules = CheckersRules().also { c -> moves.forEach { c.playCode(it) } }
    override fun botMove(level: Int, rnd: Random): String? = g.botMove(level, rnd)?.code()
}

/** Ovoz bilan yurish: "e2 e4", "ye ikki ye to'rt", "e2 dan e4 ga". */
object BoardVoice {
    private val letters = mapOf(
        "a" to 0, "b" to 1, "be" to 1, "bi" to 1, "c" to 2, "se" to 2, "si" to 2, "ts" to 2, "tse" to 2,
        "d" to 3, "de" to 3, "di" to 3, "e" to 4, "ye" to 4, "f" to 5, "ef" to 5, "g" to 6, "ge" to 6, "je" to 6,
        "h" to 7, "ash" to 7, "ha" to 7, "xa" to 7, "x" to 7,
    )
    private val digits = mapOf(
        "bir" to 1, "ikki" to 2, "uch" to 3, "to'rt" to 4, "tort" to 4, "besh" to 5, "olti" to 6, "yetti" to 7, "sakkiz" to 8,
    )

    /** Gapdagi kataklar ketma-ketligi (0..63). */
    fun squares(heard: String): List<Int> {
        val norm = uz.m1.v5.kernel.voice.UzText.normalize(heard)
            .replace(Regex("([a-hx])([1-8])"), "$1 $2").replace(Regex("([1-8])([a-h])"), "$1 $2")
        val tokens = norm.split(Regex("[^a-z0-9']+")).filter { it.isNotEmpty() }
            .map { it.removeSuffix("dan").removeSuffix("ga").ifEmpty { it } }
        val out = ArrayList<Int>()
        var file = -1
        for (t in tokens) {
            val d = t.toIntOrNull()?.takeIf { it in 1..8 } ?: digits[t]
            when {
                file >= 0 && d != null -> { out += (d - 1) * 8 + file; file = -1 }
                letters.containsKey(t) -> file = letters.getValue(t)
                else -> file = -1
            }
        }
        return out
    }
}

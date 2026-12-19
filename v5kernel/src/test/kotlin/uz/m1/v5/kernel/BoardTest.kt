package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.board.Checkers
import uz.m1.v5.kernel.board.Chess

class ChessTest {
    /** Perft: hamma yurishlar sonini mashhur pozitsiyalardagi aniq qiymatlar bilan solishtirish. */
    @Test fun perftStart() {
        val c = Chess()
        assertEquals(20L, c.perft(1)); assertEquals(400L, c.perft(2)); assertEquals(8902L, c.perft(3)); assertEquals(197281L, c.perft(4))
    }

    @Test fun perftKiwipete() {
        val c = Chess().apply { load("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1") }
        assertEquals(48L, c.perft(1)); assertEquals(2039L, c.perft(2)); assertEquals(97862L, c.perft(3))
    }

    @Test fun perftEndgame() {
        val c = Chess().apply { load("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1") }
        assertEquals(14L, c.perft(1)); assertEquals(191L, c.perft(2)); assertEquals(2812L, c.perft(3)); assertEquals(43238L, c.perft(4))
    }

    @Test fun perftPromotions() {
        val c = Chess().apply { load("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1") }
        assertEquals(6L, c.perft(1)); assertEquals(264L, c.perft(2)); assertEquals(9467L, c.perft(3))
    }

    @Test fun fenRoundTripAndHashRestore() {
        val c = Chess()
        val h = c.hash
        val m = c.parseUci("e2e4")!!
        c.make(m)
        assertEquals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", c.fen())
        c.undo()
        assertEquals(h, c.hash)
        assertEquals(Chess.START, c.fen())
    }

    @Test fun findsMateInOne() {
        val c = Chess().apply { load("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1") }
        assertEquals("d1d8", c.uci(c.search(4, 2000).move))
    }

    @Test fun takesHangingQueen() {
        val c = Chess().apply { load("4k3/8/8/3q4/8/8/3R4/4K3 w - - 0 1") }
        assertEquals("d2d5", c.uci(c.search(4, 2000).move))
    }

    @Test fun detectsMateAndStalemate() {
        val mate = Chess().apply { load("7k/6Q1/6K1/8/8/8/8/8 b - - 0 1") }
        assertEquals(Chess.Status.CHECKMATE, mate.status())
        val stale = Chess().apply { load("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1") }
        assertEquals(Chess.Status.STALEMATE, stale.status())
    }

    @Test fun strongBotIsFast() {
        val c = Chess()
        val t = System.currentTimeMillis()
        val r = c.search(64, 1500)
        val ms = System.currentTimeMillis() - t
        println("Shaxmat bot: chuqurlik ${r.depth}, ${r.nodes} tugun, $ms ms")
        assertTrue(ms < 2500)
        assertTrue(r.depth >= 5)
    }
}

class CheckersTest {
    @Test fun openingHasSevenMoves() = assertEquals(7, Checkers().legalMoves().size)

    private fun empty() = Checkers().apply { board.fill(0) }

    @Test fun captureIsMandatoryAndBackwardAllowed() {
        val g = empty()
        g.board[Checkers.idx(3, 3)] = Checkers.MAN
        g.board[Checkers.idx(2, 2)] = -Checkers.MAN // orqada
        g.board[Checkers.idx(0, 0)] = Checkers.MAN
        val moves = g.legalMoves()
        assertEquals(1, moves.size)
        assertEquals(listOf(Checkers.idx(3, 3), Checkers.idx(1, 1)), moves[0].path)
    }

    @Test fun multiJump() {
        val g = empty()
        g.board[Checkers.idx(0, 0)] = Checkers.MAN
        g.board[Checkers.idx(1, 1)] = -Checkers.MAN
        g.board[Checkers.idx(3, 3)] = -Checkers.MAN
        val m = g.legalMoves().single()
        assertEquals(2, m.captured.size)
        assertEquals(Checkers.idx(4, 4), m.to)
    }

    @Test fun flyingKingCapturesFromDistance() {
        val g = empty()
        g.board[Checkers.idx(0, 0)] = Checkers.KING
        g.board[Checkers.idx(4, 4)] = -Checkers.MAN
        val moves = g.legalMoves()
        assertTrue(moves.all { it.captured == listOf(Checkers.idx(4, 4)) })
        assertEquals(3, moves.size) // 5,5 / 6,6 / 7,7 ga tushish
    }

    @Test fun promotionDuringCaptureContinuesAsKing() {
        val g = empty()
        g.board[Checkers.idx(5, 1)] = Checkers.MAN
        g.board[Checkers.idx(6, 2)] = -Checkers.MAN
        g.board[Checkers.idx(5, 5)] = -Checkers.MAN // 7,3 dan dama bo'lib orqaga uradi
        val best = g.legalMoves().maxBy { it.captured.size }
        assertEquals(2, best.captured.size)
        g.make(best)
        assertEquals(Checkers.KING, g.board[best.to])
    }

    @Test fun undoRestores() {
        val g = Checkers()
        val before = g.board.copyOf()
        val m = g.legalMoves().first()
        g.make(m); g.undo()
        assertTrue(before.contentEquals(g.board))
        assertEquals(Checkers.WHITE, g.side)
    }

    @Test fun botPrefersWinningCapture() {
        val g = empty()
        g.board[Checkers.idx(2, 2)] = Checkers.MAN
        g.board[Checkers.idx(3, 3)] = -Checkers.MAN
        g.board[Checkers.idx(7, 7)] = -Checkers.MAN
        val m = g.botMove(3)!!
        assertNotEquals(0, m.captured.size)
    }
}

class BoardRulesTest {
    private fun c(n: String) = (n[1] - '1') * 8 + (n[0] - 'a')

    @org.junit.Test fun chessAdapterPlaysAndUndoes() {
        val b = uz.m1.v5.kernel.board.ChessRules()
        org.junit.Assert.assertEquals(setOf(c("e3"), c("e4")), b.targets(c("e2")))
        org.junit.Assert.assertEquals("e2e4", b.play(c("e2"), c("e4")))
        org.junit.Assert.assertNull(b.play(c("e4"), c("e6")))
        org.junit.Assert.assertEquals(listOf(c("e2"), c("e4")), b.lastCells())
        org.junit.Assert.assertEquals(-1, b.side)
        val copy = b.copy()
        org.junit.Assert.assertTrue(b.undo())
        org.junit.Assert.assertEquals(1, b.side)
        org.junit.Assert.assertEquals(-1, copy.side)
        // Mat Fool's mate orqali
        listOf("f2f3", "e7e5", "g2g4", "d8h4").forEach { org.junit.Assert.assertTrue(b.playCode(it)) }
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.board.BoardRules.Outcome.BLACK_WINS, b.result().outcome)
        org.junit.Assert.assertEquals(c("e1"), b.checkCell())
    }

    @org.junit.Test fun chessPromotionChoice() {
        val b = uz.m1.v5.kernel.board.ChessRules()
        listOf("h2h4", "g7g5", "h4g5", "h7h6", "g5h6", "a7a6", "h6h7", "a6a5").forEach { org.junit.Assert.assertTrue(it, b.playCode(it)) }
        org.junit.Assert.assertTrue(b.needsPromotion(c("h7"), c("g8")))
        org.junit.Assert.assertEquals("h7g8n", b.play(c("h7"), c("g8"), 2))
        org.junit.Assert.assertEquals(2, b.piece(c("g8")))
    }

    @org.junit.Test fun checkersAdapter() {
        val b = uz.m1.v5.kernel.board.CheckersRules()
        org.junit.Assert.assertEquals(4, b.movable().size)
        val from = b.movable().first()
        val to = b.targets(from).first()
        org.junit.Assert.assertNotNull(b.play(from, to))
        org.junit.Assert.assertEquals(-1, b.side)
        val bot = b.copy().botMove(2)
        org.junit.Assert.assertNotNull(bot)
        org.junit.Assert.assertTrue(b.playCode(bot!!))
    }

    @org.junit.Test fun voiceSquares() {
        val v = uz.m1.v5.kernel.board.BoardVoice
        org.junit.Assert.assertEquals(listOf(c("e2"), c("e4")), v.squares("e2 e4"))
        org.junit.Assert.assertEquals(listOf(c("e2"), c("e4")), v.squares("ye ikki ye to'rt"))
        org.junit.Assert.assertEquals(listOf(c("g1"), c("f3")), v.squares("g1 dan f3 ga"))
        org.junit.Assert.assertEquals(listOf(c("e2"), c("e4")), v.squares("Е2 Е4"))
        org.junit.Assert.assertEquals(listOf(c("b8"), c("c6")), v.squares("be sakkiz se olti"))
        org.junit.Assert.assertEquals(emptyList<Int>(), v.squares("salom qalaysan"))
    }

    @org.junit.Test fun gameVoiceIntents() {
        val p = uz.m1.v5.kernel.voice.CommandParser()

        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.UNDO, p.parse("yurishni qaytar").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.UNDO, p.parse("xatoni bekor qil").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.RESTART, p.parse("qaytadan boshla").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.RESTART, p.parse("yangi o'yin").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.RESIGN, p.parse("taslim bo'laman").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.HINT, p.parse("qanday yuray").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.HINT, p.parse("maslahat ber").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.NEW_TAB, p.parse("yangi oyna").intent)
        org.junit.Assert.assertEquals(uz.m1.v5.kernel.voice.Intent.BACK, p.parse("orqaga").intent)
    }
}

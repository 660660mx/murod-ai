package com.murodai.app

import com.murodai.app.games.TicTacToe
import com.murodai.app.tutor.Card
import com.murodai.app.tutor.Cefr
import com.murodai.app.tutor.PlacementTest
import com.murodai.app.tutor.Srs
import com.murodai.app.tutor.TutorPrompts
import com.murodai.app.tutor.TutorTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementTestTest {
    private fun answersUpTo(level: Cefr): Map<Int, Int> =
        PlacementTest.questions.withIndex().associate { (i, q) -> i to if (q.level <= level) q.answer else -1 }

    @Test fun eachLevelHasFourQuestions() = Cefr.entries.forEach { l -> assertEquals(4, PlacementTest.questions.count { it.level == l }) }
    @Test fun answersAreValid() = PlacementTest.questions.forEach { assertTrue(it.answer in it.options.indices) }
    @Test fun scoresB1() = assertEquals(Cefr.B1, PlacementTest.score(answersUpTo(Cefr.B1)))
    @Test fun scoresC2() = assertEquals(Cefr.C2, PlacementTest.score(answersUpTo(Cefr.C2)))
    @Test fun nothingIsA1() = assertEquals(Cefr.A1, PlacementTest.score(emptyMap()))
    @Test fun gapStopsProgress() {
        val a = answersUpTo(Cefr.C2).toMutableMap()
        PlacementTest.questions.withIndex().filter { it.value.level == Cefr.A2 }.forEach { a[it.index] = -1 }
        assertEquals(Cefr.A1, PlacementTest.score(a))
    }
}

class SrsTest {
    private val day = 86_400_000L

    @Test fun goodAnswersGrowInterval() {
        var c = Card("apple", "olma")
        c = Srs.review(c, 4, 0); assertEquals(1, c.interval)
        c = Srs.review(c, 4, 0); assertEquals(6, c.interval)
        c = Srs.review(c, 4, 0); assertTrue(c.interval >= 14)
        assertEquals(c.interval * day, c.due)
    }

    @Test fun failureResets() {
        val c = Srs.review(Card("x", "y", reps = 5, interval = 30), 1, 1000)
        assertEquals(0, c.reps); assertEquals(1, c.interval); assertTrue(c.ease >= 1.3)
    }

    @Test fun dueFilter() {
        val cards = listOf(Card("a", "", due = 5), Card("b", "", due = 50), Card("c", "", due = 1))
        assertEquals(listOf("c", "a"), Srs.due(cards, 10).map { it.word })
    }
}

class TutorTagsTest {
    @Test fun parsesAllTags() {
        val p = TutorTags.parse("Great job! What did you do?\n[[fix: I goed => I went]]\n[[word: journey | sayohat]]\n[[level: b2]]")
        assertEquals("Great job! What did you do?", p.clean)
        assertEquals(listOf("I goed" to "I went"), p.fixes)
        assertEquals(listOf("journey" to "sayohat"), p.words)
        assertEquals(Cefr.B2, p.level)
    }

    @Test fun plainTextUntouched() {
        val p = TutorTags.parse("Hello there")
        assertEquals("Hello there", p.clean); assertTrue(p.fixes.isEmpty()); assertNull(p.level)
    }

    @Test fun promptAdaptsToLevel() {
        assertTrue(TutorPrompts.conversation(Cefr.A1, "", "", emptyList(), "").contains("very simple"))
        assertTrue(TutorPrompts.conversation(Cefr.C1, "IT", "IELTS", listOf("a → b"), "Ali").contains("IELTS"))
    }
}

class TicTacToeTest {
    private fun b(s: String) = s.toCharArray()

    @Test fun detectsWinAndDraw() {
        assertEquals('X', TicTacToe.winner(b("XXX OO   ")))
        assertEquals('D', TicTacToe.winner(b("XOXXOOOXX")))
        assertNull(TicTacToe.winner(b("X        ")))
    }

    @Test fun takesWinningMove() = assertEquals(2, TicTacToe.bestMove(b("OO XX    "), 'O'))
    @Test fun blocksOpponent() = assertEquals(2, TicTacToe.bestMove(b("XX  O    "), 'O'))

    @Test fun perfectAiNeverLoses() {
        // X (tasodifiy o'yinchi) ko'p marta o'ynaydi, mukammal O hech qachon yutqazmasligi kerak
        val rnd = java.util.Random(7)
        repeat(200) {
            val board = CharArray(9) { ' ' }
            var turnX = it % 2 == 0
            while (TicTacToe.winner(board) == null) {
                if (turnX) { val free = board.indices.filter { i -> board[i] == ' ' }; board[free[rnd.nextInt(free.size)]] = 'X' }
                else board[TicTacToe.bestMove(board.copyOf(), 'O', 2)] = 'O'
                turnX = !turnX
            }
            assertTrue(TicTacToe.winner(board) != 'X')
        }
    }
}

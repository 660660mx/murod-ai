package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.kids.Cat
import uz.m1.v5.kernel.kids.FloorLayout
import uz.m1.v5.kernel.kids.MathQuiz
import uz.m1.v5.kernel.kids.StepSelector
import kotlin.random.Random

class KidsTest {
    @Test fun questionsAreCorrectAndOptionsValid() {
        for (level in 1..MathQuiz.MAX) {
            val q = MathQuiz(Random(level), level)
            repeat(200) {
                val x = q.next()
                assertTrue(x.text, x.answer in x.options)
                assertEquals(x.text, x.options.size, x.options.toSet().size)
                assertEquals(q.optionCount, x.options.size)
                assertTrue(x.options.all { it >= 0 })
                // Javobni matndan qayta hisoblab tekshiramiz.
                val t = x.text.replace(" = ?", "").replace("−", "-").replace("×", "*").replace("÷", "/")
                if (!t.contains("?")) assertEquals(x.text, eval(t), x.answer)
                if (level == 1) assertTrue(x.answer <= 5)
                if (level == 2) assertTrue(x.answer <= 10)
            }
        }
    }

    private fun eval(s: String): Int {
        val p = s.split(" ")
        var acc = p[0].toInt()
        var i = 1
        // Ko'paytirish/bo'lish avval (faqat "a * b + c" ko'rinishi uchun yetarli).
        val vals = ArrayList<Int>(); val ops = ArrayList<String>()
        vals += acc
        while (i < p.size) { ops += p[i]; vals += p[i + 1].toInt(); i += 2 }
        var k = 0
        while (k < ops.size) {
            if (ops[k] == "*" || ops[k] == "/") {
                val v = if (ops[k] == "*") vals[k] * vals[k + 1] else vals[k] / vals[k + 1]
                vals[k] = v; vals.removeAt(k + 1); ops.removeAt(k)
            } else k++
        }
        acc = vals[0]
        for (j in ops.indices) acc = if (ops[j] == "+") acc + vals[j + 1] else acc - vals[j + 1]
        return acc
    }

    @Test fun difficultyAdapts() {
        val q = MathQuiz(Random(1))
        repeat(4) { val x = q.next(); q.answer(x, x.answer) }
        assertEquals(2, q.level)
        repeat(2) { val x = q.next(); q.answer(x, x.answer + 100) }
        assertEquals(1, q.level)
    }

    @Test fun numberWords() {
        assertEquals("yetti", MathQuiz.words(7))
        assertEquals("yigirma uch", MathQuiz.words(23))
        assertEquals("o'n", MathQuiz.words(10))
        assertEquals("ellik", MathQuiz.words(50))
    }

    @Test fun stepSelectorNeedsDwellAndReturn() {
        val s = StepSelector(700)
        var t = 0L
        // Titrab turish: 0 va -1 orasida — tanlanmaydi.
        repeat(20) { assertEquals(-1, s.update(if (it % 3 == 0) -1 else 0, t)); t += 100 }
        // Barqaror turish: 0.7 s dan keyin tanlanadi.
        var chosen = -1
        repeat(10) { val c = s.update(1, t); if (c >= 0) chosen = c; t += 100 }
        assertEquals(1, chosen)
        // Markazga qaytmaguncha yangi tanlov yo'q.
        repeat(10) { assertEquals(-1, s.update(1, t)); t += 100 }
        repeat(5) { s.update(-1, t); t += 100 }
        assertFalse(s.needReturn)
    }

    @Test fun floorCells() {
        assertEquals(0, FloorLayout.cell(2, 0.25f, 0.8f, 0.5f, 0.8f))
        assertEquals(1, FloorLayout.cell(2, 0.75f, 0.8f, 0.5f, 0.8f))
        assertEquals(-1, FloorLayout.cell(2, 0.55f, 0.8f, 0.5f, 0.8f))
        assertEquals(1, FloorLayout.cell(3, 0.5f, 0.88f, 0.5f, 0.8f))
        assertEquals(3, FloorLayout.cell(4, 0.7f, 0.72f, 0.5f, 0.8f))  // orqa-o'ng
        assertEquals(0, FloorLayout.cell(4, 0.3f, 0.88f, 0.5f, 0.8f))  // old-chap
    }

    @Test fun catNeedsDecayAndCare() {
        val c = Cat()
        c.tick(1000L)
        c.tick(1000L + 5 * 3_600_000L)
        assertTrue(c.hunger < 0.5f)
        val before = c.coins
        assertNull(c.feed(0))
        assertEquals(before - 5, c.coins)
        c.coins = 0
        assertEquals("Tanga yetmaydi", c.feed(0))
        c.toggleSleep()
        c.tick(1000L + 8 * 3_600_000L)
        assertFalse(c.sleeping)  // to'liq dam olib uyg'ondi
        val copy = Cat().apply { decode(c.encode()) }
        assertEquals(c.encode(), copy.encode())
        c.coins = 100
        assertNull(c.buyHat(1)); assertEquals(1, c.hat); assertEquals(20, c.coins)
    }
}

package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class PressTest {
    private fun box(l: Int, t: Int, w: Int, h: Int, k: Any) = Box(l.toFloat(), t.toFloat(), (l + w).toFloat(), (t + h).toFloat(), k)

    @Test fun `magnit yaqin nishonni tanlaydi va chegarada miltillamaydi`() {
        val b = listOf(box(0, 0, 100, 100, "a"), box(110, 0, 100, 100, "b"), box(600, 0, 40, 40, "c"))
        assertEquals("a", Magnet.pick(50f, 50f, b, 60f)!!.key)
        assertEquals("b", Magnet.pick(106f, 50f, b, 60f)!!.key)
        assertEquals("ushlab turadi", "a", Magnet.pick(112f, 50f, b, 60f, "a")!!.key)
        assertEquals("b", Magnet.pick(150f, 50f, b, 60f, "a")!!.key)
        assertEquals("c", Magnet.pick(580f, 60f, b, 60f)!!.key); assertNull(Magnet.pick(400f, 400f, b, 60f))
        var flips = 0; var cur: Any? = "a"; val r = Random(1)
        repeat(300) { val n = Magnet.pick(105f + (r.nextFloat() - .5f) * 16, 50f, b, 60f, cur)!!.key; if (n != cur) flips++; cur = n }
        assertTrue("$flips", flips <= 1)
        val (x, y) = box(0, 0, 400, 50, 1).anchor(395f, 2f); assertTrue(x < 380 && y > 15)
    }

    @Test fun `katta qator ichidagi kichik tugma`() {
        val b = listOf(box(0, 0, 900, 120, "qator"), box(780, 10, 100, 100, "yopish"))
        assertEquals("yopish", Magnet.pick(830f, 60f, b, 60f)!!.key); assertEquals("yopish", Magnet.pick(770f, 60f, b, 60f)!!.key); assertEquals("qator", Magnet.pick(300f, 60f, b, 60f)!!.key)
    }

    private fun keys(): List<Key> {
        val rows = listOf("q w e r t y u i o p", "a s d f g h j k l ’", "oʻ gʻ z x c v b n m"); val out = ArrayList<Key>()
        rows.forEachIndexed { n, r -> val k = r.split(" "); val w = 1080f / k.size; k.forEachIndexed { i, s -> out += Key(s, s, i * w, n * 150f, (i + 1) * w, (n + 1) * 150f) } }
        return out
    }

    /** Qo'l qaltirashi: nuqta tugma markazidan o'rtacha uchdan bir tugma chetga tushadi. */
    @Test fun `adashgan bosishlarni lugat tuzatadi`() {
        val t = Typing(Typing.words(0)); val ks = keys(); val r = java.util.Random(5); var right = 0; var plain = 0; var n = 0
        for (w in listOf("salom", "toshkent", "video", "rahmat", "kitob", "maktab", "bugun", "yangiliklar", "youtube", "telefon", "qidirish")) {
            var typed = ""; var cur: Key? = null
            for (c in w) {
                val k = ks.first { it.value == c.toString() }; val x = k.cx + r.nextGaussian().toFloat() * 34; val y = k.cy + r.nextGaussian().toFloat() * 34
                cur = null; val got = t.pick(x, y, ks, typed, cur)!!; n++
                if (got === k) right++
                if (ks.minByOrNull { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) } === k) plain++
                typed += c
            }
        }
        assertTrue("lug'at bilan $right, lug'atsiz $plain, jami $n", right > plain && right >= n * .93f)
    }

    @Test fun `takliflar`() {
        val t = Typing(Typing.words(0))
        assertTrue("toshkent" in t.suggest("tosh")); assertTrue("salom" in t.suggest("salpm")); assertTrue("Rahmat" in t.suggest("Rahm"))
        assertTrue(t.suggest("").isEmpty()); t.learn("murodjon"); assertEquals("murodjon", t.suggest("mur").first())
        assertEquals("ўзбекистон", Typing.cyrillic("oʻzbekiston")); assertEquals("эшитиш", Typing.cyrillic("eshitish"))
        assertTrue("привет" in Typing(Typing.words(2)).suggest("прив"))
    }
}

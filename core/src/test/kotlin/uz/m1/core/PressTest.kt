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

    @Test fun `surib yozish - butun soz bir harakatda`() {
        val t = Typing(Typing.words(0)); val ks = keys(); val r = java.util.Random(3); var ok = 0; var top3 = 0; val words = listOf("salom", "rahmat", "toshkent", "video", "kitob", "maktab", "telefon", "yangiliklar", "qidirish", "bugun", "oʻyin", "musiqa", "ishlaydi", "yaxshi", "dastur")
        for (w in words) {
            val p = ArrayList<Pair<Float, Float>>(); var prev: Key? = null; var i = 0
            while (i < w.length) { val two = if (i + 1 < w.length) ks.firstOrNull { it.value == w.substring(i, i + 2) } else null; val k = two ?: ks.first { it.value == w[i].toString() }; i += if (two != null) 2 else 1
                prev?.let { q -> for (n in 1..7) p += lerp(q.cx, k.cx, n / 8f) + r.nextGaussian().toFloat() * 12 to lerp(q.cy, k.cy, n / 8f) + r.nextGaussian().toFloat() * 12 }; p += k.cx + r.nextGaussian().toFloat() * 26 to k.cy + r.nextGaussian().toFloat() * 26; prev = k }
            val g = t.swipe(p, ks); if (g.firstOrNull() == w) ok++; if (w in g) top3++
        }
        assertTrue("birinchi o'rinda $ok, uchlikda $top3 / ${words.size}", ok >= words.size - 3 && top3 >= words.size - 1)
    }

    /** Ikki qo'lning uch barmog'i navbatma-navbat bosadi, shovqin bilan. */
    @Test fun `pianinodagidek har barmoq oz tugmasini bosadi`() {
        val v = View3(1080f, 2100f, .87f); val ft = FingerTaps(); val r = java.util.Random(8); var want = 0; var right = 0; var wrong = 0; var late = 0f
        val plan = List(24) { Triple(600L + it * 260L, if (it % 2 == 0) Side.LEFT else Side.RIGHT, 1 + (it * 7) % 3) }; var due: Triple<Long, Side, Int>? = null
        for (k in 0..460) {
            val ms = k * 16L; plan.firstOrNull { it.first in ms - 15..ms }?.let { want++; due = it }
            val hands = Side.entries.mapIndexed { n, side ->
                val c = MutableList(5) { .10f + r.nextGaussian().toFloat() * .006f }
                for ((t, s, f) in plan) if (s == side && ms in t..t + 190) { val a = Math.sin((ms - t) / 190.0 * Math.PI).toFloat() * .30f; c[f] += a; if (f + 1 < 5) c[f + 1] += a * .35f; if (f > 1) c[f - 1] += a * .25f }
                val p = HandPoser.points(side, c).map { it + Vec3((n - .5f) * .12f, -.05f, -.4f) }
                SpaceHand(n + 1, side, p, HandSkeleton.palmPose(p, side), List(5) { HandMath.curl(p, it) }, .95f, .4f, DepthSource.ESTIMATED, Mat4.identity(), ms, 0)
            }
            val st = hands.associate { it.id to HandState(false, .2f, false, false, false, null, true) }
            for (t in ft.update(hands, st, v, ms)) { val d = due; if (d != null && d.third == t.finger && (d.second == Side.LEFT) == (t.hand == 1)) { right++; late += ms - d.first; due = null } else wrong++ }
        }
        assertEquals(24, want); assertTrue("to'g'ri $right, xato $wrong, kechikish ${late / right} ms", right >= 22 && wrong <= 1 && late / right < 130)
    }
    @Test fun `avtomatik tuzatish bitta xatoni tuzatadi, togri sozga tegmaydi`() {
        val t = Typing(Typing.words(0))
        assertEquals("salom", t.correct("salpm")); assertEquals("Kitob", t.correct("Kitbo")); assertNull(t.correct("salom")); assertNull(t.correct("ab")); assertNull(t.correct("NASA")); assertNull(t.correct("12a"))
    }
}

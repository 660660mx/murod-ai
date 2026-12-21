package uz.m1.v5.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.m1.v5.kernel.kids.math.Build
import uz.m1.v5.kernel.kids.math.ClueKind
import uz.m1.v5.kernel.kids.math.GameId
import uz.m1.v5.kernel.kids.math.Glyphs
import uz.m1.v5.kernel.kids.math.Item
import uz.m1.v5.kernel.kids.math.Kind
import uz.m1.v5.kernel.kids.math.MathGen
import uz.m1.v5.kernel.kids.math.MathMesh
import uz.m1.v5.kernel.kids.math.MathWords
import uz.m1.v5.kernel.kids.math.Question
import uz.m1.v5.kernel.kids.math.Role
import uz.m1.v5.kernel.kids.math.Shape
import uz.m1.v5.kernel.kids.math.Validator
import java.util.ArrayDeque

/** Matematika yadrosi: 20 o'yin × 10 daraja × ko'p urug' — har savol to'g'ri, tekshiriladigan va deterministik. */
class MathWorldTest {
    private val seeds = 1L..60L

    private fun all(f: (Question) -> Unit) {
        for (g in GameId.entries) for (l in 1..10) for (s in seeds) {
            val q = MathGen.make(g, l, s)
            try { f(q) } catch (e: AssertionError) { throw AssertionError("${q.id}: ${q.text} → ${e.message}", e) }
        }
    }

    private fun reachable(b: Build, target: Int): Boolean {
        val seen = HashSet<Int>(); val dq = ArrayDeque<Pair<Int, Int>>()
        dq += b.start to 0; seen += b.start
        while (dq.isNotEmpty()) {
            val (v, d) = dq.poll()
            if (v == target) return true
            if (d >= 40) continue
            for ((st, _) in b.steps) { val n = b.apply(v, st); if (seen.add(n)) dq += n to d + 1 }
        }
        return false
    }

    @Test fun everyQuestionIsWellFormed() {
        var n = 0
        all { q ->
            n++
            assertTrue("matn", q.text.isNotBlank() && q.speech.isNotBlank())
            assertTrue("tushuntirish", q.explanation.isNotBlank())
            assertTrue("maslahat", q.hints.isNotEmpty() && q.hints.all { it.isNotBlank() })
            assertTrue("qabul", q.answer in q.accepted)
            assertTrue("javob manfiy emas", q.answer >= 0)
            assertTrue(Validator.check(q, q.answer).correct)
            if (q.kind == Kind.CHOOSE) {
                assertTrue("variantlar soni ${q.options.size}", q.options.size in 2..4)
                assertEquals("qiymatlar takrorlanmaydi", q.options.size, q.options.map { it.value }.toSet().size)
                assertEquals("yozuvlar takrorlanmaydi", q.options.size, q.options.map { it.label }.toSet().size)
                assertEquals("bitta to'g'ri", 1, q.options.count { it.value in q.accepted })
                for (o in q.options) if (o.value !in q.accepted) {
                    val v = Validator.check(q, o.value)
                    assertFalse(v.correct); assertNotNull(v.error)
                }
                if (!q.valueIsIndex) assertTrue("son javoblar manfiy emas", q.options.all { it.value >= 0 })
            } else {
                val b = q.build!!
                assertTrue("qurib bo'ladi", reachable(b, q.answer))
            }
            assertTrue("sahna hajmi ${q.scene.size}", q.scene.size <= 170)
            for (it in q.scene + q.options.flatMap { o -> o.items }) {
                assertTrue("joy ${it.shape} ${it.x},${it.y},${it.z}", it.x.isFinite() && it.y.isFinite() && it.z.isFinite() && kotlin.math.abs(it.x) <= 2.2f && it.y in -0.1f..2.6f && kotlin.math.abs(it.z) <= 1.2f)
                if (it.shape == Shape.TEXT) assertTrue("belgi '${it.text}'", it.text.all { c -> Glyphs.supported(c) })
            }
        }
        assertEquals(20 * 10 * 60, n)
    }

    @Test fun deterministic() {
        for (g in GameId.entries) for (l in 1..10) assertEquals(MathGen.make(g, l, 42), MathGen.make(g, l, 42))
        // Turli urug' — turli savollar (har o'yin va darajada kamida 3 xil savol).
        for (g in GameId.entries) for (l in 1..10) assertTrue("$g L$l", (1L..20L).map { MathGen.make(g, l, it).let { q -> q.text + q.options.joinToString { o -> o.label } + q.answer } }.toSet().size >= 3)
    }

    // ---------- Mustaqil hisoblagich (generatorga bog'liq emas) ----------

    private fun evalExpr(e: String): Int {
        // Qavs uchun ichma-ich hisob.
        var s = e
        val par = Regex("\\(([^()]*)\\)")
        while (true) { val m = par.find(s) ?: break; s = s.replaceRange(m.range, evalFlat(m.groupValues[1]).toString()) }
        return evalFlat(s)
    }

    private fun evalFlat(e: String): Int {
        val toks = Regex("\\d+|[+−×÷-]").findAll(e).map { it.value }.toMutableList()
        var i = 1
        while (i < toks.size) { if (toks[i] == "×" || toks[i] == "÷") { val a = toks[i - 1].toInt(); val b = toks[i + 1].toInt(); val v = if (toks[i] == "×") a * b else { assertEquals(0, a % b); a / b }; toks[i - 1] = "$v"; toks.removeAt(i); toks.removeAt(i) } else i += 2 }
        var v = toks[0].toInt(); i = 1
        while (i < toks.size) { val b = toks[i + 1].toInt(); v = if (toks[i] == "+") v + b else v - b; i += 2 }
        return v
    }

    @Test fun arithmeticAnswersMatchIndependentEvaluator() {
        val eq = Regex("^([0-9+−×÷() ]+) = \\?$")
        var checked = 0
        all { q ->
            if (q.game in listOf(GameId.ADD_TOWN, GameId.SUB_FIELD, GameId.MUL_TOWERS, GameId.DIV_LAB)) eq.find(q.text)?.let { m ->
                assertEquals(evalExpr(m.groupValues[1]), q.answer); checked++
            }
        }
        assertTrue("tekshirilgan $checked", checked > 2000)
    }

    @Test fun equationsWithUnknownAreRight() {
        all { q ->
            Regex("^(\\d+) \\+ \\? = (\\d+)$").find(q.text)?.let { assertEquals(it.groupValues[2].toInt() - it.groupValues[1].toInt(), q.answer) }
            Regex("^(\\d+) − \\? = (\\d+)$").find(q.text)?.let { assertEquals(it.groupValues[1].toInt() - it.groupValues[2].toInt(), q.answer) }
            Regex("^\\? × (\\d+) = (\\d+)$").find(q.text)?.let { assertEquals(it.groupValues[2].toInt(), q.answer * it.groupValues[1].toInt()) }
            Regex("^(\\d+) ÷ \\? = (\\d+)$").find(q.text)?.let { assertEquals(it.groupValues[1].toInt(), q.answer * it.groupValues[2].toInt()) }
        }
    }

    @Test fun mazeDoorsAndErrorEquations() {
        all { q ->
            if (q.game == GameId.MAZE) {
                val vals = q.options.map { evalExpr(it.label) }
                Regex("Javobi (\\d+) bo'lgan").find(q.text)?.let { m ->
                    val t = m.groupValues[1].toInt()
                    assertEquals(t, vals[q.answer]); assertEquals(1, vals.count { it == t })
                } ?: run {
                    val odd = "toq" in q.text
                    assertEquals(1, vals.count { (it % 2 != 0) == odd }); assertEquals(odd, vals[q.answer] % 2 != 0)
                }
            }
            if (q.game == GameId.FIND_ERROR) {
                val truth = q.options.map { o ->
                    val cmp = Regex("^(\\d+) ([<>]) (\\d+)$").find(o.label)
                    if (cmp != null) { val a = cmp.groupValues[1].toInt(); val b = cmp.groupValues[3].toInt(); if (cmp.groupValues[2] == ">") a > b else a < b }
                    else { val (l, r) = o.label.split(" = "); evalExpr(l) == r.trim().toInt() }
                }
                assertEquals(1, truth.count { !it }); assertFalse(truth[q.answer])
            }
        }
    }

    @Test fun detectiveCluesPointToOneNumber() {
        all { q ->
            if (q.game != GameId.DETECTIVE) return@all
            assertTrue(q.clues.isNotEmpty())
            val ok = q.options.filter { o -> q.clues.all { it.holds(o.value) } }
            assertEquals(1, ok.size); assertEquals(q.answer, ok[0].value)
            // Shartlar o'zaro zid emas.
            assertTrue(q.clues.count { it.kind == ClueKind.EVEN || it.kind == ClueKind.ODD } <= 1)
        }
    }

    @Test fun clocksShowTheAnswer() {
        all { q ->
            if (q.game != GameId.TIME || q.level > 5) return@all
            val c = q.scene.first { it.shape == Shape.CLOCK }
            assertEquals(q.answer / 60f, c.a, 1e-4f); assertEquals((q.answer % 60).toFloat(), c.b, 1e-4f)
        }
    }

    @Test fun symmetryAndCubeCounts() {
        all { q ->
            if (q.game == GameId.SYMMETRY && q.level !in listOf(6, 8, 9, 10)) {
                val grids = q.scene.filter { it.shape == Shape.GRID }
                val given = grids.first { it.role == Role.NORMAL }.text.split('/')
                val chosen = q.options[q.answer].items[0].text.split('/')
                assertEquals(given.map { it.reversed() }, chosen)
            }
            if (q.game == GameId.GEO_BUILD && q.level !in listOf(6, 9)) assertEquals(q.answer, q.scene.count { it.shape == Shape.CUBE && it.role == Role.NORMAL })
            if (q.game == GameId.CONSTRUCT && q.level == 6) assertEquals(q.answer, q.scene.count { it.shape == Shape.CUBE })
        }
    }

    @Test fun bridgeAndPatternFollowTheirRule() {
        all { q ->
            if (q.game == GameId.BRIDGE) {
                val parts = q.text.substringAfter(": ").split(", ")
                val miss = parts.indexOf("?")
                val nums = parts.map { it.toIntOrNull() }
                val known = nums.withIndex().filter { it.value != null }
                val step = (known[1].value!! - known[0].value!!) / (known[1].index - known[0].index)
                val base = known[0].value!! - step * known[0].index
                assertEquals(base + step * miss, q.answer)
            }
        }
    }

    @Test fun shopTotalsAddUp() {
        all { q ->
            if (q.game == GameId.SHOP && "jami narxi" in q.text) {
                val prices = q.scene.filter { it.shape == Shape.LABEL }.mapNotNull { Regex("^(\\d+) ").find(it.text)?.groupValues?.get(1)?.toInt() }
                assertEquals(prices.sum(), q.answer)
            }
        }
    }

    // ---------- Ovoz ----------

    @Test fun numberWordsRoundTrip() {
        for (n in 0..2500) assertEquals("$n: ${MathWords.words(n)}", listOf(n), MathWords.numbers(MathWords.words(n)))
        for (n in listOf(10_000, 45_678, 999_999, 120_005)) assertEquals(listOf(n), MathWords.numbers(MathWords.words(n)))
        assertEquals(listOf(12), MathWords.numbers("menimcha o'n ikki"))
        assertEquals(listOf(125), MathWords.numbers("yuz yigirma beshta"))
        assertEquals(listOf(2, 5), MathWords.numbers("ikki besh"))
    }

    @Test fun timeAndOrdinalWords() {
        assertEquals(210, MathWords.time("uch yarim"))
        assertEquals(240, MathWords.time("soat to'rt"))
        assertEquals(195, MathWords.time("3:15"))
        assertEquals(195, MathWords.time("uch o'n besh"))
        assertEquals(225, MathWords.time("chorak kam to'rt"))
        assertEquals(180, MathWords.time("15:00"))
        assertEquals(2, MathWords.ordinal("uchinchisi", 4))
        assertEquals(0, MathWords.ordinal("birinchi eshik", 3))
        assertEquals(3, MathWords.ordinal("oxirgisi", 4))
    }

    @Test fun voiceAnswersEveryOption() {
        var tried = 0; var ok = 0
        all { q ->
            if (q.kind != Kind.CHOOSE) return@all
            val o = q.options[q.answer.let { a -> q.options.indexOfFirst { it.value == a } }]
            // Variant raqami bilan ("ikkinchi") har doim ishlaydi.
            val idx = q.options.indexOf(o)
            assertEquals(o.value, Validator.voice(q, listOf("birinchi", "ikkinchi", "uchinchi", "to'rtinchi")[idx]))
            // So'z bilan aytilgan javob.
            tried++
            if (Validator.voice(q, o.speech) == o.value) ok++
        }
        assertTrue("so'z bilan: $ok / $tried", ok >= tried * 0.85)
    }

    // ---------- Mesh ----------

    private fun signedVolume(a: FloatArray): Float {
        var v = 0.0
        var i = 0
        while (i + 29 < a.size) {
            val p = (0..2).map { k -> Triple(a[i + k * 10].toDouble(), a[i + k * 10 + 1].toDouble(), a[i + k * 10 + 2].toDouble()) }
            val (x0, y0, z0) = p[0]; val (x1, y1, z1) = p[1]; val (x2, y2, z2) = p[2]
            v += (x0 * (y1 * z2 - z1 * y2) - y0 * (x1 * z2 - z1 * x2) + z0 * (x1 * y2 - y1 * x2)) / 6.0
            i += 30
        }
        return v.toFloat()
    }

    @Test fun meshesAreValidAndOutward() {
        val samples = Shape.entries.map { s ->
            when (s) {
                Shape.TEXT -> Item(s, 0f, 0f, 0f, text = "0123456789+−×÷=?<>/:%()✓")
                Shape.RULER -> Item(s, 0f, 0f, 0f, a = 15f); Shape.BAR -> Item(s, 0f, 0f, 0f, a = 7f)
                Shape.GRID -> Item(s, 0f, 0f, 0f, text = "101/010"); Shape.COIN -> Item(s, 0f, 0f, 0f, a = 500f); Shape.NOTE -> Item(s, 0f, 0f, 0f, a = 2000f)
                else -> Item(s, 0f, 0f, 0f)
            }
        }
        for (it in samples) {
            val m = MathMesh.get(MathMesh.key(it))
            assertTrue("${it.shape} bo'sh emas", m.size >= 30 && m.size % 10 == 0)
            var i = 0
            while (i < m.size) {
                assertTrue(m[i].isFinite() && m[i + 1].isFinite() && m[i + 2].isFinite())
                val l = kotlin.math.sqrt(m[i + 3] * m[i + 3] + m[i + 4] * m[i + 4] + m[i + 5] * m[i + 5])
                assertEquals("${it.shape} normal", 1f, l, 0.02f)
                i += 10
            }
        }
        for (s in listOf(Shape.CUBE, Shape.SPHERE, Shape.CYLINDER, Shape.CONE, Shape.PYRAMID, Shape.PRISM, Shape.HEXPRISM, Shape.TILE_STAR, Shape.TILE_CIRCLE))
            assertTrue("$s tashqariga qaragan", signedVolume(MathMesh.get(s.name)) > 0f)
        assertEquals(1f, signedVolume(MathMesh.get("CUBE")), 0.01f)
    }
}

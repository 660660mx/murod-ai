package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*
import kotlin.random.Random

class CardTest {
    private val all: List<Pair<String, (Long) -> CardRules>> = listOf(
        "yurak" to { s -> HeartsRules(s, 2) }, "qarg'a" to { s -> SpadesRules(s, 2) }, "brij" to { s -> BridgeRules(s, 2) }, "belot" to { s -> BeloteRules(s, 2) }, "ming" to { s -> ThousandRules(s, 2) }, "preferans" to { s -> PreferansRules(s, 3) },
        "101" to { s -> ShedRules(0, 3, s, 3) }, "108" to { s -> ShedRules(1, 4, s, 3) }, "sakkizlik" to { s -> ShedRules(2, 2, s, 3) }, "durak2" to { s -> DurakRules(2, s, false) }, "durak4" to { s -> DurakRules(4, s, true) },
        "bura" to { s -> BuraRules(s, 3) }, "poker" to { s -> PokerRules(4, s, 6) }, "yigirma bir" to { s -> BlackjackRules(3, s, 5) }, "rammi" to { s -> RummyRules(s, 2) }, "domino" to { s -> DominoRules(3, s, 2) },
    )
    private fun cards(g: CardRules) = g.hands.sumOf { it.size } + g.stock.size + g.table.size

    @Test fun `har bir karta oyini tasodifiy yurishlarda ham oxiriga yetadi`() {
        for ((n, make) in all) for (seed in 0L..40L) {
            val g = make(seed); val r = Random(seed); var k = 0
            while (!g.over && k++ < 6000) { val l = g.legal(); assertTrue("$n: yurish yo'q, ${g.title}", l.isNotEmpty()); assertEquals("$n: takror karta", g.hands.sumOf { it.size }, g.hands.flatMap { it }.toSet().size); for (m in l) if (m[0] != 'c') g.label(m); g.play(g.quick(r)?.takeIf { r.nextInt(3) > 0 && it in l } ?: l[r.nextInt(l.size)]) }
            assertTrue("$n: tugamadi (urug' $seed) ${g.title}", g.over)
        }
    }
    @Test fun `nusxa va kompyuter fikri hamma telefonda bir xil`() {
        for ((n, make) in all) { val a = make(5); val b = make(5); val t = System.nanoTime(); var k = 0; while (!a.over && k < 60) { val m = a.think(2, Random(k.toLong())); assertEquals(n, m, b.think(2, Random(k.toLong()))); a.play(m); b.play(m); k++ }; println("$n: ${(System.nanoTime() - t) / 2_000_000 / maxOf(1, k)} ms/yurish") }
    }
    @Test fun `kuchli kompyuter tasodifiy raqibdan ustun`() {
        for ((n, make) in all) { if (n in listOf("durak4", "108", "poker", "yigirma bir")) continue; var w = 0; var t = 0; for (seed in 1L..14L) { val g = make(seed * 77); val r = Random(seed); var k = 0; while (!g.over && k++ < 3000) { val l = g.legal(); val smart = g.team(g.turn) == g.team(0); g.play(if (smart) g.think(1, r) else l[r.nextInt(l.size)]) }; val me = g.worth(0); val best = (0 until g.seats).filter { g.team(it) != g.team(0) }.maxOf { g.worth(it) }; if (me > best) w++ else if (me < best) t++ }; println("$n: $w yutuq, $t mag'lubiyat"); assertTrue("$n $w/$t", w > t) }
    }
    @Test fun `poker kompyuteri uzoq muddatda foyda ko'radi`() {
        var sum = 0; for (seed in 1L..120L) { val g = PokerRules(4, seed * 31, 6); val r = Random(seed); var k = 0; while (!g.over && k++ < 900) { val l = g.legal(); g.play(if (g.turn == 0) g.think(1, r) else l[r.nextInt(l.size)]) }; assertEquals(4000, g.score.sum()); sum += g.score[0] }
        println("poker o'rtacha ${sum / 120}"); assertTrue("$sum", sum / 120 > 1150)
    }
    @Test fun `poker qo'llari to'g'ri tartibda`() {
        fun h(s: String) = s.split(" ").map { x -> val f = x.dropLast(1); Cards.of("shdc".indexOf(x.last()), when (f) { "A" -> 14; "K" -> 13; "Q" -> 12; "J" -> 11; else -> f.toInt() }) }
        val l = listOf("Ah Kd 9s 7c 4d 3h 2s", "Ah Ad 9s 7c 4d 3h 2s", "Ah Ad 9s 9c 4d 3h 2s", "Ah Ad As 9c 4d 3h 2s", "Ah 2d 3s 4c 5d 9h Ks", "5d 6d 7s 8c 9d Kh Ks", "Ah Jh 9h 7h 4h 3d 2s", "Ah Ad As 9c 9d 3h 2s", "9h 9d 9s 9c 4d 3h 2s", "5h 6h 7h 8h 9h Kd Ks").map { PokerRules.best(h(it)) }
        assertEquals(l.sorted(), l); assertEquals(l.size, l.toSet().size)
    }
    @Test fun `rammi birikmalari`() { val c = listOf(Cards.of(0, 5), Cards.of(0, 6), Cards.of(0, 7), Cards.of(1, 7), Cards.of(2, 7), Cards.of(3, 7), Cards.of(1, 14), Cards.of(1, 2), Cards.of(1, 3), Cards.of(2, 13)); assertEquals(10, RummyRules.melds(c).first) }
}

package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*
import uz.m1.core.net.*

/** Ikki-uch "telefon" haqiqiy server qoidalari orqali birga o'ynaydi. */
class SessionTest {
    private var now = 1000L
    private val rooms = Rooms({ now }, java.util.Random(5))
    inner class Phone(val name: String) : Link {
        val q = ArrayDeque<String>(); var player: Rooms.Player? = null; var last = emptyList<Session.Place>(); var bot: Robot? = null; val notes = ArrayList<String>()
        val s = Session { f -> player?.let { rooms.handle(it, Wire.pack(*f)) } }.also { it.began = { g -> bot = Robot(g, 7 + name.length.toLong()) }; it.ended = { l -> last = l }; it.note = { n -> notes += n } }
        override fun send(text: String) { q += text }
        override fun close() {}
        fun link(token: String = "new") = apply { player = rooms.hello(this, name, 1, token) }
        fun step() { while (q.isNotEmpty()) s.take(q.removeFirst(), now); val g = s.game; if (g != null) { if (g is Turns<*>) g.auto(); bot!!.go() }; s.frame(now) }
    }
    private fun run(sec: Int, vararg p: Phone, until: () -> Boolean): Boolean { repeat(sec * 60) { now += 16; if (it % 4 == 0) rooms.tick(); p.forEach { x -> x.step() }; if (until()) return true }; return false }

    @Test fun `har bir navbatli oyin ikki telefonda bir xil yakunlanadi`() {
        for (d in Catalog.all.filter { it.net == Net.TURN }) {
            val a = Phone("Ali").link(); val b = Phone("Vali").link(); a.s.make(d, 0, open = false); run(1, a, b) { a.s.room != null }; b.s.join(a.s.room!!.code); run(1, a, b) { a.s.people.size == 2 }; a.s.start(); run(5, a, b) { a.s.game != null && b.s.game != null }
            val ga = a.s.game as Turns<*>; val gb = b.s.game as Turns<*>; val ok = run(1500, a, b) { a.last.isNotEmpty() && b.last.isNotEmpty() }
            assertTrue("${d.name}: tugamadi ${ga.goal} / ${gb.goal}", ok); assertTrue(d.name, ga.over && gb.over); assertEquals(d.name, ga.result, gb.result); a.s.leave(); b.s.leave(); a.q.clear(); b.q.clear()
        }
    }
    @Test fun `chiqib ketgan oyinchi ornini kompyuter egallaydi`() {
        val p = listOf(Phone("Ali").link(), Phone("Vali").link(), Phone("Gani").link()); p[0].s.make(Catalog.of(54)!!, 1, open = false); run(1, *p.toTypedArray()) { p[0].s.room != null }; for (k in 1..2) p[k].s.join(p[0].s.room!!.code); run(1, *p.toTypedArray()) { p[0].s.people.size == 3 }; p[0].s.start()
        run(12, *p.toTypedArray()) { false }; rooms.lost(p[2].player!!, p[2]); p[2].player = null
        assertTrue(run(1500, p[0], p[1]) { p[0].last.isNotEmpty() && p[1].last.isNotEmpty() })
    }
    @Test fun `poyga va duel jonli otadi`() {
        for (id in listOf(21, 36, 1, 24)) { val a = Phone("Ali").link(); val b = Phone("Vali").link(); a.s.make(Catalog.of(id)!!, 0); run(1, a, b) { a.s.room != null }; b.s.quick(Catalog.of(id)!!); run(1, a, b) { a.s.people.size == 2 }; assertEquals(a.s.room!!.code, b.s.room!!.code); a.s.start(); run(8, a, b) { false }
            val r = a.s.game!!.rivals.values.single(); assertEquals("Vali", r.name); assertTrue(r.data.isNotEmpty()); assertTrue("$id tugamadi", run(400, a, b) { a.last.isNotEmpty() && b.last.isNotEmpty() }); a.s.leave(); b.s.leave(); a.q.clear(); b.q.clear() }
    }
    @Test fun `saralash turniri beshinchi bosqichgacha`() {
        val p = List(6) { Phone("Oyinchi$it").link() }; val l = p.toTypedArray(); p[0].s.make(Catalog.of(77)!!, 0, cup = true); run(1, *l) { p[0].s.room != null }; for (x in p.drop(1)) x.s.join(p[0].s.room!!.code); run(1, *l) { p[0].s.people.size == 6 }; p[0].s.start()
        assertTrue(run(1200, *l) { p.all { it.last.isNotEmpty() } }); assertTrue(p.any { x -> x.notes.any { "chiqdingiz" in it } })
    }
}

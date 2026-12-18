package uz.m1.core

import org.junit.Assert.*
import org.junit.Test
import uz.m1.core.games.*

class BuilderTest {
    private fun run(g: Game, frames: Int) { val v = View3(1080f, 2100f, 1.2f, g.camera); repeat(frames) { g.update(GameInput(emptyList(), v, 1 / 60f, it * 16L)) } }
    @Test fun `gisht va lego qoyiladi, ustma-ust tushmaydi, orqaga qaytadi`() {
        val b = Builder(); assertNotNull(b.place(Builder.Stuff.BRICK, 3, 0, 3)); assertNull("band joyga qo‘yilmaydi", b.place(Builder.Stuff.BRICK, 4, 0, 3))
        assertNotNull(b.place(Builder.Stuff.LEGO, 3, 1, 3)); assertEquals(1, b.top(4, 4)); assertEquals(2, b.count)
        b.undoLast(); assertEquals(1, b.count); assertEquals(0, b.top(4, 3)); assertNull("chetdan chiqmaydi", b.place(Builder.Stuff.BRICK, 19, 0, 0))
    }
    @Test fun `qum oqib tushadi va uyum hosil qiladi`() {
        val b = Builder(); repeat(30) { b.place(Builder.Stuff.SAND, 10, 13, 10) ; run(b, 12) }
        run(b, 240); assertEquals(30, b.grains); assertTrue("qum yerda", b.top(10, 10) in 0..8)
        val spread = (6..14).sumOf { x -> (6..14).count { z -> b.top(x, z) >= 0 } }; assertTrue("uyum yoyilishi kerak: $spread", spread >= 5)
    }
    @Test fun `slaym sekin tushadi, sharcha yerga yetadi`() {
        val b = Builder(); b.place(Builder.Stuff.SLIME, 5, 10, 5); run(b, 10); assertTrue(b.top(5, 5) > 0); run(b, 400); assertEquals(0, b.top(5, 5))
        b.dropBall(); assertTrue(b.ballOn); run(b, 900); assertFalse("sharcha to‘xtashi yoki savatga tushishi kerak", b.ballOn)
    }
    @Test fun `qurilgan narsa saqlanadi va qayta ochiladi`() {
        val b = Builder(); b.options().first { it.first.startsWith("Namuna") }.second(); b.place(Builder.Stuff.SAND, 1, 0, 1); b.place(Builder.Stuff.CONE, 2, 0, 2)
        val s = b.save(); val c = Builder(); c.load(s); assertEquals(b.count, c.count); assertEquals(b.grains, c.grains); assertEquals(s, c.save())
    }
}

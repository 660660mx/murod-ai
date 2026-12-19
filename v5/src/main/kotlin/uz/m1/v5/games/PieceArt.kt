package uz.m1.v5.games

import android.graphics.Path
import android.graphics.RectF

/**
 * Shaxmat donalari — vektor shakllar (100×100 birlik). Shrift yoki rasmga bog'liq emas:
 * har telefonda bir xil, har o'lchamda tiniq.
 */
object PieceArt {
    private fun base(p: Path) { p.addRoundRect(RectF(22f, 80f, 78f, 93f), 5f, 5f, Path.Direction.CW) }
    private fun union(vararg parts: Path): Path {
        val out = Path(parts[0])
        for (i in 1 until parts.size) out.op(parts[i], Path.Op.UNION)
        return out
    }
    private fun poly(vararg xy: Float) = Path().apply {
        moveTo(xy[0], xy[1]); var i = 2
        while (i < xy.size) { lineTo(xy[i], xy[i + 1]); i += 2 }
        close()
    }
    private fun circle(x: Float, y: Float, r: Float) = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
    private fun rect(l: Float, t: Float, r: Float, b: Float) = Path().apply { addRect(l, t, r, b, Path.Direction.CW) }

    val pawn: Path = union(Path().also(::base), circle(50f, 30f, 13f), poly(37f, 46f, 63f, 46f, 69f, 81f, 31f, 81f), rect(33f, 42f, 67f, 49f))

    val rook: Path = run {
        val top = rect(27f, 16f, 73f, 38f)
        top.op(rect(37f, 15f, 45f, 26f), Path.Op.DIFFERENCE)
        top.op(rect(55f, 15f, 63f, 26f), Path.Op.DIFFERENCE)
        union(Path().also(::base), poly(33f, 38f, 67f, 38f, 70f, 81f, 30f, 81f), top)
    }

    val bishop: Path = run {
        val body = Path().apply {
            moveTo(50f, 15f)
            cubicTo(73f, 33f, 72f, 60f, 61f, 73f)
            lineTo(39f, 73f)
            cubicTo(28f, 60f, 27f, 33f, 50f, 15f)
            close()
        }
        body.op(poly(52f, 30f, 60f, 34f, 50f, 50f, 46f, 47f), Path.Op.DIFFERENCE)
        union(Path().also(::base), body, circle(50f, 12f, 6f), rect(33f, 71f, 67f, 81f))
    }

    val knight: Path = run {
        val head = poly(31f, 81f, 36f, 60f, 29f, 53f, 21f, 47f, 25f, 37f, 41f, 24f, 43f, 11f, 52f, 20f, 61f, 21f, 73f, 36f, 76f, 58f, 69f, 81f)
        head.op(circle(45f, 33f, 3.5f), Path.Op.DIFFERENCE)
        union(Path().also(::base), head)
    }

    val queen: Path = union(
        Path().also(::base),
        poly(31f, 81f, 20f, 32f, 33f, 54f, 36f, 26f, 46f, 51f, 50f, 20f, 54f, 51f, 64f, 26f, 67f, 54f, 80f, 32f, 69f, 81f),
        circle(20f, 29f, 5f), circle(36f, 23f, 5f), circle(50f, 16f, 5f), circle(64f, 23f, 5f), circle(80f, 29f, 5f),
    )

    val king: Path = union(
        Path().also(::base),
        Path().apply { moveTo(31f, 81f); lineTo(25f, 46f); quadTo(50f, 30f, 75f, 46f); lineTo(69f, 81f); close() },
        rect(46f, 8f, 54f, 38f), rect(38f, 15f, 62f, 23f),
    )

    /** Shashka damkasi belgisi (toj). */
    val crown: Path = union(
        poly(28f, 66f, 22f, 36f, 38f, 52f, 50f, 30f, 62f, 52f, 78f, 36f, 72f, 66f),
        circle(22f, 34f, 4f), circle(50f, 28f, 4f), circle(78f, 34f, 4f),
    )

    fun chess(type: Int): Path = when (type) { 1 -> pawn; 2 -> knight; 3 -> bishop; 4 -> rook; 5 -> queen; else -> king }
}

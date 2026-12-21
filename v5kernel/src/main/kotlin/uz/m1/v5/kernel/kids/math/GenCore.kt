package uz.m1.v5.kernel.kids.math

import kotlin.random.Random

/**
 * Savol generatori (Math Engine): har o'yin × 10 daraja, urug' (seed) bir xil bo'lsa savol ham aynan bir xil —
 * onlayn o'yinda hamma bir xil savolni oladi, sinovlar takrorlanadi.
 */
object MathGen {
    const val LEVELS = 10

    fun make(game: GameId, level: Int, seed: Long): Question {
        val g = G(game, level.coerceIn(1, LEVELS), seed)
        return when (game) {
            GameId.HUNT -> GenNumbers.hunt(g)
            GameId.BRIDGE -> GenNumbers.bridge(g)
            GameId.COMPARE -> GenNumbers.compare(g)
            GameId.BUILDER -> GenNumbers.builder(g)
            GameId.ADD_TOWN -> GenArith.add(g)
            GameId.SUB_FIELD -> GenArith.sub(g)
            GameId.MUL_TOWERS -> GenArith.mul(g)
            GameId.DIV_LAB -> GenArith.div(g)
            GameId.SHAPE_HUNT -> GenGeo.shapes(g)
            GameId.SOLIDS -> GenGeo.solids(g)
            GameId.SYMMETRY -> GenGeo.symmetry(g)
            GameId.GEO_BUILD -> GenGeo.build(g)
            GameId.MAZE -> GenLogic.maze(g)
            GameId.PATTERN -> GenLogic.pattern(g)
            GameId.FIND_ERROR -> GenLogic.findError(g)
            GameId.DETECTIVE -> GenLogic.detective(g)
            GameId.MEASURE -> GenLife.measure(g)
            GameId.TIME -> GenLife.time(g)
            GameId.SHOP -> GenLife.shop(g)
            GameId.CONSTRUCT -> GenLife.construct(g)
        }
    }

    /** Darajadagi variantlar soni: kichiklarga 3 ta, keyin 4 ta. */
    fun optionCount(level: Int) = if (level <= 3) 3 else 4
}

/** Bitta savol yasash uchun yordamchi: urug'li tasodif, variantlar, savol yig'ish. */
internal class G(val game: GameId, val level: Int, val seed: Long) {
    val rnd = Random(seed * 1_000_003L + game.num * 7919L + level * 104_729L)
    val id = "G${game.code}-L${"%02d".format(level)}-${java.lang.Long.toHexString(seed)}"
    val n get() = MathGen.optionCount(level)

    fun r(a: Int, b: Int): Int = if (b <= a) a else a + rnd.nextInt(b - a + 1)
    fun <T> pick(l: List<T>): T = l[rnd.nextInt(l.size)]
    fun chance(p: Double) = rnd.nextDouble() < p
    fun <T> shuffled(l: List<T>): List<T> = l.shuffled(rnd)
    fun color(except: Int = 0): Int { var c: Int; do { c = Pal.ALL[rnd.nextInt(Pal.ALL.size)] } while (c == except); return c }

    /**
     * Son variantlari: to'g'ri javob + ma'lum xatolardan kelib chiqqan variantlar (har biri o'z xato turi bilan),
     * yetmasa yaqin sonlar. Hammasi [lo]..[hi] oralig'ida, takrorlanmaydi, aralashtiriladi.
     */
    fun numOptions(
        answer: Int, wrong: List<Pair<Int, ErrorType>>, lo: Int = 0, hi: Int = 1_000_000, count: Int = n,
        label: (Int) -> String = { it.toString() }, speech: (Int) -> String = { MathWords.words(it) },
        items: (Int) -> List<Item> = { emptyList() },
    ): Pair<List<Option>, Map<Int, ErrorType>> {
        val vals = LinkedHashSet<Int>(); vals += answer
        val errs = HashMap<Int, ErrorType>()
        for ((v, e) in wrong) if (vals.size < count && v in lo..hi && vals.add(v)) errs[v] = e
        val fill = intArrayOf(1, -1, 2, -2, 10, -10, 3, -3, 5, -5, 4, -4, 20, -20, 100, -100)
        var k = 0
        while (vals.size < count && k < fill.size) { val v = answer + fill[k++]; if (v in lo..hi) vals += v }
        var guard = 0
        while (vals.size < count && guard++ < 200) vals += r(lo, minOf(hi, maxOf(lo + count * 4, answer * 2 + 6)))
        val opts = shuffled(vals.toList()).map { Option(it, label(it), items(it), speech(it)) }
        return opts to errs
    }

    fun q(
        topic: Topic, text: String, speech: String, answer: Int, options: List<Option>, scene: List<Item>,
        explanation: String, hints: List<String>, errors: Map<Int, ErrorType> = emptyMap(),
        accepted: Set<Int> = setOf(answer), kind: Kind = Kind.CHOOSE, build: Build? = null,
        padStyle: PadStyle = PadStyle.DISK, valueIsIndex: Boolean = false, clues: List<Clue> = emptyList(),
    ) = Question(id, game, level, topic, text, speech, answer, options, scene, explanation, hints, accepted, errors, kind, build, padStyle, valueIsIndex, clues)
}

internal fun w(n: Int) = MathWords.words(n)

/** Sahna yig'ishda tez-tez kerak bo'ladigan narsalar. */
internal object Kit {
    /** [n] ta sanoq narsa devor kabi: [cols] tadan qator, qatorlar yuqoriga (bolaga ko'rinadi). */
    fun wall(n: Int, cx: Float, shape: Shape, color: Int, group: Int = 0, role: Role = Role.NORMAL, s: Float = 0.09f, cols: Int = 5, z: Float = 0f, y0: Float = 0f): List<Item> {
        val sp = s * 1.22f
        val out = ArrayList<Item>(n)
        val c = minOf(cols, maxOf(1, n))
        for (i in 0 until n) {
            val col = i % c; val row = i / c
            out += Item(shape, cx + (col - (c - 1) / 2f) * sp, y0 + row * sp, z, s, color, role = role, group = group)
        }
        return out
    }

    /** Polda qator-qator (uylar, daraxtlar): [cols] tadan, qatorlar orqaga. */
    fun yard(n: Int, cx: Float, shape: Shape, color: Int, group: Int = 0, role: Role = Role.NORMAL, s: Float = 0.16f, cols: Int = 3, z0: Float = 0.1f): List<Item> {
        val sp = s * 1.45f
        val c = minOf(cols, maxOf(1, n))
        return (0 until n).map { i ->
            val col = i % c; val row = i / c
            Item(shape, cx + (col - (c - 1) / 2f) * sp, 0f, z0 - row * sp, s, color, role = role, group = group)
        }
    }

    /** Son o'nlik bloklarda: yuzlik plita, o'nlik tayoqcha, birlik kubik (tik turadi, bolaga qaragan). */
    fun blocks(v: Int, cx: Float, unit: Float = 0.032f, z: Float = 0f, role: Role = Role.NORMAL, group: Int = 0): List<Item> {
        val h = v / 100; val t = (v / 10) % 10; val u = v % 10
        val out = ArrayList<Item>()
        val flatW = unit * 10.6f; val rodW = unit * 1.5f
        val width = h * flatW + t * rodW + (if (u > 0) unit * 2.6f else 0f)
        var x = cx - width / 2f
        repeat(h) { out += Item(Shape.FLAT100, x + flatW / 2f, 0f, z, unit, Pal.ORANGE, role = role, group = group); x += flatW }
        repeat(t) { out += Item(Shape.ROD10, x + rodW / 2f, 0f, z, unit, Pal.BLUE, role = role, group = group); x += rodW }
        for (i in 0 until u) out += Item(Shape.UNIT, x + unit * (0.7f + (i % 2) * 1.2f), (i / 2) * unit * 1.2f, z, unit, Pal.GREEN, role = role, group = group)
        return out
    }

    fun text(t: String, x: Float, y: Float, z: Float = 0f, h: Float = 0.22f, color: Int = Pal.WHITE, role: Role = Role.NORMAL, spin: Boolean = false) =
        Item(Shape.TEXT, x, y, z, h, color, t, role = role, spin = spin)

    fun label(t: String, x: Float, y: Float, z: Float = 0f, h: Float = 0.12f, color: Int = Pal.WHITE, role: Role = Role.NORMAL) =
        Item(Shape.LABEL, x, y, z, h, color, t, role = role)

    fun place(v: Int): String {
        val h = v / 100; val t = (v / 10) % 10; val u = v % 10
        val parts = ArrayList<String>()
        if (v >= 100) parts += "$h ta yuzlik"
        if (v >= 10) parts += "$t ta o'nlik"
        parts += "$u ta birlik"
        return parts.joinToString(", ")
    }
}

/** Qurish rejimida joriy qiymatning ko'rinishi (ilova shu bilan bloklar yoki soatni chizadi). */
object BuildView {
    /** O'nlik bloklar: yuzlik plita, o'nlik tayoqcha, birlik kubik — sahna markazida. */
    fun blocks(v: Int, unit: Float = 0.032f): List<Item> = Kit.blocks(v.coerceIn(0, 999), 0f, unit)

    /** Tugma ustidagi belgi: +1 — kubik, +10 — tayoqcha, +100 — plita. */
    fun stepItem(step: Int, clock: Boolean): Item? {
        if (clock) return null
        val c = if (step > 0) Pal.GREEN else Pal.RED
        return when (kotlin.math.abs(step)) {
            1 -> Item(Shape.UNIT, 0f, 0.35f, 0f, 0.07f, c)
            10 -> Item(Shape.ROD10, 0f, 0.22f, 0f, 0.028f, c)
            100 -> Item(Shape.FLAT100, 0f, 0.18f, 0f, 0.022f, c)
            else -> null
        }
    }
}

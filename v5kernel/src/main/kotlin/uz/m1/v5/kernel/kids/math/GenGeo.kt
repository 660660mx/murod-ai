package uz.m1.v5.kernel.kids.math

import kotlin.math.PI

/** 3-olam: Geometriya olami (09–12). */
internal object GenGeo {
    private fun tile(s: Shape, color: Int, size: Float = 0.3f, roll: Float = 0f, y: Float = 0.3f) = Item(s, 0f, y, 0f, size, color, a = roll)

    private fun shapeOptions(g: G, answer: Shape, others: List<Shape>, solid: Boolean = false, roll: Boolean = false): List<Option> {
        val list = g.shuffled(listOf(answer) + others.filter { it != answer }.distinct().take(g.n - 1))
        return list.map { s ->
            val c = g.color()
            val it = if (solid) Item(s, 0f, 0.25f, 0f, 0.24f, c, spin = true)
                else tile(s, c, size = 0.22f + g.r(0, 10) / 100f, roll = if (roll) (g.r(0, 7) * PI / 8).toFloat() else 0f)
            Option(s.ordinal, Shapes.name(s), listOf(it))
        }
    }

    private val confuse = mapOf(
        Shape.TILE_SQUARE to listOf(Shape.TILE_RHOMBUS, Shape.TILE_RECT), Shape.TILE_RECT to listOf(Shape.TILE_SQUARE),
        Shape.TILE_RHOMBUS to listOf(Shape.TILE_SQUARE), Shape.TILE_PENTAGON to listOf(Shape.TILE_HEXAGON), Shape.TILE_HEXAGON to listOf(Shape.TILE_PENTAGON),
        Shape.TILE_CIRCLE to listOf(Shape.TILE_HEXAGON), Shape.TILE_TRIANGLE to listOf(Shape.TILE_RTRI),
    )

    private fun confusionErrors(answer: Shape, opts: List<Option>): Map<Int, ErrorType> =
        opts.filter { it.value != answer.ordinal }.associate { it.value to if (Shape.entries[it.value] in (confuse[answer] ?: emptyList())) ErrorType.SHAPE_CONFUSION else ErrorType.OTHER }

    /** 09 Shakllar ovchisi. */
    fun shapes(g: G): Question {
        val L = g.level
        val pool = when (L) {
            1 -> listOf(Shape.TILE_CIRCLE, Shape.TILE_SQUARE, Shape.TILE_TRIANGLE)
            2 -> listOf(Shape.TILE_CIRCLE, Shape.TILE_SQUARE, Shape.TILE_TRIANGLE, Shape.TILE_RECT)
            3 -> listOf(Shape.TILE_CIRCLE, Shape.TILE_SQUARE, Shape.TILE_TRIANGLE, Shape.TILE_RECT, Shape.TILE_PENTAGON, Shape.TILE_HEXAGON, Shape.TILE_STAR)
            else -> Shapes.FLAT
        }
        val scene = ArrayList<Item>()
        when (L) {
            in 1..5 -> {
                val ans = g.pick(pool)
                val others = (confuse[ans] ?: emptyList()).filter { it in pool && L >= 4 } + g.shuffled(pool)
                val opts = shapeOptions(g, ans, others, roll = L == 5)
                scene += tile(ans, Pal.YELLOW, 0.4f, y = 0.55f).copy(role = Role.REVEAL, spin = true)
                scene += Kit.label("Toping: ${Shapes.name(ans)}", 0f, 1.25f, -0.2f)
                return g.q(Topic.SHAPES2D, "${Shapes.name(ans).replaceFirstChar { it.uppercase() }}ni toping", "${Shapes.name(ans)}ni toping", ans.ordinal, opts, scene,
                    explanation = if (ans == Shape.TILE_CIRCLE) "Doiraning burchagi yo'q — u dumaloq." else "${Shapes.name(ans).replaceFirstChar { it.uppercase() }}ning ${Shapes.corners(ans)} ta burchagi bor." + if (L == 5) " Burilsa ham, kattalashsa ham shakl o'zgarmaydi." else "",
                    hints = listOf("Burchaklarini sanang.", if (ans == Shape.TILE_CIRCLE) "Burchagi yo'q shaklni qidiring." else "Kerakli shaklning ${Shapes.corners(ans)} ta burchagi bor."),
                    errors = confusionErrors(ans, opts))
            }
            6, 9 -> {
                // Xususiyat bo'yicha: faqat bittasi mos keladigan variantlar.
                val (prop, test) = if (L == 6) {
                    val k = g.pick(listOf(0, 3, 4, 5, 6))
                    (if (k == 0) "burchagi yo'q" else "$k ta burchagi bor") to { s: Shape -> Shapes.corners(s) == k }
                } else g.pick(listOf(
                    "hamma tomonlari teng va hamma burchaklari to'g'ri" to { s: Shape -> s == Shape.TILE_SQUARE },
                    "qarama-qarshi tomonlari teng, burchaklari to'g'ri, lekin kvadrat emas" to { s: Shape -> s == Shape.TILE_RECT },
                    "hamma tomonlari teng, lekin burchaklari to'g'ri emas" to { s: Shape -> s == Shape.TILE_RHOMBUS },
                ))
                val yes = pool.filter(test)
                val ans = g.pick(yes)
                val no = g.shuffled(pool.filterNot(test)).let { if (L == 9) listOf(Shape.TILE_SQUARE, Shape.TILE_RECT, Shape.TILE_RHOMBUS, Shape.TILE_TRIANGLE).filterNot(test) else it }
                val opts = shapeOptions(g, ans, no)
                scene += Kit.label("Qaysi shaklning $prop?", 0f, 1.2f, -0.2f)
                return g.q(Topic.SHAPES2D, "Qaysi shaklning $prop?", "Qaysi shaklning $prop?", ans.ordinal, opts, scene,
                    explanation = "${Shapes.name(ans).replaceFirstChar { it.uppercase() }}: $prop.",
                    hints = listOf("Har shaklning burchaklarini sanang.", "Tomonlarini solishtiring: tengmi?"),
                    errors = opts.filter { it.value != ans.ordinal }.associate { it.value to ErrorType.PROPERTY })
            }
            7 -> {
                val s = g.pick(pool.filter { it != Shape.TILE_CIRCLE })
                val k = Shapes.corners(s)
                val (opts, errs) = g.numOptions(k, listOf((k + 1) to ErrorType.PROPERTY, (k - 1) to ErrorType.PROPERTY, (k * 2) to ErrorType.PROPERTY), lo = 0, hi = 20)
                scene += tile(s, Pal.ORANGE, 0.6f, y = 0.35f)
                scene += cornersMarks(s, 0.6f, 0.35f)
                return g.q(Topic.SHAPES2D, "${Shapes.name(s).replaceFirstChar { it.uppercase() }}ning nechta burchagi bor?", "${Shapes.name(s)}ning nechta burchagi bor?", k, opts, scene,
                    "${Shapes.name(s).replaceFirstChar { it.uppercase() }}ning $k ta burchagi va $k ta tomoni bor.",
                    listOf("Bir burchakdan boshlab, aylana bo'ylab sanang.", "Har burchakka barmog'ingizni qo'yib chiqing."), errs)
            }
            8 -> {
                val target = g.pick(pool.take(4))
                val cnt = g.r(2, 6)
                val total = cnt + g.r(3, 6)
                val kinds = MutableList(cnt) { target } + MutableList(total - cnt) { g.pick(pool.filter { it != target }) }
                val placed = g.shuffled(kinds)
                placed.forEachIndexed { i, s ->
                    val col = i % 5; val row = i / 5
                    scene += Item(s, -0.9f + col * 0.45f + g.r(-5, 5) / 100f, 0.2f + row * 0.42f, -0.2f + g.r(-10, 10) / 100f, 0.26f, g.color(), a = (g.r(0, 7) * PI / 8).toFloat(),
                        role = Role.NORMAL, group = if (s == target) 1 else 0)
                }
                val (opts, errs) = g.numOptions(cnt, listOf((cnt + 1) to ErrorType.COUNT_SKIP, (cnt - 1) to ErrorType.COUNT_SKIP, total to ErrorType.MISREAD), lo = 0)
                return g.q(Topic.SHAPES2D, "Sahnada nechta ${Shapes.name(target)} bor?", "Sahnada nechta ${Shapes.name(target)} bor?", cnt, opts, scene,
                    "${Shapes.name(target).replaceFirstChar { it.uppercase() }}lar soni: $cnt. Burilgani ham, kattasi ham sanaladi.",
                    listOf("Chapdan o'ngga, qatorma-qator sanang.", "Burilgan shakllarni ham unutmang."), errs)
            }
            else -> {
                val a = g.pick(pool.filter { it != Shape.TILE_CIRCLE }); val b = g.pick(pool.filter { it != Shape.TILE_CIRCLE })
                val sides = g.chance(0.5)
                val k = Shapes.corners(a) + Shapes.corners(b)
                val word = if (sides) "tomoni" else "burchagi"
                val (opts, errs) = g.numOptions(k, listOf((k + 1) to ErrorType.PROPERTY, (k - 1) to ErrorType.PROPERTY, (Shapes.corners(a) * 2) to ErrorType.PROPERTY), lo = 0, hi = 30)
                scene += tile(a, Pal.BLUE, 0.45f, y = 0.4f).copy(x = -0.45f); scene += tile(b, Pal.ORANGE, 0.45f, y = 0.4f).copy(x = 0.45f)
                scene += Kit.text("+", 0f, 0.5f, 0f, 0.18f)
                return g.q(Topic.SHAPES2D, "${Shapes.name(a).replaceFirstChar { it.uppercase() }} va ${Shapes.name(b)}ning jami nechta $word bor?",
                    "${Shapes.name(a)} va ${Shapes.name(b)}ning jami nechta $word bor?", k, opts, scene,
                    "${Shapes.name(a).replaceFirstChar { it.uppercase() }}: ${Shapes.corners(a)}, ${Shapes.name(b)}: ${Shapes.corners(b)}. Jami ${Shapes.corners(a)} + ${Shapes.corners(b)} = $k.",
                    listOf("Har shaklni alohida sanang.", "Keyin qo'shing."), errs)
            }
        }
    }

    /** Burchaklarga kichik sharlar (javobdan keyin ko'rinadi). */
    private fun cornersMarks(s: Shape, size: Float, y: Float): List<Item> {
        val k = Shapes.corners(s)
        if (k == 0) return emptyList()
        val pts = MathMesh.outline(s)
        return pts.take(k).map { (px, py) -> Item(Shape.SPHERE, px * size, y + py * size - 0.025f, 0.03f, 0.05f, Pal.YELLOW, role = Role.REVEAL) }
    }

    /** 10 3D shakllar fabrikasi. */
    fun solids(g: G): Question {
        val L = g.level
        val pool = when (L) { 1 -> listOf(Shape.CUBE, Shape.SPHERE, Shape.CYLINDER); 2 -> Shapes.SOLID.take(3); 3 -> Shapes.SOLID.take(4); else -> Shapes.SOLID }
        val scene = ArrayList<Item>()
        when (L) {
            in 1..4 -> {
                val ans = g.pick(if (L == 1) pool.take(2) else pool)
                val opts = shapeOptions(g, ans, g.shuffled(pool), solid = true)
                scene += Item(Shape.GIFT, 0f, 0f, -0.3f, 0.3f, Pal.INDIGO)
                scene += Kit.label("Fabrikaga ${Shapes.name(ans)} kerak!", 0f, 1.1f, -0.3f)
                return g.q(Topic.SHAPES3D, "${Shapes.name(ans).replaceFirstChar { it.uppercase() }}ni toping", "${Shapes.name(ans)}ni toping", ans.ordinal, opts, scene,
                    describe(ans), listOf("Jismlarni aylantirib ko'ring: yon tomoni qanday?", describe(ans)),
                    opts.filter { it.value != ans.ordinal }.associate { it.value to ErrorType.SHAPE_CONFUSION })
            }
            5 -> {
                val props = listOf(
                    Shape.CUBE to "hamma yoqlari bir xil kvadrat", Shape.SPHERE to "hech qayerida qirra va uch yo'q",
                    Shape.CYLINDER to "ikkita doira asosi bor", Shape.CONE to "bitta doira asosi va bitta uchi bor",
                    Shape.PYRAMID to "asosi kvadrat, yon yoqlari uchburchak", Shape.PRISM to "ikkita uchburchak asosi bor",
                )
                val (ans, prop) = g.pick(props)
                val opts = shapeOptions(g, ans, g.shuffled(pool))
                val opts3 = opts.map { it.copy(items = it.items.map { i -> i.copy(shape = Shape.entries[it.value], spin = true, y = 0.25f) }) }
                return g.q(Topic.SHAPES3D, "Qaysi jismning $prop?", "Qaysi jismning $prop?", ans.ordinal, opts3, scene,
                    "${Shapes.name(ans).replaceFirstChar { it.uppercase() }}: $prop.", listOf("Har jismning asosiga qarang.", "Uchlari va qirralarini qidiring."),
                    opts3.filter { it.value != ans.ordinal }.associate { it.value to ErrorType.PROPERTY })
            }
            6, 7, 8 -> {
                val s = g.pick(listOf(Shape.CUBE, Shape.PYRAMID, Shape.PRISM))
                val (f, v, e) = Shapes.polyhedron(s)!!
                val (what, k) = when (L) { 6 -> "yog'i" to f; 7 -> "uchi" to v; else -> "qirrasi" to e }
                val wrong = listOf(f to ErrorType.PROPERTY, v to ErrorType.PROPERTY, e to ErrorType.PROPERTY, (k + 1) to ErrorType.OFF_BY_ONE, (k - 1) to ErrorType.OFF_BY_ONE).filter { it.first != k }
                val (opts, errs) = g.numOptions(k, wrong, lo = 1, hi = 30)
                val th = 0.55f
                scene += Item(s, 0f, 0.15f, -0.1f, 0.6f, Pal.TEAL, rotY = th, spin = L != 7)
                if (L == 7) scene += MathMesh.vertices(s).map { (x, y, z) ->
                    val c = kotlin.math.cos(th); val sn = kotlin.math.sin(th)
                    Item(Shape.SPHERE, (c * x + sn * z) * 0.6f, 0.15f + y * 0.6f - 0.03f, -0.1f + (-sn * x + c * z) * 0.6f, 0.06f, Pal.YELLOW, role = Role.REVEAL)
                }
                return g.q(Topic.SHAPES3D, "${Shapes.name(s).replaceFirstChar { it.uppercase() }}ning nechta $what bor?", "${Shapes.name(s)}ning nechta $what bor?", k, opts, scene,
                    "${Shapes.name(s).replaceFirstChar { it.uppercase() }}: $f ta yog', $v ta uch, $e ta qirra.",
                    listOf("Jism aylanyapti — old, orqa, yon tomonlarini ham sanang.", when (L) { 6 -> "Yog' — tekis tomon."; 7 -> "Uch — qirralar uchrashgan nuqta."; else -> "Qirra — ikki yog' uchrashgan chiziq." }), errs)
            }
            9 -> {
                val flatAns = g.chance(0.5)
                val ans = if (flatAns) g.pick(Shapes.FLAT.take(4)) else g.pick(Shapes.SOLID.take(4))
                val others = if (flatAns) g.shuffled(Shapes.SOLID).take(g.n - 1) else g.shuffled(Shapes.FLAT).take(g.n - 1)
                val list = g.shuffled(listOf(ans) + others)
                val opts = list.map { s -> Option(s.ordinal, Shapes.name(s), listOf(if (s in Shapes.FLAT) tile(s, g.color(), 0.26f) else Item(s, 0f, 0.25f, 0f, 0.24f, g.color(), spin = true))) }
                val ask = if (flatAns) "yassi (tekis) shakl" else "hajmli jism"
                return g.q(Topic.SHAPES3D, "Qaysi biri $ask?", "Qaysi biri $ask?", ans.ordinal, opts, scene,
                    "Yassi shaklning faqat bo'yi va eni bor (masalan, ${Shapes.name(Shape.TILE_SQUARE)}). Hajmli jismning qalinligi ham bor (masalan, kub).",
                    listOf("Yon tomondan qarang: qalinligi bormi?", "Kvadrat — yassi, kub — hajmli."),
                    opts.filter { it.value != ans.ordinal }.associate { it.value to ErrorType.SHAPE_CONFUSION })
            }
            else -> {
                val pairs = listOf(Triple(Shape.BALL, "to'p", Shape.SPHERE), Triple(Shape.GIFT, "sovg'a qutisi", Shape.CUBE),
                    Triple(Shape.TREE, "archa", Shape.CONE), Triple(Shape.BOTTLE, "stakan", Shape.CYLINDER), Triple(Shape.HOUSE, "uyning tomi", Shape.PYRAMID))
                val (obj, name, ans) = g.pick(pairs)
                scene += Item(obj, 0f, 0f, -0.2f, 0.45f, if (obj == Shape.BALL) Pal.RED else g.color(), spin = obj != Shape.HOUSE)
                val opts = shapeOptions(g, ans, g.shuffled(Shapes.SOLID), solid = true)
                return g.q(Topic.SHAPES3D, "${name.replaceFirstChar { it.uppercase() }} qaysi jismga o'xshaydi?", "$name qaysi jismga o'xshaydi?", ans.ordinal, opts, scene,
                    "${name.replaceFirstChar { it.uppercase() }} — ${Shapes.name(ans)}ga o'xshaydi. ${describe(ans)}",
                    listOf("Narsaning shaklini ko'z oldingizga keltiring.", describe(ans)),
                    opts.filter { it.value != ans.ordinal }.associate { it.value to ErrorType.SHAPE_CONFUSION })
            }
        }
    }

    private fun describe(s: Shape) = when (s) {
        Shape.CUBE -> "Kubning 6 ta bir xil kvadrat yog'i bor."
        Shape.SPHERE -> "Shar har tomondan dumaloq."
        Shape.CYLINDER -> "Silindrning ikkita doira asosi bor, yoni dumaloq."
        Shape.CONE -> "Konusning bitta doira asosi va bitta uchi bor."
        Shape.PYRAMID -> "Piramidaning asosi kvadrat, yon yoqlari uchburchak."
        Shape.PRISM -> "Prizmaning ikkita uchburchak asosi bor."
        else -> ""
    }

    // ---------- 11 Simmetriya ----------

    /** Nosimmetrik naqsh: kamida chorak katak bo'yalgan, hammasi emas; qatorlari ham, tartibi ham teskari o'qilganda boshqacha. */
    private fun pattern(g: G, rows: Int, cols: Int): List<String> {
        var last = emptyList<String>()
        repeat(500) {
            val p = List(rows) { String(CharArray(cols) { if (g.chance(0.45)) '1' else '0' }) }
            last = p
            val filled = p.sumOf { r -> r.count { it == '1' } }
            if (filled < maxOf(2, rows * cols / 4) || filled == rows * cols) return@repeat
            if (p.all { it == it.reversed() }) return@repeat
            if (p == p.reversed()) return@repeat
            return p
        }
        return last
    }

    private fun randRow(g: G, n: Int) = String(CharArray(n) { if (g.chance(0.5)) '1' else '0' })

    private fun toggle(p: List<String>, g: G): List<String> {
        val r = g.r(0, p.size - 1); val c = g.r(0, p[0].length - 1)
        return p.mapIndexed { i, row -> if (i != r) row else row.substring(0, c) + (if (row[c] == '1') '0' else '1') + row.substring(c + 1) }
    }

    fun symmetry(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        val cell = 0.09f
        when (L) {
            9 -> {
                val s = g.pick(listOf(Shape.TILE_SQUARE, Shape.TILE_RECT, Shape.TILE_TRIANGLE, Shape.TILE_RHOMBUS, Shape.TILE_PENTAGON, Shape.TILE_HEXAGON))
                val k = Shapes.axes(s)
                val (opts, errs) = g.numOptions(k, listOf(Shapes.corners(s) to ErrorType.PROPERTY, (k + 1) to ErrorType.OFF_BY_ONE, (k - 1) to ErrorType.OFF_BY_ONE).filter { it.first != k }, lo = 0, hi = 12)
                scene += Item(s, 0f, 0.3f, 0f, 0.7f, Pal.PURPLE)
                for (i in 0 until k) scene += Item(Shape.BRICK, 0f, 0.2f, 0.05f, 0.01f, Pal.YELLOW, sx = 1f, sy = 90f, sz = 1f, a = (MathMesh.axisAngle(s, i)), role = Role.REVEAL)
                return g.q(Topic.SYMMETRY, "${Shapes.name(s).replaceFirstChar { it.uppercase() }}ning nechta simmetriya o'qi bor?", "${Shapes.name(s)}ning nechta simmetriya o'qi bor?", k, opts, scene,
                    "${Shapes.name(s).replaceFirstChar { it.uppercase() }}ni $k xil chiziq bo'ylab buklasak, ikki yarmi ustma-ust tushadi: $k ta o'q.",
                    listOf("Shaklni xayolan buklang: ikki yarmi bir xilmi?", "Burchakdan burchakka va tomon o'rtasidan o'tgan chiziqlarni sinab ko'ring."), errs)
            }
            8 -> {
                val rows = 4; val half = 2
                val good = pattern(g, rows, half).let { p -> p.map { it + it.reversed() } }
                val cands = LinkedHashSet<List<String>>(); cands += good
                var guard = 0
                while (cands.size < g.n && guard++ < 50) {
                    val l = pattern(g, rows, half)
                    val bad = if (g.chance(0.5)) l.map { it + it } else l.map { it + randRow(g, half) }
                    if (bad.all { it == it.reversed() }) continue
                    cands += bad
                }
                val list = g.shuffled(cands.toList())
                val ans = list.indexOf(good)
                val opts = list.mapIndexed { i, p -> Option(i, "${i + 1}-rasm", listOf(Item(Shape.GRID, 0f, 0.15f, 0f, 0.07f, Pal.ALL[(i + 2) % 8], p.joinToString("/"))), "${i + 1}") }
                scene += Item(Shape.BRICK, 0f, 0f, -0.3f, 0.02f, Pal.SILVER, sx = 1f, sy = 60f, sz = 1f)
                return g.q(Topic.SYMMETRY, "Qaysi rasm simmetrik (o'rtadan buklasa ustma-ust tushadi)?", "Qaysi rasm simmetrik?", ans, opts, scene,
                    "Simmetrik rasmda o'ng yarmi chap yarmining oynadagi aksi: har qator teskari o'qilganda bir xil.",
                    listOf("Har rasmni o'rtadan xayolan buklang.", "Chetki ustunlar bir xil bo'lishi kerak."),
                    opts.filter { it.value != ans }.associate { it.value to ErrorType.MIRROR }, valueIsIndex = true)
            }
            else -> {
                val (rows, half) = when (L) { 1 -> 2 to 2; 2 -> 3 to 2; 3 -> 3 to 3; 4 -> 4 to 3; 6 -> 3 to 4; 7 -> 5 to 4; 10 -> 4 to 4; else -> 4 to 4 }
                val horizontal = L == 6
                val given = if (horizontal) pattern(g, rows, half) else pattern(g, rows, half)
                val correct = if (horizontal) given.reversed() else given.map { it.reversed() }
                if (L == 10) {
                    val filled = given.sumOf { r -> r.count { it == '1' } }
                    val k = filled * 2
                    val (opts, errs) = g.numOptions(k, listOf(filled to ErrorType.MIRROR, (k + 1) to ErrorType.COUNT_SKIP, (k - 2) to ErrorType.COUNT_SKIP), lo = 0)
                    scene += Item(Shape.GRID, -half * cell / 2f - 0.03f, 0.2f, 0f, cell, Pal.BLUE, given.joinToString("/"))
                    scene += Item(Shape.BRICK, 0f, 0.2f, 0f, 0.02f, Pal.SILVER, sx = 0.5f, sy = rows * cell / 0.02f, sz = 2f)
                    scene += Item(Shape.GRID, half * cell / 2f + 0.03f, 0.2f, 0f, cell, Pal.BLUE, correct.joinToString("/"), role = Role.REVEAL)
                    return g.q(Topic.SYMMETRY, "Oynadagi aksi bilan birga jami nechta katak bo'yalgan bo'ladi?", "Aksi bilan birga jami nechta katak bo'yalgan bo'ladi?", k, opts, scene,
                        "Chap yarmida $filled ta, aksida ham $filled ta: $filled × 2 = $k.", listOf("Chap yarmidagi bo'yalgan kataklarni sanang.", "Aksida ham xuddi shuncha bo'ladi."), errs)
                }
                val copy = given
                val flip = if (horizontal) given.map { it.reversed() } else correct.reversed()
                val cands = LinkedHashMap<List<String>, ErrorType?>()
                cands[correct] = null
                if (copy != correct) cands[copy] = ErrorType.MIRROR
                if (flip !in cands) cands[flip] = ErrorType.OTHER
                var guard = 0
                while (cands.size < g.n && guard++ < 40) { val t = toggle(correct, g); if (t !in cands) cands[t] = ErrorType.OTHER }
                val list = g.shuffled(cands.keys.toList().take(g.n))
                val ans = list.indexOf(correct)
                val opts = list.mapIndexed { i, p -> Option(i, "${i + 1}-variant", listOf(Item(Shape.GRID, 0f, 0.15f, 0f, 0.075f, Pal.BLUE, p.joinToString("/"))), "${i + 1}") }
                val errs = list.mapIndexedNotNull { i, p -> cands[p]?.let { i to it } }.toMap()
                if (horizontal) {
                    scene += Item(Shape.GRID, 0f, 0.2f + rows * cell + 0.06f, 0f, cell, Pal.BLUE, given.joinToString("/"))
                    scene += Item(Shape.BRICK, 0f, 0.2f + rows * cell + 0.02f, 0f, 0.02f, Pal.SILVER, sx = half * cell / 0.02f, sy = 0.5f, sz = 2f)
                    scene += Item(Shape.GRID, 0f, 0.2f, 0f, cell, Pal.BLUE, correct.joinToString("/"), role = Role.REVEAL)
                } else {
                    scene += Item(Shape.GRID, -half * cell / 2f - 0.03f, 0.2f, 0f, cell, Pal.BLUE, given.joinToString("/"))
                    scene += Item(Shape.BRICK, 0f, 0.2f, 0f, 0.02f, Pal.SILVER, sx = 0.5f, sy = rows * cell / 0.02f, sz = 2f)
                    scene += Item(Shape.GRID, half * cell / 2f + 0.03f, 0.2f, 0f, cell, Pal.BLUE, correct.joinToString("/"), role = Role.REVEAL)
                }
                return g.q(Topic.SYMMETRY, "Oynaning narigi yarmi qaysi?", "Oynaning narigi yarmi qanday bo'lishi kerak?", ans, opts, scene,
                    if (horizontal) "Oyna gorizontal: pastki yarmi — yuqorining teskari tartibdagi qatorlari." else "Oyna o'rtada: o'ng yarmi chapning aksi — har qator teskari o'qiladi, oynaga yaqin katak oynaga yaqin qoladi.",
                    listOf("Oynaga eng yaqin ustundan boshlang.", "Oynaga tegib turgan kataklar aksida ham oynaga tegib turadi."), errs, valueIsIndex = true)
            }
        }
    }

    // ---------- 12 Geometrik quruvchi ----------

    private fun stack(h: Array<IntArray>, u: Float = 0.12f): List<Item> {
        val nx = h.size; val nz = h[0].size
        val out = ArrayList<Item>()
        val layer = intArrayOf(Pal.ORANGE, Pal.BLUE, Pal.GREEN, Pal.PURPLE, Pal.YELLOW)
        for (ix in 0 until nx) for (iz in 0 until nz) for (iy in 0 until h[ix][iz])
            out += Item(Shape.CUBE, (ix - (nx - 1) / 2f) * u, iy * u, -(iz - (nz - 1) / 2f) * u - 0.1f, u * 0.94f, layer[iy % layer.size])
        return out
    }

    private fun layersText(h: Array<IntArray>): String {
        val mx = h.maxOf { it.max() }
        val per = (0 until mx).map { k -> h.sumOf { col -> col.count { it > k } } }
        return per.mapIndexed { i, c -> "${i + 1}-qavat: $c" }.joinToString(", ") + ". Jami ${per.sum()}."
    }

    fun build(g: G): Question {
        val L = g.level
        if (L == 6) {
            data class Combo(val text: String, val pieces: List<Item>, val ans: Shape, val wrong: List<Shape>, val expl: String)
            val u = 0.22f
            val combos = listOf(
                Combo("Ikkita kvadratni yonma-yon qo'ysak qaysi shakl hosil bo'ladi?", listOf(Item(Shape.TILE_SQUARE, -u * 0.55f, 0.4f, 0f, u, Pal.BLUE), Item(Shape.TILE_SQUARE, u * 0.55f, 0.4f, 0f, u, Pal.ORANGE)),
                    Shape.TILE_RECT, listOf(Shape.TILE_SQUARE, Shape.TILE_TRIANGLE, Shape.TILE_HEXAGON), "Ikki kvadrat yonma-yon — uzunroq to'g'ri to'rtburchak."),
                Combo("To'rtta kichik kvadrat 2×2 qilib qo'yilsa qaysi shakl bo'ladi?", listOf(-1, 1).flatMap { sx -> listOf(-1, 1).map { sy -> Item(Shape.TILE_SQUARE, sx * u * 0.52f, 0.4f + sy * u * 0.52f, 0f, u, if (sx == sy) Pal.GREEN else Pal.TEAL) } },
                    Shape.TILE_SQUARE, listOf(Shape.TILE_RECT, Shape.TILE_TRIANGLE, Shape.TILE_PENTAGON), "2×2 — eni va bo'yi teng, demak katta kvadrat."),
                Combo("Ikkita to'g'ri burchakli uchburchakni uzun tomoni bilan birlashtirsak?", listOf(Item(Shape.TILE_RTRI, -u * 0.6f, 0.4f, 0f, u, Pal.PINK), Item(Shape.TILE_RTRI, u * 0.6f, 0.4f, 0f, u, Pal.PURPLE, a = PI.toFloat())),
                    Shape.TILE_SQUARE, listOf(Shape.TILE_CIRCLE, Shape.TILE_PENTAGON, Shape.TILE_HEXAGON), "Ikki teng to'g'ri burchakli uchburchak — kvadrat."),
                Combo("Oltita teng uchburchakni bir nuqta atrofida qo'ysak?", (0 until 6).map { i -> Item(Shape.TILE_TRIANGLE, (kotlin.math.cos(i * PI / 3) * u * 0.8).toFloat(), 0.4f + (kotlin.math.sin(i * PI / 3) * u * 0.8).toFloat(), 0f, u * 0.6f, Pal.ALL[i], a = (i * PI / 3).toFloat()) },
                    Shape.TILE_HEXAGON, listOf(Shape.TILE_SQUARE, Shape.TILE_STAR, Shape.TILE_CIRCLE), "Olti uchburchak — oltiburchak (asalari uyasi kabi)."),
            )
            val c = g.pick(combos)
            val opts = shapeOptions(g, c.ans, c.wrong)
            val scene = c.pieces + Item(c.ans, 0f, 0.95f, 0f, 0.35f, Pal.YELLOW, role = Role.REVEAL)
            return g.q(Topic.SPATIAL, c.text, c.text, c.ans.ordinal, opts, scene, c.expl,
                listOf("Bo'laklarni xayolan bir-biriga yaqinlashtiring.", "Hosil bo'lgan shaklning burchaklarini sanang."),
                opts.filter { it.value != c.ans.ordinal }.associate { it.value to ErrorType.SHAPE_CONFUSION })
        }
        val h: Array<IntArray> = when (L) {
            1 -> Array(g.r(2, 5)) { intArrayOf(1) }
            2 -> Array(g.r(2, 4)) { IntArray(2) { 1 } }
            3 -> { val n = g.r(3, 4); Array(n) { intArrayOf(it + 1) } }
            4 -> arrayOf(intArrayOf(1, 1), intArrayOf(1, 2), intArrayOf(1, 1)).let { if (g.chance(0.5)) arrayOf(intArrayOf(2, 1), intArrayOf(3, 1), intArrayOf(2, 1)) else it }
            5 -> Array(2) { IntArray(3) { g.r(1, 2) } }
            7 -> Array(3) { IntArray(3) { g.r(1, 3) } }
            8 -> { val a = g.r(2, 3); val b = g.r(2, 3); val c = g.r(2, 3); Array(a) { IntArray(b) { c } } }
            9 -> { var left = g.r(3, 7); Array(2) { IntArray(2) { val t = minOf(2, left); left -= t; t } } }
            else -> Array(3) { IntArray(4) { g.r(0, 3) } }.also { if (it.sumOf { c -> c.sum() } == 0) it[0][0] = 1 }
        }
        val count = h.sumOf { it.sum() }
        val scene = ArrayList(stack(h))
        if (L == 9) {
            val ans = 8 - count
            val (opts, errs) = g.numOptions(ans, listOf(count to ErrorType.MISREAD, (ans + 1) to ErrorType.COUNT_SKIP, (ans - 1) to ErrorType.COUNT_SKIP, 8 to ErrorType.MISREAD), lo = 0, hi = 8)
            for (ix in 0 until 2) for (iz in 0 until 2) for (iy in h[ix][iz] until 2)
                scene += Item(Shape.CUBE, (ix - 0.5f) * 0.12f, iy * 0.12f, -(iz - 0.5f) * 0.12f - 0.1f, 0.12f * 0.94f, Pal.YELLOW, role = Role.REVEAL)
            return g.q(Topic.SPATIAL, "2×2×2 kub bo'lishi uchun yana nechta kubik kerak?", "Katta kub bo'lishi uchun yana nechta kubik kerak?", ans, opts, scene,
                "2×2×2 kubda 2 × 2 × 2 = 8 ta kubik. Hozir $count ta, demak 8 − $count = $ans ta kerak.",
                listOf("Katta kubda nechta kubik bo'ladi? Har qavatda 2 × 2.", "Bor kubiklarni sanab, 8 dan ayiring."), errs)
        }
        val (opts, errs) = g.numOptions(count, listOf((count - 1) to ErrorType.COUNT_SKIP, (count + 1) to ErrorType.COUNT_SKIP,
            h.size * h[0].size to ErrorType.COUNT_SKIP, h.sumOf { col -> col.count { it > 0 } } to ErrorType.COUNT_SKIP), lo = 1)
        val expl = if (L == 8) "Quti: ${h.size} × ${h[0].size} × ${h[0][0]} = $count ta kubik." else layersText(h)
        return g.q(Topic.SPATIAL, "Bu qurilmada nechta kubik bor?", "Bu qurilmada nechta kubik bor?", count, opts, scene, expl,
            listOf("Qavatma-qavat sanang: avval pastki qavat.", "Ustidagi kubik ostida ham kubik bor — ko'rinmasa ham.", if (L == 8) "Bir qavatdagini topib, qavatlar soniga ko'paytiring." else "Har ustundagi kubiklarni qo'shing."),
            errs)
    }
}


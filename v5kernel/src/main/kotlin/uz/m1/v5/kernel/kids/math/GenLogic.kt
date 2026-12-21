package uz.m1.v5.kernel.kids.math

import kotlin.math.abs

/** Ifoda: yozuv, qiymati, o'qilishi va chapdan o'ngga (amallar tartibisiz) hisoblangandagi qiymat. */
internal data class Expr(val label: String, val value: Int, val speech: String, val ltr: Int = value)

internal object Ex {
    fun add(a: Int, b: Int) = Expr("$a + $b", a + b, "${w(a)} qo'shuv ${w(b)}")
    fun sub(a: Int, b: Int) = Expr("$a − $b", a - b, "${w(a)} ayiruv ${w(b)}")
    fun mul(a: Int, b: Int) = Expr("$a × $b", a * b, "${w(a)} karra ${w(b)}")
    fun div(q: Int, b: Int) = Expr("${q * b} ÷ $b", q, "${w(q * b)} bo'lish ${w(b)}")

    /** Darajaga mos tasodifiy ifoda (natija ≥ 0, bo'lish qoldiqsiz). */
    fun random(g: G, level: Int): Expr = when (level) {
        1 -> { val a = g.r(0, 8); add(a, g.r(1, 10 - a)) }
        2 -> { val a = g.r(2, 10); sub(a, g.r(1, a)) }
        3 -> if (g.chance(0.5)) { val a = g.r(3, 15); add(a, g.r(2, 20 - a)) } else { val a = g.r(8, 20); sub(a, g.r(2, a - 1)) }
        4 -> mul(g.r(1, 10), g.pick(listOf(2, 5, 10)))
        5 -> mul(g.r(2, 9), g.r(2, 9))
        6 -> div(g.r(2, 9), g.r(2, 9))
        7 -> if (g.chance(0.5)) { val a = g.r(12, 70); add(a, g.r(11, 99 - a)) } else { val a = g.r(40, 99); sub(a, g.r(11, a - 5)) }
        8 -> when (g.r(0, 3)) { 0 -> random(g, 7); 1 -> random(g, 5); 2 -> random(g, 6); else -> random(g, 3) }
        9 -> { val a = g.r(1, 9); val b = g.r(2, 6); val c = g.r(2, 6)
            if (g.chance(0.5)) Expr("$a + $b × $c", a + b * c, "${w(a)} qo'shuv ${w(b)} karra ${w(c)}", (a + b) * c)
            else { val p = b * c; val d = g.r(1, p - 1); Expr("$b × $c − $d", p - d, "${w(b)} karra ${w(c)} ayiruv ${w(d)}", p - d) } }
        else -> { val a = g.r(1, 8); val b = g.r(1, 8); val c = g.r(2, 5)
            Expr("($a + $b) × $c", (a + b) * c, "${w(a)} qo'shuv ${w(b)}, qavsni ${w(c)} ga ko'paytiring", a + b * c) }
    }

    /** [avoid] qiymatlardan farqli, imkon qadar [near] ga yaqin ifoda. */
    fun near(g: G, level: Int, near: Int, avoid: Set<Int>): Expr {
        var best: Expr? = null
        repeat(80) {
            val e = random(g, level)
            if (e.value in avoid) return@repeat
            if (best == null || abs(e.value - near) < abs(best!!.value - near)) best = e
            if (abs(e.value - near) <= 3 && g.chance(0.5)) return e
        }
        return best ?: random(g, level).let { e -> if (e.value in avoid) Expr("${e.label} + 1", e.value + 1, e.speech + " qo'shuv bir", e.ltr + 1) else e }
    }
}

/** 4-olam: Mantiq labirinti (13–16). */
internal object GenLogic {

    /** 13 Mantiqiy labirint: to'g'ri javobli eshikdan o'tish. */
    fun maze(g: G): Question {
        val L = g.level
        val parity = L >= 3 && g.chance(0.3)
        val doors = ArrayList<Expr>()
        val text: String; val speech: String
        if (parity) {
            val wantOdd = g.chance(0.5)
            var good: Expr; do { good = Ex.random(g, L) } while ((good.value % 2 != 0) != wantOdd)
            doors += good
            var guard = 0
            while (doors.size < g.n && guard++ < 200) {
                val e = Ex.random(g, L)
                if ((e.value % 2 != 0) != wantOdd && doors.none { it.value == e.value }) doors += e
            }
            val word = if (wantOdd) "toq" else "juft"
            text = "Javobi $word son bo'lgan eshikdan o'ting"; speech = "Javobi $word son bo'lgan eshikdan o'ting"
        } else {
            val good = Ex.random(g, L)
            doors += good
            while (doors.size < g.n) doors += Ex.near(g, L, good.value, doors.map { it.value }.toSet())
            text = "Javobi ${good.value} bo'lgan eshikdan o'ting"; speech = "Javobi ${w(good.value)} bo'lgan eshikdan o'ting"
        }
        val good = doors[0]
        val list = g.shuffled(doors)
        val ans = list.indexOf(good)
        val opts = list.mapIndexed { i, e -> Option(i, e.label, speech = e.speech) }
        val errs = list.mapIndexedNotNull { i, e ->
            if (i == ans) null else i to when {
                L >= 9 && e.ltr == good.value -> ErrorType.ORDER
                !parity && abs(e.value - good.value) == 1 -> ErrorType.OFF_BY_ONE
                else -> ErrorType.OTHER
            }
        }.toMap()
        val scene = ArrayList<Item>()
        // Labirint devorlari va chiqish bayrog'i.
        for (k in -2..2) scene += Item(Shape.BRICK, k * 0.55f, 0f, -0.45f, 0.1f, Pal.GREEN, sx = 4.6f, sy = 9f, sz = 1f)
        scene += Item(Shape.BRICK, -1.35f, 0f, 0f, 0.1f, Pal.GREEN, sx = 1f, sy = 9f, sz = 9f)
        scene += Item(Shape.BRICK, 1.35f, 0f, 0f, 0.1f, Pal.GREEN, sx = 1f, sy = 9f, sz = 9f)
        scene += Item(Shape.FLAG, 0f, 0.9f, -0.5f, 0.3f, Pal.RED)
        scene += Kit.label(text, 0f, 1.25f, -0.4f, 0.1f, Pal.YELLOW)
        val others = list.filterIndexed { i, _ -> i != ans }.joinToString(", ") { "${it.label} = ${it.value}" }
        return g.q(Topic.LOGIC, text, speech, ans, opts, scene,
            "${good.label} = ${good.value}${if (parity) " — ${if (good.value % 2 != 0) "toq" else "juft"} son" else ""}. Boshqalari: $others." +
                if (L >= 9) " Avval ${if (L == 10) "qavs ichini" else "ko'paytirishni"} bajaramiz." else "",
            listOf("Har eshikdagi misolni hisoblang.", if (parity) "Juft sonlar 2 ga qoldiqsiz bo'linadi: 0, 2, 4, 6, 8 bilan tugaydi." else "Javobi ${good.value} chiqqanini toping.",
                if (L >= 9) "Amallar tartibi: ${if (L == 10) "qavs" else "ko'paytirish"} birinchi." else "Shoshilmang, har birini tekshiring."),
            errs, padStyle = PadStyle.GATE, valueIsIndex = true)
    }

    /** 14 Ketma-ketlikni davom ettir: ranglar, shakllar, sonlar. */
    fun pattern(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        if (L <= 3) {
            val unit: List<Int>
            val kinds: List<Int>
            if (L == 3) {
                kinds = g.shuffled(listOf(Shape.CUBE, Shape.SPHERE, Shape.CONE, Shape.CYLINDER, Shape.PYRAMID)).take(3).map { it.ordinal }
                unit = kinds
            } else {
                kinds = g.shuffled(Pal.ALL.indices.toList()).take(if (L == 1) 2 else 2)
                unit = if (L == 1) kinds else g.pick(listOf(listOf(kinds[0], kinds[1], kinds[1]), listOf(kinds[0], kinds[0], kinds[1])))
            }
            val len = unit.size * 2 + g.r(0, unit.size - 1)
            val seq = List(len + 1) { unit[it % unit.size] }
            val ans = seq[len]
            val pool = (if (L == 3) listOf(Shape.CUBE, Shape.SPHERE, Shape.CONE, Shape.CYLINDER, Shape.PYRAMID).map { it.ordinal } else Pal.ALL.indices.toList())
            val optVals = (listOf(ans) + kinds.filter { it != ans } + g.shuffled(pool).filter { it != ans && it !in kinds }).distinct().take(g.n)
            fun look(v: Int, x: Float, y: Float, s: Float, role: Role = Role.NORMAL) =
                if (L == 3) Item(Shape.entries[v], x, y, 0f, s, Pal.ALL[(v * 3) % 8], role = role) else Item(Shape.SPHERE, x, y, 0f, s, Pal.ALL[v], role = role)
            val name = { v: Int -> if (L == 3) Shapes.name(Shape.entries[v]) else Pal.NAMES[v] }
            val opts = g.shuffled(optVals).map { v -> Option(v, name(v), listOf(look(v, 0f, 0.3f, 0.22f))) }
            val sp = minOf(0.32f, 2.2f / (len + 1))
            for (i in 0..len) {
                val x = (i - len / 2f) * sp
                if (i < len) scene += look(seq[i], x, 0.35f, sp * 0.7f)
                else { scene += Kit.text("?", x, 0.35f, 0f, 0.22f, Pal.YELLOW, role = Role.SLOT); scene += look(ans, x, 0.35f, sp * 0.7f, Role.REVEAL) }
            }
            scene += Item(Shape.BRICK, 0f, 0.25f, 0f, 0.1f, Pal.WOOD, sx = (len + 1) * sp / 0.1f + 2f, sy = 1f, sz = 3f)
            val unitText = unit.joinToString(", ") { name(it) }
            return g.q(if (L == 3) Topic.SHAPES3D else Topic.SEQUENCE, "Keyingisi qaysi?", "Keyingisi qaysi bo'ladi?", ans, opts, scene,
                "Takrorlanadigan bo'lak: $unitText. Keyingisi — ${name(ans)}.",
                listOf("Qaysi bo'lak takrorlanyapti?", "Boshidan sanang: $unitText, keyin yana..."),
                opts.filter { it.value != ans }.associate { it.value to ErrorType.WRONG_STEP }, valueIsIndex = true)
        }
        val seq: List<Int>; val rule: String; var lastDiffErr: Int? = null
        when (L) {
            4 -> { val d = g.r(1, 2); val s = g.r(0, 10); seq = List(6) { s + it * d }; rule = "har safar +$d" }
            5 -> { val d = g.pick(listOf(3, 5, 10)); val s = g.r(0, 4) * d; seq = List(6) { s + it * d }; rule = "har safar +$d" }
            6 -> { val d = g.pick(listOf(2, 5, 10)); val s = d * g.r(6, 12); seq = List(6) { s - it * d }; rule = "har safar −$d" }
            7 -> { val s = g.r(1, 5); seq = List(6) { k -> s + k * (k + 1) / 2 }; rule = "qadam har safar 1 ga oshadi (+1, +2, +3…)"; lastDiffErr = seq[5] + (seq[4] - seq[3]) }
            8 -> { val s = g.r(1, 3); seq = List(6) { s shl it }; rule = "har safar 2 marta ko'payadi"; lastDiffErr = seq[4] + (seq[4] - seq[3]) }
            9 -> { val a = g.r(1, 3); val k = g.pick(listOf(10, 5)); seq = List(7) { i -> if (i % 2 == 0) a + i / 2 else (a + i / 2) * k }; rule = "ikki qator aralash: n va n × $k" }
            else -> if (g.chance(0.5)) { val s = g.r(1, 3); seq = List(6) { (s + it) * (s + it) }; rule = "kvadrat sonlar: 1×1, 2×2, 3×3…" }
                    else { val f = arrayListOf(1, 1); while (f.size < 8) f += f[f.size - 1] + f[f.size - 2]; val st = g.r(0, 1); seq = f.subList(st, st + 7).toList(); rule = "har son oldingi ikkitasining yig'indisi" }
        }
        val shown = seq.dropLast(1)
        val ans = seq.last()
        val d = shown.last() - shown[shown.size - 2]
        val wrong = arrayListOf((ans + 1) to ErrorType.OFF_BY_ONE, (ans - 1) to ErrorType.OFF_BY_ONE, (shown.last() + d) to ErrorType.WRONG_STEP)
        lastDiffErr?.let { wrong.add(0, it to ErrorType.WRONG_STEP) }
        if (L == 9) wrong.add(0, (shown.last() + 1) to ErrorType.WRONG_STEP)
        val (opts, errs) = g.numOptions(ans, wrong, lo = 0)
        val sp = minOf(0.36f, 2.3f / seq.size)
        seq.forEachIndexed { i, v ->
            val x = (i - (seq.size - 1) / 2f) * sp
            if (i < shown.size) scene += Kit.text("$v", x, 0.35f, 0f, minOf(0.16f, sp * 0.45f), Pal.ALL[i % 8])
            else { scene += Kit.text("?", x, 0.35f, 0f, 0.18f, Pal.YELLOW, role = Role.SLOT); scene += Kit.text("$v", x, 0.62f, 0f, 0.16f, Pal.GREEN, role = Role.REVEAL) }
        }
        return g.q(Topic.SEQUENCE, "${shown.joinToString(", ")}, ?", "Keyingi son qaysi?", ans, opts, scene,
            "Qoida: $rule. Shuning uchun keyingisi $ans.",
            listOf("Qo'shni sonlar orasidagi farqni toping.", "Farqlar ham o'zgaryaptimi? Ularni ham yozing.", "Qoida: $rule."), errs)
    }

    /** 15 Xatoni top: tengliklardan bittasi noto'g'ri. */
    fun findError(g: G): Question {
        val L = g.level
        val n = g.n
        val rows = ArrayList<Triple<String, String, Boolean>>() // yozuv, o'qilishi, to'g'rimi
        var wrongNote = ""
        if (L == 8) {
            val usedPairs = HashSet<Pair<Int, Int>>()
            repeat(n) { i ->
                var a: Int; var b: Int
                do { a = g.r(0, 99); b = g.r(0, 99) } while (a == b || !usedPairs.add(a to b))
                val truth = i != 0
                val gt = (a > b) == truth
                val sym = if (gt) ">" else "<"
                rows += Triple("$a $sym $b", "${w(a)} ${if (gt) "katta" else "kichik"} ${w(b)} dan", truth)
                if (!truth) wrongNote = "$a ${if (a > b) ">" else "<"} $b bo'lishi kerak."
            }
        } else {
            val lvl = when (L) { 9 -> 8; else -> L }
            val used = HashSet<String>()
            repeat(n) { i ->
                var e: Expr; do { e = Ex.random(g, lvl) } while (!used.add(e.label))
                if (i == 0) {
                    val claimed = when {
                        L == 10 -> if (e.ltr != e.value) e.ltr else e.value + 2
                        else -> { var c: Int; do { c = e.value + g.pick(listOf(1, -1, 2, -2, 10)) } while (c < 0 || c == e.value); c }
                    }
                    rows += Triple("${e.label} = $claimed", "${e.speech} teng ${w(claimed)}", false)
                    wrongNote = "${e.label} = ${e.value}, $claimed emas." + if (L == 10 && claimed == e.ltr) " Avval qavs ichi bajariladi." else ""
                } else rows += Triple("${e.label} = ${e.value}", "${e.speech} teng ${w(e.value)}", true)
            }
        }
        val list = g.shuffled(rows)
        val ans = list.indexOfFirst { !it.third }
        val opts = list.mapIndexed { i, r -> Option(i, r.first, speech = r.second) }
        val scene = ArrayList<Item>()
        scene += Item(Shape.BRICK, 0f, 0.15f, -0.25f, 0.1f, Pal.DARK, sx = 22f, sy = 12f, sz = 0.6f)
        list.forEachIndexed { i, r -> scene += Kit.label("${i + 1})  ${r.first}", 0f, 1.12f - i * 0.22f, -0.18f, 0.12f, Pal.WHITE) }
        scene += Item(Shape.TEXT, 0.95f, 1.12f - ans * 0.22f, -0.18f, 0.12f, Pal.RED, "×", role = Role.REVEAL)
        return g.q(Topic.LOGIC, "Qaysi tenglik xato?", "Qaysi tenglik xato?", ans, opts, scene,
            "${list[ans].first} — xato. $wrongNote",
            listOf("Har birini o'zingiz hisoblab tekshiring.", "Javobni teskari amal bilan tekshiring: qo'shishni ayirish bilan."),
            opts.filter { it.value != ans }.associate { it.value to ErrorType.MISREAD }, valueIsIndex = true)
    }

    /** 16 Matematik detektiv: iz-dalillar faqat bitta songa mos keladi. */
    fun detective(g: G): Question {
        val L = g.level
        val (lo, hi) = when (L) { 1 -> 1 to 10; 2, 3 -> 1 to 20; 4 -> 10 to 50; 5, 6, 7 -> 10 to 99; 8 -> 100 to 300; else -> 100 to 999 }
        val nClues = when (L) { 1, 2 -> 2; in 3..5 -> 3; else -> g.r(3, 4) }
        repeat(400) {
            val x = g.r(lo, hi)
            val pool = ArrayList<Clue>()
            pool += Clue(if (x % 2 == 0) ClueKind.EVEN else ClueKind.ODD)
            val span = maxOf(2, (hi - lo) / 3)
            if (x - lo >= 1) pool += Clue(ClueKind.GREATER, x - g.r(1, minOf(span, x - lo)))
            if (hi - x >= 1) pool += Clue(ClueKind.LESS, x + g.r(1, minOf(span, hi - x + 1)))
            if (L >= 4) for (d in listOf(3, 5, 10, 4)) if (x % d == 0) pool += Clue(ClueKind.DIVISIBLE, d)
            if (L >= 6 && x >= 10) { pool += Clue(ClueKind.DIGIT_SUM, x.toString().sumOf { it - '0' }); pool += Clue(ClueKind.TENS, (x / 10) % 10) }
            if (L >= 7 && x >= 10) pool += Clue(ClueKind.ONES, x % 10)
            if (pool.size < nClues) return@repeat
            val clues = g.shuffled(pool).take(nClues).sortedBy { it.kind.ordinal }
            // Har yolg'on variant kamida bitta shartni buzadi; iloji bo'lsa har biri boshqa shartni.
            val opts = LinkedHashSet<Int>(); opts += x
            val errs = HashMap<Int, ErrorType>()
            var guard = 0; var ci = 0
            while (opts.size < g.n && guard++ < 300) {
                val y = g.r(lo, hi)
                if (y in opts) continue
                val fails = clues.filter { !it.holds(y) }
                if (fails.isEmpty()) continue
                val target = clues[ci % clues.size]
                if (guard < 150 && (fails.size != 1 || fails[0] != target)) continue
                opts += y; errs[y] = ErrorType.CLUE; ci++
            }
            if (opts.size < g.n) return@repeat
            if (opts.count { y -> clues.all { it.holds(y) } } != 1) return@repeat
            val list = g.shuffled(opts.toList())
            val scene = ArrayList<Item>()
            scene += Item(Shape.BRICK, 0f, 0.1f, -0.3f, 0.1f, Pal.BROWN, sx = 20f, sy = 12f, sz = 0.5f)
            clues.forEachIndexed { i, c -> scene += Kit.label("🔎 ${c.text}", 0f, 1.08f - i * 0.22f, -0.24f, 0.1f, Pal.YELLOW) }
            val reasons = list.filter { it != x }.joinToString(" ") { y -> "$y: «${clues.first { !it.holds(y) }.text}» to'g'ri emas." }
            return g.q(Topic.LOGIC, "Men qaysi sonman? " + clues.joinToString(". ") { it.text } + ".", "Men qaysi sonman? " + clues.joinToString(". ") { it.text.replace(Regex("\\d+")) { m -> w(m.value.toInt()) } },
                x, list.map { Option(it, "$it") }, scene, "Hamma shartga faqat $x mos keladi. $reasons",
                listOf("Har sonni birinchi shart bilan tekshiring va mos kelmaganini chiqarib tashlang.", "Qolganlarini keyingi shart bilan tekshiring."),
                errs, clues = clues)
        }
        // Juda kam uchraydi: oddiy holat.
        val x = g.r(lo, hi)
        val c = listOf(Clue(ClueKind.GREATER, x - 1), Clue(ClueKind.LESS, x + 1))
        val (opts, errs) = g.numOptions(x, listOf((x + 1) to ErrorType.CLUE, (x - 1) to ErrorType.CLUE), lo = lo - 2, hi = hi + 2)
        return g.q(Topic.LOGIC, "Men qaysi sonman? ${c.joinToString(". ") { it.text }}.", "Men qaysi sonman?", x, opts, emptyList(), "Faqat $x mos keladi.", listOf("Shartlarni tekshiring."), errs, clues = c)
    }
}

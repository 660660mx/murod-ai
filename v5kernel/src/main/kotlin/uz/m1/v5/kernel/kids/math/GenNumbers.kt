package uz.m1.v5.kernel.kids.math

import kotlin.math.abs

/** 1-olam: Sonlar olami (01–04). */
internal object GenNumbers {

    /** 01 Sonlarni ovlash: aytilgan (yoki so'z bilan yozilgan) sonni topish. */
    fun hunt(g: G): Question {
        val (lo, hi) = when (g.level) {
            1 -> 0 to 5; 2 -> 0 to 10; 3 -> 10 to 20; 4 -> 20 to 50; 5 -> 50 to 100
            6 -> 100 to 200; 7 -> 100 to 500; else -> 100 to 999
        }
        val wrong = ArrayList<Pair<Int, ErrorType>>()
        val target: Int
        val text: String; val speech: String
        if (g.level == 10) {
            val base = g.r(20, 980)
            target = base + 10
            text = "$base dan 10 ta ko'p sonni toping"; speech = "${w(base)} dan o'nta ko'p sonni toping"
            wrong += (base + 1) to ErrorType.WRONG_STEP; wrong += (base + 100) to ErrorType.PLACE_VALUE; wrong += base to ErrorType.MISREAD
        } else {
            target = g.r(lo, hi)
            text = if (g.level == 9) "Toping: ${w(target)}" else "$target sonini toping"
            speech = "${w(target)} sonini toping"
        }
        if (target in 10..99 && target % 10 != 0 && target % 10 != target / 10) wrong += ((target % 10) * 10 + target / 10) to ErrorType.PLACE_VALUE
        if (target >= 100) {
            val h = target / 100; val t = (target / 10) % 10; val u = target % 10
            if (t != u) wrong += (h * 100 + u * 10 + t) to ErrorType.PLACE_VALUE
            if (t != 0) wrong += (target - 10 * t + 10 * ((t + 1) % 10)) to ErrorType.PLACE_VALUE
        }
        wrong += (target + 1) to ErrorType.OFF_BY_ONE; wrong += (target - 1) to ErrorType.OFF_BY_ONE
        val (opts, errs) = g.numOptions(target, g.shuffled(wrong), lo = 0, hi = 1000)
        val scene = ArrayList<Item>()
        // Ovchi taxtasi va atrofda uchib yurgan bezak sonlar (javob emas — xira, kichik).
        scene += Kit.label(if (g.level == 9) w(target) else "Qaysi son?", 0f, 1.25f, -0.3f, 0.12f, Pal.YELLOW)
        scene += Kit.text("?", 0f, 0.55f, -0.3f, 0.5f, Pal.YELLOW, spin = true)
        for (i in 0 until 6) {
            val v = g.r(lo, hi)
            scene += Item(Shape.TEXT, -1.1f + i * 0.44f, 0.9f + (i % 3) * 0.22f, -0.55f + (i % 2) * 0.2f, 0.12f, g.color(), v.toString(), spin = true, group = 9)
        }
        val digits = target.toString().length
        return g.q(Topic.COUNTING, text, speech, target, opts, scene,
            explanation = "$target — ${w(target)}. ${Kit.place(target)}.",
            hints = listOf("Bu son $digits xonali.", "Birinchi raqami ${target.toString()[0]}.", "Chapdan o'ngga o'qing: ${Kit.place(target)}."),
            errors = errs)
    }

    /** 02 Sonlar ko'prigi: ketma-ketlikdagi yetishmagan son. */
    fun bridge(g: G): Question {
        val L = g.level
        var desc = false
        val step: Int; val start: Int
        when (L) {
            1 -> { step = 1; start = g.r(0, 6) }
            2 -> { step = 1; start = g.r(5, 15) }
            3 -> { step = 2; start = g.r(0, 10) }
            4 -> { step = 5; start = 5 * g.r(0, 6) }
            5 -> { step = 10; start = 10 * g.r(0, 5) }
            6 -> { step = g.pick(listOf(3, 4)); start = g.r(0, 20) }
            7 -> { step = g.r(1, 5); start = g.r(25, 50); desc = true }
            8 -> { step = g.pick(listOf(25, 50, 100)); start = step * g.r(0, 4) }
            9 -> { step = g.r(6, 9); start = g.r(0, 40) }
            else -> { step = g.r(11, 15); start = g.r(20, 200); desc = g.chance(0.4) }
        }
        val len = if (L <= 3) 5 else 6
        val s0 = if (desc) maxOf(start, step * (len - 1)) else start
        val seq = IntArray(len) { if (desc) s0 - it * step else s0 + it * step }
        val miss = if (L <= 4) g.r(1, len - 2) else g.r(0, len - 1)
        val ans = seq[miss]
        val wrong = arrayListOf(
            (ans + 1) to ErrorType.OFF_BY_ONE, (ans - 1) to ErrorType.OFF_BY_ONE,
            (ans + if (desc) -step else step) to ErrorType.WRONG_STEP,
        )
        if (step != 10) wrong += (ans + 10) to ErrorType.PLACE_VALUE
        if (step > 1) wrong += (ans + step / 2 + 1) to ErrorType.WRONG_STEP
        val (opts, errs) = g.numOptions(ans, g.shuffled(wrong).sortedBy { if (it.second == ErrorType.WRONG_STEP) 0 else 1 })
        val scene = ArrayList<Item>()
        val sp = 0.42f
        for (i in 0 until len) {
            val x = (i - (len - 1) / 2f) * sp
            val gap = i == miss
            scene += Item(Shape.BRICK, x, 0.22f, 0f, 0.18f, if (gap) Pal.GREY else Pal.WOOD, sx = 2.1f, sy = 0.4f, sz = 2.2f, role = if (gap) Role.SLOT else Role.NORMAL)
            scene += Kit.text(if (gap) "?" else seq[i].toString(), x, 0.36f, 0f, 0.16f, if (gap) Pal.YELLOW else Pal.WHITE, role = if (gap) Role.SLOT else Role.NORMAL)
            if (gap) scene += Kit.text(ans.toString(), x, 0.36f, 0f, 0.16f, Pal.GREEN, role = Role.REVEAL)
        }
        // Ko'prik ustunlari va arqonlar.
        for (x in listOf(-(len / 2f) * sp - 0.1f, (len / 2f) * sp + 0.1f)) scene += Item(Shape.CYLINDER, x, 0f, 0f, 0.07f, Pal.BROWN, sy = 9f)
        val prev = if (miss > 0) seq[miss - 1] else seq[1]
        val sign = if (desc) "−" else "+"
        val expl = if (miss > 0) "Har qadamda $sign$step: ${seq[miss - 1]} $sign $step = $ans." else "Har qadamda $sign$step. Orqaga yuramiz: ${seq[1]} ${if (desc) "+" else "−"} $step = $ans."
        return g.q(Topic.SEQUENCE, "Ko'prikdagi bo'sh joy: ${seq.mapIndexed { i, v -> if (i == miss) "?" else "$v" }.joinToString(", ")}",
            "Ko'prikda qaysi son yetishmayapti?", ans, opts, scene, expl,
            listOf("Yonma-yon ikki sonni solishtiring.", "Har qadamda son nechtaga ${if (desc) "kamayyapti" else "oshyapti"}?", "Qadam $step. Yonidagi son $prev."),
            errs, padStyle = PadStyle.TILE)
    }

    /** 03 Katta va kichik: sonlar, ifodalar va kasrlarni taqqoslash. */
    fun compare(g: G): Question {
        val L = g.level
        val askBig = L == 1 || g.chance(0.5)
        val word = if (askBig) "katta" else "kichik"
        val scene = ArrayList<Item>()
        if (L >= 9) {
            // Kasrlar: kodlash surat*100 + maxraj.
            val fr = ArrayList<Pair<Int, Int>>()
            if (L == 9) {
                val d = g.r(3, 10)
                val nums = g.shuffled((1 until d).toList()).take(minOf(g.n, d - 1))
                nums.forEach { fr += it to d }
            } else {
                val num = g.r(1, 3)
                val dens = g.shuffled(((num + 1)..10).toList()).take(g.n)
                dens.forEach { fr += num to it }
            }
            val vals = fr.map { it.first.toDouble() / it.second }
            val best = if (askBig) vals.indices.maxBy { vals[it] } else vals.indices.minBy { vals[it] }
            val code = { p: Pair<Int, Int> -> p.first * 100 + p.second }
            val ans = code(fr[best])
            val flip = code(fr[if (askBig) vals.indices.minBy { vals[it] } else vals.indices.maxBy { vals[it] }])
            val opts = g.shuffled(fr).map { p ->
                Option(code(p), "${p.first}/${p.second}", listOf(Item(Shape.GRID, 0f, 0.3f, 0f, 0.4f / p.second.coerceAtLeast(4), Pal.ORANGE, "1".repeat(p.first) + "0".repeat(p.second - p.first))),
                    "${w(p.second)} dan ${w(p.first)}")
            }
            fr.forEachIndexed { i, p ->
                val x = (i - (fr.size - 1) / 2f) * 0.6f
                scene += Item(Shape.GRID, x, 0.5f, 0f, 0.5f / p.second, Pal.ORANGE, "1".repeat(p.first) + "0".repeat(p.second - p.first))
                scene += Kit.text("${p.first}/${p.second}", x, 0.22f, 0f, 0.14f)
            }
            val expl = if (L == 9) "Bo'laklar bir xil kattalikda (maxraj ${fr[0].second}). Bo'lak ko'p bo'lsa — kasr katta."
                else "Surati bir xil (${fr[0].first}). Narsani qancha ko'p bo'lakka bo'lsak, har bo'lak shuncha kichik bo'ladi."
            return g.q(Topic.FRACTION, "Qaysi kasr eng $word?", "Qaysi kasr eng $word?", ans, opts, scene, expl,
                listOf("Rasmdagi bo'yalgan qismlarni solishtiring.", if (L == 9) "Maxrajlar bir xil — suratlarni solishtiring." else "1/2 bilan 1/10 ni o'ylang: qaysi bo'lak kattaroq?"),
                mapOf(flip to ErrorType.COMPARE_FLIP), valueIsIndex = false)
        }
        val count = when (L) { 1, 2, 3, 5 -> 2; else -> g.n }.coerceAtMost(if (L <= 3) 3 else 4)
        val vals = LinkedHashSet<Int>()
        val labels = HashMap<Int, String>()
        while (vals.size < count) {
            val v = when (L) {
                1 -> g.r(0, 10); 2 -> g.r(0, 20); 3, 4 -> g.r(10, 99)
                5, 6 -> { val h = vals.firstOrNull()?.div(100) ?: g.r(1, 9); h * 100 + g.r(0, 99) }
                7 -> g.r(3, 18)
                else -> g.r(100, 999)
            }
            vals += v
        }
        if (L == 7) for (v in vals) {
            val a = g.r(1, v - 1)
            labels[v] = if (g.chance(0.5)) "$a + ${v - a}" else "${v + a} − $a"
        }
        val list = vals.toList()
        val ans = if (askBig) list.max() else list.min()
        val flip = if (askBig) list.min() else list.max()
        val mx = list.max().coerceAtLeast(1)
        val opts = g.shuffled(list).map { v -> Option(v, labels[v] ?: v.toString(), speech = labels[v]?.let { l -> l.replace("+", "qo'shuv").replace("−", "ayiruv").split(" ").joinToString(" ") { t -> t.toIntOrNull()?.let { w(it) } ?: t } } ?: w(v)) }
        // Vizual: har son minora (balandligi qiymatga mos) — farq ko'rinadi; 2 sonda javobdan keyin "a > b".
        list.forEachIndexed { i, v ->
            val x = (i - (list.size - 1) / 2f) * 0.55f
            if (L <= 2) scene += Kit.wall(v, x, Shape.CUBE, Pal.ALL[i % Pal.ALL.size], group = i, s = 0.07f, cols = 2)
            else scene += Item(Shape.CUBE, x, 0f, 0f, 0.16f, Pal.ALL[i % Pal.ALL.size], sy = 0.3f + 7f * v / mx, group = i)
            scene += Kit.text(labels[v] ?: v.toString(), x, if (L <= 2) 0.85f else 0.12f + 1.12f * v / mx + 0.08f, 0.1f, 0.12f)
        }
        if (list.size == 2) {
            val (a, b) = list
            scene += Kit.text(if (a > b) ">" else "<", 0f, 1.35f, 0f, 0.2f, Pal.GREEN, role = Role.REVEAL)
        }
        val expl = when {
            L <= 2 -> "${list.max()} ta narsa ${list.min()} tadan ko'p. Eng $word: $ans."
            L == 7 -> "Avval hisoblaymiz: ${list.joinToString(", ") { "${labels[it]} = $it" }}. Eng $word: $ans."
            else -> "Avval xonalar sonini, keyin chapdan raqamlarni solishtiramiz: eng $word — $ans."
        }
        val hints = when {
            L <= 2 -> listOf("Minoralarni solishtiring: qaysi biri balandroq?", "Sanab ko'ring.")
            L == 7 -> listOf("Har ifodani hisoblang.", "Keyin natijalarni solishtiring.")
            else -> listOf("Qaysi son ko'proq xonali?", "Xonalar teng bo'lsa — eng chapdagi raqamni solishtiring.", "Ular ham teng bo'lsa — keyingi raqamni.")
        }
        return g.q(Topic.COMPARE, "Qaysi biri eng $word?", "Qaysi biri eng $word?", ans, opts, scene, expl, hints, mapOf(flip to ErrorType.COMPARE_FLIP))
    }

    /** 04 Sonlar quruvchisi: +1, +10, +100 bloklari bilan sonni yig'ish. */
    fun builder(g: G): Question {
        val L = g.level
        val target: Int
        var text: String; var speech: String
        when (L) {
            in 1..7 -> {
                target = when (L) { 1 -> g.r(1, 9); 2 -> g.r(10, 19); 3 -> g.r(20, 50); 4 -> g.r(51, 99); 5 -> g.r(100, 199); 6 -> g.r(200, 500); else -> g.r(501, 999) }
                text = "$target ni bloklardan yig'ing"; speech = "${w(target)} sonini bloklardan yig'ing"
            }
            8 -> {
                val h = g.r(1, 9); val t = if (g.chance(0.4)) 0 else g.r(1, 9); val u = g.r(0, 9)
                target = h * 100 + t * 10 + u
                text = "$h ta yuzlik, $t ta o'nlik, $u ta birlik"; speech = "${w(h)} yuzlik, ${w(t)} o'nlik, ${w(u)} birlikdan son yig'ing"
            }
            9 -> {
                val base = g.r(10, 80) * 10; val add = g.r(1, 9) * 10
                target = (base + add).coerceAtMost(999)
                text = "$base dan $add ta ko'p son"; speech = "${w(base)} dan ${w(add)} ta ko'p sonni yig'ing"
            }
            else -> {
                val h = g.r(1, 9); val t = if (g.chance(0.5)) 0 else g.r(1, 9); val u = g.r(1, 9)
                target = h * 100 + t * 10 + u
                val parts = g.shuffled(listOfNotNull("${h * 100}", if (t > 0) "${t * 10}" else null, "$u"))
                text = parts.joinToString(" + "); speech = parts.joinToString(" qo'shuv ") { w(it.toInt()) }
            }
        }
        val steps = ArrayList<Pair<Int, String>>()
        steps += 1 to "+1"
        if (L >= 2) steps += 10 to "+10"
        if (L >= 5) steps += 100 to "+100"
        steps += -1 to "−1"
        if (L >= 2) steps += -10 to "−10"
        if (L >= 5) steps += -100 to "−100"
        val build = Build(0, steps, 0, 999)
        val (opts, errs) = g.numOptions(target, buildList {
            if (target >= 10 && target % 10 != (target / 10) % 10) add(((target / 100) * 100 + (target % 10) * 10 + (target / 10) % 10) to ErrorType.PLACE_VALUE)
            add((target + 10) to ErrorType.PLACE_VALUE); add((target - 1) to ErrorType.OFF_BY_ONE)
        }, lo = 0, hi = 999)
        val scene = arrayListOf(Kit.label(text, 0f, 1.3f, -0.35f, 0.11f, Pal.YELLOW))
        if (L <= 7) scene += Kit.text(target.toString(), 0f, 0.95f, -0.35f, 0.24f, Pal.YELLOW)
        scene += Kit.blocks(target, 0f, role = Role.REVEAL)
        val h = target / 100; val t = (target / 10) % 10; val u = target % 10
        return g.q(Topic.PLACE_VALUE, text, speech, target, opts, scene,
            explanation = "$target = ${if (h > 0) "$h yuzlik + " else ""}${if (target >= 10) "$t o'nlik + " else ""}$u birlik.",
            hints = listOfNotNull(if (h > 0) "Avval yuzliklar: $h ta plita (+100)." else null,
                if (target >= 10) "O'nliklar: $t ta tayoqcha (+10)." else null, "Birliklar: $u ta kubik (+1)."),
            errors = errs, kind = Kind.BUILD, build = build)
    }

    @Suppress("unused") private fun near(a: Int, b: Int) = abs(a - b) <= 1
}

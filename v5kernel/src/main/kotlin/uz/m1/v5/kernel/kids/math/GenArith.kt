package uz.m1.v5.kernel.kids.math

import kotlin.math.abs

/** 2-olam: Amallar shahri (05–08). */
internal object GenArith {

    /** Ustun usulida xonama-xona ayirishda "kattadan kichikni" ayirish xatosi (o'nlikdan olishni unutish). */
    private fun noBorrow(a: Int, b: Int): Int {
        var x = a; var y = b; var mul = 1; var r = 0
        while (x > 0 || y > 0) { r += abs(x % 10 - y % 10) * mul; x /= 10; y /= 10; mul *= 10 }
        return r
    }

    /** Ustun usulida qo'shishda o'nlikka o'tishni unutish. */
    private fun noCarry(a: Int, b: Int): Int {
        var x = a; var y = b; var mul = 1; var r = 0
        while (x > 0 || y > 0) { r += ((x % 10 + y % 10) % 10) * mul; x /= 10; y /= 10; mul *= 10 }
        return r
    }

    private fun hasCarry(a: Int, b: Int) = noCarry(a, b) != a + b

    /** 05 Qo'shish shaharchasi. */
    fun add(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        if (L == 8) {
            val a = g.r(2, 15); val b = g.r(2, 15); val c = g.r(2, 15); val s = a + b + c
            val (opts, errs) = g.numOptions(s, listOf((a + b) to ErrorType.COUNT_SKIP, (s - 1) to ErrorType.OFF_BY_ONE, (s + 10) to ErrorType.CARRY, (s - 10) to ErrorType.CARRY))
            listOf(a, b, c).forEachIndexed { i, v -> scene += Kit.blocks(v, -0.75f + i * 0.75f, group = i); scene += Kit.text(v.toString(), -0.75f + i * 0.75f, 0.55f, 0f, 0.14f) }
            scene += Kit.text("= $s", 0f, 0.9f, 0f, 0.2f, Pal.GREEN, role = Role.REVEAL)
            return g.q(Topic.ADD, "$a + $b + $c = ?", "${w(a)} qo'shuv ${w(b)} qo'shuv ${w(c)} nechchi?", s, opts, scene,
                "Ikkitadan qo'shamiz: $a + $b = ${a + b}, keyin ${a + b} + $c = $s.",
                listOf("Avval ikkitasini qo'shing.", "$a + $b = ${a + b}. Endi $c ni qo'shing."), errs)
        }
        if (L == 10) {
            val c = g.r(12, 100); val a = g.r(2, c - 2); val x = c - a
            val (opts, errs) = g.numOptions(x, listOf((c + a) to ErrorType.WRONG_OP, (x + 1) to ErrorType.OFF_BY_ONE, (x - 1) to ErrorType.OFF_BY_ONE, c to ErrorType.MISREAD))
            scene += Kit.blocks(a, -0.55f, group = 0); scene += Kit.text("$a", -0.55f, 0.55f, 0f, 0.14f)
            scene += Kit.text("+ ?", 0f, 0.3f, 0f, 0.2f, Pal.YELLOW, role = Role.SLOT)
            scene += Kit.blocks(x, 0.6f, role = Role.REVEAL, group = 1)
            scene += Kit.text("= $c", 0f, 0.95f, 0f, 0.2f)
            return g.q(Topic.EQUATION, "$a + ? = $c", "${w(a)} ga nechani qo'shsak ${w(c)} bo'ladi?", x, opts, scene,
                "Noma'lum qo'shiluvchi = yig'indi − ma'lum qo'shiluvchi: $c − $a = $x. Tekshirish: $a + $x = $c.",
                listOf("$a dan $c gacha nechta qadam bor?", "Ayirib ko'ring: $c − $a."), errs)
        }
        var a: Int; var b: Int
        do {
            when (L) {
                1 -> { a = g.r(1, 4); b = g.r(1, 5 - a) }
                2 -> { a = g.r(1, 9); b = g.r(1, 10 - a) }
                3 -> { a = g.r(10, 15); b = g.r(1, 9 - a % 10) }
                4 -> { a = g.r(5, 9); b = g.r(11 - a, 9) }
                5 -> { a = g.r(2, 8) * 10 + g.r(2, 9); b = g.r(11 - a % 10, 9) }
                6 -> { a = g.r(11, 60); b = g.r(1, 3) * 10 + g.r(0, 9 - a % 10) }
                7 -> { a = g.r(15, 69); b = g.r(11, 99 - a) }
                else -> { a = g.r(120, 600); b = g.r(25, 399) }
            }
        } while ((L == 7 && !hasCarry(a, b)) || (L == 6 && hasCarry(a, b)))
        val s = a + b
        val wrong = arrayListOf((s + 1) to ErrorType.COUNT_SKIP, (s - 1) to ErrorType.COUNT_SKIP, abs(a - b) to ErrorType.WRONG_OP)
        if (hasCarry(a, b)) wrong.add(0, noCarry(a, b) to ErrorType.CARRY)
        if (b < 10 && a >= 10) wrong += (a + b * 10) to ErrorType.PLACE_VALUE
        val (opts, errs) = g.numOptions(s, wrong)
        val ca = g.color(); val cb = g.color(ca)
        when {
            L <= 2 -> { scene += Kit.yard(a, -0.6f, Shape.HOUSE, ca, group = 0, cols = 3); scene += Kit.yard(b, 0.6f, Shape.HOUSE, cb, group = 1, cols = 3) }
            L <= 4 -> { scene += Kit.wall(a, -0.5f, Shape.CUBE, ca, group = 0); scene += Kit.wall(b, 0.5f, Shape.CUBE, cb, group = 1) }
            else -> { scene += Kit.blocks(a, -0.6f, group = 0); scene += Kit.blocks(b, 0.6f, group = 1) }
        }
        scene += Kit.text("+", 0f, 0.3f, 0f, 0.2f, Pal.YELLOW)
        scene += Kit.text("$a", -0.6f, 0.72f, 0f, 0.14f, ca); scene += Kit.text("$b", 0.6f, 0.72f, 0f, 0.14f, cb)
        scene += Kit.text("= $s", 0f, 1.05f, 0f, 0.24f, Pal.GREEN, role = Role.REVEAL)
        val expl = when {
            L <= 2 -> "$a ta va yana $b ta: ${(a + 1..s).joinToString(", ")}. Jami $s."
            L == 4 -> "O'nni to'ldiramiz: $a + ${10 - a} = 10, qolgan ${b - (10 - a)} ni qo'shamiz: $s."
            hasCarry(a, b) -> "Xonama-xona: birliklar ${a % 10} + ${b % 10} = ${a % 10 + b % 10} — 1 o'nlik keyingi xonaga o'tadi. Javob $s."
            else -> "Birliklarni birliklarga, o'nliklarni o'nliklarga qo'shamiz: $a + $b = $s."
        }
        val hints = when {
            L <= 2 -> listOf("Kattaroq guruhdan boshlab sanang.", "${maxOf(a, b)} dan keyin yana ${minOf(a, b)} ta sanang.")
            L == 4 -> listOf("Avval 10 ni to'ldiring.", "$a ga ${10 - a} qo'shsak 10 bo'ladi.")
            else -> listOf("Birliklarni qo'shing: ${a % 10} + ${b % 10}.", "O'nliklarni qo'shing. O'tgan o'nlikni unutmang.")
        }
        return g.q(Topic.ADD, "$a + $b = ?", "${w(a)} qo'shuv ${w(b)} nechchi bo'ladi?", s, opts, scene, expl, hints, errs)
    }

    /** 06 Ayirish maydoni: sharlar uchib ketadi — nechtasi qoldi? */
    fun sub(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        if (L == 10) {
            val a = g.r(20, 100); val c = g.r(2, a - 5); val x = a - c
            val (opts, errs) = g.numOptions(x, listOf((a + c) to ErrorType.WRONG_OP, (x + 1) to ErrorType.OFF_BY_ONE, c to ErrorType.MISREAD))
            scene += Kit.blocks(a, 0f); scene += Kit.text("$a − ? = $c", 0f, 0.8f, 0f, 0.2f)
            return g.q(Topic.EQUATION, "$a − ? = $c", "${w(a)} dan nechani ayirsak ${w(c)} qoladi?", x, opts, scene,
                "Ayriluvchi = kamayuvchi − ayirma: $a − $c = $x. Tekshirish: $a − $x = $c.",
                listOf("$c dan $a gacha nechta?", "Ayirib ko'ring: $a − $c."), errs)
        }
        var a: Int; var b: Int
        while (true) {
            when (L) {
                1 -> { a = g.r(2, 5); b = g.r(1, a) }
                2 -> { a = g.r(4, 10); b = g.r(1, a - 1) }
                3 -> { a = g.r(11, 19); b = g.r(1, maxOf(1, a % 10)) }
                4 -> { a = g.r(11, 18); b = g.r(a % 10 + 1, 9) }
                5 -> { a = g.r(21, 95); b = g.r(a % 10 + 1, 9) }
                6 -> { a = g.r(35, 99); b = g.r(1, a / 10 - 1) * 10 + g.r(0, a % 10) }
                7 -> { a = g.r(31, 98); b = g.r(11, a - 5) }
                8 -> { a = g.r(120, 999); b = g.r(12, 99) }
                else -> { a = g.r(300, 999); b = g.r(101, a - 50) }
            }
            if (L == 7 && a % 10 >= b % 10) continue
            if (b in 1 until a || (L == 1 && b == a)) break
        }
        val c = a - b
        val wrong = arrayListOf((c + 1) to ErrorType.OFF_BY_ONE, (c - 1) to ErrorType.OFF_BY_ONE, (a + b) to ErrorType.WRONG_OP)
        val nb = noBorrow(a, b)
        if (nb != c) wrong.add(0, nb to ErrorType.BORROW)
        val (opts, errs) = g.numOptions(c, wrong)
        if (L <= 4) {
            val col = g.color()
            Kit.wall(a, 0f, Shape.BALL, col, s = 0.09f, cols = 5).forEachIndexed { i, it ->
                scene += if (i >= c) it.copy(role = Role.REMOVED) else it
            }
        } else {
            scene += Kit.blocks(a, 0f)
        }
        scene += Kit.text("$a − $b", 0f, if (L <= 4) 0.62f else 0.55f, 0f, 0.16f)
        scene += Kit.text("= $c", 0f, 0.95f, 0f, 0.22f, Pal.GREEN, role = Role.REVEAL)
        val expl = if (L <= 4) "$a ta edi, $b tasi uchib ketdi: $a − $b = $c. Tekshirish: $c + $b = $a."
            else if (nb != c) "${a % 10} dan ${b % 10} ni ayirib bo'lmaydi — bitta o'nlikni olamiz: ${a % 10 + 10} − ${b % 10} = ${(a % 10 + 10) - b % 10}. Javob $c."
            else "Xonama-xona ayiramiz: $a − $b = $c. Tekshirish: $c + $b = $a."
        val hints = if (L <= 4) listOf("Qolgan sharlarni sanang.", "$a dan orqaga $b ta sanang.")
            else listOf("Birliklardan boshlang: ${a % 10} − ${b % 10}.", "Yetmasa, o'nlikdan bittasini oling.", "Tekshirish: javob + $b = $a bo'lishi kerak.")
        return g.q(Topic.SUB, "$a − $b = ?", "${w(a)} ayiruv ${w(b)} nechchi bo'ladi?", c, opts, scene, expl, hints, errs)
    }

    /** 07 Ko'paytirish minoralari: [a] ta minora, har birida [b] ta qavat. */
    fun mul(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        val (a, b) = when (L) {
            1 -> 2 to g.r(1, 5)
            2 -> g.r(2, 3) to g.r(1, 5)
            3 -> g.r(4, 5) to g.r(1, 5)
            4 -> if (g.chance(0.5)) 10 to g.r(1, 9) else g.r(1, 9) to 10
            5 -> g.r(2, 5) to g.r(2, 10)
            6 -> g.r(6, 9) to g.r(2, 9)
            7, 9 -> g.r(2, 9) to g.r(2, 10)
            8 -> g.r(2, 5) to g.r(11, 25)
            else -> g.r(2, 9) to g.r(2, 9)
        }
        val p = a * b
        if (L == 9) {
            val (opts, errs) = g.numOptions(a, listOf((p - b) to ErrorType.WRONG_OP, (a + 1) to ErrorType.TABLE_FACT, (a - 1) to ErrorType.TABLE_FACT, b to ErrorType.MISREAD), lo = 1)
            for (i in 0 until a) scene += Kit.wall(b, (i - (a - 1) / 2f) * 0.2f, Shape.CUBE, Pal.ALL[i % 8], group = i, s = 0.07f, cols = 1).map { it.copy(role = Role.REVEAL) }
            scene += Kit.text("? × $b = $p", 0f, 1.0f, 0f, 0.2f)
            return g.q(Topic.EQUATION, "? × $b = $p", "Nechani ${w(b)} ga ko'paytirsak ${w(p)} bo'ladi?", a, opts, scene,
                "$p ÷ $b = $a, chunki $a × $b = $p.", listOf("$b ni necha marta qo'shsak $p bo'ladi?", "Bo'lib ko'ring: $p ÷ $b."), errs)
        }
        val c = if (L == 10) g.r(1, minOf(9, p - 1)) else 0
        val plus = L == 10 && g.chance(0.5)
        val ans = if (L == 10) (if (plus) p + c else p - c) else p
        val wrong = arrayListOf((a + b) to ErrorType.WRONG_OP, (a * (b + 1)) to ErrorType.TABLE_FACT, (a * (b - 1)) to ErrorType.TABLE_FACT, ((a + 1) * b) to ErrorType.TABLE_FACT, (ans + 1) to ErrorType.OFF_BY_ONE)
        if (L == 10) wrong.add(0, p to ErrorType.MISREAD)
        val (opts, errs) = g.numOptions(ans, if (L == 10) wrong else g.shuffled(wrong), lo = 0)
        if (b <= 10) {
            for (i in 0 until a) {
                val x = (i - (a - 1) / 2f) * minOf(0.26f, 2.2f / a)
                scene += Kit.wall(b, x, Shape.CUBE, Pal.ALL[i % 8], group = i, s = 0.075f, cols = 1)
                scene += Item(Shape.PYRAMID, x, b * 0.0915f, 0f, 0.1f, Pal.RED, group = i)
            }
        } else {
            for (i in 0 until a) {
                val x = (i - (a - 1) / 2f) * 0.42f
                scene += Kit.blocks(b, x, unit = 0.028f, group = i)
            }
        }
        val label = if (L == 10) "$a × $b ${if (plus) "+" else "−"} $c" else "$a × $b"
        scene += Kit.text("$label = ?", 0f, 1.18f, -0.1f, 0.16f)
        scene += Kit.text("= $ans", 0f, 1.42f, -0.1f, 0.18f, Pal.GREEN, role = Role.REVEAL)
        val expl = buildString {
            if (a <= 5 && b <= 10) append("$a ta minora, har birida $b tadan: ${List(a) { b }.joinToString(" + ")} = $p. ")
            append("$a × $b = $p.")
            if (L == 10) append(" Keyin ${if (plus) "qo'shamiz" else "ayiramiz"}: $p ${if (plus) "+" else "−"} $c = $ans. Avval ko'paytirish!")
        }
        val hints = listOf("Bitta minorada nechta qavat bor?", "$b ni $a marta qo'shing.", if (b > 10) "$a × ${b / 10 * 10} va $a × ${b % 10} ni alohida hisoblang." else "Jadvaldan eslang: $a × $b.")
        val speech = "${w(a)} karra ${w(b)}" + (if (L == 10) " ${if (plus) "qo'shuv" else "ayiruv"} ${w(c)}" else "") + " nechchi?"
        return g.q(Topic.MUL, "$label = ?", speech, ans, opts, scene, expl, hints, errs)
    }

    /** 08 Bo'lish laboratoriyasi: teng guruhlarga taqsimlash, keyin qoldiq. */
    fun div(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        var d: Int; var q: Int; var r = 0
        when (L) {
            1 -> { d = 2; q = g.r(1, 5) }
            2 -> { d = g.r(2, 3); q = g.r(1, 5) }
            3 -> { d = g.r(4, 5); q = g.r(1, 5) }
            4 -> { d = g.r(2, 5); q = g.r(2, 10) }
            5, 9 -> { d = g.r(2, 9); q = g.r(2, 10) }
            6 -> if (g.chance(0.5)) { d = 10; q = g.r(2, 9) } else { d = g.r(2, 5); q = 10 * g.r(1, maxOf(1, 9 / d)) }
            7, 8 -> { d = g.r(2, 6); q = g.r(1, 6); r = g.r(1, d - 1) }
            else -> { d = g.r(2, 6); q = g.r(11, 99 / d) }
        }
        val n = d * q + r
        val ans = when (L) { 8 -> r; 9 -> d; else -> q }
        val wrong = ArrayList<Pair<Int, ErrorType>>()
        when (L) {
            7 -> { wrong += (q + 1) to ErrorType.REMAINDER; wrong += r to ErrorType.MISREAD; wrong += (n - d) to ErrorType.WRONG_OP }
            8 -> { wrong += q to ErrorType.MISREAD; wrong += 0 to ErrorType.REMAINDER; wrong += (r + 1) to ErrorType.OFF_BY_ONE; wrong += d to ErrorType.MISREAD }
            9 -> { wrong += (n - q) to ErrorType.WRONG_OP; wrong += (d + 1) to ErrorType.TABLE_FACT; wrong += (d - 1) to ErrorType.TABLE_FACT }
            else -> { wrong += (n - d) to ErrorType.WRONG_OP; wrong += (q + 1) to ErrorType.TABLE_FACT; wrong += (q - 1) to ErrorType.TABLE_FACT; wrong += (n * d) to ErrorType.WRONG_OP }
        }
        val (opts, errs) = g.numOptions(ans, wrong, lo = 0)
        val visual = n <= 40
        if (visual) {
            scene += Kit.wall(n, -0.75f, Shape.SPHERE, Pal.PINK, s = 0.06f, cols = 6)
            val spread = minOf(0.32f, 1.3f / d)
            for (k in 0 until d) {
                val x = 0.35f + (k - (d - 1) / 2f) * spread
                scene += Item(Shape.CYLINDER, x, 0f, 0f, spread * 0.42f, Pal.TEAL, sy = 1.4f)
                scene += Kit.wall(q, x, Shape.SPHERE, Pal.PINK, s = 0.05f, cols = 2, y0 = 0.08f, z = 0.02f).map { it.copy(role = Role.REVEAL) }
            }
            if (r > 0) scene += Kit.wall(r, 0.35f, Shape.SPHERE, Pal.YELLOW, s = 0.05f, cols = r, y0 = 0.7f).map { it.copy(role = Role.REVEAL) }
        } else {
            scene += Kit.blocks(n, -0.5f)
            for (k in 0 until d) scene += Item(Shape.CYLINDER, 0.45f + (k - (d - 1) / 2f) * 0.2f, 0f, 0f, 0.08f, Pal.TEAL, sy = 2f)
        }
        val (text, speech) = when (L) {
            7 -> "$n ta shar $d ta idishga teng bo'linadi. Har birida nechta?" to "${w(n)} ta shar ${w(d)} ta idishga teng bo'linadi. Har birida nechta bo'ladi?"
            8 -> "$n ta sharni $d ta idishga teng bo'lsak, nechtasi ortib qoladi?" to "${w(n)} ta sharni ${w(d)} ta idishga teng bo'lsak, nechtasi ortib qoladi?"
            9 -> "$n ÷ ? = $q" to "${w(n)} ni nechaga bo'lsak ${w(q)} bo'ladi?"
            else -> "$n ÷ $d = ?" to "${w(n)} bo'lish ${w(d)} nechchi?"
        }
        scene += Kit.text(if (L in 7..8) "$n ÷ $d" else text, 0f, 1.1f, -0.1f, 0.15f)
        val expl = when (L) {
            7 -> "$d × $q = ${d * q}, $n − ${d * q} = $r ortib qoladi. Har idishga $q tadan."
            8 -> "$d × $q = ${d * q}. $n − ${d * q} = $r — shuncha ortib qoladi (qoldiq $d dan kichik)."
            9 -> "$n ÷ $d = $q, chunki $d × $q = $n."
            else -> "$n ta narsani $d ta guruhga teng bo'lamiz: har biriga $q tadan. Tekshirish: $q × $d = $n."
        }
        val hints = when (L) {
            7, 8 -> listOf("$d ga ko'paytirib $n ga yaqinlashing.", "$d × $q = ${d * q}. Qancha qoldi?")
            9 -> listOf("Qaysi songa ko'paytirsak $n bo'ladi?", "$q × ? = $n.")
            else -> listOf("Har idishga bittadan qo'ying, tugaguncha davom eting.", "Qaysi son $d ga ko'paytirilsa $n bo'ladi?")
        }
        return g.q(Topic.DIV, text, speech, ans, opts, scene, expl, hints, errs)
    }
}

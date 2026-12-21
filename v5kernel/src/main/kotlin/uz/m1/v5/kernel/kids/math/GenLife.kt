package uz.m1.v5.kernel.kids.math

import kotlin.math.abs

/** 5-olam: Hayotiy matematika (17–20). */
internal object GenLife {

    private fun len(cm: Int) = if (cm >= 100 && cm % 100 == 0) "${cm / 100} m" else "$cm sm"
    private fun lenSpeech(cm: Int) = if (cm >= 100 && cm % 100 == 0) "${w(cm / 100)} metr" else "${w(cm)} santimetr"

    /** 17 O'lchov ustaxonasi. Chizg'ich ko'rinishi uchun kattalashtirilgan (1 sm ≈ [unit] m) — bu tushuntirishda aytiladi. */
    fun measure(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        fun ruler(n: Int): Float {
            val unit = minOf(0.09f, 1.7f / n)
            val x0 = -n * unit / 2f
            scene += Item(Shape.RULER, x0, 0.25f, 0f, unit, Pal.YELLOW, a = n.toFloat())
            return unit
        }
        val zoomNote = "Chizg'ich yaxshi ko'rinishi uchun kattalashtirilgan."
        when (L) {
            1, 2, 3 -> {
                val start = if (L == 3) g.r(1, 5) else 0
                val l = if (L == 1) g.r(2, 10) else g.r(if (L == 2) 5 else 3, if (L == 2) 15 else 10)
                val n = start + l + 1
                val unit = ruler(n)
                val x0 = -n * unit / 2f
                scene += Item(Shape.BAR, x0 + start * unit, 0.25f + unit * 1.6f, 0f, unit, g.color(), a = l.toFloat())
                val wrong = arrayListOf((l + 1) to ErrorType.OFF_BY_ONE, (l - 1) to ErrorType.OFF_BY_ONE)
                if (start > 0) wrong.add(0, (start + l) to ErrorType.OFFSET)
                val (opts, errs) = g.numOptions(l, wrong, lo = 1, label = { "$it sm" }, speech = { lenSpeech(it) })
                return g.q(Topic.MEASURE, "Qalamning uzunligi necha sm?", "Qalamning uzunligi necha santimetr?", l, opts, scene,
                    if (start > 0) "Qalam $start dan ${start + l} gacha: ${start + l} − $start = $l sm. $zoomNote" else "Qalam 0 dan $l gacha — $l sm. $zoomNote",
                    listOf("Qalamning boshi chizg'ichning qaysi belgisida?", if (start > 0) "Oxiridagi sondan boshidagi sonni ayiring." else "Oxiri qaysi belgida?"), errs)
            }
            4, 7 -> {
                val a = g.r(6, 12); val b = g.r(2, if (L == 4) a - 1 else 8)
                val n = (if (L == 7) a + b else a) + 1
                val unit = ruler(n)
                val x0 = -n * unit / 2f
                val ca = g.color(); val cb = g.color(ca)
                scene += Item(Shape.BAR, x0, 0.25f + unit * 1.6f, 0f, unit, ca, a = a.toFloat())
                scene += Item(Shape.BAR, if (L == 7) x0 + a * unit else x0, 0.25f + unit * (if (L == 7) 1.6f else 3.2f), 0f, unit, cb, a = b.toFloat())
                if (L == 4) {
                    val d = a - b
                    val (opts, errs) = g.numOptions(d, listOf((a + b) to ErrorType.WRONG_OP, a to ErrorType.MISREAD, b to ErrorType.MISREAD, (d + 1) to ErrorType.OFF_BY_ONE), lo = 1, label = { "$it sm" }, speech = { lenSpeech(it) })
                    return g.q(Topic.MEASURE, "Uzun qalam qisqasidan necha sm uzun?", "Uzun qalam qisqasidan necha santimetr uzun?", d, opts, scene,
                        "Uzuni $a sm, qisqasi $b sm: $a − $b = $d sm.", listOf("Ikkala qalamni o'lchang.", "Kattasidan kichigini ayiring."), errs)
                }
                val s = a + b
                val (opts, errs) = g.numOptions(s, listOf((a - b) to ErrorType.WRONG_OP, (s + 1) to ErrorType.OFF_BY_ONE, (s - 1) to ErrorType.OFF_BY_ONE), lo = 1, label = { "$it sm" }, speech = { lenSpeech(it) })
                return g.q(Topic.MEASURE, "Ikki bo'lak uchma-uch qo'yildi. Jami uzunligi necha sm?", "Ikki bo'lakning jami uzunligi necha santimetr?", s, opts, scene,
                    "$a sm + $b sm = $s sm.", listOf("Har bo'lakni alohida o'lchang.", "Keyin qo'shing."), errs)
            }
            5, 6, 9 -> {
                val (big, small, k) = when (L) { 5 -> Triple("m", "sm", 100); 6 -> Triple("sm", "mm", 10); else -> Triple("kg", "g", 1000) }
                val a = g.r(1, 9); val extra = if (g.chance(0.5)) (k / 10) * g.r(1, 9) else 0
                val toSmall = g.chance(0.7) || extra > 0
                val ans: Int; val text: String; val speech: String
                if (toSmall) {
                    ans = a * k + extra
                    text = if (extra > 0) "$a $big $extra $small = ? $small" else "$a $big = ? $small"
                    speech = if (extra > 0) "${w(a)} $big ${w(extra)} $small necha $small bo'ladi?" else "${w(a)} $big necha $small bo'ladi?"
                } else {
                    ans = a; text = "${a * k} $small = ? $big"; speech = "${w(a * k)} $small necha $big bo'ladi?"
                }
                val wrong = if (toSmall) listOf((a * k / 10 + extra) to ErrorType.UNIT, (a * k * 10 + extra) to ErrorType.UNIT, (a + extra) to ErrorType.UNIT)
                    else listOf((a * 10) to ErrorType.UNIT, (a * k / 10).coerceAtLeast(1) to ErrorType.UNIT, (a + 1) to ErrorType.OFF_BY_ONE)
                val (opts, errs) = g.numOptions(ans, wrong.filter { it.first != ans }, lo = 1, label = { "$it ${if (toSmall) small else big}" })
                scene += Kit.label("1 $big = $k $small", 0f, 1.15f, -0.2f, 0.11f, Pal.YELLOW)
                when (L) {
                    5 -> scene += Item(Shape.RULER, -0.8f, 0.3f, 0f, 0.016f, Pal.YELLOW, a = 100f)
                    6 -> scene += Item(Shape.RULER, -0.8f, 0.3f, 0f, 0.16f, Pal.YELLOW, a = 10f)
                    else -> { scene += Item(Shape.GIFT, -0.3f, 0f, 0f, 0.3f, Pal.PURPLE); scene += Kit.label("$a $big", -0.3f, 0.45f, 0.1f, 0.1f) }
                }
                return g.q(Topic.MEASURE, text, speech, ans, opts, scene,
                    if (toSmall) "1 $big = $k $small, demak $a $big = ${a * k} $small${if (extra > 0) ", yana $extra $small: ${a * k} + $extra = $ans $small" else ""}."
                    else "$k $small = 1 $big, demak ${a * k} $small = $a $big.",
                    listOf("Eslang: 1 $big = $k $small.", if (toSmall) "$a ni $k ga ko'paytiring." else "${a * k} ni $k ga bo'ling."), errs)
            }
            8 -> {
                val a = g.r(3, 12); val b = g.r(2, minOf(9, a))
                val p = 2 * (a + b)
                val (opts, errs) = g.numOptions(p, listOf((a + b) to ErrorType.COUNT_SKIP, (a * b) to ErrorType.AREA_PERIM, (2 * a + b) to ErrorType.COUNT_SKIP), lo = 1, label = { "$it sm" }, speech = { lenSpeech(it) })
                val u = 1.2f / (a + 2)
                val wpx = a * u; val hpx = b * u
                scene += Item(Shape.BRICK, 0f, 0.2f, 0f, 0.02f, Pal.ORANGE, sx = wpx / 0.02f, sy = 1f, sz = 1f)
                scene += Item(Shape.BRICK, 0f, 0.2f + hpx, 0f, 0.02f, Pal.ORANGE, sx = wpx / 0.02f, sy = 1f, sz = 1f)
                scene += Item(Shape.BRICK, -wpx / 2f, 0.2f, 0f, 0.02f, Pal.ORANGE, sx = 1f, sy = hpx / 0.02f, sz = 1f)
                scene += Item(Shape.BRICK, wpx / 2f, 0.2f, 0f, 0.02f, Pal.ORANGE, sx = 1f, sy = hpx / 0.02f, sz = 1f)
                scene += Kit.label("$a sm", 0f, 0.2f + hpx + 0.05f, 0f, 0.09f); scene += Kit.label("$b sm", wpx / 2f + 0.16f, 0.2f + hpx / 2f - 0.05f, 0f, 0.09f)
                return g.q(Topic.MEASURE, "To'g'ri to'rtburchakning perimetri (atrofi) necha sm?", "To'g'ri to'rtburchakning perimetri necha santimetr?", p, opts, scene,
                    "Perimetr — hamma tomonlar yig'indisi: $a + $b + $a + $b = $p sm.", listOf("To'g'ri to'rtburchakning 4 ta tomoni bor.", "Qarama-qarshi tomonlar teng: $a, $b, $a, $b."), errs)
            }
            else -> {
                data class Thing(val name: String, val cm: Int, val item: Item, val wrong: List<Int>)
                val things = listOf(
                    Thing("eshikning balandligi", 200, Item(Shape.BRICK, 0f, 0f, -0.2f, 1f, Pal.WOOD, sx = 0.9f, sy = 2.0f, sz = 0.06f), listOf(20, 2000)),
                    Thing("qalamning uzunligi", 15, Item(Shape.BAR, -0.075f, 0.9f, 0f, 0.01f, Pal.YELLOW, a = 15f), listOf(150, 2)),
                    Thing("stolning balandligi", 75, Item(Shape.BRICK, 0f, 0f, -0.1f, 1f, Pal.WOOD, sx = 1.2f, sy = 0.75f, sz = 0.6f), listOf(7, 700)),
                    Thing("shishaning bo'yi", 30, Item(Shape.BOTTLE, 0f, 0.75f, 0f, 0.3f, Pal.TEAL), listOf(3, 300)),
                )
                val t = g.pick(things)
                val opts = g.shuffled(listOf(t.cm) + t.wrong).map { Option(it, len(it), speech = lenSpeech(it)) }
                scene += t.item
                scene += Kit.label("Haqiqiy o'lchamda", 0f, 2.15f, -0.25f, 0.1f, Pal.YELLOW)
                return g.q(Topic.MEASURE, "${t.name.replaceFirstChar { it.uppercase() }} taxminan qancha?", "${t.name} taxminan qancha?", t.cm, opts, scene,
                    "${t.name.replaceFirstChar { it.uppercase() }} taxminan ${len(t.cm)}. AR'da narsa haqiqiy o'lchamda ko'rsatildi, lekin AR o'lchovi taxminiy (bir necha sm xato bo'lishi mumkin).",
                    listOf("O'zingizning bo'yingiz bilan solishtiring (bolalar ~1 m 20 sm).", "1 m = 100 sm. Kaftingiz ~10 sm."),
                    opts.filter { it.value != t.cm }.associate { it.value to ErrorType.UNIT })
            }
        }
    }


    // ---------- 18 Vaqt ----------

    private fun clockItem(min: Int, x: Float = 0f, y: Float = 0.25f, s: Float = 0.8f, role: Role = Role.NORMAL): Item {
        val (h, m) = Clock.hands(min)
        return Item(Shape.CLOCK, x, y, 0f, s, Pal.WHITE, a = h, b = m, role = role)
    }

    fun time(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        fun timeOpts(ans: Int, wrong: List<Pair<Int, ErrorType>>) = g.numOptions(ans, wrong.map { ((it.first % 720) + 720) % 720 to it.second }.filter { it.first != ans },
            lo = 0, hi = 719, label = { Clock.label(it) }, speech = { Clock.speech(it) })
        when (L) {
            in 1..5 -> {
                val h = g.r(1, 12)
                val m = when (L) { 1 -> 0; 2 -> 30; 3 -> g.pick(listOf(15, 45)); 4 -> 5 * g.r(1, 11); else -> g.r(1, 59) }
                val ans = (h % 12) * 60 + m
                val wrong = ArrayList<Pair<Int, ErrorType>>()
                if (m % 5 == 0 && m > 0) wrong += ((m / 5) % 12 * 60 + (h % 12) * 5) to ErrorType.CLOCK_HANDS
                if (m >= 30) wrong += (ans + 60) to ErrorType.CLOCK_HOUR else wrong += (ans - 60) to ErrorType.CLOCK_HOUR
                if (m > 0) wrong += ((h % 12) * 60 + m / 5) to ErrorType.CLOCK_HANDS
                if (m == 0) wrong += ((12 * 60 + h * 5) % 720 / 60 * 60) to ErrorType.CLOCK_HANDS
                wrong += (ans + 60) to ErrorType.CLOCK_HOUR
                val (opts, errs) = timeOpts(ans, wrong)
                scene += clockItem(ans)
                return g.q(Topic.TIME, "Soat nechani ko'rsatyapti?", "Soat nechani ko'rsatyapti?", ans, opts, scene,
                    "Qisqa strelka — soat (${if (h == 12 && m == 0) 12 else h}${if (m >= 30) " dan o'tgan" else ""}), uzun strelka — daqiqa ($m). Javob: ${Clock.label(ans)}.",
                    listOf("Qisqa strelka soatni ko'rsatadi.", "Uzun strelka daqiqani: har raqam — 5 daqiqa.", if (m > 0) "Uzun strelka ${if (m % 5 == 0) "${m / 5} raqamida" else "${m / 5} va ${m / 5 + 1} orasida"}: ${m} daqiqa." else "Uzun strelka 12 da — rosa soat."),
                    errs)
            }
            6, 7 -> {
                val h = g.r(1, 12); val m = if (L == 6) 15 * g.r(0, 3) else 5 * g.r(0, 11)
                val target = (h % 12) * 60 + m
                val sm = if (L == 6) 15 else 5
                val build = Build(0, listOf(60 to "+1 soat", -60 to "−1 soat", sm to "+$sm daq", -sm to "−$sm daq"), 0, 719, clock = true)
                scene += clockItem(0)
                scene += Kit.label("Qo'ying: ${Clock.label(target)}", 0f, 1.25f, -0.1f, 0.11f, Pal.YELLOW)
                return g.q(Topic.TIME, "Soatni ${Clock.label(target)} ga qo'ying", "Soatni ${Clock.speech(target)} ga qo'ying", target, emptyList(), scene,
                    "${Clock.label(target)}: qisqa strelka ${h} ${if (m > 0) "dan biroz o'tgan" else "da"}, uzun strelka ${if (m == 0) 12 else m / 5} da.",
                    listOf("Avval soatni qo'ying (+1 soat).", "Keyin daqiqalarni: har $sm daqiqa — bitta bosish.", "Uzun strelka ${if (m == 0) 12 else m / 5} raqamiga kelsin."),
                    kind = Kind.BUILD, build = build)
            }
            8 -> {
                val start = g.r(7, 11) * 60 + 15 * g.r(0, 3)
                val d = g.pick(listOf(15, 30, 45, 60, 90))
                val end = start + d
                val (opts, errs) = timeOpts(end % 720, listOf((start - d) to ErrorType.WRONG_OP, (end + 60) to ErrorType.CLOCK_HOUR, (start / 60 * 60 + (start % 60 + d) % 60) to ErrorType.CLOCK_HOUR))
                scene += clockItem(start, x = -0.5f, s = 0.6f); scene += clockItem(end, x = 0.5f, s = 0.6f, role = Role.REVEAL)
                scene += Kit.text("+$d", 0f, 0.55f, 0f, 0.14f, Pal.YELLOW)
                return g.q(Topic.TIME, "Dars ${Clock.label(start)} da boshlanib $d daqiqa davom etdi. Qachon tugadi?", "Dars ${Clock.speech(start)} da boshlanib ${w(d)} daqiqa davom etdi. Qachon tugadi?",
                    end % 720, opts, scene, "${Clock.label(start)} + $d daqiqa = ${Clock.label(end)}. 60 daqiqa = 1 soat.",
                    listOf("Avval to'liq soatgacha qancha qolganini toping.", "1 soat = 60 daqiqa."), errs)
            }
            9 -> {
                val start = g.r(7, 10) * 60 + 15 * g.r(0, 3)
                val d = 15 * g.r(1, 8)
                val end = start + d
                val dec = (end / 60 * 100 + end % 60) - (start / 60 * 100 + start % 60)
                val (opts, errs) = g.numOptions(d, listOf(dec to ErrorType.UNIT, (d + 60) to ErrorType.CLOCK_HOUR, (d - 15) to ErrorType.OTHER).filter { it.first != d && it.first > 0 }, lo = 1, label = { "$it daq" }, speech = { "${w(it)} daqiqa" })
                scene += clockItem(start, x = -0.5f, s = 0.6f); scene += clockItem(end, x = 0.5f, s = 0.6f)
                return g.q(Topic.TIME, "${Clock.label(start)} dan ${Clock.label(end)} gacha necha daqiqa?", "${Clock.speech(start)} dan ${Clock.speech(end)} gacha necha daqiqa?", d, opts, scene,
                    "Soatda 100 emas, 60 daqiqa bor. ${Clock.label(start)} → ${Clock.label(end)}: $d daqiqa.",
                    listOf("Avval yaxlit soatgacha sanang.", "Har yaxlit soat — 60 daqiqa."), errs)
            }
            else -> {
                if (g.chance(0.4)) {
                    val h = g.r(13, 23); val ans = (h - 12) * 60
                    val (opts, errs) = timeOpts(ans, listOf(((h - 10) % 12) * 60 to ErrorType.UNIT, ((h % 10) % 12) * 60 to ErrorType.UNIT, (ans + 60) to ErrorType.OFF_BY_ONE))
                    scene += Kit.text("$h:00", 0f, 0.6f, 0f, 0.3f, Pal.TEAL)
                    return g.q(Topic.TIME, "$h:00 — kunduzi (12 soatlik) soat nechi?", "${w(h)} nol nol — bu soat nechi?", ans, opts, scene,
                        "12 dan keyin soat yana 1 dan sanaladi: $h − 12 = ${h - 12}. Demak ${h - 12}:00.", listOf("12 ni ayiring.", "13:00 — bu 1:00."), errs)
                }
                data class Conv(val text: String, val speech: String, val ans: Int, val wrong: List<Int>, val expl: String)
                val k = g.r(2, 5)
                val c = g.pick(listOf(
                    Conv("$k soat = ? daqiqa", "${w(k)} soat necha daqiqa?", k * 60, listOf(k * 100, k * 10, k * 30), "1 soat = 60 daqiqa: $k × 60 = ${k * 60}."),
                    Conv("1 sutka = ? soat", "Bir sutka necha soat?", 24, listOf(12, 60, 100), "Sutka — kecha va kunduz: 24 soat."),
                    Conv("$k hafta = ? kun", "${w(k)} hafta necha kun?", k * 7, listOf(k * 5, k * 10, k * 7 + 1), "1 hafta = 7 kun: $k × 7 = ${k * 7}."),
                    Conv("1 soat ${k * 10} daqiqa = ? daqiqa", "Bir soat ${w(k * 10)} daqiqa necha daqiqa?", 60 + k * 10, listOf(100 + k * 10, 1 + k * 10, 60), "60 + ${k * 10} = ${60 + k * 10} daqiqa."),
                ))
                val (opts, errs) = g.numOptions(c.ans, c.wrong.map { it to ErrorType.UNIT }, lo = 1)
                scene += clockItem(0, s = 0.6f)
                return g.q(Topic.TIME, c.text, c.speech, c.ans, opts, scene, c.expl, listOf("1 soat = 60 daqiqa, 1 sutka = 24 soat, 1 hafta = 7 kun."), errs)
            }
        }
    }

    // ---------- 19 Virtual do'kon ----------

    private data class Product(val name: String, val shape: Shape, val color: Int)
    private val products = listOf(
        Product("olma", Shape.FRUIT, Pal.RED), Product("nok", Shape.FRUIT, Pal.YELLOW), Product("sharbat", Shape.BOTTLE, Pal.ORANGE),
        Product("sut", Shape.BOTTLE, Pal.WHITE), Product("o'yinchoq", Shape.GIFT, Pal.PURPLE), Product("to'p", Shape.BALL, Pal.BLUE),
        Product("non", Shape.BRICK, Pal.WOOD), Product("qalam", Shape.BAR, Pal.GREEN),
    )

    private fun productItem(p: Product, x: Float, y: Float = 0.42f): Item = when (p.shape) {
        Shape.BRICK -> Item(Shape.BRICK, x, y, 0f, 0.1f, p.color, sx = 2.2f, sy = 1f, sz = 1.2f)
        Shape.BAR -> Item(Shape.BAR, x - 0.1f, y + 0.02f, 0f, 0.0133f, p.color, a = 15f)
        Shape.BOTTLE -> Item(Shape.BOTTLE, x, y, 0f, 0.24f, p.color)
        else -> Item(p.shape, x, y, 0f, 0.16f, p.color, spin = p.shape == Shape.GIFT)
    }

    /** Pul ko'rinishi: tangalar (100/200/500 yoki 1..5 tanga) va qog'oz pul (1000/2000/5000). Hammasi o'yin puli. */
    private fun money(amount: Int, x0: Float, y: Float, tanga: Boolean): List<Item> {
        val out = ArrayList<Item>()
        var left = amount; var x = x0
        val notes = if (tanga) listOf(5, 2, 1) else listOf(5000, 2000, 1000, 500, 200, 100)
        for (v in notes) while (left >= v && out.size < 14) {
            out += if (!tanga && v >= 1000) Item(Shape.NOTE, x, y, 0.1f, 0.14f, Pal.GREEN, a = v.toFloat()) else Item(Shape.COIN, x, y, 0.1f, 0.07f, if (v >= 500 || v == 5) Pal.GOLD else Pal.SILVER, a = v.toFloat())
            x += if (!tanga && v >= 1000) 0.16f else 0.08f; left -= v
        }
        return out
    }

    fun shop(g: G): Question {
        val L = g.level
        val tanga = L <= 4
        val cur = if (tanga) "tanga" else "so'm"
        val fmt = { v: Int -> "$v $cur" }
        val sp = { v: Int -> "${w(v)} $cur" }
        val scene = ArrayList<Item>()
        scene += Item(Shape.BRICK, 0f, 0.3f, -0.1f, 0.1f, Pal.WOOD, sx = 22f, sy = 1.2f, sz = 4f)
        val ps = g.shuffled(products)
        fun shelf(list: List<Pair<Product, Int>>) = list.forEachIndexed { i, (p, price) ->
            val x = (i - (list.size - 1) / 2f) * 0.55f
            scene += productItem(p, x)
            scene += Kit.label(fmt(price), x, 0.75f, 0f, 0.09f, Pal.YELLOW)
        }
        when (L) {
            1, 2, 5, 7 -> {
                val k = if (L == 7) 3 else 2
                val prices = List(k) { if (tanga) g.r(1, if (L == 1) 5 else 10) else 100 * g.r(1, if (L == 5) 9 else 25) }
                val s = prices.sum()
                val step = if (tanga) 1 else 100
                val (opts, errs) = g.numOptions(s, listOf((s + step) to ErrorType.OFF_BY_ONE, (s - step) to ErrorType.OFF_BY_ONE, abs(prices[0] - prices[1]) to ErrorType.WRONG_OP, (s + 10 * step) to ErrorType.CARRY).filter { it.first > 0 }, lo = 1, label = fmt, speech = sp)
                shelf(ps.take(k).zip(prices))
                val names = ps.take(k).map { it.name }
                return g.q(Topic.MONEY, "${names.joinToString(", ")} — jami narxi qancha?", "${names.joinToString(" va ")} birga qancha turadi?", s, opts, scene,
                    "${prices.joinToString(" + ")} = $s $cur. (Bu o'yin puli — haqiqiy to'lov yo'q.)",
                    listOf("Narxlarni qo'shing.", if (tanga) "Tangalarni sanang." else "Yuzliklarni yuzliklarga qo'shing."), errs)
            }
            3, 4, 6 -> {
                val paid = when (L) { 3 -> g.r(5, 10); 4 -> g.pick(listOf(10, 20)); else -> g.pick(listOf(1000, 2000, 5000)) }
                val price = if (tanga) g.r(1, paid - 1) else 100 * g.r(1, paid / 100 - 1)
                val ch = paid - price
                val step = if (tanga) 1 else 100
                val (opts, errs) = g.numOptions(ch, listOf((paid + price) to ErrorType.CHANGE, (ch + step) to ErrorType.CHANGE, (ch - step) to ErrorType.CHANGE, price to ErrorType.MISREAD).filter { it.first > 0 }, lo = 0, label = fmt, speech = sp)
                shelf(listOf(ps[0] to price))
                scene += money(paid, -0.6f, 0.05f, tanga)
                return g.q(Topic.MONEY, "${ps[0].name.replaceFirstChar { it.uppercase() }} ${fmt(price)}. Siz ${fmt(paid)} berdingiz. Qaytim qancha?", "${ps[0].name} ${sp(price)}. Siz ${sp(paid)} berdingiz. Qaytim qancha?", ch, opts, scene,
                    "$paid − $price = $ch $cur qaytim. Tekshirish: $price + $ch = $paid.",
                    listOf("Qaytim = berilgan pul − narx.", "$price dan $paid gacha sanang."), errs)
            }
            8 -> {
                val q = g.r(2, 5); val price = 500 * g.r(1, 6)
                val t = q * price
                val (opts, errs) = g.numOptions(t, listOf((q + price) to ErrorType.WRONG_OP, (price * (q - 1)) to ErrorType.TABLE_FACT, (price * (q + 1)) to ErrorType.TABLE_FACT), lo = 1, label = fmt, speech = sp)
                repeat(q) { i -> scene += productItem(ps[0], (i - (q - 1) / 2f) * 0.3f) }
                scene += Kit.label("1 ta — ${fmt(price)}", 0f, 0.8f, 0f, 0.1f, Pal.YELLOW)
                return g.q(Topic.MONEY, "$q ta ${ps[0].name}, har biri ${fmt(price)}. Jami?", "${w(q)} ta ${ps[0].name}, har biri ${sp(price)}. Jami qancha?", t, opts, scene,
                    "$q × $price = $t $cur.", listOf("Bir xil narxni $q marta qo'shing.", "Yoki ko'paytiring: $q × $price."), errs)
            }
            9 -> {
                val budget = 1000 * g.r(2, 9)
                val cheap = 100 * g.r(5, budget / 100 - 1)
                val list = ArrayList<Pair<Product, Int>>(); list += ps[0] to cheap
                for (i in 1 until g.n) list += ps[i] to (budget + 100 * g.r(1, 30))
                val shuffled = g.shuffled(list)
                val ans = shuffled.indexOfFirst { it.second == cheap }
                shelf(shuffled)
                scene += money(budget, -0.7f, 0.05f, false)
                val opts = shuffled.mapIndexed { i, (p, pr) -> Option(i, "${p.name} — ${fmt(pr)}", listOf(productItem(p, 0f, 0.2f)), p.name) }
                return g.q(Topic.MONEY, "Sizda ${fmt(budget)} bor. Qaysi birini olsa bo'ladi?", "Sizda ${sp(budget)} bor. Qaysi birini olsa bo'ladi?", ans, opts, scene,
                    "Faqat ${shuffled[ans].first.name} (${fmt(cheap)}) ${fmt(budget)} dan arzon. Qolganlari qimmatroq.",
                    listOf("Har narxni ${fmt(budget)} bilan solishtiring.", "Narx sizdagi puldan oshmasligi kerak."),
                    opts.filter { it.value != ans }.associate { it.value to ErrorType.MISREAD }, valueIsIndex = true)
            }
            else -> {
                val pct = g.pick(listOf(10, 25, 50))
                val price = when (pct) { 10 -> 1000 * g.r(1, 9); 25 -> 400 * g.r(1, 20); else -> 200 * g.r(2, 40) }
                val ans = price - price * pct / 100
                val (opts, errs) = g.numOptions(ans, listOf((price - pct) to ErrorType.PERCENT, (price * pct / 100) to ErrorType.MISREAD, (price + price * pct / 100) to ErrorType.WRONG_OP).filter { it.first > 0 }, lo = 1, label = fmt, speech = sp)
                shelf(listOf(ps[0] to price))
                scene += Kit.label("−$pct%", 0.45f, 0.95f, 0f, 0.14f, Pal.RED)
                val frac = when (pct) { 10 -> "o'ndan biri"; 25 -> "to'rtdan biri"; else -> "yarmi" }
                return g.q(Topic.PERCENT, "Narxi ${fmt(price)}, $pct% chegirma. Endi qancha?", "Narxi ${sp(price)}, ${w(pct)} foiz chegirma. Endi qancha turadi?", ans, opts, scene,
                    "$pct% — narxning $frac: $price × $pct ÷ 100 = ${price * pct / 100}. $price − ${price * pct / 100} = $ans $cur.",
                    listOf("$pct% — bu narxning $frac.", "Chegirmani topib, narxdan ayiring."), errs)
            }
        }
    }

    // ---------- 20 Qurilish maydoni ----------

    private fun grid(rows: Int, cols: Int, fill: (Int, Int) -> Boolean = { _, _ -> true }) =
        (0 until rows).joinToString("/") { r -> String(CharArray(cols) { c -> if (fill(r, c)) '1' else '0' }) }

    fun construct(g: G): Question {
        val L = g.level
        val scene = ArrayList<Item>()
        fun floorTiles(a: Int, b: Int, fill: (Int, Int) -> Boolean = { _, _ -> true }) {
            val u = minOf(0.2f, 1.6f / maxOf(a, b))
            for (i in 0 until a) for (j in 0 until b) if (fill(j, i))
                scene += Item(Shape.CUBE, (i - (a - 1) / 2f) * u, 0f, 0.15f - j * u, u * 0.94f, if ((i + j) % 2 == 0) Pal.ORANGE else Pal.YELLOW, sy = 0.12f)
        }
        fun blueprint(a: Int, b: Int, text: String = grid(b, a)) {
            val cell = minOf(0.12f, 0.9f / maxOf(a, b))
            scene += Item(Shape.GRID, 0f, 0.55f, -0.45f, cell, Pal.BLUE, text)
        }
        when (L) {
            1, 2, 8 -> {
                val a: Int; val b: Int; var shape: (Int, Int) -> Boolean = { _, _ -> true }; var area: Int
                if (L == 8) {
                    a = g.r(4, 6); b = g.r(3, 5); val cutA = g.r(1, a - 2); val cutB = g.r(1, b - 2)
                    shape = { r, c -> !(r < cutB && c >= a - cutA) }
                    area = a * b - cutA * cutB
                } else { a = if (L == 1) g.r(2, 3) else g.r(2, 5); b = if (L == 1) g.r(2, 3) else g.r(2, 5); area = a * b }
                floorTiles(a, b, shape); blueprint(a, b, grid(b, a, shape))
                val (opts, errs) = g.numOptions(area, listOf((2 * (a + b)) to ErrorType.AREA_PERIM, (area + 1) to ErrorType.COUNT_SKIP, (area - 1) to ErrorType.COUNT_SKIP, (a * b) to ErrorType.COUNT_SKIP).filter { it.first != area }, lo = 1)
                return g.q(Topic.AREA, "Polga nechta plita yotqizilgan?", "Polga nechta plita yotqizilgan?", area, opts, scene,
                    if (L == 8) "Butun to'rtburchak $a × $b = ${a * b}, kesilgan burchak ${a * b - area} ta: ${a * b} − ${a * b - area} = $area." else "$b qator, har qatorda $a tadan: $a × $b = $area. Bu — yuza.",
                    listOf("Qatorlarni sanang.", "Bir qatordagi plitalar sonini qatorlar soniga ko'paytiring."), errs)
            }
            3 -> {
                val a = g.r(2, 5); val b = g.r(2, 4)
                val p = 2 * (a + b)
                floorTiles(a, b); blueprint(a, b)
                val u = minOf(0.2f, 1.6f / maxOf(a, b))
                scene += Item(Shape.BRICK, 0f, 0f, 0.15f + u / 2f + 0.02f, 0.02f, Pal.BROWN, sx = a * u / 0.02f, sy = 4f, sz = 1f, role = Role.REVEAL)
                scene += Item(Shape.BRICK, 0f, 0f, 0.15f - (b - 0.5f) * u - 0.02f, 0.02f, Pal.BROWN, sx = a * u / 0.02f, sy = 4f, sz = 1f, role = Role.REVEAL)
                val (opts, errs) = g.numOptions(p, listOf((a * b) to ErrorType.AREA_PERIM, (a + b) to ErrorType.COUNT_SKIP, (p - 2) to ErrorType.COUNT_SKIP), lo = 1)
                return g.q(Topic.AREA, "Maydon atrofini o'rash uchun nechta panjara (har plita tomoni — 1 ta) kerak?", "Maydon atrofini o'rash uchun nechta panjara kerak?", p, opts, scene,
                    "Atrofi: $a + $b + $a + $b = $p. Bu — perimetr. Yuza esa ${a * b} (ichidagi plitalar).",
                    listOf("Faqat chetdagi tomonlarni sanang.", "Yuqori va past: $a tadan, yon tomonlar: $b tadan."), errs)
            }
            4, 5, 9 -> {
                val a = g.r(3, 9); val b = g.r(2, minOf(8, a))
                val area = a * b; val per = 2 * (a + b)
                blueprint(a, b)
                scene += Kit.label("$a m", 0f, 0.55f + b * minOf(0.12f, 0.9f / maxOf(a, b)) + 0.04f, -0.4f, 0.09f)
                scene += Kit.label("$b m", a * minOf(0.12f, 0.9f / maxOf(a, b)) / 2f + 0.14f, 0.6f, -0.4f, 0.09f)
                scene += Item(Shape.HOUSE, 0f, 0f, 0.2f, 0.35f, Pal.ORANGE)
                when (L) {
                    4 -> {
                        val (opts, errs) = g.numOptions(area, listOf(per to ErrorType.AREA_PERIM, (a + b) to ErrorType.WRONG_OP, (area + a) to ErrorType.TABLE_FACT), lo = 1, label = { "$it m²" }, speech = { "${w(it)} kvadrat metr" })
                        return g.q(Topic.AREA, "Xona $a m × $b m. Polning yuzasi necha m²?", "Xona ${w(a)} metrga ${w(b)} metr. Polning yuzasi necha kvadrat metr?", area, opts, scene,
                            "Yuza = bo'yi × eni: $a × $b = $area m².", listOf("Yuza — ichidagi kvadratlar soni.", "Bo'yini eniga ko'paytiring."), errs)
                    }
                    5 -> {
                        val (opts, errs) = g.numOptions(per, listOf(area to ErrorType.AREA_PERIM, (a + b) to ErrorType.COUNT_SKIP, (2 * a + b) to ErrorType.COUNT_SKIP), lo = 1, label = { "$it m" }, speech = { "${w(it)} metr" })
                        return g.q(Topic.AREA, "Xona $a m × $b m. Devor bo'ylab plintus necha metr?", "Xona ${w(a)} metrga ${w(b)} metr. Atrofi necha metr?", per, opts, scene,
                            "Perimetr = $a + $b + $a + $b = $per m.", listOf("4 ta tomonni qo'shing.", "Qarama-qarshi tomonlar teng."), errs)
                    }
                    else -> {
                        val gate = g.r(1, minOf(3, b))
                        val fence = per - gate
                        val (opts, errs) = g.numOptions(fence, listOf(per to ErrorType.OTHER, area to ErrorType.AREA_PERIM, (per + gate) to ErrorType.WRONG_OP), lo = 1, label = { "$it m" }, speech = { "${w(it)} metr" })
                        return g.q(Topic.AREA, "Hovli $a m × $b m, darvoza $gate m. Panjara necha metr kerak?", "Hovli ${w(a)} metrga ${w(b)} metr, darvoza ${w(gate)} metr. Panjara necha metr kerak?", fence, opts, scene,
                            "Atrofi $per m, darvoza joyiga panjara kerak emas: $per − $gate = $fence m.", listOf("Avval perimetrni toping.", "Darvoza uzunligini ayiring."), errs)
                    }
                }
            }
            6 -> {
                val a = g.r(2, 3); val b = g.r(2, 3); val c = g.r(2, 3)
                val v = a * b * c
                val u = 0.12f
                for (i in 0 until a) for (j in 0 until b) for (k in 0 until c)
                    scene += Item(Shape.CUBE, (i - (a - 1) / 2f) * u, k * u, -(j - (b - 1) / 2f) * u, u * 0.94f, intArrayOf(Pal.ORANGE, Pal.BLUE, Pal.GREEN)[k % 3])
                val (opts, errs) = g.numOptions(v, listOf((a * b) to ErrorType.COUNT_SKIP, (a + b + c) to ErrorType.WRONG_OP, (v - a * b) to ErrorType.COUNT_SKIP), lo = 1)
                return g.q(Topic.AREA, "Bu blokni qurish uchun nechta kubik kerak?", "Bu blokni qurish uchun nechta kubik kerak?", v, opts, scene,
                    "Bir qavatda $a × $b = ${a * b}, $c qavat: ${a * b} × $c = $v. Bu — hajm.", listOf("Bir qavatdagi kubiklarni toping.", "Qavatlar soniga ko'paytiring."), errs)
            }
            7 -> {
                val rows = g.r(3, 6); val per = g.r(4, 8)
                val n = rows * per
                for (r in 0 until rows) for (k in 0 until per)
                    scene += Item(Shape.BRICK, (k - (per - 1) / 2f + if (r % 2 == 1) 0.25f else 0f) * 0.2f, r * 0.085f, 0f, 0.08f, if ((r + k) % 3 == 0) Pal.RED else Pal.ORANGE, sx = 2.3f, sy = 1f, sz = 1.2f)
                val (opts, errs) = g.numOptions(n, listOf((rows + per) to ErrorType.WRONG_OP, (n - per) to ErrorType.COUNT_SKIP, (n + rows) to ErrorType.TABLE_FACT), lo = 1)
                return g.q(Topic.MUL, "Devor $rows qator, har qatorda $per ta g'isht. Jami nechta?", "Devor ${w(rows)} qator, har qatorda ${w(per)} ta g'isht. Jami nechta g'isht?", n, opts, scene,
                    "$rows × $per = $n ta g'isht.", listOf("Bir qatordagini qatorlar soniga ko'paytiring."), errs)
            }
            else -> {
                val a = g.r(2, 5); val b = g.r(2, 4); val price = g.r(2, 6)
                val area = a * b; val total = area * price
                floorTiles(a, b); blueprint(a, b)
                scene += Kit.label("1 plita — $price tanga", 0f, 1.2f, -0.4f, 0.1f, Pal.YELLOW)
                val (opts, errs) = g.numOptions(total, listOf(area to ErrorType.OTHER, (2 * (a + b) * price) to ErrorType.AREA_PERIM, (area + price) to ErrorType.WRONG_OP), lo = 1, label = { "$it tanga" }, speech = { "${w(it)} tanga" })
                return g.q(Topic.AREA, "Pol $a × $b plita. 1 plita $price tanga. Jami qancha?", "Pol ${w(a)} ga ${w(b)} plita. Bir plita ${w(price)} tanga. Jami qancha?", total, opts, scene,
                    "Avval plitalar soni: $a × $b = $area. Keyin narx: $area × $price = $total tanga.", listOf("Avval nechta plita kerakligini toping.", "Keyin bitta plita narxiga ko'paytiring."), errs)
            }
        }
    }
}

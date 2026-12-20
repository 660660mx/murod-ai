package uz.m1.v5.kernel.voice.uvi

import uz.m1.v5.kernel.voice.UzText

/** Gapdagi sonlar (raqam yoki so'z bilan) va oddiy hisob. Natijani sun'iy intellekt emas, aniq hisob beradi. */
object Num {
    private val units = mapOf(
        "nol" to 0, "bir" to 1, "ikki" to 2, "uch" to 3, "to'rt" to 4, "tort" to 4, "besh" to 5,
        "olti" to 6, "yetti" to 7, "sakkiz" to 8, "to'qqiz" to 9, "toqqiz" to 9,
    )
    private val tens = mapOf(
        "o'n" to 10, "on" to 10, "yigirma" to 20, "o'ttiz" to 30, "ottiz" to 30, "qirq" to 40,
        "ellik" to 50, "oltmish" to 60, "yetmish" to 70, "sakson" to 80, "to'qson" to 90, "toqson" to 90,
    )
    private val ordinalSuffix = listOf("inchi", "nchi", "ta", "da", "ga", "dan", "ni", "gacha")

    private fun base(t: String): String {
        var s = t
        for (suf in ordinalSuffix) if (s.length > suf.length + 1 && s.endsWith(suf) && (units.containsKey(s.dropLast(suf.length)) || tens.containsKey(s.dropLast(suf.length)) || s.dropLast(suf.length) in setOf("yuz", "ming"))) { s = s.dropLast(suf.length); break }
        return s
    }

    /** [tokens] ichida [from] dan boshlab bitta son: (qiymat, keyingi indeks) yoki null. */
    fun read(tokens: List<String>, from: Int): Pair<Double, Int>? {
        if (from >= tokens.size) return null
        val t0 = tokens[from]
        val digits = t0.replace(",", ".").takeWhile { it.isDigit() || it == '.' }
        if (digits.isNotEmpty() && digits != ".") {
            var v = digits.toDoubleOrNull() ?: return null
            var i = from + 1
            if (i < tokens.size && (tokens[i] == "ming" || tokens[i].startsWith("ming"))) { v *= 1000; i++ }
            if (i < tokens.size && tokens[i] == "yarim") { v += 0.5; i++ }
            return v to i
        }
        var total = 0L; var cur = 0L; var i = from; var any = false
        while (i < tokens.size) {
            val b = base(tokens[i])
            when {
                units.containsKey(b) -> { cur += units.getValue(b); any = true }
                tens.containsKey(b) -> { cur += tens.getValue(b); any = true }
                b == "yuz" -> { cur = (if (cur == 0L) 1 else cur) * 100; any = true }
                b == "ming" -> { total += (if (cur == 0L) 1 else cur) * 1000; cur = 0; any = true }
                b == "million" -> { total += (if (cur == 0L) 1 else cur) * 1_000_000; cur = 0; any = true }
                b == "yarim" && any -> { i++; return (total + cur + 0.5) to i }
                else -> break
            }
            i++
        }
        return if (any) (total + cur).toDouble() to i else null
    }

    /** Gapdagi barcha sonlar. */
    fun all(tokens: List<String>): List<Double> {
        val out = ArrayList<Double>(); var i = 0
        while (i < tokens.size) { val r = read(tokens, i); if (r != null) { out += r.first; i = r.second } else i++ }
        return out
    }

    fun say(v: Double): String =
        if (kotlin.math.abs(v - Math.rint(v)) < 1e-9) Math.rint(v).toLong().toString()
        else "%.4f".format(v).trimEnd('0').trimEnd('.', ',').replace('.', ',')
}

object Calc {
    private enum class Op(val prec: Int) { ADD(1), SUB(1), MUL(2), DIV(2), POW(3) }

    private val opWords = listOf(
        Op.ADD to listOf("qo'sh", "plyus", "plus", "+", "qushil", "qo'shil", "va"),
        Op.SUB to listOf("ayir", "minus", "-", "olib"),
        Op.MUL to listOf("ko'paytir", "karra", "marta", "x", "*", "umnozh", "times"),
        Op.DIV to listOf("bo'l", "taqsim", "/", "÷", "razdel", "divide"),
        Op.POW to listOf("daraja", "darajasi"),
    )

    private fun opOf(t: String): Op? = opWords.firstOrNull { (_, ws) -> ws.any { w -> if (w.length <= 2) t == w else t.startsWith(w) } }?.first

    /** Gapni hisoblaydi: "12 ga 7 ni qo'sh", "5 karra 6", "100 ni 4 ga bo'l", "200 ning 15 foizi". */
    fun eval(text: String): Double? {
        val raw = UzText.normalize(text.replace("+", " + ").replace("*", " * ").replace("/", " / ").replace("×", " * ").replace("÷", " / "))
            .replace(Regex("(?<=\\d)-(?=\\d)"), " - ")
        val t = raw.split(' ').filter { it.isNotEmpty() }
        // Foiz: "A ning B foizi" yoki "B foiz A dan".
        val pi = t.indexOfFirst { it.startsWith("foiz") || it == "%" }
        if (pi >= 0) {
            val nums = Num.all(t)
            if (nums.size >= 2) {
                val before = Num.all(t.take(pi))
                val pct = before.lastOrNull() ?: nums[0]
                val of = nums.firstOrNull { it != pct } ?: nums[1]
                return of * pct / 100.0
            }
        }
        if (t.any { it.startsWith("ildiz") }) return Num.all(t).firstOrNull()?.let { kotlin.math.sqrt(it) }
        if (t.any { it.startsWith("kvadrat") }) return Num.all(t).firstOrNull()?.let { it * it }

        val nums = ArrayList<Double>(); val ops = ArrayList<Op?>()
        var i = 0; var lastVerb: Op? = null
        while (i < t.size) {
            val r = Num.read(t, i)
            if (r != null) {
                // Ikki son orasida amal aytilmagan bo'lsa: joyi bo'sh qoladi, keyin fe'l bilan to'ldiriladi.
                if (nums.size > ops.size) ops += null
                nums += r.first; i = r.second; continue
            }
            val op = opOf(t[i])
            if (op != null) {
                lastVerb = op
                when {
                    nums.size == ops.size + 1 && ops.isNotEmpty() && ops.last() == null -> ops[ops.lastIndex] = op
                    nums.size > ops.size -> ops += op
                }
            }
            i++
        }
        if (nums.isEmpty() || lastVerb == null) return null
        while (ops.size > nums.size - 1) ops.removeAt(ops.lastIndex)
        if (ops.size < nums.size - 1) return null
        return evalSeq(nums, ops.map { it ?: lastVerb })
    }

    private fun evalSeq(nums: List<Double>, ops: List<Op>): Double? {
        val vs = ArrayList(nums); val os = ArrayList(ops)
        for (prec in 3 downTo 1) {
            var k = 0
            while (k < os.size) {
                if (os[k].prec == prec) {
                    val a = vs[k]; val b = vs[k + 1]
                    val r = when (os[k]) {
                        Op.ADD -> a + b; Op.SUB -> a - b; Op.MUL -> a * b
                        Op.DIV -> if (b == 0.0) return null else a / b
                        Op.POW -> Math.pow(a, b)
                    }
                    vs[k] = r; vs.removeAt(k + 1); os.removeAt(k)
                } else k++
            }
        }
        return vs.firstOrNull()
    }
}

/** Vaqt iboralari: budilnik soati, taymer davomiyligi, eslatma vaqti. */
object TimeParse {
    data class Clock(val hour: Int, val minute: Int)

    /** "soat 7", "7 da", "7:30", "7 yarimda", "kechqurun 9", "tushdan keyin 3", "21 00". */
    fun clock(text: String): Clock? {
        val n = UzText.normalize(text)
        Regex("(\\d{1,2})[:.](\\d{2})").find(n)?.let { m ->
            return pm(n, m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        val t = n.split(' ')
        val nums = ArrayList<Pair<Double, Int>>()
        var i = 0
        while (i < t.size) { val r = Num.read(t, i); if (r != null) { nums += r.first to i; i = r.second } else i++ }
        if (nums.isEmpty()) return null
        val h = nums[0].first
        var hour = h.toInt(); var minute = if (h - hour >= 0.5) 30 else 0
        if (nums.size >= 2 && nums[1].first < 60) minute = nums[1].first.toInt()
        if (t.any { it.startsWith("yarim") } && minute == 0) minute = 30
        if (hour !in 0..24) return null
        return pm(n, hour % 24, minute)
    }

    private fun pm(n: String, h: Int, m: Int): Clock {
        val evening = listOf("kechqurun", "kech", "kechasi", "tushdan", "vecher", "pm").any { n.contains(it) }
        val hour = if (evening && h in 1..11) h + 12 else h
        return Clock(hour % 24, m.coerceIn(0, 59))
    }

    /** Davomiylik soniyada: "10 daqiqa", "1 soat 15 daqiqa", "30 soniya", "bir yarim soat". */
    fun duration(text: String): Int? {
        val t = UzText.normalize(text).split(' ')
        var total = 0.0; var any = false
        var i = 0
        while (i < t.size) {
            val r = Num.read(t, i)
            if (r != null) {
                var v = r.first; var j = r.second
                if (j < t.size && t[j] == "yarim") { v += 0.5; j++ }
                val unit = t.getOrNull(j).orEmpty()
                val mul = when {
                    unit.startsWith("soniya") || unit.startsWith("sekund") || unit.startsWith("sek") -> 1.0
                    unit.startsWith("daqiqa") || unit.startsWith("minut") || unit.startsWith("min") -> 60.0
                    unit.startsWith("soat") || unit.startsWith("chas") || unit.startsWith("hour") -> 3600.0
                    else -> null
                }
                if (mul != null) { total += v * mul; any = true; i = j + 1; continue }
                i = j; continue
            }
            if (t[i] == "yarim" && t.getOrNull(i + 1)?.startsWith("soat") == true) { total += 1800.0; any = true; i += 2; continue }
            i++
        }
        return if (any) total.toInt() else null
    }

    /** Eslatma matni: vaqt so'zlari va "eslat" fe'li olib tashlanadi. */
    fun reminderText(text: String): String {
        val drop = setOf("eslat", "eslatib", "eslatgin", "qo'y", "keyin", "so'ng", "dan", "menga", "napomni", "remind", "me", "in", "after")
        val t = UzText.normalize(text).split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        var i = 0
        while (i < t.size) {
            val r = Num.read(t, i)
            if (r != null) {
                var j = r.second
                if (t.getOrNull(j) == "yarim") j++
                val u = t.getOrNull(j).orEmpty()
                if (listOf("soniya", "sekund", "daqiqa", "minut", "soat", "chas").any { u.startsWith(it) }) { i = j + 1; continue }
            }
            val w = t[i]
            if (w !in drop && !w.startsWith("eslat") && !w.startsWith("daqiqa") && !(w.startsWith("soat") && w.length <= 7)) out += w
            i++
        }
        return out.joinToString(" ")
    }
}

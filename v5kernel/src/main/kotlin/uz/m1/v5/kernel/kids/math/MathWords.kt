package uz.m1.v5.kernel.kids.math

import uz.m1.v5.kernel.voice.UzText

/** Sonlar so'z bilan (ovozli o'qish) va aytilgan gapdan son/vaqt/variantni ajratish (ovozli javob). */
object MathWords {
    private val UNITS = listOf("nol", "bir", "ikki", "uch", "to'rt", "besh", "olti", "yetti", "sakkiz", "to'qqiz")
    private val TENS = listOf("", "o'n", "yigirma", "o'ttiz", "qirq", "ellik", "oltmish", "yetmish", "sakson", "to'qson")

    /** 0..999 999 o'zbekcha: 125 → "bir yuz yigirma besh", 2003 → "ikki ming uch". */
    fun words(n: Int): String {
        if (n < 0) return "minus " + words(-n)
        if (n < 10) return UNITS[n]
        val parts = ArrayList<String>()
        fun under1000(v: Int) {
            val h = v / 100; val t = (v / 10) % 10; val u = v % 10
            if (h > 0) { parts += UNITS[h]; parts += "yuz" }
            if (t > 0) parts += TENS[t]
            if (u > 0) parts += UNITS[u]
        }
        val th = n / 1000
        if (th > 0) { if (th > 1) under1000(th) else parts += "bir"; parts += "ming" }
        under1000(n % 1000)
        return parts.joinToString(" ")
    }

    private val unitMap = mapOf(
        "nol" to 0, "bir" to 1, "ikki" to 2, "uch" to 3, "to'rt" to 4, "tort" to 4, "besh" to 5, "olti" to 6,
        "yetti" to 7, "sakkiz" to 8, "to'qqiz" to 9, "toqqiz" to 9, "bitta" to 1, "ikkita" to 2, "uchta" to 3,
    )
    private val tensMap = mapOf(
        "o'n" to 10, "on" to 10, "yigirma" to 20, "o'ttiz" to 30, "ottiz" to 30, "qirq" to 40, "ellik" to 50,
        "oltmish" to 60, "yetmish" to 70, "sakson" to 80, "to'qson" to 90, "toqson" to 90,
    )
    private val ordinals = listOf("birinchi", "ikkinchi", "uchinchi", "to'rtinchi", "beshinchi", "oltinchi")

    /** So'z → (qiymat, turi): 0 birlik, 1 o'nlik, 2 yuz, 3 ming. Qo'shimchalar ("beshta", "o'nga") olib tashlanadi. */
    private fun word(t0: String): Pair<Int, Int>? {
        val t = t0.removeSuffix("ta").removeSuffix("ga").removeSuffix("da").ifEmpty { t0 }
        unitMap[t0]?.let { return it to 0 }
        unitMap[t]?.let { return it to 0 }
        tensMap[t]?.let { return it to 1 }
        tensMap[t0]?.let { return it to 1 }
        if (t == "yuz") return 100 to 2
        if (t == "ming") return 1000 to 3
        return null
    }

    /** Gapdagi barcha sonlar (raqam yoki so'z bilan), tartib bilan. "o'n ikki va besh" → [12, 5]. */
    fun numbers(text: String): List<Int> {
        val out = ArrayList<Int>()
        var total = 0; var cur = 0; var any = false; var neg = false
        fun flush() { if (any) out += (if (neg) -(total + cur) else total + cur); total = 0; cur = 0; any = false; neg = false }
        for (t in UzText.tokens(text)) {
            val digits = t.takeWhile { it.isDigit() }
            if (digits.isNotEmpty()) { flush(); digits.toIntOrNull()?.let { out += it }; continue }
            if (t == "minus" && !any) { neg = true; continue }
            val w = word(t)
            if (w == null) { flush(); continue }
            val (v, kind) = w
            when (kind) {
                0 -> { if (any && cur % 10 != 0) flush(); cur += v; any = true }
                1 -> { if (any && cur % 100 != 0) flush(); cur += v; any = true }
                2 -> { cur = if (cur == 0) 100 else cur * 100; any = true }
                3 -> { total += (if (cur == 0) 1 else cur) * 1000; cur = 0; any = true }
            }
        }
        flush()
        return out
    }

    /** "uchinchi", "3-chi", "oxirgi" → variant raqami (0 dan). */
    fun ordinal(text: String, count: Int): Int? {
        val toks = UzText.tokens(text)
        for (t in toks) {
            ordinals.indexOfFirst { UzText.match(t, it) == 2 }.takeIf { it in 0 until count }?.let { return it }
            if (t.startsWith("oxirgi")) return count - 1
            Regex("^(\\d)-?(chi|inchi|nchi)$").find(t)?.let { m -> (m.groupValues[1].toInt() - 1).takeIf { it in 0 until count }?.let { return it } }
        }
        if (toks.any { it.startsWith("chap") }) return 0
        if (toks.any { it == "o'ng" || it.startsWith("o'ngdagi") || it.startsWith("ongdagi") }) return count - 1
        if (toks.any { it.startsWith("o'rta") } && count % 2 == 1) return count / 2
        return null
    }

    /** "uch yarim" → 3:30, "soat to'rt" → 4:00, "uch o'n besh" → 3:15, "chorak kam to'rt" → 3:45. Daqiqada (12 soatlik). */
    fun time(text: String): Int? {
        val norm = UzText.normalize(text)
        Regex("(\\d{1,2})[:.](\\d{2})").find(norm)?.let { m ->
            val h = m.groupValues[1].toInt(); val mm = m.groupValues[2].toInt()
            if (h in 0..23 && mm in 0..59) return (h % 12) * 60 + mm
        }
        val nums = numbers(norm)
        if (nums.isEmpty()) return null
        val h = nums[0]
        if (h !in 0..24) return null
        val hh = h % 12
        val toks = UzText.tokens(norm)
        if (toks.any { it.startsWith("yarim") }) return hh * 60 + 30
        if (toks.any { it.startsWith("chorak") }) {
            return if (toks.any { it == "kam" || it.startsWith("qol") }) ((hh * 60 - 15) % 720 + 720) % 720 else hh * 60 + 15
        }
        if (nums.size >= 2 && nums[1] in 0..59) return hh * 60 + nums[1]
        return hh * 60
    }
}

/** Javobni tekshirish: faqat deterministik qoidalar. Xato turini aniqlaydi (o'qituvchi va hisobot uchun). */
object Validator {
    data class Verdict(val correct: Boolean, val error: ErrorType?)

    fun check(q: Question, value: Int): Verdict {
        if (value in q.accepted) return Verdict(true, null)
        return Verdict(false, classify(q, value))
    }

    fun classify(q: Question, value: Int): ErrorType {
        q.errors[value]?.let { return it }
        if (q.valueIsIndex) return ErrorType.OTHER
        val a = q.answer
        val d = kotlin.math.abs(value - a)
        if (q.build?.clock == true) {
            val (h, m) = (a / 60) to (a % 60)
            if (m % 5 == 0 && h != 0 && value == (m / 5) * 60 + h * 5) return ErrorType.CLOCK_HANDS
            if (d == 60 || d == 660) return ErrorType.CLOCK_HOUR
            return ErrorType.OTHER
        }
        if (d == 1) return ErrorType.OFF_BY_ONE
        if (d == 10 || d == 100) return ErrorType.PLACE_VALUE
        if (a in 10..99 && value == (a % 10) * 10 + a / 10) return ErrorType.PLACE_VALUE
        return ErrorType.OTHER
    }

    /**
     * Ovozli javob → qiymat. Tartib: "uchinchi" (variant raqami), soat (vaqt savolida), son, variant yozuvi ("kub", "qizil").
     * Natija variantlardan biri bo'lmasligi mumkin (bola boshqa son aytdi) — bu ham javob, tekshiriladi.
     */
    fun voice(q: Question, heard: String): Int? {
        if (heard.isBlank()) return null
        if (q.kind == Kind.CHOOSE) MathWords.ordinal(heard, q.options.size)?.let { return q.options[it].value }
        val isTime = q.topic == Topic.TIME && (q.build?.clock == true || q.options.any { ':' in it.label })
        if (isTime) MathWords.time(heard)?.let { t ->
            if (q.kind == Kind.BUILD) return t
            return q.options.firstOrNull { o -> o.value % 720 == t }?.value ?: t
        }
        if (!q.valueIsIndex) MathWords.numbers(heard).lastOrNull()?.let { n ->
            if (q.kind == Kind.BUILD || q.options.isEmpty()) return n
            q.options.firstOrNull { it.value == n }?.let { return it.value }
            q.options.firstOrNull { it.label == n.toString() }?.let { return it.value }
            if (q.options.all { it.label.toIntOrNull() != null }) return n
        }
        // Yozuv bo'yicha: eng ko'p so'zi mos kelgan variant.
        val toks = UzText.tokens(heard)
        var best: Option? = null; var bestScore = 0
        for (o in q.options) {
            val words = UzText.tokens(o.speech.ifEmpty { o.label })
            if (words.isEmpty()) continue
            var s = 0
            for (w in words) if (w.length >= 3 && toks.any { UzText.match(it, w) > 0 }) s += 2
            if (s > bestScore) { bestScore = s; best = o } else if (s == bestScore && s > 0) best = null
        }
        return best?.value
    }
}

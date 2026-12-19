package uz.m1.v5.kernel.voice

/**
 * O'zbekcha matnni buyruq tahlili uchun tayyorlash: kichik harf, apostrof turlari bitta,
 * kirill → lotin, tinish belgilari olib tashlanadi. Tanib olgich ba'zan kirillda yozadi.
 */
object UzText {
    private val apostrophes = charArrayOf('‘', '’', 'ʻ', 'ʼ', '`', '´', 'ʹ', '′')

    private val cyr = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo", 'ж' to "j",
        'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o",
        'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "x", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ъ' to "'", 'ы' to "i", 'ь' to "", 'э' to "e", 'ю' to "yu",
        'я' to "ya", 'ў' to "o'", 'қ' to "q", 'ғ' to "g'", 'ҳ' to "h",
    )

    fun normalize(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (ch in s.lowercase()) {
            when {
                ch in apostrophes -> sb.append('\'')
                cyr.containsKey(ch) -> sb.append(cyr.getValue(ch))
                ch.isLetterOrDigit() || ch == '\'' || ch == '.' -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        // "o ' z" kabi bo'linishlarni yopish va nuqtani faqat sayt nomida qoldirish.
        return sb.toString()
            .replace(Regex("\\s+'"), "'")
            .replace(Regex("(?<![a-z0-9])\\.|\\.(?![a-z0-9])"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun tokens(s: String): List<String> = normalize(s).split(' ').filter { it.isNotEmpty() }

    /** Levenshtein masofasi, kichik so'zlar uchun tez. */
    fun distance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /**
     * So'z o'zakka mosmi: qo'shimchalar bilan ("laboratoriyani" ~ "laborator") va
     * tanib olishdagi kichik xato bilan ("diagnostka" ~ "diagnostika").
     * @return 2 = aniq, 1 = taxminiy, 0 = mos emas.
     */
    fun match(token: String, stem: String): Int {
        if (stem.startsWith("=")) return if (token == stem.substring(1)) 2 else 0
        if (token.startsWith(stem)) return 2
        val plain = token.replace("'", "")
        val plainStem = stem.replace("'", "")
        if (plainStem.length >= 3 && plain.startsWith(plainStem)) return 2
        if (stem.length < 5) return 0
        val head = plain.take(plainStem.length + 1)
        val tol = if (plainStem.length >= 8) 2 else 1
        return if (minOf(distance(head, plainStem), distance(plain.take(plainStem.length), plainStem)) <= tol) 1 else 0
    }

    private val units = mapOf(
        "nol" to 0, "bir" to 1, "ikki" to 2, "uch" to 3, "to'rt" to 4, "tort" to 4, "besh" to 5,
        "olti" to 6, "yetti" to 7, "sakkiz" to 8, "to'qqiz" to 9, "toqqiz" to 9,
    )
    private val tens = mapOf(
        "o'n" to 10, "on" to 10, "yigirma" to 20, "o'ttiz" to 30, "ottiz" to 30, "qirq" to 40,
        "ellik" to 50, "oltmish" to 60, "yetmish" to 70, "sakson" to 80, "to'qson" to 90, "yuz" to 100,
    )

    /** Matndagi birinchi sonni topadi: "15" yoki "o'n besh". */
    fun number(tokens: List<String>): Int? {
        tokens.firstNotNullOfOrNull { t -> t.takeWhile { it.isDigit() }.takeIf { it.isNotEmpty() }?.toIntOrNull() }?.let { return it }
        var total = 0
        var found = false
        for (t in tokens) {
            val base = t.removeSuffix("ta")
            val v = tens[base] ?: units[base]
            if (v != null) { total += v; found = true } else if (found) break
        }
        return if (found) total else null
    }
}

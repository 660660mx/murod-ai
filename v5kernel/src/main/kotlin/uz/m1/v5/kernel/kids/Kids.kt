package uz.m1.v5.kernel.kids

import kotlin.random.Random

/** Matematika savoli: matn, o'qiladigan matn, javob va variantlar. */
data class Question(val text: String, val spoken: String, val answer: Int, val options: List<Int>, val level: Int)

/**
 * Bolalar matematikasi (R-406): osondan qiyinga. Ketma-ket 4 to'g'ri — daraja oshadi, 2 xato — pasayadi.
 * Variantlar yaqin sonlar (bola taxmin bilan emas, hisoblab topsin), takrorlanmaydi, manfiy bo'lmaydi.
 */
class MathQuiz(private val rnd: Random = Random.Default, startLevel: Int = 1) {
    var level = startLevel.coerceIn(1, MAX); private set
    var streak = 0; private set
    private var misses = 0
    var correct = 0; private set
    var wrong = 0; private set
    private var last: String? = null

    companion object {
        const val MAX = 10
        val LEVEL_NAMES = listOf("", "5 gacha qo'shish", "10 gacha qo'shish", "10 gacha ayirish", "20 gacha", "50 gacha",
            "Ko'paytirish 2–5", "Ko'paytirish jadvali", "Bo'lish", "Ikki amal", "Topilmagan son")
        private val WORDS = listOf("nol", "bir", "ikki", "uch", "to'rt", "besh", "olti", "yetti", "sakkiz", "to'qqiz", "o'n")

        /** Sonni o'zbekcha so'z bilan (100 gacha) — ovozli o'qish uchun. */
        fun words(n: Int): String {
            if (n < 0) return "minus " + words(-n)
            if (n <= 10) return WORDS[n]
            val tens = listOf("", "o'n", "yigirma", "o'ttiz", "qirq", "ellik", "oltmish", "yetmish", "sakson", "to'qson")
            if (n < 100) return tens[n / 10] + if (n % 10 != 0) " " + WORDS[n % 10] else ""
            return n.toString()
        }
    }

    /** Variantlar soni: kichiklarga kam. */
    val optionCount get() = when { level <= 2 -> 2; level <= 5 -> 3; else -> 4 }

    fun next(): Question {
        var q: Question
        do { q = make() } while (q.text == last)
        last = q.text
        return q
    }

    private fun r(a: Int, b: Int) = a + rnd.nextInt(b - a + 1)

    private fun make(): Question {
        val (text, spoken, ans) = when (level) {
            1 -> { val a = r(0, 4); val b = r(1, 5 - a); Triple("$a + $b = ?", "${words(a)} qo'shuv ${words(b)} nechchi?", a + b) }
            2 -> { val a = r(1, 9); val b = r(1, 10 - a); Triple("$a + $b = ?", "${words(a)} qo'shuv ${words(b)} nechchi?", a + b) }
            3 -> { val a = r(2, 10); val b = r(1, a); Triple("$a − $b = ?", "${words(a)} ayiruv ${words(b)} nechchi?", a - b) }
            4 -> if (rnd.nextBoolean()) { val a = r(5, 15); val b = r(2, 20 - a); Triple("$a + $b = ?", "${words(a)} qo'shuv ${words(b)}?", a + b) }
                 else { val a = r(10, 20); val b = r(2, a - 1); Triple("$a − $b = ?", "${words(a)} ayiruv ${words(b)}?", a - b) }
            5 -> if (rnd.nextBoolean()) { val a = r(10, 40); val b = r(5, 50 - a); Triple("$a + $b = ?", "${words(a)} qo'shuv ${words(b)}?", a + b) }
                 else { val a = r(20, 50); val b = r(5, a - 5); Triple("$a − $b = ?", "${words(a)} ayiruv ${words(b)}?", a - b) }
            6 -> { val a = r(2, 5); val b = r(1, 10); Triple("$a × $b = ?", "${words(a)} karra ${words(b)}?", a * b) }
            7 -> { val a = r(2, 9); val b = r(2, 10); Triple("$a × $b = ?", "${words(a)} karra ${words(b)}?", a * b) }
            8 -> { val b = r(2, 9); val ans = r(2, 10); Triple("${b * ans} ÷ $b = ?", "${words(b * ans)} bo'lish ${words(b)}?", ans) }
            9 -> { val a = r(2, 9); val b = r(2, 9); val c = r(1, 20); Triple("$a × $b + $c = ?", "${words(a)} karra ${words(b)} qo'shuv ${words(c)}?", a * b + c) }
            else -> { val a = r(5, 40); val x = r(3, 30); Triple("$a + ? = ${a + x}", "${words(a)} ga nechchi qo'shsak ${words(a + x)} bo'ladi?", x) }
        }
        return Question(text, spoken, ans, options(ans), level)
    }

    private fun options(ans: Int): List<Int> {
        val set = LinkedHashSet<Int>()
        set += ans
        val spread = when { ans < 6 -> 2; ans < 20 -> 3; ans < 50 -> 6; else -> 10 }
        var guard = 0
        while (set.size < optionCount && guard++ < 100) {
            val d = r(1, spread) * if (rnd.nextBoolean()) 1 else -1
            val v = ans + d
            if (v >= 0) set += v
        }
        var k = 1
        while (set.size < optionCount) { set += ans + spread + k; k++ }
        return set.shuffled(rnd)
    }

    /** @return true — daraja o'zgardi. */
    fun answer(q: Question, chosen: Int): Boolean {
        val ok = chosen == q.answer
        if (ok) {
            correct++; streak++; misses = 0
            if (streak >= 4 && level < MAX) { level++; streak = 0; return true }
        } else {
            wrong++; streak = 0; misses++
            if (misses >= 2 && level > 1) { level--; misses = 0; return true }
        }
        return false
    }
}

/**
 * Polga qadam bosib tanlash: oyoq [dwellMs] davomida bir katakda tursa — tanlandi.
 * Titrash uchun chegarada kechikish (gisterezis) bor; tanlangandan keyin markazga qaytish kerak.
 */
class StepSelector(private val dwellMs: Long = 700) {
    var current = -1; private set
    private var since = 0L
    var needReturn = false; private set
    var progress = 0f; private set

    /** [cell]: oyoq turgan katak (−1 — markaz yoki hech qayer). @return tanlangan katak yoki −1. */
    fun update(cell: Int, nowMs: Long): Int {
        if (needReturn) {
            progress = 0f
            if (cell == -1) { if (nowMs - since > 300) needReturn = false } else since = nowMs
            current = -1
            return -1
        }
        if (cell != current) { current = cell; since = nowMs; progress = 0f; return -1 }
        if (cell == -1) return -1
        progress = ((nowMs - since).toFloat() / dwellMs).coerceIn(0f, 1f)
        if (nowMs - since >= dwellMs) { needReturn = true; since = nowMs; progress = 0f; current = -1; return cell }
        return -1
    }

    fun reset() { current = -1; needReturn = false; progress = 0f }
}

/**
 * Poldagi katak: kamera tasvirida oyoq qayerda. Markaz — boshlanishda bola turgan joy.
 * [n]: 2 (chap/o'ng), 3 (chap/o'rta-oldinda/o'ng), 4 (2×2: old va orqa qator).
 */
object FloorLayout {
    /** Oyoq (x, y, normallashgan; x ko'zgu) va markaz [cx], [cy] → katak yoki −1. */
    fun cell(n: Int, x: Float, y: Float, cx: Float, cy: Float): Int {
        val dx = x - cx; val dy = y - cy
        val side = 0.13f; val depth = 0.045f
        return when (n) {
            2 -> if (dx < -side) 0 else if (dx > side) 1 else -1
            3 -> when { dx < -side -> 0; dx > side -> 2; dy > depth -> 1; else -> -1 }
            else -> {
                val row = when { dy > depth -> 0; dy < -depth -> 1; else -> return -1 }  // 0 — old (kameraga yaqin), 1 — orqa
                val col = when { dx < -side * 0.6f -> 0; dx > side * 0.6f -> 1; else -> return -1 }
                row * 2 + col
            }
        }
    }
}

/** O'zimizning mushuk (R-406, X-01: boshqa kompaniya qahramoni emas). Ehtiyojlar vaqt bilan kamayadi. */
class Cat(var name: String = "Mosh") {
    var hunger = 0.8f; var energy = 0.8f; var fun_ = 0.7f; var clean = 0.9f
    var coins = 20; var xp = 0
    var hat = -1
    val ownedHats = mutableSetOf<Int>()
    var sleeping = false
    var lastMs = 0L

    val level get() = 1 + xp / 100
    val mood get() = (hunger + energy + fun_ + clean) / 4f

    companion object {
        /** Bir soatda kamayish. */
        const val HUNGER_PER_H = 0.08f
        const val ENERGY_PER_H = 0.05f
        const val FUN_PER_H = 0.1f
        const val CLEAN_PER_H = 0.04f
        val HATS = listOf("Qalpoq" to 30, "Toj" to 80, "Do'ppi" to 50)
        val FOODS = listOf("Baliq" to 5, "Sut" to 3, "Pishloq" to 4)
    }

    /** Vaqt o'tishi (ilova yopiq bo'lgan vaqt ham hisoblanadi, lekin 12 soatdan ko'p emas). */
    fun tick(nowMs: Long) {
        if (lastMs == 0L) { lastMs = nowMs; return }
        val h = ((nowMs - lastMs) / 3_600_000f).coerceIn(0f, 12f)
        lastMs = nowMs
        hunger = (hunger - HUNGER_PER_H * h).coerceIn(0f, 1f)
        fun_ = (fun_ - FUN_PER_H * h).coerceIn(0f, 1f)
        clean = (clean - CLEAN_PER_H * h).coerceIn(0f, 1f)
        energy = if (sleeping) (energy + 0.5f * h).coerceIn(0f, 1f) else (energy - ENERGY_PER_H * h).coerceIn(0f, 1f)
        if (sleeping && energy >= 1f) sleeping = false
    }

    fun feed(food: Int): String? {
        if (sleeping) return "$name uxlayapti"
        val price = FOODS[food].second
        if (coins < price) return "Tanga yetmaydi"
        if (hunger > 0.95f) return "$name to'q"
        coins -= price; hunger = (hunger + if (food == 0) 0.35f else 0.22f).coerceAtMost(1f); xp += 5
        return null
    }

    fun play(amount: Float = 0.06f) { if (sleeping) return; fun_ = (fun_ + amount).coerceAtMost(1f); energy = (energy - amount * 0.3f).coerceAtLeast(0f); xp += 1 }
    fun wash(amount: Float = 0.04f) { clean = (clean + amount).coerceAtMost(1f) }
    fun pet() { if (!sleeping) fun_ = (fun_ + 0.01f).coerceAtMost(1f) }
    fun toggleSleep() { sleeping = !sleeping }
    fun earn(n: Int) { coins += n; xp += n }

    fun buyHat(i: Int): String? {
        if (i in ownedHats) { hat = if (hat == i) -1 else i; return null }
        val price = HATS[i].second
        if (coins < price) return "Tanga yetmaydi"
        coins -= price; ownedHats += i; hat = i
        return null
    }

    /** Eng zarur ehtiyoj — mushuk nima so'rayotgani. */
    fun wish(): String? = when {
        sleeping -> null
        hunger < 0.3f -> "Qornim och…"
        energy < 0.25f -> "Uyqum keldi…"
        clean < 0.3f -> "Meni yuvintir"
        fun_ < 0.3f -> "Men bilan o'yna!"
        else -> null
    }

    fun encode() = listOf(name, hunger, energy, fun_, clean, coins, xp, hat, ownedHats.joinToString("."), if (sleeping) 1 else 0, lastMs).joinToString(";")

    fun decode(s: String) {
        val f = s.split(';')
        if (f.size < 11) return
        name = f[0]; hunger = f[1].toFloat(); energy = f[2].toFloat(); fun_ = f[3].toFloat(); clean = f[4].toFloat()
        coins = f[5].toInt(); xp = f[6].toInt(); hat = f[7].toInt()
        ownedHats.clear(); f[8].split('.').filter { it.isNotEmpty() }.forEach { ownedHats += it.toInt() }
        sleeping = f[9] == "1"; lastMs = f[10].toLong()
    }
}


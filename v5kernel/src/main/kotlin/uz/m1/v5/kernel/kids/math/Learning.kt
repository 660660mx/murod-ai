package uz.m1.v5.kernel.kids.math

import kotlin.random.Random

/** Yulduzlar: ≥90% — 3, ≥70% — 2, ≥50% — 1. */
object Stars {
    fun of(correct: Int, total: Int): Int {
        if (total <= 0) return 0
        val r = correct.toDouble() / total
        return when { r >= 0.9 -> 3; r >= 0.7 -> 2; r >= 0.5 -> 1; else -> 0 }
    }
}

/**
 * O'yin ichidagi moslashuv: ketma-ket 3 ta to'g'ri (maslahatsiz) — daraja +1, ketma-ket 2 xato — daraja −1.
 * Maslahat bilan topilgan javob seriyani to'xtatadi, lekin jazolamaydi.
 */
class Adaptive(start: Int, private val enabled: Boolean = true) {
    var level = start.coerceIn(1, MathGen.LEVELS); private set
    private var streak = 0
    private var misses = 0

    /** @return daraja o'zgarishi: +1, 0, −1. */
    fun onAnswer(correct: Boolean, hints: Int): Int {
        if (!enabled) return 0
        if (correct) {
            misses = 0
            if (hints > 0) { streak = 0; return 0 }
            streak++
            if (streak >= 3 && level < MathGen.LEVELS) { level++; streak = 0; return 1 }
            return 0
        }
        streak = 0; misses++
        if (misses >= 2 && level > 1) { level--; misses = 0; return -1 }
        return 0
    }
}

/** Bitta javob. */
data class Attempt(val qid: String, val game: GameId, val level: Int, val topic: Topic, val correct: Boolean, val error: ErrorType?, val hints: Int, val ms: Long)

/** Sessiya natijasi (ota-ona hisobotida). */
data class SessionRecord(val day: Int, val game: GameId, val level: Int, val correct: Int, val total: Int, val stars: Int, val seconds: Int) {
    fun encode() = "$day,${game.num},$level,$correct,$total,$stars,$seconds"
    companion object {
        fun decode(s: String): SessionRecord? = runCatching {
            val p = s.split(',').map { it.toInt() }
            SessionRecord(p[0], GameId.byNum(p[1]), p[2], p[3], p[4], p[5], p[6])
        }.getOrNull()
    }
}

/**
 * Bolaning o'quv holati: har o'yin darajasi va eng yaxshi yulduzi, mavzular bo'yicha o'zlashtirish (EMA),
 * xato turlari, natijalar tarixi, bugungi o'yin vaqti. Bola boshqalar bilan taqqoslanmaydi — faqat o'zi bilan.
 */
class Learner {
    val level = IntArray(GameId.entries.size + 1)
    val best = IntArray(GameId.entries.size + 1)
    val mastery = FloatArray(Topic.entries.size) { -1f }
    val errors = IntArray(ErrorType.entries.size)
    val history = ArrayList<SessionRecord>()
    var hintsUsed = 0; private set
    var answered = 0; private set
    var correctTotal = 0; private set
    var secondsDay = 0; private set
    var secondsToday = 0

    fun startLevel(game: GameId, age: Int): Int = if (level[game.num] > 0) level[game.num] else byAge(age)

    fun record(a: Attempt) {
        answered++; if (a.correct) correctTotal++
        hintsUsed += a.hints
        val i = a.topic.ordinal
        val v = if (a.correct) (if (a.hints > 0) 0.6f else 1f) else 0f
        mastery[i] = if (mastery[i] < 0f) v else mastery[i] * 0.8f + v * 0.2f
        a.error?.let { errors[it.ordinal]++ }
    }

    /** Sessiya tugadi: yulduz, daraja va tarix saqlanadi. @return yulduzlar. */
    fun finish(game: GameId, endLevel: Int, correct: Int, total: Int, day: Int, seconds: Int): Int {
        val st = Stars.of(correct, total)
        if (st > best[game.num]) best[game.num] = st
        level[game.num] = endLevel.coerceIn(1, MathGen.LEVELS)
        history += SessionRecord(day, game, endLevel, correct, total, st, seconds)
        while (history.size > 60) history.removeAt(0)
        addTime(day, seconds)
        return st
    }

    fun addTime(day: Int, seconds: Int) {
        if (day != secondsDay) { secondsDay = day; secondsToday = 0 }
        secondsToday += seconds
    }

    fun worldStars(w: World) = GameId.of(w).sumOf { best[it.num] }
    fun totalStars() = GameId.entries.sumOf { best[it.num] }

    /** Olam ochiqmi: birinchisi doim; keyingisi — oldingi olamda kamida 4 yulduz (yoki ota-ona hammasini ochgan). */
    fun unlocked(w: World, unlockAll: Boolean = false) = unlockAll || w.ordinal == 0 || worldStars(World.entries[w.ordinal - 1]) >= 4

    fun weakTopics(): List<Topic> = Topic.entries.filter { mastery[it.ordinal] in 0f..0.6f }.sortedBy { mastery[it.ordinal] }
    fun strongTopics(): List<Topic> = Topic.entries.filter { mastery[it.ordinal] >= 0.85f }

    /** Takrorlash tavsiyasi: eng sust mavzuga mos o'yin (ochiq olamdan). */
    fun suggest(unlockAll: Boolean = false): GameId? {
        val weak = weakTopics()
        for (t in weak) GameId.entries.firstOrNull { it.topic == t && unlocked(it.world, unlockAll) }?.let { return it }
        return GameId.entries.firstOrNull { best[it.num] == 0 && unlocked(it.world, unlockAll) }
    }

    fun topErrors(n: Int = 3): List<Pair<ErrorType, Int>> = ErrorType.entries.map { it to errors[it.ordinal] }.filter { it.second > 0 }.sortedByDescending { it.second }.take(n)

    /** Nishonlar — faqat o'z yutuqlari uchun. */
    fun badges(): List<String> {
        val out = ArrayList<String>()
        if (totalStars() >= 1) out += "⭐ Birinchi yulduz"
        for (w in World.entries) if (GameId.of(w).all { best[it.num] >= 2 }) out += "${w.emoji} ${w.title} ustasi"
        if (correctTotal >= 50) out += "🎯 50 ta to'g'ri javob"
        if (correctTotal >= 200) out += "🏆 200 ta to'g'ri javob"
        if (GameId.entries.count { level[it.num] >= 5 } >= 5) out += "🚀 5 o'yinda 5-daraja"
        return out
    }

    fun encode(): String = listOf(
        level.joinToString("."), best.joinToString("."), mastery.joinToString(",") { "%.3f".format(java.util.Locale.ROOT, it) },
        errors.joinToString("."), history.joinToString("|") { it.encode() }, "$hintsUsed", "$answered", "$correctTotal", "$secondsDay", "$secondsToday",
    ).joinToString(";")

    fun decode(s: String?) {
        if (s.isNullOrBlank()) return
        val p = s.split(';')
        fun ints(i: Int, dst: IntArray) { p.getOrNull(i)?.split('.')?.forEachIndexed { k, v -> if (k < dst.size) v.toIntOrNull()?.let { dst[k] = it } } }
        ints(0, level); ints(1, best); ints(3, errors)
        p.getOrNull(2)?.split(',')?.forEachIndexed { k, v -> if (k < mastery.size) v.toFloatOrNull()?.let { mastery[k] = it } }
        history.clear(); p.getOrNull(4)?.split('|')?.mapNotNull { SessionRecord.decode(it) }?.let { history += it }
        hintsUsed = p.getOrNull(5)?.toIntOrNull() ?: 0
        answered = p.getOrNull(6)?.toIntOrNull() ?: 0
        correctTotal = p.getOrNull(7)?.toIntOrNull() ?: 0
        secondsDay = p.getOrNull(8)?.toIntOrNull() ?: 0
        secondsToday = p.getOrNull(9)?.toIntOrNull() ?: 0
    }

    companion object {
        /** Yoshga qarab boshlang'ich daraja: 5 yosh — 1, 6 — 2, … 14 — 10. */
        fun byAge(age: Int) = (age - 4).coerceIn(1, MathGen.LEVELS)
    }
}

/** O'yin rejimi: AR (haqiqiy xona), to'liq 3D (joystik), joyda turib (harakatsiz). */
enum class PlayKind(val title: String) { AR("AR — haqiqiy xonada"), VIRTUAL("3D olam"), STATIONARY("Joyda turib") }

/** Ota-ona sozlamalari. [minutes] = 0 — cheklovsiz. Bola uchun keraksiz shaxsiy ma'lumot yo'q (faqat yosh). */
data class ParentSettings(
    val age: Int = 6, val minutes: Int = 30, val voice: Boolean = true, val subtitles: Boolean = true,
    val unlockAll: Boolean = false, val kind: PlayKind = PlayKind.VIRTUAL, val stationaryOnly: Boolean = false,
) {
    fun encode() = "$age;$minutes;${b(voice)};${b(subtitles)};${b(unlockAll)};${kind.name};${b(stationaryOnly)}"
    private fun b(v: Boolean) = if (v) 1 else 0

    companion object {
        fun decode(s: String?): ParentSettings {
            if (s.isNullOrBlank()) return ParentSettings()
            val p = s.split(';')
            return runCatching {
                ParentSettings(p[0].toInt().coerceIn(4, 14), p[1].toInt().coerceIn(0, 240), p[2] == "1", p[3] == "1", p[4] == "1",
                    PlayKind.valueOf(p[5]), p.getOrNull(6) == "1")
            }.getOrDefault(ParentSettings())
        }
    }
}

/** Ota-ona paneliga kirish: kattalar uchun misol (bola tasodifan kirmasin). */
object ParentGate {
    fun make(rnd: Random): Pair<String, Int> { val a = rnd.nextInt(12, 30); val b = rnd.nextInt(3, 9); return "$a × $b = ?" to a * b }
}

/**
 * Virtual o'qituvchi: javobni darhol aytmaydi — maslahat zinapoyasi; xato turiga mos tushuntirish;
 * sessiya oxirida o'rganilgan mavzular. Matematik to'g'rilikni o'zi hal qilmaydi — [Validator] natijasini tushuntiradi.
 */
object Tutor {
    private val praise = listOf("Barakalla!", "Zo'r!", "To'g'ri!", "Ajoyib!", "Juda yaxshi!", "Qoyil!", "Aynan shunday!")
    private val soft = listOf("Hechqisi yo'q.", "Yaxshi urinish.", "Keyingisida albatta topasiz.", "Xato — o'rganishning bir qismi.")

    fun hint(q: Question, used: Int): String? = q.hints.getOrNull(used)

    fun errorLine(e: ErrorType?): String = when (e) {
        ErrorType.OFF_BY_ONE -> "Bittaga adashdingiz — yana bir bor sanab ko'ring."
        ErrorType.COUNT_SKIP -> "Sanashda bittasi tushib qoldi — barmoq bilan birma-bir sanang."
        ErrorType.WRONG_OP -> "Bu yerda boshqa amal kerak edi."
        ErrorType.PLACE_VALUE -> "O'nlik va birlik joyini adashtirdingiz."
        ErrorType.CARRY -> "Birliklar 10 dan oshsa, 1 o'nlik keyingi xonaga o'tadi — shuni unutmang."
        ErrorType.BORROW -> "Kichik raqamdan kattasini ayirib bo'lmaydi — qo'shni o'nlikdan bitta oling."
        ErrorType.TABLE_FACT -> "Ko'paytirish jadvalidagi qo'shni javob. Jadvalni yana bir eslang."
        ErrorType.REMAINDER -> "Qoldiqni unutmang: teng bo'lingandan keyin ortib qolganini ham hisoblang."
        ErrorType.COMPARE_FLIP -> "Katta va kichikni almashtirdingiz."
        ErrorType.WRONG_STEP -> "Qadamni qayta tekshiring: qo'shni sonlar orasidagi farqni toping."
        ErrorType.SHAPE_CONFUSION -> "Bu shakllar o'xshash, lekin burchak va tomonlarini solishtiring."
        ErrorType.PROPERTY -> "Burchak, tomon yoki yoqlarni yana bir sanang."
        ErrorType.MIRROR -> "Oynada aks teskari bo'ladi — oddiy ko'chirma emas."
        ErrorType.OFFSET -> "Chizg'ich noldan boshlanmagan: oxiridan boshini ayiring."
        ErrorType.UNIT -> "Birliklarga e'tibor bering: 1 m = 100 sm, 1 sm = 10 mm, 1 kg = 1000 g, 1 soat = 60 daqiqa."
        ErrorType.CLOCK_HANDS -> "Qisqa strelka — soat, uzun strelka — daqiqa."
        ErrorType.CLOCK_HOUR -> "Soat strelkasi keyingi raqamga yaqinlashgan bo'lsa ham, hali o'sha soat."
        ErrorType.CHANGE -> "Qaytim = berilgan pul − narx."
        ErrorType.MISREAD -> "Shartni yana bir bor diqqat bilan o'qing."
        ErrorType.CLUE -> "Har bir iz-dalilni tekshiring — bittasi mos kelmayapti."
        ErrorType.AREA_PERIM -> "Yuza — ichidagi kvadratlar, perimetr — atrofi uzunligi."
        ErrorType.ORDER -> "Avval ko'paytirish va bo'lish (yoki qavs), keyin qo'shish va ayirish."
        ErrorType.PERCENT -> "Foiz — 100 ta bo'lakdan nechtasi. 50% — yarmi, 25% — to'rtdan biri, 10% — o'ndan biri."
        ErrorType.OTHER, null -> "Keling, birga ko'rib chiqamiz."
    }

    /** To'g'ri/xato javobga izoh (ekran va ovoz uchun). */
    fun feedback(q: Question, v: Validator.Verdict, rnd: Random): String =
        if (v.correct) praise[rnd.nextInt(praise.size)] + if (q.level >= 3) " " + q.explanation.substringBefore(". ") + "." else ""
        else "${soft[rnd.nextInt(soft.size)]} ${errorLine(v.error)} To'g'ri javob: ${q.answerLabel}. ${q.explanation}"

    /** Sessiya xulosasi: o'rganilgan mavzular, kuchli tomon, mashq qilish kerak bo'lgani. */
    fun summary(attempts: List<Attempt>): String {
        if (attempts.isEmpty()) return "Hali javob berilmadi."
        val byTopic = attempts.groupBy { it.topic }
        val parts = byTopic.map { (t, l) -> "${t.title}: ${l.count { it.correct }}/${l.size}" }
        val errs = attempts.mapNotNull { it.error }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val sb = StringBuilder("Bugun o'rgandik — ${parts.joinToString(", ")}.")
        val ok = attempts.count { it.correct }
        sb.append(" To'g'ri javoblar: $ok / ${attempts.size}.")
        if (errs.isNotEmpty()) sb.append(" Mashq qilamiz: ${errs.first().key.title.lowercase()}.")
        else sb.append(" Hamma javob to'g'ri — keyingi darajaga tayyorsiz!")
        return sb.toString()
    }
}

/**
 * Bitta o'yin sessiyasi: [count] ta savol, moslashuvchi daraja (onlayn o'yinda o'chiq — hamma bir xil savol oladi).
 * Savollar urug'dan: [seed] + tartib raqami, ketma-ket bir xil savol chiqmaydi.
 */
class MathSession(val game: GameId, startLevel: Int, val seed: Long, val count: Int = 8, adaptive: Boolean = true) {
    private val ad = Adaptive(startLevel, adaptive)
    val attempts = ArrayList<Attempt>()
    var index = 0; private set
    var current: Question = make(0, startLevel.coerceIn(1, MathGen.LEVELS)); private set
    val level get() = ad.level
    val done get() = index >= count
    val correct get() = attempts.count { it.correct }
    private val rnd = Random(seed xor 0x5DEECE66DL)
    private var lastText = ""

    private fun make(i: Int, lvl: Int): Question {
        var k = 0L
        var q: Question
        do { q = MathGen.make(game, lvl, seed * 31 + i * 7919L + k * 104_729L); k++ } while (q.text == lastText && k < 6)
        lastText = q.text
        return q
    }

    data class Outcome(val correct: Boolean, val error: ErrorType?, val feedback: String, val levelDelta: Int, val done: Boolean)

    /**
     * Javob: tekshiriladi, yoziladi, keyingi savol tayyorlanadi (agar sessiya tugamagan bo'lsa).
     * [adapt] = false — daraja o'zgarmaydi (masalan robot do'st javob berdi).
     */
    fun answer(value: Int, hints: Int, ms: Long, adapt: Boolean = true): Outcome {
        val q = current
        val v = Validator.check(q, value)
        attempts += Attempt(q.id, q.game, q.level, q.topic, v.correct, v.error, hints, ms)
        val d = if (adapt) ad.onAnswer(v.correct, hints) else 0
        val fb = Tutor.feedback(q, v, rnd) + when (d) { 1 -> " Endi biroz qiyinroq."; -1 -> " Endi biroz osonroq."; else -> "" }
        index++
        if (!done) current = make(index, ad.level)
        return Outcome(v.correct, v.error, fb, d, done)
    }

    val stars get() = Stars.of(correct, attempts.size)
}

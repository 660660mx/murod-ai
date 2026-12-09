package com.murodai.app.tutor

import java.util.concurrent.TimeUnit

enum class Cefr(val title: String, val uz: String) {
    A1("A1 Beginner", "Boshlang'ich"), A2("A2 Elementary", "Elementar"), B1("B1 Intermediate", "O'rta"),
    B2("B2 Upper-Intermediate", "O'rtadan yuqori"), C1("C1 Advanced", "Yuqori"), C2("C2 Proficient", "Mukammal");

    companion object {
        fun parse(s: String?): Cefr? = s?.trim()?.uppercase()?.take(2)?.let { v -> entries.firstOrNull { it.name == v } }
    }
}

data class Question(val level: Cefr, val text: String, val options: List<String>, val answer: Int)

/** Darajani aniqlash testi: har darajadan 4 savol, osondan qiyinga. */
object PlacementTest {
    val questions: List<Question> = listOf(
        Question(Cefr.A1, "I ___ a student.", listOf("am", "is", "are", "be"), 0),
        Question(Cefr.A1, "She ___ two brothers.", listOf("have", "has", "having", "haves"), 1),
        Question(Cefr.A1, "What is the opposite of \"big\"?", listOf("tall", "small", "long", "fast"), 1),
        Question(Cefr.A1, "___ you like coffee?", listOf("Does", "Are", "Do", "Is"), 2),
        Question(Cefr.A2, "Yesterday I ___ to the market.", listOf("go", "goes", "went", "gone"), 2),
        Question(Cefr.A2, "This book is ___ than that one.", listOf("interesting", "more interesting", "most interesting", "interestinger"), 1),
        Question(Cefr.A2, "There isn't ___ milk in the fridge.", listOf("some", "many", "any", "a"), 2),
        Question(Cefr.A2, "I'm ___ to visit my aunt next week.", listOf("go", "going", "went", "goes"), 1),
        Question(Cefr.B1, "I have lived here ___ 2015.", listOf("for", "since", "from", "during"), 1),
        Question(Cefr.B1, "If it rains tomorrow, we ___ at home.", listOf("stay", "stayed", "will stay", "would stay"), 2),
        Question(Cefr.B1, "The letter ___ by my grandfather in 1970.", listOf("wrote", "was written", "has written", "is writing"), 1),
        Question(Cefr.B1, "She asked me where I ___.", listOf("live", "lived", "am living", "do live"), 1),
        Question(Cefr.B2, "If I ___ more time, I would learn Japanese.", listOf("have", "had", "would have", "will have"), 1),
        Question(Cefr.B2, "By the time we arrived, the film ___.", listOf("started", "has started", "had started", "was starting"), 2),
        Question(Cefr.B2, "He denied ___ the money.", listOf("to take", "taking", "take", "took"), 1),
        Question(Cefr.B2, "\"Reluctant\" most nearly means:", listOf("eager", "unwilling", "tired", "careful"), 1),
        Question(Cefr.C1, "Had I known about the problem, I ___ it earlier.", listOf("would fix", "will have fixed", "would have fixed", "had fixed"), 2),
        Question(Cefr.C1, "Not only ___ late, but he also forgot the tickets.", listOf("he was", "was he", "he is", "did he"), 1),
        Question(Cefr.C1, "The proposal was met with considerable ___.", listOf("skeptic", "skepticism", "skeptical", "skeptically"), 1),
        Question(Cefr.C1, "\"To pull one's weight\" means:", listOf("to lose weight", "to do one's fair share", "to be strong", "to complain"), 1),
        Question(Cefr.C2, "Scarcely ___ the room when the phone rang.", listOf("I had entered", "had I entered", "I entered", "did I entered"), 1),
        Question(Cefr.C2, "His argument was ___, convincing nobody.", listOf("cogent", "specious", "lucid", "compelling"), 1),
        Question(Cefr.C2, "It's high time we ___ a decision.", listOf("make", "made", "will make", "have made"), 1),
        Question(Cefr.C2, "\"Ubiquitous\" most nearly means:", listOf("rare", "found everywhere", "ancient", "invisible"), 1),
    )

    /** Daraja: ketma-ket darajalardan har birida kamida 3/4 to'g'ri bo'lsa ko'tariladi. */
    fun score(answers: Map<Int, Int>): Cefr {
        var level = Cefr.A1
        var passedAny = false
        for (l in Cefr.entries) {
            val idx = questions.indices.filter { questions[it].level == l }
            val correct = idx.count { answers[it] == questions[it].answer }
            if (correct >= 3) { level = l; passedAny = true } else break
        }
        return if (passedAny) level else Cefr.A1
    }
}

/** So'z kartochkasi + SM-2 takrorlash algoritmi. */
data class Card(
    val word: String,
    val meaning: String,
    val example: String = "",
    val ease: Double = 2.5,
    val interval: Int = 0,
    val reps: Int = 0,
    val due: Long = 0,
)

object Srs {
    private val DAY = TimeUnit.DAYS.toMillis(1)

    /** quality: 0..5 (0-2 = esladi emas, 3 = qiyin, 4 = yaxshi, 5 = oson). */
    fun review(c: Card, quality: Int, now: Long): Card {
        val q = quality.coerceIn(0, 5)
        if (q < 3) return c.copy(reps = 0, interval = 1, due = now + DAY / 2, ease = (c.ease - 0.2).coerceAtLeast(1.3))
        val interval = when (c.reps) { 0 -> 1; 1 -> 6; else -> Math.round(c.interval * c.ease).toInt().coerceAtLeast(1) }
        val ease = (c.ease + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))).coerceAtLeast(1.3)
        return c.copy(reps = c.reps + 1, interval = interval, ease = ease, due = now + interval * DAY)
    }

    fun due(cards: List<Card>, now: Long): List<Card> = cards.filter { it.due <= now }.sortedBy { it.due }
}

/** AI javobidagi maxsus teglar: [[fix: wrong => right]], [[word: word | ma'no]], [[level: B1]]. */
object TutorTags {
    data class Parsed(val clean: String, val fixes: List<Pair<String, String>>, val words: List<Pair<String, String>>, val level: Cefr?)

    private val tag = Regex("\\[\\[\\s*(fix|word|level)\\s*:\\s*([^\\]]+?)\\s*]]", RegexOption.IGNORE_CASE)

    fun parse(text: String): Parsed {
        val fixes = mutableListOf<Pair<String, String>>()
        val words = mutableListOf<Pair<String, String>>()
        var level: Cefr? = null
        tag.findAll(text).forEach { m ->
            val body = m.groupValues[2]
            when (m.groupValues[1].lowercase()) {
                "fix" -> body.split("=>", "->").map { it.trim() }.takeIf { it.size == 2 && it[0].isNotEmpty() }?.let { fixes += it[0] to it[1] }
                "word" -> body.split("|").map { it.trim() }.takeIf { it[0].isNotEmpty() }?.let { words += it[0] to it.getOrElse(1) { "" } }
                "level" -> level = Cefr.parse(body) ?: level
            }
        }
        val clean = text.replace(tag, "").replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n").trim()
        return Parsed(clean, fixes, words, level)
    }
}

/** Darsga mos tizim promptlari — foydalanuvchi darajasi, qiziqishlari va xatolariga moslashadi. */
object TutorPrompts {
    fun conversation(level: Cefr, interests: String, goal: String, recentMistakes: List<String>, name: String): String = buildString {
        append("You are Murod, a friendly personal English teacher having a spoken conversation with ")
        append(name.ifBlank { "your student" }).append(" (native language: Uzbek). Student level: ${level.title}. ")
        if (goal.isNotBlank()) append("Goal: $goal. ")
        if (interests.isNotBlank()) append("Interests: $interests. ")
        append("Rules: reply in 1-3 short sentences of natural English matched to ${level.name} (")
        append(
            when (level) {
                Cefr.A1, Cefr.A2 -> "very simple words, short present/past sentences"
                Cefr.B1, Cefr.B2 -> "everyday vocabulary, some idioms, varied tenses"
                else -> "rich vocabulary, idioms, complex structures"
            }
        )
        append("). Always end with a question to keep the conversation going. ")
        append("If the student made a mistake, add on a new line: [[fix: their wrong phrase => correct phrase]] (one tag per mistake). ")
        append("When you use a useful new word, add [[word: word | short Uzbek meaning]]. ")
        append("If the student writes in Uzbek, answer in simple English and give the Uzbek meaning in brackets.")
        if (recentMistakes.isNotEmpty()) append(" Recently the student struggled with: ${recentMistakes.take(6).joinToString("; ")} — gently practise these.")
    }

    fun lesson(level: Cefr, topic: String, interests: String, recentMistakes: List<String>): String =
        "Create a short interactive English lesson for a ${level.title} learner whose native language is Uzbek. " +
            "Topic: ${topic.ifBlank { "choose a useful topic for this level" }}. Interests: ${interests.ifBlank { "general" }}. " +
            (if (recentMistakes.isNotEmpty()) "Include practice for these recent mistakes: ${recentMistakes.take(6).joinToString("; ")}. " else "") +
            "Structure: 1) explanation (short, with Uzbek notes), 2) 6 example sentences, 3) 5 exercises with answers hidden at the end under 'Answers'. " +
            "Mark 5 key words as [[word: word | Uzbek meaning]]."

    fun assessment(level: Cefr, transcript: String): String =
        "Assess this English learner (currently marked ${level.name}) from the conversation below. " +
            "Give in Uzbek: strengths, top 3 weaknesses with examples, and a 1-week plan. " +
            "Finish with exactly one tag [[level: X]] where X is A1, A2, B1, B2, C1 or C2.\n\nCONVERSATION:\n$transcript"
}

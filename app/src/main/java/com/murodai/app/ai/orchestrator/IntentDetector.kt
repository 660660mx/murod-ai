package com.murodai.app.ai.orchestrator

enum class Intent { CHAT, CODE, TRANSLATE, SUMMARIZE, DESCRIBE }

/**
 * Yengil, qoidaga asoslangan intent aniqlovchi (LLM chaqirmaydi).
 * So'zlar bo'yicha solishtiradi ("bugun" so'zi "bug" deb hisoblanmasligi uchun).
 * Maqsad: to'g'ri tizim ko'rsatmasini tanlash. Kelajakda kichik klassifikator model bilan almashtiriladi.
 */
object IntentDetector {
    // To'liq so'z mos kelishi kerak
    private val codeExact = setOf("bug", "sql", "html", "css", "code", "class", "api", "json", "xml", "regex")
    // So'z shu qo'shimcha bilan boshlansa yetarli (o'zbekcha qo'shimchalar uchun)
    private val codePrefix = listOf("kod", "kotlin", "python", "javascript", "java", "funksiya", "function", "dastur", "kompilyats", "exception")
    private val translatePrefix = listOf("tarjima", "translat", "перевед", "перевод", "inglizcha", "ruscha", "o'zbekcha", "uzbekcha")
    private val summarizePrefix = listOf("qisqacha", "xulosa", "summar", "кратк", "umumlashtir")

    private fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}'+#]+")).filter { it.isNotEmpty() }

    fun detect(text: String): Intent {
        if ("```" in text) return Intent.CODE
        val w = words(text)
        fun anyPrefix(list: List<String>) = w.any { word -> list.any { word.startsWith(it) } }
        return when {
            anyPrefix(translatePrefix) -> Intent.TRANSLATE
            w.any { it in codeExact } || anyPrefix(codePrefix) -> Intent.CODE
            anyPrefix(summarizePrefix) -> Intent.SUMMARIZE
            else -> Intent.CHAT
        }
    }

    fun systemPromptFor(intent: Intent, base: String): String = base + "\n" + when (intent) {
        Intent.CHAT -> "Foydalanuvchi qaysi tilda yozsa, o'sha tilda aniq va qisqa javob ber."
        Intent.CODE -> "Sen tajribali dasturchisan. To'liq, ishlaydigan kod ber, kod bloklaridan foydalan, qisqa izohla."
        Intent.TRANSLATE -> "Sen professional tarjimonsan. Faqat tarjimani ber, ma'noni saqla."
        Intent.SUMMARIZE -> "Matnni asosiy fikrlarini saqlab, punktlar bilan qisqa xulosa qil."
        Intent.DESCRIBE -> "Senga rasm haqida avtomatik aniqlangan belgilar va rasmdagi matn beriladi. " +
            "Faqat shu ma'lumotlarga tayanib rasmni tasvirla va tushuntir; taxmin qilsang, buni ochiq ayt."
    }
}

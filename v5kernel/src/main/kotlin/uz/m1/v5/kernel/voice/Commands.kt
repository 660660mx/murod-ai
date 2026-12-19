package uz.m1.v5.kernel.voice

/** Pegasus tushunadigan niyatlar. */
enum class Intent {
    // Ilova
    HOME, BACK, OPEN_LAB, OPEN_CLICK_TEST, OPEN_PARALLAX, OPEN_PEGASUS,
    HAND_ON, HAND_OFF, DIAG_SHOW, DIAG_HIDE, RECENTER,
    // Suhbat
    TIME, DATE, HELP, WHO, REPEAT, STOP,
    // Yozish
    DICTATE_START, DICTATE_STOP, TYPE, CLEAR, ENTER,
    // Ovoz
    VOLUME_UP, VOLUME_DOWN, MUTE,
    // Brauzer (M3)
    OPEN_BROWSER, SEARCH, OPEN_SITE, SCROLL_DOWN, SCROLL_UP, CLICK, NEW_TAB, CLOSE_TAB,
    PAUSE, PLAY, SEEK_FORWARD, SEEK_BACK, NEXT, PREVIOUS, FULLSCREEN,
    // O'yinlar va do'stlar (M4+)
    GAMES, OPEN_GAME, FRIENDS, INVITE,
    // Taxta o'yinlari (M6)
    UNDO, RESTART, RESIGN, HINT,
    UNKNOWN,
}

/**
 * @param text qo'shimcha qiymat: qidiruv so'zi, yoziladigan matn, sayt yoki o'yin nomi, do'st ismi.
 * @param number son (soniya, foiz, qadam), bo'lsa.
 * @param confidence 0..1: 1 = hamma kalit so'z aniq topildi.
 */
data class Command(
    val intent: Intent,
    val text: String = "",
    val number: Int? = null,
    val confidence: Float = 1f,
    val heard: String = "",
    /** Gapda tilga olingan sayt manzili (masalan "YouTube'da qidir"), bo'lsa. */
    val site: String? = null,
)

/**
 * Erkin o'zbekcha gapdan buyruqni ajratadi. Qoidalar: har guruhdan kamida bitta so'z bo'lishi kerak
 * (masalan {ovoz} va {ko'tar, oshir, bal}); "none" so'zlari bo'lsa qoida tushib qoladi.
 * So'zlar qo'shimcha bilan ham, kichik tanib olish xatosi bilan ham mos keladi ([UzText.match]).
 * Bir nechta qoida mos kelsa: ko'proq guruhli (aniqroq) qoida yutadi.
 */
class CommandParser {
    private enum class Slot { NONE, REST, SITE, GAME }

    private class Rule(
        val intent: Intent,
        val groups: List<List<String>>,
        val none: List<String> = emptyList(),
        val slot: Slot = Slot.NONE,
        val priority: Int = 0,
    )

    private fun r(intent: Intent, vararg groups: String, none: String = "", slot: Slot = Slot.NONE, priority: Int = 0) =
        Rule(intent, groups.map { g -> g.split('|') }, none.split('|').filter { it.isNotEmpty() }, slot, priority)

    val wakeWords = listOf("pegasus", "pegas", "pegasu", "pegasis", "pegaz", "jarvis")

    val sites = linkedMapOf(
        "youtube" to "https://m.youtube.com", "yutub" to "https://m.youtube.com", "yutuб" to "https://m.youtube.com",
        "instagram" to "https://www.instagram.com", "instagramm" to "https://www.instagram.com", "insta" to "https://www.instagram.com",
        "google" to "https://www.google.com", "gugl" to "https://www.google.com",
        "telegram" to "https://web.telegram.org", "wikipedia" to "https://uz.wikipedia.org", "vikipediya" to "https://uz.wikipedia.org",
        "kun.uz" to "https://kun.uz", "kunuz" to "https://kun.uz", "daryo" to "https://daryo.uz",
        "facebook" to "https://m.facebook.com", "feysbuk" to "https://m.facebook.com", "tiktok" to "https://www.tiktok.com",
        "xarita" to "https://www.openstreetmap.org", "karta" to "https://www.openstreetmap.org",
        "musiqa" to "https://music.youtube.com", "spotify" to "https://open.spotify.com",
    )

    val games = linkedMapOf(
        "shaxmat" to "shaxmat", "shahmat" to "shaxmat", "shashka" to "shashka", "tennis" to "tennis",
        "futbol" to "futbol", "konter" to "konter", "kounter" to "konter", "mashina" to "mashina", "poyga" to "mashina",
        "bolalar" to "bolalar", "matematika" to "matematika", "mushuk" to "mushuk",
    )

    private val rules = listOf(
        r(Intent.HOME, "bosh|asosiy", "sahifa|menyu|ekran"),
        r(Intent.HOME, "=uyga"),
        r(Intent.BACK, "orqaga|ortga|qayt", none = "soniya|sekund|o'tkaz|aylantir|sur|video|qo'shiq|takrorla|=qaytar|=qaytargin"),
        r(Intent.OPEN_LAB, "laborator"),
        r(Intent.OPEN_LAB, "kuzatuv", "och|ko'rsat|boshla"),
        r(Intent.OPEN_CLICK_TEST, "bosish", "sinov|test|mashq"),
        r(Intent.OPEN_PARALLAX, "deraza|parallaks"),
        r(Intent.OPEN_PEGASUS, "buyruq", "ro'yxat|och|ko'rsat"),
        r(Intent.HAND_ON, "qo'l|qol", "yoq|boshla|ishga", none = "o'chir|to'xtat"),
        r(Intent.HAND_OFF, "qo'l|qol", "o'chir|to'xtat|kerakmas"),
        r(Intent.DIAG_SHOW, "diagnostika", "ko'rsat|och|yoq"),
        r(Intent.DIAG_HIDE, "diagnostika", "yashir|yop|o'chir|olib"),
        r(Intent.RECENTER, "markaz"),
        r(Intent.TIME, "soat", "necha|qancha|bo'ldi"),
        r(Intent.TIME, "=vaqt"),
        r(Intent.DATE, "sana"),
        r(Intent.DATE, "bugun", "nechanchi|qaysi|kun"),
        r(Intent.HELP, "nima|nimalar", "qila|bilasan|qilasan"),
        r(Intent.HELP, "yordam"),
        r(Intent.WHO, "kim", "=san|=siz|=sen|=bo'lasan"),
        r(Intent.WHO, "isming"),
        r(Intent.REPEAT, "qaytar|takrorla", none = "video|qo'shiq|soniya"),
        r(Intent.STOP, "rahmat|=bas|=jim|=to'xta|=tamom|=yetadi"),
        r(Intent.DICTATE_START, "diktovka|aytib", none = "to'xtat|tugat|o'chir"),
        r(Intent.DICTATE_START, "yozib", "=ol|=olgin"),
        r(Intent.DICTATE_START, "yozish", "boshla"),
        r(Intent.DICTATE_STOP, "diktovka|yozish|yozib", "to'xtat|tugat|bo'ldi"),
        r(Intent.CLEAR, "tozala"),
        r(Intent.CLEAR, "o'chir", "matn|hammasi|yozuv|yozgan"),
        r(Intent.ENTER, "yubor|jo'nat"),
        r(Intent.TYPE, "=yoz|=yozgin|=yozing|=deb", slot = Slot.REST, priority = -1),
        r(Intent.VOLUME_UP, "ovoz|tovush", "bal|ko'tar|oshir|kuchaytir|qattiq"),
        r(Intent.VOLUME_DOWN, "ovoz|tovush", "past|pasay|kamay|sekin|tushir"),
        r(Intent.MUTE, "ovozsiz|tovushsiz"),
        r(Intent.MUTE, "ovoz|tovush", "o'chir|yop"),
        r(Intent.OPEN_BROWSER, "brauzer|internet"),
        r(Intent.SEARCH, "qidir|izla|topib|=top", slot = Slot.REST),
        r(Intent.OPEN_SITE, "och|kir|ko'rsat|=ochgin|=oching", slot = Slot.SITE),
        r(Intent.SCROLL_DOWN, "pastga|=past|tushir", none = "ovoz|tovush"),
        r(Intent.SCROLL_UP, "tepaga|yuqoriga|=tepa", none = "ovoz|tovush"),
        r(Intent.CLICK, "=bos|=bosgin|=bosing|tanla", slot = Slot.REST),
        r(Intent.NEW_TAB, "yangi", "oyna|varaq|sahifa"),
        r(Intent.CLOSE_TAB, "oyna|varaq|sahifa", "yop"),
        r(Intent.PAUSE, "pauza|=to'xtat|to'xtatib"),
        r(Intent.PLAY, "davom|ijro|qo'y|=boshla", none = "o'yin|yozish"),
        r(Intent.SEEK_FORWARD, "oldinga", none = "keyingi"),
        r(Intent.SEEK_BACK, "orqaga|ortga", "soniya|sekund|o'tkaz|aylantir|sur"),
        r(Intent.NEXT, "keyingi"),
        r(Intent.PREVIOUS, "oldingi|avvalgi"),
        r(Intent.FULLSCREEN, "to'liq|katta", "ekran"),
        r(Intent.GAMES, "o'yin", none = "chaqir|taklif"),
        r(Intent.OPEN_GAME, "och|o'yna|boshla|kir|=o'ynaymiz", slot = Slot.GAME),
        r(Intent.FRIENDS, "do'st|=dost", none = "chaqir|taklif"),
        r(Intent.INVITE, "chaqir|taklif", slot = Slot.REST),
        r(Intent.UNDO, "yurish|xato", "qaytar|bekor|orqaga|ortga"),
        r(Intent.RESTART, "qaytadan|yangidan|boshidan", "boshla|o'yna|o'yin"),
        r(Intent.RESTART, "yangi", "o'yin|partiya", none = "oyna|varaq|sahifa"),
        r(Intent.RESIGN, "taslim"),
        r(Intent.HINT, "maslahat"),
        r(Intent.HINT, "qanday|qaysi", "yuray|yurish|yursam"),
    )

    /** Har bir buyruq so'zlari: qolgan so'zlardan matn ajratilganda tashlab yuboriladi. */
    private val fillers = setOf("iltimos", "menga", "uchun", "va", "yana", "endi", "hozir", "bir", "deb", "ni", "da", "ga")

    fun stripWake(tokens: List<String>): Pair<Boolean, List<String>> {
        val i = tokens.indexOfFirst { t -> wakeWords.any { UzText.match(t, it) > 0 } }
        if (i < 0 || i > 2) return false to tokens
        return true to tokens.drop(i + 1)
    }

    fun parse(heard: String): Command {
        val (_, tokens) = stripWake(UzText.tokens(heard))
        if (tokens.isEmpty()) return Command(Intent.UNKNOWN, heard = heard, confidence = 0f)
        val siteHit = findIn(tokens, sites.keys)
        val gameHit = findIn(tokens, games.keys)

        var best: Rule? = null
        var bestScore = -1f
        var bestUsed: Set<Int> = emptySet()
        var bestExact = true
        for (rule in rules) {
            if (rule.none.any { n -> tokens.any { UzText.match(it, n) > 0 } }) continue
            if (rule.slot == Slot.SITE && siteHit == null) continue
            if (rule.slot == Slot.GAME && gameHit == null) continue
            val used = HashSet<Int>()
            var exact = true
            var ok = true
            for (g in rule.groups) {
                var hit = -1
                var q = 0
                for ((i, t) in tokens.withIndex()) {
                    if (i in used) continue
                    val m = g.maxOf { UzText.match(t, it) }
                    if (m > q) { q = m; hit = i; if (m == 2) break }
                }
                if (hit < 0) { ok = false; break }
                used += hit
                if (q < 2) exact = false
            }
            if (!ok) continue
            val score = rule.groups.size * 10f + rule.priority + (if (exact) 1f else 0f) +
                (if (rule.slot == Slot.SITE || rule.slot == Slot.GAME) 5f else 0f)
            if (score > bestScore) { best = rule; bestScore = score; bestUsed = used; bestExact = exact }
        }
        if (best == null && siteHit != null) {
            val url = sites.getValue(siteHit.second)
            return Command(Intent.OPEN_SITE, url, null, 0.9f, heard, url)
        }
        val rule = best ?: return Command(Intent.UNKNOWN, heard = heard, confidence = 0f)
        val stems = rule.groups.flatten()
        val rest = tokens.filterIndexed { i, t ->
            i !in bestUsed && t !in fillers && i != siteHit?.first &&
                stems.none { UzText.match(t, it) == 2 }
        }
        val text = when (rule.slot) {
            Slot.SITE -> sites.getValue(siteHit!!.second)
            Slot.GAME -> games.getValue(gameHit!!.second)
            Slot.REST -> rest.joinToString(" ").let { cleanSuffix(it, rule.intent) }
            Slot.NONE -> ""
        }
        if (rule.slot == Slot.REST && text.isBlank() && rule.intent != Intent.SEARCH) {
            return Command(Intent.UNKNOWN, heard = heard, confidence = 0f)
        }
        return Command(rule.intent, text, UzText.number(tokens), if (bestExact) 1f else 0.75f, heard,
            siteHit?.let { sites.getValue(it.second) })
    }

    /** "mushukni" → "mushuk": qidiruv va bosish matnidan tushum qo'shimchasini olib tashlash. */
    private fun cleanSuffix(s: String, intent: Intent): String {
        if (intent == Intent.TYPE) return s
        return s.split(' ').joinToString(" ") { w ->
            when {
                w.length > 4 && w.endsWith("ni") -> w.dropLast(2)
                w.length > 4 && w.endsWith("ga") -> w.dropLast(2)
                else -> w
            }
        }
    }

    private fun findIn(tokens: List<String>, keys: Collection<String>): Pair<Int, String>? {
        for ((i, t) in tokens.withIndex()) for (k in keys) if (UzText.match(t, k) > 0) return i to k
        return null
    }
}

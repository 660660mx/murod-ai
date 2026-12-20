package uz.m1.v5.kernel.voice.uvi

import uz.m1.v5.kernel.voice.UzText

/** Hozirgi holat: qaysi buyruqlar mantiqan to'g'ri keladi. */
data class Ctx(
    val inApp: Boolean = true,
    val accessibility: Boolean = false,
    val cursorOn: Boolean = false,
    val labelsOn: Boolean = false,
)

/** Gapdan topilgan nomzod buyruq. */
data class Candidate(
    val def: CommandDef,
    val score: Float,
    /** O'zgaruvchan qism (ilova nomi, matn, joy...) — xom matn. */
    val slotText: String = "",
    /** Slot tanilgan qiymati (ilova paketi, sayt manzili, o'yin kaliti), bo'lsa. */
    val slotValue: String? = null,
    val number: Int? = null,
    val phrase: String = "",
)

/**
 * Erkin gapni katalog bilan solishtiradi va eng yaqin buyruqlarni baholaydi.
 *
 * Har buyruqning har bir aytilish namunasi so'zma-so'z solishtiriladi: so'z o'xshashligi
 * ([Fold.similarity]) va sinonimlar hisobga olinadi; ko'p buyruqlarda uchraydigan so'zlar
 * ("och", "qil") kamroq, kam uchraydiganlari ("budilnik", "skrinshot") ko'proq og'irlikka ega.
 * Ortiqcha so'zlar ballni biroz kamaytiradi. "{}" o'rniga qolgan so'zlar slotga tushadi.
 */
class Matcher(
    defs: List<CommandDef>,
    /** Ilova nomi → paket (platforma beradi). */
    var apps: Map<String, String> = emptyMap(),
    var sites: Map<String, String> = emptyMap(),
    var games: Map<String, String> = emptyMap(),
    var contacts: Map<String, String> = emptyMap(),
) {
    private class Phrase(val raw: String, val words: List<String>, val slotAt: Int)
    private class Entry(val def: CommandDef, val phrases: List<Phrase>)

    private var entries: List<Entry> = emptyList()
    private var weight: Map<String, Float> = emptyMap()
    private val learned = HashMap<String, MutableList<String>>()

    init { setDefs(defs) }

    fun setDefs(defs: List<CommandDef>) {
        entries = defs.filter { it.enabled }.map { d -> Entry(d, (d.phrases + (learned[d.id] ?: emptyList())).map(::phrase)) }
        // So'z og'irligi: nechta buyruqda uchrashiga teskari (IDF ga o'xshash).
        val df = HashMap<String, Int>()
        for (e in entries) e.phrases.flatMap { it.words }.map(Fold::key).toSet().forEach { df.merge(it, 1, Int::plus) }
        val n = entries.size.coerceAtLeast(1).toFloat()
        weight = df.mapValues { (_, c) -> (1f + kotlin.math.ln(n / c)).coerceIn(0.6f, 4f) }
    }

    /** O'rganilgan ibora: tasdiqlangan taklifdan yoki foydalanuvchi o'rgatganidan. */
    fun learn(defId: String, phrase: String, all: List<CommandDef>) {
        val list = learned.getOrPut(defId) { ArrayList() }
        if (list.none { it == phrase }) list += phrase
        setDefs(all)
    }

    fun learnedPhrases(): Map<String, List<String>> = learned
    fun loadLearned(m: Map<String, List<String>>, all: List<CommandDef>) {
        learned.clear(); m.forEach { (k, v) -> learned[k] = v.toMutableList() }; setDefs(all)
    }

    private fun phrase(raw: String): Phrase {
        val toks = UzText.tokens(raw.replace("{}", " SLOTX "))
        val at = toks.indexOf("slotx")
        val words = toks.filter { it != "slotx" && it !in FILLERS }
        return Phrase(raw, words, if (at < 0) -1 else at)
    }

    fun rank(heard: String, ctx: Ctx = Ctx(), limit: Int = 5): List<Candidate> {
        val tokens = UzText.tokens(heard).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val number = UzText.number(tokens)
        val out = ArrayList<Candidate>()
        for (e in entries) {
            var best: Candidate? = null
            for (p in e.phrases) {
                val c = score(e.def, p, tokens, number, ctx) ?: continue
                if (best == null || c.score > best.score) best = c
            }
            if (best != null && best.score > 0.2f) out += best
        }
        // Bir xil amal turli toifada bo'lsa (masalan "{} ni bos" ilovada va tizimda) — eng mosi qoladi.
        return out.sortedByDescending { it.score }.distinctBy { it.def.id }.take(limit)
    }

    private fun score(d: CommandDef, p: Phrase, tokens: List<String>, number: Int?, ctx: Ctx): Candidate? {
        if (p.words.isEmpty() && p.slotAt < 0) return null
        val used = BooleanArray(tokens.size)
        var sum = 0f; var wsum = 0f
        for (w in p.words) {
            val wt = weight[Fold.key(w)] ?: 1f
            var bestSim = 0f; var bestI = -1
            for ((i, t) in tokens.withIndex()) {
                if (used[i]) continue
                val s = sim(t, w)
                if (s > bestSim) { bestSim = s; bestI = i }
            }
            if (bestSim >= 0.62f && bestI >= 0) { used[bestI] = true; sum += bestSim * wt } else bestSim = 0f
            wsum += wt
        }
        // Qolgan so'zlar: slotga yoki ortiqcha.
        val rest = tokens.filterIndexed { i, t -> !used[i] && t !in FILLERS }
        val numberTokens = rest.filter { isNumberWord(it) }
        var slotText = ""
        var slotValue: String? = null
        var slotFactor = 1f
        val hasSlot = p.slotAt >= 0
        if (hasSlot) {
            slotText = cleanSlot(rest, d.slot)
            when (d.slot) {
                Slot.APP -> { val m = bestEntity(slotText, apps); slotValue = m?.second; slotFactor = if (m == null) 0.55f else 0.75f + 0.25f * m.first }
                Slot.SITE -> { val m = bestEntity(slotText, sites); slotValue = m?.second; slotFactor = if (m == null) 0.3f else 0.75f + 0.25f * m.first }
                Slot.GAME -> { val m = bestEntity(slotText, games); slotValue = m?.second; slotFactor = if (m == null) 0.3f else 0.75f + 0.25f * m.first }
                Slot.CONTACT -> { val m = bestEntity(slotText, contacts); slotValue = m?.second; slotFactor = if (slotText.isBlank()) 0.4f else if (m == null) 0.8f else 1f }
                Slot.NUMBER -> slotFactor = if (number != null) 1f else 0.5f
                Slot.EXPR -> slotFactor = if (slotText.any { it.isDigit() } || rest.any { isNumberWord(it) }) 1f else 0.3f
                else -> slotFactor = if (slotText.isBlank()) 0.45f else 1f
            }
        }
        val wordScore = if (wsum == 0f) 0.85f else sum / wsum
        // Slotsiz iborada ortiqcha so'zlar (sonlar bundan mustasno) ballni kamaytiradi.
        val extra = if (hasSlot) 0 else (rest.size - numberTokens.size)
        val extraFactor = (1f - 0.12f * extra).coerceAtLeast(0.5f)
        var s = wordScore * slotFactor * extraFactor
        // Aniq (slotsiz) buyruq bir xil darajada mos kelsa, u umumiy "{} ni och" dan ustun.
        if (hasSlot) s *= 0.97f
        if (d.slot == Slot.SITE && !ctx.inApp) s *= 0.9f
        if (d.slot == Slot.APP && ctx.inApp && slotValue != null && bestEntity(slotText, sites) != null) s *= 0.9f
        // Holatga moslik.
        if (Need.IN_APP in d.needs && !ctx.inApp) s *= 0.55f
        if (d.action.startsWith("sys.cursor") || d.action.startsWith("sys.labels") || d.action == "sys.grid.show") {
            if (!ctx.cursorOn && !ctx.labelsOn && d.action != "sys.cursor.show" && d.action != "sys.labels.show" && d.action != "sys.grid.show") s *= 0.7f
        }
        if (d.action == "sys.labels.pick" && !ctx.labelsOn) s *= 0.6f
        if (d.action.startsWith("sys.screen.") || d.action.startsWith("sys.nav.")) {
            if (ctx.inApp && (d.action == "sys.screen.click" || d.action == "sys.screen.type")) s *= 0.8f
            if (!ctx.inApp && (d.action == "CLICK" || d.action == "TYPE")) s *= 0.8f
        }
        if (!ctx.inApp && (d.action == "CLICK" || d.action == "TYPE" || d.action == "SCROLL_DOWN" || d.action == "SCROLL_UP")) s *= 0.75f
        return Candidate(d, s.coerceIn(0f, 1f), slotText, slotValue, number, p.raw)
    }

    private fun sim(token: String, word: String): Float {
        var best = Fold.similarity(token, word)
        if (best >= 0.999f) return 1f
        val syn = SYN[Fold.key(word)] ?: return best
        for (s in syn) { val v = Fold.similarity(token, s) * 0.97f; if (v > best) best = v }
        return best
    }

    private fun cleanSlot(rest: List<String>, slot: Slot): String {
        val t = rest.joinToString(" ")
        if (slot == Slot.TEXT || slot == Slot.EXPR) return t
        // Nomlardan tushum/jo'nalish qo'shimchasini olib tashlash: "telegramni" → "telegram".
        return rest.joinToString(" ") { w ->
            when {
                w.length > 4 && (w.endsWith("ni") || w.endsWith("ga") || w.endsWith("da")) -> w.dropLast(2)
                w.length > 5 && w.endsWith("dan") -> w.dropLast(3)
                else -> w
            }
        }
    }

    /** Matnga eng yaqin nom: (o'xshashlik, qiymat). Ko'p so'zli nomlar ham. */
    fun bestEntity(text: String, map: Map<String, String>): Pair<Float, String>? {
        if (text.isBlank() || map.isEmpty()) return null
        val q = UzText.normalize(text)
        var best = 0f; var value: String? = null
        for ((name, v) in map) {
            val n = UzText.normalize(name)
            val s = if (n == q) 1f else {
                val a = Fold.similarity(q.replace(" ", ""), n.replace(" ", ""))
                // Gapdagi har so'z nomning biror so'ziga mos kelsa ham.
                val qt = q.split(' '); val nt = n.split(' ')
                val b = nt.map { w -> qt.maxOf { Fold.similarity(it, w) } }.average().toFloat()
                maxOf(a, b * 0.95f)
            }
            if (s > best) { best = s; value = v }
        }
        return if (best >= 0.72f && value != null) best to value else null
    }

    private fun isNumberWord(t: String) = t.all { it.isDigit() } || UzText.number(listOf(t)) != null

    companion object {
        val FILLERS = setOf(
            "iltimos", "menga", "uchun", "va", "yana", "endi", "hozir", "bir", "deb", "ni", "da", "ga",
            "pegasus", "pegas", "jarvis", "please", "пожалуйста", "pozhaluysta", "qani", "shu", "ham", "mana",
            "qilib", "ber", "bering", "bergin", "chi", "ku", "-chi", "ok", "qil", "qiling", "qilgin", "qilsang", "edi",
        )

        /** Ma'nodosh so'zlar: biri aytilsa, ikkinchisi bilan yozilgan buyruq ham tanilsin. */
        private val GROUPS = listOf(
            listOf("och", "ochib", "kir", "ishga", "tushir", "boshla", "ko'rsat", "otkroy", "open", "zapusti"),
            listOf("yop", "yopib", "chiq", "zakroy", "close"),
            listOf("yoq", "yondir", "vklyuchi", "turn", "enable"),
            listOf("o'chir", "o'chirib", "vyklyuchi", "disable", "off"),
            listOf("ko'tar", "oshir", "balandlat", "kuchaytir", "ko'paytir", "baland", "gromche", "up"),
            listOf("pasaytir", "kamaytir", "tushir", "past", "sekin", "tishe", "down"),
            listOf("qidir", "izla", "top", "nayd", "search", "find"),
            listOf("bos", "bosgin", "bosing", "tanla", "klik", "nazhmi", "click", "tap"),
            listOf("yoz", "yozgin", "yozing", "napishi", "type", "write"),
            listOf("o'yin", "o'yna", "igra", "game", "play"),
            listOf("rasm", "surat", "foto", "photo"),
            listOf("ovoz", "tovush", "zvuk", "gromkost", "volume", "sound"),
            listOf("ekran", "displey", "ekranni", "screen"),
            listOf("telefon", "smartfon", "phone"),
            listOf("xabar", "sms", "soobshcheniye", "message"),
            listOf("qo'ng'iroq", "zvonok", "tel", "call", "pozvoni"),
            listOf("chiroq", "fonar", "fonarik", "yoritgich", "flashlight"),
            listOf("sozlama", "nastroyka", "settings", "sozlamalar"),
            listOf("budilnik", "signal", "uyg'ot", "alarm"),
            listOf("eslat", "eslatma", "napomni", "remind"),
            listOf("tepaga", "yuqoriga", "tepa", "yuqori", "vverx"),
            listOf("pastga", "past", "vniz"),
            listOf("chapga", "chap", "vlevo", "left"),
            listOf("o'ngga", "o'ng", "vpravo", "right"),
            listOf("orqaga", "ortga", "nazad", "back"),
            listOf("rahmat", "spasibo", "thanks"),
            listOf("musiqa", "qo'shiq", "muzika", "music", "song"),
            listOf("yo'l", "marshrut", "route", "navigatsiya"),
            listOf("qayerda", "qayer", "gde", "where"),
        )
        private val SYN: Map<String, List<String>> = HashMap<String, List<String>>().also { m ->
            for (g in GROUPS) for (w in g) m[Fold.key(UzText.normalize(w))] = g.map { UzText.normalize(it) }.filter { it != w }
        }
    }
}

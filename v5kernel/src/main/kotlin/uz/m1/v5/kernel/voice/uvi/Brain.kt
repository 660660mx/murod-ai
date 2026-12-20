package uz.m1.v5.kernel.voice.uvi

import uz.m1.v5.kernel.voice.UzText

/** Pegasus qarori: nima qilish kerak. */
sealed class Decision {
    /** Buyruqni bajarish. [learned] — shu gap o'rganildi (javobda aytish mumkin). */
    data class Run(val c: Candidate, val learned: Boolean = false) : Decision()
    /** Savol: variantlardan birini tanlash yoki tasdiqlash. */
    data class Ask(val text: String, val options: List<Candidate>) : Decision()
    data class Say(val text: String) : Decision()
    /** Foydalanuvchi buyrug'i: bir nechta gap ketma-ket bajariladi. */
    data class Macro(val title: String, val steps: List<String>) : Decision()
}

/**
 * Pegasus "miyasi": gap → qaror. Tushunmasa "tushunmadim" deb qo'ymaydi, eng yaqin buyruqlarni
 * taklif qiladi ("Shuni demoqchimisiz?"). Tasdiqlangan taklifdan o'rganadi: keyingi safar shu gap
 * so'ramasdan bajariladi. Yangi buyruqni ovoz bilan o'rgatish mumkin.
 */
class Brain(builtins: List<CommandDef> = Catalog.builtins) {
    private val base = builtins
    val userDefs = ArrayList<CommandDef>()
    val matcher = Matcher(builtins)
    var ctx = Ctx()

    /** Tushunilmagan gaplar (o'rganish uchun ro'yxat): gap → necha marta. */
    val unknown = LinkedHashMap<String, Int>()
    /** Oxirgi o'rganilgan (unutish uchun): (buyruq id, ibora). */
    private val learnLog = ArrayList<Pair<String, String>>()
    var onChanged: (() -> Unit)? = null

    private sealed class Pending(val at: Long) {
        class Suggest(at: Long, val heard: String, val options: List<Candidate>) : Pending(at)
        class Risky(at: Long, val c: Candidate, val heard: String, val learnOnYes: Boolean) : Pending(at)
        class TeachName(at: Long) : Pending(at)
        class TeachAction(at: Long, val name: String) : Pending(at)
    }
    private var pending: Pending? = null
    /** Oxirgi tushunilmagan/rad etilgan gap: keyingi muvaffaqiyatli buyruq unga bog'lanishi mumkin. */
    private var missed: Pair<String, Long>? = null

    val all: List<CommandDef> get() = base + userDefs
    val waiting get() = pending != null

    fun hear(heardRaw: String, now: Long): Decision {
        val heard = heardRaw.trim()
        val tokens = UzText.tokens(heard).filter { it !in WAKE }
        if (tokens.isEmpty()) return Decision.Say("Eshitaman.")
        val text = tokens.joinToString(" ")
        val p = pending?.takeIf { now - it.at < PENDING_MS }
        pending = null
        when (p) {
            is Pending.Suggest -> answer(tokens, p.options.size)?.let { pick ->
                if (pick < 0) { missed = p.heard to now; return Decision.Say("Mayli. Boshqacha aytib ko'ring yoki \"buyruqlar ro'yxati\" deng.") }
                val c = p.options[pick]
                learn(c, p.heard)
                return gate(c, p.heard, learned = true)
            }
            is Pending.Risky -> answer(tokens, 1)?.let { pick ->
                return if (pick < 0) Decision.Say("Bekor qilindi.")
                else { if (p.learnOnYes) learn(p.c, p.heard); Decision.Run(p.c, p.learnOnYes) }
            }
            is Pending.TeachName -> {
                if (isCancel(tokens)) return Decision.Say("Bekor qilindi.")
                pending = Pending.TeachAction(now, text)
                return Decision.Say("\"$text\" desangiz nima qilay? Buyruqni ayting, masalan \"YouTube och\".")
            }
            is Pending.TeachAction -> {
                if (isCancel(tokens)) return Decision.Say("Bekor qilindi.")
                val top = matcher.rank(text, ctx).firstOrNull()
                if (top == null || top.score < 0.55f || top.def.action.startsWith("peg.")) {
                    pending = Pending.TeachAction(now, p.name)
                    return Decision.Say("Bu buyruqni tanimadim. Boshqacha ayting yoki \"bekor qil\" deng.")
                }
                addUser(p.name, listOf(text), "${top.def.title}${if (top.slotText.isNotBlank()) ": " + top.slotText else ""}")
                return Decision.Say("O'rgandim: \"${p.name}\" desangiz — ${top.def.title.lowercase()}${if (top.slotText.isNotBlank()) " (${top.slotText})" else ""}.")
            }
            null -> Unit
        }

        val ranked = matcher.rank(text, ctx)
        val top = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        if (top != null) when (top.def.action) {
            "peg.teach" -> if (top.score >= EXEC) { pending = Pending.TeachName(now); return Decision.Say("Yangi buyruq. Uni qanday so'z bilan chaqirasiz?") }
            "peg.forget" -> if (top.score >= EXEC) return Decision.Say(forgetLast())
            "peg.count" -> if (top.score >= EXEC) return Decision.Say("Men ${all.size} ta buyruqni bilaman, ${userDefs.size} tasini siz o'rgatgansiz, ${matcher.learnedPhrases().values.sumOf { it.size }} ta iborani o'zim o'rgandim.")
            "peg.cancel" -> if (top.score >= EXEC) return Decision.Say("Mayli.")
        }
        val sameAction = second != null && second.def.action == top?.def?.action
        // Aniq ibora (slotsiz, deyarli to'liq mos) umumiy "{} ni och" turidagi buyruqdan ustun.
        val exactBeatsGeneric = top != null && second != null && top.score >= 0.95f && top.def.slot == Slot.NONE && second.def.slot != Slot.NONE
        if (top != null && top.score >= EXEC && (second == null || top.score - second.score >= MARGIN || sameAction || exactBeatsGeneric)) {
            // Avvalgi tushunilmagan gap shu buyruqqa yaqin bo'lgan bo'lsa — uni ham o'rganamiz.
            val learnedNow = learnFromMiss(top, now)
            missed = null
            return gate(top, text, learnedNow)
        }
        val options = ranked.filter { it.score >= SUGGEST_MIN && top != null && it.score >= top.score - 0.22f }.take(3)
        if (options.isNotEmpty()) {
            pending = Pending.Suggest(now, text, options)
            return Decision.Ask(question(options), options)
        }
        // Hech narsa yaqin emas: baribir eng yaqin ikkitasini aytamiz, quruq "tushunmadim" emas.
        unknown.merge(text, 1, Int::plus)
        while (unknown.size > 100) unknown.remove(unknown.keys.first())
        missed = text to now
        onChanged?.invoke()
        val weak = ranked.take(2).filter { it.score >= 0.25f }
        return if (weak.isNotEmpty()) {
            pending = Pending.Suggest(now, text, weak)
            Decision.Ask("Aniq tushunmadim. Balki: " + weak.joinToString(" yoki ") { "\"${it.def.title.lowercase()}\"" } + "?", weak)
        } else Decision.Say("Bu gapni hali bilmayman. \"Yangi buyruq\" deb meni o'rgatishingiz mumkin.")
    }

    /** Xavfli buyruq bo'lsa avval so'rash; foydalanuvchi buyrug'i bo'lsa ketma-ket bajarish. */
    private fun gate(c: Candidate, heard: String, learned: Boolean): Decision {
        if (c.def.action == "macro") return Decision.Macro(c.def.title, c.def.arg.split(';').map { it.trim() }.filter { it.isNotEmpty() })
        if (c.def.confirm) {
            pending = Pending.Risky(System.currentTimeMillis(), c, heard, false)
            val what = c.def.title + (if (c.slotText.isNotBlank()) ": ${c.slotText}" else "")
            return Decision.Ask("$what. Bajaraymi?", listOf(c))
        }
        return Decision.Run(c, learned)
    }

    private fun question(o: List<Candidate>): String = if (o.size == 1) {
        val c = o[0]
        "Shuni demoqchimisiz: \"${c.def.title.lowercase()}${if (c.slotText.isNotBlank()) " — " + c.slotText else ""}\"?"
    } else "Qaysi birini nazarda tutdingiz: " + o.mapIndexed { i, c ->
        "${i + 1}) ${c.def.title.lowercase()}${if (c.slotText.isNotBlank()) " — " + c.slotText else ""}"
    }.joinToString(", ") + "?"

    /** @return −1 = yo'q/bekor, 0.. = tanlangan variant, null = bu javob emas (yangi gap). */
    private fun answer(t: List<String>, n: Int): Int? {
        val s = t.joinToString(" ")
        if (isCancel(t) || t.any { it in NO }) return -1
        ORDINALS.forEachIndexed { i, words -> if (i < n && t.any { tok -> words.any { w -> tok.startsWith(w) } }) return i }
        UzText.number(t)?.let { if (it in 1..n && t.size <= 2) return it - 1 }
        if (t.any { it in YES } || s in YES_PHRASES) return 0
        return null
    }

    private fun isCancel(t: List<String>) = t.any { it == "bekor" || it == "otmena" || it == "cancel" } || t.joinToString(" ") in setOf("kerakmas", "kerak emas")

    /** Tasdiqlangan gapni shu buyruqning yangi iborasi sifatida saqlash (slot so'zlari "{}" bo'ladi). */
    private fun learn(c: Candidate, heard: String) {
        var phrase = UzText.normalize(heard)
        if (c.slotText.isNotBlank()) {
            val slotTokens = UzText.tokens(c.slotText).toSet()
            val toks = UzText.tokens(phrase)
            val out = ArrayList<String>()
            var placed = false
            for (tok in toks) {
                val isSlot = slotTokens.any { st -> tok.startsWith(st) || st.startsWith(tok) }
                if (isSlot) { if (!placed) { out += "{}"; placed = true } } else out += tok
            }
            phrase = out.joinToString(" ")
        }
        if (phrase.isBlank() || phrase == "{}") return
        matcher.learn(c.def.id, phrase, all)
        learnLog += c.def.id to phrase
        unknown.remove(UzText.normalize(heard))
        onChanged?.invoke()
    }

    private fun learnFromMiss(top: Candidate, now: Long): Boolean {
        val (prev, at) = missed ?: return false
        if (now - at > 20_000) return false
        // Avvalgi gap shu buyruqni nomzodlar ichida ko'rgan bo'lsa (sal yaqin) — bog'laymiz.
        val again = matcher.rank(prev, ctx, 5).firstOrNull { it.def.id == top.def.id } ?: return false
        if (again.score < 0.3f) return false
        learn(top.copy(slotText = again.slotText), prev)
        return true
    }

    private fun forgetLast(): String {
        val (id, phrase) = learnLog.removeLastOrNull() ?: return "Hali hech narsa o'rganmadim."
        val m = matcher.learnedPhrases().mapValues { (k, v) -> if (k == id) v - phrase else v }
        matcher.loadLearned(m, all)
        onChanged?.invoke()
        return "Unutdim: \"$phrase\"."
    }

    // ---------- Foydalanuvchi buyruqlari ----------

    fun addUser(name: String, steps: List<String>, title: String = name): CommandDef {
        val id = "UVI-USER-%04d".format((userDefs.maxOfOrNull { it.id.takeLast(4).toIntOrNull() ?: 0 } ?: 0) + 1)
        val d = CommandDef(id, "macro", name, "mening", listOf(name), arg = steps.joinToString(";"), user = true)
        userDefs += d
        matcher.setDefs(all)
        onChanged?.invoke()
        return d
    }

    fun updateUser(d: CommandDef) {
        val i = userDefs.indexOfFirst { it.id == d.id }
        if (i >= 0) userDefs[i] = d.copy(version = d.version + 1) else userDefs += d
        matcher.setDefs(all); onChanged?.invoke()
    }

    fun removeUser(id: String) { userDefs.removeAll { it.id == id }; matcher.setDefs(all); onChanged?.invoke() }

    /** Ichki buyruqni o'chirib qo'yish/yoqish (foydalanuvchi sozlamasi). */
    val disabled = HashSet<String>()
    fun setEnabled(id: String, on: Boolean) {
        if (on) disabled -= id else disabled += id
        matcher.setDefs(all.map { if (it.id in disabled) it.copy(enabled = false) else it })
        onChanged?.invoke()
    }

    /** Saqlangan holatni tiklash. */
    fun restore(user: List<CommandDef>, learned: Map<String, List<String>>, off: Set<String>, unk: Map<String, Int>) {
        userDefs.clear(); userDefs += user
        disabled.clear(); disabled += off
        unknown.clear(); unknown.putAll(unk)
        matcher.loadLearned(learned, all.map { if (it.id in disabled) it.copy(enabled = false) else it })
    }

    companion object {
        const val EXEC = 0.8f
        const val MARGIN = 0.07f
        const val SUGGEST_MIN = 0.42f
        const val PENDING_MS = 15_000L
        private val WAKE = setOf("pegasus", "pegas", "pegasu", "pegasis", "pegaz", "jarvis")
        private val YES = setOf("ha", "xa", "haa", "xaa", "albatta", "to'g'ri", "togri", "shuni", "xuddi", "mayli", "ok", "okey", "da", "yes", "aha", "ага", "aga", "bajar", "qil", "ishla")
        private val YES_PHRASES = setOf("ha shuni", "xa shuni", "ha to'g'ri", "shu", "o'sha")
        private val NO = setOf("yo'q", "yoq", "yo'qe", "net", "no", "emas", "boshqa", "noto'g'ri")
        private val ORDINALS = listOf(
            listOf("birinchi", "birinchis", "первы", "first", "bittasi"),
            listOf("ikkinchi", "второ", "second"),
            listOf("uchinchi", "трет", "tretiy", "third"),
        )
    }
}

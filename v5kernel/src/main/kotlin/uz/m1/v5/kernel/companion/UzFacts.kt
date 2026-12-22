package uz.m1.v5.kernel.companion

import uz.m1.v5.kernel.voice.UzText

/**
 * Suhbat matnidan odam haqidagi ma'lumotlarni ajratish (o'zbekcha, lotin; tanib olgich kirillda yozsa ham).
 * "ismim Alisher", "Toshkentda yashayman", "25 yoshdaman", "futbolni yaxshi ko'raman",
 * "sevimli taomim palov", "eslab qol, ertaga imtihonim bor" ...
 */
object UzFacts {
    data class Fact(val key: String, val value: String)

    private val STOP = setOf(
        "nima", "nimaga", "kim", "qanday", "qaysi", "qayer", "qayerda", "qayerdan", "necha", "qachon", "men", "sen", "siz", "u", "biz",
        "ha", "xa", "yo'q", "yoq", "emas", "bor", "edi", "ham", "esa", "va", "bilan", "deb", "bo'ladi", "boladi", "aytmayman", "salom",
        "assalomu", "alaykum", "rahmat", "mayli", "xop", "xo'p", "kerak", "bilmayman", "bilmadim", "o'zim", "mening", "meni", "menga",
        "sizga", "uy", "oila", "ism", "ismim", "aka", "opa", "uka", "ustoz", "yaxshi", "zo'r", "zor", "albatta", "to'g'ri", "togri",
        "nimadir", "hech", "narsa", "pegasus", "eshitaman", "aytaman", "keyin", "shunchaki", "ok", "okey",
    )

    private val NOT_PLACES = setOf("qayer", "uy", "ish", "oila", "maktab", "bozor", "do'kon", "universitet", "institut", "bog'cha", "kasal", "zavod", "ishxona", "dars")

    private val MONTHS = listOf("yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentyabr", "oktyabr", "noyabr", "dekabr")

    private val PROFESSIONS = setOf(
        "o'qituvchi", "shifokor", "vrach", "doktor", "dasturchi", "programmist", "haydovchi", "muhandis", "injener", "quruvchi", "sotuvchi",
        "oshpaz", "tadbirkor", "biznesmen", "hamshira", "rassom", "sportchi", "futbolchi", "dizayner", "menejer", "buxgalter", "hisobchi",
        "advokat", "huquqshunos", "militsioner", "politsiyachi", "harbiy", "fermer", "dehqon", "usta", "sartarosh", "tikuvchi", "jurnalist",
        "aktyor", "xonanda", "qo'shiqchi", "bloger", "nafaqaxo'r", "pensioner", "talaba", "o'quvchi", "tarjimon", "kuryer", "elektrik",
        "santexnik", "farmatsevt", "stomatolog", "ofitsiant", "kassir", "operator", "uchuvchi", "kapitan", "olim", "domla",
    )

    private val PETS = mapOf(
        "mushugim" to "mushuk", "mushukim" to "mushuk", "itim" to "it", "kuchugim" to "kuchuk", "qushim" to "qush", "to'tim" to "to'ti",
        "to'tiqushim" to "to'tiqush", "baliqlarim" to "baliqlar", "baliqim" to "baliq", "quyonim" to "quyon", "toshbaqam" to "toshbaqa",
        "hamsterim" to "hamster", "otim" to "ot",
    )

    private val FAMILY = mapOf(
        "o'g'lim" to "o'g'il", "qizim" to "qiz", "akam" to "aka", "opam" to "opa", "ukam" to "uka", "singlim" to "singil",
        "xotinim" to "turmush o'rtoq", "erim" to "turmush o'rtoq", "onam" to "ona", "oyim" to "ona", "otam" to "ota", "dadam" to "ota",
        "buvim" to "buvi", "bobom" to "bobo", "nevaram" to "nevara",
    )

    val MOODS: List<Pair<String, Regex>> = listOf(
        "sick" to Regex("\\b(kasalman|betobman|mazam yo'q|mazam yoq|boshim og'ri|tishim og'ri|qornim og'ri|shamolladim|shamollaganman|isitmam)"),
        "tired" to Regex("\\b(charchadim|charchaganman|charchab qoldim|horg'inman|horgʻinman|toliqdim|uyqum kel)"),
        "sad" to Regex("\\b(xafaman|xafa bo'ldim|kayfiyatim yomon|kayfiyatim yo'q|ma'yusman|g'amginman|yig'lagim|yolg'izman)"),
        "bored" to Regex("\\b(zerikdim|zerikyapman|zerikarli)"),
        "angry" to Regex("\\b(jahlim chiq|asabiyman|g'azab|achchig'im)"),
        "hungry" to Regex("\\b(ochman|qornim och|ochqadim)"),
        "happy" to Regex("\\b(xursandman|baxtliman|kayfiyatim (?:zo'r|yaxshi|a'lo|ajoyib)|quvonchliman|juda yaxshiman|zo'rman)"),
    )

    /** Birinchi harf katta: "o'tkir" → "O'tkir". */
    fun cap(s: String): String = s.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }

    private val TITLES = setOf("aka", "opa", "uka", "ustoz", "domla", "xonim", "janob", "singlim", "akam", "opajon", "akajon", "bobo", "buvi", "amaki", "xola", "tog'a", "amma", "hoji", "mulla")

    /** Murojaat: ism katta harfda, "aka", "opa", "ustoz" kabi so'zlar kichik: "ali aka" → "Ali aka". */
    fun capCall(s: String): String = s.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { w ->
        if (w.lowercase() in TITLES) w.lowercase() else w.replaceFirstChar { it.uppercaseChar() }
    }

    fun norm(s: String) = UzText.normalize(s)

    /** Ism ajratish. [asked] — hozirgina ismi so'ralgan (qisqa javob ham ism hisoblanadi). */
    fun name(text: String, asked: Boolean = false): String? {
        val t = norm(text)
        if (mood(t) != null) return null
        Regex("\\bismim (?:esa )?([a-z'][a-z']+)(?: ([a-z'][a-z']+))?").find(t)?.let { m ->
            val first = m.groupValues[1]
            if (first !in STOP && first != "emas") {
                val last = m.groupValues[2]
                return cap(if (isSurname(last)) "$first $last" else first)
            }
        }
        Regex("\\bmeni ([a-z'][a-z']+) (?:deb chaqirishadi|deyishadi|deb atashadi)").find(t)?.let { m ->
            val n = m.groupValues[1]; if (n !in STOP) return cap(n)
        }
        Regex("\\bmen ([a-z'][a-z']{2,}?)(?:man|men)\\b").find(t)?.let { m ->
            val n = m.groupValues[1]
            val short = t.split(' ').size <= 4
            if (n !in STOP && n !in PROFESSIONS && looksLikeName(n) && (asked || (short && Regex("^(?:salom )?men ").containsMatchIn(t)))) return cap(n)
        }
        if (asked && !isQuestion(t)) {
            val tok = t.split(' ').filter { it.isNotEmpty() && it !in STOP && it != "men" }
            if (tok.size in 1..2 && t.split(' ').size <= 4) {
                var n = tok[0]
                if ((n.endsWith("man") || n.endsWith("men")) && n.length >= 7) n = n.dropLast(3)
                if (looksLikeName(n)) return cap(if (tok.size == 2 && isSurname(tok[1])) "$n ${tok[1]}" else n)
            }
        }
        return null
    }

    private fun isSurname(w: String) = w.length >= 4 && listOf("ov", "ova", "ev", "eva", "yev", "yeva", "iy", "zoda").any { w.endsWith(it) }
    private fun looksLikeName(w: String) = w.length in 2..20 && w.all { it.isLetter() || it == '\'' } && w !in STOP &&
        NOT_NAME_ENDINGS.none { w.endsWith(it) }

    private val NOT_NAME_ENDINGS = listOf("dim", "ding", "yapman", "yapti", "moqda", "aman", "gan", "kan", "qan", "san", "siz", "lik", "liq", "mi", "ishdi", "adi")

    /** Hamma ma'lumotlar (ismdan tashqari). [asked] — oldin so'ralgan kalit (qisqa javobni to'g'ri tushunish uchun). */
    fun extract(text: String, asked: String? = null): List<Fact> {
        val t = norm(text)
        val tok = t.split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<Fact>()
        val question = isQuestion(t)

        // Yosh
        if (!question) {
            val i = tok.indexOfFirst { it.startsWith("yosh") && it != "yoshim" && it != "yoshligimda" && it != "yoshlar" }
            val n = when {
                i > 0 -> UzText.number(tok.subList(maxOf(0, i - 3), i))
                else -> Regex("\\byoshim (\\S+(?: \\S+)?)").find(t)?.let { UzText.number(it.groupValues[1].split(' ')) }
            } ?: if (asked == "age") UzText.number(tok) else null
            if (n != null && n in 2..110) out += Fact("age", n.toString())
        }

        // Yashash joyi va qayerdan
        Regex("\\b([a-z'][a-z']+?)(?:da|de) (?:yashayman|turaman|istiqomat qilaman|yashaymiz|turamiz)\\b").find(t)?.let { m ->
            val c = m.groupValues[1]; if (c !in STOP && c != "uy" && c != "qayer") out += Fact("city", cap(c))
        }
        Regex("\\b([a-z'][a-z']+?)(?:liman|likman|danman|danmen|lik man|dan man)\\b").find(t)?.let { m ->
            val c = m.groupValues[1]
            if (c !in STOP && c !in NOT_PLACES && c.length >= 3 && !question) out += Fact("from", cap(c))
        }
        Regex("\\b([a-z'][a-z']+) shahri(?:da|dan)\\b").find(t)?.let { m -> if (!question) out += Fact("city", cap(m.groupValues[1])) }

        // Kasb va ish joyi
        Regex("(?:^|\\b)(?:men )?((?:[a-z']+ )?[a-z']+) bo'lib ishlayman").find(t)?.let { m ->
            out += Fact("job", m.groupValues[1].removePrefix("men ").trim())
        }
        Regex("\\bkasbim (?:esa )?([a-z' ]+)").find(t)?.let { m ->
            val v = m.groupValues[1].split(' ').filter { it.isNotEmpty() }.take(3).joinToString(" ").removeSuffix(" bo'ladi")
            if (v.isNotEmpty() && !question) out += Fact("job", v)
        }
        Regex("\\b([a-z'][a-z']+?)(?:da|de) ishlayman\\b").find(t)?.let { m ->
            val w = m.groupValues[1]; if (w !in STOP && w != "qayer" && w != "uy") out += Fact("work", w)
        }
        for (w in tok) {
            val stem = when { w.endsWith("man") -> w.dropLast(3); w.endsWith("men") -> w.dropLast(3); else -> null } ?: continue
            if (stem in PROFESSIONS && !question) {
                if (stem == "talaba" || stem == "o'quvchi") out += Fact("study", stem) else out += Fact("job", stem)
            }
        }

        // O'qish
        Regex("\\b([a-z'][a-z']+?)(?:da|de) o'qiyman\\b").find(t)?.let { m ->
            val w = m.groupValues[1]; if (w !in STOP && w != "qayer") out += Fact("study", w)
        }
        Regex("\\b(\\d{1,2})(?: )?(?:sinf|sinfda|sinfdaman|sinfman)\\b").find(t)?.let { m ->
            val g = m.groupValues[1].toInt(); if (g in 1..11 && !question) out += Fact("grade", g.toString())
        }

        // Yaxshi ko'rish / yoqtirmaslik
        val dislike = Regex("^(?:men |menga )?(.+?) (?:yoqtirmayman|yaxshi ko'rmayman|yomon ko'raman|yoqmaydi|ko'rolmayman)\\b").find(t)
        if (dislike != null && !question) {
            thing(dislike.groupValues[1])?.let { out += Fact("dislike", it) }
        } else {
            Regex("^(?:men |menga )?(.+?) (?:juda |ham |eng )?(?:yaxshi ko'raman|yoqtiraman|sevaman|yoqadi|juda yoqadi)\\b").find(t)?.let { m ->
                if (!question) thing(m.groupValues[1])?.let { out += Fact("like", it) }
            }
            Regex("\\b(?:qiziqishim|hobbim|xobbim|sevimli mashg'ulotim) (?:esa )?([a-z' ]+)").find(t)?.let { m ->
                if (!question) thing(m.groupValues[1])?.let { out += Fact("like", it) }
            }
        }
        Regex("\\bsevimli ([a-z']+?)(?:im|m) (?:esa )?([a-z0-9' ]+)").find(t)?.let { m ->
            val cat = favCat(m.groupValues[1])
            val v = m.groupValues[2].split(' ').filter { it.isNotEmpty() && it !in setOf("edi", "bo'ladi", "hisoblanadi") }.take(4).joinToString(" ")
            if (!question && v.isNotEmpty() && v.split(' ').first() !in STOP) out += Fact("fav:$cat", v)
        }

        // Oila va uy hayvonlari
        Regex("\\b(\\S+(?: \\S+)?) (?:ta )?(?:farzand|bola)(?:im|larim|m) bor").find(t)?.let { m ->
            UzText.number(m.groupValues[1].split(' '))?.let { n -> out += Fact("kids", n.toString()) }
        }
        if (Regex("\\b(uylanganman|turmush qurganman|turmushga chiqqanman|oilaliman|uyliman)").containsMatchIn(t) && !question) out += Fact("married", "ha")
        Regex("\\b(o'g'lim|qizim|akam|opam|ukam|singlim|xotinim|erim|onam|oyim|otam|dadam|buvim|bobom|nevaram)(?:ning)? ismi ([a-z']+)").find(t)?.let { m ->
            if (m.groupValues[2] !in STOP) out += Fact("family:${FAMILY[m.groupValues[1]]}", cap(m.groupValues[2]))
        }
        if (out.none { it.key.startsWith("family:") }) {
            Regex("\\b(o'g'lim|qizim|akam|opam|ukam|singlim|nevaram)(?:lar)?(?: ham)? bor\\b").find(t)?.let { m ->
                if (!question) out += Fact("family:${FAMILY[m.groupValues[1]]}", "bor")
            }
        }
        for ((k, v) in PETS) if (Regex("\\b$k(?: ham)? bor\\b").containsMatchIn(t) && !question) out += Fact("pet", v)

        // Tug'ilgan kun
        val bd = Regex("\\btug'ilgan kunim (\\d{1,2}) ([a-z]+)").find(t)
            ?: Regex("\\b(\\d{1,2}) ([a-z]+?)(?:da|de) tug'ilganman").find(t)
        if (bd != null && !question) {
            val d = bd.groupValues[1].toInt(); val mon = MONTHS.indexOfFirst { bd.groupValues[2].startsWith(it) }
            if (d in 1..31 && mon >= 0) out += Fact("birthday", "$d-${MONTHS[mon]}")
        }
        Regex("\\b(19\\d\\d|20[0-2]\\d)(?: yil| yilda)? tug'ilganman").find(t)?.let { out += Fact("born", it.groupValues[1]) }

        // Qisqa javob: oldin so'ralgan narsa.
        if (asked != null && out.none { it.key == asked || (asked == "job" && it.key == "study") } && !question) {
            val clean = tok.filter { it != "men" && it != "menga" && it != "esa" }.map { stripSelf(it) }
            if (clean.size in 1..5 && !decline(t)) {
                val v = clean.joinToString(" ")
                when (asked) {
                    "city" -> out += Fact("city", cap(clean.first().removeSuffix("da").removeSuffix("dan")))
                    "job" -> out += Fact("job", v.removeSuffix(" bo'lib ishlayman"))
                    "like" -> thing(v)?.let { out += Fact("like", it) }
                    "birthday" -> Unit
                    else -> if (asked.startsWith("fav:")) out += Fact(asked, v)
                }
            }
        }
        return out.distinct()
    }

    /** Mavzu iborasini tozalash: "futbolni" → "futbol", "kitob o'qishni" → "kitob o'qish". */
    private fun thing(s: String): String? {
        val w = s.split(' ').filter { it.isNotEmpty() && it !in setOf("men", "menga", "juda", "ham", "eng", "ko'proq", "esa", "uchun") }.toMutableList()
        if (w.isEmpty() || w.size > 5) return null
        if (w.size == 1 && w[0] in setOf("seni", "sizni", "uni", "ularni", "meni", "sen", "siz")) return null
        val last = w.last()
        w[w.size - 1] = when {
            last.endsWith("ni") && last.length > 3 -> last.dropLast(2)
            else -> last
        }
        val v = w.joinToString(" ")
        if (w.any { it in setOf("nima", "nimani", "kim", "kimni", "qaysi", "nimalar", "nimalarni") }) return null
        return v.ifEmpty { null }
    }

    private fun favCat(w: String): String = when {
        w.endsWith("i") && w.length > 3 -> w      // "kiyimi"? kam uchraydi
        else -> w
    }

    /** "o'qituvchiman" → "o'qituvchi". */
    private fun stripSelf(w: String) = if ((w.endsWith("man") || w.endsWith("men")) && w.length >= 6) w.dropLast(3) else w

    fun isQuestion(t: String): Boolean {
        val n = norm(t)
        return Regex("\\b(nima|nimani|nimalar|kim|kimni|qanday|qaysi|qayer|qayerda|qayerdan|necha|nechta|qachon|nechanchi)\\b").containsMatchIn(n) ||
            Regex("(mi|mikan|misan|misiz|manmi)$").containsMatchIn(n) || t.trim().endsWith("?")
    }

    fun decline(t: String) = Regex("\\b(aytmayman|aytgim kelmaydi|kerak emas|keyin|muhim emas|shart emas|bilmayman|bilmadim|sir|o'tkazib yubor)\\b").containsMatchIn(norm(t))

    /** Ha / yo'q / noaniq (null). */
    fun yesNo(text: String): Boolean? {
        val t = norm(text)
        if (Regex("\\b(yo'q|yoq|yo'g'e|emas|emasman|kerak emas|xato|noto'g'ri|notogri|adashding|adashdingiz|saqlama|rozi emasman|istamayman|xohlamayman|aslo)\\b").containsMatchIn(t)) return false
        if (Regex("^(ha|xa|ha ha|haa|albatta|to'g'ri|togri|xuddi|mayli|roziman|bo'pti|bopti|saqla|ok|okey|xo'p|xop|men|menman|shunday|aynan|bilasiz|topding|topdingiz)\\b").containsMatchIn(t) ||
            Regex("\\b(ha men|o'zim|o'shaman|xuddi o'zi|to'g'ri topding|roziman|saqlay qol|saqlab qo'y)\\b").containsMatchIn(t)) return true
        return null
    }

    fun mood(text: String): String? {
        val t = norm(text)
        if (Regex("\\b(yaxshi emas|zo'r emas)").containsMatchIn(t)) return "sad"
        return MOODS.firstOrNull { it.second.containsMatchIn(t) }?.first
    }

    /** "eslab qol, ertaga imtihonim bor" → ("ertaga imtihonim bor", +1 kun). */
    fun remember(text: String): Pair<String, Int>? {
        val t = norm(text)
        val m = Regex("\\b(?:eslab qol(?:gin|ing|asan|ish)?|esingda tut|unutma|yodda tut)\\b(?: ki)?(.*)").find(t) ?: return null
        val body = m.groupValues[1].trim().ifEmpty { return null }
        val days = when {
            Regex("\\bindinga\\b").containsMatchIn(body) -> 2
            Regex("\\bertaga\\b").containsMatchIn(body) -> 1
            Regex("\\b(keyingi|kelasi) hafta").containsMatchIn(body) -> 7
            Regex("\\bbugun\\b").containsMatchIn(body) -> 0
            else -> -1
        }
        return body to days
    }

    /** Eslab qolinganini so'rash: qaysi ma'lumot so'ralyapti. "all" — hammasi. */
    fun recall(text: String): String? {
        val t = norm(text)
        return when {
            Regex("\\b(men haqimda|meni haqimda|haqimda) (nima|nimalar|nimani)|\\bnimalarni (bilasan|bilasiz|eslab qolding|eslab qoldingiz)|nimani eslab qolding|men haqimda gapir").containsMatchIn(t) -> "all"
            Regex("\\b(ismim nima|ismimni bilasan|ismimni eslaysan|men kimman|meni taniysan|meni tanidingmi|meni taniysizmi|kimligimni bilasan|men kim ekanman)").containsMatchIn(t) -> "name"
            Regex("\\b(necha yosh(?:da)?man|yoshim necha|yoshimni bilasan|necha yoshligimni)").containsMatchIn(t) -> "age"
            Regex("\\b(qayerda yashayman|qayerdanman|qaysi shahar(?:da|dan)man|qayerda turaman|qayerlikman)").containsMatchIn(t) -> "city"
            Regex("\\b(kasbim nima|nima ish qilaman|qayerda ishlayman|ishim nima|kimman kasbim)").containsMatchIn(t) -> "job"
            Regex("\\b(qayerda o'qiyman|nechanchi sinf)").containsMatchIn(t) -> "study"
            Regex("\\b(nimani yaxshi ko'raman|nima yoqadi menga|menga nima yoqadi|nimalarni yoqtiraman|nimani yoqtiraman|nimalarni yaxshi ko'raman)").containsMatchIn(t) -> "like"
            Regex("\\btug'ilgan kunim qachon").containsMatchIn(t) -> "birthday"
            else -> Regex("\\bsevimli ([a-z']+?)(?:im|m) (?:nima|qaysi|kim)").find(t)?.let { "fav:${favCat(it.groupValues[1])}" }
        }
    }

    /** "yoshimni unut" → "age". "meni unut" → "all". */
    fun forget(text: String): String? {
        val t = norm(text)
        if (Regex("\\b(meni unut|meni o'chir|ma'lumotlarimni o'chir|men haqimdagi(?: hamma narsani| ma'lumotlarni)? o'chir|yuzimni unut|hammasini unut|men haqimda hamma narsani unut)").containsMatchIn(t)) return "all"
        val m = Regex("\\b([a-z']+?)(?:imni|mni|ini) (?:unut|o'chir)").find(t) ?: return null
        return when (m.groupValues[1]) {
            "yosh" -> "age"; "shahr", "shahar", "manzil" -> "city"; "kasb" -> "job"; "ish", "ishxona" -> "work"; "maktab", "o'qish" -> "study"
            "tug'ilgan kun" -> "birthday"; "kayfiyat" -> "mood"; "eslatma" -> "notes"
            else -> if (t.contains("tug'ilgan kunimni")) "birthday" else null
        }
    }

    /** "menga Alisher aka deb murojaat qil" → "Alisher aka". */
    fun call(text: String): String? {
        val t = norm(text)
        val m = Regex("\\b(?:menga|meni) (.{2,30}?) deb (?:murojaat qil|chaqir|ayt|gapir|atang|chaqiring)").find(t) ?: return null
        return capCall(m.groupValues[1])
    }

    /** "ismim Ali emas, Vali" / "ismimni Vali deb o'zgartir". */
    fun rename(text: String): String? {
        val t = norm(text)
        Regex("\\bismimni ([a-z']+)(?:ga| deb) o'zgartir").find(t)?.let { return cap(it.groupValues[1]) }
        Regex("\\bismim ([a-z']+) emas (?:mening ismim |ismim )?([a-z']+)").find(t)?.let { return cap(it.groupValues[2]) }
        Regex("\\b(?:mening )?ismim aslida ([a-z']+)").find(t)?.let { return cap(it.groupValues[1]) }
        return null
    }

    /** Noto'g'ri tanildi: "men Alisher emasman", "bu men emas", "adashding". */
    fun wrongPerson(text: String): Boolean = Regex("\\b(men [a-z']+ emasman|bu men emas|men u emasman|adashding|adashdingiz|xato tanding|noto'g'ri tanding|boshqa odamman|meni boshqasi bilan)").containsMatchIn(norm(text))

    fun whoKnown(text: String) = Regex("\\b(kimlarni taniysan|nechta odam(?:ni)? taniysan|kimni taniysan|kimlarni bilasan|qancha odamni taniysan)").containsMatchIn(norm(text))

    fun monthName(i: Int) = MONTHS[i]
}

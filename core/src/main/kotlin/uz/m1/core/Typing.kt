package uz.m1.core

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min

/** Klaviatura tugmasi; o'lchovlar piksel. */
class Key(val label: String, val value: String, val left: Float, val top: Float, val right: Float, val bottom: Float, val kind: Kind = Kind.LETTER) {
    enum class Kind { LETTER, SHIFT, DELETE, SPACE, ENTER, DIGITS, LANGUAGE, VOICE, CLOSE, WORD }
    val cx get() = (left + right) / 2
    val cy get() = (top + bottom) / 2
    val w get() = right - left
    val h get() = bottom - top
}

/**
 * Yozish yordamchisi: bosilgan joy ikki tugma orasiga tushsa, so'zga mos harfni tanlaydi, so'zni davom ettiradi
 * va bir harfi adashgan so'zni to'g'rilab taklif qiladi. Hammasi telefonda, internetsiz.
 */
class Typing(words: List<String>, learned: Map<String, Int> = emptyMap()) {
    private val rank = LinkedHashMap<String, Float>()
    private val own = HashMap(learned)
    init { words.forEachIndexed { i, w -> rank.putIfAbsent(w, 1f / (i + 8)) } }

    private fun weight(w: String) = (rank[w] ?: 0f) + (own[w] ?: 0) * .02f
    private fun all() = (rank.keys + own.keys)
    private var cache = ""; private var next: Map<Char, Float> = emptyMap()

    /** [prefix] dan keyin keladigan harflar ehtimoli. */
    private fun following(prefix: String): Map<Char, Float> {
        if (prefix == cache && next.isNotEmpty()) return next
        val m = HashMap<Char, Float>(); var sum = 0f
        for (w in all()) if (w.length > prefix.length && w.startsWith(prefix)) { val p = weight(w); m.merge(w[prefix.length], p, Float::plus); sum += p }
        cache = prefix; next = if (sum > 0) m.mapValues { it.value / sum } else emptyMap()
        return next
    }

    /** ([x], [y]) ga mos tugma. [current] — hozir yonib turgan tugma: chegarada tanlov miltillamasin. */
    fun pick(x: Float, y: Float, keys: List<Key>, prefix: String = "", current: Key? = null): Key? {
        if (keys.isEmpty()) return null
        val p = if (prefix.isEmpty()) emptyMap() else following(prefix.lowercase())
        var best: Key? = null; var low = 9f
        for (k in keys) {
            // Keng tugmada (bo'sh joy) markaz emas, chet muhim.
            val dx = maxOf(0f, abs(x - k.cx) - maxOf(0f, (k.w - k.h * .8f) / 2)) / (min(k.w, k.h * .8f)); val dy = abs(y - k.cy) / k.h
            if (dx > .95f || dy > .95f) continue
            var d = dx * dx + dy * dy
            if (k.kind == Key.Kind.LETTER && p.isNotEmpty() && k.value.length <= 2) d -= .20f * (ln((p[k.value.lowercase()[0]] ?: 0f) + .004f) + 5.5f) / 5.5f
            if (k === current || current != null && k.label == current.label) d -= .07f
            if (d < low) { low = d; best = k }
        }
        return best
    }

    /**
     * Bo'sh joy bosilganda avtomatik tuzatish: so'z lug'atda yo'q, unga bitta xato (harf ortiq, kam, almashgan yoki
     * qo'shni ikki harf joyi almashgan) uzoqlikdagi ancha ishonchli so'z bor bo'lsa — o'sha so'z. Aks holda null.
     * Qisqa so'zlar, raqamlar va bosh harfli nomlarga tegilmaydi.
     */
    fun correct(typed: String): String? {
        val q = typed.lowercase(); if (q.length < 3 || q.any { !it.isLetter() && it !in "ʻ‘’'" } || typed[0].isUpperCase() && typed.length > 1 && typed[1].isUpperCase()) return null
        if (q in rank || q in own) return null
        var best: String? = null; var top = 0f; var second = 0f
        for (w in all()) { if (abs(w.length - q.length) > 1) continue; if (edits(q, w) != 1) continue; val v = weight(w); if (v > top) { second = top; top = v; best = w } else if (v > second) second = v }
        if (best == null || second > top * .8f) return null
        return if (typed[0].isUpperCase()) best.replaceFirstChar { it.uppercase() } else best
    }

    /** Uchtagacha taklif: davomi yoki tuzatilgani. */
    fun suggest(prefix: String, n: Int = 3): List<String> {
        if (prefix.isBlank()) return emptyList()
        val q = prefix.lowercase(); val out = ArrayList<Pair<String, Float>>()
        for (w in all()) {
            if (w == q) continue
            if (w.startsWith(q)) out += w to weight(w) * (1f + .5f / (w.length - q.length + 1))
            else if (q.length >= 3 && abs(w.length - q.length) <= 1) { val e = edits(q, w); if (e == 1 || e == 2 && q.length >= 6) out += w to weight(w) * if (e == 1) .35f else .10f }
        }
        val known = q in rank || q in own
        val list = out.sortedByDescending { it.second }.map { it.first }.distinct().take(if (known) n else n)
        val up = prefix[0].isUpperCase()
        return list.map { if (up) it.replaceFirstChar { c -> c.uppercase() } else it }
    }

    /** So'z qaysi tugmalardan o'tadi: `oʻ` va `gʻ` — bitta tugma. */
    private fun trail(w: String, at: Map<String, Key>): List<Key>? {
        val out = ArrayList<Key>(); var i = 0
        while (i < w.length) {
            val two = if (i + 1 < w.length) at[w.substring(i, i + 2)] else null
            val k = two ?: at[w[i].toString()] ?: return null
            if (out.lastOrNull() !== k) out += k
            i += if (two != null) 2 else 1
        }
        return out
    }
    private fun even(p: List<Pair<Float, Float>>, n: Int): List<Pair<Float, Float>> {
        val len = FloatArray(p.size); for (i in 1 until p.size) len[i] = len[i - 1] + kotlin.math.hypot(p[i].first - p[i - 1].first, p[i].second - p[i - 1].second)
        val all = len.last(); if (all < 1e-3f) return List(n) { p[0] }
        var k = 0
        return List(n) { i -> val d = all * i / (n - 1); while (k < p.size - 2 && len[k + 1] < d) k++; val u = ((d - len[k]) / (len[k + 1] - len[k]).coerceAtLeast(1e-4f)).coerceIn(0f, 1f); lerp(p[k].first, p[k + 1].first, u) to lerp(p[k].second, p[k + 1].second, u) }
    }

    /**
     * Surib yozish: barmoqlarni chimchilab harflar ustidan bir harakatda o'tiladi va butun so'z yoziladi.
     * [path] — ko'rsatkich yo'li. Eng mos uchta so'z qaytadi, birinchisi yoziladi.
     */
    fun swipe(path: List<Pair<Float, Float>>, keys: List<Key>, n: Int = 3): List<String> {
        if (path.size < 3) return emptyList()
        val letters = keys.filter { it.kind == Key.Kind.LETTER }; val at = letters.associateBy { it.value.lowercase() }; val unit = letters.minOf { it.w }
        fun far(k: Key, p: Pair<Float, Float>) = kotlin.math.hypot((k.cx - p.first) / unit, (k.cy - p.second) / (k.h))
        val mine = even(path, 40); val out = ArrayList<Pair<String, Float>>()
        for (w in all()) {
            if (w.length < 2) continue
            val t = trail(w, at) ?: continue
            if (t.size < 2 || far(t.first(), path.first()) > 1.25f || far(t.last(), path.last()) > 1.25f) continue
            val ideal = even(t.map { it.cx to it.cy }, 40); var sum = 0f
            for (i in mine.indices) { val e = if (i == 0 || i == 39) 2f else 1f; sum += e * kotlin.math.hypot((mine[i].first - ideal[i].first) / unit, (mine[i].second - ideal[i].second) / unit) }
            val cost = sum / 42 - .030f * ln(weight(w) * 1000 + 1)
            if (cost < .95f) out += w to cost
        }
        return out.sortedBy { it.second }.map { it.first }.take(n)
    }

    /** Yozilgan so'z eslab qolinadi; qaytgani saqlanadi. */
    fun learn(word: String): Map<String, Int> {
        val w = word.lowercase().trim()
        if (w.length in 2..24 && w.all { it.isLetter() || it == 'ʻ' || it == '’' }) {
            own.merge(w, 1, Int::plus); cache = ""; next = emptyMap()
            if (own.size > 600) own.entries.filter { it.value == 1 && it.key != w }.take(120).forEach { own.remove(it.key) }
        }
        return own
    }

    companion object {
        /** Harf qo'shish, tushirish, almashtirish va qo'shni ikki harfni almashtirish. */
        fun edits(a: String, b: String): Int {
            if (abs(a.length - b.length) > 2) return 9
            var p2 = IntArray(b.length + 1); var p = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val c = IntArray(b.length + 1); c[0] = i
                for (j in 1..b.length) {
                    c[j] = minOf(p[j] + 1, c[j - 1] + 1, p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) c[j] = min(c[j], p2[j - 2] + 1)
                }
                p2 = p; p = c
            }
            return p[b.length]
        }
        /** O'zbek so'ziga qo'shimchalar qo'shib, lug'at kengaytiriladi: kitob → kitobni, kitoblar, kitobimiz... */
        private val FULL by lazy {
            val out = LinkedHashSet(UZ); val ends = listOf("ni", "ga", "da", "dan", "ning", "lar", "i", "im", "ing", "larni", "lari", "imiz", "lik", "chi", "larga", "larda", "mi")
            val stems = UZ.filter { it.length >= 3 && it.last().isLetter() && !it.endsWith("di") && !it.endsWith("ish") && !it.endsWith("ing") && !it.endsWith("lar") && !it.endsWith("ni") && !it.endsWith("ga") && !it.endsWith("da") }
            for (e in ends) for (w in stems) { val vowel = w.last() in "aeiou"; out += if (e[0] == 'i' && vowel) w + (if (e == "i") "si" else e.drop(1)) else w + e }
            val verbs = UZ.filter { it.endsWith("ish") && it.length > 4 }.map { it.dropLast(3) }
            for (e in listOf("di", "dim", "dingiz", "aman", "asiz", "adi", "amiz", "ing", "moqda", "yapti", "yapman", "ib", "gan", "sa", "mang", "madi", "maydi")) for (v in verbs) out += v + e
            out.toList()
        }
        fun words(page: Int): List<String> = when (page) { 0 -> FULL + WEB; 1 -> FULL.map(::cyrillic); 2 -> RU; else -> EN + WEB }

        /** O'zbek lotinidan kirillga. */
        fun cyrillic(w: String): String {
            val b = StringBuilder(); var i = 0
            while (i < w.length) {
                val two = if (i + 1 < w.length) w.substring(i, i + 2) else ""
                val t = when (two) { "oʻ" -> "ў"; "gʻ" -> "ғ"; "sh" -> "ш"; "ch" -> "ч"; "yo" -> "ё"; "yu" -> "ю"; "ya" -> "я"; "ye" -> "е"; else -> null }
                if (t != null) { b.append(t); i += 2; continue }
                b.append(if (w[i] == 'e' && i == 0) 'э' else ONE[w[i]] ?: w[i]); i++
            }
            return b.toString()
        }
        private val ONE = "abdefghijklmnopqrstuvxyz’".zip("абдефгҳижклмнопқрстувхйзъ").toMap()
        private fun list(s: String) = s.trim().split(Regex("\\s+"))
        private val WEB = list("youtube google telegram instagram facebook wikipedia gmail github kun.uz daryo.uz gazeta.uz olx.uz uzum.uz mytaxi yandex tiktok whatsapp chatgpt claude maps translate drive weather www.google.com youtube.com com uz org")
        private val UZ = list("""
            va bu bilan uchun ham bir men sen u biz siz ular emas bor yoʻq kerak qanday nima kim qayerda qachon nega nimaga qancha necha qaysi hamma har hech lekin ammo yoki agar chunki shuning shu oʻsha mana ana endi hozir bugun ertaga kecha keyin oldin avval doim hamisha baʼzan tez sekin juda eng yaxshi yomon katta kichik yangi eski
            salom assalomu alaykum rahmat iltimos kechirasiz xayr mayli albatta toʻgʻri notoʻgʻri ha yoq boʻladi boʻldi boʻlsa boʻlib boʻlgan qilish qildi qiladi qilib qilgan qiling qilmoq kelish keldi keladi ketish ketdi ketadi borish bordi boradi koʻrish koʻrdi koʻrsat koʻrib koʻrsatish olish oldi oladi olib berish berdi beradi bering aytish aytdi ayting deb dedi desa bilish bilaman bilasiz bilmayman tushunish tushundim tushunmadim ishlash ishlaydi ishladi yozish yozdi yozing yozib oʻqish oʻqidi oʻqing eshitish eshitdim topish topdim toping izlash izla qidirish qidir ochish ochildi oching och yopish yoping yop boshlash boshladi boshla tugatish tugadi toʻxtat davom kutish kuting
            inson odam odamlar bola bolalar ota ona aka uka opa singil doʻst doʻstim oila uy uyda maktab universitet ish ishxona shahar qishloq koʻcha yoʻl mashina telefon kompyuter internet sayt dastur ilova brauzer video rasm surat musiqa qoʻshiq kino film oʻyin oʻyinlar yangiliklar xabar xabarlar kitob kitoblar til tili oʻzbek oʻzbekcha oʻzbekiston toshkent samarqand buxoro xorazm fargʻona andijon namangan qashqadaryo surxondaryo jizzax sirdaryo navoiy nukus rus ruscha ingliz inglizcha
            kun hafta oy yil soat daqiqa vaqt vaqti bahor yoz kuz qish dushanba seshanba chorshanba payshanba juma shanba yakshanba yanvar fevral mart aprel may iyun iyul avgust sentabr oktabr noyabr dekabr
            bir ikki uch toʻrt besh olti yetti sakkiz toʻqqiz oʻn yigirma oʻttiz ellik yuz ming million pul soʻm narx narxi arzon qimmat dollar kursi valyuta bank karta savdo bozor doʻkon sotib olish sotish ob-havo havo harorat yomgʻir qor quyosh issiq sovuq
            ovqat non suv choy palov osh taom retsept shifokor kasalxona dori sogʻliq sport futbol shaxmat terma jamoa oʻzbekiston prezident hukumat qonun huquq tarix madaniyat sanʼat fan matematika fizika kimyo biologiya geografiya dars darslik savol javob masala yechim misol test imtihon
            elektr energiya tarmoq quvvat kuchlanish tok sxema qurilma usta tuzatish oʻrnatish sozlash sozlamalar hujjat fayl yuklab yuklash yuborish yubor joʻnatish manzil raqam ism familiya parol kirish chiqish roʻyxat akkaunt hisob xizmat yordam maʼlumot maʼlumotlar haqida batafsil bepul onlayn eng mashhur zoʻr ajoyib chiroyli oson qiyin kerakli muhim mumkin mumkinmi boʻlmaydi boʻlyapti qilyapti ishlamayapti ochilmayapti qanaqa nechta nechi qayerdan qayerga menga senga unga bizga sizga ularga mening sening uning bizning sizning ularning meni seni uni bizni sizni ularni mendan undan bunda shunda bunga shunga buni shuni bundan shundan orqali boʻyicha qarab tomon ichida ustida ostida yonida orasida oldida tashqari faqat yana hali allaqachon balki ehtimol rostdan haqiqatan haqiqiy
        """)
        private val RU = list("""
            и в не на я что он с это как а то все она так его но да ты к у же вы за бы по только ее мне было вот от меня еще нет о из ему теперь когда даже ну вдруг ли если уже или ни быть был него до вас нибудь опять уж вам ведь там потом себя ничего ей может они тут где есть надо ней для мы тебя их чем была сам чтоб без будто чего раз тоже себе под будет тогда кто этот того потому этого какой совсем ним здесь этом один почти мой тем чтобы нее сейчас были куда зачем всех никогда можно при наконец два об другой хоть после над больше тот через эти нас про всего них какая много разве три эту моя впрочем хорошо свою этой перед иногда лучше чуть том нельзя такой им более всегда конечно всю между
            привет здравствуйте спасибо пожалуйста извините пока доброе утро день вечер сегодня завтра вчера время год месяц неделя час минута человек люди друг семья дом работа школа город улица дорога машина телефон компьютер интернет сайт приложение программа браузер видео фото музыка песня фильм игра игры новости сообщение книга язык русский узбекский английский перевод погода деньги цена купить продать магазин банк карта курс доллар ташкент узбекистан найти скачать открыть закрыть написать прочитать смотреть слушать бесплатно онлайн помощь вопрос ответ как сделать где находится сколько стоит почему рецепт врач здоровье спорт футбол шахматы
        """)
        private val EN = list("""
            the be to of and a in that have i it for not on with he as you do at this but his by from they we say her she or an will my one all would there their what so up out if about who get which go me when make can like time no just him know take people into year your good some could them see other than then now look only come its over think also back after use two how our work first well way even new want because any these give day most us
            hello thanks please sorry yes okay today tomorrow yesterday news weather music video movie game games play watch listen search find open close download upload free online best near price buy sell shop map maps translate english uzbek russian phone computer laptop app website browser email password login sign account settings help question answer how what where when why which car driving city country world history science math physics chemistry school university book books learn course code programming python android kotlin java software hardware battery camera photo picture image recipe food water health doctor sport football chess money bank card dollar rate email address number name love friend family home house work job office travel ticket hotel flight
        """)
    }
}

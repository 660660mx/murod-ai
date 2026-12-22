package uz.m1.v5.kernel.companion

import uz.m1.v5.kernel.voice.UzText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * Hamroh — odamni yuzi va ovozidan taniydigan, u haqida aytilganlarni eslab qoladigan suhbatdosh.
 *
 * Ilova unga uch xil kuzatuv beradi va javob matnini oladi:
 *  - [face]  — sifatli kadrdan olingan yuz belgisi (≈1–2 s da bir);
 *  - [voice] — gapning ovoz belgisi (Vosk x-vektori), [heard] dan oldin;
 *  - [heard] — tanib olingan gap.
 *
 * Tanish:  yuz belgisi tanish odamnikiga juda yaqin → ismini aytib salomlashadi;
 *          o'rtacha yaqin → "Siz Alisher akamisiz?" deb so'raydi (javob "ha" bo'lsa, yangi surat o'rganiladi);
 *          uzoq → tanishadi: ismi, murojaat shakli, so'ng saqlashga rozilik so'raladi.
 * Xotira:  ism, murojaat, yosh, shahar, kasb, o'qish, qiziqishlar, sevimli narsalar, oila, uy hayvoni,
 *          tug'ilgan kun, kayfiyat, "eslab qol" eslatmalari. Keyingi uchrashuvda shularni eslab gapiradi.
 * Hammasi telefonda. "Meni unut" — hammasi o'chadi.
 */
class Hamroh(
    val people: People,
    private val zone: ZoneId = ZoneId.systemDefault(),
    seed: Long = System.nanoTime(),
) {
    enum class Mode { CHAT, ASK_IS_IT, ASK_NAME, ASK_CALL, ASK_CONSENT, CONFIRM_FORGET }

    /** Javob: aytiladigan matn; [listen] — javobni kutamiz (mikrofon o'zi yoqiladi); [understood] — gap tushunildi. */
    class Reply(val text: String, val listen: Boolean = false, val understood: Boolean = true)

    private val rnd = Random(seed)

    /** Hozir qarshimizdagi va tanilgan (tasdiqlangan) odam. */
    var person: Person? = null; private set
    /** Saqlashga rozi bo'lmagan yoki hali tanishmagan odam uchun shu suhbatdagi vaqtinchalik xotira. */
    private var guest: Person? = null
    var mode = Mode.CHAT; private set
    private var askPerson: Person? = null
    private var pendingName = ""
    private var pendingCall = ""
    private var askedKey: String? = null
    private var unclear = 0
    private var turns = 0
    private var lastAskTurn = -10
    private val askedThisSession = HashSet<String>()

    // Joriy "iz": kamera oldidagi bir odam (yuz yo'qolsa yoki boshqa yuz kelsa — yangi iz).
    private val trackFaces = ArrayList<FloatArray>()
    private val trackVoices = ArrayList<Pair<FloatArray, Float>>()
    private val learnedThisTrack = ArrayList<FloatArray>()
    private var lastFaceAt = 0L
    private var greetedTrack = false
    private var switchStrikes = 0
    private var lastLearnAt = 0L

    /** Saqlash kerak (odamlar kitobi o'zgardi). Ilova saqlagach false qiladi. */
    var dirty = false
    /** Diagnostika: oxirgi yuz taqqoslash natijasi. */
    var lastFaceBest: String = "—"; private set
    var lastFaceDist = Float.NaN; private set
    var lastVoiceBest: String = "—"; private set
    var lastVoiceSim = Float.NaN; private set

    val talkingTo: String? get() = person?.call ?: guest?.call?.takeIf { it.isNotBlank() }
    val faceVisible get() = lastFaceAt > 0

    // ---------------- Kuzatuvlar ----------------

    /** Sifatli kadrning yuz belgisi. Tanilsa yoki notanish bo'lsa — salomlashish matni. */
    fun face(e: FloatArray, now: Long): Reply? {
        val cur = person ?: guest
        if (lastFaceAt == 0L || now - lastFaceAt > TRACK_GAP_MS) {
            // Bir oz chetga qarab qaytgan o'sha odam bo'lsa — suhbat uzilmaydi.
            if (cur == null || !cur.knowsFace || cur.faceDistance(e) >= RECOGNIZE) newTrack()
        } else if (cur != null && cur.knowsFace) {
            // Boshqa odam o'tirib oldimi?
            if (cur.faceDistance(e) > SWITCH) { if (++switchStrikes >= 2) newTrack() } else switchStrikes = 0
        }
        lastFaceAt = now
        trackFaces += e.copyOf()
        if (trackFaces.size > 12) trackFaces.removeAt(0)

        val p = person
        if (p != null) {
            val d = p.faceDistance(e)
            lastFaceBest = p.name; lastFaceDist = d
            // Tanilgan odamdan yangi burchak va yorug'likdagi suratlarni asta-sekin o'rganish.
            if (d in 0.2f..LEARN_MAX && now - lastLearnAt > 8000) {
                if (p.learnFace(e)) { learnedThisTrack += e.copyOf(); dirty = true }
                lastLearnAt = now
            }
            return null
        }
        guest?.let { g -> if (g.faces.size < 6 && g.faceDistance(e) > 0.2f) g.faces += e.copyOf() }
        if (greetedTrack || mode != Mode.CHAT) return null

        val recent = trackFaces.takeLast(3)
        val ranked = people.all.filter { it.knowsFace }
            .map { q -> q to recent.map { q.faceDistance(it) }.average().toFloat() }
            .sortedBy { it.second }
        val best = ranked.firstOrNull()
        lastFaceBest = best?.first?.name ?: "—"; lastFaceDist = best?.second ?: Float.NaN
        if (best == null) {
            return if (trackFaces.size >= 2) stranger(now) else null
        }
        val d1 = best.second
        val d2 = ranked.getOrNull(1)?.second ?: 9f
        val need = if (d1 < SURE) 1 else 2
        if (trackFaces.size < need) return null
        return when {
            d1 < RECOGNIZE && d2 - d1 >= MARGIN -> recognized(best.first, now, how = "")
            d1 < UNSURE -> { if (trackFaces.size < 3) null else askIsIt(best.first) }
            trackFaces.size >= 2 -> stranger(now)
            else -> null
        }
    }

    /** Yuz ko'rinib turibdi (sifati tanishga yetmasa ham): odam hali shu yerda, suhbat uzilmaydi. */
    fun faceSeen(now: Long) {
        if (lastFaceAt != 0L && now - lastFaceAt <= TRACK_GAP_MS) lastFaceAt = now
    }

    /** Yuz ko'rinmay qoldi (ilova har soniyada chaqirishi mumkin). Uzoq vaqt ko'rinmasa — odam ketgan. */
    fun noFace(now: Long) {
        if (lastFaceAt != 0L && now - lastFaceAt > LEFT_MS) {
            person?.let { it.lastSeen = now; dirty = true }
            // Odam ketdi: suhbat ham tugaydi (keyingi kelganda yana tanib, salomlashamiz).
            lastFaceAt = 0L
            if (mode == Mode.CHAT) { person = null; guest = null; greetedTrack = false; trackFaces.clear(); trackVoices.clear(); learnedThisTrack.clear() }
        }
    }

    /**
     * Gapning ovoz belgisi ([frames] — necha kadrdan; kam bo'lsa ishonchsiz).
     * Yuz ko'rinmasa ham ovozdan tanishga harakat qiladi.
     */
    fun voice(v: FloatArray, frames: Int, now: Long): Reply? {
        if (frames < MIN_VOICE_FRAMES) return null
        trackVoices += v.copyOf() to frames.toFloat()
        if (trackVoices.size > 6) trackVoices.removeAt(0)
        val ranked = people.nearestVoices(v)
        val best = ranked.firstOrNull()
        lastVoiceBest = best?.first?.name ?: "—"; lastVoiceSim = best?.second ?: Float.NaN
        val p = person
        val faceRecent = lastFaceAt != 0L && now - lastFaceAt < 2500
        if (p != null) {
            // Yuzi ko'rinib turgan tanish odam gapiryapti: ovozini o'rganamiz.
            if (faceRecent && (best == null || best.first === p || best.second < VOICE_SURE)) { p.learnVoice(v, frames.toFloat()); dirty = true }
            return null
        }
        if (best == null || mode != Mode.CHAT || faceRecent && trackFaces.size >= 2 && !greetedTrack) return null
        val margin = best.second - (ranked.getOrNull(1)?.second ?: -1f)
        return when {
            best.second >= VOICE_SURE && margin >= 0.08f -> recognized(best.first, now, how = "voice")
            best.second >= VOICE_MAYBE && margin >= 0.05f -> askIsIt(best.first, byVoice = true)
            else -> null
        }
    }

    /** Tanib olingan gap. Har doim javob qaytaradi. */
    fun heard(text: String, now: Long): Reply {
        turns++
        val t = UzText.normalize(text)
        if (t.isBlank()) return Reply("Eshitmadim, yana bir bor ayting.", listen = true, understood = false)
        val r = when (mode) {
            Mode.ASK_IS_IT -> onIsIt(text, now)
            Mode.ASK_NAME -> onName(text, now)
            Mode.ASK_CALL -> onCall(text)
            Mode.ASK_CONSENT -> onConsent(text, now)
            Mode.CONFIRM_FORGET -> onForget(text)
            Mode.CHAT -> chat(text, now)
        }
        person?.let { it.lastSeen = now; dirty = true }
        return r
    }

    /** Ilova "hammani unut" yoki odamni ro'yxatdan o'chirganda. */
    fun removed(id: String) {
        if (person?.id == id) { person = null; greetedTrack = false; mode = Mode.CHAT }
        if (askPerson?.id == id) { askPerson = null; mode = Mode.CHAT }
    }

    // ---------------- Tanish ----------------

    private fun newTrack() {
        person?.let { it.lastSeen = maxOf(it.lastSeen, lastFaceAt) }
        trackFaces.clear(); trackVoices.clear(); learnedThisTrack.clear()
        person = null; guest = null; greetedTrack = false; switchStrikes = 0
        if (mode != Mode.CHAT) mode = Mode.CHAT
        askPerson = null; askedKey = null; unclear = 0
    }

    private fun recognized(p: Person, now: Long, how: String): Reply {
        person = p; guest = null; mode = Mode.CHAT; greetedTrack = true; askPerson = null; unclear = 0
        // Ovozdan tanilganda kameradagi yuz boshqa odamniki bo'lishi mumkin: yuz faqat mos kelsa qo'shiladi.
        commitTrack(p, faces = how != "voice" || trackFaces.lastOrNull()?.let { p.faceDistance(it) < UNSURE } == true)
        val since = if (p.lastSeen > 0) now - p.lastSeen else Long.MAX_VALUE
        if (since > 30 * MIN) p.visits++
        val lastSeenBefore = p.lastSeen
        p.lastSeen = now; dirty = true
        val sb = StringBuilder()
        if (since < 3 * MIN) {
            sb.append(pick("Yana shu yerdasiz, ${p.call}! Eshitaman.", "Ha, ${p.call}, davom etamiz."))
            return Reply(sb.toString(), listen = true)
        }
        sb.append(timeGreeting(now)).append(", ").append(p.call).append("!")
        if (how == "voice") sb.append(" Ovozingizdan tanidim.")
        val days = if (lastSeenBefore > 0) ChronoUnit.DAYS.between(date(lastSeenBefore), date(now)) else 0
        when {
            days >= 30 -> sb.append(" Ko'rishmaganimizga ancha bo'ldi, sog'indim!")
            days >= 2 -> sb.append(" $days kundan beri ko'rinmadingiz.")
            days == 1L -> sb.append(" Kecha ko'rishgandik.")
        }
        if (isBirthday(p, now)) sb.append(" Tug'ilgan kuningiz bilan tabriklayman! Doim sog' va baxtli bo'ling!")
        sb.append(' ').append(followUp(p, now))
        return Reply(sb.toString().trim(), listen = true)
    }

    private fun askIsIt(p: Person, byVoice: Boolean = false): Reply {
        mode = Mode.ASK_IS_IT; askPerson = p; greetedTrack = true; unclear = 0
        return Reply(if (byVoice) "Ovozingiz tanish. Siz ${p.call}${mi(p.call)}siz?" else "Assalomu alaykum! Siz ${p.call}${mi(p.call)}siz?", listen = true)
    }

    private fun stranger(now: Long): Reply {
        greetedTrack = true; mode = Mode.ASK_NAME; unclear = 0
        val first = people.all.isEmpty()
        return Reply(
            timeGreeting(now) + "! Men Pegasusman. " +
                (if (first) "Keling, tanishamiz: ismingiz nima?" else "Sizni hali tanimayman. Ismingiz nima?"),
            listen = true,
        )
    }

    /**
     * Shu iz davomida yig'ilgan yuz va ovoz belgilarini odamga qo'shish.
     * Rozilik bo'lmasa ular faqat shu suhbat davomida xotirada turadi (faylga yozilmaydi).
     */
    private fun commitTrack(p: Person, faces: Boolean = true) {
        if (faces) for (e in trackFaces.takeLast(6)) if (p.learnFace(e)) learnedThisTrack += e
        for ((v, w) in trackVoices) p.learnVoice(v, w)
        trackVoices.clear()
        dirty = true
    }

    // ---------------- Savol-javob holatlari ----------------

    private fun onIsIt(text: String, now: Long): Reply {
        val p = askPerson ?: run { mode = Mode.CHAT; return chat(text, now) }
        val said = UzFacts.name(text, asked = false)
        val yn = UzFacts.yesNo(text)
        if (said != null && !said.equals(p.name, true) && !said.equals(p.call, true)) {
            mode = Mode.CHAT; askPerson = null
            return introduce(said, now)
        }
        return when (yn) {
            true -> recognized(p, now, how = "").let { r -> Reply("Xush kelibsiz, ${p.call}! " + r.text.substringAfter("! ", ""), listen = true) }
            false -> { mode = Mode.ASK_NAME; askPerson = null; Reply("Kechirasiz, adashibman. Ismingiz nima?", listen = true) }
            null -> if (++unclear >= 2) { mode = Mode.CHAT; askPerson = null; chat(text, now) }
                else Reply("Kechirasiz, siz ${p.call}${mi(p.call)}siz? \"Ha\" yoki \"yo'q\" deng.", listen = true)
        }
    }

    private fun onName(text: String, now: Long): Reply {
        val n = UzFacts.name(text, asked = true)
        if (n == null) {
            if (UzFacts.decline(text) || UzFacts.yesNo(text) == false) {
                mode = Mode.CHAT; guest = Person("guest", "").also { g -> g.call = ""; trackFaces.takeLast(4).forEach { g.faces += it } }
                return Reply("Mayli, ismingizni aytmasangiz ham bo'ladi. Shunchaki suhbatlashamiz. Bugun kayfiyatingiz qanday?", listen = true)
            }
            return if (++unclear >= 2) { mode = Mode.CHAT; chat(text, now) }
            else Reply("Ismingizni yaxshi eshitmadim. Masalan, \"ismim Alisher\" deb ayting.", listen = true)
        }
        return introduce(n, now)
    }

    /** Odam ismini aytdi: tanish ism bo'lsa — o'shami deb so'raymiz, aks holda murojaatni so'raymiz. */
    private fun introduce(name: String, now: Long): Reply {
        val known = people.byName(name)
        if (known != null) {
            if (known.knowsFace && trackFaces.isNotEmpty()) {
                mode = Mode.ASK_IS_IT; askPerson = known; unclear = 0
                return Reply("$name, siz bilan avval tanishganmiz! Siz ${known.call}${mi(known.call)}siz?", listen = true)
            }
            // Biometrikasiz saqlangan odam: ismidan taniymiz.
            mode = Mode.CHAT
            return recognized(known, now, how = "name")
        }
        pendingName = name; mode = Mode.ASK_CALL; unclear = 0
        return Reply("Tanishganimdan xursandman, $name! Sizga qanday murojaat qilay: \"$name\", \"$name aka\", \"$name opa\" yoki boshqacha?", listen = true)
    }

    private fun onCall(text: String): Reply {
        val t = UzText.normalize(text)
        val n = pendingName
        if (UzFacts.isQuestion(t) && UzFacts.call(text) == null && unclear++ == 0)
            return Reply("Masalan: \"$n aka\", \"$n opa\" yoki shunchaki \"$n\" deng.", listen = true)
        val explicit = UzFacts.call(text) ?: Regex("^(.{2,30}?) deb(?: ayt| chaqir| murojaat qil)?$").find(t)?.let { UzFacts.capCall(it.groupValues[1]) }
        val call = when {
            explicit != null -> explicit
            Regex("\\baka\\b|\\bakam\\b").containsMatchIn(t) -> "$n aka"
            Regex("\\bopa\\b|\\bopam\\b").containsMatchIn(t) -> "$n opa"
            Regex("\\bustoz\\b").containsMatchIn(t) -> "ustoz"
            Regex("\\bdomla\\b").containsMatchIn(t) -> "$n domla"
            Regex("\\bxonim\\b").containsMatchIn(t) -> "$n xonim"
            Regex("\\bjanob\\b").containsMatchIn(t) -> "janob $n"
            Regex("\\buka\\b|\\bukam\\b").containsMatchIn(t) -> "$n uka"
            Regex("\\bsingil|singlim\\b").containsMatchIn(t) -> "$n singlim"
            Regex("\\b(ism|ismim|shunchaki|oddiy|farqi yo'q|farqi yoq|bilmadim|o'zingiz|xohlaganingiz|mayli|ha)\\b").containsMatchIn(t) -> n
            t.split(' ').size <= 3 && UzFacts.yesNo(text) == null -> UzFacts.capCall(t)
            else -> n
        }
        pendingCall = call; mode = Mode.ASK_CONSENT; unclear = 0
        return Reply(
            "Xo'p, $call. Keyingi safar sizni tanishim uchun yuzingiz va ovozingiz belgilarini faqat shu telefonda saqlab qo'yaymi? " +
                "Istalgan payt \"meni unut\" desangiz, hammasini o'chiraman.",
            listen = true,
        )
    }

    private fun onConsent(text: String, now: Long): Reply {
        val yn = UzFacts.yesNo(text) ?: if (++unclear >= 2) false else
            return Reply("Saqlab qo'yaymi? \"Ha\" yoki \"yo'q\" deng.", listen = true)
        val p = people.add(pendingName, now)
        p.call = pendingCall.ifBlank { pendingName }
        p.visits = 1
        // Mehmon sifatida aytilganlar (agar bo'lsa) ham o'tadi.
        guest?.let { g -> p.facts.putAll(g.facts); g.likes.forEach(p::like); g.dislikes.forEach(p::dislike); p.notes += g.notes }
        guest = null
        person = p; mode = Mode.CHAT; greetedTrack = true; dirty = true
        return if (yn) {
            p.consent = true
            commitTrack(p)
            val q = proactive(p, force = true)
            Reply("Eslab qoldim, ${p.call}! Endi sizni ko'rsam yoki ovozingizni eshitsam, taniyman." + (q?.let { " $it" } ?: ""), listen = true)
        } else {
            val q = proactive(p, force = true)
            Reply("Mayli, yuz va ovoz belgilarini saqlamayman. Keyingi safar ismingizni aytsangiz, suhbatimizni eslayman." + (q?.let { " $it" } ?: ""), listen = true)
        }
    }

    private fun onForget(text: String): Reply {
        mode = Mode.CHAT
        val p = person ?: return Reply("Sizni hali eslab qolmaganman.")
        return if (UzFacts.yesNo(text) == true) {
            people.remove(p.id); person = null; guest = Person("guest", "").also { it.call = "" }
            trackFaces.clear(); trackVoices.clear(); learnedThisTrack.clear(); dirty = true
            Reply("Hammasini o'chirdim: ismingiz, yuz va ovoz belgilaringiz, aytganlaringiz. Endi sizni tanimayman.")
        } else Reply("Yaxshi, hech narsani o'chirmadim.")
    }

    // ---------------- Erkin suhbat ----------------

    private fun chat(text: String, now: Long): Reply {
        val t = UzText.normalize(text)
        val p = person
        val me = p ?: guest

        // Noto'g'ri tanildi.
        if (p != null && UzFacts.wrongPerson(text)) {
            for (e in learnedThisTrack) p.faces.removeAll { it.contentEquals(e) }
            learnedThisTrack.clear()
            person = null; mode = Mode.ASK_NAME; dirty = true
            return Reply("Kechirasiz, adashibman! Siz kimsiz, ismingiz nima?", listen = true)
        }
        // Unutish.
        UzFacts.forget(text)?.let { what ->
            if (p == null) return Reply("Men sizni hali eslab qolmaganman, o'chiradigan narsa yo'q.")
            if (what == "all") { mode = Mode.CONFIRM_FORGET; return Reply("Rostdan ham siz haqingizdagi hamma narsani o'chiraymi? Ismingiz, yuz va ovoz belgilaringiz ham o'chadi.", listen = true) }
            when (what) {
                "notes" -> p.notes.clear()
                "mood" -> { p.lastMood = ""; p.lastMoodAt = 0 }
                else -> p.facts.remove(what)
            }
            dirty = true
            return Reply("Xo'p, o'chirdim.")
        }
        // Ism yoki murojaatni o'zgartirish.
        UzFacts.rename(text)?.let { n ->
            if (p == null) return introduce(n, now)
            val oldCall = p.call
            if (oldCall.startsWith(p.name)) p.call = n + oldCall.removePrefix(p.name)
            p.name = n; dirty = true
            return Reply("Bo'pti, endi sizni $n deb bilaman.")
        }
        UzFacts.call(text)?.let { c ->
            val who = me ?: return Reply("Avval tanishaylik: ismingiz nima?", listen = true).also { mode = Mode.ASK_NAME }
            who.call = c; dirty = true
            return Reply("Xo'p, endi sizga \"$c\" deb murojaat qilaman.")
        }
        // O'zini tanishtirish (hali tanimagan bo'lsak).
        if (p == null) UzFacts.name(text)?.let { return introduce(it, now) }

        // Eslab qolganlarini so'rash.
        UzFacts.recall(text)?.let { return recall(it, me) }
        if (UzFacts.whoKnown(text)) {
            val names = people.all.map { it.call }
            return Reply(when {
                names.isEmpty() -> "Hozircha hech kimni eslab qolmaganman."
                names.size <= 8 -> "${names.size} kishini taniyman: ${names.joinToString(", ")}."
                else -> "${names.size} kishini taniyman, jumladan: ${names.take(8).joinToString(", ")}."
            })
        }
        // "Eslab qol ..."
        UzFacts.remember(text)?.let { (body, days) ->
            val who = me ?: Person("guest", "").also { guest = it }
            val due = if (days >= 0) date(now).plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() + (if (days == 0) 18 * 3600_000L else 0) else 0L
            who.notes += Note(body, now, due)
            if (who.notes.size > 30) who.notes.removeAt(0)
            dirty = true
            val whenTxt = when (days) { 1 -> " Ertaga so'rayman, qanday o'tganini."; 2 -> " Indinga so'rayman."; 7 -> " Keyingi hafta so'rayman."; else -> "" }
            return Reply("Eslab qoldim: \"$body\".$whenTxt")
        }

        // Ma'lumot aytildi.
        val facts = UzFacts.extract(text, askedKey)
        val asked = askedKey
        askedKey = null
        if (facts.isNotEmpty()) {
            val who = me ?: Person("guest", "").also { it.call = ""; guest = it }
            val parts = facts.mapNotNull { store(who, it) }
            dirty = true
            val ack = parts.joinToString(" ")
            val follow = if (p != null) proactive(p) else null
            return Reply((ack + (follow?.let { " $it" } ?: "")).trim(), listen = follow != null)
        }
        if (asked != null && (UzFacts.decline(text) || UzFacts.yesNo(text) == false)) {
            me?.facts?.put("-$asked", "rad")
            return Reply(pick("Mayli, muammo yo'q.", "Tushundim, so'ramayman."))
        }

        // Kayfiyat.
        UzFacts.mood(text)?.let { m ->
            me?.let { it.lastMood = m; it.lastMoodAt = now; dirty = true }
            return Reply(moodReply(m, me), listen = m != "happy")
        }

        smallTalk(t, now, me)?.let { return it }

        // Tushunmadik: suhbatni davom ettiramiz (quruq "tushunmadim" emas).
        val q = if (p != null) proactive(p, force = turns - lastAskTurn >= 2) else null
        val base = pick("Qiziq ekan. Batafsilroq aytib bering.", "Tushundim. Yana nimalar bor?", "Shunaqami? Davom eting, tinglayapman.")
        return Reply(if (q != null) "Tushundim. $q" else base, listen = true, understood = false)
    }

    private fun store(p: Person, f: UzFacts.Fact): String? {
        val k = f.key; val v = f.value
        p.facts.remove("-$k")
        when {
            k == "like" -> { p.like(v); p.lastTopic = v }
            k == "dislike" -> p.dislike(v)
            k == "pet" -> p.facts["pet"] = (p.facts["pet"]?.split(", ").orEmpty() + v).distinct().joinToString(", ")
            else -> p.facts[k] = v
        }
        return when {
            k == "age" -> "$v yosh, eslab qoldim."
            k == "city" -> "$v — ajoyib joy! Eslab qoldim."
            k == "from" -> "${v}dan ekansiz, eslab qoldim."
            k == "job" -> "$v — yaxshi kasb! Eslab qoldim."
            k == "work" -> "${v}da ishlar ekansiz, eslab qoldim."
            k == "study" && (v == "talaba" || v == "o'quvchi") -> "$v ekansiz, o'qishlaringizga omad!"
            k == "study" -> "${v}da o'qir ekansiz, barakalla!"
            k == "grade" -> "$v-sinf! O'qishlaringizga omad."
            k == "like" -> "${v}ni yaxshi ko'rar ekansiz, eslab qoldim."
            k == "dislike" -> "Tushundim, $v sizga yoqmaydi. Eslab qoldim."
            k.startsWith("fav:") -> { val cat = k.removePrefix("fav:"); "Sevimli ${possess(cat)} $v — eslab qoldim." }
            k == "kids" -> "$v ta farzandingiz bor ekan, ular sog' bo'lsin!"
            k == "married" -> "Oilangizga baxt tilayman!"
            k.startsWith("family:") -> if (v == "bor") "Eslab qoldim." else "${UzFacts.cap(yours(k.removePrefix("family:")))}ning ismi $v, eslab qoldim."
            k == "pet" -> "${UzFacts.cap(possess(v))} bor ekan, qanday yaxshi!"
            k == "birthday" -> "Tug'ilgan kuningiz $v, eslab qoldim. O'sha kuni tabriklayman!"
            k == "born" -> "$v-yilda tug'ilgan ekansiz, eslab qoldim."
            else -> null
        }
    }

    private fun recall(what: String, p: Person?): Reply {
        if (p == null || p.id == "guest" && p.facts.isEmpty() && p.likes.isEmpty()) {
            return if (what == "name") Reply("Sizni hali tanimayman. Ismingiz nima?", listen = true).also { mode = Mode.ASK_NAME }
            else Reply("Siz haqingizda hali hech narsa bilmayman. O'zingiz haqingizda gapirib bering!", listen = true)
        }
        val f = p.facts
        fun or(s: String?, miss: String) = s ?: miss
        return Reply(when (what) {
            "name" -> if (p.id == "guest") "Ismingizni hali aytmadingiz." else "Albatta taniyman! Siz ${p.name}siz, sizni \"${p.call}\" deb chaqiraman."
            "age" -> or(f["age"]?.let { "Siz $it yoshdasiz." } ?: f["born"]?.let { "Siz $it-yilda tug'ilgansiz." }, "Yoshingizni hali aytmagansiz.")
            "city" -> or(f["city"]?.let { "Siz ${it}da yashaysiz." + (f["from"]?.let { fr -> " Asli ${fr}dansiz." } ?: "") } ?: f["from"]?.let { "Siz ${it}dansiz." }, "Qayerda yashashingizni hali aytmagansiz.")
            "job" -> or(f["job"]?.let { "Siz $it bo'lib ishlaysiz." + (f["work"]?.let { w -> " Ish joyingiz: $w." } ?: "") } ?: f["work"]?.let { "Siz ${it}da ishlaysiz." }, "Kasbingizni hali aytmagansiz.")
            "study" -> or(f["study"]?.let { s -> "Siz ${if (s == "talaba" || s == "o'quvchi") s + "siz" else s + "da o'qiysiz"}." + (f["grade"]?.let { g -> " $g-sinfda." } ?: "") }, "Qayerda o'qishingizni hali aytmagansiz.")
            "like" -> if (p.likes.isEmpty()) "Nimani yaxshi ko'rishingizni hali aytmagansiz." else "Siz ${p.likes.joinToString(", ")}ni yaxshi ko'rasiz."
            "birthday" -> or(f["birthday"]?.let { "Tug'ilgan kuningiz $it." }, "Tug'ilgan kuningizni hali aytmagansiz.")
            "all" -> summary(p)
            else -> if (what.startsWith("fav:")) or(f[what]?.let { "Sevimli ${possess(what.removePrefix("fav:"))} $it." }, "Buni hali aytmagansiz.")
                else "Buni hali bilmayman."
        })
    }

    fun summary(p: Person): String {
        val f = p.facts
        val items = ArrayList<String>()
        if (p.id != "guest") items += "ismingiz ${p.name}"
        f["age"]?.let { items += "$it yoshdasiz" }
        f["city"]?.let { items += "${it}da yashaysiz" }
        f["from"]?.let { items += "asli ${it}dansiz" }
        f["job"]?.let { items += "kasbingiz $it" }
        f["work"]?.let { items += "${it}da ishlaysiz" }
        f["study"]?.let { items += if (it == "talaba" || it == "o'quvchi") "${it}siz" else "${it}da o'qiysiz" }
        if (p.likes.isNotEmpty()) items += "${p.likes.take(4).joinToString(", ")}ni yaxshi ko'rasiz"
        for ((k, v) in f) if (k.startsWith("fav:")) items += "sevimli ${possess(k.removePrefix("fav:"))} $v"
        f["kids"]?.let { items += "$it ta farzandingiz bor" }
        f["pet"]?.let { items += it.split(", ").joinToString(", ") { x -> possess(x) } + " bor" }
        for ((k, v) in f) if (k.startsWith("family:") && v != "bor") items += "${yours(k.removePrefix("family:"))}ning ismi $v"
        f["birthday"]?.let { items += "tug'ilgan kuningiz $it" }
        if (p.notes.isNotEmpty()) items += "eslatma: \"${p.notes.last().text}\""
        if (items.size <= 1) return "Siz haqingizda hozircha kam bilaman" + (if (items.isNotEmpty()) ": ${items[0]}." else ".") + " Gapirib bering, eslab qolaman!"
        val head = items.dropLast(1).joinToString(", ")
        return "Bilganlarim: $head va ${items.last()}." + if (p.consent) " Yuzingiz va ovozingizni ham taniyman." else ""
    }

    // ---------------- Mazmunli savollar ----------------

    /** Hali bilmagan narsani muloyim so'rash (har 3 gapda ko'pi bilan bittasi). */
    private fun proactive(p: Person, force: Boolean = false): String? {
        if (!force && turns - lastAskTurn < 3) return null
        val f = p.facts
        val options = listOf(
            "city" to "Qayerda yashaysiz?",
            "job" to "Nima ish qilasiz yoki o'qiysizmi?",
            "like" to "Bo'sh vaqtingizda nima qilishni yaxshi ko'rasiz?",
            "fav:taom" to "Eng yoqtirgan taomingiz nima?",
            "birthday" to "Tug'ilgan kuningiz qachon? Eslab qolib, tabriklayman.",
            "age" to "Yoshingizni so'rasam maylimi?",
        )
        for ((k, q) in options) {
            val known = when (k) { "like" -> p.likes.isNotEmpty(); "job" -> f.containsKey("job") || f.containsKey("study") || f.containsKey("work"); else -> f.containsKey(k) }
            if (known || f.containsKey("-$k") || k in askedThisSession) continue
            askedThisSession += k; askedKey = k; lastAskTurn = turns
            return q
        }
        return null
    }

    private fun followUp(p: Person, now: Long): String {
        p.notes.firstOrNull { it.due in 1..now && !it.asked }?.let { n ->
            n.asked = true; dirty = true
            return "Aytgandingiz: \"${n.text}\". Qanday o'tdi?"
        }
        if (p.lastMood.isNotEmpty() && now - p.lastMoodAt in 1..3 * DAY) {
            val r = when (p.lastMood) {
                "sick" -> "Sog'ligingiz yaxshimi endi?"
                "tired" -> "O'tgan safar charchagan edingiz, dam oldingizmi?"
                "sad" -> "O'tgan safar kayfiyatingiz yo'q edi. Hozir yaxshimisiz?"
                "angry" -> "O'tgan safar asabiylashgan edingiz. Hammasi joyidami?"
                else -> null
            }
            if (r != null) { p.lastMood = ""; return r }
        }
        if (p.lastTopic.isNotEmpty() && rnd.nextFloat() < 0.6f) return "${UzFacts.cap(p.lastTopic)} bilan ishlar qalay?"
        return when {
            p.facts.containsKey("job") || p.facts.containsKey("work") -> "Ishlaringiz qalay?"
            p.facts.containsKey("study") -> "O'qishlaringiz qalay?"
            else -> pick("Qalaysiz, ishlar yaxshimi?", "Kayfiyatlar qalay?", "Bugun qanday o'tyapti?")
        }
    }

    private fun moodReply(m: String, p: Person?): String = when (m) {
        "sick" -> "Tezroq tuzalib keting! Ko'proq suv iching, dam oling. Kerak bo'lsa, shifokorga uchrang."
        "tired" -> "Charchagan bo'lsangiz, biroz dam oling. Bir piyola choy ichib olsangiz ham yaxshi bo'ladi."
        "sad" -> "Xafa bo'lmang, hammasi yaxshi bo'ladi. Nima bo'lganini aytib bersangiz, tinglayman."
        "bored" -> "Zerikkan bo'lsangiz, o'yin o'ynaymizmi? Yoki latifa aytib beraymi?"
        "angry" -> "Chuqur nafas oling, biroz tinchlaning. Nima bo'ldi?"
        "hungry" -> p?.facts?.get("fav:taom")?.let { "Unda mazali narsa yeb oling. Masalan, sevimli taomingiz $it!" } ?: "Unda mazali narsa yeb oling, och qolmang!"
        else -> "Juda yaxshi! Kayfiyatingiz doim shunday bo'lsin."
    }

    private fun smallTalk(t: String, now: Long, p: Person?): Reply? {
        val call = p?.call?.takeIf { it.isNotBlank() }
        val name = call?.let { ", $it" } ?: ""
        fun has(r: String) = Regex(r).containsMatchIn(t)
        return when {
            has("\\b(xayr|ko'rishguncha|ko'rishamiz|salomat bo'l|men ketdim|ketdim|yaxshi qoling|yaxshi qol)\\b") ->
                Reply("Xayr$name! Yana keling, sizni kutaman.")
            has("\\b(qalaysan|qalaysiz|qandaysan|qandaysiz|yaxshimisan|yaxshimisiz|ishlar qalay|ishlaring qalay|nima gap|nima gaplar|tinchmisan|tinchmisiz)\\b") ->
                Reply("Rahmat$name, yaxshiman! O'zingiz qalaysiz?", listen = true)
            has("^(salom|assalomu alaykum|assalom|va alaykum|vaalaykum|hayrli tong|xayrli tong|xayrli kun|xayrli kech)") ->
                Reply("${timeGreeting(now)}$name! " + if (p == null) "Ismingiz nima?" else "Qalaysiz?", listen = true).also { if (p == null) mode = Mode.ASK_NAME }
            has("\\b(rahmat|tashakkur|sag' bo'l|sog' bo'l|katta rahmat)\\b") -> Reply(pick("Arzimaydi$name!", "Doim xizmatingizdaman$name!"))
            has("\\b(sen kimsan|siz kimsiz|isming nima|ismingiz nima|kimsan)\\b") ->
                Reply("Men Pegasusman: ovozli yordamchingiz va suhbatdoshingiz. Odamlarni yuzi va ovozidan taniyman, aytganlaringizni eslab qolaman.")
            has("\\b(nima qila olasan|nimalar qila olasan|nima qilasan|nimalarni bilasan)\\b") ->
                Reply("Siz bilan suhbatlashaman, ismingiz, shahringiz va qiziqishlaringizni eslab qolaman. Keyingi safar yuzingiz yoki ovozingizdan tanib, ismingiz bilan salomlashaman. " +
                    "\"Men haqimda nima bilasan?\" deb so'rang, \"meni unut\" desangiz, hammasini o'chiraman.")
            has("\\b(latifa|hazil|kuldir|kulgili)") -> Reply(JOKES[rnd.nextInt(JOKES.size)])
            has("\\b(seni|sizni) (?:juda )?(yaxshi ko'raman|yoqtiraman|sevaman)") -> Reply("Rahmat$name! Siz bilan gaplashish menga ham juda yoqadi.")
            has("\\b(zo'rsan|aqllisan|barakalla|yaxshisan|ofarin|malades|molodets)\\b") -> Reply(pick("Rahmat, siz ham zo'rsiz$name!", "Rahmat! Siz bilan gaplashish menga yoqadi."))
            has("\\b(necha yoshdasan|yoshing nechada|yoshing necha)\\b") -> Reply("Men hali yoshman, har kuni yangi narsa o'rganyapman!")
            has("\\b(soat necha|vaqt qancha)\\b") -> {
                val z = Instant.ofEpochMilli(now).atZone(zone)
                Reply("Soat %d:%02d.".format(z.hour, z.minute))
            }
            has("\\b(bugun nechanchi|bugun qaysi kun|sana)\\b") -> {
                val d = date(now)
                Reply("Bugun ${d.dayOfMonth}-${UzFacts.monthName(d.monthValue - 1)}.")
            }
            UzFacts.yesNo(t) == true -> Reply(pick("Yaxshi!", "Zo'r!", "Tushundim."))
            UzFacts.yesNo(t) == false -> Reply(pick("Mayli.", "Xo'p, tushundim."))
            else -> null
        }
    }

    // ---------------- Yordamchilar ----------------

    private fun timeGreeting(now: Long): String = when (Instant.ofEpochMilli(now).atZone(zone).hour) {
        in 5..10 -> "Xayrli tong"
        in 11..16 -> "Assalomu alaykum"
        in 17..22 -> "Xayrli kech"
        else -> "Assalomu alaykum"
    }

    private fun date(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun isBirthday(p: Person, now: Long): Boolean {
        val b = p.facts["birthday"] ?: return false
        val d = date(now)
        return b == "${d.dayOfMonth}-${UzFacts.monthName(d.monthValue - 1)}"
    }

    /** "-mi" qo'shimchasi: "Alisher aka" → "Alisher akami(siz)". */
    private fun mi(@Suppress("UNUSED_PARAMETER") call: String) = "mi"

    /** "taom" → "taomingiz", "jamoa" → "jamoangiz", "mushuk" → "mushugingiz". */
    private fun possess(w: String): String {
        if (w.isEmpty()) return w
        if (w.last() in "aeiou") return w + "ngiz"
        val soft = when {
            w.length > 3 && w.endsWith("k") -> w.dropLast(1) + "g"
            w.length > 3 && w.endsWith("q") -> w.dropLast(1) + "g'"
            else -> w
        }
        return soft + "ingiz"
    }

    /** Qarindosh: "o'g'il" → "o'g'lingiz". */
    private fun yours(rel: String) = when (rel) {
        "o'g'il" -> "o'g'lingiz"; "singil" -> "singlingiz"; "turmush o'rtoq" -> "turmush o'rtog'ingiz"
        else -> possess(rel)
    }

    private fun pick(vararg s: String) = s[rnd.nextInt(s.size)]

    companion object {
        const val MIN = 60_000L
        const val DAY = 24 * 60 * MIN
        /** Yuz yo'qolgach shuncha vaqtdan keyin yangi odam deb hisoblanadi. */
        const val TRACK_GAP_MS = 4000L
        /** Shuncha vaqt yuz ko'rinmasa — odam ketgan, suhbat yakunlanadi. */
        const val LEFT_MS = 45_000L
        /** Yuz masofasi chegaralari (FaceNet, Evklid): sinovda bir odam ≤ 0.38, turli odamlar ≥ 0.46. */
        const val SURE = 0.40f
        const val RECOGNIZE = 0.48f
        const val UNSURE = 0.55f
        const val MARGIN = 0.04f
        const val LEARN_MAX = 0.45f
        /** Tanilgan odam o'rniga boshqasi kelganini bildiradi. */
        const val SWITCH = 0.66f
        /** Ovoz o'xshashligi (kosinus). */
        const val VOICE_SURE = 0.72f
        const val VOICE_MAYBE = 0.58f
        const val MIN_VOICE_FRAMES = 120

        private val JOKES = listOf(
            "Afandi eshagini yo'qotib, Xudoga shukr qilibdi. \"Nega shukr qilasiz?\" deb so'rashibdi. \"Yaxshiyamki, ustida o'zim yo'q ekanman, bo'lmasa men ham yo'qolardim!\" debdi.",
            "Afandi qo'shnisidan qozon olib, ichiga kichkina qozoncha solib qaytaribdi: \"Qozoningiz tug'di\". Keyingi safar qozonni qaytarmabdi: \"Qozoningiz o'ldi\". \"Qozon ham o'ladimi?\" \"Tug'ishiga ishondingiz-ku!\"",
            "Afandidan so'rashibdi: \"Oy foydalimi yoki quyosh?\" \"Albatta oy, quyosh kunduzi chiqadi, u paytda baribir yorug'. Oy esa qorong'ida yoritadi!\"",
            "O'qituvchi so'rabdi: \"Nega uy vazifasini qilmading?\" O'quvchi: \"Chiroq o'chib qoldi, ustoz.\" \"Ertalab-chi?\" \"Ertalab uyqum o'chmadi!\"",
        )
    }
}

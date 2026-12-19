package uz.m1.browser

import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.core.games.*
import uz.m1.core.net.Client
import uz.m1.core.net.Session

/** O'yinlar tarixi: yulduzlar, eng yaxshi ochko, sevimlilar. Faqat shu telefonda saqlanadi. */
class GameLog(private val prefs: Prefs) {
    class Entry(val stars: IntArray = IntArray(5), val best: IntArray = IntArray(5), var plays: Int = 0, var wins: Int = 0, var at: Long = 0)
    private val all = HashMap<Int, Entry>()
    val favourites = LinkedHashSet<Int>()
    init { runCatching { val o = JSONObject(prefs.gameLog); for (k in o.keys()) { if (k == "fav") { val a = o.getJSONArray(k); for (i in 0 until a.length()) favourites += a.getInt(i) } else { val a = o.getJSONArray(k); all[k.toInt()] = Entry(IntArray(5) { a.getInt(it) }, IntArray(5) { a.getInt(5 + it) }, a.getInt(10), a.getInt(11), a.getLong(12)) } } } }
    private fun save() { val o = JSONObject(); o.put("fav", JSONArray(favourites.toList())); for ((k, e) in all) o.put("$k", JSONArray(e.stars.toList() + e.best.toList() + listOf<Any>(e.plays, e.wins, e.at))); prefs.gameLog = o.toString() }
    fun of(id: Int) = all[id] ?: Entry()
    fun add(g: StageGame) { val e = all.getOrPut(g.def.id) { Entry() }; e.plays++; e.at = System.currentTimeMillis(); if (g.state == StageGame.State.WON) e.wins++; e.stars[g.stage] = maxOf(e.stars[g.stage], g.stars); e.best[g.stage] = maxOf(e.best[g.stage], g.points); save() }
    fun opened(id: Int) { all.getOrPut(id) { Entry() }.at = System.currentTimeMillis(); save() }
    fun like(id: Int) { if (!favourites.remove(id)) favourites += id; save() }
    fun recent(n: Int) = all.entries.filter { it.value.at > 0 }.sortedByDescending { it.value.at }.take(n).mapNotNull { Catalog.of(it.key) }
    /** Keyingi bosqich oldingisi yutilganda ochiladi; birinchi ikkitasi doim ochiq. */
    fun unlocked(id: Int, stage: Int) = stage <= 1 || of(id).stars[stage - 1] > 0 || of(id).stars.drop(stage).any { it > 0 }
    val stars get() = all.values.sumOf { it.stars.sum() }
    val plays get() = all.values.sumOf { it.plays }
    val wins get() = all.values.sumOf { it.wins }
    val points get() = all.values.sumOf { it.best.sum() }
}

private val TINT = intArrayOf(0xFF1F6F4A.toInt(), 0xFF8A2F2B.toInt(), 0xFF1E4E8C.toInt(), 0xFF2C7A3F.toInt(), 0xFF6A5320.toInt(), 0xFF7A2338.toInt(), 0xFF3D3F8F.toInt(), 0xFF7B3A86.toInt(), 0xFF2B6A78.toInt(), 0xFF8C4A1C.toInt(), 0xFF444B57.toInt())
private fun starText(n: Int) = "★".repeat(n) + "☆".repeat(3 - n)

private fun SheetBuilder.tiles(list: List<Pair<String, String>>, sub: (Int) -> String, tint: (Int) -> Int, per: Int, click: (Int) -> Unit) {
    val c = s.act
    for (row in list.indices.chunked(per)) box.addView(LinearLayout(c).apply {
        for (k in 0 until per) addView(if (k < row.size) { val i = row[k]; LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; contentDescription = list[i].second
            background = c.ripple(GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(tint(i), 0xFF141A22.toInt())).apply { cornerRadius = c.dp(16).toFloat() }, 16)
            setPadding(c.dp(4), c.dp(8), c.dp(4), c.dp(6)); setOnClickListener { click(i) }
            addView(c.label(list[i].first, 28f).apply { gravity = Gravity.CENTER })
            addView(c.label(list[i].second, 12.5f).apply { gravity = Gravity.CENTER; maxLines = 2; minLines = 2; ellipsize = TextUtils.TruncateAt.END })
            addView(c.label(sub(i), 11f, Palette.amber).apply { gravity = Gravity.CENTER; maxLines = 1 })
        } } else View(c), LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(c.dp(4), c.dp(4), c.dp(4), c.dp(4)) })
    }, LinearLayout.LayoutParams(MATCH, WRAP).apply { leftMargin = c.dp(8); rightMargin = c.dp(8) })
}
private fun SheetBuilder.games(l: List<GameDef>) = tiles(l.map { it.icon to it.name }, { i -> val n = s.log.of(l[i].id).stars.sum(); if (n > 0) "★ $n / 15" else if (l[i].net == Net.TURN) "${l[i].seats.first}–${l[i].seats.last} kishi" else if (l[i].net == Net.LIVE) "jonli" else "yangi" }, { TINT[l[it].genre.ordinal] }, 3) { i -> s.gameSheet(l[i]) }
private fun SheetBuilder.chips(list: List<Pair<String, Boolean>>, click: (Int) -> Unit) {
    val c = s.act
    box.addView(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(LinearLayout(c).apply { setPadding(c.dp(8), c.dp(4), c.dp(8), c.dp(4)); for ((i, p) in list.withIndex()) addView(c.label(p.first, 14f, if (p.second) Palette.bg else Palette.text).apply { gravity = Gravity.CENTER; minimumHeight = c.dp(44); setPadding(c.dp(16), 0, c.dp(16), 0); background = c.ripple(rounded(if (p.second) Palette.amber else Palette.raised, c.dp(22)), 22); setOnClickListener { click(i) } }, LinearLayout.LayoutParams(WRAP, c.dp(44)).apply { rightMargin = c.dp(6) }) }) }, LinearLayout.LayoutParams(MATCH, WRAP))
}

// ---------- Katalog ----------

private val KINDS = listOf("Hammasi" to null, "Navbatma-navbat" to Net.TURN, "Jonli" to Net.LIVE, "1000 kishigacha" to Net.SCORE)

internal fun SpaceScreen.gamesSheet(genre: Genre? = null, net: Net? = null, query: String = ""): Unit = openSheet(genre?.title ?: "O‘yinlar", if (genre != null || query.isNotEmpty() || net != null) ({ gamesSheet() }) else null, full = true) {
    val field = input("Qidirish: nom yoki tur"); field.setText(query); val at = box.childCount
    fun fill(q: String) {
        while (box.childCount > at) box.removeViewAt(at)
        if (q.isNotBlank() || genre != null || net != null) {
            chips(KINDS.map { it.first to (it.second == net) }) { gamesSheet(genre, KINDS[it].second, field.text.toString()) }
            val l = if (genre == Genre.CLASSIC) emptyList() else Catalog.find(q, genre, net)
            if (genre == Genre.CLASSIC || genre == null && net == null && q.isNotBlank()) classic(q)
            if (l.isEmpty() && genre != Genre.CLASSIC) text("Hech narsa topilmadi. Boshqa nom bilan urinib ko‘ring.") else games(l.take(36)); return
        }
        tiles(listOf("👥" to "Do‘stlar bilan", "🎲" to "Tasodifiy o‘yin", "📊" to "Natijalarim"), { listOf(netLine(), "bir bosishda", "★ ${log.stars} / ${Catalog.all.size * 15}")[it] }, { TINT[listOf(2, 9, 6)[it]] }, 3) { when (it) { 0 -> netSheet(); 1 -> Catalog.all.random().let { d -> openStage(d, 0) }; else -> statsSheet() } }
        val recent = log.recent(3); if (recent.isNotEmpty()) { heading("Oxirgi o‘ynalgan"); games(recent) }
        val fav = log.favourites.mapNotNull { Catalog.of(it) }; if (fav.isNotEmpty()) { heading("Sevimlilar"); games(fav.take(9)) }
        heading("${Catalog.all.size} ta puxta o‘yin, har birida 5 bosqich")
        tiles(Genre.entries.map { it.icon.let { e -> if (e == "♟") "♟️" else if (e == "♠") "🃏" else e } to it.title }, { i -> val g = Genre.entries[i]; if (g == Genre.CLASSIC) "${Games.all.size} ta o‘yin" else "${Catalog.all.count { it.genre == g }} ta o‘yin" }, { TINT[it] }, 3) { gamesSheet(Genre.entries[it]) }
    }
    fill(query)
    field.addTextChangedListener(object : TextWatcher { override fun afterTextChanged(e: Editable) = fill(e.toString()); override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) = Unit; override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) = Unit })
}
/** 2.1 versiyadagi erkin o'yinlar: bosqichsiz. */
private fun SheetBuilder.classic(q: String) { for ((i, g) in Games.all.withIndex()) if (q.isBlank() || g.first.contains(q.trim(), true)) row(g.first, Games.hints[i]) { s.leaveGame(); s.openGame(g.second) } }

internal fun SpaceScreen.gameSheet(d: GameDef): Unit = openSheet(d.name, { gamesSheet(d.genre) }, full = true) {
    if (d.make(d) is uz.m1.core.games.ArStrike) row("🎯  Mening belgim", "Do‘stlar bilan o‘ynash uchun: chop eting va ko‘krakka taqing") { markerSheet { gameSheet(d) } }
    val e = log.of(d.id); var stage = (4 downTo 0).firstOrNull { log.unlocked(d.id, it) && e.stars[it] == 0 } ?: 0; stage = (0..4).firstOrNull { e.stars[it] == 0 && log.unlocked(d.id, it) } ?: 4
    tiles(listOf(d.icon to d.name), { d.genre.title }, { TINT[d.genre.ordinal] }, 1) { openStage(d, stage) }
    text(d.about, 16f, Palette.text)
    button("▶  ${stage + 1}-bosqichni o‘ynash: ${d.stages[stage]}") { openStage(d, stage) }
    buttons("Xona ochish" to { if (net.online) makeSheet(d) else { net.host(d); netSheet(d) } }, "Tez o‘yin" to { if (net.online) net.session.quick(d) else { host.say("Avval ulaning: bir Wi‑Fi yoki internet"); netSheet(d) } })
    heading("Bosqichlar")
    for (k in 0..4) { val open = log.unlocked(d.id, k); row("${if (open) "" else "🔒 "}${k + 1}. ${d.stages[k]}", if (open) starText(e.stars[k]) + (if (e.best[k] > 0) "   eng yaxshi ${e.best[k]}" else "") else "Avval ${k}-bosqichni yuting") { if (open) openStage(d, k) else host.say("Avval ${k}-bosqichni yuting") } }
    heading("Boshqaruv"); text(d.control, 15f, Palette.text)
    heading("Qoidalar"); text(d.rules, 15f, Palette.text)
    heading("Birga o‘ynash")
    text(when (d.net) { Net.TURN -> "Navbatma-navbat, ${d.seats.first}–${d.seats.last} kishi. Yetmagan o‘rinlarni kompyuter to‘ldiradi."; Net.LIVE -> if (d.most == 2) "Ikki kishilik jonli duel: raqibingiz haqiqiy odam." else "Jonli, ${d.most} kishigacha bitta maydonda."; Net.SCORE -> "1000 kishigacha: hamma bir vaqtda aynan bir xil bosqichni o‘ynaydi, jadval jonli yangilanadi. Saralash turniri ham bor." })
    choice("Daraja: ${listOf("oson", "o‘rta", "qiyin")[prefs.hard]}", "Bosib o‘zgartiring", true) { prefs.hard = (prefs.hard + 1) % 3; gameSheet(d) }
    switch("Sevimlilarga qo‘shish", d.id in log.favourites) { log.like(d.id) }
}

internal fun SpaceScreen.statsSheet(): Unit = openSheet("Natijalarim", { gamesSheet() }, full = true) {
    text("★ ${log.stars} / ${Catalog.all.size * 15}\nO‘ynaldi: ${log.plays} marta\nYutildi: ${log.wins}\nEng yaxshi ochkolar yig‘indisi: ${log.points}", 17f, Palette.text)
    for (g in Genre.entries.filter { it != Genre.CLASSIC }) { val l = Catalog.all.filter { it.genre == g }; val n = l.sumOf { log.of(it.id).stars.sum() }; row("${g.title}: ★ $n / ${l.size * 15}", l.maxByOrNull { log.of(it.id).best.sum() }?.takeIf { log.of(it.id).plays > 0 }?.let { "Eng kuchli o‘yiningiz: ${it.name}" } ?: "Hali o‘ynalmagan") { gamesSheet(g) } }
    text("Natijalar faqat shu telefonda saqlanadi.")
}

// ---------- Do'stlar bilan ----------

private fun SpaceScreen.netLine() = net.session.room?.let { "xona ${it.code}" } ?: if (net.online) "onlayn: ${net.session.online}" else "ulanmagan"

internal fun SpaceScreen.netSheet(want: GameDef? = null) {
    val q = net.session; if (q.room != null) { roomSheet(); return }
    openSheet("Do‘stlar bilan", { gamesSheet() }, full = true) {
        val was = net.state
        lobby = { if (net.session.room != null) roomSheet() else if (net.state != was || box.findFocus() !is android.widget.EditText) netSheet(want) }
        if (!net.online) {
            if (net.state != Client.State.CLOSED) text(when (net.way) { NetPlay.Way.CLOUD -> "Serverga ulanmoqda… Bepul server uxlab yotgan bo‘lsa, bir daqiqagacha cho‘zilishi mumkin."; NetPlay.Way.CODE -> "Kod bo‘yicha do‘stingizni qidiryapmiz… Uning ilovasida xona ochiq bo‘lsin."; NetPlay.Way.RADIO -> "${net.address} bilan ulanmoqda…"; else -> "Ulanmoqda…" }, 16f, Palette.amber)
            heading("Xona ochish — do‘stlar sizni topadi")
            row("📡  Shu telefonda xona ochish", "Yaqindagilar Bluetooth orqali, uzoqdagilar kod orqali kiradi. Server kerak emas") { net.host(want) }
            heading("Do‘stning xonasiga kirish")
            row("📶  Yaqindagilarni qidirish", if (net.radio.discovering) "Qidirilmoqda… internet shart emas" else "Bluetooth va Wi‑Fi orqali, 1–2 soniya") { net.radar() }
            for (sp in net.radio.found.values) row("     ${sp.name}", "Yonidagi telefon — bosing va kiring") { net.joinRadio(sp) }
            net.found?.forEach { ip -> row("     Wi‑Fi: $ip", "Bir tarmoqdagi telefon") { net.near(ip) } }
            val code = input("Taklif kodi, masalan HK7Q-M9XA"); code.filters = arrayOf(android.text.InputFilter.AllCaps(), android.text.InputFilter.LengthFilter(40))
            button("🔗  Kod bilan kirish") { if (code.text.isBlank()) host.say("Do‘stingiz yuborgan kodni yozing") else { act.hideIme(); code.clearFocus(); net.join(code.text.toString()) } }
            heading("Qo‘shimcha")
            if (net.cloudAddress().isNotBlank()) row("🌍  O‘z serverim orqali", net.cloudAddress()) { net.cloud() }
            row("Server manzili (ixtiyoriy)", net.cloudAddress().ifBlank { "Kerak emas: yuqoridagi usullar serversiz ishlaydi" }) { serverSheet() }
        } else {
            text("Ulandi: ${when (net.way) { NetPlay.Way.CLOUD -> "o‘z serveringiz"; NetPlay.Way.HOST -> "xona shu telefonda"; NetPlay.Way.CODE -> "internet, kod ${net.address}"; NetPlay.Way.RADIO -> "yaqindagi ${net.address} (Bluetooth / Wi‑Fi Direct)"; else -> "bir Wi‑Fi’dagi telefon" }}. Onlayn: ${q.online}" + if (net.ping >= 0) ", kechikish ${net.ping} ms" else "", 15f, Palette.text)
            if (net.way == NetPlay.Way.HOST) {
                val c = net.code; text(if (c != null) "Taklif kodi: $c — do‘stingiz uni yozadi yoki havolani bosadi." else if (net.codeWait) "Internet uchun kod tayyorlanmoqda…" else "Internet kodi yo‘q: faqat yaqindagilar va bir Wi‑Fi’dagilar kira oladi.", 16f, Palette.amber)
                text("Yaqindan ulanganlar: ${net.radio.guests}" + (net.addresses().firstOrNull()?.let { "  ·  Wi‑Fi manzil $it" } ?: ""))
                button("📨  Do‘stni chaqirish") { net.invite() }
            }
            if (want != null) button("“${want.name}” uchun xona ochish") { makeSheet(want) }
            heading("Xona kodi bilan kirish"); val code = input("5 belgili xona kodi"); button("Kirish") { if (code.text.length < 4) host.say("Kodni yozing") else { act.hideIme(); code.clearFocus(); q.join(code.text.toString()) } }
            heading("Ochiq xonalar"); if (q.rooms.isEmpty()) text("Hozircha ochiq xona yo‘q. O‘yinni tanlab, o‘zingiz oching.") else for (r in q.rooms) row("${Catalog.of(r.game)!!.icon}  ${Catalog.of(r.game)!!.name}", "${r.host}  ·  ${r.count}/${r.max} kishi  ·  ${r.stage + 1}-bosqich" + if (r.kind == "cup") "  ·  turnir" else "") { q.join(r.code) }
            buttons("Yangilash" to { q.list() }, "O‘yin tanlash" to { gamesSheet() })
            row("Uzilish", "Boshqa usul bilan ulanish") { net.close() }
        }
        heading("Siz"); val name = input("Ismingiz"); name.setText(prefs.playerName); buttons("Ismni saqlash" to { prefs.playerName = name.text.toString().trim().take(18).ifEmpty { "O‘yinchi" }; act.hideIme(); name.clearFocus(); host.say("Saqlandi. Keyingi ulanishda ko‘rinadi") })
        row("📦  Do‘stga ilovani yuborish", "APK faylni Telegram yoki Bluetooth orqali") { net.shareApp() }
        text("Suhbat faqat tayyor iboralar bilan. Ovoz va kamera tasviri boshqalarga yuborilmaydi.")
    }
}
private fun SpaceScreen.serverSheet(): Unit = openSheet("Server manzili", { netSheet() }, full = true) {
    text("Serverning manzilini shu yerga yozing va do‘stlaringizga ham ayting. Masalan: https://m1-oyin.onrender.com")
    val f = input("https://…"); f.setText(net.cloudAddress()); f.inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI or android.text.InputType.TYPE_CLASS_TEXT
    buttons("Saqlash va ulanish" to { prefs.server = f.text.toString().trim(); act.hideIme(); if (prefs.server.isBlank()) host.say("Manzil bo‘sh") else { net.cloud(); netSheet() } }, "Tozalash" to { prefs.server = ""; serverSheet() })
}

private fun SpaceScreen.makeSheet(d: GameDef): Unit = openSheet("Xona: ${d.name}", { gameSheet(d) }, full = true) {
    lobby = { if (net.session.room != null) roomSheet() }
    var stage = 0; var open = true
    for (k in 0..4) choice("${k + 1}. ${d.stages[k]}", null, k == 0) { stage = k; net.session.make(d, stage, open = open) }
    text("Bosqichni bossangiz xona ochiladi. Uni keyin ham almashtirish mumkin.")
    switch("Ochiq xona: ro‘yxatda ko‘rinadi", true) { open = it }
    if (d.net == Net.SCORE) { heading("Turnir"); row("🏆  Saralash turniri", "5 bosqich, har safar kuchli yarmi qoladi") { net.session.make(d, 0, cup = true, open = open) } }
}

internal fun SpaceScreen.roomSheet(results: List<Session.Place> = net.session.ranking) {
    val q = net.session; val r = q.room ?: return netSheet(); val d = Catalog.of(r.game) ?: return
    openSheet("${d.icon}  ${d.name}", { gamesSheet() }, full = true) {
        lobby = { if (net.session.room == null) netSheet() else if (gameView == null) roomSheet() }
        box.addView(act.label(r.code, 38f, Palette.amber).apply { gravity = Gravity.CENTER; letterSpacing = .25f; typeface = android.graphics.Typeface.DEFAULT_BOLD; contentDescription = "Xona kodi ${r.code}" }, LinearLayout.LayoutParams(MATCH, WRAP))
        text((if (r.open) "Ochiq xona" else "Yopiq xona, faqat kod bilan") + "  ·  ${r.count}/${r.max} kishi  ·  " + if (r.kind == "cup") "saralash turniri" else "${r.stage + 1}-bosqich: ${d.stages[r.stage]}").gravity = Gravity.CENTER
        if (!net.online) text("Aloqa uzildi, qayta ulanmoqda…", 15f, Palette.red)
        if (q.host) {
            val few = r.kind != "score" && r.count < 2; button(if (few) "Yana kamida bir kishi kerak" else "▶  Boshlash") { if (few) net.invite() else q.start() }
            if (r.kind != "cup") chips((0..4).map { "${it + 1}" to (it == r.stage) }) { q.stage(it) }
        } else { val me = q.people.firstOrNull { it.id == q.me }; button(if (me?.ready == true) "Tayyorman ✓" else "Tayyorman") { q.ready(me?.ready != true) }; text("Xona egasi boshlaydi.") }
        buttons("Taklif qilish" to { net.invite() }, "Chiqish" to { q.leave(); netSheet() })
        if (results.isNotEmpty()) { heading("Oxirgi natija"); for ((i, p) in results.withIndex()) text("${i + 1}. ${p.name}${if (p.id == q.me) " (siz)" else ""}   ${p.score} ochko", 15f, if (p.id == q.me) Palette.amber else Palette.text) }
        heading("O‘yinchilar")
        for (p in q.people) row((if (p.id == r.host) "👑 " else "") + FACES[p.face.coerceIn(0, FACES.size - 1)] + "  " + p.name + (if (p.id == q.me) " (siz)" else ""), if (!p.online) "aloqasi uzilgan" else if (p.ready || p.id == r.host) "tayyor" else "kutmoqda") { if (p.id != q.me) personSheet(p) }
        if (r.count > q.people.size) text("… va yana ${r.count - q.people.size} kishi")
        heading("Xabar"); chips(Session.PHRASES.map { it to false }) { q.say(it) }
    }
}
private fun SpaceScreen.personSheet(p: Session.Person): Unit = openSheet(p.name, { roomSheet() }, false) {
    row("Xabarlarini ko‘rsatmaslik", "Faqat sizga ko‘rinmaydi") { net.session.block(p.id); host.say("Endi xabarlari ko‘rinmaydi"); roomSheet() }
    row("Shikoyat qilish", "Uch kishi shikoyat qilsa, xonadan chiqariladi") { net.session.report(p.id); host.say("Shikoyat yuborildi"); roomSheet() }
    if (net.session.host) row("Xonadan chiqarish") { net.session.kick(p.id); roomSheet() }
}
internal val FACES = listOf("😀", "😎", "🦁", "🐯", "🦊", "🐼", "🐸", "🤖", "👻", "🐉", "🦄", "🐬")
internal fun SpaceScreen.phraseSheet(): Unit = openSheet("Xabar", tall = false) { chips(Session.PHRASES.take(8).map { it to false }) { net.session.say(it); closeSheet() }; chips(Session.PHRASES.drop(8).map { it to false }) { net.session.say(it + 8); closeSheet() } }
internal fun SpaceScreen.helpSheet(d: GameDef): Unit = openSheet(d.name, tall = false) { heading("Boshqaruv"); text(d.control, 15f, Palette.text); heading("Qoidalar"); text(d.rules, 15f, Palette.text) }

/** Qo'l bilan o'ynaladigan 3D o'yinni ro'yxatdagi tartib raqami bilan ochadi (0 — Qurish maydoni). */
internal fun SpaceScreen.openClassic(i: Int) { leaveGame(); openGame(Games.all[i].second) }


/** Konter AR o'yinchi belgisi: chop etib ko'krakka taqiladi yoki ikkinchi telefonda ko'rsatiladi. */
internal fun SpaceScreen.markerSheet(back: () -> Unit): Unit = openSheet("Mening belgim", back, full = true) {
    val code = prefs.tagCode; val bmp = Marker.bitmap(code, 900)
    text("Do‘stlar bilan Konter AR uchun: shu belgini A4 qog‘ozga butun bet qilib chop eting va ko‘krakka yopishtiring (yoki planshet/ikkinchi telefonda ochib taqing). Raqib kamerasi faqat shu belgini taniydi — belgisi yo‘q odamga o‘q tegmaydi.")
    box.addView(android.widget.ImageView(act).apply { setImageBitmap(bmp); adjustViewBounds = true; setPadding(act.dp(16), act.dp(8), act.dp(16), act.dp(8)) }, LinearLayout.LayoutParams(MATCH, WRAP))
    text("Kod: $code · 3–4 metrgacha o‘qiladi. Yorug‘ joyda, belgi buklanmasin.", 15f, Palette.amber)
    button("📤  Chop etish uchun yuborish (PNG)") {
        Thread({ runCatching {
            val dir = java.io.File(act.cacheDir, "share").apply { mkdirs() }; val f = java.io.File(dir, "3D-M1-belgi-$code.png"); f.outputStream().use { Marker.bitmap(code, 2048).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            val u = androidx.core.content.FileProvider.getUriForFile(act, "uz.m1.browser.files", f)
            post { runCatching { act.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Belgini yuborish")) } }
        } }, "M1-Marker-share").start()
    }
}

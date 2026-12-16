package uz.m1.core.net

import kotlin.math.min

/** Serverga ulangan qurilma. */
interface Link { fun send(text: String); fun close() }

/**
 * O'yin xonalari. Server — hakam: kim qaysi o'rinda, yurishlar tartibi, ochkolar va saralashni u belgilaydi.
 *
 * Xona turlari ([kind]): `turn` — navbatli (karta, shaxmat), `live` — jonli (poyga, jang), `score` — hamma bir vaqtda
 * bir xil bosqichni o'ynaydi va jadval jonli yangilanadi (1000 kishigacha), `cup` — beshta bosqichli saralash turniri.
 */
class Rooms(private val now: () -> Long = System::currentTimeMillis, private val random: java.util.Random = java.security.SecureRandom()) {
    class Player(val id: Int, val token: String) {
        var name = "O‘yinchi"; var face = 0; var link: Link? = null; var room: Room? = null; var lostAt = 0L
        var ready = false; var score = 0; var done = false; var out = false; var live = ""; var fresh = false; var seat = -1
        val blocked = HashSet<Int>(); val reports = HashSet<Int>()
        // Daqiqalik me'yor: spam va soxta natijaga qarshi.
        internal var budget = 120f; internal var budgetAt = 0L; internal var scoreAt = 0L; internal var strikes = 0
    }
    class Room(val code: String, val game: Int, var stage: Int, val kind: String, val max: Int, val open: Boolean, val rules: String, val cap: Int, var host: Int) {
        val people = LinkedHashMap<Int, Player>(); var playing = false; var seed = 0L; var startAt = 0L; var endAt = 0L
        val moves = ArrayList<String>(); val seats = ArrayList<Int>(); var round = 0; val banned = HashSet<Int>(); internal var rankAt = 0L; internal var dirty = false; internal var listAt = 0L; internal var listDirty = false
    }
    val players = HashMap<String, Player>(); val rooms = HashMap<String, Room>(); private var nextId = 1
    val online get() = players.values.count { it.link != null }
    var peak = 0; private set

    private fun code(): String { while (true) { val c = String(CharArray(5) { ABC[random.nextInt(ABC.length)] }); if (c !in rooms) return c } }
    private fun token() = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }
    private fun Player.tell(vararg f: Any) { link?.send(Wire.pack(*f)) }
    private fun Room.all(text: String, except: Int = -1) { for (p in people.values) if (p.id != except) p.link?.send(text) }

    /** Yangi ulanish: [session] eski bo'lsa, o'yinchi uzilgan joyidan davom etadi. */
    fun hello(link: Link, name: String, face: Int, session: String): Player {
        var p = players[session]
        if (p == null) { if (players.size >= LIMIT) { link.send(Wire.pack("err", "full", "Server to‘la")); throw IllegalStateException("to'la") }; p = Player(nextId++, token()); players[p.token] = p }
        else if (p.link !== link) p.link?.close()
        p.link = link; p.lostAt = 0; p.name = clean(name); p.face = face.coerceIn(0, 99); peak = maxOf(peak, online)
        p.tell("welcome", p.id, p.token, online, rooms.size)
        p.room?.let { r -> tellRoom(p, r); r.all(Wire.pack("back", p.id), p.id); if (r.playing) { begin(p, r, true); p.out.let { if (it) p.tell("out") } } }
        return p
    }
    fun lost(p: Player, link: Link) { if (p.link === link) { p.link = null; p.lostAt = now(); p.room?.all(Wire.pack("gone", p.id)) } }

    fun handle(p: Player, text: String) {
        val t = now(); p.budget = min(120f, p.budget + (t - p.budgetAt) * .06f); p.budgetAt = t; p.budget -= 1
        if (p.budget < 0) { if (p.strikes++ > 400) p.link?.close(); return }
        val f = Wire.split(text)
        fun s(i: Int) = f.getOrElse(i) { "" }
        fun n(i: Int) = s(i).toIntOrNull() ?: 0
        val r = p.room
        when (f[0]) {
            "ping" -> p.tell("pong", s(1), online, rooms.size)
            "rooms" -> { val g = s(1).toIntOrNull(); val l = rooms.values.filter { it.open && !it.playing && it.people.size < it.max && (g == null || it.game == g) }.sortedByDescending { it.people.size }.take(40); p.tell("rooms", *l.flatMap { listOf<Any>(it.code, it.game, it.stage, it.kind, it.people.size, it.max, it.people[it.host]?.name ?: "") }.toTypedArray()) }
            "make" -> { leave(p); make(p, n(1), n(2), s(3), n(4), s(5) == "1", s(6), n(7)) }
            "join" -> { val q = rooms[s(1).uppercase()]; if (q == null) p.tell("err", "none", "Bunday xona yo‘q") else enter(p, q) }
            "quick" -> { leave(p); val q = rooms.values.filter { it.open && it.game == n(1) && it.kind == s(3) && !it.playing && it.people.size < it.max }.maxByOrNull { it.people.size }; if (q != null) enter(p, q) else make(p, n(1), n(2), s(3), n(4), true, "", n(5)) }
            "leave" -> { leave(p); p.tell("left") }
            "ready" -> r?.let { p.ready = s(1) == "1"; it.listDirty = true; touch(it) }
            "stage" -> r?.let { if (it.host == p.id && !it.playing) { it.stage = n(1).coerceIn(0, 4); it.all(Wire.pack("stage", it.stage)) } }
            "start" -> r?.let { if (it.host == p.id && !it.playing) start(it) }
            "move" -> r?.let { if (it.playing && it.kind != "score" && it.kind != "cup" && !p.out && it.moves.size < 6000) { val m = Wire.pack("move", it.moves.size, p.id, s(1)); it.moves += m; it.all(m) } }
            "live" -> if (r != null && r.playing && s(1).length <= 400) { p.live = s(1); p.fresh = true }
            "score" -> if (r != null && r.playing && !p.out && !p.done) {
                // Ochko bosqich shiftidan oshmaydi va vaqtga nisbatan haddan tashqari tez o'smaydi.
                val v = n(1).coerceIn(0, r.cap); val past = ((t - r.startAt) / 1000f).coerceAtLeast(0f); val most = (r.cap * (past + 6) / 25f).toInt()
                if (v <= most) p.score = v else if (p.strikes++ > 60) p.out = true
                if (s(2) == "1") p.done = true; r.dirty = true
                if (p.done && r.people.values.all { it.done || it.out || it.link == null }) finish(r)
            }
            "say" -> r?.let { if (n(1) in 0..40) for (q in it.people.values) if (p.id !in q.blocked) q.link?.send(Wire.pack("say", p.id, n(1))) }
            "block" -> p.blocked += n(1)
            "report" -> r?.people?.get(n(1))?.let { q -> q.reports += p.id; if (q.reports.size >= maxOf(3, r.people.size / 3)) { r.banned += q.id; leave(q); q.tell("err", "kicked", "Shikoyatlar sababli xonadan chiqarildingiz") } }
            "kick" -> r?.let { if (it.host == p.id) it.people[n(1)]?.takeIf { q -> q !== p }?.let { q -> it.banned += q.id; leave(q); q.tell("err", "kicked", "Xona egasi chiqarib yubordi") } }
            "end" -> r?.let { if (it.host == p.id && it.playing && (it.kind == "turn" || it.kind == "live")) stop(it) }
        }
    }

    private fun make(p: Player, game: Int, stage: Int, kind: String, max: Int, open: Boolean, rules: String, cap: Int) {
        val k = if (kind in KINDS) kind else "score"
        val r = Room(code(), game.coerceIn(0, 999), stage.coerceIn(0, 4), k, max.coerceIn(2, if (k == "turn") 8 else if (k == "live") 100 else 1000), open, rules.take(200), cap.coerceIn(1, 1_000_000), p.id)
        rooms[r.code] = r; enter(p, r)
    }
    private fun enter(p: Player, r: Room) {
        if (p.room === r) { tellRoom(p, r); return }
        when { p.id in r.banned -> { p.tell("err", "banned", "Bu xonaga kira olmaysiz"); return }; r.people.size >= r.max -> { p.tell("err", "full", "Xona to‘la"); return }; r.playing && r.kind != "score" -> { p.tell("err", "late", "O‘yin boshlangan. Keyingisini kuting"); return } }
        leave(p); p.room = r; p.ready = false; p.score = 0; p.done = false; p.out = false; p.live = ""; p.seat = -1; p.reports.clear(); r.people[p.id] = p
        tellRoom(p, r); r.listDirty = true; touch(r); if (r.playing) begin(p, r, false)
    }
    fun leave(p: Player) {
        val r = p.room ?: return; p.room = null; r.people.remove(p.id)
        if (r.people.isEmpty()) { rooms.remove(r.code); return }
        r.all(Wire.pack("gone", p.id)); if (r.host == p.id) { r.host = (r.people.values.firstOrNull { it.link != null } ?: r.people.values.first()).id; r.all(Wire.pack("host", r.host)) }
        r.listDirty = true; touch(r); if (r.playing && (r.kind == "score" || r.kind == "cup") && r.people.values.all { it.done || it.out || it.link == null }) finish(r)
    }
    private fun tellRoom(p: Player, r: Room) { p.tell("room", r.code, r.game, r.stage, r.kind, r.max, r.host, if (r.open) 1 else 0, r.rules, r.people.size); p.link?.send(list(r, p)) }
    /** Ro'yxat: katta xonada faqat dastlabki 60 kishi yuboriladi, jami soni alohida. */
    private fun list(r: Room, me: Player? = null): String { val l = r.people.values.take(60).toMutableList(); if (me != null && me !in l) l += me; return Wire.pack("people", r.people.size, *l.flatMap { listOf<Any>(it.id, it.name, it.face, if (it.ready) 1 else 0, if (it.link != null) 1 else 0) }.toTypedArray()) }
    private fun touch(r: Room) { val t = now(); if (r.listDirty && (r.people.size <= 12 || t - r.listAt > 700)) { r.listDirty = false; r.listAt = t; r.all(list(r)) } }

    private fun start(r: Room) {
        if (r.kind != "score" && r.people.size < 2) { r.people[r.host]?.tell("err", "few", "Kamida ikki kishi kerak"); return }
        r.playing = true; r.seed = random.nextLong() ushr 12; r.startAt = now() + 3500; r.endAt = if (r.kind == "score" || r.kind == "cup") r.startAt + ROUND else 0; r.moves.clear(); r.seats.clear()
        for (p in r.people.values) { p.score = 0; p.done = false; p.live = ""; p.fresh = false; if (r.round == 0) p.out = false; if (!p.out) { p.seat = r.seats.size; r.seats += p.id } }
        for (p in r.people.values) begin(p, r, false)
    }
    private fun begin(p: Player, r: Room, again: Boolean) {
        val seats = if (r.kind == "turn" || r.kind == "live") r.seats.joinToString(",") else ""
        p.tell("begin", r.seed, maxOf(0, r.startAt - now()), r.stage, r.round, seats, if (r.endAt > 0) maxOf(0, r.endAt - now()) else 0, if (p.out) 1 else 0, if (again) 1 else 0)
        if (again) r.moves.forEach { p.link?.send(it) }
    }
    private fun ranking(r: Room) = r.people.values.filter { !it.out }.sortedByDescending { it.score }
    private fun rank(r: Room) {
        val l = ranking(r); val top = l.take(10).flatMap { listOf<Any>(it.id, it.name, it.score, if (it.done) 1 else 0) }.toTypedArray()
        val place = HashMap<Int, Int>(); l.forEachIndexed { i, p -> place[p.id] = i + 1 }
        for (p in r.people.values) p.tell("rank", l.size, place[p.id] ?: 0, p.score, *top)
    }
    private fun finish(r: Room) {
        rank(r); val l = ranking(r)
        // Turnir: har bosqichda kuchli yarmi qoladi, beshinchi bosqich — final.
        if (r.kind == "cup" && r.round < 4 && l.size > 1) {
            val keep = maxOf(1, (l.size + 1) / 2); l.drop(keep).forEach { it.out = true; it.tell("out") }
            r.round++; r.stage = r.round; r.all(Wire.pack("next", r.round, keep)); start(r); return
        }
        stop(r)
    }
    private fun stop(r: Room) {
        val l = ranking(r); r.playing = false; r.round = 0; for (p in r.people.values) p.ready = false
        r.all(Wire.pack("end", *l.take(10).flatMap { listOf<Any>(it.id, it.name, it.score) }.toTypedArray())); r.listDirty = true; touch(r)
    }

    private var tick = 0
    /** Sekundiga 15 marta: jonli holatlar, jadval, uzilganlar. */
    fun tick() {
        val t = now(); tick++
        for (r in rooms.values.toList()) {
            if (r.playing && r.kind == "live") live(r)
            if (r.playing && r.dirty && t - r.rankAt > if (r.people.size > 200) 1500 else 600) { r.dirty = false; r.rankAt = t; rank(r) }
            if (r.playing && r.endAt > 0 && t > r.endAt) finish(r)
            touch(r)
        }
        if (tick % 15 == 0) for (p in players.values.toList()) if (p.link == null && t - p.lostAt > GRACE) { leave(p); players.remove(p.token) }
    }
    /** Har kim faqat o'ziga tegishli eng ko'pi 24 kishining holatini oladi: katta xonada ham trafik oshib ketmaydi. */
    private fun live(r: Room) {
        val moved = r.people.values.filter { it.fresh }; if (moved.isEmpty()) return
        if (r.people.size <= 25) { val s = Wire.pack("lives", *moved.flatMap { listOf<Any>(it.id, it.live) }.toTypedArray()); r.all(s) }
        else { val all = r.people.values.toList(); for ((i, p) in all.withIndex()) { val l = List(24) { all[(i + 1 + (it + tick * 24) % (all.size - 1)) % all.size] }.distinct(); p.tell("lives", *l.flatMap { listOf<Any>(it.id, it.live) }.toTypedArray()) } }
        moved.forEach { it.fresh = false }
    }

    companion object {
        const val LIMIT = 5000; const val GRACE = 45_000L; const val ROUND = 185_000L
        private const val ABC = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; val KINDS = setOf("turn", "live", "score", "cup")
        private val BAD = listOf("admin", "fuck", "shit", "porn", "xуй", "хуй", "пизд", "бля", "jalab", "qanjiq", "sik")
        fun clean(n: String): String { val s = n.filter { it.isLetterOrDigit() || it in " _-’ʻ‘." }.trim().take(18); return if (s.length < 2 || BAD.any { it in s.lowercase() }) "O‘yinchi" else s }
    }
}

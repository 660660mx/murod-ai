package uz.m1.core.net

import uz.m1.core.games.*

/**
 * O'yinchining xonadagi holati: serverdan kelgan xabarlarni o'yinga, o'yindagi natijani serverga uzatadi.
 * Ekran bilan bog'liq emas, shuning uchun telefonsiz ham to'liq sinaladi.
 */
class Session(private val out: (Array<out Any>) -> Unit) {
    class RoomInfo(val code: String, val game: Int, val stage: Int, val kind: String, val count: Int, val max: Int, val host: String)
    class Room(val code: String, val game: Int, var stage: Int, val kind: String, val max: Int, var host: Int, val open: Boolean) { var count = 1 }
    class Person(val id: Int, val name: String, val face: Int, val ready: Boolean, var online: Boolean)
    class Place(val id: Int, val name: String, val score: Int, val done: Boolean)

    var me = 0; private set
    var online = 0; private set
    var rooms = emptyList<RoomInfo>(); private set
    var room: Room? = null; private set
    var people = emptyList<Person>(); private set
    var ranking = emptyList<Place>(); private set
    var total = 0; private set
    var place = 0; private set
    /** Saralashdan chiqib ketdi. */
    var dropped = false; private set
    var round = 0; private set
    var game: StageGame? = null; private set
    /** O'yin tugash vaqti, ms; 0 — cheklanmagan. */
    var endAt = 0L; private set
    val host get() = room?.host == me && me != 0
    val blocked = HashSet<Int>()

    var changed: () -> Unit = {}; var began: (StageGame) -> Unit = {}; var ended: (List<Place>) -> Unit = {}; var said: (Person, Int) -> Unit = { _, _ -> }; var note: (String) -> Unit = {}

    private val finished = HashSet<Int>(); private var seats = emptyList<Int>(); private var gone = HashMap<Int, Long>(); private var lastLive = 0L; private var lastScore = -1; private var scoreAt = 0L; private var doneSent = false; private var endSent = false; private var now = 0L
    private fun send(vararg f: Any) = out(f)

    fun list(game: Int? = null) = if (game == null) send("rooms") else send("rooms", game)
    fun make(d: GameDef, stage: Int, cup: Boolean = false, max: Int = 0, open: Boolean = true) = send("make", d.id, if (cup) 0 else stage, kind(d, cup), size(d, max), if (open) 1 else 0, "", d.cap)
    fun quick(d: GameDef, stage: Int = 0) = send("quick", d.id, stage, kind(d, false), size(d, 0), d.cap)
    fun join(code: String) = send("join", code.trim().uppercase())
    fun leave() { send("leave"); drop() }
    fun ready(on: Boolean) = send("ready", if (on) 1 else 0)
    fun stage(k: Int) = send("stage", k)
    fun start() = send("start")
    fun stop() = send("end")
    fun say(k: Int) = send("say", k)
    fun kick(id: Int) = send("kick", id)
    fun block(id: Int) { blocked += id; send("block", id) }
    fun report(id: Int) { block(id); send("report", id) }
    private fun kind(d: GameDef, cup: Boolean) = if (cup) "cup" else d.net.key
    private fun size(d: GameDef, max: Int) = if (max > 0) max.coerceIn(2, d.most) else d.most
    private fun drop() { room = null; people = emptyList(); ranking = emptyList(); game = null; dropped = false; seats = emptyList(); finished.clear(); gone.clear(); changed() }

    /** Server xabari. Asosiy oqimda chaqiriladi. */
    fun take(text: String, nowMs: Long) {
        now = nowMs; val f = Wire.split(text); fun s(i: Int) = f.getOrElse(i) { "" }
        fun n(i: Int) = s(i).toIntOrNull() ?: 0
        when (f[0]) {
            "welcome" -> { if (me != 0 && me != n(1)) drop(); me = n(1); online = n(3); for (b in blocked) send("block", b); changed() }
            "pong" -> if (online != n(2)) { online = n(2); changed() }
            "rooms" -> { rooms = f.drop(1).chunked(7).filter { it.size == 7 }.map { RoomInfo(it[0], it[1].toIntOrNull() ?: 0, it[2].toIntOrNull() ?: 0, it[3], it[4].toIntOrNull() ?: 0, it[5].toIntOrNull() ?: 0, it[6]) }.filter { Catalog.of(it.game) != null }; changed() }
            "room" -> { if (room?.code != s(1)) { ranking = emptyList(); game = null; dropped = false }; room = Room(s(1), n(2), n(3), s(4), n(5), n(6), s(7) == "1").also { it.count = n(9) }; changed() }
            "people" -> { room?.count = n(1); people = f.drop(2).chunked(5).filter { it.size == 5 }.map { Person(it[0].toIntOrNull() ?: 0, it[1], it[2].toIntOrNull() ?: 0, it[3] == "1", it[4] == "1") }; changed() }
            "host" -> { room?.host = n(1); changed() }
            "stage" -> { room?.stage = n(1); changed() }
            "gone" -> { people.firstOrNull { it.id == n(1) }?.online = false; gone[n(1)] = now; changed() }
            "back" -> { people.firstOrNull { it.id == n(1) }?.online = true; gone.remove(n(1)); changed() }
            "begin" -> begin(f)
            "move" -> move(n(2), s(3))
            "lives" -> game?.let { g -> for ((id, v) in f.drop(1).chunked(2).filter { it.size == 2 }) { val k = id.toIntOrNull() ?: continue; if (k != me) rival(g, k).let { it.data = v; it.seen = g.time } } }
            "rank" -> { total = n(1); place = n(2); ranking = places(f.drop(4), 4); game?.let { g -> for (p in ranking) if (p.id != me) rival(g, p.id).points = p.score }; changed() }
            "next" -> { round = n(1); note("${n(1) + 1}-bosqich. ${n(2)} kishi qoldi") }
            "out" -> { dropped = true; note("Siz saralashdan chiqdingiz, o‘yinni kuzatishingiz mumkin"); changed() }
            "end" -> { val l = places(f.drop(1), 3); ranking = l; game = null; round = 0; dropped = false; ended(l); changed() }
            "say" -> people.firstOrNull { it.id == n(1) }?.let { if (it.id !in blocked) said(it, n(2)) }
            "left" -> drop()
            "err" -> { if (s(1) == "kicked") drop(); note(s(2)) }
        }
    }
    private fun places(l: List<String>, w: Int) = l.chunked(w).filter { it.size == w }.map { Place(it[0].toIntOrNull() ?: 0, it[1], it[2].toIntOrNull() ?: 0, w == 4 && it[3] == "1") }
    private fun rival(g: StageGame, id: Int) = g.rivals.getOrPut(id) { StageGame.Rival(id, people.firstOrNull { it.id == id }?.name ?: "O‘yinchi") }

    private fun begin(f: List<String>) {
        val r = room ?: return; val d = Catalog.of(r.game) ?: return; fun n(i: Int) = f.getOrElse(i) { "" }.toLongOrNull() ?: 0L
        r.stage = n(3).toInt(); round = n(4).toInt(); seats = f.getOrElse(5) { "" }.split(",").mapNotNull { it.toIntOrNull() }; endAt = if (n(6) > 0) now + n(6) else 0; dropped = n(7) == 1L; finished.clear(); gone.clear(); doneSent = false; endSent = false; lastScore = -1; ranking = emptyList()
        if (dropped) { game = null; changed(); return }
        val g = d.make(d); g.stage = r.stage.coerceIn(0, 4); g.seed = n(1)
        if (r.kind == "turn" || r.kind == "live") { g.netSeats = seats; g.mySeat = seats.indexOf(me).coerceAtLeast(0); for (p in seats) if (p != me) rival(g, p); g.send = { m -> send("move", m) } }
        g.reset(); g.countdown = (n(2) / 1000f).coerceIn(0f, 6f); game = g; began(g); changed()
    }
    private fun move(from: Int, m: String) {
        val g = game ?: return
        when {
            m == "done" -> finished += from
            // Chiqib ketgan o'yinchini faqat xona egasi e'lon qiladi: hamma telefonda shu lahzada kompyuterga o'tadi.
            m.startsWith("bye:") -> if (from == room?.host) m.drop(4).toIntOrNull()?.let { finished += it; g.receive(it, "bye") }
            g is Turns<*> || from != me -> g.receive(from, m)
        }
    }
    /** Har kadrda: jonli holat va ochkoni yuboradi, uzilganlarni kuzatadi. */
    fun frame(nowMs: Long) {
        now = nowMs; val g = game ?: return; val r = room ?: return; val over = g.state != StageGame.State.PLAY
        if (r.kind == "live" && g.countdown <= 0 && now - lastLive > 66) { lastLive = now; g.live?.let { send("live", it) } }
        if ((r.kind == "score" || r.kind == "cup") && !doneSent && g.countdown <= 0) { if (over) { doneSent = true; send("score", g.points, 1) } else if (g.points != lastScore && now - scoreAt > 900) { scoreAt = now; lastScore = g.points; send("score", g.points, 0) } }
        if (r.kind == "turn" || r.kind == "live") {
            if (over && !doneSent) { doneSent = true; send("move", "done") }
            if (host && !endSent) { for ((id, t) in gone) if (id in seats && id !in finished && now - t > WAIT) { finished += id; send("move", "bye:$id") }; if (seats.isNotEmpty() && seats.all { it in finished }) { endSent = true; send("end") } }
        }
    }
    fun relinked() { (game as? Turns<*>)?.unlock() }

    companion object {
        const val WAIT = 20_000L
        /** Suhbat faqat tayyor iboralar bilan: haqorat va reklama bo'lmaydi. */
        val PHRASES = listOf("Salom! 👋", "Omad! 🍀", "Zo‘r yurish! 👏", "Boshladikmi?", "Bir daqiqa ⏳", "Yana o‘ynaymizmi?", "Rahmat! 🙏", "Voy-bo‘y! 😮", "😂", "😎", "👍", "❤️", "Shoshmang", "Navbat sizda", "Ajoyib o‘yin!", "Xayr! 👋")
    }
}

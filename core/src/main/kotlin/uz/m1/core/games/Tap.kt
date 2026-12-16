package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.hypot
import kotlin.math.min

enum class Genre(val title: String, val icon: String) { ADVENTURE("Sarguzasht", "🌲"), SHOOTER("Otishma", "🎯"), RACE("Poyga", "🚗"), SPORT("Sport", "⚽"), STRATEGY("Strategiya", "🏰"), CARD("Karta", "♠"), LOGIC("Mantiq", "♟"), ARCADE("Arkada", "👾"), RPG("Rolli", "⚔️"), FIGHT("Jang", "🔥"), CLASSIC("Klassik", "🏆") }

/** Tarmoqda o'ynash turi: navbatma-navbat, jonli yoki bir xil bosqichda ochko bellashuvi. */
enum class Net(val key: String, val most: Int) { TURN("turn", 4), LIVE("live", 16), SCORE("score", 1000) }

/** Katalogdagi bitta o'yin. */
class GameDef(
    val id: Int, val name: String, val genre: Genre, val icon: String, val about: String, val control: String, val rules: String, val stages: List<String>,
    val net: Net = Net.SCORE, val seats: IntRange = 1..1, val cap: Int = 1000, val make: (GameDef) -> StageGame,
) {
    /** Bitta xonaga sig'adigan eng ko'p odam. */
    val most get() = if (net == Net.SCORE) 1000 else if (net == Net.TURN) seats.last else if (genre == Genre.FIGHT) 2 else net.most
    /** Server biladigan qisqa nom. */
    val key get() = "g$id"
    fun start(stage: Int = 0, seed: Long = System.nanoTime(), hard: Int = 1): StageGame = make(this).also { it.stage = stage; it.seed = seed; it.hard = hard; it.reset() }
}

/** Bosib o'ynaladigan o'yinlar: nur eng yaqin nishonga o'zi tortiladi, aniq mo'ljallash shart emas. */
abstract class TapGame(def: GameDef) : StageGame(def) {
    class Spot(val id: Int, val at: Vec3, val r: Float)
    class Key(val id: String, val label: String, val at: Vec3, val w: Float, val h: Float, val color: FloatArray)
    protected val spots = ArrayList<Spot>(); protected val keys = ArrayList<Key>()
    /** Ko'rsatkich ostidagi nishon; -1 — yo'q. */
    protected var hover = -1; private set
    protected var hoverKey: String? = null; private set
    override val needWide get() = .46f; override val needTall get() = .46f
    override val ground: Float? = null
    override val place get() = Place.SWEET
    override val haze get() = Vec3(.10f, .12f, .18f)
    override val light get() = Vec3(1.35f, 1.3f, 1.22f)
    /** Nishonlarni har kadr o'yin belgilaydi. */
    protected abstract fun targets()
    protected open fun tap(id: Int) {}
    protected open fun key(id: String) {}
    protected open fun tick(dt: Float) {}
    protected open val magnet get() = 1.5f
    override val showRing get() = magnet > 0
    protected var cursor: Vec3? = null; private set
    protected open val plane get() = 0f

    override fun play(i: GameInput) {
        tick(i.dt); if (state != State.PLAY) return
        spots.clear(); keys.clear(); targets(); aim(i.view)
        if (c.press) { val k = hoverKey; if (k != null) { play(Sound.CLICK); key(k) } else if (hover >= 0) tap(hover) }
    }
    private fun aim(v: View3) {
        hover = -1; hoverKey = null; val ray = c.ray; if (!c.on || ray == null) { cursor = null; return }
        cursor = onPlane(ray, plane); val at = v.project(ray.at(1f)) ?: return; var best = 9f
        fun test(p: Vec3, r: Float, use: () -> Unit) { val q = v.project(p) ?: return; val e = v.project(p + camera.rot.rotate(Vec3(r, 0f, 0f))) ?: return; val d = hypot(q.x - at.x, q.y - at.y) / hypot(e.x - q.x, e.y - q.y).coerceAtLeast(1f); if (d < best && d < magnet) { best = d; use() } }
        for (s in spots) test(s.at, s.r) { hover = s.id; hoverKey = null }
        for (k in keys) { val q = v.project(k.at) ?: continue; val e = v.project(k.at + camera.rot.rotate(Vec3(k.w / 2, 0f, 0f))) ?: continue; val u = v.project(k.at + camera.rot.rotate(Vec3(0f, k.h / 2, 0f))) ?: continue
            val d = maxOf(kotlin.math.abs(q.x - at.x) / (e.x - q.x).coerceAtLeast(1f), kotlin.math.abs(q.y - at.y) / kotlin.math.abs(u.y - q.y).coerceAtLeast(1f)); if (d < 1.25f && d * .9f < best) { best = d * .9f; hoverKey = k.id; hover = -1 } }
    }
    protected fun paintKeys() { for (k in keys) { val on = k.id == hoverKey; val q = camera.rot; put(Kit.SOFT, k.at, k.color, Vec3(k.w, k.h, k.h * .22f), q, rough = .45f, glow = if (on) .75f else .12f); text(k.label, k.at + q.rotate(Vec3(0f, 0f, k.h * .13f)), k.h * .52f, WHITE, q, 1f, k.w * .90f) } }
    /** Tugmalar qatori: sig'magani keyingi qatorga o'tadi. */
    protected fun keyRow(list: List<Triple<String, String, FloatArray>>, center: Vec3, wide: Float, h: Float, per: Int = 5) {
        val rows = list.chunked(per); for ((r, row) in rows.withIndex()) { val w = min(wide / row.size, h * 4.2f); for ((i, k) in row.withIndex()) keys += Key(k.first, k.second, center + camera.rot.rotate(Vec3((i - (row.size - 1) / 2f) * w, (rows.size - 1 - r) * h * 1.18f, 0f)), w * .94f, h, k.third) }
    }
}

/**
 * Navbatli o'yin qoidalari: holat to'liq, nusxalanadi va urug'dan bir xil takrorlanadi. Shu tufayli tarmoqdagi
 * hamma telefon faqat yurishlarni almashadi, kompyuter o'rnidagi o'yinchini esa har telefon bir xil hisoblaydi.
 */
abstract class Rules {
    abstract val seats: Int
    abstract val turn: Int
    abstract val over: Boolean
    abstract fun legal(): List<String>
    abstract fun play(m: String)
    abstract fun copy(): Rules
    /** Yakunda kim qancha yutdi: katta — yaxshi. */
    abstract fun worth(seat: Int): Float
    /** Yopiq kartalarni boshqalar orasida qayta tarqatadi: kompyuter ko'rmagan kartasini bilmaydi. */
    open fun blind(seat: Int, r: kotlin.random.Random) {}
    /** Hisob-kitobsiz tayyor javob (savdo, tikish) yoki null. */
    open fun quick(r: kotlin.random.Random): String? = null
    open val depth get() = 400
    /** Bitta qo'l (tarqatish) raqami: sinov o'yini shu qo'l oxirigacha boradi. */
    open val lap get() = 0

    /** Monte-Karlo: har yurishdan keyin o'yin tasodifiy oxirigacha o'ynab ko'riladi. */
    open fun think(level: Int, r: kotlin.random.Random): String {
        val all = legal(); if (all.size == 1) return all[0]; quick(r)?.let { if (it in all) return it }
        if (level <= 0 && r.nextInt(3) == 0) return all[r.nextInt(all.size)]
        val me = turn; val sum = FloatArray(all.size); val n = intArrayOf(5, 16, 34, 60)[level.coerceIn(0, 3)]
        repeat(n) { val base = copy(); base.blind(me, r); for ((k, m) in all.withIndex()) { val g = base.copy(); if (m !in g.legal()) { sum[k] -= .2f; continue }; val lap0 = g.lap; g.play(m); var left = g.depth; while (!g.over && g.lap == lap0 && left-- > 0) { val l = g.legal(); if (l.isEmpty()) break; g.play(g.quick(r)?.takeIf { it in l } ?: l[r.nextInt(l.size)]) }; sum[k] += g.worth(me) } }
        return all[sum.indices.maxByOrNull { sum[it] }!!]
    }
}

/** Navbatli o'yin stoli: kompyuter raqiblar fonda o'ylaydi, tarmoqda yurishlar serverdagi tartibda bajariladi. */
abstract class Turns<R : Rules>(def: GameDef) : TapGame(def) {
    protected lateinit var g: R
    protected abstract fun deal(r: kotlin.random.Random, seats: Int): R
    protected open val seatsWanted get() = def.seats.last
    protected val me get() = if (online) mySeat else 0
    protected val online get() = netSeats.size > 1
    private val inbox = ArrayDeque<Pair<Int, String>>(); private val bots = HashSet<Int>(); private var thinking = false; private var token = 0; private var waitFor = 0f; private var moves = 0; private var sent = -1
    protected var lastMove = ""; protected var lastSeat = -1; protected var sinceMove = 9f; protected var endIn = 0f
    protected open val pace get() = .75f
    /** Natijani ko'rsatib turish uchun keyingi yurish shuncha kutadi. */
    protected fun waitFor(s: Float) { waitFor = maxOf(waitFor, s) }
    protected val skill get() = if (online) 2 else listOf(0, 1, 1, 2, 3)[stage].let { (it + hard - 1).coerceIn(0, 3) }
    override fun build() { token++; thinking = false; inbox.clear(); bots.clear(); moves = 0; sent = -1; lastMove = ""; lastSeat = -1; sinceMove = 9f; waitFor = .8f; endIn = 1.6f; g = deal(rnd, if (online) netSeats.size.coerceIn(def.seats.first, def.seats.last) else seatsWanted); if (online) for (s in netSeats.size until g.seats) bots += s; fresh() }
    protected open fun fresh() {}
    protected fun name(seat: Int) = if (seat == me) "Siz" else if (online && seat < netSeats.size) rivals[netSeats[seat]]?.name ?: "O‘yinchi" else BOTS[(seat + stage * 2) % BOTS.size]
    fun human(seat: Int) = seat !in bots && (if (online) seat < netSeats.size else seat == 0)
    /** Chiqib ketgan odam o'rnini kompyuter egallaydi; xabar ham yurishlar navbatida turadi. */
    override fun receive(from: Int, data: String) { val s = netSeats.indexOf(from); if (s >= 0) inbox += s to data }
    /** Aloqa uzilib tiklansa, yuborilmay qolgan yurishni qaytadan qilish mumkin. */
    fun unlock() { sent = -1 }
    val over get() = g.over
    /** Ikki telefondagi holat bir xilligini tekshirish uchun. */
    val result get() = (0 until g.seats).map { g.worth(it) }
    protected val mine get() = state == State.PLAY && !g.over && g.turn == me && human(me) && sent != moves && waitFor <= 0
    protected fun commit(m: String) { if (!mine || m !in g.legal()) return; if (online) { sent = moves; send?.invoke(m) } else apply(m) }
    private fun apply(m: String) { val s = g.turn; lastMove = m; lastSeat = s; sinceMove = 0f; before(s, m); g.play(m); moves++; waitFor = pace * .35f; if (g.over) endIn = 2.6f; after(s, m) }
    protected open fun before(seat: Int, m: String) {}
    protected open fun after(seat: Int, m: String) { play(Sound.TURN) }
    override fun tick(dt: Float) {
        sinceMove += dt; waitFor -= dt; if (inbox.size > 2) waitFor = 0f // qayta ulanganda o'tgan yurishlar tez bajariladi
        if (g.over) { endIn -= dt; if (endIn <= 0) finish(); return }
        while (inbox.isNotEmpty() && inbox.first().second == "bye") bots += inbox.removeFirst().first
        if (waitFor > 0) return; val t = g.turn
        if (human(t)) { if (online && inbox.isNotEmpty()) { val (s, m) = inbox.first(); if (m == "bye") { inbox.removeFirst(); bots += s } else if (s == t) { inbox.removeFirst(); if (m in g.legal()) apply(m) } else inbox.removeFirst() } }
        else if (!thinking) { thinking = true; val k = g.copy(); val mark = token; val r = kotlin.random.Random(seed * 7 + moves); val l = skill
            background { val m = k.think(l, r); { if (mark == token) { thinking = false; apply(m); waitFor(pace) } } } }
    }
    protected open fun finish() { val w = (0 until g.seats).map { g.worth(it) }; val best = w[me] >= w.max() - 1e-4f; if (best) win(if (w.count { it >= w.max() - 1e-4f } > 1) 400 else 700 + stage * 60) else { add((200 * (1 - w.count { it > w[me] }.toFloat() / g.seats)).toInt()); lose() } }
    /** Boshqa o'yinchi uchun avtomatik yurish (sinov va "o'zi o'ynasin" tugmasi). */
    fun auto() { if (mine) commit(g.think(1, kotlin.random.Random(moves.toLong()))) }
    companion object { val BOTS = listOf("Sardor", "Malika", "Jasur", "Nilufar", "Bekzod", "Kamola", "Otabek", "Dilnoza", "Rustam", "Zilola") }
}

/** Yo'nalish ishorasi: chimchilab tortish yoki qo'lni shunchaki siltash. 0 o'ng, 1 yuqori, 2 chap, 3 past. */
class Swipe {
    private var ax = 0f; private var ay = 0f; private var held = false; private var px = 0f; private var py = 0f; private var rest = 0f; private var was = false
    fun read(c: Control, dt: Float): Int {
        rest -= dt; var out = -1; fun dir(x: Float, y: Float) = if (kotlin.math.abs(x) > kotlin.math.abs(y)) (if (x > 0) 0 else 2) else if (y > 0) 1 else 3
        if (c.on && c.act) { if (!held) { ax = c.x; ay = c.y; held = true }; if (hypot(c.x - ax, c.y - ay) > .20f) { out = dir(c.x - ax, c.y - ay); ax = c.x; ay = c.y; rest = .35f } } else held = false
        // Siltashdan keyin qo'l orqaga qaytadi: qaytish harakati hisobga olinmaydi.
        if (out < 0 && c.on && was && !c.act && rest <= 0) { val vx = (c.x - px) / dt.coerceAtLeast(.004f); val vy = (c.y - py) / dt.coerceAtLeast(.004f); if (hypot(vx, vy) > 3.4f) { out = dir(vx, vy); rest = .55f } }
        px = c.x; py = c.y; was = c.on; return out
    }
}

package uz.m1.core.games

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Karta raqami: mast * 13 + (qiymat - 2); qiymat 2..14, tuz — 14. Mastlar: ♠ ♥ ♦ ♣. */
object Cards {
    const val SUITS = "♠♥♦♣"
    fun suit(c: Int) = c / 13
    fun rank(c: Int) = c % 13 + 2
    fun of(s: Int, r: Int) = s * 13 + r - 2
    fun face(c: Int) = when (val r = rank(c)) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> "$r" }
    fun name(c: Int) = face(c) + SUITS[suit(c)]
    fun deck(low: Int) = (0..3).flatMap { s -> (low..14).map { of(s, it) } }
}

/** Karta o'yinlari uchun umumiy holat: qo'llar, stol, koloda va hisob. Yurishlar: "c12" — karta, qolganlari — tugma. */
abstract class CardRules(override val seats: Int, protected var seed: Long, val deals: Int) : Rules() {
    var hands = Array(seats) { ArrayList<Int>() }; var stock = ArrayList<Int>()
    /** Stoldagi kartalar va ularni kim qo'ygani. */
    var table = ArrayList<Int>(); var by = ArrayList<Int>()
    /** Oxirgi yig'ilgan qo'l: ko'rsatib turish uchun. */
    var last = ArrayList<Int>(); var lastBy = ArrayList<Int>()
    var score = IntArray(seats); var v = IntArray(32); var cur = 0; var dealNo = 0; var trump = -1; var note = ""; var done = false
    override val turn get() = cur
    override val over get() = done
    protected abstract fun blank(): CardRules
    override fun copy(): Rules = blank().also { o -> for (i in 0 until seats) { o.hands[i].clear(); o.hands[i].addAll(hands[i]) }; o.stock = ArrayList(stock); o.table = ArrayList(table); o.by = ArrayList(by); o.last = ArrayList(last); o.lastBy = ArrayList(lastBy); o.score = score.copyOf(); o.v = v.copyOf(); o.cur = cur; o.dealNo = dealNo; o.trump = trump; o.note = note; o.done = done; o.seed = seed }
    override val depth get() = 260
    override val lap get() = dealNo
    /** Shu o'yinchi qo'lini hammaga ochib qo'ygan. */
    open fun open(seat: Int) = false
    open fun team(seat: Int) = seat
    open fun label(m: String) = m
    open fun info(seat: Int) = "${score[seat]}"
    open val title get() = ""
    /** Qaysi qo'ldan yuriladi: odatda navbatdagining o'zi. */
    open val from get() = cur
    protected fun shuffle(low: Int): ArrayList<Int> { seed = seed * 6364136223846793005L + 1442695040888963407L; return ArrayList(Cards.deck(low).shuffled(Random(seed))) }
    protected fun give(seat: Int, n: Int) { repeat(n) { if (stock.isNotEmpty()) hands[seat] += stock.removeAt(stock.size - 1) }; sort(seat) }
    protected open fun sort(seat: Int) { hands[seat].sortWith(compareBy({ if (Cards.suit(it) == trump) 9 else listOf(0, 1, 3, 2)[Cards.suit(it)] }, { Cards.rank(it) })) }
    protected fun card(m: String) = m.drop(1).toInt()
    protected fun next(s: Int) = (s + 1) % seats
    override fun worth(seat: Int): Float { val mine = score[seat].toFloat(); val other = (0 until seats).filter { team(it) != team(seat) }; return mine - (if (other.isEmpty()) 0f else other.map { score[it] }.average().toFloat()) }
    protected open val fixed get() = 0
    override fun blind(seat: Int, r: Random) {
        val who = (0 until seats).filter { it != seat && !open(it) }; val pool = ArrayList<Int>(); for (w in who) pool += hands[w]; for (k in fixed until stock.size) pool += stock[k]; pool.shuffle(r); var k = 0
        for (w in who) for (j in hands[w].indices) hands[w][j] = pool[k++]; for (j in fixed until stock.size) stock[j] = pool[k++]
    }
}

// ======================== Yurish yig'ish o'yinlari ========================

abstract class TrickRules(seats: Int, seed: Long, deals: Int) : CardRules(seats, seed, deals) {
    /** Shu qo'lda yig'ilgan yurishlar va ochkolar. */
    var tricks = IntArray(seats); var pts = IntArray(seats); var led = false
    override fun copy(): Rules = (super.copy() as TrickRules).also { it.tricks = tricks.copyOf(); it.pts = pts.copyOf(); it.led = led }
    /** 0 — savdo, 1 — tashlash, 2 — o'yin. */
    var phase: Int get() = v[0]; set(x) { v[0] = x }
    protected open fun power(c: Int) = Cards.rank(c)
    protected open fun value(c: Int) = 0
    protected fun beats(a: Int, b: Int): Boolean { val sa = Cards.suit(a); val sb = Cards.suit(b); return if (sa == sb) power(b) > power(a) else sb == trump }
    protected fun winning(): Int { var w = 0; for (i in 1 until table.size) if (beats(table[w], table[i])) w = i; return w }
    protected open fun plays(seat: Int): List<Int> { val h = hands[seat]; if (table.isEmpty()) return h; val s = Cards.suit(table[0]); return h.filter { Cards.suit(it) == s }.ifEmpty { must(h) } }
    protected open fun must(h: List<Int>): List<Int> = h
    protected abstract fun taken(w: Int, cards: List<Int>)
    protected abstract fun endDeal()
    protected open fun led(seat: Int, c: Int) {}
    protected fun put(c: Int) {
        val s = from; if (table.isEmpty()) led(s, c); hands[s].remove(c); table += c; by += s
        if (table.size < seats) { step(next(s)); return }
        val w = by[winning()]; last = ArrayList(table); lastBy = ArrayList(by); table.clear(); by.clear(); tricks[w]++; taken(w, last); if (hands.all { it.isEmpty() }) { pts[w] += 0; endDeal() } else step(w)
    }
    protected open fun step(s: Int) { cur = s }
    protected fun begin(low: Int, each: Int) { trump = -1; table.clear(); by.clear(); tricks.fill(0); pts.fill(0); led = false; stock = shuffle(low); for (i in 0 until seats) { hands[i].clear(); give(i, each) } }
    protected fun nextDeal() { dealNo++; if (dealNo >= deals) done = true else dealIt() }
    protected abstract fun dealIt()
}

class HeartsRules(seed: Long, deals: Int) : TrickRules(4, seed, deals) {
    private var out = Array(4) { ArrayList<Int>() }
    init { dealIt() }
    override fun blank() = HeartsRules(seed, deals)
    override fun copy() = (super.copy() as HeartsRules).also { for (i in 0..3) { it.out[i].clear(); it.out[i].addAll(out[i]) } }
    override fun dealIt() { begin(2, 13); out.forEach { it.clear() }; phase = 1; cur = 0; note = "Chapdagiga 3 ta karta bering" }
    override val title get() = if (phase == 1) "3 ta yomon kartani chapga bering" else "Yurak va ♠Q ni olmang"
    override fun legal() = if (phase == 1) hands[cur].map { "c$it" } else plays(cur).map { "c$it" }
    override fun plays(seat: Int): List<Int> { if (table.isEmpty()) { if (hands.sumOf { it.size } == 52) return listOf(Cards.of(3, 2)); val h = hands[seat]; return if (led) h else h.filter { Cards.suit(it) != 1 }.ifEmpty { h } }; return super.plays(seat) }
    override fun play(m: String) { val c = card(m); if (phase == 1) { hands[cur].remove(c); out[cur] += c; if (out[cur].size == 3) { cur++; if (cur == 4) { for (i in 0..3) { hands[next(i)].addAll(out[i]); sort(next(i)) }; phase = 2; cur = (0..3).first { Cards.of(3, 2) in hands[it] }; note = "♣2 boshlaydi" } } } else { if (Cards.suit(c) == 1) led = true; put(c) } }
    override fun quick(r: Random) = if (phase == 1) "c" + hands[cur].maxByOrNull { Cards.rank(it) + (if (Cards.suit(it) == 1) 3 else 0) + (if (it == Cards.of(0, 12)) 9 else 0) } else null
    override fun taken(w: Int, cards: List<Int>) { pts[w] += cards.sumOf { (if (Cards.suit(it) == 1) 1 else if (it == Cards.of(0, 12)) 13 else 0).toInt() } }
    override fun endDeal() { val moon = pts.indexOf(26); for (i in 0..3) score[i] -= if (moon >= 0) (if (i == moon) 0 else 26) else pts[i]; note = "Jarima: " + pts.joinToString(" / "); nextDeal() }
    override fun info(seat: Int) = "${-score[seat]} (+${pts[seat]})"
}

class SpadesRules(seed: Long, deals: Int) : TrickRules(4, seed, deals) {
    init { dealIt() }
    override fun blank() = SpadesRules(seed, deals)
    override fun team(seat: Int) = seat % 2
    override fun dealIt() { begin(2, 13); trump = 0; phase = 0; cur = dealNo % 4; for (i in 1..4) v[i] = -1; note = "Nechta yurish olasiz?" }
    override val title get() = "♠ — kozir. Juftingiz ro‘parada"
    override fun legal() = if (phase == 0) (0..13).map { "b$it" } else plays(cur).map { "c$it" }
    override fun label(m: String) = m.drop(1)
    override fun plays(seat: Int) = if (table.isEmpty() && !led) hands[seat].filter { Cards.suit(it) != 0 }.ifEmpty { hands[seat] } else super.plays(seat)
    override fun play(m: String) { if (phase == 0) { v[1 + cur] = m.drop(1).toInt(); cur = next(cur); if ((1..4).all { v[it] >= 0 }) phase = 2 } else { val c = card(m); if (Cards.suit(c) == 0) led = true; put(c) } }
    override fun quick(r: Random): String? { if (phase != 0) return null; val h = hands[cur]; var t = 0f; for (c in h) t += if (Cards.suit(c) == 0) (if (Cards.rank(c) > 11) 1f else .45f) else when (Cards.rank(c)) { 14 -> .95f; 13 -> .6f; 12 -> .2f; else -> 0f }; return "b${t.toInt().coerceIn(1, 13)}" }
    override fun taken(w: Int, cards: List<Int>) {}
    override fun endDeal() { for (t in 0..1) { var s = 0; var bid = 0; var got = 0; for (p in listOf(t, t + 2)) { if (v[1 + p] == 0) s += if (tricks[p] == 0) 100 else -100; bid += v[1 + p]; got += tricks[p] }; if (bid > 0) s += if (got >= bid) bid * 10 + (got - bid) else -bid * 10; score[t] += s; score[t + 2] += s }; note = "Qo‘l tugadi: ${score[0]} / ${score[1]}"; nextDeal() }
    override fun info(seat: Int) = "${score[seat]}  ·  ${tricks[seat]}/${if (v[1 + seat] < 0) "?" else v[1 + seat].toString()}"
}

class BridgeRules(seed: Long, deals: Int) : TrickRules(4, seed, deals) {
    // v1 — oxirgi taklif (0..34, -1), v2 — kim, v3 — ketma-ket pas, v4 — e'lonchi, v5 — ochiq qo'l, v10 — yuradigan qo'l, v12.. — juftda mastni birinchi aytgan, v22.. — takliflar soni, v26.. — oxirgi taklifi
    init { dealIt() }
    override fun blank() = BridgeRules(seed, deals)
    override fun team(seat: Int) = seat % 2
    override fun dealIt() { begin(2, 13); phase = 0; v[1] = -1; v[2] = -1; v[3] = 0; v[4] = -1; v[5] = -1; for (i in 12..21) v[i] = -1; for (i in 22..29) v[i] = 0; cur = dealNo % 4; note = "Savdo boshlandi" }
    private val strain get() = v[1] % 5; private val level get() = v[1] / 5 + 1
    private fun name(b: Int) = "${b / 5 + 1}" + listOf("♣", "♦", "♥", "♠", "NT")[b % 5]
    override val title get() = if (phase == 0) (if (v[1] < 0) "Savdo: taklif ayting yoki pas" else "Eng baland taklif: ${name(v[1])}") else "Shartnoma ${name(v[1])}, e’lonchi yurishi ${tricks[v[4]] + tricks[v[5]]} / ${level + 6}"
    override val from get() = v[10]
    override fun open(seat: Int) = phase == 2 && seat == v[5] && v[11] > 0
    override fun step(s: Int) { v[10] = s; cur = if (s == v[5]) v[4] else s }
    override fun legal(): List<String> = if (phase == 0) listOf("pas") + (v[1] + 1..min(34, v[1] + 9)).map { "b$it" } else plays(v[10]).map { "c$it" }
    override fun label(m: String) = if (m == "pas") "Pas" else name(m.drop(1).toInt())
    override fun play(m: String) {
        if (phase == 0) {
            if (m == "pas") { v[3]++; if (v[1] < 0 && v[3] == 4) { note = "Hamma pas: qayta tarqatiladi"; dealIt(); return }; if (v[1] >= 0 && v[3] == 3) { val t = v[2] % 2; v[4] = v[12 + t * 5 + strain]; v[5] = (v[4] + 2) % 4; trump = listOf(3, 2, 1, 0, -1)[strain]; for (i in 0..3) sort(i); phase = 2; v[11] = 0; step(next(v[4])); note = "Shartnoma ${name(v[1])}"; return } }
            else { val b = m.drop(1).toInt(); v[1] = b; v[2] = cur; v[3] = 0; v[22 + cur]++; v[26 + cur] = b + 1; val k = 12 + cur % 2 * 5 + b % 5; if (v[k] < 0) v[k] = cur }
            cur = next(cur); return
        }
        v[11] = 1; put(card(m))
    }
    private fun hcp(h: List<Int>) = h.sumOf { max(0, Cards.rank(it) - 10) }
    override fun quick(r: Random): String? {
        if (phase != 0) return null; val h = hands[cur]; val p = hcp(h); val len = IntArray(4) { s -> h.count { Cards.suit(it) == s } }; val mate = v[26 + (cur + 2) % 4] - 1; val mineN = v[22 + cur]; val order = intArrayOf(3, 2, 1, 0)
        fun cheapest(st: Int): Int { var b = v[1] + 1; while (b % 5 != st) b++; return b }
        val bestSuit = (0..3).maxByOrNull { len[it] * 10 + (if (it < 2) 1 else 0) }!!; val st = order.indexOf(bestSuit)
        val goal = if (mate >= 0 && mineN < 2) { val total = p + 13; val ms = mate % 5; val fit = ms < 4 && len[order[ms]] >= 3; val s = if (fit) ms else if (p >= 8 && len.min() >= 2) 4 else st; val need = if (total >= 33) 6 else if (total >= 25) (if (s == 4) 3 else if (s >= 2) 4 else 5) else if (total >= 22) 3 else if (p >= 6) 2 else 0; if (need == 0) -1 else { val c = cheapest(s); if (c / 5 + 1 <= need) (if (total >= 25) (need - 1) * 5 + s else c) else -1 } } else if (mineN == 0 && p >= 12) { val c = cheapest(st); if (c / 5 + 1 <= (if (p >= 16) 2 else if (v[1] < 0) 1 else if (len[bestSuit] >= 5) 2 else 1)) c else -1 } else -1
        return if (goal in v[1] + 1..min(34, v[1] + 9)) "b$goal" else if (goal > v[1] + 9) "b${cheapest(goal % 5)}" else "pas"
    }
    override fun taken(w: Int, cards: List<Int>) {}
    override fun endDeal() { val t = v[4] % 2; val got = tricks[v[4]] + tricks[v[5]]; val need = level + 6; val s = strain; val s0 = if (got >= need) { val base = level * (if (s < 2) 20 else 30) + (if (s == 4) 10 else 0); base + (if (base >= 100) 300 else 50) + (if (level == 6) 500 else if (level == 7) 1000 else 0) + (got - need) * (if (s < 2) 20 else 30) } else -(need - got) * 50; for (i in 0..3) score[i] += if (i % 2 == t) max(0, s0) else max(0, -s0); note = if (s0 > 0) "Shartnoma bajarildi: +$s0" else "Shartnoma yiqildi: ${need - got} yurish kam"; nextDeal() }
    override fun info(seat: Int) = "${score[seat]}" + if (phase == 2 && seat == v[4]) "  ·  e’lonchi" else if (phase == 2 && seat == v[5]) "  ·  ochiq" else ""
}

class BeloteRules(seed: Long, deals: Int) : TrickRules(4, seed, deals) {
    // v1 — pas soni, v2 — ochilgan karta, v3 — oluvchi
    init { dealIt() }
    override fun blank() = BeloteRules(seed, deals)
    override fun team(seat: Int) = seat % 2
    override fun dealIt() { begin(7, 5); v[1] = 0; v[2] = stock.removeAt(stock.size - 1); v[3] = -1; v[4] = -1; phase = 0; cur = dealNo % 4; note = "Ochilgan karta: ${Cards.name(v[2])}" }
    override val title get() = if (phase == 0) "${Cards.name(v[2])} ochildi. Kozir qilasizmi?" else "Kozir ${Cards.SUITS[trump]}, oluvchi jamoa ${pts[v[3] % 2] + pts[v[3] % 2 + 2]} ochko"
    override fun legal(): List<String> = if (phase == 0) listOf("pas") + (if (v[1] < 4) listOf("s${Cards.suit(v[2])}") else (0..3).filter { it != Cards.suit(v[2]) }.map { "s$it" }) else plays(cur).map { "c$it" }
    override fun label(m: String) = if (m == "pas") "Pas" else "${Cards.SUITS[m[1] - '0']} olaman"
    override fun power(c: Int) = if (Cards.suit(c) == trump) intArrayOf(0, 1, 6, 4, 7, 2, 3, 5)[Cards.rank(c) - 7] else intArrayOf(0, 1, 2, 6, 3, 4, 5, 7)[Cards.rank(c) - 7]
    override fun value(c: Int) = when (Cards.rank(c)) { 14 -> 11; 10 -> 10; 13 -> 4; 12 -> 3; 11 -> if (Cards.suit(c) == trump) 20 else 2; 9 -> if (Cards.suit(c) == trump) 14 else 0; else -> 0 }
    override fun plays(seat: Int): List<Int> {
        val h = hands[seat]; if (table.isEmpty()) return h; val s = Cards.suit(table[0]); val w = winning(); val same = h.filter { Cards.suit(it) == s }
        if (same.isNotEmpty()) return if (s == trump) same.filter { power(it) > power(table[w]) }.ifEmpty { same } else same
        if (by[w] % 2 == seat % 2) return h; val t = h.filter { Cards.suit(it) == trump }; return (if (Cards.suit(table[w]) == trump) t.filter { power(it) > power(table[w]) }.ifEmpty { t } else t).ifEmpty { h }
    }
    override fun play(m: String) {
        if (phase != 0) { put(card(m)); return }
        if (m == "pas") { v[1]++; cur = next(cur); if (v[1] == 8) { note = "Hamma pas: qayta tarqatiladi"; dealIt() }; return }
        trump = m[1] - '0'; v[3] = cur; hands[cur] += v[2]; for (i in 0..3) give(i, if (i == cur) 2 else 3); v[4] = (0..3).firstOrNull { p -> Cards.of(trump, 12) in hands[p] && Cards.of(trump, 13) in hands[p] } ?: -1; phase = 2; note = "Kozir ${Cards.SUITS[trump]}"; cur = dealNo % 4
    }
    override fun quick(r: Random): String? { if (phase != 0) return null; val h = hands[cur] + (if (v[1] < 4) listOf(v[2]) else emptyList()); val (s, p) = (if (v[1] < 4) listOf(Cards.suit(v[2])) else (0..3).filter { it != Cards.suit(v[2]) }).map { s -> s to h.sumOf { c -> (if (Cards.suit(c) == s) (when (Cards.rank(c)) { 11 -> 20; 9 -> 14; 14 -> 11; 10 -> 10; else -> 6 }) else if (Cards.rank(c) == 14) 9 else 0).toInt() } }.maxByOrNull { it.second }!!; return if (p >= 42) "s$s" else "pas" }
    override fun taken(w: Int, cards: List<Int>) { pts[w] += cards.sumOf { value(it) } + if (hands.all { it.isEmpty() }) 10 else 0 }
    override fun endDeal() { if (v[4] >= 0) pts[v[4]] += 20; val t = v[3] % 2; val a = pts[t] + pts[t + 2]; val b = pts[1 - t] + pts[3 - t]; val ok = a > b; for (i in 0..3) score[i] += if (ok) (if (i % 2 == t) a else b) else if (i % 2 == t) 0 else a + b; note = if (ok) "Oluvchi bajardi: $a / $b" else "Oluvchi yutqazdi: hammasi raqibga"; nextDeal() }
    override fun info(seat: Int) = "${score[seat]}" + if (v[3] == seat) "  ·  oldi" else ""
}

class ThousandRules(seed: Long, deals: Int) : TrickRules(3, seed, deals) {
    // v1 — taklif, v2 — kimniki, v3..5 — pas, v6 — berilgan kartalar
    init { dealIt() }
    override fun blank() = ThousandRules(seed, deals)
    override fun dealIt() { begin(9, 7); phase = 0; v[1] = 100; cur = dealNo % 3; v[2] = cur; v[3] = 0; v[4] = 0; v[5] = 0; v[6] = 0; cur = next(cur); note = "100 majburiy boshlandi" }
    override val title get() = when (phase) { 0 -> "Savdo: ${v[1]}"; 1 -> "Har raqibga bittadan karta bering"; else -> "${v[1]} va’da qilindi" + if (trump >= 0) ", kozir ${Cards.SUITS[trump]}" else ", kozir yo‘q" }
    private fun most(h: List<Int>) = 120 + (0..3).filter { Cards.of(it, 12) in h && Cards.of(it, 13) in h }.sumOf { MARRY[it] }
    override fun legal(): List<String> = when (phase) { 0 -> listOf("pas") + (1..3).map { v[1] + it * 10 }.filter { it <= most(hands[cur]) }.map { "b$it" }; 1 -> hands[cur].map { "c$it" }; else -> plays(cur).map { "c$it" } }
    override fun label(m: String) = if (m == "pas") "Pas" else m.drop(1)
    override fun power(c: Int) = intArrayOf(0, 4, 1, 2, 3, 5)[Cards.rank(c) - 9]
    override fun value(c: Int) = intArrayOf(0, 10, 2, 3, 4, 11)[Cards.rank(c) - 9]
    override fun must(h: List<Int>) = h.filter { Cards.suit(it) == trump }.ifEmpty { h }
    override fun play(m: String) {
        when (phase) {
            0 -> { if (m == "pas") v[3 + cur] = 1 else { v[1] = m.drop(1).toInt(); v[2] = cur }; var n = next(cur); while (v[3 + n] == 1 && n != v[2]) n = next(n); if ((0..2).count { v[3 + it] == 1 } == 2 || n == v[2]) { cur = v[2]; hands[cur].addAll(stock); last = ArrayList(stock); lastBy = ArrayList(List(stock.size) { cur }); stock.clear(); sort(cur); phase = 1; note = "Koloda ochildi: " + last.joinToString(" ") { Cards.name(it) } } else cur = n }
            1 -> { val c = card(m); hands[cur].remove(c); val to = (cur + 1 + v[6]) % 3; hands[to] += c; sort(to); if (++v[6] == 2) phase = 2 }
            else -> put(card(m))
        }
    }
    override fun led(seat: Int, c: Int) { val r = Cards.rank(c); val s = Cards.suit(c); if ((r == 12 || r == 13) && tricks[seat] > 0 && Cards.of(s, 25 - r) in hands[seat]) { trump = s; pts[seat] += MARRY[s]; note = "Juftlik ${Cards.SUITS[s]}: +${MARRY[s]}" } }
    override fun quick(r: Random): String? { if (phase == 1) return "c" + hands[cur].minByOrNull { value(it) + (if (Cards.rank(it) in 12..13 && Cards.of(Cards.suit(it), 25 - Cards.rank(it)) in hands[cur]) 50 else 0) }; if (phase != 0) return null; val h = hands[cur]; val est = 35 + h.sumOf { c -> (if (Cards.rank(c) == 14) 22 else if (Cards.rank(c) == 10) 9 else 2).toInt() } + (0..3).filter { Cards.of(it, 12) in h && Cards.of(it, 13) in h }.sumOf { MARRY[it] * 8 / 10 }; return if (est >= v[1] + 10 && v[1] + 10 <= most(h)) "b${v[1] + 10}" else "pas" }
    override fun taken(w: Int, cards: List<Int>) { pts[w] += cards.sumOf { value(it) } }
    override fun endDeal() { val b = v[2]; for (i in 0..2) score[i] += if (i == b) (if (pts[b] >= v[1]) v[1] else -v[1]) else (pts[i] + 2) / 5 * 5; note = if (pts[b] >= v[1]) "Va’da bajarildi: +${v[1]}" else "Va’da bajarilmadi: −${v[1]}"; nextDeal() }
    override fun info(seat: Int) = "${score[seat]}  ·  +${pts[seat]}" + if (v[2] == seat) "  ·  ${v[1]}" else ""
    private companion object { val MARRY = intArrayOf(40, 100, 80, 60) }
}

class PreferansRules(seed: Long, deals: Int) : TrickRules(3, seed, deals) {
    // Taklif: daraja (6..10) * 5 + mast (♠♣♦♥ kozirsiz). v1 taklif, v2 kim, v3..5 pas, v6 tashlangan
    init { dealIt() }
    override fun blank() = PreferansRules(seed, deals)
    override fun dealIt() { begin(7, 10); phase = 0; v[1] = -1; v[2] = -1; for (i in 3..6) v[i] = 0; cur = dealNo % 3; note = "Savdo boshlandi" }
    private fun name(b: Int) = "${b / 5 + 6}" + listOf("♠", "♣", "♦", "♥", "NT")[b % 5]
    override val title get() = when (phase) { 0 -> if (v[1] < 0) "Savdo: nechta yurish?" else "Eng baland taklif: ${name(v[1])}"; 1 -> "Ikkita keraksiz kartani tashlang"; 3 -> "Raspasy: yurish olmang"; else -> "O‘yin ${name(v[1])}: ${tricks[v[2]]} / ${v[1] / 5 + 6}" }
    override fun legal(): List<String> = when (phase) { 0 -> listOf("pas") + (v[1] + 1..min(24, v[1] + 5)).map { "b$it" }; 1 -> hands[cur].map { "c$it" }; else -> plays(cur).map { "c$it" } }
    override fun label(m: String) = if (m == "pas") "Pas" else name(m.drop(1).toInt())
    override fun must(h: List<Int>) = h.filter { Cards.suit(it) == trump }.ifEmpty { h }
    override fun play(m: String) {
        when (phase) {
            0 -> { if (m == "pas") v[3 + cur] = 1 else { v[1] = m.drop(1).toInt(); v[2] = cur }; val p = (0..2).count { v[3 + it] == 1 }
                if (p == 3) { phase = 3; trump = -1; stock.clear(); cur = dealNo % 3; note = "Hamma pas: raspasy"; return }
                if (p == 2 && v[2] >= 0) { cur = v[2]; hands[cur].addAll(stock); last = ArrayList(stock); lastBy = ArrayList(List(2) { cur }); note = "Koloda: " + stock.joinToString(" ") { Cards.name(it) }; stock.clear(); trump = listOf(0, 3, 2, 1, -1)[v[1] % 5]; for (i in 0..2) sort(i); phase = 1; return }
                do cur = next(cur) while (v[3 + cur] == 1) }
            1 -> { hands[cur].remove(card(m)); if (++v[6] == 2) { phase = 2; cur = dealNo % 3 } }
            else -> put(card(m))
        }
    }
    override fun quick(r: Random): String? {
        if (phase == 1) return "c" + hands[cur].minByOrNull { Cards.rank(it) + (if (Cards.suit(it) == trump) 30 else 0) + (if (Cards.rank(it) == 14) 20 else 0) }; if (phase != 0) return null
        val h = hands[cur]; val best = (0..3).maxByOrNull { s -> h.count { Cards.suit(it) == s } * 2f + h.filter { Cards.suit(it) == s }.sumOf { Cards.rank(it) } * .05f }!!; val t = h.count { Cards.suit(it) == best } * .85f + h.count { Cards.suit(it) != best && Cards.rank(it) == 14 } + h.count { Cards.suit(it) != best && Cards.rank(it) == 13 } * .5f + .6f
        val st = listOf(0, 3, 2, 1)[best].let { if (best == 0) 0 else if (best == 3) 1 else if (best == 2) 2 else 3 }; var b = v[1] + 1; while (b % 5 != st) b++; return if (b / 5 + 6 <= t && b <= v[1] + 5) "b$b" else "pas"
    }
    override fun taken(w: Int, cards: List<Int>) {}
    override fun endDeal() { if (phase == 3) { for (i in 0..2) score[i] -= tricks[i] * 10; note = "Raspasy: " + tricks.joinToString(" / ") } else { val p = v[2]; val lv = v[1] / 5 + 6; val cost = (lv - 5) * 2; val ok = tricks[p] >= lv; score[p] += if (ok) cost * 10 else -cost * 10 * (lv - tricks[p]); for (i in 0..2) if (i != p) score[i] += cost * tricks[i] * 2; note = if (ok) "O‘yin bajarildi: +${cost * 10}" else "O‘yin yiqildi" }; nextDeal() }
    override fun info(seat: Int) = "${score[seat]}  ·  ${tricks[seat]} yurish"
}

// ======================== Qo'lni bo'shatish o'yinlari ========================

/** [kind]: 0 — 101, 1 — 108, 2 — sakkizlik. */
class ShedRules(val kind: Int, n: Int, seed: Long, deals: Int) : CardRules(n, seed, deals) {
    // v1 — talab qilingan mast (-1 yo'q), v2 — olish kerak, v3 — yo'nalish, v4 — kartani oldi, v5 — mast tanlash
    private val low get() = if (kind == 0) 6 else 2; private val wild get() = intArrayOf(12, 11, 8)[kind]; private val limit get() = intArrayOf(101, 108, 100)[kind]
    val pile get() = table
    init { dealIt() }
    override fun blank() = ShedRules(kind, seats, seed, deals)
    private fun dealIt() { stock = shuffle(low); table.clear(); by.clear(); for (i in 0 until seats) { hands[i].clear(); give(i, if (kind == 0) 5 else 6) }; table += stock.removeAt(stock.size - 1); by += -1; v[1] = -1; v[2] = 0; v[3] = 1; v[4] = 0; v[5] = 0; cur = dealNo % seats }
    private val top get() = table.last(); private val suit get() = if (v[1] >= 0) v[1] else Cards.suit(top)
    override val title get() = if (v[5] == 1) "Qaysi mast bo‘lsin?" else if (v[2] > 0) "${v[2]} ta karta olish yoki javob berish" else "Mast ${Cards.SUITS[suit]} yoki ${Cards.face(top)}"
    private fun draw2(c: Int) = when (kind) { 0 -> if (Cards.rank(c) == 7) 2 else if (Cards.rank(c) == 6) 1 else if (c == Cards.of(0, 13)) 4 else 0; 1 -> if (Cards.rank(c) == 2) 2 else if (Cards.rank(c) == 3) 3 else 0; else -> if (Cards.rank(c) == 2) 2 else 0 }
    private fun fits(c: Int) = if (v[2] > 0) draw2(c) > 0 && (Cards.rank(c) == Cards.rank(top) || Cards.suit(c) == suit) else Cards.rank(c) == wild || Cards.suit(c) == suit || Cards.rank(c) == Cards.rank(top)
    override fun legal(): List<String> = if (v[5] == 1) (0..3).map { "s$it" } else hands[cur].filter { fits(it) }.map { "c$it" } + (if (v[2] > 0) "take" else if (v[4] == 0) "draw" else "pass")
    override fun label(m: String) = when (m) { "take" -> "${v[2]} ta olaman"; "draw" -> "Karta olish"; "pass" -> "O‘tkazish"; else -> "${Cards.SUITS[m[1] - '0']}" }
    private fun step(n: Int = 1) { repeat(n) { cur = (cur + v[3] + seats) % seats }; v[4] = 0 }
    private fun take(n: Int) { repeat(n) { if (stock.isEmpty() && table.size > 1) { val t = table.removeAt(table.size - 1); stock.addAll(table); seed = seed * 31 + 7; stock.shuffle(Random(seed)); table.clear(); by.clear(); table += t; by += -1 }; give(cur, 1) } }
    override fun play(m: String) {
        when {
            m[0] == 's' -> { v[1] = m[1] - '0'; v[5] = 0; note = "Endi mast ${Cards.SUITS[v[1]]}"; step() }
            m == "take" -> { take(v[2]); v[2] = 0; step() }
            m == "draw" -> { take(1); v[4] = 1; if (hands[cur].none { fits(it) }) step() }
            m == "pass" -> step()
            else -> { val c = card(m); hands[cur].remove(c); table += c; by += cur; v[1] = -1; v[2] += draw2(c); if (hands[cur].isEmpty()) { end(); return }
                val r = Cards.rank(c); if (r == wild) { v[5] = 1; return }; if (kind != 0 && r == (if (kind == 1) 6 else 12) && seats > 2) v[3] = -v[3]; step(if (r == 14) 2 else 1) }
        }
    }
    private fun cost(c: Int) = when (val r = Cards.rank(c)) { wild -> if (kind == 2) 50 else 20; 14 -> 11; 13 -> if (c == Cards.of(0, 13) && kind == 0) 40 else 4; 12 -> if (kind == 2) 10 else 3; 11 -> if (kind == 2) 10 else 2; 9 -> if (kind == 0) 0 else 9; else -> r }
    private fun end() { for (i in 0 until seats) { score[i] -= hands[i].sumOf { cost(it) }; if (-score[i] == limit) score[i] = 0 }; note = "Qo‘l tugadi"; dealNo++; if (dealNo >= deals || score.any { -it > limit }) done = true else dealIt() }
    override fun quick(r: Random): String? { if (v[5] == 1) return "s" + (0..3).maxByOrNull { s -> hands[cur].count { Cards.suit(it) == s } }; val l = legal(); val c = l.filter { it[0] == 'c' }; return if (c.isEmpty()) l.first() else if (c.size == 1) c[0] else null }
    override fun info(seat: Int) = "${-score[seat]} / $limit"
}

// ======================== Durak ========================

class DurakRules(n: Int, seed: Long, val transfer: Boolean) : CardRules(n, seed, 1) {
    // v1 hujumchi, v2 himoyachi, v3 — 0 hujum, 1 himoya, 2 qo'shish; v4 — pas berganlar; v5 — oxirgi kozir kartasi
    init { stock = shuffle(6); trump = Cards.suit(stock[0]); v[5] = stock[0]; for (i in 0 until n) give(i, 6); v[1] = (0 until n).minByOrNull { p -> hands[p].filter { Cards.suit(it) == trump }.minOfOrNull { Cards.rank(it) } ?: 99 }!!; v[2] = next(v[1]); cur = v[1] }
    override fun blank() = DurakRules(seats, seed, transfer)
    override val fixed get() = if (stock.isEmpty()) 0 else 1
    override val title get() = "Kozir ${Cards.SUITS[trump]}, kolodada ${stock.size}"
    private fun beats(a: Int, b: Int) = if (Cards.suit(a) == Cards.suit(b)) Cards.rank(b) > Cards.rank(a) else Cards.suit(b) == trump
    private val ranks get() = table.map { Cards.rank(it) }.toSet()
    private fun after(s: Int): Int { var k = next(s); while (hands[k].isEmpty() && k != s) k = next(k); return k }
    override fun legal(): List<String> = when (v[3]) {
        0 -> hands[cur].map { "c$it" }
        1 -> { val a = table.last(); val h = hands[cur]; h.filter { beats(a, it) || transfer && table.size == 1 && Cards.rank(it) == Cards.rank(a) && hands[after(cur)].size >= 2 && after(cur) != cur }.map { "c$it" } + "take" }
        else -> hands[cur].filter { Cards.rank(it) in ranks }.map { "c$it" } + "pass"
    }
    override fun label(m: String) = if (m == "take") "Olaman" else "Bitdi"
    override fun play(m: String) {
        when (v[3]) {
            0 -> { put(m); v[3] = 1; cur = v[2] }
            1 -> if (m == "take") { hands[v[2]].addAll(table); sort(v[2]); note = "Himoyachi kartalarni oldi"; end(true) } else { val c = card(m); if (beats(table.last(), c)) { put(m); v[4] = 0; v[3] = 2; cur = v[1]; if (table.size >= 12 || hands[v[2]].isEmpty()) { note = "Hammasi qaytarildi"; end(false) } else skip() } else { put(m); v[1] = v[2]; v[2] = after(v[2]); cur = v[2]; v[3] = 1; transferred() } }
            else -> if (m == "pass") { v[4]++; cur = after(cur); skip() } else { put(m); v[3] = 1; cur = v[2] }
        }
    }
    /** Uzatilganda ikkala karta ham yangi himoyachiga qaratiladi: birinchisi navbatda kutadi. */
    private fun transferred() { v[7] = table[0] + 1; table = arrayListOf(table[1]); by = arrayListOf(by[1]) }
    private fun put(m: String) { val c = card(m); hands[cur].remove(c); table += c; by += cur }
    private fun skip() { if (v[7] > 0) { table += v[7] - 1; by += v[1]; v[7] = 0; v[3] = 1; cur = v[2]; return }; val n = (0 until seats).count { it != v[2] && hands[it].isNotEmpty() }; while (cur == v[2] || hands[cur].isEmpty()) { if (n == 0) break; cur = next(cur) }; if (v[4] >= n || (0 until seats).none { p -> p != v[2] && hands[p].any { Cards.rank(it) in ranks } }) { note = "Bitdi"; end(false) } }
    private fun end(took: Boolean) {
        if (took && v[7] > 0) hands[v[2]] += v[7] - 1; v[7] = 0; last = ArrayList(table); lastBy = ArrayList(by); table.clear(); by.clear()
        var k = v[1]; repeat(seats) { if (k != v[2]) give(k, max(0, 6 - hands[k].size)); k = next(k) }; give(v[2], max(0, 6 - hands[v[2]].size))
        val live = (0 until seats).filter { hands[it].isNotEmpty() }; for (p in 0 until seats) if (hands[p].isEmpty() && score[p] == 0) score[p] = seats - score.count { it > 0 }
        if (live.size <= 1) { if (live.size == 1) score[live[0]] = -1; note = if (live.isEmpty()) "Durrang" else "Durak aniqlandi"; done = true; return }
        v[1] = if (took) after(v[2]) else if (hands[v[2]].isNotEmpty()) v[2] else after(v[2]); v[2] = after(v[1]); v[3] = 0; v[4] = 0; cur = v[1]
    }
    /** Durak bo'lib qolmagan — yutgan. */
    override fun worth(seat: Int) = if (done) (if (score[seat] < 0) -10f else 1f) else (6 - hands[seat].size) * .15f + hands[seat].sumOf { (if (Cards.suit(it) == trump) 1.0 else .0) + Cards.rank(it) * .03 }.toFloat() * .1f
    override val depth get() = 150
    override fun info(seat: Int) = if (score[seat] > 0) "chiqdi" else if (seat == v[2]) "himoya" else if (seat == v[1]) "hujum" else ""
}

class BuraRules(seed: Long, deals: Int) : CardRules(2, seed, deals) {
    // v1 — yurgan, v2 — nechta karta, v3 bosqich 0 yurish, 1 qo'shish, 2 javob; v4,v5 — ochko
    init { dealIt() }
    override fun blank() = BuraRules(seed, deals)
    override val fixed get() = if (stock.isEmpty()) 0 else 1
    private fun dealIt() { stock = shuffle(6); trump = Cards.suit(stock[0]); v[8] = stock[0]; for (i in 0..1) { hands[i].clear(); give(i, 3) }; table.clear(); by.clear(); v[1] = dealNo % 2; cur = v[1]; v[2] = 0; v[3] = 0; v[4] = 0; v[5] = 0 }
    override val title get() = "Kozir ${Cards.SUITS[trump]}. 31 ochko yig‘ing: ${v[4]} / ${v[5]}"
    override fun legal(): List<String> = when (v[3]) { 1 -> hands[cur].filter { Cards.suit(it) == Cards.suit(table[0]) }.map { "c$it" } + "ok"; else -> hands[cur].map { "c$it" } }
    override fun label(m: String) = "Yurdim"
    private fun order(c: Int) = intArrayOf(0, 1, 2, 3, 7, 4, 5, 6, 8)[Cards.rank(c) - 6]
    private fun value(c: Int) = when (Cards.rank(c)) { 14 -> 11; 10 -> 10; 13 -> 4; 12 -> 3; 11 -> 2; else -> 0 }
    private fun beats(a: Int, b: Int) = if (Cards.suit(a) == Cards.suit(b)) order(b) > order(a) else Cards.suit(b) == trump
    override fun play(m: String) {
        if (m == "ok") { v[2] = table.size; v[3] = 2; cur = 1 - cur; return }
        val c = card(m); hands[cur].remove(c); table += c; by += cur
        if (v[3] == 2) { if (table.size == v[2] * 2) settle(); return }
        if (hands[cur].any { Cards.suit(it) == Cards.suit(c) } && hands[1 - cur].size > table.size) v[3] = 1 else { v[2] = table.size; v[3] = 2; cur = 1 - cur }
    }
    private fun settle() {
        val a = table.take(v[2]); val b = table.drop(v[2]); val won = b.let { l -> fun match(i: Int, left: List<Int>): Boolean = i == a.size || left.any { beats(a[i], it) && match(i + 1, left - it) }
            match(0, l) }
        val w = if (won) cur else 1 - cur; v[4 + w] += table.sumOf { value(it) }; last = ArrayList(table); lastBy = ArrayList(by); table.clear(); by.clear(); repeat(3) { for (p in intArrayOf(w, 1 - w)) if (hands[p].size < 3) give(p, 1) }; v[1] = w; cur = w; v[3] = 0; note = ""
        if (v[4 + w] >= 31 || hands.all { it.isEmpty() }) { val q = if (v[4] == v[5]) -1 else if (v[4] > v[5]) 0 else 1; if (q >= 0) score[q]++; note = if (q < 0) "Durrang" else "Qo‘l tugadi: ${v[4]} / ${v[5]}"; dealNo++; if (dealNo >= deals) done = true else dealIt() }
    }
    override fun worth(seat: Int) = (score[seat] - score[1 - seat]) * 40f + if (done) 0f else (v[4 + seat] - v[5 - seat]).toFloat()
    override fun info(seat: Int) = "${score[seat]} qo‘l  ·  ${v[4 + seat]}"
}

// ======================== Poker va yigirma bir ========================

class PokerRules(n: Int, seed: Long, deals: Int) : CardRules(n, seed, deals) {
    // v0 bosqich, v1 eng katta tikish, v2 qolgan navbat; v8+i tikilgan jami, v14+i shu davrada, v20+i tashlagan
    init { score.fill(1000); dealIt() }
    override fun blank() = PokerRules(seats, seed, deals)
    private fun dealIt() { stock = shuffle(2); table.clear(); by.clear(); for (i in 0 until 24) v[i] = 0; for (i in 0 until seats) { hands[i].clear(); if (score[i] > 0) give(i, 2) else v[20 + i] = 1 }; val d = dealNo % seats; cur = live(d); bet(cur, 10); cur = live(cur); bet(cur, 20); v[1] = 20; v[2] = active(); cur = live(cur) }
    private fun live(s: Int): Int { var k = next(s); var g = 0; while ((v[20 + k] == 1 || score[k] == 0) && g++ < seats) k = next(k); return k }
    private fun active() = (0 until seats).count { v[20 + it] == 0 && score[it] > 0 }
    private fun bet(s: Int, n: Int) { val k = min(n, score[s]); score[s] -= k; v[8 + s] += k; v[14 + s] += k }
    val pot get() = (0 until seats).sumOf { v[8 + it] }
    private val owe get() = max(0, v[1] - v[14 + cur])
    override val title get() = "Bank $pot" + if (owe > 0) "  ·  tenglash $owe" else ""
    override fun legal(): List<String> { val l = arrayListOf(if (owe == 0) "check" else "call"); if (owe > 0) l.add(0, "fold"); if (score[cur] > owe && v[3] < 4) { l += "r40"; if (pot > 80) l += "r$pot"; l += "all" }; return l }
    override fun label(m: String) = when (m) { "check" -> "O‘tkazish"; "call" -> "Tenglash ${min(owe, score[cur])}"; "fold" -> "Tashlash"; "all" -> "Hammasi"; else -> "+${m.drop(1)}" }
    override fun play(m: String) {
        val s = cur; when (m) { "fold" -> v[20 + s] = 1; "check" -> {}; "call" -> bet(s, owe); else -> { bet(s, if (m == "all") score[s] else owe + m.drop(1).toInt()); if (v[14 + s] > v[1]) { v[1] = v[14 + s]; v[2] = active() + (if (score[s] == 0) 1 else 0); v[3]++ } } }
        v[2]--; if ((0 until seats).count { v[20 + it] == 0 } == 1) { finish(); return }
        if (v[2] <= 0 || (0 until seats).none { v[20 + it] == 0 && score[it] > 0 && (v[14 + it] < v[1] || active() > 1) }) street() else cur = live(s)
    }
    private fun street() { do { v[0]++; if (v[0] > 3) { finish(); return }; repeat(if (v[0] == 1) 3 else 1) { table += stock.removeAt(stock.size - 1); by += -1 }; for (i in 0 until seats) v[14 + i] = 0; v[1] = 0; v[3] = 0; v[2] = active() } while (active() < 2); cur = live(dealNo % seats) }
    private fun finish() {
        val inn = (0 until seats).filter { v[20 + it] == 0 }; val rank = inn.associateWith { if (inn.size == 1) 1L else best(hands[it] + table) }; var left = IntArray(seats) { v[8 + it] }; val got = IntArray(seats)
        while (left.sum() > 0) { val step = left.filter { it > 0 }.min(); var p = 0; val from = left.indices.filter { left[it] > 0 }; for (i in from) { left[i] -= step; p += step }; val can = inn.filter { it in from }.ifEmpty { inn }; val top = can.maxOf { rank[it]!! }; val w = can.filter { rank[it] == top }; w.forEachIndexed { i, q -> got[q] += p / w.size + if (i < p % w.size) 1 else 0 } }
        for (i in got.indices) score[i] += got[i]; val w = got.indices.maxByOrNull { got[it] }!!; v[30] = w; note = "Bank ${pot}: " + (if (inn.size > 1) NAMES[(rank[w]!! shr 40).toInt()] else "hamma tashladi"); last = ArrayList(inn.filter { inn.size > 1 }.flatMap { hands[it] }); lastBy = ArrayList(inn.filter { inn.size > 1 }.flatMap { listOf(it, it) })
        dealNo++; if (dealNo >= deals || score.count { it > 0 } == 1) done = true else dealIt()
    }
    override fun blind(seat: Int, r: Random) {}
    override fun quick(r: Random): String {
        val inn = (0 until seats).count { v[20 + it] == 0 } - 1; val deck = Cards.deck(2) - hands[cur].toSet() - table.toSet(); var w = 0f; val n = 70
        repeat(n) { val d = deck.shuffled(r); var k = 0; val b = ArrayList(table); while (b.size < 5) b += d[k++]; val a = best(hands[cur] + b); var ok = 1f; repeat(inn) { val o = best(listOf(d[k++], d[k++]) + b); if (o > a) ok = 0f else if (o == a) ok *= .5f }; w += ok }
        val e = w / n; val fair = 1f / (inn + 1); val l = legal(); val price = owe / (pot + owe + 1f); val bluff = r.nextInt(14) == 0
        return when { e > .82f && "all" in l && r.nextInt(3) == 0 -> "all"; (e > fair * 1.45f || bluff) && "r40" in l -> if (e > .7f) l.lastOrNull { it[0] == 'r' } ?: "r40" else "r40"; owe == 0 -> "check"; e > price * 1.05f -> "call"; else -> "fold" }
    }
    override fun info(seat: Int) = "${score[seat]}" + if (v[20 + seat] == 1) "  ·  tashladi" else if (v[14 + seat] > 0) "  ·  ${v[14 + seat]}" else ""
    override fun worth(seat: Int) = score[seat].toFloat()
    companion object {
        val NAMES = listOf("baland karta", "juftlik", "ikki juftlik", "uchlik", "ketma-ketlik", "bir mast", "to‘liq uy", "to‘rtlik", "bir mast ketma-ket")
        /** 5-7 kartadan eng yaxshi beshlik; katta son — kuchli. */
        fun best(c: List<Int>): Long {
            val n = IntArray(15); val s = IntArray(4); for (x in c) { n[Cards.rank(x)]++; s[Cards.suit(x)]++ }
            fun run(has: (Int) -> Boolean): Int { for (h in 14 downTo 5) if ((0..4).all { val r = h - it; has(if (r == 1) 14 else r) }) return h; return 0 }
            fun key(k: Int, l: List<Int>): Long { var v = k.toLong(); for (i in 0..4) v = v * 256 + (l.getOrNull(i) ?: 0); return v }
            val fl = s.indexOfFirst { it >= 5 }; if (fl >= 0) { val f = c.filter { Cards.suit(it) == fl }.map { Cards.rank(it) }; val r = run { it in f }; if (r > 0) return key(8, listOf(r)) }
            val by = (14 downTo 2).filter { n[it] > 0 }.sortedByDescending { n[it] * 100 + it }; val a = by[0]; val rest = by.sortedDescending()
            if (n[a] == 4) return key(7, listOf(a, rest.first { it != a })); val b = by.getOrNull(1)
            if (n[a] == 3 && b != null && n[b] >= 2) return key(6, listOf(a, b)); if (fl >= 0) return key(5, c.filter { Cards.suit(it) == fl }.map { Cards.rank(it) }.sortedDescending().take(5))
            val r = run { n[it] > 0 }; if (r > 0) return key(4, listOf(r)); if (n[a] == 3) return key(3, listOf(a) + rest.filter { it != a }.take(2))
            if (n[a] == 2 && b != null && n[b] == 2) return key(2, listOf(a, b, rest.first { it != a && it != b })); if (n[a] == 2) return key(1, listOf(a) + rest.filter { it != a }.take(3)); return key(0, rest.take(5))
        }
    }
}

class BlackjackRules(n: Int, seed: Long, deals: Int) : CardRules(n, seed, deals) {
    // v1+i tikish, v8+i holat (0 o'ynayapti, 1 to'xtadi, 2 oshdi); table — diler kartalari
    init { score.fill(500); dealIt() }
    override fun blank() = BlackjackRules(seats, seed, deals)
    private fun dealIt() { stock = shuffle(2); table.clear(); by.clear(); for (i in 0 until seats) { hands[i].clear(); v[1 + i] = 0; v[8 + i] = if (score[i] <= 0) 2 else 0 }; v[0] = 0; cur = 0; while (cur < seats && score[cur] <= 0) cur++ }
    override fun sort(seat: Int) {}
    fun sum(l: List<Int>): Int { var t = l.sumOf { val r = Cards.rank(it); (if (r == 14) 11 else min(10, r)).toInt() }; var a = l.count { Cards.rank(it) == 14 }; while (t > 21 && a-- > 0) t -= 10; return t }
    override val title get() = if (v[0] == 0) "Nechta ochko tikasiz?" else "Diler ${if (v[0] == 1) "${sum(table.take(1))} + ?" else "${sum(table)}"}   ·   sizda ${sum(hands[cur])}"
    override fun legal(): List<String> = if (v[0] == 0) listOf("b25", "b50", "b100").filter { it.drop(1).toInt() <= score[cur] }.ifEmpty { listOf("all") } else listOf("hit", "stand") + (if (hands[cur].size == 2 && score[cur] >= v[1 + cur]) listOf("double") else emptyList())
    override fun label(m: String) = when (m) { "hit" -> "Yana karta"; "stand" -> "Yetarli"; "double" -> "Ikki barobar"; "all" -> "Hammasi"; else -> m.drop(1) }
    override fun play(m: String) {
        if (v[0] == 0) { val b = if (m == "all") score[cur] else m.drop(1).toInt(); score[cur] -= b; v[1 + cur] = b; do cur++ while (cur < seats && score[cur] <= 0 && v[8 + cur] == 2); if (cur == seats) { v[0] = 1; for (i in 0 until seats) if (v[1 + i] > 0) give(i, 2); repeat(2) { table += stock.removeAt(stock.size - 1); by += -1 }; cur = -1; advance() }; return }
        when (m) { "hit" -> { give(cur, 1); if (sum(hands[cur]) > 21) v[8 + cur] = 2 else if (sum(hands[cur]) == 21) v[8 + cur] = 1 }; "double" -> { score[cur] -= v[1 + cur]; v[1 + cur] *= 2; give(cur, 1); v[8 + cur] = if (sum(hands[cur]) > 21) 2 else 1 }; else -> v[8 + cur] = 1 }
        if (v[8 + cur] != 0) advance()
    }
    private fun advance() {
        do cur++ while (cur < seats && (v[8 + cur] != 0 || v[1 + cur] == 0)); if (cur < seats) return
        v[0] = 2; while (sum(table) < 17) { table += stock.removeAt(stock.size - 1); by += -1 }; val d = sum(table); val res = ArrayList<String>()
        for (i in 0 until seats) { if (v[1 + i] == 0) continue; val s = sum(hands[i]); val b = v[1 + i]; val r = if (s > 21) 0 else if (s == 21 && hands[i].size == 2 && !(d == 21 && table.size == 2)) b * 5 / 2 else if (d > 21 || s > d) b * 2 else if (s == d) b else 0; score[i] += r; res += if (r > b) "+${r - b}" else if (r == b) "0" else "−$b" }
        note = "Diler $d  ·  " + res.joinToString(" / "); last = ArrayList(table); lastBy = ArrayList(by); dealNo++; cur = 0; if (dealNo >= deals || score.all { it <= 0 }) done = true else dealIt()
    }
    override fun blind(seat: Int, r: Random) {}
    override fun quick(r: Random): String { val l = legal(); if (v[0] == 0) return l[min(l.size - 1, r.nextInt(3))]; val s = sum(hands[cur]); val d = sum(table.take(1)); return if (s in 10..11 && "double" in l && d < 10) "double" else if (s < 12 || s < 17 && d >= 7) "hit" else "stand" }
    override fun info(seat: Int) = "${score[seat]}" + if (v[1 + seat] > 0) "  ·  tikdi ${v[1 + seat]}" else ""
    override fun worth(seat: Int) = score[seat].toFloat()
}

class RummyRules(seed: Long, deals: Int) : CardRules(2, seed, deals) {
    // v1 — bosqich 0 olish, 1 tashlash; table — tashlanganlar
    init { dealIt() }
    override fun blank() = RummyRules(seed, deals)
    private fun dealIt() { stock = shuffle(2); table.clear(); by.clear(); for (i in 0..1) { hands[i].clear(); give(i, 10) }; table += stock.removeAt(stock.size - 1); by += -1; v[1] = 0; cur = dealNo % 2 }
    override fun sort(seat: Int) { val (_, m) = melds(hands[seat]); val u = m.flatten(); val rest = (hands[seat] - u.toSet()).sortedBy { Cards.rank(it) * 4 + Cards.suit(it) }; hands[seat].clear(); hands[seat].addAll(u + rest) }
    override val title get() = if (v[1] == 0) "Kolodadan yoki ustunidan bitta karta oling" else "Bitta karta tashlang. Ortiqcha: ${melds(hands[cur]).first}"
    override fun legal(): List<String> = if (v[1] == 0) listOf("stock", "pile") else hands[cur].map { "c$it" } + (closing()?.let { listOf("k$it") } ?: emptyList())
    private fun closing(): Int? = hands[cur].map { it to melds(hands[cur] - it).first }.minByOrNull { it.second }?.takeIf { it.second <= 10 }?.first
    override fun label(m: String) = when (m[0]) { 's' -> "Koloda (${stock.size})"; 'p' -> "Ustundagi ${Cards.name(table.last())}"; else -> "Yopish!" }
    override fun play(m: String) {
        if (v[1] == 0) { if (m == "stock") give(cur, 1) else { hands[cur] += table.removeAt(table.size - 1); by.removeAt(by.size - 1); sort(cur) }; v[1] = 1; return }
        val c = card(m); hands[cur].remove(c); table += c; by += cur; sort(cur)
        if (m[0] == 'k' || stock.size <= 2) { val a = melds(hands[cur]).first; val b = melds(hands[1 - cur]).first; if (m[0] == 'k') { if (a == 0) score[cur] += b + 25 else if (a < b) score[cur] += b - a else score[1 - cur] += a - b + 10 }; note = if (m[0] == 'k') "Yopildi: ortiqcha $a va $b" else "Koloda tugadi"; last = ArrayList(hands[1 - cur]); lastBy = ArrayList(last.map { 1 - cur }); dealNo++; if (dealNo >= deals) done = true else dealIt(); return }
        v[1] = 0; cur = 1 - cur
    }
    override fun blind(seat: Int, r: Random) {}
    override fun quick(r: Random): String { if (v[1] == 0) { val h = hands[cur]; val now = melds(h).first; val w = h + table.last(); val b = w.minOf { if (it == table.last()) 999 else melds(w - it).first }; return if (b < now - 2) "pile" else "stock" }; closing()?.let { return "k$it" }; val h = hands[cur]; return "c" + h.minByOrNull { c -> melds(h - c).first * 10 - near(c, h) * -4 - Cards.rank(c) } }
    private fun near(c: Int, h: List<Int>) = h.count { it != c && (Cards.rank(it) == Cards.rank(c) || Cards.suit(it) == Cards.suit(c) && abs(Cards.rank(it) - Cards.rank(c)) <= 2) }
    override fun info(seat: Int) = "${score[seat]} ochko"
    companion object {
        private fun cost(c: Int) = min(10, if (Cards.rank(c) == 14) 1 else Cards.rank(c))
        private fun low(c: Int) = if (Cards.rank(c) == 14) 1 else Cards.rank(c)
        /** Ortiqcha kartalar yig'indisi va eng yaxshi birikmalar. */
        fun melds(h: List<Int>): Pair<Int, List<List<Int>>> {
            val all = ArrayList<List<Int>>(); for ((_, g) in h.groupBy { Cards.rank(it) }) { if (g.size >= 3) all += g; if (g.size == 4) for (x in g) all += g - x }
            for ((_, g) in h.groupBy { Cards.suit(it) }) { val s = g.sortedBy { low(it) }; for (i in s.indices) { var j = i; while (j + 1 < s.size && low(s[j + 1]) == low(s[j]) + 1) { j++; if (j - i >= 2) all += s.subList(i, j + 1).toList() } } }
            val total = h.sumOf { cost(it) }; var best = total; var pick: List<List<Int>> = emptyList()
            fun go(i: Int, used: Set<Int>, saved: Int, p: List<List<Int>>) { if (total - saved < best) { best = total - saved; pick = p }; for (k in i until all.size) { val m = all[k]; if (m.none { it in used }) go(k + 1, used + m, saved + m.sumOf { cost(it) }, p + listOf(m)) } }
            go(0, emptySet(), 0, emptyList()); return best to pick
        }
    }
}

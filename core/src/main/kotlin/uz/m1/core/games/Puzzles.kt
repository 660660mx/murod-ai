package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Tik turgan taxtali boshqotirmalar uchun kamera: taxta markazi nolda, kengligi [half] * 2. */
abstract class WallGame(def: GameDef, private val half: Float, private val halfTall: Float) : TapGame(def) {
    override val camera get() = Pose(Vec3(0f, 0f, 12f)); override val needWide get() = half / 12f; override val needTall get() = halfTall / 12f; override val shadow get() = 8f to 12f
    override val place get() = listOf(Place.SWEET, Place.MOUNTAIN, Place.DUSK, Place.CITY, Place.SPACE)[(stage + def.id) % 5]; override val haze get() = when (place) { Place.SWEET -> Vec3(.78f, .64f, .72f); Place.MOUNTAIN -> Vec3(.60f, .70f, .78f); Place.DUSK -> Vec3(.62f, .34f, .26f); Place.CITY -> Vec3(.06f, .07f, .13f); else -> Vec3(.04f, .04f, .09f) }
    protected fun panel(w: Float, h: Float, y: Float = 0f, c: FloatArray = rgb(.045f, .055f, .085f)) { put(Kit.BOX, Vec3(0f, y, -.6f), floatArrayOf(c[0] * 3, c[1] * 3, c[2] * 3, 1f), Vec3(w + .5f, h + .5f, .5f), rough = .3f); put(Kit.BOX, Vec3(0f, y, -.5f), c, Vec3(w + .1f, h + .1f, .5f), rough = .8f) }
}

class Merge2048(def: GameDef) : WallGame(def, 4.1f, 5.3f) {
    private var b = IntArray(16); private var old = Array(16) { Vec3(0f, 0f, 0f) }; private var pop = FloatArray(16); private val sw = Swipe(); private var slide = 1f; private val want get() = 128 shl stage
    private fun at(k: Int) = Vec3((k % 4 - 1.5f) * 1.72f, (1.5f - k / 4) * 1.72f + .55f, 0f)
    override fun build() { b = IntArray(16); pop = FloatArray(16); spawn(); spawn(); for (k in 0..15) old[k] = at(k); slide = 1f }
    private fun spawn() { val e = (0..15).filter { b[it] == 0 }; if (e.isEmpty()) return; val k = e.random(rnd); b[k] = if (rnd.nextInt(10) == 0) 4 else 2; pop[k] = -1f; old[k] = at(k) }
    private fun line(d: Int, i: Int) = IntArray(4) { j -> when (d) { 2 -> i * 4 + j; 0 -> i * 4 + 3 - j; 1 -> j * 4 + i; else -> (3 - j) * 4 + i } }
    private fun shift(d: Int, real: Boolean): Boolean { val n = b.copyOf(); val o = Array(16) { at(it) }; val p = FloatArray(16); var moved = false; var gain = 0
        for (i in 0..3) { val l = line(d, i); var w = 0; var last = 0; for (k in l) { val v = n[k]; if (v == 0) continue; n[k] = 0; if (last == v) { val t = l[w - 1]; n[t] = v * 2; gain += v * 2; p[t] = 1f; last = 0; moved = true; o[t] = at(k) } else { val t = l[w]; n[t] = v; if (t != k) moved = true; o[t] = at(k); w++; last = v } } }
        if (real && moved) { b = n; old = o; pop = p; slide = 0f; add(gain / 4); spawn(); play(if (gain > 0) Sound.BALL else Sound.TICK) }; return moved }
    override fun targets() { listOf("2" to "←", "1" to "↑", "3" to "↓", "0" to "→").forEachIndexed { i, (k, l) -> keys += Key(k, l, Vec3((i - 1.5f) * 1.8f, -4.35f, .2f), 1.6f, 1.15f, rgb(.10f, .26f, .50f)) } }
    override fun key(id: String) = go(id.toInt())
    private fun go(d: Int) { shift(d, true); if (b.max() >= want) win(300 + stage * 80) else if ((0..3).none { shift(it, false) }) lose() }
    override fun tick(dt: Float) { slide = min(1f, slide + dt * 9); for (k in 0..15) pop[k] = if (pop[k] > 0) max(0f, pop[k] - dt * 5) else min(0f, pop[k] + dt * 7); val d = sw.read(c, dt); if (d >= 0 && hoverKey == null) go(d) }
    override fun paint(i: GameInput) { panel(7.1f, 7.1f, .55f); for (k in 0..15) put(Kit.SOFT, at(k) + Vec3(0f, 0f, -.22f), rgb(.10f, .12f, .17f), Vec3(1.58f, 1.58f, .2f)); for (k in 0..15) { val v = b[k]; if (v == 0) continue; val lg = 31 - Integer.numberOfLeadingZeros(v); val z = if (pop[k] > 0) 1 + pop[k] * .16f else 1 + pop[k] * .9f; val p = lerp(old[k], at(k), slide); val col = Look.hue(((lg * .085f + .08f) % 1f), .80f, .50f + lg * .025f); put(Kit.SOFT, p + Vec3(0f, 0f, .08f), col, Vec3(1.56f, 1.56f, .50f) * z, rough = .25f, glow = .10f + lg * .03f); text("$v", p + Vec3(0f, 0f, .35f), .86f * z, WHITE, glow = .6f, fit = 1.30f) }; paintKeys(); goal = "$want ni yig‘ing. Eng kattasi ${b.max()}" }
}

class Sudoku(def: GameDef) : WallGame(def, 5.0f, 6.9f) {
    private var sol = IntArray(81); private var g = IntArray(81); private var fix = BooleanArray(81); private var pick = -1; private var wrong = 0; private var bad = -1; private var badT = 0f; private val u = 1.02f
    private fun at(k: Int) = Vec3((k % 9 - 4f) * u, (4f - k / 9) * u + 1.5f, 0f)
    override fun build() { pick = -1; wrong = 0; sol = full(rnd); g = carve(sol, intArrayOf(50, 43, 37, 32, 28)[stage], rnd); fix = BooleanArray(81) { g[it] != 0 }; left = intArrayOf(600, 900, 1200, 1500, 1800)[stage].toFloat(); pick = g.indexOf(0) }
    override fun targets() { for (k in 0..80) if (!fix[k]) spots += Spot(k, at(k), .5f); for (n in 1..9) keys += Key("$n", "$n", Vec3(((n - 1) % 5 - (if (n <= 5) 2f else 1.5f)) * 1.75f, if (n <= 5) -4.25f else -5.65f, .2f), 1.6f, 1.22f, if (g.count { it == n } >= 9) rgb(.08f, .09f, .11f) else rgb(.08f, .25f, .50f)) }
    override fun tap(id: Int) { pick = id; play(Sound.CLICK) }
    override fun key(id: String) { val k = pick; if (k < 0 || fix[k]) return; val n = id.toInt(); if (sol[k] == n) { g[k] = n; fix[k] = true; add(8); play(Sound.STONE); val x = k % 9; val y = k / 9; if ((0..8).all { fix[y * 9 + it] } || (0..8).all { fix[it * 9 + x] }) { add(25); play(Sound.WIN) }; if (fix.all { it }) win(300 + stage * 60 - wrong * 30) } else { wrong++; bad = k; badT = .6f; g[k] = 0; play(Sound.WOOD); if (wrong >= 5) lose() } }
    override fun paint(i: GameInput) { badT -= i.dt; panel(9.4f, 9.4f, 1.5f); val v = if (pick >= 0) g[pick] else 0
        for (k in 0..80) { val x = k % 9; val y = k / 9; val z = (x / 3 + y / 3) % 2 == 0; val same = pick >= 0 && (x == pick % 9 || y == pick / 9); val c0 = if (k == bad && badT > 0) RED else if (k == pick) rgb(.10f, .42f, .80f) else if (v != 0 && g[k] == v) rgb(.10f, .30f, .50f) else { val b0 = if (z) .20f else .085f; val a = if (same) .06f else 0f; rgb(b0 + a, b0 * 1.15f + a, b0 * 1.5f + a) }; put(Kit.SOFT, at(k) + Vec3(0f, 0f, -.15f), c0, Vec3(.96f, .96f, .24f), glow = if (k == hover) .5f else if (k == pick) .3f else .05f); if (g[k] != 0) text("${g[k]}", at(k) + Vec3(0f, 0f, .02f), .80f, if (fix[k]) WHITE else GOLD) }
        paintKeys(); goal = "Katakni tanlang, so‘ng raqamni bosing. Xato $wrong / 5" }
    companion object {
        fun full(r: Random): IntArray { val n = (1..9).shuffled(r); val rows = (0..2).shuffled(r).flatMap { b -> (0..2).shuffled(r).map { b * 3 + it } }; val cols = (0..2).shuffled(r).flatMap { b -> (0..2).shuffled(r).map { b * 3 + it } }; return IntArray(81) { k -> val y = rows[k / 9]; val x = cols[k % 9]; n[(y * 3 + y / 3 + x) % 9] } }
        fun count(g: IntArray, limit: Int = 2): Int { var best = -1; var mask = 0; var few = 10; for (k in 0..80) if (g[k] == 0) { var m = 0x3FE; val x = k % 9; val y = k / 9; for (j in 0..8) { m = m and (1 shl g[y * 9 + j]).inv() and (1 shl g[j * 9 + x]).inv() and (1 shl g[(y / 3 * 3 + j / 3) * 9 + x / 3 * 3 + j % 3]).inv() }; val c = Integer.bitCount(m and 0x3FE); if (c < few) { few = c; best = k; mask = m and 0x3FE; if (c == 0) return 0 } }; if (best < 0) return 1; var n = 0; for (v in 1..9) if (mask shr v and 1 == 1) { g[best] = v; n += count(g, limit - n); g[best] = 0; if (n >= limit) break }; return n }
        /** Yagona yechim saqlanadigan qilib kataklar bo'shatiladi. */
        fun carve(s: IntArray, clues: Int, r: Random): IntArray { val g = s.copyOf(); var n = 81; for (k in (0..80).shuffled(r)) { if (n <= clues) break; val v = g[k]; g[k] = 0; if (count(g.copyOf()) != 1) g[k] = v else n-- }; return g }
    }
}

/** Rasm bo'laklari aralashgan: ikkitasini tanlab joyini almashtiring. */
class Mosaic(def: GameDef) : WallGame(def, 4.7f, 5.2f) {
    private var n = 3; private var order = IntArray(9); private var pick = -1; private val pos = HashMap<Int, Vec3>(); private var pic = 0; private var tries = 0; private var drag = false
    private val size = 8.4f; private fun at(s: Int) = Vec3((s % n - (n - 1) / 2f) * size / n, ((n - 1) / 2f - s / n) * size / n, 0f)
    override fun build() { n = intArrayOf(3, 4, 6, 6, 8)[stage]; pic = (stage + rnd.nextInt(5)) % 5; do order = (0 until n * n).shuffled(rnd).toIntArray() while (order.indices.count { order[it] == it } > 1); pick = -1; pos.clear(); tries = 0; drag = false; left = intArrayOf(90, 150, 280, 240, 420)[stage].toFloat() }
    override fun targets() { for (s in order.indices) if (order[s] != s) spots += Spot(s, at(s), size / n / 2) }
    override fun tap(id: Int) { if (pick < 0) { pick = id; drag = true; play(Sound.CLICK) } else if (pick == id) pick = -1 else swap(id) }
    private fun swap(id: Int) { val a = order[pick]; order[pick] = order[id]; order[id] = a; tries++; var ok = 0; for (s in intArrayOf(pick, id)) if (order[s] == s) ok++; if (ok > 0) { add(ok * 500 / (n * n)); play(Sound.STONE) } else play(Sound.WOOD); pick = -1; drag = false; if (order.indices.all { order[it] == it }) win(250 + left.toInt()) }
    override fun tick(dt: Float) { if (drag && c.release) { drag = false; if (pick >= 0 && hover >= 0 && hover != pick) swap(hover) } }
    override fun paint(i: GameInput) { panel(size, size); val m = RES / n; val q = size / RES
        for (s in order.indices) { val t = order[s]; val held = s == pick; var to = at(s) + Vec3(0f, 0f, if (held) .7f else if (s == hover) .25f else 0f); if (held && drag && c.act) cursorAt()?.let { to = it + Vec3(0f, 0f, .7f) }; val p = lerp(pos[t] ?: to, to, min(1f, i.dt * 13)); pos[t] = p; val ok = t == s; put(Kit.BOX, p + Vec3(0f, 0f, -.12f), if (held) GOLD else if (ok) rgb(.10f, .35f, .18f) else rgb(.6f, .6f, .62f), Vec3(size / n * .985f, size / n * .985f, .18f), glow = if (held) .6f else 0f)
            val k = if (ok) 1f else .965f; for (y in 0 until m) for (x in 0 until m) { val u = t % n * m + x; val v = t / n * m + y; put(Kit.BOX, p + Vec3((x - (m - 1) / 2f) * q * k, ((m - 1) / 2f - y) * q * k, .02f), image(pic, (u + .5f) / RES, (v + .5f) / RES), Vec3(q * k, q * k, .14f), rough = .6f) } }
        goal = "Rasmni tiklang: ikki bo‘lakni tanlab almashtiring. To‘g‘ri ${order.indices.count { order[it] == it }} / ${n * n}" }
    private fun cursorAt(): Vec3? { val r = c.ray ?: return null; val t = -r.from.z / r.dir.z; return if (t > 0) r.at(t) else null }
    companion object {
        const val RES = 24
        /** Bizning beshta suratimiz: tog'da quyosh, yelkan, lola, tungi shahar, gumbaz. */
        fun image(k: Int, u: Float, v: Float): FloatArray { fun mix(a: FloatArray, b: FloatArray, t: Float) = floatArrayOf(lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t), 1f)
            fun d(x: Float, y: Float) = hypot(u - x, v - y)
            return when (k) {
                0 -> { val sky = mix(rgb(.10f, .12f, .40f), rgb(.95f, .42f, .16f), v * 1.4f); if (v > .78f + .04f * sin(u * 20)) rgb(.05f, .18f + u * .08f, .06f) else if (v > .50f + abs(u - .62f) * .8f) (if (v < .58f + abs(u - .62f) * .6f) rgb(.85f, .88f, .95f) else rgb(.20f, .16f, .30f)) else if (v > .58f + abs(u - .2f) * .6f) rgb(.30f, .18f, .34f) else if (d(.28f, .34f) < .13f) rgb(1f, .80f, .25f) else sky }
                1 -> if (v > .66f) mix(rgb(.04f, .40f, .60f), rgb(.02f, .12f, .32f), (v - .66f) * 3 + .12f * sin(u * 25 + v * 40)) else if (v > .60f && abs(u - .5f) < .24f - (v - .6f)) rgb(.45f, .18f, .06f) else if (u > .49f && u < .52f && v > .12f) rgb(.3f, .16f, .08f) else if (u > .52f && u < .52f + (v - .12f) * .55f && v > .12f && v < .56f) rgb(.92f, .90f, .84f) else if (u < .48f && u > .48f - (v - .2f) * .5f && v > .2f && v < .56f) rgb(.85f, .12f, .10f) else if (d(.82f, .18f) < .09f) rgb(1f, .85f, .3f) else mix(rgb(.20f, .50f, .88f), rgb(.65f, .82f, .92f), v * 1.4f)
                2 -> { val a = kotlin.math.atan2(v - .38f, u - .5f); val r = d(.5f, .38f); if (r < .08f) rgb(.95f, .70f, .08f) else if (r < .23f + .07f * cos(a * 6)) mix(rgb(.95f, .20f, .35f), rgb(.65f, .04f, .22f), r * 3) else if (abs(u - .5f) < .025f && v > .5f || d(.36f, .74f) < .10f && u < .49f && v > .68f || d(.64f, .82f) < .10f && v > .76f) rgb(.08f, .42f, .10f) else if (v > .92f) rgb(.28f, .16f, .07f) else mix(rgb(.55f, .80f, .75f), rgb(.90f, .88f, .60f), v) }
                3 -> { val n = (u * 8).toInt(); val h = .35f + (n * 37 % 11) * .035f; if (v > h) (if (((u * 24).toInt() % 3) != 0 && (v * 24).toInt() % 2 == 0 && (n * 7 + (v * 24).toInt() * 5 + (u * 24).toInt()) % 3 != 0) rgb(1f, .78f, .25f) else rgb(.06f + n * .01f, .07f, .16f)) else if (d(.2f, .16f) < .08f && d(.235f, .14f) > .07f) rgb(.95f, .95f, .80f) else if (((u * 24).toInt() * 31 + (v * 24).toInt() * 17) % 29 == 0) rgb(.9f, .9f, 1f) else mix(rgb(.03f, .03f, .14f), rgb(.22f, .10f, .34f), v * 2) }
                else -> if (v > .88f) rgb(.60f, .45f, .28f) else if (d(.5f, .34f) < .19f && v < .38f || abs(u - .5f) < .02f && v > .09f && v < .2f) (if ((u * 24).toInt() % 2 == 0) rgb(.03f, .52f, .66f) else rgb(.02f, .40f, .58f)) else if (abs(u - .5f) < .24f && v > .38f) (if (abs(u - .5f) < .11f && v > .56f + abs(u - .5f) * .8f) rgb(.08f, .10f, .22f) else if (v < .45f || abs(u - .5f) > .20f) rgb(.05f, .28f, .58f) else rgb(.82f, .64f, .40f)) else if (abs(abs(u - .5f) - .38f) < .05f && v > .2f) (if (v < .27f) rgb(.03f, .5f, .62f) else if ((v * 24).toInt() % 3 == 0) rgb(.08f, .32f, .58f) else rgb(.78f, .58f, .36f)) else mix(rgb(.25f, .50f, .85f), rgb(.90f, .78f, .62f), v)
            } }
    }
}

class Match3(def: GameDef) : WallGame(def, 4.6f, 5.4f) {
    private val w = 7; private val h = 8; private var g = IntArray(w * h); private var off = FloatArray(w * h); private var kinds = 5; private var pick = -1; private var moves = 25; private var need = 100; private var got = 0; private var wait = 0f; private var chain = 0; private class Bit(val p: Vec3, val v: Vec3, val c: FloatArray, var t: Float); private val bits = ArrayList<Bit>(); private var swapA = -1; private var swapB = -1; private var swapT = 0f; private var back = false; private var dragging = false
    private fun at(k: Int) = Vec3((k % w - (w - 1) / 2f) * 1.22f, ((h - 1) / 2f - k / w) * 1.22f, 0f)
    override fun build() { kinds = 5 + stage / 3; do { for (k in g.indices) do g[k] = rnd.nextInt(kinds) while (bad(k)) } while (!possible()); off.fill(0f); pick = -1; moves = intArrayOf(22, 24, 25, 26, 28)[stage]; need = intArrayOf(45, 75, 95, 120, 150)[stage]; got = 0; wait = 0f; bits.clear(); swapA = -1 }
    private fun bad(k: Int) = k % w >= 2 && g[k - 1] == g[k] && g[k - 2] == g[k] || k / w >= 2 && g[k - w] == g[k] && g[k - 2 * w] == g[k]
    private fun found(): Set<Int> { val s = HashSet<Int>(); for (k in g.indices) { val t = g[k] % 10; if (g[k] < 0) continue; if (k % w <= w - 3 && g[k + 1] >= 0 && g[k + 2] >= 0 && g[k + 1] % 10 == t && g[k + 2] % 10 == t) s += listOf(k, k + 1, k + 2); if (k / w <= h - 3 && g[k + w] >= 0 && g[k + 2 * w] >= 0 && g[k + w] % 10 == t && g[k + 2 * w] % 10 == t) s += listOf(k, k + w, k + 2 * w) }; return s }
    private fun swap(a: Int, b: Int) { val t = g[a]; g[a] = g[b]; g[b] = t }
    private fun possible(): Boolean { for (k in g.indices) for (d in intArrayOf(1, w)) { if (d == 1 && k % w == w - 1 || k + d >= g.size) continue; swap(k, k + d); val ok = found().isNotEmpty(); swap(k, k + d); if (ok) return true }; return false }
    private fun near(a: Int, b: Int) = abs(a % w - b % w) + abs(a / w - b / w) == 1
    override fun targets() { if (wait > 0 || swapA >= 0) return; for (k in g.indices) spots += Spot(k, at(k), .6f) }
    override fun tap(id: Int) { if (pick >= 0 && near(pick, id)) start(pick, id) else { pick = if (pick == id) -1 else id; dragging = true; play(Sound.CLICK) } }
    private fun start(a: Int, b: Int) { swapA = a; swapB = b; swapT = 0f; back = false; pick = -1; dragging = false; play(Sound.WHOOSH) }
    override fun tick(dt: Float) {
        bits.forEach { it.t -= dt }; bits.removeAll { it.t <= 0 }; if (!c.act) dragging = false
        if (dragging && pick >= 0 && wait <= 0 && swapA < 0) { val a = at(pick); val r = c.ray; if (r != null) { val p = r.at(-r.from.z / r.dir.z) - a; if (hypot(p.x, p.y) > .75f) { val b = if (abs(p.x) > abs(p.y)) pick + (if (p.x > 0) 1 else -1) else pick + (if (p.y > 0) -w else w); if (b in g.indices && near(pick, b)) start(pick, b) else dragging = false } } }
        if (swapA >= 0) { swapT += dt * 6; if (swapT >= 1) { if (!back) { swap(swapA, swapB); if (found().isEmpty()) { swap(swapA, swapB); back = true; swapT = 0f; play(Sound.WOOD) } else { moves--; chain = 0; swapA = -1; burst() } } else swapA = -1 }; return }
        var fall = false; for (k in off.indices) if (off[k] > 0) { off[k] = max(0f, off[k] - dt * (9f + off[k])); fall = true }; if (fall) { wait = .05f; return }
        if (wait > 0) { wait -= dt; if (wait <= 0) { if (found().isNotEmpty()) burst() else { if (got >= need) win(200 + moves * 25) else if (moves <= 0) lose() else if (!possible()) { do for (k in g.indices) do g[k] = rnd.nextInt(kinds) while (bad(k)) while (!possible()) } } } }
    }
    private fun burst() {
        val s = HashSet(found()); chain++; val line = s.filter { g[it] >= 10 }; for (k in line) for (j in g.indices) if (j % w == k % w || j / w == k / w) s += j
        val group = found().groupBy { g[it] % 10 }.values.firstOrNull { it.size >= 4 }; val keep = group?.firstOrNull { it !in line }; got += s.size; add(s.size * 3 * chain); play(if (chain > 1) Sound.WIN else Sound.BALL)
        for (k in s) { repeat(2) { bits += Bit(at(k), Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .3f, rnd.nextFloat()) * 5f, COL[g[k] % 10], .45f) }; if (k == keep) g[k] = g[k] % 10 + 10 else g[k] = -1 }
        for (x in 0 until w) { var t = h - 1; for (y in h - 1 downTo 0) { val k = y * w + x; if (g[k] >= 0) { val to = t * w + x; if (to != k) { g[to] = g[k]; g[k] = -1; off[to] = (t - y).toFloat() }; t-- } }; val n = t + 1; while (t >= 0) { g[t * w + x] = rnd.nextInt(kinds); off[t * w + x] = n.toFloat(); t-- } }; wait = .1f
    }
    override fun paint(i: GameInput) { panel(w * 1.22f, h * 1.22f)
        for (k in g.indices) { put(Kit.SOFT, at(k) + Vec3(0f, 0f, -.32f), if ((k % w + k / w) % 2 == 0) rgb(.10f, .12f, .18f) else rgb(.075f, .09f, .14f), Vec3(1.18f, 1.18f, .2f)); if (g[k] < 0) continue; var p = at(k) + Vec3(0f, off[k] * 1.22f, .1f); if (swapA >= 0) { val u = if (back) 1 - swapT else swapT; if (k == swapA) p = lerp(at(swapA), at(swapB), u) + Vec3(0f, 0f, .3f) else if (k == swapB) p = lerp(at(swapB), at(swapA), u) }; if (p.y > h * .61f + .2f) continue; val z = if (k == pick) 1.12f + .05f * sin(time * 9) else if (k == hover) 1.08f else 1f; gem(g[k] % 10, p, z, if (k == pick) .5f else if (k == hover) .25f else .05f); if (g[k] >= 10) put(Kit.RING, p, WHITE, Vec3(1.1f, 1.1f, 1.1f), axisZ(time * 3), glow = 2.5f) }
        for (b in bits) { val t = .45f - b.t; ball(b.p + b.v * t + Vec3(0f, -7 * t * t, .5f), .16f * b.t * 2.2f, b.c, glow = 1.5f) }; goal = "Yig‘ildi $got / $need  ·  $moves yurish qoldi" }
    private fun gem(t: Int, p: Vec3, z: Float, g0: Float) { val c0 = COL[t]; when (t) { 0 -> put(Kit.GEM, p, c0, Vec3(1.15f, .95f, 1.15f) * z, axisX(.35f), .1f, .08f, g0); 1 -> put(Kit.SMOOTH, p, c0, Vec3(.88f, .88f, .88f) * z, Quat.IDENTITY, .1f, .08f, g0); 2 -> put(Kit.SOFT, p, c0, Vec3(.80f, .80f, .62f) * z, Quat.IDENTITY, .1f, .10f, g0); 3 -> put(Kit.PRISM, p, c0, Vec3(.98f, .90f, .55f) * z, Quat.IDENTITY, .1f, .10f, g0); 4 -> put(Kit.SOFT, p, c0, Vec3(.68f, .68f, .58f) * z, axisZ(PI.toFloat() / 4), .1f, .10f, g0); else -> put(Kit.CYL, p, c0, Vec3(.88f, .5f, .88f) * z, axisX(PI.toFloat() / 2), .1f, .10f, g0) } }
    private companion object { val COL = listOf(rgb(.06f, .45f, .95f), rgb(.92f, .10f, .10f), rgb(.10f, .70f, .20f), rgb(.95f, .62f, .05f), rgb(.60f, .15f, .85f), rgb(.95f, .40f, .65f)) }
}

/** Shakl terish: bo'laklarni tortib, bo'sh shaklni to'liq yoping. */
class Blocks(def: GameDef) : WallGame(def, 4.7f, 7.2f) {
    private class P(val cells: List<Pair<Int, Int>>, val color: FloatArray) { var at = ZERO; var home = ZERO; var set = -1; var show = ZERO; val w get() = cells.maxOf { it.first } + 1; val h get() = cells.maxOf { it.second } + 1 }
    private val ps = ArrayList<P>(); private var w = 4; private var h = 4; private var u = 1.3f; private var mask = BooleanArray(0); private var held = -1; private var grab = ZERO; private var sticky = false; private var heldFor = 0f
    private fun cell(x: Int, y: Int) = Vec3((x - (w - 1) / 2f) * u, (y - (h - 1) / 2f) * u + 2.9f, 0f)
    override fun build() {
        w = intArrayOf(4, 5, 5, 6, 7)[stage]; h = intArrayOf(3, 4, 5, 6, 6)[stage]; u = min(1.35f, 8.2f / w); val n = intArrayOf(3, 5, 6, 8, 9)[stage]; mask = BooleanArray(w * h) { true }; if (stage > 0) for (k in listOf(0, w - 1, w * h - w, w * h - 1).shuffled(rnd).take(stage)) mask[k] = false
        var own: IntArray; var tries = 0; do { own = IntArray(w * h) { if (mask[it]) -1 else -2 }; own.indices.filter { mask[it] }.shuffled(rnd).take(n).forEachIndexed { i, k -> own[k] = i }; while (own.any { it == -1 }) { val k = own.indices.filter { own[it] == -1 && next(it).any { q -> own[q] >= 0 } }.random(rnd); own[k] = next(k).filter { own[it] >= 0 }.map { own[it] }.minByOrNull { o -> own.count { it == o } * 3 + rnd.nextInt(5) }!! } } while ((0 until n).any { i -> own.count { it == i } < 2 } && tries++ < 60)
        ps.clear(); for (i in 0 until n) { val l = own.indices.filter { own[it] == i }; val x0 = l.minOf { it % w }; val y0 = l.minOf { it / w }; ps += P(l.map { it % w - x0 to it / w - y0 }, PAINT[i % PAINT.size]) }; ps.shuffle(rnd); val per = if (n <= 6) 3 else if (n <= 8) 4 else 3
        ps.forEachIndexed { i, p -> val rows = (n + per - 1) / per; val m = min(per, n - i / per * per); p.home = Vec3((i % per - (m - 1) / 2f) * 9.2f / per, -2.4f - (i / per) * (if (rows > 2) 1.75f else 2.35f), .3f); p.at = p.home; p.show = p.home }; held = -1; sticky = false; left = intArrayOf(90, 150, 210, 280, 360)[stage].toFloat()
    }
    private fun next(k: Int) = listOf(k - 1 to (k % w > 0), k + 1 to (k % w < w - 1), k - w to (k >= w), k + w to (k < w * h - w)).filter { it.second && mask[it.first] }.map { it.first }
    private fun scale(p: P) = if (p.set >= 0 || ps.getOrNull(held) === p) 1f else .50f
    private fun mid(p: P) = Vec3((p.w - 1) / 2f * u, (p.h - 1) / 2f * u, 0f)
    override fun targets() { if (held < 0) ps.forEachIndexed { i, p -> if (p.set < 0) spots += Spot(i, p.at, .95f) else spots += Spot(i, p.at, .55f * min(p.w, p.h) * u) } }
    override fun tap(id: Int) { held = id; ps[id].set = -1; heldFor = 0f; sticky = false; play(Sound.CLICK) }
    private fun point(): Vec3? { val r = c.ray ?: return null; return r.at(-r.from.z / r.dir.z) }
    private fun fit(p: P, at: Vec3): Int { val o = at - mid(p) - cell(0, 0); val x = Math.round(o.x / u); val y = Math.round(o.y / u); var best = -1; var d = 1.05f; for (dy in -1..1) for (dx in -1..1) { val a = x + dx; val b = y + dy; val q = hypot(o.x / u - a, o.y / u - b); if (q < d && p.cells.all { (cx, cy) -> val i = a + cx; val j = b + cy; i in 0 until w && j in 0 until h && mask[j * w + i] && ps.none { it !== p && it.set >= 0 && (i - it.set % w to j - it.set / w) in it.cells } }) { d = q; best = b * w + a } }; return best }
    override fun tick(dt: Float) {
        if (held < 0) return; val p = ps[held]; heldFor += dt; point()?.let { p.at = it + Vec3(0f, .9f, .6f) }; val drop = if (sticky) c.press else c.release || !c.act && heldFor > .1f
        if (drop && !sticky && heldFor < .28f) { sticky = true; return }; if (drop && heldFor > .05f) { val f = fit(p, p.at); if (f >= 0) { p.set = f; p.at = cell(f % w, f / w) + mid(p); play(Sound.STONE) } else { p.at = p.home; play(Sound.WOOD) }; held = -1; if (ps.all { it.set >= 0 }) { add(400); win(150 + left.toInt() * 2) } }
    }
    override fun paint(i: GameInput) { panel(9.1f, 6.9f * h / 5f.coerceAtLeast(h * 1f) + 1.2f, 2.9f); for (k in mask.indices) if (mask[k]) put(Kit.SOFT, cell(k % w, k / w) + Vec3(0f, 0f, -.25f), rgb(.12f, .15f, .22f), Vec3(u * .95f, u * .95f, .16f)); val hp = ps.getOrNull(held); if (hp != null) fit(hp, hp.at).let { f -> if (f >= 0) for ((x, y) in hp.cells) put(Kit.SOFT, cell(f % w + x, f / w + y) + Vec3(0f, 0f, -.14f), hp.color, Vec3(u * .9f, u * .9f, .1f), glow = .6f) }
        ps.forEachIndexed { k, p -> p.show = lerp(p.show, p.at, min(1f, i.dt * 20)); val z = scale(p); for ((x, y) in p.cells) put(Kit.SOFT, p.show + (Vec3(x * u, y * u, 0f) - mid(p)) * z, p.color, Vec3(u * .97f, u * .97f, .42f) * z, rough = .25f, glow = if (k == held) .25f else if (k == hover) .35f else .04f) }; goal = "Bo‘laklarni tortib shaklni to‘ldiring: ${ps.count { it.set >= 0 }} / ${ps.size}" }
}

/** So'z topish: ta'rif beriladi, aralash harflarni tartib bilan bosing. */
class Words(def: GameDef) : WallGame(def, 4.8f, 5.6f) {
    private var list = emptyList<Pair<String, String>>(); private var n = 0; private var tiles = emptyList<String>(); private val used = ArrayList<Int>(); private var bad = 0f; private var good = 0f; private var hints = 3
    private val word get() = split(list[n].first)
    override fun build() { list = BANK.filter { split(it.first).size in listOf(3..4, 4..5, 5..6, 6..7, 7..11)[stage] }.shuffled(rnd).take(6 + stage / 2); n = 0; hints = 3; left = 100f + stage * 25; load() }
    private fun load() { used.clear(); val w = word; val extra = List(max(0, stage - 1).coerceAtMost(12 - w.size)) { "AEIOUBDKLMNRST"[rnd.nextInt(14)].toString() }; tiles = (w + extra).shuffled(rnd) }
    private fun at(i: Int): Vec3 { val per = if (tiles.size > 8) 5 else 4; val m = min(per, tiles.size - i / per * per); return Vec3((i % per - (m - 1) / 2f) * 1.75f, -.9f - i / per * 1.75f, 0f) }
    override fun targets() { if (good > 0) return; for (k in tiles.indices) if (k !in used) spots += Spot(k, at(k), .85f); keys += Key("back", "← O‘chirish", Vec3(-2.3f, 1.0f, .1f), 4.1f, .95f, rgb(.34f, .12f, .10f)); keys += Key("hint", "Yordam ($hints)", Vec3(2.3f, 1.0f, .1f), 4.1f, .95f, rgb(.30f, .22f, .04f)) }
    override fun tap(id: Int) { used += id; play(Sound.CLICK); val w = word; if (used.size < w.size) return; if (used.map { tiles[it] } == w) { good = .9f; add(90 + stage * 10); play(Sound.WIN) } else { bad = .5f; left = max(1f, left - 4); play(Sound.WOOD) } }
    override fun key(id: String) { if (id == "back") used.removeLastOrNull() else if (hints > 0) { hints--; val w = word; while (used.isNotEmpty() && used.map { tiles[it] } != w.take(used.size)) used.removeAt(used.size - 1); tiles.indices.firstOrNull { it !in used && tiles[it] == w[used.size] }?.let { tap(it) } } }
    override fun tick(dt: Float) { if (good > 0) { good -= dt; if (good <= 0) { if (++n >= list.size) win(150 + left.toInt() * 2) else load() } }; if (bad > 0) { bad -= dt; if (bad <= 0) used.clear() } }
    override fun paint(i: GameInput) { if (n >= list.size) n = list.size - 1; panel(9f, 10.4f); val w = word; put(Kit.SOFT, Vec3(0f, 4.2f, -.1f), rgb(.07f, .20f, .32f), Vec3(8.8f, 1.3f, .3f)); text(list[n].second, Vec3(0f, 4.2f, .1f), .62f, WHITE, fit = 8.3f); val u = min(1.25f, 8.8f / w.size)
        for (k in w.indices) { val p = Vec3((k - (w.size - 1) / 2f) * u + if (bad > 0) sin(time * 60) * .08f else 0f, 2.55f, 0f); val s = used.getOrNull(k); put(Kit.SOFT, p, if (good > 0) GREEN else if (bad > 0) RED else if (s != null) rgb(.10f, .30f, .62f) else rgb(.12f, .14f, .20f), Vec3(u * .92f, 1.2f, .3f), glow = if (good > 0) .6f else 0f); if (s != null) text(tiles[s], p + Vec3(0f, 0f, .2f), .80f, WHITE, fit = u * .8f) }
        for (k in tiles.indices) if (k !in used) { put(Kit.SOFT, at(k), rgb(.80f, .62f, .34f), Vec3(1.55f, 1.55f, .5f) * (if (k == hover) 1.08f else 1f), rough = .4f, glow = if (k == hover) .4f else 0f); text(tiles[k], at(k) + Vec3(0f, 0f, .30f), 1.0f, rgb(.10f, .05f, .02f), glow = 0f) }; paintKeys(); goal = "So‘z ${min(n + 1, list.size)} / ${list.size}" }
    companion object {
        fun split(w: String): List<String> { val out = ArrayList<String>(); var i = 0; while (i < w.length) { val two = w.substring(i, min(w.length, i + 2)); if (two in listOf("O‘", "G‘", "SH", "CH", "NG")) { out += two; i += 2 } else { out += w[i].toString(); i++ } }; return out }
        val BANK = listOf("NON" to "Dasturxon ko‘rki", "SUV" to "Hayot manbai", "TOG‘" to "Cho‘qqisi qorli", "KUN" to "Tundan keyin keladi", "QOR" to "Qishda yog‘adi", "YER" to "Biz yashaydigan sayyora", "OLMA" to "Yumaloq shirin meva", "ANOR" to "Ichi to‘la qizil dona", "KITOB" to "Bilim manbai", "QALAM" to "Yozish uchun", "BOLA" to "Katta bo‘lib ulg‘ayadi", "DARYO" to "Oqar suv", "BAHOR" to "Daraxtlar gullaydi", "PAXTA" to "Oq oltin", "UZUM" to "Boshi tokda osilgan", "QUYOSH" to "Yorug‘lik va issiqlik beradi", "YULDUZ" to "Tunda osmonda yonadi", "MAKTAB" to "Bolalar o‘qiydigan joy", "GILAM" to "Polga to‘shaladi", "PALOV" to "Guruch va sabzidan", "SOMSA" to "Tandirda pishadi", "CHOYNAK" to "Choy damlanadi", "QOVUN" to "Yozning shirin mevasi", "TARVUZ" to "Yashil po‘stli, ichi qizil", "SAMARQAND" to "Registon shahri", "BUXORO" to "Minorai Kalon shahri", "TOSHKENT" to "Poytaxtimiz", "XIVA" to "Ichan qal’a shahri", "FARG‘ONA" to "Vodiy viloyati", "NAVRO‘Z" to "Bahor bayrami", "TELEFON" to "Qo‘ng‘iroq qilinadi", "KOMPYUTER" to "Hisoblash mashinasi", "SHAXMAT" to "Shohli stol o‘yini", "FUTBOL" to "To‘p va ikki darvoza", "MASHINA" to "To‘rt g‘ildirakli", "TAYYORA" to "Osmonda uchadi", "POYEZD" to "Relsda yuradi", "KAPALAK" to "Rangli qanotli hasharot", "BULBUL" to "Sayroqi qush", "LAYLAK" to "Uzun oyoqli qush", "ARSLON" to "Hayvonlar shohi", "TOSHBAQA" to "Uyini orqalab yuradi", "QUYON" to "Uzun quloqli", "SHIFOKOR" to "Bemorni davolaydi", "O‘QITUVCHI" to "Dars beradi", "OSHPAZ" to "Taom pishiradi", "MUHANDIS" to "Loyiha tuzadi", "KUTUBXONA" to "Kitoblar saqlanadi", "BOG‘BON" to "Daraxt parvarishlaydi", "DEHQON" to "Yerni haydab ekadi", "VATAN" to "Tug‘ilgan yurt", "DO‘ST" to "Qiyin kunda yoningda", "OILA" to "Eng yaqin kishilaring", "DUTOR" to "Ikki torli cholg‘u", "DOIRA" to "Usul beradigan cholg‘u", "SHAMOL" to "Ko‘rinmaydi, ammo esadi", "BULUT" to "Osmondagi oq paxta", "KAMALAK" to "Yomg‘irdan keyin yetti rang", "MUZQAYMOQ" to "Sovuq shirinlik", "ASALARI" to "Gul shirasini yig‘adi", "GUMBAZ" to "Me’moriy yarim shar", "MINORA" to "Baland inshoot", "KARVON" to "Ipak yo‘lida yurgan", "TUYA" to "Cho‘l kemasi", "ELEKTR" to "Simda oquvchi quvvat", "SOAT" to "Vaqtni ko‘rsatadi", "KO‘PRIK" to "Daryo ustidan o‘tadi", "ODOB" to "Insonning ziynati", "SABR" to "Tagi sariq oltin", "BILIM" to "Kuchdan ustun boylik", "QAHRAMON" to "Jasorat ko‘rsatgan inson")
    }
}

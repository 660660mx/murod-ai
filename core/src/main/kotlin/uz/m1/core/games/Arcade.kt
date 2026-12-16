package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Meva kesish: qo'lning o'zi — tig'. Chimchilash kerak emas, ikki qo'l ham ishlaydi. */
class Slice(def: GameDef) : WallGame(def, 4.4f, 5.6f) {
    private class F(var p: Vec3, var v: Vec3, val t: Int, val r: Float) { var cut = false; var dir = 0f; var age = 0f }
    private val list = ArrayList<F>(); private val trail = Array(2) { ArrayDeque<Vec3>() }; private var next = 1f; private var lives = 3; private var got = 0; private var need = 20; private var combo = 0; private var comboT = 0f; private class J(val p: Vec3, val v: Vec3, var t: Float, val c: FloatArray); private val juice = ArrayList<J>(); private var word = ""; private var wordT = 0f
    override val magnet get() = 0f
    override fun build() { list.clear(); trail.forEach { it.clear() }; next = 1f; lives = 3; got = 0; need = 20 + stage * 12; combo = 0; juice.clear(); left = 60f + stage * 12 }
    override fun targets() {}
    override fun tick(dt: Float) {
        next -= dt; comboT -= dt; wordT -= dt; if (comboT <= 0) { if (combo >= 3) { add(combo * 5); word = "$combo ta birdan!"; wordT = 1f }; combo = 0 }
        if (next <= 0) { next = 1.5f - heat * .75f; repeat(1 + rnd.nextInt(2 + stage / 2)) { val x = (rnd.nextFloat() - .5f) * 6.4f; val t = if (rnd.nextFloat() < .08f + stage * .035f) 9 else rnd.nextInt(6); list += F(Vec3(x, -6.4f, 0f), Vec3(-x * .35f + (rnd.nextFloat() - .5f) * 1.6f, 10.6f + rnd.nextFloat() * 2.2f, 0f), t, if (t == 3) .95f else .70f) } ; play(Sound.WHOOSH) }
        val h = listOf(if (c.on) Vec3(c.x * 4.4f, c.y * 5.4f, .6f) else null, if (c.on2) Vec3(c.x2 * 4.4f, c.y2 * 5.4f, .6f) else null)
        for (k in 0..1) { val q = trail[k]; val p = h[k]; if (p == null) { q.clear(); continue }; val a = q.lastOrNull(); q += p; while (q.size > 9) q.removeFirst(); if (a == null) continue; val d = p - a; val sp = d.length() / max(dt, .004f); if (sp < 5.5f) continue
            for (f in list) if (!f.cut) { val t = ((f.p - a).dot(d) / max(1e-4f, d.dot(d))).coerceIn(0f, 1f); val e = a + d * t - f.p; if (hypot(e.x, e.y) < f.r + .25f) { f.cut = true; f.dir = kotlin.math.atan2(d.y, d.x); f.age = 0f; if (f.t == 9) { lives--; play(Sound.CRASH); list.forEach { if (it.t != 9) it.cut = true }; repeat(16) { juice += J(f.p, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat()) * 12f, .6f, ORANGE) }; if (lives <= 0) { lose(); return } } else { got++; combo++; comboT = .28f; add(8); play(Sound.BALL); repeat(7) { juice += J(f.p, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .2f, rnd.nextFloat()) * 6f, .6f, IN[f.t]) } } } } }
        for (f in list) { f.v += Vec3(0f, -10.5f * dt, 0f); f.p += f.v * dt; f.age += dt; if (!f.cut && f.t != 9 && f.p.y < -6.8f && f.v.y < 0) { f.cut = true; f.p = Vec3(0f, -20f, 0f); lives--; play(Sound.WOOD); if (lives <= 0) { lose(); return } } }; list.removeAll { it.p.y < -7.5f }; juice.forEach { it.t -= dt }; juice.removeAll { it.t <= 0 }; if (got >= need) win(250 + lives * 80)
    }
    override fun timeUp() = if (got >= need * .8f) win(150) else lose()
    override fun paint(i: GameInput) { box(Vec3(0f, 0f, -3f), Vec3(26f, 26f, .3f), rgb(.20f, .11f, .05f), rough = .7f); for (k in -4..4) box(Vec3(k * 2.6f, 0f, -2.84f), Vec3(.06f, 26f, .05f), rgb(.09f, .045f, .02f))
        for (f in list) { val q = axisX(f.age * 3) * axisZ(f.age * 2); if (f.t == 9) { ball(f.p, 1.2f, DARK, .25f); limb(f.p, f.p + q.rotate(Vec3(0f, .85f, 0f)), .06f, WOOD); ball(f.p + q.rotate(Vec3(0f, .9f, 0f)), .22f, ORANGE, glow = 4f); text("×", f.p + Vec3(0f, 0f, .65f), .9f, RED, glow = 1f); continue }
            val e = Vec3(1f, if (f.t == 3) 1.15f else 1f, 1f) * (f.r * 2); if (!f.cut) { put(Kit.SMOOTH, f.p, OUT[f.t], e, q, rough = .25f); if (f.t != 3) { limb(f.p + q.rotate(Vec3(0f, f.r, 0f)), f.p + q.rotate(Vec3(.08f, f.r + .25f, 0f)), .04f, WOOD); put(Kit.WING, f.p + q.rotate(Vec3(.05f, f.r + .1f, 0f)), GREEN, Vec3(.4f, .4f, 1f), q) } else for (k in 0..5) put(Kit.RING, f.p, rgb(.02f, .16f, .04f), Vec3(f.r * 2.02f, f.r * 2.3f, f.r * .5f), q * axisY(k * .52f)) }
            else for (s in intArrayOf(-1, 1)) { val n = Vec3(-sin(f.dir), cos(f.dir), 0f) * s.toFloat(); val p = f.p + n * (.15f + f.age * 2.2f); val r = axisZ(f.dir) * axisX(s * f.age * 4); put(Kit.BALL, p, OUT[f.t], Vec3(f.r * 2, f.r * 1.02f, f.r * 2), r, rough = .25f); put(Kit.CYL, p - n * .02f + r.rotate(Vec3(0f, -s * f.r * .1f, 0f)), IN[f.t], Vec3(f.r * 1.86f, f.r * .9f, f.r * 1.86f), r, rough = .4f, glow = .15f) } }
        for (j in juice) { val t = .6f - j.t; ball(j.p + j.v * t + Vec3(0f, -6 * t * t, 0f), .20f * j.t * 1.6f, j.c, glow = .5f) }; for (q in trail) for (k in 1 until q.size) limb(q[k - 1], q[k], .012f + k * .010f, WHITE, glow = 3f); for (q in trail) q.lastOrNull()?.let { ball(it, .24f, CYAN, glow = 3f) }; if (wordT > 0) text(word, Vec3(0f, 3.2f, 1f), .9f, GOLD, glow = 1.5f); goal = "Kesildi $got / $need  ·  $lives jon  ·  bombaga tegmang" }
    private companion object { val OUT = listOf(rgb(.80f, .05f, .05f), rgb(.95f, .45f, .04f), rgb(.95f, .78f, .10f), rgb(.05f, .34f, .07f), rgb(.45f, .10f, .55f), rgb(.45f, .28f, .10f)); val IN = listOf(rgb(.95f, .88f, .66f), rgb(1f, .62f, .14f), rgb(1f, .93f, .45f), rgb(.95f, .14f, .16f), rgb(.80f, .55f, .85f), rgb(.40f, .75f, .18f)) }
}

/** G'isht sindirish: taxtacha qo'l ortidan o'zi yuradi. */
class Bricks(def: GameDef) : WallGame(def, 4.6f, 6.0f) {
    private class B(val p: Vec3, var hp: Int, val c: FloatArray); private class Ball(var p: Vec3, var v: Vec3); private class G(var p: Vec3, val t: Int)
    private val bricks = ArrayList<B>(); private val balls = ArrayList<Ball>(); private val gifts = ArrayList<G>(); private var x = 0f; private var wide = 1.9f; private var lives = 3; private var stuck = true; private var slow = 0f; private var hitT = 0f; private var wait = 0f
    override val magnet get() = 0f
    override fun build() { bricks.clear(); gifts.clear(); lives = 3; x = 0f; wide = 2.1f - stage * .12f; slow = 0f
        for (r in 0 until 5 + stage / 2) for (k in 0 until 7) { if (stage == 1 && (r + k) % 4 == 3 || stage == 2 && abs(k - 3) > 4 - r % 5 || stage == 3 && k % 3 == 1 && r % 2 == 1 || stage == 4 && r % 3 == 1 && k in 2..4) continue; bricks += B(Vec3((k - 3) * 1.24f, 4.7f - r * .62f, 0f), if (r < stage / 2) 2 else 1, PAINT[(r + stage) % 8]) }; launch(); left = 150f + stage * 25 }
    private fun launch() { balls.clear(); balls += Ball(Vec3(x, -4.45f, 0f), ZERO); stuck = true; wait = .9f }
    private val speed get() = (7.2f + heat * 3.6f) * (if (slow > 0) .62f else 1f)
    override fun targets() {}
    override fun tick(dt: Float) {
        slow -= dt; hitT -= dt; if (c.on) x += ((c.x * 4.5f).coerceIn(-4.4f + wide / 2, 4.4f - wide / 2) - x) * min(1f, dt * 24)
        if (stuck) { wait -= dt; balls[0].p = Vec3(x, -4.45f, 0f); if (c.press || wait <= 0 && c.on) { stuck = false; balls[0].v = Vec3(.35f, 1f, 0f).normalized() }; return }
        for (b in balls) repeat(3) { b.p += b.v * (speed * dt / 3); if (abs(b.p.x) > 4.35f) { b.p = Vec3(4.35f * Math.signum(b.p.x), b.p.y, 0f); b.v = Vec3(-b.v.x, b.v.y, 0f); play(Sound.TICK) }; if (b.p.y > 5.5f) { b.p = Vec3(b.p.x, 5.5f, 0f); b.v = Vec3(b.v.x, -abs(b.v.y), 0f); play(Sound.TICK) }
            if (b.v.y < 0 && b.p.y < -4.42f && b.p.y > -5.0f && abs(b.p.x - x) < wide / 2 + .22f) { val k = ((b.p.x - x) / (wide / 2)).coerceIn(-1f, 1f); b.v = Vec3(k * .85f, 1f, 0f).normalized(); play(Sound.BALL); hitT = .12f }
            bricks.firstOrNull { abs(it.p.x - b.p.x) < .80f && abs(it.p.y - b.p.y) < .48f }?.let { q -> val dx = (b.p.x - q.p.x) / .80f; val dy = (b.p.y - q.p.y) / .48f; b.v = if (abs(dx) > abs(dy)) Vec3(abs(b.v.x) * Math.signum(dx), b.v.y, 0f) else Vec3(b.v.x, abs(b.v.y) * Math.signum(dy), 0f); if (abs(b.v.y) < .18f) b.v = Vec3(b.v.x, .25f * Math.signum(b.v.y + .001f), 0f).normalized(); q.hp--; add(5); play(Sound.STONE); if (q.hp <= 0) { bricks.remove(q); if (rnd.nextInt(6) == 0) gifts += G(q.p, rnd.nextInt(4)) } } }
        balls.removeAll { it.p.y < -6.2f }; for (g in gifts) g.p += Vec3(0f, -3f * dt, 0f); gifts.removeAll { g -> val h = abs(g.p.x - x) < wide / 2 + .3f && abs(g.p.y + 4.7f) < .4f; if (h) { play(Sound.WIN); add(15); when (g.t) { 0 -> wide = min(3.4f, wide + .6f); 1 -> balls.toList().forEach { b -> balls += Ball(b.p, Vec3(-b.v.x + .2f, b.v.y, 0f).normalized()) }; 2 -> slow = 8f; else -> lives++ } }; h || g.p.y < -6.5f }
        if (bricks.isEmpty()) win(250 + lives * 60 + left.toInt()) else if (balls.isEmpty()) { lives--; play(Sound.WOOD); if (lives <= 0) lose() else launch() }
    }
    override fun paint(i: GameInput) { panel(9.2f, 11.8f, -.1f, rgb(.03f, .035f, .07f)); for (b in bricks) { put(Kit.SOFT, b.p, b.c, Vec3(1.18f, .56f, .55f), rough = .2f, glow = .12f); if (b.hp > 1) put(Kit.SOFT, b.p, STEEL, Vec3(1.22f, .22f, .60f), metal = .9f, rough = .25f) }; put(Kit.LIMB, Vec3(x, -4.75f, 0f), if (hitT > 0) WHITE else CYAN, Vec3(.42f, wide, .5f), axisZ(PI.toFloat() / 2), .3f, .2f, .35f + max(0f, hitT) * 6); for (b in balls) { ball(b.p, .40f, WHITE, .1f, 1.2f); for (k in 1..4) ball(b.p - b.v * (k * .17f), .34f - k * .06f, CYAN, glow = 1.4f - k * .25f) }
        for (g in gifts) { put(Kit.SOFT, g.p, listOf(BLUE, GOLD, PURPLE, RED)[g.t], Vec3(.95f, .46f, .4f), glow = .5f); text(listOf("↔", "●●", "↓", "♥")[g.t].replace("↔", "+"), g.p + Vec3(0f, 0f, .25f), .40f, WHITE) }; goal = "G‘isht ${bricks.size} ta qoldi  ·  $lives jon" }
}

class Whack(def: GameDef) : TapGame(def) {
    private class M(var t: Float, val long: Float, val kind: Int) { var hit = 0f }
    private var n = 3; private val up = HashMap<Int, M>(); private var next = .6f; private var got = 0; private var need = 15; private var miss = 0; private var ham = 0f; private var hamAt = ZERO; private var combo = 0
    override val camera get() = look(Vec3(0f, 8.8f, 8.2f), Vec3(0f, 0f, .1f)); override val needWide get() = .40f; override val needTall get() = .42f; override val shadow get() = 6f to 12f; override val place get() = Place.MOUNTAIN; override val haze get() = Vec3(.60f, .72f, .78f); override val magnet get() = 1.9f
    private fun at(k: Int) = Vec3((k % 3 - 1) * 2.7f, 0f, (k / 3 - (n - 1) / 2f) * 2.3f)
    override fun build() { n = if (stage < 2) 3 else 4; up.clear(); next = .8f; got = 0; need = 14 + stage * 7; miss = 0; left = 45f; combo = 0 }
    override fun targets() { for ((k, m) in up) if (m.hit == 0f && m.t > .05f) spots += Spot(k, at(k) + Vec3(0f, .8f, 0f), .95f) }
    override fun tick(dt: Float) { ham -= dt; next -= dt; if (next <= 0) { next = .85f - heat * .48f; val k = (0 until n * 3).filter { it !in up }.randomOrNull(rnd); if (k != null) up[k] = M(0f, 1.5f - heat * .75f, if (rnd.nextFloat() < .10f + stage * .04f) 1 else if (rnd.nextInt(9) == 0) 2 else 0) }
        for ((k, m) in up.toList()) { if (m.hit > 0) { m.hit += dt; if (m.hit > .35f) up.remove(k) } else { m.t += dt; if (m.t > m.long) { up.remove(k); if (m.kind == 0) { miss++; combo = 0 } } } }; if (got >= need) win(250 + left.toInt() * 8) }
    override fun tap(id: Int) { val m = up[id] ?: return; m.hit = .01f; ham = .22f; hamAt = at(id); if (m.kind == 1) { got = max(0, got - 3); left = max(1f, left - 4); combo = 0; play(Sound.CRASH) } else { combo++; got += if (m.kind == 2) 3 else 1; add(10 + min(combo, 8) * 2); play(Sound.PIN) } }
    override fun paint(i: GameInput) { box(Vec3(0f, -.3f, 0f), Vec3(60f, .5f, 60f), GRASS, rough = 1f); for (k in 0..26) { val h = k * 7919 % 97 / 97f; put(if (k % 2 == 0) Kit.ROUND else Kit.TREE, Vec3((k - 13) * 1.9f, -.1f, -8f - h * 8), rgb(.06f, .24f, .05f), Vec3(1f, 1f, 1f) * (1f + h * .6f)) }
        for (k in 0 until n * 3) { val p = at(k); put(Kit.CYL, p + Vec3(0f, .02f, 0f), rgb(.26f, .15f, .07f), Vec3(2.1f, .20f, 2.1f)); put(Kit.CYL, p + Vec3(0f, .10f, 0f), rgb(.02f, .012f, .008f), Vec3(1.7f, .10f, 1.7f)); val m = up[k] ?: continue; val e = if (m.hit > 0) 1 - m.hit / .35f else min(1f, m.t * 7) * min(1f, (m.long - m.t) * 7); val y = -1.3f + 1.5f * e; val col = when (m.kind) { 1 -> DARK; 2 -> GOLD; else -> rgb(.34f, .20f, .11f) }; val sq = if (m.hit > 0) .7f else 1f
            put(Kit.LIMB, p + Vec3(0f, y + .35f, 0f), col, Vec3(1.25f, 1.7f * sq, 1.2f), glow = if (k == hover) .35f else 0f, rough = if (m.kind == 2) .25f else .9f, metal = if (m.kind == 2) .8f else 0f); if (m.kind == 1) { limb(p + Vec3(0f, y + 1.1f, 0f), p + Vec3(.2f, y + 1.6f, 0f), .05f, WOOD); ball(p + Vec3(.2f, y + 1.65f, 0f), .24f, ORANGE, glow = 4f); text("×", p + Vec3(0f, y + .6f, .66f), .9f, RED, glow = 1f) } else { for (s in floatArrayOf(-.22f, .22f)) { ball(p + Vec3(s, y + .75f, .50f), .22f, WHITE); ball(p + Vec3(s, y + .75f, .60f), .12f, DARK, .1f) }; ball(p + Vec3(0f, y + .50f, .62f), .24f, PINK); box(p + Vec3(0f, y + .24f, .60f), Vec3(.2f, .18f, .06f), WHITE) }; if (m.hit > 0) text(if (m.kind == 1) "-3" else if (m.kind == 2) "+3" else "+1", p + Vec3(0f, 1.6f + m.hit * 3, .4f), .8f, if (m.kind == 1) RED else GOLD, camera.rot, 1.5f) }
        val aim = if (ham > 0) hamAt else cursor ?: ZERO; if (c.on) { val a = if (ham > 0) -1.2f * sin((.22f - ham) / .22f * PI.toFloat()) else 0f; val q = axisX(-.2f - a * -1f); val b = aim + Vec3(.2f, 2.6f + a * .9f, 1.2f); limb(b + q.rotate(Vec3(0f, -.1f, 1.6f)), b, .10f, WOOD); put(Kit.CYL, b, rgb(.55f, .08f, .06f), Vec3(1f, 1.3f, 1f), q * axisX(PI.toFloat() * 0f), rough = .5f) }; goal = "Urildi $got / $need  ·  qora bombani urmang" }
}

/** Labirint: qo'l ko'rsatgan tomonga yuradi. */
class Maze(def: GameDef) : TapGame(def) {
    private val w = 13; private val h = 15; private var wall = BooleanArray(w * h); private var dots = BooleanArray(w * h); private var power = HashSet<Int>()
    private class A(var x: Int, var y: Int) { var dx = 0; var dy = 0; var k = 0f; var out = 0f; val fx get() = x + dx * k; val fy get() = y + dy * k }
    private var me = A(0, 0); private val spirits = ArrayList<A>(); private var wx = 0; private var wy = 0; private var lives = 3; private var scared = 0f; private var total = 0; private var safe = 0f; private val sw = Swipe(); private var face = 0f
    override val camera get() = look(Vec3(0f, 17f, 7.5f), Vec3(0f, 0f, .2f)); override val needWide get() = .40f; override val needTall get() = .45f; override val shadow get() = 8f to 18f; override val place get() = Place.CITY; override val magnet get() = 0f
    private fun at(x: Float, y: Float) = Vec3(x - (w - 1) / 2f, 0f, y - (h - 1) / 2f); private fun free(x: Int, y: Int) = x in 0 until w && y in 0 until h && !wall[y * w + x]
    override fun build() {
        wall = BooleanArray(w * h) { true }; val st = ArrayDeque<Pair<Int, Int>>(); st += 1 to 1; wall[w + 1] = false
        while (st.isNotEmpty()) { val (x, y) = st.last(); val n = listOf(2 to 0, -2 to 0, 0 to 2, 0 to -2).filter { (a, b) -> x + a in 1 until w - 1 && y + b in 1 until h - 1 && wall[(y + b) * w + x + a] }; if (n.isEmpty()) st.removeLast() else { val (a, b) = n.random(rnd); wall[(y + b / 2) * w + x + a / 2] = false; wall[(y + b) * w + x + a] = false; st += x + a to y + b } }
        // Boshi berk ko'chalar ochiladi: quvlashdan qochish mumkin bo'lsin.
        for (y in 1 until h - 1) for (x in 1 until w - 1) if (!wall[y * w + x]) { val o = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1); if (o.count { free(x + it.first, y + it.second) } <= 1) o.filter { (a, b) -> !free(x + a, y + b) && x + a in 1 until w - 1 && y + b in 1 until h - 1 }.randomOrNull(rnd)?.let { (a, b) -> wall[(y + b) * w + x + a] = false } }
        dots = BooleanArray(w * h) { !wall[it] }; power = hashSetOf(w + 1, 2 * w - 2, (h - 2) * w + 1, (h - 1) * w - 2); me = A(w / 2 or 1, h - 2); while (!free(me.x, me.y)) me.x++; dots[me.y * w + me.x] = false; spirits.clear(); repeat(1 + (stage + 1) / 2 + stage / 4) { k -> spirits += home(k) }; total = dots.count { it }; lives = 3; scared = 0f; safe = 1.5f; wx = 0; wy = 0; left = 120f + stage * 15
    }
    private fun home(k: Int) = A(w / 2 or 1, 1 + (k % 2) * 2).also { var g = 0; while (!free(it.x, it.y) && g++ < 12) it.x = (it.x + 1) % w; it.out = k * 2.5f }
    override fun targets() {}
    override fun tick(dt: Float) {
        scared -= dt; safe -= dt; val s = sw.read(c, dt); if (s >= 0) { wx = intArrayOf(1, 0, -1, 0)[s]; wy = intArrayOf(0, -1, 0, 1)[s] } else if (c.on && hypot(c.x, c.y) > .24f) { if (abs(c.x) > abs(c.y) * 1.15f) { wx = if (c.x > 0) 1 else -1; wy = 0 } else if (abs(c.y) > abs(c.x) * 1.15f) { wx = 0; wy = if (c.y > 0) -1 else 1 } }
        if (me.dx == -wx && me.dy == -wy && me.k > 0 && (wx != 0 || wy != 0)) { me.x += me.dx; me.y += me.dy; me.k = 1 - me.k; me.dx = wx; me.dy = wy }
        walk(me, (4.6f + heat * .8f) * dt) { if (free(me.x + wx, me.y + wy)) { me.dx = wx; me.dy = wy } else if (!free(me.x + me.dx, me.y + me.dy)) { me.dx = 0; me.dy = 0 }; val k = me.y * w + me.x; if (dots[k]) { dots[k] = false; add(3); play(Sound.TICK); if (power.remove(k)) { scared = 7f - heat * 3; play(Sound.HORN) }; if (dots.none { it }) win(250 + lives * 70) } }
        if (me.dx != 0 || me.dy != 0) face = kotlin.math.atan2(me.dx.toFloat(), -me.dy.toFloat())
        for (g in spirits) { if (g.out > 0) { g.out -= dt; continue }; walk(g, (if (scared > 0) 2.2f else 2.9f + heat * 1.5f) * dt) { val o = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).filter { (a, b) -> free(g.x + a, g.y + b) && !(a == -g.dx && b == -g.dy) }.ifEmpty { listOf(-g.dx to -g.dy) }; val d = if (rnd.nextFloat() < .28f - heat * .2f) o.random(rnd) else o.minByOrNull { (a, b) -> (abs(g.x + a - me.x) + abs(g.y + b - me.y)) * (if (scared > 0) -1 else 1) }!!; g.dx = d.first; g.dy = d.second }
            if (safe <= 0 && hypot(g.fx - me.fx, g.fy - me.fy) < .62f) { if (scared > 0) { add(60); play(Sound.PIN); val n = home(0); g.x = n.x; g.y = n.y; g.dx = 0; g.dy = 0; g.k = 0f; g.out = 3f } else { lives--; play(Sound.CRASH); safe = 2.2f; if (lives <= 0) { lose(); return } } } }
    }
    private inline fun walk(a: A, d: Float, turn: () -> Unit) { if (a.k == 0f) turn(); if (a.dx == 0 && a.dy == 0) { a.k = 0f; return }; a.k += d; if (a.k >= 1f) { a.x += a.dx; a.y += a.dy; a.k = 0f } }
    override fun paint(i: GameInput) { val col = listOf(BLUE, PURPLE, CYAN, ORANGE, RED)[stage]; box(Vec3(0f, -.2f, 0f), Vec3(w + .6f, .3f, h + .6f), rgb(.02f, .022f, .04f), rough = .3f)
        for (y in 0 until h) for (x in 0 until w) { val k = y * w + x; if (wall[k]) { put(Kit.SOFT, at(x.toFloat(), y.toFloat()) + Vec3(0f, .22f, 0f), floatArrayOf(col[0] * .45f, col[1] * .45f, col[2] * .45f, 1f), Vec3(1f, .6f, 1f), rough = .3f, glow = .25f) } else if (dots[k]) ball(at(x.toFloat(), y.toFloat()) + Vec3(0f, .25f, 0f), if (k in power) .46f + .08f * sin(time * 6) else .17f, GOLD, glow = if (k in power) 2f else 1f) }
        val p = at(me.fx, me.fy) + Vec3(0f, .42f, 0f); val bite = .35f * abs(sin(time * 11)) * (if (me.dx != 0 || me.dy != 0) 1 else 0); if (safe <= 0 || time % .2f < .12f) { for (s in intArrayOf(-1, 1)) put(Kit.SMOOTH, p + Vec3(0f, s * .04f, 0f), YELLOW, Vec3(.86f, .80f, .86f), axisY(-face) * axisX(s * bite), rough = .25f, glow = .15f); for (s in floatArrayOf(-.2f, .2f)) ball(p + axisY(-face).rotate(Vec3(s, .34f, -.20f)), .15f, DARK, .1f) }
        spirits.forEachIndexed { n, g -> val q = at(g.fx, g.fy) + Vec3(0f, .45f, 0f); val cc = if (scared > 0) (if (scared < 2 && time % .3f < .15f) WHITE else BLUE) else listOf(RED, PINK, CYAN, ORANGE)[n % 4]; put(Kit.LIMB, q, cc, Vec3(.80f, .95f, .80f), glow = .5f); for (s in floatArrayOf(-.17f, .17f)) { ball(q + Vec3(s, .28f, .24f), .22f, WHITE); ball(q + Vec3(s + g.dx * .04f, .30f, .33f), .11f, DARK) } }; goal = "Nuqta ${dots.count { it }} / $total  ·  $lives jon" + if (scared > 0) "  ·  endi siz quvasiz!" else "" }
}

/** Bloklar: ustun — qo'l ortidan, chimchilash — burish, pastga siltash — tushirish. */
class Stack(def: GameDef) : WallGame(def, 4.5f, 6.9f) {
    private val w = 10; private val h = 18; private val u = .70f; private var g = IntArray(w * h); private var t = 0; private var nextT = 0; private var r = 0; private var x = 4; private var y = 16f; private var lines = 0; private var need = 5; private var drop = 0f; private var flash = 0f; private var flashRows = emptyList<Int>(); private val sw = Swipe(); private var armed = false; private var tx = 4f
    override val magnet get() = 0f
    private fun cells(t: Int, r: Int): List<Pair<Int, Int>> { var l = SHAPES[t]; repeat(r % 4) { l = l.map { (a, b) -> b to -a } }; return l }
    private fun ok(t: Int, r: Int, x: Int, y: Int) = cells(t, r).all { (a, b) -> x + a in 0 until w && y + b >= 0 && (y + b >= h || g[(y + b) * w + x + a] == 0) }
    private fun at(x: Float, y: Float) = Vec3((x - (w - 1) / 2f) * u, (y - (h - 1) / 2f) * u - .25f, 0f)
    override fun build() { g = IntArray(w * h); lines = 0; need = intArrayOf(4, 8, 12, 16, 20)[stage]; if (stage >= 3) for (yy in 0..stage - 2) { val hole = rnd.nextInt(w); for (xx in 0 until w) if (xx != hole && rnd.nextInt(5) > 0) g[yy * w + xx] = 8 }; nextT = rnd.nextInt(7); spawn(); left = -1f; flash = 0f }
    private fun spawn() { t = nextT; nextT = rnd.nextInt(7); r = 0; y = (h - 1).toFloat(); if (!ok(t, r, x.coerceIn(1, w - 2), y.toInt())) x = 4; armed = false; if (!ok(t, r, x, y.toInt())) lose() }
    private val speed get() = 1.35f + heat * 3.2f + lines * .05f
    override fun targets() {}
    private fun rotate() { val n = (r + 1) % 4; for (d in intArrayOf(0, -1, 1, -2, 2)) if (ok(t, n, x + d, y.toInt())) { r = n; x += d; play(Sound.CLICK); return } }
    private fun floor(): Int { var q = kotlin.math.floor(y).toInt(); while (ok(t, r, x, q - 1)) q--; return q }
    private fun land(q: Int) {
        for ((a, b) in cells(t, r)) if (q + b < h) g[(q + b) * w + x + a] = t + 1; play(Sound.STONE); val full = (0 until h).filter { yy -> (0 until w).all { g[yy * w + it] != 0 } }
        if (full.isNotEmpty()) { flash = .28f; flashRows = full; lines += full.size; add(intArrayOf(0, 25, 60, 110, 180)[full.size]); play(if (full.size == 4) Sound.WIN else Sound.PIN); val keep = (0 until h).filter { it !in full }; val n = IntArray(w * h); keep.forEachIndexed { i, yy -> System.arraycopy(g, yy * w, n, i * w, w) }; g = n; if (lines >= need) { win(250 + stage * 60); return } } else add(2)
        spawn()
    }
    override fun tick(dt: Float) {
        flash -= dt; if (c.on) { tx += ((c.x * 1.12f * (w / 2f) + (w - 1) / 2f) - tx) * min(1f, dt * 18); val want = Math.round(tx); var guard = 0; while (x != want && guard++ < w) { val d = if (want > x) 1 else -1; if (ok(t, r, x + d, kotlin.math.floor(y).toInt()) ) x += d else break } }
        if (c.press) rotate(); if (!armed && c.y > -.25f) armed = true; val s = sw.read(c, dt); if (s == 3 && armed && !c.act) { y = floor().toFloat(); land(y.toInt()); return }
        val fast = if (c.on && armed && c.y < -.70f) 7f else 1f; y -= speed * fast * dt; val q = kotlin.math.floor(y).toInt(); if (!ok(t, r, x, q)) { y = (q + 1).toFloat(); drop += dt; if (drop > .28f) { drop = 0f; land(q + 1) } } else drop = 0f
    }
    override fun paint(i: GameInput) { panel(w * u, h * u, -.25f, rgb(.02f, .025f, .05f)); for (k in 1 until w) box(at(k - .5f, (h - 1) / 2f) + Vec3(0f, 0f, -.24f), Vec3(.02f, h * u, .02f), rgb(.08f, .10f, .18f)); for (k in g.indices) if (g[k] != 0) cube(at((k % w).toFloat(), (k / w).toFloat()), g[k] - 1, 0f); if (state == State.PLAY) { val f = floor(); for ((a, b) in cells(t, r)) { if (f + b < h) put(Kit.SOFT, at((x + a).toFloat(), (f + b).toFloat()) + Vec3(0f, 0f, -.15f), COL[t], Vec3(u * .9f, u * .9f, .06f), glow = .35f); if (y + b < h) cube(at((x + a).toFloat(), max(f.toFloat(), y) + b), t, .35f) } }
        if (flash > 0) for (yy in flashRows) box(at((w - 1) / 2f, yy.toFloat()) + Vec3(0f, 0f, .4f), Vec3(w * u, u * flash * 3.4f, .1f), WHITE, glow = 4f); for ((a, b) in cells(nextT, 0)) put(Kit.SOFT, Vec3(2.8f + a * .34f, 6.45f + b * .34f, .2f), COL[nextT], Vec3(.32f, .32f, .2f), glow = .2f); text("Keyingi", Vec3(1.2f, 6.4f, .2f), .40f, INKW); goal = "Qator $lines / $need" }
    private fun cube(p: Vec3, k: Int, g0: Float) = put(Kit.SOFT, p, if (k == 7) STONE else COL[k], Vec3(u * .96f, u * .96f, u * .8f), rough = .22f, glow = .06f + g0)
    private companion object { val SHAPES = listOf(listOf(-1 to 0, 0 to 0, 1 to 0, 2 to 0), listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), listOf(-1 to 0, 0 to 0, 1 to 0, 0 to 1), listOf(-1 to 0, 0 to 0, 0 to 1, 1 to 1), listOf(-1 to 1, 0 to 1, 0 to 0, 1 to 0), listOf(-1 to 0, 0 to 0, 1 to 0, -1 to 1), listOf(-1 to 0, 0 to 0, 1 to 0, 1 to 1)); val COL = listOf(CYAN, YELLOW, PURPLE, GREEN, RED, BLUE, ORANGE) }
}

/** Yo'ldan o'tish: siltash yoki chimchilash — sakrash. */
class Crossing(def: GameDef) : TapGame(def) {
    private class Lane(val z: Int, val type: Int, val v: Float, val len: Float, val gap: Float, val off: Float); private val lanes = ArrayList<Lane>(); private var x = 0f; private var z = 0; private var fx = 0f; private var fz = 0f; private var hop = 1f; private var lives = 3; private var homes = 0; private var need = 3; private val sw = Swipe(); private var face = 0f; private var best = 0; private val rows get() = 8 + stage; private var dead = 0f
    override val camera get() = look(Vec3(fx * .35f, 9.5f, -fz + 6.2f), Vec3(fx * .5f, 0f, -fz - 1.6f)); override val needWide get() = .40f; override val needTall get() = .42f; override val shadow get() = 9f to 13f; override val place get() = Place.MOUNTAIN; override val haze get() = Vec3(.62f, .74f, .80f); override val magnet get() = 0f
    override fun build() { lanes.clear(); homes = 0; need = 2 + stage / 2; lives = 4; left = 70f + stage * 18; var river = 0; for (k in 0..rows + 1) { val t = if (k == 0 || k == rows + 1 || k == rows / 2 + 1) 0 else if (k > rows / 2 + 1 && stage > 0) 2 else 1; lanes += Lane(k, t, (if (k % 2 == 0) 1 else -1) * (1.5f + heat * 2f + rnd.nextFloat() * 1.1f) * (if (t == 2) .62f else 1f), if (t == 2) 2.6f + rnd.nextFloat() * 1.4f else 1.7f + rnd.nextInt(2) * 1.1f, if (t == 2) 5.6f else 7.2f - heat * 2.2f, rnd.nextFloat() * 8); river++ }; restart() }
    private fun restart() { x = 0f; z = 0; fx = 0f; fz = 0f; hop = 1f; best = 0; dead = 0f }
    private fun cars(l: Lane): List<Float> { val n = (22 / l.gap).toInt() + 1; val w = n * l.gap; return List(n) { k -> ((l.off + l.v * time + k * l.gap) % w + w) % w - w / 2 } }
    override fun targets() {}
    private fun go(d: Int) { hop = 0f; play(Sound.CLICK); when (d) { 1 -> { z++; face = 0f }; 3 -> { if (z > 0) z--; face = PI.toFloat() }; 0 -> { x += 1.2f; face = PI.toFloat() / 2 }; else -> { x -= 1.2f; face = -PI.toFloat() / 2 } }; x = x.coerceIn(-5f, 5f); if (z > best) { best = z; add(5) }; if (z > rows) { homes++; add(80); play(Sound.WIN); if (homes >= need) win(200 + lives * 50 + left.toInt()) else restart() } }
    override fun tick(dt: Float) {
        if (dead > 0) { dead -= dt; if (dead <= 0) { if (lives <= 0) lose() else restart() }; return }; hop = min(1f, hop + dt * 7); val d = sw.read(c, dt); if (hop >= .8f) if (d >= 0) go(d) else if (c.press) go(if (abs(c.x) > .45f && abs(c.x) > abs(c.y)) (if (c.x > 0) 0 else 2) else if (c.y < -.5f) 3 else 1); if (state != State.PLAY) return
        fx += (x - fx) * min(1f, dt * 16); fz += (z - fz) * min(1f, dt * 16); val l = lanes[min(z, lanes.size - 1)]; if (hop < .6f) return
        if (l.type == 1 && cars(l).any { abs(it - fx) < l.len / 2 + .32f }) die(Sound.CRASH) else if (l.type == 2) { if (cars(l).any { abs(it - fx) < l.len / 2 + .22f }) { x += l.v * dt; fx += l.v * dt; if (abs(x) > 5.8f) die(Sound.WHOOSH) } else die(Sound.WHOOSH) }
    }
    private fun die(s: Sound) { lives--; dead = .8f; play(s) }
    override fun paint(i: GameInput) { for (l in lanes) { val zz = -l.z.toFloat(); box(Vec3(0f, if (l.type == 2) -.32f else -.1f, zz), Vec3(26f, .2f, 1f), when (l.type) { 0 -> GRASS; 1 -> rgb(.09f, .09f, .10f); else -> rgb(.03f, .24f, .42f) }, rough = if (l.type == 2) .1f else .9f); if (l.type == 1) for (k in -6..6) box(Vec3(k * 2f, .005f, zz - .5f), Vec3(.8f, .01f, .06f), WHITE)
            if (l.type != 0) for ((n, p) in cars(l).withIndex()) if (abs(p) < 12) if (l.type == 2) limb(Vec3(p - l.len / 2, -.12f, zz), Vec3(p + l.len / 2, -.12f, zz), .30f, WOOD) else if (l.len > 2) { draw(Kit.TRUCK, Pose(Vec3(p, -.22f, zz), axisY(if (l.v > 0) -PI.toFloat() / 2 else PI.toFloat() / 2)), PAINT[(n + l.z) % 8], .2f, .35f, 0f, Vec3(.5f, .5f, .62f)); draw(Kit.BIGWHEELS, Pose(Vec3(p, 0f, zz), axisY(PI.toFloat() / 2)), TYRE, 0f, .9f, 0f, Vec3(.34f, .28f, .5f)) } else car(Pose(Vec3(p, 0f, zz), axisY(if (l.v > 0) -PI.toFloat() / 2 else PI.toFloat() / 2)), PAINT[(n * 3 + l.z) % 8], 0, .42f) }
        for (k in 0..24) { val e = if (k % 2 == 0) -1 else 1; put(Kit.ROUND, Vec3(e * (6.6f + k * 7 % 5), -.1f, if (k % 3 == 0) 1.5f else if (k % 3 == 1) -(rows / 2 + 1f) else -(rows + 2f + k * .2f)), rgb(.06f, .24f, .05f), Vec3(.6f, .6f, .6f)) }; box(Vec3(0f, -.1f, 4f), Vec3(26f, .2f, 7f), GRASS); box(Vec3(0f, -.1f, -(rows + 7f)), Vec3(26f, .2f, 11f), GRASS)
        for (k in 0 until need) { text("🏠", Vec3((k - (need - 1) / 2f) * 1.6f, .9f, -(rows + 2f)), 1.1f, if (k < homes) WHITE else rgb(.35f, .35f, .4f), facing(Vec3(0f, 1f, -(rows + 2f)))) }
        val p = Vec3(fx, .02f + .55f * sin(min(1f, hop) * PI.toFloat()), -fz); val q = axisY(-face); val s = if (dead > 0) Vec3(1.3f, .25f, 1.3f) else Vec3(1f, 1f, 1f); put(Kit.BALL, p + Vec3(0f, .24f * s.y, 0f), rgb(.12f, .60f, .12f), Vec3(.62f * s.x, .46f * s.y, .72f * s.z), q, rough = .3f); for (e in floatArrayOf(-.17f, .17f)) { ball(p + q.rotate(Vec3(e, .44f * s.y, -.22f)), .20f, rgb(.16f, .70f, .16f)); ball(p + q.rotate(Vec3(e, .47f * s.y, -.30f)), .12f, WHITE); ball(p + q.rotate(Vec3(e, .48f * s.y, -.345f)), .07f, DARK); put(Kit.BALL, p + q.rotate(Vec3(e * 1.9f, .12f, .20f)), rgb(.08f, .46f, .08f), Vec3(.22f, .20f, .46f), q) }
        goal = "Uyga yetdi $homes / $need  ·  $lives jon  ·  siltang yoki chimchilang" }
}

class Bubbles(def: GameDef) : WallGame(def, 4.6f, 6.3f) {
    private val w = 9; private val u = 1.0f; private val g = HashMap<Pair<Int, Int>, Int>(); private var now = 0; private var next = 1; private var kinds = 4; private var ang = 0f; private var fly: Vec3? = null; private var vel = ZERO; private var shots = 0; private var low = 0f; private class Pop(var p: Vec3, var v: Vec3, val c: Int, var t: Float); private val pops = ArrayList<Pop>(); private val base = Vec3(0f, -5.2f, 0f)
    override val magnet get() = 0f
    private fun at(k: Pair<Int, Int>) = Vec3((k.first - (w - 1) / 2f) * u + (if (k.second % 2 == 0) -.25f else .25f) * u, 5.3f - k.second * u * .87f - low, 0f)
    override fun build() { g.clear(); pops.clear(); kinds = 3 + (stage + 1) / 2; low = 0f; for (r in 0 until 5 + stage / 2) for (x in 0 until w) g[x to r] = if (x > 0 && rnd.nextInt(3) > 0) g[x - 1 to r]!! else rnd.nextInt(kinds); fly = null; shots = 0; now = rnd.nextInt(kinds); next = rnd.nextInt(kinds); left = 130f + stage * 20 }
    private fun near(k: Pair<Int, Int>): List<Pair<Int, Int>> { val (x, y) = k; val o = if (y % 2 == 0) -1 else 1; return listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1, x + o to y - 1, x + o to y + 1) }
    override fun targets() {}
    private fun group(s: Pair<Int, Int>, same: Boolean): Set<Pair<Int, Int>> { val out = hashSetOf(s); val q = ArrayDeque(listOf(s)); val c0 = g[s]; while (q.isNotEmpty()) for (n in near(q.removeFirst())) if (n !in out && n in g && (!same || g[n] == c0)) { out += n; q += n }; return out }
    override fun tick(dt: Float) {
        pops.forEach { it.t -= dt; it.v += Vec3(0f, -14 * dt, 0f); it.p += it.v * dt }; pops.removeAll { it.t <= 0 }
        if (c.on) { val p = Vec3(c.x * 4.6f, max(-3.6f, c.y * 6f), 0f) - base; ang += (kotlin.math.atan2(p.x, p.y).coerceIn(-1.25f, 1.25f) - ang) * min(1f, dt * 20) }
        val f = fly; if (f == null) { if (c.press) { fly = base; vel = Vec3(sin(ang), cos(ang), 0f) * 17f; play(Sound.WHOOSH) }; return }
        var p: Vec3 = f; repeat(4) { if (fly == null) return; p += vel * (dt / 4); if (abs(p.x) > 4.2f) { vel = Vec3(-vel.x, vel.y, 0f); p = Vec3(4.2f * Math.signum(p.x), p.y, 0f) }; if (p.y > 5.3f - low || g.keys.any { (at(it) - p).length() < u * .86f }) { stick(p); return }; fly = p }
    }
    private fun stick(p: Vec3) {
        val r0 = ((5.3f - low - p.y) / (u * .87f)).toInt(); var best = 0 to 0; var d = 99f; for (r in max(0, r0 - 1)..r0 + 2) for (x in 0 until w) if (x to r !in g) { val q = (at(x to r) - p).length(); if (q < d && (r == 0 || near(x to r).any { it in g })) { d = q; best = x to r } }
        g[best] = now; fly = null; now = next; next = (g.values.toSet().toList().ifEmpty { listOf(0) }).random(rnd); val s = group(best, true); play(Sound.CLICK)
        if (s.size >= 3) { for (k in s) pop(k); add(s.size * 5); play(Sound.BALL); val hold = HashSet<Pair<Int, Int>>(); for (k in g.keys.filter { it.second == 0 }) if (k !in hold) hold += group(k, false); val loose = g.keys.filter { it !in hold }; for (k in loose) pop(k); add(loose.size * 10) } else { shots++; if (shots % (7 - stage.coerceAtMost(3)) == 0) { low += u * .87f; play(Sound.WOOD) } }
        if (g.isEmpty()) win(300 + left.toInt()) else if (g.keys.any { at(it).y < -4.2f }) lose()
    }
    private fun pop(k: Pair<Int, Int>) { val t = g.remove(k) ?: return; pops += Pop(at(k), Vec3((rnd.nextFloat() - .5f) * 5, rnd.nextFloat() * 4, 2f), t, .9f) }
    override fun paint(i: GameInput) { panel(9.4f, 12.4f, 0f, rgb(.025f, .035f, .075f)); if (low > 0) box(Vec3(0f, 6.1f - low / 2, 0f), Vec3(9.2f, low, .6f), STEEL, metal = .7f, rough = .35f); for ((k, t) in g) bub(at(k), t, u * .96f); for (p in pops) bub(p.p, p.c, u * min(1f, p.t * 1.6f)); fly?.let { bub(it, now, u * .96f) } ?: run { var p = base; var v = Vec3(sin(ang), cos(ang), 0f); for (k in 1..16) { p += v * .62f; if (abs(p.x) > 4.2f) { v = Vec3(-v.x, v.y, 0f); p = Vec3(4.2f * Math.signum(p.x), p.y, 0f) }; if (p.y > 5.2f - low || g.keys.any { (at(it) - p).length() < .7f }) break; ball(p, .17f, WHITE, glow = 1.6f) }; bub(base, now, u) }
        put(Kit.CYL, base + Vec3(0f, 0f, -.1f), rgb(.16f, .18f, .24f), Vec3(1.9f, .5f, 1.9f), axisX(PI.toFloat() / 2), .6f, .3f); limb(base + Vec3(sin(ang), cos(ang), 0f) * .8f, base + Vec3(sin(ang), cos(ang), 0f) * 1.4f, .10f, GOLD, glow = .6f); bub(Vec3(2.6f, -5.4f, 0f), next, .7f); text("Keyingi", Vec3(3.2f, -5.9f, .1f).let { Vec3(2.6f, -5.95f, .1f) }, .34f, INKW); box(Vec3(0f, -4.3f, -.1f), Vec3(9f, .05f, .05f), RED, glow = 1.5f); goal = "Sharlar ${g.size} ta qoldi  ·  bir xil 3 tani birlashtiring" }
    private fun bub(p: Vec3, t: Int, d: Float) { put(Kit.SMOOTH, p, COL[t], Vec3(d, d, d), rough = .06f, glow = .10f) }
    private companion object { val COL = listOf(rgb(.92f, .10f, .12f), rgb(.08f, .40f, .95f), rgb(.12f, .70f, .20f), rgb(.95f, .70f, .06f), rgb(.62f, .16f, .85f), rgb(.95f, .42f, .70f)) }
}

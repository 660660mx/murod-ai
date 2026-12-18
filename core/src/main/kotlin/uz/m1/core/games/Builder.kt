package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Qo'l bilan qurish maydoni: g'isht, lego, shakllar, oqib to'kiladigan qum va yopishqoq slaym.
 * Ko'rsatkich (qo'l nuri yoki barmoq) qayerga tushsa, yarim shaffof "soya" shu yerda turadi; chimchilash — qo'yish.
 * Qum va slaym chimchilab turilganda oqib tushadi. Ikkinchi qo'l bilan chimchilash — o'chirish.
 * "Sharcha" bilan qurilgan narsa o'yin maydoniga aylanadi: sharcha pastga dumalaydi, uni savatga yetkazing.
 */
class Builder : Game("Qurish maydoni", "Chimchilang — qo‘yiladi. Qum va slaymni chimchilab turib to‘king. Ikkinchi qo‘l bilan chimchilash — o‘chirish.") {
    enum class Stuff(val title: String) { BRICK("G‘isht"), LEGO("Lego"), CUBE("Kub"), BALL("Shar"), CYL("Silindr"), CONE("Konus"), SAND("Qum"), SLIME("Slaym") }
    private class Piece(val id: Int, val stuff: Stuff, val color: FloatArray, val cells: IntArray, val at: Vec3, val size: Vec3, val turn: Boolean)

    override val meshes = Kit.meshes
    override val camera = look(Vec3(0f, .40f, .36f), Vec3(0f, .02f, -.05f))
    override val needWide = .30f
    override val needTall = .26f
    override val ground = 0f
    override val showRing = true

    private val cell = IntArray(N * N * H); private val tint = IntArray(N * N * H)
    private val pieces = HashMap<Int, Piece>(); private var nextId = 1
    private val undo = ArrayDeque<List<Int>>() // har amal: qo'yilgan bo'laklar yoki to'kilgan donalar (manfiy — katak raqami)
    var stuff = Stuff.BRICK; private set
    private var color = 0; private var turn = false; private var eraser = false
    private var target: IntArray? = null; private var hit: Int = -1
    private var pourT = 0f; private var pourBatch: ArrayList<Int>? = null; private var settleT = 0f; private val rnd = kotlin.random.Random(7)
    private var tick = 0
    /** Sharcha va savat. */
    private var ball: Vec3? = null; private var ballV = ZERO; private var goal = Vec3(.14f, 0f, -.12f); private var goals = 0; private var tries = 0
    val grains get() = cell.count { it < 0 }
    /** Qurilganni saqlash: bo'laklar "tur,rang,x,y,z,burilgan", donalar "q/s,x,y,z". Keyingi ochilishda joyida turadi. */
    fun save(): String {
        val out = ArrayList<String>()
        for (p in pieces.values.sortedBy { it.id }) { val i = p.cells[0]; out += "${p.stuff.ordinal},${COLORS.indexOfFirst { it.contentEquals(p.color) }.coerceAtLeast(0)},${i % N},${i / (N * N)},${i / N % N},${if (p.turn) 1 else 0}" }
        for (i in cell.indices) if (cell[i] < 0) out += "${if (cell[i] == -1) "q" else "s"},${i % N},${i / (N * N)},${i / N % N}"
        return out.joinToString(";")
    }
    fun load(text: String) {
        reset(); val t0 = turn
        for (e in text.split(';')) { val f = e.split(','); runCatching {
            if (f[0] == "q" || f[0] == "s") place(if (f[0] == "q") Stuff.SAND else Stuff.SLIME, f[1].toInt(), f[2].toInt(), f[3].toInt(), log = false)
            else { turn = f[5] == "1"; place(Stuff.entries[f[0].toInt()], f[2].toInt(), f[3].toInt(), f[4].toInt(), f[1].toInt(), false) }
        } }
        turn = t0; sounds.clear()
    }
    /** Shu ustundagi eng baland band katak; bo'sh bo'lsa -1. */
    fun top(x: Int, z: Int): Int { for (y in H - 1 downTo 0) if (cell[idx(x, y, z)] != 0) return y; return -1 }
    fun undoLast() = back()
    fun dropBall() = drop()
    val ballOn get() = ball != null
    val count get() = pieces.size

    override fun reset() { cell.fill(0); tint.fill(0); pieces.clear(); undo.clear(); ball = null; goals = 0; tries = 0; status = "Material: ${stuff.title}" }
    init { reset() }

    override fun options() = listOf(
        "Material: ${stuff.title}" to { stuff = Stuff.entries[(stuff.ordinal + 1) % Stuff.entries.size]; eraser = false; status = "Material: ${stuff.title}" },
        "Rang" to { color = (color + 1) % COLORS.size },
        "Burish" to { turn = !turn },
        (if (eraser) "O‘chirgich: yoniq" else "O‘chirgich") to { eraser = !eraser },
        "Orqaga qaytarish" to { back() },
        "Sharcha tashlash" to { drop() },
        "Namuna: uy" to { house() },
        "Hammasini tozalash" to { reset() },
    )
    fun choose(s: Stuff) { stuff = s; eraser = false }

    private fun idx(x: Int, y: Int, z: Int) = (y * N + z) * N + x
    private fun inside(x: Int, y: Int, z: Int) = x in 0 until N && z in 0 until N && y in 0 until H
    private fun center(x: Int, y: Int, z: Int) = Vec3((x - N / 2 + .5f) * C, (y + .5f) * C, (z - N / 2 + .5f) * C)
    private fun of(p: Vec3): IntArray = intArrayOf(floor(p.x / C + N / 2).toInt(), floor(p.y / C).toInt(), floor(p.z / C + N / 2).toInt())

    /** Nur bo'ylab birinchi band katakni topadi; qo'yish joyi — undan oldingi bo'sh katak yoki yer. */
    private fun aim(r: Ray) {
        target = null; hit = -1
        var prev: IntArray? = null; var t = 0f
        while (t < 1.6f) {
            val q = of(r.at(t))
            if (q[1] < 0) { val g = onPlane(r, 0f); if (g != null) { val k = of(g + Vec3(0f, C * .5f, 0f)); if (inside(k[0], 0, k[2])) target = intArrayOf(k[0], 0, k[2]) }; return }
            if (inside(q[0], q[1], q[2])) { val i = idx(q[0], q[1], q[2]); if (cell[i] != 0) { hit = i; target = prev; return }; prev = q }
            t += C * .3f
        }
    }
    /** Bo'lak egallaydigan kataklar: g'isht 2×1, lego 2×2 (bir qavat), qolganlari bitta katak. */
    private fun foot(s: Stuff, x: Int, y: Int, z: Int): List<IntArray> = when (s) {
        Stuff.BRICK -> if (turn) listOf(intArrayOf(x, y, z), intArrayOf(x, y, z + 1)) else listOf(intArrayOf(x, y, z), intArrayOf(x + 1, y, z))
        Stuff.LEGO -> listOf(intArrayOf(x, y, z), intArrayOf(x + 1, y, z), intArrayOf(x, y, z + 1), intArrayOf(x + 1, y, z + 1))
        else -> listOf(intArrayOf(x, y, z))
    }
    private fun fits(l: List<IntArray>) = l.all { inside(it[0], it[1], it[2]) && cell[idx(it[0], it[1], it[2])] == 0 }

    /** Bo'lakni qo'yadi; muvaffaqiyatli bo'lsa id. */
    fun place(s: Stuff, x: Int, y: Int, z: Int, col: Int = color, log: Boolean = true): Int? {
        if (s == Stuff.SAND || s == Stuff.SLIME) { if (!inside(x, y, z) || cell[idx(x, y, z)] != 0) return null; val i = idx(x, y, z); cell[i] = if (s == Stuff.SAND) -1 else -2; tint[i] = rnd.nextInt(1000); return -i - 1 }
        val l = foot(s, x, y, z); if (!fits(l)) return null
        val id = nextId++; val cs = IntArray(l.size) { idx(l[it][0], l[it][1], l[it][2]) }; cs.forEach { cell[it] = id }
        val a = center(l[0][0], l[0][1], l[0][2]); val b = center(l.last()[0], l.last()[1], l.last()[2])
        pieces[id] = Piece(id, s, COLORS[col % COLORS.size], cs, (a + b) * .5f, Vec3(abs(b.x - a.x) + C, C, abs(b.z - a.z) + C), turn)
        if (log) undo.addLast(listOf(id)); play(if (s == Stuff.BRICK) Sound.STONE else Sound.WOOD); return id
    }
    private fun erase(i: Int) {
        val v = cell[i]; if (v == 0) return
        if (v > 0) { pieces.remove(v)?.cells?.forEach { cell[it] = 0 } } else cell[i] = 0
        play(Sound.CLICK)
    }
    private fun back() {
        val l = undo.removeLastOrNull() ?: return
        for (v in l) if (v > 0) pieces.remove(v)?.cells?.forEach { cell[it] = 0 } else { val i = -v - 1; if (cell[i] < 0) cell[i] = 0 }
    }

    override fun step(i: GameInput) {
        val dt = min(i.dt, .05f); tick++
        val main = i.pointers.firstOrNull { it.pressed || it.clickRay != null } ?: i.pointers.firstOrNull { it.down } ?: i.pointers.firstOrNull()
        val other = i.pointers.firstOrNull { it !== main && (it.pressed || it.clickRay != null) }
        if (main != null) aim(main.clickRay ?: main.ray) else { target = null; hit = -1 }
        // Ikkinchi qo'l: ko'rsatgan joyini o'chiradi.
        if (other != null) { val keep = target; val h = hit; aim(other.clickRay ?: other.ray); if (hit >= 0) erase(hit); target = keep; hit = h }
        if (main != null) {
            val press = main.pressed || main.clickRay != null
            if (eraser) { if (press && hit >= 0) { erase(hit); aim(main.ray) } }
            else if (stuff == Stuff.SAND || stuff == Stuff.SLIME) {
                if (main.down || press) { pourT -= dt; val t = target
                    if (pourT <= 0 && t != null) { pourT = if (stuff == Stuff.SAND) .025f else .07f; val y = min(H - 1, t[1] + 3); val k = place(stuff, (t[0] + rnd.nextInt(-1, 2)).coerceIn(0, N - 1), y, (t[2] + rnd.nextInt(-1, 2)).coerceIn(0, N - 1))
                        if (k != null) { (pourBatch ?: ArrayList<Int>().also { pourBatch = it; undo.addLast(it) }) += k; if (tick % 4 == 0) play(Sound.TICK) } } }
                else pourBatch = null
            } else if (press) target?.let { t -> place(stuff, t[0], t[1], t[2]) }
        }
        settleT += dt; while (settleT > 1 / 30f) { settleT -= 1 / 30f; settle() }
        roll(dt)
        paint(i.nowMs)
        status = when { eraser -> "O‘chirgich: bo‘lakni ko‘rsatib chimchilang"; ball != null -> "Sharcha dumalayapti… Savatga yetkazing"; else -> "${stuff.title}${if (stuff == Stuff.SAND || stuff == Stuff.SLIME) ": chimchilab turing — to‘kiladi" else ": chimchilang — qo‘yiladi"}" }
        score = "${pieces.size} bo‘lak · ${grains} dona" + if (tries > 0) " · savat $goals/$tries" else ""
    }

    /** Qum pastga va yon-pastga oqadi; slaym sekin, yopishib oqadi. */
    private fun settle() {
        val slow = tick % 3 == 0
        for (y in 1 until H) for (z in 0 until N) for (x in 0 until N) {
            val i = idx(x, y, z); val v = cell[i]; if (v >= 0) continue
            if (v == -2 && !slow) continue
            val d = idx(x, y - 1, z)
            if (cell[d] == 0) { cell[d] = v; tint[d] = tint[i]; cell[i] = 0; continue }
            if (v == -2 && rnd.nextFloat() < .7f) continue
            val o = rnd.nextInt(4)
            for (k in 0..3) { val (dx, dz) = DIRS[(k + o) % 4]; val nx = x + dx; val nz = z + dz; if (!inside(nx, y - 1, nz)) continue
                val s = idx(nx, y, nz); val sd = idx(nx, y - 1, nz); if (cell[s] == 0 && cell[sd] == 0) { cell[sd] = v; tint[sd] = tint[i]; cell[i] = 0; break } }
        }
    }

    private fun drop() { val t = target; ball = if (t != null) center(t[0], min(H - 1, t[1] + 4), t[2]) else Vec3(-.15f, H * C * .9f, .15f); ballV = ZERO; tries++; play(Sound.WHOOSH)
        goal = Vec3((rnd.nextInt(N) - N / 2 + .5f) * C, 0f, (rnd.nextInt(N) - N / 2 + .5f) * C) }
    private fun solid(p: Vec3): Boolean { val q = of(p); if (q[1] < 0) return true; return inside(q[0], q[1], q[2]) && cell[idx(q[0], q[1], q[2])] != 0 }
    /** Sharcha: og'irlik, kataklarga urilib qaytish va ishqalanish; har o'qda alohida tekshiriladi. */
    private fun roll(dt: Float) {
        var p = ball ?: return; val r = R
        ballV += Vec3(0f, -1.4f, 0f) * dt
        for (ax in 0..2) {
            val step = when (ax) { 0 -> Vec3(ballV.x * dt, 0f, 0f); 1 -> Vec3(0f, ballV.y * dt, 0f); else -> Vec3(0f, 0f, ballV.z * dt) }
            val n = p + step; val e = n + when (ax) { 0 -> Vec3(Math.signum(ballV.x) * r, 0f, 0f); 1 -> Vec3(0f, Math.signum(ballV.y) * r, 0f); else -> Vec3(0f, 0f, Math.signum(ballV.z) * r) }
            if (solid(e)) {
                ballV = when (ax) { 0 -> Vec3(-ballV.x * .35f, ballV.y, ballV.z); 1 -> Vec3(ballV.x * .96f, -ballV.y * .3f, ballV.z * .96f); else -> Vec3(ballV.x, ballV.y, -ballV.z * .35f) }
                // Zinapoya: oldinda bir katak bo'lsa, ustidan oshib o'tishga yordam — tepasi bo'sh bo'lsa sharcha og'ib ketadi.
                if (ax == 1 && abs(ballV.y) < .02f) { val below = of(p - Vec3(0f, r + C * .5f, 0f)); val side = DIRS.firstOrNull { (dx, dz) -> !solid(p + Vec3(dx * C, -r - C * .3f, dz * C)) }
                    if (side != null && below[1] >= 0) ballV += Vec3(side.first * .25f, 0f, side.second * .25f) * (dt * 20) }
            } else p = n
        }
        ballV = Vec3(ballV.x * (1 - dt * .6f), ballV.y, ballV.z * (1 - dt * .6f)); ball = p
        if (abs(p.x) > N * C || abs(p.z) > N * C || p.y < -.05f) { ball = null; play(Sound.LOSE); return }
        if (p.y < C && Vec3(p.x - goal.x, 0f, p.z - goal.z).length() < C * 1.3f) { goals++; ball = null; play(Sound.WIN); return }
        if (ballV.length() < .004f && p.y < C * 1.2f) { ball = null; play(Sound.TURN) }
    }

    /** Namuna: devorlari g'ishtdan, tomi lego bo'lgan kichik uy. */
    private fun house() {
        val made = ArrayList<Int>(); val t0 = turn; val s0 = stuff
        for (y in 0..3) for (k in 0..5 step 2) {
            val o = if (y % 2 == 0) 0 else 1
            turn = false; place(Stuff.BRICK, 6 + k + o, y, 6, 0, false)?.let { made += it }; place(Stuff.BRICK, 6 + k + o, y, 12, 0, false)?.let { made += it }
            turn = true; place(Stuff.BRICK, 6, y, 7 + k, 0, false)?.let { made += it }; if (!(y < 2 && k == 2)) place(Stuff.BRICK, 13, y, 7 + k, 0, false)?.let { made += it }
        }
        for (z in 6..12 step 2) for (x in 6..12 step 2) place(Stuff.LEGO, x, 4, z, 1, false)?.let { made += it }
        turn = t0; stuff = s0; if (made.isNotEmpty()) undo.addLast(made)
    }

    private fun paint(now: Long) {
        // Taxta va panjara
        draw(Kit.BOX, Pose(Vec3(0f, -.006f, 0f)), rgb(.20f, .22f, .25f), rough = .8f, scale = Vec3(N * C + .02f, .012f, N * C + .02f))
        for (k in 0..N step 2) { draw(Kit.BOX, Pose(Vec3((k - N / 2) * C, .0005f, 0f)), rgb(.30f, .33f, .37f), rough = 1f, scale = Vec3(.0008f, .001f, N * C)); draw(Kit.BOX, Pose(Vec3(0f, .0005f, (k - N / 2) * C)), rgb(.30f, .33f, .37f), rough = 1f, scale = Vec3(N * C, .001f, .0008f)) }
        for (p in pieces.values) piece(p.stuff, p.at, p.size, p.color, p.turn, 0f)
        val wob = sin(now / 160f) * .06f
        for (i in cell.indices) { val v = cell[i]; if (v >= 0) continue; val x = i % N; val z = i / N % N; val y = i / (N * N); val c = center(x, y, z); val h = tint[i] / 1000f
            if (v == -1) draw(Kit.ROCK, Pose(c + Vec3((h - .5f) * C * .2f, -C * .08f, (tint[i] % 7 / 7f - .5f) * C * .2f), axisY(h * 6f)), rgb(.82f + h * .1f, .66f + h * .08f, .40f), rough = 1f, scale = Vec3(C * 1.22f, C * 1.05f, C * 1.22f))
            else draw(Kit.SMOOTH, Pose(c), SLIME[tint[i] % SLIME.size], rough = .12f, glow = .15f, scale = Vec3(C * (1.25f + wob), C * (1.15f - wob), C * (1.25f + wob))) }
        // Soya: bo'lak qayerga tushishi
        val t = target
        if (t != null && !eraser) { val l = foot(stuff, t[0], t[1], t[2]); val ok = fits(l); val a = center(l[0][0], l[0][1], l[0][2]); val b = center(l.last()[0], l.last()[1], l.last()[2])
            piece(stuff, (a + b) * .5f, Vec3(abs(b.x - a.x) + C, C, abs(b.z - a.z) + C), if (ok) COLORS[color] else rgb(.9f, .1f, .1f), turn, .9f) }
        if (eraser && hit >= 0) { val x = hit % N; val z = hit / N % N; val y = hit / (N * N); draw(Kit.BOX, Pose(center(x, y, z)), rgb(.95f, .1f, .1f), glow = 2f, scale = Vec3(C, C, C) * 1.08f) }
        ball?.let { draw(Kit.SMOOTH, Pose(it), rgb(.85f, .86f, .9f), metal = .9f, rough = .15f, scale = Vec3(R * 2, R * 2, R * 2)) }
        if (tries > 0) draw(Kit.RING, Pose(goal + Vec3(0f, .003f, 0f), axisX(rad(90f))), rgb(.95f, .62f, .1f), glow = 2f, scale = Vec3(C * 2.4f, C * 2.4f, C * 2.4f))
    }
    private fun piece(s: Stuff, at: Vec3, size: Vec3, c: FloatArray, t: Boolean, glow: Float) {
        when (s) {
            Stuff.BRICK -> { draw(Kit.SOFT, Pose(at), c, rough = .95f, glow = glow, scale = Vec3(size.x * .97f, size.y * .92f, size.z * .97f)) }
            Stuff.LEGO -> { draw(Kit.SOFT, Pose(at), c, rough = .3f, glow = glow, scale = Vec3(size.x * .98f, size.y * .96f, size.z * .98f)); for (dx in listOf(-.5f, .5f)) for (dz in listOf(-.5f, .5f)) draw(Kit.CYL, Pose(at + Vec3(dx * C, C * .6f, dz * C)), c, rough = .3f, glow = glow, scale = Vec3(C * .5f, C * .25f, C * .5f)) }
            Stuff.CUBE -> draw(Kit.SOFT, Pose(at), c, rough = .4f, glow = glow, scale = size * .96f)
            Stuff.BALL -> draw(Kit.SMOOTH, Pose(at), c, rough = .3f, glow = glow, scale = size)
            Stuff.CYL -> draw(Kit.CYL, Pose(at), c, rough = .4f, glow = glow, scale = size * .96f)
            Stuff.CONE -> draw(Kit.CONE, Pose(at), c, rough = .4f, glow = glow, scale = size)
            else -> draw(Kit.BOX, Pose(at), c, glow = glow, scale = size)
        }
    }

    private companion object {
        const val N = 20; const val H = 14; const val C = .022f; const val R = .008f
        val DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        val COLORS = listOf(rgb(.62f, .20f, .12f), rgb(.85f, .10f, .08f), rgb(.10f, .35f, .85f), rgb(.95f, .75f, .05f), rgb(.10f, .60f, .20f), rgb(.92f, .92f, .92f), rgb(.08f, .08f, .09f), rgb(.55f, .15f, .70f))
        val SLIME = listOf(rgb(.30f, .95f, .35f), rgb(.95f, .35f, .85f), rgb(.25f, .75f, 1f), rgb(1f, .85f, .2f))
    }
}

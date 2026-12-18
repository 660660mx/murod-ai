package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Uchayotgan shar: tortishish, tekislik va nuqtalarga urilish. */
internal class Ball(var p: Vec3, val r: Float) {
    var v = ZERO; var q = Quat.IDENTITY; var w = ZERO
    fun move(dt: Float, g: Float, drag: Float = .15f) {
        v = (v + Vec3(0f, -g * dt, 0f)) * (1 - drag * dt); p += v * dt
        val a = w.length() * dt; if (a > 1e-5f) q = (Quat.axis(w, a) * q).normalized()
    }
    /** [at] nuqtadan [n] normal bo'yicha sakrash; zarba tezligini qaytaradi. */
    fun bounce(n: Vec3, depth: Float, e: Float, friction: Float = .2f): Float {
        p += n * depth; val vn = v.dot(n); if (vn >= 0) return 0f
        val t = v - n * vn; v = t * (1 - friction) - n * (vn * e); w = n.cross(t) * (1 / r); return -vn
    }
    fun floor(y: Float, e: Float): Float { val d = y + r - p.y; return if (d > 0) bounce(Vec3(0f, 1f, 0f), d, e).also { if (abs(v.y) < .12f) v = Vec3(v.x * .985f, 0f, v.z * .985f) } else 0f }
    fun point(c: Vec3, cr: Float, e: Float): Float { val d = p - c; val l = d.length(); return if (l < r + cr && l > 1e-6f) bounce(d * (1 / l), r + cr - l, e) else 0f }
}

class TableTennis : Game("Stol tennisi", "Qo‘lingiz — raketka. Ochiq kaftingizni to‘p yo‘liga olib boring va uring.") {
    override val needWide = .42f
    override val needTall = .34f
    override val camera = look(Vec3(0f, .30f, .68f), Vec3(0f, .02f, -.30f))
    override val place = Place.ROOM
    override val ground = -.02f
    override val showHands = false
    private val ball = Ball(ZERO, .0105f); private var bat = 0
    private var me = Pose(Vec3(.05f, .07f, .20f)); private var meV = ZERO; private var foe = Vec3(0f, .07f, -.78f)
    private var my = 0; private var his = 0; private var serve = 0f; private var last = 0; private var bounces = 0; private var rally = 0; private var level = 0; private var over = false; private var myServe = true; private var swing = 0f; private var foeSwing = 0f; private var err = 0f
    private val rnd = kotlin.random.Random(System.nanoTime())
    override val meshes = mapOf(1 to Shape.sphere(.0105f, 20), 2 to Shape.box(W, .016f, L, .003f), 3 to Shape.box(1f, 1f, 1f, .01f),
        4 to Solids.join(Shape.cylinder(.040f, .007f, 36) to Solids.at(0f, 0f, 0f, axisX(rad(90f))), Shape.box(.014f, .050f, .010f, .003f) to Solids.at(0f, -.060f, 0f)), 5 to Shape.cylinder(.0385f, .0086f, 36))
    init { reset() }
    override fun reset() { my = 0; his = 0; over = false; myServe = true; next() }
    override fun options() = listOf("Bosqich: ${level + 1}. ${STAGES[level]}" to { level = (level + 1) % 5; reset() })
    private fun next() { serve = 1.1f; rally = 0; bounces = 0; ball.v = ZERO; last = 0; err = 0f }
    private fun point(mine: Boolean) {
        if (mine) my++ else his++
        play(if (mine) Sound.WIN else Sound.LOSE)
        if ((my >= 11 || his >= 11) && abs(my - his) >= 2) { over = true; status = if (my > his) "Siz yutdingiz!" else "Kompyuter yutdi" }
        if ((my + his) % 2 == 0) myServe = !myServe
        next()
    }
    /** [a] dan stolning ([x], [z]) nuqtasiga [time] soniyada tushadigan zarba. */
    private fun shot(a: Vec3, x: Float, z: Float, time: Float) = Vec3((x - a.x) / time, (ball.r - a.y) / time + G * time / 2, (z - a.z) / time)

    override fun step(i: GameInput) {
        // Ikki qo'l ko'rinsa, to'pga yaqini raketkani tutadi; tanlov har kadrda sakramaydi.
        fun seen(q: Pointer): Float { val c = i.view.project(q.hand?.palm?.pos ?: q.pos) ?: return 1e9f; val b = i.view.project(ball.p) ?: return 1e9f; return abs(c.x - b.x) + if (q.id == bat) -i.view.width * .18f else 0f }
        val p = i.hands.minByOrNull(::seen) ?: i.pointers.firstOrNull { it.down }; if (p != null) bat = p.id
        if (p != null) {
            // Qo'l ekranda qayerda bo'lsa, raketka stol oldidagi tekislikda o'sha yerda.
            val r = Ray(i.view.camera.pos, ((p.hand?.palm?.pos ?: p.pos) - i.view.camera.pos).normalized()); val t = (.19f - r.from.z) / r.dir.z
            val at = r.at(t).let { Vec3(it.x.coerceIn(-.34f, .34f), it.y.coerceIn(.03f, .34f), .19f) }
            val next = lerp(me.pos, at, min(1f, i.dt * 26)); meV = lerp(meV, (next - me.pos) * (1 / i.dt), .5f)
            val lean = if (p.hand != null) Quat.slerp(Quat.IDENTITY, i.view.camera.rot.inverse() * p.rot, .45f) else Quat.IDENTITY
            me = Pose(next, Quat.slerp(me.rot, (lean * axisZ(-next.x * 1.6f)).normalized(), min(1f, i.dt * 12)))
        }
        swing = max(0f, swing - i.dt * 5); foeSwing = max(0f, foeSwing - i.dt * 4)
        if (!over) {
            if (serve > 0) {
                serve -= i.dt
                ball.p = if (myServe) me.pos + Vec3(0f, .035f, -.03f) else foe + Vec3(0f, .03f, .03f)
                status = if (myServe) "Siz uzatasiz" else "Kompyuter uzatadi"
                if (serve <= 0) { last = if (myServe) 1 else -1; bounces = 0; ball.v = if (myServe) shot(ball.p, rnd.nextFloat() * .2f - .1f, -.60f, .62f) else shot(ball.p, rnd.nextFloat() * .24f - .12f, -.02f, .62f); play(Sound.BALL) }
            } else repeat(4) { fly(i.dt / 4) }
        }
        // Raqib to'p qayerga kelishini oldindan ko'radi, lekin tezligi va aniqligi cheklangan.
        val want = if (ball.v.z < 0) { val tt = ((-.78f - ball.p.z) / ball.v.z).coerceIn(0f, 1.5f); Vec3(ball.p.x + ball.v.x * tt + err, .075f, -.78f) } else Vec3(0f, .07f, -.78f)
        val s = floatArrayOf(.30f, .48f, .66f, .90f, 1.15f)[level] * i.dt; val d = want - foe; foe += if (d.length() > s) d.normalized() * s else d
        score = "$my : $his"; if (!over && serve <= 0 && rally > 2) status = "$rally zarba"
        draw(2, Pose(Vec3(0f, -.008f, Z)), rgb(.015f, .11f, .30f), rough = .35f)
        val white = rgb(.85f, .85f, .85f)
        for (x in floatArrayOf(-W / 2 + .003f, 0f, W / 2 - .003f)) draw(3, Pose(Vec3(x, .0003f, Z)), white, rough = .5f, scale = Vec3(if (x == 0f) .002f else .005f, .0007f, L))
        for (z in floatArrayOf(Z - L / 2 + .003f, Z + L / 2 - .003f)) draw(3, Pose(Vec3(0f, .0003f, z)), white, rough = .5f, scale = Vec3(W, .0007f, .005f))
        draw(3, Pose(Vec3(0f, NET / 2, Z)), rgb(.05f, .06f, .07f), rough = .9f, scale = Vec3(W + .04f, NET, .0016f)); draw(3, Pose(Vec3(0f, NET, Z)), white, rough = .5f, scale = Vec3(W + .04f, .004f, .0026f))
        draw(1, Pose(ball.p), rgb(.95f, .55f, .12f), rough = .4f, glow = .15f)
        fun bat(q: Pose, c: FloatArray) { draw(4, q, rgb(.50f, .30f, .13f), rough = .5f); draw(5, q * Pose(ZERO, axisX(rad(90f))), c, rough = .6f) }
        bat(me * Pose(Vec3(0f, 0f, -.025f * swing), axisX(-.5f * swing)), rgb(.60f, .03f, .03f))
        bat(Pose(foe + Vec3(0f, 0f, .03f * foeSwing), axisX(.5f * foeSwing)), rgb(.03f, .03f, .035f))
    }
    private fun fly(dt: Float) {
        val was = ball.p; ball.move(dt, G, .06f); val b = ball.p
        if (abs(b.x) < W / 2 && abs(b.z - Z) < L / 2 && b.y < ball.r && was.y >= ball.r - .004f) {
            ball.v = Vec3(ball.v.x, abs(ball.v.y) * .88f, ball.v.z); ball.p = Vec3(b.x, ball.r, b.z); play(Sound.BALL)
            val mySide = b.z > Z
            if (last == 1) { if (mySide) { if (rally > 0 || bounces > 0) { point(false); return } } else if (++bounces >= 2) { point(true); return } }
            else if (!mySide) { if (rally > 0 || bounces > 0) { point(true); return } } else if (++bounces >= 2) { point(false); return }
        }
        if ((was.z - Z) * (b.z - Z) < 0 && b.y < NET && abs(b.x) < W / 2 + .02f) { point(last != 1); return }
        if (last == -1 && ball.v.z > 0 && was.z <= .19f && b.z > .185f) {
            val d = b - me.pos
            if (sqrt(d.x * d.x + d.y * d.y) < .088f) {
                last = 1; bounces = 0; rally++; swing = 1f; play(Sound.BALL)
                val face = me.rot.rotate(Vec3(0f, 0f, -1f)); val x = (me.pos.x * .25f + face.x * .42f + meV.x * .10f + d.x * 1.2f).coerceIn(-.27f, .27f)
                val fast = (-meV.z * .2f + meV.length() * .16f).coerceIn(0f, .22f)
                ball.p = Vec3(b.x, max(b.y, .03f), .18f); ball.v = shot(ball.p, x, (-.52f - fast * .6f), .60f - fast)
                err = (rnd.nextFloat() - .5f) * floatArrayOf(.18f, .12f, .08f, .05f, .03f)[level] * (1 + rally * .07f) + if (fast > .12f) (rnd.nextFloat() - .5f) * .06f else 0f
            }
        }
        if (last == 1 && ball.v.z < 0 && b.z < -.77f && was.z >= -.77f && bounces == 1) {
            if (abs(b.x - foe.x) < .060f) { last = -1; bounces = 0; rally++; foeSwing = 1f; play(Sound.BALL); ball.p = Vec3(b.x, max(b.y, .03f), -.76f)
                val hard = floatArrayOf(.08f, .14f, .19f, .24f, .28f)[level]; ball.v = shot(ball.p, (rnd.nextFloat() - .5f) * 2 * hard, .0f + rnd.nextFloat() * .06f, .68f - .03f * level) }
        }
        if (b.y < -.25f || b.z > .6f || b.z < -1.4f) point(if (last == 1) bounces > 0 else bounces == 0)
    }
    private companion object { val STAGES = listOf("Mashq", "Hovli", "Maktab", "Shahar", "Chempion"); const val W = .58f; const val L = .94f; const val Z = -.30f; const val NET = .050f; const val G = 2.4f }
}

class Piano : Game("Pianino", "Barmoq uchlari bilan klavishlarni bosing: o‘n barmoq ham ishlaydi. Yoritilgan klavish — navbatdagi nota.") {
    override val needWide = .36f
    override val needTall = .24f
    override val camera = look(Vec3(0f, .30f, .30f), Vec3(0f, 0f, -.005f))
    private class Key(val note: Int, val black: Boolean, val x: Float) { var down = 0f; var by = 0; var hot = 0f; var armed = false }
    private val keys = ArrayList<Key>(); private var song = 0; private var at = 0; private var good = 0; private var bad = 0; private var free = false
    private val armed = HashMap<Int, Float>()
    override val meshes = mapOf(1 to Shape.box(WW * .95f, .012f, LEN, .0016f), 2 to Shape.box(WW * .56f, .012f, LEN * .62f, .0016f), 3 to Shape.box(WW * 14.6f, .016f, LEN * 1.28f, .004f), 4 to Shape.box(WW * 14.6f, .045f, .016f, .004f))
    init { var x = 0; for (n in 60..83) { val b = n % 12 in intArrayOf(1, 3, 6, 8, 10); if (b) keys += Key(n, true, (x - 7f) * WW) else { keys += Key(n, false, (x - 6.5f) * WW); x++ } }; reset() }
    override fun reset() { at = 0; good = 0; bad = 0; status = if (free) "Erkin chalish" else "${song + 1}-bosqich: ${SONGS[song].first}"; score = "" }
    override fun options() = listOf((if (free) "Kuy o‘rganish" else "Erkin chalish") to { free = !free; reset() }, "Keyingi bosqich" to { song = (song + 1) % SONGS.size; free = false; reset() })
    private fun hit(k: Key) {
        k.hot = 1f; notes += k.note
        if (!free) { val s = SONGS[song].second; if (s[at] == k.note) { good++; at++; if (at == s.size) { status = "Barakalla! Aniqlik ${good * 100 / (good + bad)}%"; play(Sound.WIN); at = 0; good = 0; bad = 0 } } else bad++; score = "$at / ${s.size}, xato $bad" }
    }
    private fun find(x: Float, z: Float): Key? = keys.firstOrNull { it.black && abs(x - it.x) < WW * .32f && z < LEN * .12f && z > -LEN / 2 - .01f } ?: keys.firstOrNull { !it.black && abs(x - it.x) < WW / 2 && abs(z) < LEN / 2 + .012f }
    override fun step(i: GameInput) {
        val touched = HashSet<Key>()
        for (p in i.pointers) {
            p.clickRay?.let { r -> onPlane(r, TOP)?.let { find(it.x, it.z)?.let { k -> k.down = 1f; hit(k) } } }
            val h = p.hand
            if (h == null) { if (p.down) onPlane(p.ray, TOP)?.let { find(it.x, it.z)?.let { k -> touched += k; if (p.pressed || k.by != p.id) { k.by = p.id; hit(k) } } }; continue }
            // Chimchilash ham bosadi: ko'rsatkich ostidagi klavish chalinadi.
            if (p.down) { onPlane(p.ray, TOP)?.let { find(it.x, it.z)?.let { k -> touched += k; if (p.pressed || k.by != p.id) { k.by = p.id; hit(k) } } }; continue }
            for (f in intArrayOf(4, 8, 12, 16, 20)) {
                val q = h.points[f]; val id = p.id * 100 + f; val k = find(q.x, q.z); val gap = q.y - TOP - .006f - (if (k?.black == true) .009f else 0f); val was = armed[id]
                if (k == null) { armed.remove(id); continue }
                if (gap > .006f) armed[id] = gap
                else if (gap <= 0f && gap > -.06f) { touched += k; if (was != null && was > 0f) { armed[id] = -1f; hit(k) } }
            }
        }
        for (k in keys) { k.down = if (k in touched) min(1f, k.down + i.dt * 18) else max(0f, k.down - i.dt * 9); if (k !in touched) k.by = 0; k.hot = max(0f, k.hot - i.dt * 2.5f) }
        draw(3, Pose(Vec3(0f, -.010f, -.004f)), rgb(.02f, .018f, .02f), rough = .15f); draw(4, Pose(Vec3(0f, .010f, -LEN * .60f)), rgb(.02f, .018f, .02f), rough = .12f)
        val next = if (free) -1 else SONGS[song].second[at]
        for (k in keys) { val lead = k.note == next; val g = max(k.hot * .5f, if (lead) .55f + .25f * sin(i.nowMs / 160f) else 0f)
            val c = if (lead) (if (k.black) rgb(.45f, .20f, .03f) else rgb(.95f, .62f, .25f)) else if (k.black) rgb(.025f, .025f, .028f) else rgb(.84f, .83f, .80f)
            if (k.black) draw(2, Pose(Vec3(k.x, .0125f - k.down * .005f, -LEN * .19f)), c, rough = .25f, glow = g) else draw(1, Pose(Vec3(k.x, .004f - k.down * .005f, 0f), axisX(k.down * .03f)), c, rough = .2f, glow = g) }
    }
    private companion object {
        const val WW = .0182f; const val LEN = .105f; const val TOP = .010f
        // Mualliflik muddati o'tgan kuylar, osondan qiyinga: har biri bitta bosqich.
        val SONGS = listOf(
            "Meri qo‘zichog‘i, xalq kuyi" to listOf(64, 62, 60, 62, 64, 64, 64, 62, 62, 62, 64, 67, 67, 64, 62, 60, 62, 64, 64, 64, 64, 62, 62, 64, 62, 60),
            "Yulduzcha, xalq kuyi" to listOf(60, 60, 67, 67, 69, 69, 67, 65, 65, 64, 64, 62, 62, 60, 67, 67, 65, 65, 64, 64, 62, 67, 67, 65, 65, 64, 64, 62, 60, 60, 67, 67, 69, 69, 67, 65, 65, 64, 64, 62, 62, 60),
            "Yakob aka, xalq kuyi" to listOf(60, 62, 64, 60, 60, 62, 64, 60, 64, 65, 67, 64, 65, 67, 67, 69, 67, 65, 64, 60, 67, 69, 67, 65, 64, 60),
            "Quvonch madhiyasi, Betxoven" to listOf(64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 64, 62, 62, 64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 62, 60, 60),
            "Alla, Brams" to listOf(64, 64, 67, 64, 64, 67, 64, 67, 72, 71, 69, 69, 67, 62, 64, 65, 62, 62, 64, 65, 62, 65, 71, 69, 67, 71, 72),
        )
    }
}

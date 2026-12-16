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

class Basketball : Game("Basketbol", "To‘pni chimchilab yoki musht bilan oling va halqa tomon otib, qo‘lingizni oching.") {
    override val needWide = .30f
    override val needTall = .42f
    override val camera = look(Vec3(0f, .30f, .62f), Vec3(0f, .27f, -.8f))
    override val place = Place.COURT
    private val rim = Vec3(0f, .50f, -.62f); private val rr = .085f
    private val ball = Ball(HOME, .040f)
    private var holder = 0; private var holdRatio = 1f; private var trail = ArrayDeque<Pair<Vec3, Float>>()
    private var points = 0; private var tries = 0; private var streak = 0; private var left = 60f; private var playing = true; private var best = 0
    private var passed = false; private var idle = 0f; private var net = 0f; private var swing = 0f; private var t = 0f
    override val meshes = mapOf(1 to Shape.sphere(.040f, 36), 2 to Solids.torus(rr, .0042f), 3 to Shape.box(.34f, .22f, .010f, .004f), 4 to Shape.box(1f, 1f, 1f, .02f), 5 to Shape.cylinder(1f, 1f, 16), 6 to Solids.torus(.0402f, .0007f, 40, 6))
    override fun reset() { points = 0; tries = 0; streak = 0; left = 60f; playing = true; t = 0f; home() }
    private fun home() { ball.p = HOME; ball.v = ZERO; ball.w = ZERO; holder = 0; idle = 0f; passed = false }
    private val hoop get() = rim + Vec3(swing, 0f, 0f)
    init { reset() }

    override fun step(i: GameInput) {
        t += i.dt
        if (playing && tries > 0) { left -= i.dt; if (left <= 0) { playing = false; best = max(best, points); play(Sound.WIN) } }
        swing = if (points >= 10) sin(t * 1.1f) * .14f else 0f
        for (p in i.pointers) {
            if (holder == 0 && p.down && playing) {
                val near = (p.pos - ball.p).length() < .15f || hitSphere(p.ray, ball.p, .115f) != null && ball.v.length() < .8f
                if (near && (p.pressed || (p.pos - ball.p).length() < .10f || hitSphere(p.ray, ball.p, .07f) != null)) { holder = p.id; holdRatio = (ball.p - i.view.camera.pos).length() / (p.pos - i.view.camera.pos).length().coerceAtLeast(.1f); trail.clear(); play(Sound.CLICK) }
            }
            if (holder == p.id) {
                val goal = i.view.camera.pos + (p.pos - i.view.camera.pos) * holdRatio.coerceIn(.8f, 1.8f)
                ball.p = lerp(ball.p, goal, min(1f, i.dt * 24)); ball.v = ZERO
                trail.addLast(ball.p to i.dt); if (trail.size > 8) trail.removeFirst()
                if (!p.down) {
                    val d = trail.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(.02f); var v = (trail.last().first - trail.first().first) * (1 / d)
                    holder = 0; idle = 0f; passed = false
                    if (v.length() > .25f) {
                        // Yordam: otish yo'nalishi halqaga yaqin bo'lsa, traektoriya biroz to'g'rilanadi.
                        val aim = solve(ball.p, hoop + Vec3(0f, .02f, 0f), .82f); val power = (v.length() / 1.6f).coerceIn(.72f, 1.22f)
                        val flat = Vec3(v.x, max(v.y, .3f), -max(abs(v.z), v.y * .6f)); val dir = flat.normalized()
                        v = lerp(dir * (aim.length() * power), aim, if (dir.dot(aim.normalized()) > .82f) .92f else .45f)
                        ball.v = v; ball.w = Vec3(-9f, 0f, 0f); tries++; play(Sound.WHOOSH)
                    }
                }
            }
        }
        if (holder != 0 && i.pointers.none { it.id == holder }) holder = 0
        if (holder == 0 && ball.v.length() + abs(ball.p.y - HOME.y) > .001f) repeat(3) { sub(i.dt / 3) }
        if (holder == 0 && ball.p != HOME) { idle += i.dt; if (idle > 2.6f || ball.p.z < -1.6f || abs(ball.p.x) > 1.2f) { if (!passed) streak = 0; home() } }
        net = max(0f, net - i.dt * 2.2f)
        status = if (!playing) "Vaqt tugadi: $points ochko" else if (tries == 0) "To‘pni oling va halqaga oting" else if (streak > 1) "$streak marta ketma-ket!" else if (swing != 0f) "Endi halqa qimirlaydi" else "Yana oting"
        score = "$points ochko, ${max(0f, left).toInt()} s" + if (best > 0) ", rekord $best" else ""
        draw(1, Pose(ball.p, ball.q), rgb(.80f, .24f, .05f), rough = .75f)
        for (q in listOf(Quat.IDENTITY, axisY(rad(90f)), axisX(rad(90f)))) draw(6, Pose(ball.p, ball.q * q), rgb(.03f, .02f, .02f), rough = .8f)
        val h = hoop
        draw(2, Pose(h, axisX(rad(90f))), rgb(.85f, .16f, .03f), .6f, .35f, if (net > 0) net else 0f)
        draw(3, Pose(h + Vec3(0f, .065f, -rr - .022f)), rgb(.82f, .85f, .88f), rough = .15f)
        for ((x, y, w, hh) in listOf(listOf(0f, .085f, .110f, .004f), listOf(0f, .012f, .110f, .004f), listOf(-.055f, .048f, .004f, .077f), listOf(.055f, .048f, .004f, .077f)))
            draw(4, Pose(h + Vec3(x, y, -rr - .0155f)), rgb(.75f, .10f, .04f), rough = .4f, scale = Vec3(w, hh, .003f))
        draw(5, Pose(Vec3(0f, .21f, rim.z - rr - .09f)), rgb(.12f, .14f, .17f), .7f, .4f, scale = Vec3(.016f, .70f, .016f))
        // To'r: o'n ikki ip, gol paytida tebranadi.
        for (n in 0 until 12) { val a = n * 2 * Math.PI.toFloat() / 12; for (k in 0..2) {
            fun ring(s: Float): Vec3 { val rr2 = rr * (1 - s * .42f + net * .25f * sin(s * 3.1f)); val b = a + s * .5f * (if (n % 2 == 0) 1 else -1); return h + Vec3(cos(b) * rr2, -s * .105f - net * .02f, sin(b) * rr2) }
            val x = ring(k / 3f); val y = ring((k + 1) / 3f); draw(5, Pose((x + y) * .5f, Quat.between(Vec3(0f, 1f, 0f), y - x)), rgb(.75f, .75f, .72f), rough = .9f, scale = Vec3(.0011f, (y - x).length(), .0011f)) } }
    }
    private fun solve(a: Vec3, b: Vec3, time: Float): Vec3 { val d = b - a; return Vec3(d.x / time, d.y / time + G * time / 2, d.z / time) * 1.02f }
    private fun sub(dt: Float) {
        val was = ball.p.y; ball.move(dt, G, .05f)
        val h = hoop; var hit = ball.floor(0f, .72f)
        val bz = h.z - rr - .016f; if (ball.p.z - ball.r < bz && ball.p.z > bz - .05f && abs(ball.p.x - h.x) < .17f && ball.p.y in h.y - .05f..h.y + .18f) hit = max(hit, ball.bounce(Vec3(0f, 0f, 1f), bz - ball.p.z + ball.r, .62f))
        val f = Vec3(ball.p.x - h.x, 0f, ball.p.z - h.z); if (f.length() > .01f) hit = max(hit, ball.point(h + f.normalized() * rr, .004f, .5f))
        if (hit > .35f) play(Sound.BALL)
        if (!passed && was >= h.y && ball.p.y < h.y && f.length() < rr - .012f) { passed = true; streak++; points += if (streak > 2) 3 else 2; net = 1f; ball.v = Vec3(ball.v.x * .3f, ball.v.y * .6f, ball.v.z * .3f); play(Sound.WIN) }
    }
    private companion object { val HOME = Vec3(0f, .12f, .16f); const val G = 2.6f }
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
    private var my = 0; private var his = 0; private var serve = 0f; private var last = 0; private var bounces = 0; private var rally = 0; private var level = 1; private var over = false; private var myServe = true; private var swing = 0f; private var foeSwing = 0f; private var err = 0f
    private val rnd = kotlin.random.Random(System.nanoTime())
    override val meshes = mapOf(1 to Shape.sphere(.0105f, 20), 2 to Shape.box(W, .016f, L, .003f), 3 to Shape.box(1f, 1f, 1f, .01f),
        4 to Solids.join(Shape.cylinder(.040f, .007f, 36) to Solids.at(0f, 0f, 0f, axisX(rad(90f))), Shape.box(.014f, .050f, .010f, .003f) to Solids.at(0f, -.060f, 0f)), 5 to Shape.cylinder(.0385f, .0086f, 36))
    init { reset() }
    override fun reset() { my = 0; his = 0; over = false; myServe = true; next() }
    override fun options() = listOf("Daraja: ${listOf("oson", "o‘rta", "qiyin")[level]}" to { level = (level + 1) % 3 })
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
        val s = floatArrayOf(.34f, .62f, 1.1f)[level] * i.dt; val d = want - foe; foe += if (d.length() > s) d.normalized() * s else d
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
                err = (rnd.nextFloat() - .5f) * floatArrayOf(.16f, .09f, .04f)[level] * (1 + rally * .07f) + if (fast > .12f) (rnd.nextFloat() - .5f) * .06f else 0f
            }
        }
        if (last == 1 && ball.v.z < 0 && b.z < -.77f && was.z >= -.77f && bounces == 1) {
            if (abs(b.x - foe.x) < .060f) { last = -1; bounces = 0; rally++; foeSwing = 1f; play(Sound.BALL); ball.p = Vec3(b.x, max(b.y, .03f), -.76f)
                val hard = floatArrayOf(.10f, .18f, .25f)[level]; ball.v = shot(ball.p, (rnd.nextFloat() - .5f) * 2 * hard, .0f + rnd.nextFloat() * .06f, .66f - .05f * level) }
        }
        if (b.y < -.25f || b.z > .6f || b.z < -1.4f) point(if (last == 1) bounces > 0 else bounces == 0)
    }
    private companion object { const val W = .58f; const val L = .94f; const val Z = -.30f; const val NET = .050f; const val G = 2.4f }
}

class Bowling : Game("Bouling", "Sharni oling, orqaga torting va oldinga surib qo‘yib yuboring. Yo‘lak bo‘ylab suring.") {
    override val needWide = .30f
    override val needTall = .36f
    override val camera = look(Vec3(0f, .26f, .52f), Vec3(0f, -.02f, -.75f))
    override val place = Place.ALLEY
    private val physics = Physics().apply { floorY = 0f; gravity = -6f }
    private val pinShape = Solids.lathe(listOf(0f to 0f, .0095f to 0f, .0118f to .004f, .0200f to .030f, .0215f to .042f, .0190f to .058f, .0110f to .082f, .0088f to .092f, .0100f to .102f, .0118f to .112f, .0108f to .122f, .0060f to .129f, 0f to .1305f), 24)
    private val pinDots = listOf(Vec3(0f, .012f, 0f), Vec3(.009f, .0105f, 0f), Vec3(-.009f, .0105f, 0f), Vec3(0f, .0105f, .009f), Vec3(0f, .0105f, -.009f), Vec3(.0105f, .040f, 0f), Vec3(-.0105f, .040f, 0f), Vec3(0f, .040f, .0105f), Vec3(0f, .040f, -.0105f), Vec3(0f, .068f, 0f), Vec3(0f, .092f, 0f), Vec3(0f, .115f, 0f))
    private var pins = ArrayList<Body>(); private val down = HashSet<Int>(); private val ball = Ball(HOME, .040f); private lateinit var heavy: Body
    private var holder = 0; private var trail = ArrayDeque<Pair<Vec3, Float>>(); private var rolling = false; private var time = 0f
    val rolls = ArrayList<Int>(); private var frameStart = true; private var before = 0; private var wait = 0f; private var hitSound = 0f
    override val meshes = mapOf(1 to Shape.sphere(.040f, 36), 2 to pinShape, 3 to Solids.lathe(listOf(.0116f to .0835f, .0104f to .0862f), 24), 4 to Shape.box(1f, 1f, 1f, .006f))
    init { reset() }
    override fun reset() { rolls.clear(); frameStart = true; rack(); back() }
    private fun rack() {
        physics.bodies.clear(); pins.clear(); down.clear()
        for (r in 0..3) for (k in 0..r) { val b = Body(pins.size, pinDots, .0105f, .14f, Material(friction = .35f, bounce = .25f, drag = .3f), Pose(Vec3((k - r / 2f) * .066f, .0005f, PINS - r * .057f))); pins += b; physics.bodies += b }
        heavy = Body(99, Shape.fibonacci(26).map { it * .022f }, .018f, 1.6f, Material(friction = .08f, bounce = .1f, drag = .02f), Pose(Vec3(0f, -5f, 0f)))
    }
    private fun back() { rolling = false; ball.p = HOME; ball.v = ZERO; time = 0f; physics.bodies.remove(heavy); hitSound = 0f }

    override fun step(i: GameInput) {
        if (wait > 0) { wait -= i.dt; if (wait <= 0) settle() }
        for (p in i.pointers) {
            if (holder == 0 && !rolling && wait <= 0 && !over() && p.down && (p.pressed && hitSphere(p.ray, ball.p, .115f) != null || (p.pos - ball.p).length() < .085f)) { holder = p.id; trail.clear(); play(Sound.CLICK) }
            if (holder == p.id) {
                val g = onPlane(p.ray, .045f) ?: p.pos; val at = Vec3(g.x.coerceIn(-.17f, .17f), .042f, g.z.coerceIn(-.12f, .34f))
                ball.p = lerp(ball.p, at, min(1f, i.dt * 22)); trail.addLast(ball.p to i.dt); if (trail.size > 7) trail.removeFirst()
                if (!p.down) {
                    holder = 0; val d = trail.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(.02f); val v = (trail.last().first - trail.first().first) * (1 / d)
                    if (v.z < -.15f) { val s = (-v.z * 1.5f).coerceIn(1.0f, 2.6f); ball.v = Vec3((v.x / -v.z * s).coerceIn(-.5f, .5f), 0f, -s); ball.w = Vec3(-s / .04f, 0f, 0f); rolling = true; time = 0f; before = down.size; play(Sound.WHOOSH) }
                }
            }
        }
        if (holder != 0 && i.pointers.none { it.id == holder }) holder = 0
        if (rolling) {
            time += i.dt
            if (heavy !in physics.bodies) {
                ball.move(i.dt, 0f, .05f); ball.p = Vec3(ball.p.x, if (abs(ball.p.x) > .185f) .012f else .040f, ball.p.z)
                if (abs(ball.p.x) > .185f) ball.v = Vec3(0f, 0f, ball.v.z)
                if (ball.p.z < PINS + .12f && abs(ball.p.x) <= .185f) { heavy.place(Pose(ball.p)); physics.bodies += heavy; physics.release(heavy, ball.v * 2f) }
            } else { ball.p = heavy.center; ball.q = heavy.pose.rot; if (hitSound <= 0 && pins.any { it.velocity.length() > .2f }) { play(Sound.PIN); hitSound = .22f } }
            hitSound -= i.dt
            if (time > 4.2f || ball.p.z < PINS - .55f) { rolling = false; wait = 1.2f }
        }
        physics.step(i.dt)
        val standing = { b: Body -> b.pose.rot.rotate(Vec3(0f, 1f, 0f)).y > .82f && b.pose.pos.y > -.03f }
        if (rolling || wait > 0) for (b in pins) if (b.id !in down && !standing(b)) down += b.id
        if (!over()) status = if (wait > 0) (if (down.size == 10 && frameStart) "STRAYK!" else "${down.size - before} ta kegli") else if (rolling) "…" else "${frames().size.coerceAtMost(10)}-raund, ${if (frameStart) 1 else 2}-otish"
        score = "${total()} ochko"
        draw(1, Pose(ball.p, ball.q), rgb(.03f, .10f, .34f), rough = .12f)
        for (b in pins) if (b.pose.pos.y > -.4f) { draw(2, b.pose, rgb(.86f, .84f, .78f), rough = .22f); draw(3, b.pose, rgb(.70f, .04f, .03f), rough = .3f) }
        draw(4, Pose(Vec3(0f, -.006f, -.55f)), rgb(.52f, .32f, .15f), rough = .16f, scale = Vec3(.37f, .012f, 1.9f))
        for (s in intArrayOf(-1, 1)) { draw(4, Pose(Vec3(s * .205f, -.030f, -.55f)), rgb(.05f, .055f, .07f), rough = .4f, scale = Vec3(.036f, .012f, 1.9f)); draw(4, Pose(Vec3(s * .235f, -.004f, -.55f)), rgb(.10f, .11f, .14f), rough = .4f, scale = Vec3(.022f, .020f, 1.9f)) }
        for (k in -2..2) draw(4, Pose(Vec3(k * .062f, .0005f, -.12f + abs(k) * .035f), axisY(rad(45f))), rgb(.12f, .05f, .02f), rough = .4f, scale = Vec3(.012f, .0012f, .012f))
    }
    private fun settle() {
        rolls += down.size - before; back()
        val f = frames(); val ten = rolls.size > 0 && f.size >= 10
        if (down.size == 10) { play(Sound.WIN); rack(); frameStart = true; if (ten && !over()) frameStart = f.last().size % 2 == 0 }
        else if (frameStart) { frameStart = false; clear() } else { rack(); frameStart = true }
        if (over()) { status = "O‘yin tugadi: ${total()} ochko"; play(Sound.WIN) }
    }
    /** Yiqilganlar olib tashlanadi, turganlari o'z joyida to'g'rilanadi. */
    private fun clear() { for (b in pins) if (b.id in down) b.place(Pose(Vec3(b.id * .1f, -3f - b.id, 5f))).also { physics.bodies.remove(b) } else b.place(Pose(Vec3(b.pose.pos.x, .0005f, b.pose.pos.z))); pins.removeAll { it.id in down } }
    fun frames(): List<List<Int>> {
        val out = ArrayList<List<Int>>(); var k = 0
        while (k < rolls.size && out.size < 9) { if (rolls[k] == 10) { out += listOf(10); k++ } else { out += rolls.subList(k, min(k + 2, rolls.size)).toList(); k += 2 } }
        val full = out.lastOrNull()?.let { it.size == 2 || it[0] == 10 } ?: true
        if (k < rolls.size) out += rolls.subList(k, rolls.size).toList() else if (full && out.size < 10) out += emptyList<Int>()
        return out
    }
    fun over(): Boolean { val f = frames(); if (f.size < 10) return false; val l = f[9]; return l.size == 3 || l.size == 2 && l[0] + l[1] < 10 }
    fun total(): Int {
        var s = 0; var k = 0
        for (f in 0 until 10) { if (k >= rolls.size) break; fun r(n: Int) = rolls.getOrElse(k + n) { 0 }
            if (f == 9) { s += r(0) + r(1) + r(2); break }
            if (r(0) == 10) { s += 10 + r(1) + r(2); k++ } else { s += r(0) + r(1) + if (r(0) + r(1) == 10) r(2) else 0; k += 2 } }
        return s
    }
    private companion object { val HOME = Vec3(0f, .042f, .16f); const val PINS = -.95f }
}

/** Beshtosh: bittasini otib, u tushguncha yerdagilarni terish. */
class FiveStones : Game("Beshtosh", "Bitta toshni oling va yuqoriga otib yuboring. U tushguncha stoldagi toshlarni tering, so‘ng otilganini ilib oling.") {
    private class Stone(var b: Ball, val c: FloatArray, val s: Vec3) { var held = false; var picked = false; var air = false; var caught = false }
    private val stones = ArrayList<Stone>(); private var round = 1; private var need = 1; private var took = 0; private var lives = 3; private var points = 0; private var holder = 0
    private var trail = ArrayDeque<Pair<Vec3, Float>>(); private var phase = 0; private var wait = 0f; private var record = 0
    private val rnd = kotlin.random.Random(System.nanoTime())
    override val needWide = .28f
    override val needTall = .44f
    override val camera = look(Vec3(0f, .36f, .40f), Vec3(0f, .05f, -.02f))
    override val meshes = mapOf(1 to pebble())
    init { reset() }
    override fun reset() { round = 1; lives = 3; points = 0; scatter() }
    private fun scatter() {
        stones.clear(); phase = 0; took = 0; holder = 0; need = min(round, 4); wait = 0f
        val spots = ArrayList<Vec3>()
        while (spots.size < 5) { val p = Vec3(rnd.nextFloat() * .20f - .10f, R, rnd.nextFloat() * .13f - .05f); if (spots.all { (it - p).length() > .042f }) spots += p }
        spots.forEachIndexed { k, p -> val g = .30f + rnd.nextFloat() * .2f; stones += Stone(Ball(p, R).also { it.q = axisY(rnd.nextFloat() * 6) }, if (k == 4) rgb(.60f, .24f, .10f) else rgb(g, g * .95f, g * .86f), Vec3(1f, .72f + rnd.nextFloat() * .15f, .86f)) }
        status = "$round-bosqich: toshni oling, oting va $need ta tering"
    }
    override fun step(i: GameInput) {
        if (wait > 0) { wait -= i.dt; if (wait <= 0) if (lives <= 0) { record = max(record, points); status = "Tugadi: $points ochko. Qaytadan boshlang"; phase = 9 } else scatter() }
        val air = stones.firstOrNull { it.air }
        for (p in i.pointers) {
            if (phase == 0 && holder == 0 && p.down) nearest(p, .075f) { !it.picked }?.let { holder = p.id; it.held = true; trail.clear(); play(Sound.STONE) }
            if (holder == p.id && phase == 0) {
                val s = stones.first { it.held }; val goal = carry(p); s.b.p = lerp(s.b.p, goal, min(1f, i.dt * 24)); trail.addLast(s.b.p to i.dt); if (trail.size > 6) trail.removeFirst()
                val d = trail.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(.02f); val v = (trail.last().first - trail.first().first) * (1 / d)
                if (!p.down) {
                    s.held = false; holder = 0
                    if (v.y > .22f || v.length() > .5f) { s.air = true; phase = 1; took = 0; val up = (v.y * 1.5f).coerceIn(.95f, 1.45f); s.b.v = Vec3((v.x * .2f).coerceIn(-.07f, .07f), up, (v.z * .1f).coerceIn(-.05f, .03f)); s.b.w = Vec3(5f, 2f, 3f); play(Sound.WHOOSH); status = "Tez! $need ta tosh tering" }
                }
            }
            if (phase == 1 && air != null) {
                // Terish: qo'l tosh ustida yopilsa yoki masofadan bosilsa.
                if (took < need && (p.down || p.clickRay != null)) { val near = if (p.clickRay != null) stones.filter { !it.air && !it.picked }.minByOrNull { (onPlane(p.clickRay, R)!! - it.b.p).length() }?.takeIf { (onPlane(p.clickRay, R)!! - it.b.p).length() < .060f } else nearest(p, .050f) { !it.air && !it.picked }
                    near?.let { it.picked = true; took++; play(Sound.STONE); if (took == need) status = "Endi otilgan toshni iling!" } }
                // Ilish: tosh pastga tushayotganda qo'l yonida.
                val h = p.hand?.palm?.pos ?: p.pos
                if (took >= need && air.b.v.y < .25f && ((h - air.b.p).length() < .11f || screenNear(i.view, p.pos, air.b.p))) { air.air = false; air.caught = true; phase = 2; points += need * 10; play(Sound.WIN); round = if (round >= 4) { points += 30; 1 } else round + 1; status = "Zo‘r! +${need * 10}"; wait = 1.3f }
            }
        }
        if (phase == 0 && holder != 0 && i.pointers.none { it.id == holder }) { stones.forEach { if (it.held) { it.held = false; it.b.p = Vec3(it.b.p.x, R, it.b.p.z) } }; holder = 0 }
        for (s in stones) {
            if (s.air) { s.b.move(i.dt, G, 0f); if (s.b.p.y < R && s.b.v.y < 0) { s.air = false; s.b.p = Vec3(s.b.p.x, R, s.b.p.z); s.b.v = ZERO; play(Sound.STONE); if (phase == 1) { phase = 2; lives--; play(Sound.LOSE); status = if (took < need) "$took ta terildi, $need kerak edi" else "Toshni ilolmadingiz"; wait = 1.5f } } }
            else if (!s.held && !s.picked && !s.caught && s.b.p.y > R) s.b.p = Vec3(s.b.p.x, max(R, s.b.p.y - i.dt * .6f), s.b.p.z)
        }
        score = "$points ochko, ${"●".repeat(max(0, lives))}" + if (record > 0) " rekord $record" else ""
        val palm = i.pointers.firstOrNull()?.let { it.hand?.palm?.pos ?: it.pos }
        var n = 0
        for (s in stones) {
            // Terilgan toshlar qo'l ichida ko'rinadi.
            val at = if ((s.picked || s.caught) && palm != null) palm + Vec3((n++ % 3 - 1) * .014f, -.018f, .006f * (n / 3)) else s.b.p
            draw(1, Pose(at, s.b.q), s.c, rough = .55f, glow = if (s.air) .25f else 0f, scale = s.s)
        }
    }
    private fun screenNear(v: View3, a: Vec3, b: Vec3): Boolean { val p = v.project(a) ?: return false; val q = v.project(b) ?: return false; return (Vec3(p.x, p.y, 0f) - Vec3(q.x, q.y, 0f)).length() < v.width * .14f }
    private fun carry(p: Pointer): Vec3 { val d = p.ray.dir; val t = (-.01f - p.ray.from.z) / d.z; val q = p.ray.at(t); return Vec3(q.x.coerceIn(-.14f, .14f), q.y.coerceIn(R, .34f), -.01f) }
    private fun nearest(p: Pointer, r: Float, ok: (Stone) -> Boolean): Stone? = stones.filter(ok).mapNotNull { s -> val a = (p.pos - s.b.p).length(); val t = (s.b.p - p.ray.from).dot(p.ray.dir); val b = (p.ray.at(t) - s.b.p).length(); val m = min(a, b); if (m < r) s to m else null }.minByOrNull { it.second }?.first
    private companion object {
        const val R = .0125f; const val G = 1.45f
        fun pebble(): Shape { val s = Shape.sphere(R * 1.15f, 20); val v = s.vertices.copyOf(); for (i in 0 until v.size / 8) { val o = i * 8; val k = 1 + .07f * sin(v[o] * 420) * cos(v[o + 1] * 380 + v[o + 2] * 300); for (a in 0..2) v[o + a] *= k }; return Shape(v, s.indices, s.particles, s.particleRadius) }
    }
}

/** Tosh-qaychi-qog'oz: raqib sizning odatingizni o'rganadi. */
class RockPaperScissors : Game("Tosh-qaychi-qog‘oz", "Musht — tosh, ikki barmoq — qaychi, ochiq kaft — qog‘oz. Sanoq tugaganda ko‘rsating.") {
    override val needWide = .24f
    override val needTall = .30f
    override val camera = look(Vec3(0f, .02f, .0f), Vec3(0f, .0f, -1f))
    override val ground: Float? = null
    override val meshes = mapOf(1 to Shape.sphere(.006f, 16))
    private var my = 0; private var his = 0; private var t = 0f; private var phase = 0; private var mine = -1; private var foe = 0; private var pose = FloatArray(5) { .9f }; private val past = ArrayList<Int>(); private var tick = 0; private var paused = true
    private val rnd = kotlin.random.Random(System.nanoTime())
    init { reset() }
    override fun reset() { my = 0; his = 0; t = 0f; phase = 0; mine = -1; tick = 0; status = "Qo‘lingizni ko‘rsating" }
    private fun predict(): Int { // oxirgi yurishdan keyin odam odatda nima qilgan
        val c = IntArray(3); val last = past.lastOrNull(); for (k in 1 until past.size) if (past[k - 1] == last) c[past[k]]++
        val top = c.indices.maxByOrNull { c[it] }!!; return if (c.sum() >= 2 && rnd.nextFloat() < .62f) (top + 1) % 3 else rnd.nextInt(3)
    }
    /** 0 tosh, 1 qog'oz, 2 qaychi. */
    fun read(c: List<Float>): Int { val open = { i: Int -> c[i] < .38f }; return when { open(1) && open(2) && !open(3) && !open(4) -> 2; open(1) && open(2) && open(3) -> 1; c.drop(1).count { it > .5f } >= 3 -> 0; else -> -1 } }
    override fun step(i: GameInput) {
        val h = i.hands.firstOrNull()?.hand
        when (phase) {
            0 -> { if (h != null) { t += i.dt; if (t > .7f) { phase = 1; t = 0f; tick = 0 } } else t = 0f }
            1 -> {
                t += i.dt; val n = (t / .62f).toInt()
                if (n >= tick) { tick = n + 1; if (n < 3) { play(Sound.TICK); status = listOf("Tosh…", "qaychi…", "qog‘oz!")[n] } else { foe = predict(); phase = 2; t = 0f; mine = -1; play(Sound.CLICK) } }
            }
            2 -> { t += i.dt; h?.let { val r = read(it.curls); if (r >= 0 && t > .16f) mine = r }
                if (t > .42f && (mine >= 0 || t > 1.1f)) {
                    phase = 3; t = 0f
                    if (mine < 0) status = "Qo‘lingiz aniq ko‘rinmadi, qaytadan" else { past += mine; val d = (mine - foe + 3) % 3
                        status = "${N[mine]} va ${N[foe]}: " + when (d) { 0 -> "durang"; 1 -> { my++; play(Sound.WIN); "siz yutdingiz" }; else -> { his++; play(Sound.LOSE); "raqib yutdi" } } } } }
            3 -> { t += i.dt; if (t > 1.7f) { phase = 0; t = 0f } }
        }
        score = "$my : $his"
        val shape = if (phase >= 2) foe else 0; val goal = floatArrayOf(if (shape == 1) .05f else .8f, if (shape == 0) .92f else .04f, if (shape == 0) .95f else .04f, if (shape == 1) .04f else .95f, if (shape == 1) .05f else .95f)
        for (k in 0..4) pose[k] = lerp(pose[k], goal[k], min(1f, i.dt * 20))
        val shake = if (phase == 1) abs(sin(t / .62f * Math.PI.toFloat())) * .05f else 0f
        val at = Pose(Vec3(-.01f, .12f + shake, -.66f), axisZ(rad(180f)) * axisX(rad(38f)) * axisY(rad(0f)))
        ghosts += GhostHand(HandPoser.points(Side.RIGHT, pose.toList(), at), Side.RIGHT, Vec3(.42f, .23f, .14f))
        for (k in 0 until 3) draw(1, Pose(Vec3(-.03f + k * .03f, .20f, -.6f)), if (phase == 1 && k < tick) rgb(.95f, .5f, .1f) else rgb(.12f, .14f, .18f), glow = if (phase == 1 && k < tick) .8f else 0f)
    }
    private companion object { val N = listOf("Tosh", "Qog‘oz", "Qaychi") }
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
    override fun reset() { at = 0; good = 0; bad = 0; status = if (free) "Erkin chalish" else SONGS[song].first; score = "" }
    override fun options() = listOf((if (free) "Kuy o‘rganish" else "Erkin chalish") to { free = !free; reset() }, "Boshqa kuy" to { song = (song + 1) % SONGS.size; free = false; reset() })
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
        // Mualliflik muddati o'tgan mumtoz va xalq kuylari.
        val SONGS = listOf(
            "Quvonch madhiyasi, Betxoven" to listOf(64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 64, 62, 62, 64, 64, 65, 67, 67, 65, 64, 62, 60, 60, 62, 64, 62, 60, 60),
            "Yulduzcha, xalq kuyi" to listOf(60, 60, 67, 67, 69, 69, 67, 65, 65, 64, 64, 62, 62, 60, 67, 67, 65, 65, 64, 64, 62, 67, 67, 65, 65, 64, 64, 62, 60, 60, 67, 67, 69, 69, 67, 65, 65, 64, 64, 62, 62, 60),
            "Yakob aka, xalq kuyi" to listOf(60, 62, 64, 60, 60, 62, 64, 60, 64, 65, 67, 64, 65, 67, 67, 69, 67, 65, 64, 60, 67, 69, 67, 65, 64, 60),
        )
    }
}

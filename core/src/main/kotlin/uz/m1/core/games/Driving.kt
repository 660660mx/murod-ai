package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Avtomobil: haqiqiy tartibda yuriladi — kamar, dvigatel, tormoz, uzatma, qo'l tormozi, gaz.
 * Rul qo'l bilan aylantiriladi; richaglar va tugmalar ushlab yoki masofadan bosib ishlaydi.
 */
class Driving : Game("Mashina haydash", "Tartib: kamar, START, tormoz, D uzatma, qo‘l tormozini tushiring, gaz. Rulni ikki qo‘l bilan ushlab aylantiring.") {
    override val place = Place.ROAD
    override val needWide = .56f
    override val needTall = .56f
    override val ground: Float? = null
    private var head = 0f
    override val camera get() = Pose(EYE, axisY(-head) * axisX(rad(-7f)))
    // ---------- Mashina holati ----------
    var belt = false; private set
    var on = false; private set
    var gear = 'P'; private set
    var hand = true; private set
    var speed = 0f; private set // m/s
    var gas = 0f; var brake = 0f
    var steer = 0f; private set // rul burchagi, radian; musbat — o'ngga
    private var rpm = 0f; private var s = 0f; private var x = LANE; private var turn = 0f // yo'l bo'ylab, yondan, yo'lga nisbatan burchak
    private var signal = 0; private var fines = 0; private var hits = 0; private var note = ""; private var noteAt = 0f; private var t = 0f; private var best = 0f; private var offTime = 0f; private var shake = 0f; private var speedWarn = 0f
    /** Telefon ekranidagi pedallar (qo'lda richag bo'lmasa). */
    var pedalGas = 0f; var pedalBrake = 0f
    override val engine get() = if (on) (.12f + rpm * .8f) else null

    private class Other(var s: Float, val lane: Float, var v: Float, val dir: Int, val c: FloatArray, val truck: Boolean) { var passed = false }
    private val cars = ArrayList<Other>(); private val rnd = kotlin.random.Random(System.nanoTime())
    private class Light(val s: Float, val phase: Float) { var done = false }
    private val lights = ArrayList<Light>()

    private class Grip(val id: Int, val what: Int, var angle: Float, val start: Float, val from: Vec3)
    private val grips = HashMap<Int, Grip>()

    override val meshes = mapOf(
        CUBE to Shape.box(1f, 1f, 1f, .02f), CYL to Shape.cylinder(.5f, 1f, 24), BALL to Shape.sphere(.5f, 20),
        WHEEL to Solids.join(Solids.torus(.075f, .0078f, 56, 14) to Mat4.identity(), Shape.cylinder(.024f, .014f, 28) to Solids.at(0f, 0f, .002f, axisX(rad(90f))),
            *Array(3) { k -> val a = rad(floatArrayOf(0f, 180f, 270f)[k]); Shape.box(.054f, if (k == 2) .016f else .013f, .007f, .002f) to Solids.at(cos(a) * .047f, sin(a) * .047f, 0f, axisZ(a)) }),
        DASH to Solids.join(Shape.box(.62f, .085f, .12f, .022f) to Solids.at(0f, 0f, 0f), Shape.box(.19f, .052f, .07f, .018f) to Solids.at(-.075f, .052f, .015f, axisX(.12f))),
        TREE to Solids.join(Solids.lathe(listOf(.16f to 0f, .10f to .9f, 0f to .9f), 8) to Mat4.identity(), Solids.lathe(listOf(0f to .7f, 1.15f to .75f, .62f to 1.75f, .86f to 1.75f, .40f to 2.7f, .56f to 2.7f, 0f to 3.9f), 10) to Mat4.identity()),
        ROUND to Solids.join(Solids.lathe(listOf(.15f to 0f, .11f to 1.5f, 0f to 1.5f), 8) to Mat4.identity(), Shape.sphere(1.05f, 12) to Solids.at(0f, 2.2f, 0f), Shape.sphere(.75f, 10) to Solids.at(.6f, 1.8f, .2f), Shape.sphere(.7f, 10) to Solids.at(-.55f, 1.9f, -.2f)),
        CAR to Solids.join(Solids.extrude(listOf(-2.1f to .28f, 2.1f to .28f, 2.15f to .62f, 1.95f to .86f, 1.15f to .95f, .55f to 1.40f, -.75f to 1.42f, -1.55f to 1.0f, -2.1f to .92f), 1.7f, .06f) to Solids.at(0f, 0f, 0f, axisY(rad(90f)))),
        GLASS to Solids.extrude(listOf(1.02f to .95f, .52f to 1.36f, -.72f to 1.38f, -1.40f to 1.0f), 1.72f, .05f).let { Solids.join(it to Solids.at(0f, 0f, 0f, axisY(rad(90f)))) },
        TYRES to Solids.join(*Array(4) { k -> Shape.cylinder(.33f, .22f, 18) to Solids.at(if (k % 2 == 0) .78f else -.78f, .33f, if (k < 2) 1.3f else -1.3f, axisZ(rad(90f))) }),
        CONE to Solids.lathe(listOf(0f to 1.6f, .7f to 0f, 0f to 0f), 4),
    )
    init { reset() }
    override fun reset() {
        belt = false; on = false; gear = 'P'; hand = true; speed = 0f; gas = 0f; brake = 0f; steer = 0f; rpm = 0f; s = 0f; x = LANE; turn = 0f; signal = 0; fines = 0; hits = 0; t = 0f; offTime = 0f; grips.clear()
        cars.clear(); lights.clear(); for (k in 1..12) lights += Light(170f * k + 40f * (k % 3), k * 1.7f)
        for (k in 0 until 9) spawn(45f + k * 38f, k % 2 == 0)
        tell("Avval kamarni taqing")
    }
    private fun spawn(at: Float, same: Boolean) { cars += Other(at, if (same) LANE else -LANE, if (same) 7f + rnd.nextFloat() * 5 else 9f + rnd.nextFloat() * 5, if (same) 1 else -1, COLORS[rnd.nextInt(COLORS.size)], rnd.nextInt(5) == 0) }
    private fun tell(m: String) { note = m; noteAt = t }

    /** Yo'lning egriligi (1/m) va balandligi masofa bo'yicha. */
    private fun curve(d: Float) = .010f * sin(d * .011f) * smoothstep(40f, 160f, d) + .006f * sin(d * .0043f + 1.3f) * smoothstep(80f, 300f, d)
    private fun hill(d: Float) = (2.2f * sin(d * .012f) + 1.4f * sin(d * .0071f + .6f)) * smoothstep(60f, 260f, d)
    /** [d] masofadagi yo'l nuqtasi mashinaga nisbatan: joyi, yo'nalishi. */
    private val px = FloatArray(N + 1); private val pz = FloatArray(N + 1); private val pa = FloatArray(N + 1)
    private fun build() {
        // Yo'l markazi mashina ostidan boshlab oldinga yig'iladi.
        var a = -turn; px[0] = -x * cos(a); pz[0] = x * sin(-a); pa[0] = a
        for (k in 0 until N) { a += curve(s + k * STEP) * STEP; px[k + 1] = px[k] + sin(a) * STEP; pz[k + 1] = pz[k] - cos(a) * STEP; pa[k + 1] = a }
    }
    private class P(val at: Vec3, val a: Float)
    private fun road(d: Float, side: Float, up: Float = 0f): P? {
        val f = (d - s) / STEP; if (f < -2.5f || f >= N - 1) return null
        val k = f.toInt().coerceAtLeast(0); val u = f - k; val a = lerp(pa[k], pa[k + 1], u.coerceIn(0f, 1f))
        val cx = if (f < 0) px[0] + sin(pa[0]) * f * STEP else lerp(px[k], px[k + 1], u); val cz = if (f < 0) pz[0] - cos(pa[0]) * f * STEP else lerp(pz[k], pz[k + 1], u)
        return P(Vec3(cx + cos(a) * side, hill(d) - hill(s) - GROUND + up, cz + sin(a) * side), a)
    }
    private fun put(mesh: Int, d: Float, side: Float, up: Float, c: FloatArray, sc: Vec3, yaw: Float = 0f, metal: Float = 0f, rough: Float = .8f, glow: Float = 0f) { road(d, side, up)?.let { draw(mesh, Pose(it.at, axisY(-it.a + yaw)), c, metal, rough, glow, sc) } }

    // ---------- Boshqaruv ----------

    private fun gearAt(g: Char) = Vec3(.125f, -.125f, -.355f + "PRND".indexOf(g) * .017f)
    private val handAt get() = Vec3(.060f, -.155f, -.335f)
    private val throttleAt get() = Vec3(.048f, -.070f, -.405f)
    private fun wheelPose() = Pose(WHEEL_AT, axisX(rad(-24f)) * axisZ(-steer))

    private fun near(p: Pointer, c: Vec3, r: Float) = (p.pos - c).length() < r || (c - p.ray.from).dot(p.ray.dir).let { k -> (p.ray.at(k) - c).length() < r }
    /** Ko'rsatkichning rul tekisligidagi burchagi, rul markazidan uzoqligi. */
    private fun onWheel(p: Pointer): Pair<Float, Float>? {
        val w = Pose(WHEEL_AT, axisX(rad(-24f))).inverse(); val o = w.apply(p.ray.from); val d = w.rot.rotate(p.ray.dir); if (abs(d.z) < .05f) return null
        val q = o + d * (-o.z / d.z); return kotlin.math.atan2(q.y, q.x) to Vec3(q.x, q.y, 0f).length()
    }
    private fun press(p: Pointer, held: Boolean): Boolean {
        val w = onWheel(p)
        when {
            held && w != null && w.second in .050f.. .100f && grips.values.none { it.id == p.id } -> grips[p.id] = Grip(p.id, 1, w.first, steer, p.pos)
            near(p, BELT, .026f) -> { belt = !belt; play(Sound.BELT); tell(if (belt) "Kamar taqildi. START ni bosing" else "Kamar yechildi") }
            near(p, START, .020f) -> { if (!on && gear != 'P') tell("Avval uzatmani P ga qo‘ying") else if (!on && brake < .3f && pedalBrake < .3f && !autoBrake) tell("Tormozni bosib START ni bosing") else { on = !on; play(Sound.GEAR); tell(if (on) "Dvigatel ishladi. Uzatmani D ga qo‘ying" else "Dvigatel o‘chdi") } }
            near(p, gearAt(gear), .026f) || near(p, gearAt('R').let { Vec3(it.x, it.y, it.z + .008f) }, .030f) -> if (held) grips[p.id] = Grip(p.id, 2, 0f, "PRND".indexOf(gear).toFloat(), p.pos) else shift("PRND"[("PRND".indexOf(gear) + 1) % 4].let { if (it == 'R' || it == 'N') 'D' else it })
            near(p, handAt, .026f) -> { hand = !hand; play(Sound.GEAR); tell(if (hand) "Qo‘l tormozi tortildi" else "Qo‘l tormozi tushirildi. Gaz bering") }
            near(p, throttleAt + Vec3(0f, 0f, .02f), .024f) && held -> grips[p.id] = Grip(p.id, 3, 0f, gas - brake, p.pos)
            near(p, STALK_L, .022f) -> { signal = if (signal == 0) -1 else if (signal < 0) 1 else 0; play(Sound.TICK) }
            w != null && w.second < .028f -> { play(Sound.HORN); for (c in cars) if (c.dir > 0 && c.s - s in 0f..30f) c.v += 2.5f }
            else -> return false
        }
        return true
    }
    /** Qo'lda o'ynaganda tormoz pedali START va uzatmada o'zi bosilgan hisoblanadi: oyoq kuzatilmaydi. */
    private var autoBrake = true
    private fun shift(g: Char) {
        if (g == gear) return
        if (!on) { tell("Dvigatel o‘chiq"); return }
        if (speed > 1.2f && (g == 'P' || g == 'R')) { tell("Avval to‘xtang"); return }
        gear = g; play(Sound.GEAR); tell("$g uzatma" + if (g == 'D' && hand) ". Qo‘l tormozini tushiring" else "")
    }

    override fun step(i: GameInput) {
        t += i.dt; head = lerp(head, (i.headYaw * 1.5f).coerceIn(-1.1f, 1.1f).let { if (abs(it) < .18f) 0f else it }, min(1f, i.dt * 5))
        for (p in i.pointers) {
            if (p.clickRay != null) press(Pointer(p.id, p.clickRay.at(.3f), p.clickRay, false, false, false, ZERO, p.rot, p.hand, p.state), false)
            if (p.pressed) press(p, true)
        }
        // Rul: ikkala qo'lning burilishi o'rtachasi.
        var delta = 0f; var n = 0
        for (g in grips.values.toList()) {
            val p = i.pointers.firstOrNull { it.id == g.id }
            if (p == null || !p.down) { grips.remove(g.id); continue }
            when (g.what) {
                1 -> onWheel(p)?.let { w -> var d = g.angle - w.first; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat(); if (abs(d) < 1f) { delta += d; n++ }; g.angle = w.first }
                2 -> { val k = (g.start + (p.pos.z - g.from.z) / .017f + (g.from.y - p.pos.y) / .022f).coerceIn(0f, 3f); shift("PRND"[Math.round(k)]) }
                3 -> { val k = (g.start + (g.from.z - p.pos.z) / .05f + (p.pos.y - g.from.y) / .05f).coerceIn(-1f, 1f); gas = max(0f, k); brake = max(0f, -k) }
            }
        }
        if (n > 0) steer = (steer + delta / n).coerceIn(-7.8f, 7.8f) else steer *= 1 - min(1f, i.dt * min(2.6f, speed * .32f))
        drive(i.dt, max(gas, pedalGas), max(brake, pedalBrake)); traffic(i.dt); world(); cabin()
        if (t - noteAt > 5f && note.isNotEmpty()) note = ""
        status = note.ifEmpty { when { !belt -> "Kamarni taqing"; !on -> "START ni bosing"; gear == 'P' || gear == 'N' -> "Uzatmani D ga qo‘ying"; hand -> "Qo‘l tormozini tushiring"; speed < .5f && gas + pedalGas < .05f -> "Gaz richagini oldinga suring"; else -> "Tezlik chegarasi $LIMIT km/soat" } }
        best = max(best, s)
        score = "${(speed * 3.6f).toInt()} km/soat, ${s.toInt()} m" + if (fines > 0) ", jarima $fines" else ""
    }

    private fun drive(dt: Float, g: Float, b: Float) {
        val dir = if (gear == 'D') 1f else if (gear == 'R') -1f else 0f
        rpm = lerp(rpm, if (!on) 0f else if (dir == 0f) g * .8f else (.12f + abs(speed) / 34f * .6f + g * .3f), min(1f, dt * 4))
        var a = if (on && dir != 0f && !hand) dir * (g * 4.6f + if (abs(speed) < 1.6f && b < .05f) .9f else 0f) else 0f
        if (hand && on && g > .3f && dir != 0f && t - noteAt > 2) tell("Qo‘l tormozi tortilgan!")
        val off = abs(x) > 4.1f
        val resist = .012f * speed * abs(speed) * .12f + speed * (if (off) .55f else .035f); a -= resist
        speed += a * dt
        val stop = (b * 9f + if (hand) 5f else 0f) * dt; speed = if (abs(speed) <= stop) 0f else speed - stop * Math.signum(speed)
        speed = speed.coerceIn(-5f, 44f)
        val yaw = speed / 2.7f * kotlin.math.tan((steer / 13f).coerceIn(-.55f, .55f)) / (1 + abs(speed) * .028f)
        turn += (yaw - curve(s) * speed) * dt
        turn = turn.coerceIn(-1.3f, 1.3f)
        x += sin(turn) * speed * dt; s += cos(turn) * speed * dt
        if (s < 0) s = 0f
        if (abs(x) > 7.5f) { x = x.coerceIn(-7.5f, 7.5f); turn *= .7f; speed *= .93f }
        if (off && speed > 2) { offTime += dt; shake = .004f; if (offTime > 1.5f) { offTime = -6f; fines++; tell("Yo‘ldan chiqdingiz") } } else offTime = max(0f, offTime - dt)
        shake = max(0f, shake - dt * .02f)
        if (speed * 3.6f > LIMIT + 9) { speedWarn += dt; if (speedWarn > 3) { speedWarn = -8f; fines++; tell("Tezlik oshdi: jarima") } } else speedWarn = min(0f, speedWarn + dt)
        if (speed > 3 && !belt && t - noteAt > 4) tell("Kamarni taqing!")
        if (signal != 0 && abs(steer) < .3f && abs(turn) > .25f) signal = 0
    }
    private fun lightState(l: Light) = ((t + l.phase * 3) % 16f).let { if (it < 8) 0 else if (it < 10) 1 else 2 } // yashil, sariq, qizil

    private fun traffic(dt: Float) {
        for (l in lights) if (!l.done && s > l.s) { l.done = true; if (speed > 1) if (lightState(l) == 2) { fines++; play(Sound.LOSE); tell("Qizil chiroqdan o‘tdingiz") } else tell("Yaxshi!") }
        if (lights.none { it.s > s + 100 }) lights += Light((lights.maxOfOrNull { it.s } ?: s) + 190f, rnd.nextFloat() * 5)
        lights.removeAll { it.s < s - 30 }
        for (c in cars) {
            var want = c.v
            if (c.dir > 0) {
                cars.filter { it !== c && it.dir > 0 && it.s > c.s }.minByOrNull { it.s }?.let { if (it.s - c.s < 11) want = min(want, it.v * .8f) }
                lights.firstOrNull { it.s > c.s && it.s - c.s < 16 && lightState(it) != 0 }?.let { want = 0f }
                if (s > c.s && s - c.s < 9 && abs(x - c.lane) < 2) want = min(want, abs(speed))
            }
            c.s += c.dir * want * dt
            if (abs(c.s - s) < (if (c.truck) 5.2f else 4.1f) && abs(c.lane - x) < 1.75f && abs(speed - c.dir * want) > 1f) { hits++; fines += 2; play(Sound.CRASH); speed = if (c.s > s) -1.2f else speed * .4f; c.s += if (c.s > s) 5f else -5f; shake = .03f; tell("To‘qnashuv! Masofa saqlang") }
            if (!c.passed && c.dir > 0 && s > c.s + 6 && speed > 3) { c.passed = true }
        }
        for (c in cars.toList()) if (c.s < s - 45 || c.s > s + 420) { cars -= c; spawn(s + 210f + rnd.nextFloat() * 130, rnd.nextBoolean()) }
    }

    // ---------- Chizish ----------

    private fun world() {
        build()
        val first = Math.floor((s / STEP - 1).toDouble()).toInt()
        for (k in first until first + N) {
            val d = k * STEP; val mid = d + STEP / 2; val p = road(d, 0f) ?: continue; val q = road(d + STEP, 0f) ?: continue
            val v = q.at - p.at; val rot = axisY(-kotlin.math.atan2(v.x, -v.z)) * axisX(kotlin.math.asin((v.y / v.length()).coerceIn(-1f, 1f))); val m = (p.at + q.at) * .5f; val len = v.length() + .25f
            val far = k - first > 22
            draw(CUBE, Pose(m + Vec3(0f, -.10f, 0f), rot), ASPHALT, rough = .9f, scale = Vec3(8.4f, .2f, len))
            if (!far || k % 2 == 0) draw(CUBE, Pose(m + Vec3(0f, -.16f, 0f), rot), GRASS, rough = 1f, scale = Vec3(60f, .2f, if (far) len * 2 else len))
            if (k % 2 == 0) draw(CUBE, Pose(m + Vec3(0f, .004f, 0f), rot), LINE, rough = .7f, scale = Vec3(.13f, .012f, STEP * .62f))
            if (!far) for (e in floatArrayOf(-3.95f, 3.95f)) draw(CUBE, Pose(m + rot.rotate(Vec3(e, .004f, 0f)), rot), LINE, rough = .7f, scale = Vec3(.12f, .012f, len))
            // Manzara joyiga qarab doim bir xil chiqadi.
            val h = (k * 73856093 xor 19349663) ushr 3
            if (k % 2 == 0) { val side = if (h % 2 == 0) 1 else -1; val sz = .9f + h % 7 * .12f; put(if (h % 5 < 3) ROUND else TREE, mid, side * (7.5f + h % 9 * 1.7f), -.15f, if (h % 5 < 3) LEAF[h % 3] else PINE, Vec3(sz, sz, sz), h % 6f) }
            if (k % 9 == 4) { val side = if (h % 2 == 0) -1 else 1; val c = WALLS[h % WALLS.size]; val hh = 2.8f + h % 3; put(CUBE, mid, side * 15f, hh / 2 - .2f, c, Vec3(7f, hh, 8f)); put(CONE, mid, side * 15f, hh - .2f, ROOF, Vec3(7.2f, 1.4f, 8.2f), rad(45f)); for (w in -1..1) put(CUBE, mid + w * 2.3f, side * 11.48f, hh * .5f, WINDOW, Vec3(.1f, 1.1f, 1.2f), glow = .12f, rough = .1f) }
            if (k % 4 == 1 && !far) { put(CYL, mid, 5.3f, 2.4f, POLE, Vec3(.14f, 5.2f, .14f), metal = .6f); put(CUBE, mid, 4.5f, 5.0f, POLE, Vec3(1.7f, .09f, .22f), metal = .6f) }
        }
        for (l in lights) if (l.s - s < N * STEP) {
            val st = lightState(l); put(CYL, l.s, 4.9f, 2.2f, POLE, Vec3(.16f, 4.8f, .16f), metal = .5f); put(CUBE, l.s, 4.3f, 4.2f, rgb(.03f, .03f, .035f), Vec3(.5f, 1.35f, .32f))
            for (c in 0..2) { val lit = (if (st == 0) 2 else if (st == 1) 1 else 0) == c; val col = if (!lit) rgb(.05f, .05f, .05f) else if (c == 0) rgb(.95f, .04f, .02f) else if (c == 1) rgb(.95f, .55f, .02f) else rgb(.03f, .85f, .25f); put(BALL, l.s - .18f, 4.3f, 4.6f - c * .4f, col, Vec3(.32f, .32f, .2f), glow = if (lit) 1.4f else 0f) }
            put(CUBE, l.s - 2f, LANE, .012f, LINE, Vec3(3.6f, .012f, .4f))
        }
        for (c in cars) if (c.s - s > -14) {
            val yaw = if (c.dir > 0) 0f else PI.toFloat(); val near = c.s - s < 90; val sc = if (c.truck) Vec3(1.12f, 1.5f, 1.2f) else ONE3
            put(CAR, c.s, c.lane, 0f, c.c, sc, yaw, .25f, .25f); if (near) { put(GLASS, c.s, c.lane, 0f, rgb(.02f, .03f, .04f), Vec3(sc.x * 1.005f, sc.y, sc.z), yaw, 0f, .06f); put(TYRES, c.s, c.lane, 0f, rgb(.02f, .02f, .022f), sc, yaw)
                for (e in floatArrayOf(-.6f, .6f)) put(CUBE, c.s - 2.16f * (if (c.truck) 1.2f else 1f), c.lane + e, .70f * sc.y, if (c.dir > 0) rgb(.8f, .02f, .02f) else rgb(.9f, .88f, .75f), Vec3(.34f, .14f, .06f), glow = .6f) }
        }
    }

    private fun cabin() {
        val j = if (shake > 0) Vec3(sin(t * 61) * shake, cos(t * 53) * shake, 0f) else ZERO
        fun c(m: Int, p: Vec3, q: Quat, col: FloatArray, sc: Vec3, metal: Float = 0f, rough: Float = .5f, glow: Float = 0f) = draw(m, Pose(p + j, q), col, metal, rough, glow, sc)
        draw(DASH, Pose(Vec3(.02f, -.165f, -.485f) + j, axisX(.10f)), INK, rough = .75f)
        // Ustunlar va tom.
        c(CUBE, Vec3(-.275f, .06f, -.42f), axisZ(-.42f) * axisX(-.3f), INK, Vec3(.026f, .56f, .034f)); c(CUBE, Vec3(.335f, .06f, -.42f), axisZ(.42f) * axisX(-.3f), INK, Vec3(.026f, .56f, .034f)); c(CUBE, Vec3(.02f, .245f, -.36f), axisX(.2f), INK, Vec3(.66f, .03f, .10f)); c(CUBE, Vec3(.02f, .285f, -.16f), axisX(.10f), rgb(.16f, .16f, .165f), Vec3(.80f, .05f, .40f), rough = .95f)
        c(CUBE, Vec3(.02f, -.335f, -.26f), Quat.IDENTITY, rgb(.022f, .022f, .025f), Vec3(1.1f, .04f, .60f), rough = 1f); c(CUBE, Vec3(.02f, -.26f, -.52f), axisX(.25f), rgb(.018f, .018f, .02f), Vec3(1.1f, .20f, .03f), rough = 1f)
        c(CUBE, Vec3(-.315f, -.20f, -.28f), Quat.IDENTITY, INK, Vec3(.03f, .16f, .50f), rough = .7f); c(CUBE, Vec3(.375f, -.20f, -.28f), Quat.IDENTITY, INK, Vec3(.03f, .16f, .50f), rough = .7f); c(CUBE, Vec3(.095f, -.215f, -.31f), Quat.IDENTITY, INK, Vec3(.115f, .10f, .34f), rough = .6f)
        for (k in 0..1) c(CUBE, Vec3(-.095f + k * .055f, -.262f, -.47f), axisX(.7f), rgb(.10f, .10f, .105f), Vec3(if (k == 0) .042f else .026f, .045f, .006f), .6f, .5f)
        c(CUBE, Vec3(.10f, .175f, -.42f), axisY(-.15f), rgb(.02f, .02f, .022f), Vec3(.105f, .030f, .012f), rough = .2f); c(CUBE, Vec3(.10f, .175f, -.413f), axisY(-.15f), rgb(.30f, .40f, .50f), Vec3(.096f, .022f, .002f), .9f, .05f)
        // Asboblar: spidometr va taxometr strelkalari.
        for ((k, v) in listOf(-.105f to (abs(speed) * 3.6f / 160f), -.045f to rpm)) { val o = Vec3(k, -.092f, -.4365f); c(CYL, o, axisX(rad(78f)), rgb(.012f, .014f, .018f), Vec3(.047f, .003f, .047f), rough = .3f)
            for (d in 0..8) { val a = rad(215f - d * 31f); c(CUBE, o + Vec3(cos(a) * .0195f, sin(a) * .0195f, .0030f), axisZ(a), rgb(.7f, .75f, .8f), Vec3(.0042f, .0011f, .0010f), glow = if (on) .5f else 0f) }
            val a = rad(215f - v.coerceIn(0f, 1f) * 248f); c(CUBE, o + Vec3(cos(a) * .009f, sin(a) * .009f, .0042f), axisZ(a), rgb(.95f, .25f, .03f), Vec3(.018f, .0015f, .0012f), glow = if (on) 1f else .1f) }
        for (k in intArrayOf(-1, 1)) if (signal == k && (t * 2.6f).toInt() % 2 == 0) c(CUBE, Vec3(-.075f + k * .012f, -.075f, -.432f), axisZ(rad(45f)), rgb(.05f, .9f, .2f), Vec3(.007f, .007f, .002f), glow = 1.5f)
        c(CUBE, Vec3(-.075f, -.112f, -.431f), Quat.IDENTITY, if (hand) rgb(.9f, .05f, .02f) else rgb(.03f, .03f, .035f), Vec3(.010f, .006f, .002f), glow = if (hand && on) 1f else 0f)
        // Rul.
        val w = wheelPose(); draw(WHEEL, Pose(w.pos + j, w.rot), rgb(.022f, .022f, .026f), rough = .55f, glow = if (grips.values.any { it.what == 1 }) .12f else 0f); c(CYL, WHEEL_AT + Vec3(0f, -.018f, -.040f), axisX(rad(66f)), INK, Vec3(.034f, .075f, .034f))
        c(CYL, STALK_L, axisZ(rad(72f - signal * 14f)), INK, Vec3(.0075f, .055f, .0075f)); c(BALL, STALK_L + Vec3(-.028f, .008f * signal, 0f), Quat.IDENTITY, AMBER, Vec3(.010f, .010f, .010f), glow = .2f)
        // START, kamar.
        c(CYL, START, axisX(rad(82f)), rgb(.25f, .26f, .28f), Vec3(.030f, .006f, .030f), .9f, .3f); c(CYL, START + Vec3(0f, 0f, .003f), axisX(rad(82f)), if (on) rgb(.10f, .75f, .28f) else rgb(.75f, .06f, .03f), Vec3(.023f, .006f, .023f), glow = if (on) .5f else .35f + .25f * sin(t * 4))
        c(CUBE, BELT, axisZ(.2f), if (belt) rgb(.10f, .6f, .25f) else rgb(.80f, .07f, .03f), Vec3(.020f, .026f, .012f), glow = if (belt) .15f else .5f); if (belt) c(CUBE, Vec3(-.095f, -.205f, -.205f), axisZ(-1.05f), rgb(.05f, .05f, .055f), Vec3(.026f, .34f, .003f), rough = .9f)
        // Uzatma.
        c(CUBE, Vec3(.125f, -.163f, -.33f), axisX(.1f), rgb(.05f, .05f, .055f), Vec3(.046f, .014f, .10f), rough = .3f)
        val g = gearAt(gear); c(CYL, g + Vec3(0f, -.018f, 0f), axisX(.1f), rgb(.55f, .57f, .6f), Vec3(.007f, .036f, .007f), 1f, .25f); c(BALL, g, Quat.IDENTITY, INK, Vec3(.023f, .025f, .023f), rough = .35f, glow = if (grips.values.any { it.what == 2 }) .5f else .06f)
        for ((k, ch) in "PRND".withIndex()) c(CUBE, Vec3(.103f, -.154f, gearAt(ch).z), Quat.IDENTITY, if (ch == gear) AMBER else rgb(.25f, .27f, .3f), Vec3(.007f, .002f, if (k == 3) .010f else .006f), glow = if (ch == gear) 1.2f else 0f)
        // Qo'l tormozi va gaz richagi.
        c(CYL, handAt + Vec3(0f, 0f, .015f), axisX(rad(if (hand) 48f else 80f)), rgb(.06f, .06f, .065f), Vec3(.011f, .062f, .011f), rough = .6f); c(BALL, handAt + Vec3(0f, if (hand) .018f else .003f, -.008f), Quat.IDENTITY, if (hand) rgb(.8f, .07f, .03f) else rgb(.2f, .21f, .23f), Vec3(.015f, .015f, .015f), glow = if (hand) .3f else 0f)
        val k = max(gas, pedalGas) - max(brake, pedalBrake); val th = throttleAt + Vec3(0f, k * .014f, .022f - k * .022f); c(CYL, throttleAt + Vec3(0f, -.012f, .012f), axisX(.5f - k * .5f), rgb(.5f, .52f, .55f), Vec3(.006f, .04f, .006f), 1f, .3f); c(CUBE, th, Quat.IDENTITY, if (k >= 0) rgb(.08f, .55f, .22f) else rgb(.80f, .08f, .03f), Vec3(.026f, .014f, .014f), glow = .2f + abs(k) * .4f)
    }
    private companion object {
        const val CUBE = 1; const val CYL = 2; const val BALL = 3; const val WHEEL = 4; const val DASH = 5; const val TREE = 6; const val ROUND = 7; const val CAR = 8; const val GLASS = 9; const val TYRES = 10; const val CONE = 11
        const val N = 38; const val STEP = 5f; const val LANE = 2.05f; const val GROUND = 1.15f; const val LIMIT = 60
        val EYE = Vec3(-.075f, .055f, 0f); val ONE3 = Vec3(1f, 1f, 1f)
        val WHEEL_AT = Vec3(-.075f, -.115f, -.345f); val START = Vec3(.047f, -.108f, -.420f); val BELT = Vec3(.020f, -.190f, -.285f); val STALK_L = Vec3(-.182f, -.075f, -.385f)
        val ASPHALT = rgb(.055f, .058f, .064f); val GRASS = rgb(.085f, .17f, .045f); val LINE = rgb(.72f, .72f, .68f); val POLE = rgb(.30f, .32f, .34f); val PINE = rgb(.03f, .12f, .045f); val ROOF = rgb(.30f, .08f, .045f); val WINDOW = rgb(.10f, .16f, .22f); val INK = rgb(.030f, .032f, .038f); val AMBER = rgb(.95f, .52f, .10f)
        val LEAF = listOf(rgb(.09f, .22f, .04f), rgb(.13f, .25f, .05f), rgb(.16f, .22f, .04f)); val WALLS = listOf(rgb(.62f, .55f, .44f), rgb(.52f, .36f, .26f), rgb(.58f, .60f, .60f)); val COLORS = listOf(rgb(.70f, .72f, .74f), rgb(.45f, .03f, .03f), rgb(.03f, .10f, .35f), rgb(.02f, .02f, .025f), rgb(.75f, .74f, .70f), rgb(.60f, .40f, .03f))
    }
}

object Games {
    val all: List<Pair<String, () -> Game>> = listOf(
        "Shaxmat" to ::Chess, "Shashka" to ::Checkers, "Mashina haydash" to ::Driving, "Kubik-rubik" to ::Rubik, "Beshtosh" to ::FiveStones,
        "Basketbol" to ::Basketball, "Stol tennisi" to ::TableTennis, "Bouling" to ::Bowling, "Tosh-qaychi-qog‘oz" to ::RockPaperScissors, "Pianino" to ::Piano,
    )
    val hints = listOf("Kompyuter yoki do‘st bilan, 3 daraja", "Rus qoidalari, majburiy urish", "Kamar, START, uzatma, rul, svetofor", "Aralashtirish, taymer, o‘zi yechadi", "Otib, terib, ilib oling", "60 soniya, qimirlovchi halqa", "Qo‘lingiz — raketka", "To‘liq 10 raund", "Raqib odatingizni o‘rganadi", "O‘n barmoq, uchta kuy o‘rgatadi")
}

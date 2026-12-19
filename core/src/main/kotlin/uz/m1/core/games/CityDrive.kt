package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tan

/** Shahar modellari: KayKit City Builder Bits (CC0). Bir marta yuklanadi. */
object Garage {
    val NAMES = listOf("car_taxi", "car_police", "car_sedan", "car_hatchback", "building_A", "building_B", "building_C", "building_D", "building_E", "building_F", "building_G", "building_H", "road_straight", "road_junction", "base", "streetlight", "bush", "trafficlight_A")
    const val BASE = 700; const val S = 4.8f
    class Lib(val meshes: Map<Int, Shape>, val textures: Map<Int, ByteArray>)
    @Volatile var lib: Lib? = null; private set
    fun id(name: String) = BASE + NAMES.indexOf(name)
    fun load(read: (String) -> ByteArray): Lib = lib ?: synchronized(this) { lib ?: run {
        val m = HashMap<Int, Shape>(); val t = HashMap<Int, ByteArray>()
        for ((i, n) in NAMES.withIndex()) { val r = Rig(read("city/$n.glb")); val sh = r.model(S)
            // Har model pastki nuqtasi yerga (y = 0) tushiriladi: g'ildiraklar yerga botmaydi.
            var low = Float.MAX_VALUE; for (k in 0 until sh.vertices.size / 8) low = min(low, sh.vertices[k * 8 + 1]); for (k in 0 until sh.vertices.size / 8) sh.vertices[k * 8 + 1] -= low
            m[BASE + i] = sh; r.texture?.let { t[BASE + i] = it } }
        Lib(m, t).also { lib = it } } }
}

/**
 * Shahar haydovchisi: taksida yo'lovchilarni manzilga yetkazasiz. Ko'chalar, binolar, svetofor, yo'l harakati — haqiqiy 3D modellar.
 * Boshqaruv: ekranning chap yarmida barmoqni chapga-o'ngga suring — rul; o'ng yarmiga bosib turing — gaz, pastki o'ng — tormoz/orqaga.
 * Qo'l bilan: qo'lni chapga-o'ngga — rul, chimchilash — gaz, ikkinchi qo'l chimchilasa — tormoz.
 */
class CityDrive(def: GameDef) : StageGame(def) {
    private class Car(var x: Float, var z: Float, var yaw: Float, val model: Int, var v: Float) { var lane = 0; var axisX = true; var dir = 1; var stop = 0f; var hit = 0f }
    override val place get() = Place.CITY
    override val ground: Float? get() = 0f
    override val showRing = false
    override val needWide get() = .62f; override val needTall get() = .62f
    override val meshes: Map<Int, Shape> get() = Kit.meshes + (lib()?.meshes ?: emptyMap())
    override val textures: Map<Int, ByteArray> get() = lib()?.textures ?: emptyMap()
    private fun lib() = Garage.lib ?: ArStrike.loader?.let { Garage.load(it) }
    override val engine: Float? get() = if (state == State.PLAY) (.15f + abs(v) / vmax * .85f) else null

    private val n = 13; private val t = 2f * Garage.S // bir katak (yo'l bo'lagi) ~9,6 m
    private fun road(i: Int, j: Int) = i % 4 == 0 || j % 4 == 0
    private val tiles = Array(n) { IntArray(n) }; private val turns = Array(n) { IntArray(n) }
    private var x = 0f; private var z = 0f; private var yaw = 0f; private var v = 0f; private var steer = 0f; private var damage = 0f; private var roll = 0f
    private val vmax get() = 17f + stage * 2.2f
    private val cars = ArrayList<Car>()
    private var pick: Pair<Int, Int>? = null; private var drop: Pair<Int, Int>? = null; private var riding = false; private var done = 0; private var tripLeft = 0f; private var dwell = 0f; private var flash = 0f
    private var camPos = Vec3(0f, 5f, 8f); private var camLook = ZERO; private var cockpit = false
    private var wheel: Pair<Float, Float>? = null; private var lamp = 0f
    val need get() = intArrayOf(3, 4, 5, 6, 7)[stage]
    val stats get() = "done=$done/$need dmg=${damage.toInt()} v=${(abs(v) * 3.6f).toInt()} at=${cellOf(x, z)} yaw=${"%.2f".format(yaw)} goal=${if (riding) drop else pick} wp=${(if (riding) drop else pick)?.let { cellOf(nextStop(it).x, nextStop(it).z) }}"
    override fun options() = listOf((if (cockpit) "Ko‘rinish: kabina" else "Ko‘rinish: orqadan") to { cockpit = !cockpit })

    private fun center(i: Int, j: Int) = Vec3((i - n / 2) * t, 0f, (j - n / 2) * t)
    private fun cellOf(px: Float, pz: Float) = Pair(Math.round(px / t) + n / 2, Math.round(pz / t) + n / 2)

    override fun build() {
        for (i in 0 until n) for (j in 0 until n) { tiles[i][j] = if (road(i, j)) -1 else rnd.nextInt(8); turns[i][j] = rnd.nextInt(4) }
        x = center(4, 6).x; z = center(4, 6).z; yaw = 0f; v = 0f; damage = 0f; done = 0; riding = false; left = 220f + stage * 40
        cars.clear(); repeat(6 + stage * 3) { spawnCar() }
        newPick(); camPos = Vec3(x, 3.6f, z + 7.5f); camLook = Vec3(x, 1.2f, z - 5f)
        goal = "Yashil halqadagi yo‘lovchini oling"
    }
    private fun roadCells() = (0 until n).flatMap { i -> (0 until n).map { j -> i to j } }.filter { (i, j) -> road(i, j) && !(i % 4 == 0 && j % 4 == 0) && i in 1 until n - 1 && j in 1 until n - 1 }
    private fun newPick() { val c = roadCells().filter { (i, j) -> hypot(center(i, j).x - x, center(i, j).z - z) > 25f }.random(rnd); pick = c; drop = null; riding = false }
    private fun spawnCar() {
        val (i, j) = roadCells().random(rnd); val c = center(i, j); val ax = j % 4 == 0 // x o'qi bo'ylab ko'cha
        val car = Car(c.x, c.z, 0f, Garage.id(listOf("car_sedan", "car_hatchback", "car_police", "car_sedan")[rnd.nextInt(4)]), 7f + rnd.nextFloat() * 3f)
        car.axisX = ax; car.dir = if (rnd.nextBoolean()) 1 else -1; if (hypot(c.x - x, c.z - z) > 12f) cars += car
    }

    override fun play(i: GameInput) {
        val dt = min(i.dt, .05f); flash = max(0f, flash - dt); lamp = (lamp + dt) % 16f
        // --- Kirish: barmoq (chap — rul, o'ng — gaz/tormoz) yoki qo'l ---
        var want = 0f; var gas = 0f
        val touches = i.pointers.filter { it.hand == null && it.down }.mapNotNull { p -> spot(i.view, p.ray.at(1f))?.let { p to it } }
        if (touches.size == 1) { val sp = touches[0].second
            // Bitta barmoq: qayerga bossangiz o'sha tomonga buriladi va gaz beriladi; pastki chiziq — tormoz/orqaga.
            want = (sp.first * 1.5f).coerceIn(-1f, 1f); gas = if (sp.second < -.6f) -1f else 1f; wheel = null }
        else if (touches.size >= 2) for ((p, sp) in touches) {
            // Ikki barmoq: chap yarmida surish — rul, o'ng yarmi — gaz (pastki o'ng — tormoz).
            if (sp.first < 0f) { val w = wheel; if (p.pressed || w == null) wheel = sp else want = ((sp.first - w.first) * 3.2f).coerceIn(-1f, 1f) }
            else gas = if (sp.second < -.45f) -1f else 1f }
        else wheel = null
        if (c.on && i.pointers.any { it.hand != null }) { want = (c.x * 1.4f).coerceIn(-1f, 1f); gas = if (c.act) 1f else 0f; if (i.pointers.count { it.hand != null && it.down } >= 2) gas = -1f }
        steer += (want - steer) * min(1f, dt * 7f)
        // --- Fizika: velosiped modeli, tezlikka qarab rul yumshaydi, sirpanish ---
        val acc = when { gas > 0 -> if (v < 0) 12f else 6.5f * (1f - v / vmax); gas < 0 -> if (v > 0.5f) -12f else -4f; else -> -sign(v) * min(abs(v) / dt, 1.6f) }
        v = (v + acc * dt).coerceIn(-6f, vmax); if (gas == 0f && abs(v) < .15f) v = 0f
        val angle = steer * (.55f - min(.35f, abs(v) / vmax * .35f)); yaw -= v / 2.6f * tan(angle) * dt
        roll += ((-steer * abs(v) / vmax * .06f) - roll) * min(1f, dt * 5)
        var nx = x - sin(yaw) * v * dt; var nz = z - cos(yaw) * v * dt
        // --- To'qnashuv: binolar (yo'l bo'lmagan katak) va chegaralar ---
        // Devorga tegsa: imkon bo'lsa devor bo'ylab sirpanadi (to'liq qotib qolmaydi), aks holda orqaga qaytadi.
        fun solid(px: Float, pz: Float): Boolean { val (ci, cj) = cellOf(px, pz); return ci !in 0 until n || cj !in 0 until n || tiles[ci][cj] >= 0 }
        if (solid(nx, nz)) { val keepX = !solid(nx, z); val keepZ = !solid(x, nz)
            if (keepX || keepZ) { crash(abs(v) * .35f); v *= .7f; if (keepX) nz = z else nx = x } else { crash(abs(v)); v *= -.25f; nx = x; nz = z } }
        for (car in cars) { val d = hypot(car.x - nx, car.z - nz); if (d < 2.6f) {
            // Bir urilish — bir marta shikast (keyingi 1,2 soniya faqat itarib ajratiladi).
            if (car.hit <= 0f) { val imp = abs(v) + car.v * .5f; crash(imp * .6f); v *= -.3f; car.hit = 1.2f; car.stop = 2.5f; car.v = 0f }
            val ux = (nx - car.x) / max(d, .01f); val uz = (nz - car.z) / max(d, .01f); nx = car.x + ux * 2.6f; nz = car.z + uz * 2.6f; if (solid(nx, nz)) { nx = x; nz = z } } }
        x = nx; z = nz
        traffic(dt)
        // --- Topshiriq: yo'lovchi va manzil ---
        val target = if (riding) drop else pick
        if (target != null) { val c = center(target.first, target.second); val d = hypot(c.x - x, c.z - z)
            if (d < 4.5f && abs(v) < 2.5f) { dwell += dt; if (dwell > .8f) { dwell = 0f
                if (!riding) { riding = true; drop = roadCells().filter { (a, b) -> hypot(center(a, b).x - x, center(a, b).z - z) > 30f + stage * 5 }.random(rnd); tripLeft = 35f + hypot(center(drop!!.first, drop!!.second).x - x, center(drop!!.first, drop!!.second).z - z) / (6f + stage); play(Sound.PIN) }
                else { done++; add(100 + max(0, tripLeft.toInt()) * 4 - damage.toInt()); play(Sound.WIN); flash = 1f; if (done >= need) { win(200 + left.toInt() * 2); return }; newPick() } } } else dwell = 0f }
        if (riding) { tripLeft -= dt; if (tripLeft < 0f && tripLeft + dt >= 0f) play(Sound.HORN) }
        if (damage >= 100f) { lose(); return }
        goal = (if (riding) "Manzilga yetkazing: ${max(0, tripLeft.toInt())} s" else "Yo‘lovchini oling (yashil halqa)") + " · $done/$need · ${(abs(v) * 3.6f).toInt()} km/soat · shikast ${damage.toInt()}%"
        // --- Kamera: orqadan silliq kuzatadi yoki kabina ---
        val fwd = Vec3(-sin(yaw), 0f, -cos(yaw))
        val wantPos = if (cockpit) Vec3(x, 1.25f, z) + fwd * .2f else Vec3(x, 3.4f + abs(v) * .04f, z) - fwd * (7.2f + abs(v) * .12f)
        val wantLook = if (cockpit) Vec3(x, 1.15f, z) + fwd * 10f else Vec3(x, 1.2f, z) + fwd * 5f
        camPos += (wantPos - camPos) * min(1f, dt * (if (cockpit) 20f else 4.5f)); camLook += (wantLook - camLook) * min(1f, dt * 8f)
    }
    override val camera get() = look(camPos, camLook)
    private fun crash(imp: Float) { if (imp < 1.5f) return; damage += imp * 1.3f; play(if (imp > 6f) Sound.CRASH else Sound.HIT) }
    override fun timeUp() { if (done >= need) win(200) else lose() }

    /** Yo'l harakati: o'ng bo'lakda yuradi, chorrahada buriladi, oldida mashina yoki qizil chiroq bo'lsa to'xtaydi. */
    private fun traffic(dt: Float) {
        for (car in cars) {
            car.hit = max(0f, car.hit - dt); car.stop -= dt
            val dx = if (car.axisX) car.dir.toFloat() else 0f; val dz = if (car.axisX) 0f else car.dir.toFloat()
            val lane = 1.6f; val (ci, cj) = cellOf(car.x, car.z); val c = center(ci, cj)
            // Bo'lakka tortilish (o'ng tomon)
            if (car.axisX) car.z += ((c.z + lane * car.dir) - car.z) * min(1f, dt * 2f) else car.x += ((c.x - lane * car.dir) - car.x) * min(1f, dt * 2f)
            val ahead = cars.any { o -> o !== car && ((o.x - car.x) * dx + (o.z - car.z) * dz).let { it in 0f..7f } && abs((o.x - car.x) * dz - (o.z - car.z) * dx) < 1.6f } ||
                ((x - car.x) * dx + (z - car.z) * dz).let { it in 0f..9f } && abs((x - car.x) * dz - (z - car.z) * dx) < 1.5f
            val red = isJunctionAhead(car) && redFor(car.axisX)
            val target = if (car.stop > 0 || ahead || red) 0f else 8f + stage
            car.v += ((target - car.v).coerceIn(-14f * dt, 4f * dt))
            car.x += dx * car.v * dt; car.z += dz * car.v * dt
            car.yaw = atan2(-dx, -dz)
            // Chorrahaga kirganda: tasodifiy burilish yoki to'g'ri
            val (ni, nj) = cellOf(car.x, car.z)
            if (ni % 4 == 0 && nj % 4 == 0 && hypot(center(ni, nj).x - car.x, center(ni, nj).z - car.z) < .6f) { when (rnd.nextInt(3)) { 0 -> { car.axisX = !car.axisX; car.dir = if (rnd.nextBoolean()) 1 else -1 } } }
            if (ni !in 1 until n - 1 || nj !in 1 until n - 1) { car.dir = -car.dir }
        }
    }
    private fun isJunctionAhead(car: Car): Boolean { val (ci, cj) = cellOf(car.x + (if (car.axisX) car.dir * t * .6f else 0f), car.z + (if (car.axisX) 0f else car.dir * t * .6f)); val (ai, aj) = cellOf(car.x, car.z); return ci % 4 == 0 && cj % 4 == 0 && !(ai % 4 == 0 && aj % 4 == 0) }
    private fun redFor(axisX: Boolean) = if (axisX) lamp < 7f else lamp in 8f..15f

    /** Yo'l kataklari bo'ylab eng qisqa yo'l (BFS): keyingi borish kerak bo'lgan katak markazi. Navigatsiya strelkasi va avtopilot uchun. */
    fun nextStop(goal: Pair<Int, Int>): Vec3 {
        val start = cellOf(x, z); if (start == goal) return center(goal.first, goal.second)
        val prev = HashMap<Pair<Int, Int>, Pair<Int, Int>>(); val q = ArrayDeque<Pair<Int, Int>>(); q += start; prev[start] = start
        while (q.isNotEmpty()) { val c = q.removeFirst(); if (c == goal) break
            for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val nb = (c.first + dx) to (c.second + dz); if (nb.first !in 0 until n || nb.second !in 0 until n || nb in prev || !road(nb.first, nb.second)) continue; prev[nb] = c; q += nb } }
        if (goal !in prev) return center(goal.first, goal.second)
        var c = goal; while (prev[c] != start && prev[c] != c) c = prev[c]!!
        return center(c.first, c.second)
    }
    private var stuck = 0f; private var backT = 0f
    override fun pilot(v0: View3): Pilot? {
        val target = (if (riding) drop else pick) ?: return Pilot(0f, 0f)
        // Qotib qolsa: bir soniya orqaga.
        if (backT > 0f) { backT -= 1 / 60f; return Pilot(0f, -.8f, true) }
        if (abs(v) < .4f) stuck += 1 / 60f else stuck = 0f
        if (stuck > 1.4f) { stuck = 0f; backT = 1.1f }
        val w0 = nextStop(target); val c = center(target.first, target.second); val dist = hypot(c.x - x, c.z - z)
        // O'ng bo'lakda yurish: yo'nalishga nisbatan 1,6 m o'ngga.
        val hx = w0.x - x; val hz = w0.z - z; val hl = max(hypot(hx, hz), .01f); val wp = if (dist < 10f) w0 else Vec3(w0.x - hz / hl * 1.6f, 0f, w0.z + hx / hl * 1.6f)
        val want = atan2(-(wp.x - x), -(wp.z - z)); var d = want - yaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat()
        val slow = abs(d) > .3f && v > 4f || dist < 9f && v > 1.5f
        val stay = dist < 3.5f && abs(v) < 1.5f
        // Oldida mashina bo'lsa — masofa saqlab kutadi (xuddi haqiqiy haydovchidek).
        val fx = -sin(yaw); val fz = -cos(yaw)
        val blocked = cars.any { o -> val ax = o.x - x; val az = o.z - z; val ahead = ax * fx + az * fz; val same = (-sin(o.yaw)) * fx + (-cos(o.yaw)) * fz > .3f || o.v < .5f; same && ahead in 0f..(6f + v * .6f) && abs(ax * fz - az * fx) < 1.5f }
        if (blocked && !stay) return Pilot(0f, -.8f, v > .3f)
        return when { stay -> Pilot(0f, 0f, false); slow -> Pilot((-d * 2f).coerceIn(-.4f, .4f), -.8f, true); else -> Pilot((-d * 2f).coerceIn(-1f, 1f), 0f, true) }
    }

    override fun paint(i: GameInput) {
        val lib = lib(); val R = Garage.S
        val (pi, pj) = cellOf(x, z)
        for (a in max(0, pi - 6)..min(n - 1, pi + 6)) for (b in max(0, pj - 6)..min(n - 1, pj + 6)) {
            val c = center(a, b)
            if (road(a, b)) {
                val jn = a % 4 == 0 && b % 4 == 0
                if (lib != null) put(Garage.id(if (jn) "road_junction" else "road_straight"), c, WHITE, Vec3(1f, 1f, 1f), axisY(if (b % 4 == 0 && !jn) PI.toFloat() / 2 else 0f), rough = .9f)
                else box(c + Vec3(0f, -.05f, 0f), Vec3(t, .1f, t), DARK, Quat.IDENTITY, rough = .9f)
                if (jn && (a + b) % 8 == 0 && lib != null) for (k in 0..1) { val s = if (k == 0) 1 else -1; put(Garage.id("trafficlight_A"), c + Vec3(s * t * .42f, 0f, s * t * .42f), WHITE, Vec3(1f, 1f, 1f), axisY(k * PI.toFloat()), rough = .6f)
                    ball(c + Vec3(s * t * .42f, 3.2f, s * t * .42f), .25f, if (redFor(k == 0)) RED else GREEN, glow = 4f) }
                if (!jn && (a * 7 + b * 3) % 5 == 0 && lib != null) put(Garage.id("streetlight"), c + (if (b % 4 == 0) Vec3(0f, 0f, t * .46f) else Vec3(t * .46f, 0f, 0f)), WHITE, Vec3(1f, 1f, 1f), axisY(if (b % 4 == 0) 0f else PI.toFloat() / 2), rough = .5f)
            } else {
                val k = tiles[a][b]; val rot = axisY(turns[a][b] * PI.toFloat() / 2)
                if (lib != null) put(Garage.id("building_${"ABCDEFGH"[k]}"), c, WHITE, Vec3(1f, 1f, 1f), rot, rough = .8f)
                else box(c + Vec3(0f, 5f, 0f), Vec3(t * .9f, 10f, t * .9f), rgb(.5f, .5f, .55f), Quat.IDENTITY)
            }
        }
        // Mashinalar
        for (car in cars) { if (abs(car.x - x) > t * 6 || abs(car.z - z) > t * 6) continue
            if (lib != null) put(car.model, Vec3(car.x, 0f, car.z), if (car.hit > 0) rgb(1.4f, .9f, .9f) else WHITE, Vec3(1f, 1f, 1f), axisY(car.yaw), metal = .3f, rough = .35f)
            else box(Vec3(car.x, .7f, car.z), Vec3(1.9f, 1.4f, 4.4f), BLUE, axisY(car.yaw)) }
        if (lib != null) put(Garage.id("car_taxi"), Vec3(x, 0f, z), WHITE, Vec3(1f, 1f, 1f), axisY(yaw) * axisZ(roll), metal = .35f, rough = .3f)
        // Topshiriq halqasi va yo'nalish strelkasi
        val target = if (riding) drop else pick
        target?.let { (a, b) -> val c = center(a, b); val col = if (riding) GOLD else GREEN
            put(Kit.RING, c + Vec3(0f, .1f, 0f), col, Vec3(9f, 9f, 1.5f), FLAT, glow = 3f + sin(time * 5) * 1f)
            for (k in 0..5) box(c + Vec3(0f, k * 3f + 1.5f, 0f), Vec3(.3f, 2.4f, .3f), col, Quat.IDENTITY, glow = 2f * (1 - k / 6f))
            if (!riding) person(c + Vec3(1.5f, 0f, 1.5f), time, Look(ORANGE, BLUE, DARK, DARK), Act.WIN, time)
            val wp = nextStop(a to b); val dir = atan2(wp.x - x, wp.z - z); put(Kit.CONE, Vec3(x, 3.2f, z) + Vec3(sin(dir), 0f, cos(dir)) * 1.2f, col, Vec3(.6f, 1.2f, .6f), axisY(dir) * axisX(PI.toFloat() / 2), glow = 2.5f) }
        if (flash > 0) text("Yetkazildi!", camera.apply(Vec3(0f, .3f, -2f)), .25f, GOLD, camera.rot, 2f)
    }
}

package uz.m1.v5.kernel.car

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Yo'l qoplamasi: ishqalanish koeffitsienti. */
enum class Surface(val mu: Float) { DRY(1.0f), WET(0.72f), SNOW(0.38f), GRASS(0.55f) }

/**
 * Mashina fizikasi (R-402): velosiped modeli, shina sirpanish burchagi va to'yinishi (driftga yo'l qo'yadi),
 * dvigatel quvvati va avtomat uzatmalar, havo va g'ildirak qarshiligi, qo'l tormozi.
 * Koordinata: x sharq, z janub (+Z), yaw = 0 shimolga (−Z), soat strelkasi bo'yicha musbat.
 */
class CarPhysics {
    // Parametrlar (o'rta sedan)
    var mass = 1350f
    val a = 1.15f; val b = 1.45f   // og'irlik markazidan old/orqa o'qqacha
    val inertia = 2300f
    val cf = 85000f; val cr = 95000f
    var power = 115_000f
    val maxTorqueForce = 7600f
    val dragK = 0.43f
    val rollK = 13f
    val brakeForce = 13500f
    val maxSteer = 0.6f
    val length = 4.5f; val width = 1.8f
    val gears = floatArrayOf(3.5f, 2.1f, 1.45f, 1.1f, 0.88f, 0.72f)
    val finalDrive = 3.9f
    val wheelR = 0.31f

    // Holat
    var x = 0f; var z = 0f; var yaw = 0f
    var vx = 0f     // oldinga, m/s
    var vy = 0f     // o'ngga (lateral), m/s
    var r = 0f      // burilish tezligi, rad/s (soat bo'yicha +)
    var steer = 0f  // haqiqiy rul burchagi
    var gear = 1; var rpm = 900f
    var reverse = false
    var surface = Surface.DRY
    var skid = 0f   // 0..1 sirpanish (ovoz, iz)
    var wheelSpin = 0f

    val speed get() = hypot(vx, vy)
    val kmh get() = speed * 3.6f
    val fwdX get() = sin(yaw); val fwdZ get() = -cos(yaw)
    val rightX get() = cos(yaw); val rightZ get() = sin(yaw)
    val velX get() = fwdX * vx + rightX * vy
    val velZ get() = fwdZ * vx + rightZ * vy

    fun place(px: Float, pz: Float, h: Float) { x = px; z = pz; yaw = h; vx = 0f; vy = 0f; r = 0f; gear = 1; reverse = false }

    /**
     * [throttle], [brake] 0..1, [steerIn] −1 (chap) .. 1 (o'ng), [handbrake].
     * To'xtab turganda tormoz bosib turilsa — orqaga yuradi.
     */
    fun step(dt: Float, throttle: Float, brake: Float, steerIn: Float, handbrake: Boolean) {
        val n = max(1, (dt / 0.004f).toInt())
        val h = dt / n
        repeat(n) { sub(h, throttle.coerceIn(0f, 1f), brake.coerceIn(0f, 1f), steerIn.coerceIn(-1f, 1f), handbrake) }
    }

    private fun sub(dt: Float, thrIn: Float, brkIn: Float, steerIn: Float, hb: Boolean) {
        val mu = surface.mu
        val g = 9.81f
        // Orqaga yurish: to'xtagan, gaz yo'q, tormoz bosilgan.
        if (abs(vx) < 0.5f && brkIn > 0.3f && thrIn < 0.05f) reverse = true
        if (reverse && thrIn > 0.05f && vx > -0.5f) reverse = false
        val throttle = if (reverse) brkIn else thrIn
        val brake = if (reverse) thrIn else brkIn
        // Rul: tezlikda kamroq burish (barqarorlik), silliq o'zgarish.
        val sp = abs(vx)
        val lim = maxSteer / (1f + sp * sp / 600f)
        val target = steerIn * lim
        val rate = 2.6f * dt
        steer += (target - steer).coerceIn(-rate, rate)

        // Dvigatel va uzatma
        val dir = if (reverse) -1f else 1f
        val wheelRpm = abs(vx) / wheelR * 60f / (2 * PI.toFloat())
        if (!reverse) {
            val up = gear < gears.size && wheelRpm * gears[gear - 1] * finalDrive > 5600f
            val down = gear > 1 && wheelRpm * gears[gear - 1] * finalDrive < 2100f
            if (up) gear++ else if (down) gear--
        } else gear = 1
        val ratio = gears[gear - 1] * finalDrive
        rpm = (wheelRpm * ratio).coerceIn(850f, 6800f).let { if (throttle > 0.05f && abs(vx) < 3f) max(it, 1800f + throttle * 2200f) else it }
        var drive = throttle * min(maxTorqueForce * ratio / (gears[0] * finalDrive), power / max(abs(vx), 2f))
        if (reverse) drive = min(drive, 3500f)
        // G'ildirak kuchi tortish chegarasidan oshsa — g'ildirak aylanib ketadi.
        val rearLoad = mass * g * a / (a + b)
        val maxTraction = mu * rearLoad * 1.1f
        wheelSpin = if (drive > maxTraction) min(1f, (drive - maxTraction) / maxTraction) else 0f
        drive = min(drive, maxTraction)

        // Shina sirpanish burchaklari
        val vxs = if (abs(vx) < 0.5f) 0.5f * sign(vx).let { if (it == 0f) 1f else it } else vx
        val alphaF = atan((vy + a * r) / abs(vxs)) - steer * sign(vxs)
        val alphaR = atan((vy - b * r) / abs(vxs))
        val fzF = mass * g * b / (a + b); val fzR = mass * g * a / (a + b)
        val rearGrip = if (hb) 0.35f else 1f
        // To'yinish: chiziqli → mu·Fz (tanh)
        val fyF = -mu * fzF * tanh(cf * alphaF / (mu * fzF))
        val fyR = -mu * fzR * rearGrip * tanh(cr * alphaR / (mu * fzR * rearGrip)) * sqrt(max(0f, 1f - (drive / max(maxTraction, 1f)).let { it * it } * 0.5f))
        skid = ((abs(alphaR) - 0.12f) * 3f).coerceIn(0f, 1f).let { if (hb && sp > 3f) max(it, 0.6f) else it }

        // Bo'ylama kuchlar
        val v = vx
        var fx = drive * dir
        fx -= dragK * v * abs(v) + rollK * v
        val brk = (brake * brakeForce + if (hb) 4000f else 0f).coerceAtMost(mu * mass * g)
        if (abs(v) > 0.05f) fx -= brk * sign(v) else if (brake > 0f || hb) { if (!reverse || throttle == 0f) { vx = 0f; fx = drive * dir.coerceAtMost(0f) } }

        // Harakat tenglamalari (tana koordinatasida)
        val ax = fx / mass - fyF * sin(steer) / mass + vy * r
        val ay = (fyF * cos(steer) + fyR) / mass - vx * r
        val rr = (a * fyF * cos(steer) - b * fyR) / inertia
        vx += ax * dt; vy += ay * dt; r += rr * dt
        // Past tezlikda kinematik model (beqarorlikni oldini olish).
        if (abs(vx) < 1.5f) {
            val k = (1.5f - abs(vx)) / 1.5f
            val rKin = vx * kotlin.math.tan(steer) / (a + b)
            r += (rKin - r) * k; vy *= 1f - k * 0.5f
        }
        // Burchak va pozitsiya
        yaw += r * dt
        if (yaw > PI) yaw -= (2 * PI).toFloat(); if (yaw < -PI) yaw += (2 * PI).toFloat()
        x += velX * dt; z += velZ * dt
    }

    /** Mashina to'rtburchagining burchaklari (dunyo). */
    fun corners(out: FloatArray) {
        val hl = length / 2; val hw = width / 2
        var i = 0
        for ((l, w) in listOf(hl to -hw, hl to hw, -hl to hw, -hl to -hw)) {
            out[i++] = x + fwdX * l + rightX * w; out[i++] = z + fwdZ * l + rightZ * w
        }
    }

    /** To'siqdan itarish: [nx],[nz] — tashqi normal, [depth] — kirib ketish. Qaytaradi zarba kuchi (m/s). */
    fun pushOut(nx: Float, nz: Float, depth: Float, restitution: Float = 0.25f): Float {
        x += nx * depth; z += nz * depth
        val wvx = velX; val wvz = velZ
        val vn = wvx * nx + wvz * nz
        if (vn >= 0f) return 0f
        val nvx = wvx - (1 + restitution) * vn * nx; val nvz = wvz - (1 + restitution) * vn * nz
        // Yon ishqalanish: urilganda tezlik pasayadi.
        val k = 0.85f
        vx = (nvx * fwdX + nvz * fwdZ) * k
        vy = (nvx * rightX + nvz * rightZ) * k
        r *= 0.5f
        return -vn
    }
}

/** Binolar bilan to'qnashuv: mashina to'rtburchagi ↔ ko'pburchaklar (SAT, eng kichik kirish). */
object CarCollision {
    private val cs = FloatArray(8)
    private val near = HashSet<Int>()

    /** Qaytaradi eng kuchli zarba (m/s), to'qnashuv bo'lmasa 0. */
    fun resolve(car: CarPhysics, city: CityData): Float {
        var hit = 0f
        repeat(2) {
            near.clear()
            val rad = car.length
            city.buildingsIn(car.x - rad, car.z - rad, car.x + rad, car.z + rad, near)
            for (i in near) {
                val b = city.buildings[i]
                car.corners(cs)
                val res = sat(cs, b.xs, b.zs) ?: continue
                hit = max(hit, car.pushOut(res[0], res[1], res[2] + 0.01f))
            }
        }
        return hit
    }

    /** Ikki qavariq bo'lmagan ham bo'lishi mumkin bo'lgan ko'pburchak: bino qirralari va mashina o'qlari bo'yicha SAT (qavariq qobiq taxmini). */
    fun sat(car: FloatArray, bx: FloatArray, bz: FloatArray): FloatArray? {
        var bestD = Float.MAX_VALUE; var bnx = 0f; var bnz = 0f
        val n = bx.size
        fun test(ax: Float, az: Float): Boolean {
            val l = hypot(ax, az); if (l < 1e-6f) return true
            val nx = ax / l; val nz = az / l
            var cMin = Float.MAX_VALUE; var cMax = -Float.MAX_VALUE
            for (k in 0 until 4) { val p = car[k * 2] * nx + car[k * 2 + 1] * nz; cMin = min(cMin, p); cMax = max(cMax, p) }
            var bMin = Float.MAX_VALUE; var bMax = -Float.MAX_VALUE
            for (k in 0 until n) { val p = bx[k] * nx + bz[k] * nz; bMin = min(bMin, p); bMax = max(bMax, p) }
            if (cMax <= bMin || bMax <= cMin) return false
            // Mashinani bino tashqarisiga chiqaradigan yo'nalish
            val d1 = bMax - cMin; val d2 = cMax - bMin
            if (d1 < bestD) { bestD = d1; bnx = nx; bnz = nz }
            if (d2 < bestD) { bestD = d2; bnx = -nx; bnz = -nz }
            return true
        }
        for (k in 0 until n) { val j = (k + 1) % n; if (!test(-(bz[j] - bz[k]), bx[j] - bx[k])) return null }
        for (k in 0 until 2) { val j = k + 1; if (!test(-(car[j * 2 + 1] - car[k * 2 + 1]), car[j * 2] - car[k * 2])) return null }
        // Qavariq bo'lmagan bino uchun: mashina burchaklaridan biri haqiqatan ichkarida bo'lmasa va bino nuqtasi ham mashina ichida bo'lmasa — to'qnashuv yo'q.
        var anyIn = false
        for (k in 0 until 4) if (pip(car[k * 2], car[k * 2 + 1], bx, bz)) { anyIn = true; break }
        if (!anyIn) for (k in 0 until n) if (pip(bx[k], bz[k], car.copyOfRange(0, 8).let { c -> FloatArray(4) { c[it * 2] } }, car.copyOfRange(0, 8).let { c -> FloatArray(4) { c[it * 2 + 1] } })) { anyIn = true; break }
        if (!anyIn) return null
        return floatArrayOf(bnx, bnz, bestD)
    }

    private fun pip(x: Float, z: Float, xs: FloatArray, zs: FloatArray): Boolean {
        var inside = false; var j = xs.size - 1
        for (i in xs.indices) {
            if ((zs[i] > z) != (zs[j] > z) && x < (xs[j] - xs[i]) * (z - zs[i]) / (zs[j] - zs[i]) + xs[i]) inside = !inside
            j = i
        }
        return inside
    }
}

/** Shahar transporti: yo'l grafi bo'ylab o'ng tomonda yuradi, oldidagini kuzatib masofa saqlaydi. */
class Traffic(val city: CityData, private val rnd: kotlin.random.Random = kotlin.random.Random.Default) {
    class Car(var edge: Int, var fwd: Boolean, var s: Float, val color: Int, val id: Int) {
        var speed = 0f; var x = 0f; var z = 0f; var yaw = 0f
        var target = 10f
        var braking = false
    }
    val cars = ArrayList<Car>()
    var maxCars = 40
    var spawnMin = 120f; var spawnMax = 420f; var despawn = 520f
    private var nextId = 0
    private val g get() = city.graph
    private val palette = intArrayOf(0xFFFFFFFF.toInt(), 0xFF1A1A1A.toInt(), 0xFFB0B5BA.toInt(), 0xFF1F4E9A.toInt(), 0xFF8E1B1B.toInt(), 0xFFEEDC82.toInt(), 0xFF3C6E47.toInt(), 0xFF6B6F75.toInt())

    private fun edgeOk(e: RoadGraph.Edge) = city.roads[e.road].kind <= RoadKind.LIVING && e.length > 8f

    fun update(dt: Float, px: Float, pz: Float, playerX: Float, playerZ: Float) {
        // Uzoqdagilarni olib tashlash, yangilarini qo'shish
        cars.removeAll { hypot(it.x - px, it.z - pz) > despawn }
        var tries = 0
        while (cars.size < maxCars && tries++ < 30) spawn(px, pz)
        for (c in cars) step(c, dt, playerX, playerZ)
    }

    private fun spawn(px: Float, pz: Float) {
        val e = g.edges.getOrNull(rnd.nextInt(max(1, g.edges.size))) ?: return
        if (!edgeOk(e)) return
        val m = e.xs.size / 2
        val d = hypot(e.xs[m] - px, e.zs[m] - pz)
        if (d < spawnMin || d > spawnMax) return
        val c = Car(e.id, rnd.nextBoolean(), e.length * rnd.nextFloat(), palette[rnd.nextInt(palette.size)], nextId++)
        if (cars.any { it.edge == c.edge && it.fwd == c.fwd && abs(it.s - c.s) < 12f }) return
        c.speed = RoadKind.SPEED[city.roads[e.road].kind] * 0.7f
        place(c)
        cars += c
    }

    private fun place(c: Car) {
        val e = g.edges[c.edge]
        val s = if (c.fwd) c.s else e.length - c.s
        var acc = 0f
        for (i in 0 until e.xs.size - 1) {
            val l = hypot(e.xs[i + 1] - e.xs[i], e.zs[i + 1] - e.zs[i])
            if (acc + l >= s || i == e.xs.size - 2) {
                val t = if (l < 1e-4f) 0f else ((s - acc) / l).coerceIn(0f, 1f)
                val x = e.xs[i] + (e.xs[i + 1] - e.xs[i]) * t; val z = e.zs[i] + (e.zs[i + 1] - e.zs[i]) * t
                var hx = e.xs[i + 1] - e.xs[i]; var hz = e.zs[i + 1] - e.zs[i]
                if (!c.fwd) { hx = -hx; hz = -hz }
                val hl = max(hypot(hx, hz), 1e-4f)
                // O'ng bo'lak: yo'l kengligining chorak qismi o'ngga
                val off = city.roads[e.road].width * 0.25f
                val rx = -hz / hl; val rz = hx / hl
                c.x = x + rx * off; c.z = z + rz * off
                c.yaw = atan2(hx, -hz)
                return
            }
            acc += l
        }
    }

    private fun step(c: Car, dt: Float, playerX: Float, playerZ: Float) {
        val e = g.edges[c.edge]
        val kind = city.roads[e.road].kind
        c.target = RoadKind.SPEED[kind]
        // Oldidagi mashina (shu qirrada, shu yo'nalishda)
        var gap = Float.MAX_VALUE
        for (o in cars) if (o !== c && o.edge == c.edge && o.fwd == c.fwd && o.s > c.s) gap = min(gap, o.s - c.s)
        // O'yinchi mashinasi oldinda bo'lsa
        val fx = sin(c.yaw); val fz = -cos(c.yaw)
        val dx = playerX - c.x; val dz = playerZ - c.z
        val ahead = dx * fx + dz * fz; val side = abs(dx * fz - dz * fx)
        if (ahead > 0f && side < 2.2f) gap = min(gap, ahead)
        // Chorrahaga yaqinlashganda sekinlash
        val left = e.length - c.s
        if (left < 15f) c.target = min(c.target, 5f + left * 0.5f)
        val safe = 6f + c.speed * 1.2f
        c.braking = gap < safe
        val want = if (gap < safe) max(0f, (gap - 5f) / safe * c.target) else c.target
        val acc = if (want > c.speed) 2.2f else -6.5f
        c.speed = (c.speed + acc * dt).let { if (acc > 0) min(it, want) else max(it, want) }.coerceAtLeast(0f)
        c.s += c.speed * dt
        if (c.s >= e.length) {
            // Keyingi qirra: orqaga qaytmasdan, tasodifiy
            val node = if (c.fwd) e.b else e.a
            val opts = g.adj[node].filter { it != e.id && edgeOk(g.edges[it]) }
            if (opts.isEmpty()) { c.fwd = !c.fwd; c.s = 0f } else {
                val ne = g.edges[opts[rnd.nextInt(opts.size)]]
                val nf = ne.a == node
                // Yangi qirra boshi band bo'lsa — kutadi.
                if (cars.any { it !== c && it.edge == ne.id && it.fwd == nf && it.s < 7f }) { c.s = e.length; c.speed = 0f }
                else { c.edge = ne.id; c.fwd = nf; c.s = c.s - e.length }
            }
        }
        place(c)
    }
}

/** Sutka vaqti va ob-havo (R-402). */
class Environment {
    enum class Weather(val label: String) { CLEAR("Ochiq"), CLOUDY("Bulutli"), RAIN("Yomg'ir"), FOG("Tuman"), SNOW("Qor") }
    var hour = 14f
    var dayOfYear = 172
    var weather = Weather.CLEAR

    /** Quyosh balandligi (radian) Toshkent kengligida (41.3°), taxminiy astronomik formula. */
    fun sunElevation(): Float {
        val lat = Math.toRadians(41.31)
        val decl = Math.toRadians(23.44 * sin(2 * PI * (284 + dayOfYear) / 365.0))
        val ha = Math.toRadians(15.0 * (hour - 12.5)) // mahalliy quyosh vaqti ≈ soat − 0.5
        val s = sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(ha)
        return kotlin.math.asin(s).toFloat()
    }

    /** Quyosh yo'nalishi (dunyo, birlik vektor x, y, z). */
    fun sunDir(): FloatArray {
        val el = sunElevation()
        val az = ((hour - 6f) / 12f * PI).toFloat() // ertalab sharq (+X), tushda janub (+Z), kechqurun g'arb
        val c = cos(el)
        return floatArrayOf(cos(az) * c, sin(el), sin(az) * c)
    }

    /** Kunduzgi yorug'lik 0..1 (shom va tong silliq). */
    fun daylight(): Float = ((sunElevation() + 0.1f) / 0.35f).coerceIn(0f, 1f) * when (weather) { Weather.CLEAR -> 1f; Weather.CLOUDY -> 0.75f; Weather.RAIN -> 0.55f; Weather.FOG -> 0.65f; Weather.SNOW -> 0.8f }

    val streetLights get() = sunElevation() < 0.08f || weather == Weather.FOG && sunElevation() < 0.2f
    val surface get() = when (weather) { Weather.RAIN -> Surface.WET; Weather.SNOW -> Surface.SNOW; else -> Surface.DRY }
    /** Tuman zichligi (exp²), 1/m. */
    val fog get() = when (weather) { Weather.FOG -> 0.012f; Weather.RAIN -> 0.0042f; Weather.SNOW -> 0.0055f; Weather.CLOUDY -> 0.0022f; else -> 0.0013f }
    val wetness get() = when (weather) { Weather.RAIN -> 1f; Weather.SNOW -> 0.3f; else -> 0f }

    /** Osmon ranglari: (zenit, ufq) RGB 0..1. */
    fun skyColors(): Pair<FloatArray, FloatArray> {
        val d = daylight(); val el = sunElevation()
        val dusk = (1f - abs(el - 0.05f) / 0.2f).coerceIn(0f, 1f) * if (weather == Weather.CLEAR || weather == Weather.CLOUDY) 1f else 0.4f
        val grey = weather != Weather.CLEAR
        val zen = if (grey) floatArrayOf(0.45f, 0.5f, 0.56f) else floatArrayOf(0.22f, 0.45f, 0.85f)
        val hor = if (grey) floatArrayOf(0.62f, 0.65f, 0.68f) else floatArrayOf(0.7f, 0.82f, 0.95f)
        val night = floatArrayOf(0.015f, 0.025f, 0.06f); val nightH = floatArrayOf(0.05f, 0.06f, 0.1f)
        fun mix(a: FloatArray, b: FloatArray, t: Float) = FloatArray(3) { a[it] + (b[it] - a[it]) * t }
        val z = mix(night, zen, d); var hh = mix(nightH, hor, d)
        hh = mix(hh, floatArrayOf(0.98f, 0.55f, 0.3f), dusk * 0.7f)
        return z to hh
    }
}

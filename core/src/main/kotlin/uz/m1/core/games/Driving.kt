package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Elektromobil. Boshqaruv ataylab sodda: ikkala qo'l rul ushlagandek tutilsa, mashina o'zi yuradi va qo'llar
 * burilishi bilan buriladi; ikkala kaft ochilsa, tormoz. Uzatma, tezlik, avtopilot va klip — salondagi ekranda.
 * Uchta oyna haqiqiy orqa ko'rinishni ko'rsatadi: o'sha yo'l va mashinalar orqaga qaragan kameradan chiziladi.
 */
class Driving(seed: Long = System.nanoTime()): Game("Mashina haydash", "Ikkala qo‘lingizni rul ushlagandek tuting: mashina yuradi. Qo‘llarni rul kabi buring. To‘xtash uchun ikkala kaftni oching.") {
    override val place = Place.ROAD
    override val ground: Float? = null
    override val handScale = .66f
    override val showRing = false
    private var tall = false
    override val needWide get() = if (tall) .59f else .50f
    override val needTall get() = .42f
    private var head = 0f
    /** Ekranga yaqin qarash: avtopilot haydab turganda klip ko'rish uchun. */
    var closeUp = false
    private var near = 0f
    override var heading = 0f; private set
    override val camera get() = Pose(ZERO, axisY(-head) * axisX(rad(if (tall) -9f else -6.5f))).let { if (near < .002f) it else Pose.blend(it, screen * Pose(Vec3(0f, 0f, if (tall) .172f else .158f)), smoothstep(0f, 1f, near)) }

    // ---------- Holat ----------
    var gear = 'P'; private set
    var speed = 0f; private set // m/s
    /** Rul burchagi, radian; musbat — o'ngga. */
    var steer = 0f; private set
    var signal = 0; private set
    var fines = 0; private set
    /** Ekrandan tanlangan tezlik, km/soat. */
    var cruise = 60; private set
    var autopilot = false; private set
    /** Yordamchi: yo'lakda ushlab turadi va oldidagi mashinaga urilishdan saqlaydi. */
    var assist = true
    val limit = LIMIT
    val distance get() = trip
    /** Telefon ekranidagi pedallar. */
    var pedalGas = 0f; var pedalBrake = 0f
    private var rpm = 0f; private var s = 0f; private var x = SLOW; private var turn = 0f; private var trip = 0f
    private var hits = 0; private var note = ""; private var noteAt = 0f; private var t = 0f
    private var offTime = 0f; private var shake = 0f; private var speedWarn = 0f; private var braking = false; private var signalAt = 0f
    private var lastGrip = -99f; private var horn = 0f; private var lane = SLOW; private var dodge = 0f
    override val engine get() = if (gear != 'P') (.10f + rpm * .55f) else null

    class Other internal constructor(var s: Float, var lane: Float, var v: Float, val dir: Int, internal val c: FloatArray, val truck: Boolean) { internal var now = v }
    private val cars = ArrayList<Other>(); private val rnd = kotlin.random.Random(seed)
    private class Light(val s: Float, val phase: Float) { var done = false; var warned = false }
    private val lights = ArrayList<Light>()

    // ---------- Rulni ushlash ----------
    private class Grip(val side: Side, var rim: Float, var last: Float, var openFor: Float = 0f) { var x0 = Float.NaN }
    private val grips = HashMap<Int, Grip>()
    private var tilt0 = 0f; private var pairOn = false
    override fun owns(id: Int) = id in grips

    /** Salondagi ekran: shu joyda ilovaning jonli ko'rinishi turadi. */
    val screen get() = Pose(Vec3(if (tall) .108f else .112f, -.052f, -.385f) + jolt, axisY(rad(-7f)) * axisX(rad(-3f)))
    val screenW = .186f; val screenH = .116f
    private val jolt get() = if (shake > 0) Vec3(sin(t * 61) * shake, cos(t * 53) * shake, 0f) else ZERO

    override val meshes: Map<Int, Shape> = mapOf(
        CUBE to Shape.box(1f, 1f, 1f, .02f), SOFT to Shape.box(1f, 1f, 1f, .16f), CYL to Shape.cylinder(.5f, 1f, 24), BALL to Shape.sphere(.5f, 20),
        // Rul: teri gardish, yassi markaz, uch kegay, pastkisi metall ramkali.
        RIM to Solids.torus(R, .0074f, 64, 16),
        HUB to Solids.join(Solids.extrude(pad(), .016f, .14f) to Solids.at(0f, 0f, .002f),
            *Array(2) { k -> Shape.box(.048f, .019f, .0085f, .0035f) to Solids.at((if (k == 0) 1 else -1) * .052f, .002f, 0f) }),
        SPOKE to Solids.extrude(listOf(-.0135f to -R + .004f, .0135f to -R + .004f, .0165f to -.024f, -.0165f to -.024f), .009f, .06f),
        INLAY to Solids.join(*Array(2) { k -> val m = if (k == 0) 1 else -1; Solids.extrude(listOf(m * .0118f to -R + .006f, m * .0146f to -.026f, m * .0128f to -.026f, m * .0100f to -R + .006f).let { if (m > 0) it else it.reversed() }, .0105f) to Mat4.identity() }),
        TREE to Solids.join(Solids.lathe(listOf(.16f to 0f, .10f to .9f, 0f to .9f), 8) to Mat4.identity(), Solids.lathe(listOf(0f to .7f, 1.15f to .75f, .62f to 1.75f, .86f to 1.75f, .40f to 2.7f, .56f to 2.7f, 0f to 3.9f), 10) to Mat4.identity()),
        ROUND to Solids.join(Solids.lathe(listOf(.15f to 0f, .11f to 1.5f, 0f to 1.5f), 8) to Mat4.identity(), Shape.sphere(1.05f, 12) to Solids.at(0f, 2.2f, 0f), Shape.sphere(.75f, 10) to Solids.at(.6f, 1.8f, .2f), Shape.sphere(.7f, 10) to Solids.at(-.55f, 1.9f, -.2f)),
        CAR to Solids.join(Solids.extrude(listOf(-2.1f to .28f, 2.1f to .28f, 2.15f to .62f, 1.95f to .86f, 1.15f to .95f, .55f to 1.40f, -.75f to 1.42f, -1.55f to 1.0f, -2.1f to .92f), 1.7f, .06f) to Solids.at(0f, 0f, 0f, axisY(rad(90f)))),
        GLASS to Solids.extrude(listOf(1.02f to .95f, .52f to 1.36f, -.72f to 1.38f, -1.40f to 1.0f), 1.72f, .05f).let { Solids.join(it to Solids.at(0f, 0f, 0f, axisY(rad(90f)))) },
        TYRES to Solids.join(*Array(4) { k -> Shape.cylinder(.33f, .22f, 18) to Solids.at(if (k % 2 == 0) .78f else -.78f, .33f, if (k < 2) 1.3f else -1.3f, axisZ(rad(90f))) }),
        CONE to Solids.lathe(listOf(0f to 1.6f, .7f to 0f, 0f to 0f), 4),
        // Oynalar: tekstura orqa kamera tasvirining tegishli bo'lagi, chapu o'ng almashgan holda.
        MIRROR_MID to mirror(.150f, .036f, .655f, .345f, .30f, .80f), MIRROR_LEFT to mirror(.070f, .046f, .90f, .56f, .04f, .93f), MIRROR_RIGHT to mirror(.070f, .046f, .44f, .10f, .04f, .93f),
        REAR_CAMERA to mirror(screenW, screenH, .70f, .30f, .02f, 1f, .04f),
    )

    init { reset() }
    override fun reset() {
        gear = 'P'; speed = 0f; steer = 0f; rpm = 0f; s = 60f; x = SLOW; lane = SLOW; turn = 0f; trip = 0f; signal = 0; fines = 0; hits = 0; t = 0f; offTime = 0f; autopilot = false; closeUp = false; near = 0f; cruise = 60; grips.clear(); pairOn = false; lastGrip = -99f
        cars.clear(); lights.clear(); for (k in 1..8) lights += Light(260f * k + 40f * (k % 3), k * 1.7f)
        for (k in 0 until 14) spawn(s + 40f + k * 27f, k % 2 == 0)
        // Orqadan kelayotgan mashina oynalarda ko'rinib turadi.
        cars += Other(s - 26f, SLOW, 14f, 1, COLORS[1], false); cars += Other(s - 48f, FAST, 15f, 1, COLORS[2], false)
        tell("Ikkala qo‘lingizni rul ushlagandek tuting")
    }
    private fun spawn(at: Float, same: Boolean) { val l = if (rnd.nextBoolean()) FAST else SLOW; cars += Other(at, if (same) l else -l, if (same) (if (l == FAST) 13f else 9f) + rnd.nextFloat() * 4 else 12f + rnd.nextFloat() * 6, if (same) 1 else -1, COLORS[rnd.nextInt(COLORS.size)], l == SLOW && rnd.nextInt(5) == 0) }
    private fun tell(m: String) { note = m; noteAt = t }

    // ---------- Ekrandan buyruqlar ----------
    fun shift(g: Char) {
        if (g == gear) return
        if (abs(speed) > 1.5f && (g == 'P' || g == 'R' || gear == 'R')) { tell("Avval to‘xtang"); play(Sound.LOSE); return }
        gear = g; autopilot = autopilot && g == 'D'; play(Sound.GEAR); if (g == 'P') speed = 0f
        tell(when (g) { 'D' -> "Yo‘lga chiqdik"; 'R' -> "Orqaga: ekranda orqa kamera"; 'P' -> "To‘xtash joyi"; else -> "Neytral" })
    }
    fun pilot() { autopilot = !autopilot; if (autopilot) { if (gear != 'D' && abs(speed) < 1.5f) shift('D'); lane = if (abs(x - FAST) < abs(x - SLOW)) FAST else SLOW; tell("Avtopilot haydayapti. Bemalol klip ko‘ring") } else tell("Boshqaruv sizda"); play(Sound.GEAR) }
    fun faster(d: Int) { cruise = (cruise + d).coerceIn(20, 130); play(Sound.CLICK) }
    fun blink(d: Int) { signal = if (signal == d) 0 else d; signalAt = t; play(Sound.TICK) }
    fun beep() { if (horn > 0) return; horn = .5f; play(Sound.HORN); for (c in cars) if (c.dir > 0 && c.s - s in 0f..35f) { c.v += 2.5f } }
    /** Xarita uchun: mashinaga nisbatan (o'ngga, oldinga) metrda yo'l nuqtalari. */
    fun map(): List<Pair<Float, Float>> = List(N + BACK + 1) { px[it] to -pz[it] }
    /** Ekrandagi atrof ko'rinishi uchun yaqin mashinalar: (o'ngga, oldinga, yuk mashinasimi). */
    fun around(): List<Triple<Float, Float, Boolean>> = cars.filter { it.s - s in -30f..60f }.mapNotNull { c -> road(c.s, c.lane)?.let { Triple(it.at.x, -it.at.z, c.truck) } }
    /** Keyingi svetofor: masofa va rang (0 yashil, 1 sariq, 2 qizil). */
    fun nextLight(): Pair<Int, Int>? = lights.filter { it.s > s }.minByOrNull { it.s }?.takeIf { it.s - s < 200 }?.let { (it.s - s).toInt() to lightState(it) }

    // ---------- Yo'l ----------
    private fun curve(d: Float) = .0075f * sin(d * .011f) * smoothstep(90f, 220f, d) + .0045f * sin(d * .0043f + 1.3f) * smoothstep(120f, 340f, d)
    private fun hill(d: Float) = (2.2f * sin(d * .012f) + 1.4f * sin(d * .0071f + .6f)) * smoothstep(80f, 300f, d)
    private val px = FloatArray(N + BACK + 1); private val pz = FloatArray(N + BACK + 1); private val pa = FloatArray(N + BACK + 1)
    private fun build() {
        pa[BACK] = -turn; px[BACK] = -x * cos(turn); pz[BACK] = x * sin(turn)
        for (k in BACK until BACK + N) { val a = pa[k] + curve(s + (k - BACK) * STEP) * STEP; px[k + 1] = px[k] + sin(a) * STEP; pz[k + 1] = pz[k] - cos(a) * STEP; pa[k + 1] = a }
        for (k in BACK downTo 1) { val a = pa[k] - curve(s + (k - BACK) * STEP) * STEP; px[k - 1] = px[k] - sin(a) * STEP; pz[k - 1] = pz[k] + cos(a) * STEP; pa[k - 1] = a }
    }
    private class P(val at: Vec3, val a: Float)
    private fun road(d: Float, side: Float, up: Float = 0f): P? {
        val f = (d - s) / STEP + BACK; if (f < 0 || f >= N + BACK) return null
        val k = f.toInt(); val u = f - k; val a = lerp(pa[k], pa[k + 1], u)
        return P(Vec3(lerp(px[k], px[k + 1], u) + cos(a) * side, hill(d) - hill(s) - GROUND + up, lerp(pz[k], pz[k + 1], u) + sin(a) * side), a)
    }
    /** Oldinda ko'rinadigani asosiy kadrga, orqadagisi oynalarga tushadi. */
    private fun world(mesh: Int, p: Pose, c: FloatArray, metal: Float = 0f, rough: Float = .8f, glow: Float = 0f, sc: Vec3 = ONE3, reach: Float = 4f) {
        val i = Item(mesh, Mat4.trs(p.pos, p.rot, sc), c, metal, rough, glow)
        if (p.pos.z < reach) items += i
        if (p.pos.z > -reach) rear += i
    }
    private fun put(mesh: Int, d: Float, side: Float, up: Float, c: FloatArray, sc: Vec3, yaw: Float = 0f, metal: Float = 0f, rough: Float = .8f, glow: Float = 0f) { road(d, side, up)?.let { world(mesh, Pose(it.at, axisY(-it.a + yaw)), c, metal, rough, glow, sc) } }
    override val rear = ArrayList<Item>()
    override val rearView get() = View3(1024f, 256f, 2 * kotlin.math.atan(.36f), Pose(Vec3(0f, .12f, .9f), axisY(PI.toFloat()) * axisX(-.05f)))

    // ---------- Qo'l bilan boshqarish ----------
    private fun wheelPose() = Pose(WHEEL, axisX(rad(-22f)) * axisZ(-steer))
    /** Qo'lning ekrandagi joyi, rul markaziga nisbatan; birlik — rul radiusi. */
    private fun around(p: Pointer, v: View3): Vec3? {
        val c = v.project(WHEEL) ?: return null; val at = v.project(p.hand?.palm?.pos ?: p.pos) ?: return null; val r = v.focal * R / c.z
        return Vec3((at.x - c.x) / r, (c.y - at.y) / r, 0f)
    }
    private fun knob(p: Ray): Int {
        fun hit(l: Vec3, r: Float): Boolean { val c = wheelPose().apply(l); return hitSphere(p, c, r) != null }
        return if (hit(Vec3(-.052f, .002f, .008f), .016f)) 1 else if (hit(Vec3(.052f, .002f, .008f), .016f)) 2 else if (hit(Vec3(0f, 0f, .01f), .024f)) 3 else 0
    }
    private fun knobDo(k: Int) { when (k) { 1 -> blink(-1); 2 -> blink(1); 3 -> beep() } }

    private fun wheel(i: GameInput) {
        val v = i.view
        for ((id, g) in grips.toMap()) {
            val p = i.pointers.firstOrNull { it.id == id }
            if (p == null) { grips.remove(id); pairOn = false; continue }
            // Qo'l ochilsa rul qo'yib yuboriladi; bir lahzalik xato hisoblanmaydi.
            val loose = if (p.hand == null) !p.down else !p.down && fold(p.hand) < .20f
            g.openFor = if (loose) g.openFor + i.dt else 0f
            if (p.hand == null && loose || g.openFor > .22f) { grips.remove(id); pairOn = false }
        }
        for (p in i.pointers) {
            p.clickRay?.let { knobDo(knob(it)) }
            if (p.id in grips || near > .3f) continue
            val at = around(p, v) ?: continue
            if (p.hand == null) { if (p.pressed) { val k = knob(p.ray); if (k > 0) knobDo(k) else if (at.length() < 1.8f) grips[p.id] = Grip(Side.RIGHT, 0f, atan2(at.y, at.x)) }; continue }
            if (grips.size >= 2) continue
            // Rul ushlagandek yarim yumilgan qo'l rulga o'zi "yopishadi"; aniq tegish shart emas.
            val other = grips.values.firstOrNull()
            if ((p.down || fold(p.hand) > .30f) && at.length() < (if (other != null) 3.4f else 2.5f)) {
                val side = if (other != null) (if (other.side == Side.LEFT) Side.RIGHT else Side.LEFT) else if (at.x < 0) Side.LEFT else Side.RIGHT
                grips[p.id] = Grip(side, if (side == Side.RIGHT) .12f else PI.toFloat() - .12f, atan2(at.y, at.x)); pairOn = false
                if (other == null) play(Sound.CLICK)
            }
        }
        val both = i.hands.filter { it.hand != null }
        braking = gear != 'P' && both.size >= 2 && grips.isEmpty() && both.all { it.state?.openPalm == true || fold(it.hand!!) < .16f }
        if (grips.isNotEmpty()) { lastGrip = t; if (gear == 'P') shift('D') }

        val held = i.pointers.filter { it.id in grips }
        if (held.size == 2) {
            // Ikki qo'l orasidagi chiziq qancha og'sa, rul shuncha buriladi. Yon tomonga yurish ta'sir qilmaydi.
            val l = held.first { grips.getValue(it.id).side == Side.LEFT }; val r = held.first { it !== l }
            val a = around(l, v); val b = around(r, v)
            if (a != null && b != null) {
                var tilt = -atan2(b.y - a.y, b.x - a.x)
                if (!pairOn) { pairOn = true; tilt0 = steer - tilt }
                tilt0 *= kotlin.math.exp(-i.dt / .9f)
                tilt = (tilt + tilt0).coerceIn(-1.7f, 1.7f)
                steer = lerp(steer, tilt, 1 - kotlin.math.exp(-i.dt / .045f))
            }
        } else if (held.size == 1) {
            val g = grips.getValue(held[0].id); val at = around(held[0], v)
            if (at != null && held[0].hand != null) {
                // Bitta qo'l: rulni aylantirish shart emas, qo'lni chapga-o'ngga surish kifoya.
                if (g.x0.isNaN()) g.x0 = at.x - steer / 1.45f
                val w = (at.x - g.x0) * 1.45f; val want = if (abs(w) < .07f) 0f else w - .07f * Math.signum(w)
                steer = lerp(steer, want.coerceIn(-1.8f, 1.8f), 1 - kotlin.math.exp(-i.dt / .05f)); if (abs(steer) < .12f) g.x0 += (at.x - g.x0) * min(1f, i.dt * .5f)
            } else if (at != null && at.length() > .25f) {
                val a = atan2(at.y, at.x); var d = g.last - a; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat()
                if (abs(d) < .9f) steer = (steer + d * 1.15f).coerceIn(-2.4f, 2.4f); g.last = a
            }
        } else steer *= kotlin.math.exp(-i.dt * 5f)
        if (autopilot && grips.isNotEmpty() && abs(steer) > .38f) { autopilot = false; tell("Boshqaruv sizda") }
    }
    private fun fold(h: SpaceHand) = h.curls.drop(1).average().toFloat()

    override fun step(i: GameInput) {
        t += i.dt; tall = i.view.height > i.view.width; rear.clear()
        head = lerp(head, (i.headYaw * 1.2f).coerceIn(-.8f, .8f).let { if (abs(it) < .22f) 0f else it }, min(1f, i.dt * 5)); horn = max(0f, horn - i.dt)
        if (closeUp && !autopilot) closeUp = false
        near = if (closeUp) min(1f, near + i.dt * 2.2f) else max(0f, near - i.dt * 2.2f)
        wheel(i); drive(i.dt); traffic(i.dt); build(); land(); cabin(i)
        if (t - noteAt > 4f && note.isNotEmpty()) note = ""
        val l = nextLight()
        status = note.ifEmpty { when {
            braking -> "Tormoz"
            gear == 'P' -> "Ikkala qo‘lingizni rul ushlagandek tuting"
            l != null && l.second == 2 && l.first < 70 && speed > 3 && !autopilot -> "Qizil chiroq: ikkala kaftni oching"
            grips.isEmpty() && !autopilot && speed > 2 -> "Rulni ushlang"
            else -> "" } }
        score = "${abs(speed * 3.6f).toInt()} km/soat · $gear" + (if (autopilot) " · avtopilot" else "") + " · ${"%.1f".format(java.util.Locale.US, trip / 1000)} km" + if (fines > 0) " · jarima $fines" else ""
    }

    private fun ahead(l: Float) = cars.filter { it.dir > 0 && it.s > s && abs(it.lane - l) < 2.2f }.minByOrNull { it.s }
    private fun drive(dt: Float) {
        val dir = if (gear == 'D') 1f else if (gear == 'R') -1f else 0f
        val active = autopilot || t - lastGrip < 5f || pedalGas > 0
        // Tezlikni mashina o'zi ushlaydi: gaz pedalini bosib turish shart emas.
        var want = if (!active) 0f else if (gear == 'R') 2.6f else cruise / 3.6f * (if (pedalGas > 0) 1.35f else 1f)
        want = min(want, 30f / (1 + abs(curve(s + speed * 1.2f)) * 130))
        if (!autopilot) want *= 1 - .35f * smoothstep(.5f, 1.4f, abs(steer))
        var need = 0f // to'qnashmaslik uchun kerakli tormoz kuchi, m/s2
        if (gear == 'D' && (assist || autopilot)) for (o in setOfNotNull(ahead(x), if (autopilot) ahead(lane) else null)) { val gap = o.s - s - (if (o.truck) 5.8f else 4.8f); want = min(want, max(0f, o.now + (gap - 5f) * .45f)); val rel = speed * speed - o.now * o.now; if (rel > 0) need = max(need, rel / (2 * max(.4f, gap - 1.2f))) }
        if (autopilot) lights.filter { it.s > s }.minByOrNull { it.s }?.let { l -> val gap = l.s - s - 5f; if (lightState(l) != 0 && gap < 45 && (gap > speed * speed / 14 || lightState(l) == 2 && gap > 0)) want = min(want, max(0f, gap * .38f)); if (lightState(l) != 0 && gap <= 0 && speed < 6) { want = 0f; need = max(need, 4f) } }
        val v = speed * dir
        var a = if (dir == 0f) -v * .25f else ((want - v) * 1.3f).coerceIn(if (active) -5f else -2f, 3.4f)
        if (need > 2.5f && dir > 0) a = min(a, -min(9f, need * 1.25f))
        if (braking || pedalBrake > 0) a = -7.5f
        val nv = v + a * dt; speed = (if (dir == 0f) max(0f, abs(speed) + a * dt) * Math.signum(speed) else max(0f, nv) * dir)
        if (braking && abs(speed) < .15f) speed = 0f
        rpm = lerp(rpm, abs(speed) / 34f + max(0f, a) * .05f, min(1f, dt * 4))

        val off = abs(x) > EDGE || x < 0
        val user = steer * .34f / (1 + abs(speed) * .12f)
        var yaw = speed / 2.7f * kotlin.math.tan(user.coerceIn(-.5f, .5f))
        if (assist || autopilot) {
            val free = grips.isEmpty() || abs(steer) < .10f
            if (autopilot) plan(dt) else if (abs(x - lane) > 1.9f) lane = listOf(FAST, SLOW).minByOrNull { abs(it - x) }!!
            val w = if (autopilot) 1f else 1 - smoothstep(.05f, .20f, abs(steer))
            val aim = ((lane - x) * .05f).coerceIn(-.10f, .10f) * smoothstep(0f, 6f, abs(speed))
            yaw += curve(s) * speed * (if (free) 1f else lerp(.75f, 1f, w)) + (aim - turn) * 1.7f * w * smoothstep(0f, 3f, abs(speed))
        }
        heading = (heading + yaw * dt) % (2 * PI.toFloat())
        turn = (turn + (yaw - curve(s) * speed) * dt).coerceIn(-1.2f, 1.2f)
        x += sin(turn) * speed * dt; val go = cos(turn) * speed * dt; s = max(50f, s + go); trip += abs(go)
        if (x > EDGE + 2.2f) { x = EDGE + 2.2f; turn = min(turn, 0f); speed *= 1 - dt } ; if (x < -EDGE) { x = -EDGE; turn = max(turn, 0f) }
        if (x > EDGE && speed > 2) { offTime += dt; shake = .0028f; if (offTime > 1.8f) { offTime = -6f; fines++; tell("Yo‘ldan chiqdingiz") } } else if (off && speed > 3) { offTime += dt; if (offTime > 1.2f) { offTime = -5f; fines++; tell("Qarama-qarshi yo‘lak!") } } else offTime = max(0f, offTime - dt)
        shake = max(0f, shake - dt * .02f)
        if (speed * 3.6f > LIMIT + 9) { speedWarn += dt; if (speedWarn > 3) { speedWarn = -8f; fines++; tell("Tezlik oshdi: jarima. Chegara $LIMIT") } } else speedWarn = min(0f, speedWarn + dt)
        if (signal != 0 && t - signalAt > 5f) signal = 0
    }
    /** Avtopilot sekin mashinani quvib o'tadi va o'z yo'lagiga qaytadi. */
    private fun plan(dt: Float) {
        dodge = max(0f, dodge - dt); if (dodge > 0) return
        fun free(l: Float) = cars.none { it.dir > 0 && abs(it.lane - l) < 2 && it.s - s in (-18f - max(0f, it.now - speed) * 5)..(26f + max(0f, speed - it.now) * 3) }
        val slow = ahead(lane)?.let { it.s - s < 26 && it.now < cruise / 3.6f - 2 } == true
        if (lane == SLOW && slow && free(FAST)) { lane = FAST; signal = -1; signalAt = t; dodge = 4f }
        else if (lane == FAST && free(SLOW) && ahead(SLOW)?.let { it.s - s < 60 } != true) { lane = SLOW; signal = 1; signalAt = t; dodge = 4f }
    }
    private fun lightState(l: Light) = ((t + l.phase * 3) % 18f).let { if (it < 11) 0 else if (it < 13) 1 else 2 } // yashil, sariq, qizil

    private fun traffic(dt: Float) {
        for (l in lights) if (!l.done && s > l.s) { l.done = true; if (speed > 1 && lightState(l) == 2) { fines++; play(Sound.LOSE); tell("Qizil chiroqdan o‘tdingiz") } }
        if (lights.none { it.s > s + 150 }) lights += Light((lights.maxOfOrNull { it.s } ?: s) + 280f, rnd.nextFloat() * 5)
        lights.removeAll { it.s < s - 70 }
        for (c in cars) {
            var want = c.v
            cars.filter { it !== c && it.dir == c.dir && abs(it.lane - c.lane) < 1 && (it.s - c.s) * c.dir > 0 }.minByOrNull { abs(it.s - c.s) }?.let { val g = abs(it.s - c.s); if (g < 18) want = min(want, max(0f, it.now + (g - 9f) * .5f)) }
            if (c.dir > 0) {
                lights.firstOrNull { it.s > c.s && it.s - c.s < 22 && lightState(it) != 0 }?.let { want = min(want, max(0f, (it.s - c.s - 5f) * .5f)) }
                // Orqadagi haydovchi masofa saqlaydi.
                if (s > c.s && (abs(x - c.lane) < 2.5f || autopilot && abs(lane - c.lane) < 1)) { val g = s - c.s; if (g < 26) want = min(want, max(0f, speed + (g - 13f) * .4f)) }
            }
            c.now += (want - c.now).coerceIn(-7f * dt, 2.5f * dt); c.s += c.dir * c.now * dt
            val len = if (c.truck) 5.2f else 4.2f
            if (abs(c.s - s) < len && abs(c.lane - x) < 1.75f && abs(speed - c.dir * c.now) > 1f) { hits++; fines += 2; play(Sound.CRASH); speed = if (c.s > s) 0f else speed * .5f; c.s += if (c.s > s) 6f else -6f; shake = .03f; tell("To‘qnashuv! Masofa saqlang") }
        }
        for (c in cars.toList()) if (c.s < s - 85 || c.s > s + 440) { cars -= c; val same = rnd.nextInt(5) < 3
            // Ba'zilari orqadan yetib keladi: oynaga qarab qator almashtirish kerak.
            if (same && rnd.nextInt(3) == 0 && speed > 5) cars += Other(s - 75f, if (rnd.nextBoolean()) FAST else SLOW, speed + 3f, 1, COLORS[rnd.nextInt(COLORS.size)], false) else spawn(s + 230f + rnd.nextFloat() * 150, same) }
    }

    // ---------- Manzara ----------
    private fun land() {
        val first = Math.ceil((s / STEP - BACK).toDouble()).toInt()
        for (k in first until first + N + BACK - 1) {
            val d = k * STEP; val mid = d + STEP / 2; val p = road(d, 0f) ?: continue; val q = road(d + STEP, 0f) ?: continue
            val v = q.at - p.at; val rot = axisY(-atan2(v.x, -v.z)) * axisX(kotlin.math.asin((v.y / v.length()).coerceIn(-1f, 1f))); val m = (p.at + q.at) * .5f; val len = v.length() + .3f
            val far = k - first > BACK + 20; val behind = k - first < BACK - 8
            world(CUBE, Pose(m + Vec3(0f, -.10f, 0f), rot), ASPHALT, rough = .9f, sc = Vec3(EDGE * 2 + .7f, .2f, len), reach = 8f)
            if (!far && !behind || k % 2 == 0) world(CUBE, Pose(m + Vec3(0f, -.16f, 0f), rot), GRASS, rough = 1f, sc = Vec3(if (far || behind) 220f else 110f, .2f, if (far || behind) len * 2 else len), reach = 8f)
            for (e in floatArrayOf(-.14f, .14f)) if (!far && !behind) world(CUBE, Pose(m + rot.rotate(Vec3(e, .004f, 0f)), rot), YELLOW, rough = .7f, sc = Vec3(.11f, .012f, len), reach = 8f)
            if (k % 2 == 0 && !far) for (e in floatArrayOf(-3.85f, 3.85f)) world(CUBE, Pose(m + rot.rotate(Vec3(e, .004f, 0f)), rot), LINE, rough = .7f, sc = Vec3(.13f, .012f, STEP * .62f), reach = 8f)
            if (!far && !behind) for (e in floatArrayOf(-EDGE + .15f, EDGE - .15f)) world(CUBE, Pose(m + rot.rotate(Vec3(e, .004f, 0f)), rot), LINE, rough = .7f, sc = Vec3(.12f, .012f, len), reach = 8f)
            // Manzara joyiga qarab doim bir xil chiqadi.
            val h = (k * 73856093 xor 19349663) ushr 3
            if (k % 2 == 0) { val side = if (h % 2 == 0) 1 else -1; val sz = .9f + h % 7 * .12f; put(if (h % 5 < 3) ROUND else TREE, mid, side * (11.5f + h % 9 * 1.7f), -.15f, if (h % 5 < 3) LEAF[h % 3] else PINE, Vec3(sz, sz, sz), h % 6f) }
            if (k % 9 == 4) { val side = if (h % 2 == 0) -1 else 1; val c = WALLS[h % WALLS.size]; val hh = 2.8f + h % 3; put(CUBE, mid, side * 20f, hh / 2 - .2f, c, Vec3(7f, hh, 8f)); put(CONE, mid, side * 20f, hh - .2f, ROOF, Vec3(7.2f, 1.4f, 8.2f), rad(45f)); if (!far) for (w in -1..1) put(CUBE, mid + w * 2.3f, side * 16.48f, hh * .5f, WINDOW, Vec3(.1f, 1.1f, 1.2f), glow = .12f, rough = .1f) }
            if (k % 5 == 1 && !far) { put(CYL, mid, 9.1f, 2.7f, POLE, Vec3(.14f, 5.8f, .14f), metal = .6f); put(CUBE, mid, 8.0f, 5.6f, POLE, Vec3(2.2f, .09f, .22f), metal = .6f) }
        }
        for (l in lights) {
            val st = lightState(l); put(CYL, l.s, 8.8f, 2.6f, POLE, Vec3(.18f, 5.6f, .18f), metal = .5f); put(CUBE, l.s, 6.9f, 5.3f, POLE, Vec3(4f, .12f, .12f), metal = .5f)
            for (e in floatArrayOf(3.9f, 6.6f)) { put(CUBE, l.s, e, 4.75f, rgb(.03f, .03f, .035f), Vec3(.5f, 1.35f, .32f))
                for (c in 0..2) { val lit = (if (st == 0) 2 else if (st == 1) 1 else 0) == c; val col = if (!lit) rgb(.05f, .05f, .05f) else if (c == 0) rgb(.95f, .04f, .02f) else if (c == 1) rgb(.95f, .55f, .02f) else rgb(.03f, .85f, .25f); put(BALL, l.s - .18f, e, 5.15f - c * .4f, col, Vec3(.32f, .32f, .2f), glow = if (lit) 1.4f else 0f) } }
            put(CUBE, l.s - 2f, EDGE / 2, .012f, LINE, Vec3(EDGE - .4f, .012f, .4f))
        }
        for (c in cars) {
            val yaw = if (c.dir > 0) 0f else PI.toFloat(); val near = abs(c.s - s) < 90; val sc = if (c.truck) Vec3(1.12f, 1.5f, 1.2f) else ONE3
            put(CAR, c.s, c.lane, 0f, c.c, sc, yaw, .25f, .25f); if (near) { put(GLASS, c.s, c.lane, 0f, rgb(.02f, .03f, .04f), Vec3(sc.x * 1.005f, sc.y, sc.z), yaw, 0f, .06f); put(TYRES, c.s, c.lane, 0f, rgb(.02f, .02f, .022f), sc, yaw)
                val z = 2.16f * (if (c.truck) 1.2f else 1f) * c.dir; val stop = c.now < c.v - 2.5f
                for (e in floatArrayOf(-.6f, .6f)) { put(CUBE, c.s - z, c.lane + e, .70f * sc.y, rgb(.8f, .02f, .02f), Vec3(.34f, .14f, .06f), glow = if (stop) 2f else .5f); put(CUBE, c.s + z, c.lane + e, .66f * sc.y, rgb(.95f, .93f, .82f), Vec3(.38f, .12f, .06f), glow = .9f) } }
        }
    }

    // ---------- Salon ----------
    private fun cabin(i: GameInput) {
        val j = jolt; val w = if (tall) .245f else .345f
        fun c(m: Int, p: Vec3, q: Quat, col: FloatArray, sc: Vec3, metal: Float = 0f, rough: Float = .5f, glow: Float = 0f) = draw(m, Pose(p + j, q), col, metal, rough, glow, sc)
        // Panel: yumshoq ustki qism, uzun havo tirqishi, yog'och chiziq.
        c(SOFT, Vec3(0f, -.074f, -.545f), axisX(.06f), INK, Vec3(w * 2.5f, .040f, .20f), rough = .85f)
        c(CUBE, Vec3(0f, -.086f, -.443f), Quat.IDENTITY, rgb(.006f, .006f, .007f), Vec3(w * 2.4f, .010f, .02f), rough = 1f)
        c(CUBE, Vec3(0f, -.0915f, -.4365f), axisX(-.35f), rgb(.22f, .23f, .25f), Vec3(w * 2.4f, .0016f, .012f), .9f, .3f)
        c(SOFT, Vec3(0f, -.107f, -.452f), axisX(-.22f), WOOD, Vec3(w * 2.4f, .026f, .03f), rough = .55f)
        c(SOFT, Vec3(0f, -.150f, -.475f), axisX(-.30f), INK, Vec3(w * 2.4f, .070f, .05f), rough = .9f)
        c(CUBE, Vec3(0f, -.40f, -.40f), Quat.IDENTITY, rgb(.005f, .005f, .006f), Vec3(w * 2.6f, .03f, .70f), rough = 1f)
        c(CUBE, Vec3(0f, -.30f, -.54f), axisX(.12f), rgb(.004f, .004f, .005f), Vec3(w * 2.8f, .34f, .02f), rough = 1f)
        // Markaziy konsol: telefon uchun ikki tokcha, qopqoq, stakan joylari.
        c(SOFT, Vec3(.075f, -.265f, -.385f), axisX(.75f), rgb(.045f, .047f, .052f), Vec3(.118f, .100f, .03f), rough = .6f)
        for (k in intArrayOf(-1, 1)) c(SOFT, Vec3(.075f + k * .026f, -.252f, -.373f), axisX(-.82f), rgb(.085f, .088f, .095f), Vec3(.044f, .078f, .005f), rough = .75f)
        c(SOFT, Vec3(.075f, -.315f, -.24f), axisX(.08f), INK, Vec3(.118f, .06f, .26f), rough = .6f); c(CUBE, Vec3(.075f, -.2835f, -.275f), axisX(.08f), rgb(.035f, .037f, .042f), Vec3(.100f, .002f, .120f), .3f, .35f)
        for (k in intArrayOf(-1, 1)) c(CYL, Vec3(.075f + k * .025f, -.281f, -.175f), axisX(.08f), rgb(.008f, .008f, .009f), Vec3(.040f, .004f, .040f), rough = .3f)
        for (k in intArrayOf(-1, 1)) c(CUBE, Vec3(.075f + k * .0585f, -.268f, -.36f), axisX(.55f), rgb(.45f, .47f, .50f), Vec3(.0016f, .14f, .004f), 1f, .25f)
        // Eshiklar va ustunlar.
        for (k in intArrayOf(-1, 1)) {
            c(SOFT, Vec3(k * (w + .030f), -.185f, -.29f), Quat.IDENTITY, INK, Vec3(.05f, .17f, .62f), rough = .8f); c(SOFT, Vec3(k * (w + .004f), -.112f, -.30f), Quat.IDENTITY, WOOD, Vec3(.012f, .020f, .34f), rough = .55f)
            c(SOFT, Vec3(k * (w - .012f), -.165f, -.26f), axisX(.1f), rgb(.05f, .052f, .058f), Vec3(.018f, .016f, .16f), rough = .7f)
            c(SOFT, Vec3(k * (w - .005f), .075f, -.400f), axisZ(k * .36f) * axisX(-.42f), rgb(.10f, .105f, .115f), Vec3(.030f, if (tall) .66f else .46f, .032f), rough = .9f)
        }
        c(SOFT, Vec3(0f, if (tall) .235f else .210f, -.345f), axisX(.25f), rgb(.12f, .125f, .135f), Vec3(w * 2.3f, .035f, .09f), rough = .95f)
        if (tall) c(SOFT, Vec3(0f, .32f, -.16f), axisX(.08f), rgb(.10f, .105f, .115f), Vec3(w * 2.6f, .03f, .34f), rough = .95f)
        // Oynalar.
        val my = if (tall) .155f else .083f
        c(SOFT, Vec3(.012f, my + .034f, -.372f), axisX(-.2f), INK, Vec3(.018f, .05f, .012f), rough = .5f)
        val mid = Pose(Vec3(.012f, my, -.362f) + j, axisY(-.10f) * axisX(.06f)); draw(SOFT, mid * Pose(Vec3(0f, 0f, -.006f)), rgb(.012f, .012f, .014f), rough = .25f, scale = Vec3(.162f, .048f, .012f)); glass(MIRROR_MID, mid * Pose(Vec3(0f, 0f, .0008f)))
        for (k in intArrayOf(-1, 1)) {
            val at = if (tall) Vec3(k * .188f, .055f, -.43f) else Vec3(k * (w - .052f), -.012f, -.43f)
            val m = Pose(at + j, axisY(-k * .30f)); draw(SOFT, m * Pose(Vec3(0f, 0f, -.011f)), BODY, .4f, .25f, scale = Vec3(.082f, .058f, .022f)); draw(SOFT, m * Pose(Vec3(0f, 0f, -.0012f)), rgb(.010f, .010f, .012f), rough = .3f, scale = Vec3(.078f, .054f, .004f)); glass(if (k < 0) MIRROR_LEFT else MIRROR_RIGHT, m * Pose(Vec3(0f, 0f, .0014f)))
            // Oynaning ichki chetida o'z mashinamiz yoni ko'rinadi.
            draw(CUBE, m * Pose(Vec3(-k * .0325f, -.004f, .0019f), axisZ(k * .10f)), BODY, .5f, .2f, scale = Vec3(.0055f, .036f, .0006f))
            if (signal == k && (t * 2.6f).toInt() % 2 == 0) draw(SOFT, m * Pose(Vec3(k * .030f, .017f, .0024f)), AMBER, glow = 2f, scale = Vec3(.007f, .005f, .001f))
        }
        // Ekran: ramka; ichida jonli ko'rinish yoki orqaga yurganda orqa kamera.
        val sc = screen; draw(SOFT, sc * Pose(Vec3(0f, 0f, -.0055f)), rgb(.010f, .010f, .012f), rough = .12f, scale = Vec3(screenW + .009f, screenH + .009f, .008f))
        c(SOFT, Vec3(sc.pos.x, -.105f, -.415f), axisX(-.2f), INK, Vec3(.05f, .06f, .03f), rough = .6f)
        if (gear == 'R') glass(REAR_CAMERA, sc * Pose(Vec3(0f, 0f, .0006f)))
        // Rul.
        val wp = wheelPose().let { Pose(it.pos + j, it.rot) }; val on = grips.isNotEmpty()
        c(CYL, WHEEL + Vec3(0f, -.016f, -.045f), axisX(rad(68f)), INK, Vec3(.040f, .085f, .040f), rough = .7f)
        draw(RIM, wp, rgb(.030f, .031f, .034f), rough = .62f, glow = if (on) .10f else 0f); draw(HUB, wp, rgb(.040f, .042f, .046f), rough = .55f); draw(SPOKE, wp, rgb(.050f, .052f, .057f), rough = .5f); draw(INLAY, wp, rgb(.55f, .57f, .60f), 1f, .25f)
        for (k in intArrayOf(-1, 1)) { val lit = signal == k && (t * 2.6f).toInt() % 2 == 0; draw(CYL, wp * Pose(Vec3(k * .052f, .002f, .0055f), axisX(rad(90f))), if (lit) AMBER else rgb(.16f, .165f, .18f), .7f, .3f, if (lit) 1.2f else 0f, Vec3(.0115f, .006f, .0115f)); draw(CYL, wp * Pose(Vec3(k * .052f, .002f, .0088f), axisZ(rad(90f))), rgb(.45f, .47f, .50f), 1f, .3f, scale = Vec3(.0060f, .0045f, .0060f)) }
        for (g in grips.values.filter { it.rim != 0f }) grip(g, wp)
    }
    private fun glass(m: Int, p: Pose) { items += Item(m, Mat4.trs(p.pos, p.rot, ONE3), rgb(1f, 1f, 1f), mirror = true) }

    /** Rulni ushlagan qo'l gardishda mustahkam turadi: havoda suzib yurmaydi, rul bilan birga aylanadi. */
    private fun grip(g: Grip, wp: Pose) {
        val id = grips.entries.first { it.value === g }.key
        val sg = if (g.side == Side.RIGHT) 1f else -1f; val base = if (g.side == Side.RIGHT) 0f else PI.toFloat()
        val local = axisZ(g.rim - base) * axisZ(sg * -.30f) * axisX(-.95f)
        val p = HandPoser.points(g.side, listOf(.75f, .60f, .64f, .68f, .70f), Pose(ZERO, local), scale = .60f); val c = (p[9] + p[12]) * .5f
        val at = Vec3(cos(g.rim) * (R - .004f), sin(g.rim) * (R - .004f), .011f)
        ghosts += GhostHand(p.map { wp.apply(it - c + at) }, g.side, Vec3(.58f, .31f, .19f), id)
    }

    internal companion object {
        const val CUBE = 1; const val CYL = 2; const val BALL = 3; const val RIM = 4; const val HUB = 5; const val TREE = 6; const val ROUND = 7; const val CAR = 8; const val GLASS = 9; const val TYRES = 10; const val CONE = 11
        const val SOFT = 12; const val SPOKE = 13; const val INLAY = 14; const val MIRROR_MID = 15; const val MIRROR_LEFT = 16; const val MIRROR_RIGHT = 17; const val REAR_CAMERA = 18
        const val N = 36; const val BACK = 16; const val STEP = 5f; const val FAST = 1.95f; const val SLOW = 5.75f; const val EDGE = 7.7f; const val GROUND = 1.15f; const val LIMIT = 70; const val R = .080f
        val ONE3 = Vec3(1f, 1f, 1f); val WHEEL = Vec3(-.108f, -.126f, -.350f)
        val ASPHALT = rgb(.055f, .058f, .064f); val GRASS = rgb(.085f, .17f, .045f); val LINE = rgb(.72f, .72f, .68f); val YELLOW = rgb(.75f, .50f, .08f); val POLE = rgb(.30f, .32f, .34f); val PINE = rgb(.03f, .12f, .045f); val ROOF = rgb(.30f, .08f, .045f); val WINDOW = rgb(.10f, .16f, .22f)
        val INK = rgb(.019f, .020f, .023f); val AMBER = rgb(.95f, .52f, .10f); val WOOD = rgb(.36f, .23f, .125f); val BODY = rgb(.03f, .035f, .045f)
        val LEAF = listOf(rgb(.09f, .22f, .04f), rgb(.13f, .25f, .05f), rgb(.16f, .22f, .04f)); val WALLS = listOf(rgb(.62f, .55f, .44f), rgb(.52f, .36f, .26f), rgb(.58f, .60f, .60f)); val COLORS = listOf(rgb(.70f, .72f, .74f), rgb(.45f, .03f, .03f), rgb(.03f, .10f, .35f), rgb(.02f, .02f, .025f), rgb(.75f, .74f, .70f), rgb(.60f, .40f, .03f))
        /** Rul markazi: tepasi keng, pasti toraygan yumaloq yostiq. */
        fun pad(): List<Pair<Float, Float>> {
            fun soft(v: Float): Float = Math.signum(v) * Math.pow(abs(v).toDouble(), 0.62).toFloat()
            return List(28) { k ->
                val a = 2 * PI.toFloat() * k / 28
                val y = soft(sin(a)) * 0.0245f - 0.003f
                Pair(soft(cos(a)) * (0.0265f + y * 0.22f), y)
            }
        }
        /** Yumaloq burchakli yassi oyna; [u0]..[u1], [v0]..[v1] — tasvirning ko'rsatiladigan bo'lagi. */
        fun mirror(w: Float, h: Float, u0: Float, u1: Float, v0: Float, v1: Float, round: Float = .28f): Shape {
            val r = min(w, h) * round; val v = ArrayList<Float>(); val idx = ArrayList<Int>()
            fun put(x: Float, y: Float) { v += x; v += y; v += 0f; v += 0f; v += 0f; v += 1f; v += lerp(u0, u1, x / w + .5f); v += lerp(v0, v1, y / h + .5f) }
            put(0f, 0f); val n = 7
            for (q in 0..3) for (k in 0 until n) { val a = (q + k / (n - 1f)) * PI.toFloat() / 2; val cx = (if (q == 0 || q == 3) 1 else -1) * (w / 2 - r); val cy = (if (q < 2) 1 else -1) * (h / 2 - r); put(cx + cos(a) * r, cy + sin(a) * r) }
            for (k in 1..4 * n) { idx += 0; idx += k; idx += k % (4 * n) + 1 }
            return Shape(v.toFloatArray(), idx.toIntArray(), listOf(ZERO), .01f)
        }
    }
}

object Games {
    val all: List<Pair<String, () -> Game>> = listOf(
        "Shaxmat" to ::Chess, "Shashka" to ::Checkers, "Mashina haydash" to { Driving() }, "Kubik-rubik" to ::Rubik, "Beshtosh" to ::FiveStones,
        "Basketbol" to ::Basketball, "Stol tennisi" to ::TableTennis, "Bouling" to ::Bowling, "Tosh-qaychi-qog‘oz" to ::RockPaperScissors, "Pianino" to ::Piano,
    )
    val hints = listOf("Kompyuter yoki do‘st bilan, 3 daraja", "Rus qoidalari, majburiy urish", "Ikki qo‘lda rul, oynalar, ekranda klip va xarita", "Aralashtirish, taymer, o‘zi yechadi", "Otib, terib, ilib oling", "60 soniya, qimirlovchi halqa", "Qo‘lingiz — raketka", "To‘liq 10 raund", "Raqib odatingizni o‘rganadi", "O‘n barmoq, uchta kuy o‘rgatadi")
}

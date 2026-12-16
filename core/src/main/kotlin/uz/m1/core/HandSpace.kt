package uz.m1.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class SpaceMode { SCREEN, WORLD, FREE }
enum class DistanceMode { NEAR, MID, FAR, AUTO, CUSTOM }
/** Masofa qayerdan olingan: foydalanuvchiga taxminiy baho sensor o'lchovi deb ko'rsatilmaydi. */
enum class DepthSource { ESTIMATED, ARCORE }

/**
 * Bitta kameradan masofa bahosi. Modelning metrdagi shakli va kadrdagi nuqtalari orasidagi
 * perspektiva tenglamasini eng kichik kvadratlar usulida yechadi.
 */
object DepthSolver {
    /**
     * Kamera fazosidagi nuqtalar (x — o'ngga, y — pastga, z — kameradan uzoqqa, metr).
     * [focal] — fokus masofasi, kadr balandligi birligida.
     */
    fun solve(image: List<Vec3>, world: List<Vec3>, aspect: Float, focal: Float, handScale: Float = 1f): List<Vec3>? {
        if (image.size != Lm.COUNT || world.size != Lm.COUNT) return null
        // (X+tx) - u(Z+tz) = 0, (Y+ty) - v(Z+tz) = 0
        var suu = 0.0; var su = 0.0; var sv = 0.0; var ru = 0.0; var rv = 0.0; var rz = 0.0
        val n = Lm.COUNT
        for (i in 0 until n) {
            val u = ((image[i].x - 0.5f) * aspect / focal).toDouble(); val v = ((image[i].y - 0.5f) / focal).toDouble()
            val w = world[i] * handScale
            val a = u * w.z - w.x; val b = v * w.z - w.y
            su += u; sv += v; suu += u * u + v * v
            ru += a; rv += b; rz += -u * a - v * b
        }
        // tx = (ru + su tz)/n, ty = (rv + sv tz)/n; uchinchi tenglamadan tz.
        val den = suu - (su * su + sv * sv) / n
        if (den < 1e-9) return null
        val tz = (rz + (su * ru + sv * rv) / n) / den
        if (tz < 0.05 || tz > 3.0 || tz.isNaN()) return null
        val t = Vec3(((ru + su * tz) / n).toFloat(), ((rv + sv * tz) / n).toFloat(), tz.toFloat())
        return world.map { it * handScale + t }
    }
}

/**
 * Haqiqiy masofani virtual chuqurlikka o'tkazadi. Markaziy masofada qo'l oynadan biroz oldinda turadi,
 * undan oldinga cho'zilganda oynaga tegadi va orqasiga o'tadi.
 */
class DepthMapper {
    var mode = DistanceMode.AUTO
    var custom = 0.40f
    /** Har bir qo'l uchun qo'shimcha siljish, metr. */
    var offsetLeft = 0f
    var offsetRight = 0f
    var gain = 1.25f
    private var center = -1f

    val neutral: Float get() = when (mode) {
        DistanceMode.NEAR -> 0.25f
        DistanceMode.MID -> 0.40f
        DistanceMode.FAR -> 0.60f
        DistanceMode.CUSTOM -> custom
        DistanceMode.AUTO -> if (center > 0) center else 0.40f
    }

    /** Auto rejim qo'lning odatiy turish masofasini sekin o'rganadi; tez cho'zilish bunga ta'sir qilmaydi. */
    fun learn(distance: Float, dt: Float) {
        if (center < 0) { center = distance.coerceIn(0.18f, 0.9f); return }
        val off = abs(distance - center)
        val rate = if (off > 0.18f) 1.2f else 0.12f
        center = (center + (distance - center) * min(1f, rate * dt)).coerceIn(0.18f, 0.9f)
    }

    fun forget() { center = -1f }

    /** Old kamerada qo'l telefonga yaqinlashsa, orqa kamerada uzoqlashsa — fazoga kiradi. */
    fun toVirtual(distance: Float, front: Boolean, side: Side, hover: Float): Float {
        val reach = if (front) neutral - distance else distance - neutral
        return (hover + reach * gain + if (side == Side.LEFT) offsetLeft else offsetRight).coerceIn(0.12f, 2.5f)
    }
}

/** Qo'lning fazodagi holati: 21 nuqta dunyo koordinatalarida. */
data class SpaceHand(
    val id: Int,
    val side: Side,
    val points: List<Vec3>,
    val palm: Pose,
    val curls: List<Float>,
    val score: Float,
    /** Kameragacha haqiqiy masofa, metr. */
    val distance: Float,
    val source: DepthSource,
    /** Dunyo nuqtasi -> kamera kadridagi (u, v) uchun matritsa. */
    val toImage: FloatArray,
    val timeMs: Long,
    val bornMs: Long,
    /** Ko'rsatkich turgan nuqta (barqaror); null — barmoqlar orasi olinadi. */
    val aim: Vec3? = null,
    /** Qo'l kadr chetida: shu joyda yo'qolsa, u kadrdan chiqib ketgan. */
    val edge: Boolean = false,
) {
    val indexTip get() = points[8]
    val thumbTip get() = points[4]
    val pinchPoint get() = (points[4] + points[8]) * 0.5f
    val palmSize get() = (points[Lm.MIDDLE_MCP] - points[0]).length()
}

/** Kadr nuqtalaridan sahnadagi qo'lni quradi. */
class HandSpace(val depth: DepthMapper = DepthMapper()) {
    private class Memory(val anatomy: Anatomy = Anatomy(), var distance: OneEuro = OneEuro(1.4f, 14f), var born: Long = 0, var last: Long = 0)
    private val memory = HashMap<Int, Memory>()

    /** Kalibrovkadan: haqiqiy qo'l o'lchami modelnikidan necha marta katta. */
    var handScale = 1f
    /** Kalibrovkada o'lchangan barmoq uzunliklari; null — yo'l-yo'lakay o'rganiladi. */
    var bones: FloatArray? = null
    /** Har kuzatilayotgan qo'lning o'rganilgan suyak uzunliklari. */
    fun learned(id: Int) = memory[id]?.anatomy?.save()
    /** Kamera egilishi, radian: telefon qiya turganda qo'l tik ko'rinadi. */
    var tilt = 0f
    /** Kadrdagi shu hudud butun ekranni qoplaydi (virtual ish maydoni). */
    var reach = Zone(0.12f, 0.12f, 0.88f, 0.88f)
    /** Qo'l odatda shu chuqurlikda turadi, metr. */
    var hover = 0.40f
    /** Qo'l shu chuqurliklar orasida yuradi: oson rejimda oyna ortiga o'tib ketmaydi. */
    var nearest = .12f
    var farthest = 2.5f
    /** Ekrandagi qo'l kattaligi; 1 — qo'llar orasidagi masofa bilan bir xil nisbatda. */
    var size = 1f
    /** Ikkala qo'lning kafti deyarli bir xil: modelning har kadrdagi o'lcham xatosi shu bilan yo'qoladi. */
    private var palm = 0f

    fun reset() { memory.clear(); depth.forget(); palm = 0f }

    /** Haqiqiy bir metr siljish virtual fazoda necha metr: qo'l o'lchami ham shunga mos, shuning uchun qo'llar bir-biriga kirib ketmaydi. */
    fun zoom(view: View3, aspect: Float, focal: Float) =
        (view.width / view.focal * hover / ((reach.right - reach.left) * aspect / focal * depth.neutral)).coerceIn(.45f, 1.15f)

    /**
     * [exact] — kamera tasviri ekranda fon bo'lganda: qo'l tasvir bilan ustma-ust tushadi.
     * [sensorDepth] — kaft uchun ARCore bergan masofa yoki null.
     */
    fun place(
        hands: List<TrackedHand>, aspect: Float, focal: Float, front: Boolean, view: View3,
        exact: Boolean, timeMs: Long, sensorDepth: (TrackedHand) -> Float? = { null },
    ): List<SpaceHand> {
        // Qo'l bir-ikki kadr ko'rinmay qolsa ham o'rganilgani saqlanadi.
        memory.entries.removeAll { (id, m) -> timeMs - m.last > 900 && hands.none { it.id == id } }
        return hands.mapNotNull { h ->
            val long = if (h.world.size == Lm.COUNT) ((h.world[5] - h.world[0]).length() + (h.world[9] - h.world[0]).length() + (h.world[17] - h.world[0]).length()) / 3 else 0f
            if (long > .03f) palm = if (palm == 0f) long else lerp(palm, long, .02f)
            val same = if (long > .03f) (palm / long).coerceIn(.86f, 1.16f) else 1f
            var cam = DepthSolver.solve(h.points, h.world, aspect, focal, handScale * same) ?: return@mapNotNull null
            val m = memory.getOrPut(h.id) { Memory(born = timeMs).also { m -> bones?.let(m.anatomy::load) } }
            val dt = ((timeMs - m.last) / 1000f).coerceIn(0f, 0.2f)
            m.last = timeMs
            val raw = palmCenter(cam).z
            val sensor = sensorDepth(h)?.takeIf { it > 0.1f && it / raw in 0.6f..1.65f }
            val d = m.distance.filter(sensor ?: raw, dt)
            cam = m.anatomy.refine(cam, h.side)
            // Silliqlangan masofa: nuqtalar nur bo'ylab siljitiladi, kadrdagi o'rni o'zgarmaydi.
            cam = cam.map { it * (d / raw) }
            depth.learn(d, dt)
            val c = palmCenter(cam)
            // 180° burilish: old kamerada tomosha tomoni almashadi, orqa kamerada o'sha tomondan qaraladi.
            val turn: (Vec3) -> Vec3 = if (front) { p -> Vec3(-p.x, -p.y, p.z) } else { p -> Vec3(p.x, -p.y, -p.z) }
            val local: List<Vec3>; var k = 1f
            if (exact && !front) {
                local = cam.map(turn)
            } else {
                // Yon siljish metrda olinadi: qo'l telefonga qarab yurganda ekranda chetga qochmaydi.
                val away = lerp(c.z, depth.neutral, .7f)
                val u = c.x / away * focal / aspect + 0.5f
                val v = c.y / away * focal + 0.5f
                val sx = (((if (front) 1 - u else u) - reach.left) / (reach.right - reach.left))
                val sy = ((v - reach.top) / (reach.bottom - reach.top))
                val vd = depth.toVirtual(d, front, h.side, hover).coerceIn(nearest, farthest)
                val kx = zoom(view, aspect, focal); k = kx * size
                val ky = (view.height / view.focal * hover / ((reach.bottom - reach.top) / focal * depth.neutral)).coerceIn(.45f, 1.6f)
                // Barmoq uchi kalibrovkadagi joyga tushishi uchun qo'l kaftdan emas, barmoqlar tomonidan kichrayadi.
                val lead = turn((cam[Lm.MIDDLE_MCP] - cam[0]) * .8f)
                val at = Vec3(
                    (sx * view.width - view.width / 2) / view.focal * vd,
                    (view.height / 2 - sy * view.height) / view.focal * vd, -vd,
                ) + Vec3(lead.x * (kx - k), lead.y * (ky - k), 0f)
                val lean = Quat.axis(Vec3(1f, 0f, 0f), if (front) tilt else 0f)
                local = cam.map { lean.rotate(turn(it - c)) * k + at }
            }
            val world = local.map { view.camera.apply(it) }
            SpaceHand(
                h.id, h.side, world, HandSkeleton.palmPose(world, h.side), h.curls, h.score, d,
                if (sensor != null) DepthSource.ARCORE else DepthSource.ESTIMATED,
                imageMatrix(world, cam, aspect, focal, 1 / k), timeMs, m.born,
                edge = h.points.any { it.x < .015f || it.x > .985f || it.y < .015f || it.y > .985f },
            )
        }
    }

    private fun palmCenter(p: List<Vec3>) = (p[0] + p[5] + p[9] + p[13] + p[17]) * 0.2f

    /** Dunyo -> kamera fazosi (qattiq ko'chish) va undan kadrga proyeksiya. */
    private fun imageMatrix(world: List<Vec3>, cam: List<Vec3>, aspect: Float, focal: Float, scale: Float): FloatArray {
        fun frame(p: List<Vec3>): Pose {
            val y = (p[9] - p[0]).normalized()
            val z = (p[17] - p[0]).cross(p[5] - p[0]).normalized()
            val x = y.cross(z).normalized()
            return Pose(palmCenter(p), Quat.basis(x, y, x.cross(y)))
        }
        val to = frame(cam); val from = frame(world)
        val rot = (to.rot * from.rot.inverse()).normalized()
        val a = Mat4.trs(to.pos - rot.rotate(from.pos) * scale, rot, Vec3(scale, scale, scale))
        // u = fx X/Z + .5, v = fy Y/Z + .5, w = Z
        val p = FloatArray(16)
        p[0] = focal / aspect; p[8] = 0.5f; p[5] = focal; p[9] = 0.5f; p[11] = 1f; p[10] = 1f
        return Mat4.mul(p, a)
    }
}

/**
 * Sekin kuzatuvdan (15–60 FPS) silliq 60–120 FPS harakat.
 * Har nuqta uchun joy va tezlik saqlanadi; kamera va model kechikishi oldindan bashorat bilan yopiladi,
 * harakat keskin sekinlashsa bashorat qisqaradi — qo'l o'tib ketib qaytmaydi.
 */
class HandPredictor {
    private class Motion(var hand: SpaceHand) {
        val p = hand.points.toTypedArray()
        val v = Array(Lm.COUNT) { ZERO }
        var shown = hand.points
        var trust = 0f
        var interval = .033f
        /** Boshqa qo'l to'sib qo'ygan: qisqa vaqt o'z joyida ushlab turiladi. */
        var missing = false; var missAt = 0L
    }
    private val motions = HashMap<Int, Motion>()
    private var lastRender = 0L
    /** Ekranga chiqish vaqti ham hisobga olinadi. */
    var displayMs = 26L

    @Synchronized fun clear() = motions.clear()

    @Synchronized fun push(hands: List<SpaceHand>) {
        val ids = hands.map { it.id }.toSet(); val born = hands.filter { it.id !in motions }
        motions.values.removeAll { m ->
            if (m.hand.id in ids) { m.missing = false; m.missAt = 0; return@removeAll false }
            // Kadr chetida yo'qolgan qo'l chiqib ketgan; o'rnida yangi raqamli qo'l paydo bo'lgan bo'lsa, bu o'sha qo'l.
            if (m.hand.edge || born.any { (it.palm.pos - m.hand.palm.pos).length() < m.hand.palmSize }) return@removeAll true
            m.missing = true; false
        }
        for (h in hands) {
            val m = motions[h.id]
            if (m == null) { motions[h.id] = Motion(h); continue }
            val dt = (h.timeMs - m.hand.timeMs) / 1000f
            if (dt > .001f) {
                m.interval = lerp(m.interval, dt.coerceAtMost(.2f), .2f)
                // Kaft bo'ylab umumiy tezlik va har nuqtaning o'z tezligi.
                val palm = (h.points[0] + h.points[5] + h.points[17] - m.hand.points[0] - m.hand.points[5] - m.hand.points[17]) * (1f / (3 * dt))
                val old = (m.v[0] + m.v[5] + m.v[17]) * (1f / 3)
                val turn = if (palm.length() > .04f && old.length() > .04f) palm.normalized().dot(old.normalized()) * min(1f, palm.length() / old.length() + .15f) else if (palm.length() < .03f) 0f else .5f
                m.trust = lerp(m.trust, turn.coerceIn(0f, 1f), .65f)
                for (i in 0 until Lm.COUNT) {
                    val raw = (h.points[i] - m.hand.points[i]) * (1 / dt)
                    m.v[i] = lerp(m.v[i], lerp(raw, palm, .55f), .85f)
                    m.p[i] = h.points[i]
                }
            }
            m.hand = h
        }
    }

    @Synchronized fun velocity(id: Int): Vec3 = motions[id]?.v?.get(Lm.MIDDLE_MCP) ?: ZERO

    /** [nowMs] dagi holat. Kuzatuv [STALE_MS] dan uzoq jim qolsa, qo'l yo'qoladi. */
    @Synchronized fun at(nowMs: Long): List<SpaceHand> {
        val frame = ((nowMs - lastRender).coerceIn(1, 50)) / 1000f
        lastRender = nowMs
        val out = ArrayList<SpaceHand>()
        val it = motions.values.iterator()
        while (it.hasNext()) {
            val m = it.next()
            val age = nowMs - m.hand.timeMs
            if (age > STALE_MS) { it.remove(); continue }
            if (m.missing) { if (m.missAt == 0L) m.missAt = nowMs; if (nowMs - m.missAt > HOLD_MS) { it.remove(); continue } }
            val want = min(age + displayMs, MAX_AHEAD_MS) / 1000f
            // Bashorat uzoqlashgan sari tezlik so'nadi.
            val tau = .28f
            val ahead = tau * (1 - Math.exp((-want / tau).toDouble()).toFloat()) * (.3f + .7f * m.trust)
            val speed = (m.v[0] + m.v[9]).length() * .5f
            val k = 1 - Math.exp((-frame / lerp(.026f, .006f, (speed / .25f).coerceIn(0f, 1f))).toDouble()).toFloat()
            m.shown = List(Lm.COUNT) { i ->
                val goal = m.p[i] + m.v[i] * ahead
                if ((goal - m.shown[i]).length() > .14f) goal else lerp(m.shown[i], goal, k)
            }
            out += m.hand.copy(points = m.shown, palm = HandSkeleton.palmPose(m.shown, m.hand.side))
        }
        return out.sortedBy { h -> h.id }
    }

    companion object {
        const val STALE_MS = 320L
        /** To'silgan qo'l shuncha vaqt kutiladi: ushlangan narsa bir kadrlik uzilishdan tushib ketmaydi. */
        const val HOLD_MS = 180L
        const val MAX_AHEAD_MS = 130L
    }
}

/** Kamera tasviridan yorug'lik va teri rangi bahosi. */
data class LightEstimate(val direction: Vec3, val color: Vec3, val ambient: Vec3, val brightness: Float)
data class SkinEstimate(val color: Vec3, val cb: Float, val cr: Float, val spreadCb: Float, val spreadCr: Float)

class LightEstimator {
    var light = LightEstimate(Vec3(-0.45f, 0.75f, 0.65f).normalized(), Vec3(1.35f, 1.27f, 1.16f), Vec3(.27f, .31f, .37f), 0.5f)
        private set
    private val skins = HashMap<Int, SkinEstimate>()

    /** [pixel] — (u, v) dagi 0xRRGGBB rang. */
    fun update(front: Boolean, pixel: (Float, Float) -> Int) {
        var r = 0f; var g = 0f; var b = 0f; var mx = 0f; var my = 0f; var sum = 0f
        val n = 12
        for (i in 0 until n) for (j in 0 until n) {
            val u = (i + .5f) / n; val v = (j + .5f) / n
            val c = pixel(u, v)
            val cr = (c shr 16 and 255) / 255f; val cg = (c shr 8 and 255) / 255f; val cb = (c and 255) / 255f
            val y = .3f * cr + .59f * cg + .11f * cb
            r += cr; g += cg; b += cb; sum += y
            mx += (u - .5f) * y * y; my += (v - .5f) * y * y
        }
        val count = n * n
        val mean = sum / count
        val sx = (if (front) -mx else mx) / count * 6; val sy = -my / count * 6
        val dir = Vec3((sx - 0.2f).coerceIn(-.8f, .8f), (0.7f + sy).coerceIn(.25f, 1.1f), 0.65f).normalized()
        val m = max(r + g + b, 1e-3f) / 3
        // Rang tusi yumshatib olinadi: rangli devor butun sahnani bo'yab yubormaydi.
        val tint = Vec3(lerp(1f, r / m, .45f), lerp(1f, g / m, .45f), lerp(1f, b / m, .45f))
        val power = 0.85f + mean * 1.0f
        val k = 0.12f
        light = LightEstimate(
            lerp(light.direction, dir, k).normalized(), lerp(light.color, tint * power, k),
            lerp(light.ambient, tint * (0.20f + mean * .26f), k), lerp(light.brightness, mean, k),
        )
    }

    /** Teri rangi faqat kaft ichidagi nuqtalardan olinadi. */
    fun skin(hand: TrackedHand, pixel: (Float, Float) -> Int): SkinEstimate {
        val p = hand.points
        val samples = ArrayList<Triple<Float, Float, Float>>()
        for (a in intArrayOf(5, 9, 13, 17)) for (t in floatArrayOf(.35f, .55f, .75f, .9f)) {
            val q = lerp(p[0], p[a], t)
            if (q.x !in 0f..1f || q.y !in 0f..1f) continue
            val c = pixel(q.x, q.y)
            samples += Triple((c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f)
        }
        val old = skins[hand.id]
        if (samples.size < 8) return old ?: DEFAULT_SKIN
        // Yarqiragan va qorong'i chetlar tashlanadi.
        val mid = samples.sortedBy { it.first + it.second + it.third }.subList(samples.size / 4, samples.size - samples.size / 5)
        fun avg(f: (Triple<Float, Float, Float>) -> Float) = mid.map(f).average().toFloat()
        val r = avg { it.first }; val g = avg { it.second }; val b = avg { it.third }
        fun cb(t: Triple<Float, Float, Float>) = (t.third - (.299f * t.first + .587f * t.second + .114f * t.third)) * .564f
        fun cr(t: Triple<Float, Float, Float>) = (t.first - (.299f * t.first + .587f * t.second + .114f * t.third)) * .713f
        val mb = avg(::cb); val mr = avg(::cr)
        val db = Math.sqrt(mid.map { (cb(it) - mb).toDouble().let { d -> d * d } }.average()).toFloat()
        val dr = Math.sqrt(mid.map { (cr(it) - mr).toDouble().let { d -> d * d } }.average()).toFloat()
        val lin = { c: Float -> Math.pow(c.toDouble(), 2.2).toFloat() }
        // Yorug'lik ta'siri olib tashlanadi: albedo o'rtacha yorqinlikka keltiriladi.
        val y = max(.299f * r + .587f * g + .114f * b, .05f)
        val target = lerp(y, 0.62f, .55f).coerceIn(.22f, .75f) / y
        val color = Vec3(lin(min(1f, r * target)), lin(min(1f, g * target)), lin(min(1f, b * target)))
        val now = SkinEstimate(color, mb, mr, db, dr)
        val k = if (old == null) 1f else .1f
        val o = old ?: now
        val out = SkinEstimate(
            lerp(o.color, now.color, k), lerp(o.cb, now.cb, k), lerp(o.cr, now.cr, k),
            lerp(o.spreadCb, now.spreadCb, k), lerp(o.spreadCr, now.spreadCr, k),
        )
        skins[hand.id] = out
        if (skins.size > 8) skins.keys.retainAll(setOf(hand.id))
        return out
    }

    companion object { val DEFAULT_SKIN = SkinEstimate(Vec3(.58f, .31f, .19f), -.08f, .10f, .02f, .02f) }
}

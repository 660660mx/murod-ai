package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Poyga turi. [kind] — Kit transporti; [top] — eng yuqori tezlik, m/s; [grip] — burilishga chidam. */
class RaceRules(
    val kind: Int = 0, val top: Float = 58f, val grip: Float = 1f, val scale: Float = 1f, val width: Float = 7f,
    val drift: Boolean = false, val traffic: Boolean = false, val police: Boolean = false, val bonus: Boolean = false, val rough: Float = 0f, val pedal: Boolean = false, val wild: Boolean = false,
)

/**
 * Poyga. Gaz avtomatik: o'yinchi faqat yo'naltiradi. Ikki qo'lda rul og'ishi, bitta qo'lda chap-o'ng siljish;
 * chimchilash — nitro, ikkala ochiq kaft — tormoz.
 */
class Race(def: GameDef, private val r: RaceRules) : StageGame(def) {
    private val theme get() = if (r.rough > 0) listOf(0, 3, 1, 3, 1)[stage] else listOf(0, 1, 2, 3, 2)[stage]
    override val place get() = when (theme) { 0 -> Place.MOUNTAIN; 1 -> Place.DUSK; 2 -> Place.CITY; else -> Place.SWEET }
    override val haze get() = when (theme) { 0 -> Vec3(.62f, .72f, .80f); 1 -> Vec3(.72f, .40f, .28f); 2 -> Vec3(.05f, .06f, .11f); else -> Vec3(.86f, .74f, .62f) }
    override val light get() = if (theme == 2) Vec3(.85f, .88f, 1.15f) else if (theme == 1) Vec3(1.5f, 1.05f, .75f) else Vec3(1.5f, 1.42f, 1.28f)
    override val ground: Float? = null
    override val needWide get() = .46f; override val needTall get() = .43f
    override val shadow get() = 7f to 6f
    private val wet get() = theme == 2
    private var kick = 0f; private var roll = 0f
    override val camera get() = look(Vec3(-me.x * .0f + kick * .3f, 2.5f * r.scale.coerceAtLeast(.8f) + (if (r.kind == 3) 1f else 0f), 5.6f * r.scale.coerceAtLeast(.8f) + me.v * .018f), Vec3(kick, 1.1f, -7f))
    override val engine get() = if (state == State.PLAY && !r.pedal) (.12f + me.v / r.top * .7f) else null

    class Car(val color: FloatArray, val rider: Look, val name: String) { var s = 0f; var x = 0f; var v = 0f; var lane = 0f; var skill = 1f; var yaw = 0f; var rank = 0; var remote = 0; var spin = 0f; var boost = 0f; var doneAt = 0f }
    private var me = Car(BLUE, Look.random(kotlin.random.Random(1)), "Siz"); private val cars = ArrayList<Car>()
    private class Thing(val s: Float, var x: Float, val type: Int, val v: Float = 0f) { var off = false; var at = s }
    private val things = ArrayList<Thing>()
    private var length = 1000f; private var laps = 1; private var need = 1; private var nitro = 1f; private var drift = 0f; private var driftScore = 0; private var cop = -30f; private var heatBar = 0f; private var start = 3f; private var bends = FloatArray(0); private var dust = 0f; private var gear = 0

    override fun build() {
        length = listOf(700f, 950f, 1150f, 1300f, 1500f)[stage] * (if (r.pedal) .35f else if (r.top > 70) 1.3f else if (r.scale < .8f) .65f else 1f); laps = if (stage == 0) 1 else 2
        bends = FloatArray(10) { if (it == 0) 0f else (rnd.nextFloat() - .5f) * 2 * (.4f + heat * .7f) }
        me = Car(BLUE, Look(Look.SKINS[0], BLUE, DARK, BLUE, 1), "Siz"); cars.clear(); cars += me; things.clear(); nitro = 1f; drift = 0f; driftScore = 0; cop = -35f; heatBar = 0f; start = 3f; kick = 0f
        val bots = if (r.police) 0 else if (rivals.isNotEmpty()) 0 else listOf(2, 3, 5, 5, 7)[stage]
        for (k in 0 until bots) cars += Car(PAINT[(k + 1 + (if (k >= 1) 1 else 0)) % PAINT.size], Look.random(rnd, 1), BOTS[(k + stage) % BOTS.size]).apply { skill = .84f + heat * .17f + rnd.nextFloat() * .06f + (hard - 1) * .03f }
        for (rv in rivals.values) cars += Car(PAINT[(rv.id) % PAINT.size], Look.random(rnd, 1), rv.name).apply { remote = rv.id }
        cars.forEachIndexed { i, c -> c.s = -(i / 2) * 7f - (if (i % 2 == 1) 3f else 0f); c.x = if (i % 2 == 0) -r.width * .28f else r.width * .28f; c.lane = c.x }
        need = listOf(2, 2, 3, 2, 1)[stage]; val total = length * laps
        left = if (r.police) listOf(50f, 60f, 70f, 80f, 95f)[stage] else total / (r.top * .50f) + 24
        goal = when { r.police -> "Vaqt tugaguncha politsiyaga tutilmang"; r.drift -> "Burilishda sirpanib ${1500 + stage * 900} ochko yig‘ing"; rivals.isNotEmpty() -> "Marraga birinchi bo‘lib yeting"; else -> "${if (need == 1) "Birinchi" else "Kuchli $need talikka kirib"} marraga yeting" }
        if (r.traffic || r.police) for (k in 0..(if (r.police) 60 else 34)) { val dir = if (rnd.nextInt(3) == 0) -1 else 1; things += Thing(90f + k * 46f, dir * r.width * (if (rnd.nextBoolean()) .28f else .66f), 1, if (dir > 0) r.top * .30f else -r.top * .22f) }
        if (r.bonus) for (k in 1..(total / 60).toInt()) for (q in -1..1) if (rnd.nextInt(3) > 0) things += Thing(k * 60f, q * r.width * .55f, if (rnd.nextInt(4) == 0) 3 else 2)
        if (r.rough > 0 || r.bonus || r.pedal) for (k in 1..(total / 85).toInt()) things += Thing(k * 85f + 30, (rnd.nextFloat() - .5f) * r.width * 1.5f, 4)
        for (k in 1..(total / 240).toInt()) things += Thing(k * 240f, (rnd.nextFloat() - .5f) * r.width, 3)
    }

    private fun curve(d: Float): Float { val u = ((d % length + length) % length) / length * bends.size; val k = u.toInt() % bends.size; val f = u - u.toInt(); return bends[k] * sin(f * PI.toFloat()) * .021f * (if (r.top > 70) .7f else if (r.scale < .8f) 1.5f else 1f) }
    private fun hill(d: Float) = sin((d % length) / length * 2 * PI.toFloat() * 3) * 2.2f + (if (r.rough > 0) sin(d * .09f) * .55f * r.rough + sin(d * .031f) * 1.3f * r.rough else 0f)

    override fun play(i: GameInput) {
        val dt = i.dt
        if (start > 0) { val a = start; start -= dt; left += dt; if (a.toInt() != start.toInt() || start <= 0) this.play(if (start <= 0) Sound.HORN else Sound.TICK); return }
        for (c0 in cars) if (c0 !== me && c0.remote == 0) bot(c0, dt)
        drive(i); net(dt); objects(dt)
        val order = cars.sortedByDescending { if (it.doneAt > 0) 1e6f - it.doneAt else it.s }; order.forEachIndexed { k, c -> c.rank = k + 1 }
        for (k in cars) if (k.doneAt == 0f && k.s >= length * laps) k.doneAt = time
        points = when { r.drift -> driftScore.coerceAtMost(def.cap); r.police -> min(def.cap, (time * 9).toInt() + 100 * stage); else -> min(def.cap, (max(0f, me.s) / (length * laps) * 500).toInt() + (cars.size - me.rank) * 40) }
        if (r.police) return
        if (me.doneAt > 0) { if (r.drift) { if (driftScore >= 1500 + stage * 900) win(150) else lose() } else if (me.rank <= need || rivals.isNotEmpty() && me.rank == 1) win(200 + (left * 4).toInt().coerceAtMost(200)) else lose() }
    }
    override fun timeUp() { if (r.police) win(200) else lose() }

    private fun drive(i: GameInput) {
        val dt = i.dt; val k = curve(me.s); val off = abs(me.x) > r.width + .4f
        if (c.press && nitro > .25f && me.boost <= 0) { me.boost = 1.5f; nitro -= .5f; play(Sound.WHOOSH) }
        me.boost = max(0f, me.boost - dt); nitro = min(1f, nitro + dt * .05f)
        var top = r.top * (.82f + stage * .045f) * (if (me.boost > 0) 1.28f else 1f) * (if (off) (if (r.wild) .85f else .52f) else 1f)
        if (c.brake) top *= .25f
        val lag = cars.filter { it !== me }.maxOfOrNull { it.s }?.let { it - me.s } ?: 0f
        top *= 1 + (lag / 400f).coerceIn(0f, .10f) // orqada qolgan biroz tezroq yuradi: kurash oxirigacha qiziq
        me.v += (top - me.v) * min(1f, dt * (if (me.v < top) .62f else 2.2f))
        me.spin = max(0f, me.spin - dt); val st = if (me.spin > 0) sin(me.spin * 14) * .6f else if (c.direct) ((c.x * r.width * 1.1f - me.x) / (r.width * .30f)).coerceIn(-1f, 1f) else c.steer
        // Tezlik oshgani sari rul yumshaydi; burilishda mashina tashqariga suriladi.
        val side = st * (5.5f + me.v * .20f) * r.grip - k * me.v * me.v * (if (r.drift) .50f else .34f) / r.grip * (if (c.direct) .25f else 1f)
        me.x += side * dt; me.x = me.x.coerceIn(-r.width - 5.5f, r.width + 5.5f); me.s += me.v * dt
        me.yaw += ((st * (if (r.drift) .62f else .26f) - k * (if (r.drift) 9f else 3f)) - me.yaw) * min(1f, dt * 7); kick += (me.x * .0f + st * .9f - kick) * min(1f, dt * 4); roll += (st * -.10f - roll) * min(1f, dt * 6)
        if (r.drift) { val slide = abs(me.yaw); if (slide > .17f && me.v > 14 && !off) { drift += dt * slide * 620; dust = .3f } else if (drift > 0) { driftScore += drift.toInt(); if (drift > 90) play(Sound.WIN); drift = 0f } }
        if (off) { dust = .3f; if (r.rough == 0f && time % .25f < dt) play(Sound.TURN) }; dust = max(0f, dust - dt)
        for (o in cars) if (o !== me) { val ds = o.s - me.s; val dx = o.x - me.x; val w = 2.1f * r.scale * (if (r.kind == 1) .55f else 1f); val l = 4.3f * r.scale
            if (abs(ds) < l && abs(dx) < w) { if (abs(ds) > l * .72f) { if (ds > 0) { me.v = min(me.v, o.v * .92f) } else o.v = min(o.v, me.v * .92f) } else { val p = (w - abs(dx)) * .5f * (if (dx >= 0) 1 else -1); me.x -= p; if (o.remote == 0) o.x += p }; if (time - bumpAt > .5f) { bumpAt = time; play(Sound.WOOD) } } }
        if (r.police) {
            // Politsiya orqadan quvadi: sekinlashsangiz yaqinlashadi.
            cop += (me.v - r.top * (.74f + heat * .16f)) * -.55f * dt; cop = cop.coerceIn(-40f, -4.2f); heatBar = (heatBar + (if (cop > -7.5f) dt * .34f else -dt * .10f)).coerceIn(0f, 1f)
            goal = if (heatBar > .05f) "Ushlab olishyapti: ${(heatBar * 100).toInt()}%" else "Tutilmang! Politsiya ${(-cop).toInt()} m orqada"; if (time % 1.1f < dt) play(Sound.BELT); if (heatBar >= 1f) { play(Sound.CRASH); lose() }
        } else goal = (if (r.drift) "Drift: $driftScore" + (if (drift > 30) " +${drift.toInt()}" else "") else "${me.rank}-o‘rin / ${cars.size}") + "   ·   ${min(laps, (max(0f, me.s) / length).toInt() + 1)}/$laps aylana   ·   ${(me.v * 3.6f).toInt()} km/soat" + (if (nitro >= .5f) "   ·   nitro tayyor" else "")
    }
    private var bumpAt = 0f
    override fun pilot(v: View3): Pilot { val far = 18f + me.v * 1.3f; val l = things.filter { !it.off && (it.type == 1 || it.type == 4) && it.at - me.s in -4f..far }.map { (it.x) to (it.at - me.s) } + cars.filter { it !== me && it.s - me.s in 0f..16f }.map { it.x to (it.s - me.s) }
        val x = (-5..5).map { it / 5f * r.width * .85f }.minByOrNull { x -> abs(x - me.x) * .25f + abs(x) * .05f + l.sumOf { (q, d) -> (if (abs(q - x) < 2.6f) 12.0 - d / far * 8 else .0) }.toFloat() }!!
        return Pilot(if (r.drift) sin(time * 2.1f) * .75f else x / (r.width * 1.1f), 0f, nitro >= .5f && me.boost <= 0 && l.isEmpty() && time % 2 < .1f) }
    private fun bot(c0: Car, dt: Float) {
        val top = r.top * (.82f + stage * .045f) * c0.skill * (1 - min(.28f, abs(curve(c0.s + 20)) * 9)); val ahead = (me.s - c0.s); val band = (ahead / 260f).coerceIn(-.07f, .08f)
        c0.v += (top * (1 + band) - c0.v) * min(1f, dt * .55f); if (rnd.nextFloat() < dt * .4f) c0.lane = (rnd.nextFloat() - .5f) * r.width * 1.4f
        for (o in cars) if (o !== c0 && o.s - c0.s in 0f..14f && abs(o.x - c0.x) < 2.2f) c0.lane = (if (o.x > 0) o.x - 3.2f else o.x + 3.2f).coerceIn(-r.width * .8f, r.width * .8f)
        val to = (c0.lane - c0.x).coerceIn(-4f, 4f); c0.x += to * dt * 1.2f; c0.yaw += (to * .05f - curve(c0.s) * 3 - c0.yaw) * min(1f, dt * 5); c0.s += c0.v * dt
    }
    private fun objects(dt: Float) {
        for (t in things) { if (t.off) continue; if (t.type == 1) { t.at += t.v * dt; if (t.at < me.s - 40 || t.at > me.s + 420) { if (t.at < me.s - 40) t.at += things.count { it.type == 1 } * 46f; continue } }
            val ds = t.at - me.s; val dx = t.x - me.x
            if (abs(ds) < (if (t.type == 1) 4.2f else 2.6f) * r.scale + me.v * dt && abs(dx) < when (t.type) { 1 -> 1.9f; 2 -> 1.5f; 3 -> 1.7f; else -> 1.5f }) when (t.type) {
                1 -> { if (me.v > abs(t.v) * .6f || t.v < 0) { me.v *= .35f; me.spin = .7f; play(Sound.CRASH); t.at += if (ds > 0) 14 else -14; if (r.police) cop += 5 } }
                2 -> { t.off = true; add(15); play(Sound.TICK) }
                3 -> { t.off = true; me.boost = 1.3f; nitro = min(1f, nitro + .5f); play(Sound.WHOOSH) }
                4 -> { t.off = true; if (me.boost <= 0) { me.v *= .55f; me.spin = .5f }; play(Sound.WOOD) } } }
    }

    // ---------- Tarmoq ----------
    override val live get() = "%.1f;%.2f;%.1f;%.2f".format(java.util.Locale.US, me.s, me.x, me.v, me.yaw)
    private fun net(dt: Float) { for (o in cars) if (o.remote != 0) { val d = rivals[o.remote]?.data?.split(";")?.mapNotNull { it.toFloatOrNull() }; if (d != null && d.size == 4) { val age = min(1f, time - (rivals[o.remote]?.seen ?: time)); val s = d[0] + d[2] * age; o.v = d[2]; o.s = if (abs(s - o.s) > 30) s else lerp(o.s + o.v * dt, s, min(1f, dt * 4)); o.x = lerp(o.x, d[1], min(1f, dt * 6)); o.yaw = lerp(o.yaw, d[3], min(1f, dt * 6)) } } }

    // ---------- Manzara ----------
    private val px = FloatArray(N + B + 1); private val pz = FloatArray(N + B + 1); private val pa = FloatArray(N + B + 1)
    private fun lay() {
        pa[B] = 0f; px[B] = -me.x; pz[B] = 0f
        for (k in B until B + N) { val a = pa[k] + curve(me.s + (k - B) * STEP) * STEP; px[k + 1] = px[k] + sin(a) * STEP; pz[k + 1] = pz[k] - cos(a) * STEP; pa[k + 1] = a }
        for (k in B downTo 1) { val a = pa[k] - curve(me.s + (k - B) * STEP) * STEP; px[k - 1] = px[k] - sin(a) * STEP; pz[k - 1] = pz[k] + cos(a) * STEP; pa[k - 1] = a }
    }
    private fun spot(d: Float, side: Float, up: Float = 0f): Pose? {
        val f = (d - me.s) / STEP + B; if (f < 0 || f >= N + B) return null; val k = f.toInt(); val u = f - k; val a = lerp(pa[k], pa[k + 1], u)
        val slope = (hill(d + 2) - hill(d - 2)) / 4
        return Pose(Vec3(lerp(px[k], px[k + 1], u) + cos(a) * side, hill(d) - hill(me.s) + up, lerp(pz[k], pz[k + 1], u) + sin(a) * side), axisY(-a) * axisX(kotlin.math.atan(slope)))
    }
    private fun set(m: Int, d: Float, side: Float, up: Float, color: FloatArray, size: Vec3, yaw: Float = 0f, rough: Float = .8f, glow: Float = 0f, metal: Float = 0f) { spot(d, side, up)?.let { put(m, it.pos, color, size, it.rot * axisY(yaw), metal, rough, glow) } }

    override fun paint(i: GameInput) {
        lay(); val w = r.width; val first = Math.ceil((me.s / STEP - B).toDouble()).toInt(); val night = theme == 2
        val groundC = if (r.rough > 0) (if (theme == 3) SAND else rgb(.24f, .15f, .07f)) else when (theme) { 0 -> GRASS; 1 -> rgb(.20f, .15f, .05f); 2 -> rgb(.035f, .045f, .06f); else -> rgb(.50f, .38f, .22f) }; val asphalt = if (r.rough > 0) rgb(.30f, .20f, .11f) else if (night) rgb(.030f, .032f, .042f) else rgb(.065f, .067f, .074f)
        for (k in first until first + N + B - 1) {
            val d = k * STEP; val p = spot(d, 0f) ?: continue; val q = spot(d + STEP, 0f) ?: continue; val v = q.pos - p.pos; val m = (p.pos + q.pos) * .5f; val rot = axisY(-atan2(v.x, -v.z)) * axisX(kotlin.math.asin((v.y / v.length()).coerceIn(-1f, 1f))); val len = v.length() + .4f
            box(m + Vec3(0f, -.12f, 0f), Vec3(w * 2, .2f, len), asphalt, rot, if (wet) .28f else .9f); box(m + Vec3(0f, -.22f, 0f), Vec3(240f, .2f, len), groundC, rot, 1f)
            val kerb = if (k % 2 == 0) RED else WHITE; if (r.rough == 0f) for (e in floatArrayOf(-1f, 1f)) box(m + rot.rotate(Vec3(e * (w + .25f), -.02f, 0f)), Vec3(.55f, .10f, len), kerb, rot, glow = if (night) .25f else 0f)
            if (k % 3 == 0 && r.rough == 0f) box(m + rot.rotate(Vec3(0f, -.012f, 0f)), Vec3(.16f, .02f, STEP * .55f), WHITE, rot, glow = if (night) .4f else 0f)
            val h = (((k.toLong() % (length / STEP).toLong() + 4000) * 73856093L xor 19349663L) and 0xffffff).toInt()
            if (k % 2 == 0) { val e = if (h % 2 == 0) 1 else -1; val sz = 1.1f + h % 7 * .16f; val far = w + 4.5f + h % 11 * 1.9f
                if (night) { val hh = 8f + h % 9 * 3.2f; if (k % 4 == 0) { set(Kit.BOX, d, e * (far + 8), hh / 2 - .3f, rgb(.03f, .035f, .06f), Vec3(9f, hh, 9f), rough = .3f); for (f in 1..3) set(Kit.BOX, d, e * (far + 3.45f), hh * f / 4, PAINT[(h + f) % PAINT.size], Vec3(.1f, .55f, 6.5f), glow = 1.5f) } }
                else if (theme == 3 || r.rough > 0 && h % 3 == 0) set(Kit.ROCK, d, e * far, .4f, if (theme == 3) rgb(.48f, .30f, .17f) else STONE, Vec3(2.4f * sz, 2.2f * sz, 2.2f * sz), h % 6f) else set(if (h % 5 < 3) Kit.ROUND else Kit.TREE, d, e * far, -.15f, if (theme == 1) rgb(.36f, .13f, .03f) else listOf(rgb(.09f, .24f, .04f), rgb(.14f, .28f, .05f), rgb(.05f, .16f, .05f))[h % 3], Vec3(sz, sz, sz), h % 6f) }
            if (k % 8 == 3) { set(Kit.CYL, d, w + 1.6f, 2.6f, STEEL, Vec3(.14f, 5.4f, .14f), metal = .6f); set(Kit.BOX, d, w + .4f, 5.2f, STEEL, Vec3(2.6f, .10f, .24f), metal = .6f); if (night) set(Kit.BOX, d, w - .5f, 5.12f, YELLOW, Vec3(.9f, .05f, .2f), glow = 3f) }
            if (abs(curve(d)) > .006f && k % 3 == 1) { val e = if (curve(d) > 0) -1 else 1; spot(d, e * (w + 1.9f), 1f)?.let { g -> box(g.pos, Vec3(1.6f, .8f, .08f), RED, g.rot, glow = if (night) .8f else .15f); text(if (curve(d) > 0) "→" else "←", g.pos + Vec3(0f, 0f, .08f), .8f, WHITE, g.rot, .9f) } }
        }
        for (l in 0..laps) { val d = l * length; spot(d, 0f, 5.2f)?.let { g -> box(g.pos, Vec3(w * 2 + 3, 1.3f, .4f), DARK, g.rot); text(if (l == laps) "MARRA" else if (l == 0) "START" else "${l + 1}-AYLANA", g.pos + g.rot.rotate(Vec3(0f, 0f, .25f)), 1.1f, WHITE, g.rot, 1f); for (e in intArrayOf(-1, 1)) set(Kit.CYL, d, e * (w + 1.2f), 2.6f, STEEL, Vec3(.3f, 5.6f, .3f), metal = .7f); for (u in 0..13) for (t in 0..1) set(Kit.BOX, d + t * .9f, -w + (u + .5f) * w / 7, -.008f, if ((u + t) % 2 == 0) WHITE else DARK, Vec3(w / 7, .02f, .9f)) } }
        for (t in things) if (!t.off && t.at - me.s in -3.6f..170f) when (t.type) {
            1 -> spot(t.at, t.x)?.let { g -> car(Pose(g.pos, g.rot * axisY(if (t.v < 0) PI.toFloat() else 0f)), PAINT[(t.s.toInt()) % PAINT.size]) }
            2 -> spot(t.at, t.x, .8f)?.let { g -> put(Kit.COIN, g.pos, GOLD, Vec3(.9f, .9f, .9f), axisY(time * 3), .9f, .25f, .25f) }
            3 -> spot(t.at, t.x, .03f)?.let { g -> for (u in 0..2) put(Kit.PRISM, g.pos + g.rot.rotate(Vec3(0f, 0f, -u * 1.1f)), CYAN, Vec3(1.9f, .9f, .04f), g.rot * FLAT, glow = 1.2f + sin(time * 8 - u) * .6f) }
            4 -> if (r.rough > 0) spot(t.at, t.x, .3f)?.let { g -> put(Kit.ROCK, g.pos, STONE, Vec3(1.5f, 1.1f, 1.4f), g.rot) } else spot(t.at, t.x, .42f)?.let { g -> put(Kit.CONE, g.pos, ORANGE, Vec3(.75f, .95f, .75f), g.rot); put(Kit.CYL, g.pos + Vec3(0f, .02f, 0f), WHITE, Vec3(.40f, .14f, .40f), g.rot) } }
        for (o in cars) { if (o.s - me.s < -3.6f) continue; val p = spot(o.s, o.x) ?: continue; val bounce = if (r.rough > 0) abs(sin(o.s * .9f)) * .10f * r.rough * min(1f, o.v / 12) else 0f; val pose = Pose(p.pos + Vec3(0f, bounce, 0f), p.rot * axisY(-o.yaw + (if (o.spin > 0) sin(o.spin * 12) * .5f else 0f)) * axisZ(if (r.kind == 1) -o.yaw * 1.6f else if (o === me) roll else 0f))
            car(pose, o.color, r.kind, r.scale, o === me && c.brake, if (r.kind == 1 || r.kind == 2) o.rider else null)
            if (r.scale < .8f && r.kind == 0) { val y = 2 * atan2(pose.rot.y, pose.rot.w); person(pose.apply(Vec3(0f, .42f, .15f)), -y, o.rider, Act.RIDE) }
            if (o.boost > 0) for (e in floatArrayOf(-.35f, .35f)) put(Kit.CONE, pose.apply(Vec3(e, .45f, 2.5f) * r.scale), if (time % .1f < .05f) CYAN else ORANGE, Vec3(.28f, 1.3f, .28f) * r.scale, pose.rot * axisX(PI.toFloat() / 2), glow = 3f)
            if (o !== me && o.s - me.s in 4f..90f) text(o.name, pose.pos + Vec3(0f, 2.3f * r.scale + .5f, 0f), .42f + (o.s - me.s) * .010f, WHITE, Quat.IDENTITY, 1f) }
        if (dust > 0) for (k in 0..5) { val u = (time * 2.2f + k / 6f) % 1f; spot(me.s - 2 - u * 4, me.x + (k % 2 - .5f) * 1.5f, .2f + u * .8f)?.let { ball(it.pos, .35f + u * .9f, if (r.drift) rgb(.5f, .5f, .52f) else groundC, 1f) } }
        if (r.police) spot(me.s + cop, me.x + 2.5f)?.let { g -> car(g, WHITE); val b = time % .4f < .2f; box(g.pos + Vec3(-.35f, 1.42f, .1f), Vec3(.5f, .16f, .3f), BLUE, g.rot, glow = if (b) 4f else .2f); box(g.pos + Vec3(.35f, 1.42f, .1f), Vec3(.5f, .16f, .3f), RED, g.rot, glow = if (b) .2f else 4f) }
        if (start > 0) text("${start.toInt() + 1}", Vec3(0f, 3.2f, -6f), 2.2f, GOLD, glow = 1.5f)
    }
    private companion object { const val N = 34; const val B = 4; const val STEP = 6f; val BOTS = listOf("Temur", "Jasur", "Laylo", "Bobur", "Diyor", "Nodira", "Aziz", "Sardor", "Kamola") }
}

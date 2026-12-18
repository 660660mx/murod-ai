package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Stadion: tribuna, chiroqlar va tomoshabinlar hamma sport o'yinida umumiy. */
abstract class Stadium(def: GameDef) : StageGame(def) {
    override val ground: Float? = null
    override val place get() = listOf(Place.MOUNTAIN, Place.DUSK, Place.CITY, Place.SWEET, Place.CITY)[stage]
    override val haze get() = listOf(Vec3(.60f, .72f, .82f), Vec3(.66f, .38f, .28f), Vec3(.06f, .07f, .13f), Vec3(.82f, .72f, .66f), Vec3(.06f, .07f, .13f))[stage]
    override val light get() = if (place == Place.CITY) Vec3(1.4f, 1.42f, 1.5f) else Vec3(1.5f, 1.4f, 1.22f)
    protected var cheer = 0f
    protected fun stands(z: Float, w: Float, y: Float = 0f) {
        for (r in 0..4) { box(Vec3(0f, y + .5f + r * .75f, z - r * 1.1f), Vec3(w, 1f + r * .02f, 1.1f), if (r % 2 == 0) rgb(.14f, .16f, .22f) else rgb(.11f, .13f, .18f)); val n = min(26, (w / 1.5f).toInt()); for (k in 0 until n) { val h = (k * 7919 + r * 131) % 97; if (h % 7 == 0) continue; val p = Vec3((k - (n - 1) / 2f) * w / n, y + 1.25f + r * .75f + (if (cheer > 0) .22f * abs(sin(time * 9 + h)) else .02f * sin(time * 2 + h)), z - r * 1.1f + .1f); put(Kit.LIMB, p, PAINT[h % 10], Vec3(.50f, .75f, .36f), rough = .9f); ball(p + Vec3(0f, .50f, 0f), .32f, Look.SKINS[h % 4], .8f) } }
        for (e in intArrayOf(-1, 1)) { limb(Vec3(e * w * .42f, y, z - 6f), Vec3(e * w * .42f, y + 11f, z - 6f), .16f, STEEL); put(Kit.SOFT, Vec3(e * w * .42f, y + 11.4f, z - 5.9f), WHITE, Vec3(3f, 1.6f, .4f), axisX(.25f), glow = if (place == Place.CITY) 3.5f else .6f) }
    }
    protected fun shadowDot(p: Vec3, r: Float, y: Float = .02f) = put(Kit.CYL, Vec3(p.x, y, p.z), rgb(.015f, .03f, .015f), Vec3(r, .01f, r), rough = 1f)
    protected fun meter(p: Vec3, k: Float, good: ClosedFloatingPointRange<Float>, rot: Quat = camera.rot, h: Float = 1.6f) { put(Kit.SOFT, p, DARK, Vec3(.22f, h + .1f, .06f), rot); box(p + rot.rotate(Vec3(0f, (((good.start + good.endInclusive) / 2) - .5f) * h, .035f)), Vec3(.18f, (good.endInclusive - good.start) * h, .02f), GREEN, rot, glow = 1f); box(p + rot.rotate(Vec3(0f, (k.coerceIn(0f, 1f) - .5f) * h, .05f)), Vec3(.28f, .05f, .03f), GOLD, rot, glow = 3f) }
}

/** Penalti: navbat bilan tepasiz va darvozani qo'llaringiz bilan qo'riqlaysiz. */
class Penalty(def: GameDef) : Stadium(def) {
    override val needWide get() = .42f; override val needTall get() = .34f; override val shadow get() = 6f to 8f
    override val camera get() = if (keep) look(Vec3(0f, 1.75f, 2.6f), Vec3(0f, 1.05f, -8f)) else look(Vec3(0f, 1.9f, 4.4f), Vec3(0f, 1.15f, -8f))
    private var keep = false; private var ball = ZERO; private var from = ZERO; private var to = ZERO; private var t = -1f; private var dur = .7f; private var power = 0f; private var aim = Vec3(0f, 1.2f, GZ); private var gk = 0f; private var gkTo = 0f; private var gkY = 0f; private var mine = 0; private var his = 0; private var kick = 0; private var msg = ""; private var msgT = 0f; private var wait = 1.2f; private val rounds get() = intArrayOf(3, 4, 5, 5, 6)[stage]; private var curve = 0f; private var charging = false; private var saved = false; private val hands = arrayOf(Vec3(-.4f, 1.2f, 0f), Vec3(.4f, 1.2f, 0f))
    /** Yuzma-yuz: bir telefon tepadi, ikkinchisi darvozani qo'llari bilan qo'riqlaydi, keyin almashadi. Natijani darvozabon tomoni hal qiladi. */
    private val duel get() = netSeats.size == 2
    private var res = -1; private var incoming: FloatArray? = null
    val tally get() = mine to his
    val debug get() = "keep=$keep t=$t wait=$wait res=$res inc=${incoming != null} st=$state kick=$kick ch=$charging p=$power m=$mine h=$his"
    override val live get() = if (duel) "%.2f".format(java.util.Locale.US, if (keep) (hands[0].x + hands[1].x) / 2 / 2.1f else 9f) else null
    override fun receive(from: Int, data: String) {
        if (!duel) return; val f = data.split('|'); val n = f.getOrNull(1)?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: emptyList()
        when (f[0]) { "k" -> if (n.size == 5) incoming = n.toFloatArray(); "r" -> if (n.size == 2 && n[0].toInt() == kick) res = n[1].toInt() }
    }
    override fun build() { mine = 0; his = 0; kick = 0; keep = false; msgT = 0f; setup() }
    private fun setup() { res = -1; if ((incoming?.get(0)?.toInt() ?: kick) < kick) incoming = null; keep = (kick % 2 == 1) != (duel && mySeat == 1); ball = if (keep) Vec3(0f, .18f, -11f) else Vec3(0f, .18f, 0f); t = -1f; power = 0f; charging = false; gk = 0f; gkTo = 0f; gkY = 0f; wait = if (keep) 1.6f else .5f; saved = false }
    private fun shout(s: String) { msg = s; msgT = 1.5f }
    private var seated = false
    override fun play(i: GameInput) {
        if (duel && !seated) { seated = true; setup() } // o'rindiqlar o'yin yaratilgandan keyin ma'lum bo'ladi
        val dt = i.dt; msgT -= dt; cheer = max(0f, cheer - dt)
        if (!keep) {
            if (t < 0) { wait -= dt; if (c.on) aim = lerp(aim, Vec3(c.x * 4.3f, 1.35f + c.y * 1.9f, GZ), min(1f, dt * 16)); gk = sin(time * (1.1f + heat)) * .8f; if (wait > 0) return; if (c.act) { charging = true; power = min(1f, power + dt * .95f) }; if (charging && (c.release || !c.act || power >= 1f)) { val wild = max(0f, power - .86f) * 7; val weak = max(0f, .35f - power) * 2; from = ball; to = Vec3(aim.x * (1 - weak * .4f) + (rnd.nextFloat() - .5f) * wild * .6f, max(.15f, aim.y * (1 - weak) + wild * .8f), GZ); t = 0f; dur = 1.02f - power * .50f; curve = (rnd.nextFloat() - .5f) * .6f; play(Sound.BALL); if (duel) send?.invoke("k|" + listOf(kick.toFloat(), to.x, to.y, dur, curve).joinToString(",") { "%.3f".format(java.util.Locale.US, it) }); val guess = rnd.nextFloat() < .34f + heat * .42f; gkTo = if (guess) to.x.coerceIn(-3.2f, 3.2f) else if (rnd.nextBoolean()) -2.6f else 2.6f; gkY = if (guess) to.y else rnd.nextFloat() * 1.6f } }
            else { if (duel && t + dt / dur >= 1f && res < 0) { t = .999f; goal = "Darvozabon javobini kutyapmiz…"; return }
                if (duel) rivals.values.firstOrNull()?.data?.toFloatOrNull()?.takeIf { it < 5f }?.let { gkTo = (-it * 3.0f).coerceIn(-3.2f, 3.2f) }
                t += dt / dur; val k = min(1f, t); ball = lerp(from, to, k) + Vec3(sin(k * PI.toFloat()) * curve, sin(k * PI.toFloat()) * .5f, 0f); gk += (gkTo - gk) * min(1f, dt * (3.1f + heat * 2.2f)); if (t >= 1f && wait <= 0) { wait = 1.5f; val inside = if (duel) res == 1 || abs(to.x) < 3.55f && to.y < 2.38f else abs(to.x) < 3.55f && to.y < 2.38f; val hit = if (duel) res == 0 && inside else abs(to.x - gk) < .85f && to.y < 2.35f; if (inside && !hit) { mine++; add(70); cheer = 1.6f; shout("GOL!"); play(Sound.WIN) } else { shout(if (!inside) "Tashqariga!" else "Darvozabon ushladi!"); play(Sound.WOOD) }; saved = hit && inside } else if (t >= 1f) { if (!saved && abs(to.x) < 3.55f && to.y < 2.38f) ball = Vec3(to.x, max(.18f, to.y - (1.5f - wait) * 3f), GZ - .8f); wait -= dt; if (wait <= .05f) done() } }
        } else {
            val hs = listOf(if (c.on) c.x to c.y else null, if (c.on2) c.x2 to c.y2 else null); for (k in 0..1) { val h = hs[k] ?: (if (c.on) c.x + .12f to c.y else null); if (h != null) hands[k] = lerp(hands[k], Vec3(h.first * 2.1f, 1.15f + h.second * 1.15f, .35f), min(1f, dt * 20)) }
            if (t < 0) { wait -= dt; val k0 = incoming
                if (duel) { if (k0 != null && k0[0].toInt() == kick) { incoming = null; from = ball; to = Vec3(-k0[1] * 2.9f / 3.66f, k0[2], .35f); t = 0f; dur = k0[3] + .25f; curve = -k0[4]; play(Sound.BALL); res = if (abs(k0[1]) < 3.55f && k0[2] < 2.38f) -1 else 0 } }
                else if (wait <= 0) { from = ball; to = Vec3((rnd.nextFloat() - .5f) * 2 * (1.2f + heat * .7f), .35f + rnd.nextFloat() * (1.3f + heat * .4f), .35f); t = 0f; dur = 1.30f - heat * .55f; curve = (rnd.nextFloat() - .5f) * (1f + heat * 2); play(Sound.BALL) } }
            else if (!saved) { t += dt / dur; val k = min(1f, t); ball = lerp(from, to, k) + Vec3(sin(k * PI.toFloat()) * curve, sin(k * PI.toFloat()) * .7f, 0f); if (k > .90f && res != 0 && hands.any { hypot(it.x - ball.x, it.y - ball.y) < .52f }) { saved = true; wait = 1.4f; add(60); cheer = 1.6f; shout("Ushladingiz!"); play(Sound.WIN); t = 1f; if (duel) send?.invoke("r|$kick,0") } else if (t >= 1f) { saved = true; wait = 1.4f; if (duel && res == 0) { shout("Tashqariga!"); send?.invoke("r|$kick,0") } else { his++; shout("Gol o‘tkazildi"); play(Sound.WOOD); if (duel) send?.invoke("r|$kick,1") } } }
            else { wait -= dt; if (wait <= 0) done() }
        }
        goal = "Siz $mine : $his raqib  ·  ${min(rounds, kick / 2 + 1)} / $rounds  ·  " + if (keep) "qo‘llaringiz bilan to‘pni to‘sing" else "chimchilab kuch yig‘ing, qo‘yib yuboring"
    }
    private fun done() { kick++; if (kick >= rounds * 2 && mine != his || kick % 2 == 0 && abs(mine - his) > rounds - kick / 2) { if (mine > his) win(250 + (mine - his) * 50) else lose() } else setup() }
    override fun paint(i: GameInput) {
        for (k in 0..9) box(Vec3(0f, -.1f, 6f - k * 4f), Vec3(90f, .2f, 4f), if (k % 2 == 0) rgb(.07f, .24f, .05f) else rgb(.09f, .29f, .065f), rough = 1f); stands(-19f, 46f)
        if (!keep) goalFrame(GZ, -1f) else { for (e in intArrayOf(-1, 1)) limb(Vec3(e * 2.9f, 0f, .5f), Vec3(e * 2.9f, 2.75f, .5f), .07f, WHITE); limb(Vec3(-2.9f, 2.75f, .5f), Vec3(2.9f, 2.75f, .5f), .07f, WHITE) }
        box(Vec3(0f, .005f, -5.5f), Vec3(14f, .01f, .10f), WHITE); for (e in intArrayOf(-1, 1)) box(Vec3(e * 7f, .005f, -8f), Vec3(.10f, .01f, 5.4f), WHITE)
        val r = if (t < 0) 0f else t * 14; shadowDot(ball, .5f); put(Kit.SMOOTH, ball, WHITE, Vec3(.40f, .40f, .40f), axisX(-r), rough = .35f); for (k in 0..5) { val a = k * 1.05f; put(Kit.BALL, ball + axisX(-r).rotate(Vec3(cos(a) * .12f * (if (k < 3) 1 else -1), sin(a) * .16f, .12f * (if (k % 2 == 0) 1 else -1))), DARK, Vec3(.13f, .13f, .13f)) }
        if (!keep) { val dive = if (t > 0) ((gkTo - gk) * .5f).coerceIn(-1f, 1f) else 0f; val up = if (t > .2f) min(1f, gkY * .4f) else 0f; person(Vec3(gk, up * .6f, GZ + .6f), PI.toFloat(), KEEPER, if (t > 0 && abs(dive) > .05f) Act.JUMP else Act.BLOCK, min(1f, max(0f, t)))
            if (t < 0) { put(Kit.RING, aim, if (charging) ORANGE else GOLD, Vec3(.9f, .9f, .9f) * (1f + power * .3f), glow = 3f); ball(aim, .14f, GOLD, glow = 3f); meter(camera.apply(Vec3(.62f, -.1f, -2.4f)), power, .45f..0.86f) } }
        else { person(Vec3(if (t < 0) -.9f + min(1f, 1.6f - wait) * .5f else -.35f, 0f, -11.7f + (if (t < 0) min(1f, 1.6f - wait) * .4f else .5f)), PI.toFloat(), STRIKER, if (t < 0) Act.RUN else Act.KICK, if (t < 0) time * 1.2f % 1f else min(1f, t * 2)); for ((k, h) in hands.withIndex()) glove(h, k == 0); if (t > 0 && !saved) put(Kit.RING, Vec3(to.x, to.y, .3f), RED, Vec3(1f, 1f, 1f) * (1.6f - t * .6f), glow = 2f) }
        if (msgT > 0) text(msg, camera.apply(Vec3(0f, .32f, -2.2f)), .28f, GOLD, camera.rot, 1.6f, 1.6f)
    }
    private fun glove(p: Vec3, l: Boolean) { val m = if (l) -1f else 1f; put(Kit.SOFT, p, ORANGE, Vec3(.30f, .30f, .13f), axisZ(-m * .2f), rough = .7f); for (k in 0..3) limb(p + Vec3((k - 1.5f) * .072f, .14f, 0f), p + Vec3((k - 1.5f) * .088f, .32f - abs(k - 1.5f) * .03f, 0f), .036f, WHITE); limb(p + Vec3(-m * .14f, 0f, 0f), p + Vec3(-m * .25f, .12f, 0f), .038f, WHITE); limb(p + Vec3(0f, -.16f, .02f), p + Vec3(m * .12f, -.55f, .3f), .075f, BLUE) }
    private fun goalFrame(z: Float, s: Float) { for (e in intArrayOf(-1, 1)) { limb(Vec3(e * 3.66f, 0f, z), Vec3(e * 3.66f, 2.44f, z), .07f, WHITE); limb(Vec3(e * 3.66f, 2.44f, z), Vec3(e * 3.66f, 0f, z + s * 1.8f), .03f, WHITE) }; limb(Vec3(-3.66f, 2.44f, z), Vec3(3.66f, 2.44f, z), .07f, WHITE); for (k in -9..9) limb(Vec3(k * .4f, 2.4f, z), Vec3(k * .4f, 0f, z + s * 1.8f), .009f, INKW); for (k in 0..6) limb(Vec3(-3.66f, 2.4f - k * .4f, z + s * k * .3f), Vec3(3.66f, 2.4f - k * .4f, z + s * k * .3f), .009f, INKW) }
    private companion object { const val GZ = -10f; val KEEPER = Look(Look.SKINS[1], YELLOW, DARK, DARK); val STRIKER = Look(Look.SKINS[0], RED, WHITE, DARK) }
}

/** To'r ustidan o'yin: 0 — voleybol, 1 — tennis. O'yinchi qo'l ortidan yuguradi, to'p yaqin kelsa o'zi uradi. */
class NetSport(def: GameDef, private val kind: Int) : Stadium(def) {
    private val vol get() = kind == 0; private val W = if (kind == 0) 4.2f else 4.0f; private val L = if (kind == 0) 7.5f else 10f; private val net = if (kind == 0) 2.35f else 1.0f; private val g = if (kind == 0) 6.5f else 8.2f
    override val needWide get() = .42f; override val needTall get() = .36f; override val shadow get() = 8f to 10f; override val camera get() = look(Vec3(x * .35f, 4.9f, L + 5.4f), Vec3(x * .25f, .9f, -2.2f))
    private var x = 0f; private var z = 5f; private var fx = 0f; private var fz = -5f; private var b = ZERO; private var v = ZERO; private var from = 0; private var flying = false; private var wait = 1f; private var a1 = 0; private var a2 = 0; private var need = 5; private var swing = 1f; private var fs = 1f; private var msg = ""; private var msgT = 0f; private var rally = 0; private var serve = 0; private var land = ZERO; private var trail = ArrayDeque<Vec3>(); private var sx = 0f; private var err = 0f
    /** Yuzma-yuz: ikki telefon, har biri o'zini yaqin tomonda ko'radi; raqib tomoni ko'zgudek aks etadi. */
    private val duel get() = netSeats.size == 2
    val tally get() = a1 to a2
    override val live get() = if (duel) "%.2f,%.2f".format(java.util.Locale.US, x, z) else null
    /** Zarba ma'lumoti raqibga: u tomonda koordinatalar teskari (x, z → −x, −z). Ochkoni to'pni qabul qiluvchi hal qiladi. */
    override fun receive(from: Int, data: String) {
        if (!duel) return; val f = data.split('|'); val n = f.getOrNull(1)?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: emptyList()
        when (f[0]) {
            "h" -> if (n.size == 8) { b = Vec3(-n[0], n[1], -n[2]); v = Vec3(-n[3], n[4], -n[5]); land = Vec3(-n[6], 0f, -n[7]); this.from = 1; flying = true; rally++; fs = 0f; wait = 0f; play(if (vol) Sound.BALL else Sound.WOOD) }
            "pt" -> n.firstOrNull()?.let { point(1 - it.toInt(), if (it.toInt() == 0) "Raqib ochkosi" else "Sizning ochkongiz!", false) }
        }
    }
    private fun sendHit() { if (duel) send?.invoke("h|" + listOf(b.x, b.y, b.z, v.x, v.y, v.z, land.x, land.z).joinToString(",") { "%.4f".format(java.util.Locale.US, it) }) }
    override fun pilot(v0: View3): Pilot { val tx = if (flying && v.z > 0) land.x else 0f; return Pilot((tx / (W * 1.15f)).coerceIn(-1f, 1f), 0f, !flying && serve == 0 && time % .6f < .3f) }
    override fun build() { a1 = 0; a2 = 0; need = intArrayOf(4, 5, 6, 7, 8)[stage]; serve = if (duel && mySeat == 1) 1 else 0; x = 0f; z = L * .7f; fx = 0f; fz = -L * .7f; start() }
    private fun start() { flying = false; wait = 1.1f; rally = 0; trail.clear(); b = if (serve == 0) Vec3(x, 1.4f, L * .85f) else Vec3(fx, 1.4f, -L * .85f); v = ZERO; from = serve }
    private fun shoot(p: Vec3, to: Vec3, top: Float, who: Int) { val h = max(top, max(p.y, net) + .4f); val up = sqrt(2 * g * (h - p.y)); val T = up / g + sqrt(2 * (h - .1f) / g); v = Vec3((to.x - p.x) / T, up, (to.z - p.z) / T); b = p; from = who; land = to; flying = true; rally++; play(if (vol) Sound.BALL else Sound.WOOD) }
    private var seated = false
    override fun play(i: GameInput) {
        if (duel && !seated) { seated = true; serve = if (mySeat == 1) 1 else 0; start() }
        val dt = i.dt; msgT -= dt; cheer = max(0f, cheer - dt); swing += dt * 2.6f; fs += dt * 2.6f; if (c.on) { val w = c.x * W * 1.15f; x += (w - x) * min(1f, dt * 9.5f) }; sx = c.x
        // Oldinga-orqaga yugurish avtomatik: e'tibor faqat chap-o'ngda.
        val mineBall = flying && v.z > 0; z += ((if (mineBall) land.z.coerceIn(1.6f, L) + .3f else L * .66f) - z) * min(1f, dt * 4.4f)
        if (!flying) { wait -= dt; b = if (serve == 0) Vec3(x + .3f, 1.5f, L * .85f) else Vec3(fx, 1.5f, -L * .85f); if (serve == 0) z = L * .88f else fz = -L * .88f; if (wait <= 0 && (serve == 1 && !duel || serve == 0 && (c.press || wait < -2.5f))) { if (serve == 0) { swing = 0f; shoot(b + Vec3(0f, .6f, 0f), Vec3(sx * W * .8f, 0f, -L * .62f), net + 2.3f, 0); sendHit() } else { fs = 0f; shoot(b + Vec3(0f, .6f, 0f), Vec3((rnd.nextFloat() - .5f) * W * 1.1f, 0f, L * .6f), net + 2.5f, 1) } }; info(); return }
        trail += b; while (trail.size > 9) trail.removeFirst(); v += Vec3(0f, -g * dt, 0f); val o = b; b += v * dt
        if (o.z * b.z < 0 && b.y < net) { point(1 - from, "To‘rga tegdi"); return }
        if (duel) { rivals.values.firstOrNull()?.data?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 2 }?.let { (rx, rz) -> fx += (-rx - fx) * min(1f, dt * 10); fz += (-rz - fz) * min(1f, dt * 10) } }
        else if (v.z < 0) { val sp = (2.7f + heat * 2.9f) * (if (vol) 1f else 1.2f); val tx = land.x + err; fx += (tx - fx).coerceIn(-sp * dt, sp * dt); fz += (land.z.coerceIn(-L, -1.5f) - .3f - fz).coerceIn(-sp * dt, sp * dt) } else fx += (-fx * .3f) * dt
        val ready = if (vol) v.y < 0 && b.y < 2.3f && b.y > .5f else v.y < 0 && b.y < 1.35f
        if (v.z > 0 && ready && b.z > .8f && hypot(b.x - x, (b.z - z) * .7f) < (if (vol) 1.25f else 1.45f)) { swing = 0f; val smash = c.act && b.y > (if (vol) 1.7f else .6f); val off = (b.x - x) * .9f; val to = Vec3((sx * W * .95f + off).coerceIn(-W * .93f, W * .93f), 0f, -L * (if (smash) .86f else .55f + rnd.nextFloat() * .28f)); shoot(b, to, if (smash) net + .55f else net + 1.5f - heat * .4f, 0); sendHit(); if (smash) play(Sound.CRASH); add(6); err = (rnd.nextFloat() - .5f) * (2.3f - heat * 1.7f) * (if (smash) 1.8f else 1f) + (if (rnd.nextFloat() < .10f - heat * .07f) 2f else 0f) }
        else if (!duel && v.z < 0 && ready && b.z < -.8f && hypot(b.x - fx, (b.z - fz) * .7f) < 1.15f) { fs = 0f; val w = W * (.35f + heat * .55f); shoot(b, Vec3((rnd.nextFloat() * 2 - 1) * w, 0f, L * (.45f + rnd.nextFloat() * .4f)), net + 1.9f - heat * .9f, 1) }
        if (flying && b.y < .12f) { val inside = abs(b.x) < W + .2f && abs(b.z) < L + .25f; point(if (inside) (if (b.z > 0) 1 else 0) else 1 - from, if (!inside) "Chiziqdan tashqari" else if (b.z > 0) "Raqib ochkosi" else "Sizning ochkongiz!") }; info()
    }
    private fun info() { goal = "Siz $a1 : $a2 raqib  ·  $need gacha  ·  " + if (!flying && serve == 0) "to‘pni kiritish: chimchilang" else "qo‘lni suring; chimchilab ursangiz — kuchli zarba" }
    private fun point(w: Int, s: String, local: Boolean = true) {
        // Yuzma-yuz: ochkoni faqat to'pni qabul qilgan tomon hal qiladi; urgan tomon uning xabarini kutadi.
        if (duel && local) { if (from == 0) { flying = false; wait = 99f; return }; send?.invoke("pt|$w") }
        if (w == 0) { a1++; add(45 + min(rally, 12) * 3); cheer = 1.4f; play(Sound.WIN) } else { a2++; play(Sound.TICK) }; msg = s; msgT = 1.2f; serve = w; if (a1 >= need && a1 - a2 >= min(2, stage)) win(250 + (a1 - a2) * 30) else if (a2 >= need && a2 - a1 >= min(2, stage)) lose() else start() }
    override fun paint(i: GameInput) {
        val c1 = if (vol) (if (stage % 2 == 0) SAND else rgb(.50f, .28f, .12f)) else listOf(rgb(.08f, .24f, .50f), rgb(.48f, .18f, .08f), rgb(.10f, .34f, .12f), rgb(.08f, .24f, .50f), rgb(.20f, .10f, .36f))[stage]; box(Vec3(0f, -.15f, 0f), Vec3(80f, .2f, 80f), floatArrayOf(c1[0] * .55f, c1[1] * .6f, c1[2] * .55f, 1f)); box(Vec3(0f, -.04f, 0f), Vec3(W * 2 + 1.6f, .08f, L * 2 + 2.6f), c1, rough = .7f); for (e in intArrayOf(-1, 1)) { box(Vec3(e * W, .003f, 0f), Vec3(.08f, .012f, L * 2), WHITE); box(Vec3(0f, .003f, e * L), Vec3(W * 2, .012f, .08f), WHITE); box(Vec3(0f, .003f, e * L * .42f), Vec3(W * 2, .012f, .05f), WHITE); limb(Vec3(e * (W + .5f), 0f, 0f), Vec3(e * (W + .5f), net + .06f, 0f), .06f, STEEL) }
        val lo = if (vol) net - 1f else 0f; for (k in 0..24) limb(Vec3((k / 12f - 1) * (W + .5f), lo, 0f), Vec3((k / 12f - 1) * (W + .5f), net, 0f), .008f, INKW); for (k in 0..5) limb(Vec3(-W - .5f, lerp(lo, net, k / 5f), 0f), Vec3(W + .5f, lerp(lo, net, k / 5f), 0f), if (k == 5) .035f else .008f, WHITE); stands(-L - 5f, 34f)
        val run = time * 1.3f % 1f; val me = if (swing < 1) (if (vol) (if (c.act) Act.PUNCH else Act.BLOCK) else Act.SWING) else if (flying && v.z > 0 && abs(land.x - x) > .3f || abs(c.x * W * 1.15f - x) > .3f) Act.RUN else Act.IDLE; person(Vec3(x, 0f, z), 0f, ME, me, if (swing < 1) swing else run, 0); person(Vec3(fx, 0f, fz), PI.toFloat(), FOE, if (fs < 1) (if (vol) Act.BLOCK else Act.SWING) else if (flying && v.z < 0) Act.RUN else Act.IDLE, if (fs < 1) fs else run); if (!vol) { racket(Vec3(x + .55f, 1.05f, z - .35f), if (swing < 1) swing else 0f, 1f); racket(Vec3(fx - .55f, 1.05f, fz + .35f), if (fs < 1) fs else 0f, -1f) }
        val d = if (vol) .34f else .17f; put(Kit.SMOOTH, b, if (vol) WHITE else rgb(.75f, .90f, .10f), Vec3(d, d, d), axisX(time * 6), rough = .5f, glow = .2f); if (vol) for (k in 0..1) put(Kit.RING, b, if (k == 0) BLUE else GOLD, Vec3(d * 1.01f, d * 1.01f, d * .6f), axisX(time * 6) * axisY(k * 1.57f)); shadowDot(b, d * 1.5f); for ((k, p) in trail.withIndex()) ball(p, d * .5f * k / 9f, WHITE, glow = 1f); if (flying && v.z > 0) put(Kit.RING, Vec3(land.x, .02f, land.z), GOLD, Vec3(1.5f, 1.5f, 1f), FLAT, glow = 2f); put(Kit.RING, Vec3(x, .02f, z), CYAN, Vec3(1.2f, 1.2f, .6f), FLAT, glow = 1f); if (msgT > 0) text(msg, camera.apply(Vec3(0f, 1.0f, -6f)), .55f, GOLD, camera.rot, 1.5f, 4.4f)
    }
    private fun racket(p: Vec3, k: Float, s: Float) { val q = axisX(-s * (.5f - k * 1.6f)); limb(p + q.rotate(Vec3(0f, -.1f, 0f)), p + q.rotate(Vec3(0f, .30f, 0f)), .02f, DARK); put(Kit.RING, p + q.rotate(Vec3(0f, .52f, 0f)), RED, Vec3(.36f, .46f, .5f), q); for (m in -2..2) limb(p + q.rotate(Vec3(m * .055f, .34f, 0f)), p + q.rotate(Vec3(m * .055f, .70f, 0f)), .003f, WHITE) }
    private companion object { val ME = Look(Look.SKINS[0], BLUE, WHITE, DARK); val FOE = Look(Look.SKINS[2], RED, DARK, rgb(.20f, .10f, .03f)) }
}

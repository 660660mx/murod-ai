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

// ======================== Otishma ========================

enum class Fire { TEAM, SQUAD, ROYALE, SNIPER, ZOMBIE, TARGETS, HOSTAGE, HOLD, MECH, DEFEND }

/**
 * Birinchi shaxsdan otish. Nishon belgisi qo'l ortidan yuradi va raqibga yaqinlashganda o'zi yopishadi;
 * chimchilab turilsa o'q uziladi. Pana joyga o'tish va yurish avtomatik: e'tibor faqat nishonda.
 */
class Shooter(def: GameDef, private val mode: Fire) : StageGame(def) {
    private val theme get() = when (mode) { Fire.ZOMBIE -> listOf(4, 2, 4, 2, 4)[stage]; Fire.MECH, Fire.DEFEND -> listOf(3, 1, 3, 4, 3)[stage]; Fire.TARGETS -> 0; else -> listOf(0, 1, 2, 5, 1)[stage] }
    override val place get() = when (theme) { 0 -> Place.MOUNTAIN; 1 -> Place.DUSK; 2 -> Place.CITY; 3 -> Place.SPACE; 4 -> Place.CAVE; else -> Place.SWEET }
    override val haze get() = when (theme) { 0 -> Vec3(.60f, .70f, .76f); 1 -> Vec3(.60f, .34f, .24f); 2 -> Vec3(.05f, .06f, .11f); 3 -> Vec3(.06f, .05f, .12f); 4 -> Vec3(.10f, .17f, .13f); else -> Vec3(.82f, .68f, .52f) }
    override val light get() = if (theme == 2 || theme == 3) Vec3(.95f, 1f, 1.25f) else if (theme == 4) Vec3(.8f, 1.0f, .8f) else Vec3(1.5f, 1.36f, 1.15f)
    override val ground: Float? = null
    private val zoom get() = if (mode == Fire.SNIPER) .55f else 1f
    override val needWide get() = .36f * zoom; override val needTall get() = .42f * zoom
    override val shadow get() = 9f to 10f
    private var sway = 0f; private var shot = 0f; private var hurt = 0f; private var walk = 0f
    override val camera get() = Pose(Vec3(sin(time * 60) * hurt * .05f, 1.62f + abs(sin(walk * 5)) * .05f, 0f), axisY(-sway * .22f) * axisX(sway * 0f - .02f + shot * .012f))

    private class Foe(var x: Float, var z: Float, val look: Look, val kind: Int, var hp: Float) { var y = 0f; var out = 0f; var t = 0f; var fire = 0f; var dead = 0f; var aim = 0f; var hit = 0f; val hp0 = hp; var cover = 0f; var home = x; var friend = false; val ph = x * 3 + z }
    private val foes = ArrayList<Foe>(); private class Wall(val p: Vec3, val s: Vec3, val c: FloatArray, val kind: Int = Kit.BOX); private val walls = ArrayList<Wall>(); private class Fx(val p: Vec3, val v: Vec3, var t: Float, val c: FloatArray, val d: Float); private val fx = ArrayList<Fx>()
    private class Round(var p: Vec3, val v: Vec3, var t: Float); private val rounds = ArrayList<Round>()
    private var hp = 100f; private var ammo = 30; private var reload = 0f; private var gap = 0f; private var kills = 0; private var need = 10; private var spawnIn = 0f; private var alive = 100; private var base = 100f; private var mates = 0; private var score1 = 0; private var score2 = 0; private var combo = 0; private var comboT = 0f; private var locked: Foe? = null; private var cross = ZERO; private var aimX = 0f; private var aimY = 0f
    private val clip get() = when (mode) { Fire.SNIPER -> 5; Fire.MECH, Fire.DEFEND -> 80; else -> 30 }

    override fun build() {
        foes.clear(); walls.clear(); fx.clear(); rounds.clear(); hp = 100f; ammo = clip; reload = 0f; kills = 0; spawnIn = 1f; alive = 100; base = 100f; score1 = 0; score2 = 0; combo = 0; walk = 0f; hurt = 0f; shot = 0f
        need = when (mode) { Fire.TARGETS -> 18 + stage * 5; Fire.SNIPER -> 7 + stage * 2; Fire.ZOMBIE -> 16 + stage * 7; Fire.ROYALE -> 12 + stage * 3; Fire.TEAM -> 5; Fire.HOSTAGE -> 12 + stage * 3; else -> 14 + stage * 5 }
        left = when (mode) { Fire.TARGETS -> 50f; Fire.SNIPER -> 85f; Fire.TEAM -> 150f; Fire.HOLD, Fire.DEFEND -> 60f + stage * 12; else -> 110f + stage * 10 }
        val w = if (theme == 4) rgb(.12f, .13f, .12f) else if (theme == 3) rgb(.20f, .22f, .30f) else if (theme == 5) rgb(.52f, .38f, .22f) else if (theme == 1) rgb(.34f, .20f, .13f) else rgb(.34f, .35f, .36f)
        if (mode != Fire.TARGETS) for (k in 0 until 11) { val a = -1 + 2f * k / 10; val z = -9f - rnd.nextFloat() * 22; walls += if (rnd.nextInt(3) == 0) Wall(Vec3(a * z * -.44f, .55f, z), Vec3(1.0f, 1.1f, 1.0f), rgb(.36f, .20f, .09f), Kit.SOFT) else Wall(Vec3(a * z * -.44f, .58f, z), Vec3(2f + rnd.nextFloat() * 1.4f, 1.16f, .55f), w) }
        for (k in 0 until 9) { val e = if (k % 2 == 0) -1 else 1; val z = -14f - k * 5f; val h = 4f + rnd.nextFloat() * 7; walls += Wall(Vec3(e * (12f + rnd.nextFloat() * 9), h / 2, z), Vec3(6f, h, 7f), if (rnd.nextBoolean()) w else floatArrayOf(w[0] * .7f, w[1] * .7f, w[2] * .75f, 1f)) }
        for (k in 0..5) walls += Wall(Vec3((k - 2.5f) * 13, 5f, -58f), Vec3(12f, 8f + rnd.nextFloat() * 9, 8f), w)
        goal = ""
    }
    private fun spawn() {
        val r = rnd; val w = walls.filter { it.p.y < 1f }
        when (mode) {
            Fire.TARGETS -> { val f = Foe((r.nextFloat() - .5f) * 8.5f, -9f - r.nextFloat() * 14, Look.random(r), if (r.nextInt(5) == 0 && stage > 0) 6 else 5, 1f); f.y = .6f + r.nextFloat() * 2.4f; f.friend = f.kind == 6; foes += f }
            Fire.ZOMBIE -> { val z = -26f - r.nextFloat() * 10; val boss = stage == 4 && kills > need - 3 && foes.none { it.kind == 3 && it.hp0 > 200 }; foes += Foe((r.nextFloat() - .5f) * 18, z, Look(rgb(.22f, .34f, .16f), rgb(.16f, .13f, .10f), rgb(.10f, .10f, .12f), DARK, 2, if (boss) 1.9f else .92f + r.nextFloat() * .2f), 3, if (boss) 420f else 40f + stage * 12) }
            Fire.MECH -> { val big = r.nextInt(4) == 0; foes += Foe((r.nextFloat() - .5f) * 17, -22f - r.nextFloat() * 12, Look(STEEL, PAINT[r.nextInt(5)], DARK, DARK, 3, if (big) 2.3f else 1.5f, .8f), 4, if (big) 190f else 90f) }
            Fire.DEFEND -> if (r.nextBoolean()) { val f = Foe((r.nextFloat() - .5f) * 20, -32f, Look.random(r), 7, 45f); f.y = 4f + r.nextFloat() * 5; foes += f } else foes += Foe((r.nextFloat() - .5f) * 20, -30f, Look(rgb(.20f, .08f, .30f), rgb(.28f, .07f, .36f), rgb(.10f, .04f, .16f), DARK, 2, 1.15f), 3, 60f + stage * 10)
            else -> { val c0 = w.filter { q -> foes.none { it.dead == 0f && abs(it.home - q.p.x) < 1.5f && abs(it.z - q.p.z) < 2f } }.randomOrNull(r) ?: return; val far = mode == Fire.SNIPER; val z = if (far) c0.p.z * 1.5f - 14 else c0.p.z - .9f; val f = Foe(c0.p.x * (if (far) 1.3f else 1f), z, Look(Look.SKINS[r.nextInt(4)], listOf(rgb(.35f, .06f, .05f), rgb(.28f, .20f, .10f), rgb(.16f, .18f, .20f))[r.nextInt(3)], rgb(.10f, .10f, .11f), rgb(.12f, .12f, .10f), 1), if (far) 2 else 1, if (stage == 4 && r.nextInt(5) == 0) 130f else 60f + stage * 8)
                if (mode == Fire.HOSTAGE && r.nextInt(4) == 0) { foes += Foe(f.x, f.z, Look(Look.SKINS[r.nextInt(4)], rgb(.75f, .74f, .70f), rgb(.12f, .20f, .42f), rgb(.05f, .03f, .02f), 0), 1, 1f).apply { friend = true; t = -r.nextFloat() } } else foes += f.apply { t = -r.nextFloat() } }
        }
    }
    private fun center(f: Foe) = Vec3(f.x, when (f.kind) { 5, 6, 7 -> f.y; 1 -> lerp(.55f, 1.28f, f.out); else -> 1.25f * f.look.size }, f.z)
    private fun hurt(d0: Float) { val d = d0 * (if (mode == Fire.DEFEND) .40f else if (mode == Fire.HOLD || mode == Fire.MECH) .62f else 1f); if (mode == Fire.DEFEND || mode == Fire.HOLD) base -= d * .7f; hp -= d; hurt = 1f; combo = 0; play(Sound.WOOD); if (hp <= 0 || base <= 0) lose() }

    override fun play(i: GameInput) {
        val dt = i.dt; hurt = max(0f, hurt - dt * 3); shot = max(0f, shot - dt * 9); gap -= dt; comboT -= dt; if (comboT < 0) combo = 0; hp = min(100f, hp + dt * 2.2f)
        sway += ((if (c.on) c.x else 0f) - sway) * min(1f, dt * 3f)
        // Nishon: yaqin raqibga yopishadi.
        aimX = lerp(aimX, c.x, min(1f, dt * 22)); aimY = lerp(aimY, c.y, min(1f, dt * 22)); val v = i.view; var px = (aimX * .5f + .5f) * v.width; var py = (.5f - aimY * .5f) * v.height; val pull = v.width.coerceAtMost(v.height) * .105f
        locked = foes.filter { it.dead == 0f && (it.kind != 1 || it.out > .35f) }.mapNotNull { f -> v.project(center(f))?.let { q -> f to hypot(q.x - px, q.y - py) } }.filter { it.second < pull }.minByOrNull { it.second }?.first
        locked?.let { f -> v.project(center(f))!!.let { px = lerp(px, it.x, .92f); py = lerp(py, it.y, .92f) } }
        val ray = v.ray(px, py); cross = ray.at(1.1f)
        if (reload > 0) { reload -= dt; if (reload <= 0) { ammo = clip; play(Sound.GEAR) } }
        val auto = mode == Fire.MECH || mode == Fire.DEFEND || mode == Fire.ZOMBIE
        if (c.on && (c.act && (auto || mode != Fire.SNIPER && mode != Fire.TARGETS) || c.press) && gap <= 0 && reload <= 0) shoot(ray)
        if (ammo <= 0 && reload <= 0) { reload = if (mode == Fire.SNIPER) 1.6f else 1.1f; play(Sound.BELT) }
        spawnIn -= dt; val most = when (mode) { Fire.TARGETS -> 3 + stage / 2; Fire.ZOMBIE -> 5 + stage * 2; Fire.SNIPER -> 3; Fire.TEAM -> 5; else -> 4 + stage }
        if (spawnIn <= 0 && foes.count { it.dead == 0f } < most) { spawn(); spawnIn = when (mode) { Fire.TARGETS -> .5f; Fire.TEAM -> 1.4f; else -> 1.25f - heat * .6f } }
        for (f in foes) foe(f, dt); foes.removeAll { it.dead > 1.6f }
        for (r in rounds) { r.p += r.v * dt; r.t -= dt; if (r.p.z > -.6f) { r.t = 0f; hurt(6f + heat * 7) } }; rounds.removeAll { it.t <= 0 }
        fx.forEach { it.t -= dt }; fx.removeAll { it.t <= 0 }
        if (mode == Fire.ROYALE && time % 1.6f < dt && alive > need - kills + 4) alive -= 1 + rnd.nextInt(2)
        if (mode == Fire.TEAM) { if (time % 7f < dt && rnd.nextFloat() < .62f) score1++; if (time % 8f < dt && rnd.nextFloat() < .35f + heat * .3f) score2++ }
        check()
    }
    override fun pilot(v: View3): Pilot { val f = foes.filter { it.dead == 0f && !it.friend && (it.kind != 1 || it.out > .3f) }.minByOrNull { if (it.kind == 3) hypot(it.x, it.z) else 30 - it.aim * 10 }; val p = f?.let { spot(v, center(it)) }; return Pilot(p?.first ?: 0f, p?.second ?: 0f, p != null && (mode != Fire.SNIPER && mode != Fire.TARGETS || time % .5f < .25f)) }
    private fun shoot(ray: Ray) {
        gap = when (mode) { Fire.SNIPER -> .85f; Fire.MECH, Fire.DEFEND -> .085f; Fire.TARGETS -> .22f; else -> .125f }; ammo--; shot = 1f; play(if (mode == Fire.MECH || mode == Fire.DEFEND) Sound.TICK else Sound.STONE)
        val f = locked; val end = if (f != null) center(f) else ray.at(40f); fx += Fx(Vec3(.22f, 1.40f, -.8f), end, .06f, if (mode == Fire.MECH || mode == Fire.DEFEND) CYAN else GOLD, -1f)
        if (f == null) { combo = 0; return }
        val head = rnd.nextFloat() < .22f + (if (mode == Fire.SNIPER) .5f else 0f); f.hp -= when (mode) { Fire.SNIPER -> 100f; Fire.TARGETS -> 10f; else -> if (head) 42f else 19f }; f.hit = 1f; repeat(4) { fx += Fx(end, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat(), rnd.nextFloat() - .5f) * 3f, .35f, if (f.kind == 4 || f.kind == 7) GOLD else if (f.kind == 5) WHITE else rgb(.9f, .5f, .1f), .07f) }
        if (f.hp <= 0) { f.dead = .01f; play(if (f.kind >= 4) Sound.CRASH else Sound.PIN); if (f.friend) { add(-60); combo = 0; hurt(18f); return }; kills++; combo++; comboT = 3.5f; alive--; if (mode == Fire.TEAM) score1++; add((if (head) 30 else 20) + min(combo, 8) * 4) }
    }
    private fun foe(f: Foe, dt: Float) {
        if (f.dead > 0) { f.dead += dt; return }; f.hit = max(0f, f.hit - dt * 6); f.t += dt; val d = hypot(f.x, f.z)
        when (f.kind) {
            1, 2 -> { // pana ortidan chiqib otadi
                val cyc = if (f.kind == 2) 5f else 3.4f - heat; val u = (f.t % cyc) / cyc; if (f.t < 0) { f.out = 0f; return }; f.out = if (f.kind == 2) 1f else smoothstep(.10f, .22f, u) * (1 - smoothstep(.80f, .92f, u)); if (f.kind == 2) f.x = f.home + sin(f.t * .5f + f.ph) * 2.5f
                f.aim = if (u in .25f..0.78f) smoothstep(.25f, .60f, u) else 0f; if (!f.friend && u > .62f && f.fire < 0 && f.out > .8f) { f.fire = cyc * .55f; if (mode != Fire.SNIPER || stage > 1) { rounds += Round(center(f), (Vec3(rnd.nextFloat() * .6f - .3f, 1.5f, 0f) - center(f)).normalized() * (13f + heat * 8), 4f); play(Sound.TURN) } }; f.fire -= dt
                if (f.friend && f.t > 7) f.dead = 1.5f }
            3 -> { val v = (1.5f + heat * 1.5f) * (if (f.hp0 > 200) .7f else 1f) * (if (f.hit > 0) .4f else 1f); if (d > 2.1f) { f.x -= f.x / d * v * dt; f.z -= f.z / d * v * dt } else { f.fire -= dt; if (f.fire < 0) { f.fire = 1.1f; hurt(9f + heat * 8) } } }
            4 -> { if (f.z < -13) f.z += dt * 1.5f; f.x = f.home + sin(f.t * .6f + f.ph) * 3; f.fire -= dt; f.aim = if (f.fire < .7f) 1 - f.fire / .7f else 0f; if (f.fire < 0) { f.fire = 2.6f - heat; rounds += Round(center(f), (Vec3(0f, 1.5f, 0f) - center(f)).normalized() * 12f, 4f); play(Sound.WHOOSH) } }
            5, 6 -> { if (stage > 1) f.x = f.home + sin(f.t * (1.1f + heat) + f.ph) * 2.2f; if (f.t > 3.2f - heat) f.dead = 1.5f }
            7 -> { f.x = f.home + sin(f.t * 1.3f + f.ph) * 5; f.z = min(-11f, f.z + dt * 3); f.fire -= dt; if (f.fire < 0) { f.fire = 2.4f - heat; rounds += Round(center(f), (Vec3(0f, 1.4f, 0f) - center(f)).normalized() * 14f, 4f) } }
        }
    }
    private fun check() {
        goal = when (mode) { Fire.TEAM -> "Jamoangiz $score1 : $score2 raqib. $need talik ustunlik kerak"; Fire.ROYALE -> "Maydonda ${max(1, alive)} kishi qoldi. Yo‘q qilindi $kills / $need"; Fire.HOLD, Fire.DEFEND -> "Baza ${base.toInt()}%. Vaqt tugaguncha himoya qiling"; Fire.TARGETS -> "Nishon $kills / $need. Ko‘k doirani otmang"; Fire.HOSTAGE -> "Raqib $kills / $need. Oq kiyimlilarni otmang"; else -> "Raqib $kills / $need" } + "   ·   ${if (reload > 0) "o‘qlanmoqda" else "$ammo o‘q"}   ·   ${max(0f, hp).toInt()}%"
        when (mode) { Fire.TEAM -> if (score1 - score2 >= need || score1 >= 24) win(150 + hp.toInt()) else if (score2 - score1 >= need) lose(); Fire.HOLD, Fire.DEFEND -> {}; else -> if (kills >= need) win(100 + hp.toInt() + left.toInt() * 2) }
    }
    override fun timeUp() { if (mode == Fire.HOLD || mode == Fire.DEFEND || mode == Fire.TEAM && score1 > score2) win(150 + base.toInt()) else lose() }

    override fun paint(i: GameInput) {
        val groundC = when (theme) { 0 -> GRASS; 1 -> rgb(.22f, .14f, .07f); 2 -> rgb(.06f, .065f, .08f); 3 -> rgb(.13f, .13f, .18f); 4 -> rgb(.07f, .09f, .06f); else -> SAND }
        box(Vec3(0f, -.1f, -60f), Vec3(260f, .2f, 260f), groundC, rough = if (theme == 2) .35f else 1f)
        for (w in walls) { put(w.kind, w.p, w.c, w.s, rough = .85f); if (w.p.y > 1.5f) { val n = (w.s.y / 2.2f).toInt(); for (f in 1..n) box(w.p + Vec3(0f, -w.s.y / 2 + f * 2f, w.s.z / 2 + .02f), Vec3(w.s.x * .78f, .7f, .05f), if (theme == 2) GOLD else GLASSC, rough = .15f, glow = if (theme == 2 && (f + w.p.x.toInt()) % 3 != 0) 1.1f else 0f) } else box(w.p + Vec3(0f, w.s.y / 2 + .03f, 0f), Vec3(w.s.x + .08f, .07f, w.s.z + .08f), DARK) }
        for (k in 0..26) { val h = k * 7919 % 100 / 100f; val e = if (k % 2 == 0) -1 else 1; if (theme == 0) put(if (k % 3 == 0) Kit.TREE else Kit.ROUND, Vec3(e * (8.5f + h * 26), 0f, -10f - k * 2.1f), rgb(.07f + h * .06f, .22f, .05f), Vec3(1.6f, 1.6f, 1.6f)) else if (k < 14) put(Kit.ROCK, Vec3(e * (7f + h * 18), .2f, -6f - k * 3f), floatArrayOf(groundC[0] * 1.5f, groundC[1] * 1.5f, groundC[2] * 1.5f, 1f), Vec3(1.2f + h, .9f, 1.2f)) }
        if (theme == 3) for (k in 0..5) ball(Vec3(-30f + k * 13, .5f, -42f), 3.2f, CYAN, .2f, .5f)
        for (f in foes) draw(f)
        for (r in rounds) ball(r.p, .16f, ORANGE, glow = 4f)
        for (f in fx) if (f.d < 0) limb(f.p, f.v, .012f, f.c, glow = 5f) else { val u = .35f - f.t; ball(f.p + f.v * u + Vec3(0f, -5f * u * u, 0f), f.d, f.c, glow = 1.5f) }
        // Qurol nishonga qarab turadi.
        if (state == State.PLAY) {
            val at = camera.apply(Vec3(.20f + sway * .03f, -.20f - (if (reload > 0) .12f * sin(min(1f, reload) * PI.toFloat()) else 0f), -.48f + shot * .05f)); val d = (cross - at).normalized(Vec3(0f, 0f, -1f)); val q = Quat.between(Vec3(0f, 0f, -1f), d); val g = if (mode == Fire.MECH) 1.5f else 1f
            draw(Kit.GUN, Pose(at, q), if (mode == Fire.MECH || mode == Fire.DEFEND) rgb(.20f, .24f, .34f) else rgb(.10f, .105f, .11f), .7f, .32f, 0f, Vec3(g, g, g)); if (mode == Fire.SNIPER) limb(at + q.rotate(Vec3(0f, .075f, -.10f)), at + q.rotate(Vec3(0f, .075f, .10f)), .022f, DARK, .6f, .2f); if (mode == Fire.MECH) draw(Kit.GUN, Pose(camera.apply(Vec3(-.28f, -.20f, -.5f)), q), rgb(.20f, .24f, .34f), .7f, .32f, 0f, Vec3(1.5f, 1.5f, 1.5f))
            limb(at + q.rotate(Vec3(.01f, -.10f, .05f)), camera.apply(Vec3(.34f, -.52f, -.10f)), .046f, rgb(.15f, .18f, .12f)); if (shot > .5f) ball(at + q.rotate(Vec3(0f, .012f, -.46f)), .10f, GOLD, glow = 6f)
            val hot = locked != null; val k = facing(cross); for (a in 0..3) { val u = a * PI.toFloat() / 2; val o = (.036f + shot * .018f) * zoom; box(cross + k.rotate(Vec3(cos(u) * o, sin(u) * o, 0f)), Vec3(if (a % 2 == 0) .034f else .0045f, if (a % 2 == 0) .0045f else .034f, .001f) * zoom, if (hot) RED else GREEN, k, glow = 4f) }; ball(cross, .007f * zoom, if (hot) RED else GREEN, glow = 4f)
        }
        if (mode == Fire.HOLD || mode == Fire.DEFEND) for (a in 0..20) { val u = (a / 20f - .5f) * PI.toFloat(); box(Vec3(sin(u) * 4.6f, .05f, -cos(u) * 4.6f), Vec3(.5f, .06f, .12f), CYAN, axisY(-u), glow = 2f) }
        if (hurt > 0) for (e in intArrayOf(-1, 1)) box(camera.apply(Vec3(e * i.view.width / 2 / i.view.focal * .4f, 0f, -.4f)), Vec3(.035f, .9f, .001f), RED, camera.rot, glow = hurt * 3)
        for (r in rivals.values) Unit
    }
    private fun draw(f: Foe) {
        val yaw = PI.toFloat() + atan2(-f.x, -f.z) * -1; val tint = f.hit * 1.5f
        when (f.kind) {
            5, 6 -> if (f.dead == 0f) { val p = Vec3(f.x, f.y, f.z); val c0 = if (f.kind == 6) BLUE else RED; for ((k, r) in floatArrayOf(1.1f, .74f, .36f).withIndex()) put(Kit.CYL, p + Vec3(0f, 0f, k * .03f), if (k == 1) WHITE else c0, Vec3(r, .05f, r), axisX(PI.toFloat() / 2), glow = .15f); limb(Vec3(f.x, 0f, f.z - .1f), p, .04f, STEEL) }
            7 -> { val p = Vec3(f.x, f.y - f.dead * f.dead * 6, f.z); put(Kit.SHIP, p, PURPLE, Vec3(1.7f, 1.7f, 1.7f), axisY(PI.toFloat()) * axisZ(sin(f.t * 1.3f + f.ph) * .5f + f.dead * 4), .5f, .3f, tint); ball(p + Vec3(0f, 0f, 1.2f), .4f, CYAN, glow = 2f) }
            else -> { val y = if (f.kind == 1) (f.out - 1) * .78f else 0f; val act = if (f.dead > 0) Act.FALL else if (f.kind == 3) Act.RUN else if (f.kind == 4) (if (f.aim > 0) Act.SHOOT else Act.RUN) else if (f.friend) Act.WIN else if (f.out < .5f) Act.CROUCH else Act.SHOOT
                person(Vec3(f.x, if (f.dead > 0) 0f else max(y, -.5f), f.z), yaw, f.look, act, if (f.dead > 0) min(1f, f.dead * 1.4f) else if (f.kind == 3 || f.kind == 4) f.t * (1.0f + heat * .6f) else 0f, if (f.friend || f.kind == 3) 0 else Kit.GUN, tint = tint)
                if (f.aim > .3f && f.dead == 0f && !f.friend) ball(center(f) + Vec3(0f, .75f * f.look.size, 0f), .10f + .06f * f.aim, RED, glow = 3f * f.aim); if (f.hp0 > 100 && f.dead == 0f) bar(center(f) + Vec3(0f, 1.0f * f.look.size, 0f), 1.4f, .10f, f.hp / f.hp0, RED) }
        }
    }
}

// ======================== Kosmik parvoz ========================

/** Uchish va otishma: kema qo'l ortidan yuradi, o'q avtomatik otiladi, chimchilash — kuchli zarba. */
class Flight(def: GameDef, private val kind: Int) : StageGame(def) {
    override val place get() = if (kind == 1) listOf(Place.MOUNTAIN, Place.DUSK, Place.SWEET, Place.CITY, Place.DUSK)[stage] else if (kind == 2) listOf(Place.DUSK, Place.CAVE, Place.DUSK, Place.SPACE, Place.DUSK)[stage] else Place.SPACE
    override val haze get() = when (place) { Place.MOUNTAIN -> Vec3(.62f, .72f, .80f); Place.DUSK -> Vec3(.62f, .30f, .22f); Place.SWEET -> Vec3(.80f, .72f, .74f); Place.CITY -> Vec3(.05f, .06f, .12f); Place.CAVE -> Vec3(.16f, .06f, .05f); else -> Vec3(.02f, .02f, .05f) }
    override val ground: Float? = null; override val needWide get() = .40f; override val needTall get() = .36f; override val shadow get() = 4f to 7f
    override val camera get() = Pose(Vec3(sx * .55f, 1.2f + sy * .55f, 6.4f), axisX(-.13f) * axisZ(-tilt * .06f))
    private var sx = 0f; private var sy = 0f; private var tilt = 0f; private var hp = 100f; private var bomb = 1f; private var gun = 1
    private class E(var p: Vec3, val kind: Int, var hp: Float) { val hp0 = hp; var t = 0f; var fire = 1f; var hit = 0f; var dead = 0f; val home = p }
    private class S(var p: Vec3, val v: Vec3, val mine: Boolean, val c: FloatArray, val power: Float = 10f); private class G(var p: Vec3, val type: Int)
    private val foes = ArrayList<E>(); private val shots = ArrayList<S>(); private val gifts = ArrayList<G>(); private class B(val p: Vec3, var t: Float, val d: Float); private val booms = ArrayList<B>(); private var gunIn = 0f; private var wave = 0; private var waveIn = 1f; private var waves = 3; private var kills = 0
    override fun build() { sx = 0f; sy = 0f; hp = 100f; bomb = 1f; gun = 1; foes.clear(); shots.clear(); gifts.clear(); booms.clear(); wave = 0; waveIn = 1.2f; waves = 3 + stage; kills = 0; left = 120f + stage * 20 }
    private fun wave() {
        wave++; val boss = wave == waves && stage >= 1
        if (boss) { foes += E(Vec3(0f, 1f, -46f), 9, 230f + stage * 85 + hard * 30); repeat(stage) { foes += E(Vec3((it - stage / 2f) * 3, 3f, -40f), 1, 30f) } }
        else { val n = 5 + stage + wave; for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n; foes += if (kind == 3) E(Vec3((k % 6 - 2.5f) * 1.25f, 2.6f - k / 6 * 1.05f, -26f), k / 6 % 3, 18f + stage * 5) else E(Vec3(cos(a) * 3.4f, 1 + sin(a) * 2f, -38f - k * 2.4f), rnd.nextInt(3), 20f + stage * 7) } }
        play(Sound.HORN)
    }
    override fun play(i: GameInput) {
        val dt = i.dt; val ox = sx; val tx = c.x * 3.4f; val ty = c.y * 2.1f; if (c.on) { sx += (tx - sx) * min(1f, dt * 9); sy += (ty - sy) * min(1f, dt * 9) }; tilt += (((sx - ox) / max(dt, .004f)).coerceIn(-9f, 9f) * .12f - tilt) * min(1f, dt * 7); val me = Vec3(sx, sy + .6f, 0f)
        gunIn -= dt; if (gunIn <= 0 && c.on) { gunIn = .15f; for (k in 0 until gun) shots += S(me + Vec3((k - (gun - 1) / 2f) * .42f, 0f, -1f), Vec3((k - (gun - 1) / 2f) * 1.2f, 0f, -44f), true, if (kind == 2) ORANGE else CYAN); if (time % .3f < .16f) play(Sound.TICK) }
        hp = min(100f, hp + dt * 1.2f); bomb = min(1f, bomb + dt * .11f); if (c.press && bomb >= .5f) { bomb -= .5f; play(Sound.CRASH); booms += B(Vec3(0f, 1f, -16f), 1f, 12f); for (e in foes) e.hp -= 60f; shots.removeAll { !it.mine } }
        if (foes.none { it.dead == 0f }) { waveIn -= dt; if (waveIn <= 0) { if (wave >= waves) { win(200 + hp.toInt() * 2); return }; waveIn = 1.4f; wave() } }
        for (e in foes) { if (e.dead > 0) { e.dead += dt; continue }; e.t += dt; e.hit = max(0f, e.hit - dt * 7); e.fire -= dt
            e.p = when { e.kind == 9 -> Vec3(sin(e.t * .7f) * 2.8f, 1f + sin(e.t * 1.1f) * 1.2f, min(-19f, e.p.z + dt * 14)); kind == 3 -> Vec3(e.home.x + sin(time * .9f) * 1.4f, e.home.y - min(3.2f, e.t * .10f * (1 + heat)), min(-13f, e.p.z + dt * 14)); else -> Vec3(e.home.x + sin(e.t * 1.3f + e.home.y) * 1.3f, e.home.y + cos(e.t * 1.1f + e.home.x) * .8f, min(-9f - e.kind * 4f, e.p.z + dt * (9f + heat * 6))) }
            if (e.fire < 0 && e.p.z > -30) { e.fire = if (e.kind == 9) 1.05f - heat * .3f else (3.1f - heat) * (.7f + rnd.nextFloat() * .8f); val d = (me - e.p).normalized(); val n = if (e.kind == 9) 3 else 1; for (k in 0 until n) shots += S(e.p, (d + Vec3((k - (n - 1) / 2f) * .16f, 0f, 0f)).normalized() * (10f + heat * 7), false, if (kind == 2) ORANGE else RED) }
            if (e.hp <= 0) { e.dead = .01f; kills++; add(if (e.kind == 9) 120 else 7); booms += B(e.p, .7f, if (e.kind == 9) 6f else 2f); play(Sound.CRASH); if (rnd.nextInt(5) == 0) gifts += G(e.p, rnd.nextInt(2)) } }
        foes.removeAll { it.dead > .6f }
        for (b in shots) b.p += b.v * dt
        shots.removeAll { b -> if (b.mine) { val e = foes.firstOrNull { it.dead == 0f && abs(it.p.z - b.p.z) < 1.4f && hypot(it.p.x - b.p.x, it.p.y - b.p.y) < if (it.kind == 9) 2.4f else 1.05f }; if (e != null) { e.hp -= b.power; e.hit = 1f; booms += B(b.p, .16f, .5f) }; e != null || b.p.z < -60 } else { val h = (b.p - me).length() < .62f; if (h) { hp -= 7f + heat * 5; play(Sound.WOOD); booms += B(me, .3f, 1.2f); if (hp <= 0) lose() }; h || b.p.z > 5 } }
        for (g in gifts) { g.p += Vec3((sx - g.p.x) * dt * .8f, (sy + .6f - g.p.y) * dt * .8f, dt * 11) }; gifts.removeAll { g -> val h = (g.p - me).length() < 1.4f; if (h) { play(Sound.WIN); if (g.type == 0) gun = min(4, gun + 1) else hp = min(100f, hp + 30) }; h || g.p.z > 5 }
        booms.forEach { it.t -= dt }; booms.removeAll { it.t <= 0 }
        goal = "To‘lqin $wave / $waves   ·   Qalqon ${max(0f, hp).toInt()}%   ·   ${if (bomb >= .5f) "kuchli zarba tayyor: chimchilang" else "zarba yig‘ilmoqda"}"
    }
    override fun pilot(v: View3): Pilot { val b = shots.filter { !it.mine && it.p.z in -9f..0f && hypot(it.p.x - sx, it.p.y - sy - .6f) < 1.2f }.maxByOrNull { it.p.z }; val e = foes.filter { it.dead == 0f }.maxByOrNull { it.p.z }; val x = if (b != null) sx + (if (b.p.x > sx) -1.6f else 1.6f) else e?.p?.x ?: 0f; val y = if (b != null) sy else (e?.p?.y ?: .6f) - .6f; return Pilot((x / 3.4f).coerceIn(-1f, 1f), (y / 2.1f).coerceIn(-1f, 1f), bomb >= 1f && time % 1f < .3f && foes.size > 3) }
    override fun paint(i: GameInput) {
        val me = Pose(Vec3(sx, sy + .6f, 0f), axisZ(-tilt) * axisY(-tilt * .35f)); val v = time * 26
        if (place != Place.SPACE) { box(Vec3(0f, -9f, -120f), Vec3(500f, .2f, 500f), if (place == Place.CITY) rgb(.03f, .035f, .06f) else if (place == Place.MOUNTAIN) GRASS else if (place == Place.CAVE) rgb(.30f, .05f, .02f) else SAND, rough = .9f, glow = if (place == Place.CAVE) .3f else 0f); for (k in 0..34) { val z = -150 + (k * 37f + v) % 160f; val h = (k * 7919 % 101) / 101f; val e = if (k % 2 == 0) -1 else 1; if (place == Place.CITY) box(Vec3(e * (7 + h * 34), -9f + 4 + h * 4, z), Vec3(5f, 8f + h * 9, 5f), rgb(.05f, .06f, .10f), glow = .1f) else put(if (place == Place.MOUNTAIN) Kit.TREE else Kit.ROCK, Vec3(e * (6 + h * 38), -9f, z), if (place == Place.MOUNTAIN) rgb(.06f, .2f, .05f) else rgb(.34f, .18f, .10f), Vec3(3f, 3f + h * 4, 3f)) } }
        else for (k in 0..30) { val z = -110 + (k * 41f + v * 1.6f) % 120f; val h = (k * 7919 % 101) / 101f; val a = k * 2.4f; if (k % 3 == 0) put(Kit.ROCK, Vec3(cos(a) * (9 + h * 14), sin(a) * (7 + h * 9), z), STONE, Vec3(1f + h * 2, 1f + h, 1.2f), axisX(time * .4f + k)) else limb(Vec3(cos(a) * (6 + h * 9), sin(a) * (5 + h * 8), z), Vec3(cos(a) * (6 + h * 9), sin(a) * (5 + h * 8), z + 1.6f), .012f, WHITE, glow = 3f) }
        if (state != State.LOST) { if (kind == 2) dragon(me.pos, 0f, .62f, RED, time) else { draw(Kit.SHIP, me, rgb(.62f, .66f, .74f), .6f, .25f, 0f, Vec3(1f, 1f, 1f)); put(Kit.BALL, me.apply(Vec3(0f, .17f, -.25f)), BLUE, Vec3(.26f, .22f, .55f), me.rot, .2f, .08f, .2f); for (e in floatArrayOf(-.34f, .34f)) put(Kit.CONE, me.apply(Vec3(e, -.02f, 1.15f)), CYAN, Vec3(.17f, .7f + .2f * sin(time * 40), .17f), me.rot * axisX(PI.toFloat() / 2), glow = 4f) } }
        for (e in foes) { if (e.dead > 0) continue; val q = axisY(PI.toFloat()) * axisZ(sin(e.t * 1.3f) * .4f); if (kind == 2) dragon(e.p, PI.toFloat(), if (e.kind == 9) 1.9f else .6f, if (e.kind == 9) PURPLE else listOf(GREEN, BLUE, GOLD)[e.kind % 3], e.t * 1.3f, e.hit) else if (e.kind == 9) { put(Kit.SHIP, e.p, rgb(.45f, .10f, .12f), Vec3(3.4f, 4f, 3.4f), q, .6f, .3f, e.hit); ball(e.p + Vec3(0f, 0f, 2.4f), 1.2f, ORANGE, glow = 2f) } else if (kind == 3) { put(Kit.SOFT, e.p, PAINT[e.kind + 3], Vec3(.85f, .55f, .5f), glow = .5f + e.hit); for (x in floatArrayOf(-.2f, .2f)) { ball(e.p + Vec3(x, .05f, .27f), .16f, WHITE, glow = 1.5f); limb(e.p + Vec3(x * 1.3f, -.25f, 0f), e.p + Vec3(x * 2f + sin(time * 7) * .1f, -.6f, 0f), .06f, PAINT[e.kind + 3]) } } else { put(Kit.SHIP, e.p, listOf(GREEN, PURPLE, ORANGE)[e.kind], Vec3(.95f, 1.2f, .95f), q, .5f, .3f, e.hit * 2); ball(e.p + Vec3(0f, .1f, .6f), .3f, RED, glow = 2f) }
            if (e.kind == 9) bar(e.p + Vec3(0f, 3.1f, 0f), 4.4f, .22f, e.hp / e.hp0, RED) }
        for (b in shots) limb(b.p, b.p - b.v.normalized() * (if (b.mine) 1.1f else .5f), if (b.mine) .05f else .12f, b.c, glow = 4f)
        for (g in gifts) { put(Kit.SOFT, g.p, if (g.type == 0) GOLD else GREEN, Vec3(.6f, .6f, .6f), axisY(time * 3), glow = .6f); text(if (g.type == 0) "⚡" else "❤️", g.p + Vec3(0f, 0f, .45f), .6f, WHITE) }
        for (b in booms) { val u = 1 - b.t; ball(b.p, b.d * (.3f + u * .9f), if (b.t > .4f) WHITE else ORANGE, glow = 3f * b.t) }
    }
    private fun dragon(p: Vec3, yaw: Float, s: Float, col: FloatArray, t: Float, hit: Float = 0f) {
        val q = axisY(yaw); fun w(v: Vec3) = p + q.rotate(v * s)
        val f = sin(t * 7)
        put(Kit.BALL, w(ZERO), col, Vec3(.95f, .85f, 1.9f) * s, q, .1f, .5f, hit); var a = w(Vec3(0f, .1f, .8f)); for (k in 1..6) { val b = w(Vec3(sin(t * 3 - k * .6f) * .25f, .1f, .8f + k * .42f)); limb(a, b, (.30f - k * .04f) * s, col, glow = hit); a = b }
        a = w(Vec3(0f, .15f, -.7f)); for (k in 1..3) { val b = w(Vec3(0f, .15f + k * .20f, -.7f - k * .24f)); limb(a, b, .24f * s, col, glow = hit); a = b }; put(Kit.SOFT, w(Vec3(0f, .92f, -1.72f)), col, Vec3(.42f, .36f, .72f) * s, q, 0f, .5f, hit); for (e in floatArrayOf(-1f, 1f)) { ball(w(Vec3(e * .16f, 1.05f, -1.80f)), .11f * s, EYE, glow = 3f); put(Kit.CONE, w(Vec3(e * .16f, 1.25f, -1.50f)), BONE, Vec3(.10f, .36f, .10f) * s, q * axisX(.7f)); put(Kit.WING, w(Vec3(e * .35f, .3f, -.2f)), col, Vec3(e * 2.4f, 1.9f, 3f) * s, q * axisZ(e * (.25f + f * .55f)) * axisX(-1.25f), 0f, .6f, hit) }
    }
}

// ======================== Yugurish ========================

/** Uch o'lchamli yugurish: chap-o'ng — qo'l bilan birga, yuqoriga siltash — sakrash, pastga — sirpanish. */
class Runner(def: GameDef, private val kind: Int) : StageGame(def) {
    private val theme get() = listOf(listOf(0, 1, 2, 0, 2), listOf(1, 3, 1, 4, 1), listOf(0, 3, 0, 1, 4), listOf(3, 0, 1, 3, 2), listOf(4, 4, 1, 4, 4), listOf(2, 0, 3, 2, 1))[kind][stage]
    override val place get() = listOf(Place.MOUNTAIN, Place.DUSK, Place.CITY, Place.SWEET, Place.CAVE)[theme]
    override val haze get() = listOf(Vec3(.62f, .74f, .80f), Vec3(.70f, .38f, .26f), Vec3(.05f, .06f, .12f), Vec3(.84f, .74f, .66f), Vec3(.13f, .10f, .07f))[theme]
    override val light get() = if (theme == 2 || theme == 4) Vec3(1.05f, 1f, 1.1f) else Vec3(1.5f, 1.38f, 1.2f)
    override val ground: Float? = null; override val needWide get() = .40f; override val needTall get() = .42f; override val shadow get() = 5f to 6f
    override val camera get() = look(Vec3(x * .45f, 3.1f + y * .35f, 5.2f), Vec3(x * .55f, 1.0f + y * .3f, -5f))
    private var x = 0f; private var y = 0f; private var vy = 0f; private var s = 0f; private var v = 8f; private var slide = 0f; private var hp = 3; private var hurt = 0f; private var coins = 0; private var length = 400f; private var chase = -9f; private var lastY = 0f; private var magnet = 0f
    private class O(val s: Float, val x: Float, val type: Int) { var off = false; var dx = 0f }
    private val list = ArrayList<O>(); private val hero = Look(Look.SKINS[0], if (kind == 4) rgb(.42f, .30f, .14f) else if (kind == 3) WHITE else if (kind == 1) RED else BLUE, if (kind == 3) RED else DARK, if (kind == 4 || kind == 3) rgb(.30f, .17f, .07f) else rgb(.05f, .03f, .02f), if (kind == 4 || kind == 3) 5 else if (kind == 1) 6 else 0)
    override fun build() {
        x = 0f; y = 0f; vy = 0f; s = 0f; v = 7.5f; slide = 0f; hp = 3; hurt = 0f; coins = 0; length = 260f + stage * 85; chase = -9f; list.clear(); magnet = 0f; var at = 26f; left = length / 6.4f + 12
        while (at < length - 12) {
            val t = rnd.nextInt(if (stage == 0) 4 else 7); when (t) {
                0 -> list += O(at, (rnd.nextInt(3) - 1) * LANE, 1) // to'siq: aylanib o'tish
                1 -> for (k in -1..1) list += O(at, k * LANE, 2) // past to'siq: sakrash
                2 -> for (k in -1..1) list += O(at, k * LANE, 3) // baland to'siq: sirpanish
                3 -> { val gap = rnd.nextInt(3) - 1; for (k in -1..1) if (k != gap) list += O(at, k * LANE, 1) }
                4 -> list += O(at, 0f, 4) // jarlik
                5 -> list += O(at, 0f, 5) // aylanuvchi arra/yog'och
                6 -> { list += O(at, (rnd.nextInt(3) - 1) * LANE, 6) } }
            val line = rnd.nextInt(3) - 1; for (k in 0..5) list += O(at + 6 + k * 1.5f, line * LANE, 10); if (rnd.nextInt(6) == 0) list += O(at + 10, (line + 1).coerceAtMost(1) * LANE, 11)
            at += 19f - heat * 5.5f + rnd.nextFloat() * 4
        }
    }
    override fun play(i: GameInput) {
        val dt = i.dt; v += ((9.5f + heat * 5f + s / length * 2) * (if (hurt > .6f) .45f else 1f) - v) * min(1f, dt * 1.6f); s += v * dt; hurt = max(0f, hurt - dt); magnet = max(0f, magnet - dt)
        if (c.on) x += ((c.x * LANE * 1.45f).coerceIn(-LANE * 1.25f, LANE * 1.25f) - x) * min(1f, dt * 11)
        val rise = (c.y - lastY) / max(dt, .004f); lastY = c.y
        if (y <= 0.01f && c.on && (rise > 2.0f && c.y > -.1f || c.y > .62f || c.press)) { vy = 7.6f; y = .02f; slide = 0f; play(Sound.WHOOSH) } else if (slide <= 0 && c.on && (rise < -2.4f || c.y < -.62f)) { if (y > .1f) vy = -11f; slide = .65f; play(Sound.TURN) }
        slide -= dt; vy -= 19.5f * dt; y = max(0f, y + vy * dt); if (y == 0f) vy = 0f
        for (o in list) { if (o.off) continue; val d = o.s - s; if (d > 60) break; if (o.type == 6) o.dx = sin(time * 2.1f + o.s) * LANE; if (d < -3) continue; val dx = abs(o.x + o.dx - x)
            if (o.type >= 10) { if (magnet > 0 && d < 5 || abs(d) < .8f && dx < .85f && y < 2.1f) { o.off = true; if (o.type == 11) { magnet = 6f; play(Sound.WIN) } else { coins++; add(6); play(Sound.TICK) } }; continue }
            val hit = when (o.type) { 1, 6 -> abs(d) < .62f && dx < .86f; 2 -> abs(d) < .4f && y < .62f; 3 -> abs(d) < .4f && slide <= 0 && y < 1.5f; 4 -> abs(d) < 1.35f && y < .05f; 5 -> abs(d) < .45f && y < .58f; else -> false }
            if (hit && hurt <= 0) { o.off = true; hp--; hurt = 1.2f; chase += 3f; play(Sound.CRASH); if (o.type == 4) { vy = 8f; y = .3f }; if (hp <= 0) { lose(); return } } }
        chase = min(chase + (v * .0f + (-9f - chase)) * dt * .12f, -1.5f)
        goal = "${(s / length * 100).toInt()}%   ·   $coins tanga   ·   ${"❤".repeat(0)}$hp jon" + if (magnet > 0) "   ·   magnit" else ""
        if (s >= length) win(150 + hp * 60 + left.toInt() * 3)
    }
    override fun pilot(v: View3): Pilot { val n = list.filter { !it.off && it.type < 10 && it.s - s in -.3f..16f }; val at = n.minOfOrNull { it.s } ?: return Pilot(x / (LANE * 1.45f), 0f); val g = n.filter { it.s == at }; val d = at - s; val bad = g.filter { it.type == 1 || it.type == 6 }.map { it.x + it.dx }; val lane = listOf(0f, -LANE, LANE).minByOrNull { l -> (if (bad.any { abs(it - l) < 1.1f }) 50f else 0f) + abs(l - x) }!!; val t = d / v0(); return Pilot((if (g[0].type in listOf(1, 6)) lane else x) / (LANE * 1.45f), if (g[0].type in listOf(2, 4, 5) && t < .30f) .8f else if (g[0].type == 3 && t < .22f) -.8f else 0f) }
    private fun v0() = max(4f, v)
    override fun paint(i: GameInput) {
        val c1 = listOf(rgb(.42f, .34f, .22f), rgb(.30f, .18f, .12f), rgb(.10f, .11f, .15f), rgb(.60f, .44f, .26f), rgb(.17f, .14f, .10f))[theme]; val c2 = listOf(GRASS, rgb(.20f, .12f, .05f), rgb(.03f, .035f, .05f), SAND, rgb(.06f, .05f, .04f))[theme]; val w = LANE * 3 + .9f
        val water = kind == 3; box(Vec3(0f, if (water) -1.6f else -.35f, -50f), Vec3(240f, .2f, 240f), if (water) rgb(.03f, .20f, .30f) else c2, rough = if (water) .12f else 1f)
        val first = (s / TILE).toInt() - 2; val pits = list.filter { it.type == 4 }.map { it.s }
        for (k in first..first + 26) { val z = -(k * TILE - s) - TILE / 2; val mid = k * TILE + TILE / 2; if (pits.any { abs(it - mid) < TILE * .62f }) continue; val shade = if (k % 2 == 0) 1f else .86f; box(Vec3(0f, -.15f, z), Vec3(w, .3f, TILE - .05f), floatArrayOf(c1[0] * shade, c1[1] * shade, c1[2] * shade, 1f), rough = if (theme == 2) .3f else .9f); for (e in intArrayOf(-1, 1)) { box(Vec3(e * (w / 2 + .08f), .05f, z), Vec3(.22f, .42f, TILE - .05f), if (theme == 2) CYAN else STONE, glow = if (theme == 2) .9f else 0f); val h = (k * 7919 and 1023) / 1023f
            if (k % 2 == 0) when (theme) { 0 -> put(if (h > .5f) Kit.ROUND else Kit.TREE, Vec3(e * (w / 2 + 1.8f + h * 3), -.3f, z), rgb(.06f + h * .07f, .24f, .05f), Vec3(1.3f, 1.4f, 1.3f)); 1 -> put(Kit.ROCK, Vec3(e * (w / 2 + 2f + h * 3), .4f, z), rgb(.34f, .17f, .10f), Vec3(2.2f, 2.6f + h * 2, 2f)); 2 -> { val hh = 5f + h * 11; box(Vec3(e * (w / 2 + 4.5f), hh / 2 - 2, z), Vec3(5f, hh, 3.4f), rgb(.04f, .045f, .08f), rough = .3f); box(Vec3(e * (w / 2 + 1.97f), hh * .5f, z), Vec3(.06f, .5f, 2.6f), PAINT[(k and 7)], glow = 1.6f) }; 3 -> if (water) limb(Vec3(e * (w / 2 + .5f), -1.5f, z), Vec3(e * (w / 2 + .5f), 1.2f, z), .12f, WOOD) else put(Kit.TOWER, Vec3(e * (w / 2 + 2.6f), -.2f, z), rgb(.62f, .46f, .30f), Vec3(1.8f, 2f + h, 1.8f)); else -> { put(Kit.CYL, Vec3(e * (w / 2 + .7f), 2.2f, z), rgb(.24f, .19f, .12f), Vec3(.7f, 5f, .7f)); ball(Vec3(e * (w / 2 + .3f), 2.2f, z), .22f, ORANGE, glow = 3f + sin(time * 9 + k)) } } } }
        for (o in list) { val z = -(o.s - s); if (o.off || z > 4 || z < -62) continue; val p = Vec3(o.x + o.dx, 0f, z)
            when (o.type) {
                1 -> when (theme) { 2 -> { put(Kit.SOFT, p + Vec3(0f, .9f, 0f), rgb(.14f, .16f, .24f), Vec3(1.35f, 1.8f, 1f), rough = .3f); box(p + Vec3(0f, 1.1f, .52f), Vec3(1f, .2f, .03f), RED, glow = 3f) }; 4, 1 -> put(Kit.ROCK, p + Vec3(0f, .8f, 0f), rgb(.36f, .28f, .20f), Vec3(1.7f, 2f, 1.4f)); else -> { put(Kit.SOFT, p + Vec3(0f, .68f, 0f), WOOD, Vec3(1.3f, 1.3f, 1.2f)); box(p + Vec3(0f, .68f, .61f), Vec3(1.1f, .14f, .03f), rgb(.16f, .07f, .03f), axisZ(.75f)) } }
                2 -> { box(p + Vec3(0f, .38f, 0f), Vec3(LANE * .96f, .26f, .16f), if ((o.x / LANE).toInt() % 2 == 0) RED else WHITE, glow = .1f); for (e in floatArrayOf(-.7f, .7f)) box(p + Vec3(e, .18f, 0f), Vec3(.10f, .4f, .14f), DARK) }
                3 -> { box(p + Vec3(0f, 1.62f, 0f), Vec3(LANE, .95f, .3f), if (theme == 4) rgb(.40f, .30f, .16f) else rgb(.20f, .24f, .34f)); text("↓", p + Vec3(0f, 1.62f, .18f), .7f, GOLD, glow = 1.4f) }
                5 -> { val a = time * 5; limb(Vec3(-w / 2, .3f, z), Vec3(w / 2, .3f, z), .20f, WOOD); for (k in 0..7) put(Kit.CONE, Vec3((k - 3.5f) * .65f, .3f + sin(a + k) * .26f, z + cos(a + k) * .26f), STEEL, Vec3(.12f, .3f, .12f), axisX(a + k), .8f, .3f) }
                6 -> when (kind) { 4, 2 -> put(Kit.ROCK, p + Vec3(0f, .75f, 0f), STONE, Vec3(1.5f, 1.5f, 1.5f), axisZ(-time * 4)); else -> person(p, PI.toFloat() / 2 * (if (cos(time * 2.1f + o.s) > 0) 1 else -1), Look(Look.SKINS[1], RED, DARK, DARK, 4), Act.RUN, time * 1.3f) }
                10 -> put(Kit.COIN, p + Vec3(0f, .75f, 0f), GOLD, Vec3(.55f, .55f, .55f), axisY(time * 4 + o.s), .9f, .25f, .3f); 11 -> { ball(p + Vec3(0f, .9f, 0f), .7f, CYAN, .2f, .6f); text("⚡", p + Vec3(0f, .9f, .4f), .5f) } } }
        val act = if (state == State.LOST) Act.FALL else if (state == State.WON) Act.WIN else if (slide > 0) Act.CROUCH else if (y > .05f) Act.JUMP else Act.RUN; if (hurt <= 0 || time % .16f < .09f || state != State.PLAY) person(Vec3(x, y, 0f), -(c.x * LANE * 1.45f - x).coerceIn(-1f, 1f) * -.25f, hero, act, if (state == State.LOST) 1f else time * (1.0f + v * .075f), if (kind == 4) 0 else 0)
        // Ortdan quvayotgan.
        if (kind == 2 || kind == 4) { put(Kit.ROCK, Vec3(x * .3f, .95f, 2.35f + (-chase - 1.5f) * .17f), rgb(.30f, .24f, .18f), Vec3(2.1f, 2.1f, 2.1f), axisX(-time * 5)) }
        val fin = -(length - s); if (fin > -70) { for (e in intArrayOf(-1, 1)) put(Kit.CYL, Vec3(e * w / 2, 2f, fin), GOLD, Vec3(.35f, 4f, .35f), metal = .8f, rough = .3f); box(Vec3(0f, 4.2f, fin), Vec3(w + .8f, .9f, .4f), RED); text("MARRA", Vec3(0f, 4.2f, fin + .25f), .8f, WHITE, glow = 1.2f) }
    }
    private companion object { const val LANE = 1.75f; const val TILE = 3f }
}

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

/** DRONES — kamera orqali: haqiqiy xona ustida faqat virtual energiya dronlari, odamlar hech qachon nishon emas. */
enum class Fire { TEAM, SQUAD, ROYALE, SNIPER, ZOMBIE, TARGETS, HOSTAGE, HOLD, MECH, DEFEND, DRONES }

/**
 * Birinchi shaxsdan otish. Nishon belgisi qo'l ortidan yuradi va raqibga yaqinlashganda o'zi yopishadi;
 * chimchilab turilsa o'q uziladi. Pana joyga o'tish va yurish avtomatik: e'tibor faqat nishonda.
 */
class Shooter(def: GameDef, private val mode: Fire) : StageGame(def) {
    private val theme get() = when (mode) { Fire.DRONES -> 6; Fire.ZOMBIE -> listOf(4, 2, 4, 2, 4)[stage]; Fire.MECH, Fire.DEFEND -> listOf(3, 1, 3, 4, 3)[stage]; Fire.TARGETS -> 0; else -> listOf(0, 1, 2, 5, 1)[stage] }
    override val place get() = when (theme) { 6 -> Place.ROOM; 0 -> Place.MOUNTAIN; 1 -> Place.DUSK; 2 -> Place.CITY; 3 -> Place.SPACE; 4 -> Place.CAVE; else -> Place.SWEET }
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
    private var blocked = 0; private var hp = 100f; private var ammo = 30; private var reload = 0f; private var gap = 0f; private var kills = 0; private var need = 10; private var spawnIn = 0f; private var alive = 100; private var base = 100f; private var mates = 0; private var score1 = 0; private var score2 = 0; private var combo = 0; private var comboT = 0f; private var locked: Foe? = null; private var cross = ZERO; private var aimX = 0f; private var aimY = 0f
    private val clip get() = when (mode) { Fire.SNIPER -> 5; Fire.MECH, Fire.DEFEND -> 80; else -> 30 }

    // ---------- Reality Strike: kamera konterda yuzma-yuz ----------
    /** Ikki telefon: har biri raqibni o'z xonasida golografik avatar sifatida ko'radi. Haqiqiy odam hech qachon nishon emas. */
    private val duel get() = mode == Fire.DRONES && netSeats.size == 2
    private var energy = 3; private var frozen = 0f; private var tags = 0; private var against = 0; private var shield = false
    val strike get() = tags to against
    override val live get() = if (duel) "%.2f,%d,%d".format(java.util.Locale.US, aimX, energy, if (frozen > 0) 1 else 0) else null
    /** Tegish faqat nishonga olingan tomon tomonidan qabul qilinadi: qalqon bo'lsa qaytaradi, energiya tugasa 3 soniya muzlaydi. */
    override fun receive(from: Int, data: String) {
        if (!duel || state != State.PLAY) return
        when (data) {
            "t" -> if (frozen <= 0) { if (c.guard) { blocked++; play(Sound.BELT); send?.invoke("b") } else { energy--; hurt = 1f; play(Sound.WOOD); if (energy <= 0) { frozen = 3f; against++; send?.invoke("f"); play(Sound.LOSE); if (against >= 5) lose() } } }
            "f" -> { tags++; add(80); play(Sound.PIN); if (tags >= 5) win(200 + (tags - against) * 40) }
            "b" -> play(Sound.BELT)
        }
    }
    override fun build() {
        energy = 3; frozen = 0f; tags = 0; against = 0
        foes.clear(); walls.clear(); fx.clear(); rounds.clear(); hp = 100f; ammo = clip; reload = 0f; kills = 0; spawnIn = 1f; alive = 100; base = 100f; score1 = 0; score2 = 0; combo = 0; walk = 0f; hurt = 0f; shot = 0f
        need = when (mode) { Fire.DRONES -> 10 + stage * 4; Fire.TARGETS -> 18 + stage * 5; Fire.SNIPER -> 7 + stage * 2; Fire.ZOMBIE -> 16 + stage * 7; Fire.ROYALE -> 12 + stage * 3; Fire.TEAM -> 5; Fire.HOSTAGE -> 12 + stage * 3; else -> 14 + stage * 5 }
        left = when (mode) { Fire.DRONES -> 80f + stage * 10; Fire.TARGETS -> 50f; Fire.SNIPER -> 85f; Fire.TEAM -> 150f; Fire.HOLD, Fire.DEFEND -> 60f + stage * 12; else -> 110f + stage * 10 }
        val w = if (theme == 4) rgb(.12f, .13f, .12f) else if (theme == 3) rgb(.20f, .22f, .30f) else if (theme == 5) rgb(.52f, .38f, .22f) else if (theme == 1) rgb(.34f, .20f, .13f) else rgb(.34f, .35f, .36f)
        if (mode != Fire.TARGETS && mode != Fire.DRONES) for (k in 0 until 11) { val a = -1 + 2f * k / 10; val z = -9f - rnd.nextFloat() * 22; walls += if (rnd.nextInt(3) == 0) Wall(Vec3(a * z * -.44f, .55f, z), Vec3(1.0f, 1.1f, 1.0f), rgb(.36f, .20f, .09f), Kit.SOFT) else Wall(Vec3(a * z * -.44f, .58f, z), Vec3(2f + rnd.nextFloat() * 1.4f, 1.16f, .55f), w) }
        if (mode != Fire.DRONES) for (k in 0 until 9) { val e = if (k % 2 == 0) -1 else 1; val z = -14f - k * 5f; val h = 4f + rnd.nextFloat() * 7; walls += Wall(Vec3(e * (12f + rnd.nextFloat() * 9), h / 2, z), Vec3(6f, h, 7f), if (rnd.nextBoolean()) w else floatArrayOf(w[0] * .7f, w[1] * .7f, w[2] * .75f, 1f)) }
        if (mode != Fire.DRONES) for (k in 0..5) walls += Wall(Vec3((k - 2.5f) * 13, 5f, -58f), Vec3(12f, 8f + rnd.nextFloat() * 9, 8f), w)
        goal = ""
    }
    private fun spawn() {
        val r = rnd; val w = walls.filter { it.p.y < 1f }
        when (mode) {
            Fire.DRONES -> { val f = Foe((r.nextFloat() - .5f) * 4.4f, -3.2f - r.nextFloat() * 3.2f, Look.random(r), 8, 26f + stage * 9); f.y = 1.0f + r.nextFloat() * 1.2f; f.fire = 1.2f + r.nextFloat() * 1.5f; foes += f }
            Fire.TARGETS -> { val f = Foe((r.nextFloat() - .5f) * 8.5f, -9f - r.nextFloat() * 14, Look.random(r), if (r.nextInt(5) == 0 && stage > 0) 6 else 5, 1f); f.y = .6f + r.nextFloat() * 2.4f; f.friend = f.kind == 6; foes += f }
            Fire.ZOMBIE -> { val z = -26f - r.nextFloat() * 10; val boss = stage == 4 && kills > need - 3 && foes.none { it.kind == 3 && it.hp0 > 200 }; foes += Foe((r.nextFloat() - .5f) * 18, z, Look(rgb(.22f, .34f, .16f), rgb(.16f, .13f, .10f), rgb(.10f, .10f, .12f), DARK, 2, if (boss) 1.9f else .92f + r.nextFloat() * .2f), 3, if (boss) 420f else 40f + stage * 12) }
            Fire.MECH -> { val big = r.nextInt(4) == 0; foes += Foe((r.nextFloat() - .5f) * 17, -22f - r.nextFloat() * 12, Look(STEEL, PAINT[r.nextInt(5)], DARK, DARK, 3, if (big) 2.3f else 1.5f, .8f), 4, if (big) 190f else 90f) }
            Fire.DEFEND -> if (r.nextBoolean()) { val f = Foe((r.nextFloat() - .5f) * 20, -32f, Look.random(r), 7, 45f); f.y = 4f + r.nextFloat() * 5; foes += f } else foes += Foe((r.nextFloat() - .5f) * 20, -30f, Look(rgb(.20f, .08f, .30f), rgb(.28f, .07f, .36f), rgb(.10f, .04f, .16f), DARK, 2, 1.15f), 3, 60f + stage * 10)
            else -> { val c0 = w.filter { q -> foes.none { it.dead == 0f && abs(it.home - q.p.x) < 1.5f && abs(it.z - q.p.z) < 2f } }.randomOrNull(r) ?: return; val far = mode == Fire.SNIPER; val z = if (far) c0.p.z * 1.5f - 14 else c0.p.z - .9f; val f = Foe(c0.p.x * (if (far) 1.3f else 1f), z, Look(Look.SKINS[r.nextInt(4)], listOf(rgb(.35f, .06f, .05f), rgb(.28f, .20f, .10f), rgb(.16f, .18f, .20f))[r.nextInt(3)], rgb(.10f, .10f, .11f), rgb(.12f, .12f, .10f), 1), if (far) 2 else 1, if (stage == 4 && r.nextInt(5) == 0) 130f else 60f + stage * 8)
                if (mode == Fire.HOSTAGE && r.nextInt(4) == 0) { foes += Foe(f.x, f.z, Look(Look.SKINS[r.nextInt(4)], rgb(.75f, .74f, .70f), rgb(.12f, .20f, .42f), rgb(.05f, .03f, .02f), 0), 1, 1f).apply { friend = true; t = -r.nextFloat() } } else foes += f.apply { t = -r.nextFloat() } }
        }
    }
    private fun center(f: Foe) = Vec3(f.x, when (f.kind) { 5, 6, 7, 8 -> f.y; 1 -> lerp(.55f, 1.28f, f.out); else -> 1.25f * f.look.size }, f.z)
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
        if (frozen <= 0f && c.on && (c.act && (auto || mode != Fire.SNIPER && mode != Fire.TARGETS) || c.press) && gap <= 0 && reload <= 0) shoot(ray)
        if (ammo <= 0 && reload <= 0) { reload = if (mode == Fire.SNIPER) 1.6f else 1.1f; play(Sound.BELT) }
        if (duel) { frozen = max(0f, frozen - dt); if (frozen <= 0f && energy <= 0) energy = 3
            if (foes.none { it.kind == 9 }) foes += Foe(0f, -5f, Look(CYAN, rgb(.05f, .55f, .75f), rgb(.03f, .20f, .35f), CYAN, 0), 9, 1e9f) }
        spawnIn -= dt; val most = when (mode) { Fire.TARGETS -> 3 + stage / 2; Fire.ZOMBIE -> 5 + stage * 2; Fire.SNIPER -> 3; Fire.TEAM -> 5; Fire.DRONES -> 2 + stage / 2; else -> 4 + stage }
        if (!duel && spawnIn <= 0 && foes.count { it.dead == 0f } < most) { spawn(); spawnIn = when (mode) { Fire.TARGETS -> .5f; Fire.TEAM -> 1.4f; else -> 1.25f - heat * .6f } }
        for (f in foes) foe(f, dt); foes.removeAll { it.dead > 1.6f }
        for (r in rounds) { r.p += r.v * dt; r.t -= dt; if (r.p.z > -.6f) { r.t = 0f; if (mode == Fire.DRONES && c.guard) { blocked++; add(5); play(Sound.BELT); repeat(5) { fx += Fx(r.p, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, -rnd.nextFloat()) * 2f, .3f, CYAN, .05f) } } else hurt(6f + heat * 7) } }; rounds.removeAll { it.t <= 0 }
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
        if (f.kind == 9) { if (f.aim < .5f) { send?.invoke("t"); f.hit = 1f; repeat(4) { fx += Fx(end, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat(), rnd.nextFloat() - .5f) * 3f, .35f, CYAN, .07f) } }; return }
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
            9 -> { val d = rivals.values.firstOrNull()?.data?.split(',') ?: emptyList(); val rx = d.getOrNull(0)?.toFloatOrNull() ?: 0f; f.x += (-rx * 2.2f - f.x) * min(1f, dt * 8); f.aim = if (d.getOrNull(2) == "1") 1f else 0f; f.fire = (d.getOrNull(1)?.toFloatOrNull() ?: 3f) }
            8 -> { f.x = f.home + sin(f.t * (.8f + heat * .9f) + f.ph) * 1.3f; f.fire -= dt; f.aim = if (f.fire < .8f) 1 - f.fire / .8f else 0f; if (f.fire < 0) { f.fire = 3.2f - heat * 1.4f; rounds += Round(center(f), (Vec3(rnd.nextFloat() * .4f - .2f, 1.45f, 0f) - center(f)).normalized() * (3.6f + heat * 2.4f), 4f); play(Sound.WHOOSH) } }
            7 -> { f.x = f.home + sin(f.t * 1.3f + f.ph) * 5; f.z = min(-11f, f.z + dt * 3); f.fire -= dt; if (f.fire < 0) { f.fire = 2.4f - heat; rounds += Round(center(f), (Vec3(0f, 1.4f, 0f) - center(f)).normalized() * 14f, 4f) } }
        }
    }
    private fun check() {
        goal = if (duel) (if (frozen > 0) "Muzlatildingiz: %.1f s".format(frozen) else "Siz $tags : $against raqib · energiya $energy/3 · 5 ta tegish — g‘alaba") else when (mode) { Fire.DRONES -> "Dron $kills / $need · ikki ochiq kaft — qalqon (qaytarildi $blocked)"; Fire.TEAM -> "Jamoangiz $score1 : $score2 raqib. $need talik ustunlik kerak"; Fire.ROYALE -> "Maydonda ${max(1, alive)} kishi qoldi. Yo‘q qilindi $kills / $need"; Fire.HOLD, Fire.DEFEND -> "Baza ${base.toInt()}%. Vaqt tugaguncha himoya qiling"; Fire.TARGETS -> "Nishon $kills / $need. Ko‘k doirani otmang"; Fire.HOSTAGE -> "Raqib $kills / $need. Oq kiyimlilarni otmang"; else -> "Raqib $kills / $need" } + "   ·   ${if (reload > 0) "o‘qlanmoqda" else "$ammo o‘q"}   ·   ${max(0f, hp).toInt()}%"
        if (duel) return
        when (mode) { Fire.TEAM -> if (score1 - score2 >= need || score1 >= 24) win(150 + hp.toInt()) else if (score2 - score1 >= need) lose(); Fire.HOLD, Fire.DEFEND -> {}; else -> if (kills >= need) win(100 + hp.toInt() + left.toInt() * 2) }
    }
    override fun timeUp() { if (duel) { if (tags > against) win(150 + tags * 20) else lose(); return }
         if (mode == Fire.HOLD || mode == Fire.DEFEND || mode == Fire.TEAM && score1 > score2) win(150 + base.toInt()) else lose() }

    override fun paint(i: GameInput) {
        val groundC = when (theme) { 0 -> GRASS; 1 -> rgb(.22f, .14f, .07f); 2 -> rgb(.06f, .065f, .08f); 3 -> rgb(.13f, .13f, .18f); 4 -> rgb(.07f, .09f, .06f); else -> SAND }
        if (mode != Fire.DRONES) box(Vec3(0f, -.1f, -60f), Vec3(260f, .2f, 260f), groundC, rough = if (theme == 2) .35f else 1f)
        for (w in walls) { put(w.kind, w.p, w.c, w.s, rough = .85f); if (w.p.y > 1.5f) { val n = (w.s.y / 2.2f).toInt(); for (f in 1..n) box(w.p + Vec3(0f, -w.s.y / 2 + f * 2f, w.s.z / 2 + .02f), Vec3(w.s.x * .78f, .7f, .05f), if (theme == 2) GOLD else GLASSC, rough = .15f, glow = if (theme == 2 && (f + w.p.x.toInt()) % 3 != 0) 1.1f else 0f) } else box(w.p + Vec3(0f, w.s.y / 2 + .03f, 0f), Vec3(w.s.x + .08f, .07f, w.s.z + .08f), DARK) }
        if (mode != Fire.DRONES) for (k in 0..26) { val h = k * 7919 % 100 / 100f; val e = if (k % 2 == 0) -1 else 1; if (theme == 0) put(if (k % 3 == 0) Kit.TREE else Kit.ROUND, Vec3(e * (8.5f + h * 26), 0f, -10f - k * 2.1f), rgb(.07f + h * .06f, .22f, .05f), Vec3(1.6f, 1.6f, 1.6f)) else if (k < 14) put(Kit.ROCK, Vec3(e * (7f + h * 18), .2f, -6f - k * 3f), floatArrayOf(groundC[0] * 1.5f, groundC[1] * 1.5f, groundC[2] * 1.5f, 1f), Vec3(1.2f + h, .9f, 1.2f)) }
        if (theme == 3) for (k in 0..5) ball(Vec3(-30f + k * 13, .5f, -42f), 3.2f, CYAN, .2f, .5f)
        for (f in foes) draw(f)
        for (r in rounds) ball(r.p, if (mode == Fire.DRONES) .11f else .16f, if (mode == Fire.DRONES) PINK else ORANGE, glow = 4f)
        if (mode == Fire.DRONES && c.guard && state == State.PLAY) { put(Kit.RING, camera.apply(Vec3(0f, -.05f, -.7f)), CYAN, Vec3(.55f, .55f, .55f), camera.rot * axisX(PI.toFloat() / 2), glow = 2.5f) }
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
            8 -> { val p = Vec3(f.x, f.y - f.dead * f.dead * 4, f.z); val spin = f.t * 30; ball(p, .26f, rgb(.10f, .11f, .14f), .3f, tint, .6f); put(Kit.RING, p, if (f.aim > .3f) RED else CYAN, Vec3(.46f, .46f, .46f), axisZ(sin(f.t + f.ph) * .3f + f.dead * 5), glow = 2.5f + f.aim * 2); for (a in 0..3) { val u = a * PI.toFloat() / 2 + .78f; val o = p + Vec3(cos(u) * .30f, .10f, sin(u) * .30f); put(Kit.CYL, o, STEEL, Vec3(.16f, .012f, .03f), axisY(spin + a), .7f, .3f); limb(p, o, .012f, DARK) }; ball(p + Vec3(0f, 0f, .18f), .09f, if (f.aim > .3f) RED else CYAN, glow = 3f); if (f.hp0 > 30 && f.dead == 0f) bar(p + Vec3(0f, .32f, 0f), .5f, .04f, f.hp / f.hp0, CYAN) }
            9 -> { person(Vec3(f.x, 0f, f.z), PI.toFloat(), f.look, if (f.aim > .5f) Act.FALL else Act.SHOOT, if (f.aim > .5f) .9f else 0f, Kit.GUN, tint = 1.2f + f.hit * 2f)
                for (k in 0 until 3) ball(Vec3(f.x - .2f + k * .2f, 2.15f, f.z), .12f, if (k < f.fire.toInt()) CYAN else DARK, glow = if (k < f.fire.toInt()) 2.5f else 0f)
                put(Kit.RING, Vec3(f.x, .03f, f.z), CYAN, Vec3(1.1f, 1.1f, .6f), FLAT, glow = 2f) }
            7 -> { val p = Vec3(f.x, f.y - f.dead * f.dead * 6, f.z); put(Kit.SHIP, p, PURPLE, Vec3(1.7f, 1.7f, 1.7f), axisY(PI.toFloat()) * axisZ(sin(f.t * 1.3f + f.ph) * .5f + f.dead * 4), .5f, .3f, tint); ball(p + Vec3(0f, 0f, 1.2f), .4f, CYAN, glow = 2f) }
            else -> { val y = if (f.kind == 1) (f.out - 1) * .78f else 0f; val act = if (f.dead > 0) Act.FALL else if (f.kind == 3) Act.RUN else if (f.kind == 4) (if (f.aim > 0) Act.SHOOT else Act.RUN) else if (f.friend) Act.WIN else if (f.out < .5f) Act.CROUCH else Act.SHOOT
                person(Vec3(f.x, if (f.dead > 0) 0f else max(y, -.5f), f.z), yaw, f.look, act, if (f.dead > 0) min(1f, f.dead * 1.4f) else if (f.kind == 3 || f.kind == 4) f.t * (1.0f + heat * .6f) else 0f, if (f.friend || f.kind == 3) 0 else Kit.GUN, tint = tint)
                if (f.aim > .3f && f.dead == 0f && !f.friend) ball(center(f) + Vec3(0f, .75f * f.look.size, 0f), .10f + .06f * f.aim, RED, glow = 3f * f.aim); if (f.hp0 > 100 && f.dead == 0f) bar(center(f) + Vec3(0f, 1.0f * f.look.size, 0f), 1.4f, .10f, f.hp / f.hp0, RED) }
        }
    }
}

// ======================== Kosmik parvoz ========================

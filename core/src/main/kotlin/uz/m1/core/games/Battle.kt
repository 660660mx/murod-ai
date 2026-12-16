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

/** Jang uslubi: kurashchi ko'rinishi, qurol va maydon. */
class FightRules(val kind: Int = 0, val weapon: Int = 0, val first: Boolean = false, val grapple: Boolean = false, val dragon: Boolean = false, val crowd: Int = 0, val arena: Int = 0)

/**
 * Yakkama-yakka jang. Havoga musht urasiz — qahramon uradi; ikkala qo'l yuz oldida — himoya; yon tomonga siljish —
 * chap berish; chimchilash — yig'ilgan kuchli zarba. Raqib zarbadan oldin qizil bo'lib ogohlantiradi.
 */
class Fight(def: GameDef, private val r: FightRules) : StageGame(def) {
    private val theme get() = (r.arena + stage) % 5
    override val place get() = listOf(Place.DUSK, Place.CITY, Place.CAVE, Place.MOUNTAIN, Place.SPACE)[theme]
    override val haze get() = listOf(Vec3(.66f, .32f, .22f), Vec3(.06f, .06f, .12f), Vec3(.22f, .08f, .05f), Vec3(.64f, .74f, .80f), Vec3(.05f, .04f, .10f))[theme]
    override val light get() = if (theme in listOf(1, 2, 4)) Vec3(1.35f, 1.2f, 1.3f) else Vec3(1.5f, 1.36f, 1.15f)
    override val ground: Float? = null; override val needWide get() = if (r.first) .42f else .46f; override val needTall get() = .42f; override val shadow get() = 2.6f to 3.4f
    override val showHands get() = r.first; override val handScale get() = if (r.first) 1.25f else 1f
    private var shake = 0f
    override val camera get() = if (r.first) Pose(Vec3(px * .5f + sin(time * 50) * shake * .04f, 1.58f, .2f), axisX(-.10f)) else look(Vec3(2.15f + px * .4f + sin(time * 50) * shake * .05f, 1.85f, 2.25f), Vec3(.02f + px * .25f, .98f, -.95f))

    private class F(val look: Look, val name: String, val max: Float) { var hp = max; var act = Act.IDLE; var k = 0f; var dur = 1f; var left = false; var x = 0f; var power = 0f; var hit = 0f; var push = 0f
        fun go(a: Act, d: Float, l: Boolean = false) { act = a; k = 0f; dur = d; left = l }
        fun tick(dt: Float) { hit = max(0f, hit - dt * 4); push *= 1 - min(1f, dt * 5); if (act != Act.IDLE && act != Act.FALL && act != Act.WIN) { k += dt / dur; if (k >= 1) { act = Act.IDLE; k = 0f } } else if (act == Act.FALL) k = min(1f, k + dt * 1.1f) else if (act == Act.WIN) k = (k + dt) % 1f } }
    private var me = F(Look.random(kotlin.random.Random(2)), "Siz", 100f); private var foe = me; private var px = 0f; private var think = 1f; private var plan = 0; private var tell = 0f; private var round = 1; private var won = 0; private var lost = 0; private var pause = 0f; private var combo = 0; private var comboT = 0f; private class Spark(val p: Vec3, val v: Vec3, var t: Float, val c: FloatArray); private val sparks = ArrayList<Spark>(); private var beaten = 0; private var sent = 0; private var word = ""; private var wordT = 0f
    /** Nafas: to'xtovsiz tartibsiz urish zarbani kuchsizlantiradi. */
    private var breath = 1f
    private val duel get() = netSeats.size == 2

    override fun build() { round = 1; won = 0; lost = 0; beaten = 0; me = F(hero(), "Siz", 100f + if (r.grapple) 30f else 0f); rival(); pause = 1.2f; sparks.clear(); left = -1f; word = ""; shake = 0f }
    private fun hero() = when { r.dragon -> Look(rgb(.20f, .40f, .10f), rgb(.55f, .10f, .06f), DARK, DARK, 2, 1.05f); r.kind == 3 -> Look(STEEL, BLUE, rgb(.14f, .16f, .22f), DARK, 3, 1.05f, .7f); r.kind == 4 -> Look(Look.SKINS[0], rgb(.05f, .05f, .08f), rgb(.05f, .05f, .08f), rgb(.05f, .05f, .08f), 4); r.kind == 5 -> Look(Look.SKINS[0], rgb(.55f, .06f, .05f), DARK, rgb(.50f, .36f, .18f), 5); r.kind == 1 -> Look(Look.SKINS[0], STEEL, rgb(.30f, .32f, .36f), STEEL, 1, 1f, .6f); else -> Look(Look.SKINS[0], if (r.grapple) Look.SKINS[0] else WHITE, if (r.grapple) BLUE else DARK, rgb(.04f, .025f, .015f), 0) }
    private fun rival() {
        val boss = stage == 4 && beaten >= r.crowd; val n = NAMES[(stage * 3 + beaten + def.id) % NAMES.size]; val k = if (r.dragon) 2 else if (r.kind == 0 && boss) 2 else r.kind; val s = Look.SKINS[rnd.nextInt(4)]; val col = PAINT[(stage + beaten * 2) % 6].let { if (it === BLUE && k == 3) RED else it }
        foe = F(Look(if (k == 2) rgb(.40f, .12f, .10f) else if (k == 3) STEEL else s, if (r.grapple) s else col, if (r.grapple) col else rgb(.07f, .07f, .09f), if (k == 4 || k == 1) col else rgb(.04f, .025f, .015f), k, if (boss) 1.22f else 1f + rnd.nextFloat() * .06f, if (k == 3 || k == 1) .6f else 0f), n, (70f + stage * 18 + hard * 12) * (if (boss) 1.4f else 1f) * (if (r.crowd > 0) .55f else 1f)); think = 1.6f; plan = 0; tell = 0f
        if (duel) foe = F(Look.random(kotlin.random.Random(netSeats.sum()), r.kind), rivals.values.firstOrNull()?.name ?: "Raqib", me.max)
    }
    private fun say(s: String) { word = s; wordT = .8f }
    private fun spark(p: Vec3, n: Int, c0: FloatArray) = repeat(n) { sparks += Spark(p, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() * .9f, rnd.nextFloat() - .5f) * 4f, .4f, c0) }

    override fun play(i: GameInput) {
        val dt = i.dt; me.tick(dt); foe.tick(dt); shake = max(0f, shake - dt * 4); wordT -= dt; comboT -= dt; if (comboT < 0) combo = 0; sparks.forEach { it.t -= dt }; sparks.removeAll { it.t <= 0 }
        if (pause > 0) { pause -= dt; goal = if (pause > .5f) "$round-raund: ${foe.name}" else "Jang!"; if (pause <= 0 && (me.hp <= 0 || foe.hp <= 0)) nextRound(); return }
        val want = (c.x + (if (c.on2) c.x2 else c.x)) * .5f; px += ((if (c.on) want * .75f else 0f) - px) * min(1f, dt * 8); me.x = px; me.power = min(1f, me.power + dt * .10f); breath = min(1f, breath + dt * .30f)
        // O'yinchi.
        if (c.guard && me.act != Act.HIT) { if (me.act != Act.BLOCK) me.go(Act.BLOCK, .25f) else me.k = .5f }
        else if (me.act == Act.IDLE || me.act == Act.BLOCK || me.k > .62f && me.act != Act.HIT) {
            if (c.press && me.power >= 1f) { me.power = 0f; strike(true, 26f, Act.KICK, false, "Kuchli zarba!") }
            else c.strikes.maxByOrNull { it.power }?.let { z -> val kick = z.up < -.55f; val upper = z.up > .62f; val b = .35f + .65f * breath; breath = max(0f, breath - .17f); strike(false, (4.2f + 3.2f * z.power) * b * (if (kick) 1.35f else if (upper) 1.2f else 1f), if (r.weapon != 0) Act.SWING else if (kick) Act.KICK else Act.PUNCH, z.left, if (upper) "Pastdan!" else "") }
        }
        if (duel) net() else if (foe.hp > 0) ai(dt)
        goal = "${foe.name}   ·   raund $won : $lost" + (if (combo > 1) "   ·   $combo ketma-ket" else "") + if (me.power >= 1f) "   ·   kuchli zarba tayyor: chimchilang" else ""
    }
    override fun pilot(v: View3) = Pilot(if (tell > 0 && tell < .25f) .9f else 0f, 0f, me.power >= 1f, tell <= 0 && breath > .5f || tell > .3f, false)
    private fun strike(special: Boolean, dmg: Float, act: Act, l: Boolean, msg: String) {
        me.go(act, if (special) .55f else if (r.grapple) .48f else .34f, l); play(Sound.WHOOSH); send?.invoke("z;${"%.1f".format(java.util.Locale.US, dmg)};${act.ordinal}")
        if (duel) { if (foe.act != Act.BLOCK) { foe.hit = 1f; spark(Vec3(.0f, 1.3f, -1.1f), 5, GOLD) }; return }
        val blocked = !special && (foe.act == Act.BLOCK && rnd.nextFloat() < .85f || tell <= 0 && rnd.nextFloat() < .10f + heat * .35f); if (blocked) { play(Sound.WOOD); spark(Vec3(foe.x, 1.35f, -.95f), 3, WHITE); return }
        val counter = tell > 0 && plan > 0; val d = dmg * (if (counter) 1.5f else 1f) * (1 + min(combo, 6) * .05f); foe.hp -= d; foe.hit = 1f; foe.push = .12f + (if (special) .3f else 0f); combo++; comboT = 1.5f; add((d * .7f).toInt()); play(if (r.weapon != 0) Sound.STONE else Sound.BALL); spark(Vec3(foe.x, 1.35f, -.95f), if (special) 14 else 6, if (r.weapon != 0 || r.kind == 3) GOLD else ORANGE); if (special) shake = 1f
        if (msg.isNotEmpty()) say(msg) else if (counter) say("Qarshi zarba!"); if (counter && rnd.nextFloat() < .75f || special || foe.act != Act.PUNCH && tell <= 0 && rnd.nextFloat() < .35f - heat * .2f) { foe.go(Act.HIT, .42f); tell = 0f; plan = 0; think = max(think, .45f - heat * .25f) }
        if (foe.hp <= 0) down(true)
    }
    private fun ai(dt: Float) {
        foe.x += (sin(time * .9f) * .28f - foe.x) * min(1f, dt * 2); if (foe.act == Act.HIT) return
        if (tell > 0) { tell -= dt; if (tell <= 0) { // zarba shu lahzada tegadi
                val side = plan == 2; foe.go(if (r.weapon != 0) Act.SWING else if (plan == 3) Act.KICK else Act.PUNCH, .42f, rnd.nextBoolean()); play(Sound.WHOOSH); val dodge = abs(px - foe.x) > .44f; val d = (8f + stage * 2.6f + hard * 1.6f) * (if (plan == 3) 1.5f else 1f) * (if (side) 1f else 1.05f)
                if (dodge) { say("Chap berdingiz!"); add(12); think = .9f } else if (me.act == Act.BLOCK) { me.hp -= d * .12f; play(Sound.WOOD); say("Himoya!"); add(6); me.power = min(1f, me.power + .18f); think = .7f } else { me.hp -= d; me.go(Act.HIT, .4f); shake = .9f; combo = 0; play(Sound.CRASH); spark(Vec3(px, 1.35f, -.3f), 6, RED) }
                plan = 0; if (me.hp <= 0) down(false) }; return }
        think -= dt; if (think <= 0) { val q = rnd.nextFloat(); if (q < .22f + heat * .16f) { foe.go(Act.BLOCK, .7f); think = .8f } else { plan = if (q > .86f) 3 else if (q > .6f) 2 else 1; tell = (.72f - heat * .30f) * (if (plan == 3) 1.3f else 1f); think = 1.35f - heat * .75f + rnd.nextFloat() * .5f } }
    }
    private fun down(mine: Boolean) { if (mine) { foe.hp = 0f; foe.go(Act.FALL, 1f); me.go(Act.WIN, 1f); won++; play(Sound.WIN); say("Nokaut!") } else { me.hp = 0f; me.go(Act.FALL, 1f); foe.go(Act.WIN, 1f); lost++; play(Sound.LOSE) }; pause = 2.6f; if (duel && !mine) send?.invoke("k") }
    private fun nextRound() {
        val need = if (r.crowd > 0) r.crowd + 1 else if (stage == 0) 1 else 2
        if (won >= need) { win(250 + me.hp.toInt()); return }; if (lost >= (if (r.crowd > 0) 1 else if (stage == 0) 1 else 2)) { lose(); return }
        round++; pause = 1.2f; val keep = me.hp; me = F(me.look, "Siz", me.max); if (r.crowd > 0) { me.hp = min(me.max, keep + 35f); beaten++; rival() } else if (duel) { foe.hp = foe.max; foe.act = Act.IDLE } else foe = F(foe.look, foe.name, foe.max); think = 1.3f
    }
    // ---------- Duel ----------
    override val live get() = "%.2f;%.0f;%d;%.2f".format(java.util.Locale.US, px, me.hp, me.act.ordinal, me.k)
    private fun net() { val d = rivals.values.firstOrNull()?.data?.split(";")?.mapNotNull { it.toFloatOrNull() } ?: return; if (d.size < 4) return; foe.x = lerp(foe.x, -d[0], .3f); if (pause <= 0) foe.hp = d[1].coerceIn(0f, foe.max); val a = Act.entries.getOrElse(d[2].toInt()) { Act.IDLE }; if (a == Act.BLOCK) { foe.act = a; foe.k = .5f } else if (foe.act == Act.BLOCK) foe.act = Act.IDLE }
    override fun receive(from: Int, data: String) {
        val d = data.split(";"); if (pause > 0) return
        if (d[0] == "k") { if (me.hp > 0) down(true); return }
        if (d[0] != "z") return; val dmg = (d.getOrNull(1)?.toFloatOrNull() ?: return).coerceIn(0f, 30f); foe.go(Act.entries.getOrElse(d.getOrNull(2)?.toIntOrNull() ?: 2) { Act.PUNCH }, .34f)
        if (abs(px - foe.x) > .60f) { say("Chap berdingiz!"); return }; if (me.act == Act.BLOCK) { me.hp -= dmg * .15f; play(Sound.WOOD) } else { me.hp -= dmg; me.go(Act.HIT, .3f); shake = .7f; play(Sound.CRASH) }; if (me.hp <= 0) down(false)
    }

    override fun paint(i: GameInput) {
        val g = listOf(rgb(.36f, .22f, .12f), rgb(.09f, .095f, .12f), rgb(.16f, .07f, .05f), rgb(.28f, .34f, .16f), rgb(.14f, .14f, .20f))[theme]
        box(Vec3(0f, -.1f, -20f), Vec3(120f, .2f, 120f), floatArrayOf(g[0] * .8f, g[1] * .8f, g[2] * .8f, 1f), rough = .9f)
        if (r.first || r.grapple) { // ring
            box(Vec3(0f, .03f, -1.2f), Vec3(5.2f, .12f, 5.2f), if (r.grapple) BLUE else rgb(.62f, .62f, .60f), rough = .8f); for (a in intArrayOf(-1, 1)) for (b in intArrayOf(-1, 1)) put(Kit.CYL, Vec3(a * 2.5f, .75f, -1.2f + b * 2.5f), if (a == b) RED else BLUE, Vec3(.12f, 1.5f, .12f)); for (k in 1..3) { val y = .35f + k * .33f; val col = listOf(RED, WHITE, BLUE)[k - 1]; limb(Vec3(-2.5f, y, -3.7f), Vec3(2.5f, y, -3.7f), .022f, col); for (e in intArrayOf(-1, 1)) limb(Vec3(e * 2.5f, y, -3.7f), Vec3(e * 2.5f, y, 1.2f), .022f, col) }
        } else { put(Kit.CYL, Vec3(0f, .01f, -.8f), g, Vec3(5.6f, .10f, 5.6f), rough = .7f); for (k in 0..15) { val a = k * PI.toFloat() / 8; put(Kit.SOFT, Vec3(cos(a) * 2.95f, .10f, -.8f + sin(a) * 2.95f), if (theme == 4 || theme == 1) CYAN else STONE, Vec3(.46f, .26f, .46f), axisY(-a), glow = if (theme == 4 || theme == 1) .8f else 0f) } }
        for (k in 0..13) { val a = PI.toFloat() * (k + .5f) / 14; val p = Vec3(cos(a) * 8.5f, 0f, -2f - sin(a) * 7f); when (theme) { 3 -> put(if (k % 2 == 0) Kit.ROUND else Kit.TREE, p, rgb(.08f, .25f, .05f), Vec3(1.2f, 1.3f, 1.2f)); 0 -> { put(Kit.CYL, p + Vec3(0f, 1.8f, 0f), rgb(.45f, .08f, .05f), Vec3(.4f, 3.6f, .4f)); if (k % 3 == 1) { box(p + Vec3(0f, 3.7f, 0f), Vec3(3.4f, .3f, .6f), rgb(.30f, .05f, .04f), facing(p)) } }; 1 -> { val h = 5f + (k * 37 % 7); box(p * 1.5f + Vec3(0f, h / 2, 0f), Vec3(3.4f, h, 3f), rgb(.05f, .055f, .09f), facing(p)); box(p * 1.36f + Vec3(0f, h * .6f, 0f), Vec3(1.8f, .35f, .1f), PAINT[k % 8], facing(p), glow = 2f) }; 2 -> { put(Kit.ROCK, p + Vec3(0f, 1.4f, 0f), rgb(.20f, .09f, .06f), Vec3(2.4f, 4.4f, 2.2f)); ball(p * .8f + Vec3(0f, 1.3f, 0f), .22f, ORANGE, glow = 3f + sin(time * 9 + k)) }; else -> limb(p, p + Vec3(0f, 4f, 0f), .10f, PURPLE, glow = 1.6f) } }
        if (r.first || r.grapple) for (k in 0..15) { val a = PI.toFloat() * (k + .5f) / 16; person(Vec3(cos(a) * 5.6f, -.5f, -1.5f - sin(a) * 5.2f), PI.toFloat() + (PI.toFloat() / 2 - a) * -1, CROWD[k % CROWD.size], if (sin(time * .7f + k) > .3f) Act.WIN else Act.IDLE, (time * .9f + k * .37f) % 1f) }
        val fx = foe.x; val fz = -1.45f - foe.push; val warn = if (tell > 0) .35f + .35f * sin(time * 30) else 0f
        person(Vec3(fx, .06f, fz), PI.toFloat(), foe.look, foe.act, foe.k, r.weapon, foe.left, foe.hit * 1.2f + warn); if (r.dragon) wings(Vec3(fx, 1.35f, fz - .15f), 0f, foe.look.shirt)
        if (tell > 0) { ball(Vec3(fx, 2.15f * foe.look.size, fz), .13f, RED, glow = 4f); text(if (plan == 3) "⚡" else "!", Vec3(fx, 2.42f * foe.look.size, fz), .34f, if (plan == 3) WHITE else RED, glow = 3f) }
        if (!r.first) { person(Vec3(px - .05f, .06f, me.push), 0f, me.look, me.act, me.k, r.weapon, me.left, me.hit); if (r.dragon) wings(Vec3(px, 1.35f, .15f), PI.toFloat(), me.look.shirt) }
        for (s in sparks) { val u = .4f - s.t; ball(s.p + s.v * u + Vec3(0f, -6f * u * u, 0f), .05f, s.c, glow = 3f) }
        val top = camera.pos + camera.rot.rotate(Vec3(0f, 0f, -2f)); val q = camera.rot; val w = if (needW(i) < .5f) .56f else .85f; val up = if (needW(i) < .5f) .84f else .62f
        fun hud(x: Float, k: Float, col: FloatArray, name: String) { val p = top + q.rotate(Vec3(x, up, 0f)); bar(p, w, .055f, k, col, q); text(name, p + q.rotate(Vec3(0f, .085f, .02f)), .075f, WHITE, q, 1f, w) }
        hud(-w * .56f, me.hp / me.max, GREEN, "Siz"); hud(w * .56f, foe.hp / foe.max, RED, foe.name); bar(top + q.rotate(Vec3(-w * .56f, up - .06f, 0f)), w, .020f, me.power, GOLD, q)
        if (wordT > 0) text(word, top + q.rotate(Vec3(0f, up - .30f, .1f)), .13f + wordT * .05f, GOLD, q, 1.5f, w * 1.8f)
    }
    private fun needW(i: GameInput) = i.view.width / i.view.height
    private fun wings(p: Vec3, yaw: Float, col: FloatArray) { for (e in floatArrayOf(-1f, 1f)) put(Kit.WING, p, col, Vec3(e * 1.1f, .9f, 2f), axisY(yaw) * axisZ(e * (.35f + .2f * sin(time * 4))) * axisY(-e * .35f)) }
    private companion object { val NAMES = listOf("Alpomish", "Qora Bo‘ron", "Temir Musht", "Shunqor", "Yo‘lbars", "Soya", "Chaqmoq", "To‘fon", "Olov Shayx", "Muz Bek", "Po‘lat", "Arslon", "Qirg‘iy", "Dev"); val CROWD = List(7) { Look.random(kotlin.random.Random(it * 7 + 3)) } }
}

// ======================== Sarguzasht ========================

/** Topshiriq turi: zindon, orol, ajdar, sehr, omon qolish, qutqaruv... */
class QuestRules(val hero: Int = 0, val magic: Boolean = false, val biome: Int = 0, val survive: Boolean = false, val gather: Boolean = false, val rescue: Boolean = false, val hunt: Boolean = false, val boss: Int = 2)

/**
 * Sarguzasht: tepadan-orqadan ko'rinish. Qahramon qo'l ko'rsatgan tomonga yuradi, yaqin raqibga o'zi uradi;
 * chimchilash — maxsus kuch. Har bosqichda yangi xarita, topshiriq va beshinchisida boshliq.
 */
class Quest(def: GameDef, private val r: QuestRules) : StageGame(def) {
    private val theme get() = (r.biome + stage * (if (r.biome == 4) 0 else 1)) % 5
    override val place get() = listOf(Place.MOUNTAIN, Place.DUSK, Place.SWEET, Place.CITY, Place.CAVE)[theme]
    override val haze get() = listOf(Vec3(.60f, .72f, .74f), Vec3(.62f, .34f, .24f), Vec3(.86f, .76f, .64f), Vec3(.07f, .08f, .15f), Vec3(.11f, .08f, .07f))[theme]
    override val light get() = if (theme >= 3) Vec3(1.1f, 1.05f, 1.15f) else Vec3(1.5f, 1.38f, 1.2f)
    override val ground: Float? = null; override val needWide get() = .42f; override val needTall get() = .42f; override val shadow get() = 8f to 11f
    override val camera get() = look(Vec3(me.x + sin(time * 50) * shake * .06f, 8.4f, me.z + 7.2f), Vec3(me.x, .6f, me.z - 1.2f))
    private var me = ZERO; private var yaw = 0f; private var hp = 100f; private var top = 100f; private var mana = 1f; private var hit = 0f; private var run = 0f; private var swing = 0f; private var level = 1; private var xp = 0; private var shake = 0f; private var keys = 0; private var goods = 0; private var need = 0; private var saved = 0; private var night = 0f; private var bossOn = false; private var moving = false
    private class M(var p: Vec3, val look: Look, val kind: Int, var hp: Float) { val hp0 = hp; var yaw = 0f; var t = 0f; var hit = 0f; var dead = 0f; var fire = 1.5f; var wind = 0f; var dash = ZERO }
    private class P(val p: Vec3, val type: Int, val size: Float, val turn: Float) { var off = false; var hp = 3 } // 0 daraxt 1 tosh 2 sandiq 3 kalit 4 mahbus 5 darvoza 6 ustun 7 jon 8 resurs 9 uy
    private class Sh(var p: Vec3, val v: Vec3, val mine: Boolean, var t: Float, val pow: Float); private class Pop(val p: Vec3, val s: String, var t: Float, val c: FloatArray)
    private val foes = ArrayList<M>(); private val props = ArrayList<P>(); private val shots = ArrayList<Sh>(); private val pops = ArrayList<Pop>(); private var size = 20f; private var spawnIn = 2f; private var kills = 0; private var calm = 0f

    override fun build() {
        me = ZERO; calm = 0f; yaw = 0f; hp = 100f; top = 100f; mana = 1f; level = 1; xp = 0; keys = 0; goods = 0; saved = 0; night = 0f; bossOn = false; kills = 0; foes.clear(); props.clear(); shots.clear(); pops.clear(); size = 17f + stage * 3.5f; spawnIn = 2f; swing = 1f
        fun free(d: Float = 3f): Vec3 { repeat(40) { val p = Vec3((rnd.nextFloat() - .5f) * 2 * (size - 2), 0f, (rnd.nextFloat() - .5f) * 2 * (size - 2)); if (p.length() > 4.5f && props.none { (it.p - p).length() < d }) return p }; return Vec3(size * .7f, 0f, -size * .7f) }
        repeat(26 + stage * 6) { props += P(free(2f), if (theme == 4 || theme == 1) (if (rnd.nextInt(3) == 0) 6 else 1) else if (rnd.nextInt(4) == 0) 1 else 0, .8f + rnd.nextFloat() * .6f, rnd.nextFloat() * 6) }
        repeat(2 + stage) { props += P(free(), 2, 1f, rnd.nextFloat() * 6) }; repeat(2) { props += P(free(), 7, 1f, 0f) }
        need = when { r.survive -> 0; r.gather -> 8 + stage * 3; r.rescue -> 3 + stage; r.hunt -> 5 + stage * 2; else -> 3 }
        if (r.gather) repeat(need + 3) { props += P(free(), 8, 1f, rnd.nextFloat() * 6) }; if (r.rescue) repeat(need) { props += P(free(), 4, 1f, rnd.nextFloat() * 6) }; if (!r.survive && !r.gather && !r.rescue && !r.hunt) { repeat(3) { props += P(free(), 3, 1f, 0f) } }
        if (theme != 4) repeat(2) { props += P(free(5f), 9, 1f, rnd.nextInt(4) * PI.toFloat() / 2) }
        repeat(if (r.survive) 3 else 6 + stage * 2) { foes += monster(free()) }; left = if (r.survive) 60f + stage * 15 else 150f + stage * 20
    }
    private fun monster(p: Vec3, boss: Boolean = false): M {
        if (boss) return M(p, when (r.boss) { 3 -> Look(STEEL, RED, DARK, DARK, 3, 2.3f, .7f); 5 -> Look(Look.SKINS[3], PURPLE, DARK, PURPLE, 5, 1.8f); else -> Look(rgb(.45f, .10f, .07f), rgb(.30f, .06f, .05f), rgb(.12f, .03f, .03f), DARK, 2, 2.4f) }, 9, 250f + stage * 55 + hard * 30)
        val k = rnd.nextInt(if (stage == 0) 2 else 4); return M(p, when (k) { 0 -> Look(rgb(.22f, .38f, .14f), rgb(.20f, .14f, .07f), rgb(.12f, .09f, .05f), DARK, 2, .78f); 1 -> Look(Look.SKINS[1], rgb(.30f, .06f, .05f), DARK, rgb(.12f, .03f, .03f), 4, .95f); 2 -> Look(BONE, BONE, BONE, STEEL, 1, .98f); else -> Look(rgb(.30f, .14f, .42f), rgb(.18f, .06f, .28f), DARK, PURPLE, 5, 1f) }, k, 26f + k * 12 + stage * 11)
    }
    private fun pop(p: Vec3, s: String, c0: FloatArray) { pops += Pop(p + Vec3(0f, 2f, 0f), s, .9f, c0) }
    private fun gain(n: Int) { xp += n; add(n); if (xp >= level * 70 && level < 9) { xp = 0; level++; top += 14f; hp = min(top, hp + 40); pop(me, "$level-daraja!", GOLD); play(Sound.WIN) } }
    private fun solid(p: Vec3, rad: Float): Vec3 { var q = Vec3(p.x.coerceIn(-size, size), 0f, p.z.coerceIn(-size, size)); for (o in props) { if (o.off || o.type in listOf(3, 4, 7, 8)) continue; val m = when (o.type) { 9 -> 2.1f; 1 -> .75f * o.size; 2 -> .6f; 6 -> .5f; 5 -> 0f; else -> .42f } + rad; val d = q - o.p; val l = hypot(d.x, d.z); if (l < m && l > 1e-3f) q = Vec3(o.p.x + d.x / l * m, 0f, o.p.z + d.z / l * m) }; return q }
    private fun damage(m: M, d: Float) { m.hp -= d; m.hit = 1f; m.p = solid(m.p + (m.p - me).normalized() * (if (m.kind == 9) .05f else .35f), .4f); pop(m.p + Vec3(0f, m.look.size * .6f, 0f), "${d.toInt()}", WHITE); if (m.hp <= 0 && m.dead == 0f) { m.dead = .01f; kills++; gain(if (m.kind == 9) 250 else 14 + m.kind * 5); play(Sound.PIN); if (rnd.nextInt(6) == 0) props += P(m.p, 7, 1f, 0f) } }

    override fun play(i: GameInput) {
        val dt = i.dt; hit = max(0f, hit - dt * 4); shake = max(0f, shake - dt * 3); mana = min(1f, mana + dt * .14f); swing += dt * 2.7f; pops.forEach { it.t -= dt }; pops.removeAll { it.t <= 0 }; calm += dt; if (r.survive || calm > 3.5f) hp = min(top, hp + dt * (if (r.survive) 1.6f else 3f))
        val l = hypot(c.x, c.y); moving = c.on && l > .16f; if (moving) { val sp = min(1f, (l - .10f) * 2.2f) * (5.0f + level * .1f); me = solid(me + Vec3(c.x / l, 0f, -c.y / l) * (sp * dt), .35f); run += dt * (.8f + sp * .18f) }
        val aim = foes.filter { it.dead == 0f }.minByOrNull { (it.p - me).length() }; val d0 = aim?.let { (it.p - me).length() } ?: 99f; val reach = if (r.magic) 8.5f else 1.75f + (if (aim?.kind == 9) .9f else 0f)
        val face = if (aim != null && d0 < reach + .6f) aim.p - me else if (moving) Vec3(c.x, 0f, -c.y) else null; if (face != null) { var a = atan2(face.x, -face.z) - yaw; while (a > PI) a -= 2 * PI.toFloat(); while (a < -PI) a += 2 * PI.toFloat(); yaw += a * min(1f, dt * 13) }
        if (aim != null && d0 < reach && swing >= 1f) { swing = 0f; play(Sound.WHOOSH); val pow = 13f + level * 3.5f; if (r.magic) shots += Sh(me + Vec3(0f, 1.2f, 0f), (aim.p + Vec3(0f, .9f * aim.look.size, 0f) - me - Vec3(0f, 1.2f, 0f)).normalized() * 15f, true, 1.2f, pow * .72f) else for (m in foes) if (m.dead == 0f && (m.p - me).length() < reach + .3f && (m.p - me).normalized().dot((aim.p - me).normalized()) > .35f) damage(m, pow) }
        if (c.press && mana >= .5f) { mana -= .5f; shake = .7f; play(Sound.CRASH); pops += Pop(me, "o", .5f, if (r.magic) CYAN else ORANGE); for (m in foes) if (m.dead == 0f && (m.p - me).length() < 4.6f) damage(m, 30f + level * 8) }
        for (s in shots) { s.p += s.v * dt; s.t -= dt; if (s.mine) foes.firstOrNull { it.dead == 0f && hypot(it.p.x - s.p.x, it.p.z - s.p.z) < .55f * it.look.size + .2f }?.let { damage(it, s.pow); s.t = 0f } else if (hypot(s.p.x - me.x, s.p.z - me.z) < .5f) { s.t = 0f; wound(s.pow) } }; shots.removeAll { it.t <= 0 }
        for (m in foes) think(m, dt); foes.removeAll { it.dead > 1.3f }
        for (o in props) { if (o.off) continue; val near = (o.p - me).length(); when (o.type) { 2 -> if (near < 1.35f) { o.off = true; gain(45); play(Sound.GEAR); pop(o.p, "💎", WHITE); mana = 1f }; 3 -> if (near < 1.1f) { o.off = true; keys++; play(Sound.WIN); pop(o.p, "🔑", WHITE) }; 4 -> if (near < 1.3f) { o.off = true; saved++; gain(50); play(Sound.WIN); pop(o.p, "👍", WHITE) }; 7 -> if (near < 1f && hp < top) { o.off = true; hp = min(top, hp + 35); play(Sound.TICK); pop(o.p, "❤️", WHITE) }; 8 -> if (near < 1.1f) { o.off = true; goods++; gain(15); play(Sound.WOOD) } } }
        spawnIn -= dt; if (spawnIn <= 0 && foes.count { it.dead == 0f } < (if (r.survive) 7 + stage * 3 else 4 + stage)) { spawnIn = if (r.survive) 1.5f - heat * .8f else 5f; val a = rnd.nextFloat() * 6.28f; foes += monster(solid(me + Vec3(cos(a), 0f, sin(a)) * 11f, .4f)) }
        val ready = when { r.survive -> false; r.gather -> goods >= need; r.rescue -> saved >= need; r.hunt -> kills >= need; else -> keys >= need }
        if (stage >= 1 && !bossOn && (ready || r.survive && left < 25 && stage == 4)) { bossOn = true; foes += monster(solid(me + Vec3(0f, 0f, -9f), 1f), true); play(Sound.HORN); pop(me, "Boshliq keldi!", RED) } else if (ready && (stage == 0 || bossOn && foes.none { it.kind == 9 })) win(200 + hp.toInt() + left.toInt())
        goal = when { bossOn && foes.any { it.kind == 9 } -> "Boshliqni yenging!"; r.survive -> "Omon qoling"; r.gather -> "Zaxira: $goods / $need"; r.rescue -> "Qutqarildi: $saved / $need"; r.hunt -> "Ov: $kills / $need"; else -> "Kalit: $keys / $need" } + "   ·   ${max(0f, hp).toInt()} jon   ·   $level-daraja" + if (mana >= .5f) "   ·   kuch tayyor" else ""
    }
    override fun pilot(v: View3): Pilot { val need = props.filter { !it.off && (it.type in listOf(3, 4, 8) || it.type == 7 && hp < top * .5f) }.minByOrNull { (it.p - me).length() }?.p; val f = foes.filter { it.dead == 0f }.minByOrNull { (it.p - me).length() }; val d = f?.let { (it.p - me).length() } ?: 99f; val boss = foes.firstOrNull { it.kind == 9 }?.p; val flee = f != null && d < 2.8f && f.wind > 0 || r.magic && d < 3f; val to = if (flee) me + (me - f!!.p) else if (d < 3.5f && !r.magic) f!!.p else if (hp < top * .4f && need != null) need else boss ?: need ?: f?.p ?: me
        // Daraxtga tiqilib qolmaslik uchun yo'l biroz yonga buriladi.
        var q = to - me; val l = hypot(q.x, q.z); if (l < .3f) return Pilot(0f, 0f, d < 3f); q = q * (1 / l); if (props.any { !it.off && it.type in listOf(0, 1, 2, 6, 9) && (it.p - me - q * 1.2f).length() < 1.5f }) q = axisY(if ((time / 2).toInt() % 2 == 0) .9f else -.9f).rotate(q); return Pilot(q.x * .8f, -q.z * .8f, d < 3.4f && mana >= .5f) }
    private fun wound(d: Float) { hp -= d; calm = 0f; hit = 1f; shake = .5f; play(Sound.WOOD); if (hp <= 0) lose() }
    private fun think(m: M, dt: Float) {
        if (m.dead > 0) { m.dead += dt; return }; m.hit = max(0f, m.hit - dt * 5); m.t += dt; val d = me - m.p; val l = hypot(d.x, d.z); if (l > 13 && m.kind != 9 && !r.survive) { m.yaw += dt * .5f; return }; m.yaw = atan2(d.x, -d.z)
        val near = .75f + m.look.size * .55f; m.fire -= dt; val far = m.kind == 3 || m.kind == 2 && stage > 2
        if (m.wind > 0) { m.wind -= dt; if (m.wind <= 0) { if (far) { shots += Sh(m.p + Vec3(0f, 1.1f, 0f), Vec3(d.x / l, 0f, d.z / l) * 7.5f, false, 2f, 6f + stage * 1.5f); play(Sound.TURN) } else if (m.kind == 9 && l > near + .6f) { for (k in 0..9) { val a = k * .628f; shots += Sh(m.p + Vec3(0f, 1f, 0f), Vec3(cos(a), 0f, sin(a)) * 6.5f, false, 2.2f, 8f) }; play(Sound.CRASH) } else if (l < near + .7f) wound((if (m.kind == 9) 13f else 5f) + stage * 1.5f) }; return }
        if (m.fire < 0 && (l < near + .25f || far && l < 8f || m.kind == 9 && l < 9f)) { m.wind = if (m.kind == 9) .80f else .48f; m.fire = (if (m.kind == 9) 2.0f else 1.5f) - heat * .5f; return }
        val stop = if (far) 5.5f else near; if (l > stop && m.hit < .4f) { val v = (if (m.kind == 9) 2.3f else 2.1f + m.kind * .25f) + heat; m.p = solid(m.p + Vec3(d.x / l, 0f, d.z / l) * (v * dt), .35f * m.look.size) }
    }
    override fun timeUp() { if (r.survive && hp > 0) win(250 + hp.toInt()) else lose() }

    override fun paint(i: GameInput) {
        val g = listOf(rgb(.15f, .27f, .07f), rgb(.28f, .16f, .08f), rgb(.60f, .46f, .28f), rgb(.10f, .14f, .13f), rgb(.16f, .14f, .12f))[theme]
        box(Vec3(0f, -.1f, 0f), Vec3(size * 2 + 2, .2f, size * 2 + 2), g, rough = 1f); box(Vec3(0f, -.6f, 0f), Vec3(240f, .2f, 240f), if (r.biome == 2) rgb(.03f, .22f, .32f) else floatArrayOf(g[0] * .6f, g[1] * .6f, g[2] * .6f, 1f), rough = if (r.biome == 2) .1f else 1f)
        for (k in 0..70) { val x = ((k * 7919 % 199) / 99.5f - 1) * size; val z = ((k * 104729 % 211) / 105.5f - 1) * size; if (abs(x - me.x) < 11 && abs(z - me.z) < 14) if (theme == 4) box(Vec3(x, .005f, z), Vec3(1.4f, .02f, 1.4f), floatArrayOf(g[0] * 1.25f, g[1] * 1.25f, g[2] * 1.25f, 1f)) else if (k % 3 == 0) ball(Vec3(x, .05f, z), .16f, PAINT[k % 8], .8f) else put(Kit.CONE, Vec3(x, .12f, z), floatArrayOf(g[0] * .8f, g[1] * 1.3f, g[2] * .8f, 1f), Vec3(.16f, .3f, .16f)) }
        for (k in -8..8) for (e in intArrayOf(-1, 1)) { val u = k / 8f * size; put(Kit.ROCK, Vec3(u, .4f, e * (size + 1)), STONE, Vec3(3f, 2.2f, 1.6f), axisY(k * 1.7f)); put(Kit.ROCK, Vec3(e * (size + 1), .4f, u), STONE, Vec3(1.6f, 2.2f, 3f), axisY(k * 2.3f)) }
        for (o in props) { if (o.off || abs(o.p.x - me.x) > 14 || o.p.z - me.z > 6 || o.p.z - me.z < -24) continue; val s = o.size; when (o.type) {
            0 -> put(if ((o.turn * 10).toInt() % 2 == 0) Kit.ROUND else Kit.TREE, o.p, if (theme == 3) rgb(.05f, .13f, .12f) else if (theme == 2) rgb(.20f, .34f, .08f) else rgb(.07f, .24f, .05f), Vec3(s, s, s), axisY(o.turn)); 1 -> put(Kit.ROCK, o.p + Vec3(0f, .4f * s, 0f), STONE, Vec3(1.6f * s, 1.4f * s, 1.5f * s), axisY(o.turn)); 2 -> draw(Kit.CHEST, Pose(o.p, axisY(o.turn)), rgb(.46f, .24f, .07f), .2f, .5f, .15f); 3 -> { text("🔑", o.p + Vec3(0f, 1f + .12f * sin(time * 3), 0f), .9f, WHITE, camera.rot); put(Kit.RING, o.p + Vec3(0f, .05f, 0f), GOLD, Vec3(1.4f, 1.4f, 1.4f), FLAT, glow = 1.5f) }
            4 -> { person(o.p, time * .3f, Look(Look.SKINS[(o.turn * 7).toInt() % 4], rgb(.75f, .72f, .66f), DARK, DARK), Act.WIN, (time + o.turn) % 1f); put(Kit.RING, o.p + Vec3(0f, .05f, 0f), GREEN, Vec3(1.6f, 1.6f, 1.6f), FLAT, glow = 1.5f) }; 6 -> { put(Kit.CYL, o.p + Vec3(0f, 1.2f * s, 0f), rgb(.42f, .38f, .32f), Vec3(.7f, 2.4f * s, .7f)); if (theme == 4) ball(o.p + Vec3(0f, 2.5f * s, 0f), .26f, ORANGE, glow = 3f + sin(time * 8 + o.turn)) }; 7 -> text("❤️", o.p + Vec3(0f, .7f + .1f * sin(time * 4), 0f), .7f, WHITE, camera.rot); 8 -> text(listOf("🪵", "🪨", "🌾", "💎")[(o.turn * 3).toInt() % 4], o.p + Vec3(0f, .5f, 0f), .85f, WHITE, camera.rot); 9 -> { put(Kit.BOX, o.p + Vec3(0f, 1f, 0f), rgb(.60f, .48f, .33f), Vec3(2.7f, 2f, 2.5f), axisY(o.turn)); put(Kit.ROOF, o.p + Vec3(0f, 2f, 0f), rgb(.42f, .12f, .06f), Vec3(3.2f, 2.6f, 3f), axisY(o.turn)); box(o.p + axisY(o.turn).rotate(Vec3(0f, .65f, 1.27f)), Vec3(.7f, 1.3f, .06f), WOOD, axisY(o.turn)) } } }
        for (m in foes) { if (abs(m.p.x - me.x) > 14) continue; val act = if (m.dead > 0) Act.FALL else if (m.wind > 0) Act.SWING else if (m.hit > .5f) Act.HIT else Act.RUN; person(m.p, m.yaw, m.look, act, if (m.dead > 0) min(1f, m.dead * 1.5f) else if (m.wind > 0) 1 - m.wind / .80f else if (m.hit > .5f) .5f else m.t * .9f, if (m.kind == 1 || m.kind == 2 || m.kind == 9) Kit.SWORD else 0, tint = m.hit + if (m.wind > 0) .6f else 0f); if (m.dead == 0f && m.hp < m.hp0) bar(m.p + Vec3(0f, 2.05f * m.look.size, 0f), if (m.kind == 9) 2.6f else 1f, .11f, m.hp / m.hp0, RED, camera.rot); if (m.wind > 0) put(Kit.RING, m.p + Vec3(0f, .06f, 0f), RED, Vec3(2.4f, 2.4f, 2.4f) * m.look.size, FLAT, glow = 2f) }
        for (s in shots) { ball(s.p, if (s.mine) .28f else .24f, if (s.mine) CYAN else ORANGE, glow = 4f); ball(s.p - s.v.normalized() * .3f, .16f, if (s.mine) BLUE else RED, glow = 3f) }
        person(me, yaw, HEROES[r.hero], if (state == State.LOST) Act.FALL else if (state == State.WON) Act.WIN else if (swing < 1f) Act.SWING else if (moving) Act.RUN else Act.IDLE, if (state == State.LOST) 1f else if (state == State.WON) time % 1f else if (swing < 1f) swing else run, if (r.magic) 0 else Kit.SWORD, tint = hit); if (r.magic) ball(me + axisY(-yaw).rotate(Vec3(.3f, 1.2f, -.4f)), .16f + .04f * sin(time * 9), CYAN, glow = 4f)
        put(Kit.RING, me + Vec3(0f, .04f, 0f), BLUE, Vec3(1.3f, 1.3f, 1.3f), FLAT, glow = 1.2f)
        for (p in pops) if (p.s == "o") { val u = 1 - p.t / .5f; put(Kit.RING, p.p - Vec3(0f, 1.6f, 0f), p.c, Vec3(9.2f * u, 9.2f * u, 5f), FLAT, glow = 4f * p.t * 2) } else text(p.s, p.p + Vec3(0f, (1 - p.t) * 1.1f, 0f), .42f + (if (p.s.length > 4) .15f else 0f), p.c, camera.rot, 1.2f)
        // Yo'l ko'rsatkichi: eng yaqin maqsad tomonga o'q.
        val aim = props.filter { !it.off && it.type in listOf(3, 4, 8) }.minByOrNull { (it.p - me).length() }?.p ?: foes.firstOrNull { it.kind == 9 }?.p; if (aim != null && (aim - me).length() > 5) { val d = (aim - me).normalized(); put(Kit.PRISM, me + d * 1.9f + Vec3(0f, .08f, 0f), GOLD, Vec3(.5f, .6f, .06f), axisY(-atan2(d.x, -d.z)) * FLAT, glow = 2f) }
        bar(me + Vec3(0f, 2.2f, 0f), 1.2f, .12f, hp / top, GREEN, camera.rot)
    }
    private companion object { val HEROES = listOf(Look(Look.SKINS[0], rgb(.10f, .22f, .55f), rgb(.10f, .08f, .07f), rgb(.10f, .05f, .02f)), Look(Look.SKINS[0], STEEL, rgb(.35f, .06f, .05f), STEEL, 1, 1f, .5f), Look(Look.SKINS[2], rgb(.30f, .10f, .48f), rgb(.12f, .05f, .20f), rgb(.30f, .10f, .48f), 5), Look(Look.SKINS[1], rgb(.20f, .30f, .10f), rgb(.25f, .16f, .08f), rgb(.24f, .15f, .07f), 5), Look(Look.SKINS[0], rgb(.55f, .40f, .10f), DARK, DARK, 6)) }
}

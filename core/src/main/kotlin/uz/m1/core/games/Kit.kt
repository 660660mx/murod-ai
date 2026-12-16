package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** O'yinlarda ishlatiladigan belgilar: 16x16 katakli bitta rasm. Rangli belgilar telefonning o'z shriftidan olinadi. */
object Glyphs {
    private val text = ("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz" + "ʻ’.,:;!?+-−×÷=/%()<>#*&@_|°•♠♥♦♣★☆✓✕→←↑↓▲▼●○■□◆∞ЁЎҚҒҲШЧЯЮЖЭБГДИЛПФЦЪЬЫЗУ").map { it.toString() }
    private val pictures = "🍎 🍊 🍋 🍇 🍓 🍉 🍌 🍒 🥝 🍍 🥥 🍑 🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐯 🦁 🐸 🐵 🐔 🦄 🐝 🦋 🐢 🐙 🐬 🦖 🚗 🚀 ✈️ 🚁 ⛵ 🚂 ⚽ 🏀 🎾 🏐 🏆 🎯 🎁 💎 🔥 ❄️ ⚡ 💣 🔑 ❤️ 🛡️ ⚔️ 🏠 🏰 🌲 🌵 🌙 ☀️ 🌈 🍄 🌸 🍀 🎈 👾 👻 🤖 🐉 🪙 🌾 🪵 🪨 ⚙️ 🧪 📦 🎲 🃏 👑 😀 😎 😱 👍 👏 🎵 🕌 ⭐ 🥇 🥈 🥉 🍞 🧀 🍖 🐟 🥕 🌽 🧩 🔔 🗝️ 🧱 🛠️ 🚜 🏭 🏪 🏥 🏫 🌉 ⛰️ 🌊".split(" ")
    val all: List<String> = (text + pictures).take(256)
    private val index = HashMap<String, Int>().apply { all.forEachIndexed { i, s -> putIfAbsent(s, i) } }
    val firstColored = text.size
    fun colored(i: Int) = i >= firstColored
    fun of(s: String): Int = index[if (s == "‘" || s == "`") "ʻ" else if (s == "'") "’" else if (s == "—" || s == "–") "-" else if (s == "·") "•" else s] ?: -1
    /** Belgi kengligi, balandligiga nisbatan. */
    fun width(c: String): Float { if (c.length > 1 || of(c) >= firstColored) return 1f; val k = c[0]; return when (k) { ' ' -> .28f; in "il.,:;!|ʻ’‘·" -> .26f; in "fjtrI()-" -> .36f; in "mwMWЖШЫЮФ" -> .86f; in 'A'..'Z', in 'А'..'Я', 'Ў', 'Қ', 'Ғ', 'Ҳ' -> .66f; in "♠♥♦♣★☆✓✕→←↑↓▲▼●○■□◆" -> .8f; else -> .55f } }
    /** Satrni kataklarga ajratadi; juft belgili rasmlar bitta hisoblanadi. */
    fun split(s: String): List<String> { val out = ArrayList<String>(); var i = 0; while (i < s.length) { var hit: String? = null; for (n in min(4, s.length - i) downTo 2) { val q = s.substring(i, i + n); if (q in index) { hit = q; break } }; val q = hit ?: s[i].toString(); out += q; i += q.length }; return out }
}

/** Hamma o'yin uchun umumiy shakllar to'plami. */
object Kit {
    const val BOX = 1; const val SOFT = 2; const val BALL = 3; const val CYL = 4; const val CONE = 5; const val GLYPH = 6; const val LIMB = 7; const val ROCK = 8
    const val CAR = 9; const val GLASS = 10; const val WHEELS = 11; const val TREE = 12; const val ROUND = 13; const val CARD = 14; const val GEM = 15; const val COIN = 16; const val RING = 17
    const val ROOF = 18; const val TOWER = 19; const val SWORD = 20; const val GUN = 21; const val SHIP = 22; const val MOTO = 23; const val FORMULA = 24; const val TRUCK = 25; const val BIGWHEELS = 26; const val CHEST = 27; const val TORSO = 28; const val HEAD = 29; const val WING = 30; const val PRISM = 31; const val SMOOTH = 32; const val FWHEELS = 33; const val MWHEELS = 34
    private fun at(x: Float, y: Float, z: Float, q: Quat = Quat.IDENTITY) = Solids.at(x, y, z, q)
    private val side = Game.axisY(Game.rad(90f))
    private fun profile(w: Float, vararg p: Pair<Float, Float>) = Solids.extrude(p.toList(), w, .06f) to at(0f, 0f, 0f, side)
    private fun wheels(r: Float, t: Float, x: Float, vararg z: Float): Shape = Solids.join(*z.flatMap { q -> listOf(-x, x).map { s -> Solids.lathe(listOf(0f to -t / 2, r * .55f to -t / 2, r * .62f to -t * .42f, r * .9f to -t / 2, r to -t * .3f, r to t * .3f, r * .9f to t / 2, r * .62f to t * .42f, r * .55f to t / 2, 0f to t / 2), 18) to at(s, r, q, Game.axisZ(Game.rad(90f))) } }.toTypedArray())
    private fun rock(): Shape { val s = Shape.sphere(.5f, 9); val v = s.vertices.copyOf(); for (i in 0 until v.size / 8) { val o = i * 8; val k = 1 + .16f * sin(v[o] * 17 + v[o + 1] * 9) * cos(v[o + 2] * 13 + v[o + 1] * 5); for (a in 0..2) v[o + a] *= k }; return Shape(v, s.indices, s.particles, s.particleRadius) }
    private val capsule = listOf(0f to -.5f) + List(6) { val a = (it + 1) / 6f * PI.toFloat() / 2; .5f * sin(a) to -.5f + .12f * (1 - cos(a)) } + List(6) { val a = it / 6f * PI.toFloat() / 2; .5f * cos(a) to .38f + .12f * sin(a) } + listOf(0f to .5f)

    val meshes: Map<Int, Shape> by lazy { mapOf(
        BOX to Shape.box(1f, 1f, 1f, .012f), SOFT to Shape.box(1f, 1f, 1f, .15f), BALL to Shape.sphere(.5f, 22), CYL to Shape.cylinder(.5f, 1f, 26), CONE to Solids.lathe(listOf(0f to -.5f, .5f to -.5f, 0f to .5f), 20),
        GLYPH to Shape(floatArrayOf(-.5f, -.5f, 0f, 0f, 0f, 1f, 0f, 1f, .5f, -.5f, 0f, 0f, 0f, 1f, 1f, 1f, .5f, .5f, 0f, 0f, 0f, 1f, 1f, 0f, -.5f, .5f, 0f, 0f, 0f, 1f, 0f, 0f), intArrayOf(0, 1, 2, 0, 2, 3), listOf(ZERO), .01f),
        LIMB to Solids.lathe(capsule, 14), ROCK to rock(),
        CAR to Solids.join(profile(1.80f, -2.12f to .36f, -1.75f to .34f, 1.75f to .34f, 2.12f to .38f, 2.20f to .62f, 2.12f to .88f, 1.35f to .95f, .62f to 1.02f, -.72f to 1.02f, -1.55f to .98f, -2.12f to .84f, -2.20f to .60f), profile(1.40f, 1.42f to .94f, .62f to 1.40f, -.45f to 1.42f, -1.25f to .98f), Shape.box(1.56f, .05f, .30f, .02f) to at(0f, 1.12f, 2.02f), *floatArrayOf(-.6f, .6f).map { Shape.box(.06f, .16f, .12f, .01f) to at(it, 1.03f, 2.02f) }.toTypedArray(), *floatArrayOf(-.98f, .98f).map { Shape.box(.20f, .12f, .14f, .03f) to at(it, 1.06f, -.62f) }.toTypedArray()),
        GLASS to Solids.join(profile(1.43f, .56f to 1.03f, .56f to 1.35f, -.40f to 1.37f, -.40f to 1.03f), profile(1.22f, 1.40f to 1.00f, .66f to 1.42f, .56f to 1.40f, 1.26f to .98f), profile(1.22f, -1.22f to 1.02f, -.46f to 1.44f, -.40f to 1.40f, -1.12f to 1.00f), Shape.box(1.50f, .16f, .10f, .02f) to at(0f, .46f, 2.17f), Shape.box(1.30f, .14f, .10f, .02f) to at(0f, .46f, -2.17f), Shape.box(1.74f, .10f, 3.6f, .02f) to at(0f, .32f, 0f)),
        WHEELS to wheels(.36f, .26f, .84f, -1.32f, 1.32f),
        TREE to Solids.join(Solids.lathe(listOf(.16f to 0f, .10f to .9f, 0f to .9f), 8) to Mat4.identity(), Solids.lathe(listOf(0f to .7f, 1.15f to .75f, .62f to 1.75f, .86f to 1.75f, .40f to 2.7f, .56f to 2.7f, 0f to 3.9f), 10) to Mat4.identity()),
        ROUND to Solids.join(Solids.lathe(listOf(.15f to 0f, .11f to 1.5f, 0f to 1.5f), 8) to Mat4.identity(), Shape.sphere(1.05f, 12) to at(0f, 2.2f, 0f), Shape.sphere(.75f, 10) to at(.6f, 1.8f, .2f), Shape.sphere(.7f, 10) to at(-.55f, 1.9f, -.2f)),
        CARD to Shape.box(.063f, .0007f, .089f, .0003f), GEM to Solids.lathe(listOf(0f to -.5f, .42f to .12f, .28f to .34f, 0f to .34f), 8), COIN to Solids.join(Shape.cylinder(.5f, .12f, 24) to at(0f, 0f, 0f, Game.axisX(Game.rad(90f)))), RING to Solids.torus(.5f, .05f, 40, 10),
        ROOF to Solids.lathe(listOf(0f to 0f, .72f to 0f, 0f to .5f), 4).let { Solids.join(it to at(0f, 0f, 0f, Game.axisY(Game.rad(45f)))) },
        TOWER to Solids.join(Solids.lathe(listOf(0f to 0f, .46f to 0f, .38f to .8f, .48f to .86f, .48f to 1f, .36f to 1f, .36f to .92f, 0f to .92f), 14) to Mat4.identity(), *Array(6) { k -> val a = k * PI.toFloat() / 3; Shape.box(.16f, .14f, .12f, .02f) to at(cos(a) * .41f, 1.05f, sin(a) * .41f, Game.axisY(-a + PI.toFloat() / 2)) }),
        SWORD to Solids.join(Solids.extrude(listOf(-.028f to .14f, .028f to .14f, .022f to .92f, 0f to 1.02f, -.022f to .92f), .014f, .3f) to Mat4.identity(), Shape.box(.20f, .032f, .04f, .01f) to at(0f, .13f, 0f), Shape.cylinder(.016f, .15f, 10) to at(0f, .05f, 0f), Shape.sphere(.024f, 10) to at(0f, -.03f, 0f)),
        GUN to Solids.join(Shape.box(.05f, .075f, .34f, .012f) to at(0f, 0f, 0f), Shape.cylinder(.013f, .26f, 12) to at(0f, .012f, -.29f, Game.axisX(Game.rad(90f))), Shape.box(.04f, .13f, .055f, .01f) to at(0f, -.09f, .03f, Game.axisX(.25f)), Shape.box(.038f, .07f, .16f, .012f) to at(0f, -.02f, .24f), Shape.box(.03f, .04f, .15f, .008f) to at(0f, .06f, .0f), Shape.box(.034f, .10f, .05f, .008f) to at(0f, -.075f, -.09f)),
        SHIP to Solids.join(Solids.lathe(listOf(0f to -1.1f, .10f to -.7f, .24f to -.1f, .26f to .5f, .16f to .8f, 0f to .8f), 16) to at(0f, 0f, 0f, Game.axisX(Game.rad(90f))), Solids.extrude(listOf(-1.15f to -.55f, -1.1f to -.75f, 0f to -.62f, 1.1f to -.75f, 1.15f to -.55f, .22f to .35f, -.22f to .35f), .06f, .1f) to at(0f, 0f, 0f, Game.axisX(Game.rad(-90f))), Shape.box(.05f, .42f, .34f, .02f) to at(0f, .24f, .56f, Game.axisX(-.35f)), Shape.cylinder(.09f, .5f, 14) to at(.34f, -.02f, .55f, Game.axisX(Game.rad(90f))), Shape.cylinder(.09f, .5f, 14) to at(-.34f, -.02f, .55f, Game.axisX(Game.rad(90f)))),
        MOTO to Solids.join(profile(.30f, -.75f to .42f, .30f to .36f, .72f to .70f, .55f to .98f, .10f to .86f, -.30f to .80f, -.95f to .96f, -.98f to .84f), Shape.box(.62f, .04f, .05f, .015f) to at(0f, 1.03f, -.52f)),
        MWHEELS to Solids.join(*listOf(-.78f, .74f).map { z -> Solids.torus(.27f, .075f, 26, 10) to at(0f, .34f, z, side) }.toTypedArray(), *listOf(-.78f, .74f).map { z -> Shape.cylinder(.16f, .05f, 16) to at(0f, .34f, z, Game.axisZ(Game.rad(90f))) }.toTypedArray()),
        FORMULA to Solids.join(profile(.62f, -2.2f to .14f, 2.5f to .14f, 2.6f to .26f, 1.1f to .46f, .55f to .62f, -.2f to .60f, -.45f to .95f, -.75f to .95f, -2.1f to .52f), Shape.box(1.5f, .28f, 1.7f, .10f) to at(0f, .30f, .45f), Shape.box(1.85f, .05f, .42f, .015f) to at(0f, .14f, -2.5f), Shape.box(1.4f, .05f, .40f, .015f) to at(0f, .88f, 2.15f), Shape.box(.05f, .5f, .5f, .015f) to at(.70f, .66f, 2.15f), Shape.box(.05f, .5f, .5f, .015f) to at(-.70f, .66f, 2.15f)),
        FWHEELS to wheels(.36f, .36f, .84f, -1.6f, 1.55f),
        TRUCK to Solids.join(profile(1.75f, -2.0f to 1.0f, 2.0f to 1.0f, 2.1f to 1.42f, 1.1f to 1.55f, .55f to 2.10f, -.55f to 2.12f, -.75f to 1.55f, -2.0f to 1.55f), Shape.box(1.1f, .2f, 3.4f, .05f) to at(0f, .86f, 0f)),
        BIGWHEELS to wheels(.78f, .62f, 1.12f, -1.45f, 1.45f),
        CHEST to Solids.join(Shape.box(.9f, .42f, .56f, .04f) to at(0f, .21f, 0f), Solids.extrude(List(10) { k -> val a = k / 9f * PI.toFloat(); .28f * cos(a) to .42f + .22f * sin(a) }, .9f, .04f) to at(0f, 0f, 0f, side), Shape.box(.16f, .18f, .05f, .02f) to at(0f, .42f, .29f)),
        TORSO to Solids.lathe(listOf(0f to -.5f, .34f to -.5f, .36f to -.40f, .33f to -.15f, .40f to .10f, .47f to .30f, .42f to .42f, .20f to .5f, 0f to .5f), 18), HEAD to Solids.lathe(listOf(0f to -.5f, .16f to -.49f, .28f to -.40f, .37f to -.20f, .41f to .05f, .40f to .22f, .32f to .40f, .18f to .48f, 0f to .5f), 18),
        WING to Solids.extrude(listOf(0f to 0f, .5f to .05f, 1f to .45f, .8f to .12f, .86f to -.12f, .6f to -.05f, .55f to -.3f, .3f to -.1f, 0f to -.2f), .02f), PRISM to Solids.extrude(listOf(-.5f to -.5f, .5f to -.5f, 0f to .5f), 1f, .02f), SMOOTH to Shape.sphere(.5f, 40),
    ) }
}

/** O'yinchi boshqaruvi: qo'l, barmoq yoki geympad bir xil ko'rinishga keltiriladi. */
class Control {
    /** -1..1: ekran markazidan. Qo'lni biroz siljitish butun ekranga yetadi. */
    var x = 0f; private set
    var y = 0f; private set
    var on = false; private set
    var act = false; private set
    var press = false; private set
    var release = false; private set
    var ray: Ray? = null; private set
    var x2 = 0f; private set
    var y2 = 0f; private set
    var on2 = false; private set
    var act2 = false; private set
    var press2 = false; private set
    /** Rul: ikki qo'lda — og'ish, bitta qo'lda — chap-o'ng, geympadda — o'q. */
    var steer = 0f; private set
    var brake = false; private set
    /** Bitta qo'l yoki barmoq: mashina qo'l turgan joyga o'zi boradi. */
    var direct = false; private set
    class Strike(val left: Boolean, val up: Float, val side: Float, val power: Float)
    /** Shu kadrdagi zarbalar. */
    val strikes = ArrayList<Strike>()
    /** Ikkala qo'l yuz oldida. */
    var guard = false; private set
    private var id = 0; private val fast = HashMap<Int, Long>(); private val start = HashMap<Int, Pair<Float, Float>>(); private var padA = false; private var guardFor = 0f
    private val fx = OneEuro(2.2f, .9f); private val fy = OneEuro(2.2f, .9f)

    fun read(i: GameInput) {
        val w = i.view.width; val h = i.view.height; strikes.clear(); press = false; release = false; press2 = false
        fun at(p: Pointer): Pair<Float, Float> { val q = i.view.project((p.clickRay ?: p.ray).at(.4f)); val gain = if (p.hand != null) 1.35f else 1f; return if (q == null) 0f to 0f else ((q.x / w - .5f) * 2 * gain).coerceIn(-1f, 1f) to ((.5f - q.y / h) * 2 * gain).coerceIn(-1f, 1f) }
        val list = i.pointers
        val main = list.firstOrNull { it.pressed || it.clickRay != null } ?: list.firstOrNull { it.id == id && (it.down || it.released || list.none { q -> q.down }) } ?: list.firstOrNull { it.down } ?: list.firstOrNull()
        on = main != null; val was = act
        if (main != null) {
            val (a, b) = at(main); if (main.id != id) { fx.reset(); fy.reset(); id = main.id }
            x = if (main.hand != null) fx.filter(a, i.dt) else a; y = if (main.hand != null) fy.filter(b, i.dt) else b
            press = main.pressed || main.clickRay != null; act = main.down || press; release = was && !main.down; ray = main.clickRay ?: main.ray
        } else { act = false; release = was }
        val other = list.firstOrNull { it !== main }; on2 = other != null
        if (other != null) { val (a, b) = at(other); x2 = a; y2 = b; act2 = other.down; press2 = other.pressed || other.clickRay != null } else act2 = false
        // Rul.
        val hands = i.hands; var want = 0f; brake = false; direct = on && hands.size < 2
        if (hands.size >= 2) {
            val (l, r) = hands.take(2).sortedBy { at(it).first }; val (ax, ay) = at(l); val (bx, by) = at(r)
            want = -atan2((by - ay) * h, max(.15f, bx - ax) * w) * 1.5f; brake = hands.take(2).all { it.state?.openPalm == true } && hands.take(2).all { (it.hand?.curls?.drop(1)?.average() ?: 1.0) < .13 }
        } else if (on) want = x * 1.25f
        want = if (abs(want) < .07f) 0f else want - .07f * Math.signum(want)
        steer += ((want.coerceIn(-1f, 1f)) - steer) * min(1f, i.dt * 13)
        i.pad?.let { p -> if (abs(p.x) > .08f || abs(p.y) > .08f || p.a || p.b) { direct = false; steer = p.x; x = p.x; y = p.y; on = true; brake = p.b; if (p.a && !padA) press = true; act = act || p.a }; padA = p.a }
        // Zarbalar: qo'lning keskin harakati yoki ekranga bosish.
        for (p in list) {
            val (a, b) = at(p)
            if (p.hand != null) {
                val v = p.velocity; val sp = v.length(); val last = fast[p.id] ?: 0L
                if (sp > .62f && i.nowMs - last > 330) { fast[p.id] = i.nowMs; strikes += Strike(if (hands.size > 1) p === hands.minByOrNull { at(it).first } else a < 0, v.y / sp, v.x / sp, min(1.6f, sp / .9f)) }
            } else { if (p.pressed) start[p.id] = a to b; if (p.released) start.remove(p.id)?.let { (u, t) -> val dx = a - u; val dy = b - t; val l = sqrt(dx * dx + dy * dy); strikes += if (l < .12f) Strike(u < 0, 0f, 0f, .8f) else Strike(u < 0, dy / l, dx / l, 1.1f) } }
        }
        if (i.pad?.a == true && press) strikes += Strike(false, 0f, 0f, 1f)
        val up = hands.size >= 2 && hands.take(2).all { at(it).second > .05f } && abs(at(hands[0]).first - at(hands[1]).first) < .75f && hands.take(2).all { it.velocity.length() < .4f }
        guardFor = if (up) guardFor + i.dt else 0f; guard = guardFor > .10f || i.pad?.b == true || list.count { it.hand == null && it.down } >= 2
        fast.keys.retainAll(list.map { it.id }.toSet())
    }
}

/** Odam ko'rinishi: kiyim ranglari va jihozi. */
class Look(val skin: FloatArray, val shirt: FloatArray, val pants: FloatArray, val hair: FloatArray, val kind: Int = 0, val size: Float = 1f, val metal: Float = 0f) {
    companion object {
        /** [kind]: 0 oddiy, 1 dubulg'a, 2 shoxli maxluq, 3 robot, 4 ninja niqobi, 5 salla/shlyapa, 6 toj. */
        val SKINS = listOf(Game.rgb(.58f, .34f, .22f), Game.rgb(.42f, .22f, .13f), Game.rgb(.68f, .44f, .31f), Game.rgb(.24f, .12f, .07f))
        fun random(r: kotlin.random.Random, kind: Int = 0) = Look(SKINS[r.nextInt(4)], hue(r.nextFloat(), .75f, .45f), hue(r.nextFloat(), .35f, .18f), Game.rgb(.04f, .025f, .015f), kind)
        fun hue(h: Float, s: Float, v: Float): FloatArray { fun f(n: Float): Float { val k = (n + h * 6) % 6; return v - v * s * max(0f, min(min(k, 4 - k), 1f)) }; return Game.rgb(f(5f), f(3f), f(1f)) }
    }
}
enum class Act { IDLE, RUN, PUNCH, KICK, BLOCK, HIT, FALL, JUMP, SWING, SHOOT, WIN, RIDE, THROW, CROUCH }

/**
 * Bosqichli o'yin asosi: besh bosqich, vaqt, ochko, g'alaba va mag'lubiyat, hamma uchun bir xil urug'
 * (tarmoqda hamma aynan bir xil bosqichni o'ynaydi).
 */
abstract class StageGame(val def: GameDef, var stage: Int = 0, var seed: Long = System.nanoTime()) : Game(def.name, def.control) {
    enum class State { PLAY, WON, LOST }
    var state = State.PLAY; private set
    var points = 0; protected set
    /** Qolgan vaqt, soniya; manfiy — cheklanmagan. */
    var left = -1f; protected set
    var time = 0f; private set
    /** 0 oson, 1 o'rta, 2 qiyin; tarmoqda hammada o'rta. */
    var hard = 1
    protected var rnd = kotlin.random.Random(1); protected val c = Control()
    /** Bosqich va daraja birga: 0..1 atrofida. */
    protected val heat get() = (stage * .2f + (hard - 1) * .15f).coerceIn(0f, 1f)
    var goal = ""; protected set
    override val meshes get() = Kit.meshes
    override val needWide = .5f; override val needTall = .42f
    override val showHands = false
    override val showRing = false
    /** Tarmoq: o'z holati matni va boshqalarniki. */
    open val live: String? get() = null
    class Rival(val id: Int, var name: String) { var data = ""; var seen = 0f; var points = 0 }
    val rivals = LinkedHashMap<Int, Rival>()
    var netSeats: List<Int> = emptyList(); var mySeat = 0; var send: ((String) -> Unit)? = null
    open fun receive(from: Int, data: String) {}
    /** Yaxshi o'yinchi hozir nima qilgan bo'lardi: -1..1 ekran nuqtasi. Sinov va yordamchi uchun. */
    class Pilot(val x: Float, val y: Float, val act: Boolean = false, val strike: Boolean = false, val guard: Boolean = false)
    open fun pilot(v: View3): Pilot? = null
    protected fun spot(v: View3, p: Vec3): Pair<Float, Float>? = v.project(p)?.let { (it.x / v.width - .5f) * 2 to (.5f - it.y / v.height) * 2 }
    val stars get() = if (state != State.WON) 0 else if (points >= def.cap * .7f) 3 else if (points >= def.cap * .4f) 2 else 1

    protected abstract fun build()
    protected abstract fun play(i: GameInput)
    protected abstract fun paint(i: GameInput)
    protected open fun timeUp() { lose() }

    /** Tarmoqda hamma birga boshlashi uchun sanoq, soniya. */
    var countdown = 0f
    private var ready = false
    override fun reset() { rnd = kotlin.random.Random(seed * 31 + stage); state = State.PLAY; points = 0; left = -1f; time = 0f; goal = ""; build(); ready = true }
    fun next(): Boolean { if (stage >= 4) return false; stage++; seed = System.nanoTime(); reset(); return true }
    protected fun win(bonus: Int = 0) { if (state != State.PLAY) return; points = (points + bonus).coerceIn(1, def.cap); state = State.WON; play(Sound.WIN) }
    protected fun lose() { if (state != State.PLAY) return; state = State.LOST; play(Sound.LOSE) }
    protected fun add(n: Int) { points = (points + n).coerceIn(0, def.cap) }

    override fun step(i: GameInput) {
        if (!ready) reset()
        c.read(i)
        if (countdown > 0) { countdown -= i.dt; paint(i); status = if (countdown > .6f) "Tayyorlaning: ${kotlin.math.ceil(countdown).toInt()}" else "Boshladik!"; return }
        if (state == State.PLAY) { time += i.dt; play(i); if (left >= 0 && state == State.PLAY) { left -= i.dt; if (left <= 0) { left = 0f; timeUp() } } }
        paint(i)
        status = when (state) { State.PLAY -> goal; State.WON -> "G‘alaba! ${"★".repeat(stars)}"; State.LOST -> "Yutqazdingiz. Qayta urinib ko‘ring" }
        score = "$points ochko" + if (left >= 0) "  ·  ${kotlin.math.ceil(left).toInt()} s" else ""
    }

    // ---------- Chizish yordamchilari ----------

    protected fun put(m: Int, p: Vec3, color: FloatArray, size: Vec3, rot: Quat = Quat.IDENTITY, metal: Float = 0f, rough: Float = .55f, glow: Float = 0f) = draw(m, Pose(p, rot), color, metal, rough, glow, size)
    protected fun box(p: Vec3, size: Vec3, color: FloatArray, rot: Quat = Quat.IDENTITY, rough: Float = .6f, glow: Float = 0f, metal: Float = 0f) = put(Kit.BOX, p, color, size, rot, metal, rough, glow)
    protected fun ball(p: Vec3, d: Float, color: FloatArray, rough: Float = .4f, glow: Float = 0f, metal: Float = 0f) = put(Kit.BALL, p, color, Vec3(d, d, d), Quat.IDENTITY, metal, rough, glow)
    protected fun limb(a: Vec3, b: Vec3, r: Float, color: FloatArray, metal: Float = 0f, rough: Float = .6f, glow: Float = 0f) { val d = b - a; val l = d.length(); if (l < 1e-4f) return; put(Kit.LIMB, (a + b) * .5f, color, Vec3(r * 2, l + r, r * 2), Quat.between(UP, d * (1 / l)), metal, rough, glow) }
    /** Yozuv: [p] — markazi, [size] — harf balandligi. */
    protected fun text(s: String, p: Vec3, size: Float, color: FloatArray = INKW, rot: Quat = Quat.IDENTITY, glow: Float = .5f, fit: Float = 0f) {
        val l = Glyphs.split(s); var w = l.sumOf { Glyphs.width(it).toDouble() }.toFloat() * size; var z = size; if (fit > 0 && w > fit) { z *= fit / w; w = fit }
        var x = -w / 2
        for (g in l) { val a = Glyphs.width(g) * z; val k = Glyphs.of(g); if (k >= 0) items += Item(Kit.GLYPH, Mat4.trs(p + rot.rotate(Vec3(x + a / 2, 0f, 0f)), rot, Vec3(z * 1.25f, z * 1.25f, 1f)), color, 0f, .5f, glow, glyph = k); x += a }
    }
    /** Yerga parallel, tepadan o'qiladigan yozuv. */
    protected fun flat(s: String, p: Vec3, size: Float, color: FloatArray = INKW, fit: Float = 0f) = text(s, p, size, color, FLAT, .3f, fit)
    protected fun facing(p: Vec3): Quat { val d = camera.pos - p; return axisY(atan2(d.x, d.z)) }
    protected fun bar(p: Vec3, w: Float, h: Float, k: Float, color: FloatArray, rot: Quat = facing(p)) { box(p, Vec3(w + h * .4f, h * 1.4f, h * .3f), DARK, rot); val v = k.coerceIn(0f, 1f); if (v > .01f) box(p + rot.rotate(Vec3(-w * (1 - v) / 2, 0f, h * .2f)), Vec3(w * v, h, h * .3f), color, rot, glow = .7f) }

    private fun bend(a: Vec3, t: Vec3, l1: Float, l2: Float, pole: Vec3): Pair<Vec3, Vec3> {
        val d = t - a; val len = d.length().coerceIn(.05f, (l1 + l2) * .999f); val n = d.normalized(Vec3(0f, -1f, 0f)); val k = (l1 * l1 - l2 * l2 + len * len) / (2 * len); val q = sqrt(max(0f, l1 * l1 - k * k))
        val s = (pole - n * pole.dot(n)).normalized(Vec3(0f, 0f, 1f)); return a + n * k + s * q to a + n * len
    }

    /**
     * Bo'g'imli odam. [yaw] — qaragan tomoni (0 — uzoqqa, -z), [k] — harakat bosqichi 0..1 (yugurishda — takrorlanadi).
     * Qo'l va oyoqlar maqsad nuqtasiga qarab bukiladi, shuning uchun zarba va qadam tabiiy chiqadi.
     */
    protected fun person(at: Vec3, yaw: Float, look: Look, act: Act = Act.IDLE, k: Float = 0f, weapon: Int = 0, left: Boolean = false, tint: Float = 0f) {
        val q0 = axisY(-yaw); val z = look.size; val s = sin(k * 2 * PI.toFloat()); val co = cos(k * 2 * PI.toFloat()); val hit = sin(min(1f, k) * PI.toFloat()); val m = if (left) -1f else 1f
        var hip = .92f; var lean = 0f; var roll = 0f; var twist = 0f
        var hr = Vec3(.24f, 1.02f, -.10f); var hl = Vec3(-.24f, 1.02f, -.10f); var fr = Vec3(.12f, .05f, 0f); var fl = Vec3(-.12f, .05f, 0f); var head = 0f
        when (act) {
            Act.IDLE -> { hip += .008f * sin(time * 2.2f) }
            Act.RUN -> { hip = .88f + .04f * abs(co); lean = -.20f; hr = Vec3(.24f, 1.08f - .10f * s, -.10f + .30f * s); hl = Vec3(-.24f, 1.08f + .10f * s, -.10f - .30f * s); fr = Vec3(.10f, .06f + .24f * max(0f, co), -.36f * s); fl = Vec3(-.10f, .06f + .24f * max(0f, -co), .36f * s) }
            Act.PUNCH -> { val e = Vec3(m * .05f, 1.36f, -.72f * hit - .14f); val g = Vec3(-m * .14f, 1.36f, -.26f); hr = if (m > 0) e else g; hl = if (m > 0) g else e; twist = m * .5f * hit; fr = Vec3(.15f, .05f, .16f); fl = Vec3(-.15f, .05f, -.14f); lean = -.12f * hit; hip = .86f }
            Act.KICK -> { val e = Vec3(m * .08f, .10f + 1.05f * hit, -.82f * hit); val g = Vec3(-m * .10f, .05f, .05f); fr = if (m > 0) e else g; fl = if (m > 0) g else e; lean = .34f * hit; hr = Vec3(.30f, 1.25f, -.10f); hl = Vec3(-.30f, 1.25f, -.10f); hip = .90f }
            Act.BLOCK -> { hr = Vec3(.09f, 1.50f, -.26f); hl = Vec3(-.09f, 1.46f, -.28f); hip = .84f; fr = Vec3(.15f, .05f, .14f); fl = Vec3(-.15f, .05f, -.12f); lean = .05f }
            Act.HIT -> { lean = .38f * hit; head = .3f * hit; hr = Vec3(.34f, 1.15f, -.05f); hl = Vec3(-.34f, 1.15f, -.05f); fr = Vec3(.14f, .05f, .18f * hit); hip = .86f }
            Act.FALL -> { val e = min(1f, k * 1.6f); lean = 1.50f * e; hip = lerp(.90f, .16f, e * e); hr = Vec3(.45f, 1.2f, 0f); hl = Vec3(-.45f, 1.2f, 0f); fr = Vec3(.16f, .10f, -.55f * e); fl = Vec3(-.16f, .10f, -.50f * e) }
            Act.JUMP -> { hip = .95f; fr = Vec3(.12f, .34f, .05f); fl = Vec3(-.12f, .24f, -.18f); hr = Vec3(.42f, 1.55f, -.05f); hl = Vec3(-.42f, 1.55f, -.05f) }
            Act.SWING -> { val a = lerp(2.5f, -.7f, smoothstep(0f, 1f, k)); hr = Vec3(.16f + .20f * sin(a * 1.2f), 1.25f + .48f * sin(a), -.34f - .24f * cos(a)); hl = Vec3(-.16f, 1.2f, -.26f); twist = .4f * cos(k * PI.toFloat()); fr = Vec3(.15f, .05f, .14f); fl = Vec3(-.13f, .05f, -.18f); hip = .87f }
            Act.SHOOT -> { hr = Vec3(.10f, 1.30f, -.34f + .06f * hit); hl = Vec3(-.04f, 1.30f, -.52f + .05f * hit); fr = Vec3(.14f, .05f, .16f); fl = Vec3(-.12f, .05f, -.14f); twist = -.25f; hip = .87f }
            Act.WIN -> { hr = Vec3(.34f, 1.86f + .05f * s, -.05f); hl = Vec3(-.34f, 1.86f - .05f * s, -.05f); hip = .92f + .04f * abs(s) }
            Act.RIDE -> { hip = .80f; lean = -.55f; hr = Vec3(.28f, .98f, -.52f); hl = Vec3(-.28f, .98f, -.52f); fr = Vec3(.20f, .34f, .05f); fl = Vec3(-.20f, .34f, .05f) }
            Act.THROW -> { val a = lerp(2.6f, -.2f, smoothstep(.2f, .8f, k)); hr = Vec3(.24f, 1.35f + .42f * sin(a), .10f - .50f * cos(a) * -1); hl = Vec3(-.30f, 1.35f, -.30f); twist = .5f * cos(k * PI.toFloat()); fr = Vec3(.15f, .05f, .22f); fl = Vec3(-.13f, .05f, -.24f) }
            Act.CROUCH -> { hip = .56f; lean = -.35f; hr = Vec3(.20f, .90f, -.36f); hl = Vec3(-.14f, .92f, -.40f); fr = Vec3(.18f, .05f, .18f); fl = Vec3(-.16f, .05f, -.16f) }
        }
        fun w(p: Vec3) = at + q0.rotate(p * z)
        val body = axisY(-twist) * axisZ(roll) * axisX(lean); val base = Vec3(0f, hip, 0f); fun b(p: Vec3) = base + body.rotate(p)
        val metal = look.metal; val rough = if (metal > 0) .3f else .7f; val g = tint
        // Yerga yotganda oyoq-qo'l tana bilan birga buriladi.
        fun hand(p: Vec3) = if (act == Act.FALL) b(p - Vec3(0f, .92f, 0f)) else p
        for ((sd, t) in listOf(1f to fr, -1f to fl)) { val a = base + Vec3(sd * .095f, -.02f, 0f); val (kn, ft) = bend(a, t + Vec3(0f, .05f, 0f), .44f, .45f, Vec3(0f, 0f, -1f)); limb(w(a), w(kn), .082f * z, look.pants, metal, rough, g); limb(w(kn), w(ft), .062f * z, look.pants, metal, rough, g); put(Kit.SOFT, w(ft + Vec3(0f, -.02f, -.06f)), if (look.kind == 3) look.shirt else BOOT, Vec3(.095f, .085f, .25f) * z, q0, metal, .5f, g) }
        put(Kit.TORSO, w(b(Vec3(0f, .27f, 0f))), look.shirt, Vec3(.48f, .58f, .30f) * z, q0 * body, metal, rough, g); put(Kit.SOFT, w(b(Vec3(0f, .01f, 0f))), look.pants, Vec3(.34f, .20f, .25f) * z, q0 * body, metal, rough, g)
        var grip = ZERO; var aim = Vec3(0f, 0f, -1f)
        for ((sd, t) in listOf(1f to hr, -1f to hl)) { val a = b(Vec3(sd * .205f, .48f, 0f)); val (el, h) = bend(a, hand(t), .29f, .28f, Vec3(sd * .6f, -1f, .5f)); limb(w(a), w(el), .058f * z, look.shirt, metal, rough, g); limb(w(el), w(h), .044f * z, if (look.kind == 3) look.shirt else look.skin, metal, rough, g); ball(w(h), .105f * z, if (look.kind == 3) look.pants else look.skin, rough, g, metal); if (sd > 0) { grip = h; aim = (h - el).normalized() } }
        val hp = b(Vec3(0f, .74f, -.01f)); val hq = q0 * body * axisX(head); limb(w(b(Vec3(0f, .52f, 0f))), w(b(Vec3(0f, .62f, 0f))), .05f * z, look.skin, metal, rough, g)
        put(Kit.HEAD, w(hp), if (look.kind == 3) look.shirt else look.skin, Vec3(.245f, .285f, .26f) * z, hq, metal, rough, g)
        fun on(v: Vec3) = w(hp + body.rotate(axisX(head).rotate(v)))
        for (sd in floatArrayOf(-.042f, .042f)) if (look.kind == 2 || look.kind == 3) ball(on(Vec3(sd, .022f, -.100f)), .034f * z, EYE, .2f, 2f) else { ball(on(Vec3(sd, .022f, -.092f)), .034f * z, WHITE, .2f); ball(on(Vec3(sd, .022f, -.106f)), .016f * z, DARK, .1f) }
        when (look.kind) {
            0, 6 -> { put(Kit.BALL, on(Vec3(0f, .045f, .012f)), look.hair, Vec3(.222f, .235f, .232f) * z, hq, 0f, .8f); if (look.kind == 6) put(Kit.CYL, on(Vec3(0f, .165f, 0f)), GOLD, Vec3(.18f, .07f, .18f) * z, hq, 1f, .25f, .2f) }
            1 -> { put(Kit.BALL, on(Vec3(0f, .040f, .006f)), look.hair, Vec3(.262f, .262f, .276f) * z, hq, .5f, .35f); put(Kit.SOFT, on(Vec3(0f, .020f, -.098f)), rgb(.02f, .05f, .08f), Vec3(.17f, .055f, .07f) * z, hq, 0f, .08f) }
            2 -> for (sd in floatArrayOf(-1f, 1f)) put(Kit.CONE, on(Vec3(sd * .085f, .155f, 0f)), BONE, Vec3(.05f, .15f, .05f) * z, hq * axisZ(-sd * .5f))
            3 -> { put(Kit.CYL, on(Vec3(0f, .17f, 0f)), STEEL, Vec3(.012f, .10f, .012f) * z, hq, 1f, .3f); ball(on(Vec3(0f, .23f, 0f)), .03f * z, EYE, .3f, 2f) }
            4 -> { put(Kit.BALL, on(Vec3(0f, .050f, .010f)), look.hair, Vec3(.232f, .228f, .245f) * z, hq, 0f, .85f); put(Kit.SOFT, on(Vec3(0f, -.055f, -.030f)), look.hair, Vec3(.205f, .12f, .20f) * z, hq, 0f, .85f) }
            5 -> { put(Kit.CYL, on(Vec3(0f, .095f, 0f)), look.hair, Vec3(.40f, .014f, .40f) * z, hq, 0f, .8f); put(Kit.SOFT, on(Vec3(0f, .145f, 0f)), look.hair, Vec3(.20f, .12f, .20f) * z, hq, 0f, .8f) }
        }
        if (weapon != 0) { val dir = if (weapon == Kit.GUN) Vec3(0f, 0f, -1f) else (aim + Vec3(0f, .9f, 0f)).normalized(); val r = q0 * (if (weapon == Kit.GUN) Quat.IDENTITY else Quat.between(UP, dir)); val l = if (weapon == Kit.GUN) 1.25f * z else .95f * z; draw(weapon, Pose(w(grip + if (weapon == Kit.GUN) Vec3(0f, .05f, -.08f) else ZERO), r), STEEL, .85f, .28f, 0f, Vec3(l, l, l)) }
    }

    protected fun car(p: Pose, color: FloatArray, kind: Int = 0, scale: Float = 1f, brake: Boolean = false, rider: Look? = null) {
        val s = Vec3(scale, scale, scale)
        when (kind) {
            1 -> { draw(Kit.MOTO, p, color, .4f, .25f, 0f, s); draw(Kit.MWHEELS, p, TYRE, .2f, .6f, 0f, s); rider?.let { val y = 2 * atan2(p.rot.y, p.rot.w); person(p.pos + p.rot.rotate(Vec3(0f, .12f, .22f) * scale), -y, it, Act.RIDE) } }
            2 -> { draw(Kit.FORMULA, p, color, .35f, .22f, 0f, s); draw(Kit.FWHEELS, p, TYRE, .1f, .7f, 0f, s); rider?.let { draw(Kit.BALL, p * Pose(Vec3(0f, .78f, -.05f) * scale), it.hair, .4f, .3f, 0f, Vec3(.30f, .30f, .32f) * scale) } }
            3 -> { draw(Kit.TRUCK, p, color, .3f, .3f, 0f, s); draw(Kit.BIGWHEELS, p, TYRE, 0f, .9f, 0f, s); for (e in floatArrayOf(.70f, -.86f)) draw(Kit.BOX, p * Pose(Vec3(0f, 1.82f, e) * scale, axisX(if (e > 0) -.45f else .42f)), GLASSC, 0f, .08f, 0f, Vec3(1.42f, .46f, .05f) * scale); for (e in floatArrayOf(-.62f, .62f)) draw(Kit.BOX, p * Pose(Vec3(e, 1.28f, 2.06f) * scale), RED, 0f, .4f, if (brake) 2.4f else .6f, Vec3(.30f, .14f, .08f) * scale); draw(Kit.BOX, p * Pose(Vec3(0f, 1.06f, 2.08f) * scale), DARK, .3f, .5f, 0f, Vec3(1.6f, .16f, .12f) * scale) }
            else -> { draw(Kit.CAR, p, color, .45f, .20f, 0f, s); draw(Kit.GLASS, p, GLASSC, 0f, .06f, 0f, Vec3(scale * 1.004f, scale, scale)); draw(Kit.WHEELS, p, TYRE, .2f, .6f, 0f, s)
                for (e in floatArrayOf(-.62f, .62f)) { draw(Kit.BOX, p * Pose(Vec3(e, .74f, 2.16f) * scale), RED, 0f, .4f, if (brake) 2.4f else .6f, Vec3(.40f, .13f, .06f) * scale); draw(Kit.BOX, p * Pose(Vec3(e, .64f, -2.17f) * scale), WHITE, 0f, .3f, 1f, Vec3(.36f, .11f, .06f) * scale) } }
        }
    }

    protected companion object {
        val UP = Vec3(0f, 1f, 0f); val FLAT = axisX(-PI.toFloat() / 2)
        val INKW = rgb(.92f, .93f, .95f); val WHITE = rgb(.85f, .86f, .88f); val DARK = rgb(.02f, .022f, .028f); val RED = rgb(.80f, .06f, .04f); val GREEN = rgb(.08f, .62f, .16f); val BLUE = rgb(.06f, .26f, .85f); val GOLD = rgb(.95f, .62f, .10f); val STEEL = rgb(.50f, .53f, .58f); val BONE = rgb(.72f, .66f, .50f); val EYE = rgb(1f, .35f, .05f); val BOOT = rgb(.05f, .04f, .035f); val TYRE = rgb(.02f, .02f, .022f); val GLASSC = rgb(.02f, .03f, .045f)
        val GRASS = rgb(.11f, .24f, .05f); val SAND = rgb(.58f, .42f, .22f); val STONE = rgb(.30f, .30f, .32f); val WOOD = rgb(.32f, .16f, .07f); val PURPLE = rgb(.40f, .10f, .65f); val ORANGE = rgb(.95f, .36f, .04f); val CYAN = rgb(.05f, .65f, .80f); val PINK = rgb(.90f, .22f, .45f); val YELLOW = rgb(.92f, .74f, .08f)
        val PAINT = listOf(RED, BLUE, GREEN, GOLD, PURPLE, CYAN, ORANGE, PINK, WHITE, YELLOW)
    }
}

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

/**
 * Futbol AR: darvoza va to'p xonangizning haqiqiy polida.
 * Tepish: ekranni (yoki chimchilangan qo'lni) to'pdan yuqoriga surasiz — yo'nalish, balandlik va kuch surishdan olinadi.
 * Qo'riqlash: to'p sizga qarab uchadi; tanangiz bilan (telefonni ushlab) chetga qadam tashlab, egilib yoki cho'zilib to'sasiz.
 * Raqib — animatsiyali skelet darvozabon va tepuvchi yoki tarmoqdagi do'st (biri tepadi, biri qo'riqlaydi).
 */
class ArFootball(def: GameDef) : StageGame(def) {
    override val worldLocked = true
    override val place get() = Place.ROOM
    override val ground: Float? get() = if (tracking) null else 0f
    override val showRing = false
    override val needWide get() = .42f; override val needTall get() = .42f
    override val meshes: Map<Int, Shape> get() = Kit.meshes + (lib()?.meshes ?: emptyMap())
    override val textures: Map<Int, ByteArray> get() = lib()?.textures ?: emptyMap()
    private fun lib() = Army.ball.lib ?: ArStrike.loader?.let { Army.ball.load(it) }
    @Volatile var floorHint: Float? = null

    private var yaw = 0f
    override val camera get() = Pose(Vec3(0f, ArStrike.EYE, 0f), axisY(yaw) * axisX(-.28f))
    private var tracking = false; private var eye = Pose()
    private var home: Vec3? = null; private var fwd = Vec3(0f, 0f, -1f); private var right = Vec3(1f, 0f, 0f); private var floor = 0f
    private val gw get() = floatArrayOf(3.0f, 2.8f, 2.6f, 2.45f, 2.3f)[stage]; private val gh = 1.6f; private val dist = 7f

    // Navbat: juft — siz tepasiz, toq — siz qo'riqlaysiz (tarmoqda ikkinchi o'yinchi aksincha).
    private var kick = 0; private var mine = 0; private var his = 0; private var keep = false; private var phase = 0 // 0 tayyor, 1 uchmoqda, 2 natija
    private var t = 0f; private var dur = 1f; private var from = ZERO; private var to = ZERO; private var curve = 0f; private var res = -1; private var wait = 0f
    private var swipeFrom: Pair<Float, Float>? = null; private var swipeT = 0f; private var aimNow: Pair<Float, Float>? = null
    private var gkX = 0f; private var gkClip = "Idle_Combat"; private var gkT = 0f; private var gkDive = 0f
    private var kickerT = -1f; private var incoming: FloatArray? = null; private var shout = ""; private var shoutT = 0f; private var ballP = ZERO; private var spin = 0f
    private val duel get() = netSeats.size == 2
    private var seated = false
    val tally get() = mine to his
    private val rounds get() = 5
    override val live get() = if (duel) "%.2f".format(java.util.Locale.US, glove().let { right.dot(it - (home ?: ZERO)) / (gw / 2) }) else null

    override fun receive(from: Int, data: String) {
        if (!duel) return; val f = data.split('|'); val n = f.getOrNull(1)?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: emptyList()
        when (f[0]) { "k" -> if (n.size == 4) incoming = n.toFloatArray(); "r" -> if (n.size == 2 && n[0].toInt() == kick) res = n[1].toInt() }
    }

    override fun build() { kick = 0; mine = 0; his = 0; home = null; setup(); goal = "Telefonni polga qarating: darvoza va to‘p joylashadi" }
    private fun setup() { keep = (kick % 2 == 1) != (duel && mySeat == 1); phase = 0; t = 0f; res = -1; wait = .6f; swipeFrom = null; aimNow = null; gkX = 0f; gkClip = "Idle_Combat"; gkT = 0f; gkDive = 0f; kickerT = -1f; if ((incoming?.get(0)?.toInt() ?: kick) < kick) incoming = null }

    private fun place(at: Pose) {
        val h = at.pos; home = h; floor = floorHint ?: (h.y - ArStrike.EYE)
        val f = at.rot.rotate(Vec3(0f, 0f, -1f)); fwd = Vec3(f.x, 0f, f.z).normalized(Vec3(0f, 0f, -1f)); right = Vec3(-fwd.z, 0f, fwd.x)
    }
    private fun onFloor(side: Float, ahead: Float, up: Float = 0f) = home!!.let { Vec3(it.x, floor, it.z) } + right * side + fwd * ahead + Vec3(0f, up, 0f)
    /** Qo'riqlovchi qo'lqoplari: ARCore'da telefon (tanangiz), aks holda qo'l ko'rsatgan joy. */
    private fun glove(): Vec3 { val h = home ?: return ZERO
        return if (tracking) eye.pos - Vec3(0f, .15f, 0f) + fwd * .25f else onFloor(c.x.coerceIn(-1f, 1f) * gw / 2, .4f, ((c.y + 1f) / 2f).coerceIn(0f, 1f) * gh) }

    override fun play(i: GameInput) {
        val dt = min(i.dt, .05f); eye = i.view.camera; tracking = i.view.camera != camera
        if (duel && !seated) { seated = true; setup() }
        if (home == null) place(if (tracking) eye else Pose(Vec3(0f, ArStrike.EYE, 0f)))
        floorHint?.let { floor = it }
        if (!tracking && c.on && !keep && abs(c.x) > .8f) yaw -= (c.x - Math.signum(c.x) * .8f) * dt * 3f
        shoutT -= dt; spin += dt * if (phase == 1) 14f else 0f
        if (!keep) striker(i, dt) else keeper(dt)
        goal = (if (shoutT > 0) "$shout · " else "") + "Siz $mine : $his raqib · " + if (keep) "qo‘riqlang: tanangiz bilan to‘sing" else "to‘pdan yuqoriga suring — tepish"
    }

    // ---------- Tepish ----------
    private fun striker(i: GameInput, dt: Float) {
        val ball0 = onFloor(0f, 1.1f, .11f)
        when (phase) {
            0 -> { ballP = ball0; wait -= dt
                if (duel) rivals.values.firstOrNull()?.data?.toFloatOrNull()?.let { gkX += (-it - gkX) * min(1f, dt * 8) }
                val p = i.pointers.firstOrNull { it.pressed } ?: i.pointers.firstOrNull { it.down }
                if (p != null && wait <= 0f) { val sp = spot(i.view, p.ray.at(1f)) ?: return
                    if (p.pressed || swipeFrom == null) { swipeFrom = sp; swipeT = 0f } else { swipeT += dt; aimNow = sp } }
                val up = i.pointers.firstOrNull { it.released }
                val s0 = swipeFrom; val s1 = aimNow
                if ((up != null || (p == null && s0 != null)) && s0 != null && s1 != null) {
                    val dx = s1.first - s0.first; val dy = s1.second - s0.second
                    if (dy > .12f) shoot(((dx * 1.7f).coerceIn(-1.35f, 1.35f)), ((dy - .12f) * 1.6f).coerceIn(.05f, 1.3f), (1.05f - dy / max(swipeT, .08f) * .09f).coerceIn(.5f, 1.05f))
                    swipeFrom = null; aimNow = null
                } else if (p == null) { swipeFrom = null; aimNow = null }
            }
            1 -> {
                if (duel && t + dt / dur >= 1f && res < 0) { t = .999f; ballP = path(t); return }
                t += dt / dur; ballP = path(min(t, 1f)); gkT += dt
                if (!duel) { if (gkDive != 0f) gkX += (gkDive - gkX) * min(1f, dt * 7) }
                if (t >= 1f) resolveShot()
            }
            2 -> { wait -= dt; gkT += dt; if (wait <= 0f) turn() }
        }
    }
    /** [ax] — darvoza eniga nisbatan (−1..1, ±1 dan tashqari — yonidan o'tadi), [ay] — balandlikka nisbatan (0..1, 1 dan yuqori — ustidan). */
    private fun shoot(ax: Float, ay: Float, d: Float) {
        from = onFloor(0f, 1.1f, .11f); to = onFloor(ax * gw / 2, dist, ay * gh); dur = d; curve = (rnd.nextFloat() - .5f) * .3f; phase = 1; t = 0f; gkT = 0f; play(Sound.BALL)
        if (duel) send?.invoke("k|" + listOf(kick.toFloat(), ax, ay, d).joinToString(",") { "%.3f".format(java.util.Locale.US, it) })
        else { // Bot darvozabon: bosqichga qarab ertaroq va to'g'riroq taxmin qiladi.
            val read = .3f + stage * .08f; val side = if (rnd.nextFloat() < read) ax else (rnd.nextFloat() * 2 - 1)
            gkDive = (side * gw / 2).coerceIn(-gw / 2, gw / 2); gkClip = if (ay > .75f && abs(side) < .35f) "Jump_Full_Short" else if (gkDive < -.25f) "Dodge_Left" else if (gkDive > .25f) "Dodge_Right" else "Idle_Combat" }
    }
    private fun path(k: Float) = from + (to - from) * k + Vec3(0f, sin(k * PI.toFloat()) * .35f, 0f) + right * (sin(k * PI.toFloat()) * curve)
    private fun resolveShot() {
        val ax = right.dot(to - onFloor(0f, dist)) / (gw / 2); val ay = (to.y - floor) / gh; val inside = abs(ax) < 1f && ay < 1f
        val saved = if (duel) res == 0 && inside else inside && abs(to.let { right.dot(it - onFloor(0f, dist)) } - gkX) < .6f + stage * .04f && (gkClip != "Idle_Combat" || abs(ax) < .3f)
        val scored = if (duel) res == 1 else inside && !saved
        if (scored) { mine++; say("GOL!"); play(Sound.WIN); gkClip = "Hit_B" } else if (saved) { say("Darvozabon ushladi"); play(Sound.WOOD); gkClip = "Cheer" } else { say("Yonidan o‘tdi"); play(Sound.LOSE) }
        gkT = 0f; phase = 2; wait = 1.6f
    }

    // ---------- Qo'riqlash ----------
    private fun keeper(dt: Float) {
        val h = home ?: return
        when (phase) {
            0 -> { wait -= dt; ballP = onFloor(0f, -dist + .9f, .11f).let { if (tracking) it else it }
                val k0 = incoming
                if (duel) { if (k0 != null && k0[0].toInt() == kick) { incoming = null; launch(-k0[1], k0[2], k0[3] + .2f) } }
                else if (wait <= 0f) { if (kickerT < 0f) { kickerT = 0f; play(Sound.TICK) } }
                if (kickerT >= 0f) { kickerT += dt; if (kickerT > .45f && phase == 0) { val ax = (rnd.nextFloat() * 2 - 1) * (.55f + stage * .1f); val ay = .1f + rnd.nextFloat() * (.5f + stage * .1f); launch(ax, ay, 1.15f - stage * .1f) } }
            }
            1 -> { t += dt / dur; ballP = path(min(t, 1f)); kickerT += dt
                // Siz to'pni to'sdingizmi: to'p darvoza chizig'iga yetganda qo'lqop (tanangiz) yaqinmi.
                if (t > .82f && res < 0 && (ballP - glove()).length() < .55f) { res = 0; say("Ushladingiz!"); add(60); play(Sound.WIN); if (duel) send?.invoke("r|$kick,0"); phase = 2; wait = 1.5f }
                else if (t >= 1f) { val ax = right.dot(to - h) / (gw / 2); val ay = (to.y - floor) / gh; val inside = abs(ax) < 1f && ay < 1f
                    if (inside) { his++; say("Gol o‘tkazildi"); play(Sound.WOOD); if (duel) send?.invoke("r|$kick,1") } else { say("Yonidan o‘tdi"); play(Sound.PIN); if (duel) send?.invoke("r|$kick,0") }
                    phase = 2; wait = 1.5f }
            }
            2 -> { wait -= dt; kickerT += dt; if (wait <= 0f) turn() }
        }
    }
    /** To'p raqib tomondan (oldingizdan) siz turgan darvoza tekisligiga uchadi. */
    private fun launch(ax: Float, ay: Float, d: Float) { from = onFloor(0f, dist - 1.1f, .11f).let { Vec3(home!!.x, floor + .11f, home!!.z) + fwd * (dist - 1.1f) }; to = Vec3(home!!.x, floor, home!!.z) + right * (ax * gw / 2) + Vec3(0f, ay * gh, 0f); dur = d; curve = 0f; phase = 1; t = 0f; res = -1; play(Sound.BALL) }

    private fun say(s: String) { shout = s; shoutT = 1.8f }
    private fun turn() {
        kick++
        val left = rounds * 2 - kick; val lead = mine - his
        if (kick >= rounds * 2 && kick % 2 == 0 && mine != his || kick < rounds * 2 && (abs(lead) > (left + 1) / 2)) { if (mine > his) win(150 + mine * 40) else lose(); return }
        setup()
    }
    override fun timeUp() { if (mine > his) win(100) else lose() }

    override fun pilot(v: View3): Pilot? {
        if (keep) { val target = if (phase == 1) to else onFloor(0f, 0f, .9f); val l = right.dot(target - (home ?: ZERO)) / (gw / 2); return Pilot(l.coerceIn(-1f, 1f), ((target.y - floor) / gh * 2 - 1).coerceIn(-1f, 1f)) }
        if (phase != 0 || wait > 0f) return Pilot(0f, -.5f)
        val k = ((time * 3).toInt()) % 3; return Pilot(if (k == 0) 0f else .25f, if (k == 0) -.6f else .1f, k < 2)
    }

    override fun paint(i: GameInput) {
        val h = home ?: return; val lib = lib()
        val goalAt = if (keep) Vec3(h.x, floor, h.z) else onFloor(0f, dist)
        // Maydon: yashil chiziqlar, jarima maydoni
        // Maydon chiziqlari: jarima maydoni va darvoza oldi maydoni (polda yorug' chiziq)
        val rotF = axisY(atan2(fwd.x, fwd.z)); val gl0 = goalAt; val back = if (keep) fwd else -fwd
        fun line(a: Vec3, b: Vec3) { val m = (a + b) * .5f; val d = b - a; box(m + Vec3(0f, .004f, 0f), Vec3(.04f, .004f, d.length()), WHITE, axisY(atan2(d.x, d.z)), glow = .8f) }
        for ((w, dep) in listOf(5.6f to 2.6f, 3.4f to 1.0f)) { val p1 = gl0 + right * (-w / 2); val p2 = gl0 + right * (w / 2); val p3 = p2 + back * dep; val p4 = p1 + back * dep; line(p1, p4); line(p4, p3); line(p3, p2) }
        ball(gl0 + back * 1.9f + Vec3(0f, .005f, 0f), .06f, WHITE, glow = .8f)
        if (!keep || duel) { val g = goalAt; val rot = axisY(atan2(fwd.x, fwd.z))
            for (s in intArrayOf(-1, 1)) put(Kit.CYL, g + right * (s * gw / 2) + Vec3(0f, gh / 2, 0f), WHITE, Vec3(.08f, gh, .08f), Quat.IDENTITY, rough = .4f)
            put(Kit.CYL, g + Vec3(0f, gh, 0f), WHITE, Vec3(.08f, gw + .08f, .08f), axisZ(PI.toFloat() / 2) * rot, rough = .4f)
            for (k in 0..10) { val x = -gw / 2 + gw * k / 10; limb(g + right * x + Vec3(0f, gh, 0f), g + right * x + fwd * .8f, .006f, rgb(.9f, .9f, .9f)) }
            for (k in 0..5) { val y = gh * k / 5; limb(g + right * (-gw / 2) + Vec3(0f, y, 0f) + fwd * (.8f * (1 - y / gh)), g + right * (gw / 2) + Vec3(0f, y, 0f) + fwd * (.8f * (1 - y / gh)), .006f, rgb(.9f, .9f, .9f)) }
            // Darvozabon (bot yoki do'st o'rnida)
            val gp = g + right * gkX - fwd * .15f; val face = atan2(-fwd.x, -fwd.z); val clip = lib?.kinds?.get(ArStrike.WARRIOR)?.clips?.get(gkClip)
            if (clip != null) { val n = clip.second; val fr = if (gkClip == "Idle_Combat" || gkClip == "Cheer") ((gkT + time) * Army.FPS).toInt() % n else min(n - 1, (gkT * Army.FPS * 1.6f).toInt()); put(clip.first + fr, gp, WHITE, Vec3(1f, 1f, 1f), axisY(face), rough = .7f) }
            else person(gp, face, Look(WHITE, DARK, DARK, DARK), Act.IDLE, time) }
        if (keep) { // Siz darvozabon: oldingizda tepuvchi, orqangizda darvoza chizig'i
            val g = Vec3(h.x, floor, h.z); for (s in intArrayOf(-1, 1)) put(Kit.CYL, g + right * (s * gw / 2) + Vec3(0f, gh / 2, 0f) + fwd * -.05f, rgb(1f, 1f, 1f), Vec3(.06f, gh, .06f), Quat.IDENTITY, glow = .5f)
            box(g + Vec3(0f, .005f, 0f), Vec3(gw, .005f, .05f), WHITE, axisY(atan2(fwd.x, fwd.z)), glow = 1f)
            val kp = g + fwd * (dist - .3f); val clip = lib?.kinds?.get(ArStrike.ROGUE)?.clips?.get(if (kickerT in 0f..1.2f) "Unarmed_Melee_Attack_Kick" else if (phase == 2 && res != 0) "Cheer" else "Idle")
            if (clip != null) { val n = clip.second; val fr = if (kickerT in 0f..1.2f) min(n - 1, (kickerT * Army.FPS * 1.4f).toInt()) else ((time * Army.FPS).toInt() % n); put(clip.first + fr, kp, WHITE, Vec3(1f, 1f, 1f), axisY(atan2(-fwd.x, -fwd.z)), rough = .7f) }
            val gl = glove(); for (s in intArrayOf(-1, 1)) ball(gl + right * (s * .18f), .07f, ORANGE, glow = if (res == 0) 2f else .3f)
        }
        // To'p: oq shar va qora "yamoqlar"
        val b = ballP; val q = axisY(spin) * axisX(spin * .7f); ball(b, .22f, WHITE, .45f, .1f)
        for (k in 0 until 6) { val u = k * PI.toFloat() / 3; put(Kit.SMOOTH, b + q.rotate(Vec3(cos(u), if (k % 2 == 0) .45f else -.45f, sin(u)).normalized() * .1f), DARK, Vec3(.042f, .042f, .042f), Quat.IDENTITY, rough = .5f) }
        if (!keep) { val s0 = swipeFrom; val s1 = aimNow; if (phase == 0 && s0 != null && s1 != null) { val ax = ((s1.first - s0.first) * 1.7f).coerceIn(-1.35f, 1.35f); val ay = ((s1.second - s0.second - .12f) * 1.6f).coerceIn(0f, 1.3f); val end = onFloor(ax * gw / 2, dist, ay * gh)
            for (k in 1..12) { val kk = k / 12f; ball(ballP + (end - ballP) * kk + Vec3(0f, sin(kk * PI.toFloat()) * .35f, 0f), .025f, if (abs(ax) < 1 && ay < 1) GOLD else RED, glow = 3f) } } }
        val e = eye; text("$mine : $his", e.apply(Vec3(0f, .22f, -.7f)), .02f, INKW, e.rot, 1f)
        if (shoutT > 0) text(shout, e.apply(Vec3(0f, .12f, -.7f)), .028f, GOLD, e.rot, 2f)
    }
}

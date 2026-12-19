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
 * Konter AR: xonangizda yurib va burilib o'ynaladigan otishma. Xona rejimida (ARCore) telefonning o'zi — ko'zingiz va qurolingiz:
 * qayerga qaratsangiz, nishon o'sha yerda; qadam tashlasangiz, o'yinda ham siljiysiz va energiya o'qlaridan chap berasiz.
 * Raqiblar — animatsiyali skelet jangchilar, har tomondan (orqangizdan ham) chiqadi. Haqiqiy odam hech qachon nishon emas.
 * ARCore bo'lmasa: qo'lni ekran chetiga olib borib burilasiz.
 */
class ArStrike(def: GameDef) : StageGame(def) {
    private enum class Mode { SPAWN, MOVE, ATTACK, HIT, DIE }
    private class Foe(val kind: String, var p: Vec3, var hp: Float, val boss: Boolean) {
        var yaw = 0f; var mode = Mode.SPAWN; var t = 0f; var anim = 0f; var cool = 1.5f + Math.random().toFloat() * 1.5f; var strafe = 0f; val hp0 = hp; var flash = 0f
        val clip get() = when (mode) { Mode.SPAWN, Mode.MOVE -> if (kind == ROGUE) (if (strafe != 0f) "Running_Strafe_Left" else "Walking_A") else "Running_A"; Mode.ATTACK -> if (kind == ROGUE) "Spellcast_Shoot" else "Unarmed_Melee_Attack_Punch_A"; Mode.HIT -> "Hit_A"; Mode.DIE -> "Death_A" }
    }
    private class Bolt(var p: Vec3, val v: Vec3, var t: Float)
    private class Spark(val p: Vec3, val v: Vec3, var t: Float, val c: FloatArray)
    private class Cover(val p: Vec3, val s: Vec3, val yaw: Float, val c: FloatArray)

    // ---------- Real do'stlar bilan jamoaviy o'yin ----------
    /** Kamerada topilgan o'yinchi belgisi: [code] — belgidagi shaxsiy kod, quti — ekranning 0..1 ulushida. */
    class Seen(val code: String, val x0: Float, val y0: Float, val x1: Float, val y1: Float)
    /** Ilova har kadrda beradi (belgi tanish). Eski natija 0,4 soniyadan keyin hisobga olinmaydi. */
    @Volatile var seen: List<Seen> = emptyList(); @Volatile var seenAt = 0L
    /** ARCore topgan haqiqiy pol balandligi (metr) yoki null. */
    @Volatile var floorHint: Float? = null
    /** Shu o'yinchining belgisidagi kod. */
    var myCode = "M1"
    private val pvp get() = netSeats.size >= 2
    private val me get() = netSeats.getOrNull(mySeat) ?: -1
    fun team(id: Int) = netSeats.indexOf(id).coerceAtLeast(0) % 2
    private var energy = 3; private var frozen = 0f; private var scoreA = 0; private var scoreB = 0; private var tagged: Seen? = null; private var tagT = 0f
    val teams get() = scoreA to scoreB
    override val live get() = if (pvp) "$myCode,$energy,${if (frozen > 0) 1 else 0}" else null
    /**
     * Tegishni faqat nishonga olingan o'yinchining o'z telefoni qabul qiladi (energiya, muzlash), so'ng hammaga "muzladi" deb aytadi.
     * Shu bois hisob hamma telefonda bir xil. O'z jamoangizdagilarga o'q o'tmaydi.
     */
    override fun receive(from: Int, data: String) { if (pvp) event(data) }
    private fun event(data: String) {
        val f = data.split('|'); val a = f.getOrNull(1)?.toIntOrNull() ?: return; val b = f.getOrNull(2)?.toIntOrNull() ?: return
        when (f[0]) {
            "t" -> if (a == me && frozen <= 0f && team(b) != team(me) && state == State.PLAY) { energy--; hurt = 1f; play(Sound.WOOD); if (energy <= 0) { frozen = 4f; energy = 3; play(Sound.FREEZE); val m = "f|$me|$b"; send?.invoke(m); event(m) } }
            "f" -> { if (team(b) == 0) scoreA++ else scoreB++; if (b == me) { add(100); play(Sound.ZAP) }; val mine = if (team(me) == 0) scoreA else scoreB; val their = if (team(me) == 0) scoreB else scoreA; if (mine >= WIN_TAGS) win(300 + (mine - their) * 30) else if (their >= WIN_TAGS) lose() }
        }
    }
    /** Nishon belgisi ustidami: belgi ko'krakda, shuning uchun quti tana tomon kengaytiriladi. */
    private fun target(): Seen? { if (System.currentTimeMillis() - seenAt > 400) return null
        return seen.firstOrNull { val w = it.x1 - it.x0; val h = it.y1 - it.y0; .5f in (it.x0 - w * .8f)..(it.x1 + w * .8f) && .5f in (it.y0 - h * 1.2f)..(it.y1 + h * 3f) } }
    private fun victim(code: String): Int? = rivals.entries.firstOrNull { it.value.data.substringBefore(',') == code }?.key
    private fun pvpShoot() {
        gap = max(.22f, gun.rate); muzzle = 1f; play(gun.sound); val s = target() ?: return; val v = victim(s.code) ?: return
        if (team(v) == team(me)) { tagged = s; tagT = .5f; return } // sherik — o'q o'tmaydi
        tagged = s; tagT = .5f; val m = "t|$v|$me"; send?.invoke(m); play(Sound.PIN)
    }

    // ---------- Qurollar ----------
    /** [assist] — nishon o'zi yopishadigan burchak (radian), [spread] — sochma tarqalishi. */
    enum class Gun(val title: String, val rate: Float, val body: Float, val head: Float, val mag: Int, val reload: Float, val pellets: Int, val spread: Float, val assist: Float, val sound: Sound) {
        RIFLE("Avtomat", .12f, 22f, 45f, 30, 1.8f, 1, .012f, .055f, Sound.GUN),
        SNIPER("Snayper", .95f, 95f, 200f, 5, 2.4f, 1, 0f, .02f, Sound.SNIPER),
        SHOTGUN("Drobovik", .75f, 14f, 22f, 6, 2.2f, 7, .07f, .09f, Sound.SHOTGUN)
    }
    var gun = Gun.RIFLE; private set
    private val ammo = IntArray(Gun.entries.size) { Gun.entries[it].mag }; private var reloading = 0f; var grenades = 3; private set
    private class Nade(var p: Vec3, var v: Vec3, var t: Float)
    private val nades = ArrayList<Nade>(); private var boom: Pair<Vec3, Float>? = null
    fun switchGun() { gun = Gun.entries[(gun.ordinal + 1) % Gun.entries.size]; reloading = 0f; play(Sound.RELOAD) }
    fun reload() { if (reloading <= 0f && ammo[gun.ordinal] < gun.mag) { reloading = gun.reload; play(Sound.RELOAD) } }
    /** Granata: kamera qaragan tomonga yoy bo'ylab; 1,6 soniyada yoki yerga tekkanda portlaydi (3 m radius). */
    fun throwNade() { if (grenades <= 0 || pvp) { play(Sound.EMPTY); return }; grenades--; val d = eye.rot.rotate(Vec3(0f, .35f, -1f)).normalized(); nades += Nade(eye.apply(Vec3(.05f, -.1f, -.3f)), d * 7.5f, 1.6f); play(Sound.WHOOSH) }
    override fun options() = listOf("Qurol: ${gun.title}" to { switchGun() }, "Qayta o‘qlash" to { reload() }, "Granata ($grenades)" to { throwNade() })

    override val worldLocked = true
    override val place get() = Place.ROOM
    /** ARCore bo'lsa — haqiqiy pol; bo'lmasa virtual xona poli (0). */
    override val ground: Float? get() = if (tracking) null else 0f
    override val showRing = false
    override val needWide get() = .42f; override val needTall get() = .42f
    override val meshes: Map<Int, Shape> get() = Kit.meshes + (lib()?.meshes ?: emptyMap())
    override val textures: Map<Int, ByteArray> get() = lib()?.textures ?: emptyMap()
    private fun lib() = Army.lib ?: loader?.let { Army.load(it) }

    // ARCore bo'lmaganda: qo'l bilan buriladigan zaxira kamera.
    private var yaw = 0f; private var pitch = 0f
    override val camera get() = Pose(Vec3(0f, EYE, 0f), axisY(yaw) * axisX(pitch))

    private val foes = ArrayList<Foe>(); private val bolts = ArrayList<Bolt>(); private val sparks = ArrayList<Spark>(); private val covers = ArrayList<Cover>()
    private var home: Vec3? = null; private var floor = 0f; private var eye = Pose()
    private var hp = 100f; private var hurt = 0f; private var calm = 0f; private var gap = 0f; private var muzzle = 0f; private var kills = 0; private var total = 0; private var spawned = 0; private var spawnIn = 2f; private var tracer: Pair<Vec3, Vec3>? = null; private var tracerT = 0f
    private var tracking = false; private var aimed: Foe? = null; private var aimDir = Vec3(0f, 0f, -1f)
    private val need get() = intArrayOf(6, 9, 12, 15, 18)[stage]
    val stats get() = "hp=${hp.toInt()} kills=$kills/$need foes=${foes.size}"

    override fun build() {
        energy = 3; frozen = 0f; scoreA = 0; scoreB = 0; Gun.entries.forEach { ammo[it.ordinal] = it.mag }; reloading = 0f; grenades = 3 + stage / 2; nades.clear(); boom = null
        foes.clear(); bolts.clear(); sparks.clear(); covers.clear(); home = null; hp = 100f; kills = 0; spawned = 0; spawnIn = 2.5f; yaw = 0f; pitch = 0f; left = 120f + stage * 30
        total = need + if (stage == 4) 1 else 0; if (pvp) left = 300f
        goal = "Telefonni aylantirib qarang: raqiblar har tomondan chiqadi"
    }

    /** O'yin maydoni foydalanuvchining birinchi turgan joyi atrofida quriladi: polga pana qutilar va to'siqlar. */
    private fun setup(at: Pose) {
        val h = at.pos; home = h; floor = floorHint ?: (h.y - EYE)
        for (k in 0 until 7) { val a = k / 7f * 2 * PI.toFloat() + rnd.nextFloat() * .5f; val d = 2.6f + rnd.nextFloat() * 2.6f; val big = rnd.nextBoolean()
            covers += Cover(Vec3(h.x + sin(a) * d, floor, h.z - cos(a) * d), if (big) Vec3(1.3f, .95f, .55f) else Vec3(.75f, .75f, .75f), a + rnd.nextFloat(), if (big) rgb(.24f, .27f, .20f) else rgb(.42f, .30f, .16f)) }
    }

    override fun play(i: GameInput) {
        val dt = min(i.dt, .05f); eye = i.view.camera; tracking = i.view.camera != camera
        if (home == null) setup(if (tracking) eye else Pose(Vec3(0f, EYE, 0f)))
        // Zaxira burilish: qo'l (yoki barmoq) ekran chetida — o'sha tomonga buriladi.
        if (!tracking && c.on) { if (abs(c.x) > .55f) yaw -= (c.x - Math.signum(c.x) * .55f) * dt * 4.2f; if (abs(c.y) > .7f) pitch = (pitch + (c.y - Math.signum(c.y) * .7f) * dt * 2f).coerceIn(-.5f, .5f) }
        hurt = max(0f, hurt - dt * 2.5f); muzzle = max(0f, muzzle - dt * 9); gap -= dt; tracerT -= dt; calm += dt; if (calm > 4f) hp = min(100f, hp + dt * 6)
        val h = home!!
        // Qurol: ekran markazi. Raqibga 3° yaqin bo'lsa nishon unga yopishadi.
        val fwd = if (!tracking && c.on && c.ray != null) c.ray!!.dir else eye.rot.rotate(Vec3(0f, 0f, -1f)); var ray = Ray(eye.pos, fwd); aimDir = fwd
        aimed = foes.filter { it.mode != Mode.DIE && it.mode != Mode.SPAWN }.minByOrNull { angle(fwd, chest(it) - eye.pos) }?.takeIf { angle(fwd, chest(it) - eye.pos) < gun.assist }
        aimed?.let { ray = Ray(eye.pos, (chest(it) - eye.pos).normalized()) }
        floorHint?.let { fh -> if (abs(fh - floor) > .05f) { val d = fh - floor; floor = fh; for (k in covers.indices) covers[k] = Cover(covers[k].p + Vec3(0f, d, 0f), covers[k].s, covers[k].yaw, covers[k].c); for (fo in foes) fo.p = fo.p + Vec3(0f, d, 0f) } }
        var fire = c.press || c.act && gap < -.05f || i.pointers.any { it.hand == null && it.pressed }
        for (p in i.pointers) if (p.hand == null && p.pressed) { val sp = spot(i.view, p.ray.at(1f)) ?: continue
            if (sp.second < -.62f && sp.first < -.45f) { switchGun(); fire = false } else if (sp.second < -.62f && sp.first > .45f) { throwNade(); fire = false } else if (sp.second < -.62f && abs(sp.first) < .2f) { reload(); fire = false } }
        if (reloading > 0f) { reloading -= dt; if (reloading <= 0f) ammo[gun.ordinal] = gun.mag; fire = false }
        if (fire && gap <= 0f && ammo[gun.ordinal] <= 0) { play(Sound.EMPTY); reload(); fire = false }
        if (pvp) { frozen = max(0f, frozen - dt); tagT -= dt; if (fire && gap <= 0f && frozen <= 0f) { ammo[gun.ordinal]--; pvpShoot() }
            val mine = if (team(me) == 0) scoreA else scoreB; val their = if (team(me) == 0) scoreB else scoreA
            goal = if (frozen > 0) "Muzlatildingiz: %.1f s — panaga yashiring".format(frozen) else "Jamoangiz $mine : $their · energiya $energy/3 · $WIN_TAGS ga birinchi"
            return }
        if (fire && gap <= 0f) { ammo[gun.ordinal]--; repeat(gun.pellets) { k -> shoot(if (k == 0 && gun.pellets == 1) ray else Ray(ray.from, (ray.dir + Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() - .5f, rnd.nextFloat() - .5f) * (gun.spread * 2)).normalized()), k == 0) } }
        if (ammo[gun.ordinal] <= 0 && reloading <= 0f) reload()
        // Granatalar
        for (n in nades) { n.v = n.v + Vec3(0f, -9.8f, 0f) * dt; n.p = n.p + n.v * dt; n.t -= dt; if (n.p.y < floor + .06f) { n.p = Vec3(n.p.x, floor + .06f, n.p.z); n.v = Vec3(n.v.x * .5f, -n.v.y * .35f, n.v.z * .5f) }; if (n.t <= 0f) explode(n.p) }
        nades.removeAll { it.t <= 0f }; boom = boom?.let { (p, t) -> if (t - dt > 0) p to t - dt else null }
        // Raqiblar
        spawnIn -= dt
        if (spawned < total && spawnIn <= 0 && foes.count { it.mode != Mode.DIE } < 2 + min(stage, 2)) { spawn(h); spawnIn = 2.6f - stage * .3f }
        for (f in foes) step(f, dt)
        foes.removeAll { it.mode == Mode.DIE && it.t > 3.2f }
        for (b in bolts) { b.p += b.v * dt; b.t -= dt; if ((b.p - eye.pos).length() < .32f) { b.t = 0f; damage(10f + stage * 2f) } else if (b.p.y < floor) b.t = 0f }
        bolts.removeAll { it.t <= 0 }
        for (s in sparks) s.t -= dt; sparks.removeAll { it.t <= 0 }
        goal = "Raqib $kills / $total · jon ${hp.toInt()}" + if (!tracking) " · qo‘lni chetga — burilish" else " · yuring, egiling, chap bering"
        if (kills >= total) win(200 + hp.toInt() * 2 + left.toInt())
    }
    override fun timeUp() { if (pvp) { val mine = if (team(me) == 0) scoreA else scoreB; val their = if (team(me) == 0) scoreB else scoreA; if (mine > their) win(200) else lose(); return }; if (kills >= total) win(200) else lose() }
    private fun angle(a: Vec3, b: Vec3) = kotlin.math.acos(a.dot(b.normalized()).coerceIn(-1f, 1f))
    private fun chest(f: Foe) = f.p + Vec3(0f, if (f.boss) 1.6f else 1.15f, 0f)

    private fun spawn(h: Vec3) {
        // Har tomondan: ba'zan to'g'ri orqangizdan — atrofga qarash muhim.
        val look = atan2(-(eye.rot.rotate(Vec3(0f, 0f, -1f))).x, -(eye.rot.rotate(Vec3(0f, 0f, -1f))).z)
        val a = if (rnd.nextFloat() < .35f) look + PI.toFloat() + (rnd.nextFloat() - .5f) else rnd.nextFloat() * 2 * PI.toFloat()
        val d = 6.5f + rnd.nextFloat() * 2.5f; val boss = stage == 4 && spawned == total - 1
        val kind = if (boss || stage > 0 && rnd.nextFloat() < .25f + stage * .08f) WARRIOR else ROGUE
        foes += Foe(kind, Vec3(h.x - sin(a) * d, floor, h.z - cos(a) * d), (if (kind == WARRIOR) 70f else 45f) * (1 + stage * .15f) * (if (boss) 3.5f else 1f), boss); spawned++
        play(Sound.WHOOSH)
    }

    private fun step(f: Foe, dt: Float) {
        f.t += dt; f.anim += dt; f.flash = max(0f, f.flash - dt * 4)
        val to = Vec3(eye.pos.x - f.p.x, 0f, eye.pos.z - f.p.z); val dist = hypot(to.x, to.z); val face = atan2(to.x, to.z)
        f.yaw += angleDelta(f.yaw, face) * min(1f, dt * 6)
        when (f.mode) {
            Mode.SPAWN -> if (f.t > .9f) { f.mode = Mode.MOVE; f.t = 0f }
            Mode.MOVE -> {
                val range = if (f.kind == ROGUE) 4.2f else 1.05f
                if (dist > range) { val sp = (if (f.kind == ROGUE) .9f else 2.1f + stage * .15f) * (if (f.boss) .8f else 1f); val dir = to * (1f / dist); f.p = f.p + (dir * sp + Vec3(dir.z, 0f, -dir.x) * f.strafe) * dt }
                else { f.cool -= dt; if (f.kind == ROGUE && f.cool > .8f && f.strafe == 0f && rnd.nextFloat() < dt * .4f) f.strafe = if (rnd.nextBoolean()) 1.2f else -1.2f
                    if (f.strafe != 0f) { val dir = to * (1f / max(dist, .1f)); f.p = f.p + Vec3(dir.z, 0f, -dir.x) * f.strafe * dt; if (rnd.nextFloat() < dt * .8f) f.strafe = 0f }
                    if (f.cool <= 0f) { f.mode = Mode.ATTACK; f.t = 0f; f.anim = 0f; f.strafe = 0f } }
            }
            Mode.ATTACK -> {
                val hitAt = if (f.kind == ROGUE) .55f else .35f
                if (f.t - dt < hitAt && f.t >= hitAt) {
                    if (f.kind == ROGUE) { val from = f.p + Vec3(sin(f.yaw) * .35f, 1.35f, cos(f.yaw) * .35f); val v = (eye.pos - from).normalized() * (4.2f + stage * .6f); bolts += Bolt(from, v, 4f); play(Sound.TURN) }
                    else if (dist < 1.4f) damage(10f + stage * 2.5f)
                }
                if (f.t > clipLen(f)) { f.mode = Mode.MOVE; f.t = 0f; f.cool = (if (f.kind == ROGUE) 2.4f else 1.1f) + rnd.nextFloat() * 1.2f - stage * .15f }
            }
            Mode.HIT -> if (f.t > .38f) { f.mode = Mode.MOVE; f.t = 0f }
            Mode.DIE -> {}
        }
        // Pana qutilar ichidan o'tmaydi.
        for (cv in covers) { val d = Vec3(f.p.x - cv.p.x, 0f, f.p.z - cv.p.z); val r = max(cv.s.x, cv.s.z) * .6f + .3f; val l = hypot(d.x, d.z); if (l < r && l > 1e-3f) f.p = Vec3(cv.p.x + d.x / l * r, f.p.y, cv.p.z + d.z / l * r) }
    }
    private fun clipLen(f: Foe): Float { val k = lib()?.kinds?.get(f.kind)?.clips?.get(f.clip) ?: return 1f; return k.second / Army.FPS }

    private fun shoot(ray: Ray, first: Boolean = true) {
        if (first) { gap = gun.rate; muzzle = 1f; play(gun.sound) }
        var best: Foe? = null; var bt = 40f; var head = false
        for (f in foes) { if (f.mode == Mode.DIE || f.mode == Mode.SPAWN) continue
            val tall = if (f.boss) 2.6f else 1.8f; val r = if (f.boss) .55f else .36f
            // Tik silindrga nur: yerdan boshgacha.
            val o = ray.from - f.p; val a = ray.dir.x * ray.dir.x + ray.dir.z * ray.dir.z; if (a < 1e-6f) continue
            val bq = 2 * (o.x * ray.dir.x + o.z * ray.dir.z); val cq = o.x * o.x + o.z * o.z - r * r; val disc = bq * bq - 4 * a * cq; if (disc < 0) continue
            val t = (-bq - kotlin.math.sqrt(disc)) / (2 * a); if (t <= 0 || t > bt) continue; val y = ray.at(t).y - f.p.y; if (y < 0 || y > tall) continue
            if (covers.any { cv -> hitBox(ray, cv)?.let { it < t } == true }) continue
            best = f; bt = t; head = y > tall * .82f }
        val end = if (best != null) ray.at(bt) else covers.mapNotNull { hitBox(ray, it) }.minOrNull()?.let { ray.at(it) } ?: ray.at(25f)
        tracer = (eye.apply(Vec3(.08f, -.095f, -.47f))) to end; tracerT = .06f
        repeat(5) { sparks += Spark(end, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() * .8f, rnd.nextFloat() - .5f) * 2.4f, .35f, if (best != null) CYAN else GOLD) }
        val f = best ?: return
        val far = (bt / 12f).coerceIn(0f, .6f) * (if (gun == Gun.SHOTGUN) 1f else 0f); f.hp -= (if (head) gun.head else gun.body) * (1f - far); f.flash = 1f; play(Sound.HIT)
        if (f.hp <= 0) { f.mode = Mode.DIE; f.t = 0f; f.anim = 0f; kills++; add((if (head) 40 else 25) + if (f.boss) 300 else 0); play(Sound.CRASH) }
        else if (f.mode != Mode.ATTACK || f.kind == WARRIOR) { if (!f.boss) { f.mode = Mode.HIT; f.t = 0f; f.anim = 0f }; play(Sound.PIN) }
    }
    private fun hitBox(r: Ray, c: Cover): Float? {
        // Burilgan qutini nurning qutiga nisbatan koordinatasida tekshirish.
        val q = axisY(-c.yaw); val o = q.rotate(r.from - (c.p + Vec3(0f, c.s.y / 2, 0f))); val d = q.rotate(r.dir); var t0 = 0f; var t1 = 40f
        val half = floatArrayOf(c.s.x / 2, c.s.y / 2, c.s.z / 2); val oo = floatArrayOf(o.x, o.y, o.z); val dd = floatArrayOf(d.x, d.y, d.z)
        for (k in 0..2) { if (abs(dd[k]) < 1e-6f) { if (abs(oo[k]) > half[k]) return null; continue }; var a = (-half[k] - oo[k]) / dd[k]; var b = (half[k] - oo[k]) / dd[k]; if (a > b) { val s = a; a = b; b = s }; t0 = max(t0, a); t1 = min(t1, b); if (t0 > t1) return null }
        return t0
    }
    private fun explode(p: Vec3) {
        boom = p to .6f; play(Sound.BOOM)
        repeat(26) { sparks += Spark(p, Vec3(rnd.nextFloat() - .5f, rnd.nextFloat() * .9f, rnd.nextFloat() - .5f) * 7f, .35f, if (it % 3 == 0) GOLD else ORANGE) }
        for (f in foes) { if (f.mode == Mode.DIE) continue; val d = (f.p + Vec3(0f, .9f, 0f) - p).length(); if (d > 3f) continue
            f.hp -= 140f * (1f - d / 3f) + 20f; f.flash = 1f; if (f.hp <= 0) { f.mode = Mode.DIE; f.t = 0f; f.anim = 0f; kills++; add(35) } else if (!f.boss) { f.mode = Mode.HIT; f.t = 0f; f.anim = 0f } }
        if ((eye.pos - p).length() < 2.2f) damage(25f)
    }
    private fun damage(d: Float) { if (state != State.PLAY) return; hp -= d; hurt = 1f; calm = 0f; play(Sound.HIT); if (hp <= 0) { hp = 0f; lose() } }

    override fun pilot(v: View3): Pilot? {
        val f = foes.filter { it.mode != Mode.DIE && it.mode != Mode.SPAWN }.minByOrNull { (it.p - eye.pos).length() } ?: return Pilot(0f, 0f)
        val local = eye.rot.inverse().rotate(chest(f) - eye.pos)
        if (local.z > -.2f || abs(local.x / local.z) > .7f) return Pilot(if (local.x > 0) 1f else -1f, 0f) // orqada — burilish
        val p = spot(v, chest(f)) ?: return Pilot(0f, 0f); return Pilot(p.first, p.second, time % .3f < .15f)
    }

    override fun paint(i: GameInput) {
        val lib = lib(); val h = home ?: return
        // Pol halqasi: o'yin maydoni chegarasi
        for (k in 0 until 36) { val a = k / 36f * 2 * PI.toFloat(); box(Vec3(h.x + sin(a) * 6f, floor + .01f, h.z - cos(a) * 6f), Vec3(.35f, .01f, .05f), CYAN, axisY(-a), glow = 1.2f) }
        for (cv in covers) { put(Kit.SOFT, cv.p + Vec3(0f, cv.s.y / 2, 0f), cv.c, cv.s, axisY(cv.yaw), rough = .85f); box(cv.p + Vec3(0f, cv.s.y + .005f, 0f), Vec3(cv.s.x * .9f, .01f, cv.s.z * .9f), floatArrayOf(cv.c[0] * 1.3f, cv.c[1] * 1.3f, cv.c[2] * 1.3f, 1f), axisY(cv.yaw), rough = .9f) }
        for (f in foes) {
            val k = lib?.kinds?.get(f.kind); val clip = k?.clips?.get(f.clip)
            val sink = if (f.mode == Mode.DIE) max(0f, f.t - 2.2f) * .9f else if (f.mode == Mode.SPAWN) (1f - f.t / .9f).coerceAtLeast(0f) * 1.9f else 0f
            val at = f.p - Vec3(0f, sink, 0f); val s = if (f.boss) 1.45f else 1f
            if (clip != null) { val n = clip.second; val fr = if (f.mode == Mode.DIE || f.mode == Mode.ATTACK || f.mode == Mode.HIT) min(n - 1, (f.anim * Army.FPS).toInt()) else ((f.anim * Army.FPS).toInt() % n)
                put(clip.first + fr, at, rgb(1f + f.flash, 1f + f.flash * .2f, 1f + f.flash * .2f), Vec3(s, s, s), axisY(f.yaw), rough = .7f, glow = if (f.mode == Mode.SPAWN) .8f else f.flash * .6f) }
            else person(at, PI.toFloat() - f.yaw, Look(WHITE, DARK, DARK, DARK), Act.RUN, f.anim)
            if (f.mode == Mode.SPAWN) put(Kit.RING, f.p + Vec3(0f, .02f, 0f), PURPLE, Vec3(1.4f, 1.4f, .5f), FLAT, glow = 3f)
            if (f.boss && f.mode != Mode.DIE) bar(f.p + Vec3(0f, 2.9f, 0f), 1.2f, .08f, f.hp / f.hp0, RED, facing(f.p + Vec3(0f, 2.9f, 0f)))
            if (f.mode == Mode.ATTACK && f.kind == ROGUE && f.t < .6f) ball(f.p + Vec3(sin(f.yaw) * .35f, 1.35f, cos(f.yaw) * .35f), .10f + f.t * .2f, PINK, glow = 4f)
        }
        for (b in bolts) { ball(b.p, .13f, PINK, glow = 5f); limb(b.p, b.p - b.v.normalized() * .35f, .03f, PINK, glow = 4f) }
        for (n in nades) { ball(n.p, .045f, rgb(.2f, .28f, .15f), .3f, .6f); if ((n.t * 8).toInt() % 2 == 0) ball(n.p + Vec3(0f, .05f, 0f), .015f, RED, glow = 5f) }
        boom?.let { (p, t) -> ball(p, 3.2f * (1f - t / .6f) + .3f, ORANGE, glow = 4f * t / .6f); put(Kit.RING, Vec3(p.x, floor + .03f, p.z), GOLD, Vec3(6f, 6f, 1f) * (1f - t / .6f), FLAT, glow = 3f) }
        for (s in sparks) { val u = .35f - s.t; ball(s.p + s.v * u + Vec3(0f, -3f * u * u, 0f), .03f, s.c, glow = 3f) }
        tracer?.let { (a, b) -> if (tracerT > 0) limb(a, b, .006f, CYAN, glow = 6f) }
        if (pvp && System.currentTimeMillis() - seenAt < 400) for (sn in seen) { val v = victim(sn.code); val friend = v != null && team(v) == team(me); val col = if (v == null) GOLD else if (friend) BLUE else RED
            val corners = listOf(sn.x0 to sn.y0, sn.x1 to sn.y0, sn.x1 to sn.y1, sn.x0 to sn.y1).map { (x, y) -> i.view.ray(x * i.view.width, y * i.view.height).at(1f) }
            for (k in 0..3) limb(corners[k], corners[(k + 1) % 4], .004f, col, glow = 4f)
            val rd = v?.let { rivals[it]?.data?.split(',') }; if (rd != null) text((if (friend) "Sherik" else "Raqib") + " ⚡" + rd.getOrElse(1) { "?" } + if (rd.getOrNull(2) == "1") " ❄" else "", (corners[0] + corners[1]) * .5f + eye.rot.rotate(Vec3(0f, .03f, 0f)), .014f, col, eye.rot, 1.2f) }
        if (pvp && frozen > 0) box(eye.apply(Vec3(0f, 0f, -.35f)), Vec3(.6f, 1.1f, .001f), rgb(.3f, .6f, 1f), eye.rot, glow = .25f)
        // Qurol va nishon belgisi: kameraga bog'langan.
        val e = eye; val q = e.rot
        draw(Kit.GUN, Pose(e.apply(Vec3(.085f, -.105f + muzzle * .004f, -.36f + muzzle * .015f)), q * axisY(.06f)), rgb(.12f, .13f, .15f), .75f, .3f, 0f, Vec3(.5f, .5f, .5f))
        if (muzzle > .4f) ball(e.apply(Vec3(.08f, -.095f, -.47f)), .022f, GOLD, glow = 7f)
        val hot = aimed != null; val cross = e.pos + aimDir
        for (a in 0..3) { val u = a * PI.toFloat() / 2; box(cross + q.rotate(Vec3(cos(u) * .022f, sin(u) * .022f, 0f)), Vec3(if (a % 2 == 0) .018f else .003f, if (a % 2 == 0) .003f else .018f, .001f), if (hot) RED else GREEN, q, glow = 4f) }
        // Ko'rinmayotgan raqiblar: ekran chetidagi strelka.
        for (f in foes) { if (f.mode == Mode.DIE) continue; val l = q.inverse().rotate(chest(f) - e.pos); if (l.z < 0 && abs(l.x / l.z) < .45f && abs(l.y / l.z) < .7f) continue
            val dir = Vec3(l.x, l.y * .3f, 0f).normalized(Vec3(1f, 0f, 0f)); box(e.apply(Vec3(dir.x * .17f, dir.y * .17f - .02f, -.6f)), Vec3(.022f, .022f, .002f), if (f.kind == WARRIOR) ORANGE else PINK, q * axisZ(atan2(dir.y, dir.x)), glow = 4f) }
        // Jon va hisob
        bar(e.apply(Vec3(0f, -.22f, -.7f)), .09f, .006f, hp / 100f, if (hp > 35) GREEN else RED, q)
        text(if (pvp) "" else "$kills / $total", e.apply(Vec3(0f, .22f, -.7f)), .016f, INKW, q, .9f)
        // Qurol paneli: pastki chap — almashtirish, o'rta — qayta o'qlash, o'ng — granata.
        val am = ammo[gun.ordinal]
        text(if (reloading > 0f) "O‘qlanmoqda…" else "${gun.title}  $am/${gun.mag}", e.apply(Vec3(-.15f, -.26f, -.7f)), .013f, if (am <= gun.mag / 4) ORANGE else INKW, q, .8f)
        text("O‘qlash", e.apply(Vec3(0f, -.26f, -.7f)), .011f, INKW, q, .6f)
        if (!pvp) text("Granata $grenades", e.apply(Vec3(.15f, -.26f, -.7f)), .015f, if (grenades > 0) GOLD else DARK, q, .8f)
        if (gun == Gun.SNIPER && tracking) for (k in 0 until 24) { val u = k / 24f * 2 * PI.toFloat(); box(e.apply(Vec3(cos(u) * .08f, sin(u) * .08f, -.7f)), Vec3(.022f, .002f, .001f), DARK, q * axisZ(u + PI.toFloat() / 2), glow = 0f) }
        if (hurt > 0) for (s in intArrayOf(-1, 1)) box(e.apply(Vec3(s * .19f, 0f, -.4f)), Vec3(.02f, .5f, .001f), RED, q, glow = hurt * 3)
    }

    companion object {
        const val WIN_TAGS = 10
        const val ROGUE = "Skeleton_Rogue"; const val WARRIOR = "Skeleton_Warrior"; const val EYE = 1.4f
        /** Ilova o'rnatadi: model fayllarini o'qish (assets). */
        @Volatile var loader: ((String) -> ByteArray)? = null
    }
}

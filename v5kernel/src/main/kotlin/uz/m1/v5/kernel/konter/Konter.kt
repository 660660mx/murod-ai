package uz.m1.v5.kernel.konter

import uz.m1.v5.kernel.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class Actor(val id: String, var name: String, val team: Team, val bot: Boolean) {
    var x = 0f; var z = 0f; var yaw = 0f
    var eye = 1.55f
    var crouch = false
    var hp = 100; var armor = 0; var alive = true
    var money = 800
    var primary: Gun? = null
    var current = Gun.PISTOL
    val mag = IntArray(Gun.entries.size)
    val reserve = IntArray(Gun.entries.size)
    var reloadUntil = 0f
    var nextShot = 0f
    var grenades = 0
    var hasBomb = false
    var kit = false
    var kills = 0; var deaths = 0; var damageDealt = 0; var headshots = 0
    var marker: Marker? = null
    /** Shu telefonda boshqarilmaydi (tarmoqdagi odam). */
    var remote = false
    /** Bomba qo'yish/zararsizlantirish tugmasi bosib turilibdi (tarmoqdagi o'yinchi uchun). */
    var holding = false
    var speed = 0f
    internal var recoil = 0f
    /** Oxirgi o'q vaqti (o'yin soati): renderda olov va qaytish (tepki) animatsiyasi uchun. */
    var lastShotAt = -10f; internal set
    /** O'lgan vaqt (yiqilish animatsiyasi) va qayta tug'ilish vaqti (jamoaviy jang, omon qolish). */
    var diedAt = -10f; internal set
    var respawnAt = -1f; internal set
    var protectUntil = 0f; internal set
    internal val brain = BotBrain()

    val headY get() = if (crouch) 1.0f else 1.62f
    val bodyTop get() = if (crouch) 0.85f else 1.45f
    fun ammo() = mag[current.ordinal]
    fun reloading(t: Float) = t < reloadUntil
    fun give(g: Gun) { mag[g.ordinal] = g.mag; reserve[g.ordinal] = g.reserve }
}

sealed class KEvent {
    data class Shot(val shooter: String, val gun: Gun, val x: Float, val z: Float, val endX: Float, val endY: Float, val endZ: Float) : KEvent()
    data class Damage(val victim: String, val attacker: String, val amount: Int, val head: Boolean, val fromX: Float, val fromZ: Float) : KEvent()
    data class Kill(val killer: String, val victim: String, val gun: String, val head: Boolean) : KEvent()
    data class Explosion(val x: Float, val z: Float, val big: Boolean) : KEvent()
    data class Message(val text: String) : KEvent()
    data class RoundEnd(val winner: Team, val reason: String) : KEvent()
    data class MatchEnd(val winner: Team) : KEvent()
    object RoundStart : KEvent()
    object BombPlanted : KEvent()
    object BombBeep : KEvent()
    object Reload : KEvent()
}

class Grenade(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val owner: String, var fuse: Float = 1.6f)

/** O'yin rejimlari. */
enum class KMode(val label: String, val about: String) {
    BOMB("Bomba", "Raundlar: hujumchilar bombani qo'yadi, himoyachilar to'xtatadi. Pul va xarid."),
    TDM("Jamoaviy jang", "O'lganlar 3 s da qayta tug'iladi. 25 ta o'ldirgan jamoa yutadi."),
    SURVIVAL("Omon qolish", "Dushmanlar to'lqin-to'lqin bostirib keladi, har to'lqin kuchliroq. Qancha chidaysiz?"),
}

/**
 * Konter kamera o'yini (R-401): bomba rejimi, jamoaviy jang, omon qolish; iqtisod, qurollar, granata, botlar.
 * [authority] — hakam telefon (bot va zararni shu hisoblaydi); qolganlar holatni [applySnapshot] bilan oladi.
 *
 * Botlar: ko'radi (ko'rish burchagi, to'siqlar), eshitadi (o'q 30 m, yugurish 7 m), jamoasiga xabar beradi
 * (dushman qayerda ko'rilganini), panaga yashirinadi, o'qlaganda chekinadi, granata otadi, tiqilib qolsa yo'lni almashtiradi.
 */
class KonterGame(
    val map: MapDef = MapDef.YARD,
    val botLevel: Int = 2,
    val roundsToWin: Int = 8,
    val authority: Boolean = true,
    private val rnd: Random = Random.Default,
    val mode: KMode = KMode.BOMB,
) {
    enum class Phase { WAIT, BUY, LIVE, POST, OVER }

    val actors = LinkedHashMap<String, Actor>()
    val grenades = ArrayList<Grenade>()
    val events = ArrayList<KEvent>()
    val nav = NavGrid(map)

    var t = 0f; private set
    var phase = Phase.WAIT; private set
    var phaseLeft = 0f; private set
    var round = 0; private set
    var scoreT = 0; var scoreCT = 0
    var homeTeam = Team.CT
    var bombPlanted = false; private set
    var bombX = 0f; var bombZ = 0f
    var bombLeft = 0f; private set
    var plantProgress = 0f; private set
    var defuseProgress = 0f; private set
    private var lossStreak = mutableMapOf(Team.T to 0, Team.CT to 0)
    private var targetSite = 0
    private var beepAcc = 0f
    /** Jamoaviy jangda g'alaba uchun o'ldirishlar soni; omon qolishda hozirgi to'lqin ([round]). */
    var killsToWin = 25
    var matchLeft = 0f; private set
    private var waveToSpawn = 0
    private var restLeft = 0f
    private val callouts = ArrayList<Callout>()
    private class Callout(val at: Float, val team: Team, val x: Float, val z: Float)
    /** Statistika (sinovlar uchun): botning tiqilib qolib yo'l almashtirgan marta. */
    var unstuckCount = 0; private set

    companion object {
        const val BUY_S = 12f
        const val ROUND_S = 105f
        const val POST_S = 5f
        const val BOMB_S = 40f
        const val PLANT_S = 3.2f
        const val DEFUSE_S = 7f
        const val DEFUSE_KIT_S = 4f
        const val GRENADE_R = 5f
        const val BOMB_R = 9f
        const val MAX_MONEY = 16000
        val BOT_NAMES = listOf("Alpomish", "Barchin", "Jaloliddin", "To'maris", "Shiroq", "Bobur", "Nodira", "Spitamen", "Temur", "Zulfiya")
    }

    fun add(a: Actor): Actor { actors[a.id] = a; return a }

    /** Jamoalarni botlar bilan [perTeam] gacha to'ldiradi. */
    fun fillBots(perTeam: Int) {
        var n = 0
        for (team in Team.entries) {
            while (actors.values.count { it.team == team } < perTeam) {
                val name = BOT_NAMES[n % BOT_NAMES.size]
                add(Actor("bot$n", name, team, true))
                n++
            }
        }
    }

    fun startMatch() {
        scoreT = 0; scoreCT = 0; round = 0
        actors.values.forEach { it.money = 800; it.kills = 0; it.deaths = 0; it.damageDealt = 0; it.headshots = 0; it.primary = null; it.armor = 0 }
        when (mode) {
            KMode.BOMB -> startRound()
            KMode.TDM -> {
                matchLeft = 6 * 60f
                for (a in actors.values) { a.money = 0; respawn(a, protect = false) }
                phase = Phase.BUY; phaseLeft = 5f
                events += KEvent.RoundStart
            }
            KMode.SURVIVAL -> {
                // Hamma odam va ittifoqchi botlar himoyachi; dushmanlar to'lqin bilan keladi.
                actors.values.removeAll { it.bot && it.team != homeTeam }
                for (a in actors.values) respawn(a, protect = false)
                phase = Phase.BUY; phaseLeft = 6f
                startWave(1)
                events += KEvent.RoundStart
            }
        }
    }

    /** Qayta tug'ilish: o'z tomonidagi spawn'da, to'liq jon, qurol va o'q bilan. */
    private fun respawn(a: Actor, protect: Boolean = true) {
        val list = spawnsFor(a.team)
        val free = list.filter { (x, z) -> actors.values.none { it !== a && it.alive && hypot(it.x - x, it.z - z) < 0.8f } }
        val (sx, sz) = (free.ifEmpty { list })[rnd.nextInt((free.ifEmpty { list }).size)]
        a.x = sx; a.z = sz
        a.alive = true; a.hp = 100; a.armor = 100; a.crouch = false; a.respawnAt = -1f
        a.yaw = if (a.team == homeTeam) 0f else PI.toFloat()
        if (a.primary == null) a.primary = if (a.bot) (if (rnd.nextFloat() < 0.65f) Gun.RIFLE else Gun.SMG) else Gun.RIFLE
        a.give(Gun.PISTOL); a.primary?.let { a.give(it) }
        a.current = a.primary ?: Gun.PISTOL
        a.reloadUntil = 0f; a.hasBomb = false
        if (a.bot) a.grenades = 1
        a.protectUntil = if (protect) t + 1.5f else 0f
        a.brain.reset()
    }

    private fun startWave(n: Int) {
        round = n
        waveToSpawn = 2 + n + n / 2
        restLeft = 0f
        events += KEvent.Message("$n-to'lqin: $waveToSpawn ta dushman")
    }

    private val enemyTeam get() = homeTeam.other
    private var enemySeq = 0

    /** Omon qolish: dushmanni uzoq tomondagi eshiklardan birida paydo qiladi (bir vaqtda 8 tagacha). */
    private fun spawnEnemy() {
        val dead = actors.values.firstOrNull { it.bot && it.team == enemyTeam && !it.alive && t - it.diedAt > 1.5f }
        val a = dead ?: add(Actor("e${enemySeq++}", BOT_NAMES[(enemySeq + 3) % BOT_NAMES.size], enemyTeam, true))
        a.primary = when {
            round <= 2 -> if (rnd.nextFloat() < 0.6f) null else Gun.SMG
            round <= 5 -> if (rnd.nextFloat() < 0.5f) Gun.SMG else Gun.RIFLE
            else -> if (rnd.nextFloat() < 0.15f) Gun.SNIPER else Gun.RIFLE
        }
        respawn(a, protect = false)
        a.armor = if (round >= 4) 100 else 0
        a.grenades = if (round >= 3 && rnd.nextFloat() < 0.4f) 1 else 0
        waveToSpawn--
    }

    /** Jamoa bo'yicha alohida bot darajasi (masalan ittifoqchilar kuchli, dushmanlar oson). */
    val teamLevel = HashMap<Team, Int>()

    /** Omon qolishda bot darajasi to'lqin bilan o'sadi. */
    private fun levelOf(b: Actor): Int = when {
        mode == KMode.SURVIVAL && b.team == enemyTeam -> (1 + (round - 1) / 3).coerceIn(1, 3)
        else -> (teamLevel[b.team] ?: botLevel).coerceIn(1, 3)
    }

    private fun spawnsFor(team: Team) = if (team == homeTeam) map.homeSpawns else map.farSpawns

    fun startRound() {
        round++
        phase = Phase.BUY; phaseLeft = BUY_S
        bombPlanted = false; plantProgress = 0f; defuseProgress = 0f
        grenades.clear()
        targetSite = rnd.nextInt(map.sites.size)
        for (team in Team.entries) {
            val list = actors.values.filter { it.team == team }
            list.forEachIndexed { i, a ->
                val (sx, sz) = spawnsFor(team)[i % spawnsFor(team).size]
                // Har raund hamma o'z spawn'ida: odamning telefoni shu nuqtaga qayta bog'lanadi (Anchor).
                a.x = sx; a.z = sz
                if (!a.alive) a.primary = null
                a.alive = true; a.hp = 100; a.crouch = false
                a.yaw = if (team == homeTeam) 0f else PI.toFloat()
                a.give(Gun.PISTOL); a.primary?.let { a.give(it) }
                a.current = a.primary ?: Gun.PISTOL
                a.reloadUntil = 0f; a.hasBomb = false
                a.brain.reset()
            }
            if (team == Team.T && list.isNotEmpty()) list[rnd.nextInt(list.size)].hasBomb = true
        }
        actors.values.filter { it.bot }.forEach { botBuy(it) }
        events += KEvent.RoundStart
    }

    // ---------- Asosiy sikl ----------

    fun update(dt: Float) {
        t += dt
        if (!authority) { updateClient(dt); return }
        when (phase) {
            Phase.WAIT, Phase.OVER -> return
            Phase.BUY -> { phaseLeft -= dt; if (phaseLeft <= 0) { phase = Phase.LIVE; phaseLeft = ROUND_S } }
            Phase.LIVE -> {
                phaseLeft -= dt
                deliverCallouts()
                for (a in actors.values.toList()) if (a.bot && a.alive) botThink(a, dt)
                updateGrenades(dt)
                when (mode) {
                    KMode.BOMB -> {
                        for (a in actors.values) if (a.remote && a.holding && a.alive) { if (a.team == Team.T) plant(a.id, dt) else defuse(a.id, dt) }
                        updateBomb(dt)
                        checkRoundEnd()
                    }
                    KMode.TDM -> updateTdm(dt)
                    KMode.SURVIVAL -> updateSurvival(dt)
                }
            }
            Phase.POST -> { phaseLeft -= dt; updateGrenades(dt); if (phaseLeft <= 0) startRound() }
        }
    }

    private fun updateTdm(dt: Float) {
        matchLeft -= dt
        phaseLeft = matchLeft
        for (a in actors.values) if (!a.alive && a.respawnAt in 0f..t) respawn(a)
        if (scoreT >= killsToWin || scoreCT >= killsToWin || matchLeft <= 0) {
            phase = Phase.OVER
            events += KEvent.MatchEnd(if (scoreT > scoreCT) Team.T else Team.CT)
        }
    }

    private fun updateSurvival(dt: Float) {
        val humansAlive = actors.values.any { !it.bot && it.team == homeTeam && it.alive }
        if (!humansAlive && actors.values.any { !it.bot && it.team == homeTeam }) {
            phase = Phase.OVER
            events += KEvent.Message("Siz ${round - 1} ta to'lqinga chidadingiz")
            events += KEvent.MatchEnd(enemyTeam)
            return
        }
        val alive = actors.values.count { it.team == enemyTeam && it.alive }
        if (waveToSpawn > 0 && alive < 8) { spawnTimer -= dt; if (spawnTimer <= 0) { spawnEnemy(); spawnTimer = 1.2f } }
        if (waveToSpawn == 0 && alive == 0) {
            if (restLeft <= 0f) {
                restLeft = 6f
                scoreCT = round
                events += KEvent.Message("${round}-to'lqin yengildi! 6 s dam")
                // Dam: o'lgan ittifoqchilar qaytadi, o'q to'ldiriladi.
                for (a in actors.values) if (a.team == homeTeam) { if (!a.alive) respawn(a) else { a.give(Gun.PISTOL); a.primary?.let { a.give(it) }; a.hp = 100 } }
            } else {
                restLeft -= dt
                if (restLeft <= 0f) { restLeft = 0f; startWave(round + 1) }
            }
        }
        phaseLeft = restLeft
    }
    private var spawnTimer = 0f

    private fun deliverCallouts() {
        if (callouts.isEmpty()) return
        val it = callouts.iterator()
        while (it.hasNext()) {
            val c = it.next()
            if (t < c.at) continue
            it.remove()
            for (b in actors.values) if (b.bot && b.alive && b.team == c.team && b.brain.target == null && t - b.brain.lastSeenAt > 1f) {
                b.brain.lastSeenX = c.x; b.brain.lastSeenZ = c.z; b.brain.lastSeenAt = t - 0.5f
            }
        }
    }

    /** Eshitish: o'q ovozi 30 m, yugurish 7 m — dushman botlar o'sha joyni bilib oladi. */
    private fun heard(src: Actor, radius: Float) {
        for (b in actors.values) {
            if (!b.bot || !b.alive || b.team == src.team || b.brain.target != null) continue
            if (hypot(b.x - src.x, b.z - src.z) > radius) continue
            b.brain.lastSeenX = src.x + (rnd.nextFloat() - 0.5f) * 1.5f
            b.brain.lastSeenZ = src.z + (rnd.nextFloat() - 0.5f) * 1.5f
            b.brain.lastSeenAt = t
        }
    }

    private fun updateClient(dt: Float) {
        if (phase == Phase.BUY || phase == Phase.LIVE || phase == Phase.POST) phaseLeft = (phaseLeft - dt).coerceAtLeast(0f)
        if (bombPlanted) bombLeft = (bombLeft - dt).coerceAtLeast(0f)
        updateGrenades(dt)
    }

    private fun updateBomb(dt: Float) {
        if (!bombPlanted) return
        bombLeft -= dt
        beepAcc += dt
        val period = if (bombLeft > 20) 1f else if (bombLeft > 8) 0.5f else 0.2f
        if (beepAcc >= period) { beepAcc = 0f; events += KEvent.BombBeep }
        if (bombLeft <= 0) {
            bombPlanted = false
            events += KEvent.Explosion(bombX, bombZ, true)
            for (a in actors.values) if (a.alive) {
                val d = hypot(a.x - bombX, a.z - bombZ)
                if (d < BOMB_R) damage(a, ((1 - d / BOMB_R) * 200).toInt(), null, "Bomba", false, bombX, bombZ, ignoreArmor = false)
            }
            endRound(Team.T, "Bomba portladi")
        }
    }

    private fun checkRoundEnd() {
        if (phase != Phase.LIVE) return
        val tAlive = actors.values.any { it.team == Team.T && it.alive }
        val ctAlive = actors.values.any { it.team == Team.CT && it.alive }
        when {
            !ctAlive && actors.values.any { it.team == Team.CT } -> endRound(Team.T, "Himoyachilar yo'q qilindi")
            !tAlive && !bombPlanted && actors.values.any { it.team == Team.T } -> endRound(Team.CT, "Hujumchilar yo'q qilindi")
            phaseLeft <= 0 && !bombPlanted -> endRound(Team.CT, "Vaqt tugadi")
        }
    }

    private fun endRound(winner: Team, reason: String) {
        if (phase != Phase.LIVE) return
        if (winner == Team.T) scoreT++ else scoreCT++
        val loser = winner.other
        val planted = reason == "Bomba portladi" || (bombLeft > 0 && bombPlanted)
        for (a in actors.values) {
            val reward = if (a.team == winner) (if (reason == "Bomba portladi" || reason == "Bomba zararsizlantirildi") 3500 else 3250)
                else 1400 + 500 * min(lossStreak.getValue(loser), 4) + if (a.team == Team.T && planted) 800 else 0
            a.money = min(MAX_MONEY, a.money + reward)
        }
        lossStreak[winner] = 0; lossStreak[loser] = lossStreak.getValue(loser) + 1
        bombPlanted = false
        events += KEvent.RoundEnd(winner, reason)
        if (scoreT >= roundsToWin || scoreCT >= roundsToWin) {
            phase = Phase.OVER; events += KEvent.MatchEnd(if (scoreT > scoreCT) Team.T else Team.CT)
        } else { phase = Phase.POST; phaseLeft = POST_S }
    }

    // ---------- O'yinchi harakatlari ----------

    fun setPose(id: String, x: Float, z: Float, yaw: Float, eye: Float, dt: Float) {
        val a = actors[id] ?: return
        if (!a.alive || phase == Phase.OVER) return
        // To'siqlar ichiga kirib bo'lmaydi — real xonada yursangiz ham virtual yashik "ichida" qolmaysiz.
        var nx = x.coerceIn(map.minX, map.maxX); var nz = z.coerceIn(map.minZ, map.maxZ)
        if (phase == Phase.BUY) { val (sx, sz) = spawnsFor(a.team)[0]; if (hypot(nx - sx, nz - sz) > 3f) { nx = a.x; nz = a.z } }
        if (dt > 0) a.speed = a.speed * 0.8f + 0.2f * hypot(nx - a.x, nz - a.z) / dt
        a.x = nx; a.z = nz; a.yaw = yaw; a.eye = eye
    }

    data class HitResult(val victim: Actor?, val head: Boolean, val dist: Float, val end: Vec3)

    /** Odamning o'qi: kamera markazidan nur. Tarqalish (harakat, ketma-ket otish) qurolga qarab. */
    fun fire(id: String, origin: Vec3, dir: Vec3): HitResult? {
        val a = actors[id] ?: return null
        if (!canShoot(a)) return null
        consumeShot(a)
        val d = spread(a, Geo.norm(dir))
        val hit = trace(origin, d, a, a.current.range, assist = !a.bot)
        events += KEvent.Shot(a.id, a.current, a.x, a.z, hit.end.x, hit.end.y, hit.end.z)
        if (authority && hit.victim != null) applyHit(a, hit.victim, hit.head, hit.dist)
        return hit
    }

    /** Kameradagi haqiqiy odamga tegish (belgi rangi orqali) — hakam zararni beradi. */
    fun hitPerson(shooterId: String, victimId: String, head: Boolean, dist: Float) {
        val a = actors[shooterId] ?: return; val v = actors[victimId] ?: return
        if (authority) applyHit(a, v, head, dist)
    }

    fun canShoot(a: Actor) = a.alive && phase == Phase.LIVE && t >= a.nextShot && !a.reloading(t) && a.ammo() > 0

    private fun consumeShot(a: Actor) {
        a.mag[a.current.ordinal]--
        a.nextShot = t + a.current.interval
        a.recoil = if (t - a.lastShotAt < 0.35f) min(a.recoil + 0.35f, 3.5f) else 0f
        a.lastShotAt = t
        if (authority) heard(a, 30f)
        if (a.ammo() == 0) reload(a.id)
    }

    /** Hozirgi tarqalish burchagi (gradus): nishon belgisi shu kattalikda chiziladi. */
    fun spreadDeg(a: Actor): Float {
        val moving = (a.speed / 2.5f).coerceIn(0f, 1f)
        val recoil = if (t - a.lastShotAt < 0.35f) a.recoil else 0f
        return a.current.spreadDeg + moving * a.current.moveSpreadDeg + recoil
    }

    private fun spread(a: Actor, d: Vec3): Vec3 {
        val deg = spreadDeg(a)
        if (deg <= 0.01f) return d
        val ang = Math.toRadians((rnd.nextFloat() * deg).toDouble()).toFloat()
        val rot = rnd.nextFloat() * 2 * PI.toFloat()
        val up = if (abs(d.y) > 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)
        val right = Geo.norm(cross(d, up)); val u = cross(right, d)
        return Geo.norm(d * cos(ang) + (right * cos(rot) + u * sin(rot)) * sin(ang))
    }

    private fun cross(a: Vec3, b: Vec3) = Vec3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)

    /** Nur nimaga tegadi: eng yaqin to'siq yoki tirik raqib/do'st (o'zidan boshqa). */
    fun trace(o: Vec3, d: Vec3, self: Actor?, range: Float, assist: Boolean = false): HitResult {
        var best = range; var victim: Actor? = null; var head = false
        for (b in map.boxes) { val tt = Geo.rayBox(o, d, b); if (tt in 0f..best) { best = tt; victim = null } }
        for (v in actors.values) {
            if (!v.alive || v === self) continue
            val th = Geo.raySphere(o, d, Vec3(v.x, v.headY, v.z), 0.14f)
            if (th in 0f..best) { best = th; victim = v; head = true; continue }
            // Yordamchi nishon: telefonni burish dag'al, shuning uchun gavda biroz kengroq (0.28 → 0.38 m).
            val r = if (assist) 0.38f else 0.28f
            val tb = Geo.rayCylinder(o, d, v.x, v.z, r, 0f, v.bodyTop)
            if (tb in 0f..best) { best = tb; victim = v; head = false }
        }
        return HitResult(victim, head, best, o + d * best)
    }

    private fun applyHit(a: Actor, v: Actor, head: Boolean, dist: Float) {
        val g = a.current
        val falloff = (1f - (dist / g.range) * 0.35f).coerceIn(0.5f, 1f)
        var dmg = g.damage * falloff * (if (head) g.headMul else 1f)
        val ff = v.team == a.team
        if (ff) dmg *= 0.33f  // o'zimiznikiga zarar kam (CS'dagidek)
        damage(v, dmg.toInt(), a, g.label, head, a.x, a.z, armorPen = g.armorPen)
    }

    private fun damage(v: Actor, amount0: Int, attacker: Actor?, weapon: String, head: Boolean, fx: Float, fz: Float,
                       armorPen: Float = 0.5f, ignoreArmor: Boolean = false) {
        if (!v.alive || amount0 <= 0) return
        if (t < v.protectUntil) return
        var amount = amount0
        if (!ignoreArmor && v.armor > 0) {
            val absorbed = (amount * (1 - armorPen)).toInt()
            val take = min(absorbed, v.armor)
            v.armor -= take; amount -= take
        }
        amount = min(amount, v.hp)
        v.hp -= amount
        attacker?.let { if (it.team != v.team) it.damageDealt += amount }
        events += KEvent.Damage(v.id, attacker?.id ?: "", amount, head, fx, fz)
        v.brain.hurtBy = attacker?.id; v.brain.hurtAt = t
        if (v.hp <= 0) {
            v.alive = false; v.deaths++; v.diedAt = t
            if (mode == KMode.TDM) {
                v.respawnAt = t + 3f
                if (attacker != null && attacker.team != v.team) { if (attacker.team == Team.T) scoreT++ else scoreCT++ }
            }
            if (v.hasBomb) { v.hasBomb = false; actors.values.firstOrNull { it.team == Team.T && it.alive }?.hasBomb = true }
            if (attacker != null && attacker !== v) {
                if (attacker.team != v.team) {
                    attacker.kills++
                    attacker.money = min(MAX_MONEY, attacker.money + (Gun.entries.firstOrNull { it.label == weapon }?.killReward ?: 300))
                    if (head) attacker.headshots++
                } else attacker.kills--
            }
            events += KEvent.Kill(attacker?.id ?: "", v.id, weapon, head)
        }
    }

    fun reload(id: String) {
        val a = actors[id] ?: return
        val g = a.current
        if (a.reloading(t) || a.mag[g.ordinal] >= g.mag || a.reserve[g.ordinal] <= 0) return
        a.reloadUntil = t + g.reloadS
        val need = g.mag - a.mag[g.ordinal]
        val take = min(need, a.reserve[g.ordinal])
        a.reserve[g.ordinal] -= take; a.mag[g.ordinal] += take
        if (!a.bot) events += KEvent.Reload
    }

    fun switchGun(id: String) {
        val a = actors[id] ?: return
        val p = a.primary ?: return
        a.current = if (a.current == Gun.PISTOL) p else Gun.PISTOL
        a.nextShot = t + 0.4f
    }

    enum class Item(val label: String, val price: Int) {
        SMG("Pistolet-pulemyot", Gun.SMG.price), RIFLE("Avtomat", Gun.RIFLE.price), SNIPER("Snayper", Gun.SNIPER.price),
        ARMOR("Zirh", 650), GRENADE("Granata", 300), KIT("Bomba kaliti", 400)
    }

    /** Sotib olish: faqat xarid vaqtida. @return xato matni yoki null. */
    fun buy(id: String, item: Item): String? {
        val a = actors[id] ?: return "?"
        if (phase != Phase.BUY) return "Sotib olish faqat raund boshida."
        if (a.money < item.price) return "Pul yetmaydi."
        when (item) {
            Item.SMG, Item.RIFLE, Item.SNIPER -> {
                val g = Gun.valueOf(item.name)
                if (a.primary == g) return "Bu qurol bor."
                a.primary = g; a.give(g); a.current = g
            }
            Item.ARMOR -> { if (a.armor >= 100) return "Zirh bor."; a.armor = 100 }
            Item.GRENADE -> { if (a.grenades >= 1) return "Granata bor."; a.grenades = 1 }
            Item.KIT -> { if (a.team != Team.CT) return "Kalit faqat himoyachilarga."; if (a.kit) return "Kalit bor."; a.kit = true }
        }
        a.money -= item.price
        return null
    }

    fun throwGrenade(id: String, origin: Vec3, dir: Vec3): Boolean {
        val a = actors[id] ?: return false
        if (!a.alive || a.grenades <= 0 || phase != Phase.LIVE) return false
        a.grenades--
        val d = Geo.norm(dir + Vec3(0f, 0.25f, 0f))
        grenades += Grenade(origin.x, origin.y, origin.z, d.x * 11f, d.y * 11f, d.z * 11f, id)
        return true
    }

    private fun updateGrenades(dt: Float) {
        val it = grenades.iterator()
        while (it.hasNext()) {
            val g = it.next()
            g.vy -= 9.8f * dt
            val nx = g.x + g.vx * dt; val ny = g.y + g.vy * dt; val nz = g.z + g.vz * dt
            val box = map.boxes.firstOrNull { b -> b.contains(nx, nz) && ny < b.h }
            when {
                box != null -> { if (!box.contains(g.x, nz)) g.vz = -g.vz * 0.4f else g.vx = -g.vx * 0.4f }
                ny < 0.05f -> { g.y = 0.05f; g.vy = -g.vy * 0.35f; g.vx *= 0.6f; g.vz *= 0.6f; g.x = nx; g.z = nz }
                else -> { g.x = nx; g.y = ny; g.z = nz }
            }
            g.fuse -= dt
            if (g.fuse <= 0) {
                it.remove()
                events += KEvent.Explosion(g.x, g.z, false)
                if (!authority) continue
                val owner = actors[g.owner]
                for (v in actors.values) if (v.alive) {
                    val d = hypot(v.x - g.x, v.z - g.z)
                    if (d < GRENADE_R && los(Vec3(g.x, 0.4f, g.z), Vec3(v.x, 1.0f, v.z)))
                        damage(v, ((1 - d / GRENADE_R) * 98).toInt(), owner, "Granata", false, g.x, g.z, armorPen = 0.6f)
                }
            }
        }
    }

    // ---------- Bomba ----------

    fun siteAt(x: Float, z: Float) = map.sites.firstOrNull { it.inside(x, z) }

    /** Bomba qo'yish tugmasi bosib turilganda har kadr chaqiriladi. @return 0..1 progress. */
    fun plant(id: String, dt: Float): Float {
        val a = actors[id] ?: return 0f
        if (!authority || phase != Phase.LIVE || bombPlanted || !a.alive || !a.hasBomb || siteAt(a.x, a.z) == null) { plantProgress = 0f; return 0f }
        plantProgress += dt / PLANT_S
        if (plantProgress >= 1f) {
            bombPlanted = true; bombLeft = BOMB_S; bombX = a.x; bombZ = a.z; a.hasBomb = false; plantProgress = 0f
            phaseLeft = BOMB_S
            events += KEvent.BombPlanted
            events += KEvent.Message("${a.name} bombani ${siteAt(a.x, a.z)?.name} nuqtaga qo'ydi")
            a.money = min(MAX_MONEY, a.money + 300)
            return 1f
        }
        return plantProgress
    }

    fun defuse(id: String, dt: Float): Float {
        val a = actors[id] ?: return 0f
        if (!authority || !bombPlanted || !a.alive || a.team != Team.CT || hypot(a.x - bombX, a.z - bombZ) > 1.6f) { defuseProgress = 0f; return 0f }
        defuseProgress += dt / if (a.kit) DEFUSE_KIT_S else DEFUSE_S
        if (defuseProgress >= 1f) {
            defuseProgress = 0f
            events += KEvent.Message("${a.name} bombani zararsizlantirdi")
            endRound(Team.CT, "Bomba zararsizlantirildi")
            return 1f
        }
        return defuseProgress
    }

    fun cancelPlantDefuse() { plantProgress = 0f; defuseProgress = 0f }

    // ---------- Ko'rinish ----------

    /** Ikki nuqta orasida to'siq yo'qmi. */
    fun los(a: Vec3, b: Vec3): Boolean {
        val d = b - a; val len = d.length()
        if (len < 1e-3f) return true
        val dir = d * (1f / len)
        return map.boxes.none { val tt = Geo.rayBox(a, dir, it); tt >= 0 && tt < len }
    }

    /** [v] ning biror qismi [from] dan ko'rinadimi (bosh yoki ko'krak). */
    fun visible(from: Vec3, v: Actor) = los(from, Vec3(v.x, v.headY, v.z)) || los(from, Vec3(v.x, v.bodyTop - 0.3f, v.z))

    // ---------- Botlar ----------

    private fun botBuy(b: Actor) {
        if (b.money >= 4750 + 650 && rnd.nextFloat() < 0.2f) { buy(b.id, Item.SNIPER); buy(b.id, Item.ARMOR) }
        else if (b.money >= 2700 + 650) { buy(b.id, Item.RIFLE); buy(b.id, Item.ARMOR) }
        else if (b.money >= 1250 + 650) { buy(b.id, Item.SMG); buy(b.id, Item.ARMOR) }
        else if (b.money >= 1500) buy(b.id, Item.ARMOR)
        if (b.money >= 900 && botLevel >= 2) buy(b.id, Item.GRENADE)
        if (b.team == Team.CT && b.money >= 1200 && botLevel >= 2) buy(b.id, Item.KIT)
    }

    private val reaction = floatArrayOf(0.8f, 0.6f, 0.38f, 0.22f)
    private val baseAcc = floatArrayOf(0.3f, 0.3f, 0.45f, 0.62f)
    private val headChance = floatArrayOf(0.06f, 0.06f, 0.14f, 0.26f)
    private val turnRate = floatArrayOf(2.5f, 2.5f, 4f, 6.5f)


    internal fun botThink(b: Actor, dt: Float) {
        val br = b.brain
        val lv = levelOf(b)
        val eye = Vec3(b.x, b.headY - 0.08f, b.z)
        // Sezish: har 0.15 s.
        br.senseAcc -= dt
        if (br.senseAcc <= 0) {
            br.senseAcc = 0.15f
            val prev = br.target
            br.target = actors.values.filter { it.alive && it.team != b.team }
                .filter { e ->
                    val d = hypot(e.x - b.x, e.z - b.z)
                    val ang = abs(angleDiff(atan2(-(e.x - b.x), -(e.z - b.z)), b.yaw))
                    (d < 40f) && (ang < 1.1f || d < 4f || br.hurtBy == e.id && t - br.hurtAt < 2f) && visible(eye, e)
                }
                .minByOrNull { hypot(it.x - b.x, it.z - b.z) }?.id
            if (br.target != null && br.target != prev) {
                br.reactAt = t + reaction[lv] * (0.8f + rnd.nextFloat() * 0.4f)
                // Jamoaga xabar: "dushman shu yerda" (0.6 s kechikish bilan).
                actors[br.target!!]?.let { e -> callouts += Callout(t + 0.6f, b.team, e.x, e.z) }
            }
            br.target?.let { id -> actors[id]?.let { br.lastSeenX = it.x; br.lastSeenZ = it.z; br.lastSeenAt = t } }
            if (br.target == null) {
                // Qadam tovushi: yaqinda yugurayotgan dushman.
                actors.values.firstOrNull { e -> e.alive && e.team != b.team && e.speed > 2.2f && hypot(e.x - b.x, e.z - b.z) < 7f }
                    ?.let { e -> br.lastSeenX = e.x; br.lastSeenZ = e.z; br.lastSeenAt = t }
            }
        }
        val target = br.target?.let { actors[it] }?.takeIf { it.alive }
        if (target != null) {
            val want = atan2(-(target.x - b.x), -(target.z - b.z))
            b.yaw = turnTowards(b.yaw, want, turnRate[lv] * dt)
            val dist = hypot(target.x - b.x, target.z - b.z)
            if (b.ammo() == 0 && b.current != Gun.PISTOL && b.mag[Gun.PISTOL.ordinal] > 0 && dist < 8) b.current = Gun.PISTOL
            if (b.ammo() == 0) reload(b.id)
            val aimed = abs(angleDiff(want, b.yaw)) < 0.14f
            val cover = coverFrom(b, target)
            val lowHp = b.hp < 35 || b.reloading(t)
            if (lowHp && cover != null) {
                moveTo(b, cover.first, cover.second, dt, run = true)
                b.crouch = hypot(b.x - cover.first, b.z - cover.second) < 0.6f
            } else {
                b.crouch = false
                // Yon tomonga qadam (strafe): bir joyda turgan nishon bo'lmaslik uchun.
                br.strafeLeft -= dt
                if (br.strafeLeft <= 0) { br.strafeLeft = 0.6f + rnd.nextFloat() * 0.9f; br.strafeDir = if (rnd.nextBoolean()) 1f else -1f }
                val px = cos(want) * br.strafeDir; val pz = -sin(want) * br.strafeDir
                val keep = if (dist > b.current.range * 0.6f) 1f else if (dist < 3f) -1f else 0f
                val fx = -sin(want) * keep; val fz = -cos(want) * keep
                stepBy(b, (px + fx) * 1.1f * dt, (pz + fz) * 1.1f * dt, dt)
            }
            if (aimed && t >= br.reactAt && canShoot(b)) botShoot(b, target, dist)
            br.path = emptyList()
            return
        }
        b.crouch = false
        // Granata: dushman yaqinda ko'rilgan, lekin hozir pana ortida — o'sha joyga otamiz.
        if (authority && b.grenades > 0 && lv >= 2 && t - br.lastSeenAt in 0.8f..5f) {
            val d = hypot(br.lastSeenX - b.x, br.lastSeenZ - b.z)
            val eye = Vec3(b.x, b.headY - 0.08f, b.z)
            if (d in 5f..16f && !los(eye, Vec3(br.lastSeenX, 1.2f, br.lastSeenZ))) { botGrenade(b, br.lastSeenX, br.lastSeenZ); return }
        }
        // Maqsad: rejimga qarab.
        val goal: Pair<Float, Float> = when {
            mode == KMode.BOMB && b.team == Team.T && !bombPlanted -> map.sites[targetSite].let { it.x to it.z }
            mode == KMode.BOMB && b.team == Team.T && bombPlanted -> guardPoint(b, bombX, bombZ)
            mode == KMode.BOMB && b.team == Team.CT && bombPlanted -> bombX to bombZ
            t - br.lastSeenAt < 4f -> br.lastSeenX to br.lastSeenZ
            mode == KMode.SURVIVAL && b.team == enemyTeam -> huntHuman(b)
            mode == KMode.SURVIVAL -> followHuman(b)
            mode == KMode.TDM -> patrol(b)
            else -> map.sites[b.id.hashCode().mod(map.sites.size)].let { guardPoint(b, it.x, it.z) }
        }
        val near = hypot(b.x - goal.first, b.z - goal.second)
        if (b.team == Team.T && b.hasBomb && siteAt(b.x, b.z) != null) { plant(b.id, dt); return }
        if (b.team == Team.CT && bombPlanted && near < 1.2f) { b.crouch = true; defuse(b.id, dt); return }
        if (near > 0.4f) moveTo(b, goal.first, goal.second, dt, run = false)
        // Atrofga qarash.
        if (b.speed < 0.2f) b.yaw += sin(t * 0.7f + b.id.hashCode()) * dt * 0.8f
    }

    /** Omon qolish: dushman bot eng yaqin tirik odamning taxminiy joyiga boradi (har 3 s yangilanadi). */
    private fun huntHuman(b: Actor): Pair<Float, Float> {
        val br = b.brain
        if (t - br.huntAt > 3f) {
            val h = actors.values.filter { it.team != b.team && it.alive }.minByOrNull { hypot(it.x - b.x, it.z - b.z) }
            if (h != null) { br.huntX = h.x + (rnd.nextFloat() - 0.5f) * 3f; br.huntZ = h.z + (rnd.nextFloat() - 0.5f) * 3f }
            br.huntAt = t
        }
        return br.huntX to br.huntZ
    }

    /** Ittifoqchi bot: eng yaqin odam yonida, biroz oldinda turadi. */
    private fun followHuman(b: Actor): Pair<Float, Float> {
        val h = actors.values.filter { !it.bot && it.team == b.team && it.alive }.minByOrNull { hypot(it.x - b.x, it.z - b.z) } ?: return b.x to b.z
        val side = if (b.id.hashCode() % 2 == 0) 1.4f else -1.4f
        return (h.x + side) to (h.z - 1.2f)
    }

    /** Jamoaviy jang: xaritadagi nuqtalarni aylanib, dushman tomonga siljiydi. */
    private fun patrol(b: Actor): Pair<Float, Float> {
        val br = b.brain
        if (t - br.huntAt > 8f || hypot(br.huntX - b.x, br.huntZ - b.z) < 1f) {
            val pts = map.sites.map { it.x to it.z } + listOf(spawnsFor(b.team.other)[0], ((map.minX + map.maxX) / 2) to ((map.minZ + map.maxZ) / 2))
            val p = pts[rnd.nextInt(pts.size)]
            br.huntX = p.first + (rnd.nextFloat() - 0.5f) * 2f; br.huntZ = p.second + (rnd.nextFloat() - 0.5f) * 2f
            br.huntAt = t
        }
        return br.huntX to br.huntZ
    }

    /** Bot granatasi: 11 m/s tezlik bilan [x,z] ga tushadigan burchakni hisoblaydi. */
    private fun botGrenade(b: Actor, x: Float, z: Float) {
        val dx = x - b.x; val dz = z - b.z
        val d = hypot(dx, dz).coerceAtLeast(0.1f)
        val v = 11f
        val sin2 = (d * 9.8f / (v * v)).coerceIn(0f, 1f)
        val ang = 0.5f * kotlin.math.asin(sin2) + 0.05f
        // throwGrenade yo'nalishga 0.25 yuqori qo'shadi — shuni hisobga olib tik qismini kamaytiramiz.
        val dir = Geo.norm(Vec3(dx / d * cos(ang), sin(ang) - 0.25f, dz / d * cos(ang)))
        if (throwGrenade(b.id, Vec3(b.x, b.headY, b.z), dir)) b.brain.lastSeenAt = t - 5f
    }

    private fun guardPoint(b: Actor, x: Float, z: Float): Pair<Float, Float> {
        val h = b.id.hashCode()
        val ang = (h % 360) * PI.toFloat() / 180f
        return (x + cos(ang) * 2.2f) to (z + sin(ang) * 2.2f)
    }

    private fun botShoot(b: Actor, target: Actor, dist: Float) {
        consumeShot(b)
        val g = b.current
        // Masofa: qurol aniqligi chegarasida tez pasayadi (to'pponcha 40 m, avtomat 70 m).
        val far = (dist / (g.range * 0.8f)).coerceIn(0f, 1f)
        val lv = levelOf(b)
        var p = baseAcc[lv] * (1f - far * 0.85f)
        if (target.speed > 0.8f) p *= 0.75f
        if (b.speed > 0.8f) p *= 0.75f
        if (b.recoil > 1.5f) p *= 0.7f
        val eye = Vec3(b.x, b.headY - 0.08f, b.z)
        val headVis = los(eye, Vec3(target.x, target.headY, target.z))
        val bodyVis = los(eye, Vec3(target.x, target.bodyTop - 0.3f, target.z))
        if (!bodyVis) p *= 0.6f  // faqat bosh ko'rinadi
        val hit = rnd.nextFloat() < p
        val head = hit && headVis && (!bodyVis || rnd.nextFloat() < headChance[lv] * (1f - far))
        val miss = if (hit) 0f else (rnd.nextFloat() - 0.5f) * 1.6f
        val endY = if (head) target.headY else 1.1f + miss * 0.3f
        events += KEvent.Shot(b.id, g, b.x, b.z, target.x + miss * cos(b.yaw), endY, target.z - miss * sin(b.yaw))
        if (hit) applyHit(b, target, head, dist)
    }

    private fun coverFrom(b: Actor, enemy: Actor): Pair<Float, Float>? {
        val box = map.boxes.minByOrNull { hypot(it.cx - b.x, it.cz - b.z) } ?: return null
        if (hypot(box.cx - b.x, box.cz - b.z) > 7f) return null
        val dx = box.cx - enemy.x; val dz = box.cz - enemy.z
        val l = hypot(dx, dz).coerceAtLeast(0.01f)
        val half = maxOf(box.x1 - box.x0, box.z1 - box.z0) / 2 + 0.55f
        return (box.cx + dx / l * half) to (box.cz + dz / l * half)
    }

    private fun moveTo(b: Actor, x: Float, z: Float, dt: Float, run: Boolean) {
        val br = b.brain
        if (br.progAt == 0f) { br.progAt = t; br.progX = b.x; br.progZ = b.z }
        // Tiqilib qolish: 2 s da 0.4 m dan kam siljigan bo'lsa — yon tomondagi erkin nuqta orqali aylanib o'tadi.
        if (hypot(b.x - br.progX, b.z - br.progZ) > 0.4f) { br.progX = b.x; br.progZ = b.z; br.progAt = t }
        else if (t - br.progAt > 2f && hypot(b.x - x, b.z - z) > 0.8f) {
            br.progAt = t; unstuckCount++
            val a = rnd.nextFloat() * 2 * PI.toFloat()
            val ex = b.x + cos(a) * 2f; val ez = b.z + sin(a) * 2f
            if (!map.blocked(ex, ez)) { br.path = listOf(ex to ez) + nav.path(ex, ez, x, z); br.goalX = x; br.goalZ = z; br.pathAt = t; br.pathIdx = 0 }
        }
        if (br.path.isEmpty() || hypot(br.goalX - x, br.goalZ - z) > 1f || t - br.pathAt > 2f) {
            br.path = nav.path(b.x, b.z, x, z); br.goalX = x; br.goalZ = z; br.pathAt = t; br.pathIdx = 0
        }
        if (br.pathIdx >= br.path.size) return
        val (wx, wz) = br.path[br.pathIdx]
        val dx = wx - b.x; val dz = wz - b.z
        val d = hypot(dx, dz)
        if (d < 0.3f) { br.pathIdx++; return }
        val sp = (if (run) 2.6f else 1.9f) * dt
        stepBy(b, dx / d * min(sp, d), dz / d * min(sp, d), dt)
        b.yaw = turnTowards(b.yaw, atan2(-dx, -dz), 5f * dt)
    }

    private fun stepBy(b: Actor, dx: Float, dz: Float, dt: Float) {
        val nx = b.x + dx; val nz = b.z + dz
        val ox = b.x; val oz = b.z
        if (!map.blocked(nx, nz)) { b.x = nx; b.z = nz }
        else if (!map.blocked(nx, b.z)) b.x = nx
        else if (!map.blocked(b.x, nz)) b.z = nz
        b.speed = b.speed * 0.7f + 0.3f * hypot(b.x - ox, b.z - oz) / dt
    }

    private fun angleDiff(a: Float, b: Float): Float {
        var d = a - b
        while (d > PI) d -= (2 * PI).toFloat()
        while (d < -PI) d += (2 * PI).toFloat()
        return d
    }

    private fun turnTowards(cur: Float, want: Float, max: Float): Float {
        val d = angleDiff(want, cur)
        return cur + d.coerceIn(-max, max)
    }

    // ---------- Tarmoq holati ----------

    /** Hakam → hamma: ixcham matn (10 marta/s). */
    fun snapshot(): String = buildString {
        append(phase.ordinal).append(',').append(fmt(phaseLeft)).append(',').append(round).append(',')
            .append(scoreT).append(',').append(scoreCT).append(',').append(if (bombPlanted) 1 else 0).append(',')
            .append(fmt(bombX)).append(',').append(fmt(bombZ)).append(',').append(fmt(bombLeft)).append(',').append(homeTeam.ordinal)
        for (a in actors.values) {
            append(';').append(a.id).append(',').append(a.name.replace(",", " ").replace(";", " ")).append(',').append(a.team.ordinal).append(',')
                .append(if (a.bot) 1 else 0).append(',').append(fmt(a.x)).append(',').append(fmt(a.z)).append(',').append(fmt(a.yaw)).append(',')
                .append(a.hp).append(',').append(a.armor).append(',').append(if (a.alive) 1 else 0).append(',').append(if (a.crouch) 1 else 0).append(',')
                .append(a.current.ordinal).append(',').append(a.kills).append(',').append(a.deaths).append(',').append(a.money).append(',')
                .append(if (a.hasBomb) 1 else 0).append(',').append(a.marker?.ordinal ?: -1)
        }
    }

    private fun fmt(f: Float) = ((f * 100).toInt() / 100f).toString()

    /** Mijoz: hakam holatini qabul qilish. O'zimizning joyimiz ([me]) o'zgarmaydi — u telefonning o'zidan. */
    fun applySnapshot(s: String, me: String) {
        val parts = s.split(';')
        val h = parts[0].split(',')
        if (h.size < 10) return
        val newRound = h[2].toInt() != round
        phase = Phase.entries[h[0].toInt()]; phaseLeft = h[1].toFloat(); round = h[2].toInt()
        scoreT = h[3].toInt(); scoreCT = h[4].toInt(); bombPlanted = h[5] == "1"
        bombX = h[6].toFloat(); bombZ = h[7].toFloat(); bombLeft = h[8].toFloat(); homeTeam = Team.entries[h[9].toInt()]
        val seen = HashSet<String>()
        for (p in parts.drop(1)) {
            val f = p.split(',')
            if (f.size < 17) continue
            val id = f[0]; seen += id
            val a = actors[id] ?: add(Actor(id, f[1], Team.entries[f[2].toInt()], f[3] == "1").also { it.remote = id != me })
            if (id != me || newRound) { a.x = f[4].toFloat(); a.z = f[5].toFloat(); a.yaw = f[6].toFloat(); a.crouch = f[10] == "1" }
            a.hp = f[7].toInt(); a.armor = f[8].toInt(); a.alive = f[9] == "1"
            a.current = Gun.entries[f[11].toInt()]; a.kills = f[12].toInt(); a.deaths = f[13].toInt(); a.money = f[14].toInt()
            a.hasBomb = f[15] == "1"; a.marker = f[16].toInt().let { if (it < 0) null else Marker.entries[it] }
        }
        actors.keys.retainAll(seen + me)
        if (newRound) actors[me]?.let { a ->
            // Yangi raund: o'q-dorini to'ldirish (hakam faqat pul va jonni yuboradi).
            a.give(Gun.PISTOL); a.primary?.let { a.give(it) }; a.reloadUntil = 0f
            if (!a.alive) a.primary = null
            events += KEvent.RoundStart
        }
    }

    /** Hakam → mijozlar: ovoz, kill-lenta, portlash, zarar ko'rsatkichi uchun hodisalar. */
    fun encodeEvents(list: List<KEvent>): String = list.mapNotNull { e ->
        when (e) {
            is KEvent.Shot -> "s|${e.shooter}|${e.gun.ordinal}|${fmt(e.x)}|${fmt(e.z)}|${fmt(e.endX)}|${fmt(e.endY)}|${fmt(e.endZ)}"
            is KEvent.Damage -> "d|${e.victim}|${e.attacker}|${e.amount}|${if (e.head) 1 else 0}|${fmt(e.fromX)}|${fmt(e.fromZ)}"
            is KEvent.Kill -> "k|${e.killer}|${e.victim}|${e.gun.replace("|", " ")}|${if (e.head) 1 else 0}"
            is KEvent.Explosion -> "x|${fmt(e.x)}|${fmt(e.z)}|${if (e.big) 1 else 0}"
            is KEvent.Message -> "m|${e.text.replace("|", " ").replace("~", " ")}"
            is KEvent.RoundEnd -> "r|${e.winner.ordinal}|${e.reason}"
            is KEvent.MatchEnd -> "e|${e.winner.ordinal}"
            KEvent.BombPlanted -> "p"
            KEvent.BombBeep -> "b"
            else -> null
        }
    }.joinToString("~")

    fun decodeEvents(s: String): List<KEvent> = s.split('~').filter { it.isNotEmpty() }.mapNotNull { line ->
        val f = line.split('|')
        runCatching {
            when (f[0]) {
                "s" -> KEvent.Shot(f[1], Gun.entries[f[2].toInt()], f[3].toFloat(), f[4].toFloat(), f[5].toFloat(), f[6].toFloat(), f[7].toFloat())
                "d" -> KEvent.Damage(f[1], f[2], f[3].toInt(), f[4] == "1", f[5].toFloat(), f[6].toFloat())
                "k" -> KEvent.Kill(f[1], f[2], f[3], f[4] == "1")
                "x" -> KEvent.Explosion(f[1].toFloat(), f[2].toFloat(), f[3] == "1")
                "m" -> KEvent.Message(f[1])
                "r" -> KEvent.RoundEnd(Team.entries[f[1].toInt()], f[2])
                "e" -> KEvent.MatchEnd(Team.entries[f[1].toInt()])
                "p" -> KEvent.BombPlanted
                "b" -> KEvent.BombBeep
                else -> null
            }
        }.getOrNull()
    }
}

class BotBrain {
    var target: String? = null
    var reactAt = 0f
    var senseAcc = 0f
    var strafeLeft = 0f
    var strafeDir = 1f
    var hurtBy: String? = null
    var hurtAt = -10f
    var lastSeenX = 0f; var lastSeenZ = 0f; var lastSeenAt = -10f
    var path: List<Pair<Float, Float>> = emptyList()
    var pathIdx = 0
    var goalX = 0f; var goalZ = 0f; var pathAt = -10f
    var progX = 0f; var progZ = 0f; var progAt = 0f
    var huntX = 0f; var huntZ = 0f; var huntAt = -10f

    fun reset() { target = null; path = emptyList(); hurtBy = null; lastSeenAt = -10f; huntAt = -10f; progAt = 0f }
}

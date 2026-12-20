package uz.m1.v5.kernel.football

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Futbol maydoni (R-405). Markaz (0,0), o'yinchi boshlashda −Z tomonga (A darvoza) qaraydi.
 * Chiziqlar virtual "bort" — to'p chiqib ketmaydi, kichik xonada ham o'yin to'xtamaydi.
 */
data class Field(
    val name: String,
    val halfW: Float, val halfL: Float,
    val goalHalfW: Float, val goalH: Float,
    /** Dumalashdagi sekinlashish, m/s². */
    val roll: Float,
    /** Eng kuchli zarba, m/s. */
    val maxKick: Float,
    /** Penalti nuqtasining darvozadan masofasi. */
    val spot: Float,
) {
    val ballR = 0.11f
    companion object {
        val ROOM = Field("Xona 3×5 m", 1.5f, 2.5f, 0.6f, 0.55f, 0.9f, 8f, 2.0f)
        val YARD = Field("Hovli 8×14 m", 4f, 7f, 1.25f, 1.1f, 0.7f, 14f, 4.5f)
        val PITCH = Field("Maydon 20×36 m", 10f, 18f, 2.5f, 1.9f, 0.6f, 22f, 7f)
        val ALL = listOf(ROOM, YARD, PITCH)
    }
}

class Ball(var x: Float = 0f, var y: Float = 0.11f, var z: Float = 0f) {
    var vx = 0f; var vy = 0f; var vz = 0f
    /** Ko'rinish uchun aylanish (dumalash). */
    var spinA = 0f; var spinX = 1f; var spinZ = 0f
    val speed get() = sqrt(vx * vx + vy * vy + vz * vz)
    val groundSpeed get() = hypot(vx, vz)
    fun stop() { vx = 0f; vy = 0f; vz = 0f }
    fun place(px: Float, pz: Float, r: Float) { x = px; z = pz; y = r; stop() }
}

enum class BallEventKind { GOAL, POST, SAVE, WALL, BOUNCE, KICK, TOUCH, OUT }
data class BallEvent(val kind: BallEventKind, val side: Int = 0, val strength: Float = 0f, val who: String = "")

/** To'p fizikasi: tortishish, havo qarshiligi, sakrash, dumalash, bort, darvoza ustunlari. */
object BallPhysics {
    const val G = 9.81f
    /** 0.5·ρ·Cd·A / m — 5-o'lchamdagi to'p uchun ≈ 0.013. */
    const val DRAG = 0.013f
    const val BOUNCE = 0.55f
    const val WALL = 0.5f
    const val POST_R = 0.05f

    /** [goalBlocked] true bo'lsa darvoza og'zi ham bort (masalan gol bo'lgandan keyin). */
    /** [goals] — qaysi darvozalar bor: 1 bit — A (−Z), 2 bit — B (+Z). */
    fun step(b: Ball, f: Field, dt: Float, out: MutableList<BallEvent>, goalOpen: Boolean = true, goals: Int = 3) {
        val n = 4
        val h = dt / n
        repeat(n) { sub(b, f, h, out, goalOpen, goals) }
    }

    private fun sub(b: Ball, f: Field, dt: Float, out: MutableList<BallEvent>, goalOpen: Boolean, goals: Int) {
        val r = f.ballR
        val onGround = b.y <= r + 1e-3f && abs(b.vy) < 0.3f
        val v = b.speed
        if (v > 0f) {
            val k = DRAG * v
            b.vx -= b.vx * k * dt; b.vy -= b.vy * k * dt; b.vz -= b.vz * k * dt
        }
        if (onGround) {
            b.y = r; b.vy = 0f
            val gs = b.groundSpeed
            if (gs > 0f) {
                val dec = f.roll * dt
                if (gs <= dec) { b.vx = 0f; b.vz = 0f } else { val k = (gs - dec) / gs; b.vx *= k; b.vz *= k }
            }
        } else b.vy -= G * dt

        val px = b.x; val pz = b.z
        b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt
        // Pol
        if (b.y < r) {
            b.y = r
            if (b.vy < -0.6f) { out += BallEvent(BallEventKind.BOUNCE, strength = -b.vy); b.vy = -b.vy * BOUNCE; b.vx *= 0.9f; b.vz *= 0.9f }
            else b.vy = 0f
        }
        // Dumalash aylanishi
        val gs = b.groundSpeed
        if (gs > 0.01f) { b.spinA += gs * dt / r; b.spinX = b.vz / gs; b.spinZ = -b.vx / gs }

        // Darvoza ustunlari va to'sin
        for (side in 0..1) {
            if (goals and (1 shl side) == 0) continue
            val gz = if (side == 0) -f.halfL else f.halfL
            for (sx in floatArrayOf(-f.goalHalfW, f.goalHalfW)) {
                if (b.y - r > f.goalH) continue
                val dx = b.x - sx; val dz = b.z - gz
                val d = hypot(dx, dz); val min = r + POST_R
                if (d < min && d > 1e-5f) {
                    val nx = dx / d; val nz = dz / d
                    val vn = b.vx * nx + b.vz * nz
                    if (vn < 0) { b.vx -= (1 + WALL) * vn * nx; b.vz -= (1 + WALL) * vn * nz; out += BallEvent(BallEventKind.POST, side, -vn) }
                    b.x = sx + nx * min; b.z = gz + nz * min
                }
            }
            // To'sin: x bo'ylab silindr (z = gz, y = goalH)
            if (abs(b.x) < f.goalHalfW) {
                val dy = b.y - f.goalH; val dz = b.z - gz
                val d = hypot(dy, dz); val min = r + POST_R
                if (d < min && d > 1e-5f) {
                    val ny = dy / d; val nz = dz / d
                    val vn = b.vy * ny + b.vz * nz
                    if (vn < 0) { b.vy -= (1 + WALL) * vn * ny; b.vz -= (1 + WALL) * vn * nz; out += BallEvent(BallEventKind.POST, side, -vn) }
                    b.y = f.goalH + ny * min; b.z = gz + nz * min
                }
            }
        }

        // Gol: chiziqni ustunlar orasidan, to'sin ostidan to'liq kesib o'tdi.
        if (goalOpen) for (side in 0..1) {
            if (goals and (1 shl side) == 0) continue
            val gz = if (side == 0) -f.halfL else f.halfL
            val crossed = if (side == 0) pz + r >= gz && b.z + r < gz else pz - r <= gz && b.z - r > gz
            if (crossed) {
                val t = ((gz - pz) / (b.z - pz)).coerceIn(0f, 1f)
                val cx = px + (b.x - px) * t
                if (abs(cx) < f.goalHalfW - r && b.y < f.goalH - r) { out += BallEvent(BallEventKind.GOAL, side, b.speed); return }
            }
        }
        // Bort
        if (b.x < -f.halfW + r && b.vx < 0) { b.x = -f.halfW + r; b.vx = -b.vx * WALL; out += BallEvent(BallEventKind.WALL, strength = abs(b.vx)) }
        if (b.x > f.halfW - r && b.vx > 0) { b.x = f.halfW - r; b.vx = -b.vx * WALL; out += BallEvent(BallEventKind.WALL, strength = abs(b.vx)) }
        val inMouth = abs(b.x) < f.goalHalfW && b.y < f.goalH && goalOpen
        if (!(inMouth && goals and 1 != 0) && b.z < -f.halfL + r && b.vz < 0) { b.z = -f.halfL + r; b.vz = -b.vz * WALL; out += BallEvent(BallEventKind.WALL, strength = abs(b.vz)) }
        if (!(inMouth && goals and 2 != 0) && b.z > f.halfL - r && b.vz > 0) { b.z = f.halfL - r; b.vz = -b.vz * WALL; out += BallEvent(BallEventKind.WALL, strength = abs(b.vz)) }
        // Darvozadan orqa tomonda (to'r) qolib ketmasin.
        b.z = b.z.coerceIn(-f.halfL - 0.8f, f.halfL + 0.8f)
    }

    /** To'p hozirgi tezlikda qayerda to'xtaydi (faqat dumalash, taxminan). */
    fun restPoint(b: Ball, f: Field): Pair<Float, Float> {
        val gs = b.groundSpeed
        if (gs < 0.01f) return b.x to b.z
        val d = gs * gs / (2 * f.roll)
        return b.x + b.vx / gs * d to b.z + b.vz / gs * d
    }
}

/** O'yinchi: oyoqlari kameraning poldagi proyeksiyasi atrofida. */
class Player(val id: String, var name: String, var team: Int, val bot: Boolean = false) {
    var x = 0f; var z = 0f
    var vx = 0f; var vz = 0f
    var yaw = 0f
    var lastKick = -10f
    var kicks = 0; var goals = 0
    /** Yugurilgan masofa, m. */
    var run = 0f
    var sprint = 0f
    val speed get() = hypot(vx, vz)
}

/** Darvozabon: chiziq bo'ylab yuradi, to'pni ushlash uchun sakraydi. */
class Keeper(val side: Int, var level: Int) {
    var x = 0f
    var dive = 0f   // −1..1 (sakrash yo'nalishi va kuchi)
    var diveT = 0f
    private var react = 0f
    private var targetX = 0f
    /** Yon qadam tezligi, darvoza kengligi birligida (yarim kenglik/s). */
    val maxSpeed get() = floatArrayOf(0.4f, 0.54f, 0.68f, 0.75f)[level.coerceIn(0, 3)]
    val reaction get() = floatArrayOf(0.45f, 0.36f, 0.29f, 0.23f)[level.coerceIn(0, 3)]

    fun reset() { x = 0f; dive = 0f; diveT = 0f; react = 0f; targetX = 0f }

    fun width(f: Field) = f.goalHalfW * 0.15f
    fun reach(f: Field) = f.goalHalfW * floatArrayOf(0.2f, 0.28f, 0.355f, 0.38f)[level.coerceIn(0, 3)]

    fun update(b: Ball, f: Field, dt: Float, rnd: Random) {
        val gz = if (side == 0) -f.halfL else f.halfL
        val toward = if (side == 0) b.vz < -0.5f else b.vz > 0.5f
        if (toward) {
            react += dt
            if (react >= reaction) {
                val t = (gz - b.z) / b.vz
                targetX = (b.x + b.vx * t).coerceIn(-f.goalHalfW, f.goalHalfW)
                val tt = abs(t)
                // Yetib bora olmasa — sakraydi.
                if (diveT <= 0f && tt < 0.45f && abs(targetX - x) > width(f) * 0.6f) {
                    dive = ((targetX - x) / max(reach(f), 1e-3f)).coerceIn(-1f, 1f); diveT = 0.6f
                }
            }
        } else {
            react = 0f
            // To'pga qarab burchakni yopish.
            targetX = (b.x * 0.35f).coerceIn(-f.goalHalfW * 0.6f, f.goalHalfW * 0.6f)
        }
        if (diveT > 0f) { diveT -= dt; if (diveT <= 0f) dive = 0f }
        val d = targetX - x
        val s = maxSpeed * f.goalHalfW * dt
        x += d.coerceIn(-s, s)
        x = x.coerceIn(-f.goalHalfW, f.goalHalfW)
    }

    /** Darvozabonning tanasi (x oralig'i) va balandligi. */
    fun span(f: Field): Pair<Float, Float> {
        val w = width(f)
        // Sakrash bir zumda emas: 0.25 s da to'liq cho'ziladi.
        val ext = dive * reach(f) * ((0.6f - diveT) / 0.25f).coerceIn(0f, 1f)
        val lo = min(x - w, x - w + ext); val hi = max(x + w, x + w + ext)
        return lo to hi
    }
    fun height(f: Field) = if (dive != 0f) f.goalH * 0.75f else f.goalH * 0.92f

    /** To'p darvozabonga tegsa qaytaradi. */
    fun collide(b: Ball, f: Field, out: MutableList<BallEvent>): Boolean {
        val gz = if (side == 0) -f.halfL else f.halfL
        val front = if (side == 0) gz + 0.12f else gz - 0.12f
        val near = if (side == 0) b.z - f.ballR <= front && b.z > gz - 0.1f && b.vz < 0 else b.z + f.ballR >= front && b.z < gz + 0.1f && b.vz > 0
        if (!near) return false
        val (lo, hi) = span(f)
        if (b.x + f.ballR < lo || b.x - f.ballR > hi || b.y - f.ballR > height(f)) return false
        val sp = b.speed
        b.z = if (side == 0) front + f.ballR else front - f.ballR
        b.vz = -b.vz * 0.35f
        b.vx = b.vx * 0.4f + (b.x - x) * 1.5f
        b.vy = abs(b.vy) * 0.3f + 0.8f
        out += BallEvent(BallEventKind.SAVE, side, sp)
        return true
    }
}

/** Zarba: oyoq tezligi va yo'nalishidan to'p tezligi. */
object Kick {
    /** Oyoq→to'p tezlik uzatish koeffitsienti (oyoq to'pdan og'irroq, elastik zarba). */
    const val TRANSFER = 1.3f
    const val REACH = 0.85f
    const val COOLDOWN = 0.35f

    fun apply(b: Ball, f: Field, dirX: Float, dirZ: Float, footSpeed: Float, lift: Float) {
        val l = hypot(dirX, dirZ)
        if (l < 1e-5f) return
        val v = (footSpeed * TRANSFER).coerceIn(1.2f, f.maxKick)
        val lf = lift.coerceIn(0f, 0.7f)
        val hv = v * cos(lf * 1.2f); val vv = v * sin(lf * 1.2f)
        b.vx = dirX / l * hv; b.vz = dirZ / l * hv; b.vy = vv
        if (b.y < f.ballR) b.y = f.ballR
    }
}

/**
 * Futbol o'yini. Hakam (host) to'pni hisoblaydi, boshqalar holatni oladi.
 * Rejimlar: penalti (darvozabon bot), mashq (konuslar orasidan olib o'tish), bot bilan o'yin, do'stlar bilan.
 */
class FootballGame(val field: Field, val mode: Mode, var level: Int = 1, private val rnd: Random = Random.Default) {
    enum class Mode { PENALTY, DRILL, BOT, FRIENDS }
    enum class Phase { READY, PLAY, GOAL, OVER }

    val ball = Ball()
    val players = LinkedHashMap<String, Player>()
    val score = IntArray(2)
    val keepers = ArrayList<Keeper>()
    var phase = Phase.READY; private set
    var time = 0f; private set
    var phaseT = 0f; private set
    var lastGoalSide = -1; private set
    var lastToucher: String? = null; private set
    val events = ArrayList<BallEvent>()
    /** Maydondagi darvozalar (bit maskasi). */
    val goals = when (mode) { Mode.PENALTY -> 1; Mode.DRILL -> 0; else -> 3 }

    // Penalti
    var shots = 0; private set
    var shotLive = false; private set
    /** Penalti seriyasidagi zarbalar; bir telefonda navbat bilan o'ynashda seriyani [uz.m1.v5.kernel.net.TurnDuel] hal qiladi. */
    var shotsPerSet = 10
    // Mashq
    var gateX = 0f; var gateZ = 0f; var gateYaw = 0f
    var gates = 0; private set
    val gateHalf get() = field.goalHalfW * 0.55f
    // Vaqt
    val duration = when (mode) { Mode.DRILL -> 90f; Mode.BOT, Mode.FRIENDS -> 240f; Mode.PENALTY -> 0f }
    val goalsToWin = 5
    val timeLeft get() = if (duration > 0f) max(0f, duration - time) else 0f

    init {
        when (mode) {
            Mode.PENALTY -> keepers += Keeper(0, level)
            Mode.BOT -> keepers += Keeper(1, (level - 1).coerceAtLeast(0))
            else -> {}
        }
    }

    fun addPlayer(p: Player) { players[p.id] = p }

    fun start() {
        score.fill(0); time = 0f; shots = 0; gates = 0
        if (mode == Mode.BOT && players.values.none { it.bot }) addPlayer(Player("bot", "Bot", 1, bot = true).also { it.z = -field.halfL * 0.5f })
        resetBall(); phase = Phase.PLAY; phaseT = 0f
    }

    private fun resetBall() {
        keepers.forEach { it.reset() }
        when (mode) {
            Mode.PENALTY -> { ball.place(0f, -field.halfL + field.spot, field.ballR); shotLive = false }
            Mode.DRILL -> { ball.place(0f, 0f, field.ballR); newGate() }
            else -> {
                // Gol urilmagan jamoa boshlaydi: to'p markazdan bir oz uning tomonida.
                val off = when (lastGoalSide) { 0 -> -0.3f; 1 -> 0.3f; else -> 0f }
                ball.place(0f, off, field.ballR)
                players.values.filter { it.bot }.forEach { it.x = 0f; it.z = if (it.team == 1) -field.halfL * 0.45f else field.halfL * 0.45f }
            }
        }
        lastToucher = null
    }

    fun newGate() {
        // Konuslar jufti: maydon ichida, to'pdan kamida yarim maydon uzoqda.
        var tries = 0
        do {
            gateX = (rnd.nextFloat() * 2 - 1) * (field.halfW - gateHalf - 0.2f)
            gateZ = (rnd.nextFloat() * 2 - 1) * (field.halfL - 0.6f)
            tries++
        } while (hypot(gateX - ball.x, gateZ - ball.z) < min(field.halfL, field.halfW * 2) * 0.8f && tries < 50)
        gateYaw = rnd.nextFloat() * Math.PI.toFloat()
    }

    /** O'yinchi holati (kameradan). [dt] — oldingi yangilanishdan beri. */
    fun setPlayer(id: String, x: Float, z: Float, yaw: Float, dt: Float) {
        val p = players[id] ?: return
        if (dt > 0f) {
            val nvx = (x - p.x) / dt; val nvz = (z - p.z) / dt
            val a = min(1f, dt / 0.15f)
            p.vx += (nvx - p.vx) * a; p.vz += (nvz - p.vz) * a
            val step = hypot(x - p.x, z - p.z)
            if (step < 2f) p.run += step
            if (p.speed > 3f) p.sprint += dt
        }
        p.x = x; p.z = z; p.yaw = yaw
    }

    fun canKick(id: String): Boolean {
        val p = players[id] ?: return false
        return phase == Phase.PLAY && time - p.lastKick >= Kick.COOLDOWN &&
            hypot(ball.x - p.x, ball.z - p.z) <= Kick.REACH && ball.y < 0.6f
    }

    /** Zarba (kameraning ko'rgan oyoq harakati). Hakam qabul qilsa true. */
    fun kick(id: String, dirX: Float, dirZ: Float, footSpeed: Float, lift: Float): Boolean {
        if (!canKick(id)) return false
        val p = players.getValue(id)
        Kick.apply(ball, field, dirX, dirZ, footSpeed, lift)
        p.lastKick = time; p.kicks++
        lastToucher = id
        if (mode == Mode.PENALTY) { shotLive = true; shots++ }
        events += BallEvent(BallEventKind.KICK, strength = ball.speed, who = id)
        return true
    }

    /** Yurib to'pni surish (dribling): oyoq doirasi to'pga tegsa to'p o'yinchi tezligida itariladi. */
    private fun touch(p: Player) {
        if (ball.y > 0.35f) return
        val footR = 0.22f
        val dx = ball.x - p.x; val dz = ball.z - p.z
        val d = hypot(dx, dz); val minD = footR + field.ballR
        if (d >= minD || d < 1e-4f) return
        val nx = dx / d; val nz = dz / d
        val pv = p.vx * nx + p.vz * nz
        val bv = ball.vx * nx + ball.vz * nz
        ball.x = p.x + nx * minD; ball.z = p.z + nz * minD
        if (pv > 0.15f && bv < pv * 1.15f + 0.2f) {
            val add = pv * 1.15f + 0.2f - bv
            ball.vx += nx * add; ball.vz += nz * add
            if (lastToucher != p.id) events += BallEvent(BallEventKind.TOUCH, strength = add, who = p.id)
            lastToucher = p.id
            if (mode == Mode.PENALTY && !shotLive && add > 1.5f) { shotLive = true; shots++ }
        } else if (bv < 0) {
            // To'p o'yinchiga urildi — qaytadi.
            ball.vx -= 1.5f * bv * nx; ball.vz -= 1.5f * bv * nz
        }
    }

    fun update(dt: Float) {
        if (phase == Phase.READY || phase == Phase.OVER) return
        phaseT += dt
        if (phase == Phase.GOAL) {
            BallPhysics.step(ball, field, dt, ArrayList(), goalOpen = false, goals = goals)
            if (phaseT > 2.2f) { if (isOver()) { phase = Phase.OVER; phaseT = 0f } else { resetBall(); phase = Phase.PLAY; phaseT = 0f } }
            return
        }
        time += dt
        for (p in players.values) if (p.bot) botStep(p, dt)
        for (p in players.values) touch(p)
        val ev = ArrayList<BallEvent>()
        for (k in keepers) { k.update(ball, field, dt, rnd); k.collide(ball, field, ev) }
        BallPhysics.step(ball, field, dt, ev, goals = goals)
        for (e in ev) {
            events += e
            if (e.kind == BallEventKind.GOAL) onGoal(e.side)
            if (e.kind == BallEventKind.SAVE && mode == Mode.PENALTY) { phase = Phase.GOAL; phaseT = 0f; lastGoalSide = -1 }
        }
        if (phase != Phase.PLAY) return
        when (mode) {
            Mode.PENALTY -> if (shotLive && (ball.groundSpeed < 0.25f || ball.z > -field.halfL + field.spot + 1.5f)) {
                // Zarba darvozaga yetmadi yoki qaytdi.
                events += BallEvent(BallEventKind.OUT); phase = Phase.GOAL; phaseT = 1.0f; lastGoalSide = -1
            }
            Mode.DRILL -> checkGate()
            else -> {}
        }
        if (isOver()) { phase = Phase.OVER; phaseT = 0f }
    }

    private var prevSide = 0f
    private fun checkGate() {
        // Darvoza (ikki konus) chizig'ini to'p kesib o'tdi.
        val c = cos(gateYaw); val s = sin(gateYaw)
        val lx = (ball.x - gateX) * c + (ball.z - gateZ) * s   // konuslar bo'ylab
        val lz = -(ball.x - gateX) * s + (ball.z - gateZ) * c  // ko'ndalang
        if (abs(lx) < gateHalf && prevSide != 0f && (lz > 0) != (prevSide > 0) && abs(lz) < 0.5f) {
            gates++; score[0]++
            events += BallEvent(BallEventKind.GOAL, 0, ball.speed)
            newGate(); prevSide = 0f; return
        }
        prevSide = if (abs(lx) < gateHalf + 0.3f) lz else 0f
    }

    private fun onGoal(side: Int) {
        lastGoalSide = side
        // A darvoza (side 0) ga gol — 0-jamoa urgan.
        val team = if (side == 0) 0 else 1
        score[team]++
        lastToucher?.let { players[it]?.let { p -> if (p.team == team) p.goals++ } }
        phase = Phase.GOAL; phaseT = 0f
    }

    fun isOver(): Boolean = when (mode) {
        Mode.PENALTY -> phase == Phase.GOAL && shots >= shotsPerSet && phaseT > 2f
        Mode.DRILL -> time >= duration
        else -> score.any { it >= goalsToWin } || time >= duration
    }

    // ── Bot o'yinchi ──
    private val botSpeed get() = floatArrayOf(1.1f, 1.6f, 2.2f, 2.9f)[level.coerceIn(0, 3)]
    private val botKick get() = floatArrayOf(3.5f, 4.5f, 5.5f, 6.5f)[level.coerceIn(0, 3)]
    private val botAim get() = floatArrayOf(0.5f, 0.32f, 0.18f, 0.1f)[level.coerceIn(0, 3)]

    private fun botStep(p: Player, dt: Float) {
        // Bot +Z dagi darvozaga hujum qiladi (1-jamoa), o'z darvozasi −Z.
        val goalZ = if (p.team == 1) field.halfL else -field.halfL
        val ownZ = -goalZ
        val (rx, rz) = BallPhysics.restPoint(ball, field)
        val tx0 = (ball.x + rx) / 2; val tz0 = (ball.z + rz) / 2
        // To'pning orqasidan kelish nuqtasi (darvozaga qarama-qarshi tomonda).
        val ax = 0f - tx0; val az = goalZ - tz0
        val al = max(hypot(ax, az), 1e-3f)
        val behindX = tx0 - ax / al * 0.35f; val behindZ = tz0 - az / al * 0.35f
        // Raqib to'pga juda yaqin va bot o'z darvozasidan uzoq — himoyaga qaytish.
        val human = players.values.firstOrNull { !it.bot }
        val hd = human?.let { hypot(it.x - ball.x, it.z - ball.z) } ?: 99f
        val humanNear = hd < 1.2f && human!!.speed > 0.4f && hd < hypot(p.x - ball.x, p.z - ball.z) - 0.5f
        val (gx, gz) = if (humanNear) {
            // Darvoza va to'p orasida turish.
            val k = 0.35f
            ball.x * (1 - k) to (ball.z * (1 - k) + ownZ * k)
        } else behindX to behindZ
        val dx = gx - p.x; val dz = gz - p.z
        val d = hypot(dx, dz)
        val sp = botSpeed * (if (d < 0.4f) d / 0.4f else 1f)
        val nvx = if (d > 1e-3f) dx / d * sp else 0f; val nvz = if (d > 1e-3f) dz / d * sp else 0f
        val a = min(1f, dt * 4f)
        p.vx += (nvx - p.vx) * a; p.vz += (nvz - p.vz) * a
        p.x = (p.x + p.vx * dt).coerceIn(-field.halfW, field.halfW)
        p.z = (p.z + p.vz * dt).coerceIn(-field.halfL, field.halfL)
        p.run += hypot(p.vx, p.vz) * dt
        // Zarba: to'p yonida va darvoza tomonga qarab turibdi.
        val bd = hypot(ball.x - p.x, ball.z - p.z)
        val facing = ((ball.x - p.x) * ax + (ball.z - p.z) * az) / (max(bd, 1e-3f) * al)
        val distGoal = abs(goalZ - ball.z)
        if (bd < 0.45f && facing > 0.6f && time - p.lastKick > 0.8f) {
            val aim = (rnd.nextFloat() * 2 - 1) * field.goalHalfW * (0.6f + botAim * 2)
            val kx = aim - ball.x; val kz = goalZ - ball.z
            val power = if (distGoal < field.halfL * 0.9f) botKick else botKick * 0.55f
            Kick.apply(ball, field, kx, kz, power * (0.85f + rnd.nextFloat() * 0.3f), rnd.nextFloat() * 0.15f)
            p.lastKick = time; p.kicks++; lastToucher = p.id
            events += BallEvent(BallEventKind.KICK, strength = ball.speed, who = p.id)
        }
    }

    // ── Tarmoq ──
    fun snapshot(): String = buildString {
        append(phase.ordinal).append(',').append(fmt(time)).append(',').append(fmt(phaseT)).append(',')
        append(score[0]).append(',').append(score[1]).append(',').append(lastGoalSide).append(';')
        append(fmt(ball.x)).append(',').append(fmt(ball.y)).append(',').append(fmt(ball.z)).append(',')
        append(fmt(ball.vx)).append(',').append(fmt(ball.vy)).append(',').append(fmt(ball.vz)).append(';')
        append(players.values.joinToString("|") { "${it.id}:${it.team}:${fmt(it.x)}:${fmt(it.z)}:${it.goals}:${if (it.bot) 1 else 0}" })
    }

    fun applySnapshot(s: String, me: String) {
        val parts = s.split(';')
        if (parts.size < 3) return
        val a = parts[0].split(','); val b = parts[1].split(',')
        phase = Phase.entries[a[0].toInt()]; time = a[1].toFloat(); phaseT = a[2].toFloat()
        score[0] = a[3].toInt(); score[1] = a[4].toInt(); lastGoalSide = a[5].toInt()
        ball.x = b[0].toFloat(); ball.y = b[1].toFloat(); ball.z = b[2].toFloat()
        ball.vx = b[3].toFloat(); ball.vy = b[4].toFloat(); ball.vz = b[5].toFloat()
        if (parts[2].isNotEmpty()) for (e in parts[2].split('|')) {
            val f = e.split(':'); if (f.size < 6) continue
            val p = players.getOrPut(f[0]) { Player(f[0], f[0], f[1].toInt(), f[5] == "1") }
            p.team = f[1].toInt(); p.goals = f[4].toInt()
            if (f[0] != me) { p.x = f[2].toFloat(); p.z = f[3].toFloat() }
        }
    }

    /** Mijoz tomonda to'pni oraliq kadrlarda davom ettirish (keyingi holat kelguncha). */
    fun extrapolate(dt: Float) {
        if (phase == Phase.PLAY) BallPhysics.step(ball, field, dt, ArrayList(), goals = goals)
    }

    private fun fmt(v: Float) = ((v * 1000).toInt() / 1000f).toString()

    companion object {
        fun yawTo(dx: Float, dz: Float) = atan2(-dx, -dz)
    }
}

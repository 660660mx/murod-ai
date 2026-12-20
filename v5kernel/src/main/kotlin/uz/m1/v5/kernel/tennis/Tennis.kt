package uz.m1.v5.kernel.tennis

import uz.m1.v5.kernel.Vec3
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Stol tennisi (R-404). Metrlarda, stol markazi (0, 0.76, 0): o'yinchi +Z tomonda, raqib −Z.
 * Haqiqiy o'lchamlar: stol 2.74 × 1.525, to'r 15.25 sm, to'p 40 mm, 2.7 g.
 */
object Table {
    const val L = 1.37f        // yarim uzunlik
    const val W = 0.7625f      // yarim kenglik
    const val H = 0.76f
    const val NET = 0.1525f
    const val R = 0.02f
    const val PADDLE_R = 0.085f
    fun onTable(x: Float, z: Float) = abs(x) <= W && abs(z) <= L
}

class Ball(var p: Vec3 = Vec3(0f, 1f, 0f), var v: Vec3 = Vec3.ZERO, var w: Vec3 = Vec3.ZERO) {
    fun copy() = Ball(p, v, w)
    /** Ko'zgu: raqib telefonida stol teskari. */
    fun mirrored() = Ball(Vec3(-p.x, p.y, -p.z), Vec3(-v.x, v.y, -v.z), Vec3(-w.x, w.y, -w.z))
}

/** Bir qadamdagi hodisa. */
enum class BallEvent { NONE, TABLE_NEAR, TABLE_FAR, NET, FLOOR }

object Physics {
    private const val G = 9.81f
    private const val DRAG = 0.14f
    private const val MAGNUS = 0.0035f

    /** [dt] ichida to'pni suradi (ichki kichik qadamlar). @return qadamda bo'lgan hodisa. */
    fun step(b: Ball, dt: Float): BallEvent {
        var ev = BallEvent.NONE
        val n = max(1, (dt / 0.002f).toInt())
        val h = dt / n
        repeat(n) {
            val sp = b.v.length()
            val m = cross(b.w, b.v)
            val a = Vec3(-DRAG * sp * b.v.x + MAGNUS * m.x, -G - DRAG * sp * b.v.y + MAGNUS * m.y, -DRAG * sp * b.v.z + MAGNUS * m.z)
            b.v = b.v + a * h
            val prev = b.p
            b.p = b.p + b.v * h
            // To'r: z = 0 tekisligini kesib o'tsa va past bo'lsa.
            if ((prev.z > 0) != (b.p.z > 0) && b.p.y - Table.R < Table.H + Table.NET && b.p.y > Table.H - 0.02f && abs(b.p.x) < Table.W + 0.15f) {
                b.p = Vec3(b.p.x, b.p.y, if (prev.z > 0) Table.R else -Table.R)
                b.v = Vec3(b.v.x * 0.3f, b.v.y * 0.3f, -b.v.z * 0.15f)
                b.w = b.w * 0.3f
                if (ev == BallEvent.NONE) ev = BallEvent.NET
            }
            // Stol
            if (b.v.y < 0 && b.p.y - Table.R <= Table.H && prev.y - Table.R >= Table.H - 0.01f && Table.onTable(b.p.x, b.p.z)) {
                b.p = Vec3(b.p.x, Table.H + Table.R, b.p.z)
                // Aylanish: yuqori aylanish (topspin) to'pni oldinga tezlatadi, pastki — sekinlatadi.
                val spinX = b.w.x; val spinZ = b.w.z
                // Tegish nuqtasi sirpanishiga qarshi ishqalanish: Δvx ∝ −ωz·R, Δvz ∝ +ωx·R.
                b.v = Vec3(b.v.x * 0.85f - spinZ * Table.R * 0.35f, -b.v.y * 0.89f, b.v.z * 0.85f + spinX * Table.R * 0.35f)
                b.w = b.w * 0.6f
                ev = if (b.p.z > 0) BallEvent.TABLE_NEAR else BallEvent.TABLE_FAR
            }
            if (b.p.y < Table.R && b.v.y < 0) {
                b.p = Vec3(b.p.x, Table.R, b.p.z); b.v = Vec3(b.v.x * 0.7f, -b.v.y * 0.6f, b.v.z * 0.7f)
                if (ev == BallEvent.NONE) ev = BallEvent.FLOOR
            }
        }
        return ev
    }

    fun cross(a: Vec3, b: Vec3) = Vec3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)

    /**
     * Berilgan nuqtadan [target] (stol ustida) ga [flight] soniyada tushadigan boshlang'ich tezlik (otish usuli bilan).
     */
    fun solve(from: Vec3, target: Vec3, flight: Float, spin: Vec3): Vec3 {
        var v = Vec3((target.x - from.x) / flight, (target.y - from.y) / flight + 0.5f * G * flight, (target.z - from.z) / flight)
        repeat(12) {
            val b = Ball(from, v, spin)
            var t = 0f
            while (t < flight) { stepFree(b, 0.004f); t += 0.004f }
            val err = target - b.p
            v = v + Vec3(err.x / flight, err.y / flight, err.z / flight) * 0.9f
        }
        return v
    }

    /**
     * [solve] kabi, lekin to'p to'rdan kamida [margin] baland o'tishi kafolatlanadi:
     * kerak bo'lsa uchish vaqti uzaytiriladi (yoyroq zarba).
     */
    fun solveClear(from: Vec3, target: Vec3, speed: Float, spin: Vec3, margin: Float = 0.04f): Vec3 {
        val dist = hypot(target.x - from.x, target.z - from.z)
        var flight = dist / speed
        var v = solve(from, target, flight, spin)
        repeat(8) {
            if (netClearance(from, v, spin) >= margin) return v
            flight *= 1.12f
            v = solve(from, target, flight, spin)
        }
        return v
    }

    /** To'r tekisligida to'p to'r ustidan qancha baland (manfiy — tegadi). */
    fun netClearance(from: Vec3, v: Vec3, spin: Vec3): Float {
        if ((from.z > 0) == (from.z + v.z > 0) && abs(v.z) < 1e-3f) return 1f
        val b = Ball(from, v, spin)
        var t = 0f
        while (t < 2f) {
            val pz = b.p.z
            stepFree(b, 0.003f); t += 0.003f
            if ((pz > 0) != (b.p.z > 0)) return b.p.y - Table.R - (Table.H + Table.NET)
        }
        return 1f
    }

    /** Stol va to'rsiz harakat (yechish uchun). */
    private fun stepFree(b: Ball, h: Float) {
        val sp = b.v.length()
        val m = cross(b.w, b.v)
        val a = Vec3(-DRAG * sp * b.v.x + MAGNUS * m.x, -G - DRAG * sp * b.v.y + MAGNUS * m.y, -DRAG * sp * b.v.z + MAGNUS * m.z)
        b.v = b.v + a * h
        b.p = b.p + b.v * h
    }

    /**
     * Raketka urishi: to'p raketka diski (markaz [pp], normal [n], tezlik [pv]) ga yetdimi.
     * @return yangi to'p holati yoki null.
     */
    fun paddleHit(b: Ball, prevP: Vec3, pp: Vec3, n: Vec3, pv: Vec3, reach: Float = Table.PADDLE_R): Boolean {
        // Tekislikka nisbatan ishorali masofa.
        val d0 = (prevP - pp).dot(n); val d1 = (b.p - pp).dot(n)
        val close = abs(d1) < 0.05f
        if (!((d0 > 0 && d1 <= 0.02f) || close)) return false
        val rel = b.v - pv
        if (rel.dot(n) > 0) return false   // uzoqlashmoqda
        val t = if (d0 - d1 != 0f) (d0 / (d0 - d1)).coerceIn(0f, 1f) else 1f
        val hitP = prevP + (b.p - prevP) * t
        val off = hitP - pp - n * ((hitP - pp).dot(n))
        if (off.length() > reach + Table.R) return false
        val vn = n * rel.dot(n)
        val vt = rel - vn
        val out = vt * 0.55f - vn * 0.88f + pv
        b.w = b.w * 0.2f + cross(n, vt) * 25f
        b.v = out
        b.p = hitP + n * (Table.R + 0.005f)
        return true
    }
}

/**
 * O'yinchi zarbasiga yordam (bosqich bilan kamayadi): yo'nalish va kuch o'yinchiniki qoladi,
 * tushish nuqtasi stol tomon tortiladi va to'p to'rdan o'tishi kafolatlanadi. [k] 0..1.
 */
object Assist {
    fun apply(ball: Ball, k: Float) {
        if (k <= 0f) return
        val raw = ball.v
        val speed = raw.length().coerceIn(3.5f, 9f)
        val f = ((speed - 3.5f) / 5.5f).coerceIn(0f, 1f)
        val tz = -Table.L * (0.35f + 0.45f * f)
        val dirX = if (raw.z < -0.5f) raw.x / -raw.z else 0f
        val xRaw = ball.p.x + dirX * (ball.p.z - tz)
        val tx = xRaw.coerceIn(-Table.W * 0.9f, Table.W * 0.9f) * k + xRaw * (1 - k)
        val ideal = Physics.solveClear(ball.p, Vec3(tx, Table.H + Table.R, tz), speed, ball.w)
        var v = raw * (1 - k) + ideal * k
        var guard = 0
        while (Physics.netClearance(ball.p, v, ball.w) < 0.02f && guard++ < 12) v = Vec3(v.x, v.y + 0.12f, v.z)
        ball.v = v
    }
}

/** Raqib (bot) sozlamalari — bosqich bilan qiyinlashadi. */
data class Opponent(
    val name: String,
    val reactionS: Float,
    val moveSpeed: Float,
    val shotSpeed: Float,     // o'rtacha uchish tezligi, m/s
    val spin: Float,          // rad/s
    val aimWidth: Float,      // 0..1: stol chetiga qanchalik yaqin otadi
    val errorRate: Float,     // xato urish ehtimoli
    val assist: Float,        // o'yinchi zarbasiga yordam (0..1)
    val pointsToWin: Int,
)

object Stages {
    val list = listOf(
        Opponent("Yangi boshlovchi Ali", 0.45f, 1.2f, 4.5f, 0f, 0.2f, 0.25f, 0.75f, 5),
        Opponent("Sardor", 0.4f, 1.5f, 5f, 10f, 0.3f, 0.2f, 0.65f, 5),
        Opponent("Malika", 0.35f, 1.8f, 5.5f, 20f, 0.4f, 0.17f, 0.55f, 7),
        Opponent("Jasur", 0.32f, 2.1f, 6f, 30f, 0.45f, 0.14f, 0.5f, 7),
        Opponent("Dilnoza", 0.3f, 2.4f, 6.5f, 45f, 0.5f, 0.12f, 0.45f, 7),
        Opponent("Bekzod", 0.27f, 2.7f, 7f, 60f, 0.6f, 0.1f, 0.4f, 11),
        Opponent("Nigora", 0.25f, 3f, 7.5f, 75f, 0.65f, 0.08f, 0.35f, 11),
        Opponent("Usta Rustam", 0.22f, 3.3f, 8f, 90f, 0.7f, 0.06f, 0.3f, 11),
        Opponent("Chempion Sevara", 0.2f, 3.6f, 8.8f, 110f, 0.8f, 0.05f, 0.25f, 11),
        Opponent("Afsona Temur", 0.17f, 4f, 9.5f, 130f, 0.9f, 0.035f, 0.2f, 11),
    )
}

/**
 * O'yin holati: hisob, uzatish, to'p va qoidalar. Raqib bot yoki tarmoqdagi odam.
 * Qoidalar: uzatish raqib tomoniga tushishi kerak; keyin har tomonda bir sakrashdan keyin urish; havoda urish — xato.
 */
class TennisMatch(val opp: Opponent, private val rnd: Random = Random.Default, val botOpponent: Boolean = true, val firstServer: Side = Side.ME) {
    companion object {
        /** Fizika qadami (s): 250 Hz. */
        const val SUB = 0.004f
    }

    enum class State { SERVE_WAIT, RALLY, POINT_OVER, OVER }
    enum class Side { ME, OPP }

    val ball = Ball()
    var state = State.SERVE_WAIT; private set
    var myScore = 0; private set
    var oppScore = 0; private set
    var server = Side.ME; private set
    var lastHitter: Side? = null; private set
    var bouncesNear = 0; private set
    var bouncesFar = 0; private set
    var pointWinner: Side? = null; private set
    var pointReason = ""; private set
    var stateTime = 0f; private set
    var rally = 0; private set
    var longestRally = 0; private set
    var myHits = 0; private set
    private var t = 0f
    /** Tarmoq o'yini: ochkoni faqat qabul qiluvchi tomon hal qiladi (ikki telefonda bir xil natija). */
    var remoteJudge = false
    /** Ochko berilganda (tarmoqqa yuborish uchun). */
    var onPoint: ((Side, String) -> Unit)? = null
    /** O'yinchi zarbasi tanildi (turi, tezligi, aylanishi). */
    var onMyShot: ((Shot) -> Unit)? = null
    /** Raketka markazi zarba vaqtida qaysi tomonda bo'lsa forhend: tana markazi X (o'yin koordinatasi). */
    var bodyX = 0f
    /** Raketka qamrovi (m): AR'da telefon-raketka uchun kattaroq (kuzatuv silliqlanishi va kechikishi uchun). */
    var reach = Table.PADDLE_R * 1.25f
    val stats = ShotStats()
    /** Mening to'plarim raqib tomonida qayerga tushdi (x, z juftlari) — o'yin oxirida issiqlik xaritasi. */
    val landings = ArrayList<Float>()
    var lastShot: Shot? = null; private set
    private var lastPaddle: Vec3? = null
    private var myShotPending = false

    // Bot raketkasi
    var oppPaddle = Vec3(0f, 1.0f, -Table.L - 0.3f)
    private var oppTarget = oppPaddle
    private var oppReactAt = 0f
    private var oppPlannedHit = false
    private var oppWillErr = false

    val winner: Side? get() = when {
        myScore >= opp.pointsToWin && myScore - oppScore >= 2 -> Side.ME
        oppScore >= opp.pointsToWin && oppScore - myScore >= 2 -> Side.OPP
        else -> null
    }

    /** Uzatuvchi: har 2 ochkoda almashadi, 10:10 dan keyin har ochkoda. */
    private fun serverFor(total: Int, deuce: Boolean): Side {
        val turn = if (deuce) total else total / 2
        val other = if (firstServer == Side.ME) Side.OPP else Side.ME
        return if (turn % 2 == 0) firstServer else other
    }

    fun start() { myScore = 0; oppScore = 0; longestRally = 0; myHits = 0; stats.reset(); landings.clear(); preparePoint() }

    private fun preparePoint() {
        val total = myScore + oppScore
        val deuceAt = opp.pointsToWin - 1
        server = serverFor(total, myScore >= deuceAt && oppScore >= deuceAt)
        state = State.SERVE_WAIT; stateTime = 0f
        lastHitter = null; bouncesNear = 0; bouncesFar = 0; rally = 0
        pointWinner = null; myShotPending = false
        holdBallForServe()
    }

    private fun holdBallForServe() {
        if (server == Side.ME) ball.p = Vec3(0f, Table.H + 0.35f, Table.L + 0.15f)
        else ball.p = Vec3(0f, Table.H + 0.35f, -Table.L - 0.15f)
        ball.v = Vec3.ZERO; ball.w = Vec3.ZERO
    }

    /** O'yinchi uzatish uchun to'pni yuqoriga otadi (tugma yoki qo'lni ko'tarish). */
    fun toss() {
        if (state != State.SERVE_WAIT || server != Side.ME) return
        ball.v = Vec3(0f, 2.2f, 0f)
        state = State.RALLY; stateTime = 0f
    }

    /** Har kadr: to'p, bot, qoidalar. [paddle] — o'yinchi raketkasi (markaz, normal, tezlik). */
    fun update(dt: Float, paddle: Vec3, normal: Vec3, paddleVel: Vec3) {
        t += dt; stateTime += dt
        if (state != State.RALLY) lastPaddle = paddle
        when (state) {
            State.SERVE_WAIT -> {
                if (server == Side.OPP && botOpponent && stateTime > 1.2f) oppServe()
                else if (server == Side.ME) ball.p = Vec3(paddle.x.coerceIn(-0.5f, 0.5f), Table.H + 0.35f, Table.L + 0.15f)
                if (botOpponent) moveOpp(dt, Vec3(0f, 1.0f, -Table.L - 0.3f))
                return
            }
            State.POINT_OVER -> {
                Physics.step(ball, dt)
                if (stateTime > 1.6f) { if (winner != null) state = State.OVER else preparePoint() }
                return
            }
            State.OVER -> return
            State.RALLY -> {}
        }
        // Qat'iy kichik qadamlar (≤ 4 ms): tez raketka va tez to'p bir-biridan "sakrab o'tib" ketmaydi —
        // raketka shu kadr ichida oldingi joyidan hozirgisiga chiziqli siljiydi va har qadamda tekshiriladi.
        val n = max(1, kotlin.math.ceil(dt / SUB).toInt())
        val h = dt / n
        val lp = lastPaddle ?: paddle
        lastPaddle = paddle
        for (i in 1..n) {
            val pp = lp + (paddle - lp) * (i.toFloat() / n)
            val prev = ball.p
            val ev = Physics.step(ball, h)
            // O'yinchi urishi
            val toward = ball.v.z > 0 || ball.p.z > Table.L
            if (toward && lastHitter != Side.ME) {
                val vIn = ball.v
                if (Physics.paddleHit(ball, prev, pp, normal, paddleVel, reach)) {
                    val serve = lastHitter == null
                    onHit(Side.ME)
                    if (state == State.RALLY && opp.assist > 0f) assist()
                    if (state == State.RALLY) {
                        val shot = Shots.classify(paddleVel, vIn, ball.v, ball.w, serve, pp.x >= bodyX)
                        lastShot = shot; stats.add(shot); myShotPending = true
                        onMyShot?.invoke(shot)
                    }
                }
            }
            if (state != State.RALLY) return
            if (ev == BallEvent.TABLE_FAR && myShotPending && lastHitter == Side.ME) { stats.landed++; landings += ball.p.x; landings += ball.p.z; myShotPending = false }
            handleEvent(ev)
            if (state != State.RALLY) return
            if (botOpponent) botPlay(h, prev)
            if (state != State.RALLY) return
            // To'p uzoqlashib ketdi (yerga tushmasdan) yoki juda past.
            if (abs(ball.p.z) > 4.5f || abs(ball.p.x) > 3.5f) { outOfPlay(); return }
            if (server == Side.ME && lastHitter == null && ball.p.y < Table.H - 0.05f) { point(Side.OPP, "Uzatish o'tmadi"); return }
        }
    }

    private fun onHit(by: Side) {
        // Havoda urish (o'z tomonida sakramasdan): uzatishdan keyingi birinchi zarba bundan mustasno.
        val needBounce = lastHitter != null
        val bounced = if (by == Side.ME) bouncesNear > 0 else bouncesFar > 0
        if (needBounce && !bounced && Table.onTable(ball.p.x, ball.p.z * 0.98f)) { point(if (by == Side.ME) Side.OPP else Side.ME, "Havoda urildi"); return }
        lastHitter = by
        bouncesNear = 0; bouncesFar = 0
        rally++
        if (by == Side.ME) myHits++
        longestRally = max(longestRally, rally)
    }

    /**
     * O'yinchi zarbasiga yordam (bosqich bilan kamayadi): yo'nalish va kuch o'yinchiniki qoladi,
     * tushish nuqtasi stol tomon tortiladi va to'p to'rdan o'tishi kafolatlanadi.
     */
    private fun assist() = Assist.apply(ball, opp.assist)

    private fun handleEvent(ev: BallEvent) {
        when (ev) {
            BallEvent.TABLE_NEAR -> {
                bouncesNear++
                when {
                    lastHitter == Side.ME -> point(Side.OPP, "O'z tomoningizga tushdi")
                    bouncesNear >= 2 -> point(Side.OPP, "Qaytara olmadingiz")
                }
            }
            BallEvent.TABLE_FAR -> {
                bouncesFar++
                when {
                    lastHitter == Side.OPP -> point(Side.ME, "Raqib o'z tomoniga urdi")
                    bouncesFar >= 2 -> point(Side.ME, "Raqib qaytara olmadi")
                }
            }
            BallEvent.FLOOR, BallEvent.NET -> if (ev == BallEvent.FLOOR) outOfPlay()
            BallEvent.NONE -> {}
        }
    }

    private fun outOfPlay() {
        if (state != State.RALLY) return
        val h = lastHitter
        when {
            h == null -> point(if (server == Side.ME) Side.OPP else Side.ME, "Uzatish o'tmadi")
            h == Side.ME -> if (bouncesFar > 0) point(Side.ME, "Raqib qaytara olmadi") else point(Side.OPP, "Aut")
            else -> if (bouncesNear > 0) point(Side.OPP, "Qaytara olmadingiz") else point(Side.ME, "Raqib autga urdi")
        }
    }

    /** Shu telefon ochkoni hal qiladimi: zarba bo'lmagan bo'lsa — uzatuvchi, aks holda — qabul qiluvchi. */
    fun iDecide() = if (lastHitter == null) server == Side.ME else lastHitter == Side.OPP

    fun point(w: Side, reason: String) {
        if (state != State.RALLY && state != State.SERVE_WAIT) return
        if (remoteJudge && !iDecide()) return
        if (w == Side.ME) myScore++ else oppScore++
        pointWinner = w; pointReason = reason
        state = State.POINT_OVER; stateTime = 0f
        onPoint?.invoke(w, reason)
    }

    /** Tarmoq o'yinida: raqib hisobni yuborganda. */
    fun setScore(me: Int, opp: Int, reason: String, winner: Side) {
        myScore = me; oppScore = opp; pointWinner = winner; pointReason = reason
        state = State.POINT_OVER; stateTime = 0f
    }

    /** Tarmoq o'yinida: raqib urgan to'p keldi (bizning koordinatalarda). */
    fun remoteHit(b: Ball) {
        ball.p = b.p; ball.v = b.v; ball.w = b.w
        if (state == State.SERVE_WAIT) state = State.RALLY
        lastHitter = Side.OPP; bouncesNear = 0; bouncesFar = 0; rally++
        longestRally = max(longestRally, rally)
    }

    // ---------- Bot ----------

    private fun oppServe() {
        state = State.RALLY; stateTime = 0f
        val from = Vec3(oppPaddle.x.coerceIn(-0.4f, 0.4f), Table.H + 0.3f, -Table.L - 0.1f)
        ball.p = from
        val tx = (rnd.nextFloat() * 2 - 1) * Table.W * 0.6f * opp.aimWidth
        val target = Vec3(tx, Table.H + Table.R, Table.L * (0.45f + 0.35f * rnd.nextFloat()))
        val spin = Vec3(opp.spin * (if (rnd.nextBoolean()) 1f else -0.5f), 0f, 0f)
        ball.w = spin
        ball.v = Physics.solveClear(from, target, opp.shotSpeed * 0.8f, spin)
        // Uzatish to'g'ridan raqib tomoniga tushadi (soddalashtirilgan qoida) — oddiy zarba kabi hisoblanadi.
        lastHitter = Side.OPP; bouncesFar = 0; bouncesNear = 0
    }

    private fun botPlay(dt: Float, prev: Vec3) {
        val coming = ball.v.z < 0 && lastHitter != Side.OPP
        if (coming) {
            if (!oppPlannedHit) {
                oppPlannedHit = true
                oppReactAt = t + opp.reactionS
                oppWillErr = rnd.nextFloat() < opp.errorRate * (1f + (ball.v.length() - 5f).coerceAtLeast(0f) * 0.08f)
                oppTarget = predictHitPoint() ?: Vec3(ball.p.x, 1.0f, -Table.L - 0.3f)
            }
            if (t >= oppReactAt) moveOpp(dt, oppTarget)
            // Urish: to'p raketka yonida.
            val crossed = prev.z > oppPaddle.z - 0.02f && ball.p.z <= oppPaddle.z + 0.06f
            if (crossed && hypot(ball.p.x - oppPaddle.x, ball.p.y - oppPaddle.y) < 0.2f && (bouncesFar > 0 || !Table.onTable(ball.p.x, ball.p.z))) oppHit()
        } else {
            oppPlannedHit = false
            moveOpp(dt, Vec3(ball.p.x * 0.4f, 1.0f, -Table.L - 0.35f))
        }
    }

    private fun predictHitPoint(): Vec3? {
        val b = ball.copy()
        var bounced = false
        var tt = 0f
        while (tt < 3f) {
            val ev = Physics.step(b, 0.01f); tt += 0.01f
            if (ev == BallEvent.TABLE_FAR) bounced = true
            if (ev == BallEvent.FLOOR || ev == BallEvent.NET) return null
            if (bounced && (b.v.y < 0 && b.p.y < Table.H + 0.35f || b.p.z < -Table.L - 0.25f)) return b.p
        }
        return null
    }

    private fun moveOpp(dt: Float, target: Vec3) {
        val d = target - oppPaddle
        val l = d.length()
        val step = opp.moveSpeed * dt
        oppPaddle = if (l <= step) target else oppPaddle + d * (step / l)
    }

    private fun oppHit() {
        if (lastHitter == Side.OPP) return
        onHit(Side.OPP)
        if (state != State.RALLY) return
        val from = ball.p
        val tx = (rnd.nextFloat() * 2 - 1) * Table.W * 0.85f * opp.aimWidth
        var tz = Table.L * (0.3f + 0.6f * rnd.nextFloat() * (0.5f + 0.5f * opp.aimWidth))
        var ty = Table.H + Table.R
        if (oppWillErr) {
            // Xato: to'r yoki aut.
            if (rnd.nextBoolean()) { tz = -0.05f; ty = Table.H + 0.05f } else tz = Table.L + 0.35f
        }
        val topspin = rnd.nextFloat() < 0.6f
        // +Z ga uchayotgan to'pda yuqori aylanish ωx > 0.
        val spin = Vec3(if (topspin) opp.spin else -opp.spin * 0.6f, 0f, (rnd.nextFloat() - 0.5f) * opp.spin * 0.4f)
        val speed = opp.shotSpeed * (0.85f + rnd.nextFloat() * 0.3f)
        ball.w = spin
        ball.v = if (oppWillErr) Physics.solve(from, Vec3(tx, ty, tz), hypot(tx - from.x, tz - from.z) / speed, spin)
            else Physics.solveClear(from, Vec3(tx, ty, tz), speed, spin)
        oppPlannedHit = false
    }
}

package uz.m1.v5.kernel.tennis

import uz.m1.v5.kernel.Vec3
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

/**
 * Mashq: to'p otuvchi mashina va nishon. Mashina raqib tomonidan to'p otadi, o'yinchi qaytaradi;
 * to'p raqib tomonidagi nishon doirasiga tushsa — nishon. Moslashuvchan: har 8 nishonda daraja oshadi
 * (tezroq, aylanishliroq, kengroq), ketma-ket 4 ta o'tkazib yuborilsa pasayadi.
 */
class Drill(private val rnd: Random = Random.Default, startLevel: Int = 0) {
    enum class Result { NONE, TARGET, ON_TABLE, MISSED, OWN_SIDE, NET, OUT, VOLLEY }

    val ball = Ball(Vec3(0f, -10f, 0f))
    var level = startLevel.coerceIn(0, MAX_LEVEL); private set
    var inFlight = false; private set
    var feeds = 0; private set
    var returns = 0; private set
    var onTable = 0; private set
    var targets = 0; private set
    var streak = 0; private set
    var bestStreak = 0; private set
    var lastResult = Result.NONE; private set
    /** Oxirgi natijadan beri (s). */
    var resultAge = 99f; private set
    var targetX = 0f; private set
    var targetZ = -Table.L * 0.6f; private set
    val targetR get() = (0.34f - level * 0.035f).coerceAtLeast(0.16f)
    val stats = ShotStats()
    /** O'yinchi to'plari raqib tomonida qayerga tushgani (x, z juftlari) — issiqlik xaritasi uchun. */
    val landings = ArrayList<Float>()
    var reach = Table.PADDLE_R * 1.25f
    var bodyX = 0f
    var onMyShot: ((Shot) -> Unit)? = null
    var onResult: ((Result) -> Unit)? = null

    private var wait = 1.2f
    private var mine = false
    private var nearBounces = 0
    private var lastPaddle: Vec3? = null
    private var misses = 0
    private var levelTargets = 0

    /** Yordam: boshida ko'p, daraja bilan kamayadi. */
    val assist get() = (0.75f - level * 0.09f).coerceAtLeast(0.2f)
    val speed get() = 3.8f + level * 0.65f
    val spin get() = level * 22f

    fun update(dt: Float, paddle: Vec3, normal: Vec3, paddleVel: Vec3) {
        resultAge += dt
        if (!inFlight) {
            lastPaddle = paddle
            wait -= dt
            if (wait <= 0f) feed()
            return
        }
        val n = max(1, ceil(dt / TennisMatch.SUB).toInt())
        val h = dt / n
        val lp = lastPaddle ?: paddle
        lastPaddle = paddle
        for (i in 1..n) {
            val pp = lp + (paddle - lp) * (i.toFloat() / n)
            val prev = ball.p
            val ev = Physics.step(ball, h)
            if (!mine && (ball.v.z > 0 || ball.p.z > Table.L)) {
                val vIn = ball.v
                if (Physics.paddleHit(ball, prev, pp, normal, paddleVel, reach)) {
                    if (nearBounces == 0 && Table.onTable(prev.x, prev.z)) { finish(Result.VOLLEY); return }
                    mine = true; returns++
                    Assist.apply(ball, assist)
                    val shot = Shots.classify(paddleVel, vIn, ball.v, ball.w, false, pp.x >= bodyX)
                    stats.add(shot); onMyShot?.invoke(shot)
                    continue
                }
            }
            when (ev) {
                BallEvent.TABLE_NEAR -> if (mine) { finish(Result.OWN_SIDE); return } else if (++nearBounces >= 2) { finish(Result.MISSED); return }
                BallEvent.TABLE_FAR -> if (mine) {
                    stats.landed++; onTable++
                    landings += ball.p.x; landings += ball.p.z
                    finish(if (hypot(ball.p.x - targetX, ball.p.z - targetZ) <= targetR) Result.TARGET else Result.ON_TABLE); return
                }
                BallEvent.NET -> if (mine) { finish(Result.NET); return }
                BallEvent.FLOOR -> { finish(if (mine) Result.OUT else Result.MISSED); return }
                BallEvent.NONE -> {}
            }
            if (abs(ball.p.z) > 4.5f || abs(ball.p.x) > 3.5f) { finish(if (mine) Result.OUT else Result.MISSED); return }
        }
    }

    private fun feed() {
        feeds++
        mine = false; nearBounces = 0
        val from = Vec3((rnd.nextFloat() - 0.5f) * 0.3f, Table.H + 0.32f, -Table.L - 0.2f)
        val wide = 0.25f + 0.1f * level
        val to = Vec3((rnd.nextFloat() * 2 - 1) * Table.W * wide.coerceAtMost(0.75f), Table.H + Table.R, Table.L * (0.45f + 0.35f * rnd.nextFloat()))
        // +Z ga uchayotgan to'pda yuqori aylanish ωx > 0; ba'zan pastki.
        val w = Vec3(if (rnd.nextFloat() < 0.7f) spin else -spin * 0.7f, 0f, (rnd.nextFloat() - 0.5f) * spin * 0.3f)
        ball.p = from; ball.w = w
        ball.v = Physics.solveClear(from, to, speed, w)
        inFlight = true
    }

    private fun finish(r: Result) {
        inFlight = false
        lastResult = r; resultAge = 0f
        wait = (1.1f - level * 0.08f).coerceAtLeast(0.6f)
        when (r) {
            Result.TARGET -> { targets++; streak++; misses = 0; if (++levelTargets >= 8 && level < MAX_LEVEL) { level++; levelTargets = 0 } }
            Result.ON_TABLE -> { streak++; misses = 0 }
            else -> { streak = 0; if (++misses >= 4 && level > 0) { level--; misses = 0; levelTargets = 0 } }
        }
        bestStreak = max(bestStreak, streak)
        if (r == Result.TARGET || r == Result.ON_TABLE) newTarget()
        onResult?.invoke(r)
    }

    private fun newTarget() {
        targetX = (rnd.nextFloat() * 2 - 1) * (Table.W - targetR - 0.05f).coerceAtLeast(0f)
        targetZ = -(0.35f + rnd.nextFloat() * (Table.L - 0.35f - targetR - 0.05f).coerceAtLeast(0.1f))
    }

    companion object {
        const val MAX_LEVEL = 6
        fun label(r: Result) = when (r) {
            Result.TARGET -> "Nishon!"
            Result.ON_TABLE -> "Stolga tushdi"
            Result.MISSED -> "O'tkazib yubordingiz"
            Result.OWN_SIDE -> "O'z tomoningizga tushdi"
            Result.NET -> "To'rga tegdi"
            Result.OUT -> "Aut"
            Result.VOLLEY -> "Havoda urildi: sakrashini kuting"
            Result.NONE -> ""
        }
    }
}

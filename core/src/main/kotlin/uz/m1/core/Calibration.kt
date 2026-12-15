package uz.m1.core

import kotlin.math.abs
import kotlin.math.sqrt

data class Calibration(
    val handScale: Float = 1f, val swapSides: Boolean = false, val tilt: Float = 0f,
    val reach: Zone = Zone(0.12f, 0.12f, 0.88f, 0.88f), val profile: GestureProfile = GestureProfile(), val neutral: Float = 0.40f,
)

/**
 * Qadam-baqadam kalibrovka. Har qadam qo'l tinch turgan so'nggi o'lchovlardan medianani oladi,
 * shuning uchun bitta yomon kadr natijani buzmaydi.
 */
class CalibrationFlow(private val old: Calibration) {
    enum class Step(val title: String, val hint: String) {
        SIDE("O‘ng qo‘l", "Faqat o‘ng qo‘lingizni kaftini ochib ko‘rsating va qimirlatmay turing."),
        DISTANCE("Masofa", "A4 qog‘ozning uzun tomonini (30 sm) telefon kamerasiga tirang. Kaftingizni qog‘ozning narigi uchida tuting."),
        PINCH("Chimchilash", "Bosh va ko‘rsatkich barmog‘ingizni 5 marta birlashtirib, to‘liq oching."),
        REACH("Ish maydoni", "Ochiq kaftingizni o‘zingizga qulay hududning to‘rt burchagiga olib boring."),
        NEUTRAL("Tinch holat", "Qo‘lingizni charchamaydigan qulay joyda tuting va qimirlatmay turing."),
        DONE("Tayyor", "Kalibrovka saqlandi."),
    }
    var step = Step.SIDE; private set
    /** 0..1 */
    var progress = 0f; private set
    var warning: String? = null; private set
    var result = old; private set
    private val values = ArrayList<Float>()
    private val closed = ArrayList<Float>(); private val open = ArrayList<Float>()
    private var last: Vec3? = null; private var stillMs = 0L; private var lastMs = 0L
    private var low = 9f; private var high = 0f; private var isClosed = false
    private var l = 1f; private var t = 1f; private var r = 0f; private var b = 0f

    fun skip() = next()
    private fun next() {
        step = Step.entries[step.ordinal + 1]
        values.clear(); stillMs = 0; progress = 0f; warning = null; last = null
    }

    /** [tracked] — kadr koordinatalarida, [placed] — masofasi bilan. Orqa kamerada [front] = false. */
    fun update(tracked: List<TrackedHand>, placed: List<SpaceHand>, swapNow: Boolean, scaleNow: Float, pitch: Float, front: Boolean, aspect: Float, nowMs: Long) {
        val dt = (nowMs - lastMs).coerceIn(0, 100); lastMs = nowMs
        if (step == Step.DONE) return
        if (tracked.isEmpty() || placed.isEmpty()) { warning = "Qo‘l ko‘rinmayapti"; return }
        if (step != Step.PINCH && step != Step.REACH && tracked.size > 1) { warning = "Faqat bitta qo‘l ko‘rsating"; return }
        val h = tracked.first(); val s = placed.firstOrNull { it.id == h.id } ?: return
        val c = HandMath.palmCenter(h.points, aspect)
        val move = last?.let { HandMath.dist2(c, it, 1f) } ?: 1f
        last = c
        val still = move < 0.006f
        warning = null
        when (step) {
            Step.SIDE -> hold(still && h.extendedFingers >= 4, dt, 1200, if (h.side == Side.RIGHT) 1f else 0f) { v ->
                result = result.copy(swapSides = if (median(v) > .5f) swapNow else !swapNow)
            }
            Step.DISTANCE -> hold(still, dt, 1500, s.distance) { v ->
                // Masofa qo'l o'lchamiga mutanosib baholanadi, shu nisbat tuzatiladi.
                val k = REFERENCE / median(v)
                if (k in 0.55f..1.8f) result = result.copy(handScale = (scaleNow * k).coerceIn(.6f, 1.6f))
                else { warning = "O‘lchov mos kelmadi, qayta urinib ko‘ring"; values.clear(); stillMs = 0; return@hold false }
                true
            }
            Step.PINCH -> {
                val g = PoseTemplate.pinch(s)
                low = minOf(low, g); high = maxOf(high, g)
                if (!isClosed && g < .35f) { isClosed = true; if (high > .5f) open += high; low = g }
                if (isClosed && g > .6f) { isClosed = false; closed += low; high = g }
                progress = (closed.size / 5f).coerceAtMost(1f)
                if (closed.size >= 5) {
                    result = result.copy(profile = result.profile.copy(
                        pinchClosed = median(closed).coerceIn(.05f, .4f), pinchOpen = (if (open.isEmpty()) .95f else median(open)).coerceIn(.6f, 1.6f)))
                    next()
                }
            }
            Step.REACH -> {
                val x = h.points[Lm.MIDDLE_MCP].x; val y = h.points[Lm.MIDDLE_MCP].y
                l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
                val w = (r - l) / .45f; val hh = (b - t) / .40f
                progress = minOf(1f, minOf(w, hh).coerceAtLeast(0f))
                if (progress >= 1f && still) { result = result.copy(reach = Zone(l.coerceAtLeast(.02f), t.coerceAtLeast(.02f), r.coerceAtMost(.98f), b.coerceAtMost(.98f))); next() }
            }
            Step.NEUTRAL -> hold(still, dt, 1500, s.distance) { v ->
                result = result.copy(neutral = median(v).coerceIn(.15f, .9f), tilt = if (front) pitch.coerceIn(-.7f, .7f) else 0f); true
            }
            Step.DONE -> Unit
        }
    }

    private fun hold(ok: Boolean, dt: Long, need: Long, v: Float, done: (List<Float>) -> Any) {
        if (ok) { stillMs += dt; values += v } else stillMs = maxOf(0, stillMs - dt)
        if (!ok) warning = "Qo‘lni qimirlatmay turing"
        progress = (stillMs / need.toFloat()).coerceAtMost(1f)
        if (stillMs >= need && values.size >= 8 && done(values.toList()) != false) next()
    }

    companion object {
        const val REFERENCE = 0.297f
        fun median(v: List<Float>) = v.sorted()[v.size / 2]
    }
}

/** Realism Testing Studio: har sinov foydalanuvchi ko'rsatmasi asosida o'lchanadi. */
enum class StudioTest(val code: String, val title: String, val hint: String, val seconds: Int) {
    NONE("C", "Soxta qo‘l yo‘q", "Kameraga hech qanday qo‘l ko‘rsatmang.", 5),
    ONE("A", "Bitta qo‘l", "Bitta qo‘lingizni ochiq tuting va sekin qimirlating.", 6),
    TWO("B", "Ikki qo‘l", "Ikkala qo‘lingizni yonma-yon ochiq tuting.", 6),
    JITTER("T", "Kuzatuv barqarorligi", "Bitta qo‘lingizni qimirlatmay turing.", 5),
    LOSS("J", "Yo‘qolish va tiklanish", "Qo‘lni ko‘rsating, kadrdan oling, yana ko‘rsating. 3 marta takrorlang.", 25),
    DEPTH("D", "Masofa", "Kaftni kameradan 30 sm (A4 uzunligi) da tuting, so‘ng 60 sm (ikki A4) ga uzoqlashtiring.", 25),
    OCCLUSION("E", "Old va orqa", "Qo‘lni oyna oldiga, so‘ng oynaning orqasiga olib o‘ting.", 25),
    BUTTON("F", "Tugma bosish", "Ko‘rsatkich barmog‘ingiz bilan tugmaning o‘rtasini 5 marta bosing.", 40),
    GESTURE("I", "Imo-ishoralar", "Yuqorida chiqqan shaklni ko‘rsating.", 60),
    GRAB("G", "Ushlash va ko‘chirish", "Jismni chimchilab ushlang, ko‘taring va qo‘yib yuboring.", 40),
    ROTATE("R", "Aylantirish", "Jismni ushlab, qo‘lingizni kamida 45° buring.", 40),
    DUAL("H", "Ikki qo‘l bilan kattalashtirish", "Jismni ikki qo‘l bilan ushlab kattalashtiring.", 40),
    SHADOW("S", "Soya va yorug‘lik", "Qo‘lni oynaga yaqinlashtiring: soya o‘tkirlashishi, uzoqlashsa yumshashi kerak.", 12),
    SPEED("L", "Tezlik va kechikish", "Qo‘lingizni 10 soniya davomida tez-tez qimirlating.", 10),
}

data class StudioResult(val test: StudioTest, val passed: Boolean?, val value: String)

/** Bitta sinovni boshqaradi. Aniqlik foizlari faqat so'ralgan harakatga nisbatan hisoblanadi. */
class StudioRun(val test: StudioTest, private val startMs: Long) {
    class Frame(
        val hands: List<SpaceHand>, val states: Map<Int, HandState>, val nowMs: Long, val fps: Float, val latencyMs: Float,
        val dropped: Int, val shadows: Boolean, val window: SpaceWindow?, val view: View3,
        val buttonError: Float?, val heldMove: Float, val heldTurn: Float, val heldScale: Float, val released: Boolean,
    )
    var result: StudioResult? = null; private set
    var prompt: String = test.hint; private set
    val progress get() = p
    private var p = 0f
    private var frames = 0; private var good = 0; private var cycles = 0; private var seen = false; private var lostAt = 0L; private var worst = 0L
    private val track = ArrayList<Vec3>(); private val errors = ArrayList<Float>(); private var ids = HashSet<Int>()
    private var front = false; private var stable = 0L; private var last = startMs; private var stage = 0
    private val measured = ArrayList<Float>(); private val lat = ArrayList<Float>(); private val rates = ArrayList<Float>(); private var drop0 = -1
    private val asks = listOf("Ochiq kaft", "Musht", "Chimchilash", "Musht", "Ochiq kaft", "Chimchilash", "Ochiq kaft", "Musht")
    private var ask = 0; private var askSince = startMs; private var right = 0; private var hold = 0L

    private fun finish(ok: Boolean?, v: String) { result = StudioResult(test, ok, v); p = 1f }

    /** Soya ko'rinishini faqat odam baholaydi. */
    fun judge(ok: Boolean) = finish(ok, if (ok) "Foydalanuvchi tasdiqladi" else "Foydalanuvchi rad etdi")

    fun update(f: Frame) {
        if (result != null) return
        val dt = f.nowMs - last; last = f.nowMs
        val t = f.nowMs - startMs; val limit = test.seconds * 1000L
        val h = f.hands.firstOrNull()
        frames++
        when (test) {
            StudioTest.NONE, StudioTest.ONE, StudioTest.TWO -> {
                val need = if (test == StudioTest.NONE) 0 else if (test == StudioTest.ONE) 1 else 2
                p = t / limit.toFloat()
                // Birinchi ikki soniya tayyorlanish uchun.
                if (t < 2000) { frames = 0; return }
                if (f.hands.size == need) good++
                if (f.hands.size > need) errors += 1f
                if (need == 2 && f.hands.size == 2 && f.hands[0].side == f.hands[1].side) errors += 1f
                if (t >= limit) percent(good, frames).let { finish(it >= 90 && errors.isEmpty(), "To‘g‘ri kadrlar $it%, ortiqcha qo‘l ${errors.size} marta") }
            }
            StudioTest.JITTER -> {
                p = t / limit.toFloat()
                if (t > 1500 && h != null) track += h.points[8]
                if (t >= limit) {
                    if (track.size < 30) return finish(false, "Qo‘l yetarlicha ko‘rinmadi")
                    val mm = track.zipWithNext { a, b -> (a - b).length() }.average() * 1000
                    finish(mm < 1.5, "Kadrlar orasidagi titrash ${one(mm)} mm")
                }
            }
            StudioTest.LOSS -> {
                if (h != null) { if (lostAt > 0) { cycles++; lostAt = 0 }; seen = true; if (f.nowMs - h.timeMs > HandPredictor.STALE_MS) worst++ }
                else if (seen && lostAt == 0L) lostAt = f.nowMs
                p = cycles / 3f
                if (cycles >= 3) finish(worst == 0L, "3 marta yo‘qoldi va tiklandi, eski joyda qolmadi") else if (t > limit) finish(false, "Faqat $cycles marta tiklandi")
            }
            StudioTest.DEPTH -> {
                val goal = if (stage == 0) .297f else .594f
                prompt = if (stage == 0) "Kaftni 30 sm (bitta A4) masofada tuting" else "Endi 60 sm (ikkita A4) ga uzoqlashtiring"
                if (h != null) {
                    track += Vec3(h.distance, 0f, 0f)
                    val recent = track.takeLast(45)
                    val spread = recent.maxOf { it.x } - recent.minOf { it.x }
                    val moved = stage == 0 || h.distance > measured[0] * 1.35f
                    stable = if (recent.size == 45 && spread < .03f && moved) stable + dt else 0
                    if (stable > 1200) { measured += CalibrationFlow.median(recent.map { it.x }); errors += abs(measured.last() - goal) * 100; stage++; stable = 0; track.clear() }
                }
                p = stage / 2f
                if (stage == 2) finish(errors.max() < 9f, "Xato: 30 sm da ${one(errors[0].toDouble())} sm, 60 sm da ${one(errors[1].toDouble())} sm (taxminiy baho)")
                else if (t > limit) finish(false, "Qo‘l kerakli masofada tinch turmadi")
            }
            StudioTest.OCCLUSION -> {
                val w = f.window ?: return
                if (h != null) {
                    val q = w.pose.inverse().apply(h.palm.pos)
                    if (abs(q.x) < w.w / 2 && abs(q.y) < w.h / 2) { if (q.z > .02f) front = true else if (q.z < -.02f && front) stage = 1 }
                }
                p = if (stage == 1) 1f else if (front) .5f else 0f
                if (stage == 1) finish(true, "Qo‘l oynaning oldidan orqasiga o‘tdi") else if (t > limit) finish(false, if (front) "Qo‘l oyna ortiga o‘tmadi" else "Qo‘l oyna oldida ko‘rinmadi")
            }
            StudioTest.BUTTON -> {
                f.buttonError?.let { errors += it * 1000 }
                p = errors.size / 5f
                if (errors.size >= 5) finish(errors.average() < 14, "5 marta bosildi, markazdan o‘rtacha ${one(errors.average())} mm") else if (t > limit) finish(false, "${errors.size} marta bosildi")
            }
            StudioTest.GESTURE -> {
                prompt = asks[ask]
                val s = h?.let { f.states[it.id] }
                val shown = when { s == null -> ""; s.pinching -> "Chimchilash"; s.fist -> "Musht"; s.openPalm -> "Ochiq kaft"; else -> "" }
                val wait = f.nowMs - askSince
                hold = if (shown == asks[ask] && wait > 400) hold + dt else 0
                if (hold > 250 || wait > 6000) { if (hold > 250) right++; ask++; askSince = f.nowMs; hold = 0 }
                p = ask / asks.size.toFloat()
                if (ask == asks.size) percent(right, asks.size).let { finish(it >= 85, "Aniqlik $it% ($right/${asks.size})") }
            }
            StudioTest.GRAB -> { p = (f.heldMove / .10f).coerceAtMost(1f); timed(f.heldMove > .10f && f.released, t, limit, "Jism ko‘chirildi va qo‘yib yuborildi", "Jism ko‘chirilmadi") }
            StudioTest.ROTATE -> { p = (f.heldTurn / .78f).coerceAtMost(1f); timed(f.heldTurn > .78f, t, limit, "Jism 45° dan ko‘p burildi", "Jism yetarlicha burilmadi") }
            StudioTest.DUAL -> { p = ((f.heldScale - 1) / .3f).coerceIn(0f, 1f); timed(f.heldScale > 1.3f, t, limit, "Jism 1,3 barobardan ko‘p kattalashdi", "Jism kattalashmadi") }
            StudioTest.SHADOW -> {
                p = (t / limit.toFloat()).coerceAtMost(1f)
                if (!f.shadows) finish(null, "Lite rejimida faqat kontakt soyasi bor. Grafikani oshirib qayta sinang.")
            }
            StudioTest.SPEED -> {
                p = t / limit.toFloat()
                if (drop0 < 0) drop0 = f.dropped
                if (h != null) lat += f.latencyMs
                rates += f.fps
                if (t >= limit) {
                    val l = if (lat.isEmpty()) 999.0 else lat.average()
                    finish(rates.average() > 27 && l < 120, "${rates.average().toInt()} FPS, kechikish ${l.toInt()} ms, tushgan kadr ${f.dropped - drop0}")
                }
            }
        }
    }

    private fun timed(ok: Boolean, t: Long, limit: Long, yes: String, no: String) { if (ok) finish(true, yes) else if (t > limit) finish(false, no) }
    private fun percent(a: Int, b: Int) = if (b == 0) 0 else a * 100 / b
    private fun one(v: Double) = (Math.round(v * 10) / 10.0).toString().replace('.', ',')
}

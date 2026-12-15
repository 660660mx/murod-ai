package uz.m1.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class Calibration(
    val handScale: Float = 1f, val swapSides: Boolean = false, val tilt: Float = 0f,
    val reach: Zone = Zone(0.16f, 0.16f, 0.84f, 0.84f), val profile: GestureProfile = GestureProfile(), val neutral: Float = 0.40f,
    val bones: List<Float> = emptyList(), val tap: Float = 1f, val done: Boolean = false,
)

/**
 * Tez kalibrovka, taxminan 30 soniya, hech qanday buyum kerak emas.
 * Aniq o'lchov ko'z qorachig'idan olinadi: u hamma odamda deyarli bir xil (11,7 mm).
 */
class CalibrationFlow(private val old: Calibration, private val withFace: Boolean = true) {
    enum class Step(val title: String, val hint: String) {
        FACE("Yuzingiz", "Telefonga to‘g‘ri qarab turing."),
        HANDS("Ikki qo‘l", "Ikkala kaftingizni ochib, yuzingizning ikki yonida, yuz bilan bir tekisda tuting."),
        PINCH("Chimchilash", "Bitta qo‘lda bosh va ko‘rsatkich barmoqni 3 marta birlashtirib oching."),
        TAP("Havoda bosish", "Ko‘rsatkich barmoq bilan ekranga qarab, uni 3 marta tez bukib yozing, xuddi tugma bosgandek."),
        REACH("Ish maydoni", "Ko‘rsatkich barmoq bilan yonib turgan nuqtalarga ketma-ket ishora qiling."),
        DONE("Tayyor", "Telefon qo‘lingizga moslashdi."),
    }
    var step = if (withFace) Step.FACE else Step.HANDS; private set
    var progress = 0f; private set
    var warning: String? = null; private set
    var result = old; private set
    /** REACH qadamida yonib turgan nuqta, ekranning 0..1 nuqtasi. */
    val target: Pair<Float, Float>? get() = if (step == Step.REACH) TARGETS[hit] else null
    var headBase: HeadPose? = null; private set
    val total get() = if (withFace) 5 else 4
    val number get() = step.ordinal + if (withFace) 1 else 0

    private val scales = ArrayList<Float>(); private val dist = ArrayList<Float>(); private val heads = ArrayList<HeadPose>(); private var votes = 0
    private val closed = ArrayList<Float>(); private val open = ArrayList<Float>()
    private var low = 9f; private var high = 0f; private var isClosed = false
    private var okMs = 0L; private var lastMs = 0L
    private var hit = 0; private val marks = ArrayList<Vec3>(); private val still = ArrayDeque<Vec3>()
    private val dips = ArrayList<Float>(); private var floor = 1f; private var peak = 0f; private var dipping = false

    fun skip() = next()
    private fun next() { step = Step.entries[min(step.ordinal + 1, Step.DONE.ordinal)]; okMs = 0; progress = 0f; warning = null; if (step == Step.DONE) result = result.copy(done = true) }

    class Input(
        val tracked: List<TrackedHand>, val placed: List<SpaceHand>, val head: HeadPose?, val swapNow: Boolean, val scaleNow: Float, val pitch: Float,
        val front: Boolean, val aspect: Float, val nowMs: Long, val bones: FloatArray? = null,
    )

    fun update(i: Input) {
        val dt = (i.nowMs - lastMs).coerceIn(0, 100); lastMs = i.nowMs
        warning = null
        when (step) {
            Step.FACE -> {
                val h = i.head
                if (h == null) { warning = "Yuzingiz ko‘rinmayapti. Yorug‘roq joyga o‘ting."; okMs = 0; return }
                heads += h; if (heads.size > 40) heads.removeAt(0)
                val calm = heads.size >= 8 && heads.maxOf { it.yaw } - heads.minOf { it.yaw } < .10f
                okMs = if (calm) okMs + dt else 0
                progress = (okMs / 900f).coerceAtMost(1f)
                if (okMs >= 900) {
                    fun m(f: (HeadPose) -> Float) = median(heads.map(f))
                    headBase = HeadPose(m { it.yaw }, m { it.pitch }, m { it.roll }, m { it.x }, m { it.y }, m { it.distance })
                    result = result.copy(tilt = if (i.front) i.pitch.coerceIn(-.7f, .7f) else 0f)
                    next()
                }
            }
            Step.HANDS -> {
                if (i.tracked.size < 2) { warning = if (i.tracked.isEmpty()) "Qo‘llar ko‘rinmayapti" else "Ikkinchi qo‘lingizni ham ko‘rsating"; okMs = max(0, okMs - dt); return }
                if (i.tracked.any { it.extendedFingers < 4 }) { warning = "Barmoqlaringizni yozing"; return }
                // Old kamera kadrida foydalanuvchining o'ng qo'li chapda turadi. Qo'llar kesishmagan bo'lsa, bu aniq belgi.
                val s = i.tracked.sortedBy { it.points[9].x }
                if (s[1].points[9].x - s[0].points[9].x < .2f) { warning = "Qo‘llaringizni kengroq oching"; return }
                val rightHand = if (i.front) s[0] else s[1]
                votes += if (rightHand.side == Side.RIGHT) 1 else -1
                val d = i.placed.map { it.distance }.average().toFloat()
                dist += d
                i.head?.let { scales += i.scaleNow * it.distance / d }
                okMs += dt; progress = (okMs / 1600f).coerceAtMost(1f)
                if (okMs >= 1600 && dist.size >= 10) {
                    // Yuz ko'rinmagan bo'lsa o'lcham o'zgarmaydi: noto'g'ri tuzatishdan ko'ra yaxshi.
                    val k = if (scales.size >= 8) median(scales).takeIf { it in .6f..1.6f } else null
                    result = result.copy(
                        swapSides = if (votes >= 0) i.swapNow else !i.swapNow, handScale = k ?: i.scaleNow,
                        bones = i.bones?.map { b -> b * (k ?: i.scaleNow) / i.scaleNow } ?: result.bones,
                    )
                    next()
                }
            }
            Step.PINCH -> {
                val h = i.placed.minByOrNull { PoseTemplate.pinch(it) } ?: run { warning = "Qo‘l ko‘rinmayapti"; return }
                val g = PoseTemplate.pinch(h)
                low = min(low, g); high = max(high, g)
                if (!isClosed && g < .36f) { isClosed = true; if (high > .5f) open += high; low = g }
                if (isClosed && g > .58f) { isClosed = false; closed += low; high = g }
                progress = (closed.size / 3f).coerceAtMost(1f)
                if (closed.size >= 3) {
                    result = result.copy(profile = result.profile.copy(
                        pinchClosed = median(closed).coerceIn(.05f, .4f), pinchOpen = (if (open.isEmpty()) .95f else median(open)).coerceIn(.6f, 1.6f)))
                    next()
                }
            }
            Step.TAP -> {
                val h = i.placed.minByOrNull { it.curls[1] } ?: run { warning = "Qo‘l ko‘rinmayapti"; return }
                val c = h.curls[1]
                if (!dipping) { floor = if (c < floor) c else lerp(floor, c, .03f); if (c > floor + .09f) { dipping = true; peak = c } }
                else { peak = max(peak, c); if (c < floor + (peak - floor) * .5f) { dipping = false; if (peak - floor > .10f) dips += peak - floor } }
                progress = (dips.size / 3f).coerceAtMost(1f)
                if (dips.size >= 3) { result = result.copy(tap = (.15f / (median(dips) * .55f)).coerceIn(.6f, 1.7f)); next() }
            }
            Step.REACH -> {
                val h = i.tracked.firstOrNull() ?: run { warning = "Qo‘l ko‘rinmayapti"; return }
                val p = h.points[8].let { if (i.front) Vec3(1 - it.x, it.y, 0f) else it }
                still.addLast(p); if (still.size > 12) still.removeFirst()
                val calm = still.size == 12 && still.maxOf { it.x } - still.minOf { it.x } < .022f && still.maxOf { it.y } - still.minOf { it.y } < .022f
                val away = marks.all { m -> abs(m.x - p.x) + abs(m.y - p.y) > .14f }
                okMs = if (calm && away) okMs + dt else 0
                progress = (hit + (okMs / 350f).coerceAtMost(1f)) / TARGETS.size
                if (okMs > 350) {
                    marks += p; hit++; okMs = 0; still.clear()
                    if (hit == TARGETS.size) { hit = 0; result = result.copy(reach = solve() ?: result.reach, neutral = if (i.placed.isEmpty()) result.neutral else median(i.placed.map { it.distance }).coerceIn(.15f, .9f)); next() }
                }
            }
            Step.DONE -> Unit
        }
    }

    /** Ishora qilingan joylar ekran nuqtalariga tushadigan hudud. */
    private fun solve(): Zone? {
        fun fit(a: List<Float>, b: List<Float>): Pair<Float, Float>? { // kadr = p + q * ekran
            val ma = a.average(); val mb = b.average()
            val q = a.indices.sumOf { (a[it] - ma) * (b[it] - mb) } / a.indices.sumOf { (a[it] - ma) * (a[it] - ma) }
            return if (q in .18.. .95) (mb - q * ma).toFloat() to q.toFloat() else null
        }
        val x = fit(TARGETS.map { it.first }, marks.map { it.x }) ?: return null
        val y = fit(TARGETS.map { it.second }, marks.map { it.y }) ?: return null
        return Zone(x.first, y.first, x.first + x.second, y.first + y.second)
    }

    companion object {
        val TARGETS = listOf(.5f to .45f, .2f to .25f, .8f to .25f, .8f to .7f, .2f to .7f)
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

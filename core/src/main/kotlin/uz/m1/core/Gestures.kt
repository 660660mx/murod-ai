package uz.m1.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class Gesture(val title: String) {
    TAP("Ko‘rsatkich bilan bosish"), PINCH("Chimchilash"), DOUBLE_PINCH("Ikki marta chimchilash"), LONG_PRESS("Uzoq ushlash"),
    OPEN_PALM("Ochiq kaft"), FIST("Musht"),
    SWIPE_LEFT("Chapga siltash"), SWIPE_RIGHT("O‘ngga siltash"), SWIPE_UP("Yuqoriga siltash"), SWIPE_DOWN("Pastga siltash"),
}

/** Foydalanuvchining odatiy harakati: chimchilash qanchalik yopiladi va ochiladi, siltash qanchalik tez. */
data class GestureProfile(
    val pinchClosed: Float = 0.22f,
    val pinchOpen: Float = 0.95f,
    val swipeSpeed: Float = 7.5f,
    /** 0,5 — kam sezgir, 2 — juda sezgir. */
    val sensitivity: Float = 1f,
    val falseRate: Float = 0f,
) {
    /** Kaft uzunligiga nisbatan barmoq uchlari masofasi: shundan kichigi — ushlash. */
    val pinchOn get() = (pinchClosed + (pinchOpen - pinchClosed) * (0.16f * sensitivity)).coerceIn(0.18f, 0.5f)
    val pinchOff get() = (pinchOn + 0.16f).coerceAtMost(0.7f)
    val swipeOn get() = (swipeSpeed * 0.62f / sensitivity).coerceIn(3f, 12f)
    /** Xato ko'p bo'lsa, buyruqdan oldin uzoqroq kutiladi. */
    val holdMs get() = (110 + 260 * falseRate).toLong()

    fun encode() = listOf(pinchClosed, pinchOpen, swipeSpeed, sensitivity, falseRate).joinToString(";")
    companion object {
        fun decode(s: String?): GestureProfile {
            val v = s?.split(";")?.mapNotNull { it.toFloatOrNull() }
            return if (v?.size == 5 && v.all { it.isFinite() }) GestureProfile(v[0], v[1], v[2], v[3], v[4]) else GestureProfile()
        }
    }
}

/** Foydalanuvchi yaratgan qo'l shakli. */
data class PoseTemplate(val name: String, val features: List<Float>) {
    fun distance(f: List<Float>): Float {
        var s = 0f
        for (i in features.indices) s += (features[i] - f[i]).let { it * it } * if (i < 5) 1f else 0.6f
        return Math.sqrt((s / features.size).toDouble()).toFloat()
    }
    fun encode() = name.replace("|", " ") + "|" + features.joinToString(";")
    companion object {
        const val MATCH = 0.17f
        fun decode(s: String): PoseTemplate? {
            val f = s.substringAfterLast("|").split(";").mapNotNull { it.toFloatOrNull() }
            return if (f.size == 10 && '|' in s) PoseTemplate(s.substringBeforeLast("|"), f) else null
        }
        /** 5 ta bukilish, 2 ta barmoqlar oralig'i, chimchilash va kaft yo'nalishi. */
        fun features(h: SpaceHand, camera: Pose): List<Float> {
            val s = h.palmSize
            val p = h.points
            val local = camera.rot.inverse()
            val up = local.rotate(h.palm.rot.rotate(Vec3(0f, 1f, 0f)))
            return h.curls + listOf(
                ((p[8] - p[12]).length() / s).coerceAtMost(1.5f), ((p[16] - p[20]).length() / s).coerceAtMost(1.5f),
                pinch(h).coerceAtMost(1.2f), (up.x + 1) / 2, (up.y + 1) / 2,
            )
        }
        fun pinch(h: SpaceHand) = (h.points[4] - h.points[8]).length() / h.palmSize
    }
}

data class HandState(
    val pinching: Boolean, val pinchStrength: Float, val fist: Boolean, val openPalm: Boolean,
    val pointing: Boolean, val custom: String?, val steady: Boolean,
)
data class GestureEvent(val handId: Int, val gesture: Gesture?, val custom: String? = null)

/** Har qo'l uchun alohida holat: chap qo'l o'ng qo'lga xalaqit bermaydi. */
class GestureEngine(var profile: GestureProfile = GestureProfile()) {
    private class S(val born: Long) {
        var pinch = false; var pinchSince = 0L; var lastPinchEnd = -10_000L; var lastPinchStart = -10_000L; var longSent = false
        var pinchAt = ZERO; var pinchMoved = false; var fist = false; var open = false
        var candidate = ""; var since = 0L; var fired = ""
        var last: Vec3? = null; var lastMs = 0L; var velocity = ZERO
        var swipeMs = -10_000L; var travel = ZERO; var minPinch = 9f; var swept = false
    }
    private val states = HashMap<Int, S>()
    val templates = ArrayList<PoseTemplate>()
    var filtered = 0; private set

    fun reset() = states.clear()

    /** Band ([busy]) qo'l — nimadir ushlab turgan qo'l — siltash va shakl buyruqlarini bermaydi. */
    fun update(hands: List<SpaceHand>, nowMs: Long, camera: Pose, busy: Set<Int> = emptySet()): Pair<Map<Int, HandState>, List<GestureEvent>> {
        states.keys.retainAll(hands.map { it.id }.toSet())
        val events = ArrayList<GestureEvent>()
        val out = HashMap<Int, HandState>()
        for (h in hands) {
            val s = states.getOrPut(h.id) { S(nowMs) }
            val dt = (nowMs - s.lastMs) / 1000f
            val at = camera.inverse().apply(h.points[Lm.MIDDLE_MCP])
            val prev = s.last
            if (prev != null && dt > 0) s.velocity = lerp(s.velocity, (at - prev) * (1 / dt), min(1f, dt / 0.05f))
            s.last = at; s.lastMs = nowMs
            // Kadrga endi kirgan qo'l shakli hali ishonchsiz.
            val settled = nowMs - s.born > 250 && h.score > 0.6f

            val gap = PoseTemplate.pinch(h)
            val others = h.curls.drop(2).average().toFloat()
            val fistNow = h.curls.drop(1).all { it > 0.55f } && others > 0.62f
            s.fist = if (s.fist) others > 0.5f && h.curls[1] > 0.45f else fistNow
            val openNow = h.curls.drop(1).all { it < 0.25f } && h.curls[0] < 0.45f && gap > 0.6f
            s.open = if (s.open) h.curls.drop(1).all { it < 0.36f } && gap > 0.5f else openNow

            val was = s.pinch
            s.minPinch = if (gap < profile.pinchOff) min(s.minPinch, gap) else 9f
            s.pinch = !s.fist && settled && if (was) gap < profile.pinchOff else gap < profile.pinchOn
            if (s.pinch && !was) {
                s.pinchSince = nowMs; s.longSent = false; s.pinchMoved = false; s.pinchAt = h.pinchPoint
                if (nowMs - s.lastPinchStart < 520 && nowMs - s.lastPinchEnd > 40) {
                    events += GestureEvent(h.id, Gesture.DOUBLE_PINCH); s.lastPinchStart = -10_000
                } else { events += GestureEvent(h.id, Gesture.PINCH); s.lastPinchStart = nowMs }
            }
            if (!s.pinch && was) s.lastPinchEnd = nowMs
            if (s.pinch) {
                if ((h.pinchPoint - s.pinchAt).length() > 0.02f) s.pinchMoved = true
                if (!s.longSent && !s.pinchMoved && nowMs - s.pinchSince > 650) { s.longSent = true; events += GestureEvent(h.id, Gesture.LONG_PRESS) }
            }

            val speed = Vec3(s.velocity.x, s.velocity.y, 0f).length() / h.palmSize
            val steady = speed < 1.2f
            var custom: String? = null
            if (h.id !in busy && settled && !s.pinch) {
                // Siltash: ochiq kaft, tez va to'g'ri harakat. Qaytish harakati ikkinchi buyruq bo'lmaydi.
                val flat = h.curls.drop(1).count { it < 0.4f } >= 3
                if (flat && speed > profile.swipeOn * 0.6f) s.travel += s.velocity * dt else { s.travel = ZERO; s.swept = false }
                val run = max(abs(s.travel.x), abs(s.travel.y)) / h.palmSize
                if (speed > profile.swipeOn && run > 0.75f && !s.swept && nowMs - s.swipeMs > 650) {
                    val x = abs(s.velocity.x); val y = abs(s.velocity.y)
                    if (max(x, y) > 1.8f * min(x, y)) {
                        events += GestureEvent(h.id, when {
                            x > y && s.velocity.x < 0 -> Gesture.SWIPE_LEFT
                            x > y -> Gesture.SWIPE_RIGHT
                            s.velocity.y > 0 -> Gesture.SWIPE_UP
                            else -> Gesture.SWIPE_DOWN
                        })
                        s.swipeMs = nowMs; s.swept = true
                    } else filtered++
                }
                // Turg'un shakllar: ushlab turilgandagina buyruq.
                if (templates.isNotEmpty()) {
                    val f = PoseTemplate.features(h, camera)
                    custom = templates.map { it to it.distance(f) }.minBy { it.second }.takeIf { it.second < PoseTemplate.MATCH }?.first?.name
                }
                val shape = when {
                    custom != null -> "c:$custom"
                    s.fist -> Gesture.FIST.name
                    s.open && steady -> Gesture.OPEN_PALM.name
                    else -> ""
                }
                if (shape != s.candidate) {
                    if (s.candidate.isNotEmpty() && s.fired != s.candidate) filtered++
                    s.candidate = shape; s.since = nowMs; if (shape.isNotEmpty()) s.fired = ""
                }
                val need = profile.holdMs + if (shape == Gesture.OPEN_PALM.name) 700 else if (custom != null) 450 else 0
                if (shape.isNotEmpty() && s.fired != shape && nowMs - s.since > need) {
                    s.fired = shape
                    events += if (custom != null) GestureEvent(h.id, null, custom) else GestureEvent(h.id, Gesture.valueOf(shape))
                }
            } else { s.candidate = ""; s.travel = ZERO }

            val strength = ((profile.pinchOpen - gap) / (profile.pinchOpen - profile.pinchOn)).coerceIn(0f, 1f)
            val pointing = h.curls[1] < 0.35f && h.curls.drop(2).average() > 0.45
            out[h.id] = HandState(s.pinch, strength, s.fist, s.open, pointing, custom, steady)
        }
        return out to events
    }

    // ---------- O'rganish ----------

    /** Muvaffaqiyatli chimchilashdan odatiy yopilish masofasini o'rganadi. */
    fun learnPinch(closed: Float, open: Float) {
        profile = profile.copy(
            pinchClosed = lerp(profile.pinchClosed, closed.coerceIn(0.05f, 0.4f), 0.15f),
            pinchOpen = lerp(profile.pinchOpen, open.coerceIn(0.6f, 1.6f), 0.15f),
        )
    }

    /** Foydalanuvchi buyruqni bekor qildi (xato) yoki qoldirdi (to'g'ri). */
    fun feedback(wrong: Boolean) {
        val rate = lerp(profile.falseRate, if (wrong) 1f else 0f, 0.15f)
        val s = profile.sensitivity * if (wrong) 0.94f else 1.004f
        profile = profile.copy(falseRate = rate, sensitivity = s.coerceIn(0.6f, 1.6f))
    }
}

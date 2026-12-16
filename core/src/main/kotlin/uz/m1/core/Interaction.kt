package uz.m1.core

import kotlin.math.abs
import kotlin.math.max

class SpaceWindow(val id: Int, var width: Float, var height: Float, var pose: Pose = Pose.IDENTITY) {
    var scale = 1f
    var locked = false
    /** 0 — guruhsiz. Bir guruhdagi oynalar birga ko'chadi. */
    var group = 0
    val w get() = width * scale
    val h get() = height * scale
}

/** Fazodagi haqiqiy bosiladigan tugma. */
class SpaceButton(val id: Int, val pose: Pose, val halfW: Float, val halfH: Float, val travel: Float = 0.010f) {
    var press = 0f; internal set
    internal var armed = false
    internal var fired = false
}

sealed interface SpaceEvent {
    /** Sahifaga barmoq hodisasi; x, y — oynaning chap-yuqori burchagidan 0..1. */
    data class Touch(val window: Int, val phase: Phase, val x: Float, val y: Float) : SpaceEvent
    /** Bitta sahifada ikki qo'l: haqiqiy sensordagi ikki barmoq kabi. */
    data class TwoTouch(val window: Int, val phase: Phase, val x0: Float, val y0: Float, val x1: Float, val y1: Float) : SpaceEvent
    /** Bo'sh joyni ushlab tortish: atrofga qarash, radian. */
    data class Look(val yaw: Float, val pitch: Float) : SpaceEvent
    data class LongPress(val window: Int, val x: Float, val y: Float) : SpaceEvent
    data class Button(val id: Int, val error: Float) : SpaceEvent
    data class Grabbed(val window: Int?, val body: Int?) : SpaceEvent
    data class Released(val window: Int?, val body: Int?) : SpaceEvent
    data class Resized(val window: Int, val width: Float, val height: Float) : SpaceEvent
    enum class Phase { DOWN, MOVE, UP, CANCEL }
}

/** Ko'rsatkich halqasi yoki tegish nuqtasi. */
data class Marker(val at: Vec3, val normal: Vec3, val press: Float, val touching: Boolean)

/**
 * Qo'llar bilan oyna, tugma va jismlar orasidagi aloqa.
 * Ko'z orqali nishonga olinadi: ekranda barmoq ostida nima ko'rinsa, o'sha tanlanadi. Qo'l oyna ortida
 * bo'lsa, u oyna tanlanmaydi.
 */
class Interaction(val physics: Physics) {
    val windows = ArrayList<SpaceWindow>()
    val buttons = ArrayList<SpaceButton>()
    val markers = ArrayList<Marker>()
    /** Oynaning yuqori shu qismi (metr) — sarlavha: undan ushlab ko'chiriladi. */
    var titleHeight = 0.024f
    var cornerSize = 0.030f
    /** true bo'lsa sahifaga tegish uchun barmoq biroz kutishi kerak (tasodifiy bosishga qarshi). */
    var confirmTouch = false
    /** Barmoq uchini oynaga tekkizib bosish; oson rejimda o'chiq, chunki u yerda masofadan bosiladi. */
    var pokeOn = true

    private enum class Kind { WINDOW, RESIZE, CONTENT, BODY, SPACE, DEAD }
    private class Grip(
        val hand: Int, val kind: Kind, val window: SpaceWindow?, val body: Body?, val byFist: Boolean,
        val handStart: Vec3, val palmStart: Quat, val start: Pose, val ratio: Float, val size: Pair<Float, Float>,
    ) { var sent = Vec3(0f, 0f, 0f); var longDone = false; var moved = false; var down = false; var since = 0L; var title: Vec3? = null; var paired = false; var lookAt: Vec3? = null }
    private class Poke { var armed = false; var window: SpaceWindow? = null; var lastZ = 1f; var down = false; var since = 0L; var at = ZERO }
    private class Pair2(
        val a: Grip, val b: Grip, val la: Vec3, val lb: Vec3, val poses: Map<SpaceWindow, Pair<Pose, Float>>, val body: Body?, val bodyPose: Pose,
    )

    private val grips = HashMap<Int, Grip>()
    private val pokes = HashMap<Int, Poke>()
    private val active = HashMap<Int, Boolean>()
    private var pair: Pair2? = null
    private var zoom: Pair<Grip, Grip>? = null
    private val history = ArrayDeque<Map<SpaceWindow, Triple<Pose, Float, Pair<Float, Float>>>>()

    val busyHands: Set<Int> get() = grips.keys + pokes.filterValues { it.down }.keys
    fun gripped(w: SpaceWindow) = grips.values.any { it.window === w && it.kind != Kind.CONTENT }
    fun heldBody(hand: Int): Body? = grips[hand]?.body

    fun remove(w: SpaceWindow) {
        windows -= w
        grips.values.removeAll { it.window === w }
        zoom = null
        pokes.values.forEach { if (it.window === w) { it.window = null; it.down = false } }
        pair = null
        history.clear()
    }

    /** Oxirgi oyna harakatini bekor qiladi. */
    fun undo(): Boolean {
        val last = history.removeLastOrNull() ?: return false
        for ((w, s) in last) { w.pose = s.first; w.scale = s.second; w.width = s.third.first; w.height = s.third.second }
        return true
    }

    private fun remember() {
        history.addLast(windows.associateWith { Triple(it.pose, it.scale, it.width to it.height) })
        if (history.size > 20) history.removeFirst()
    }

    fun update(
        hands: List<SpaceHand>, states: Map<Int, HandState>, view: View3, nowMs: Long, velocity: (Int) -> Vec3,
    ): List<SpaceEvent> {
        val out = ArrayList<SpaceEvent>()
        markers.clear()
        latestMs = nowMs
        val ids = hands.map { it.id }.toSet()
        // Qo'l yo'qolsa: hamma narsa xavfsiz holatga qaytadi, bosilgan tugma bekor bo'ladi.
        for (id in grips.keys - ids) drop(grips.getValue(id), ZERO, out, cancel = true)
        grips.keys.retainAll(ids)
        for ((id, p) in pokes) if (id !in ids && p.down) p.window?.let { out += SpaceEvent.Touch(it.id, SpaceEvent.Phase.CANCEL, p.at.x, p.at.y) }
        pokes.keys.retainAll(ids); active.keys.retainAll(ids)
        if (pair?.let { it.a.hand !in ids || it.b.hand !in ids } == true) pair = null
        if (zoom?.let { it.first.hand !in ids || it.second.hand !in ids } == true) endZoom(out)

        for (h in hands) {
            val st = states[h.id] ?: continue
            val on = st.pinching || st.fist
            val was = active[h.id] ?: false
            active[h.id] = on
            if (on && !was) begin(h, st, view, nowMs, out)
            if (!on && was) grips.remove(h.id)?.let { g ->
                if (zoom?.let { it.first === g || it.second === g } == true) { endZoom(out); latest.remove(h.id); return@let }
                if (pair?.let { it.a === g || it.b === g } == true) endPair(g)
                drop(g, velocity(h.id), out, cancel = false)
            }
        }
        val byId = hands.associateBy { it.id }
        movePair(byId, view)
        for (g in grips.values.toList()) if (zoom?.let { it.first === g || it.second === g } == true) Unit else if (pair?.let { it.a === g || it.b === g } != true) move(g, byId.getValue(g.hand), view, nowMs, out)
        moveZoom(byId, view, out)
        for (h in hands) poke(h, states[h.id] ?: continue, view, nowMs, out)
        pressButtons(hands, out)
        physics.pushers = hands.flatMap { h -> pushers(h, velocity(h.id)) }
        physics.slabs = windows.map { Slab(it.pose, it.w / 2, it.h / 2) }
        return out
    }

    private fun pushers(h: SpaceHand, v: Vec3): List<Pusher> {
        if (grips[h.id]?.body != null) return emptyList()
        val s = h.palmSize / RestHand.PALM_LENGTH
        val r = RestHand.radius
        return listOf(4, 3, 8, 7, 6, 12, 11, 10, 16, 15, 14, 20, 19, 18, 5, 9, 13, 17).map { Pusher(h.points[it], r[it] * s, v) } +
            Pusher(h.palm.pos, 0.026f * s, v)
    }

    private fun tool(h: SpaceHand, fist: Boolean) = if (fist) h.palm.pos else h.aim ?: h.pinchPoint

    private class Hit(val window: SpaceWindow?, val body: Body?, val t: Float, val local: Vec3)

    private fun pick(p: Vec3, view: View3): Hit? {
        val eye = view.camera.pos
        val ray = Ray(eye, (p - eye).normalized(Vec3(0f, 0f, -1f)))
        val depth = (p - eye).length()
        var best: Hit? = null
        for (b in physics.bodies) {
            val near = (p - b.center).length() < b.reach + 0.025f
            val t = (b.center - eye).dot(ray.dir)
            val miss = (b.center - ray.at(t)).length()
            if (!near && (miss > b.reach * .9f || t < depth - b.reach - 0.10f)) continue
            if (best == null || t < best.t) best = Hit(null, b, t, ZERO)
        }
        for (w in windows) {
            val inv = w.pose.inverse()
            val o = inv.apply(eye); val d = inv.rot.rotate(ray.dir)
            if (o.z <= 0 || d.z >= -1e-4f) continue
            val t = -o.z / d.z
            val q = o + d * t
            if (abs(q.x) > w.w / 2 || abs(q.y) > w.h / 2 || t < depth - BEHIND) continue
            if (best == null || t < best.t) best = Hit(w, null, t, Vec3(q.x / w.w + .5f, .5f - q.y / w.h, 0f))
        }
        return best
    }

    private fun begin(h: SpaceHand, st: HandState, view: View3, now: Long, out: MutableList<SpaceEvent>) {
        val fist = st.fist && !st.pinching
        val p = tool(h, fist)
        val hit = pick(p, view)
        val depth = (p - view.camera.pos).length()
        val ratio = ((hit?.t ?: depth) / depth).coerceIn(1f, 4f)
        val w = hit?.window
        // Ikkinchi qo'l o'sha oynani ushlasa — birgalikda kattalashtirish va aylantirish.
        val other = grips.values.firstOrNull { it.hand != h.id && if (hit?.body != null) it.body === hit.body else it.window === w && it.body == null }
        val kind = when {
            hit?.body != null -> Kind.BODY
            w == null -> Kind.SPACE
            w.locked -> if (fist) return else Kind.CONTENT
            fist -> Kind.WINDOW
            hit.local.y * w.h < titleHeight * w.scale -> Kind.WINDOW
            (1 - hit.local.x) * w.w < cornerSize * w.scale && (1 - hit.local.y) * w.h < cornerSize * w.scale -> Kind.RESIZE
            else -> Kind.CONTENT
        }.let { if (it != Kind.CONTENT && other != null && it == Kind.RESIZE || it == Kind.CONTENT && other != null && other.kind != Kind.CONTENT && w?.locked != true) Kind.WINDOW else it }
        val g = Grip(h.id, kind, w, hit?.body, fist, p, h.palm.rot, hit?.body?.pose ?: w?.pose ?: Pose.IDENTITY, ratio, (w?.width ?: 0f) to (w?.height ?: 0f))
        g.since = now
        if (kind == Kind.WINDOW && !fist && other == null) g.title = hit!!.local
        pokes[h.id]?.let { k -> if (k.down) { k.window?.let { out += SpaceEvent.Touch(it.id, SpaceEvent.Phase.CANCEL, k.at.x, k.at.y) }; k.down = false } }
        grips[h.id] = g
        if (kind == Kind.CONTENT && other?.kind == Kind.CONTENT) {
            g.sent = hit!!.local; zoom = other to g
            if (!other.down) { other.down = true; out += SpaceEvent.Touch(w!!.id, SpaceEvent.Phase.DOWN, other.sent.x, other.sent.y) }
            out += SpaceEvent.TwoTouch(w!!.id, SpaceEvent.Phase.DOWN, other.sent.x, other.sent.y, g.sent.x, g.sent.y)
            return
        }
        when (kind) {
            // Sahifaga hali hech narsa yuborilmaydi: siljisa — surish, qo'yib yuborilsa — aniq bitta bosish.
            Kind.CONTENT -> g.sent = hit!!.local
            Kind.WINDOW, Kind.RESIZE -> { remember(); out += SpaceEvent.Grabbed(w!!.id, null) }
            Kind.BODY -> { physics.grab(hit!!.body!!, hit.body.pose); out += SpaceEvent.Grabbed(null, hit.body.id) }
            Kind.SPACE, Kind.DEAD -> Unit
        }
        if (other != null) {
            if (other.kind == Kind.CONTENT) { if (other.down) out += SpaceEvent.Touch(w!!.id, SpaceEvent.Phase.CANCEL, other.sent.x, other.sent.y); remember() }
            startPair(other, g, h, view, if (hit?.body != null) emptyList() else if (w == null) windows.filter { !it.locked } else listOf(w), hit?.body)
        }
    }

    private val latest = HashMap<Int, Vec3>()
    private var latestMs = 0L
    private val latestTurn = HashMap<Int, Quat>()

    private fun lift(p: Vec3, ratio: Float, view: View3) = view.camera.pos + (p - view.camera.pos) * ratio

    private fun startPair(a: Grip, b: Grip, h: SpaceHand, view: View3, ws: List<SpaceWindow>, body: Body?) {
        val pa = latest[a.hand] ?: a.handStart
        if (ws.size > 1) remember()
        a.paired = true; b.paired = true
        pair = Pair2(a, b, lift(pa, b.ratio, view), lift(tool(h, b.byFist), b.ratio, view), ws.associateWith { it.pose to it.scale }, body, body?.pose ?: Pose.IDENTITY)
        bodyScale = body?.let { scales[it.id] } ?: 1f
    }

    /** Jismlarning ikki qo'l bilan o'zgartirilgan kattaligi. */
    val scales = HashMap<Int, Float>()
    private var bodyScale = 1f
    /** Yangi kattalikdagi jismni qurib beruvchi: fizika sharchalari ham o'zgaradi. */
    var rescale: (Body, Float) -> Body? = { _, _ -> null }

    private fun movePair(hands: Map<Int, SpaceHand>, view: View3) {
        val p = pair ?: return
        val a = lift(tool(hands.getValue(p.a.hand), p.a.byFist), p.b.ratio, view)
        val b = lift(tool(hands.getValue(p.b.hand), p.b.byFist), p.b.ratio, view)
        for (g in listOf(p.a, p.b)) { val h = hands.getValue(g.hand); latest[g.hand] = tool(h, g.byFist); latestTurn[g.hand] = h.palm.rot }
        val d0 = p.lb - p.la; val d = b - a
        val s = (d.length() / max(d0.length(), 0.02f)).coerceIn(0.25f, 5f)
        val q = Quat.between(d0, d)
        val m0 = (p.la + p.lb) * .5f; val m = (a + b) * .5f
        for ((w, st) in p.poses) {
            val sc = (st.second * s).coerceIn(0.4f, 3f)
            w.scale = sc
            w.pose = Pose(m + q.rotate(st.first.pos - m0) * (sc / st.second), (q * st.first.rot).normalized())
        }
        if (p.body != null) {
            val sc = (bodyScale * s).coerceIn(0.4f, 3f)
            scales[p.body.id] = sc
            physics.grab(p.body, Pose(m + q.rotate(p.bodyPose.pos - m0), (q * p.bodyPose.rot).normalized()))
        }
    }

    private fun endPair(released: Grip) {
        val p = pair ?: return
        pair = null
        val rest = if (p.a === released) p.b else p.a
        // Qolgan qo'l narsani o'sha joyidan ushlab turaveradi.
        val at = latest[rest.hand] ?: rest.handStart
        val body = p.body?.let { b -> scales[b.id]?.let { rescale(b, it) } ?: b }
        val g = Grip(rest.hand, if (rest.kind == Kind.CONTENT) Kind.WINDOW else rest.kind, rest.window, body ?: rest.body, rest.byFist, at, latestTurn[rest.hand] ?: rest.palmStart,
            body?.pose ?: rest.window?.pose ?: Pose.IDENTITY, rest.ratio, (rest.window?.width ?: 0f) to (rest.window?.height ?: 0f))
        g.since = rest.since; g.paired = true
        if (body != null) physics.grab(body, body.pose)
        grips[rest.hand] = g
    }

    private fun move(g: Grip, h: SpaceHand, view: View3, now: Long, out: MutableList<SpaceEvent>) {
        val p = tool(h, g.byFist)
        latest[h.id] = p; latestTurn[h.id] = h.palm.rot
        val cam = view.camera.rot.inverse()
        val d = cam.rotate(p - g.handStart)
        val shift = view.camera.rot.rotate(Vec3(d.x * g.ratio, d.y * g.ratio, d.z * 1.5f))
        when (g.kind) {
            Kind.WINDOW -> {
                val w = g.window!!
                // Musht bilan ushlanganda qo'l burilishi ham oynaga o'tadi; chimchilashda oyna tik qoladi.
                val turn = if (g.byFist) Quat.slerp(Quat.IDENTITY, h.palm.rot * g.palmStart.inverse(), .7f) else Quat.IDENTITY
                val next = Pose(g.start.pos + shift, (turn * g.start.rot).normalized())
                val change = next * w.pose.inverse()
                w.pose = next
                if (w.group != 0) for (o in windows) if (o !== w && o.group == w.group && !o.locked && !gripped(o)) o.pose = change * o.pose
            }
            Kind.RESIZE -> {
                val w = g.window!!
                val l = w.pose.rot.inverse().rotate(shift) * (1 / w.scale)
                val nw = (g.size.first + l.x).coerceIn(0.10f, 0.60f); val nh = (g.size.second - l.y).coerceIn(0.12f, 0.60f)
                // Chap-yuqori burchak joyida qoladi.
                w.pose = Pose(g.start.pos + g.start.rot.rotate(Vec3((nw - g.size.first) / 2, -(nh - g.size.second) / 2, 0f) * w.scale), g.start.rot)
                w.width = nw; w.height = nh
            }
            Kind.CONTENT -> {
                val w = g.window!!
                val hit = pick(p, view)?.takeIf { it.window === w }
                val q = hit?.local ?: edge(p, w, view) ?: return
                if (abs(q.x - g.sent.x) * w.w > 0.004f || abs(q.y - g.sent.y) * w.h > 0.004f || g.moved) {
                    if (!g.longDone) { if (!g.down) { g.down = true; out += SpaceEvent.Touch(w.id, SpaceEvent.Phase.DOWN, g.sent.x, g.sent.y) }; out += SpaceEvent.Touch(w.id, SpaceEvent.Phase.MOVE, q.x, q.y); g.sent = q; g.moved = true }
                } else if (!g.longDone && now - g.since > 900) {
                    g.longDone = true
                    if (g.down) out += SpaceEvent.Touch(w.id, SpaceEvent.Phase.CANCEL, q.x, q.y)
                    out += SpaceEvent.LongPress(w.id, g.sent.x, g.sent.y)
                }
                markers += Marker(onWindow(w, q), w.pose.rot.rotate(Vec3(0f, 0f, 1f)), 1f, true)
            }
            Kind.BODY -> {
                val b = g.body!!
                val turn = h.palm.rot * g.palmStart.inverse()
                // Jism chimchilagan nuqta atrofida aylanadi.
                val grab0 = lift(g.handStart, g.ratio, view)
                physics.grab(b, Pose(grab0 + shift + turn.rotate(g.start.pos - grab0), (turn * g.start.rot).normalized()))
                markers += Marker(p, view.camera.rot.rotate(Vec3(0f, 0f, 1f)), 1f, true)
            }
            Kind.SPACE -> {
                val was = g.lookAt; g.lookAt = p
                if (was != null) {
                    val q = cam.rotate(p - was); val far = (p - view.camera.pos).length().coerceAtLeast(.2f)
                    out += SpaceEvent.Look(q.x / far * 1.7f, q.y / far * 1.7f)
                }
            }
            Kind.DEAD -> Unit
        }
    }

    private fun moveZoom(hands: Map<Int, SpaceHand>, view: View3, out: MutableList<SpaceEvent>) {
        val (a, b) = zoom ?: return
        for (g in listOf(a, b)) {
            val p = tool(hands.getValue(g.hand), g.byFist); latest[g.hand] = p
            g.sent = edge(p, g.window!!, view) ?: g.sent
            markers += Marker(onWindow(g.window, g.sent), g.window.pose.rot.rotate(Vec3(0f, 0f, 1f)), 1f, true)
        }
        out += SpaceEvent.TwoTouch(a.window!!.id, SpaceEvent.Phase.MOVE, a.sent.x, a.sent.y, b.sent.x, b.sent.y)
    }

    /** Bir qo'l qo'yib yuborsa ham ikkala bosish tugaydi: qolgan qo'l sahifani kutilmaganda surib yubormaydi. */
    private fun endZoom(out: MutableList<SpaceEvent>) {
        val (a, b) = zoom ?: return
        zoom = null
        out += SpaceEvent.TwoTouch(a.window!!.id, SpaceEvent.Phase.UP, a.sent.x, a.sent.y, b.sent.x, b.sent.y)
        for (g in listOf(a, b)) if (grips[g.hand] === g) grips[g.hand] = Grip(g.hand, Kind.DEAD, null, null, g.byFist, g.handStart, g.palmStart, g.start, g.ratio, g.size)
    }

    /** Masofadan bosish: ekranning ([x], [y]) nuqtasida ko'ringan narsa. */
    class Target(val window: SpaceWindow?, val body: Body?, val button: SpaceButton?, val u: Float, val v: Float, val distance: Float)
    fun target(x: Float, y: Float, view: View3): Target? {
        val ray = view.ray(x, y); val eye = view.camera.pos
        var best = pick(eye + ray.dir * .06f, view)?.let { Target(it.window, it.body, null, it.local.x, it.local.y, it.t) }
        for (b in buttons) {
            val inv = b.pose.inverse(); val o = inv.apply(eye); val d = inv.rot.rotate(ray.dir)
            if (o.z <= 0 || d.z >= -1e-4f) continue
            val t = (b.travel - o.z) / d.z; val q = o + d * t
            if (abs(q.x) <= b.halfW * 1.15f && abs(q.y) <= b.halfH * 1.15f && (best == null || t < best.distance)) best = Target(null, null, b, q.x, q.y, t)
        }
        return best
    }

    /** Barmoq uchi hozir oynaga jismonan yaqinmi: unda masofadan bosish emas, tegish ishlaydi. */
    fun near(h: SpaceHand) = windows.any { w -> val q = w.pose.inverse().apply(h.indexTip); q.z > -.05f && q.z < .022f && abs(q.x) < w.w / 2 && abs(q.y) < w.h / 2 } ||
        buttons.any { b -> val q = b.pose.inverse().apply(h.indexTip); q.z > -.04f && q.z < .035f && abs(q.x) < b.halfW * 1.4f && abs(q.y) < b.halfH * 1.4f }

    /** Barmoq oynadan chiqib ketsa ham surish uzilmaydi: chetiga eng yaqin nuqta olinadi. */
    private fun edge(p: Vec3, w: SpaceWindow, view: View3): Vec3? {
        val inv = w.pose.inverse(); val o = inv.apply(view.camera.pos); val d = inv.rot.rotate(p - view.camera.pos)
        if (abs(d.z) < 1e-5f) return null
        val q = o + d * (-o.z / d.z)
        return Vec3((q.x / w.w + .5f).coerceIn(0f, 1f), (.5f - q.y / w.h).coerceIn(0f, 1f), 0f)
    }

    private fun onWindow(w: SpaceWindow, q: Vec3) = w.pose.apply(Vec3((q.x - .5f) * w.w, (.5f - q.y) * w.h, 0.0015f))

    private fun drop(g: Grip, velocity: Vec3, out: MutableList<SpaceEvent>, cancel: Boolean) {
        when (g.kind) {
            Kind.CONTENT -> if (!g.longDone && (g.down || !cancel)) { if (!g.down) out += SpaceEvent.Touch(g.window!!.id, SpaceEvent.Phase.DOWN, g.sent.x, g.sent.y); out += SpaceEvent.Touch(g.window!!.id, if (cancel) SpaceEvent.Phase.CANCEL else SpaceEvent.Phase.UP, g.sent.x, g.sent.y) }
            Kind.RESIZE -> g.window!!.let { out += SpaceEvent.Resized(it.id, it.width, it.height); out += SpaceEvent.Released(it.id, null) }
            Kind.WINDOW -> {
                val w = g.window!!
                out += SpaceEvent.Released(w.id, null)
                // Sarlavhadagi qisqa chimchilash ko'chirish emas, tugma bosish.
                val q = g.title
                if (q != null && !cancel && !g.paired && latestMs - g.since < 650 && (w.pose.pos - g.start.pos).length() < 0.008f) {
                    w.pose = g.start; history.removeLastOrNull()
                    out += SpaceEvent.Touch(w.id, SpaceEvent.Phase.DOWN, q.x, q.y); out += SpaceEvent.Touch(w.id, SpaceEvent.Phase.UP, q.x, q.y)
                }
            }
            Kind.BODY -> if (grips.values.none { it !== g && it.body === g.body }) {
                physics.release(g.body!!, velocity * g.ratio.coerceAtMost(2f)); out += SpaceEvent.Released(null, g.body.id)
            }
            Kind.SPACE, Kind.DEAD -> Unit
        }
        latest.remove(g.hand)
    }

    /** Ko'rsatkich barmoq uchi bilan oynaga tegish. */
    private fun poke(h: SpaceHand, st: HandState, view: View3, now: Long, out: MutableList<SpaceEvent>) {
        val k = pokes.getOrPut(h.id) { Poke() }
        if (grips[h.id] != null || !pokeOn) { k.armed = false; return }
        val tip = h.indexTip
        val ready = st.pointing || (h.curls[1] < 0.35f && !st.openPalm)
        val current = k.window?.takeIf { k.down }
        val target = current ?: windows.mapNotNull { w ->
            val q = w.pose.inverse().apply(tip)
            if (abs(q.x) < w.w / 2 && abs(q.y) < w.h / 2 && q.z > -0.05f && q.z < 0.16f) w to q.z else null
        }.minByOrNull { abs(it.second) }?.first
        if (target == null) { k.window = null; k.armed = false; k.lastZ = 1f; hover(h, st, view); return }
        val q = target.pose.inverse().apply(tip)
        val uv = Vec3((q.x / target.w + .5f).coerceIn(0f, 1f), (.5f - q.y / target.h).coerceIn(0f, 1f), 0f)
        if (k.window !== target) { k.window = target; k.armed = false; k.lastZ = q.z; k.down = false }
        if (q.z > ARM) k.armed = true
        if (!k.down) {
            if (ready && k.armed && q.z <= 0.002f && k.lastZ >= q.z) {
                if (k.since == 0L) k.since = now
                if (!confirmTouch || now - k.since > 120) {
                    k.down = true; k.at = uv
                    out += SpaceEvent.Touch(target.id, SpaceEvent.Phase.DOWN, uv.x, uv.y)
                }
            } else k.since = 0L
        } else {
            if (abs(uv.x - k.at.x) * target.w > 0.006f || abs(uv.y - k.at.y) * target.h > 0.006f) {
                k.at = uv; out += SpaceEvent.Touch(target.id, SpaceEvent.Phase.MOVE, uv.x, uv.y)
            }
            val through = q.z < -0.07f // qo'l oynadan o'tib ketdi: bu bosish emas
            if (q.z > RELEASE || through) {
                k.down = false; k.armed = false; k.since = 0L
                out += SpaceEvent.Touch(target.id, if (through) SpaceEvent.Phase.CANCEL else SpaceEvent.Phase.UP, k.at.x, k.at.y)
            }
        }
        k.lastZ = q.z
        if (ready && q.z > -0.03f) markers += Marker(onWindow(target, uv), target.pose.rot.rotate(Vec3(0f, 0f, 1f)), if (k.down) 1f else 1 - (q.z / 0.16f).coerceIn(0f, 1f), k.down)
    }

    private fun hover(h: SpaceHand, st: HandState, view: View3) {
        if (st.fist || st.openPalm) return
        val hit = pick(h.aim ?: h.pinchPoint, view) ?: return
        val w = hit.window ?: return
        markers += Marker(onWindow(w, hit.local), w.pose.rot.rotate(Vec3(0f, 0f, 1f)), st.pinchStrength * .9f, false)
    }

    private fun pressButtons(hands: List<SpaceHand>, out: MutableList<SpaceEvent>) {
        for (b in buttons) {
            val inv = b.pose.inverse()
            var press = 0f; var error = 0f
            for (h in hands) {
                val q = inv.apply(h.indexTip)
                val r = RestHand.radius[8] * h.palmSize / RestHand.PALM_LENGTH * .6f
                if (abs(q.x) > b.halfW + r || abs(q.y) > b.halfH + r || q.z < -0.06f) continue
                if (q.z > b.travel + r + 0.004f) b.armed = true
                val d = ((b.travel + r - q.z) / b.travel).coerceIn(0f, 1f)
                if (b.armed && d > press) { press = d; error = Vec3(q.x, q.y, 0f).length() }
            }
            b.press = if (press > b.press) press else max(press, b.press - .12f)
            if (b.press >= .95f && !b.fired && press > 0) { b.fired = true; out += SpaceEvent.Button(b.id, error) }
            if (b.press < .4f) { if (b.fired) b.armed = false; b.fired = false }
        }
    }

    companion object {
        const val ARM = 0.012f
        const val RELEASE = 0.009f
        const val BEHIND = 0.06f

        /** Oynalarni tomoshabin atrofida yoyilgan holda joylashtiradi; birinchisi markazda. */
        fun arrange(count: Int, view: View3, width: Float, distance: Float = 0.55f, gap: Float = 0.03f): List<Pose> {
            val step = (width + gap) / distance
            return List(count) { i ->
                val slot = if (i == 0) 0 else if (i % 2 == 1) (i + 1) / 2 else -i / 2
                val a = slot * step
                val dir = Quat.axis(Vec3(0f, 1f, 0f), -a)
                view.camera * Pose(dir.rotate(Vec3(0f, 0f, -distance)), dir)
            }
        }
    }
}

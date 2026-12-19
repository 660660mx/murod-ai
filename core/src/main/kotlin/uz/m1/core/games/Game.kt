package uz.m1.core.games

import uz.m1.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** O'yin uchun ko'rsatkich: qo'l yoki telefon ekranidagi barmoq. */
class Pointer(
    val id: Int, val pos: Vec3, val ray: Ray, val down: Boolean, val pressed: Boolean, val released: Boolean,
    val velocity: Vec3, val rot: Quat, val hand: SpaceHand?, val state: HandState?,
    /** Masofadan bosish shu kadrda sodir bo'ldi; nuri [clickRay]. */
    val clickRay: Ray? = null,
)

/** Geympad yoki klaviatura: o'qlar -1..1. */
class Pad(val x: Float, val y: Float, val a: Boolean, val b: Boolean)

class GameInput(val pointers: List<Pointer>, val view: View3, val dt: Float, val nowMs: Long, val headYaw: Float = 0f, val headRoll: Float = 0f, val headX: Float = 0f, val pad: Pad? = null) {
    val hands get() = pointers.filter { it.hand != null }
}

/** Chiziladigan bitta narsa. */
class Item(val mesh: Int, val matrix: FloatArray, val color: FloatArray, val metal: Float = 0f, val rough: Float = .5f, val glow: Float = 0f,
    /** Yuzasida orqa kamera tasviri ko'rinadi. */
    val mirror: Boolean = false,
    /** Yozuv yoki belgi katagi ([Glyphs]); -1 — oddiy jism. */
    val glyph: Int = -1,
)
/** O'yin o'zi chizadigan qo'l: raqibniki yoki ([owner] berilsa) foydalanuvchining rulni ushlagan qo'li. */
class GhostHand(val points: List<Vec3>, val side: Side, val color: Vec3, val owner: Int? = null)

enum class Sound { CLICK, WOOD, STONE, BALL, PIN, WIN, LOSE, TURN, WHOOSH, HORN, TICK, CRASH, BELT, GEAR, GUN, SNIPER, SHOTGUN, RELOAD, BOOM, ZAP, HIT, FREEZE, EMPTY }
/** Atrof ko'rinishi. */
enum class Place { ROOM, ROAD, ALLEY, COURT, MOUNTAIN, CITY, SPACE, DUSK, CAVE, SWEET }

abstract class Game(val title: String, val hint: String) {
    abstract val meshes: Map<Int, Shape>
    /** To'r teksturalari (PNG baytlari), to'r raqami bo'yicha. */
    open val textures: Map<Int, ByteArray> get() = emptyMap()
    /** Haqiqiy dunyoga qotirilgan o'yin: xona rejimida kamera telefonning o'zi (yurish va burilish o'yinga ta'sir qiladi). */
    open val worldLocked = false
    val items = ArrayList<Item>()
    val ghosts = ArrayList<GhostHand>()
    val sounds = ArrayDeque<Sound>()
    /** Pianino: chalinadigan notalar (MIDI). */
    val notes = ArrayDeque<Int>()
    var status = ""; protected set
    var score = ""; protected set
    open val camera: Pose = look(Vec3(0f, .44f, .34f), Vec3(0f, 0f, -.01f))
    open val place = Place.ROOM
    /** Ekran yarmi ko'rsatishi shart bo'lgan kenglik va balandlik (burchak tangensi). */
    open val needWide = .27f
    open val needTall = .24f
    /** Stol yoki yer balandligi; null — yo'q. */
    open val ground: Float? = 0f
    /** Ochiq dunyo: ufq va havo rangi. */
    open val haze: Vec3 get() = Vec3(.62f, .72f, .80f)
    val vast get() = place == Place.ROAD || place.ordinal > 3
    /** Soya tushadigan hudud: yarim kengligi va kameradan uzoqligi. */
    open val shadow: Pair<Float, Float> get() = when (place) { Place.ALLEY -> .62f to 1.1f; Place.COURT -> .42f to .9f; else -> .42f to .5f }
    open val light: Vec3 get() = Vec3(1.45f, 1.36f, 1.22f)
    open val showHands = true
    /** Ko'rsatkich halqasi chizilsinmi. */
    open val showRing = true
    /** Virtual qo'lning shu o'yindagi kattaligi. */
    open val handScale = 1f
    /** O'yin shu qo'lni ushlab turibdi: u boshqa tugmalarga tegmaydi. */
    open fun owns(id: Int) = false
    /** Orqani ko'rsatuvchi kamera va u ko'radigan narsalar. */
    open val rearView: View3? = null
    open val rear: List<Item> = emptyList()
    /** Mashina yo'nalishi: burilganda osmon va tog'lar ham suriladi. */
    open val heading = 0f
    /** Dvigatel tovushi balandligi 0..1 yoki null. */
    open val engine: Float? = null
    /** O'yin menyusidagi qo'shimcha tugmalar. */
    open fun options(): List<Pair<String, () -> Unit>> = emptyList()
    /** Og'ir hisob (raqib yurishi) uchun fon oqimi; natija asosiy oqimda qaytadi. */
    var background: (work: () -> (() -> Unit)) -> Unit = { it()() }

    abstract fun reset()
    protected abstract fun step(i: GameInput)
    fun update(i: GameInput) { items.clear(); ghosts.clear(); step(i) }
    protected fun play(s: Sound) { if (sounds.size < 12) sounds += s }

    protected fun draw(mesh: Int, pose: Pose, color: FloatArray, metal: Float = 0f, rough: Float = .5f, glow: Float = 0f, scale: Vec3 = ONE) {
        items += Item(mesh, Mat4.trs(pose.pos, pose.rot, scale), color, metal, rough, glow)
    }

    companion object {
        val ONE = Vec3(1f, 1f, 1f)
        fun rgb(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b, 1f)
        fun look(from: Vec3, to: Vec3): Pose {
            val z = (from - to).normalized(); val x = Vec3(0f, 1f, 0f).cross(z).normalized(Vec3(1f, 0f, 0f))
            return Pose(from, Quat.basis(x, z.cross(x), z))
        }
        fun rad(d: Float) = d * PI.toFloat() / 180
        fun axisX(a: Float) = Quat.axis(Vec3(1f, 0f, 0f), a)
        fun axisY(a: Float) = Quat.axis(Vec3(0f, 1f, 0f), a)
        fun axisZ(a: Float) = Quat.axis(Vec3(0f, 0f, 1f), a)
        /** Nurning gorizontal tekislik bilan kesishishi. */
        fun onPlane(r: Ray, y: Float): Vec3? { if (abs(r.dir.y) < 1e-4f) return null; val t = (y - r.from.y) / r.dir.y; return if (t > 0) r.at(t) else null }
        /** Nur shar bilan kesishsa masofasi. */
        fun hitSphere(r: Ray, c: Vec3, radius: Float): Float? { val t = (c - r.from).dot(r.dir); return if (t > 0 && (r.at(t) - c).length() < radius) t else null }
    }
}

/** Qo'shimcha shakllar. */
object Solids {
    /** Aylanma jism; [profile] — (radius, balandlik) juftlari pastdan tepaga. */
    fun lathe(profile: List<Pair<Float, Float>>, seg: Int = 24): Shape {
        val v = ArrayList<Float>(); val idx = ArrayList<Int>()
        // Keskin burchaklar o'tkir qolishi uchun har bo'lak o'z normallari bilan; yassi burchaklar silliqlanadi.
        val n = profile.zipWithNext { a, b -> val dx = b.first - a.first; val dy = b.second - a.second; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-7f); dy / l to -dx / l }
        fun normal(i: Int, end: Boolean): Pair<Float, Float> {
            val o = if (end) i + 1 else i - 1
            val a = n[i]; val b = n.getOrNull(o) ?: return a
            if (a.first * b.first + a.second * b.second < .55f) return a
            val x = a.first + b.first; val y = a.second + b.second; val l = sqrt(x * x + y * y); return x / l to y / l
        }
        for (i in n.indices) {
            val at = v.size / 8; val (r0, y0) = profile[i]; val (r1, y1) = profile[i + 1]; val a = normal(i, false); val b = normal(i, true)
            for (s in 0..seg) {
                val t = 2 * PI.toFloat() * s / seg; val c = cos(t); val z = sin(t)
                for ((r, y, m) in listOf(Triple(r0, y0, a), Triple(r1, y1, b))) { v += r * c; v += y; v += r * z; v += m.first * c; v += m.second; v += m.first * z; v += s / seg.toFloat(); v += y }
            }
            for (s in 0 until seg) { val k = at + s * 2; idx += k; idx += k + 1; idx += k + 3; idx += k; idx += k + 3; idx += k + 2 }
        }
        return Shape(v.toFloatArray(), idx.toIntArray(), listOf(ZERO), .01f)
    }

    /** Tekis shaklni qalinlashtiradi (z bo'ylab). Nuqtalar soat strelkasiga teskari. */
    fun extrude(p: List<Pair<Float, Float>>, depth: Float, bevel: Float = 0f): Shape {
        val v = ArrayList<Float>(); val idx = ArrayList<Int>(); val h = depth / 2
        val cx = p.map { it.first }.average().toFloat(); val cy = p.map { it.second }.average().toFloat()
        fun put(x: Float, y: Float, z: Float, a: Vec3) { v += x; v += y; v += z; v += a.x; v += a.y; v += a.z; v += x; v += y }
        val inner = p.map { (x, y) -> x + (cx - x) * bevel to y + (cy - y) * bevel }
        val tris = ears(p)
        for (s in intArrayOf(1, -1)) {
            val at = v.size / 8
            for ((x, y) in inner) put(x, y, h * s, Vec3(0f, 0f, s.toFloat()))
            for ((a, b, c) in tris) if (s > 0) { idx += at + a; idx += at + b; idx += at + c } else { idx += at + a; idx += at + c; idx += at + b }
        }
        for (i in p.indices) {
            val j = (i + 1) % p.size; val (x0, y0) = p[i]; val (x1, y1) = p[j]; val m = Vec3(y1 - y0, x0 - x1, 0f).normalized()
            val z = if (bevel > 0) h * .55f else h
            val at = v.size / 8
            put(x0, y0, -z, m); put(x1, y1, -z, m); put(x1, y1, z, m); put(x0, y0, z, m)
            idx += at; idx += at + 1; idx += at + 2; idx += at; idx += at + 2; idx += at + 3
            if (bevel > 0) for (s in intArrayOf(1, -1)) {
                val (a0, b0) = inner[i]; val (a1, b1) = inner[j]; val q = (m + Vec3(0f, 0f, s * .8f)).normalized(); val k = v.size / 8
                put(x0, y0, z * s, q); put(x1, y1, z * s, q); put(a1, b1, h * s, q); put(a0, b0, h * s, q)
                if (s > 0) { idx += k; idx += k + 1; idx += k + 2; idx += k; idx += k + 2; idx += k + 3 } else { idx += k; idx += k + 2; idx += k + 1; idx += k; idx += k + 3; idx += k + 2 }
            }
        }
        return Shape(v.toFloatArray(), idx.toIntArray(), listOf(ZERO), .01f)
    }

    private fun ears(p: List<Pair<Float, Float>>): List<Triple<Int, Int, Int>> {
        fun cross(a: Int, b: Int, c: Int) = (p[b].first - p[a].first) * (p[c].second - p[a].second) - (p[b].second - p[a].second) * (p[c].first - p[a].first)
        val left = p.indices.toMutableList(); val out = ArrayList<Triple<Int, Int, Int>>(); var guard = 0
        while (left.size > 3 && guard++ < 500) {
            for (k in left.indices) {
                val a = left[(k + left.size - 1) % left.size]; val b = left[k]; val c = left[(k + 1) % left.size]
                if (cross(a, b, c) <= 0) continue
                if (left.any { it != a && it != b && it != c && cross(a, b, it) >= 0 && cross(b, c, it) >= 0 && cross(c, a, it) >= 0 }) continue
                out += Triple(a, b, c); left.removeAt(k); break
            }
        }
        if (left.size == 3) out += Triple(left[0], left[1], left[2])
        return out
    }

    fun torus(r: Float, t: Float, seg: Int = 48, ring: Int = 12): Shape {
        val v = ArrayList<Float>(); val idx = ArrayList<Int>()
        for (i in 0..seg) for (j in 0..ring) {
            val a = 2 * PI.toFloat() * i / seg; val b = 2 * PI.toFloat() * j / ring
            val n = Vec3(cos(a) * cos(b), sin(a) * cos(b), sin(b)); val c = Vec3(cos(a) * r, sin(a) * r, 0f); val q = c + n * t
            v += q.x; v += q.y; v += q.z; v += n.x; v += n.y; v += n.z; v += i / seg.toFloat(); v += j / ring.toFloat()
        }
        for (i in 0 until seg) for (j in 0 until ring) { val a = i * (ring + 1) + j; val b = a + ring + 1; idx += a; idx += b; idx += b + 1; idx += a; idx += b + 1; idx += a + 1 }
        return Shape(v.toFloatArray(), idx.toIntArray(), listOf(ZERO), .01f)
    }

    /** Bir nechta shaklni bittaga birlashtiradi. */
    fun join(vararg s: Pair<Shape, FloatArray>): Shape {
        val v = ArrayList<Float>(); val idx = ArrayList<Int>()
        for ((q, m) in s) {
            val at = v.size / 8; val a = q.vertices
            for (i in 0 until a.size / 8) {
                val o = i * 8; val p = Mat4.point(m, Vec3(a[o], a[o + 1], a[o + 2])); val n = Vec3(a[o + 3], a[o + 4], a[o + 5])
                val k = Vec3(m[0] * n.x + m[4] * n.y + m[8] * n.z, m[1] * n.x + m[5] * n.y + m[9] * n.z, m[2] * n.x + m[6] * n.y + m[10] * n.z).normalized()
                v += p.x; v += p.y; v += p.z; v += k.x; v += k.y; v += k.z; v += a[o + 6]; v += a[o + 7]
            }
            for (i in q.indices) idx += at + i
        }
        return Shape(v.toFloatArray(), idx.toIntArray(), listOf(ZERO), .01f)
    }
    fun at(x: Float, y: Float, z: Float, q: Quat = Quat.IDENTITY) = Mat4.trs(Vec3(x, y, z), q, Vec3(1f, 1f, 1f))
}

/** Katakli taxta o'yinlari uchun umumiy qism: donani ushlab ko'chirish yoki ikki marta bosib yurish. */
abstract class BoardGame(title: String, hint: String) : Game(title, hint) {
    protected val cell = .031f
    override val needTall = .33f
    protected var whiteTurn = true
    protected var vsComputer = true
    protected var level = 1
    protected var thinking = false
    protected var over = false
    private var selected = -1
    private var carried = -1; private var carrier = 0; private var carryAt = ZERO; private var downSquare = -1
    private val slide = HashMap<Int, Pair<Vec3, Long>>()
    protected var lastFrom = -1; protected var lastTo = -1
    private var token = 0

    /** Katak markazi; 0 — chap past (oq tomoni yaqinda). */
    protected fun spot(s: Int) = Vec3((s % 8 - 3.5f) * cell, 0f, (3.5f - s / 8) * cell)
    private fun square(r: Ray): Int {
        val p = onPlane(r, .004f) ?: return -1
        val x = Math.floor((p.x / cell + 4).toDouble()).toInt(); val y = Math.floor((4 - p.z / cell).toDouble()).toInt()
        return if (x in 0..7 && y in 0..7) y * 8 + x else -1
    }
    /** Dona tanasiga qaragan nur ham o'z katagini tanlaydi. */
    private fun pick(r: Ray): Int {
        // Nurga eng yaqin dona; yura olmaydigani faqat boshqasi bo'lmasa tanlanadi.
        var best = -1; var miss = 9f
        for (s in 0..63) if (mine(s)) { val idle = if (targets(s).isEmpty()) .006f else 0f
            for (k in 0..2) { val c = spot(s) + Vec3(0f, height(s) * (k * .35f + .1f), 0f); val d = (r.at((c - r.from).dot(r.dir)) - c).length(); if (d < cell * .95f && d + idle < miss) { miss = d + idle; best = s } } }
        // Aniq tegilgan dona yoki katak afzal; aks holda eng yaqin dona tortib olinadi.
        val exact = square(r)
        return if (best >= 0 && (miss < cell * .5f || exact < 0 || targets(best).isNotEmpty() && selected < 0)) best else exact
    }
    /** Yurish mumkin bo'lgan eng yaqin katak: aniq markazga tushirish shart emas. */
    private fun landing(at: Vec3, from: Int): Int = targets(from).minByOrNull { (spot(it) - at).length() }?.takeIf { (spot(it) - at).length() < cell * .95f } ?: -1
    protected abstract fun mine(s: Int): Boolean
    protected abstract fun height(s: Int): Float
    protected abstract fun targets(from: Int): List<Int>
    protected abstract fun move(from: Int, to: Int)
    protected abstract fun drawPiece(s: Int, pose: Pose, lifted: Boolean)
    protected abstract fun occupied(s: Int): Boolean
    protected abstract fun computer(): () -> Pair<Int, Int>?

    protected fun animate(from: Int, to: Int, now: Long) { slide[to] = spot(from) to now }
    private var now = 0L
    protected fun clock() = now

    protected fun start() { selected = -1; carried = -1; slide.clear(); lastFrom = -1; lastTo = -1; over = false; thinking = false; whiteTurn = true; token++ }

    override fun options() = listOf(
        (if (vsComputer) "Ikki kishi bo‘lib" else "Kompyuterga qarshi") to { vsComputer = !vsComputer; reset() },
        "Daraja: ${listOf("oson", "o‘rta", "qiyin")[level]}" to { level = (level + 1) % 3 },
    )

    override fun step(i: GameInput) {
        now = i.nowMs
        val human = !over && (!vsComputer || whiteTurn)
        if (human) for (p in i.pointers) {
            val at = p.clickRay
            if (at != null && carried < 0) click(choose(at))
            if (p.pressed && carried < 0) { val s = pick(p.ray); downSquare = s; if (s >= 0 && mine(s) && targets(s).isNotEmpty()) { carried = s; carrier = p.id; selected = s; play(Sound.CLICK) } else click(choose(p.ray)) }
            if (carried >= 0 && p.id == carrier) {
                // Dona barmoqlar ostida, taxtadan biroz balandda yuradi.
                val g = onPlane(p.ray, .004f) ?: carryAt
                carryAt = Vec3(g.x.coerceIn(-.16f, .16f), .016f, g.z.coerceIn(-.16f, .16f))
                if (p.released || !p.down) {
                    val from = carried; carried = -1; val here = square(Ray(Vec3(carryAt.x, 1f, carryAt.z), Vec3(0f, -1f, 0f))); val s = if (here == from) from else landing(Vec3(carryAt.x, 0f, carryAt.z), from).takeIf { it >= 0 } ?: here
                    if (s in targets(from)) { selected = -1; place(from, s) } else if (s != from) play(Sound.WOOD)
                }
            }
        }
        if (carried >= 0 && i.pointers.none { it.id == carrier }) carried = -1
        if (!over && vsComputer && !whiteTurn && !thinking) {
            thinking = true
            val work = computer(); val mark = token
            background { val m = work(); { if (mark == token) { thinking = false; if (m != null) { animate(m.first, m.second, now); move(m.first, m.second); play(Sound.WOOD) } } } }
        }
        drawBoard()
        // Qo'l ostidagi dona oldindan yonadi: nima olinishi bosishdan avval ko'rinadi.
        if (human && carried < 0) for (p in i.hands) pick(p.ray).let { s -> if (s >= 0 && mine(s) && targets(s).isNotEmpty()) draw(MARK, Pose(spot(s) + Vec3(0f, .0010f, 0f)), HOVER, rough = .6f, glow = .8f, scale = Vec3(1.45f, 1f, 1.45f)) }
        val hints = if (human && selected >= 0) targets(selected) else emptyList()
        for (s in hints) draw(MARK, Pose(spot(s) + Vec3(0f, .0012f, 0f)), if (occupied(s)) HIT else GO, rough = .6f, glow = .6f, scale = Vec3(if (occupied(s)) 1.35f else .62f, 1f, if (occupied(s)) 1.35f else .62f))
        for (s in 0..63) if (occupied(s)) {
            var at = spot(s)
            slide[s]?.let { (from, t) -> val k = smoothstep(0f, 1f, (now - t) / 380f); if (k >= 1f) slide.remove(s) else at = lerp(from, at, k) + Vec3(0f, .020f * (4 * k * (1 - k)), 0f) }
            drawPiece(s, Pose(if (s == carried) carryAt else at), s == carried)
        }
    }

    private fun choose(r: Ray): Int {
        val s = pick(r); if (selected < 0 || s in targets(selected)) return s
        val p = onPlane(r, .004f) ?: return s; val t = landing(Vec3(p.x, 0f, p.z), selected)
        return if (t >= 0 && !(s >= 0 && mine(s) && s != selected && (spot(s) - Vec3(p.x, 0f, p.z)).length() < cell * .45f)) t else s
    }

    private fun click(s: Int) {
        if (s < 0) { selected = -1; return }
        if (selected >= 0 && s in targets(selected)) { val f = selected; selected = -1; animate(f, s, now); place(f, s) }
        else if (mine(s)) { selected = s; play(Sound.CLICK) } else selected = -1
    }
    private fun place(f: Int, t: Int) { move(f, t); play(Sound.WOOD) }
    protected fun keep(s: Int) { selected = s }

    private fun drawBoard() {
        draw(FRAME, Pose(Vec3(0f, -.006f, 0f)), FRAME_C, rough = .35f)
        for (s in 0..63) {
            val dark = (s / 8 + s % 8) % 2 == 0
            draw(TILE, Pose(spot(s) + Vec3(0f, -.0012f, 0f)), if (s == lastFrom || s == lastTo) LAST else if (dark) DARK else LIGHT, rough = .3f)
        }
    }

    protected companion object {
        const val FRAME = 1; const val TILE = 2; const val MARK = 3
        val FRAME_C = rgb(.10f, .045f, .02f); val DARK = rgb(.17f, .075f, .03f); val LIGHT = rgb(.66f, .48f, .28f); val LAST = rgb(.42f, .40f, .10f)
        val GO = rgb(.10f, .55f, .30f); val HOVER = rgb(.12f, .38f, .85f); val HIT = rgb(.75f, .14f, .06f)
        fun board(cell: Float) = mapOf(FRAME to Shape.box(cell * 9f, .011f, cell * 9f, .003f), TILE to Shape.box(cell * .985f, .003f, cell * .985f, .0004f), MARK to Shape.cylinder(cell * .33f, .0012f, 24))
    }
}

/** Qo'lning o'zi bilan o'ynaladigan 3D o'yinlar: raketka, klavish va donalarni barmoq bilan ushlaysiz. */
object Games {
    val all: List<Pair<String, () -> Game>> = listOf("Qurish maydoni" to ::Builder, "Stol tennisi" to ::TableTennis, "Pianino" to ::Piano, "Shaxmat 3D" to ::Chess, "Shashka 3D" to ::Checkers)
    val hints = listOf("G‘isht, lego, shakllar, qum, slaym va sharcha", "Qo‘lingiz — raketka, 5 bosqich", "O‘n barmoq, 5 kuy va erkin chalish", "Donani barmoq bilan ushlab yuring", "Rus qoidalari, majburiy urish")
}

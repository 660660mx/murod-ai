package uz.m1.v5.kernel.car

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.PriorityQueue
import java.util.zip.Inflater
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Toshkent shahar ma'lumoti (R-402). Manba: OpenStreetMap (Overture Maps orqali), litsenziya ODbL.
 * Koordinatalar: metr, markaz Amir Temur xiyoboni, +X sharq, −Z shimol.
 *
 * Fayl (deflate ichida, little-endian):
 *  "TSK1", lat0 f64, lon0 f64,
 *  nStr u32 × (u16 len, utf8),
 *  nRoad u32 × (u8 kind, u16 name, u16 n, n × (i16 x, i16 z) [0.25 m]),
 *  nBld u32 × (u16 balandlik dm, u8 tur, u16 name, u8 n, n × (i16, i16)),
 *  nMark u32 × (u8 tur, u16 name, i16 x, i16 z, f32 yaw, f32 o'lcham).
 */
class CityData(
    val lat0: Double, val lon0: Double,
    val names: List<String>,
    val roads: List<Road>,
    val buildings: List<Building>,
    val landmarks: List<Landmark>,
) {
    class Road(val kind: Int, val name: Int, val xs: FloatArray, val zs: FloatArray) {
        val drivable get() = kind <= RoadKind.SERVICE
        val width get() = RoadKind.WIDTH[kind]
        fun length(): Float { var l = 0f; for (i in 1 until xs.size) l += hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]); return l }
    }
    class Building(val height: Float, val type: Int, val name: Int, val xs: FloatArray, val zs: FloatArray) {
        val minX = xs.min(); val maxX = xs.max(); val minZ = zs.min(); val maxZ = zs.max()
        fun contains(x: Float, z: Float): Boolean {
            if (x < minX || x > maxX || z < minZ || z > maxZ) return false
            var inside = false; var j = xs.size - 1
            for (i in xs.indices) {
                if ((zs[i] > z) != (zs[j] > z) && x < (xs[j] - xs[i]) * (z - zs[i]) / (zs[j] - zs[i]) + xs[i]) inside = !inside
                j = i
            }
            return inside
        }
    }
    class Landmark(val type: Int, val name: Int, val x: Float, val z: Float, val yaw: Float, val size: Float)

    fun name(i: Int) = if (i in names.indices) names[i] else ""

    /** Geografik koordinata → metr. */
    fun toLocal(lat: Double, lon: Double): Pair<Float, Float> {
        val kx = kotlin.math.cos(Math.toRadians(lat0)) * 111320.0
        return ((lon - lon0) * kx).toFloat() to (-(lat - lat0) * 110574.0).toFloat()
    }
    fun toGeo(x: Float, z: Float): Pair<Double, Double> {
        val kx = kotlin.math.cos(Math.toRadians(lat0)) * 111320.0
        return (lat0 - z / 110574.0) to (lon0 + x / kx)
    }

    // ── Fazoviy indeks (to'qnashuv, chizish, qidiruv) ──
    val cell = 64f
    val minX: Float; val minZ: Float; val maxX: Float; val maxZ: Float
    private val gw: Int; private val gh: Int
    private val bCells: Array<IntArray>
    private val rCells: Array<IntArray>   // (yo'l indeksi shl 12) or kesma indeksi

    init {
        var x0 = Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        for (r in roads) for (i in r.xs.indices) { x0 = min(x0, r.xs[i]); x1 = max(x1, r.xs[i]); z0 = min(z0, r.zs[i]); z1 = max(z1, r.zs[i]) }
        for (b in buildings) { x0 = min(x0, b.minX); x1 = max(x1, b.maxX); z0 = min(z0, b.minZ); z1 = max(z1, b.maxZ) }
        if (x0 > x1) { x0 = -1f; x1 = 1f; z0 = -1f; z1 = 1f }
        minX = x0; minZ = z0; maxX = x1; maxZ = z1
        gw = ((x1 - x0) / cell).toInt() + 1; gh = ((z1 - z0) / cell).toInt() + 1
        val bl = Array(gw * gh) { ArrayList<Int>(4) }
        buildings.forEachIndexed { i, b ->
            for (cz in cz(b.minZ)..cz(b.maxZ)) for (cx in cx(b.minX)..cx(b.maxX)) bl[cz * gw + cx] += i
        }
        bCells = Array(bl.size) { bl[it].toIntArray() }
        val rl = Array(gw * gh) { ArrayList<Int>(4) }
        roads.forEachIndexed { ri, r ->
            if (r.xs.size > 4096 || ri >= (1 shl 19)) return@forEachIndexed
            for (s in 0 until r.xs.size - 1) {
                val ax = min(r.xs[s], r.xs[s + 1]); val bx = max(r.xs[s], r.xs[s + 1])
                val az = min(r.zs[s], r.zs[s + 1]); val bz = max(r.zs[s], r.zs[s + 1])
                for (cz in cz(az)..cz(bz)) for (cx in cx(ax)..cx(bx)) rl[cz * gw + cx] += (ri shl 12) or s
            }
        }
        rCells = Array(rl.size) { rl[it].toIntArray() }
    }

    private fun cx(x: Float) = floor((x - minX) / cell).toInt().coerceIn(0, gw - 1)
    private fun cz(z: Float) = floor((z - minZ) / cell).toInt().coerceIn(0, gh - 1)

    /** Shu to'rtburchak ichidagi binolar (takrorsiz). */
    fun buildingsIn(x0: Float, z0: Float, x1: Float, z1: Float, out: MutableSet<Int>) {
        for (c in cz(z0)..cz(z1)) for (r in cx(x0)..cx(x1)) for (i in bCells[c * gw + r]) out += i
    }

    /** Shu to'rtburchak ichidagi yo'llar (takrorsiz). */
    fun roadsIn(x0: Float, z0: Float, x1: Float, z1: Float, out: MutableSet<Int>) {
        for (c in cz(z0)..cz(z1)) for (r in cx(x0)..cx(x1)) for (code in rCells[c * gw + r]) out += code ushr 12
    }

    /** Eng yaqin yo'l nuqtasi: (masofa, yo'l, kesma, t). */
    data class RoadHit(val dist: Float, val road: Int, val seg: Int, val t: Float, val x: Float, val z: Float)

    fun nearestRoad(x: Float, z: Float, radius: Float = 40f, drivableOnly: Boolean = true): RoadHit? {
        var best: RoadHit? = null
        for (c in cz(z - radius)..cz(z + radius)) for (r in cx(x - radius)..cx(x + radius)) for (code in rCells[c * gw + r]) {
            val ri = code ushr 12; val s = code and 0xFFF
            val rd = roads[ri]
            if (drivableOnly && !rd.drivable) continue
            val ax = rd.xs[s]; val az = rd.zs[s]; val bx = rd.xs[s + 1]; val bz = rd.zs[s + 1]
            val dx = bx - ax; val dz = bz - az; val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-6f) 0f else (((x - ax) * dx + (z - az) * dz) / l2).coerceIn(0f, 1f)
            val px = ax + dx * t; val pz = az + dz * t
            val d = hypot(x - px, z - pz)
            if (d <= radius && (best == null || d < best.dist)) best = RoadHit(d, ri, s, t, px, pz)
        }
        return best
    }

    /** Nuqta yo'l ustidami (yo'l kengligi ichida). */
    fun onRoad(x: Float, z: Float): Boolean {
        val h = nearestRoad(x, z, 16f) ?: return false
        return h.dist <= roads[h.road].width / 2 + 0.5f
    }

    // ── Yo'l grafi (navigator va transport) ──
    val graph: RoadGraph by lazy { RoadGraph(this) }

    // ── Joylar (qidiruv) ──
    data class Place(val name: String, val x: Float, val z: Float, val kind: Int) // 0 ko'cha, 1 bino, 2 mashhur joy

    val places: List<Place> by lazy {
        val out = ArrayList<Place>()
        val bestRoad = HashMap<Int, Pair<Float, Road>>()
        for (r in roads) if (r.name >= 0 && r.name < names.size && r.drivable) {
            val l = r.length(); val cur = bestRoad[r.name]
            if (cur == null || l > cur.first) bestRoad[r.name] = l to r
        }
        for ((n, p) in bestRoad) { val r = p.second; val m = r.xs.size / 2; out += Place(names[n], r.xs[m], r.zs[m], 0) }
        for (b in buildings) if (b.name in names.indices) out += Place(names[b.name], (b.minX + b.maxX) / 2, (b.minZ + b.maxZ) / 2, 1)
        for (l in landmarks) if (l.name in names.indices) out += Place(names[l.name], l.x, l.z, 2)
        out
    }

    /** Nom bo'yicha qidiruv: lotin/kirill, apostrof turlari farqsiz. Avval mashhur joylar, keyin aniq moslik. */
    fun search(q: String, limit: Int = 8): List<Place> {
        val k = norm(q)
        if (k.length < 2) return emptyList()
        return places.asSequence().mapNotNull { p ->
            val n = norm(p.name)
            val i = n.indexOf(k)
            if (i < 0) null else p to (i * 2 + (2 - p.kind) * 3 + (n.length - k.length) / 8)
        }.sortedBy { it.second }.map { it.first }.distinctBy { it.name }.take(limit).toList()
    }

    companion object {
        fun norm(s: String): String {
            val sb = StringBuilder()
            for (ch in s.lowercase()) {
                val c = when (ch) {
                    'ʻ', 'ʼ', '‘', '’', '`', '´' -> '\''
                    'а' -> 'a'; 'б' -> 'b'; 'в' -> 'v'; 'г' -> 'g'; 'д' -> 'd'; 'е', 'э' -> 'e'; 'ж' -> 'j'; 'з' -> 'z'; 'и', 'й' -> 'i'
                    'к' -> 'k'; 'л' -> 'l'; 'м' -> 'm'; 'н' -> 'n'; 'о' -> 'o'; 'п' -> 'p'; 'р' -> 'r'; 'с' -> 's'; 'т' -> 't'
                    'у' -> 'u'; 'ф' -> 'f'; 'х' -> 'x'; 'ц' -> 's'; 'ы' -> 'i'; 'қ' -> 'q'; 'ғ' -> 'g'; 'ҳ' -> 'h'; 'ў' -> 'o'
                    else -> ch
                }
                when (ch) { 'ч' -> sb.append("ch"); 'ш', 'щ' -> sb.append("sh"); 'ё' -> sb.append("yo"); 'ю' -> sb.append("yu"); 'я' -> sb.append("ya"); 'ь', 'ъ' -> {}
                    else -> sb.append(c) }
            }
            return sb.toString()
        }

        fun decode(compressed: ByteArray): CityData {
            val inf = Inflater(); inf.setInput(compressed)
            val bos = ByteArrayOutputStream(compressed.size * 2); val buf = ByteArray(65536)
            while (!inf.finished()) { val n = inf.inflate(buf); if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break; bos.write(buf, 0, n) }
            inf.end()
            val bb = ByteBuffer.wrap(bos.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { bb.get(it) }
            require(String(magic) == "TSK1") { "shahar fayli noto'g'ri" }
            val lat0 = bb.double; val lon0 = bb.double
            val names = List(bb.int) { val l = bb.short.toInt() and 0xFFFF; val b = ByteArray(l); bb.get(b); String(b, Charsets.UTF_8) }
            fun name(v: Int) = if (v == 0xFFFF) -1 else v
            val roads = List(bb.int) {
                val k = bb.get().toInt() and 0xFF; val n = name(bb.short.toInt() and 0xFFFF); val c = bb.short.toInt() and 0xFFFF
                val xs = FloatArray(c); val zs = FloatArray(c)
                for (i in 0 until c) { xs[i] = bb.short / 4f; zs[i] = bb.short / 4f }
                Road(k, n, xs, zs)
            }
            val blds = List(bb.int) {
                val h = (bb.short.toInt() and 0xFFFF) / 10f; val t = bb.get().toInt() and 0xFF; val n = name(bb.short.toInt() and 0xFFFF); val c = bb.get().toInt() and 0xFF
                val xs = FloatArray(c); val zs = FloatArray(c)
                for (i in 0 until c) { xs[i] = bb.short / 4f; zs[i] = bb.short / 4f }
                Building(h, t, n, xs, zs)
            }
            val marks = List(bb.int) {
                val t = bb.get().toInt() and 0xFF; val n = name(bb.short.toInt() and 0xFFFF)
                val x = bb.short / 4f; val z = bb.short / 4f; val yaw = bb.float; val s = bb.float
                Landmark(t, n, x, z, yaw, s)
            }
            return CityData(lat0, lon0, names, roads, blds, marks)
        }
    }
}

object RoadKind {
    const val TRUNK = 0; const val PRIMARY = 1; const val SECONDARY = 2; const val TERTIARY = 3
    const val RESIDENTIAL = 4; const val LIVING = 5; const val SERVICE = 6; const val FOOT = 7; const val RAIL = 8
    val WIDTH = floatArrayOf(24f, 16f, 12f, 9f, 7f, 5.5f, 4.5f, 2.5f, 3f)
    /** Shahar ichidagi odatiy tezlik, m/s. */
    val SPEED = floatArrayOf(19f, 16f, 13f, 11f, 9f, 6f, 5f, 0f, 0f)
    val LANES = intArrayOf(3, 2, 2, 1, 1, 1, 1, 0, 0)
}

/** Yo'l grafi: chorrahalar (tugunlar) va ular orasidagi yo'l bo'laklari (qirralar). */
class RoadGraph(val city: CityData) {
    class Edge(val id: Int, val a: Int, val b: Int, val road: Int, val xs: FloatArray, val zs: FloatArray, val length: Float) {
        val kind get() = 0
    }
    val nodeX = ArrayList<Float>(); val nodeZ = ArrayList<Float>()
    val edges = ArrayList<Edge>()
    val adj = ArrayList<MutableList<Int>>()

    init {
        val index = HashMap<Long, Int>()
        fun node(x: Float, z: Float): Int {
            val key = (Math.round(x * 4).toLong() shl 32) xor (Math.round(z * 4).toLong() and 0xFFFFFFFFL)
            return index.getOrPut(key) { nodeX.add(x); nodeZ.add(z); adj.add(ArrayList()); nodeX.size - 1 }
        }
        // Yo'llar chorrahalarda bo'linadi: bir xil nuqtani ulashgan har qanday ichki nuqta ham tugun.
        val count = HashMap<Long, Int>()
        fun key(x: Float, z: Float) = (Math.round(x * 4).toLong() shl 32) xor (Math.round(z * 4).toLong() and 0xFFFFFFFFL)
        for (r in city.roads) if (r.drivable) for (i in r.xs.indices) { val k = key(r.xs[i], r.zs[i]); count[k] = (count[k] ?: 0) + if (i == 0 || i == r.xs.size - 1) 2 else 1 }
        city.roads.forEachIndexed { ri, r ->
            if (!r.drivable) return@forEachIndexed
            var start = 0
            for (i in 1 until r.xs.size) {
                val last = i == r.xs.size - 1
                if (last || (count[key(r.xs[i], r.zs[i])] ?: 0) > 1) {
                    val xs = r.xs.copyOfRange(start, i + 1); val zs = r.zs.copyOfRange(start, i + 1)
                    var l = 0f; for (j in 1 until xs.size) l += hypot(xs[j] - xs[j - 1], zs[j] - zs[j - 1])
                    if (l > 0.3f) {
                        val a = node(xs[0], zs[0]); val b = node(xs.last(), zs.last())
                        val e = Edge(edges.size, a, b, ri, xs, zs, l)
                        edges += e; adj[a] += e.id; adj[b] += e.id
                    }
                    start = i
                }
            }
        }
    }

    val nodeCount get() = nodeX.size
    fun other(e: Edge, n: Int) = if (e.a == n) e.b else e.a

    fun nearestNode(x: Float, z: Float): Int {
        val h = city.nearestRoad(x, z, 300f)
        if (h != null) {
            // Shu yo'lning eng yaqin tugunini qirralar orqali topamiz.
            var best = -1; var bd = Float.MAX_VALUE
            for (e in edges) if (e.road == h.road) for (n in intArrayOf(e.a, e.b)) {
                val d = hypot(nodeX[n] - x, nodeZ[n] - z); if (d < bd) { bd = d; best = n }
            }
            if (best >= 0) return best
        }
        var best = 0; var bd = Float.MAX_VALUE
        for (i in 0 until nodeCount) { val d = hypot(nodeX[i] - x, nodeZ[i] - z); if (d < bd) { bd = d; best = i } }
        return best
    }

    /** Eng tez yo'l (A*): katta ko'chalar afzal (vaqt bo'yicha). Natija — qirralar ro'yxati tartibda, yo'q bo'lsa null. */
    fun route(from: Int, to: Int): List<Pair<Edge, Boolean>>? {
        if (from == to) return emptyList()
        val n = nodeCount
        val g = FloatArray(n) { Float.MAX_VALUE }; val via = IntArray(n) { -1 }
        val vmax = RoadKind.SPEED[0]
        val pq = PriorityQueue<Pair<Float, Int>>(compareBy { it.first })
        g[from] = 0f; pq += hypot(nodeX[from] - nodeX[to], nodeZ[from] - nodeZ[to]) / vmax to from
        val closed = BooleanArray(n)
        while (pq.isNotEmpty()) {
            val (_, u) = pq.poll()
            if (closed[u]) continue
            closed[u] = true
            if (u == to) break
            for (ei in adj[u]) {
                val e = edges[ei]; val v = other(e, u)
                if (closed[v]) continue
                val sp = RoadKind.SPEED[city.roads[e.road].kind].coerceAtLeast(3f)
                val c = g[u] + e.length / sp + 2f // chorraha uchun kichik jarima
                if (c < g[v]) { g[v] = c; via[v] = ei; pq += c + hypot(nodeX[v] - nodeX[to], nodeZ[v] - nodeZ[to]) / vmax to v }
            }
        }
        if (via[to] < 0) return null
        val out = ArrayList<Pair<Edge, Boolean>>()
        var cur = to
        while (cur != from) {
            val e = edges[via[cur]]; val prev = other(e, cur)
            out += e to (e.a == prev) // true: a → b yo'nalishida
            cur = prev
        }
        out.reverse()
        return out
    }

    /** Eng katta bog'langan qism hajmi (tekshiruv uchun). */
    fun largestComponent(): Int {
        val seen = BooleanArray(nodeCount); var best = 0
        for (s in 0 until nodeCount) {
            if (seen[s]) continue
            var size = 0; val st = ArrayDeque<Int>(); st.addLast(s); seen[s] = true
            while (st.isNotEmpty()) { val u = st.removeLast(); size++; for (ei in adj[u]) { val v = other(edges[ei], u); if (!seen[v]) { seen[v] = true; st.addLast(v) } } }
            best = max(best, size)
        }
        return best
    }

    companion object {
        fun heading(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, -(z1 - z0))
        fun turnAngle(h0: Float, h1: Float): Float {
            var d = h1 - h0
            while (d > Math.PI) d -= (2 * Math.PI).toFloat(); while (d < -Math.PI) d += (2 * Math.PI).toFloat()
            return d
        }
    }
}

/** Navigator: yo'l → nuqtalar ro'yxati va o'zbekcha ko'rsatmalar. */
class Route(val city: CityData, val steps: List<Pair<RoadGraph.Edge, Boolean>>, val targetName: String) {
    val xs: FloatArray; val zs: FloatArray; val cum: FloatArray
    data class Turn(val at: Float, val dir: Int, val street: String) // dir: −1 chap, 1 o'ng, 0 to'g'ri, 2 yetib keldingiz
    val turns = ArrayList<Turn>()
    val length: Float

    init {
        val px = ArrayList<Float>(); val pz = ArrayList<Float>()
        for ((e, fwd) in steps) {
            val n = e.xs.size
            for (k in 0 until n) { val i = if (fwd) k else n - 1 - k; if (px.isNotEmpty() && k == 0) continue; px += e.xs[i]; pz += e.zs[i] }
        }
        xs = px.toFloatArray(); zs = pz.toFloatArray()
        cum = FloatArray(xs.size)
        for (i in 1 until xs.size) cum[i] = cum[i - 1] + hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1])
        length = if (cum.isEmpty()) 0f else cum.last()
        // Burilishlar: ko'cha nomi o'zgargan yoki burchak > 35° bo'lgan chorrahalar.
        var dist = 0f
        for (i in 0 until steps.size - 1) {
            val (e0, f0) = steps[i]; val (e1, f1) = steps[i + 1]
            dist += e0.length
            fun endDir(e: RoadGraph.Edge, fwd: Boolean, atEnd: Boolean): Float {
                val n = e.xs.size
                return if (atEnd) { val a = if (fwd) n - 2 else 1; val b = if (fwd) n - 1 else 0; RoadGraph.heading(e.xs[a], e.zs[a], e.xs[b], e.zs[b]) }
                else { val a = if (fwd) 0 else n - 1; val b = if (fwd) 1 else n - 2; RoadGraph.heading(e.xs[a], e.zs[a], e.xs[b], e.zs[b]) }
            }
            val ang = RoadGraph.turnAngle(endDir(e0, f0, true), endDir(e1, f1, false))
            val n0 = city.roads[e0.road].name; val n1 = city.roads[e1.road].name
            if (abs(ang) > 0.6f || (n0 != n1 && abs(ang) > 0.25f)) {
                val street = city.name(n1)
                if (turns.isNotEmpty() && dist - turns.last().at < 15f) continue
                turns += Turn(dist, if (abs(ang) < 0.25f) 0 else if (ang > 0) 1 else -1, street)
            }
        }
        turns += Turn(length, 2, targetName)
    }

    /** Yo'ldagi joriy holat: (o'tilgan masofa, yo'ldan chetlanish). */
    fun progress(x: Float, z: Float): Pair<Float, Float> {
        var best = Float.MAX_VALUE; var at = 0f
        for (i in 0 until xs.size - 1) {
            val ax = xs[i]; val az = zs[i]; val dx = xs[i + 1] - ax; val dz = zs[i + 1] - az
            val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-6f) 0f else (((x - ax) * dx + (z - az) * dz) / l2).coerceIn(0f, 1f)
            val d = hypot(x - (ax + dx * t), z - (az + dz * t))
            if (d < best) { best = d; at = cum[i] + kotlin.math.sqrt(l2) * t }
        }
        return at to best
    }

    /** Navbatdagi ko'rsatma matni. */
    fun instruction(done: Float): String {
        val t = turns.firstOrNull { it.at > done - 5f } ?: return "Yetib keldingiz"
        val d = t.at - done
        val dist = if (d > 950) "%.1f km dan keyin".format(d / 1000) else "${(d / 10).toInt() * 10} m dan keyin"
        return when (t.dir) {
            2 -> if (d < 25) "Yetib keldingiz: ${t.street}" else "$dist manzil: ${t.street}"
            0 -> "$dist to'g'riga" + if (t.street.isNotEmpty()) ", ${t.street}" else ""
            else -> "$dist ${if (t.dir > 0) "o'ngga" else "chapga"} buriling" + if (t.street.isNotEmpty()) ", ${t.street}" else ""
        }
    }
}

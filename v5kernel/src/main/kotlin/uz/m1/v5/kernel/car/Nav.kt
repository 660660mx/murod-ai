package uz.m1.v5.kernel.car

import uz.m1.v5.kernel.MiniJson
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/** Geografik nuqta (gradus). */
data class LatLon(val lat: Double, val lon: Double)

object Geo {
    /** Ikki nuqta orasidagi masofa (m), kichik masofalar uchun aniq (ekvirektangulyar). */
    fun dist(a: LatLon, b: LatLon): Double {
        val kx = cos(Math.toRadians((a.lat + b.lat) / 2)) * 111320.0
        val dx = (b.lon - a.lon) * kx; val dz = (b.lat - a.lat) * 110574.0
        return sqrt(dx * dx + dz * dz)
    }

    /** Yo'nalish (gradus, shimoldan soat yo'nalishida). */
    fun bearing(a: LatLon, b: LatLon): Double {
        val kx = cos(Math.toRadians((a.lat + b.lat) / 2)) * 111320.0
        val dx = (b.lon - a.lon) * kx; val dz = (b.lat - a.lat) * 110574.0
        return (Math.toDegrees(kotlin.math.atan2(dx, dz)) + 360) % 360
    }
}

/** Veb-Merkator plitkalari (OpenStreetMap): 256 px, zoom z da dunyo 256·2^z px. */
object TileMath {
    const val SIZE = 256
    fun worldPx(z: Double) = SIZE * Math.pow(2.0, z)
    fun x(lon: Double, z: Double) = (lon + 180.0) / 360.0 * worldPx(z)
    fun y(lat: Double, z: Double): Double {
        val r = Math.toRadians(lat.coerceIn(-85.05, 85.05))
        return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0 * worldPx(z)
    }
    fun lon(x: Double, z: Double) = x / worldPx(z) * 360.0 - 180.0
    fun lat(y: Double, z: Double): Double {
        val n = PI * (1.0 - 2.0 * y / worldPx(z))
        return Math.toDegrees(atan(0.5 * (exp(n) - exp(-n))))
    }
    /** Shu kenglikda 1 px necha metr. */
    fun metersPerPx(lat: Double, z: Double) = cos(Math.toRadians(lat)) * 2 * PI * 6378137.0 / worldPx(z)
}

/** Burilish belgisi (banner strelkasi). */
enum class Arrow { DEPART, STRAIGHT, SLIGHT_LEFT, LEFT, SHARP_LEFT, UTURN, SLIGHT_RIGHT, RIGHT, SHARP_RIGHT, ROUNDABOUT, ARRIVE }

/** Bitta qadam: [type]/[modifier] — OSRM manevri; [at] — yo'l boshidan manevrgacha (m); [distance]/[duration] — manevrdan keyingi qism. */
data class NavStep(
    val type: String, val modifier: String, val exit: Int, val name: String,
    val at: Double, val distance: Double, val duration: Double, val location: LatLon,
) {
    val arrow: Arrow get() = when {
        type == "arrive" -> Arrow.ARRIVE
        type == "depart" -> Arrow.DEPART
        type.startsWith("roundabout") || type.startsWith("rotary") || type.startsWith("exit r") -> Arrow.ROUNDABOUT
        else -> when (modifier) {
            "uturn" -> Arrow.UTURN
            "sharp right" -> Arrow.SHARP_RIGHT; "right" -> Arrow.RIGHT; "slight right" -> Arrow.SLIGHT_RIGHT
            "sharp left" -> Arrow.SHARP_LEFT; "left" -> Arrow.LEFT; "slight left" -> Arrow.SLIGHT_LEFT
            else -> Arrow.STRAIGHT
        }
    }
}

/** Yo'l: chiziq nuqtalari, har nuqtagacha masofa, qadamlar, umumiy masofa (m) va vaqt (s). */
class NavRoute(val pts: List<LatLon>, val steps: List<NavStep>, val distance: Double, val duration: Double, val source: String) {
    val cum = DoubleArray(pts.size)
    init { for (i in 1 until pts.size) cum[i] = cum[i - 1] + Geo.dist(pts[i - 1], pts[i]) }
    val length get() = if (cum.isEmpty()) 0.0 else cum.last()
}

/** OSRM (Open Source Routing Machine) — haqiqiy yo'l qidirish, burilishlar bilan. */
object Osrm {
    const val HOST = "https://router.project-osrm.org"

    fun url(from: LatLon, to: LatLon): String =
        "$HOST/route/v1/driving/${f(from.lon)},${f(from.lat)};${f(to.lon)},${f(to.lat)}?overview=full&geometries=geojson&steps=true"

    private fun f(v: Double) = String.format(Locale.US, "%.6f", v)

    /** @return yo'l yoki null (javobda yo'l yo'q / xato). */
    fun parse(json: String): NavRoute? {
        val root = MiniJson.obj(MiniJson.parse(json)) ?: return null
        if (MiniJson.str(root["code"]) != "Ok") return null
        val r = MiniJson.obj(MiniJson.arr(root["routes"])?.firstOrNull()) ?: return null
        val coords = MiniJson.arr(MiniJson.obj(r["geometry"])?.get("coordinates")) ?: return null
        val pts = coords.mapNotNull { c -> MiniJson.arr(c)?.let { a -> LatLon(MiniJson.num(a[1]) ?: return@mapNotNull null, MiniJson.num(a[0]) ?: return@mapNotNull null) } }
        if (pts.size < 2) return null
        val steps = ArrayList<NavStep>()
        var at = 0.0
        for (leg in MiniJson.arr(r["legs"]).orEmpty()) {
            for (sv in MiniJson.arr(MiniJson.obj(leg)?.get("steps")).orEmpty()) {
                val s = MiniJson.obj(sv) ?: continue
                val m = MiniJson.obj(s["maneuver"]) ?: continue
                val loc = MiniJson.arr(m["location"])
                val ll = if (loc != null && loc.size >= 2) LatLon(MiniJson.num(loc[1]) ?: 0.0, MiniJson.num(loc[0]) ?: 0.0) else pts.first()
                val d = MiniJson.num(s["distance"]) ?: 0.0
                val name = MiniJson.str(s["name"]).orEmpty().ifEmpty { MiniJson.str(s["ref"]).orEmpty() }
                steps += NavStep(MiniJson.str(m["type"]).orEmpty(), MiniJson.str(m["modifier"]).orEmpty(), (MiniJson.num(m["exit"]) ?: 0.0).toInt(),
                    name, at, d, MiniJson.num(s["duration"]) ?: 0.0, ll)
                at += d
            }
        }
        return NavRoute(pts, steps, MiniJson.num(r["distance"]) ?: at, MiniJson.num(r["duration"]) ?: 0.0, "OSRM")
    }
}

/** Nominatim (OpenStreetMap) — joy nomidan manzil topish. */
object Nominatim {
    const val HOST = "https://nominatim.openstreetmap.org"
    data class Place(val name: String, val full: String, val at: LatLon, val kind: String)

    fun url(q: String, near: LatLon?): String {
        val b = StringBuilder("$HOST/search?format=jsonv2&limit=8&accept-language=uz,ru,en&q=").append(URLEncoder.encode(q, "UTF-8"))
        if (near != null) {
            // Yaqin atrof ustun (lekin chegaralanmagan): ±0.6° (≈ 60 km).
            b.append("&viewbox=").append(String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", near.lon - 0.6, near.lat + 0.6, near.lon + 0.6, near.lat - 0.6))
        }
        return b.toString()
    }

    fun parse(json: String, near: LatLon? = null): List<Place> {
        val a = MiniJson.arr(MiniJson.parse(json)) ?: return emptyList()
        val out = a.mapNotNull { v ->
            val o = MiniJson.obj(v) ?: return@mapNotNull null
            val lat = MiniJson.num(o["lat"]) ?: return@mapNotNull null
            val lon = MiniJson.num(o["lon"]) ?: return@mapNotNull null
            val full = MiniJson.str(o["display_name"]).orEmpty()
            val name = MiniJson.str(o["name"]).orEmpty().ifEmpty { full.substringBefore(',') }
            Place(name, full, LatLon(lat, lon), MiniJson.str(o["type"]).orEmpty())
        }
        return if (near == null) out else out.sortedBy { Geo.dist(near, it.at) }
    }
}

/** O'zbekcha navigator matnlari. */
object UzNav {
    fun distance(m: Double): String = when {
        m < 100 -> "${max(10, (m / 10).roundToInt() * 10)} m"
        m < 1000 -> "${(m / 50).roundToInt() * 50} m"
        m < 10_000 -> String.format(Locale.US, "%.1f km", m / 1000).replace('.', ',')
        else -> "${(m / 1000).roundToInt()} km"
    }

    fun duration(s: Double): String {
        val min = max(1, (s / 60).roundToInt())
        return if (min < 60) "$min daq" else "${min / 60} soat ${min % 60} daq"
    }

    private fun dir(mod: String) = when (mod) {
        "right" -> "o'ngga"; "left" -> "chapga"
        "slight right" -> "biroz o'ngga"; "slight left" -> "biroz chapga"
        "sharp right" -> "keskin o'ngga"; "sharp left" -> "keskin chapga"
        "uturn" -> "orqaga (U-burilish)"; else -> "to'g'riga"
    }

    private fun side(mod: String) = if (mod.contains("left")) "chap" else if (mod.contains("right")) "o'ng" else "o'rta"

    /** Manevr matni (masofasiz). */
    fun action(s: NavStep): String {
        val street = if (s.name.isNotBlank()) " — ${s.name}" else ""
        return when (s.type) {
            "depart" -> "Yo'lga chiqing$street"
            "arrive" -> "Manzilga yetib keldingiz"
            "turn", "end of road" -> if (s.modifier == "uturn") "Orqaga buriling (U-burilish)$street" else "${dir(s.modifier).replaceFirstChar { it.uppercase() }} buriling$street"
            "new name", "continue" -> if (s.modifier.startsWith("slight")) "${dir(s.modifier).replaceFirstChar { it.uppercase() }} davom eting$street"
                else if (s.modifier == "uturn") "Orqaga buriling (U-burilish)$street" else "To'g'riga davom eting$street"
            "merge" -> "${side(s.modifier).replaceFirstChar { it.uppercase() }} tomondagi oqimga qo'shiling$street"
            "on ramp" -> "${side(s.modifier).replaceFirstChar { it.uppercase() }} tomondagi kirishga o'ting$street"
            "off ramp" -> "${side(s.modifier).replaceFirstChar { it.uppercase() }} tomondagi chiqishga o'ting$street"
            "fork" -> "Ayrilishda ${side(s.modifier)} tomonni tanlang$street"
            "roundabout", "rotary" -> if (s.exit > 0) "Aylanma yo'lda ${s.exit}-chiqishga chiqing$street" else "Aylanma yo'lga kiring$street"
            "exit roundabout", "exit rotary" -> "Aylanmadan chiqing$street"
            "roundabout turn" -> "Aylanmada ${dir(s.modifier)} buriling$street"
            else -> if (s.modifier.isNotEmpty() && s.modifier != "straight") "${dir(s.modifier).replaceFirstChar { it.uppercase() }} buriling$street" else "To'g'riga davom eting$street"
        }
    }

    /** Masofa bilan: "300 m dan keyin o'ngga buriling — Amir Temur". Yaqin bo'lsa "Hozir …". */
    fun instruction(s: NavStep, inMeters: Double): String {
        val a = action(s)
        if (s.type == "arrive") return if (inMeters < 30) a else "${distance(inMeters)} dan keyin manzil"
        return if (inMeters < 30) "Hozir " + a.replaceFirstChar { it.lowercase() } else "${distance(inMeters)} dan keyin " + a.replaceFirstChar { it.lowercase() }
    }
}

/**
 * Yo'lda kuzatish: joy (GPS yoki o'yindagi mashina) → yo'l bo'ylab qancha yurildi, yo'ldan chetlanish,
 * keyingi manevr va unga masofa, qolgan masofa va vaqt. Yo'ldan 45 m dan ko'p 3 s chetlansa — qayta hisoblash kerak.
 */
class NavTracker(val route: NavRoute) {
    data class State(
        val along: Double, val off: Double, val next: NavStep?, val toNext: Double, val after: NavStep?,
        val remaining: Double, val remainingSec: Double, val arrived: Boolean, val reroute: Boolean,
    ) {
        val instruction get() = next?.let { UzNav.instruction(it, toNext) } ?: "Manzilga yetib keldingiz"
    }

    private var lastSeg = 0
    private var offSince = -1.0
    var state: State? = null; private set

    fun update(p: LatLon, timeSec: Double): State {
        val pts = route.pts
        // Avval oxirgi joy atrofida, topilmasa — butun yo'lda.
        var (seg, t, off) = nearest(p, max(0, lastSeg - 30), minOf(pts.size - 2, lastSeg + 80))
        if (off > 30) { val all = nearest(p, 0, pts.size - 2); if (all.third < off) { seg = all.first; t = all.second; off = all.third } }
        lastSeg = seg
        val along = route.cum[seg] + (route.cum[seg + 1] - route.cum[seg]) * t
        val steps = route.steps
        // Keyingi manevr: boshlanishi hali oldinda bo'lgan birinchi qadam (depart'dan tashqari).
        var ni = steps.indexOfFirst { it.at > along + 3 && it.type != "depart" }
        if (ni < 0) ni = steps.lastIndex
        val next = steps.getOrNull(ni)
        val toNext = max(0.0, (next?.at ?: route.length) - along)
        val remaining = max(0.0, route.length - along)
        // Qolgan vaqt: qadamlar vaqti, joriy qadamdan qolgan ulush bilan.
        var sec = 0.0
        for ((k, s) in steps.withIndex()) {
            val end = s.at + s.distance
            if (end <= along) continue
            sec += if (s.at >= along || s.distance <= 0) s.duration else s.duration * ((end - along) / s.distance)
            if (k == steps.lastIndex) break
        }
        if (sec <= 0 && route.length > 0) sec = route.duration * remaining / route.length
        val arrived = remaining < 25 && off < 40
        if (off > 45) { if (offSince < 0) offSince = timeSec } else offSince = -1.0
        val reroute = offSince >= 0 && timeSec - offSince > 3.0
        val st = State(along, off, next, toNext, steps.getOrNull(ni + 1), remaining, sec, arrived, reroute)
        state = st
        return st
    }

    /** [from]..[to] kesmalari ichida eng yaqini: (kesma, ulush 0..1, masofa m). */
    private fun nearest(p: LatLon, from: Int, to: Int): Triple<Int, Double, Double> {
        val kx = cos(Math.toRadians(p.lat)) * 111320.0; val kz = 110574.0
        var best = Triple(from, 0.0, Double.MAX_VALUE)
        val pts = route.pts
        for (i in from..max(from, to)) {
            if (i + 1 >= pts.size) break
            val ax = (pts[i].lon - p.lon) * kx; val az = (pts[i].lat - p.lat) * kz
            val bx = (pts[i + 1].lon - p.lon) * kx; val bz = (pts[i + 1].lat - p.lat) * kz
            val dx = bx - ax; val dz = bz - az
            val l2 = dx * dx + dz * dz
            val t = if (l2 < 1e-9) 0.0 else ((-ax * dx - az * dz) / l2).coerceIn(0.0, 1.0)
            val cx = ax + dx * t; val cz = az + dz * t
            val d = sqrt(cx * cx + cz * cz)
            if (d < best.third) best = Triple(i, t, d)
        }
        return best
    }
}

/** O'yindagi (oflayn) yo'lni navigator ko'rinishiga o'tkazish: Toshkent grafidagi burilishlar → qadamlar. */
fun Route.toNav(city: CityData): NavRoute {
    val pts = ArrayList<LatLon>(xs.size)
    for (i in xs.indices) { val (la, lo) = city.toGeo(xs[i], zs[i]); pts += LatLon(la, lo) }
    val steps = ArrayList<NavStep>()
    steps += NavStep("depart", "", 0, turns.firstOrNull()?.street.orEmpty(), 0.0, (turns.firstOrNull()?.at ?: length).toDouble(), 0.0, pts.first())
    for ((k, t) in turns.withIndex()) {
        val nextAt = turns.getOrNull(k + 1)?.at ?: t.at
        val ll = pts[cum.indexOfFirst { it >= t.at }.let { if (it < 0) pts.lastIndex else it }]
        val (type, mod) = when (t.dir) { 2 -> "arrive" to ""; -1 -> "turn" to "left"; 1 -> "turn" to "right"; else -> "continue" to "straight" }
        steps += NavStep(type, mod, 0, t.street, t.at.toDouble(), (nextAt - t.at).toDouble(), 0.0, ll)
    }
    // Shahar ichida o'rtacha 30 km/soat.
    val speed = 30 / 3.6
    val withTime = steps.map { it.copy(duration = it.distance / speed) }
    return NavRoute(pts, withTime, length.toDouble(), length / speed, "oflayn")
}

/** Kichik yordamchi: |a − b| ≤ eps. */
internal fun near(a: Double, b: Double, eps: Double) = abs(a - b) <= eps

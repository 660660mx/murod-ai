package uz.m1.v5.car

import android.os.Handler
import android.os.Looper
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.kernel.car.Geo
import uz.m1.v5.kernel.car.LatLon
import uz.m1.v5.kernel.car.NavRoute
import uz.m1.v5.kernel.car.NavTracker
import uz.m1.v5.kernel.car.Nominatim
import uz.m1.v5.kernel.car.Osrm
import uz.m1.v5.kernel.car.Route
import uz.m1.v5.kernel.car.UzNav
import uz.m1.v5.kernel.car.toNav
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Navigator: manzil qidirish (OpenStreetMap Nominatim + o'yin xaritasi), haqiqiy yo'l (OSRM, burilishlar bilan),
 * internet bo'lmasa — o'yindagi Toshkent yo'l grafi. Yo'lda kuzatish, ovozli ko'rsatma (taxminan 800/300/100 m va "hozir"),
 * yo'ldan chiqilsa qayta hisoblash (eng ko'pi 10 s da bir marta), yetib kelish.
 * Tarmoq ishlari alohida oqimda; natija asosiy oqimga qaytadi.
 */
class NavController(private val host: MainActivity, private val city: CityData) {
    data class Dest(val name: String, val at: LatLon, val detail: String = "")

    var route: NavRoute? = null; private set
    var dest: Dest? = null; private set
    var state: NavTracker.State? = null; private set
    /** Yo'l ko'rib chiqilmoqda (hali "Boshlash" bosilmagan). */
    var preview = false; private set
    var busy = false; private set
    var voice = true
    var onChange: (() -> Unit)? = null
    var onToast: ((String) -> Unit)? = null

    private var tracker: NavTracker? = null
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "navigator").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private var lastSearch = 0L
    private var lastReroute = 0L
    private var spokenStep = -1; private var spokenBand = -1
    private var generation = 0
    private val prefs = host.getSharedPreferences("navigator", 0)

    val active get() = route != null && !preview

    // ---------- Qidiruv ----------

    /** Avval o'yin xaritasi (darhol), keyin internetdan (Nominatim, 1 so'rov/s dan ko'p emas). */
    fun search(q: String, near: LatLon?, done: (List<Dest>, Boolean) -> Unit) {
        val query = q.trim()
        if (query.isEmpty()) { done(recent(), true); return }
        val local = city.search(query, 6).map { p ->
            val (la, lo) = city.toGeo(p.x, p.z)
            Dest(p.name, LatLon(la, lo), when (p.kind) { 0 -> "Ko'cha · Toshkent"; 2 -> "Mashhur joy · Toshkent"; else -> "Bino · Toshkent" })
        }
        done(local, false)
        io.execute {
            val wait = 1100 - (System.currentTimeMillis() - lastSearch)
            if (wait > 0) Thread.sleep(wait)
            lastSearch = System.currentTimeMillis()
            val online = runCatching { Nominatim.parse(get(Nominatim.url(query, near)), near) }.getOrNull()
            val merged = ArrayList<Dest>()
            online?.forEach { p ->
                val detail = p.full.substringAfter(", ", "").split(", ").take(3).joinToString(", ")
                merged += Dest(p.name.ifBlank { p.full.substringBefore(',') }, p.at, detail)
            }
            for (l in local) if (merged.none { Geo.dist(it.at, l.at) < 80 }) merged += l
            main.post { done(merged, true); if (online == null) onToast?.invoke("Internet yo'q: faqat o'yin xaritasidan qidirildi") }
        }
    }

    // ---------- Yo'l ----------

    /** Yo'lni hisoblaydi. [start] — darhol yo'lga tushish (aks holda ko'rib chiqish: km, vaqt, yetib borish). */
    fun routeTo(d: Dest, from: LatLon, start: Boolean, done: ((NavRoute?) -> Unit)? = null) {
        val gen = ++generation
        busy = true; onChange?.invoke()
        io.execute {
            val online = runCatching { Osrm.parse(get(Osrm.url(from, d.at))) }.getOrNull()
            val r = online ?: offline(from, d.at, d.name)
            main.post {
                if (gen != generation) return@post
                busy = false
                if (r == null || r.pts.size < 2) { onToast?.invoke("Bu joyga yo'l topilmadi"); onChange?.invoke(); done?.invoke(null); return@post }
                route = r; dest = d; tracker = NavTracker(r); state = null
                preview = !start
                spokenStep = -1; spokenBand = -1
                remember(d)
                onChange?.invoke()
                done?.invoke(r)
                if (start) announceStart(r, d)
            }
        }
    }

    fun start() {
        val r = route ?: return
        preview = false
        spokenStep = -1; spokenBand = -1
        onChange?.invoke()
        dest?.let { announceStart(r, it) }
    }

    fun cancel() {
        generation++
        route = null; dest = null; tracker = null; state = null; preview = false; busy = false
        onChange?.invoke()
    }

    private fun announceStart(r: NavRoute, d: Dest) {
        val first = r.steps.firstOrNull { it.type != "depart" }
        val src = if (r.source == "oflayn") " Internet yo'q, o'yin xaritasi bo'yicha." else ""
        say("Yo'l tayyor: ${d.name}. ${UzNav.distance(r.length)}, taxminan ${UzNav.duration(r.duration).replace("daq", "daqiqa")}.$src" +
            (first?.let { " " + UzNav.instruction(it, it.at) } ?: ""))
    }

    private fun offline(from: LatLon, to: LatLon, name: String): NavRoute? {
        val g = city.graph
        val (fx, fz) = city.toLocal(from.lat, from.lon)
        val (tx, tz) = city.toLocal(to.lat, to.lon)
        val steps = g.route(g.nearestNode(fx, fz), g.nearestNode(tx, tz)) ?: return null
        if (steps.isEmpty()) return null
        return Route(city, steps, name).toNav(city)
    }

    /** Har kadrda: joy (GPS yoki o'yindagi mashina) bo'yicha holat, ovoz, qayta hisoblash. */
    fun update(p: LatLon, timeSec: Double) {
        val t = tracker ?: return
        val st = t.update(p, timeSec)
        state = st
        if (preview) return
        val d = dest ?: return
        if (st.arrived) {
            say("Manzilga yetib keldingiz: ${d.name}")
            onToast?.invoke("Yetib keldingiz: ${d.name}")
            cancel(); return
        }
        val now = System.currentTimeMillis()
        if (st.reroute && !busy && now - lastReroute > 10_000) {
            lastReroute = now
            onToast?.invoke("Yo'l qayta hisoblanmoqda…")
            say("Yo'l qayta hisoblanmoqda")
            routeTo(d, p, start = true)
            return
        }
        // Ovoz: manevrgacha 800, 300, 100 m va "hozir" (25 m).
        val next = st.next ?: return
        val idx = route?.steps?.indexOf(next) ?: return
        val band = when { st.toNext < 28 -> 3; st.toNext < 110 -> 2; st.toNext < 320 -> 1; st.toNext < 820 -> 0; else -> -1 }
        if (band < 0) return
        if (idx != spokenStep) { spokenStep = idx; spokenBand = -1 }
        if (band > spokenBand) {
            // Juda qisqa qadamda "800 m" ni o'tkazib yuboramiz.
            if (!(band == 0 && next.distance + st.toNext < 400)) say(st.instruction)
            spokenBand = band
        }
    }

    private fun say(s: String) { if (voice) host.pegasus.speaker.say(s) }

    // ---------- So'nggi manzillar ----------

    private fun remember(d: Dest) {
        val list = recent().filter { Geo.dist(it.at, d.at) > 60 }.toMutableList()
        list.add(0, d)
        val enc = list.take(6).joinToString("\n") { "${it.name.replace('\t', ' ').replace('\n', ' ')}\t${it.at.lat}\t${it.at.lon}\t${it.detail.replace('\t', ' ').replace('\n', ' ')}" }
        prefs.edit().putString("recent", enc).apply()
    }

    fun recent(): List<Dest> = prefs.getString("recent", "").orEmpty().lines().mapNotNull { l ->
        val p = l.split('\t'); if (p.size < 3) return@mapNotNull null
        val la = p[1].toDoubleOrNull() ?: return@mapNotNull null; val lo = p[2].toDoubleOrNull() ?: return@mapNotNull null
        Dest(p[0], LatLon(la, lo), p.getOrElse(3) { "" })
    }

    fun release() { io.shutdownNow() }

    companion object {
        /** HTTP GET (6 s), OpenStreetMap xizmatlari talab qilganidek ilova nomi bilan. */
        fun get(url: String): String {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", TileCache.USER_AGENT)
            c.setRequestProperty("Accept-Language", "uz,ru;q=0.8,en;q=0.6")
            try {
                if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
                return c.inputStream.bufferedReader().use { it.readText() }
            } finally { c.disconnect() }
        }
    }
}

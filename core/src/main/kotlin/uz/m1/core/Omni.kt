package uz.m1.core

import kotlin.math.ln

/**
 * Aqlli manzil qatori: yozilayotgan matnga tarix va xatcho'plardan eng mos saytlar, ochish yoki qidirish taklifi.
 * Hammasi qurilmada hisoblanadi; tashqariga hech narsa yuborilmaydi.
 */
object Omni {
    class Entry(val url: String, val title: String, val visits: Int = 1, val ageHours: Float = 0f, val mark: Boolean = false)
    enum class Kind { GO, SITE, SEARCH }
    data class Hint(val title: String, val url: String, val kind: Kind)

    private const val SEARCH = "https://www.google.com/search?q="
    fun host(url: String): String = url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.").lowercase()
    private fun bare(url: String) = url.substringAfter("://").removePrefix("www.").lowercase().trimEnd('/')
    /** Ko'p va yaqinda ochilgan, xatcho'pdagi sayt yuqoriroq. */
    fun worth(e: Entry) = (if (e.mark) 3f else 0f) + ln(1f + e.visits) * 2f + 1f / (1f + e.ageHours / 24f)

    /** Bosh sahifadagi tezkor kataklar: har saytdan bittasi, eng qadrlilari. */
    fun top(list: List<Entry>, n: Int = 8): List<Entry> = list.filter { host(it.url).isNotEmpty() }.groupBy { host(it.url) }
        .map { (_, l) -> l.maxByOrNull(::worth)!!.let { b -> Entry(b.url, b.title, l.sumOf { it.visits }, l.minOf { it.ageHours }, l.any { it.mark }) } }
        .sortedByDescending(::worth).take(n)

    fun hints(q0: String, list: List<Entry>, n: Int = 6): List<Hint> {
        val q = q0.trim().lowercase(); if (q.isEmpty()) return emptyList()
        val out = ArrayList<Hint>()
        val url = AddressInput.toUrl(q0.trim(), SEARCH); val search = SEARCH + java.net.URLEncoder.encode(q0.trim(), "UTF-8")
        if (url != null && url != search) out += Hint("Ochish: ${bare(url)}", url, Kind.GO)
        val words = q.split(' ').filter { it.isNotEmpty() }
        val scored = ArrayList<Pair<Entry, Float>>()
        for (e in list) {
            val h = host(e.url); val b = bare(e.url); val t = e.title.lowercase()
            val s = when {
                h.startsWith(q) -> 6f
                b.startsWith(q) -> 5f
                words.all { w -> t.split(' ', '-', '|', '·', ':').any { it.startsWith(w) } } -> 3.5f
                words.all { w -> w in b || w in t } -> 1.5f
                else -> 0f
            }
            if (s > 0) scored += e to s + worth(e) * .4f
        }
        val seen = HashSet<String>(); out.forEach { seen += bare(it.url) }
        for ((e, _) in scored.sortedByDescending { it.second }) { if (out.size >= n - 1) break; if (seen.add(bare(e.url))) out += Hint(e.title.ifBlank { bare(e.url) }, e.url, Kind.SITE) }
        out += Hint("Qidirish: ${q0.trim()}", search, Kind.SEARCH)
        return out
    }
}

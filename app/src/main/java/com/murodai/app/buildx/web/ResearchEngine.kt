package com.murodai.app.buildx.web

import com.murodai.app.buildx.ai.FederatedClient
import com.murodai.app.buildx.ai.TaskKind
import com.murodai.app.buildx.core.EventBus
import com.murodai.app.buildx.core.Http
import com.murodai.app.buildx.core.KeyVault
import com.murodai.app.buildx.orchestrator.Prompts
import com.murodai.app.engine.Msg
import com.murodai.app.knowledge.WebAccess
import com.murodai.app.knowledge.WebParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.jsoup.Jsoup
import java.net.URLEncoder

data class SourceStatus(val name: String, val ok: Boolean, val count: Int, val note: String)
data class SearchOutcome(val hits: List<WebHit>, val sources: List<SourceStatus>)
data class ResearchReport(val question: String, val answer: String, val sources: List<WebHit>, val read: Int, val searchSources: List<SourceStatus>, val aiUsed: String?)

/**
 * Ko'p manbali qidiruv (OMEGA 7.3, 5.4). Bir vaqtda bir nechta manba so'raladi, natijalar birlashtiriladi;
 * biri ishlamasa boshqalari davom etadi. Rasmiy API kaliti bo'lsa (Google CSE, Brave) — ular ishlatiladi.
 * Google HTML'ini to'g'ridan-to'g'ri o'qish o'rniga Google brauzer (WebView) orqali ochiladi — AgentBrowser.
 */
class ResearchEngine(private val vault: KeyVault, private val web: WebAccess, private val ai: FederatedClient, private val events: EventBus) {

    enum class Source(val title: String) { GOOGLE_API("Google API"), BRAVE_API("Brave API"), DUCKDUCKGO("DuckDuckGo"), BING("Bing"), WIKIPEDIA("Vikipediya"), GITHUB("GitHub"), STACKOVERFLOW("Stack Overflow") }

    fun availableSources(): List<Source> = Source.entries.filter {
        when (it) {
            Source.GOOGLE_API -> vault.has(KeyVault.Key.GOOGLE_CSE_KEY) && vault.has(KeyVault.Key.GOOGLE_CSE_CX)
            Source.BRAVE_API -> vault.has(KeyVault.Key.BRAVE)
            else -> true
        }
    }

    suspend fun search(query: String, sources: Set<Source> = availableSources().toSet() - Source.STACKOVERFLOW - Source.GITHUB, perSource: Int = 8): SearchOutcome = coroutineScope {
        val jobs = sources.map { s ->
            async(Dispatchers.IO) {
                val r = withTimeoutOrNull(20_000) { runCatching { one(s, query, perSource) } }
                when {
                    r == null -> s to Result.failure<List<WebHit>>(IllegalStateException("vaqt tugadi"))
                    else -> s to r
                }
            }
        }
        val results = jobs.awaitAll()
        val statuses = results.map { (s, r) ->
            SourceStatus(s.title, r.isSuccess && r.getOrNull().orEmpty().isNotEmpty(), r.getOrNull()?.size ?: 0, r.exceptionOrNull()?.message?.take(120) ?: "")
        }
        // Navbatma-navbat aralashtirish: har manbadan birinchi, keyin ikkinchi... (bitta manba ustun bo'lib qolmasin)
        val lists = results.mapNotNull { it.second.getOrNull() }
        val merged = mutableListOf<WebHit>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) lists.forEach { l -> l.getOrNull(i)?.let { merged += it } }
        val clean = HitParsers.clean(merged)
        events.info("research", "«${query.take(60)}»: ${clean.size} natija, ${statuses.count { it.ok }}/${statuses.size} manba ishladi")
        SearchOutcome(clean, statuses)
    }

    private suspend fun one(s: Source, q: String, n: Int): List<WebHit> = when (s) {
        Source.GOOGLE_API -> {
            val key = vault.get(KeyVault.Key.GOOGLE_CSE_KEY)!!; val cx = vault.get(KeyVault.Key.GOOGLE_CSE_CX)!!
            HitParsers.googleCse(getText("https://www.googleapis.com/customsearch/v1?key=${enc(key)}&cx=${enc(cx)}&num=${n.coerceAtMost(10)}&q=${enc(q)}"))
        }
        Source.BRAVE_API -> HitParsers.brave(getText("https://api.search.brave.com/res/v1/web/search?count=$n&q=${enc(q)}", "X-Subscription-Token" to vault.get(KeyVault.Key.BRAVE)!!))
        Source.DUCKDUCKGO -> WebParsers.parseDuckDuckGo(getText("https://html.duckduckgo.com/html/?q=${enc(q)}")).take(n).map { WebHit(it.title, it.url, it.snippet, "DuckDuckGo") }
        Source.BING -> parseBing(getText("https://www.bing.com/search?q=${enc(q)}&setlang=uz")).take(n)
        Source.WIKIPEDIA -> (web.wikipediaSearch(q, "uz", 3) + web.wikipediaSearch(q, "en", n) + web.wikipediaSearch(q, "ru", 3))
            .map { WebHit(it.title, it.url, it.snippet, "Vikipediya") }
        Source.GITHUB -> HitParsers.githubRepos(getText("https://api.github.com/search/repositories?per_page=$n&q=${enc(q)}", "Accept" to "application/vnd.github+json"))
        Source.STACKOVERFLOW -> HitParsers.stackExchange(getText("https://api.stackexchange.com/2.3/search/advanced?order=desc&sort=relevance&site=stackoverflow&pagesize=$n&q=${enc(q)}"))
    }

    private fun parseBing(html: String): List<WebHit> = Jsoup.parse(html).select("li.b_algo").mapNotNull { li ->
        val a = li.selectFirst("h2 a") ?: return@mapNotNull null
        WebHit(a.text(), a.attr("href"), li.selectFirst(".b_caption p, p")?.text().orEmpty(), "Bing")
    }

    private suspend fun getText(url: String, vararg headers: Pair<String, String>): String {
        val b = Request.Builder().url(url).header("User-Agent", WebAccess.UA).header("Accept-Language", "uz,ru;q=0.8,en;q=0.7")
        headers.forEach { (k, v) -> b.header(k, v) }
        val r = Http.call(b.get().build())
        if (r.code !in 200..299) throw IllegalStateException("HTTP ${r.code}")
        return r.body
    }

    /**
     * To'liq tadqiqot: qidirish → eng yaxshi [readTop] sahifani o'qish → AI manbalarga tayangan holda javob yozadi.
     * AI ishlamasa — manbalar va parchalar baribir qaytadi (natija yo'qolmaydi).
     */
    suspend fun research(question: String, readTop: Int = 4, extraHits: List<WebHit> = emptyList(), onStep: (String) -> Unit = {}): ResearchReport {
        onStep("Bir nechta qidiruv tizimidan izlanmoqda…")
        val found = search(question)
        val hits = HitParsers.clean(extraHits + found.hits)
        if (hits.isEmpty()) return ResearchReport(question, "Hech bir manbadan natija kelmadi. Internetni tekshiring yoki brauzer rejimida (Google) qidiring.", emptyList(), 0, found.sources, null)
        onStep("${hits.size} natija topildi. Eng mos ${readTop} ta sahifa o'qilmoqda…")
        val pages = coroutineScope {
            hits.take(readTop + 2).map { h -> async(Dispatchers.IO) { withTimeoutOrNull(15_000) { runCatching { web.read(h.url, 5000) }.getOrNull() }?.let { h to it } } }
                .awaitAll().filterNotNull().take(readTop)
        }
        val ctx = buildString {
            hits.take(12).forEachIndexed { i, h ->
                val page = pages.firstOrNull { it.first.url == h.url }?.second
                append("[${i + 1}] ${h.title} — ${h.url}\n")
                append(UntrustedContent.wrap(h.url, page?.text ?: h.snippet, if (page != null) 3500 else 400)).append("\n\n")
            }
        }
        onStep("AI manbalarni tahlil qilmoqda…")
        val ans = runCatching {
            withContext(Dispatchers.IO) { ai.complete(TaskKind.DOCS, listOf(Msg("system", Prompts.RESEARCH), Msg("user", "Savol: $question\n\nManbalar:\n$ctx")), 2500) }
        }
        val answer = ans.getOrNull()?.text ?: ("AI ishlamadi (${ans.exceptionOrNull()?.message?.take(160)}). Topilgan manbalar:\n" +
            hits.take(10).mapIndexed { i, h -> "[${i + 1}] ${h.title}\n${h.snippet}" }.joinToString("\n\n"))
        return ResearchReport(question, answer, hits.take(12), pages.size, found.sources, ans.getOrNull()?.model?.displayName)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}

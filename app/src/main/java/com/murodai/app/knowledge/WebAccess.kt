package com.murodai.app.knowledge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class SearchResult(val title: String, val url: String, val snippet: String)
data class WebPage(val url: String, val title: String, val text: String)
data class FeedItem(val title: String, val link: String, val summary: String)

/** Internetga chiqish: qidiruv (DuckDuckGo + Vikipediya), sahifa matnini o'qish, RSS/Atom. */
class WebAccess(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).followRedirects(true).build(),
) {
    private fun get(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "uz,ru;q=0.8,en;q=0.7").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}: $url")
            return r.body?.string().orEmpty()
        }
    }

    suspend fun search(query: String, limit: Int = 6): List<SearchResult> = withContext(Dispatchers.IO) {
        val ddg = runCatching { duckDuckGo(query, limit) }.getOrDefault(emptyList())
        if (ddg.isNotEmpty()) ddg else wikipediaSearch(query, "en", limit) + wikipediaSearch(query, "uz", 3)
    }

    private fun duckDuckGo(query: String, limit: Int): List<SearchResult> {
        val url = "https://html.duckduckgo.com/html/".toHttpUrl().newBuilder().addQueryParameter("q", query).build().toString()
        return WebParsers.parseDuckDuckGo(get(url)).take(limit)
    }

    fun wikipediaSearch(query: String, lang: String, limit: Int): List<SearchResult> = runCatching {
        val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
            .addQueryParameter("action", "query").addQueryParameter("list", "search")
            .addQueryParameter("srsearch", query).addQueryParameter("format", "json").addQueryParameter("srlimit", limit.toString())
            .build().toString()
        val arr = JSONObject(get(url)).getJSONObject("query").getJSONArray("search")
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val title = o.getString("title")
            SearchResult(title, "https://$lang.wikipedia.org/wiki/" + title.replace(' ', '_'), Jsoup.parse(o.optString("snippet")).text())
        }
    }.getOrDefault(emptyList())

    suspend fun read(url: String, maxChars: Int = 8000): WebPage = withContext(Dispatchers.IO) {
        require(url.startsWith("http://") || url.startsWith("https://")) { "Noto'g'ri manzil" }
        val doc = Jsoup.parse(get(url), url)
        WebPage(url, doc.title(), WebParsers.mainText(doc).take(maxChars))
    }

    suspend fun feed(url: String): List<FeedItem> = withContext(Dispatchers.IO) { WebParsers.parseFeed(get(url)) }

    companion object {
        const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36 MurodAI/1.0"
    }
}

/** HTML/XML tahlilchilari — sof funksiyalar (unit-test). */
object WebParsers {
    fun parseDuckDuckGo(html: String): List<SearchResult> {
        val doc = Jsoup.parse(html)
        return doc.select("div.result, div.web-result").mapNotNull { r ->
            val a = r.selectFirst("a.result__a") ?: return@mapNotNull null
            val href = decodeDdg(a.attr("href"))
            if (!href.startsWith("http")) return@mapNotNull null
            SearchResult(a.text(), href, r.selectFirst(".result__snippet")?.text().orEmpty())
        }.distinctBy { it.url }
    }

    fun decodeDdg(href: String): String {
        val idx = href.indexOf("uddg=")
        if (idx < 0) return if (href.startsWith("//")) "https:$href" else href
        val enc = href.substring(idx + 5).substringBefore('&')
        return URLDecoder.decode(enc, "UTF-8")
    }

    fun mainText(doc: Document): String {
        doc.select("script, style, noscript, nav, footer, header, aside, form, iframe, svg").remove()
        val root = doc.selectFirst("article") ?: doc.selectFirst("main") ?: doc.selectFirst("#content") ?: doc.body() ?: return ""
        val blocks = root.select("h1, h2, h3, p, li, pre, td").map { it.text().trim() }.filter { it.length > 1 }
        val text = if (blocks.isNotEmpty()) blocks.joinToString("\n") else root.text()
        return text.replace(Regex("\\n{3,}"), "\n\n")
    }

    fun parseFeed(xml: String): List<FeedItem> {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val rss = doc.select("item").map {
            FeedItem(it.selectFirst("title")?.text().orEmpty(), it.selectFirst("link")?.text().orEmpty(),
                Jsoup.parse(it.selectFirst("description")?.text().orEmpty()).text())
        }
        if (rss.isNotEmpty()) return rss
        return doc.select("entry").map {
            val link = it.selectFirst("link[href]")?.attr("href") ?: it.selectFirst("link")?.text().orEmpty()
            FeedItem(it.selectFirst("title")?.text().orEmpty(), link,
                Jsoup.parse(it.selectFirst("summary")?.text() ?: it.selectFirst("content")?.text().orEmpty()).text())
        }
    }
}

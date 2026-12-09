package com.murodai.app

import com.murodai.app.knowledge.WebParsers
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebParsersTest {
    @Test fun parsesRss() {
        val xml = """<rss><channel><item><title>Yangilik 1</title><link>https://a.uz/1</link><description>Matn &lt;b&gt;bir&lt;/b&gt;</description></item>
            <item><title>Yangilik 2</title><link>https://a.uz/2</link><description>Ikki</description></item></channel></rss>"""
        val items = WebParsers.parseFeed(xml)
        assertEquals(2, items.size)
        assertEquals("https://a.uz/1", items[0].link)
        assertEquals("Yangilik 2", items[1].title)
    }

    @Test fun parsesAtom() {
        val xml = """<feed><entry><title>Atom</title><link href="https://b.uz/x"/><summary>S</summary></entry></feed>"""
        val items = WebParsers.parseFeed(xml)
        assertEquals("https://b.uz/x", items.single().link)
    }

    @Test fun decodesDuckDuckGoRedirect() {
        assertEquals("https://kun.uz/news", WebParsers.decodeDdg("//duckduckgo.com/l/?uddg=https%3A%2F%2Fkun.uz%2Fnews&rut=abc"))
        assertEquals("https://x.uz", WebParsers.decodeDdg("https://x.uz"))
    }

    @Test fun parsesDuckDuckGoHtml() {
        val html = """<div class="result"><a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fa.uz">A sarlavha</a>
            <a class="result__snippet">Qisqa</a></div>"""
        val r = WebParsers.parseDuckDuckGo(html)
        assertEquals("https://a.uz", r.single().url)
        assertEquals("A sarlavha", r.single().title)
    }

    @Test fun mainTextPrefersArticle() {
        val doc = Jsoup.parse("<body><nav>Menyu</nav><article><h1>Sarlavha</h1><p>Asosiy matn bu yerda.</p></article><footer>F</footer></body>")
        val t = WebParsers.mainText(doc)
        assertTrue(t.contains("Asosiy matn")); assertTrue(!t.contains("Menyu"))
    }
}

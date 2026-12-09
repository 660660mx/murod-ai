package com.murodai.app.agent

import com.murodai.app.core.AppSettings
import com.murodai.app.engine.EngineHub
import com.murodai.app.engine.EngineState
import com.murodai.app.engine.Msg
import com.murodai.app.knowledge.KnowledgeDb
import com.murodai.app.knowledge.Learner
import com.murodai.app.knowledge.WebAccess
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun JSONObject.str(key: String): String = optString(key).trim()

/** Barcha o'rnatilgan asboblar. Yangi asbob qo'shish = shu ro'yxatga bitta obyekt. */
class BuiltinTools(
    private val web: WebAccess,
    private val db: KnowledgeDb,
    private val learner: Learner,
    private val hub: EngineHub,
    private val agents: AgentProfileStore,
    private val settings: () -> AppSettings,
) {
    val all: List<Tool> by lazy {
        listOf(webSearch, readUrl, knowledgeSearch, learnTopic, saveNote, remember, askAi, showScreen, express, openBrowser, calculate, currentTime, createAgent)
    }

    fun forProfile(p: AgentProfile): List<Tool> = if (p.tools.isEmpty()) all else all.filter { it.name in p.tools }

    private val webSearch = tool("web_search", "Internetdan qidirish (yangi, dolzarb ma'lumot uchun).", "{\"query\": \"so'rov\"}") { a, _ ->
        val q = a.str("query").ifBlank { return@tool "Xato: query bo'sh" }
        val res = web.search(q, 6)
        if (res.isEmpty()) "Hech narsa topilmadi" else res.mapIndexed { i, r -> "${i + 1}. ${r.title}\n${r.url}\n${r.snippet}" }.joinToString("\n\n")
    }

    private val readUrl = tool("read_url", "Veb sahifani ochib, asosiy matnini o'qish. Foydali bo'lsa bilim bazasiga avtomatik saqlanadi.", "{\"url\": \"https://...\"}") { a, _ ->
        val url = a.str("url")
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@tool "Xato: to'g'ri URL bering"
        val page = web.read(url, 7000)
        if (settings().learnFromSearch && page.text.length > 300 && !db.hasUrl(page.url)) {
            db.addDoc(page.title.ifBlank { url }, page.text, "Agent o'qidi", page.url, "web")
        }
        "Sarlavha: ${page.title}\nURL: ${page.url}\n\n${page.text}"
    }

    private val knowledgeSearch = tool("knowledge_search", "Ilovaning ichki bilim bazasidan (o'rganilgan sahifalar, yangiliklar, eslatmalar) qidirish. Internetsiz ishlaydi.", "{\"query\": \"so'rov\"}") { a, _ ->
        val hits = db.search(a.str("query"), 5)
        if (hits.isEmpty()) "Bilim bazasida mos ma'lumot yo'q" else hits.joinToString("\n\n") { "[${it.title}] ${it.url}\n${it.text}" }
    }

    private val learnTopic = tool("learn_topic", "Mavzuni internetdan o'rganib, bilim bazasiga bir nechta sahifa saqlash va kelajakda avtomatik yangilab turish.", "{\"topic\": \"mavzu\", \"follow\": true}") { a, _ ->
        val topic = a.str("topic").ifBlank { return@tool "Xato: topic bo'sh" }
        val n = learner.learnTopic(topic, 3)
        if (a.optBoolean("follow", false)) db.addTopic(topic)
        "\"$topic\" bo'yicha $n ta yangi sahifa bazaga qo'shildi" + if (a.optBoolean("follow", false)) " va mavzu kuzatuvga olindi." else "."
    }

    private val saveNote = tool("save_note", "Muhim ma'lumotni bilim bazasiga eslatma sifatida saqlash.", "{\"title\": \"sarlavha\", \"text\": \"matn\"}") { a, _ ->
        val text = a.str("text").ifBlank { return@tool "Xato: text bo'sh" }
        db.addDoc(a.str("title").ifBlank { text.take(60) }, text, "Agent eslatmasi", "note:" + System.currentTimeMillis(), "note")
        "Saqlandi"
    }

    private val remember = tool("remember", "Foydalanuvchi haqidagi doimiy faktni xotiraga yozish (ism, qiziqish, maqsad, afzallik).", "{\"fact\": \"fakt\"}") { a, _ ->
        if (db.addFact(a.str("fact"), "agent")) "Eslab qolindi" else "Bu fakt allaqachon bor yoki bo'sh"
    }

    private val askAi = tool(
        "ask_ai",
        "Boshqa AI'ga savol berish (ulangan onlayn provayder yoki lokal model). Kuchliroq yoki ixtisoslashgan AI kerak bo'lsa ishlat.",
        "{\"ai\": \"provayder nomi yoki 'local'\", \"prompt\": \"savol\"}",
    ) { a, _ ->
        val prompt = a.str("prompt").ifBlank { return@tool "Xato: prompt bo'sh" }
        val name = a.str("ai")
        val engine = if (name.equals("local", true)) hub.activeLocal.value?.takeIf { it.state.value is EngineState.Ready }
        else hub.remote(name) ?: hub.remoteEngines().firstOrNull()
        engine ?: return@tool "Bunday AI ulanmagan. Mavjud: " + (hub.remoteEngines().map { it.account.name } + listOfNotNull(hub.activeLocal.value?.let { "local" })).joinToString()
        val sb = StringBuilder()
        engine.generate(listOf(Msg("user", prompt)), 1500).collect { sb.append(it) }
        "${engine.title} javobi:\n$sb"
    }

    private val showScreen = tool(
        "show_screen",
        "AI ekranida HTML/SVG/JS ko'rsatish: diagramma, rasm, animatsiya, o'yin maydoni, kichik o'yin. So'zsiz tushuntirish uchun.",
        "{\"html\": \"<!DOCTYPE html>...\"}",
    ) { a, ctx ->
        val html = a.str("html").ifBlank { return@tool "Xato: html bo'sh" }
        ctx.showOnScreen(html)
        "Ekranda ko'rsatildi"
    }

    private val express = tool(
        "express",
        "Fikr yoki kayfiyatni so'zsiz — rang va harakat bilan ifodalash. mood: ${ExpressionArt.moods.joinToString("|") { it.key }}.",
        "{\"mood\": \"happy\", \"colors\": [\"#FFD54F\"], \"energy\": 0.7, \"symbol\": \"☀\", \"caption\": \"ixtiyoriy\"}",
    ) { a, ctx ->
        val colors = a.optJSONArray("colors")?.let { arr -> List(arr.length()) { arr.optString(it) } } ?: emptyList()
        ctx.showOnScreen(ExpressionArt.render(a.str("mood"), colors, a.optDouble("energy", 0.5), a.str("symbol"), a.str("caption")))
        "Ifoda ekranda ko'rsatildi"
    }

    private val openBrowser = tool("open_browser", "Ichki brauzerda sahifani foydalanuvchiga ochib ko'rsatish.", "{\"url\": \"https://...\"}") { a, ctx ->
        val url = a.str("url")
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@tool "Xato: to'g'ri URL bering"
        ctx.openBrowser(url)
        "Brauzerda ochildi: $url"
    }

    private val calculate = tool("calculate", "Aniq matematik hisob (+ - * / ^ % qavslar, sqrt, sin, cos, log, pi).", "{\"expr\": \"2*(3+4)\"}") { a, _ ->
        runCatching { Calculator.format(Calculator.eval(a.str("expr"))) }.getOrElse { "Xato: ${it.message}" }
    }

    private val currentTime = tool("current_time", "Hozirgi sana va vaqt.", "{}") { _, _ ->
        SimpleDateFormat("yyyy-MM-dd HH:mm, EEEE", Locale.US).format(Date())
    }

    private val createAgent = tool(
        "create_agent",
        "Yangi mutaxassis agent yaratish (foydalanuvchi so'rasa). tools bo'sh bo'lsa barcha asboblar.",
        "{\"name\": \"nomi\", \"emoji\": \"🤖\", \"persona\": \"vazifasi va xarakteri\", \"tools\": [\"web_search\"]}",
    ) { a, _ ->
        val name = a.str("name").ifBlank { return@tool "Xato: name bo'sh" }
        val tools = a.optJSONArray("tools")?.let { arr -> List(arr.length()) { arr.optString(it) } }?.filter { t -> all.any { it.name == t } } ?: emptyList()
        agents.save(AgentProfile(AgentProfileStore.newId(name), name, a.str("emoji").ifBlank { "🤖" }, a.str("persona"), tools))
        "\"$name\" agenti yaratildi. Uni Agentlar bo'limidan tanlash mumkin."
    }

    companion object {
        const val TIMEOUT_MS = 90_000L

        fun tool(name: String, description: String, argsHint: String, body: suspend (JSONObject, ToolContext) -> String): Tool = object : Tool {
            override val name = name
            override val description = description
            override val argsHint = argsHint
            override suspend fun run(args: JSONObject, ctx: ToolContext): String = withTimeout(TIMEOUT_MS) { body(args, ctx) }
        }
    }
}

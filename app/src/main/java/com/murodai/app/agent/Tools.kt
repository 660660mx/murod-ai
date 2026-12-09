package com.murodai.app.agent

import org.json.JSONObject

/** Agent asbobi (plagin). Yangi imkoniyat = yangi Tool; agent uni avtomatik ko'radi va ishlatadi. */
interface Tool {
    val name: String
    val description: String
    /** Argumentlar tavsifi, masalan: {"query": "qidiruv so'zi"} */
    val argsHint: String
    suspend fun run(args: JSONObject, ctx: ToolContext): String
}

/** Asbob ishlayotganda UI'ga yuboriladigan hodisalar. */
interface ToolContext {
    fun showOnScreen(html: String)
    fun openBrowser(url: String)
}

data class ToolCall(val name: String, val args: JSONObject)

/** Model javobidan asbob chaqiruvini ajratish — sof funksiya (unit-test). */
object ToolProtocol {
    private val fenced = Regex("```tool\\s*\\n?([\\s\\S]*?)```")
    private val tagged = Regex("<tool>([\\s\\S]*?)</tool>")

    fun parse(text: String): ToolCall? {
        val raw = fenced.find(text)?.groupValues?.get(1) ?: tagged.find(text)?.groupValues?.get(1) ?: return null
        return runCatching {
            val json = raw.trim().let { t -> t.substring(t.indexOf('{'), t.lastIndexOf('}') + 1) }
            val o = JSONObject(json)
            ToolCall(o.getString("tool"), o.optJSONObject("args") ?: JSONObject())
        }.getOrNull()
    }

    /** Foydalanuvchiga ko'rsatiladigan matndan asbob bloklarini olib tashlash. */
    fun strip(text: String): String = text.replace(fenced, "").replace(tagged, "").trim()

    fun instructions(tools: List<Tool>): String = buildString {
        append("ASBOBLAR. Kerak bo'lsa, javob o'rniga FAQAT bitta asbob chaqiruvini shu formatda yoz:\n")
        append("```tool\n{\"tool\": \"nomi\", \"args\": {...}}\n```\n")
        append("Natija keyingi xabarda \"ASBOB NATIJASI\" bo'lib keladi; keyin davom et yoki yakuniy javob ber. ")
        append("Yakuniy javobda asbob bloki bo'lmasin. Mavjud asboblar:\n")
        tools.forEach { append("- ").append(it.name).append(": ").append(it.description).append(" Argumentlar: ").append(it.argsHint).append('\n') }
    }
}

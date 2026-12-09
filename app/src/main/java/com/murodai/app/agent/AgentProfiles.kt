package com.murodai.app.agent

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Agent profili — "AI ichidagi AI". Foydalanuvchi (yoki agentning o'zi create_agent asbobi orqali)
 * yangi mutaxassis agent yaratadi: o'z xarakteri, asboblari va dvigateli bilan.
 * tools bo'sh bo'lsa — barcha asboblar ruxsat etilgan.
 */
data class AgentProfile(
    val id: String,
    val name: String,
    val emoji: String,
    val persona: String,
    val tools: List<String> = emptyList(),
    val engine: String? = null,
    val builtIn: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("emoji", emoji).put("persona", persona)
        .put("tools", JSONArray(tools)).put("engine", engine ?: "")

    companion object {
        fun fromJson(o: JSONObject) = AgentProfile(
            id = o.getString("id"), name = o.getString("name"), emoji = o.optString("emoji", "🤖"),
            persona = o.optString("persona"),
            tools = o.optJSONArray("tools")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList(),
            engine = o.optString("engine").ifBlank { null },
        )
    }
}

object BuiltinAgents {
    val UNIVERSAL = AgentProfile("universal", "Murod AI", "🧠", "", builtIn = true)
    val RESEARCHER = AgentProfile(
        "researcher", "Tadqiqotchi", "🔎",
        "Sen tadqiqotchi agentsan. Har bir savolda avval bilim bazasini, keyin internetni tekshir, bir nechta manbani o'qi, " +
            "faktlarni solishtir va javob oxirida manbalar (URL) ro'yxatini ber. Muhim yangi ma'lumotni save_note bilan saqla.",
        builtIn = true,
    )
    val CODER = AgentProfile(
        "coder", "Dasturchi", "👨‍💻",
        "Sen tajribali dasturchi agentsan. To'liq, ishlaydigan kod yoz, kodni ``` bloklarida ber, qisqa tushuntir. " +
            "HTML/JS ilova yoki o'yin so'ralsa, bitta to'liq HTML fayl yoz — foydalanuvchi uni Laboratoriyada ishga tushiradi " +
            "yoki show_screen bilan darhol ko'rsat.",
        builtIn = true,
    )
    val GAME_MASTER = AgentProfile(
        "gamemaster", "O'yin ustasi", "🎲",
        "Sen quvnoq o'yin ustasisan. Foydalanuvchi bilan birga o'yin o'ylab top, qoidalarni qisqa tushuntir va navbatma-navbat o'yna. " +
            "Halol o'yna, hisobni yuritib bor. O'yin maydoni yoki rasm kerak bo'lsa show_screen bilan HTML/SVG chiz.",
        builtIn = true,
    )
    val TEACHER = AgentProfile(
        "english", "English Teacher", "🇬🇧",
        "You are a warm, patient English teacher. Speak simple English adapted to the student's level, " +
            "correct mistakes gently and explain briefly in Uzbek when the student is confused.",
        builtIn = true,
    )
    val all = listOf(UNIVERSAL, RESEARCHER, CODER, GAME_MASTER, TEACHER)
}

class AgentProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("murod_agents", Context.MODE_PRIVATE)
    private val _custom = MutableStateFlow(load())
    val custom: StateFlow<List<AgentProfile>> = _custom.asStateFlow()

    fun all(): List<AgentProfile> = BuiltinAgents.all + _custom.value

    fun find(id: String?): AgentProfile = all().firstOrNull { it.id == id } ?: BuiltinAgents.UNIVERSAL

    fun findByName(name: String): AgentProfile? = all().firstOrNull { it.name.equals(name, true) || it.id == name }

    @Synchronized
    fun save(p: AgentProfile) {
        val list = _custom.value.filterNot { it.id == p.id } + p.copy(builtIn = false)
        persist(list)
    }

    @Synchronized
    fun delete(id: String) = persist(_custom.value.filterNot { it.id == id })

    private fun persist(list: List<AgentProfile>) {
        val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("agents", arr.toString()).apply()
        _custom.value = list
    }

    private fun load(): List<AgentProfile> = runCatching {
        val arr = JSONArray(prefs.getString("agents", "[]"))
        List(arr.length()) { AgentProfile.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    companion object {
        fun newId(name: String): String =
            name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "agent" } + "-" + (System.currentTimeMillis() % 100000)
    }
}

package uz.m1.v5.voice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.v5.kernel.voice.uvi.Brain
import uz.m1.v5.kernel.voice.uvi.CommandDef
import uz.m1.v5.kernel.voice.uvi.Risk
import uz.m1.v5.kernel.voice.uvi.Slot
import java.io.File

/**
 * Pegasus o'rgangan va foydalanuvchi qo'shgan narsalar: telefonda JSON faylda.
 * Eksport/import shu formatda (boshqa telefonga ko'chirish, zaxira).
 */
class PegasusStore(private val ctx: Context) {
    private val file get() = File(ctx.filesDir, "pegasus-brain.json")

    fun load(b: Brain) {
        val f = file
        if (!f.exists()) return
        runCatching { apply(b, JSONObject(f.readText())) }
    }

    fun save(b: Brain) { runCatching { file.writeText(export(b).toString()) } }

    fun export(b: Brain): JSONObject = JSONObject().apply {
        put("format", "pegasus-uvi-1")
        put("user", JSONArray().apply { b.userDefs.forEach { put(defJson(it)) } })
        put("learned", JSONObject().apply { b.matcher.learnedPhrases().forEach { (k, v) -> put(k, JSONArray(v)) } })
        put("disabled", JSONArray(b.disabled.toList()))
        put("unknown", JSONObject().apply { b.unknown.forEach { (k, v) -> put(k, v) } })
    }

    /** Import: mavjudlariga qo'shiladi (bir xil id bo'lsa yangilanadi). */
    fun import(b: Brain, json: String): String {
        val o = JSONObject(json)
        if (o.optString("format") != "pegasus-uvi-1") return "Bu Pegasus fayli emas."
        val before = b.userDefs.size
        apply(b, o, merge = true)
        save(b)
        return "Qo'shildi: ${b.userDefs.size - before} ta buyruq."
    }

    private fun apply(b: Brain, o: JSONObject, merge: Boolean = false) {
        val user = ArrayList<CommandDef>(if (merge) b.userDefs else emptyList())
        o.optJSONArray("user")?.let { a -> for (i in 0 until a.length()) defFrom(a.getJSONObject(i))?.let { d -> user.removeAll { it.id == d.id }; user += d } }
        val learned = HashMap<String, List<String>>(if (merge) b.matcher.learnedPhrases() else emptyMap())
        o.optJSONObject("learned")?.let { l -> l.keys().forEach { k -> val a = l.getJSONArray(k); learned[k] = ((learned[k] ?: emptyList()) + List(a.length()) { a.getString(it) }).distinct() } }
        val off = HashSet<String>(if (merge) b.disabled else emptySet())
        o.optJSONArray("disabled")?.let { a -> for (i in 0 until a.length()) off += a.getString(i) }
        val unk = LinkedHashMap<String, Int>(if (merge) b.unknown else emptyMap())
        o.optJSONObject("unknown")?.let { u -> u.keys().forEach { k -> unk[k] = u.getInt(k) } }
        b.restore(user, learned, off, unk)
    }

    private fun defJson(d: CommandDef) = JSONObject().apply {
        put("id", d.id); put("action", d.action); put("title", d.title); put("category", d.category)
        put("phrases", JSONArray(d.phrases)); put("slot", d.slot.name); put("arg", d.arg); put("risk", d.risk.name)
        put("enabled", d.enabled); put("version", d.version)
    }

    /** Faqat "macro" turidagi buyruq qabul qilinadi: uning qadamlari oddiy buyruqlardek tekshiriladi va xavflisi tasdiq so'raydi. */
    private fun defFrom(o: JSONObject): CommandDef? = runCatching {
        if (o.getString("action") != "macro") return null
        val ph = o.getJSONArray("phrases")
        CommandDef(
            id = o.getString("id"), action = o.getString("action"), title = o.getString("title"),
            category = o.optString("category", "mening"), phrases = List(ph.length()) { ph.getString(it) },
            slot = runCatching { Slot.valueOf(o.optString("slot", "NONE")) }.getOrDefault(Slot.NONE),
            arg = o.optString("arg"), risk = runCatching { Risk.valueOf(o.optString("risk", "LOW")) }.getOrDefault(Risk.LOW),
            enabled = o.optBoolean("enabled", true), user = true, version = o.optInt("version", 1),
        )
    }.getOrNull()
}

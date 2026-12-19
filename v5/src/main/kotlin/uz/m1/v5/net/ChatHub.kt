package uz.m1.v5.net

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.kernel.net.Topics

/**
 * Chat, kanal va guruhlar (R-403) — ilova foydalanuvchilari orasida, o'sha ochiq pochta (MQTT relay) orqali, shifrlangan.
 *  - Kanal: nomi bilan ochiq (bir xil nomni yozgan har kim qo'shiladi).
 *  - Guruh: yopiq, kod yoki havola bilan qo'shiladi.
 *  - Shaxsiy chat: do'st bilan.
 * Xabarlar serverda saqlanmaydi: faqat onlayn bo'lganlar oladi, tarix telefonda (oxirgi 150 ta).
 */
object ChatHub {
    enum class Kind(val label: String) { CHANNEL("Kanal"), GROUP("Guruh"), DIRECT("Shaxsiy") }
    data class Line(val from: String, val name: String, val text: String, val time: Long, val bot: Boolean = false)
    class Channel(val code: String, var name: String, val kind: Kind) {
        val lines = ArrayList<Line>()
        var unread = 0
        val topic get() = "${Topics.ROOT}/c/${Topics.hash(code)}"
        val audioTopic get() = "${Topics.ROOT}/a/${Topics.hash(code)}"
        val box by lazy { SealedBox(code) }
        val link get() = "m1v5://g/${java.net.URLEncoder.encode(code, "UTF-8")}?n=${java.net.URLEncoder.encode(name, "UTF-8")}"
    }

    val channels = LinkedHashMap<String, Channel>()
    private val listeners = ArrayList<() -> Unit>()
    private val msgHooks = ArrayList<(Channel, Line) -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var prefs: android.content.SharedPreferences
    private var started = false

    fun init(ctx: Context) {
        if (started) return
        started = true
        prefs = ctx.getSharedPreferences("chat", 0)
        runCatching {
            val a = JSONArray(prefs.getString("channels", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val c = Channel(o.getString("c"), o.getString("n"), Kind.valueOf(o.getString("k")))
                val ls = o.optJSONArray("l") ?: JSONArray()
                for (j in 0 until ls.length()) { val l = ls.getJSONObject(j); c.lines += Line(l.getString("f"), l.getString("m"), l.getString("t"), l.getLong("w"), l.optBoolean("b")) }
                channels[c.code] = c
            }
        }
        if (channels.isEmpty()) joinChannel("Toshkent haydovchilari")
        channels.values.forEach { listen(it) }
    }

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    fun addHook(h: (Channel, Line) -> Unit) { msgHooks += h }
    private fun changed() = main.post { listeners.toList().forEach { it() } }

    private fun listen(c: Channel) {
        NetHub.roomHandlers[c.topic] = { payload ->
            c.box.open(payload)?.let { Msg.decode(it) }?.let { m -> main.post { receive(c, m) } }
        }
        NetHub.subscribe(c.topic)
    }

    private fun receive(c: Channel, m: Msg) {
        if (m.type != "cm") return
        if (m.from == NetHub.myId && m["b"] == null) return // o'zimizniki allaqachon qo'shilgan
        val line = Line(m.from, m["n"] ?: "?", m["t"] ?: return, System.currentTimeMillis(), m["b"] == "1")
        add(c, line)
        c.unread++
        msgHooks.toList().forEach { it(c, line) }
    }

    private fun add(c: Channel, l: Line) {
        c.lines += l
        while (c.lines.size > 150) c.lines.removeAt(0)
        save(); changed()
    }

    fun send(c: Channel, text: String, asBot: String? = null): Boolean {
        val t = text.trim(); if (t.isEmpty()) return false
        val fields = HashMap<String, String>()
        fields["n"] = asBot ?: NetHub.myName; fields["t"] = t
        if (asBot != null) fields["b"] = "1"
        val ok = NetHub.publish(c.topic, c.box.seal(Msg("cm", NetHub.myId, fields).encode()))
        if (asBot == null) add(c, Line(NetHub.myId, NetHub.myName, t, System.currentTimeMillis()))
        else add(c, Line(NetHub.myId, asBot, t, System.currentTimeMillis(), bot = true))
        return ok
    }

    fun joinChannel(name: String): Channel {
        val code = "kanal:" + name.trim().lowercase()
        return channels[code] ?: Channel(code, name.trim(), Kind.CHANNEL).also { channels[code] = it; listen(it); save(); changed() }
    }

    fun createGroup(name: String): Channel {
        val code = "guruh:" + Topics.code(10)
        return Channel(code, name.trim().ifEmpty { "Guruh" }, Kind.GROUP).also { channels[code] = it; listen(it); save(); changed() }
    }

    fun joinByCode(code: String, name: String): Channel =
        channels[code] ?: Channel(code, name, if (code.startsWith("kanal:")) Kind.CHANNEL else Kind.GROUP).also { channels[code] = it; listen(it); save(); changed() }

    fun direct(friendId: String, friendName: String): Channel {
        val ids = listOf(NetHub.myId, friendId).sorted()
        val code = "dm:${ids[0]}:${ids[1]}"
        return channels[code] ?: Channel(code, friendName, Kind.DIRECT).also { channels[code] = it; listen(it); save(); changed() }
    }

    fun leave(c: Channel) {
        channels.remove(c.code); NetHub.roomHandlers.remove(c.topic); NetHub.unsubscribe(c.topic); save(); changed()
    }

    private fun save() {
        if (!::prefs.isInitialized) return
        val a = JSONArray()
        for (c in channels.values) {
            val ls = JSONArray()
            for (l in c.lines.takeLast(150)) ls.put(JSONObject().put("f", l.from).put("m", l.name).put("t", l.text).put("w", l.time).put("b", l.bot))
            a.put(JSONObject().put("c", c.code).put("n", c.name).put("k", c.kind.name).put("l", ls))
        }
        prefs.edit().putString("channels", a.toString()).apply()
    }
}

/**
 * Oddiy botlar (R-403): foydalanuvchi o'zi yaratadi — "kalit so'z → javob" qoidalari va salomlashish.
 * Bot shu telefonda ilova ochiq turganda ishlaydi va tanlangan kanal/guruhda javob beradi.
 */
object Bots {
    class Bot(var name: String, var channel: String, val rules: MutableList<Pair<String, String>>, var on: Boolean = true)
    val bots = ArrayList<Bot>()
    private lateinit var prefs: android.content.SharedPreferences
    private val main = Handler(Looper.getMainLooper())
    private var hooked = false

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.getSharedPreferences("bots", 0)
        runCatching {
            val a = JSONArray(prefs.getString("bots", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i); val rs = o.getJSONArray("r")
                bots += Bot(o.getString("n"), o.getString("c"), MutableList(rs.length()) { val r = rs.getJSONArray(it); r.getString(0) to r.getString(1) }, o.optBoolean("on", true))
            }
        }
        if (!hooked) { hooked = true; ChatHub.addHook { c, l -> onLine(c, l) } }
    }

    fun save() {
        val a = JSONArray()
        for (b in bots) a.put(JSONObject().put("n", b.name).put("c", b.channel).put("on", b.on).put("r", JSONArray().apply { b.rules.forEach { put(JSONArray().put(it.first).put(it.second)) } }))
        prefs.edit().putString("bots", a.toString()).apply()
    }

    /** Javob topish (qoidalar, keyin o'rnatilgan buyruqlar). */
    fun answer(b: Bot, text: String): String? {
        val t = uz.m1.v5.kernel.voice.UzText.normalize(text)
        for ((k, v) in b.rules) if (k.isNotBlank() && t.contains(uz.m1.v5.kernel.voice.UzText.normalize(k))) return v
        return when {
            t.startsWith("/vaqt") -> "Hozir " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
            t.startsWith("/yordam") -> "Men ${b.name}. Bilgan so'zlarim: " + b.rules.joinToString(", ") { it.first }.ifEmpty { "hali yo'q" }
            else -> null
        }
    }

    private fun onLine(c: ChatHub.Channel, l: ChatHub.Line) {
        if (l.bot) return
        for (b in bots) if (b.on && b.channel == c.code) {
            val reply = answer(b, l.text) ?: continue
            main.postDelayed({ ChatHub.send(c, reply, asBot = b.name) }, 700)
        }
    }
}

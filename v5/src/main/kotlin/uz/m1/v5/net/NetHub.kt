package uz.m1.v5.net

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.v5.diag.Diag
import uz.m1.v5.kernel.net.Broker
import uz.m1.v5.kernel.net.GameStats
import uz.m1.v5.kernel.net.Matchmaker
import uz.m1.v5.kernel.net.MqttClient
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.Outcome
import uz.m1.v5.kernel.net.Rating
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.kernel.net.Topics

/**
 * Do'stlar va tarmoq markazi (R-301..305). Hammasi bepul ochiq MQTT serverlari orqali,
 * akkaunt va kalitsiz. Xabarlar shifrlangan; mavzu nomlari xeshlangan.
 *  - Do'st: identifikator almashiladi (QR, havola, yaqindagilar) — ikki tomon avtomatik do'st bo'ladi.
 *  - Onlayn holat: "last will" orqali — telefon uzilsa server o'zi "oflayn" deydi.
 *  - Xona: kod bilan; xonani ochgan telefon o'yinning "serveri" (hakam) bo'ladi.
 */
object NetHub {
    data class Friend(val id: String, var name: String, var online: Boolean = false, var stats: Map<String, Int> = emptyMap())
    data class Group(val name: String, val ids: List<String>)

    interface Events {
        fun onInvite(from: Friend, game: String, code: String) {}
        fun onDecline(from: Friend, game: String) {}
        fun onChanged() {}
    }

    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private val prefs by lazy { app.getSharedPreferences("net", Context.MODE_PRIVATE) }
    lateinit var myId: String; private set
    var myName: String = "O'yinchi"; private set
    val friends = LinkedHashMap<String, Friend>()
    val groups = ArrayList<Group>()
    val stats = HashMap<String, GameStats>()
    private val listeners = ArrayList<Events>()
    private var client: MqttClient? = null
    private val inboxBox by lazy { SealedBox(myId) }
    var notifyOnline = true; private set
    @Volatile var status = "ulanmagan"; private set

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        myId = prefs.getString("id", null) ?: Topics.userId().also { prefs.edit().putString("id", it).apply() }
        myName = prefs.getString("name", null) ?: "O'yinchi-${myId.take(4)}"
        notifyOnline = prefs.getBoolean("notifyOnline", true)
        runCatching {
            val a = JSONArray(prefs.getString("friends", "[]"))
            for (i in 0 until a.length()) a.getJSONObject(i).let { friends[it.getString("id")] = Friend(it.getString("id"), it.getString("name")) }
            val g = JSONArray(prefs.getString("groups", "[]"))
            for (i in 0 until g.length()) g.getJSONObject(i).let { o ->
                val ids = o.getJSONArray("ids"); groups += Group(o.getString("name"), List(ids.length()) { ids.getString(it) })
            }
            val s = JSONObject(prefs.getString("stats", "{}"))
            for (k in s.keys()) s.getJSONObject(k).let { o ->
                stats[k] = GameStats(o.optInt("w"), o.optInt("l"), o.optInt("d"), o.optInt("s"), o.optInt("b"), o.optInt("r", 1000), o.optInt("f"))
            }
        }
    }

    fun addListener(e: Events) { listeners += e }
    fun removeListener(e: Events) { listeners -= e }
    private fun changed() = main.post { listeners.toList().forEach { it.onChanged() } }

    val brokers: List<Broker> get() = prefs.getString("broker", null)?.let { Broker.parse(it) }?.let { listOf(it) + Broker.PUBLIC } ?: Broker.PUBLIC
    var customBroker: String
        get() = prefs.getString("broker", "") ?: ""
        set(v) { prefs.edit().putString("broker", v.trim().ifBlank { null }).apply(); restart() }

    // ---------- Ulanish ----------

    fun start() {
        if (client != null) return
        val c = MqttClient("m1v5-$myId-${Topics.code(4)}", { brokers }, Topics.presence(myId) to "0".toByteArray())
        c.listener = object : MqttClient.Listener {
            override fun onConnected(broker: Broker) {
                status = "ulangan: $broker"; Diag.net = status
                c.publish(Topics.presence(myId), "1|$myName".toByteArray(), retain = true)
                publishStats()
                changed()
            }
            override fun onDisconnected(reason: String) { status = "qayta ulanmoqda…"; Diag.net = status; changed() }
            override fun onMessage(topic: String, payload: ByteArray, retained: Boolean) = handle(topic, payload, retained)
        }
        c.subscribe(Topics.inbox(myId))
        for (f in friends.values) { c.subscribe(Topics.presence(f.id)); c.subscribe(Topics.stats(f.id)) }
        client = c
        c.start()
    }

    fun stop() {
        client?.let { it.publish(Topics.presence(myId), "0".toByteArray(), retain = true); it.stop() }
        client = null
        status = "ulanmagan"
    }

    private fun restart() { stop(); start() }
    val connected get() = client?.connected == true

    fun publish(topic: String, payload: ByteArray, retain: Boolean = false) = client?.publish(topic, payload, retain) == true
    fun subscribe(topic: String) = client?.subscribe(topic)
    fun unsubscribe(topic: String) = client?.unsubscribe(topic)

    // ---------- Profil va do'stlar ----------

    fun rename(n: String) {
        myName = n.trim().take(24).ifBlank { myName }
        prefs.edit().putString("name", myName).apply()
        client?.publish(Topics.presence(myId), "1|$myName".toByteArray(), retain = true)
        changed()
    }

    /** Do'st qo'shish havolasi (QR ichida ham shu). */
    fun friendLink() = "m1v5://f/$myId?n=" + java.net.URLEncoder.encode(myName, "UTF-8")

    fun addFriend(id: String, name: String, notifyThem: Boolean = true): Boolean {
        if (id == myId || id.isBlank()) return false
        val isNew = !friends.containsKey(id)
        friends.getOrPut(id) { Friend(id, name) }.name = name.ifBlank { "Do'st" }
        saveFriends()
        client?.subscribe(Topics.presence(id)); client?.subscribe(Topics.stats(id))
        if (notifyThem && isNew) sendTo(id, Msg("hello", myId, mapOf("name" to myName)))
        changed()
        return isNew
    }

    fun removeFriend(id: String) {
        friends.remove(id); saveFriends()
        client?.unsubscribe(Topics.presence(id)); client?.unsubscribe(Topics.stats(id))
        changed()
    }

    fun addGroup(name: String, ids: List<String>) { groups += Group(name, ids); saveGroups(); changed() }
    fun removeGroup(g: Group) { groups.remove(g); saveGroups(); changed() }

    fun invite(friendId: String, game: String, code: String) =
        sendTo(friendId, Msg("invite", myId, mapOf("name" to myName, "game" to game, "code" to code)))

    /** Taklifni rad etish: chaqirgan odam "X hozir o'ynay olmaydi" deb ko'radi va kutib o'tirmaydi. */
    fun decline(friendId: String, game: String) =
        sendTo(friendId, Msg("decline", myId, mapOf("name" to myName, "game" to game)))

    /** "Navbat sizda" (R-304): masalan shaxmatda raqib yurgandan keyin, ilova yopiq bo'lsa ham bildirishnoma. */
    fun notifyTurn(friendId: String, game: String) = sendTo(friendId, Msg("turn", myId, mapOf("name" to myName, "game" to game)))

    private fun sendTo(id: String, m: Msg) = client?.publish(Topics.inbox(id), SealedBox(id).seal(m.encode())) == true

    private fun handle(topic: String, payload: ByteArray, retained: Boolean) {
        if (dispatchExtra(topic, payload)) return
        when {
            topic == Topics.inbox(myId) -> {
                val m = inboxBox.open(payload)?.let { Msg.decode(it) } ?: return
                val name = m["name"] ?: "Do'st"
                main.post {
                    when (m.type) {
                        "hello" -> if (addFriend(m.from, name, notifyThem = false)) Notify.show(app, "Yangi do'st", "$name sizni do'st qilib qo'shdi", null)
                        "invite" -> {
                            val f = friends[m.from] ?: Friend(m.from, name)
                            val game = m["game"].orEmpty(); val code = m["code"].orEmpty()
                            Notify.show(app, "Taklif: ${GameNames.of(game)}", "$name sizni o'yinga chaqiryapti", "m1v5://j/$code?g=$game")
                            listeners.toList().forEach { it.onInvite(f, game, code) }
                        }
                        "decline" -> {
                            val f = friends[m.from] ?: Friend(m.from, name)
                            listeners.toList().forEach { it.onDecline(f, m["game"].orEmpty()) }
                        }
                        "turn" -> Notify.show(app, "Navbat sizda", "${GameNames.of(m["game"].orEmpty())}: $name yurdi", null)
                    }
                }
            }
            topic.startsWith("${Topics.ROOT}/p/") -> {
                val id = topic.substringAfterLast('/')
                val f = friends[id] ?: return
                val s = String(payload)
                val online = s.startsWith("1")
                if (online) s.substringAfter('|', "").takeIf { it.isNotBlank() }?.let { f.name = it }
                val cameOnline = online && !f.online
                f.online = online
                if (cameOnline && !retained && notifyOnline) main.post { Notify.show(app, "${f.name} onlayn", "Birga o'ynash uchun taklif yuboring", null) }
                changed()
            }
            topic.startsWith("${Topics.ROOT}/s/") -> {
                val f = friends[topic.substringAfterLast('/')] ?: return
                val m = Msg.decode(payload) ?: return
                f.stats = m.fields.mapValues { it.value.toIntOrNull() ?: 0 }
                changed()
            }
        }
    }

    // ---------- Statistika (R-303) ----------

    fun record(game: String, o: Outcome, opponentRating: Int, vsBot: Boolean, withFriend: Boolean) {
        val s = stats.getOrPut(game) { GameStats() }
        Rating.update(s, opponentRating, o, vsBot, withFriend)
        saveStats(); publishStats(); changed()
    }

    fun rating(game: String) = stats[game]?.rating ?: 1000

    private fun publishStats() {
        val f = stats.mapValues { it.value.rating.toString() } + ("wins" to stats.values.sumOf { it.wins }.toString())
        client?.publish(Topics.stats(myId), Msg("stats", myId, f).encode(), retain = true)
    }

    // ---------- Saqlash ----------

    private fun saveFriends() {
        val a = JSONArray(); friends.values.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString("friends", a.toString()).apply()
    }

    private fun saveGroups() {
        val a = JSONArray(); groups.forEach { g -> a.put(JSONObject().put("name", g.name).put("ids", JSONArray(g.ids))) }
        prefs.edit().putString("groups", a.toString()).apply()
    }

    private fun saveStats() {
        val o = JSONObject()
        for ((k, s) in stats) o.put(k, JSONObject().put("w", s.wins).put("l", s.losses).put("d", s.draws).put("s", s.streak)
            .put("b", s.bestStreak).put("r", s.rating).put("f", s.withFriends))
        prefs.edit().putString("stats", o.toString()).apply()
    }

    fun changeNotifyOnline(on: Boolean) { notifyOnline = on; prefs.edit().putBoolean("notifyOnline", on).apply() }

    // ---------- O'yinchi topish ----------

    class Seek(val game: String, val onMatch: (Matchmaker.Match) -> Unit) {
        val since = System.currentTimeMillis()
        val seekers = HashMap<String, Matchmaker.Seeker>()
        var done = false
    }
    private var seek: Seek? = null
    private val seekTick = object : Runnable {
        override fun run() {
            val s = seek ?: return
            if (s.done) return
            publish(Topics.matchmaking(s.game), Msg("seek", myId, mapOf("t" to s.since.toString())).encode())
            val now = System.currentTimeMillis()
            Matchmaker.pick(Matchmaker.Seeker(myId, s.since), s.seekers.values.toList(), now)?.let { m ->
                s.done = true; stopSeeking(); s.onMatch(m); return
            }
            main.postDelayed(this, 1500)
        }
    }

    fun startSeeking(game: String, onMatch: (Matchmaker.Match) -> Unit) {
        stopSeeking()
        val s = Seek(game, onMatch)
        seek = s
        val topic = Topics.matchmaking(game)
        roomHandlers[topic] = { payload ->
            Msg.decode(payload)?.let { m -> if (m.type == "seek" && m.from != myId) s.seekers[m.from] = Matchmaker.Seeker(m.from, m["t"]?.toLongOrNull() ?: 0L) }
        }
        subscribe(topic)
        main.post(seekTick)
    }

    fun stopSeeking() {
        val s = seek ?: return
        seek = null
        main.removeCallbacks(seekTick)
        val topic = Topics.matchmaking(s.game)
        roomHandlers.remove(topic); unsubscribe(topic)
    }

    // ---------- Ochiq xonalar (ko'p kishilik tez o'yin) ----------

    val openRooms = HashMap<String, uz.m1.v5.kernel.net.OpenRoom>()
    private var openWatch: String? = null

    /** Shu o'yinning ochiq xonalarini kuzatish ([openRooms] to'lib boradi). */
    fun watchOpenRooms(game: String) {
        if (openWatch == game) return
        stopWatchingOpenRooms()
        openWatch = game
        val topic = Topics.openRooms(game)
        roomHandlers[topic] = { payload ->
            Msg.decode(payload)?.let { m ->
                val code = m["c"] ?: return@let
                main.post {
                    if (m.type == "open") openRooms[code] = uz.m1.v5.kernel.net.OpenRoom(code, m.from, m["n"]?.toIntOrNull() ?: 1,
                        m["x"]?.toIntOrNull() ?: 2, System.currentTimeMillis())
                    else openRooms.remove(code)
                }
            }
        }
        subscribe(topic)
    }

    fun stopWatchingOpenRooms() {
        val g = openWatch ?: return
        openWatch = null
        val topic = Topics.openRooms(g)
        roomHandlers.remove(topic); unsubscribe(topic)
        openRooms.clear()
    }

    fun announceOpen(game: String, code: String, players: Int, max: Int) {
        publish(Topics.openRooms(game), Msg("open", myId, mapOf("c" to code, "n" to players.toString(), "x" to max.toString())).encode())
    }

    fun announceClosed(game: String, code: String) {
        publish(Topics.openRooms(game), Msg("shut", myId, mapOf("c" to code)).encode())
    }

    /** Xona va boshqa mavzular uchun qo'shimcha ishlovchilar (Room shu orqali ishlaydi). */
    internal val roomHandlers = java.util.concurrent.ConcurrentHashMap<String, (ByteArray) -> Unit>()

    internal fun dispatchExtra(topic: String, payload: ByteArray): Boolean {
        val h = roomHandlers[topic] ?: return false
        h(payload); return true
    }
}

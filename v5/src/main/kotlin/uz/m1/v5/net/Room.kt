package uz.m1.v5.net

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import uz.m1.v5.kernel.net.GameCatalog
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.kernel.net.SeatPlan
import uz.m1.v5.kernel.net.Seats
import uz.m1.v5.kernel.net.Topics

/**
 * O'yin xonasi: bir kod — bitta shifrlangan kanal. Xonani ochgan telefon "server" (hakam):
 * o'yinchilar ro'yxatini yuritadi, kim o'ynashini ([seats]) belgilaydi va hammaga yuboradi.
 * Har o'yin shu kanal orqali o'z xabarlarini yuboradi ([send], [onMessage]).
 *
 *  - [quick]: "Tez o'yin" orqali ochilgan — o'yin tugma bosilmasdan boshlanadi.
 *  - [public]: ko'p kishilik tez o'yin xonasi — boshqa izlovchilar ko'rishi uchun e'lon qilinadi.
 *  - [invited]: shu xonaga chaqirilgan do'stlar — hammasi kelsa o'yin o'zi boshlanadi.
 */
class Room(
    val code: String,
    val game: String,
    val isHost: Boolean,
    val quick: Boolean = false,
    val public: Boolean = false,
) {
    data class Player(val id: String, val name: String)

    val info = GameCatalog.of(game)
    private val box = SealedBox(code)
    private val topic = Topics.room(code)
    private val main = Handler(Looper.getMainLooper())
    val players = LinkedHashMap<String, Player>()
    val invited = LinkedHashSet<String>()
    var hostId: String? = if (isHost) NetHub.myId else null; private set
    var lastJoinMs = SystemClock.uptimeMillis(); private set
    var started = false

    /** Hakam belgilagan o'rinlar; o'yin boshlanmaguncha null. */
    var seats: SeatPlan? = null; private set
    var onMessage: ((Msg) -> Unit)? = null
    var onPlayers: (() -> Unit)? = null
    var onSeats: ((old: SeatPlan?) -> Unit)? = null
    val chat = ArrayList<Pair<String, String>>()
    var onChat: (() -> Unit)? = null
    private var open = true

    val me get() = Player(NetHub.myId, NetHub.myName)
    val link get() = "m1v5://j/$code?g=$game"
    fun name(id: String?) = id?.let { players[it]?.name } ?: "?"
    val mySeat get() = seats?.seatOf(NetHub.myId) ?: if (isHost) 0 else 1
    val spectating get() = seats?.let { !it.isPlaying(NetHub.myId) } ?: false

    private val hello = object : Runnable {
        override fun run() {
            if (!open) return
            // Har 3 s "men shu yerdaman": kech kirganlar ham ro'yxatni ko'radi, uzilgan qaytadi.
            send(here())
            if (isHost && public && !started) NetHub.announceOpen(game, code, players.size, info.maxRoom)
            main.postDelayed(this, if (public && !started) 2000 else 3000)
        }
    }

    private fun here() = Msg("here", NetHub.myId, mapOf("name" to NetHub.myName, "host" to isHost.toString()))

    init {
        players[NetHub.myId] = me
        NetHub.roomHandlers[topic] = { payload -> box.open(payload)?.let { Msg.decode(it) }?.let { m -> main.post { receive(m) } } }
        NetHub.subscribe(topic)
        main.post(hello)
    }

    private fun receive(m: Msg) {
        if (m.from == NetHub.myId || !open) return
        when (m.type) {
            "here" -> {
                if (m["host"] == "true") hostId = m.from
                if (players.put(m.from, Player(m.from, m["name"] ?: "?")) == null) {
                    lastJoinMs = SystemClock.uptimeMillis()
                    // Yangi kelganga darhol salom: u ham bizni ro'yxatga oladi.
                    send(here())
                    if (isHost && started) {
                        // O'yin ketyapti: bo'sh o'rin bo'lsa kiradi, bo'lmasa navbatga; unga ham "start" boradi.
                        seats?.let { setSeats(Seats.join(it, m.from, info.seats), broadcast = true) }
                        send(Msg("start", NetHub.myId, mapOf("s" to (seats?.encode() ?: ""))))
                    }
                    onPlayers?.invoke()
                }
            }
            "bye" -> if (players.remove(m.from) != null) {
                if (isHost) seats?.let { setSeats(Seats.leave(it, m.from), broadcast = true) }
                onPlayers?.invoke()
            }
            "chat" -> { chat += (m["name"] ?: "?") to (m["text"] ?: ""); onChat?.invoke() }
            "seats" -> if (m.from == hostId) SeatPlan.decode(m["s"])?.let { setSeats(it, broadcast = false) }
            else -> {
                if (m.type == "start" && m.from == hostId) SeatPlan.decode(m["s"])?.let { setSeats(it, broadcast = false) }
                onMessage?.invoke(m)
            }
        }
    }

    /** Hakam: o'yin boshlanadi — o'rinlar hisoblanadi va hammaga yuboriladi. */
    fun announceStart() {
        if (!isHost) return
        val plan = Seats.plan(NetHub.myId, players.keys.toList(), info.seats)
        setSeats(plan, broadcast = false)
        started = true
        send(Msg("start", NetHub.myId, mapOf("s" to plan.encode())))
    }

    /** Hakam: o'yin tugadi — g'olib qoladi, navbatdagi kiradi (yoki ikkovi rang almashadi). */
    fun rotate(winner: String?) {
        if (!isHost) return
        val p = seats ?: Seats.plan(NetHub.myId, players.keys.toList(), info.seats)
        setSeats(Seats.rotate(p, winner, players.keys), broadcast = true)
    }

    fun setSeats(p: SeatPlan, broadcast: Boolean) {
        val old = seats
        seats = p
        if (broadcast && isHost) send(Msg("seats", NetHub.myId, mapOf("s" to p.encode())))
        if (old != p) onSeats?.invoke(old)
    }

    fun send(m: Msg): Boolean = NetHub.publish(topic, box.seal(m.encode()))

    fun say(text: String) {
        chat += NetHub.myName to text
        send(Msg("chat", NetHub.myId, mapOf("name" to NetHub.myName, "text" to text)))
        onChat?.invoke()
    }

    fun inviteFriend(id: String) {
        invited += id
        NetHub.invite(id, game, code)
    }

    fun close() {
        if (!open) return
        open = false
        send(Msg("bye", NetHub.myId))
        main.removeCallbacks(hello)
        NetHub.roomHandlers.remove(topic)
        NetHub.unsubscribe(topic)
        if (isHost && public) NetHub.announceClosed(game, code)
    }
}

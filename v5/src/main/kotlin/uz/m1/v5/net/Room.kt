package uz.m1.v5.net

import android.os.Handler
import android.os.Looper
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.net.SealedBox
import uz.m1.v5.kernel.net.Topics

/**
 * O'yin xonasi: bir kod — bitta shifrlangan kanal. Xonani ochgan telefon "server" (hakam):
 * o'yinchilar ro'yxatini yuritadi va o'yin holatini tasdiqlaydi (R-305: har ilova o'zi server).
 * Har o'yin shu kanal orqali o'z xabarlarini yuboradi ([send], [onMessage]).
 */
class Room(val code: String, val game: String, val isHost: Boolean) {
    data class Player(val id: String, val name: String)

    private val box = SealedBox(code)
    private val topic = Topics.room(code)
    private val main = Handler(Looper.getMainLooper())
    val players = LinkedHashMap<String, Player>()
    var onMessage: ((Msg) -> Unit)? = null
    var onPlayers: (() -> Unit)? = null
    val chat = ArrayList<Pair<String, String>>()
    var onChat: (() -> Unit)? = null
    private var open = true

    val me get() = Player(NetHub.myId, NetHub.myName)
    val link get() = "m1v5://j/$code?g=$game"

    private val hello = object : Runnable {
        override fun run() {
            if (!open) return
            // Har 3 s "men shu yerdaman": kech kirganlar ham ro'yxatni ko'radi, uzilgan qaytadi.
            send(Msg("here", NetHub.myId, mapOf("name" to NetHub.myName, "host" to isHost.toString())))
            main.postDelayed(this, 3000)
        }
    }

    init {
        players[NetHub.myId] = me
        NetHub.roomHandlers[topic] = { payload -> box.open(payload)?.let { Msg.decode(it) }?.let { m -> main.post { receive(m) } } }
        NetHub.subscribe(topic)
        main.post(hello)
    }

    private fun receive(m: Msg) {
        if (m.from == NetHub.myId) return
        when (m.type) {
            "here" -> if (players.put(m.from, Player(m.from, m["name"] ?: "?")) == null) {
                onPlayers?.invoke()
                // Yangi kelganga darhol salom: u ham bizni ro'yxatga oladi.
                send(Msg("here", NetHub.myId, mapOf("name" to NetHub.myName, "host" to isHost.toString())))
            }
            "bye" -> if (players.remove(m.from) != null) onPlayers?.invoke()
            "chat" -> { chat += (m["name"] ?: "?") to (m["text"] ?: ""); onChat?.invoke() }
            else -> onMessage?.invoke(m)
        }
    }

    fun send(m: Msg): Boolean = NetHub.publish(topic, box.seal(m.encode()))

    fun say(text: String) {
        chat += NetHub.myName to text
        send(Msg("chat", NetHub.myId, mapOf("name" to NetHub.myName, "text" to text)))
        onChat?.invoke()
    }

    fun close() {
        if (!open) return
        open = false
        send(Msg("bye", NetHub.myId))
        main.removeCallbacks(hello)
        NetHub.roomHandlers.remove(topic)
        NetHub.unsubscribe(topic)
    }
}

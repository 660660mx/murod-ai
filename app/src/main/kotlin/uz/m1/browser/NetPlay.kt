package uz.m1.browser

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import uz.m1.core.games.Catalog
import uz.m1.core.games.GameDef
import uz.m1.core.net.*
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Telefonlararo o'yin, o'z serverimizsiz. "Xona ochish" bosilganda shu telefon uy egasi bo'ladi va bir vaqtda
 * uch yo'l bilan topiladi: yaqindagilar Bluetooth / Wi-Fi Direct orqali (internetsiz), bir Wi-Fi'dagilar manzil orqali,
 * uzoqdagilar esa taklif kodi orqali — xabarlar ochiq MQTT pochtasidan shifrlangan holda o'tadi.
 * Uzilsa o'zi qayta ulanadi va o'yin davom etadi.
 */
class NetPlay(private val s: SpaceScreen) {
    enum class Way { NONE, HOST, CODE, RADIO, NEAR, CLOUD }
    private val main = Handler(Looper.getMainLooper())
    private var client: Pipe? = null; private var server: Server? = null; private var relay: RelayHost? = null
    val radio by lazy { Near(s.act, main).also { it.changed = { session.changed() } } }
    var way = Way.NONE; private set
    var state = Client.State.CLOSED; private set
    var address = ""; private set
    val online get() = state == Client.State.ONLINE
    val session = Session { f -> client?.send(*f) }
    val ping get() = client?.pingMs ?: -1
    /** Uy egasining taklif kodi (internet); null — hali tayyor emas yoki internet yo'q. */
    var code: String? = null; private set
    var codeWait = false; private set
    /** Bir Wi-Fi ichidagi qidiruv natijasi; null — hali qidirilmoqda. */
    var found: List<String>? = emptyList(); private set
    private var first = true; private var autoJoin = false; private var want: GameDef? = null; private var inviteNext = false

    fun cloudAddress(): String = s.prefs.server.ifBlank { runCatching { s.act.assets.open("server.txt").bufferedReader().readText().trim() }.getOrDefault("") }
    fun cloud() { val a = cloudAddress(); if (a.isNotBlank()) connect(Client(a, { s.prefs.playerName }, { s.prefs.face }, ::text, ::state), Way.CLOUD, a) }
    fun near(ip: String) { autoJoin = true; connect(Client("ws://$ip:${Wire.PORT}", { s.prefs.playerName }, { s.prefs.face }, ::text, ::state), Way.NEAR, ip) }

    /**
     * Shu telefonda xona: uy egasi bo'lish. [game] berilsa, xona darhol shu o'yin uchun ochiladi va taklif oynasi chiqadi.
     */
    fun host(game: GameDef? = null): Boolean {
        if (server == null) server = runCatching { Server(Wire.PORT).open() }.getOrElse { s.host.say("Xona ochilmadi: port band. Ilovani yopib qayta oching."); return false }
        want = game; inviteNext = game != null
        if (way != Way.HOST || !online) connect(Client("ws://127.0.0.1:${Wire.PORT}", { s.prefs.playerName }, { s.prefs.face }, ::text, ::state), Way.HOST, "bu telefon")
        else afterOnline()
        if (relay == null) { codeWait = true; relay = RelayHost(server!!).open { c -> main.post { code = c; codeWait = false; if (c == null) s.host.say("Internet orqali kod olinmadi: faqat yaqindagilar ulana oladi"); session.changed(); if (inviteNext && session.room != null) { inviteNext = false; invite() } } } }
        s.host.withNearby { ok -> if (ok && server != null) radio.advertise(s.prefs.playerName, server!!) { m -> s.host.say(m) } }
        return true
    }
    /** Taklif kodi yoki havola bilan kirish. */
    fun join(raw: String): Boolean {
        val c = Invite.clean(raw) ?: run { s.host.say("Kod noto‘g‘ri. U 8 belgidan iborat, masalan HK7Q-M9XA"); return false }
        autoJoin = true; connect(RelayClient(c, { s.prefs.playerName }, { s.prefs.face }, ::text, ::state), Way.CODE, c); return true
    }
    /** Yaqindagi xonalarni qidirish: Bluetooth / Wi-Fi Direct va bir Wi-Fi tarmog'i birga. */
    fun radar() { s.host.withNearby { ok -> if (ok) radio.discover { m -> s.host.say(m) } else s.host.say("Ruxsat berilmadi: faqat bir Wi‑Fi ichida qidiriladi") }; search() }
    fun joinRadio(spot: Near.Spot) { autoJoin = true; radio.stopDiscovery(); connect(radio.join(spot.id, s.prefs.playerName, { s.prefs.playerName }, { s.prefs.face }, ::text, ::state), Way.RADIO, spot.name) }

    private fun text(t: String) = main.post { if (client != null) { session.take(t, now()); if (autoJoin && session.room == null && t.startsWith("rooms\t")) { val r = session.rooms.firstOrNull(); if (r != null) { autoJoin = false; session.join(r.code) } }; if (inviteNext && session.room != null && code != null) { inviteNext = false; invite() } } }
    /** Mehmon xonaga avtomatik kirguncha uy egasi xona ochganini kuzatib turamiz. */
    private val watch = object : Runnable { override fun run() { if (!autoJoin || client == null) return; if (online && session.room == null) session.list(); main.postDelayed(this, 2500) } }
    private fun state(st: Client.State) = main.post { changed(st) }
    private fun connect(p: Pipe, w: Way, a: String) {
        val old = client; client = null; old?.close()
        way = w; address = a; first = true; state = Client.State.CONNECTING; client = p; p.open(); session.changed()
        main.removeCallbacks(watch); if (autoJoin) main.postDelayed(watch, 2500)
    }
    private fun changed(st: Client.State) {
        if (st == state || client == null) return; state = st
        if (st == Client.State.ONLINE) { if (first) afterOnline() else { s.host.say("Aloqa tiklandi"); session.relinked() }; first = false }
        session.changed()
    }
    private fun afterOnline() { session.list(); want?.let { want = null; if (session.room == null) session.make(it, 0) } }

    fun close() {
        if (session.room != null) session.leave(); val c = client; client = null; state = Client.State.CLOSED; way = Way.NONE; autoJoin = false; inviteNext = false
        main.postDelayed({ c?.close(); relay?.close(); relay = null; code = null; radio.stop(); server?.shutdown(); server = null; session.changed() }, 150); session.changed()
    }
    fun destroy() { client?.close(); client = null; relay?.close(); relay = null; runCatching { radio.stop() }; server?.shutdown(); server = null }

    fun search() {
        found = null; session.changed(); val mine = addresses()
        Thread({ val l = Client.discover(mine.map { it.substringBeforeLast('.') }.distinct(), mine.toSet()); main.post { found = l; session.changed() } }, "M1-Search").start()
    }
    fun addresses(): List<String> = runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.name.startsWith("rmnet") && !it.name.startsWith("tun") }.flatMap { n -> n.inetAddresses.toList().filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress } } }.getOrDefault(emptyList())

    /** Do'stga taklif: havola bosilsa ilova shu xonaga o'zi kiradi; yaqindagilar esa ro'yxatdan topadi. */
    fun invite() {
        val g = session.room?.let { Catalog.of(it.game)?.name } ?: "3D M1"
        val c = code; val lines = ArrayList<String>()
        lines += "3D M1 da birga o‘ynaymiz: $g"
        if (c != null) { lines += "Havola: ${Invite.link(c)}"; lines += "Yoki ilovada: O‘yinlar → Do‘stlar → Kod bilan kirish → $c" }
        lines += "Yonimda bo‘lsangiz: O‘yinlar → Do‘stlar → Yaqindagilar (internet shart emas)"
        share(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n")), "Taklif yuborish")
    }
    /** Ilovaning o'zini yuborish: do'st APK ni Telegram yoki Bluetooth orqali oladi. */
    fun shareApp() {
        s.host.say("Fayl tayyorlanmoqda…")
        Thread({ runCatching {
            val dir = File(s.act.cacheDir, "share").apply { mkdirs() }; val f = File(dir, "3D-M1.apk"); File(s.act.applicationInfo.sourceDir).copyTo(f, true)
            val u = androidx.core.content.FileProvider.getUriForFile(s.act, "uz.m1.browser.files", f)
            main.post { share(Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Ilovani yuborish") }
        }.onFailure { main.post { s.host.say("Faylni tayyorlab bo‘lmadi: xotirada joy yetmayapti") } } }, "M1-Share").start()
    }
    private fun share(i: Intent, title: String) { runCatching { s.act.startActivity(Intent.createChooser(i, title)) } }
    fun now() = SystemClock.uptimeMillis()
}

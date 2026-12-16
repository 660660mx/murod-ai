package uz.m1.browser

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import uz.m1.core.net.*
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Telefonlararo o'yin: yo shu telefonning o'zi server bo'ladi (bir Wi-Fi yoki hotspot), yo internetdagi serverga
 * ulaniladi. Uzilsa o'zi qayta ulanadi va o'yin davom etadi.
 */
class NetPlay(private val s: SpaceScreen) {
    enum class Way { NONE, HOST, NEAR, CLOUD }
    private val main = Handler(Looper.getMainLooper())
    private var client: Client? = null; private var server: Server? = null
    var way = Way.NONE; private set
    var state = Client.State.CLOSED; private set
    var address = ""; private set
    val online get() = state == Client.State.ONLINE
    val session = Session { f -> client?.send(*f) }
    val ping get() = client?.pingMs ?: -1
    /** Yaqindagi qidiruv natijasi; null — hali qidirilmoqda. */
    var found: List<String>? = emptyList(); private set
    private var first = true

    fun cloudAddress(): String = s.prefs.server.ifBlank { runCatching { s.act.assets.open("server.txt").bufferedReader().readText().trim() }.getOrDefault("") }

    fun cloud() { val a = cloudAddress(); if (a.isNotBlank()) connect(a, Way.CLOUD) }
    fun near(ip: String) = connect("ws://$ip:${Wire.PORT}", Way.NEAR)
    /** Shu telefon server bo'ladi: boshqalar uni yaqindagi ro'yxatdan topadi. */
    fun host(): Boolean {
        if (server == null) { val v = runCatching { Server(Wire.PORT).open() }.getOrElse { s.host.say("Xona ochilmadi: port band. Ilovani yopib qayta oching."); return false }; server = v }
        connect("ws://127.0.0.1:${Wire.PORT}", Way.HOST); return true
    }
    private fun connect(a: String, w: Way) {
        client?.close(); way = w; address = a; first = true; state = Client.State.CONNECTING
        var mine: Client? = null
        val c = Client(a, { s.prefs.playerName }, { s.prefs.face }, { t -> main.post { if (client === mine) session.take(t, now()) } }, { st -> main.post { if (client === mine) changed(st) } })
        mine = c; client = c; c.open(); session.changed()
    }
    private fun changed(st: Client.State) {
        if (st == state) return; state = st
        if (st == Client.State.ONLINE) { if (first) session.list() else { s.host.say("Aloqa tiklandi"); session.relinked() }; first = false }
        session.changed()
    }
    fun close() { if (session.room != null) session.leave(); val c = client; client = null; state = Client.State.CLOSED; way = Way.NONE; main.postDelayed({ c?.close(); if (way != Way.HOST) { server?.shutdown(); server = null } }, 150); session.changed() }
    fun destroy() { client?.close(); client = null; server?.shutdown(); server = null }

    fun search() {
        found = null; session.changed(); val mine = addresses()
        Thread({ val l = Client.discover(mine.map { it.substringBeforeLast('.') }.distinct(), mine.toSet()); main.post { found = l; session.changed() } }, "M1-Search").start()
    }
    fun addresses(): List<String> = runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.name.startsWith("rmnet") && !it.name.startsWith("tun") }.flatMap { n -> n.inetAddresses.toList().filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress } } }.getOrDefault(emptyList())

    /** Do'stga taklif: xona kodi va qayerga ulanish kerakligi. */
    fun invite() {
        val r = session.room ?: return; val g = uz.m1.core.games.Catalog.of(r.game)?.name ?: ""
        val how = if (way == Way.CLOUD) "Ilovada: O‘yinlar → Do‘stlar → Internet orqali → kodni yozing." else "Bir xil Wi‑Fi’ga ulaning. Ilovada: O‘yinlar → Do‘stlar → Yaqindagilarni qidirish" + (addresses().firstOrNull()?.let { " (manzil $it)" } ?: "") + ", keyin kodni yozing."
        share(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "3D M1 da birga o‘ynaymiz: $g\nXona kodi: ${r.code}\n$how"), "Taklif yuborish")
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

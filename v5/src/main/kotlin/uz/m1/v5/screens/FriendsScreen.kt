package uz.m1.v5.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.net.Achievements
import uz.m1.v5.kernel.net.Tournament
import uz.m1.v5.net.GameNames
import uz.m1.v5.net.NearbyFinder
import uz.m1.v5.net.NetHub
import uz.m1.v5.net.Notify
import uz.m1.v5.net.Qr
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/** Do'stlar markazi (R-301, R-303..305): profil, QR, yaqindagilar, do'stlar, guruhlar, statistika, server. */
class FriendsScreen(host: MainActivity) : Screen(host), NetHub.Events {
    override val title = "Do'stlar"
    private lateinit var friendsBox: LinearLayout
    private lateinit var nearbyBox: LinearLayout
    private lateinit var statsBox: LinearLayout
    private lateinit var status: TextView
    private var nearby: NearbyFinder? = null
    private val found = LinkedHashMap<String, String>()

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)

        // Profil
        b.addFull(section("Mening profilim"))
        val nameRow = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val name = field(NetHub.myName, "Ismingiz")
        nameRow.addView(name, LinearLayout.LayoutParams(0, h.dp(52), 1f))
        nameRow.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        nameRow.addView(Ui.button(h, "Saqlash", primary = false) { NetHub.rename(name.text.toString()) })
        b.addFull(nameRow, 8)
        val qr = ImageView(h).apply { setImageBitmap(Qr.bitmap(NetHub.friendLink(), h.dp(180))); background = rounded(0xFFFFFFFF.toInt(), h.dp(12f)); setPadding(h.dp(8), h.dp(8), h.dp(8), h.dp(8)) }
        b.addView(qr, LinearLayout.LayoutParams(h.dp(196), h.dp(196)).apply { topMargin = h.dp(12); gravity = Gravity.CENTER_HORIZONTAL })
        b.addFull(Ui.label(h, "Do'stingiz bu QR'ni oddiy kamera bilan skanerlasa — ikkalangiz darhol do'st bo'lasiz.\nKodim: ${NetHub.myId}", 13f, Palette.textDim).apply { gravity = Gravity.CENTER }, 6)
        b.addFull(Ui.button(h, "Havolani ulashish", primary = false) {
            h.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "3D M1'da do'st bo'laylik: ${NetHub.friendLink()}"), "Ulashish"))
        }, 10)

        // Qo'shish
        b.addFull(section("Do'st qo'shish"), 22)
        val addRow = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val code = field("", "Do'stning kodi (10 belgi)")
        addRow.addView(code, LinearLayout.LayoutParams(0, h.dp(52), 1f))
        addRow.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        addRow.addView(Ui.button(h, "Qo'shish", primary = false) {
            val id = code.text.toString().trim().lowercase()
            if (id.length >= 8 && NetHub.addFriend(id, "Do'st")) { code.setText(""); host.toast("Qo'shildi") }
        })
        b.addFull(addRow, 8)
        b.addFull(Ui.chip(h, "Yaqindagilarni qidirish (Bluetooth / Wi-Fi)", false, Palette.good) { on -> if (on) startNearby() else stopNearby() }, 10)
        nearbyBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(nearbyBox, 6)

        // Do'stlar
        b.addFull(section("Do'stlar"), 22)
        friendsBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(friendsBox, 6)
        b.addFull(Ui.button(h, "Onlayn do'stlardan guruh tuzish", primary = false) {
            val ids = NetHub.friends.values.filter { it.online }.map { it.id }.ifEmpty { NetHub.friends.keys.toList() }
            if (ids.isNotEmpty()) NetHub.addGroup("Guruh ${NetHub.groups.size + 1}", ids)
        }, 10)

        // Statistika
        b.addFull(section("Statistika, reyting va yutuqlar"), 22)
        statsBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(statsBox, 6)

        // Sozlamalar
        b.addFull(section("Bildirishnomalar"), 22)
        b.addFull(Ui.chip(h, "Do'st onlayn bo'lsa xabar berish", NetHub.notifyOnline) { NetHub.changeNotifyOnline(it) }, 8)
        if (!Notify.allowed(h) && Build.VERSION.SDK_INT >= 33) b.addFull(Ui.button(h, "Bildirishnomalarga ruxsat berish", primary = false) {
            h.requestPerms(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) { host.refreshScreen(this) }
        }, 8)

        b.addFull(section("Server"), 22)
        status = Ui.label(h, "", 14f).apply { background = rounded(Palette.surface, h.dp(14f)); setPadding(h.dp(12), h.dp(10), h.dp(12), h.dp(10)) }
        b.addFull(status, 6)
        val brokerRow = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val broker = field(NetHub.customBroker, "O'z serveringiz: host:8883 (ixtiyoriy)")
        brokerRow.addView(broker, LinearLayout.LayoutParams(0, h.dp(52), 1f))
        brokerRow.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        brokerRow.addView(Ui.button(h, "Ulash", primary = false) { NetHub.customBroker = broker.text.toString() })
        b.addFull(brokerRow, 8)
        b.addFull(Ui.label(h,
            "Server shart emas: uzoqdagi do'stlar bepul ochiq MQTT serverlari orqali ulanadi (HiveMQ, EMQX, Mosquitto; biri ishlamasa keyingisi). " +
                "Xabarlar shifrlangan. Xonani ochgan telefon o'yinning o'zi serveri bo'ladi. O'z serveringizni xohlasangiz, yuqoriga manzilini yozing — " +
                "yo'riqnoma: docs/v5/SERVER.md. Sizning nomingizdan hisob ochib bera olmayman: bu sizning roziligingiz va parolingizni talab qiladi.",
            12.5f, Palette.textDim), 8)

        NetHub.addListener(this)
        refresh()
        return ScrollView(h).apply { addView(col) }
    }

    private fun section(s: String) = Ui.label(host, s, 13f, Palette.textDim)

    private fun field(value: String, hint: String) = EditText(host).apply {
        setText(value); this.hint = hint; setHintTextColor(Palette.textDim); setTextColor(Palette.text); isSingleLine = true
        background = rounded(Palette.surface, host.dp(16f), host.dp(1), Palette.line); setPadding(host.dp(14), 0, host.dp(14), 0)
    }

    private fun refresh() {
        val h = host
        status.text = "Holat: ${NetHub.status}"
        friendsBox.removeAllViews()
        val list = NetHub.friends.values.sortedWith(compareByDescending<NetHub.Friend> { it.online }.thenBy { it.name })
        if (list.isEmpty()) friendsBox.addView(Ui.label(h, "Hali do'st yo'q", 14f, Palette.textDim))
        for (f in list) {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val rating = f.stats["wins"]?.let { " · $it g'alaba" } ?: ""
            row.addView(Ui.label(h, (if (f.online) "● " else "○ ") + f.name + rating, 16f, if (f.online) Palette.good else Palette.textDim),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Ui.button(h, "O'yin", primary = f.online) { h.open(GamesScreen(h)) })
            row.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
            row.addView(Ui.button(h, "✕", primary = false) { NetHub.removeFriend(f.id) })
            friendsBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(6) })
        }
        for (g in NetHub.groups) {
            val names = g.ids.mapNotNull { NetHub.friends[it]?.name }
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(Ui.label(h, "👥 ${g.name}: ${names.joinToString(", ")}", 15f), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Ui.button(h, "Musobaqa", primary = false) { showTournament(listOf(NetHub.myName) + names) })
            row.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
            row.addView(Ui.button(h, "✕", primary = false) { NetHub.removeGroup(g) })
            friendsBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
        }

        statsBox.removeAllViews()
        if (NetHub.stats.isEmpty()) statsBox.addView(Ui.label(h, "Hali o'yin o'ynalmagan", 14f, Palette.textDim))
        for ((game, s) in NetHub.stats) {
            val badges = Achievements.of(s).filter { it.done }.joinToString(" · ") { "🏅 ${it.title}" }
            statsBox.addView(Ui.label(h, "${GameNames.of(game)}: reyting ${s.rating} · ${s.wins} g'alaba, ${s.losses} mag'lubiyat, ${s.draws} durang" +
                (if (badges.isNotEmpty()) "\n$badges" else ""), 14f).apply { setPadding(0, h.dp(4), 0, h.dp(4)) })
        }
        val board = (NetHub.friends.values.map { it.name to (it.stats["wins"] ?: 0) } + (NetHub.myName to NetHub.stats.values.sumOf { it.wins }))
            .sortedByDescending { it.second }
        if (board.size > 1) statsBox.addView(Ui.label(h, "Do'stlar reytingi:\n" + board.mapIndexed { i, (n, w) -> "${i + 1}. $n — $w" }.joinToString("\n"), 14f, Palette.text).apply { setPadding(0, h.dp(8), 0, 0) })
    }

    private fun showTournament(players: List<String>) {
        val rounds = Tournament.roundRobin(players)
        val text = rounds.mapIndexed { i, r -> "${i + 1}-tur: " + r.joinToString("; ") { "${it.first} — ${it.second}" } }.joinToString("\n")
        statsBox.addView(Ui.label(host, "Musobaqa jadvali (hamma hammaga qarshi):\n$text", 14f, Palette.accent).apply { setPadding(0, host.dp(8), 0, 0) }, 0)
    }

    private fun startNearby() {
        val perms = when {
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.NEARBY_WIFI_DEVICES)
            Build.VERSION.SDK_INT >= 31 -> arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
            else -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        host.requestPerms(perms) { ok ->
            if (!ok) { host.toast("Ruxsatsiz yaqindagilarni topib bo'lmaydi. Kod yoki QR ishlatsangiz bo'ladi."); return@requestPerms }
            nearby = NearbyFinder(host, { id, name -> host.runOnUiThread { found[id] = name; fillNearby() } }, { id -> host.runOnUiThread { found.remove(id); fillNearby() } })
                .also { it.start { e -> host.runOnUiThread { host.toast(e) } } }
            fillNearby()
        }
    }

    private fun stopNearby() { nearby?.stop(); nearby = null; found.clear(); fillNearby() }

    private fun fillNearby() {
        nearbyBox.removeAllViews()
        if (nearby != null && found.isEmpty()) nearbyBox.addView(Ui.label(host, "Qidirilmoqda… ikkinchi telefonda ham shu tugmani yoqing", 14f, Palette.textDim))
        for ((id, name) in found) {
            val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(Ui.label(host, "📶 $name", 16f), LinearLayout.LayoutParams(0, -2, 1f))
            val already = NetHub.friends.containsKey(id)
            row.addView(Ui.button(host, if (already) "Do'st" else "Do'st qilish", primary = !already) { NetHub.addFriend(id, name); fillNearby() })
            nearbyBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(6) })
        }
    }

    override fun onChanged() { if (::friendsBox.isInitialized) refresh() }

    override fun onHidden() { NetHub.removeListener(this); stopNearby() }
}

/** O'yinlar ro'yxati: har biri boshlanish tanloviga olib boradi (R-302). */
class GamesScreen(host: MainActivity) : Screen(host) {
    override val title = "O'yinlar"
    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        val desc = mapOf(
            "konter" to "Haqiqiy kamera orqali, jamoa bo'lib, botlar yoki odamlar bilan",
            "shaxmat" to "Qo'l bilan dona surish, kuchli oflayn bot", "shashka" to "Donani qo'l bilan ushlab siljitish",
            "tennis" to "Qo'l va bosh kuzatuvi, bosqichma-bosqich", "matematika" to "Javob polda: yurib borib bosing",
            "mushuk" to "O'zimizning mushukni boqish", "futbol" to "Oyoq bilan tepasiz, AR", "mashina" to "Toshkent ko'chalari, monitor",
        )
        for ((id, name) in GameNames.all) {
            b.addFull(Ui.card(h, name, desc[id] ?: "", if (uz.m1.v5.games.Games.available(id)) "tayyor" else "tez orada", true) { h.open(GameStartScreen(h, id)) }, 10)
        }
        return ScrollView(h).apply { addView(col) }
    }
}

package uz.m1.v5.screens

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.net.GameCatalog
import uz.m1.v5.kernel.net.OpenRoom
import uz.m1.v5.kernel.net.OpenRooms
import uz.m1.v5.kernel.net.Topics
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent as VIntent
import uz.m1.v5.net.NearbyFinder
import uz.m1.v5.net.NetHub
import uz.m1.v5.net.Room
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded

/**
 * "Kim bilan o'ynaymiz?" — har o'yin boshidagi bitta ekran, hamma usul bir bosishda:
 *  1. Tez o'yin: onlayn raqib o'zi topiladi (ko'p kishilik o'yinda — ochiq xonaga qo'shiladi).
 *     20 s da hech kim topilmasa bot bilan boshlashni taklif qiladi; internet yo'q bo'lsa darhol aytadi.
 *  2. Bot bilan (3 daraja).
 *  3. Bir telefonda 2–4 kishi navbat bilan (o'yin qo'llasa).
 *  4. Do'stlar: onlayn do'stni yoki butun guruhni bir bosishda chaqirish — ular kelishi bilan o'yin o'zi boshlanadi.
 *  5. Yaqindagilar: internetsiz topiladi, bir bosishda do'st + taklif.
 *  6. Xona kodi / QR — ko'p kishi uchun.
 */
class GameStartScreen(host: MainActivity, private val game: String) : Screen(host), NetHub.Events {
    private val info = GameCatalog.of(game)
    override val title get() = info.name
    private val main = Handler(Looper.getMainLooper())
    private var level = 2
    private lateinit var quickBox: LinearLayout
    private lateinit var friendsBox: LinearLayout
    private lateinit var nearbyBox: LinearLayout
    private val picked = LinkedHashSet<String>()

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        b.addFull(Ui.label(h, info.playersText(), 13f, Palette.textDim))

        // 1. Tez o'yin
        quickBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(quickBox, 14)
        paintQuick()

        // 2. Bot
        if (info.bots) {
            b.addFull(section("Bot bilan"), 22)
            val lv = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("Oson", "O'rta", "Qiyin").forEachIndexed { i, n ->
                lv.addView(Ui.chip(h, n, level == i + 1) { level = i + 1; host.refreshScreen(this) })
                lv.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
            }
            b.addFull(lv, 8)
            b.addFull(Ui.button(h, "Bot bilan boshlash", primary = false) { start(PlayMode.Bot(level)) }, 8)
        } else {
            b.addFull(Ui.button(h, "Yolg'iz o'ynash", primary = false) { start(PlayMode.Bot(1)) }, 14)
        }

        // 3. Bir telefonda
        if (info.sameDevice > 1) {
            b.addFull(section("Bir telefonda, navbat bilan"), 22)
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
            for (n in 2..info.sameDevice) {
                row.addView(Ui.button(h, "$n kishi", primary = false) { start(PlayMode.Local(n)) },
                    LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = h.dp(8) })
            }
            b.addFull(row, 8)
        }

        // 4. Do'stlar
        b.addFull(section(if (info.many) "Do'stlarni chaqirish (bir nechtasini belgilang)" else "Do'stni chaqirish"), 22)
        friendsBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(friendsBox, 6)
        fillFriends()

        // 5. Yaqindagilar
        b.addFull(Ui.chip(h, "Yonimdagilarni topish (internetsiz)", nearby != null, Palette.good) { on -> if (on) startNearby() else stopNearby() }, 14)
        nearbyBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(nearbyBox, 6)
        fillNearby()

        // 6. Xona
        b.addFull(section("Xona kodi (${info.maxRoom} kishigacha)"), 22)
        b.addFull(Ui.button(h, "Xona ochish: kod, QR, havola", primary = false) { openRoom(Room(Topics.code(), game, isHost = true)) }, 8)
        val codeRow = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val code = EditText(h).apply {
            hint = "Kod: ABC234"; setHintTextColor(Palette.textDim); setTextColor(Palette.text); isSingleLine = true
            background = rounded(Palette.surface, h.dp(16f), h.dp(1), Palette.line); setPadding(h.dp(14), 0, h.dp(14), 0)
        }
        codeRow.addView(code, LinearLayout.LayoutParams(0, h.dp(56), 1f))
        codeRow.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        codeRow.addView(Ui.button(h, "Kirish", primary = false) {
            val c = Topics.normalizeCode(code.text.toString())
            if (c.length >= 4) openRoom(Room(c, game, isHost = false)) else host.toast("Kod 6 ta harf va raqamdan iborat.")
        })
        b.addFull(codeRow, 8)
        if (!Games.available(game)) b.addFull(Ui.label(h, "Bu o'yin hali qo'shilmagan.", 13f, Palette.warn), 16)
        NetHub.addListener(this)
        return ScrollView(h).apply { addView(col) }
    }

    private fun section(s: String) = Ui.label(host, s, 13f, Palette.textDim)

    // ---------- 1. Tez o'yin ----------

    private enum class Q { IDLE, SEARCH, SLOW }
    private var q = Q.IDLE
    private var qStart = 0L
    private var myOpen: Room? = null

    private fun paintQuick() {
        val h = host
        quickBox.removeAllViews()
        when (q) {
            Q.IDLE -> {
                val card = LinearLayout(h).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(16), h.dp(18), h.dp(16))
                    background = pressable(Palette.accent, h.dp(20f)); isClickable = true
                    setOnClickListener { startQuick() }
                }
                card.addView(Ui.label(h, "Tez o'yin", 22f, 0xFFFFFFFF.toInt(), bold = true))
                card.addView(Ui.label(h, if (info.many) "Bir bosishda onlayn o'yinchilar bilan bitta xonaga qo'shilasiz"
                    else "Bir bosishda onlayn raqib topiladi", 14f, 0xDDFFFFFF.toInt()))
                quickBox.addView(card)
            }
            Q.SEARCH, Q.SLOW -> {
                val sec = ((SystemClock.uptimeMillis() - qStart) / 1000).toInt()
                val box = LinearLayout(h).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(16), h.dp(18), h.dp(16))
                    background = rounded(Palette.surface, h.dp(20f), h.dp(2), Palette.accent)
                }
                val others = if (info.many) NetHub.openRooms.size else 0
                box.addView(Ui.label(h, "Qidirilmoqda… %d:%02d".format(sec / 60, sec % 60), 20f, bold = true))
                box.addView(Ui.label(h, when {
                    myOpen != null -> "Xona ochildi, o'yinchilar kutilmoqda: ${myOpen!!.players.size} / ${info.maxRoom}"
                    others > 0 -> "Ochiq xonalar: $others"
                    else -> "Onlayn o'yinchi kutilmoqda"
                }, 14f, Palette.textDim))
                if (q == Q.SLOW) {
                    box.addView(Ui.label(h, "Hozircha hech kim topilmadi. Qidirish davom etyapti.", 14f, Palette.warn).apply { setPadding(0, h.dp(8), 0, 0) })
                    if (info.bots) box.addView(Ui.button(h, "Hozircha bot bilan o'ynash") { stopQuick(); start(PlayMode.Bot(level)) },
                        LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
                }
                box.addView(Ui.button(h, "Bekor qilish", primary = false) { stopQuick() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
                quickBox.addView(box)
            }
        }
    }

    private val quickTick = object : Runnable {
        override fun run() {
            if (q == Q.IDLE) return
            val el = SystemClock.uptimeMillis() - qStart
            if (q == Q.SEARCH && el > 20_000) q = Q.SLOW
            if (info.many) manyStep(el)
            if (q != Q.IDLE) { paintQuick(); main.postDelayed(this, 1000) }
        }
    }

    private fun startQuick() {
        if (!NetHub.connected) {
            host.toast(if (info.bots) "Internet yo'q yoki server ulanmagan. Bot bilan yoki bir telefonda o'ynang." else "Internet yo'q yoki server ulanmagan.")
            return
        }
        q = Q.SEARCH; qStart = SystemClock.uptimeMillis()
        if (info.many) NetHub.watchOpenRooms(game)
        else NetHub.startSeeking(game) { m -> stopQuick(); openRoom(Room(m.roomCode, game, m.iAmHost, quick = true)) }
        paintQuick()
        main.postDelayed(quickTick, 1000)
    }

    /** Ko'p kishilik: 2.5 s ochiq xonalarni tinglaydi; bo'lsa — eng to'lasiga kiradi, bo'lmasa o'zi ochadi. */
    private fun manyStep(elapsed: Long) {
        val now = System.currentTimeMillis()
        val mine = myOpen
        if (mine == null) {
            val best = OpenRooms.pick(NetHub.openRooms.values, now)
            when {
                best != null -> { stopQuick(); openRoom(Room(best.code, game, isHost = false, quick = true)) }
                elapsed > 2500 -> {
                    // Hech kim yo'q: o'zimiz ochiq xona ochamiz va e'lon qilamiz; ekranda qolib kutamiz.
                    myOpen = Room(Topics.code(), game, isHost = true, quick = true, public = true)
                }
            }
            return
        }
        if (mine.players.size > 1) { myOpen = null; stopQuick(keepRoom = true); openRoom(mine); return }
        val mineInfo = OpenRoom(mine.code, NetHub.myId, mine.players.size, info.maxRoom, now)
        OpenRooms.shouldMove(mineInfo, NetHub.openRooms.values, now)?.let { other ->
            mine.close(); myOpen = null
            stopQuick(); openRoom(Room(other.code, game, isHost = false, quick = true))
        }
    }

    private fun stopQuick(keepRoom: Boolean = false) {
        if (q == Q.IDLE) return
        q = Q.IDLE
        main.removeCallbacks(quickTick)
        NetHub.stopSeeking()
        NetHub.stopWatchingOpenRooms()
        if (!keepRoom) { myOpen?.close(); myOpen = null }
        if (::quickBox.isInitialized) paintQuick()
    }

    // ---------- 4. Do'stlar ----------

    private fun fillFriends() {
        val h = host
        friendsBox.removeAllViews()
        val list = NetHub.friends.values.sortedByDescending { it.online }
        if (list.isEmpty()) {
            friendsBox.addView(Ui.label(h, "Hali do'st yo'q. Do'stingiz yoningizda bo'lsa — pastdagi \"Yonimdagilarni topish\" ni ikkala telefonda yoqing.", 14f, Palette.textDim))
            friendsBox.addView(Ui.button(h, "QR yoki havola orqali do'st qo'shish", primary = false) { h.open(FriendsScreen(h)) },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
            return
        }
        for (f in list) {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val name = Ui.label(h, (if (f.online) "● " else "○ ") + f.name + (if (f.online) "" else "  (oflayn — bildirishnoma boradi)"),
                16f, if (f.online) Palette.good else Palette.textDim)
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            if (info.many) {
                row.addView(Ui.chip(h, if (f.id in picked) "Tanlandi" else "Tanlash", f.id in picked) { on ->
                    if (on) picked += f.id else picked -= f.id; fillFriends()
                })
            } else {
                row.addView(Ui.button(h, "Chaqirish", primary = f.online) { inviteAndOpen(listOf(f.id)) })
            }
            friendsBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(6) })
        }
        if (info.many) {
            if (picked.isNotEmpty()) friendsBox.addView(Ui.button(h, "Tanlanganlarni chaqirish (${picked.size})") { inviteAndOpen(picked.toList()) },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(10) })
            val online = list.filter { it.online }
            if (online.size > 1) friendsBox.addView(Ui.button(h, "Onlayn do'stlarning hammasini chaqirish (${online.size})", primary = false) {
                inviteAndOpen(online.map { it.id }.take(info.maxRoom - 1))
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
        }
        for (g in NetHub.groups) {
            friendsBox.addView(Ui.button(h, "Guruhni chaqirish: ${g.name} (${g.ids.size})", primary = false) {
                inviteAndOpen(g.ids.take(info.maxRoom - 1))
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(8) })
        }
    }

    private fun inviteAndOpen(ids: List<String>) {
        if (ids.isEmpty()) return
        val room = Room(Topics.code(), game, isHost = true)
        ids.forEach { room.inviteFriend(it) }
        picked.clear()
        if (!NetHub.connected) host.toast("Internet hozir yo'q: taklif ulanish tiklanganda yetib boradi.")
        openRoom(room)
    }

    // ---------- 5. Yaqindagilar ----------

    private var nearby: NearbyFinder? = null
    private val found = LinkedHashMap<String, String>()

    private fun startNearby() {
        host.requestPerms(NearbyFinder.perms()) { ok ->
            if (!ok) { host.toast("Ruxsatsiz yaqindagilarni topib bo'lmaydi. Xona kodi yoki QR ishlatsangiz bo'ladi."); return@requestPerms }
            nearby = NearbyFinder(host, { id, name -> host.runOnUiThread { found[id] = name; fillNearby() } },
                { id -> host.runOnUiThread { found.remove(id); fillNearby() } })
                .also { it.start { e -> host.runOnUiThread { host.toast(e) } } }
            fillNearby()
        }
    }

    private fun stopNearby() { nearby?.stop(); nearby = null; found.clear(); if (::nearbyBox.isInitialized) fillNearby() }

    private fun fillNearby() {
        val h = host
        nearbyBox.removeAllViews()
        if (nearby == null) return
        if (found.isEmpty()) { nearbyBox.addView(Ui.label(h, "Qidirilmoqda… ikkinchi telefonda ham shu tugmani yoqing.", 14f, Palette.textDim)); return }
        for ((id, name) in found) {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(Ui.label(h, "◉ $name", 16f), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Ui.button(h, "Birga o'ynash") {
                NetHub.addFriend(id, name)
                inviteAndOpen(listOf(id))
            })
            nearbyBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(6) })
        }
    }

    // ---------- Umumiy ----------

    private fun start(mode: PlayMode) {
        stopQuick()
        val s = Games.create(host, game, mode)
        if (s == null) host.toast("Bu o'yin hali qo'shilmagan.") else host.open(s)
    }

    private fun openRoom(room: Room) {
        stopNearby()
        host.open(RoomScreen(host, room))
    }

    override fun onChanged() { if (::friendsBox.isInitialized) fillFriends() }

    override fun onCommand(c: Command): String? = when (c.intent) {
        VIntent.INVITE -> {
            val f = NetHub.friends.values.firstOrNull { it.name.lowercase().startsWith(c.text.lowercase().take(3)) }
            if (f == null) "Bunday do'st topilmadi." else { inviteAndOpen(listOf(f.id)); "${f.name} chaqirildi." }
        }
        else -> null
    }

    override fun onHidden() {
        NetHub.removeListener(this)
        stopQuick()
        stopNearby()
    }
}

package uz.m1.v5.screens

import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.net.Topics
import uz.m1.v5.net.GameNames
import uz.m1.v5.net.NetHub
import uz.m1.v5.net.Room
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Har o'yin boshidagi tanlov (R-302): bot, do'st, o'yinchi topish, xona ochib ulashish, kod bilan kirish.
 */
class GameStartScreen(host: MainActivity, private val game: String) : Screen(host), NetHub.Events {
    override val title get() = GameNames.of(game)
    private var level = 2
    private lateinit var seekBtn: android.widget.TextView
    private lateinit var friendsBox: LinearLayout

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)

        b.addFull(section(h, "Bot bilan"))
        val lv = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val names = listOf("Oson", "O'rta", "Qiyin")
        val chips = ArrayList<android.widget.TextView>()
        names.forEachIndexed { i, n ->
            val c = Ui.chip(h, n, level == i + 1) { level = i + 1; host.refreshScreen(this) }
            chips += c; lv.addView(c); lv.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        }
        b.addFull(lv, 8)
        b.addFull(Ui.button(h, "Bot bilan boshlash") { start(PlayMode.Bot(level)) }, 10)

        b.addFull(section(h, "Do'st bilan"), 22)
        friendsBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(friendsBox, 6)
        fillFriends()

        b.addFull(section(h, "O'yinchi topish"), 22)
        seekBtn = Ui.button(h, "Tasodifiy o'yinchi topish", primary = false) { toggleSeek() }
        b.addFull(seekBtn, 8)

        b.addFull(section(h, "Xona"), 22)
        b.addFull(Ui.button(h, "Xona ochish va taklif yuborish") { openRoom(Topics.code(), host = true) }, 8)
        val codeRow = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val code = EditText(h).apply {
            hint = "Kod: ABC234"; setHintTextColor(Palette.textDim); setTextColor(Palette.text); isSingleLine = true
            background = rounded(Palette.surface, h.dp(16f), h.dp(1), Palette.line); setPadding(h.dp(14), 0, h.dp(14), 0)
        }
        codeRow.addView(code, LinearLayout.LayoutParams(0, h.dp(56), 1f))
        codeRow.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        codeRow.addView(Ui.button(h, "Kirish", primary = false) {
            val c = Topics.normalizeCode(code.text.toString())
            if (c.length >= 4) openRoom(c, host = false)
        })
        b.addFull(codeRow, 10)
        if (!Games.available(game)) b.addFull(Ui.label(h, "Bu o'yin keyingi bosqichda qo'shiladi. Xona va do'stlar hozir ham ishlaydi.", 13f, Palette.warn), 16)
        NetHub.addListener(this)
        return ScrollView(h).apply { addView(col) }
    }

    private fun section(h: MainActivity, s: String) = Ui.label(h, s, 13f, Palette.textDim)

    private fun fillFriends() {
        val h = host
        friendsBox.removeAllViews()
        val list = NetHub.friends.values.sortedByDescending { it.online }
        if (list.isEmpty()) { friendsBox.addView(Ui.label(h, "Hali do'st yo'q: \"Do'stlar\" bo'limida QR yoki havola orqali qo'shing.", 14f, Palette.textDim)); return }
        for (f in list) {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(Ui.label(h, (if (f.online) "● " else "○ ") + f.name, 16f, if (f.online) Palette.good else Palette.textDim),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Ui.button(h, "Taklif", primary = f.online) {
                val code = Topics.code()
                NetHub.invite(f.id, game, code)
                openRoom(code, host = true)
            })
            friendsBox.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(6) })
        }
    }

    private var seeking = false
    private fun toggleSeek() {
        if (seeking) { NetHub.stopSeeking(); seeking = false; seekBtn.text = "Tasodifiy o'yinchi topish"; return }
        if (!NetHub.connected) { seekBtn.text = "Internet yo'q yoki server ulanmagan"; return }
        seeking = true
        seekBtn.text = "Qidirilmoqda… (bekor qilish)"
        NetHub.startSeeking(game) { m -> seeking = false; openRoom(m.roomCode, m.iAmHost) }
    }

    private fun start(mode: PlayMode) {
        val s = Games.create(host, game, mode)
        if (s == null) host.toast("Bu o'yin keyingi bosqichda qo'shiladi.") else host.open(s)
    }

    private fun openRoom(code: String, host: Boolean) {
        this.host.open(RoomScreen(this.host, Room(code, game, host)))
    }

    override fun onChanged() { if (::friendsBox.isInitialized) fillFriends() }

    override fun onHidden() {
        NetHub.removeListener(this)
        if (seeking) { NetHub.stopSeeking(); seeking = false }
    }
}

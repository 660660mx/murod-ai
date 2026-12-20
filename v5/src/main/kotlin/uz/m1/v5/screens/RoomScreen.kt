package uz.m1.v5.screens

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.net.AutoStart
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent as VIntent
import uz.m1.v5.net.NetHub
import uz.m1.v5.net.Qr
import uz.m1.v5.net.Room
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Xona: kod, QR, ulashish, o'yinchilar, do'st chaqirish, chat.
 * O'yin o'zi boshlanadi: chaqirilgan do'stlar kelganda, tez o'yinda raqib topilganda yoki xona to'lganda
 * (3 soniyalik sanoq bilan). Aks holda xona egasi "Boshlash" ni bosadi.
 */
class RoomScreen(host: MainActivity, val room: Room) : Screen(host), NetHub.Events {
    override val title get() = "Xona · ${room.info.name}"
    private val main = Handler(Looper.getMainLooper())
    private lateinit var playersView: TextView
    private lateinit var statusView: TextView
    private lateinit var chatView: TextView
    private lateinit var input: EditText
    private lateinit var inviteBox: LinearLayout
    private var countdown = -1
    override val textTarget get() = if (::input.isInitialized) input else null

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0); gravity = Gravity.CENTER_HORIZONTAL }
        col.addFull(b)

        statusView = Ui.label(h, "", 18f, Palette.accent, bold = true).apply { gravity = Gravity.CENTER }
        b.addFull(statusView)
        b.addFull(Ui.label(h, "O'yinchilar", 13f, Palette.textDim), 14)
        playersView = Ui.label(h, "", 16f).apply { background = rounded(Palette.surface, h.dp(14f)); setPadding(h.dp(14), h.dp(10), h.dp(14), h.dp(10)) }
        b.addFull(playersView, 6)
        if (room.isHost) b.addFull(Ui.button(h, "Hoziroq boshlash") { begin(true) }, 10)

        // Do'st chaqirish — xona ichidan ham.
        b.addFull(Ui.label(h, "Yana chaqirish", 13f, Palette.textDim), 18)
        inviteBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        b.addFull(inviteBox, 6)
        fillInvites()

        // Kod, QR, ulashish.
        b.addFull(Ui.label(h, "Xona kodi", 13f, Palette.textDim), 18)
        b.addFull(Ui.label(h, room.code, 40f, Palette.text, bold = true).apply { gravity = Gravity.CENTER; letterSpacing = 0.2f })
        b.addFull(Ui.label(h, "Do'stingiz kodni kiritadi yoki QR'ni telefon kamerasi bilan skanerlaydi", 13f, Palette.textDim).apply { gravity = Gravity.CENTER }, 4)
        val qr = ImageView(h).apply { setImageBitmap(Qr.bitmap(room.link, h.dp(180))); background = rounded(0xFFFFFFFF.toInt(), h.dp(12f)); setPadding(h.dp(8), h.dp(8), h.dp(8), h.dp(8)) }
        b.addView(qr, LinearLayout.LayoutParams(h.dp(196), h.dp(196)).apply { topMargin = h.dp(10); gravity = Gravity.CENTER_HORIZONTAL })
        b.addFull(Ui.button(h, "Taklifni ulashish (Telegram, SMS…)", primary = false) { share() }, 10)

        // Chat.
        b.addFull(Ui.label(h, "Chat", 13f, Palette.textDim), 18)
        chatView = Ui.label(h, "", 15f).apply { background = rounded(Palette.surface, h.dp(14f)); setPadding(h.dp(12), h.dp(10), h.dp(12), h.dp(10)); minLines = 3 }
        b.addFull(chatView, 6)
        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        input = EditText(h).apply {
            hint = "Xabar"; setHintTextColor(Palette.textDim); setTextColor(Palette.text); isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            background = rounded(Palette.surface, h.dp(16f), h.dp(1), Palette.line); setPadding(h.dp(14), 0, h.dp(14), 0)
            setOnEditorActionListener { _, _, _ -> sendChat(); true }
        }
        row.addView(input, LinearLayout.LayoutParams(0, h.dp(52), 1f))
        row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        row.addView(Ui.button(h, "Yuborish", primary = false) { sendChat() })
        b.addFull(row, 8)

        refresh()
        return ScrollView(h).apply { addView(col) }
    }

    override fun onShown() {
        room.onPlayers = { refresh(); check() }
        room.onChat = { refresh() }
        room.onSeats = { refresh() }
        room.onMessage = { m -> if (m.type == "start" && !room.started) begin(false) }
        NetHub.addListener(this)
        // O'yindan qaytildi: xona hali ochiq, yana boshlash mumkin.
        room.started = false
        countdown = -1
        refresh()
        main.post(tick)
    }

    private val tick = object : Runnable {
        override fun run() { check(); main.postDelayed(this, 1000) }
    }

    /** Hakam: avtomatik boshlash sharti va 3 soniyalik sanoq. */
    private fun check() {
        if (!room.isHost || room.started || !::statusView.isInitialized) return
        val ready = AutoStart.ready(room.info, room.players.keys, room.invited, room.quick, SystemClock.uptimeMillis() - room.lastJoinMs)
        if (!ready) { countdown = -1; refresh(); return }
        if (countdown < 0) countdown = 3
        if (countdown == 0) { begin(true); return }
        statusView.text = "O'yin $countdown soniyadan keyin boshlanadi"
        countdown--
    }

    private fun refresh() {
        if (!::playersView.isInitialized) return
        val seats = room.seats
        playersView.text = room.players.values.joinToString("\n") { p ->
            val mark = if (p.id == NetHub.myId) "★ " else "● "
            val role = when {
                p.id == room.hostId -> " — xona egasi"
                seats != null && !seats.isPlaying(p.id) -> " — navbatda"
                else -> ""
            }
            mark + p.name + role
        } + room.invited.filter { it !in room.players }.joinToString("") { "\n○ ${NetHub.friends[it]?.name ?: "Do'st"} — chaqirildi, kutilmoqda" }
        if (countdown < 0) statusView.text = when {
            room.isHost && room.players.size < 2 && room.invited.isNotEmpty() -> "Do'stingiz kutilmoqda… u kirishi bilan o'yin boshlanadi"
            room.isHost && room.players.size < 2 -> "Raqib kutilmoqda"
            room.isHost && room.quick -> "Yana o'yinchilar kutilmoqda…"
            room.isHost -> "Tayyor bo'lsangiz — \"Hoziroq boshlash\""
            room.hostId == null -> "Xonaga ulanmoqda…"
            else -> "Xona egasi boshlashini kuting"
        }
        chatView.text = room.chat.takeLast(8).joinToString("\n") { "${it.first}: ${it.second}" }.ifBlank { "Hali xabar yo'q" }
    }

    private fun fillInvites() {
        val h = host
        inviteBox.removeAllViews()
        val list = NetHub.friends.values.filter { it.id !in room.players }.sortedByDescending { it.online }.take(8)
        if (list.isEmpty()) { inviteBox.addView(Ui.label(h, "Chaqiradigan do'st yo'q — kodni yoki QR'ni ko'rsating.", 14f, Palette.textDim)); return }
        for (f in list) {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(Ui.label(h, (if (f.online) "● " else "○ ") + f.name, 16f, if (f.online) Palette.good else Palette.textDim), LinearLayout.LayoutParams(0, -2, 1f))
            val sent = f.id in room.invited
            row.addView(Ui.button(h, if (sent) "Yuborildi" else "Chaqirish", primary = !sent && f.online) {
                room.inviteFriend(f.id); fillInvites(); refresh()
            })
            inviteBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(6) })
        }
    }

    private fun sendChat() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        room.say(t); input.setText("")
    }

    private fun share() {
        val text = "3D M1: ${room.info.name} o'ynaymiz! Ilovada \"Xona kodi\" ga shu kodni kiriting: ${room.code}\n${room.link}"
        host.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Taklif yuborish"))
    }

    private fun begin(announce: Boolean) {
        if (room.started && announce) return
        if (announce) room.announceStart()
        room.started = true
        countdown = -1
        val s = Games.create(host, room.game, PlayMode.Online(room))
        if (s == null) { host.toast("Bu o'yin hali qo'shilmagan."); return }
        host.open(s)
    }

    override fun onDecline(from: NetHub.Friend, game: String) {
        if (from.id in room.invited) {
            room.invited.remove(from.id)
            host.toast("${from.name} hozir o'ynay olmaydi.")
            refresh(); fillInvites()
        }
    }

    override fun onChanged() { if (::inviteBox.isInitialized) fillInvites() }

    override fun onCommand(c: Command): String? = when (c.intent) {
        VIntent.ENTER -> { sendChat(); "Yuborildi." }
        VIntent.INVITE -> {
            val f = NetHub.friends.values.firstOrNull { it.name.lowercase().startsWith(c.text.lowercase().take(3)) }
            if (f == null) "Bunday do'st topilmadi." else { room.inviteFriend(f.id); fillInvites(); "${f.name} chaqirildi." }
        }
        else -> null
    }

    override fun onHidden() {
        main.removeCallbacks(tick)
        NetHub.removeListener(this)
        // O'yin ekraniga o'tganda xona yopilmaydi; orqaga chiqilganda (stekdan olinganda) yopiladi.
        if (!host.isInStack(this)) room.close()
    }
}

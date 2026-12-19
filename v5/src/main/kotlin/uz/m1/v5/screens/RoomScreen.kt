package uz.m1.v5.screens

import android.content.Intent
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
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent as VIntent
import uz.m1.v5.net.GameNames
import uz.m1.v5.net.NetHub
import uz.m1.v5.net.Qr
import uz.m1.v5.net.Room
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/** Xona: kod, QR, ulashish, o'yinchilar, chat va boshlash. */
class RoomScreen(host: MainActivity, val room: Room) : Screen(host) {
    override val title get() = "Xona · ${GameNames.of(room.game)}"
    private lateinit var playersView: TextView
    private lateinit var chatView: TextView
    private lateinit var input: EditText
    private var started = false
    override val textTarget get() = if (::input.isInitialized) input else null

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0); gravity = Gravity.CENTER_HORIZONTAL }
        col.addFull(b)
        b.addFull(Ui.label(h, room.code, 40f, Palette.text, bold = true).apply { gravity = Gravity.CENTER; letterSpacing = 0.2f })
        b.addFull(Ui.label(h, "Do'stingiz shu kodni kiritadi yoki QR'ni oddiy kamerasi bilan skanerlaydi", 13f, Palette.textDim).apply { gravity = Gravity.CENTER }, 4)
        val qr = ImageView(h).apply { setImageBitmap(Qr.bitmap(room.link, h.dp(200))); background = rounded(0xFFFFFFFF.toInt(), h.dp(12f)); setPadding(h.dp(8), h.dp(8), h.dp(8), h.dp(8)) }
        b.addView(qr, LinearLayout.LayoutParams(h.dp(216), h.dp(216)).apply { topMargin = h.dp(12); gravity = Gravity.CENTER_HORIZONTAL })
        b.addFull(Ui.button(h, "Taklifni ulashish (Telegram, SMS…)", primary = false) { share() }, 12)

        b.addFull(Ui.label(h, "O'yinchilar", 13f, Palette.textDim), 18)
        playersView = Ui.label(h, "", 16f)
        b.addFull(playersView, 6)
        if (room.isHost) b.addFull(Ui.button(h, "Boshlash") { begin(true) }, 12)
        else b.addFull(Ui.label(h, "Xona egasi boshlashini kuting", 14f, Palette.textDim), 12)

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

        room.onPlayers = { refresh() }
        room.onChat = { refresh() }
        room.onMessage = { m -> if (m.type == "start" && !started) begin(false) }
        refresh()
        return ScrollView(h).apply { addView(col) }
    }

    private fun sendChat() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        room.say(t); input.setText("")
    }

    private fun share() {
        val text = "3D M1: ${GameNames.of(room.game)} o'ynaymiz! Kod: ${room.code}\n${room.link}"
        host.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Taklif yuborish"))
    }

    private fun refresh() {
        playersView.text = room.players.values.joinToString("\n") { p -> (if (p.id == NetHub.myId) "★ " else "● ") + p.name }
        chatView.text = room.chat.takeLast(8).joinToString("\n") { "${it.first}: ${it.second}" }.ifBlank { "Hali xabar yo'q" }
    }

    private fun begin(announce: Boolean) {
        if (announce) room.send(Msg("start", NetHub.myId))
        val s = Games.create(host, room.game, PlayMode.Online(room))
        if (s == null) { host.toast("Bu o'yin keyingi bosqichda qo'shiladi."); return }
        started = true
        host.open(s)
    }

    override fun onCommand(c: Command): String? = when (c.intent) {
        VIntent.ENTER -> { sendChat(); "Yuborildi." }
        VIntent.INVITE -> {
            val f = NetHub.friends.values.firstOrNull { it.name.lowercase().startsWith(c.text.lowercase().take(3)) }
            if (f == null) "Bunday do'st topilmadi." else { NetHub.invite(f.id, room.game, room.code); "${f.name} taklif qilindi." }
        }
        else -> null
    }

    override fun onHidden() {
        // O'yin ekraniga o'tganda xona yopilmaydi; orqaga chiqilganda (stekdan olinganda) yopiladi.
        if (!host.isInStack(this)) room.close()
    }
}

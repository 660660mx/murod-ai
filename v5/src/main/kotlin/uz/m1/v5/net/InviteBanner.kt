package uz.m1.v5.net

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import uz.m1.v5.MainActivity
import uz.m1.v5.screens.RoomScreen
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Ilova ochiq paytda kelgan taklif: ekran tepasida "Ali sizni Shaxmatga chaqiryapti" va
 * [Qabul qilish] [Hozir emas]. Qabul — bir bosishda xonaga kirasiz (kod terish shart emas),
 * o'yin u yerda o'zi boshlanadi. "Hozir emas" — chaqirgan odam kutib o'tirmaydi.
 * 30 soniyada o'zi yopiladi (bildirishnoma qoladi).
 */
class InviteBanner(private val host: MainActivity) : LinearLayout(host) {
    private val main = Handler(Looper.getMainLooper())
    private var pending: Triple<NetHub.Friend, String, String>? = null
    private val text = Ui.label(host, "", 16f, bold = true)

    init {
        orientation = VERTICAL
        setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(14))
        background = rounded(Palette.surfaceHi, host.dp(20f), host.dp(2), Palette.accent)
        elevation = host.dp(8f)
        addView(text)
        val row = LinearLayout(host).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(Ui.button(host, "Qabul qilish") { accept() }, LayoutParams(0, -2, 1f))
        row.addView(android.view.View(host), LayoutParams(host.dp(8), 1))
        row.addView(Ui.button(host, "Hozir emas", primary = false) { decline() }, LayoutParams(0, -2, 1f))
        addView(row, LayoutParams(-1, -2).apply { topMargin = host.dp(10) })
        visibility = GONE
    }

    fun show(from: NetHub.Friend, game: String, code: String) {
        pending = Triple(from, game, code)
        text.text = "${from.name} sizni «${GameNames.of(game)}» o'yiniga chaqiryapti"
        visibility = VISIBLE
        bringToFront()
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ hide() }, 30_000)
    }

    val active get() = visibility == VISIBLE && pending != null

    fun accept() {
        val (_, game, code) = pending ?: return
        hide()
        host.open(RoomScreen(host, Room(code, game, isHost = false)))
    }

    fun decline() {
        val (f, game, _) = pending ?: return
        NetHub.decline(f.id, game)
        hide()
    }

    private fun hide() { pending = null; visibility = GONE; main.removeCallbacksAndMessages(null) }
}

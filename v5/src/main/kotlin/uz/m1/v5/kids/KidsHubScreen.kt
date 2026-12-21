package uz.m1.v5.kids

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.Games
import uz.m1.v5.games.PlayMode
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp

/** Bolalar o'yinlari to'plami (R-406). */
class KidsHubScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Bolalar o'yinlari"
    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(100)) }
        col.addFull(header(h, title))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(b)
        b.addFull(Ui.card(h, "🔢 Matematika olami", "5 olam, 20 o'yin: sonlar, amallar, geometriya, mantiq, vaqt va do'kon. Xonangizda (AR), 3D olamda yoki joyda turib.", null, true) { h.open(uz.m1.v5.kids.math.MathHomeScreen(h, mode)) }, 8)
        b.addFull(Ui.card(h, "🐱 Mushuk Mosh", "Boqing, o'ynang, yuvintiring, uxlating. Baliq tutib tanga yig'ing, qalpoq oling.", null, true) { h.open(CatScreen(h, mode)) }, 10)
        b.addFull(Ui.label(h, "AR rejimida kattalar yonida, bo'sh joyda o'ynang. Natijalar faqat shu telefonda saqlanadi.", 13f, Palette.textDim), 16)
        return ScrollView(h).apply { addView(col) }
    }

    companion object {
        fun register() {
            Games.register("bolalar") { h, m -> KidsHubScreen(h, m) }
            Games.register("matematika") { h, m -> uz.m1.v5.kids.math.MathHomeScreen(h, m) }
            Games.register("mushuk") { h, m -> CatScreen(h, m) }
        }
    }
}

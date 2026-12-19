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
        b.addFull(Ui.card(h, "🔢 Matematika: polda javob", "Savol chiqadi, javoblar polda. Yurib borib to'g'risiga turing. Osondan qiyinga.", null, true) { h.open(MathFloorScreen(h, mode)) }, 8)
        b.addFull(Ui.card(h, "🐱 Mushuk Mosh", "Boqing, o'ynang, yuvintiring, uxlating. Baliq tutib tanga yig'ing, qalpoq oling.", null, true) { h.open(CatScreen(h, mode)) }, 10)
        b.addFull(Ui.label(h, "Matematika uchun telefonni xonaga qaratib qo'ying: bola butun bo'yi bilan ko'rinsin (2–3 m).", 13f, Palette.textDim), 16)
        return ScrollView(h).apply { addView(col) }
    }

    companion object {
        fun register() {
            Games.register("bolalar") { h, m -> KidsHubScreen(h, m) }
            Games.register("matematika") { h, m -> MathFloorScreen(h, m) }
            Games.register("mushuk") { h, m -> CatScreen(h, m) }
        }
    }
}

package uz.m1.v5.screens

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import uz.m1.v5.MainActivity
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp

/** Bosh sahifa: tayyor bo'limlar va keyingi bosqichlar ro'yxati (PLAN M0–M10). */
class HomeScreen(host: MainActivity) : Screen(host) {
    override val title = "3D M1 v5"

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(h.dp(20), h.dp(20), h.dp(20), h.dp(32))
        }
        col.addFull(Ui.title(h, "3D M1 v5"))
        col.addFull(Ui.subtitle(h, "Noldan qayta qurilgan versiya · M1: kuzatuv yadrosi"), 4)

        col.addFull(Ui.label(h, "Tayyor bo'limlar", 13f, Palette.textDim), 24)
        col.addFull(Ui.card(h, "Kuzatuv laboratoriyasi",
            "Qo'l, barmoqlar bukilishi, yuz (bosh burilishi, ko'z, og'iz) va tana skeleti jonli. Qaysi model yoqilishini o'zingiz tanlaysiz.",
            "M1", true) { h.open(LabScreen(h)) }, 10)
        col.addFull(Ui.card(h, "Bosish sinovi",
            "Qo'l bilan 20 ta nishonni bosing: aniqlik foizi va tezlik o'lchanadi. Maqsad 95% dan yuqori.",
            "M1", true) { h.open(ClickTestScreen(h)) }, 10)
        col.addFull(Ui.card(h, "Deraza: bosh-parallaks",
            "Boshingizni qimirlating: ekran derazaga aylanadi va 3D xona ichiga turli burchakdan qaraysiz.",
            "M1", true) { h.open(ParallaxScreen(h)) }, 10)

        col.addFull(Ui.card(h, "Pegasus: ovozli boshqaruv",
            "Ilovani ovoz bilan boshqaring, matnni aytib yozdiring. Oflayn ishlaydi. Pastdagi mikrofon tugmasi har bo'limda bor.",
            "M2", true) { h.open(PegasusScreen(h)) }, 10)

        col.addFull(Ui.card(h, "3D brauzer",
            "Oynalar atrofingizda fazoda turadi: qo'l bilan ushlab joylashtiring. Video va musiqani kaft ishorasi va ovoz bilan boshqaring.",
            "M3", true) { h.open(uz.m1.v5.browser.BrowserScreen(h)) }, 10)

        col.addFull(Ui.card(h, "Do'stlar markazi",
            "Do'st qo'shish (QR, havola, yaqindagilar), kim onlayn, guruhlar, taklif, reyting va yutuqlar. Server shart emas.",
            "M4", true) { h.open(FriendsScreen(h)) }, 10)
        col.addFull(Ui.card(h, "O'yinlar",
            "Har o'yin: bot bilan, do'st bilan, o'yinchi topish yoki xona ochib ulashish.",
            "M4+", true) { h.open(GamesScreen(h)) }, 10)

        col.addFull(Ui.label(h, "Sozlamalar", 13f, Palette.textDim), 24)
        val chips = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(Ui.chip(h, "Diagnostika", h.diagVisible) { h.diagVisible = it })
        chips.addView(View(h), LinearLayout.LayoutParams(h.dp(10), 1))
        chips.addView(Ui.chip(h, "Qo'l bilan boshqarish", h.globalHand) { on ->
            h.globalHand = on
            if (on && !h.hasCamera) h.requestCamera()
        })
        col.addFull(chips, 10)
        col.addFull(Ui.label(h,
            "Qo'l bilan boshqarish: kaftingizni kameraga ko'rsating, kursor paydo bo'ladi. Bosh va ko'rsatkich barmoqni chimchilang — bosiladi. Chimchilab tortsangiz — suriladi.",
            13f, Palette.textDim), 8)

        col.addFull(Ui.label(h, "Keyingi bosqichlar", 13f, Palette.textDim), 24)
        val next = listOf(

            "Konter kamera" to "M5", "Shashka va shaxmat" to "M6", "Stol tennisi" to "M7",
            "Bolalar o'yinlari" to "M8", "Futbol AR" to "M9", "Mashina: Toshkent" to "M10",
        )
        for ((name, stage) in next) col.addFull(Ui.card(h, name, "Keyingi bosqichda qo'shiladi.", stage, false) {}, 8)

        return ScrollView(h).apply { isVerticalScrollBarEnabled = false; addView(col) }
    }
}

package uz.m1.v5.screens

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import uz.m1.v5.voice.Pegasus

/**
 * Pegasus markazi: holat, oflayn modelni yuklash, diktovka daftari va 21 ta asosiy buyruq ro'yxati.
 * Har buyruq telefonda bajarilganda belgilanadi (PLAN M2 mezoni: 20 ta asosiy buyruq ishlaydi).
 */
class PegasusScreen(host: MainActivity) : Screen(host) {
    override val title = "Pegasus"
    private var note: EditText? = null
    private var list: TextView? = null
    private var status: TextView? = null
    override val textTarget get() = note

    private val examples = mapOf(
        Intent.HOME to "bosh sahifa", Intent.BACK to "orqaga", Intent.OPEN_LAB to "laboratoriyani och",
        Intent.OPEN_CLICK_TEST to "bosish sinovini och", Intent.OPEN_PARALLAX to "derazani och",
        Intent.HAND_ON to "qo'lni yoq", Intent.HAND_OFF to "qo'lni o'chir", Intent.DIAG_SHOW to "diagnostikani ko'rsat",
        Intent.DIAG_HIDE to "diagnostikani yashir", Intent.TIME to "soat necha", Intent.DATE to "bugun nechanchi",
        Intent.HELP to "nima qila olasan", Intent.WHO to "sen kimsan", Intent.REPEAT to "qaytar",
        Intent.DICTATE_START to "diktovka", Intent.DICTATE_STOP to "yozishni to'xtat", Intent.TYPE to "salom deb yoz",
        Intent.CLEAR to "matnni tozala", Intent.VOLUME_UP to "ovozni ko'tar", Intent.VOLUME_DOWN to "ovozni pasaytir",
        Intent.MUTE to "ovozni o'chir",
    )

    override fun createView(): View {
        val h = host
        val p = h.pegasus
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val body = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(20), 0, h.dp(20), 0) }
        col.addFull(body)

        body.addFull(Ui.label(h,
            "Pastdagi mikrofon tugmasini bosing va gapiring. Uzoq bossangiz — \"Pegasus\" rejimi: doim tinglaydi, " +
                "\"Pegasus, ...\" deb boshlangan buyruqni bajaradi.", 14f, Palette.textDim), 4)

        status = Ui.label(h, "", 14f).apply {
            background = rounded(Palette.surface, h.dp(16f)); setPadding(h.dp(14), h.dp(12), h.dp(14), h.dp(12))
        }
        body.addFull(status!!, 14)

        val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val install = Ui.button(h, if (p.offline.installed) "Oflayn model o'rnatilgan" else "Oflayn modelni yuklash (≈50 MB)", primary = !p.offline.installed) {}
        install.setOnClickListener {
            if (p.offline.installed) return@setOnClickListener
            install.isEnabled = false
            p.offline.install({ f -> install.text = "Yuklanmoqda… ${(f * 100).toInt()}%" }) { err ->
                install.isEnabled = true
                install.text = if (err == null) "Oflayn model o'rnatilgan" else "Qayta urinish"
                if (err != null) status?.text = err
                refresh()
            }
        }
        row.addView(install, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        body.addFull(row, 10)
        body.addFull(Ui.chip(h, "Pegasus rejimi (doim tinglash)", p.wakeMode, Palette.good) { on -> p.setWake(on); refresh() }, 10)

        body.addFull(Ui.label(h, "Diktovka daftari", 13f, Palette.textDim), 22)
        note = EditText(h).apply {
            setTextColor(Palette.text); setHintTextColor(Palette.textDim); textSize = 16f
            hint = "\"Diktovka\" deng va gapiring yoki \"salom deb yoz\""
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3; gravity = Gravity.TOP
            background = rounded(Palette.surface, h.dp(16f), h.dp(1), Palette.line)
            setPadding(h.dp(14), h.dp(12), h.dp(14), h.dp(12))
        }
        body.addFull(note!!, 8)

        body.addFull(Ui.label(h, "Asosiy buyruqlar (bajarilgani belgilanadi)", 13f, Palette.textDim), 22)
        list = Ui.label(h, "", 15f).apply { setLineSpacing(0f, 1.25f) }
        body.addFull(list!!, 8)
        body.addFull(Ui.button(h, "Belgilarni tozalash", primary = false) { p.resetChecklist() }, 12)

        p.onDoneChanged = { refresh() }
        refresh()
        return ScrollView(h).apply { addView(col) }
    }

    override fun onHidden() { host.pegasus.onDoneChanged = null }

    private fun refresh() {
        val p = host.pegasus
        val done = Pegasus.CORE.count { it in p.done }
        status?.text = "Tanib olish: ${p.engineName}\nOvozli javob: ${p.speaker.voiceName}\nBajarilgan asosiy buyruqlar: $done / ${Pegasus.CORE.size}" +
            (if (!host.hasMic) "\nMikrofon ruxsati hali berilmagan" else "")
        list?.text = Pegasus.CORE.joinToString("\n") { i -> (if (i in p.done) "✓  " else "○  ") + "\"${examples[i]}\"" }
    }
}

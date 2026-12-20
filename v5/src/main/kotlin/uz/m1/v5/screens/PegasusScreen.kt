package uz.m1.v5.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.kernel.voice.uvi.CommandDef
import uz.m1.v5.kernel.voice.uvi.Fold
import uz.m1.v5.kernel.voice.uvi.Need
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import uz.m1.v5.voice.Pegasus
import uz.m1.v5.voice.PegasusAccessibility
import uz.m1.v5.voice.PegasusService
import uz.m1.v5.voice.PegasusStore

/**
 * Pegasus markazi: sozlash (Maxsus imkoniyatlar, fon rejimi, oflayn model, ruxsatlar), matnli buyruq,
 * to'liq buyruqlar katalogi (qidiruv, toifa, yoqish/o'chirish), mening buyruqlarim (qo'shish, o'chirish),
 * o'rganilgan iboralar, tushunilmagan gaplar va eksport/import.
 */
class PegasusScreen(host: MainActivity) : Screen(host) {
    override val title = "Pegasus"
    private val p get() = host.pegasus
    private var note: EditText? = null
    override val textTarget get() = note
    private var status: TextView? = null
    private var listBox: LinearLayout? = null
    private var mineBox: LinearLayout? = null
    private var learnedBox: LinearLayout? = null
    private var query = ""
    private var category: String? = null

    override fun createView(): View {
        val h = host
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(96)) }
        col.addFull(header(h, title))
        val body = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), 0, h.dp(18), 0) }
        col.addFull(body)

        // ---------- Holat va sozlash ----------
        status = Ui.label(h, "", 14f).apply {
            background = rounded(Palette.surface, h.dp(16f)); setPadding(h.dp(14), h.dp(12), h.dp(14), h.dp(12)); setLineSpacing(0f, 1.2f)
        }
        body.addFull(status!!, 4)
        fun row(vararg v: View) = LinearLayout(h).apply {
            orientation = LinearLayout.HORIZONTAL
            v.forEachIndexed { i, x -> addView(x, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = h.dp(8) }) }
        }
        val install = Ui.button(h, "", primary = !p.offline.installed) {}
        install.setOnClickListener {
            if (p.offline.installed) return@setOnClickListener
            install.isEnabled = false
            p.offline.install({ f -> install.text = "Yuklanmoqda… ${(f * 100).toInt()}%" }) { err ->
                install.isEnabled = true
                if (err != null) h.toast(err)
                refresh()
            }
        }
        val acc = Ui.button(h, "", primary = !PegasusAccessibility.enabled) {
            h.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            h.toast("\"Pegasus (ovozli boshqaruv)\" ni toping va yoqing")
        }
        body.addFull(row(install, acc), 10)
        val everywhere = Ui.button(h, "", primary = false) {
            if (PegasusService.running) PegasusService.stop(h)
            else {
                if (!p.offline.installed) { h.toast("Avval oflayn modelni yuklang"); return@button }
                if (!p.hasMic) { h.requestMic(); return@button }
                h.requestPerms(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) { PegasusService.start(h) }
            }
            status?.postDelayed({ refresh() }, 400)
        }
        val wake = Ui.button(h, "", primary = false) { p.setWake(!p.wakeMode); refresh() }
        body.addFull(row(wake, everywhere), 8)
        val contacts = Ui.button(h, "Kontaktlar ruxsati", primary = false) {
            h.requestPerms(arrayOf(Manifest.permission.READ_CONTACTS)) { refresh() }
        }
        val write = Ui.button(h, "Yorqinlik ruxsati", primary = false) {
            h.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + h.packageName)))
        }
        body.addFull(row(contacts, write), 8)
        status!!.tag = listOf(install, acc, everywhere, wake, contacts, write)

        // ---------- Matnli buyruq ----------
        body.addFull(Ui.label(h, "Yozib buyruq bering (ovozsiz sinash)", 13f, Palette.textDim), 20)
        val cmd = edit("masalan: chiroqni yoq, telegramni och, 12 ga 7 ni qo'sh")
        cmd.imeOptions = EditorInfo.IME_ACTION_GO
        cmd.setOnEditorActionListener { _, _, _ -> val t = cmd.text.toString(); if (t.isNotBlank()) { p.hear(t); cmd.setText("") }; true }
        body.addFull(cmd, 6)

        // ---------- Katalog ----------
        body.addFull(Ui.label(h, "Buyruqlar katalogi", 16f, bold = true), 24)
        val search = edit("Qidirish: masalan \"budilnik\" yoki \"chiroq\"")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { query = s?.toString().orEmpty(); renderList() }
        })
        body.addFull(search, 6)
        val cats = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val chips = ArrayList<TextView>()
        fun addCat(name: String?, label: String) {
            val chip = Ui.chip(h, label, category == name) { on -> category = if (on) name else null; chips.forEach { it.isSelected = false }; renderList() }
            chips += chip
            cats.addView(chip); cats.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        }
        addCat(null, "Hammasi")
        p.brain.all.map { it.category }.distinct().forEach { addCat(it, it.replaceFirstChar { c -> c.uppercase() }) }
        body.addFull(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(cats) }, 8)
        listBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        body.addFull(listBox!!, 6)

        // ---------- Mening buyruqlarim ----------
        body.addFull(Ui.label(h, "Mening buyruqlarim", 16f, bold = true), 24)
        body.addFull(Ui.label(h, "Bir so'z bilan bir nechta ishni bajaring. Ovoz bilan ham o'rgatish mumkin: \"yangi buyruq\" deng.", 13f, Palette.textDim), 4)
        val name = edit("Chaqiruv so'zi, masalan: kino vaqti")
        val steps = edit("Nima qilsin (; bilan ajrating): ovozni ko'tar; youtubeni och")
        body.addFull(name, 8); body.addFull(steps, 6)
        body.addFull(Ui.button(h, "Qo'shish", primary = true) {
            val n = name.text.toString().trim(); val st = steps.text.toString().split(';').map { it.trim() }.filter { it.isNotEmpty() }
            if (n.isEmpty() || st.isEmpty()) { h.toast("So'z va kamida bitta amalni yozing"); return@button }
            p.brain.addUser(n, st)
            name.setText(""); steps.setText(""); h.toast("Qo'shildi: \"$n\"")
        }, 8)
        mineBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        body.addFull(mineBox!!, 6)

        // ---------- O'rganilgan ----------
        body.addFull(Ui.label(h, "O'zi o'rgangan iboralar va tushunmagan gaplari", 16f, bold = true), 24)
        learnedBox = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        body.addFull(learnedBox!!, 6)

        // ---------- Zaxira ----------
        body.addFull(Ui.label(h, "Zaxira", 16f, bold = true), 24)
        val store = PegasusStore(h)
        body.addFull(row(
            Ui.button(h, "Nusxa olish (eksport)", primary = false) {
                val json = store.export(p.brain).toString(2)
                (h.getSystemService(ClipboardManager::class.java)).setPrimaryClip(ClipData.newPlainText("Pegasus", json))
                h.toast("Pegasus ma'lumoti nusxalandi")
            },
            Ui.button(h, "Qo'yish (import)", primary = false) {
                val clip = h.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                h.toast(runCatching { store.import(p.brain, clip) }.getOrElse { "Bu Pegasus fayli emas." })
            },
        ), 8)

        // ---------- Diktovka ----------
        body.addFull(Ui.label(h, "Diktovka daftari", 13f, Palette.textDim), 24)
        note = edit("\"Diktovka\" deng va gapiring yoki \"salom deb yoz\"").apply { minLines = 3; gravity = Gravity.TOP }
        body.addFull(note!!, 6)

        p.onChanged = { refresh() }
        refresh()
        return ScrollView(h).apply { addView(col) }
    }

    private fun edit(hintText: String) = EditText(host).apply {
        setTextColor(Palette.text); setHintTextColor(Palette.textDim); textSize = 15f
        hint = hintText
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        background = rounded(Palette.surface, host.dp(14f), host.dp(1), Palette.line)
        setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
    }

    override fun onShown() { refresh() }
    override fun onHidden() { host.pegasus.onChanged = null }

    private fun refresh() {
        val h = host
        val all = p.brain.all
        val learnedN = p.brain.matcher.learnedPhrases().values.sumOf { it.size }
        val works = all.count { Pegasus.missing(it.needs - Need.IN_APP, h).isEmpty() }
        status?.text = buildString {
            append("Tanib olish: ${p.engineName}\nOvozli javob: ${p.speaker.voiceName}\n")
            append("Buyruqlar: ${all.size} (hozir ishlaydi: $works, siz qo'shgan: ${p.brain.userDefs.size}, o'zi o'rgangan ibora: $learnedN)\n")
            append("Maxsus imkoniyatlar: ${if (PegasusAccessibility.enabled) "yoqilgan ✓" else "yoqilmagan — boshqa ilovalarda ishlash uchun kerak"}\n")
            append("Fonda ishlash: ${if (PegasusService.running) "yoqilgan ✓" else "o'chiq"}")
            if (!p.hasMic) append("\nMikrofon ruxsati hali berilmagan")
        }
        @Suppress("UNCHECKED_CAST")
        (status?.tag as? List<TextView>)?.let { b ->
            b[0].text = if (p.offline.installed) "Oflayn model ✓" else "Oflayn modelni yuklash (≈50 MB)"
            b[1].text = if (PegasusAccessibility.enabled) "Maxsus imkoniyatlar ✓" else "Maxsus imkoniyatlarni yoqish"
            b[2].text = if (PegasusService.running) "Fonda: o'chirish" else "Ilova yopiq bo'lsa ham ishlasin"
            b[3].text = if (p.wakeMode) "Doim tinglash: o'chirish" else "Doim tinglash (\"Pegasus\")"
        }
        renderList(); renderMine(); renderLearned()
    }

    private fun renderList() {
        val box = listBox ?: return
        box.removeAllViews()
        val q = UzText.normalize(query)
        val items = p.brain.all.filter { d ->
            (category == null || d.category == category) && (q.isBlank() ||
                UzText.normalize(d.title).contains(q) || d.phrases.any { UzText.normalize(it).contains(q) } ||
                (q.length >= 4 && UzText.tokens(d.title + " " + d.phrases.joinToString(" ")).any { Fold.similarity(it, q) > 0.8f }))
        }
        box.addView(Ui.label(host, "${items.size} ta buyruq", 12f, Palette.textDim))
        for (d in items.take(250)) box.addView(itemRow(d))
    }

    private fun itemRow(d: CommandDef): View {
        val h = host
        val off = d.id in p.brain.disabled
        val missing = Pegasus.missing(d.needs - Need.IN_APP, h)
        val learned = p.brain.matcher.learnedPhrases()[d.id].orEmpty()
        return LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Palette.surface, h.dp(12f))
            setPadding(h.dp(12), h.dp(10), h.dp(12), h.dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = h.dp(6) }
            addView(Ui.label(h, (if (off) "○ " else "● ") + d.title, 15f, if (off) Palette.textDim else Palette.text, bold = true))
            addView(Ui.label(h, d.phrases.take(3).joinToString("  ·  ") { "\"${it.replace("{}", "…")}\"" }, 13f, Palette.textDim))
            if (learned.isNotEmpty()) addView(Ui.label(h, "O'rgangan: " + learned.joinToString(", ") { "\"${it.replace("{}", "…")}\"" }, 12f, Palette.good))
            val tags = buildList {
                add(d.id); add(d.category)
                if (d.confirm) add("tasdiq so'raydi")
                if (Need.IN_APP in d.needs) add("ilova ichida")
                missing.forEach { add(when (it) { Need.ACCESSIBILITY -> "Maxsus imkoniyatlar kerak"; Need.CONTACTS -> "kontakt ruxsati kerak"; Need.WRITE_SETTINGS -> "sozlama ruxsati kerak"; else -> it.name }) }
            }
            addView(Ui.label(h, tags.joinToString(" · "), 11f, if (missing.isEmpty()) Palette.textDim else Palette.warn))
            isClickable = true
            setOnClickListener { p.brain.setEnabled(d.id, off); renderList() }
            setOnLongClickListener {
                val ex = d.phrases.first().replace("{}", "").trim()
                p.hear(ex); true
            }
        }
    }

    private fun renderMine() {
        val box = mineBox ?: return
        box.removeAllViews()
        if (p.brain.userDefs.isEmpty()) { box.addView(Ui.label(host, "Hali yo'q.", 13f, Palette.textDim)); return }
        for (d in p.brain.userDefs) box.addView(LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(Palette.surface, host.dp(12f)); setPadding(host.dp(12), host.dp(8), host.dp(8), host.dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(6) }
            addView(Ui.label(host, "\"${d.phrases.first()}\" → ${d.arg.replace(";", ", ")}", 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(Ui.button(host, "O'chirish", primary = false) { p.brain.removeUser(d.id) })
        })
    }

    private fun renderLearned() {
        val box = learnedBox ?: return
        box.removeAllViews()
        val byId = p.brain.all.associateBy { it.id }
        val learned = p.brain.matcher.learnedPhrases().flatMap { (id, list) -> list.map { id to it } }
        if (learned.isEmpty()) box.addView(Ui.label(host, "Hali o'rganmagan. Taklifiga \"ha\" desangiz, o'sha gapni eslab qoladi.", 13f, Palette.textDim))
        for ((id, ph) in learned.takeLast(40)) box.addView(Ui.label(host, "\"${ph.replace("{}", "…")}\" → ${byId[id]?.title ?: id}", 13f).apply { setPadding(0, host.dp(4), 0, 0) })
        if (p.brain.unknown.isNotEmpty()) {
            box.addView(Ui.label(host, "Tushunmagan gaplari (bosing — men aytib ko'raman):", 13f, Palette.textDim).apply { setPadding(0, host.dp(10), 0, 0) })
            for ((u, n) in p.brain.unknown.entries.toList().takeLast(20).reversed()) box.addView(Ui.label(host, "\"$u\" × $n", 13f, Palette.warn).apply {
                setPadding(0, host.dp(4), 0, 0); isClickable = true; setOnClickListener { p.hear(u) }
            })
        }
    }
}

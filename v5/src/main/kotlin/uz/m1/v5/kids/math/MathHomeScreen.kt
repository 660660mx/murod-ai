package uz.m1.v5.kids.math

import android.app.AlertDialog
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.kids.math.GameId
import uz.m1.v5.kernel.kids.math.Learner
import uz.m1.v5.kernel.kids.math.ParentGate
import uz.m1.v5.kernel.kids.math.ParentSettings
import uz.m1.v5.kernel.kids.math.PlayKind
import uz.m1.v5.kernel.kids.math.Topic
import uz.m1.v5.kernel.kids.math.World
import uz.m1.v5.kernel.net.Msg
import uz.m1.v5.konter.ArBackend
import uz.m1.v5.net.NetHub
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.addFull
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded
import kotlin.random.Random

/**
 * VIRTUAL MATH WORLD — bosh sahifa: 5 olam, 20 o'yin, yulduzlar, nishonlar, tavsiya, o'yin rejimi (AR / 3D / joyda turib),
 * kim bilan (yolg'iz, robot do'st, navbat bilan, onlayn) va ota-ona paneli (kattalar misoli bilan ochiladi).
 */
class MathHomeScreen(host: MainActivity, private val mode: PlayMode) : Screen(host) {
    override val title = "Matematika olami"

    private val main = Handler(Looper.getMainLooper())
    private val room = (mode as? PlayMode.Online)?.room
    private val learner: Learner get() = MathStore.learner(host)
    private var settings = MathStore.settings(host)
    private var kind = settings.kind
    private var robo = (mode as? PlayMode.Bot)?.level ?: 0

    override fun onShown() {
        settings = MathStore.settings(host)
        room?.onMessage = { m -> main.post { onNet(m) } }
    }

    private fun arOk() = !settings.stationaryOnly && ArBackend.supported(host)

    private fun allowedKind(): PlayKind = when {
        settings.stationaryOnly -> PlayKind.STATIONARY
        kind == PlayKind.AR && !arOk() -> PlayKind.VIRTUAL
        else -> kind
    }

    override fun createView(): View {
        val h = host
        settings = MathStore.settings(h)
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(80)) }
        col.addFull(header(h, "🔢 Matematika olami", TextView(h).apply {
            text = "👪"; textSize = 20f; gravity = Gravity.CENTER; minWidth = h.dp(48); minHeight = h.dp(48)
            background = pressable(0xCC1E2633.toInt(), h.dp(24f)); isClickable = true
            contentDescription = "Ota-ona paneli"
            setOnClickListener { parentGate() }
        }))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), 0, h.dp(18), 0) }
        col.addFull(b)

        // Yutuqlar va tavsiya.
        val l = learner
        val top = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), h.dp(16), h.dp(18), h.dp(16))
            background = rounded(Palette.surface, h.dp(20f), h.dp(1), Palette.line)
        }
        top.addView(Ui.label(h, "⭐ ${l.totalStars()} / ${GameId.entries.size * 3} yulduz", 20f, bold = true))
        val left = MathStore.secondsLeft(h)
        if (left != Int.MAX_VALUE) top.addView(Ui.label(h, if (left > 0) "Bugun yana ${(left + 59) / 60} daqiqa o'ynash mumkin" else "Bugungi vaqt tugadi — ertaga davom etamiz", 13f, if (left > 0) Palette.textDim else Palette.warn).apply { setPadding(0, h.dp(4), 0, 0) })
        val badges = l.badges()
        if (badges.isNotEmpty()) top.addView(Ui.label(h, badges.joinToString("   "), 14f, Palette.warn).apply { setPadding(0, h.dp(8), 0, 0) })
        l.suggest(settings.unlockAll)?.let { g ->
            top.addView(Ui.button(h, "Tavsiya: ${g.emoji} ${g.title}", primary = true) { start(g) }.apply { textSize = 15f }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = h.dp(12) })
        }
        b.addFull(top, 8)

        // Kim bilan.
        when {
            room != null -> b.addFull(Ui.label(h, if (room.isHost) "🌐 Onlayn xona: ${room.players.size} kishi. O'yinni siz tanlaysiz — hamma bir xil savollarni yechadi, jamoa bo'lib."
                else "🌐 Onlayn xona. O'yinni xona egasi tanlaydi — kuting, o'zi ochiladi.", 14f, Palette.textDim), 14)
            mode is PlayMode.Local -> b.addFull(Ui.label(h, "👥 ${mode.players} kishi, bitta telefonda navbat bilan. Har savoldan keyin telefonni keyingisiga bering.", 14f, Palette.textDim), 14)
            else -> {
                b.addFull(section("Kim bilan"), 16)
                val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(Ui.chip(h, "🙂 Yolg'iz", robo == 0) { robo = 0; host.refreshScreen(this) })
                row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
                row.addView(Ui.chip(h, "🤖 Robo do'st", robo > 0) { robo = if (robo > 0) 0 else 2; host.refreshScreen(this) })
                b.addFull(row, 6)
                if (robo > 0) {
                    val lv = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
                    listOf("Robo yangi o'rganmoqda", "Robo yaxshi biladi", "Robo a'lochi").forEachIndexed { i, n ->
                        lv.addView(Ui.chip(h, n, robo == i + 1, Palette.good) { robo = i + 1; host.refreshScreen(this) })
                        lv.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
                    }
                    b.addFull(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(lv) }, 6)
                }
            }
        }

        // Rejim.
        b.addFull(section("Qayerda o'ynaymiz"), 16)
        val kr = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        val cur = allowedKind()
        for (k in PlayKind.entries) {
            if (k == PlayKind.AR && !arOk()) continue
            if (k == PlayKind.VIRTUAL && settings.stationaryOnly) continue
            kr.addView(Ui.chip(h, when (k) { PlayKind.AR -> "📷 Xonamda (AR)"; PlayKind.VIRTUAL -> "🌍 3D olam"; PlayKind.STATIONARY -> "🪑 Joyda turib" }, k == cur) {
                kind = k; settings = settings.copy(kind = k); MathStore.saveSettings(h, settings); host.refreshScreen(this)
            })
            kr.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        }
        b.addFull(HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(kr) }, 6)
        b.addFull(Ui.label(h, when (cur) {
            PlayKind.AR -> "Sahna va javoblar xonangiz poliga chiqadi. Yurib borib to'g'ri javob ustida turing. Kattalar yonida, bo'sh joyda o'ynang."
            PlayKind.VIRTUAL -> "Qahramoningizni joystik bilan yurgizing, to'g'ri javob ustida to'xtang. Ekranni surib atrofga qarang."
            PlayKind.STATIONARY -> "Yurish shart emas: javobni bosing yoki ovoz bilan ayting."
        }, 13f, Palette.textDim), 6)

        // Olamlar.
        val guest = room != null && !room.isHost
        for (w in World.entries) {
            val open = l.unlocked(w, settings.unlockAll)
            b.addFull(worldHeader(w, open), 20)
            val games = GameId.of(w)
            for (r in games.indices step 2) {
                val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
                for (k in 0..1) {
                    val g = games.getOrNull(r + k)
                    if (g == null) { row.addView(View(h), LinearLayout.LayoutParams(0, 1, 1f)); continue }
                    row.addView(gameTile(g, open && !guest), LinearLayout.LayoutParams(0, -2, 1f).apply { if (k == 0) marginEnd = h.dp(6) else marginStart = h.dp(6) })
                }
                b.addFull(row, 8)
            }
        }
        b.addFull(Ui.label(h, "Natijalar faqat shu telefonda saqlanadi. Reklama, xarid va begonalar bilan chat yo'q.", 12f, Palette.textDim).apply { gravity = Gravity.CENTER }, 22)
        return ScrollView(h).apply { addView(col) }
    }

    private fun section(s: String) = Ui.label(host, s, 15f, Palette.text, bold = true)

    private fun worldHeader(w: World, open: Boolean) = LinearLayout(host).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(14))
        background = rounded((w.color and 0x00FFFFFF) or 0x33000000, host.dp(18f), host.dp(1), (w.color and 0x00FFFFFF) or 0x88000000.toInt())
        val stars = learner.worldStars(w)
        addView(Ui.label(host, "${w.emoji} ${w.title}   ⭐ $stars/12", 18f, bold = true))
        addView(Ui.label(host, if (open) w.blurb else "🔒 Ochish uchun oldingi olamda 4 ta yulduz yig'ing", 13f, if (open) Palette.textDim else Palette.warn).apply { setPadding(0, host.dp(4), 0, 0) })
    }

    private fun gameTile(g: GameId, enabled: Boolean) = LinearLayout(host).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12))
        minimumHeight = host.dp(96)
        background = if (enabled) pressable(Palette.surface, host.dp(16f), host.dp(1), Palette.line) else rounded(Palette.surface, host.dp(16f))
        alpha = if (enabled) 1f else 0.5f
        val best = learner.best[g.num]; val lvl = learner.level[g.num]
        addView(Ui.label(host, "${g.emoji} ${g.title}", 15f, bold = true))
        addView(Ui.label(host, "⭐".repeat(best) + "☆".repeat(3 - best) + if (lvl > 0) "  ·  $lvl-daraja" else "  ·  yangi", 12f, Palette.textDim).apply { setPadding(0, host.dp(6), 0, 0) })
        if (enabled) { isClickable = true; setOnClickListener { start(g) } }
    }

    private fun start(g: GameId) {
        if (MathStore.secondsLeft(host) <= 0) {
            AlertDialog.Builder(host).setTitle("Bugungi vaqt tugadi")
                .setMessage("Ko'zlarga dam beraylik. Ota-ona panelida bugunga vaqt qo'shish mumkin.")
                .setPositiveButton("Yaxshi", null).setNeutralButton("Ota-ona") { _, _ -> parentGate() }.show()
            return
        }
        val k = allowedKind()
        val count = when (mode) {
            is PlayMode.Local -> maxOf(8, 4 * mode.players).let { it - it % mode.players }
            else -> if (robo > 0) 10 else 8
        }
        val cfg = MathConfig(g, learner.startLevel(g, settings.age), k, mode, if (room == null && mode !is PlayMode.Local) robo else 0, Random.nextLong(1, Long.MAX_VALUE / 4), count)
        host.open(MathGameScreen(host, cfg))
    }

    private fun onNet(m: Msg) {
        val r = room ?: return
        if (m.type != "mgo" || r.isHost || m.from != r.hostId) return
        val g = m["g"]?.toIntOrNull()?.let { n -> GameId.entries.firstOrNull { it.num == n } } ?: return
        val s = m["s"]?.toLongOrNull() ?: return
        val cfg = MathConfig(g, m["l"]?.toIntOrNull() ?: 1, allowedKind(), mode, 0, s, m["k"]?.toIntOrNull() ?: 8)
        host.open(MathGameScreen(host, cfg))
    }

    // ---------- Ota-ona ----------

    private fun parentGate() {
        val (q, a) = ParentGate.make(Random(System.nanoTime()))
        val input = EditText(host).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "Javob"; setTextColor(Color.BLACK) }
        AlertDialog.Builder(host).setTitle("Kattalar uchun").setMessage("Ota-ona paneliga kirish uchun hisoblang: $q")
            .setView(input)
            .setPositiveButton("Kirish") { _, _ -> if (input.text.toString().trim().toIntOrNull() == a) host.open(MathParentScreen(host)) else host.toast("Noto'g'ri") }
            .setNegativeButton("Bekor", null).show()
    }
}

/** Ota-ona paneli: yosh, kunlik vaqt, ovoz, rejim cheklovi, olamlarni ochish va o'zlashtirish hisoboti. */
class MathParentScreen(host: MainActivity) : Screen(host) {
    override val title = "Ota-ona paneli"

    override fun createView(): View {
        val h = host
        var s = MathStore.settings(h)
        fun save(n: ParentSettings) { s = n; MathStore.saveSettings(h, n); host.refreshScreen(this) }
        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, h.dp(80)) }
        col.addFull(header(h, "👪 Ota-ona paneli"))
        val b = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL; setPadding(h.dp(18), 0, h.dp(18), 0) }
        col.addFull(b)
        fun sec(t: String) = Ui.label(h, t, 15f, Palette.text, bold = true)
        fun chips(vararg items: Pair<String, Boolean>, onPick: (Int) -> Unit): View {
            val row = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
            items.forEachIndexed { i, (t, on) -> row.addView(Ui.chip(h, t, on) { onPick(i) }); row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1)) }
            return HorizontalScrollView(h).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        }

        b.addFull(sec("Bolaning yoshi (boshlang'ich daraja shunga qarab)"), 8)
        val ages = (4..14).toList()
        b.addFull(chips(*ages.map { "$it" to (it == s.age) }.toTypedArray()) { save(s.copy(age = ages[it])) }, 6)

        b.addFull(sec("Kunlik o'yin vaqti"), 18)
        val mins = listOf(15, 30, 45, 60, 90, 0)
        b.addFull(chips(*mins.map { (if (it == 0) "Cheklovsiz" else "$it daq") to (it == s.minutes) }.toTypedArray()) { save(s.copy(minutes = mins[it])) }, 6)
        if (s.minutes > 0) b.addFull(Ui.button(h, "Bugunga +15 daqiqa", primary = false) { MathStore.addExtra(h, 15); host.toast("Qo'shildi"); host.refreshScreen(this) }, 8)

        b.addFull(sec("Sozlamalar"), 18)
        b.addFull(Ui.chip(h, "🔊 Ovozli o'qituvchi", s.voice) { save(s.copy(voice = it)) }, 6)
        b.addFull(Ui.chip(h, "💬 Javobdan keyin tushuntirish matni", s.subtitles) { save(s.copy(subtitles = it)) }, 6)
        b.addFull(Ui.chip(h, "🪑 Faqat joyda turib (AR va yurish o'chiq)", s.stationaryOnly) { save(s.copy(stationaryOnly = it)) }, 6)
        b.addFull(Ui.chip(h, "🔓 Hamma olamlarni ochish", s.unlockAll) { save(s.copy(unlockAll = it)) }, 6)

        // Hisobot.
        val l = MathStore.learner(h)
        b.addFull(sec("Hisobot"), 22)
        val pct = if (l.answered > 0) l.correctTotal * 100 / l.answered else 0
        val today = if (l.secondsDay == MathStore.today()) l.secondsToday / 60 else 0
        val lines = ArrayList<String>()
        lines += "Yulduzlar: ${l.totalStars()} / ${GameId.entries.size * 3}"
        lines += "Javoblar: ${l.answered} ta, to'g'ri: $pct%, maslahat: ${l.hintsUsed} marta"
        lines += "Bugun o'ynadi: $today daqiqa"
        val weak = l.weakTopics().take(4); val strong = l.strongTopics().take(4)
        if (strong.isNotEmpty()) lines += "Yaxshi o'zlashtirgan: ${strong.joinToString(", ") { it.title.lowercase() }}"
        if (weak.isNotEmpty()) lines += "Mashq kerak: ${weak.joinToString(", ") { it.title.lowercase() }}"
        val errs = l.topErrors()
        if (errs.isNotEmpty()) lines += "Ko'p uchragan xatolar: ${errs.joinToString(", ") { "${it.first.title.lowercase()} (${it.second})" }}"
        b.addFull(Ui.label(h, lines.joinToString("\n"), 14f, Palette.textDim), 6)
        b.addFull(sec("Mavzular bo'yicha"), 16)
        for (t in Topic.entries) {
            val m = l.mastery[t.ordinal]
            if (m < 0f) continue
            b.addFull(bar(t.title, m), 6)
        }
        if (l.history.isNotEmpty()) {
            b.addFull(sec("Oxirgi o'yinlar"), 16)
            val dayNow = MathStore.today()
            for (r in l.history.takeLast(10).reversed()) {
                val ago = when (val d = dayNow - r.day) { 0 -> "bugun"; 1 -> "kecha"; else -> "$d kun oldin" }
                b.addFull(Ui.label(h, "$ago · ${r.game.emoji} ${r.game.title} · ${r.correct}/${r.total} · ${"⭐".repeat(r.stars)} · ${r.level}-daraja", 13f, Palette.textDim), 4)
            }
        }
        b.addFull(Ui.button(h, "Natijalarni o'chirish", primary = false) {
            AlertDialog.Builder(h).setTitle("Natijalarni o'chirish?").setMessage("Yulduzlar, darajalar va hisobot o'chadi.")
                .setPositiveButton("O'chirish") { _, _ -> MathStore.reset(h); host.refreshScreen(this) }.setNegativeButton("Bekor", null).show()
        }, 22)
        b.addFull(Ui.label(h, "Ilova bolaning ismi, rasmi yoki joylashuvini so'ramaydi va saqlamaydi. Natijalar shu telefonda qoladi.", 12f, Palette.textDim), 12)
        return ScrollView(h).apply { addView(col) }
    }

    private fun bar(name: String, v: Float): View = LinearLayout(host).apply {
        orientation = LinearLayout.VERTICAL
        addView(Ui.label(host, "$name — ${(v * 100).toInt()}%", 13f, Palette.text))
        val track = LinearLayout(host).apply { background = rounded(Palette.surfaceHi, host.dp(4f)) }
        val fill = View(host).apply { background = rounded(if (v >= 0.85f) Palette.good else if (v >= 0.6f) Palette.accent else Palette.warn, host.dp(4f)) }
        track.addView(fill, LinearLayout.LayoutParams(0, host.dp(8), v.coerceIn(0.02f, 1f)))
        track.addView(View(host), LinearLayout.LayoutParams(0, host.dp(8), (1f - v).coerceAtLeast(0f)))
        addView(track, LinearLayout.LayoutParams(-1, -2).apply { topMargin = host.dp(3) })
    }
}

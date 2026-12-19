package uz.m1.v5.car

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.car.CityData
import uz.m1.v5.net.Bots
import uz.m1.v5.net.ChatHub
import uz.m1.v5.net.NetHub
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Mashina ichidagi monitor (R-403), butun ekranga ochiladi:
 * haqiqiy brauzer, xarita va navigator, chat/kanal/guruh, ratsiya, bot yaratish, onlayn o'yinlar.
 * X-02: boshqa ilovani (APK) ishga tushirish yo'q. X-03: VPN yoki cheklovni chetlab o'tish yo'q.
 */
class Monitor(
    private val host: MainActivity,
    private val city: CityData,
    private val onRoute: (CityData.Place) -> Unit,
    private val onClose: () -> Unit,
    private val carPos: () -> Triple<Float, Float, Float>,
) {
    val root = FrameLayout(host).apply { setBackgroundColor(0xF5080B10.toInt()); isClickable = true }
    private val content = FrameLayout(host)
    private var web: WebView? = null
    private var map: MapView? = null
    private var radio: Radio? = null
    private var tab = 0
    private var chatOpen: ChatHub.Channel? = null
    private val chatListener: () -> Unit = { if (tab == 2) showTab(2) }
    var route: uz.m1.v5.kernel.car.Route? = null
        set(v) { field = v; map?.route = v; map?.invalidate() }

    private val tabs = listOf("🌐 Brauzer", "🗺 Navigator", "💬 Chat", "📻 Ratsiya", "🤖 Botlar", "🎮 O'yinlar")

    init {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(host.dp(8), host.dp(8), host.dp(8), host.dp(8)) }
        val tabRow = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.forEachIndexed { i, s ->
            tabRow.addView(Ui.chip(host, s, i == tab) { showTab(i); rebuildTabs(tabRow) }.apply { tag = i })
            tabRow.addView(View(host), LinearLayout.LayoutParams(host.dp(6), 1))
        }
        bar.addView(HorizontalScrollView(host).apply { isHorizontalScrollBarEnabled = false; addView(tabRow) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(Ui.button(host, "✕ Mashinaga", primary = false) { close() })
        col.addView(bar)
        col.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(col)
        ChatHub.init(host); Bots.init(host)
        ChatHub.addListener(chatListener)
        showTab(0)
    }

    private fun rebuildTabs(row: LinearLayout) {
        for (i in 0 until row.childCount) { val v = row.getChildAt(i); val t = v.tag as? Int ?: continue; (v as TextView).isSelected = t == tab; v.alpha = if (t == tab) 1f else 0.7f }
    }

    fun close() { radio?.stop(); radio = null; onClose() }

    fun release() { ChatHub.removeListener(chatListener); radio?.stop(); web?.destroy(); web = null }

    fun setPad(l: Int, t: Int, r: Int, b: Int) = root.setPadding(l, t, r, b)

    fun showTab(i: Int) {
        if (tab == 3 && i != 3) { radio?.stop(); radio = null }
        tab = i
        content.removeAllViews()
        content.addView(when (i) {
            0 -> browser()
            1 -> navigator()
            2 -> chat()
            3 -> radioTab()
            4 -> bots()
            else -> games()
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    fun tickMap() { val m = map ?: return; val (x, z, y) = carPos(); m.carX = x; m.carZ = z; m.carYaw = y; m.invalidate(); radio?.tick() }

    // ---------- Brauzer ----------
    @SuppressLint("SetJavaScriptEnabled")
    private fun browser(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(host.dp(8), 0, host.dp(8), host.dp(6)) }
        val w = web ?: WebView(host).also { wv ->
            with(wv.settings) {
                javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true; useWideViewPort = true; builtInZoomControls = true; displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            wv.webViewClient = object : WebViewClient() {}
            wv.webChromeClient = WebChromeClient()
            wv.loadUrl("https://www.google.com")
            web = wv
        }
        (w.parent as? ViewGroup)?.removeView(w)
        val url = EditText(host).apply {
            hint = "Sayt yoki qidiruv"; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); textSize = 15f
            background = rounded(Palette.surfaceHi, host.dp(18f)); setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(8))
            imeOptions = EditorInfo.IME_ACTION_GO
            setText(w.url ?: "")
            setOnEditorActionListener { v, _, _ -> go(v.text.toString()); true }
        }
        row.addView(Ui.button(host, "‹", primary = false) { if (w.canGoBack()) w.goBack() })
        row.addView(url, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = host.dp(6); rightMargin = host.dp(6) })
        row.addView(Ui.button(host, "Ochish") { go(url.text.toString()) })
        col.addView(row)
        val quick = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; setPadding(host.dp(8), 0, host.dp(8), host.dp(6)) }
        for ((n, u) in listOf("YouTube" to "https://m.youtube.com", "Musiqa" to "https://music.youtube.com", "Xarita" to "https://www.openstreetmap.org/#map=13/41.3111/69.2797", "O'yinlar" to "https://poki.com", "Ob-havo" to "https://www.meteoblue.com/uz/weather/today/tashkent_uzbekistan_1512569")) {
            quick.addView(Ui.chip(host, n, false) { w.loadUrl(u) }); quick.addView(View(host), LinearLayout.LayoutParams(host.dp(6), 1))
        }
        col.addView(HorizontalScrollView(host).apply { isHorizontalScrollBarEnabled = false; addView(quick) })
        col.addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    fun go(s: String) {
        val t = s.trim(); if (t.isEmpty()) return
        val u = if (t.startsWith("http")) t else if (t.contains('.') && !t.contains(' ')) "https://$t" else "https://www.google.com/search?q=" + java.net.URLEncoder.encode(t, "UTF-8")
        if (web == null) showTab(0)
        web?.loadUrl(u)
    }

    // ---------- Navigator ----------
    private fun navigator(): View {
        val fl = FrameLayout(host)
        val m = MapView(host, city, mini = false)
        val (x, z, y) = carPos(); m.carX = x; m.carZ = z; m.carYaw = y; m.route = route
        map = m
        fl.addView(m)
        val panel = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(10), host.dp(10), host.dp(10), host.dp(10)); background = rounded(0xEE151B26.toInt(), host.dp(16f)) }
        val q = EditText(host).apply {
            hint = "Qayerga? (masalan: Chorsu, Minor, Navoiy teatri)"; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); textSize = 15f
            background = rounded(Palette.surfaceHi, host.dp(14f)); setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8))
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val results = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        fun search() {
            results.removeAllViews()
            val hits = city.search(q.text.toString(), 6)
            if (hits.isEmpty()) results.addView(Ui.label(host, "Topilmadi. Boshqacha yozib ko'ring.", 13f, Palette.textDim))
            for (p in hits) results.addView(Ui.label(host, "📍 ${p.name}", 15f).apply {
                setPadding(host.dp(6), host.dp(8), host.dp(6), host.dp(8))
                setOnClickListener { onRoute(p); results.removeAllViews() }
            })
        }
        q.setOnEditorActionListener { _, _, _ -> search(); true }
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(q, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Ui.button(host, "Izlash") { search() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = host.dp(6) })
        panel.addView(row); panel.addView(results)
        panel.addView(Ui.label(host, "Xaritani bosib ham manzil tanlash mumkin. Surish — ikki barmoq bilan kattalashtirish.", 12f, Palette.textDim))
        m.onPick = { px, pz -> onRoute(CityData.Place("Tanlangan joy", px, pz, 1)) }
        fl.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply { setMargins(host.dp(10), host.dp(6), host.dp(10), 0) })
        fl.addView(Ui.button(host, "Mashinaga markazlash", primary = false) { m.follow = true; m.invalidate() }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { setMargins(host.dp(10), 0, 0, host.dp(26)) })
        return fl
    }

    // ---------- Chat, kanal, guruh ----------
    private fun chat(): View {
        val c = chatOpen
        return if (c != null && ChatHub.channels.containsKey(c.code)) chatRoom(c) else chatList()
    }

    private fun chatList(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(20)) }
        col.addView(Ui.label(host, "Kanal va guruhlar · ${if (NetHub.connected) "onlayn" else "ulanmoqda…"}", 13f, Palette.textDim))
        for (ch in ChatHub.channels.values) {
            val last = ch.lines.lastOrNull()
            col.addView(Ui.card(host, "${ch.name}${if (ch.unread > 0) "  (${ch.unread})" else ""}", "${ch.kind.label} · ${last?.let { "${it.name}: ${it.text}" } ?: "xabar yo'q"}", null, true) { chatOpen = ch; ch.unread = 0; showTab(2) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        }
        val name = EditText(host).apply { hint = "Kanal yoki guruh nomi / qo'shilish kodi"; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); background = rounded(Palette.surfaceHi, host.dp(14f)); setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8)) }
        col.addView(name, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(18) })
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Ui.button(host, "Kanalga qo'shilish") { val n = name.text.toString(); if (n.isNotBlank()) { chatOpen = ChatHub.joinChannel(n); showTab(2) } })
        row.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
        row.addView(Ui.button(host, "Guruh ochish", primary = false) { chatOpen = ChatHub.createGroup(name.text.toString()); showTab(2) })
        row.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
        row.addView(Ui.button(host, "Kod bilan", primary = false) { val k = name.text.toString().trim(); if (k.startsWith("guruh:") || k.startsWith("kanal:")) { chatOpen = ChatHub.joinByCode(k, "Guruh"); showTab(2) } else host.toast("Kod guruh: yoki kanal: bilan boshlanadi") })
        col.addView(HorizontalScrollView(host).apply { addView(row) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        if (NetHub.friends.isNotEmpty()) {
            col.addView(Ui.label(host, "Do'stlar (shaxsiy chat)", 13f, Palette.textDim).apply { setPadding(0, host.dp(18), 0, 0) })
            for (f in NetHub.friends.values) col.addView(Ui.label(host, "${if (f.online) "🟢" else "⚪"} ${f.name}", 16f).apply {
                setPadding(host.dp(4), host.dp(10), host.dp(4), host.dp(10)); setOnClickListener { chatOpen = ChatHub.direct(f.id, f.name); showTab(2) }
            })
        } else col.addView(Ui.label(host, "Do'st qo'shish: Do'stlar bo'limida havola, QR yoki yaqindagilar orqali.", 12f, Palette.textDim).apply { setPadding(0, host.dp(16), 0, 0) })
        return ScrollView(host).apply { addView(col) }
    }

    private fun chatRoom(c: ChatHub.Channel): View {
        c.unread = 0
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(12), 0, host.dp(12), host.dp(10)) }
        val top = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(Ui.button(host, "‹ Ro'yxat", primary = false) { chatOpen = null; showTab(2) })
        top.addView(Ui.label(host, "  ${c.name} · ${c.kind.label}", 16f, bold = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (c.kind != ChatHub.Kind.DIRECT) top.addView(Ui.button(host, "Ulashish", primary = false) {
            val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, "3D M1: \"${c.name}\" ga qo'shiling: ${c.link}\nKod: ${c.code}")
            host.startActivity(android.content.Intent.createChooser(i, "Ulashish"))
        })
        col.addView(top)
        val list = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        for (l in c.lines.takeLast(80)) {
            val mine = l.from == NetHub.myId && !l.bot
            list.addView(TextView(host).apply {
                text = if (mine) l.text else "${if (l.bot) "🤖 " else ""}${l.name}: ${l.text}"
                setTextColor(Color.WHITE); textSize = 15f
                background = rounded(if (mine) 0xFF2F5FA8.toInt() else if (l.bot) 0xFF3A2F5A.toInt() else Palette.surfaceHi, host.dp(14f))
                setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(6); gravity = if (mine) Gravity.END else Gravity.START })
        }
        if (c.lines.isEmpty()) list.addView(Ui.label(host, "Hali xabar yo'q. Birinchi bo'lib yozing!", 14f, Palette.textDim))
        val sv = ScrollView(host).apply { addView(list) }
        col.addView(sv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val input = EditText(host).apply { hint = "Xabar"; setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); background = rounded(Palette.surfaceHi, host.dp(18f)); setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10)); imeOptions = EditorInfo.IME_ACTION_SEND; setSingleLine() }
        fun send() { if (ChatHub.send(c, input.text.toString()) || input.text.isNotBlank()) { input.setText(""); showTab(2) } }
        input.setOnEditorActionListener { _, _, _ -> send(); true }
        row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Ui.button(host, "Yuborish") { send() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = host.dp(6) })
        col.addView(row)
        return col
    }

    // ---------- Ratsiya ----------
    @SuppressLint("ClickableViewAccessibility")
    private fun radioTab(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(20)) }
        val ch = chatOpen ?: ChatHub.channels.values.firstOrNull() ?: ChatHub.joinChannel("Toshkent haydovchilari")
        col.addView(Ui.label(host, "Kanal: ${ch.name}", 17f, bold = true))
        val pick = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in ChatHub.channels.values) { pick.addView(Ui.chip(host, c.name, c === ch) { chatOpen = c; showTab(3) }); pick.addView(View(host), LinearLayout.LayoutParams(host.dp(6), 1)) }
        col.addView(HorizontalScrollView(host).apply { addView(pick) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        val status = Ui.label(host, "Hech kim gapirmayapti", 15f, Palette.textDim)
        col.addView(status, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(24) })
        val r = Radio(ch).also { radio?.stop(); radio = it; it.start() }
        r.onSpeaker = { s -> host.runOnUiThread { status.text = if (s != null) "🔊 $s gapiryapti" else "Hech kim gapirmayapti"; status.setTextColor(if (s != null) Palette.good else Palette.textDim) } }
        val btn = TextView(host).apply {
            text = "BOSIB\nGAPIRING"; gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 20f; paint.isFakeBoldText = true
            background = rounded(0xFFD32F2F.toInt(), host.dp(90f))
        }
        btn.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!host.hasMic) { host.requestPerms(arrayOf(android.Manifest.permission.RECORD_AUDIO)) {}; return@setOnTouchListener true }
                    r.pressTalk(); v.alpha = 0.7f; status.text = "🎙 Siz gapiryapsiz…"; status.setTextColor(Palette.warn)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { r.releaseTalk(); v.alpha = 1f; status.text = "Hech kim gapirmayapti"; status.setTextColor(Palette.textDim) }
            }
            true
        }
        col.addView(btn, LinearLayout.LayoutParams(host.dp(180), host.dp(180)).apply { topMargin = host.dp(24) })
        col.addView(Ui.label(host, "Shu kanaldagi hamma onlayn foydalanuvchi eshitadi. Ovoz shifrlangan va saqlanmaydi.", 12f, Palette.textDim).apply { gravity = Gravity.CENTER; setPadding(0, host.dp(20), 0, 0) })
        return col
    }

    // ---------- Botlar ----------
    private fun bots(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(24)) }
        col.addView(Ui.label(host, "O'z botingizni yarating: u tanlangan kanal yoki guruhda kalit so'zlarga javob beradi. Bot shu telefonda, ilova ochiq bo'lganda ishlaydi.", 13f, Palette.textDim))
        for (b in Bots.bots) {
            val chName = ChatHub.channels[b.channel]?.name ?: "kanal yo'q"
            col.addView(Ui.card(host, "🤖 ${b.name}${if (b.on) "" else " (o'chiq)"}", "$chName · ${b.rules.size} qoida: " + b.rules.take(3).joinToString(", ") { it.first }, null, true) {
                b.on = !b.on; Bots.save(); showTab(4)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        }
        col.addView(Ui.label(host, "Yangi bot", 15f, bold = true).apply { setPadding(0, host.dp(18), 0, 0) })
        fun field(h: String) = EditText(host).apply { hint = h; setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); background = rounded(Palette.surfaceHi, host.dp(14f)); setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8)) }
        val name = field("Bot nomi (masalan: Yo'l yordamchisi)")
        val rules = field("Qoidalar, har qatorda: kalit so'z = javob\nsalom = Assalomu alaykum!\nnarx = Narxlar: ...").apply { minLines = 4 }
        col.addView(name, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        col.addView(rules, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        var target = ChatHub.channels.values.firstOrNull()?.code ?: ""
        val pick = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        fun refreshPick() {
            pick.removeAllViews()
            for (c in ChatHub.channels.values) { pick.addView(Ui.chip(host, c.name, c.code == target) { target = c.code; refreshPick() }); pick.addView(View(host), LinearLayout.LayoutParams(host.dp(6), 1)) }
        }
        refreshPick()
        col.addView(HorizontalScrollView(host).apply { addView(pick) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        col.addView(Ui.button(host, "Botni yaratish") {
            val n = name.text.toString().trim()
            val rs = rules.text.toString().lines().mapNotNull { l -> val i = l.indexOf('='); if (i <= 0) null else l.substring(0, i).trim() to l.substring(i + 1).trim() }.filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
            if (n.isEmpty() || rs.isEmpty() || target.isEmpty()) { host.toast("Nom, kamida bitta qoida va kanal kerak"); return@button }
            Bots.bots += Bots.Bot(n, target, rs.toMutableList()); Bots.save(); host.toast("Bot \"$n\" ishga tushdi"); showTab(4)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(12) })
        col.addView(Ui.label(host, "Har bot /vaqt va /yordam buyruqlarini ham biladi. Botni bosib yoqish/o'chirish mumkin.", 12f, Palette.textDim).apply { setPadding(0, host.dp(10), 0, 0) })
        return ScrollView(host).apply { addView(col) }
    }

    // ---------- O'yinlar ----------
    private fun games(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(24)) }
        col.addView(Ui.label(host, "Ilovadagi onlayn o'yinlar — do'stlar bilan yoki botga qarshi:", 13f, Palette.textDim))
        for ((id, n) in uz.m1.v5.net.GameNames.all) if (id != "mashina") col.addView(Ui.card(host, n, if (uz.m1.v5.games.Games.available(id)) "Ochish" else "tez orada", null, true) {
            host.open(uz.m1.v5.screens.GameStartScreen(host, id))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        col.addView(Ui.label(host, "Saytlardagi brauzer o'yinlari uchun Brauzer bo'limidagi \"O'yinlar\" tugmasini bosing.", 12f, Palette.textDim).apply { setPadding(0, host.dp(14), 0, 0) })
        col.addView(Ui.label(host, "Eslatma: monitor ichida boshqa ilovalarni (APK) ishga tushirib bo'lmaydi — Android buni ruxsat bermaydi. VPN yoki cheklovlarni chetlab o'tish ham yo'q.", 12f, Palette.textDim).apply { setPadding(0, host.dp(10), 0, 0) })
        return ScrollView(host).apply { addView(col) }
    }
}

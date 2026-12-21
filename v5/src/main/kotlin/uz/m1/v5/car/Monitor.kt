package uz.m1.v5.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
import uz.m1.v5.kernel.car.Geo
import uz.m1.v5.kernel.car.LatLon
import uz.m1.v5.kernel.car.UzNav
import uz.m1.v5.net.Bots
import uz.m1.v5.net.ChatHub
import uz.m1.v5.net.NetHub
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded

/** Xaritadagi "men": joy, yo'nalish (gradus, shimoldan soat mili bo'yicha), aniqlik (m), manba. */
data class MapPos(val at: LatLon?, val heading: Float, val accuracy: Float, val isCar: Boolean)

/**
 * Mashina monitori (Tesla uslubida): bir tomonda doim haqiqiy xarita (OpenStreetMap) va navigator paneli,
 * ikkinchi tomonda ilovalar — Navigator (qidiruv, yo'l, km, vaqt, yetib borish, burilishlar ro'yxati), YouTube, Brauzer,
 * Chat, Ratsiya, Botlar, O'yinlar. Telefon yotiq bo'lsa yonma-yon, tik bo'lsa ustma-ust.
 * X-02: boshqa ilovani (APK) ishga tushirish yo'q. X-03: VPN yoki cheklovni chetlab o'tish yo'q.
 */
class Monitor(
    private val host: MainActivity,
    @Suppress("unused") private val city: CityData,
    private val tiles: TileCache,
    private val nav: NavController,
    private val onClose: () -> Unit,
    private val position: () -> MapPos,
    private val sourceLabel: () -> String,
    private val onSourceToggle: () -> Unit,
    private val onPlaceCarHere: () -> Unit,
) {
    val root = FrameLayout(host).apply { setBackgroundColor(0xFF080B10.toInt()); isClickable = true }
    private val split = Split(host)
    private val mapPane = FrameLayout(host)
    private val map = RealMapView(host, tiles)
    private val banner = NavBanner(host, compact = true)
    private val recenter: TextView
    private val sourceChip: TextView
    private val appPane = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
    private val tabRow = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val content = FrameLayout(host)
    private var web: WebView? = null
    private var yt: WebView? = null
    private var radio: Radio? = null
    private var tab = -1
    private var chatOpen: ChatHub.Channel? = null
    private val chatListener: () -> Unit = { if (tab == T_CHAT) showTab(T_CHAT) }
    private var lastMap = 0L; private var lastSummary = 0L
    private var summary: TextView? = null
    private var results: List<NavController.Dest> = emptyList()
    private var query = ""

    private val tabs = listOf("🧭 Navigator", "▶ YouTube", "🌐 Brauzer", "💬 Chat", "📻 Ratsiya", "🤖 Botlar", "🎮 O'yinlar")

    init {
        // Xarita tomoni
        mapPane.clipToOutline = true
        mapPane.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, host.dp(18f)) }
        }
        mapPane.addView(map, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        banner.visibility = View.GONE
        mapPane.addView(banner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply { setMargins(host.dp(8), host.dp(8), host.dp(8), 0) })
        fun mapBtn(s: String, on: () -> Unit) = TextView(host).apply {
            text = s; gravity = Gravity.CENTER; textSize = 18f; setTextColor(0xFF1A1F27.toInt()); paint.isFakeBoldText = true
            background = pressable(0xF2FFFFFF.toInt(), host.dp(22f), host.dp(1), 0x33000000); elevation = host.dp(3f)
            setOnClickListener { on() }
        }
        recenter = mapBtn("◎") { map.recenter(); recenter.visibility = View.GONE }.apply { visibility = View.GONE }
        mapPane.addView(recenter, FrameLayout.LayoutParams(host.dp(44), host.dp(44), Gravity.BOTTOM or Gravity.START).apply { setMargins(host.dp(10), 0, 0, host.dp(26)) })
        val zoom = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        zoom.addView(mapBtn("+") { map.zoom = (map.zoom + 1).coerceAtMost(19.0); map.invalidate() }, LinearLayout.LayoutParams(host.dp(44), host.dp(44)))
        zoom.addView(mapBtn("−") { map.zoom = (map.zoom - 1).coerceAtLeast(3.0); map.invalidate() }, LinearLayout.LayoutParams(host.dp(44), host.dp(44)).apply { topMargin = host.dp(8) })
        mapPane.addView(zoom, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, host.dp(10), host.dp(26)) })
        sourceChip = TextView(host).apply {
            gravity = Gravity.CENTER; textSize = 13f; setTextColor(Color.WHITE); paint.isFakeBoldText = true
            background = pressable(0xE01A1F27.toInt(), host.dp(18f), host.dp(1), 0x55FFFFFF); setPadding(host.dp(14), 0, host.dp(14), 0); minHeight = host.dp(40)
            setOnClickListener { onSourceToggle(); text = sourceLabel() }
            text = sourceLabel()
        }
        mapPane.addView(sourceChip, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = host.dp(28) })
        map.onUserMove = { recenter.visibility = View.VISIBLE }
        map.onLongPress = { ll ->
            val d = NavController.Dest("Tanlangan joy", ll, String.format(java.util.Locale.US, "%.5f, %.5f", ll.lat, ll.lon))
            position().at?.let { from -> nav.routeTo(d, from, start = false) } ?: host.toast("Avval joyingiz aniqlansin")
            showTab(T_NAV)
        }
        // Ilovalar tomoni
        val bar = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(host.dp(6), host.dp(4), host.dp(6), host.dp(6)) }
        bar.addView(HorizontalScrollView(host).apply { isHorizontalScrollBarEnabled = false; addView(tabRow) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(TextView(host).apply {
            text = "✕ Haydash"; gravity = Gravity.CENTER; textSize = 14f; setTextColor(Color.WHITE); paint.isFakeBoldText = true
            background = pressable(0xFF2E7D32.toInt(), host.dp(18f)); setPadding(host.dp(14), 0, host.dp(14), 0); minHeight = host.dp(44)
            setOnClickListener { close() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = host.dp(6) })
        appPane.addView(bar)
        appPane.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        split.addView(mapPane); split.addView(appPane)
        root.addView(split, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        ChatHub.init(host); Bots.init(host)
        ChatHub.addListener(chatListener)
        nav.onChange = { if (tab == T_NAV) showTab(T_NAV) }
        showTab(T_NAV)
    }

    private fun rebuildTabs() {
        tabRow.removeAllViews()
        tabs.forEachIndexed { i, s ->
            tabRow.addView(TextView(host).apply {
                text = s; gravity = Gravity.CENTER; textSize = 14f
                setTextColor(if (i == tab) Color.WHITE else Palette.textDim)
                background = pressable(if (i == tab) Palette.accent else Palette.surfaceHi, host.dp(18f), host.dp(1), if (i == tab) Palette.accent else Palette.line)
                setPadding(host.dp(14), 0, host.dp(14), 0); minHeight = host.dp(44)
                setOnClickListener { showTab(i) }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = host.dp(6) })
        }
    }

    fun close() { radio?.stop(); radio = null; hideKeyboard(); onClose() }

    /** Ekran yopilganda: video va audio to'xtaydi. */
    fun pauseMedia() {
        for (w in listOfNotNull(web, yt)) { w.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(v){v.pause()})", null); w.onPause() }
        radio?.stop(); radio = null
    }

    fun resumeMedia() { web?.onResume(); yt?.onResume() }

    fun release() {
        ChatHub.removeListener(chatListener); nav.onChange = null; radio?.stop()
        web?.destroy(); web = null; yt?.destroy(); yt = null
    }

    fun setPad(l: Int, t: Int, r: Int, b: Int) = root.setPadding(l + host.dp(6), t + host.dp(6), r + host.dp(6), b + host.dp(6))

    fun showTab(i: Int) {
        if (tab == T_RADIO && i != T_RADIO) { radio?.stop(); radio = null }
        tab = i
        rebuildTabs()
        summary = null
        content.removeAllViews()
        content.addView(when (i) {
            T_NAV -> navigator()
            T_YT -> youtube()
            T_WEB -> browser()
            T_CHAT -> chat()
            T_RADIO -> radioTab()
            T_BOTS -> bots()
            else -> games()
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /** Har kadrda (monitor ochiq bo'lsa): xarita va navigator holati. */
    fun tick() {
        val now = System.currentTimeMillis()
        val p = position()
        map.me = p.at; map.meHeading = p.heading; map.meAccuracy = p.accuracy; map.meIsCar = p.isCar
        map.route = nav.route; map.routeAlong = nav.state?.along ?: 0.0; map.dest = nav.dest?.at
        map.headingUp = nav.active
        if (now - lastMap > 33) { lastMap = now; map.invalidate() }
        val st = nav.state
        val show = nav.active && st != null
        banner.visibility = if (show) View.VISIBLE else View.GONE
        if (show) banner.state = st
        if (now - lastSummary > 1000) {
            lastSummary = now
            summary?.text = summaryText()
            sourceChip.text = sourceLabel()
        }
        radio?.tick()
    }

    private fun summaryText(): String {
        val r = nav.route ?: return ""
        val st = nav.state
        val dist = st?.remaining ?: r.length
        val sec = st?.remainingSec ?: r.duration
        return "${UzNav.duration(sec)} · ${UzNav.distance(dist)} · yetib borish ${etaClock(sec)}"
    }

    private fun hideKeyboard() {
        (host.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(root.windowToken, 0)
    }

    // ---------- Navigator ----------

    private fun field(hint: String) = EditText(host).apply {
        this.hint = hint; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); textSize = 15f
        background = rounded(Palette.surfaceHi, host.dp(16f)); setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
    }

    private fun row(title: String, sub: String, right: String, onClick: () -> Unit) = LinearLayout(host).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = pressable(Palette.surface, host.dp(14f), host.dp(1), Palette.line)
        setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
        val txt = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        txt.addView(Ui.label(host, title, 16f, bold = true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        if (sub.isNotBlank()) txt.addView(Ui.label(host, sub, 12f, Palette.textDim).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        addView(txt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (right.isNotEmpty()) addView(Ui.label(host, right, 13f, Palette.accent).apply { setPadding(host.dp(8), 0, 0, 0) })
        setOnClickListener { onClick() }
    }

    private fun lp(top: Int = 8) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(top) }

    private fun navigator(): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(10), host.dp(4), host.dp(10), host.dp(24)) }
        val r = nav.route
        val d = nav.dest
        if (nav.busy) col.addView(Ui.label(host, "Yo'l hisoblanmoqda…", 15f, Palette.warn), lp(6))
        if (r != null && d != null) {
            // Yo'l kartasi: ko'rib chiqish yoki yo'lda
            val card = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; background = rounded(0xFF10261A.toInt(), host.dp(18f), host.dp(1), 0xFF2E7D32.toInt()); setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(14)) }
            card.addView(Ui.label(host, "📍 ${d.name}", 19f, bold = true))
            if (d.detail.isNotBlank()) card.addView(Ui.label(host, d.detail, 12f, Palette.textDim))
            val s = Ui.label(host, summaryText(), 17f, 0xFF7EE2A8.toInt(), bold = true).apply { setPadding(0, host.dp(8), 0, 0) }
            summary = s
            card.addView(s)
            card.addView(Ui.label(host, if (r.source == "oflayn") "Internet yo'q: yo'l o'yindagi Toshkent xaritasi bo'yicha (taxminiy vaqt)." else "Haqiqiy yo'l: OpenStreetMap ma'lumotlari, OSRM. Vaqt tirbandliksiz hisoblangan.", 11f, Palette.textDim).apply { setPadding(0, host.dp(4), 0, 0) })
            val btns = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, host.dp(10), 0, 0) }
            if (nav.preview) {
                btns.addView(Ui.button(host, "▶ Boshlash") { nav.start(); hideKeyboard() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                btns.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
                btns.addView(Ui.button(host, "Bekor", primary = false) { nav.cancel() })
            } else {
                btns.addView(Ui.button(host, "■ Yo'lni to'xtatish", primary = false) { nav.cancel() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                btns.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
                btns.addView(Ui.button(host, if (nav.voice) "🔊" else "🔇", primary = false) { nav.voice = !nav.voice; showTab(T_NAV) })
            }
            card.addView(btns)
            col.addView(card, lp(4))
            // Burilishlar ro'yxati
            col.addView(Ui.label(host, "Burilishlar", 14f, Palette.textDim).apply { setPadding(host.dp(4), host.dp(14), 0, host.dp(2)) })
            val cur = nav.state?.next
            for (st in r.steps) {
                val now = st === cur
                val line = LinearLayout(host).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(host.dp(10), host.dp(8), host.dp(10), host.dp(8))
                    if (now) background = rounded(0xFF1E3A5F.toInt(), host.dp(12f))
                }
                line.addView(Ui.label(host, NavBanner.glyph(st.arrow), 22f, if (now) Color.WHITE else Palette.accent).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(host.dp(36), ViewGroup.LayoutParams.WRAP_CONTENT))
                line.addView(Ui.label(host, UzNav.action(st), 14f, if (now) Color.WHITE else Palette.text), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                if (st.distance > 0 && st.type != "arrive") line.addView(Ui.label(host, UzNav.distance(st.distance), 12f, Palette.textDim))
                col.addView(line, lp(2))
            }
            return ScrollView(host).apply { addView(col) }
        }
        // Qidiruv
        val q = field("Qayerga boramiz? (manzil, joy, ko'cha)").apply { imeOptions = EditorInfo.IME_ACTION_SEARCH; setText(query) }
        val list = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val me = position().at
        fun fill(items: List<NavController.Dest>, title: String) {
            list.removeAllViews()
            if (items.isEmpty()) { list.addView(Ui.label(host, if (query.isEmpty()) "Manzilni yozing yoki xaritani bosib turing." else "Topilmadi. Boshqacha yozib ko'ring.", 13f, Palette.textDim), lp(10)); return }
            list.addView(Ui.label(host, title, 13f, Palette.textDim), lp(10))
            for (p in items) {
                val dist = me?.let { UzNav.distance(Geo.dist(it, p.at)) } ?: ""
                list.addView(row(p.name, p.detail, dist) {
                    hideKeyboard()
                    val from = position().at ?: run { host.toast("Joyingiz hali aniqlanmadi"); return@row }
                    nav.routeTo(p, from, start = false)
                }, lp(6))
            }
        }
        fun search() {
            query = q.text.toString().trim()
            if (query.isEmpty()) { fill(nav.recent(), "So'nggi manzillar"); return }
            hideKeyboard()
            nav.search(query, position().at) { items, final -> results = items; if (tab == T_NAV) fill(items, if (final) "Natijalar" else "O'yin xaritasidan (internetdan qidirilmoqda…)") }
        }
        q.setOnEditorActionListener { _, _, _ -> search(); true }
        val top = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(q, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(Ui.button(host, "Izlash") { search() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = host.dp(6) })
        col.addView(top, lp(2))
        val quick = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        for (s in listOf("Yoqilg'i quyish shoxobchasi", "Kafe", "Dorixona", "Bozor", "Chorsu", "Amir Temur xiyoboni")) {
            quick.addView(TextView(host).apply {
                text = s; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Palette.text)
                background = pressable(Palette.surfaceHi, host.dp(16f), host.dp(1), Palette.line); setPadding(host.dp(12), 0, host.dp(12), 0); minHeight = host.dp(38)
                setOnClickListener { q.setText(s); search() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = host.dp(6) })
        }
        col.addView(HorizontalScrollView(host).apply { isHorizontalScrollBarEnabled = false; addView(quick) }, lp(8))
        col.addView(row("📍 Mashinani haqiqiy joyimga qo'yish", "GPS bo'yicha: Toshkent xaritasi ichida bo'lsangiz", "") { onPlaceCarHere() }, lp(10))
        col.addView(list)
        if (query.isNotEmpty() && results.isNotEmpty()) fill(results, "Natijalar") else fill(nav.recent(), "So'nggi manzillar")
        return ScrollView(host).apply { addView(col) }
    }

    // ---------- YouTube va brauzer ----------

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWeb(url: String): WebView = WebView(host).also { wv ->
        with(wv.settings) {
            javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true; useWideViewPort = true; builtInZoomControls = true; displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        wv.webViewClient = object : WebViewClient() {}
        wv.webChromeClient = WebChromeClient()
        wv.loadUrl(url)
    }

    private fun webPane(w: WebView, quickLinks: List<Pair<String, String>>, hint: String, search: (String) -> String): View {
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        (w.parent as? ViewGroup)?.removeView(w)
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(host.dp(4), 0, host.dp(4), host.dp(6)) }
        val url = field(hint).apply { imeOptions = EditorInfo.IME_ACTION_GO }
        fun go() { val t = url.text.toString().trim(); if (t.isNotEmpty()) { w.loadUrl(search(t)); hideKeyboard() } }
        url.setOnEditorActionListener { _, _, _ -> go(); true }
        row.addView(Ui.button(host, "‹", primary = false) { if (w.canGoBack()) w.goBack() })
        row.addView(url, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = host.dp(6); rightMargin = host.dp(6) })
        row.addView(Ui.button(host, "Ochish") { go() })
        col.addView(row)
        if (quickLinks.isNotEmpty()) {
            val quick = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; setPadding(host.dp(4), 0, host.dp(4), host.dp(6)) }
            for ((n, u) in quickLinks) quick.addView(TextView(host).apply {
                text = n; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Palette.text)
                background = pressable(Palette.surfaceHi, host.dp(16f), host.dp(1), Palette.line); setPadding(host.dp(12), 0, host.dp(12), 0); minHeight = host.dp(38)
                setOnClickListener { w.loadUrl(u) }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = host.dp(6) })
            col.addView(HorizontalScrollView(host).apply { isHorizontalScrollBarEnabled = false; addView(quick) })
        }
        col.addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    private fun youtube(): View {
        val w = yt ?: makeWeb("https://m.youtube.com").also { yt = it }
        w.onResume()
        return webPane(w, listOf("Bosh sahifa" to "https://m.youtube.com", "Musiqa" to "https://music.youtube.com", "O'zbek qo'shiqlari" to "https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode("o'zbek qo'shiqlari 2026", "UTF-8")),
            "YouTube'dan qidirish") { t -> "https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode(t, "UTF-8") }
    }

    private fun browser(): View {
        val w = web ?: makeWeb("https://www.google.com").also { web = it }
        w.onResume()
        return webPane(w, listOf("Google" to "https://www.google.com", "Kun.uz" to "https://kun.uz", "Ob-havo" to "https://www.meteoblue.com/uz/weather/today/tashkent_uzbekistan_1512569", "O'yinlar" to "https://poki.com"),
            "Sayt yoki qidiruv") { t -> toUrl(t) }
    }

    private fun toUrl(s: String) = if (s.startsWith("http")) s else if (s.contains('.') && !s.contains(' ')) "https://$s" else "https://www.google.com/search?q=" + java.net.URLEncoder.encode(s, "UTF-8")

    /** Ovoz bilan: "och youtube", "och kun.uz". */
    fun go(s: String) {
        val t = s.trim(); if (t.isEmpty()) return
        if (t.contains("youtube") || t.contains("yutub")) { showTab(T_YT); return }
        showTab(T_WEB)
        web?.loadUrl(toUrl(t))
    }

    /** Ikki bo'lakli joylashuv: yotiq — yonma-yon (xarita 46%), tik — ustma-ust (xarita 42%). */
    private class Split(ctx: Context) : ViewGroup(ctx) {
        private val gap = (8 * ctx.resources.displayMetrics.density).toInt()
        private fun exact(v: Int) = MeasureSpec.makeMeasureSpec(v.coerceAtLeast(0), MeasureSpec.EXACTLY)
        override fun onMeasure(wm: Int, hm: Int) {
            val w = MeasureSpec.getSize(wm); val h = MeasureSpec.getSize(hm)
            setMeasuredDimension(w, h)
            if (childCount < 2) return
            val a = getChildAt(0); val b = getChildAt(1)
            if (w > h) { val mw = (w * 0.46f).toInt(); a.measure(exact(mw), exact(h)); b.measure(exact(w - mw - gap), exact(h)) }
            else { val mh = (h * 0.42f).toInt(); a.measure(exact(w), exact(mh)); b.measure(exact(w), exact(h - mh - gap)) }
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            if (childCount < 2) return
            val a = getChildAt(0); val c = getChildAt(1)
            a.layout(0, 0, a.measuredWidth, a.measuredHeight)
            if (r - l > b - t) c.layout(a.measuredWidth + gap, 0, a.measuredWidth + gap + c.measuredWidth, c.measuredHeight)
            else c.layout(0, a.measuredHeight + gap, c.measuredWidth, a.measuredHeight + gap + c.measuredHeight)
        }
    }

    companion object {
        const val T_NAV = 0; const val T_YT = 1; const val T_WEB = 2; const val T_CHAT = 3; const val T_RADIO = 4; const val T_BOTS = 5; const val T_GAMES = 6

        fun etaClock(sec: Double): String {
            val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.SECOND, sec.toInt()) }
            return String.format(java.util.Locale.US, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
        }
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
            col.addView(Ui.card(host, "${ch.name}${if (ch.unread > 0) "  (${ch.unread})" else ""}", "${ch.kind.label} · ${last?.let { "${it.name}: ${it.text}" } ?: "xabar yo'q"}", null, true) { chatOpen = ch; ch.unread = 0; showTab(T_CHAT) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        }
        val name = EditText(host).apply { hint = "Kanal yoki guruh nomi / qo'shilish kodi"; setSingleLine(); setTextColor(Color.WHITE); setHintTextColor(Palette.textDim); background = rounded(Palette.surfaceHi, host.dp(14f)); setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8)) }
        col.addView(name, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(18) })
        val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Ui.button(host, "Kanalga qo'shilish") { val n = name.text.toString(); if (n.isNotBlank()) { chatOpen = ChatHub.joinChannel(n); showTab(T_CHAT) } })
        row.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
        row.addView(Ui.button(host, "Guruh ochish", primary = false) { chatOpen = ChatHub.createGroup(name.text.toString()); showTab(T_CHAT) })
        row.addView(View(host), LinearLayout.LayoutParams(host.dp(8), 1))
        row.addView(Ui.button(host, "Kod bilan", primary = false) { val k = name.text.toString().trim(); if (k.startsWith("guruh:") || k.startsWith("kanal:")) { chatOpen = ChatHub.joinByCode(k, "Guruh"); showTab(T_CHAT) } else host.toast("Kod guruh: yoki kanal: bilan boshlanadi") })
        col.addView(HorizontalScrollView(host).apply { addView(row) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = host.dp(8) })
        if (NetHub.friends.isNotEmpty()) {
            col.addView(Ui.label(host, "Do'stlar (shaxsiy chat)", 13f, Palette.textDim).apply { setPadding(0, host.dp(18), 0, 0) })
            for (f in NetHub.friends.values) col.addView(Ui.label(host, "${if (f.online) "🟢" else "⚪"} ${f.name}", 16f).apply {
                setPadding(host.dp(4), host.dp(10), host.dp(4), host.dp(10)); setOnClickListener { chatOpen = ChatHub.direct(f.id, f.name); showTab(T_CHAT) }
            })
        } else col.addView(Ui.label(host, "Do'st qo'shish: Do'stlar bo'limida havola, QR yoki yaqindagilar orqali.", 12f, Palette.textDim).apply { setPadding(0, host.dp(16), 0, 0) })
        return ScrollView(host).apply { addView(col) }
    }

    private fun chatRoom(c: ChatHub.Channel): View {
        c.unread = 0
        val col = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL; setPadding(host.dp(12), 0, host.dp(12), host.dp(10)) }
        val top = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(Ui.button(host, "‹ Ro'yxat", primary = false) { chatOpen = null; showTab(T_CHAT) })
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
        fun send() { if (ChatHub.send(c, input.text.toString()) || input.text.isNotBlank()) { input.setText(""); showTab(T_CHAT) } }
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
        for (c in ChatHub.channels.values) { pick.addView(Ui.chip(host, c.name, c === ch) { chatOpen = c; showTab(T_RADIO) }); pick.addView(View(host), LinearLayout.LayoutParams(host.dp(6), 1)) }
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
                b.on = !b.on; Bots.save(); showTab(T_BOTS)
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
            Bots.bots += Bots.Bot(n, target, rs.toMutableList()); Bots.save(); host.toast("Bot \"$n\" ishga tushdi"); showTab(T_BOTS)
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

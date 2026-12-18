package uz.m1.browser

import android.Manifest
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import uz.m1.core.AddressInput

class MainActivity : ComponentActivity(), TabHost, SpaceHost {
    private lateinit var store: Store
    private lateinit var prefs: Prefs
    private val tabs = mutableListOf<Tab>()
    private lateinit var current: Tab
    val currentTab get() = current
    override val activity get() = this
    private var space: SpaceScreen? = null
    /** 2D rejimda ilova ustidagi virtual qo'l. */
    private var overlay: SpaceScreen? = null
    private val dialogs = ArrayList<AlertDialog>()

    private lateinit var root: FrameLayout
    private lateinit var safe: FrameLayout
    private lateinit var column: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var address: EditText
    private lateinit var lock: ImageView
    private lateinit var reload: ImageButton
    private lateinit var progress: ProgressBar
    private lateinit var back: ImageButton
    private lateinit var forward: ImageButton
    private lateinit var hand: ImageButton
    private lateinit var tabCount: TextView
    /** Manzil qatori ostidagi aqlli takliflar. */
    private lateinit var hintsBox: LinearLayout
    private var entries: List<uz.m1.core.Omni.Entry> = emptyList()

    private var videoView: View? = null
    private var videoCallback: WebChromeClient.CustomViewCallback? = null
    private var immersive = false

    private var permissionResult: ((Boolean) -> Unit)? = null
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        val done = permissionResult
        permissionResult = null
        // Joylashuvda taxminiy ruxsatning o'zi ham yetarli.
        val ok = if (Manifest.permission.ACCESS_COARSE_LOCATION in r) r.values.any { it } else r.values.all { it }
        done?.invoke(ok && r.isNotEmpty())
    }
    private val screenGrant = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data; if (r.resultCode == RESULT_OK && d != null) { Recorder.start(this, r.resultCode, d); toast("Video yozilmoqda. To‘xtatish: bildirishnomani bosing yoki Yana → Video studiya") } else toast("Ruxsat berilmadi")
    }
    /** Video studiya: ekranni yozishni boshlash yoki to'xtatish. */
    override fun recordScreen() {
        if (Recorder.running) { Recorder.stop(this); toast("Video saqlandi: Galereya → Movies / 3D M1"); return }
        val go = { screenGrant.launch(getSystemService(android.media.projection.MediaProjectionManager::class.java).createScreenCaptureIntent()) }
        if (Build.VERSION.SDK_INT >= 33) withPermissions(Manifest.permission.POST_NOTIFICATIONS) { go() } else go()
    }
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        fileCallback = null
    }
    private val modelPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@registerForActivityResult
        readModel(uri)
    }
    private var videoDone: ((Uri) -> Unit)? = null
    private val videoPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val done = videoDone; videoDone = null
        r.data?.data?.let { done?.invoke(it) }
    }
    /** Telefondagi videoni tanlash: faqat tanlangan fayl o'qiladi, ruxsat kerak emas. */
    fun pickVideo(done: (Uri) -> Unit) {
        videoDone = done
        runCatching { videoPicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")) }.onFailure { toast("Fayl tanlash ilovasi topilmadi") }
    }
    private var siteRequest: Pair<PermissionRequest, AlertDialog>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(this)
        prefs = Prefs(this)
        PrivateProfile.purge()
        buildUi()

        val (saved, index) = prefs.loadTabs()
        saved.mapTo(tabs) { Tab(false, it.url, it.title, it.desktop) }
        if (tabs.isEmpty()) tabs += Tab(false)
        select(tabs[index.coerceIn(tabs.indices)])
        if (savedInstanceState == null) openFrom(intent)
        if (!prefs.onboarded && intent?.action != Intent.ACTION_VIEW) root.post { welcome() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })
    }

    /** O'yin ochiq bo'lsa, klaviatura va geympad o'yinni boshqaradi. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean = space?.gameView?.takeIf { currentFocus !is android.widget.EditText }?.key(e) == true || super.dispatchKeyEvent(e)
    override fun dispatchGenericMotionEvent(e: android.view.MotionEvent): Boolean = space?.gameView?.stick(e) == true || super.dispatchGenericMotionEvent(e)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** Birinchi ochilish: tushuntirish, kalibrovka va mashqlar. */
    private fun welcome() {
        AlertDialog.Builder(this).setTitle("3D M1 ga xush kelibsiz")
            .setMessage("Bu brauzerni qo‘lingiz bilan, ekranga tegmasdan boshqarasiz. Boshlash uchun ikki qadam:\n\n1. Kalibrovka, 30 soniya: telefon qo‘lingizga moslashadi.\n2. Mashq, 2 daqiqa: bosish, ushlash, ikki qo‘l, bosh harakati.\n\nTelefonni stolga tik qo‘ying, kamera qo‘l va yuzingizni ko‘rib tursin, xona yorug‘ bo‘lsin.")
            .setPositiveButton("Boshlash") { _, _ -> withCamera { enterSpace { s -> if (!s.cameraOn) s.cameraStart(); s.calibrationSheet { s.tutorSheet() } } } }
            .setNegativeButton("Keyinroq") { _, _ -> prefs.onboarded = true }
            .setCancelable(false).open()
    }

    private fun openFrom(intent: Intent?) {
        val uri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        if (uri.scheme == "http" || uri.scheme == "https") newTab(false, uri.toString())
        // Do'st yuborgan o'yin taklifi: m1oyin://j/KOD — fazoga kirib, shu xonaga o'zi ulanadi.
        if (uri.scheme == "m1oyin") enterSpace { s -> if (s.net.join(uri.toString())) s.netSheet() }
    }

    override fun onStop() {
        super.onStop()
        space?.stop(); overlay?.stop(); pullNote()
        current.web?.onPause()
        saveTabs()
        CookieManager.getInstance().flush()
    }

    override fun onStart() {
        super.onStart()
        if (!current.home) current.web?.onResume()
        space?.start(); overlay?.start()
    }

    override fun onDestroy() {
        space?.destroy(); overlay?.destroy()
        tabs.forEach { it.web?.destroy() }
        store.close()
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND && space == null) freeze(keep = 1)
    }

    // ---------- Interfeys ----------

    private fun buildUi() {
        root = FrameLayout(this).apply { setBackgroundColor(Palette.bg) }
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        lock = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER }
        address = EditText(this).apply {
            hint = "Qidiruv yoki sayt manzili"
            setHintTextColor(Palette.muted)
            setTextColor(Palette.text)
            textSize = 16f
            background = null
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setSelectAllOnFocus(true)
            setPadding(0, 0, dp(8), 0)
            setOnFocusChangeListener { _, focused ->
                setText(if (focused) current.url.takeUnless { current.home }.orEmpty() else shownAddress())
                if (focused) { selectAll(); entries = if (current.private) emptyList() else store.entries() } else hints("")
            }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(e: android.text.Editable?) { if (hasFocus()) hints(e?.toString().orEmpty()) }
            })
            setOnEditorActionListener { _, action, event ->
                val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
                if (action == EditorInfo.IME_ACTION_GO || enter) { go(text.toString()); true } else false
            }
        }
        reload = iconButton(R.drawable.ic_reload, "Qayta yuklash") {
            if (current.progress < 100 && current.error == null) current.web?.stopLoading() else reloadPage()
        }
        val field = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Palette.raised, dp(24))
            addView(lock, LinearLayout.LayoutParams(dp(44), dp(48)))
            addView(address, LinearLayout.LayoutParams(0, dp(48), 1f))
            addView(reload, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        topBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(4), dp(6))
            addView(field, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(iconButton(R.drawable.ic_menu, "Menyu") { showMenu() }, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(Palette.amber)
            progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        }
        content = FrameLayout(this).apply { isFocusableInTouchMode = true }

        back = iconButton(R.drawable.ic_back, "Orqaga") { goBack() }
        forward = iconButton(R.drawable.ic_forward, "Oldinga") { goForward() }
        hand = iconButton(R.drawable.ic_hand, "Qo‘l bilan boshqarish") { toggleHand() }
        tabCount = label("1", 14f).apply {
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        bottomBar = LinearLayout(this).apply {
            val buttons = listOf(
                back, forward, iconButton(R.drawable.ic_home, "Bosh sahifa") { goHome() }, hand,
                iconButton(R.drawable.ic_space, "3D rejim") { enterSpace { s -> if (!prefs.calibration.done && prefs.cameraExplained) s.calibrationSheet { s.tutorSheet() } } },
            )
            for (b in buttons) addView(b, LinearLayout.LayoutParams(0, dp(52), 1f))
            addView(FrameLayout(context).apply {
                background = ripple(null, 24)
                contentDescription = "Tablar"
                setOnClickListener { showTabs() }
                addView(tabCount, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
            }, LinearLayout.LayoutParams(0, dp(52), 1f))
        }

        column.addView(topBar, LinearLayout.LayoutParams(MATCH, WRAP))
        column.addView(progress, LinearLayout.LayoutParams(MATCH, dp(3)))
        hintsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setBackgroundColor(Palette.bg); elevation = dp(4).toFloat() }
        column.addView(hintsBox, LinearLayout.LayoutParams(MATCH, WRAP))
        column.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        column.addView(bottomBar, LinearLayout.LayoutParams(MATCH, WRAP))

        safe = FrameLayout(this)
        safe.addView(column, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(safe, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(safe) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    (if (space == null) WindowInsetsCompat.Type.ime() else 0),
            )
            space?.keyboard((insets.getInsets(WindowInsetsCompat.Type.ime()).bottom - b.bottom).coerceAtLeast(0))
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun shownAddress(): String {
        if (current.home) return ""
        val url = current.url ?: return ""
        return Uri.parse(url).host?.removePrefix("www.") ?: url
    }

    private fun refresh() {
        val t = current
        if (!address.isFocused) address.setText(shownAddress())
        val secure = t.url?.startsWith("https://") == true
        lock.setImageResource(
            when {
                t.home -> R.drawable.ic_search
                t.private && secure && t.error == null -> R.drawable.ic_mask
                secure && t.error == null -> R.drawable.ic_lock
                else -> R.drawable.ic_warning
            },
        )
        lock.imageTintList = ColorStateList.valueOf(if (t.home || secure && t.error == null) Palette.muted else Palette.red)
        val loading = !t.home && t.progress < 100 && t.error == null
        progress.progress = t.progress
        progress.visibility = if (immersive) View.GONE else if (loading) View.VISIBLE else View.INVISIBLE
        reload.visibility = if (t.home) View.GONE else View.VISIBLE
        reload.setImageResource(if (loading) R.drawable.ic_close else R.drawable.ic_reload)
        reload.contentDescription = if (loading) "To‘xtatish" else "Qayta yuklash"
        back.alpha = if (t.home) 0.35f else 1f
        forward.alpha = if (canForward()) 1f else 0.35f
        val count = tabs.size.toString()
        tabCount.text = count
        tabCount.background = rounded(Color.TRANSPARENT, dp(7)).apply { setStroke(dp(2), Palette.text) }
        val bar = if (t.private) Palette.private else Palette.bg
        root.setBackgroundColor(bar)
        updateHandButton()
    }

    private fun updateHandButton() {
        hand.imageTintList = ColorStateList.valueOf(if (overlay != null) Palette.amber else Palette.text)
    }

    private fun mount(t: Tab): View? = when {
        t.home -> homeView(t)
        t.error != null -> errorView(t, t.error!!)
        else -> t.web
    }

    /** Joriy tab holatiga mos ko'rinishni qo'yadi: bosh sahifa, xato yoki sayt. */
    private fun render() {
        space?.let { it.sync(current); return }
        val wanted = mount(current) ?: return
        if (content.childCount != 1 || content.getChildAt(0) !== wanted) {
            content.removeAllViews()
            (wanted.parent as? ViewGroup)?.removeView(wanted)
            content.addView(wanted, FrameLayout.LayoutParams(MATCH, MATCH))
        }
    }

    private fun homeView(t: Tab): View = ScrollView(this).apply {
        isFillViewport = true
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(24), dp(8), dp(24))
            fun heading(s: String) = addView(label(s, 14f, Palette.muted).apply {
                setPadding(dp(16), dp(20), dp(16), dp(4))
            })
            addView(label(if (t.private) "Maxfiy tab" else "3D M1", 28f).apply {
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setPadding(dp(16), 0, dp(16), dp(4))
            })
            addView(label(
                if (t.private) "Tarix yozilmaydi. Maxfiy tablar yopilganda ularning cookie fayllari o‘chadi. Yuklab olingan fayllar qoladi."
                else "Manzil yozing yoki pastdagi kub tugmasi bilan 3D rejimga o‘ting.",
                15f, Palette.muted,
            ).apply { setPadding(dp(16), 0, dp(16), dp(8)) })
            if (t.private) return@apply
            // Tezkor amallar: bir bosishda.
            addView(LinearLayout(context).apply {
                setPadding(dp(8), dp(8), dp(8), 0)
                for ((name, act) in listOf<Pair<String, () -> Unit>>("🧊 3D" to { enterSpace() }, "🎮 O‘yinlar" to { enterSpace { it.gamesSheet() } }, "🌈 Dunyo" to { enterSpace { it.lookSheet() } }, "🧱 Qurish" to { enterSpace { it.openClassic(0) } })) addView(label(name, 14f).apply {
                    gravity = Gravity.CENTER; background = ripple(rounded(Palette.raised, dp(18)), 18); setPadding(dp(6), dp(10), dp(6), dp(10)); setOnClickListener { act() }
                }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
            })
            // Ko'p ochiladigan saytlar: har saytdan bitta katak.
            val top = uz.m1.core.Omni.top(store.entries(), 8)
            if (top.isNotEmpty()) {
                heading("Tez-tez ochiladi")
                top.chunked(4).forEach { line -> addView(LinearLayout(context).apply {
                    setPadding(dp(8), 0, dp(8), 0)
                    for (e in line) addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; background = ripple(null, 14); setPadding(0, dp(8), 0, dp(8)); setOnClickListener { focus(t); loadHere(e.url) }
                        val h = uz.m1.core.Omni.host(e.url)
                        addView(label(h.take(1).uppercase(), 22f).apply { gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = rounded(TILES[(h.hashCode() and 0x7fffffff) % TILES.size], dp(16)) }, LinearLayout.LayoutParams(dp(52), dp(52)))
                        addView(label(h.substringBeforeLast('.').substringAfterLast('.').ifEmpty { h }, 12f, Palette.muted).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(2), dp(4), dp(2), 0) }, LinearLayout.LayoutParams(MATCH, WRAP))
                    }, LinearLayout.LayoutParams(0, WRAP, 1f))
                    repeat(4 - line.size) { addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
                }) }
            }
            val open = tabs.filter { it !== t && !it.home && !it.private }
            if (open.isNotEmpty()) { heading("Ochiq tablar"); open.take(4).forEach { o -> addView(row(o.title, uz.m1.core.Omni.host(o.url.orEmpty()), { select(o) })) } }
            val marks = store.bookmarks().take(8)
            val recent = store.history(8)
            if (marks.isNotEmpty()) {
                heading("Xatcho‘plar")
                marks.forEach { p -> addView(row(p.title, p.url, { focus(t); loadHere(p.url) })) }
            }
            if (recent.isNotEmpty()) {
                heading("Yaqinda ochilgan")
                recent.forEach { p -> addView(row(p.title, p.url, { focus(t); loadHere(p.url) })) }
            }
        })
    }

    private companion object Tiles { val TILES = listOf(0xFF2B6CB0.toInt(), 0xFF2F855A.toInt(), 0xFF9C4221.toInt(), 0xFF6B46C1.toInt(), 0xFFB83280.toInt(), 0xFF2C7A7B.toInt(), 0xFF975A16.toInt()) }

    private fun errorView(t: Tab, message: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(32), dp(16), dp(32), dp(16))
        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_warning)
            imageTintList = ColorStateList.valueOf(Palette.amber)
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        addView(label(message, 16f).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(16)) })
        addView(Button(context).apply {
            text = "Qayta yuklash"
            isAllCaps = false
            setOnClickListener { focus(t); reloadPage() }
        }, LinearLayout.LayoutParams(WRAP, dp(52)))
    }

    // ---------- Tablar va yurish ----------

    private fun select(tab: Tab) {
        if (::current.isInitialized && current !== tab && space == null) current.web?.onPause()
        current = tab
        tab.usedAt = System.currentTimeMillis()
        if (tab.private) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!tab.home && tab.web == null && tab.error == null) revive(tab)
        tab.web?.onResume()
        freeze(keep = 4)
        render()
        space?.front(tab)
        refresh()
    }

    /** Muzlatilgan yoki qayta ochilgan tab sahifasini tiklaydi. */
    private fun revive(tab: Tab) {
        val web = createWebView(this, tab, prefs, this)
        tab.web = web
        if (tab.media != null) { showMedia(tab); return }
        val restored = tab.state?.let { web.restoreState(it) }
        tab.state = null
        if (restored == null) tab.url?.let { web.loadUrl(it) }
    }

    /** Xotira uchun faqat so'nggi [keep] ta tab jonli turadi, qolgani holatini saqlab yopiladi. */
    private fun freeze(keep: Int) {
        tabs.filter { it.web != null && it !== current && space?.windowFor(it) == null }.sortedByDescending { it.usedAt }.drop(keep - 1).forEach { t ->
            t.state = Bundle().also { t.web?.saveState(it) }
            t.web?.destroy()
            t.web = null
        }
    }

    private fun newTab(private: Boolean, url: String? = null) {
        if (private && !PrivateProfile.supported) {
            toast("Maxfiy tab uchun Play Market’dan Android System WebView’ni yangilang")
            return
        }
        val tab = Tab(private)
        tabs += tab
        select(tab)
        if (url != null) loadHere(url)
        saveTabs()
    }

    private fun closeTab(tab: Tab) {
        val i = tabs.indexOf(tab)
        if (i < 0) return
        tabs.removeAt(i)
        if (tabs.isEmpty()) tabs += Tab(false)
        space?.remove(tab)
        if (tab === current) {
            hideVideo()
            select(tabs[i.coerceAtMost(tabs.lastIndex)])
        }
        (tab.web?.parent as? ViewGroup)?.removeView(tab.web)
        if (tab.private) tab.web?.clearCache(true)
        tab.web?.destroy()
        tab.web = null
        if (tab.private && tabs.none { it.private }) PrivateProfile.wipe()
        refresh()
        saveTabs()
    }

    private fun saveTabs() {
        val normal = tabs.filter { !it.private && it.media == null }
        prefs.saveTabs(
            normal.map { SavedTab(it.url.takeUnless { _ -> it.home }, it.title, it.desktop) },
            normal.indexOf(current).coerceAtLeast(0),
        )
    }

    /** Yozilayotgan matnga: ochish, tarix va xatcho'plardagi mos saytlar, qidirish. */
    private fun hints(q: String) {
        hintsBox.removeAllViews(); val l = if (q.isBlank()) emptyList() else uz.m1.core.Omni.hints(q, entries)
        hintsBox.visibility = if (l.isEmpty()) View.GONE else View.VISIBLE
        for (h in l) hintsBox.addView(row((when (h.kind) { uz.m1.core.Omni.Kind.GO -> "↗  "; uz.m1.core.Omni.Kind.SEARCH -> "🔎  "; else -> "🕘  " }) + h.title, if (h.kind == uz.m1.core.Omni.Kind.SITE) uz.m1.core.Omni.host(h.url) else null, { hideKeyboard(); hints(""); loadHere(h.url) }))
    }

    private fun go(text: String) {
        hints("")
        val url = AddressInput.toUrl(text) ?: return
        hideKeyboard()
        loadHere(url)
    }

    private fun loadHere(url: String) {
        val t = current
        t.clearError()
        t.media = null
        t.isolate = false
        t.home = false
        t.url = url
        t.title = url
        t.progress = 5
        val web = t.web ?: createWebView(this, t, prefs, this).also { t.web = it }
        web.onResume()
        web.loadUrl(url)
        render()
        refresh()
    }

    private fun reloadPage() {
        val t = current
        if (t.home) return
        val failed = t.errorUrl
        t.clearError()
        val web = t.web
        when {
            web == null -> revive(t)
            t.media != null && !t.isolate -> showMedia(t)
            !failed.isNullOrEmpty() -> web.loadUrl(failed)
            else -> web.reload()
        }
        render()
        refresh()
    }

    private fun goHome() {
        hideKeyboard()
        current.home = true
        current.web?.onPause()
        render()
        refresh()
    }

    private fun canForward() = if (current.home) current.url != null else current.web?.canGoForward() == true

    private fun goForward() {
        val t = current
        if (t.home && t.url != null) {
            t.home = false
            select(t)
        } else if (t.web?.canGoForward() == true) {
            t.clearError()
            t.web?.goForward()
            render()
        }
    }

    private fun goBack() {
        when {
            videoView != null -> hideVideo()
            immersive -> setFullPage(false)
            space?.back() == true || overlay?.back() == true -> Unit
            address.isFocused -> hideKeyboard()
            current.home -> if (space != null) leave() else moveTaskToBack(true)
            current.web?.canGoBack() == true -> {
                current.clearError()
                current.web?.goBack()
                render()
            }
            else -> goHome()
        }
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(address.windowToken, 0)
        content.requestFocus()
    }

    private fun setFullPage(on: Boolean) {
        immersive = on
        topBar.visibility = if (on) View.GONE else View.VISIBLE
        bottomBar.visibility = if (on || space != null) View.GONE else View.VISIBLE
        val bars = WindowCompat.getInsetsController(window, root)
        if (on) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
        refresh()
    }

    // ---------- Qo'l kuzatuvi ----------

    private fun toggleHand() {
        hideKeyboard()
        if (overlay != null) { closeOverlay(); return }
        withCamera {
            if (space != null || overlay != null) return@withCamera
            val o = SpaceScreen(this, prefs, flat = true)
            overlay = o
            safe.addView(o, FrameLayout.LayoutParams(MATCH, MATCH))
            o.whenSized { if (overlay === o) { o.start(); o.cameraStart(); if (!prefs.calibration.done) toast("Aniqroq ishlashi uchun 3D rejimda kalibrovka qiling") } }
            updateHandButton()
        }
    }
    private fun closeOverlay() {
        val o = overlay ?: return
        overlay = null; o.destroy(); safe.removeView(o); updateHandButton()
    }

    private fun explainCamera(go: () -> Unit) {
        if (prefs.cameraExplained) { go(); return }
        AlertDialog.Builder(this)
            .setTitle("Qo‘l va yuz kuzatuvi")
            .setMessage(
                "Ilova kamera orqali qo‘lingizni, bosh burilishingiz va mimikangizni o‘qiydi. Tasvir faqat telefonning o‘zida ishlanadi: " +
                    "saqlanmaydi, hech qayerga yuborilmaydi, kimligingiz aniqlanmaydi. Yuz kuzatuvini sozlamalardan o‘chirish mumkin. " +
                    "Kamera yoniqligi ekranda doim yozib turiladi va bir bosishda o‘chadi.",
            )
            .setPositiveButton("Kamerani yoqish") { _, _ -> prefs.cameraExplained = true; go() }
            .setNegativeButton("Hozir emas", null)
            .open()
    }

    private fun permissionDenied(message: String) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Sozlamalarni ochish") { _, _ ->
                startActivity(Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null),
                ))
            }
            .setNegativeButton("Yopish", null).open()
    }

    private fun withPermissions(vararg names: String, done: (Boolean) -> Unit) {
        val missing = names.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        when {
            missing.isEmpty() -> done(true)
            permissionResult != null -> done(false)
            else -> { permissionResult = done; permissions.launch(missing.toTypedArray()) }
        }
    }

    // ---------- Menyu va ro'yxatlar ----------

    private fun showMenu() {
        hideKeyboard()
        val t = current
        val page = t.url?.takeIf { !t.home && it.startsWith("http") }
        val items = mutableListOf<Pair<String, () -> Unit>>()
        items += "Yangi tab" to { newTab(false) }
        items += "Yangi maxfiy tab" to { newTab(true) }
        if (space != null) items += "Tablar (${tabs.size})" to { showTabs() }
        if (page != null) {
            val marked = store.isBookmarked(page)
            items += (if (marked) "Xatcho‘pni olib tashlash" else "Xatcho‘pga qo‘shish") to {
                if (marked) store.removeBookmark(page) else store.addBookmark(page, t.title)
                toast(if (marked) "Olib tashlandi" else "Xatcho‘pga qo‘shildi")
            }
            items += "Ulashish" to {
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, page), null,
                ))
            }
            items += (if (t.desktop) "Mobil ko‘rinish" else "Kompyuter ko‘rinishi") to {
                t.desktop = !t.desktop
                t.web?.let { applyDesktop(it, t.desktop) }
                reloadPage()
            }
            items += "To‘liq ekran" to { setFullPage(true); toast("Chiqish uchun “orqaga”ni bosing") }
        }
        items += "Xatcho‘plar" to { showBookmarks() }
        items += "Tarix" to { showHistory() }
        items += "Yuklamalar" to { showDownloads() }
        items += "Sozlamalar" to { showSettings() }
        AlertDialog.Builder(this)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.open()
    }

    private class Item(
        val title: String, val subtitle: String?, val open: () -> Unit,
        val actionLabel: String? = null, val action: (() -> Unit)? = null,
    )

    /** Yopish tugmali ro'yxat; element o'chirilganda ro'yxat joyida yangilanadi. */
    private fun showList(
        title: String, empty: String, extra: Pair<String, () -> Unit>? = null, load: () -> List<Item>,
    ) {
        lateinit var dialog: AlertDialog
        var data = load()
        val blank = label(empty, 15f, Palette.muted).apply { setPadding(dp(24), dp(16), dp(24), dp(16)) }
        val list = ListView(this).apply { divider = null }
        fun sync() {
            blank.visibility = if (data.isEmpty()) View.VISIBLE else View.GONE
            list.visibility = if (data.isEmpty()) View.GONE else View.VISIBLE
        }
        val adapter = object : BaseAdapter() {
            override fun getCount() = data.size
            override fun getItem(i: Int) = data[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, old: View?, parent: ViewGroup): View {
                val it = data[i]
                val action = it.action
                return row(it.title, it.subtitle, { dialog.dismiss(); it.open() },
                    if (action == null) null else Triple(R.drawable.ic_close, it.actionLabel.orEmpty()) {
                        action()
                        data = load()
                        notifyDataSetChanged()
                        sync()
                    })
            }
        }
        list.adapter = adapter
        sync()
        val box = FrameLayout(this).apply {
            setPadding(dp(8), dp(8), dp(8), 0)
            addView(list); addView(blank)
        }
        val b = AlertDialog.Builder(this).setTitle(title).setView(box).setPositiveButton("Yopish", null)
        if (extra != null) b.setNeutralButton(extra.first) { _, _ -> extra.second() }
        dialog = b.create()
        present(dialog)
    }

    private fun showTabs() {
        hideKeyboard()
        showList("Tablar", "", "Yangi tab" to { newTab(false) }) {
            val seen = HashSet<String>(); val dup = tabs.filter { !it.home && it.url != null && !seen.add(it.url!!) && it !== current }
            (if (dup.isEmpty()) emptyList() else listOf(Item("✨ Bir xil ${dup.size} ta tabni yopish", "Har sahifadan bittasi qoladi", { dup.toList().forEach(::closeTab); toast("Bir xil tablar yopildi") }))) +
            // Bir saytdagi tablar yonma-yon: tartibli ko'rinadi.
            tabs.sortedWith(compareBy({ if (it.home) "" else uz.m1.core.Omni.host(it.url.orEmpty()) }, { tabs.indexOf(it) })).map { t ->
                val name = if (t.home) "Bosh sahifa" else t.title
                Item(
                    (if (t === current) "• " else "") + name,
                    (if (t.private) "Maxfiy" else null) ?: t.url.takeUnless { t.home },
                    { select(t) }, "Tabni yopish", { closeTab(t) },
                )
            }
        }
    }

    private fun showBookmarks() = showList("Xatcho‘plar", "Xatcho‘p yo‘q. Sahifani menyudan qo‘shing.") {
        store.bookmarks().map { p -> Item(p.title, p.url, { loadHere(p.url) }, "O‘chirish", { store.removeBookmark(p.url) }) }
    }

    private fun showHistory() = showList(
        "Tarix", "Tarix bo‘sh.",
        "Hammasini o‘chirish" to {
            confirm("Butun tarix o‘chirilsinmi?", "O‘chirish") { store.clearHistory(); render() }
        },
    ) {
        store.history().map { p -> Item(p.title, p.url, { loadHere(p.url) }, "O‘chirish", { store.forget(p.url) }) }
    }

    private fun showDownloads() {
        val manager = getSystemService(DownloadManager::class.java)
        showList("Yuklamalar", "Yuklama yo‘q.") {
            val out = mutableListOf<Item>()
            manager.query(DownloadManager.Query())?.use { c ->
                fun col(n: String) = c.getColumnIndexOrThrow(n)
                while (c.moveToNext()) {
                    val id = c.getLong(col(DownloadManager.COLUMN_ID))
                    val done = c.getLong(col(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = c.getLong(col(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val finished = c.getInt(col(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
                    val state = when (c.getInt(col(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_SUCCESSFUL -> android.text.format.Formatter.formatFileSize(this, total)
                        DownloadManager.STATUS_FAILED -> "Yuklanmadi"
                        DownloadManager.STATUS_PAUSED -> "Aloqa kutilmoqda"
                        else -> if (total > 0) "Yuklanmoqda, ${done * 100 / total}%" else "Yuklanmoqda"
                    }
                    out += Item(
                        c.getString(col(DownloadManager.COLUMN_TITLE)) ?: "Fayl", state,
                        { if (finished) openDownload(manager, id) else toast(state) },
                        if (finished) "Faylni o‘chirish" else "Bekor qilish",
                        { manager.remove(id) },
                    )
                }
            }
            out
        }
    }

    private fun openDownload(manager: DownloadManager, id: Long) {
        val uri = manager.getUriForDownloadedFile(id)
        if (uri == null) { toast("Fayl topilmadi"); return }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, manager.getMimeTypeForDownloadedFile(id))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: ActivityNotFoundException) {
            toast("Bu faylni ochadigan ilova yo‘q")
        }
    }

    private fun showSettings() {
        // Qo'l, masofa va grafika sozlamalari 3D rejimning "Yana" menyusida.
        val names = arrayOf("Uchinchi tomon cookie fayllari", "Qo‘l modelini GPU’da ishlatish")
        val values = booleanArrayOf(prefs.thirdPartyCookies, prefs.gpu)
        AlertDialog.Builder(this).setTitle("Sozlamalar")
            .setMultiChoiceItems(names, values) { _, i, on ->
                if (i == 0) {
                    prefs.thirdPartyCookies = on
                    tabs.forEach { t -> t.web?.let { w ->
                        (if (t.private) PrivateProfile.cookies() else CookieManager.getInstance())
                            .setAcceptThirdPartyCookies(w, on)
                    } }
                } else {
                    prefs.gpu = on
                    space?.let { if (it.cameraOn) it.cameraStart() }; overlay?.cameraStart()
                }
            }
            .setNeutralButton("Sayt ma’lumotlarini o‘chirish") { _, _ ->
                confirm("Cookie va sayt ma’lumotlari o‘chirilsinmi? Saytlardagi akkauntlardan chiqasiz.", "O‘chirish") {
                    CookieManager.getInstance().removeAllCookies(null)
                    WebStorage.getInstance().deleteAllData()
                    WebView(this).apply { clearCache(true); destroy() }
                    toast("O‘chirildi")
                }
            }
            .setPositiveButton("Yopish", null).open()
    }

    private fun confirm(message: String, yes: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton(yes) { _, _ -> action() }.setNegativeButton("Bekor qilish", null).open()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---------- 3D rejim ----------

    private fun enterSpace(then: (SpaceScreen) -> Unit = {}) {
        hideKeyboard()
        if (space != null) return
        val hands = overlay != null
        closeOverlay()
        content.removeAllViews()
        val s = SpaceScreen(this, prefs)
        space = s
        content.addView(s, FrameLayout.LayoutParams(MATCH, MATCH))
        bottomBar.visibility = View.GONE
        // Ekran o'lchami ma'lum bo'lgach oynalar joylanadi.
        s.whenSized {
            if (space !== s) return@whenSized
            s.sync(current)
            // Avvalgi tablar ham fazoda: yaqinlari jonli, qolganlari surat bo'lib turadi.
            val few = prefs.layout == uz.m1.core.Layout.FOCUS
            tabs.filter { it !== current && !it.home && it.private == current.private }.sortedByDescending { it.usedAt }.take(if (few) 2 else 29).forEach { t -> t.web?.onResume(); s.show(t) }
            s.start()
            s.arrange(undoable = false)
            if (prefs.mode != uz.m1.core.SpaceMode.SCREEN) s.setMode(prefs.mode)
            if (s.mode != uz.m1.core.SpaceMode.WORLD && (hands || prefs.cameraExplained && granted(Manifest.permission.CAMERA))) s.cameraStart()
            then(s)
        }
        refresh()
    }

    override fun leave() {
        if (space == null) { closeOverlay(); return }
        val s = space ?: return
        pullNote(); fullScreen(false)
        s.layer.windows.forEach { it.body.removeAllViews() }
        s.destroy()
        space = null
        content.removeAllViews()
        bottomBar.visibility = View.VISIBLE
        ViewCompat.requestApplyInsets(root)
        tabs.filter { it !== current }.forEach { it.web?.onPause() }
        select(current)
    }

    override fun contentFor(tab: Tab): View {
        if (!tab.home && tab.error == null && tab.web == null) revive(tab)
        // Bosh sahifa har yangilashda qayta qurilmaydi.
        val shown = space?.windowFor(tab)?.body?.getChildAt(0)
        if (tab.home && shown is ScrollView) return shown
        return mount(tab)!!
    }
    override fun focus(tab: Tab) { if (tab !== current && tab in tabs) select(tab) }
    override fun close(tab: Tab) = closeTab(tab)
    override fun openTab(url: String?): Tab { newTab(current.private, url); return current }
    override fun pageMenu() = showMenu()
    override fun say(text: String) = toast(text)

    override fun openMedia(find: PageFind, opener: Tab) {
        when (find.kind) {
            PageFind.Kind.MODEL -> fetchModel(find.url)
            PageFind.Kind.LINK -> newTab(opener.private, find.url)
            else -> {
                val note = find.kind == PageFind.Kind.NOTE
                if (note) tabs.firstOrNull { it.media?.kind == PageFind.Kind.NOTE }?.let { select(it); return }
                val t = Tab(opener.private, if (note) "about:blank" else find.url, find.label.ifBlank { if (find.kind == PageFind.Kind.IMAGE) "Rasm" else "Video" })
                t.media = find; t.isolate = find.kind == PageFind.Kind.LIVE_VIDEO; t.opener = opener.url
                t.web = createWebView(this, t, prefs, this)
                tabs += t
                showMedia(t)
                select(t)
                // Media oynasi kichikroq va asosiy oynadan oldinda turadi.
                space?.windowFor(t)?.let { v -> v.window.height = .17f; v.window.width = .24f; space?.layer?.requestLayout() }
            }
        }
    }

    private fun showMedia(t: Tab) {
        val m = t.media ?: return
        val web = t.web ?: return
        web.settings.mediaPlaybackRequiresUserGesture = false
        // Asl sahifa manzili asos qilinadi: ko'p saytlar faylni faqat o'z sahifasidan so'raganga beradi.
        if (m.kind == PageFind.Kind.NOTE) web.loadDataWithBaseURL(null, Media.note(prefs.note), "text/html", "utf-8", null) else if (t.isolate) web.loadUrl(m.url) else web.loadDataWithBaseURL(t.opener, Media.page(m), "text/html", "utf-8", t.opener)
    }

    override fun onConfigurationChanged(c: android.content.res.Configuration) { super.onConfigurationChanged(c); hideKeyboard() }

    override fun pickModel() {
        runCatching { modelPicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")) }.onFailure { toast("Fayl tanlash ilovasi topilmadi") }
    }

    private fun readModel(uri: Uri) = loadModel(uri.lastPathSegment?.substringAfterLast('/') ?: "Model") { contentResolver.openInputStream(uri)!! }

    private fun fetchModel(url: String) = loadModel(Uri.parse(url).lastPathSegment ?: "Model") {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        check(c.responseCode == 200) { "server ${c.responseCode} javob berdi" }
        c.inputStream
    }

    private fun loadModel(name: String, open: () -> java.io.InputStream) {
        if (space == null) enterSpace()
        Thread {
            val r = runCatching {
                open().use { s ->
                    val out = java.io.ByteArrayOutputStream(); val b = ByteArray(65536)
                    while (true) { val n = s.read(b); if (n < 0) break; out.write(b, 0, n); check(out.size() <= 60_000_000) { "fayl 60 MB dan katta" } }
                    out.toByteArray()
                }
            }
            runOnUiThread { if (!isDestroyed) r.onSuccess { space?.loadModel(name.removeSuffix(".glb"), it) }.onFailure { toast("Model yuklanmadi: ${it.message ?: "aloqa xatosi"}") } }
        }.start()
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
    override fun withNearby(done: (Boolean) -> Unit) {
        val need = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 31) { need += Manifest.permission.BLUETOOTH_SCAN; need += Manifest.permission.BLUETOOTH_ADVERTISE; need += Manifest.permission.BLUETOOTH_CONNECT } else need += Manifest.permission.ACCESS_FINE_LOCATION
        if (Build.VERSION.SDK_INT >= 33) need += Manifest.permission.NEARBY_WIFI_DEVICES
        withPermissions(*need.toTypedArray()) { ok -> done(ok) }
    }
    override fun withCamera(done: () -> Unit) = explainCamera { withPermissions(Manifest.permission.CAMERA) { ok -> if (ok) done() else permissionDenied("Qo‘l kuzatuvi uchun kamera ruxsati kerak.") } }

    private fun audio() = getSystemService(android.media.AudioManager::class.java)

    /** Buyruqni bajaradi va uni bekor qiladigan amalni qaytaradi. */
    override fun command(c: Command): (() -> Unit)? {
        val t = current; val web = t.web
        when (c) {
            Command.BACK -> if (!t.home && web?.canGoBack() == true) { t.clearError(); web.goBack(); render(); return { web.goForward() } } else if (!t.home) { goHome(); return { focus(t); goForward() } }
            Command.FORWARD -> if (canForward()) { val home = t.home; goForward(); return { if (home) goHome() else web?.goBack() } }
            Command.SCROLL_DOWN, Command.SCROLL_UP -> if (!t.home && web != null) {
                val down = c == Command.SCROLL_DOWN
                web.evaluateJavascript("scrollBy({top:innerHeight*${if (down) .75 else -.75},behavior:'smooth'})", null)
            }
            Command.RELOAD -> reloadPage()
            Command.HOME -> if (!t.home) { goHome(); return { focus(t); goForward() } }
            Command.NEW_TAB -> { newTab(t.private); val n = current; return { closeTab(n) } }
            Command.NEXT_TAB -> if (tabs.size > 1) { select(tabs[(tabs.indexOf(t) + 1) % tabs.size]); return { focus(t) } }
            Command.PREV_TAB -> if (tabs.size > 1) { select(tabs[(tabs.indexOf(t) + tabs.size - 1) % tabs.size]); return { focus(t) } }
            Command.SWITCH -> root.post { if (space == null) enterSpace() else leave() }
            Command.VOLUME_UP, Command.VOLUME_DOWN -> audio().adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, if (c == Command.VOLUME_UP) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
            Command.MUTE -> audio().adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_TOGGLE_MUTE, android.media.AudioManager.FLAG_SHOW_UI)
            Command.PLAY_PAUSE -> web?.evaluateJavascript("(function(){var v=Array.from(document.querySelectorAll('video,audio'));var on=v.filter(function(e){return !e.paused});if(on.length)on.forEach(function(e){e.pause()});else if(v[0])v[0].play()})()", null)
            // Faqat o'zimiz to'xtatgan video qaytganda davom etadi.
            Command.PAUSE -> web?.evaluateJavascript("document.querySelectorAll('video').forEach(function(e){if(!e.paused){e.pause();e.m1=1}})", null)
            Command.PLAY -> web?.evaluateJavascript("document.querySelectorAll('video').forEach(function(e){if(e.m1){e.m1=0;e.play()}})", null)
            Command.GAMES -> { val s = space; if (s != null) s.gamesSheet() else root.post { enterSpace { it.gamesSheet() } } }
            Command.SHOW_ALL -> space?.let { s -> tabs.filter { !it.home && it.private == t.private && s.windowFor(it) == null }.take(30 - s.layer.childCount).forEach(s::show) }
            else -> Unit
        }
        return null
    }

    /** Dialog ham qo'l bilan bosilishi uchun ro'yxatda turadi. */
    private fun AlertDialog.Builder.open(): AlertDialog = create().also(::present)
    private fun present(d: AlertDialog) { dialogs += d; d.setOnDismissListener { dialogs -= d }; d.show() }
    override fun topWindow(): android.view.Window = dialogs.lastOrNull { it.isShowing }?.window ?: window
    override fun load(url: String) = loadHere(url)
    override fun park(tab: Tab) { tab.state = Bundle().also { tab.web?.saveState(it) }; (tab.web?.parent as? ViewGroup)?.removeView(tab.web); tab.web?.destroy(); tab.web = null }
    override fun withMicrophone(done: () -> Unit) = withPermissions(Manifest.permission.RECORD_AUDIO) { ok -> if (ok) done() else permissionDenied("Ovozli yozish uchun mikrofon ruxsati kerak.") }
    override fun fullScreen(on: Boolean) {
        if (immersive || videoView != null) return
        topBar.visibility = if (on) View.GONE else View.VISIBLE
        progress.visibility = if (on) View.GONE else View.INVISIBLE
        val bars = WindowCompat.getInsetsController(window, root)
        if (on) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
        if (!on) refresh()
    }

    // ---------- Havo klaviaturasi ----------

    fun hideIme() { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow((currentFocus ?: root).windowToken, 0) }
    /** Mashina ekranidagi sayt yozayotgan bo'lsa, matn o'shanga boradi. */
    var typeInto: WebView? = null
    fun typeText(t: String) {
        val f = currentFocus
        typeInto?.let { Media.insert(it, t); return }
        if (f is EditText) { val a = minOf(f.selectionStart, f.selectionEnd).coerceAtLeast(0); val b = maxOf(f.selectionStart, f.selectionEnd).coerceAtLeast(0); f.text.replace(a, b, t) }
        else current.web?.let { Media.insert(it, t) }
    }
    private fun press(code: Int) { val v = typeInto ?: currentFocus ?: current.web ?: return; for (a in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) v.dispatchKeyEvent(KeyEvent(a, code)) }
    fun backspace() = press(KeyEvent.KEYCODE_DEL)
    /** Maxfiy tabda yozilgan so'zlar eslab qolinmaydi. */
    fun privateNow() = current.private
    fun enter() { if (typeInto == null && address.isFocused) go(address.text.toString()) else press(KeyEvent.KEYCODE_ENTER) }

    // ---------- Eslatma ----------

    /** Eslatma matni telefonda saqlanadi. */
    private fun pullNote() { tabs.firstOrNull { it.media?.kind == PageFind.Kind.NOTE }?.web?.evaluateJavascript("document.getElementById('n')&&document.getElementById('n').innerText") { r -> runCatching { org.json.JSONArray("[$r]").optString(0) }.getOrNull()?.let { if (it != "null") prefs.note = it } } }

    // ---------- TabHost ----------

    override fun changed(tab: Tab) {
        if (tab !== current) space?.let { s -> if (s.windowFor(tab) != null) s.sync(tab) }
        if (tab !== current) return
        if (!tab.home || space != null && space?.windowFor(tab) == null) render()
        refresh()
    }

    override fun visited(tab: Tab, url: String, title: String) {
        if (!tab.private) store.visit(url, title)
    }

    override fun openWindow(from: Tab, message: Message): Boolean {
        val tab = Tab(from.private, "about:blank", "Yangi tab", from.desktop)
        tab.web = createWebView(this, tab, prefs, this)
        tabs.add(tabs.indexOf(from) + 1, tab)
        (message.obj as WebView.WebViewTransport).webView = tab.web
        message.sendToTarget()
        select(tab)
        return true
    }

    override fun closeWindow(tab: Tab) = closeTab(tab)

    override fun external(uri: Uri, tab: Tab) {
        val intent = safeExternalIntent(uri) ?: return
        confirm("Sahifa boshqa ilovani ochmoqchi (${intent.data?.scheme ?: uri.scheme}). Ruxsat berasizmi?", "Ochish") {
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                val fallback = intent.getStringExtra("browser_fallback_url")
                if (fallback != null && URLUtil.isNetworkUrl(fallback) && tab === current) loadHere(fallback)
                else toast("Mos ilova o‘rnatilmagan")
            } catch (e: SecurityException) {
                toast("Bu ilovani ochib bo‘lmaydi")
            }
        }
    }

    override fun download(tab: Tab, url: String, agent: String, disposition: String?, mime: String?) {
        if (URLUtil.isNetworkUrl(url) && (mime == "model/gltf-binary" || Uri.parse(url).path.orEmpty().endsWith(".glb", true))) {
            confirm("Bu 3D model. 3D fazoda ochilsinmi?", "Ochish") { fetchModel(url) }
            return
        }
        if (!URLUtil.isNetworkUrl(url)) {
            toast("Sahifa ichida yaratilgan faylni yuklash hozircha qo‘llanmaydi")
            return
        }
        val name = URLUtil.guessFileName(url, disposition, mime)
        confirm("“$name” yuklab olinsinmi?", "Yuklash") {
            val start = {
                val cookies = if (tab.private) PrivateProfile.cookies() else CookieManager.getInstance()
                val request = DownloadManager.Request(Uri.parse(url)).setTitle(name).setMimeType(mime)
                    .addRequestHeader("User-Agent", agent)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                cookies.getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
                runCatching { getSystemService(DownloadManager::class.java).enqueue(request) }
                    .onSuccess { toast("Yuklash boshlandi") }.onFailure { toast("Yuklab bo‘lmadi") }
                Unit
            }
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) start()
            else withPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE) { if (it) start() }
        }
    }

    override fun chooseFile(
        callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams,
    ): Boolean {
        fileCallback?.onReceiveValue(null)
        fileCallback = callback
        return try {
            filePicker.launch(params.createIntent())
            true
        } catch (e: ActivityNotFoundException) {
            fileCallback = null
            toast("Fayl tanlash ilovasi topilmadi")
            false
        }
    }

    override fun sitePermission(tab: Tab, request: PermissionRequest) {
        val wantsCamera = PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources
        val wantsMic = PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources
        if (tab !== current || (!wantsCamera && !wantsMic)) { request.deny(); return }
        val what = listOfNotNull("kamera".takeIf { wantsCamera }, "mikrofon".takeIf { wantsMic }).joinToString(" va ")
        val dialog = AlertDialog.Builder(this)
            .setMessage("${request.origin.host} saytiga $what ishlatishga ruxsat berasizmi?")
            .setPositiveButton("Ruxsat berish") { _, _ ->
                siteRequest = null
                val names = listOfNotNull(
                    Manifest.permission.CAMERA.takeIf { wantsCamera }, Manifest.permission.RECORD_AUDIO.takeIf { wantsMic },
                )
                withPermissions(*names.toTypedArray()) { ok ->
                    if (!ok) { request.deny(); return@withPermissions }
                    // Kamerani bir vaqtda faqat bittasi ishlata oladi.
                    if (wantsCamera) { closeOverlay(); space?.cameraStop() }
                    request.grant(listOfNotNull(
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE.takeIf { wantsCamera },
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE.takeIf { wantsMic },
                    ).toTypedArray())
                }
            }
            .setNegativeButton("Rad etish") { _, _ -> siteRequest = null; request.deny() }
            .setOnCancelListener { siteRequest = null; request.deny() }
            .open()
        siteRequest = request to dialog
    }

    override fun sitePermissionCanceled(request: PermissionRequest) {
        siteRequest?.takeIf { it.first == request }?.second?.dismiss()
        siteRequest = null
    }

    override fun geolocation(origin: String, callback: GeolocationPermissions.Callback) {
        AlertDialog.Builder(this)
            .setMessage("$origin saytiga joylashuvingizni bilishga ruxsat berasizmi?")
            .setPositiveButton("Ruxsat berish") { _, _ ->
                val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
                if (ContextCompat.checkSelfPermission(this, coarse) == PackageManager.PERMISSION_GRANTED) {
                    callback.invoke(origin, true, false)
                } else withPermissions(coarse, Manifest.permission.ACCESS_FINE_LOCATION) { callback.invoke(origin, it, false) }
            }
            .setNegativeButton("Rad etish") { _, _ -> callback.invoke(origin, false, false) }
            .setOnCancelListener { callback.invoke(origin, false, false) }
            .open()
    }

    override fun showVideo(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (videoView != null) { callback.onCustomViewHidden(); return }
        videoView = view
        videoCallback = callback
        view.setBackgroundColor(Color.BLACK)
        root.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, root).hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun hideVideo() {
        val view = videoView ?: return
        videoView = null
        root.removeView(view)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!immersive) WindowCompat.getInsetsController(window, root).show(WindowInsetsCompat.Type.systemBars())
        videoCallback?.onCustomViewHidden()
        videoCallback = null
    }
}

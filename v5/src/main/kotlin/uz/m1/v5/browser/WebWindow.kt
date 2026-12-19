package uz.m1.v5.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Outline
import android.net.Uri
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.pressable
import uz.m1.v5.ui.rounded

/**
 * Fazodagi bitta brauzer oynasi: sarlavha (ushlab siljitish), tugmalar, sahifa va o'lcham tutqichi.
 * Sahifa o'lchami faqat o'lcham o'zgarganda qayta hisoblanadi; fazodagi harakat faqat
 * transformatsiya (scale/rotation/translation) bilan — sahifa qayta chizilmaydi, qotish yo'q.
 */
@SuppressLint("ViewConstructor", "SetJavaScriptEnabled", "ClickableViewAccessibility")
class WebWindow(context: Context, val wid: Int, private val cb: Callbacks) : LinearLayout(context) {
    interface Callbacks {
        fun onFocusRequest(w: WebWindow)
        fun onDrag(w: WebWindow, dx: Float, dy: Float)
        fun onResize(w: WebWindow, factor: Float)
        fun onClose(w: WebWindow)
        fun onFullscreen(view: View?, exit: () -> Unit)
        fun onPageChanged(w: WebWindow)
    }

    val web = WebView(context)
    private val title = TextView(context)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal)
    var focusedLook = false
        set(v) { field = v; background = rounded(Palette.surface, context.dp(18f), context.dp(if (v) 2 else 1), if (v) Palette.accent else Palette.line) }

    init {
        orientation = VERTICAL
        focusedLook = false
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, o: Outline) { o.setRoundRect(0, 0, view.width, view.height, context.dp(18f)) }
        }
        addView(titleBar(), LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(52)))
        progress.max = 100
        progress.progressTintList = android.content.res.ColorStateList.valueOf(Palette.accent)
        addView(progress, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(3)))
        val body = FrameLayout(context)
        body.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        body.addView(resizeHandle(), FrameLayout.LayoutParams(context.dp(44), context.dp(44), Gravity.BOTTOM or Gravity.END))
        addView(body, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setupWeb()
    }

    val url: String get() = web.url ?: ""
    val pageTitle: String get() = web.title?.takeIf { it.isNotBlank() } ?: Uri.parse(url).host.orEmpty()

    fun load(u: String) = web.loadUrl(u)

    fun js(code: String, result: (String) -> Unit = {}) =
        web.evaluateJavascript(code) { r -> result(r?.trim('"') ?: "") }

    private fun titleBar(): View = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(6), 0, context.dp(6), 0)
        fun btn(label: String, action: () -> Unit) = TextView(context).apply {
            text = label; textSize = 18f; setTextColor(Palette.text); gravity = Gravity.CENTER
            background = pressable(Palette.surfaceHi, context.dp(14f))
            isClickable = true; setOnClickListener { action() }
        }
        addView(btn("‹") { if (web.canGoBack()) web.goBack() }, LayoutParams(context.dp(44), context.dp(40)))
        title.apply {
            textSize = 14f; setTextColor(Palette.textDim); maxLines = 1; setPadding(context.dp(10), 0, context.dp(10), 0)
            ellipsize = android.text.TextUtils.TruncateAt.END
            text = "Yangi oyna"
        }
        addView(title, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { gravity = Gravity.CENTER_VERTICAL })
        title.gravity = Gravity.CENTER_VERTICAL
        // Sarlavhani ushlab sudrash: oyna fazoda siljiydi. Qisqa bosish: oynaga qarash.
        var lastX = 0f; var lastY = 0f; var moved = 0f
        title.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = e.rawX; lastY = e.rawY; moved = 0f; parent?.requestDisallowInterceptTouchEvent(true) }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - lastX; val dy = e.rawY - lastY
                    moved += kotlin.math.abs(dx) + kotlin.math.abs(dy)
                    lastX = e.rawX; lastY = e.rawY
                    cb.onDrag(this@WebWindow, dx, dy)
                }
                MotionEvent.ACTION_UP -> if (moved < context.dp(12f)) cb.onFocusRequest(this@WebWindow)
            }
            true
        }
        addView(btn("⟳") { web.reload() }, LayoutParams(context.dp(44), context.dp(40)))
        addView(View(context), LayoutParams(context.dp(6), 1))
        addView(btn("✕") { cb.onClose(this@WebWindow) }, LayoutParams(context.dp(44), context.dp(40)))
    }

    private fun resizeHandle(): View = object : View(context) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Palette.textDim; strokeWidth = context.dp(2.5f); strokeCap = android.graphics.Paint.Cap.ROUND
        }
        override fun onDraw(c: android.graphics.Canvas) {
            val w = width.toFloat(); val h = height.toFloat(); val s = context.dp(8f)
            c.drawLine(w - s, h - s * 3, w - s * 3, h - s, p)
            c.drawLine(w - s, h - s * 2, w - s * 2, h - s, p)
        }
    }.apply {
        var startX = 0f
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = e.rawX; v.parent?.requestDisallowInterceptTouchEvent(true) }
                MotionEvent.ACTION_MOVE -> {
                    val f = 1f + (e.rawX - startX) / this@WebWindow.width.coerceAtLeast(1)
                    if (kotlin.math.abs(f - 1f) > 0.04f) { cb.onResize(this@WebWindow, f); startX = e.rawX }
                }
            }
            true
        }
    }

    private fun setupWeb() {
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        web.setBackgroundColor(0xFFFFFFFF.toInt())
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val u = req.url
                if (u.scheme == "http" || u.scheme == "https") return false
                // intent:, market:, tg: kabi havolalar tegishli ilovada ochiladi.
                runCatching {
                    val i = if (u.scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                    context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                return true
            }
            override fun onPageStarted(view: WebView, u: String?, favicon: Bitmap?) { progress.visibility = VISIBLE; title.text = Uri.parse(u ?: "").host ?: "" }
            override fun onPageFinished(view: WebView, u: String?) { progress.visibility = GONE; cb.onPageChanged(this@WebWindow) }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, p: Int) { progress.progress = p; if (p >= 100) progress.visibility = GONE }
            override fun onReceivedTitle(view: WebView, t: String?) { title.text = t ?: "" }
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) { cb.onFullscreen(view) { callback?.onCustomViewHidden() } }
            override fun onHideCustomView() { cb.onFullscreen(null) {} }
        }
    }

    fun setPriority(focused: Boolean) {
        web.setRendererPriorityPolicy(if (focused) WebView.RENDERER_PRIORITY_IMPORTANT else WebView.RENDERER_PRIORITY_BOUND, true)
        focusedLook = focused
    }

    fun destroy() {
        (web.parent as? ViewGroup)?.removeView(web)
        web.stopLoading(); web.destroy()
    }
}

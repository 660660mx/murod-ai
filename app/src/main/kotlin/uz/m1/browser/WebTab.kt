package uz.m1.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

class Tab(val private: Boolean, var url: String? = null, var title: String = "Yangi tab", var desktop: Boolean = false) {
    var web: WebView? = null
    var state: Bundle? = null
    var home = url == null
    var progress = 100
    var error: String? = null
    /** Xato bergan manzil: shu manzilning kechikkan hodisasi xato ekranini o'chirib yubormaydi. */
    var errorUrl: String? = null
    var usedAt = 0L
    /** Ajratib olingan rasm yoki video; bunday oyna tarix va saqlangan tablarga yozilmaydi. */
    var media: PageFind? = null
    var isolate = false
    var opener: String? = null
    /** Uxlayotgan oynada ko'rinadigan so'nggi surat. */
    var shot: Bitmap? = null

    fun clearError() { error = null; errorUrl = null }
}

interface TabHost {
    fun changed(tab: Tab)
    fun visited(tab: Tab, url: String, title: String)
    fun openWindow(from: Tab, message: Message): Boolean
    fun closeWindow(tab: Tab)
    fun external(uri: Uri, tab: Tab)
    fun download(tab: Tab, url: String, agent: String, disposition: String?, mime: String?)
    fun chooseFile(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean
    fun sitePermission(tab: Tab, request: PermissionRequest)
    fun sitePermissionCanceled(request: PermissionRequest)
    fun geolocation(origin: String, callback: GeolocationPermissions.Callback)
    fun showVideo(view: View, callback: WebChromeClient.CustomViewCallback)
    fun hideVideo()
}

/** Maxfiy tablar alohida WebView profilida ishlaydi: cookie va kesh oddiy tablarga aralashmaydi. */
object PrivateProfile {
    private const val NAME = "private"
    val supported get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    /** Ilova ochilganda, WebView ishlatilishidan oldin: avvalgi seans qoldig'ini o'chiradi. */
    fun purge() {
        if (!supported) return
        // Profil shu jarayonda band bo'lsa, o'chirib bo'lmaydi — unda ichini tozalaymiz.
        runCatching { ProfileStore.getInstance().deleteProfile(NAME) }.onFailure { wipe() }
    }

    fun attach(web: WebView) = WebViewCompat.setProfile(web, NAME)

    fun cookies(): CookieManager = ProfileStore.getInstance().getOrCreateProfile(NAME).cookieManager

    fun wipe() {
        if (!supported) return
        val p = ProfileStore.getInstance().getProfile(NAME) ?: return
        p.cookieManager.removeAllCookies(null)
        p.webStorage.deleteAllData()
        p.geolocationPermissions.clearAll()
    }
}

@SuppressLint("SetJavaScriptEnabled")
fun createWebView(context: Context, tab: Tab, prefs: Prefs, host: TabHost): WebView {
    val web = WebView(context)
    if (tab.private) PrivateProfile.attach(web)
    web.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        setSupportMultipleWindows(true)
        javaScriptCanOpenWindowsAutomatically = false
        builtInZoomControls = true
        displayZoomControls = false
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        mediaPlaybackRequiresUserGesture = true
    }
    applyDesktop(web, tab.desktop)
    if (prefs.darkPages && WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) WebSettingsCompat.setAlgorithmicDarkeningAllowed(web.settings, true)
    val cookies = if (tab.private) PrivateProfile.cookies() else CookieManager.getInstance()
    cookies.setAcceptThirdPartyCookies(web, prefs.thirdPartyCookies)
    web.setBackgroundColor(android.graphics.Color.WHITE)
    web.setDownloadListener { url, agent, disposition, mime, _ -> host.download(tab, url, agent, disposition, mime) }
    web.webViewClient = PageClient(tab, host)
    web.webChromeClient = PageChrome(tab, host)
    return web
}

/** Standart User-Agent'dan mobil belgilarni olib, kompyuter ko'rinishini so'raydi. */
fun applyDesktop(web: WebView, desktop: Boolean) {
    val standard = WebSettings.getDefaultUserAgent(web.context)
    web.settings.userAgentString = if (desktop) {
        standard.replace(Regex("\\(Linux; Android[^)]*\\)"), "(X11; Linux x86_64)").replace(" Mobile", "")
            .replace("Version/4.0 ", "")
    } else null
    web.settings.useWideViewPort = true
    web.settings.loadWithOverviewMode = true
}

private class PageClient(val tab: Tab, val host: TabHost) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        return when (uri.scheme?.lowercase()) {
            "http", "https", "about", "blob", "data", "javascript" -> false
            else -> {
                if (request.isForMainFrame && (request.hasGesture() || request.isRedirect)) host.external(uri, tab)
                true
            }
        }
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        if (url != tab.errorUrl) tab.clearError()
        tab.url = url
        tab.title = url
        host.changed(tab)
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        tab.url = url
        host.changed(tab)
    }

    override fun onPageFinished(view: WebView, url: String) {
        tab.progress = 100
        val title = view.title
        if (!title.isNullOrBlank()) tab.title = title
        if (tab.isolate) view.evaluateJavascript(Media.ISOLATE, null)
        if (tab.error == null && tab.media == null && url.startsWith("http")) host.visited(tab, url, tab.title)
        host.changed(tab)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (!request.isForMainFrame) return
        fail(request.url.toString(), when (error.errorCode) {
            ERROR_HOST_LOOKUP -> "Sayt topilmadi. Manzilni va internet aloqasini tekshiring."
            ERROR_CONNECT, ERROR_IO -> "Saytga ulanib bo‘lmadi. Internet aloqasini tekshiring."
            ERROR_TIMEOUT -> "Sayt javob bermadi. Birozdan keyin qayta urining."
            ERROR_TOO_MANY_REQUESTS, ERROR_REDIRECT_LOOP -> "Sayt sahifani ochmasdan qayta-qayta yo‘naltirmoqda."
            ERROR_UNSAFE_RESOURCE -> "Xavfli sayt to‘sib qo‘yildi."
            else -> "Sahifa ochilmadi (${error.description})."
        })
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel()
        // Yordamchi fayl xatosi butun sahifani yopmaydi.
        val failing = Uri.parse(error.url)
        val page = Uri.parse(tab.url ?: error.url)
        if (failing.host == page.host || view.url == null) {
            fail(error.url, "Ulanish xavfsiz emas: ${failing.host} sertifikati ishonchsiz. Sahifa ochilmadi.")
        }
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.destroy()
        if (tab.web === view) tab.web = null
        fail(tab.url.orEmpty(), "Sahifa ishdan chiqdi yoki xotira yetmadi. Qayta yuklang.")
        return true
    }

    private fun fail(url: String, message: String) {
        tab.error = message
        tab.errorUrl = url
        if (url.isNotEmpty()) tab.url = url
        tab.progress = 100
        host.changed(tab)
    }
}

private class PageChrome(val tab: Tab, val host: TabHost) : WebChromeClient() {
    override fun onProgressChanged(view: WebView, progress: Int) { tab.progress = progress; host.changed(tab) }

    override fun onReceivedTitle(view: WebView, title: String?) {
        if (!title.isNullOrBlank()) { tab.title = title; host.changed(tab) }
    }

    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, message: Message): Boolean =
        isUserGesture && host.openWindow(tab, message)

    override fun onCloseWindow(window: WebView) = host.closeWindow(tab)

    override fun onShowFileChooser(
        view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams,
    ): Boolean = host.chooseFile(callback, params)

    override fun onPermissionRequest(request: PermissionRequest) = host.sitePermission(tab, request)
    override fun onPermissionRequestCanceled(request: PermissionRequest) = host.sitePermissionCanceled(request)

    override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
        host.geolocation(origin, callback)

    override fun onShowCustomView(view: View, callback: CustomViewCallback) = host.showVideo(view, callback)
    override fun onHideCustomView() = host.hideVideo()
}

/** Sahifa so'ragan tashqi ilova uchun xavfsiz Intent: aniq komponentni tanlashga yo'l qo'yilmaydi. */
fun safeExternalIntent(uri: Uri): Intent? = runCatching {
    val intent = if (uri.scheme == "intent") Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
    else Intent(Intent.ACTION_VIEW, uri)
    intent.apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        component = null
        selector = null
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
}.getOrNull()

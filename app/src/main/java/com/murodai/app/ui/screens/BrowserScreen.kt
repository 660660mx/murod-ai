package com.murodai.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import kotlinx.coroutines.launch
import org.json.JSONArray

object UrlInput {
    /** Manzil yoki qidiruv so'rovini to'liq URL'ga aylantirish (sof funksiya). */
    fun normalize(raw: String): String {
        val t = raw.trim()
        if (t.startsWith("https://") || t.startsWith("http://")) return t
        val looksLikeHost = !t.contains(' ') && Regex("^[\\w-]+(\\.[\\w-]+)+(:\\d+)?(/.*)?$").matches(t)
        return if (looksLikeHost) "https://$t" else "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(t, "UTF-8")
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(g: AppGraph, onBack: (() -> Unit)?, openChat: (String?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val requested by g.browserUrl.collectAsStateWithLifecycle()
    var address by remember { mutableStateOf(requested) }
    var progress by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var canBack by remember { mutableStateOf(false) }
    val webView = remember {
        WebView(ctx).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.allowFileAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val s = request.url.scheme ?: return true
                    return s != "https" && s != "http"
                }
                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { address = url }
                override fun onPageFinished(view: WebView, url: String) { address = url; title = view.title.orEmpty(); canBack = view.canGoBack(); g.openInBrowser(url) }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
            }
        }
    }
    LaunchedEffect(requested) { if (webView.url != requested) webView.loadUrl(requested) }
    BackHandler { if (webView.canGoBack()) webView.goBack() else onBack?.invoke() }

    fun withPageText(block: (String) -> Unit) {
        webView.evaluateJavascript("(function(){return document.body?document.body.innerText.slice(0,12000):''})()") { raw ->
            val text = runCatching { JSONArray("[$raw]").getString(0) }.getOrDefault("")
            block(text)
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (webView.canGoBack()) webView.goBack() }, enabled = canBack) { Text("◀") }
            IconButton(onClick = { if (webView.canGoForward()) webView.goForward() }) { Text("▶") }
            OutlinedTextField(
                value = address, onValueChange = { address = it }, singleLine = true, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { g.openInBrowser(UrlInput.normalize(address)) }),
            )
            IconButton(onClick = { webView.reload() }) { Text("⟳") }
        }
        if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = {
                withPageText { t -> openChat("Ushbu sahifani o'zbek tilida qisqa va aniq tushuntir (asosiy fikrlar, muhim raqamlar):\n${webView.url}\n\n${t.take(8000)}") }
            }, label = { Text("🤖 Tushuntir") })
            AssistChip(onClick = {
                withPageText { t ->
                    val url = webView.url.orEmpty()
                    scope.launch {
                        if (t.length < 100) toast(ctx, "Sahifada matn kam")
                        else if (g.db.hasUrl(url)) toast(ctx, "Bu sahifa bazada bor")
                        else { g.db.addDoc(title.ifBlank { url }, t, "Brauzer", url, "web"); toast(ctx, "Bilim bazasiga saqlandi") }
                    }
                }
            }, label = { Text("📚 O'rgan") })
            AssistChip(onClick = { withPageText { t -> openChat("Bu sahifadan 5 ta asosiy fakt va xulosani ajrat:\n${webView.url}\n\n${t.take(8000)}") } }, label = { Text("✦ Faktlar") })
            AssistChip(onClick = { g.openInBrowser("https://duckduckgo.com/") }, label = { Text("🏠 Qidiruv") })
        }
        AndroidView(factory = { webView }, modifier = Modifier.weight(1f).fillMaxWidth())
    }
}

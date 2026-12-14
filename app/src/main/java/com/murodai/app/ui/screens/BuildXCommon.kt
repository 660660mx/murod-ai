package com.murodai.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.webkit.ConsoleMessage
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.core.KeyVault
import com.murodai.app.voice.ListenState
import java.io.File

/** Ovozli buyruq tugmasi: mikrofon ruxsatini so'raydi, gapni matnga aylantiradi (uz/ru/en). */
@Composable
fun VoiceButton(g: AppGraph, lang: String, onPartial: (String) -> Unit = {}, onFinal: (String) -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var pendingStart by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (ok) pendingStart = true }
    val st by g.speech.state.collectAsStateWithLifecycle()
    val listening = st is ListenState.Listening || st is ListenState.Partial
    LaunchedEffect(st) {
        when (val s = st) {
            is ListenState.Partial -> onPartial(s.text)
            is ListenState.Error -> toast(context, s.message)
            else -> Unit
        }
    }
    LaunchedEffect(pendingStart) { if (pendingStart) { pendingStart = false; g.speech.start(lang) { t -> onFinal(t) } } }
    DisposableEffect(Unit) { onDispose { g.speech.stop() } }
    FilledIconButton(
        onClick = {
            when {
                listening -> g.speech.stop()
                !granted -> launcher.launch(Manifest.permission.RECORD_AUDIO)
                else -> g.speech.start(lang) { t -> onFinal(t) }
            }
        },
        modifier = Modifier.size(52.dp),
        colors = if (listening) IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFDC2626)) else IconButtonDefaults.filledIconButtonColors(),
    ) { Text(if (listening) "■" else "🎙", fontSize = 20.sp) }
}

/** Xizmat kalitlarini kiritish paneli (Keystore bilan shifrlanadi, qiymat ekranda ko'rsatilmaydi). */
@Composable
fun KeysPanel(g: AppGraph, keys: List<KeyVault.Key>, title: String = "Kalitlar") {
    val v = g.buildx.vault
    var version by remember { mutableIntStateOf(0) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            keys.forEach { k ->
                var input by remember(k, version) { mutableStateOf("") }
                val has = remember(k, version) { v.has(k) }
                Text((if (has) "✓ " else "○ ") + k.title, style = MaterialTheme.typography.bodyMedium)
                Hint(k.hint)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it }, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text(if (has) "saqlangan (almashtirish uchun yozing)" else "kiriting") },
                        visualTransformation = if (k == KeyVault.Key.CODEMAGIC_APP || k == KeyVault.Key.GOOGLE_CSE_CX) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation())
                    TextButton(onClick = { if (input.isNotBlank()) { v.set(k, input); version++ } }) { Text("Saqlash") }
                    if (has) TextButton(onClick = { v.set(k, ""); version++ }) { Text("O'chir", color = Color(0xFFDC2626)) }
                }
            }
        }
    }
}

/**
 * Loyihaning HAQIQIY jonli ko'rinishi: fayllar https://project.local/ manzilidan diskdan beriladi
 * (CSS, JS, rasmlar, fetch('data.json') ishlaydi). Konsol xatolari [onConsole] orqali qaytadi.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ProjectPreview(root: File, entry: String, reloadKey: Any, modifier: Modifier = Modifier, onConsole: (String) -> Unit = {}) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                settings.allowFileAccess = false; settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                        onConsole("${m.messageLevel().name}: ${m.message()} (${m.sourceId().substringAfterLast('/')}:${m.lineNumber()})")
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val u = request.url
                        if (u.host != "project.local") return null
                        val rel = (u.path ?: "/").trimStart('/').ifEmpty { "index.html" }
                        val f = runCatching { com.murodai.app.buildx.project.SafePath.resolve(root, rel) }.getOrNull()
                        val file = when { f == null -> null; f.isDirectory -> File(f, "index.html"); else -> f }
                        if (file == null || !file.isFile) return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), "404: $rel".byteInputStream())
                        val ext = file.extension.lowercase()
                        val mime = when (ext) { "js", "mjs" -> "text/javascript"; "webmanifest" -> "application/manifest+json"; "json" -> "application/json"; "svg" -> "image/svg+xml"; "css" -> "text/css"; "html", "htm" -> "text/html"
                            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream" }
                        return WebResourceResponse(mime, "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store"), file.inputStream())
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = request.url.host != "project.local"
                }
                tag = null
            }
        },
        update = { wv -> if (wv.tag != reloadKey) { wv.tag = reloadKey; wv.loadUrl("https://project.local/" + entry) } },
        modifier = modifier,
    )
}

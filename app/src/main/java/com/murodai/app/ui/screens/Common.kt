package com.murodai.app.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Murod AI", text))
    Toast.makeText(context, "Nusxalandi", Toast.LENGTH_SHORT).show()
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1) },
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Orqaga") } },
        actions = actions,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(top = 12.dp, bottom = 6.dp))
}

@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.background(color, RoundedCornerShape(50)).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) { Text(text, style = MaterialTheme.typography.labelMedium) }
}

@Composable
fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Matnni oddiy qismlarga va ``` kod bloklariga ajratib ko'rsatadi; kod bloklarida nusxalash tugmasi. */
@Composable
fun RichText(text: String, color: Color = Color.Unspecified) {
    val context = LocalContext.current
    val parts = remember(text) { splitCode(text) }
    Column {
        parts.forEach { (isCode, content) ->
            if (isCode) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(Color(0xFF161825), RoundedCornerShape(10.dp)).padding(10.dp),
                ) {
                    SelectionContainer {
                        Text(content, modifier = Modifier.horizontalScroll(rememberScrollState()), fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFE6E6F0))
                    }
                    Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { copyToClipboard(context, content) }) { Text("Nusxalash") }
                    }
                }
            } else if (content.isNotBlank()) {
                SelectionContainer { Text(content.trim(), style = MaterialTheme.typography.bodyLarge, color = color) }
            }
        }
    }
}

fun splitCode(text: String): List<Pair<Boolean, String>> {
    val out = mutableListOf<Pair<Boolean, String>>()
    val regex = Regex("```[a-zA-Z0-9_+-]*[ \\t]*\\r?\\n?([\\s\\S]*?)(```|$)")
    var last = 0
    for (m in regex.findAll(text)) {
        if (m.range.first > last) out += Pair(false, text.substring(last, m.range.first))
        out += Pair(true, m.groupValues[1].trimEnd())
        last = m.range.last + 1
    }
    if (last < text.length) out += Pair(false, text.substring(last))
    return out
}

/** AI yozgan HTML'ni xavfsiz ko'rsatish: JS yoqilgan, fayl/kontent ruxsatlari va JS-ko'priklar yo'q. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlCanvas(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?) = true
                }
                webChromeClient = WebChromeClient()
                tag = ""
            }
        },
        update = { wv ->
            if (wv.tag != html) { wv.tag = html; wv.loadDataWithBaseURL("https://murod.ai.local/", html, "text/html", "utf-8", null) }
        },
        modifier = modifier,
    )
}

package com.murodai.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.murodai.app.agent.AgentRunner
import com.murodai.app.lab.LabFiles
import com.murodai.app.lab.LabProject
import com.murodai.app.lab.LabTemplates
import com.murodai.app.AppGraph
import kotlinx.coroutines.launch

/**
 * Dasturchi laboratoriyasi: HTML/CSS/JS loyihalar, kod muharriri, xavfsiz WebView sandbox'da ishga tushirish,
 * konsol, JavaScript REPL, AI bilan ilova/o'yin yaratish va xatolarni tuzatish, ZIP eksport.
 */
@Composable
fun LabScreen(g: AppGraph, onBack: (() -> Unit)?) {
    val c = g
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var projectName by remember { mutableStateOf("mening_loyiham") }
    val files = remember { mutableStateMapOf<String, String>().apply { putAll(LabTemplates.get(0)) } }
    var activeFile by remember { mutableStateOf(LabFiles.HTML) }
    var mode by remember { mutableIntStateOf(0) } // 0 = kod, 1 = ishga tushirish
    val console = remember { mutableStateListOf<String>() }
    var runToken by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var replInput by remember { mutableStateOf("") }
    var aiPrompt by remember { mutableStateOf("") }
    var aiBusy by remember { mutableStateOf(false) }
    var aiLog by remember { mutableStateOf("") }
    var projects by remember { mutableStateOf<List<String>>(emptyList()) }
    var openMenu by remember { mutableStateOf(false) }
    var templateMenu by remember { mutableStateOf(false) }
    var confirmTemplate by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { projects = c.lab.list() }

    fun current() = LabProject(projectName, files.toMap())
    fun save() = scope.launch { c.lab.save(current()); projects = c.lab.list(); toast(context, "Saqlandi") }
    fun run() { console.clear(); mode = 1; runToken++ }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { c.lab.exportZip(current(), it) } }
                .onSuccess { toast(context, "Eksport qilindi") }.onFailure { toast(context, "Xato: ${it.message}") }
        }
    }

    fun aiGenerate(request: String, fix: Boolean) {
        aiBusy = true; aiLog = ""
        val instruction = buildString {
            append("Sen mobil veb-ilova va o'yinlar bo'yicha tajribali dasturchisan. ")
            append("Javob sifatida FAQAT bitta to'liq ```html kod bloki ber: bitta fayl, CSS <style> ichida, JS <script> ichida, ")
            append("tashqi kutubxona va internet resurslarisiz, telefon ekraniga moslashgan, sensorli boshqaruv bilan.\n\n")
            if (fix) {
                append("Quyidagi loyihadagi xatolarni tuzat va yaxshila. Konsol xatolari:\n")
                append(console.takeLast(20).joinToString("\n").ifBlank { "(yo'q)" })
                append("\n\nFoydalanuvchi izohi: ").append(request.ifBlank { "xatolarni tuzat" })
                append("\n\nJoriy kod:\n```html\n").append(LabFiles.compose(files.toMap())).append("\n```")
            } else {
                append("Vazifa: ").append(request)
            }
        }
        scope.launch {
            val text = try {
                c.agent.task(instruction, c.settings.value) { aiLog = it.takeLast(400) }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                "Xato: ${t.message}"
            }
            aiBusy = false
            val code = AgentRunner.extractCodeBlock(text, "html")
            if (code == null || !code.contains("<", ignoreCase = true)) {
                aiLog = "AI kod bloki qaytarmadi:\n" + text.take(1500)
            } else {
                files[LabFiles.HTML] = code; files[LabFiles.CSS] = ""; files[LabFiles.JS] = ""
                activeFile = LabFiles.HTML
                aiLog = "Kod yaratildi (${code.lines().size} qator). Ishga tushirilmoqda…"
                run()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
    ScreenBar("🧪 Laboratoriya", onBack)
    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(projectName, { projectName = it }, Modifier.weight(1f), label = { Text("Loyiha") }, singleLine = true)
            Column {
                TextButton(onClick = { openMenu = true }) { Text("Ochish") }
                DropdownMenu(expanded = openMenu, onDismissRequest = { openMenu = false }) {
                    if (projects.isEmpty()) DropdownMenuItem(text = { Text("Saqlangan loyiha yo'q") }, onClick = { openMenu = false })
                    projects.forEach { p ->
                        DropdownMenuItem(text = { Text(p) }, onClick = {
                            openMenu = false
                            scope.launch { val lp = c.lab.load(p); projectName = lp.name; files.clear(); files.putAll(lp.files); mode = 0 }
                        })
                    }
                }
            }
            Column {
                TextButton(onClick = { templateMenu = true }) { Text("Shablon") }
                DropdownMenu(expanded = templateMenu, onDismissRequest = { templateMenu = false }) {
                    LabTemplates.names.forEachIndexed { i, n ->
                        DropdownMenuItem(text = { Text(n) }, onClick = { templateMenu = false; confirmTemplate = i })
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Kod") })
            FilterChip(selected = mode == 1, onClick = { run() }, label = { Text("▶ Ishga tushirish") })
            OutlinedButton(onClick = { save() }) { Text("Saqlash") }
            OutlinedButton(onClick = { exporter.launch("${projectName}.zip") }) { Text("ZIP") }
            OutlinedButton(onClick = { scope.launch { c.lab.delete(projectName); projects = c.lab.list(); toast(context, "O'chirildi") } }) { Text("O'chirish") }
        }

        if (mode == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LabFiles.ALL.forEach { f -> FilterChip(selected = activeFile == f, onClick = { activeFile = f }, label = { Text(f) }) }
            }
            CodeEditor(
                value = files[activeFile].orEmpty(),
                onChange = { files[activeFile] = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Text("🤖 AI bilan yaratish / tuzatish", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(aiPrompt, { aiPrompt = it }, Modifier.fillMaxWidth(), placeholder = { Text("Masalan: tetris o'yini, kalkulyator, ob-havo kartasi…") }, maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { aiGenerate(aiPrompt, fix = false) }, enabled = !aiBusy && aiPrompt.isNotBlank()) { Text("Yaratish") }
                OutlinedButton(onClick = { aiGenerate(aiPrompt, fix = true) }, enabled = !aiBusy) { Text("Tuzatish/yaxshilash") }
            }
            if (aiBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (aiLog.isNotBlank()) Text(aiLog, style = MaterialTheme.typography.bodySmall, maxLines = 6)
        } else {
            LabPreview(
                html = LabFiles.compose(files.toMap()),
                token = runToken,
                onConsole = { console += it },
                onWebView = { webView = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Column(
                Modifier.fillMaxWidth().height(140.dp).background(Color(0xFF0B1020)).padding(6.dp).verticalScroll(rememberScrollState())
            ) {
                if (console.isEmpty()) Text("Konsol bo'sh", color = Color.Gray, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                console.forEach { line ->
                    Text(line, color = if (line.startsWith("✖")) Color(0xFFFF8A80) else Color(0xFFB9F6CA), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(replInput, { replInput = it }, Modifier.weight(1f), placeholder = { Text("JS: 2+2, document.title…") }, singleLine = true)
                Button(onClick = {
                    val code = replInput
                    console += "› $code"
                    webView?.evaluateJavascript(
                        "(function(){try{var r=eval(${jsString(code)});return String(r);}catch(e){return '✖ '+e;}})()"
                    ) { res -> console += (res ?: "null").removeSurrounding("\"") }
                    replInput = ""
                }, enabled = replInput.isNotBlank(), modifier = Modifier.padding(start = 6.dp)) { Text("Bajar") }
            }
        }
    }
    }

    confirmTemplate?.let { idx ->
        AlertDialog(
            onDismissRequest = { confirmTemplate = null },
            title = { Text("Shablonni yuklash?") },
            text = { Text("Joriy kod \"${LabTemplates.names[idx]}\" shabloni bilan almashtiriladi. Saqlanmagan o'zgarishlar yo'qoladi.") },
            confirmButton = { TextButton(onClick = { files.clear(); files.putAll(LabTemplates.get(idx)); mode = 0; confirmTemplate = null }) { Text("Yuklash") } },
            dismissButton = { TextButton(onClick = { confirmTemplate = null }) { Text("Bekor") } },
        )
    }
}

fun jsString(s: String): String = buildString {
    append('"')
    for (ch in s) {
        when {
            ch == '\\' -> append("\\\\")
            ch == '"' -> append("\\\"")
            ch == '\n' -> append("\\n")
            ch == '\r' -> append("\\r")
            ch.code == 0x2028 || ch.code == 0x2029 -> append("\\u").append(ch.code.toString(16))
            else -> append(ch)
        }
    }
    append('"')
}

@Composable
private fun CodeEditor(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    val lines = value.count { it == '\n' } + 1
    val vScroll = rememberScrollState()
    Row(modifier.background(Color(0xFF111827)).verticalScroll(vScroll)) {
        Text(
            (1..lines).joinToString("\n"),
            color = Color(0xFF6B7280), fontFamily = FontFamily.Monospace, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = TextStyle(color = Color(0xFFE5E7EB), fontFamily = FontFamily.Monospace, fontSize = 13.sp),
            cursorBrush = SolidColor(Color(0xFF60A5FA)),
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 8.dp, horizontal = 4.dp),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LabPreview(html: String, token: Int, onConsole: (String) -> Unit, onWebView: (WebView) -> Unit, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // Sandbox: fayl tizimi va content provider'larga kirish yopiq
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                        val prefix = if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) "✖ " else ""
                        onConsole(prefix + m.message())
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    // Sahifa tashqi saytga o'tib ketmasin
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                }
                onWebView(this)
            }
        },
        update = { wv ->
            if (wv.tag != token) {
                wv.tag = token
                wv.loadDataWithBaseURL("https://lab.murod.local/", html, "text/html", "utf-8", null)
            }
        },
    )
}

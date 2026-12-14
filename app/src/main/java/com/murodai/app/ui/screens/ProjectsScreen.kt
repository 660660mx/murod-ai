package com.murodai.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.build.BuildKits
import com.murodai.app.buildx.orchestrator.ExecMode
import com.murodai.app.buildx.orchestrator.Intent
import com.murodai.app.buildx.orchestrator.IntentRouter
import com.murodai.app.buildx.orchestrator.StaticChecks
import com.murodai.app.buildx.project.DiffOp
import com.murodai.app.buildx.project.LineDiff
import com.murodai.app.buildx.project.ProjectMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val starterTemplates = listOf(
    "Bo'sh veb-sayt" to "web", "PWA (iPhone + Android)" to "pwa", "HTML5 o'yin" to "html-game", "Godot 4 o'yin" to "godot", "Android (Capacitor)" to "android",
)

private fun starterFiles(name: String, kind: String): Map<String, String> {
    val html = "<!DOCTYPE html>\n<html lang=\"uz\">\n<head>\n<meta charset=\"utf-8\">\n<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n<title>$name</title>\n<link rel=\"stylesheet\" href=\"style.css\">\n</head>\n<body>\n<main><h1>$name</h1><p>Loyiha tayyor. AI buyruq markazida o'zgartirishni ayting.</p></main>\n<script src=\"app.js\"></script>\n</body>\n</html>\n"
    val base = mapOf("index.html" to html, "style.css" to "body{font-family:system-ui;margin:0;padding:24px;background:#0b1020;color:#e5e7eb}h1{color:#818cf8}\n", "app.js" to "console.log('$name ishga tushdi');\n")
    return when (kind) {
        "pwa" -> base + BuildKits.pwa(name, html, base.keys.toList())
        "godot" -> BuildKits.godot(name)
        "android" -> base.mapKeys { "www/" + it.key } + BuildKits.capacitor(name, BuildKits.slugId(name))
        "html-game" -> base + ("app.js" to "const c=document.createElement('canvas');document.body.appendChild(c);const x=c.getContext('2d');c.width=innerWidth;c.height=innerHeight;let t=0;(function f(){t+=0.02;x.fillStyle='#0b1020';x.fillRect(0,0,c.width,c.height);x.fillStyle='#6366f1';x.beginPath();x.arc(c.width/2+Math.cos(t)*100,c.height/2+Math.sin(t)*100,30,0,7);x.fill();requestAnimationFrame(f);})();\n")
        else -> base
    }
}

@Composable
fun ProjectsScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val o = g.buildx.orchestrator
    val active by o.activeProject.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(active) }
    LaunchedEffect(active) { if (active != null) selected = active }
    val sel = selected
    if (sel == null) ProjectList(g, onBack, go) { id -> o.setActiveProject(id); selected = id }
    else {
        BackHandler { selected = null }
        ProjectDetail(g, sel, onBack = { selected = null }, go = go)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectList(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit, open: (String) -> Unit) {
    val ws = g.buildx.workspace
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var projects by remember { mutableStateOf<List<ProjectMeta>>(emptyList()) }
    LaunchedEffect(version) { projects = withContext(Dispatchers.IO) { ws.list() } }
    var importText by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            busy = "ZIP ochilmoqda…"
            val r = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)!!.use { ws.importZip(it, uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "zip-loyiha", "auto", "zip") } } }
            busy = null
            r.onSuccess { version++; open(it.id) }.onFailure { toast(context, "Import xatosi: ${it.message}") }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar("Loyihalar", onBack) { TextButton(onClick = { go("command") }) { Text("AI buyruq") } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Loyihani ko'chirish (GitHub, GitLab ZIP, istalgan .zip havola)", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(importText, { importText = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("github.com/owner/repo yoki owner/repo yoki https://…/x.zip") })
                        Row {
                            Button(enabled = importText.isNotBlank() && busy == null, onClick = {
                                val t = importText.trim()
                                val ref = IntentRouter.parseGitHub(t) ?: Regex("^([\\w.-]+)/([\\w.-]+)$").find(t)?.let { com.murodai.app.buildx.orchestrator.GitHubRef(it.groupValues[1], it.groupValues[2]) }
                                scope.launch {
                                    busy = "Yuklanmoqda…"
                                    val r = runCatching {
                                        if (ref != null) g.buildx.github.importRepo(ref) { busy = it }
                                        else g.buildx.github.importUrl(t, t.substringAfterLast('/').substringBefore('.').ifBlank { "import" }) { busy = it }
                                    }
                                    busy = null
                                    r.onSuccess { version++; importText = ""; open(it.id) }.onFailure { toast(context, "Xato: ${it.message}") }
                                }
                            }) { Text("Ko'chirish") }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(enabled = busy == null, onClick = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }) { Text("ZIP fayldan") }
                        }
                        busy?.let { Hint(it) }
                        Hint("Kod avtomatik ishga tushirilmaydi. Arxiv xavfsiz ochiladi (yo'l hujumlari va zip-bomb himoyasi).")
                    }
                }
            }
            item {
                SectionTitle("Shablondan yangi loyiha")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    starterTemplates.forEach { (title, kind) ->
                        Pill("+ $title") {
                            scope.launch {
                                val name = "$title ${projects.size + 1}"
                                val m = withContext(Dispatchers.IO) { ws.create(name, kind, starterFiles(name, kind), "template") }
                                version++; open(m.id)
                            }
                        }
                    }
                }
            }
            item { SectionTitle("Loyihalarim (${projects.size})") }
            if (projects.isEmpty()) item { Hint("Hali loyiha yo'q. AI buyruq markazida «… yarat» deb ayting yoki GitHub'dan ko'chiring.") }
            items(projects, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth().clickable { open(p.id) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold)
                        Hint("${p.type} · ${p.source}" + if (p.remote.isNotBlank()) " · ⬆ ${p.remote}" else "")
                        if (p.description.isNotBlank()) Hint(p.description.take(160))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectDetail(g: AppGraph, id: String, onBack: () -> Unit, go: (String) -> Unit) {
    val ws = g.buildx.workspace
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var meta by remember { mutableStateOf<ProjectMeta?>(null) }
    LaunchedEffect(id, version) { meta = withContext(Dispatchers.IO) { runCatching { ws.meta(id) }.getOrNull() } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val m = meta ?: run { Column { ScreenBar("Loyiha", onBack); Hint("Yuklanmoqda yoki topilmadi…") }; return }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar(m.name, onBack) { TextButton(onClick = { go("command") }) { Text("AI") } }
        TabRow(selectedTabIndex = tab) {
            listOf("Fayllar", "Ko'rish", "Versiyalar", "Talablar", "Nashr").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 12.sp, maxLines = 1) })
            }
        }
        when (tab) {
            0 -> FilesTab(g, m, version) { version++ }
            1 -> PreviewTab(g, m, version)
            2 -> VersionsTab(g, m, version) { version++ }
            3 -> RequirementsTab(m)
            else -> PublishTab(g, m, go, onDeleted = onBack) { version++ }
        }
    }
}

@Composable
private fun FilesTab(g: AppGraph, m: ProjectMeta, version: Int, changed: () -> Unit) {
    val ws = g.buildx.workspace
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val files = remember(m.id, version) { ws.files(m.id) }
    var editing by remember { mutableStateOf<String?>(null) }
    var content by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var showDiff by remember { mutableStateOf(false) }
    var aiRequest by rememberSaveable { mutableStateOf("") }
    var newPath by remember { mutableStateOf("") }
    val runs by g.buildx.orchestrator.runs.collectAsStateWithLifecycle()

    val path = editing
    if (path != null) {
        BackHandler { editing = null }
        Column(Modifier.fillMaxSize().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(path, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 1)
                TextButton(onClick = { showDiff = !showDiff }) { Text(if (showDiff) "Tahrir" else "Farq") }
                TextButton(enabled = content != original, onClick = {
                    scope.launch(Dispatchers.IO) {
                        ws.checkpoint(m.id, "Qo'lda tahrir: $path"); ws.write(m.id, path, content)
                        withContext(Dispatchers.Main) { original = content; changed(); toast(context, "Saqlandi (oldingi holat versiyalarda)") }
                    }
                }) { Text("Saqlash") }
                TextButton(onClick = { editing = null }) { Text("Yopish") }
            }
            if (showDiff) DiffView(original, content, Modifier.weight(1f))
            else OutlinedTextField(content, { content = it }, Modifier.fillMaxWidth().weight(1f),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp))
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🤖 AI bilan o'zgartirish", fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(aiRequest, { aiRequest = it }, Modifier.weight(1f), placeholder = { Text("Masalan: savat sahifasini qo'sh, dizaynni yaxshila") }, maxLines = 4)
                        Spacer(Modifier.width(6.dp))
                        VoiceButton(g, "uz-UZ", onPartial = { aiRequest = it }) { aiRequest = it }
                    }
                    Button(enabled = aiRequest.isNotBlank() && runs.none { it.running }, onClick = {
                        g.buildx.orchestrator.setActiveProject(m.id)
                        g.buildx.orchestrator.submit(aiRequest, ExecMode.PROFESSIONAL, Intent.MODIFY_PROJECT); aiRequest = ""
                    }) { Text("Bajarish") }
                    runs.firstOrNull()?.takeIf { it.intent == Intent.MODIFY_PROJECT }?.let { r ->
                        r.steps.takeLast(3).forEach { Hint("• $it") }
                        if (!r.running && r.result != null) { TextButton(onClick = changed) { Text("Fayllarni yangilash") } }
                        r.error?.let { Text("❌ $it", color = Color(0xFFDC2626), style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newPath, { newPath = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("yangi/fayl.js") })
                TextButton(enabled = newPath.isNotBlank(), onClick = {
                    runCatching { ws.write(m.id, newPath, "") }.onSuccess { editing = newPath.trim().trimStart('/'); content = ""; original = ""; newPath = ""; changed() }
                        .onFailure { toast(context, it.message ?: "xato") }
                }) { Text("+ Fayl") }
            }
            Hint("${files.size} fayl · ${files.sumOf { it.size } / 1024} KB")
        }
        items(files, key = { it.path }) { f ->
            Row(Modifier.fillMaxWidth().clickable {
                if (com.murodai.app.buildx.project.Workspace.isTextPath(f.path) && f.size < 1_500_000) {
                    val t = runCatching { ws.read(m.id, f.path) }.getOrDefault("")
                    content = t; original = t; showDiff = false; editing = f.path
                } else toast(context, "Ikkilik yoki juda katta fayl — tahrirlanmaydi")
            }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(f.path, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text("${(f.size + 1023) / 1024} KB", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun DiffView(old: String, new: String, modifier: Modifier = Modifier) {
    val lines = remember(old, new) { LineDiff.compact(LineDiff.diff(old, new)) }
    val st = remember(lines) { LineDiff.stats(lines.filterNotNull()) }
    Column(modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
        Text("+${st.added}  −${st.removed}", style = MaterialTheme.typography.labelMedium)
        lines.forEach { l ->
            if (l == null) Text("   ⋯", color = Color.Gray, fontSize = 11.sp)
            else Text(
                (when (l.op) { DiffOp.ADD -> "+ "; DiffOp.DEL -> "- "; else -> "  " }) + l.text,
                fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                modifier = Modifier.background(when (l.op) { DiffOp.ADD -> Color(0x3322C55E); DiffOp.DEL -> Color(0x33EF4444); else -> Color.Transparent }),
            )
        }
    }
}

@Composable
private fun PreviewTab(g: AppGraph, m: ProjectMeta, version: Int) {
    val ws = g.buildx.workspace
    val files = remember(m.id, version) { ws.files(m.id).map { it.path } }
    val entry = listOf("index.html", "www/index.html", "public/index.html", "dist/index.html").firstOrNull { it in files } ?: files.firstOrNull { it.endsWith(".html") }
    val console = remember { mutableStateListOf<String>() }
    var reload by remember { mutableIntStateOf(0) }
    var checks by remember { mutableStateOf<List<String>?>(null) }
    if (entry == null) {
        Column(Modifier.padding(16.dp)) {
            Text("Bu loyihada HTML kirish sahifasi yo'q.")
            Hint(when (m.type) {
                "godot" -> "Godot loyihasi: «Nashr» → ZIP eksport qiling va telefondagi Godot muharririda oching."
                "flutter" -> "Flutter loyihasi: Codemagic orqali build qilinadi (Build markazi)."
                else -> "Ko'rish uchun index.html kerak."
            })
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(entry, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { console.clear(); reload++ }) { Text("⟳ Qayta") }
            TextButton(onClick = { checks = StaticChecks.run(m.type, ws.textFiles(m.id)).map { "${it.file}: ${it.message}" } }) { Text("Tekshirish") }
        }
        ProjectPreview(ws.srcDir(m.id), entry, "$version-$reload", Modifier.weight(1f).fillMaxWidth()) { msg -> console.add(0, msg); if (console.size > 100) console.removeAt(console.lastIndex) }
        Column(Modifier.fillMaxWidth().height(140.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
            checks?.let { c -> Text(if (c.isEmpty()) "✅ Statik tekshiruv: muammo yo'q" else "⚠ ${c.size} muammo:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp); c.forEach { Hint("– $it") } }
            Text("Konsol (${console.size})", style = MaterialTheme.typography.labelMedium)
            console.forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = if (it.startsWith("ERROR")) Color(0xFFEF4444) else Color.Unspecified) }
        }
    }
}

@Composable
private fun VersionsTab(g: AppGraph, m: ProjectMeta, version: Int, changed: () -> Unit) {
    val ws = g.buildx.workspace
    val context = LocalContext.current
    val cps = remember(m.id, version) { ws.checkpoints(m.id) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var diffFor by remember { mutableStateOf<Pair<String, String>?>(null) }
    val fmt = remember { java.text.SimpleDateFormat("dd.MM HH:mm:ss", java.util.Locale.US) }
    diffFor?.let { (cp, path) ->
        BackHandler { diffFor = null }
        Column(Modifier.fillMaxSize().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("$path: versiya → hozir", Modifier.weight(1f), fontSize = 12.sp); TextButton(onClick = { diffFor = null }) { Text("Yopish") } }
            DiffView(ws.checkpointFile(m.id, cp, path).orEmpty(), runCatching { ws.read(m.id, path) }.getOrDefault(""), Modifier.weight(1f))
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row {
                Button(onClick = { ws.checkpoint(m.id, "Qo'lda saqlangan nuqta"); changed() }) { Text("Hozirgi holatni saqlash") }
            }
            Hint("Har bir AI o'zgarishi va qo'lda saqlashdan oldin avtomatik nusxa olinadi. Tiklashda joriy holat ham saqlanadi — hech narsa yo'qolmaydi.")
        }
        if (cps.isEmpty()) item { Hint("Hali versiya yo'q") }
        items(cps, key = { it.id }) { cp ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(cp.label.ifBlank { "Versiya" }, fontWeight = FontWeight.SemiBold)
                    Hint("${fmt.format(java.util.Date(cp.createdAt))} · ${cp.fileCount} fayl")
                    Row {
                        TextButton(onClick = { confirm = cp.id }) { Text("Tiklash") }
                        val main = ws.files(m.id).map { it.path }.firstOrNull { it == "index.html" || it.endsWith("main.dart") || it.endsWith(".gd") }
                        if (main != null) TextButton(onClick = { diffFor = cp.id to main }) { Text("$main farqi") }
                    }
                }
            }
        }
    }
    confirm?.let { cpId ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Versiyani tiklash?") },
            text = { Text("Loyiha fayllari shu versiyaga qaytariladi. Joriy holat avtomatik saqlanadi.") },
            confirmButton = { TextButton(onClick = { runCatching { ws.restore(m.id, cpId) }.onFailure { toast(context, it.message ?: "xato") }; confirm = null; changed() }) { Text("Tiklash") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Bekor") } },
        )
    }
}

@Composable
private fun RequirementsTab(m: ProjectMeta) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Hint("Talablar matritsasi: AI «yozildi» deyishi — «tasdiqlandi» degani emas. Tasdiq faqat sinov dalili bilan.")
            if (m.description.isNotBlank()) Text(m.description, style = MaterialTheme.typography.bodySmall)
        }
        if (m.requirements.isEmpty()) item { Hint("Talablar ro'yxati yo'q (import qilingan yoki shablondan yaratilgan loyiha).") }
        items(m.requirements, key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text("${r.id} · ${r.title}", fontWeight = FontWeight.SemiBold)
                    Hint("Holat: ${r.status.title}" + if (r.files.isNotEmpty()) " · fayllar: ${r.files.joinToString()}" else "")
                    if (r.evidence.isNotBlank()) Hint("Dalil/izoh: ${r.evidence}")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishTab(g: AppGraph, m: ProjectMeta, go: (String) -> Unit, onDeleted: () -> Unit, changed: () -> Unit) {
    val ws = g.buildx.workspace
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var repo by rememberSaveable(m.id) { mutableStateOf(m.remote.substringBefore('@')) }
    var branch by rememberSaveable(m.id) { mutableStateOf(m.remote.substringAfter('@', "").ifBlank { m.id }) }
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var mergeFrom by remember { mutableStateOf<String?>(null) }
    var mergeDir by remember { mutableStateOf("") }
    val others = remember(m.id) { ws.list().filter { it.id != m.id } }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val r = runCatching { context.contentResolver.openOutputStream(uri)!!.use { ws.exportZip(m.id, it) } }
            withContext(Dispatchers.Main) { toast(context, if (r.isSuccess) "ZIP saqlandi" else "Xato: ${r.exceptionOrNull()?.message}") }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⬆ GitHub'ga yuklash", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(repo, { repo = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("owner/repo") })
                OutlinedTextField(branch, { branch = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Branch") })
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(isPrivate, { isPrivate = it }); Spacer(Modifier.width(8.dp)); Text("Yangi repo yaratilsa — yopiq (private)") }
                Button(enabled = repo.contains('/') && branch.isNotBlank() && progress == null, onClick = {
                    scope.launch {
                        progress = "Boshlanmoqda…"
                        val r = runCatching { g.buildx.github.push(m.id, repo.trim(), branch.trim(), "Murod Build X: ${m.name}", isPrivate) { progress = it } }
                        progress = null
                        r.onSuccess { toast(context, "Yuklandi: ${it.files} fayl → ${it.repo}@${it.branch}"); changed() }.onFailure { toast(context, "Xato: ${it.message}") }
                    }
                }) { Text("Yuklash (commit)") }
                progress?.let { Hint(it) }
                if (!g.buildx.github.hasToken) Hint("GitHub token kerak — pastdagi Kalitlar bo'limida kiriting.")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("📦 Build to'plamlari", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("PWA (iPhone, Mac'siz)") {
                        val files = ws.files(m.id).map { it.path }
                        if ("index.html" !in files) toast(context, "index.html yo'q") else {
                            ws.checkpoint(m.id, "PWA qo'shishdan oldin")
                            BuildKits.pwa(m.name, ws.read(m.id, "index.html"), files).forEach { (p, c) -> ws.write(m.id, p, c) }; changed(); toast(context, "PWA qo'shildi")
                        }
                    }
                    Pill("Android APK (Capacitor)") {
                        val files = ws.files(m.id).map { it.path }
                        ws.checkpoint(m.id, "Capacitor qo'shishdan oldin")
                        BuildKits.capacitor(m.name, branch.ifBlank { m.id }, if (files.any { it.startsWith("www/") }) "www" else ".").forEach { (p, c) -> ws.write(m.id, p, c) }
                        changed(); toast(context, "codemagic.yaml qo'shildi (branch: ${branch.ifBlank { m.id }})")
                    }
                    Pill("Flutter (Android + iOS)") { BuildKits.flutter(m.name, branch.ifBlank { m.id }).forEach { (p, c) -> ws.write(m.id, p, c) }; changed(); toast(context, "Qo'shildi") }
                    Pill("Godot 4 karkasi") { BuildKits.godot(m.name).forEach { (p, c) -> if (ws.files(m.id).none { it.path == p }) ws.write(m.id, p, c) }; changed(); toast(context, "Qo'shildi") }
                }
                Button(onClick = { g.buildx.orchestrator.setActiveProject(m.id); go("buildcenter") }) { Text("Build markaziga o'tish") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🔀 Boshqa loyihani birlashtirish", fontWeight = FontWeight.SemiBold)
                if (others.isEmpty()) Hint("Boshqa loyiha yo'q") else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { p -> Pill(p.name, if (mergeFrom == p.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { mergeFrom = p.id } }
                }
                OutlinedTextField(mergeDir, { mergeDir = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Qaysi papkaga (bo'sh = ildiz)") })
                Button(enabled = mergeFrom != null, onClick = {
                    val r = runCatching { ws.merge(m.id, mergeFrom!!, mergeDir, overwrite = false) }
                    r.onSuccess { toast(context, "+${it.added.size} fayl, ${it.conflicts.size} to'qnashuv (o'zgartirilmadi)"); changed() }.onFailure { toast(context, it.message ?: "xato") }
                }) { Text("Birlashtirish") }
                Hint("To'qnashgan fayllar ustiga yozilmaydi; birlashtirishdan oldin versiya saqlanadi.")
            }
        }
        Row {
            OutlinedButton(onClick = { exporter.launch("${m.id}.zip") }) { Text("ZIP eksport") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { val c = ws.clone(m.id, m.name + " (nusxa)"); toast(context, "Nusxa: ${c.id}") }) { Text("Nusxa olish") }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { confirmDelete = true }) { Text("O'chirish", color = Color(0xFFDC2626)) }
        }
        KeysPanel(g, listOf(com.murodai.app.buildx.core.KeyVault.Key.GITHUB), "GitHub kaliti")
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Loyihani butunlay o'chirish?") },
        text = { Text("«${m.name}» va uning barcha versiyalari qaytarib bo'lmaydigan tarzda o'chiriladi.") },
        confirmButton = { TextButton(onClick = { ws.delete(m.id); confirmDelete = false; g.buildx.orchestrator.setActiveProject(null); onDeleted() }) { Text("O'chirish", color = Color(0xFFDC2626)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Bekor") } },
    )
}

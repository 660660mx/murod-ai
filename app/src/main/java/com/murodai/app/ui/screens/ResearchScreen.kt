package com.murodai.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.browser.Decision
import com.murodai.app.buildx.web.Engine
import com.murodai.app.buildx.web.EngineKind
import com.murodai.app.buildx.web.ResearchReport
import com.murodai.app.buildx.web.SourceStatus
import com.murodai.app.buildx.web.WebHit
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Internet markazi: (1) ko'p manbali qidiruv va AI tadqiqot, (2) haqiqiy brauzer — Google, Bing, Yandex, AI saytlari,
 * (3) brauzer agenti — AI sahifani o'qiydi, bosadi, yozadi (xavfli amallar faqat tasdiq bilan).
 */
@Composable
fun ResearchScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val b = g.buildx.browser
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<WebHit>>(emptyList()) }
    var sources by remember { mutableStateOf<List<SourceStatus>>(emptyList()) }
    var report by remember { mutableStateOf<ResearchReport?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val requested by g.browserUrl.collectAsStateWithLifecycle()
    val bstate by b.state.collectAsStateWithLifecycle()
    val pending by b.pending.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (requested.isNotBlank() && requested != bstate.url && !requested.startsWith("https://duckduckgo.com/")) { tab = 1; b.navigate(requested) }
    }

    fun runSearch() {
        if (query.isBlank()) return
        job?.cancel()
        job = scope.launch {
            status = "Qidirilmoqda…"; report = null
            val r = runCatching { g.buildx.research.search(query) }
            hits = r.getOrNull()?.hits.orEmpty(); sources = r.getOrNull()?.sources.orEmpty()
            status = r.exceptionOrNull()?.message
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar("Internet va tadqiqot", onBack)
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(24.dp),
                placeholder = { Text("Nima qidiramiz?") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { if (tab == 1) scope.launch { b.searchIn(Engine.GOOGLE, query) } else runSearch() }))
            Spacer(Modifier.width(6.dp))
            VoiceButton(g, "uz-UZ", onPartial = { query = it }) { query = it; if (tab == 1) scope.launch { b.searchIn(Engine.GOOGLE, it) } else runSearch() }
        }
        TabRow(selectedTabIndex = tab, modifier = Modifier.padding(top = 6.dp)) {
            listOf("Qidiruv + AI", "Brauzer", "Agent jurnali").forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 13.sp) }) }
        }
        when (tab) {
            0 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = { runSearch() }, label = { Text("🔎 Hamma manbalardan") })
                    AssistChip(onClick = {
                        if (query.isNotBlank()) { job?.cancel(); job = scope.launch {
                            report = null; hits = emptyList()
                            report = runCatching { g.buildx.research.research(query) { status = it } }.getOrElse { status = it.message; null }
                            status = null
                        } }
                    }, label = { Text("🧠 AI tadqiqot (sahifalarni o'qib)") })
                    AssistChip(onClick = { if (query.isNotBlank()) { tab = 1; scope.launch { hits = b.searchIn(Engine.GOOGLE, query) } } }, label = { Text("Google (brauzer)") })
                    AssistChip(onClick = { if (query.isNotBlank()) { job?.cancel(); job = scope.launch {
                        status = "GitHub va Stack Overflow…"
                        val r = runCatching { g.buildx.research.search(query, setOf(com.murodai.app.buildx.web.ResearchEngine.Source.GITHUB, com.murodai.app.buildx.web.ResearchEngine.Source.STACKOVERFLOW)) }
                        hits = r.getOrNull()?.hits.orEmpty(); sources = r.getOrNull()?.sources.orEmpty(); status = r.exceptionOrNull()?.message
                    } } }, label = { Text("💻 Kod manbalari") })
                }
                status?.let { Hint(it); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (sources.isNotEmpty()) Hint(sources.joinToString(" · ") { (if (it.ok) "✓ " else "✗ ") + it.name + " " + it.count })
                report?.let { rep ->
                    Text("🧠 Javob" + (rep.aiUsed?.let { " · $it" } ?: ""), fontWeight = FontWeight.SemiBold)
                    RichText(rep.answer)
                    Hint("${rep.read} ta sahifa to'liq o'qildi. Manbalar:")
                    rep.sources.forEachIndexed { i, h -> HitRow("[${i + 1}]", h) { tab = 1; g.openInBrowser(h.url) } }
                    Row {
                        TextButton(onClick = { copyToClipboard(context, rep.answer + "\n\n" + rep.sources.mapIndexed { i, h -> "[${i + 1}] ${h.url}" }.joinToString("\n")) }) { Text("Nusxalash") }
                        TextButton(onClick = { scope.launch { g.db.addDoc("Tadqiqot: ${rep.question.take(60)}", rep.answer, "Build X", rep.sources.firstOrNull()?.url ?: "", "web"); toast(context, "Bilim bazasiga saqlandi") } }) { Text("📚 Saqlash") }
                    }
                }
                hits.forEach { h -> HitRow("", h) { tab = 1; g.openInBrowser(h.url) } }
                if (hits.isEmpty() && report == null && status == null) {
                    Hint("Bir vaqtda bir nechta tizimdan qidiriladi (DuckDuckGo, Bing, Vikipediya; kalit bo'lsa Google API va Brave). Biri ishlamasa ham boshqalari natija beradi. «Brauzer» bo'limida Google, Yandex va boshqa saytlar haqiqiy brauzerda ochiladi.")
                    SectionTitle("AI saytlari (brauzerda, o'z hisobingiz bilan)")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Engine.entries.filter { it.kind == EngineKind.AI }.forEach { e -> Pill(e.title) { tab = 1; scope.launch { b.navigate(e.webUrl(query)) } } }
                    }
                    KeysPanel(g, listOf(com.murodai.app.buildx.core.KeyVault.Key.GOOGLE_CSE_KEY, com.murodai.app.buildx.core.KeyVault.Key.GOOGLE_CSE_CX, com.murodai.app.buildx.core.KeyVault.Key.BRAVE), "Ixtiyoriy: rasmiy qidiruv API kalitlari")
                }
            }
            1 -> BrowserPane(g, query) { newHits -> hits = newHits; tab = 0 }
            else -> AgentLog(g)
        }
    }
    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { b.answerPending(false) },
            title = { Text("Tasdiq kerak") },
            text = { Text("Agent quyidagi amalni bajarmoqchi:\n${p.type} → ${p.target}\nSabab: ${p.reason}\n\nRuxsat berasizmi?") },
            confirmButton = { TextButton(onClick = { b.answerPending(true) }) { Text("Ruxsat") } },
            dismissButton = { TextButton(onClick = { b.answerPending(false) }) { Text("Rad etish") } },
        )
    }
}

@Composable
private fun HitRow(prefix: String, h: WebHit, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        TextButton(onClick = open, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("$prefix ${h.title}".trim(), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        }
        Hint("${h.engine} · ${h.url.take(80)}")
        if (h.snippet.isNotBlank()) Text(h.snippet.take(260), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BrowserPane(g: AppGraph, query: String, onHits: (List<WebHit>) -> Unit) {
    val b = g.buildx.browser
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val st by b.state.collectAsStateWithLifecycle()
    val bStatus by b.status.collectAsStateWithLifecycle()
    var address by remember(st.url) { mutableStateOf(st.url) }
    var goal by rememberSaveable { mutableStateOf("") }
    var agentOut by remember { mutableStateOf<String?>(null) }
    var agentJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { b.detach() } }
    BackHandler(enabled = st.canBack) { b.back() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { b.back() }, enabled = st.canBack) { Text("◀") }
            OutlinedTextField(address, { address = it }, Modifier.weight(1f), singleLine = true, textStyle = MaterialTheme.typography.bodySmall,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { scope.launch { b.navigate(UrlInput.normalize(address).replace("https://duckduckgo.com/?q=", "https://www.google.com/search?q=")) } }))
            TextButton(onClick = { b.reload() }) { Text("⟳") }
        }
        if (st.progress in 1..99) LinearProgressIndicator(progress = { st.progress / 100f }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Engine.entries.filter { it.kind == EngineKind.SEARCH || it.kind == EngineKind.CODE || it.kind == EngineKind.VIDEO }.forEach { e ->
                AssistChip(onClick = { scope.launch { if (query.isBlank()) b.navigate(e.webUrl("").substringBefore("?").ifBlank { e.webUrl("") }) else b.searchIn(e, query) } }, label = { Text(e.title) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { scope.launch { val h = b.extractVisibleResults(st.title.ifBlank { "Sahifa" }); if (h.isEmpty()) toast(context, "Natija topilmadi") else onHits(h) } }, label = { Text("📋 Natijalarni o'qish") })
            AssistChip(onClick = {
                scope.launch {
                    val text = b.readText()
                    g.buildx.orchestrator.submit("Ushbu sahifani o'zbek tilida tushuntir, asosiy fikrlar va raqamlar bilan:\n${st.url}\n\n" +
                        com.murodai.app.buildx.web.UntrustedContent.wrap(st.url, text, 7000), com.murodai.app.buildx.orchestrator.ExecMode.INSTANT, com.murodai.app.buildx.orchestrator.Intent.CHAT)
                    toast(context, "AI buyruq markaziga yuborildi")
                }
            }, label = { Text("🤖 Tushuntir") })
            AssistChip(onClick = {
                scope.launch {
                    val text = b.readText()
                    if (text.length < 100) toast(context, "Sahifada matn kam")
                    else { g.db.addDoc(st.title.ifBlank { st.url }, text, "Brauzer", st.url, "web"); toast(context, "Bilim bazasiga saqlandi") }
                }
            }, label = { Text("📚 O'rgan") })
            AssistChip(onClick = { b.setDesktop(!st.desktop) }, label = { Text(if (st.desktop) "📱 Mobil" else "🖥 Kompyuter") })
            AssistChip(onClick = {
                val gh = com.murodai.app.buildx.orchestrator.IntentRouter.parseGitHub(st.url)
                if (gh == null) toast(context, "Bu GitHub repo sahifasi emas")
                else { g.buildx.orchestrator.submit("${st.url} ni ko'chir", com.murodai.app.buildx.orchestrator.ExecMode.INSTANT); toast(context, "Ko'chirish boshlandi (AI buyruq markazida)") }
            }, label = { Text("⬇ Repo'ni ko'chirish") })
        }
        bStatus?.let { Hint(it) }
        AndroidView(factory = { ctx -> b.view(ctx).also { (it.parent as? android.view.ViewGroup)?.removeView(it) } }, modifier = Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.padding(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(goal, { goal = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("🤖 Agentga vazifa: masalan «narxlar jadvalini top»") })
                if (agentJob?.isActive == true) TextButton(onClick = { agentJob?.cancel(); agentOut = "To'xtatildi" }) { Text("■") }
                else TextButton(enabled = goal.isNotBlank(), onClick = {
                    agentOut = "Agent ishlamoqda…"
                    agentJob = scope.launch { agentOut = b.autopilot(goal) { s -> agentOut = s } }
                }) { Text("Bajar") }
            }
            agentOut?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 6) }
        }
    }
}

@Composable
private fun AgentLog(g: AppGraph) {
    val log by g.buildx.browser.log.collectAsStateWithLifecycle()
    val fmt = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint("Har bir harakat: turi, nishon, ruxsat qarori, natija. Parol maydonlariga agent yozmaydi; xarid, to'lov, o'chirish, yuborish — faqat sizning tasdig'ingiz bilan.")
        if (log.isEmpty()) Hint("Hali harakat yo'q")
        log.forEach { r ->
            Text(
                "${fmt.format(java.util.Date(r.time))} #${r.id} ${r.type} ${if (r.ok) "✓" else "✗"} [${r.decision}] ${r.target.take(60)}",
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = when { r.decision == Decision.DENY -> Color(0xFFDC2626); r.decision == Decision.CONFIRM -> Color(0xFFF59E0B); else -> Color.Unspecified },
            )
            Hint("${r.reason} → ${r.result.take(160)}")
        }
        Spacer(Modifier.height(20.dp))
    }
}


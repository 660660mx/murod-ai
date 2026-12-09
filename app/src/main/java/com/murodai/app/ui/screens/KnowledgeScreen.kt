package com.murodai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.knowledge.Fact
import com.murodai.app.knowledge.Feed
import com.murodai.app.knowledge.KDoc
import com.murodai.app.knowledge.KHit
import com.murodai.app.knowledge.Topic
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmt(t: Long) = if (t <= 0) "hali yo'q" else SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date(t))

@Composable
fun KnowledgeScreen(g: AppGraph, onBack: (() -> Unit)?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ScreenBar("📚 Bilim bazasi", onBack)
        TabRow(selectedTabIndex = tab) {
            listOf("Baza", "Manbalar", "Xotira").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        when (tab) { 0 -> DocsTab(g); 1 -> SourcesTab(g); else -> MemoryTab(g) }
    }
}

@Composable
private fun DocsTab(g: AppGraph) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v by g.db.version.collectAsStateWithLifecycle()
    var docs by remember { mutableStateOf<List<KDoc>>(emptyList()) }
    var count by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<KHit>?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(v) { docs = g.db.docs(); count = g.db.count() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Bazada $count ta hujjat. AI ularni internetsiz ham ishlatadi.", fontWeight = FontWeight.Medium)
            Hint("Avto-o'rganish har 6 soatda (internet bo'lsa) yangiliklar va kuzatilayotgan mavzularni yuklaydi.")
            Button(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    val r = runCatching { g.learner.updateAll() }
                    busy = false
                    toast(ctx, r.fold({ "Yangi: ${it.added} ta" + if (it.errors.isNotEmpty()) " · xatolar: ${it.errors.size}" else "" }, { "Xato: ${it.message}" }))
                }
            }, modifier = Modifier.padding(vertical = 6.dp)) { Text(if (busy) "Yangilanmoqda…" else "⟳ Hozir yangilash") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, Modifier.weight(1f), label = { Text("Bazadan qidirish") }, singleLine = true)
                TextButton(onClick = { scope.launch { hits = if (query.isBlank()) null else g.db.search(query, 10) } }) { Text("Izla") }
            }
        }
        hits?.let { h ->
            item { SectionTitle("Natijalar (${h.size})") }
            items(h, key = { "h" + it.docId + it.text.hashCode() }) { r ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text(r.title, fontWeight = FontWeight.SemiBold); Text(r.text.take(400), style = MaterialTheme.typography.bodySmall) } }
            }
        }
        item { SectionTitle("So'nggi hujjatlar") }
        items(docs, key = { it.id }) { d ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.title, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Hint("${d.kind} · ${d.source} · ${fmt(d.created)}")
                        Text(d.preview, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                    }
                    TextButton(onClick = { scope.launch { g.db.deleteDoc(d.id) } }) { Text("✕") }
                }
            }
        }
    }
}

@Composable
private fun SourcesTab(g: AppGraph) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v by g.db.version.collectAsStateWithLifecycle()
    var feeds by remember { mutableStateOf<List<Feed>>(emptyList()) }
    var topics by remember { mutableStateOf<List<Topic>>(emptyList()) }
    var feedUrl by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(v) { feeds = g.db.feeds(); topics = g.db.topics() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        item {
            SectionTitle("Kuzatiladigan mavzular")
            Hint("AI bu mavzular bo'yicha internetdan o'qib, bazani muntazam to'ldiradi.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(topic, { topic = it }, Modifier.weight(1f), label = { Text("Mavzu (masalan: sun'iy intellekt)") }, singleLine = true)
                TextButton(enabled = topic.isNotBlank() && !busy, onClick = {
                    val t = topic.trim(); topic = ""; busy = true
                    scope.launch {
                        g.db.addTopic(t)
                        val n = runCatching { g.learner.learnTopic(t, 3) }.getOrElse { toast(ctx, "Xato: ${it.message}"); 0 }
                        busy = false; toast(ctx, "\"$t\": $n ta sahifa o'rganildi")
                    }
                }) { Text("Qo'sh") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        items(topics, key = { "t" + it.id }) { t ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("🔎 " + t.topic); Hint("Oxirgi: " + fmt(t.lastFetch)) }
                TextButton(onClick = { scope.launch { g.db.removeTopic(t.id) } }) { Text("✕") }
            }
        }
        item {
            SectionTitle("Yangilik manbalari (RSS/Atom)")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(feedUrl, { feedUrl = it }, Modifier.weight(1f), label = { Text("https://…/rss") }, singleLine = true)
                TextButton(enabled = feedUrl.startsWith("https://"), onClick = { val u = feedUrl.trim(); feedUrl = ""; scope.launch { g.db.addFeed(u, u.substringAfter("://").substringBefore('/')) } }) { Text("Qo'sh") }
            }
        }
        items(feeds, key = { "f" + it.id }) { f ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("📰 " + f.title.ifBlank { f.url }, maxLines = 1); Hint(f.url + " · " + fmt(f.lastFetch)) }
                TextButton(onClick = { scope.launch { g.db.removeFeed(f.id) } }) { Text("✕") }
            }
        }
    }
}

@Composable
private fun MemoryTab(g: AppGraph) {
    val scope = rememberCoroutineScope()
    val v by g.db.version.collectAsStateWithLifecycle()
    var facts by remember { mutableStateOf<List<Fact>>(emptyList()) }
    var newFact by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Fact?>(null) }
    var editText by remember { mutableStateOf("") }
    LaunchedEffect(v) { facts = g.db.facts().reversed() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        item {
            Hint("AI siz haqingizda eslab qolgan faktlar. Chatda \"Eslab qol: …\" deb yozsangiz ham qo'shiladi.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newFact, { newFact = it }, Modifier.weight(1f), label = { Text("Yangi fakt") })
                TextButton(enabled = newFact.isNotBlank(), onClick = { val f = newFact; newFact = ""; scope.launch { g.db.addFact(f, "qo'lda") } }) { Text("Qo'sh") }
            }
            if (facts.isNotEmpty()) OutlinedButton(onClick = { scope.launch { g.db.clearFacts() } }) { Text("Hammasini o'chirish") }
        }
        items(facts, key = { it.id }) { f ->
            if (editing?.id == f.id) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(editText, { editText = it }, Modifier.weight(1f))
                    TextButton(onClick = { scope.launch { g.db.updateFact(f.id, editText) }; editing = null }) { Text("OK") }
                }
            } else Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("• " + f.text, Modifier.weight(1f))
                TextButton(onClick = { editing = f; editText = f.text }) { Text("✎") }
                TextButton(onClick = { scope.launch { g.db.deleteFact(f.id) } }) { Text("✕") }
            }
        }
    }
}

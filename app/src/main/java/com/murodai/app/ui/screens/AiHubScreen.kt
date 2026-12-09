package com.murodai.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.engine.EngineState
import com.murodai.app.engine.ModelCatalog
import com.murodai.app.engine.ModelFormat
import com.murodai.app.engine.Msg
import com.murodai.app.engine.ProviderAccount
import com.murodai.app.engine.ProviderPresets
import com.murodai.app.engine.RemoteEngine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

@Composable
fun AiHubScreen(g: AppGraph, onBack: (() -> Unit)?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val err by g.lastError.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenBar("⚡ AI'lar", onBack)
        TabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("📱 Offlayn modellar") })
            Tab(tab == 1, { tab = 1 }, text = { Text("☁ Onlayn AI'lar") })
        }
        err?.let {
            Card(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⚠ $it", Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { g.lastError.value = null }) { Text("OK") }
                }
            }
        }
        if (tab == 0) LocalModels(g) else OnlineProviders(g)
    }
}

@Composable
private fun LocalModels(g: AppGraph) {
    val scope = rememberCoroutineScope()
    val task by g.modelTask.collectAsStateWithLifecycle()
    val libV by g.libraryVersion.collectAsStateWithLifecycle()
    val active by g.hub.activeLocal.collectAsStateWithLifecycle()
    val activeState = active?.state?.collectAsStateWithLifecycle()?.value
    val installed = remember(libV, task) { g.library.list() }
    var url by rememberSaveable { mutableStateOf("") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) g.installModel("Import") { p -> g.library.importUri(uri, p) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Bu build'dagi dvigatellar:", fontWeight = FontWeight.SemiBold)
            if (g.hub.localEngines.isEmpty()) Hint("Lokal dvigatel o'chirilgan (faqat onlayn build).")
            g.hub.localEngines.forEach { Text("• ${it.title} — .${it.format.ext}") }
            Hint("Qo'llab-quvvatlanadi: ${ModelFormat.entries.joinToString { "." + it.ext }}. Yangi format = yangi adapter, ilovaning qolgan qismi o'zgarmaydi.")
            Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Faol model", style = MaterialTheme.typography.labelLarge)
                    Text(
                        when (activeState) {
                            is EngineState.Ready -> "🟢 ${activeState.model} · ${activeState.detail}"
                            is EngineState.Loading -> "🟡 Yuklanmoqda: ${activeState.model}"
                            is EngineState.Failed -> "🔴 ${activeState.message}"
                            else -> "⚪ Model yuklanmagan"
                        },
                    )
                    if (active != null) TextButton(onClick = { scope.launch { g.hub.unloadAll(); g.updateSettings { it.copy(activeModel = null) } } }) { Text("Xotiradan bo'shatish") }
                }
            }
            task?.let { Text(it, Modifier.padding(top = 8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = { importer.launch(arrayOf("*/*")) }, enabled = task == null) { Text("📂 Fayldan o'rnatish") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(url, { url = it }, Modifier.weight(1f), label = { Text("Model URL (https://…/model.gguf)") }, singleLine = true)
                TextButton(enabled = url.startsWith("https://") && task == null, onClick = { val u = url.trim(); url = ""; g.installModel("Yuklab olish") { p -> g.library.download(u, p) } }) { Text("Yukla") }
            }
            SectionTitle("O'rnatilgan modellar")
            if (installed.isEmpty()) Hint("Hali model yo'q. Pastdagi katalogdan tanlang yoki o'z .gguf faylingizni o'rnating.")
        }
        items(installed, key = { it.path }) { m ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(m.fileName, fontWeight = FontWeight.SemiBold)
                    Hint("${m.format.title} · ${m.sizeBytes / 1_048_576} MB" + (m.sha256?.let { " · sha256 ${it.take(10)}…" } ?: ""))
                    Row {
                        TextButton(onClick = { g.loadModel(m) }) { Text("▶ Ishga tushirish") }
                        TextButton(onClick = { scope.launch { if (activeState is EngineState.Ready && activeState.model == m.fileName) g.hub.unloadAll(); g.library.delete(m); g.libraryChanged() } }) { Text("O'chirish") }
                    }
                }
            }
        }
        item { SectionTitle("Katalog (Hugging Face, GGUF)") }
        items(ModelCatalog, key = { it.url }) { c ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(c.name, fontWeight = FontWeight.Medium); Hint("${c.note} · ~${c.sizeMb} MB") }
                    TextButton(enabled = task == null, onClick = { g.installModel(c.name) { p -> g.library.download(c.url, p) } }) { Text("Yukla") }
                }
            }
        }
    }
}

@Composable
private fun OnlineProviders(g: AppGraph) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val accounts by g.providers.accounts.collectAsStateWithLifecycle()
    val settings by g.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ProviderAccount?>(null) }
    var testResult by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Hint(
                "Boshqa AI'larni o'zingizning API kalitlaringiz bilan ulang. Har bir xizmatga bir nechta kalit qo'shish mumkin — limit tugasa, " +
                    "keyingisiga avtomatik o'tadi. Kalitlar Android Keystore bilan shifrlanadi va faqat o'sha xizmatga yuboriladi.",
            )
            Button(onClick = { editing = ProviderAccount(UUID.randomUUID().toString(), "", ProviderPresets[0].baseUrl, ProviderPresets[0].exampleModel, 0) }, modifier = Modifier.padding(top = 8.dp)) {
                Text("+ AI qo'shish")
            }
        }
        items(accounts, key = { it.id }) { a ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text((if (settings.defaultProvider == a.id) "⭐ " else "") + a.name, fontWeight = FontWeight.SemiBold)
                            Hint("${a.model} · ${a.keyCount} ta kalit")
                        }
                        Switch(a.enabled, { g.providers.setEnabled(a.id, it) })
                    }
                    Row {
                        TextButton(onClick = { editing = a }) { Text("Tahrir") }
                        TextButton(onClick = { g.updateSettings { it.copy(defaultProvider = a.id) } }) { Text("Asosiy") }
                        TextButton(onClick = {
                            testResult = "Tekshirilmoqda…"
                            scope.launch {
                                testResult = runCatching {
                                    val sb = StringBuilder()
                                    withTimeout(45_000) { RemoteEngine(a, { g.providers.keys(a.id) }).generate(listOf(Msg("user", "Salom! Bir jumlada o'zingni tanishtir.")), 80).collect { sb.append(it) } }
                                    "✅ ${a.name}: ${sb.toString().take(200)}"
                                }.getOrElse { "❌ ${a.name}: ${it.message}" }
                            }
                        }) { Text("Sinash") }
                        TextButton(onClick = { g.providers.remove(a.id) }) { Text("O'chirish") }
                    }
                }
            }
        }
        testResult?.let { item { Text(it, Modifier.padding(4.dp)) } }
    }

    editing?.let { acc ->
        var name by remember(acc.id) { mutableStateOf(acc.name) }
        var base by remember(acc.id) { mutableStateOf(acc.baseUrl) }
        var model by remember(acc.id) { mutableStateOf(acc.model) }
        var keys by remember(acc.id) { mutableStateOf("") }
        var presetOpen by remember { mutableStateOf(false) }
        var keyUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (acc.name.isBlank()) "Yangi AI" else acc.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column {
                        OutlinedButton(onClick = { presetOpen = true }) { Text("Shablon tanlash ▾") }
                        DropdownMenu(presetOpen, { presetOpen = false }) {
                            ProviderPresets.forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                    name = p.name.substringBefore(" ("); base = p.baseUrl; model = p.exampleModel; keyUrl = p.keyUrl; presetOpen = false
                                })
                            }
                        }
                    }
                    if (keyUrl.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri(keyUrl) } }) { Text("Kalitni olish sahifasi ↗") }
                    OutlinedTextField(name, { name = it }, label = { Text("Nomi") }, singleLine = true)
                    OutlinedTextField(base, { base = it }, label = { Text("Base URL") }, singleLine = true)
                    OutlinedTextField(model, { model = it }, label = { Text("Model") }, singleLine = true)
                    OutlinedTextField(keys, { keys = it }, label = { Text(if (acc.keyCount > 0) "Yangi kalitlar (bo'sh = eskisi qoladi)" else "API kalit(lar), har biri yangi qatorda") }, minLines = 2, maxLines = 5)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && base.startsWith("https://") && model.isNotBlank(), onClick = {
                    val list = keys.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    g.providers.save(acc.copy(name = name.trim(), baseUrl = base.trim().trimEnd('/'), model = model.trim()), list.ifEmpty { null })
                    if (settings.defaultProvider == null) g.updateSettings { it.copy(defaultProvider = acc.id) }
                    editing = null
                    toast(ctx, "Saqlandi")
                }) { Text("Saqlash") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Bekor") } },
        )
    }
}

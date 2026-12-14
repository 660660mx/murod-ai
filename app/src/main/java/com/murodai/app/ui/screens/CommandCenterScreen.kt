package com.murodai.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.orchestrator.ExecMode
import com.murodai.app.buildx.orchestrator.IntentRouter
import com.murodai.app.buildx.orchestrator.RunLog
import com.murodai.app.buildx.orchestrator.RunResult

private val examples = listOf(
    "Menga onlayn do'kon sayti yarat: katalog, savat, buyurtma formasi, dark rejim",
    "iPhone va Android uchun vazifalar ro'yxati PWA ilovasini yarat",
    "Ilon o'yinini yasab ber, telefonda barmoq bilan boshqarilsin",
    "Google'dan Jetpack Compose animatsiyalari haqida qidir",
    "GitHub'dan markdown editor qidir",
    "barcha AI'lardan so'ra: mobil ilova uchun qaysi ma'lumotlar bazasi yaxshi?",
    "Loyihaga kontakt formasi va xarita qo'sh",
)

/** AI buyruq markazi: ovoz yoki matn → tushunish → reja → bajarish → tekshirish → natija. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandCenterScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val o = g.buildx.orchestrator
    val runs by o.runs.collectAsStateWithLifecycle()
    val active by o.activeProject.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(ExecMode.PROFESSIONAL) }
    var lang by rememberSaveable { mutableStateOf("uz-UZ") }
    val busy = runs.any { it.running }
    val preview = IntentRouter.parse(text)

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar("AI buyruq markazi", onBack) { TextButton(onClick = { go("projects") }) { Text("Loyihalar") } }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Hint("Nima yaratmoqchi, topmoqchi yoki o'zgartirmoqchi ekaningizni yozing yoki 🎙 bilan ayting. Tizim o'zi tushunadi, reja tuzadi, bajaradi va tekshiradi.")
                active?.let { id -> Spacer(Modifier.height(6.dp)); Pill("📁 Faol loyiha: $id", MaterialTheme.colorScheme.tertiaryContainer) { go("projects") } }
            }
            if (runs.isEmpty()) {
                item { SectionTitle("Misollar") }
                items(examples) { ex -> Card(onClick = { text = ex }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text("✦ $ex", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) } }
            }
            items(runs, key = { it.id }) { r -> RunCard(g, r, go) }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ExecMode.entries.forEach { m -> Pill(m.title, if (m == mode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { mode = m } }
                listOf("uz-UZ" to "UZ", "ru-RU" to "RU", "en-US" to "EN").forEach { (t, l) -> Pill("🎙$l", if (t == lang) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant) { lang = t } }
            }
            Hint(mode.hint + if (text.isNotBlank()) " · aniqlangan: ${preview.intent.title}" else "")
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Buyruq yoki savol…") }, maxLines = 5, shape = RoundedCornerShape(18.dp))
                Spacer(Modifier.width(6.dp))
                VoiceButton(g, lang, onPartial = { text = it }) { t -> text = t }
                Spacer(Modifier.width(6.dp))
                if (busy) FilledIconButton(onClick = { o.cancel() }, modifier = Modifier.width(52.dp).height(52.dp)) { Text("✕", fontSize = 18.sp) }
                else FilledIconButton(onClick = { if (text.isNotBlank()) { o.submit(text, mode); text = "" } else toast(context, "Buyruq yozing yoki ayting") },
                    modifier = Modifier.width(52.dp).height(52.dp)) { Text("➤", fontSize = 18.sp) }
            }
        }
    }
}

@Composable
private fun RunCard(g: AppGraph, r: RunLog, go: (String) -> Unit) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.intent.title} · ${r.mode.title}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                if (r.running) CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
            }
            Text(r.command, fontWeight = FontWeight.SemiBold)
            r.steps.forEach { Hint("• $it") }
            r.error?.let { Text("❌ $it", color = Color(0xFFDC2626), style = MaterialTheme.typography.bodySmall) }
            when (val res = r.result) {
                null -> Unit
                is RunResult.Project -> {
                    Text("📁 ${res.meta.name} — ${g.buildx.workspace.files(res.meta.id).size} fayl", fontWeight = FontWeight.SemiBold)
                    if (res.summary.isNotBlank()) Text(res.summary, style = MaterialTheme.typography.bodySmall)
                    if (res.diff.isNotBlank()) Text(res.diff, style = MaterialTheme.typography.bodySmall)
                    if (res.issues.isEmpty()) Text("✅ Statik tekshiruv: muammo topilmadi", color = Color(0xFF16A34A), style = MaterialTheme.typography.bodySmall)
                    else { Text("⚠ Qolgan muammolar (${res.issues.size}):", color = Color(0xFFF59E0B)); res.issues.take(8).forEach { Hint("– $it") } }
                    Row {
                        Button(onClick = { g.buildx.orchestrator.setActiveProject(res.meta.id); go("projects") }) { Text("Ochish va ko'rish") }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(onClick = { g.buildx.orchestrator.setActiveProject(res.meta.id); go("buildcenter") }) { Text("Build") }
                    }
                }
                is RunResult.Research -> {
                    RichText(res.report.answer)
                    Hint("Manbalar (${res.report.read} ta sahifa o'qildi${res.report.aiUsed?.let { ", AI: $it" } ?: ""}):")
                    res.report.sources.forEachIndexed { i, h -> TextButton(onClick = { g.openInBrowser(h.url); go("research") }) { Text("[${i + 1}] ${h.title.take(70)} · ${h.engine}", style = MaterialTheme.typography.bodySmall) } }
                    Hint(res.report.searchSources.joinToString(" · ") { (if (it.ok) "✓" else "✗") + it.name + "(${it.count})" })
                }
                is RunResult.Repos -> {
                    if (res.repos.isEmpty()) Hint("Hech narsa topilmadi")
                    res.repos.take(15).forEach { repo ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text("${repo.fullName}  ★${repo.stars}", fontWeight = FontWeight.SemiBold)
                            Hint(listOfNotNull(repo.language, repo.license, repo.description.take(140).ifBlank { null }).joinToString(" · "))
                            Row {
                                TextButton(onClick = { g.buildx.orchestrator.submit("${repo.htmlUrl} ni ko'chir", ExecMode.INSTANT) }) { Text("Ko'chirish") }
                                TextButton(onClick = { g.buildx.orchestrator.submit("${repo.htmlUrl} ni faol loyihaga birlashtir", ExecMode.INSTANT) }) { Text("Birlashtirish") }
                                TextButton(onClick = { g.openInBrowser(repo.htmlUrl); go("research") }) { Text("Ko'rish") }
                            }
                        }
                    }
                }
                is RunResult.Text -> { Text(res.title, fontWeight = FontWeight.SemiBold); RichText(res.text) }
                is RunResult.Answers -> {
                    res.synthesis?.let { Text("🧠 Yakuniy xulosa", fontWeight = FontWeight.SemiBold); RichText(it) }
                    res.answers.forEach { (m, a) -> Text("— $m", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall); RichText(a.take(3000)) }
                }
                is RunResult.OpenBrowser -> { TextButton(onClick = { g.openInBrowser(res.url); go("research") }) { Text("🌐 ${res.url.take(60)} — ochish") } }
                is RunResult.Build -> { Text("🏗 ${res.note}"); TextButton(onClick = { go("buildcenter") }) { Text("Build markazi") } }
            }
            if (r.result != null) Row {
                TextButton(onClick = { copyToClipboard(context, describe(r)) }) { Text("Nusxalash") }
                TextButton(onClick = { g.speaker.speak(describe(r).take(1500), "uz-UZ") }) { Text("🔊 O'qib berish") }
            }
        }
    }
}

private fun describe(r: RunLog): String = when (val res = r.result) {
    is RunResult.Research -> res.report.answer
    is RunResult.Text -> res.text
    is RunResult.Answers -> res.synthesis ?: res.answers.joinToString("\n\n") { "${it.first}: ${it.second}" }
    is RunResult.Project -> res.summary
    is RunResult.Repos -> res.repos.joinToString("\n") { it.fullName }
    is RunResult.OpenBrowser -> res.url
    is RunResult.Build -> res.note
    null -> r.error.orEmpty()
}

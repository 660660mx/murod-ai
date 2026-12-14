package com.murodai.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.build.CmApp
import com.murodai.app.buildx.build.CmBuild
import com.murodai.app.buildx.build.CodemagicJson
import com.murodai.app.buildx.core.KeyVault
import com.murodai.app.buildx.orchestrator.NameKit
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Build markazi: Codemagic orqali Android APK, iOS (Mac host), Flutter build'lari — telefondan boshqariladi. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildCenterScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val cm = g.buildx.codemagic
    val vault = g.buildx.vault
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by g.buildx.orchestrator.activeProject.collectAsStateWithLifecycle()
    val meta = remember(active) { active?.let { runCatching { g.buildx.workspace.meta(it) }.getOrNull() } }
    val yamlWf = remember(active) { active?.let { id -> runCatching { NameKit.firstWorkflowId(g.buildx.workspace.read(id, "codemagic.yaml")) }.getOrNull() } }
    var appId by rememberSaveable { mutableStateOf(vault.get(KeyVault.Key.CODEMAGIC_APP).orEmpty()) }
    var workflow by rememberSaveable(active) { mutableStateOf(yamlWf ?: "murod-ai-full") }
    var branch by rememberSaveable(active) { mutableStateOf(meta?.remote?.substringAfter('@', "")?.ifBlank { null } ?: "build-ultimate-x") }
    var apps by remember { mutableStateOf<List<CmApp>>(emptyList()) }
    var build by remember { mutableStateOf<CmBuild?>(null) }
    var buildId by rememberSaveable { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var watcher by remember { mutableStateOf<Job?>(null) }

    fun watch(id: String) {
        watcher?.cancel()
        watcher = scope.launch {
            runCatching { cm.watch(id) { b -> build = b } }.onFailure { msg = "Kuzatish xatosi: ${it.message}" }
        }
    }
    LaunchedEffect(Unit) { buildId?.let { watch(it) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenBar("Build markazi", onBack)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Platformalar haqiqati", fontWeight = FontWeight.SemiBold)
                Hint("• Android APK — Codemagic (mac_mini_m2), telefondan boshqariladi.\n• iOS — Codemagic'ning Mac mashinasida; iPhone'ga o'rnatish/TestFlight uchun Apple Developer hisobi va imzo sozlamasi shart.\n• iPhone'ga Mac'siz — PWA (Loyihalar → Nashr → PWA).\n• Godot o'yinlar — telefondagi Godot muharririda eksport.\n• Unity/Unreal muharrirlari Android'da ishlamaydi.")
                meta?.let { Hint("Faol loyiha: ${it.name}" + if (it.remote.isBlank()) " — hali GitHub'ga yuklanmagan (Loyihalar → Nashr)" else " · ${it.remote}") }
            }
        }
        if (!cm.configured) KeysPanel(g, listOf(KeyVault.Key.CODEMAGIC), "Codemagic kaliti")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Yangi build", fontWeight = FontWeight.SemiBold)
                Row {
                    OutlinedButton(onClick = { scope.launch { runCatching { cm.apps() }.onSuccess { apps = it; msg = "${it.size} ta ilova" }.onFailure { msg = it.message } } }) { Text("Ilovalar ro'yxati") }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = { workflow = "murod-ai-full"; branch = "build-ultimate-x" }) { Text("Build X'ning o'zi") }
                }
                if (apps.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    apps.forEach { a -> Pill(a.name, if (a.id == appId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { appId = a.id; vault.set(KeyVault.Key.CODEMAGIC_APP, a.id) } }
                }
                OutlinedTextField(appId, { appId = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Ilova ID (appId)") })
                OutlinedTextField(workflow, { workflow = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Workflow ID" + if (yamlWf != null) " (loyihadan: $yamlWf)" else "") })
                OutlinedTextField(branch, { branch = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Branch") })
                Button(enabled = appId.isNotBlank() && workflow.isNotBlank() && branch.isNotBlank(), onClick = {
                    vault.set(KeyVault.Key.CODEMAGIC_APP, appId)
                    scope.launch {
                        msg = "Boshlanmoqda…"
                        runCatching { cm.start(appId.trim(), workflow.trim(), branch.trim()) }
                            .onSuccess { buildId = it; msg = "Build ID: $it"; watch(it) }
                            .onFailure { msg = "Xato: ${it.message}" }
                    }
                }) { Text("▶ Build boshlash") }
                msg?.let { Hint(it) }
            }
        }
        build?.let { b ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Holat: ${CodemagicJson.statusTitle(b.status)}", fontWeight = FontWeight.SemiBold,
                        color = if (b.finished && !b.succeeded) Color(0xFFDC2626) else Color.Unspecified)
                    if (!b.finished) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Hint("${b.workflowId} @ ${b.branch} · boshlangan: ${b.startedAt ?: "—"} · tugagan: ${b.finishedAt ?: "—"}")
                    b.artifacts.forEach { a ->
                        Row {
                            Text("📦 ${a.name} (${a.sizeBytes / 1024} KB)", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching { cm.publicUrl(a.url) }
                                        .onSuccess { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                        .onFailure { toast(context, "Havola olinmadi: ${it.message}") }
                                }
                            }) { Text("Yuklab olish") }
                        }
                    }
                    Row {
                        if (!b.finished) TextButton(onClick = { scope.launch { runCatching { cm.cancel(b.id) }; buildId?.let { watch(it) } } }) { Text("Bekor qilish", color = Color(0xFFDC2626)) }
                        TextButton(onClick = { buildId?.let { watch(it) } }) { Text("Yangilash") }
                        TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://codemagic.io/app/$appId/build/${b.id}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text("Log (sayt)") }
                    }
                }
            }
        }
        if (cm.configured) KeysPanel(g, listOf(KeyVault.Key.CODEMAGIC), "Codemagic kaliti")
        TextButton(onClick = { go("projects") }) { Text("Loyihalar →") }
    }
}

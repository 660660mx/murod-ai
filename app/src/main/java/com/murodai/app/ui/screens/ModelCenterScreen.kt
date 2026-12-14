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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.ai.ApiProtocol
import com.murodai.app.buildx.ai.AuthType
import com.murodai.app.buildx.ai.Capability
import com.murodai.app.buildx.ai.ModelProfile
import com.murodai.app.buildx.ai.ProviderConfig
import com.murodai.app.buildx.ai.ProviderTemplates
import com.murodai.app.buildx.ai.TaskKind
import kotlinx.coroutines.launch

/** Model markazi: istalgan provayder/model qo'shish, sinash, statistika va marshrut ko'rinishi (master prompt 3.5). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelCenterScreen(g: AppGraph, onBack: (() -> Unit)?) {
    val x = g.buildx
    val providers by x.models.providers.collectAsStateWithLifecycle()
    val models by x.models.models.collectAsStateWithLifecycle()
    val stats by x.ai.stats.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val testing = remember { mutableStateMapOf<String, String>() }
    var adding by remember { mutableStateOf(false) }
    var routeTask by remember { mutableStateOf(TaskKind.CODE) }

    Column(Modifier.fillMaxSize()) {
        ScreenBar("Model markazi", onBack) { TextButton(onClick = { adding = !adding }) { Text(if (adding) "Yopish" else "+ Qo'shish") } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (adding) item { AddProviderForm(onSave = { p, keys, m -> val saved = x.models.saveProvider(p, keys); x.models.saveModel(m.copy(providerId = saved.id)); adding = false; toast(context, "Saqlandi: ${saved.name}") }) }

            item {
                SectionTitle("Marshrutlash (qaysi vazifaga qaysi model)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskKind.entries.forEach { t ->
                        Pill(t.title, if (t == routeTask) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { routeTask = t }
                    }
                }
                val d = remember(routeTask, models, providers, stats) { x.ai.decide(routeTask) }
                Spacer(Modifier.height(6.dp))
                if (d == null) Hint("Bu vazifa uchun mos va tayyor model yo'q (imkoniyat: ${routeTask.needs.joinToString { it.title }}).")
                else {
                    Text("→ ${d.model.displayName}", fontWeight = FontWeight.SemiBold)
                    Hint(d.reason)
                    if (d.fallbacks.isNotEmpty()) Hint("Zaxira: " + d.fallbacks.joinToString { it.displayName })
                }
            }

            item { SectionTitle("Provayderlar (${providers.size})") }
            if (providers.isEmpty()) item { Hint("Hali provayder yo'q. «+ Qo'shish» — OpenAI, Claude, Gemini, OpenRouter, Ollama yoki istalgan HTTP API.") }
            items(providers, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold)
                                Hint("${p.protocol.title} · ${p.baseUrl}")
                                Hint(if (p.auth == AuthType.NONE) "Kalitsiz" else "${p.keyCount} kalit (shifrlangan)" + if (p.rpmLimit > 0) " · ${p.rpmLimit} so'rov/daq" else "")
                            }
                            Switch(checked = p.enabled, onCheckedChange = { x.models.saveProvider(p.copy(enabled = it)) })
                        }
                        Row {
                            var newKey by remember(p.id) { mutableStateOf("") }
                            OutlinedTextField(newKey, { newKey = it }, Modifier.weight(1f), label = { Text("Yana kalit") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                            TextButton(onClick = { if (newKey.isNotBlank()) { x.models.saveProvider(p, x.models.keys(p.id) + newKey); newKey = "" } }) { Text("Qo'shish") }
                        }
                        TextButton(onClick = { x.models.removeProvider(p.id) }) { Text("Provayderni o'chirish", color = Color(0xFFDC2626)) }
                    }
                }
            }

            item { SectionTitle("Modellar (${models.size})") }
            items(models, key = { it.id }) { m ->
                val s = stats[m.id]
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.displayName, fontWeight = FontWeight.SemiBold)
                                Hint("${x.models.provider(m.providerId)?.name ?: "?"} · ${m.contextTokens / 1000}K kontekst")
                                Hint(m.capabilities.joinToString { it.title })
                            }
                            Switch(checked = m.enabled, onCheckedChange = { x.models.saveModel(m.copy(enabled = it)) })
                        }
                        Hint(
                            if (s == null || s.calls == 0) "Statistika: hali chaqirilmagan"
                            else "Statistika: ${s.successes}/${s.calls} muvaffaqiyat · ${s.avgLatencyMs?.let { "$it ms" } ?: "—"} · tokenlar ${s.inputTokens}/${s.outputTokens}" +
                                (s.lastError?.let { "\nOxirgi xato: ${it.take(120)}" } ?: ""),
                        )
                        testing[m.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Row {
                            TextButton(onClick = {
                                testing[m.id] = "Sinalmoqda…"
                                scope.launch {
                                    testing[m.id] = x.ai.test(m).fold(
                                        { "✅ ${it.latencyMs} ms · «${it.text.trim().take(60)}»" },
                                        { "❌ ${it.message?.take(200)}" },
                                    )
                                }
                            }) { Text("Ulanishni sinash") }
                            TextButton(onClick = { x.models.removeModel(m.id) }) { Text("O'chirish", color = Color(0xFFDC2626)) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddProviderForm(onSave: (ProviderConfig, List<String>, ModelProfile) -> Unit) {
    var tpl by remember { mutableStateOf(ProviderTemplates.first()) }
    var name by remember { mutableStateOf(tpl.config.name) }
    var url by remember { mutableStateOf(tpl.config.baseUrl) }
    var protocol by remember { mutableStateOf(tpl.config.protocol) }
    var auth by remember { mutableStateOf(tpl.config.auth) }
    var authName by remember { mutableStateOf(tpl.config.authName) }
    var path by remember { mutableStateOf(tpl.config.path) }
    var body by remember { mutableStateOf(tpl.config.bodyTemplate) }
    var respPath by remember { mutableStateOf(tpl.config.responsePath) }
    var keys by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(tpl.exampleModel) }
    var caps by remember { mutableStateOf(tpl.caps) }
    var ctx by remember { mutableStateOf("128000") }
    var inPrice by remember { mutableStateOf("") }
    var outPrice by remember { mutableStateOf("") }

    fun applyTemplate(t: com.murodai.app.buildx.ai.ProviderTemplate) {
        tpl = t; name = t.config.name; url = t.config.baseUrl; protocol = t.config.protocol; auth = t.config.auth
        authName = t.config.authName; path = t.config.path; body = t.config.bodyTemplate; respPath = t.config.responsePath
        model = t.exampleModel; caps = t.caps
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Yangi provayder va model", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ProviderTemplates.forEach { t -> Pill(t.name, if (t == tpl) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { applyTemplate(t) } }
            }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nomi") }, singleLine = true)
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Base URL") }, singleLine = true)
            Hint("Protokol")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApiProtocol.entries.forEach { pr -> Pill(pr.title, if (pr == protocol) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { protocol = pr } }
            }
            Hint("Avtorizatsiya")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuthType.entries.forEach { a -> Pill(a.title, if (a == auth) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { auth = a } }
            }
            if (auth == AuthType.HEADER || auth == AuthType.QUERY) OutlinedTextField(authName, { authName = it }, Modifier.fillMaxWidth(), label = { Text(if (auth == AuthType.HEADER) "Sarlavha nomi (masalan x-api-key)" else "Parametr nomi (masalan key)") }, singleLine = true)
            if (protocol == ApiProtocol.CUSTOM_TEMPLATE) {
                OutlinedTextField(path, { path = it }, Modifier.fillMaxWidth(), label = { Text("Yo'l (endpoint)") }, singleLine = true)
                OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("So'rov shabloni (JSON)") }, minLines = 3)
                Hint("O'rinbosarlar: {{model}} {{prompt}} {{system}} {{messages_json}} {{max_tokens}}")
                OutlinedTextField(respPath, { respPath = it }, Modifier.fillMaxWidth(), label = { Text("Javob yo'li (masalan output.text)") }, singleLine = true)
            }
            if (auth != AuthType.NONE) OutlinedTextField(keys, { keys = it }, Modifier.fillMaxWidth(), label = { Text("API kalitlar (har biri yangi qatorda)") }, minLines = 2, visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("Model identifikatori") }, singleLine = true)
            Hint("Imkoniyatlar (siz e'lon qilasiz — router shunga qarab tanlaydi)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Capability.entries.forEach { c ->
                    Pill((if (c in caps) "✓ " else "") + c.title, if (c in caps) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                        caps = if (c in caps) caps - c else caps + c
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(ctx, { ctx = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("Kontekst") }, singleLine = true)
                OutlinedTextField(inPrice, { inPrice = it }, Modifier.weight(1f), label = { Text("$/1M kirish") }, singleLine = true)
                OutlinedTextField(outPrice, { outPrice = it }, Modifier.weight(1f), label = { Text("$/1M chiqish") }, singleLine = true)
            }
            val valid = name.isNotBlank() && url.startsWith("http") && model.isNotBlank() && caps.isNotEmpty()
            Button(enabled = valid, onClick = {
                val p = ProviderConfig(
                    id = "", name = name.trim(), baseUrl = url.trim(), protocol = protocol, auth = auth, authName = authName.trim(),
                    path = path.trim(), bodyTemplate = body, responsePath = respPath.trim(),
                )
                val m = ModelProfile(
                    id = "", providerId = "", modelName = model.trim(), capabilities = caps,
                    contextTokens = ctx.toIntOrNull() ?: 8000, inputPricePerM = inPrice.toDoubleOrNull(), outputPricePerM = outPrice.toDoubleOrNull(),
                )
                onSave(p, keys.lines().map { it.trim() }.filter { it.isNotEmpty() }, m)
            }) { Text("Saqlash") }
            Hint("Kalitlar Android Keystore bilan shifrlanadi va hech qachon log yoki AI kontekstiga yuborilmaydi.")
        }
    }
}

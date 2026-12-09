package com.murodai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.BuildConfig
import com.murodai.app.core.AppSettings
import com.murodai.app.core.DeviceMonitor
import com.murodai.app.core.DeviceSnapshot
import com.murodai.app.ui.Routes
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val s by g.settings.collectAsStateWithLifecycle()
    var name by rememberSaveable(s.userName) { mutableStateOf(s.userName) }
    var persona by rememberSaveable(s.persona) { mutableStateOf(s.persona) }
    var snap by remember { mutableStateOf<DeviceSnapshot?>(null) }
    LaunchedEffect(Unit) { while (true) { snap = g.monitor.snapshot(); delay(3000) } }

    Column(Modifier.fillMaxSize()) {
        ScreenBar("⚙ Sozlamalar", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionTitle("Siz haqingizda")
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Ismingiz") }, singleLine = true)
            SectionTitle("AI xarakteri")
            OutlinedTextField(persona, { persona = it }, Modifier.fillMaxWidth(), minLines = 3)
            Row {
                Button(onClick = { g.updateSettings { it.copy(userName = name.trim(), persona = persona.trim().ifBlank { AppSettings.DEFAULT_PERSONA }) }; toast(ctx, "Saqlandi") }) { Text("Saqlash") }
                TextButton(onClick = { persona = AppSettings.DEFAULT_PERSONA }) { Text("Standart") }
            }
            SectionTitle("Ishlash rejimi")
            Toggle("Faqat offlayn (internetga hech narsa yuborilmaydi)", s.offlineOnly) { v -> g.updateSettings { it.copy(offlineOnly = v) } }
            Toggle("Lokal modelni birinchi ishlatish", s.preferLocal) { v -> g.updateSettings { it.copy(preferLocal = v) } }
            Toggle("GPU tezlatish (mavjud bo'lsa)", s.preferGpu) { v -> g.updateSettings { it.copy(preferGpu = v) } }
            Toggle("Avto-o'rganish: yangiliklar va mavzular (har 6 soat)", s.autoLearn) { v -> g.updateSettings { it.copy(autoLearn = v) } }
            Toggle("Agent o'qigan sahifalarni bazaga saqlash", s.learnFromSearch) { v -> g.updateSettings { it.copy(learnFromSearch = v) } }
            Text("Agent qadamlari (asbob chaqiruvlari): ${s.agentMaxSteps}")
            Slider(s.agentMaxSteps.toFloat(), { v -> g.updateSettings { it.copy(agentMaxSteps = v.toInt()) } }, valueRange = 1f..12f, steps = 10)
            SectionTitle("Mavzu")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(s.darkTheme == null, { g.updateSettings { it.copy(darkTheme = null) } }, label = { Text("Tizim") })
                FilterChip(s.darkTheme == false, { g.updateSettings { it.copy(darkTheme = false) } }, label = { Text("Yorug'") })
                FilterChip(s.darkTheme == true, { g.updateSettings { it.copy(darkTheme = true) } }, label = { Text("Qorong'i") })
            }
            SectionTitle("Boshqaruv")
            Row {
                TextButton(onClick = { go(Routes.AIHUB) }) { Text("⚡ AI'lar") }
                TextButton(onClick = { go(Routes.KNOWLEDGE) }) { Text("📚 Bilim bazasi") }
                TextButton(onClick = { go(Routes.AGENTS) }) { Text("🤖 Agentlar") }
            }
            SectionTitle("Qurilma holati")
            snap?.let { d ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Murod AI ${BuildConfig.VERSION_NAME} · GGUF: ${if (BuildConfig.LLAMA_ENABLED) "bor" else "yo'q"} · LiteRT: ${if (BuildConfig.LITERT_ENABLED) "bor" else "yo'q"}")
                        Text("${d.socModel} · Android ${d.androidVersion} · ${d.abis.joinToString()}")
                        Text("RAM: ${d.availRamMb} / ${d.totalRamMb} MB bo'sh · Xotira: ${d.freeStorageMb} MB bo'sh")
                        Text("Batareya: ${d.batteryPercent}%${if (d.charging) " ⚡" else ""} · Harorat: ${DeviceMonitor.thermalLabel(d.thermalStatus)}")
                        Text("Internet: ${if (d.networkAvailable) "bor" else "yo'q"}")
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

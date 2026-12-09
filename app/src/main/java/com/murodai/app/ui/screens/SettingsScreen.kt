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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.ui.MainViewModel

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val apiKeySet by vm.apiKeySet.collectAsStateWithLifecycle()
    var baseUrl by remember(s.providerBaseUrl) { mutableStateOf(s.providerBaseUrl) }
    var model by remember(s.providerModel) { mutableStateOf(s.providerModel) }
    var apiKey by remember { mutableStateOf("") }
    var prompt by remember(s.systemPrompt) { mutableStateOf(s.systemPrompt) }
    var saved by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Sozlamalar", style = MaterialTheme.typography.titleLarge)

        SwitchRow("Faqat offlayn (hech narsa internetga yuborilmaydi)", s.offlineOnly, vm::setOfflineOnly)
        SwitchRow("Onlayn provayderni afzal ko'rish", s.preferOnline, vm::setPreferOnline)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mavzu: ")
            FilterChip(selected = s.darkTheme == null, onClick = { vm.setTheme(null) }, label = { Text("Tizim") })
            FilterChip(selected = s.darkTheme == false, onClick = { vm.setTheme(false) }, label = { Text("Yorug'") },
                modifier = Modifier.padding(start = 4.dp))
            FilterChip(selected = s.darkTheme == true, onClick = { vm.setTheme(true) }, label = { Text("Qorong'i") },
                modifier = Modifier.padding(start = 4.dp))
        }

        HorizontalDivider()
        Text("Onlayn provayder (OpenAI-mos API)", style = MaterialTheme.typography.titleMedium)
        Text("Masalan: https://api.openai.com/v1, https://openrouter.ai/api/v1, https://api.groq.com/openai/v1",
            style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), label = { Text("Base URL (https://)") }, singleLine = true)
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("Model nomi") }, singleLine = true)
        OutlinedTextField(
            apiKey, { apiKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (apiKeySet) "API kalit saqlangan (yangilash uchun kiriting)" else "API kalit") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        val urlOk = baseUrl.trim().startsWith("https://")
        if (!urlOk) Text("Faqat https:// manzillar qabul qilinadi", color = MaterialTheme.colorScheme.error)
        Row {
            Button(onClick = {
                vm.saveProvider(baseUrl, model, apiKey); apiKey = ""; saved = "Saqlandi (kalit Android Keystore bilan shifrlangan)"
            }, enabled = urlOk) { Text("Saqlash") }
            if (apiKeySet) {
                OutlinedButton(onClick = { vm.removeApiKey(); saved = "API kalit o'chirildi" }, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Kalitni o'chirish")
                }
            }
        }
        saved?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        HorizontalDivider()
        Text("Tizim ko'rsatmasi (system prompt)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 3)
        Button(onClick = { vm.saveSystemPrompt(prompt) }) { Text("Ko'rsatmani saqlash") }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

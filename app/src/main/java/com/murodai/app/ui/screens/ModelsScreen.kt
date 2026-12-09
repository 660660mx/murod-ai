package com.murodai.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.ai.model.InstalledModel
import com.murodai.app.ai.runtime.BackendPreference
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.ui.MainViewModel

@Composable
fun ModelsScreen(vm: MainViewModel) {
    val models by vm.models.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val runtime by vm.runtimeState.collectAsStateWithLifecycle()
    val stats by vm.lastStats.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<InstalledModel?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Lokal modellar", style = MaterialTheme.typography.titleLarge)
        if (!vm.localAvailable) {
            Text("Bu build'da lokal runtime o'chirilgan (murod.litert=false). Faqat onlayn rejim ishlaydi.",
                color = MaterialTheme.colorScheme.error)
        }
        Text(
            "Modelni (.litertlm) telefoningizga yuklab oling (masalan Hugging Face'dagi litert-community sahifasidan), " +
                "so'ng shu yerda import qiling. Model APK ichiga joylanmaydi: ilova ixcham qoladi.",
            style = MaterialTheme.typography.bodySmall,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !importState.active) { Text("Model import qilish") }
            Spacer(Modifier.width(12.dp))
            Text("Backend:")
            Spacer(Modifier.width(6.dp))
            BackendPreference.entries.forEach { b ->
                FilterChip(
                    selected = settings.backend == b,
                    onClick = { vm.setBackend(b) },
                    label = { Text(b.name) },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        }
        if (importState.active) {
            if (importState.progress >= 0f) {
                LinearProgressIndicator(progress = { importState.progress }, modifier = Modifier.fillMaxWidth())
                Text("Nusxalanmoqda va SHA-256 tekshirilmoqda: ${(importState.progress * 100).toInt()}%")
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        importState.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        val status = when (val r = runtime) {
            is RuntimeState.Ready -> "Yuklangan: ${r.modelName} · ${r.backend} · ${r.loadMillis} ms"
            is RuntimeState.Loading -> "Yuklanmoqda: ${r.modelName}…"
            is RuntimeState.Error -> r.message
            RuntimeState.Idle -> "Hech qanday model yuklanmagan"
            RuntimeState.NotAvailable -> "Lokal runtime mavjud emas"
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (runtime is RuntimeState.Loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        stats?.let { Text("Oxirgi generatsiya: ${it.chunks} bo'lak, ${it.millis} ms (~${"%.1f".format(it.chunksPerSecond)} bo'lak/s)") }
        if (runtime is RuntimeState.Ready) OutlinedButton(onClick = vm::unloadModel) { Text("Xotiradan tushirish") }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(models, key = { it.path }) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.fileName, style = MaterialTheme.typography.titleSmall)
                                Text("${m.sizeBytes / (1024 * 1024)} MB · ${m.runtimeId}", style = MaterialTheme.typography.bodySmall)
                                m.sha256?.let { Text("SHA-256: ${it.take(16)}…", style = MaterialTheme.typography.labelSmall) }
                            }
                            IconButton(onClick = { toDelete = m }) { Icon(Icons.Filled.Delete, contentDescription = "O'chirish") }
                        }
                        when {
                            m.runtimeId != "litert_lm" ->
                                Text("GGUF (llama.cpp) runtime keyingi bosqichda qo'shiladi.", color = MaterialTheme.colorScheme.error)
                            settings.activeModel == m.fileName && runtime is RuntimeState.Ready ->
                                Text("Faol", color = MaterialTheme.colorScheme.primary)
                            else -> TextButton(
                                onClick = { vm.activateModel(m) },
                                enabled = vm.localAvailable && runtime !is RuntimeState.Loading,
                            ) { Text("Yuklash va faollashtirish") }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Modelni o'chirish?") },
            text = { Text("${m.fileName} qurilmadan butunlay o'chiriladi.") },
            confirmButton = { TextButton(onClick = { vm.deleteModel(m); toDelete = null }) { Text("O'chirish") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Bekor") } },
        )
    }
}

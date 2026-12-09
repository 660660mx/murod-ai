package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.data.ChatMessage
import com.murodai.app.ui.MainViewModel

@Composable
fun ChatScreen(vm: MainViewModel) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val generating by vm.generating.collectAsStateWithLifecycle()
    val runtime by vm.runtimeState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apiKeySet by vm.apiKeySet.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val localLabel = when (val r = runtime) {
                is RuntimeState.Ready -> "Lokal: ${r.modelName} (${r.backend})"
                is RuntimeState.Loading -> "Yuklanmoqda: ${r.modelName}"
                is RuntimeState.Error -> "Lokal: xato"
                RuntimeState.Idle -> "Lokal model yo'q"
                RuntimeState.NotAvailable -> "Lokal runtime o'chirilgan"
            }
            AssistChip(onClick = {}, label = { Text(localLabel, maxLines = 1) })
            Spacer(Modifier.width(6.dp))
            val onlineLabel = when {
                settings.offlineOnly -> "Faqat offlayn"
                apiKeySet && settings.providerModel.isNotBlank() -> "Onlayn: tayyor"
                else -> "Onlayn: sozlanmagan"
            }
            AssistChip(onClick = {}, label = { Text(onlineLabel, maxLines = 1) })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = vm::newChat) { Icon(Icons.Filled.Add, contentDescription = "Yangi suhbat") }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "Salom! Men Murod AI. Lokal model yuklang (Modellar bo'limi) yoki onlayn provayderni sozlang.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
            items(messages, key = { it.id }) { MessageBubble(it) }
        }

        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Xabar yozing…") },
                maxLines = 6,
            )
            Spacer(Modifier.width(8.dp))
            if (generating) {
                FilledIconButton(onClick = vm::stop) { Icon(Icons.Filled.Close, contentDescription = "To'xtatish") }
            } else {
                FilledIconButton(onClick = { vm.send(input); input = "" }, enabled = input.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Yuborish")
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(m: ChatMessage) {
    val isUser = m.role == "user"
    val bg = when {
        m.isError -> MaterialTheme.colorScheme.errorContainer
        isUser -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Column(
            Modifier.widthIn(max = 520.dp)
                .background(bg, RoundedCornerShape(14.dp))
                .padding(10.dp)
        ) {
            SelectionContainer { Text(m.text.ifEmpty { "…" }, style = MaterialTheme.typography.bodyMedium) }
            if (m.source != null) {
                Text(m.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

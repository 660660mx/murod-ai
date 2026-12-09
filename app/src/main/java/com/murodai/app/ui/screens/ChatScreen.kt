package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.data.ChatMessage
import com.murodai.app.ui.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(vm: MainViewModel) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val currentId by vm.currentId.collectAsStateWithLifecycle()
    val generating by vm.generating.collectAsStateWithLifecycle()
    val runtime by vm.runtimeState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apiKeySet by vm.apiKeySet.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Text("Suhbatlar", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
                TextButton(onClick = { vm.newChat(); scope.launch { drawer.close() } }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Yangi suhbat")
                }
                HorizontalDivider()
                LazyColumn {
                    items(conversations, key = { it.id }) { conv ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (conv.id == currentId) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                                .clickable { vm.openConversation(conv); scope.launch { drawer.close() } }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(conv.title, maxLines = 1, style = MaterialTheme.typography.bodyLarge)
                                Text("${conv.messages.size} xabar", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { vm.deleteConversation(conv.id) }) { Icon(Icons.Filled.Delete, contentDescription = "O'chirish") }
                        }
                    }
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Suhbatlar") }
                val localLabel = when (val r = runtime) {
                    is RuntimeState.Ready -> "Lokal: ${r.modelName.substringBeforeLast('.')}"
                    is RuntimeState.Loading -> "Yuklanmoqda…"
                    is RuntimeState.Error -> "Lokal: xato"
                    RuntimeState.Idle -> "Lokal model yo'q"
                    RuntimeState.NotAvailable -> "Lokal o'chiq"
                }
                AssistChip(onClick = {}, label = { Text(localLabel, maxLines = 1) }, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(4.dp))
                val onlineLabel = when {
                    settings.offlineOnly -> "Offlayn"
                    apiKeySet && settings.providerModel.isNotBlank() -> "Onlayn ✓"
                    else -> "Onlayn ✗"
                }
                AssistChip(onClick = {}, label = { Text(onlineLabel, maxLines = 1) })
                Spacer(Modifier.weight(1f))
                IconButton(onClick = vm::newChat) { Icon(Icons.Filled.Add, contentDescription = "Yangi suhbat") }
            }
            notice?.let { n ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(8.dp)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(n, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = vm::dismissNotice) { Icon(Icons.Filled.Close, contentDescription = "Yopish") }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (messages.isEmpty()) item { EmptyChatHint { input = it } }
                items(messages, key = { it.id }) { m ->
                    MessageBubble(
                        m,
                        onCopy = { copyToClipboard(context, m.text) },
                        onSpeak = { vm.container.speaker.speak(m.text, "uz-UZ")?.let { w -> toast(context, w) } },
                    )
                }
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
}

@Composable
private fun EmptyChatHint(onPick: (String) -> Unit) {
    val samples = listOf(
        "Kotlin'da HTTP so'rov yuboradigan funksiya yozib ber",
        "Eslab qol: men Android dasturchiman",
        "Kvant kompyuter nima? Oddiy tilda tushuntir",
        "Quyidagi matnni inglizchaga tarjima qil: Assalomu alaykum, qalaysiz?",
    )
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Salom! Men Murod AI.", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Lokal model yuklang (Ko'proq → Modellar) yoki onlayn provayderni sozlang. Men suhbatlashaman, kod yozaman, " +
                "tarjima qilaman, siz haqingizda eslab qolaman (\"eslab qol: ...\").",
            style = MaterialTheme.typography.bodyMedium,
        )
        samples.forEach { s -> AssistChip(onClick = { onPick(s) }, label = { Text(s) }) }
    }
}

@Composable
private fun MessageBubble(m: ChatMessage, onCopy: () -> Unit, onSpeak: () -> Unit) {
    val isUser = m.role == "user"
    val bg = when {
        m.isError -> MaterialTheme.colorScheme.errorContainer
        isUser -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
        Column(Modifier.widthIn(max = 560.dp).background(bg, RoundedCornerShape(14.dp)).padding(10.dp)) {
            if (m.text.isEmpty()) Text("…") else if (isUser) Text(m.text) else RichText(m.text)
            if (!isUser) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    m.source?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline, modifier = Modifier.weight(1f)) }
                    if (m.text.isNotEmpty()) {
                        TextButton(onClick = onCopy) { Text("Nusxa") }
                        IconButton(onClick = onSpeak) { Icon(Icons.Filled.Phone, contentDescription = "O'qib berish") }
                    }
                }
            }
        }
    }
}

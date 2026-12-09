package com.murodai.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.data.ChatMessage
import com.murodai.app.ui.Routes
import com.murodai.app.voice.ListenState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val ui by g.chat.ui.collectAsStateWithLifecycle()
    val conversations by g.chat.list.collectAsStateWithLifecycle()
    val custom by g.agents.custom.collectAsStateWithLifecycle()
    val screens by g.screens.collectAsStateWithLifecycle()
    val listen by g.speech.state.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val profile = g.agents.find(ui.profileId)
    val listState = rememberLazyListState()
    val msgs = ui.conversation.messages
    val lastScreenId = msgs.lastOrNull { it.source == "screen" }?.id

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) g.speech.start("uz-UZ") { input = it } else toast(ctx, "Mikrofon ruxsati kerak")
    }
    LaunchedEffect(listen) { (listen as? ListenState.Partial)?.let { input = it.text } }
    LaunchedEffect(msgs.size, ui.draft) { val n = msgs.size + (if (ui.draft != null) 1 else 0); if (n > 0) listState.animateScrollToItem(n - 1) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar("${profile.emoji} ${profile.name}", onBack) {
            TextButton(onClick = { showHistory = true }) { Text("Tarix") }
            TextButton(onClick = { g.chat.newChat() }) { Text("+ Yangi") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            g.agents.all().forEach { p ->
                FilterChip(selected = p.id == ui.profileId, onClick = { g.chat.setProfile(p.id) }, label = { Text("${p.emoji} ${p.name}") })
            }
            if (custom.isEmpty()) FilterChip(selected = false, onClick = { go(Routes.AGENTS) }, label = { Text("+ Agent yaratish") })
        }
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (msgs.isEmpty() && ui.draft == null) item { EmptyChat(profile.name) { g.chat.send(it) } }
            items(msgs, key = { it.id }) { m ->
                when (m.role) {
                    "user" -> Bubble(m.text, mine = true)
                    "tool" -> ToolLine(m, showPreview = m.id == lastScreenId, html = screens.firstOrNull()?.html, go = go)
                    else -> AssistantBubble(g, m)
                }
            }
            ui.draft?.let { d ->
                item(key = "draft") {
                    Column {
                        ui.status?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        if (d.isNotBlank()) Bubble(d + " ▍", mine = false)
                    }
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (listen is ListenState.Listening || listen is ListenState.Partial) g.speech.stop()
                else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) g.speech.start("uz-UZ") { input = it }
                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text(if (listen is ListenState.Listening || listen is ListenState.Partial) "⏺" else "🎙", fontSize = 22.sp) }
            OutlinedTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Xabar yozing…") }, maxLines = 5, shape = RoundedCornerShape(20.dp),
            )
            Spacer(Modifier.size(6.dp))
            if (ui.busy) FilledIconButton(onClick = { g.chat.stop() }) { Text("■") }
            else FilledIconButton(onClick = { g.chat.send(input); input = "" }, enabled = input.isNotBlank()) { Text("➤") }
        }
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Yopish") } },
            title = { Text("Suhbatlar") },
            text = {
                LazyColumn(Modifier.height(420.dp)) {
                    if (conversations.isEmpty()) item { Hint("Hali saqlangan suhbat yo'q") }
                    items(conversations, key = { it.id }) { c ->
                        Row(Modifier.fillMaxWidth().clickable { g.chat.open(c); showHistory = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, fontWeight = FontWeight.Medium, maxLines = 1)
                                Hint(SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date(c.updatedAt)) + " · ${c.messages.size} xabar")
                            }
                            TextButton(onClick = { g.chat.delete(c) }) { Text("O'chirish") }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun EmptyChat(name: String, send: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("✨", fontSize = 48.sp)
        Text("$name tayyor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Hint("Agent internetdan qidiradi, bilim bazasidan foydalanadi, boshqa AI'lardan so'raydi va ekranda chizadi.")
        Spacer(Modifier.height(12.dp))
        listOf("O'zbekiston bo'yicha bugungi yangiliklar", "Python'da tez saralash yozib tushuntir", "Fikringni so'zsiz ko'rsat").forEach {
            OutlinedButton(onClick = { send(it) }, modifier = Modifier.padding(3.dp)) { Text(it) }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.widthIn(max = 330.dp)
                .background(
                    if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (mine) 20.dp else 6.dp, bottomEnd = if (mine) 6.dp else 20.dp),
                ).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (mine) Text(text, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.bodyLarge) else RichText(text)
        }
    }
}

@Composable
private fun AssistantBubble(g: AppGraph, m: ChatMessage) {
    val ctx = LocalContext.current
    Column {
        if (m.isError) {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Text("⚠ " + m.text, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        } else Bubble(m.text, mine = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            m.source?.let { Hint("  $it") }
            TextButton(onClick = { copyToClipboard(ctx, m.text) }) { Text("Nusxa", fontSize = 12.sp) }
            TextButton(onClick = { g.speaker.speak(m.text, "uz-UZ")?.let { toast(ctx, it) } }) { Text("🔊", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ToolLine(m: ChatMessage, showPreview: Boolean, html: String?, go: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(m.text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
        when (m.source) {
            "screen" -> {
                if (showPreview && html != null) {
                    HtmlCanvas(html, Modifier.fillMaxWidth().height(240.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)))
                }
                TextButton(onClick = { go(Routes.SCREEN) }) { Text("AI ekranini to'liq ochish →") }
            }
            "browser" -> TextButton(onClick = { go(Routes.BROWSER) }) { Text("Brauzerda ko'rish →") }
        }
    }
}

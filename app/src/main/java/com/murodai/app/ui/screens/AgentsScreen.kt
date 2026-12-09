package com.murodai.app.ui.screens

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.agent.AgentProfile
import com.murodai.app.agent.AgentProfileStore
import com.murodai.app.ui.Routes

@Composable
fun AgentsScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val custom by g.agents.custom.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AgentProfile?>(null) }
    val all = remember(custom) { g.agents.all() }
    Column(Modifier.fillMaxSize()) {
        ScreenBar("🤖 Agentlar", onBack)
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Hint("Agent — o'z vazifasi, xarakteri, asboblari va AI dvigateliga ega yordamchi. Chatda \"menga marketing agenti yarat\" desangiz, AI o'zi ham yaratadi.")
                Button(onClick = { editing = AgentProfile("", "", "🤖", "") }, modifier = Modifier.padding(vertical = 8.dp)) { Text("+ Yangi agent") }
            }
            items(all, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.emoji, fontSize = 30.sp, modifier = Modifier.padding(end = 12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.SemiBold)
                            Hint(p.persona.ifBlank { "Universal agent: barcha asboblar" }.take(120))
                            Hint("Asboblar: " + (if (p.tools.isEmpty()) "hammasi" else p.tools.joinToString()) + (p.engine?.let { " · AI: $it" } ?: ""))
                        }
                    }
                    Row(Modifier.padding(start = 8.dp)) {
                        TextButton(onClick = { g.chat.newChat(p.id); go(Routes.CHAT) }) { Text("💬 Suhbat") }
                        if (!p.builtIn) {
                            TextButton(onClick = { editing = p }) { Text("Tahrir") }
                            TextButton(onClick = { g.agents.delete(p.id) }) { Text("O'chirish") }
                        }
                    }
                }
            }
        }
    }
    editing?.let { p -> AgentEditor(g, p) { editing = null } }
}

@Composable
private fun AgentEditor(g: AppGraph, p: AgentProfile, close: () -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var emoji by remember { mutableStateOf(p.emoji) }
    var persona by remember { mutableStateOf(p.persona) }
    var engine by remember { mutableStateOf(p.engine.orEmpty()) }
    val tools = remember { mutableStateListOf<String>().apply { addAll(p.tools) } }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (p.id.isEmpty()) "Yangi agent" else p.name) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    Row { OutlinedTextField(emoji, { emoji = it.take(4) }, Modifier.weight(0.3f), label = { Text("Belgi") }); OutlinedTextField(name, { name = it }, Modifier.weight(0.7f).padding(start = 6.dp), label = { Text("Nomi") }) }
                    OutlinedTextField(persona, { persona = it }, Modifier.fillMaxWidth(), label = { Text("Vazifasi va xarakteri") }, minLines = 3)
                    OutlinedTextField(engine, { engine = it }, Modifier.fillMaxWidth(), label = { Text("AI (bo'sh = avtomatik, 'local' yoki provayder nomi)") }, singleLine = true)
                    Text("Asboblar (hech biri tanlanmasa — hammasi):", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                }
                items(g.tools.all.map { it.name }) { t ->
                    FilterChip(t in tools, { if (t in tools) tools.remove(t) else tools.add(t) }, label = { Text(t) })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                g.agents.save(AgentProfile(p.id.ifEmpty { AgentProfileStore.newId(name) }, name.trim(), emoji.ifBlank { "🤖" }, persona.trim(), tools.toList(), engine.trim().ifBlank { null }))
                close()
            }) { Text("Saqlash") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Bekor") } },
    )
}

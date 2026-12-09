package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.agent.ExpressionArt
import com.murodai.app.lab.LabProject
import kotlinx.coroutines.launch

/**
 * AI ekrani: agent bu yerda so'zsiz — rang, harakat, rasm, diagramma, o'yin orqali "gapiradi".
 * Foydalanuvchi ham o'z kayfiyatini tanlab, AI bilan so'zsiz muloqot qila oladi.
 */
@Composable
fun AiScreenScreen(g: AppGraph, onBack: (() -> Unit)?, openChat: (String?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by g.screens.collectAsStateWithLifecycle()
    var selectedId by remember { mutableLongStateOf(-1L) }
    val current = items.firstOrNull { it.id == selectedId } ?: items.firstOrNull()
    var ask by rememberSaveable { mutableStateOf("") }
    val chat by g.chat.ui.collectAsStateWithLifecycle()
    val lastReply = chat.conversation.messages.lastOrNull { it.role == "assistant" }?.text

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenBar("🖥 AI ekrani", onBack) {
            if (current != null) TextButton(onClick = {
                scope.launch {
                    val name = "ekran_" + (System.currentTimeMillis() % 100000)
                    g.lab.save(LabProject(name, mapOf("index.html" to current.html)))
                    toast(ctx, "Laboratoriyaga saqlandi: $name")
                }
            }) { Text("Lab'ga") }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF0B0F1A)),
            contentAlignment = Alignment.Center,
        ) {
            if (current == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text("🌌", fontSize = 56.sp)
                    Text(
                        "Bu AI'ning \"so'zsiz\" ekrani. Agent bu yerda fikrini rang, harakat, rasm va o'yin bilan ko'rsatadi. " +
                            "Pastdan kayfiyat tanlang yoki savol bering.",
                        color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                    )
                }
            } else HtmlCanvas(current.html, Modifier.fillMaxSize())
        }
        val line = if (chat.busy) (chat.status ?: "AI o'ylayapti…") else lastReply
        if (!line.isNullOrBlank()) {
            Text(
                (if (chat.busy) "⏳ " else "💬 ") + line.take(220), maxLines = 3, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clickable { openChat(null) },
            )
        }
        if (items.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEachIndexed { i, it ->
                    FilterChip(selected = it.id == current?.id, onClick = { selectedId = it.id }, label = { Text("${items.size - i}. ${it.title.take(14)}") })
                }
            }
        }
        Text("Kayfiyatingizni ko'rsating — AI so'zsiz javob beradi:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 14.dp, top = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpressionArt.moods.forEach { m ->
                AssistChip(onClick = {
                    g.showOnScreen(ExpressionArt.render(m.key, energy = 0.6, caption = "Siz: ${m.title}"), "Siz: ${m.title}")
                    g.chat.send("Mening hozirgi kayfiyatim: ${m.title}. Menga so'z bilan emas, express yoki show_screen asbobi bilan so'zsiz javob qaytar, keyin bir jumla qo'sh.")
                }, label = { Text("${m.symbol} ${m.title}") })
            }
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = ask, onValueChange = { ask = it }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp),
                placeholder = { Text("Masalan: quyosh tizimini chizib ko'rsat") }, maxLines = 3,
            )
            FilledIconButton(onClick = {
                g.chat.send("Quyidagini so'zsiz — show_screen (HTML/SVG/canvas animatsiya) yoki express bilan ekranda ko'rsat, matnni minimal qil: $ask"); ask = ""
            }, enabled = ask.isNotBlank(), modifier = Modifier.padding(start = 6.dp)) { Text("➤") }
        }
    }
}

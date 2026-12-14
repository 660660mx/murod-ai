package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.engine.EngineState
import com.murodai.app.ui.Routes
import com.murodai.app.ui.theme.Amber
import com.murodai.app.ui.theme.Coral
import com.murodai.app.ui.theme.Indigo
import com.murodai.app.ui.theme.Sky
import com.murodai.app.ui.theme.Teal
import com.murodai.app.ui.theme.Violet
import com.murodai.app.ui.theme.brandGradient
import com.murodai.app.ui.theme.gradientOf
import java.util.Calendar

private data class Module(val route: String, val emoji: String, val title: String, val sub: String, val brush: Brush)

private val modules = listOf(
    Module(Routes.COMMAND, "🎯", "AI buyruq markazi", "Ovoz yoki matn: yarat, top, o'zgartir, build qil", gradientOf(Color(0xFF7C3AED), Color(0xFFDB2777))),
    Module(Routes.PROJECTS, "📁", "Loyihalar", "Fayllar, jonli ko'rish, versiyalar, GitHub", gradientOf(Color(0xFF0EA5E9), Teal)),
    Module(Routes.RESEARCH, "🌍", "Internet va tadqiqot", "Google, Bing, Yandex, AI saytlar, brauzer agenti", gradientOf(Color(0xFF2563EB), Color(0xFF22C55E))),
    Module(Routes.BUILDCENTER, "🏗", "Build markazi", "Codemagic: APK, iOS, Flutter — telefondan", gradientOf(Color(0xFF334155), Amber)),
    Module(Routes.DASHBOARD, "📊", "Boshqaruv markazi", "Build X: jonli holat, tavsiyalar, tekshiruv", gradientOf(Color(0xFF0F172A), Teal)),
    Module(Routes.MODELCENTER, "🧬", "Model markazi", "Istalgan AI: qo'shish, sinash, marshrut", gradientOf(Indigo, Color(0xFF0EA5E9))),
    Module(Routes.CHAT, "🧠", "Super agent", "Qidiradi, o'rganadi, AI'larni boshqaradi", gradientOf(Indigo, Violet)),
    Module(Routes.TUTOR, "🇬🇧", "English ustoz", "Daraja testi, suhbat, xatolar", gradientOf(Color(0xFF2563EB), Sky)),
    Module(Routes.GAMES, "🎲", "O'yinlar", "Birga o'ylab topamiz va o'ynaymiz", gradientOf(Coral, Amber)),
    Module(Routes.VOICE, "🎙", "Ovoz va tarjimon", "Gaplashish, 9 til", gradientOf(Teal, Color(0xFF22C55E))),
    Module(Routes.STUDIO, "🎨", "Studiya", "OCR, rasm tahlili, foto, GIF, MP4", gradientOf(Violet, Color(0xFFEC4899))),
    Module(Routes.LAB, "🧪", "Laboratoriya", "Ilova va o'yin yasash, sinash", gradientOf(Color(0xFF0EA5E9), Indigo)),
    Module(Routes.KNOWLEDGE, "📚", "Bilim bazasi", "Yangiliklar, mavzular, xotira", gradientOf(Amber, Color(0xFFEAB308))),
    Module(Routes.AIHUB, "⚡", "AI'lar", "GGUF modellar va API kalitlar", gradientOf(Color(0xFF111827), Indigo)),
    Module(Routes.AGENTS, "🤖", "Agentlar", "O'z AI yordamchilaringizni yarating", gradientOf(Color(0xFF7C3AED), Teal)),
    Module(Routes.SETTINGS, "⚙", "Sozlamalar", "Xarakter, rejim, holat", gradientOf(Color(0xFF475569), Color(0xFF64748B))),
)

@Composable
fun HomeScreen(g: AppGraph, go: (String) -> Unit, openChat: (String?) -> Unit) {
    val settings by g.settings.collectAsStateWithLifecycle()
    val local by g.hub.activeLocal.collectAsStateWithLifecycle()
    val localState = local?.state?.collectAsStateWithLifecycle()?.value
    val accounts by g.providers.accounts.collectAsStateWithLifecycle()
    val kv by g.db.version.collectAsStateWithLifecycle()
    var kCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(kv) { kCount = g.db.count() }
    var prompt by rememberSaveable { mutableStateOf("") }
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greet = when (hour) { in 5..10 -> "Xayrli tong"; in 11..17 -> "Xayrli kun"; in 18..22 -> "Xayrli kech"; else -> "Xayrli tun" }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(brandGradient()).padding(20.dp),
            ) {
                Text("$greet${settings.userName.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""} 👋", color = Color.White.copy(alpha = 0.9f))
                Text("Murod AI", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Offlayn + onlayn super agent", color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val localText = when (localState) {
                        is EngineState.Ready -> "🟢 ${localState.model.take(18)}"
                        is EngineState.Loading -> "🟡 yuklanmoqda"
                        else -> "⚪ lokal yo'q"
                    }
                    Chip(localText); Chip("☁ ${accounts.count { it.enabled && it.keyCount > 0 }} API"); Chip("📚 $kCount")
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = prompt, onValueChange = { prompt = it },
                        placeholder = { Text("Istalgan savol yoki vazifa…", color = Color.White.copy(alpha = 0.7f)) },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp), maxLines = 3,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.6f), cursorColor = Color.White,
                        ),
                    )
                    Spacer(Modifier.size(8.dp))
                    FilledIconButton(onClick = { openChat(prompt); prompt = "" }, modifier = Modifier.size(52.dp)) { Text("➤", fontSize = 20.sp) }
                }
                if (local == null && accounts.none { it.enabled && it.keyCount > 0 }) {
                    Spacer(Modifier.height(10.dp))
                    Text("Boshlash uchun: ⚡ AI'lar bo'limida GGUF model o'rnating yoki API kalit qo'shing →", color = Color.White,
                        modifier = Modifier.clickable { go(Routes.AIHUB) }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(modules, key = { it.route }) { m -> ModuleCard(m) { go(m.route) } }
        item(span = { GridItemSpan(2) }) {
            Column(Modifier.padding(top = 4.dp)) {
                SectionTitle("Tezkor g'oyalar")
                listOf(
                    "Bugungi eng muhim texnologiya yangiliklarini topib, qisqa xulosa qil",
                    "Kayfiyatingni so'zsiz, ranglar bilan AI ekranida ko'rsat",
                    "Menga ilon o'yinini yasab, ekranda ochib ber",
                    "Sun'iy intellekt mavzusini o'rganib ol va kuzatib bor",
                ).forEach { s ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { openChat(s) }) {
                        Text("✦  $s", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Box(Modifier.background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun ModuleCard(m: Module, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(22.dp)).background(m.brush).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(m.emoji, fontSize = 30.sp)
        Column {
            Text(m.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(m.sub, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
}

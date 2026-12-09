package com.murodai.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.murodai.app.memory.MemoryItem
import com.murodai.app.ui.MainViewModel

private val sections = listOf(
    "Modellar" to "Lokal AI modellarini import qilish, yuklash, o'chirish",
    "Xotira" to "AI siz haqingizda eslab qolgan ma'lumotlar",
    "Tizim holati" to "RAM, batareya, harorat, internet, protsessor",
    "Sozlamalar" to "Onlayn provayder, offlayn rejim, mavzu, tizim ko'rsatmasi",
    "Imkoniyatlar" to "Ilova nimalarni qila oladi va nimalarni hozircha qila olmaydi",
)

@Composable
fun MoreScreen(vm: MainViewModel) {
    var section by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler(enabled = section != null) { section = null }
    val s = section
    if (s == null) {
        LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sections.size) { i ->
                Card(Modifier.fillMaxWidth().clickable { section = i }) {
                    Column(Modifier.padding(14.dp)) {
                        Text(sections[i].first, style = MaterialTheme.typography.titleMedium)
                        Text(sections[i].second, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { section = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga") }
                Text(sections[s].first, style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider()
            when (s) {
                0 -> ModelsScreen(vm)
                1 -> MemoryScreen(vm)
                2 -> StatusScreen(vm)
                3 -> SettingsScreen(vm)
                else -> CapabilitiesScreen()
            }
        }
    }
}

@Composable
private fun MemoryScreen(vm: MainViewModel) {
    val items by vm.memoryItems.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var newText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "AI har bir savolda shu ro'yxatdan mosini eslaydi. Chatda \"eslab qol: ...\", \"mening ismim ...\", \"men ... ishlayman\" " +
                "kabi gaplar avtomatik saqlanadi. Hammasi faqat telefoningizda.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newText, { newText = it }, Modifier.weight(1f), placeholder = { Text("Yangi fakt…") }, singleLine = true)
            Button(onClick = { vm.addMemory(newText); newText = "" }, enabled = newText.isNotBlank(), modifier = Modifier.padding(start = 6.dp)) { Text("Qo'shish") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { copyToClipboard(context, vm.container.memory.exportJson()) }, enabled = items.isNotEmpty()) { Text("Eksport (JSON)") }
            OutlinedButton(onClick = { confirmClear = true }, enabled = items.isNotEmpty()) { Text("Hammasini o'chirish") }
        }
        if (items.isEmpty()) Text("Hozircha xotira bo'sh.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items.reversed(), key = { it.id }) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text(m.text)
                            Text(m.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        IconButton(onClick = { editing = m }) { Icon(Icons.Filled.Edit, contentDescription = "Tahrirlash") }
                        IconButton(onClick = { vm.deleteMemory(m.id) }) { Icon(Icons.Filled.Delete, contentDescription = "O'chirish") }
                    }
                }
            }
        }
    }
    editing?.let { m ->
        var text by remember(m.id) { mutableStateOf(m.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Tahrirlash") },
            text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { vm.editMemory(m.id, text); editing = null }) { Text("Saqlash") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Bekor") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Butun xotirani o'chirish?") },
            text = { Text("AI siz haqingizdagi barcha ma'lumotlarni unutadi.") },
            confirmButton = { TextButton(onClick = { vm.clearMemory(); confirmClear = false }) { Text("O'chirish") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Bekor") } },
        )
    }
}

@Composable
private fun CapabilitiesScreen() {
    val can = listOf(
        "Chat: bir nechta suhbat, kod bloklari, nusxalash, ovoz chiqarib o'qish",
        "Lokal (offlayn) LLM: LiteRT-LM, .litertlm modellar (masalan Gemma), GPU→CPU avtomatik",
        "Onlayn LLM (ixtiyoriy): OpenAI-mos API, kalit Keystore'da shifrlangan",
        "Xotira: faktlarni avtomatik o'rganadi, ko'rish/tahrirlash/o'chirish mumkin",
        "Ovozli suhbat: gapiring → AI javob beradi → ovoz chiqarib o'qiydi (qo'lsiz rejim)",
        "Tarjimon: matn va ovoz, ikki tomonlama suhbat rejimi, 9 til",
        "OCR va rasm tahlili: matn o'qish, obyektlarni aniqlash, AI tushuntirishi (ML Kit, offlayn)",
        "Foto muharrir: filtrlar, yorqinlik/kontrast, aylantirish, yozuv qo'shish, galereyaga saqlash",
        "GIF va MP4 video: rasmlardan animatsiya va slayd-shou video",
        "Dasturchi laboratoriyasi: HTML/CSS/JS muharriri, sandbox'da ishga tushirish, konsol, JS REPL, shablonlar (o'yin ham), AI bilan yaratish va tuzatish, ZIP eksport",
    )
    val cannot = listOf(
        "Noldan fotorealistik rasm yoki video yaratuvchi AI (diffuziya modellari) — keyingi versiyalarda",
        "AI bilan jonli video konferensiya — hozircha ovozli suhbat + kamera rasmi",
        "GGUF (llama.cpp) modellari — keyingi versiyada",
        "Python/Kotlin kodini telefonda bajarish — hozircha faqat JavaScript/HTML",
        "Kirill yozuvidagi OCR — hozircha faqat lotin yozuvi",
    )
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text("Ishlaydi", style = MaterialTheme.typography.titleMedium) }
        items(can) { Text("✓ $it") }
        item { Text("Hozircha yo'q", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
        items(cannot) { Text("○ $it", color = MaterialTheme.colorScheme.outline) }
    }
}

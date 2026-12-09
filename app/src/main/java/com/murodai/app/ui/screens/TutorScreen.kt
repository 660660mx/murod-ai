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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.tutor.Card as WordCard
import com.murodai.app.tutor.Cefr
import com.murodai.app.tutor.PlacementTest
import com.murodai.app.tutor.Srs
import com.murodai.app.tutor.TutorPrompts
import com.murodai.app.tutor.TutorTags
import com.murodai.app.ui.TutorLine
import com.murodai.app.ui.theme.gradientOf
import com.murodai.app.voice.ListenState
import kotlinx.coroutines.launch

@Composable
fun TutorScreen(g: AppGraph, onBack: (() -> Unit)?) {
    val st by g.tutor.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(if (g.tutor.state.value.level == null) 2 else 0) }
    DisposableEffect(Unit) { onDispose { g.speech.stop(); g.speaker.stop() } }
    Column(Modifier.fillMaxSize()) {
        ScreenBar("🇬🇧 English ustoz", onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp))
                .background(gradientOf(Color(0xFF2563EB), Color(0xFF38BDF8))).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(st.level?.title ?: "Daraja aniqlanmagan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(st.level?.uz ?: "Avval testdan o'ting", color = Color.White.copy(alpha = 0.85f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("⭐ ${st.xp} XP", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("🔥 ${st.streak} kun", color = Color.White)
            }
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            listOf("🗣 Suhbat", "📘 Dars", "📝 Test", "🃏 So'zlar", "📈 Natija").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> TutorTalk(g)
            1 -> TutorLesson(g)
            2 -> TutorTest(g) { tab = 0 }
            3 -> TutorWords(g)
            else -> TutorProgress(g)
        }
    }
}

@Composable
private fun TutorTalk(g: AppGraph) {
    val ctx = LocalContext.current
    val ui by g.tutorChat.ui.collectAsStateWithLifecycle()
    val listen by g.speech.state.collectAsStateWithLifecycle()
    val level = g.tutor.state.collectAsStateWithLifecycle().value.level
    var input by rememberSaveable { mutableStateOf("") }
    var handsFree by rememberSaveable { mutableStateOf(false) }
    var speakReplies by rememberSaveable { mutableStateOf(true) }
    val listState = rememberLazyListState()

    lateinit var startListening: () -> Unit
    val reply: (String) -> Unit = { text ->
        if (speakReplies) g.speaker.speak(text, "en-US") { if (handsFree) g.scope.launch(kotlinx.coroutines.Dispatchers.Main) { startListening() } }
    }
    startListening = { g.speech.start("en-US") { heard -> g.tutorChat.send(heard, reply) } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) startListening() else toast(ctx, "Mikrofon ruxsati kerak") }
    fun mic() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListening()
        else perm.launch(Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(ui.lines.size, ui.draft) { val n = ui.lines.size + if (ui.draft != null) 1 else 0; if (n > 0) listState.animateScrollToItem(n - 1) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔊 Ovozli javob", style = MaterialTheme.typography.labelLarge); Switch(speakReplies, { speakReplies = it }, Modifier.padding(horizontal = 6.dp))
            Text("♾ Qo'l tegmasdan", style = MaterialTheme.typography.labelLarge); Switch(handsFree, { handsFree = it; if (it) speakReplies = true }, Modifier.padding(horizontal = 6.dp))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.lines.isEmpty()) item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("👩‍🏫", fontSize = 48.sp)
                    Text("Ingliz tilida gaplashamiz!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Hint("Ustoz darajangizga (${level?.name ?: "A2"}) moslashadi, xatolaringizni tuzatadi va yangi so'zlarni kartochkalarga qo'shadi.")
                    Spacer(Modifier.height(8.dp))
                    listOf("Hi! Let's talk about my day.", "Can we practise a job interview?", "Let's talk about football.", "Menga travel mavzusida gaplashaylik").forEach {
                        OutlinedButton(onClick = { g.tutorChat.send(it, reply) }, modifier = Modifier.padding(2.dp)) { Text(it) }
                    }
                }
            }
            items(ui.lines, key = { it.id }) { TutorBubble(g, it) }
            ui.draft?.let { d -> item(key = "d") { if (d.isNotBlank()) TutorBubble(g, TutorLine(0, false, "$d ▍")) else LinearProgressIndicator(Modifier.fillMaxWidth()) } }
            ui.error?.let { e -> item(key = "e") { Text("⚠ $e", color = MaterialTheme.colorScheme.error) } }
        }
        (listen as? ListenState.Partial)?.let { Text("🎧 ${it.text}", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary) }
        (listen as? ListenState.Error)?.let { Text(it.message, modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val listening = listen is ListenState.Listening || listen is ListenState.Partial
            FilledIconButton(onClick = { if (listening) g.speech.stop() else mic() }, modifier = Modifier.size(52.dp)) { Text(if (listening) "⏺" else "🎙", fontSize = 22.sp) }
            OutlinedTextField(input, { input = it }, Modifier.weight(1f).padding(horizontal = 6.dp), placeholder = { Text("Type in English…") }, maxLines = 4, shape = RoundedCornerShape(20.dp))
            FilledIconButton(onClick = { g.tutorChat.send(input, reply); input = "" }, enabled = input.isNotBlank() && !ui.busy) { Text("➤") }
        }
        Row(Modifier.padding(horizontal = 8.dp)) {
            TextButton(onClick = { g.tutorChat.reset() }) { Text("Yangi suhbat") }
        }
    }
}

@Composable
private fun TutorBubble(g: AppGraph, l: TutorLine) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (l.fromStudent) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 330.dp).background(
                if (l.fromStudent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp),
            ).padding(12.dp),
        ) {
            Text(l.text, color = if (l.fromStudent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
            l.fixes.forEach { (w, r) ->
                Spacer(Modifier.height(6.dp))
                Text("✍ $w → $r", color = Color(0xFFE65100), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            if (l.words.isNotEmpty()) Text("🆕 " + l.words.joinToString { "${it.first} — ${it.second}" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            if (!l.fromStudent && l.id != 0L) Text("🔊 Tinglash", modifier = Modifier.padding(top = 4.dp).clickable { g.speaker.speak(l.text, "en-US") }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TutorLesson(g: AppGraph) {
    val st by g.tutor.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var topic by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val level = st.level ?: Cefr.A2
    val suggestions = when (level) {
        Cefr.A1, Cefr.A2 -> listOf("Present Simple", "My family", "At the shop", "Past Simple", "Numbers & time")
        Cefr.B1, Cefr.B2 -> listOf("Present Perfect vs Past", "Conditionals", "Phrasal verbs", "Job interview", "Passive voice")
        else -> listOf("Inversion", "Academic writing", "Idioms in business", "Nuances of modals", "Debate skills")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Daraja: ${level.title}", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(topic, { topic = it }, Modifier.fillMaxWidth(), label = { Text("Mavzu (bo'sh qolsa AI tanlaydi)") })
        Row(Modifier.padding(vertical = 6.dp).horizontalScrollState(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEach { s -> FilterChip(selected = topic == s, onClick = { topic = s }, label = { Text(s) }) }
        }
        Button(enabled = !busy, onClick = {
            busy = true; text = ""
            scope.launch {
                val raw = g.agent.task(TutorPrompts.lesson(level, topic, st.interests, st.mistakes), g.settings.value, "You are an expert English teacher.") { text = TutorTags.parse(it).clean }
                val parsed = TutorTags.parse(raw)
                text = parsed.clean
                g.tutor.addWords(parsed.words)
                g.tutor.reward(10)
                busy = false
            }
        }) { Text(if (busy) "Tayyorlanmoqda…" else "✨ Shaxsiy dars yaratish") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        if (text.isNotBlank()) Card(Modifier.fillMaxWidth().padding(top = 12.dp)) { Box(Modifier.padding(14.dp)) { RichText(text) } }
    }
}

@Composable
private fun Modifier.horizontalScrollState(): Modifier = this.horizontalScroll(rememberScrollState())

@Composable
private fun TutorTest(g: AppGraph, done: () -> Unit) {
    val scope = rememberCoroutineScope()
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Cefr?>(null) }
    val qs = PlacementTest.questions
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        val r = result
        if (r != null) {
            Text("🎉", fontSize = 56.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text("Sizning darajangiz: ${r.title}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("To'g'ri javoblar: ${answers.count { qs[it.key].answer == it.value }} / ${qs.size}", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(onClick = done, modifier = Modifier.fillMaxWidth()) { Text("Ustoz bilan suhbatni boshlash") }
            OutlinedButton(onClick = { answers.clear(); index = 0; result = null }, modifier = Modifier.fillMaxWidth()) { Text("Testni qayta topshirish") }
            return@Column
        }
        Hint("Savol ${index + 1} / ${qs.size} · bilmasangiz \"Bilmayman\"ni bosing — bu aniqroq natija beradi.")
        LinearProgressIndicator(progress = { index / qs.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        val q = qs[index]
        Text(q.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 12.dp))
        fun next(choice: Int) {
            answers[index] = choice
            if (index < qs.size - 1) index++ else {
                val lvl = PlacementTest.score(answers.toMap())
                result = lvl
                scope.launch { g.tutor.update { it.copy(level = lvl) }; g.tutor.reward(20) }
            }
        }
        q.options.forEachIndexed { i, o ->
            OutlinedButton(onClick = { next(i) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(o) }
        }
        TextButton(onClick = { next(-1) }) { Text("Bilmayman") }
        Spacer(Modifier.height(16.dp))
        Hint("Yoki darajani o'zingiz tanlang:")
        Row(Modifier.horizontalScrollState(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Cefr.entries.forEach { c -> FilterChip(false, onClick = { scope.launch { g.tutor.update { it.copy(level = c) } }; done() }, label = { Text(c.name) }) }
        }
    }
}

@Composable
private fun TutorWords(g: AppGraph) {
    val st by g.tutor.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val now = remember(st.cards) { System.currentTimeMillis() }
    val due = remember(st.cards) { Srs.due(st.cards, now) }
    var flipped by remember { mutableStateOf(false) }
    var newWord by rememberSaveable { mutableStateOf("") }
    var newMeaning by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Jami so'zlar: ${st.cards.size} · Bugun takrorlash: ${due.size}", fontWeight = FontWeight.SemiBold)
        val card = due.firstOrNull()
        if (card == null) {
            Hint("Hozircha takrorlanadigan so'z yo'q. Suhbat va darslardagi yangi so'zlar avtomatik qo'shiladi.")
        } else {
            Box(
                Modifier.fillMaxWidth().height(200.dp).padding(vertical = 12.dp).clip(RoundedCornerShape(24.dp))
                    .background(gradientOf(Color(0xFF7C3AED), Color(0xFF2563EB))).clickable { flipped = !flipped },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(card.word, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    if (flipped) Text(card.meaning.ifBlank { "—" }, color = Color.White, fontSize = 20.sp)
                    else Text("Ma'nosini ko'rish uchun bosing", color = Color.White.copy(alpha = 0.8f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { g.speaker.speak(card.word, "en-US") }) { Text("🔊") }
                listOf(1 to "Esdan chiqdi", 3 to "Qiyin", 4 to "Yaxshi", 5 to "Oson").forEach { (q, label) ->
                    OutlinedButton(onClick = {
                        flipped = false
                        scope.launch {
                            g.tutor.update { s -> s.copy(cards = s.cards.map { if (it.word == card.word) Srs.review(it, q, System.currentTimeMillis()) else it }) }
                            if (q >= 3) g.tutor.reward(2)
                        }
                    }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text(label, fontSize = 12.sp) }
                }
            }
        }
        SectionTitle("So'z qo'shish")
        OutlinedTextField(newWord, { newWord = it }, Modifier.fillMaxWidth(), label = { Text("English word") }, singleLine = true)
        OutlinedTextField(newMeaning, { newMeaning = it }, Modifier.fillMaxWidth(), label = { Text("Ma'nosi") }, singleLine = true)
        Button(enabled = newWord.isNotBlank(), onClick = { scope.launch { g.tutor.addWords(listOf(newWord.trim() to newMeaning.trim())) }; newWord = ""; newMeaning = "" }) { Text("Qo'shish") }
        SectionTitle("Barcha so'zlar")
        st.cards.sortedBy { it.word.lowercase() }.forEach { c: WordCard ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(c.word, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(c.meaning, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { scope.launch { g.tutor.update { s -> s.copy(cards = s.cards.filterNot { it.word == c.word }) } } }) { Text("✕") }
            }
        }
    }
}

@Composable
private fun TutorProgress(g: AppGraph) {
    val st by g.tutor.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var goal by rememberSaveable(st.goal) { mutableStateOf(st.goal) }
    var interests by rememberSaveable(st.interests) { mutableStateOf(st.interests) }
    var report by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Daraja", st.level?.name ?: "—"); Stat("XP", st.xp.toString()); Stat("Streak", "${st.streak}🔥"); Stat("So'zlar", st.cards.size.toString())
        }
        SectionTitle("Shaxsiy sozlash")
        OutlinedTextField(goal, { goal = it }, Modifier.fillMaxWidth(), label = { Text("Maqsad (IELTS 7, ish, sayohat…)") })
        OutlinedTextField(interests, { interests = it }, Modifier.fillMaxWidth(), label = { Text("Qiziqishlar (futbol, IT, kino…)") })
        Button(onClick = { scope.launch { g.tutor.update { it.copy(goal = goal, interests = interests) } } }) { Text("Saqlash") }
        SectionTitle("AI baholash")
        Hint("Ustoz so'nggi suhbatingizni tahlil qiladi, kuchli/zaif tomonlar va reja beradi, darajani yangilaydi.")
        Button(enabled = !busy, onClick = {
            val t = g.tutorChat.transcript()
            if (t.isBlank()) { report = "Avval \"Suhbat\" bo'limida ustoz bilan bir oz gaplashing."; return@Button }
            busy = true
            scope.launch {
                val raw = g.agent.task(TutorPrompts.assessment(st.level ?: Cefr.A2, t), g.settings.value) { report = TutorTags.parse(it).clean }
                val p = TutorTags.parse(raw)
                report = p.clean + (p.level?.let { "\n\n✅ Yangi daraja: ${it.title}" } ?: "")
                p.level?.let { l -> g.tutor.update { it.copy(level = l, sessions = it.sessions + 1) } }
                busy = false
            }
        }) { Text(if (busy) "Tahlil qilinmoqda…" else "📊 Meni baholab ber") }
        if (report.isNotBlank()) Card(Modifier.fillMaxWidth().padding(top = 10.dp)) { Box(Modifier.padding(14.dp)) { RichText(report) } }
        SectionTitle("Ko'p uchraydigan xatolar")
        if (st.mistakes.isEmpty()) Hint("Hozircha xato qayd etilmagan 👍")
        st.mistakes.take(20).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        if (st.mistakes.isNotEmpty()) TextButton(onClick = { scope.launch { g.tutor.update { it.copy(mistakes = emptyList()) } } }) { Text("Ro'yxatni tozalash") }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

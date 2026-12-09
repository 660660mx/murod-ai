package com.murodai.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.agent.AgentEvent
import com.murodai.app.agent.BuiltinAgents
import com.murodai.app.agent.ToolContext
import com.murodai.app.engine.Msg
import com.murodai.app.AppGraph
import com.murodai.app.vision.VisionAnalyzer
import com.murodai.app.voice.Lang
import com.murodai.app.voice.ListenState
import com.murodai.app.voice.SupportedLanguages
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun VoiceScreen(g: AppGraph, onBack: (() -> Unit)?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }
    DisposableEffect(Unit) {
        onDispose { g.speech.stop(); g.speaker.stop() }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenBar("🎙 Ovoz va tarjimon", onBack)
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Ovozli suhbat") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Tarjimon") })
        }
        if (!micGranted) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ovoz bilan ishlash uchun mikrofon ruxsati kerak.")
                Button(onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Mikrofonga ruxsat berish") }
            }
        } else if (tab == 0) VoiceConversation(g) else Translator(g)
    }
}

@Composable
private fun LanguagePicker(label: String, value: Lang, onPick: (Lang) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        OutlinedButton(onClick = { open = true }) { Text(value.name) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SupportedLanguages.forEach { l -> DropdownMenuItem(text = { Text(l.name) }, onClick = { onPick(l); open = false }) }
        }
    }
}

private data class Turn(val user: Boolean, val text: String)

/** Qo'lsiz ovozli suhbat: tinglash → AI → ovoz chiqarib o'qish → yana tinglash. Kamera rasmini ham kontekst sifatida qo'shish mumkin. */
@Composable
private fun VoiceConversation(g: AppGraph) {
    val c = g
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listen by c.speech.state.collectAsStateWithLifecycle()
    val speaking by c.speaker.speaking.collectAsStateWithLifecycle()
    var lang by remember { mutableStateOf(SupportedLanguages[0]) }
    var handsFree by rememberSaveable { mutableStateOf(true) }
    var active by remember { mutableStateOf(false) }
    var thinking by remember { mutableStateOf(false) }
    var aiPartial by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<Turn>() }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var photoContext by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            photo = bmp
            scope.launch {
                photoContext = runCatching { VisionAnalyzer.describePrompt(c.vision.analyze(bmp), "") }.getOrDefault("")
                toast(context, "Kamera rasmi suhbatga qo'shildi")
            }
        }
    }

    lateinit var listenNow: () -> Unit
    fun answer(userText: String) {
        turns += Turn(true, userText)
        thinking = true
        aiPartial = ""
        job = scope.launch {
            val history = turns.dropLast(1).map { Msg(if (it.user) "user" else "assistant", it.text) }
            val question = if (photoContext.isNotBlank()) "$photoContext\n\nFoydalanuvchi savoli: $userText" else userText
            val prompt = "Javobni qisqa, og'zaki suhbatga mos (markdown'siz) qilib, ${lang.name} tilida ber. $question"
            val sb = StringBuilder()
            try {
                val toolCtx = object : ToolContext {
                    override fun showOnScreen(html: String) = c.showOnScreen(html)
                    override fun openBrowser(url: String) = c.openInBrowser(url)
                }
                c.agent.run(history + Msg("user", prompt), BuiltinAgents.UNIVERSAL, c.settings.value, toolCtx).collect { e ->
                    when (e) {
                        is AgentEvent.Draft -> aiPartial = e.text
                        is AgentEvent.ToolStarted -> aiPartial = "🔧 ${e.name}…"
                        is AgentEvent.Final -> { sb.setLength(0); sb.append(e.text) }
                        is AgentEvent.Failed -> { sb.setLength(0); sb.append(e.message) }
                        is AgentEvent.ToolFinished -> Unit
                    }
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                sb.append("Xato: ${t.message}")
            }
            thinking = false
            val answerText = sb.toString().trim()
            turns += Turn(false, answerText)
            aiPartial = ""
            c.speaker.speak(answerText, lang.tag) { if (active && handsFree) scope.launch { listenNow() } }?.let { toast(context, it) }
        }
    }
    listenNow = { c.speech.start(lang.tag) { text -> answer(text) } }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LanguagePicker("Suhbat tili", lang) { lang = it }
            Column(Modifier.padding(start = 16.dp)) {
                Text("Qo'lsiz rejim", style = MaterialTheme.typography.labelSmall)
                Switch(checked = handsFree, onCheckedChange = { handsFree = it })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!active) {
                Button(onClick = { active = true; listenNow() }) { Text("🎙 Suhbatni boshlash") }
            } else {
                Button(onClick = {
                    active = false; job?.cancel(); c.speech.stop(); c.speaker.stop(); thinking = false
                }) { Text("■ Tugatish") }
                OutlinedButton(onClick = { c.speaker.stop(); listenNow() }, enabled = !thinking) { Text("Gapirish") }
            }
            OutlinedButton(onClick = { takePhoto.launch(null) }) { Text("📷 Kamera") }
        }
        val status = when {
            thinking -> "AI o'ylayapti…"
            speaking -> "AI gapiryapti…"
            listen is ListenState.Listening -> "Tinglayapman…"
            listen is ListenState.Partial -> "Tinglayapman: ${(listen as ListenState.Partial).text}"
            listen is ListenState.Error -> (listen as ListenState.Error).message
            active -> "Tayyor"
            else -> "Boshlash uchun tugmani bosing. Javoblar ovoz chiqarib o'qiladi."
        }
        Text(status, color = if (listen is ListenState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        photo?.let {
            Image(it.asImageBitmap(), contentDescription = "Kamera rasmi", modifier = Modifier.height(120.dp), contentScale = ContentScale.Fit)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            turns.forEach { t ->
                Card(Modifier.fillMaxWidth()) {
                    Text((if (t.user) "Siz: " else "AI: ") + t.text, Modifier.padding(10.dp))
                }
            }
            if (aiPartial.isNotBlank()) Card(Modifier.fillMaxWidth()) { Text("AI: $aiPartial", Modifier.padding(10.dp)) }
        }
    }
}

@Composable
private fun Translator(g: AppGraph) {
    val c = g
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listen by c.speech.state.collectAsStateWithLifecycle()
    var from by remember { mutableStateOf(SupportedLanguages[0]) }
    var to by remember { mutableStateOf(SupportedLanguages[2]) }
    var source by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var autoSpeak by rememberSaveable { mutableStateOf(true) }
    var conversationMode by rememberSaveable { mutableStateOf(false) }

    fun translate(text: String, src: Lang, dst: Lang) {
        if (text.isBlank()) return
        busy = true
        scope.launch {
            result = try {
                c.agent.task(
                    "Quyidagi matnni ${src.name} tilidan ${dst.name} tiliga tarjima qil. Faqat tarjimani yoz, izohsiz.\n\n$text", c.settings.value) { partial -> result = partial }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                "Xato: ${t.message}"
            }
            busy = false
            if (autoSpeak && !result.startsWith("Xato")) c.speaker.speak(result, dst.tag)?.let { toast(context, it) }
        }
    }

    LaunchedEffect(listen) {
        val l = listen
        if (l is ListenState.Partial) source = l.text
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguagePicker("Qaysi tildan", from) { from = it }
            OutlinedButton(onClick = { val t = from; from = to; to = t; val s = source; source = result; result = s }) { Text("⇄") }
            LanguagePicker("Qaysi tilga", to) { to = it }
        }
        OutlinedTextField(source, { source = it }, Modifier.fillMaxWidth(), label = { Text("Matn (${from.name})") }, minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { translate(source, from, to) }, enabled = !busy && source.isNotBlank()) { Text(if (busy) "Tarjima…" else "Tarjima qilish") }
            OutlinedButton(onClick = {
                c.speech.start(from.tag) { text -> source = text; translate(text, from, to) }
            }) { Text(if (listen is ListenState.Listening || listen is ListenState.Partial) "Tinglayapman…" else "🎙 Gapirib tarjima") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = autoSpeak, onClick = { autoSpeak = !autoSpeak }, label = { Text("Tarjimani o'qib berish") })
            FilterChip(selected = conversationMode, onClick = { conversationMode = !conversationMode }, label = { Text("Ikki tomonlama suhbat") },
                modifier = Modifier.padding(start = 8.dp))
        }
        if (conversationMode) {
            Text("Ikki kishi navbat bilan gapiradi: har biri o'z tugmasini bosadi.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { c.speech.start(from.tag) { t -> source = t; translate(t, from, to) } }) { Text("🎙 ${from.name}") }
                Button(onClick = { c.speech.start(to.tag) { t -> source = t; translate(t, to, from) } }) { Text("🎙 ${to.name}") }
            }
        }
        (listen as? ListenState.Error)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
        if (result.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(to.name, style = MaterialTheme.typography.labelSmall)
                    Text(result, style = MaterialTheme.typography.bodyLarge)
                    Row {
                        OutlinedButton(onClick = { c.speaker.speak(result, to.tag)?.let { toast(context, it) } }) { Text("🔊 O'qish") }
                        OutlinedButton(onClick = { copyToClipboard(context, result) }, modifier = Modifier.padding(start = 8.dp)) { Text("Nusxa") }
                    }
                }
            }
        }
        Text(
            "Offlayn ishlashi uchun: telefonda Google'ning offlayn nutq paketi va TTS ovozi yuklangan bo'lishi, tarjima uchun esa lokal model yuklangan bo'lishi kerak.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

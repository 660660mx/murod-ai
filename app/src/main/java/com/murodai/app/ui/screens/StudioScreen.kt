package com.murodai.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.murodai.app.ai.orchestrator.Intent
import com.murodai.app.media.EditParams
import com.murodai.app.media.GifEncoder
import com.murodai.app.media.ImageOps
import com.murodai.app.media.MediaSaver
import com.murodai.app.media.PhotoFilter
import com.murodai.app.media.VideoEncoder
import com.murodai.app.ui.MainViewModel
import com.murodai.app.vision.VisionAnalyzer
import com.murodai.app.vision.VisionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StudioScreen(vm: MainViewModel, sendToChat: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Ko'rish·OCR") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Foto") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("GIF·Video") })
        }
        when (tab) {
            0 -> VisionLab(vm, sendToChat)
            1 -> PhotoEditor()
            else -> AnimationMaker()
        }
    }
}

@Composable
private fun VisionLab(vm: MainViewModel, sendToChat: (String) -> Unit) {
    val c = vm.container
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<VisionResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }

    fun analyze(bmp: Bitmap) {
        bitmap = bmp; result = null; aiAnswer = ""; busy = true
        scope.launch {
            result = runCatching { c.vision.analyze(bmp) }.onFailure { toast(context, "Tahlil xatosi: ${it.message}") }.getOrNull()
            busy = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { it?.let(::analyze) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) { ImageOps.load(context, uri, 2048) }
            if (bmp != null) analyze(bmp) else toast(context, "Rasm ochilmadi")
        }
    }

    fun ask(task: String) {
        val r = result ?: return
        busy = true; aiAnswer = ""
        scope.launch {
            aiAnswer = try {
                c.ai.taskText(VisionAnalyzer.describePrompt(r, task), Intent.DESCRIBE) { aiAnswer = it }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                "Xato: ${t.message}"
            }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rasm yoki hujjatni oling: matnni o'qiyman (OCR), obyektlarni aniqlayman va AI bilan tushuntiraman. Hammasi offlayn.",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { camera.launch(null) }) { Text("📷 Kamera") }
            OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("🖼 Galereya") }
        }
        bitmap?.let { Image(it.asImageBitmap(), "Rasm", Modifier.fillMaxWidth().height(220.dp), contentScale = ContentScale.Fit) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        result?.let { r ->
            if (r.labels.isNotEmpty()) {
                Text("Aniqlangan: " + r.labels.take(8).joinToString { "${it.first} ${(it.second * 100).toInt()}%" }, style = MaterialTheme.typography.bodySmall)
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text("Matn (${r.blocks} blok)", style = MaterialTheme.typography.labelMedium)
                    Text(r.text.ifBlank { "Matn topilmadi" })
                    if (r.text.isNotBlank()) Row {
                        OutlinedButton(onClick = { copyToClipboard(context, r.text) }) { Text("Nusxa") }
                        OutlinedButton(onClick = { c.speaker.speak(r.text, "uz-UZ")?.let { w -> toast(context, w) } }, modifier = Modifier.padding(start = 6.dp)) { Text("🔊") }
                        OutlinedButton(onClick = { sendToChat("Quyidagi matn bo'yicha yordam ber:\n\n${r.text}") }, modifier = Modifier.padding(start = 6.dp)) { Text("Chatga") }
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { ask("Rasmni batafsil tasvirlab, tushuntirib ber.") }, enabled = !busy) { Text("Tasvirla") }
                OutlinedButton(onClick = { ask("Rasmdagi matnni o'zbek tiliga tarjima qil.") }, enabled = !busy) { Text("Tarjima (uz)") }
                OutlinedButton(onClick = { ask("Rasmdagi matnni ingliz tiliga tarjima qil.") }, enabled = !busy) { Text("Tarjima (en)") }
                OutlinedButton(onClick = { ask("Rasmdagi matnning qisqacha mazmunini yoz.") }, enabled = !busy) { Text("Xulosa") }
            }
            OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth(), label = { Text("Rasm haqida savol") })
            Button(onClick = { ask(question) }, enabled = !busy && question.isNotBlank()) { Text("So'rash") }
            if (aiAnswer.isNotBlank()) Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) { RichText(aiAnswer) } }
        }
    }
}

@Composable
private fun PhotoEditor() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var params by remember { mutableStateOf(EditParams()) }
    var saving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            original = withContext(Dispatchers.IO) { ImageOps.load(context, uri, 3000) }
            params = EditParams()
            if (original == null) toast(context, "Rasm ochilmadi")
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { if (it != null) { original = it; params = EditParams() } }

    LaunchedEffect(original, params) {
        val src = original ?: return@LaunchedEffect
        preview = withContext(Dispatchers.Default) { ImageOps.apply(ImageOps.scaleDown(src, 1080), params) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("🖼 Rasm tanlash") }
            OutlinedButton(onClick = { camera.launch(null) }) { Text("📷") }
        }
        preview?.let { Image(it.asImageBitmap(), "Ko'rinish", Modifier.fillMaxWidth().height(300.dp), contentScale = ContentScale.Fit) }
        if (original != null) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhotoFilter.entries.forEach { f ->
                    FilterChip(selected = params.filter == f, onClick = { params = params.copy(filter = f) }, label = { Text(f.title) })
                }
            }
            LabeledSlider("Yorqinlik", params.brightness, -100f..100f) { params = params.copy(brightness = it) }
            LabeledSlider("Kontrast", params.contrast, 0.5f..2f) { params = params.copy(contrast = it) }
            LabeledSlider("To'yinganlik", params.saturation, 0f..2f) { params = params.copy(saturation = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { params = params.copy(rotation = (params.rotation + 90) % 360) }) { Text("↻ 90°") }
                OutlinedButton(onClick = { params = params.copy(flipH = !params.flipH) }) { Text("⇋ Ko'zgu") }
                OutlinedButton(onClick = { params = EditParams() }) { Text("Asliga") }
            }
            OutlinedTextField(params.caption, { params = params.copy(caption = it) }, Modifier.fillMaxWidth(), label = { Text("Rasmga yozuv") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = params.captionAtTop, onClick = { params = params.copy(captionAtTop = !params.captionAtTop) }, label = { Text("Yozuv tepada") })
                FilterChip(selected = params.captionColor == android.graphics.Color.YELLOW,
                    onClick = { params = params.copy(captionColor = if (params.captionColor == android.graphics.Color.YELLOW) android.graphics.Color.WHITE else android.graphics.Color.YELLOW) },
                    label = { Text("Sariq yozuv") }, modifier = Modifier.padding(start = 6.dp))
            }
            LabeledSlider("Yozuv o'lchami", params.captionSizePct, 3f..14f) { params = params.copy(captionSizePct = it) }
            Button(enabled = !saving, onClick = {
                val src = original ?: return@Button
                saving = true
                scope.launch {
                    val msg = runCatching {
                        val full = withContext(Dispatchers.Default) { ImageOps.apply(src, params) }
                        MediaSaver.saveBitmap(context, full, "murod_${System.currentTimeMillis()}")
                    }.fold({ "Saqlandi: $it" }, { "Xato: ${it.message}" })
                    saving = false
                    toast(context, msg)
                }
            }) { Text(if (saving) "Saqlanmoqda…" else "💾 Galereyaga saqlash") }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text("$label: ${"%.2f".format(value)}", style = MaterialTheme.typography.labelMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun AnimationMaker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val frames = remember { mutableStateListOf<Bitmap>() }
    var delay by remember { mutableFloatStateOf(500f) }
    var size by remember { mutableIntStateOf(480) }
    var progress by remember { mutableStateOf<Float?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { uris.mapNotNull { ImageOps.load(context, it, 1280) } }
            frames.addAll(loaded)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { if (it != null) frames.add(it) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rasmlardan animatsion GIF yoki MP4 video yasang. Kadrlar tartibi — tanlangan tartib.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("+ Rasmlar") }
            OutlinedButton(onClick = { camera.launch(null) }) { Text("📷 Kadr") }
            OutlinedButton(onClick = { frames.clear() }, enabled = frames.isNotEmpty()) { Text("Tozalash") }
        }
        Text("Kadrlar: ${frames.size}")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            frames.forEachIndexed { i, f ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(f.asImageBitmap(), "Kadr ${i + 1}", Modifier.size(72.dp), contentScale = ContentScale.Crop)
                    OutlinedButton(onClick = { frames.removeAt(i) }) { Text("O'chir") }
                }
            }
        }
        LabeledSlider("Kadr davomiyligi (ms)", delay, 100f..3000f) { delay = it }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(320, 480, 720).forEach { s -> FilterChip(selected = size == s, onClick = { size = s }, label = { Text("${s}px") }) }
        }
        progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = frames.size >= 1 && progress == null, onClick = {
                val list = frames.toList()
                progress = 0f
                scope.launch {
                    val msg = runCatching {
                        val file = File(context.cacheDir, "murod_${System.currentTimeMillis()}.gif")
                        withContext(Dispatchers.Default) {
                            val first = list.first()
                            val w = size
                            val h = (size * first.height.toFloat() / first.width).toInt().coerceIn(16, 1280)
                            file.outputStream().buffered().use { out ->
                                val enc = GifEncoder(out, w, h)
                                list.forEachIndexed { i, b ->
                                    enc.addFrame(ImageOps.framePixels(b, w, h), delay.toInt())
                                    progress = (i + 1f) / list.size
                                }
                                enc.finish()
                            }
                        }
                        MediaSaver.saveFile(context, file, file.name, "image/gif").also { file.delete() }
                    }.fold({ "GIF saqlandi: $it" }, { "Xato: ${it.message}" })
                    progress = null
                    toast(context, msg)
                }
            }) { Text("GIF yasash") }
            Button(enabled = frames.size >= 1 && progress == null, onClick = {
                val list = frames.toList()
                progress = 0f
                scope.launch {
                    val msg = runCatching {
                        val file = File(context.cacheDir, "murod_${System.currentTimeMillis()}.mp4")
                        val first = list.first()
                        val landscape = first.width >= first.height
                        val w = if (landscape) 1280 else 720
                        val h = if (landscape) 720 else 1280
                        VideoEncoder.encodeSlideshow(list, file, w, h, delay / 1000f, fps = 15) { p -> progress = p }
                        MediaSaver.saveFile(context, file, file.name, "video/mp4").also { file.delete() }
                    }.fold({ "Video saqlandi: $it" }, { "Xato: ${it.message}" })
                    progress = null
                    toast(context, msg)
                }
            }) { Text("MP4 video yasash") }
        }
    }
}

package com.murodai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.murodai.app.AppGraph
import com.murodai.app.buildx.core.EventLevel
import com.murodai.app.buildx.core.TaskStatus
import com.murodai.app.buildx.telemetry.HealthScore
import com.murodai.app.buildx.telemetry.HealthScores
import com.murodai.app.buildx.telemetry.Priority
import com.murodai.app.buildx.telemetry.RecommendationEngine
import com.murodai.app.core.DeviceMonitor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val NA = "Mavjud emas"

/** MUROD BUILD X — jonli boshqaruv markazi. Faqat haqiqiy o'lchovlar; o'lchab bo'lmasa "Mavjud emas". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(g: AppGraph, onBack: (() -> Unit)?, go: (String) -> Unit) {
    val x = g.buildx
    LaunchedEffect(Unit) { x.sampleLoop(2_000) }
    val snap by x.snapshot.collectAsStateWithLifecycle()
    val dev by x.device.collectAsStateWithLifecycle()
    val tasks by x.ledger.tasks.collectAsStateWithLifecycle()
    val events by x.events.recent.collectAsStateWithLifecycle()
    val providers by x.models.providers.collectAsStateWithLifecycle()
    val models by x.models.models.collectAsStateWithLifecycle()
    val stats by x.ai.stats.collectAsStateWithLifecycle()
    val decision by x.ai.lastDecision.collectAsStateWithLifecycle()
    val diag by x.diagRunning.collectAsStateWithLifecycle()
    var levelFilter by remember { mutableStateOf<EventLevel?>(null) }
    var openScore by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenBar("Boshqaruv markazi", onBack) {
            TextButton(onClick = { go("modelcenter") }) { Text("Modellar") }
        }
        val s = snap
        if (s == null) { Text("O'lchanmoqda…", Modifier.padding(16.dp)); return@Column }
        val scores = remember(s) { HealthScores.all(s) }
        val recs = remember(s, providers, models, stats) { RecommendationEngine.evaluate(s, providers, models, stats) }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scores.forEach { sc -> ScoreTile(sc, open = openScore == sc.title) { openScore = if (openScore == sc.title) null else sc.title } }
                }
                Hint("Har bir skor alohida o'lchanadi. Bosing — formula va dalil ko'rinadi.")
            }

            if (recs.isNotEmpty()) {
                item { SectionTitle("AI tavsiyalari (${recs.size})") }
                items(recs, key = { it.id }) { r ->
                    Panel(color = when (r.priority) { Priority.CRITICAL -> Color(0x33EF4444); Priority.HIGH -> Color(0x33F59E0B); else -> MaterialTheme.colorScheme.surfaceVariant }) {
                        Text("${r.priority.title} · ${r.condition}", fontWeight = FontWeight.SemiBold)
                        Kv("Dalil", r.evidence); Kv("Ta'sir", r.impact); Kv("Yechim", r.solution)
                        r.effort?.let { Kv("Taxminiy vaqt", it) }
                        Kv("Tekshirish", r.verification)
                        Row {
                            if (r.actionRoute != null) TextButton(onClick = { go(r.actionRoute) }) { Text(r.actionLabel ?: "Ochish") }
                            if (r.id == "crash") TextButton(onClick = { x.clearCrash() }) { Text("Yozuvni tozalash") }
                        }
                    }
                }
            } else item { Panel { Text("✅ Faol muammo aniqlanmadi") } }

            item {
                Panel {
                    Header("A · Ilova salomatligi")
                    Kv("Ishlash vaqti", duration(s.uptimeMs))
                    Kv("Oxirgi 1 soat", "${s.errorsLastHour} xato · ${s.warningsLastHour} ogohlantirish")
                    Kv("Oxirgi crash", if (s.lastCrash == null) "yo'q" else s.lastCrash.lineSequence().first())
                    Kv("Lokal model", s.localModelName ?: "yuklanmagan")
                }
            }

            item {
                Panel {
                    Header("C · AI federatsiyasi")
                    Kv("Provayderlar", "${s.providersUsable} tayyor / ${s.providersTotal}")
                    Kv("Modellar", "${s.modelsEnabled} yoqilgan / ${s.modelsTotal}")
                    Kv("Chaqiriqlar", "${s.aiCalls} · xato ${s.aiFailures} · zaxiraga o'tish ${s.aiFallbacks}")
                    Kv("O'rtacha javob", s.aiAvgLatencyMs?.let { "$it ms" } ?: NA)
                    Kv("Chetlatilgan modellar", s.modelsWithOpenCircuit.toString())
                    val tokIn = stats.values.sumOf { it.inputTokens }; val tokOut = stats.values.sumOf { it.outputTokens }
                    val unknown = stats.values.sumOf { it.callsWithoutUsage }
                    Kv("Tokenlar", if (tokIn + tokOut == 0L && unknown == 0) NA else "kirish $tokIn · chiqish $tokOut" + if (unknown > 0) " (+$unknown chaqiriq: provayder bermagan)" else "")
                    val costs = models.mapNotNull { m -> stats[m.id]?.costUsd(m) }
                    Kv("Taxminiy narx", if (costs.isEmpty()) "$NA (model narxi kiritilmagan)" else "≈ $" + String.format(Locale.US, "%.4f", costs.sum()) + " (taxmin)")
                    decision?.let { Kv("Oxirgi marshrut", it) }
                }
            }

            item {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Header("B/E · Vazifalar daftari", Modifier.weight(1f))
                        Button(onClick = { x.runDiagnostics() }, enabled = !diag) { Text(if (diag) "Tekshirilmoqda…" else "Tizimni tekshirish") }
                    }
                    val p = x.ledger.progress()
                    if (p.percent != null) {
                        LinearProgressIndicator(progress = { p.percent!! / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        Hint("${p.percent}% — ${p.verifiedWeight}/${p.totalWeight} og'irlik dalil bilan tasdiqlangan")
                    } else Hint("Vazifa yo'q. «Tizimni tekshirish» haqiqiy tekshiruvlarni daftarga yozadi.")
                    tasks.forEach { t ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text("${statusIcon(t.status)} ${t.title} — ${t.status.title}", style = MaterialTheme.typography.bodyMedium)
                            if (t.evidence.isNotBlank()) Hint("dalil: ${t.evidence}")
                            if (t.note.isNotBlank()) Hint(t.note)
                        }
                    }
                }
            }

            item {
                Panel {
                    Header("F · Qurilma resurslari")
                    val d = dev
                    Bar("RAM", s.totalRamMb?.let { tot -> s.availRamMb?.let { av -> (tot - av).toFloat() / tot } }, s.totalRamMb?.let { tot -> String.format(Locale.US, "%.1f / %.1f GB band", (tot - (s.availRamMb ?: 0L)) / 1024.0, tot / 1024.0) })
                    Bar("Ilova heap", s.appHeapMaxMb?.let { mx -> s.appHeapUsedMb?.let { u -> u.toFloat() / mx } }, s.appHeapMaxMb?.let { "${s.appHeapUsedMb} / $it MB" })
                    Kv("Jarayon CPU", s.processCpuPercent?.let { String.format(Locale.US, "%.1f%%", it) + " (${d?.cores ?: "?"} yadro)" } ?: "o'lchanmoqda…")
                    Kv("Bo'sh xotira", s.freeStorageMb?.let { "${it / 1024} GB" } ?: NA)
                    Kv("Ilova ma'lumotlari", s.appStorageMb?.let { "$it MB" } ?: NA)
                    Kv("Harorat holati", s.thermalStatus?.let { DeviceMonitor.thermalLabel(it) } ?: NA)
                    Kv("Batareya", s.batteryPercent?.let { "$it%" + if (s.charging) " ⚡" else "" } ?: NA)
                    Kv("Tarmoq", if (s.networkAvailable) "bor" else "yo'q")
                    Kv("Chip / OS", "${d?.socModel ?: "?"} · ${d?.androidVersion ?: "?"}")
                    if (s.lowMemory) Text("⚠ Tizim: xotira kam (lowMemory)", color = Color(0xFFF59E0B))
                }
            }

            item {
                Panel {
                    Header("G · Xavfsizlik")
                    Kv("Kalit ombori", if (s.secretStoreOk) "✓ Android Keystore AES-256-GCM" else "✗ ishlamayapti")
                    Kv("Shifrlangan kalitlar", s.keysStored.toString())
                    Kv("Log tozalash", "API kalit, Bearer token va parollar hodisalardan avtomatik yashiriladi")
                }
            }

            item {
                Panel {
                    Header("D · Brauzer agenti · Orkestrator · Loyihalar")
                    val blog by x.browser.log.collectAsStateWithLifecycle()
                    val runs by x.orchestrator.runs.collectAsStateWithLifecycle()
                    Kv("Brauzer harakatlari", if (blog.isEmpty()) "hali yo'q" else "${blog.size} · rad etilgan ${blog.count { it.decision.name == "DENY" }} · tasdiq so'ralgan ${blog.count { it.decision.name == "CONFIRM" }}")
                    Kv("Buyruqlar", if (runs.isEmpty()) "hali yo'q" else "${runs.size} · bajarilmoqda ${runs.count { it.running }} · xato ${runs.count { it.error != null }}")
                    Kv("Loyihalar", "${x.workspace.list().size}")
                    Kv("Unit-test qamrovi", "$NA (qurilmada o'lchanmaydi; CI testlari build log'ida)")
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Hodisalar (${events.size})", Modifier.weight(1f))
                    listOf(null, EventLevel.WARN, EventLevel.ERROR).forEach { lv ->
                        Pill(lv?.name ?: "HAMMASI", if (levelFilter == lv) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) { levelFilter = lv }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
            val shown = events.filter { levelFilter == null || it.level == levelFilter }.take(60)
            items(shown) { e ->
                Row(Modifier.fillMaxWidth().let { m -> if (e.route != null) m.clickable { go(e.route) } else m }.padding(vertical = 2.dp)) {
                    Text(timeFmt.format(Date(e.time)), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "[${e.source}] ${e.message}", fontSize = 12.sp,
                        color = when (e.level) { EventLevel.ERROR -> Color(0xFFEF4444); EventLevel.WARN -> Color(0xFFF59E0B); else -> Color.Unspecified },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

private fun statusIcon(s: TaskStatus) = when (s) {
    TaskStatus.VERIFIED -> "✅"; TaskStatus.FAILED -> "❌"; TaskStatus.BLOCKED -> "⛔"; TaskStatus.CANCELLED -> "⊘"
    TaskStatus.PENDING, TaskStatus.WAITING -> "⏳"; else -> "🔄"
}

private fun duration(ms: Long): String {
    val m = ms / 60_000; val h = m / 60
    return if (h > 0) "${h} soat ${m % 60} daq" else "${m} daq ${(ms / 1000) % 60} s"
}

@Composable
private fun ScoreTile(sc: HealthScore, open: Boolean, onClick: () -> Unit) {
    val v = sc.value
    val color = when { v == null -> Color(0xFF64748B); v >= 80 -> Color(0xFF16A34A); v >= 50 -> Color(0xFFF59E0B); else -> Color(0xFFDC2626) }
    Column(
        Modifier.background(color.copy(alpha = 0.15f), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp)
            .let { if (open) it.fillMaxWidth() else it.width(150.dp) },
    ) {
        Text(sc.title, style = MaterialTheme.typography.labelMedium)
        Text(v?.let { "$it" } ?: "—", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color)
        if (open) { Hint("Formula: ${sc.formula}"); Hint("Dalil: ${sc.evidence}"); Hint("Tur: ${if (sc.kind.name == "MEASURED") "o'lchangan" else "taxminiy"}") }
    }
}

@Composable
private fun Panel(color: Color = MaterialTheme.colorScheme.surfaceVariant, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun Header(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier = modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

@Composable
private fun Kv(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(k, Modifier.width(130.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Bar(label: String, fraction: Float?, text: String?) {
    Column(Modifier.padding(vertical = 3.dp)) {
        Row { Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); Text(text ?: NA, style = MaterialTheme.typography.bodySmall) }
        if (fraction != null) LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp),
            color = if (fraction > 0.85f) Color(0xFFDC2626) else MaterialTheme.colorScheme.primary,
        )
    }
}

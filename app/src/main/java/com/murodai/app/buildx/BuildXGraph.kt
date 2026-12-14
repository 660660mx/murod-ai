package com.murodai.app.buildx

import com.murodai.app.AppGraph
import com.murodai.app.buildx.ai.FederatedClient
import com.murodai.app.buildx.ai.ModelCenterStore
import com.murodai.app.buildx.core.EventBus
import com.murodai.app.buildx.core.EventLevel
import com.murodai.app.buildx.core.LedgerException
import com.murodai.app.buildx.core.LedgerTask
import com.murodai.app.buildx.core.TaskLedger
import com.murodai.app.buildx.core.TaskStatus
import com.murodai.app.buildx.telemetry.CrashRecorder
import com.murodai.app.buildx.telemetry.TelemetrySampler
import com.murodai.app.buildx.telemetry.TelemetrySnapshot
import com.murodai.app.engine.EngineState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * MUROD BUILD ULTIMATE X — yadro (1-bosqich): hodisalar shinasi, vazifalar daftari, model federatsiyasi,
 * jonli telemetriya va o'z-o'zini tekshirish. Mavjud Murod AI modullari o'zgarmaydi, ular ustiga quriladi.
 */
class BuildXGraph(private val g: AppGraph) {
    val events = EventBus()
    val ledger = TaskLedger()
    val models = ModelCenterStore(g.app, g.secrets, g.providers)
    val ai = FederatedClient(models, events)
    private val sampler = TelemetrySampler(g.app, g.monitor, g.secrets)

    // --- 2-bosqich (OMEGA): loyihalar, internet, GitHub, brauzer agenti, build, orkestrator ---
    val vault = com.murodai.app.buildx.core.KeyVault(g.secrets)
    val workspace = com.murodai.app.buildx.project.Workspace(java.io.File(g.app.filesDir, "buildx_projects"))
    val github = com.murodai.app.buildx.github.GitHubClient(vault, workspace, g.app.cacheDir)
    val research = com.murodai.app.buildx.web.ResearchEngine(vault, g.web, ai, events)
    val codemagic = com.murodai.app.buildx.build.CodemagicClient(vault, events)
    val browser = com.murodai.app.buildx.browser.AgentBrowser(g.app, ai, events)
    val orchestrator = com.murodai.app.buildx.orchestrator.Orchestrator(g.scope, workspace, ai, ledger, events, research, github, codemagic, browser, vault)
        .also { o -> o.bindRegistry({ models.models.value }, { models.providers.value }) }

    private val _device = MutableStateFlow<TelemetrySampler.Device?>(null)
    val device: StateFlow<TelemetrySampler.Device?> = _device.asStateFlow()
    private val _snapshot = MutableStateFlow<TelemetrySnapshot?>(null)
    val snapshot: StateFlow<TelemetrySnapshot?> = _snapshot.asStateFlow()
    private val _lastCrash = MutableStateFlow(CrashRecorder.last(g.app))
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()
    private val _diagRunning = MutableStateFlow(false)
    val diagRunning: StateFlow<Boolean> = _diagRunning.asStateFlow()

    fun start() {
        events.info("system", "Ilova ishga tushdi")
        if (_lastCrash.value != null) events.error("system", "Oldingi seansda crash qayd etilgan")
        g.scope.launch { g.lastError.filterNotNull().collect { events.error("system", it) } }
    }

    fun clearCrash() { CrashRecorder.clear(g.app); _lastCrash.value = null; events.info("system", "Crash yozuvi tozalandi") }

    /** Dashboard ko'rinib turganda ishlaydi: har [periodMs] da haqiqiy o'lchov. */
    suspend fun sampleLoop(periodMs: Long = 2_000) = withContext(Dispatchers.Default) {
        while (isActive) {
            runCatching { sampleOnce() }.onFailure { events.warn("telemetry", "O'lchov xatosi: ${it.message}") }
            delay(periodMs)
        }
    }

    fun sampleOnce(): TelemetrySnapshot {
        val d = sampler.sampleDevice()
        _device.value = d
        val now = System.currentTimeMillis()
        val hourAgo = now - 3_600_000
        val recent = events.recent.value.filter { it.time >= hourAgo }
        val provs = models.providers.value
        val mods = models.models.value
        val st = ai.stats.value
        val local = g.hub.activeLocal.value
        val localReady = local?.state?.value is EngineState.Ready
        val calls = st.values.sumOf { it.calls }
        val succ = st.values.filter { it.successes > 0 }
        val tasks = ledger.tasks.value
        val snap = TelemetrySnapshot(
            takenAt = now,
            totalRamMb = d.totalRamMb, availRamMb = d.availRamMb, lowMemory = d.lowMemory,
            appHeapUsedMb = d.heapUsedMb, appHeapMaxMb = d.heapMaxMb, freeStorageMb = d.freeStorageMb, appStorageMb = d.appStorageMb,
            thermalStatus = d.thermal, batteryPercent = d.battery, charging = d.charging, networkAvailable = d.network,
            processCpuPercent = d.cpuPercent, uptimeMs = d.uptimeMs, lastCrash = _lastCrash.value,
            errorsLastHour = recent.count { it.level == EventLevel.ERROR }, warningsLastHour = recent.count { it.level == EventLevel.WARN },
            providersTotal = provs.size,
            providersUsable = provs.count { it.enabled && (it.auth.name == "NONE" || it.keyCount > 0) },
            modelsTotal = mods.size, modelsEnabled = mods.count { it.enabled },
            aiCalls = calls, aiFailures = st.values.sumOf { it.failures }, aiFallbacks = ai.fallbacks.value,
            aiAvgLatencyMs = if (succ.isEmpty()) null else succ.sumOf { it.totalLatencyMs } / succ.sumOf { it.successes }.coerceAtLeast(1),
            modelsWithOpenCircuit = st.values.count { it.circuitOpenUntil > now },
            localModelReady = localReady, localModelName = (local?.state?.value as? EngineState.Ready)?.model,
            tasksTotal = tasks.count { it.status != TaskStatus.CANCELLED },
            tasksVerified = tasks.count { it.status == TaskStatus.VERIFIED },
            tasksFailed = tasks.count { it.status == TaskStatus.FAILED },
            tasksBlocked = tasks.count { it.status == TaskStatus.BLOCKED },
            tasksActive = tasks.count { !it.status.terminal && it.status != TaskStatus.PENDING && it.status != TaskStatus.BLOCKED },
            secretStoreOk = sampler.secretStoreOk(),
            keysStored = provs.sumOf { it.keyCount },
        )
        _snapshot.value = snap
        return snap
    }

    /**
     * O'z-o'zini tekshirish (Self-Diagnostics): har bir tekshiruv daftarga vazifa sifatida yoziladi va
     * faqat haqiqiy natija (dalil) bilan "Tasdiqlandi" bo'ladi.
     */
    fun runDiagnostics() {
        if (_diagRunning.value) return
        _diagRunning.value = true
        g.scope.launch {
            try {
                ledger.clear()
                val run = System.currentTimeMillis().toString(36)
                fun id(s: String) = "diag_${run}_$s"
                ledger.add(LedgerTask(id("keystore"), "Shifrlangan kalit ombori", weight = 1))
                ledger.add(LedgerTask(id("network"), "Internet aloqasi", weight = 1))
                ledger.add(LedgerTask(id("storage"), "Bo'sh xotira ≥ 1 GB", weight = 1))
                ledger.add(LedgerTask(id("local"), "Lokal model holati", weight = 1))
                val enabled = models.models.value.filter { it.enabled }
                enabled.forEach { m -> ledger.add(LedgerTask(id("m_${m.id}"), "Model javobi: ${m.displayName}", weight = 2, dependsOn = listOf(id("network")))) }
                events.info("diagnostics", "Tekshiruv boshlandi: ${ledger.tasks.value.size} vazifa")

                probeTask(id("keystore")) { if (sampler.secretStoreOk()) "AES-GCM shifrlash/ochish sinovi o'tdi" else null }
                probeTask(id("network")) { if (g.monitor.isNetworkAvailable()) "NET_CAPABILITY_VALIDATED mavjud" else null }
                probeTask(id("storage")) { sampleOnce().freeStorageMb?.takeIf { it >= 1024 }?.let { "$it MB bo'sh" } }
                val local = g.hub.activeLocal.value?.state?.value
                if (local is EngineState.Ready) ledger.transition(id("local"), TaskStatus.VERIFIED, evidence = "Tayyor: ${local.model}")
                else ledger.transition(id("local"), TaskStatus.BLOCKED, note = "Lokal model yuklanmagan (ixtiyoriy)")

                enabled.forEach { m ->
                    val tid = id("m_${m.id}")
                    val status = ledger.transition(tid, TaskStatus.EXECUTING)
                    if (status == TaskStatus.WAITING) { ledger.transition(tid, TaskStatus.BLOCKED, note = "Internet tekshiruvi o'tmagan"); return@forEach }
                    ai.test(m).onSuccess { r ->
                        ledger.transition(tid, TaskStatus.VERIFIED, evidence = "${r.latencyMs} ms, javob: «${r.text.trim().take(40)}»")
                    }.onFailure { e -> ledger.transition(tid, TaskStatus.FAILED, note = e.message?.take(200) ?: "xato") }
                }
                val p = ledger.progress()
                events.info("diagnostics", "Tekshiruv tugadi: ${p.percent ?: 0}% tasdiqlandi")
            } catch (e: LedgerException) {
                events.error("diagnostics", e.message ?: "daftar xatosi")
            } finally {
                _diagRunning.value = false
                sampleOnce()
            }
        }
    }

    private suspend fun probeTask(id: String, probe: suspend () -> String?) {
        ledger.transition(id, TaskStatus.EXECUTING)
        val evidence = runCatching { probe() }.getOrNull()
        if (evidence != null) ledger.transition(id, TaskStatus.VERIFIED, evidence = evidence)
        else { ledger.transition(id, TaskStatus.FAILED, note = "Tekshiruv o'tmadi"); events.warn("diagnostics", "${ledger.get(id)?.title}: o'tmadi") }
    }
}

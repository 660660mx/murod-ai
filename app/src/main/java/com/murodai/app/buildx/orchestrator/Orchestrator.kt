package com.murodai.app.buildx.orchestrator

import com.murodai.app.buildx.ai.FederatedClient
import com.murodai.app.buildx.ai.ModelRouter
import com.murodai.app.buildx.ai.TaskKind
import com.murodai.app.buildx.browser.AgentBrowser
import com.murodai.app.buildx.build.BuildKits
import com.murodai.app.buildx.build.CodemagicClient
import com.murodai.app.buildx.core.EventBus
import com.murodai.app.buildx.core.KeyVault
import com.murodai.app.buildx.core.LedgerTask
import com.murodai.app.buildx.core.TaskLedger
import com.murodai.app.buildx.core.TaskStatus
import com.murodai.app.buildx.github.GitHubClient
import com.murodai.app.buildx.github.RepoInfo
import com.murodai.app.buildx.project.LineDiff
import com.murodai.app.buildx.project.ProjectMeta
import com.murodai.app.buildx.project.Workspace
import com.murodai.app.buildx.web.ResearchEngine
import com.murodai.app.buildx.web.ResearchReport
import com.murodai.app.engine.Msg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Bajarish rejimlari (OMEGA 3.1). */
enum class ExecMode(val title: String, val hint: String) {
    INSTANT("Tezkor", "AI aniqlashtirishsiz, bitta o'tish"),
    PROFESSIONAL("Professional", "AI buyruqni aniqlashtiradi, statik tekshiruv + 1 marta o'z-o'zini tuzatish"),
    AUTONOMOUS("Avtonom", "Professional + mustaqil AI ko'rib chiqish, 2 marta tuzatish, build fayllarini qo'shish"),
    RESEARCH_FIRST("Avval tadqiqot", "Avval internetdan o'rganadi, keyin quradi"),
}

sealed interface RunResult {
    data class Project(val meta: ProjectMeta, val summary: String, val issues: List<String>, val diff: String = "") : RunResult
    data class Research(val report: ResearchReport) : RunResult
    data class Repos(val query: String, val repos: List<RepoInfo>) : RunResult
    data class Text(val title: String, val text: String) : RunResult
    data class Answers(val question: String, val answers: List<Pair<String, String>>, val synthesis: String?) : RunResult
    data class OpenBrowser(val url: String) : RunResult
    data class Build(val buildId: String, val note: String) : RunResult
}

data class RunLog(
    val id: Long,
    val command: String,
    val intent: Intent,
    val mode: ExecMode,
    val steps: List<String> = emptyList(),
    val result: RunResult? = null,
    val error: String? = null,
    val running: Boolean = true,
)

/**
 * Bosh orkestrator (OMEGA 3): buyruq (ovoz yoki matn) → tushunish → reja (vazifalar daftari) → bajarish → tekshirish → natija.
 * Har bosqich jurnalda, har natija dalil bilan. Xato bo'lsa sababi aniq ko'rsatiladi.
 */
class Orchestrator(
    private val scope: CoroutineScope,
    private val ws: Workspace,
    private val ai: FederatedClient,
    private val ledger: TaskLedger,
    private val events: EventBus,
    private val research: ResearchEngine,
    private val github: GitHubClient,
    private val codemagic: CodemagicClient,
    private val browser: AgentBrowser,
    private val vault: KeyVault,
) {
    private val _runs = MutableStateFlow<List<RunLog>>(emptyList())
    val runs: StateFlow<List<RunLog>> = _runs.asStateFlow()
    private val _activeProject = MutableStateFlow<String?>(null)
    val activeProject: StateFlow<String?> = _activeProject.asStateFlow()
    private var job: Job? = null
    private var seq = 0L

    fun setActiveProject(id: String?) { _activeProject.value = id }
    val busy get() = job?.isActive == true
    fun cancel() { job?.cancel(); _runs.value = _runs.value.map { if (it.running) it.copy(running = false, error = "Bekor qilindi") else it } }

    fun submit(command: String, mode: ExecMode, forced: Intent? = null) {
        if (command.isBlank() || busy) return
        val local = IntentRouter.parse(command).let { if (forced != null) it.copy(intent = forced, confidence = 1.0) else it }
        val id = ++seq
        _runs.value = listOf(RunLog(id, command, local.intent, mode)) + _runs.value.take(30)
        job = scope.launch {
            try {
                var cmd = local
                if (mode != ExecMode.INSTANT && local.confidence < 0.85 && hasAi()) {
                    step(id, "AI buyruqni aniqlashtirmoqda…")
                    cmd = runCatching { IntentJson.merge(local, ai.complete(TaskKind.STRUCTURED, listOf(Msg("system", Prompts.INTENT), Msg("user", command)), 300).text) }
                        .getOrDefault(local)
                    update(id) { it.copy(intent = cmd.intent) }
                }
                step(id, "Tushunildi: ${cmd.intent.title}" + (cmd.projectKind?.let { " · tur: $it" } ?: ""))
                events.info("orchestrator", "${cmd.intent.title}: ${command.take(80)}")
                val result = execute(id, cmd, mode)
                update(id) { it.copy(result = result, running = false) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                update(id) { it.copy(running = false, error = "Bekor qilindi") }
                throw e
            } catch (e: Exception) {
                events.error("orchestrator", e.message ?: "xato")
                update(id) { it.copy(running = false, error = e.message ?: e.toString()) }
            }
        }
    }

    private fun hasAi() = ai.decide(TaskKind.CHAT) != null

    private suspend fun execute(id: Long, c: ParsedCommand, mode: ExecMode): RunResult = when (c.intent) {
        Intent.CREATE_PROJECT -> create(id, c, mode)
        Intent.MODIFY_PROJECT -> _activeProject.value?.let { modify(id, it, c.text, mode) }
            ?: RunResult.Text("Faol loyiha yo'q", "O'zgartirish uchun avval «Loyihalar» bo'limida loyihani tanlang (yoki yangisini yaratishni so'rang).")
        Intent.RESEARCH -> RunResult.Research(research.research(c.query, onStep = { step(id, it) }))
        Intent.GITHUB_SEARCH -> {
            step(id, "GitHub'da qidirilmoqda: ${c.query}")
            RunResult.Repos(c.query, github.search(c.query))
        }
        Intent.GITHUB_IMPORT -> importGitHub(id, c)
        Intent.URL_IMPORT -> {
            val m = github.importUrl(c.url!!, NameKit.fromPrompt(c.url.substringAfterLast('/').substringBefore('.'))) { step(id, it) }
            _activeProject.value = m.id
            RunResult.Project(m, "Arxiv ko'chirildi: ${ws.files(m.id).size} fayl. Kod ishga tushirilmadi.", emptyList())
        }
        Intent.OPEN_URL -> RunResult.OpenBrowser(c.url!!)
        Intent.ASK_ALL -> askAll(id, c.query)
        Intent.BUILD -> build(id)
        Intent.CHAT -> {
            val r = ai.complete(TaskKind.CHAT, listOf(Msg("system", "Sen MUROD BUILD X yordamchisisan. O'zbek tilida aniq va foydali javob ber."), Msg("user", c.text)), 1500)
            RunResult.Text("Javob · ${r.model.displayName}", r.text)
        }
    }

    // ------------------------------------------------------------------ Loyiha yaratish

    private suspend fun create(id: Long, c: ParsedCommand, mode: ExecMode): RunResult {
        val kind = c.projectKind ?: "web"
        val run = "r$id"
        val tasks = listOf("plan" to "Talablar va reja", "code" to "Kod generatsiyasi", "check" to "Statik tekshiruv", "fix" to "O'z-o'zini tuzatish", "kit" to "Build fayllari")
        ledger.clear()
        tasks.forEachIndexed { i, (k, t) -> ledger.add(LedgerTask("$run-$k", t, weight = if (k == "code") 4 else 1, dependsOn = if (i == 0) emptyList() else listOf("$run-${tasks[i - 1].first}"))) }

        var extra = ""
        if (mode == ExecMode.RESEARCH_FIRST) {
            ledger.transition("$run-plan", TaskStatus.RESEARCHING)
            val rep = research.research("${c.text} — eng yaxshi amaliyotlar, dizayn va texnologiyalar", readTop = 3) { step(id, it) }
            extra = "\n\nTADQIQOT XULOSASI (foydalan):\n${rep.answer.take(4000)}"
        }
        ledger.transition("$run-plan", TaskStatus.VERIFIED, evidence = "Tur: $kind, rejim: ${mode.title}")
        ledger.transition("$run-code", TaskStatus.EXECUTING)
        step(id, "AI jamoasi kod yozmoqda (tur: $kind)…")
        val res = ai.complete(TaskKind.CODE, listOf(Msg("system", Prompts.create(kind)), Msg("user", c.text + extra)), 16_000)
        val bundle = BundleParser.parse(res.text)
        val name = bundle.name.ifBlank { NameKit.fromPrompt(c.text) }
        val meta0 = ws.create(name, kind, bundle.files, "prompt", bundle.summary)
        _activeProject.value = meta0.id
        ledger.transition("$run-code", TaskStatus.VERIFIED, evidence = "${bundle.files.size} fayl yozildi · ${res.model.displayName} · ${res.latencyMs} ms")
        step(id, "${bundle.files.size} fayl yozildi (${res.model.displayName})" + if (bundle.rejectedPaths.isNotEmpty()) " · ${bundle.rejectedPaths.size} xavfli yo'l rad etildi" else "")

        val issues = verifyAndHeal(id, meta0.id, kind, mode, run)
        // Build to'plami
        ledger.transition("$run-kit", TaskStatus.EXECUTING)
        val kit = addKits(meta0.id, kind, name)
        ledger.transition("$run-kit", TaskStatus.VERIFIED, evidence = kit.ifBlank { "kerak emas" })
        val reqs = bundle.requirements.map { r -> if (issues.isEmpty()) r else r.copy(evidence = "Statik tekshiruvda ${issues.size} ta muammo qoldi") }
        val meta = ws.saveMeta(ws.meta(meta0.id).copy(requirements = reqs))
        ws.checkpoint(meta.id, "AI yaratgan birinchi versiya")
        events.info("project", "Loyiha yaratildi: ${meta.name} (${ws.files(meta.id).size} fayl)", "projects")
        return RunResult.Project(meta, bundle.summary + (if (kit.isNotBlank()) "\n$kit" else ""), issues)
    }

    /** Statik tekshiruv → topilgan xatolarni AI'ga qaytarib tuzattirish → qayta tekshirish (OMEGA 18). */
    private suspend fun verifyAndHeal(id: Long, pid: String, kind: String, mode: ExecMode, run: String?): List<String> {
        run?.let { ledger.transition("$it-check", TaskStatus.EXECUTING) }
        var issues = StaticChecks.run(kind, ws.textFiles(pid, 400_000, 2_000_000))
        run?.let { ledger.transition("$it-check", TaskStatus.VERIFIED, evidence = if (issues.isEmpty()) "0 muammo" else "${issues.size} muammo topildi") }
        val rounds = when (mode) { ExecMode.INSTANT -> 0; ExecMode.AUTONOMOUS -> 2; else -> 1 }
        run?.let { ledger.transition("$it-fix", TaskStatus.EXECUTING) }
        var round = 0
        while (issues.isNotEmpty() && round < rounds) {
            round++
            step(id, "Tuzatish ${round}/$rounds: ${issues.size} muammo → AI'ga berildi")
            val ctx = ContextSelector.select(ws.textFiles(pid), issues.joinToString(" ") { it.file }, 50_000)
            val prompt = "Statik tekshiruv quyidagi muammolarni topdi, ularni tuzat:\n" + issues.joinToString("\n") { "- ${it.file}: ${it.message}" } +
                "\n\nFayllar:\n" + ContextSelector.render(ctx)
            val fix = runCatching { ai.complete(TaskKind.DEBUG, listOf(Msg("system", Prompts.modify(ws.files(pid).joinToString("\n") { it.path })), Msg("user", prompt)), 16_000) }
            val b = fix.getOrNull()?.let { runCatching { BundleParser.parse(it.text) }.getOrNull() } ?: break
            ws.checkpoint(pid, "Avto-tuzatishdan oldin #$round")
            b.files.forEach { (p, content) -> ws.write(pid, p, content) }
            issues = StaticChecks.run(kind, ws.textFiles(pid, 400_000, 2_000_000))
        }
        if (mode == ExecMode.AUTONOMOUS) review(id, pid)
        run?.let {
            if (issues.isEmpty()) ledger.transition("$it-fix", TaskStatus.VERIFIED, evidence = if (round == 0) "tuzatish kerak bo'lmadi" else "$round urinishda tuzatildi")
            else ledger.transition("$it-fix", TaskStatus.FAILED, note = issues.take(5).joinToString("; ") { i -> "${i.file}: ${i.message}" })
        }
        return issues.map { "${it.file}: ${it.message}" }
    }

    /** Mustaqil AI ko'rib chiqish: boshqa provayderdagi model (bir model o'zini tekshirmasin). */
    private suspend fun review(id: Long, pid: String) {
        val primary = ai.decide(TaskKind.CODE)?.model ?: return
        val reviewer = ModelRouter.reviewer(primary, aiModels(), aiProviders(), ai.stats.value, System.currentTimeMillis()) ?: return
        step(id, "Mustaqil ko'rib chiqish: ${reviewer.displayName}")
        val ctx = ContextSelector.render(ContextSelector.select(ws.textFiles(pid), "main app index", 40_000))
        val r = runCatching {
            ai.callModel(reviewer, listOf(Msg("system", "Sen qattiqqo'l kod-revyuchisan. Faqat jiddiy xatolar, xavfsizlik va ishlamay qoladigan joylarni sanab o't (o'zbekcha, ro'yxat). Hammasi yaxshi bo'lsa 'OK' de."), Msg("user", ctx)), 1200)
        }.getOrNull() ?: return
        ws.write(pid, "REVIEW.md", "# Mustaqil ko'rib chiqish (${reviewer.displayName})\n\n${r.text}\n")
        step(id, "Ko'rib chiqish REVIEW.md fayliga yozildi")
    }

    private var modelsProvider: (() -> List<com.murodai.app.buildx.ai.ModelProfile>)? = null
    private var providersProvider: (() -> List<com.murodai.app.buildx.ai.ProviderConfig>)? = null
    fun bindRegistry(models: () -> List<com.murodai.app.buildx.ai.ModelProfile>, providers: () -> List<com.murodai.app.buildx.ai.ProviderConfig>) {
        modelsProvider = models; providersProvider = providers
    }
    private fun aiModels() = modelsProvider?.invoke().orEmpty()
    private fun aiProviders() = providersProvider?.invoke().orEmpty()

    private fun addKits(pid: String, kind: String, name: String): String {
        val files = ws.files(pid).map { it.path }
        return when (kind) {
            "pwa", "web", "html-game" -> if ("index.html" in files && "manifest.webmanifest" !in files) {
                BuildKits.pwa(name, ws.read(pid, "index.html"), files).forEach { (p, c) -> ws.write(pid, p, c) }
                "PWA qo'shildi: iPhone/Android'da «Bosh ekranga qo'shish» bilan o'rnatiladi"
            } else ""
            "android" -> {
                val webDir = if (files.any { it.startsWith("www/") }) "www" else "."
                BuildKits.capacitor(name, pid, webDir).forEach { (p, c) -> if (p !in files || p == "codemagic.yaml") ws.write(pid, p, c) }
                "Capacitor + codemagic.yaml qo'shildi (branch: $pid)"
            }
            "flutter" -> { if ("codemagic.yaml" !in files) BuildKits.flutter(name, pid).forEach { (p, c) -> ws.write(pid, p, c) }; "Flutter codemagic.yaml (Android + iOS tekshiruv)" }
            "godot" -> { BuildKits.godot(name).forEach { (p, c) -> if (p !in files) ws.write(pid, p, c) }; "Godot: telefonda Godot muharriri orqali ochiladi" }
            else -> ""
        }
    }

    // ------------------------------------------------------------------ O'zgartirish

    suspend fun modify(id: Long, pid: String, request: String, mode: ExecMode): RunResult {
        val meta = ws.meta(pid)
        val all = ws.textFiles(pid, 200_000, 3_000_000)
        val ctx = ContextSelector.select(all, request, 70_000)
        step(id, "Kontekst: ${ctx.size}/${all.size} fayl tanlandi")
        val cp = ws.checkpoint(pid, "O'zgartirishdan oldin: ${request.take(60)}")
        val r = ai.complete(TaskKind.CODE, listOf(Msg("system", Prompts.modify(ws.files(pid).joinToString("\n") { it.path })),
            Msg("user", "VAZIFA: $request\n\nTEGISHLI FAYLLAR:\n${ContextSelector.render(ctx)}")), 16_000)
        val b = BundleParser.parse(r.text)
        val diffs = StringBuilder()
        b.files.forEach { (p, c) ->
            val old = all[p] ?: ""
            val st = LineDiff.stats(LineDiff.diff(old, c))
            diffs.append("${if (old.isEmpty()) "＋" else "✎"} $p  (+${st.added} −${st.removed})\n")
            ws.write(pid, p, c)
        }
        b.deletes.forEach { p -> if (ws.deleteFile(pid, p)) diffs.append("✕ $p\n") }
        step(id, "${b.files.size} fayl o'zgardi, ${b.deletes.size} o'chirildi (qaytarish uchun checkpoint: ${cp.id})")
        val issues = verifyAndHeal(id, pid, meta.type, mode, null)
        val m = ws.saveMeta(ws.meta(pid).copy(requirements = ws.meta(pid).requirements + b.requirements.filter { nr -> ws.meta(pid).requirements.none { it.id == nr.id } }))
        events.info("project", "${m.name}: ${b.files.size} fayl o'zgardi", "projects")
        return RunResult.Project(m, b.summary, issues, diffs.toString())
    }

    // ------------------------------------------------------------------ GitHub, AI'lar, build

    private suspend fun importGitHub(id: Long, c: ParsedCommand): RunResult {
        val ref = c.github!!
        val m = github.importRepo(ref) { step(id, it) }
        val merge = Regex("(?i)birlashtir|qo'sh|merge|объедин|добав").containsMatchIn(c.text)
        val target = _activeProject.value
        if (merge && target != null && target != m.id) {
            val rep = ws.merge(target, m.id, "vendor/${ref.repo}", overwrite = false)
            step(id, "Faol loyihaga birlashtirildi: +${rep.added.size} fayl, ${rep.conflicts.size} to'qnashuv")
            return RunResult.Project(ws.meta(target), "${ref.full} → vendor/${ref.repo} papkasiga qo'shildi", rep.conflicts.map { "To'qnashuv (o'zgartirilmadi): $it" })
        }
        _activeProject.value = m.id
        return RunResult.Project(m, "${ref.full} ko'chirildi: ${ws.files(m.id).size} fayl, tur: ${m.type}. Kod avtomatik ishga tushirilmadi.\n${m.description}", emptyList())
    }

    private suspend fun askAll(id: Long, q: String): RunResult = coroutineScope {
        val models = aiModels().filter { it.enabled }.take(6)
        if (models.isEmpty()) return@coroutineScope RunResult.Text("AI yo'q", "Model markazida kamida bitta model qo'shing.")
        step(id, "${models.size} ta AI'ga parallel so'rov yuborildi…")
        val answers = models.map { m ->
            async(Dispatchers.IO) {
                m.displayName to (withTimeoutOrNull(120_000) { runCatching { ai.callModel(m, listOf(Msg("user", q)), 1500).text }.getOrElse { "❌ ${it.message}" } } ?: "❌ vaqt tugadi")
            }
        }.awaitAll()
        val good = answers.filterNot { it.second.startsWith("❌") }
        val synthesis = if (good.size >= 2) {
            step(id, "Javoblar solishtirilmoqda…")
            runCatching {
                ai.complete(TaskKind.REVIEW, listOf(Msg("system", Prompts.SYNTHESIS),
                    Msg("user", "Savol: $q\n\n" + good.joinToString("\n\n") { "### ${it.first}\n${it.second.take(4000)}" })), 2000).text
            }.getOrNull()
        } else null
        RunResult.Answers(q, answers, synthesis)
    }

    private suspend fun build(id: Long): RunResult {
        val pid = _activeProject.value ?: return RunResult.Text("Loyiha tanlanmagan", "Avval loyihani tanlang yoki yarating.")
        val meta = ws.meta(pid)
        if (!codemagic.configured || !vault.has(KeyVault.Key.CODEMAGIC_APP)) return RunResult.Text("Codemagic sozlanmagan", "Build markazida Codemagic token va ilova ID'sini kiriting.")
        if (meta.remote.isBlank()) return RunResult.Text("Avval GitHub'ga yuklang", "Codemagic kodni GitHub'dan oladi. Loyihalar → «GitHub'ga yuklash», keyin qayta «build qil» deng.")
        val yaml = runCatching { ws.read(pid, "codemagic.yaml") }.getOrNull() ?: return RunResult.Text("codemagic.yaml yo'q", "Loyihada codemagic.yaml topilmadi.")
        val wf = NameKit.firstWorkflowId(yaml) ?: return RunResult.Text("Workflow topilmadi", "codemagic.yaml ichida workflows bo'limi yo'q.")
        val branch = meta.remote.substringAfter('@', "main")
        step(id, "Codemagic: $wf @ $branch boshlanmoqda…")
        val bid = codemagic.start(vault.get(KeyVault.Key.CODEMAGIC_APP)!!, wf, branch)
        return RunResult.Build(bid, "Build boshlandi. Holatini Build markazida kuzating (taxminan 10–20 daqiqa).")
    }

    private fun step(id: Long, s: String) = update(id) { it.copy(steps = it.steps + s) }
    private fun update(id: Long, f: (RunLog) -> RunLog) { _runs.value = _runs.value.map { if (it.id == id) f(it) else it } }
}

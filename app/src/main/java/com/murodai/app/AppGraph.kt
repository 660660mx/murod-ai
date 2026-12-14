package com.murodai.app

import android.app.Application
import com.murodai.app.agent.AgentProfileStore
import com.murodai.app.agent.AgentRunner
import com.murodai.app.agent.BuiltinTools
import com.murodai.app.core.AppSettings
import com.murodai.app.core.DeviceMonitor
import com.murodai.app.core.SecretStore
import com.murodai.app.core.SettingsRepository
import com.murodai.app.data.ChatRepository
import com.murodai.app.engine.EngineHub
import com.murodai.app.engine.ModelLibrary
import com.murodai.app.engine.ProviderStore
import com.murodai.app.knowledge.KnowledgeDb
import com.murodai.app.knowledge.Learner
import com.murodai.app.knowledge.WebAccess
import com.murodai.app.lab.LabProjectStore
import com.murodai.app.tutor.TutorStore
import com.murodai.app.ui.ChatController
import com.murodai.app.ui.TutorController
import com.murodai.app.vision.VisionAnalyzer
import com.murodai.app.voice.SpeechInput
import com.murodai.app.voice.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** AI ekranida ko'rsatilgan bitta "fikr" (HTML/SVG/animatsiya). */
data class ScreenItem(val id: Long, val title: String, val html: String)

/** Ilovaning barcha qismlari bitta joyda (qo'lda DI). Har bir modul alohida almashtiriladi. */
class AppGraph(val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepo = SettingsRepository(app)
    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())
    fun updateSettings(f: (AppSettings) -> AppSettings) { scope.launch { settingsRepo.save(f(settings.value)) } }

    val secrets = SecretStore(app)
    val monitor = DeviceMonitor(app)
    val library = ModelLibrary(app)
    val providers = ProviderStore(app, secrets)
    val hub = EngineHub(app, library, providers, monitor)

    val db = KnowledgeDb(app)
    val web = WebAccess()
    val learner = Learner(db, web)

    val chats = ChatRepository(app.filesDir)
    val lab = LabProjectStore(app.filesDir)
    val tutor = TutorStore(app.filesDir)
    val speaker by lazy { Speaker(app) }
    val speech by lazy { SpeechInput(app) }
    val vision by lazy { VisionAnalyzer() }

    val agents = AgentProfileStore(app)
    val tools = BuiltinTools(web, db, learner, hub, agents) { settings.value }
    val agent = AgentRunner(hub, db, tools)
    val chat by lazy { ChatController(this) }

    /** MUROD BUILD ULTIMATE X yadrosi: hodisalar, vazifalar daftari, model federatsiyasi, telemetriya. */
    val buildx by lazy { com.murodai.app.buildx.BuildXGraph(this) }
    val tutorChat by lazy { TutorController(this) }

    /** Model yuklab olish/import holati (ekrandan chiqilganda ham davom etadi). */
    val modelTask = MutableStateFlow<String?>(null)
    private val _libraryVersion = MutableStateFlow(0)
    val libraryVersion: StateFlow<Int> = _libraryVersion.asStateFlow()
    fun libraryChanged() { _libraryVersion.value++ }

    fun installModel(label: String, op: suspend ((Float) -> Unit) -> Result<com.murodai.app.engine.InstalledModel>) {
        if (modelTask.value != null) return
        scope.launch {
            modelTask.value = "$label: 0%"
            val r = op { p -> modelTask.value = "$label: ${(p * 100).toInt()}%" }
            modelTask.value = null
            libraryChanged()
            r.onSuccess { m -> loadModel(m) }.onFailure { lastError.value = "O'rnatilmadi: ${it.message}" }
        }
    }

    val lastError = MutableStateFlow<String?>(null)

    fun loadModel(m: com.murodai.app.engine.InstalledModel) {
        scope.launch {
            val err = hub.loadModel(m, settings.value.preferGpu)
            if (err == null) settingsRepo.save(settings.value.copy(activeModel = m.fileName)) else lastError.value = err
        }
    }

    // --- Ekranlar o'rtasidagi umumiy kanallar ---
    private val _screens = MutableStateFlow<List<ScreenItem>>(emptyList())
    val screens: StateFlow<List<ScreenItem>> = _screens.asStateFlow()
    fun showOnScreen(html: String, title: String = "AI fikri") {
        _screens.value = (listOf(ScreenItem(System.nanoTime(), title, html)) + _screens.value).take(30)
    }

    private val _browserUrl = MutableStateFlow("https://duckduckgo.com/")
    val browserUrl: StateFlow<String> = _browserUrl.asStateFlow()
    fun openInBrowser(url: String) { _browserUrl.value = url }

    private val _nav = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val nav: SharedFlow<String> = _nav.asSharedFlow()
    fun navigate(route: String) { _nav.tryEmit(route) }

    fun start() {
        buildx.start()
        library.cleanup()
        scope.launch {
            val s = settingsRepo.settings.first()
            library.find(s.activeModel)?.let { hub.loadModel(it, s.preferGpu) }
            seedOnce()
        }
        scope.launch {
            settings.drop(1).map { it.autoLearn }.distinctUntilChanged().collect { Learner.schedule(app, it) }
        }
    }

    private suspend fun seedOnce() {
        val prefs = app.getSharedPreferences("murod_seed", 0)
        if (prefs.getBoolean("seeded_v1", false)) return
        DefaultFeeds.forEach { (url, title) -> db.addFeed(url, title) }
        prefs.edit().putBoolean("seeded_v1", true).apply()
        Learner.schedule(app, settingsRepo.settings.first().autoLearn)
    }

    companion object {
        val DefaultFeeds = listOf(
            "https://feeds.bbci.co.uk/news/world/rss.xml" to "BBC World",
            "https://feeds.bbci.co.uk/news/technology/rss.xml" to "BBC Technology",
            "https://news.google.com/rss?hl=uz&gl=UZ&ceid=UZ:uz" to "Google News (O'zbekiston)",
        )
    }
}

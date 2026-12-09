package com.murodai.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.murodai.app.AppContainer
import com.murodai.app.MurodAiApplication
import com.murodai.app.ai.model.InstalledModel
import com.murodai.app.ai.orchestrator.RouteDecision
import com.murodai.app.ai.provider.ChatTurn
import com.murodai.app.ai.runtime.BackendPreference
import com.murodai.app.ai.runtime.GenerationStats
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.core.security.SecretStore
import com.murodai.app.core.settings.AppSettings
import com.murodai.app.core.system.DeviceSnapshot
import com.murodai.app.data.ChatMessage
import com.murodai.app.data.ChatRepository
import com.murodai.app.data.Conversation
import com.murodai.app.memory.MemoryItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportState(val active: Boolean = false, val progress: Float = 0f, val message: String? = null)

class MainViewModel(val container: AppContainer) : ViewModel() {
    private val c = container

    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    // ---------- Suhbatlar ----------
    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()
    private val _currentId = MutableStateFlow(System.currentTimeMillis())
    val currentId: StateFlow<Long> = _currentId.asStateFlow()
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()
    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    // ---------- Modellar ----------
    private val _models = MutableStateFlow<List<InstalledModel>>(emptyList())
    val models: StateFlow<List<InstalledModel>> = _models.asStateFlow()
    private val _import = MutableStateFlow(ImportState())
    val importState: StateFlow<ImportState> = _import.asStateFlow()

    private val _device = MutableStateFlow(c.deviceMonitor.snapshot())
    val device: StateFlow<DeviceSnapshot> = _device.asStateFlow()
    private val _apiKeySet = MutableStateFlow(c.secrets.get(SecretStore.PROVIDER_API_KEY) != null)
    val apiKeySet: StateFlow<Boolean> = _apiKeySet.asStateFlow()

    val memoryItems: StateFlow<List<MemoryItem>> = c.memory.items
    val localAvailable: Boolean = c.localRuntime != null
    val runtimeState: StateFlow<RuntimeState> = c.localRuntime?.state ?: MutableStateFlow<RuntimeState>(RuntimeState.NotAvailable)
    val lastStats: StateFlow<GenerationStats?> = c.localRuntime?.lastStats ?: MutableStateFlow<GenerationStats?>(null)

    private var generationJob: Job? = null
    private var nextId = System.currentTimeMillis()

    init {
        refreshModels()
        viewModelScope.launch {
            c.memory.load()
            val list = c.chats.list()
            _conversations.value = list
            list.firstOrNull()?.let { openConversation(it) }
            val s = c.settings.settings.first()
            val model = c.modelManager.find(s.activeModel)
            val runtime = c.localRuntime
            if (model != null && model.runtimeId == "litert_lm" && runtime != null) runtime.load(model.path, s.backend)
        }
    }

    fun openConversation(conv: Conversation) {
        stop()
        _currentId.value = conv.id
        _messages.value = conv.messages
    }

    fun newChat() {
        stop()
        _currentId.value = System.currentTimeMillis()
        _messages.value = emptyList()
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            c.chats.delete(id)
            _conversations.value = c.chats.list()
            if (id == _currentId.value) newChat()
        }
    }

    fun dismissNotice() { _notice.value = null }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _generating.value) return
        val history = _messages.value.filter { !it.isError && it.text.isNotBlank() }.map { ChatTurn(it.role, it.text) }
        val userMsg = ChatMessage(nextId++, "user", trimmed)
        val assistantId = nextId++
        _messages.update { it + userMsg + ChatMessage(assistantId, "assistant", "", "…") }
        _generating.value = true
        generationJob = viewModelScope.launch {
            val sb = StringBuilder()
            try {
                c.memory.learnFrom(trimmed)?.let { _notice.value = "Xotiraga saqlandi: $it" }
                val response = c.ai.chat(trimmed, history)
                val s = settings.value
                val source = when (response.route) {
                    RouteDecision.Local -> "Lokal · ${(runtimeState.value as? RuntimeState.Ready)?.modelName.orEmpty()}"
                    RouteDecision.Online -> "Onlayn · ${s.providerModel}"
                    is RouteDecision.Unavailable -> "Tizim"
                }
                val unavailable = response.route is RouteDecision.Unavailable
                setAssistant(assistantId) { it.copy(source = source, isError = unavailable) }
                response.stream.collect { chunk ->
                    sb.append(chunk)
                    val current = sb.toString()
                    setAssistant(assistantId) { it.copy(text = current) }
                }
            } catch (e: CancellationException) {
                setAssistant(assistantId) { it.copy(text = sb.toString() + " [to'xtatildi]") }
                throw e
            } catch (t: Throwable) {
                val err = "Xato: ${t.message ?: t.javaClass.simpleName}"
                setAssistant(assistantId) { it.copy(text = (sb.toString() + "\n" + err).trim(), isError = true) }
            } finally {
                _generating.value = false
                persistCurrent()
            }
        }
    }

    /** Boshqa bo'limlardan (OCR, Lab) matnni chatga yuborish. */
    fun sendFromElsewhere(text: String) {
        newChat()
        send(text)
    }

    private fun setAssistant(id: Long, f: (ChatMessage) -> ChatMessage) {
        _messages.update { list -> list.map { m -> if (m.id == id) f(m) else m } }
    }

    private suspend fun persistCurrent() {
        val msgs = _messages.value
        if (msgs.isEmpty()) return
        val id = _currentId.value
        val existing = _conversations.value.firstOrNull { it.id == id }
        val title = existing?.title ?: ChatRepository.titleFrom(msgs.first { it.role == "user" }.text)
        c.chats.save(Conversation(id, title, System.currentTimeMillis(), msgs))
        _conversations.value = c.chats.list()
    }

    fun stop() { generationJob?.cancel() }

    // ---------- Xotira ----------
    fun addMemory(text: String) { viewModelScope.launch { c.memory.add(text) } }
    fun editMemory(id: Long, text: String) { viewModelScope.launch { c.memory.edit(id, text) } }
    fun deleteMemory(id: Long) { viewModelScope.launch { c.memory.delete(id) } }
    fun clearMemory() { viewModelScope.launch { c.memory.clear() } }

    // ---------- Modellar ----------
    fun refreshModels() { _models.value = c.modelManager.list() }

    fun importModel(uri: Uri) {
        if (_import.value.active) return
        _import.value = ImportState(active = true)
        viewModelScope.launch {
            val result = c.modelManager.import(uri) { p -> _import.value = ImportState(true, p) }
            _import.value = ImportState(false, 1f, result.fold({ "O'rnatildi: ${it.fileName}" }, { "Xato: ${it.message}" }))
            refreshModels()
        }
    }

    fun activateModel(model: InstalledModel) {
        val runtime = c.localRuntime ?: return
        viewModelScope.launch {
            c.settings.setActiveModel(model.fileName)
            runtime.load(model.path, settings.value.backend)
        }
    }

    fun unloadModel() {
        viewModelScope.launch {
            c.localRuntime?.unload()
            c.settings.setActiveModel(null)
        }
    }

    fun deleteModel(model: InstalledModel) {
        viewModelScope.launch {
            if (settings.value.activeModel == model.fileName) {
                c.localRuntime?.unload()
                c.settings.setActiveModel(null)
            }
            c.modelManager.delete(model)
            refreshModels()
        }
    }

    fun setBackend(b: BackendPreference) { viewModelScope.launch { c.settings.setBackend(b) } }

    // ---------- Sozlamalar ----------
    fun setOfflineOnly(v: Boolean) { viewModelScope.launch { c.settings.setOfflineOnly(v) } }
    fun setPreferOnline(v: Boolean) { viewModelScope.launch { c.settings.setPreferOnline(v) } }
    fun setTheme(dark: Boolean?) { viewModelScope.launch { c.settings.setTheme(dark) } }
    fun saveSystemPrompt(v: String) { viewModelScope.launch { c.settings.setSystemPrompt(v) } }

    fun saveProvider(baseUrl: String, model: String, apiKey: String?) {
        viewModelScope.launch {
            c.settings.setProvider(baseUrl, model)
            if (!apiKey.isNullOrBlank()) {
                c.secrets.put(SecretStore.PROVIDER_API_KEY, apiKey.trim())
                _apiKeySet.value = true
            }
        }
    }

    fun removeApiKey() {
        c.secrets.remove(SecretStore.PROVIDER_API_KEY)
        _apiKeySet.value = false
    }

    fun refreshDevice() { _device.value = c.deviceMonitor.snapshot() }

    override fun onCleared() {
        super.onCleared()
        runCatching { c.speech.stop() }
        runCatching { c.speaker.stop() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MurodAiApplication
                MainViewModel(app.container)
            }
        }
    }
}

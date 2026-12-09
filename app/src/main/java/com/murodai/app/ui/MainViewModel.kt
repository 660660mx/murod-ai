package com.murodai.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.murodai.app.AppContainer
import com.murodai.app.MurodAiApplication
import com.murodai.app.ai.model.InstalledModel
import com.murodai.app.ai.orchestrator.RouteDecision
import com.murodai.app.ai.provider.ChatTurn
import com.murodai.app.ai.provider.ProviderConfig
import com.murodai.app.ai.runtime.BackendPreference
import com.murodai.app.ai.runtime.GenerationStats
import com.murodai.app.ai.runtime.RuntimeState
import com.murodai.app.core.security.SecretStore
import com.murodai.app.core.settings.AppSettings
import com.murodai.app.core.system.DeviceSnapshot
import com.murodai.app.data.ChatMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

data class ImportState(val active: Boolean = false, val progress: Float = 0f, val message: String? = null)

class MainViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()

    private val _models = MutableStateFlow<List<InstalledModel>>(emptyList())
    val models: StateFlow<List<InstalledModel>> = _models.asStateFlow()

    private val _import = MutableStateFlow(ImportState())
    val importState: StateFlow<ImportState> = _import.asStateFlow()

    private val _device = MutableStateFlow(c.deviceMonitor.snapshot())
    val device: StateFlow<DeviceSnapshot> = _device.asStateFlow()

    private val _apiKeySet = MutableStateFlow(c.secrets.get(SecretStore.PROVIDER_API_KEY) != null)
    val apiKeySet: StateFlow<Boolean> = _apiKeySet.asStateFlow()

    val localAvailable: Boolean = c.localRuntime != null
    val runtimeState: StateFlow<RuntimeState> = c.localRuntime?.state ?: MutableStateFlow<RuntimeState>(RuntimeState.NotAvailable)
    val lastStats: StateFlow<GenerationStats?> = c.localRuntime?.lastStats ?: MutableStateFlow<GenerationStats?>(null)

    private var generationJob: Job? = null
    private var nextId = System.currentTimeMillis()

    init {
        refreshModels()
        viewModelScope.launch {
            _messages.value = c.history.load()
            val s = c.settings.settings.first()
            val model = c.modelManager.find(s.activeModel)
            if (model != null && model.runtimeId == "litert_lm" && c.localRuntime != null) {
                c.localRuntime.load(model.path, s.backend)
            }
        }
    }

    // ---------- Chat ----------
    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _generating.value) return
        val history = _messages.value.filter { !it.isError }.map { ChatTurn(it.role, it.text) }
        val userMsg = ChatMessage(nextId++, "user", trimmed)
        val s = settings.value
        val config = ProviderConfig(s.providerBaseUrl, s.providerModel, c.secrets.get(SecretStore.PROVIDER_API_KEY).orEmpty())
        val response = c.orchestrator.handle(trimmed, history, s.systemPrompt, s.offlineOnly, s.preferOnline, config)
        val source = when (response.route) {
            RouteDecision.Local -> "Lokal · ${(runtimeState.value as? RuntimeState.Ready)?.modelName ?: ""}"
            RouteDecision.Online -> "Onlayn · ${s.providerModel}"
            is RouteDecision.Unavailable -> "Tizim"
        }
        val assistantId = nextId++
        _messages.update {
            it + userMsg + ChatMessage(assistantId, "assistant", "", source, isError = response.route is RouteDecision.Unavailable)
        }
        _generating.value = true
        generationJob = viewModelScope.launch {
            val sb = StringBuilder()
            try {
                response.stream.collect { chunk ->
                    sb.append(chunk)
                    val current = sb.toString()
                    _messages.update { list -> list.map { m -> if (m.id == assistantId) m.copy(text = current) else m } }
                }
            } catch (e: CancellationException) {
                sb.append(" [to'xtatildi]")
                _messages.update { list -> list.map { m -> if (m.id == assistantId) m.copy(text = sb.toString()) else m } }
                throw e
            } catch (t: Throwable) {
                val err = "Xato: ${t.message ?: t.javaClass.simpleName}"
                _messages.update { list ->
                    list.map { m -> if (m.id == assistantId) m.copy(text = (sb.toString() + "\n" + err).trim(), isError = true) else m }
                }
            } finally {
                _generating.value = false
                c.history.save(_messages.value)
            }
        }
    }

    fun stop() { generationJob?.cancel() }

    fun newChat() {
        stop()
        _messages.value = emptyList()
        viewModelScope.launch {
            c.history.clear()
            c.localRuntime?.resetContext()
        }
    }

    // ---------- Models ----------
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

    // ---------- Settings ----------
    fun setOfflineOnly(v: Boolean) { viewModelScope.launch { c.settings.setOfflineOnly(v) } }
    fun setPreferOnline(v: Boolean) { viewModelScope.launch { c.settings.setPreferOnline(v) } }
    fun setTheme(dark: Boolean?) { viewModelScope.launch { c.settings.setTheme(dark) } }
    fun saveSystemPrompt(v: String) { viewModelScope.launch { c.settings.setSystemPrompt(v) } }

    fun saveProvider(baseUrl: String, model: String, apiKey: String?) {
        viewModelScope.launch {
            c.settings.setProvider(baseUrl, model)
            if (apiKey != null && apiKey.isNotBlank()) {
                c.secrets.put(SecretStore.PROVIDER_API_KEY, apiKey.trim())
                _apiKeySet.value = true
            }
        }
    }

    fun removeApiKey() {
        c.secrets.remove(SecretStore.PROVIDER_API_KEY)
        _apiKeySet.value = false
    }

    // ---------- System ----------
    fun refreshDevice() { _device.value = c.deviceMonitor.snapshot() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MurodAiApplication
                MainViewModel(app.container)
            }
        }
    }
}

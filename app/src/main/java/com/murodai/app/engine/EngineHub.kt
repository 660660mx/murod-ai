package com.murodai.app.engine

import android.content.Context
import com.murodai.app.core.AppSettings
import com.murodai.app.core.DeviceMonitor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface Route {
    data class Use(val engine: LlmEngine) : Route
    data class None(val reason: String) : Route
}

/** Marshrutlash qoidalari — sof funksiya (unit-test). */
object RoutingRules {
    data class Input(val localReady: Boolean, val onlineCount: Int, val network: Boolean, val offlineOnly: Boolean, val preferLocal: Boolean)
    enum class Choice { LOCAL, ONLINE, NONE }

    fun choose(i: Input): Choice {
        val online = !i.offlineOnly && i.network && i.onlineCount > 0
        return when {
            i.localReady && (i.preferLocal || !online) -> Choice.LOCAL
            online -> Choice.ONLINE
            i.localReady -> Choice.LOCAL
            else -> Choice.NONE
        }
    }
}

/**
 * Barcha dvigatellar markazi: lokal (GGUF, LiteRT-LM) va onlayn hisoblar.
 * Yangi dvigatel turi qo'shish = LocalEngine'ni amalga oshirish va bu yerga ro'yxatdan o'tkazish.
 */
class EngineHub(context: Context, private val library: ModelLibrary, private val providers: ProviderStore, private val monitor: DeviceMonitor) {
    val localEngines: List<LocalEngine> = listOfNotNull(LlamaFactory.create(context), LiteRtFactory.create(context))
    private val _activeLocal = MutableStateFlow<LocalEngine?>(null)
    val activeLocal: StateFlow<LocalEngine?> = _activeLocal.asStateFlow()

    fun engineFor(format: ModelFormat): LocalEngine? = localEngines.firstOrNull { it.format == format }

    suspend fun loadModel(model: InstalledModel, preferGpu: Boolean): String? {
        val engine = engineFor(model.format) ?: return "Bu build'da ${model.format.title} dvigateli yo'q"
        _activeLocal.value?.takeIf { it !== engine }?.unload()
        _activeLocal.value = engine
        engine.load(model.path, preferGpu)
        return (engine.state.value as? EngineState.Failed)?.message
    }

    suspend fun unloadAll() {
        localEngines.forEach { it.unload() }
        _activeLocal.value = null
    }

    fun remoteEngines(): List<RemoteEngine> = providers.accounts.value.filter { it.enabled && it.keyCount > 0 }
        .map { acc -> RemoteEngine(acc, { providers.keys(acc.id) }) }

    fun remote(idOrName: String?): RemoteEngine? {
        val all = remoteEngines()
        if (idOrName.isNullOrBlank()) return null
        return all.firstOrNull { it.account.id == idOrName } ?: all.firstOrNull { it.account.name.contains(idOrName, ignoreCase = true) }
    }

    fun route(s: AppSettings): Route {
        val local = _activeLocal.value?.takeIf { it.state.value is EngineState.Ready }
        val remotes = remoteEngines()
        val choice = RoutingRules.choose(RoutingRules.Input(local != null, remotes.size, monitor.isNetworkAvailable(), s.offlineOnly, s.preferLocal))
        return when (choice) {
            RoutingRules.Choice.LOCAL -> Route.Use(local!!)
            RoutingRules.Choice.ONLINE -> Route.Use(remotes.firstOrNull { it.account.id == s.defaultProvider } ?: remotes.first())
            RoutingRules.Choice.NONE -> Route.None(
                when {
                    s.offlineOnly -> "Faqat-offlayn rejim yoqilgan, lekin lokal model yuklanmagan. \"AI'lar\" bo'limida model yuklang."
                    remotes.isEmpty() -> "Hech qanday AI tayyor emas: lokal model yuklang yoki onlayn AI hisobini qo'shing (\"AI'lar\" bo'limi)."
                    else -> "Internet yo'q va lokal model yuklanmagan."
                }
            )
        }
    }
}

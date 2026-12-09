package com.murodai.app.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "murod_settings_v1")

data class AppSettings(
    val offlineOnly: Boolean = false,
    val preferLocal: Boolean = true,
    val activeModel: String? = null,
    val preferGpu: Boolean = true,
    val defaultProvider: String? = null,
    val persona: String = DEFAULT_PERSONA,
    val darkTheme: Boolean? = null,
    val autoLearn: Boolean = true,
    val learnFromSearch: Boolean = true,
    val agentMaxSteps: Int = 6,
    val userName: String = "",
) {
    companion object {
        const val DEFAULT_PERSONA = "Sen Murod AI — mustaqil, aqlli va halol AI agentsan. Foydalanuvchiga uning tilida aniq, " +
            "foydali javob ber. Bilmasang — asboblar bilan izla yoki bilmasligingni ochiq ayt. Hech qachon ma'lumot to'qima."
    }
}

class SettingsRepository(private val context: Context) {
    private object K {
        val offlineOnly = booleanPreferencesKey("offline_only")
        val preferLocal = booleanPreferencesKey("prefer_local")
        val activeModel = stringPreferencesKey("active_model")
        val preferGpu = booleanPreferencesKey("prefer_gpu")
        val defaultProvider = stringPreferencesKey("default_provider")
        val persona = stringPreferencesKey("persona")
        val theme = stringPreferencesKey("theme")
        val autoLearn = booleanPreferencesKey("auto_learn")
        val learnFromSearch = booleanPreferencesKey("learn_from_search")
        val maxSteps = intPreferencesKey("agent_max_steps")
        val userName = stringPreferencesKey("user_name")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            offlineOnly = p[K.offlineOnly] ?: false,
            preferLocal = p[K.preferLocal] ?: true,
            activeModel = p[K.activeModel],
            preferGpu = p[K.preferGpu] ?: true,
            defaultProvider = p[K.defaultProvider],
            persona = p[K.persona] ?: AppSettings.DEFAULT_PERSONA,
            darkTheme = when (p[K.theme]) { "dark" -> true; "light" -> false; else -> null },
            autoLearn = p[K.autoLearn] ?: true,
            learnFromSearch = p[K.learnFromSearch] ?: true,
            agentMaxSteps = p[K.maxSteps] ?: 6,
            userName = p[K.userName] ?: "",
        )
    }

    suspend fun save(n: AppSettings) {
        context.dataStore.edit { p ->
            p[K.offlineOnly] = n.offlineOnly
            p[K.preferLocal] = n.preferLocal
            if (n.activeModel == null) p.remove(K.activeModel) else p[K.activeModel] = n.activeModel
            p[K.preferGpu] = n.preferGpu
            if (n.defaultProvider == null) p.remove(K.defaultProvider) else p[K.defaultProvider] = n.defaultProvider
            p[K.persona] = n.persona
            p[K.theme] = when (n.darkTheme) { true -> "dark"; false -> "light"; null -> "system" }
            p[K.autoLearn] = n.autoLearn
            p[K.learnFromSearch] = n.learnFromSearch
            p[K.maxSteps] = n.agentMaxSteps
            p[K.userName] = n.userName
        }
    }
}

package com.murodai.app.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.murodai.app.ai.runtime.BackendPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "murod_settings")

data class AppSettings(
    val offlineOnly: Boolean = false,
    val preferOnline: Boolean = false,
    val providerBaseUrl: String = "https://api.openai.com/v1",
    val providerModel: String = "",
    val activeModel: String? = null,
    val backend: BackendPreference = BackendPreference.GPU,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val darkTheme: Boolean? = null,
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT = "Sen Murod AI — foydali, aniq va halol yordamchisan. Bilmasang, bilmasligingni ayt."
    }
}

class SettingsRepository(private val context: Context) {
    private object K {
        val offlineOnly = booleanPreferencesKey("offline_only")
        val preferOnline = booleanPreferencesKey("prefer_online")
        val baseUrl = stringPreferencesKey("provider_base_url")
        val model = stringPreferencesKey("provider_model")
        val activeModel = stringPreferencesKey("active_model")
        val backend = stringPreferencesKey("backend")
        val systemPrompt = stringPreferencesKey("system_prompt")
        val theme = stringPreferencesKey("theme")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            offlineOnly = p[K.offlineOnly] ?: false,
            preferOnline = p[K.preferOnline] ?: false,
            providerBaseUrl = p[K.baseUrl] ?: "https://api.openai.com/v1",
            providerModel = p[K.model] ?: "",
            activeModel = p[K.activeModel],
            backend = p[K.backend]?.let { runCatching { BackendPreference.valueOf(it) }.getOrNull() } ?: BackendPreference.GPU,
            systemPrompt = p[K.systemPrompt] ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
            darkTheme = when (p[K.theme]) { "dark" -> true; "light" -> false; else -> null },
        )
    }

    suspend fun setOfflineOnly(v: Boolean) = context.dataStore.edit { it[K.offlineOnly] = v }
    suspend fun setPreferOnline(v: Boolean) = context.dataStore.edit { it[K.preferOnline] = v }
    suspend fun setProvider(baseUrl: String, model: String) = context.dataStore.edit {
        it[K.baseUrl] = baseUrl.trim(); it[K.model] = model.trim()
    }
    suspend fun setActiveModel(name: String?) = context.dataStore.edit {
        if (name == null) {
            it.remove(K.activeModel)
        } else {
            it[K.activeModel] = name
        }
    }
    suspend fun setBackend(b: BackendPreference) = context.dataStore.edit { it[K.backend] = b.name }
    suspend fun setSystemPrompt(v: String) = context.dataStore.edit { it[K.systemPrompt] = v }
    suspend fun setTheme(dark: Boolean?) = context.dataStore.edit {
        it[K.theme] = when (dark) { true -> "dark"; false -> "light"; null -> "system" }
    }
}

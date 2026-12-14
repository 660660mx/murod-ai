package com.murodai.app.buildx.ai

import android.content.Context
import com.murodai.app.core.SecretStore
import com.murodai.app.engine.ProviderStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** Tayyor shablonlar: foydalanuvchi faqat kalit va model nomini kiritadi. Hammasi tahrirlanadi — hech biri "yagona" emas. */
data class ProviderTemplate(val name: String, val config: ProviderConfig, val exampleModel: String, val caps: Set<Capability>)

val ProviderTemplates: List<ProviderTemplate> = run {
    fun p(name: String, url: String, proto: ApiProtocol, auth: AuthType = AuthType.BEARER, authName: String = "") =
        ProviderConfig(id = "", name = name, baseUrl = url, protocol = proto, auth = auth, authName = authName)
    val code = setOf(Capability.TEXT, Capability.CODE, Capability.REASONING, Capability.STRUCTURED, Capability.TOOLS)
    listOf(
        ProviderTemplate("OpenAI", p("OpenAI", "https://api.openai.com/v1", ApiProtocol.OPENAI_CHAT), "gpt-4o-mini", code + Capability.VISION),
        ProviderTemplate("Anthropic Claude", p("Anthropic", "https://api.anthropic.com/v1", ApiProtocol.ANTHROPIC_MESSAGES, AuthType.HEADER, "x-api-key"), "claude-sonnet-4-5", code + Capability.VISION + Capability.LONG_CONTEXT),
        ProviderTemplate("Google Gemini", p("Gemini", "https://generativelanguage.googleapis.com/v1beta", ApiProtocol.GEMINI_GENERATE, AuthType.HEADER, "x-goog-api-key"), "gemini-2.5-flash", code + Capability.VISION + Capability.LONG_CONTEXT),
        ProviderTemplate("OpenRouter", p("OpenRouter", "https://openrouter.ai/api/v1", ApiProtocol.OPENAI_CHAT), "openrouter/auto", code),
        ProviderTemplate("Groq", p("Groq", "https://api.groq.com/openai/v1", ApiProtocol.OPENAI_CHAT), "llama-3.3-70b-versatile", setOf(Capability.TEXT, Capability.CODE)),
        ProviderTemplate("DeepSeek", p("DeepSeek", "https://api.deepseek.com/v1", ApiProtocol.OPENAI_CHAT), "deepseek-chat", code),
        ProviderTemplate("Mistral", p("Mistral", "https://api.mistral.ai/v1", ApiProtocol.OPENAI_CHAT), "mistral-small-latest", setOf(Capability.TEXT, Capability.CODE)),
        ProviderTemplate("Hugging Face (router)", p("HuggingFace", "https://router.huggingface.co/v1", ApiProtocol.OPENAI_CHAT), "meta-llama/Llama-3.3-70B-Instruct", setOf(Capability.TEXT, Capability.CODE)),
        ProviderTemplate("Ollama (shu telefonda, Termux)", p("Ollama", "http://127.0.0.1:11434/v1", ApiProtocol.OPENAI_CHAT, AuthType.NONE), "qwen2.5-coder:7b", setOf(Capability.TEXT, Capability.CODE)),
        ProviderTemplate("llama.cpp / vLLM / LM Studio server", p("Lokal server", "http://127.0.0.1:8080/v1", ApiProtocol.OPENAI_CHAT, AuthType.NONE), "local-model", setOf(Capability.TEXT)),
        ProviderTemplate(
            "Maxsus HTTP API",
            p("Maxsus", "https://", ApiProtocol.CUSTOM_TEMPLATE).copy(
                path = "generate",
                bodyTemplate = "{\"model\":\"{{model}}\",\"prompt\":\"{{prompt}}\",\"system\":\"{{system}}\",\"max_tokens\":{{max_tokens}}}",
                responsePath = "output.text",
            ),
            "", setOf(Capability.TEXT),
        ),
    )
}

/**
 * Model markazi ombori: provayderlar va modellar SharedPreferences'da (JSON), kalitlar Keystore bilan shifrlangan SecretStore'da.
 * Mavjud v1.0 "AI'lar" bo'limidagi hisoblar o'chirilmaydi — birinchi ochilishda OpenAI-mos provayder sifatida import qilinadi.
 */
class ModelCenterStore(context: Context, private val secrets: SecretStore, private val legacy: ProviderStore) {
    private val prefs = context.getSharedPreferences("buildx_models", Context.MODE_PRIVATE)
    private val _providers = MutableStateFlow(readProviders())
    val providers: StateFlow<List<ProviderConfig>> = _providers.asStateFlow()
    private val _models = MutableStateFlow(readModels())
    val models: StateFlow<List<ModelProfile>> = _models.asStateFlow()

    init { importLegacyOnce() }

    fun keys(providerId: String): List<String> = secrets.get(keyName(providerId))
        ?.let { raw -> runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull() }
        .orEmpty()

    fun saveProvider(p: ProviderConfig, newKeys: List<String>? = null): ProviderConfig {
        val id = p.id.ifBlank { "p" + System.currentTimeMillis().toString(36) }
        val cleaned = newKeys?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()
        if (cleaned != null) secrets.put(keyName(id), JSONArray(cleaned).toString())
        val saved = p.copy(id = id, keyCount = cleaned?.size ?: keys(id).size)
        writeProviders(_providers.value.filterNot { it.id == id } + saved)
        return saved
    }

    fun removeProvider(id: String) {
        secrets.remove(keyName(id))
        writeProviders(_providers.value.filterNot { it.id == id })
        writeModels(_models.value.filterNot { it.providerId == id })
    }

    fun saveModel(m: ModelProfile): ModelProfile {
        val saved = m.copy(id = m.id.ifBlank { m.providerId + ":" + m.modelName })
        writeModels(_models.value.filterNot { it.id == saved.id } + saved)
        return saved
    }

    fun removeModel(id: String) = writeModels(_models.value.filterNot { it.id == id })

    fun provider(id: String) = _providers.value.firstOrNull { it.id == id }

    private fun importLegacyOnce() {
        if (prefs.getBoolean("legacy_imported", false)) return
        legacy.accounts.value.forEach { acc ->
            val keys = legacy.keys(acc.id)
            val isAnthropic = acc.baseUrl.contains("anthropic.com")
            val p = saveProvider(
                ProviderConfig(
                    id = "legacy_" + acc.id, name = acc.name, baseUrl = acc.baseUrl,
                    protocol = if (isAnthropic) ApiProtocol.ANTHROPIC_MESSAGES else ApiProtocol.OPENAI_CHAT,
                    auth = if (isAnthropic) AuthType.HEADER else AuthType.BEARER, authName = if (isAnthropic) "x-api-key" else "",
                    enabled = acc.enabled,
                ),
                keys,
            )
            if (acc.model.isNotBlank()) saveModel(ModelProfile("", p.id, acc.model, capabilities = setOf(Capability.TEXT, Capability.CODE)))
        }
        prefs.edit().putBoolean("legacy_imported", true).apply()
    }

    private fun keyName(id: String) = "buildx_keys_$id"

    private fun writeProviders(list: List<ProviderConfig>) {
        prefs.edit().putString("providers", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
        _providers.value = list
    }

    private fun writeModels(list: List<ModelProfile>) {
        prefs.edit().putString("models", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
        _models.value = list
    }

    private fun readProviders(): List<ProviderConfig> = runCatching {
        val a = JSONArray(prefs.getString("providers", "[]"))
        (0 until a.length()).map { ProviderConfig.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun readModels(): List<ModelProfile> = runCatching {
        val a = JSONArray(prefs.getString("models", "[]"))
        (0 until a.length()).map { ModelProfile.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
}

package com.murodai.app.buildx.ai

import org.json.JSONArray
import org.json.JSONObject

/** Model imkoniyatlari (master prompt 3.2). Foydalanuvchi yoki provayder e'lon qiladi — o'ylab topilgan "aql balli" yo'q. */
enum class Capability(val title: String) {
    TEXT("Matn"), CODE("Kod"), REASONING("Mulohaza"), VISION("Rasm tushunish"), AUDIO_IN("Ovoz kiritish"),
    AUDIO_OUT("Ovoz chiqarish"), VIDEO("Video"), STRUCTURED("Strukturali (JSON) javob"), TOOLS("Asbob chaqirish"),
    EMBEDDING("Embedding"), LONG_CONTEXT("Uzun kontekst"),
}

/** API so'rov formati. Hamma provayder bir xil emas — har biriga alohida adapter. */
enum class ApiProtocol(val title: String) {
    OPENAI_CHAT("OpenAI-mos (chat/completions)"),
    ANTHROPIC_MESSAGES("Anthropic (messages)"),
    GEMINI_GENERATE("Google Gemini (generateContent)"),
    CUSTOM_TEMPLATE("Maxsus HTTP shablon"),
}

enum class AuthType(val title: String) { BEARER("Authorization: Bearer"), HEADER("Maxsus sarlavha"), QUERY("URL parametri"), NONE("Kalitsiz (lokal server)") }

/**
 * Foydalanuvchi qo'shgan provayder (master prompt 3.1). Kalitlar bu yerda EMAS — SecretStore'da.
 * Ollama, llama.cpp server, vLLM, LM Studio — OPENAI_CHAT + AuthType.NONE bilan ulanadi.
 */
data class ProviderConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val protocol: ApiProtocol,
    val auth: AuthType = AuthType.BEARER,
    /** HEADER uchun sarlavha nomi (masalan x-api-key), QUERY uchun parametr nomi (masalan key). */
    val authName: String = "",
    /** CUSTOM_TEMPLATE: baseUrl'ga qo'shiladigan yo'l. Bo'sh bo'lsa protokol standarti ishlatiladi. */
    val path: String = "",
    /** CUSTOM_TEMPLATE: so'rov tanasi shabloni. O'rinbosarlar: {{model}} {{prompt}} {{system}} {{messages_json}} {{max_tokens}} */
    val bodyTemplate: String = "",
    /** CUSTOM_TEMPLATE: javobdan matn yo'li, masalan "choices.0.message.content" yoki "output.text". */
    val responsePath: String = "",
    val timeoutSec: Int = 120,
    /** Daqiqasiga so'rov limiti (0 = cheklanmagan deb belgilanmagan). Limitsiz deb DA'VO qilinmaydi. */
    val rpmLimit: Int = 0,
    val enabled: Boolean = true,
    val keyCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("baseUrl", baseUrl).put("protocol", protocol.name)
        .put("auth", auth.name).put("authName", authName).put("path", path).put("bodyTemplate", bodyTemplate)
        .put("responsePath", responsePath).put("timeoutSec", timeoutSec).put("rpmLimit", rpmLimit)
        .put("enabled", enabled).put("keyCount", keyCount)

    companion object {
        fun fromJson(o: JSONObject) = ProviderConfig(
            id = o.getString("id"), name = o.optString("name"), baseUrl = o.optString("baseUrl"),
            protocol = enumOr(o.optString("protocol"), ApiProtocol.OPENAI_CHAT), auth = enumOr(o.optString("auth"), AuthType.BEARER),
            authName = o.optString("authName"), path = o.optString("path"), bodyTemplate = o.optString("bodyTemplate"),
            responsePath = o.optString("responsePath"), timeoutSec = o.optInt("timeoutSec", 120), rpmLimit = o.optInt("rpmLimit"),
            enabled = o.optBoolean("enabled", true), keyCount = o.optInt("keyCount"),
        )
    }
}

/** Ro'yxatdagi model va uning imkoniyat profili. */
data class ModelProfile(
    val id: String,
    val providerId: String,
    val modelName: String,
    val displayName: String = modelName,
    val capabilities: Set<Capability> = setOf(Capability.TEXT),
    val contextTokens: Int = 8_000,
    /** 1M token narxi (USD), noma'lum bo'lsa null — taxmin qilinmaydi. */
    val inputPricePerM: Double? = null,
    val outputPricePerM: Double? = null,
    val enabled: Boolean = true,
    /** Faqat kod tekshiruvchi (reviewer) sifatida ishlatilsinmi. */
    val reviewerOnly: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("providerId", providerId).put("modelName", modelName)
        .put("displayName", displayName).put("caps", JSONArray(capabilities.map { it.name })).put("ctx", contextTokens)
        .put("inPrice", inputPricePerM ?: JSONObject.NULL).put("outPrice", outputPricePerM ?: JSONObject.NULL)
        .put("enabled", enabled).put("reviewerOnly", reviewerOnly)

    companion object {
        fun fromJson(o: JSONObject): ModelProfile {
            val caps = o.optJSONArray("caps")?.let { a -> (0 until a.length()).mapNotNull { i -> Capability.entries.firstOrNull { it.name == a.optString(i) } } }
            return ModelProfile(
                id = o.getString("id"), providerId = o.optString("providerId"), modelName = o.optString("modelName"),
                displayName = o.optString("displayName").ifBlank { o.optString("modelName") },
                capabilities = caps?.toSet()?.ifEmpty { null } ?: setOf(Capability.TEXT),
                contextTokens = o.optInt("ctx", 8_000),
                inputPricePerM = if (o.isNull("inPrice")) null else o.optDouble("inPrice"),
                outputPricePerM = if (o.isNull("outPrice")) null else o.optDouble("outPrice"),
                enabled = o.optBoolean("enabled", true), reviewerOnly = o.optBoolean("reviewerOnly"),
            )
        }
    }
}

internal inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    enumValues<E>().firstOrNull { it.name == name } ?: default

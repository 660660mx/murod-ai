package com.murodai.app.buildx.cicd

import com.murodai.app.buildx.core.BxException
import com.murodai.app.buildx.core.ErrorKind
import com.murodai.app.buildx.core.EventBus
import com.murodai.app.buildx.core.Http
import com.murodai.app.buildx.core.KeyVault
import kotlinx.coroutines.delay
import okhttp3.Request
import org.json.JSONObject

/**
 * Masofaviy build markazi (OMEGA 21): Codemagic REST API orqali build boshlash, kuzatish, bekor qilish, artefaktlarni olish.
 * iOS/macOS build'lar Codemagic'ning Mac mashinalarida bajariladi — telefonda Mac kerak emas, lekin iOS imzolash uchun
 * Apple Developer hisobi shart.
 */
class CodemagicClient(private val vault: KeyVault, private val events: EventBus) {
    private val api = "https://api.codemagic.io"

    private fun token() = vault.get(KeyVault.Key.CODEMAGIC) ?: throw BxException(ErrorKind.AUTHENTICATION, "Codemagic API token kiritilmagan (Build markazi → Kalitlar)")

    private suspend fun call(method: String, path: String, body: String? = null): String {
        val b = Request.Builder().url(api + path).header("x-auth-token", token()).header("Content-Type", "application/json")
        val req = if (method == "GET") b.get().build() else b.method(method, Http.json(body ?: "{}")).build()
        val r = Http.call(req)
        if (r.code !in 200..299) throw BxException(Http.classify(r.code), "Codemagic HTTP ${r.code}: ${r.body.take(200)}", r.code >= 500)
        return r.body
    }

    val configured get() = vault.has(KeyVault.Key.CODEMAGIC)

    suspend fun apps(): List<CmApp> = CodemagicJson.apps(call("GET", "/apps"))

    suspend fun start(appId: String, workflowId: String, branch: String): String {
        val id = CodemagicJson.buildId(call("POST", "/builds", CodemagicJson.startBody(appId, workflowId, branch)))
        events.info("build", "Codemagic build boshlandi: $workflowId @ $branch ($id)", "buildcenter")
        return id
    }

    suspend fun status(buildId: String): CmBuild = CodemagicJson.build(call("GET", "/builds/$buildId"))

    suspend fun cancel(buildId: String) { call("POST", "/builds/$buildId/cancel"); events.warn("build", "Build bekor qilindi: $buildId") }

    /** Holat o'zgarishini kuzatadi (har 15 s), tugaguncha. */
    suspend fun watch(buildId: String, onUpdate: (CmBuild) -> Unit): CmBuild {
        var last: String? = null
        while (true) {
            val b = status(buildId)
            if (b.status != last) { onUpdate(b); last = b.status }
            if (b.finished) {
                if (b.succeeded) events.info("build", "Build tugadi ✅: ${b.artifacts.size} artefakt", "buildcenter")
                else events.error("build", "Build holati: ${b.status}", "buildcenter")
                return b
            }
            delay(15_000)
        }
    }

    /** Artefakt uchun vaqtinchalik ochiq havola (1 soat) — brauzerda yoki yuklash menejerida ochiladi. */
    suspend fun publicUrl(artifactUrl: String): String {
        require(artifactUrl.startsWith(api)) { "Noto'g'ri artefakt manzili" }
        val expires = System.currentTimeMillis() / 1000 + 3600
        val r = Http.call(Request.Builder().url("$artifactUrl/public-url").header("x-auth-token", token())
            .post(Http.json(JSONObject().put("expiresAt", expires).toString())).build())
        if (r.code !in 200..299) throw BxException(Http.classify(r.code), "Havola olinmadi: HTTP ${r.code}")
        return JSONObject(r.body).getString("url")
    }
}

package com.murodai.app.buildx.core

import com.murodai.app.core.SecretStore
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** OMEGA 35: standart xato toifalari. */
enum class ErrorKind { VALIDATION, AUTHENTICATION, AUTHORIZATION, NETWORK, PROVIDER, RATE_LIMIT, NOT_FOUND, FILE, SECURITY, TIMEOUT, CANCELLED, INTERNAL }

class BxException(val kind: ErrorKind, message: String, val retryable: Boolean = false) : Exception(message)

data class HttpResult(val code: Int, val body: String, val headers: Map<String, String>)

/** Bekor qilinadigan (coroutine) HTTP yordamchi. Kalitlar hech qachon xabar matniga tushmaydi. */
object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS).followRedirects(true).build()

    suspend fun call(req: Request, c: OkHttpClient = client): HttpResult = suspendCancellableCoroutine { cont ->
        val call = c.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(BxException(ErrorKind.NETWORK, "Tarmoq xatosi: ${e.message}", true))
            }
            override fun onResponse(call: Call, response: Response) {
                val r = try {
                    response.use { HttpResult(it.code, it.body?.string().orEmpty(), it.headers.toMap()) }
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(BxException(ErrorKind.NETWORK, "Javob uzildi: ${e.message}", true)); return
                }
                if (cont.isActive) cont.resume(r)
            }
        })
    }

    /** Katta faylni to'g'ridan-to'g'ri diskka yuklaydi (xotiraga sig'dirmaydi). */
    suspend fun download(req: Request, dest: File, maxBytes: Long, onProgress: (Long) -> Unit = {}): Long = suspendCancellableCoroutine { cont ->
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(BxException(ErrorKind.NETWORK, "Yuklab bo'lmadi: ${e.message}", true))
            }
            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { r ->
                        if (!r.isSuccessful) throw BxException(classify(r.code), "HTTP ${r.code}: ${r.request.url.host}", r.code >= 500)
                        val body = r.body ?: throw BxException(ErrorKind.PROVIDER, "Bo'sh javob")
                        var total = 0L
                        dest.parentFile?.mkdirs()
                        dest.outputStream().use { out ->
                            val src = body.byteStream(); val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = src.read(buf); if (n < 0) break
                                total += n
                                if (total > maxBytes) throw BxException(ErrorKind.SECURITY, "Fayl hajmi chegaradan oshdi (${maxBytes / 1048576} MB)")
                                out.write(buf, 0, n); onProgress(total)
                            }
                        }
                        if (cont.isActive) cont.resume(total)
                    }
                } catch (e: Exception) {
                    dest.delete()
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }

    fun classify(code: Int): ErrorKind = when (code) {
        401 -> ErrorKind.AUTHENTICATION; 403 -> ErrorKind.AUTHORIZATION; 404 -> ErrorKind.NOT_FOUND
        408 -> ErrorKind.TIMEOUT; 422, 400 -> ErrorKind.VALIDATION; 429 -> ErrorKind.RATE_LIMIT
        else -> if (code >= 500) ErrorKind.PROVIDER else ErrorKind.INTERNAL
    }

    fun json(body: String) = body.toRequestBody("application/json".toMediaType())
}

/** Xizmat kalitlari (GitHub, Codemagic, Google CSE, Brave) — faqat Keystore bilan shifrlangan SecretStore'da. */
class KeyVault(private val secrets: SecretStore) {
    enum class Key(val title: String, val hint: String) {
        GITHUB("GitHub token", "github.com → Settings → Developer settings → Personal access tokens (repo huquqi)"),
        CODEMAGIC("Codemagic API token", "codemagic.io → Teams → Personal Account → Integrations → Codemagic API"),
        GOOGLE_CSE_KEY("Google Custom Search API kaliti", "console.cloud.google.com → Custom Search JSON API"),
        GOOGLE_CSE_CX("Google qidiruv tizimi ID (cx)", "programmablesearchengine.google.com → Search engine ID"),
        BRAVE("Brave Search API kaliti", "api.search.brave.com → API keys"),
        CODEMAGIC_APP("Codemagic ilova ID (appId)", "Codemagic'dagi ilova sahifasi manzilidagi ID"),
    }

    fun get(k: Key): String? = secrets.get("vault_" + k.name)?.takeIf { it.isNotBlank() }
    fun set(k: Key, v: String) = if (v.isBlank()) secrets.remove("vault_" + k.name) else secrets.put("vault_" + k.name, v.trim())
    fun has(k: Key) = get(k) != null
}

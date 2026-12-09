package com.murodai.app.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class InstalledModel(val fileName: String, val path: String, val sizeBytes: Long, val format: ModelFormat, val sha256: String?)

/** Taniqli ochiq modellar katalogi (Hugging Face'dan bevosita yuklab olish). */
data class CatalogModel(val name: String, val url: String, val sizeMb: Int, val note: String)

val ModelCatalog = listOf(
    CatalogModel("Qwen2.5 1.5B Instruct (Q4_K_M)", "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf", 1100, "Tez, ko'p tilli, umumiy chat"),
    CatalogModel("Qwen2.5 7B Instruct (Q4_K_M)", "https://huggingface.co/bartowski/Qwen2.5-7B-Instruct-GGUF/resolve/main/Qwen2.5-7B-Instruct-Q4_K_M.gguf", 4700, "Kuchli, ko'p tilli"),
    CatalogModel("Qwen2.5 Coder 7B Instruct (Q4_K_M)", "https://huggingface.co/bartowski/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/main/Qwen2.5-Coder-7B-Instruct-Q4_K_M.gguf", 4700, "Dasturlash uchun"),
    CatalogModel("Llama 3.2 3B Instruct (Q4_K_M)", "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf", 2000, "Muvozanatli"),
    CatalogModel("Gemma 2 2B IT (Q4_K_M)", "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf", 1700, "Google, ixcham"),
)

/**
 * Model kutubxonasi: istalgan formatdagi modelni import qiladi yoki URL'dan yuklab oladi,
 * formatni avtomatik aniqlaydi, SHA-256 hisoblaydi, atomik o'rnatadi (.part → rename).
 */
class ModelLibrary(private val context: Context) {
    val dir: File = File(context.filesDir, "models").apply { mkdirs() }

    fun list(): List<InstalledModel> = dir.listFiles().orEmpty()
        .filter { it.isFile && ModelFormat.detect(it.name) != null }
        .sortedBy { it.name.lowercase() }
        .map { InstalledModel(it.name, it.absolutePath, it.length(), ModelFormat.detect(it.name)!!, File(it.path + ".sha256").takeIf { f -> f.exists() }?.readText()?.trim()) }

    fun find(name: String?): InstalledModel? = name?.let { n -> list().firstOrNull { it.fileName == n } }

    fun cleanup() { dir.listFiles().orEmpty().filter { it.name.endsWith(".part") }.forEach { it.delete() } }

    fun delete(m: InstalledModel) { File(m.path + ".sha256").delete(); File(m.path).delete() }

    suspend fun importUri(uri: Uri, onProgress: (Float) -> Unit): Result<InstalledModel> = withContext(Dispatchers.IO) {
        runCatching {
            var name: String? = null
            var size = -1L
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
            val input = context.contentResolver.openInputStream(uri) ?: error("Fayl ochilmadi")
            install(sanitize(name ?: "model.gguf"), size, input, onProgress)
        }
    }

    suspend fun download(url: String, onProgress: (Float) -> Unit): Result<InstalledModel> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://")) { "Faqat https:// havolalar" }
            val client = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()
            val resp = client.newCall(Request.Builder().url(url).build()).execute()
            if (!resp.isSuccessful) { resp.close(); error("Yuklab olish xatosi: HTTP ${resp.code}") }
            val body = resp.body ?: error("Bo'sh javob")
            val fileName = sanitize(url.substringAfterLast('/').substringBefore('?'))
            install(fileName, body.contentLength(), body.byteStream(), onProgress)
        }
    }

    private suspend fun install(fileName: String, size: Long, input: InputStream, onProgress: (Float) -> Unit): InstalledModel {
        val format = ModelFormat.detect(fileName)
            ?: throw IllegalArgumentException("Noma'lum format: $fileName. Qo'llab-quvvatlanadi: " + ModelFormat.entries.joinToString { "." + it.ext })
        val target = File(dir, fileName)
        require(!target.exists()) { "Bu model allaqachon o'rnatilgan" }
        if (size > 0) require(dir.usableSpace > size + 512L * MB) { "Joy yetarli emas: kerak ${size / MB} MB, bo'sh ${dir.usableSpace / MB} MB" }
        val part = File(dir, "$fileName.part")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            input.use { inp ->
                part.outputStream().buffered(BUF).use { out ->
                    val buf = ByteArray(BUF)
                    var copied = 0L
                    var last = -1
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n); digest.update(buf, 0, n); copied += n
                        if (size > 0) { val p = (copied * 1000 / size).toInt(); if (p != last) { last = p; onProgress(p / 1000f) } } else onProgress(-1f)
                    }
                }
            }
            if (!part.renameTo(target)) error("O'rnatib bo'lmadi")
        } catch (t: Throwable) { part.delete(); throw t }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        File(target.path + ".sha256").writeText(sha)
        return InstalledModel(fileName, target.absolutePath, target.length(), format, sha)
    }

    companion object {
        private const val BUF = 1 shl 20
        private const val MB = 1024L * 1024L
        fun sanitize(name: String) = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(150)
    }
}

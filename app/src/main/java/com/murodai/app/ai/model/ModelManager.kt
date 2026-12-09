package com.murodai.app.ai.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class InstalledModel(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
    val sha256: String?,
    val runtimeId: String,
)

/**
 * Model menejeri: modelni telefon xotirasidan (SAF) import qiladi, SHA-256 hisoblaydi,
 * atomik o'rnatadi (avval .part fayl, keyin rename), joyni tekshiradi, o'chiradi.
 * Katta model fayllari APK ichiga joylanmaydi.
 */
class ModelManager(private val context: Context) {
    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }

    private val extensionToRuntime = mapOf("litertlm" to "litert_lm", "gguf" to "llama_cpp")

    fun list(): List<InstalledModel> = modelsDir.listFiles().orEmpty()
        .filter { it.isFile && it.extension.lowercase() in extensionToRuntime }
        .sortedBy { it.name.lowercase() }
        .map {
            InstalledModel(
                fileName = it.name,
                path = it.absolutePath,
                sizeBytes = it.length(),
                sha256 = File(it.path + ".sha256").takeIf { f -> f.exists() }?.readText()?.trim(),
                runtimeId = extensionToRuntime.getValue(it.extension.lowercase()),
            )
        }

    fun find(fileName: String?): InstalledModel? = fileName?.let { n -> list().firstOrNull { it.fileName == n } }

    /** @param onProgress 0f..1f (hajm noma'lum bo'lsa -1f) */
    suspend fun import(uri: Uri, onProgress: (Float) -> Unit): Result<InstalledModel> = withContext(Dispatchers.IO) {
        runCatching {
            val (displayName, size) = queryNameAndSize(uri)
            val name = sanitize(displayName ?: "model.litertlm")
            val ext = name.substringAfterLast('.', "").lowercase()
            require(ext in extensionToRuntime) { "Qo'llab-quvvatlanmaydigan format: .$ext (kerak: .litertlm yoki .gguf)" }
            val target = File(modelsDir, name)
            require(!target.exists()) { "Bu model allaqachon o'rnatilgan: $name" }
            if (size > 0) {
                val free = modelsDir.usableSpace
                require(free > size + RESERVE_BYTES) { "Joy yetarli emas: kerak ${size / MB} MB, bo'sh ${free / MB} MB" }
            }
            val part = File(modelsDir, "$name.part")
            part.delete()
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                val input = context.contentResolver.openInputStream(uri) ?: error("Faylni ochib bo'lmadi")
                input.use { inp ->
                    part.outputStream().buffered(BUFFER).use { out ->
                        val buf = ByteArray(BUFFER)
                        var copied = 0L
                        var lastReported = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = inp.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            copied += n
                            if (size > 0) {
                                val pct = (copied * 100 / size).toInt()
                                if (pct != lastReported) { lastReported = pct; onProgress(pct / 100f) }
                            } else onProgress(-1f)
                        }
                    }
                }
                if (!part.renameTo(target)) error("Faylni o'rnatib bo'lmadi")
            } catch (t: Throwable) {
                part.delete(); throw t
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            File(target.path + ".sha256").writeText(sha)
            InstalledModel(name, target.absolutePath, target.length(), sha, extensionToRuntime.getValue(ext))
        }
    }

    fun delete(model: InstalledModel): Boolean {
        File(model.path + ".sha256").delete()
        return File(model.path).delete()
    }

    /** To'xtab qolgan importlardan qolgan .part fayllarni tozalash (tiklash). */
    fun cleanupPartialFiles() {
        modelsDir.listFiles().orEmpty().filter { it.name.endsWith(".part") }.forEach { it.delete() }
    }

    private fun queryNameAndSize(uri: Uri): Pair<String?, Long> {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }
                val size = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { c.getLong(it) } ?: -1L
                return name to size
            }
        }
        return null to -1L
    }

    companion object {
        private const val BUFFER = 1 shl 20
        private const val MB = 1024L * 1024L
        private const val RESERVE_BYTES = 512L * MB
        fun sanitize(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
    }
}

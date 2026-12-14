package com.murodai.app.buildx.project

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Master prompt (OMEGA) 38-qism: amalga oshirish holatlari. VERIFIED faqat dalil bilan. */
enum class ImplStatus(val title: String) {
    PLANNED("Rejada"), SPECIFIED("Spetsifikatsiya"), IMPLEMENTING("Yozilmoqda"), IMPLEMENTED("Yozilgan"),
    INTEGRATED("Ulangan"), TESTED("Sinalgan"), VERIFIED("Tasdiqlangan"), BLOCKED("To'silgan"), FAILED("Xato"),
    NOT_SUPPORTED("Qo'llab-quvvatlanmaydi"),
}

/** Talab izlanuvchanligi (8.1): talab → fayllar → dalil → holat. */
data class Requirement(
    val id: String,
    val title: String,
    val status: ImplStatus = ImplStatus.PLANNED,
    val files: List<String> = emptyList(),
    val evidence: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("status", status.name)
        .put("files", JSONArray(files)).put("evidence", evidence)

    companion object {
        fun fromJson(o: JSONObject) = Requirement(
            o.optString("id"), o.optString("title"),
            ImplStatus.entries.firstOrNull { it.name == o.optString("status") } ?: ImplStatus.PLANNED,
            o.optJSONArray("files")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            o.optString("evidence"),
        )
    }
}

data class ProjectMeta(
    val id: String,
    val name: String,
    /** web | pwa | android | flutter | godot | html-game | backend | imported | other */
    val type: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Qayerdan kelgan: "prompt", "github:owner/repo", "zip", "url:..." */
    val source: String = "",
    val description: String = "",
    val requirements: List<Requirement> = emptyList(),
    /** GitHub'ga yuklash manzili (owner/repo), bo'lmasa bo'sh. */
    val remote: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("type", type).put("createdAt", createdAt)
        .put("updatedAt", updatedAt).put("source", source).put("description", description).put("remote", remote)
        .put("requirements", JSONArray().apply { requirements.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject) = ProjectMeta(
            o.getString("id"), o.optString("name"), o.optString("type", "other"), o.optLong("createdAt"), o.optLong("updatedAt"),
            o.optString("source"), o.optString("description"),
            o.optJSONArray("requirements")?.let { a -> (0 until a.length()).map { Requirement.fromJson(a.getJSONObject(it)) } }.orEmpty(),
            o.optString("remote"),
        )
    }
}

data class FileInfo(val path: String, val size: Long)
data class Checkpoint(val id: String, val label: String, val createdAt: Long, val fileCount: Int)
data class MergeReport(val added: List<String>, val overwritten: List<String>, val conflicts: List<String>)

class WorkspaceException(message: String) : Exception(message)

/** Fayl yo'llarini xavfsiz hal qilish: absolyut yo'l, "..", va papkadan tashqariga chiqish taqiqlangan. */
object SafePath {
    fun normalize(rel: String): String? {
        val p = rel.replace('\\', '/').trim().trimStart('/')
        if (p.isEmpty() || p.length > 400 || p.contains('\u0000')) return null
        val parts = p.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        if (Regex("^[A-Za-z]:").containsMatchIn(parts.first())) return null
        return parts.joinToString("/")
    }

    fun resolve(base: File, rel: String): File {
        val n = normalize(rel) ?: throw WorkspaceException("Xavfli yoki noto'g'ri yo'l: $rel")
        val f = File(base, n)
        val b = base.canonicalPath
        if (!f.canonicalPath.startsWith(b + File.separator) && f.canonicalPath != b) throw WorkspaceException("Papkadan tashqariga chiqish taqiqlangan: $rel")
        return f
    }
}

/**
 * Ko'p loyihali ish maydoni (OMEGA 29-qism): har bir loyiha alohida papkada, aralashmaydi.
 * Tuzilma: <root>/<id>/meta.json, <root>/<id>/src/..., <root>/<id>/.checkpoints/<cp>/...
 * Sof Java I/O — unit-test qilinadi.
 */
class Workspace(private val root: File, private val clock: () -> Long = System::currentTimeMillis) {
    init { root.mkdirs() }

    fun list(): List<ProjectMeta> = root.listFiles()?.filter { it.isDirectory }
        ?.mapNotNull { d -> runCatching { meta(d.name) }.getOrNull() }?.sortedByDescending { it.updatedAt }.orEmpty()

    fun meta(id: String): ProjectMeta = ProjectMeta.fromJson(JSONObject(File(dir(id), "meta.json").readText()))

    fun saveMeta(m: ProjectMeta): ProjectMeta {
        val u = m.copy(updatedAt = clock())
        File(dir(m.id), "meta.json").writeText(u.toJson().toString())
        return u
    }

    fun create(name: String, type: String, files: Map<String, String> = emptyMap(), source: String = "prompt", description: String = ""): ProjectMeta {
        val base = slug(name)
        var id = base
        var n = 2
        while (File(root, id).exists()) id = "$base-${n++}"
        src(id).mkdirs()
        val now = clock()
        val m = ProjectMeta(id, name.ifBlank { id }, type, now, now, source, description)
        File(dir(id), "meta.json").writeText(m.toJson().toString())
        files.forEach { (p, c) -> write(id, p, c) }
        return m
    }

    fun delete(id: String) { dir(id).deleteRecursively() }

    fun files(id: String): List<FileInfo> {
        val s = src(id)
        return s.walkTopDown().filter { it.isFile }.map { FileInfo(it.relativeTo(s).invariantSeparatorsPath, it.length()) }
            .sortedBy { it.path }.toList()
    }

    fun read(id: String, path: String): String = SafePath.resolve(src(id), path).readText()
    fun file(id: String, path: String): File = SafePath.resolve(src(id), path)
    fun srcDir(id: String): File = src(id)

    fun write(id: String, path: String, content: String) {
        val f = SafePath.resolve(src(id), path)
        f.parentFile?.mkdirs()
        f.writeText(content)
    }

    fun deleteFile(id: String, path: String): Boolean = SafePath.resolve(src(id), path).let { it.isFile && it.delete() }

    /** Matnli fayllar (AI konteksti uchun): ikkilik va katta fayllar tashlab ketiladi. */
    fun textFiles(id: String, maxFileBytes: Long = 60_000, maxTotal: Long = 400_000): Map<String, String> {
        var total = 0L
        val out = LinkedHashMap<String, String>()
        for (fi in files(id)) {
            if (fi.size > maxFileBytes || !isTextPath(fi.path)) continue
            if (total + fi.size > maxTotal) break
            out[fi.path] = read(id, fi.path)
            total += fi.size
        }
        return out
    }

    // ---------- Checkpoint / rollback (10.1) ----------

    fun checkpoint(id: String, label: String): Checkpoint {
        var cpId = clock().toString()
        while (File(cps(id), cpId).exists()) cpId = (cpId.toLong() + 1).toString()
        val target = File(cps(id), cpId)
        src(id).mkdirs()
        src(id).copyRecursively(File(target, "src"), overwrite = true)
        File(target, "label.txt").writeText(label)
        return Checkpoint(cpId, label, cpId.toLong(), files(id).size)
    }

    fun checkpoints(id: String): List<Checkpoint> = cps(id).listFiles()?.filter { it.isDirectory }?.mapNotNull { d ->
        val t = d.name.toLongOrNull() ?: return@mapNotNull null
        Checkpoint(d.name, File(d, "label.txt").takeIf { it.exists() }?.readText().orEmpty(), t,
            File(d, "src").walkTopDown().count { it.isFile })
    }?.sortedByDescending { it.createdAt }.orEmpty()

    /** Tiklashdan oldin joriy holat ham avtomatik saqlanadi — hech narsa yo'qolmaydi. */
    fun restore(id: String, cpId: String): Checkpoint {
        val cp = File(cps(id), cpId)
        if (!File(cp, "src").isDirectory) throw WorkspaceException("Checkpoint topilmadi: $cpId")
        val safety = checkpoint(id, "Tiklashdan oldingi avtomatik nusxa")
        src(id).deleteRecursively()
        File(cp, "src").copyRecursively(src(id), overwrite = true)
        touch(id)
        return safety
    }

    fun checkpointFile(id: String, cpId: String, path: String): String? =
        runCatching { SafePath.resolve(File(File(cps(id), cpId), "src"), path).takeIf { it.isFile }?.readText() }.getOrNull()

    // ---------- Import / export / merge ----------

    fun exportZip(id: String, out: OutputStream) {
        val rootName = meta(id).id
        ZipOutputStream(out).use { zip ->
            val s = src(id)
            s.walkTopDown().filter { it.isFile }.forEach { f ->
                zip.putNextEntry(ZipEntry(rootName + "/" + f.relativeTo(s).invariantSeparatorsPath))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * ZIP'ni yangi loyiha sifatida xavfsiz import qiladi (GitHub zipball, yuklab olingan arxiv).
     * Kod ISHGA TUSHIRILMAYDI. Yagona ildiz papka (masalan "owner-repo-sha/") olib tashlanadi.
     */
    fun importZip(input: InputStream, name: String, type: String, source: String, limits: ZipLimits = ZipLimits()): ProjectMeta {
        val tmp = File(root, ".import-" + clock())
        try {
            val written = ZipSafety.extract(input, tmp, limits)
            if (written.isEmpty()) throw WorkspaceException("Arxiv bo'sh")
            val m = create(name, type, source = source)
            src(m.id).deleteRecursively()
            val single = ZipSafety.singleRoot(written)
            val from = if (single != null) File(tmp, single) else tmp
            from.copyRecursively(src(m.id), overwrite = true)
            return saveMeta(m.copy(type = if (type == "auto") detectType(m.id) else type))
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Boshqa loyihani shu loyihaning [subdir] papkasiga birlashtiradi. overwrite=false bo'lsa to'qnashuvlar o'zgarmaydi. */
    fun merge(targetId: String, sourceId: String, subdir: String, overwrite: Boolean): MergeReport {
        val prefix = subdir.trim().trim('/').let { if (it.isEmpty()) "" else (SafePath.normalize(it) ?: throw WorkspaceException("Noto'g'ri papka")) + "/" }
        checkpoint(targetId, "Birlashtirishdan oldin: $sourceId")
        val added = mutableListOf<String>(); val over = mutableListOf<String>(); val conf = mutableListOf<String>()
        val s = src(sourceId)
        s.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = prefix + f.relativeTo(s).invariantSeparatorsPath
            val dst = SafePath.resolve(src(targetId), rel)
            if (dst.exists()) {
                if (dst.readBytes().contentEquals(f.readBytes())) return@forEach
                if (overwrite) { f.copyTo(dst, overwrite = true); over += rel } else conf += rel
            } else { dst.parentFile?.mkdirs(); f.copyTo(dst); added += rel }
        }
        touch(targetId)
        return MergeReport(added, over, conf)
    }

    fun clone(id: String, newName: String): ProjectMeta {
        val m = meta(id)
        val c = create(newName, m.type, source = "clone:$id", description = m.description)
        src(id).copyRecursively(src(c.id), overwrite = true)
        return saveMeta(c.copy(requirements = m.requirements))
    }

    fun detectType(id: String): String {
        val names = files(id).map { it.path }
        return when {
            names.any { it.endsWith("project.godot") } -> "godot"
            names.any { it == "pubspec.yaml" || it.endsWith("/pubspec.yaml") } -> "flutter"
            names.any { it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") } -> "android"
            names.any { it == "manifest.json" || it == "manifest.webmanifest" } && names.any { it.endsWith("index.html") } -> "pwa"
            names.any { it.endsWith("index.html") } -> "web"
            names.any { it == "package.json" } -> "backend"
            else -> "imported"
        }
    }

    fun sha256(id: String, path: String): String = digest(file(id, path).readBytes())

    private fun touch(id: String) { runCatching { saveMeta(meta(id)) } }
    private fun dir(id: String): File = SafePath.resolve(root, id)
    private fun src(id: String) = File(dir(id), "src")
    private fun cps(id: String) = File(dir(id), ".checkpoints").also { it.mkdirs() }

    companion object {
        private val TEXT_EXT = setOf(
            "html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "json", "md", "txt", "kt", "kts", "java", "xml", "gradle",
            "py", "dart", "swift", "go", "rs", "php", "sql", "sh", "yaml", "yml", "toml", "gd", "tscn", "tres", "godot", "cfg", "ini",
            "c", "h", "cpp", "hpp", "cs", "vue", "svelte", "svg", "webmanifest", "properties", "pro", "csv", "env.example", "gitignore",
        )

        fun isTextPath(p: String): Boolean {
            val name = p.substringAfterLast('/')
            if (name in setOf("Dockerfile", "Makefile", "LICENSE", "README", ".gitignore")) return true
            return name.substringAfterLast('.', "").lowercase() in TEXT_EXT
        }

        fun slug(name: String): String = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).ifBlank { "loyiha" }

        fun digest(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    }
}

data class ZipLimits(val maxEntries: Int = 20_000, val maxTotalBytes: Long = 300L * 1024 * 1024, val maxFileBytes: Long = 60L * 1024 * 1024)

/** Arxivni xavfsiz ochish (OMEGA 41: path traversal, zip-bomb himoyasi). */
object ZipSafety {
    fun extract(input: InputStream, dest: File, limits: ZipLimits = ZipLimits()): List<String> {
        dest.mkdirs()
        val written = mutableListOf<String>()
        var total = 0L
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                if (written.size >= limits.maxEntries) throw WorkspaceException("Arxivda fayllar juda ko'p (> ${limits.maxEntries})")
                val rel = SafePath.normalize(e.name) ?: throw WorkspaceException("Arxivda xavfli yo'l: ${e.name}")
                val f = SafePath.resolve(dest, rel)
                f.parentFile?.mkdirs()
                var size = 0L
                f.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val r = zip.read(buf)
                        if (r < 0) break
                        size += r; total += r
                        if (size > limits.maxFileBytes) throw WorkspaceException("Fayl juda katta: $rel")
                        if (total > limits.maxTotalBytes) throw WorkspaceException("Arxiv ochilganda juda katta (zip-bomb himoyasi)")
                        out.write(buf, 0, r)
                    }
                }
                written += rel
            }
        }
        return written
    }

    /** Hamma fayl bitta papka ichida bo'lsa, o'sha papka nomi. */
    fun singleRoot(paths: List<String>): String? {
        val firsts = paths.map { it.substringBefore('/', "") }
        val r = firsts.firstOrNull() ?: return null
        return if (r.isNotEmpty() && firsts.all { it == r } && paths.all { it.contains('/') }) r else null
    }
}

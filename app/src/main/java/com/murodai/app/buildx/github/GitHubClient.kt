package com.murodai.app.buildx.github

import android.util.Base64
import com.murodai.app.buildx.core.BxException
import com.murodai.app.buildx.core.ErrorKind
import com.murodai.app.buildx.core.Http
import com.murodai.app.buildx.core.KeyVault
import com.murodai.app.buildx.orchestrator.GitHubRef
import com.murodai.app.buildx.project.ProjectMeta
import com.murodai.app.buildx.project.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

data class PushReport(val repo: String, val branch: String, val commitSha: String, val files: Int, val url: String)

/**
 * GitHub bilan ishlash: qidirish, ma'lumot, loyihani ZIP sifatida ko'chirish (kod ishga tushirilmaydi),
 * loyihani repoga yuklash (Git Data API: blob → tree → commit → ref). Token ixtiyoriy (ochiq repolar uchun),
 * lekin token bilan limit ancha katta va yuklash (push) faqat token bilan.
 */
class GitHubClient(private val vault: KeyVault, private val ws: Workspace, private val cacheDir: File) {
    private val api = "https://api.github.com"

    private fun req(url: String): Request.Builder = Request.Builder().url(url)
        .header("Accept", "application/vnd.github+json").header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "MurodBuildX")
        .apply { vault.get(KeyVault.Key.GITHUB)?.let { header("Authorization", "Bearer $it") } }

    private suspend fun get(url: String): String {
        val r = Http.call(req(url).get().build())
        ensureOk(r.code, r.body, r.headers)
        return r.body
    }

    private suspend fun send(method: String, url: String, body: String): JSONObject {
        val r = Http.call(req(url).method(method, Http.json(body)).build())
        ensureOk(r.code, r.body, r.headers)
        return JSONObject(r.body.ifBlank { "{}" })
    }

    private fun ensureOk(code: Int, body: String, headers: Map<String, String>) {
        if (code in 200..299) return
        val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
        val remaining = headers.entries.firstOrNull { it.key.equals("x-ratelimit-remaining", true) }?.value
        if ((code == 403 || code == 429) && remaining == "0") {
            throw BxException(ErrorKind.RATE_LIMIT, "GitHub limiti tugadi. Token qo'shsangiz limit soatiga 5000 so'rovgacha oshadi.", true)
        }
        throw BxException(Http.classify(code), "GitHub HTTP $code: $msg")
    }

    val hasToken get() = vault.has(KeyVault.Key.GITHUB)

    suspend fun me(): String = JSONObject(get("$api/user")).optString("login")

    suspend fun search(query: String, perPage: Int = 20): List<RepoInfo> =
        GitHubJson.searchRepos(get("$api/search/repositories?q=${URLEncoder.encode(query, "UTF-8")}&per_page=$perPage"))

    suspend fun repo(ref: GitHubRef): RepoInfo = GitHubJson.repo(get("$api/repos/${ref.owner}/${ref.repo}"))

    /**
     * Repo'ni (yoki uning papkasini) yangi loyiha sifatida ko'chiradi. 300 MB'dan katta arxiv qabul qilinmaydi.
     * [subPath] berilsa faqat o'sha papka qoladi.
     */
    suspend fun importRepo(ref: GitHubRef, onProgress: (String) -> Unit = {}): ProjectMeta = withContext(Dispatchers.IO) {
        val info = repo(ref)
        val branch = ref.branch ?: info.defaultBranch
        onProgress("${info.fullName} ($branch) yuklanmoqda…")
        val zip = File(cacheDir, "gh-${System.currentTimeMillis()}.zip")
        try {
            val url = "$api/repos/${ref.owner}/${ref.repo}/zipball/${URLEncoder.encode(branch, "UTF-8")}"
            Http.download(req(url).get().build(), zip, 300L * 1024 * 1024) { n -> onProgress("Yuklandi: ${n / 1024} KB") }
            onProgress("Arxiv xavfsiz ochilmoqda…")
            var m = zip.inputStream().use { ws.importZip(it, info.fullName.substringAfter('/'), "auto", "github:${info.fullName}@$branch") }
            ref.path?.let { sub -> m = keepSubfolder(m, sub) }
            ws.saveMeta(m.copy(description = listOf(info.description, GitHubJson.licenseNote(info.license)).filter { it.isNotBlank() }.joinToString("\n")))
        } finally {
            zip.delete()
        }
    }

    /** Ixtiyoriy ZIP havolasidan import (GitLab, Bitbucket, sayt arxivlari). */
    suspend fun importUrl(url: String, name: String, onProgress: (String) -> Unit = {}): ProjectMeta = withContext(Dispatchers.IO) {
        require(url.startsWith("https://")) { "Faqat https:// havolalar" }
        val zip = File(cacheDir, "url-${System.currentTimeMillis()}.zip")
        try {
            Http.download(Request.Builder().url(url).header("User-Agent", "MurodBuildX").get().build(), zip, 300L * 1024 * 1024) { n -> onProgress("Yuklandi: ${n / 1024} KB") }
            zip.inputStream().use { ws.importZip(it, name, "auto", "url:$url") }
        } finally {
            zip.delete()
        }
    }

    private fun keepSubfolder(m: ProjectMeta, sub: String): ProjectMeta {
        val src = ws.srcDir(m.id)
        val keep = File(src, sub)
        if (!keep.isDirectory || !keep.canonicalPath.startsWith(src.canonicalPath)) return m
        val tmp = File(src.parentFile, "sub-tmp")
        keep.copyRecursively(tmp, overwrite = true)
        src.deleteRecursively(); tmp.renameTo(src)
        return ws.saveMeta(m.copy(type = ws.detectType(m.id)))
    }

    /**
     * Loyihani GitHub repo'ga yuklaydi (bitta commit). Repo bo'lmasa — yaratadi (shaxsiy hisobda).
     * Bo'sh repo uchun avval README contents API orqali birinchi commit qilinadi.
     */
    suspend fun push(projectId: String, fullName: String, branch: String, message: String, createPrivate: Boolean, onProgress: (String) -> Unit = {}): PushReport =
        withContext(Dispatchers.IO) {
            if (!hasToken) throw BxException(ErrorKind.AUTHENTICATION, "Yuklash uchun GitHub token kerak (Kalitlar bo'limi)")
            val (owner, name) = fullName.split('/').let { if (it.size == 2) it[0] to it[1] else throw BxException(ErrorKind.VALIDATION, "owner/repo ko'rinishida yozing") }
            val base = "$api/repos/$owner/$name"
            val exists = runCatching { get(base) }.isSuccess
            if (!exists) {
                onProgress("Repo yaratilmoqda: $fullName")
                val login = me()
                val createUrl = if (login.equals(owner, true)) "$api/user/repos" else "$api/orgs/$owner/repos"
                send("POST", createUrl, JSONObject().put("name", name).put("private", createPrivate).put("auto_init", true).toString())
            }
            // Bo'sh repo: Git Data API ishlamaydi, avval bitta fayl bilan boshlaymiz.
            val headSha: String? = runCatching { JSONObject(get("$base/git/ref/heads/${branch}")).getJSONObject("object").getString("sha") }.getOrNull()
                ?: runCatching {
                    val def = JSONObject(get(base)).optString("default_branch", "main")
                    val sha = JSONObject(get("$base/git/ref/heads/$def")).getJSONObject("object").getString("sha")
                    if (def != branch) send("POST", "$base/git/refs", JSONObject().put("ref", "refs/heads/$branch").put("sha", sha).toString())
                    sha
                }.getOrNull()
                ?: run {
                    send("PUT", "$base/contents/README.md", JSONObject().put("message", "init").put("branch", branch)
                        .put("content", Base64.encodeToString("# $name\n".toByteArray(), Base64.NO_WRAP)).toString())
                    JSONObject(get("$base/git/ref/heads/$branch")).getJSONObject("object").getString("sha")
                }
            val baseTree = JSONObject(get("$base/git/commits/$headSha")).getJSONObject("tree").getString("sha")
            val files = ws.files(projectId)
            if (files.size > 2000) throw BxException(ErrorKind.VALIDATION, "Fayllar juda ko'p (${files.size}). 2000 tagacha.")
            val entries = mutableListOf<Pair<String, String>>()
            files.forEachIndexed { i, f ->
                if (f.size > 50L * 1024 * 1024) return@forEachIndexed
                onProgress("Fayl ${i + 1}/${files.size}: ${f.path}")
                val bytes = ws.file(projectId, f.path).readBytes()
                val blob = send("POST", "$base/git/blobs", JSONObject().put("encoding", "base64").put("content", Base64.encodeToString(bytes, Base64.NO_WRAP)).toString())
                entries += f.path to blob.getString("sha")
            }
            onProgress("Commit yaratilmoqda…")
            val tree = send("POST", "$base/git/trees", GitHubJson.treeBody(baseTree, entries)).getString("sha")
            val commit = send("POST", "$base/git/commits", GitHubJson.commitBody(message, tree, headSha)).getString("sha")
            send("PATCH", "$base/git/refs/heads/$branch", JSONObject().put("sha", commit).put("force", false).toString())
            ws.saveMeta(ws.meta(projectId).copy(remote = "$fullName@$branch"))
            PushReport(fullName, branch, commit, entries.size, "https://github.com/$fullName/tree/$branch")
        }

    /** Repo ichidagi bitta faylni o'qish (raw) — AI tahlil uchun. */
    suspend fun readFile(ref: GitHubRef, path: String): String {
        val url = "$api/repos/${ref.owner}/${ref.repo}/contents/${path.trimStart('/')}".toHttpUrl().newBuilder()
            .apply { ref.branch?.let { addQueryParameter("ref", it) } }.build().toString()
        val r = Http.call(req(url).header("Accept", "application/vnd.github.raw").get().build())
        ensureOk(r.code, r.body, r.headers)
        return r.body
    }
}

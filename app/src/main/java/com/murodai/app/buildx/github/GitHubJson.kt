package com.murodai.app.buildx.github

import org.json.JSONArray
import org.json.JSONObject

data class RepoInfo(
    val fullName: String,
    val description: String,
    val defaultBranch: String,
    val stars: Int,
    val language: String?,
    val license: String?,
    val sizeKb: Int,
    val private: Boolean,
    val htmlUrl: String,
)

/** GitHub REST javoblari va so'rov tanalari — sof funksiyalar (unit-test). */
object GitHubJson {
    fun repo(json: String): RepoInfo = repo(JSONObject(json))

    fun repo(o: JSONObject) = RepoInfo(
        fullName = o.optString("full_name"),
        description = o.optString("description").takeUnless { it == "null" }.orEmpty(),
        defaultBranch = o.optString("default_branch", "main"),
        stars = o.optInt("stargazers_count"),
        language = o.optString("language").takeIf { it.isNotBlank() && it != "null" },
        license = o.optJSONObject("license")?.optString("spdx_id")?.takeIf { it.isNotBlank() && it != "null" && it != "NOASSERTION" },
        sizeKb = o.optInt("size"),
        private = o.optBoolean("private"),
        htmlUrl = o.optString("html_url"),
    )

    fun searchRepos(json: String): List<RepoInfo> {
        val a = JSONObject(json).optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { repo(it) }
    }

    /** Git Data API: yangi daraxt (tree) — fayllar blob sha bilan. */
    fun treeBody(baseTree: String?, entries: List<Pair<String, String>>): String = JSONObject()
        .apply { if (baseTree != null) put("base_tree", baseTree) }
        .put("tree", JSONArray().apply { entries.forEach { (path, sha) -> put(JSONObject().put("path", path).put("mode", "100644").put("type", "blob").put("sha", sha)) } })
        .toString()

    fun commitBody(message: String, tree: String, parent: String?): String = JSONObject()
        .put("message", message).put("tree", tree)
        .put("parents", JSONArray().apply { if (parent != null) put(parent) })
        .toString()

    /** Litsenziya bo'yicha ogohlantirish (OMEGA 01.19: uchinchi tomon litsenziyalarini hurmat qilish). */
    fun licenseNote(license: String?): String = when {
        license == null -> "⚠ Litsenziya ko'rsatilmagan: muallif ruxsatisiz qayta tarqatish huquqi yo'q. Shaxsiy o'rganish uchun foydalaning."
        license.startsWith("GPL") || license.startsWith("AGPL") || license.startsWith("LGPL") -> "⚠ $license: birlashtirilgan loyiha ham shu litsenziya shartlariga bo'ysunadi (manba kodini ochish talabi)."
        license in setOf("MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause", "ISC", "Unlicense", "0BSD", "MPL-2.0", "Zlib") -> "✓ $license: o'zgartirish va foydalanishga ruxsat bor (mualliflik ma'lumotini saqlang)."
        else -> "ℹ $license: shartlarini tekshiring."
    }
}

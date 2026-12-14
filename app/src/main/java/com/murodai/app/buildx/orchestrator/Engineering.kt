package com.murodai.app.buildx.orchestrator

import org.json.JSONArray
import org.json.JSONObject

/**
 * Deterministik muhandislik tekshiruvlari (AI'siz): AI yozgan kod "tayyor" deb hisoblanishidan oldin
 * haqiqiy tekshiruvdan o'tadi. Topilgan xatolar o'z-o'zini tuzatish (self-healing) sikliga beriladi.
 */
object StaticChecks {
    data class Issue(val file: String, val message: String)

    private val refRe = Regex("(?i)(?:src|href)\\s*=\\s*[\"']([^\"'#?]+)[\"'#?]")
    private val cssUrlRe = Regex("(?i)url\\(\\s*['\"]?([^'\")?#]+)")
    private val placeholderRe = Regex("(?m)^\\s*(?://|#|<!--|/\\*)\\s*\\.\\.\\.|^\\s*\\.\\.\\.\\s*$|// ?TODO: implement")

    fun run(kind: String, files: Map<String, String>): List<Issue> {
        val out = mutableListOf<Issue>()
        val paths = files.keys
        val entry = listOf("index.html", "www/index.html", "public/index.html").firstOrNull { it in paths }
        if (kind in setOf("web", "pwa", "html-game", "android") && entry == null) out += Issue("index.html", "Kirish sahifasi (index.html) yo'q")
        if (kind == "godot" && "project.godot" !in paths) out += Issue("project.godot", "Godot loyiha fayli yo'q")
        if (kind == "flutter" && "pubspec.yaml" !in paths) out += Issue("pubspec.yaml", "pubspec.yaml yo'q")
        if (kind == "backend" && "package.json" !in paths && paths.none { it.endsWith(".py") }) out += Issue("package.json", "Backend kirish nuqtasi yo'q")

        for ((path, content) in files) {
            if (content.isBlank()) { out += Issue(path, "Fayl bo'sh"); continue }
            val ext = path.substringAfterLast('.', "").lowercase()
            if (ext in setOf("html", "htm", "css")) {
                val dir = path.substringBeforeLast('/', "")
                val refs = (refRe.findAll(content) + cssUrlRe.findAll(content)).map { it.groupValues[1].trim() }
                    .filter { r -> r.isNotEmpty() && !Regex("^(?i)(https?:|data:|mailto:|tel:|javascript:|//|\\{\\{|\\$\\{)").containsMatchIn(r) }
                refs.distinct().forEach { r ->
                    val resolved = resolve(dir, r)
                    if (resolved != null && resolved !in paths && "$resolved/index.html" !in paths) out += Issue(path, "Mavjud bo'lmagan faylga havola: $r")
                }
            }
            if (ext == "json" || ext == "webmanifest") {
                val t = content.trim()
                val ok = runCatching { if (t.startsWith("[")) JSONArray(t) else JSONObject(t) }.isSuccess
                if (!ok) out += Issue(path, "JSON sintaksis xatosi")
            }
            if (ext in setOf("js", "mjs", "ts", "kt", "java", "py", "dart", "gd", "css", "html") && placeholderRe.containsMatchIn(content)) {
                out += Issue(path, "Kod qisqartirilgan («...» yoki TODO) — to'liq emas")
            }
            if (ext in setOf("js", "mjs", "ts", "kt", "java", "dart", "css")) {
                val bal = balance(content)
                if (bal != null) out += Issue(path, bal)
            }
        }
        return out
    }

    /** Qavslar balansi (satr va izohlar hisobga olinmaydi) — kesilib qolgan fayllarni ushlaydi. */
    fun balance(code: String): String? {
        var curly = 0; var round = 0; var square = 0
        var i = 0; var inStr: Char? = null
        while (i < code.length) {
            val c = code[i]
            val next = if (i + 1 < code.length) code[i + 1] else ' '
            if (inStr != null) {
                if (c == '\\') { i += 2; continue }
                if (c == inStr) inStr = null
                i++; continue
            }
            when {
                c == '/' && next == '/' -> { val nl = code.indexOf('\n', i); i = if (nl < 0) code.length else nl; continue }
                c == '/' && next == '*' -> { val e = code.indexOf("*/", i + 2); i = if (e < 0) code.length else e + 2; continue }
                c == '"' || c == '\'' || c == '`' -> inStr = c
                c == '{' -> curly++; c == '}' -> curly--
                c == '(' -> round++; c == ')' -> round--
                c == '[' -> square++; c == ']' -> square--
            }
            i++
        }
        return when {
            curly != 0 -> "Jingalak qavslar mos emas ({ } farqi $curly) — fayl kesilgan bo'lishi mumkin"
            round != 0 -> "Qavslar mos emas (( ) farqi $round)"
            square != 0 -> "Kvadrat qavslar mos emas ([ ] farqi $square)"
            else -> null
        }
    }

    fun resolve(dir: String, ref: String): String? {
        val parts = (if (ref.startsWith("/")) emptyList() else dir.split('/').filter { it.isNotEmpty() }).toMutableList()
        for (seg in ref.trimStart('/').removePrefix("./").split('/')) {
            when (seg) { "", "." -> Unit; ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex); else -> parts += seg }
        }
        return parts.joinToString("/").ifEmpty { null }
    }
}

/** AI'ga butun loyihani emas, faqat tegishli fayllarni yuborish (OMEGA 6: kontekst byudjeti). */
object ContextSelector {
    private val entryNames = setOf("index.html", "package.json", "project.godot", "pubspec.yaml", "main.dart", "app.js", "main.js", "style.css", "manifest.webmanifest")

    fun select(files: Map<String, String>, query: String, budgetChars: Int = 60_000): Map<String, String> {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}_]+")).filter { it.length >= 3 }.toSet()
        val scored = files.entries.map { (p, c) ->
            val name = p.substringAfterLast('/')
            val low = c.lowercase()
            var score = words.count { name.lowercase().contains(it) } * 5.0 + words.count { low.contains(it) }
            if (name in entryNames) score += 4
            if (p.count { it == '/' } == 0) score += 1
            score -= c.length / 40_000.0
            Triple(p, c, score)
        }.sortedByDescending { it.third }
        val out = LinkedHashMap<String, String>()
        var used = 0
        for ((p, c, _) in scored) {
            if (used + c.length > budgetChars) continue
            out[p] = c; used += c.length
        }
        return out
    }

    fun render(selected: Map<String, String>): String = selected.entries.joinToString("\n\n") { (p, c) -> "=== $p ===\n$c" }
}

object NameKit {
    private val stop = setOf("menga", "uchun", "yaratib", "yarat", "ber", "bir", "va", "bilan", "iltimos", "qilib", "chiroyli", "professional", "create", "make", "for", "the", "a", "an", "please", "сделай", "создай", "для", "мне")

    fun fromPrompt(prompt: String): String {
        val words = prompt.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 1 && it.lowercase() !in stop }.take(3)
        return words.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }.ifBlank { "Yangi loyiha" }
    }

    /** codemagic.yaml'dagi birinchi workflow ID'si. */
    fun firstWorkflowId(yaml: String): String? {
        val lines = yaml.lines()
        val start = lines.indexOfFirst { it.trimEnd() == "workflows:" }
        if (start < 0) return null
        return lines.drop(start + 1).firstOrNull { Regex("^ {2}[A-Za-z0-9_-]+:\\s*$").matches(it) }?.trim()?.removeSuffix(":")
    }
}

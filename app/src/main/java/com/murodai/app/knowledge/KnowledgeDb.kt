package com.murodai.app.knowledge

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class KDoc(val id: Long, val title: String, val source: String, val url: String, val kind: String, val created: Long, val preview: String)
data class KHit(val docId: Long, val title: String, val url: String, val text: String, val score: Int)
data class Fact(val id: Long, val text: String, val created: Long, val source: String)
data class Feed(val id: Long, val url: String, val title: String, val lastFetch: Long)
data class Topic(val id: Long, val topic: String, val lastFetch: Long)

/**
 * Bilim bazasi (SQLite + FTS4 to'liq matnli qidiruv) — butunlay qurilmada.
 * Hujjatlar (veb, RSS, eslatmalar), xotira faktlari, obunalar va mavzular.
 */
class KnowledgeDb(context: Context) : SQLiteOpenHelper(context, "knowledge.db", null, 1) {
    private val _version = MutableStateFlow(0)
    /** Har o'zgarishda oshadi: UI qayta o'qishi uchun. */
    val version: StateFlow<Int> = _version.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE docs(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, source TEXT, url TEXT, kind TEXT, created INTEGER)")
        db.execSQL("CREATE INDEX docs_url ON docs(url)")
        db.execSQL("CREATE VIRTUAL TABLE chunks USING fts4(content, title, doc_id, notindexed=doc_id)")
        db.execSQL("CREATE TABLE memory(id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT UNIQUE, created INTEGER, source TEXT)")
        db.execSQL("CREATE TABLE feeds(id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT UNIQUE, title TEXT, last_fetch INTEGER)")
        db.execSQL("CREATE TABLE topics(id INTEGER PRIMARY KEY AUTOINCREMENT, topic TEXT UNIQUE, last_fetch INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    private fun changed() { _version.value = _version.value + 1 }

    // ---------------- Hujjatlar ----------------
    suspend fun hasUrl(url: String): Boolean = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext false
        readableDatabase.rawQuery("SELECT 1 FROM docs WHERE url=? LIMIT 1", arrayOf(url)).use { it.moveToFirst() }
    }

    suspend fun addDoc(title: String, text: String, source: String, url: String, kind: String): Long = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insert("docs", null, ContentValues().apply {
                put("title", title.take(300)); put("source", source); put("url", url); put("kind", kind); put("created", System.currentTimeMillis())
            })
            TextChunker.chunk(text).forEach { c ->
                db.insert("chunks", null, ContentValues().apply { put("content", c); put("title", title); put("doc_id", id.toString()) })
            }
            db.setTransactionSuccessful()
            id
        } finally {
            db.endTransaction()
            changed()
        }
    }

    suspend fun deleteDoc(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("docs", "id=?", arrayOf(id.toString()))
        writableDatabase.delete("chunks", "doc_id=?", arrayOf(id.toString()))
        changed()
    }

    suspend fun docs(limit: Int = 200): List<KDoc> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery(
            "SELECT d.id, d.title, d.source, d.url, d.kind, d.created, (SELECT substr(content,1,200) FROM chunks WHERE doc_id=CAST(d.id AS TEXT) LIMIT 1) " +
                "FROM docs d ORDER BY d.created DESC LIMIT ?", arrayOf(limit.toString())
        ).use { c ->
            val out = mutableListOf<KDoc>()
            while (c.moveToNext()) out += KDoc(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5), c.getString(6) ?: "")
            out
        }
    }

    suspend fun count(): Int = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM docs", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    /** To'liq matnli qidiruv: so'z o'zaklari bo'yicha (prefiks), natijalar mos so'zlar soni bo'yicha tartiblanadi. */
    suspend fun search(query: String, limit: Int = 5): List<KHit> = withContext(Dispatchers.IO) {
        val terms = TextChunker.terms(query)
        if (terms.isEmpty()) return@withContext emptyList()
        val match = terms.joinToString(" OR ") { "$it*" }
        val rows = mutableListOf<KHit>()
        readableDatabase.rawQuery(
            "SELECT c.doc_id, c.title, c.content, d.url FROM chunks c LEFT JOIN docs d ON d.id = CAST(c.doc_id AS INTEGER) WHERE chunks MATCH ? LIMIT 60",
            arrayOf(match)
        ).use { c ->
            while (c.moveToNext()) {
                val text = c.getString(2) ?: ""
                val lower = text.lowercase()
                val score = terms.count { lower.contains(it) }
                rows += KHit(c.getString(0)?.toLongOrNull() ?: 0, c.getString(1) ?: "", c.getString(3) ?: "", text, score)
            }
        }
        rows.sortedByDescending { it.score }.distinctBy { it.text }.take(limit)
    }

    // ---------------- Xotira ----------------
    suspend fun addFact(text: String, source: String): Boolean = withContext(Dispatchers.IO) {
        val clean = text.trim().take(500)
        if (clean.isEmpty()) return@withContext false
        val id = writableDatabase.insertWithOnConflict("memory", null, ContentValues().apply {
            put("text", clean); put("created", System.currentTimeMillis()); put("source", source)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        changed()
        id != -1L
    }

    suspend fun facts(): List<Fact> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id, text, created, source FROM memory ORDER BY created DESC", null).use { c ->
            val out = mutableListOf<Fact>()
            while (c.moveToNext()) out += Fact(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3) ?: "")
            out
        }
    }

    suspend fun updateFact(id: Long, text: String) = withContext(Dispatchers.IO) {
        writableDatabase.update("memory", ContentValues().apply { put("text", text.trim()) }, "id=?", arrayOf(id.toString())); changed()
    }

    suspend fun deleteFact(id: Long) = withContext(Dispatchers.IO) { writableDatabase.delete("memory", "id=?", arrayOf(id.toString())); changed() }

    suspend fun clearFacts() = withContext(Dispatchers.IO) { writableDatabase.delete("memory", null, null); changed() }

    suspend fun relevantFacts(query: String, limit: Int = 8): List<String> = MemoryRanker.rank(facts().map { it.text }.reversed(), query, limit)

    // ---------------- Obunalar va mavzular ----------------
    suspend fun feeds(): List<Feed> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id, url, title, last_fetch FROM feeds ORDER BY id", null).use { c ->
            val out = mutableListOf<Feed>(); while (c.moveToNext()) out += Feed(c.getLong(0), c.getString(1), c.getString(2) ?: "", c.getLong(3)); out
        }
    }

    suspend fun addFeed(url: String, title: String) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict("feeds", null, ContentValues().apply { put("url", url.trim()); put("title", title); put("last_fetch", 0L) }, SQLiteDatabase.CONFLICT_IGNORE); changed()
    }

    suspend fun removeFeed(id: Long) = withContext(Dispatchers.IO) { writableDatabase.delete("feeds", "id=?", arrayOf(id.toString())); changed() }

    suspend fun touchFeed(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.update("feeds", ContentValues().apply { put("last_fetch", System.currentTimeMillis()) }, "id=?", arrayOf(id.toString()))
    }

    suspend fun topics(): List<Topic> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id, topic, last_fetch FROM topics ORDER BY id", null).use { c ->
            val out = mutableListOf<Topic>(); while (c.moveToNext()) out += Topic(c.getLong(0), c.getString(1), c.getLong(2)); out
        }
    }

    suspend fun addTopic(topic: String) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict("topics", null, ContentValues().apply { put("topic", topic.trim()); put("last_fetch", 0L) }, SQLiteDatabase.CONFLICT_IGNORE); changed()
    }

    suspend fun removeTopic(id: Long) = withContext(Dispatchers.IO) { writableDatabase.delete("topics", "id=?", arrayOf(id.toString())); changed() }

    suspend fun touchTopic(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.update("topics", ContentValues().apply { put("last_fetch", System.currentTimeMillis()) }, "id=?", arrayOf(id.toString()))
    }
}

/** Sof funksiyalar (unit-test). */
object TextChunker {
    fun chunk(text: String, size: Int = 900): List<String> {
        val clean = text.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
        if (clean.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (para in clean.split("\n\n")) {
            if (sb.length + para.length > size && sb.isNotEmpty()) { out += sb.toString().trim(); sb.clear() }
            if (para.length > size) para.chunked(size).forEach { out += it.trim() } else sb.append(para).append("\n\n")
        }
        if (sb.isNotBlank()) out += sb.toString().trim()
        return out.filter { it.isNotBlank() }
    }

    private val stop = setOf("va", "bu", "men", "sen", "bilan", "uchun", "nima", "qanday", "the", "and", "for", "what", "how", "is", "are", "что", "как", "это")

    fun terms(query: String): List<String> = query.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 3 && it !in stop }
        .map { it.take(7) }
        .distinct()
        .take(8)
}

object MemoryRanker {
    fun rank(items: List<String>, query: String, limit: Int): List<String> {
        if (items.isEmpty()) return emptyList()
        val q = TextChunker.terms(query).map { it.take(6) }.toSet()
        val scored = items.mapIndexed { i, t -> Triple(t, TextChunker.terms(t).map { it.take(6) }.count { it in q }, i) }
        val matched = scored.filter { it.second > 0 }.sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third })
        return (matched.map { it.first } + items.takeLast(3).reversed()).distinct().take(limit)
    }

    private val patterns = listOf(
        Regex("^(?:eslab qol|esla|yodda tut|remember)[:,]?\\s+(.+)$", RegexOption.IGNORE_CASE),
        Regex("^(mening ismim .+)$", RegexOption.IGNORE_CASE),
        Regex("^(ismim .+)$", RegexOption.IGNORE_CASE),
        Regex("^(men .+(?:yoshdaman|ishlayman|yashayman|o'qiyman|yoqtiraman|dasturchiman|bilaman|o'rganyapman))[.!]?$", RegexOption.IGNORE_CASE),
        Regex("^(my name is .+)$", RegexOption.IGNORE_CASE),
    )

    fun extractFact(text: String): String? {
        val t = text.trim()
        if (t.length > 300) return null
        for (re in patterns) {
            val m = re.find(t) ?: continue
            return m.groupValues[1].trim().trimEnd('.', '!')
        }
        return null
    }
}

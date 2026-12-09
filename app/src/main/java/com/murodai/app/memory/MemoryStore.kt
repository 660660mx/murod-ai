package com.murodai.app.memory

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class MemoryItem(val id: Long, val text: String, val createdAt: Long, val source: String)

/**
 * Uzoq muddatli xotira: foydalanuvchi haqidagi faktlar qurilmada saqlanadi va
 * savolga mos keladiganlari tizim ko'rsatmasiga qo'shiladi. Foydalanuvchi ularni ko'radi, tahrirlaydi, o'chiradi.
 */
class MemoryStore(dir: File) {
    private val file = File(dir, "memory.json")
    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<MemoryItem>>(emptyList())
    val items: StateFlow<List<MemoryItem>> = _items.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock { _items.value = read() }
    }

    suspend fun add(text: String, source: String = "qo'lda") {
        val clean = text.trim().take(500)
        if (clean.isEmpty()) return
        update { list ->
            if (list.any { it.text.equals(clean, ignoreCase = true) }) list
            else list + MemoryItem(System.currentTimeMillis(), clean, System.currentTimeMillis(), source)
        }
    }

    suspend fun edit(id: Long, text: String) = update { list -> list.map { if (it.id == id) it.copy(text = text.trim()) else it } }
    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }
    suspend fun clear() = update { emptyList() }

    fun relevant(query: String, limit: Int = 8): List<String> = MemoryRanker.rank(_items.value.map { it.text }, query, limit)

    /** Xabardan yangi faktlarni avtomatik o'rganish. Saqlangan faktni qaytaradi. */
    suspend fun learnFrom(userText: String): String? {
        val fact = MemoryRanker.extractFact(userText) ?: return null
        add(fact, "avtomatik")
        return fact
    }

    fun exportJson(): String = toJson(_items.value).toString(2)

    private suspend fun update(transform: (List<MemoryItem>) -> List<MemoryItem>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = transform(_items.value)
            _items.value = next
            val tmp = File(file.path + ".tmp")
            tmp.writeText(toJson(next).toString())
            tmp.renameTo(file)
        }
    }

    private fun read(): List<MemoryItem> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            MemoryItem(o.getLong("id"), o.getString("text"), o.optLong("createdAt"), o.optString("source", ""))
        }
    }.getOrDefault(emptyList())

    private fun toJson(list: List<MemoryItem>) = JSONArray().apply {
        list.forEach { put(JSONObject().put("id", it.id).put("text", it.text).put("createdAt", it.createdAt).put("source", it.source)) }
    }
}

/** Sof funksiyalar: unit-testlar bilan tekshiriladi. */
object MemoryRanker {
    private val stop = setOf("va", "bu", "u", "men", "sen", "bilan", "uchun", "the", "a", "is", "i", "nima", "qanday", "mi", "ham")

    fun tokens(text: String): Set<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 && it !in stop }.map { it.take(6) }.toSet()

    /** So'z o'zaklari (birinchi 6 harf) bo'yicha moslik; moslik bo'lmasa eng yangi faktlar. */
    fun rank(items: List<String>, query: String, limit: Int): List<String> {
        if (items.isEmpty()) return emptyList()
        val q = tokens(query)
        val scored = items.mapIndexed { i, t -> Triple(t, tokens(t).count { it in q }, i) }
        val matched = scored.filter { it.second > 0 }.sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third })
        val recent = items.takeLast(3).reversed()
        return (matched.map { it.first } + recent).distinct().take(limit)
    }

    private val patterns = listOf(
        Regex("^(?:eslab qol|esla|yodda tut|remember)[:,]?\\s+(.+)$", RegexOption.IGNORE_CASE) to false,
        Regex("^(mening ismim .+)$", RegexOption.IGNORE_CASE) to true,
        Regex("^(ismim .+)$", RegexOption.IGNORE_CASE) to true,
        Regex("^(men .+(?:yoshdaman|ishlayman|yashayman|o'qiyman|yoqtiraman|dasturchiman|bilaman))[.!]?$", RegexOption.IGNORE_CASE) to true,
        Regex("^(my name is .+)$", RegexOption.IGNORE_CASE) to true,
    )

    fun extractFact(text: String): String? {
        val t = text.trim()
        if (t.length > 300) return null
        for ((re, _) in patterns) {
            val m = re.find(t) ?: continue
            return m.groupValues[1].trim().trimEnd('.', '!')
        }
        return null
    }
}

package com.murodai.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ChatMessage(
    val id: Long,
    val role: String, // user | assistant
    val text: String,
    val source: String? = null,
    val isError: Boolean = false,
)

data class Conversation(val id: Long, val title: String, val updatedAt: Long, val messages: List<ChatMessage>)

/** Bir nechta suhbatni qurilmada saqlaydi: har biri alohida JSON fayl (atomik yozish). */
class ChatRepository(root: File) {
    private val dir = File(root, "chats").apply { mkdirs() }

    suspend fun list(): List<Conversation> = withContext(Dispatchers.IO) {
        dir.listFiles().orEmpty().filter { it.extension == "json" }
            .mapNotNull { read(it) }
            .sortedByDescending { it.updatedAt }
    }

    suspend fun save(c: Conversation) {
        withContext(Dispatchers.IO) {
            val o = JSONObject().put("id", c.id).put("title", c.title).put("updatedAt", c.updatedAt)
            val arr = JSONArray()
            c.messages.forEach { m ->
                val mo = JSONObject().put("id", m.id).put("role", m.role).put("text", m.text).put("isError", m.isError)
                if (m.source != null) mo.put("source", m.source)
                arr.put(mo)
            }
            o.put("messages", arr)
            val target = File(dir, "${c.id}.json")
            val tmp = File(dir, "${c.id}.json.tmp")
            tmp.writeText(o.toString())
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
        }
    }

    suspend fun delete(id: Long) {
        withContext(Dispatchers.IO) { File(dir, "$id.json").delete() }
    }

    private fun read(f: File): Conversation? = runCatching {
        val o = JSONObject(f.readText())
        val arr = o.getJSONArray("messages")
        Conversation(
            id = o.getLong("id"),
            title = o.optString("title", "Suhbat"),
            updatedAt = o.optLong("updatedAt"),
            messages = (0 until arr.length()).map { i ->
                val m = arr.getJSONObject(i)
                ChatMessage(
                    id = m.getLong("id"), role = m.getString("role"), text = m.getString("text"),
                    source = if (m.has("source")) m.getString("source") else null,
                    isError = m.optBoolean("isError", false),
                )
            },
        )
    }.getOrNull()

    companion object {
        fun titleFrom(text: String): String =
            text.trim().lineSequence().firstOrNull().orEmpty().take(40).ifBlank { "Yangi suhbat" }
    }
}

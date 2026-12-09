package com.murodai.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ChatMessage(
    val id: Long,
    val role: String, // user | assistant
    val text: String,
    val source: String? = null, // "Lokal: ..." yoki "Onlayn: ..."
    val isError: Boolean = false,
)

/** Suhbat tarixini qurilmada (ilova ichki xotirasi) saqlaydi. Tashqariga yuborilmaydi. */
class ChatHistoryStore(context: Context) {
    private val file = File(context.filesDir, "chat_history.json")

    suspend fun load(): List<ChatMessage> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    id = o.getLong("id"),
                    role = o.getString("role"),
                    text = o.getString("text"),
                    source = if (o.has("source")) o.getString("source") else null,
                    isError = o.optBoolean("isError", false),
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun save(messages: List<ChatMessage>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        messages.forEach { m ->
            val o = JSONObject().put("id", m.id).put("role", m.role).put("text", m.text).put("isError", m.isError)
            if (m.source != null) o.put("source", m.source)
            arr.put(o)
        }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    suspend fun clear() = withContext(Dispatchers.IO) { file.delete() }
}

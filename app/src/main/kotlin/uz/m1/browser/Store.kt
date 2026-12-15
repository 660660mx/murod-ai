package uz.m1.browser

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

data class Page(val url: String, val title: String)
data class SavedTab(val url: String?, val title: String, val desktop: Boolean)

/** Tarix va xatcho'plar — faqat qurilmada. */
class Store(context: Context) : SQLiteOpenHelper(context, "m1.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE history(url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX history_time ON history(time)")
        db.execSQL("CREATE TABLE bookmarks(url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    fun visit(url: String, title: String) {
        put("history", url, title)
        writableDatabase.execSQL(
            "DELETE FROM history WHERE url IN (SELECT url FROM history ORDER BY time DESC LIMIT -1 OFFSET 5000)",
        )
    }

    fun history(limit: Int = 300) = list("history", limit)
    fun forget(url: String) { writableDatabase.delete("history", "url=?", arrayOf(url)) }
    fun clearHistory() { writableDatabase.delete("history", null, null) }

    fun bookmarks() = list("bookmarks", 500)
    fun addBookmark(url: String, title: String) = put("bookmarks", url, title)
    fun removeBookmark(url: String) { writableDatabase.delete("bookmarks", "url=?", arrayOf(url)) }
    fun isBookmarked(url: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM bookmarks WHERE url=?", arrayOf(url)).use { it.moveToFirst() }

    private fun put(table: String, url: String, title: String) {
        val v = ContentValues().apply {
            put("url", url); put("title", title.ifBlank { url }); put("time", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(table, null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun list(table: String, limit: Int): List<Page> =
        readableDatabase.rawQuery("SELECT url, title FROM $table ORDER BY time DESC LIMIT $limit", null).use { c ->
            buildList { while (c.moveToNext()) add(Page(c.getString(0), c.getString(1))) }
        }
}

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("m1", Context.MODE_PRIVATE)

    var frontCamera by Flag("front", true)
    var swapSides by Flag("swap", false)
    var twoHands by Flag("two", true)
    var gpu by Flag("gpu", true)
    var thirdPartyCookies by Flag("cookies3", false)
    var cameraExplained by Flag("explained", false)

    fun saveTabs(tabs: List<SavedTab>, current: Int) {
        val a = JSONArray()
        for (t in tabs) a.put(JSONObject().put("u", t.url ?: "").put("t", t.title).put("d", t.desktop))
        p.edit().putString("tabs", a.toString()).putInt("current", current).apply()
    }

    fun loadTabs(): Pair<List<SavedTab>, Int> {
        val list = runCatching {
            val a = JSONArray(p.getString("tabs", "[]"))
            List(a.length()) {
                val o = a.getJSONObject(it)
                SavedTab(o.getString("u").ifEmpty { null }, o.getString("t"), o.getBoolean("d"))
            }
        }.getOrDefault(emptyList())
        return list to p.getInt("current", 0)
    }

    private inner class Flag(val key: String, val default: Boolean) {
        operator fun getValue(r: Any?, k: kotlin.reflect.KProperty<*>) = p.getBoolean(key, default)
        operator fun setValue(r: Any?, k: kotlin.reflect.KProperty<*>, v: Boolean) =
            p.edit().putBoolean(key, v).apply()
    }
}

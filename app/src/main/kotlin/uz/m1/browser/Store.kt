package uz.m1.browser

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.core.Calibration
import uz.m1.core.DistanceMode
import uz.m1.core.Gesture
import uz.m1.core.GestureProfile
import uz.m1.core.Layout
import uz.m1.core.PoseTemplate
import uz.m1.core.SpaceMode
import uz.m1.core.Tier
import uz.m1.core.Zone

data class Page(val url: String, val title: String)
data class SavedTab(val url: String?, val title: String, val desktop: Boolean)

/** Tarix va xatcho'plar — faqat qurilmada. */
class Store(context: Context) : SQLiteOpenHelper(context, "m1.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE history(url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL, visits INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE INDEX history_time ON history(time)")
        db.execSQL("CREATE TABLE bookmarks(url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) { if (old < 2) db.execSQL("ALTER TABLE history ADD COLUMN visits INTEGER NOT NULL DEFAULT 1") }

    fun visit(url: String, title: String) {
        val n = readableDatabase.rawQuery("SELECT visits FROM history WHERE url=?", arrayOf(url)).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        put("history", url, title)
        writableDatabase.execSQL("UPDATE history SET visits=? WHERE url=?", arrayOf<Any>(n + 1, url))
        writableDatabase.execSQL(
            "DELETE FROM history WHERE url IN (SELECT url FROM history ORDER BY time DESC LIMIT -1 OFFSET 5000)",
        )
    }

    fun history(limit: Int = 300) = list("history", limit)
    fun forget(url: String) { writableDatabase.delete("history", "url=?", arrayOf(url)) }
    fun clearHistory() { writableDatabase.delete("history", null, null) }

    fun bookmarks() = list("bookmarks", 500)
    /** Aqlli manzil qatori va tezkor kataklar uchun: tarix (necha marta, qachon) va xatcho'plar. */
    fun entries(): List<uz.m1.core.Omni.Entry> {
        val now = System.currentTimeMillis(); val marks = bookmarks().map { it.url }.toSet()
        val h = readableDatabase.rawQuery("SELECT url, title, visits, time FROM history ORDER BY time DESC LIMIT 800", null).use { c ->
            buildList { while (c.moveToNext()) add(uz.m1.core.Omni.Entry(c.getString(0), c.getString(1), c.getInt(2), (now - c.getLong(3)) / 3_600_000f, c.getString(0) in marks)) } }
        val seen = h.map { it.url }.toSet()
        return h + bookmarks().filter { it.url !in seen }.map { uz.m1.core.Omni.Entry(it.url, it.title, 1, 1000f, true) }
    }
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
    /** Havo klaviaturasi: qo'l tugma ustida to'xtasa, chimchilamasdan bosiladi. */
    var dwellType by Flag("dwellType", true)
    /** Menyu va tugmalar: qo'l 1 soniya qimirlamasa bosiladi (chimchilash qiyin bo'lganlar uchun). */
    var dwellClick by Flag("dwellClick", false)
    var twoHands by Flag("two", true)
    var gpu by Flag("gpu", true)
    var thirdPartyCookies by Flag("cookies3", false)
    var cameraExplained by Flag("explained", false)
    /** Ko'p kishilik o'yin: ism, yuz belgisi, internet serveri. */
    var playerName: String get() = p.getString("player", null) ?: "O‘yinchi"; set(v) = p.edit().putString("player", v).apply()
    var face: Int get() = p.getInt("face", -1).let { if (it >= 0) it else (0..11).random().also { n -> p.edit().putInt("face", n).apply() } }; set(v) = p.edit().putInt("face", v).apply()
    var server: String get() = p.getString("server", "")!!; set(v) = p.edit().putString("server", v).apply()
    var gameLog: String get() = p.getString("gameLog", "{}")!!; set(v) = p.edit().putString("gameLog", v).apply()
    /** O'yin darajasi: 0 oson, 1 o'rta, 2 qiyin. */
    var hard: Int get() = p.getInt("hard", 0); set(v) = p.edit().putInt("hard", v).apply()
    var monitor by Flag("monitor", false)
    var confirmTouch by Flag("confirm", false)
    var gestures2d by Flag("gestures2d", true)
    var gravity by Flag("gravity", true)
    var onboarded by Flag("onboarded2", false)
    var airTap by Flag("airTap", true)
    var dwell by Flag("dwell", false)
    var magnet by Flag("magnet", true)
    var snapWindows by Flag("snapWindows", true)
    var airKeyboard by Flag("airKeyboard", true)
    var sound by Flag("sound", true)
    var faceOn by Flag("faceOn", true)
    var faceCommands by Flag("faceCommands", true)
    var parallax by Flag("parallax", true)
    var headLook by Flag("headLook", true)
    var pauseAway by Flag("pauseAway", true)
    var eyeCare by Flag("eyeCare", true)
    var breaks by Flag("breaks", true)
    /** Oson boshqaruv: qo'l doim oyna oldida turadi, bosish masofadan. */
    var easy by Flag("easy", true)
    var autoDrive by Flag("autoDrive", true)
    var darkPages by Flag("darkPages", false)

    /** Muhit: 0 xona, 1 tog', 2 shahar, 3 koinot, -1 yo'q. */
    var env: Int get() = p.getInt("env", 0); set(v) = p.edit().putInt("env", v).apply()
    /** AIRTE X: kamera tasviri uslubi (Reality.styles). */
    /** Qurish maydonida qurilgan narsa. */
    var built: String get() = p.getString("built", "") ?: ""; set(v) = p.edit().putString("built", v).apply()
    /** Konter AR belgisidagi shaxsiy kod (bir marta yaratiladi). */
    val tagCode: String get() = p.getString("tagCode", null) ?: (1..6).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("").also { p.edit().putString("tagCode", it).apply() }
    var look: Int get() = p.getInt("look", 0); set(v) = p.edit().putInt("look", v).apply()
    var keyboardPage: Int get() = p.getInt("kb", 0).coerceIn(0, 3); set(v) = p.edit().putInt("kb", v).apply()
    /** Klaviatura eslab qolgan so'zlar, faqat telefonda. */
    var learned: Map<String, Int>
        get() = runCatching { JSONObject(p.getString("learned", "{}")!!).let { o -> o.keys().asSequence().associateWith { o.getInt(it) } } }.getOrDefault(emptyMap())
        set(v) = p.edit().putString("learned", JSONObject(v).toString()).apply()
    var layout: Layout get() = pick("layout", Layout.FOCUS); set(v) = p.edit().putString("layout", v.name).apply()
    var note: String get() = p.getString("note", "")!!; set(v) = p.edit().putString("note", v).apply()

    var mode: SpaceMode get() = pick("mode", SpaceMode.SCREEN); set(v) = p.edit().putString("mode", v.name).apply()
    var distance: DistanceMode get() = pick("distance", DistanceMode.AUTO); set(v) = p.edit().putString("distance", v.name).apply()
    var tier: Tier? get() = p.getString("tier", null)?.let { n -> Tier.entries.firstOrNull { it.name == n } }; set(v) = p.edit().putString("tier", v?.name).apply()
    var customDistance: Float get() = p.getFloat("customDistance", .4f); set(v) = p.edit().putFloat("customDistance", v).apply()
    var offsetLeft: Float get() = p.getFloat("offsetLeft", 0f); set(v) = p.edit().putFloat("offsetLeft", v).apply()
    var offsetRight: Float get() = p.getFloat("offsetRight", 0f); set(v) = p.edit().putFloat("offsetRight", v).apply()
    /** Qo'lda haqiqiy tasvir ulushi; old va orqa kamera uchun alohida. */
    var realFront: Float get() = p.getFloat("realFront2", 0f); set(v) = p.edit().putFloat("realFront2", v).apply()
    var realRear: Float get() = p.getFloat("realRear", .85f); set(v) = p.edit().putFloat("realRear", v).apply()

    /** Virtual qo'l kattaligi; 1 — haqiqiy nisbat. */
    var handSize: Float get() = p.getFloat("handSize", .8f); set(v) = p.edit().putFloat("handSize", v).apply()

    var zone: Zone
        get() = p.getString("zone", null).zone() ?: Zone()
        set(v) = p.edit().putString("zone", v.text()).apply()

    var calibration: Calibration
        get() = Calibration(p.getFloat("handScale", 1f), p.getBoolean("swap", false), p.getFloat("tilt", 0f),
            p.getString("reach", null).zone() ?: Calibration().reach, GestureProfile.decode(p.getString("profile", null)), p.getFloat("neutral", .4f),
            p.getString("bones", "")!!.split(";").mapNotNull { it.toFloatOrNull() }, p.getFloat("tap", 1f), p.getBoolean("calibrated", false))
        set(v) = p.edit().putFloat("handScale", v.handScale).putBoolean("swap", v.swapSides).putFloat("tilt", v.tilt)
            .putString("reach", v.reach.text()).putString("profile", v.profile.encode()).putFloat("neutral", v.neutral)
            .putString("bones", v.bones.joinToString(";")).putFloat("tap", v.tap).putBoolean("calibrated", v.done).apply()

    private fun Zone.text() = "$left;$top;$right;$bottom"
    private fun String?.zone() = this?.split(";")?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }?.let { Zone(it[0], it[1], it[2], it[3]) }
    private inline fun <reified T : Enum<T>> pick(key: String, d: T) = enumValues<T>().firstOrNull { it.name == p.getString(key, null) } ?: d

    var templates: List<PoseTemplate>
        get() = strings("templates").mapNotNull { PoseTemplate.decode(it) }
        set(v) = p.edit().putString("templates", JSONArray(v.map { it.encode() }).toString()).apply()

    private fun strings(key: String): List<String> = runCatching { JSONArray(p.getString(key, "[]")).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())

    /** Imo-ishora nomi -> buyruq. O'z shakllari "c:nom" ko'rinishida. */
    fun command(key: String): Command = p.getString("cmd:$key", null)?.let { n -> Command.entries.firstOrNull { it.name == n } } ?: when (key) {
        Gesture.SWIPE_LEFT.name -> Command.FORWARD
        Gesture.SWIPE_RIGHT.name -> Command.BACK
        Gesture.SWIPE_UP.name -> Command.SCROLL_DOWN
        Gesture.SWIPE_DOWN.name -> Command.SCROLL_UP
        Gesture.OPEN_PALM.name -> Command.MENU
        Gesture.DOUBLE_PINCH.name -> Command.LAYOUT
        "f:TURN_LEFT" -> Command.PREV_TAB
        "f:TURN_RIGHT" -> Command.NEXT_TAB
        "f:TILT_LEFT" -> Command.VOLUME_DOWN
        "f:TILT_RIGHT" -> Command.VOLUME_UP
        "f:BROWS" -> Command.MENU
        "f:MOUTH" -> Command.MUTE
        "f:EYES" -> Command.PLAY_PAUSE
        else -> Command.NONE
    }
    fun setCommand(key: String, c: Command) = p.edit().putString("cmd:$key", c.name).apply()
    fun dropCommand(key: String) = p.edit().remove("cmd:$key").apply()

    var workspaces: List<Workspace>
        get() = runCatching { JSONArray(p.getString("workspaces", "[]")).let { a -> List(a.length()) { Workspace.from(a.getJSONObject(it)) } } }.getOrDefault(emptyList())
        set(v) = p.edit().putString("workspaces", JSONArray(v.map { it.json() }).toString()).apply()

    var studio: Map<String, String>
        get() = runCatching { JSONObject(p.getString("studio", "{}")!!).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrDefault(emptyMap())
        set(v) = p.edit().putString("studio", JSONObject(v).toString()).apply()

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

package uz.m1.v5.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * OpenStreetMap plitkalari: xotirada (LRU) va diskda (cacheDir/osm, 14 kun) saqlanadi, 2 oqimda yuklanadi.
 * OSM plitka siyosati: ilova nomi bilan User-Agent, keshlash, ko'p parallel so'rov yo'q. Mualliflik: © OpenStreetMap.
 */
class TileCache(ctx: Context) {
    private val dir = File(ctx.cacheDir, "osm").apply { mkdirs() }
    private val mem = object : LruCache<String, Bitmap>(48 * 1024 * 1024) { override fun sizeOf(k: String, v: Bitmap) = v.byteCount }
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val failed = ConcurrentHashMap<String, Long>()
    private val pool = Executors.newFixedThreadPool(2) { r -> Thread(r, "osm-plitka").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    /** Plitka yuklanganda chaqiriladi (bir nechta xarita bir keshni ishlatadi). */
    val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    private fun loaded() { for (l in listeners) l() }
    @Volatile var offline = false; private set

    private fun key(z: Int, x: Int, y: Int) = "$z/$x/$y"

    /** Bor bo'lsa bitmap, yo'q bo'lsa yuklashni boshlaydi va null. */
    fun get(z: Int, x: Int, y: Int): Bitmap? {
        val n = 1 shl z
        if (y < 0 || y >= n) return null
        val xx = ((x % n) + n) % n
        val k = key(z, xx, y)
        mem.get(k)?.let { return it }
        if (k in loading) return null
        val f = failed[k]
        if (f != null && System.currentTimeMillis() - f < 15_000) return null
        loading += k
        pool.execute {
            try {
                val file = File(dir, "$z-$xx-$y.png")
                var bmp: Bitmap? = null
                if (file.exists() && System.currentTimeMillis() - file.lastModified() < 14L * 24 * 3600 * 1000) bmp = BitmapFactory.decodeFile(file.path)
                if (bmp == null) {
                    val c = URL("https://tile.openstreetmap.org/$z/$xx/$y.png").openConnection() as HttpURLConnection
                    c.setRequestProperty("User-Agent", USER_AGENT)
                    c.connectTimeout = 6000; c.readTimeout = 8000
                    val bytes = c.inputStream.use { it.readBytes() }
                    if (c.responseCode == 200) {
                        runCatching { file.writeBytes(bytes) }
                        bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    offline = false
                }
                if (bmp != null) { mem.put(k, bmp); main.post { loaded() } } else failed[k] = System.currentTimeMillis()
            } catch (e: Exception) {
                failed[k] = System.currentTimeMillis(); offline = true
                main.post { loaded() }
            } finally { loading -= k }
        }
        return null
    }

    /** Ota plitkadan bo'lak: [sub] — necha baravar kattalashtirilgan, [ox], [oy] — bo'lak o'rni. */
    class Part(val bmp: Bitmap, val sub: Int, val ox: Int, val oy: Int)

    /** Yangi plitka yuklanguncha: xotiradagi past zoomli plitkadan kattalashtirilgan bo'lak (bo'sh kvadrat o'rniga). */
    fun fallback(z: Int, x: Int, y: Int): Part? {
        for (dz in 1..4) {
            val zz = z - dz
            if (zz < 0) break
            val sub = 1 shl dz
            val n = 1 shl zz
            val px = Math.floorDiv(x, sub); val py = Math.floorDiv(y, sub)
            val b = mem.get(key(zz, ((px % n) + n) % n, py)) ?: continue
            return Part(b, sub, x - px * sub, y - py * sub)
        }
        return null
    }

    fun release() { pool.shutdownNow() }

    companion object {
        /** Ilova nomi (shaxsiy ma'lumotsiz) — OSM, Nominatim va OSRM siyosati talab qiladi. */
        const val USER_AGENT = "3DM1-v5/1.0 (Android game; car navigator)"
    }
}

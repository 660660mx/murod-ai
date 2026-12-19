package uz.m1.v5.kernel

/**
 * Oxirgi [windowMs] ichidagi hodisalar chastotasi (fps). Bitta oqimdan yoziladi,
 * istalgan oqimdan o'qiladi (taxminiy qiymat diagnostika uchun yetarli).
 */
class RateMeter(private val windowMs: Long = 1000, capacity: Int = 256) {
    private val times = LongArray(capacity)
    private var head = 0
    private var size = 0

    @Synchronized fun tick(nowMs: Long) {
        times[head] = nowMs
        head = (head + 1) % times.size
        if (size < times.size) size++
    }

    @Synchronized fun rate(nowMs: Long): Float {
        if (size == 0) return 0f
        var n = 0
        var oldest = nowMs
        for (i in 0 until size) {
            val t = times[(head - 1 - i + times.size) % times.size]
            if (nowMs - t > windowMs) break
            n++; oldest = t
        }
        if (n < 2) return n.toFloat() * 1000f / windowMs
        val span = (nowMs - oldest).coerceAtLeast(1)
        // n hodisa ≈ (n-1) oraliq; oyna to'lmagan bo'lsa ham to'g'ri qiymat beradi.
        return (n - 1) * 1000f / minOf(span, windowMs).toFloat()
    }
}

/** Oxirgi N ta kechikish o'lchovi: median va p95. */
class LatencyStats(capacity: Int = 120) {
    private val v = FloatArray(capacity)
    private var head = 0
    private var size = 0
    private val scratch = FloatArray(capacity)

    @Synchronized fun add(ms: Float) {
        v[head] = ms; head = (head + 1) % v.size
        if (size < v.size) size++
    }

    @Synchronized fun percentile(p: Float): Float {
        if (size == 0) return 0f
        System.arraycopy(v, 0, scratch, 0, size)
        java.util.Arrays.sort(scratch, 0, size)
        val idx = ((size - 1) * p).toInt().coerceIn(0, size - 1)
        return scratch[idx]
    }

    @Synchronized fun clear() { size = 0; head = 0 }
    val count @Synchronized get() = size
}

/** Ishonch qiymatini silliq ko'rsatish: topilmagan kadr 0 sifatida hisoblanadi. */
class ConfidenceMeter(private val alpha: Float = 0.12f) {
    @Volatile var value = 0f; private set
    fun add(score: Float?) { value += alpha * ((score ?: 0f) - value) }
    fun reset() { value = 0f }
}

/**
 * Asosiy oqim "qotishi"ni o'lchash: har ekran kadri oralig'i yoziladi.
 * [budgetMs] dan uzun kadr qotish hisoblanadi (60 Gs uchun 16.7 ms).
 */
class JankMeter(private val budgetMs: Float = 16.7f) {
    private var last = -1L
    private val recent = LatencyStats(240)
    @Volatile var janks = 0; private set
    @Volatile var worstMs = 0f; private set

    fun frame(nowNanos: Long) {
        if (last > 0) {
            val ms = (nowNanos - last) / 1_000_000f
            // 3× byudjetdan katta tanaffus (ilova fonda bo'lgan) hisobga olinmaydi.
            if (ms < 250f) {
                recent.add(ms)
                if (ms > budgetMs * 1.5f) janks++
                if (ms > worstMs) worstMs = ms
            }
        }
        last = nowNanos
    }

    fun p95() = recent.percentile(0.95f)
    fun pause() { last = -1 }
    fun resetCounters() { janks = 0; worstMs = 0f }
}

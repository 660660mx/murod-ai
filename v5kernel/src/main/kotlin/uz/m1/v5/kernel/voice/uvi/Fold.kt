package uz.m1.v5.kernel.voice.uvi

import uz.m1.v5.kernel.voice.UzText

/**
 * So'zni taqqoslash uchun "buklash": tanib olgich va talaffuzdagi farqlar bir xil shaklga keladi.
 *  - x/h, q/k, g'/g, o'/u, ' belgilar, ikki harf → bitta, y/i so'z oxirida;
 *  - keng tarqalgan qo'shimchalar olib tashlanadi (ni, ga, dan, ning, lar, ingiz, gin, sin, ...).
 * Natija faqat solishtirish uchun, foydalanuvchiga ko'rsatilmaydi.
 */
object Fold {
    private val suffixes = listOf(
        "laringizni", "laringiz", "ingizni", "ingizga", "ingizda",
        "larini", "larni", "larga", "lardan", "larda", "ingiz", "imizni", "imiz", "ning", "dagi", "gacha",
        "sizmi", "ganmi", "yapti", "ayapti", "moqda", "ishni", "ishga", "ishda", "gin", "ing", "sin", "ngiz",
        "chi", "mi", "dan", "lar", "ni", "ga", "da",
    ).distinct().sortedByDescending { it.length }

    /** Tovush jihatdan yaqin harflarni bitta qilish. */
    fun phon(w: String): String {
        val s = StringBuilder(w.length)
        var i = 0
        val t = w.replace("o'", "u").replace("g'", "g").replace("'", "")
            .replace("sh", "S").replace("ch", "C").replace("ng", "N")
        while (i < t.length) {
            var c = t[i]
            c = when (c) { 'h' -> 'x'; 'q' -> 'k'; 'w' -> 'v'; 'j' -> 'j'; else -> c }
            if (s.isEmpty() || s[s.length - 1] != c) s.append(c)
            i++
        }
        return s.toString()
    }

    /** O'zak: qo'shimchalarni ehtiyotkorlik bilan kesish (o'zak kamida 3 harf qoladi). */
    fun stem(w: String): String {
        var s = w
        repeat(2) {
            val suf = suffixes.firstOrNull { s.length - it.length >= 3 && s.endsWith(it) } ?: return@repeat
            s = s.dropLast(suf.length)
        }
        return s
    }

    private val keys = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val sims = java.util.concurrent.ConcurrentHashMap<String, Float>()

    fun key(w: String): String = keys[w] ?: phon(stem(w)).also { if (keys.size < 20000) keys[w] = it }

    /**
     * Ikki so'z o'xshashligi 0..1. Aniq yoki o'zak bir xil = 1; bir-birining boshi = 0.9;
     * aks holda tahrir masofasi va harf juftliklari (Dice) aralashmasi.
     */
    fun similarity(a: String, b: String): Float {
        if (a == b) return 1f
        val ck = a + "\u0000" + b
        sims[ck]?.let { return it }
        val v = similarityRaw(a, b)
        if (sims.size > 200_000) sims.clear()
        sims[ck] = v
        return v
    }

    private fun similarityRaw(a: String, b: String): Float {
        val ka = key(a); val kb = key(b)
        if (ka == kb) return 1f
        val shorter = minOf(ka.length, kb.length).toFloat()
        // Biri ikkinchisining boshi ("baland" ~ "balandroq"), lekin juda qisqa bosh emas ("ovoz" ≠ "ovozsiz").
        if (ka.length >= 3 && kb.length >= 3 && shorter / maxOf(ka.length, kb.length) >= 0.6f && (ka.startsWith(kb) || kb.startsWith(ka))) {
            return (0.78f + 0.17f * shorter / maxOf(ka.length, kb.length)).coerceAtMost(0.95f)
        }
        val maxLen = maxOf(ka.length, kb.length)
        if (maxLen == 0) return 0f
        val lev = 1f - UzText.distance(ka, kb).toFloat() / maxLen
        val dice = dice(ka, kb)
        val v = maxOf(lev, dice * 0.95f)
        // Juda qisqa so'zlarda bitta harf farqi butunlay boshqa so'z: qattiqroq.
        return if (maxLen <= 3) (if (lev >= 0.99f) 1f else v * 0.6f) else v
    }

    private fun dice(a: String, b: String): Float {
        if (a.length < 2 || b.length < 2) return 0f
        val ba = HashMap<String, Int>()
        for (i in 0 until a.length - 1) ba.merge(a.substring(i, i + 2), 1, Int::plus)
        var hit = 0
        for (i in 0 until b.length - 1) {
            val k = b.substring(i, i + 2)
            val n = ba[k] ?: 0
            if (n > 0) { hit++; ba[k] = n - 1 }
        }
        return 2f * hit / (a.length - 1 + b.length - 1)
    }
}

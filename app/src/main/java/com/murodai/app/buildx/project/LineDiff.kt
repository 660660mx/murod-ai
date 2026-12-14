package com.murodai.app.buildx.project

enum class DiffOp { SAME, ADD, DEL }
data class DiffLine(val op: DiffOp, val text: String, val oldNo: Int?, val newNo: Int?)

/** Qatorma-qator farq (LCS). Patch ko'rinishi va o'zgarishlarni tekshirish uchun. Sof funksiya. */
object LineDiff {
    const val MAX_CELLS = 4_000_000L

    fun diff(old: String, new: String): List<DiffLine> {
        val a = old.split('\n'); val b = new.split('\n')
        // Umumiy bosh va oxirni kesib, jadvalni kichraytiramiz.
        var pre = 0
        while (pre < a.size && pre < b.size && a[pre] == b[pre]) pre++
        var suf = 0
        while (suf < a.size - pre && suf < b.size - pre && a[a.size - 1 - suf] == b[b.size - 1 - suf]) suf++
        val am = a.subList(pre, a.size - suf); val bm = b.subList(pre, b.size - suf)
        val out = ArrayList<DiffLine>()
        for (i in 0 until pre) out += DiffLine(DiffOp.SAME, a[i], i + 1, i + 1)
        if (am.size.toLong() * bm.size > MAX_CELLS) {
            am.forEachIndexed { i, s -> out += DiffLine(DiffOp.DEL, s, pre + i + 1, null) }
            bm.forEachIndexed { i, s -> out += DiffLine(DiffOp.ADD, s, null, pre + i + 1) }
        } else {
            val n = am.size; val m = bm.size
            val lcs = Array(n + 1) { IntArray(m + 1) }
            for (i in n - 1 downTo 0) for (j in m - 1 downTo 0)
                lcs[i][j] = if (am[i] == bm[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
            var i = 0; var j = 0
            while (i < n || j < m) {
                when {
                    i < n && j < m && am[i] == bm[j] -> { out += DiffLine(DiffOp.SAME, am[i], pre + i + 1, pre + j + 1); i++; j++ }
                    j < m && (i == n || lcs[i][j + 1] >= lcs[i + 1][j]) -> { out += DiffLine(DiffOp.ADD, bm[j], null, pre + j + 1); j++ }
                    else -> { out += DiffLine(DiffOp.DEL, am[i], pre + i + 1, null); i++ }
                }
            }
        }
        for (k in 0 until suf) out += DiffLine(DiffOp.SAME, a[a.size - suf + k], a.size - suf + k + 1, b.size - suf + k + 1)
        return out
    }

    data class Stats(val added: Int, val removed: Int)
    fun stats(d: List<DiffLine>) = Stats(d.count { it.op == DiffOp.ADD }, d.count { it.op == DiffOp.DEL })

    /** Faqat o'zgargan joylar atrofida [context] qator bilan qisqa ko'rinish. */
    fun compact(d: List<DiffLine>, context: Int = 3): List<DiffLine?> {
        val keep = BooleanArray(d.size)
        d.forEachIndexed { i, l -> if (l.op != DiffOp.SAME) for (k in maxOf(0, i - context)..minOf(d.lastIndex, i + context)) keep[k] = true }
        val out = ArrayList<DiffLine?>()
        var gap = false
        d.forEachIndexed { i, l -> if (keep[i]) { out += l; gap = false } else if (!gap) { out += null; gap = true } }
        return out
    }
}

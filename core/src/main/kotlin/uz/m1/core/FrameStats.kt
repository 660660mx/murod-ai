package uz.m1.core

/** So'nggi bir soniyadagi kadrlar va o'rtacha kechikish. */
class FrameStats(private val windowMs: Long = 1000) {
    private val frames = ArrayDeque<Pair<Long, Long>>()

    fun add(nowMs: Long, latencyMs: Long) {
        frames.addLast(nowMs to latencyMs)
        trim(nowMs)
    }

    fun fps(nowMs: Long): Int { trim(nowMs); return (frames.size * 1000 / windowMs).toInt() }
    fun latencyMs(): Int = if (frames.isEmpty()) 0 else frames.sumOf { it.second }.div(frames.size).toInt()
    fun clear() = frames.clear()

    private fun trim(nowMs: Long) {
        while (frames.isNotEmpty() && nowMs - frames.first().first >= windowMs) frames.removeFirst()
    }
}

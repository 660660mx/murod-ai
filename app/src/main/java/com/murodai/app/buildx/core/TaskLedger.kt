package com.murodai.app.buildx.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Vazifaning haqiqiy holati (master prompt 2.3). */
enum class TaskStatus(val title: String, val terminal: Boolean = false) {
    PENDING("Kutmoqda"),
    PLANNING("Rejalashtirilmoqda"),
    RESEARCHING("O'rganilmoqda"),
    EXECUTING("Bajarilmoqda"),
    WAITING("Bog'liqlikni kutmoqda"),
    TESTING("Sinovda"),
    REPAIRING("Tuzatilmoqda"),
    VERIFIED("Tasdiqlandi", terminal = true),
    FAILED("Xato", terminal = true),
    BLOCKED("To'silgan"),
    CANCELLED("Bekor qilindi", terminal = true),
}

data class LedgerTask(
    val id: String,
    val title: String,
    /** Ish hajmi bahosi (1 = kichik). Progress shu og'irlik bilan hisoblanadi. */
    val weight: Int = 1,
    val dependsOn: List<String> = emptyList(),
    val status: TaskStatus = TaskStatus.PENDING,
    val note: String = "",
    /** Tasdiq dalili: test natijasi, build log, fayl diff va h.k. VERIFIED uchun majburiy. */
    val evidence: String = "",
    val updatedAt: Long = 0,
)

class LedgerException(message: String) : IllegalStateException(message)

/**
 * Jonli vazifalar daftari. Qoidalar:
 *  - VERIFIED faqat dalil (evidence) bilan qo'yiladi — soxta "tayyor" yo'q.
 *  - Bog'liqliklari VERIFIED bo'lmagan vazifa EXECUTING'ga o'ta olmaydi (WAITING bo'ladi).
 *  - Progress = tasdiqlangan og'irlik / bekor qilinmagan umumiy og'irlik. Sun'iy foiz yo'q.
 */
class TaskLedger(private val clock: () -> Long = System::currentTimeMillis) {
    private val _tasks = MutableStateFlow<List<LedgerTask>>(emptyList())
    val tasks: StateFlow<List<LedgerTask>> = _tasks.asStateFlow()
    private val lock = Any()

    fun add(task: LedgerTask) = synchronized(lock) {
        if (_tasks.value.any { it.id == task.id }) throw LedgerException("Vazifa allaqachon bor: ${task.id}")
        val unknown = task.dependsOn.filter { d -> _tasks.value.none { it.id == d } }
        if (unknown.isNotEmpty()) throw LedgerException("Noma'lum bog'liqlik: ${unknown.joinToString()}")
        _tasks.value = _tasks.value + task.copy(updatedAt = clock())
    }

    fun get(id: String): LedgerTask? = _tasks.value.firstOrNull { it.id == id }

    /** Holatni o'zgartiradi. Qaytaradi: haqiqatda qo'yilgan holat (bog'liqlik tayyor bo'lmasa WAITING). */
    fun transition(id: String, to: TaskStatus, note: String = "", evidence: String = ""): TaskStatus = synchronized(lock) {
        val t = get(id) ?: throw LedgerException("Vazifa topilmadi: $id")
        if (t.status.terminal && to != t.status) throw LedgerException("${t.title}: yakunlangan vazifani o'zgartirib bo'lmaydi (${t.status.title})")
        if (to == TaskStatus.VERIFIED && evidence.isBlank() && t.evidence.isBlank()) {
            throw LedgerException("${t.title}: dalilsiz 'Tasdiqlandi' qo'yib bo'lmaydi")
        }
        val actual = if (to == TaskStatus.EXECUTING && !depsVerified(t)) TaskStatus.WAITING else to
        replace(t.copy(status = actual, note = note.ifBlank { t.note }, evidence = evidence.ifBlank { t.evidence }, updatedAt = clock()))
        actual
    }

    /** Bajarishga tayyor vazifalar: bog'liqliklari tasdiqlangan va o'zi hali boshlanmagan/kutayotgan. */
    fun ready(): List<LedgerTask> = _tasks.value.filter {
        (it.status == TaskStatus.PENDING || it.status == TaskStatus.WAITING) && depsVerified(it)
    }

    fun progress(): Progress = Progress.of(_tasks.value)

    fun clear() = synchronized(lock) { _tasks.value = emptyList() }

    private fun depsVerified(t: LedgerTask) = t.dependsOn.all { d -> get(d)?.status == TaskStatus.VERIFIED }

    private fun replace(t: LedgerTask) { _tasks.value = _tasks.value.map { if (it.id == t.id) t else it } }
}

data class Progress(val verifiedWeight: Int, val totalWeight: Int, val counts: Map<TaskStatus, Int>) {
    /** 0..100 yoki vazifa bo'lmasa null (ko'rsatiladigan foiz yo'q). */
    val percent: Int? get() = if (totalWeight == 0) null else verifiedWeight * 100 / totalWeight

    companion object {
        fun of(tasks: List<LedgerTask>): Progress {
            val active = tasks.filter { it.status != TaskStatus.CANCELLED }
            return Progress(
                verifiedWeight = active.filter { it.status == TaskStatus.VERIFIED }.sumOf { it.weight.coerceAtLeast(1) },
                totalWeight = active.sumOf { it.weight.coerceAtLeast(1) },
                counts = tasks.groupingBy { it.status }.eachCount(),
            )
        }
    }
}

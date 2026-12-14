package com.murodai.app.buildx.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EventLevel { INFO, WARN, ERROR }

/** Ilova ichidagi bitta haqiqiy hodisa. source: "ai", "agent", "browser", "build", "test", "system"... */
data class AppEvent(
    val time: Long,
    val source: String,
    val level: EventLevel,
    val message: String,
    /** Dashboard'dan bosilganda ochiladigan bo'lim (Routes.*), bo'lmasa null. */
    val route: String? = null,
)

/** Hodisalar soni bo'yicha xulosa (dashboard uchun). */
data class EventStats(val total: Int, val warnings: Int, val errors: Int, val bySource: Map<String, Int>)

/**
 * Yagona hodisalar shinasi. Barcha modullar shu yerga yozadi, dashboard va tavsiyalar shu yerdan o'qiydi.
 * Oxirgi [capacity] ta hodisa xotirada saqlanadi (halqa bufer). Sof Kotlin — unit-test qilinadi.
 */
class EventBus(private val capacity: Int = 500, private val clock: () -> Long = System::currentTimeMillis) {
    private val _stream = MutableSharedFlow<AppEvent>(extraBufferCapacity = 64)
    val stream: SharedFlow<AppEvent> = _stream.asSharedFlow()

    private val _recent = MutableStateFlow<List<AppEvent>>(emptyList())
    val recent: StateFlow<List<AppEvent>> = _recent.asStateFlow()

    private val lock = Any()

    fun emit(source: String, level: EventLevel, message: String, route: String? = null): AppEvent {
        val e = AppEvent(clock(), source, level, Redactor.redact(message), route)
        synchronized(lock) { _recent.value = (listOf(e) + _recent.value).take(capacity) }
        _stream.tryEmit(e)
        return e
    }

    fun info(source: String, message: String, route: String? = null) = emit(source, EventLevel.INFO, message, route)
    fun warn(source: String, message: String, route: String? = null) = emit(source, EventLevel.WARN, message, route)
    fun error(source: String, message: String, route: String? = null) = emit(source, EventLevel.ERROR, message, route)

    fun clear() = synchronized(lock) { _recent.value = emptyList() }

    fun stats(sinceMs: Long = 0): EventStats {
        val list = _recent.value.filter { it.time >= sinceMs }
        return EventStats(
            total = list.size,
            warnings = list.count { it.level == EventLevel.WARN },
            errors = list.count { it.level == EventLevel.ERROR },
            bySource = list.groupingBy { it.source }.eachCount(),
        )
    }
}

/**
 * Log va hodisalardan sirlarni olib tashlaydi: API kalitlar, Bearer tokenlar, parollar.
 * Kalit hech qachon dashboard, log yoki AI kontekstiga tushmasligi kerak.
 */
object Redactor {
    private val patterns = listOf(
        Regex("(?i)(bearer\\s+)[A-Za-z0-9._\\-]{8,}") to "$1***",
        Regex("(?i)((?:api[_-]?key|x-api-key|token|password|parol|secret)\\s*[=:]\\s*)[^\\s&\"',]+") to "$1***",
        Regex("\\bsk-[A-Za-z0-9_\\-]{10,}") to "sk-***",
        Regex("\\bAIza[0-9A-Za-z_\\-]{20,}") to "AIza***",
        Regex("([?&](?:key|api_key|token)=)[^&\\s]+") to "$1***",
    )

    fun redact(text: String): String = patterns.fold(text) { acc, (re, rep) -> acc.replace(re, rep) }
}

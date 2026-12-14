package com.murodai.app.buildx.ai

/** Vazifa turi → kerakli imkoniyatlar (master prompt 3.3). */
enum class TaskKind(val title: String, val needs: Set<Capability>, val prefers: Set<Capability> = emptySet()) {
    CHAT("Suhbat", setOf(Capability.TEXT)),
    ARCHITECTURE("Arxitektura", setOf(Capability.TEXT), setOf(Capability.REASONING, Capability.LONG_CONTEXT)),
    CODE("Kod yozish", setOf(Capability.TEXT), setOf(Capability.CODE)),
    DEBUG("Xato tuzatish", setOf(Capability.TEXT), setOf(Capability.CODE, Capability.REASONING)),
    REVIEW("Mustaqil tekshiruv", setOf(Capability.TEXT), setOf(Capability.CODE, Capability.REASONING)),
    DOCS("Hujjat", setOf(Capability.TEXT), setOf(Capability.LONG_CONTEXT)),
    UI_DESIGN("UI dizayn", setOf(Capability.TEXT), setOf(Capability.VISION, Capability.CODE)),
    IMAGE_ANALYSIS("Rasm tahlili", setOf(Capability.VISION)),
    STRUCTURED("JSON natija", setOf(Capability.TEXT), setOf(Capability.STRUCTURED)),
}

/** Bitta model bo'yicha O'LCHANGAN statistika. */
data class ModelStats(
    val calls: Int = 0,
    val failures: Int = 0,
    val consecutiveFailures: Int = 0,
    val totalLatencyMs: Long = 0,
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    /** Tokenlar soni noma'lum bo'lgan chaqiriqlar (provayder qaytarmagan). */
    val callsWithoutUsage: Int = 0,
    val lastError: String? = null,
    val lastCallAt: Long = 0,
    val circuitOpenUntil: Long = 0,
) {
    val successes get() = calls - failures
    val avgLatencyMs: Long? get() = if (successes > 0) totalLatencyMs / successes else null
    /** Laplace silliqlashi bilan muvaffaqiyat ulushi (yangi modelni 0 yoki 1 deb hisoblamaslik uchun). */
    val smoothedSuccess: Double get() = (successes + 1.0) / (calls + 2.0)

    fun onSuccess(latencyMs: Long, inTok: Int?, outTok: Int?, now: Long) = copy(
        calls = calls + 1, consecutiveFailures = 0, totalLatencyMs = totalLatencyMs + latencyMs,
        inputTokens = inputTokens + (inTok ?: 0), outputTokens = outputTokens + (outTok ?: 0),
        callsWithoutUsage = callsWithoutUsage + if (inTok == null && outTok == null) 1 else 0,
        lastCallAt = now, circuitOpenUntil = 0,
    )

    fun onFailure(error: String, now: Long): ModelStats {
        val cf = consecutiveFailures + 1
        // 3 ta ketma-ket xatodan keyin model vaqtincha chetlatiladi: 30s, 60s, ... maksimal 10 daqiqa.
        val open = if (cf >= CIRCUIT_THRESHOLD) now + (30_000L * (1L shl (cf - CIRCUIT_THRESHOLD).coerceAtMost(4))).coerceAtMost(600_000L) else 0L
        return copy(calls = calls + 1, failures = failures + 1, consecutiveFailures = cf, lastError = error, lastCallAt = now, circuitOpenUntil = open)
    }

    fun costUsd(p: ModelProfile): Double? {
        val i = p.inputPricePerM ?: return null
        val o = p.outputPricePerM ?: return null
        return (inputTokens * i + outputTokens * o) / 1_000_000.0
    }

    companion object { const val CIRCUIT_THRESHOLD = 3 }
}

data class RouteDecision(val model: ModelProfile, val reason: String, val fallbacks: List<ModelProfile>)

/**
 * Model tanlovchi. Faqat e'lon qilingan imkoniyat va o'lchangan natijalarga tayanadi.
 * Tartib: majburiy imkoniyatlar → ochiq "circuit" → afzal imkoniyatlar soni → muvaffaqiyat ulushi → tezlik.
 */
object ModelRouter {
    fun route(
        task: TaskKind,
        models: List<ModelProfile>,
        providers: List<ProviderConfig>,
        stats: Map<String, ModelStats>,
        now: Long,
        exclude: Set<String> = emptySet(),
    ): RouteDecision? {
        val usableProviders = providers.filter { it.enabled && (it.auth == AuthType.NONE || it.keyCount > 0) }.map { it.id }.toSet()
        val candidates = models.filter {
            it.enabled && it.id !in exclude && it.providerId in usableProviders && it.capabilities.containsAll(task.needs) &&
                (!it.reviewerOnly || task == TaskKind.REVIEW)
        }
        if (candidates.isEmpty()) return null
        val ranked = candidates.sortedWith(
            compareBy<ModelProfile> { (stats[it.id]?.circuitOpenUntil ?: 0L) > now }
                .thenByDescending { m -> task.prefers.count { it in m.capabilities } }
                .thenByDescending { stats[it.id]?.smoothedSuccess ?: 0.5 }
                .thenBy { stats[it.id]?.avgLatencyMs ?: Long.MAX_VALUE },
        )
        val best = ranked.first()
        val s = stats[best.id]
        val reason = buildString {
            append("${task.title}: ")
            val pref = task.prefers.filter { it in best.capabilities }
            append(if (pref.isEmpty()) "majburiy imkoniyatlar mos" else "afzal: " + pref.joinToString { it.title })
            if (s != null && s.calls > 0) append(" · o'lchangan: ${s.successes}/${s.calls} muvaffaqiyat")
            s?.avgLatencyMs?.let { append(", ~${it} ms") }
            if ((s?.circuitOpenUntil ?: 0L) > now) append(" · ogohlantirish: boshqa mos model yo'q, vaqtincha chetlatilgan model")
        }
        return RouteDecision(best, reason, ranked.drop(1))
    }

    /** Mustaqil tekshiruvchi: asosiy modeldan boshqa provayderdagi model afzal (bir model o'zini tekshirmasin). */
    fun reviewer(primary: ModelProfile, models: List<ModelProfile>, providers: List<ProviderConfig>, stats: Map<String, ModelStats>, now: Long): ModelProfile? {
        val other = route(TaskKind.REVIEW, models.filter { it.providerId != primary.providerId }, providers, stats, now)
        return other?.model ?: route(TaskKind.REVIEW, models, providers, stats, now, exclude = setOf(primary.id))?.model
    }
}

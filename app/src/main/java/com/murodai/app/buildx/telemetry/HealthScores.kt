package com.murodai.app.buildx.telemetry

/**
 * Dashboard uchun xom, O'LCHANGAN ma'lumotlar. null = bu qurilmada o'lchab bo'lmaydi ("Mavjud emas").
 * Android'ga bog'liq emas — skorlar va tavsiyalar unit-test qilinadi.
 */
data class TelemetrySnapshot(
    val takenAt: Long,
    // Qurilma
    val totalRamMb: Long?,
    val availRamMb: Long?,
    val lowMemory: Boolean,
    val appHeapUsedMb: Long?,
    val appHeapMaxMb: Long?,
    val freeStorageMb: Long?,
    val appStorageMb: Long?,
    val thermalStatus: Int?,
    val batteryPercent: Int?,
    val charging: Boolean,
    val networkAvailable: Boolean,
    /** Jarayon CPU vaqti ulushi (0..100, barcha yadrolar bo'yicha), o'lchanmagan bo'lsa null. */
    val processCpuPercent: Double?,
    // Ilova
    val uptimeMs: Long,
    val lastCrash: String?,
    val errorsLastHour: Int,
    val warningsLastHour: Int,
    // AI
    val providersTotal: Int,
    val providersUsable: Int,
    val modelsTotal: Int,
    val modelsEnabled: Int,
    val aiCalls: Int,
    val aiFailures: Int,
    val aiFallbacks: Int,
    val aiAvgLatencyMs: Long?,
    val modelsWithOpenCircuit: Int,
    val localModelReady: Boolean,
    val localModelName: String?,
    // Vazifalar
    val tasksTotal: Int,
    val tasksVerified: Int,
    val tasksFailed: Int,
    val tasksBlocked: Int,
    val tasksActive: Int,
    // Xavfsizlik
    val secretStoreOk: Boolean,
    val keysStored: Int,
)

enum class ScoreKind { MEASURED, ESTIMATED }

/** Bitta skor: qiymat (yoki null), formula matni va qaysi ma'lumotga tayangani. */
data class HealthScore(val title: String, val value: Int?, val kind: ScoreKind, val formula: String, val evidence: String)

/**
 * Har bir skor alohida va hujjatlashtirilgan (master prompt 10.3). Bog'liq bo'lmagan o'lchovlar
 * bitta "universal foiz"ga qo'shilmaydi.
 */
object HealthScores {

    fun all(t: TelemetrySnapshot): List<HealthScore> = listOf(stability(t), aiAvailability(t), taskCompleteness(t), resources(t), security(t))

    fun stability(t: TelemetrySnapshot): HealthScore {
        // 100 dan: har bir xato −10, ogohlantirish −2 (oxirgi 1 soat), saqlangan crash −30. 0 dan past emas.
        val v = (100 - t.errorsLastHour * 10 - t.warningsLastHour * 2 - (if (t.lastCrash != null) 30 else 0)).coerceIn(0, 100)
        return HealthScore(
            "Ilova barqarorligi", v, ScoreKind.MEASURED,
            "100 − 10×xato − 2×ogohlantirish (1 soat) − 30 (oxirgi crash bo'lsa)",
            "${t.errorsLastHour} xato, ${t.warningsLastHour} ogohlantirish" + (if (t.lastCrash != null) ", crash qayd etilgan" else ""),
        )
    }

    fun aiAvailability(t: TelemetrySnapshot): HealthScore {
        if (t.providersTotal == 0 && !t.localModelReady) {
            return HealthScore("AI xizmatlari", null, ScoreKind.MEASURED, "—", "Hech qanday provayder yoki lokal model ulanmagan")
        }
        // Ishlatsa bo'ladigan manbalar ulushi (lokal model ham bitta manba) × chaqiriqlar muvaffaqiyati (bo'lsa).
        val sources = t.providersTotal + if (t.localModelReady) 1 else 0
        val usable = t.providersUsable + if (t.localModelReady) 1 else 0
        val share = usable.toDouble() / sources.coerceAtLeast(1)
        val success = if (t.aiCalls > 0) (t.aiCalls - t.aiFailures).toDouble() / t.aiCalls else null
        val v = ((if (success != null) share * success else share) * 100).toInt()
        return HealthScore(
            "AI xizmatlari", v, ScoreKind.MEASURED,
            "tayyor manbalar / jami manbalar" + if (success != null) " × muvaffaqiyatli chaqiriqlar ulushi" else "",
            "$usable/$sources manba tayyor" + (if (success != null) ", ${t.aiCalls - t.aiFailures}/${t.aiCalls} chaqiriq muvaffaqiyatli" else ", hali chaqiriq yo'q"),
        )
    }

    fun taskCompleteness(t: TelemetrySnapshot): HealthScore =
        if (t.tasksTotal == 0) HealthScore("Vazifalar bajarilishi", null, ScoreKind.MEASURED, "—", "Daftarda vazifa yo'q")
        else HealthScore(
            "Vazifalar bajarilishi", t.tasksVerified * 100 / t.tasksTotal, ScoreKind.MEASURED,
            "dalil bilan tasdiqlangan / jami (soni bo'yicha)",
            "${t.tasksVerified}/${t.tasksTotal} tasdiqlangan, ${t.tasksFailed} xato, ${t.tasksBlocked} to'silgan",
        )

    fun resources(t: TelemetrySnapshot): HealthScore {
        val ram = if (t.totalRamMb != null && t.availRamMb != null && t.totalRamMb > 0) t.availRamMb.toDouble() / t.totalRamMb else null
        val heap = if (t.appHeapUsedMb != null && t.appHeapMaxMb != null && t.appHeapMaxMb > 0) 1 - t.appHeapUsedMb.toDouble() / t.appHeapMaxMb else null
        val parts = listOfNotNull(ram, heap)
        if (parts.isEmpty()) return HealthScore("Resurslar", null, ScoreKind.MEASURED, "—", "RAM o'lchab bo'lmadi")
        var v = parts.minOrNull()!! * 100 * 2 // bo'sh 50%+ = 100
        if (t.lowMemory) v = minOf(v, 20.0)
        if ((t.thermalStatus ?: 0) >= 3) v = minOf(v, 30.0)
        if (t.freeStorageMb != null && t.freeStorageMb < 1024) v = minOf(v, 40.0)
        return HealthScore(
            "Resurslar", v.toInt().coerceIn(0, 100), ScoreKind.MEASURED,
            "min(bo'sh RAM ulushi, bo'sh heap ulushi)×200, chegaralar: lowMemory→20, qizish≥3→30, xotira<1GB→40",
            listOfNotNull(
                ram?.let { "bo'sh RAM ${(it * 100).toInt()}%" }, heap?.let { "bo'sh heap ${(it * 100).toInt()}%" },
                t.freeStorageMb?.let { "xotira ${it / 1024} GB bo'sh" },
            ).joinToString(", "),
        )
    }

    fun security(t: TelemetrySnapshot): HealthScore {
        // Tekshiruvlar: Keystore ishlayapti; kalitlar faqat shifrlangan omborda (har doim shunday saqlanadi).
        val checks = listOf(t.secretStoreOk to "Keystore shifrlash ishlaydi")
        val passed = checks.count { it.first }
        return HealthScore(
            "Xavfsizlik tekshiruvlari", passed * 100 / checks.size, ScoreKind.MEASURED,
            "o'tgan tekshiruvlar / jami tekshiruvlar",
            checks.joinToString { (ok, name) -> (if (ok) "✓ " else "✗ ") + name } + " · ${t.keysStored} kalit shifrlangan",
        )
    }
}

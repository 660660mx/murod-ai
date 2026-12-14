package com.murodai.app.buildx.telemetry

import com.murodai.app.buildx.ai.ModelProfile
import com.murodai.app.buildx.ai.ModelStats
import com.murodai.app.buildx.ai.ProviderConfig

enum class Priority(val title: String) { CRITICAL("Kritik"), HIGH("Yuqori"), MEDIUM("O'rta"), LOW("Past") }

/** Master prompt 10.4: har bir tavsiyada holat, dalil, ta'sir, ustuvorlik, yechim, harakat va tekshirish usuli bor. */
data class Recommendation(
    val id: String,
    val condition: String,
    val evidence: String,
    val impact: String,
    val priority: Priority,
    val solution: String,
    val effort: String?,
    /** Xavfsiz bajarish: qaysi bo'limni ochish kerak (Routes.*). */
    val actionRoute: String?,
    val actionLabel: String?,
    val verification: String,
)

/** Qoidaga asoslangan tavsiyalar. Har bir qoida faqat haqiqiy telemetriya bo'yicha ishga tushadi. */
object RecommendationEngine {
    const val ROUTE_MODELS = "modelcenter"
    const val ROUTE_AIHUB = "aihub"
    const val ROUTE_LEDGER = "dashboard"
    const val ROUTE_SETTINGS = "settings"

    fun evaluate(
        t: TelemetrySnapshot,
        providers: List<ProviderConfig> = emptyList(),
        models: List<ModelProfile> = emptyList(),
        stats: Map<String, ModelStats> = emptyMap(),
    ): List<Recommendation> {
        val out = mutableListOf<Recommendation>()

        if (t.lastCrash != null) out += Recommendation(
            "crash", "Ilova oldingi ishga tushishda yiqilgan", t.lastCrash.take(300),
            "Foydalanuvchi ishi yo'qolishi mumkin", Priority.CRITICAL,
            "Crash matnini AI agentga berib, sababini toping; tuzatilgach yozuvni tozalang", "15–60 daq",
            null, null, "Qayta ishga tushiring: crash yozuvi yangilanmasligi kerak",
        )

        if (t.providersUsable == 0 && !t.localModelReady) out += Recommendation(
            "no_ai", "Hech qanday AI tayyor emas", "${t.providersTotal} provayder, ${t.providersUsable} tayyor; lokal model yuklanmagan",
            "Agent, Prompt-to-Product va kod generatsiyasi ishlamaydi", Priority.CRITICAL,
            "Model markazida provayder va kalit qo'shing yoki lokal GGUF model yuklang", "5 daq",
            ROUTE_MODELS, "Model markazi", "Model markazida «Ulanishni sinash» muvaffaqiyatli bo'lishi",
        )

        providers.filter { it.enabled && it.keyCount == 0 && it.auth.name != "NONE" }.forEach { p ->
            out += Recommendation(
                "nokey_${p.id}", "${p.name}: kalit yo'q", "Provayder yoqilgan, lekin shifrlangan omborda kalit 0 ta",
                "Bu provayder modellari marshrutlashda ishlatilmaydi", Priority.MEDIUM,
                "Kalit qo'shing yoki provayderni o'chiring", "2 daq", ROUTE_MODELS, "Provayderni ochish",
                "Kalit qo'shilgach provayder «tayyor» holatiga o'tadi",
            )
        }

        models.forEach { m ->
            val s = stats[m.id] ?: return@forEach
            if (s.circuitOpenUntil > t.takenAt) out += Recommendation(
                "circuit_${m.id}", "${m.displayName} vaqtincha chetlatildi",
                "${s.consecutiveFailures} marta ketma-ket xato. Oxirgisi: ${s.lastError?.take(160)}",
                "So'rovlar zaxira modellarga yo'naltirilmoqda (sekinroq yoki qimmatroq bo'lishi mumkin)", Priority.HIGH,
                "Kalit limitini, model nomini va base URL'ni tekshiring; kerak bo'lsa yana kalit qo'shing", "5 daq",
                ROUTE_MODELS, "Modelni tekshirish", "«Ulanishni sinash» muvaffaqiyatli va ketma-ket xatolar 0",
            )
            else if (s.calls >= 5 && s.smoothedSuccess < 0.7) out += Recommendation(
                "flaky_${m.id}", "${m.displayName} tez-tez xato bermoqda", "${s.failures}/${s.calls} chaqiriq xato",
                "Javoblar kechikadi, zaxiraga o'tishlar ko'payadi", Priority.MEDIUM,
                "Boshqa model qo'shing yoki bu modelni o'chiring", "5 daq", ROUTE_MODELS, "Model markazi",
                "Keyingi 10 chaqiriqda xatolar ulushi < 30%",
            )
        }

        if (t.modelsEnabled == 1 && t.providersUsable >= 1) out += Recommendation(
            "single_model", "Faqat bitta model yoqilgan", "Yoqilgan modellar: ${t.modelsEnabled}",
            "Limit yoki uzilishda zaxira yo'q; mustaqil kod tekshiruvi (reviewer) imkonsiz", Priority.LOW,
            "Boshqa provayderdan ikkinchi model qo'shing", "5 daq", ROUTE_MODELS, "Model qo'shish",
            "Marshrutlash qarorida zaxira modellar ro'yxati bo'sh emas",
        )

        if (t.lowMemory) out += Recommendation(
            "low_mem", "Qurilmada operativ xotira kam (lowMemory)", "Bo'sh RAM: ${t.availRamMb ?: "?"} MB / ${t.totalRamMb ?: "?"} MB",
            "Lokal model va brauzer jarayonlari tizim tomonidan to'xtatilishi mumkin", Priority.HIGH,
            if (t.localModelReady) "Lokal modelni (${t.localModelName}) bo'shating yoki kichikroq model tanlang" else "Fon ilovalarini yoping",
            "1 daq", if (t.localModelReady) ROUTE_AIHUB else null, if (t.localModelReady) "Lokal modellar" else null,
            "Dashboard'da lowMemory holati yo'qoladi",
        )

        val heapShare = if (t.appHeapUsedMb != null && t.appHeapMaxMb != null && t.appHeapMaxMb > 0) t.appHeapUsedMb.toDouble() / t.appHeapMaxMb else null
        if (heapShare != null && heapShare > 0.85) out += Recommendation(
            "heap", "Ilova heap xotirasi deyarli to'lgan", "${t.appHeapUsedMb}/${t.appHeapMaxMb} MB",
            "OutOfMemory crash xavfi", Priority.HIGH, "Katta suhbat/loyihalarni yoping, ilovani qayta ishga tushiring", "1 daq",
            null, null, "Heap ulushi 70% dan past",
        )

        if ((t.thermalStatus ?: 0) >= 3) out += Recommendation(
            "thermal", "Qurilma qizib ketgan", "Thermal holat: ${t.thermalStatus}",
            "Tizim protsessorni sekinlashtiradi; lokal AI juda sekinlashadi", Priority.HIGH,
            "Lokal model o'rniga onlayn modelga o'ting yoki parallel vazifalarni kamaytiring", "darhol",
            ROUTE_SETTINGS, "Sozlamalar", "Thermal holat 2 yoki pastga tushadi",
        )

        if (t.freeStorageMb != null && t.freeStorageMb < 2048) out += Recommendation(
            "storage", "Bo'sh xotira kam", "${t.freeStorageMb} MB bo'sh",
            "Model yuklash, loyiha eksporti va build artefaktlari saqlanmaydi", if (t.freeStorageMb < 512) Priority.CRITICAL else Priority.MEDIUM,
            "Keraksiz GGUF modellarni o'chiring", "2 daq", ROUTE_AIHUB, "Modellar", "Bo'sh joy > 2 GB",
        )

        if (!t.networkAvailable && !t.localModelReady) out += Recommendation(
            "offline", "Internet yo'q va lokal model yuklanmagan", "Tarmoq tasdiqlanmagan (NET_CAPABILITY_VALIDATED yo'q)",
            "Hech qanday AI ishlamaydi", Priority.HIGH, "Internetga ulaning yoki lokal model yuklang", "1 daq",
            ROUTE_AIHUB, "Lokal modellar", "Tarmoq holati «bor» yoki lokal model «tayyor»",
        )

        if (t.tasksFailed > 0 || t.tasksBlocked > 0) out += Recommendation(
            "tasks", "Bajarilmagan vazifalar bor", "${t.tasksFailed} xato, ${t.tasksBlocked} to'silgan",
            "Loyiha talablari to'liq bajarilmaydi", Priority.MEDIUM,
            "Vazifalar daftarida sababni ko'ring va qayta ishga tushiring", null, ROUTE_LEDGER, "Vazifalar",
            "Xato va to'silgan vazifalar soni 0",
        )

        if (!t.secretStoreOk) out += Recommendation(
            "keystore", "Shifrlangan kalit ombori ishlamayapti", "Android Keystore sinov shifrlash/ochish muvaffaqiyatsiz",
            "API kalitlarni saqlab bo'lmaydi", Priority.CRITICAL,
            "Qurilmani qayta ishga tushiring; muammo qolsa ilova ma'lumotlarini tozalab kalitlarni qayta kiriting", "5 daq",
            null, null, "Xavfsizlik skori 100",
        )

        return out.sortedBy { it.priority.ordinal }
    }
}

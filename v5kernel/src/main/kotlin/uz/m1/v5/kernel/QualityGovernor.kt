package uz.m1.v5.kernel

/**
 * Sifatni avtomatik boshqarish (C-01): kuchli telefonda to'liq sifat,
 * kuchsizroq yoki qizigan telefonda kuzatuv silliq qolishi uchun sifat pasayadi.
 * Gisterezis bor: pasaytirish tez (2 s), ko'tarish sekin (8 s), shuning uchun "sakrash" yo'q.
 */
class QualityGovernor(
    var targetFps: Float = 30f,
    private val downAfterMs: Long = 2000,
    private val upAfterMs: Long = 8000,
) {
    enum class Tier(val width: Int, val height: Int, val label: String) {
        HIGH(640, 480, "yuqori"),
        MEDIUM(480, 360, "o'rta"),
        LOW(320, 240, "past"),
    }

    var tier = Tier.HIGH; private set
    private var badSince = -1L
    private var goodSince = -1L

    /**
     * @param thermal Android PowerManager issiqlik holati: 0 yo'q .. 3 og'ir .. 6 o'chish.
     * @return yangi daraja, o'zgarmagan bo'lsa null.
     */
    fun update(nowMs: Long, trackFps: Float, thermal: Int): Tier? {
        val hot = thermal >= 3
        val bad = hot || trackFps < targetFps * 0.8f
        val good = thermal <= 1 && trackFps >= targetFps * 0.95f
        badSince = if (bad) (if (badSince < 0) nowMs else badSince) else -1
        goodSince = if (good) (if (goodSince < 0) nowMs else goodSince) else -1
        val next = when {
            badSince >= 0 && nowMs - badSince >= downAfterMs && tier != Tier.LOW -> Tier.entries[tier.ordinal + 1]
            goodSince >= 0 && nowMs - goodSince >= upAfterMs && tier != Tier.HIGH -> Tier.entries[tier.ordinal - 1]
            else -> return null
        }
        tier = next
        badSince = -1; goodSince = -1
        return next
    }

    fun reset(t: Tier = Tier.HIGH) { tier = t; badSince = -1; goodSince = -1 }
}

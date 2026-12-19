package uz.m1.v5.kernel

/**
 * Qo'l tayanch nuqtasini ekran kursoriga aylantiradi.
 *
 * Qo'l "ekran ichida": kameraning faol maydoni butun ekranga to'g'ridan-to'g'ri (absolyut) mos keladi,
 * shuning uchun qo'l qayerda bo'lsa kursor ham o'sha yerda, adashish yo'q.
 *
 * Silliqlik uch qatlamda:
 *  1. One Euro filtri titrashni yo'qotadi;
 *  2. kamera 30 fps, ekran 60–120 fps: [sample] har ekran kadrida tezlik bo'yicha oraliq nuqtani hisoblaydi;
 *  3. kichik bashorat ([Config.leadMs]) kuzatuv kechikishini qoplaydi, faqat tez harakatda.
 */
class CursorMapper(var config: Config = Config()) {

    data class Config(
        /** Kamera kadridagi faol maydon (0..1). Undan tashqari qo'l ekran chetida qoladi. */
        val regionLeft: Float = 0.14f,
        val regionTop: Float = 0.10f,
        val regionRight: Float = 0.86f,
        val regionBottom: Float = 0.78f,
        val minCutoff: Float = 0.8f,
        val beta: Float = 6f,
        val dCutoff: Float = 1.0f,
        val leadMs: Float = 28f,
        /** Oxirgi kuzatuvdan keyin ko'pi bilan shuncha ms oldinga taxmin qilinadi. */
        val maxExtrapolateMs: Float = 45f,
        /** Shuncha ms kuzatuv kelmasa kursor yashiriladi. */
        val hideAfterMs: Long = 350,
    )

    private val filter = OneEuro2(config.minCutoff, config.beta, config.dCutoff)
    private var lastT = -1L
    // Ushlab turish: held nuqtaga hold kuchi bilan tortiladi; qo'yib yuborilganda silliq so'nadi.
    private var held: Vec2? = null
    private var hold = 0f
    private var holdReleaseAt = -1L
    private var holdAtRelease = 0f
    // Siljish: sudrash boshlanganda kursor sakramasligi uchun; asta-sekin nolga tushadi.
    private var offset = Vec2.ZERO
    private var offsetReleaseAt = -1L

    var width = 1f
    var height = 1f

    /** Oxirgi filtrlangan (muzlatishsiz) holat, normallashgan ekran koordinatasida. */
    val live get() = filter.value

    val visible get() = lastT >= 0

    fun reset() {
        filter.reset(); lastT = -1; held = null; hold = 0f; holdReleaseAt = -1
        offset = Vec2.ZERO; offsetReleaseAt = -1
    }

    /** Tasvir nuqtasini (0..1) normallashgan ekran nuqtasiga (0..1) o'tkazadi. */
    fun mapRegion(p: Vec2): Vec2 {
        val c = config
        return Vec2(
            clamp01((p.x - c.regionLeft) / (c.regionRight - c.regionLeft)),
            clamp01((p.y - c.regionTop) / (c.regionBottom - c.regionTop)),
        )
    }

    fun update(anchor: Vec2, timeMs: Long) {
        val dt = if (lastT < 0) 0f else (timeMs - lastT) / 1000f
        filter.minCutoff = config.minCutoff; filter.beta = config.beta; filter.dCutoff = config.dCutoff
        filter.filter(mapRegion(anchor), dt)
        lastT = timeMs
    }

    /**
     * Kursorni ushlab turish kuchi: 0 = erkin, 1 = joyida qotgan.
     * Bosish paytida kursor nishondan sirpanib ketmasligi uchun. 0 berilganda darhol emas,
     * [RELEASE_MS] ichida silliq qo'yib yuboriladi (sakrash yo'q).
     */
    fun setHold(strength: Float, nowMs: Long) {
        val s = clamp01(strength)
        if (s > 0f) {
            if (held == null || holdReleaseAt >= 0) held = sample(nowMs)?.let { Vec2(it.x / width, it.y / height) }
            hold = s; holdReleaseAt = -1
        } else if (hold > 0f && holdReleaseAt < 0) {
            holdAtRelease = effectiveHold(nowMs); holdReleaseAt = nowMs
        }
    }

    /**
     * Ushlashdan erkin harakatga sakrashsiz o'tish: hozir ko'rinayotgan joy saqlanadi,
     * so'ng kursor [RELEASE_MS] davomida qo'lga yetib oladi. Sudrash boshlanganda ishlatiladi.
     */
    fun handOff(nowMs: Long) {
        val shown = sample(nowMs) ?: return
        val liveNow = sample(nowMs, applyHold = false) ?: return
        offset = Vec2((shown.x - liveNow.x) / width, (shown.y - liveNow.y) / height)
        offsetReleaseAt = nowMs
        held = null; hold = 0f; holdReleaseAt = -1
    }

    private fun effectiveHold(nowMs: Long): Float {
        if (held == null) return 0f
        if (holdReleaseAt < 0) return hold
        val k = 1f - (nowMs - holdReleaseAt) / RELEASE_MS
        if (k <= 0f) { held = null; hold = 0f; holdReleaseAt = -1; return 0f }
        return holdAtRelease * k
    }

    private fun effectiveOffset(nowMs: Long): Vec2 {
        if (offsetReleaseAt < 0) return Vec2.ZERO
        val k = 1f - (nowMs - offsetReleaseAt) / (RELEASE_MS * 2f)
        if (k <= 0f) { offset = Vec2.ZERO; offsetReleaseAt = -1; return Vec2.ZERO }
        return offset * smoothstep(0f, 1f, k)
    }

    /** Hozirgi ekran kadri uchun kursor holati, pikselda. Kuzatuv yo'q bo'lsa null. */
    fun sample(nowMs: Long, applyHold: Boolean = true): Vec2? {
        if (lastT < 0 || nowMs - lastT > config.hideAfterMs) return null
        val c = config
        val ahead = ((nowMs - lastT).toFloat().coerceAtLeast(0f)).coerceAtMost(c.maxExtrapolateMs)
        // Sekin harakatda bashorat o'chadi: titrash kattalashmaydi.
        val gate = smoothstep(0.15f, 0.8f, filter.speed)
        val lead = (ahead + c.leadMs * gate) / 1000f
        var x = filter.x + filter.vx * lead
        var y = filter.y + filter.vy * lead
        if (applyHold) {
            val o = effectiveOffset(nowMs)
            x += o.x; y += o.y
            val k = effectiveHold(nowMs)
            val h = held
            if (h != null && k > 0f) { x = lerp(x, h.x, k); y = lerp(y, h.y, k) }
        }
        return Vec2(clamp01(x) * width, clamp01(y) * height)
    }

    companion object { const val RELEASE_MS = 140f }
}

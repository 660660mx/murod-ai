package uz.m1.v5.kernel

/**
 * Chimchilash (bosh + ko'rsatkich) orqali bosish. Noto'g'ri bosish bo'lmasligi uchun:
 *  - gisterezis: yopilish va ochilish chegaralari har xil, chegarada "titrab" bosilmaydi;
 *  - debounce: yopilish ketma-ket [Config.framesToClose] kadr davom etishi kerak;
 *  - ishonch: qo'l ishonchi past bo'lsa yoki qo'l yo'qolsa bosish bekor qilinadi (CANCEL), bosilmaydi;
 *  - "niyat": barmoqlar yaqinlasha boshlaganda [approaching] yoqiladi, kursor shu paytdan muzlatiladi.
 */
class PinchDetector(val config: Config = Config()) {

    data class Config(
        /** Shu nisbatdan kichik bo'lsa yopiq. */
        val enter: Float = 0.30f,
        /** Shu nisbatdan katta bo'lsa ochiq. */
        val exit: Float = 0.45f,
        /** Yaqinlashish boshlandi deb hisoblash chegarasi. */
        val approach: Float = 0.62f,
        val framesToClose: Int = 2,
        val framesToOpen: Int = 2,
        val minScore: Float = 0.55f,
    )

    enum class Edge { NONE, DOWN, UP, CANCEL }

    var isDown = false; private set
    /** Barmoqlar bosish tomon yaqinlashyapti (yoki bosilgan). */
    var approaching = false; private set
    private var closeRun = 0
    private var openRun = 0
    private var last = Float.NaN

    fun reset(): Edge {
        val wasDown = isDown
        isDown = false; approaching = false; closeRun = 0; openRun = 0; last = Float.NaN
        return if (wasDown) Edge.CANCEL else Edge.NONE
    }

    /** @param ratio [HandPose.pinch]; null = qo'l bu kadrda yo'q. */
    fun update(ratio: Float?, score: Float): Edge {
        if (ratio == null || score < config.minScore) return reset()
        val closing = !last.isNaN() && ratio < last
        last = ratio
        approaching = isDown || ratio < config.enter ||
            (ratio < config.approach && (closing || approaching))
        if (!isDown) {
            closeRun = if (ratio < config.enter) closeRun + 1 else 0
            if (closeRun >= config.framesToClose) {
                isDown = true; closeRun = 0; openRun = 0
                return Edge.DOWN
            }
        } else {
            openRun = if (ratio > config.exit) openRun + 1 else 0
            if (openRun >= config.framesToOpen) {
                isDown = false; openRun = 0
                approaching = ratio < config.approach
                return Edge.UP
            }
        }
        return Edge.NONE
    }
}

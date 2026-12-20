package uz.m1.v5.kernel

/** Qo'l kursoridan chiqadigan hodisalar. Koordinatalar ekran pikselida. */
sealed class PointerEvent {
    abstract val pos: Vec2
    data class Down(override val pos: Vec2) : PointerEvent()
    data class Move(override val pos: Vec2) : PointerEvent()
    /** @param click harakatsiz bosib qo'yildi (sudrash emas). */
    data class Up(override val pos: Vec2, val click: Boolean) : PointerEvent()
    /** Qo'l yo'qoldi yoki ishonch tushdi: bosish bekor, hech narsa bosilmaydi. */
    data class Cancel(override val pos: Vec2) : PointerEvent()
}

/**
 * Qo'l kuzatuvidan kursor va bosishgacha bo'lgan butun zanjir.
 *
 * Ish oqimi (har kamera kadrida [onFrame]):
 *   asosiy qo'lni tanlash → tahlil → chimchilash holati → kursor filtri → hodisalar.
 * Ekran har kadrda [cursorAt] chaqiradi, bu kamera kadrlari orasini silliq to'ldiradi.
 *
 * Bu sinf bitta oqimdan chaqirilishi kerak (kuzatuv oqimi). [cursorAt] boshqa oqimdan
 * chaqirilishi mumkin: u faqat o'qiydi va [lock] ostida ishlaydi.
 */
class PointerController(
    val cursor: CursorMapper = CursorMapper(),
    val pinch: PinchDetector = PinchDetector(),
    val assist: TargetAssist = TargetAssist(),
) {
    /**
     * Ushlab turgan holatdan sudrashga o'tish uchun qo'l shuncha px yurishi kerak.
     * Chimchilaganda qo'l biroz siljiydi; bu siljish sudrash deb olinmasligi uchun
     * qisqa bosishda chegara uch baravar keng ([tapWindowMs]).
     */
    var dragSlopPx = 48f
    var tapWindowMs = 220L
    /** Qaysi qo'l boshqaradi. null = ishonchi yuqorisi, almashtirishda "yopishqoq". */
    var preferredSide: Side? = null
    /** Qo'l shuncha ms ko'rinmasa ham bosish/sudrash uzilmaydi. */
    var lossGraceMs = 120L

    private val lock = Any()
    private var activeSide: Side? = null
    private var lostSinceMs = -1L
    private var downPos: Vec2? = null
    private var liveAtDown: Vec2? = null
    private var downAt = 0L
    private var dragging = false
    private var lastShown: Vec2? = null

    /** Oxirgi tahlil (diagnostika va o'rgatish ekrani uchun). */
    @Volatile var lastPose: HandPose? = null; private set
    /** Kursorni boshqarayotgan qo'lning oxirgi kuzatuvi (ekranda qo'l tasvirini chizish uchun). */
    @Volatile var lastHand: HandObs? = null; private set
    /** O'sha kadrning eni/bo'yi nisbati. */
    @Volatile var lastAspect: Float = 0.75f; private set

    val isDown get() = pinch.isDown

    fun setScreen(width: Int, height: Int) = synchronized(lock) {
        cursor.width = width.toFloat(); cursor.height = height.toFloat()
    }

    fun reset(): List<PointerEvent> = synchronized(lock) {
        val out = mutableListOf<PointerEvent>()
        if (pinch.reset() == PinchDetector.Edge.CANCEL) out += PointerEvent.Cancel(downPos ?: Vec2.ZERO)
        cursor.reset(); activeSide = null; downPos = null; liveAtDown = null; dragging = false; lastPose = null; lastHand = null
        out
    }

    fun onFrame(frame: TrackFrame): List<PointerEvent> = synchronized(lock) {
        val now = frame.timeMs
        val prevSide = activeSide
        val hand = pickHand(frame.hands, now)
        val out = ArrayList<PointerEvent>(2)
        if (hand == null) {
            // Bir-ikki kadr yo'qolish (tez harakat, xira kadr) sudrashni uzmaydi.
            if (lostSinceMs >= 0 && now - lostSinceMs < lossGraceMs && pinch.isDown) return out
            lastPose = null; lastHand = null
            if (pinch.update(null, 0f) == PinchDetector.Edge.CANCEL) {
                out += PointerEvent.Cancel(downPos ?: lastShown ?: Vec2.ZERO)
            }
            downPos = null; liveAtDown = null; dragging = false
            cursor.setHold(0f, now)
            return out
        }
        if (prevSide != null && hand.side != prevSide && pinch.isDown) {
            pinch.reset()
            out += PointerEvent.Cancel(downPos ?: Vec2.ZERO)
            downPos = null; liveAtDown = null; dragging = false
            cursor.setHold(0f, now)
        }
        val pose = HandAnalysis.analyze(hand, pinch.config.enter)
        lastPose = pose; lastHand = hand; lastAspect = frame.aspect
        cursor.update(pose.anchor, now)
        val edge = pinch.update(pose.pinch, pose.score)

        when (edge) {
            PinchDetector.Edge.DOWN -> {
                // Bosish boshlangan paytdagi joy: barmoq yaqinlasha boshlaganda qotirilgan nuqta.
                cursor.setHold(1f, now)
                val p = shownAt(now)
                downPos = p; dragging = false; downAt = now
                liveAtDown = cursor.sample(now, applyHold = false)
                if (p != null) out += PointerEvent.Down(p)
            }
            PinchDetector.Edge.UP -> {
                val p = shownAt(now) ?: downPos ?: Vec2.ZERO
                out += PointerEvent.Up(p, click = !dragging)
                downPos = null; liveAtDown = null; dragging = false
                cursor.setHold(0f, now)
            }
            PinchDetector.Edge.CANCEL -> {
                out += PointerEvent.Cancel(downPos ?: Vec2.ZERO)
                downPos = null; liveAtDown = null; dragging = false
                cursor.setHold(0f, now)
            }
            PinchDetector.Edge.NONE -> {
                val d = liveAtDown
                if (pinch.isDown && d != null) {
                    val liveNow = cursor.sample(now, applyHold = false)
                    val moved = liveNow?.dist(d) ?: 0f
                    val slop = if (now - downAt < tapWindowMs) dragSlopPx * 3f else dragSlopPx
                    if (!dragging && moved > slop) {
                        dragging = true
                        cursor.handOff(now)
                    }
                    if (dragging) shownAt(now)?.let { out += PointerEvent.Move(it) }
                } else {
                    // Barmoqlar yaqinlashmoqda: kursor deyarli qotadi, bosish nishondan sirpanmaydi.
                    cursor.setHold(if (pinch.approaching) 0.85f else 0f, now)
                }
            }
        }
        out
    }

    /** Ekran kadri uchun kursor (magnit bilan). Ko'rinmasa null. */
    fun cursorAt(nowMs: Long): Vec2? = synchronized(lock) { shownAt(nowMs) }

    private fun shownAt(nowMs: Long): Vec2? {
        val raw = cursor.sample(nowMs) ?: return null
        val p = if (dragging) raw else assist.apply(raw).first
        lastShown = p
        return p
    }

    private fun pickHand(hands: List<HandObs>, now: Long): HandObs? {
        val usable = hands.filter { it.score >= pinch.config.minScore }
        if (usable.isEmpty()) {
            if (lostSinceMs < 0) lostSinceMs = now
            return null
        }
        lostSinceMs = -1
        preferredSide?.let { s -> usable.firstOrNull { it.side == s }?.let { activeSide = s; return it } }
        // Boshqarayotgan qo'l ko'rinib tursa, almashtirilmaydi (ikki qo'l kadrda bo'lsa ham kursor sakramaydi).
        activeSide?.let { s -> usable.firstOrNull { it.side == s }?.let { return it } }
        val best = usable.maxBy { it.score }
        if (activeSide != null && activeSide != best.side) {
            // Qo'l almashdi: eski filtr holati yangi qo'lga tegishli emas.
            cursor.reset()
        }
        activeSide = best.side
        return best
    }
}

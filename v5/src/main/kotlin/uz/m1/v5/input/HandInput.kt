package uz.m1.v5.input

import android.graphics.Rect as ARect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import uz.m1.v5.kernel.PointerController
import uz.m1.v5.kernel.PointerEvent
import uz.m1.v5.kernel.Rect
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.ui.dp

/**
 * Qo'l kursorini ilovaga ulaydi: kuzatuv kadrlari → [PointerController] → oddiy teginish hodisalari.
 *
 * Hodisalar ekranga haqiqiy barmoq teginishidek yuboriladi, shuning uchun har qanday tugma,
 * ro'yxat va o'yin elementi qo'shimcha kodsiz qo'l bilan ham ishlaydi.
 * Bosiladigan elementlar har 200 ms da yig'ilib magnitga beriladi (kichik tugmalarni ham aniq bosish uchun).
 */
class HandInput(private val target: ViewGroup, private val cursorView: CursorView) {
    val pointer = PointerController()
    private val main = Handler(Looper.getMainLooper())
    private var downTime = 0L
    private var lastTargets = 0L
    @Volatile var enabled = false
        set(v) {
            field = v
            if (!v) main.post { flush(pointer.reset()); cursorView.hide() }
        }

    /** Ekranda qo'l tasvirini chizish (bo'lim o'zi qo'lni chizsa o'chiriladi). */
    var showHand = true

    private val handPts = FloatArray(42)
    private var lastPalmPx = 0f

    /**
     * Kuzatilgan qo'lni ekranga joylaydi: langar nuqtasi (bosh va ko'rsatkich barmoq orasi) kursorga
     * tushadi, shakl esa kamera kadridagi kabi (eni va bo'yi bir xil masshtabda, qiyshaymaydi).
     */
    private fun handPoints(cursor: uz.m1.v5.kernel.Vec2): FloatArray? {
        val h = pointer.lastHand ?: return null
        val pose = pointer.lastPose ?: return null
        val cfg = pointer.cursor.config
        val aspect = pointer.lastAspect
        // Kadrdagi 1 birlik bo'y = aspect birlik en. Ekranga o'tkazishda kursor maydonining
        // eni bo'yicha masshtab olinadi va 0.6 ga kichraytiriladi: qo'l ekranni to'sib qo'ymasin.
        val k = target.width / ((cfg.regionRight - cfg.regionLeft) * aspect) * 0.6f
        val ax = pose.anchor.x * aspect; val ay = pose.anchor.y
        for (i in 0 until 21) {
            val v = h.image[i]
            handPts[i * 2] = cursor.x + (v.x * aspect - ax) * k
            handPts[i * 2 + 1] = cursor.y + (v.y - ay) * k
        }
        val dx = handPts[5 * 2] - handPts[17 * 2]; val dy = handPts[5 * 2 + 1] - handPts[17 * 2 + 1]
        lastPalmPx = kotlin.math.sqrt(dx * dx + dy * dy)
        return handPts
    }

    /** Oxirgi marta qo'l bilan bosilgan vaqt (sinov ekrani qo'l va barmoq bosishini ajratadi). */
    @Volatile var lastHandClickAt = 0L; private set

    init {
        pointer.dragSlopPx = target.context.dp(18f)
        pointer.assist.radiusPx = target.context.dp(22f)
    }

    /** Kuzatuv oqimidan. Tez: faqat hisoblaydi, ekranga ishni asosiy oqimga beradi. */
    fun onFrame(frame: TrackFrame) {
        if (!enabled) return
        val events = pointer.onFrame(frame)
        if (events.isNotEmpty()) main.post { flush(events) }
    }

    /** Asosiy oqimdan, har ekran kadrida. */
    fun onVsync(nowMs: Long) {
        if (!enabled) return
        if (target.width > 0) pointer.setScreen(target.width, target.height)
        val p = pointer.cursorAt(nowMs)
        val pose = pointer.lastPose
        val enter = pointer.pinch.config.enter
        val approach = pointer.pinch.config.approach
        val progress = if (pose == null) 0f else ((approach - pose.pinch) / (approach - enter)).coerceIn(0f, 1f)
        cursorView.showHand(if (p != null && showHand) handPoints(p) else null, lastPalmPx)
        cursorView.show(p, progress, pointer.isDown)
        if (nowMs - lastTargets > 200) { lastTargets = nowMs; collectTargets() }
    }

    private fun flush(events: List<PointerEvent>) {
        for (e in events) {
            val now = SystemClock.uptimeMillis()
            val action = when (e) {
                is PointerEvent.Down -> { downTime = now; MotionEvent.ACTION_DOWN }
                is PointerEvent.Move -> MotionEvent.ACTION_MOVE
                is PointerEvent.Up -> { if (e.click) lastHandClickAt = now; MotionEvent.ACTION_UP }
                is PointerEvent.Cancel -> MotionEvent.ACTION_CANCEL
            }
            if (action != MotionEvent.ACTION_DOWN && downTime == 0L) continue
            val ev = MotionEvent.obtain(downTime, now, action, e.pos.x, e.pos.y, 0)
            ev.source = InputDevice.SOURCE_TOUCHSCREEN
            target.dispatchTouchEvent(ev)
            ev.recycle()
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) downTime = 0L
        }
    }

    private val tmp = ARect()
    private val origin = IntArray(2)

    private fun collectTargets() {
        val out = ArrayList<Rect>(24)
        target.getLocationInWindow(origin)
        val ox = origin[0]; val oy = origin[1]
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE || v.alpha < 0.1f) return
            // Katta maydonlar (sahifa, o'yin maydoni) magnit emas: kursor ularning markaziga tortilmasin.
            val big = v.width.toLong() * v.height > target.width.toLong() * target.height / 5
            if (v !== target && v.isClickable && v.isEnabled && !big) {
                if (v.getGlobalVisibleRect(tmp)) {
                    out += Rect((tmp.left - ox).toFloat(), (tmp.top - oy).toFloat(), (tmp.right - ox).toFloat(), (tmp.bottom - oy).toFloat())
                }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(target)
        pointer.assist.targets = out
    }
}

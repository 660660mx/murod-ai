package uz.m1.v5.konter

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import uz.m1.v5.kernel.Vec3
import kotlin.math.hypot

/** O'yindagi qisqa effekt: o'q izi (0), og'iz olovi (1), granata (2) va bomba (3) portlashi. */
class Fx(val kind: Int, val a: Vec3, val b: Vec3, val start: Long, val dur: Long)

/** Burilish kiritmasi: surish (piksel) yig'iladi, har kadr o'qib nolga qaytariladi. */
class LookInput {
    private var dx = 0f
    @Synchronized fun add(px: Float) { dx += px }
    @Synchronized fun take(): Float { val v = dx; dx = 0f; return v }
}

/**
 * Suzuvchi joystik: ekranning chap pastki qismida qayerga bossangiz, o'sha joy markaz bo'ladi.
 * Faqat o'z hududidagi bosishni oladi; qolganlari ostidagi [LookPad] ga o'tadi (ko'p barmoq bilan ishlaydi).
 */
class Joystick(ctx: Context) : View(ctx) {
    /** −1..1; Y oldinga musbat. */
    @Volatile var stickX = 0f; private set
    @Volatile var stickY = 0f; private set
    /** Hudud: kenglikning shu ulushi (chapdan) va balandlikning shu ulushidan pastda. */
    var areaW = 0.45f; var areaTop = 0.38f
    private val d = resources.displayMetrics.density
    private val radius get() = 56 * d
    private var pid = -1
    private var cx = 0f; private var cy = 0f; private var kx = 0f; private var ky = 0f
    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d; color = 0x88FFFFFF.toInt() }
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pid != -1) return false
                val i = e.actionIndex
                val x = e.getX(i); val y = e.getY(i)
                if (x > width * areaW || y < height * areaTop) return false
                pid = e.getPointerId(i); cx = x; cy = y; kx = x; ky = y
                invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pid); if (i < 0) return pid != -1
                var dx = e.getX(i) - cx; var dy = e.getY(i) - cy
                val l = hypot(dx, dy)
                // Barmoq juda uzoqqa ketsa markaz ergashadi — joystik "qochib ketmaydi".
                if (l > radius * 1.4f) { val k = (l - radius * 1.4f) / l; cx += dx * k; cy += dy * k; dx = e.getX(i) - cx; dy = e.getY(i) - cy }
                val m = hypot(dx, dy).coerceAtLeast(1e-3f)
                val c = minOf(m, radius) / m
                kx = cx + dx * c; ky = cy + dy * c
                stickX = (dx * c / radius).coerceIn(-1f, 1f); stickY = (-dy * c / radius).coerceIn(-1f, 1f)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                if (e.getPointerId(e.actionIndex) == pid || e.actionMasked == MotionEvent.ACTION_CANCEL) release()
            }
        }
        return true
    }

    fun release() { pid = -1; stickX = 0f; stickY = 0f; invalidate() }

    override fun onDraw(c: Canvas) {
        val r = radius
        val (bx, by) = if (pid == -1) (width * 0.16f) to (height * 0.78f) else cx to cy
        val (nx, ny) = if (pid == -1) bx to by else kx to ky
        base.alpha = if (pid == -1) 0x22 else 0x40
        c.drawCircle(bx, by, r, base); c.drawCircle(bx, by, r, ring)
        c.drawCircle(nx, ny, r * 0.42f, knob)
    }
}

/** Ekranni surib burilish: istalgan bo'sh joyda (asosan o'ng tomonda). */
class LookPad(ctx: Context, private val look: LookInput) : View(ctx) {
    private var pid = -1
    private var lastX = 0f
    /** Bir marta tegib qo'yish (surmasdan) — masalan nishonni yopish uchun. */
    var onTap: (() -> Unit)? = null
    private var moved = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pid != -1) return false
                val i = e.actionIndex
                pid = e.getPointerId(i); lastX = e.getX(i); moved = 0f
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pid); if (i < 0) return true
                val x = e.getX(i)
                look.add(x - lastX); moved += kotlin.math.abs(x - lastX); lastX = x
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (e.getPointerId(e.actionIndex) == pid || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                    if (moved < 12 * resources.displayMetrics.density && e.actionMasked != MotionEvent.ACTION_CANCEL) onTap?.invoke()
                    pid = -1
                }
            }
        }
        return true
    }
}

/**
 * Doira tugma. [onDown]/[onUp] — bosib turish (o'q, bomba); [dragLook] berilsa, tugmani bosib turib surish ham buriladi
 * (o'q uzayotganda nishonni barmoqni ko'tarmasdan to'g'rilash).
 */
@SuppressLint("ViewConstructor")
class RoundButton(ctx: Context, var label: String, private val color: Int, private val dragLook: LookInput? = null) : View(ctx) {
    var onDown: (() -> Unit)? = null
    var onUp: (() -> Unit)? = null
    var onClick: (() -> Unit)? = null
    /** Holat belgisi (masalan cho'kish yoqilgan). */
    var active = false
        set(v) { field = v; invalidate() }
    private var down = false
    private var lastX = 0f
    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { down = true; lastX = e.x; onDown?.invoke(); performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); invalidate() }
            MotionEvent.ACTION_MOVE -> { dragLook?.let { it.add(e.x - lastX); lastX = e.x } }
            MotionEvent.ACTION_UP -> { if (down) { down = false; onUp?.invoke(); onClick?.invoke(); invalidate() } }
            MotionEvent.ACTION_CANCEL -> { if (down) { down = false; onUp?.invoke(); invalidate() } }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val r = minOf(width, height) / 2f - 2 * d
        fill.color = if (down || active) (color or 0xFF000000.toInt()) else color
        c.drawCircle(width / 2f, height / 2f, r, fill)
        edge.color = if (active) 0xFFFFC24B.toInt() else 0x66FFFFFF
        c.drawCircle(width / 2f, height / 2f, r, edge)
        text.textSize = (if (r > 40 * d) 17f else 11.5f) * d
        val lines = label.split('\n')
        val lh = text.textSize * 1.1f
        lines.forEachIndexed { i, s -> c.drawText(s, width / 2f, height / 2f + text.textSize / 3 + (i - (lines.size - 1) / 2f) * lh, text) }
    }
}

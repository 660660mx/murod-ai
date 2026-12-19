package uz.m1.v5.games

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import uz.m1.v5.kernel.board.BoardRules
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * Taxta: chizish va qo'l/barmoq bilan surish. Qo'l kursori ham oddiy teginish hodisalarini yuboradi,
 * shuning uchun bir xil kod ikkalasiga ishlaydi.
 *
 * Aniqlik uchun: dona ko'tarilgach eng yaqin qonuniy katak "magnit" bilan tanlanadi (0.8 katak radiusida),
 * shuning uchun qo'l biroz titrasa ham dona to'g'ri joyga tushadi. Bosib-bosib (dona, keyin katak) ham ishlaydi.
 */
@SuppressLint("ViewConstructor")
class BoardView(ctx: Context, var rules: BoardRules) : View(ctx) {
    /** Odam yura oladigan ranglar (bot bilan — bittasi, bir telefonda ikkovi — ikkalasi). */
    var humanSides: Set<Int> = setOf(1)
    var flipped = false
    var locked = false
    var hint: Pair<Int, Int>? = null
    var onMove: ((from: Int, to: Int, promo: Int) -> Unit)? = null

    private val board = RectF()
    private var cell = 0f
    private var selected = -1
    private var targets: Set<Int> = emptySet()
    private var dragging = false
    private var dragMoved = false
    private var deselectOnUp = false
    private var downX = 0f; private var downY = 0f
    private var px = 0f; private var py = 0f
    private var hover = -1
    private var promoFrom = -1; private var promoTo = -1

    // Siljish animatsiyasi (bot yoki raqib yurishi).
    private var animPath: List<Int> = emptyList()
    private var animStart = 0L
    private val segMs = 170L

    private val light = Color.parseColor("#EAD2A8")
    private val dark = Color.parseColor("#A8744B")
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
    private val m = Matrix()
    private val tmpPath = Path()

    fun refresh() {
        selected = -1; targets = emptySet(); dragging = false; hover = -1; promoFrom = -1
        invalidate()
    }

    /** Oxirgi yurishni sekin surib ko'rsatish. */
    fun animateLast() {
        val cells = rules.lastCells()
        if (cells.size >= 2) { animPath = cells; animStart = SystemClock.uptimeMillis() }
        refresh()
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val pad = resources.displayMetrics.density * 6
        val s = min(w, h) - pad * 2
        cell = s / 8
        board.set((w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2)
    }

    private fun col(c: Int) = if (flipped) 7 - c % 8 else c % 8
    private fun row(c: Int) = if (flipped) c / 8 else 7 - c / 8
    private fun cx(c: Int) = board.left + (col(c) + 0.5f) * cell
    private fun cy(c: Int) = board.top + (row(c) + 0.5f) * cell
    private fun cellAt(x: Float, y: Float): Int {
        if (!board.contains(x, y)) return -1
        val cc = ((x - board.left) / cell).toInt().coerceIn(0, 7)
        val rr = ((y - board.top) / cell).toInt().coerceIn(0, 7)
        val file = if (flipped) 7 - cc else cc
        val rank = if (flipped) rr else 7 - rr
        return rank * 8 + file
    }

    private fun nearestTarget(x: Float, y: Float, maxCells: Float): Int {
        var best = -1; var bd = maxCells * cell
        for (t in targets) { val d = hypot(cx(t) - x, cy(t) - y); if (d < bd) { bd = d; best = t } }
        return best
    }

    private fun canMove() = !locked && rules.side in humanSides && rules.result().outcome == BoardRules.Outcome.PLAYING

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (promoFrom >= 0) { pickPromotion(x, y); return true }
                if (!canMove()) return true
                val c = cellAt(x, y)
                if (selected >= 0 && c in targets) { commit(selected, c); return true }
                if (c >= 0 && c in rules.movable()) {
                    deselectOnUp = c == selected
                    selected = c; targets = rules.targets(c)
                    dragging = true; dragMoved = false; downX = x; downY = y; px = x; py = y; hover = -1
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } else { selected = -1; targets = emptySet() }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                px = x; py = y
                if (!dragMoved && hypot(x - downX, y - downY) > cell * 0.25f) dragMoved = true
                hover = if (dragMoved) nearestTarget(x, y, 0.8f) else -1
                invalidate()
            }
            MotionEvent.ACTION_UP -> if (dragging) {
                dragging = false
                if (dragMoved) {
                    val t = nearestTarget(x, y, 0.8f)
                    if (t >= 0) commit(selected, t)
                } else if (deselectOnUp) { selected = -1; targets = emptySet() }
                hover = -1
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { dragging = false; hover = -1; invalidate() }
        }
        return true
    }

    private fun commit(from: Int, to: Int) {
        if (rules.needsPromotion(from, to)) { promoFrom = from; promoTo = to; dragging = false; invalidate(); return }
        selected = -1; targets = emptySet(); hover = -1; hint = null
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onMove?.invoke(from, to, 5)
        invalidate()
    }

    private val promoTypes = intArrayOf(5, 4, 3, 2)
    private fun promoRect(i: Int): RectF {
        val s = cell * 1.3f
        val left = board.centerX() - s * 2 + i * s
        return RectF(left, board.centerY() - s / 2, left + s, board.centerY() + s / 2)
    }
    private fun pickPromotion(x: Float, y: Float) {
        val i = (0..3).firstOrNull { promoRect(it).contains(x, y) }
        val f = promoFrom; val t = promoTo
        promoFrom = -1
        if (i != null) { selected = -1; targets = emptySet(); hint = null; onMove?.invoke(f, t, promoTypes[i]) }
        invalidate()
    }

    // ---------- Chizish ----------

    override fun onDraw(c: Canvas) {
        if (cell <= 0f) return
        val chess = rules.id == "shaxmat"
        // Ramka
        fill.shader = null
        fill.color = Color.parseColor("#5A3A22")
        c.drawRoundRect(board.left - cell * 0.08f, board.top - cell * 0.08f, board.right + cell * 0.08f, board.bottom + cell * 0.08f, cell * 0.12f, cell * 0.12f, fill)
        for (i in 0 until 64) {
            val l = board.left + col(i) * cell; val t = board.top + row(i) * cell
            fill.color = if ((i / 8 + i % 8) % 2 == 1) light else dark
            c.drawRect(l, t, l + cell, t + cell, fill)
        }
        // Oxirgi yurish, shoh, maslahat
        for (i in rules.lastCells()) tint(c, i, 0x66F6E05A)
        hint?.let { tint(c, it.first, 0x7744D07B); tint(c, it.second, 0x7744D07B) }
        if (selected >= 0) tint(c, selected, 0x8854C26B.toInt())
        val check = rules.checkCell()
        if (check >= 0) {
            fill.shader = RadialGradient(cx(check), cy(check), cell * 0.6f, 0xEEFF3B3B.toInt(), 0x00FF3B3B, Shader.TileMode.CLAMP)
            c.drawRect(cx(check) - cell / 2, cy(check) - cell / 2, cx(check) + cell / 2, cy(check) + cell / 2, fill)
            fill.shader = null
        }
        // Koordinatalar
        text.textSize = cell * 0.2f
        for (i in 0 until 8) {
            val fileCell = if (flipped) 7 - i else i
            text.color = if (i % 2 == 0) light else dark
            c.drawText("${'a' + fileCell}", board.left + i * cell + cell * 0.06f, board.bottom - cell * 0.07f, text)
            val rankCell = if (flipped) i + 1 else 8 - i
            text.color = if (i % 2 == 0) dark else light
            c.drawText("$rankCell", board.right - cell * 0.18f, board.top + i * cell + cell * 0.24f, text)
        }
        // Boradigan joylar
        for (t in targets) {
            val occupied = rules.piece(t) != 0
            fill.color = if (t == hover) 0xCC2E9E5B.toInt() else 0x66203020
            if (occupied || t == hover) {
                stroke.color = fill.color; stroke.strokeWidth = cell * 0.09f
                c.drawCircle(cx(t), cy(t), cell * 0.43f, stroke)
            } else c.drawCircle(cx(t), cy(t), cell * 0.15f, fill)
        }
        // Donalar
        val now = SystemClock.uptimeMillis()
        val animating = animPath.size >= 2 && now - animStart < segMs * (animPath.size - 1)
        val animTo = if (animating) animPath.last() else -1
        for (i in 0 until 64) {
            val p = rules.piece(i)
            if (p == 0 || i == animTo || (dragging && dragMoved && i == selected)) continue
            drawPiece(c, p, cx(i), cy(i), 1f, chess)
        }
        if (animating) {
            val tt = (now - animStart).toFloat() / segMs
            val seg = tt.toInt().coerceAtMost(animPath.size - 2)
            val k = ease(tt - seg)
            val a = animPath[seg]; val b = animPath[seg + 1]
            drawPiece(c, rules.piece(animTo), cx(a) + (cx(b) - cx(a)) * k, cy(a) + (cy(b) - cy(a)) * k, 1.06f, chess)
            postInvalidateOnAnimation()
        } else animPath = emptyList()
        if (dragging && dragMoved && selected >= 0) {
            // Ko'tarilgan dona: soya va biroz kattaroq — qo'lda ushlab turgandek.
            fill.color = 0x55000000
            c.drawOval(px - cell * 0.36f, py + cell * 0.18f, px + cell * 0.36f, py + cell * 0.4f, fill)
            drawPiece(c, rules.piece(selected), px, py - cell * 0.12f, 1.18f, chess)
        }
        if (promoFrom >= 0) drawPromotion(c)
    }

    private fun ease(t: Float): Float { val x = t.coerceIn(0f, 1f); return 1 - (1 - x) * (1 - x) * (1 - x) }

    private fun tint(c: Canvas, i: Int, color: Int) {
        fill.color = color
        val l = board.left + col(i) * cell; val t = board.top + row(i) * cell
        c.drawRect(l, t, l + cell, t + cell, fill)
    }

    private fun drawPiece(c: Canvas, p: Int, x: Float, y: Float, scale: Float, chess: Boolean) {
        val white = p > 0
        if (chess) {
            val s = cell * 0.0095f * scale
            m.reset(); m.setScale(s, s); m.postTranslate(x - 50 * s, y - 52 * s)
            PieceArt.chess(abs(p)).transform(m, tmpPath)
            fill.color = if (white) Color.parseColor("#F7F1E6") else Color.parseColor("#2A2A31")
            c.drawPath(tmpPath, fill)
            stroke.color = if (white) Color.parseColor("#2B2118") else Color.parseColor("#D9CBB5")
            stroke.strokeWidth = cell * 0.035f * scale
            c.drawPath(tmpPath, stroke)
        } else {
            val r = cell * 0.38f * scale
            fill.shader = RadialGradient(x - r * 0.3f, y - r * 0.35f, r * 1.4f,
                if (white) intArrayOf(Color.WHITE, Color.parseColor("#E6DCCB")) else intArrayOf(Color.parseColor("#6A6A74"), Color.parseColor("#1E1E24")),
                null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, fill)
            fill.shader = null
            stroke.color = if (white) Color.parseColor("#9C8A6E") else Color.parseColor("#0C0C10"); stroke.strokeWidth = r * 0.08f
            c.drawCircle(x, y, r, stroke)
            c.drawCircle(x, y, r * 0.68f, stroke)
            if (abs(p) == 2) {
                val s = r * 0.012f
                m.reset(); m.setScale(s, s); m.postTranslate(x - 50 * s, y - 48 * s)
                PieceArt.crown.transform(m, tmpPath)
                fill.color = Color.parseColor("#E8B83A"); c.drawPath(tmpPath, fill)
            }
        }
    }

    private fun drawPromotion(c: Canvas) {
        fill.color = 0xAA000000.toInt()
        c.drawRect(board, fill)
        val side = rules.side
        for (i in 0..3) {
            val r = promoRect(i)
            fill.color = Color.parseColor("#EEF2F8")
            c.drawRoundRect(r, cell * 0.15f, cell * 0.15f, fill)
            drawPiece(c, promoTypes[i] * side, r.centerX(), r.centerY(), 1.25f, true)
        }
        text.color = Color.WHITE; text.textSize = cell * 0.3f
        val s = "Qaysi donaga aylansin?"
        c.drawText(s, board.centerX() - text.measureText(s) / 2, promoRect(0).top - cell * 0.3f, text)
    }
}

package uz.m1.v5.kids

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import uz.m1.v5.MainActivity
import uz.m1.v5.games.PlayMode
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.PoseIdx
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.kids.FloorLayout
import uz.m1.v5.kernel.kids.MathQuiz
import uz.m1.v5.kernel.kids.Question
import uz.m1.v5.kernel.kids.StepSelector
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Poldagi matematika (R-406): telefon xonaga qaratib qo'yiladi, savol chiqadi, javoblar polda paydo bo'ladi.
 * Bola yurib borib to'g'ri javob ustida turadi (0.7 s). To'g'ri — sovg'a, xato — X va qayta urinish.
 */
class MathFloorScreen(host: MainActivity, @Suppress("unused") private val mode: PlayMode) : Screen(host) {
    override val title = "Matematika: polda javob"
    override val features = setOf(Feature.POSE)
    override val handCursor = false
    override val wantsPreview = true
    override val edgeToEdge = true

    private val prefs = host.getSharedPreferences("kids", 0)
    private val quiz = MathQuiz(startLevel = prefs.getInt("mathLevel", 1))
    private val selector = StepSelector(700)
    private var q: Question = quiz.next()
    private val wrongTried = HashSet<Int>()
    private lateinit var overlay: Overlay

    // Kuzatuv (kuzatuv oqimidan yoziladi)
    @Volatile private var feet: FloatArray? = null
    @Volatile private var feetAt = 0L
    private var cx = 0.5f; private var cy = 0.82f
    private var calibrated = false
    private var calibStart = 0L
    private var stars = prefs.getInt("stars", 0)
    private var rewardAt = 0L; private var rewardKind = 0
    private var wrongAt = 0L; private var wrongCell = -1
    private var awaitingNext = false

    override fun createView(): View {
        val root = FrameLayout(host)
        overlay = Overlay(host)
        root.addView(overlay)
        root.addView(header(host, title))
        ask()
        return root
    }

    override fun onInsets(safe: android.graphics.Rect) { overlay.setPadding(safe.left, safe.top, safe.right, safe.bottom) }

    private fun ask() {
        wrongTried.clear()
        host.pegasus.speaker.say(q.spoken)
    }

    override fun onFrame(frame: TrackFrame) {
        val p = frame.pose ?: return
        var sx = 0f; var sy = 0f; var n = 0
        for (i in intArrayOf(PoseIdx.L_ANKLE, PoseIdx.R_ANKLE, PoseIdx.L_FOOT, PoseIdx.R_FOOT)) {
            if (p.visibility[i] < 0.5f) continue
            sx += p.image[i].x; sy += p.image[i].y; n++
        }
        if (n >= 2) { feet = floatArrayOf(sx / n, sy / n); feetAt = System.currentTimeMillis() }
    }

    override fun onVsync(nowMs: Long) {
        val now = System.currentTimeMillis()
        val f = feet?.takeIf { now - feetAt < 500 }
        if (!calibrated) {
            if (f != null) {
                if (calibStart == 0L) calibStart = now
                cx = cx * 0.9f + f[0] * 0.1f; cy = cy * 0.9f + f[1] * 0.1f
                if (now - calibStart > 1200) { calibrated = true; host.pegasus.speaker.say("Zo'r! Endi to'g'ri javob ustiga boring. " + q.spoken) }
            } else calibStart = 0L
        } else if (f != null) {
            val cell = FloorLayout.cell(q.options.size, f[0], f[1], cx, cy).let { if (it in wrongTried) -1 else it }
            val chosen = selector.update(cell, nowMs)
            if (chosen >= 0) choose(chosen)
            if (awaitingNext && !selector.needReturn) { awaitingNext = false; q = quiz.next(); ask() }
        }
        overlay.invalidate()
    }

    private fun choose(cell: Int) {
        val value = q.options[cell]
        val levelChanged = quiz.answer(q, value)
        if (value == q.answer) {
            stars++
            rewardAt = System.currentTimeMillis(); rewardKind = Random.nextInt(4)
            val praise = listOf("Barakalla!", "Zo'r!", "Ofarin!", "To'g'ri!").random()
            host.pegasus.speaker.say(praise + if (levelChanged) " Endi qiyinroq savollar." else " Markazga qayting.")
            awaitingNext = true
            prefs.edit().putInt("stars", stars).putInt("mathLevel", quiz.level).apply()
        } else {
            wrongTried += cell; wrongAt = System.currentTimeMillis(); wrongCell = cell
            host.pegasus.speaker.say("Yo'q, bu $value. Yana urinib ko'ring. " + q.spoken)
            if (levelChanged) prefs.edit().putInt("mathLevel", quiz.level).apply()
        }
    }

    /** Katak markazi (tasvir koordinatalarida) — bola qayerga borishi kerak. */
    private fun cellCenter(n: Int, i: Int): Pair<Float, Float> = when (n) {
        2 -> (cx + if (i == 0) -0.26f else 0.26f) to cy
        3 -> when (i) { 0 -> (cx - 0.27f) to cy; 1 -> cx to (cy + 0.1f); else -> (cx + 0.27f) to cy }
        else -> (cx + if (i % 2 == 0) -0.17f else 0.17f) to (cy + if (i < 2) 0.09f else -0.09f)
    }

    private inner class Overlay(ctx: Context) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true; setShadowLayer(8f, 0f, 2f, 0x99000000.toInt()) }
        private val d = resources.displayMetrics.density
        private val colors = intArrayOf(0xFF42A5F5.toInt(), 0xFFFFA726.toInt(), 0xFF66BB6A.toInt(), 0xFFAB47BC.toInt())
        private var sx = 1f; private var sy = 1f; private var ox = 0f; private var oy = 0f

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            val scale = maxOf(w / 3f, h / 4f); sx = 3f * scale; sy = 4f * scale
            ox = (w - sx) / 2f; oy = (h - sy) / 2f
        }
        private fun X(v: Float) = ox + v * sx
        private fun Y(v: Float) = oy + v * sy

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked != MotionEvent.ACTION_UP) return true
            // Kamera bo'lmasa: barmoq bilan ham tanlash mumkin.
            for (i in q.options.indices) {
                val (u, v) = cellCenter(q.options.size, i)
                if (kotlin.math.hypot(e.x - X(u), e.y - Y(v)) < 70 * d && i !in wrongTried) {
                    if (!calibrated) calibrated = true
                    choose(i)
                    if (awaitingNext) { awaitingNext = false; postDelayed({ q = quiz.next(); ask() }, 1200) }
                    return true
                }
            }
            return true
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val now = System.currentTimeMillis()
            // Savol kartasi
            val top = paddingTop + 76 * d
            p.color = 0xE6FFFFFF.toInt()
            c.drawRoundRect(24 * d, top, w - 24 * d, top + 120 * d, 28 * d, 28 * d, p)
            t.clearShadowLayer(); t.color = 0xFF263238.toInt(); t.textSize = 48 * d
            c.drawText(q.text, w / 2, top + 66 * d, t)
            t.textSize = 14 * d; t.color = 0xFF607D8B.toInt()
            c.drawText("${MathQuiz.LEVEL_NAMES[quiz.level]} · ★ $stars", w / 2, top + 98 * d, t)
            t.setShadowLayer(8f, 0f, 2f, 0x99000000.toInt())

            if (!calibrated) {
                t.color = Color.WHITE; t.textSize = 22 * d
                c.drawText(if (feet == null) "Oyog'ingiz ko'rinsin: 2–3 qadam orqaga" else "O'rtada turing…", w / 2, h * 0.5f, t)
            }
            // Poldagi javoblar (perspektivada yassi ellips)
            val n = q.options.size
            for (i in 0 until n) {
                val (u, v) = cellCenter(n, i)
                val x = X(u); val y = Y(v)
                val rw = 64 * d * (0.85f + (v - cy) * 2f); val rh = rw * 0.42f
                val wrong = i in wrongTried
                val stand = selector.current == i
                p.color = if (wrong) 0x99555555.toInt() else (colors[i] and 0x00FFFFFF) or 0xDD000000.toInt()
                c.drawOval(RectF(x - rw, y - rh, x + rw, y + rh), p)
                s.color = Color.WHITE; s.strokeWidth = 4 * d
                c.drawOval(RectF(x - rw, y - rh, x + rw, y + rh), s)
                if (stand && selector.progress > 0f) {
                    s.color = 0xFFFFEB3B.toInt(); s.strokeWidth = 8 * d
                    c.drawArc(RectF(x - rw - 8 * d, y - rh - 8 * d, x + rw + 8 * d, y + rh + 8 * d), -90f, 360f * selector.progress, false, s)
                }
                t.color = Color.WHITE; t.textSize = 40 * d
                c.drawText("${q.options[i]}", x, y + 14 * d, t)
                if (wrong && i == wrongCell && now - wrongAt < 1500) {
                    s.color = 0xFFFF1744.toInt(); s.strokeWidth = 14 * d
                    c.drawLine(x - rw * 0.6f, y - rw * 0.6f, x + rw * 0.6f, y + rw * 0.6f, s)
                    c.drawLine(x + rw * 0.6f, y - rw * 0.6f, x - rw * 0.6f, y + rw * 0.6f, s)
                }
            }
            // Markaz va oyoq
            if (calibrated) {
                s.color = if (selector.needReturn) 0xFFFFEB3B.toInt() else 0x88FFFFFF.toInt(); s.strokeWidth = 3 * d
                c.drawCircle(X(cx), Y(cy), 34 * d, s)
                if (selector.needReturn || awaitingNext) { t.textSize = 16 * d; t.color = Color.WHITE; c.drawText("Markazga qayting", X(cx), Y(cy) - 44 * d, t) }
            }
            feet?.let { f -> p.color = 0xFFFFEB3B.toInt(); c.drawCircle(X(f[0]), Y(f[1]), 10 * d, p) }
            // Sovg'a
            val rk = (now - rewardAt) / 1800f
            if (rk in 0f..1f) drawReward(c, w, h, rk)
            postInvalidateOnAnimation()
        }

        private fun drawReward(c: Canvas, w: Float, h: Float, k: Float) {
            val a = ((1 - k) * 255).toInt()
            when (rewardKind) {
                0 -> for (i in 0 until 14) { // yulduzlar portlashi
                    val ang = i * 2 * PI / 14; val r = k * w * 0.45f
                    t.color = Color.argb(a, 255, 214, 0); t.textSize = 40 * d
                    c.drawText("★", w / 2 + cos(ang).toFloat() * r, h * 0.45f + sin(ang).toFloat() * r, t)
                }
                1 -> for (i in 0 until 8) { // sharlar
                    val x = w * (0.1f + 0.8f * i / 7f); val y = h * (1.05f - k * 1.1f) - (i % 3) * 40 * d
                    p.color = Color.argb(a, listOf(255, 66, 102, 171)[i % 4], listOf(82, 165, 187, 71)[i % 4], listOf(82, 245, 106, 188)[i % 4])
                    c.drawOval(x - 26 * d, y - 34 * d, x + 26 * d, y + 34 * d, p)
                    s.color = Color.argb(a, 255, 255, 255); s.strokeWidth = 2 * d; c.drawLine(x, y + 34 * d, x, y + 90 * d, s)
                }
                2 -> for (i in 0 until 40) { // konfetti
                    val rnd = Random(i)
                    val x = w * rnd.nextFloat(); val y = h * (k * 1.2f) * (0.5f + rnd.nextFloat())
                    p.color = Color.argb(a, rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256))
                    c.drawRect(x, y, x + 10 * d, y + 16 * d, p)
                }
                else -> { // hayvoncha stikeri
                    t.textSize = (90 + 60 * sin(k * PI).toFloat()) * d; t.color = Color.argb(a, 255, 255, 255)
                    c.drawText(listOf("🐱", "🦁", "🐰", "🐼", "🦒", "🐘")[stars % 6], w / 2, h * 0.55f, t)
                }
            }
            t.textSize = 34 * d; t.color = Color.argb(a, 255, 255, 255)
            c.drawText("Barakalla!", w / 2, h * 0.38f, t)
        }
    }
}

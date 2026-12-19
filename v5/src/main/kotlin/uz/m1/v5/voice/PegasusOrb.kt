package uz.m1.v5.voice

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Pegasus tugmasi va gap pufagi. Bosish — bir gap tinglash; uzoq bosish — "Pegasus" rejimi.
 * Halqa ovoz balandligiga qarab "nafas oladi"; yashil chegarali halqa — doimiy tinglash yoqilgan.
 */
class PegasusOrb(context: Context, private val pegasus: Pegasus) : FrameLayout(context), Pegasus.View {
    private val bubble = TextView(context).apply {
        setTextColor(Palette.text); textSize = 14f
        setPadding(context.dp(14), context.dp(10), context.dp(14), context.dp(10))
        background = rounded(0xEE151B26.toInt(), context.dp(16f), context.dp(1), Palette.line)
        visibility = GONE
        maxWidth = context.dp(280)
    }
    private val button = OrbButton(context)
    private var hideAt = 0L

    init {
        clipChildren = false
        addView(bubble, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            bottomMargin = context.dp(72)
        })
        addView(button, LayoutParams(context.dp(60), context.dp(60), Gravity.BOTTOM or Gravity.END))
        button.setOnClickListener { pegasus.tap() }
        button.setOnLongClickListener { pegasus.setWake(!pegasus.wakeMode); true }
        button.contentDescription = "Pegasus"
        pegasus.view = this
    }

    override fun onState(state: Pegasus.State, wakeMode: Boolean) {
        button.state = state; button.wake = wakeMode; button.invalidate()
    }

    override fun onLevel(level: Float) { button.level = level; button.invalidate() }

    override fun onText(heard: String?, reply: String?) {
        val s = buildString {
            if (heard != null) append("“").append(heard).append("”")
            if (reply != null) { if (isNotEmpty()) append('\n'); append(reply) }
        }
        bubble.text = s
        bubble.visibility = VISIBLE
        hideAt = SystemClock.uptimeMillis() + if (reply != null) 5000 else 3000
        removeCallbacks(hider)
        postDelayed(hider, hideAt - SystemClock.uptimeMillis())
    }

    private val hider = Runnable { if (SystemClock.uptimeMillis() >= hideAt - 10) bubble.visibility = GONE }

    private class OrbButton(context: Context) : View(context) {
        var state = Pegasus.State.IDLE
        var wake = false
        var level = 0f
        private var shown = 0f
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = context.dp(3f) }
        private val mic = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = context.dp(2.4f); strokeCap = Paint.Cap.ROUND }
        private val path = Path()

        init { isClickable = true; elevation = context.dp(10f) }

        override fun onDraw(c: Canvas) {
            val cx = width / 2f; val cy = height / 2f
            val r = minOf(cx, cy) - context.dp(6f)
            shown += (level - shown) * 0.35f
            fill.color = when (state) {
                Pegasus.State.LISTENING -> Palette.accent
                Pegasus.State.THINKING -> Palette.warn
                Pegasus.State.SPEAKING -> Palette.good
                Pegasus.State.IDLE -> Palette.surfaceHi
            }
            if (state == Pegasus.State.LISTENING) {
                fill.alpha = 70
                c.drawCircle(cx, cy, r + context.dp(5f) * shown, fill)
                fill.alpha = 255
            }
            c.drawCircle(cx, cy, r, fill)
            ring.color = if (wake) Palette.good else Palette.line
            c.drawCircle(cx, cy, r, ring)
            // Mikrofon belgisi.
            val u = r / 10f
            path.reset()
            path.addRoundRect(cx - 2.2f * u, cy - 5.5f * u, cx + 2.2f * u, cy + 1.5f * u, 2.2f * u, 2.2f * u, Path.Direction.CW)
            c.drawPath(path, mic)
            c.drawArc(cx - 3.8f * u, cy - 3.5f * u, cx + 3.8f * u, cy + 3.6f * u, 20f, 140f, false, mic)
            c.drawLine(cx, cy + 3.6f * u, cx, cy + 5.6f * u, mic)
            if (state == Pegasus.State.LISTENING && kotlin.math.abs(level - shown) > 0.01f) postInvalidateOnAnimation()
        }
    }
}

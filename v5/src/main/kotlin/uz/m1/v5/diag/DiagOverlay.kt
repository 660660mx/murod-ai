package uz.m1.v5.diag

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded

/**
 * Diagnostika oynasi: fps, kechikish, xotira, harorat va kuzatuv ishonchi.
 * Har qator oldida rangli nuqta: yashil = me'yorda (NF-01), sariq = chegarada, qizil = yomon.
 * Oyna 4 marta/soniya yangilanadi; uni barmoq bilan surib boshqa joyga qo'yish mumkin.
 */
class DiagOverlay(context: Context) : View(context) {
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.text; textSize = context.dp(11.5f); typeface = Typeface.MONOSPACE
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lines = ArrayList<Pair<Int, String>>(8)
    private val pad = context.dp(10f)
    private val lineH = context.dp(16f)
    private var lastBuild = 0L

    init {
        background = rounded(0xD9101622.toInt(), context.dp(14f), context.dp(1), Palette.line)
        elevation = context.dp(8f)
    }

    /** Asosiy oqimdan har ekran kadrida chaqiriladi; matnni faqat 250 ms da bir quradi. */
    fun tick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastBuild < 250) return
        lastBuild = now
        Diag.refreshSensors(context)
        build(now)
        val w = (pad * 2 + lines.maxOf { textPaint.measureText(it.second) } + context.dp(14f)).toInt()
        val h = (pad * 2 + lines.size * lineH).toInt()
        if (layoutParams != null && (layoutParams.width != w || layoutParams.height != h)) {
            layoutParams = layoutParams.apply { width = w; height = h }
        }
        invalidate()
    }

    private fun level(good: Boolean, ok: Boolean) = when {
        good -> Palette.good
        ok -> Palette.warn
        else -> Palette.bad
    }

    private fun pct(v: Float) = if (v < 0.02f) "—" else "${(v * 100).toInt()}%"

    private fun build(now: Long) {
        lines.clear()
        val ui = Diag.uiFps.rate(now)
        val j = Diag.uiJank
        lines += level(j.p95() <= 17.5f, j.p95() <= 25f) to
            "UI   ${ui.toInt()} fps  p95 ${"%.1f".format(j.p95())} ms  qotish ${j.janks}"
        val tf = Diag.trackFps.rate(now)
        val p50 = Diag.latency.percentile(0.5f)
        val p95 = Diag.latency.percentile(0.95f)
        val active = Diag.models != "o'chiq"
        lines += (if (!active) Palette.textDim else level(tf >= 29f, tf >= 24f)) to
            "Kuz. ${tf.toInt()} fps  kamera ${Diag.cameraFps.rate(now).toInt()} fps"
        lines += (if (!active) Palette.textDim else level(p95 <= 45f, p95 <= 80f)) to
            "Kech. ${p50.toInt()}/${p95.toInt()} ms (median/p95)"
        lines += (if (!active) Palette.textDim else Palette.hand) to
            "Qo'l ${pct(Diag.hand.value)}  Yuz ${pct(Diag.face.value)}  Tana ${pct(Diag.pose.value)}"
        val (used, max) = Diag.javaHeapMb()
        lines += level(used < max * 0.6f, used < max * 0.85f) to
            "Xotira Java $used/$max MB  native ${Diag.nativeHeapMb()} MB"
        val t = Diag.batteryTempC
        val ts = Diag.thermalStatus
        lines += level(ts <= 1 && (t.isNaN() || t < 40f), ts <= 2 && (t.isNaN() || t < 44f)) to
            "Harorat ${if (t.isNaN()) "—" else "%.1f°C".format(t)}  ${Diag.thermalLabel(ts)}"
        lines += Palette.textDim to "Model ${Diag.models}"
        lines += Palette.textDim to "Kamera ${Diag.camera}  sifat ${Diag.tier}"
        lines += Palette.textDim to "Ovoz ${Diag.voice.take(34)}  ${Diag.voiceMs} ms"
        lines += Palette.textDim to "Tarmoq ${Diag.net.take(40)}"
        Diag.lastError?.let { lines += Palette.bad to "Xato: ${it.take(40)}" }
    }

    override fun onDraw(c: Canvas) {
        var y = pad + lineH * 0.75f
        val r = context.dp(3.5f)
        for ((color, s) in lines) {
            dotPaint.color = color
            c.drawCircle(pad + r, y - r * 1.1f, r, dotPaint)
            c.drawText(s, pad + r * 2 + context.dp(6f), y, textPaint)
            y += lineH
        }
    }

    private var downX = 0f
    private var downY = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.rawX - translationX; downY = e.rawY - translationY }
            MotionEvent.ACTION_MOVE -> { translationX = e.rawX - downX; translationY = e.rawY - downY }
        }
        return true
    }
}

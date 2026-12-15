package uz.m1.browser

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import uz.m1.core.GestureEngine
import uz.m1.core.GestureEvent
import uz.m1.core.HandSpace
import uz.m1.core.Pose
import uz.m1.core.Side
import uz.m1.core.View3
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Kamera oynasi: kichik holatda sahifa ustida suzib turadi, katta holatda kuzatuv sinovini ko'rsatadi.
 * U ekranda ekan, kamera ishlayapti; to'xtatish tugmasi doim ko'rinib turadi.
 */
@SuppressLint("ViewConstructor")
class CameraPanel(
    private val activity: ComponentActivity,
    private val prefs: Prefs,
    private val onClosed: () -> Unit,
    private val onGesture: (GestureEvent) -> Unit,
) : FrameLayout(activity) {
    private val preview = PreviewView(activity).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
    }
    private val overlay = HandOverlay(activity)
    private val status = activity.label("", 13f).apply {
        background = rounded(0xCC0E1116.toInt(), activity.dp(12))
        setPadding(activity.dp(10), activity.dp(5), activity.dp(10), activity.dp(5))
    }
    private val details: TextView = activity.label("", 14f).apply { setLineSpacing(0f, 1.25f) }
    private val metrics: TextView = activity.label("", 13f, Palette.muted).apply { setLineSpacing(0f, 1.2f) }
    private val sheet = LinearLayout(activity)
    private val flip = activity.iconButton(R.drawable.ic_flip, "Old yoki orqa kamera") {
        prefs.frontCamera = !prefs.frontCamera
        start()
    }
    private val size = activity.iconButton(R.drawable.ic_expand, "Kattalashtirish") { expanded = !expanded }
    private val close = activity.iconButton(R.drawable.ic_stop, "Kamerani to‘xtatish") { stop() }

    private var note: String? = null
    private val engine = HandEngine(activity, prefs, ::onFrame, { message -> hide(); onError(message) }) { note = it; if (it != null) status.text = it }
    /** 2D rejimda ham siltash va shakllar buyruq beradi. */
    private val space = HandSpace()
    val gestures = GestureEngine()
    var onError: (String) -> Unit = {}
    val running get() = engine.running

    private val silence = Runnable { clear() }

    var expanded = false
        set(value) { field = value; layoutFor(value) }

    init {
        setBackgroundColor(Color.BLACK)
        visibility = View.GONE
        elevation = activity.dp(8).toFloat()
        clipToOutline = true
        isClickable = true
        addView(preview, LayoutParams(MATCH, MATCH))
        addView(overlay, LayoutParams(MATCH, MATCH))
        addView(status, LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START).apply {
            setMargins(activity.dp(8), activity.dp(8), 0, 0)
        })
        sheet.apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xE61A2029.toInt(), activity.dp(16))
            setPadding(activity.dp(16), activity.dp(12), activity.dp(16), activity.dp(8))
            addView(details)
            addView(metrics, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = activity.dp(8) })
            addView(toggle("Ikki qo‘lni kuzatish", prefs.twoHands) { prefs.twoHands = it })
            addView(toggle("Chap va o‘ngni almashtirish", prefs.calibration.swapSides) { prefs.calibration = prefs.calibration.copy(swapSides = it) })
        }
        addView(sheet, LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply {
            setMargins(activity.dp(12), 0, activity.dp(12), activity.dp(68))
        })
        addView(LinearLayout(activity).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(0x990E1116.toInt())
            for (b in listOf(flip, size, close)) addView(b, LinearLayout.LayoutParams(activity.dp(48), activity.dp(48)))
        }, LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        close.imageTintList = android.content.res.ColorStateList.valueOf(Palette.red)
    }

    private fun toggle(text: String, value: Boolean, change: (Boolean) -> Unit) = Switch(activity).apply {
        this.text = text
        textSize = 15f
        setTextColor(Palette.text)
        minimumHeight = activity.dp(48)
        isChecked = value
        setOnCheckedChangeListener { _: CompoundButton, on: Boolean -> change(on); start() }
    }

    fun start() {
        visibility = View.VISIBLE
        clear()
        status.text = "Kamera ochilmoqda…"
        details.text = "Kamera va qo‘l modeli ishga tushmoqda…"
        layoutFor(expanded)
        keepScreenOn = true
        space.reset()
        gestures.reset()
        gestures.profile = prefs.calibration.profile
        gestures.templates.clear()
        gestures.templates += prefs.templates
        engine.start(if (prefs.frontCamera) CameraUse.FRONT else CameraUse.REAR, preview)
    }

    fun stop() {
        engine.stop()
        hide()
    }

    private fun hide() {
        removeCallbacks(silence)
        clear()
        keepScreenOn = false
        visibility = View.GONE
        expanded = false
        onClosed()
    }

    /** Kadr kelmay qolganda yoki ilova fonga o'tganda eski qo'l ko'rinib turmasin. */
    fun clear() {
        overlay.show(null)
        status.text = "Qo‘l yo‘q"
        details.text = "Qo‘l ko‘rinmayapti. Kaftingizni kameraga ko‘rsating."
        metrics.text = ""
    }

    private fun onFrame(f: HandFrame) {
        removeCallbacks(silence)
        postDelayed(silence, 500)
        overlay.show(f)
        if (prefs.gestures2d) {
            space.handScale = prefs.calibration.handScale
            val placed = space.place(f.hands, f.aspect, f.meta.focal, f.mirrored, VIEW, false, f.capturedAt)
            gestures.update(placed, f.receivedAt, Pose.IDENTITY).second.forEach(onGesture)
        }
        status.text = note ?: when (f.hands.size) {
            0 -> "Qo‘l yo‘q"
            1 -> "1 ta qo‘l"
            else -> "${f.hands.size} ta qo‘l"
        }
        if (!expanded) return
        details.text = if (f.hands.isEmpty()) {
            "Qo‘l ko‘rinmayapti. Kaftingizni kameraga ko‘rsating."
        } else f.hands.joinToString("\n") { h ->
            val side = if (h.side == Side.LEFT) "Chap qo‘l" else "O‘ng qo‘l"
            val speed = (h.speed * 10).roundToInt() / 10f
            "$side: ${h.extendedFingers} barmoq ochiq, yo‘nalish ${h.directionDeg.roundToInt()}°, " +
                "tezlik $speed, ishonch ${(h.score * 100).roundToInt()}%"
        }
        metrics.text = "${f.fps} FPS, kechikish ${f.latencyMs} ms, ${if (f.gpu) "GPU" else "CPU"}\n" +
            "Yo‘qoldi ${f.lost}, tiklandi ${f.recovered}, nusxa o‘chirildi ${f.duplicates}"
    }

    private fun layoutFor(full: Boolean) {
        val d = { v: Int -> activity.dp(v) }
        translationX = 0f
        translationY = 0f
        sheet.visibility = if (full) View.VISIBLE else View.GONE
        size.setImageResource(if (full) R.drawable.ic_shrink else R.drawable.ic_expand)
        size.contentDescription = if (full) "Kichraytirish" else "Kattalashtirish"
        outlineProvider = if (full) null else ViewOutlineProvider.BACKGROUND
        background = rounded(Color.BLACK, if (full) 0 else d(16))
        layoutParams = if (full) LayoutParams(MATCH, MATCH)
        else LayoutParams(d(148), d(220), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, d(12), d(68)) }
    }

    private companion object { val VIEW = View3(1080f, 1900f, .87f) }

    // Kichik oynani barmoq bilan surish; tugmalar o'z bosishini o'zi oladi.
    private val slop = ViewConfiguration.get(activity).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var baseX = 0f
    private var baseY = 0f
    private var moved = false

    private fun remember(e: MotionEvent) {
        downX = e.rawX; downY = e.rawY; baseX = translationX; baseY = translationY; moved = false
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (expanded) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> remember(e)
            MotionEvent.ACTION_MOVE -> return abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop
        }
        return false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (expanded) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> remember(e)
            MotionEvent.ACTION_MOVE -> {
                if (abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop) moved = true
                val area = parent as View
                if (moved) {
                    translationX = (baseX + e.rawX - downX).coerceIn(-left.toFloat(), (area.width - right).toFloat())
                    translationY = (baseY + e.rawY - downY).coerceIn(-top.toFloat(), (area.height - bottom).toFloat())
                }
            }
            MotionEvent.ACTION_UP -> if (!moved) performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!expanded) expanded = true
        return true
    }
}

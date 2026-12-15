package uz.m1.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import uz.m1.core.Interaction
import uz.m1.core.Quat
import uz.m1.core.SpaceWindow
import uz.m1.core.Vec3
import uz.m1.core.View3
import kotlin.math.atan2
import kotlin.math.hypot

/** Fazodagi bitta brauzer oynasi: sarlavha, tugmalar va jonli sahifa. */
@SuppressLint("ViewConstructor")
class WindowView(context: Context, val window: SpaceWindow, val tab: Tab, private val act: (WindowView, Action) -> Unit) : LinearLayout(context) {
    enum class Action { BACK, MORE, CLOSE }
    private val name = context.label("", 14f).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER_VERTICAL }
    private val mark = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER; imageTintList = ColorStateList.valueOf(Palette.muted) }
    val body = FrameLayout(context)
    private val resize = ImageView(context).apply { setImageResource(R.drawable.ic_resize); imageTintList = ColorStateList.valueOf(0x99FFFFFF.toInt()); scaleType = ImageView.ScaleType.CENTER }

    init {
        orientation = VERTICAL
        setBackgroundColor(if (tab.private) Palette.private else Palette.surface)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, context.dp(14).toFloat())
        }
        clipToOutline = true
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(context.iconButton(R.drawable.ic_back, "Orqaga") { act(this@WindowView, Action.BACK) }, LayoutParams(context.dp(44), MATCH))
            addView(mark, LayoutParams(context.dp(24), MATCH))
            addView(name, LayoutParams(0, MATCH, 1f))
            addView(context.iconButton(R.drawable.ic_menu, "Oyna menyusi") { act(this@WindowView, Action.MORE) }, LayoutParams(context.dp(44), MATCH))
            addView(context.iconButton(R.drawable.ic_close, "Yopish") { act(this@WindowView, Action.CLOSE) }, LayoutParams(context.dp(44), MATCH))
        }, LayoutParams(MATCH, context.dp(TITLE_DP)))
        addView(FrameLayout(context).apply {
            addView(body, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(resize, FrameLayout.LayoutParams(context.dp(28), context.dp(28), Gravity.BOTTOM or Gravity.END))
        }, LayoutParams(MATCH, 0, 1f))
        refresh()
    }

    /** Uxlayotgan oyna: sahifa xotiradan bo'shatilgan, so'nggi surati turibdi. Tegilganda uyg'onadi. */
    var sleeping = false
    fun sleep(shot: android.graphics.Bitmap?) {
        sleeping = true; body.removeAllViews()
        body.addView(if (shot != null) ImageView(context).apply { setImageBitmap(shot); scaleType = ImageView.ScaleType.CENTER_CROP; alpha = .86f }
        else LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER; setPadding(context.dp(16), 0, context.dp(16), 0)
            addView(context.label(tab.title, 18f).apply { gravity = Gravity.CENTER; maxLines = 3 }); addView(context.label(android.net.Uri.parse(tab.url ?: "").host.orEmpty(), 14f, Palette.muted).apply { gravity = Gravity.CENTER; setPadding(0, context.dp(6), 0, 0) }) }, FrameLayout.LayoutParams(MATCH, MATCH))
        refresh()
    }

    fun refresh() {
        name.text = if (tab.error != null) tab.error else tab.title
        val secure = tab.url?.startsWith("https://") == true
        mark.setImageResource(if (window.locked) R.drawable.ic_pin else if (window.group != 0) R.drawable.ic_group else if (secure) R.drawable.ic_lock else R.drawable.ic_warning)
        resize.visibility = if (window.locked) View.GONE else View.VISIBLE
    }

    companion object { const val TITLE_DP = 40 }
}

/**
 * Oynalarni perspektivada chizadigan qatlam. Har bir bola jonli View bo'lib qoladi,
 * teginishlar teskari matritsa bilan uning ichki koordinatasiga o'tkaziladi.
 */
@SuppressLint("ViewConstructor")
class SpatialLayer(context: Context, private val ui: Interaction) : ViewGroup(context) {
    var view3 = View3(1080f, 1920f, .87f)
        private set
    private val matrices = HashMap<View, Matrix>()
    private var order = emptyList<View>()

    /** Bo'sh joyni surganda: piksellarda siljish. */
    var onLook: (Float, Float) -> Unit = { _, _ -> }
    /** Bo'sh joyda ikki barmoq: yaqinlashtirish. */
    var onZoom: (Float) -> Unit = {}
    var onTouched: (WindowView) -> Unit = {}
    /** Telefon bo'ylab 1 piksel fazoda necha metr: oyna 1:1 ko'rinadigan masofada. */
    val pxPerMeter get() = base / REF
    private var base = 1900f
    /** So'nggi teginish balandligi: klaviatura ochilganda o'sha joy ko'rinib turishi kerak. */
    var lastTouchY = 0f; private set

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        base = maxOf(w, h) / 2f / kotlin.math.tan(SpaceScreen.FOV / 2)
        ui.titleHeight = context.dp(WindowView.TITLE_DP) / pxPerMeter
        ui.cornerSize = context.dp(30) / pxPerMeter
    }

    init { setWillNotDraw(false); isMotionEventSplittingEnabled = false }

    val windows get() = List(childCount) { getChildAt(it) as WindowView }

    fun update(v: View3) {
        view3 = v
        matrices.clear()
        for (w in windows) {
            if (w.width == 0) continue
            val m = v.homography(w.window.pose, w.window.w, w.window.h, w.width.toFloat(), w.height.toFloat()) ?: continue
            matrices[w] = Matrix().apply { setValues(m) }
        }
        order = windows.sortedByDescending { (it.window.pose.pos - v.camera.pos).length() }
        invalidate()
    }

    override fun onMeasure(ws: Int, hs: Int) {
        setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs))
        for (w in windows) {
            val k = pxPerMeter
            w.measure(MeasureSpec.makeMeasureSpec((w.window.width * k).toInt().coerceIn(200, 2400), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec((w.window.height * k).toInt().coerceIn(200, 2800), MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) { for (w in windows) w.layout(0, 0, w.measuredWidth, w.measuredHeight) }

    override fun dispatchDraw(canvas: Canvas) {
        val time = drawingTime
        for (v in order) {
            val m = matrices[v] ?: continue
            canvas.save(); canvas.concat(m); drawChild(canvas, v, time); canvas.restore()
        }
    }

    /** Qo'ldan kelgan bosishni oynaga uzatadi; x, y — 0..1. */
    private val downs = HashMap<Int, Long>()
    fun touch(id: Int, action: Int, x: Float, y: Float) {
        val w = windows.firstOrNull { it.window.id == id } ?: return
        val now = android.os.SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downs[id] = now
        val e = MotionEvent.obtain(downs[id] ?: now, now, action, x * w.width, y * w.height, 0)
        e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        if (action == MotionEvent.ACTION_DOWN) matrices[w]?.let { m -> val p = floatArrayOf(x * w.width, y * w.height); m.mapPoints(p); lastTouchY = p[1] }
        w.dispatchTouchEvent(e)
        e.recycle()
    }

    /** Qisqa bosish. */
    fun tap(id: Int, x: Float, y: Float) { touch(id, MotionEvent.ACTION_DOWN, x, y); postDelayed({ touch(id, MotionEvent.ACTION_UP, x, y) }, 45) }

    /** Ikki qo'l bitta sahifada: haqiqiy ikki barmoqli sensor hodisasi. */
    private val twoDown = HashMap<Int, Long>()
    fun twoTouch(t: uz.m1.core.SpaceEvent.TwoTouch) {
        val w = windows.firstOrNull { it.window.id == t.window } ?: return
        val now = android.os.SystemClock.uptimeMillis(); val down = downs[t.window] ?: now
        val props = Array(2) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val at = Array(2) { i -> MotionEvent.PointerCoords().apply { x = (if (i == 0) t.x0 else t.x1) * w.width; y = (if (i == 0) t.y0 else t.y1) * w.height; pressure = 1f; size = 1f } }
        fun send(a: Int, n: Int) { val e = MotionEvent.obtain(down, now, a, n, props, at, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0); w.dispatchTouchEvent(e); e.recycle() }
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        when (t.phase) {
            uz.m1.core.SpaceEvent.Phase.DOWN -> { twoDown[t.window] = now; send(MotionEvent.ACTION_POINTER_DOWN or second, 2) }
            uz.m1.core.SpaceEvent.Phase.MOVE -> if (twoDown.containsKey(t.window)) send(MotionEvent.ACTION_MOVE, 2)
            else -> if (twoDown.remove(t.window) != null) { send(MotionEvent.ACTION_POINTER_UP or second, 2); send(MotionEvent.ACTION_UP, 1) }
        }
    }

    // ---------- Oddiy barmoq bilan boshqarish ----------

    private var target: WindowView? = null
    private var mode = Mode.NONE
    private enum class Mode { NONE, CONTENT, MOVE, RESIZE, PINCH, LOOK, ZOOM }
    private var lastX = 0f; private var lastY = 0f; private var span = 1f; private var angle = 0f
    private val inverse = Matrix()

    private fun hit(x: Float, y: Float): Pair<WindowView, FloatArray>? {
        for (v in order.asReversed()) {
            val m = matrices[v] ?: continue
            val i = Matrix(); if (!m.invert(i)) continue
            val p = floatArrayOf(x, y); i.mapPoints(p)
            if (p[0] >= 0 && p[1] >= 0 && p[0] < v.width && p[1] < v.height) return (v as WindowView) to p
        }
        return null
    }

    override fun onInterceptTouchEvent(e: MotionEvent) = true

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val h = hit(e.x, e.y); lastTouchY = e.y
                h?.first?.let { onTouched(it) }
                target = h?.first; lastX = e.x; lastY = e.y
                val edge = context.dp(WindowView.TITLE_DP); val w = h?.first
                mode = when {
                    w == null -> Mode.LOOK
                    !w.window.locked && h.second[1] < edge && h.second[0] > edge && h.second[0] < w.width - 2 * context.dp(44) -> Mode.MOVE
                    !w.window.locked && w.width - h.second[0] < context.dp(30) && w.height - h.second[1] < context.dp(30) -> Mode.RESIZE
                    else -> Mode.CONTENT
                }
                if (w != null) matrices[w]?.invert(inverse)
                if (mode == Mode.CONTENT) send(e)
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (e.pointerCount == 2) {
                if (mode == Mode.CONTENT) send(e) // sahifaning o'zi kattalashadi
                else { mode = if (mode == Mode.MOVE) Mode.PINCH else Mode.ZOOM; measure(e) }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - lastX; val dy = e.y - lastY
                val w = target?.window
                when (mode) {
                    Mode.CONTENT -> send(e)
                    Mode.MOVE -> {
                        val depth = -view3.worldToCamera.apply(w!!.pose.pos).z
                        shift(w, view3.camera.rot.rotate(Vec3(dx, -dy, 0f) * (depth / view3.focal)))
                    }
                    Mode.RESIZE -> {
                        val depth = -view3.worldToCamera.apply(w!!.pose.pos).z; val k = depth / view3.focal / w.scale
                        val nw = (w.width + dx * k).coerceIn(.10f, .60f); val nh = (w.height + dy * k).coerceIn(.12f, .60f)
                        w.pose = w.pose.copy(pos = w.pose.apply(Vec3((nw - w.width) / 2, -(nh - w.height) / 2, 0f) * w.scale))
                        w.width = nw; w.height = nh
                    }
                    Mode.PINCH -> if (e.pointerCount > 1) {
                        val s0 = span; val a0 = angle; measure(e)
                        w!!.scale = (w.scale * span / s0).coerceIn(.4f, 3f)
                        val axis = w.pose.rot.rotate(Vec3(0f, 0f, 1f))
                        w.pose = w.pose.copy(rot = (Quat.axis(axis, a0 - angle) * w.pose.rot).normalized())
                    }
                    Mode.LOOK -> onLook(dx, dy)
                    Mode.ZOOM -> if (e.pointerCount > 1) { val s0 = span; measure(e); onZoom(span / s0) }
                    Mode.NONE -> Unit
                }
                lastX = e.x; lastY = e.y
            }
            MotionEvent.ACTION_POINTER_UP -> if (mode == Mode.CONTENT) send(e) else mode = Mode.NONE
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (mode == Mode.CONTENT) send(e)
                target?.window?.let { if (mode == Mode.RESIZE) requestLayout() }
                mode = Mode.NONE; target = null
            }
        }
        return true
    }

    private fun shift(w: SpaceWindow, d: Vec3) {
        for (o in ui.windows) if (o === w || (w.group != 0 && o.group == w.group && !o.locked)) o.pose = o.pose.copy(pos = o.pose.pos + d)
    }

    private fun measure(e: MotionEvent) {
        val x = e.getX(1) - e.getX(0); val y = e.getY(1) - e.getY(0)
        span = hypot(x, y).coerceAtLeast(20f); angle = atan2(y, x)
    }

    private fun send(e: MotionEvent) {
        val c = MotionEvent.obtain(e); c.transform(inverse)
        target?.dispatchTouchEvent(c); c.recycle()
    }

    companion object {
        /** Oyna shu masofada turganda sahifa piksellari ekran piksellariga teng. */
        const val REF = 0.52f
    }
}

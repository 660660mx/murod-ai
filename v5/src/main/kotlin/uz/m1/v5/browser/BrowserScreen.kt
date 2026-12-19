package uz.m1.v5.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.media.AudioManager
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HeadAnalysis
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.kernel.gesture.PalmGestures
import uz.m1.v5.kernel.space.SpaceLayout
import uz.m1.v5.kernel.voice.Command
import uz.m1.v5.kernel.voice.Intent
import uz.m1.v5.screens.Screen
import uz.m1.v5.screens.header
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import java.net.URLEncoder

/**
 * Virtual 3D brauzer (R-201..203).
 *  - Oynalar atrofingizdagi silindr devorida; bo'sh joyni surib (yoki boshni burib) atrofga qaraysiz.
 *  - Oynani sarlavhasidan ushlab (barmoq yoki qo'l chimchilashi bilan) boshqa joyga qo'yasiz.
 *  - Video/musiqa: ochiq kaftni tutish — pauza/davom; chapga/o'ngga siltash — 10 s orqaga/oldinga;
 *    yuqoriga/pastga — ovoz. "O'yin" rejimida siltash strelka tugmalarini bosadi (saytdagi o'yinlar uchun).
 *  - Hamma narsa ovoz bilan ham: qidir, och, pastga, bos, yoz, pauza, keyingi, to'liq ekran...
 */
class BrowserScreen(host: MainActivity, private val pending: Command? = null) : Screen(host), WebWindow.Callbacks {
    override val title = "3D brauzer"
    private val prefs = host.getSharedPreferences("browser", Context.MODE_PRIVATE)
    private var handOn = prefs.getBoolean("hand", true)
    private var headOn = prefs.getBoolean("head", false)
    private var gameMode = false
    override val features: Set<Feature> get() = buildSet {
        if (handOn) add(Feature.HAND)
        if (headOn) add(Feature.FACE)
    }
    override val edgeToEdge = true

    private val layout = SpaceLayout()
    private val windows = LinkedHashMap<Int, WebWindow>()
    private val gestures = PalmGestures()
    private lateinit var wall: Wall
    private lateinit var root: FrameLayout
    private lateinit var column: LinearLayout
    private lateinit var address: EditText
    private lateinit var hud: TextView
    private var fullscreen: View? = null
    private var exitFullscreen: (() -> Unit)? = null
    private var maximized: Int? = null
    private var lastNs = 0L
    @Volatile private var headYaw = 0f
    private var hudUntil = 0L

    override val textTarget: EditText? get() = if (::address.isInitialized && address.hasFocus()) address else null

    override fun createView(): View {
        val h = host
        root = FrameLayout(h)
        column = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        val chips = LinearLayout(h).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(Ui.chip(h, "Qo'l", handOn, Palette.hand) { handOn = it; prefs.edit().putBoolean("hand", it).apply(); h.applyTracking() })
        chips.addView(View(h), LinearLayout.LayoutParams(h.dp(6), 1))
        chips.addView(Ui.chip(h, "Bosh", headOn, Palette.face) { headOn = it; prefs.edit().putBoolean("head", it).apply(); if (!it) layout.lookOffset = 0f; h.applyTracking() })
        column.addView(header(h, title, chips))

        wall = Wall(h)
        column.addView(wall, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(dock(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        hud = TextView(h).apply {
            textSize = 18f; setTextColor(Palette.text); gravity = Gravity.CENTER
            background = rounded(0xE6151B26.toInt(), h.dp(20f)); setPadding(h.dp(18), h.dp(12), h.dp(18), h.dp(12))
            visibility = View.GONE; elevation = h.dp(20f)
        }
        root.addView(hud, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        restore()
        if (windows.isEmpty() && pending == null) openWindow("https://www.google.com")
        pending?.let { cmd -> wall.post { onCommand(cmd) } }
        return root
    }

    override fun onInsets(safe: Rect) { column.setPadding(safe.left, safe.top, safe.right, safe.bottom) }

    private fun dock(): View {
        val h = host
        val row = LinearLayout(h).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(h.dp(12), h.dp(8), h.dp(84), h.dp(10))
        }
        address = EditText(h).apply {
            hint = "Qidirish yoki manzil"; setHintTextColor(Palette.textDim); setTextColor(Palette.text); textSize = 15f
            isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI or android.text.InputType.TYPE_CLASS_TEXT
            background = rounded(Palette.surface, h.dp(22f), h.dp(1), Palette.line)
            setPadding(h.dp(16), 0, h.dp(16), 0); minHeight = h.dp(48)
            setOnEditorActionListener { v, _, _ -> go(v.text.toString()); true }
        }
        row.addView(address, LinearLayout.LayoutParams(0, h.dp(48), 1f))
        row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        row.addView(Ui.button(h, "+") { openWindow("https://www.google.com") }.apply { minWidth = h.dp(52) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, h.dp(48)))
        row.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        row.addView(Ui.chip(h, "O'yin", gameMode, Palette.warn) { gameMode = it; showHud(if (it) "O'yin rejimi: siltash = strelkalar" else "O'yin rejimi o'chdi") })
        return row
    }

    private fun go(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains('.') && !t.contains(' ') -> "https://$t"
            else -> "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        }
        val w = focusedWindow()
        if (w == null) openWindow(url) else { w.load(url); layout.focus(w.wid) }
        (host.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(address.windowToken, 0)
        address.clearFocus()
    }

    // ---------- Oynalar ----------

    private fun openWindow(url: String, yaw: Float? = null, height: Float = 0f, widthDeg: Float = 58f): WebWindow? {
        if (windows.size >= MAX_WINDOWS) { showHud("Ko'pi bilan $MAX_WINDOWS oyna: birini yoping"); return null }
        val sw = layout.add(yaw, widthDeg).also { it.height = height; it.aspect = 0.62f }
        val w = WebWindow(host, sw.id, this)
        windows[sw.id] = w
        wall.addView(w)
        w.load(url)
        layout.focus(sw.id)
        return w
    }

    private fun focusedWindow(): WebWindow? = maximized?.let { windows[it] } ?: layout.focused()?.let { windows[it.id] }

    override fun onFocusRequest(w: WebWindow) { layout.focus(w.wid) }
    override fun onDrag(w: WebWindow, dx: Float, dy: Float) { if (maximized == null) layout.move(w.wid, dx, dy, wall.width.toFloat(), wall.height.toFloat()) }
    override fun onResize(w: WebWindow, factor: Float) { layout.resize(w.wid, factor) }
    override fun onPageChanged(w: WebWindow) { save() }

    override fun onClose(w: WebWindow) {
        if (maximized == w.wid) maximized = null
        windows.remove(w.wid); layout.remove(w.wid)
        wall.removeView(w); w.destroy()
        save()
    }

    override fun onFullscreen(view: View?, exit: () -> Unit) {
        fullscreen?.let { root.removeView(it) }
        fullscreen = view
        exitFullscreen = if (view != null) exit else null
        if (view != null) root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { })
    }

    private fun toggleMaximize(): String {
        val w = focusedWindow() ?: return "Oyna yo'q."
        maximized = if (maximized == w.wid) null else w.wid
        return if (maximized != null) "To'liq ekran." else "Fazoviy ko'rinish."
    }

    // ---------- Kadr ----------

    override fun onVsync(nowMs: Long) {
        if (!::wall.isInitialized) return
        val ns = System.nanoTime()
        val dt = if (lastNs == 0L) 1 / 60f else ((ns - lastNs) / 1e9f).coerceIn(0.001f, 0.1f)
        lastNs = ns
        if (headOn) layout.lookOffset += (headYaw * 1.4f - layout.lookOffset) * (1f - kotlin.math.exp(-dt * 10f))
        layout.step(dt)
        wall.apply()
        if (hud.visibility == View.VISIBLE && nowMs > hudUntil) hud.visibility = View.GONE
    }

    override fun onFrame(frame: TrackFrame) {
        frame.face?.let { f ->
            val yaw = HeadAnalysis.analyze(f).yaw
            // 6° o'lik zona: bosh ozgina qimirlaganda devor titramaydi.
            headYaw = if (kotlin.math.abs(yaw) < 6f) 0f else yaw - 6f * kotlin.math.sign(yaw)
        }
        if (!handOn) return
        val g = gestures.update(host.hand.pointer.lastPose, frame.timeMs) ?: return
        wall.post { onGesture(g) }
    }

    private fun onGesture(g: PalmGestures.Gesture) {
        val w = focusedWindow() ?: return
        if (gameMode) {
            val key = when (g) {
                PalmGestures.Gesture.SWIPE_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
                PalmGestures.Gesture.SWIPE_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
                PalmGestures.Gesture.SWIPE_UP -> KeyEvent.KEYCODE_DPAD_UP
                PalmGestures.Gesture.SWIPE_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
                PalmGestures.Gesture.HOLD -> KeyEvent.KEYCODE_SPACE
            }
            w.web.requestFocus()
            w.web.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            w.web.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
            showHud(arrow(g))
            return
        }
        val audio = host.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        when (g) {
            PalmGestures.Gesture.HOLD -> w.js(WebJs.toggle()) { r -> showHud(when (r) { "play" -> "▶ Davom"; "pause" -> "⏸ Pauza"; else -> "Video yo'q" }) }
            PalmGestures.Gesture.SWIPE_RIGHT -> w.js(WebJs.seek(10)) { r -> if (r == "ok") showHud("⏩ +10 s") else { layout.camera.target += 64f; showHud("Keyingi oyna") } }
            PalmGestures.Gesture.SWIPE_LEFT -> w.js(WebJs.seek(-10)) { r -> if (r == "ok") showHud("⏪ −10 s") else { layout.camera.target -= 64f; showHud("Oldingi oyna") } }
            PalmGestures.Gesture.SWIPE_UP -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0); showHud("🔊 Ovoz +") }
            PalmGestures.Gesture.SWIPE_DOWN -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0); showHud("🔉 Ovoz −") }
        }
    }

    private fun arrow(g: PalmGestures.Gesture) = when (g) {
        PalmGestures.Gesture.SWIPE_LEFT -> "←"; PalmGestures.Gesture.SWIPE_RIGHT -> "→"
        PalmGestures.Gesture.SWIPE_UP -> "↑"; PalmGestures.Gesture.SWIPE_DOWN -> "↓"; PalmGestures.Gesture.HOLD -> "␣"
    }

    private fun showHud(s: String) {
        hud.text = s; hud.visibility = View.VISIBLE
        hudUntil = SystemClock.uptimeMillis() + 900
    }

    // ---------- Ovozli buyruqlar ----------

    override fun onCommand(c: Command): String? {
        val w = focusedWindow()
        return when (c.intent) {
            Intent.SEARCH -> {
                if (c.text.isBlank()) { address.requestFocus(); return "Nimani qidiray?" }
                val q = URLEncoder.encode(c.text, "UTF-8")
                val url = if (c.site?.contains("youtube") == true) "https://m.youtube.com/results?search_query=$q"
                else "https://www.google.com/search?q=$q"
                if (w == null) openWindow(url) else { w.load(url); layout.focus(w.wid) }
                "\"${c.text}\" qidirilmoqda."
            }
            Intent.OPEN_SITE -> {
                val ex = windows.values.firstOrNull { it.url.contains(android.net.Uri.parse(c.text).host?.removePrefix("www.")?.removePrefix("m.") ?: "~") }
                if (ex != null) { layout.focus(ex.wid); "Ochiq turibdi." } else { openWindow(c.text); "Ochilmoqda." }
            }
            Intent.OPEN_BROWSER -> "Brauzer ochiq."
            Intent.NEW_TAB -> { openWindow("https://www.google.com"); "Yangi oyna." }
            Intent.CLOSE_TAB -> w?.let { onClose(it); "Oyna yopildi." } ?: "Oyna yo'q."
            Intent.SCROLL_DOWN -> w?.let { it.js(WebJs.scroll(0.8f * (c.number ?: 1))); "Pastga." }
            Intent.SCROLL_UP -> w?.let { it.js(WebJs.scroll(-0.8f * (c.number ?: 1))); "Tepaga." }
            Intent.CLICK -> w?.let {
                val (text, nth) = WebJs.ordinal(c.text)
                it.js(WebJs.clickText(text, nth)) { r -> if (r != "ok") host.pegasus.speaker.say("Topilmadi.") }
                "Bosyapman."
            }
            Intent.TYPE -> if (address.hasFocus()) null else w?.let { it.js(WebJs.type(c.text)); "Yozdim." }
            Intent.ENTER -> if (address.hasFocus()) { go(address.text.toString()); "Ochilmoqda." } else w?.let { it.js(WebJs.submit()); "Yuborildi." }
            Intent.CLEAR -> if (address.hasFocus()) null else w?.let { it.js(WebJs.clearField()); "Tozalandi." }
            Intent.PAUSE -> w?.let { it.js(WebJs.pause()); "Pauza." }
            Intent.PLAY -> w?.let { it.js(WebJs.play()); "Davom etmoqda." }
            Intent.SEEK_FORWARD -> w?.let { it.js(WebJs.seek(c.number ?: 10)); "${c.number ?: 10} soniya oldinga." }
            Intent.SEEK_BACK -> w?.let { it.js(WebJs.seek(-(c.number ?: 10))); "${c.number ?: 10} soniya orqaga." }
            Intent.NEXT -> w?.let { it.js(WebJs.next()) { r -> if (r != "ok") layout.camera.target += 64f }; "Keyingisi." }
            Intent.PREVIOUS -> w?.let { it.js(WebJs.previous()); "Oldingisi." }
            Intent.FULLSCREEN -> toggleMaximize()
            Intent.BACK -> when {
                fullscreen != null -> { exitFullscreen?.invoke(); onFullscreen(null) {}; "Kichraytirildi." }
                maximized != null -> { maximized = null; "Fazoviy ko'rinish." }
                w != null && w.web.canGoBack() -> { w.web.goBack(); "Orqaga." }
                else -> null
            }
            Intent.RECENTER -> { layout.lookOffset = 0f; focusedWindow()?.let { layout.focus(it.wid) }; "Markazlandi." }
            else -> null
        }
    }

    // ---------- Saqlash ----------

    override fun onHidden() {
        save()
        fullscreen?.let { exitFullscreen?.invoke(); root.removeView(it) }
        for (w in windows.values) w.destroy()
        windows.clear()
    }

    private fun save() {
        val a = JSONArray()
        for (sw in layout.windows) {
            val w = windows[sw.id] ?: continue
            if (w.url.isBlank()) continue
            a.put(JSONObject().put("u", w.url).put("y", sw.yaw.toDouble()).put("h", sw.height.toDouble()).put("w", sw.widthDeg.toDouble()))
        }
        prefs.edit().putString("windows", a.toString()).putFloat("camera", layout.camera.target).apply()
    }

    private fun restore() {
        val a = runCatching { JSONArray(prefs.getString("windows", "[]")) }.getOrNull() ?: return
        layout.camera.snap(prefs.getFloat("camera", 0f))
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            openWindow(o.getString("u"), o.getDouble("y").toFloat(), o.getDouble("h").toFloat(), o.getDouble("w").toFloat())
        }
        layout.camera.snap(prefs.getFloat("camera", 0f))
    }

    // ---------- Devor ----------

    /** Oynalarni joylashtiradi va bo'sh joyni surishni qabul qiladi. */
    @SuppressLint("ClickableViewAccessibility")
    private inner class Wall(ctx: Context) : FrameLayout(ctx) {
        private var lastX = 0f
        private var dragging = false

        init {
            clipChildren = false
            isClickable = true
        }

        fun apply() {
            val vw = width.toFloat(); val vh = height.toFloat()
            if (vw <= 0f) return
            val focusedId = layout.focused()?.id
            val max = maximized
            for (p in layout.place(vw, vh)) {
                val w = windows[p.id] ?: continue
                if (max != null) {
                    // To'liq ekran: transformatsiyasiz, butun maydon.
                    val on = p.id == max
                    w.visibility = if (on) View.VISIBLE else View.INVISIBLE
                    if (on) setSize(w, vw.toInt(), vh.toInt(), 0f, 0f, 1f, 0f, 100f)
                    continue
                }
                w.visibility = if (p.visible) View.VISIBLE else View.INVISIBLE
                if (!p.visible) continue
                val baseW = (p.width / p.scale).toInt()
                val baseH = minOf((p.height / p.scale).toInt(), (vh * 0.98f / p.scale).toInt())
                setSize(w, baseW, baseH, p.cx - baseW / 2f, p.cy - baseH / 2f, p.scale, p.rotationY, (1f - p.depth) * 50f)
                w.setPriority(p.id == focusedId)
            }
        }

        private fun setSize(w: View, bw: Int, bh: Int, tx: Float, ty: Float, s: Float, rot: Float, z: Float) {
            val lp = w.layoutParams
            // O'lcham faqat sezilarli o'zgarganda: sahifa har kadrda qayta joylanmaydi.
            if (kotlin.math.abs(lp.width - bw) > 2 || kotlin.math.abs(lp.height - bh) > 2) { lp.width = bw; lp.height = bh; w.layoutParams = lp }
            w.pivotX = bw / 2f; w.pivotY = bh / 2f
            w.translationX = tx; w.translationY = ty
            w.scaleX = s; w.scaleY = s
            w.rotationY = rot
            w.cameraDistance = 12000f * resources.displayMetrics.density
            w.translationZ = z
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = e.x; dragging = true }
                MotionEvent.ACTION_MOVE -> if (dragging && maximized == null) { layout.pan(e.x - lastX, width.toFloat()); lastX = e.x }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    // Qo'yib yuborilganda eng yaqin oynaga yumshoq "yopishadi".
                    layout.focused()?.let { layout.focus(it.id) }
                }
            }
            return true
        }
    }

    companion object { const val MAX_WINDOWS = 6 }
}

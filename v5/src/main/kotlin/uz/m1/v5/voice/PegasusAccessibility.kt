package uz.m1.v5.voice

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import uz.m1.v5.kernel.voice.UzText
import uz.m1.v5.kernel.voice.uvi.Candidate
import uz.m1.v5.kernel.voice.uvi.Fold
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.dp

/**
 * Pegasus'ning "Maxsus imkoniyatlar" xizmati: boshqa ilovalar ustida ham ishlash uchun.
 *  - tizim amallari: orqaga, bosh ekran, bildirishnomalar, qulflash, skrinshot...;
 *  - ekrandagi yozuvni topib bosish, uzoq bosish, surish, maydonga yozish, nusxa/qo'yish;
 *  - ekranni ovoz chiqarib o'qish;
 *  - ovoz bilan boshqariladigan kursor (sichqoncha kabi), raqamli belgilar va katakchalar;
 *  - ilova yopiq bo'lsa ham ekranda kichik Pegasus tugmasi.
 * Foydalanuvchi uni telefon sozlamalarida o'zi yoqadi; Android shundan boshqa yo'l bermaydi.
 */
class PegasusAccessibility : AccessibilityService() {
    private lateinit var wm: WindowManager
    private var layer: Layer? = null
    private var orb: View? = null

    var cursorOn = false; private set
    var labelsOn = false; private set
    private var cx = 0f; private var cy = 0f
    private var step = 0f
    private var dragFrom: Pair<Float, Float>? = null
    /** Raqamli nishonlar: elementlar yoki katakchalar. */
    private val targets = ArrayList<Target>()
    private class Target(val rect: Rect, val node: AccessibilityNodeInfo?)

    override fun onServiceConnected() {
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        cx = dm.widthPixels / 2f; cy = dm.heightPixels / 2f
        step = dm.widthPixels / 8f
        Pegasus.get(this).onAccessibility(true)
        if (getSharedPreferences("pegasus", 0).getBoolean("orbEverywhere", true)) showOrb(true)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        removeLayer(); showOrb(false)
        instance = null
        Pegasus.get(this).onAccessibility(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        // Ekran o'zgarsa eski raqamlar noto'g'ri joyga ishora qiladi: yashiramiz.
        if (labelsOn && e?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) hideLabels()
    }

    override fun onInterrupt() {}

    // ---------- Buyruqlar ----------

    fun run(c: Candidate): String {
        val slot = c.slotText.trim()
        val n = c.number
        return when (c.def.action) {
            "sys.nav.home" -> g(GLOBAL_ACTION_HOME, "Bosh ekran.")
            "sys.nav.back" -> g(GLOBAL_ACTION_BACK, "Orqaga.")
            "sys.nav.recents" -> g(GLOBAL_ACTION_RECENTS, "Oxirgi ilovalar.")
            "sys.nav.notifications" -> g(GLOBAL_ACTION_NOTIFICATIONS, "Bildirishnomalar.")
            "sys.nav.quicksettings" -> g(GLOBAL_ACTION_QUICK_SETTINGS, "Tezkor sozlamalar.")
            "sys.nav.lock" -> g(GLOBAL_ACTION_LOCK_SCREEN, "Qulflandi.")
            "sys.nav.screenshot" -> g(GLOBAL_ACTION_TAKE_SCREENSHOT, "Skrinshot olindi.")
            "sys.nav.power" -> g(GLOBAL_ACTION_POWER_DIALOG, "Quvvat menyusi.")
            "sys.nav.split" -> g(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, "Ekran ikkiga bo'lindi.")
            "sys.screen.read" -> readScreen()
            "sys.screen.click", "CLICK" -> clickText(slot, long = false)
            "sys.screen.longclick" -> clickText(slot, long = true)
            "sys.screen.scrolldown", "SCROLL_DOWN" -> scroll(true)
            "sys.screen.scrollup", "SCROLL_UP" -> scroll(false)
            "sys.screen.swipeleft" -> { swipe(0.8f, 0.5f, 0.2f, 0.5f); "Chapga." }
            "sys.screen.swiperight" -> { swipe(0.2f, 0.5f, 0.8f, 0.5f); "O'ngga." }
            "sys.screen.type", "TYPE" -> type(slot)
            "sys.edit.copy" -> edit(AccessibilityNodeInfo.ACTION_COPY, "Nusxa olindi.")
            "sys.edit.paste" -> edit(AccessibilityNodeInfo.ACTION_PASTE, "Qo'yildi.")
            "sys.edit.cut" -> edit(AccessibilityNodeInfo.ACTION_CUT, "Kesib olindi.")
            "sys.edit.selectall" -> selectAll()
            "sys.cursor.show" -> { cursorOn = true; refreshLayer(); "Kursor. \"O'ngga\", \"pastga\", \"bos\" deng." }
            "sys.cursor.hide" -> { cursorOn = false; refreshLayer(); "Kursor yashirildi." }
            "sys.cursor.left" -> move(-1f, 0f, n)
            "sys.cursor.right" -> move(1f, 0f, n)
            "sys.cursor.up" -> move(0f, -1f, n)
            "sys.cursor.down" -> move(0f, 1f, n)
            "sys.cursor.center" -> { val dm = resources.displayMetrics; cx = dm.widthPixels / 2f; cy = dm.heightPixels / 2f; cursorOn = true; refreshLayer(); "Markazda." }
            "sys.cursor.click" -> { tap(cx, cy, 60); "Bosildi." }
            "sys.cursor.double" -> { tap(cx, cy, 50); layer?.postDelayed({ tap(cx, cy, 50) }, 160); "Ikki marta." }
            "sys.cursor.long" -> { tap(cx, cy, 900); "Uzoq bosildi." }
            "sys.cursor.drag" -> { dragFrom = cx to cy; "Ushladim. Kursorni suring va \"qo'yib yubor\" deng." }
            "sys.cursor.drop" -> dragFrom?.let { (fx, fy) -> swipePx(fx, fy, cx, cy, 700); dragFrom = null; "Qo'yildi." } ?: "Avval \"sudra\" deng."
            "sys.cursor.faster" -> { step = (step * 1.6f).coerceAtMost(resources.displayMetrics.widthPixels / 2f); "Qadam kattalashdi." }
            "sys.cursor.slower" -> { step = (step / 1.6f).coerceAtLeast(dp(6f)); "Qadam kichraydi." }
            "sys.labels.show" -> showLabels()
            "sys.grid.show" -> showGrid()
            "sys.labels.pick" -> pick(n)
            "sys.labels.hide" -> { hideLabels(); "Yashirildi." }
            else -> "Bu amal hali yo'q."
        }
    }

    private fun g(action: Int, msg: String) = if (performGlobalAction(action)) msg else "Telefon bu amalni bajarmadi."

    // ---------- Ekran elementlari ----------

    private fun roots(): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        runCatching { windows.forEach { w -> if (w.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) w.root?.let(out::add) } }
        if (out.isEmpty()) rootInActiveWindow?.let(out::add)
        return out
    }

    private fun walk(n: AccessibilityNodeInfo?, depth: Int = 0, f: (AccessibilityNodeInfo) -> Unit) {
        if (n == null || depth > 40) return
        f(n)
        for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1, f)
    }

    private fun label(n: AccessibilityNodeInfo): String =
        (n.text?.toString() ?: n.contentDescription?.toString() ?: n.hintText?.toString() ?: "").trim()

    private fun clickableOf(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var p: AccessibilityNodeInfo? = n
        var k = 0
        while (p != null && k < 6) { if (p.isClickable) return p; p = p.parent; k++ }
        return null
    }

    /** Ekrandagi yozuvni topib bosish: aniq mos, so'ng o'xshash (tanib olish xatolari uchun). */
    private fun clickText(text: String, long: Boolean): String {
        if (text.isBlank()) return "Nimani bosay? Masalan: \"Yuborish ni bos\"."
        val q = UzText.normalize(text)
        var best: AccessibilityNodeInfo? = null; var bestS = 0f; var bestLabel = ""
        for (r in roots()) walk(r) { n ->
            val l = label(n); if (l.isEmpty() || !n.isVisibleToUser) return@walk
            val nl = UzText.normalize(l)
            val s = when {
                nl == q -> 1f
                nl.contains(q) || q.contains(nl) && nl.length >= 3 -> 0.9f
                else -> {
                    val qt = q.split(' '); val lt = nl.split(' ')
                    qt.map { w -> lt.maxOfOrNull { Fold.similarity(it, w) } ?: 0f }.average().toFloat()
                }
            }
            if (s > bestS) { bestS = s; best = n; bestLabel = l }
        }
        val node = best?.takeIf { bestS >= 0.7f } ?: return "Ekranda \"$text\" topilmadi. \"Raqamlarni ko'rsat\" deb ko'ring."
        val target = clickableOf(node)
        val act = if (long) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
        if (target?.performAction(act) == true) return "\"$bestLabel\" bosildi."
        val r = Rect(); node.getBoundsInScreen(r)
        tap(r.exactCenterX(), r.exactCenterY(), if (long) 900 else 60)
        return "\"$bestLabel\" bosildi."
    }

    private fun scroll(down: Boolean): String {
        var best: AccessibilityNodeInfo? = null; var area = 0
        val r = Rect()
        for (root in roots()) walk(root) { n ->
            if (n.isScrollable && n.isVisibleToUser) { n.getBoundsInScreen(r); val a = r.width() * r.height(); if (a > area) { area = a; best = n } }
        }
        val act = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        if (best?.performAction(act) == true) return if (down) "Pastga." else "Tepaga."
        if (down) swipe(0.5f, 0.72f, 0.5f, 0.3f) else swipe(0.5f, 0.3f, 0.5f, 0.72f)
        return if (down) "Pastga." else "Tepaga."
    }

    private fun focused(): AccessibilityNodeInfo? =
        findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: roots().firstNotNullOfOrNull { r -> var f: AccessibilityNodeInfo? = null; walk(r) { if (f == null && it.isEditable && it.isFocused) f = it }; f }

    private fun type(text: String): String {
        if (text.isBlank()) return "Nima yozay?"
        val f = focused() ?: return "Yozish maydoni tanlanmagan. Avval maydonni bosing."
        val cur = f.text?.toString()?.takeUnless { f.isShowingHintText }.orEmpty()
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, (if (cur.isEmpty()) "" else "$cur ") + text) }
        return if (f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) "Yozdim." else "Bu maydonga yozib bo'lmadi."
    }

    private fun edit(action: Int, msg: String): String {
        val f = focused() ?: return "Matn maydoni tanlanmagan."
        return if (f.performAction(action)) msg else "Bajarilmadi."
    }

    private fun selectAll(): String {
        val f = focused() ?: return "Matn maydoni tanlanmagan."
        val len = f.text?.length ?: 0
        val args = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
        }
        return if (f.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)) "Hammasi belgilandi." else "Bajarilmadi."
    }

    /** Ekrandagi matnni yuqoridan pastga o'qish (takrorlarsiz, 600 belgigacha). */
    private fun readScreen(): String {
        val seen = LinkedHashSet<String>()
        val r = Rect()
        val items = ArrayList<Pair<Int, String>>()
        for (root in roots()) walk(root) { n ->
            if (!n.isVisibleToUser) return@walk
            val t = n.text?.toString()?.trim().orEmpty()
            if (t.length >= 2 && seen.add(t)) { n.getBoundsInScreen(r); items += r.top * 10000 + r.left to t }
        }
        val text = items.sortedBy { it.first }.joinToString(". ") { it.second }
        return if (text.isBlank()) "Ekranda o'qiladigan matn yo'q." else text.take(600)
    }

    // ---------- Imo-ishoralar ----------

    private fun tap(x: Float, y: Float, ms: Long) {
        val p = Path().apply { moveTo(x, y) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null)
        layer?.flash(x, y)
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        val dm = resources.displayMetrics
        swipePx(x1 * dm.widthPixels, y1 * dm.heightPixels, x2 * dm.widthPixels, y2 * dm.heightPixels, 320)
    }

    private fun swipePx(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null)
    }

    private fun move(dx: Float, dy: Float, n: Int?): String {
        cursorOn = true
        val k = (n ?: 1).coerceIn(1, 20)
        val dm = resources.displayMetrics
        cx = (cx + dx * step * k).coerceIn(0f, dm.widthPixels - 1f)
        cy = (cy + dy * step * k).coerceIn(0f, dm.heightPixels - 1f)
        refreshLayer()
        return "Bo'ldi."
    }

    // ---------- Raqamli belgilar va katakchalar ----------

    private fun showLabels(): String {
        targets.clear()
        val r = Rect()
        for (root in roots()) walk(root) { n ->
            if (n.isClickable && n.isVisibleToUser && targets.size < 80) {
                n.getBoundsInScreen(r)
                if (r.width() > dp(8f) && r.height() > dp(8f) && targets.none { it.rect == r }) targets += Target(Rect(r), n)
            }
        }
        if (targets.isEmpty()) return "Bosiladigan element topilmadi. \"Katakchalar\" deb ko'ring."
        labelsOn = true; refreshLayer()
        return "${targets.size} ta element. Raqamini ayting, masalan \"3 ni bos\"."
    }

    private fun showGrid(): String {
        targets.clear()
        val dm = resources.displayMetrics
        val cols = 4; val rows = 7
        for (j in 0 until rows) for (i in 0 until cols) {
            targets += Target(Rect(dm.widthPixels * i / cols, dm.heightPixels * j / rows, dm.widthPixels * (i + 1) / cols, dm.heightPixels * (j + 1) / rows), null)
        }
        labelsOn = true; refreshLayer()
        return "Katakchalar 1 dan ${targets.size} gacha. Raqamini ayting."
    }

    private fun pick(n: Int?): String {
        if (!labelsOn || n == null) return "Avval \"raqamlarni ko'rsat\" deng."
        val t = targets.getOrNull(n - 1) ?: return "$n raqami yo'q."
        val ok = t.node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (!ok) {
            if (t.node == null) { cx = t.rect.exactCenterX(); cy = t.rect.exactCenterY() }
            tap(t.rect.exactCenterX(), t.rect.exactCenterY(), 60)
        }
        hideLabels()
        return "$n bosildi."
    }

    private fun hideLabels() { labelsOn = false; targets.clear(); refreshLayer() }

    // ---------- Ustki qatlam ----------

    private fun refreshLayer() {
        if (!cursorOn && !labelsOn) { removeLayer(); return }
        val l = layer ?: Layer(this).also { v ->
            layer = v
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            )
            runCatching { wm.addView(v, lp) }
        }
        l.update(if (cursorOn) cx else -1f, cy, if (labelsOn) targets.map { RectF(it.rect) } else emptyList())
    }

    private fun removeLayer() { layer?.let { runCatching { wm.removeView(it) } }; layer = null }

    /** Ilova yopiq bo'lsa ham ekranda turuvchi kichik Pegasus tugmasi (sudrab joyini o'zgartirish mumkin). */
    fun showOrb(on: Boolean) {
        if (!on) { orb?.let { runCatching { wm.removeView(it) } }; orb = null; return }
        if (orb != null) return
        val size = dp(52f).toInt()
        val v = MiniOrb(this)
        val lp = WindowManager.LayoutParams(size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - size - dp(8f).toInt(); y = resources.displayMetrics.heightPixels / 2
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(8f)) moved = true
                    if (moved) { lp.x = startX + dx.toInt(); lp.y = startY + dy.toInt(); runCatching { wm.updateViewLayout(v, lp) } }
                }
                MotionEvent.ACTION_UP -> if (!moved) Pegasus.get(this).tapFromAnywhere()
            }
            true
        }
        runCatching { wm.addView(v, lp) }.onSuccess { orb = v }
    }

    fun setOrbState(listening: Boolean) { (orb as? MiniOrb)?.let { it.listening = listening; it.invalidate() } }

    private fun dp(v: Float) = v * resources.displayMetrics.density

    private class MiniOrb(c: Context) : View(c) {
        var listening = false
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val mic = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = c.dp(2.2f); strokeCap = Paint.Cap.ROUND }
        override fun onDraw(cv: Canvas) {
            val r = width / 2f
            fill.color = if (listening) Palette.accent else 0xDD1B2230.toInt()
            cv.drawCircle(r, r, r - c(2f), fill)
            val u = r / 10f
            cv.drawRoundRect(r - 2.2f * u, r - 5.5f * u, r + 2.2f * u, r + 1.5f * u, 2.2f * u, 2.2f * u, mic)
            cv.drawArc(r - 3.8f * u, r - 3.5f * u, r + 3.8f * u, r + 3.6f * u, 20f, 140f, false, mic)
            cv.drawLine(r, r + 3.6f * u, r, r + 5.6f * u, mic)
        }
        private fun c(v: Float) = v * resources.displayMetrics.density
    }

    /** Kursor, raqamlar va bosish izi chiziladigan shaffof qatlam (teginishlarni o'tkazadi). */
    private class Layer(c: Context) : View(c) {
        private var x = -1f; private var y = 0f
        private var boxes: List<RectF> = emptyList()
        private var fx = -1f; private var fy = 0f; private var flashAt = 0L
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = c.dp(3f); color = Palette.accent }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.accent }
        private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = c.dp(1.5f); color = 0xCCFFD54F.toInt() }
        private val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEE1B2230.toInt() }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD54F.toInt(); textSize = c.dp(13f); isFakeBoldText = true; textAlign = Paint.Align.CENTER }

        fun update(cx: Float, cy: Float, b: List<RectF>) { x = cx; y = cy; boxes = b; invalidate() }
        fun flash(px: Float, py: Float) { fx = px; fy = py; flashAt = android.os.SystemClock.uptimeMillis(); invalidate() }

        override fun onDraw(cv: Canvas) {
            for ((i, b) in boxes.withIndex()) {
                cv.drawRect(b, box)
                val label = (i + 1).toString()
                val w = txt.measureText(label) + context.dp(10f)
                val h = context.dp(18f)
                cv.drawRoundRect(b.left, b.top, b.left + w, b.top + h, h / 2, h / 2, badge)
                cv.drawText(label, b.left + w / 2, b.top + h * 0.72f, txt)
            }
            if (x >= 0) {
                cv.drawCircle(x, y, context.dp(18f), ring)
                cv.drawCircle(x, y, context.dp(3f), dot)
            }
            val age = android.os.SystemClock.uptimeMillis() - flashAt
            if (fx >= 0 && age < 400) {
                dot.alpha = (255 * (1 - age / 400f)).toInt()
                cv.drawCircle(fx, fy, context.dp(10f) + age / 400f * context.dp(20f), dot)
                dot.alpha = 255
                postInvalidateOnAnimation()
            }
        }
    }

    companion object {
        @Volatile var instance: PegasusAccessibility? = null; private set
        val enabled get() = instance != null
    }
}

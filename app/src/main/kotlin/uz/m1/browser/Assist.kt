package uz.m1.browser

import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.AdapterView
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.SeekBar
import org.json.JSONArray
import uz.m1.core.*

/** Ko'rsatkich tortilgan nishon. [x], [y] — SpaceScreen pikseli; [quad] — yonib turadigan to'rt burchak. */
class Snap(val x: Float, val y: Float, val key: Any, val quad: FloatArray, val ui: Boolean, val window: WindowView? = null)

/**
 * Qo'l uchun nishonlar: ilovaning o'z tugmalari, dialoglar, oyna sarlavhasidagi ikonkalar va sahifadagi havolalar
 * bitta ro'yxatda ko'riladi. Ko'rsatkich yaqin kelganda nishon yonadi va bosish aynan unga tushadi.
 */
class Assist(private val s: SpaceScreen) {
    private val radius = s.act.dp(30).toFloat()
    private val current = HashMap<Int, Any>()
    private val here = IntArray(2); private val there = IntArray(2)

    fun forget() = current.clear()

    private var uiBoxes = emptyList<Box>(); private var uiAt = 0L; private var uiRoot: View? = null
    private fun chrome(root: View, now: Long): List<Box> {
        if (now - uiAt > 70 || uiRoot !== root) { uiAt = now; uiRoot = root; val out = ArrayList<Box>(); collect(root, 0f, 0f, 0f, 0f, root.width.toFloat(), root.height.toFloat(), out); uiBoxes = out }
        return uiBoxes
    }

    /** Ko'rinib turgan bosiladigan narsalar; [ox], [oy] — otasining joyi. */
    private fun collect(v: View, ox: Float, oy: Float, l: Float, t: Float, r: Float, b: Float, out: ArrayList<Box>) {
        if (v.visibility != View.VISIBLE || v.alpha < .05f || v is TextureView || v is SpatialLayer || v is PanelLayer) return
        val x = ox + v.x; val y = oy + v.y
        val cl = maxOf(l, x); val ct = maxOf(t, y); val cr = minOf(r, x + v.width); val cb = minOf(b, y + v.height)
        if (cr - cl < 4 || cb - ct < 4) return
        if (v is AirKeyboard) return
        if (v is WebView) { web(v, x, y, cl, ct, cr, cb, out); return }
        if (v.isEnabled && (v.hasOnClickListeners() || v is EditText || v is CompoundButton || v is SeekBar || v.parent is AdapterView<*>)) out += Box(cl, ct, cr, cb, v)
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), x - v.scrollX, y - v.scrollY, cl, ct, cr, cb, out)
    }

    // ---------- Sahifadagi havolalar ----------

    private class Page { var rects = emptyList<FloatArray>(); var at = 0L; var asked = 0L; var scroll = 0 }
    private val pages = java.util.WeakHashMap<WebView, Page>()
    /** Sahifa surilgandan keyin eski joylar yaroqsiz. */
    fun stale() { for (p in pages.values) { p.at = 0; p.asked = 0 } }

    private fun web(w: WebView, x: Float, y: Float, l: Float, t: Float, r: Float, b: Float, out: ArrayList<Box>) {
        if (!s.prefs.magnet) return
        val now = SystemClock.uptimeMillis(); val p = pages.getOrPut(w) { Page() }
        if (p.scroll != w.scrollY) { p.scroll = w.scrollY; p.at = 0 }
        if (now - p.asked > if (p.at == 0L) 130 else 420) {
            p.asked = now; val from = w.scrollY
            w.evaluateJavascript(SCRIPT) { v ->
                val a = runCatching { JSONArray(v) }.getOrNull() ?: return@evaluateJavascript
                if (w.scrollY == from) { p.rects = List(a.length() / 4) { i -> FloatArray(4) { k -> a.getInt(i * 4 + k) / 10000f } }; p.at = SystemClock.uptimeMillis(); p.scroll = from }
            }
        }
        if (p.at == 0L) return
        p.rects.forEach { q ->
            val bl = maxOf(l, x + q[0] * w.width); val bt = maxOf(t, y + q[1] * w.height); val br = minOf(r, x + q[2] * w.width); val bb = minOf(b, y + q[3] * w.height)
            // Kalit — joyning o'zi: ro'yxat yangilanganda ham o'sha havola tanlangan qoladi.
            if (br - bl > 3 && bb - bt > 3) out += Box(bl, bt, br, bb, "w${(q[0] * 200).toInt()}:${(q[1] * 200).toInt()}:${(q[2] * 200).toInt()}")
        }
    }

    // ---------- Tanlash ----------

    /** ([x], [y]) ekran nuqtasidagi nishon yoki null. [over] — nuqta ekran tugmalari ustida. */
    fun find(hand: Int, x: Float, y: Float, over: Boolean, view: View3): Snap? {
        val now = SystemClock.uptimeMillis(); val old = current[hand]
        val out = (if (over) ui(x, y, now, old, radius) else window(x, y, old, view) ?: ui(x, y, now, old, radius * .55f))
        if (out == null) current.remove(hand) else current[hand] = out.key
        return out
    }

    /** [v] ichidagi ([x], [y]) ga eng yaqin nishon; koordinatalar shu ko'rinishniki. */
    fun inside(v: View, x: Float, y: Float, r: Float, old: Any?): Box? { val b = ArrayList<Box>(); collect(v, -v.x, -v.y, 0f, 0f, v.width.toFloat(), v.height.toFloat(), b); return Magnet.pick(x, y, b, r, old) }

    private fun ui(x: Float, y: Float, now: Long, old: Any?, r: Float): Snap? {
        val root = s.host.topWindow().decorView
        s.getLocationOnScreen(here); root.getLocationOnScreen(there)
        val dx = (here[0] - there[0]).toFloat(); val dy = (here[1] - there[1]).toFloat()
        val b = Magnet.pick(x + dx, y + dy, chrome(root, now), r, old) ?: return null
        // Sirg'ama sozlagichda joyning o'zi muhim.
        val (ax, ay) = if (b.key is SeekBar) (x + dx).coerceIn(b.left, b.right) to (b.top + b.bottom) / 2 else b.anchor(x + dx, y + dy)
        return Snap(ax - dx, ay - dy, b.key, floatArrayOf(b.left - dx, b.top - dy, b.right - dx, b.top - dy, b.right - dx, b.bottom - dy, b.left - dx, b.bottom - dy), true)
    }

    private fun window(x: Float, y: Float, old: Any?, view: View3): Snap? {
        val t = s.ui.target(x, y, view) ?: return null
        val v = s.layer.windows.firstOrNull { it.window === t.window } ?: return null
        if (v.sleeping || v.width == 0) return null
        val boxes = ArrayList<Box>(); collect(v, -v.x, -v.y, 0f, 0f, v.width.toFloat(), v.height.toFloat(), boxes)
        val m = view.homography(v.window.pose, v.window.w, v.window.h, v.width.toFloat(), v.height.toFloat()) ?: return null
        fun map(px: Float, py: Float): Pair<Float, Float> { val w = m[6] * px + m[7] * py + m[8]; return (m[0] * px + m[1] * py + m[2]) / w to (m[3] * px + m[4] * py + m[5]) / w }
        // Uzoqdagi kichik oynada ham ekrandagi radius bir xil.
        val zoom = kotlin.math.hypot(map(v.width.toFloat(), 0f).first - map(0f, 0f).first, map(v.width.toFloat(), 0f).second - map(0f, 0f).second) / v.width
        val b = Magnet.pick(t.u * v.width, t.v * v.height, boxes, radius * .8f / zoom.coerceIn(.2f, 3f), (old as? Pair<*, *>)?.takeIf { it.first === v }?.second) ?: return null
        val (ax, ay) = b.anchor(t.u * v.width, t.v * v.height); val (sx, sy) = map(ax, ay)
        val c = listOf(map(b.left, b.top), map(b.right, b.top), map(b.right, b.bottom), map(b.left, b.bottom))
        return Snap(sx, sy, v to b.key, FloatArray(8) { if (it % 2 == 0) c[it / 2].first else c[it / 2].second }, false, v)
    }

    private companion object {
        const val SCRIPT = """(function(){try{var W=innerWidth,H=innerHeight,o=[],n=0,q='a[href],button,input:not([type=hidden]),textarea,select,summary,label,video,[role=button],[role=link],[role=tab],[role=menuitem],[role=option],[role=checkbox],[role=switch],[onclick],[contenteditable=true],[tabindex="0"]';
            function add(d,ox,oy){var e=d.querySelectorAll(q);for(var i=0;i<e.length&&n<220;i++){var r=e[i].getBoundingClientRect(),l=r.left+ox,t=r.top+oy,R=r.right+ox,b=r.bottom+oy;
              if(R<2||b<2||l>W-2||t>H-2||r.width<5||r.height<5||r.width*r.height>W*H*.7)continue;
              var cx=Math.min(W-1,Math.max(1,(l+R)/2)),cy=Math.min(H-1,Math.max(1,(t+b)/2)),k=document.elementFromPoint(cx,cy);
              if(k&&d===document&&!(e[i]===k||e[i].contains(k)||k.contains(e[i])||k.shadowRoot))continue;
              o.push(Math.round(Math.max(0,l)/W*1e4),Math.round(Math.max(0,t)/H*1e4),Math.round(Math.min(W,R)/W*1e4),Math.round(Math.min(H,b)/H*1e4));n++}}
            add(document,0,0);return o}catch(e){return []}})()"""
    }
}

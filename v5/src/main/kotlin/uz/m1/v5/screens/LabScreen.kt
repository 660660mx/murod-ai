package uz.m1.v5.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import uz.m1.v5.MainActivity
import uz.m1.v5.kernel.BodyAnalysis
import uz.m1.v5.kernel.Feature
import uz.m1.v5.kernel.HandAnalysis
import uz.m1.v5.kernel.HandIdx
import uz.m1.v5.kernel.HandShape
import uz.m1.v5.kernel.HeadAnalysis
import uz.m1.v5.kernel.PoseIdx
import uz.m1.v5.kernel.Side
import uz.m1.v5.kernel.TrackFrame
import uz.m1.v5.ui.Palette
import uz.m1.v5.ui.Ui
import uz.m1.v5.ui.dp
import uz.m1.v5.ui.rounded
import java.util.concurrent.atomic.AtomicReference

/**
 * Kuzatuv laboratoriyasi (R-101): butun odam jonli ko'rinadi va har qiymat raqamda.
 * Foydalanuvchi qaysi modellar yoqilishini tanlaydi — bu NF-03 ni ham ko'rsatadi: o'chirilgan model
 * umuman ishlamaydi, diagnostikada fps qanday o'zgarishi ko'rinadi.
 */
class LabScreen(host: MainActivity) : Screen(host) {
    override val title = "Kuzatuv laboratoriyasi"
    private val enabled = mutableSetOf(Feature.HAND, Feature.FACE, Feature.POSE)
    override val features: Set<Feature> get() = enabled.toSet()
    override val wantsPreview = true
    override val edgeToEdge = true

    private val latest = AtomicReference<TrackFrame?>(null)
    private var skeleton: SkeletonView? = null
    private var info: TextView? = null
    private var panel: LinearLayout? = null
    private var lastInfo = 0L

    override fun createView(): View {
        val h = host
        if (!h.hasCamera) return FrameLayout(h).apply {
            addView(cameraNeeded(h, "Laboratoriya qo'l, yuz va tanangizni old kamera orqali kuzatadi."))
        }
        val root = FrameLayout(h)
        val sk = SkeletonView(h).also { skeleton = it }
        root.addView(sk, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val col = LinearLayout(h).apply { orientation = LinearLayout.VERTICAL }
        col.addView(header(h, title))
        val chips = LinearLayout(h).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(h.dp(12), 0, h.dp(12), 0)
        }
        fun chip(name: String, f: Feature, color: Int) {
            chips.addView(Ui.chip(h, name, f in enabled, color) { on ->
                if (on) enabled += f else enabled -= f
                h.applyTracking()
            })
            chips.addView(View(h), LinearLayout.LayoutParams(h.dp(8), 1))
        }
        chip("Qo'l", Feature.HAND, Palette.hand)
        chip("Yuz", Feature.FACE, Palette.face)
        chip("Tana", Feature.POSE, Palette.body)
        col.addView(chips)
        col.addView(View(h), LinearLayout.LayoutParams(1, 0, 1f))
        val tv = TextView(h).apply {
            setTextColor(Palette.text); textSize = 12.5f; typeface = android.graphics.Typeface.MONOSPACE
            setLineSpacing(0f, 1.1f)
        }
        info = tv
        val p = LinearLayout(h).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xCC0B0F17.toInt(), h.dp(18f))
            setPadding(h.dp(14), h.dp(12), h.dp(14), h.dp(12))
            addView(tv)
        }
        panel = p
        col.addView(p, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(h.dp(12), 0, h.dp(12), h.dp(12))
        })
        root.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        tv.text = "Kamera ishga tushmoqda…"
        return root
    }

    override fun onInsets(safe: Rect) {
        val root = skeleton?.parent as? ViewGroup ?: return
        root.getChildAt(1)?.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    }

    override fun onFrame(frame: TrackFrame) { latest.set(frame) }

    override fun onVsync(nowMs: Long) {
        val f = latest.get() ?: return
        skeleton?.frame = f
        skeleton?.invalidate()
        if (nowMs - lastInfo < 100) return
        lastInfo = nowMs
        info?.text = describe(f, nowMs)
    }

    private fun describe(f: TrackFrame, now: Long): String = buildString {
        if (now - f.timeMs > 600) { append("Kuzatuv kutilmoqda…"); return@buildString }
        val names = arrayOf("bosh", "ko'r", "o'rt", "nom", "jim")
        if (Feature.HAND in enabled) {
            if (f.hands.isEmpty()) appendLine("Qo'l: ko'rinmayapti — kaftni kameraga ko'rsating")
            for (side in listOf(Side.LEFT, Side.RIGHT)) {
                val hnd = f.hand(side) ?: continue
                val p = HandAnalysis.analyze(hnd)
                val sideName = if (side == Side.LEFT) "Chap" else "O'ng"
                appendLine("$sideName qo'l ${(p.score * 100).toInt()}% · ${shapeName(p.shape)} · chimchi ${"%.2f".format(p.pinch)}")
                append("  ")
                for (i in 0..4) append("${names[i]} ${bar(p.curls[i])} ")
                appendLine()
            }
        }
        if (Feature.FACE in enabled) {
            val face = f.face
            if (face == null) appendLine("Yuz: ko'rinmayapti")
            else {
                val hd = HeadAnalysis.analyze(face)
                appendLine("Bosh: burilish ${hd.yaw.toInt()}° · egilish ${hd.pitch.toInt()}° · yonga ${hd.roll.toInt()}° · ${hd.eye.z.toInt()} sm")
                appendLine("Ko'z: qarash ${"%+.2f".format(hd.gazeX)},${"%+.2f".format(hd.gazeY)} · yumish ${pct(hd.blinkLeft)}/${pct(hd.blinkRight)}")
                appendLine("Og'iz ${pct(hd.mouthOpen)} · tabassum ${pct(hd.smile)} · qosh ${pct(hd.browUp)}")
            }
        }
        if (Feature.POSE in enabled) {
            val pose = f.pose
            if (pose == null) appendLine("Tana: ko'rinmayapti — biroz uzoqlashing")
            else {
                val b = BodyAnalysis.analyze(pose)
                appendLine("Tana: yuqori ${pct(b.upperVisible)} · pastki ${pct(b.lowerVisible)}")
                append("  tirsak ${b.leftElbowDeg.toInt()}°/${b.rightElbowDeg.toInt()}° · tizza ${b.leftKneeDeg.toInt()}°/${b.rightKneeDeg.toInt()}°")
            }
        }
    }.trimEnd()

    private fun pct(v: Float) = "${(v * 100).toInt()}%"
    private fun bar(v: Float): String {
        val n = (v * 4 + 0.5f).toInt().coerceIn(0, 4)
        return "▮".repeat(n) + "▯".repeat(4 - n)
    }

    private fun shapeName(s: HandShape) = when (s) {
        HandShape.OPEN -> "ochiq kaft"
        HandShape.FIST -> "musht"
        HandShape.POINT -> "ko'rsatish"
        HandShape.PINCH -> "chimchilash"
        HandShape.UNKNOWN -> "—"
    }
}

/**
 * Skelet chizig'i. Tasvir kamera ko'rinishi bilan bir xil (FILL_CENTER, 3:4) joylanadi,
 * shuning uchun chiziqlar aynan qo'l ustida turadi.
 */
class SkeletonView(context: Context) : View(context) {
    var frame: TrackFrame? = null
    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = context.dp(3f); strokeCap = Paint.Cap.ROUND }
    private val joint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mesh = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = context.dp(1.6f); color = Palette.face; strokeCap = Paint.Cap.ROUND }
    private var pts = FloatArray(0)

    private var sx = 1f; private var sy = 1f; private var ox = 0f; private var oy = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        // Kamera kadri tik holatda 3:4.
        val scale = maxOf(w / 3f, h / 4f)
        sx = 3f * scale; sy = 4f * scale
        ox = (w - sx) / 2f; oy = (h - sy) / 2f
    }

    private fun x(v: Float) = ox + v * sx
    private fun y(v: Float) = oy + v * sy

    override fun onDraw(c: Canvas) {
        val f = frame ?: return
        if (SystemClock.uptimeMillis() - f.timeMs > 600) return
        f.pose?.let { p ->
            bone.color = Palette.body; joint.color = Palette.body
            for ((a, b) in PoseIdx.BONES) {
                if (p.visibility[a] < 0.5f || p.visibility[b] < 0.5f) continue
                c.drawLine(x(p.image[a].x), y(p.image[a].y), x(p.image[b].x), y(p.image[b].y), bone)
            }
        }
        f.face?.mesh?.let { m ->
            if (pts.size != m.size) pts = FloatArray(m.size)
            // Yuz to'rining har 3-nuqtasi: yetarlicha aniq, chizish arzon.
            var n = 0
            var i = 0
            while (i < m.size - 1) { pts[n++] = x(m[i]); pts[n++] = y(m[i + 1]); i += 6 }
            c.drawPoints(pts, 0, n, mesh)
        }
        for (hnd in f.hands) {
            val col = if (hnd.side == Side.LEFT) Palette.good else Palette.hand
            bone.color = col; joint.color = col
            val p = hnd.image
            for ((a, b) in HandIdx.BONES) c.drawLine(x(p[a].x), y(p[a].y), x(p[b].x), y(p[b].y), bone)
            for (i in 0 until HandIdx.COUNT) {
                val tip = i == HandIdx.THUMB_TIP || i == HandIdx.INDEX_TIP || i == HandIdx.MIDDLE_TIP || i == HandIdx.RING_TIP || i == HandIdx.PINKY_TIP
                c.drawCircle(x(p[i].x), y(p[i].y), context.dp(if (tip) 5f else 3.5f), joint)
            }
        }
    }
}

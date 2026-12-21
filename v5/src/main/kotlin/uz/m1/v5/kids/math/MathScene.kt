package uz.m1.v5.kids.math

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.Matrix
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import uz.m1.v5.kernel.kids.math.Clock
import uz.m1.v5.kernel.kids.math.Glyphs
import uz.m1.v5.kernel.kids.math.Item
import uz.m1.v5.kernel.kids.math.MathMesh
import uz.m1.v5.kernel.kids.math.Pal
import uz.m1.v5.kernel.kids.math.PlayLayout
import uz.m1.v5.kernel.kids.math.Role
import uz.m1.v5.kernel.kids.math.Shape
import uz.m1.v5.kernel.kids.math.World
import uz.m1.v5.kernel.konter.Rig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * So'zli taxtachalar: matn → yumaloq burchakli rasm (bir marta), GL oqimi uni tekstura qilib oladi.
 * [Info.w]/[Info.h] — taxtacha o'lchami harf balandligiga nisbatan (s = 0.1 m bo'lsa, taxtacha 0.1·h m baland).
 */
class LabelMaker(private val gl: MathGl) {
    class Info(val key: String, val w: Float, val h: Float)

    private val cache = HashMap<String, Info>()
    private val px = 56f
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = px; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f }

    fun get(text: String, color: Int, bg: Boolean = true): Info {
        val key = "$text|$color|$bg"
        cache[key]?.let { return it }
        if (cache.size > 160) { cache.clear(); gl.labelBitmaps.clear() }
        val maxW = 900
        paint.color = color
        val lay = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxW).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.04f).build()
        var lw = 1f
        for (i in 0 until lay.lineCount) lw = max(lw, lay.getLineWidth(i))
        val pad = 24
        val w = ceil(lw).toInt() + pad * 2
        val h = lay.height + pad * 2 - 6
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (bg) {
            val r = RectF(3f, 3f, w - 3f, h - 3f)
            bgPaint.color = 0xE6182032.toInt(); c.drawRoundRect(r, 30f, 30f, bgPaint)
            stroke.color = (color and 0x00FFFFFF) or 0x99000000.toInt(); c.drawRoundRect(r, 30f, 30f, stroke)
        }
        c.translate(pad - (maxW - lw) / 2f, pad.toFloat() - 3f)
        lay.draw(c)
        gl.labelBitmaps[key] = bmp
        return Info(key, w / px, h / px).also { cache[key] = it }
    }
}

/** Uchqun: to'g'ri javobda yulduzcha va konfetti. */
class Spark(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, val maxLife: Float, val color: Int, val size: Float)

/** Bitta o'yinchi qiyofasi (virtual olamda va robot do'st). */
class Avatar(val colors: Array<FloatArray>) {
    val rig = Rig()
    var x = 0f; var z = 0f; var yaw = 0f; var speed = 0f
    var scale = 0.62f
    var visible = true

    companion object {
        fun rgb(c: Int) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
        /** Rang massivi: ko'ylak, teri, shim, oyoq kiyim, (qurol), soch. */
        fun child(shirt: Int) = Avatar(arrayOf(rgb(shirt), rgb(0xFFF1C7A5.toInt()), rgb(0xFF34495E.toInt()), rgb(Pal.WHITE), rgb(Pal.DARK), rgb(0xFF4A2F1B.toInt())))
        fun robot() = Avatar(arrayOf(rgb(Pal.SILVER), rgb(0xFFB8C4D6.toInt()), rgb(Pal.BLUE), rgb(Pal.DARK), rgb(Pal.DARK), rgb(Pal.BLUE)))
    }
}

/**
 * Kadr yig'uvchi: o'yin holatidan [MFrame] to'ldiradi — sahna, javob joylari, olam bezaklari, qiyofalar, uchqunlar.
 * Hammasi asosiy oqimda, ajratishsiz (matritsalar qayta ishlatiladi).
 */
class MathComposer(private val labels: LabelMaker) {
    private val m = FloatArray(16)
    private val base = FloatArray(16)
    private val tmp = FloatArray(16)
    private val hand = FloatArray(16)

    /** Kamera joyi (o'yin maydonida) — matn va taxtachalar shu tomonga buriladi. */
    var camX = 0f; var camY = 1.4f; var camZ = 1f
    var time = 0f

    // ---------- Olam ----------

    class Deco(val key: String, val model: FloatArray, val color: Int, val bob: Float)

    private var decoWorld: World? = null
    private val decos = ArrayList<Deco>()

    fun sky(f: MFrame, w: World?) {
        when (w) {
            World.NUMBERS, null -> { f.skyTop = 0xFF4F9CF0.toInt(); f.skyHorizon = 0xFFD9ECFF.toInt(); f.floorColor = 0xFFBFDDF7.toInt(); f.floorPattern = 1 }
            World.ARITHMETIC -> { f.skyTop = 0xFF5AA8F2.toInt(); f.skyHorizon = 0xFFFFE7C7.toInt(); f.floorColor = 0xFFE3C7A0.toInt(); f.floorPattern = 4 }
            World.GEOMETRY -> { f.skyTop = 0xFF7B6CF0.toInt(); f.skyHorizon = 0xFFF0E4FF.toInt(); f.floorColor = 0xFFDCD3F5.toInt(); f.floorPattern = 2 }
            World.LOGIC -> { f.skyTop = 0xFF4DB0E0.toInt(); f.skyHorizon = 0xFFE4F7E4.toInt(); f.floorColor = 0xFF9ED38A.toInt(); f.floorPattern = 0 }
            World.LIFE -> { f.skyTop = 0xFF5C9FE8.toInt(); f.skyHorizon = 0xFFFFEBD9.toInt(); f.floorColor = 0xFFEBCFA8.toInt(); f.floorPattern = 2 }
        }
    }

    private fun buildDecos(w: World) {
        decos.clear(); decoWorld = w
        val r = Random(w.ordinal * 977 + 13)
        fun place(key: String, color: Int, angle: Float, dist: Float, s: Float, sy: Float = s, y: Float = 0f, bob: Float = 0f, yaw: Float = 0f) {
            val mm = FloatArray(16); Matrix.setIdentityM(mm, 0)
            Matrix.translateM(mm, 0, sin(angle) * dist, y, -cos(angle) * dist - 1f)
            Matrix.rotateM(mm, 0, deg(yaw), 0f, 1f, 0f)
            Matrix.scaleM(mm, 0, s, sy, s)
            decos += Deco(key, mm, color, bob)
        }
        // Bulutlar hamma olamda.
        repeat(7) { place("CLOUD", Pal.WHITE, r.nextFloat() * 2 * PI.toFloat(), 14f + r.nextFloat() * 8f, 2.2f + r.nextFloat() * 1.5f, 1.4f, 6f + r.nextFloat() * 4f, bob = 0.3f) }
        // Orqadagi (stol ortidagi) tomon ko'proq ko'rinadi: −Z atrofida zichroq.
        fun ang(i: Int, n: Int) = (-1.25f + 2.5f * i / (n - 1).coerceAtLeast(1)) + (r.nextFloat() - 0.5f) * 0.15f
        when (w) {
            World.NUMBERS -> {
                for (i in 0 until 10) place("TEXT:$i", Pal.ALL[i % Pal.ALL.size], ang(i, 10), 6.5f + r.nextFloat() * 2.5f, 1.1f, y = 1.2f + r.nextFloat() * 1.6f, bob = 0.25f)
                repeat(8) { place("TREE", Pal.GREEN, ang(it, 8) + 0.1f, 9f + r.nextFloat() * 2f, 1.6f + r.nextFloat() * 0.8f) }
            }
            World.ARITHMETIC -> {
                for (i in 0 until 9) place("HOUSE", Pal.ALL[(i * 3) % Pal.ALL.size], ang(i, 9), 7.5f + r.nextFloat() * 2f, 1.5f + r.nextFloat() * 0.7f, yaw = r.nextFloat() * 0.6f - 0.3f)
                repeat(10) { place("TREE", Pal.GREEN, ang(it, 10) + 0.12f, 6f + r.nextFloat() * 4f, 1.3f + r.nextFloat() * 0.7f) }
                for (i in 0 until 4) place("TEXT:" + listOf("+", "−", "×", "÷")[i], listOf(Pal.ORANGE, Pal.BLUE, Pal.PURPLE, Pal.GREEN)[i], ang(i, 4), 10f, 1.4f, y = 3.2f, bob = 0.2f)
            }
            World.GEOMETRY -> {
                val keys = listOf("CONE", "PYRAMID", "SPHERE", "CUBE", "CYLINDER", "PRISM", "HEXPRISM", "STAR")
                for (i in 0 until 12) place(keys[i % keys.size], Pal.ALL[(i * 5) % Pal.ALL.size], ang(i, 12), 6.5f + r.nextFloat() * 3.5f, 0.9f + r.nextFloat() * 1.3f, yaw = r.nextFloat() * 3f, y = if (keys[i % keys.size] == "STAR") 1.5f else 0f, bob = if (keys[i % keys.size] == "STAR") 0.3f else 0f)
            }
            World.LOGIC -> {
                for (i in 0 until 10) {
                    val a = ang(i, 10); val d = 6.5f + (i % 3) * 1.4f
                    val mm = FloatArray(16); Matrix.setIdentityM(mm, 0)
                    Matrix.translateM(mm, 0, sin(a) * d, 0f, -cos(a) * d - 1f); Matrix.rotateM(mm, 0, deg(-a + if (i % 2 == 0) 0f else PI.toFloat() / 2), 0f, 1f, 0f)
                    Matrix.scaleM(mm, 0, 2.6f, 1.2f, 0.55f)
                    decos += Deco("CUBE", mm, 0xFF3E9B4F.toInt(), 0f)
                }
                repeat(5) { place("FLAG", Pal.ALL[it], ang(it, 5), 8.5f, 1.6f) }
                repeat(8) { place("TREE", Pal.GREEN, ang(it, 8) + 0.07f, 10f + r.nextFloat() * 2f, 1.8f) }
            }
            World.LIFE -> {
                for (i in 0 until 5) {
                    val a = ang(i, 5); val d = 6.8f
                    val mm = FloatArray(16); Matrix.setIdentityM(mm, 0)
                    Matrix.translateM(mm, 0, sin(a) * d, 0f, -cos(a) * d - 1f); Matrix.rotateM(mm, 0, deg(-a), 0f, 1f, 0f)
                    Matrix.scaleM(mm, 0, 1.8f, 0.9f, 0.8f)
                    decos += Deco("CUBE", mm, Pal.WOOD, 0f)
                    place(listOf("GIFT", "FRUIT", "BOTTLE", "BALL", "FRUIT")[i], Pal.ALL[(i * 3 + 1) % 8], a, d, 0.5f, y = 0.9f)
                }
                repeat(4) { place("HOUSE", Pal.ALL[(it * 2 + 1) % 8], ang(it, 4) + 0.15f, 10.5f, 2.2f, yaw = 0.3f) }
                repeat(8) { place("TREE", Pal.GREEN, ang(it, 8) - 0.1f, 9f + r.nextFloat() * 3f, 1.5f) }
                place("CLOCK", Pal.WHITE, 0f, 11f, 2.4f, y = 2.4f)
            }
        }
    }

    /** Virtual olam: osmon, pol va bezaklar. */
    fun world(f: MFrame, w: World) {
        if (decoWorld != w) buildDecos(w)
        sky(f, w)
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, camX, 0f, camZ); Matrix.scaleM(m, 0, 45f, 45f, 45f)
        f.add("SKY", m, Pal.WHITE)
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, 0f, 0f, -1f); Matrix.scaleM(m, 0, 24f, 1f, 24f)
        f.add("FLOOR", m, f.floorColor)
        for (d in decos) {
            if (d.bob != 0f) {
                System.arraycopy(d.model, 0, m, 0, 16)
                m[13] += sin(time * 0.8f + d.model[12]) * d.bob
                f.add(d.key, m, d.color)
            } else f.add(d.key, d.model, d.color)
            if (d.key == "CLOCK") { // olam soati hozirgi vaqtni ko'rsatadi
                val cal = java.util.Calendar.getInstance()
                clockHands(f, d.model, (cal.get(java.util.Calendar.HOUR) + cal.get(java.util.Calendar.MINUTE) / 60f), cal.get(java.util.Calendar.MINUTE).toFloat())
            }
        }
    }

    // ---------- Sahna ----------

    /** Sahna o'rni va o'lchami: narsalar sahna markaziga nisbatan metrda, o'yin maydonida (0, 0.05, stageZ), ×sc. */
    fun stageBase(layout: PlayLayout) {
        Matrix.setIdentityM(base, 0); Matrix.translateM(base, 0, 0f, 0.05f, layout.stageZ); Matrix.scaleM(base, 0, layout.scale, layout.scale, layout.scale)
    }

    /** Sahna supasi (narsalar unda turadi) — AR'da ham "yerga bog'lanish" hissini beradi. */
    fun platform(f: MFrame, layout: PlayLayout, color: Int, alpha: Float = 1f) {
        val sc = layout.scale
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, 0f, 0f, layout.stageZ); Matrix.scaleM(m, 0, 2.9f * sc, 0.05f, 1.15f * sc)
        f.add("CYLINDER", m, color, alpha)
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, 0f, 0.048f, layout.stageZ); Matrix.scaleM(m, 0, 2.7f * sc, 0.01f, 1.0f * sc)
        f.add("CYLINDER", m, mix(color, Pal.WHITE, 0.35f), alpha)
        f.blob(0f, 0.004f, layout.stageZ, 1.55f * sc, 0xFF000000.toInt(), 0.22f * alpha)
    }

    /**
     * Sahna narsalari. [reveal] — javobdan keyin ko'rinadigan narsalar ([Role.REVEAL]) qancha chiqqan (0..1).
     * [clock] berilsa — soat qurish rejimi: oddiy soatning strelkalari shu qiymatda (daqiqa).
     */
    fun stage(f: MFrame, layout: PlayLayout, items: List<Item>, reveal: Float, clock: Int? = null, alpha: Float = 1f) {
        stageBase(layout)
        val sc = layout.scale
        val lx = camX / sc; val ly = (camY - 0.05f) / sc; val lz = (camZ - layout.stageZ) / sc
        for (it in items) {
            var a = alpha; var glow = 0f; var pop = 1f
            when (it.role) {
                Role.REVEAL -> { if (reveal <= 0f) continue; pop = easeBack(reveal); glow = 0.25f * (1f - reveal) }
                Role.REMOVED -> a *= 0.32f
                Role.SLOT -> { a *= 0.5f + 0.15f * sin(time * 4f); glow = 0.45f }
                Role.NORMAL -> {}
            }
            var item = it
            if (clock != null && it.shape == Shape.CLOCK && it.role == Role.NORMAL) {
                val (h, mm) = Clock.hands(clock); item = it.copy(a = h, b = mm)
            }
            drawItem(f, item, base, lx, ly, lz, a, glow, pop)
            // Yumshoq soya: sahnada turgan narsalar ostida.
            if (it.y < 0.05f && it.s >= 0.05f && it.shape != Shape.TEXT && it.shape != Shape.LABEL && a > 0.5f) {
                val r = 0.55f * it.s * max(it.sx, it.sz) * sc * pop
                f.blob(it.x * sc, 0.052f, layout.stageZ + it.z * sc, r, 0xFF000000.toInt(), 0.28f * a)
            }
        }
    }

    /** Bitta narsa: [b] — ota matritsa (sahna yoki javob joyi), (lx, ly, lz) — kamera shu ota koordinatasida. */
    fun drawItem(f: MFrame, it: Item, b: FloatArray, lx: Float, ly: Float, lz: Float, alpha: Float, glow: Float, pop: Float = 1f) {
        var y = it.y
        val textLike = it.shape == Shape.TEXT || it.shape == Shape.LABEL
        var yaw = it.rotY
        if (textLike) {
            yaw = atan2(lx - it.x, lz - it.z).coerceIn(-1.2f, 1.2f)
            if (it.spin) { y += 0.025f * sin(time * 2.2f + it.x * 3f); yaw += 0.25f * sin(time * 0.9f + it.x) }
        } else if (it.spin) yaw += time * 1.1f
        val s = it.s * pop
        if (it.shape == Shape.LABEL || (it.shape == Shape.TEXT && !it.text.all { c -> Glyphs.supported(c) })) {
            val info = labels.get(it.text, if (it.shape == Shape.LABEL) it.color else it.color, true)
            System.arraycopy(b, 0, m, 0, 16)
            Matrix.translateM(m, 0, it.x, y, it.z); Matrix.rotateM(m, 0, deg(yaw), 0f, 1f, 0f)
            val hh = s * info.h * (if (it.shape == Shape.TEXT) 0.8f else 1f)
            Matrix.scaleM(m, 0, hh * info.w / info.h, hh, 1f)
            f.label(info.key, m, alpha)
            return
        }
        System.arraycopy(b, 0, m, 0, 16)
        Matrix.translateM(m, 0, it.x, y, it.z)
        if (yaw != 0f) Matrix.rotateM(m, 0, deg(yaw), 0f, 1f, 0f)
        if (it.a != 0f && (it.shape.name.startsWith("TILE_") || it.shape == Shape.BRICK || it.shape == Shape.STAR)) {
            val cy = 0.5f * s * it.sy
            Matrix.translateM(m, 0, 0f, cy, 0f); Matrix.rotateM(m, 0, deg(it.a), 0f, 0f, 1f); Matrix.translateM(m, 0, 0f, -cy, 0f)
        }
        Matrix.scaleM(m, 0, s * it.sx, s * it.sy, s * it.sz)
        f.add(MathMesh.key(it), m, it.color, alpha, glow)
        if (it.shape == Shape.CLOCK) clockHands(f, m, it.a, it.b, alpha)
    }

    /** Soat strelkalari: [mm] — soat matritsasi (yuz markazi (0, 0.5)), [hours] 0..12, [minutes] 0..60. */
    private fun clockHands(f: MFrame, mm: FloatArray, hours: Float, minutes: Float, alpha: Float = 1f) {
        System.arraycopy(mm, 0, hand, 0, 16)
        Matrix.translateM(hand, 0, 0f, 0.5f, 0.03f); Matrix.rotateM(hand, 0, -hours / 12f * 360f, 0f, 0f, 1f)
        f.add("HAND_H", hand, Pal.DARK, alpha)
        System.arraycopy(mm, 0, hand, 0, 16)
        Matrix.translateM(hand, 0, 0f, 0.5f, 0.05f); Matrix.rotateM(hand, 0, -minutes / 60f * 360f, 0f, 0f, 1f)
        f.add("HAND_M", hand, Pal.RED, alpha)
        System.arraycopy(mm, 0, hand, 0, 16)
        Matrix.translateM(hand, 0, 0f, 0.5f, 0.07f); Matrix.scaleM(hand, 0, 0.06f, 0.06f, 0.06f); Matrix.translateM(hand, 0, 0f, -0.5f, 0f)
        f.add("SPHERE", hand, Pal.DARK, alpha)
    }

    // ---------- Javob joylari ----------

    /** Javob joyi ko'rinishi. */
    class PadLook(
        val color: Int, val label: String, val items: List<Item>, val style: Int,
        /** Tanlash jarayoni 0..1 (turgan joy). */
        val progress: Float,
        /** 0 — oddiy, 1 — to'g'ri (yashil), 2 — xato (qizil), 3 — to'g'ri javob ko'rsatilmoqda (yashil puls). */
        val state: Int,
        val alpha: Float = 1f,
        val showLabel: Boolean = true,
    )

    fun pad(f: MFrame, layout: PlayLayout, i: Int, look: PadLook) {
        val px = layout.padX(i); val pz = layout.padZ(i); val r = layout.padR; val sc = layout.scale
        val col = when (look.state) { 1, 3 -> Pal.GREEN; 2 -> Pal.RED; else -> look.color }
        val glow = when (look.state) { 1 -> 0.6f; 2 -> 0.4f; 3 -> 0.35f + 0.3f * sin(time * 6f); else -> look.progress * 0.6f }
        val faceYaw = atan2(camX - px, camZ - pz).coerceIn(-1.3f, 1.3f)
        when (look.style) {
            1 -> { // darvoza
                Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, px, 0f, pz); Matrix.rotateM(m, 0, deg(faceYaw), 0f, 1f, 0f)
                Matrix.scaleM(m, 0, 1.8f * r, 0.58f * sc, 0.9f * sc)
                f.add("GATE", m, col, look.alpha, glow)
                Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, px, 0.002f, pz); Matrix.scaleM(m, 0, 2f * r, 1f, 2f * r)
                f.add("PAD", m, col, look.alpha * 0.9f, glow)
            }
            2 -> { // ko'prik plitasi
                Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, px, 0f, pz); Matrix.rotateM(m, 0, deg(faceYaw), 0f, 1f, 0f)
                Matrix.scaleM(m, 0, 2.1f * r, 0.05f, 2.1f * r)
                f.add("CUBE", m, mix(Pal.WOOD, col, if (look.state == 0) 0.25f + 0.5f * look.progress else 0.7f), look.alpha, glow)
            }
            else -> {
                Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, px, 0.002f, pz); Matrix.scaleM(m, 0, 2f * r, 1f, 2f * r)
                f.add("PAD", m, col, look.alpha, glow)
            }
        }
        f.blob(px, 0.001f, pz, r * 1.15f, 0xFF000000.toInt(), 0.18f * look.alpha)
        if (look.progress > 0f && look.state == 0) f.blob(px, 0.04f, pz, r * (1.05f + 0.25f * look.progress), Pal.WHITE, -look.progress)
        // Ustidagi ko'rinish: 3D narsalar yoki yozuv.
        // Darvozada yozuv tepa to'sin ustida, boshqalarida joy ustida.
        val topY = if (look.style == 1) 1.7f * 0.58f * sc else 0.06f
        Matrix.setIdentityM(tmp, 0); Matrix.translateM(tmp, 0, px, topY, pz); Matrix.scaleM(tmp, 0, sc, sc, sc)
        val lx = (camX - px) / sc; val ly = (camY - topY) / sc; val lz = (camZ - pz) / sc
        val lift = if (look.state == 1) 0.06f * sin(time * 8f).coerceAtLeast(0f) else 0f
        if (look.items.isNotEmpty()) {
            for (it in look.items) {
                val faced = if (it.shape == Shape.TEXT || it.shape == Shape.LABEL || it.spin) it else it.copy(rotY = it.rotY + atan2(lx - it.x, lz - it.z).coerceIn(-1.2f, 1.2f))
                drawItem(f, faced.copy(y = faced.y + lift), tmp, lx, ly, lz, look.alpha, if (look.state == 1) 0.3f else 0f)
            }
            if (look.showLabel && look.label.isNotEmpty()) {
                drawItem(f, Item(Shape.LABEL, 0f, 0.62f + lift, 0f, 0.075f, Pal.WHITE, look.label), tmp, lx, ly, lz, look.alpha, 0f)
            }
        } else if (look.label.isNotEmpty()) {
            val glyphs = look.label.all { Glyphs.supported(it) }
            if (glyphs) {
                val w = Glyphs.width(look.label)
                val h = min(0.22f, 2.1f * r / sc / w.coerceAtLeast(0.5f))
                drawItem(f, Item(Shape.TEXT, 0f, 0.18f + lift, 0f, h, if (look.state == 0) Pal.WHITE else col, look.label), tmp, lx, ly, lz, look.alpha, if (look.state != 0) 0.5f else 0.15f)
            } else drawItem(f, Item(Shape.LABEL, 0f, 0.16f + lift, 0f, 0.085f, Pal.WHITE, look.label), tmp, lx, ly, lz, look.alpha, 0f)
        }
    }

    // ---------- Qiyofa ----------

    fun avatar(f: MFrame, a: Avatar, dt: Float) {
        if (!a.visible) return
        a.rig.advance(dt, a.speed)
        val pose = a.rig.pose(0f, 0f, a.yaw, a.speed, false, 0f, 9f, -1f, true, armsFree = true)
        Matrix.setIdentityM(base, 0); Matrix.translateM(base, 0, a.x, 0f, a.z); Matrix.scaleM(base, 0, a.scale, a.scale, a.scale)
        for (k in pose.parts.indices) {
            if (k == Rig.Part.GUN.ordinal) continue
            val c = a.colors[pose.colorIdx[k]]
            Matrix.multiplyMM(m, 0, base, 0, pose.parts[k], 0)
            val sphere = k == Rig.Part.HEAD.ordinal || k == Rig.Part.HELMET.ordinal
            f.add(if (sphere) "CSPHERE" else "CCUBE", m, (255 shl 24) or ((c[0] * 255).toInt() shl 16) or ((c[1] * 255).toInt() shl 8) or (c[2] * 255).toInt())
        }
        f.blob(a.x, 0.003f, a.z, 0.32f * a.scale / 0.62f, 0xFF000000.toInt(), 0.3f)
    }

    // ---------- Uchqunlar ----------

    val sparks = ArrayList<Spark>()

    fun burst(x: Float, y: Float, z: Float, n: Int, colors: IntArray, rnd: Random) {
        repeat(n) {
            val a = rnd.nextFloat() * 2 * PI.toFloat(); val up = 1.2f + rnd.nextFloat() * 1.6f; val sp = 0.4f + rnd.nextFloat() * 0.9f
            val life = 0.9f + rnd.nextFloat() * 0.7f
            sparks += Spark(x, y, z, cos(a) * sp, up, sin(a) * sp, life, life, colors[rnd.nextInt(colors.size)], 0.025f + rnd.nextFloat() * 0.03f)
        }
        while (sparks.size > 220) sparks.removeAt(0)
    }

    fun sparks(f: MFrame, dt: Float) {
        val it = sparks.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.life -= dt
            if (s.life <= 0f) { it.remove(); continue }
            s.vy -= 2.6f * dt; s.vx *= 0.985f; s.vz *= 0.985f
            s.x += s.vx * dt; s.y += s.vy * dt; s.z += s.vz * dt
            if (s.y < 0.01f) { s.y = 0.01f; s.vy = -s.vy * 0.35f }
            f.spark(s.x, s.y, s.z, s.size, s.color, (s.life / s.maxLife).coerceIn(0f, 1f))
        }
    }

    companion object {
        fun deg(r: Float) = r * 180f / PI.toFloat()
        fun mix(a: Int, b: Int, t: Float): Int {
            fun ch(sh: Int) = (((a shr sh) and 255) * (1 - t) + ((b shr sh) and 255) * t).toInt().coerceIn(0, 255)
            return (255 shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
        /** Biroz oshib, joyiga qaytadigan chiqish (pop). */
        fun easeBack(t: Float): Float { val c = 1.7f; val x = t.coerceIn(0f, 1f) - 1f; return 1f + (c + 1) * x * x * x + c * x * x }
        val PAD_COLORS = intArrayOf(Pal.BLUE, Pal.ORANGE, Pal.PURPLE, Pal.TEAL, Pal.PINK, Pal.YELLOW, Pal.INDIGO, Pal.RED)
    }
}

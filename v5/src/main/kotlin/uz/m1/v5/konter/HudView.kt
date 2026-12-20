package uz.m1.v5.konter

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import uz.m1.v5.kernel.konter.KMode
import uz.m1.v5.kernel.konter.KonterGame
import uz.m1.v5.kernel.konter.Mat
import uz.m1.v5.kernel.konter.Team
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Kill-lentadagi yozuv. */
class Feed(val text: String, val color: Int, val at: Long)

/** Ekran ustidagi ma'lumotlar: nishon, jon, o'q, pul, vaqt, hisob, radar, kill-lenta, xabarlar. */
class HudView(ctx: Context) : View(ctx) {
    var game: KonterGame? = null
    var me = ""
    var view = Mat.identity()
    var fovY = 60f
    var onTarget = false
    var hitAt = 0L; var headAt = 0L
    var hurt = ArrayList<Pair<Float, Long>>()  // dunyo yo'nalishi (yaw), vaqt
    val feed = ArrayList<Feed>()
    var center: String? = null
    var centerUntil = 0L
    var progress = -1f
    var progressLabel = ""
    var scoped = false
    var status = ""
    var safeTop = 0; var safeBottom = 0
    var mode = KMode.BOMB
    /** Kameradagi haqiqiy odamlar (ekran koordinatasida): kiyim belgisi rangida ramka va egasining ismi. */
    var persons: List<Person> = emptyList()
    /** Yo'riqnoma (birinchi o'yinda): boshqaruv qanday ishlaydi. */
    var hint: String? = null

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true; setShadowLayer(4f, 0f, 1f, 0xCC000000.toInt()) }

    fun say(text: String, ms: Long = 2500) { center = text; centerUntil = System.currentTimeMillis() + ms }

    override fun onDraw(c: Canvas) {
        val g = game ?: return
        val a = g.actors[me] ?: return
        val w = width.toFloat(); val h = height.toFloat()
        val now = System.currentTimeMillis()
        val cx = w / 2; val cy = h / 2

        if (scoped) {
            p.color = Color.BLACK
            val r = minOf(w, h) * 0.46f
            val path = android.graphics.Path().apply { addRect(0f, 0f, w, h, android.graphics.Path.Direction.CW); addCircle(cx, cy, r, android.graphics.Path.Direction.CCW) }
            c.drawPath(path, p)
            s.color = Color.BLACK; s.strokeWidth = 2f
            c.drawLine(cx - r, cy, cx + r, cy, s); c.drawLine(cx, cy - r, cx, cy + r, s)
        } else if (a.alive) {
            // Nishon: oraliq = hozirgi tarqalish.
            val gap = (tan(Math.toRadians(g.spreadDeg(a).toDouble())).toFloat() * (h / 2) / tan(Math.toRadians(fovY / 2.0)).toFloat()).coerceIn(6 * d, 80 * d)
            s.color = if (onTarget) 0xFFFF4D4D.toInt() else 0xFF7CFF8A.toInt(); s.strokeWidth = 2.5f * d
            val len = 9 * d
            c.drawLine(cx - gap - len, cy, cx - gap, cy, s); c.drawLine(cx + gap, cy, cx + gap + len, cy, s)
            c.drawLine(cx, cy - gap - len, cx, cy - gap, s); c.drawLine(cx, cy + gap, cx, cy + gap + len, s)
            p.color = s.color; c.drawCircle(cx, cy, 1.8f * d, p)
        }
        // Tegdi belgisi
        val hk = (now - maxOf(hitAt, headAt)) / 220f
        if (hk < 1f) {
            s.color = if (headAt > hitAt) Color.argb((255 * (1 - hk)).toInt(), 255, 60, 60) else Color.argb((255 * (1 - hk)).toInt(), 255, 255, 255)
            s.strokeWidth = 3 * d
            val r0 = 8 * d; val r1 = 18 * d
            for (k in 0..3) { val ang = Math.PI / 4 + k * Math.PI / 2; c.drawLine(cx + cos(ang).toFloat() * r0, cy + sin(ang).toFloat() * r0, cx + cos(ang).toFloat() * r1, cy + sin(ang).toFloat() * r1, s) }
        }
        // Zarar yo'nalishi: qizil yoy.
        val myYaw = Mat.yawOf(Mat.cameraForward(view))
        hurt.removeAll { now - it.second > 1200 }
        for ((yaw, at) in hurt) {
            val k = 1f - (now - at) / 1200f
            val rel = yaw - myYaw
            val ang = -rel - Math.PI.toFloat() / 2
            s.color = Color.argb((220 * k).toInt(), 255, 40, 40); s.strokeWidth = 10 * d
            val r = minOf(w, h) * 0.3f
            val deg = Math.toDegrees(ang.toDouble()).toFloat()
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), deg - 18, 36f, false, s)
        }
        if (hurt.isNotEmpty() && now - hurt.last().second < 250) { p.color = 0x33FF0000; c.drawRect(0f, 0f, w, h, p) }

        // Haqiqiy odamlar (kiyim belgisi)
        for (pp in persons) {
            s.strokeWidth = 3 * d
            s.color = pp.marker?.rgb ?: 0x66FFFFFF
            c.drawRoundRect(pp.left, pp.top, pp.right, pp.bottom, 12 * d, 12 * d, s)
            pp.marker?.let { m ->
                val owner = g.actors.values.firstOrNull { it.marker == m && it.id != me }
                if (owner != null) {
                    t.textAlign = Paint.Align.CENTER; t.textSize = 14 * d; t.color = m.rgb
                    c.drawText(owner.name + if (!owner.alive) " ✝" else "", (pp.left + pp.right) / 2, pp.top - 6 * d, t)
                }
            }
        }

        // Yuqori: hisob va vaqt (rejimga qarab)
        val top = safeTop + 10 * d
        t.textAlign = Paint.Align.CENTER
        t.textSize = 22 * d
        val left = if (g.bombPlanted) g.bombLeft else g.phaseLeft
        val time = "%d:%02d".format(left.toInt().coerceAtLeast(0) / 60, left.toInt().coerceAtLeast(0) % 60)
        p.color = 0x99000000.toInt()
        c.drawRoundRect(cx - 110 * d, top, cx + 110 * d, top + 46 * d, 14 * d, 14 * d, p)
        val tAlive = g.actors.values.count { it.team == Team.T && it.alive }; val ctAlive = g.actors.values.count { it.team == Team.CT && it.alive }
        when (mode) {
            KMode.SURVIVAL -> {
                t.color = Color.WHITE
                c.drawText(if (g.phaseLeft > 0f) "Dam ${g.phaseLeft.toInt()} s" else "${g.round}-to'lqin", cx, top + 32 * d, t)
                t.textSize = 12 * d; t.color = 0xCCFFFFFF.toInt()
                val enemies = g.actors.values.count { it.team != g.homeTeam && it.alive }
                c.drawText("Dushman: $enemies  ·  Yengilgan to'lqin: ${g.scoreCT}  ·  O'ldirgan: ${a.kills}", cx, top + 62 * d, t)
            }
            else -> {
                t.color = 0xFFFFB74D.toInt(); c.drawText("${g.scoreT}", cx - 80 * d, top + 32 * d, t)
                t.color = 0xFF64B5F6.toInt(); c.drawText("${g.scoreCT}", cx + 80 * d, top + 32 * d, t)
                t.color = if (g.bombPlanted) 0xFFFF5252.toInt() else Color.WHITE
                c.drawText(if (g.phase == KonterGame.Phase.BUY) (if (mode == KMode.TDM) "Tayyor $time" else "Xarid $time") else if (g.bombPlanted) "💣 $time" else time, cx, top + 32 * d, t)
                t.textSize = 12 * d; t.color = 0xCCFFFFFF.toInt()
                c.drawText(if (mode == KMode.TDM) "Hujum ${g.scoreT}  ·  ${g.killsToWin} gacha  ·  Himoya ${g.scoreCT}" else "Hujum: $tAlive  ·  Raund ${g.round}  ·  Himoya: $ctAlive", cx, top + 62 * d, t)
            }
        }

        // Radar (chap yuqori)
        val rr = 52 * d; val rx = 14 * d + rr; val ry = top + rr
        p.color = 0x99000000.toInt(); c.drawCircle(rx, ry, rr, p)
        s.color = 0x55FFFFFF; s.strokeWidth = 1.5f * d; c.drawCircle(rx, ry, rr, s)
        val scale = rr / 22f
        fun radar(x: Float, z: Float, col: Int, size: Float) {
            val dx = x - a.x; val dz = z - a.z
            // Qarash tomoni tepada.
            val ca = cos(myYaw); val sa = sin(myYaw)
            val lx = ca * dx - sa * dz; val lz = sa * dx + ca * dz
            var px = lx * scale; var pz = lz * scale
            val l = hypot(px, pz); if (l > rr - 4 * d) { px *= (rr - 4 * d) / l; pz *= (rr - 4 * d) / l }
            p.color = col; c.drawCircle(rx + px, ry + pz, size, p)
        }
        if (mode == KMode.BOMB) for (st in g.map.sites) { radar(st.x, st.z, 0x88FFC24B.toInt(), 6 * d) }
        if (g.bombPlanted && ((now / 300) % 2 == 0L)) radar(g.bombX, g.bombZ, 0xFFFF1744.toInt(), 4 * d)
        val eye = uz.m1.v5.kernel.Vec3(a.x, a.eye, a.z)
        for (o in g.actors.values) if (o.alive && o.id != me) {
            val ally = o.team == a.team
            if (ally || g.visible(eye, o)) radar(o.x, o.z, if (ally) 0xFF64FFDA.toInt() else 0xFFFF5252.toInt(), 3.5f * d)
        }
        p.color = Color.WHITE; c.drawCircle(rx, ry, 3.5f * d, p)

        // Kill-lenta (o'ng yuqori)
        feed.removeAll { now - it.at > 6000 }
        t.textAlign = Paint.Align.RIGHT; t.textSize = 13 * d
        feed.takeLast(5).forEachIndexed { i, f ->
            val y = top + 70 * d + i * 22 * d
            t.color = f.color
            c.drawText(f.text, w - 14 * d, y, t)
        }

        // Pastki chap: jon va zirh
        val by = h - safeBottom - 20 * d
        t.textAlign = Paint.Align.LEFT; t.textSize = 26 * d
        t.color = if (a.hp > 30) Color.WHITE else 0xFFFF5252.toInt()
        c.drawText("✚ ${a.hp}", 16 * d, by - 64 * d, t)
        t.textSize = 16 * d; t.color = 0xFFB0BEC5.toInt()
        c.drawText("🛡 ${a.armor}   $${a.money}", 16 * d, by - 40 * d, t)
        // O'q
        t.textAlign = Paint.Align.CENTER; t.textSize = 16 * d; t.color = Color.WHITE
        val reloading = a.reloading(g.t)
        c.drawText(if (reloading) "Qayta o'qlanmoqda…" else "${a.current.label}  ${a.ammo()} / ${a.reserve[a.current.ordinal]}" + if (a.grenades > 0) "  · granata" else "", cx, by - 40 * d, t)
        if (a.hasBomb && mode == KMode.BOMB) { t.color = 0xFFFF8A65.toInt(); c.drawText("Sizda bomba bor — A yoki B nuqtaga boring", cx, by - 62 * d, t) }

        // Bomba qo'yish/zararsizlantirish chizig'i
        if (progress >= 0f) {
            val bw = w * 0.5f; val bx = cx - bw / 2; val bty = cy + 70 * d
            p.color = 0xAA000000.toInt(); c.drawRoundRect(bx, bty, bx + bw, bty + 14 * d, 7 * d, 7 * d, p)
            p.color = 0xFFFFC24B.toInt(); c.drawRoundRect(bx, bty, bx + bw * progress.coerceIn(0f, 1f), bty + 14 * d, 7 * d, 7 * d, p)
            t.textSize = 14 * d; t.color = Color.WHITE; c.drawText(progressLabel, cx, bty - 8 * d, t)
        }
        // Markaziy xabar
        val msg = center
        if (msg != null && now < centerUntil) {
            t.textSize = 24 * d; t.color = Color.WHITE
            c.drawText(msg, cx, cy - 90 * d, t)
        } else if (!a.alive && g.phase == KonterGame.Phase.LIVE) {
            t.textSize = 20 * d; t.color = 0xFFFF8A80.toInt()
            val msgDead = when {
                mode == KMode.TDM && a.respawnAt > 0f -> "Qayta tug'ilish: ${(a.respawnAt - g.t).coerceAtLeast(0f).toInt() + 1} s"
                mode == KMode.SURVIVAL -> "Siz halok bo'ldingiz — ittifoqchilar to'lqinni yengsa qaytasiz"
                else -> "Siz halok bo'ldingiz — keyingi raundni kuting"
            }
            c.drawText(msgDead, cx, cy - 90 * d, t)
        }
        hint?.let { hs ->
            t.textSize = 14 * d; t.color = 0xEEFFFFFF.toInt()
            hs.split('\n').forEachIndexed { i, line -> c.drawText(line, cx, cy + 110 * d + i * 20 * d, t) }
        }
        if (status.isNotEmpty()) { t.textSize = 12 * d; t.color = 0xAAFFFFFF.toInt(); c.drawText(status, cx, h - safeBottom - 6 * d, t) }
        postInvalidateOnAnimation()
    }

    fun damageFrom(fromX: Float, fromZ: Float) {
        val a = game?.actors?.get(me) ?: return
        hurt += atan2(-(fromX - a.x), -(fromZ - a.z)) to System.currentTimeMillis()
    }
}

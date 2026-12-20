package uz.m1.v5.tennis

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View

/**
 * Tennis ustidagi yozuvlar (3D render ustida, Canvas): hisob tablosi, zarba nomi va tezligi, ochko xabari, maslahat,
 * kaft rejimida — qo'lingiz skeleti (raketka qayerda ekanini ko'rish uchun).
 */
class TennisHud(ctx: Context) : View(ctx) {
    var myName = "Siz"
    var oppName = "Raqib"
    var myScore = 0
    var oppScore = 0
    /** true — men uzataman, false — raqib, null — ko'rsatilmaydi. */
    var serveMe: Boolean? = null
    var subline: String? = null
    var message: String? = null
    var messageColor = Color.WHITE
    var hint: String? = null
    /** Katta markaziy ko'rsatma (AR: stolni joylash). */
    var center: String? = null
    /** Qo'l nuqtalari (21 × x, y normallashgan), null — chizilmaydi. */
    var hand: FloatArray? = null

    private var shotText: String? = null
    private var shotSub: String? = null
    private var shotAt = 0L

    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; setShadowLayer(6f, 0f, 2f, 0xAA000000.toInt()) }
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 4f }
    private val r = RectF()

    fun showShot(title: String, sub: String) { shotText = title; shotSub = sub; shotAt = SystemClock.uptimeMillis() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        hand?.let { drawHand(c, it, w, h) }
        // Tablo
        val top = paddingTop + 10 * d
        t.textSize = 17 * d; t.isFakeBoldText = true
        val left = "$myName  $myScore"; val right = "$oppScore  $oppName"
        val lw = t.measureText(left); val rw = t.measureText(right)
        val half = maxOf(lw, rw) + 22 * d
        r.set(w / 2 - half - 14 * d, top, w / 2 + half + 14 * d, top + 40 * d)
        p.color = 0xB3101722.toInt(); c.drawRoundRect(r, 20 * d, 20 * d, p)
        t.color = Color.WHITE
        t.textAlign = Paint.Align.RIGHT; c.drawText(left, w / 2 - 14 * d, top + 27 * d, t)
        t.textAlign = Paint.Align.LEFT; c.drawText(right, w / 2 + 14 * d, top + 27 * d, t)
        t.textAlign = Paint.Align.CENTER; t.color = 0x99FFFFFF.toInt(); c.drawText(":", w / 2, top + 26 * d, t)
        serveMe?.let { me ->
            p.color = 0xFFFFD54F.toInt()
            val x = if (me) w / 2 - 14 * d - lw - 10 * d else w / 2 + 14 * d + rw + 10 * d
            c.drawCircle(x, top + 20 * d, 4.5f * d, p)
        }
        subline?.let { t.isFakeBoldText = false; t.textSize = 12 * d; t.color = 0xCCFFFFFF.toInt(); c.drawText(it, w / 2, top + 58 * d, t) }
        // Zarba: 1.4 s ko'rinadi, so'nib boradi.
        val age = SystemClock.uptimeMillis() - shotAt
        if (shotText != null && age < 1400) {
            val a = if (age < 1000) 1f else 1f - (age - 1000) / 400f
            t.isFakeBoldText = true; t.textSize = 22 * d; t.color = Color.argb((255 * a).toInt(), 255, 236, 179)
            c.drawText(shotText!!, w / 2, h * 0.2f, t)
            shotSub?.let { t.isFakeBoldText = false; t.textSize = 14 * d; t.color = Color.argb((220 * a).toInt(), 255, 255, 255); c.drawText(it, w / 2, h * 0.2f + 22 * d, t) }
        }
        message?.let { t.isFakeBoldText = true; t.textSize = 24 * d; t.color = messageColor; c.drawText(it, w / 2, h * 0.34f, t) }
        center?.let { msg ->
            t.isFakeBoldText = true; t.textSize = 18 * d; t.color = Color.WHITE
            val lines = msg.split('\n')
            val y0 = h * 0.5f - (lines.size - 1) * 13 * d
            val widest = lines.maxOf { t.measureText(it) }
            r.set(w / 2 - widest / 2 - 18 * d, y0 - 30 * d, w / 2 + widest / 2 + 18 * d, y0 + (lines.size - 1) * 26 * d + 14 * d)
            p.color = 0x99101722.toInt(); c.drawRoundRect(r, 16 * d, 16 * d, p)
            for ((i, s) in lines.withIndex()) c.drawText(s, w / 2, y0 + i * 26 * d, t)
        }
        hint?.let { t.isFakeBoldText = false; t.textSize = 14 * d; t.color = 0xEEFFFFFF.toInt(); c.drawText(it, w / 2, h - paddingBottom - 28 * d, t) }
    }

    private fun drawHand(c: Canvas, pts: FloatArray, w: Float, h: Float) {
        ln.color = 0x66FFFFFF; ln.strokeWidth = 3.5f * d
        for (i in BONES.indices step 2) {
            val a = BONES[i]; val b = BONES[i + 1]
            c.drawLine(pts[a * 2] * w, pts[a * 2 + 1] * h, pts[b * 2] * w, pts[b * 2 + 1] * h, ln)
        }
        p.color = 0x99FFFFFF.toInt()
        for (i in 0 until 21) c.drawCircle(pts[i * 2] * w, pts[i * 2 + 1] * h, 3.5f * d, p)
    }

    companion object {
        /** MediaPipe qo'l suyaklari (juft indekslar). */
        private val BONES = intArrayOf(
            0, 1, 1, 2, 2, 3, 3, 4, 0, 5, 5, 6, 6, 7, 7, 8, 5, 9, 9, 10, 10, 11, 11, 12,
            9, 13, 13, 14, 14, 15, 15, 16, 13, 17, 0, 17, 17, 18, 18, 19, 19, 20,
        )
    }
}

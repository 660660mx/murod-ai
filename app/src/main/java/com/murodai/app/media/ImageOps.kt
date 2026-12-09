package com.murodai.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.media.ExifInterface

/** Foto muharriri sozlamalari. Hammasi qurilmada, offlayn. */
data class EditParams(
    val brightness: Float = 0f,   // -100..100
    val contrast: Float = 1f,     // 0.5..2
    val saturation: Float = 1f,   // 0..2
    val filter: PhotoFilter = PhotoFilter.NONE,
    val rotation: Int = 0,        // 0, 90, 180, 270
    val flipH: Boolean = false,
    val caption: String = "",
    val captionSizePct: Float = 6f,
    val captionColor: Int = Color.WHITE,
    val captionAtTop: Boolean = false,
)

enum class PhotoFilter(val title: String) { NONE("Asl"), GRAY("Oq-qora"), SEPIA("Sepiya"), INVERT("Negativ"), COOL("Sovuq"), WARM("Iliq"), VIVID("Yorqin") }

object ImageOps {
    /** Uri'dan rasmni xotirani tejab (maxSide gacha kichraytirib) va EXIF burilishini hisobga olib o'qiydi. */
    fun load(context: Context, uri: Uri, maxSide: Int = 2048): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val deg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        val scaled = scaleDown(bmp, maxSide)
        return if (deg == 0) scaled else rotate(scaled, deg, false)
    }

    fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val m = maxOf(src.width, src.height)
        if (m <= maxSide) return src
        val s = maxSide.toFloat() / m
        return Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
    }

    fun rotate(src: Bitmap, degrees: Int, flipH: Boolean): Bitmap {
        if (degrees % 360 == 0 && !flipH) return src
        val m = Matrix()
        if (flipH) m.postScale(-1f, 1f)
        m.postRotate(degrees.toFloat())
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun colorMatrix(p: EditParams): ColorMatrix {
        val cm = ColorMatrix()
        cm.setSaturation(p.saturation)
        val c = p.contrast
        val t = (1f - c) * 128f + p.brightness
        cm.postConcat(ColorMatrix(floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )))
        val f = when (p.filter) {
            PhotoFilter.NONE -> null
            PhotoFilter.GRAY -> ColorMatrix().apply { setSaturation(0f) }
            PhotoFilter.SEPIA -> ColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ))
            PhotoFilter.INVERT -> ColorMatrix(floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ))
            PhotoFilter.COOL -> ColorMatrix().apply { setScale(0.9f, 1f, 1.15f, 1f) }
            PhotoFilter.WARM -> ColorMatrix().apply { setScale(1.15f, 1.02f, 0.85f, 1f) }
            PhotoFilter.VIVID -> ColorMatrix().apply { setSaturation(1.6f) }
        }
        if (f != null) cm.postConcat(f)
        return cm
    }

    /** Barcha tahrirlarni qo'llaydi va yangi Bitmap qaytaradi. */
    fun apply(src: Bitmap, p: EditParams): Bitmap {
        val rotated = rotate(src, p.rotation, p.flipH)
        val out = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(p)) }
        canvas.drawBitmap(rotated, 0f, 0f, paint)
        if (p.caption.isNotBlank()) drawCaption(canvas, out.width, out.height, p)
        return out
    }

    private fun drawCaption(canvas: Canvas, w: Int, h: Int, p: EditParams) {
        val size = h * p.captionSizePct / 100f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.captionColor
            textSize = size
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            setShadowLayer(size / 8f, 0f, size / 16f, Color.BLACK)
        }
        val lines = wrap(p.caption, paint, w * 0.92f)
        val lineH = size * 1.2f
        var y = if (p.captionAtTop) size * 1.4f else h - lineH * (lines.size - 1) - size * 0.6f
        for (line in lines) {
            canvas.drawText(line, w / 2f, y, paint)
            y += lineH
        }
    }

    private fun wrap(text: String, paint: Paint, maxW: Float): List<String> {
        val out = mutableListOf<String>()
        for (para in text.split('\n')) {
            var line = ""
            for (word in para.split(' ')) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxW || line.isEmpty()) line = candidate
                else { out += line; line = word }
            }
            out += line
        }
        return out
    }

    /** GIF uchun: rasmni berilgan o'lchamga letterbox qilib ARGB massivini qaytaradi. */
    fun framePixels(src: Bitmap, w: Int, h: Int): IntArray {
        val boxed = VideoEncoder.letterbox(src, w, h)
        val px = IntArray(w * h)
        boxed.getPixels(px, 0, w, 0, 0, w, h)
        return px
    }
}

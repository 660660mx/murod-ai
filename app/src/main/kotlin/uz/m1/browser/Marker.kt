package uz.m1.browser

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import uz.m1.core.games.ArStrike
import java.util.concurrent.Executors

/**
 * Konter AR o'yinchi belgisi: "M1T:KOD" yozilgan katta QR. Kiyimga (ko'krakka) taqiladi.
 * Kamera faqat shu belgini taniydi: belgisi yo'q odam hech qachon nishon bo'lmaydi. Hammasi telefonda, internetsiz (ZXing).
 */
object Marker {
    const val PREFIX = "M1T:"
    /** Eng kichik QR (21×21) — modullari yirik, uzoqdan ham o'qiladi. */
    fun bitmap(code: String, size: Int = 1024): Bitmap {
        val m = QRCodeWriter().encode(PREFIX + code, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L))
        val w = m.width; val h = m.height; val px = IntArray(w * h) { if (m.get(it % w, it / w)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}

/** Kadrdagi belgilarni fon oqimida qidiradi; natija ekran ulushlarida (0..1), orqa kamera foni markazdan kesilganini hisobga olib. */
class MarkerEye {
    private val pool = Executors.newSingleThreadExecutor { Thread(it, "M1-Marker").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    @Volatile private var busy = false; private var lastAt = 0L
    private val reader = QRCodeMultiReader(); private val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))

    fun look(img: Bitmap, screenW: Int, screenH: Int, now: Long, out: (List<ArStrike.Seen>) -> Unit) {
        if (busy || now - lastAt < 110 || img.isRecycled) return
        lastAt = now; busy = true
        val w = img.width; val h = img.height; val px = IntArray(w * h); img.getPixels(px, 0, w, 0, 0, w, h)
        pool.execute {
            try {
                val res = runCatching { reader.decodeMultiple(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, px))), hints) }.getOrNull() ?: emptyArray()
                val si = w.toFloat() / h; val ss = screenW.toFloat() / screenH
                fun sx(u: Float) = if (si > ss) (u - .5f) / (ss / si) + .5f else u
                fun sy(v: Float) = if (si > ss) v else (v - .5f) / (si / ss) + .5f
                out(res.mapNotNull { r -> val t = r.text ?: return@mapNotNull null; if (!t.startsWith(Marker.PREFIX)) return@mapNotNull null; val p = r.resultPoints ?: return@mapNotNull null; if (p.isEmpty()) return@mapNotNull null
                    val xs = p.map { it.x / w }; val ys = p.map { it.y / h }; val pad = (xs.max() - xs.min()) * .25f
                    ArStrike.Seen(t.removePrefix(Marker.PREFIX), sx(xs.min() - pad), sy(ys.min() - pad), sx(xs.max() + pad), sy(ys.max() + pad)) })
            } finally { busy = false }
        }
    }
}

package uz.m1.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import java.io.File

/**
 * Video studiya: ilova ekranini (kamera uslublari, 3D, o'yinlar bilan) videoga yozadi.
 * Android har safar ruxsat so'raydi; yozuv davomida bildirishnoma turadi va undan to'xtatiladi.
 * Video "Movies/3D M1" papkasiga, galereyaga tushadi. Hech qayerga yuborilmaydi.
 */
class Recorder : Service() {
    private var projection: MediaProjection? = null; private var recorder: MediaRecorder? = null; private var display: VirtualDisplay? = null; private var file: File? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        val code = i?.getIntExtra("code", 0) ?: 0
        @Suppress("DEPRECATION") val data: Intent = i?.getParcelableExtra("data") ?: run { stopSelf(); return START_NOT_STICKY }
        val n = note()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(7, n)
        runCatching { begin(code, data) }.onFailure { running = false; stopSelf() }
        return START_NOT_STICKY
    }

    private fun begin(code: Int, data: Intent) {
        val m = getSystemService(MediaProjectionManager::class.java); val p = m.getMediaProjection(code, data) ?: throw IllegalStateException("ruxsat yo'q")
        projection = p
        p.registerCallback(object : MediaProjection.Callback() { override fun onStop() { stopSelf() } }, Handler(Looper.getMainLooper()))
        val dm = resources.displayMetrics; val scale = minOf(1f, 1280f / maxOf(dm.widthPixels, dm.heightPixels))
        val w = (dm.widthPixels * scale).toInt() / 2 * 2; val h = (dm.heightPixels * scale).toInt() / 2 * 2
        val f = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "3D-M1-${System.currentTimeMillis()}.mp4"); file = f
        val r = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setVideoSize(w, h); setVideoFrameRate(30); setVideoEncodingBitRate(6_000_000); setOutputFile(f.absolutePath); prepare()
        }
        recorder = r
        display = p.createVirtualDisplay("3D M1", w, h, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        r.start(); running = true
    }

    override fun onDestroy() {
        running = false
        runCatching { recorder?.stop() }; runCatching { recorder?.release() }; runCatching { display?.release() }; runCatching { projection?.stop() }
        recorder = null; display = null; projection = null
        file?.let(::publish); super.onDestroy()
    }

    /** Galereyaga qo'shish: Android 10+ da MediaStore orqali "Movies/3D M1" ga ko'chiriladi. */
    private fun publish(f: File) {
        if (!f.exists() || f.length() < 1000) { f.delete(); return }
        if (Build.VERSION.SDK_INT >= 29) runCatching {
            val v = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, f.name); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/3D M1") }
            val u = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v) ?: return@runCatching
            contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } }; f.delete()
        }
        last = f.name
    }

    private fun note(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("rec", "Ekran videosi", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, Recorder::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION") val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "rec") else Notification.Builder(this)
        return b.setContentTitle("3D M1 video yozmoqda").setContentText("To‘xtatish uchun bosing").setSmallIcon(android.R.drawable.presence_video_online).setContentIntent(stop).setOngoing(true).build()
    }

    companion object {
        const val STOP = "uz.m1.browser.REC_STOP"
        @Volatile var running = false; private set
        @Volatile var last: String? = null
        fun start(c: Context, code: Int, data: Intent) { val i = Intent(c, Recorder::class.java).putExtra("code", code).putExtra("data", data); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
        fun stop(c: Context) { c.startService(Intent(c, Recorder::class.java).setAction(STOP)) }
    }
}

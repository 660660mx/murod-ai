package uz.m1.v5.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import uz.m1.v5.MainActivity

/**
 * Fon xizmati: ilova yopiq bo'lsa ham Pegasus "Pegasus, ..." deb chaqirilishini tinglaydi.
 * Android talabi bo'yicha doim ko'rinib turadigan bildirishnoma bor, unda "To'xtatish" tugmasi.
 * Faqat ilova ichidan (foydalanuvchi ko'rib turganda) yoqiladi — shunda mikrofon ruxsati amal qiladi.
 */
class PegasusService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Pegasus.get(this).everywhere = false
            Pegasus.get(this).stopBackgroundListening()
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); running = false
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pegasus", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Pegasus fonda tinglayotganini ko'rsatadi"
        })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, PegasusService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Pegasus tinglayapti")
            .setContentText("\"Pegasus, ...\" deb buyruq bering")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "To'xtatish", stop).build())
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(ID, n)
        } catch (e: Exception) {
            stopSelf(); running = false
            return START_NOT_STICKY
        }
        running = true
        val p = Pegasus.get(this)
        p.everywhere = true
        if (!p.startBackgroundListening()) {
            // Oflayn model yoki mikrofon yo'q: xizmat ma'nosiz.
            p.everywhere = false
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); running = false
        }
        return START_STICKY
    }

    override fun onDestroy() { running = false; super.onDestroy() }

    companion object {
        private const val CHANNEL = "pegasus"
        private const val ID = 4401
        private const val ACTION_STOP = "uz.m1.v5.PEGASUS_STOP"
        @Volatile var running = false; private set

        fun start(c: Context) = ContextCompat.startForegroundService(c, Intent(c, PegasusService::class.java))
        fun stop(c: Context) { c.startService(Intent(c, PegasusService::class.java).setAction(ACTION_STOP)) }
    }
}

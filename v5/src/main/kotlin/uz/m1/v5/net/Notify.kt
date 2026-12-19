package uz.m1.v5.net

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import uz.m1.v5.MainActivity
import uz.m1.v5.R

/** Bildirishnomalar (R-304): taklif keldi, do'st onlayn bo'ldi, navbat sizda. */
object Notify {
    private const val CHANNEL = "m1v5"
    private var id = 100

    fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(ctx: Context, title: String, text: String, link: String?) {
        if (!allowed(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Do'stlar va o'yinlar", NotificationManager.IMPORTANCE_HIGH))
        }
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (link != null) { action = Intent.ACTION_VIEW; data = Uri.parse(link) }
        }
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(id++, n)
    }
}

object GameNames {
    val all = linkedMapOf(
        "konter" to "Konter kamera", "shaxmat" to "Shaxmat", "shashka" to "Shashka", "tennis" to "Stol tennisi",
        "matematika" to "Matematika", "mushuk" to "Mushuk", "futbol" to "Futbol AR", "mashina" to "Mashina",
    )
    fun of(id: String) = all[id] ?: id.ifBlank { "O'yin" }
}

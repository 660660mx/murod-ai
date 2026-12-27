package PACKAGE;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Qoʻngʻiroq davomida ilova fonga oʻtsa ham mikrofon uzilmasligi uchun. Qoʻngʻiroq tugashi bilan toʻxtaydi. */
public class CallService extends Service {
    @Override
    public int onStartCommand(Intent i, int f, int id) {
        NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) n.createNotificationChannel(new NotificationChannel("oncall", "Qoʻngʻiroq", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "oncall") : new Notification.Builder(this);
        String t = i == null ? "" : i.getStringExtra("t");
        Notification o = b.setSmallIcon(getApplicationInfo().icon).setContentTitle("108 (101) Card club").setContentText(t).setOngoing(true).setContentIntent(Go108.open(this)).build();
        try { if (Build.VERSION.SDK_INT >= 30) startForeground(8, o, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); else startForeground(8, o); } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent i) { stopSelf(); }

    @Override
    public IBinder onBind(Intent i) { return null; }
}

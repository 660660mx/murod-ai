package PACKAGE;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/** Yopiq/qulflangan ilovaga qoʻngʻiroq kelganda: lockscreen ustida jiringlaydigan qoʻngʻiroq ekrani.
 *  Boshqa barcha push-xabarlar push-plagin orqali oʻz yoʻlida ketadi (super). */
public class FcmService extends com.capacitorjs.plugins.pushnotifications.MessagingService {
    static Ringtone RING;
    static void stopRing() { try { if (RING != null) { RING.stop(); RING = null; } } catch (Exception e) { } }

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        if (d != null && "call".equals(d.get("kind"))) { showCall(d); return; }
        super.onMessageReceived(msg);
    }

    private void showCall(Map<String, String> d) {
        // Ilova ochiq (foreground) boʻlsa — ichki WS qoʻngʻiroq ekranini oʻzi koʻrsatadi, ikki marta chiqmasin
        try {
            android.app.ActivityManager.RunningAppProcessInfo in = new android.app.ActivityManager.RunningAppProcessInfo();
            android.app.ActivityManager.getMyMemoryState(in);
            if (in.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return;
        } catch (Exception e) { }
        Context c = this;
        String name = d.get("name"); if (name == null || name.isEmpty()) name = "108 (101) Card club";
        String chat = d.get("chat"); if (chat == null) chat = "";
        boolean video = "1".equals(d.get("video"));
        NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Uri tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("incall", "Qoʻngʻiroq", NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true); ch.setVibrationPattern(new long[] { 0, 700, 600, 700, 600, 700 });
            ch.setSound(null, null); // ovozni oʻzimiz aylantirib chalamiz
            ch.setBypassDnd(true); ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            n.createNotificationChannel(ch);
        }
        Intent ai = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("call_chat", chat).putExtra("call_video", video).putExtra("call_answer", true);
        int fl = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent answerPI = PendingIntent.getActivity(c, 101, ai, fl);
        PendingIntent declinePI = PendingIntent.getBroadcast(c, 102, new Intent(c, CallDecline.class), fl);
        Intent fi = new Intent(c, IncomingCallActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("call_chat", chat).putExtra("call_video", video).putExtra("call_name", name);
        PendingIntent fsPI = PendingIntent.getActivity(c, 103, fi, fl);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "incall") : new Notification.Builder(c);
        b.setSmallIcon(getApplicationInfo().icon).setContentTitle(name)
                .setContentText(video ? "\uD83D\uDCF9 Video qoʻngʻiroq" : "\uD83D\uDCDE Qoʻngʻiroq")
                .setCategory(Notification.CATEGORY_CALL).setOngoing(true).setAutoCancel(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC).setFullScreenIntent(fsPI, true);
        if (Build.VERSION.SDK_INT >= 31) {
            android.app.Person p = new android.app.Person.Builder().setName(name).build();
            b.setStyle(Notification.CallStyle.forIncomingCall(p, declinePI, answerPI));
        } else {
            b.addAction(new Notification.Action.Builder(0, "Rad etish", declinePI).build());
            b.addAction(new Notification.Action.Builder(0, "Koʻtarish", answerPI).build());
            b.setContentIntent(answerPI);
        }
        n.notify(9, b.build());
        try {
            stopRing(); RING = RingtoneManager.getRingtone(c, tone);
            if (RING != null) {
                if (Build.VERSION.SDK_INT >= 21) RING.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
                if (Build.VERSION.SDK_INT >= 28) RING.setLooping(true);
                RING.play();
                new Handler(Looper.getMainLooper()).postDelayed(FcmService::stopRing, 35000);
            }
        } catch (Exception e) { }
    }
}

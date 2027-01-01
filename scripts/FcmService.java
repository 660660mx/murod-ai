package PACKAGE;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import com.google.firebase.messaging.RemoteMessage;
import java.lang.ref.WeakReference;
import java.util.Map;

/** Yopiq yoki qulflangan telefonga kelgan qoʻngʻiroq: jiringlash, bildirishnoma va toʻliq ekran.
 *  Teruvchi bekor qilsa yoki boshqa telefonda javob berilsa, server "callend" yuboradi va hammasi yopiladi.
 *  Boshqa push-xabarlar push-plagin orqali oʻz yoʻlida ketadi (super). */
public class FcmService extends com.capacitorjs.plugins.pushnotifications.MessagingService {
    static final int RING_ID = 9, MISS_ID = 10;
    private static final long LIFE = 42000;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Ringtone ring;
    private static Vibrator vib;
    private static String chat, endChat;
    private static long endT;
    private static WeakReference<Activity> screen = new WeakReference<>(null);
    private static Runnable over;

    /** Qoʻngʻiroq oynasidagi yozuvlar: uz, ru, en, ko, de */
    static String tx(String lang, int k) {
        String[][] T = {
            { "Ovozli qoʻngʻiroq", "Video qoʻngʻiroq", "Rad etish", "Javob berish", "Javobsiz qoʻngʻiroq", "Qoʻngʻiroqlar" },
            { "Аудиозвонок", "Видеозвонок", "Отклонить", "Ответить", "Пропущенный звонок", "Звонки" },
            { "Voice call", "Video call", "Decline", "Answer", "Missed call", "Calls" },
            { "음성 통화", "영상 통화", "거절", "받기", "부재중 전화", "통화" },
            { "Sprachanruf", "Videoanruf", "Ablehnen", "Annehmen", "Verpasster Anruf", "Anrufe" } };
        int i = "ru".equals(lang) ? 1 : "en".equals(lang) ? 2 : "ko".equals(lang) ? 3 : "de".equals(lang) ? 4 : 0;
        return T[i][k];
    }

    static synchronized void stopRing() {
        try { if (ring != null) ring.stop(); } catch (Exception e) { }
        ring = null;
        try { if (vib != null) vib.cancel(); } catch (Exception e) { }
        vib = null;
    }

    /** Ovoz, bildirishnoma va toʻliq ekranni birga yopadi */
    static synchronized void endRing(Context c) {
        stopRing(); chat = null;
        if (over != null) { H.removeCallbacks(over); over = null; }
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n != null) n.cancel(RING_ID);
        final Activity a = screen.get(); screen = new WeakReference<>(null);
        if (a != null) H.post(() -> { if (!a.isFinishing()) a.finish(); });
    }

    /** Ekran ochilguncha qoʻngʻiroq tugab ulgurgan boʻlishi mumkin */
    static synchronized boolean show(Activity a, String c) {
        if (chat != null && !chat.equals(c)) return false;
        if (chat == null && endChat != null && endChat.equals(c) && System.currentTimeMillis() - endT < 60000) return false;
        screen = new WeakReference<>(a); return true;
    }

    private static long num(String s) { try { return Long.parseLong(s); } catch (Exception e) { return 0; } }
    private static String str(Map<String, String> d, String k) { String s = d.get(k); return s == null ? "" : s; }
    private static long lastEnd;

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        String kind = str(d, "kind");
        if ("call".equals(kind)) { showCall(d); return; }
        if ("callend".equals(kind)) { endCall(d); return; }
        super.onMessageReceived(msg);
    }

    private void endCall(Map<String, String> d) {
        String c = str(d, "chat"); boolean was;
        synchronized (FcmService.class) {
            endChat = c; endT = System.currentTimeMillis(); lastEnd = num(d.get("t")); was = chat == null || chat.equals(c);
        }
        if (was) endRing(this);
        if (!"miss".equals(str(d, "why")) || open()) return;
        String l = str(d, "lang"); NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) n.createNotificationChannel(new NotificationChannel("missed", tx(l, 4), NotificationManager.IMPORTANCE_DEFAULT));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "missed") : new Notification.Builder(this);
        n.notify(MISS_ID, b.setSmallIcon(getApplicationInfo().icon).setContentTitle(str(d, "name")).setContentText(tx(l, 4)).setCategory(Notification.CATEGORY_CALL).setAutoCancel(true).setContentIntent(Go108.open(this)).build());
    }

    /** Ilova ekranda ochiqmi: unda qoʻngʻiroqni ilovaning oʻzi koʻrsatadi */
    private static boolean open() {
        try {
            ActivityManager.RunningAppProcessInfo i = new ActivityManager.RunningAppProcessInfo(); ActivityManager.getMyMemoryState(i);
            return i.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
        } catch (Exception e) { return false; }
    }

    private void showCall(Map<String, String> d) {
        String c = str(d, "chat"), l = str(d, "lang"), name = str(d, "name"); long t = num(d.get("t"));
        if (c.isEmpty() || open()) return; if (name.isEmpty()) name = "108 (101) Card club";
        synchronized (FcmService.class) {
            if (chat != null && !chat.equals(c)) return;                       // allaqachon boshqa qoʻngʻiroq jiringlayapti
            if (c.equals(endChat) && t > 0 && t <= lastEnd) return;            // xabarlar teskari tartibda keldi
            chat = c;
        }
        boolean video = "1".equals(d.get("video"));
        NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            n.deleteNotificationChannel("incall");
            NotificationChannel h = new NotificationChannel("incall2", tx(l, 5), NotificationManager.IMPORTANCE_HIGH);
            h.setSound(null, null); h.enableVibration(false); h.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC); // ovoz va tebranish: pastda
            n.createNotificationChannel(h);
        }
        int fl = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent yes = PendingIntent.getActivity(this, 101, answer(this, c, video), fl);
        PendingIntent no = PendingIntent.getBroadcast(this, 102, decline(this, c, str(d, "u"), str(d, "k"), str(d, "url")), fl);
        PendingIntent scr = PendingIntent.getActivity(this, 103, new Intent(this, IncomingCallActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra("call_chat", c).putExtra("call_video", video).putExtra("call_name", name).putExtra("lang", l).putExtra("u", str(d, "u")).putExtra("k", str(d, "k")).putExtra("url", str(d, "url")), fl);
        try { n.notify(RING_ID, note(name, l, video, yes, no, scr, true)); }
        catch (Exception e) { n.notify(RING_ID, note(name, l, video, yes, no, scr, false)); }
        sound();
        synchronized (FcmService.class) {
            if (over != null) H.removeCallbacks(over);
            final Context ctx = getApplicationContext(); over = () -> endRing(ctx); H.postDelayed(over, LIFE);
        }
    }

    static Intent answer(Context x, String chat, boolean video) {
        return new Intent(x, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("call_chat", chat).putExtra("call_video", video).putExtra("call_answer", true);
    }

    static Intent decline(Context x, String chat, String u, String k, String url) {
        return new Intent(x, CallDecline.class).putExtra("call_chat", chat).putExtra("u", u).putExtra("k", k).putExtra("url", url);
    }

    private Notification note(String name, String l, boolean video, PendingIntent yes, PendingIntent no, PendingIntent scr, boolean style) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "incall2") : new Notification.Builder(this).setPriority(Notification.PRIORITY_MAX);
        b.setSmallIcon(getApplicationInfo().icon).setContentTitle(name).setContentText(tx(l, video ? 1 : 0)).setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true).setAutoCancel(false).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(scr).setFullScreenIntent(scr, true);
        if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(LIFE);
        if (style && Build.VERSION.SDK_INT >= 31) b.setStyle(Notification.CallStyle.forIncomingCall(new Person.Builder().setName(name).setImportant(true).build(), no, yes).setIsVideo(video));
        else b.addAction(new Notification.Action.Builder(null, tx(l, 2), no).build()).addAction(new Notification.Action.Builder(null, tx(l, 3), yes).build());
        return b.build();
    }

    /** Telefonning oʻz ohangi. «Ovozsiz» va «Tebranish» rejimlariga boʻysunadi */
    private void sound() {
        stopRing();
        AudioManager m = (AudioManager) getSystemService(AUDIO_SERVICE); int mode = m == null ? AudioManager.RINGER_MODE_NORMAL : m.getRingerMode();
        synchronized (FcmService.class) {
            AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            if (mode == AudioManager.RINGER_MODE_NORMAL) try {
                ring = RingtoneManager.getRingtone(getApplicationContext(), RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
                if (ring != null) { ring.setAudioAttributes(at); if (Build.VERSION.SDK_INT >= 28) ring.setLooping(true); ring.play(); }
            } catch (Exception e) { }
            if (mode != AudioManager.RINGER_MODE_SILENT && checkSelfPermission(Manifest.permission.VIBRATE) == android.content.pm.PackageManager.PERMISSION_GRANTED) try {
                vib = (Vibrator) getSystemService(VIBRATOR_SERVICE); long[] p = { 0, 700, 900 };
                if (vib != null && Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createWaveform(p, 0), at); else if (vib != null) vib.vibrate(p, 0);
            } catch (Exception e) { }
        }
    }
}

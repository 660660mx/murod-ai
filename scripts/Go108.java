package PACKAGE;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Ekran qulfi, qoʻngʻiroq fonda davom etishi, bildirishnoma va stol ustidagi kichik brauzer. */
@CapacitorPlugin(name = "Go108", permissions = { @Permission(alias = "note", strings = { Manifest.permission.POST_NOTIFICATIONS }), @Permission(alias = "kon", strings = { Manifest.permission.READ_CONTACTS }) })
public class Go108 extends Plugin {
    private WebView web;
    private View full;
    private WebChromeClient.CustomViewCallback fullCb;

    /* ---- native qoʻngʻiroq ekranidan «Koʻtarish» bosilsa, oʻyin shu qoʻngʻiroqqa kiradi ---- */
    public static String PEND_CHAT = null;
    public static boolean PEND_VIDEO = false;
    @PluginMethod
    public void takeCall(PluginCall call) {
        JSObject o = new JSObject();
        if (PEND_CHAT != null) { o.put("chat", PEND_CHAT); o.put("video", PEND_VIDEO); PEND_CHAT = null; }
        call.resolve(o);
    }

    /* ---- qulf: barmoq izi, yuz yoki PIN (telefonning oʻz oynasi) ---- */
    /* oʻchadigan surat ochiq paytda ekranni suratga olib boʻlmaydi */
    @PluginMethod
    public void secure(final PluginCall call) {
        final boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        getActivity().runOnUiThread(() -> {
            if (on) getActivity().getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); else getActivity().getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            call.resolve();
        });
    }

    /* bot gapi uchun telefonning oʻz ovozi (matnni oʻqish) */
    private android.speech.tts.TextToSpeech tts;
    private boolean ttsOn = false;
    private final java.util.ArrayList<Runnable> ttsQ = new java.util.ArrayList<>();
    private final java.util.concurrent.ConcurrentHashMap<String, PluginCall> ttsC = new java.util.concurrent.ConcurrentHashMap<>();
    private synchronized void ttsRun(Runnable r) {
        if (ttsOn) { r.run(); return; } ttsQ.add(r);
        if (tts == null) tts = new android.speech.tts.TextToSpeech(getContext(), st -> { synchronized (Go108.this) { ttsOn = st == android.speech.tts.TextToSpeech.SUCCESS; if (ttsOn) tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { PluginCall c = ttsC.remove(id); if (c != null) c.resolve(); }
            @Override public void onError(String id) { PluginCall c = ttsC.remove(id); if (c != null) c.reject("ovoz"); }
            @Override public void onStop(String id, boolean b) { onDone(id); }
        }); for (Runnable q : ttsQ) q.run(); ttsQ.clear(); } });
    }
    @PluginMethod
    public void ttsHas(PluginCall call) { ttsRun(() -> { if (ttsOn) for (String l : call.getString("l", "uz").split(",")) if (tts.isLanguageAvailable(new java.util.Locale(l)) >= 0) { call.resolve(new JSObject().put("l", l)); return; } call.resolve(new JSObject()); }); }
    @PluginMethod
    public void tts(PluginCall call) { ttsRun(() -> { if (!ttsOn) { call.reject("ovoz"); return; } String id = java.util.UUID.randomUUID().toString(); tts.setLanguage(new java.util.Locale(call.getString("l", "uz"))); tts.setPitch(call.getFloat("p", 1f)); tts.setSpeechRate(call.getFloat("r", 1f)); ttsC.put(id, call); if (tts.speak(call.getString("x", ""), android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, id) != 0) { ttsC.remove(id); call.reject("ovoz"); } }); }
    @PluginMethod
    public void ttsStop(PluginCall call) { if (tts != null) tts.stop(); call.resolve(); }

    /* Eshitish: telefonning oʻz nutq tanigichi. Boshlanish «dinng» tovushi qayta urinishda oʻchiriladi */
    private android.speech.SpeechRecognizer sr; private PluginCall srC;
    @PluginMethod
    public void sttHas(PluginCall call) { call.resolve(new JSObject().put("ok", android.speech.SpeechRecognizer.isRecognitionAvailable(getContext()))); }
    private void srEnd(String x, int er) { PluginCall c = srC; srC = null; jim(false); if (sr != null) { sr.destroy(); sr = null; } if (c == null) return; if (er != 0) c.reject("stt:" + er); else c.resolve(new JSObject().put("x", x)); }
    private void jim(boolean on) { try { android.media.AudioManager a = (android.media.AudioManager) getContext().getSystemService(android.content.Context.AUDIO_SERVICE); a.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, on ? android.media.AudioManager.ADJUST_MUTE : android.media.AudioManager.ADJUST_UNMUTE, 0); } catch (Exception e) { } }
    @PluginMethod
    public void stt(PluginCall call) { String l = call.getString("l", "uz-UZ"); boolean q = call.getBoolean("q", false); getActivity().runOnUiThread(() -> { try {
        srEnd("", 5); srC = call; sr = android.speech.SpeechRecognizer.createSpeechRecognizer(getContext()); sr.setRecognitionListener(new android.speech.RecognitionListener() {
            @Override public void onReadyForSpeech(android.os.Bundle b) { new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> jim(false), 350); }
            @Override public void onBeginningOfSpeech() { } @Override public void onRmsChanged(float v) { } @Override public void onBufferReceived(byte[] b) { } @Override public void onEndOfSpeech() { if (q) jim(true); }
            @Override public void onError(int e) { srEnd("", e); }
            @Override public void onResults(android.os.Bundle b) { java.util.ArrayList<String> L = b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION); if (L == null || L.isEmpty()) srEnd("", 7); else srEnd(L.get(0), 0); }
            @Override public void onPartialResults(android.os.Bundle b) { } @Override public void onEvent(int t, android.os.Bundle b) { }
        });
        android.content.Intent i = new android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, l).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, l).putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE, getContext().getPackageName());
        if (q) jim(true); sr.startListening(i);
    } catch (Exception e) { srEnd("", 99); } }); }
    @PluginMethod
    public void sttStop(PluginCall call) { getActivity().runOnUiThread(() -> { srEnd("", 5); call.resolve(); }); }

    /* SMS oynasi: raqam va matn tayyor, yuborishni odam oʻzi bosadi (Google qoidasi) */
    @PluginMethod
    public void sms(PluginCall call) {
        String p = call.getString("p", "").replaceAll("[^0-9+]", ""), x = call.getString("x", "");
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(p))); i.putExtra("sms_body", x);
        try { getActivity().startActivity(i); call.resolve(); } catch (Exception e) { call.reject("sms"); }
    }

    /* oʻz raqamini bir bosishda tanlash: Google oynasi SIM raqamlarini koʻrsatadi, ruxsat soʻralmaydi */
    private androidx.activity.result.ActivityResultLauncher<androidx.activity.result.IntentSenderRequest> hintL;
    private PluginCall hintC;

    @Override
    public void load() {
        hintL = bridge.registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(), r -> {
            PluginCall c = hintC; hintC = null; if (c == null) return;
            try { c.resolve(new JSObject().put("p", com.google.android.gms.auth.api.identity.Identity.getSignInClient(getActivity()).getPhoneNumberFromIntent(r.getData()))); } catch (Exception e) { c.reject("yoq"); }
        });
    }

    @PluginMethod
    public void myPhone(PluginCall call) {
        com.google.android.gms.auth.api.identity.Identity.getSignInClient(getActivity()).getPhoneNumberHintIntent(com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest.builder().build())
            .addOnSuccessListener(p -> { hintC = call; try { hintL.launch(new androidx.activity.result.IntentSenderRequest.Builder(p).build()); } catch (Exception e) { hintC = null; call.reject("yoq"); } })
            .addOnFailureListener(e -> call.reject("yoq"));
    }

    /* kontaktlar: faqat odam tugmani bosib ruxsat bersa oʻqiladi */
    @PluginMethod
    public void contacts(PluginCall call) { if (getPermissionState("kon") == PermissionState.GRANTED) konDo(call); else requestPermissionForAlias("kon", call, "konCb"); }

    @PermissionCallback
    private void konCb(PluginCall call) { if (getPermissionState("kon") == PermissionState.GRANTED) konDo(call); else call.reject("ruxsat"); }

    private void konDo(final PluginCall call) {
        new Thread(() -> {
            com.getcapacitor.JSArray a = new com.getcapacitor.JSArray();
            try (android.database.Cursor c = getContext().getContentResolver().query(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[] { android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER }, null, null, android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")) {
                java.util.HashSet<String> had = new java.util.HashSet<>();
                while (c != null && c.moveToNext() && a.length() < 3000) { String n = c.getString(0), p = c.getString(1); if (p == null || !had.add(p.replaceAll("[^0-9]", ""))) continue; a.put(new JSObject().put("n", n == null ? p : n).put("p", p)); }
            } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); return; }
            call.resolve(new JSObject().put("list", a));
        }).start();
    }

    /* qoʻngʻiroqda baland ovoz: karnay va suhbat tovushi */
    @PluginMethod
    public void loud(final PluginCall call) {
        final boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        try {
            android.media.AudioManager m = (android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            if (Build.VERSION.SDK_INT >= 31) {
                boolean head = false; for (android.media.AudioDeviceInfo d : m.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)) { int y = d.getType(); if (y == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || y == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES || y == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || y == android.media.AudioDeviceInfo.TYPE_USB_HEADSET) head = true; }
                if (!on || head) m.clearCommunicationDevice(); else for (android.media.AudioDeviceInfo d : m.getAvailableCommunicationDevices()) if (d.getType() == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) { m.setCommunicationDevice(d); break; }
            } else if (!m.isWiredHeadsetOn() && !m.isBluetoothScoOn()) m.setSpeakerphoneOn(on);
            if (on) m.setStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL, m.getStreamMaxVolume(android.media.AudioManager.STREAM_VOICE_CALL), 0);
        } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); return; }
        call.resolve();
    }

    @PluginMethod
    public void canLock(PluginCall call) {
        KeyguardManager k = (KeyguardManager) getContext().getSystemService(Context.KEYGUARD_SERVICE);
        call.resolve(new JSObject().put("ok", k != null && k.isDeviceSecure()));
    }

    @PluginMethod
    @SuppressWarnings("deprecation")
    public void unlock(PluginCall call) {
        KeyguardManager k = (KeyguardManager) getContext().getSystemService(Context.KEYGUARD_SERVICE);
        Intent i = k == null ? null : k.createConfirmDeviceCredentialIntent(call.getString("title", ""), "");
        if (i == null) { call.resolve(new JSObject().put("ok", true).put("none", true)); return; }
        startActivityForResult(call, i, "unlocked");
    }

    @ActivityCallback
    private void unlocked(PluginCall call, ActivityResult r) {
        if (call != null) call.resolve(new JSObject().put("ok", r.getResultCode() == Activity.RESULT_OK));
    }

    /* ---- qoʻngʻiroq paytida ilova fonda ham ovozni ushlab turadi ---- */
    @PluginMethod
    public void call(PluginCall call) {
        Context c = getContext(); Intent i = new Intent(c, CallService.class).putExtra("t", call.getString("title", ""));
        final boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        if (!on && getActivity() instanceof MainActivity) getActivity().runOnUiThread(() -> ((MainActivity) getActivity()).overLock(false));
        // Android 14: mikrofon ruxsati berilmagan boʻlsa, bu xizmatni ishga tushirish ilovani yiqitadi
        if (on && c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) { call.resolve(); return; }
        try {
            if (on) { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); } else c.stopService(i);
            call.resolve();
        } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); }
    }

    /* ilova ochildi: yopiq holatdagi jiringlash oʻrnini ilovaning oʻz ekrani egallaydi */
    @PluginMethod
    public void ringStop(PluginCall call) { FcmService.endRing(getContext()); call.resolve(); }

    /* ---- yopiq holatda qoʻngʻiroq chiqishi uchun ikki ruxsat: toʻliq ekran (Android 14+) va batareya cheklovi yoʻqligi ---- */
    @PluginMethod
    public void callPerms(PluginCall call) {
        Context c = getContext(); NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); android.os.PowerManager p = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
        call.resolve(new JSObject().put("fs", Build.VERSION.SDK_INT < 34 || n.canUseFullScreenIntent()).put("bt", p.isIgnoringBatteryOptimizations(c.getPackageName())));
    }

    @PluginMethod
    public void callAsk(PluginCall call) {
        Uri u = Uri.parse("package:" + getContext().getPackageName()); Intent app = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u);
        Intent i = "fs".equals(call.getString("k")) && Build.VERSION.SDK_INT >= 34 ? new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, u) : app;
        try { getActivity().startActivity(i); } catch (Exception e) { try { getActivity().startActivity(app); } catch (Exception z) { } }
        call.resolve();
    }

    /* ---- ilova fonda ochiq turganda bildirishnoma ---- */
    @PluginMethod
    public void bell(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && getPermissionState("note") != PermissionState.GRANTED) { call.resolve(new JSObject().put("ok", false)); return; }
        Context c = getContext(); NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) { NotificationChannel h = new NotificationChannel("bell", "108 (101) Card club", NotificationManager.IMPORTANCE_HIGH); h.enableVibration(true); n.createNotificationChannel(h); }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "bell") : new Notification.Builder(c);
        b.setSmallIcon(c.getApplicationInfo().icon).setContentTitle("108 (101) Card club").setContentText(call.getString("text", "")).setAutoCancel(true).setContentIntent(open(c));
        n.notify(7, b.build()); call.resolve(new JSObject().put("ok", true));
    }

    @PluginMethod
    public void askNote(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33 || getPermissionState("note") == PermissionState.GRANTED) call.resolve(); else requestPermissionForAlias("note", call, "noted");
    }

    @PermissionCallback
    private void noted(PluginCall call) { call.resolve(); }

    static PendingIntent open(Context c) { return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }

    /* ---- kichik brauzer: alohida WebView, oʻyin kodiga kirisholmaydi ---- */
    @SuppressLint("SetJavaScriptEnabled")
    @PluginMethod
    public void web(final PluginCall call) {
        final String url = call.getString("url"); final float d = getContext().getResources().getDisplayMetrics().density;
        final int x = px(call, "x", d), y = px(call, "y", d), w = px(call, "w", d), h = px(call, "h", d);
        getActivity().runOnUiThread(() -> {
            ViewGroup root = (ViewGroup) bridge.getWebView().getParent();
            if (web == null) {
                web = new WebView(getActivity()); WebSettings s = web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(false); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setSupportMultipleWindows(false); s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true);
                web.setBackgroundColor(Color.BLACK); web.setClipToOutline(true);
                web.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 10 * d); } });
                web.setWebViewClient(new WebViewClient() {
                    @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { String u = r.getUrl().getScheme(); return !"https".equals(u) && !"http".equals(u); }
                    @Override public void onPageFinished(WebView v, String u) { notifyListeners("web", new JSObject().put("url", u).put("title", v.getTitle())); }
                });
                web.setWebChromeClient(new WebChromeClient() {
                    @Override public void onShowCustomView(View v, CustomViewCallback cb) { full = v; fullCb = cb; v.setBackgroundColor(Color.BLACK); ((ViewGroup) getActivity().getWindow().getDecorView()).addView(v, new FrameLayout.LayoutParams(-1, -1)); }
                    @Override public void onHideCustomView() { closeFull(); }
                });
                root.addView(web, new ViewGroup.LayoutParams(w, h));
            }
            ViewGroup.LayoutParams p = web.getLayoutParams(); p.width = w; p.height = h; web.setLayoutParams(p); web.setX(x + bridge.getWebView().getX()); web.setY(y + bridge.getWebView().getY()); web.setVisibility(View.VISIBLE); web.bringToFront();
            if (url != null && !url.isEmpty()) web.loadUrl(url);
            call.resolve();
        });
    }

    private int px(PluginCall c, String k, float d) { return Math.round(c.getFloat(k, 0f) * d); }

    private void closeFull() { if (full != null) { ((ViewGroup) full.getParent()).removeView(full); full = null; if (fullCb != null) fullCb.onCustomViewHidden(); fullCb = null; } }

    @PluginMethod
    public void webDo(final PluginCall call) {
        final String a = call.getString("a", "");
        getActivity().runOnUiThread(() -> {
            boolean ok = web != null;
            if (ok) switch (a) {
                case "close": closeFull(); web.loadUrl("about:blank"); ((ViewGroup) web.getParent()).removeView(web); web.destroy(); web = null; break;
                case "hide": web.setVisibility(View.INVISIBLE); break;
                case "show": web.setVisibility(View.VISIBLE); break;
                case "back": if (full != null) closeFull(); else if (web.canGoBack()) web.goBack(); else ok = false; break;
                default: ok = false;
            }
            call.resolve(new JSObject().put("ok", ok));
        });
    }

    @Override
    protected void handleOnPause() { if (web != null) web.onPause(); }

    @Override
    protected void handleOnResume() { if (web != null) web.onResume(); }

    @Override
    protected void handleOnDestroy() { if (tts != null) tts.shutdown(); getContext().stopService(new Intent(getContext(), CallService.class)); if (web != null) { web.destroy(); web = null; } }
}

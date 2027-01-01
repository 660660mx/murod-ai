package PACKAGE;

import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Ovozli yordamchi: telefonning oʻz nutq tanigichi (gap yozilib borishi bilan) va oʻz ovozi. */
@CapacitorPlugin(name = "AdminVoice")
public class AdminVoice extends Plugin {
    private TextToSpeech tts;
    private boolean ttsOn = false, ttsBad = false;
    private final ArrayList<Runnable> ttsQ = new ArrayList<>();
    private final ConcurrentHashMap<String, PluginCall> ttsC = new ConcurrentHashMap<>();
    private synchronized void ttsRun(Runnable r) {
        if (ttsOn || ttsBad) { r.run(); return; } ttsQ.add(r);
        if (tts == null) tts = new TextToSpeech(getContext(), st -> { synchronized (AdminVoice.this) {
            ttsOn = st == TextToSpeech.SUCCESS; ttsBad = !ttsOn;
            if (ttsOn) tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { notifyListeners("bosh", new JSObject()); }
                @Override public void onDone(String id) { PluginCall c = ttsC.remove(id); if (c != null) c.resolve(); }
                @Override public void onError(String id) { PluginCall c = ttsC.remove(id); if (c != null) c.reject("ovoz"); }
                @Override public void onStop(String id, boolean i) { PluginCall c = ttsC.remove(id); if (c != null) c.resolve(new JSObject().put("jim", true)); }
            });
            for (Runnable q : ttsQ) q.run(); ttsQ.clear();
        } });
    }
    @PluginMethod
    public void ttsHas(PluginCall call) { ttsRun(() -> { if (ttsOn) for (String l : call.getString("l", "uz").split(",")) if (tts.isLanguageAvailable(new Locale(l)) >= 0) { call.resolve(new JSObject().put("l", l)); return; } call.resolve(new JSObject()); }); }
    @PluginMethod
    public void voices(PluginCall call) { ttsRun(() -> { JSArray a = new JSArray(); String l = call.getString("l", ""); try { if (ttsOn) for (android.speech.tts.Voice v : tts.getVoices()) if (!v.isNetworkConnectionRequired() && v.getLocale().getLanguage().equals(new Locale(l).getLanguage())) a.put(v.getName()); } catch (Exception e) { } call.resolve(new JSObject().put("list", a)); }); }
    @PluginMethod
    public void tts(PluginCall call) { ttsRun(() -> {
        if (!ttsOn) { call.reject("ovoz"); return; } String id = UUID.randomUUID().toString(), n = call.getString("v", ""); tts.setLanguage(new Locale(call.getString("l", "uz")));
        try { if (!n.isEmpty()) for (android.speech.tts.Voice v : tts.getVoices()) if (v.getName().equals(n)) { tts.setVoice(v); break; } } catch (Exception e) { }
        tts.setPitch(call.getFloat("p", 1f)); tts.setSpeechRate(call.getFloat("r", 1f)); Bundle b = new Bundle(); b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, call.getFloat("o", 1f)); ttsC.put(id, call);
        if (tts.speak(call.getString("x", ""), TextToSpeech.QUEUE_FLUSH, b, id) != 0) { ttsC.remove(id); call.reject("ovoz"); }
    }); }
    @PluginMethod
    public void ttsStop(PluginCall call) { if (tts != null) tts.stop(); for (PluginCall c : ttsC.values()) c.resolve(new JSObject().put("jim", true)); ttsC.clear(); call.resolve(); }

    private SpeechRecognizer sr; private PluginCall srC;
    @PluginMethod
    public void sttHas(PluginCall call) { call.resolve(new JSObject().put("ok", SpeechRecognizer.isRecognitionAvailable(getContext()))); }
    private void srEnd(String x, int er) { PluginCall c = srC; srC = null; if (sr != null) { sr.destroy(); sr = null; } if (c == null) return; if (er != 0) c.reject("stt:" + er); else c.resolve(new JSObject().put("x", x)); }
    private static String first(Bundle b) { ArrayList<String> L = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return L == null || L.isEmpty() ? "" : L.get(0); }
    @PluginMethod
    public void stt(PluginCall call) { String l = call.getString("l", "uz-UZ"); getActivity().runOnUiThread(() -> { try {
        srEnd("", 5); srC = call; sr = SpeechRecognizer.createSpeechRecognizer(getContext()); sr.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { notifyListeners("tayyor", new JSObject()); }
            @Override public void onBeginningOfSpeech() { } @Override public void onBufferReceived(byte[] b) { } @Override public void onEvent(int t, Bundle b) { }
            @Override public void onRmsChanged(float v) { notifyListeners("rms", new JSObject().put("v", v)); }
            @Override public void onEndOfSpeech() { notifyListeners("tugadi", new JSObject()); }
            @Override public void onError(int e) { srEnd("", e); }
            @Override public void onResults(Bundle b) { String x = first(b); if (x.isEmpty()) srEnd("", 7); else srEnd(x, 0); }
            @Override public void onPartialResults(Bundle b) { String x = first(b); if (!x.isEmpty()) notifyListeners("part", new JSObject().put("x", x)); }
        });
        android.content.Intent i = new android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, l).putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, l).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getContext().getPackageName());
        sr.startListening(i);
    } catch (Exception e) { srEnd("", 99); } }); }
    @PluginMethod
    public void sttStop(PluginCall call) { getActivity().runOnUiThread(() -> { if (sr != null && Boolean.TRUE.equals(call.getBoolean("yakun", false))) sr.stopListening(); else srEnd("", 5); call.resolve(); }); }
    @Override
    protected void handleOnDestroy() { if (tts != null) tts.shutdown(); if (sr != null) sr.destroy(); }
}

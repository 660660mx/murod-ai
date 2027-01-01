package PACKAGE;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** «Rad etish»: jiringlashni yopadi va teruvchiga darrov bildiradi. Kalit faqat shu qoʻngʻiroq uchun, serverdan push bilan kelgan. */
public class CallDecline extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        FcmService.endRing(c);
        final String url = i.getStringExtra("url"), k = i.getStringExtra("k");
        if (url == null || !url.startsWith("https://") || k == null || k.isEmpty()) return;
        final PendingResult r = goAsync();
        new Thread(() -> {
            try {
                byte[] b = new JSONObject().put("c", i.getStringExtra("call_chat")).put("u", i.getStringExtra("u")).put("k", k).toString().getBytes("UTF-8");
                for (int n = 0; n < 2; n++) {
                    HttpURLConnection h = null;
                    try {
                        h = (HttpURLConnection) new URL(url + "/api/calldec").openConnection();
                        h.setConnectTimeout(3500); h.setReadTimeout(3500); h.setRequestMethod("POST"); h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/json");
                        try (OutputStream o = h.getOutputStream()) { o.write(b); }
                        if (h.getResponseCode() < 500) break;
                    } catch (Exception e) { } finally { if (h != null) h.disconnect(); }
                }
            } catch (Exception e) { } finally { r.finish(); }
        }).start();
    }
}
